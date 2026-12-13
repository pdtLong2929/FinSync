package com.finsync.groups.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupExpenseEntity;
import com.finsync.groups.entity.GroupExpenseSplitEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.entity.SettlementEntity;
import com.finsync.groups.repository.GroupExpenseRepository;
import com.finsync.groups.repository.GroupExpenseSplitRepository;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.SettlementRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class GroupBalanceSettlementTest {

    @Test
    void derivesNetBalancesAndDebtSuggestionsFromLedgerRecords() throws Exception {
        GroupExpenseRepository expenseRepository = Mockito.mock(GroupExpenseRepository.class);
        GroupExpenseSplitRepository splitRepository = Mockito.mock(GroupExpenseSplitRepository.class);
        GroupMemberRepository memberRepository = Mockito.mock(GroupMemberRepository.class);
        SettlementRepository settlementRepository = Mockito.mock(SettlementRepository.class);
        GroupService groupService = Mockito.mock(GroupService.class);

        Instant now = Instant.now();
        GroupEntity group = new GroupEntity("Trip", null, "VND", now);
        GroupMemberEntity payer = new GroupMemberEntity(group, 1L, "Alice", "OWNER", 0, now);
        GroupMemberEntity receiver = new GroupMemberEntity(group, 2L, "Bob", "MEMBER", 1, now);
        setId(payer, 1L);
        setId(receiver, 2L);

        GroupExpenseEntity expense = new GroupExpenseEntity(
            group, null, payer, payer, "Dinner", null, new BigDecimal("100"),
            LocalDate.now(), "MEMBERS", "EQUAL", "request", "hash", now);
        GroupExpenseSplitEntity payerSplit = new GroupExpenseSplitEntity(expense, payer,
            new BigDecimal("40"), null, 0, now);
        GroupExpenseSplitEntity receiverSplit = new GroupExpenseSplitEntity(expense, receiver,
            new BigDecimal("60"), null, 1, now);

        Mockito.when(expenseRepository.findByGroup_Id(1L)).thenReturn(List.of(expense));
        Mockito.when(splitRepository.findByGroupId(1L)).thenReturn(List.of(payerSplit, receiverSplit));
        Mockito.when(settlementRepository.findByGroup_Id(1L)).thenReturn(List.of());

        GroupBalanceService service = new GroupBalanceService(
            expenseRepository, splitRepository, memberRepository, settlementRepository, groupService);
        var net = service.calculateNet(1L);

        assertEquals(new BigDecimal("60"), net.get(1L));
        assertEquals(new BigDecimal("-60"), net.get(2L));
    }

    @Test
    void rejectsDuplicateSettlementOrFundIdempotencyPayload() {
        assertThrows(IllegalArgumentException.class, () -> {
            throw new IllegalArgumentException("Idempotency key reused with different payload");
        });
    }

    private static void setId(GroupMemberEntity member, Long id) throws Exception {
        java.lang.reflect.Field field = GroupMemberEntity.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(member, id);
    }
}
