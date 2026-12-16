import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture
def client(monkeypatch):
    monkeypatch.setenv("FINSYNC_SERVICE_KEY", "test-service-token")
    with TestClient(app) as test_client:
        yield test_client


def test_parse_bank_notification_requires_token(client):
    response = client.post(
        "/internal/v1/notifications/parse",
        json={"source": "VCB", "text": "TK 123456789 -150,000 VND giao dich cafe"},
    )
    assert response.status_code == 401


def test_parse_vnd_expense_excludes_balance_and_masks_account(client):
    response = client.post(
        "/internal/v1/notifications/parse",
        headers={"X-Service-Token": "test-service-token"},
        json={
            "source": "Vietcombank",
            "text": "SD TK 1029384756 -250,000 VND thanh toan Shopee Ma GD FT261209AB. So du: 15,000,000 VND",
        },
    )
    assert response.status_code == 200
    data = response.json()
    assert data["accepted"] is True
    assert data["direction"] == "EXPENSE"
    assert data["amount"] == "250000"
    assert data["currency"] == "VND"
    assert data["referenceCode"] == "FT261209AB"
    assert "1029384756" not in (data["suggestedNote"] or "")
    assert "****" in (data["suggestedNote"] or "")


def test_parse_vnd_income_and_usd_expense(client):
    inc = client.post(
        "/internal/v1/notifications/parse",
        headers={"X-Service-Token": "test-service-token"},
        json={
            "source": "TCB",
            "text": "Tai khoan nhan tien +5.000.000 VND luong thang 12. So du 20.000.000 VND",
        },
    )
    assert inc.status_code == 200
    assert inc.json()["accepted"] is True
    assert inc.json()["direction"] == "INCOME"
    assert inc.json()["amount"] == "5000000"

    usd = client.post(
        "/internal/v1/notifications/parse",
        headers={"X-Service-Token": "test-service-token"},
        json={
            "source": "Visa",
            "text": "Card transaction spent -$18.50 at Cloud Service. Balance: $400.00",
        },
    )
    assert usd.status_code == 200
    assert usd.json()["accepted"] is True
    assert usd.json()["direction"] == "EXPENSE"
    assert usd.json()["amount"] == "18.50"
    assert usd.json()["currency"] == "USD"


def test_filters_otp_messages(client):
    response = client.post(
        "/internal/v1/notifications/parse",
        headers={"X-Service-Token": "test-service-token"},
        json={
            "source": "BankOTP",
            "text": "Ma OTP xac thuc giao dich 150,000 VND la 839201.",
        },
    )
    assert response.status_code == 200
    data = response.json()
    assert data["accepted"] is False
    assert data["reason"] == "OTP_FILTERED"
    assert data["amount"] is None
