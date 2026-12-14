-- OAuth authorization state is short-lived; discard pre-upgrade requests that cannot
-- contain the client redirect or completion-code data expected by the current flow.
DELETE FROM connections.oauth_authorization_states;

ALTER TABLE connections.oauth_authorization_states
    ADD COLUMN client_redirect_uri text NOT NULL,
    ADD COLUMN completion_code_hash text UNIQUE,
    ADD COLUMN provider_code bytea;
