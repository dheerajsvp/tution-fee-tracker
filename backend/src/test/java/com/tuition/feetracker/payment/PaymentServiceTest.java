package com.tuition.feetracker.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.tuition.feetracker.common.ConflictException;
import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.Due;
import com.tuition.feetracker.due.DueRepository;
import com.tuition.feetracker.due.DueStatus;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private DueRepository dueRepository;

    @InjectMocks private PaymentService service;

    private Due due;   // a due of 1000.00

    @BeforeEach
    void setUp() {
        due = new Due(null, null, LocalDate.of(2026, 12, 1), new BigDecimal("1000.00"));
        ReflectionTestUtils.setField(due, "id", 1L);
    }

    private void dueExists() {
        when(dueRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(due));
    }

    @Test
    void twoPartialPaymentsLeaveTheRightBalance() {
        dueExists();
        // the 1000 due: pay 400 first (nothing paid yet), then 300 (400 already paid)
        when(paymentRepository.totalPaid(1L)).thenReturn(BigDecimal.ZERO, new BigDecimal("400.00"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            ReflectionTestUtils.setField(payment, "id", 99L);
            return payment;
        });

        PaymentResponse first = service.record(request("400.00"));
        PaymentResponse second = service.record(request("300.00"));

        assertEquals(new BigDecimal("600.00"), first.balance().outstanding());
        assertEquals(DueStatus.PARTIAL, first.balance().status());
        assertEquals(new BigDecimal("700.00"), second.balance().paid());
        assertEquals(new BigDecimal("300.00"), second.balance().outstanding());   // 1000 - 400 - 300
        assertEquals(DueStatus.PARTIAL, second.balance().status());
    }

    @Test
    void payingExactlyTheBalanceMakesTheDuePaid() {
        dueExists();
        when(paymentRepository.totalPaid(1L)).thenReturn(new BigDecimal("700.00"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse response = service.record(request("300.00"));

        assertEquals(DueStatus.PAID, response.balance().status());
        assertEquals(new BigDecimal("0.00"), response.balance().outstanding());
    }

    @Test
    void payingMoreThanOutstandingIsRejected() {
        dueExists();
        when(paymentRepository.totalPaid(1L)).thenReturn(new BigDecimal("700.00"));   // 300 left

        ConflictException error = assertThrows(ConflictException.class, () -> service.record(request("300.01")));

        assertEquals("Payment of 300.01 exceeds the outstanding balance of 300.00", error.getMessage());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void payingAnAlreadyPaidDueIsRejected() {
        dueExists();
        when(paymentRepository.totalPaid(1L)).thenReturn(new BigDecimal("1000.00"));

        assertThrows(ConflictException.class, () -> service.record(request("1.00")));

        verify(paymentRepository, never()).save(any());
    }

    @Test
    void payingAnUnknownDueIsNotFound() {
        when(dueRepository.findByIdForUpdate(42L)).thenReturn(Optional.empty());
        PaymentRequest unknown = new PaymentRequest(42L, new BigDecimal("10.00"), LocalDate.now(), PaymentMode.CASH);

        assertThrows(ResourceNotFoundException.class, () -> service.record(unknown));
    }

    private static PaymentRequest request(String amount) {
        return new PaymentRequest(1L, new BigDecimal(amount), LocalDate.now(), PaymentMode.CASH);
    }
}
