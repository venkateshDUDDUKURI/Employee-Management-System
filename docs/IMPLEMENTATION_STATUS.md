# Implementation status

The workspace initially held only the 397-line project specification. Java 17, Node 26, Docker Desktop, and Docker Compose were installed. Used a temporary Java 21 JDK and the pinned Maven Wrapper. The parent home directory is Git’s detected root. The implementation files are in this workspace and are ready to be added to a dedicated repository.

| Milestone | Status and evidence |
|---|---|
| 1. Inspect and scaffold | Implemented the backend, frontend, Compose, Maven Wrapper, and npm lockfile. |
| 2. Database | Implemented two Flyway migrations, MySQL constraints and indexes, immutable employee codes, entity versioning, and an atomic demo seed. A clean MySQL 8.4.9 container applied both migrations. |
| 3. Authentication | Implemented BCrypt, JWT claim verification, rotating refresh sessions, Origin/Referer checks, login limits, provisioning, password invalidation, and concurrent last-admin protection. The backend tests exercised these flows. |
| 4. Management APIs | Implemented directory search, CRUD, status transitions, department conflict handling, dashboard aggregates, profile access, audit history, and ProblemDetail. API methods were exercised through MockMvc against MySQL and the running stack. |
| 5. Frontend | Built the role-aware React application, employee and department management, account administration, audit log, and responsive navigation. ESLint, TypeScript, Vitest, and Vite build passed. |
| 6. Containers and API tools | Both images built and all services became healthy. Live curl checks passed through the API and Nginx. Added OpenAPI examples, Swagger UI, and the Postman collection. |
| 7. CI and documentation | Added pinned GitHub Actions jobs, real-stack Playwright tests, architecture diagrams, setup instructions, and optional AWS guidance. The workflow passed actionlint locally. |
| 8. Final verification | Java, frontend, live API, Chromium, and MySQL persistence checks passed. The Compose stack was left healthy. |

## Test execution

| Check | Result |
|---|---|
| `cd backend && ./mvnw -B clean verify` | 11 unit tests and 9 MockMvc/MySQL Testcontainers integration tests passed. Zero failures or skips. |
| JaCoCo `backend/target/site/jacoco/` | 667/719 executable lines covered (92.8%) across the backend. Core service and security classes reached 382/416 (91.8%). Reports included all backend classes. |
| `cd frontend && npm ci` | Installed successfully from the pinned lockfile. |
| `cd frontend && npm run lint && npm run typecheck && npm test && npm run build` | Passed, including 6 Vitest tests. |
| `docker compose config --quiet` and `docker compose up --build -d --wait` | Passed using the isolated verification project. The frontend, backend, and MySQL health checks passed. |
| Live curl smoke | Passed readiness, authentication, proxied database dashboard query, employee search and typed response, refresh, logout, Swagger, and SPA fallback. |
| Live API contract | All 24 Postman operations matched the running OpenAPI document. |
| Live outage and restart | Chromium displayed the service-unavailable error with the backend stopped. MySQL restart preserved employee and account records, migration history and the seed marker. Readiness and API smoke passed again after recovery. |
| `cd frontend && npm run e2e` | 5 Chromium tests passed on the real Compose stack, including mobile keyboard use and temporary-password onboarding. |
| `actionlint .github/workflows/ci.yml` | Passed with actionlint 1.7.12. Action SHAs were checked against their release tags. |

The local Java checks used `JAVA_HOME=/tmp/ems-jdk21/zulu-21.jdk/Contents/Home`, `MAVEN_USER_HOME=/tmp/ems-maven`, and `-Dmaven.repo.local=/tmp/ems-m2`. Chromium was installed with `PLAYWRIGHT_BROWSERS_PATH=/tmp/ems-playwright`.

## Local environment

The ignored `.env` contains generated local demo credentials and configures the `ems-verification` Compose project. The default backend port 8080 was occupied, so the verified local stack uses frontend port 13000 and backend port 18080. A fresh `.env.example` uses 3000 and 8080. The MySQL port is internal.

I corrected a Spring Security JWT encoder API mismatch, a Testcontainers startup ordering issue, and a test assertion for the actual MySQL check-constraint error. I also corrected TypeScript inference errors for mutation results, switched the Maven Docker build to the checksum-verified ZIP path, and adjusted one Playwright locator to match its exact label.

## Remaining external checks and design limits

- The GitHub workflow was validated locally. A hosted GitHub Actions run requires publishing the repository to GitHub.
- The Postman collection was matched against OpenAPI and the live API was verified with curl. The collection was not imported or run in the Postman desktop app.
- The optional AWS deployment is documented. No AWS resources were created and the cloud deployment path was not exercised.
- Windows PowerShell startup and browsers other than Chromium were not executed.
- Login throttling uses in-memory state per backend instance. The account-state lock serializes session and account mutations at this project’s intended scale.
- Spring Boot 3.5.16 is the final OSS 3.x release. Continuing production maintenance requires an appropriate support plan or a major-version upgrade.
