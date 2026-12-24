import hmac
import json
import os
from pathlib import Path
import re

import httpx
from fastapi import FastAPI, Header, HTTPException, Request

from .schemas import (
    AdvisoryAnalyzeRequest,
    AdvisoryAnalyzeResponse,
    validate_and_ground_response,
)

app = FastAPI(title="FinSync Internal AI Advisory Service", version="0.2.0")

_CODE_FENCE_RE = re.compile(r"^```(?:json)?\s*|\s*```$", re.IGNORECASE)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


def _build_prompt(payload: AdvisoryAnalyzeRequest) -> str:
    return (
        "Analyze the anonymized monthly financial aggregates below and return ONE JSON object "
        "matching the AdvisoryAnalyzeResponse schema.\n"
        "Strict rules:\n"
        "1. Use ONLY the exact category_alias and goal_alias values from the input.\n"
        "2. Do not invent numbers, categories, or goals; keep VND amounts as integer strings "
        "and USD amounts with at most 2 decimal places.\n"
        "3. Flag anomalies with reason_code 'OVER_BUDGET' if personal_spending > personal_budget_limit, "
        "or 'ABOVE_BASELINE' if baseline_average > 0 and personal_spending > 1.30 * baseline_average.\n"
        "4. Only suggest budgets in budget_suggestions for EXPENSE categories, at most once per category_alias. "
        "If income_baseline > 0, the sum of all suggested_limit values plus savings_reserve MUST NOT exceed income_baseline.\n"
        "5. For each goal in goals, set status to one of ON_TRACK, SLIGHTLY_BEHIND, BEHIND, or NO_DEADLINE.\n"
       "6. Provide concise, practical advice with no financial guarantees.\n"
"7. Return ONLY fields defined by the output JSON schema. Do not add extra fields.\n"
"8. Use explanation, never rationale. Always include required array fields, even when empty.\n"
"Output JSON schema:\n"
+ json.dumps(
    AdvisoryAnalyzeResponse.model_json_schema(),
    separators=(",", ":")
)
+ "\nInput JSON:\n"
+ json.dumps(payload.model_dump(mode="json"), separators=(",", ":"))
    )


def _strip_json_fences(raw_text: str) -> str:
    cleaned = raw_text.strip()
    if cleaned.startswith("```"):
        cleaned = _CODE_FENCE_RE.sub("", cleaned).strip()
    return cleaned


def _call_openai_compatible(
    endpoint: str, api_key: str, model: str, prompt: str
) -> AdvisoryAnalyzeResponse:
    with httpx.Client(timeout=25.0) as client:
        response = client.post(
            endpoint,
            headers={"Authorization": f"Bearer {api_key}"},
            json={
                "model": model,
                "response_format": {"type": "json_object"},
                "messages": [
                    {
                        "role": "system",
                        "content": "Return one valid JSON object with no markdown.",
                    },
                    {"role": "user", "content": prompt},
                ],
            },
        )
        response.raise_for_status()
        content = response.json()["choices"][0]["message"]["content"]
        return AdvisoryAnalyzeResponse.model_validate_json(_strip_json_fences(content))


def _call_gemini(api_key: str, model: str, prompt: str) -> AdvisoryAnalyzeResponse:
    endpoint = (
        f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
    )
    with httpx.Client(timeout=25.0) as client:
        response = client.post(
            endpoint,
            headers={"x-goog-api-key": api_key},
            json={
                "contents": [{"role": "user", "parts": [{"text": prompt}]}],
                "generationConfig": {"responseMimeType": "application/json"},
            },
        )
        response.raise_for_status()
        candidates = response.json()["candidates"]
        parts = candidates[0]["content"]["parts"]
        content = "".join(part.get("text", "") for part in parts)
        return AdvisoryAnalyzeResponse.model_validate_json(_strip_json_fences(content))


def _read_secret_file(path_str: str) -> str:
    try:
        path = Path(path_str)
        if path.is_file():
            return path.read_text(encoding="utf-8").strip()
    except OSError:
        return ""
    return ""


def _resolve_expected_token() -> str:
    env_token = (
        os.getenv("AI_SERVICE_TOKEN") or os.getenv("FINSYNC_SERVICE_KEY") or ""
    ).strip()
    if env_token:
        return env_token
    secret_file = os.getenv("AI_SERVICE_TOKEN_FILE", "/run/finsync/AI_SERVICE_TOKEN")
    return _read_secret_file(secret_file)


def _call_provider(payload: AdvisoryAnalyzeRequest) -> AdvisoryAnalyzeResponse:
    openai_url = os.getenv("FINSYNC_AI_PROVIDER_URL", "").strip()
    openai_key = os.getenv("FINSYNC_AI_API_KEY", "").strip()
    gemini_key = (
        os.getenv("GEMINI_API_KEY") or os.getenv("AI_SERVICE_KEY") or ""
    ).strip()

    if not (openai_url and openai_key) and not gemini_key:
        raise HTTPException(status_code=503, detail="Analysis provider is not configured")

    prompt = _build_prompt(payload)
    try:
        if openai_url and openai_key:
            model = os.getenv("FINSYNC_AI_MODEL", "gpt-4o-mini").strip() or "gpt-4o-mini"
            return _call_openai_compatible(openai_url, openai_key, model, prompt)
        gemini_model = os.getenv("GEMINI_MODEL", "gemini-2.5-flash").strip() or "gemini-2.5-flash"
        return _call_gemini(gemini_key, gemini_model, prompt)
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=503, detail="Analysis provider is unavailable") from exc


@app.post(
    "/api/v1/advisory/analyze",
    response_model=AdvisoryAnalyzeResponse,
    operation_id="analyzeFinancialAdvisory",
    openapi_extra={"security": [{"internalToken": []}]},
    responses={
        401: {"description": "Invalid internal service token"},
        422: {"description": "Input is invalid or contains disallowed fields"},
        503: {"description": "Provider unavailable or returned invalid output"},
    },
)
def analyze(
    payload: AdvisoryAnalyzeRequest,
    request: Request,
    x_internal_token: str | None = Header(default=None, alias="X-Internal-Token"),
) -> AdvisoryAnalyzeResponse:
    expected = _resolve_expected_token()
    if not expected or not x_internal_token or not hmac.compare_digest(x_internal_token, expected):
        raise HTTPException(status_code=401, detail="Invalid internal service token")

    provider = getattr(request.app.state, "analysis_provider", _call_provider)
    try:
        candidate = provider(payload)
        if not isinstance(candidate, AdvisoryAnalyzeResponse):
            candidate = AdvisoryAnalyzeResponse.model_validate(candidate)
        return validate_and_ground_response(payload, candidate)
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(
            status_code=503, detail="Analysis provider returned invalid output"
        ) from exc


def _custom_openapi():
    if app.openapi_schema:
        return app.openapi_schema
    from fastapi.openapi.utils import get_openapi

    schema = get_openapi(
        title=app.title,
        version=app.version,
        routes=app.routes,
    )
    schema.setdefault("components", {}).setdefault("securitySchemes", {})["internalToken"] = {
        "type": "apiKey",
        "in": "header",
        "name": "X-Internal-Token",
    }
    app.openapi_schema = schema
    return app.openapi_schema


app.openapi = _custom_openapi
