package com.tuition.feetracker.due;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.tuition.feetracker.student.Enrollment;
import com.tuition.feetracker.student.EnrollmentRepository;

/**
 * Creates the monthly dues. Running it again for the same month creates nothing (idempotent).
 *
 * Two layers protect against duplicates:
 *  1. this service checks "does this due already exist?" before saving (the normal case);
 *  2. the database has UNIQUE (student_id, batch_id, month), so even two requests racing each other
 *     cannot both insert the same due. The loser gets a constraint error, which we count as "skipped".
 *
 * This method is deliberately NOT one big transaction. In PostgreSQL a failed statement aborts the whole
 * transaction, so a race inside one big transaction could not be recovered from. Each due is saved in its
 * own short transaction instead (Spring Data's save does that), so one lost race cannot affect the others.
 * A failure half way is harmless, because running the generation again just fills in what is missing.
 */
@Service
public class DueGenerationService {

    private static final Logger log = LoggerFactory.getLogger(DueGenerationService.class);

    private final EnrollmentRepository enrollmentRepository;
    private final DueRepository dueRepository;

    public DueGenerationService(EnrollmentRepository enrollmentRepository, DueRepository dueRepository) {
        this.enrollmentRepository = enrollmentRepository;
        this.dueRepository = dueRepository;
    }

    public GenerationResult generate(YearMonth month) {
        LocalDate firstOfMonth = month.atDay(1);
        int created = 0;
        int skipped = 0;

        // Only enrollments of active students in active batches (filtered in the query)
        for (Enrollment enrollment : enrollmentRepository.findActiveEnrollments()) {
            if (createDueIfMissing(enrollment, firstOfMonth)) {
                created++;
            } else {
                skipped++;
            }
        }
        return new GenerationResult(created, skipped);
    }

    /** Returns true if a new due was saved, false if it was skipped. */
    private boolean createDueIfMissing(Enrollment enrollment, LocalDate firstOfMonth) {
        Long studentId = enrollment.getStudent().getId();
        Long batchId = enrollment.getBatch().getId();
        BigDecimal fee = enrollment.getBatch().getMonthlyFee();

        if (fee.signum() <= 0) {
            return false;   // free batch: nothing is owed, and a due must have an amount above 0
        }
        if (dueRepository.existsByStudentIdAndBatchIdAndMonth(studentId, batchId, firstOfMonth)) {
            return false;   // already generated earlier
        }
        try {
            dueRepository.save(new Due(enrollment.getStudent(), enrollment.getBatch(), firstOfMonth, fee));
            return true;
        } catch (DataIntegrityViolationException e) {
            // Another request inserted the same due between our check and our save. The database stopped the duplicate.
            log.info("Due for student {} batch {} month {} was created concurrently, skipping", studentId, batchId, firstOfMonth);
            return false;
        }
    }
}
