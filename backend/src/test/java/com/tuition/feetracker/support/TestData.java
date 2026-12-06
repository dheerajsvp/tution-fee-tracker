package com.tuition.feetracker.support;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Builds its own batches, students, dues and payments for an integration test, and deletes them afterwards,
 * so the test never depends on (or disturbs) the seed data or whatever you have clicked into the app.
 *
 * Everything it creates is named "ZZTEST ...". cleanUp() deletes by that prefix, so it also removes the leftovers
 * of an earlier run that crashed half way.
 */
public class TestData {

    public static final String PREFIX = "ZZTEST ";

    private final JdbcTemplate jdbc;

    public TestData(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        cleanUp();   // start from nothing, even if a previous run left rows behind
    }

    public long batch(String name, String monthlyFee, boolean active) {
        return jdbc.queryForObject(
                "insert into batches (name, subject, monthly_fee, active) values (?, 'Test', ?, ?) returning id",
                Long.class, PREFIX + name, new BigDecimal(monthlyFee), active);
    }

    public long student(String name, boolean active) {
        return jdbc.queryForObject(
                "insert into students (name, parent_name, parent_phone, active) values (?, 'Test Parent', '9999900000', ?) returning id",
                Long.class, PREFIX + name, active);
    }

    public void enroll(long studentId, long batchId) {
        jdbc.update("insert into enrollments (student_id, batch_id) values (?, ?)", studentId, batchId);
    }

    public long due(long studentId, long batchId, LocalDate month, String amount) {
        return jdbc.queryForObject(
                "insert into dues (student_id, batch_id, month, amount) values (?, ?, ?, ?) returning id",
                Long.class, studentId, batchId, month, new BigDecimal(amount));
    }

    /** Inserts a payment directly (payments get ascending ids, so receipts see them in the order they were added). */
    public long payment(long dueId, String amount, String paidOn, String mode) {
        return jdbc.queryForObject(
                "insert into payments (due_id, amount, paid_on, mode) values (?, ?, ?, ?) returning id",
                Long.class, dueId, new BigDecimal(amount), LocalDate.parse(paidOn), mode);
    }

    /** Deletes everything named "ZZTEST ...", children first so no foreign key is violated. */
    public void cleanUp() {
        String ownStudents = "select id from students where name like '" + PREFIX + "%'";
        String ownBatches = "select id from batches where name like '" + PREFIX + "%'";
        String ownDues = "select id from dues where student_id in (" + ownStudents + ") or batch_id in (" + ownBatches + ")";

        jdbc.update("delete from payments where due_id in (" + ownDues + ")");
        jdbc.update("delete from dues where student_id in (" + ownStudents + ") or batch_id in (" + ownBatches + ")");
        jdbc.update("delete from enrollments where student_id in (" + ownStudents + ") or batch_id in (" + ownBatches + ")");
        jdbc.update("delete from students where name like '" + PREFIX + "%'");
        jdbc.update("delete from batches where name like '" + PREFIX + "%'");
    }
}
