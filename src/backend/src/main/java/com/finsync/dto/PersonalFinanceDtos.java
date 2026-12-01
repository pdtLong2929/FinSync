package com.finsync.dto;

import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.TransactionScope;
import com.finsync.entity.enums.TransactionType;
import com.finsync.entity.enums.WalletType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PersonalFinanceDtos {
    private PersonalFinanceDtos() {}

    public record CreateWalletRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull WalletType type,
            @NotNull CurrencyCode currencyCode,
            BigDecimal openingBalance,
            @Size(max = 30) String colorKey
    ) {}

    public record UpdateWalletRequest(
            @NotNull Long version,
            @Size(max = 100) String name,
            CurrencyCode currencyCode,
            BigDecimal openingBalance,
            @Size(max = 30) String colorKey
    ) {}

    public record WalletResponse(
            UUID id,
            String name,
            WalletType type,
            CurrencyCode currencyCode,
            String openingBalance,
            String currentBalance,
            String reservedBalance,
            String availableBalance,
            String colorKey,
            boolean archived,
            Instant archivedAt,
            long version,
            Instant createdAt
    ) {}

    public record WalletOverviewResponse(
            List<WalletResponse> wallets,
            Map<CurrencyCode, String> netWorthByCurrency
    ) {}

    public record AddAttachmentRequest(
            @NotBlank @Size(max = 512) String storageKey,
            @NotBlank @Size(max = 255) String originalName,
            @NotBlank @Size(max = 100) String contentType,
            @NotNull @Positive Long sizeBytes,
            @Min(0) Integer sortOrder
    ) {}

    public record AttachmentResponse(
            UUID id,
            String storageKey,
            String originalName,
            String contentType,
            long sizeBytes,
            int sortOrder,
            Instant createdAt
    ) {}

    public record CreateTransactionRequest(
            @NotNull UUID requestId,
            @NotNull UUID walletId,
            UUID categoryId,
            @NotNull TransactionType type,
            TransactionScope scope,
            @NotNull @Positive BigDecimal amount,
            @NotNull LocalDate transactionDate,
            @Size(max = 200) String title,
            @Size(max = 2000) String note,
            UUID groupExpenseId,
            UUID settlementId,
            UUID groupFundEntryId
    ) {}

    public record UpdateTransactionRequest(
            @NotNull Long version,
            UUID walletId,
            UUID categoryId,
            TransactionType type,
            BigDecimal amount,
            LocalDate transactionDate,
            @Size(max = 200) String title,
            @Size(max = 2000) String note
    ) {}

    public record TransactionResponse(
            UUID id,
            UUID walletId,
            String walletName,
            CurrencyCode currencyCode,
            UUID categoryId,
            String categoryName,
            TransactionType type,
            TransactionScope scope,
            String amount,
            LocalDate transactionDate,
            String title,
            String note,
            UUID groupExpenseId,
            UUID settlementId,
            UUID groupFundEntryId,
            boolean deleted,
            Instant deletedAt,
            Instant undoExpiresAt,
            long version,
            UUID requestId,
            List<AttachmentResponse> attachments,
            Instant createdAt
    ) {}

    public record TransactionPageResponse(
            List<TransactionResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record CreateTransferRequest(
            @NotNull UUID requestId,
            @NotNull UUID fromWalletId,
            @NotNull UUID toWalletId,
            @NotNull @Positive BigDecimal amount,
            @NotNull LocalDate transferDate,
            @Size(max = 2000) String note
    ) {}

    public record TransferResponse(
            UUID id,
            UUID fromWalletId,
            String fromWalletName,
            UUID toWalletId,
            String toWalletName,
            CurrencyCode currencyCode,
            String amount,
            LocalDate transferDate,
            String note,
            UUID requestId,
            Instant createdAt
    ) {}
}
