package com.smartlocalservice.provider.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** lld.md §3.4 ListingResponse shape. */
public record ListingResponse(Long id, String category, String categoryDisplayName, String title,
                              String description, BigDecimal price, String priceUnit,
                              boolean isActive, Instant createdAt) {
}
