package com.tuition.feetracker.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.tuition.feetracker.common.ConflictException;
import com.tuition.feetracker.due.DueStatus;

/**
 * Real database + seed data. It uses seeded dues that have no payments yet:
 *   due 5 = 800.00 (Kabir, Spoken English)    due 8 = 1200.00 (Rohan, Science)
 * and deletes the payments it creates, because the service commits for real.
 */
@SpringBootTest
class PaymentIntegrationTest {

    private static final long DUE_800 = 5L;
    private static final long DUE_1200 = 8L;

    @Autowired private PaymentService service;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void cleanUp() {
        jdbc.update("delete from payments where due_id in (?, ?)", DUE_800, DUE_1200);
    }

    @Test
    void partialPaymentsThenPayingTheRestSettlesTheDue() {
        PaymentResponse first = service.record(pay(DUE_800, "400.00"));
        PaymentResponse second = service.record(pay(DUE_800, "300.00"));

        assertEquals(new BigDecimal("400.00"), first.balance().outstanding());
        assertEquals(new BigDecimal("100.00"), second.balance().outstanding());
        assertEquals(DueStatus.PARTIAL, second.balance().status());

        // 200 is more than the 100 left: rejected, and nothing is stored
        assertThrows(ConflictException.class, () -> service.record(pay(DUE_800, "200.00")));
        assertEquals(2, paymentCount(DUE_800));

        PaymentResponse last = service.record(pay(DUE_800, "100.00"));
        assertEquals(DueStatus.PAID, last.balance().status());
        assertEquals(new BigDecimal("0.00"), last.balance().outstanding());
        assertThrows(ConflictException.class, () -> service.record(pay(DUE_800, "0.01")));   // fully paid now
    }

    @Test
    void theDatabaseSumMatchesWhatTheApiReported() {
        service.record(pay(DUE_800, "250.50"));
        service.record(pay(DUE_800, "100.25"));

        BigDecimal stored = jdbc.queryForObject("select sum(amount) from payments where due_id = ?", BigDecimal.class, DUE_800);
        assertEquals(new BigDecimal("350.75"), stored);
        assertEquals(new BigDecimal("449.25"), new BigDecimal("800.00").subtract(stored));
    }

    @Test
    void twoSimultaneousFullPaymentsCannotOverpayTheDue() throws Exception {
        // Both requests try to pay the whole 1200 at the same moment. Only one may succeed.
        CountDownLatch startTogether = new CountDownLatch(1);
        Callable<Boolean> payAll = () -> {
            startTogether.await();
            try {
                service.record(pay(DUE_1200, "1200.00"));
                return true;
            } catch (ConflictException e) {
                return false;
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Boolean>> results = List.of(pool.submit(payAll), pool.submit(payAll));
            startTogether.countDown();
            long succeeded = 0;
            for (Future<Boolean> result : results) {
                if (get(result)) {
                    succeeded++;
                }
            }
            assertEquals(1, succeeded, "exactly one of the two simultaneous payments may be accepted");
        } finally {
            pool.shutdown();
        }
        BigDecimal stored = jdbc.queryForObject("select sum(amount) from payments where due_id = ?", BigDecimal.class, DUE_1200);
        assertEquals(new BigDecimal("1200.00"), stored);   // never 2400
    }

    @Test
    void receiptsShowTheBalanceAsItWasAtEachPayment() {
        // seed: due 2 (1200) was paid in two parts, 700 and then 300
        List<Long> paymentIds = jdbc.queryForList("select id from payments where due_id = 2 order by id", Long.class);

        ReceiptResponse first = service.receipt(paymentIds.get(0));
        ReceiptResponse second = service.receipt(paymentIds.get(1));

        assertEquals(new BigDecimal("700.00"), first.amountPaid());
        assertEquals(new BigDecimal("700.00"), first.paidSoFar());
        assertEquals(new BigDecimal("500.00"), first.balanceRemaining());
        assertEquals(DueStatus.PARTIAL, first.status());

        assertEquals(new BigDecimal("1000.00"), second.paidSoFar());
        assertEquals(new BigDecimal("200.00"), second.balanceRemaining());
        assertEquals(new BigDecimal("1200.00"), second.totalDue());
        assertEquals("Aarav Sharma", second.studentName());
        assertEquals("Science Class 9", second.batchName());
        assertEquals("2026-11", second.month().toString());
        assertEquals(String.format("RCP-%06d", paymentIds.get(1)), second.receiptNumber());
    }

    private static PaymentRequest pay(long dueId, String amount) {
        return new PaymentRequest(dueId, new BigDecimal(amount), LocalDate.now(), PaymentMode.UPI);
    }

    private long paymentCount(long dueId) {
        Long count = jdbc.queryForObject("select count(*) from payments where due_id = ?", Long.class, dueId);
        return count == null ? 0 : count;
    }

    private static boolean get(Future<Boolean> future) throws InterruptedException, ExecutionException {
        return future.get();
    }
}
