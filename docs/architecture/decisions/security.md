# 08. Security and personal data

## Product requirements

- Local authentication with a username and password.
- Authentication through an external identity provider using OIDC.
- Delegated authorization (often OAuth 2.0) for Services that must act after the
  client closes.
- Users can access only their own data.
- Secrets and tokens must not be exposed in responses, repositories or logs.
- Personal data must be inventoried, exportable and deletable within SEC-GDPR.

## Decisions

- **Authentication methods:** users sign in either with a local username and
  password or through an external identity provider using OIDC.
- **OIDC and service authorization are separate:** OIDC establishes who the user
  is, OAuth 2.0 grants AREA access to an external service on the user's behalf.
- **User data isolation:** the server must check ownership and authorization for
  user-specific resources.
- **Secret handling:** passwords, OAuth tokens, client secrets and other
  credentials must not be committed, returned by APIs or written to logs.
- **Database:** PostgreSQL is selected. Its roles and privileges are available
  for restricting service access, production credentials, network access and
  least-privilege roles still need to be configured and verified.
- **Selected work:** SEC-GDPR and SYS-SECRETS are in the selected feature list.
  Their acceptance evidence includes personal-data inventory, export and
  deletion, and demonstrating that secrets do not leak through source, images
  or logs.
- **Evidence:** security claims must be reproducible and supported by observed
  evidence, the protection used, a verification run and known limitations, as
  described in `docs/area-security_evidence.pdf`.

## Implementation principles

- Never log passwords, tokens, client secrets or sensitive content.
- Validate and authorize operations on the server, even when the client hides
  unavailable functions.
- Limit retained data to what the product needs.
- Keep personal-data export and deletion in the authenticated user flow, and
  state what happens to backups and delegated service credentials.
- Treat external data as data, never as executable code or instructions.
- If an HTTP call accepts a user-supplied address, assess and document SSRF risk
  before exposing it.
- Set timeouts and maximum response sizes for external calls.
- Keep security checks in the contribution workflows and require the reviews
  defined by the project branch policy.
