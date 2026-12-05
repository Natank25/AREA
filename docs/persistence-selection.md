# Persistence selection

Choice: **PostgreSQL**.

## What Area stores

Users, workflows (a graph of nodes), events already seen, and run records.
Several server instances can run at the same time.

## Comparison

| Criterion | PostgreSQL | SQLite | MongoDB |
| --- | --- | --- | --- |
| Data model | Relational and `jsonb` | Relational | Documents |
| Foreign keys | Yes | Yes (off by default) | No |
| Unique key (one event, one run) | Yes | Yes | Yes (needs an index) |
| Transactions | Yes | Yes | Only with a replica set |
| Several server instances | Yes | No (one file, one writer) | Yes |
| Security controls | Roles, privileges, TLS | OS file permissions, no users or network TLS | Users, roles, TLS |
| Spike (unique key and duplicate) | Passed, 1 s to start | Passed, no setup | Passed, 1 s to start |
| Team knowledge | High | Medium | Low |

## Decision matrix

Scores from 1 (worst) to 5 (best). Weights add up to 100.

| Criterion | Weight | PostgreSQL | SQLite | MongoDB |
| --- | --- | --- | --- | --- |
| One event handled once (unique key) | 20 | 5 | 5 | 5 |
| Data integrity (foreign keys, checks) | 20 | 5 | 4 | 2 |
| Several server instances | 20 | 5 | 2 | 5 |
| Transactions | 15 | 5 | 5 | 3 |
| Security controls | 15 | 5 | 2 | 4 |
| Setup with Docker Compose | 5 | 4 | 5 | 3 |
| Team knowledge | 5 | 5 | 3 | 2 |
| **Weighted score (out of 5)** | **100** | **4.95** | **3.65** | **3.70** |

Weighted score = sum of (weight x score) / 100. PostgreSQL:
(20x5 + 20x5 + 20x5 + 15x5 + 15x5 + 5x4 + 5x5) / 100 = 4.95.

The spike tested the unique key only. The other scores come from the documentation of each database.

## SQL or NoSQL

- An SQL database keeps data in tables with a defined schema. It links the tables and enforces the links.
- NoSQL is a family of databases: documents, key and value, columns, graphs. The schema is flexible.
- Choose SQL when the records are linked and rules must always hold.
- Choose NoSQL when the records are independent, their shape changes often, or the load needs many servers.
- Area has linked records (user, workflow, run) and strict rules (one event, one run). Its load is small.
- PostgreSQL also gives flexibility where we need it: `jsonb` holds the config of each node type.

## Spike

The same test ran on each database, with its own command line tool.
PostgreSQL 16 and MongoDB 7 ran in Docker. SQLite ran from the system package.

1. Start the database.
2. Create a table (or collection) with a unique key on `(user, event)`.
3. Insert one event and read it back.
4. Insert the same event again. The database must refuse it.

This test checks the rule "one event, one run" that the hooks need. Notes: `spikes/persistence/<database>/SPIKE.md`.

## Reasons

- Our data is relational. The database can refuse a node that has no workflow.
- A unique key on `(user_id, source, event_id)` gives the rule "one event, one run".
- PostgreSQL's roles, privileges, and TLS make it possible to give each server a restricted account and protect database connections.
- SQLite does not fit several server instances.
- MongoDB has no foreign key. Its transactions need a replica set.
- Java Spring Boot can use PostgreSQL through its JDBC driver and Spring Data JPA. The spike did not test this.

## Security notes

PostgreSQL is selected because its server model and
fine-grained privileges fit multiple application instances; production must use a
dedicated least-privilege role, protected credentials, restricted network access, and
TLS where connections cross a trusted host boundary. SQLite can be secure for a
single-process deployment when the database file is properly protected, but offers no
database users or network TLS. MongoDB also offers roles and TLS, but these must be
configured, and the spike's local unauthenticated setup is not production-ready.
