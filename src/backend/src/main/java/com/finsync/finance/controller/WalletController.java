package com.finsync.finance.controller;

import com.finsync.finance.dto.WalletDtos.WalletCreateRequest;
import com.finsync.finance.dto.WalletDtos.WalletListResponse;
import com.finsync.finance.dto.WalletDtos.WalletResponse;
import com.finsync.finance.dto.WalletDtos.WalletUpdateRequest;
import com.finsync.finance.service.WalletService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    @Operation(operationId = "listWallets")
    public ResponseEntity<WalletListResponse> list(
        @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return ResponseEntity.ok(walletService.list(CurrentUser.currentUserId(), includeArchived));
    }

    @PostMapping
    @Operation(operationId = "createWallet")
    @ApiResponse(
        responseCode = "201",
        description = "Wallet created.",
        content = @Content(schema = @Schema(implementation = WalletResponse.class))
    )
    public ResponseEntity<WalletResponse> create(@Valid @RequestBody WalletCreateRequest request) {
        WalletResponse wallet = walletService.create(CurrentUser.currentUserId(), request);
        return ResponseEntity.created(URI.create("/api/v1/wallets/" + wallet.id())).body(wallet);
    }

    @GetMapping("/{walletId}")
    @Operation(operationId = "getWallet")
    public ResponseEntity<WalletResponse> get(@PathVariable Long walletId) {
        return ResponseEntity.ok(walletService.get(CurrentUser.currentUserId(), walletId));
    }

    @PatchMapping("/{walletId}")
    @Operation(operationId = "updateWallet")
    public ResponseEntity<WalletResponse> update(
        @PathVariable Long walletId,
        @Valid @RequestBody WalletUpdateRequest request
    ) {
        return ResponseEntity.ok(walletService.update(CurrentUser.currentUserId(), walletId, request));
    }

    @PostMapping("/{walletId}/archive")
    @Operation(operationId = "archiveWallet")
    public ResponseEntity<WalletResponse> archive(@PathVariable Long walletId) {
        return ResponseEntity.ok(walletService.archive(CurrentUser.currentUserId(), walletId));
    }

    @PostMapping("/{walletId}/restore")
    @Operation(operationId = "restoreWallet")
    public ResponseEntity<WalletResponse> restore(@PathVariable Long walletId) {
        return ResponseEntity.ok(walletService.restore(CurrentUser.currentUserId(), walletId));
    }
}
