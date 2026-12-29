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

The server builds its catalogue from the code: each service, Action, Reaction and Condition is one Java class in
`backend/src/main/java/io/github/natank25/backend/connectors/<service>/`, found when the server starts.
The clients read the catalogue from `GET /api/v1/catalog`. Do not write the list of services in a client.

To add one, follow [Add an Action, a Reaction or a Condition](docs/guides/add-a-capability.md). In short:

- One class per capability, with `@Component`, and a `type_key` of the form `service.capability` that never changes
  once merged.
- Throw `StepException`, retryable or permanent, when the work fails.
- Add a test class for each new class, and run `./gradlew spotlessApply` and `./gradlew check`.
- A webhook Action or a new node kind (such as a loop) changes the engine: agree on it with the team first.
