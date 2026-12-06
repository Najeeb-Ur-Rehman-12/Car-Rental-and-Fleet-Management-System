package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.UserRepository;
import com.driveeasy.crfms.service.BookingService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/driver")
public class DriverController {
    private final BookingService bookingService;
    private final UserRepository userRepository;
    private final RoleGuard roleGuard;

    public DriverController(BookingService bookingService, UserRepository userRepository, RoleGuard roleGuard) {
        this.bookingService = bookingService; this.userRepository = userRepository; this.roleGuard = roleGuard;
    }

    @GetMapping("/my-trips")
    public List<Booking> trips(HttpSession session) {
        User driver = roleGuard.requireRoles(session, Role.DRIVER);
        return bookingService.getDriverBookings(driver.getId());
    }

    @PostMapping("/trips/{bookingId}/status")
    public Booking updateTripStatus(@PathVariable Long bookingId, @RequestBody Map<String, String> body, HttpSession session) {
        User driver = roleGuard.requireRoles(session, Role.DRIVER);
        return bookingService.updateDriverTripStatus(bookingId, body.get("tripStatus"), driver);
    }

    @PostMapping("/availability")
    public User toggleAvailability(@RequestBody Map<String, Boolean> body, HttpSession session) {
        User driver = roleGuard.requireRoles(session, Role.DRIVER);
        driver.setDriverAvailable(Boolean.TRUE.equals(body.get("available")));
        return userRepository.save(driver);
    }
}
