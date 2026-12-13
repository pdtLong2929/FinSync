package com.finsync.finance.dto;

import com.finsync.finance.dto.WalletDtos.MoneyValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;

public final class TransferDtos {
    private TransferDtos() {
    }

    public record TransferInput(
        @NotNull @Positive Long fromWalletId,
        @NotNull @Positive Long toWalletId,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate transferDate
    ) {
    }

    public record TransferConfirmationRequest(
        @NotNull @Positive Long fromWalletId,
        @NotNull @Positive Long toWalletId,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate transferDate,
        @NotNull @Valid MoneyValue expectedSourceBalance,
        @NotNull @Valid MoneyValue expectedDestinationBalance
    ) {
        public TransferInput toInput() {
            return new TransferInput(fromWalletId, toWalletId, amount, transferDate);
        }
    }

    public record TransferPreview(
        MoneyValue sourceBalanceBefore,
        MoneyValue sourceBalanceAfter,
        MoneyValue destinationBalanceBefore,
        MoneyValue destinationBalanceAfter,
        boolean canConfirm,
        String message
    ) {
    }

    public record TransferResponse(
        String id,
        String fromWalletId,
        String toWalletId,
        MoneyValue amount,
        LocalDate transferDate
    ) {
    }

    public record PageInfo(String nextCursor, boolean hasMore) {
    }

    public record TransferPage(List<TransferResponse> items, PageInfo page) {
    }
}
