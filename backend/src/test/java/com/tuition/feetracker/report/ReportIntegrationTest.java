package com.tuition.feetracker.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.tuition.feetracker.common.PageResponse;
import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.DueStatus;
import com.tuition.feetracker.support.TestData;

/**
 * Runs the real SQL against a database. It builds its OWN data in May 2098 (a month nothing else uses), so it does not
 * depend on the seed data and ignores whatever else is in the database.
 *
 * May 2098:           due   paid   left
 *   Asha  / Batch A   1000  1000   0     PAID    (not in the pending report)
 *   Asha  / Batch B    500   200   300   PARTIAL (two payments of 100)
 *   Bala  / Batch A   1000     0   1000  PENDING
 *   Chitra/ Batch B    500   500   0     PAID    (Chitra is inactive)
 *   Bala  / Batch B    500   100   400   PARTIAL
 * June 2098:  Bala / Batch A 1000, unpaid.
 * So May: due 3500, collected 1800, pending 1700, spread over 3 pending dues.
 */
@SpringBootTest
class ReportIntegrationTest {

    private static final YearMonth MAY = YearMonth.of(2098, 5);

    @Autowired private ReportService reportService;
    @Autowired private JdbcTemplate jdbc;

    private TestData data;
    private long batchA, batchB, asha, bala;
    private long ashaB, balaA, balaB, ashaPaidA;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
        batchA = data.batch("Batch A", "1000.00", true);
        batchB = data.batch("Batch B", "500.00", true);
        asha = data.student("Asha", true);
        bala = data.student("Bala", true);
        long chitra = data.student("Chitra", false);

        LocalDate may = LocalDate.of(2098, 5, 1);
        ashaPaidA = data.due(asha, batchA, may, "1000.00");
        data.payment(ashaPaidA, "1000.00", "2098-05-03", "UPI");

        ashaB = data.due(asha, batchB, may, "500.00");
        data.payment(ashaB, "100.00", "2098-05-04", "CASH");
        data.payment(ashaB, "100.00", "2098-05-20", "CASH");

        balaA = data.due(bala, batchA, may, "1000.00");

        long chitraB = data.due(chitra, batchB, may, "500.00");
        data.payment(chitraB, "500.00", "2098-05-05", "BANK");

        balaB = data.due(bala, batchB, may, "500.00");
        data.payment(balaB, "100.00", "2098-05-06", "CARD");

        data.due(bala, batchA, LocalDate.of(2098, 6, 1), "1000.00");
    }

    @AfterEach
    void tearDown() {
        data.cleanUp();
    }

    @Test
    void pendingReportListsOnlyDuesWithSomethingOutstanding() {
        PageResponse<DueRow> report = reportService.pendingDues(MAY, null, null, 0, 50);

        assertEquals(3, report.totalElements());   // 5 May dues, 2 of them fully paid
        assertEquals(List.of(ashaB, balaA, balaB), report.content().stream().map(DueRow::dueId).toList());   // by student, then batch
        assertTrue(report.content().stream().allMatch(row -> row.outstanding().signum() > 0));
        assertTrue(report.content().stream().noneMatch(row -> row.status() == DueStatus.PAID));
    }

    @Test
    void outstandingIsDueMinusPaidForEachRow() {
        List<DueRow> rows = reportService.pendingDues(MAY, null, null, 0, 50).content();

        for (DueRow row : rows) {
            assertEquals(row.dueAmount().subtract(row.paid()), row.outstanding());
        }
        DueRow partial = rows.stream().filter(row -> row.dueId() == ashaB).findFirst().orElseThrow();
        assertEquals(new BigDecimal("200.00"), partial.paid());          // 100 + 100
        assertEquals(new BigDecimal("300.00"), partial.outstanding());
        assertEquals(DueStatus.PARTIAL, partial.status());
        DueRow untouched = rows.stream().filter(row -> row.dueId() == balaA).findFirst().orElseThrow();
        assertEquals(DueStatus.PENDING, untouched.status());
        assertEquals(new BigDecimal("1000.00"), untouched.outstanding());
    }

    @Test
    void reportAndDashboardAgreeExactly() {
        List<DueRow> rows = reportService.pendingDues(MAY, null, null, 0, 50).content();
        BigDecimal reportTotal = rows.stream().map(DueRow::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add);

        DashboardResponse dashboard = reportService.dashboard(MAY);

        assertEquals(new BigDecimal("3500.00"), dashboard.totalDue());
        assertEquals(new BigDecimal("1800.00"), dashboard.collected());
        assertEquals(new BigDecimal("1700.00"), dashboard.pending());
        assertEquals(dashboard.pending(), reportTotal.setScale(2), "dashboard pending must equal the sum of the report");
    }

    @Test
    void perBatchDashboardSplitsTheMonthCorrectly() {
        List<BatchDashboardRow> rows = reportService.dashboardByBatch(MAY);

        assertEquals(2, rows.size());
        // Batch A: dues 1000 + 1000, one paid in full. Batch B: dues 3 x 500, payments 100 + 100 on one, 500 on another, 100 on the third
        // (Batch B's due with two payments would be counted twice by a careless join)
        BatchDashboardRow a = rows.get(0);   // Batch A owes more (1000) than Batch B (700), so it comes first
        assertEquals(batchA, a.batchId());
        assertEquals(new BigDecimal("2000.00"), a.totalDue());
        assertEquals(new BigDecimal("1000.00"), a.collected());
        assertEquals(new BigDecimal("1000.00"), a.pending());
        BatchDashboardRow b = rows.get(1);
        assertEquals(batchB, b.batchId());
        assertEquals(new BigDecimal("1500.00"), b.totalDue());
        assertEquals(new BigDecimal("800.00"), b.collected());
        assertEquals(new BigDecimal("700.00"), b.pending());
    }

    @Test
    void perBatchRowsAddUpToTheMainDashboard() {
        DashboardResponse dashboard = reportService.dashboard(MAY);
        List<BatchDashboardRow> rows = reportService.dashboardByBatch(MAY);

        assertEquals(dashboard.totalDue(), sum(rows, BatchDashboardRow::totalDue));
        assertEquals(dashboard.collected(), sum(rows, BatchDashboardRow::collected));
        assertEquals(dashboard.pending(), sum(rows, BatchDashboardRow::pending));
    }

    @Test
    void perBatchDashboardShowsAFullyPaidBatchLastAndAMonthWithoutDuesAsEmpty() {
        long batchC = data.batch("Batch C", "300.00", true);
        LocalDate july = LocalDate.of(2098, 7, 1);
        long paidInFull = data.due(asha, batchC, july, "300.00");
        data.payment(paidInFull, "300.00", "2098-07-02", "CASH");
        data.due(bala, batchA, july, "1000.00");   // unpaid

        List<BatchDashboardRow> rows = reportService.dashboardByBatch(YearMonth.of(2098, 7));

        assertEquals(List.of(batchA, batchC), rows.stream().map(BatchDashboardRow::batchId).toList());   // owing batch first
        assertEquals(new BigDecimal("0.00"), rows.get(1).pending());
        assertTrue(reportService.dashboardByBatch(YearMonth.of(2097, 1)).isEmpty());
    }

    private static BigDecimal sum(List<BatchDashboardRow> rows, java.util.function.Function<BatchDashboardRow, BigDecimal> field) {
        return rows.stream().map(field).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void filtersByBatchAndByStudent() {
        // Batch A in May: only Bala's due is unpaid (Asha's is paid in full)
        assertEquals(List.of(balaA), reportService.pendingDues(MAY, batchA, null, 0, 50).content().stream().map(DueRow::dueId).toList());
        // Bala in May: his two unpaid dues
        assertEquals(List.of(balaA, balaB), reportService.pendingDues(MAY, null, bala, 0, 50).content().stream().map(DueRow::dueId).toList());
        // both filters together
        assertEquals(List.of(balaB), reportService.pendingDues(MAY, batchB, bala, 0, 50).content().stream().map(DueRow::dueId).toList());
        // a combination with nothing in it: Asha owes nothing in Batch A
        assertEquals(0, reportService.pendingDues(MAY, batchA, asha, 0, 50).totalElements());
    }

    @Test
    void withoutAMonthTheReportCoversEveryMonth() {
        // Bala owes in May (two dues) and in June (one due)
        PageResponse<DueRow> all = reportService.pendingDues(null, null, bala, 0, 50);

        assertEquals(3, all.totalElements());
        assertEquals(List.of("2098-05", "2098-05", "2098-06"), all.content().stream().map(row -> row.month().toString()).toList());
        assertEquals(0, reportService.pendingDues(YearMonth.of(2097, 1), null, bala, 0, 50).totalElements());
    }

    @Test
    void pagingSplitsTheRowsAndKeepsTheTotal() {
        PageResponse<DueRow> page0 = reportService.pendingDues(MAY, null, null, 0, 2);
        PageResponse<DueRow> page1 = reportService.pendingDues(MAY, null, null, 1, 2);

        assertEquals(2, page0.content().size());
        assertEquals(3, page0.totalElements());
        assertEquals(2, page0.totalPages());
        assertEquals(1, page1.content().size());   // 3 rows = 2 + 1
    }

    @Test
    void aMonthWithoutDuesGivesZeros() {
        DashboardResponse dashboard = reportService.dashboard(YearMonth.of(2097, 1));

        assertEquals(new BigDecimal("0.00"), dashboard.totalDue());
        assertEquals(new BigDecimal("0.00"), dashboard.pending());
    }

    @Test
    void singleDueShowsPaidPartialAndUntouchedBalances() {
        DueRow paid = reportService.dueDetails(ashaPaidA);
        DueRow partial = reportService.dueDetails(ashaB);
        DueRow untouched = reportService.dueDetails(balaA);

        assertEquals(DueStatus.PAID, paid.status());
        assertEquals(new BigDecimal("0.00"), paid.outstanding());
        assertEquals(DueStatus.PARTIAL, partial.status());
        assertEquals(new BigDecimal("300.00"), partial.outstanding());
        assertEquals(TestData.PREFIX + "Asha", partial.studentName());
        assertEquals(DueStatus.PENDING, untouched.status());
        assertEquals(new BigDecimal("1000.00"), untouched.outstanding());
    }

    @Test
    void singleDueThatDoesNotExistIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> reportService.dueDetails(999999999L));
    }

    @Test
    void monthsWithDuesListsEachMonthOnceNewestFirst() {
        List<YearMonth> months = reportService.monthsWithDues();   // the test data has dues in May and June 2098

        assertTrue(months.contains(YearMonth.of(2098, 5)));
        assertTrue(months.contains(YearMonth.of(2098, 6)));
        assertTrue(months.indexOf(YearMonth.of(2098, 6)) < months.indexOf(YearMonth.of(2098, 5)), "newest month first");
        assertEquals(months.size(), months.stream().distinct().count(), "no month twice");
    }
}
