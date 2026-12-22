# AI-Assisted Development Process

I used AI throughout this assignment as a **collaborator and accelerator**, while staying responsible for architecture decisions, code review, verification, and final trade-offs.

---

## 1. Where I Used AI

- **Environment checks & project scaffolding**: Checking installed JDK/Maven/PostgreSQL versions and generating boilerplate Maven, Docker, `schema.sql`, and layered Spring Boot skeleton files.
- **Domain & DTO drafting**: Generating the initial Java `record` DTOs, Jakarta Bean Validation annotations, and custom `@SafeHttpUrl` validator.
- **Dynamic query implementation**: Drafting `CandidateSpecifications` using the JPA Criteria API for composable search and multi-criteria filtering.
- **Automated test generation**: Drafting unit, mapper, specification, and `@WebMvcTest` controller tests covering happy paths and edge cases.
- **Documentation structure**: Organizing `README.md` and `docs/DESIGN.md` with clear tables and a Mermaid architecture diagram.

---

## 2. How I Used AI

- **Iterative, scoped prompts**: Instead of asking for everything in one opaque dump, I worked layer by layer: config → domain/DTOs/schema → repository/specs/service → controller/exception handling → tests → docs.
- **Design-first prompting**: I decided the domain model (normalized skills, soft delete, optimistic locking, UUID keys, RESTful verbs) and checked Spring Boot 4.0.1 compatibility before writing tests and docs.
- **Code-level scrutiny**: I inspected every generated file for subtle framework/JPA pitfalls—especially around Spring Boot 4 modular starters, Hibernate pagination behavior, and PostgreSQL schema validation.

---

## 3. How I Validated AI Output

- **Local Maven build & automated tests**: Ran `mvn test` with **Java 17** and verified all **36 tests** compile and pass with 0 failures/errors/skips (`SafeHttpUrlValidatorTest`, `CandidateMapperTest`, `CandidateSpecificationsTest`, `CandidateServiceTest`, `CandidateControllerTest`).
- **Spring Boot 4 API verification**: Inspected the actual local starter JARs in `~/.m2/repository` to verify Spring Boot 4.0.1 package changes (`org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, Jackson 3 package layout, modular test starters).
- **Manual edge-case review**: Checked SQL `LIKE` wildcard escaping (`\`, `%`, `_`), duplicate active-email handling on `POST`/`PUT`/`PATCH`/`restore`, range validation (`min > max`), malformed UUID/JSON handling, and `X-Request-Id` header sanitization.
- **Static review of security & logging**: Verified logs emit IDs and status transitions rather than raw PII/notes, stack traces are suppressed in `application.yml` and `GlobalExceptionHandler`, and sort fields are allow-listed.

---

## 4. What Changes I Made to AI-Generated Output

1. **Removed `@EntityGraph(attributePaths = "skills")` from paginated search**: The initial repository draft put `@EntityGraph` on `findAll(Specification, Pageable)`. On a `@ManyToMany` collection, that causes Hibernate to paginate in memory (`HHH90003004`). I removed it and added `@BatchSize(size = 25)` on `Candidate.skills` so SQL `LIMIT`/`OFFSET` stays in PostgreSQL with one extra batch query for skills.
2. **Changed `currency` from `CHAR(3)` to `VARCHAR(3)` in `schema.sql`**: AI initially suggested `CHAR(3)`, which can fail Hibernate `ddl-auto: validate` against PostgreSQL `bpchar` and pad strings with spaces.
3. **Fixed test compilation mismatch in `CandidateSpecificationsTest`**: The generated test mocked `Path.In`, which is not a valid symbol on `jakarta.persistence.criteria.Path`; I simplified it to return a `Predicate` from `path.in(Set)`.
4. **Added `HandlerMethodValidationException` handling**: Because `CandidateController` validates `@RequestParam` constraints directly, Spring Boot 4 raises `HandlerMethodValidationException` rather than `MethodArgumentNotValidException`; I ensured query-param violations return clean `400` `ApiError` responses with field details.
5. **Enforced explicit `requestId` header sanitization**: Added regex and length checks in `RequestCorrelationFilter` so untrusted client headers cannot inject arbitrary strings or newlines into logs.

---

## 5. Where I Chose NOT to Follow AI Recommendations (and Why)

1. **Rejected Lombok**: AI commonly recommends Lombok (`@Data`, `@Builder`) to cut boilerplate. I skipped it because:
   - Java 17 `record`s already make DTOs concise and immutable.
   - Lombok's `@Data` generates `equals`/`hashCode`/`toString` methods that frequently cause bugs with JPA lazy collections and mutable entity fields.
   - Zero annotation processors means simpler builds and IDE onboarding.
2. **Rejected `spring.jpa.hibernate.ddl-auto=update`**: Convenient for quick demos, but risky for real engineering work because it silently mutates schemas and cannot express partial unique indexes (`WHERE deleted = FALSE`). I chose explicit PostgreSQL DDL in `schema.sql` with `ddl-auto: validate`.
3. **Rejected H2 in-memory DB as the primary runtime database**: While H2 speeds up local startup, its SQL dialect diverges from PostgreSQL (for example, partial unique indexes and future `pg_trgm`/`tsvector` indexes). Using PostgreSQL 16 via Docker Compose keeps local dev aligned with production behavior.
4. **Rejected premature microservices / Elasticsearch / Kafka**: AI often suggests adding message brokers and search clusters upfront. For the current scope, a well-indexed PostgreSQL-backed modular monolith with JPA Criteria Specifications is simpler to operate and test—while `docs/DESIGN.md` documents the exact triggers for introducing those components later.
5. **Rejected exposing Spring `Page<T>` directly**: Returning Spring's `PageImpl` leaks framework internals into the HTTP contract. I introduced a small `PagedResponse<T>` record instead.
