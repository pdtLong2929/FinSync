package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.dto.WalletDtos.OverviewResponse;
import com.finsync.finance.dto.WalletDtos.WalletCreateRequest;
import com.finsync.finance.dto.WalletDtos.WalletListResponse;
import com.finsync.finance.dto.WalletDtos.WalletResponse;
import com.finsync.finance.dto.WalletDtos.WalletType;
import com.finsync.finance.dto.WalletDtos.WalletUpdateRequest;
import com.finsync.finance.entity.PersonalWalletEntity;
import com.finsync.finance.repository.WalletRepository;
import com.finsync.finance.repository.WalletRepository.PeriodTotalRow;
import com.finsync.finance.repository.WalletRepository.WalletBalanceRow;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WalletService {

    private final WalletRepository walletRepository;

    public WalletService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Transactional(readOnly = true)
    public OverviewResponse overview(Long userId, LocalDate periodStart, LocalDate periodEnd) {
        ensureActiveUser(userId);
        if ((periodStart == null) != (periodEnd == null)) {
            throw badRequest("periodStart and periodEnd must be supplied together.");
        }

        if (periodStart == null) {
            ZoneId zoneId = accountZone(userId);
            LocalDate today = LocalDate.now(zoneId);
            periodStart = today.withDayOfMonth(1);
            periodEnd = today;
        }
        if (periodStart.isAfter(periodEnd)) {
            throw badRequest("periodStart must not be after periodEnd.");
        }

        Map<String, BigDecimal> balances = new LinkedHashMap<>();
        for (WalletBalanceRow row : walletRepository.findBalances(userId, true)) {
            balances.merge(row.getCurrencyCode(), row.getBalance(), BigDecimal::add);
        }
        Map<String, MoneyValue> balanceValues = new LinkedHashMap<>();
        balances.forEach((currency, amount) ->
            balanceValues.put(currency, MoneyValue.of(CurrencyCode.valueOf(currency), amount)));

        Map<String, BigDecimal> income = new LinkedHashMap<>();
        Map<String, BigDecimal> spending = new LinkedHashMap<>();
        for (PeriodTotalRow row : walletRepository.findPeriodTotals(userId, periodStart, periodEnd)) {
            if ("INCOME".equals(row.getType())) {
                income.put(row.getCurrencyCode(), row.getAmount());
            } else if ("EXPENSE".equals(row.getType())) {
                spending.put(row.getCurrencyCode(), row.getAmount());
            }
        }

        return new OverviewResponse(
            balanceValues,
            moneyValues(income),
            moneyValues(spending)
        );
    }

    @Transactional(readOnly = true)
    public WalletListResponse list(Long userId, boolean includeArchived) {
        ensureActiveUser(userId);
        List<WalletResponse> wallets = walletRepository.findBalances(userId, includeArchived).stream()
            .map(row -> toResponse(row))
            .toList();
        return new WalletListResponse(wallets);
    }

    @Transactional(readOnly = true)
    public WalletResponse get(Long userId, Long walletId) {
        ensureActiveUser(userId);
        return walletRepository.findBalance(userId, walletId)
            .map(row -> toResponse(row))
            .orElseThrow(() -> notFound("Wallet not found."));
    }

    @Transactional
    public WalletResponse create(Long userId, WalletCreateRequest request) {
        ensureActiveUser(userId);
        String name = normalizeName(request.name());
        BigDecimal openingBalance = normalizedAmount(request.openingBalance(), request.currency());
        validateOpeningBalance(request.type(), openingBalance);

        PersonalWalletEntity entity = walletRepository.saveAndFlush(new PersonalWalletEntity(
            userId,
            name,
            request.type().name(),
            request.currency().name(),
            openingBalance
        ));
        return responseFor(userId, entity.getId());
    }

    @Transactional
    public WalletResponse update(Long userId, Long walletId, WalletUpdateRequest request) {
        ensureActiveUser(userId);
        PersonalWalletEntity entity = walletRepository.findByIdAndUserIdForUpdate(walletId, userId)
            .orElseThrow(() -> notFound("Wallet not found."));
        if (request.version() != entity.getVersion()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Wallet has changed; reload and try again.");
        }
        if (request.name() != null) {
            entity.rename(normalizeName(request.name()));
        }
        if (request.openingBalance() != null) {
            if (walletRepository.hasLedgerActivity(walletId)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Opening balance cannot be changed after ledger activity."
                );
            }
            CurrencyCode currency = CurrencyCode.valueOf(entity.getCurrencyCode());
            BigDecimal openingBalance = normalizedAmount(request.openingBalance(), currency);
            validateOpeningBalance(WalletType.valueOf(entity.getType()), openingBalance);
            entity.setOpeningBalance(openingBalance);
        }
        walletRepository.saveAndFlush(entity);
        return responseFor(userId, walletId);
    }

    @Transactional
    public WalletResponse archive(Long userId, Long walletId) {
        ensureActiveUser(userId);
        PersonalWalletEntity entity = ownedWallet(userId, walletId);
        if (entity.getArchivedAt() == null) {
            entity.archive(Instant.now());
            walletRepository.saveAndFlush(entity);
        }
        return responseFor(userId, walletId);
    }

    @Transactional
    public WalletResponse restore(Long userId, Long walletId) {
        ensureActiveUser(userId);
        PersonalWalletEntity entity = ownedWallet(userId, walletId);
        if (entity.getArchivedAt() != null) {
            entity.restore();
            walletRepository.saveAndFlush(entity);
        }
        return responseFor(userId, walletId);
    }

    private WalletResponse responseFor(Long userId, Long walletId) {
        return walletRepository.findBalance(userId, walletId)
            .map(row -> toResponse(row))
            .orElseThrow(() -> notFound("Wallet not found."));
    }

    private PersonalWalletEntity ownedWallet(Long userId, Long walletId) {
        return walletRepository.findByIdAndUserId(walletId, userId)
            .orElseThrow(() -> notFound("Wallet not found."));
    }

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private ZoneId accountZone(Long userId) {
        String zone = walletRepository.findActiveTimeZone(userId)
            .orElseThrow(() -> notFound("User not found."));
        try {
            return ZoneId.of(zone);
        } catch (DateTimeException exception) {
            throw new IllegalStateException("The user's configured time zone is invalid.", exception);
        }
    }

    private static BigDecimal normalizedAmount(MoneyValue value, CurrencyCode expectedCurrency) {
        if (value.currency() != expectedCurrency) {
            throw badRequest("Money currency must match the wallet currency.");
        }
        try {
            BigDecimal amount = Money.of(expectedCurrency.name(), value.toBigDecimal()).amount();
            if (amount.precision() + Math.max(0, 2 - amount.scale()) > 19) {
                throw badRequest("Amount exceeds the supported precision.");
            }
            return amount;
        } catch (IllegalArgumentException | ArithmeticException exception) {
            throw badRequest(exception.getMessage());
        }
    }

    private static void validateOpeningBalance(WalletType type, BigDecimal amount) {
        if (amount.signum() < 0 && type != WalletType.CREDIT_CARD) {
            throw badRequest("Only credit-card wallets can have a negative opening balance.");
        }
    }

    private static String normalizeName(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty() || normalized.length() > 100) {
            throw badRequest("Wallet name must contain between 1 and 100 characters.");
        }
        return normalized;
    }

    private static List<MoneyValue> moneyValues(Map<String, BigDecimal> amounts) {
        List<MoneyValue> values = new ArrayList<>();
        amounts.forEach((currency, amount) ->
            values.add(MoneyValue.of(CurrencyCode.valueOf(currency), amount)));
        return values;
    }

    private WalletResponse toResponse(WalletBalanceRow row) {
        CurrencyCode currency = CurrencyCode.valueOf(row.getCurrencyCode());
        MoneyValue balance = MoneyValue.of(currency, row.getBalance());
        BigDecimal reserved = walletRepository.computeReservedBalance(row.getId());
        if (reserved == null) reserved = BigDecimal.ZERO;
        BigDecimal available = row.getBalance().subtract(reserved);
        if (available.signum() < 0) available = BigDecimal.ZERO;
        return new WalletResponse(
            row.getId().toString(),
            row.getName(),
            WalletType.valueOf(row.getType()),
            currency,
            MoneyValue.of(currency, row.getOpeningBalance()),
            balance,
            MoneyValue.of(currency, available),
            row.getArchivedAt() != null,
            row.getVersion()
        );
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
