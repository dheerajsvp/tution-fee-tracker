package com.tuition.feetracker.student;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import com.tuition.feetracker.due.DueStatus;
import com.tuition.feetracker.payment.PaymentMode;

/** Everything a student has been billed and has paid, month by month, with the totals on top. */
public record FeeHistoryResponse(Long studentId, String studentName, boolean active,
                                 BigDecimal totalDue, BigDecimal totalPaid, BigDecimal totalOutstanding,
                                 List<DueEntry> dues) {

    /** One due (one batch in one month), with its balance and the payments made against it. */
    public record DueEntry(Long dueId, YearMonth month, Long batchId, String batchName,
                           BigDecimal amount, BigDecimal paid, BigDecimal outstanding, DueStatus status,
                           LocalDate dueDate, boolean overdue, List<PaymentEntry> payments) {
    }

    public record PaymentEntry(Long paymentId, String receiptNumber, BigDecimal amount, LocalDate paidOn,
                               PaymentMode mode) {
    }
}
