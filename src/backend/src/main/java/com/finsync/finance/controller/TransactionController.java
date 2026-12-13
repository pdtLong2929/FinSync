package com.finsync.finance.controller;

import com.finsync.finance.dto.TransactionDtos.AttachmentDownload;
import com.finsync.finance.dto.TransactionDtos.TransactionAttachmentResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionCreateRequest;
import com.finsync.finance.dto.TransactionDtos.TransactionFilters;
import com.finsync.finance.dto.TransactionDtos.TransactionPageResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionType;
import com.finsync.finance.dto.TransactionDtos.TransactionUpdateRequest;
import com.finsync.finance.dto.TransactionDtos.UndoReceipt;
import com.finsync.finance.service.TransactionAttachmentService;
import com.finsync.finance.service.TransactionService;
import com.finsync.finance.service.TransactionUndoService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;

@RestController
@RequestMapping("/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final TransactionUndoService undoService;
    private final TransactionAttachmentService attachmentService;

    public TransactionController(
        TransactionService transactionService,
        TransactionUndoService undoService,
        TransactionAttachmentService attachmentService
    ) {
        this.transactionService = transactionService;
        this.undoService = undoService;
        this.attachmentService = attachmentService;
    }

    @GetMapping
    @Operation(operationId = "listTransactions")
    public ResponseEntity<TransactionPageResponse> list(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) TransactionType type,
        @RequestParam(required = false) Long walletId,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        @RequestParam(required = false) String amountFrom,
        @RequestParam(required = false) String amountTo,
        @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") int pageSize
    ) {
        return ResponseEntity.ok(transactionService.list(
            CurrentUser.currentUserId(),
            new TransactionFilters(q, type, walletId, categoryId, dateFrom, dateTo, amountFrom, amountTo, cursor, pageSize)
        ));
    }

    @PostMapping
    @Operation(operationId = "createTransaction")
    @ApiResponse(
        responseCode = "201",
        description = "Transaction created.",
        content = @Content(schema = @Schema(implementation = TransactionResponse.class))
    )
    @ApiResponse(responseCode = "409", description = "Idempotency key conflicts with an existing transaction request.")
    public ResponseEntity<TransactionResponse> create(
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody TransactionCreateRequest request
    ) {
        TransactionResponse response =
            transactionService.create(CurrentUser.currentUserId(), request, idempotencyKey);
        return ResponseEntity.created(URI.create("/api/v1/transactions/" + response.id())).body(response);
    }

    @GetMapping("/{transactionId}")
    @Operation(operationId = "getTransaction")
    public ResponseEntity<TransactionResponse> get(@PathVariable Long transactionId) {
        return ResponseEntity.ok(transactionService.get(CurrentUser.currentUserId(), transactionId));
    }

    @PatchMapping("/{transactionId}")
    @Operation(operationId = "updateTransaction")
    public ResponseEntity<TransactionResponse> update(
        @PathVariable Long transactionId,
        @Valid @RequestBody TransactionUpdateRequest request
    ) {
        return ResponseEntity.ok(
            transactionService.update(CurrentUser.currentUserId(), transactionId, request)
        );
    }

    @DeleteMapping("/{transactionId}")
    @Operation(operationId = "deleteTransaction")
    public ResponseEntity<UndoReceipt> delete(@PathVariable Long transactionId) {
        return ResponseEntity.ok(undoService.delete(CurrentUser.currentUserId(), transactionId));
    }

    @PostMapping("/{transactionId}/restore")
    @Operation(operationId = "restoreTransaction")
    public ResponseEntity<TransactionResponse> restore(@PathVariable Long transactionId) {
        return ResponseEntity.ok(undoService.restore(CurrentUser.currentUserId(), transactionId));
    }

    @PostMapping(
        path = "/{transactionId}/attachments",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
        operationId = "uploadTransactionAttachment",
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true)
    )
    @ApiResponse(
        responseCode = "201",
        description = "Private receipt attachment uploaded.",
        content = @Content(schema = @Schema(implementation = TransactionAttachmentResponse.class))
    )
    public ResponseEntity<TransactionAttachmentResponse> uploadAttachment(
        @PathVariable Long transactionId,
        @RequestPart(value = "file", required = true) MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(attachmentService.upload(CurrentUser.currentUserId(), transactionId, file));
    }

    @GetMapping(
        path = "/{transactionId}/attachments/{attachmentId}",
        produces = {"image/jpeg", "image/png", "image/webp"}
    )
    @Operation(operationId = "downloadTransactionAttachment", responses = {
        @ApiResponse(
            responseCode = "200",
            description = "Receipt image.",
            content = {
                @Content(mediaType = "image/jpeg", schema = @Schema(type = "string", format = "binary")),
                @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
                @Content(mediaType = "image/webp", schema = @Schema(type = "string", format = "binary")),
            }
        ),
        @ApiResponse(responseCode = "403", description = "Receipt access is not authorized."),
        @ApiResponse(responseCode = "404", description = "Receipt or transaction does not exist."),
    })
    public ResponseEntity<byte[]> downloadAttachment(
        @PathVariable Long transactionId,
        @PathVariable Long attachmentId,
        @RequestHeader("X-Receipt-Access-Token") String accessToken
    ) {
        AttachmentDownload download = attachmentService.download(
            CurrentUser.currentUserId(),
            transactionId,
            attachmentId,
            accessToken
        );
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(download.contentType()))
            .contentLength(download.content().length)
            .cacheControl(CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff")
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.inline().filename(download.originalName(), StandardCharsets.UTF_8).build().toString()
            )
            .body(download.content());
    }
}
