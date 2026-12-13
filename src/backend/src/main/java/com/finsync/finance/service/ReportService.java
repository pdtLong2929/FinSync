package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.ReportDtos.CategoryReportItem;
import com.finsync.finance.dto.ReportDtos.CategoryReportResponse;
import com.finsync.finance.dto.ReportDtos.CompareReportResponse;
import com.finsync.finance.dto.ReportDtos.TrendItem;
import com.finsync.finance.dto.ReportDtos.TrendReportResponse;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.TransactionDtos.TransactionAttachmentResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionPageResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionScope;
import com.finsync.finance.dto.TransactionDtos.TransactionType;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.entity.PersonalTransactionEntity;
import com.finsync.finance.repository.ReportRepository;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final WalletRepository walletRepository;
    private final TransactionAttachmentService attachmentService;

    public ReportService(
        ReportRepository reportRepository,
        WalletRepository walletRepository,
        TransactionAttachmentService attachmentService
    ) {
        this.reportRepository = reportRepository;
        this.walletRepository = walletRepository;
        this.attachmentService = attachmentService;
    }

    @Transactional(readOnly = true)
    public CategoryReportResponse getCategoryReport(
        Long userId,
        String currency,
        LocalDate from,
        LocalDate to,
        Long categoryId
    ) {
        ensureActiveUser(userId);
        String normalizedCurrency = normalizeCurrency(currency);
        validateDateRange(from, to);
        validateOptionalCategoryId(categoryId);

        List<CategoryReportItem> items = reportRepository.findCategoryTotals(
            userId,
            normalizedCurrency,
            from,
            to,
            categoryId == null ? 0L : categoryId
        ).stream().map(row -> new CategoryReportItem(
            row.getCategoryId(),
            row.getCategoryName(),
            formatAmount(normalizedCurrency, row.getTotal()),
            normalizedCurrency
        )).toList();

        return new CategoryReportResponse(items);
    }

    @Transactional(readOnly = true)
    public CompareReportResponse getCompareReport(
        Long userId,
        String currency,
        LocalDate from,
        LocalDate to
    ) {
        ensureActiveUser(userId);
        String normalizedCurrency = normalizeCurrency(currency);
        validateDateRange(from, to);

        long daysInclusive = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate previousEnd = from.minusDays(1);
        LocalDate previousStart = from.minusDays(daysInclusive);

        BigDecimal current = safeAmount(
            reportRepository.sumPersonalExpenses(userId, normalizedCurrency, from, to)
        );
        BigDecimal previous = safeAmount(
            reportRepository.sumPersonalExpenses(userId, normalizedCurrency, previousStart, previousEnd)
        );

        Double growthPercent = null;
        if (previous.compareTo(BigDecimal.ZERO) > 0) {
            growthPercent = current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 2, RoundingMode.HALF_UP)
                .doubleValue();
        }

        return new CompareReportResponse(
            formatAmount(normalizedCurrency, current),
            formatAmount(normalizedCurrency, previous),
            normalizedCurrency,
            growthPercent
        );
    }

    @Transactional(readOnly = true)
    public TrendReportResponse getTrendReport(
        Long userId,
        String currency,
        LocalDate from,
        LocalDate to
    ) {
        ensureActiveUser(userId);
        String normalizedCurrency = normalizeCurrency(currency);
        validateDateRange(from, to);

        List<TrendItem> items = reportRepository.findMonthlyTrend(userId, normalizedCurrency, from, to)
            .stream()
            .map(row -> new TrendItem(
                row.getMonth(),
                formatAmount(normalizedCurrency, row.getIncome()),
                formatAmount(normalizedCurrency, row.getExpense()),
                normalizedCurrency
            ))
            .toList();

        return new TrendReportResponse(items);
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse getDrillDown(
        Long userId,
        String currency,
        LocalDate from,
        LocalDate to,
        Long categoryId
    ) {
        ensureActiveUser(userId);
        String normalizedCurrency = normalizeCurrency(currency);
        validateDateRange(from, to);
        validateOptionalCategoryId(categoryId);

        List<TransactionResponse> items = reportRepository.findDrillDownTransactions(
            userId,
            normalizedCurrency,
            from,
            to,
            categoryId == null ? 0L : categoryId
        ).stream().map(tx -> toTransactionResponse(userId, tx)).toList();

        return new TransactionPageResponse(items, new PageInfo(null, false));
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

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private static String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            throw badRequest("Currency is required.");
        }
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        if (!"VND".equals(normalized) && !"USD".equals(normalized)) {
            throw badRequest("Unsupported currency: " + currency);
        }
        return normalized;
    }

    private static void validateDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw badRequest("Both from and to dates are required.");
        }
        if (from.isAfter(to)) {
            throw badRequest("Start date must be before or equal to end date.");
        }
    }

    private static void validateOptionalCategoryId(Long categoryId) {
        if (categoryId != null && categoryId <= 0) {
            throw badRequest("Category ID must be positive.");
        }
    }

    private static BigDecimal safeAmount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String formatAmount(String currency, BigDecimal amount) {
        return Money.of(currency, safeAmount(amount)).amount().toPlainString();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
