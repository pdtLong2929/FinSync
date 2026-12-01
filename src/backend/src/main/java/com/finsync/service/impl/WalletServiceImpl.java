package com.finsync.service.impl;

import com.finsync.dto.PersonalFinanceDtos.*;
import com.finsync.entity.PersonalWallet;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.exception.ApiException;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.repository.PersonalWalletRepository;
import com.finsync.repository.SavingsContributionRepository;
import com.finsync.repository.WalletTransferRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final PersonalWalletRepository wallets;
    private final PersonalTransactionRepository transactions;
    private final WalletTransferRepository transfers;
    private final SavingsContributionRepository savingsContributions;

    @Override
    @Transactional(readOnly = true)
    public WalletOverviewResponse overview(SessionPrincipal principal, boolean includeArchived) {
        User user = access.requireActiveUser(principal);
        List<PersonalWallet> allWallets = wallets.findByUser_IdOrderByCreatedAtAsc(user.getId());
        List<WalletResponse> allResponses = allWallets.stream()
                .map(balanceSupport::toWalletResponse)
                .toList();
        var netWorth = PersonalBalanceSupport.computeNetWorthByCurrency(allResponses);
        List<WalletResponse> visible = includeArchived
                ? allResponses
                : allResponses.stream().filter(w -> !w.archived()).toList();
        return new WalletOverviewResponse(visible, netWorth);
    }

    @Override
    @Transactional
    public WalletResponse createWallet(SessionPrincipal principal, CreateWalletRequest request) {
        User user = balanceSupport.lockActiveUser(principal);
        String name = normalizeRequiredText(request.name(), "name", 100);
        String colorKey = request.colorKey() == null || request.colorKey().isBlank()
                ? "violet"
                : normalizeRequiredText(request.colorKey(), "colorKey", 30);
        BigDecimal opening = request.openingBalance() == null
                ? MoneyValidation.requireSignedAmount(BigDecimal.ZERO, request.currencyCode(), "openingBalance")
                : MoneyValidation.requireSignedAmount(request.openingBalance(), request.currencyCode(), "openingBalance");
        PersonalBalanceSupport.validateOpeningBalance(opening, request.type());

        PersonalWallet wallet = new PersonalWallet();
        wallet.setUser(user);
        wallet.setName(name);
        wallet.setType(request.type());
        wallet.setCurrencyCode(request.currencyCode());
        wallet.setOpeningBalance(opening);
        wallet.setColorKey(colorKey);
        wallet = wallets.saveAndFlush(wallet);
        return balanceSupport.toWalletResponse(wallet);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletResponse getWallet(SessionPrincipal principal, UUID walletId) {
        User user = access.requireActiveUser(principal);
        PersonalWallet wallet = balanceSupport.requireOwnedWallet(walletId, user.getId());
        return balanceSupport.toWalletResponse(wallet);
    }

    @Override
    @Transactional
    public WalletResponse updateWallet(SessionPrincipal principal, UUID walletId, UpdateWalletRequest request) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(walletId, user.getId());
        if (!wallet.getVersion().equals(request.version())) {
            throw new ApiException(409, "WALLET_VERSION_CONFLICT", "Wallet changed; reload before saving");
        }
        if (request.name() != null) {
            wallet.setName(normalizeRequiredText(request.name(), "name", 100));
        }
        if (request.colorKey() != null) {
            wallet.setColorKey(normalizeRequiredText(request.colorKey(), "colorKey", 30));
        }
        CurrencyCode targetCurrency = request.currencyCode() != null ? request.currencyCode() : wallet.getCurrencyCode();
        if (request.currencyCode() != null && request.currencyCode() != wallet.getCurrencyCode()) {
            boolean hasActivity = transactions.existsByWallet_Id(wallet.getId())
                    || transfers.existsByFromWallet_IdOrToWallet_Id(wallet.getId(), wallet.getId())
                    || savingsContributions.existsByWallet_Id(wallet.getId());
            if (hasActivity) {
                throw new ApiException(409, "CURRENCY_IMMUTABLE",
                        "Wallet currency cannot change after transactions, transfers, or savings contributions exist");
            }
            wallet.setCurrencyCode(targetCurrency);
        }
        if (request.openingBalance() != null) {
            BigDecimal opening = MoneyValidation.requireSignedAmount(
                    request.openingBalance(), targetCurrency, "openingBalance");
            PersonalBalanceSupport.validateOpeningBalance(opening, wallet.getType());
            wallet.setOpeningBalance(opening);
        }
        wallets.flush();
        if (request.openingBalance() != null) {
            balanceSupport.assertWalletReserveIntact(wallet);
        }
        return balanceSupport.toWalletResponse(wallet);
    }

    @Override
    @Transactional
    public WalletResponse archiveWallet(SessionPrincipal principal, UUID walletId) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(walletId, user.getId());
        if (wallet.isArchived()) {
            throw new ApiException(409, "WALLET_ALREADY_ARCHIVED", "Wallet is already archived");
        }
        if (balanceSupport.computeWalletReserved(wallet.getId()).signum() > 0) {
            throw new ApiException(409, "WALLET_HAS_SAVINGS_RESERVE",
                    "Release all savings allocated from this wallet before archiving");
        }
        wallet.setArchivedAt(Instant.now());
        wallets.flush();
        return balanceSupport.toWalletResponse(wallet);
    }

    @Override
    @Transactional
    public WalletResponse unarchiveWallet(SessionPrincipal principal, UUID walletId) {
        User user = balanceSupport.lockActiveUser(principal);
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(walletId, user.getId());
        if (!wallet.isArchived()) {
            throw new ApiException(409, "WALLET_NOT_ARCHIVED", "Wallet is not archived");
        }
        wallet.setArchivedAt(null);
        wallets.flush();
        return balanceSupport.toWalletResponse(wallet);
    }

    private static String normalizeRequiredText(String raw, String field, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.invalid(field, field + " must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw ApiException.invalid(field, "Maximum length is " + maxLen);
        }
        return trimmed;
    }
}
