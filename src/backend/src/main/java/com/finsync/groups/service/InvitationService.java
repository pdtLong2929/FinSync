package com.finsync.groups.service;

import com.finsync.groups.dto.GroupDtos.GroupMemberResponse;
import com.finsync.groups.dto.GroupDtos.InvitationAcceptRequest;
import com.finsync.groups.dto.GroupDtos.InvitationCreateRequest;
import com.finsync.groups.dto.GroupDtos.InvitationListResponse;
import com.finsync.groups.dto.GroupDtos.InvitationResponse;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupInvitationEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.repository.GroupInvitationRepository;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.GroupRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final GroupInvitationRepository invitationRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupRepository groupRepository;
    private final GroupService groupService;

    public InvitationService(
        GroupInvitationRepository invitationRepository,
        GroupMemberRepository memberRepository,
        GroupRepository groupRepository,
        GroupService groupService
    ) {
        this.invitationRepository = invitationRepository;
        this.memberRepository = memberRepository;
        this.groupRepository = groupRepository;
        this.groupService = groupService;
    }

    @Transactional(readOnly = true)
    public InvitationListResponse listInvitations(Long userId, Long groupId) {
        groupService.ensureActiveUser(userId);
        groupService.requireOwner(groupId, userId);
        List<InvitationResponse> items = invitationRepository.findByGroupIdOrderByCreatedAtDesc(groupId)
            .stream()
            .map(inv -> toResponse(inv, null))
            .toList();
        return new InvitationListResponse(items);
    }

    @Transactional
    public InvitationResponse createInvitation(
        Long userId,
        Long groupId,
        InvitationCreateRequest request
    ) {
        groupService.ensureActiveUser(userId);
        GroupEntity group = groupService.lockGroup(groupId);
        GroupMemberEntity owner = groupService.requireOwner(groupId, userId);
        if (group.isArchived()) {
            throw conflict("Archived groups cannot issue invitations.");
        }

        Instant now = Instant.now();
        Instant expiresAt = request.expiresAt() != null
            ? request.expiresAt()
            : now.plus(7, ChronoUnit.DAYS);
        if (!expiresAt.isAfter(now)) {
            throw badRequest("Invitation expiry must be in the future.");
        }

        int maxUses = request.maxUses() != null ? request.maxUses() : 1;
        if (maxUses < 1) {
            throw badRequest("maxUses must be at least 1.");
        }

        GroupMemberEntity targetMember = null;
        if (request.targetMemberId() != null) {
            if (maxUses != 1) {
                throw badRequest("Targeted guest invitations must have maxUses equal to 1.");
            }
            targetMember = memberRepository.findByIdAndGroup_Id(request.targetMemberId(), groupId)
                .orElseThrow(() -> notFound("Target guest member not found in this group."));
            if (!targetMember.isActive()) {
                throw conflict("Target guest member is not active.");
            }
            if (targetMember.getUserId() != null) {
                throw conflict("Target member is already linked to an account.");
            }
        }

        String rawToken = generateRawToken();
        String tokenHash = sha256Hex(rawToken);
        GroupInvitationEntity invitation = invitationRepository.saveAndFlush(new GroupInvitationEntity(
            group,
            owner,
            targetMember,
            tokenHash,
            expiresAt,
            maxUses,
            now
        ));

        return toResponse(invitation, rawToken);
    }

    @Transactional
    public void revokeInvitation(Long userId, Long groupId, Long invitationId) {
        groupService.ensureActiveUser(userId);
        GroupEntity group = groupService.lockGroup(groupId);
        groupService.requireOwner(groupId, userId);
        if (group.isArchived()) {
            throw conflict("Archived groups are read-only.");
        }
        GroupInvitationEntity invitation = invitationRepository.findByIdAndGroup_Id(invitationId, groupId)
            .orElseThrow(() -> notFound("Invitation not found."));
        if (invitation.isRevoked()) {
            throw conflict("Invitation is already revoked.");
        }
        invitation.revoke(Instant.now());
        invitationRepository.saveAndFlush(invitation);
    }

    @Transactional
    public GroupMemberResponse acceptInvitation(Long userId, InvitationAcceptRequest request) {
        groupService.ensureActiveUser(userId);
        String rawToken = request.token() == null ? "" : request.token().trim();
        if (rawToken.isEmpty()) {
            throw badRequest("Invitation token is required.");
        }

        String tokenHash = sha256Hex(rawToken);
        GroupInvitationEntity invitation = invitationRepository.findByTokenHashForUpdate(tokenHash)
            .orElseThrow(() -> notFound("Invitation is invalid."));

        GroupEntity group = groupService.lockGroup(invitation.getGroup().getId());
        Instant now = Instant.now();

        if (group.isArchived()) {
            throw conflict("Archived groups do not accept invitations.");
        }
        if (invitation.isRevoked()) {
            throw conflict("Invitation has been revoked.");
        }
        if (!invitation.getExpiresAt().isAfter(now)) {
            throw conflict("Invitation has expired.");
        }
        if (invitation.getUseCount() >= invitation.getMaxUses()) {
            throw conflict("Invitation usage limit has been reached.");
        }

        Optional<GroupMemberEntity> existingMemberOpt =
            memberRepository.findByGroup_IdAndUserId(group.getId(), userId);

        GroupMemberEntity resultingMember;
        GroupMemberEntity targetGuest = invitation.getTargetMember();
        if (targetGuest != null) {
            if (!targetGuest.isActive() || targetGuest.getUserId() != null) {
                throw conflict("This guest invitation has already been claimed.");
            }
            if (existingMemberOpt.isPresent()) {
                throw conflict("Your account is already associated with this group.");
            }
            targetGuest.linkUser(userId, now);
            resultingMember = memberRepository.saveAndFlush(targetGuest);
        } else {
            if (existingMemberOpt.isPresent()) {
                GroupMemberEntity existing = existingMemberOpt.get();
                if (existing.isActive()) {
                    throw conflict("You are already an active member of this group.");
                }
                existing.rejoin(now);
                resultingMember = memberRepository.saveAndFlush(existing);
            } else {
                String displayName = groupRepository.findActiveUserEmail(userId)
                    .map(email -> {
                        int at = email.indexOf('@');
                        String prefix = at > 0 ? email.substring(0, at) : email;
                        return prefix.isBlank() ? "Member" : prefix.substring(0, Math.min(prefix.length(), 100));
                    })
                    .orElse("Member");
                int nextOrder = memberRepository.findMaxMemberOrder(group.getId()) + 1;
                resultingMember = memberRepository.saveAndFlush(
                    new GroupMemberEntity(group, userId, displayName, "MEMBER", nextOrder, now)
                );
            }
        }

        invitation.incrementUseCount(now);
        invitationRepository.saveAndFlush(invitation);
        return GroupService.toMemberResponse(resultingMember);
    }

    private static InvitationResponse toResponse(GroupInvitationEntity inv, String rawToken) {
        return new InvitationResponse(
            inv.getId().toString(),
            inv.getGroup().getId().toString(),
            inv.getTargetMember() == null ? null : inv.getTargetMember().getId().toString(),
            rawToken,
            inv.getExpiresAt(),
            inv.getMaxUses(),
            inv.getUseCount(),
            inv.isRevoked()
        );
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available.", ex);
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
