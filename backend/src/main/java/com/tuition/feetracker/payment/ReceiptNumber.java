package com.tuition.feetracker.payment;

/** Receipt numbers are derived from the payment id, so they are unique and need no extra column. */
final class ReceiptNumber {

    private ReceiptNumber() {
    }

    static String of(Long paymentId) {
        return String.format("RCP-%06d", paymentId);
    }
}
