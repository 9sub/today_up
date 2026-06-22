# Agent Guide For Today-Up BE

This file defines project-specific rules for agents working in `today-up-be`.

## Project Context

- Source backend: `../../Team6-6CanDoIt/backend`
- Target backend: `.` (`a11_final_yerin_soohwan/today-up-be`)
- Migration checklist: `BE_MIGRATION_TODO.md`
- Domain harness requirements: `DOMAIN_HARNESS_REQUIREMENTS.md`
- Execution plan: `MASTER_PLAN.md`
- Monitoring guide: `MONITORING.md`
- Language/framework: Java 21, Gradle, Spring Boot 4.0.6

## Non-Negotiable Architecture Rule

Keep exactly 4 Gradle modules:

- `common` -> `app-common`
- `domain` -> `app-domain`
- `api` -> `app-api`
- `worker` -> `app-worker`

Do not recreate the source backend's old module layout:

- no `common-modules/*`
- no `domain-modules/*`
- no `infrastructure-modules/*`
- no `application-modules/*`

When migrating old code, fold it into one of the 4 existing modules.

## Module Responsibilities

`app-common`

- Shared exceptions
- Common utility classes
- Reusable support code with no direct dependency on API or worker runtime

`app-domain`

- JPA entities
- Domain models
- Domain services/use cases
- Repository interfaces and implementations
- Querydsl configuration and custom repository code

`app-api`

- HTTP controllers
- Request/response DTOs
- API-facing services
- Auth/security/JWT
- Swagger/OpenAPI configuration
- S3 upload integration if exposed through API
- Redis reads only if the API path directly needs Redis

`app-worker`

- Batch jobs
- Schedulers
- KMA/weather API callers
- Forecast processing flows
- Redis cache writes
- Worker runtime configuration

## Migration Priorities

Work from `BE_MIGRATION_TODO.md`. Current highest priorities:

1. Keep `DOMAIN_HARNESS_REQUIREMENTS.md` aligned with requested feature behavior before adding harnesses.
2. Follow `MASTER_PLAN.md` for phase order unless the user explicitly reprioritizes.
3. Make tests run reliably without requiring manual local MySQL.
4. Migrate worker/batch/weather ingestion into `app-worker`.
5. Migrate weather card API into `app-api` and supporting domain logic into `app-domain`.
6. Migrate interaction/report/like/card history behavior.
7. Restore Redis, KMA, S3, Querydsl, and Testcontainers support inside the 4-module structure.

## Build And Test Commands

Run from this directory:

```bash
./gradlew test
./gradlew build
```

Use narrower tests while iterating:

```bash
./gradlew :api:test
./gradlew :domain:test
./gradlew :worker:test
./gradlew :common:test
```

Current known failing tests when Docker is not running:

- `TodayUpApplicationTests > contextLoads()`
- `AuthServiceTest > signUpAndSignIn()`

Known likely cause:

- `app-api/src/test/resources/application.yml` uses Testcontainers MySQL.
- Docker must be running and reachable before `./gradlew test`.
- If Docker is running and these tests still fail, then treat the new failure as a real test or application issue.

## Mock API

Mock FE-compatible endpoints are available under:

```text
/api/mock
```

For the legacy frontend, set:

```text
VITE_API_BASE_URL=http://localhost:8080/api/mock
```

The mock controller mirrors paths such as `/user/sign-in`, `/card/mountain`, `/card/course/{courseId}/forecast`, and `/card/interaction/report/{courseId}`. Keep mock responses lightweight and deterministic. Do not put real business logic in mock endpoints.

## Configuration Rules

- Keep secrets out of Git.
- Prefer environment variables for credentials and API keys.
- Split configuration by profile when needed:
  - `application.yml`
  - `application-local.yml`
  - `application-prod.yml`
  - `src/test/resources/application.yml`
- Do not rely on `ddl-auto: update` for production behavior.

## Repository Hygiene

Do not commit generated or local-only files:

- `.gradle/`
- `build/`
- `*.jar`
- `.idea/`
- `*.iml`
- `.DS_Store`

Update `.gitignore` if any of these appear as trackable files.

## Coding Style

- Follow existing package naming under `org.example.todayup`.
- Prefer Spring/JPA/Gradle conventions already used in the target project.
- Keep changes scoped to the requested migration or fix.
- Do not rename modules or move the project root.
- Add tests when migrating behavior from the source backend.
- Keep comments short and only where they explain non-obvious logic.

## Source Mapping Guide

Use this mapping when moving code from `Team6-6CanDoIt/backend`:

- Old `common-modules/exception` -> `app-common`
- Old `common-modules/util` -> `app-common`, unless it depends on domain concepts
- Old `domain-modules/*` -> `app-domain`
- Old `application-modules/api-server` -> `app-api`
- Old `application-modules/batch-server` -> `app-worker`
- Old `infrastructure-modules/kma-adapter-module` -> `app-worker`
- Old `infrastructure-modules/redis-module` -> `app-worker`, or `app-api` for direct API reads
- Old `infrastructure-modules/s3-client-module` -> `app-api`
- Old `infrastructure-modules/querydsl-module` -> `app-domain`
- Old `infrastructure-modules/testcontainers-module` -> test source sets in the module that needs it

## Completion Criteria

A migration task is not done until:

- The migrated behavior is wired into the 4-module target structure.
- Relevant tests pass or a concrete remaining blocker is documented.
- `BE_MIGRATION_TODO.md` is updated if task status changes.
- `DOMAIN_HARNESS_REQUIREMENTS.md` or `MASTER_PLAN.md` is updated if scope, priority, or domain behavior changes.
- No generated build artifacts or IDE files are introduced.
