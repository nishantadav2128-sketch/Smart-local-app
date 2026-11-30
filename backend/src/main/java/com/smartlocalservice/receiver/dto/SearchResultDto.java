package com.smartlocalservice.receiver.dto;

import java.math.BigDecimal;

/** lld.md §3.5 search result item (one per active listing of nearby providers). */
public record SearchResultDto(Long listingId, String listingTitle, BigDecimal price, String priceUnit,
                              Long providerId, String providerName, String providerPhotoPath,
                              String category, String categoryDisplayName,
                              BigDecimal ratingAvg, Integer ratingCount, Integer jobCount,
                              double distanceKm,
                              Double providerLatitude, Double providerLongitude) {
}
