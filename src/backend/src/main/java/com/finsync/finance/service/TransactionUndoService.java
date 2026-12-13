package com.finsync.finance.service;

import com.finsync.finance.dto.TransactionDtos.TransactionScope;
import com.finsync.finance.dto.TransactionDtos.TransactionResponse;
import com.finsync.finance.dto.TransactionDtos.UndoReceipt;
import com.finsync.finance.entity.PersonalTransactionEntity;
import com.finsync.finance.repository.TransactionRepository;
import com.finsync.finance.repository.WalletRepository;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransactionUndoService {

    private static final long UNDO_WINDOW_SECONDS = 7;
    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final TransactionService transactionService;
    private final BudgetThresholdService budgetThresholdService;

    public TransactionUndoService(
        TransactionRepository transactionRepository,
        WalletRepository walletRepository,
        TransactionService transactionService,
        BudgetThresholdService budgetThresholdService
    ) {
        this.transactionRepository = transactionRepository;
        this.walletRepository = walletRepository;
        this.transactionService = transactionService;
        this.budgetThresholdService = budgetThresholdService;
    }

    @Transactional
    public UndoReceipt delete(Long userId, Long transactionId) {
        ensureActiveUser(userId);
        lockActiveUser(userId);
        PersonalTransactionEntity transaction = ownedTransaction(userId, transactionId);
        requirePersonalTransaction(transaction);
        if (transaction.getDeletedAt() != null) {
            throw conflict("Transaction is already deleted.");
        }
        Instant deletedAt = Instant.now();
        Instant undoExpiresAt = deletedAt.plusSeconds(UNDO_WINDOW_SECONDS);
        transaction.softDelete(deletedAt, undoExpiresAt);
        transactionRepository.saveAndFlush(transaction);
        return new UndoReceipt(transactionId.toString(), undoExpiresAt);
    }

    @Transactional
    public TransactionResponse restore(Long userId, Long transactionId) {
        ensureActiveUser(userId);
        lockActiveUser(userId);
        PersonalTransactionEntity transaction = ownedTransaction(userId, transactionId);
        requirePersonalTransaction(transaction);
        if (transaction.getDeletedAt() == null
            || transaction.getUndoExpiresAt() == null
            || !Instant.now().isBefore(transaction.getUndoExpiresAt())) {
            throw conflict("The transaction undo period has expired or was already used.");
        }
        transaction.restore(Instant.now());
        transactionRepository.saveAndFlush(transaction);
        if ("EXPENSE".equals(transaction.getType()) && "PERSONAL".equals(transaction.getScope())) {
            budgetThresholdService.evaluateForExpense(
                userId,
                transaction.getCategory().getId(),
                transaction.getWallet().getCurrencyCode(),
                transaction.getTransactionDate()
            );
        }
        return transactionService.toResponse(userId, transaction);
    }

    private PersonalTransactionEntity ownedTransaction(Long userId, Long transactionId) {
        return transactionRepository.findByIdAndWallet_UserId(transactionId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found."));
    }

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private void lockActiveUser(Long userId) {
        transactionRepository.lockActiveUser(userId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Active user account required."
            ));
    }

    private static void requirePersonalTransaction(PersonalTransactionEntity transaction) {
        if (!TransactionScope.PERSONAL.name().equals(transaction.getScope())) {
            throw conflict("Group movements cannot be edited or deleted.");
        }
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
