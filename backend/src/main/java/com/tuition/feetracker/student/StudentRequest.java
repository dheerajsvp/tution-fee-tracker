package com.tuition.feetracker.student;

import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body for creating and updating a student.
 * batchIds is the full list of batches the student attends (at least one).
 * "active" is optional: new students default to active, updates keep the current value.
 */
public record StudentRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) String parentName,
        @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "must be a valid phone number") String parentPhone,
        @Email @Size(max = 150) String parentEmail,
        @NotEmpty(message = "must contain at least one batch id") List<Long> batchIds,
        Boolean active) {
}
