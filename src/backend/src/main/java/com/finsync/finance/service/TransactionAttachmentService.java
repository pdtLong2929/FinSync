package com.finsync.finance.service;

import com.finsync.finance.dto.TransactionDtos.AttachmentDownload;
import com.finsync.finance.dto.TransactionDtos.TransactionAttachmentResponse;
import com.finsync.finance.entity.PersonalTransactionEntity;
import com.finsync.finance.entity.TransactionAttachmentEntity;
import com.finsync.finance.repository.TransactionAttachmentRepository;
import com.finsync.finance.repository.TransactionRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransactionAttachmentService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private final TransactionRepository transactionRepository;
    private final TransactionAttachmentRepository attachmentRepository;
    private final FileSystemReceiptStorage receiptStorage;
    private final ReceiptAccessTokenService accessTokenService;

    public TransactionAttachmentService(
        TransactionRepository transactionRepository,
        TransactionAttachmentRepository attachmentRepository,
        FileSystemReceiptStorage receiptStorage,
        ReceiptAccessTokenService accessTokenService
    ) {
        this.transactionRepository = transactionRepository;
        this.attachmentRepository = attachmentRepository;
        this.receiptStorage = receiptStorage;
        this.accessTokenService = accessTokenService;
    }

    @Transactional
    public TransactionAttachmentResponse upload(Long userId, Long transactionId, MultipartFile file) {
        PersonalTransactionEntity transaction = transactionRepository.findOwnedForUpdate(transactionId, userId)
            .orElseThrow(TransactionAttachmentService::notFound);
        if (transaction.getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A deleted transaction cannot receive a receipt.");
        }
        if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Receipt image must contain between 1 byte and 10 MB."
            );
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt image could not be read.", exception);
        }
        if (content.length == 0 || content.length > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Receipt image must contain between 1 byte and 10 MB."
            );
        }
        String contentType = detectContentType(content);
        String originalName = normalizeFilename(file.getOriginalFilename());
        String storageKey = userId + "/" + transactionId + "/" + UUID.randomUUID();
        Integer maximumOrder = attachmentRepository.findMaximumSortOrder(transactionId);
        int sortOrder = maximumOrder == null ? 0 : maximumOrder + 1;
        boolean stored = false;
        try {
            receiptStorage.write(storageKey, content);
            stored = true;
            TransactionAttachmentEntity attachment = attachmentRepository.saveAndFlush(
                new TransactionAttachmentEntity(
                    transaction,
                    storageKey,
                    originalName,
                    contentType,
                    content.length,
                    sortOrder,
                    Instant.now()
                )
            );
            registerRollbackCleanup(storageKey);
            return toResponse(userId, transactionId, attachment);
        } catch (IOException exception) {
            if (stored) {
                deleteAfterFailure(storageKey);
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Receipt storage failed.", exception);
        } catch (RuntimeException exception) {
            if (stored) {
                deleteAfterFailure(storageKey);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<TransactionAttachmentResponse> listForTransaction(
        Long userId,
        PersonalTransactionEntity transaction
    ) {
        requireOwner(userId, transaction);
        return attachmentRepository
            .findAllByTransaction_IdOrderBySortOrderAsc(transaction.getId())
            .stream()
            .map(attachment -> toResponse(userId, transaction.getId(), attachment))
            .toList();
    }

    @Transactional(readOnly = true)
    public AttachmentDownload download(
        Long userId,
        Long transactionId,
        Long attachmentId,
        String accessToken
    ) {
        PersonalTransactionEntity transaction = ownedTransaction(userId, transactionId);
        if (transaction.getDeletedAt() != null
            && (transaction.getUndoExpiresAt() == null || !transaction.getUndoExpiresAt().isAfter(Instant.now()))) {
            throw notFound();
        }
        TransactionAttachmentEntity attachment = attachmentRepository
            .findByIdAndTransaction_Id(attachmentId, transactionId)
            .orElseThrow(TransactionAttachmentService::notFound);
        accessTokenService.verify(accessToken, userId, transactionId, attachmentId);
        try {
            return new AttachmentDownload(
                receiptStorage.read(attachment.getStorageKey()),
                attachment.getContentType(),
                attachment.getOriginalName()
            );
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Receipt file could not be read.", exception);
        }
    }

    private TransactionAttachmentResponse toResponse(
        Long userId,
        Long transactionId,
        TransactionAttachmentEntity attachment
    ) {
        ReceiptAccessTokenService.IssuedToken token =
            accessTokenService.issue(userId, transactionId, attachment.getId());
        return new TransactionAttachmentResponse(
            attachment.getId().toString(),
            attachment.getOriginalName(),
            attachment.getContentType(),
            attachment.getSizeBytes(),
            "/v1/transactions/" + transactionId + "/attachments/" + attachment.getId(),
            token.value(),
            token.expiresAt()
        );
    }

    private PersonalTransactionEntity ownedTransaction(Long userId, Long transactionId) {
        return transactionRepository.findByIdAndWallet_UserId(transactionId, userId)
            .orElseThrow(TransactionAttachmentService::notFound);
    }

    private void requireOwner(Long userId, PersonalTransactionEntity transaction) {
        if (!transaction.getWallet().getUserId().equals(userId)) {
            throw notFound();
        }
    }

    private void registerRollbackCleanup(String storageKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    deleteAfterFailure(storageKey);
                }
            }
        });
    }

    private void deleteAfterFailure(String storageKey) {
        try {
            receiptStorage.delete(storageKey);
        } catch (IOException exception) {
            System.getLogger(TransactionAttachmentService.class.getName()).log(
                System.Logger.Level.ERROR,
                "Failed to clean up an uncommitted receipt file.",
                exception
            );
        }
    }

    private static String detectContentType(byte[] content) {
        return ImageMediaSupport.detectContentType(
            content,
            "Only valid PNG, JPEG, or WebP receipt images are supported."
        );
    }

    private static String normalizeFilename(String filename) {
        String value = filename == null ? "" : filename.replace('\\', '/');
        int lastSeparator = value.lastIndexOf('/');
        String name = value.substring(lastSeparator + 1)
            .replaceAll("[\\p{Cntrl}]", "_")
            .trim();
        if (name.isEmpty()) {
            return "receipt";
        }
        return name.length() <= 255 ? name : name.substring(name.length() - 255);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction attachment not found.");
    }
}
