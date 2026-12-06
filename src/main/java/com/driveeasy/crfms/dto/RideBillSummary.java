package com.driveeasy.crfms.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Read-model shown to a customer in "Billing & Ride History": the final bill together with the
 * details of the ride it was issued for. A DTO is used (instead of returning the Invoice entity)
 * so that only the customer's own ride data is exposed, not the whole entity graph.
 */
public record RideBillSummary(
        Long bookingId, String bookingCode,
        String invoiceNumber, LocalDateTime issuedAt, String invoiceStatus,
        // ride details
        String vehicle, String numberPlate, String category,
        LocalDate startDate, LocalDate endDate, boolean selfDriving, String driverName,
        String pickupBranch, String returnBranch,
        double pickupOdometer, Double returnOdometer, Double distanceKm,
        double pickupFuel, Double returnFuel, String returnNotes,
        // bill
        double dailyRate, double baseRent, double driverCharge, double lateFine,
        double fuelShortfallCharge, double extraMileageCharge, double damageCharge,
        double branchTransferFee, double taxAmount, double totalBill,
        double depositPaid, double refundAmount, double balanceDue,
        String breakdownText) {
}
