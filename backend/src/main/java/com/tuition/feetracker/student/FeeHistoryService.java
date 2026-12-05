package com.tuition.feetracker.student;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tuition.feetracker.common.ResourceNotFoundException;
import com.tuition.feetracker.due.Due;
import com.tuition.feetracker.due.DueBalance;
import com.tuition.feetracker.due.DueRepository;
import com.tuition.feetracker.payment.Payment;
import com.tuition.feetracker.payment.PaymentRepository;
import com.tuition.feetracker.payment.ReceiptNumber;
import com.tuition.feetracker.student.FeeHistoryResponse.DueEntry;
import com.tuition.feetracker.student.FeeHistoryResponse.PaymentEntry;

@Service
@Transactional(readOnly = true)
public class FeeHistoryService {

    private final StudentRepository studentRepository;
    private final DueRepository dueRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;

    public FeeHistoryService(StudentRepository studentRepository, DueRepository dueRepository,
                             PaymentRepository paymentRepository, Clock clock) {
        this.studentRepository = studentRepository;
        this.dueRepository = dueRepository;
        this.paymentRepository = paymentRepository;
        this.clock = clock;
    }

    /**
     * A fixed three queries however many dues there are: the student, all their dues (with batch),
     * and the payments of all those dues. Payments are grouped by due in memory.
     */
    public FeeHistoryResponse feeHistory(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        List<Due> dues = dueRepository.findByStudentIdWithBatch(studentId);   // already ordered by month
        Map<Long, List<Payment>> paymentsByDue = dues.isEmpty() ? Map.of()
                : paymentRepository.findByDueIdIn(dues.stream().map(Due::getId).toList()).stream()
                        .collect(Collectors.groupingBy(payment -> payment.getDue().getId()));

        LocalDate today = LocalDate.now(clock);
        List<DueEntry> entries = new ArrayList<>();
        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;

        for (Due due : dues) {
            List<Payment> payments = paymentsByDue.getOrDefault(due.getId(), List.of());
            BigDecimal paid = payments.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            DueBalance balance = DueBalance.of(due.getAmount(), paid);   // the same rule as everywhere else

            entries.add(new DueEntry(due.getId(), YearMonth.from(due.getMonth()), due.getBatch().getId(),
                    due.getBatch().getName(), balance.dueAmount(), balance.paid(), balance.outstanding(),
                    balance.status(), DueBalance.dueDateOf(due.getMonth()), balance.isOverdue(due.getMonth(), today),
                    payments.stream().map(FeeHistoryService::toEntry).toList()));
            totalDue = totalDue.add(balance.dueAmount());
            totalPaid = totalPaid.add(balance.paid());
        }

        return new FeeHistoryResponse(student.getId(), student.getName(), student.isActive(),
                totalDue.setScale(2), totalPaid.setScale(2), totalDue.subtract(totalPaid).setScale(2), entries);
    }

    private static PaymentEntry toEntry(Payment payment) {
        return new PaymentEntry(payment.getId(), ReceiptNumber.of(payment.getId()), payment.getAmount(),
                payment.getPaidOn(), payment.getMode());
    }
}
