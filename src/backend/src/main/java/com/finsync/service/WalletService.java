package com.finsync.service;

import com.finsync.dto.PersonalFinanceDtos.*;
import com.finsync.security.SessionPrincipal;

import java.util.UUID;

public interface WalletService {
    WalletOverviewResponse overview(SessionPrincipal principal, boolean includeArchived);
    WalletResponse createWallet(SessionPrincipal principal, CreateWalletRequest request);
    WalletResponse getWallet(SessionPrincipal principal, UUID walletId);
    WalletResponse updateWallet(SessionPrincipal principal, UUID walletId, UpdateWalletRequest request);
    WalletResponse archiveWallet(SessionPrincipal principal, UUID walletId);
    WalletResponse unarchiveWallet(SessionPrincipal principal, UUID walletId);
}
