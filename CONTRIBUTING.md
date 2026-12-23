# Contributing to AREA

This file explains how to work on AREA: issues, branches, commits, pull requests, and how to extend the product.

## Issues

- Create each issue from a template in `.github/ISSUE_TEMPLATE/`:

  | Template | Title prefix | Label |
  | --- | --- | --- |
  | Backend feature from specs | `[BACKEND]` | `backend` |
  | Web feature from specs | `[WEB]` | `frontend` |
  | Mobile feature from specs | `[MOBILE]` | `mobile` |
  | Feature request | none | none |

- Fill every section of the template.
- Add the theme labels (`frontend`, `mobile`, `backend`, `ai`, `security`, `infra`, `additional-feature`).
- In GitHub Project 13, set the Size, the Priority and the milestone (MVP or Final product).
- Add the "blocked by" links to the issues that must be done first.

## Branches

- Start each branch from `dev`. Merge it back into `dev` with a pull request.
- When `dev` has changed, take its changes with `git merge dev` or the GitHub "Update branch" button.
- Do not force push. Rebase only a branch that is not pushed yet.
- Only `dev` is merged into `main`.
- Do not delete `dev` or a branch that groups other branches. Delete a work branch after its merge.
- Name the branch `<type>/<subject>`, for example `feat/web-client-setup` or `docs/product-scope`.

## Run and check your work

Start the full stack from the repository root. See [README.md](README.md) for the settings.

```sh
cp .env.example .env
docker compose up --build
```

Before you open a pull request, run the checks of the part that you changed.

| Part | Folder | Commands |
| --- | --- | --- |
| Server | `backend/` | `./gradlew spotlessApply`, then `./gradlew check` |
| Web client | `web/` | `npm ci`, `npm run lint`, `npm test`, `npm run build` |

## Commits

- Make one commit for one logical change.
- Write in English.
- Write the message as `<type>: <subject>` or `<type>(<scope>): <subject>`, in lowercase. The scope is optional.
  Types: `feat`, `fix`, `build`, `docs`, `refactor`, `test`, `chore`. Example: `feat(web): add the login page`.

## Pull requests

1. Push the branch, then open a pull request into `dev`.
2. Use the template that GitHub proposes:
   - Code (feature, fix, refactor): `.github/pull_request_template.md`.
   - Documentation, configuration, CI, dependencies: `.github/PULL_REQUEST_TEMPLATE/other_pull_request_template.md`.
     Add `&template=other_pull_request_template.md` to the link that opens the pull request.
3. Link the issue with `Closes #<number>`.
4. Tick only the boxes that are true.
5. Get the approvals, then merge:
   - a branch into `dev`: 1 approval;
   - `dev` into `main`: 3 approvals.

## Extend the product

The server builds its catalogue from the code. Each Action, Reaction or Condition is one Java class.
The web client reads the catalogue from `GET /api/v1/catalog`.
Do not write the list of services in a client.

All paths below start at `backend/src/main/java/io/github/natank25/backend/`.

### Add a service

1. Make the folder `connectors/<service>/`.
2. Add a class that implements `ConnectorService`. Give it a key, a name and a description. Add `@Component`.
3. Add a database migration in `backend/src/main/resources/db/migration/`.
   It inserts the key in `catalog.services`, and tells if the service uses OAuth.
   Do not change a migration that is already merged.
4. If the service uses OAuth 2.0, return an `OAuthDefinition` from `oauth()`: the two addresses of the provider, the scopes and the extra parameters.
   Put only the client ID and the client secret in the configuration (see `backend/README.md`).
   Example: `connectors/google/GoogleService.java`.
5. Add at least one Action and one Reaction.

Example: `connectors/timer/TimerService.java`.

### Add a Reaction

1. Add a class in `connectors/<service>/` that implements `ReactionRunner`. Add `@Component`.
2. `typeKey()` returns `<service>.<name>`. The part before the dot is the key of the service.
3. `definition()` returns the name, the description, the parameters and the outputs.
4. `run()` does the work. The config that it receives has its `{{ ... }}` references already replaced.
   It returns a map with the outputs that you declared.
5. When the work fails, throw `StepException`. Use `retryable` when a new try can succeed. Use `permanent` in other cases.
6. Keep `idempotent()` to `false`, unless two runs with the same input have the same effect as one.

Example: `connectors/area/NotifyReaction.java`.

### Add an Action

An Action starts a workflow. Its class implements `TriggerCapability`.

- For an Action that starts at a given time, implement `ScheduledTrigger`.
  Add `validate()` for the config and `nextRun()` for the next time. Example: `connectors/timer/EveryTrigger.java`.
- An Action that waits for an event of an external service (polling or webhook) has no common interface yet.
  Add the hook in `hooks/`, and agree on the event identity with the team: the same event must not start two runs.

### Add a Condition

Add a class that implements `ConditionRunner`. `evaluate()` returns `true` or `false`.
A Condition must not change anything outside the server. Example: `connectors/area/ContainsCondition.java`.

### Declare the outputs

A later node reads an output with `{{ nodeKey.output }}`.
Declare each output in `definition()`, so that the clients can show it.
When the server saves a workflow, it checks the node key and the output name.
A reference to an output that the node does not publish is refused.

A type can let each node choose its outputs: add an optional `outputs` parameter (see `PublishedKeys`).
The node then lists its keys, separated by commas. Example: the AI Reactions.
A type with dynamic outputs, such as the manual start, can publish any key.

### Add a node kind

The three kinds are Action, Condition and Reaction. A new kind (for example a loop) changes the database,
the workflow validation, the engine and the clients. Agree on it with the team first, and write the decision
in `docs/architecture/`.

### Tests

Add a test for each new class in `backend/src/test/java/`. Test the success, the missing config and each failure.
The server does not start when two classes use the same `typeKey`, or when a key names an unknown service.
The engine (`workflow/`, `execution/`) must not import a class of `connectors/<service>/`. An architecture test checks it.
