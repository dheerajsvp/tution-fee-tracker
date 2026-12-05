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
- **JVM time zone fixed to Asia/Kolkata** in `FeeTrackerApplication`. Some JDKs send the legacy name `Asia/Calcutta`, which PostgreSQL 16 rejects. It also makes "today" the centre's local date for overdue checks.
- **Hibernate `ddl-auto: validate`**: Flyway owns the schema, Hibernate only checks that entities match.
- **Config via environment variables** with local-only defaults; real values go in `.env` (git-ignored).
