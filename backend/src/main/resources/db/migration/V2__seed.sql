-- Sample data for local development and demos.
-- Login: admin / admin123 (BCrypt hash below). Change it outside local use.
-- Only Oct/Nov 2026 dues are seeded, so "Generate Dues" for 2026-12 can be demonstrated live.

INSERT INTO users (username, password_hash, role) VALUES
    ('admin', '$2a$10$BPdM1FxYJD4o33ndLBzZzuK/c614aS8t/uESdyDVA56Y07gv4.mCC', 'ADMIN');

INSERT INTO batches (id, name, subject, monthly_fee, active) VALUES
    (1, 'Maths Class 10',  'Mathematics',    1500.00, TRUE),
    (2, 'Science Class 9', 'Science',        1200.00, TRUE),
    (3, 'Spoken English',  'English',         800.00, TRUE);

INSERT INTO students (id, name, parent_name, parent_phone, parent_email, active) VALUES
    (1, 'Aarav Sharma', 'Rajesh Sharma', '9876500001', 'rajesh.sharma@example.com', TRUE),
    (2, 'Diya Patel',   'Mehul Patel',   '9876500002', 'mehul.patel@example.com',   TRUE),
    (3, 'Kabir Singh',  'Harpreet Singh','9876500003', NULL,                         TRUE),
    (4, 'Meera Nair',   'Suresh Nair',   '9876500004', 'suresh.nair@example.com',   TRUE),
    (5, 'Rohan Gupta',  'Anil Gupta',    '9876500005', NULL,                         TRUE),
    (6, 'Sana Khan',    'Imran Khan',    '9876500006', 'imran.khan@example.com',    TRUE),
    (7, 'Vikram Rao',   'Prakash Rao',   '9876500007', NULL,                         TRUE),
    (8, 'Neha Joshi',   'Sunil Joshi',   '9876500008', NULL,                         FALSE);  -- inactive: skipped by due generation

INSERT INTO enrollments (student_id, batch_id, joined_on) VALUES
    (1, 1, '2026-09-01'), (1, 2, '2026-09-01'),
    (2, 1, '2026-09-01'),
    (3, 2, '2026-09-15'), (3, 3, '2026-09-15'),
    (4, 1, '2026-10-01'), (4, 3, '2026-10-01'),
    (5, 2, '2026-10-01'),
    (6, 3, '2026-10-01'),
    (7, 1, '2026-10-01'),
    (8, 2, '2026-09-01');

-- October: one fully paid due, so fee history has more than one month.
INSERT INTO dues (id, student_id, batch_id, month, amount) VALUES
    (11, 1, 1, '2026-10-01', 1500.00);

-- November dues: a mix of PENDING, PARTIAL and PAID (all past the 10th, so unpaid ones are overdue).
INSERT INTO dues (id, student_id, batch_id, month, amount) VALUES
    (1,  1, 1, '2026-11-01', 1500.00),
    (2,  1, 2, '2026-11-01', 1200.00),
    (3,  2, 1, '2026-11-01', 1500.00),
    (4,  3, 2, '2026-11-01', 1200.00),
    (5,  3, 3, '2026-11-01',  800.00),
    (6,  4, 1, '2026-11-01', 1500.00),
    (7,  4, 3, '2026-11-01',  800.00),
    (8,  5, 2, '2026-11-01', 1200.00),
    (9,  6, 3, '2026-11-01',  800.00),
    (10, 7, 1, '2026-11-01', 1500.00),
    (12, 8, 2, '2026-11-01', 1200.00);   -- inactive student keeps fee history

INSERT INTO payments (due_id, amount, paid_on, mode) VALUES
    (11, 1500.00, '2026-10-05', 'UPI'),    -- Oct due: PAID
    (1,  1500.00, '2026-11-03', 'UPI'),    -- PAID
    (2,   700.00, '2026-11-04', 'CASH'),   -- PARTIAL: two payments, 1000 of 1200 paid, balance 200
    (2,   300.00, '2026-11-18', 'CASH'),
    (3,  1000.00, '2026-11-06', 'CARD'),   -- PARTIAL: balance 500
    (4,  1200.00, '2026-11-02', 'BANK'),   -- PAID
    (6,   500.00, '2026-11-12', 'UPI'),    -- PARTIAL: balance 1000
    (7,   800.00, '2026-11-05', 'CASH'),   -- PAID
    (9,   400.00, '2026-11-09', 'UPI');    -- PARTIAL: balance 400
    -- dues 5, 8, 10, 12 stay PENDING

-- Rows above used explicit ids, so move the sequences past them to avoid clashes with future inserts.
SELECT setval('batches_id_seq',     (SELECT MAX(id) FROM batches));
SELECT setval('students_id_seq',    (SELECT MAX(id) FROM students));
SELECT setval('dues_id_seq',        (SELECT MAX(id) FROM dues));
