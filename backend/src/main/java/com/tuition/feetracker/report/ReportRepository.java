package com.tuition.feetracker.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.tuition.feetracker.due.Due;

/**
 * Read-only aggregate queries for the reports. All the summing happens in the database,
 * and each report is ONE query (joins instead of loading rows and looping).
 */
public interface ReportRepository extends Repository<Due, Long> {

    /**
     * Dues that still have something outstanding, with the total paid for each.
     * A filter left as null is ignored. HAVING keeps only dues where amount > total paid.
     * Uses the indexes on dues(month), dues(batch_id), dues(student_id) and payments(due_id).
     */
    @Query(value = """
            select new com.tuition.feetracker.report.DueRecord(
                   d.id, s.id, s.name, b.id, b.name, d.month, d.amount, sum(p.amount))
            from Due d
            join d.student s
            join d.batch b
            left join Payment p on p.due = d
            where (cast(:month as date) is null or d.month = :month)
              and (cast(:batchId as long) is null or b.id = :batchId)
              and (cast(:studentId as long) is null or s.id = :studentId)
            group by d.id, s.id, s.name, b.id, b.name, d.month, d.amount
            having d.amount > coalesce(sum(p.amount), 0)
            order by d.month, s.name, b.name
            """,
            countQuery = """
            select count(d)
            from Due d
            where (cast(:month as date) is null or d.month = :month)
              and (cast(:batchId as long) is null or d.batch.id = :batchId)
              and (cast(:studentId as long) is null or d.student.id = :studentId)
              and d.amount > coalesce((select sum(p.amount) from Payment p where p.due = d), 0)
            """)
    Page<DueRecord> findPendingDues(@Param("month") LocalDate month,
                                           @Param("batchId") Long batchId,
                                           @Param("studentId") Long studentId,
                                           Pageable pageable);

    /** Total of all dues generated for a month (null if there are none). */
    @Query("select sum(d.amount) from Due d where d.month = :month")
    BigDecimal sumDueAmountForMonth(@Param("month") LocalDate month);

    /** Total paid against the dues of a month (null if nothing was paid). */
    @Query("select sum(p.amount) from Payment p where p.due.month = :month")
    BigDecimal sumPaidForMonth(@Param("month") LocalDate month);

    /** Total of the dues of a month, one row per batch that has dues. */
    @Query("""
            select new com.tuition.feetracker.report.BatchAmount(b.id, b.name, sum(d.amount))
            from Due d
            join d.batch b
            where d.month = :month
            group by b.id, b.name
            """)
    List<BatchAmount> sumDueAmountByBatchForMonth(@Param("month") LocalDate month);

    /**
     * Total paid against the dues of a month, one row per batch that has payments.
     * Kept as its own query on purpose: joining payments onto dues in the query above would repeat
     * a due's amount once per payment and inflate the total.
     */
    @Query("""
            select new com.tuition.feetracker.report.BatchAmount(b.id, b.name, sum(p.amount))
            from Payment p
            join p.due d
            join d.batch b
            where d.month = :month
            group by b.id, b.name
            """)
    List<BatchAmount> sumPaidByBatchForMonth(@Param("month") LocalDate month);

    /** One due by id, with the total paid against it. Empty if there is no such due. */
    @Query("""
            select new com.tuition.feetracker.report.DueRecord(
                   d.id, s.id, s.name, b.id, b.name, d.month, d.amount, sum(p.amount))
            from Due d
            join d.student s
            join d.batch b
            left join Payment p on p.due = d
            where d.id = :dueId
            group by d.id, s.id, s.name, b.id, b.name, d.month, d.amount
            """)
    Optional<DueRecord> findDueById(@Param("dueId") Long dueId);

    /** Every month that has at least one due, newest first (so the screens can open on a month that has data). */
    @Query("select distinct d.month from Due d order by d.month desc")
    List<LocalDate> findMonthsWithDues();
}
