-- Execution settings of each workflow version. A version saved without a value gets the default
-- below, so the defaults live in one place and every client reads complete settings. They are saved
-- with the version, so a running execution keeps the settings it started with.
ALTER TABLE workflow.workflow_versions
    ADD COLUMN step_timeout      interval NOT NULL DEFAULT interval '30 seconds'
        CHECK (step_timeout > interval '0'),
    ADD COLUMN lease             interval NOT NULL DEFAULT interval '2 minutes'
        CHECK (lease > interval '0'),
    ADD COLUMN retry_backoff     interval NOT NULL DEFAULT interval '30 seconds'
        CHECK (retry_backoff > interval '0'),
    ADD COLUMN max_attempts      integer  NOT NULL DEFAULT 3
        CHECK (max_attempts >= 1),
    ADD COLUMN schedule_interval interval NOT NULL DEFAULT interval '1 hour'
        CHECK (schedule_interval > interval '0');
