package com.smartlocalservice.auth.dto;

public record AuthResponse(Long userId, String email, String status, String message) {
}
