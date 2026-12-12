CREATE TABLE connections.oauth_authorization_states (
    state_hash           text        PRIMARY KEY,
    user_id              uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    service_key          text        NOT NULL REFERENCES catalog.services (key),
    code_verifier        bytea       NOT NULL,
    expires_at           timestamptz NOT NULL,
    client_redirect_uri  text        NOT NULL,
    -- Set once the provider has called back: the client must exchange the completion code to attach
    -- the connection, which ties it to the account that started the authorization.
    completion_code_hash text        UNIQUE,
    provider_code        bytea,
    created_at           timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX oauth_authorization_states_expires_at_idx
    ON connections.oauth_authorization_states (expires_at);
