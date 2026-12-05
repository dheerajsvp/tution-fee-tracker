package com.tuition.feetracker.due;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.tuition.feetracker.batch.Batch;
import com.tuition.feetracker.student.Enrollment;
import com.tuition.feetracker.student.EnrollmentRepository;
import com.tuition.feetracker.student.Student;

@ExtendWith(MockitoExtension.class)
class DueGenerationServiceTest {

    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);
    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1);

    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private DueRepository dueRepository;

    @InjectMocks private DueGenerationService service;

    @Test
    void createsOneDueForEachEnrollmentUsingTheBatchFee() {
        Enrollment aaravMaths = enrollment(1L, 10L, "1500.00");
        Enrollment aaravScience = enrollment(1L, 11L, "1200.00");
        when(enrollmentRepository.findActiveEnrollments()).thenReturn(List.of(aaravMaths, aaravScience));
        when(dueRepository.existsByStudentIdAndBatchIdAndMonth(anyLong(), anyLong(), any())).thenReturn(false);

        GenerationResult result = service.generate(DECEMBER);

        assertEquals(new GenerationResult(2, 0), result);
        ArgumentCaptor<Due> saved = ArgumentCaptor.forClass(Due.class);
        verify(dueRepository, times(2)).save(saved.capture());
        assertEquals(new BigDecimal("1500.00"), saved.getAllValues().get(0).getAmount());
        assertEquals(new BigDecimal("1200.00"), saved.getAllValues().get(1).getAmount());
        assertEquals(DEC_1, saved.getAllValues().get(0).getMonth());   // stored as the 1st of the month
    }

    @Test
    void secondRunForTheSameMonthCreatesNothing() {
        Enrollment enrollment = enrollment(1L, 10L, "1500.00");
        when(enrollmentRepository.findActiveEnrollments()).thenReturn(List.of(enrollment));
        // first run: the due does not exist yet; second run: it does
        when(dueRepository.existsByStudentIdAndBatchIdAndMonth(1L, 10L, DEC_1)).thenReturn(false, true);

        GenerationResult first = service.generate(DECEMBER);
        GenerationResult second = service.generate(DECEMBER);

        assertEquals(new GenerationResult(1, 0), first);
        assertEquals(new GenerationResult(0, 1), second);
        verify(dueRepository, times(1)).save(any());   // saved once in total, not twice
    }

    @Test
    void doesNotSaveWhenTheDueAlreadyExists() {
        when(enrollmentRepository.findActiveEnrollments()).thenReturn(List.of(enrollment(1L, 10L, "1500.00")));
        when(dueRepository.existsByStudentIdAndBatchIdAndMonth(1L, 10L, DEC_1)).thenReturn(true);

        GenerationResult result = service.generate(DECEMBER);

        assertEquals(new GenerationResult(0, 1), result);
        verify(dueRepository, never()).save(any());
    }

    @Test
    void aRaceLostToAnotherRequestIsCountedAsSkippedAndTheRestContinue() {
        Enrollment first = enrollment(1L, 10L, "1500.00");
        Enrollment second = enrollment(2L, 10L, "1500.00");
        when(enrollmentRepository.findActiveEnrollments()).thenReturn(List.of(first, second));
        when(dueRepository.existsByStudentIdAndBatchIdAndMonth(anyLong(), anyLong(), any())).thenReturn(false);
        // the database unique constraint rejects the first insert (someone else inserted it a moment earlier)
        when(dueRepository.save(any(Due.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GenerationResult result = service.generate(DECEMBER);

        assertEquals(new GenerationResult(1, 1), result);
    }

    @Test
    void freeBatchesAreSkippedBecauseNothingIsOwed() {
        when(enrollmentRepository.findActiveEnrollments()).thenReturn(List.of(enrollment(1L, 10L, "0.00")));

        GenerationResult result = service.generate(DECEMBER);

        assertEquals(new GenerationResult(0, 1), result);
        verify(dueRepository, never()).save(any());
    }

    @Test
    void noEnrollmentsMeansNothingHappens() {
        when(enrollmentRepository.findActiveEnrollments()).thenReturn(List.of());

        assertEquals(new GenerationResult(0, 0), service.generate(DECEMBER));
        verify(dueRepository, never()).save(any());
    }

    private static Enrollment enrollment(Long studentId, Long batchId, String fee) {
        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", studentId);
        Batch batch = new Batch();
        ReflectionTestUtils.setField(batch, "id", batchId);
        batch.setMonthlyFee(new BigDecimal(fee));
        return new Enrollment(student, batch);
    }
}
