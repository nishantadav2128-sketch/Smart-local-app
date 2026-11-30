package com.smartlocalservice.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** lld.md §3.8 admin user-list item. */
public record AdminUserDto(Long id, String name, String email, String role, String status,
                           String category, Instant createdAt, Integer jobCount,
                           BigDecimal ratingAvg, long reportsReceived) {
}
