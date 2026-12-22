# Design Document

## 1. Goals and scope
A candidate-management API: create, view, update, delete, search and filter candidates, with validation, persistence and tests.
The focus is a clean, easy-to-explain design that is also ready to grow, rather than a large feature set.

## 2. Architecture
A layered Spring Boot 3 / Java 17 service:

`Controller` (HTTP, validation) -> `Service` (business rules, transactions) -> `Repository` (Spring Data JPA) -> Database

- **Controller**: maps HTTP to service calls, validates request bodies with Bean Validation, returns DTOs. Entities are never exposed.
- **Service**: normalises data (trim, lower-case email and skills), enforces uniqueness, validates search parameters, owns transactions.
- **Repository**: Spring Data JPA plus a `Specification` builder for the dynamic search/filter query.
- **Error handling**: one `@RestControllerAdvice` returns RFC 7807 problem responses with correct status codes.

I kept this as a single deployable module on purpose. The scope does not justify microservices, and layering already makes the pieces replaceable.

## 3. Data model
`candidates` (id UUID, names, email UNIQUE, phone, title, company, location, years_of_experience, notice_period_days, status, version, created_at, updated_at)
and `candidate_skills` (candidate_id, skill; composite primary key; ON DELETE CASCADE).

- **UUID ids**: no guessable sequential ids, and safe to generate in any node later.
- **Email stored lower-cased with a UNIQUE constraint**: uniqueness is enforced by the database, not only by an application check. A race between two requests is caught and returned as 409.
- **Skills in their own table**: lets us query "has all of these skills" and index it, which a comma-separated column would not.
- **Status as an enum (stored as text with a CHECK constraint)**: readable data and a closed set of values.
- **`version` column**: optimistic locking so concurrent updates cannot silently overwrite each other.
- **Schema owned by Flyway**: reproducible, reviewable migrations; Hibernate never changes the schema (`ddl-auto: none`).
- **Indexes** on status, location, experience, created_at and skill, matching the filters the API offers.

## 4. API design
- Versioned, resource-oriented paths (`/api/v1/candidates`); correct status codes (201 + Location, 204, 400, 404, 409).
- `PUT` replaces the resource; the request DTO is shared by create and update.
- Search is `GET /candidates` with optional query parameters, all AND-ed. Responses use our own paging envelope, not Spring's `Page` JSON, so the contract does not depend on a framework class.
- Sorting is restricted to a whitelist and page size is capped at 100, which protects performance and avoids sorting by arbitrary properties.
- OpenAPI/Swagger UI is generated from the code for documentation.

## 5. Search and filtering
Implemented with JPA `Specification`s so each filter is optional and composable.
- Free text (`q`): case-insensitive contains across names, email, title and company. LIKE wildcards in user input (`%`, `_`) are escaped so they match literally.
- "Has all skills": one `EXISTS` sub-query per skill. This keeps the main query free of joins, so paging and counts stay correct without `DISTINCT`.
- All values are bound parameters, so there is no SQL injection risk from user input.
- A secondary sort on `id` keeps page boundaries stable.

## 6. Validation and error handling
Bean Validation on the request (required fields, email format, phone pattern, ranges, max lengths, max 30 skills). Invalid input returns 400 with a field-by-field `errors` map. Malformed JSON, unknown enum values, malformed UUIDs and bad query parameters also return 400. Unexpected errors are logged with a stack trace but return a generic 500 body, so internals are not leaked.

## 7. Security
The assignment does not require authentication, so none is implemented. In a real deployment I would add Spring Security with OAuth2/JWT, role-based access (for example recruiter vs admin), and per-tenant isolation. What is already in place: input validation, parameterised queries, no PII in logs (only ids are logged), response DTOs instead of entities, and no stack traces returned to clients. Candidate data is personal data, so the next steps would be encryption at rest, field-level access rules, an audit trail, and a retention/deletion policy.

## 8. Logging and observability
SLF4J logging of create/update/delete events by id only. Spring Boot Actuator exposes `/actuator/health`. At scale I would add structured JSON logs with a request/trace id, metrics (Micrometer to Prometheus) and distributed tracing (OpenTelemetry).

## 9. Testing
- Unit tests (Mockito) for business rules: normalisation, duplicate detection, the unique-constraint race, parameter validation.
- Integration tests (`@SpringBootTest` + MockMvc + H2 with the real Flyway migration) for every endpoint, validation errors, filters, skills matching, wildcard escaping, pagination and sorting.
- Trade-off: the tests run on H2 in PostgreSQL mode for speed and zero setup. With more time I would add Testcontainers with real PostgreSQL to remove any dialect differences.

## 10. Known limitations (and what I would do next)
- `PUT` does not require the client to send the version, so optimistic locking protects only concurrent in-flight updates. Next: ETag / `If-Match` for full lost-update protection.
- Delete is a hard delete. For a recruiting product I would use soft delete plus an audit log.
- Search uses `LIKE '%x%'`, which cannot use a normal index. Fine at this size; see below for scale.
- No authentication or rate limiting yet.

## 11. Evolving the system for many more users and records
Grow in stages, only when measurements show the need.

1. **Fix the database first (cheap, large wins).**
   - Add targeted/composite indexes from real query patterns (`EXPLAIN ANALYZE`).
   - On PostgreSQL, add `pg_trgm` GIN indexes for contains-search on names/titles, or a `tsvector` column for full-text search.
   - Replace offset paging with keyset (cursor) paging, because deep `OFFSET` gets slow with millions of rows.
   - Use connection pooling (HikariCP tuned, or PgBouncer) and add read replicas for read-heavy search traffic.
2. **Scale the application.** The service is stateless, so run several instances behind a load balancer on Kubernetes with horizontal autoscaling. Add rate limiting at the gateway and a cache (Redis) for hot reads, with short TTLs and invalidation on update/delete.
3. **Move search to a search engine.** When filters, relevance ranking and typo tolerance outgrow SQL, index candidates in OpenSearch/Elasticsearch. Keep PostgreSQL as the source of truth and keep the index in sync through an outbox table plus change events (Kafka or Pulsar), so the index is eventually consistent but never loses updates. Searches go to the index and fetch by id from the database.
4. **Partition data.** Partition large tables by time or tenant. If we become multi-tenant, add a `tenant_id` to every table and every query, enforce it in one place, and consider sharding by tenant when a single database is no longer enough.
5. **Make heavy work asynchronous.** Imports, resume parsing and notifications move to queues with idempotent consumers and retries.
6. **Operate it well.** Dashboards and alerts on latency, errors and saturation (RED/USE), SLOs, zero-downtime deploys, backups with tested restores, and schema changes through backward-compatible (expand/contract) Flyway migrations.
