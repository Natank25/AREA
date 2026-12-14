-- Notifications created by the area.notify reaction and read by the user (#94).
-- The notification module gets its own schema and group role, like the modules of V2 (D2).

DO $$
BEGIN
    CREATE SCHEMA IF NOT EXISTS notification;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'notification_rw') THEN
        CREATE ROLE notification_rw NOLOGIN;
    END IF;
    GRANT USAGE ON SCHEMA notification TO notification_rw;
    ALTER DEFAULT PRIVILEGES IN SCHEMA notification
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO notification_rw;
    GRANT notification_rw TO area_app;
END
$$;

-- execution_id and node_key identify the step that created the notification. They are unique
-- together, so a step that is run again (retry, crash recovery) finds its notification instead of
-- creating a second one. Deleting the execution keeps the notification without its link.
CREATE TABLE notification.notifications (
    id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    execution_id uuid        REFERENCES execution.executions (id) ON DELETE SET NULL,
    node_key     text,
    title        text        NOT NULL CHECK (length(title) BETWEEN 1 AND 200),
    body         text        CHECK (length(body) <= 4000),
    created_at   timestamptz NOT NULL DEFAULT now(),
    read_at      timestamptz,
    UNIQUE (execution_id, node_key)
);
CREATE INDEX notifications_user_id_created_at_idx ON notification.notifications (user_id, created_at DESC);
CREATE INDEX notifications_unread_idx ON notification.notifications (user_id) WHERE read_at IS NULL;
