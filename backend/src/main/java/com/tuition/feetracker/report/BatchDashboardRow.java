package com.tuition.feetracker.report;

import java.math.BigDecimal;

/** One batch's share of a month's dashboard. pending = totalDue - collected, the same rule as the main dashboard. */
public record BatchDashboardRow(Long batchId, String batchName, BigDecimal totalDue, BigDecimal collected,
                                BigDecimal pending) {
}
