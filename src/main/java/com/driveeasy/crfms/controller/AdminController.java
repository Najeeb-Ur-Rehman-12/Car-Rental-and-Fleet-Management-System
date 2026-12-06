package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.service.AdminService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;
    private final RoleGuard roleGuard;

    public AdminController(AdminService adminService, RoleGuard roleGuard) {
        this.adminService = adminService; this.roleGuard = roleGuard;
    }

    @GetMapping("/branches")
    public List<Branch> branches() { return adminService.getAllBranches(); }

    @PostMapping("/branches")
    public Branch saveBranch(@RequestBody Branch branch, HttpSession session) {
        roleGuard.requireRoles(session, Role.ADMIN);
        return adminService.saveBranch(branch);
    }

    @DeleteMapping("/branches/{id}")
    public void deleteBranch(@PathVariable Long id, HttpSession session) {
        roleGuard.requireRoles(session, Role.ADMIN);
        adminService.deleteBranch(id);
    }

    @GetMapping("/users")
    public List<User> users(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.ADMIN, Role.FLEET_MANAGER);
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (actor.getBranch() == null) return List.of();
            return adminService.getUsersByBranchForFleetManager(actor.getBranch().getId());
        }
        return adminService.getAllUsers();
    }

    @PostMapping("/users")
    public User createUser(@RequestBody Map<String, Object> body, HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.ADMIN, Role.FLEET_MANAGER);
        Long branchId = body.get("branchId") != null && !body.get("branchId").toString().isBlank()
                ? Long.valueOf(body.get("branchId").toString()) : null;
        return adminService.createUser(
                actor,
                body.get("fullName").toString(),
                body.get("email").toString(),
                body.get("password").toString(),
                body.getOrDefault("phone", "").toString(),
                Role.valueOf(body.get("role").toString()),
                branchId);
    }

    @PutMapping("/users/{id}/toggle-active")
    public User toggleActive(@PathVariable Long id, HttpSession session) {
        roleGuard.requireRoles(session, Role.ADMIN);
        return adminService.toggleUserActive(id);
    }

    @GetMapping("/categories")
    public List<VehicleCategory> categories() { return adminService.getAllCategories(); }

    @PostMapping("/categories")
    public VehicleCategory saveCategory(@RequestBody VehicleCategory category, HttpSession session) {
        roleGuard.requireRoles(session, Role.ADMIN);
        return adminService.saveCategory(category);
    }
}
