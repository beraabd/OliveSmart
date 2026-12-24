package com.olivesmart.dto;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String role
) {
}
