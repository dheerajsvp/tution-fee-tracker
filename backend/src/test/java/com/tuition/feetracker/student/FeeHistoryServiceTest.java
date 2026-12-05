package com.tuition.feetracker.student;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.tuition.feetracker.batch.Batch;
import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.Due;
import com.tuition.feetracker.due.DueRepository;
import com.tuition.feetracker.due.DueStatus;
import com.tuition.feetracker.payment.Payment;
import com.tuition.feetracker.payment.PaymentMode;
import com.tuition.feetracker.payment.PaymentRepository;
import com.tuition.feetracker.student.FeeHistoryResponse.DueEntry;

@ExtendWith(MockitoExtension.class)
class FeeHistoryServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    @Mock private StudentRepository studentRepository;
    @Mock private DueRepository dueRepository;
    @Mock private PaymentRepository paymentRepository;

    private FeeHistoryService serviceOn(String today) {
        Clock fixed = Clock.fixed(LocalDate.parse(today).atStartOfDay(ZONE).toInstant(), ZONE);
        return new FeeHistoryService(studentRepository, dueRepository, paymentRepository, fixed);
    }

    @Test
    void eachDueGetsItsOwnBalanceStatusAndPayments() {
        Student student = student(1L, "Aarav");
        Due paidOct = due(10L, "2026-10-01", "1500.00");
        Due partialNov = due(11L, "2026-11-01", "1200.00");
        Due untouchedDec = due(12L, "2026-12-01", "1200.00");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(dueRepository.findByStudentIdWithBatch(1L)).thenReturn(List.of(paidOct, partialNov, untouchedDec));
        when(paymentRepository.findByDueIdIn(any())).thenReturn(List.of(
                payment(1L, paidOct, "1500.00", "2026-10-05"),
                payment(2L, partialNov, "700.00", "2026-11-04"),
                payment(3L, partialNov, "300.00", "2026-11-18")));

        FeeHistoryResponse history = serviceOn("2026-12-05").feeHistory(1L);

        List<DueEntry> dues = history.dues();
        assertEquals(3, dues.size());

        assertEquals(DueStatus.PAID, dues.get(0).status());
        assertEquals(new BigDecimal("0.00"), dues.get(0).outstanding());
        assertFalse(dues.get(0).overdue());                       // fully paid, never overdue

        assertEquals(DueStatus.PARTIAL, dues.get(1).status());    // 1200 - 700 - 300 = 200 left
        assertEquals(new BigDecimal("1000.00"), dues.get(1).paid());
        assertEquals(new BigDecimal("200.00"), dues.get(1).outstanding());
        assertEquals(List.of(2L, 3L), dues.get(1).payments().stream().map(p -> p.paymentId()).toList());
        assertEquals("RCP-000002", dues.get(1).payments().get(0).receiptNumber());
        assertTrue(dues.get(1).overdue());                        // owed, and 10 Nov has passed

        assertEquals(DueStatus.PENDING, dues.get(2).status());
        assertTrue(dues.get(2).payments().isEmpty());
        assertFalse(dues.get(2).overdue());                       // owed, but its due date (10 Dec) has not passed on 5 Dec
    }

    @Test
    void totalsAddUpAcrossAllDues() {
        Due first = due(10L, "2026-10-01", "1500.00");
        Due second = due(11L, "2026-11-01", "1200.00");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(1L, "Aarav")));
        when(dueRepository.findByStudentIdWithBatch(1L)).thenReturn(List.of(first, second));
        when(paymentRepository.findByDueIdIn(any())).thenReturn(List.of(
                payment(1L, first, "1500.00", "2026-10-05"),
                payment(2L, second, "1000.00", "2026-11-04")));

        FeeHistoryResponse history = serviceOn("2026-12-05").feeHistory(1L);

        assertEquals(new BigDecimal("2700.00"), history.totalDue());
        assertEquals(new BigDecimal("2500.00"), history.totalPaid());
        assertEquals(new BigDecimal("200.00"), history.totalOutstanding());
    }

    @Test
    void aStudentWithNoDuesGetsAnEmptyHistoryWithZeroTotals() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(1L, "New kid")));
        when(dueRepository.findByStudentIdWithBatch(1L)).thenReturn(List.of());

        FeeHistoryResponse history = serviceOn("2026-12-05").feeHistory(1L);

        assertTrue(history.dues().isEmpty());
        assertEquals(new BigDecimal("0.00"), history.totalDue());
        assertEquals(new BigDecimal("0.00"), history.totalOutstanding());
        verify(paymentRepository, never()).findByDueIdIn(any());   // no pointless query when there are no dues
    }

    @Test
    void unknownStudentIsNotFound() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> serviceOn("2026-12-05").feeHistory(99L));
    }

    private static Student student(Long id, String name) {
        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", id);
        student.setName(name);
        return student;
    }

    private static Due due(Long id, String month, String amount) {
        Batch batch = new Batch();
        ReflectionTestUtils.setField(batch, "id", 1L);
        batch.setName("Maths");
        Due due = new Due(null, batch, LocalDate.parse(month), new BigDecimal(amount));
        ReflectionTestUtils.setField(due, "id", id);
        return due;
    }

    private static Payment payment(Long id, Due due, String amount, String paidOn) {
        Payment payment = new Payment(due, new BigDecimal(amount), LocalDate.parse(paidOn), PaymentMode.CASH);
        ReflectionTestUtils.setField(payment, "id", id);
        return payment;
    }
}
