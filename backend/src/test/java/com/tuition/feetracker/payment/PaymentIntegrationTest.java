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
import com.tuition.feetracker.support.TestData;

/**
 * Real database, with its OWN data (see TestData), so it does not depend on the seed or on payments you have
 * recorded in the app. Each test gets fresh, unpaid dues for one pupil in a month nothing else uses:
 *   an 800.00 due, a 1200.00 due, and a 1200.00 due that already has payments of 700 and 300.
 */
@SpringBootTest
class PaymentIntegrationTest {

    @Autowired private PaymentService service;
    @Autowired private JdbcTemplate jdbc;

    private TestData data;
    private long due800, due1200;
    private long firstPaymentOnSettledDue, lastPaymentOnSettledDue;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
        long batch = data.batch("Batch", "800.00", true);
        long pupil = data.student("Pupil", true);
        due800 = data.due(pupil, batch, LocalDate.of(2098, 7, 1), "800.00");
        due1200 = data.due(pupil, batch, LocalDate.of(2098, 8, 1), "1200.00");

        long settled = data.due(pupil, batch, LocalDate.of(2098, 9, 1), "1200.00");
        firstPaymentOnSettledDue = data.payment(settled, "700.00", "2098-09-04", "CASH");
        lastPaymentOnSettledDue = data.payment(settled, "300.00", "2098-09-18", "CASH");
    }

    @AfterEach
    void tearDown() {
        data.cleanUp();
    }

    @Test
    void partialPaymentsThenPayingTheRestSettlesTheDue() {
        PaymentResponse first = service.record(pay(due800, "400.00"));
        PaymentResponse second = service.record(pay(due800, "300.00"));

        assertEquals(new BigDecimal("400.00"), first.balance().outstanding());
        assertEquals(new BigDecimal("100.00"), second.balance().outstanding());
        assertEquals(DueStatus.PARTIAL, second.balance().status());

        // 200 is more than the 100 left: rejected, and nothing is stored
        assertThrows(ConflictException.class, () -> service.record(pay(due800, "200.00")));
        assertEquals(2, paymentCount(due800));

        PaymentResponse last = service.record(pay(due800, "100.00"));
        assertEquals(DueStatus.PAID, last.balance().status());
        assertEquals(new BigDecimal("0.00"), last.balance().outstanding());
        assertThrows(ConflictException.class, () -> service.record(pay(due800, "0.01")));   // fully paid now
    }

    @Test
    void theDatabaseSumMatchesWhatTheApiReported() {
        service.record(pay(due800, "250.50"));
        service.record(pay(due800, "100.25"));

        BigDecimal stored = jdbc.queryForObject("select sum(amount) from payments where due_id = ?", BigDecimal.class, due800);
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
                service.record(pay(due1200, "1200.00"));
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
        BigDecimal stored = jdbc.queryForObject("select sum(amount) from payments where due_id = ?", BigDecimal.class, due1200);
        assertEquals(new BigDecimal("1200.00"), stored);   // never 2400
    }

    @Test
    void receiptsShowTheBalanceAsItWasAtEachPayment() {
        // the settled due (1200) was paid in two parts, 700 and then 300
        ReceiptResponse first = service.receipt(firstPaymentOnSettledDue);
        ReceiptResponse second = service.receipt(lastPaymentOnSettledDue);

        assertEquals(new BigDecimal("700.00"), first.amountPaid());
        assertEquals(new BigDecimal("700.00"), first.paidSoFar());
        assertEquals(new BigDecimal("500.00"), first.balanceRemaining());
        assertEquals(DueStatus.PARTIAL, first.status());

        assertEquals(new BigDecimal("1000.00"), second.paidSoFar());
        assertEquals(new BigDecimal("200.00"), second.balanceRemaining());
        assertEquals(new BigDecimal("1200.00"), second.totalDue());
        assertEquals(TestData.PREFIX + "Pupil", second.studentName());
        assertEquals(TestData.PREFIX + "Batch", second.batchName());
        assertEquals("2098-09", second.month().toString());
        assertEquals(String.format("RCP-%06d", lastPaymentOnSettledDue), second.receiptNumber());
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
