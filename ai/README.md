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

## Benchmark

The classification notebook compares five local Ollama models plus the deterministic provider; the summarization notebook compares the same five Ollama models:

- [`notebooks/01_classification_mail.ipynb`](notebooks/01_classification_mail.ipynb): classification quality, JSON validity, latency, token throughput, and memory.
- [`notebooks/02_resume_mail.ipynb`](notebooks/02_resume_mail.ipynb): reference-summary overlap, output length, JSON validity, latency, token throughput, and memory.

Create a dedicated interpreter from `ai/`. Ensure Ollama is running at `http://localhost:11434`
(or set `OLLAMA_HOST`) and that the five listed models are installed. The notebooks do not download models:

```sh
python3 -m venv .venv
. .venv/bin/activate
python -m pip install -e '.[benchmark]'
python -m ipykernel install --user --name area-ai --display-name "AREA AI (Python 3)"
jupyter lab notebooks/01_classification_mail.ipynb
jupyter lab notebooks/02_resume_mail.ipynb
```

The benchmark runs models sequentially and unloads each after its run. Results are exploratory: the datasets
are synthetic and small, ROUGE is only a lexical proxy for summary quality, and memory/latency depend on the
machine. Armand Lecomte authored the synthetic classification examples and gold labels, and wrote the
reference summaries; there was no independent annotation or adjudication. The data are in `notebooks/data/`;
shared prompts are in `notebooks/prompts.py`. Each model run records its UTC start time, model name, metrics, and
per-example results under `notebooks/runs/<timestamp>/<task>/<model>.json`. Generated run artifacts are
ignored by git by default. Two dated classification run records are checked in as benchmark evidence; later
runs can be reviewed or attached separately.

From `ai/`, use one command to execute both notebooks and retain dated executed copies plus one dated JSON
record per task and model:

```sh
run_dir="notebooks/runs/$(date -u +%Y-%m-%dT%H%M%SZ)"
mkdir -p "$run_dir"
for notebook in notebooks/01_classification_mail.ipynb notebooks/02_resume_mail.ipynb; do
	jupyter nbconvert --to notebook --execute --output-dir "$run_dir" "$notebook"
done
```

The result filenames include the model name; the JSON also records `started_at_utc`, model, and the machine
and Ollama versions shown at the start of each notebook. The classification set contains one deterministic
provider control row, which the notebook checks against the service's actual deterministic provider.
