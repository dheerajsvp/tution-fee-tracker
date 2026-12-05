package com.tuition.feetracker.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import com.tuition.feetracker.due.DueBalance;
import com.tuition.feetracker.due.DueStatus;

/**
 * A receipt shows the state of the due as it was at THIS payment (payments up to and including it),
 * so an old receipt stays correct even after later payments.
 */
public record ReceiptResponse(String receiptNumber, Long paymentId, String studentName, String batchName,
                              YearMonth month, BigDecimal amountPaid, PaymentMode mode, LocalDate paidOn,
                              BigDecimal totalDue, BigDecimal paidSoFar, BigDecimal balanceRemaining,
                              DueStatus status) {

    static ReceiptResponse from(Payment payment, DueBalance balanceAtPayment) {
        var due = payment.getDue();
        return new ReceiptResponse(ReceiptNumber.of(payment.getId()), payment.getId(),
                due.getStudent().getName(), due.getBatch().getName(), YearMonth.from(due.getMonth()),
                payment.getAmount(), payment.getMode(), payment.getPaidOn(),
                balanceAtPayment.dueAmount(), balanceAtPayment.paid(), balanceAtPayment.outstanding(),
                balanceAtPayment.status());
    }
}
