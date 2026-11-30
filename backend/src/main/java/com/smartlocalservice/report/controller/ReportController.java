package com.smartlocalservice.report.controller;

import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.common.security.CurrentUser;
import com.smartlocalservice.common.security.UserPrincipal;
import com.smartlocalservice.report.dto.ReportRequest;
import com.smartlocalservice.report.dto.ReportResponse;
import com.smartlocalservice.report.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** lld.md §3.6 — report endpoints (any authenticated user). */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public ResponseEntity<ReportService.ReportSubmitted> submit(@CurrentUser UserPrincipal principal,
                                                                @Valid @RequestBody ReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.submit(principal.id(), request));
    }

    @GetMapping
    public ResponseEntity<PageResponse<ReportResponse>> listOwn(@CurrentUser UserPrincipal principal,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.listOwn(principal.id(), page, size));
    }
}
