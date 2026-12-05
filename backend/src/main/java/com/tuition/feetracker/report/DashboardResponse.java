package com.tuition.feetracker.report;

import java.math.BigDecimal;
import java.time.YearMonth;

/** pending = totalDue - collected, always. */
public record DashboardResponse(YearMonth month, BigDecimal totalDue, BigDecimal collected, BigDecimal pending) {
}
