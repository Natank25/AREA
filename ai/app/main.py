##
## EPITECH PROJECT, 2026
## Area
## File description:
## main
##
import logging
import os
from pathlib import Path
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.openapi.docs import get_swagger_ui_html
from fastapi.responses import HTMLResponse, JSONResponse, Response
from pydantic import BaseModel, ConfigDict, Field

from app.errors import PROVIDER_ERRORS, LLMError, ServiceError
from app.providers import create_provider
from app.use_cases import check

# The contract is ai/openapi.yaml. The service serves this file. FastAPI does not make a second description.
CONTRACT = Path(__file__).resolve().parent.parent / "openapi.yaml"
app = FastAPI(title="AREA AI service", openapi_url=None, docs_url=None, redoc_url=None)


# Docker Compose calls /v1/health every 10 seconds. These calls do not go in the logs.
class HealthLogFilter(logging.Filter):
	def filter(self, record: logging.LogRecord) -> bool:
		return not (isinstance(record.args, tuple) and len(record.args) > 2 and record.args[2] == "/v1/health")


logging.getLogger("uvicorn.access").addFilter(HealthLogFilter())
# The service makes one provider at start. Without AI_PROVIDER, it uses the deterministic provider.
provider = create_provider(os.environ.get("AI_PROVIDER", "deterministic"))


# The body of POST /v1/generate.
# "extra=forbid": an unknown field makes the request invalid.
class GenerateRequest(BaseModel):
	model_config = ConfigDict(extra="forbid", populate_by_name=True)

	use_case: str = Field(alias="useCase")
	input: str
	output_keys: list[str] = Field(alias="outputKeys")
	dry_run: bool = Field(default=False, alias="dryRun")


# The answer of POST /v1/generate. "request" has a value only for a dry run.
class GenerateResponse(BaseModel):
	outputs: dict[str, str]
	provider: str
	request: dict[str, Any] | None


# Makes an error answer with the shape of the contract: a code and a message.
def error(status: int, code: str, message: str) -> JSONResponse:
	return JSONResponse(status_code=status, content={"code": code, "message": message})


@app.exception_handler(ServiceError)
def service_error(_: Request, failure: ServiceError) -> JSONResponse:
	return error(failure.status, failure.code, failure.message)


# A provider error: PROVIDER_ERRORS gives the status and the code.
# An error that is not in the table is a 502.
@app.exception_handler(LLMError)
def provider_error(_: Request, failure: LLMError) -> JSONResponse:
	status, code = PROVIDER_ERRORS.get(type(failure), (502, "provider_unreachable"))
	return error(status, code, str(failure) or "The provider failed.")


# A body that does not have the shape of the contract: wrong JSON, missing or unknown field.
@app.exception_handler(RequestValidationError)
def invalid_body(_: Request, failure: RequestValidationError) -> JSONResponse:
	fields = ", ".join(".".join(str(part) for part in item["loc"][1:]) or "body" for item in failure.errors())
	return error(422, "invalid_request", f"The request body is not valid: {fields}.")


# Runs one use case on a text. The checks run first, then the provider gives the values.
@app.post("/v1/generate", response_model=GenerateResponse)
def generate(body: GenerateRequest) -> GenerateResponse:
	# A dry run checks the request in the same way, but it does not call the provider.
	check(body.use_case, body.input, body.output_keys)
	if body.dry_run:
		request = provider.request(body.use_case, body.input, body.output_keys)
		return GenerateResponse(outputs={}, provider=provider.name, request=request)
	outputs = provider.generate(body.use_case, body.input, body.output_keys)
	return GenerateResponse(outputs=outputs, provider=provider.name, request=None)


# Tells that the service runs, and who answers: the provider, and for a real model the model and the prompt version.
# Docker Compose calls it. The server reads it for the key of its cache.
@app.get("/v1/health")
def health() -> dict[str, str]:
	return {"status": "ok", **provider.identity()}


# Gives the contract. The server can read it to find a change.
@app.get("/v1/openapi.yaml")
def contract() -> Response:
	return Response(CONTRACT.read_text(encoding="utf-8"), media_type="application/yaml")


# A page to read the contract in a browser. It is not part of the contract.
@app.get("/docs", include_in_schema=False)
def docs() -> HTMLResponse:
	return get_swagger_ui_html(openapi_url="/v1/openapi.yaml", title="AREA AI service")
