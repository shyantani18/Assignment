# TalentFlow — Candidate Management & Search Service

A RESTful backend service I built in **Java 17**, **Spring Boot 4.0.1**, **Spring Data JPA**, and **PostgreSQL 16** to manage candidate profiles throughout a hiring pipeline. It supports full CRUD, soft delete & restore, free-text search, composable multi-criteria filtering (including `ALL`/`ANY` skill matching), optimistic locking, strict input validation, structured error responses, and request-correlated logging.

---

## Key Capabilities

- **Candidate CRUD**: Create (`POST`), view (`GET`), full update (`PUT`), partial update (`PATCH`), soft delete (`DELETE`), and restore (`POST /{id}/restore`).
- **Search & Multi-Criteria Filtering**:
  - Free-text search (`q`) across full name, email, title, and location (with SQL `LIKE` wildcard escaping).
  - Multi-value filtering by pipeline `status` and hiring `source`.
  - Normalized skill filtering (`skill`) with `skillMatchMode=ALL` (must match every skill) or `ANY` (must match at least one).
  - Range filters for `minExperience` / `maxExperience`, `minSalary` / `maxSalary`, and `maxNoticePeriodDays`.
  - Case-insensitive `location` filter.
  - Paginated responses with capped page size (`max = 100`) and allow-listed sorting.
- **Data Integrity & Concurrency**:
  - Normalized `candidates` / `skills` / `candidate_skills` relational schema.
  - Case-insensitive email uniqueness enforced only among active (non-deleted) rows via a PostgreSQL partial unique index.
  - Optimistic locking (`@Version`) to prevent lost updates during concurrent edits (`409 Conflict`).
- **Validation, Security & Observability**:
  - Jakarta Bean Validation on request payloads and query parameters, plus a custom `@SafeHttpUrl` validator that permits only `http`/`https` resume URLs.
  - Consistent JSON error envelope with field-level violations and zero stack-trace leakage.
  - `X-Request-Id` correlation filter (sanitized to prevent log injection) propagated into SLF4J MDC logs and HTTP responses.

---

## Tech Stack

- **Language & Runtime**: Java 17
- **Framework**: Spring Boot 4.0.1 (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`)
- **Database**: PostgreSQL 16 (with `schema.sql` DDL + `seed.sql` sample data)
- **Build Tool**: Maven 3.9+
- **Testing**: JUnit 6 (via Spring Boot 4 test starters), Mockito, AssertJ, Spring `MockMvc` (`@WebMvcTest`)
- **Containerization**: Docker & Docker Compose

---

## Getting Started

First, clone the repository:

```bash
git clone https://github.com/shyantani18/assignment.git
cd assignment
```

### Option A — Run Everything with Docker Compose (Recommended)

**Prerequisites:** Docker Desktop (or Docker Engine with Compose v2). No local Java, Maven, or PostgreSQL installation is required.

1. **(Optional) Customize configuration:**
   ```bash
   cp .env.example .env
   ```
2. **Build and start both PostgreSQL 16 and the API:**
   ```bash
   docker compose up --build -d
   ```
   Compose automatically:
   - starts PostgreSQL 16 and runs `src/main/resources/db/schema.sql` and `src/main/resources/db/seed.sql` (5 sample candidates, 10 skills),
   - waits until PostgreSQL passes its health check,
   - builds the Spring Boot container image and starts the API on **`http://localhost:8080`**.
3. **Wait for both services to report `healthy`:**
   ```bash
   docker compose ps
   ```
4. **Verify it is running:**
   ```bash
   curl http://localhost:8080/api/v1/candidates
   curl http://localhost:8080/api/v1/candidates/skills
   ```
5. **View logs or stop:**
   ```bash
   docker compose logs -f app       # Tail application logs
   docker compose down              # Stop containers (keeps database data)
   docker compose down -v           # Stop containers and reset database to seed data
   ```

---

### Option B — Run Locally with Java 17, Maven & PostgreSQL 16

#### Prerequisites

- **Java 17** (`JAVA_HOME` pointing to JDK 17+)
  - macOS check: `/usr/libexec/java_home -v 17`
  - Example: `export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-17.jdk/Contents/Home`
- **Maven 3.9+** (`mvn -version`)
- **PostgreSQL 16** (either via Docker or a local installation)

#### 1. Start PostgreSQL

**Using Docker (database only):**

```bash
docker compose up -d postgres
```

**Or using local PostgreSQL 16 (macOS Homebrew example):**

```bash
brew services start postgresql@16
psql -d postgres -c "CREATE USER talentflow WITH PASSWORD 'talentflow';"
psql -d postgres -c "CREATE DATABASE talentflow OWNER talentflow;"
psql -U talentflow -d talentflow -f src/main/resources/db/schema.sql
psql -U talentflow -d talentflow -f src/main/resources/db/seed.sql
```

*(If `psql` is not on your `PATH` on macOS, use `/usr/local/opt/postgresql@16/bin/psql` or `/opt/homebrew/opt/postgresql@16/bin/psql`.)*

#### 2. Run the Application

```bash
mvn spring-boot:run
```

The API starts on **`http://localhost:8080`**. You can override configuration via environment variables:

| Variable | Default | Description |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/talentflow` | JDBC connection string |
| `DB_USERNAME` | `talentflow` | Database user |
| `DB_PASSWORD` | `talentflow` | Database password |
| `DB_POOL_SIZE` | `10` | HikariCP max pool size |
| `PORT` | `8080` | HTTP server port |
| `JPA_DDL_AUTO` | `validate` | Hibernate schema strategy |
| `APP_LOG_LEVEL` | `INFO` | Logging level for `com.talentflow.candidates` |

#### 3. Run the Automated Tests

```bash
mvn test
```

No running database is required for `mvn test`. The suite covers DTO/URL validation, entity mapping and normalization, JPA Criteria specification building (including wildcard escaping and `ALL`/`ANY` skill subqueries), service business rules, optimistic locking, range validation, sorting allow-list enforcement, and controller HTTP contracts via `MockMvc` (36 tests total).

#### 4. Build the Container Image Manually

```bash
docker build -t talentflow-candidate-service .
docker run -p 8080:8080 -e DB_URL=jdbc:postgresql://host.docker.internal:5432/talentflow talentflow-candidate-service
```

---

### Quick Smoke Test

Once the service is running on `http://localhost:8080`:

```bash
# 1. List seeded candidates
curl http://localhost:8080/api/v1/candidates

# 2. Filter: Bengaluru, Java AND PostgreSQL, 4-10 years experience
curl "http://localhost:8080/api/v1/candidates?location=bengaluru&skill=java&skill=postgresql&skillMatchMode=ALL&minExperience=4&maxExperience=10"

# 3. Verify validation error handling (expect HTTP 400)
curl -i "http://localhost:8080/api/v1/candidates?sortBy=invalidField"

# 4. List available skills
curl http://localhost:8080/api/v1/candidates/skills
```

### Troubleshooting

| Issue | Fix |
| --- | --- |
| Port `5432` already in use | Stop local Postgres (`brew services stop postgresql@16`) or set `POSTGRES_PORT=5433` in `.env` |
| Port `8080` already in use | Stop the conflicting process or set `PORT=8081` in `.env` |
| `Unable to locate a Java Runtime` | Set `JAVA_HOME` to a JDK 17 installation before running `mvn` |
| Schema validation error on startup | Reset the DB volume with `docker compose down -v && docker compose up --build -d` |
| Docker `Cannot connect to the Docker daemon` | Start Docker Desktop and wait until it finishes initializing |

---

## API Overview

Base path: `/api/v1/candidates`

| Method | Endpoint | Description | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/v1/candidates` | Create a new candidate | `201 Created` (+ `Location`) |
| `GET` | `/api/v1/candidates/{id}` | Get an active candidate by UUID | `200 OK` |
| `PUT` | `/api/v1/candidates/{id}` | Full update of a candidate (supports `version`) | `200 OK` |
| `PATCH` | `/api/v1/candidates/{id}` | Partial update (e.g., move pipeline stage) | `200 OK` |
| `DELETE` | `/api/v1/candidates/{id}` | Soft-delete a candidate | `204 No Content` |
| `POST` | `/api/v1/candidates/{id}/restore` | Restore a soft-deleted candidate | `200 OK` |
| `GET` | `/api/v1/candidates` | Search, filter, sort, and paginate candidates | `200 OK` |
| `GET` | `/api/v1/candidates/skills` | List available normalized skills | `200 OK` |

### Search & Filter Query Parameters (`GET /api/v1/candidates`)

| Parameter | Type | Default | Description |
| --- | --- | --- | --- |
| `q` | string | — | Case-insensitive search across name, email, title, location |
| `status` | enum (repeatable) | — | `NEW`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN` |
| `source` | enum (repeatable) | — | `LINKEDIN`, `REFERRAL`, `CAREERS_PAGE`, `AGENCY`, `JOB_BOARD`, `OTHER` |
| `location` | string | — | Case-insensitive substring match on location |
| `skill` | string (repeatable) | — | Filter by normalized skill name (max 15) |
| `skillMatchMode` | enum | `ALL` | `ALL` (must have every skill) or `ANY` (at least one) |
| `minExperience` / `maxExperience` | integer | — | Experience range (`0..60`) |
| `minSalary` / `maxSalary` | decimal | — | Expected salary range (`>= 0`) |
| `maxNoticePeriodDays` | integer | — | Maximum notice period (`0..365`) |
| `page` | integer | `0` | Zero-based page index |
| `size` | integer | `20` | Page size (`1..100`) |
| `sortBy` | string | `createdAt` | Allow-listed: `createdAt`, `updatedAt`, `fullName`, `yearsOfExperience`, `expectedSalary`, `status`, `location`, `noticePeriodDays` |
| `sortDir` | string | `desc` | `asc` or `desc` |

### Example Requests

**Create a candidate:**

```bash
curl -i -X POST http://localhost:8080/api/v1/candidates \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Priya Menon",
    "email": "priya.menon@example.com",
    "phone": "+91-9811122233",
    "location": "Bengaluru",
    "currentTitle": "Backend Engineer",
    "yearsOfExperience": 5,
    "status": "SCREENING",
    "source": "REFERRAL",
    "expectedSalary": 120000.00,
    "currency": "USD",
    "noticePeriodDays": 30,
    "resumeUrl": "https://example.com/resumes/priya-menon.pdf",
    "skills": ["Java", "Spring Boot", "PostgreSQL"]
  }'
```

**Multi-criteria search (Bengaluru candidates with both Java and PostgreSQL, 4–10 years experience):**

```bash
curl "http://localhost:8080/api/v1/candidates?location=bengaluru&skill=java&skill=postgresql&skillMatchMode=ALL&minExperience=4&maxExperience=10&sortBy=yearsOfExperience&sortDir=desc"
```

**Partial update (advance status with optimistic lock check):**

```bash
curl -X PATCH http://localhost:8080/api/v1/candidates/<candidate-id> \
  -H "Content-Type: application/json" \
  -d '{ "status": "INTERVIEW", "version": 0, "notes": "Passed technical screen." }'
```

### Standard Error Response Format

```json
{
  "timestamp": "2026-12-19T13:55:12.401Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/candidates",
  "requestId": "req-test-123",
  "fieldErrors": [
    {
      "field": "email",
      "message": "email must be a valid email address"
    }
  ]
}
```

---

## Project Structure

```text
.
├── .dockerignore
├── .env.example
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── docs/
│   ├── DESIGN.md        # Architecture, trade-offs, and scaling plan
│   └── AI_USAGE.md      # How I used, validated, and overruled AI assistance
└── src/
    ├── main/
    │   ├── java/com/talentflow/candidates/
    │   │   ├── TalentFlowApplication.java
    │   │   ├── config/       # RequestCorrelationFilter (X-Request-Id / MDC)
    │   │   ├── controller/   # REST API layer
    │   │   ├── domain/       # JPA entities & enums
    │   │   ├── dto/          # Java record DTOs, PagedResponse, ApiError, @SafeHttpUrl
    │   │   ├── exception/    # Domain exceptions & GlobalExceptionHandler
    │   │   ├── mapper/       # Explicit entity <-> DTO mapper
    │   │   ├── repository/   # Spring Data JPA repos & Criteria Specifications
    │   │   └── service/      # Business logic, transactions, skill resolution
    │   └── resources/
    │       ├── application.yml
    │       └── db/
    │           ├── schema.sql
    │           └── seed.sql
    └── test/java/com/talentflow/candidates/
        ├── controller/CandidateControllerTest.java
        ├── dto/SafeHttpUrlValidatorTest.java
        ├── mapper/CandidateMapperTest.java
        ├── repository/CandidateSpecificationsTest.java
        └── service/CandidateServiceTest.java
```

---

## Additional Documentation

- **[Technical & Design Document](docs/DESIGN.md)** — data model rationale, query/pagination trade-offs, security and logging decisions, and how I would evolve this system for 100x–1000x growth.
- **[AI-Assisted Development Process](docs/AI_USAGE.md)** — where and how I used AI, how I validated its output, what I changed, and where I deliberately rejected recommendations.
