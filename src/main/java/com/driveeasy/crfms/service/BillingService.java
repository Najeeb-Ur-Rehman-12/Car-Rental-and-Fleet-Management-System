package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.charge.*;
import com.driveeasy.crfms.domain.interfaces.Notifier;
import com.driveeasy.crfms.domain.policy.BookingAccessPolicy;
import com.driveeasy.crfms.dto.RideBillSummary;
import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class BillingService {
    private static final double ALLOWED_KM_PER_DAY = 200.0;
    private static final double FUEL_RATE_PER_PERCENT = 1.5;
    private static final double TAX_RATE = 0.08;

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final InspectionRepository inspectionRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final Notifier notifier;
    private final BookingAccessPolicy accessPolicy;

    public BillingService(BookingRepository bookingRepository, VehicleRepository vehicleRepository,
                          UserRepository userRepository, InspectionRepository inspectionRepository,
                          InvoiceRepository invoiceRepository, PaymentRepository paymentRepository, Notifier notifier,
                          BookingAccessPolicy accessPolicy) {
        this.bookingRepository = bookingRepository; this.vehicleRepository = vehicleRepository;
        this.userRepository = userRepository; this.inspectionRepository = inspectionRepository;
        this.invoiceRepository = invoiceRepository; this.paymentRepository = paymentRepository; this.notifier = notifier;
        this.accessPolicy = accessPolicy;
    }

    @Transactional
    public Invoice processReturnAndBilling(Long bookingId, double returnFuelLevel, double returnOdometer,
                                           int lateHours, double damageCost, String conditionNotes, String photoUrl) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        if (!"PICKED_UP".equalsIgnoreCase(booking.getStatus())) {
            throw new IllegalArgumentException("Only PICKED_UP rentals can be returned and billed.");
        }

        Inspection retIns = new Inspection();
        retIns.setBooking(booking); retIns.setInspectionType("RETURN");
        retIns.setFuelLevel(returnFuelLevel); retIns.setOdometerReading(returnOdometer);
        retIns.setConditionNotes(conditionNotes); retIns.setPhotoUrl(photoUrl);
        retIns.setDamageReported(damageCost > 0);
        retIns.setDamageDescription(damageCost > 0 ? (conditionNotes != null && !conditionNotes.isBlank() ? conditionNotes : "Damage reported on return") : "No damage reported");
        retIns.setDamageCharge(Math.max(0.0, damageCost));
        inspectionRepository.save(retIns);

        long days = Math.max(1, ChronoUnit.DAYS.between(booking.getStartDate(), booking.getEndDate()));
        Vehicle vehicle = booking.getVehicle();
        VehicleCategory cat = vehicle.getCategory();

        double dailyRate = booking.effectiveDailyRate();
        double baseRent = days * dailyRate;
        double fuelShortfall = Math.max(0.0, booking.getPickupFuelLevel() - returnFuelLevel);
        double drivenKm = Math.max(0.0, returnOdometer - booking.getPickupOdometer());
        double extraKm = Math.max(0.0, drivenKm - (days * ALLOWED_KM_PER_DAY));

        List<Charge> charges = new ArrayList<>();
        double driverChargeAmt = 0.0;
        if (!booking.isSelfDriving()) {
            DriverCharge dc = new DriverCharge(days, cat.getDriverDailyFee());
            charges.add(dc); driverChargeAmt = dc.calculate();
        }
        LateReturnCharge lateChg = new LateReturnCharge(lateHours, cat.getLateFeePerHour());
        FuelCharge fuelChg = new FuelCharge(fuelShortfall, FUEL_RATE_PER_PERCENT);
        ExtraMileageCharge kmChg = new ExtraMileageCharge(extraKm, cat.getExtraKmRate());
        DamageCharge dmgChg = new DamageCharge(damageCost, conditionNotes);
        BranchTransferCharge branchChg = new BranchTransferCharge(booking.getDifferentBranchFee(), booking.getReturnBranch().getName());

        if (lateChg.calculate() > 0) charges.add(lateChg);
        if (fuelChg.calculate() > 0) charges.add(fuelChg);
        if (kmChg.calculate() > 0) charges.add(kmChg);
        if (dmgChg.calculate() > 0) charges.add(dmgChg);
        if (branchChg.calculate() > 0) charges.add(branchChg);

        double subtotal = baseRent + charges.stream().mapToDouble(Charge::calculate).sum();
        TaxCharge taxChg = new TaxCharge(subtotal, TAX_RATE);
        charges.add(taxChg);

        double totalBill = subtotal + taxChg.calculate();
        double deposit = booking.getSecurityDeposit();
        double refundAmount = Math.max(0.0, deposit - totalBill);
        double balanceDue = Math.max(0.0, totalBill - deposit);

        StringBuilder breakdown = new StringBuilder();
        breakdown.append("Base Rent (").append(days).append(" days @ $").append(String.format("%.2f", dailyRate))
                .append("/day): $").append(String.format("%.2f", baseRent)).append("\n");
        for (Charge c : charges) {
            breakdown.append("  + ").append(c.getDescription()).append(": $").append(String.format("%.2f", c.calculate())).append("\n");
        }
        breakdown.append("--------------------------------------------------\n");
        breakdown.append("TOTAL BILL: $").append(String.format("%.2f", totalBill)).append("\n");
        breakdown.append("Security Deposit Deducted: -$").append(String.format("%.2f", deposit)).append("\n");
        if (refundAmount > 0) {
            breakdown.append("REFUND TO CUSTOMER: $").append(String.format("%.2f", refundAmount));
        } else {
            breakdown.append("FINAL BALANCE SETTLED: $").append(String.format("%.2f", balanceDue));
        }

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber("INV-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        invoice.setBooking(booking);
        invoice.setBaseRent(baseRent);
        invoice.setDriverCharge(driverChargeAmt);
        invoice.setLateFine(lateChg.calculate());
        invoice.setFuelShortfallCharge(fuelChg.calculate());
        invoice.setExtraMileageCharge(kmChg.calculate());
        invoice.setDamageCharge(dmgChg.calculate());
        invoice.setBranchTransferFee(branchChg.calculate());
        invoice.setTaxAmount(taxChg.calculate());
        invoice.setTotalBill(totalBill);
        invoice.setDepositPaid(deposit);
        invoice.setRefundAmount(refundAmount);
        invoice.setBalanceDue(balanceDue);
        invoice.setBreakdownText(breakdown.toString());
        Invoice savedInvoice = invoiceRepository.save(invoice);

        Payment pay = new Payment();
        pay.setTransactionId("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        pay.setBooking(booking);
        pay.setPaymentType(refundAmount > 0 ? "REFUND" : "FINAL_SETTLEMENT");
        pay.setAmount(refundAmount > 0 ? refundAmount : balanceDue);
        paymentRepository.save(pay);

        booking.setStatus("COMPLETED");
        booking.setTripStatus("COMPLETED");
        bookingRepository.save(booking);

        vehicle.setStatus("Available");
        vehicle.setFuelLevel(returnFuelLevel);
        vehicle.setMileage(Math.max(vehicle.getMileage(), returnOdometer));
        vehicle.setBranch(booking.getReturnBranch());
        vehicleRepository.save(vehicle);

        if (booking.getDriver() != null) {
            User driver = booking.getDriver();
            driver.setDriverAvailable(true);
            userRepository.save(driver);
        }

        if (lateHours > 0) {
            notifier.send(booking.getCustomer(), "LATE_RETURN",
                    "Late return recorded (" + lateHours + " hrs) for booking " + booking.getBookingCode()
                            + ". Fine: $" + String.format("%.2f", lateChg.calculate()) + ".");
        }
        if (damageCost > 0) {
            notifier.send(booking.getCustomer(), "DAMAGE_CHARGE",
                    "Return inspection reported vehicle damage for booking " + booking.getBookingCode()
                            + ". Damage charge added: $" + String.format("%.2f", dmgChg.calculate())
                            + " (" + (conditionNotes != null ? conditionNotes : "Inspection damage") + ").");
        }
        notifier.send(booking.getCustomer(), "SYSTEM",
                "Invoice " + savedInvoice.getInvoiceNumber() + " generated for booking " + booking.getBookingCode()
                        + ". Total: $" + String.format("%.2f", totalBill)
                        + (refundAmount > 0 ? " | Refund: $" + String.format("%.2f", refundAmount)
                                : " | Balance Settled: $" + String.format("%.2f", balanceDue)));
        return savedInvoice;
    }

    public List<Invoice> getAllInvoices() { return invoiceRepository.findAllByOrderByIdDesc(); }

    /** Returns the invoice of a booking, only if {@code actor} is allowed to see that booking. */
    @Transactional(readOnly = true)
    public Invoice getInvoiceForBooking(Long bookingId, User actor) {
        Invoice invoice = invoiceRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not generated yet."));
        accessPolicy.assertCanView(invoice.getBooking(), actor);
        return invoice;
    }

    /**
     * Permanent billing + ride history of one customer, newest first. Bills are kept forever once
     * staff generate them at vehicle return, so the customer can look them up at any time.
     */
    @Transactional(readOnly = true)
    public List<RideBillSummary> getRideHistoryForCustomer(Long customerId) {
        List<RideBillSummary> history = new ArrayList<>();
        for (Invoice inv : invoiceRepository.findByBookingCustomerIdOrderByIdDesc(customerId)) {
            history.add(toSummary(inv));
        }
        return history;
    }

    private RideBillSummary toSummary(Invoice inv) {
        Booking b = inv.getBooking();
        Vehicle v = b.getVehicle();
        Inspection ret = inspectionRepository.findByBookingId(b.getId()).stream()
                .filter(i -> "RETURN".equalsIgnoreCase(i.getInspectionType()))
                .reduce((first, second) -> second)   // latest return inspection
                .orElse(null);
        Double returnOdo = ret != null ? ret.getOdometerReading() : null;
        Double distance = returnOdo != null ? Math.max(0.0, returnOdo - b.getPickupOdometer()) : null;
        return new RideBillSummary(
                b.getId(), b.getBookingCode(),
                inv.getInvoiceNumber(), inv.getIssuedAt(), inv.getStatus(),
                v.getMakeModel(), v.getNumberPlate(), v.getCategory().getName(),
                b.getStartDate(), b.getEndDate(), b.isSelfDriving(),
                b.getDriver() != null ? b.getDriver().getFullName() : null,
                b.getPickupBranch().getName(), b.getReturnBranch().getName(),
                b.getPickupOdometer(), returnOdo, distance,
                b.getPickupFuelLevel(), ret != null ? ret.getFuelLevel() : null,
                ret != null ? ret.getConditionNotes() : null,
                b.effectiveDailyRate(), inv.getBaseRent(), inv.getDriverCharge(), inv.getLateFine(),
                inv.getFuelShortfallCharge(), inv.getExtraMileageCharge(), inv.getDamageCharge(),
                inv.getBranchTransferFee(), inv.getTaxAmount(), inv.getTotalBill(),
                inv.getDepositPaid(), inv.getRefundAmount(), inv.getBalanceDue(),
                inv.getBreakdownText());
    }
}
