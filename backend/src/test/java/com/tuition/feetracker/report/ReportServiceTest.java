package com.tuition.feetracker.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.tuition.feetracker.common.PageResponse;
import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.DueStatus;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final LocalDate NOV_1 = LocalDate.of(2026, 11, 1);

    @Mock private ReportRepository reportRepository;

    private ReportService serviceOn(String today) {
        Clock fixed = Clock.fixed(LocalDate.parse(today).atStartOfDay(ZONE).toInstant(), ZONE);
        return new ReportService(reportRepository, fixed);
    }

    // ---- pending report ----

    @Test
    void rowsCarryOutstandingStatusAndTheOverdueFlag() {
        // a 1200 due with 1000 paid
        DueRecord record = new DueRecord(2L, 1L, "Aarav", 2L, "Science", NOV_1,
                new BigDecimal("1200.00"), new BigDecimal("1000.00"));
        when(reportRepository.findPendingDues(eq(NOV_1), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(record)));

        DueRow row = serviceOn("2026-12-05").pendingDues(YearMonth.of(2026, 11), null, null, 0, 20).content().get(0);

        assertEquals(new BigDecimal("200.00"), row.outstanding());
        assertEquals(DueStatus.PARTIAL, row.status());
        assertEquals(LocalDate.of(2026, 11, 10), row.dueDate());
        assertTrue(row.overdue());
    }

    @Test
    void sameDueIsNotOverdueOnOrBeforeTheTenth() {
        DueRecord record = new DueRecord(5L, 3L, "Kabir", 3L, "English", NOV_1,
                new BigDecimal("800.00"), null);   // null = nothing paid
        when(reportRepository.findPendingDues(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(record)));

        DueRow onTheTenth = serviceOn("2026-11-10").pendingDues(null, null, null, 0, 20).content().get(0);
        DueRow nextDay = serviceOn("2026-11-11").pendingDues(null, null, null, 0, 20).content().get(0);

        assertEquals(DueStatus.PENDING, onTheTenth.status());
        assertEquals(new BigDecimal("800.00"), onTheTenth.outstanding());
        assertFalse(onTheTenth.overdue());
        assertTrue(nextDay.overdue());
    }

    @Test
    void filtersAndPagingArePassedToTheQuery() {
        when(reportRepository.findPendingDues(any(), any(), any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        PageResponse<DueRow> result = serviceOn("2026-12-05").pendingDues(YearMonth.of(2026, 11), 7L, 9L, 2, 10);

        assertTrue(result.content().isEmpty());
        verify(reportRepository).findPendingDues(eq(NOV_1), eq(7L), eq(9L),
                eq(org.springframework.data.domain.PageRequest.of(2, 10)));
    }

    // ---- dashboard ----

    @Test
    void pendingIsTotalDueMinusCollected() {
        when(reportRepository.sumDueAmountForMonth(NOV_1)).thenReturn(new BigDecimal("13200.00"));
        when(reportRepository.sumPaidForMonth(NOV_1)).thenReturn(new BigDecimal("6400.00"));

        DashboardResponse dashboard = serviceOn("2026-12-05").dashboard(YearMonth.of(2026, 11));

        assertEquals(new BigDecimal("13200.00"), dashboard.totalDue());
        assertEquals(new BigDecimal("6400.00"), dashboard.collected());
        assertEquals(new BigDecimal("6800.00"), dashboard.pending());
    }

    @Test
    void aMonthWithNoDuesOrPaymentsIsAllZero() {
        // SQL SUM returns null when there are no rows
        when(reportRepository.sumDueAmountForMonth(any())).thenReturn(null);
        when(reportRepository.sumPaidForMonth(any())).thenReturn(null);

        DashboardResponse dashboard = serviceOn("2026-12-05").dashboard(YearMonth.of(2030, 1));

        assertEquals(new BigDecimal("0.00"), dashboard.totalDue());
        assertEquals(new BigDecimal("0.00"), dashboard.collected());
        assertEquals(new BigDecimal("0.00"), dashboard.pending());
    }

    // ---- one due (used before taking a payment) ----

    @Test
    void dueDetailsShowsTheCurrentBalance() {
        // a 1000 due with 400 paid: 600 is still to pay
        when(reportRepository.findDueById(7L)).thenReturn(Optional.of(new DueRecord(7L, 1L, "Aarav", 2L, "Science",
                NOV_1, new BigDecimal("1000.00"), new BigDecimal("400.00"))));

        DueRow due = serviceOn("2026-12-05").dueDetails(7L);

        assertEquals(new BigDecimal("600.00"), due.outstanding());
        assertEquals(DueStatus.PARTIAL, due.status());
        assertTrue(due.overdue());
    }

    @Test
    void aFullyPaidDueShowsPaidWithNothingOutstandingAndIsNeverOverdue() {
        when(reportRepository.findDueById(7L)).thenReturn(Optional.of(new DueRecord(7L, 1L, "Aarav", 2L, "Science",
                NOV_1, new BigDecimal("1000.00"), new BigDecimal("1000.00"))));

        DueRow due = serviceOn("2027-06-01").dueDetails(7L);

        assertEquals(DueStatus.PAID, due.status());
        assertEquals(new BigDecimal("0.00"), due.outstanding());
        assertFalse(due.overdue());
    }

    @Test
    void anUnknownDueIsNotFound() {
        when(reportRepository.findDueById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> serviceOn("2026-12-05").dueDetails(99L));
    }

    // ---- months that have dues ----

    @Test
    void monthsWithDuesAreReturnedAsYearMonthsInTheOrderTheQueryGives() {
        when(reportRepository.findMonthsWithDues()).thenReturn(List.of(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 1)));

        List<YearMonth> months = serviceOn("2026-12-05").monthsWithDues();

        assertEquals(List.of(YearMonth.of(2026, 11), YearMonth.of(2026, 10)), months);
    }

    @Test
    void noDuesMeansNoMonths() {
        when(reportRepository.findMonthsWithDues()).thenReturn(List.of());

        assertTrue(serviceOn("2026-12-05").monthsWithDues().isEmpty());
    }
}
