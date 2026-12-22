# Technical & Design Document

## 1. Problem Framing & Goals

Recruiting teams need a reliable system to store candidate profiles, move them through hiring stages, and quickly answer compound queries such as *"show me Bengaluru backend engineers with both Java and PostgreSQL, 4–10 years of experience, currently in screening or interview, sorted by experience."*

My design priorities were:
1. **Correctness & data integrity first** — normalized schema, strict validation, partial unique email constraint, and optimistic locking.
2. **Maintainable, boring architecture** — clean layered Spring Boot monolith with zero unnecessary abstractions or magic code generation.
3. **Production-minded defaults** — SQL-side pagination, `open-in-view: false`, correlation IDs, non-PII logging, allow-listed sorting, and explicit failure modes.
4. **Clear evolution path** — every decision makes it straightforward to scale into read replicas, dedicated search, caching, and async pipelines later.

---

## 2. Architecture

```mermaid
flowchart LR
    Client["Client / UI / ATS"] --> Filter["RequestCorrelationFilter (X-Request-Id / MDC)"]
    Filter --> Controller["CandidateController (/api/v1/candidates)"]
    Controller --> Service["CandidateService (@Transactional)"]
    Service --> Mapper["CandidateMapper"]
    Service --> Specs["CandidateSpecifications (JPA Criteria)"]
    Service --> Repo["CandidateRepository & SkillRepository"]
    Repo --> DB[("PostgreSQL 16")]
    Controller -. errors .-> Advice["GlobalExceptionHandler (ApiError JSON)"]
```

- **Controller**: HTTP contract, query binding, Bean Validation, status codes (`201`, `200`, `204`, `400`, `404`, `409`), `Location` header.
- **Service**: Transactional boundaries, email uniqueness checks, skill upsert/normalization, optimistic lock verification, range validation, sort allow-listing, page-size cap.
- **Specifications**: Composable dynamic query builder avoiding combinatorial Spring Data method names or string-concatenated JPQL/SQL.
- **Mapper**: Explicit Java mapping between `record` DTOs and JPA entities (easy to read, debug, and refactor).
- **Database**: PostgreSQL 16 with explicit DDL (`schema.sql`) and `spring.jpa.hibernate.ddl-auto=validate` so schema drift fails fast instead of silently altering tables.

---

## 3. Data Modelling Decisions

### Normalized `skills` + `candidate_skills` Join Table
Storing skills as a comma-separated string or unindexed JSON blob makes exact multi-skill filtering fragile (`"Java"` matching `"JavaScript"`). A normalized `skills` table with lowercase `name` (unique) and preserved `display_name` plus a `candidate_skills` join table with a reverse index `(skill_id, candidate_id)` keeps queries exact and index-backed.

### UUID Primary Keys
Using `UUID` instead of sequential integers avoids leaking candidate volume/growth rate and prevents trivial ID enumeration attacks.

### Soft Delete + Partial Unique Index
Recruiting data frequently needs auditability and accidental-delete recovery. `DELETE` sets `deleted = true` and `deleted_at = NOW()`. A PostgreSQL partial unique index enforces uniqueness only on active records:

```sql
CREATE UNIQUE INDEX uq_candidates_active_email
    ON candidates (LOWER(email))
    WHERE deleted = FALSE;
```

This lets previously removed candidates re-apply cleanly without colliding with archived rows.

### Optimistic Locking (`@Version`)
Two recruiters viewing the same candidate could overwrite each other's stage change or notes. Adding `@Version` and accepting an optional `version` field in `PUT`/`PATCH` returns `409 Conflict` instead of silently losing updates.

### Explicit `VARCHAR(3)` for Currency
Using `VARCHAR(3)` instead of `CHAR(3)` avoids Hibernate `ddl-auto: validate` type mismatches against PostgreSQL `bpchar` and eliminates trailing-space surprises.

---

## 4. Query, Pagination & Performance Design

- **Avoiding `HHH90003004` (in-memory pagination)**: Combining `@EntityGraph` on a `@ManyToMany` collection with `Pageable` forces Hibernate to fetch all matching rows and paginate in memory. Instead, `CandidateRepository.findAll(Specification, Pageable)` queries only `candidates`, and `@BatchSize(size = 25)` on `Candidate.skills` loads skills in one extra `IN (...)` query per page.
- **Exact pagination counts with `EXISTS` subqueries**: Filtering skills via a top-level `JOIN` duplicates candidate rows and breaks total counts. `CandidateSpecifications` uses correlated `EXISTS` subqueries for both `ALL` (one `EXISTS` per skill) and `ANY` (one `EXISTS` with `IN (...)`), keeping counts exact without `DISTINCT`.
- **Stable pagination envelope (`PagedResponse<T>`)**: Wraps results without exposing Spring's internal `PageImpl` structure so API clients stay decoupled from framework upgrades.
- **`open-in-view: false`**: Prevents hidden lazy-loading queries during JSON serialization and keeps database connections leased only for the transaction scope.

---

## 5. Security, Error Handling & Observability

- **Allow-listed sorting & page-size cap (`100`)**: Rejects arbitrary `sortBy` properties (preventing unindexed full-table sorts and schema probing) and caps page size to protect memory and slow down bulk scraping.
- **SQL `LIKE` wildcard escaping**: Escapes `\`, `%`, and `_` in `q` and `location` queries so user input cannot turn into unintended wildcard scans.
- **Safe resume URLs (`@SafeHttpUrl`)**: Permits only `http`/`https` schemes with a non-blank host, blocking `javascript:` and `data:` links if consumed by a frontend.
- **No PII dumps in logs**: Logs only candidate UUIDs, status transitions, and skill counts alongside `X-Request-Id` MDC correlation IDs.
- **Log-injection guard**: `RequestCorrelationFilter` accepts caller-supplied `X-Request-Id` headers only if they match `^[A-Za-z0-9._-]+$` and are `<= 64` characters; otherwise it generates a fresh UUID.
- **Uniform errors**: `GlobalExceptionHandler` maps domain, validation, optimistic lock, and malformed-input exceptions to `ApiError` without leaking stack traces or SQL messages.

---

## 6. Testing Strategy

Because the tests focus on fast, deterministic feedback, the suite is layered:
1. **Unit tests (`SafeHttpUrlValidatorTest`, `CandidateMapperTest`)**: Edge-case input handling, normalization, defaults, and URL scheme filtering.
2. **Specification tests (`CandidateSpecificationsTest`)**: Verifies wildcard escaping, deduplication of skill filters, and `ALL` vs `ANY` subquery generation.
3. **Service tests (`CandidateServiceTest`)**: Verifies CRUD orchestration, duplicate email handling, soft delete & restore, partial `PATCH` semantics, optimistic lock conflicts, invalid range detection, sort allow-listing, and pagination bounds.
4. **Web slice tests (`CandidateControllerTest`)**: Uses `@WebMvcTest` + `MockMvc` to verify HTTP contracts, `Location` header, Bean Validation error payloads, malformed UUID/JSON handling, `404`/`409` status mapping, and `X-Request-Id` propagation/sanitization.

**Next step with CI/Docker**: Add Testcontainers-backed PostgreSQL integration tests to verify `schema.sql`, partial unique index enforcement, real `EXISTS` SQL plans, and `ddl-auto: validate` end to end against Postgres 16.

---

## 7. Scaling & Evolution Plan (100x–1000x Growth)

Assuming this service grows from thousands of candidates and a handful of recruiters to **tens of millions of records**, **thousands of concurrent users**, and **multi-tenant SaaS** requirements, I would evolve it incrementally rather than over-engineering on day one:

### Phase 1 — PostgreSQL Tuning & Operational Hardening (100k–1M records)
- **Migrations**: Introduce **Flyway** for versioned, repeatable schema migrations instead of manual `schema.sql`.
- **Better Postgres Search**: Add `pg_trgm` GIN indexes for fast substring/fuzzy search and a maintained `tsvector` column for ranked full-text search across name, title, and notes.
- **Keyset (Cursor) Pagination**: Replace offset pagination on high-volume listing/search endpoints with `(created_at, id)` cursors to avoid degrading `OFFSET` scans.
- **Read/Write Separation**: Route read-heavy search/filter traffic to PostgreSQL read replicas (with primary fallback for read-after-write flows right after updates).
- **Connection Pooling**: Place **PgBouncer** in front of PostgreSQL as horizontally scaled service pods grow.

### Phase 2 — Dedicated Search & Caching (1M–10M+ records)
- **Search Engine (OpenSearch / Elasticsearch)**: Offload free-text search, faceted counts (e.g., counts per status/location/skill), fuzzy typo tolerance, and relevance ranking.
- **Transactional Outbox + CDC**: Write candidate changes to PostgreSQL and an `outbox_events` table in the same transaction, then publish via **Debezium/Kafka** to keep the search index eventually consistent without dual-write bugs.
- **Caching (Redis)**: Cache hot read-only metadata (`/skills`, dashboard aggregates) and popular non-sensitive filter results with short TTLs and event-based invalidation.

### Phase 3 — Platform Scale, Security & Compliance (10M+ records, Multi-Tenant)
- **Authentication, RBAC & Multi-Tenancy**: Add OAuth2/OIDC (JWT), role-based access control (Recruiter, Hiring Manager, Admin), and `tenant_id` scoping enforced via application filters and PostgreSQL Row-Level Security (RLS).
- **PII Protection & GDPR Automation**: Field-level encryption (or KMS-backed envelope encryption) for sensitive fields, audit log table tracking *who viewed/edited/exported* candidate data, and scheduled hard-purge jobs for expired soft-deleted records.
- **Async Pipelines**: Move heavy work—bulk CSV/ATS imports, resume PDF storage (object storage like S3 with pre-signed URLs + antivirus scanning), resume parsing, and email notifications—onto background workers via Kafka/SQS.
- **Observability & Resilience**: Expose Spring Boot Actuator health/readiness probes, OpenTelemetry distributed tracing, Prometheus/Grafana dashboards (p95/p99 search latency, DB pool saturation, error rates), rate limiting at the API gateway, and idempotency keys on `POST` creation.
- **Service Decomposition (only when warranted)**: Keep the core candidate CRUD modular, and split out high-churn or independently scaling capabilities (Search/Indexing, Resume Ingestion, Notifications) rather than breaking everything into microservices prematurely.
