package com.finsync.groups.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.repository.WalletRepository;
import com.finsync.groups.dto.GroupDtos.AddMemberRequest;
import com.finsync.groups.dto.GroupDtos.GroupCreateRequest;
import com.finsync.groups.dto.GroupDtos.GroupListResponse;
import com.finsync.groups.dto.GroupDtos.GroupMemberResponse;
import com.finsync.groups.dto.GroupDtos.GroupResponse;
import com.finsync.groups.dto.GroupDtos.GroupWalletResponse;
import com.finsync.groups.dto.GroupDtos.UpdateMemberRequest;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.entity.GroupWalletEntity;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.GroupRepository;
import com.finsync.groups.repository.GroupWalletRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupService {

    private final GroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupWalletRepository walletRepository;
    private final WalletRepository personalWalletRepository;

    public GroupService(
        GroupRepository groupRepository,
        GroupMemberRepository memberRepository,
        GroupWalletRepository walletRepository,
        WalletRepository personalWalletRepository
    ) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.walletRepository = walletRepository;
        this.personalWalletRepository = personalWalletRepository;
    }

    @Transactional(readOnly = true)
    public GroupListResponse listGroups(Long userId) {
        ensureActiveUser(userId);
        List<GroupResponse> items = groupRepository.findAllForActiveMember(userId)
            .stream()
            .map(group -> toGroupResponse(group, userId))
            .toList();
        return new GroupListResponse(items);
    }

    @Transactional
    public GroupResponse createGroup(Long userId, GroupCreateRequest request) {
        ensureActiveUser(userId);
        String name = normalizeName(request.name(), "Group name");
        String currency = normalizeCurrency(request.currency());
        String description = normalizeDescription(request.description());
        Instant now = Instant.now();

        String ownerDisplayName = groupRepository.findActiveUserEmail(userId)
            .map(email -> {
                int at = email.indexOf('@');
                String prefix = at > 0 ? email.substring(0, at) : email;
                return prefix.isBlank() ? "Owner" : prefix.substring(0, Math.min(prefix.length(), 100));
            })
            .orElse("Owner");

        GroupEntity group = groupRepository.saveAndFlush(new GroupEntity(name, description, currency, now));
        GroupMemberEntity owner = memberRepository.saveAndFlush(
            new GroupMemberEntity(group, userId, ownerDisplayName, "OWNER", 0, now)
        );
        GroupWalletEntity sharedWallet = walletRepository.saveAndFlush(
            new GroupWalletEntity(group, "Shared fund", now)
        );

        return toGroupResponse(group, owner.getRole(), sharedWallet, List.of(owner));
    }

    @Transactional(readOnly = true)
    public GroupResponse getGroup(Long userId, Long groupId) {
        ensureActiveUser(userId);
        GroupEntity group = groupRepository.findById(groupId)
            .orElseThrow(() -> notFound("Group not found."));
        GroupMemberEntity membership = requireActiveMember(groupId, userId);
        GroupWalletEntity wallet = walletRepository.findByGroup_Id(groupId)
            .orElseThrow(() -> new IllegalStateException("Group shared wallet is missing."));
        List<GroupMemberEntity> members = memberRepository.findByGroup_IdOrderByMemberOrderAscIdAsc(groupId);
        return toGroupResponse(group, membership.getRole(), wallet, members);
    }

    @Transactional
    public GroupResponse archiveGroup(Long userId, Long groupId) {
        ensureActiveUser(userId);
        GroupEntity group = lockGroup(groupId);
        GroupMemberEntity owner = requireOwner(groupId, userId);
        if (group.isArchived()) {
            throw conflict("Group is already archived.");
        }
        group.archive(Instant.now());
        groupRepository.saveAndFlush(group);
        return toGroupResponse(group, owner.getRole());
    }

    @Transactional
    public GroupResponse restoreGroup(Long userId, Long groupId) {
        ensureActiveUser(userId);
        GroupEntity group = lockGroup(groupId);
        GroupMemberEntity owner = requireOwner(groupId, userId);
        if (!group.isArchived()) {
            throw conflict("Group is not archived.");
        }
        group.restore(Instant.now());
        groupRepository.saveAndFlush(group);
        return toGroupResponse(group, owner.getRole());
    }

    @Transactional
    public GroupMemberResponse addGuestMember(Long userId, Long groupId, AddMemberRequest request) {
        ensureActiveUser(userId);
        GroupEntity group = lockGroup(groupId);
        requireOwner(groupId, userId);
        if (group.isArchived()) {
            throw conflict("Archived groups cannot add members.");
        }
        String displayName = normalizeName(request.displayName(), "Member display name");
        int nextOrder = memberRepository.findMaxMemberOrder(groupId) + 1;
        GroupMemberEntity member = memberRepository.saveAndFlush(
            new GroupMemberEntity(group, null, displayName, "MEMBER", nextOrder, Instant.now())
        );
        return toMemberResponse(member);
    }

    @Transactional
    public GroupMemberResponse updateMember(
        Long userId,
        Long groupId,
        Long memberId,
        UpdateMemberRequest request
    ) {
        ensureActiveUser(userId);
        GroupEntity group = lockGroup(groupId);
        GroupMemberEntity currentOwner = requireOwner(groupId, userId);
        if (group.isArchived()) {
            throw conflict("Archived groups are read-only.");
        }
        GroupMemberEntity target = memberRepository.findByIdAndGroup_Id(memberId, groupId)
            .orElseThrow(() -> notFound("Group member not found."));
        Instant now = Instant.now();

        if (request.displayName() != null) {
            target.rename(normalizeName(request.displayName(), "Member display name"), now);
        }
        if (request.role() != null && !request.role().isBlank()) {
            String requestedRole = request.role().trim().toUpperCase(Locale.ROOT);
            if (!"OWNER".equals(requestedRole) && !"MEMBER".equals(requestedRole)) {
                throw badRequest("Role must be OWNER or MEMBER.");
            }
            if ("OWNER".equals(requestedRole) && !target.isOwner()) {
                if (target.getUserId() == null || !target.isActive()) {
                    throw conflict("Only an active account-linked member can become Owner.");
                }
                currentOwner.changeRole("MEMBER", now);
                memberRepository.saveAndFlush(currentOwner);
                target.changeRole("OWNER", now);
            } else if ("MEMBER".equals(requestedRole) && target.isOwner()) {
                throw conflict("Assign a new Owner before demoting the current Owner.");
            }
        }
        memberRepository.saveAndFlush(target);
        return toMemberResponse(target);
    }

    @Transactional
    public GroupMemberResponse leaveGroup(Long userId, Long groupId, Long memberId) {
        ensureActiveUser(userId);
        GroupEntity group = lockGroup(groupId);
        if (group.isArchived()) {
            throw conflict("Archived groups are read-only.");
        }
        GroupMemberEntity target = memberRepository.findByIdAndGroup_Id(memberId, groupId)
            .orElseThrow(() -> notFound("Group member not found."));
        if (target.getUserId() == null || !target.getUserId().equals(userId)) {
            throw forbidden("You can only leave using your own membership.");
        }
        if (!target.isActive()) {
            throw conflict("Member has already left the group.");
        }
        if (target.isOwner()) {
            throw conflict("Transfer ownership before leaving the group.");
        }
        target.markLeft(Instant.now());
        memberRepository.saveAndFlush(target);
        return toMemberResponse(target);
    }

    @Transactional
    public GroupMemberResponse removeMember(Long userId, Long groupId, Long memberId) {
        ensureActiveUser(userId);
        GroupEntity group = lockGroup(groupId);
        requireOwner(groupId, userId);
        if (group.isArchived()) {
            throw conflict("Archived groups are read-only.");
        }
        GroupMemberEntity target = memberRepository.findByIdAndGroup_Id(memberId, groupId)
            .orElseThrow(() -> notFound("Group member not found."));
        if (!target.isActive()) {
            throw conflict("Member has already left the group.");
        }
        if (target.isOwner()) {
            throw conflict("The active Owner cannot be removed.");
        }
        target.markLeft(Instant.now());
        memberRepository.saveAndFlush(target);
        return toMemberResponse(target);
    }

    public GroupMemberEntity requireActiveMember(Long groupId, Long userId) {
        GroupMemberEntity member = memberRepository.findByGroup_IdAndUserId(groupId, userId)
            .orElseThrow(() -> forbidden("You do not belong to this group."));
        if (!member.isActive()) {
            throw forbidden("You do not have active membership in this group.");
        }
        return member;
    }

    public GroupMemberEntity requireOwner(Long groupId, Long userId) {
        GroupMemberEntity member = requireActiveMember(groupId, userId);
        if (!member.isOwner()) {
            throw forbidden("Only the group Owner can perform this action.");
        }
        return member;
    }

    public GroupEntity lockGroup(Long groupId) {
        return groupRepository.findByIdForUpdate(groupId)
            .orElseThrow(() -> notFound("Group not found."));
    }

    public GroupEntity requireGroup(Long groupId) {
        return groupRepository.findById(groupId)
            .orElseThrow(() -> notFound("Group not found."));
    }

    public void ensureActiveUser(Long userId) {
        if (userId == null || !personalWalletRepository.isActiveUser(userId)) {
            throw forbidden("Active user account required.");
        }
    }

    public static GroupMemberResponse toMemberResponse(GroupMemberEntity m) {
        return new GroupMemberResponse(
            m.getId().toString(),
            m.getUserId() == null ? null : m.getUserId().toString(),
            m.getDisplayName(),
            m.getRole(),
            m.getStatus(),
            m.getUserId() == null,
            m.getMemberOrder()
        );
    }

    private GroupResponse toGroupResponse(GroupEntity group, Long userId) {
        GroupMemberEntity membership = requireActiveMember(group.getId(), userId);
        return toGroupResponse(group, membership.getRole());
    }

    private GroupResponse toGroupResponse(GroupEntity group, String currentUserRole) {
        GroupWalletEntity wallet = walletRepository.findByGroup_Id(group.getId())
            .orElseThrow(() -> new IllegalStateException("Group shared wallet is missing."));
        List<GroupMemberEntity> members = memberRepository.findByGroup_IdOrderByMemberOrderAscIdAsc(group.getId());
        return toGroupResponse(group, currentUserRole, wallet, members);
    }

    private GroupResponse toGroupResponse(
        GroupEntity group,
        String currentUserRole,
        GroupWalletEntity wallet,
        List<GroupMemberEntity> members
    ) {
        BigDecimal rawBalance = walletRepository.computeBalance(wallet.getId());
        if (rawBalance == null) {
            rawBalance = BigDecimal.ZERO;
        }
        String derivedBalance = Money.of(group.getCurrencyCode(), rawBalance).amount().toPlainString();
        GroupWalletResponse walletDto = new GroupWalletResponse(
            wallet.getId().toString(),
            wallet.getName(),
            group.getCurrencyCode(),
            derivedBalance
        );
        List<GroupMemberResponse> memberDtos = members.stream()
            .map(GroupService::toMemberResponse)
            .toList();
        return new GroupResponse(
            group.getId().toString(),
            group.getName(),
            group.getDescription(),
            group.getCurrencyCode(),
            group.isArchived(),
            currentUserRole,
            walletDto,
            memberDtos
        );
    }

    private static String normalizeName(String value, String label) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty() || trimmed.length() > 100) {
            throw badRequest(label + " must contain between 1 and 100 characters.");
        }
        return trimmed;
    }

    private static String normalizeDescription(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > 1000) {
            throw badRequest("Group description must contain at most 1000 characters.");
        }
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            throw badRequest("Currency is required.");
        }
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        if (!"VND".equals(normalized) && !"USD".equals(normalized)) {
            throw badRequest("Unsupported currency: " + currency);
        }
        return normalized;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException forbidden(String message) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
