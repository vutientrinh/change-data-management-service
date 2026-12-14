# Change Data Management Service (CDMS)

A prototype service that captures **only new data** about inventory products. Data arrives in two ways:

1. A scheduled pull from an emulated Vietful Inventory Service.
2. Webhook callbacks pushed by an emulated client.

Every real change is stored exactly once. Duplicates and stale data are dropped, and the service survives restarts and crashes of CDMS, of Vietful and of the database.

> ## ⚠️ Disclosure: use of AI
>
> This repository was built **with substantial help from an AI coding assistant (Claude, by Anthropic)**. I am disclosing this openly because the job test asks for work without AI.
>
> | Part | Who did it |
> |---|---|
> | Module split (emulator / CDMS / callback client), initial class and table layout | Me |
> | First ideas: content hashing, per-product advisory locks, `processed_requests` table, `pull_checkpoint` table and pull configuration | Me |
> | Almost all implementation code in the three modules, the SQL migrations in their final form | AI, reviewed and run by me |
> | Tests (JUnit, Testcontainers), Dockerfiles, `docker-compose.yml`, k6 scripts, `tools/sql/verify.sql` | AI |
> | This README and `docs/test-report.md` | AI, based on test runs made on my machine |
> | Design discussions (for example how to detect stale data without a timestamp from Vietful) | Together with the AI |
>
> I can explain and defend every design decision below. I understand the evaluation may treat this submission differently because of it.

---

## Contents

- [Architecture](#architecture)
- [How "exactly once" works](#how-exactly-once-works)
- [Failure handling](#failure-handling)
- [Running it](#running-it)
- [API](#api)
- [Configuration](#configuration)
- [Tests](#tests)
- [Feature status](#feature-status)
- [Open-source libraries](#open-source-libraries)
- [Lessons learned](#lessons-learned)

---

## Architecture

```
                         ┌─────────────────────────────── single machine (docker compose) ─┐
                         │                                                                  │
  ┌──────────────────┐   │  POST /api/v1/webhooks/products     ┌─────────────────────────┐  │
  │ callback-client  │───┼──── HMAC signed, X-Event-Id ───────▶│                         │  │
  └──────────────────┘   │                                     │      cdms-service       │  │
  ┌──────────────────┐   │                                     │                         │  │
  │ k6 load tests    │───┼────────────────────────────────────▶│  WebhookController      │  │
  └──────────────────┘   │                                     │  PullJob (scheduled)    │  │
                         │  GET /api/v1/Products?PageIndex&..  │        │                │  │
                         │  ┌───────────────────────┐◀─────────┤  PullService            │  │
                         │  │   vietful-emulator    │          │        ▼                │  │
                         │  │ Products API + faker  │          │  IngestService  ◀── one │  │
                         │  │ data + change         │          │  (exactly-once rule)  path │
                         │  │ simulator             │          └───────────┬─────────────┘  │
                         │  └──────────┬────────────┘                      │                │
                         │             ▼                                   ▼                │
                         │   ┌───────────────── PostgreSQL 16 ──────────────────────┐       │
                         │   │ schema vietful: products, product_units, ...         │       │
                         │   │ schema cdms:    product_current, product_changes,    │       │
                         │   │                 processed_requests, pull_checkpoint  │       │
                         │   └──────────────────────────────────────────────────────┘       │
                         └──────────────────────────────────────────────────────────────────┘
```

| Module | Purpose |
|---|---|
| `vietful-emulator` (port 8081) | Emulates the Products API of Vietful. The API shape was taken from the real OpenAPI spec at `https://ext.stg.vnfai.com/swagger/v1/swagger.json`. It seeds products with Datafaker, and a simulator changes or creates products every few seconds. It also has a fault switch (`PUT /emulator/faults`) that returns 503s or slows responses down. |
| `cdms-service` (port 8080) | The change data service: pull job, webhook endpoint, ingest core and change history API. |
| `callback-client` | Command-line app that sends signed webhook events. It deliberately re-sends about 10% of them and retries on 5xx or timeouts. |
| `tools/` | k6 spike and concurrency scripts, and `verify.sql` (integrity checks on the stored data). |

**Excel upload is not implemented** (see [Feature status](#feature-status)).

### Data model (schema `cdms`)

| Table | Content |
|---|---|
| `product_current` | One row per product: latest `version`, `content_hash`, `observed_at` and `payload` (canonical JSON). This is the reference for the next comparison. |
| `product_changes` | Append-only history, one row per real change (`CREATED` or `UPDATED`), with `UNIQUE (product_id, version)`. |
| `processed_requests` | Idempotency keys of webhook events (`webhook:<X-Event-Id>`). |
| `pull_checkpoint` | One row: next page to fetch, start time of the run in progress, and last completed run. |

---

## How "exactly once" works

All sources go through `IngestService.ingest(batch, source)`. For every product, inside one database transaction:

1. Take `pg_advisory_xact_lock(productId)`. This serialises all writers of that product across pull and webhook, and also works for a product that has no row yet (a `SELECT ... FOR UPDATE` would not).
2. Read the current state.
3. Decide:
   - **unknown product**: store version 1 (`CREATED`);
   - **`observedAt` older than the stored one**: *stale*, ignore;
   - **same content hash**: *duplicate*, ignore, but move `observed_at` forward;
   - **otherwise**: store version + 1 (`UPDATED`).

Supporting details:

- **Content hash.** SHA-256 of a canonical JSON of all business fields. Strings are trimmed, blank values count as null, and units and categories are sorted. Formatting or list order therefore never counts as a change. Reverting A → B → A is three real changes, because the comparison is only against the current state.
- **`observedAt`.** Vietful's API has no modification timestamp, so the pull uses the moment the page request was **sent**. A webhook uses the event's `occurredAt`; events more than 5 minutes in the future are rejected, since one bad clock would otherwise make every later pull look stale.
- **Batches.** Products are processed in `productId` order, so concurrent batches take locks in the same order and cannot deadlock. Several states of one product in one batch are applied oldest first, so intermediate changes are kept.
- **Last guard.** `UNIQUE (product_id, version)` rejects a second write of the same version even if the application logic were bypassed.
- **Webhook redeliveries.** The `processed_requests` insert (`ON CONFLICT DO NOTHING`) runs in the **same transaction** as the ingest. A crash before commit leaves no trace, so the redelivery is processed normally. Two concurrent deliveries of one event serialise on the primary key, and the second is reported as a duplicate.

In short: **at-least-once delivery + idempotent processing = effectively exactly-once storage.**

---

## Failure handling

| Failure | What happens | Shown by |
|---|---|---|
| CDMS killed in the middle of a pull | The page being processed is rolled back. The checkpoint (committed in the same transaction as each page) says where to resume. Reprocessing a page is harmless. | `docker kill` test in `docs/test-report.md`, and `PullServiceTest.failedRunResumesFromCheckpointWithoutDuplicates` |
| Vietful down, slow or returning 5xx | Connect/read timeouts and retries with exponential backoff (Spring `RetryTemplate`). After the last retry the run stops and the checkpoint is kept. 4xx answers are not retried. | `VietfulClientTest`; `docker compose stop vietful-emulator` |
| Database down | Webhook answers **503**, so senders retry. The pull job logs and resumes on its next tick. Nothing is half-written, because every decision and write is in one transaction. | `docker compose stop postgres` during 22 000 webhook deliveries: 0 lost, 0 duplicated |
| Webhook delivered twice, or concurrently | Recognised through `processed_requests` and acknowledged with `"duplicate": true`. | `WebhookControllerTest`, callback client, k6 |
| Machine restart | All state (data, idempotency keys, checkpoint) is in PostgreSQL on a named volume. Containers use `restart: unless-stopped`. | |

---

## Running it

Requirements: Docker (Docker Desktop on Windows/macOS). Java 21 is only needed to run the tests outside Docker.

```bash
docker compose up -d --build                         # postgres, vietful-emulator, cdms-service
curl localhost:8080/api/v1/changes/summary            # what has been captured so far
docker compose --profile client run --rm callback-client   # send 200 signed webhook events
```

PostgreSQL is published on port **5433** (`POSTGRES_PORT`), so it does not clash with a local installation on 5432.

Load tests (k6 runs in Docker as well):

```bash
docker run --rm --network cdms_default -v "$PWD/tools/k6:/scripts" \
  -e CDMS_URL=http://cdms-service:8080 grafana/k6 run /scripts/spike.js
docker run --rm --network cdms_default -v "$PWD/tools/k6:/scripts" \
  -e CDMS_URL=http://cdms-service:8080 grafana/k6 run /scripts/concurrent.js
```

Integrity check (every query except the summary must return 0 rows):

```bash
docker compose exec -T postgres psql -U cdms -d cdms -f - < tools/sql/verify.sql
```

Fault injection on the emulator:

```bash
curl -X PUT localhost:8081/emulator/faults -H 'Content-Type: application/json' -d '{"errorRate":0.5,"delayMs":0}'
```

---

## API

### cdms-service (port 8080)

| Method and path | Description |
|---|---|
| `POST /api/v1/webhooks/products` | Headers `X-Event-Id` (idempotency key) and `X-Signature: sha256=<hex HMAC of the raw body>`. Body: `{"occurredAt": "...", "products": [ProductDto, ...]}`. Answers `200 {eventId, duplicate, result}`, `400`, `401` or `503`. |
| `POST /api/v1/pull/trigger` | Runs a pull now. Answers `409` if one is already running. |
| `GET /api/v1/pull/status` | Current checkpoint. |
| `GET /api/v1/changes?productId=&source=&limit=` | Latest stored changes, payload included. |
| `GET /api/v1/changes/summary` | Counts per source and change type. |
| `GET /actuator/health` | Health, including the database. |

### vietful-emulator (port 8081)

| Method and path | Description |
|---|---|
| `GET /api/v1/Products` | `Keyword`, `SKUs`, `PartnerSKUs`, `PageIndex`, `PageSize` (max 500). Ordered by `productId`, like the real API. |
| `GET /api/v1/Products/{partnerSKU}` | Product detail. |
| `POST /api/v1/Products` | Create a batch, with a per-item result. |
| `PUT /api/v1/Products/{id}`, `.../activate`, `.../de-activate` | Updates. |
| `GET/PUT /emulator/faults` | Fault injection (emulator only). |

---

## Configuration

| Variable | Default | Used by |
|---|---|---|
| `CDMS_DB_URL` / `VIETFUL_DB_URL` | local PostgreSQL on 5432 | cdms / emulator |
| `CDMS_VIETFUL_BASE_URL` | `http://localhost:8081` | cdms |
| `PULL_INTERVAL_MS`, `PULL_PAGE_SIZE` | `30000`, `500` (compose: `15000`) | cdms |
| `CDMS_WEBHOOK_SECRET` | `local-dev-secret` | cdms, callback client, k6 |
| `SEEDER_COUNT`, `SIMULATOR_DELAY_MS` | `1000`, `5000` | emulator |
| `CALLBACK_EVENTS`, `CALLBACK_CONCURRENCY`, `CALLBACK_DUPLICATE_RATE` | `200`, `8`, `0.1` | callback client |

---

## Tests

```bash
cd cdms-service && ./mvnw test        # 34 tests, needs Docker (Testcontainers starts PostgreSQL 16)
cd vietful-emulator && ./mvnw test    # 3 tests
cd callback-client && ./mvnw test     # 2 tests
```

| Test class | What it proves |
|---|---|
| `IngestServiceTest` | Create, update, duplicate, stale data, reverts, list order, invalid items; 10 concurrent identical writes produce one change; 10 different concurrent writes give versions 1..10 with no gaps; overlapping batches do not deadlock. |
| `ContentHasherTest` | What counts as a change and what does not. |
| `PullServiceTest` | Full run, no-op run, resume after a failure in the middle without duplicates, empty catalogue, no overlapping runs. |
| `VietfulClientTest` | Retry on 5xx and timeouts, no retry on 4xx, field mapping (`partnerSKU`, `isActive`). |
| `WebhookControllerTest` | Signature check, redelivery, 10 concurrent redeliveries processed once, events dated in the future, malformed body. |

Results of the end-to-end runs (crash and resume, spike, concurrency, database outage) are in **[docs/test-report.md](docs/test-report.md)**.

---

## Feature status

| Requirement | Status |
|---|---|
| Vietful inventory emulator (Products API, faker data, changes over time) | ✅ |
| PostgreSQL | ✅ |
| Pull at scheduled intervals | ✅ |
| Webhook callbacks plus an emulated callback client | ✅ |
| Excel upload through REST | ❌ Not implemented. The plan: hash the file as idempotency key in `processed_requests`, parse it with Apache POI, and send the rows through the same `IngestService`. |
| Exactly-once storage (no old data, no duplicates) | ✅ |
| Survives failures of CDMS, Vietful and the database | ✅ Tested by hand with Docker (see the test report) |
| Containerised deployment on a single machine | ✅ `docker compose` |
| Spike and concurrent tests | ✅ k6 and JUnit concurrency tests |

Known limitations:

- A product deleted in Vietful is not detected: the API has no deletions, and the emulator does not support them.
- Because Vietful has no change timestamps, every pull scans the whole catalogue. That is cheap for tens of thousands of products, but would need a different contract for millions.
- Both schemas share one PostgreSQL instance, so "Vietful database down" and "CDMS database down" cannot be shown separately.
- Webhook authentication is a single shared HMAC secret, with no rotation.
- No authentication on the read and trigger endpoints.

---

## Open-source libraries

| Library | License | Used for |
|---|---|---|
| Spring Boot 4.2 (Web MVC, JDBC, Validation, Actuator, RestClient) | Apache 2.0 | Application framework, HTTP, database access, health checks |
| Spring Framework 7 `core.retry` | Apache 2.0 | Retry with backoff in the Vietful client |
| Spring Data JPA / Hibernate | Apache 2.0 / LGPL 2.1 | Emulator persistence |
| Flyway | Apache 2.0 | Database migrations |
| PostgreSQL JDBC driver | BSD-2 | Database driver |
| Jackson 3 | Apache 2.0 | JSON |
| Datafaker | Apache 2.0 | Fake product data (Java counterpart of Python Faker) |
| JUnit 5, AssertJ | EPL 2.0 / Apache 2.0 | Tests |
| Testcontainers | MIT | Real PostgreSQL in integration tests |
| k6 (Grafana) | AGPL 3.0 (tool only, not linked) | Load tests |
| PostgreSQL 16, Eclipse Temurin, Maven images | various OSS | Docker images |

No third-party source code was copied into the repository.

---

## Lessons learned

- **Read the real API first.** I first assumed Vietful exposes an `updatedAt` filter for incremental pulls. The OpenAPI spec showed it does not, which changed the whole pull design (full scan with content hashing) and made stale-data detection depend on CDMS-side timestamps.
- **The ingest rule matters more than the transport.** Once one idempotent ingest path existed, pull and webhook became thin adapters. Excel would be another one.
- **Put the side effect and its bookkeeping in one transaction.** The checkpoint and the page data, or the idempotency key and the webhook data, must commit together. Otherwise a crash between them creates either gaps or duplicates.
- **Do not hold a database connection while waiting for HTTP.** The pull fetches a page first and only then opens the transaction.
- **Not every database failure is a `DataAccessException`.** The database-outage test returned 500 instead of 503 until `TransactionException` was handled too. This was only found by actually stopping PostgreSQL.
- **Environment surprises:**
  - On Windows the JVM reports the time zone as `Asia/Saigon`, which PostgreSQL 16 rejects at login, so the services pin the JVM to UTC.
  - Killing `java` started through Oracle's `javapath` launcher leaves the real JVM running. Crash tests were therefore done with `docker kill`.
