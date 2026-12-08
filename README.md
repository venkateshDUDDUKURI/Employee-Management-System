# Employee Management System

PeopleDesk is an employee administration application for a small organization. Administrators manage departments, logins, employment state, and audit history. HR manages employee records and views live organization statistics. Employees can view their own linked profile and browse departments.

The stack uses Java 21, Spring Boot 3.5, Spring Security, MySQL 8.4, Flyway, React, TypeScript, Vite, React Router, and TanStack Query. Nginx serves the SPA and proxies API requests. [Architecture and diagrams](docs/ARCHITECTURE.md)

## Start with Docker Compose

Install Docker with the Compose plugin and make sure its daemon is running. The database stays on the Compose network. The frontend and development API bind to loopback.

```sh
cp .env.example .env
chmod 600 .env
openssl rand -base64 32
openssl rand -hex 24
```

Use the Base64 result for `JWT_KEY`. Run the hex command independently for `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, and each `DEMO_*_PASSWORD`. Replace every placeholder in `.env`. Leave `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` blank for the demo.

```sh
docker compose up --build -d --wait
docker compose ps
docker compose logs -f backend
```

| Local entry point | URL |
|---|---|
| Frontend | http://localhost:3000 |
| API | http://localhost:8080/api/v1 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Readiness | http://localhost:8080/actuator/health/readiness |

With `SPRING_PROFILES_ACTIVE=dev` and `DEMO_SEED=true`, the app seeds four departments, 20 fictional employees, and these logins. Use the passwords you supplied in `.env`.

| Role | Login email | Password environment variable |
|---|---|---|
| Administrator | `admin@example.test` | `DEMO_ADMIN_PASSWORD` |
| HR | `hr@example.test` | `DEMO_HR_PASSWORD` |
| Employee | `employee@example.test` | `DEMO_EMPLOYEE_PASSWORD` |

Change `BACKEND_PORT` or `FRONTEND_PORT` in `.env` if the default ports are occupied. Add the new browser/API origins to `ALLOWED_ORIGINS`. Seed data persists across restarts and seeding leaves existing passwords intact.

Stop the stack with `docker compose down`. The `-v` option destroys the database volume and its local data.

### PowerShell setup

```powershell
Copy-Item .env.example .env
[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
[Convert]::ToHexString([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(24)).ToLowerInvariant()
notepad .env
docker compose up --build -d --wait
docker compose ps
docker compose logs -f backend
```

These commands use PowerShell 7.2 or newer. Generate a separate hex password for each credential.

### Run individual services

With Java 21, Node 24.13 or later, and `unzip` on Unix, start MySQL locally and create an `ems` database and application user. The user needs schema migration permissions. Load the values from your populated `.env` and point the backend at the local MySQL server.

```sh
set -a
. ./.env
set +a
export DB_URL='jdbc:mysql://localhost:3306/ems?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
(cd backend && ./mvnw spring-boot:run)
```

In a separate terminal:

```sh
cd frontend
npm ci
npm run dev
```

Vite serves http://localhost:5173 and proxies `/api` to port 8080. On Windows, use `backend\mvnw.cmd` and populate the same environment with PowerShell `$env:NAME` assignments before launching. Use a shell-compatible `.env` when sourcing it.

## APIs and tests

Import the [Postman collection](docs/postman/EMS.postman_collection.json), set your local password variable, and run **Auth → Login**. The collection captures the bearer token. The [API guide](docs/API.md) includes curl commands and the role and endpoint matrix.

```sh
(cd backend && ./mvnw -B verify)
(cd frontend && npm ci && npm run lint && npm run typecheck && npm test && npm run build)
```

The Maven verify phase runs MySQL Testcontainers and writes JaCoCo to `backend/target/site/jacoco/index.html`. For a unit-only Java run use `./mvnw test`. Browser tests expect a healthy, seeded Compose stack.

```sh
docker compose up --build -d --wait
set -a
. ./.env
set +a
(cd frontend && npx playwright install chromium && \
  E2E_BASE_URL="http://localhost:${FRONTEND_PORT:-3000}" npm run e2e)
```

Set `E2E_BASE_URL` if you changed `FRONTEND_PORT`. Browser tests create uniquely named synthetic records. Use a disposable project and volume when you want those fixtures isolated.

## Security and operations

The API looks up account status and the current role for each authenticated request. Access tokens live in browser memory with a 15-minute expiry. Refresh cookies are HttpOnly, rotate on use, and have a seven-day absolute lifetime. Login, refresh, and logout require an explicit trusted Origin or Referer. Password changes and administrative resets invalidate tokens and refresh sessions, and archived employee accounts are disabled atomically. The login throttle uses an in-memory window that resets on restart. A multi-instance rollout would need a shared rate-limit store. [API security behavior](docs/API.md)

The last open-source Spring Boot 3.5 release is pinned to satisfy the specification’s Spring Boot 3 requirement. A production deployment needs a plan for commercial maintenance or an upgrade to a supported major release. [Spring Boot 3.5.16 release announcement](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)

The [deployment guide](docs/DEPLOYMENT.md) covers production bootstrap, optional AWS architecture, and troubleshooting. The [implementation status](docs/IMPLEMENTATION_STATUS.md) records verification results and remaining work.
