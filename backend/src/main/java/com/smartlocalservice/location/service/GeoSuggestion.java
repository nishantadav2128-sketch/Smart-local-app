package com.smartlocalservice.location.service;

import java.math.BigDecimal;

/** Provider row within radius, produced by the A2.4 Haversine native query. */
public record GeoSuggestion(Long providerId, Long userId, String providerName, String providerPhotoPath,
                            String category, BigDecimal ratingAvg, Integer ratingCount,
                            Integer jobCount, double distanceKm,
                            double latitude, double longitude) {
}
