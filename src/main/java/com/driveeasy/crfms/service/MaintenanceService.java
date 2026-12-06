package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.IMaintenanceManagement;
import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class MaintenanceService implements IMaintenanceManagement {
    private final MaintenanceRepository maintenanceRepository;
    private final VehicleRepository vehicleRepository;

    public MaintenanceService(MaintenanceRepository maintenanceRepository, VehicleRepository vehicleRepository) {
        this.maintenanceRepository = maintenanceRepository; this.vehicleRepository = vehicleRepository;
    }

    public void verifyVehicleBelongsToBranch(Long vehicleId, Long branchId) {
        Vehicle v = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found."));
        if (branchId == null || v.getBranch() == null || !v.getBranch().getId().equals(branchId)) {
            throw new SecurityException("Access denied: you can only schedule maintenance for vehicles in your assigned branch.");
        }
    }

    public void verifyRecordBelongsToBranch(Long recordId, Long branchId) {
        MaintenanceRecord rec = maintenanceRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Maintenance record not found."));
        if (branchId == null || rec.getVehicle() == null || rec.getVehicle().getBranch() == null
                || !rec.getVehicle().getBranch().getId().equals(branchId)) {
            throw new SecurityException("Access denied: you can only manage maintenance records for your assigned branch.");
        }
    }

    @Override
    @Transactional
    public MaintenanceRecord scheduleMaintenance(Long vehicleId, String description, LocalDate dueDate, Double dueKm, double cost) {
        Vehicle v = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found."));
        if ("Rented".equalsIgnoreCase(v.getStatus())) {
            throw new IllegalArgumentException("Cannot put a currently Rented vehicle into maintenance.");
        }
        v.setStatus("Under Maintenance");
        vehicleRepository.save(v);

        MaintenanceRecord rec = new MaintenanceRecord();
        rec.setVehicle(v); rec.setDescription(description);
        rec.setScheduledDate(dueDate != null ? dueDate : LocalDate.now().plusDays(1));
        rec.setDueMileage(dueKm != null ? dueKm : v.getMileage());
        rec.setCost(cost); rec.setStatus("SCHEDULED");
        return maintenanceRepository.save(rec);
    }

    @Override
    @Transactional
    public MaintenanceRecord completeMaintenance(Long recordId) {
        MaintenanceRecord rec = maintenanceRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Maintenance record not found."));
        rec.setStatus("COMPLETED");
        rec.setCompletedDate(LocalDate.now());
        Vehicle v = rec.getVehicle();
        v.setStatus("Available");
        v.setNextServiceMileage(v.getMileage() + 5000.0);
        v.setNextServiceDate(LocalDate.now().plusMonths(3));
        vehicleRepository.save(v);
        return maintenanceRepository.save(rec);
    }

    public List<MaintenanceRecord> getAllRecords() { return maintenanceRepository.findAllByOrderByIdDesc(); }

    public List<MaintenanceRecord> getRecordsByBranch(Long branchId) {
        if (branchId == null) return List.of();
        return maintenanceRepository.findAllByOrderByIdDesc().stream()
                .filter(r -> r.getVehicle() != null && r.getVehicle().getBranch() != null
                        && r.getVehicle().getBranch().getId().equals(branchId))
                .collect(Collectors.toList());
    }

    public List<Vehicle> getDueServiceAlerts() {
        return vehicleRepository.findAll().stream().filter(Vehicle::isServiceDue).collect(Collectors.toList());
    }

    public List<Vehicle> getDueServiceAlertsByBranch(Long branchId) {
        if (branchId == null) return List.of();
        return vehicleRepository.findByBranchId(branchId).stream()
                .filter(Vehicle::isServiceDue)
                .collect(Collectors.toList());
    }
}
