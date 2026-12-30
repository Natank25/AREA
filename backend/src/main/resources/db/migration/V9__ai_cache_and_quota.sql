-- The cache and the daily quota of the AI Reactions (AI-NODE criteria 4 and 5).
-- The ai module gets its own schema and group role, like the modules of V2 (D2).

DO $$
BEGIN
    CREATE SCHEMA IF NOT EXISTS ai;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'ai_rw') THEN
        CREATE ROLE ai_rw NOLOGIN;
    END IF;
    GRANT USAGE ON SCHEMA ai TO ai_rw;
    ALTER DEFAULT PRIVILEGES IN SCHEMA ai
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ai_rw;
    GRANT ai_rw TO area_app;
END
$$;

-- One answer of the AI service for one user. The key is a SHA-256 hash of the provider identity,
-- the use case, the declared keys and the text: the text itself is not stored.
-- The cache belongs to the user, so deleting the user deletes it.
CREATE TABLE ai.cache (
    user_id    uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    key        char(64)    NOT NULL,
    outputs    jsonb       NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, key)
);
CREATE INDEX cache_created_at_idx ON ai.cache (created_at);

-- The calls to the AI service of one user on one day (UTC). An answer from the cache is not a call.
CREATE TABLE ai.daily_calls (
    user_id uuid    NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    day     date    NOT NULL,
    calls   integer NOT NULL CHECK (calls > 0),
    PRIMARY KEY (user_id, day)
);
