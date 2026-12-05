package com.tuition.feetracker.due;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/**
 * End to end with the real database (and the seed data). Uses the far-away month 2099-01 and deletes
 * what it created, because the service commits for real.
 */
@SpringBootTest
class DueGenerationIntegrationTest {

    private static final YearMonth MONTH = YearMonth.of(2099, 1);

    @Autowired private DueGenerationService service;
    @Autowired private DueRepository dueRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void cleanUp() {
        jdbc.update("delete from dues where month = ?", LocalDate.of(2099, 1, 1));
    }

    @Test
    void generatingTwiceCreatesNoDuplicates() {
        GenerationResult first = service.generate(MONTH);
        long afterFirst = countDues();

        GenerationResult second = service.generate(MONTH);
        long afterSecond = countDues();

        assertTrue(first.created() > 0, "seed data has active enrollments, so the first run must create dues");
        assertEquals(0, first.skipped());
        assertEquals(0, second.created(), "second run must create nothing");
        assertEquals(first.created(), second.skipped());
        assertEquals(afterFirst, afterSecond, "row count must not change on the second run");
    }

    @Test
    void inactiveStudentGetsNoDue() {
        service.generate(MONTH);

        // seed student 8 (Neha Joshi) is inactive but enrolled in an active batch
        Integer duesForInactiveStudent = jdbc.queryForObject(
                "select count(*) from dues d join students s on s.id = d.student_id where d.month = ? and s.active = false",
                Integer.class, LocalDate.of(2099, 1, 1));
        assertEquals(0, duesForInactiveStudent);
    }

    @Test
    void databaseItselfRejectsADuplicateDueEvenIfTheServiceCheckIsBypassed() {
        service.generate(MONTH);
        Due existing = dueRepository.findAll().stream()
                .filter(d -> d.getMonth().equals(LocalDate.of(2099, 1, 1))).findFirst().orElseThrow();

        Due duplicate = new Due(studentRepository.getReferenceById(existing.getStudent().getId()),
                batchRepository.getReferenceById(existing.getBatch().getId()),
                existing.getMonth(), existing.getAmount());

        assertThrows(DataIntegrityViolationException.class, () -> dueRepository.saveAndFlush(duplicate));
    }

    private long countDues() {
        Long count = jdbc.queryForObject("select count(*) from dues where month = ?", Long.class, LocalDate.of(2099, 1, 1));
        return count == null ? 0 : count;
    }
}
