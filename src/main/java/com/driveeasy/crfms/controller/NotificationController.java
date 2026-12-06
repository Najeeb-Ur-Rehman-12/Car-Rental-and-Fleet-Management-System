package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.Notification;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.repository.NotificationRepository;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationRepository notificationRepository;
    private final RoleGuard roleGuard;

    public NotificationController(NotificationRepository notificationRepository, RoleGuard roleGuard) {
        this.notificationRepository = notificationRepository; this.roleGuard = roleGuard;
    }

    @GetMapping("/my")
    public List<Notification> getMine(HttpSession session) {
        User u = roleGuard.requireAuthenticated(session);
        return notificationRepository.findByUserIdOrderByIdDesc(u.getId());
    }

    @PostMapping("/{id}/read")
    public Notification markRead(@PathVariable Long id, HttpSession session) {
        User u = roleGuard.requireAuthenticated(session);
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found."));
        if (!n.getUser().getId().equals(u.getId())) throw new SecurityException("Cannot modify another user's notification.");
        n.setReadFlag(true);
        return notificationRepository.save(n);
    }
}
