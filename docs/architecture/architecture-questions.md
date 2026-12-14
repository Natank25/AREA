# Architecture questions

Each member names at least one significant technical question. The question has real alternatives and no obvious answer.
The member investigates it and defends the decision at the end of the project.

## Armand

How do the hooks and the actions communicate with the services?

Here, **services** means external providers such as Google. AREA's server-side
connectors make the network calls, the web and mobile clients do not call
providers directly. Hooks receive or detect events, while reactions send
operations to a provider.

| Option | How it works | Benefits | Costs and risks |
|---|---|---|---|
| Service-specific code in each hook and reaction | Each workflow node calls the provider API or SDK it needs. | Quick for a single integration, few abstractions at first. | Provider details and authentication get duplicated across nodes, changing an API or adding a service affects workflow code, harder to test consistently. |
| Service connector per provider, behind a common interface | Workers call a connector, each connector handles that provider's API, credentials, request/response mapping and errors. | Keeps provider-specific code out of the workflow engine, easier to test and extend. | Requires defining and maintaining the connector interface, each provider still needs implementation, credentials and tests. |
| External integration platform or broker | AREA delegates provider communication to a separate integration product or service. | Can provide ready-made integrations and retry tooling. | Adds infrastructure, configuration and failure modes, may add cost or vendor lock-in, credentials and data cross another system, less control over workflow execution. |

For event detection, a connector can poll a provider API or receive a provider
webhook where supported. Scheduled and manual triggers can be handled by AREA.
Reactions are outbound authenticated API calls through the corresponding
connector. Polling is broadly compatible but adds latency and API usage,
webhooks reduce latency but require a reachable endpoint and signature
verification.

**Current direction:** use server-side provider connectors behind a common
interface, with the hook worker detecting events and the executor invoking
reactions. Choose polling or webhooks per provider. This is a proposed design
direction; the exact interface, transport and retry policy still need to be
validated.

## Natan

How do we store actions and reactions in a modular way, so that users can create
their own actions and reactions?

"Their own" means new trigger and reaction types, such as an incoming webhook or
a call to the user's own API, not only workflows built from ours. The server must
never evaluate user-supplied code.

### Storing the nodes

`workflow.nodes` stores one row per node: `kind`, `type_key`, `config jsonb` and
the successor columns. The graph rules are the same for every type, so the
database enforces them (foreign keys between successors, one trigger per
version, immutable versions). The parameters differ for every type, so they go
in `jsonb`.

### Types created by users

A custom type is data: a JSON Schema for its parameters, templates for its
behaviour (URL, headers, body) and its output keys. It is stored in versioned
rows (`catalog.custom_types`). A node uses it as `custom.<version id>`, and the
registry sends every `custom.` key to one generic runner per kind. Outgoing
calls use HTTPS only, block private addresses and are not retried when their
outcome is unknown. Webhooks use a random URL and a secret.

**Why:** users get named, reusable types with checked outputs without running
their code. The node table, the executor and the registry pattern stay as they
are. Built-in and custom types describe their outputs the same way, so the
catalogue (D10) and the reference check (Sacha's question) need one code path.

**Still to do:** validate `config` on save, make every type declare its
parameters and outputs, and agree on the custom types design as a team.

## Quentin (mobile client)

How should the mobile client be scoped and structured to consume and monitor AREA workflows without duplicating the Web client's workflow-building complexity?

Here, **consume and monitor** means listing the user's configured workflows, enabling or disabling them, and inspecting recent execution outcomes, while connecting to a configurable backend or Docker host. Creating and editing multi-node workflows stays on the Web client.

| Option | How it works | Benefits | Costs and risks |
|---|---|---|---|
| Full workflow editor on mobile | The mobile app implements both workflow monitoring and full node/parameter editing, plus cross-platform UI (`poc/flutter-mobile`). | Feature parity with the Web client on a phone. | Duplicates complex builder logic and dynamic catalogue validation on small screens, increases maintenance across platforms. |
| WebView wrapper around the Web client | The Android app embeds the Web frontend inside a WebView container. | Single UI codebase to maintain. | Poor native mobile ergonomics, awkward server/Docker URL switching and local session handling, limited native platform integration. |
| Consumption-first native Android client (`Kotlin` + `Jetpack Compose`) | A dedicated native client handles server configuration (`/ping`), authentication, workflow listing, active toggles, execution logs, and display settings (`EN`/`FR`, `Dark`/`Light`, color vision mode). | Focused mobile UX, direct control over native theming and accessibility, minimal dependencies (`HttpURLConnection` + coroutines), fast iteration. | Workflow creation requires using the Web client; live workflow/log endpoints and persistent token storage must stay aligned with the backend API contract. |

**Current direction:** build a consumption-first native Android client in Kotlin and Jetpack Compose under `com.area.mobile` (`ConnectServerScreen`, `AuthScreen`, `WorkflowsScreen`, `SettingsScreen`). The four-screen navigation flow, `/ping` check, auth client, and workflow monitoring PoC are implemented; wiring live workflow/execution endpoints and persisting session tokens across restarts remain to be completed with the backend.

## Sacha (web client)

How does the builder check, when the user saves, that every key path such as `{{ trigger.subject }}` (an example from the subject) points to a key that an earlier node declares?

The subject requires this check. It also asks for a catalogue that the clients do not hard-code.
The first answer is in the log below. The check of value names is still open.

| Option | Advantage | Cost |
| --- | --- | --- |
| The client reads the catalogue from the server and checks the keys | Fast feedback for the user | The rule exists twice |
| Only the server checks, on save | One rule | The user sees errors late |
| Both check, from one shared description of the rule | Fast feedback and one source | More work to build and keep in step |

The subject puts business rules on the server, so the server always has the final check.

To decide, build the check in the React spike with the catalogue endpoint (#9). Then compare the work needed,
the delay before the error message, and the risk that two rules disagree.

### Log

#### 2026-12-14: first answer, for the MVP

**Need.** A user must not save a workflow with a key path that cannot give a value.
A key path has two parts: the node key (`action`) and the value name (`firedAt`).

**Alternatives.** The three options of the table above.

**Evidence.** We saved workflows through `POST /api/v1/workflows` on the local Docker Compose stack.

| Key path in a Reaction | Server answer |
| --- | --- |
| `{{ action.firedAt }}`, in the Condition before the Reaction | 201, accepted |
| `{{ nope.x }}`, unknown node | 400, refused |
| `{{ reaction_1.notificationId }}`, node of the other branch | 400, refused |
| `{{ action.nothing }}`, unknown value name | 201, accepted |

**Decision.** For the MVP, only the server checks. The web client does not copy the rule.
It helps the user: it shows the key paths that it reads from the catalogue. The user types one of them.
The web client shows the error message of the server.

**Trade-offs.**
- There is one rule, in one place. The user sees an error only after the save.
- The server checks the node key only. A wrong value name passes the save.
- Some Actions can publish values that the catalogue does not list (`dynamicOutputs`).
  A check of value names must accept them.

**Observed result.** The web client needs no copy of the rule and no list of services.
We did not build the check in the React spike, as the question first planned.

**Still open.**
- Check the value name on the server, with the outputs of the catalogue.
- Decide what the engine does when a value is missing at run time, and show it to the user.
- Decide if the web client needs a list to select key paths, in place of typed text.
