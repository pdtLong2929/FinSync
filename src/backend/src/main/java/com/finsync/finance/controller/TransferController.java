package com.finsync.finance.controller;

import com.finsync.finance.dto.TransferDtos.TransferConfirmationRequest;
import com.finsync.finance.dto.TransferDtos.TransferInput;
import com.finsync.finance.dto.TransferDtos.TransferPage;
import com.finsync.finance.dto.TransferDtos.TransferPreview;
import com.finsync.finance.dto.TransferDtos.TransferResponse;
import com.finsync.finance.service.TransferService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping("/preview")
    @Operation(operationId = "previewTransfer")
    public ResponseEntity<TransferPreview> preview(@Valid @RequestBody TransferInput request) {
        return ResponseEntity.ok(transferService.preview(CurrentUser.currentUserId(), request));
    }

    @PostMapping
    @Operation(operationId = "createTransfer")
    @ApiResponse(
        responseCode = "201",
        description = "Transfer confirmed atomically.",
        content = @Content(schema = @Schema(implementation = TransferResponse.class))
    )
    public ResponseEntity<TransferResponse> create(
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody TransferConfirmationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(transferService.create(CurrentUser.currentUserId(), request, idempotencyKey));
    }

    @GetMapping
    @Operation(operationId = "listTransfers")
    public ResponseEntity<TransferPage> list(
        @RequestParam(required = false) Long walletId,
        @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") int pageSize
    ) {
        return ResponseEntity.ok(
            transferService.list(CurrentUser.currentUserId(), walletId, cursor, pageSize)
        );
    }
}
