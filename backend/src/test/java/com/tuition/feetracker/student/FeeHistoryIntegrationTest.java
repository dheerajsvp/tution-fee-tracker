package com.tuition.feetracker.student;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.tuition.feetracker.due.DueStatus;
import com.tuition.feetracker.report.PendingDueRow;
import com.tuition.feetracker.report.ReportService;
import com.tuition.feetracker.student.FeeHistoryResponse.DueEntry;

/** Real database with the seed data. Read-only, so it leaves nothing behind. */
@SpringBootTest
class FeeHistoryIntegrationTest {

    @Autowired private FeeHistoryService feeHistoryService;
    @Autowired private ReportService reportService;

    @Test
    void aaravsHistoryListsEveryMonthInOrderWithTheRightBalances() {
        // seed: Oct Maths 1500 (paid), Nov Maths 1500 (paid), Nov Science 1200 (paid 700 + 300)
        FeeHistoryResponse history = feeHistoryService.feeHistory(1L);

        assertEquals("Aarav Sharma", history.studentName());
        List<DueEntry> dues = history.dues();
        assertEquals(List.of("2026-10", "2026-11", "2026-11"), dues.stream().map(d -> d.month().toString()).toList());
        assertEquals(List.of("Maths Class 10", "Maths Class 10", "Science Class 9"),
                dues.stream().map(DueEntry::batchName).toList());

        DueEntry science = dues.get(2);
        assertEquals(new BigDecimal("1200.00"), science.amount());
        assertEquals(new BigDecimal("1000.00"), science.paid());
        assertEquals(new BigDecimal("200.00"), science.outstanding());
        assertEquals(DueStatus.PARTIAL, science.status());
        assertEquals(List.of(new BigDecimal("700.00"), new BigDecimal("300.00")),
                science.payments().stream().map(p -> p.amount()).toList());   // oldest payment first

        assertEquals(new BigDecimal("4200.00"), history.totalDue());
        assertEquals(new BigDecimal("4000.00"), history.totalPaid());
        assertEquals(new BigDecimal("200.00"), history.totalOutstanding());
    }

    @Test
    void anInactiveStudentKeepsTheirHistory() {
        // seed: Neha (id 8) is inactive but still has an unpaid November due, so fee history must survive deactivation
        FeeHistoryResponse history = feeHistoryService.feeHistory(8L);

        assertEquals(false, history.active());
        assertEquals(1, history.dues().size());
        assertEquals(DueStatus.PENDING, history.dues().get(0).status());
        assertEquals(new BigDecimal("1200.00"), history.totalOutstanding());
    }

    @Test
    void historyOutstandingMatchesThePendingReportForTheSameStudent() {
        for (long studentId = 1; studentId <= 8; studentId++) {
            BigDecimal fromHistory = feeHistoryService.feeHistory(studentId).totalOutstanding();
            BigDecimal fromReport = reportService.pendingDues(null, null, studentId, 0, 100).content().stream()
                    .map(PendingDueRow::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);

            assertEquals(fromReport, fromHistory, "student " + studentId + ": history and pending report must agree");
        }
        assertTrue(feeHistoryService.feeHistory(2L).dues().size() >= 1);
    }
}
