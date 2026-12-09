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
