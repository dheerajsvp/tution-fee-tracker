-- Schema for the Tuition Centre Fee Tracker.
-- The database enforces the key rules itself (uniqueness, foreign keys, CHECKs),
-- so they hold even if application code has a bug.

CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,            -- BCrypt hash, never the plain password
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN'))
);

CREATE TABLE batches (
    id          BIGSERIAL     PRIMARY KEY,
    name        VARCHAR(100)  NOT NULL,
    subject     VARCHAR(100)  NOT NULL,
    monthly_fee NUMERIC(10,2) NOT NULL CHECK (monthly_fee >= 0),
    active      BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE students (
    id           BIGSERIAL    PRIMARY KEY,
    name         VARCHAR(100) NOT NULL,
    parent_name  VARCHAR(100) NOT NULL,
    parent_phone VARCHAR(20)  NOT NULL,
    parent_email VARCHAR(150),
    active       BOOLEAN      NOT NULL DEFAULT TRUE   -- deactivate instead of delete: dues reference students
);

-- Which student attends which batch (many-to-many).
CREATE TABLE enrollments (
    id         BIGSERIAL PRIMARY KEY,
    student_id BIGINT    NOT NULL REFERENCES students (id),
    batch_id   BIGINT    NOT NULL REFERENCES batches (id),
    joined_on  DATE      NOT NULL DEFAULT CURRENT_DATE,
    CONSTRAINT uq_enrollment UNIQUE (student_id, batch_id)
);

-- One fee owed: one student, one batch, one month.
-- amount is a snapshot of the batch fee at generation time, so later fee changes don't rewrite history.
CREATE TABLE dues (
    id         BIGSERIAL     PRIMARY KEY,
    student_id BIGINT        NOT NULL REFERENCES students (id),
    batch_id   BIGINT        NOT NULL REFERENCES batches (id),
    month      DATE          NOT NULL CHECK (EXTRACT(DAY FROM month) = 1),   -- always the 1st of the month
    amount     NUMERIC(10,2) NOT NULL CHECK (amount > 0),
    -- Safety net for idempotent generation: duplicates are impossible even if the service check fails.
    CONSTRAINT uq_due_student_batch_month UNIQUE (student_id, batch_id, month)
);

-- A payment (possibly partial) against a due.
CREATE TABLE payments (
    id         BIGSERIAL     PRIMARY KEY,
    due_id     BIGINT        NOT NULL REFERENCES dues (id),
    amount     NUMERIC(10,2) NOT NULL CHECK (amount > 0),
    paid_on    DATE          NOT NULL,
    mode       VARCHAR(10)   NOT NULL CHECK (mode IN ('CASH', 'UPI', 'CARD', 'BANK')),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

-- Indexes for the columns used in filters, joins and report aggregation.
CREATE INDEX idx_dues_month       ON dues (month);
CREATE INDEX idx_dues_batch_id    ON dues (batch_id);
CREATE INDEX idx_dues_student_id  ON dues (student_id);
CREATE INDEX idx_payments_due_id  ON payments (due_id);
CREATE INDEX idx_enrollments_batch_id ON enrollments (batch_id);
