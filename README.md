# Tuition Centre Fee Tracker

> Work in progress. The full README (Step 12) will replace this draft.

## Prerequisites
- Java 17+ (built and tested on JDK 24), Node 18+, Docker Desktop
- Maven is not required: use the wrapper (`backend/mvnw`)

## Run locally (so far)
```bash
cp .env.example .env              # optional, defaults work locally
docker compose up -d              # PostgreSQL on localhost:5433
cd backend && ./mvnw spring-boot:run   # API on :8080
cd frontend && npm install && npm run dev   # UI on http://localhost:5173
```
If `JAVA_HOME` points to a missing JDK, set it to a valid JDK 17+ first.

## Assumptions & decisions (running log)
- **Spring Boot 3.5.x**, because the brief asks for 3.x (Spring Initializr now only offers 4.x, so the pom is hand-written).
- **Postgres host port 5433**, to avoid clashing with a native Postgres that may already use 5432.
- **JVM time zone fixed to Asia/Kolkata** by `TimeZoneInitializer` (registered in `META-INF/spring.factories`, so it runs for the app and for tests). Some JDKs send the legacy name `Asia/Calcutta`, which PostgreSQL 16 rejects. It also makes "today" the centre's local date for overdue checks.
- **Hibernate `ddl-auto: validate`**: Flyway owns the schema, Hibernate only checks that entities match.
- **Config via environment variables** with local-only defaults; real values go in `.env` (git-ignored).

## Database (Flyway: `backend/src/main/resources/db/migration`)
- `V1__schema.sql`: tables `users`, `batches`, `students`, `enrollments`, `dues`, `payments`.
  - `students` <-> `batches` is many-to-many through `enrollments` (unique per student+batch).
  - `dues` -> student, batch. `payments` -> due (one due has many payments).
  - **`UNIQUE (student_id, batch_id, month)` on `dues`** makes duplicate dues impossible, even if the service check fails.
  - CHECKs: `monthly_fee >= 0`, due/payment `amount > 0`, `mode` in CASH/UPI/CARD/BANK, `month` must be the 1st of a month.
  - Indexes on `dues(month)`, `dues(batch_id)`, `dues(student_id)`, `payments(due_id)`, `enrollments(batch_id)`.
- `V2__seed.sql`: 1 admin, 3 batches, 8 students (1 inactive), enrollments, Oct and Nov 2026 dues, and payments covering PENDING, PARTIAL and PAID. December is deliberately not seeded so "Generate Dues" can be shown live.

## Default test account
- **admin / admin123** (seeded with a BCrypt hash; for local use only)

## More assumptions & decisions
- **Due date = the 10th of the month.** `dues.month` is stored as the 1st, so the due date is derived (month + 9 days) and no extra column is needed. A due is overdue when outstanding > 0 and today is past the 10th.
- **`dues.amount` is a snapshot** of the batch fee at generation time, so changing a fee later doesn't rewrite past dues.
- **`dues.amount > 0`**: a batch with a fee of 0 is allowed, but due generation must skip it (to be handled in Step 6).
- **Money is `NUMERIC(10,2)`** in the database, and `BigDecimal` in code.
- **Students are deactivated, never deleted**, because dues reference them. An inactive student keeps their fee history.
- Seed rows use fixed ids, so the sequences are moved past them with `setval`.

## Authentication (Step 3)
- `POST /api/auth/login` (public) returns `{token, username, role}`. The JWT is signed with HS384 using `JWT_SECRET` and expires after `JWT_EXPIRATION_MINUTES` (default 60).
- Send it on every other request as `Authorization: Bearer <token>`.
- **`POST /api/auth/register` is admin-only (assumption).** The brief asks for register, but an open endpoint would let anyone make themselves ADMIN and read children's and parents' data. A logged-in admin creates further admins. Use the seeded `admin` account first. A reviewer can call it via Swagger, Postman or curl.
- All other endpoints need the ADMIN role, enforced on the server in `SecurityConfig`.
- Passwords are hashed with BCrypt. API responses use DTOs (`UserResponse`), so the hash is never returned.
- Login failure gives the same message for "unknown user" and "wrong password".
- The JWT filter reloads the user from the database on each request, so a token for a deleted user stops working.
- Sessions are stateless and CSRF is disabled, because the token goes in a header and not a cookie.
- Library added: **jjwt** (JWT signing and parsing). Spring has no built-in way to create JWTs, and this is the smallest option.
- `/error` is permitted, so Spring's internal error forwards keep their real status (400, 404, 409) and don't turn into 401.

## Error handling (Step 4)
Every error response has the same JSON body: `{timestamp, status, error, message, path}`.

| Status | When |
|---|---|
| 400 | Validation failed (message lists each bad field), malformed JSON, bad or missing parameter |
| 401 | Missing, invalid or expired token; wrong username or password |
| 403 | Logged in but the role is not allowed |
| 404 | Resource not found, or unknown URL |
| 405 | Wrong HTTP method for an endpoint |
| 409 | Duplicates and business-rule conflicts (`ConflictException`), or a database constraint violation |
| 500 | Anything unexpected. The client gets a generic message; details go to the server log only |

- Errors raised inside controllers and services are handled by `GlobalExceptionHandler` (`@RestControllerAdvice`).
- 401 and 403 from the security filters never reach a controller, so `JsonAuthenticationEntryPoint` and `JsonAccessDeniedHandler` write the same body.
- Services throw `ResourceNotFoundException` or `ConflictException`, and never build HTTP responses themselves.

## Running the tests
```bash
cd backend && ./mvnw test
```
The PostgreSQL container must be running (`docker compose up -d`), because these tests start the whole app.

## Batches and students (Step 5)
All endpoints need an ADMIN token. Lists are paginated: `?page=0&size=20&sort=name,asc` (default size 20, maximum 100). An unknown `sort` field gives 400.

| Method and path | Purpose | Success |
|---|---|---|
| `POST /api/batches` | create (name, subject, monthlyFee) | 201 |
| `GET /api/batches`, `GET /api/batches/{id}` | list / read | 200 |
| `PUT /api/batches/{id}` | update (send `active` to re-activate) | 200 |
| `DELETE /api/batches/{id}` | **deactivate** | 204 |
| `POST /api/students` | create, with `batchIds` | 201 |
| `GET /api/students?search=` | list, name contains (case-insensitive) | 200 |
| `GET /api/students/{id}` | read, with batches | 200 |
| `PUT /api/students/{id}` | update details and enrollments | 200 |
| `DELETE /api/students/{id}` | **deactivate** | 204 |

Decisions and assumptions:
- **Delete means deactivate** for batches and students, because dues and payments reference them. `PUT` with `"active": true` re-activates.
- **`batchIds` is the full list** of batches a student attends (at least one). On update, batches missing from the list lose their enrollment and new ones gain one. Dues are not touched, because they point to student + batch directly. Duplicate ids in the list are ignored.
- **A student can only be newly enrolled in an active batch** (409 otherwise). An existing enrollment in a batch that closed later is kept.
- Unknown batch id in `batchIds` gives 404. Phone must be 7-20 characters of digits, `+`, `-` or spaces. Fee has at most 8 digits and 2 decimals.
- **No N+1 queries:** listing students runs one query for the page and one for all their enrollments (fetch join), however many students are on the page.
- The student list can be searched by name only (the brief asks for nothing else). Duplicate batch names are allowed (the schema has no unique constraint on them).
- Paged lists use our own `PageResponse` (`content, page, size, totalElements, totalPages`) and not Spring's `PageImpl`, whose JSON format is not guaranteed stable.

## Due generation (Step 6)
`POST /api/dues/generate?month=2026-12` returns `{"created": n, "skipped": m}` (always 200: a repeat run just creates 0).

- A due is created for every enrollment of an **active student in an active batch**, with the batch's **current fee** (stored as a snapshot in `dues.amount`) and `month` set to the 1st.
- **Idempotent.** Run it as often as you like: the second run reports `created: 0`.
- **Two layers against duplicates:**
  1. the service checks `existsByStudentIdAndBatchIdAndMonth` before saving (the normal case);
  2. the database has `UNIQUE (student_id, batch_id, month)`. If two requests race and both pass the check, the database rejects the second insert, and the service counts it as skipped.
  Tested with 6 simultaneous requests: exactly one row per (student, batch), and the totals added up.
- **Why not one big transaction:** in PostgreSQL a failed statement aborts the whole transaction, so a lost race could not be caught and recovered from inside one. Each due is saved in its own short transaction, so one lost race cannot affect the rest. A failure half way is harmless, because re-running fills in what is missing.
- **Free batches (fee 0) are skipped** and counted in `skipped`: nothing is owed, and a due must have an amount above 0 (database CHECK).
- `joined_on` is not used: a student is billed for any month you generate, even one before they joined. Generate only the months you mean to bill.
- Any month is accepted, including future ones (to bill in advance). Format is `yyyy-MM`, anything else gives 400.
- A student with no enrollments produces nothing and is not counted.

### Tests for this rule
- `DueGenerationServiceTest` (Mockito): creates dues with the batch fee, second run creates 0, existing due is not saved again, a race lost to the unique constraint counts as skipped, free batch skipped.
- `ActiveEnrollmentQueryTest`: runs the real query on PostgreSQL to prove inactive students and inactive batches are excluded.
- `DueGenerationIntegrationTest`: end to end with the real database: generating twice leaves the row count unchanged, an inactive student gets no due, and the database itself rejects a duplicate even if the service check is bypassed.

## Payments, balance and receipt (Step 7)
- `POST /api/payments` with `{dueId, amount, paidOn, mode}` returns 201 with the payment, a receipt number and the due's balance after it.
- `GET /api/payments/{id}/receipt` returns the receipt: receipt number, student, batch, month, amount paid, mode, date, total due, paid so far, balance remaining and status.

**Balance rule: `outstanding = due amount - sum(payments)`**, calculated on the server in exactly one place, `DueBalance.of(...)`. Payments, receipts and the reports all use it, and the client is never trusted to send a balance. **Status** is derived, never stored: `PENDING` (paid = 0), `PARTIAL` (0 < paid < amount), `PAID` (paid = amount).

Rules and decisions:
- **Overpaying is rejected with 409**, and so is paying a due that is already fully paid. (The brief allows 400 or 409. 409 is used because the request is valid but clashes with the due's current state.) Amount must be above 0 with at most 2 decimals, and `paidOn` cannot be in the future (400).
- **Concurrency:** recording a payment first locks the due row (`SELECT ... FOR UPDATE`). Without it, two simultaneous payments could both pass the "not more than outstanding" check and together overpay. A test fires two simultaneous full payments: exactly one succeeds. With the lock removed, both succeeded in all 3 attempts, so the lock is needed.
- **A receipt shows the due as it was at that payment** (payments up to and including it), so an old receipt stays correct after later payments. "Paid so far" and "balance remaining" on receipt 1 do not change when payment 2 arrives.
- **Receipt number** is `RCP-` plus the payment id padded to 6 digits (for example `RCP-000036`). It is unique and needs no extra column.
- **Payments cannot be edited or deleted** (not asked for). A mistaken payment would need a correcting feature, which is listed under "what I would improve".
- Payment modes: `CASH`, `UPI`, `CARD`, `BANK` (database CHECK and a Java enum).

### Tests for this rule
- `DueBalanceTest`: pending, partial, paid, and "one paisa short is still partial".
- `PaymentServiceTest` (Mockito): the brief's example (1000 due, pay 400, then 300, balance 300), paying exactly the balance gives `PAID`, overpaying is rejected and nothing is saved, paying a fully paid due is rejected, unknown due is 404.
- `PaymentIntegrationTest` (real database): partial payments then the rest settle the due, the stored sum matches what the API reported, two simultaneous full payments cannot overpay, and receipts show the balance as at each payment.

## Reports and dashboard (Step 8)
### Pending dues report: `GET /api/reports/pending?month=2026-11&batchId=1&studentId=3&page=0&size=20`
- Every filter is optional. Without `month` it covers all months. `size` is 1 to 100 (default 20), `page` starts at 0.
- Returns a page of `{dueId, studentId, studentName, batchId, batchName, month, dueAmount, paid, outstanding, status, dueDate, overdue}`, sorted by month, student, batch.
- **Only dues with something still owed** are listed (`PENDING` and `PARTIAL`), so fully paid dues never appear. Inactive students are still listed if they owe money.
- **Overdue** = outstanding > 0 **and** today is after the due date. **Assumption: the due date is the 10th of the month** (`DueBalance.DUE_DAY_OF_MONTH`), so the 10th itself is still on time and the 11th is overdue. "Today" comes from an injectable `Clock`, so the rule is unit-tested with fixed dates.

### Dashboard: `GET /api/dashboard?month=2026-11`
Returns `{month, totalDue, collected, pending}`, where `pending = totalDue - collected`.
- **Assumption: "collected for a month" means payments made against that month's dues**, whenever they were paid (not "payments received during the month"). This keeps the dashboard and the pending report consistent: the dashboard's `pending` always equals the sum of the report's `outstanding` for that month (there is a test for it).
- A month with no dues returns zeros (it is not an error).

### How the queries are efficient
- Each report is **one SQL query** with joins (`dues` JOIN `students` JOIN `batches` LEFT JOIN `payments`), `SUM ... GROUP BY`, and `HAVING amount > total paid`. Nothing is loaded into memory and looped over, so there are **no N+1 queries**. The LEFT JOIN matters: an inner join would silently drop dues that have no payment yet (a test breaks if it is changed).
- Paging uses a separate count query. Filtering and joining use the indexes on `dues(month)`, `dues(batch_id)`, `dues(student_id)` and `payments(due_id)`.
- Dashboard totals are two `SUM` queries (kept separate because summing dues and payments in one join would multiply each due by its number of payments).
- SQL does the filtering and summing. The status and overdue flag still come from `DueBalance`, the same rule as for payments.

### Tests
- `DueBalanceTest`: due date is the 10th, not overdue on or before the 10th, overdue from the 11th, a fully paid due is never overdue.
- `ReportServiceTest` (Mockito + fixed clock): rows carry outstanding, status and the overdue flag, filters and paging reach the query, dashboard arithmetic, empty month gives zeros.
- `ReportIntegrationTest` (real database, seed data): 8 of November's 11 dues are listed, outstanding = due - paid for every row, **dashboard and report agree exactly** (13200.00 due, 6400.00 collected, 6800.00 pending), batch and student filters, month filter, paging.

## Student fee history (Step 9)
`GET /api/students/{id}/fee-history` returns the student's totals (`totalDue`, `totalPaid`, `totalOutstanding`) and a `dues` list. Each entry has `{dueId, month, batchId, batchName, amount, paid, outstanding, status, dueDate, overdue, payments: [{paymentId, receiptNumber, amount, paidOn, mode}]}`.

- **Order:** oldest month first (chronological), then batch name. Payments inside a due are oldest first. The history page can reverse the list if it wants the newest on top.
- **Payments are nested inside the due they belong to**, which is how the page reads (a month, its balance, and what was paid towards it).
- **Inactive students keep their history** (this is the reason students are deactivated and never deleted). A student with no dues gets an empty list and zero totals. An unknown student gives 404.
- **Same rules as everywhere else:** each entry's balance and status come from `DueBalance`, and `overdue` uses the same rule as the pending report (owed and past the 10th). A test checks that a student's history `totalOutstanding` equals the sum of their rows in the pending report, for all 8 seeded students.
- **Fixed number of queries:** the student, all their dues (with the batch fetch-joined), and the payments of all those dues, which is 3 queries however many dues the student has (no N+1). Payments are grouped by due in memory.

### Tests
- `FeeHistoryServiceTest` (Mockito + fixed clock): per-due balance, status, payments and overdue flag, totals across dues, empty history, unknown student 404.
- `FeeHistoryIntegrationTest` (real database, seed): Aarav's months and batches in order with 700 + 300 against his 1200 Science due, an inactive student keeps their history, and history agrees with the pending report for every seeded student.

## Frontend (Step 10, in progress)
Stack: React 19 + Vite, **Tailwind CSS v4**, react-router-dom, axios. (The brief allows any UI library; Tailwind was chosen for full control of the look.)

### Login and session (done)
- `src/auth/session.js` is the only file that touches `localStorage` (key `feetracker.session`, holding `{token, username, role}`). Loading it rejects a corrupt or **expired** token (it reads `exp` from the JWT).
- `src/auth/AuthProvider.jsx` (with `authContext.js` and the `useAuth` hook) starts its state from `localStorage`, so **a page refresh keeps you logged in**. `login()` calls `POST /api/auth/login`, `logout()` clears the session.
- `src/auth/ProtectedRoute.jsx` guards the private pages: a logged-out visitor is redirected to `/login` and, after signing in, sent back to the page they wanted.
- `src/api/client.js` is the one axios instance. It adds `Authorization: Bearer <token>` to every request, and on a 401 (expired or invalid token) it clears the session and goes to the login page. The login request itself is excluded, so a wrong password shows an error instead.
- `src/api/errors.js` turns an error into text for the user, using the backend's JSON `message`, or "Cannot reach the server" when there is no response.
- The login form validates required fields before calling the server, shows the server's error message, and disables the button while signing in.
- **Dev proxy:** `vite.config.js` forwards `/api` to `http://localhost:8080`, so the browser only ever talks to one origin and the backend needs no CORS configuration in development. (A production deployment would serve the built files and the API from the same origin, or add CORS.)

### App layout and Batches page (done)
- `components/AppLayout.jsx` is the frame around every private page: top bar with navigation (add a page by adding a line to `NAV_ITEMS`), the username and Log out.
- **Shared building blocks, used by every page, so each one has loading, empty and error states:** `LoadingState`, `EmptyState`, `ErrorBanner` (with a Retry button), `Modal`, `Pagination`.
- `hooks/useApi.js` runs a request and returns `{data, loading, error, reload}`. "Loading" is derived (a saved result only counts if it belongs to the current request), so an answer that arrives late is never shown.
- `api/batches.js` has one small function per backend endpoint, so pages never build URLs.
- **Batches page:** paginated table (10 per page) with name, subject, fee, status; **New batch** and **Edit** use one form modal; **Deactivate** asks first in an in-page dialog (not the browser's `confirm()` pop-up). Inactive rows are greyed, and re-activating is done from the Edit form.
- **Form validation** runs before anything is sent (required fields, max 100 characters, fee must be 0 or more with at most 2 decimals). The server validates again, and its error message is shown in the form if it rejects the request.
- **Assumption:** amounts are shown in rupees (`₹`), formatted with `Intl.NumberFormat('en-IN')`, since the centre is in India.

### Students page (done)
- A paginated table (10 per page): student, parent (name, phone, email), batch chips, status, Edit and Deactivate. Inactive rows are greyed.
- **Search by name** waits 300 ms after the last key press before asking the server (`useDebouncedValue`), and a new search goes back to page 1. The empty state tells "No students yet" apart from "No student name contains ...".
- **One form for create and edit** with: student name, parent name, parent phone (7-20 digits, `+`, `-` or spaces), optional parent email, **a checklist of batches (at least one)**, and an Active toggle when editing. Checks run before sending; the server validates again and its message is shown if it rejects the request.
- **Batch rules match the backend:** an inactive batch cannot be newly joined, so it is disabled in the list. A student who is already in a batch that was closed later keeps it visible, and can untick it.
- The batch checklist loads up to 100 batches (the backend maximum per page), which is plenty for a small centre. It has its own loading and error state inside the form, and **Save is disabled until batches have loaded**.
- Deactivating asks first in the shared `components/ConfirmModal.jsx`, which the Batches page now uses too (it replaced a copy-pasted dialog). `components/TextField.jsx` wires a label, an input and its error message together for screen readers.

### Inactive batches on the Students page (done)
- Each batch inside a student's API response now includes `active` (`StudentResponse.BatchSummary`), so the UI can tell which batches are closed.
- On the Students page an open batch is an indigo chip. A **closed batch is a grey, struck-through chip marked "inactive"**, so it is obvious it will not be billed.
- An **active student whose batches are all closed** gets the note "No active batches, so no dues will be generated". Inactive students do not get it, because their grey row already says so.
- A student's row is only greyed when the **student** is inactive. Closing a batch never changes its students, it only stops new enrolments and new dues for that batch.

### Generate Dues page (done)
- Pick a month with the browser's month picker (`<input type="month">`, its value is already the `2026-12` format the API wants) and press **Generate dues**. It calls `POST /api/dues/generate?month=...`.
- **The result is shown in plain words, not as raw JSON:** "Created 10 new dues for December 2026", or "Nothing new for December 2026: all 10 dues already exist (or belong to free batches). No duplicates were created." when it is run again, or "No dues to generate... no active students in active batches" when nothing qualifies.
- No confirmation dialog: the action is idempotent, so running it twice cannot do harm, and the page text says so.
- The "skipped" count includes dues that already existed and enrolments in free (fee 0) batches. Inactive students and inactive batches are not counted at all, because they are never considered.
- Server errors (for example an invalid month) are shown in a red banner. The button shows "Generating…" and is disabled while the request runs.

### Pending Dues report page (done)
- Shows `GET /api/reports/pending`: student, batch, month, due date, due, paid, outstanding and status. Only dues with something outstanding are listed, 10 per page.
- **Filters:** month (empty means all months), batch and student, plus **Clear filters**. Changing a filter goes back to page 1. The batch and student dropdowns load up to 100 options each (the backend's maximum page size), which is plenty for one centre. A very large centre would need a searchable picker.
- **Overdue rows** (still owed and past the 10th of the month) get a red tint, a red outstanding amount **and an "Overdue" label**, so the meaning does not rely on colour alone.
- `components/StatusBadge.jsx` shows Pending, Partial or Paid. The fee history page reuses it.
- Empty states tell apart "No pending dues match these filters" from "Nothing is pending". Loading and error states (with Retry) are the shared components.
- Links to record a payment and to the student's history are added when those pages exist.

### Record Payment and Receipt pages (done)
**New backend endpoint: `GET /api/dues/{id}`** returns one due with its current balance (student, batch, month, due date, due, paid, outstanding, status, overdue). It exists so the payment form always shows the balance **computed by the server, right now**, instead of a number passed along from the report (which a page refresh would lose, or which could be stale). It uses the same SQL and the same `DueBalance` rule as the report. Unknown id gives 404. For this, `PendingDueRow`/`PendingDueRecord` were renamed `DueRow`/`DueRecord`, because they now describe any due, including a fully paid one.

- **Record payment** (`/payments/new?dueId=5`) is opened with the **Record payment** link on each Pending dues row. It shows the due (student, batch, month, due date, amounts, status, overdue) and the outstanding balance, then a form: amount, payment date (cannot be in the future) and mode (Cash, UPI, Card, Bank transfer). **Pay the full balance** fills in the exact outstanding amount.
- **Partial payments are fine.** The form refuses an amount that is 0, has more than 2 decimals or is more than the outstanding balance, but the **server decides**: if it still answers 409 (for example another payment was recorded meanwhile), its message is shown and the due is reloaded so the balance on screen is current.
- A due that is already fully paid shows "nothing left to record" and no form. Opening the page without a `dueId` explains how to get there.
- **Receipt** (`/receipts/{id}`) is shown right after a payment is saved, and can be opened again later: receipt number, date, student, batch, month, mode, amount paid, total due, paid so far, balance remaining and status. It shows the due **as it was at that payment**, so an old receipt does not change when later payments arrive. **Print receipt** uses the browser's print dialog, and the navigation bar and buttons are hidden when printing.

### Tests added for the new endpoint
`ReportServiceTest` (a partly paid due shows the right balance, a fully paid one is `PAID`, never overdue, unknown id gives 404) and `ReportIntegrationTest` (the seeded paid, partial and untouched dues, and an unknown id). Backend total: 66 tests.

### Frontend tests
```bash
cd frontend && npm test
```
Vitest + React Testing Library run the real pages in a simulated browser (jsdom), with the backend replaced by fakes, so no servers are needed. `src/__tests__/recordPaymentFlow.test.jsx` covers the click-through from Pending dues to the payment page (it must open that due's payment page, not the home page), validation without calling the server, "Pay the full balance" and the receipt opening after saving, the server's error message being shown, a fully paid due showing no form, and the page explaining itself when no due is chosen. (The brief lists React Testing Library as optional.)

Note for contributors on Windows: do not `import { describe, it, expect } from 'vitest'` in test files. In this setup that loads a second copy of the runner and every suite fails with "Cannot read properties of undefined (reading 'config')". `vite.config.js` sets `globals: true`, so `describe`, `it`, `expect` and `vi` are available without importing them.

`App.jsx` now exports `AppRoutes` (the pages and the login guard) separately from `App` (which wraps it in the browser router), so tests can render the same routes inside a `MemoryRouter`.

### Student fee history page (done)
- **Where:** the **History** link on each row of the Students page opens `/students/{id}/history`. It shows `GET /api/students/{id}/fee-history`.
- **Totals on top:** total due, total paid and outstanding (in red while something is still owed).
- **One block per due**, oldest month first (the order the API sends): month and batch, due date with an **Overdue** label when it applies, the due, paid and outstanding amounts, and the status badge. A block with overdue money gets a red tint.
- **The payments of that due are nested under it**, oldest first: receipt number (a link to the receipt), date, mode and amount. A due with no payments says "No payments yet."
- **Record payment** appears only on dues that still have something to pay, and goes straight to that due's payment page. A fully paid due has no button.
- **Inactive students keep their history** and are marked "Inactive" next to their name. A student with no dues sees "No dues yet", and an unknown student shows the server's "not found" message with a back link.

### Tests added (frontend: 13 in total)
`feeHistoryPage.test.jsx`: totals and the order of the dues, the payments of a due, Record payment only on unpaid dues, receipt links, a student with no dues, an inactive student, the server's not-found message, and opening the page from the Students page. `__tests__/helpers.jsx` holds the shared "log in and render the app at an address" setup.

### Dashboard page (done, now the home page)
- **Month picker** (defaults to the current month) and three cards from `GET /api/dashboard?month=...`: **total due**, **collected** and **pending**. A progress bar shows the percentage collected (`collected / total due`, rounded), with the proper `progressbar` role for screen readers.
- **View pending dues for <month>** opens the Pending dues list already filtered to that month (`/dues/pending?month=2026-11`). The Pending dues page reads an optional `month` from the address for this. The dashboard's pending total and that list always add up to the same figure (a backend test checks it).
- **A month with no dues** shows zeros and a **Generate dues** button. **A month where everything is paid** says "All dues for ... have been collected." and hides the link. A cleared month asks you to choose one instead of calling the server. Loading and error states (with Retry) are the shared components.
- This replaces the placeholder home page, and the menu item "Home" is now "Dashboard".
- Because "today" is December, the default month has no dues in the seed data. Pick **November 2026** to see the seeded totals (13,200 due, 6,400 collected, 6,800 pending).

### Tests added (frontend: 21 in total)
`dashboardPage.test.jsx`: home page and default month, the three totals with the percentage, changing the month, an empty month, a fully collected month, the link to the filtered pending list (and that the list opens on that month), the server's error message, and a cleared month.

### Integration tests build their own data (backend)
The integration tests (`ReportIntegrationTest`, `FeeHistoryIntegrationTest`, `PaymentIntegrationTest`, `DueGenerationIntegrationTest`) **do not rely on the seed data**. `support/TestData` creates its own batches, students, dues and payments (all named `ZZTEST ...`, in far-future months such as May 2098) and deletes them afterwards, even removing leftovers of an earlier crashed run. So they pass on a fresh database **and** on a database where you have generated dues, recorded payments or closed batches by hand. This was checked by deliberately polluting the database and running the whole suite, and by planting six bugs (removed `HAVING`, inner instead of left join, removed row lock, removed overpayment check, removed active-student filter, removed month ordering): every one was caught.

The only data the tests still take from the migrations is the seeded `admin` account (used by the duplicate-username and login tests).
