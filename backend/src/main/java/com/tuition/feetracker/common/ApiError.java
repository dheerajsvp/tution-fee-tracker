package com.tuition.feetracker.common;

import java.time.Instant;

import org.springframework.http.HttpStatus;

/** The one JSON shape every error response uses. */
public record ApiError(Instant timestamp, int status, String error, String message, String path) {

    public static ApiError of(HttpStatus status, String message, String path) {
        return new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, path);
    }
}
