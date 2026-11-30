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
| Security | Roles, TLS | No users | Roles, TLS |
| Spike (unique key and duplicate) | Passed, 1 s to start | Passed, no setup | Passed, 1 s to start |
| Team knowledge | High | Medium | Low |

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
- SQLite does not fit several server instances.
- MongoDB has no foreign key. Its transactions need a replica set.
