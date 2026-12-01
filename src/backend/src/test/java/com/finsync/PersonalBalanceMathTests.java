package com.finsync;

import com.finsync.dto.PersonalFinanceDtos.WalletResponse;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.WalletType;
import com.finsync.exception.ApiException;
import com.finsync.service.impl.PersonalBalanceSupport;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PersonalBalanceMathTests {

    @Test
    void creditCardAllowsNegativeOpeningBalanceWhileCashRejectsNegative() {
        assertDoesNotThrow(() -> PersonalBalanceSupport.validateOpeningBalance(
                new BigDecimal("-500000.00"), WalletType.CREDIT_CARD));
        assertThrows(ApiException.class, () -> PersonalBalanceSupport.validateOpeningBalance(
                new BigDecimal("-100.00"), WalletType.CASH));
        assertThrows(ApiException.class, () -> PersonalBalanceSupport.validateOpeningBalance(
                new BigDecimal("-1.00"), WalletType.BANK));
    }

    @Test
    void computesLedgerBalanceAndCurrencySeparatedNetWorthAccurately() {
        BigDecimal balance = PersonalBalanceSupport.computeNet(
                new BigDecimal("1000000.00"),
                new BigDecimal("-250000.00"),
                new BigDecimal("100000.00"),
                new BigDecimal("50000.00")
        );
        assertEquals(new BigDecimal("800000.00"), balance);

        var vndBank = new WalletResponse(UUID.randomUUID(), "Techcombank", WalletType.BANK,
                CurrencyCode.VND, "1000000.00", "1000000.00", "0.00", "1000000.00", "violet", false, null, 0L, Instant.now());
        var vndCredit = new WalletResponse(UUID.randomUUID(), "Visa", WalletType.CREDIT_CARD,
                CurrencyCode.VND, "0.00", "-200000.00", "0.00", "-200000.00", "red", true, Instant.now(), 0L, Instant.now());
        var usdWallet = new WalletResponse(UUID.randomUUID(), "Travel USD", WalletType.CASH,
                CurrencyCode.USD, "100.00", "125.50", "0.00", "125.50", "green", false, null, 0L, Instant.now());

        var netWorth = PersonalBalanceSupport.computeNetWorthByCurrency(List.of(vndBank, vndCredit, usdWallet));
        assertEquals("800000.00", netWorth.get(CurrencyCode.VND));
        assertEquals("125.50", netWorth.get(CurrencyCode.USD));
    }
}
