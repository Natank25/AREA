##
## EPITECH PROJECT, 2026
## Area
## File description:
## test_generate
##

import logging

import pytest

import app.main
from app.errors import LLMInvalidOutputError, LLMModelNotFoundError, LLMTimeoutError, LLMUnreachableError
from tests.test_contract import response_schema, schema_errors


# Sends one request to POST /v1/generate.
def generate(client, use_case: str, text: str, keys: list[str], dry_run: bool = False):
	return client.post("/v1/generate", json={"useCase": use_case, "input": text, "outputKeys": keys, "dryRun": dry_run})


# Test: classify texts with and without an urgent word.
# Expected: "urgent" only for a whole urgent word, in upper or lower case.
@pytest.mark.parametrize(
	("text", "category"),
	[
		("The server is down, this is urgent", "urgent"),
		("Major OUTAGE in the north", "urgent"),
		("Download the countdown file", "normal"),
		("Lunch at noon", "normal"),
	],
)
def test_classify_finds_the_urgent_words(client, text, category):
	assert generate(client, "classify", text, ["category"]).json()["outputs"] == {"category": category}


# Test: summarize a text of 30 words.
# Expected: the first 20 words, in the same order.
def test_summarize_keeps_the_first_twenty_words(client):
	text = " ".join(f"w{number}" for number in range(30))

	summary = generate(client, "summarize", text, ["summary"]).json()["outputs"]["summary"]

	assert summary.split() == [f"w{number}" for number in range(20)]


# Test: send the same request two times.
# Expected: the same answer two times (AI-NODE criterion 3).
def test_the_same_request_gives_the_same_answer(client):
	first = generate(client, "classify", "The server is down", ["category"]).json()
	second = generate(client, "classify", "The server is down", ["category"]).json()

	assert first == second


# Test: send a dry run, and count the calls to the provider.
# Expected: no call, empty outputs, and the request that the provider would receive (AI-NODE criterion 6).
def test_a_dry_run_does_not_call_the_provider(client, monkeypatch):
	calls = []
	monkeypatch.setattr(app.main.provider, "generate", lambda *arguments: calls.append(arguments))

	response = generate(client, "classify", "The server is down", ["category"], dry_run=True)

	assert calls == []
	assert response.json() == {
		"outputs": {},
		"provider": "deterministic",
		"request": {"useCase": "classify", "input": "The server is down", "outputKeys": ["category"]},
	}


# Test: send a dry run with a key that the use case does not publish.
# Expected: the same error as without a dry run.
def test_a_dry_run_refuses_an_invalid_request(client):
	assert generate(client, "classify", "hi", ["summary"], dry_run=True).json()["code"] == "undeclared_key"


# Test: declare the same key two times.
# Expected: the code invalid_request.
def test_a_repeated_key_is_refused(client):
	assert generate(client, "classify", "hi", ["category", "category"]).json()["code"] == "invalid_request"


# Test: make the provider fail with each provider error.
# Expected: the status and the code of the contract.
@pytest.mark.parametrize(
	("error", "status", "code"),
	[
		(LLMUnreachableError, 502, "provider_unreachable"),
		(LLMModelNotFoundError, 502, "model_not_found"),
		(LLMTimeoutError, 504, "provider_timeout"),
		(LLMInvalidOutputError, 502, "invalid_output"),
	],
)
def test_a_provider_error_gives_the_code_of_the_contract(client, monkeypatch, error, status, code):
	def fail(*_):
		raise error("the provider failed")

	monkeypatch.setattr(app.main.provider, "generate", fail)

	response = generate(client, "classify", "hi", ["category"])

	assert (response.status_code, response.json()["code"]) == (status, code)
	assert schema_errors(response_schema("/v1/generate", "post", status), response.json()) == []


# Test: give the log filter a health call and another call.
# Expected: only the health call is removed from the logs.
def test_the_health_calls_do_not_go_in_the_logs():
	def record(path: str) -> logging.LogRecord:
		arguments = ("127.0.0.1", "GET", path, "1.1", 200)
		return logging.LogRecord("uvicorn.access", logging.INFO, "", 0, "%s - %s %s", arguments, None)

	log_filter = app.main.HealthLogFilter()

	assert log_filter.filter(record("/v1/health")) is False
	assert log_filter.filter(record("/v1/generate")) is True
