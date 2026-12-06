package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.service.AuthService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final RoleGuard roleGuard;

    public AuthController(AuthService authService, RoleGuard roleGuard) {
        this.authService = authService; this.roleGuard = roleGuard;
    }

    @PostMapping("/signup")
    public User signup(@RequestBody Map<String, String> body, HttpSession session) {
        LocalDate dob = body.get("dateOfBirth") != null && !body.get("dateOfBirth").isBlank()
                ? LocalDate.parse(body.get("dateOfBirth")) : null;
        LocalDate licExp = body.get("licenseExpiryDate") != null && !body.get("licenseExpiryDate").isBlank()
                ? LocalDate.parse(body.get("licenseExpiryDate")) : null;
        User created = authService.registerCustomer(
                body.get("fullName"), body.get("email"), body.get("password"), body.get("phone"),
                body.get("cnic"), body.get("licenseNumber"), dob, licExp);
        session.setAttribute(RoleGuard.SESSION_USER_ID, created.getId());
        return created;
    }

    @PostMapping("/login")
    public User login(@RequestBody Map<String, String> body, HttpSession session) {
        User user = authService.login(body.get("email"), body.get("password"));
        session.setAttribute(RoleGuard.SESSION_USER_ID, user.getId());
        return user;
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpSession session) {
        session.invalidate();
        return Map.of("message", "Logged out");
    }

    @GetMapping("/me")
    public User me(HttpSession session) {
        return roleGuard.requireAuthenticated(session);
    }

    @PostMapping("/verification")
    public User uploadVerification(@RequestBody Map<String, String> body, HttpSession session) {
        User customer = roleGuard.requireRoles(session, Role.CUSTOMER);
        LocalDate dob = body.get("dateOfBirth") != null && !body.get("dateOfBirth").isBlank()
                ? LocalDate.parse(body.get("dateOfBirth")) : null;
        LocalDate licExp = body.get("licenseExpiryDate") != null && !body.get("licenseExpiryDate").isBlank()
                ? LocalDate.parse(body.get("licenseExpiryDate")) : null;
        return authService.submitVerificationDocuments(
                customer.getId(), body.get("cnic"), body.get("licenseNumber"),
                dob, licExp, body.get("cnicDocument"), body.get("licenseDocument"));
    }
}
