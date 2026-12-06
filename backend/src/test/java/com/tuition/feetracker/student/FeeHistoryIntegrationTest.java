package com.tuition.feetracker.student;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.tuition.feetracker.due.DueStatus;
import com.tuition.feetracker.report.DueRow;
import com.tuition.feetracker.report.ReportService;
import com.tuition.feetracker.student.FeeHistoryResponse.DueEntry;
import com.tuition.feetracker.support.TestData;

/**
 * Real database, but with its OWN data (see TestData), so it does not depend on the seed or on what is in the app.
 *
 * Asha (active):  Mar 2098 Batch A 1000 paid 1000;  Apr 2098 Batch A 1000 paid 400 + 200;  Apr 2098 Batch B 500 unpaid.
 * Ivan (inactive): Mar 2098 Batch B 500 unpaid.
 */
@SpringBootTest
class FeeHistoryIntegrationTest {

    @Autowired private FeeHistoryService feeHistoryService;
    @Autowired private ReportService reportService;
    @Autowired private JdbcTemplate jdbc;

    private TestData data;
    private long asha, ivan;

    @BeforeEach
    void setUp() {
        data = new TestData(jdbc);
        long batchA = data.batch("Batch A", "1000.00", true);
        long batchB = data.batch("Batch B", "500.00", true);
        asha = data.student("Asha", true);
        ivan = data.student("Ivan", false);

        long march = data.due(asha, batchA, LocalDate.of(2098, 3, 1), "1000.00");
        data.payment(march, "1000.00", "2098-03-05", "UPI");
        long aprilA = data.due(asha, batchA, LocalDate.of(2098, 4, 1), "1000.00");
        data.payment(aprilA, "400.00", "2098-04-03", "CASH");
        data.payment(aprilA, "200.00", "2098-04-19", "CARD");
        data.due(asha, batchB, LocalDate.of(2098, 4, 1), "500.00");
        data.due(ivan, batchB, LocalDate.of(2098, 3, 1), "500.00");
    }

    @AfterEach
    void tearDown() {
        data.cleanUp();
    }

    @Test
    void historyListsEveryMonthInOrderWithTheRightBalances() {
        FeeHistoryResponse history = feeHistoryService.feeHistory(asha);

        assertEquals(TestData.PREFIX + "Asha", history.studentName());
        List<DueEntry> dues = history.dues();
        assertEquals(List.of("2098-03", "2098-04", "2098-04"), dues.stream().map(d -> d.month().toString()).toList());
        assertEquals(List.of(TestData.PREFIX + "Batch A", TestData.PREFIX + "Batch A", TestData.PREFIX + "Batch B"),
                dues.stream().map(DueEntry::batchName).toList());   // same month: by batch name

        DueEntry partlyPaid = dues.get(1);
        assertEquals(new BigDecimal("1000.00"), partlyPaid.amount());
        assertEquals(new BigDecimal("600.00"), partlyPaid.paid());
        assertEquals(new BigDecimal("400.00"), partlyPaid.outstanding());
        assertEquals(DueStatus.PARTIAL, partlyPaid.status());
        assertEquals(List.of(new BigDecimal("400.00"), new BigDecimal("200.00")),
                partlyPaid.payments().stream().map(p -> p.amount()).toList());   // oldest payment first

        assertEquals(DueStatus.PAID, dues.get(0).status());
        assertEquals(DueStatus.PENDING, dues.get(2).status());
        assertEquals(new BigDecimal("2500.00"), history.totalDue());
        assertEquals(new BigDecimal("1600.00"), history.totalPaid());
        assertEquals(new BigDecimal("900.00"), history.totalOutstanding());
    }

    @Test
    void anInactiveStudentKeepsTheirHistory() {
        FeeHistoryResponse history = feeHistoryService.feeHistory(ivan);

        assertFalse(history.active());
        assertEquals(1, history.dues().size());
        assertEquals(DueStatus.PENDING, history.dues().get(0).status());
        assertEquals(new BigDecimal("500.00"), history.totalOutstanding());
    }

    @Test
    void historyOutstandingMatchesThePendingReportForTheSameStudent() {
        for (long studentId : new long[] {asha, ivan}) {
            BigDecimal fromHistory = feeHistoryService.feeHistory(studentId).totalOutstanding();
            BigDecimal fromReport = reportService.pendingDues(null, null, studentId, 0, 100).content().stream()
                    .map(DueRow::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);

            assertEquals(fromReport, fromHistory, "student " + studentId + ": history and pending report must agree");
        }
    }
}
