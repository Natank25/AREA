-- Initial AREA schema: one schema and one group role per module (D2).
-- Group roles (<schema>_rw) are NOLOGIN and hold the privileges of their module.
-- The application connects as area_app, which is a member of every group role.

-- =============================================================================
-- Schemas and roles
-- =============================================================================

DO $$
DECLARE
    module text;
BEGIN
    FOREACH module IN ARRAY ARRAY['auth', 'catalog', 'connections', 'workflow', 'hooks', 'execution', 'admin']
    LOOP
        EXECUTE format('CREATE SCHEMA IF NOT EXISTS %I', module);
        IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = module || '_rw') THEN
            EXECUTE format('CREATE ROLE %I NOLOGIN', module || '_rw');
        END IF;
        EXECUTE format('GRANT USAGE ON SCHEMA %I TO %I', module, module || '_rw');
        EXECUTE format(
            'ALTER DEFAULT PRIVILEGES IN SCHEMA %I GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO %I',
            module, module || '_rw');
    END LOOP;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'area_app') THEN
        EXECUTE format('CREATE ROLE area_app LOGIN PASSWORD %L', '${app_password}');
    ELSE
        EXECUTE format('ALTER ROLE area_app LOGIN PASSWORD %L', '${app_password}');
    END IF;

    FOREACH module IN ARRAY ARRAY['auth', 'catalog', 'connections', 'workflow', 'hooks', 'execution', 'admin']
    LOOP
        EXECUTE format('GRANT %I TO area_app', module || '_rw');
    END LOOP;

    EXECUTE format('GRANT CONNECT ON DATABASE %I TO area_app', current_database());
END
$$;

REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO area_app;

-- =============================================================================
-- auth: accounts, external identities, confirmation tokens and sessions
-- =============================================================================

CREATE TABLE auth.users (
    id            uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    username      text        NOT NULL CHECK (username ~ '^[A-Za-z0-9_.-]{3,32}$'),
    email         text        CHECK (length(email) <= 254),
    password_hash text,
    is_admin      boolean     NOT NULL DEFAULT false,
    confirmed_at  timestamptz,
    disabled_at   timestamptz,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX users_username_key ON auth.users (lower(username));
CREATE UNIQUE INDEX users_email_key ON auth.users (lower(email)) WHERE email IS NOT NULL;

CREATE TABLE auth.oidc_identities (
    id         uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    provider   text        NOT NULL,
    subject    text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (provider, subject)
);
CREATE INDEX oidc_identities_user_id_idx ON auth.oidc_identities (user_id);

CREATE TABLE auth.confirmation_tokens (
    id         uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    token_hash text        NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX confirmation_tokens_user_id_idx ON auth.confirmation_tokens (user_id);

CREATE TABLE auth.sessions (
    id         uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    token_hash text        NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX sessions_user_id_idx ON auth.sessions (user_id);

-- =============================================================================
-- catalog: admin-controlled state of the services (capabilities live in code)
-- =============================================================================

CREATE TABLE catalog.services (
    key            text        PRIMARY KEY CHECK (key ~ '^[a-z][a-z0-9_]*$'),
    requires_oauth boolean     NOT NULL,
    disabled_at    timestamptz,
    created_at     timestamptz NOT NULL DEFAULT now()
);

INSERT INTO catalog.services (key, requires_oauth) VALUES
    ('timer', false),
    ('area', false),
    ('google', true);

-- =============================================================================
-- connections: a user's delegated access to a service (tokens encrypted by the app)
-- =============================================================================

CREATE TABLE connections.service_connections (
    id            uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    service_key   text        NOT NULL REFERENCES catalog.services (key),
    access_token  bytea,
    refresh_token bytea,
    scopes        text[]      NOT NULL DEFAULT '{}',
    expires_at    timestamptz,
    status        text        NOT NULL DEFAULT 'active'
                              CHECK (status IN ('active', 'expired', 'revoked', 'error')),
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, service_key)
);
CREATE INDEX service_connections_service_key_idx ON connections.service_connections (service_key);

-- =============================================================================
-- workflow: workflows, immutable versions, their nodes, and shareable templates
-- =============================================================================

CREATE TABLE workflow.workflows (
    id                 uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id           uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    name               text        NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
    enabled            boolean     NOT NULL DEFAULT false,
    current_version_id uuid,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX workflows_owner_id_idx ON workflow.workflows (owner_id);

-- A version is never changed after it is saved: an execution keeps the version it started with.
CREATE TABLE workflow.workflow_versions (
    id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id uuid        NOT NULL REFERENCES workflow.workflows (id) ON DELETE CASCADE,
    version     integer     NOT NULL CHECK (version > 0),
    created_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (workflow_id, version),
    UNIQUE (workflow_id, id)
);

-- The current version must belong to the workflow.
ALTER TABLE workflow.workflows
    ADD CONSTRAINT workflows_current_version_fk
    FOREIGN KEY (id, current_version_id) REFERENCES workflow.workflow_versions (workflow_id, id)
    DEFERRABLE INITIALLY DEFERRED;
CREATE INDEX workflows_current_version_id_idx ON workflow.workflows (current_version_id);

-- One row per node. A NULL successor ends the path successfully (D8).
-- Only a condition has true/false successors; the other nodes use next_node_key.
CREATE TABLE workflow.nodes (
    version_id     uuid  NOT NULL REFERENCES workflow.workflow_versions (id) ON DELETE CASCADE,
    node_key       text  NOT NULL CHECK (node_key ~ '^[A-Za-z][A-Za-z0-9_]{0,63}$'),
    kind           text  NOT NULL CHECK (kind IN ('trigger', 'condition', 'reaction')),
    type_key       text  NOT NULL,
    config         jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(config) = 'object'),
    next_node_key  text,
    true_node_key  text,
    false_node_key text,
    PRIMARY KEY (version_id, node_key),
    FOREIGN KEY (version_id, next_node_key) REFERENCES workflow.nodes (version_id, node_key)
        DEFERRABLE INITIALLY DEFERRED,
    FOREIGN KEY (version_id, true_node_key) REFERENCES workflow.nodes (version_id, node_key)
        DEFERRABLE INITIALLY DEFERRED,
    FOREIGN KEY (version_id, false_node_key) REFERENCES workflow.nodes (version_id, node_key)
        DEFERRABLE INITIALLY DEFERRED,
    CHECK (kind = 'condition' OR (true_node_key IS NULL AND false_node_key IS NULL)),
    CHECK (kind <> 'condition' OR next_node_key IS NULL),
    CHECK (next_node_key <> node_key AND true_node_key <> node_key AND false_node_key <> node_key)
);
CREATE UNIQUE INDEX nodes_one_trigger_per_version ON workflow.nodes (version_id) WHERE kind = 'trigger';
CREATE UNIQUE INDEX nodes_one_condition_per_version ON workflow.nodes (version_id) WHERE kind = 'condition';

-- A version must have a trigger, checked when the transaction that saves it commits.
CREATE FUNCTION workflow.check_version_has_trigger() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM workflow.nodes WHERE version_id = NEW.id AND kind = 'trigger') THEN
        RAISE EXCEPTION 'workflow version % has no trigger node', NEW.id
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NULL;
END
$$;

CREATE CONSTRAINT TRIGGER workflow_versions_have_trigger
    AFTER INSERT ON workflow.workflow_versions
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION workflow.check_version_has_trigger();

-- Versions and nodes are immutable for the application; they go away only with their workflow.
REVOKE UPDATE, DELETE ON workflow.workflow_versions, workflow.nodes FROM workflow_rw;

CREATE TABLE workflow.templates (
    id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    author_id   uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    name        text        NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
    description text        NOT NULL DEFAULT '',
    definition  jsonb       NOT NULL CHECK (jsonb_typeof(definition) = 'object'),
    visibility  text        NOT NULL DEFAULT 'private' CHECK (visibility IN ('private', 'public')),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX templates_author_id_idx ON workflow.templates (author_id);

-- =============================================================================
-- hooks: what each enabled workflow listens to, and the occurrences received
-- =============================================================================

CREATE TABLE hooks.subscriptions (
    id                  uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id         uuid        NOT NULL UNIQUE REFERENCES workflow.workflows (id) ON DELETE CASCADE,
    trigger_type        text        NOT NULL,
    mode                text        NOT NULL CHECK (mode IN ('poll', 'webhook', 'schedule', 'manual')),
    state               jsonb       NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(state) = 'object'),
    next_run_at         timestamptz,
    webhook_secret_hash text,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX subscriptions_next_run_at_idx ON hooks.subscriptions (next_run_at) WHERE mode IN ('poll', 'schedule');

-- One row per event. The unique key makes a repeated delivery a no-op (D9).
CREATE TABLE hooks.occurrences (
    id                uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    subscription_id   uuid        NOT NULL REFERENCES hooks.subscriptions (id) ON DELETE CASCADE,
    external_event_id text        NOT NULL,
    payload           jsonb       NOT NULL DEFAULT '{}',
    received_at       timestamptz NOT NULL DEFAULT now(),
    UNIQUE (subscription_id, external_event_id)
);

-- =============================================================================
-- execution: runs, their steps, and the work queue
-- =============================================================================

CREATE TABLE execution.executions (
    id                  uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    occurrence_id       uuid        NOT NULL UNIQUE REFERENCES hooks.occurrences (id) ON DELETE CASCADE,
    workflow_version_id uuid        NOT NULL REFERENCES workflow.workflow_versions (id) ON DELETE CASCADE,
    status              text        NOT NULL DEFAULT 'queued'
                                    CHECK (status IN ('queued', 'running', 'succeeded', 'failed', 'cancelled')),
    error               text,
    created_at          timestamptz NOT NULL DEFAULT now(),
    started_at          timestamptz,
    finished_at         timestamptz
);
CREATE INDEX executions_workflow_version_id_idx ON execution.executions (workflow_version_id);

CREATE TABLE execution.execution_steps (
    id               uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    execution_id     uuid        NOT NULL REFERENCES execution.executions (id) ON DELETE CASCADE,
    node_key         text        NOT NULL,
    status           text        NOT NULL DEFAULT 'running'
                                 CHECK (status IN ('running', 'succeeded', 'failed', 'skipped')),
    attempt          integer     NOT NULL DEFAULT 1 CHECK (attempt >= 1),
    input            jsonb,
    output           jsonb,
    condition_result boolean,
    error            text,
    started_at       timestamptz NOT NULL DEFAULT now(),
    finished_at      timestamptz,
    UNIQUE (execution_id, node_key, attempt)
);

-- Work queue (decided on 07/12). Locking and retry policy are still open (D14).
CREATE TABLE execution.jobs (
    id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    execution_id uuid        NOT NULL UNIQUE REFERENCES execution.executions (id) ON DELETE CASCADE,
    status       text        NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'running', 'done', 'failed')),
    available_at timestamptz NOT NULL DEFAULT now(),
    locked_by    text,
    locked_until timestamptz,
    attempts     integer     NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX jobs_status_available_at_idx ON execution.jobs (status, available_at);

-- =============================================================================
-- admin: audit of administrative changes (append-only)
-- =============================================================================

-- actor_id has no foreign key: audit rows are kept when the admin account is deleted.
CREATE TABLE admin.audit_events (
    id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id    uuid,
    action      text        NOT NULL,
    target_type text        NOT NULL,
    target_id   text,
    details     jsonb       NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(details) = 'object'),
    created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_events_actor_id_idx ON admin.audit_events (actor_id);
CREATE INDEX audit_events_created_at_idx ON admin.audit_events (created_at);

REVOKE UPDATE, DELETE ON admin.audit_events FROM admin_rw;
