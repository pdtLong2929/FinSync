package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.TransactionDtos.TransactionAttachmentResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionCreateRequest;
import com.finsync.finance.dto.TransactionDtos.TransactionFilters;
import com.finsync.finance.dto.TransactionDtos.TransactionPageResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionScope;
import com.finsync.finance.dto.TransactionDtos.TransactionType;
import com.finsync.finance.dto.TransactionDtos.TransactionUpdateRequest;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.entity.PersonalTransactionEntity;
import com.finsync.finance.entity.PersonalWalletEntity;
import com.finsync.finance.repository.CategoryRepository;
import com.finsync.finance.repository.TransactionRepository;
import com.finsync.finance.repository.WalletRepository;
import com.finsync.groups.entity.GroupExpenseEntity;
import com.finsync.groups.entity.GroupFundEntryEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.entity.SettlementEntity;
import com.finsync.groups.repository.GroupExpenseRepository;
import com.finsync.groups.repository.GroupFundEntryRepository;
import com.finsync.groups.repository.SettlementRepository;
import com.finsync.groups.service.GroupService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransactionService {

    private static final LocalDate MIN_DATABASE_DATE = LocalDate.of(-4712, 1, 1);
    private static final LocalDate MAX_DATABASE_DATE = LocalDate.of(5_874_897, 12, 31);
    private static final BigDecimal MAX_TRANSACTION_AMOUNT = new BigDecimal("1000000000000000000");

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionAttachmentService attachmentService;
    private final BudgetThresholdService budgetThresholdService;
    private final GroupExpenseRepository groupExpenseRepository;
    private final SettlementRepository settlementRepository;
    private final GroupFundEntryRepository groupFundEntryRepository;
    private final GroupService groupService;

    public TransactionService(
        TransactionRepository transactionRepository,
        WalletRepository walletRepository,
        CategoryRepository categoryRepository,
        TransactionAttachmentService attachmentService,
        BudgetThresholdService budgetThresholdService,
        GroupExpenseRepository groupExpenseRepository,
        SettlementRepository settlementRepository,
        GroupFundEntryRepository groupFundEntryRepository,
        GroupService groupService
    ) {
        this.transactionRepository = transactionRepository;
        this.walletRepository = walletRepository;
        this.categoryRepository = categoryRepository;
        this.attachmentService = attachmentService;
        this.budgetThresholdService = budgetThresholdService;
        this.groupExpenseRepository = groupExpenseRepository;
        this.settlementRepository = settlementRepository;
        this.groupFundEntryRepository = groupFundEntryRepository;
        this.groupService = groupService;
    }

    @Transactional
    public TransactionResponse create(Long userId, TransactionCreateRequest request, String idempotencyKey) {
        ensureActiveUser(userId);
        String requestId = normalizeRequestId(userId, idempotencyKey);
        String requestHash = hashRequest(request);
        transactionRepository.lockActiveUser(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));

        var existing = transactionRepository.findByRequestId(requestId);
        if (existing.isPresent()) {
            PersonalTransactionEntity previous = existing.get();
            if (!previous.getWallet().getUserId().equals(userId)) {
                throw conflict("Idempotency key is already associated with another transaction.");
            }
            if (!previous.getRequestHash().equals(requestHash)) {
                throw conflict("Idempotency key was reused with different transaction data.");
            }
            return toResponse(userId, previous);
        }

        TransactionScope scope = request.scope() == null ? TransactionScope.PERSONAL : request.scope();
        PersonalWalletEntity wallet = activeWallet(userId, request.walletId());
        TransactionType type = request.type();
        CategoryEntity category = null;
        GroupExpenseEntity groupExpense = null;
        SettlementEntity settlement = null;
        GroupFundEntryEntity groupFundEntry = null;
        if (scope == TransactionScope.PERSONAL) {
            requireNoGroupSource(request);
            if (request.categoryId() == null) {
                throw badRequest("Choose a category for a personal transaction.");
            }
            category = activeCategory(request.categoryId(), type);
        } else {
            if (request.categoryId() != null) {
                throw badRequest("Group movements cannot use a personal category.");
            }
            ResolvedGroupSource source = resolveGroupSource(userId, request);
            if (type != source.type()
                || !request.transactionDate().equals(source.date())
                || source.amount().compareTo(request.amount().toBigDecimal()) != 0) {
                throw badRequest("Transaction type, amount, and date must match the selected group source.");
            }
            if (!wallet.getCurrencyCode().equals(source.currency())) {
                throw badRequest("Wallet currency must match the group source currency.");
            }
            groupExpense = source.groupExpense();
            settlement = source.settlement();
            groupFundEntry = source.groupFundEntry();
            ensureGroupSourceNotUsed(userId, source);
        }
        BigDecimal amount = normalizedAmount(request.amount(), wallet.getCurrencyCode());
        if (type == TransactionType.EXPENSE) {
            enforceAvailableForExpense(userId, wallet, amount);
        }
        String title = normalizeTitle(request.title());
        String note = normalizeNote(request.note());
        PersonalTransactionEntity entity = transactionRepository.saveAndFlush(new PersonalTransactionEntity(
            wallet,
            category,
            scope == TransactionScope.GROUP_MOVEMENT ? userId : null,
            groupExpense,
            settlement,
            groupFundEntry,
            type.name(),
            scope.name(),
            amount,
            request.transactionDate(),
            title,
            note,
            requestId,
            requestHash,
            java.time.Instant.now()
        ));
        if (type == TransactionType.EXPENSE && scope == TransactionScope.PERSONAL) {
            budgetThresholdService.evaluateForExpense(
                userId,
                category.getId(),
                wallet.getCurrencyCode(),
                request.transactionDate()
            );
        }
        return toResponse(userId, entity);
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(Long userId, Long transactionId) {
        ensureActiveUser(userId);
        PersonalTransactionEntity entity = activeOwnedTransaction(userId, transactionId);
        return toResponse(userId, entity);
    }

    @Transactional
    public TransactionResponse update(
        Long userId,
        Long transactionId,
        TransactionUpdateRequest request
    ) {
        ensureActiveUser(userId);
        transactionRepository.lockActiveUser(userId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Active user account required."
            ));
        PersonalTransactionEntity entity = activeOwnedTransaction(userId, transactionId);
        if (request.version() != entity.getVersion()) {
            throw conflict("Transaction has changed; reload and try again.");
        }
        if (!TransactionScope.PERSONAL.name().equals(entity.getScope())) {
            throw conflict("Group movements are immutable.");
        }

        PersonalWalletEntity wallet = request.walletId() == null
            ? entity.getWallet()
            : activeWallet(userId, request.walletId());
        TransactionType type = request.type() == null
            ? TransactionType.valueOf(entity.getType())
            : request.type();
        CategoryEntity category = request.categoryId() == null
            || request.categoryId().equals(entity.getCategory().getId())
            ? entity.getCategory()
            : activeCategory(request.categoryId(), type);
        if (!category.getType().equals(type.name())) {
            throw badRequest("Category type must match the transaction type.");
        }
        MoneyValue amountValue = request.amount() == null
            ? MoneyValue.of(CurrencyCode.valueOf(entity.getWallet().getCurrencyCode()), entity.getAmount())
            : request.amount();
        BigDecimal amount = normalizedAmount(amountValue, wallet.getCurrencyCode());
        if (type == TransactionType.EXPENSE) {
            BigDecimal previousEffect = TransactionScope.PERSONAL.name().equals(entity.getScope())
                && TransactionType.EXPENSE.name().equals(entity.getType())
                && entity.getWallet().getId().equals(wallet.getId())
                ? entity.getAmount() : BigDecimal.ZERO;
            enforceAvailableForExpense(userId, wallet, amount.subtract(previousEffect));
        }
        LocalDate transactionDate = request.transactionDate() == null
            ? entity.getTransactionDate()
            : request.transactionDate();
        String title = request.title() == null ? entity.getTitle() : normalizeTitle(request.title());
        String note = request.note() == null ? entity.getNote() : normalizeNote(request.note());

        entity.update(wallet, category, type.name(), amount, transactionDate, title, note, java.time.Instant.now());
        transactionRepository.saveAndFlush(entity);
        if (type == TransactionType.EXPENSE
            && TransactionScope.PERSONAL.name().equals(entity.getScope())) {
            budgetThresholdService.evaluateForExpense(
                userId,
                category.getId(),
                wallet.getCurrencyCode(),
                transactionDate
            );
        }
        return toResponse(userId, entity);
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse list(Long userId, TransactionFilters filters) {
        ensureActiveUser(userId);
        validateFilters(filters);
        Cursor cursor = parseCursor(filters.cursor());
        String query = filters.query() == null || filters.query().isBlank()
            ? ""
            : filters.query().trim();
        BigDecimal amountFrom = parseAmountFilter(filters.amountFrom());
        BigDecimal amountTo = parseAmountFilter(filters.amountTo());
        List<PersonalTransactionEntity> fetched = transactionRepository.findPage(
            userId,
            query,
            filters.type() == null ? "" : filters.type().name(),
            filters.walletId() == null ? 0L : filters.walletId(),
            filters.categoryId() == null ? 0L : filters.categoryId(),
            filters.dateFrom() == null ? MIN_DATABASE_DATE : filters.dateFrom(),
            filters.dateTo() == null ? MAX_DATABASE_DATE : filters.dateTo(),
            amountFrom == null ? BigDecimal.ZERO : amountFrom,
            amountTo == null ? MAX_TRANSACTION_AMOUNT : amountTo,
            cursor == null ? MAX_DATABASE_DATE : cursor.date(),
            cursor == null ? 0L : cursor.id(),
            PageRequest.of(0, filters.pageSize() + 1)
        );
        boolean hasMore = fetched.size() > filters.pageSize();
        List<PersonalTransactionEntity> pageItems = hasMore
            ? new ArrayList<>(fetched.subList(0, filters.pageSize()))
            : fetched;
        String nextCursor = hasMore ? encodeCursor(pageItems.get(pageItems.size() - 1)) : null;
        return new TransactionPageResponse(
            pageItems.stream().map(entity -> toResponse(userId, entity)).toList(),
            new PageInfo(nextCursor, hasMore)
        );
    }

    public TransactionResponse toResponse(Long userId, PersonalTransactionEntity entity) {
        CurrencyCode currency = CurrencyCode.valueOf(entity.getWallet().getCurrencyCode());
        List<TransactionAttachmentResponse> attachments =
            attachmentService.listForTransaction(userId, entity);
        return new TransactionResponse(
            entity.getId().toString(),
            entity.getWallet().getId().toString(),
            entity.getCategory() == null ? null : entity.getCategory().getId().toString(),
            entity.getCategory() == null ? null : entity.getCategory().getName(),
            entity.getGroupExpense() == null ? null : entity.getGroupExpense().getId().toString(),
            entity.getSettlement() == null ? null : entity.getSettlement().getId().toString(),
            entity.getGroupFundEntry() == null ? null : entity.getGroupFundEntry().getId().toString(),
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

    private PersonalTransactionEntity activeOwnedTransaction(Long userId, Long transactionId) {
        PersonalTransactionEntity entity = transactionRepository
            .findByIdAndWallet_UserId(transactionId, userId)
            .orElseThrow(TransactionService::notFound);
        if (entity.getDeletedAt() != null) {
            throw notFound();
        }
        return entity;
    }

    private ResolvedGroupSource resolveGroupSource(Long userId, TransactionCreateRequest request) {
        int sourceCount = (request.groupExpenseId() == null ? 0 : 1)
            + (request.settlementId() == null ? 0 : 1)
            + (request.groupFundEntryId() == null ? 0 : 1);
        if (sourceCount != 1
            || request.groupExpenseId() != null && request.groupExpenseId() <= 0
            || request.settlementId() != null && request.settlementId() <= 0
            || request.groupFundEntryId() != null && request.groupFundEntryId() <= 0) {
            throw badRequest("Select exactly one valid group source.");
        }

        if (request.groupExpenseId() != null) {
            GroupExpenseEntity expense = groupExpenseRepository.findById(request.groupExpenseId())
                .orElseThrow(TransactionService::groupSourceNotFound);
            GroupMemberEntity member = groupService.requireActiveMember(expense.getGroup().getId(), userId);
            if (!"MEMBERS".equals(expense.getFundingSource())
                || expense.getPaidByMember() == null
                || !expense.getPaidByMember().getId().equals(member.getId())) {
                throw forbiddenGroupSource();
            }
            return new ResolvedGroupSource(
                TransactionType.EXPENSE,
                expense.getAmount(),
                expense.getExpenseDate(),
                expense.getGroup().getCurrencyCode(),
                expense,
                null,
                null
            );
        }

        if (request.settlementId() != null) {
            SettlementEntity settlement = settlementRepository.findById(request.settlementId())
                .orElseThrow(TransactionService::groupSourceNotFound);
            GroupMemberEntity member = groupService.requireActiveMember(settlement.getGroup().getId(), userId);
            TransactionType type;
            if (settlement.getPayer().getId().equals(member.getId())) {
                type = TransactionType.EXPENSE;
            } else if (settlement.getReceiver().getId().equals(member.getId())) {
                type = TransactionType.INCOME;
            } else {
                throw forbiddenGroupSource();
            }
            if (!"CONFIRMED".equals(settlement.getStatus())) {
                throw conflict("Only confirmed settlements can be linked.");
            }
            return new ResolvedGroupSource(
                type,
                settlement.getAmount(),
                settlement.getSettlementDate(),
                settlement.getGroup().getCurrencyCode(),
                null,
                settlement,
                null
            );
        }

        GroupFundEntryEntity entry = groupFundEntryRepository.findById(request.groupFundEntryId())
            .orElseThrow(TransactionService::groupSourceNotFound);
        GroupMemberEntity member = groupService.requireActiveMember(
            entry.getGroupWallet().getGroup().getId(),
            userId
        );
        if (entry.getMember() == null || !entry.getMember().getId().equals(member.getId())) {
            throw forbiddenGroupSource();
        }
        TransactionType type = switch (entry.getType()) {
            case "CONTRIBUTION" -> TransactionType.EXPENSE;
            case "REFUND" -> TransactionType.INCOME;
            default -> throw badRequest("Only contributions and refunds can be linked.");
        };
        return new ResolvedGroupSource(
            type,
            entry.getAmount(),
            entry.getEntryDate(),
            entry.getGroupWallet().getGroup().getCurrencyCode(),
            null,
            null,
            entry
        );
    }

    private void ensureGroupSourceNotUsed(Long userId, ResolvedGroupSource source) {
        boolean used = source.groupExpense() != null
            ? transactionRepository.existsBySourceUserIdAndGroupExpense_Id(
                userId,
                source.groupExpense().getId())
            : source.settlement() != null
                ? transactionRepository.existsBySourceUserIdAndSettlement_Id(
                    userId,
                    source.settlement().getId())
                : transactionRepository.existsBySourceUserIdAndGroupFundEntry_Id(
                    userId,
                    source.groupFundEntry().getId());
        if (used) {
            throw conflict("This group source is already linked to a personal wallet.");
        }
    }

    private static void requireNoGroupSource(TransactionCreateRequest request) {
        if (request.groupExpenseId() != null
            || request.settlementId() != null
            || request.groupFundEntryId() != null) {
            throw badRequest("Personal transactions cannot link to a group source.");
        }
    }

    private PersonalWalletEntity activeWallet(Long userId, Long walletId) {
        PersonalWalletEntity wallet = walletRepository.findByIdAndUserId(walletId, userId)
            .orElseThrow(TransactionService::notFound);
        if (wallet.getArchivedAt() != null) {
            throw badRequest("Transactions can only use an active wallet.");
        }
        return wallet;
    }

    private void enforceAvailableForExpense(Long userId, PersonalWalletEntity wallet, BigDecimal amount) {
        var balance = walletRepository.findBalance(userId, wallet.getId())
            .orElseThrow(TransactionService::notFound);
        BigDecimal reserved = walletRepository.computeReservedBalance(wallet.getId());
        if (reserved == null) reserved = BigDecimal.ZERO;
        BigDecimal available = balance.getBalance().subtract(reserved);
        if (amount.signum() > 0 && available.compareTo(amount) < 0) {
            throw conflict("Expense exceeds the wallet's available balance after savings allocations.");
        }
    }

    private CategoryEntity activeCategory(Long categoryId, TransactionType type) {
        CategoryEntity category = categoryRepository.findByIdAndType(categoryId, type.name())
            .orElseThrow(() -> badRequest("Choose an active category matching the transaction type."));
        if (category.getArchivedAt() != null) {
            throw badRequest("Archived categories cannot be used for new transactions.");
        }
        return category;
    }

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private static BigDecimal normalizedAmount(MoneyValue value, String walletCurrency) {
        CurrencyCode currency;
        try {
            currency = CurrencyCode.valueOf(walletCurrency);
            if (value.currency() != currency) {
                throw badRequest("Money currency must match the wallet currency.");
            }
            BigDecimal amount = Money.of(currency.name(), value.toBigDecimal()).amount();
            if (amount.signum() <= 0) {
                throw badRequest("Transaction amount must be greater than zero.");
            }
            if (amount.precision() + Math.max(0, 2 - amount.scale()) > 19) {
                throw badRequest("Amount exceeds the supported precision.");
            }
            return amount;
        } catch (IllegalArgumentException | ArithmeticException exception) {
            throw badRequest(exception.getMessage());
        }
    }

    private static BigDecimal parseAmountFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(value.trim());
            if (amount.signum() < 0) {
                throw badRequest("Amount filters must be nonnegative supported values.");
            }
            BigDecimal normalized = amount.setScale(2, java.math.RoundingMode.UNNECESSARY);
            if (normalized.precision() > 19) {
                throw badRequest("Amount filter exceeds the supported precision.");
            }
            return normalized;
        } catch (NumberFormatException | ArithmeticException exception) {
            throw badRequest("Amount filters must have at most two decimal places.");
        }
    }

    private static void validateFilters(TransactionFilters filters) {
        if (filters.pageSize() < 1 || filters.pageSize() > 100) {
            throw badRequest("pageSize must be between 1 and 100.");
        }
        if (filters.dateFrom() != null && filters.dateTo() != null
            && filters.dateFrom().isAfter(filters.dateTo())) {
            throw badRequest("dateFrom must not be after dateTo.");
        }
        BigDecimal amountFrom = parseAmountFilter(filters.amountFrom());
        BigDecimal amountTo = parseAmountFilter(filters.amountTo());
        if (amountFrom != null && amountTo != null && amountFrom.compareTo(amountTo) > 0) {
            throw badRequest("amountFrom must not be greater than amountTo.");
        }
        if (filters.query() != null && filters.query().length() > 100) {
            throw badRequest("Search query must contain at most 100 characters.");
        }
        if ((filters.walletId() != null && filters.walletId() <= 0)
            || (filters.categoryId() != null && filters.categoryId() <= 0)) {
            throw badRequest("Wallet and category filters must be positive identifiers.");
        }
    }

    private static Cursor parseCursor(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid cursor.");
            }
            LocalDate date = LocalDate.parse(parts[0]);
            long id = Long.parseLong(parts[1]);
            if (id <= 0) {
                throw new IllegalArgumentException("Invalid cursor.");
            }
            return new Cursor(date, id);
        } catch (IllegalArgumentException exception) {
            throw badRequest("Transaction cursor is invalid.");
        }
    }

    private static String encodeCursor(PersonalTransactionEntity entity) {
        String value = entity.getTransactionDate() + ":" + entity.getId();
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String normalizeRequestId(Long userId, String requestId) {
        if (requestId == null || requestId.isBlank() || requestId.length() > 100) {
            throw badRequest("Idempotency-Key is required and must contain at most 100 characters.");
        }
        try {
            return userId + ":" + java.util.UUID.fromString(requestId.trim());
        } catch (IllegalArgumentException exception) {
            throw badRequest("Idempotency-Key must be a UUID.");
        }
    }

    private static String hashRequest(TransactionCreateRequest request) {
        StringBuilder canonical = new StringBuilder();
        append(canonical, String.valueOf(request.walletId()));
        append(canonical, String.valueOf(request.categoryId()));
        append(canonical, String.valueOf(request.type()));
        append(canonical, String.valueOf(request.scope() == null ? TransactionScope.PERSONAL : request.scope()));
        append(canonical, String.valueOf(request.groupExpenseId()));
        append(canonical, String.valueOf(request.settlementId()));
        append(canonical, String.valueOf(request.groupFundEntryId()));
        append(canonical, request.amount() == null ? null : request.amount().currency().name());
        append(canonical, request.amount() == null ? null : request.amount().toBigDecimal().stripTrailingZeros().toPlainString());
        append(canonical, String.valueOf(request.transactionDate()));
        append(canonical, request.title() == null ? null : request.title().trim());
        append(canonical, normalizeNote(request.note()));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private static void append(StringBuilder canonical, String value) {
        if (value == null) {
            canonical.append("-1:");
        } else {
            canonical.append(value.length()).append(':').append(value);
        }
    }

    private static String normalizeTitle(String title) {
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty() || normalized.length() > 200) {
            throw badRequest("Transaction title must contain between 1 and 200 characters.");
        }
        return normalized;
    }

    private static String normalizeNote(String note) {
        if (note == null) {
            return null;
        }
        String normalized = note.trim();
        if (normalized.length() > 2000) {
            throw badRequest("Transaction note must contain at most 2000 characters.");
        }
        return normalized.isEmpty() ? null : normalized;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found.");
    }

    private static ResponseStatusException groupSourceNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Group source not found.");
    }

    private static ResponseStatusException forbiddenGroupSource() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Group source is not authorized for this user.");
    }

    private record Cursor(LocalDate date, Long id) {
    }

    private record ResolvedGroupSource(
        TransactionType type,
        BigDecimal amount,
        LocalDate date,
        String currency,
        GroupExpenseEntity groupExpense,
        SettlementEntity settlement,
        GroupFundEntryEntity groupFundEntry
    ) {
    }
}
