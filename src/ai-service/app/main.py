import json
import logging
import os
import re

import httpx
from fastapi import FastAPI, Header, HTTPException, Request

from .bank_parser import (
    BankNotificationParseRequest,
    BankNotificationParseResponse,
    parse_bank_notification,
)
from .schemas import (
    AnalysisCandidate,
    AnalysisInput,
    validate_candidate_references,
)

app = FastAPI(title="FinSync Internal Analysis Service")
logger = logging.getLogger("finsync.ai")
_CODE_FENCE_RE = re.compile(r"^```(?:json)?\s*|\s*```$", re.IGNORECASE)

_ANALYSIS_SCHEMA_INSTRUCTIONS = """Return ONLY a single JSON object with EXACTLY these 5 top-level keys (no extra keys like schemaVersion, period, or currency, and no markdown):
{
  "summary": "<concise 2-4 sentence summary string, 1..800 chars>",
  "anomalies": [
    {
      "categoryReference": "<exact C* reference from categories>",
      "reasonCode": "OVER_BUDGET" or "ABOVE_BASELINE",
      "explanation": "<short explanation string, 1..1000 chars>"
    }
  ],
  "budgetSuggestions": [
    {
      "categoryReference": "<exact C* reference of an EXPENSE category ONLY (personalIncome must be '0')>",
      "suggestedLimit": "<positive numeric string matching currency precision>",
      "explanation": "<short explanation string, 1..1000 chars>"
    }
  ],
  "savingsReserve": "<non-negative numeric string or null>",
  "goalAssessments": [
    {
      "goalReference": "<exact G* reference from input goals, or [] if goals is empty>",
      "status": "ON_TRACK" | "SLIGHTLY_BEHIND" | "BEHIND" | "NO_DEADLINE",
      "explanation": "<short explanation string, 1..1000 chars>"
    }
  ]
}
Strict validation rules:
1. For VND, suggestedLimit and savingsReserve MUST be integer strings without decimals (e.g. "4500000"). For USD, use up to 2 decimal places.
2. In anomalies: include "OVER_BUDGET" ONLY when personalBudgetLimit is present (> 0) and (personalSpending + groupSpending) > personalBudgetLimit; include "ABOVE_BASELINE" ONLY when baselineAverage is present (> 0) and (personalSpending + groupSpending) > 1.30 * baselineAverage. Never duplicate a (categoryReference, reasonCode) pair.
3. In budgetSuggestions: suggest budgets ONLY for expense categories (where personalIncome == "0"), no duplicate categoryReference, and keep total suggestedLimit + savingsReserve within baseline income.
4. Use ONLY references listed in categories and goals. Do not invent numbers or guarantee financial returns."""


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


def _verify_service_token(x_service_token: str | None) -> None:
    expected = os.getenv("FINSYNC_SERVICE_KEY")
    if not expected or not x_service_token or x_service_token != expected:
        raise HTTPException(status_code=401, detail="Invalid service token")


def _strip_json_fences(raw_text: str) -> str:
    cleaned = raw_text.strip()
    if cleaned.startswith("```"):
        cleaned = _CODE_FENCE_RE.sub("", cleaned).strip()
    return cleaned


def _call_provider(payload: AnalysisInput) -> AnalysisCandidate:
    endpoint = os.getenv("FINSYNC_AI_PROVIDER_URL")
    api_key = os.getenv("FINSYNC_AI_API_KEY")
    model = os.getenv("FINSYNC_AI_MODEL", "gpt-4o-mini")
    if not endpoint or not api_key:
        raise HTTPException(status_code=503, detail="Analysis provider is not configured")

    prompt = (
        f"{_ANALYSIS_SCHEMA_INSTRUCTIONS}\n\n"
        "Financial aggregates input JSON:\n"
        + json.dumps(payload.model_dump(mode="json"), separators=(",", ":"))
    )
    try:
        with httpx.Client(timeout=20.0) as client:
            response = client.post(
                endpoint,
                headers={"Authorization": f"Bearer {api_key}"},
                json={
                    "model": model,
                    "response_format": {"type": "json_object"},
                    "messages": [
                        {
                            "role": "system",
                            "content": (
                                "You are FinSync AI Financial Advisor. "
                                "Output only a single valid JSON object matching the 5 requested keys with no markdown."
                            ),
                        },
                        {"role": "user", "content": prompt},
                    ],
                },
            )
            response.raise_for_status()
            content = response.json()["choices"][0]["message"]["content"]
            return AnalysisCandidate.model_validate_json(_strip_json_fences(content))
    except HTTPException:
        raise
    except httpx.HTTPStatusError as exc:
        logger.warning(
            "AI provider HTTP %s: %s",
            exc.response.status_code,
            exc.response.text[:400],
        )
        raise HTTPException(status_code=503, detail="Analysis provider is unavailable") from exc
    except Exception as exc:
        logger.warning("AI provider call failed (%s): %s", type(exc).__name__, str(exc)[:400])
        raise HTTPException(status_code=503, detail="Analysis provider is unavailable") from exc


@app.post(
    "/internal/v1/analyses",
    response_model=AnalysisCandidate,
    operation_id="generateFinancialAnalysis",
    openapi_extra={"security": [{"serviceToken": []}]},
    responses={
        401: {"description": "Invalid service token"},
        422: {"description": "Input is invalid or insufficient for analysis"},
        429: {"description": "Provider/service request limit reached"},
        503: {"description": "Provider unavailable or timed out"},
    },
)
def analyze(
    payload: AnalysisInput,
    request: Request,
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> AnalysisCandidate:
    _verify_service_token(x_service_token)

    provider = getattr(request.app.state, "analysis_provider", _call_provider)
    try:
        candidate = provider(payload)
        if not isinstance(candidate, AnalysisCandidate):
            candidate = AnalysisCandidate.model_validate(candidate)
        return validate_candidate_references(payload, candidate)
    except HTTPException:
        raise
    except Exception as exc:
        logger.warning("AI candidate validation failed (%s): %s", type(exc).__name__, str(exc)[:400])
        raise HTTPException(status_code=503, detail="Analysis provider returned invalid output") from exc


@app.post(
    "/internal/v1/notifications/parse",
    response_model=BankNotificationParseResponse,
    operation_id="parseBankNotification",
    openapi_extra={"security": [{"serviceToken": []}]},
    responses={
        401: {"description": "Invalid service token"},
        422: {"description": "Input payload is invalid"},
    },
)
def parse_notification(
    payload: BankNotificationParseRequest,
    x_service_token: str | None = Header(default=None, alias="X-Service-Token"),
) -> BankNotificationParseResponse:
    _verify_service_token(x_service_token)
    return parse_bank_notification(payload)


def _custom_openapi():
    if app.openapi_schema:
        return app.openapi_schema
    from fastapi.openapi.utils import get_openapi

    schema = get_openapi(
        title=app.title,
        version="1.0.0",
        routes=app.routes,
    )
    schema.setdefault("components", {}).setdefault("securitySchemes", {})["serviceToken"] = {
        "type": "apiKey",
        "in": "header",
        "name": "X-Service-Token",
    }
    app.openapi_schema = schema
    return app.openapi_schema


app.openapi = _custom_openapi
