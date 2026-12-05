package com.tuition.feetracker.due;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface DueRepository extends JpaRepository<Due, Long> {

    boolean existsByStudentIdAndBatchIdAndMonth(Long studentId, Long batchId, LocalDate month);

    /**
     * Loads one due and locks its row (SELECT ... FOR UPDATE) until the transaction ends.
     * Only the due row is locked, not the student or batch.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Due d where d.id = :id")
    Optional<Due> findByIdForUpdate(@Param("id") Long id);

    /** All dues of one student with their batch, oldest month first, in ONE query (used by the fee history). */
    @Query("select d from Due d join fetch d.batch b where d.student.id = :studentId order by d.month, b.name")
    List<Due> findByStudentIdWithBatch(@Param("studentId") Long studentId);
}
