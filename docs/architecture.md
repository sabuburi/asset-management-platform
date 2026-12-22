# Architecture

## Overview

The Asset Management Platform is a **modular monolith**: one Spring Boot application, one PostgreSQL database, package-by-feature modules that interact only through public service interfaces.

```
com.krm.ams
├── identity/    users, roles (STUDENT, STAFF, ADMIN), authentication
├── catalog/     item types, categories, storage locations
├── inventory/   stock balances per item/location, stock adjustments
├── lending/     reservations/requests, loans, returns, overdue
├── reporting/   usage stats, overdue summaries (later)
└── shared/      clock, audit, error handling, security config, base entities
```

## Domain model

| Concept | Meaning |
|---|---|
| **Item** | A type of equipment (e.g. `Gluegun`), with category and unit |
| **Category** | Grouping for browsing/reporting |
| **Location** | Physical storage spot, e.g. `R1-C2` |
| **StockEntry** | Quantity of one item at one location: `on_hand`, `reserved`; available = `on_hand - reserved - on_loan` |
| **StockAdjustment** | Immutable record of new/broken/corrected stock with actor and reason |
| **User** | Account with role `STUDENT`, `STAFF` or `ADMIN`; optional student ID |
| **Loan** | A borrowing event: borrower, `borrowed_at`, `due_at`, status |
| **LoanLine** | Item + location + quantity borrowed/returned (supports multi-item loans and partial returns) |
| **Reservation** | Student request for item/quantity over a date range, pending staff approval |

## Data schema (core tables)

- `users` — id, email (unique), password_hash, full_name, role, student_id (nullable), active, created_at
- `categories` — id, name (unique)
- `locations` — id, code (unique), description
- `items` — id, name, description, category_id, unit, active
- `stock_entries` — id, item_id, location_id, on_hand (>= 0), reserved (>= 0), on_loan (>= 0), version, unique(item_id, location_id); `reserved + on_loan <= on_hand`
- `loans` — id, borrower_id, status, borrowed_at, due_at, returned_at, created_by, notes
- `loan_lines` — id, loan_id, item_id, location_id, quantity, quantity_returned
- `reservations` — id, requester_id, item_id, location_id (nullable; set on approval), quantity, desired_from, desired_until, status, decided_by, decided_at, created_at
- `stock_adjustments` — id, item_id, location_id, type (`NEW`, `BROKEN`, `CORRECTION`), quantity_delta, reason, performed_by, created_at
- `audit_log` — actor, action, entity, entity_id, before/after JSON, timestamp

Schema is managed by Flyway migrations in `src/main/resources/db/migration`. Overdue is derived (`status active AND due_at < now`), not stored.

## State machines

**Reservation:** `PENDING -> APPROVED -> FULFILLED` | `PENDING -> REJECTED` | `PENDING/APPROVED -> CANCELLED` | `APPROVED -> EXPIRED`

**Loan:** `ACTIVE -> PARTIALLY_RETURNED -> RETURNED`

## Stock invariants

- `on_hand >= 0`, `reserved >= 0`, `on_loan >= 0`, and `reserved + on_loan <= on_hand`
- All stock changes go through the `inventory` service inside a transaction.
- Concurrent allocation/release locks the affected `stock_entries` row (`SELECT ... FOR UPDATE`) plus `@Version`.

## Roles

- **STUDENT:** browse availability, create/cancel own reservations, view own loans
- **STAFF:** approve requests, create/fulfill loans, process returns, adjust stock
- **ADMIN:** additionally manages users, items, locations

## Legacy mapping

The original high-school implementation lives in `krm876/` as an archived reference.

| Legacy (`krm876/Product`) | Modernized concept |
|---|---|
| `ia.spec` 2D name grid | `items` + `categories` |
| grid coordinates `(i, j)` | `locations` |
| `ia.matrix` quantities | `stock_entries.on_hand` |
| four parallel `.txt` loan files | `loans` + `loan_lines` |
| `updateStorage()` | `stock_adjustments` |
| free-text borrower names | `users` |

Dropped: fixed 4x4 grid, flat-file persistence, in-memory-only stock state.
