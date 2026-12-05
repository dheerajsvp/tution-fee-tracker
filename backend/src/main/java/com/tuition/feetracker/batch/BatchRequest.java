package com.tuition.feetracker.batch;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body for creating and updating a batch. "active" is optional: new batches default to active, updates keep the current value. */
public record BatchRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) String subject,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal monthlyFee,
        Boolean active) {
}
