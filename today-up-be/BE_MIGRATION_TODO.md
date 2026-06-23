# BE Migration TODO

Source: `Team6-6CanDoIt/backend`  
Target: `a11_final_yerin_soohwan/today-up-be`

## Current Status

- Source backend has about 449 non-build files.
- Target backend has about 83 non-build files.
- Target module structure is simplified to `common`, `domain`, `api`, `worker`.
- Keep the target backend as 4 modules. Do not recreate the source backend's 15-module structure.
- Testcontainers MySQL test configuration has been added for `app-api`.
- `./gradlew test` passes when Docker daemon is running.

## Module Policy

Keep this structure:

- `app-common`: shared exceptions, shared utilities, common support code
- `app-domain`: entities, domain models, repositories, domain services/use cases
- `app-api`: controllers, request/response DTOs, API services, auth/security, Swagger
- `app-worker`: batch jobs, schedulers, KMA calls, Redis writes, worker runtime config

When migrating from source modules, move the code into one of these 4 modules instead of creating a new module.

Previously failing tests, now covered by Testcontainers:

- `TodayUpApplicationTests > contextLoads()`
- `AuthServiceTest > signUpAndSignIn()`

Runtime requirement:

- Docker daemon must be running for Testcontainers-based tests.

## Done

- [x] Basic Gradle multi-module structure
- [x] `app-common`, `app-domain`, `app-api`, `app-worker` modules
- [x] Mock API under `/api/mock`
- [x] Basic JWT classes
- [x] Basic auth controller/service
- [x] Basic user controller/service
- [x] Basic mountain controller/service
- [x] Some domain entities and JPA repositories
- [x] Swagger basic configuration
- [x] Dev Dockerfile / Docker Compose skeleton
- [x] Basic DB-backed forecast query API for saved `forecast` rows

## High Priority

- [ ] Replace mock API with real migrated API behavior
  - [x] Open FE-compatible mock paths under `/api/mock`
  - [x] Mock auth/user endpoints
  - [x] Mock mountain/course/weather card endpoints
  - [x] Mock report/keyword/like endpoints
  - [ ] Migrate real weather card API behavior
  - [ ] Migrate real interaction/report/like behavior

- [ ] Fix test environment
  - [x] Add test profile or `src/test/resources/application.yml`
  - [x] Decide between H2 and Testcontainers
  - [x] Add Testcontainers MySQL dependencies
  - [x] Verify `./gradlew test` with Docker running
  - [x] Make `./gradlew test` pass without requiring a manually running local MySQL

- [ ] Migrate worker/batch functionality
  - [x] Worker Spring Batch dependency setup
  - [x] Scheduling configuration skeleton
  - [x] Chained forecast job configuration skeleton
  - [x] Startup/scheduled chained job launcher skeleton
  - [x] Placeholder short forecast step
  - [x] Short forecast chunk step skeleton
  - [x] Short forecast grid reader
  - [x] Short forecast processor/writer placeholders
  - [x] Worker context test with Testcontainers MySQL
  - [x] Short forecast KMA API call and mapping
  - [x] Short forecast JDBC write behavior
  - [x] Ultra short forecast updates existing SHORT forecast rows and inserts missing forecast rows
  - [ ] Short/ultra forecast Redis write behavior
  - [x] Ultra short forecast batch flow
  - [x] Mountain forecast batch flow
  - [x] Midterm forecast batch flow
  - [ ] JDBC writers
  - [ ] Redis writers
  - [ ] Batch tests

- [ ] Migrate weather card API
  - [x] `WeatherCardController`
  - [x] `WeatherCardService`
  - [x] Forecast card response DTOs
  - [x] Course card response DTOs
  - [x] Mountain card response DTOs
  - [x] Hourly weather response
  - [x] API tests
  - [ ] Service tests

- [ ] Migrate interaction/report/like/card history
  - [ ] Interaction command API/controller/service
  - [ ] Interaction query API/controller/service
  - [ ] Report create request
  - [ ] Report card response
  - [ ] Card history domain/entity/repository
  - [ ] Keyword/filter logic
  - [ ] Like/report behavior tests

## Domain Migration

- [ ] Forecast domain
  - [ ] Domain model
  - [ ] Mapper
  - [ ] Use case/service
  - [ ] Adapter/repository implementation
  - [ ] Querydsl repository
  - [ ] Redis query service
  - [ ] Tests and fixtures

- [ ] Grid domain
  - [ ] Domain model
  - [ ] Converter
  - [ ] Use case/service
  - [ ] Repository implementation
  - [ ] Tests and fixtures

- [ ] Image domain
  - [ ] Domain model
  - [ ] Image metadata
  - [ ] Use case/service
  - [ ] Tests and fixtures

- [ ] Mountain domain
  - [ ] Complete domain model parity
  - [ ] Course plan logic
  - [ ] Adapter/repository implementation
  - [ ] JDBC repositories
  - [ ] Mapper
  - [ ] Tests and fixtures

- [ ] User domain
  - [ ] Login ID checker
  - [ ] Nickname checker
  - [ ] Password checker
  - [ ] Profile command use case
  - [ ] Sign use case parity
  - [ ] Tests and fixtures

## Infrastructure Migration Into 4 Modules

- [ ] KMA adapter functionality
  - Target module: `app-worker`
  - [x] Common API caller
  - [ ] API request builder
  - [ ] Forecast API type configuration
  - [x] Mountain forecast API caller
  - [x] Short forecast API caller
  - [x] Ultra forecast API caller
  - [x] Midterm forecast API callers
  - [ ] Request/response DTOs
  - [ ] Adapter tests and fixtures

- [ ] Redis functionality
  - Target module: `app-worker` for batch/cache writes
  - Target module: `app-api` if API read path needs Redis directly
  - [ ] Redis configuration/properties
  - [ ] Redis loader/supporter
  - [ ] Redis key generator
  - [ ] Redis scanner
  - [ ] Record mapper/type converter
  - [ ] Throttling managers
  - [ ] Retry handling
  - [ ] Redis tests

- [ ] S3 client functionality
  - Target module: `app-api`
  - [ ] S3 configuration/properties
  - [ ] S3 service
  - [ ] Image upload integration point

- [ ] Querydsl functionality
  - Target module: `app-domain`
  - [ ] Querydsl configuration
  - [ ] Generated Q-class setup
  - [ ] Custom repository wiring

- [ ] Testcontainers support
  - Target module: each module's test source set as needed
  - [ ] Redis container fixture
  - [ ] Spring Boot test container base classes
  - [ ] MySQL/Testcontainers strategy if needed

## Common Utility Migration

- [ ] Exception common module parity
  - [ ] Custom exception
  - [ ] Exception creator
  - [ ] Exception interface/code
  - [ ] HTTP status abstraction

- [ ] Hiking/activity utilities
  - [ ] Hiking activity calculator
  - [ ] Temperature factor
  - [ ] Humidity factor
  - [ ] Precipitation factor
  - [ ] Wind speed factor
  - [ ] Daily temperature range factor

- [ ] Weather calculation utilities
  - [ ] Altitude adjustment
  - [ ] Apparent temperature calculator
  - [ ] Time utilities
  - [ ] API time utilities

- [ ] Recommendation/comment utilities
  - [ ] Comment provider
  - [ ] Temperature comment
  - [ ] Precipitation comment
  - [ ] Snow accumulation comment
  - [ ] Wind speed comment
  - [ ] Level calculation types

## Configuration

- [ ] Split application configuration
  - [ ] `application.yml`
  - [ ] `application-local.yml`
  - [ ] `application-prod.yml`
  - [ ] `src/test/resources/application.yml`

- [ ] Verify required environment variables
  - [ ] DB URL/user/password
  - [ ] JWT secret
  - [ ] KMA API key
  - [ ] Redis host/port
  - [ ] S3 credentials/bucket

- [ ] Review JPA settings
  - [ ] Avoid `ddl-auto: update` for production
  - [ ] Set dialect/profile behavior explicitly

## Build And Dependency Cleanup

- [ ] Compare Gradle dependencies with source backend
- [ ] Keep Gradle project includes limited to `common`, `domain`, `api`, `worker`
- [ ] Add missing Spring Batch dependencies
- [ ] Add missing Redis dependencies
- [ ] Add missing S3 dependencies
- [ ] Add missing Querydsl dependencies
- [ ] Add missing Testcontainers dependencies
- [ ] Check Java version and Gradle wrapper compatibility

## Deployment And CI/CD

- [ ] Migrate or rewrite deployment scripts
  - [ ] `appspec.yml`
  - [ ] `scripts/deploy/before_install.sh`
  - [ ] `scripts/deploy/start_application.sh`
  - [ ] `scripts/deploy/stop_application.sh`
  - [ ] `scripts/deploy/validate_service.sh`

- [ ] Migrate Docker Compose deployment config
- [ ] Review root `.dockerignore`
- [ ] Recreate BE CI workflow
- [ ] Recreate BE CD workflow
- [ ] Confirm target repository branch/environment names

## Repository Hygiene

- [ ] Remove build artifacts from Git tracking
  - [ ] `.gradle/`
  - [ ] `build/`
  - [ ] `*.jar`

- [ ] Remove IDE files from Git tracking unless intentionally shared
  - [ ] `.idea/`
  - [ ] `*.iml`

- [ ] Confirm `.gitignore` covers generated files
- [ ] Remove `.DS_Store`

## Verification Checklist

- [ ] `./gradlew clean test`
- [ ] `./gradlew build`
- [ ] API server starts locally
- [ ] Worker starts locally
- [ ] Swagger page opens
- [ ] Auth signup/signin works
- [ ] User profile API works
- [ ] Mountain list/detail/course APIs work
- [ ] Weather card APIs work
- [ ] Interaction/report/like APIs work
- [ ] Batch jobs run against dev dependencies
- [ ] Redis cache read/write works
- [ ] KMA API integration works with configured per-API keys
- [ ] S3 upload works in dev or mocked environment
