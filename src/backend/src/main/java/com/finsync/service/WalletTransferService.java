package com.finsync.service;

import com.finsync.dto.PersonalFinanceDtos.CreateTransferRequest;
import com.finsync.dto.PersonalFinanceDtos.TransferResponse;
import com.finsync.security.SessionPrincipal;

import java.util.List;
import java.util.UUID;

public interface WalletTransferService {
    List<TransferResponse> listTransfers(SessionPrincipal principal, UUID walletId);
    TransferResponse createTransfer(SessionPrincipal principal, CreateTransferRequest request);
}
