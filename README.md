# GearLoop

A compact equipment lending application using Java 21, Spring Boot, JDBC, H2 SQL and a plain HTML/CSS/JavaScript interface. Four fictional items can be borrowed and returned, with a persistent loan history. This is a local demo, not a public rental service.

## Run and test

Install JDK 21 and Maven 3.9+. From this directory:

```sh
mvn --batch-mode verify
java -XX:ActiveProcessorCount=2 -Xmx256m -jar target/gearloop-0.1.0.jar
```

Open http://127.0.0.1:8091/. Stop with Ctrl+C. The server listens on loopback only. A dedicated H2 file is created under `data/gearloop`; restarting preserves loans. Do not run two app processes against the same embedded database file. For a separate database set `GEARLOOP_DB_URL` to a dedicated H2 JDBC URL before startup. Never point the demo at another application's database.

STS: File → Import → Maven → Existing Maven Projects, select this folder, use a JDK 21 execution environment, then Run As → Spring Boot App on `GearLoopApplication`. The `pom.xml` declares dependencies and executable-jar packaging. There is no frontend npm install or build step.

## Demo

Use a synthetic borrower such as Alex Demo. Borrow the camera, choose a due date from today through 14 days later, and confirm. Its availability changes immediately. Open history, return it, and observe the history entry remains while the shelf becomes available. The View selector filters available/on-loan equipment. An overdue loan is one with due date before Toronto's current date; no reminder email or automatic return occurs.

## Design and API

- `GET /api/config`: Toronto calendar bounds.
- `GET /api/assets`: four seeded equipment items, current borrower and derived overdue flag.
- `GET /api/assets/{id}/loans`: chronological history, newest borrowing first.
- `POST /api/assets/{id}/loans`: `{ "requestId": "UUID", "borrower": "Alex Demo", "dueDate": "YYYY-MM-DD" }`. First success 201; exact retry 200 with `created:false`.
- `POST /api/assets/{id}/loans/{loanId}/return`: `{ "requestId": "UUID" }`. Returns the loan, including its return timestamp. Repeat returns are 200 and leave that timestamp unchanged.

Borrower names are trimmed, 2–80 characters, without ISO control characters. Dates must be valid and within the allowed range on the first borrow. Unknown JSON properties, missing required fields and invalid UUID/date input are rejected. Errors carry a machine-readable code and a display message. Missing resources return 404; unavailable equipment or conflicting request IDs return 409.

`assets` stores the equipment catalog; `loans` preserves immutable borrowing details plus one eventual return timestamp; `active_loans` has one primary-key row per currently borrowed asset. Both borrowing and returning lock the asset row with `SELECT ... FOR UPDATE` inside a transaction. The lock serializes decisions for that item, while SQL foreign/unique keys guard the relationships. A failed write rolls the whole operation back.

The client-generated borrow UUID is the loan ID. Same ID and same normalized details return the existing loan, even after it was returned; they do not create a new loan. Same ID with different details is rejected. Concurrent reuse of a key across different assets can fail with WRITE_CONFLICT; refreshing and retrying exposes REQUEST_ID_REUSED. Retrying a different new UUID is not deduplicated by borrower name. The browser retains the key for unchanged details while its dialog remains open; reload loses this client state.

Return idempotence is based on the loan resource itself, not on a global return-request cache. `return_request` records the first accepted return UUID for audit only. Returning an old loan again cannot return a newer loan on the same asset. History sorting uses borrowing time, not latest activity.

## Scope and limits

No authentication, authorization, bookings, deposits, payments, personal notifications, inventory administration, pagination or AWS deployment. Use synthetic names only. H2 is an embedded local demonstration database, not a claim of PostgreSQL compatibility. Schema bootstrap is versionless `CREATE TABLE IF NOT EXISTS`, not a production migration framework. History is unbounded and the catalog is a fixed four-item demo. No load/latency/SLA claims. Due dates are Toronto dates; history timestamps are displayed in the browser's local timezone. Refresh updates current date bounds, but a dialog kept open over midnight can submit a date the server correctly rejects. Public hosting requires a separate security and operations design.

## Project scope

This is an AI-assisted portfolio project for local use with sample data.
