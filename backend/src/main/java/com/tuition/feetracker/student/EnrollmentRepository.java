package com.tuition.feetracker.student;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    /**
     * Loads the enrollments (with their batch and student) of many students in ONE query.
     * Using this for a whole page of students avoids one extra query per student (the N+1 problem).
     */
    @Query("select e from Enrollment e join fetch e.batch join fetch e.student where e.student.id in :studentIds order by e.batch.name")
    List<Enrollment> findByStudentIdIn(@Param("studentIds") Collection<Long> studentIds);

    /** Enrollments that should be billed: the student is active AND the batch is active. */
    @Query("select e from Enrollment e join fetch e.student s join fetch e.batch b where s.active = true and b.active = true")
    List<Enrollment> findActiveEnrollments();
}
