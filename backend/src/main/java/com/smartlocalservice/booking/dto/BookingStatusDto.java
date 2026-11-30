package com.smartlocalservice.booking.dto;

/** Shared action-response shape for accept/reject/complete/cancel (lld.md §3.4). */
public record BookingStatusDto(Long bookingId, String status, String message) {
}
