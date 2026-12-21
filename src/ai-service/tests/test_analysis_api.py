import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.schemas import AdvisoryAnalyzeResponse


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_TOKEN", "test-internal-token")
    app.state.analysis_provider = lambda payload: AdvisoryAnalyzeResponse(
        summary="Spending remained within your baseline.",
        anomalies=[
            {
                "category_alias": "CAT_1",
                "explanation": "Exceeded your budget limit.",
                "personal_spending": "4000000",
                "group_spending": "500000",
                "baseline_average": "3000000",
                "reason_code": "OVER_BUDGET",
            }
        ],
        budget_suggestions=[
            {
                "category_alias": "CAT_1",
                "suggested_limit": "3200000",
                "explanation": "Keep food spending close to your 3-month baseline.",
            }
        ],
        savings_reserve="2000000",
        goal_assessments=[
            {
                "goal_alias": "GOAL_1",
                "status": "BEHIND",
                "explanation": "Increase monthly contributions to meet your target date.",
            }
        ],
    )
    with TestClient(app) as test_client:
        yield test_client
    del app.state.analysis_provider


def valid_payload():
    return {
        "schema_version": 1,
        "analysis_month": "2026-12",
        "period_start": "2026-11-01",
        "period_end": "2026-11-30",
        "currency_code": "VND",
        "baseline_month_count": 2,
        "limited_history": True,
        "income_baseline": "10000000",
        "categories": [
            {
                "category_alias": "CAT_1",
                "type": "EXPENSE",
                "personal_income": "0",
                "personal_spending": "4000000",
                "group_spending": "500000",
                "personal_budget_limit": "3500000",
                "baseline_average": "3000000",
            },
            {
                "category_alias": "CAT_2",
                "type": "INCOME",
                "personal_income": "10000000",
                "personal_spending": "0",
                "group_spending": "0",
                "personal_budget_limit": None,
                "baseline_average": "0",
            },
        ],
        "goals": [
            {
                "goal_alias": "GOAL_1",
                "target_amount": "20000000",
                "saved_amount": "5000000",
                "has_deadline": True,
                "days_until_target": 31,
            }
        ],
    }


def test_health_endpoint(client):
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_requires_internal_token(client):
    response = client.post("/api/v1/advisory/analyze", json=valid_payload())
    assert response.status_code == 401


def test_accepts_anonymized_payload_and_grounds_metrics(client):
    response = client.post(
        "/api/v1/advisory/analyze",
        json=valid_payload(),
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["summary"]
    assert body["anomalies"][0]["category_alias"] == "CAT_1"
    assert body["budget_suggestions"][0]["suggested_limit"] == "3200000"
    assert body["goal_assessments"][0]["status"] == "BEHIND"


def test_rejects_pii_and_extra_fields(client):
    payload = valid_payload() | {"user_id": "42", "notes": "private"}
    response = client.post(
        "/api/v1/advisory/analyze",
        json=payload,
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 422


def test_rejects_vnd_fractional_precision(client):
    payload = valid_payload()
    payload["categories"][0]["personal_spending"] = "100.25"
    response = client.post(
        "/api/v1/advisory/analyze",
        json=payload,
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 422


def test_accepts_backend_trailing_zero_decimals_for_vnd(client):
    payload = valid_payload()
    payload["income_baseline"] = "10000000.00"
    payload["categories"][0]["personal_income"] = "0.00"
    payload["categories"][0]["personal_spending"] = "4000000.00"
    payload["categories"][0]["group_spending"] = "500000.00"
    payload["categories"][0]["personal_budget_limit"] = "3500000.00"
    payload["categories"][0]["baseline_average"] = "3000000.00"
    payload["goals"][0]["target_amount"] = "20000000.00"
    payload["goals"][0]["saved_amount"] = "5000000.00"

    response = client.post(
        "/api/v1/advisory/analyze",
        json=payload,
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 200
    body = response.json()
    assert body["anomalies"][0]["personal_spending"] == "4000000"
    assert body["anomalies"][0]["baseline_average"] == "3000000"


def test_accepts_token_from_secret_file(client, monkeypatch, tmp_path):
    secret_file = tmp_path / "AI_SERVICE_TOKEN"
    secret_file.write_text("file-backed-secret-token\n", encoding="utf-8")
    monkeypatch.delenv("AI_SERVICE_TOKEN", raising=False)
    monkeypatch.delenv("FINSYNC_SERVICE_KEY", raising=False)
    monkeypatch.setenv("AI_SERVICE_TOKEN_FILE", str(secret_file))

    response = client.post(
        "/api/v1/advisory/analyze",
        json=valid_payload(),
        headers={"X-Internal-Token": "file-backed-secret-token"},
    )
    assert response.status_code == 200


def test_rejects_unknown_category_alias_from_provider(client):
    app.state.analysis_provider = lambda payload: AdvisoryAnalyzeResponse(
        summary="Invalid alias",
        anomalies=[],
        budget_suggestions=[
            {
                "category_alias": "CAT_999",
                "suggested_limit": "1000000",
                "explanation": "Unknown category.",
            }
        ],
        savings_reserve=None,
        goal_assessments=[],
    )
    response = client.post(
        "/api/v1/advisory/analyze",
        json=valid_payload(),
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 503


def test_rejects_budget_exceeding_income_baseline(client):
    app.state.analysis_provider = lambda payload: AdvisoryAnalyzeResponse(
        summary="Over income cap",
        anomalies=[],
        budget_suggestions=[
            {
                "category_alias": "CAT_1",
                "suggested_limit": "9000000",
                "explanation": "Too high.",
            }
        ],
        savings_reserve="2000000",
        goal_assessments=[],
    )
    response = client.post(
        "/api/v1/advisory/analyze",
        json=valid_payload(),
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 503


def test_rejects_suggestion_for_income_category(client):
    app.state.analysis_provider = lambda payload: AdvisoryAnalyzeResponse(
        summary="Invalid income suggestion",
        anomalies=[],
        budget_suggestions=[
            {
                "category_alias": "CAT_2",
                "suggested_limit": "1000000",
                "explanation": "Income cannot have an expense budget.",
            }
        ],
        savings_reserve=None,
        goal_assessments=[],
    )
    response = client.post(
        "/api/v1/advisory/analyze",
        json=valid_payload(),
        headers={"X-Internal-Token": "test-internal-token"},
    )
    assert response.status_code == 503


def test_gemini_adapter_sends_schema_and_parses_structured_reply(monkeypatch):
    import httpx
    from app.main import _build_prompt, _call_gemini
    from app.schemas import AdvisoryAnalyzeRequest

    def reply(self, endpoint, *, headers, json):
        assert endpoint.endswith("/models/test-model:generateContent")
        assert headers["x-goog-api-key"] == "test-key"
        prompt = json["contents"][0]["parts"][0]["text"]
        assert "CAT_1" in prompt and "suggested_limit" in prompt
        assert json["generationConfig"]["responseMimeType"] == "application/json"
        text = '{"summary":"Test reply","anomalies":[],"budget_suggestions":[],"goal_assessments":[]}'
        return httpx.Response(200, request=httpx.Request("POST", endpoint),
                              json={"candidates": [{"content": {"parts": [{"text": text}]}}]})

    monkeypatch.setattr(httpx.Client, "post", reply)
    prompt = _build_prompt(AdvisoryAnalyzeRequest.model_validate(valid_payload()))
    assert _call_gemini("test-key", "test-model", prompt).summary == "Test reply"
