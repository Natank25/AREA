-- One-time codes returned to the client after an OIDC sign-in and exchanged for a
-- session, so the access token never appears in a redirect URL. Only hashes are stored.
CREATE TABLE auth.oidc_login_codes (
    code_hash  text        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES auth.users (id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX oidc_login_codes_expires_at_idx
    ON auth.oidc_login_codes (expires_at);
