# Test report

All runs were made on **one machine** (Windows 11, Docker Desktop, 2026-12-14) with the stack from `docker-compose.yml`. The AI assistant mentioned in the README ran these commands on my machine; the numbers are copied from the actual output.

After every scenario, `tools/sql/verify.sql` returned **0 rows** for all four integrity checks:

- no two consecutive versions of a product with the same content;
- no gaps in the version numbers;
- `observed_at` never goes backwards;
- `product_current` always matches the latest change.

## 1. Automated tests

| Module | Tests | Result |
|---|---|---|
| cdms-service | 34 (unit plus Testcontainers PostgreSQL 16) | ✅ all pass |
| vietful-emulator | 3 | ✅ all pass |
| callback-client | 2 | ✅ all pass |

## 2. Pull: first run and incremental runs

Setup: `SEEDER_COUNT=20000` and `PULL_PAGE_SIZE=100`. The simulator changes 5 products and creates 1 every 2 to 5 seconds.

| Run | Pages | Created | Updated | Duplicates | Time |
|---|---|---|---|---|---|
| First run | 201 | 20 052 | 0 | 0 | 47.0 s |
| Next runs (examples) | 201 | 22, 21 | 99, 92 | 19 953, 19 982 | 33.5 s, 34.2 s |

Only real changes are stored; the other ~20 000 products are recognised as duplicates.

## 3. CDMS killed in the middle of a pull

Steps: start the stack, wait until the checkpoint passed page 80, then `docker kill cdms-cdms-service-1` (SIGKILL).

| | Value |
|---|---|
| Checkpoint right after the kill | `next_page_index = 83`, run marked as in progress |
| Products stored | **8 300** = 83 pages × 100, so no partial page |
| Log after `docker compose start cdms-service` | `Resuming interrupted pull from page 83` |
| Resumed run | 118 pages from page 83, `created=11711`, `duplicates=0` |
| Total | 8 300 + 11 711 = 20 011 products, each stored exactly once |

## 4. Webhooks from the callback client

224 events were sent (24 of them re-sends of earlier events) with concurrency 8. Result: `ACCEPTED=200, DUPLICATE=24`. Every re-send was recognised, and nothing was stored twice.

## 5. Spike test (`tools/k6/spike.js`)

The load ramps from 5 to 200 virtual users in 10 s, holds 200 VUs for 30 s, then drops back to 5. Each event has 5 products, and 10% of requests re-send an earlier event.

| Metric | Value |
|---|---|
| Requests | 110 120 (1 223 req/s) |
| Failed requests | **0.00 %** |
| Latency | avg 74.6 ms, median 52.1 ms, p95 **227.6 ms**, max 929 ms |
| Processed / recognised duplicates | 99 240 / 10 880 |
| Thresholds (`failed < 1%`, `p95 < 2 s`) | ✅ both met |

## 6. Concurrent mechanisms (`tools/k6/concurrent.js`)

50 VUs sent webhooks for 60 s while 2 VUs kept triggering pulls, and the scheduled pull job was also running.

| Metric | Value |
|---|---|
| Requests | 94 007 (1 496 req/s), checks 100 % passed |
| Webhook latency | p95 61.9 ms |
| Pull runs completed during the test | 6, each with about 20 000 duplicates and 9 to 12 updates |
| Deadlocks or errors in the CDMS log | 0 |

## 7. Vietful down

`docker compose stop vietful-emulator`, then `POST /api/v1/pull/trigger`:

- The trigger answered `503 VIETFUL_UNAVAILABLE` ("connect timed out") after the retries. CDMS did not hang.
- After `docker compose start vietful-emulator`, the next scheduled run completed normally: `41 page(s) from page 0, created=2 updated=12`.

## 8. Database down while webhooks are delivered

The callback client sent 22 000 events (concurrency 4). After a few seconds PostgreSQL was stopped for 8 s, then started again.

| | First attempt | After the fix |
|---|---|---|
| Status seen by the client during the outage | `500` | `503` |
| Final outcome | 19 996 accepted, 2 014 duplicates, 0 failed | 19 996 accepted, 2 044 duplicates, 0 failed |
| Pull job log | generic "Pull aborted" | "Pull aborted by a database error, will resume from checkpoint" |

- **Fix:** the first attempt returned 500 because Spring's `TransactionException` (for example "JDBC rollback failed") is not a `DataAccessException`. Both are now mapped to 503, and the pull job handles both as database errors.
- **No event was lost or stored twice.** More duplicates were reported than deliberate re-sends. Those are events that CDMS stored while the client did not get the answer; the client retried, and CDMS recognised them.
- Only a handful of requests failed during the 8 s outage, because HikariCP waits up to 30 s for a connection before giving up.
