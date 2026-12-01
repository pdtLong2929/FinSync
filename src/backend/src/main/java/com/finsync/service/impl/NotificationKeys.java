package com.finsync.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

/** Deterministic notification deduplication keys, timezone date resolution, and debt reminder math. */
public final class NotificationKeys {

    private NotificationKeys() {}

    public static String budget80(UUID budgetId) {
        return "budget:" + budgetId + ":80";
    }

    public static String budget100(UUID budgetId) {
        return "budget:" + budgetId + ":100";
    }

    public static String settlementRecorded(UUID settlementId) {
        return "settlement:" + settlementId;
    }

    public static String debtReminder(UUID expenseId, LocalDate recipientLocalDate) {
        return "debt:" + expenseId + ":" + recipientLocalDate;
    }

    public static String aiReady(UUID analysisId, int generationNumber) {
        return "ai:" + analysisId + ":" + generationNumber;
    }

    public static LocalDate resolveRecipientDate(String timeZone, Instant now) {
        ZoneId zone = ZoneOffset.UTC;
        if (timeZone != null && !timeZone.isBlank()) {
            try {
                zone = ZoneId.of(timeZone.trim());
            } catch (Exception ignored) {
                zone = ZoneOffset.UTC;
            }
        }
        return now.atZone(zone).toLocalDate();
    }

    /** Returns live settleable/remindable amount in minor units from current group net balances. */
    public static long computeRemindableMinor(long debtorNetMinor, long creditorNetMinor) {
        return (debtorNetMinor < 0L && creditorNetMinor > 0L)
                ? Math.min(-debtorNetMinor, creditorNetMinor)
                : 0L;
    }
}
