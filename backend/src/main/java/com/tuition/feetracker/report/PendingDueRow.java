package com.tuition.feetracker.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import com.tuition.feetracker.due.DueBalance;
import com.tuition.feetracker.due.DueStatus;

/** One line of the pending dues report. */
public record PendingDueRow(Long dueId, Long studentId, String studentName, Long batchId, String batchName,
                            YearMonth month, BigDecimal dueAmount, BigDecimal paid, BigDecimal outstanding,
                            DueStatus status, LocalDate dueDate, boolean overdue) {

    static PendingDueRow of(PendingDueRecord record, LocalDate today) {
        DueBalance balance = DueBalance.of(record.amount(), record.paid());
        return new PendingDueRow(record.dueId(), record.studentId(), record.studentName(), record.batchId(),
                record.batchName(), YearMonth.from(record.month()), balance.dueAmount(), balance.paid(),
                balance.outstanding(), balance.status(), DueBalance.dueDateOf(record.month()),
                balance.isOverdue(record.month(), today));
    }
}
