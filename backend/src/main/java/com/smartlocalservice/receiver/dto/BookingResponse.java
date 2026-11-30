package com.smartlocalservice.receiver.dto;

import java.time.Instant;

/** Full booking view for the receiver (lld.md §3.5). */
public record BookingResponse(Long id, Long listingId, String listingTitle,
                              Long providerId, String providerName, String providerPhotoPath,
                              String status, String address, String description,
                              Double latitude, Double longitude, Double distanceKm,
                              Instant requestedAt, Instant respondedAt, Instant completedAt,
                              String rejectReason, String providerPhone) {
}
