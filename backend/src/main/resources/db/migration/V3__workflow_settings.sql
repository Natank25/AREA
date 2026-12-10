-- Per-workflow execution settings (intervals and limits), saved with each version so a running
-- execution keeps the settings it started with. A missing key uses the server default (area.workflow.*).
ALTER TABLE workflow.workflow_versions
    ADD COLUMN settings jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(settings) = 'object');
