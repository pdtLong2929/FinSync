package com.finsync.groups.controller;

import com.finsync.groups.dto.GroupDtos.AddMemberRequest;
import com.finsync.groups.dto.GroupDtos.GroupCreateRequest;
import com.finsync.groups.dto.GroupDtos.GroupListResponse;
import com.finsync.groups.dto.GroupDtos.GroupMemberResponse;
import com.finsync.groups.dto.GroupDtos.GroupResponse;
import com.finsync.groups.dto.GroupDtos.InvitationCreateRequest;
import com.finsync.groups.dto.GroupDtos.InvitationListResponse;
import com.finsync.groups.dto.GroupDtos.InvitationResponse;
import com.finsync.groups.dto.GroupDtos.UpdateMemberRequest;
import com.finsync.groups.service.GroupService;
import com.finsync.groups.service.InvitationService;
import com.finsync.security.CurrentUser;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/groups")
public class GroupController {

    private final GroupService groupService;
    private final InvitationService invitationService;

    public GroupController(GroupService groupService, InvitationService invitationService) {
        this.groupService = groupService;
        this.invitationService = invitationService;
    }

    @GetMapping
    @Operation(operationId = "listGroups")
    public ResponseEntity<GroupListResponse> list() {
        return ResponseEntity.ok(groupService.listGroups(CurrentUser.currentUserId()));
    }

    @PostMapping
    @Operation(operationId = "createGroup")
    @ApiResponse(
        responseCode = "201",
        description = "Group created.",
        content = @Content(schema = @Schema(implementation = GroupResponse.class))
    )
    public ResponseEntity<GroupResponse> create(@Valid @RequestBody GroupCreateRequest request) {
        GroupResponse response = groupService.createGroup(CurrentUser.currentUserId(), request);
        return ResponseEntity.created(URI.create("/api/v1/groups/" + response.id())).body(response);
    }

    @GetMapping("/{groupId}")
    @Operation(operationId = "getGroup")
    public ResponseEntity<GroupResponse> get(@PathVariable Long groupId) {
        return ResponseEntity.ok(groupService.getGroup(CurrentUser.currentUserId(), groupId));
    }

    @PostMapping("/{groupId}/archive")
    @Operation(operationId = "archiveGroup")
    public ResponseEntity<GroupResponse> archive(@PathVariable Long groupId) {
        return ResponseEntity.ok(groupService.archiveGroup(CurrentUser.currentUserId(), groupId));
    }

    @PostMapping("/{groupId}/restore")
    @Operation(operationId = "restoreGroup")
    public ResponseEntity<GroupResponse> restore(@PathVariable Long groupId) {
        return ResponseEntity.ok(groupService.restoreGroup(CurrentUser.currentUserId(), groupId));
    }

    @PostMapping("/{groupId}/members")
    @Operation(operationId = "addGroupMember")
    @ApiResponse(
        responseCode = "201",
        description = "Guest member added.",
        content = @Content(schema = @Schema(implementation = GroupMemberResponse.class))
    )
    public ResponseEntity<GroupMemberResponse> addMember(
        @PathVariable Long groupId,
        @Valid @RequestBody AddMemberRequest request
    ) {
        GroupMemberResponse member = groupService.addGuestMember(CurrentUser.currentUserId(), groupId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    @PatchMapping("/{groupId}/members/{memberId}")
    @Operation(operationId = "updateGroupMember")
    public ResponseEntity<GroupMemberResponse> updateMember(
        @PathVariable Long groupId,
        @PathVariable Long memberId,
        @Valid @RequestBody UpdateMemberRequest request
    ) {
        return ResponseEntity.ok(
            groupService.updateMember(CurrentUser.currentUserId(), groupId, memberId, request)
        );
    }

    @PostMapping("/{groupId}/members/{memberId}/leave")
    @Operation(operationId = "leaveGroup")
    public ResponseEntity<GroupMemberResponse> leave(
        @PathVariable Long groupId,
        @PathVariable Long memberId
    ) {
        return ResponseEntity.ok(groupService.leaveGroup(CurrentUser.currentUserId(), groupId, memberId));
    }

    @PostMapping("/{groupId}/members/{memberId}/remove")
    @Operation(operationId = "removeGroupMember")
    public ResponseEntity<GroupMemberResponse> remove(
        @PathVariable Long groupId,
        @PathVariable Long memberId
    ) {
        return ResponseEntity.ok(groupService.removeMember(CurrentUser.currentUserId(), groupId, memberId));
    }

    @GetMapping("/{groupId}/invitations")
    @Operation(operationId = "listGroupInvitations")
    public ResponseEntity<InvitationListResponse> listInvitations(@PathVariable Long groupId) {
        return ResponseEntity.ok(invitationService.listInvitations(CurrentUser.currentUserId(), groupId));
    }

    @PostMapping("/{groupId}/invitations")
    @Operation(operationId = "createGroupInvitation")
    @ApiResponse(
        responseCode = "201",
        description = "Invitation created.",
        content = @Content(schema = @Schema(implementation = InvitationResponse.class))
    )
    public ResponseEntity<InvitationResponse> createInvitation(
        @PathVariable Long groupId,
        @Valid @RequestBody(required = false) InvitationCreateRequest request
    ) {
        InvitationCreateRequest body = request != null
            ? request
            : new InvitationCreateRequest(null, 1, null);
        InvitationResponse response =
            invitationService.createInvitation(CurrentUser.currentUserId(), groupId, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{groupId}/invitations/{invitationId}/revoke")
    @Operation(operationId = "revokeGroupInvitation")
    @ApiResponse(responseCode = "204", description = "Invitation revoked.")
    public ResponseEntity<Void> revokeInvitation(
        @PathVariable Long groupId,
        @PathVariable Long invitationId
    ) {
        invitationService.revokeInvitation(CurrentUser.currentUserId(), groupId, invitationId);
        return ResponseEntity.noContent().build();
    }
}
