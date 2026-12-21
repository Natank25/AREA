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

## Example

Request:

```json
{ "useCase": "classify", "input": "The server is down, this is urgent", "outputKeys": ["category"], "dryRun": false }
```

Answer:

```json
{ "outputs": { "category": "urgent" }, "provider": "deterministic", "request": null }
```

With `"dryRun": true`, `outputs` is empty and `request` shows what the service would send. The service sends nothing.

## Errors

| Status | Code | When |
| --- | --- | --- |
| 422 | `invalid_request` | the body does not have the shape of the contract, or `outputKeys` is empty or repeats a key |
| 422 | `unknown_use_case` | the use case does not exist |
| 422 | `undeclared_key` | a key does not belong to the use case |
| 422 | `empty_input` | the input is empty |
| 422 | `input_too_large` | the input has more than 10000 characters |
| 502 | `provider_unreachable`, `model_not_found` | the provider does not answer, or the model does not exist |
| 504 | `provider_timeout` | the provider is too slow |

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
