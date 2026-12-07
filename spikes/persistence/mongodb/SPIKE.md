# MongoDB

Time to do it from scratch (estimate): about 10 minutes.

-> At the end of the spike the target was met: unique index, insert, read, and an error on the duplicate (`E11000 duplicate key error`).
-> The unique key does not exist by default: it needs an explicit `createIndex` first. The server was ready in about 1 second.
-> Nothing blocking for this target. Transactions need a replica set (read in the documentation, not tried).

## Security

MongoDB supports database users, roles, and TLS. Production should enable them,
restrict network access, and give the application only the permissions it needs.
The unique index is a useful integrity guarantee, not an access-control measure.
MongoDB remains a viable option where its document model is useful.

## Sources

- MongoDB, unique indexes: https://www.mongodb.com/docs/manual/core/index-unique/
- Docker official image: https://hub.docker.com/_/mongo
