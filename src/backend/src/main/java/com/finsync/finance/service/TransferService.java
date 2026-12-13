package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.TransferDtos.PageInfo;
import com.finsync.finance.dto.TransferDtos.TransferConfirmationRequest;
import com.finsync.finance.dto.TransferDtos.TransferInput;
import com.finsync.finance.dto.TransferDtos.TransferPage;
import com.finsync.finance.dto.TransferDtos.TransferPreview;
import com.finsync.finance.dto.TransferDtos.TransferResponse;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.entity.PersonalWalletEntity;
import com.finsync.finance.entity.WalletTransferEntity;
import com.finsync.finance.repository.WalletRepository;
import com.finsync.finance.repository.WalletRepository.WalletBalanceRow;
import com.finsync.finance.repository.WalletTransferRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransferService {

    private static final LocalDate MAX_DATABASE_DATE = LocalDate.of(5_874_897, 12, 31);
    private static final int MAX_PAGE_SIZE = 100;
    private final WalletTransferRepository transferRepository;
    private final WalletRepository walletRepository;

    public TransferService(
        WalletTransferRepository transferRepository,
        WalletRepository walletRepository
    ) {
        this.transferRepository = transferRepository;
        this.walletRepository = walletRepository;
    }

    @Transactional
    public TransferPreview preview(Long userId, TransferInput request) {
        lockActiveUser(userId);
        WalletPair wallets = lockWalletPair(userId, request.fromWalletId(), request.toWalletId());
        BigDecimal amount = normalizedAmount(request.amount(), wallets.source().getCurrencyCode());
        WalletBalanceRow source = balance(userId, wallets.source().getId());
        WalletBalanceRow destination = balance(userId, wallets.destination().getId());
        BigDecimal reserved = walletRepository.computeReservedBalance(wallets.source().getId());
        if (reserved == null) reserved = BigDecimal.ZERO;
        boolean canConfirm = source.getBalance().subtract(reserved).compareTo(amount) >= 0;
        return new TransferPreview(
            money(wallets.source(), source.getBalance()),
            money(wallets.source(), source.getBalance().subtract(amount)),
            money(wallets.destination(), destination.getBalance()),
            money(wallets.destination(), destination.getBalance().add(amount)),
            canConfirm,
            canConfirm ? null : "The source wallet does not have enough available balance."
        );
    }

    @Transactional
    public TransferResponse create(
        Long userId,
        TransferConfirmationRequest request,
        String idempotencyKey
    ) {
        lockActiveUser(userId);
        String requestId = normalizeRequestId(userId, idempotencyKey);
        String requestHash = hashRequest(request);
        WalletTransferEntity existing = transferRepository.findByRequestId(requestId).orElse(null);
        if (existing != null) {
            if (!existing.getFromWallet().getUserId().equals(userId)) {
                throw conflict("Idempotency key is already associated with another transfer.");
            }
            if (!existing.getRequestHash().equals(requestHash)) {
                throw conflict("Idempotency key was reused with different transfer data.");
            }
            return toResponse(existing);
        }

        WalletPair wallets = lockWalletPair(userId, request.fromWalletId(), request.toWalletId());
        BigDecimal amount = normalizedAmount(request.amount(), wallets.source().getCurrencyCode());
        BigDecimal expectedSourceBalance =
            normalizedBalance(request.expectedSourceBalance(), wallets.source().getCurrencyCode());
        BigDecimal expectedDestinationBalance =
            normalizedBalance(request.expectedDestinationBalance(), wallets.destination().getCurrencyCode());
        BigDecimal sourceBalance = balance(userId, wallets.source().getId()).getBalance();
        BigDecimal destinationBalance = balance(userId, wallets.destination().getId()).getBalance();

        if (sourceBalance.compareTo(expectedSourceBalance) != 0
            || destinationBalance.compareTo(expectedDestinationBalance) != 0) {
            throw conflict("Wallet balances changed. Review the transfer again.");
        }
        BigDecimal reserved = walletRepository.computeReservedBalance(wallets.source().getId());
        if (reserved == null) reserved = BigDecimal.ZERO;
        if (sourceBalance.subtract(reserved).compareTo(amount) < 0) {
            throw conflict("The source wallet does not have enough available balance.");
        }

        WalletTransferEntity transfer = transferRepository.saveAndFlush(new WalletTransferEntity(
            wallets.source(),
            wallets.destination(),
            amount,
            request.transferDate(),
            requestId,
            requestHash
        ));
        return toResponse(transfer);
    }

    @Transactional(readOnly = true)
    public TransferPage list(Long userId, Long walletId, String cursor, int pageSize) {
        ensureActiveUser(userId);
        if (walletId != null && walletId <= 0) {
            throw badRequest("walletId must be a positive identifier.");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw badRequest("pageSize must be between 1 and 100.");
        }
        Cursor decodedCursor = parseCursor(cursor);
        List<WalletTransferEntity> fetched = transferRepository.findPage(
            userId,
            walletId == null ? 0L : walletId,
            decodedCursor == null ? MAX_DATABASE_DATE : decodedCursor.date(),
            decodedCursor == null ? 0L : decodedCursor.id(),
            PageRequest.of(0, pageSize + 1)
        );
        boolean hasMore = fetched.size() > pageSize;
        List<WalletTransferEntity> pageItems = hasMore
            ? new ArrayList<>(fetched.subList(0, pageSize))
            : fetched;
        String nextCursor = hasMore ? encodeCursor(pageItems.get(pageItems.size() - 1)) : null;
        return new TransferPage(
            pageItems.stream().map(TransferService::toResponse).toList(),
            new PageInfo(nextCursor, hasMore)
        );
    }

    private WalletPair lockWalletPair(Long userId, Long fromWalletId, Long toWalletId) {
        if (fromWalletId.equals(toWalletId)) {
            throw badRequest("Source and destination wallets must be different.");
        }
        Long firstId = Math.min(fromWalletId, toWalletId);
        Long secondId = Math.max(fromWalletId, toWalletId);
        PersonalWalletEntity first = walletRepository.findByIdAndUserIdForUpdate(firstId, userId)
            .orElseThrow(TransferService::notFound);
        PersonalWalletEntity second = walletRepository.findByIdAndUserIdForUpdate(secondId, userId)
            .orElseThrow(TransferService::notFound);
        PersonalWalletEntity source = firstId.equals(fromWalletId) ? first : second;
        PersonalWalletEntity destination = firstId.equals(toWalletId) ? first : second;

        if (source.getArchivedAt() != null || destination.getArchivedAt() != null) {
            throw badRequest("Transfers require two active wallets.");
        }
        if (!source.getCurrencyCode().equals(destination.getCurrencyCode())) {
            throw badRequest("Transfers require wallets with the same currency.");
        }
        return new WalletPair(source, destination);
    }

    private void lockActiveUser(Long userId) {
        if (userId == null || walletRepository.lockActiveUser(userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private WalletBalanceRow balance(Long userId, Long walletId) {
        return walletRepository.findBalance(userId, walletId).orElseThrow(TransferService::notFound);
    }

    private static BigDecimal normalizedAmount(MoneyValue value, String expectedCurrency) {
        if (!CurrencyCode.valueOf(expectedCurrency).equals(value.currency())) {
            throw badRequest("Transfer amount currency must match both wallet currencies.");
        }
        try {
            BigDecimal amount = Money.of(expectedCurrency, value.toBigDecimal()).amount();
            if (amount.signum() <= 0 || !hasSupportedPrecision(amount)) {
                throw badRequest("Transfer amount must be positive and within the supported precision.");
            }
            return amount;
        } catch (IllegalArgumentException | ArithmeticException exception) {
            throw badRequest(exception.getMessage());
        }
    }

    private static BigDecimal normalizedBalance(MoneyValue value, String expectedCurrency) {
        if (value == null || !CurrencyCode.valueOf(expectedCurrency).equals(value.currency())) {
            throw badRequest("Reviewed wallet balances must use the wallet currency.");
        }
        try {
            BigDecimal amount = Money.of(expectedCurrency, value.toBigDecimal()).amount();
            if (!hasSupportedPrecision(amount)) {
                throw badRequest("Reviewed wallet balance exceeds the supported precision.");
            }
            return amount;
        } catch (IllegalArgumentException | ArithmeticException exception) {
            throw badRequest(exception.getMessage());
        }
    }

    private static MoneyValue money(PersonalWalletEntity wallet, BigDecimal amount) {
        return MoneyValue.of(CurrencyCode.valueOf(wallet.getCurrencyCode()), amount);
    }

    private static boolean hasSupportedPrecision(BigDecimal amount) {
        return amount.precision() + Math.max(0, 2 - amount.scale()) <= 19;
    }

    private static String normalizeRequestId(Long userId, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw badRequest("Idempotency-Key is required and must be a UUID.");
        }
        try {
            return userId + ":" + UUID.fromString(idempotencyKey.trim());
        } catch (IllegalArgumentException exception) {
            throw badRequest("Idempotency-Key must be a UUID.");
        }
    }

    private static String hashRequest(TransferConfirmationRequest request) {
        StringBuilder payload = new StringBuilder();
        append(payload, String.valueOf(request.fromWalletId()));
        append(payload, String.valueOf(request.toWalletId()));
        append(payload, moneyPayload(request.amount()));
        append(payload, String.valueOf(request.transferDate()));
        append(payload, moneyPayload(request.expectedSourceBalance()));
        append(payload, moneyPayload(request.expectedDestinationBalance()));
        try {
            return java.util.HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(payload.toString().getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private static String moneyPayload(MoneyValue value) {
        if (value == null) {
            return null;
        }
        return value.currency() + ":" + value.toBigDecimal().stripTrailingZeros().toPlainString();
    }

    private static void append(StringBuilder payload, String value) {
        if (value == null) {
            payload.append("-1:");
        } else {
            payload.append(value.length()).append(':').append(value);
        }
    }

    private static Cursor parseCursor(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid cursor.");
            }
            LocalDate date = LocalDate.parse(parts[0]);
            long id = Long.parseLong(parts[1]);
            if (id <= 0) {
                throw new IllegalArgumentException("Invalid cursor.");
            }
            return new Cursor(date, id);
        } catch (IllegalArgumentException exception) {
            throw badRequest("Transfer cursor is invalid.");
        }
    }

    private static String encodeCursor(WalletTransferEntity transfer) {
        String value = transfer.getTransferDate() + ":" + transfer.getId();
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static TransferResponse toResponse(WalletTransferEntity transfer) {
        return new TransferResponse(
            transfer.getId().toString(),
            transfer.getFromWallet().getId().toString(),
            transfer.getToWallet().getId().toString(),
            MoneyValue.of(
                CurrencyCode.valueOf(transfer.getFromWallet().getCurrencyCode()),
                transfer.getAmount()
            ),
            transfer.getTransferDate()
        );
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Wallet not found.");
    }

    private record WalletPair(PersonalWalletEntity source, PersonalWalletEntity destination) {
    }

    private record Cursor(LocalDate date, Long id) {
    }
}
