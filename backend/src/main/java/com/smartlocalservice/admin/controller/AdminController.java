package com.smartlocalservice.admin.controller;

import com.smartlocalservice.admin.dto.AnalyticsSummaryDto;
import com.smartlocalservice.admin.dto.AdminUserDto;
import com.smartlocalservice.admin.dto.DismissUserRequest;
import com.smartlocalservice.admin.dto.ReportReviewRequest;
import com.smartlocalservice.admin.service.AdminService;
import com.smartlocalservice.admin.service.AnalyticsService;
import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.report.dto.ReportResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** lld.md §3.8 — admin endpoints (ADMIN role). */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final AnalyticsService analyticsService;

    public AdminController(AdminService adminService, AnalyticsService analyticsService) {
        this.adminService = adminService;
        this.analyticsService = analyticsService;
    }

    @GetMapping("/users")
    public ResponseEntity<PageResponse<AdminUserDto>> users(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.listUsers(role, status, category, page, size));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<AdminService.UserDetail> userDetail(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getUserDetail(id));
    }

    @GetMapping("/analytics/summary")
    public ResponseEntity<AnalyticsSummaryDto> analyticsSummary() {
        return ResponseEntity.ok(analyticsService.summary());
    }

    @GetMapping("/analytics/bookings")
    public ResponseEntity<List<AnalyticsService.BookingTrendItem>> analyticsBookings(
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        return ResponseEntity.ok(analyticsService.bookingsTrend(from, to));
    }

    @GetMapping("/reports")
    public ResponseEntity<PageResponse<ReportResponse>> reports(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.listReports(status, page, size));
    }

    @PostMapping("/users/{id}/dismiss")
    public ResponseEntity<AdminService.Dismissed> dismiss(@PathVariable Long id,
                                                          @Valid @RequestBody DismissUserRequest request) {
        // admin id resolved from security context by service via report resolution
        Long adminId = currentAdminId();
        return ResponseEntity.ok(adminService.dismissUser(adminId, id, request.getAction(), request.getReason()));
    }

    @PostMapping("/users/{id}/reinstate")
    public ResponseEntity<AdminService.Dismissed> reinstate(@PathVariable Long id,
                                                            @RequestBody(required = false) java.util.Map<String, String> body) {
        String reason = body == null ? null : body.get("reason");
        return ResponseEntity.ok(adminService.reinstate(id, reason));
    }

    @PostMapping("/reports/{id}/resolve")
    public ResponseEntity<AdminService.ReportReviewed> resolveReport(@PathVariable Long id,
                                                                     @Valid @RequestBody ReportReviewRequest request) {
        Long adminId = currentAdminId();
        return ResponseEntity.ok(adminService.resolveReport(adminId, id, request.getAction(), request.getNote()));
    }

    private Long currentAdminId() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof com.smartlocalservice.common.security.UserPrincipal p) {
            return p.id();
        }
        throw new IllegalStateException("No authenticated principal");
    }
}
