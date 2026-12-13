package com.finsync.groups.controller;

import com.finsync.groups.dto.GroupBalanceDtos.FundEntryCreateRequest;
import com.finsync.groups.dto.GroupBalanceDtos.FundEntryPageResponse;
import com.finsync.groups.dto.GroupBalanceDtos.FundEntryResponse;
import com.finsync.groups.dto.GroupBalanceDtos.SettlementCreateRequest;
import com.finsync.groups.dto.GroupBalanceDtos.SettlementPageResponse;
import com.finsync.groups.dto.GroupBalanceDtos.SettlementResponse;
import com.finsync.groups.service.SettlementService;
import com.finsync.security.CurrentUser;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/groups/{groupId}")
public class SettlementController {
    private final SettlementService settlementService;
    public SettlementController(SettlementService settlementService) { this.settlementService = settlementService; }

    @PostMapping("/settlements")
    @Operation(operationId = "createSettlement")
    @ApiResponse(
        responseCode = "201",
        description = "Settlement recorded.",
        content = @Content(schema = @Schema(implementation = SettlementResponse.class))
    )
    public ResponseEntity<SettlementResponse> createSettlement(
        @PathVariable Long groupId, @RequestHeader("Idempotency-Key") String key,
        @Valid @RequestBody SettlementCreateRequest request) {
        SettlementResponse response = settlementService.createSettlement(
            CurrentUser.currentUserId(), groupId, request, key);
        return ResponseEntity.created(URI.create("/api/v1/groups/" + groupId + "/settlements/" + response.id()))
            .body(response);
    }

    @GetMapping("/settlements")
    @Operation(operationId = "listSettlements")
    public ResponseEntity<SettlementPageResponse> listSettlements(
        @PathVariable Long groupId, @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") int pageSize) {
        return ResponseEntity.ok(settlementService.listSettlements(
            CurrentUser.currentUserId(), groupId, cursor, pageSize));
    }

    @PostMapping("/fund-entries")
    @Operation(operationId = "createGroupFundEntry")
    @ApiResponse(
        responseCode = "201",
        description = "Group fund entry recorded.",
        content = @Content(schema = @Schema(implementation = FundEntryResponse.class))
    )
    public ResponseEntity<FundEntryResponse> createFundEntry(
        @PathVariable Long groupId, @RequestHeader("Idempotency-Key") String key,
        @Valid @RequestBody FundEntryCreateRequest request) {
        FundEntryResponse response = settlementService.createFundEntry(
            CurrentUser.currentUserId(), groupId, request, key);
        return ResponseEntity.created(URI.create("/api/v1/groups/" + groupId + "/fund-entries/" + response.id()))
            .body(response);
    }

    @GetMapping("/fund-entries")
    @Operation(operationId = "listGroupFundEntries")
    public ResponseEntity<FundEntryPageResponse> listFundEntries(
        @PathVariable Long groupId, @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") int pageSize) {
        return ResponseEntity.ok(settlementService.listFundEntries(
            CurrentUser.currentUserId(), groupId, cursor, pageSize));
    }
}
