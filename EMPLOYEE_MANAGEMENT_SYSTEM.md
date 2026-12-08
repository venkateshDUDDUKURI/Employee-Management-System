# Employee Management System — Codex Build Specification

## 1. Instructions for Codex

Act as a senior full-stack engineer. Build a complete, runnable, portfolio-quality Employee Management System in the current repository. Implement real functionality, not a mockup. Work incrementally, inspect existing files before editing, preserve unrelated work, and run tests after each milestone. If the repository is empty, scaffold it. If dependencies or infrastructure are unavailable, document the exact blocker and continue with independent work. Never claim a test passed unless it was executed successfully. Do not create cloud resources, spend money, publish code, or push to a remote without explicit approval. Use synthetic employee data only.

This specification is the source of truth. Choose reasonable defaults for minor implementation details, document deviations, and avoid unnecessary complexity. Maintain `AGENTS.md` with concise repository instructions and `docs/IMPLEMENTATION_STATUS.md` with milestone progress, commands executed, test results, and outstanding issues. Do not stop after generating a plan; implement the project.

## 2. Project objective

Build a secure employee administration application demonstrating Java backend engineering, REST APIs, relational data modeling, authentication, authorization, testing, debugging, documentation, Git workflows and CI/CD. The application is intended as an SDE-1 portfolio project, not an enterprise payroll or HR compliance system.

### Core features
- Login and logout with role-based access.
- Employee CRUD with pagination, sorting and search.
- Department CRUD and employee assignment.
- Dashboard with real database-derived statistics.
- Employee self-service profile viewing.
- Audit history for important administrative changes.
- Responsive React interface with accessible forms and error states.
- OpenAPI documentation, automated tests, containerized local setup and CI.

## 3. Technology stack

| Layer | Technology |
|---|---|
| Backend | Java 21 LTS, Spring Boot 3.x (supported compatible patch), Maven Wrapper |
| API | Spring MVC, Bean Validation, Jackson, REST/JSON |
| Security | Spring Security, JWT access tokens, BCrypt password hashing |
| Persistence | Spring Data JPA, Hibernate, MySQL 8.4 LTS, Flyway migrations |
| Frontend | React, TypeScript, Vite, React Router, TanStack Query, CSS or Tailwind CSS |
| Backend testing | JUnit 5, Mockito, MockMvc, Testcontainers with MySQL |
| Frontend testing | Vitest, React Testing Library, Playwright |
| Documentation | springdoc OpenAPI compatible with selected Spring Boot release, README, Mermaid |
| DevOps | Docker, Docker Compose, GitHub Actions |
| Optional deployment | AWS EC2 or ECS and RDS; documentation only unless explicitly authorized |

Pin concrete compatible versions, commit lockfiles and Maven Wrapper files. Use supported dependencies; avoid snapshots and deprecated APIs. Do not substitute H2 for MySQL integration tests. Use current official dependency documentation when necessary. Java 17 may be used only if environment constraints require it; document the decision.

## 4. Repository layout

```text
employee-management-system/
  AGENTS.md
  README.md
  .gitignore
  .env.example
  compose.yaml
  backend/
    pom.xml
    mvnw
    mvnw.cmd
    .mvn/
    Dockerfile
    src/main/java/com/portfolio/ems/
      config/
      security/
      auth/
      employee/
      department/
      dashboard/
      audit/
      common/
    src/main/resources/
      application.yml
      application-dev.yml
      db/migration/
    src/test/
  frontend/
    package.json
    package-lock.json
    Dockerfile
    nginx.conf
    src/
      api/
      auth/
      components/
      features/
      pages/
      routes/
      types/
    tests/
  docs/
    ARCHITECTURE.md
    API.md
    DEPLOYMENT.md
    IMPLEMENTATION_STATUS.md
    postman/
  .github/workflows/ci.yml
```

Use feature-oriented packages; keep controllers thin, business logic in services, persistence in repositories, and request/response DTOs separate from JPA entities. Constructor injection only. Use explicit transaction boundaries. Avoid Lombok if it adds friction; Java records are suitable for immutable DTOs.

## 5. Architecture

```mermaid
flowchart LR
    U[Browser] --> F[React UI / Nginx]
    F -->|HTTPS / JSON| A[Spring Boot REST API]
    A --> S[Spring Security]
    S --> C[Controllers]
    C --> B[Business Services]
    B --> R[JPA Repositories]
    R --> D[(MySQL)]
    B --> L[Audit Service]
    L --> D
```

In Docker Compose, Nginx serves the frontend and proxies `/api/` to the backend. In Vite development, proxy `/api` to localhost:8080. Keep API base URL relative where possible. Production HTTPS is terminated by a trusted reverse proxy or load balancer. Never expose the database publicly.

## 6. Roles and authorization

| Action | ADMIN | HR | EMPLOYEE |
|---|---|---|---|
| List/search employees | Yes | Yes | No |
| View any employee | Yes | Yes | No |
| View own profile | Yes | Yes | Yes, if linked |
| Create/update employee | Yes | Yes | No |
| Archive/reactivate employee | Yes | No | No |
| View departments | Yes | Yes | Yes |
| Manage departments | Yes | No | No |
| Manage user accounts | Yes | No | No |
| Organization dashboard | Yes | Yes | No |
| View audit history | Yes | No | No |

Enforce authorization on the server, not merely via hidden buttons. Check object ownership on self-service routes. Deny access by default. HR cannot assign roles or manage credentials. Employees cannot retrieve another employee's salary or personal details by manipulating IDs. Prevent disabling or demoting the last active administrator; protect concurrent changes with appropriate transactional locking. An account linked to an archived employee cannot authenticate; existing access tokens must also be rejected for disabled/archived accounts. Do not expose password hashes or refresh token hashes in responses.

## 7. Database design

Use Flyway versioned migrations. Set Hibernate `ddl-auto=validate`; do not use `update` in normal profiles. Use UTC timestamps, InnoDB, utf8mb4, foreign keys and appropriate indexes. Use BIGINT generated IDs and DECIMAL for monetary values.

### departments
- id BIGINT PK
- name VARCHAR(100) NOT NULL UNIQUE
- description VARCHAR(500) nullable
- created_at, updated_at timestamps
- version BIGINT for optimistic locking

### employees
- id BIGINT PK
- employee_code VARCHAR(30) NOT NULL UNIQUE (server generated, immutable, e.g. EMP-000001; use a concurrency-safe mechanism)
- first_name, last_name VARCHAR(80) NOT NULL
- email VARCHAR(254) NOT NULL UNIQUE, normalized lowercase
- phone VARCHAR(30) nullable
- job_title VARCHAR(100) NOT NULL
- department_id BIGINT NOT NULL FK departments.id
- hire_date DATE NOT NULL
- salary DECIMAL(12,2) NOT NULL, non-negative; currency INR for this demo
- status ENUM-like VARCHAR: ACTIVE, INACTIVE, ARCHIVED
- created_at, updated_at timestamps
- version BIGINT for optimistic locking
- indexes on department_id, status, last_name and hire_date as appropriate

### users
- id BIGINT PK
- email VARCHAR(254) NOT NULL UNIQUE
- password_hash VARCHAR(100) NOT NULL
- role VARCHAR(20): ADMIN, HR, EMPLOYEE
- enabled BOOLEAN NOT NULL
- employee_id BIGINT nullable UNIQUE FK employees.id; required for EMPLOYEE accounts
- created_at, updated_at timestamps
- version BIGINT

Login email and employee contact email are separate fields; display both clearly where relevant. Do not silently change login identifiers during employee updates.

### refresh_tokens
- id BIGINT PK
- user_id BIGINT FK users.id
- token_hash CHAR(64) UNIQUE NOT NULL (SHA-256 of a high-entropy random opaque token)
- family_id VARCHAR(36) NOT NULL
- expires_at, created_at, revoked_at timestamps
- replaced_by_id nullable FK refresh_tokens.id
- indexes on user_id and expires_at

### audit_logs
- id BIGINT PK
- actor_user_id BIGINT nullable FK users.id
- action VARCHAR(50)
- entity_type VARCHAR(50)
- entity_id BIGINT nullable
- summary VARCHAR(500), sanitized, no secrets or raw salary/contact values
- request_id VARCHAR(64)
- created_at timestamp
- indexes on created_at and entity_type/entity_id

Use soft deletion for employees (ARCHIVED); no physical employee deletion endpoint. Department deletion returns 409 when any employee references it, including archived employees. Preserve audit records. Archive and disable linked user accounts and revoke their refresh sessions atomically. Reactivating an employee does not automatically enable their login account. Use optimistic locking on mutable entities; expose version in DTOs and require it for updates and state changes.

## 8. API contract

Base path `/api/v1`. JSON uses camelCase. Return 201 with Location on creation, 200 on reads/updates, 204 on successful logout/deletion without response body. Define every endpoint in OpenAPI with request/response examples and error status codes.

| Method | Path | Purpose |
|---|---|---|
| POST | /auth/login | Authenticate and issue access token and refresh cookie |
| POST | /auth/refresh | Rotate refresh token and issue access token |
| POST | /auth/logout | Revoke current refresh session and clear cookie |
| GET | /auth/me | Current user identity and role |
| POST | /auth/change-password | Change own password using current password; revoke sessions |
| GET | /employees | Paginated searchable employee list |
| POST | /employees | Create employee |
| GET | /employees/me | Own linked employee profile |
| GET | /employees/{id} | Employee details |
| PUT | /employees/{id} | Update employee |
| PATCH | /employees/{id}/status | Change ACTIVE/INACTIVE/ARCHIVED state subject to role rules |
| DELETE | /employees/{id}?version=... | Soft archive (ADMIN only) |
| GET | /departments | Department list |
| POST | /departments | Create department |
| GET | /departments/{id} | Department details |
| PUT | /departments/{id} | Update department |
| DELETE | /departments/{id}?version=... | Delete unreferenced department |
| GET | /users | Paginated account list (ADMIN) |
| POST | /users | Create account (ADMIN) |
| PATCH | /users/{id} | Change role/enabled state with version (ADMIN) |
| POST | /users/{id}/reset-password | Admin sets temporary password; revoke sessions |
| GET | /dashboard/summary | Organization statistics |
| GET | /audit-logs | Paginated audit records (ADMIN) |

### Employee creation example

```json
{
  "firstName": "Asha",
  "lastName": "Sharma",
  "email": "asha@example.test",
  "phone": "+919000000001",
  "jobTitle": "Software Engineer",
  "departmentId": 1,
  "hireDate": "2026-01-12",
  "salary": 600000.00,
  "status": "ACTIVE"
}
```

Employee detail response includes id, employeeCode, names, email, phone, jobTitle, department (id/name), hireDate, salary, currency, status, createdAt, updatedAt, version. Use a summary DTO without salary for list responses; show salary only on authorized detail views. Employee creation accepts ACTIVE or INACTIVE only. PUT requires version and cannot change employeeCode or bypass status-specific restrictions. Status changes use PATCH with `status` and `version`. HR may switch ACTIVE/INACTIVE but cannot archive or restore an archived record; ADMIN may restore ARCHIVED to INACTIVE or ACTIVE. Reject invalid transitions with 409. Inactive status represents employment state, not login disablement; ARCHIVED always blocks login.

### Pagination and filters

`GET /employees?page=0&size=10&sort=lastName,asc&search=asha&departmentId=1&status=ACTIVE`

Default size 10, maximum 100, zero-based pages. Validate sort fields against an allowlist, add a deterministic id tie-breaker, escape wildcard characters in search, and use parameterized queries. Search name/email/employeeCode/jobTitle. Exclude archived records by default unless ADMIN explicitly requests status=ARCHIVED. Return an explicit stable envelope:

```json
{"content": [], "page": 0, "size": 10, "totalElements": 0, "totalPages": 0}
```

Do not serialize Spring Page or JPA entities directly. Avoid N+1 queries with suitable projections/entity graphs. Use database aggregates for dashboard counts instead of loading all employees.

### Dashboard
- totalEmployees: count excluding ARCHIVED
- activeEmployees, inactiveEmployees, archivedEmployees (admin only; omit for HR)
- totalDepartments
- employeesByDepartment: department id, name and non-archived employee count
- recentHires: up to five non-archived employee summaries ordered by hireDate descending

### Error model

Use Spring ProblemDetail / `application/problem+json` with a stable `code`, `requestId` and optional `fieldErrors` array. Example:

```json
{
  "type": "about:blank",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "code": "VALIDATION_ERROR",
  "requestId": "example-request-id",
  "fieldErrors": [{"field": "email", "message": "Enter a valid email address"}]
}
```

Handle 400 malformed/invalid inputs, 401 unauthenticated, 403 forbidden, 404 missing, 409 duplicates/state/version conflicts, 429 rate limits and 500 generic internal errors. Use the same shape for security filter errors. Never return stack traces or database error details.

## 9. Authentication and security

- POST login accepts email/password; return generic invalid-credential errors to avoid account enumeration.
- Hash passwords with BCrypt (configurable cost, default 12). Validate at least 12 characters, enforce BCrypt's 72-byte UTF-8 maximum, and never log passwords. Admin reset supplies a temporary password; require password change before other protected operations, with a persisted `must_change_password` flag on users. Apply same flag to newly provisioned non-demo accounts.
- Sign access JWTs with a securely configured key of at least 256 bits for HS256 (or properly managed asymmetric keys). Verify algorithm, signature, issuer, audience and expiry. Use 15-minute lifetime; claims contain only user ID and minimal authorization metadata. Recheck account enabled/role/archived state on each authenticated request, so stale roles cannot grant access. On password changes/reset, invalidate outstanding access tokens via a persisted token version claim and revoke refresh tokens. Define logout as revocation of refresh session; existing access token expires within 15 minutes unless implementing per-session revocation. Clear client token immediately.
- Keep access tokens in frontend memory, not localStorage. Use rotating opaque refresh tokens in HttpOnly, SameSite=Strict cookies scoped to `/api/v1/auth`, Secure in production (local HTTP dev exception). Use a 7-day absolute session lifetime. Store hashes only, rotate atomically, and detect replay by revoking the token family. Ensure replay revocation commits before returning 401. Serialize refresh requests in the client to avoid accidental concurrent reuse.
- Protect cookie-authenticated endpoints (including login, refresh and logout) against CSRF using a proper CSRF token/header or strict trusted Origin/Referer verification for browser requests; document and test the selected approach. Bearer-only endpoints must not fall back to cookie authentication. Require JSON where relevant. No wildcard credentialed CORS; use same-origin proxy by default and explicit dev allowlist if needed.
- Add bounded login throttling keyed by normalized account and client address; document single-instance limitation or use shared storage for multi-instance production. Trust forwarded client IP only from configured trusted proxies.
- Validate all inputs server-side; use JPA parameter binding; avoid dangerouslySetInnerHTML. Add security headers, restrict actuator exposure, and make production API docs disabled or protected.
- Environment variables for credentials, JWT key, allowed origins and admin bootstrap. No real secrets committed. Production configuration must fail fast on missing or weak secret values. `.env.example` contains placeholders, not usable production credentials.
- Audit login outcomes and employee/department/account changes without logging tokens, passwords, or sensitive personal information. Use structured logs with request IDs, request duration and status; sanitize log input.

## 10. Backend implementation requirements

Implement controllers, services, repositories, DTOs, mapping, validation, security configuration, authentication filter, exception handling and Flyway migrations. Use `@Transactional` for writes, read-only transactions where suitable, and database constraints to handle concurrent duplicate creation. Translate constraint and optimistic-lock exceptions into appropriate 409 responses. Avoid eager relationships and unbounded queries. Use `BigDecimal` for salary, `LocalDate` for hire dates and `Instant` for timestamps. Limit lengths and precision; trim/normalize input consistently. Validate hireDate is not in the future, phone length/format, salary range, and department existence. Add actuator health/readiness endpoints without revealing sensitive details. Provide sample OpenAPI and Postman collection with variables for base URL and access token; document how to obtain CSRF header/cookie if used.

## 11. Frontend specification

Build a polished but straightforward responsive business dashboard. Use a neutral light theme, navy sidebar, accessible contrast, consistent spacing, clear tables and visible keyboard focus. Do not use stock photos or external UI services. Provide mobile navigation and horizontally scrollable tables where appropriate.

### Screens
1. Login: email/password, validation, password visibility toggle, loading state, generic errors.
2. Dashboard: live summary cards, department distribution chart, recent hires table. No fabricated stats.
3. Employees: search (debounced), department/status filters, sortable paginated table, detail/edit/archive actions based on role.
4. Employee form: add/edit, field-level errors, department select, status rules, salary in INR, confirmation on archive, conflict handling with reload option.
5. Employee detail: profile fields, metadata and role-allowed actions.
6. Departments: list/create/edit/delete with conflict feedback; read-only for non-admins.
7. User administration: account list, provision account, role/enabled changes, reset password; admin only.
8. Audit history: filters, pagination, timestamp and safe summaries; admin only.
9. My profile: own linked employee details; employee self-service.
10. Change password, 403 and 404 pages.

### Client behavior
- Typed API client and TanStack Query query keys, caching, invalidation after mutations.
- Auth provider restores session via refresh on reload; single-flight refresh on expired token, retry original request at most once; do not refresh on authorization failures. Clear cache on logout/account switch. Handle refresh failure by returning to login.
- Route guards and role-aware navigation; server remains authoritative.
- Prevent double submissions; display skeleton/loading, empty and network/error states. Preserve filter parameters in URL when useful.
- Never use mocked API responses in normal runtime. Tests may mock network. No employee salary or authentication tokens persisted to browser storage.
- Use semantic HTML, form labels, keyboard-accessible dialogs, focus management and readable errors.

## 12. Local setup and demo data

Docker Compose services: mysql, backend, frontend. MySQL uses a named volume and health check; backend waits for healthy database; frontend proxies API and serves SPA fallback. Expose frontend on localhost:3000, backend on localhost:8080 for development, and keep database internal by default. Use multi-stage Dockerfiles, non-root runtime where feasible, `.dockerignore`, pinned base image tags and health checks. Configure `SPRING_PROFILES_ACTIVE`, DB URL/user/password, JWT key and demo seed settings from environment.

Provide opt-in dev-only idempotent seed data: departments Engineering, HR, Finance, Operations; at least 20 fictional employees across departments; ADMIN, HR and EMPLOYEE demo accounts with explicitly supplied passwords via environment variables. Use `example.test` email addresses. Do not create demo accounts in production. Provide separate explicit production admin bootstrap mechanism with no default password; never log it. Document the exact environment variables in `.env.example` and README, including how to generate JWT keys locally (e.g. `openssl rand -base64 32`).

Expected quick start after filling `.env`:

```bash
cp .env.example .env
docker compose up --build -d
docker compose ps
docker compose logs -f backend
```

Document PowerShell equivalents and individual service development commands. Provide a safe stop command `docker compose down`; warn that `docker compose down -v` destroys local data. Do not execute destructive commands without permission.

## 13. Testing requirements

Write meaningful automated tests, not just context-load tests. Use realistic synthetic fixtures.

### Backend
- Unit tests: employee create/update, normalized duplicates, status transitions, department conflict, dashboard aggregation mapping, password and token service behavior.
- MockMvc security/API tests: anonymous 401, wrong-role 403, employee ownership, admin/HR permissions, malformed inputs, error shapes, pagination and version conflict.
- MySQL Testcontainers integration tests: migrations, constraints, repository search, actual CRUD, audit persistence, rollback, refresh rotation and replay, disabled-account access, last-admin protection and archive revocation.
- Security tests for expired/tampered JWT, incorrect issuer/audience, CSRF, credential failures, refresh reuse, access invalidation after password changes, and privilege escalation attempts.
- Configure Maven Surefire/Failsafe and JaCoCo. Aim for at least 80% line coverage of core service/security business logic; report actual measurements and never inflate coverage by excluding substantive code. `./mvnw verify` runs unit and integration tests; if Docker is unavailable, report integration tests as unexecuted, not passed.

### Frontend
- Vitest/React Testing Library: login form, validation, role-based navigation, employee filters, error handling and auth refresh behavior.
- Playwright real-stack journeys: admin login, create department, create employee, edit employee, search, archive, HR restricted actions, employee self-profile, logout.
- Test keyboard navigation and mobile viewport; test 401/403 and backend unavailability.
- Do not use real external accounts or cloud services in tests.

## 14. CI/CD

Create `.github/workflows/ci.yml` for pull requests and pushes to main. Separate backend and frontend jobs. Use least-privilege workflow permissions, dependency caching, Java/Node versions compatible with project, `./mvnw -B verify`, `npm ci`, lint, typecheck, frontend tests and production build. Run MySQL Testcontainers on a Docker-capable Linux runner. Add a real-stack E2E job using Compose with ephemeral test secrets, readiness polling with timeout, Playwright and cleanup even after failure. Upload test reports and failure screenshots without secrets. Validate Docker builds. Pin action versions to verified references, preferably immutable SHAs. Optional dependency review/scanning can be added when supported. Do not configure automatic paid cloud deployment; provide a documented manual deployment path.

## 15. Deployment and operations documentation

Write `docs/DEPLOYMENT.md` describing optional AWS architecture: HTTPS load balancer/reverse proxy, private MySQL RDS, backend and frontend on EC2 or ECS, secrets via Secrets Manager/SSM, security groups, backups, logs and health checks. Explain that AWS resources may incur costs, include cleanup instructions and avoid claiming free-tier eligibility. Keep database private, use least-privilege IAM, encrypted connections/storage and migration/rollback planning. Document local and production profiles, troubleshooting common port conflicts, migration failures, DB authentication failures and 401/403 errors. No AWS provisioning is required for project completion.

## 16. Implementation milestones

1. Inspect repository and available Java/Node/Docker tooling; write a short plan and status file. Scaffold backend, frontend and Compose.
2. Implement Flyway schema, entities, DTOs, repositories and database integration tests.
3. Implement authentication, refresh rotation, authorization, provisioning and security tests.
4. Implement employee/department CRUD, status rules, dashboard, audit, validation and API tests.
5. Implement full frontend with real APIs, role-aware screens and client tests.
6. Finish containerization, seed data, OpenAPI and Postman collection. Start stack and perform smoke tests when environment permits.
7. Add CI, end-to-end tests, documentation, diagrams and optional AWS deployment guide.
8. Run all available checks, review for bugs/security issues, fix failures and provide final implementation report. Record exact unexecuted checks and reasons.

For each milestone update `docs/IMPLEMENTATION_STATUS.md`; do not wait for approval between routine coding steps. Ask only when a destructive, external, costly or irreversible action is required. Do not use git push or commit credentials.

## 17. Acceptance checklist

- [ ] Fresh clone can start with documented setup and user-supplied environment secrets.
- [ ] MySQL migrations work from empty database and preserve data across restart.
- [ ] All three roles authenticate and authorization is enforced server-side.
- [ ] Employee CRUD, search, filters, sorting, pagination, archival and reactivation work.
- [ ] Departments and user accounts can be managed by authorized admins.
- [ ] Invalid data, duplicates, stale versions and restricted access return predictable errors.
- [ ] Dashboard shows correct live counts and audit history records important changes.
- [ ] Refresh rotation, logout, password reset and archive revocation behave as documented.
- [ ] UI works on desktop and mobile with no broken routes or mock data.
- [ ] Backend and frontend tests pass where executed; integration/E2E results documented honestly.
- [ ] OpenAPI, Postman, README, architecture and deployment documentation are complete.
- [ ] Docker builds and CI configuration are valid; no committed secrets, passwords or personal data.

## 18. Final deliverables and portfolio evidence

Return a concise implementation report with repository tree, features, startup commands, local URLs, demo account setup, test counts and actual coverage, known limitations, and any manual steps. Include screenshots only if generated from the running app; never fabricate them. README should explain problem, architecture, features, stack, setup, API, testing, security tradeoffs and future improvements. Include a simple ER diagram and auth sequence diagram in Mermaid.

Only after implementation and verification, use truthful resume bullets such as:
- Developed a role-based Employee Management System using Java, Spring Boot, React and MySQL, implementing REST APIs for employee and department administration.
- Implemented JWT authentication, refresh-token rotation, input validation and centralized exception handling using Spring Security.
- Built automated unit and integration tests using JUnit, Mockito and Testcontainers; report actual verified coverage if available.
- Containerized the application using Docker Compose and configured GitHub Actions for automated builds and tests.

Do not claim AWS deployment, production usage, performance improvements or coverage percentages unless independently measured or actually completed.

## 19. Optional enhancements (only after core acceptance)

CSV import/export with validation and spreadsheet formula-injection protection, leave request workflow, department manager role, employee profile image with safe upload handling, OpenTelemetry metrics, or load testing with documented hardware and results. Keep these separate from required features. Do not delay core completion for optional features.
