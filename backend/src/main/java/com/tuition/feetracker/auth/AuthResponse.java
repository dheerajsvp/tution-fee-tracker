package com.tuition.feetracker.auth;

public record AuthResponse(String token, String username, String role) {
}
