package com.olivesmart.dto;

public record AuthResponse(
        String token,
        UserResponse user
) {
}
