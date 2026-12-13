from datetime import date
from decimal import Decimal
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, model_validator


Money = str
Currency = Literal["VND", "USD"]


class StrictModel(BaseModel):
    model_config = ConfigDict(extra="forbid")


class Period(StrictModel):
    start: date
    end: date

    @model_validator(mode="after")
    def valid_bounds(self):
        if self.end < self.start:
            raise ValueError("period end must not precede start")
        return self


class Baseline(StrictModel):
    monthCount: int = Field(ge=0, le=3)
    income: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")


class CategoryAggregate(StrictModel):
    reference: str = Field(min_length=1, max_length=32)
    personalIncome: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")
    personalSpending: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")
    groupSpending: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")
    personalBudgetLimit: Money | None = Field(
        default=None, pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$"
    )
    baselineAverage: Money | None = Field(
        default=None, pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$"
    )


class GoalAggregate(StrictModel):
    reference: str = Field(min_length=1, max_length=32)
    targetAmount: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")
    savedAmount: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")
    targetDate: date | None = None


class AnalysisInput(StrictModel):
    schemaVersion: Literal[1]
    period: Period
    currency: Currency
    baseline: Baseline
    categories: list[CategoryAggregate] = Field(max_length=100)
    goals: list[GoalAggregate] = Field(max_length=100)

    @model_validator(mode="after")
    def validate_unique_references(self):
        refs = [item.reference for item in self.categories]
        goal_refs = [item.reference for item in self.goals]
        if len(set(refs)) != len(refs) or len(set(goal_refs)) != len(goal_refs):
            raise ValueError("references must be unique within their collection")
        scale = 0 if self.currency == "VND" else 2
        for item in self.categories:
            for value in item.model_dump(exclude={"reference"}).values():
                if value is not None and Decimal(value).as_tuple().exponent < -scale:
                    raise ValueError(f"{self.currency} amount has excessive precision")
        for item in self.goals:
            for value in (item.targetAmount, item.savedAmount):
                if Decimal(value).as_tuple().exponent < -scale:
                    raise ValueError(f"{self.currency} amount has excessive precision")
        if Decimal(self.baseline.income).as_tuple().exponent < -scale:
            raise ValueError(f"{self.currency} amount has excessive precision")
        return self


class Anomaly(StrictModel):
    categoryReference: str
    explanation: str = Field(min_length=1, max_length=1000)
    reasonCode: Literal["OVER_BUDGET", "ABOVE_BASELINE"]


class BudgetSuggestion(StrictModel):
    categoryReference: str
    suggestedLimit: Money = Field(pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$")
    explanation: str = Field(min_length=1, max_length=1000)


class GoalAssessment(StrictModel):
    goalReference: str
    status: Literal["ON_TRACK", "SLIGHTLY_BEHIND", "BEHIND", "NO_DEADLINE"]
    explanation: str = Field(min_length=1, max_length=1000)


class AnalysisCandidate(StrictModel):
    summary: str = Field(min_length=1, max_length=4000)
    anomalies: list[Anomaly] = Field(max_length=100)
    budgetSuggestions: list[BudgetSuggestion] = Field(max_length=100)
    savingsReserve: Money | None = Field(
        default=None, pattern=r"^(0|[1-9][0-9]*)(\.[0-9]{1,2})?$"
    )
    goalAssessments: list[GoalAssessment] = Field(max_length=100)


def validate_candidate_references(
    payload: AnalysisInput, candidate: AnalysisCandidate
) -> AnalysisCandidate:
    categories = {item.reference for item in payload.categories}
    goals = {item.reference for item in payload.goals}
    if any(item.categoryReference not in categories for item in candidate.anomalies):
        raise ValueError("candidate contains an unknown category reference")
    if any(item.categoryReference not in categories for item in candidate.budgetSuggestions):
        raise ValueError("candidate contains an unknown category reference")
    if any(item.goalReference not in goals for item in candidate.goalAssessments):
        raise ValueError("candidate contains an unknown goal reference")
    scale = 0 if payload.currency == "VND" else 2
    amounts = [item.suggestedLimit for item in candidate.budgetSuggestions]
    if candidate.savingsReserve is not None:
        amounts.append(candidate.savingsReserve)
    if any(Decimal(value).as_tuple().exponent < -scale for value in amounts):
        raise ValueError(f"{payload.currency} amount has excessive precision")
    return candidate
