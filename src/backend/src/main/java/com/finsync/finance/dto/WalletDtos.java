package com.finsync.finance.dto;

import com.finsync.finance.domain.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class WalletDtos {
    private WalletDtos() {
    }

    public enum WalletType {
        CASH,
        BANK,
        CREDIT_CARD,
        E_WALLET
    }

    public enum CurrencyCode {
        VND,
        USD
    }

    public record MoneyValue(
        @NotBlank
        @Pattern(regexp = "^-?(0|[1-9][0-9]*)(\\.[0-9]{1,2})?$")
        String amount,
        @NotNull CurrencyCode currency
    ) {
        public BigDecimal toBigDecimal() {
            return new BigDecimal(amount);
        }

        public static MoneyValue of(CurrencyCode currency, BigDecimal amount) {
            Money normalized = Money.of(currency.name(), amount);
            return new MoneyValue(normalized.amount().toPlainString(), currency);
        }
    }

    public record WalletCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull WalletType type,
        @NotNull CurrencyCode currency,
        @NotNull @Valid MoneyValue openingBalance
    ) {
    }

    public record WalletUpdateRequest(
        @NotNull Long version,
        @Size(max = 100) String name,
        @Valid MoneyValue openingBalance
    ) {
    }

    public record WalletResponse(
        String id,
        String name,
        WalletType type,
        CurrencyCode currency,
        MoneyValue openingBalance,
        MoneyValue balance,
        MoneyValue availableBalance,
        boolean archived,
        long version
    ) {
    }

    public record WalletListResponse(List<WalletResponse> items) {
    }

    public record OverviewResponse(
        Map<String, MoneyValue> balancesByCurrency,
        List<MoneyValue> income,
        List<MoneyValue> spending
    ) {
    }
}
