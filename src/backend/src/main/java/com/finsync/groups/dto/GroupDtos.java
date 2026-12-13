package com.finsync.groups.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class GroupDtos {
    private GroupDtos() {
    }

    public record GroupCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank String currency,
        @Size(max = 1000) String description
    ) {
    }

    public record AddMemberRequest(
        @NotBlank @Size(max = 100) String displayName
    ) {
    }

    public record UpdateMemberRequest(
        @Size(max = 100) String displayName,
        String role
    ) {
    }

    public record InvitationCreateRequest(
        Long targetMemberId,
        @Min(1) Integer maxUses,
        Instant expiresAt
    ) {
    }

    public record InvitationAcceptRequest(
        @NotBlank String token
    ) {
    }

    public record GroupMemberResponse(
        String id,
        String userId,
        String displayName,
        String role,
        String status,
        boolean isGuest,
        int memberOrder
    ) {
    }

    public record GroupWalletResponse(
        String id,
        String name,
        String currency,
        String balance
    ) {
    }

    public record GroupResponse(
        String id,
        String name,
        String description,
        String currency,
        boolean archived,
        String currentUserRole,
        GroupWalletResponse sharedWallet,
        List<GroupMemberResponse> members
    ) {
    }

    public record GroupListResponse(List<GroupResponse> items) {
    }

    public record InvitationResponse(
        String id,
        String groupId,
        String targetMemberId,
        String token,
        Instant expiresAt,
        int maxUses,
        int useCount,
        boolean revoked
    ) {
    }

    public record InvitationListResponse(List<InvitationResponse> items) {
    }
}
