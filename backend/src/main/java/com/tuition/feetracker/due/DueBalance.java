package com.tuition.feetracker.due;

import java.math.BigDecimal;

/**
 * The ONE place where outstanding balance and status are calculated:
 *     outstanding = due amount - total paid
 * Payments, receipts and reports all go through DueBalance.of(...), so the rule cannot drift apart.
 * The server always calculates this; the client is never trusted to send a balance.
 */
public record DueBalance(BigDecimal dueAmount, BigDecimal paid, BigDecimal outstanding, DueStatus status) {

    public static DueBalance of(BigDecimal dueAmount, BigDecimal paid) {
        BigDecimal amount = dueAmount.setScale(2);
        BigDecimal totalPaid = paid.setScale(2);
        return new DueBalance(amount, totalPaid, amount.subtract(totalPaid), statusOf(amount, totalPaid));
    }

    private static DueStatus statusOf(BigDecimal amount, BigDecimal paid) {
        if (paid.signum() == 0) {
            return DueStatus.PENDING;
        }
        return paid.compareTo(amount) >= 0 ? DueStatus.PAID : DueStatus.PARTIAL;
    }
}
