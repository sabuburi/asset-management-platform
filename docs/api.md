# API Reference

All endpoints live under `/api` and use **HTTP Basic authentication** with the user's email and password.
The API is stateless; CSRF is not required for `/api/**`. Errors are returned as RFC 9457 problem details
(`application/problem+json`) with appropriate status codes: `400` validation/domain input, `401` unauthenticated,
`403` forbidden, `404` not found, `409` conflict (duplicates, insufficient stock, invalid state).

Role hierarchy: `ADMIN > STAFF > STUDENT`.

## Health

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/health` | public | Returns `{"status":"UP"}` |

## Identity

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/me` | authenticated | Current user profile |
| GET | `/api/users` | ADMIN | List all users |
| POST | `/api/users` | ADMIN | Create a user |

`POST /api/users` body:

```json
{ "email": "teacher@example.com", "password": "at-least-8-chars", "fullName": "Teacher Name", "role": "STAFF", "studentId": null }
```

## Catalog

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/categories` | authenticated | List categories |
| GET | `/api/categories/{id}` | authenticated | Get category |
| POST | `/api/categories` | STAFF | Create category `{ "name": "Tools" }` |
| GET | `/api/locations` | authenticated | List storage locations |
| GET | `/api/locations/{id}` | authenticated | Get location |
| POST | `/api/locations` | STAFF | Create location `{ "code": "R1-C2", "description": "Top shelf" }` |
| GET | `/api/items?includeInactive=&categoryId=` | authenticated | List items |
| GET | `/api/items/{id}` | authenticated | Get item |
| POST | `/api/items` | STAFF | Create item `{ "name": "Gluegun", "description": "...", "categoryId": 1, "unit": "piece" }` |
| PUT | `/api/items/{id}` | STAFF | Update item details |
| PATCH | `/api/items/{id}/active` | STAFF | Activate/deactivate `{ "active": false }` |

## Inventory

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/stock` | authenticated | All stock entries with availability |
| GET | `/api/stock/item/{itemId}` | authenticated | Stock entries for one item |
| GET | `/api/stock/item/{itemId}/location/{locationId}` | authenticated | Single stock entry |
| GET | `/api/stock/adjustments?itemId=` | authenticated | Stock adjustment history |
| POST | `/api/stock/adjustments` | STAFF | Record manual adjustment |

`POST /api/stock/adjustments` body:

```json
{ "itemId": 1, "locationId": 1, "type": "NEW", "quantity": 10, "reason": "Initial delivery" }
```

`type` is `NEW` (positive quantity added), `BROKEN` (positive quantity removed) or `CORRECTION` (non-zero signed delta).

## Reservations

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/reservations` | authenticated | Request a reservation for the current user |
| GET | `/api/reservations/mine` | authenticated | Current user's reservations |
| GET | `/api/reservations?status=PENDING` | STAFF | Reservations by status |
| POST | `/api/reservations/{id}/approve` | STAFF | Approve `{ "locationId": 1 }` (reserves stock) |
| POST | `/api/reservations/{id}/reject` | STAFF | Reject a pending request |
| POST | `/api/reservations/{id}/cancel` | requester | Cancel a pending or approved reservation |
| POST | `/api/reservations/{id}/fulfill` | STAFF | Convert to loan `{ "dueAt": "2027-01-15T08:00:00Z" }` |

`POST /api/reservations` body:

```json
{ "itemId": 1, "quantity": 2, "desiredFrom": "2027-01-10T08:00:00Z", "desiredUntil": "2027-01-12T08:00:00Z" }
```

## Loans

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/loans/mine` | authenticated | Current user's loans |
| GET | `/api/loans?scope=all\|active\|overdue` | STAFF | List loans |
| GET | `/api/loans/{id}` | owner or STAFF | Loan details |
| POST | `/api/loans` | STAFF | Create a direct loan |
| POST | `/api/loans/{id}/lines/{lineId}/return` | STAFF | Partial return `{ "quantity": 1 }` |
| POST | `/api/loans/{id}/return` | STAFF | Return all outstanding units |

`POST /api/loans` body:

```json
{
  "borrowerId": 3,
  "dueAt": "2027-02-01T08:00:00Z",
  "notes": "Class project",
  "lines": [ { "itemId": 1, "locationId": 1, "quantity": 4 } ]
}
```

## Example

```bash
curl -u staff@example.com:password-123 http://localhost:8080/api/stock
```
