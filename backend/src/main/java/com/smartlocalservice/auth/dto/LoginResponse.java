package com.smartlocalservice.auth.dto;

/** lld.md §3.2 login response shape. */
public record LoginResponse(String token, String tokenType, long expiresInSeconds, UserInfo user) {

    public record UserInfo(Long id, String name, String email, String role, String status,
                           String photoPath, String category) {
    }
}
