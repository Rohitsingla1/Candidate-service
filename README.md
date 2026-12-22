# Candidate Service

A small Java / Spring Boot REST API for managing and searching candidate records:
create, view, update, delete, free-text search, multi-criteria filtering, validation, persistence and automated tests.

## Requirements
- Java 17 or newer
- Maven 3.9+ (or any IDE that imports Maven projects)
- Docker (optional, only for the PostgreSQL option)

## Run it
```bash
mvn spring-boot:run
```
The API starts on http://localhost:8080. Interactive API docs (Swagger UI): http://localhost:8080/swagger-ui.html

By default data is stored in a file-based H2 database under `./data/`, so it survives restarts with no setup.
The schema is created by Flyway (`src/main/resources/db/migration`).

### Run against PostgreSQL (optional)
```bash
docker compose up -d
DB_URL=jdbc:postgresql://localhost:5432/candidates DB_USER=candidates DB_PASSWORD=candidates mvn spring-boot:run
```
On Windows PowerShell, set the three variables first (`$env:DB_URL="..."`) and then run `mvn spring-boot:run`.

## Run the tests
```bash
mvn test
```
- `CandidateServiceTest`: unit tests for business rules (Mockito, no database).
- `CandidateApiIntegrationTest`: end-to-end API tests on an in-memory H2 database with the real Flyway migration.

## API
Base path: `/api/v1/candidates`

| Method | Path | Description |
|---|---|---|
| POST | `/` | Create a candidate (201 + Location header) |
| GET | `/{id}` | View one candidate |
| PUT | `/{id}` | Replace a candidate's data |
| DELETE | `/{id}` | Delete (204) |
| GET | `/` | Search and filter (paged) |

### Example
```bash
curl -X POST localhost:8080/api/v1/candidates -H "Content-Type: application/json" -d '{
  "firstName": "Asha", "lastName": "Rao", "email": "asha@example.com",
  "currentTitle": "Java Developer", "currentCompany": "Acme", "location": "Pune",
  "yearsOfExperience": 5, "noticePeriodDays": 30, "status": "NEW",
  "skills": ["java", "spring", "kafka"]
}'
```

### Search and filter parameters (all optional, combined with AND)
| Parameter | Meaning |
|---|---|
| `q` | Free text across first name, last name, email, title and company |
| `status` | One or more of NEW, SCREENING, INTERVIEWING, OFFERED, HIRED, REJECTED (comma-separated) |
| `skills` | Candidate must have ALL listed skills (comma-separated or repeated) |
| `location` | Exact match, case-insensitive |
| `company` | Contains, case-insensitive |
| `minExperience`, `maxExperience` | Years of experience range |
| `maxNoticeDays` | Maximum notice period |
| `page`, `size` | Paging (size 1 to 100, default 20) |
| `sortBy`, `direction` | `createdAt` (default), `firstName`, `lastName`, `yearsOfExperience`, `status`; `asc` or `desc` |

Example: `GET /api/v1/candidates?q=dev&status=NEW,SCREENING&skills=java,spring&minExperience=2&location=Pune&sortBy=yearsOfExperience&direction=asc`

### Errors
Errors use RFC 7807 `application/problem+json`: 400 (validation, bad parameters, bad JSON), 404 (unknown id), 409 (duplicate email, concurrent modification), 500 (unexpected, no internal details leaked). Validation errors include an `errors` map of field to message.

## Documentation
- [docs/DESIGN.md](docs/DESIGN.md): design decisions and how the system would evolve at scale
- [docs/AI_USAGE.md](docs/AI_USAGE.md): AI-assisted development notes
