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
cd frontend && npm install && npm run dev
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
