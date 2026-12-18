# AREA API routes

This document lists the HTTP routes the AREA API offers to the web and mobile
clients. The generated OpenAPI description, at `/api/v1/openapi` (also served at
`/api/openapi.json`), is the reference for request and response details, and
Swagger UI at `/api/docs` lets you try the routes.

All application routes use the `/api/v1` prefix.

Local registration accepts a JSON `username` and `password`, and activates the
account immediately, so the confirmation route is not required by the current
registration flow. Login returns a Bearer access token that expires after 30
days. Send it as `Authorization: Bearer <token>` on every authenticated route.
Every route requires the token unless it is marked Public or Provider callback
below; this includes unknown paths, which return `401` until the request is
signed in and `404` after. A missing, invalid, expired or revoked token gets
`401`, and a disabled account gets `403`. Administration routes also require an
administrator account.

OIDC sign-in runs in a browser: the client opens
`/auth/oidc/{provider}/login?redirectUri=<client-uri>`, and the callback sends
the user back to `redirectUri` with a one-time `code` or an `error`
(`access_denied`, `account_disabled`). The client then posts the code to
`/auth/oidc/exchange` to get the access token, so the token never appears in a
URL. A code expires after 60 seconds and can be used once. `redirectUri` must
exactly match one of the server's configured client redirect URIs, such as the
web app's page or the mobile app's `area://` link.

## Errors

Errors use RFC 9457 problem details (`application/problem+json`) with `type`,
`title`, `status` and `detail`. A rejected request body (`400`) also lists each
invalid field in `errors`, as `{"field": "...", "message": "..."}`. Unexpected
failures return `500` without internal details.

## System and catalogue

| Method | Route | Purpose | Access |
|---|---|---|---|
| `GET` | `/ping` | Check that the API is reachable. | Public |
| `GET` | `/openapi` | Read the API description and available operations. | Public |
| `GET` | `/oidc/providers` | List available OIDC providers. | Public |
| `GET` | `/catalog` | List available services, actions, reactions and their parameters. | Public |
| `GET` | `/health` | Check whether the API is healthy without exposing secrets. | Public |

Each capability in the catalog also includes `category`, `type` and `tags` for
filtering and sorting. `category` is the service key (for example, `deezer`);
`type` is `action`, `reaction`, `condition` or `loop` and `tags` is a list of
search labels such as `music`. A trigger might therefore be described as
`{"category":"deezer","type":"action","tags":["music"]}`.

## Accounts and authentication

| Method | Route | Purpose | Access |
|---|---|---|---|
| `POST` | `/auth/register` | Create and immediately activate an account with a username and password. | Public |
| `POST` | `/auth/login` | Sign in with a username and password. | Public |
| `POST` | `/auth/logout` | Sign out or revoke the current session/token. | Authenticated |
| `GET` | `/auth/oidc/{provider}/login` | Start sign-in with an OIDC provider, in a browser. | Public |
| `GET` | `/auth/oidc/{provider}/callback` | Complete the OIDC sign-in flow and send the user back to the client with a one-time code. | Provider callback |
| `POST` | `/auth/oidc/exchange` | Exchange the one-time code for a Bearer access token. | Public |
| `GET` | `/me` | Get the current user's basic account information. | Authenticated |

## Service connections

Users need to connect services before workflows can use them. For OAuth
connections, the client calls `/connections/{service}/authorize?redirectUri=<client-uri>`
with its Bearer token and opens the returned `authorizationUrl` in a browser.
After the provider, the callback sends the user back to `redirectUri` with
`service` and either a one-time `code` or an `error` code (`access_denied`,
`invalid_request`). The client then posts that code with its Bearer token to
`/connections/{service}/exchange` within 60 seconds to attach the service.
Only the account that started the authorization can complete it, so a user who
opens someone else's authorization URL cannot connect their account to it.
`GET /connections` returns only the authenticated user's connections, including
their service key, status, granted scopes and expiry. Stored credentials are
never included in the response. Authorize/callback routes use separately
configured provider endpoints, one-time OAuth state, and PKCE. Provider tokens
are encrypted at rest using the configured connections encryption key.
The callback URI must be registered with the provider and exactly match the
configured HTTPS `redirect-uri`.
`DELETE /connections/{service}` removes only the authenticated user's matching
connection, including its stored credentials, and is safe to repeat.

| Method | Route | Purpose | Access |
|---|---|---|---|
| `GET` | `/connections` | List the current user's connected services and status. | Authenticated |
| `GET` | `/connections/{service}/authorize` | Get the provider URL to authorize a service such as Google. | Authenticated |
| `GET` | `/connections/{service}/callback` | Receive the provider's authorization and send the user back to the client with a one-time code. | Provider callback |
| `POST` | `/connections/{service}/exchange` | Exchange the one-time code to connect the service to the current user. | Authenticated |
| `DELETE` | `/connections/{service}` | Disconnect a service and remove its stored credentials. | Authenticated |

## Workflows

The web client creates and edits workflows. The mobile client only lists them
and changes their enabled state.

| Method | Route | Purpose | Client |
|---|---|---|---|
| `GET` | `/workflows` | List the current user's workflows. | Web, mobile |
| `POST` | `/workflows` | Create a workflow. | Web |
| `GET` | `/workflows/{workflowId}` | Read a workflow and its current definition. | Web |
| `PUT` | `/workflows/{workflowId}` | Update a workflow. The server validates its structure, node types, parameters and references. | Web |
| `DELETE` | `/workflows/{workflowId}` | Delete a workflow. | Web |
| `POST` | `/workflows/{workflowId}/enable` | Enable a workflow. | Web, mobile |
| `POST` | `/workflows/{workflowId}/disable` | Disable a workflow. | Web, mobile |
| `POST` | `/workflows/validate` | Validate a draft without saving it. | Web |
| `POST` | `/workflows/{workflowId}/run` | Start a workflow whose action is manual. | Web |

## Execution history

| Method | Route | Purpose | Client |
|---|---|---|---|
| `GET` | `/workflows/{workflowId}/executions` | List runs for a workflow. | Web, mobile |
| `GET` | `/executions/{executionId}` | Read a run, its status, results and errors. | Web, mobile |

## Notifications

The `area.notify` reaction sends a notification to the owner of the workflow.
The list is newest first and paginated with `page` (from `0`) and `size` (`1` to
`100`, default `20`); `unread=true` keeps only the unread ones. An invalid `page`
or `size` returns `400`. Another user's notification returns `404`, like a
missing one. Clients poll `/notifications/unread-count` until live delivery
exists.

| Method | Route | Purpose | Client |
|---|---|---|---|
| `GET` | `/notifications` | List the current user's notifications. | Web, mobile |
| `GET` | `/notifications/unread-count` | Count the current user's unread notifications. | Web, mobile |
| `POST` | `/notifications/{notificationId}/read` | Mark a notification as read; one already read is left unchanged. | Web, mobile |
| `POST` | `/notifications/read-all` | Mark every unread notification as read. | Web, mobile |
| `DELETE` | `/notifications/{notificationId}` | Delete a notification. | Web, mobile |

## Administration

These routes require an administrator account.

| Method | Route | Purpose |
|---|---|---|
| `GET` | `/admin/users` | Find and inspect users without revealing their credentials or service tokens. |
| `PATCH` | `/admin/users/{userId}` | Disable or re-enable a user. |
| `GET` | `/admin/services` | Inspect the status of configured services. |
| `PATCH` | `/admin/services/{serviceId}` | Disable or re-enable a service. |
| `GET` | `/admin/audit-events` | Inspect audited administrative changes. |
