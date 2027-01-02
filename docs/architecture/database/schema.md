# Database schema

One PostgreSQL database (D2). Each module has its own schema and its own group role.
The migrations are in `backend/src/main/resources/db/migration/`. `V2__initial_schema.sql` creates everything below, except the `notification` schema (`V7__notifications.sql`).

## Roles

| Role | Login | Rights |
|---|---|---|
| `POSTGRES_USER` (from `.env`) | Yes | Owns the schemas and tables. Flyway uses it in the `api` process only. |
| `area_app` | Yes | Used by the `api` and `worker` processes. It is a member of every `<schema>_rw` role and is not a superuser. Its password is `AREA_APP_DB_PASSWORD`. |
| `<schema>_rw` | No | `USAGE` on its schema and `SELECT, INSERT, UPDATE, DELETE` on its tables. It has no rights on other schemas. |

Exceptions:
- `workflow_rw` cannot `UPDATE` or `DELETE` versions and nodes. A saved version never changes, and it is deleted only with its workflow.
- `admin_rw` cannot `UPDATE` or `DELETE` audit events.

## Tables

| Schema | Table | Purpose and main rules |
|---|---|---|
| `auth` | `users` | Accounts. `username` is unique, ignoring case. `password_hash` is empty for OIDC-only accounts. |
| | `oidc_identities` | Links an external identity to a user. `UNIQUE(provider, subject)`. |
| | `confirmation_tokens` | Account confirmation. Only the hash of the token is stored. |
| | `sessions` | Sign-in sessions. Only the hash of the token is stored. |
| | `oidc_login_codes` | One-time codes returned to the client after an OIDC sign-in, exchanged for a session within 60 seconds. Only the hash of the code is stored. |
| `catalog` | `services` | Enabled or disabled state of each service (`timer`, `area`, `google`, `deezer`). Triggers and reactions are defined in code. |
| `connections` | `service_connections` | A user's access to a service. Tokens are `bytea`, encrypted by the application. One per user and service. |
| | `oauth_authorization_states` | Pending service authorizations: the hashed one-time state, the encrypted PKCE verifier and the client to send the user back to. Expire after ten minutes. Once the provider calls back, a row also holds the hashed completion code and the encrypted provider code, and expires 60 seconds later. |
| `workflow` | `workflows` | A user's workflow, its enabled flag and its current version. |
| | `workflow_versions` | Saved versions, which never change. An execution keeps the version it started with. Its execution settings are columns with database defaults: `step_timeout` (30 s), `lease` (2 min), `retry_backoff` (30 s), and `max_attempts` (3). A version saved without a value gets the default, so clients always read complete settings. When a scheduled trigger fires is part of its node `config` (for example `timer.every` with `{"every": "PT1H"}`), not a setting. |
| | `nodes` | One row per node of a version. See the rules below. |
| | `templates` | Shareable workflow definitions (ENG-TEMPLATES). |
| `hooks` | `subscriptions` | What a workflow's trigger listens to: `poll`, `webhook`, `schedule` or `manual`. It holds the polling state and the next run time. |
| | `occurrences` | Events received. `UNIQUE(subscription_id, external_event_id)`, so a repeated delivery is rejected (D9). |
| `execution` | `executions` | One run per occurrence (`occurrence_id` is unique). `version` is an optimistic lock, so an update from an older read (a worker that lost its job, or a cancel racing the worker's last write) is refused instead of overwriting (`V4__execution_version.sql`). |
| | `execution_steps` | Result of each node, including the condition result. |
| | `jobs` | Work queue, one job per execution. Claimed with `SKIP LOCKED` and a lease, retried with a backoff (D14). |
| `admin` | `audit_events` | Administrative changes. Rows can only be added. |
| `notification` | `notifications` | Notifications sent to a user by the `area.notify` reaction, with their read time. `UNIQUE(execution_id, node_key)`, so a step that is run again does not notify twice. Deleting the execution sets `execution_id` to `NULL` and keeps the notification. Title: 1 to 200 characters, body: at most 4000. |

## Workflow rules enforced by the database

- Exactly one `trigger` per version. A partial unique index blocks a second trigger, and a constraint trigger checked at commit requires one.
- At most one `condition` per version.
- No limit on the number of reactions.
- Successors (`next_node_key`, `true_node_key`, `false_node_key`) must be nodes of the same version.
- A `NULL` successor ends the path successfully (D8).
- Only a condition has true/false successors.
- `config` must be a JSON object.

The server validator still checks what a constraint cannot express:
- branches do not merge
- there are no cycles
- every node can be reached from the trigger
- key paths such as `{{ trigger.subject }}` refer to declared values

## Personal data (SEC-GDPR)

Deleting a row in `auth.users` deletes all of that user's data: identities, tokens, sessions, connections, workflows, templates, subscriptions, occurrences, executions, jobs and notifications. `admin.audit_events.actor_id` has no foreign key, so the audit history is kept.

## Writing occurrences

Record the occurrence, create its execution and queue its job in one transaction. Insert the occurrence with `ON CONFLICT (subscription_id, external_event_id) DO NOTHING`. If no row is returned, the event was already handled, so create nothing.
