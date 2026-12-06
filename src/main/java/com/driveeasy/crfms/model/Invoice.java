package com.driveeasy.crfms.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "invoices")
public class Invoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String invoiceNumber;
    @OneToOne(fetch = FetchType.EAGER) @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;
    private double baseRent;
    private double driverCharge;
    private double lateFine;
    private double fuelShortfallCharge;
    private double extraMileageCharge;
    private double damageCharge;
    private double branchTransferFee;
    private double taxAmount;
    private double totalBill;
    private double depositPaid;
    private double refundAmount;
    private double balanceDue;
    private String status = "PAID";
    @Column(length = 2000)
    private String breakdownText;
    private LocalDateTime issuedAt = LocalDateTime.now();

    public Invoice() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public Booking getBooking() { return booking; }
    public void setBooking(Booking booking) { this.booking = booking; }
    public double getBaseRent() { return baseRent; }
    public void setBaseRent(double baseRent) { this.baseRent = baseRent; }
    public double getDriverCharge() { return driverCharge; }
    public void setDriverCharge(double driverCharge) { this.driverCharge = driverCharge; }
    public double getLateFine() { return lateFine; }
    public void setLateFine(double lateFine) { this.lateFine = lateFine; }
    public double getFuelShortfallCharge() { return fuelShortfallCharge; }
    public void setFuelShortfallCharge(double fuelShortfallCharge) { this.fuelShortfallCharge = fuelShortfallCharge; }
    public double getExtraMileageCharge() { return extraMileageCharge; }
    public void setExtraMileageCharge(double extraMileageCharge) { this.extraMileageCharge = extraMileageCharge; }
    public double getDamageCharge() { return damageCharge; }
    public void setDamageCharge(double damageCharge) { this.damageCharge = damageCharge; }
    public double getBranchTransferFee() { return branchTransferFee; }
    public void setBranchTransferFee(double branchTransferFee) { this.branchTransferFee = branchTransferFee; }
    public double getTaxAmount() { return taxAmount; }
    public void setTaxAmount(double taxAmount) { this.taxAmount = taxAmount; }
    public double getTotalBill() { return totalBill; }
    public void setTotalBill(double totalBill) { this.totalBill = totalBill; }
    public double getDepositPaid() { return depositPaid; }
    public void setDepositPaid(double depositPaid) { this.depositPaid = depositPaid; }
    public double getRefundAmount() { return refundAmount; }
    public void setRefundAmount(double refundAmount) { this.refundAmount = refundAmount; }
    public double getBalanceDue() { return balanceDue; }
    public void setBalanceDue(double balanceDue) { this.balanceDue = balanceDue; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBreakdownText() { return breakdownText; }
    public void setBreakdownText(String breakdownText) { this.breakdownText = breakdownText; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
}
