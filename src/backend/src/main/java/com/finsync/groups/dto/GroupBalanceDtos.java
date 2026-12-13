package com.finsync.groups.dto;

import com.finsync.finance.dto.WalletDtos.MoneyValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class GroupBalanceDtos {
    private GroupBalanceDtos() {}

    public record MemberBalance(String memberId, String displayName, MoneyValue netBalance) {}
    public record DebtSuggestion(String payerMemberId, String receiverMemberId, MoneyValue amount) {}
    public record GroupBalancesResponse(String currency, List<MemberBalance> members,
                                        List<DebtSuggestion> suggestions) {}

    public record SettlementCreateRequest(
        @NotNull Long payerMemberId,
        @NotNull Long receiverMemberId,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate settlementDate,
        @Size(max = 2000) String note
    ) {}

    public record SettlementResponse(
        String id, String payerMemberId, String payerDisplayName,
        String receiverMemberId, String receiverDisplayName,
        MoneyValue amount, LocalDate settlementDate, String note, String status
    ) {}

    public record SettlementPageResponse(List<SettlementResponse> items,
                                         com.finsync.finance.dto.TransactionDtos.PageInfo page) {}

    public record FundEntryCreateRequest(
        @NotNull String type,
        @NotNull Long memberId,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate entryDate,
        @Size(max = 2000) String note
    ) {}

    public record FundEntryResponse(
        String id, String type, String memberId, String memberDisplayName,
        MoneyValue amount, LocalDate entryDate, String note
    ) {}

    public record FundEntryPageResponse(List<FundEntryResponse> items,
                                        com.finsync.finance.dto.TransactionDtos.PageInfo page) {}
}
