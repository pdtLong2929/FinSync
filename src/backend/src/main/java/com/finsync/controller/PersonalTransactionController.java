package com.finsync.controller;

import com.finsync.dto.PersonalFinanceDtos.*;
import com.finsync.entity.enums.TransactionScope;
import com.finsync.entity.enums.TransactionType;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.PersonalTransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class PersonalTransactionController {

    private final PersonalTransactionService transactions;

    @GetMapping
    public TransactionPageResponse list(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) UUID walletId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionScope scope,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return transactions.listTransactions(
                principal, walletId, categoryId, type, scope, fromDate, toDate, query, page, size);
    }

    @GetMapping("/{transactionId}")
    public TransactionResponse get(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID transactionId
    ) {
        return transactions.getTransaction(principal, transactionId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse create(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody CreateTransactionRequest request
    ) {
        return transactions.createTransaction(principal, request);
    }

    @PatchMapping("/{transactionId}")
    public TransactionResponse update(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID transactionId,
            @Valid @RequestBody UpdateTransactionRequest request
    ) {
        return transactions.updateTransaction(principal, transactionId, request);
    }

    @DeleteMapping("/{transactionId}")
    public TransactionResponse delete(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID transactionId
    ) {
        return transactions.deleteTransaction(principal, transactionId);
    }

    @PostMapping("/{transactionId}/undo")
    public TransactionResponse undo(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID transactionId
    ) {
        return transactions.undoDeleteTransaction(principal, transactionId);
    }

    @PostMapping("/{transactionId}/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentResponse addAttachment(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID transactionId,
            @Valid @RequestBody AddAttachmentRequest request
    ) {
        return transactions.addAttachment(principal, transactionId, request);
    }

    @DeleteMapping("/{transactionId}/attachments/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAttachment(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID transactionId,
            @PathVariable UUID attachmentId
    ) {
        transactions.deleteAttachment(principal, transactionId, attachmentId);
    }
}
