package com.tuition.feetracker.due;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import com.tuition.feetracker.batch.Batch;
import com.tuition.feetracker.batch.BatchRepository;
import com.tuition.feetracker.student.Enrollment;
import com.tuition.feetracker.student.EnrollmentRepository;
import com.tuition.feetracker.student.Student;
import com.tuition.feetracker.student.StudentRepository;

/**
 * Runs the real "which enrollments get billed" query against PostgreSQL. A mock cannot prove a SQL filter works.
 * Each test rolls back, so it leaves no data behind.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ActiveEnrollmentQueryTest {

    @Autowired private StudentRepository studentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;

    @Test
    void onlyActiveStudentsInActiveBatchesAreReturned() {
        Batch activeBatch = batchRepository.save(batch("Active batch", true));
        Batch closedBatch = batchRepository.save(batch("Closed batch", false));
        Student activeStudent = studentRepository.save(student("Active kid", true));
        Student inactiveStudent = studentRepository.save(student("Inactive kid", false));

        Enrollment billed = enrollmentRepository.save(new Enrollment(activeStudent, activeBatch));
        Enrollment inactiveStudentEnrollment = enrollmentRepository.save(new Enrollment(inactiveStudent, activeBatch));
        Enrollment closedBatchEnrollment = enrollmentRepository.save(new Enrollment(activeStudent, closedBatch));
        enrollmentRepository.flush();

        List<Enrollment> result = enrollmentRepository.findActiveEnrollments();

        List<Long> ids = result.stream().map(Enrollment::getId).toList();
        assertTrue(ids.contains(billed.getId()));
        assertFalse(ids.contains(inactiveStudentEnrollment.getId()), "inactive student must not be billed");
        assertFalse(ids.contains(closedBatchEnrollment.getId()), "inactive batch must not be billed");
        // and nothing inactive sneaks in from the seed data either
        assertTrue(result.stream().allMatch(e -> e.getStudent().isActive() && e.getBatch().isActive()));
    }

    private static Batch batch(String name, boolean active) {
        Batch batch = new Batch();
        batch.setName(name);
        batch.setSubject("Test");
        batch.setMonthlyFee(new BigDecimal("1000.00"));
        batch.setActive(active);
        return batch;
    }

    private static Student student(String name, boolean active) {
        Student student = new Student();
        student.setName(name);
        student.setParentName("Parent");
        student.setParentPhone("9999900000");
        student.setActive(active);
        return student;
    }
}
