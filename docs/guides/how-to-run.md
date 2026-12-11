# How to run the persistence spikes

Each spike checks one rule: the database must refuse the same event twice.
Run the commands in a terminal. Docker must run.

## PostgreSQL 16

```sh
docker run -d --name spike-pg -p 55432:5432 -e POSTGRES_PASSWORD=spike postgres:16
until PGPASSWORD=spike psql -h localhost -p 55432 -U postgres -c 'select 1' >/dev/null 2>&1; do sleep 1; done
PGPASSWORD=spike psql -h localhost -p 55432 -U postgres \
  -c "CREATE TABLE events(u text, e text, PRIMARY KEY(u,e));" \
  -c "INSERT INTO events VALUES ('u1','issue-42');" \
  -c "SELECT * FROM events;" \
  -c "INSERT INTO events VALUES ('u1','issue-42');"
docker rm -f spike-pg
```

Expected: the last command fails with `duplicate key value violates unique constraint`.

## SQLite

```sh
sqlite3 /tmp/spike.db "CREATE TABLE events(u TEXT, e TEXT, PRIMARY KEY(u,e));
INSERT INTO events VALUES ('u1','issue-42');
SELECT * FROM events;
INSERT INTO events VALUES ('u1','issue-42');"
rm /tmp/spike.db
```

Expected: the last statement fails with `UNIQUE constraint failed`.

## MongoDB 7

```sh
docker run -d --name spike-mongo mongo:7
until docker exec spike-mongo mongosh --quiet --eval 'db.runCommand({ping:1}).ok' 2>/dev/null | grep -q 1; do sleep 1; done
docker exec spike-mongo mongosh --quiet --eval '
db.events.createIndex({u:1,e:1},{unique:true});
db.events.insertOne({u:"u1",e:"issue-42"});
printjson(db.events.find({},{_id:0}).toArray());
try { db.events.insertOne({u:"u1",e:"issue-42"}) } catch(err) { print(err.message) }'
docker rm -f spike-mongo
```

Expected: the last insert fails with `E11000 duplicate key error`.

## Notes

- The `until` line waits until the server is ready. Without it, the first command can fail.
- If the port 55432 is busy, stop the other container first (`docker ps`).
- A container without a volume loses its data when you remove it. This is correct for a spike.
