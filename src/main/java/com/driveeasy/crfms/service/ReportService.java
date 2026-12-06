package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.IReportManagement;
import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Builds the analytics shown on the Admin and Fleet Manager dashboards.
 * Every method takes an optional branch scope: {@code null} means "whole company" (Admin),
 * a branch id restricts all figures to that branch (Fleet Manager).
 */
@Service
public class ReportService implements IReportManagement {
    private static final int TOP_LIMIT = 5;
    private static final int PENDING_MAINTENANCE_LIMIT = 10;

    private final BranchRepository branchRepository;
    private final VehicleRepository vehicleRepository;
    private final BookingRepository bookingRepository;
    private final InvoiceRepository invoiceRepository;
    private final MaintenanceRepository maintenanceRepository;

    public ReportService(BranchRepository branchRepository, VehicleRepository vehicleRepository,
                         BookingRepository bookingRepository, InvoiceRepository invoiceRepository,
                         MaintenanceRepository maintenanceRepository) {
        this.branchRepository = branchRepository; this.vehicleRepository = vehicleRepository;
        this.bookingRepository = bookingRepository; this.invoiceRepository = invoiceRepository;
        this.maintenanceRepository = maintenanceRepository;
    }

    /** Aggregated usage of one vehicle. */
    private static final class VehicleUsage {
        final Vehicle vehicle;
        long rentals;
        double revenue;
        double damage;
        VehicleUsage(Vehicle vehicle) { this.vehicle = vehicle; }
    }

    // ------------------------------------------------------------------ scope helpers

    private static boolean sameBranch(Branch branch, Long branchId) {
        return branchId == null || (branch != null && branch.getId().equals(branchId));
    }

    private static String branchLabel(Branch b) { return b.getName() + " (" + b.getCity() + ")"; }

    private static String vehicleLabel(Vehicle v) { return v.getMakeModel() + " (" + v.getNumberPlate() + ")"; }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    private static boolean isCancelled(Booking b) { return "CANCELLED".equalsIgnoreCase(b.getStatus()); }

    // ------------------------------------------------------------------ report

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> buildAnalyticsReport(Long branchId) {
        List<Branch> branches = branchRepository.findAll().stream()
                .filter(b -> branchId == null || b.getId().equals(branchId)).collect(Collectors.toList());
        List<Vehicle> vehicles = vehicleRepository.findAll().stream()
                .filter(v -> sameBranch(v.getBranch(), branchId)).collect(Collectors.toList());
        List<Booking> allBookings = bookingRepository.findAll();
        List<Booking> bookings = allBookings.stream()
                .filter(b -> sameBranch(b.getPickupBranch(), branchId)).collect(Collectors.toList());
        List<Invoice> invoices = invoiceRepository.findAll().stream()
                .filter(i -> sameBranch(i.getBooking().getPickupBranch(), branchId)).collect(Collectors.toList());
        List<MaintenanceRecord> maintenances = maintenanceRepository.findAll().stream()
                .filter(m -> m.getVehicle() != null && sameBranch(m.getVehicle().getBranch(), branchId))
                .collect(Collectors.toList());

        Map<String, Double> revenuePerBranch = new LinkedHashMap<>();
        for (Branch b : branches) revenuePerBranch.put(branchLabel(b), 0.0);
        double totalRevenue = 0.0, totalDamageCharges = 0.0;
        for (Invoice inv : invoices) {
            revenuePerBranch.merge(branchLabel(inv.getBooking().getPickupBranch()), inv.getTotalBill(), Double::sum);
            totalRevenue += inv.getTotalBill();
            totalDamageCharges += inv.getDamageCharge();
        }

        long totalRentedCars = bookings.stream().filter(b -> !isCancelled(b)).count();
        long completedRentals = countByStatus(bookings, "COMPLETED");
        long activeRentals = countByStatus(bookings, "BOOKED") + countByStatus(bookings, "PICKED_UP");
        long lateRentals = bookings.stream()
                .filter(b -> "PICKED_UP".equalsIgnoreCase(b.getStatus()) && b.getEndDate().isBefore(LocalDate.now()))
                .count();

        List<Map<String, Object>> rentedCarsReport = buildRentedCarsReport(bookings, invoices);
        List<Map<String, Object>> mostRented = rentedCarsReport.stream().limit(TOP_LIMIT).map(row -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("vehicle", row.get("vehicle"));
            m.put("rentals", row.get("timesRented"));
            return m;
        }).collect(Collectors.toList());

        long inUse = vehicles.stream()
                .filter(v -> "Booked".equalsIgnoreCase(v.getStatus()) || "Rented".equalsIgnoreCase(v.getStatus())).count();
        double fleetUsagePercent = vehicles.isEmpty() ? 0.0 : (inUse * 100.0) / vehicles.size();
        long pendingMaintenance = maintenances.stream().filter(m -> "SCHEDULED".equalsIgnoreCase(m.getStatus())).count();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("scope", branchId == null ? "All branches"
                : branches.stream().findFirst().map(ReportService::branchLabel).orElse("Branch " + branchId));
        report.put("branchScoped", branchId != null);
        report.put("totalRevenue", round2(totalRevenue));
        report.put("totalDamageCharges", round2(totalDamageCharges));
        report.put("totalRentedCars", totalRentedCars);
        report.put("completedRentals", completedRentals);
        report.put("revenuePerBranch", revenuePerBranch);
        report.put("totalVehicles", vehicles.size());
        report.put("availableVehicles", vehicles.stream().filter(v -> "Available".equalsIgnoreCase(v.getStatus())).count());
        report.put("activeRentals", activeRentals);
        report.put("lateRentals", lateRentals);
        report.put("fleetUsagePercent", Math.round(fleetUsagePercent * 10.0) / 10.0);
        report.put("pendingMaintenance", pendingMaintenance);
        report.put("serviceDueAlerts", vehicles.stream().filter(Vehicle::isServiceDue).count());
        report.put("mostRentedVehicles", mostRented);
        report.put("rentedCarsReport", rentedCarsReport);
        report.put("mostRentedPendingMaintenance", buildMostRentedPendingMaintenance(vehicles, allBookings, maintenances));
        return report;
    }

    private static long countByStatus(List<Booking> bookings, String status) {
        return bookings.stream().filter(b -> status.equalsIgnoreCase(b.getStatus())).count();
    }

    /** Times rented, total billed and damage per vehicle, most rented first. */
    private List<Map<String, Object>> buildRentedCarsReport(List<Booking> bookings, List<Invoice> invoices) {
        Map<Long, VehicleUsage> usage = new LinkedHashMap<>();
        for (Booking b : bookings) {
            if (isCancelled(b)) continue;
            usage.computeIfAbsent(b.getVehicle().getId(), id -> new VehicleUsage(b.getVehicle())).rentals++;
        }
        for (Invoice inv : invoices) {
            Vehicle v = inv.getBooking().getVehicle();
            VehicleUsage u = usage.computeIfAbsent(v.getId(), id -> new VehicleUsage(v));
            u.revenue += inv.getTotalBill();
            u.damage += inv.getDamageCharge();
        }
        return usage.values().stream()
                .sorted(Comparator.comparingLong((VehicleUsage u) -> u.rentals).reversed())
                .map(u -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("vehicle", vehicleLabel(u.vehicle));
                    row.put("timesRented", u.rentals);
                    row.put("totalAmount", round2(u.revenue));
                    row.put("damageCharges", round2(u.damage));
                    return row;
                }).collect(Collectors.toList());
    }

    /**
     * Vehicles (in scope) that have been rented at least once AND currently need maintenance, i.e. they have a
     * SCHEDULED maintenance record or are past their service mileage/date. Most rented first.
     * Rental counts are lifetime counts for the vehicle, since wear does not depend on which branch took the booking.
     */
    private List<Map<String, Object>> buildMostRentedPendingMaintenance(List<Vehicle> vehicles,
                                                                       List<Booking> allBookings,
                                                                       List<MaintenanceRecord> maintenances) {
        Map<Long, Long> lifetimeRentals = allBookings.stream().filter(b -> !isCancelled(b))
                .collect(Collectors.groupingBy(b -> b.getVehicle().getId(), Collectors.counting()));
        Map<Long, MaintenanceRecord> scheduledByVehicle = new HashMap<>();
        for (MaintenanceRecord m : maintenances) {
            if ("SCHEDULED".equalsIgnoreCase(m.getStatus())) scheduledByVehicle.putIfAbsent(m.getVehicle().getId(), m);
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        vehicles.stream()
                .filter(v -> lifetimeRentals.getOrDefault(v.getId(), 0L) > 0)
                .filter(v -> scheduledByVehicle.containsKey(v.getId()) || v.isServiceDue())
                .sorted(Comparator.comparingLong((Vehicle v) -> lifetimeRentals.get(v.getId())).reversed())
                .limit(PENDING_MAINTENANCE_LIMIT)
                .forEach(v -> {
                    MaintenanceRecord rec = scheduledByVehicle.get(v.getId());
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("vehicleId", v.getId());
                    row.put("vehicle", vehicleLabel(v));
                    row.put("branch", v.getBranch().getName());
                    row.put("timesRented", lifetimeRentals.get(v.getId()));
                    row.put("status", v.getStatus());
                    row.put("mileage", v.getMileage());
                    row.put("reason", describePendingMaintenance(v, rec));
                    rows.add(row);
                });
        return rows;
    }

    private static String describePendingMaintenance(Vehicle v, MaintenanceRecord scheduled) {
        List<String> reasons = new ArrayList<>();
        if (scheduled != null) {
            reasons.add("Scheduled: " + scheduled.getDescription() + " (" + scheduled.getScheduledDate() + ")");
        }
        if (v.getMileage() >= v.getNextServiceMileage()) {
            reasons.add("Service due by mileage (" + Math.round(v.getMileage()) + " / " + Math.round(v.getNextServiceMileage()) + " km)");
        }
        if (v.getNextServiceDate() != null && !LocalDate.now().isBefore(v.getNextServiceDate())) {
            reasons.add("Service due by date (" + v.getNextServiceDate() + ")");
        }
        return String.join("; ", reasons);
    }

    // ------------------------------------------------------------------ CSV

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public String exportCsvReport(Long branchId) {
        Map<String, Object> data = buildAnalyticsReport(branchId);
        StringBuilder csv = new StringBuilder();
        csv.append("DriveEasy Rentals - Fleet & Revenue Report\n");
        csv.append("Scope,").append(csv(data.get("scope"))).append("\n");
        csv.append("Generated Date,").append(LocalDate.now()).append("\n\n");
        csv.append("KPI,Value\n");
        csv.append("Total Rented Cars,").append(data.get("totalRentedCars")).append("\n");
        csv.append("Completed Rentals,").append(data.get("completedRentals")).append("\n");
        csv.append("Total Revenue ($),").append(data.get("totalRevenue")).append("\n");
        csv.append("Total Damage Charges ($),").append(data.get("totalDamageCharges")).append("\n");
        csv.append("Total Vehicles,").append(data.get("totalVehicles")).append("\n");
        csv.append("Available Vehicles,").append(data.get("availableVehicles")).append("\n");
        csv.append("Active Rentals,").append(data.get("activeRentals")).append("\n");
        csv.append("Late Rentals,").append(data.get("lateRentals")).append("\n");
        csv.append("Fleet Usage (%),").append(data.get("fleetUsagePercent")).append("\n");
        csv.append("Pending Maintenance,").append(data.get("pendingMaintenance")).append("\n\n");

        csv.append("Rented Cars Report\n");
        csv.append("Vehicle,Times Rented,Damage Charges ($),Total Amount ($)\n");
        for (Map<String, Object> row : (List<Map<String, Object>>) data.get("rentedCarsReport")) {
            csv.append(csv(row.get("vehicle"))).append(",").append(row.get("timesRented")).append(",")
               .append(row.get("damageCharges")).append(",").append(row.get("totalAmount")).append("\n");
        }

        csv.append("\nMost Rented Vehicles Pending Maintenance\n");
        csv.append("Vehicle,Branch,Times Rented,Status,Reason\n");
        for (Map<String, Object> row : (List<Map<String, Object>>) data.get("mostRentedPendingMaintenance")) {
            csv.append(csv(row.get("vehicle"))).append(",").append(csv(row.get("branch"))).append(",")
               .append(row.get("timesRented")).append(",").append(csv(row.get("status"))).append(",")
               .append(csv(row.get("reason"))).append("\n");
        }

        csv.append("\nBranch,Revenue ($)\n");
        for (Map.Entry<String, Double> e : ((Map<String, Double>) data.get("revenuePerBranch")).entrySet()) {
            csv.append(csv(e.getKey())).append(",").append(String.format("%.2f", e.getValue())).append("\n");
        }
        return csv.toString();
    }

    /** Quotes a CSV field and neutralises spreadsheet formula injection. */
    private static String csv(Object value) {
        String s = value == null ? "" : value.toString();
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
