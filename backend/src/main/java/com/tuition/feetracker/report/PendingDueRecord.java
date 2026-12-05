package com.tuition.feetracker.report;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One row straight from the SQL query: a due and the total paid against it (null from SQL means nothing paid). */
public record PendingDueRecord(Long dueId, Long studentId, String studentName, Long batchId, String batchName,
                               LocalDate month, BigDecimal amount, BigDecimal paid) {

    public PendingDueRecord {
        paid = paid == null ? BigDecimal.ZERO : paid;
    }
}
