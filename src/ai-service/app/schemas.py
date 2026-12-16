from datetime import date
from decimal import Decimal
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, model_validator


Money = str
MONEY_PATTERN = r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$"
Currency = Literal["VND", "USD"]
CategoryType = Literal["INCOME", "EXPENSE"]
GoalStatus = Literal["ON_TRACK", "SLIGHTLY_BEHIND", "BEHIND", "NO_DEADLINE"]


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


def _validate_currency_scale(value: str, currency: Currency) -> None:
    scale = 0 if currency == "VND" else 2
    normalized = Decimal(value).normalize()
    exponent = normalized.as_tuple().exponent
    if isinstance(exponent, int) and exponent < -scale:
        raise ValueError(f"{currency} amount has excessive precision")


def _format_money_for_currency(value: str, currency: Currency) -> str:
    amount = Decimal(value)
    if currency == "VND":
        return str(int(amount))
    return f"{amount:.2f}"


class CategoryMetricInput(StrictModel):
    category_alias: str = Field(min_length=1, max_length=32)
    type: CategoryType
    personal_income: Money = Field(pattern=MONEY_PATTERN)
    personal_spending: Money = Field(pattern=MONEY_PATTERN)
    group_spending: Money = Field(pattern=MONEY_PATTERN)
    personal_budget_limit: Money | None = Field(default=None, pattern=MONEY_PATTERN)
    baseline_average: Money = Field(pattern=MONEY_PATTERN)


class GoalMetricInput(StrictModel):
    goal_alias: str = Field(min_length=1, max_length=32)
    target_amount: Money = Field(pattern=MONEY_PATTERN)
    saved_amount: Money = Field(pattern=MONEY_PATTERN)
    has_deadline: bool
    days_until_target: int | None = None


class AdvisoryAnalyzeRequest(StrictModel):
    """PII-free anonymized payload sent by FinSync Spring Boot backend."""

    schema_version: Literal[1]
    analysis_month: str = Field(pattern=r"^[0-9]{4}-(0[1-9]|1[0-2])$")
    period_start: date
    period_end: date
    currency_code: Currency
    baseline_month_count: int = Field(ge=0, le=3)
    limited_history: bool
    income_baseline: Money = Field(pattern=MONEY_PATTERN)
    categories: list[CategoryMetricInput] = Field(max_length=100)
    goals: list[GoalMetricInput] = Field(max_length=100)

    @model_validator(mode="after")
    def validate_bounds_and_uniqueness(self) -> "AdvisoryAnalyzeRequest":
        if self.period_end < self.period_start:
            raise ValueError("period_end must not precede period_start")
        cat_aliases = [item.category_alias for item in self.categories]
        goal_aliases = [item.goal_alias for item in self.goals]
        if len(set(cat_aliases)) != len(cat_aliases) or len(set(goal_aliases)) != len(goal_aliases):
            raise ValueError("aliases must be unique within their collection")

        _validate_currency_scale(self.income_baseline, self.currency_code)
        for item in self.categories:
            for amount in (
                item.personal_income,
                item.personal_spending,
                item.group_spending,
                item.personal_budget_limit,
                item.baseline_average,
            ):
                if amount is not None:
                    _validate_currency_scale(amount, self.currency_code)
        for item in self.goals:
            for amount in (item.target_amount, item.saved_amount):
                _validate_currency_scale(amount, self.currency_code)
        return self


class AnomalyItem(StrictModel):
    category_alias: str = Field(min_length=1, max_length=32)
    explanation: str = Field(min_length=1, max_length=1000)
    personal_spending: Money = Field(pattern=MONEY_PATTERN)
    group_spending: Money = Field(pattern=MONEY_PATTERN)
    baseline_average: Money = Field(pattern=MONEY_PATTERN)
    reason_code: str = Field(min_length=1, max_length=64)


class BudgetSuggestionItem(StrictModel):
    category_alias: str = Field(min_length=1, max_length=32)
    suggested_limit: Money = Field(pattern=MONEY_PATTERN)
    explanation: str = Field(min_length=1, max_length=1000)


class GoalAssessmentItem(StrictModel):
    goal_alias: str = Field(min_length=1, max_length=32)
    status: GoalStatus
    explanation: str = Field(min_length=1, max_length=1000)


class AdvisoryAnalyzeResponse(StrictModel):
    summary: str = Field(min_length=1, max_length=4000)
    anomalies: list[AnomalyItem] = Field(max_length=100)
    budget_suggestions: list[BudgetSuggestionItem] = Field(max_length=100)
    savings_reserve: Money | None = Field(default=None, pattern=MONEY_PATTERN)
    goal_assessments: list[GoalAssessmentItem] = Field(max_length=100)


def validate_and_ground_response(
    payload: AdvisoryAnalyzeRequest, candidate: AdvisoryAnalyzeResponse
) -> AdvisoryAnalyzeResponse:
    """Ensure LLM output only references known aliases, respects currency scale, and obeys BR-AI-04."""
    category_map = {item.category_alias: item for item in payload.categories}
    expense_aliases = {
        item.category_alias for item in payload.categories if item.type == "EXPENSE"
    }
    goal_aliases = {item.goal_alias for item in payload.goals}

    grounded_anomalies: list[AnomalyItem] = []
    for anomaly in candidate.anomalies:
        cat = category_map.get(anomaly.category_alias)
        if cat is None:
            raise ValueError("candidate contains an unknown category_alias in anomalies")
        _validate_currency_scale(anomaly.personal_spending, payload.currency_code)
        _validate_currency_scale(anomaly.group_spending, payload.currency_code)
        _validate_currency_scale(anomaly.baseline_average, payload.currency_code)
        # Ground spending metrics to authoritative backend aggregates to prevent LLM number drift.
        grounded_anomalies.append(
            AnomalyItem(
                category_alias=anomaly.category_alias,
                explanation=anomaly.explanation,
                personal_spending=_format_money_for_currency(
                    cat.personal_spending, payload.currency_code
                ),
                group_spending=_format_money_for_currency(
                    cat.group_spending, payload.currency_code
                ),
                baseline_average=_format_money_for_currency(
                    cat.baseline_average, payload.currency_code
                ),
                reason_code=anomaly.reason_code,
            )
        )

    seen_suggestions: set[str] = set()
    total_suggested = Decimal("0")
    normalized_suggestions: list[BudgetSuggestionItem] = []
    for suggestion in candidate.budget_suggestions:
        if suggestion.category_alias not in expense_aliases:
            raise ValueError("budget_suggestions must reference known EXPENSE category_alias")
        if suggestion.category_alias in seen_suggestions:
            raise ValueError("duplicate category_alias in budget_suggestions")
        seen_suggestions.add(suggestion.category_alias)
        _validate_currency_scale(suggestion.suggested_limit, payload.currency_code)
        total_suggested += Decimal(suggestion.suggested_limit)
        normalized_suggestions.append(
            BudgetSuggestionItem(
                category_alias=suggestion.category_alias,
                suggested_limit=_format_money_for_currency(
                    suggestion.suggested_limit, payload.currency_code
                ),
                explanation=suggestion.explanation,
            )
        )

    normalized_reserve: str | None = None
    if candidate.savings_reserve is not None:
        _validate_currency_scale(candidate.savings_reserve, payload.currency_code)
        total_suggested += Decimal(candidate.savings_reserve)
        normalized_reserve = _format_money_for_currency(
            candidate.savings_reserve, payload.currency_code
        )

    income_baseline = Decimal(payload.income_baseline)
    if income_baseline > 0 and total_suggested > income_baseline:
        raise ValueError("sum of suggested_limit and savings_reserve exceeds income_baseline")

    for assessment in candidate.goal_assessments:
        if assessment.goal_alias not in goal_aliases:
            raise ValueError("candidate contains an unknown goal_alias in goal_assessments")

    return AdvisoryAnalyzeResponse(
        summary=candidate.summary,
        anomalies=grounded_anomalies,
        budget_suggestions=normalized_suggestions,
        savings_reserve=normalized_reserve,
        goal_assessments=candidate.goal_assessments,
    )
