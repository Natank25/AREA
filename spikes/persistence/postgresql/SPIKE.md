# PostgreSQL

-> At the end of the spike the server was running and the target was met: create a table with a unique key, insert, read, and get an error on the duplicate.
-> The setup took the most time: one `docker run`, then the server was ready in about 1 second (image already on the machine).
-> Nothing blocking. The error message is clear (`duplicate key value violates unique constraint`).
