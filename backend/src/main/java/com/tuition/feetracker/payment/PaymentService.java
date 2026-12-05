package com.tuition.feetracker.payment;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tuition.feetracker.common.ConflictException;
import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.Due;
import com.tuition.feetracker.due.DueBalance;
import com.tuition.feetracker.due.DueRepository;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final DueRepository dueRepository;

    public PaymentService(PaymentRepository paymentRepository, DueRepository dueRepository) {
        this.paymentRepository = paymentRepository;
        this.dueRepository = dueRepository;
    }

    /**
     * Records a (possibly partial) payment. Overpaying is rejected with 409.
     *
     * The due row is LOCKED first. Without the lock, two simultaneous payments could both read the same
     * outstanding balance, both pass the "not more than outstanding" check, and together overpay the due.
     * With the lock the second request waits until the first has committed, then sees the new balance.
     */
    @Transactional
    public PaymentResponse record(PaymentRequest request) {
        Due due = dueRepository.findByIdForUpdate(request.dueId())
                .orElseThrow(() -> new ResourceNotFoundException("Due not found: " + request.dueId()));

        BigDecimal amount = request.amount().setScale(2);
        DueBalance before = DueBalance.of(due.getAmount(), paymentRepository.totalPaid(due.getId()));

        if (before.outstanding().signum() == 0) {
            throw new ConflictException("This due is already fully paid");
        }
        if (amount.compareTo(before.outstanding()) > 0) {
            throw new ConflictException("Payment of " + amount + " exceeds the outstanding balance of " + before.outstanding());
        }

        Payment payment = paymentRepository.save(new Payment(due, amount, request.paidOn(), request.mode()));
        DueBalance after = DueBalance.of(due.getAmount(), before.paid().add(amount));
        return PaymentResponse.from(payment, after);
    }

    @Transactional(readOnly = true)
    public ReceiptResponse receipt(Long paymentId) {
        Payment payment = paymentRepository.findWithDetailsById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        Due due = payment.getDue();
        DueBalance atThisPayment = DueBalance.of(due.getAmount(), paymentRepository.totalPaidUpTo(due.getId(), paymentId));
        return ReceiptResponse.from(payment, atThisPayment);
    }
}
