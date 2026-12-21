##
## EPITECH PROJECT, 2026
## Area
## File description:
## test_contract
##

# These tests fail when the code and ai/openapi.yaml do not agree.
from pathlib import Path

import pytest
import yaml
from fastapi.routing import APIRoute
from jsonschema import Draft202012Validator

from app.main import app

CONTRACT = yaml.safe_load((Path(__file__).parent.parent / "openapi.yaml").read_text(encoding="utf-8"))


# Checks a value against a schema of the contract. An empty list means that the value is correct.
def schema_errors(schema: dict, value: object) -> list[str]:
	"""The errors of value against a schema of the contract, with its references."""
	validator = Draft202012Validator({**schema, "components": CONTRACT["components"]})
	return [error.message for error in validator.iter_errors(value)]


# Gives the schema of one answer of the contract. The test fails when the contract does not declare the status.
def response_schema(path: str, method: str, status: int) -> dict:
	responses = CONTRACT["paths"][path][method]["responses"]
	assert str(status) in responses, f"{method.upper()} {path} answers {status}, which the contract does not declare"
	return responses[str(status)]["content"]["application/json"]["schema"]


# Test: compare the routes of the code with the routes of the contract.
# Expected: the same routes. A route that only one side has makes the test fail.
def test_the_routes_are_the_routes_of_the_contract():
	routes = [route for route in app.routes if isinstance(route, APIRoute) and route.include_in_schema]
	code = {(route.path, method.lower()) for route in routes for method in route.methods}
	contract = {(path, method) for path, methods in CONTRACT["paths"].items() for method in methods}
	assert code == contract


REQUESTS = CONTRACT["paths"]["/v1/generate"]["post"]["requestBody"]["content"]["application/json"]["examples"]


# Test: send each example request of the contract.
# Expected: status 200 and an answer with the shape of the contract.
@pytest.mark.parametrize("name", REQUESTS)
def test_each_example_request_gives_a_response_of_the_contract(client, name):
	response = client.post("/v1/generate", json=REQUESTS[name]["value"])

	assert response.status_code == 200
	assert schema_errors(response_schema("/v1/generate", "post", 200), response.json()) == []


# Test: send each example request of the contract.
# Expected: the answer is exactly the example answer of the contract.
def test_the_answers_match_the_examples_of_the_contract(client):
	examples = CONTRACT["paths"]["/v1/generate"]["post"]["responses"]["200"]["content"]["application/json"]["examples"]
	for name, request in REQUESTS.items():
		assert client.post("/v1/generate", json=request["value"]).json() == examples[name]["value"]


# One request for each error code of the contract.
ERRORS = {
	"invalid_request": {"useCase": "classify"},
	"unknown_use_case": {"useCase": "translate", "input": "hi", "outputKeys": ["x"]},
	"empty_input": {"useCase": "classify", "input": "  ", "outputKeys": ["category"]},
	"input_too_large": {"useCase": "classify", "input": "a" * 10_001, "outputKeys": ["category"]},
	"undeclared_key": {"useCase": "classify", "input": "hi", "outputKeys": ["summary"]},
}


# Test: send one invalid request for each error code.
# Expected: status 422, the expected code, and the shape of the contract.
@pytest.mark.parametrize("code", ERRORS)
def test_each_error_has_the_status_and_the_shape_of_the_contract(client, code):
	response = client.post("/v1/generate", json=ERRORS[code])

	assert response.status_code == 422
	assert response.json()["code"] == code
	assert schema_errors(response_schema("/v1/generate", "post", 422), response.json()) == []


# Test: compare the size limit of the code with the limit of the contract.
# Expected: the same number.
def test_the_size_limit_is_the_limit_of_the_contract():
	from app.use_cases import MAX_INPUT

	assert CONTRACT["components"]["schemas"]["GenerateRequest"]["properties"]["input"]["maxLength"] == MAX_INPUT


# Test: call /v1/health.
# Expected: status 200 and an answer with the shape of the contract.
def test_health_has_the_shape_of_the_contract(client):
	response = client.get("/v1/health")

	assert response.status_code == 200
	assert schema_errors(response_schema("/v1/health", "get", 200), response.json()) == []


# Test: ask the service for its contract.
# Expected: the same text as ai/openapi.yaml.
def test_the_service_gives_its_contract(client):
	response = client.get("/v1/openapi.yaml")

	assert response.status_code == 200
	assert response.headers["content-type"].startswith("application/yaml")
	assert yaml.safe_load(response.text) == CONTRACT


# Test: open the Swagger page.
# Expected: the page reads the contract of the service.
def test_the_docs_page_reads_the_contract(client):
	response = client.get("/docs")

	assert response.status_code == 200
	assert "/v1/openapi.yaml" in response.text
