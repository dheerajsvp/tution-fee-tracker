package com.tuition.feetracker.due;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DueRepository extends JpaRepository<Due, Long> {

    boolean existsByStudentIdAndBatchIdAndMonth(Long studentId, Long batchId, LocalDate month);
}
