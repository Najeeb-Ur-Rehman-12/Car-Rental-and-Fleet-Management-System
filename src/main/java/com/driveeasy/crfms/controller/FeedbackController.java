package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.service.FeedbackService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {
    private final FeedbackService feedbackService;
    private final RoleGuard roleGuard;

    public FeedbackController(FeedbackService feedbackService, RoleGuard roleGuard) {
        this.feedbackService = feedbackService; this.roleGuard = roleGuard;
    }

    @GetMapping
    public List<FeedbackComplaint> all(HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.ADMIN);
        return feedbackService.getAll();
    }

    @GetMapping("/my")
    public List<FeedbackComplaint> mine(HttpSession session) {
        User c = roleGuard.requireRoles(session, Role.CUSTOMER);
        return feedbackService.getByCustomer(c.getId());
    }

    @PostMapping
    public FeedbackComplaint submit(@RequestBody Map<String, Object> body, HttpSession session) {
        User c = roleGuard.requireRoles(session, Role.CUSTOMER);
        Long bookingId = body.get("bookingId") != null && !body.get("bookingId").toString().isBlank()
                ? Long.valueOf(body.get("bookingId").toString()) : null;
        Integer rating = body.get("rating") != null && !body.get("rating").toString().isBlank()
                ? Integer.valueOf(body.get("rating").toString()) : null;
        return feedbackService.submit(
                c.getId(), bookingId,
                body.getOrDefault("entryType", "RATING").toString(),
                rating, body.getOrDefault("comments", "").toString());
    }

    @PostMapping("/{id}/resolve")
    public FeedbackComplaint resolve(@PathVariable Long id, @RequestBody Map<String, String> body, HttpSession session) {
        roleGuard.requireRoles(session, Role.BRANCH_STAFF, Role.ADMIN);
        return feedbackService.resolve(id, body.getOrDefault("resolutionNotes", "Resolved by staff."));
    }
}
