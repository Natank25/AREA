# AREA AI service

This service runs the AI blocks of a Workflow. The application server calls it over HTTP.
The contract is in [openapi.yaml](openapi.yaml). Read the contract first.

## Rules

- The service keeps no state. The server owns the cache, the quota and the user.
- The port of the service is not open outside Docker Compose.
- The environment variable `AI_PROVIDER` selects the provider: `deterministic` or `ollama`.

## Use cases

| Use case | Input | Published key |
| --- | --- | --- |
| `classify` | a text | `category`: `urgent` or `normal` |
| `summarize` | a text | `summary` |

A request lists the keys that the server declared in `outputKeys`. Each key must belong to the use case.

## Contract

The service gives its contract at `GET /v1/openapi.yaml`. The page `/docs` shows it in a browser.
To open the page, start the service on your machine (see "Tests" for the installation):

```sh
uvicorn app.main:app --port 8000
```

Then open `http://127.0.0.1:8000/docs`.

## Providers

| Provider | Use | Rules |
| --- | --- | --- |
| `deterministic` | tests, demonstration | `classify` gives `urgent` when the text contains `urgent`, `outage` or `down`, else `normal`. `summarize` gives the first 20 words. |
| `ollama` | real model | not built yet |

The same request always gives the same answer with the deterministic provider. Nothing leaves the machine.

## Run with Docker Compose

Run this command in the root folder of the repository:

```sh
docker compose up -d --build ai
```

The service listens on port 8000 in the Docker network. Other containers call `http://ai:8000`.
The port is not open on the host. The variable `AI_PROVIDER` in `.env` selects the provider: `deterministic` by default.

## Tests

Run these commands in `ai/`:

```sh
pip install -e '.[dev]'
pytest
```

The tests in `tests/test_contract.py` fail when the code and `openapi.yaml` do not agree.
