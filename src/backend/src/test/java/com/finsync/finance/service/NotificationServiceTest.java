package com.finsync.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finsync.finance.dto.NotificationDtos.NotificationPageResponse;
import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.entity.NotificationEntity;
import com.finsync.finance.repository.BudgetRepository;
import com.finsync.finance.repository.NotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class NotificationServiceTest {

    private NotificationRepository notificationRepository;
    private BudgetRepository budgetRepository;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        budgetRepository = mock(BudgetRepository.class);
        service = new NotificationService(notificationRepository, budgetRepository);
    }

    @Test
    void insertsEventsAtomicallyAndReportsDeduplication() {
        when(notificationRepository.insertIfAbsent(7L, "SYSTEM", "title", "body", null, "event-1"))
            .thenReturn(1, 0);

        assertTrue(service.createForUser(7L, "SYSTEM", "title", "body", null, "event-1"));
        assertFalse(service.createForUser(7L, "SYSTEM", "title", "body", null, "event-1"));
    }

    @Test
    void rejectsMalformedNotificationBeforePersistence() {
        assertThrows(IllegalArgumentException.class,
            () -> service.createForUser(7L, "INVALID", "title", "body", null, "event-1"));
        assertThrows(IllegalArgumentException.class,
            () -> service.createForUser(7L, "SYSTEM", " ", "body", null, "event-1"));
        verify(notificationRepository, never()).insertIfAbsent(
            any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void notificationPageIsBoundedAndUsesStableCursor() {
        NotificationEntity newest = notification(12L, Instant.parse("2026-06-15T10:00:00Z"));
        NotificationEntity next = notification(11L, Instant.parse("2026-06-15T09:00:00Z"));
        when(notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(eq(7L), any(Pageable.class)))
            .thenReturn(List.of(newest, next));

        NotificationPageResponse page = service.list(7L, null, 1);

        assertEquals(1, page.items().size());
        assertEquals("12", page.items().getFirst().id());
        assertTrue(page.page().hasMore());
        assertTrue(page.page().nextCursor() != null && !page.page().nextCursor().isBlank());
        verify(notificationRepository).findByUserIdOrderByCreatedAtDescIdDesc(eq(7L), any(Pageable.class));

        when(notificationRepository.findPageAfter(
            eq(7L), eq(Instant.parse("2026-06-15T10:00:00Z")), eq(12L), any(Pageable.class)
        )).thenReturn(List.of(next));
        NotificationPageResponse nextPage = service.list(7L, page.page().nextCursor(), 1);
        assertEquals("11", nextPage.items().getFirst().id());
        assertFalse(nextPage.page().hasMore());
        verify(notificationRepository).findPageAfter(
            eq(7L), eq(Instant.parse("2026-06-15T10:00:00Z")), eq(12L), any(Pageable.class)
        );
    }

    @Test
    void rejectsInvalidCursorAndPageSize() {
        assertThrows(ResponseStatusException.class, () -> service.list(7L, "not-a-cursor", 25));
        assertThrows(ResponseStatusException.class, () -> service.list(7L, null, 101));
        verify(notificationRepository, never())
            .findByUserIdOrderByCreatedAtDescIdDesc(any(), any());
        verify(notificationRepository, never()).findPageAfter(any(), any(), any(), any());
    }

    @Test
    void markReadCannotTouchAnotherUsersNotification() {
        when(notificationRepository.markReadForUser(12L, 7L)).thenReturn(0);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.markRead(7L, 12L)
        );

        assertEquals(404, error.getStatusCode().value());
        verify(notificationRepository).markReadForUser(12L, 7L);
    }

    @Test
    void budgetDestinationRechecksRecipientAndCurrentBudgetState() {
        NotificationEntity notification = notification(12L, Instant.parse("2026-06-15T10:00:00Z"));
        ReflectionTestUtils.setField(notification, "userId", 7L);
        ReflectionTestUtils.setField(notification, "type", "BUDGET_80");
        ReflectionTestUtils.setField(notification, "budgetId", 4L);
        when(notificationRepository.findByIdAndUserId(12L, 7L)).thenReturn(Optional.of(notification));
        CategoryEntity category = mock(CategoryEntity.class);
        BudgetEntity budget = new BudgetEntity(
            7L, category, "Food", "USD", "MONTHLY",
            java.time.LocalDate.of(2026, 6, 1), java.time.LocalDate.of(2026, 6, 30),
            new java.math.BigDecimal("100"), Instant.now()
        );
        ReflectionTestUtils.setField(budget, "id", 4L);
        when(budgetRepository.findActiveByIdAndUserId(4L, 7L)).thenReturn(Optional.of(budget));

        var destination = service.destination(7L, 12L);

        assertEquals("BUDGET", destination.kind());
        assertEquals("4", destination.budgetId());
        assertEquals("USD", destination.currency());
        verify(budgetRepository).findActiveByIdAndUserId(4L, 7L);
    }

    @Test
    void destinationLookupDoesNotRevealNotificationsOwnedByAnotherUser() {
        when(notificationRepository.findByIdAndUserId(12L, 8L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.destination(8L, 12L)
        );

        assertEquals(404, error.getStatusCode().value());
        verify(budgetRepository, never()).findActiveByIdAndUserId(any(), any());
    }

    private static NotificationEntity notification(Long id, Instant createdAt) {
        NotificationEntity notification = new NotificationEntity(
            7L, "SYSTEM", "title", "body", null, "dedup", createdAt
        );
        ReflectionTestUtils.setField(notification, "id", id);
        return notification;
    }
}
