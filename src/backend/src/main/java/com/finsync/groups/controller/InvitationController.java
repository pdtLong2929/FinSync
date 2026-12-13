package com.finsync.groups.controller;

import com.finsync.groups.dto.GroupDtos.GroupMemberResponse;
import com.finsync.groups.dto.GroupDtos.InvitationAcceptRequest;
import com.finsync.groups.service.InvitationService;
import com.finsync.security.CurrentUser;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/invitations")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/accept")
    @Operation(operationId = "acceptGroupInvitation")
    public ResponseEntity<GroupMemberResponse> accept(
        @Valid @RequestBody InvitationAcceptRequest request
    ) {
        return ResponseEntity.ok(
            invitationService.acceptInvitation(CurrentUser.currentUserId(), request)
        );
    }
}
