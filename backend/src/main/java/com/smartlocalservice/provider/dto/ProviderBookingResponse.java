package com.smartlocalservice.provider.dto;

import java.time.Instant;

/** lld.md §3.4 provider booking-queue item. */
public record ProviderBookingResponse(Long id, Long listingId, String listingTitle,
                                      Long receiverId, String receiverName, String receiverPhone, String status,
                                      String address, String description,
                                      Double latitude, Double longitude, Double distanceKm,
                                      Instant requestedAt) {
}
