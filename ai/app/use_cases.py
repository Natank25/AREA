##
## EPITECH PROJECT, 2026
## Area
## File description:
## use_cases
##
from app.errors import ServiceError

# The keys that each use case publishes. A request may declare only these keys.
USE_CASES: dict[str, tuple[str, ...]] = {
	"classify": ("category",),
	"summarize": ("summary",),
}

# The size limit of the input, in characters. The contract gives the same limit.
MAX_INPUT = 10_000


def check(use_case: str, text: str, keys: list[str]) -> None:
	"""Refuses a request that the contract does not accept. The checks run in the order of the contract.

	The first check that fails gives the error. A dry run uses the same checks.
	"""
	if use_case not in USE_CASES:
		raise ServiceError(422, "unknown_use_case", f"The use case {use_case} does not exist.")
	if not text.strip():
		raise ServiceError(422, "empty_input", "The input is empty.")
	if len(text) > MAX_INPUT:
		raise ServiceError(422, "input_too_large", f"The input has more than {MAX_INPUT} characters.")
	if not keys or len(set(keys)) != len(keys):
		raise ServiceError(422, "invalid_request", "outputKeys must hold at least one key, each key once.")
	for key in keys:
		if key not in USE_CASES[use_case]:
			raise ServiceError(422, "undeclared_key", f"The use case {use_case} does not publish the key {key}.")
