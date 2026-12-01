package com.finsync;

import com.finsync.service.impl.NotificationKeys;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NotificationRulesTests {

    @Test
    void buildsDeterministicDeduplicationKeys() {
        UUID id = UUID.fromString("11111111-1111-4111-8111-111111111101");
        assertEquals("budget:" + id + ":80", NotificationKeys.budget80(id));
        assertEquals("budget:" + id + ":100", NotificationKeys.budget100(id));
        assertEquals("settlement:" + id, NotificationKeys.settlementRecorded(id));
        assertEquals("debt:" + id + ":2026-12-01",
                NotificationKeys.debtReminder(id, LocalDate.of(2026, 12, 1)));
        assertEquals("ai:" + id + ":2", NotificationKeys.aiReady(id, 2));
    }

    @Test
    void resolvesRecipientLocalDateAcrossTimezonesWithUtcFallback() {
        // 2026-12-01T18:30:00Z is already 2026-12-02 01:30 in Asia/Ho_Chi_Minh (+07:00)
        Instant instant = Instant.parse("2026-12-01T18:30:00Z");
        assertEquals(LocalDate.of(2026, 12, 2),
                NotificationKeys.resolveRecipientDate("Asia/Ho_Chi_Minh", instant));
        assertEquals(LocalDate.of(2026, 12, 1),
                NotificationKeys.resolveRecipientDate("UTC", instant));
        assertEquals(LocalDate.of(2026, 12, 1),
                NotificationKeys.resolveRecipientDate("Invalid/Zone", instant));
        assertEquals(LocalDate.of(2026, 12, 1),
                NotificationKeys.resolveRecipientDate(null, instant));
    }

    @Test
    void computesLiveRemindableMinorDebtFromNetBalances() {
        // Debtor owes 150,000 and creditor is owed 200,000 -> remindable is min(150,000, 200,000)
        assertEquals(150_000L, NotificationKeys.computeRemindableMinor(-150_000L, 200_000L));
        // Creditor is only owed 90,000 net -> cap reminder at 90,000
        assertEquals(90_000L, NotificationKeys.computeRemindableMinor(-150_000L, 90_000L));
        // Already settled or creditor has non-positive net -> 0
        assertEquals(0L, NotificationKeys.computeRemindableMinor(0L, 100_000L));
        assertEquals(0L, NotificationKeys.computeRemindableMinor(50_000L, 100_000L));
        assertEquals(0L, NotificationKeys.computeRemindableMinor(-50_000L, 0L));
    }
}
