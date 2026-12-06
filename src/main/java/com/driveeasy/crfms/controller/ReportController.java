package com.driveeasy.crfms.controller;

import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.service.ReportService;
import com.driveeasy.crfms.util.RoleGuard;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;
    private final RoleGuard roleGuard;

    public ReportController(ReportService reportService, RoleGuard roleGuard) {
        this.reportService = reportService; this.roleGuard = roleGuard;
    }

    @GetMapping("/analytics")
    public Map<String, Object> analytics(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.ADMIN, Role.FLEET_MANAGER);
        return reportService.buildAnalyticsReport(branchScopeFor(actor));
    }

    @GetMapping("/export-csv")
    public ResponseEntity<String> exportCsv(HttpSession session) {
        User actor = roleGuard.requireRoles(session, Role.ADMIN, Role.FLEET_MANAGER);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=driveeasy_report.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(reportService.exportCsvReport(branchScopeFor(actor)));
    }

    /**
     * Admin sees the whole company (null scope). A Fleet Manager is always pinned to the branch he belongs to;
     * the scope comes from the authenticated session, never from a request parameter, so it cannot be widened.
     */
    private Long branchScopeFor(User actor) {
        if (actor.getRole() != Role.FLEET_MANAGER) return null;
        if (actor.getBranch() == null) {
            throw new SecurityException("Fleet Manager is not assigned to any branch.");
        }
        return actor.getBranch().getId();
    }
}
