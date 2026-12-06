package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import com.driveeasy.crfms.dto.RideBillSummary;
import com.driveeasy.crfms.service.BillingService;
import com.driveeasy.crfms.service.BookingService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService bookingService;
    private final BillingService billingService;
    private final RoleGuard roleGuard;

    public BookingController(BookingService bookingService, BillingService billingService, RoleGuard roleGuard) {
        this.bookingService = bookingService; this.billingService = billingService; this.roleGuard = roleGuard;
    }

    @GetMapping
    public List<Booking> allBookings(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.FLEET_MANAGER, Role.ADMIN);
        List<Booking> all = bookingService.getAllBookings();
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            Long bid = actor.getBranch().getId();
            return all.stream()
                    .filter(b -> b.getPickupBranch() != null && b.getPickupBranch().getId().equals(bid))
                    .collect(Collectors.toList());
        }
        return all;
    }

    @GetMapping("/my")
    public List<Booking> myBookings(HttpSession session) {
        User user = roleGuard.requireRoles(session, Role.CUSTOMER);
        return bookingService.getCustomerBookings(user.getId());
    }

    /** Customer's permanent bills together with the details of each ride. */
    @GetMapping("/my/history")
    public List<RideBillSummary> myRideHistory(HttpSession session) {
        User user = roleGuard.requireRoles(session, Role.CUSTOMER);
        return billingService.getRideHistoryForCustomer(user.getId());
    }

    @PostMapping
    public Booking create(@RequestBody Map<String, Object> body, HttpSession session) {
        User customer = roleGuard.requireRoles(session, Role.CUSTOMER);
        return bookingService.createBooking(
                customer.getId(),
                Long.valueOf(body.get("vehicleId").toString()),
                Long.valueOf(body.get("returnBranchId").toString()),
                LocalDate.parse(body.get("startDate").toString()),
                LocalDate.parse(body.get("endDate").toString()),
                Boolean.parseBoolean(body.get("selfDriving").toString()));
    }

    @PostMapping("/{id}/cancel")
    public Booking cancel(@PathVariable Long id, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.CUSTOMER, Role.BRANCH_STAFF, Role.ADMIN);
        return bookingService.cancelBooking(id, actor);
    }

    @GetMapping("/{id}/agreement")
    public RentalAgreement getAgreement(@PathVariable Long id, HttpSession session) {
        User actor = roleGuard.requireAuthenticated(session);
        return bookingService.getAgreementForBooking(id, actor);
    }

    @PostMapping("/{id}/accept-agreement")
    public RentalAgreement acceptAgreement(@PathVariable Long id, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.CUSTOMER);
        return bookingService.acceptAgreement(id, actor);
    }

    @GetMapping("/{id}/invoice")
    public Invoice getInvoice(@PathVariable Long id, HttpSession session) {
        User actor = roleGuard.requireAuthenticated(session);
        return billingService.getInvoiceForBooking(id, actor);
    }
}
