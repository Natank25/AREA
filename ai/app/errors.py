##
## EPITECH PROJECT, 2026
## Area
## File description:
## errors
##

# Taken from SensAI (src/llm/errors.py), MIT license. See NOTICE.md.
# The provider errors stay as in SensAI. LLMInvalidOutputError and ServiceError are new.


class LLMError(Exception):
	"""Base error for a model request."""


class LLMUnreachableError(LLMError):
	"""The model server could not be reached."""


class LLMModelNotFoundError(LLMError):
	"""The requested model is not available on the server."""


class LLMTimeoutError(LLMError):
	"""The model server did not answer in time."""


class LLMInvalidOutputError(LLMError):
	"""The model answered, but the answer does not give the declared keys."""


class ServiceError(Exception):
	"""An error that the service sends back with a code of the contract."""

	def __init__(self, status: int, code: str, message: str) -> None:
		super().__init__(message)
		self.status = status
		self.code = code
		self.message = message


# The status and the code of the contract for each provider error.
PROVIDER_ERRORS: dict[type[LLMError], tuple[int, str]] = {
	LLMUnreachableError: (502, "provider_unreachable"),
	LLMModelNotFoundError: (502, "model_not_found"),
	LLMTimeoutError: (504, "provider_timeout"),
	LLMInvalidOutputError: (502, "invalid_output"),
}
