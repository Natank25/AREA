##
## EPITECH PROJECT, 2026
## Area
## File description:
## providers
##
import re
from abc import ABC, abstractmethod
from typing import Any

from app.errors import ServiceError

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


# The providers that the service knows, by name. The Ollama provider comes in a later step.
PROVIDERS: dict[str, type[Provider]] = {
	DeterministicProvider.name: DeterministicProvider,
}


def create_provider(name: str) -> Provider:
	"""Creates the provider that AI_PROVIDER names. An unknown name stops the service at start."""
	if name not in PROVIDERS:
		raise ServiceError(500, "unknown_provider", f"AI_PROVIDER must be one of: {', '.join(PROVIDERS)}.")
	return PROVIDERS[name]()
