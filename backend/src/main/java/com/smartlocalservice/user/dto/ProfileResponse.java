package com.smartlocalservice.user.dto;

import java.math.BigDecimal;

/** lld.md §3.3 profile response shape; role-specific fields nullable. */
public record ProfileResponse(Long id, String name, String email, String role, String status,
                              String bio, String photoPath, String category,
                              Double latitude, Double longitude, String address,
                              BigDecimal ratingAvg, Integer ratingCount, Integer jobCount,
                              Integer servicesReceivedCount, String phone) {
}
