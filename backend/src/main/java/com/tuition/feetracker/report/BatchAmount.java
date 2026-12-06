package com.tuition.feetracker.report;

import java.math.BigDecimal;

/** One batch with one summed amount. Used as the raw result of the "per batch" SQL queries. */
public record BatchAmount(Long batchId, String batchName, BigDecimal amount) {
}
