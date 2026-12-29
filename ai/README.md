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
| `ollama` | real model | sends the prompt of the use case to Ollama, with temperature 0 and a JSON schema of the declared keys |

The same request always gives the same answer with the deterministic provider. Nothing leaves the machine.

### Settings of the Ollama provider

| Variable | Default | Use |
| --- | --- | --- |
| `OLLAMA_URL` | `http://ollama:11434` | address of Ollama |
| `AI_MODEL` | `qwen2.5:7b` | model; the benchmark (`notebooks/`) compares the models |
| `AI_TIMEOUT_SECONDS` | `20` | longest wait for the model; then the error `provider_timeout` (504) |
| `AI_PROMPT_VERSION` | `2026-12-29` | folder of the prompts in `prompts/` |

The time limit is shorter than the step timeout of the engine (30 seconds by default).
A model answer that does not give the declared keys gives the error `invalid_output` (502).

### Use Ollama

Run these commands in the root folder of the repository:

```sh
docker compose --profile ollama up -d ollama
docker compose exec ollama ollama pull qwen2.5:7b
```

Set `AI_PROVIDER=ollama` in `.env`, then start the AI service again: `docker compose up -d ai`.
To use an Ollama that runs on the host, set `OLLAMA_URL=http://host.docker.internal:11434`.

The first request loads the model. This can take more than the time limit on a small machine.
Send one request before a demo. Then Ollama keeps the model in memory for 30 minutes.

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
