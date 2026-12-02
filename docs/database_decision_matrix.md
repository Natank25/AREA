# Database Choice: Single PostgreSQL Primary

**Decision:** one PostgreSQL primary, with a separate schema and database role per module.

## Decision matrix

Scores from 1 (worst) to 5 (best). Weights add up to 100 and favor what the subject grades hardest: correctness and reproducible deployment.

| Criterion | Weight | Single primary | Primary + 2 read replicas | DB per service | Multi-primary |
|---|---|---|---|---|---|
| Hook event dedup (no duplicate runs) | 20 | 5 | 4 | 3 | 1 |
| Transactional integrity | 15 | 5 | 4 | 2 | 1 |
| Reproducible Compose setup | 15 | 5 | 2 | 2 | 1 |
| Read-after-write consistency | 10 | 5 | 3 | 3 | 2 |
| Backup, encryption, GDPR effort | 10 | 5 | 4 | 2 | 2 |
| Availability / fault tolerance | 10 | 2 | 4 | 3 | 4 |
| Scalability headroom | 10 | 3 | 4 | 5 | 4 |
| Glue code needed | 5 | 5 | 3 | 2 | 1 |
| OAuth token refresh safety | 5 | 5 | 5 | 5 | 1 |
| **Weighted score (out of 5)** | **100** | **4.50** | **3.60** | **2.85** | **1.80** |

Weighted score = sum of (weight x score) / 100. Single primary: (20x5 + 15x5 + 15x5 + 10x5 + 10x5 + 10x2 + 10x3 + 5x5 + 5x5) / 100 = 4.50.

The single primary loses only on availability and scalability, and still leads by 0.9 points.

## Justification

- **No duplicate events:** with one writer, a unique constraint on `(hook_id, external_event_id)` is a hard guarantee. Replicas need dedup checks routed to the primary, and multi-primary can accept the same event twice.
- **Real transactions:** "record event + create workflow run" is atomic. One database per service would need sagas or eventual consistency.
- **No stale reads:** a saved workflow is immediately visible to clients and workers, which replication lag would break.
- **No OAuth token races:** refresh tokens have a single writer.
- **Lowest operating cost:** one container to run, back up and encrypt, which keeps `docker compose up` simple.
- **Fits the workload:** AREA mostly produces small, periodic writes, so read replicas solve a problem we do not have.
- **Reversible:** schemas and roles keep module boundaries, so one schema can be extracted later if a load test justifies it.

## Accepted trade-off

The database is a single point of failure, mitigated by automated backups, a documented restore procedure and a healthcheck.
