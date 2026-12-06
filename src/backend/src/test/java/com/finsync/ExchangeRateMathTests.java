package com.finsync;

import com.finsync.entity.enums.CurrencyCode;
import com.finsync.exception.ApiException;
import com.finsync.service.impl.ExchangeRateMath;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ExchangeRateMathTests {

    @Test
    void convertsUsdToVndAndVndToUsdWithCurrencyPrecision() {
        BigDecimal rate = ExchangeRateMath.validateRate(new BigDecimal("25450"));
        assertEquals("25450.000000", ExchangeRateMath.formatRate(rate));

        BigDecimal vnd = ExchangeRateMath.convertDirect(new BigDecimal("10.50"), CurrencyCode.VND, rate);
        assertEquals("267225.00", vnd.toPlainString());

        BigDecimal usd = ExchangeRateMath.convertInverse(new BigDecimal("254500"), CurrencyCode.USD, rate);
        assertEquals("10.00", usd.toPlainString());

        BigDecimal same = ExchangeRateMath.convertDirect(new BigDecimal("150000"), CurrencyCode.VND, BigDecimal.ONE);
        assertEquals("150000.00", same.toPlainString());
    }

    @Test
    void rejectsInvalidOrExcessivelyScaledRates() {
        assertThrows(ApiException.class, () -> ExchangeRateMath.validateRate(null));
        assertThrows(ApiException.class, () -> ExchangeRateMath.validateRate(BigDecimal.ZERO));
        assertThrows(ApiException.class, () -> ExchangeRateMath.validateRate(new BigDecimal("-25000")));
        assertThrows(ApiException.class, () -> ExchangeRateMath.validateRate(new BigDecimal("1.1234567")));
    }
}
