package com.tuition.feetracker.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        // BCrypt only uses the first 72 bytes, so longer passwords are rejected
        @NotBlank @Size(min = 8, max = 72) String password) {
}
