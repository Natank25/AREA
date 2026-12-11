# AREA - Architecture decisions

## Statuses and sources

- **Confirmed**: recorded in the team meeting notes from 1 December.
- **Selected**: recorded in a project decision matrix or selection document.
- **Requirement**: imposed by the AREA brief, not a team technology choice.
- **Open**: no sufficiently supported team decision was found.
- **Proposal**: an option to discuss, not an adopted decision.

## Decision matrices

For scored matrices, options are rated from 1 (worst) to 5 (best). The weighted
score is `sum(weight × score) / sum(weights)`. Scores express the team's
assessment, not measured performance. Keep the criteria and scores from the
project's selection documents.

## Decision register

| ID | Topic | Status | Decision / current state |
|---|---|---|---|
| D1 | Server architecture | Confirmed | One modular monolith/image with API, hook-worker and executor processes |
| D2 | Database | Confirmed | One PostgreSQL primary, module schemas and roles |
| D3 | Server technology | Open | Spikes do not yet establish a final choice |
| D4 | Web client | Selected | React with Vite, React Flow for the builder |
| D5 | Mobile client | Selected | React Native with Expo, Android required, iOS is a bonus |
| D6 | Initial services and components | Confirmed | Timer, AREA and Google, capabilities listed below |
| D7 | Workflow structure | Requirement | One trigger, reactions and at most one condition |
| D8 | Empty workflow branches | Adopted | Empty branches are allowed, a missing successor ends the path successfully |
| D9 | Occurrence deduplication | Requirement / implementation open | Prevent repeat executions, mechanism not decided |
| D10 | Client-server contract | Requirement | OpenAPI description and discoverable catalogue |
| D11 | Additional features | Selected from the catalogue | List recorded in `docs/product/feature-selection.md` |
| D12 | Authentication and service access | Requirement | Local authentication, OIDC and delegated service access |
| D13 | Build and run | Requirement | Reproducible build with Docker Compose |
| D14 | Work queue technology | Implemented (#92), to confirm with the team | PostgreSQL `execution.jobs` table, `SKIP LOCKED` claims, leases, bounded retries |
| D15 | Git branch and review policy | Adopted | Required GitHub Actions workflows must pass, one approval into `dev`, three from `dev` into `main` |
| D16 | Service integration | Proposed | Server-side connectors; hook worker detects events and executor invokes reactions |

## D1. Server architecture

**Status: confirmed**  
**Decision: one modular monolith and image, run as three processes: `api`,
`hook-worker` and `executor`.**

The 1 December meeting notes confirm the modular-monolith architecture. The
[architecture decision matrix](../../technology-choices/architecture-decision-matrix.md) records the
one-codebase, one-image, three-process split. Modules organize server
responsibilities, the hook worker and executor handle background work separately
from client requests.

The module boundaries and API-to-worker communication mechanism are not
confirmed. Do not infer them from an old diagram or prototype.

### Decision matrix

| Criterion | Weight | Plain monolith | Modular monolith + workers | Microservices |
|---|---:|---:|---:|---:|
| Time to MVP (4 weeks) | 20 | 5 | 4 | 2 |
| Reproducible Compose setup | 15 | 5 | 4 | 2 |
| Failure isolation (hook crash vs API) | 15 | 2 | 4 | 5 |
| Parallel work across members | 10 | 3 | 4 | 5 |
| Transactional consistency | 10 | 5 | 5 | 3 |
| Testing and OpenAPI contract tests | 10 | 5 | 5 | 3 |
| Connector extensibility (ENG-EXT) | 10 | 3 | 5 | 4 |
| Independent scaling | 10 | 2 | 4 | 5 |
| **Weighted score (out of 5)** | **100** | **3.85** | **4.30** | **3.45** |

Source: [architecture decision matrix](../../technology-choices/architecture-decision-matrix.md).

## D2. Persistence

**Status: confirmed**  
**Decision: one PostgreSQL primary, with a separate schema and database role per
module, as recorded in the [database decision matrix](../../technology-choices/database-decision-matrix.md).**

The choice of a single PostgreSQL database is recorded in the 1 December meeting
notes and [persistence-selection.md](../../technology-choices/persistence-selection.md). The database
matrix records the module schema/role split. The tables, roles and constraints
are described in [the database schema](../database/schema.md).
Retention rules and production configuration remain to be defined.

### Decision matrix

| Criterion | Weight | Single primary | Primary + 2 read replicas | DB per service | Multi-primary |
|---|---:|---:|---:|---:|---:|
| Hook event dedup (no duplicate runs) | 20 | 5 | 4 | 3 | 1 |
| Transactional integrity | 15 | 5 | 4 | 2 | 1 |
| Reproducible Compose setup | 15 | 5 | 2 | 2 | 1 |
| Read-after-write consistency | 10 | 5 | 3 | 3 | 2 |
| Backup, encryption, GDPR effort | 10 | 5 | 4 | 2 | 2 |
| Availability / fault tolerance | 10 | 2 | 4 | 3 | 4 |
| Scalability headroom | 10 | 3 | 4 | 5 | 4 |
| Glue code needed | 5 | 5 | 3 | 2 | 1 |
| OAuth token refresh safety | 5 | 5 | 5 | 5 | 1 |
| **Weighted score (out of 5)** | **100** | **4.50** | **3.60** | **2.85** | **1.80** |

Source: [database decision matrix](../../technology-choices/database-decision-matrix.md).

## D3. Server technology

**Status: open.**

Prototypes exist for Spring Boot, Go, Rust and Laravel. A prototype demonstrates
an option, it does not establish a team selection. No final decision document
found so far fixes the server language or framework. In particular, Java 25,
Spring Boot 4.x, Spring profiles and the libraries cited in the old `files2`
documents are not confirmed decisions.

### Prototype comparison (not a scored decision matrix)

| Candidate | Evidence currently in the repository | Status |
|---|---|---|
| Spring Boot / Java | Backend spike and a small Spring Boot POC | Prototyped, no final selection recorded |
| Go | Backend spike and a small Go POC | Prototyped, no final selection recorded |
| Rust / Axum | Backend spike | Prototyped, no final selection recorded |
| Laravel / PHP | Backend spike and a Laravel POC | Prototyped, no final selection recorded |

Complete and score a team-owned selection matrix before recording a final backend
choice. The table above deliberately does not imply that the candidates received
equivalent testing.

## D4. Web client

**Status: selected in `docs/technology-choices/frontend-decision-matrix.md`.**  
**Recorded choice: React, TypeScript and Vite, React Flow for the builder.**

The web client creates and edits workflows. This choice is independent of the
server technology choice.

### Decision matrix

| Criterion | Weight | React | Vue | Svelte |
|---|---:|---:|---:|---:|
| Workflow builder library | 20 | 5 | 4 | 4 |
| Team knowledge | 20 | 5 | 2 | 2 |
| Ecosystem (i18n, forms, tests) | 15 | 5 | 4 | 3 |
| Accessible components (WCAG AA) | 15 | 5 | 4 | 3 |
| Shared skills with the mobile client | 10 | 5 | 3 | 3 |
| Bundle size | 10 | 3 | 4 | 5 |
| Setup in the spike | 10 | 5 | 5 | 5 |
| **Weighted score (out of 5)** | **100** | **4.80** | **3.60** | **3.40** |

Source: [web client decision matrix](../../technology-choices/frontend-decision-matrix.md).

## D5. Mobile client

**Status: selected in `docs/technology-choices/mobile-application-selection.md`.**  
**Recorded choice: React Native with Expo.**

Android is the required target, iOS is a bonus. The mobile app views workflows,
allows users to enable or disable them, and displays their history. Workflow
building remains web-only, as required by the brief.

### Selection comparison

| Criterion | React Native (Expo) | Kotlin (Android native) | Flutter |
|---|---|---|---|
| Language | JavaScript / TypeScript | Kotlin | Dart |
| Cross-platform (iOS bonus) | Android and iOS, one codebase | Android, separate UI or KMP for iOS | Android and iOS, one codebase |
| Shared skills with web | High (React / TypeScript) | Low | Low |
| Android setup | Expo CLI / Expo Go or emulator | Android Studio | Flutter and Dart plugins |
| 30-minute spike | App ran on a phone, network blocked API check | App installed, API check not completed | API call written, test not completed |
| Reproducible Android build | Expo prebuild / EAS or Gradle APK | Gradle APK | `flutter build apk` |
| Team familiarity | Medium–high | Low–medium | Low |

Source: [mobile application selection](../../technology-choices/mobile-application-selection.md). This
is a qualitative comparison, not a weighted score.

## D6. Initial services, triggers and reactions

**Status: confirmed for the initial scope recorded on 1 December.**

| Service | Capabilities selected at that date |
|---|---|
| Timer | Scheduled trigger |
| AREA (internal service) | Manual trigger and notification |
| Google / mail | Receive a mail, send a mail |

The meeting notes list manual, scheduled and mail-received triggers, and
notification and mail-sending reactions. Calendar, GitHub and Discord appear as
ideas in `docs/product/product-scope.md`, not confirmed capabilities. Verify the Google
mail provider and exact integrations before treating them as implemented.

## D7. Workflow structure

**Status: project requirement, independent of the technology chosen.**

- A workflow contains a trigger and one or more reactions.
- It may contain at most one condition, conditions are not nested.
- The normal path is linear. Both condition branches terminate and do not merge.
- A workflow without a condition and one with a single reaction are valid.
- The demonstration must include a workflow with at least four reactions, the
  model must not impose a limit of four reactions.
- The server validates the workflow structure when it is saved.

These constraints come from `docs/area-project.pdf`. They do not by themselves
determine how workflows are represented in the database.

## D8. Empty workflow branches

**Status: adopted**  
**Decision: a condition branch may have no successor, the path ends successfully.**

D8 concerns the **workflow graph**, not Git or a source-code branch. A branch is
empty when a condition can select it but no reaction follows it.

This allows filter-only workflows, such as doing nothing when a mail subject does
not match. The same convention applies to all nodes: no successor means the path
ends. The subject leaves this behaviour to the group, this is the group's adopted
choice.

### Decision matrix

| Criterion | Weight | Empty branches allowed | Empty branches forbidden | Forbidden, with built-in no-op |
|---|---:|---:|---:|---:|
| Supports filter-only workflows | 5 | 5 | 3 | 4 |
| Model uniformity (`NULL` successor means end) | 4 | 5 | 2 | 2 |
| Avoids artificial filler nodes | 3 | 5 | 2 | 1 |
| Builder simplicity | 3 | 4 | 2 | 3 |
| Validator complexity | 2 | 5 | 4 | 3 |
| **Weighted total** |  | **82** | **43** | **46** |
| Percent of maximum | max 85 | 96% | 51% | 54% |

**Result:** allowing empty branches wins by 36 points over forbidding them with a
built-in no-op.  
**Sensitivity:** robust, the winner remains unchanged when any single weight
moves by one point.

## D9. Occurrence deduplication

**Status: the goal is required, the mechanism is open.**

The same event must not keep triggering new executions, including after a server
restart. The brief asks the team to document event identification, persistence and
failure behaviour. The uniqueness key, storage, work queue, retries and reaction
idempotency remain architecture choices to validate.

## D10. API contract and catalogue

**Status: project requirements.**

The server must provide a browsable OpenAPI description of its API. It covers
client interactions and errors, tests must detect discrepancies between the
contract and implementation. The server also exposes a machine-readable
catalogue of services, triggers, reactions, identifiers and parameters. The exact
format and routes have not been finalized. The proposed route list is documented
in [api-routes.md](../api/api-routes.md). It covers system and
catalogue discovery, registration and sign-in, service connections, workflow
management and manual triggering, execution history, and administration.
Those paths are a starting point for the OpenAPI contract, not an adopted API
specification.

## D11. Additional features

**Status: selected features are recorded in `docs/product/feature-selection.md`.**

The selection document lists AI-EVAL, AI-NODE, ENG-ADMIN, ENG-EXT, ENG-TEMPLATES,
SEC-GDPR, SYS-HEALTH and SYS-SECRETS. Keep this list and its acceptance scope
synchronized with the issues and work actually undertaken. Do not present
features outside this selection as confirmed.

ENG-ADMIN includes an administration area for inspecting/disabling users and
services, plus auditing state-changing administrative actions. Its proposed API
routes are listed in [api-routes.md](../api/api-routes.md). AI-NODE
is a workflow capability, its implementation language and runtime are not
specified in the current decision documents.

## D12. Authentication and service access

**Status: project requirements, implementation details are open.**

The product must support local authentication with a username and password, as
well as authentication through an external identity provider using OIDC. When a
service later acts on a user's behalf, AREA must handle that service's delegated
authorization (commonly OAuth 2.0) and the credentials needed to run without an
open client.

OIDC identifies the user, OAuth 2.0 delegates access to a service. Identity
linking, token storage and protection, revocation and retention periods remain to
be decided and documented.

The proposed API routes distinguish local username/password sign-in from OIDC
sign-in. [api-routes.md](../api/api-routes.md).

## D13. Build and deployment

**Status: project requirement.**

The complete product must be reproducible with Docker Compose. The stack must
make the server and web client accessible locally and produce an installable
Android app. The number and roles of containers are group choices, a separate
container per module is not required.

## D14. Work queue technology

**Status: implemented in #92, to confirm with the team.**

The queue is the `execution.jobs` table (meeting of 07/12). Issue #92 implements
this policy:

- A worker claims one due job with `SELECT ... FOR UPDATE SKIP LOCKED`, so two
  workers never take the same job and a locked row is skipped instead of waited
  for.
- The claim sets `locked_by` and `locked_until` (the lease). The worker extends the
  lease after each step, and every third of the lease while a step runs, so a step
  may take longer than the lease. A job whose lease expired, because its worker
  stopped, is claimed again: a restart does not lose accepted work.
- Every later change of the job checks that the worker still holds it, so a worker
  that lost its lease changes nothing. The worker's writes to the execution and its
  steps go through the same check, in the same transaction as the job change
  (`JobQueue.whileHolding`).
- `execution.executions.version` is an optimistic lock (`V4__execution_version.sql`):
  saving an execution read before another writer changed it fails instead of
  overwriting. It covers writers that hold no job. Cancelling an execution should
  rely on it: set `cancelled` on the execution as read, and whichever of the cancel
  and the worker's last write comes second gets a conflict instead of overwriting
  the other. The worker then stops, and the job is closed when it is claimed again.
- A retryable step failure (unavailable service) puts the job back after
  `retryBackoff * 2^(attempt - 1)`, until `maxAttempts`. Other failures end the
  execution as failed at once.
- A step whose outcome is unknown is run again only for triggers, conditions and
  reactions that declare themselves idempotent; for any other reaction the
  execution fails, since running it again could repeat its effect. The outcome is
  unknown when the step times out (the cancelled call may still complete) and when
  the next attempt finds the step still running, because its worker crashed,
  stopped or lost the job during the step. Reactions with side effects should be
  idempotent where the service allows it, so these cases are retried.
- A retry reuses the steps that already succeeded and does not run them again.
- The lease, backoff, attempt limit and step timeout are
  per-workflow settings, saved as columns of each version. A value left out when
  saving takes the database default (`V3__workflow_settings.sql`). The poll interval and
  concurrency of a worker are process settings (`area.worker.*`).

## D15. Git branch and review policy

**Status: adopted**

Changes are integrated through pull requests, with the following minimum
requirements:

| Target branch | Source | Required GitHub Actions workflows/checks | Minimum approving reviews |
|---|---|---|---:|
| `dev` | Feature or other working branch | All required workflows/checks pass | 1 |
| `main` | `dev` | All required workflows/checks pass | 3 |

A failed or pending required workflow blocks the merge.

## D16. Service integration

**Status: proposed direction; connector details remain open.**

The [architecture question](../architecture-questions.md)
compares service-specific code in workflow nodes, provider connectors behind a
common interface, and an external integration platform. The current direction is
to use server-side provider connectors behind a common interface: the hook worker
detects events, and the executor invokes connectors to perform reactions. Use
polling or provider webhooks per integration, depending on provider support and
the product's latency needs.
