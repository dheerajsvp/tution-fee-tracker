package com.tuition.feetracker.due;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class DueBalanceTest {

    @Test
    void nothingPaidIsPending() {
        DueBalance balance = DueBalance.of(new BigDecimal("1000"), BigDecimal.ZERO);

        assertEquals(DueStatus.PENDING, balance.status());
        assertEquals(new BigDecimal("1000.00"), balance.outstanding());
    }

    @Test
    void somePaidIsPartialAndOutstandingIsTheDifference() {
        DueBalance balance = DueBalance.of(new BigDecimal("1000.00"), new BigDecimal("700.00"));

        assertEquals(DueStatus.PARTIAL, balance.status());
        assertEquals(new BigDecimal("300.00"), balance.outstanding());
    }

    @Test
    void everythingPaidIsPaidWithZeroOutstanding() {
        DueBalance balance = DueBalance.of(new BigDecimal("1000.00"), new BigDecimal("1000.00"));

        assertEquals(DueStatus.PAID, balance.status());
        assertEquals(new BigDecimal("0.00"), balance.outstanding());
    }

    @Test
    void oneRupeeShortIsStillPartial() {
        assertEquals(DueStatus.PARTIAL, DueBalance.of(new BigDecimal("1000.00"), new BigDecimal("999.99")).status());
    }

    // ---- overdue rule: something still owed AND the 10th of the month has passed ----

    private static final LocalDate NOVEMBER = LocalDate.of(2026, 11, 1);

    @Test
    void dueDateIsTheTenthOfTheMonth() {
        assertEquals(LocalDate.of(2026, 11, 10), DueBalance.dueDateOf(NOVEMBER));
    }

    @Test
    void notOverdueUpToAndIncludingTheTenth() {
        DueBalance unpaid = DueBalance.of(new BigDecimal("1000"), BigDecimal.ZERO);

        assertFalse(unpaid.isOverdue(NOVEMBER, LocalDate.of(2026, 11, 5)));
        assertFalse(unpaid.isOverdue(NOVEMBER, LocalDate.of(2026, 11, 10)));   // the 10th itself is still on time
    }

    @Test
    void overdueFromTheEleventhWhileSomethingIsOwed() {
        DueBalance partial = DueBalance.of(new BigDecimal("1000"), new BigDecimal("400"));

        assertTrue(partial.isOverdue(NOVEMBER, LocalDate.of(2026, 11, 11)));
        assertTrue(partial.isOverdue(NOVEMBER, LocalDate.of(2027, 3, 1)));
    }

    @Test
    void aFullyPaidDueIsNeverOverdue() {
        DueBalance paid = DueBalance.of(new BigDecimal("1000"), new BigDecimal("1000"));

        assertFalse(paid.isOverdue(NOVEMBER, LocalDate.of(2027, 3, 1)));
    }
}
