# AREA API routes

This document proposes the main HTTP routes needed by the AREA web and mobile
clients. The paths are a starting point for the API contract.

All application routes use the `/api/v1`.
Authenticated routes require a signed-in user.

Local registration accepts a JSON `username` and `password`, and activates the
account immediately, so the confirmation route is not required by the current
registration flow. Login returns a Bearer access token, send it in the
`Authorization` header to logout. Access tokens expire after 30 days.

## System and catalogue

| Method | Route | Purpose | Access |
|---|---|---|---|
| `GET` | `/openapi` | Read the API description and available operations. | Public |
| `GET` | `/oidc/providers` | List available OIDC providers. | Public |
| `GET` | `/catalog` | List available services, triggers, reactions and their parameters. | Public |
| `GET` | `/health` | Check whether the API is healthy without exposing secrets. | Public |

## Accounts and authentication

| Method | Route | Purpose | Access |
|---|---|---|---|
| `POST` | `/auth/register` | Create and immediately activate an account with a username and password. | Public |
| `POST` | `/auth/login` | Sign in with a username and password. | Public |
| `POST` | `/auth/logout` | Sign out or revoke the current session/token. | Authenticated |
| `GET` | `/auth/oidc/{provider}/login` | Start sign-in with an OIDC provider. | Public |
| `GET` | `/auth/oidc/{provider}/callback` | Complete the OIDC sign-in flow. | Provider callback |
| `GET` | `/me` | Get the current user's basic account information. | Authenticated |

## Service connections

Users need to connect services before workflows can use them. For OAuth
connections, the authorize and callback routes redirect through the provider.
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
| `GET` | `/connections/{service}/authorize` | Start authorization for a service such as Google. | Authenticated |
| `GET` | `/connections/{service}/callback` | Complete the service authorization flow. | Provider callback |
| `DELETE` | `/connections/{service}` | Disconnect a service and remove its stored credentials. | Authenticated |

## Workflows

The web client creates and edits workflows. The mobile client only lists them
and changes their enabled state.

`POST /workflows` requires an authenticated request with a JSON body containing
`name` and `nodes`. Each node has a unique `key`, a lowercase `kind`
(`trigger`, `reaction` or `condition`), a `typeKey`, an optional `config`
object, and the successor field(s) appropriate to its kind (`nextNodeKey` for
triggers and reactions; `trueNodeKey` and `falseNodeKey` for conditions).
Creation saves version 1 atomically with the workflow. The definition must have
one trigger, at least one reaction, at most one condition, no unreachable nodes,
and no merging branches. Empty condition branches are valid.
`GET /workflows` lists only the authenticated user's workflows, most recently
updated first. `GET /workflows/{workflowId}` returns the workflow and its current
definition; workflows owned by another user are reported as not found.
`PUT /workflows/{workflowId}` replaces the full definition and creates a new
immutable version, leaving existing executions on their original version.
`DELETE /workflows/{workflowId}` deletes the workflow and its dependent data.
All four routes require authentication.

`POST /workflows/{workflowId}/enable` activates the workflow and its trigger
subscription; `POST /workflows/{workflowId}/disable` pauses it. Currently,
manual (`area.manual`) and implemented scheduled triggers can be enabled;
disabled or unavailable services prevent activation. `POST /workflows/validate`
accepts a `nodes` array and returns `valid` with any graph-structure errors
without saving anything. `POST /workflows/{workflowId}/trigger` accepts an
optional JSON object as the manual trigger payload and returns `202` with the
queued `executionId`; the workflow must be enabled and use `area.manual`.

| Method | Route | Purpose | Client |
|---|---|---|---|
| `GET` | `/workflows` | List the current user's workflows. | Web, mobile |
| `POST` | `/workflows` | Create a workflow. | Web |
| `GET` | `/workflows/{workflowId}` | Read a workflow and its current definition. | Web |
| `PUT` | `/workflows/{workflowId}` | Update a workflow, the server validates its structure. | Web |
| `DELETE` | `/workflows/{workflowId}` | Delete a workflow. | Web |
| `POST` | `/workflows/{workflowId}/enable` | Enable a workflow. | Web, mobile |
| `POST` | `/workflows/{workflowId}/disable` | Disable a workflow. | Web, mobile |
| `POST` | `/workflows/validate` | Validate a draft without saving it. | Web |
| `POST` | `/workflows/{workflowId}/trigger` | Start a manual-trigger workflow. | Web |

## Execution history

Both routes require authentication and return data only for workflows owned by
the current account; missing and other users' resources are reported as not
found. `GET /workflows/{workflowId}/executions` returns summaries newest first.
`GET /executions/{executionId}` returns the run summary and recorded steps,
including attempt status, input, output, condition result, and errors. Neither
response is cached.

| Method | Route | Purpose | Client |
|---|---|---|---|
| `GET` | `/workflows/{workflowId}/executions` | List runs for a workflow. | Web, mobile |
| `GET` | `/executions/{executionId}` | Read a run, its status, results and errors. | Web, mobile |

## Administration

All administration routes require an active session belonging to an administrator.
User and service state changes accept `{"disabled": true}` or
`{"disabled": false}`. Changes are recorded in the append-only audit log; a
repeated request that does not change state does not create another audit event.
User and service responses contain only account/service metadata and never
credentials, access tokens or password hashes. Audit events are returned newest
first and paginated with `page` (default `0`) and `size` (default `50`, maximum
`100`).

| Method | Route | Purpose |
|---|---|---|
| `GET` | `/admin/users` | Find and inspect users without revealing their credentials or service tokens. |
| `PATCH` | `/admin/users/{userId}` | Disable or re-enable a user. |
| `GET` | `/admin/services` | Inspect the status of configured services. |
| `PATCH` | `/admin/services/{serviceId}` | Disable or re-enable a service. |
| `GET` | `/admin/audit-events` | Inspect audited administrative changes. |
