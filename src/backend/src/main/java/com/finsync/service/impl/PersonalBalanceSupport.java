package com.finsync.service.impl;

import com.finsync.dto.PersonalFinanceDtos.WalletResponse;
import com.finsync.entity.PersonalWallet;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.UserStatus;
import com.finsync.entity.enums.WalletType;
import com.finsync.exception.ApiException;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.repository.PersonalWalletRepository;
import com.finsync.repository.SavingsContributionRepository;
import com.finsync.repository.UserRepository;
import com.finsync.repository.WalletTransferRepository;
import com.finsync.security.SessionPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shared locking, validation, and ledger balance calculations for personal wallets. */
@Component
@RequiredArgsConstructor
public class PersonalBalanceSupport {

    private final UserRepository users;
    private final PersonalWalletRepository wallets;
    private final PersonalTransactionRepository transactions;
    private final WalletTransferRepository transfers;
    private final SavingsContributionRepository savingsContributions;

    public User lockActiveUser(SessionPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized();
        }
        User user = users.findByIdForUpdate(principal.userId()).orElseThrow(ApiException::unauthorized);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(403, "ACCOUNT_LOCKED", "Account is locked");
        }
        return user;
    }

    public PersonalWallet requireOwnedWallet(UUID walletId, UUID userId) {
        return wallets.findByIdAndUser_Id(walletId, userId)
                .orElseThrow(() -> new ApiException(404, "WALLET_NOT_FOUND", "Wallet not found"));
    }

    public PersonalWallet lockOwnedWallet(UUID walletId, UUID userId) {
        return wallets.findByIdAndUserIdForUpdate(walletId, userId)
                .orElseThrow(() -> new ApiException(404, "WALLET_NOT_FOUND", "Wallet not found"));
    }

    public void requireWalletActive(PersonalWallet wallet) {
        if (wallet.isArchived()) {
            throw new ApiException(409, "WALLET_ARCHIVED", "Archived wallet cannot receive new entries");
        }
    }

    public static void validateOpeningBalance(BigDecimal openingBalance, WalletType type) {
        if (openingBalance.signum() < 0 && type != WalletType.CREDIT_CARD) {
            throw ApiException.invalid("openingBalance",
                    "Only CREDIT_CARD wallets may have a negative opening balance");
        }
    }

    /** Computes authoritative balance from openingBalance + signed active transactions + net transfers. */
    public BigDecimal computeWalletBalance(PersonalWallet wallet) {
        BigDecimal txNet = transactions.sumActiveSignedAmountByWalletId(wallet.getId());
        BigDecimal in = transfers.sumIncomingByWalletId(wallet.getId());
        BigDecimal out = transfers.sumOutgoingByWalletId(wallet.getId());
        return computeNet(wallet.getOpeningBalance(), txNet, in, out);
    }

    public BigDecimal computeWalletReserved(UUID walletId) {
        return savingsContributions.sumNetReservedByWalletId(walletId);
    }

    public void assertWalletReserveIntact(PersonalWallet wallet) {
        BigDecimal reserved = computeWalletReserved(wallet.getId());
        if (reserved.signum() > 0) {
            BigDecimal current = computeWalletBalance(wallet);
            BudgetAndSavingsMath.assertReservePreserved(current, reserved);
        }
    }

    public static BigDecimal computeNet(BigDecimal opening, BigDecimal txNet, BigDecimal transfersIn, BigDecimal transfersOut) {
        return opening.add(txNet).add(transfersIn).subtract(transfersOut);
    }

    public static Map<CurrencyCode, String> computeNetWorthByCurrency(List<WalletResponse> walletResponses) {
        Map<CurrencyCode, BigDecimal> totals = new EnumMap<>(CurrencyCode.class);
        totals.put(CurrencyCode.VND, BigDecimal.ZERO);
        totals.put(CurrencyCode.USD, BigDecimal.ZERO);
        for (WalletResponse w : walletResponses) {
            totals.merge(w.currencyCode(), new BigDecimal(w.currentBalance()), BigDecimal::add);
        }
        Map<CurrencyCode, String> formatted = new EnumMap<>(CurrencyCode.class);
        totals.forEach((currency, sum) -> formatted.put(currency, MoneyValidation.format(sum)));
        return formatted;
    }

    public WalletResponse toWalletResponse(PersonalWallet wallet) {
        BigDecimal current = computeWalletBalance(wallet);
        BigDecimal reserved = computeWalletReserved(wallet.getId());
        BigDecimal available = current.subtract(reserved);
        return new WalletResponse(
                wallet.getId(),
                wallet.getName(),
                wallet.getType(),
                wallet.getCurrencyCode(),
                MoneyValidation.format(wallet.getOpeningBalance()),
                MoneyValidation.format(current),
                MoneyValidation.format(reserved),
                MoneyValidation.format(available),
                wallet.getColorKey(),
                wallet.isArchived(),
                wallet.getArchivedAt(),
                wallet.getVersion(),
                wallet.getCreatedAt()
        );
    }
}
