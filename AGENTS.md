# Employee Management System

- Treat EMPLOYEE_MANAGEMENT_SYSTEM.md as the primary specification.
- Keep backend packages feature-oriented. Use DTOs at API boundaries, Flyway migrations, and MySQL for integration tests.
- Keep frontend requests relative to /api and access tokens in memory. Keep credentials in environment variables and use synthetic fixtures.
- From backend run ./mvnw verify. From frontend run npm ci, npm run lint, npm run typecheck, npm test, and npm run build.
- Use Docker Compose for the full stack and browser tests. Do not delete data volumes, publish code or provision cloud resources without explicit authorization.
- Update docs/IMPLEMENTATION_STATUS.md with verified results and blockers.
