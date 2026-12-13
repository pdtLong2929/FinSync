package com.finsync.finance.dto;

import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class TransactionDtos {
    private TransactionDtos() {
    }

    public enum TransactionType {
        INCOME,
        EXPENSE
    }

    public enum TransactionScope {
        PERSONAL,
        GROUP_MOVEMENT
    }

    public record CategoryResponse(
        String id,
        String name,
        TransactionType type,
        boolean archived
    ) {
    }

    public record CategoryListResponse(List<CategoryResponse> items) {
    }

    public record TransactionCreateRequest(
        @NotNull Long walletId,
        Long categoryId,
        @NotNull TransactionType type,
        TransactionScope scope,
        Long groupExpenseId,
        Long settlementId,
        Long groupFundEntryId,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate transactionDate,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String note
    ) {
    }

    public record TransactionUpdateRequest(
        @NotNull Long version,
        Long walletId,
        Long categoryId,
        TransactionType type,
        @Valid MoneyValue amount,
        LocalDate transactionDate,
        @Size(max = 200) String title,
        @Size(max = 2000) String note
    ) {
    }

    public record TransactionAttachmentResponse(
        String id,
        String originalName,
        String contentType,
        long sizeBytes,
        String downloadPath,
        String downloadToken,
        Instant tokenExpiresAt
    ) {
    }

    public record TransactionResponse(
        String id,
        String walletId,
        String categoryId,
        String categoryName,
        String groupExpenseId,
        String settlementId,
        String groupFundEntryId,
        TransactionType type,
        TransactionScope scope,
        MoneyValue amount,
        LocalDate transactionDate,
        String title,
        String note,
        List<TransactionAttachmentResponse> attachments,
        long version
    ) {
    }

    public record PageInfo(String nextCursor, boolean hasMore) {
    }

    public record TransactionPageResponse(
        List<TransactionResponse> items,
        PageInfo page
    ) {
    }

    public record UndoReceipt(
        String transactionId,
        Instant undoExpiresAt
    ) {
    }

    public record TransactionFilters(
        String query,
        TransactionType type,
        Long walletId,
        Long categoryId,
        LocalDate dateFrom,
        LocalDate dateTo,
        String amountFrom,
        String amountTo,
        String cursor,
        int pageSize
    ) {
    }

    public record AttachmentDownload(
        byte[] content,
        String contentType,
        String originalName
    ) {
    }
}
