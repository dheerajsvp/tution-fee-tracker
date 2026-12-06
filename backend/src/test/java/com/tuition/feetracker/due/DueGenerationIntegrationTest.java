package com.tuition.feetracker.due;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.tuition.feetracker.batch.BatchRepository;
import com.tuition.feetracker.student.StudentRepository;
import com.tuition.feetracker.support.TestData;

/**
 * End to end with the real database. It builds its OWN students and batches (see TestData), so it does not depend on
 * the seed or on what you have set up in the app, and it checks only its own rows. It uses the far-away month
 * January 2099 and deletes every due of that month afterwards, because the service commits for real.
 *
 * Its enrolments:  Active pupil in an open 700 batch (billed),  in a FREE batch (not billed),  in a CLOSED batch (not billed),
 *                  and an Inactive pupil in the open batch (not billed).
 */
@SpringBootTest
class DueGenerationIntegrationTest {

    private static final YearMonth MONTH = YearMonth.of(2099, 1);
    private static final LocalDate FIRST_OF_MONTH = LocalDate.of(2099, 1, 1);

    @Autowired private DueGenerationService service;
    @Autowired private DueRepository dueRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private JdbcTemplate jdbc;

    private TestData data;
    private long openBatch, freeBatch, closedBatch, activePupil, inactivePupil;

    @BeforeEach
    void setUp() {
        deleteGeneratedDues();
        data = new TestData(jdbc);
        openBatch = data.batch("Open", "700.00", true);
        freeBatch = data.batch("Free", "0.00", true);
        closedBatch = data.batch("Closed", "900.00", false);
        activePupil = data.student("Active", true);
        inactivePupil = data.student("Inactive", false);
        data.enroll(activePupil, openBatch);
        data.enroll(activePupil, freeBatch);
        data.enroll(activePupil, closedBatch);
        data.enroll(inactivePupil, openBatch);
    }

    @AfterEach
    void tearDown() {
        deleteGeneratedDues();   // dues first: they point at the test students and batches
        data.cleanUp();
    }

    @Test
    void generatingTwiceCreatesNoDuplicates() {
        GenerationResult first = service.generate(MONTH);
        long monthRowsAfterFirst = countDuesOfMonth();
        long ownRowsAfterFirst = countDuesOf(activePupil, openBatch);

        GenerationResult second = service.generate(MONTH);

        assertTrue(first.created() >= 1, "at least the test pupil's due must be created");
        assertEquals(1, ownRowsAfterFirst, "exactly one due for the active pupil in the open batch");
        assertEquals(0, second.created(), "second run must create nothing");
        assertEquals(first.created() + first.skipped(), second.skipped(), "everything the first run saw is skipped now");
        assertEquals(monthRowsAfterFirst, countDuesOfMonth(), "row count for the month must not change on the second run");
        assertEquals(1, countDuesOf(activePupil, openBatch));
    }

    @Test
    void theDueUsesTheBatchFeeAndOnlyBillableEnrolmentsGetOne() {
        service.generate(MONTH);

        BigDecimal amount = jdbc.queryForObject("select amount from dues where student_id = ? and batch_id = ? and month = ?",
                BigDecimal.class, activePupil, openBatch, FIRST_OF_MONTH);
        assertEquals(new BigDecimal("700.00"), amount);
        assertEquals(0, countDuesOf(inactivePupil, openBatch), "an inactive student must not be billed");
        assertEquals(0, countDuesOf(activePupil, freeBatch), "a free batch (fee 0) has nothing to bill");
        assertEquals(0, countDuesOf(activePupil, closedBatch), "an inactive batch must not be billed");
    }

    @Test
    void databaseItselfRejectsADuplicateDueEvenIfTheServiceCheckIsBypassed() {
        service.generate(MONTH);

        Due duplicate = new Due(studentRepository.getReferenceById(activePupil), batchRepository.getReferenceById(openBatch),
                FIRST_OF_MONTH, new BigDecimal("700.00"));

        assertThrows(DataIntegrityViolationException.class, () -> dueRepository.saveAndFlush(duplicate));
    }

    private void deleteGeneratedDues() {
        jdbc.update("delete from dues where month = ?", FIRST_OF_MONTH);
    }

    private long countDuesOfMonth() {
        Long count = jdbc.queryForObject("select count(*) from dues where month = ?", Long.class, FIRST_OF_MONTH);
        return count == null ? 0 : count;
    }

    private long countDuesOf(long studentId, long batchId) {
        Long count = jdbc.queryForObject("select count(*) from dues where student_id = ? and batch_id = ? and month = ?",
                Long.class, studentId, batchId, FIRST_OF_MONTH);
        return count == null ? 0 : count;
    }
}
