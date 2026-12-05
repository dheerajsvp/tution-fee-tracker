package com.tuition.feetracker.batch;

import java.math.BigDecimal;

public record BatchResponse(Long id, String name, String subject, BigDecimal monthlyFee, boolean active) {

    public static BatchResponse from(Batch batch) {
        return new BatchResponse(batch.getId(), batch.getName(), batch.getSubject(), batch.getMonthlyFee(), batch.isActive());
    }
}
