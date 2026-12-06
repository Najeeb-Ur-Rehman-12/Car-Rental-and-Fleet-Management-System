package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.UserRepository;
import com.driveeasy.crfms.service.*;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final AuthService authService;
    private final BookingService bookingService;
    private final BillingService billingService;
    private final UserRepository userRepository;
    private final RoleGuard roleGuard;

    public StaffController(AuthService authService, BookingService bookingService,
                           BillingService billingService, UserRepository userRepository, RoleGuard roleGuard) {
        this.authService = authService; this.bookingService = bookingService;
        this.billingService = billingService; this.userRepository = userRepository; this.roleGuard = roleGuard;
    }

    @GetMapping("/customers")
    public List<User> customers(HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.ADMIN);
        return userRepository.findByRole(Role.CUSTOMER);
    }

    @GetMapping("/drivers")
    public List<User> drivers(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.FLEET_MANAGER, Role.ADMIN);
        List<User> list = userRepository.findByRole(Role.DRIVER);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            Long bid = actor.getBranch().getId();
            return list.stream()
                    .filter(d -> d.getBranch() != null && d.getBranch().getId().equals(bid))
                    .collect(Collectors.toList());
        }
        return list;
    }

    @PostMapping("/customers/{id}/verify")
    public User verifyCustomer(@PathVariable Long id, @RequestBody Map<String, Object> body, HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.ADMIN);
        return authService.updateVerificationStatus(
                id, body.get("status").toString(),
                Boolean.parseBoolean(body.getOrDefault("blacklisted", "false").toString()));
    }

    @PostMapping("/bookings/{bookingId}/assign-driver/{driverId}")
    public Booking assignDriver(@PathVariable Long bookingId, @PathVariable Long driverId, HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.ADMIN);
        return bookingService.assignDriver(bookingId, driverId);
    }

    @PostMapping("/bookings/{bookingId}/pickup")
    public Inspection recordPickup(@PathVariable Long bookingId, @RequestBody Map<String, Object> body, HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF);
        boolean dmg = Boolean.parseBoolean(body.getOrDefault("damageReported", "false").toString());
        String dmgDesc = body.getOrDefault("damageDescription", "").toString();
        return bookingService.recordPickupInspection(
                bookingId,
                Double.parseDouble(body.getOrDefault("fuelLevel", "100").toString()),
                Double.parseDouble(body.getOrDefault("odometer", "0").toString()),
                body.getOrDefault("notes", "Clean condition").toString(),
                body.getOrDefault("photoUrl", "pickup_photo.jpg").toString(),
                dmg,
                dmgDesc);
    }

    @PostMapping("/bookings/{bookingId}/return")
    public Invoice processReturn(@PathVariable Long bookingId, @RequestBody Map<String, Object> body, HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF);
        return billingService.processReturnAndBilling(
                bookingId,
                Double.parseDouble(body.getOrDefault("fuelLevel", "100").toString()),
                Double.parseDouble(body.getOrDefault("odometer", "0").toString()),
                Integer.parseInt(body.getOrDefault("lateHours", "0").toString()),
                Double.parseDouble(body.getOrDefault("damageCost", "0").toString()),
                body.getOrDefault("notes", "Returned in good condition").toString(),
                body.getOrDefault("photoUrl", "return_photo.jpg").toString());
    }

    @GetMapping("/inspections")
    public List<Inspection> inspections(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.FLEET_MANAGER, Role.ADMIN);
        List<Inspection> all = bookingService.getAllInspections();
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            Long bid = actor.getBranch().getId();
            return all.stream()
                    .filter(i -> i.getBooking() != null && i.getBooking().getPickupBranch() != null
                            && i.getBooking().getPickupBranch().getId().equals(bid))
                    .collect(Collectors.toList());
        }
        return all;
    }

    @GetMapping("/invoices")
    public List<Invoice> invoices(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.FLEET_MANAGER, Role.ADMIN);
        List<Invoice> all = billingService.getAllInvoices();
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            Long bid = actor.getBranch().getId();
            return all.stream()
                    .filter(i -> i.getBooking() != null && i.getBooking().getPickupBranch() != null
                            && i.getBooking().getPickupBranch().getId().equals(bid))
                    .collect(Collectors.toList());
        }
        return all;
    }
}
