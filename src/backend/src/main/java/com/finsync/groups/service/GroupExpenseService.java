package com.finsync.groups.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.repository.CategoryRepository;
import com.finsync.groups.dto.GroupExpenseDtos.FundingSource;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpenseInputRequest;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpensePageResponse;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpensePreviewResponse;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpenseResponse;
import com.finsync.groups.dto.GroupExpenseDtos.SplitAllocationResponse;
import com.finsync.groups.dto.GroupExpenseDtos.SplitInputRequest;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupExpenseEntity;
import com.finsync.groups.entity.GroupExpenseSplitEntity;
import com.finsync.groups.entity.GroupFundEntryEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.entity.GroupWalletEntity;
import com.finsync.groups.repository.GroupExpenseRepository;
import com.finsync.groups.repository.GroupExpenseSplitRepository;
import com.finsync.groups.repository.GroupFundEntryRepository;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.GroupWalletRepository;
import com.finsync.groups.service.ExpenseSplitCalculator.SplitAllocation;
import com.finsync.groups.service.ExpenseSplitCalculator.SplitInput;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupExpenseService {

    private static final LocalDate MAX_DATABASE_DATE = LocalDate.of(5_874_897, 12, 31);

    private final GroupExpenseRepository expenseRepository;
    private final GroupExpenseSplitRepository splitRepository;
    private final GroupFundEntryRepository fundEntryRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupWalletRepository groupWalletRepository;
    private final CategoryRepository categoryRepository;
    private final GroupService groupService;
    private final ExpenseSplitCalculator splitCalculator;

    public GroupExpenseService(
        GroupExpenseRepository expenseRepository,
        GroupExpenseSplitRepository splitRepository,
        GroupFundEntryRepository fundEntryRepository,
        GroupMemberRepository memberRepository,
        GroupWalletRepository groupWalletRepository,
        CategoryRepository categoryRepository,
        GroupService groupService,
        ExpenseSplitCalculator splitCalculator
    ) {
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.fundEntryRepository = fundEntryRepository;
        this.memberRepository = memberRepository;
        this.groupWalletRepository = groupWalletRepository;
        this.categoryRepository = categoryRepository;
        this.groupService = groupService;
        this.splitCalculator = splitCalculator;
    }

    @Transactional(readOnly = true)
    public GroupExpensePreviewResponse previewExpense(
        Long userId,
        Long groupId,
        GroupExpenseInputRequest request
    ) {
        groupService.ensureActiveUser(userId);
        GroupMemberEntity actor = groupService.requireActiveMember(groupId, userId);
        GroupEntity group = actor.getGroup();
        ValidatedExpense validated = validateAndCalculate(group, actor, request);

        CurrencyCode currency = CurrencyCode.valueOf(group.getCurrencyCode());
        List<SplitAllocationResponse> allocations = validated.allocations().stream()
            .map(a -> {
                GroupMemberEntity member = validated.membersById().get(a.memberId());
                return new SplitAllocationResponse(
                    a.memberId().toString(),
                    member.getDisplayName(),
                    MoneyValue.of(currency, a.amount()),
                    a.inputValue() == null ? null : a.inputValue().toPlainString(),
                    a.splitOrder()
                );
            })
            .toList();

        return new GroupExpensePreviewResponse(
            MoneyValue.of(currency, validated.totalAmount()),
            request.fundingSource(),
            validated.paidByMember() == null ? null : validated.paidByMember().getId().toString(),
            request.splitMode(),
            allocations
        );
    }

    @Transactional
    public GroupExpenseResponse createExpense(
        Long userId,
        Long groupId,
        GroupExpenseInputRequest request,
        String idempotencyKey
    ) {
        groupService.ensureActiveUser(userId);
        String requestId = normalizeRequestId(userId, idempotencyKey);
        String requestHash = hashRequest(groupId, request);

        GroupEntity group = groupService.lockGroup(groupId);
        GroupMemberEntity actor = groupService.requireActiveMember(groupId, userId);

        var existingOpt = expenseRepository.findByRequestId(requestId);
        if (existingOpt.isPresent()) {
            GroupExpenseEntity existing = existingOpt.get();
            if (!existing.getGroup().getId().equals(groupId)) {
                throw conflict("Idempotency key is already associated with another group.");
            }
            if (!existing.getRequestHash().equals(requestHash)) {
                throw conflict("Idempotency key was reused with different expense data.");
            }
            List<GroupExpenseSplitEntity> existingSplits =
                splitRepository.findByExpenseIdOrdered(existing.getId());
            return toResponse(existing, existingSplits);
        }

        if (group.isArchived()) {
            throw conflict("Archived groups cannot record new expenses.");
        }

        ValidatedExpense validated = validateAndCalculate(group, actor, request);
        Instant now = Instant.now();

        GroupExpenseEntity savedExpense = expenseRepository.saveAndFlush(new GroupExpenseEntity(
            group,
            validated.category(),
            actor,
            validated.paidByMember(),
            validated.title(),
            validated.note(),
            validated.totalAmount(),
            request.expenseDate(),
            request.fundingSource().name(),
            request.splitMode().name(),
            requestId,
            requestHash,
            now
        ));

        List<GroupExpenseSplitEntity> splitEntities = new ArrayList<>(validated.allocations().size());
        for (SplitAllocation alloc : validated.allocations()) {
            GroupMemberEntity member = validated.membersById().get(alloc.memberId());
            splitEntities.add(new GroupExpenseSplitEntity(
                savedExpense,
                member,
                alloc.amount(),
                alloc.inputValue(),
                alloc.splitOrder(),
                now
            ));
        }
        splitRepository.saveAll(splitEntities);
        splitRepository.flush();

        if (request.fundingSource() == FundingSource.GROUP_FUND) {
            fundEntryRepository.saveAndFlush(new GroupFundEntryEntity(
                validated.sharedWallet(),
                null,
                savedExpense,
                actor,
                "EXPENSE",
                validated.totalAmount(),
                request.expenseDate(),
                validated.title(),
                "fund:" + requestId,
                requestHash,
                now
            ));
        }

        return toResponse(savedExpense, splitEntities);
    }

    @Transactional(readOnly = true)
    public GroupExpensePageResponse listExpenses(
        Long userId,
        Long groupId,
        String cursor,
        int pageSize
    ) {
        groupService.ensureActiveUser(userId);
        groupService.requireActiveMember(groupId, userId);
        if (pageSize < 1 || pageSize > 100) {
            throw badRequest("pageSize must be between 1 and 100.");
        }

        Cursor parsed = parseCursor(cursor);
        List<GroupExpenseEntity> fetched = expenseRepository.findPageByGroupId(
            groupId,
            parsed == null ? MAX_DATABASE_DATE : parsed.date(),
            parsed == null ? 0L : parsed.id(),
            PageRequest.of(0, pageSize + 1)
        );
        boolean hasMore = fetched.size() > pageSize;
        List<GroupExpenseEntity> pageItems = hasMore
            ? new ArrayList<>(fetched.subList(0, pageSize))
            : fetched;

        Map<Long, List<GroupExpenseSplitEntity>> splitsByExpenseId = new LinkedHashMap<>();
        if (!pageItems.isEmpty()) {
            List<Long> ids = pageItems.stream().map(GroupExpenseEntity::getId).toList();
            for (GroupExpenseSplitEntity split : splitRepository.findByExpenseIdsOrdered(ids)) {
                splitsByExpenseId
                    .computeIfAbsent(split.getExpense().getId(), k -> new ArrayList<>())
                    .add(split);
            }
        }

        List<GroupExpenseResponse> responses = pageItems.stream()
            .map(exp -> toResponse(exp, splitsByExpenseId.getOrDefault(exp.getId(), List.of())))
            .toList();
        String nextCursor = hasMore ? encodeCursor(pageItems.get(pageItems.size() - 1)) : null;
        return new GroupExpensePageResponse(responses, new PageInfo(nextCursor, hasMore));
    }

    private ValidatedExpense validateAndCalculate(
        GroupEntity group,
        GroupMemberEntity actor,
        GroupExpenseInputRequest request
    ) {
        String groupCurrency = group.getCurrencyCode();
        if (!groupCurrency.equals(request.amount().currency().name())) {
            throw badRequest("Expense currency must match the group currency (" + groupCurrency + ").");
        }

        BigDecimal totalAmount;
        try {
            totalAmount = Money.of(groupCurrency, request.amount().toBigDecimal()).amount();
        } catch (IllegalArgumentException | ArithmeticException ex) {
            throw badRequest(ex.getMessage());
        }
        if (totalAmount.signum() <= 0) {
            throw badRequest("Expense amount must be greater than zero.");
        }

        CategoryEntity category = categoryRepository.findByIdAndType(request.categoryId(), "EXPENSE")
            .orElseThrow(() -> badRequest("Choose an active expense category."));
        if (category.getArchivedAt() != null) {
            throw badRequest("Archived categories cannot be used for new expenses.");
        }

        String title = request.title() == null ? "" : request.title().trim();
        if (title.isEmpty() || title.length() > 200) {
            throw badRequest("Expense title must contain between 1 and 200 characters.");
        }
        String note = normalizeNote(request.note());

        List<GroupMemberEntity> allGroupMembers =
            memberRepository.findByGroup_IdOrderByMemberOrderAscIdAsc(group.getId());
        Map<Long, GroupMemberEntity> activeMembersById = new LinkedHashMap<>();
        for (GroupMemberEntity m : allGroupMembers) {
            if (m.isActive()) {
                activeMembersById.put(m.getId(), m);
            }
        }

        GroupMemberEntity paidByMember = null;
        GroupWalletEntity sharedWallet = groupWalletRepository.findByGroup_Id(group.getId())
            .orElseThrow(() -> new IllegalStateException("Group shared wallet is missing."));

        if (request.fundingSource() == FundingSource.MEMBERS) {
            if (request.paidByMemberId() == null) {
                throw badRequest("Select a paying member when funding source is MEMBERS.");
            }
            paidByMember = activeMembersById.get(request.paidByMemberId());
            if (paidByMember == null) {
                throw badRequest("Paying member must be an active member of this group.");
            }
        } else if (request.fundingSource() == FundingSource.GROUP_FUND) {
            if (!actor.isOwner()) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the group Owner can pay expenses using the shared fund."
                );
            }
            if (request.paidByMemberId() != null) {
                throw badRequest("Do not specify a paying member when paying from the shared fund.");
            }
            BigDecimal fundBalance = groupWalletRepository.computeBalance(sharedWallet.getId());
            if (fundBalance == null) {
                fundBalance = BigDecimal.ZERO;
            }
            if (fundBalance.compareTo(totalAmount) < 0) {
                throw conflict("Shared fund balance is insufficient for this expense.");
            }
        }

        List<SplitInput> splitInputs = new ArrayList<>(request.splits().size());
        for (SplitInputRequest s : request.splits()) {
            if (!activeMembersById.containsKey(s.memberId())) {
                throw badRequest("All split participants must be active members of this group.");
            }
            splitInputs.add(new SplitInput(s.memberId(), s.inputValue(), s.splitOrder()));
        }

        List<SplitAllocation> allocations;
        try {
            allocations = splitCalculator.calculate(totalAmount, groupCurrency, request.splitMode(), splitInputs);
        } catch (IllegalArgumentException | ArithmeticException ex) {
            throw badRequest(ex.getMessage());
        }

        return new ValidatedExpense(
            category,
            paidByMember,
            sharedWallet,
            title,
            note,
            totalAmount,
            activeMembersById,
            allocations
        );
    }

    private GroupExpenseResponse toResponse(
        GroupExpenseEntity entity,
        List<GroupExpenseSplitEntity> splits
    ) {
        CurrencyCode currency = CurrencyCode.valueOf(entity.getGroup().getCurrencyCode());
        List<SplitAllocationResponse> splitDtos = splits.stream()
            .map(s -> new SplitAllocationResponse(
                s.getMember().getId().toString(),
                s.getMember().getDisplayName(),
                MoneyValue.of(currency, s.getAmount()),
                s.getInputValue() == null ? null : s.getInputValue().toPlainString(),
                s.getSplitOrder()
            ))
            .toList();

        return new GroupExpenseResponse(
            entity.getId().toString(),
            entity.getGroup().getId().toString(),
            entity.getCategory().getId().toString(),
            entity.getCategory().getName(),
            entity.getTitle(),
            entity.getNote(),
            MoneyValue.of(currency, entity.getAmount()),
            entity.getExpenseDate(),
            FundingSource.valueOf(entity.getFundingSource()),
            entity.getPaidByMember() == null ? null : entity.getPaidByMember().getId().toString(),
            entity.getPaidByMember() == null ? null : entity.getPaidByMember().getDisplayName(),
            ExpenseSplitCalculator.SplitMode.valueOf(entity.getSplitMode()),
            splitDtos
        );
    }

    private static String normalizeNote(String note) {
        if (note == null) {
            return null;
        }
        String trimmed = note.trim();
        if (trimmed.length() > 2000) {
            throw badRequest("Expense note must contain at most 2000 characters.");
        }
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeRequestId(Long userId, String requestId) {
        if (requestId == null || requestId.isBlank() || requestId.length() > 100) {
            throw badRequest("Idempotency-Key is required and must contain at most 100 characters.");
        }
        try {
            return userId + ":" + UUID.fromString(requestId.trim());
        } catch (IllegalArgumentException ex) {
            throw badRequest("Idempotency-Key must be a UUID.");
        }
    }

    private static String hashRequest(Long groupId, GroupExpenseInputRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append(groupId).append('|')
            .append(request.categoryId()).append('|')
            .append(request.title().trim()).append('|')
            .append(normalizeNote(request.note())).append('|')
            .append(request.amount().currency().name()).append('|')
            .append(request.amount().toBigDecimal().stripTrailingZeros().toPlainString()).append('|')
            .append(request.expenseDate()).append('|')
            .append(request.fundingSource().name()).append('|')
            .append(request.paidByMemberId()).append('|')
            .append(request.splitMode().name());
        for (SplitInputRequest s : request.splits()) {
            sb.append('|').append(s.memberId()).append(':').append(s.inputValue()).append(':').append(s.splitOrder());
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available.", ex);
        }
    }

    private static Cursor parseCursor(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid cursor.");
            }
            LocalDate date = LocalDate.parse(parts[0]);
            long id = Long.parseLong(parts[1]);
            if (id <= 0) {
                throw new IllegalArgumentException("Invalid cursor.");
            }
            return new Cursor(date, id);
        } catch (IllegalArgumentException ex) {
            throw badRequest("Expense cursor is invalid.");
        }
    }

    private static String encodeCursor(GroupExpenseEntity entity) {
        String value = entity.getExpenseDate() + ":" + entity.getId();
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private record Cursor(LocalDate date, Long id) {
    }

    private record ValidatedExpense(
        CategoryEntity category,
        GroupMemberEntity paidByMember,
        GroupWalletEntity sharedWallet,
        String title,
        String note,
        BigDecimal totalAmount,
        Map<Long, GroupMemberEntity> membersById,
        List<SplitAllocation> allocations
    ) {
    }
}
