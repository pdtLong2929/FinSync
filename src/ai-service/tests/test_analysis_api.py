import pytest
import yaml
from pathlib import Path
from fastapi.testclient import TestClient

from app.main import app
from app.schemas import AnalysisCandidate


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setenv("FINSYNC_SERVICE_KEY", "test-service-token")
    app.state.analysis_provider = lambda payload: AnalysisCandidate(
        summary="Spending remained within the available budget.",
        anomalies=[],
        budgetSuggestions=[],
        savingsReserve=None,
        goalAssessments=[],
    )
    with TestClient(app) as test_client:
        yield test_client
    del app.state.analysis_provider


def valid_payload():
    return {
        "schemaVersion": 1,
        "period": {"start": "2026-11-01", "end": "2026-11-30"},
        "currency": "VND",
        "baseline": {"monthCount": 2, "income": "5000000"},
        "categories": [
            {
                "reference": "C1",
                "personalIncome": "0",
                "personalSpending": "100000",
                "groupSpending": "20000",
                "personalBudgetLimit": "150000",
                "baselineAverage": "80000",
            }
        ],
        "goals": [],
    }


def test_requires_service_authentication(client):
    response = client.post("/internal/v1/analyses", json=valid_payload())
    assert response.status_code == 401


def test_validates_aggregates_and_returns_candidate_without_sensitive_fields(client):
    payload = valid_payload()
    response = client.post(
        "/internal/v1/analyses",
        json=payload,
        headers={"X-Service-Token": "test-service-token"},
    )

    assert response.status_code == 200
    assert response.json()["summary"]
    assert "notes" not in response.request.content.decode()
    assert "user_id" not in response.request.content.decode()


def test_rejects_identity_and_free_text_fields(client):
    payload = valid_payload() | {"user_id": "42", "notes": "private"}
    response = client.post(
        "/internal/v1/analyses",
        json=payload,
        headers={"X-Service-Token": "test-service-token"},
    )
    assert response.status_code == 422


def test_rejects_currency_precision_mismatch(client):
    payload = valid_payload()
    payload["categories"][0]["personalSpending"] = "1.25"
    response = client.post(
        "/internal/v1/analyses",
        json=payload,
        headers={"X-Service-Token": "test-service-token"},
    )
    assert response.status_code == 422


def test_provider_failure_returns_service_unavailable(client):
    app.state.analysis_provider = lambda payload: (_ for _ in ()).throw(RuntimeError("offline"))
    response = client.post(
        "/internal/v1/analyses",
        json=valid_payload(),
        headers={"X-Service-Token": "test-service-token"},
    )
    assert response.status_code == 503


def test_rejects_unknown_provider_references(client):
    app.state.analysis_provider = lambda payload: AnalysisCandidate(
        summary="Invalid candidate",
        anomalies=[
            {
                "categoryReference": "not-in-request",
                "explanation": "Unknown ref",
                "reasonCode": "ABOVE_BASELINE",
            }
        ],
        budgetSuggestions=[],
        goalAssessments=[],
    )
    response = client.post(
        "/internal/v1/analyses",
        json=valid_payload(),
        headers={"X-Service-Token": "test-service-token"},
    )
    assert response.status_code == 503


def test_generated_openapi_matches_internal_contract():
    contract_path = (
        Path(__file__).resolve().parents[3]
        / "specs"
        / "002-client-finance"
        / "contracts"
        / "ai-service.openapi.yaml"
    )
    contract = yaml.safe_load(contract_path.read_text(encoding="utf-8"))
    generated = app.openapi()

    for path, path_item in contract["paths"].items():
        generated_path = generated["paths"][path]
        for method, operation in path_item.items():
            generated_operation = generated_path[method]
            assert generated_operation["operationId"] == operation["operationId"]
            assert set(operation["responses"]).issubset(generated_operation["responses"])
            assert generated_operation["security"] == [{"serviceToken": []}]

    assert generated["components"]["securitySchemes"]["serviceToken"] == {
        "type": "apiKey",
        "in": "header",
        "name": "X-Service-Token",
    }
    for schema_name in ("AnalysisInput", "AnalysisCandidate"):
        expected = contract["components"]["schemas"][schema_name]
        actual = generated["components"]["schemas"][schema_name]
        assert set(actual["required"]) == set(expected["required"])
        assert set(actual["properties"]) == set(expected["properties"])
