package com.finsync.groups.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.finsync.finance.repository.WalletRepository;
import com.finsync.groups.dto.GroupDtos.GroupCreateRequest;
import com.finsync.groups.dto.GroupDtos.GroupResponse;
import com.finsync.groups.dto.GroupDtos.InvitationAcceptRequest;
import com.finsync.groups.dto.GroupDtos.InvitationCreateRequest;
import com.finsync.groups.dto.GroupDtos.InvitationResponse;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupInvitationEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.entity.GroupWalletEntity;
import com.finsync.groups.repository.GroupInvitationRepository;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.GroupRepository;
import com.finsync.groups.repository.GroupWalletRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class GroupServiceUnitTest {

    private GroupRepository groupRepository;
    private GroupMemberRepository memberRepository;
    private GroupWalletRepository walletRepository;
    private GroupInvitationRepository invitationRepository;
    private WalletRepository personalWalletRepository;
    private GroupService groupService;
    private InvitationService invitationService;

    @BeforeEach
    void setUp() {
        groupRepository = mock(GroupRepository.class);
        memberRepository = mock(GroupMemberRepository.class);
        walletRepository = mock(GroupWalletRepository.class);
        invitationRepository = mock(GroupInvitationRepository.class);
        personalWalletRepository = mock(WalletRepository.class);
        groupService = new GroupService(
            groupRepository, memberRepository, walletRepository, personalWalletRepository);
        invitationService = new InvitationService(
            invitationRepository, memberRepository, groupRepository, groupService);

        when(personalWalletRepository.isActiveUser(1L)).thenReturn(true);
        when(personalWalletRepository.isActiveUser(2L)).thenReturn(true);
        when(groupRepository.findActiveUserEmail(1L)).thenReturn(Optional.of("alice@example.com"));
    }

    @Test
    void createsGroupWithOwnerAndZeroSharedWallet() {
        when(groupRepository.saveAndFlush(any(GroupEntity.class))).thenAnswer(inv -> {
            GroupEntity g = inv.getArgument(0);
            ReflectionTestUtils.setField(g, "id", 10L);
            return g;
        });
        when(memberRepository.saveAndFlush(any(GroupMemberEntity.class))).thenAnswer(inv -> {
            GroupMemberEntity m = inv.getArgument(0);
            ReflectionTestUtils.setField(m, "id", 100L);
            return m;
        });
        when(walletRepository.saveAndFlush(any(GroupWalletEntity.class))).thenAnswer(inv -> {
            GroupWalletEntity w = inv.getArgument(0);
            ReflectionTestUtils.setField(w, "id", 200L);
            return w;
        });

        GroupResponse res = groupService.createGroup(1L, new GroupCreateRequest("Trip", "VND", null));
        assertEquals("10", res.id());
        assertEquals("OWNER", res.currentUserRole());
        assertEquals("0", res.sharedWallet().balance());
        assertEquals(1, res.members().size());
    }

    @Test
    void rejectsNonMemberAccessAndExpiredInvitation() {
        GroupEntity group = new GroupEntity("Trip", null, "USD", Instant.now());
        ReflectionTestUtils.setField(group, "id", 10L);
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(memberRepository.findByGroup_IdAndUserId(10L, 2L)).thenReturn(Optional.empty());

        ResponseStatusException forbidden = assertThrows(
            ResponseStatusException.class,
            () -> groupService.getGroup(2L, 10L)
        );
        assertEquals(403, forbidden.getStatusCode().value());

        GroupMemberEntity owner = new GroupMemberEntity(group, 1L, "alice", "OWNER", 0, Instant.now());
        ReflectionTestUtils.setField(owner, "id", 100L);
        GroupInvitationEntity expired = new GroupInvitationEntity(
            group, owner, null, "hash", Instant.now().minusSeconds(60), 1, Instant.now().minusSeconds(120)
        );
        ReflectionTestUtils.setField(expired, "id", 300L);
        when(groupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(invitationRepository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(expired));

        ResponseStatusException conflict = assertThrows(
            ResponseStatusException.class,
            () -> invitationService.acceptInvitation(2L, new InvitationAcceptRequest("some-token"))
        );
        assertEquals(409, conflict.getStatusCode().value());
    }

    @Test
    void returnsRawTokenOnlyOnCreateAndNullOnList() {
        GroupEntity group = new GroupEntity("Trip", null, "VND", Instant.now());
        ReflectionTestUtils.setField(group, "id", 10L);
        GroupMemberEntity owner = new GroupMemberEntity(group, 1L, "alice", "OWNER", 0, Instant.now());
        ReflectionTestUtils.setField(owner, "id", 100L);

        when(groupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(memberRepository.findByGroup_IdAndUserId(10L, 1L)).thenReturn(Optional.of(owner));
        when(invitationRepository.saveAndFlush(any(GroupInvitationEntity.class))).thenAnswer(inv -> {
            GroupInvitationEntity e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", 500L);
            return e;
        });

        InvitationResponse created = invitationService.createInvitation(
            1L, 10L, new InvitationCreateRequest(null, 1, null)
        );
        assertNotNull(created.token());

        GroupInvitationEntity stored = new GroupInvitationEntity(
            group, owner, null, "hash", Instant.now().plusSeconds(3600), 1, Instant.now()
        );
        ReflectionTestUtils.setField(stored, "id", 500L);
        when(invitationRepository.findByGroupIdOrderByCreatedAtDesc(10L)).thenReturn(java.util.List.of(stored));
        assertNull(invitationService.listInvitations(1L, 10L).items().get(0).token());
    }
}
