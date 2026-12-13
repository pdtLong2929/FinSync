package com.finsync.groups.controller;

import com.finsync.groups.dto.GroupBalanceDtos.GroupBalancesResponse;
import com.finsync.groups.service.GroupBalanceService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/groups/{groupId}/balances")
public class GroupBalanceController {
    private final GroupBalanceService balanceService;
    public GroupBalanceController(GroupBalanceService balanceService) { this.balanceService = balanceService; }

    @GetMapping
    @Operation(operationId = "getGroupBalances")
    public ResponseEntity<GroupBalancesResponse> get(@PathVariable Long groupId) {
        return ResponseEntity.ok(balanceService.getBalances(CurrentUser.currentUserId(), groupId));
    }
}
