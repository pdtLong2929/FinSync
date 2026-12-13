package com.finsync.finance.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public record BusinessDate(LocalDate value, ZoneId zone) {
    public BusinessDate {
        if (value == null) {
            throw new IllegalArgumentException("Business date is required.");
        }
        zone = zone == null ? ZoneId.of("UTC") : zone;
    }

    public ZonedDateTime atStartOfDay() {
        return value.atStartOfDay(zone);
    }
}
