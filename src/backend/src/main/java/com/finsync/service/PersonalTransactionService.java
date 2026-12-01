package com.finsync.service;

import com.finsync.dto.PersonalFinanceDtos.*;
import com.finsync.entity.enums.TransactionScope;
import com.finsync.entity.enums.TransactionType;
import com.finsync.security.SessionPrincipal;

import java.time.LocalDate;
import java.util.UUID;

public interface PersonalTransactionService {
    TransactionPageResponse listTransactions(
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
    );
    TransactionResponse getTransaction(SessionPrincipal principal, UUID transactionId);
    TransactionResponse createTransaction(SessionPrincipal principal, CreateTransactionRequest request);
    TransactionResponse updateTransaction(SessionPrincipal principal, UUID transactionId, UpdateTransactionRequest request);
    TransactionResponse deleteTransaction(SessionPrincipal principal, UUID transactionId);
    TransactionResponse undoDeleteTransaction(SessionPrincipal principal, UUID transactionId);
    AttachmentResponse addAttachment(SessionPrincipal principal, UUID transactionId, AddAttachmentRequest request);
    void deleteAttachment(SessionPrincipal principal, UUID transactionId, UUID attachmentId);
}
