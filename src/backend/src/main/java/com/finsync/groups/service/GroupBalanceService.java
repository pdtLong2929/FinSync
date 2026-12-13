package com.finsync.groups.service;

import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupBalanceService {
    private final GroupExpenseRepository expenseRepository;
    private final GroupExpenseSplitRepository splitRepository;
    private final GroupMemberRepository memberRepository;
    private final SettlementRepository settlementRepository;
    private final GroupService groupService;

    public GroupBalanceService(GroupExpenseRepository expenseRepository,
                               GroupExpenseSplitRepository splitRepository,
                               GroupMemberRepository memberRepository,
                               SettlementRepository settlementRepository,
                               GroupService groupService) {
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.memberRepository = memberRepository;
        this.settlementRepository = settlementRepository;
        this.groupService = groupService;
    }

    @Transactional(readOnly = true)
    public com.finsync.groups.dto.GroupBalanceDtos.GroupBalancesResponse getBalances(Long userId, Long groupId) {
        groupService.ensureActiveUser(userId);
        groupService.requireActiveMember(groupId, userId);
        GroupEntity group = groupService.requireGroup(groupId);
        Map<Long, BigDecimal> net = calculateNet(groupId);
        CurrencyCode currency = CurrencyCode.valueOf(group.getCurrencyCode());

        List<com.finsync.groups.dto.GroupBalanceDtos.MemberBalance> members = new ArrayList<>();
        for (GroupMemberEntity member : memberRepository.findByGroup_IdOrderByMemberOrderAscIdAsc(groupId)) {
            if (member.isActive()) {
                members.add(new com.finsync.groups.dto.GroupBalanceDtos.MemberBalance(
                    member.getId().toString(), member.getDisplayName(),
                    MoneyValue.of(currency, net.getOrDefault(member.getId(), BigDecimal.ZERO))));
            }
        }

        List<com.finsync.groups.dto.GroupBalanceDtos.DebtSuggestion> suggestions =
            debtSuggestions(groupId, net, currency);
        return new com.finsync.groups.dto.GroupBalanceDtos.GroupBalancesResponse(
            group.getCurrencyCode(), members, suggestions);
    }

    public Map<Long, BigDecimal> calculateNet(Long groupId) {
        Map<Long, BigDecimal> net = new LinkedHashMap<>();
        for (GroupExpenseEntity expense : expenseRepository.findByGroup_Id(groupId)) {
            if (expense.getPaidByMember() != null) {
                net.merge(expense.getPaidByMember().getId(), expense.getAmount(), BigDecimal::add);
            }
        }
        for (GroupExpenseSplitEntity split : splitRepository.findByGroupId(groupId)) {
            net.merge(split.getMember().getId(), split.getAmount().negate(), BigDecimal::add);
        }
        for (SettlementEntity settlement : settlementRepository.findByGroup_Id(groupId)) {
            net.merge(settlement.getPayer().getId(), settlement.getAmount().negate(), BigDecimal::add);
            net.merge(settlement.getReceiver().getId(), settlement.getAmount(), BigDecimal::add);
        }
        return net;
    }

    private List<com.finsync.groups.dto.GroupBalanceDtos.DebtSuggestion> debtSuggestions(
        Long groupId, Map<Long, BigDecimal> net, CurrencyCode currency) {
        List<com.finsync.groups.dto.GroupBalanceDtos.DebtSuggestion> suggestions = new ArrayList<>();
        Map<Long, BigDecimal> debtorsMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> creditorsMap = new LinkedHashMap<>();
        net.entrySet().stream().filter(e -> e.getValue().signum() < 0)
            .sorted(Map.Entry.comparingByKey())
            .forEach(e -> debtorsMap.put(e.getKey(), e.getValue().negate()));
        net.entrySet().stream().filter(e -> e.getValue().signum() > 0)
            .sorted(Map.Entry.comparingByKey())
            .forEach(e -> creditorsMap.put(e.getKey(), e.getValue()));
        List<Long> debtorIds = new ArrayList<>(debtorsMap.keySet());
        List<Long> creditorIds = new ArrayList<>(creditorsMap.keySet());
        int d = 0, c = 0;
        while (d < debtorIds.size() && c < creditorIds.size()) {
            Long debtorId = debtorIds.get(d);
            Long creditorId = creditorIds.get(c);
            BigDecimal debtorAmount = debtorsMap.get(debtorId);
            BigDecimal creditorAmount = creditorsMap.get(creditorId);
            BigDecimal amount = debtorAmount.min(creditorAmount);
            if (amount.signum() > 0) {
                suggestions.add(new com.finsync.groups.dto.GroupBalanceDtos.DebtSuggestion(
                    debtorId.toString(), creditorId.toString(),
                    MoneyValue.of(currency, amount)));
            }
            if (debtorAmount.compareTo(amount) == 0) d++;
            else debtorsMap.put(debtorId, debtorAmount.subtract(amount));
            if (creditorAmount.compareTo(amount) == 0) c++;
            else creditorsMap.put(creditorId, creditorAmount.subtract(amount));
        }
        return suggestions;
    }
}
