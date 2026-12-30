##
## EPITECH PROJECT, 2026
## Area
## File description:
## test_ollama
##
import json

import httpx
import pytest

from app.errors import (
	LLMInvalidOutputError,
	LLMModelNotFoundError,
	LLMTimeoutError,
	LLMUnreachableError,
	ServiceError,
)
from app.providers import OllamaProvider, create_provider


# Makes a provider that sends its requests to "answer" in place of Ollama. "sent" keeps each request body.
def provider_with(answer, sent: list | None = None) -> OllamaProvider:
	def handle(request: httpx.Request) -> httpx.Response:
		if sent is not None:
			sent.append(json.loads(request.content))
		return answer(request)

	return OllamaProvider(transport=httpx.MockTransport(handle))


# Gives an Ollama answer whose "response" field holds "values" as JSON.
def model_gives(values) -> callable:
	return lambda _: httpx.Response(200, json={"response": json.dumps(values)})


# Test: Ollama gives a valid category.
# Expected: the provider gives the category.
def test_the_provider_gives_the_category_of_the_model():
	assert provider_with(model_gives({"category": "urgent"})).generate("classify", "hi", ["category"]) == {
		"category": "urgent"
	}


# Test: read the body that the provider sends to Ollama.
# Expected: the model, the prompt with the text, temperature 0, and a schema with the declared keys only.
def test_the_body_holds_the_prompt_and_the_schema_of_the_keys(monkeypatch):
	monkeypatch.setenv("AI_MODEL", "test-model")
	sent = []

	provider_with(model_gives({"summary": "Short."}), sent).generate("summarize", "The text.", ["summary"])

	body = sent[0]
	assert body["model"] == "test-model"
	assert body["prompt"].endswith("The text.\n")
	assert "{input}" not in body["prompt"]
	assert body["options"] == {"temperature": 0}
	assert body["format"]["required"] == ["summary"]
	assert list(body["format"]["properties"]) == ["summary"]


# Test: a dry run of the Ollama provider.
# Expected: the request shows the prompt version and the exact body, and Ollama is not called.
def test_a_dry_run_shows_the_body_and_calls_nothing():
	sent = []
	provider = provider_with(model_gives({"category": "normal"}), sent)

	request = provider.request("classify", "The text.", ["category"])

	assert sent == []
	assert request["promptVersion"] == "2026-12-29"
	assert request["body"] == provider._body("classify", "The text.", ["category"])


# Test: the model gives an answer that does not match the declared keys.
# Expected: an invalid output error that does not contain the text.
@pytest.mark.parametrize(
	"answer",
	[
		lambda _: httpx.Response(200, json={"response": "not json"}),
		lambda _: httpx.Response(200, json={"response": "[1, 2]"}),
		model_gives({"category": "maybe"}),
		model_gives({"other": "urgent"}),
		model_gives({"category": "  "}),
	],
)
def test_an_invalid_answer_gives_an_invalid_output_error(answer):
	with pytest.raises(LLMInvalidOutputError) as failure:
		provider_with(answer).generate("classify", "secret text", ["category"])

	assert "secret text" not in str(failure.value)


# Test: make Ollama fail in each way.
# Expected: the provider error that the contract maps to a code.
@pytest.mark.parametrize(
	("answer", "error"),
	[
		(lambda _: httpx.Response(404, json={"error": "model not found"}), LLMModelNotFoundError),
		(lambda _: httpx.Response(500, json={"error": "crash"}), LLMUnreachableError),
		(lambda request: (_ for _ in ()).throw(httpx.ConnectError("refused", request=request)), LLMUnreachableError),
		(lambda request: (_ for _ in ()).throw(httpx.ReadTimeout("slow", request=request)), LLMTimeoutError),
	],
)
def test_an_ollama_failure_gives_the_provider_error(answer, error):
	with pytest.raises(error):
		provider_with(answer).generate("classify", "hi", ["category"])


# Test: set the time limit to 5 seconds.
# Expected: the HTTP client uses 5 seconds, and the timeout message gives the limit.
def test_the_time_limit_is_a_setting(monkeypatch):
	monkeypatch.setenv("AI_TIMEOUT_SECONDS", "5")

	def slow(request):
		raise httpx.ReadTimeout("slow", request=request)

	provider = provider_with(slow)

	assert provider.http.timeout.read == 5
	with pytest.raises(LLMTimeoutError, match="5 seconds"):
		provider.generate("classify", "hi", ["category"])


# Test: select a prompt version that has no folder.
# Expected: the service does not start.
def test_an_unknown_prompt_version_stops_the_start(monkeypatch):
	monkeypatch.setenv("AI_PROMPT_VERSION", "1999-01-01")

	with pytest.raises(ServiceError) as failure:
		OllamaProvider()

	assert failure.value.code == "unknown_prompt_version"


# Test: AI_PROVIDER selects the provider.
# Expected: "ollama" gives the Ollama provider, with no code change.
def test_the_configuration_selects_the_ollama_provider():
	assert isinstance(create_provider("ollama"), OllamaProvider)


# Test: read the identity of each provider.
# Expected: the deterministic provider gives its name; Ollama adds the model and the prompt version.
def test_the_identity_names_the_model_and_the_prompt_version(monkeypatch):
	monkeypatch.setenv("AI_MODEL", "test-model")

	assert create_provider("deterministic").identity() == {"provider": "deterministic"}
	assert provider_with(model_gives({})).identity() == {
		"provider": "ollama",
		"model": "test-model",
		"promptVersion": "2026-12-29",
	}
