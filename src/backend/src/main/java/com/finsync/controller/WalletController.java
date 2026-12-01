package com.finsync.controller;

import com.finsync.dto.PersonalFinanceDtos.*;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService wallets;

    @GetMapping
    public WalletOverviewResponse overview(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return wallets.overview(principal, includeArchived);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WalletResponse create(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody CreateWalletRequest request
    ) {
        return wallets.createWallet(principal, request);
    }

    @GetMapping("/{walletId}")
    public WalletResponse get(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID walletId
    ) {
        return wallets.getWallet(principal, walletId);
    }

    @PatchMapping("/{walletId}")
    public WalletResponse update(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID walletId,
            @Valid @RequestBody UpdateWalletRequest request
    ) {
        return wallets.updateWallet(principal, walletId, request);
    }

    @PostMapping("/{walletId}/archive")
    public WalletResponse archive(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID walletId
    ) {
        return wallets.archiveWallet(principal, walletId);
    }

    @PostMapping("/{walletId}/unarchive")
    public WalletResponse unarchive(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID walletId
    ) {
        return wallets.unarchiveWallet(principal, walletId);
    }
}
