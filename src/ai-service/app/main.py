import json
import os

import httpx
from fastapi import FastAPI, Header, HTTPException, Request

from .schemas import (
    AnalysisCandidate,
    AnalysisInput,
    validate_candidate_references,
)

app = FastAPI(title="FinSync Internal Analysis Service")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


def _call_provider(payload: AnalysisInput) -> AnalysisCandidate:
    endpoint = os.getenv("FINSYNC_AI_PROVIDER_URL")
    api_key = os.getenv("FINSYNC_AI_API_KEY")
    model = os.getenv("FINSYNC_AI_MODEL", "gpt-4o-mini")
    if not endpoint or not api_key:
        raise HTTPException(status_code=503, detail="Analysis provider is not configured")

    prompt = (
        "Analyze the financial aggregates below. Return only JSON matching the "
        "AnalysisCandidate schema. Do not invent references or numbers. "
        "Do not give financial guarantees. Flag spending above its budget or "
        "more than 30% above baseline average. "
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
                            "content": "Return one JSON object with no markdown.",
                        },
                        {"role": "user", "content": prompt},
                    ],
                },
            )
            response.raise_for_status()
            content = response.json()["choices"][0]["message"]["content"]
            return AnalysisCandidate.model_validate_json(content)
    except HTTPException:
        raise
    except Exception as exc:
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
    expected = os.getenv("FINSYNC_SERVICE_KEY")
    if not expected or not x_service_token or x_service_token != expected:
        raise HTTPException(status_code=401, detail="Invalid service token")

    provider = getattr(request.app.state, "analysis_provider", _call_provider)
    try:
        candidate = provider(payload)
        if not isinstance(candidate, AnalysisCandidate):
            candidate = AnalysisCandidate.model_validate(candidate)
        return validate_candidate_references(payload, candidate)
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=503, detail="Analysis provider returned invalid output") from exc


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
