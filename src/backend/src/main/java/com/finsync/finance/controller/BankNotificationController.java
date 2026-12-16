package com.finsync.finance.controller;

import com.finsync.finance.service.BankNotificationService;
import com.finsync.finance.service.BankNotificationService.BankAlertParseRequest;
import com.finsync.finance.service.BankNotificationService.BankAlertParseResponse;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/notifications")
public class BankNotificationController {

    private final BankNotificationService bankNotificationService;

    public BankNotificationController(BankNotificationService bankNotificationService) {
        this.bankNotificationService = bankNotificationService;
    }

    @PostMapping("/parse-bank-alert")
    @Operation(operationId = "parseBankAlert", summary = "Parse a bank notification or SMS into an unconfirmed transaction draft")
    public ResponseEntity<BankAlertParseResponse> parse(@Valid @RequestBody BankAlertParseRequest request) {
        return ResponseEntity.ok(
            bankNotificationService.parse(CurrentUser.currentUserId(), request)
        );
    }
}
