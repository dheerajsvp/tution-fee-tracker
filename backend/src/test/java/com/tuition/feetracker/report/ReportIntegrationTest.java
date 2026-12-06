package com.tuition.feetracker.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.tuition.feetracker.common.PageResponse;
import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.DueStatus;

/**
 * Runs the real SQL against the seed data. Seed, November 2026: 11 dues totalling 13200.00,
 * 6400.00 paid, so 6800.00 outstanding spread over 8 unpaid or partly paid dues.
 * Read-only, so it leaves nothing behind.
 */
@SpringBootTest
class ReportIntegrationTest {

    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);

    @Autowired private ReportService reportService;

    @Test
    void pendingReportListsOnlyDuesWithSomethingOutstanding() {
        PageResponse<DueRow> report = reportService.pendingDues(NOVEMBER, null, null, 0, 50);

        assertEquals(8, report.totalElements());   // 11 November dues, 3 of them fully paid
        assertTrue(report.content().stream().allMatch(r -> r.outstanding().signum() > 0));
        assertTrue(report.content().stream().noneMatch(r -> r.status().name().equals("PAID")));
    }

    @Test
    void outstandingIsDueMinusPaidForEachRow() {
        List<DueRow> rows = reportService.pendingDues(NOVEMBER, null, null, 0, 50).content();

        for (DueRow row : rows) {
            assertEquals(row.dueAmount().subtract(row.paid()), row.outstanding());
        }
        // Aarav's Science due: 1200, paid 700 + 300, so 200 left (the partial payments example from the seed)
        DueRow aarav = rows.stream().filter(r -> r.dueId() == 2L).findFirst().orElseThrow();
        assertEquals(new BigDecimal("1000.00"), aarav.paid());
        assertEquals(new BigDecimal("200.00"), aarav.outstanding());
    }

    @Test
    void reportAndDashboardAgreeExactly() {
        List<DueRow> rows = reportService.pendingDues(NOVEMBER, null, null, 0, 50).content();
        BigDecimal reportTotal = rows.stream().map(DueRow::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add);

        DashboardResponse dashboard = reportService.dashboard(NOVEMBER);

        assertEquals(new BigDecimal("13200.00"), dashboard.totalDue());
        assertEquals(new BigDecimal("6400.00"), dashboard.collected());
        assertEquals(new BigDecimal("6800.00"), dashboard.pending());
        assertEquals(dashboard.pending(), reportTotal.setScale(2), "dashboard pending must equal the sum of the report");
    }

    @Test
    void filtersByBatchAndByStudent() {
        // batch 3 (Spoken English): due 5 untouched (800), due 7 fully paid, due 9 partly paid (400 of 800)
        List<DueRow> english = reportService.pendingDues(NOVEMBER, 3L, null, 0, 50).content();
        assertEquals(List.of(5L, 9L), english.stream().map(DueRow::dueId).sorted().toList());

        // student 1 (Aarav): due 1 fully paid, due 2 partly paid; the paid October due is also excluded
        List<DueRow> aarav = reportService.pendingDues(null, null, 1L, 0, 50).content();
        assertEquals(List.of(2L), aarav.stream().map(DueRow::dueId).toList());

        // both filters together
        assertEquals(0, reportService.pendingDues(NOVEMBER, 3L, 1L, 0, 50).totalElements());
    }

    @Test
    void withoutAMonthTheReportCoversEveryMonth() {
        assertEquals(8, reportService.pendingDues(null, null, null, 0, 50).totalElements());   // only November has unpaid dues
        assertEquals(0, reportService.pendingDues(YearMonth.of(2026, 10), null, null, 0, 50).totalElements());   // October is fully paid
    }

    @Test
    void pagingSplitsTheRowsAndKeepsTheTotal() {
        PageResponse<DueRow> page0 = reportService.pendingDues(NOVEMBER, null, null, 0, 3);
        PageResponse<DueRow> page2 = reportService.pendingDues(NOVEMBER, null, null, 2, 3);

        assertEquals(3, page0.content().size());
        assertEquals(8, page0.totalElements());
        assertEquals(3, page0.totalPages());
        assertEquals(2, page2.content().size());   // 8 rows = 3 + 3 + 2
    }

    @Test
    void aMonthWithoutDuesGivesZeros() {
        DashboardResponse dashboard = reportService.dashboard(YearMonth.of(2099, 5));

        assertEquals(new BigDecimal("0.00"), dashboard.totalDue());
        assertEquals(new BigDecimal("0.00"), dashboard.pending());
    }

    @Test
    void singleDueMatchesTheSeedForPaidPartialAndUntouchedDues() {
        DueRow paid = reportService.dueDetails(1L);        // 1500, paid in full
        DueRow partial = reportService.dueDetails(2L);     // 1200, paid 700 + 300
        DueRow untouched = reportService.dueDetails(5L);   // 800, nothing paid

        assertEquals(DueStatus.PAID, paid.status());
        assertEquals(new BigDecimal("0.00"), paid.outstanding());
        assertEquals(DueStatus.PARTIAL, partial.status());
        assertEquals(new BigDecimal("200.00"), partial.outstanding());
        assertEquals("Aarav Sharma", partial.studentName());
        assertEquals(DueStatus.PENDING, untouched.status());
        assertEquals(new BigDecimal("800.00"), untouched.outstanding());
    }

    @Test
    void singleDueThatDoesNotExistIsNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> reportService.dueDetails(999999L));
    }
}
