package com.finsync.service.impl;

import com.finsync.dto.PersonalFinanceDtos.*;
import com.finsync.entity.Category;
import com.finsync.entity.GroupExpense;
import com.finsync.entity.GroupFundEntry;
import com.finsync.entity.PersonalTransaction;
import com.finsync.entity.PersonalWallet;
import com.finsync.entity.Settlement;
import com.finsync.entity.TransactionAttachment;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.FundingSource;
import com.finsync.entity.enums.GroupFundEntryType;
import com.finsync.entity.enums.TransactionScope;
import com.finsync.entity.enums.TransactionType;
import com.finsync.exception.ApiException;
import com.finsync.repository.CategoryRepository;
import com.finsync.repository.GroupExpenseRepository;
import com.finsync.repository.GroupFundEntryRepository;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.repository.SettlementRepository;
import com.finsync.repository.TransactionAttachmentRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.PersonalTransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersonalTransactionServiceImpl implements PersonalTransactionService {

    private static final long UNDO_WINDOW_SECONDS = 7L;

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final PersonalTransactionRepository transactions;
    private final TransactionAttachmentRepository attachments;
    private final CategoryRepository categories;
    private final GroupExpenseRepository groupExpenses;
    private final SettlementRepository settlements;
    private final GroupFundEntryRepository groupFundEntries;
    private final NotificationEmitter notificationEmitter;

    @Override
    @Transactional(readOnly = true)
    public TransactionPageResponse listTransactions(
            SessionPrincipal principal,
            UUID walletId,
            UUID categoryId,
            TransactionType type,
            TransactionScope scope,
            LocalDate fromDate,
            LocalDate toDate,
            String query,
            int page,
            int size
    ) {
        User user = access.requireActiveUser(principal);
        String searchPattern = (query == null || query.isBlank())
                ? null
                : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);

        Page<PersonalTransaction> result = transactions.searchActive(
                user.getId(), walletId, categoryId, type, scope, fromDate, toDate,
                searchPattern, PageRequest.of(boundedPage, boundedSize));

        return mapTransactionPage(result);
    }

    TransactionPageResponse mapTransactionPage(Page<PersonalTransaction> result) {
        List<UUID> ids = result.getContent().stream().map(PersonalTransaction::getId).toList();
        Map<UUID, List<TransactionAttachment>> byTx = ids.isEmpty()
                ? Map.of()
                : attachments.findByTransaction_IdInOrderBySortOrderAsc(ids).stream()
                .collect(Collectors.groupingBy(a -> a.getTransaction().getId()));

        List<TransactionResponse> content = result.getContent().stream()
                .map(tx -> toResponse(tx, byTx.getOrDefault(tx.getId(), List.of())))
                .toList();

        return new TransactionPageResponse(
                content, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(SessionPrincipal principal, UUID transactionId) {
        User user = access.requireActiveUser(principal);
        PersonalTransaction tx = transactions.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ApiException(404, "TRANSACTION_NOT_FOUND", "Transaction not found"));
        return toResponse(tx, attachments.findByTransaction_IdOrderBySortOrderAsc(tx.getId()));
    }

    @Override
    @Transactional
    public TransactionResponse createTransaction(SessionPrincipal principal, CreateTransactionRequest request) {
        TransactionScope scope = request.scope() == null ? TransactionScope.PERSONAL : request.scope();
        if (scope == TransactionScope.GROUP_MOVEMENT) {
            return createGroupMovement(principal, request);
        }
        return createPersonal(principal, request);
    }

    private TransactionResponse createPersonal(SessionPrincipal principal, CreateTransactionRequest request) {
        if (request.groupExpenseId() != null || request.settlementId() != null || request.groupFundEntryId() != null) {
            throw ApiException.invalid("scope", "Group source links are only allowed for GROUP_MOVEMENT scope");
        }
        if (request.categoryId() == null) {
            throw ApiException.invalid("categoryId", "Category is required for PERSONAL transactions");
        }
        User user = balanceSupport.lockActiveUser(principal);
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(request.walletId(), user.getId());
        BigDecimal amount = MoneyValidation.requirePositiveAmount(request.amount(), wallet.getCurrencyCode(), "amount");
        String note = normalizeOptionalNote(request.note());

        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
        if (category.getArchivedAt() != null || !category.getType().name().equals(request.type().name())) {
            throw ApiException.invalid("categoryId", "Category must be active and match transaction type");
        }
        String title = request.title() == null || request.title().isBlank()
                ? category.getName()
                : request.title().trim();

        String requestHash = IdempotencySupport.sha256(String.join("|",
                user.getId().toString(),
                wallet.getId().toString(),
                TransactionScope.PERSONAL.name(),
                category.getId().toString(),
                request.type().name(),
                MoneyValidation.format(amount),
                request.transactionDate().toString(),
                title,
                note == null ? "" : note
        ));

        var existing = transactions.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return handleExistingIdempotency(existing.get(), user.getId(), requestHash);
        }

        balanceSupport.requireWalletActive(wallet);
        PersonalTransaction tx = new PersonalTransaction();
        tx.setWallet(wallet);
        tx.setCategory(category);
        tx.setType(request.type());
        tx.setScope(TransactionScope.PERSONAL);
        tx.setAmount(amount);
        tx.setTransactionDate(request.transactionDate());
        tx.setTitle(title);
        tx.setNote(note);
        tx.setRequestId(request.requestId());
        tx.setRequestHash(requestHash);
        tx = transactions.saveAndFlush(tx);
        if (tx.getType() == TransactionType.EXPENSE) {
            balanceSupport.assertWalletReserveIntact(wallet);
            notificationEmitter.evaluateBudgetsForExpense(
                    user.getId(), category.getId(), wallet.getCurrencyCode(), tx.getTransactionDate());
        }
        return toResponse(tx, List.of());
    }

    private TransactionResponse createGroupMovement(SessionPrincipal principal, CreateTransactionRequest request) {
        if (request.categoryId() != null) {
            throw ApiException.invalid("categoryId", "categoryId must be null for GROUP_MOVEMENT transactions");
        }
        int sourceCount = (request.groupExpenseId() != null ? 1 : 0)
                + (request.settlementId() != null ? 1 : 0)
                + (request.groupFundEntryId() != null ? 1 : 0);
        if (sourceCount != 1) {
            throw ApiException.invalid("scope", "GROUP_MOVEMENT requires exactly one linked group source ID");
        }

        // Resolve parent group ID first so lock order stays strictly groups -> users -> wallets.
        UUID groupId;
        GroupExpense expense = null;
        Settlement settlement = null;
        GroupFundEntry fundEntry = null;
        if (request.groupExpenseId() != null) {
            expense = groupExpenses.findById(request.groupExpenseId())
                    .orElseThrow(() -> new ApiException(404, "GROUP_EXPENSE_NOT_FOUND", "Group expense not found"));
            groupId = expense.getGroup().getId();
        } else if (request.settlementId() != null) {
            settlement = settlements.findById(request.settlementId())
                    .orElseThrow(() -> new ApiException(404, "SETTLEMENT_NOT_FOUND", "Settlement not found"));
            groupId = settlement.getGroup().getId();
        } else {
            fundEntry = groupFundEntries.findById(request.groupFundEntryId())
                    .orElseThrow(() -> new ApiException(404, "FUND_ENTRY_NOT_FOUND", "Group fund entry not found"));
            groupId = fundEntry.getGroupWallet().getGroup().getId();
        }

        access.lockGroup(groupId);
        User user = balanceSupport.lockActiveUser(principal);
        access.requireActiveMember(groupId, user.getId());
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(request.walletId(), user.getId());
        BigDecimal amount = MoneyValidation.requirePositiveAmount(request.amount(), wallet.getCurrencyCode(), "amount");
        String note = normalizeOptionalNote(request.note());
        String defaultTitle;

        CurrencyCode groupCurrency;
        TransactionType expectedType;
        BigDecimal expectedAmount;
        if (expense != null) {
            if (expense.getFundingSource() != FundingSource.MEMBERS || expense.getPaidByMember() == null
                    || expense.getPaidByMember().getUser() == null
                    || !expense.getPaidByMember().getUser().getId().equals(user.getId())) {
                throw new ApiException(403, "GROUP_MOVEMENT_FORBIDDEN",
                        "Only the paying member of a MEMBERS expense can record it to a personal wallet");
            }
            groupCurrency = expense.getGroup().getCurrencyCode();
            expectedType = TransactionType.EXPENSE;
            expectedAmount = expense.getAmount();
            defaultTitle = expense.getTitle();
        } else if (settlement != null) {
            boolean isPayer = settlement.getPayerMember().getUser() != null
                    && settlement.getPayerMember().getUser().getId().equals(user.getId());
            boolean isReceiver = settlement.getReceiverMember().getUser() != null
                    && settlement.getReceiverMember().getUser().getId().equals(user.getId());
            if (!isPayer && !isReceiver) {
                throw new ApiException(403, "GROUP_MOVEMENT_FORBIDDEN",
                        "Only the settlement payer or receiver can record it to a personal wallet");
            }
            groupCurrency = settlement.getGroup().getCurrencyCode();
            expectedType = isPayer ? TransactionType.EXPENSE : TransactionType.INCOME;
            expectedAmount = settlement.getAmount();
            defaultTitle = isPayer
                    ? "Debt payment to " + settlement.getReceiverMember().getDisplayName()
                    : "Debt received from " + settlement.getPayerMember().getDisplayName();
        } else {
            if (fundEntry.getType() == GroupFundEntryType.EXPENSE || fundEntry.getMember() == null
                    || fundEntry.getMember().getUser() == null
                    || !fundEntry.getMember().getUser().getId().equals(user.getId())) {
                throw new ApiException(403, "GROUP_MOVEMENT_FORBIDDEN",
                        "Only the contributing or refunded member can record this fund entry");
            }
            groupCurrency = fundEntry.getGroupWallet().getGroup().getCurrencyCode();
            expectedType = fundEntry.getType() == GroupFundEntryType.CONTRIBUTION
                    ? TransactionType.EXPENSE
                    : TransactionType.INCOME;
            expectedAmount = fundEntry.getAmount();
            defaultTitle = fundEntry.getType() == GroupFundEntryType.CONTRIBUTION
                    ? "Group fund contribution"
                    : "Group fund refund";
        }

        if (wallet.getCurrencyCode() != groupCurrency) {
            throw ApiException.invalid("walletId", "Wallet currency must match the group currency");
        }
        if (request.type() != expectedType) {
            throw ApiException.invalid("type", "Transaction type must be " + expectedType + " for this group link");
        }
        if (amount.compareTo(expectedAmount) != 0) {
            throw ApiException.invalid("amount", "Amount must match the linked group record");
        }

        String title = request.title() == null || request.title().isBlank() ? defaultTitle : request.title().trim();
        String sourceKey = expense != null ? "E:" + expense.getId()
                : settlement != null ? "S:" + settlement.getId()
                : "F:" + fundEntry.getId();
        String requestHash = IdempotencySupport.sha256(String.join("|",
                user.getId().toString(),
                wallet.getId().toString(),
                TransactionScope.GROUP_MOVEMENT.name(),
                sourceKey,
                request.type().name(),
                MoneyValidation.format(amount),
                request.transactionDate().toString(),
                title,
                note == null ? "" : note
        ));

        var existing = transactions.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return handleExistingIdempotency(existing.get(), user.getId(), requestHash);
        }

        balanceSupport.requireWalletActive(wallet);
        ensureUniqueActiveGroupLink(user.getId(), expense, settlement, fundEntry, null);

        PersonalTransaction tx = new PersonalTransaction();
        tx.setWallet(wallet);
        tx.setCategory(null);
        tx.setType(request.type());
        tx.setScope(TransactionScope.GROUP_MOVEMENT);
        tx.setAmount(amount);
        tx.setTransactionDate(request.transactionDate());
        tx.setTitle(title);
        tx.setNote(note);
        tx.setGroupExpense(expense);
        tx.setSettlement(settlement);
        tx.setGroupFundEntry(fundEntry);
        tx.setRequestId(request.requestId());
        tx.setRequestHash(requestHash);
        tx = transactions.saveAndFlush(tx);
        if (tx.getType() == TransactionType.EXPENSE) {
            balanceSupport.assertWalletReserveIntact(wallet);
        }
        return toResponse(tx, List.of());
    }

    @Override
    @Transactional
    public TransactionResponse updateTransaction(
            SessionPrincipal principal,
            UUID transactionId,
            UpdateTransactionRequest request
    ) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalTransaction tx = transactions.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ApiException(404, "TRANSACTION_NOT_FOUND", "Transaction not found"));
        if (tx.isDeleted()) {
            throw new ApiException(409, "TRANSACTION_DELETED", "Deleted transaction cannot be edited");
        }
        if (!tx.getVersion().equals(request.version())) {
            throw new ApiException(409, "TRANSACTION_VERSION_CONFLICT",
                    "Transaction changed; reload before saving");
        }

        PersonalWallet currentWallet = tx.getWallet();
        PersonalWallet targetWallet = currentWallet;
        if (request.walletId() != null && !request.walletId().equals(currentWallet.getId())) {
            // Lock wallets in ascending UUID order to avoid deadlocks.
            UUID firstId = currentWallet.getId().compareTo(request.walletId()) < 0
                    ? currentWallet.getId() : request.walletId();
            UUID secondId = firstId.equals(currentWallet.getId())
                    ? request.walletId() : currentWallet.getId();
            balanceSupport.lockOwnedWallet(firstId, user.getId());
            balanceSupport.lockOwnedWallet(secondId, user.getId());
            targetWallet = balanceSupport.requireOwnedWallet(request.walletId(), user.getId());
            if (targetWallet.getCurrencyCode() != currentWallet.getCurrencyCode()) {
                throw ApiException.invalid("walletId", "Cannot move transaction to a wallet with another currency");
            }
            balanceSupport.requireWalletActive(currentWallet);
            balanceSupport.requireWalletActive(targetWallet);
            tx.setWallet(targetWallet);
        } else {
            balanceSupport.lockOwnedWallet(currentWallet.getId(), user.getId());
            balanceSupport.requireWalletActive(currentWallet);
        }

        if (tx.getScope() == TransactionScope.GROUP_MOVEMENT) {
            if (request.categoryId() != null) {
                throw ApiException.invalid("categoryId", "GROUP_MOVEMENT transactions cannot have a category");
            }
            if ((request.type() != null && request.type() != tx.getType())
                    || (request.amount() != null && request.amount().compareTo(tx.getAmount()) != 0)
                    || (request.transactionDate() != null && !request.transactionDate().equals(tx.getTransactionDate()))) {
                throw new ApiException(409, "GROUP_MOVEMENT_LOCKED",
                        "Cannot change type, amount, or date on a linked GROUP_MOVEMENT transaction");
            }
        } else {
            TransactionType targetType = request.type() != null ? request.type() : tx.getType();
            Category targetCategory = tx.getCategory();
            if (request.categoryId() != null && !request.categoryId().equals(targetCategory.getId())) {
                targetCategory = categories.findById(request.categoryId())
                        .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
                if (targetCategory.getArchivedAt() != null) {
                    throw ApiException.invalid("categoryId", "Cannot switch to an archived category");
                }
            }
            if (!targetCategory.getType().name().equals(targetType.name())) {
                throw ApiException.invalid("categoryId", "Category type must match transaction type");
            }
            tx.setType(targetType);
            tx.setCategory(targetCategory);
            if (request.amount() != null) {
                tx.setAmount(MoneyValidation.requirePositiveAmount(
                        request.amount(), targetWallet.getCurrencyCode(), "amount"));
            }
            if (request.transactionDate() != null) {
                tx.setTransactionDate(request.transactionDate());
            }
        }

        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.invalid("title", "Title must not be blank");
            }
            tx.setTitle(request.title().trim());
        }
        if (request.note() != null) {
            tx.setNote(normalizeOptionalNote(request.note()));
        }

        transactions.flush();
        balanceSupport.assertWalletReserveIntact(currentWallet);
        if (!targetWallet.getId().equals(currentWallet.getId())) {
            balanceSupport.assertWalletReserveIntact(targetWallet);
        }
        if (tx.getScope() == TransactionScope.PERSONAL && tx.getType() == TransactionType.EXPENSE) {
            notificationEmitter.evaluateBudgetsForExpense(
                    user.getId(), tx.getCategory().getId(), targetWallet.getCurrencyCode(), tx.getTransactionDate());
        }
        return toResponse(tx, attachments.findByTransaction_IdOrderBySortOrderAsc(tx.getId()));
    }

    @Override
    @Transactional
    public TransactionResponse deleteTransaction(SessionPrincipal principal, UUID transactionId) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalTransaction tx = transactions.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ApiException(404, "TRANSACTION_NOT_FOUND", "Transaction not found"));
        balanceSupport.lockOwnedWallet(tx.getWallet().getId(), user.getId());
        if (tx.isDeleted()) {
            throw new ApiException(409, "TRANSACTION_ALREADY_DELETED", "Transaction is already deleted");
        }
        Instant now = Instant.now();
        tx.setDeletedAt(now);
        tx.setUndoExpiresAt(now.plusSeconds(UNDO_WINDOW_SECONDS));
        transactions.flush();
        balanceSupport.assertWalletReserveIntact(tx.getWallet());
        return toResponse(tx, attachments.findByTransaction_IdOrderBySortOrderAsc(tx.getId()));
    }

    @Override
    @Transactional
    public TransactionResponse undoDeleteTransaction(SessionPrincipal principal, UUID transactionId) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalTransaction tx = transactions.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ApiException(404, "TRANSACTION_NOT_FOUND", "Transaction not found"));
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(tx.getWallet().getId(), user.getId());
        if (!tx.isDeleted()) {
            throw new ApiException(409, "TRANSACTION_NOT_DELETED", "Transaction is not deleted");
        }
        Instant now = Instant.now();
        if (now.isAfter(tx.getUndoExpiresAt())) {
            throw new ApiException(409, "UNDO_WINDOW_EXPIRED", "7-second undo window has expired");
        }
        balanceSupport.requireWalletActive(wallet);
        if (tx.getScope() == TransactionScope.GROUP_MOVEMENT) {
            ensureUniqueActiveGroupLink(user.getId(), tx.getGroupExpense(), tx.getSettlement(),
                    tx.getGroupFundEntry(), tx.getId());
        }
        tx.setDeletedAt(null);
        tx.setUndoExpiresAt(null);
        transactions.flush();
        balanceSupport.assertWalletReserveIntact(wallet);
        if (tx.getScope() == TransactionScope.PERSONAL && tx.getType() == TransactionType.EXPENSE) {
            notificationEmitter.evaluateBudgetsForExpense(
                    user.getId(), tx.getCategory().getId(), wallet.getCurrencyCode(), tx.getTransactionDate());
        }
        return toResponse(tx, attachments.findByTransaction_IdOrderBySortOrderAsc(tx.getId()));
    }

    @Override
    @Transactional
    public AttachmentResponse addAttachment(
            SessionPrincipal principal,
            UUID transactionId,
            AddAttachmentRequest request
    ) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalTransaction tx = transactions.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ApiException(404, "TRANSACTION_NOT_FOUND", "Transaction not found"));
        if (tx.isDeleted()) {
            throw new ApiException(409, "TRANSACTION_DELETED", "Cannot attach files to a deleted transaction");
        }
        int sortOrder = request.sortOrder() != null
                ? request.sortOrder()
                : attachments.findMaxSortOrderByTransactionId(tx.getId()) + 1;
        TransactionAttachment att = new TransactionAttachment();
        att.setTransaction(tx);
        att.setStorageKey(request.storageKey().trim());
        att.setOriginalName(request.originalName().trim());
        att.setContentType(request.contentType().trim());
        att.setSizeBytes(request.sizeBytes());
        att.setSortOrder(sortOrder);
        att = attachments.saveAndFlush(att);
        return toAttachmentResponse(att);
    }

    @Override
    @Transactional
    public void deleteAttachment(SessionPrincipal principal, UUID transactionId, UUID attachmentId) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalTransaction tx = transactions.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ApiException(404, "TRANSACTION_NOT_FOUND", "Transaction not found"));
        if (tx.isDeleted()) {
            throw new ApiException(409, "TRANSACTION_DELETED", "Cannot remove attachments from a deleted transaction");
        }
        TransactionAttachment att = attachments.findByIdAndTransaction_Id(attachmentId, tx.getId())
                .orElseThrow(() -> new ApiException(404, "ATTACHMENT_NOT_FOUND", "Attachment not found"));
        attachments.delete(att);
        attachments.flush();
    }

    private TransactionResponse handleExistingIdempotency(PersonalTransaction found, UUID userId, String requestHash) {
        if (!found.getWallet().getUser().getId().equals(userId)) {
            throw new ApiException(409, "IDEMPOTENCY_CONFLICT", "requestId belongs to another user");
        }
        IdempotencySupport.verifySameHash(found.getRequestHash(), requestHash);
        return toResponse(found, attachments.findByTransaction_IdOrderBySortOrderAsc(found.getId()));
    }

    private void ensureUniqueActiveGroupLink(
            UUID userId,
            GroupExpense expense,
            Settlement settlement,
            GroupFundEntry fundEntry,
            UUID excludeTxId
    ) {
        boolean exists = (expense != null && transactions.existsActiveGroupExpenseLink(userId, expense.getId(), excludeTxId))
                || (settlement != null && transactions.existsActiveSettlementLink(userId, settlement.getId(), excludeTxId))
                || (fundEntry != null && transactions.existsActiveGroupFundEntryLink(userId, fundEntry.getId(), excludeTxId));
        if (exists) {
            throw new ApiException(409, "DUPLICATE_GROUP_MOVEMENT",
                    "This group financial record is already linked to an active personal transaction");
        }
    }

    private static String normalizeOptionalNote(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }

    private static AttachmentResponse toAttachmentResponse(TransactionAttachment a) {
        return new AttachmentResponse(
                a.getId(), a.getStorageKey(), a.getOriginalName(),
                a.getContentType(), a.getSizeBytes(), a.getSortOrder(), a.getCreatedAt());
    }

    private static TransactionResponse toResponse(PersonalTransaction tx, List<TransactionAttachment> attList) {
        return new TransactionResponse(
                tx.getId(),
                tx.getWallet().getId(),
                tx.getWallet().getName(),
                tx.getWallet().getCurrencyCode(),
                tx.getCategory() != null ? tx.getCategory().getId() : null,
                tx.getCategory() != null ? tx.getCategory().getName() : null,
                tx.getType(),
                tx.getScope(),
                MoneyValidation.format(tx.getAmount()),
                tx.getTransactionDate(),
                tx.getTitle(),
                tx.getNote(),
                tx.getGroupExpense() != null ? tx.getGroupExpense().getId() : null,
                tx.getSettlement() != null ? tx.getSettlement().getId() : null,
                tx.getGroupFundEntry() != null ? tx.getGroupFundEntry().getId() : null,
                tx.isDeleted(),
                tx.getDeletedAt(),
                tx.getUndoExpiresAt(),
                tx.getVersion(),
                tx.getRequestId(),
                attList.stream().map(PersonalTransactionServiceImpl::toAttachmentResponse).toList(),
                tx.getCreatedAt()
        );
    }
}
