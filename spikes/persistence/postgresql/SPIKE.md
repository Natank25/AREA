# PostgreSQL

Time to do it from scratch (estimate): about 10 minutes.

-> At the end of the spike the server was running and the target was met: create a table with a unique key, insert, read, and get an error on the duplicate.
-> The setup took the most time: one `docker run`, then the server was ready in about 1 second (image already on the machine).
-> Nothing blocking. The error message is clear (`duplicate key value violates unique constraint`).

## Security

PostgreSQL supports roles, privileges, and TLS, so a deployed application can
use a dedicated least-privilege account and encrypted connections. Constraints
such as the tested unique key (and foreign keys for the real schema) also enforce
data integrity independently of the application. These capabilities fit a shared
database used by multiple server instances.

## Sources

- PostgreSQL 16, constraints: https://www.postgresql.org/docs/16/ddl-constraints.html
- Docker official image: https://hub.docker.com/_/postgres
