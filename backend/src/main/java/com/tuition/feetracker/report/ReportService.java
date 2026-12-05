package com.tuition.feetracker.report;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tuition.feetracker.common.PageResponse;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;
    private final Clock clock;

    public ReportService(ReportRepository reportRepository, Clock clock) {
        this.reportRepository = reportRepository;
        this.clock = clock;
    }

    /** Dues with something still owed. month, batchId and studentId are optional filters. */
    public PageResponse<PendingDueRow> pendingDues(YearMonth month, Long batchId, Long studentId, int page, int size) {
        LocalDate firstOfMonth = month == null ? null : month.atDay(1);
        Page<PendingDueRecord> records = reportRepository.findPendingDues(firstOfMonth, batchId, studentId,
                PageRequest.of(page, size));
        LocalDate today = LocalDate.now(clock);
        return PageResponse.from(records, record -> PendingDueRow.of(record, today));
    }

    /**
     * Collected vs pending for one month. "Collected" means payments made against THAT month's dues
     * (whenever they were paid), so pending = totalDue - collected always matches the pending report.
     */
    public DashboardResponse dashboard(YearMonth month) {
        LocalDate firstOfMonth = month.atDay(1);
        BigDecimal totalDue = orZero(reportRepository.sumDueAmountForMonth(firstOfMonth));
        BigDecimal collected = orZero(reportRepository.sumPaidForMonth(firstOfMonth));
        return new DashboardResponse(month, totalDue, collected, totalDue.subtract(collected));
    }

    private static BigDecimal orZero(BigDecimal sum) {
        return (sum == null ? BigDecimal.ZERO : sum).setScale(2);
    }
}
