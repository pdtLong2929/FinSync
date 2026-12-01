package com.finsync.service.impl;

import com.finsync.dto.PersonalFinanceDtos.CreateTransferRequest;
import com.finsync.dto.PersonalFinanceDtos.TransferResponse;
import com.finsync.entity.PersonalWallet;
import com.finsync.entity.User;
import com.finsync.entity.WalletTransfer;
import com.finsync.exception.ApiException;
import com.finsync.repository.WalletTransferRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.WalletTransferService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalletTransferServiceImpl implements WalletTransferService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final WalletTransferRepository transfers;

    @Override
    @Transactional(readOnly = true)
    public List<TransferResponse> listTransfers(SessionPrincipal principal, UUID walletId) {
        User user = access.requireActiveUser(principal);
        if (walletId != null) {
            balanceSupport.requireOwnedWallet(walletId, user.getId());
        }
        return transfers.findByUserIdOrdered(user.getId(), walletId).stream()
                .map(WalletTransferServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public TransferResponse createTransfer(SessionPrincipal principal, CreateTransferRequest request) {
        if (request.fromWalletId().equals(request.toWalletId())) {
            throw ApiException.invalid("toWalletId", "Destination wallet must differ from source wallet");
        }
        User user = balanceSupport.lockActiveUser(principal);

        UUID firstId = request.fromWalletId().compareTo(request.toWalletId()) < 0
                ? request.fromWalletId() : request.toWalletId();
        UUID secondId = firstId.equals(request.fromWalletId())
                ? request.toWalletId() : request.fromWalletId();
        balanceSupport.lockOwnedWallet(firstId, user.getId());
        balanceSupport.lockOwnedWallet(secondId, user.getId());

        PersonalWallet fromWallet = balanceSupport.requireOwnedWallet(request.fromWalletId(), user.getId());
        PersonalWallet toWallet = balanceSupport.requireOwnedWallet(request.toWalletId(), user.getId());
        if (fromWallet.getCurrencyCode() != toWallet.getCurrencyCode()) {
            throw ApiException.invalid("toWalletId", "Cross-currency wallet transfers are not supported");
        }

        BigDecimal amount = MoneyValidation.requirePositiveAmount(
                request.amount(), fromWallet.getCurrencyCode(), "amount");
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        String requestHash = IdempotencySupport.sha256(String.join("|",
                user.getId().toString(),
                fromWallet.getId().toString(),
                toWallet.getId().toString(),
                MoneyValidation.format(amount),
                request.transferDate().toString(),
                note == null ? "" : note
        ));

        var existing = transfers.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            WalletTransfer found = existing.get();
            if (!found.getFromWallet().getUser().getId().equals(user.getId())) {
                throw new ApiException(409, "IDEMPOTENCY_CONFLICT", "requestId belongs to another user");
            }
            IdempotencySupport.verifySameHash(found.getRequestHash(), requestHash);
            return toResponse(found);
        }

        balanceSupport.requireWalletActive(fromWallet);
        balanceSupport.requireWalletActive(toWallet);
        BigDecimal sourceBalance = balanceSupport.computeWalletBalance(fromWallet);
        if (sourceBalance.compareTo(amount) < 0) {
            throw new ApiException(422, "INSUFFICIENT_WALLET_BALANCE",
                    "Source wallet balance is insufficient for this transfer");
        }
        BigDecimal reserved = balanceSupport.computeWalletReserved(fromWallet.getId());
        BudgetAndSavingsMath.assertReservePreserved(sourceBalance.subtract(amount), reserved);

        WalletTransfer transfer = new WalletTransfer();
        transfer.setFromWallet(fromWallet);
        transfer.setToWallet(toWallet);
        transfer.setAmount(amount);
        transfer.setTransferDate(request.transferDate());
        transfer.setNote(note);
        transfer.setRequestId(request.requestId());
        transfer.setRequestHash(requestHash);
        transfer = transfers.saveAndFlush(transfer);
        return toResponse(transfer);
    }

    private static TransferResponse toResponse(WalletTransfer t) {
        return new TransferResponse(
                t.getId(),
                t.getFromWallet().getId(),
                t.getFromWallet().getName(),
                t.getToWallet().getId(),
                t.getToWallet().getName(),
                t.getFromWallet().getCurrencyCode(),
                MoneyValidation.format(t.getAmount()),
                t.getTransferDate(),
                t.getNote(),
                t.getRequestId(),
                t.getCreatedAt()
        );
    }
}
