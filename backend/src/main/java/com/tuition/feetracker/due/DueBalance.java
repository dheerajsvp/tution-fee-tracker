package com.tuition.feetracker.due;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The ONE place where outstanding balance and status are calculated:
 *     outstanding = due amount - total paid
 * Payments, receipts and reports all go through DueBalance.of(...), so the rule cannot drift apart.
 * The server always calculates this; the client is never trusted to send a balance.
 */
public record DueBalance(BigDecimal dueAmount, BigDecimal paid, BigDecimal outstanding, DueStatus status) {

    /** Assumption: every due is payable by the 10th of its month. */
    public static final int DUE_DAY_OF_MONTH = 10;

    /** The due date of a due whose month is stored as the 1st of the month. */
    public static LocalDate dueDateOf(LocalDate month) {
        return month.withDayOfMonth(DUE_DAY_OF_MONTH);
    }

    /** Overdue = something is still owed AND the due date has passed (the 10th itself is not yet overdue). */
    public boolean isOverdue(LocalDate month, LocalDate today) {
        return outstanding.signum() > 0 && today.isAfter(dueDateOf(month));
    }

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
