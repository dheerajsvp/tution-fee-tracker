package com.tuition.feetracker.report;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tuition.feetracker.common.PageResponse;
import com.tuition.feetracker.common.ResourceNotFoundException;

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
    public PageResponse<DueRow> pendingDues(YearMonth month, Long batchId, Long studentId, int page, int size) {
        LocalDate firstOfMonth = month == null ? null : month.atDay(1);
        Page<DueRecord> records = reportRepository.findPendingDues(firstOfMonth, batchId, studentId,
                PageRequest.of(page, size));
        LocalDate today = LocalDate.now(clock);
        return PageResponse.from(records, record -> DueRow.of(record, today));
    }

    /** The months that have dues, newest first. */
    public List<YearMonth> monthsWithDues() {
        return reportRepository.findMonthsWithDues().stream().map(YearMonth::from).toList();
    }

    /** One due with its current balance (used to show how much is still owed before taking a payment). */
    public DueRow dueDetails(Long dueId) {
        DueRecord record = reportRepository.findDueById(dueId)
                .orElseThrow(() -> new ResourceNotFoundException("Due not found: " + dueId));
        return DueRow.of(record, LocalDate.now(clock));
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

    /**
     * The same month split by batch: due, collected and pending for each batch that has dues.
     * Batches that still owe the most come first, then the rest by name. The rows add up to {@link #dashboard}.
     */
    public List<BatchDashboardRow> dashboardByBatch(YearMonth month) {
        LocalDate firstOfMonth = month.atDay(1);
        Map<Long, BigDecimal> paidByBatch = new HashMap<>();
        for (BatchAmount paid : reportRepository.sumPaidByBatchForMonth(firstOfMonth)) {
            paidByBatch.put(paid.batchId(), paid.amount());
        }

        return reportRepository.sumDueAmountByBatchForMonth(firstOfMonth).stream()
                .map(due -> {
                    BigDecimal totalDue = orZero(due.amount());
                    BigDecimal collected = orZero(paidByBatch.get(due.batchId()));
                    return new BatchDashboardRow(due.batchId(), due.batchName(), totalDue, collected,
                            totalDue.subtract(collected));
                })
                .sorted(Comparator.comparing(BatchDashboardRow::pending).reversed()
                        .thenComparing(BatchDashboardRow::batchName))
                .toList();
    }

    private static BigDecimal orZero(BigDecimal sum) {
        return (sum == null ? BigDecimal.ZERO : sum).setScale(2);
    }
}
