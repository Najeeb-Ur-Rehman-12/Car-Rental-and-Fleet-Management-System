package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.service.MaintenanceService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceController {
    private final MaintenanceService maintenanceService;
    private final RoleGuard roleGuard;

    public MaintenanceController(MaintenanceService maintenanceService, RoleGuard roleGuard) {
        this.maintenanceService = maintenanceService; this.roleGuard = roleGuard;
    }

    @GetMapping
    public List<MaintenanceRecord> all(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            return maintenanceService.getRecordsByBranch(actor.getBranch().getId());
        }
        return maintenanceService.getAllRecords();
    }

    @GetMapping("/alerts")
    public List<Vehicle> alerts(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            return maintenanceService.getDueServiceAlertsByBranch(actor.getBranch().getId());
        }
        return maintenanceService.getDueServiceAlerts();
    }

    @PostMapping
    public MaintenanceRecord schedule(@RequestBody Map<String, Object> body, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        Long vehicleId = Long.valueOf(body.get("vehicleId").toString());
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) {
                throw new SecurityException("Fleet Manager is not assigned to any branch.");
            }
            maintenanceService.verifyVehicleBelongsToBranch(vehicleId, actor.getBranch().getId());
        }
        LocalDate dueDate = body.get("scheduledDate") != null && !body.get("scheduledDate").toString().isBlank()
                ? LocalDate.parse(body.get("scheduledDate").toString()) : LocalDate.now();
        Double dueKm = body.get("dueMileage") != null && !body.get("dueMileage").toString().isBlank()
                ? Double.valueOf(body.get("dueMileage").toString()) : null;
        return maintenanceService.scheduleMaintenance(
                vehicleId,
                body.get("description").toString(),
                dueDate, dueKm,
                Double.parseDouble(body.getOrDefault("cost", "0").toString()));
    }

    @PostMapping("/{id}/complete")
    public MaintenanceRecord complete(@PathVariable Long id, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) {
                throw new SecurityException("Fleet Manager is not assigned to any branch.");
            }
            maintenanceService.verifyRecordBelongsToBranch(id, actor.getBranch().getId());
        }
        return maintenanceService.completeMaintenance(id);
    }
}
