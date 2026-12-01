package com.finsync.controller;

import com.finsync.dto.PersonalFinanceDtos.CreateTransferRequest;
import com.finsync.dto.PersonalFinanceDtos.TransferResponse;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.WalletTransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
public class WalletTransferController {

    private final WalletTransferService transfers;

    @GetMapping
    public List<TransferResponse> list(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) UUID walletId
    ) {
        return transfers.listTransfers(principal, walletId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResponse create(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody CreateTransferRequest request
    ) {
        return transfers.createTransfer(principal, request);
    }
}
