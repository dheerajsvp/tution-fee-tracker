package com.tuition.feetracker.due;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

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
}
