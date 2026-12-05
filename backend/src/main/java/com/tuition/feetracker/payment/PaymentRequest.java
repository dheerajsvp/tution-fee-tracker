package com.tuition.feetracker.payment;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

public record PaymentRequest(
        @NotNull Long dueId,
        @NotNull @DecimalMin(value = "0.00", inclusive = false, message = "must be greater than 0")
        @Digits(integer = 8, fraction = 2) BigDecimal amount,
        @NotNull @PastOrPresent(message = "cannot be in the future") LocalDate paidOn,
        @NotNull PaymentMode mode) {
}
