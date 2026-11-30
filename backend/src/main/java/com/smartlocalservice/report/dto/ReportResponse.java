package com.smartlocalservice.report.dto;

import java.time.Instant;

/** Report view; admin queue shape per lld.md §3.8. */
public record ReportResponse(Long id, String reporterName, Long targetUserId, String targetUserName,
                             String targetUserRole, String reason, String status,
                             String resolutionNote, Instant createdAt) {
}
