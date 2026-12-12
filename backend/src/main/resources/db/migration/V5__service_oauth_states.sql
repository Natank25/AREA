CREATE TABLE connections.oauth_authorization_states (
    state_hash          text        PRIMARY KEY,
    user_id             uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    service_key         text        NOT NULL REFERENCES catalog.services (key),
    code_verifier       bytea       NOT NULL,
    expires_at          timestamptz NOT NULL,
    client_redirect_uri text        NOT NULL,
    created_at          timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX oauth_authorization_states_expires_at_idx
    ON connections.oauth_authorization_states (expires_at);
