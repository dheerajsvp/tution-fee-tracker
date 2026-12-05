package com.tuition.feetracker.payment;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.tuition.feetracker.due.DueBalance;

/** What the client gets after recording a payment: the payment plus the due's balance AFTER it. */
public record PaymentResponse(Long id, String receiptNumber, Long dueId, BigDecimal amount, LocalDate paidOn,
                              PaymentMode mode, DueBalance balance) {

    static PaymentResponse from(Payment payment, DueBalance balanceAfter) {
        return new PaymentResponse(payment.getId(), ReceiptNumber.of(payment.getId()), payment.getDue().getId(),
                payment.getAmount(), payment.getPaidOn(), payment.getMode(), balanceAfter);
    }
}
