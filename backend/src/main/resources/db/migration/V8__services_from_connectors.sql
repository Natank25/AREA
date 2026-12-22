-- Whether a service uses OAuth is declared by its connector (ConnectorService.oauth()), and the API adds the row of
-- each connector at startup.
ALTER TABLE catalog.services DROP COLUMN requires_oauth;
