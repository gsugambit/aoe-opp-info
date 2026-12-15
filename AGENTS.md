## Package Structure
- config - @Configuration classes for bean/property creation during startup
- controller - controllers for handling REST path/parameter definitions go here
- service - business logic for handling REST requests go into this package. Reuse existing services if that makes sense.
- repository - Database Access Repositories or External HTTP connectors go in this package
- dto - here are DTO (Data Transfer Object) for returning to the UI
- dao - here are DAO (Data Access Object) for deserializing database results into a POJO (Plan Old Java Object)
    - hibernate/Spring Data will use these
- exception - all created exceptions go here
- utils - utility functions (usually static) go here

- 
## Exception Handling

- Custom Exceptions: Create custom domain exception classes extending `RuntimeException`.
- Global Exception Handler: Use `@ControllerAdvice` and `@ExceptionHandler` to handle exceptions globally.
- HTTP Status Codes: Map exceptions to appropriate HTTP status codes in REST controllers.
- Error Response Structure: Define a consistent error response structure

## Testing

- Use JUnit 5 for unit and integration testing.
- Use Mockito for mocking dependencies in unit tests.
- Look at existing patterns in tests and match them where possible
- Use `@SpringBootTest` for integration tests that require the Spring context.
- Use `given/when/then` structure in test methods for clarity.
- Method naming could follow snake_case or camelCaset convention for test methods (e.g., `get_user_by_id_ok`, `get_user_by_id_not_found_ko`).
- Avoid reflection in tests.
- Avoid business logic in tests; focus on behavior verification.

## CDLC Hard Rules (AI-orchestrated builds)

These rules apply to all CDLC pipeline work (worktrees under `~/projects/aoe-opp-info-worktrees/` on branches `cdlc/feat-*`) and are non-negotiable:

- **Verification is H2 only.** `./gradlew test` is the source of truth. Never run `bootRun`, `bootTest`, or any task that starts the real application server.
- **Never use the `local` Spring profile.** Do not pass `--spring.profiles.active=local` and never connect to a PostgreSQL database (including `localhost:5477`) from a worktree. The real database holds live game data and must not be touched by builds.
- **Flyway migrations are additive only.** New versions (`V{n}__*.sql`) may add tables, columns or indexes. Never modify or delete an existing migration.
- **Keep the `/api/v1/aoe4-opp` JSON shapes in sync with the `my-first-vite` frontend** (`src/features/aoe4-opp/aoe4OppApi.ts`). New endpoints are additive; existing response shapes are stable.
- **The full existing test suite must stay green** (`./gradlew test`). New features are covered by tests following the existing JUnit 5 + Mockito, `@SpringBootTest` on H2, given/when/then patterns.
