package com.tuition.feetracker.student;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.tuition.feetracker.batch.Batch;
import com.tuition.feetracker.batch.BatchRepository;
import com.tuition.feetracker.common.ConflictException;
import com.tuition.feetracker.common.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock private StudentRepository studentRepository;
    @Mock private BatchRepository batchRepository;
    @Mock private EnrollmentRepository enrollmentRepository;

    @InjectMocks private StudentService studentService;

    @Test
    void createRejectsAnInactiveBatch() {
        Batch closed = batch(1L, "Closed batch", false);
        when(batchRepository.findAllById(any())).thenReturn(List.of(closed));

        assertThrows(ConflictException.class, () -> studentService.create(request(List.of(1L))));

        verify(studentRepository, never()).save(any());   // nothing was saved
    }

    @Test
    void createRejectsAnUnknownBatchId() {
        when(batchRepository.findAllById(any())).thenReturn(List.of());

        assertThrows(ResourceNotFoundException.class, () -> studentService.create(request(List.of(99L))));

        verify(studentRepository, never()).save(any());
    }

    @Test
    void createEnrollsTheStudentInEveryRequestedBatch() {
        Batch maths = batch(1L, "Maths", true);
        Batch science = batch(2L, "Science", true);
        when(batchRepository.findAllById(any())).thenReturn(List.of(maths, science));
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentResponse response = studentService.create(request(List.of(1L, 2L)));

        assertEquals(2, response.batches().size());
        assertEquals(true, response.active());
        assertTrue(response.batches().stream().allMatch(StudentResponse.BatchSummary::active));   // both batches are open
    }

    @Test
    void updateDropsMissingBatchesAndAddsNewOnes() {
        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", 7L);
        Batch maths = batch(1L, "Maths", true);
        Batch science = batch(2L, "Science", true);
        Enrollment inMaths = new Enrollment(student, maths);   // currently enrolled in Maths only

        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(batchRepository.findAllById(any())).thenReturn(List.of(science));   // new list: Science only
        when(enrollmentRepository.findByStudentIdIn(any())).thenReturn(List.of(inMaths));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(inv -> inv.getArgument(0));

        StudentResponse response = studentService.update(7L, request(List.of(2L)));

        verify(enrollmentRepository).deleteAll(List.of(inMaths));            // Maths enrollment removed
        ArgumentCaptor<Enrollment> added = ArgumentCaptor.forClass(Enrollment.class);
        verify(enrollmentRepository).save(added.capture());                  // Science enrollment added
        assertEquals(2L, added.getValue().getBatch().getId());
        assertEquals(List.of(2L), response.batches().stream().map(StudentResponse.BatchSummary::id).toList());
    }

    @Test
    void updateKeepsExistingEnrollmentInABatchThatLaterClosed() {
        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", 7L);
        Batch closed = batch(1L, "Closed batch", false);
        Enrollment existing = new Enrollment(student, closed);

        when(studentRepository.findById(7L)).thenReturn(Optional.of(student));
        when(batchRepository.findAllById(any())).thenReturn(List.of(closed));
        when(enrollmentRepository.findByStudentIdIn(any())).thenReturn(List.of(existing));

        StudentResponse response = studentService.update(7L, request(List.of(1L)));   // must not throw

        verify(enrollmentRepository, never()).save(any());
        assertEquals(1, response.batches().size());
        assertFalse(response.batches().get(0).active());   // the response tells the UI this batch is closed
    }

    @Test
    void getUnknownStudentIsNotFound() {
        when(studentRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> studentService.get(5L));
    }

    private static StudentRequest request(List<Long> batchIds) {
        return new StudentRequest("Test Student", "Test Parent", "9876543210", null, batchIds, null);
    }

    private static Batch batch(Long id, String name, boolean active) {
        Batch batch = new Batch();
        ReflectionTestUtils.setField(batch, "id", id);
        batch.setName(name);
        batch.setSubject("Subject");
        batch.setMonthlyFee(new BigDecimal("1000.00"));
        batch.setActive(active);
        return batch;
    }
}
