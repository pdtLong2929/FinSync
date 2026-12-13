package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.BudgetDtos.BudgetCreateRequest;
import com.finsync.finance.dto.BudgetDtos.BudgetListResponse;
import com.finsync.finance.dto.BudgetDtos.BudgetStatusResponse;
import com.finsync.finance.dto.BudgetDtos.BudgetUpdateRequest;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.TransactionDtos.TransactionAttachmentResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionPageResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionScope;
import com.finsync.finance.dto.TransactionDtos.TransactionType;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.entity.PersonalTransactionEntity;
import com.finsync.finance.repository.BudgetRepository;
import com.finsync.finance.repository.CategoryRepository;
import com.finsync.finance.repository.TransactionRepository;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionAttachmentService attachmentService;
    private final BudgetThresholdService thresholdService;

    public BudgetService(
        BudgetRepository budgetRepository,
        CategoryRepository categoryRepository,
        WalletRepository walletRepository,
        TransactionRepository transactionRepository,
        TransactionAttachmentService attachmentService,
        BudgetThresholdService thresholdService
    ) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.attachmentService = attachmentService;
        this.thresholdService = thresholdService;
    }

    @Transactional(readOnly = true)
    public BudgetListResponse getBudgetsWithStatus(Long userId, String currency) {
        ensureActiveUser(userId);
        String normalizedCurrency = normalizeOptionalCurrency(currency);
        List<BudgetStatusResponse> items = budgetRepository
            .findActiveByUserIdAndOptionalCurrency(userId, normalizedCurrency)
            .stream()
            .map(this::toStatusResponse)
            .toList();
        return new BudgetListResponse(items);
    }

    @Transactional
    public BudgetStatusResponse createBudget(Long userId, BudgetCreateRequest request) {
        ensureActiveUser(userId);
        transactionRepository.lockActiveUser(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));

        String currency = normalizeRequiredCurrency(request.currency());
        String periodType = normalizePeriodType(request.periodType());
        BigDecimal limitAmount = normalizePositiveAmount(currency, request.limitAmount());
        CategoryEntity category = activeExpenseCategory(request.categoryId());

        ZoneId zoneId = accountZone(userId);
        LocalDate baseDate = request.periodStart() != null
            ? request.periodStart()
            : LocalDate.now(zoneId);
        PeriodBounds bounds = computePeriodBounds(periodType, baseDate);

        if (budgetRepository
            .findByUserIdAndCategory_IdAndCurrencyCodeAndPeriodTypeAndPeriodStartAndArchivedAtIsNull(
                userId,
                category.getId(),
                currency,
                periodType,
                bounds.start()
            )
            .isPresent()) {
            throw conflict("A budget already exists for this category, currency, and period.");
        }

        String title = (request.title() != null && !request.title().isBlank())
            ? request.title().trim()
            : category.getName() + " (" + periodType + ")";
        if (title.length() > 150) {
            throw badRequest("Budget title must contain at most 150 characters.");
        }

        BudgetEntity saved;
        try {
            saved = budgetRepository.saveAndFlush(new BudgetEntity(
                userId,
                category,
                title,
                currency,
                periodType,
                bounds.start(),
                bounds.end(),
                limitAmount,
                Instant.now()
            ));
        } catch (DataIntegrityViolationException ex) {
            throw conflict("A budget already exists for this category, currency, and period.");
        }

        thresholdService.evaluateBudget(saved);
        return toStatusResponse(saved);
    }

    @Transactional
    public BudgetStatusResponse updateBudgetLimit(Long userId, Long budgetId, BudgetUpdateRequest request) {
        ensureActiveUser(userId);
        transactionRepository.lockActiveUser(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));

        BudgetEntity budget = budgetRepository.findActiveByIdAndUserId(budgetId, userId)
            .orElseThrow(() -> notFound("Budget not found."));

        BigDecimal limitAmount = normalizePositiveAmount(budget.getCurrencyCode(), request.limitAmount());
        budget.updateLimit(limitAmount, Instant.now());
        budgetRepository.saveAndFlush(budget);

        thresholdService.evaluateBudget(budget);
        return toStatusResponse(budget);
    }

    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        ensureActiveUser(userId);
        transactionRepository.lockActiveUser(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));

        BudgetEntity budget = budgetRepository.findActiveByIdAndUserId(budgetId, userId)
            .orElseThrow(() -> notFound("Budget not found."));
        budget.archive(Instant.now());
        budgetRepository.saveAndFlush(budget);
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse getBudgetTransactions(Long userId, Long budgetId) {
        ensureActiveUser(userId);
        BudgetEntity budget = budgetRepository.findActiveByIdAndUserId(budgetId, userId)
            .orElseThrow(() -> notFound("Budget not found."));

        List<TransactionResponse> items = budgetRepository.findBudgetTransactions(
            userId,
            budget.getCategory().getId(),
            budget.getCurrencyCode(),
            budget.getPeriodStart(),
            budget.getPeriodEnd()
        ).stream().map(tx -> toTransactionResponse(userId, tx)).toList();

        return new TransactionPageResponse(items, new PageInfo(null, false));
    }

    public PeriodBounds computePeriodBounds(String periodType, LocalDate date) {
        if ("WEEKLY".equals(periodType)) {
            LocalDate start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return new PeriodBounds(start, start.plusDays(6));
        }
        if ("MONTHLY".equals(periodType)) {
            LocalDate start = date.withDayOfMonth(1);
            return new PeriodBounds(start, start.withDayOfMonth(start.lengthOfMonth()));
        }
        throw badRequest("Period type must be WEEKLY or MONTHLY.");
    }

    private BudgetStatusResponse toStatusResponse(BudgetEntity budget) {
        BigDecimal spent = budgetRepository.sumPersonalExpenseForBudget(
            budget.getUserId(),
            budget.getCategory().getId(),
            budget.getCurrencyCode(),
            budget.getPeriodStart(),
            budget.getPeriodEnd()
        );
        if (spent == null) {
            spent = BigDecimal.ZERO;
        }
        String currency = budget.getCurrencyCode();
        BigDecimal limit = Money.of(currency, budget.getLimitAmount()).amount();
        BigDecimal normalizedSpent = Money.of(currency, spent).amount();
        BigDecimal remaining = Money.of(currency, limit.subtract(normalizedSpent)).amount();
        double percentage = BudgetThresholdService.computePercentage(normalizedSpent, limit);

        return new BudgetStatusResponse(
            budget.getId(),
            budget.getCategory().getId(),
            budget.getCategory().getName(),
            currency,
            budget.getPeriodType(),
            budget.getPeriodStart(),
            budget.getPeriodEnd(),
            limit.toPlainString(),
            normalizedSpent.toPlainString(),
            remaining.toPlainString(),
            percentage,
            budget.getVersion()
        );
    }

    private TransactionResponse toTransactionResponse(Long userId, PersonalTransactionEntity entity) {
        CurrencyCode currency = CurrencyCode.valueOf(entity.getWallet().getCurrencyCode());
        List<TransactionAttachmentResponse> attachments =
            attachmentService.listForTransaction(userId, entity);
        return new TransactionResponse(
            entity.getId().toString(),
            entity.getWallet().getId().toString(),
            entity.getCategory().getId().toString(),
            entity.getCategory().getName(),
            null,
            null,
            null,
            TransactionType.valueOf(entity.getType()),
            TransactionScope.valueOf(entity.getScope()),
            MoneyValue.of(currency, entity.getAmount()),
            entity.getTransactionDate(),
            entity.getTitle(),
            entity.getNote(),
            attachments,
            entity.getVersion()
        );
    }

    private CategoryEntity activeExpenseCategory(Long categoryId) {
        CategoryEntity category = categoryRepository.findByIdAndType(categoryId, "EXPENSE")
            .orElseThrow(() -> badRequest("Choose an active expense category."));
        if (category.getArchivedAt() != null) {
            throw badRequest("Archived categories cannot be used for new budgets.");
        }
        return category;
    }

    private ZoneId accountZone(Long userId) {
        String zone = walletRepository.findActiveTimeZone(userId)
            .orElseThrow(() -> notFound("User not found."));
        try {
            return ZoneId.of(zone);
        } catch (DateTimeException ex) {
            throw new IllegalStateException("The user's configured time zone is invalid.", ex);
        }
    }

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private static String normalizeRequiredCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            throw badRequest("Currency is required.");
        }
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        if (!"VND".equals(normalized) && !"USD".equals(normalized)) {
            throw badRequest("Unsupported currency: " + currency);
        }
        return normalized;
    }

    private static String normalizeOptionalCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "";
        }
        return normalizeRequiredCurrency(currency);
    }

    private static String normalizePeriodType(String periodType) {
        if (periodType == null || periodType.isBlank()) {
            throw badRequest("Period type is required.");
        }
        String normalized = periodType.trim().toUpperCase(Locale.ROOT);
        if (!"WEEKLY".equals(normalized) && !"MONTHLY".equals(normalized)) {
            throw badRequest("Period type must be WEEKLY or MONTHLY.");
        }
        return normalized;
    }

    private static BigDecimal normalizePositiveAmount(String currency, BigDecimal amount) {
        if (amount == null) {
            throw badRequest("Limit amount is required.");
        }
        try {
            BigDecimal normalized = Money.of(currency, amount).amount();
            if (normalized.signum() <= 0) {
                throw badRequest("Budget limit must be greater than zero.");
            }
            if (normalized.precision() + Math.max(0, 2 - normalized.scale()) > 19) {
                throw badRequest("Amount exceeds the supported precision.");
            }
            return normalized;
        } catch (IllegalArgumentException | ArithmeticException ex) {
            throw badRequest(ex.getMessage());
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    public record PeriodBounds(LocalDate start, LocalDate end) {
    }
}
