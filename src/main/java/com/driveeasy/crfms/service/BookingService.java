package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.*;
import com.driveeasy.crfms.domain.policy.*;
import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class BookingService implements IDriverAssignment, IVehicleInspection {
    private static final double DIFFERENT_BRANCH_FEE = 35.0;

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final BranchRepository branchRepository;
    private final RentalAgreementRepository agreementRepository;
    private final InspectionRepository inspectionRepository;
    private final PaymentRepository paymentRepository;
    private final FleetService fleetService;
    private final Notifier notifier;
    private final SelfDriveEligibilityPolicy selfDriveEligibility;
    private final BookingAccessPolicy accessPolicy;

    public BookingService(BookingRepository bookingRepository, UserRepository userRepository,
                          VehicleRepository vehicleRepository, BranchRepository branchRepository,
                          RentalAgreementRepository agreementRepository, InspectionRepository inspectionRepository,
                          PaymentRepository paymentRepository, FleetService fleetService, Notifier notifier,
                          SelfDriveEligibilityPolicy selfDriveEligibility, BookingAccessPolicy accessPolicy) {
        this.bookingRepository = bookingRepository; this.userRepository = userRepository;
        this.vehicleRepository = vehicleRepository; this.branchRepository = branchRepository;
        this.agreementRepository = agreementRepository; this.inspectionRepository = inspectionRepository;
        this.paymentRepository = paymentRepository; this.fleetService = fleetService; this.notifier = notifier;
        this.selfDriveEligibility = selfDriveEligibility;
        this.accessPolicy = accessPolicy;
    }

    @Transactional
    public Booking createBooking(Long customerId, Long vehicleId, Long returnBranchId,
                                 LocalDate startDate, LocalDate endDate, boolean selfDriving) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found."));
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found."));
        Branch returnBranch = branchRepository.findById(returnBranchId)
                .orElseThrow(() -> new IllegalArgumentException("Return branch not found."));

        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Invalid rental dates.");
        }
        if (startDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Rental start date cannot be in the past.");
        }
        if (customer.isBlacklisted()) {
            throw new IllegalArgumentException("Booking blocked: your account is blacklisted.");
        }
        if (!"APPROVED".equalsIgnoreCase(customer.getVerificationStatus())) {
            throw new IllegalArgumentException("Booking blocked: your CNIC & Driving License must be approved by Branch Staff first.");
        }
        if ("Under Maintenance".equalsIgnoreCase(vehicle.getStatus())) {
            throw new IllegalArgumentException("This vehicle is currently under maintenance and cannot be booked.");
        }

        // LSP Enforcement: Luxury uses LuxuryRentalPolicy (cannot self-drive)
        DriverRental policy = vehicle.getCategory().isSelfDriveAllowed()
                ? new StandardRentalPolicy()
                : new LuxuryRentalPolicy();

        if (selfDriving) {
            if (!(policy instanceof SelfDriveRental)) {
                throw new IllegalArgumentException("LSP Policy: " + vehicle.getCategory().getName()
                        + " vehicles cannot be booked for self-drive. Please select 'With Driver'.");
            }
            selfDriveEligibility.assertEligible(customer.getDateOfBirth(), customer.getLicenseExpiryDate(), startDate, endDate);
        }

        if (!fleetService.isVehicleFreeForDates(vehicleId, startDate, endDate)) {
            throw new IllegalArgumentException("Double-booking prevented: vehicle is already reserved for those dates.");
        }

        double deposit = vehicle.getCategory().getSecurityDeposit();
        double transferFee = vehicle.getBranch().getId().equals(returnBranch.getId()) ? 0.0 : DIFFERENT_BRANCH_FEE;

        Booking booking = new Booking();
        booking.setBookingCode("DE-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        booking.setCustomer(customer);
        booking.setVehicle(vehicle);
        booking.setPickupBranch(vehicle.getBranch());
        booking.setReturnBranch(returnBranch);
        booking.setStartDate(startDate);
        booking.setEndDate(endDate);
        booking.setSelfDriving(selfDriving);
        booking.setSecurityDeposit(deposit);
        booking.setAgreedDailyRate(vehicle.getDailyRate());
        booking.setDifferentBranchFee(transferFee);
        booking.setDepositTransactionId("DEP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        booking.setStatus("BOOKED");
        booking.setTripStatus(selfDriving ? "SELF_DRIVE" : "UNASSIGNED");
        Booking saved = bookingRepository.save(booking);

        vehicle.setStatus("Booked");
        vehicleRepository.save(vehicle);

        Payment depPay = new Payment();
        depPay.setTransactionId(saved.getDepositTransactionId());
        depPay.setBooking(saved);
        depPay.setPaymentType("SECURITY_DEPOSIT");
        depPay.setAmount(deposit);
        paymentRepository.save(depPay);

        RentalAgreement agr = new RentalAgreement();
        agr.setAgreementNumber("AGR-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        agr.setBooking(saved);
        agr.setTermsText("DriveEasy Rentals Digital Agreement for " + vehicle.getMakeModel()
                + " (" + vehicle.getNumberPlate() + ") from " + startDate + " to " + endDate
                + ". Daily Rate: $" + vehicle.getDailyRate()
                + ", Security Deposit: $" + deposit
                + (transferFee > 0 ? ", Different Branch Return Fee: $" + transferFee : "")
                + ". Customer agrees to return vehicle on time and cover fuel shortfall, late fees, extra mileage, or damages.");
        agreementRepository.save(agr);

        notifier.send(customer, "BOOKING_CONFIRMATION",
                "Booking " + saved.getBookingCode() + " confirmed for " + vehicle.getMakeModel()
                        + " (" + startDate + " to " + endDate + "). Security deposit $" + deposit + " paid (" + saved.getDepositTransactionId() + ").");
        notifier.send(customer, "PICKUP_REMINDER",
                "Pickup reminder: accept your digital agreement and pick up " + vehicle.getNumberPlate()
                        + " at " + vehicle.getBranch().getName() + " on " + startDate + ".");
        return saved;
    }

    @Transactional
    public Booking cancelBooking(Long bookingId, User actor) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        if (actor.getRole() == Role.CUSTOMER && !booking.getCustomer().getId().equals(actor.getId())) {
            throw new SecurityException("You can only cancel your own bookings.");
        }
        if (!"BOOKED".equalsIgnoreCase(booking.getStatus())) {
            throw new IllegalArgumentException("Only BOOKED reservations can be cancelled.");
        }
        booking.setStatus("CANCELLED");
        booking.setTripStatus("CANCELLED");
        Vehicle v = booking.getVehicle();
        v.setStatus("Available");
        vehicleRepository.save(v);

        if (booking.getDriver() != null) {
            User d = booking.getDriver();
            d.setDriverAvailable(true);
            userRepository.save(d);
        }

        Payment refund = new Payment();
        refund.setTransactionId("REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        refund.setBooking(booking);
        refund.setPaymentType("REFUND");
        refund.setAmount(booking.getSecurityDeposit());
        paymentRepository.save(refund);

        Booking saved = bookingRepository.save(booking);
        notifier.send(booking.getCustomer(), "SYSTEM",
                "Booking " + booking.getBookingCode() + " cancelled. Security deposit $" + booking.getSecurityDeposit() + " refunded.");
        return saved;
    }

    @Transactional
    public RentalAgreement acceptAgreement(Long bookingId, User actor) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        if (actor.getRole() == Role.CUSTOMER && !booking.getCustomer().getId().equals(actor.getId())) {
            throw new SecurityException("You can only accept your own rental agreement.");
        }
        RentalAgreement agr = agreementRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Rental agreement not found."));
        agr.setAcceptedByCustomer(true);
        agr.setAcceptedAt(LocalDateTime.now());
        booking.setAgreementAccepted(true);
        bookingRepository.save(booking);
        return agreementRepository.save(agr);
    }

    @Override
    @Transactional
    public Booking assignDriver(Long bookingId, Long driverId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        User driver = userRepository.findById(driverId)
                .orElseThrow(() -> new IllegalArgumentException("Driver not found."));
        if (driver.getRole() != Role.DRIVER || !driver.isDriverAvailable()) {
            throw new IllegalArgumentException("Selected driver is not available.");
        }
        booking.setDriver(driver);
        booking.setTripStatus("ASSIGNED");
        driver.setDriverAvailable(false);
        userRepository.save(driver);

        Booking saved = bookingRepository.save(booking);
        notifier.send(driver, "SYSTEM", "New trip assigned: Booking " + booking.getBookingCode()
                + " (" + booking.getVehicle().getMakeModel() + ") on " + booking.getStartDate() + ".");
        notifier.send(booking.getCustomer(), "SYSTEM", "Driver " + driver.getFullName()
                + " assigned to your booking " + booking.getBookingCode() + ".");
        return saved;
    }

    @Transactional
    public Booking updateDriverTripStatus(Long bookingId, String tripStatus, User driver) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        if (booking.getDriver() == null || !booking.getDriver().getId().equals(driver.getId())) {
            throw new SecurityException("You can only update trips assigned to you.");
        }
        booking.setTripStatus(tripStatus);
        if ("COMPLETED".equalsIgnoreCase(tripStatus)) {
            driver.setDriverAvailable(true);
            userRepository.save(driver);
        }
        return bookingRepository.save(booking);
    }

    @Override
    @Transactional
    public Inspection recordInspection(Long bookingId, String type, double fuelLevel, double odometer, String notes, String photoUrl) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        if ("PICKUP".equalsIgnoreCase(type) && booking.isSelfDriving()) {
            // Re-check at handover: the licence may have expired since the booking was made.
            User customer = booking.getCustomer();
            selfDriveEligibility.assertEligible(customer.getDateOfBirth(), customer.getLicenseExpiryDate(),
                    booking.getStartDate(), booking.getEndDate());
        }
        Inspection ins = new Inspection();
        ins.setBooking(booking);
        ins.setInspectionType(type);
        ins.setFuelLevel(fuelLevel);
        ins.setOdometerReading(odometer);
        ins.setConditionNotes(notes);
        ins.setPhotoUrl(photoUrl);
        Inspection saved = inspectionRepository.save(ins);

        if ("PICKUP".equalsIgnoreCase(type)) {
            if (!booking.isAgreementAccepted()) {
                throw new IllegalArgumentException("Customer must accept the Digital Rental Agreement before pickup.");
            }
            booking.setStatus("PICKED_UP");
            booking.setPickupFuelLevel(fuelLevel);
            booking.setPickupOdometer(odometer);
            if (!booking.isSelfDriving() && booking.getDriver() != null) {
                booking.setTripStatus("IN_PROGRESS");
            }
            bookingRepository.save(booking);

            Vehicle v = booking.getVehicle();
            v.setStatus("Rented");
            v.setFuelLevel(fuelLevel);
            v.setMileage(odometer);
            vehicleRepository.save(v);

            notifier.send(booking.getCustomer(), "RETURN_REMINDER",
                    "Vehicle " + v.getNumberPlate() + " picked up! Return to " + booking.getReturnBranch().getName() + " by " + booking.getEndDate() + ".");
        }
        return saved;
    }

    @Transactional
    public Inspection recordPickupInspection(Long bookingId, double fuelLevel, double odometer, String notes,
                                             String photoUrl, boolean damageReported, String damageDescription) {
        Inspection ins = recordInspection(bookingId, "PICKUP", fuelLevel, odometer, notes, photoUrl);
        ins.setDamageReported(damageReported);
        ins.setDamageDescription(damageReported ? (damageDescription != null ? damageDescription : notes) : "No pre-existing damage");
        ins.setDamageCharge(0.0);
        return inspectionRepository.save(ins);
    }

    /** Agreement of a booking, only for users allowed to see that booking. */
    @Transactional(readOnly = true)
    public RentalAgreement getAgreementForBooking(Long bookingId, User actor) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        accessPolicy.assertCanView(booking, actor);
        return agreementRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Agreement not found."));
    }

    public List<Inspection> getAllInspections() { return inspectionRepository.findAllByOrderByIdDesc(); }
    public List<Booking> getAllBookings() { return bookingRepository.findAllByOrderByIdDesc(); }
    public List<Booking> getCustomerBookings(Long customerId) { return bookingRepository.findByCustomerIdOrderByIdDesc(customerId); }
    public List<Booking> getDriverBookings(Long driverId) { return bookingRepository.findByDriverIdOrderByIdDesc(driverId); }
}
