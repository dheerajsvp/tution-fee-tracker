# CLAUDE.md: Tuition Centre Fee Tracker

## Project overview
Build a **Tuition Centre Fee Tracker**, a take-home assignment due Monday. A small tuition centre tracks monthly fees and pending dues.

**Stack:** React 18+ (Vite), Spring Boot 3.x (Java 17+), PostgreSQL 14+, Flyway migrations, JWT + BCrypt (Spring Security), JUnit 5 + Mockito.

**Evaluation priorities:** correct outstanding balance after partial payments, and idempotent due generation. Working, correct, understandable code beats a long list of half-finished features. A smaller working solution beats a larger broken one.

## How Claude must work in this repo
1. **Go one step at a time.** Do only the step the user asks for. Do not jump ahead.
2. **Explain every step before and after coding.** Say what is being built, why it is designed this way, and how it connects to the other parts. The user must be able to explain every line in a 30-minute review call and make a live change.
3. **Keep code simple and readable.** Prefer clear naming and small methods over clever abstractions. No unnecessary libraries.
4. **Commit after every step** with a meaningful message, for example `feat(backend): add batch CRUD with DTOs and validation`. Never one giant commit.
5. **Test the core rules.** After each backend step that touches business rules, write tests and run them.
6. **Never commit secrets.** Use environment variables and a `.env.example`.
7. **Track assumptions and decisions** in `README.md` as you go, so the final write-up is easy.
8. At the end of each step, tell the user: what was built, how to run or verify it, and what the next step is.

## Target structure
```
tuition-fee-tracker/
  backend/            Spring Boot (Maven)
  frontend/           React (Vite)
  docker-compose.yml  PostgreSQL
  .env.example
  README.md
  CLAUDE.md
```

## Core domain rules (do not break these)
- A **Student** can be enrolled in one or more **Batches**.
- A **Due** is one student, one batch, one month, with an amount.
  - It has a **unique constraint on (student_id, batch_id, month)**, so duplicates are impossible even if the service check fails.
  - Generating dues for a month twice must create nothing new the second time (idempotent).
  - Only **active** students are included.
- A **Payment** belongs to a due, with an amount, date and mode (CASH, UPI, CARD, BANK).
  - Partial payments are allowed. Overpaying a due is rejected (409 or 400).
  - **Outstanding = due amount − sum(payments)**. Compute this on the server, never trust the client.
  - Status is derived: PENDING (paid = 0), PARTIAL (0 < paid < amount), PAID (paid = amount).
- A due is **overdue** when its outstanding amount is greater than 0 and its due date has passed. Define the due date as the 10th of the month and note it in the README as an assumption.
- Use `BigDecimal` for all money. Never `double`.

---

## Step-by-step build plan

### Step 1: Scaffold and database
**What:** Create the repo structure, the Spring Boot project, the Vite React project and Docker Compose for Postgres.

**Do:**
- Generate the backend with Spring Initializr. Dependencies: Web, Security, Data JPA, Validation, PostgreSQL Driver, Flyway, Lombok (optional), springdoc-openapi (optional).
- `docker-compose.yml` runs `postgres:14` or later with a named volume.
- `application.yml` reads the DB URL, user, password and JWT secret from environment variables with safe local defaults.
- Create `.env.example` and a `.gitignore` covering `.env`, `target/`, `node_modules/`.

**Why:** Everything else depends on a running DB and a clean layout. Reading config from env vars satisfies the "no secrets committed" rule.

**Commit:** `chore: scaffold backend, frontend and docker compose`

### Step 2: Flyway migrations (schema)
**What:** The whole schema, written as versioned SQL migrations in `backend/src/main/resources/db/migration`.

**Tables:**
- `users` (id, username unique, password_hash, role)
- `batches` (id, name, subject, monthly_fee, active)
- `students` (id, name, parent_name, parent_phone, parent_email, active)
- `enrollments` (id, student_id FK, batch_id FK, joined_on, unique (student_id, batch_id))
- `dues` (id, student_id FK, batch_id FK, month as DATE for the 1st of the month, amount, **unique (student_id, batch_id, month)**)
- `payments` (id, due_id FK, amount, paid_on, mode, created_at)

**Also:**
- Add CHECK constraints (amount > 0, fee >= 0).
- Add indexes on columns used for filtering: `dues(month)`, `dues(batch_id)`, `dues(student_id)`, `payments(due_id)`.
- `V2__seed.sql` (or similar) with sample data: an admin user (BCrypt hash), 3 batches, about 8 students, enrollments and some dues and payments.

**Why:** The DB enforces correctness (uniqueness, foreign keys) independently of the code. Reviewers grade schema design at 15 points and check migrations rather than hand-run SQL.

**Commit:** `feat(db): add flyway schema and seed data`

### Step 3: Authentication (JWT + BCrypt)
**What:** Admin login and protection of all private APIs.

**Do:**
- `POST /api/auth/login` returns a JWT. Add `POST /api/auth/register` too, since the assignment mentions register and login.
- A `BCryptPasswordEncoder` bean.
- A JWT filter that validates the token on every request.
- Security config: `/api/auth/**` and Swagger are public, everything else needs the ADMIN role, enforced server-side.
- Never return the password hash in any response (use DTOs).

**Why:** Security is 5 points, but a broken auth blocks everything else. Server-side role checks are explicitly required.

**Commit:** `feat(auth): jwt login with bcrypt and secured endpoints`

### Step 4: Global error handling and shared pieces
**What:** One `@RestControllerAdvice` returning a consistent JSON error body: `{timestamp, status, error, message, path}`.

**Map:** validation errors to 400, bad or missing token to 401, wrong role to 403, not found to 404, duplicates and business conflicts to 409, anything else to 500.

**Why:** A consistent error format is a stated requirement and the frontend relies on it to show useful messages.

**Commit:** `feat(api): global exception handler`

### Step 5: Batches and Students (master-detail)
**What:** CRUD for batches, and CRUD for students including enrollment in one or more batches.

**Do:**
- Layers: Controller, Service, Repository, with request and response DTOs and `@Valid` validation.
- Pagination (`Pageable`) on list endpoints, with search by name for students.
- Student create and update accepts a list of batch ids. Deactivate instead of hard delete, since dues reference students.
- Correct status codes: 201 on create, 204 on delete, 404 on missing.

**Why:** This is the master-detail data the assignment tests. Soft deactivation keeps fee history intact.

**Commit:** `feat(backend): batch and student management with enrollments`

### Step 6: Due generation (the most important rule)
**What:** `POST /api/dues/generate?month=2026-12`

**Logic, in a transaction:**
1. Find all active students with their active batch enrollments.
2. For each enrollment, create a due for that month with the batch's current monthly fee, but only if it does not already exist (`existsByStudentIdAndBatchIdAndMonth`).
3. Return `{created: n, skipped: m}`.

**Idempotency:** the service check handles the normal case and the DB unique constraint is the safety net. If a concurrent request hits the constraint, catch the `DataIntegrityViolationException` and treat it as skipped.

**Why:** This is one of the two named evaluation points. Running it twice must change nothing.

**Tests (JUnit 5 + Mockito):**
- Generates dues for active students only.
- Second run for the same month creates 0 (negative or idempotency case).
- Inactive student is skipped.

**Commit:** `feat(dues): idempotent monthly due generation with tests`

### Step 7: Payments, partial payments, balance and receipt
**What:**
- `POST /api/payments` with dueId, amount, paidOn, mode.
- `GET /api/payments/{id}/receipt` returns a receipt DTO: receipt number, student, batch, month, amount paid, mode, date, total due, paid so far and balance remaining.

**Rules:**
- Amount must be > 0.
- Reject if amount > current outstanding (409 or 400).
- Outstanding = due.amount − sum of payments, computed in one place (a service method or JPQL query) and reused everywhere.
- Derive status (PENDING, PARTIAL, PAID) from that calculation.

**Why:** This is the second named evaluation point: a correct balance after partial payments.

**Tests:**
- Two partial payments leave the right balance (for example 1000: pay 400, then 300, balance 300).
- Paying exactly the balance gives status PAID.
- Overpaying is rejected (negative case).

**Commit:** `feat(payments): partial payments, balance calculation and receipt`

### Step 8: Reports and dashboard
**What:**
- `GET /api/reports/pending?month=&batchId=&studentId=` returns paginated rows: student, batch, month, due, paid, outstanding, overdue flag.
- `GET /api/dashboard?month=2026-12` returns `{totalDue, collected, pending}` for the month.

**Do:** Aggregate in SQL or JPQL (SUM with GROUP BY), not by loading everything into memory. Avoid N+1 queries by using joins or fetch joins.

**Why:** Reports are the "efficient queries" part of the DB score, and the dashboard must match the payment data exactly.

**Commit:** `feat(reports): pending dues report and dashboard summary`

### Step 9: Student fee history
**What:** `GET /api/students/{id}/fee-history` returns every due for the student (month, batch, amount, paid, outstanding, status) and their payments, ordered by month.

**Commit:** `feat(students): fee history endpoint`

### Step 10: Frontend (React)
**What:** A clear component structure with a UI library of your choice (Material UI, Ant Design or Tailwind).

**Pages:**
- Login
- Dashboard, with a month picker and collected vs pending
- Batches
- Students, with a form that enrolls them in batches
- Generate Dues
- Pending Dues report, with filters and a highlighted overdue row
- Record Payment and a Receipt view
- Student Fee History

**Requirements:**
- Axios (or fetch) instance that attaches the JWT.
- Store the token in `localStorage` and restore it on load, so a page refresh keeps the session. Use a protected-route component.
- Handle loading, empty and error states on every page.
- Form validation: required fields and positive amounts.
- Show server error messages from the JSON error body.

**Why:** The frontend is worth 15 points, and "session survives a refresh" is an explicit requirement.

**Commit (several small ones):** `feat(frontend): login and auth context`, `feat(frontend): batches and students pages`, and so on.

### Step 11: Tests and polish
**What:** Make sure there are at least 3 meaningful backend tests, including at least one negative case, and that they run with `mvn test`. Then run the full flow by hand: login, create batch, add student, generate dues twice, pay partially, view the report and dashboard.

**Optional, only if the core is solid:** discounts or scholarships, a reminder stub, CSV export of dues.

**Commit:** `test: core business rule tests` and `chore: final polish`

### Step 12: README (graded)
`README.md` must contain:
- Prerequisites and exact steps to start the database, backend and frontend
- Environment variables, with `.env.example` provided
- Default test accounts (the seeded admin username and password)
- API overview (Swagger link or Postman collection)
- Database design summary (a table list with relationships, or an ERD image)
- Assumptions (for example the due date is the 10th, and how overpayment is handled)
- Key design decisions (the unique constraint plus service check, BigDecimal, soft deactivation)
- What you would improve with more time
- **AI tool usage declaration:** state honestly that AI assistants were used and for what
- The command to run tests

**Commit:** `docs: add README`

---

## Final checklist before submitting
- [ ] `/backend` and `/frontend` folders with complete source
- [ ] Flyway migrations and seed data included
- [ ] No secrets committed, and `.env.example` present
- [ ] Passwords are never returned by the API
- [ ] Generating dues twice creates no duplicates
- [ ] Partial payments give the correct balance
- [ ] At least 3 backend tests pass, including a negative case
- [ ] Page refresh keeps the user logged in
- [ ] README is complete, including the AI declaration
- [ ] Git history has many meaningful commits
- [ ] I can explain every part of the code
