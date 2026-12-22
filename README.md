# Asset Management Platform

[![CI](https://github.com/sabuburi/asset-management-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/sabuburi/asset-management-platform/actions/workflows/ci.yml)

A modernized equipment and asset management system designed to simplify inventory tracking, equipment allocation, borrowing, and returns.

> **Status:** Prototype [`prototype-v0.1.0`](https://github.com/sabuburi/asset-management-platform/releases/tag/prototype-v0.1.0) is released.
> Upcoming work is tracked in [GitHub Issues](https://github.com/sabuburi/asset-management-platform/issues)
> — the next batch is the [`prototype-v0.2.0` milestone](https://github.com/sabuburi/asset-management-platform/milestone/1).

## Overview

This project is an extension and modernization of a high-school computer science project — the *Storage Management System* (`krm876`), a console-based Java tool built for a school MakerSpace.

The original system tracked equipment in fixed grids and flat text files. This version aims to preserve its purpose while replacing its architecture with a maintainable web platform that supports both staff and student self-service.

## Objectives

- Modernize the original equipment management system.
- Improve equipment inventory tracking and management.
- Streamline equipment borrowing and returning processes.
- Introduce user authentication and role-based access control.
- Improve maintainability, scalability, and overall user experience.

## Features

> Features are subject to implementation.

- [x] Equipment registration and management
- [x] Inventory tracking (items, categories, storage locations)
- [x] Equipment borrowing and returns
- [x] Borrow / reservation requests with staff approval
- [x] Overdue tracking
- [x] User authentication and authorization (student, staff, admin roles)
- [x] Equipment availability tracking
- [ ] Borrowing history and activity logs
- [x] Dashboard and reporting
- [x] Search and filtering (inventory search; API category filter)

## Tech Stack

- **Backend:** Java 25, Spring Boot 4.0.x
- **Database:** PostgreSQL (with Flyway migrations)
- **Frontend:** Thymeleaf (server-rendered, in the same Spring Boot app)
- **Tools:** Git, GitHub, Maven Wrapper, Docker Compose, JUnit

## Project Structure

```text
asset-management-platform/
├── krm876/          # Original high-school implementation (archived reference)
├── .github/workflows/ # CI (H2, PostgreSQL 17, Docker) and prototype release workflow
├── docs/            # Architecture and design documents
├── src/             # Spring Boot application (package-by-feature)
├── Dockerfile       # Multi-stage image build (Maven + Temurin 25 JRE, non-root)
├── docker-compose.yml  # PostgreSQL, plus optional app service under the `app` profile
├── README.md
└── .gitignore
```

## Getting Started

### Option A: zero-setup local run (H2 dev database)

No PostgreSQL or Docker needed. The `dev` profile uses a file-backed H2 database in PostgreSQL
compatibility mode at `./data/ams-dev` and seeds a local admin account:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Then open <http://localhost:8080> and log in with **admin@ams.local / admin12345**
(override with `APP_SEED_ADMIN_EMAIL`, `APP_SEED_ADMIN_PASSWORD`, `APP_SEED_ADMIN_NAME` if desired).
Delete the `data/` folder to reset the local database.

### Option B: PostgreSQL

1. Start PostgreSQL (or point `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` at your own instance):

   ```bash
   docker compose up -d
   ```

2. (Optional) Seed an initial admin account:

   ```bash
   set APP_SEED_ADMIN_EMAIL=admin@example.com      # PowerShell: $env:APP_SEED_ADMIN_EMAIL="..."
   set APP_SEED_ADMIN_PASSWORD=change-me-please
   ```

3. Run the application:

   ```bash
   ./mvnw spring-boot:run       # Windows: .\mvnw.cmd spring-boot:run
   ```

4. Open <http://localhost:8080>. Flyway applies the database migrations on startup.

### Option C: app + PostgreSQL with Docker Compose

Build the image and start the whole stack (PostgreSQL + application):

```bash
docker compose --profile app up -d --build --wait
```

Open <http://localhost:8080> and log in with **admin@ams.local / admin12345** (override
`APP_SEED_ADMIN_EMAIL`, `APP_SEED_ADMIN_PASSWORD`, `APP_SEED_ADMIN_NAME` and `POSTGRES_PASSWORD`
in the environment before starting; change these defaults for anything beyond local use).
The app container runs as a non-root user and exposes `GET /api/health` for liveness checks.
Stop with `docker compose --profile app down` (add `-v` to delete the database volume).

Without the `app` profile, `docker compose up -d` still starts only PostgreSQL for local development.

### Tests and CI

Run the test suite with `./mvnw test` (Windows: `.\mvnw.cmd test`). By default it uses an in-memory
H2 database in PostgreSQL mode. To run the same suite against a real PostgreSQL database, point the
test overrides at it:

```powershell
$env:AMS_TEST_DB_URL="jdbc:postgresql://localhost:5432/ams_test"
$env:AMS_TEST_DB_DRIVER="org.postgresql.Driver"
$env:AMS_TEST_DB_USER="ams"
$env:AMS_TEST_DB_PASSWORD="ams"
.\mvnw.cmd test
```

GitHub Actions (`.github/workflows/ci.yml`) runs the suite on H2, repeats it against PostgreSQL 17,
and builds the Docker image and smoke-tests the Compose stack (`/api/health` and the seeded admin).

### Prototype releases

Tagged prototypes are published under [`prototype-v<version>` releases](https://github.com/sabuburi/asset-management-platform/releases)
(current: `prototype-v0.1.0`). Pushing such a tag runs `.github/workflows/release.yml`, which tests the
code, publishes the container image to GHCR and creates a GitHub Release with `ams.jar` attached.

- **Runnable jar (requires Java 25):** download `ams.jar` from the release and run it with the
  zero-setup H2 dev database:

  ```powershell
  java -jar ams.jar --spring.profiles.active=dev
  ```

  Then open <http://localhost:8080> and sign in with **admin@ams.local / admin12345**.

- **Container image:** `ghcr.io/sabuburi/asset-management-platform:prototype-v0.1.0`. It requires
  PostgreSQL via `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` (optionally `APP_SEED_ADMIN_*`), as in
  Options B/C above.

See [`docs/architecture.md`](docs/architecture.md) for the design and [`docs/api.md`](docs/api.md) for the REST API.

### Web pages

After logging in at `/login`, users land on a role-aware dashboard:

| Path | Who | Purpose |
|---|---|---|
| `/dashboard` | any signed-in user | Student stats and activity, or staff overview (pending requests, active/overdue loans, stock) |
| `/inventory` | any signed-in user | Stock list with search and recent adjustment history; staff can record adjustments |
| `/reservations` | any signed-in user | Request equipment and cancel own pending/approved requests |
| `/loans` | any signed-in user | View own loans and outstanding lines |
| `/staff/reservations` | staff/admin | Approve (shows available stock per location), reject and fulfil reservation requests |
| `/staff/loans` | staff/admin | Create direct loans, list all/active/overdue loans, process returns |
| `/staff/catalog` | staff/admin | Manage categories, locations and items (create, edit details, activate/deactivate) |
| `/admin/users` | admin | Create and list user accounts |

Approved reservations expire automatically once their requested holding window passes, releasing reserved
stock back to availability (scheduled job, enabled by default; see `app.jobs.expire-reservations.*`).

## Planned Work

Planned improvements are tracked as [GitHub Issues](https://github.com/sabuburi/asset-management-platform/issues).

### Next: `prototype-v0.2.0` ([milestone](https://github.com/sabuburi/asset-management-platform/milestone/1))

- [ ] [#1 — Add demo seed data for local demos](https://github.com/sabuburi/asset-management-platform/issues/1)
- [ ] [#2 — Implement audit logging and activity / borrowing history UI](https://github.com/sabuburi/asset-management-platform/issues/2)
- [ ] [#3 — Build reporting views and CSV exports](https://github.com/sabuburi/asset-management-platform/issues/3)
- [ ] [#6 — Add self-service password change and harden seeded admin](https://github.com/sabuburi/asset-management-platform/issues/6)
- [ ] [#7 — Add due-soon and overdue notifications/indicators](https://github.com/sabuburi/asset-management-platform/issues/7)
- [ ] [#8 — Add browser E2E tests and a stock concurrency test](https://github.com/sabuburi/asset-management-platform/issues/8)

### Also planned

- [ ] [#4 — Add README screenshots, demo walkthrough and architecture diagram](https://github.com/sabuburi/asset-management-platform/issues/4)
- [ ] [#5 — Choose and add a project LICENSE](https://github.com/sabuburi/asset-management-platform/issues/5)
- [ ] [#9 — Enable Dependabot and CodeQL](https://github.com/sabuburi/asset-management-platform/issues/9)
- [ ] [#10 — Add Render blueprint for a live prototype deployment](https://github.com/sabuburi/asset-management-platform/issues/10)

## Development Roadmap

- [x] Original equipment management system developed in high school
- [x] Review and evaluate the original implementation
- [x] Redesign the system architecture and data model
- [x] Set up project scaffolding and database migrations
- [x] Implement core modules (identity, catalog, inventory, lending)
- [x] Implement testing and validation
- [x] Build the core user interface (web pages)
- [x] Add Docker packaging, Compose stack and GitHub Actions CI
- [x] Publish `prototype-v0.1.0` (GitHub Release, runnable jar and GHCR image)
- [ ] Complete the [`prototype-v0.2.0` milestone](https://github.com/sabuburi/asset-management-platform/milestone/1)
- [ ] Expand equipment management functionality
- [ ] Deploy the updated platform

## Project Background

This project represents the continuation of an earlier software development experience, revisiting an existing solution with a focus on better engineering practices, maintainability, and scalability.

Rather than starting from scratch, the goal is to identify opportunities for improvement and evolve the original system into a more capable platform.

## License

To be determined.
