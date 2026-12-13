package com.finsync.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finsync.finance.dto.BudgetDtos.BudgetCreateRequest;
import com.finsync.finance.dto.BudgetDtos.BudgetStatusResponse;
import com.finsync.finance.dto.ReportDtos.CompareReportResponse;
import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.repository.BudgetRepository;
import com.finsync.finance.repository.CategoryRepository;
import com.finsync.finance.repository.NotificationRepository;
import com.finsync.finance.repository.ReportRepository;
import com.finsync.finance.repository.TransactionRepository;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class BudgetReportUnitTest {

    private BudgetRepository budgetRepository;
    private CategoryRepository categoryRepository;
    private WalletRepository walletRepository;
    private TransactionRepository transactionRepository;
    private TransactionAttachmentService attachmentService;
    private NotificationRepository notificationRepository;
    private NotificationService notificationService;
    private BudgetThresholdService thresholdService;
    private BudgetService budgetService;
    private ReportRepository reportRepository;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        budgetRepository = mock(BudgetRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        walletRepository = mock(WalletRepository.class);
        transactionRepository = mock(TransactionRepository.class);
        attachmentService = mock(TransactionAttachmentService.class);
        notificationRepository = mock(NotificationRepository.class);
        notificationService = new NotificationService(notificationRepository, budgetRepository);
        thresholdService = new BudgetThresholdService(budgetRepository, notificationService);
        budgetService = new BudgetService(
            budgetRepository,
            categoryRepository,
            walletRepository,
            transactionRepository,
            attachmentService,
            thresholdService
        );
        reportRepository = mock(ReportRepository.class);
        reportService = new ReportService(reportRepository, walletRepository, attachmentService);

        when(walletRepository.isActiveUser(1L)).thenReturn(true);
        when(transactionRepository.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        when(walletRepository.findActiveTimeZone(1L)).thenReturn(Optional.of("Asia/Ho_Chi_Minh"));
    }

    @Test
    void computesWeeklyMondayToSundayAndMonthlyCalendarBoundaries() {
        BudgetService.PeriodBounds weekly = budgetService.computePeriodBounds("WEEKLY", LocalDate.of(2026, 6, 10));
        assertEquals(LocalDate.of(2026, 6, 8), weekly.start());
        assertEquals(LocalDate.of(2026, 6, 14), weekly.end());

        BudgetService.PeriodBounds monthly = budgetService.computePeriodBounds("MONTHLY", LocalDate.of(2026, 2, 15));
        assertEquals(LocalDate.of(2026, 2, 1), monthly.start());
        assertEquals(LocalDate.of(2026, 2, 28), monthly.end());
    }

    @Test
    void rejectsDuplicateBudgetForSameOwnerCategoryCurrencyPeriodTypeAndStart() {
        CategoryEntity food = category(5L, "Food", "EXPENSE");
        BudgetEntity existing = new BudgetEntity(
            1L, food, "Food (MONTHLY)", "VND", "MONTHLY",
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30),
            new BigDecimal("1000"), Instant.now()
        );

        when(categoryRepository.findByIdAndType(5L, "EXPENSE")).thenReturn(Optional.of(food));
        when(budgetRepository.findByUserIdAndCategory_IdAndCurrencyCodeAndPeriodTypeAndPeriodStartAndArchivedAtIsNull(
            1L, 5L, "VND", "MONTHLY", LocalDate.of(2026, 6, 1)
        )).thenReturn(Optional.of(existing));

        BudgetCreateRequest duplicateReq = new BudgetCreateRequest(
            5L, "VND", "MONTHLY", LocalDate.of(2026, 6, 20), new BigDecimal("2000"), null
        );
        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> budgetService.createBudget(1L, duplicateReq)
        );
        assertEquals(409, ex.getStatusCode().value());
    }

    @Test
    void allowsPercentageAbove100WithoutCappingAndDeduplicatesThresholds() {
        CategoryEntity food = category(5L, "Food", "EXPENSE");
        BudgetEntity budget = new BudgetEntity(
            1L, food, "Food (MONTHLY)", "VND", "MONTHLY",
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30),
            new BigDecimal("1000"), Instant.now()
        );
        ReflectionTestUtils.setField(budget, "id", 10L);

        when(budgetRepository.findActiveByUserIdAndOptionalCurrency(1L, "VND")).thenReturn(List.of(budget));
        when(budgetRepository.sumPersonalExpenseForBudget(
            1L, 5L, "VND", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30)
        )).thenReturn(new BigDecimal("1250"));

        BudgetStatusResponse status = budgetService.getBudgetsWithStatus(1L, "VND").items().get(0);
        assertEquals(125.0, status.percentage());
        assertEquals("-250", status.remainingAmount());

        when(budgetRepository.findMatchingActiveBudgets(1L, 5L, "VND", LocalDate.of(2026, 6, 12)))
            .thenReturn(List.of(budget));
        String dedup80 = NotificationService.budgetDedupKey(10L, 80, LocalDate.of(2026, 6, 1));
        String dedup100 = NotificationService.budgetDedupKey(10L, 100, LocalDate.of(2026, 6, 1));
        when(notificationRepository.insertIfAbsent(
            eq(1L), eq("BUDGET_80"), anyString(), anyString(), eq(10L), eq(dedup80)
        )).thenReturn(1, 0);
        when(notificationRepository.insertIfAbsent(
            eq(1L), eq("BUDGET_100"), anyString(), anyString(), eq(10L), eq(dedup100)
        )).thenReturn(1, 0);

        // First evaluation sends both 80% and 100%
        thresholdService.evaluateForExpense(1L, 5L, "VND", LocalDate.of(2026, 6, 12));
        // Second evaluation in same period must not save duplicates
        thresholdService.evaluateForExpense(1L, 5L, "VND", LocalDate.of(2026, 6, 12));

        verify(notificationRepository, times(2)).insertIfAbsent(
            eq(1L), eq("BUDGET_80"), anyString(), anyString(), eq(10L), eq(dedup80)
        );
        verify(notificationRepository, times(2)).insertIfAbsent(
            eq(1L), eq("BUDGET_100"), anyString(), anyString(), eq(10L), eq(dedup100)
        );
    }

    @Test
    void compareLeavesGrowthUndefinedOnZeroBaselineAndRejectsInvalidDateRange() {
        when(reportRepository.sumPersonalExpenses(1L, "USD", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31)))
            .thenReturn(new BigDecimal("150.00"));
        when(reportRepository.sumPersonalExpenses(1L, "USD", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31)))
            .thenReturn(BigDecimal.ZERO);

        CompareReportResponse zeroPrev = reportService.getCompareReport(
            1L, "USD", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31));
        assertNull(zeroPrev.growthPercent());
        assertEquals("150.00", zeroPrev.current());
        assertEquals("0.00", zeroPrev.previous());

        ResponseStatusException invalidRange = assertThrows(
            ResponseStatusException.class,
            () -> reportService.getCategoryReport(
                1L, "USD", LocalDate.of(2026, 8, 31), LocalDate.of(2026, 8, 1), null)
        );
        assertEquals(400, invalidRange.getStatusCode().value());
        verify(reportRepository, never()).findCategoryTotals(anyLong(), anyString(), any(), any(), anyLong());
    }

    private static CategoryEntity category(Long id, String name, String type) {
        try {
            var ctor = CategoryEntity.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            CategoryEntity entity = ctor.newInstance();
            ReflectionTestUtils.setField(entity, "id", id);
            ReflectionTestUtils.setField(entity, "name", name);
            ReflectionTestUtils.setField(entity, "type", type);
            return entity;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
