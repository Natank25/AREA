# SQLite

Time to do it from scratch (estimate): about 5 minutes.

-> At the end of the spike the target was met with one command: create a table with a unique key, insert, read, and get an error on the duplicate.
-> Nothing took time: there is no server to install or start.
-> Nothing blocking. The error message is clear (`UNIQUE constraint failed`).

## Security

SQLite has no database users or network-level TLS. Access is controlled by the
operating-system permissions on the database file, and encryption requires an additional solution.
This keeps a single-process/local deployment simple, but is a weaker fit than a
server-managed database when several server instances need controlled shared access.

## Sources

- SQLite, CREATE TABLE: https://www.sqlite.org/lang_createtable.html
- SQLite command line shell: https://www.sqlite.org/cli.html
