# Tuition Centre Fee Tracker

A small web app for a tuition centre to track **monthly fees and pending dues**: an admin creates batches, enrols students, generates each month's dues, records (partial) payments with receipts, and sees who still owes what.

**Stack:** React 19 (Vite) + Tailwind CSS · Spring Boot 3.5 (Java 17+) · PostgreSQL 16 · Flyway · JWT + BCrypt (Spring Security) · JUnit 5 + Mockito · Vitest + React Testing Library.

**What is in it** (the must-have list of the assignment, all done):
- Admin login, with a session that survives a page refresh
- Batches (name, subject, monthly fee) and students (with parent contact), each student in one or more batches
- **Generate dues** for a chosen month for all active students. Running it twice never creates duplicates
- **Record payments** (amount, date, mode), including **partial payments**, with a printable **receipt**
- **Pending dues report** by month, batch and student, with an **overdue highlight**
- **Dashboard**: total due, collected and pending for the selected month, plus a bar per batch showing which batches still owe
- **Student fee history** page

### Screenshots

Taken from the running app with the sample data (November 2026).

| Login | Dashboard |
| --- | --- |
| ![Login page](docs/screenshots/login.png) | ![Dashboard with totals and fees by batch](docs/screenshots/dashboard.png) |

| Pending dues (overdue rows marked) | Receipt after a part payment |
| --- | --- |
| ![Pending dues report](docs/screenshots/pending-dues.png) | ![Receipt showing the balance remaining](docs/screenshots/receipt.png) |

<details>
<summary>More screenshots: generating dues twice, recording a payment, fee history</summary>

**Generate dues, run again for a month that already has dues.** Nothing new is created, so duplicates cannot happen:

![Generate dues: second run creates nothing](docs/screenshots/generate-dues.png)

**Record payment.** The outstanding balance (due amount minus everything paid so far) is shown before paying:

![Record payment page](docs/screenshots/record-payment.png)

**Student fee history.** Every due with its payments; the part payments add up to the balance:

![Student fee history](docs/screenshots/fee-history.png)

</details>



---

## 1. Run it

### Prerequisites
- **Docker** (Docker Desktop on Windows/Mac), running
- **JDK 17 or newer** (tested on JDK 24). `JAVA_HOME` must point to a real JDK
- **Node 22.12 or newer** (tested on Node 24)
- Internet on the first run (Maven and npm download their dependencies). Maven itself is not needed: the project has the Maven wrapper.

### Steps
```bash
# 1. Database: PostgreSQL 16 in Docker, published on host port 5433
docker compose up -d

# 2. Backend: API on http://localhost:8080
#    Flyway creates the tables and loads the sample data on the first start.
cd backend
./mvnw spring-boot:run            # on Windows cmd/PowerShell: .\mvnw.cmd spring-boot:run

# 3. Frontend (in a second terminal): http://localhost:5173
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173** and sign in with the account below.

**If something does not start**
- *"password authentication failed" / connection refused*: the database is not running, or another PostgreSQL owns the port. This project uses host port **5433** on purpose, so it does not clash with a PostgreSQL on 5432.
- *`JAVA_HOME` is not defined correctly*: point it at a JDK 17+ (for example `export JAVA_HOME="/c/Program Files/Java/jdk-24"` in bash, or `$env:JAVA_HOME = "C:\Program Files\Java\jdk-24"` in PowerShell).
- *Start the database from scratch* (this deletes its data, and the sample data is loaded again): `docker compose down -v` and then `docker compose up -d`.

### Environment variables
Everything has a local default, so **no configuration is needed to run locally**. `.env.example` lists the variables.

| Variable | Default | Used by | Meaning |
|---|---|---|---|
| `DB_NAME` | `feetracker` | Docker Compose | Name of the database it creates |
| `DB_USER` | `feetracker` | Compose, backend | Database user |
| `DB_PASSWORD` | `feetracker` | Compose, backend | Database password |
| `DB_URL` | `jdbc:postgresql://localhost:5433/feetracker` | backend | JDBC URL |
| `JWT_SECRET` | a local-only placeholder | backend | Secret that signs login tokens (at least 32 bytes) |
| `JWT_EXPIRATION_MINUTES` | `60` | backend | How long a login lasts |

**Who reads what:** Docker Compose reads a `.env` file placed next to `docker-compose.yml`. The **backend does not read `.env`**: it reads real environment variables and falls back to the defaults above. So if you change a value, set it for both. `.env.example` is deliberately identical to the defaults, so copying it unchanged is harmless. No real secret is committed (`.env` is git-ignored). **Change `DB_PASSWORD` and `JWT_SECRET` for anything beyond local use.**

### Default test account
| Role | Username | Password |
|---|---|---|
| ADMIN (the only role) | `admin` | `admin123` |

There is only one role, because the assignment describes a single admin. The account is created by the seed migration (with a BCrypt hash). `POST /api/auth/register` creates further admins, but **only a logged-in admin can call it** (see "Assumptions").

### A 3-minute tour (with the sample data)
1. Sign in as `admin`. The **Dashboard** opens on the newest month that has dues, **November 2026**: **₹13,200 due, ₹6,400 collected, ₹6,800 pending** (the month shortcuts above the cards jump to other months). Press **View pending dues** to see the 8 dues behind that number, with overdue rows in red.
2. On **Pending dues**, press **Record payment** on Aarav Sharma's Science Class 9 row. He has paid ₹700 + ₹300 of ₹1,200, so **₹200 is outstanding**. Try ₹250 (refused), then pay ₹200 (the due becomes Paid, and a receipt appears).
3. **Generate Dues** for **December 2026**: it creates the dues for every active student in an active batch. Press it again: **0 new, nothing duplicated**.
4. **Students**, then **History** on a student: every month, with the payments under each due and links to their receipts.

The sample data (`V2__seed.sql`): 1 admin, 3 batches, 8 students (Neha Joshi is inactive, to show she is skipped), 11 enrolments, October and November 2026 dues, and 9 payments covering paid, partly paid and unpaid dues. December is deliberately not seeded, so you can generate it live.

---

## 2. The two rules the assignment grades

### Idempotent due generation: `POST /api/dues/generate?month=2026-12`
Creates one due per **active student × active batch** enrolment, using the batch's current fee. A second run for the same month creates nothing. Returns `{created, skipped}`.

Two layers stop duplicates:
1. the service checks `existsByStudentIdAndBatchIdAndMonth` before saving (the normal case);
2. the database has **`UNIQUE (student_id, batch_id, month)`**. If two requests race and both pass the check, the database rejects the second insert and the service counts it as skipped.

Each due is saved in its own short transaction, deliberately **not** one big one: in PostgreSQL a failed statement aborts the whole transaction, so a lost race could not be recovered from inside it. A failure half way is harmless, because running it again fills in what is missing. Checked with 6 simultaneous requests: exactly one row per (student, batch).

### Correct outstanding balance after partial payments
**`outstanding = due amount − sum(payments)`**, calculated **on the server, in exactly one place** (`DueBalance.of`), and reused by payments, receipts, reports, the dashboard and the fee history. The client is never trusted to send a balance. **Status** is derived and never stored: `PENDING` (nothing paid), `PARTIAL` (some paid), `PAID` (fully paid).

- Overpaying a due, or paying one that is already settled, is rejected with **409**.
- Recording a payment first **locks the due row** (`SELECT ... FOR UPDATE`), so two simultaneous payments cannot both pass the "not more than outstanding" check and together overpay. A test fires two full payments at the same moment: exactly one succeeds. With the lock removed, both succeeded.
- Example: a 1000 due, pay 400, then 300: balance 300, status `PARTIAL`. Pay 300 more: `PAID`.
- A receipt shows the due **as it was at that payment**, so an old receipt does not change when later payments arrive.

---

## 3. API overview
All endpoints except login need `Authorization: Bearer <token>` with the ADMIN role, enforced on the server. There is no Swagger page (it is optional); the table below is the full list, and every request and response is a DTO (entities are never returned).

| Method and path | Purpose | Success |
|---|---|---|
| `POST /api/auth/login` | Public. `{username, password}` returns `{token, username, role}` | 200 |
| `POST /api/auth/register` | Create another admin (admin token required) | 201 |
| `POST /api/batches` | Create a batch `{name, subject, monthlyFee}` | 201 |
| `GET /api/batches`, `GET /api/batches/{id}` | List (paged) / read | 200 |
| `PUT /api/batches/{id}` | Update; send `active: true` to re-activate | 200 |
| `DELETE /api/batches/{id}` | Deactivate (not a hard delete) | 204 |
| `POST /api/students` | Create with `batchIds` (at least one) | 201 |
| `GET /api/students?search=` | List (paged), name contains | 200 |
| `GET /api/students/{id}` | Read, with batches | 200 |
| `PUT /api/students/{id}` | Update details and enrolments | 200 |
| `DELETE /api/students/{id}` | Deactivate (fee history is kept) | 204 |
| `GET /api/students/{id}/fee-history` | Every due with its payments, plus totals | 200 |
| `POST /api/dues/generate?month=2026-12` | Generate the month's dues. `{created, skipped}` | 200 |
| `GET /api/dues/months` | The months that have dues, newest first (the dashboard opens on the first one) | 200 |
| `GET /api/dues/{id}` | One due with its current balance | 200 |
| `POST /api/payments` | Record a payment `{dueId, amount, paidOn, mode}` (`CASH`, `UPI`, `CARD`, `BANK`) | 201 |
| `GET /api/payments/{id}/receipt` | Receipt as at that payment | 200 |
| `GET /api/reports/pending?month=&batchId=&studentId=&page=&size=` | Dues with something owed, with an overdue flag | 200 |
| `GET /api/dashboard?month=2026-11` | `{month, totalDue, collected, pending}` | 200 |
| `GET /api/dashboard/batches?month=2026-11` | Same totals split by batch, most pending first: `[{batchId, batchName, totalDue, collected, pending}]` | 200 |

**Conventions**
- **Errors** always have the same JSON body: `{timestamp, status, error, message, path}`. 400 validation (the message lists each bad field), 401 no or bad token, 403 wrong role, 404 not found, 405 wrong method, 409 duplicate or business-rule conflict, 500 unexpected (a generic message to the client; details only in the server log).
- **Pagination:** `?page=0&size=20` (default 20, maximum 100) on every list, answered as `{content, page, size, totalElements, totalPages}`. An unknown `sort` field gives 400.
- **Months** are written `yyyy-MM` (for example `2026-12`) and stored as the 1st of the month.
- **Money** is sent and received as numbers with 2 decimals, and kept as `BigDecimal` / `NUMERIC(10,2)`, never as floating point.

Quick try without the UI:
```bash
curl -s -H "Content-Type: application/json" -d '{"username":"admin","password":"admin123"}' http://localhost:8080/api/auth/login
curl -s -X POST -H "Authorization: Bearer <paste the token>" "http://localhost:8080/api/dues/generate?month=2026-12"
```

---

## 4. Database design
Schema and sample data are **Flyway migrations** in `backend/src/main/resources/db/migration` (`V1__schema.sql`, `V2__seed.sql`). Hibernate only *validates* that the entities match (`ddl-auto: validate`); it never changes the schema.

```mermaid
erDiagram
    BATCHES  ||--o{ ENROLLMENTS : "has"
    STUDENTS ||--o{ ENROLLMENTS : "attends"
    STUDENTS ||--o{ DUES        : "owes"
    BATCHES  ||--o{ DUES        : "is billed in"
    DUES     ||--o{ PAYMENTS    : "is paid by"
    USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
    }
    BATCHES {
        bigint id PK
        varchar name
        varchar subject
        numeric monthly_fee
        boolean active
    }
    STUDENTS {
        bigint id PK
        varchar name
        varchar parent_name
        varchar parent_phone
        varchar parent_email
        boolean active
    }
    ENROLLMENTS {
        bigint id PK
        bigint student_id FK
        bigint batch_id FK
        date joined_on
    }
    DUES {
        bigint id PK
        bigint student_id FK
        bigint batch_id FK
        date month "1st of the month"
        numeric amount
    }
    PAYMENTS {
        bigint id PK
        bigint due_id FK
        numeric amount
        date paid_on
        varchar mode
        timestamptz created_at
    }
```

**Constraints (the database enforces correctness even if the code has a bug)**
- `dues`: **`UNIQUE (student_id, batch_id, month)`**, `amount > 0`, and `month` must be the 1st of a month (`CHECK`).
- `enrollments`: `UNIQUE (student_id, batch_id)`.
- `payments`: `amount > 0`, `mode` in `CASH/UPI/CARD/BANK`.
- `batches`: `monthly_fee >= 0`. `users`: `username` unique, `role` limited to `ADMIN`.
- All foreign keys are enforced, and every column that must have a value is `NOT NULL`.

**Indexes** on what the screens filter and join by: `dues(month)`, `dues(batch_id)`, `dues(student_id)`, `payments(due_id)`, `enrollments(batch_id)`.

**Efficient queries:** the reports are one SQL statement each (`dues` JOIN `students` JOIN `batches` LEFT JOIN `payments`, `SUM ... GROUP BY ... HAVING`), not loops over loaded rows. Lists of students load their batches with one extra query for the whole page, and the fee history uses a fixed three queries. There are no N+1 queries.

---

## 5. Frontend
`frontend/src`: `api/` (one small function per endpoint, and one axios client that attaches the token), `auth/` (session, provider, protected route), `components/` (layout, modal, pagination, loading/empty/error states, status badge, form field), `hooks/` (`useApi`, `useDebouncedValue`), `pages/` (one file per screen), `utils/`, and `__tests__/`.

| Page | What it does |
|---|---|
| **Login** | A two-panel page (what the app is for, next to the form). Validates the form, shows the server's error. The session is kept in `localStorage`, so **a refresh keeps you signed in**; an expired token sends you back to login |
| **Dashboard** | Opens on the newest month that has dues; month picker and one-click month shortcuts; due / collected / pending cards, a progress bar, a "Fees by batch" card (green collected / red pending per batch, a batch that owes links to the pending list filtered to it), and a link to that month's pending list |
| **Batches** | List, create, edit, deactivate (with a confirmation) |
| **Students** | Search by name, create/edit with a batch checklist, deactivate. Closed batches show as grey struck-through chips |
| **Generate Dues** | Month picker; the result is explained in words ("Created 10 new dues…", "Nothing new… no duplicates were created") |
| **Pending Dues** | Filters for month, batch and student; overdue rows are tinted red and labelled; a **Record payment** link on each row |
| **Record Payment** | Shows the due and its outstanding balance, a "pay the full balance" shortcut; the server's message appears if it refuses |
| **Receipt** | Printable; the navigation is hidden when printing |
| **Fee History** | Totals, each month's due with its payments nested under it, links to receipts |

**Look and feel:** a quiet, "ledger" style: flat white surfaces on a warm off-white page, hairline borders instead of shadows, generous spacing, and one accent colour. Colour is otherwise reserved for meaning (green = collected, red = pending or overdue, amber = nothing paid yet). The brand colour (a deep teal) and the font (Plus Jakarta Sans, bundled with the app so it needs no internet) are defined once in `index.css`, so restyling the whole app means changing a few lines. The icons are small hand-drawn SVGs in `components/icons.jsx` (no icon library). The buttons share three styles (`btn-primary`, `btn-secondary`, `btn-danger`), so every page looks the same. Every page has **loading, empty and error states** (with a Retry button) and validates forms before sending; the server validates again and its message is shown. Private pages sit behind a protected route. In development, Vite forwards `/api` to the backend, so the browser talks to a single origin and no CORS configuration is needed.

---

## 6. Assumptions (where the assignment was open)
1. **`/api/auth/register` is admin-only.** The assignment asks for register and login, but an open register endpoint would let anyone make themselves ADMIN and read children's and parents' data. The seeded admin creates further admins.
2. **The due date is the 10th of the month.** A due is *overdue* when something is still owed and today is **after** the 10th (the 10th itself is on time). The month is stored as the 1st, so the due date is derived, not stored.
3. **A due's amount is a snapshot** of the batch fee at generation time, so changing a fee later never rewrites past dues.
4. **Free batches (fee 0) are skipped** by generation and counted as skipped: nothing is owed, and a due must be above 0.
5. **Overpaying is rejected with 409** (the assignment allows 400 or 409): the request is valid, but clashes with the due's current state.
6. **"Collected for a month" means payments made against that month's dues**, whenever they were paid. This keeps the dashboard's pending figure equal to the sum of the pending report for the same month.
7. **Deactivate, never delete**, for students and batches, because dues and payments reference them. An inactive student keeps their fee history. Re-activate from the Edit form.
8. A student can only be **newly** enrolled in an active batch. An existing enrolment in a batch that closed later is kept.
9. **`joined_on` is not used** by generation: a student is billed for any month you generate. Generate only the months you mean to bill. Past and future months are both accepted.
10. **Payments cannot be edited or deleted** (not asked for). A mistaken payment would need a correction feature.
11. A receipt number is `RCP-` plus the payment id padded to 6 digits.
12. Amounts are shown in rupees (₹), since the centre is in India.
13. **The JVM time zone is fixed to `Asia/Kolkata`** (`TimeZoneInitializer`), so "today" is the centre's local date for overdue checks. It also avoids a startup failure: some JDKs report the old zone name `Asia/Calcutta`, which PostgreSQL 16 rejects.
14. PostgreSQL is published on host port **5433**, so it does not collide with a PostgreSQL that already uses 5432.
15. Student search is by name only. The batch and student dropdowns load up to 100 options (the page-size maximum), plenty for one centre.

## 7. Key design decisions
- **Layered backend** (controller, service, repository) with DTOs everywhere. Services throw `ResourceNotFoundException` / `ConflictException`; one `@RestControllerAdvice` turns every exception into the same JSON error. 401 and 403 from the security filters use the same body.
- **The database is the safety net:** unique, foreign key and CHECK constraints, so the rules hold even if code has a bug. The service checks first for friendly behaviour; the constraint guarantees it.
- **`BigDecimal` and `NUMERIC(10,2)` for all money.** Never `double`.
- **One place for the balance rule** (`DueBalance`), so the screens can never disagree about what is owed.
- **Concurrency handled on purpose:** unique constraint plus per-due transactions for generation; a row lock for payments. Both are covered by tests that fail when the protection is removed.
- **SQL aggregation, not loops:** reports use joins, `SUM`, `GROUP BY` and `HAVING`, with a separate count query for paging.
- **Stateless JWT** (HS384) with BCrypt passwords. The filter reloads the user on each request, so a token for a deleted user stops working. Login failures give one message for "unknown user" and "wrong password". CSRF is off because the token travels in a header, not a cookie.
- **Our own `PageResponse`** instead of Spring's `PageImpl`, whose JSON shape is not a stable public format.
- **Frontend:** small reusable pieces and one `useApi` hook, so every page gets loading, empty and error states the same way. Tailwind CSS (the assignment allows any UI library).

---

## 8. Tests
```bash
# Backend: 77 tests (JUnit 5 + Mockito). PostgreSQL must be running (docker compose up -d)
cd backend && ./mvnw test

# Frontend: 35 tests (Vitest + React Testing Library). No servers needed
cd frontend && npm test
```
**Backend** (13 test classes): unit tests with Mockito for the business rules, and integration tests against the real database.
- *Due generation:* creates dues with the batch fee; the second run creates 0; an existing due is not saved again; a race lost to the unique constraint counts as skipped; free batches, inactive students and inactive batches are skipped; the database itself rejects a duplicate.
- *Payments and balance:* the 1000 example (400 then 300, balance 300), paying exactly the balance gives `PAID`, **overpaying is rejected**, paying a settled due is rejected, two simultaneous full payments cannot overpay, receipts show the balance as at each payment.
- *Reports:* only dues with something owed are listed, filters and paging, the overdue rule on and around the 10th, the dashboard and the report agree exactly, empty months.
- *Fee history, error format (400, 401, 403, 404, 409), the student enrolment rules.*

The integration tests **build their own data** (`support/TestData`, rows named `ZZTEST ...` in far-future months) and delete it afterwards, so they pass on a fresh database and on one where you have clicked around. The only seeded data they rely on is the `admin` account. This was checked by deliberately messing up the data before a run, and by planting bugs (removing the overpayment check, the row lock, the `HAVING` filter, the active-student filter and more): each one made a test fail.

**Frontend:** signing in, the errors, the redirect for logged-out visitors and returning to the page you asked for; the click-through from Pending dues to the payment page, form validation without calling the server, "pay the full balance" and the receipt, the server's error being shown, the fee history, the dashboard and its links.

*Windows note:* do not `import { describe, it } from 'vitest'` in test files. In this setup it loads a second copy of the runner and every suite fails; `vite.config.js` enables Vitest's globals instead.

---

## 9. What I would improve with more time
- **Correct payment mistakes safely:** void or reverse a payment with an audit trail, instead of the current "payments are final".
- **Roles and user management:** a read-only staff role, and a screen to manage admins (today only the API can create one).
- **Safer sessions:** short-lived access tokens with refresh, and an httpOnly cookie instead of `localStorage` (which a cross-site scripting bug could read), plus login rate limiting.
- **API documentation:** Swagger/OpenAPI, or a Postman collection.
- **The stretch items:** discounts and scholarships, an email or SMS reminder for overdue dues, CSV export of dues.
- **Proration:** use `joined_on` so a student who joins mid-month is billed fairly, and make the due day configurable.
- **Scale and polish:** searchable pickers instead of 100-item dropdowns, paging on the fee history, PDF receipts, and the backend and frontend in the Docker Compose file too.
- **More testing and delivery:** end-to-end browser tests (Playwright) and a CI pipeline running both test suites on every push.

---

## 10. AI tool usage declaration
I used an AI coding assistant, **Claude Code (Anthropic), inside VS Code**, throughout this project. It wrote most of the code, tests and documentation under my direction.

- **What it did:** the project scaffold and configuration; the Flyway schema and seed data; the Spring Boot backend (security, services, queries); the React frontend; the unit, integration and React tests; debugging; and the drafting of this README.
- **How we worked:** step by step, following the plan in `CLAUDE.md`. The assistant explained each step before and after building it and made one commit per step, so the git history follows the build. I made the product decisions that were open (for example that registration is admin-only, Tailwind for styling, and the due-date and "collected" assumptions above), and ran the app in my browser to check the screens. The assistant also checked its own tests by breaking the code on purpose to confirm they fail.
- **Ownership:** I am responsible for everything in this repository and can walk through any part of it and change it live.

---

## Project layout
```
backend/     Spring Boot (Maven): controllers, services, repositories, DTOs, security,
             Flyway migrations (src/main/resources/db/migration), tests (src/test)
frontend/    React + Vite + Tailwind: src/{api,auth,components,hooks,pages,utils,__tests__}
docker-compose.yml   PostgreSQL 16 (host port 5433, named volume)
.env.example         the settings, identical to the built-in defaults
CLAUDE.md            the build plan the assistant followed
```
