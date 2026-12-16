import re
import unicodedata
from decimal import Decimal
from typing import Literal

from pydantic import Field

from .schemas import StrictModel

_OTP_RE = re.compile(
    r"\b(otp|verification|xac thuc|ma bao mat|one[\s.-]?time[\s.-]?password|security code)\b"
)
_BALANCE_RE = re.compile(
    r"(?:\bso du(?:\s+kha dung|\s+hien tai|\s+tk)?\b|\bsd\s+kha dung\b|\bavailable balance\b|\bbalance\b|\bsd\s*:)"
)
_VND_AMOUNT_RE = re.compile(
    r"([+\-\u2212]?)\s*([0-9]+(?:[.,][0-9]+)*)\s*(?:vnd|vndong|vietnam dong|dong|\u0111|d)\b",
    re.IGNORECASE,
)
_USD_AMOUNT_RE = re.compile(
    r"([+\-\u2212]?)\s*(?:\$\s*([0-9]+(?:[.,][0-9]+)*)|([0-9]+(?:[.,][0-9]+)*)\s*usd\b)",
    re.IGNORECASE,
)
_EVENT_RE = re.compile(
    r"(giao dich|\bgd\b|bien dong|chuyen|thanh toan|ghi no|ghi co|debit|credit|"
    r"received|spent|paid|nhan|tru tien|cong tien|nap tien|rut tien)"
)
_OUTGOING_RE = re.compile(
    r"(chuyen tien|chuyen di|thanh toan|ghi no|debit|spent|paid|tru tien|rut tien)"
)
_INCOMING_RE = re.compile(
    r"(nhan tien|ghi co|credit|received|cong tien|nap tien)"
)
_REF_RE = re.compile(
    r"(?:ma gd|ma giao dich|transaction id|ref(?:erence)?|\bft)\s*[:#-]*\s*([a-z0-9]{6,40})",
    re.IGNORECASE,
)
_LONG_DIGITS_RE = re.compile(r"\b\d{6,}\b")


class BankNotificationParseRequest(StrictModel):
    source: str = Field(default="UNKNOWN", min_length=1, max_length=100)
    text: str = Field(min_length=1, max_length=8000)


class BankNotificationParseResponse(StrictModel):
    accepted: bool
    reason: str
    source: str
    direction: Literal["INCOME", "EXPENSE", "UNKNOWN"] = "UNKNOWN"
    amount: str | None = None
    currency: Literal["VND", "USD"] | None = None
    referenceCode: str | None = None
    suggestedNote: str | None = None


def _normalize_text(text: str) -> str:
    decomposed = unicodedata.normalize("NFD", text)
    without_marks = "".join(ch for ch in decomposed if unicodedata.category(ch) != "Mn")
    return (
        without_marks.replace("\u0111", "d")
        .replace("\u0110", "D")
        .lower()
    )


def _parse_vnd_integer(raw: str) -> str | None:
    candidate = raw.strip()
    if re.fullmatch(r"[0-9]+", candidate):
        value = int(candidate)
        return str(value) if 1 <= value <= 10_000_000_000_000 else None
    if re.fullmatch(r"[0-9]{1,3}(?:\.[0-9]{3})+", candidate):
        integer = candidate.replace(".", "")
    elif re.fullmatch(r"[0-9]{1,3}(?:,[0-9]{3})+", candidate):
        integer = candidate.replace(",", "")
    elif re.fullmatch(r"[0-9]{1,3}(?:,[0-9]{3})+\.00", candidate):
        integer = candidate.rsplit(".", 1)[0].replace(",", "")
    elif re.fullmatch(r"[0-9]{1,3}(?:\.[0-9]{3})+,00", candidate):
        integer = candidate.rsplit(",", 1)[0].replace(".", "")
    else:
        return None
    value = int(integer)
    return str(value) if 1 <= value <= 10_000_000_000_000 else None


def _parse_usd_decimal(raw: str) -> str | None:
    candidate = raw.strip().replace(",", "")
    if not re.fullmatch(r"[0-9]+(?:\.[0-9]{1,2})?", candidate):
        return None
    val = Decimal(candidate)
    if val <= 0 or val > Decimal("1000000000"):
        return None
    return f"{val:.2f}" if val != val.to_integral_value() else str(val.to_integral_value())


def parse_bank_notification(payload: BankNotificationParseRequest) -> BankNotificationParseResponse:
    plain = _normalize_text(payload.text)
    if _OTP_RE.search(plain):
        return BankNotificationParseResponse(
            accepted=False,
            reason="OTP_FILTERED",
            source=payload.source,
        )

    balance_match = _BALANCE_RE.search(plain)
    tx_segment = plain[: balance_match.start()] if balance_match else plain
    currency_segment = re.sub(r"(?<=\d)\s*\u0111\b", " vnd", tx_segment)

    vnd_matches = list(_VND_AMOUNT_RE.finditer(currency_segment))
    usd_matches = list(_USD_AMOUNT_RE.finditer(currency_segment))

    has_event_cue = bool(_EVENT_RE.search(tx_segment)) or (
        bool(re.search(r"\b(tai khoan|tk|account|acct)\b", tx_segment))
        and any(m.group(1) for m in vnd_matches + usd_matches)
    )
    if not has_event_cue or (not vnd_matches and not usd_matches):
        return BankNotificationParseResponse(
            accepted=False,
            reason="NO_TRANSACTION_AMOUNT",
            source=payload.source,
        )

    parsed_amount: str | None = None
    parsed_currency: Literal["VND", "USD"] | None = None
    signs: set[str] = set()

    if len(vnd_matches) == 1 and not usd_matches:
        m = vnd_matches[0]
        parsed_amount = _parse_vnd_integer(m.group(2))
        parsed_currency = "VND" if parsed_amount else None
        if m.group(1):
            signs.add(m.group(1))
    elif len(usd_matches) == 1 and not vnd_matches:
        m = usd_matches[0]
        raw_num = m.group(2) or m.group(3)
        parsed_amount = _parse_usd_decimal(raw_num) if raw_num else None
        parsed_currency = "USD" if parsed_amount else None
        if m.group(1):
            signs.add(m.group(1))
    else:
        return BankNotificationParseResponse(
            accepted=False,
            reason="AMBIGUOUS_AMOUNT",
            source=payload.source,
        )

    if not parsed_amount or not parsed_currency:
        return BankNotificationParseResponse(
            accepted=False,
            reason="INVALID_AMOUNT",
            source=payload.source,
        )

    out_cue = bool(_OUTGOING_RE.search(tx_segment))
    inc_cue = bool(_INCOMING_RE.search(tx_segment))
    if signs in ({"-"}, {"\u2212"}):
        direction: Literal["INCOME", "EXPENSE", "UNKNOWN"] = "EXPENSE"
    elif signs == {"+"}:
        direction = "INCOME"
    elif out_cue and not inc_cue:
        direction = "EXPENSE"
    elif inc_cue and not out_cue:
        direction = "INCOME"
    else:
        direction = "UNKNOWN"

    ref_match = _REF_RE.search(tx_segment)
    ref_code = ref_match.group(1).upper() if ref_match else None
    masked_excerpt = _LONG_DIGITS_RE.sub("****", tx_segment).strip()
    note_prefix = f"{payload.source}: " if payload.source and payload.source != "UNKNOWN" else ""
    suggested_note = (note_prefix + masked_excerpt)[:180].strip()

    return BankNotificationParseResponse(
        accepted=True,
        reason="PARSED",
        source=payload.source,
        direction=direction,
        amount=parsed_amount,
        currency=parsed_currency,
        referenceCode=ref_code,
        suggestedNote=suggested_note,
    )
