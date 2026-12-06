package com.driveeasy.crfms.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "bookings")
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String bookingCode;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "customer_id", nullable = false)
    private User customer;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "pickup_branch_id", nullable = false)
    private Branch pickupBranch;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "return_branch_id", nullable = false)
    private Branch returnBranch;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "driver_id")
    private User driver;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean selfDriving = true;
    private double securityDeposit = 0.0;
    private double differentBranchFee = 0.0;
    private String depositTransactionId;
    private String status = "BOOKED";
    private String tripStatus = "UNASSIGNED";
    private boolean agreementAccepted = false;
    private double pickupOdometer = 0.0;
    private double pickupFuelLevel = 100.0;
    /** Daily rate agreed at booking time (nullable for legacy rows). Later price edits never affect it. */
    private Double agreedDailyRate;

    public Booking() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBookingCode() { return bookingCode; }
    public void setBookingCode(String bookingCode) { this.bookingCode = bookingCode; }
    public User getCustomer() { return customer; }
    public void setCustomer(User customer) { this.customer = customer; }
    public Vehicle getVehicle() { return vehicle; }
    public void setVehicle(Vehicle vehicle) { this.vehicle = vehicle; }
    public Branch getPickupBranch() { return pickupBranch; }
    public void setPickupBranch(Branch pickupBranch) { this.pickupBranch = pickupBranch; }
    public Branch getReturnBranch() { return returnBranch; }
    public void setReturnBranch(Branch returnBranch) { this.returnBranch = returnBranch; }
    public User getDriver() { return driver; }
    public void setDriver(User driver) { this.driver = driver; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isSelfDriving() { return selfDriving; }
    public void setSelfDriving(boolean selfDriving) { this.selfDriving = selfDriving; }
    public double getSecurityDeposit() { return securityDeposit; }
    public void setSecurityDeposit(double securityDeposit) { this.securityDeposit = securityDeposit; }
    public double getDifferentBranchFee() { return differentBranchFee; }
    public void setDifferentBranchFee(double differentBranchFee) { this.differentBranchFee = differentBranchFee; }
    public String getDepositTransactionId() { return depositTransactionId; }
    public void setDepositTransactionId(String depositTransactionId) { this.depositTransactionId = depositTransactionId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTripStatus() { return tripStatus; }
    public void setTripStatus(String tripStatus) { this.tripStatus = tripStatus; }
    public boolean isAgreementAccepted() { return agreementAccepted; }
    public void setAgreementAccepted(boolean agreementAccepted) { this.agreementAccepted = agreementAccepted; }
    public double getPickupOdometer() { return pickupOdometer; }
    public void setPickupOdometer(double pickupOdometer) { this.pickupOdometer = pickupOdometer; }
    public double getPickupFuelLevel() { return pickupFuelLevel; }
    public void setPickupFuelLevel(double pickupFuelLevel) { this.pickupFuelLevel = pickupFuelLevel; }
    public Double getAgreedDailyRate() { return agreedDailyRate; }
    public void setAgreedDailyRate(Double agreedDailyRate) { this.agreedDailyRate = agreedDailyRate; }
    /** Rate to bill: the agreed snapshot, falling back to the vehicle's current rate for legacy bookings. */
    public double effectiveDailyRate() {
        return agreedDailyRate != null ? agreedDailyRate : vehicle.getDailyRate();
    }
}
