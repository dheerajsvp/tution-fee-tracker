package com.tuition.feetracker.auth;

import com.tuition.feetracker.user.User;

/** What the API returns about a user. It deliberately has no password field. */
public record UserResponse(Long id, String username, String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole().name());
    }
}
