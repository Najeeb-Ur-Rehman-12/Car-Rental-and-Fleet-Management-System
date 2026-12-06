package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.model.Vehicle;
import com.driveeasy.crfms.service.FleetService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/fleet")
public class FleetController {
    private final FleetService fleetService;
    private final RoleGuard roleGuard;

    public FleetController(FleetService fleetService, RoleGuard roleGuard) {
        this.fleetService = fleetService; this.roleGuard = roleGuard;
    }

    @GetMapping("/vehicles")
    public List<Vehicle> allVehicles(HttpSession session) {
        User user = roleGuard.requireAuthenticated(session);
        if (user.getRole() == Role.FLEET_MANAGER) {
            if (user.getBranch() == null) return List.of();
            return fleetService.getVehiclesByBranch(user.getBranch().getId());
        }
        return fleetService.getAllVehicles();
    }

    @GetMapping("/search")
    public List<Vehicle> search(@RequestParam(required = false) String city,
                                @RequestParam(required = false) Long branchId,
                                @RequestParam(required = false) String startDate,
                                @RequestParam(required = false) String endDate,
                                @RequestParam(required = false) String category,
                                @RequestParam(required = false) Double maxPrice,
                                @RequestParam(required = false) String transmission) {
        LocalDate start = (startDate != null && !startDate.isBlank()) ? LocalDate.parse(startDate) : null;
        LocalDate end = (endDate != null && !endDate.isBlank()) ? LocalDate.parse(endDate) : null;
        return fleetService.searchAvailableVehicles(city, branchId, start, end, category, maxPrice, transmission);
    }

    @PostMapping("/vehicles")
    public Vehicle saveVehicle(@RequestBody Map<String, Object> body, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        Long id = body.get("id") != null && !body.get("id").toString().isBlank()
                ? Long.valueOf(body.get("id").toString()) : null;
        Long branchId = Long.valueOf(body.get("branchId").toString());
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) {
                throw new SecurityException("Fleet Manager is not assigned to any branch.");
            }
            branchId = actor.getBranch().getId();
            if (id != null) {
                fleetService.verifyVehicleBelongsToBranch(id, branchId);
            }
        }
        LocalDate nextDate = body.get("nextServiceDate") != null && !body.get("nextServiceDate").toString().isBlank()
                ? LocalDate.parse(body.get("nextServiceDate").toString()) : LocalDate.now().plusMonths(3);
        return fleetService.saveVehicle(
                id,
                body.get("numberPlate").toString(),
                body.get("makeModel").toString(),
                Long.valueOf(body.get("categoryId").toString()),
                branchId,
                Double.parseDouble(body.getOrDefault("dailyRate", "0").toString()),
                body.getOrDefault("transmission", "Automatic").toString(),
                Double.parseDouble(body.getOrDefault("fuelLevel", "100").toString()),
                Double.parseDouble(body.getOrDefault("mileage", "0").toString()),
                body.getOrDefault("gpsLocation", "").toString(),
                body.getOrDefault("photoUrl", "").toString(),
                Double.parseDouble(body.getOrDefault("nextServiceMileage", "10000").toString()),
                nextDate);
    }

    @PutMapping("/vehicles/{id}/rate")
    public Vehicle updateRate(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) {
                throw new SecurityException("Fleet Manager is not assigned to any branch.");
            }
            fleetService.verifyVehicleBelongsToBranch(id, actor.getBranch().getId());
        }
        Object raw = body.get("dailyRate");
        if (raw == null || raw.toString().isBlank()) {
            throw new IllegalArgumentException("Daily rate is required.");
        }
        double rate;
        try {
            rate = Double.parseDouble(raw.toString());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Daily rate must be a number.");
        }
        return fleetService.updateDailyRate(id, rate);
    }

    @DeleteMapping("/vehicles/{id}")
    public void deleteVehicle(@PathVariable Long id, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.FLEET_MANAGER, Role.ADMIN);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) {
                throw new SecurityException("Fleet Manager is not assigned to any branch.");
            }
            fleetService.verifyVehicleBelongsToBranch(id, actor.getBranch().getId());
        }
        fleetService.deleteVehicle(id);
    }
}
