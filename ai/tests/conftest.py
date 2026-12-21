##
## EPITECH PROJECT, 2026
## Area
## File description:
## conftest
##

import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture
def client() -> TestClient:
	return TestClient(app)
