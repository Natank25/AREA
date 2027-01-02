##
## EPITECH PROJECT, 2026
## Area
## File description:
## providers
##
import json
import os
import re
from abc import ABC, abstractmethod
from pathlib import Path
from typing import Any

import httpx

from app.errors import (
	LLMInvalidOutputError,
	LLMModelNotFoundError,
	LLMTimeoutError,
	LLMUnreachableError,
	ServiceError,
)
from app.use_cases import USE_CASES

# Adapted from ILLMClient in SensAI (src/llm/client.py), MIT license. See NOTICE.md.
# SensAI sends a chat with tools and a stream. AREA needs one answer for one use case.


class Provider(ABC):
	"""Gives the values of the declared keys for one use case. The request is already checked."""

	# The name that AI_PROVIDER and the answers use.
	name: str

	# Gives one value for each key in "keys".
	@abstractmethod
	def generate(self, use_case: str, text: str, keys: list[str]) -> dict[str, str]:
		pass

	def identity(self) -> dict[str, str]:
		"""Who answers. GET /v1/health gives it. The server puts it in the key of its cache.

		A provider with a model adds the model and the prompt version: a change of one of them changes the answers.
		"""
		return {"provider": self.name}

	def request(self, use_case: str, text: str, keys: list[str]) -> dict[str, Any]:
		"""What the provider would receive. A dry run shows it and calls nothing.

		A provider with a model adds what it sends to the model, for example the prompt.
		"""
		return {"useCase": use_case, "input": text, "outputKeys": keys}


# The words that make a message urgent for the deterministic provider.
URGENT_WORDS = {"urgent", "outage", "down"}
# The number of words that the deterministic summary keeps.
SUMMARY_WORDS = 20


class DeterministicProvider(Provider):
	"""Fixed rules, with no model and no network. The same request always gives the same answer."""

	name = "deterministic"

	def generate(self, use_case: str, text: str, keys: list[str]) -> dict[str, str]:
		# Each use case fills its key. The other key stays empty. Then keep only the declared keys.
		values = {
			"category": self._category(text) if use_case == "classify" else None,
			"summary": " ".join(text.split()[:SUMMARY_WORDS]) if use_case == "summarize" else None,
		}
		return {key: values[key] for key in keys}

	# Gives "urgent" when the text contains an urgent word, else "normal".
	@staticmethod
	def _category(text: str) -> str:
		# Whole words only: "download" does not contain the word "down".
		words = set(re.findall(r"[a-z]+", text.lower()))
		return "urgent" if words & URGENT_WORDS else "normal"


# The folder of the prompts. Each version is a folder: v1, v2. prompts/README.md gives the date of each one.
PROMPTS = Path(__file__).resolve().parent.parent / "prompts"
# The default values of the Ollama settings. The environment variables change them.
DEFAULT_URL = "http://ollama:11434"
DEFAULT_MODEL = "qwen2.5:7b"
# Shorter than the step timeout of the engine (30 seconds by default), so the user sees the AI message.
DEFAULT_TIMEOUT_SECONDS = 20.0
# Ollama keeps the model in memory this long after a request. The next request does not load it again.
KEEP_ALIVE = "30m"
DEFAULT_PROMPT_VERSION = "v1"
# The JSON schema of each key. Ollama must give an answer with this shape.
KEY_SCHEMAS: dict[str, dict[str, Any]] = {
	"category": {"type": "string", "enum": ["urgent", "normal"]},
	"summary": {"type": "string"},
}


class OllamaProvider(Provider):
	"""A real model that Ollama serves. The model, the prompts and the time limit are settings."""

	name = "ollama"

	def __init__(self, transport: httpx.BaseTransport | None = None) -> None:
		self.url = os.environ.get("OLLAMA_URL", DEFAULT_URL)
		self.model = os.environ.get("AI_MODEL", DEFAULT_MODEL)
		self.timeout = float(os.environ.get("AI_TIMEOUT_SECONDS", DEFAULT_TIMEOUT_SECONDS))
		self.prompt_version = os.environ.get("AI_PROMPT_VERSION", DEFAULT_PROMPT_VERSION)
		self.prompts = self._load_prompts(self.prompt_version)
		# The tests give a transport that answers in place of Ollama.
		self.http = httpx.Client(base_url=self.url, timeout=self.timeout, transport=transport)

	def generate(self, use_case: str, text: str, keys: list[str]) -> dict[str, str]:
		try:
			response = self.http.post("/api/generate", json=self._body(use_case, text, keys))
		except httpx.TimeoutException as failure:
			raise LLMTimeoutError(f"The model did not answer in {self.timeout:g} seconds.") from failure
		except httpx.HTTPError as failure:
			raise LLMUnreachableError(f"Ollama cannot be reached at {self.url}.") from failure
		if response.status_code == 404:
			raise LLMModelNotFoundError(f"The model {self.model} is not installed in Ollama.")
		if response.is_error:
			raise LLMUnreachableError(f"Ollama answered with the status {response.status_code}.")
		return self._outputs(response, keys)

	def identity(self) -> dict[str, str]:
		return {"provider": self.name, "model": self.model, "promptVersion": self.prompt_version}

	def request(self, use_case: str, text: str, keys: list[str]) -> dict[str, Any]:
		"""Adds the prompt version and the exact body that Ollama would receive."""
		request = super().request(use_case, text, keys)
		request["promptVersion"] = self.prompt_version
		request["body"] = self._body(use_case, text, keys)
		return request

	# The body of POST /api/generate. Temperature 0 and a JSON schema make the answer stable and readable.
	def _body(self, use_case: str, text: str, keys: list[str]) -> dict[str, Any]:
		return {
			"model": self.model,
			"prompt": self.prompts[use_case].replace("{input}", text),
			"stream": False,
			"think": False,
			"keep_alive": KEEP_ALIVE,
			"format": {
				"type": "object",
				"properties": {key: KEY_SCHEMAS[key] for key in keys},
				"required": keys,
			},
			"options": {"temperature": 0},
		}

	# Reads the declared keys in the answer of the model. The message of an error never holds the text.
	@staticmethod
	def _outputs(response: httpx.Response, keys: list[str]) -> dict[str, str]:
		try:
			answer = json.loads(response.json()["response"])
		except (ValueError, KeyError, TypeError) as failure:
			raise LLMInvalidOutputError("The model did not give a JSON object.") from failure
		if not isinstance(answer, dict):
			raise LLMInvalidOutputError("The model did not give a JSON object.")
		outputs = {}
		for key in keys:
			value = answer.get(key)
			allowed = KEY_SCHEMAS[key].get("enum")
			if not isinstance(value, str) or not value.strip() or (allowed and value not in allowed):
				raise LLMInvalidOutputError(f"The model did not give a valid value for the key {key}.")
			outputs[key] = value.strip()
		return outputs

	# Reads one prompt file for each use case. A missing version or file stops the service at start.
	@staticmethod
	def _load_prompts(version: str) -> dict[str, str]:
		folder = PROMPTS / version
		missing = [use_case for use_case in USE_CASES if not (folder / f"{use_case}.txt").is_file()]
		if missing:
			raise ServiceError(
				500, "unknown_prompt_version", f"prompts/{version} has no prompt for: {', '.join(missing)}."
			)
		return {use_case: (folder / f"{use_case}.txt").read_text(encoding="utf-8") for use_case in USE_CASES}


# The providers that the service knows, by name.
PROVIDERS: dict[str, type[Provider]] = {
	DeterministicProvider.name: DeterministicProvider,
	OllamaProvider.name: OllamaProvider,
}


def create_provider(name: str) -> Provider:
	"""Creates the provider that AI_PROVIDER names. An unknown name stops the service at start."""
	if name not in PROVIDERS:
		raise ServiceError(500, "unknown_provider", f"AI_PROVIDER must be one of: {', '.join(PROVIDERS)}.")
	return PROVIDERS[name]()
