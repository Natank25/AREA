# MongoDB

-> At the end of the spike the target was met: unique index, insert, read, and an error on the duplicate (`E11000 duplicate key error`).
-> The unique key does not exist by default: it needs an explicit `createIndex` first. The server was ready in about 1 second.
-> Nothing blocking for this target. Transactions need a replica set (read in the documentation, not tried).
