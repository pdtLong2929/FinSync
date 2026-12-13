package com.finsync.groups.service;

import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.domain.Money;
import com.finsync.groups.dto.GroupBalanceDtos.FundEntryCreateRequest;
import com.finsync.groups.dto.GroupBalanceDtos.FundEntryPageResponse;
import com.finsync.groups.dto.GroupBalanceDtos.FundEntryResponse;
import com.finsync.groups.dto.GroupBalanceDtos.SettlementCreateRequest;
import com.finsync.groups.dto.GroupBalanceDtos.SettlementPageResponse;
import com.finsync.groups.dto.GroupBalanceDtos.SettlementResponse;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupFundEntryEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.entity.SettlementEntity;
import com.finsync.groups.repository.GroupFundEntryRepository;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.GroupWalletRepository;
import com.finsync.groups.repository.SettlementRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SettlementService {
    private static final LocalDate MAX_DATE = LocalDate.of(5874897, 12, 31);
    private final SettlementRepository settlementRepository;
    private final GroupFundEntryRepository fundRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupWalletRepository walletRepository;
    private final GroupService groupService;
    private final GroupBalanceService balanceService;

    public SettlementService(SettlementRepository settlementRepository,
                             GroupFundEntryRepository fundRepository,
                             GroupMemberRepository memberRepository,
                             GroupWalletRepository walletRepository,
                             GroupService groupService,
                             GroupBalanceService balanceService) {
        this.settlementRepository = settlementRepository;
        this.fundRepository = fundRepository;
        this.memberRepository = memberRepository;
        this.walletRepository = walletRepository;
        this.groupService = groupService;
        this.balanceService = balanceService;
    }

    @Transactional
    public SettlementResponse createSettlement(Long userId, Long groupId,
                                                SettlementCreateRequest request, String key) {
        groupService.ensureActiveUser(userId);
        GroupMemberEntity actor = groupService.requireActiveMember(groupId, userId);
        GroupEntity group = groupService.lockGroup(groupId);
        if (group.isArchived()) throw conflict("Archived groups are read-only.");
        String requestId = normalizeRequestId(userId, key);
        String hash = hashSettlement(groupId, request);
        var existing = settlementRepository.findByRequestId(requestId);
        if (existing.isPresent()) {
            SettlementEntity settlement = existing.get();
            if (!settlement.getGroup().getId().equals(groupId) || !settlement.getRequestHash().equals(hash))
                throw conflict("Idempotency key was reused with different or cross-group data.");
            return toSettlement(settlement);
        }

        if (!request.amount().currency().name().equals(group.getCurrencyCode()))
            throw badRequest("Settlement currency must match the group currency.");
        BigDecimal amount;
        try { amount = Money.of(group.getCurrencyCode(), request.amount().toBigDecimal()).amount(); }
        catch (RuntimeException ex) { throw badRequest(ex.getMessage()); }
        if (amount.signum() <= 0) throw badRequest("Settlement amount must be greater than zero.");
        if (request.payerMemberId().equals(request.receiverMemberId()))
            throw badRequest("Payer and receiver must be different members.");

        GroupMemberEntity payer = activeMember(groupId, request.payerMemberId());
        GroupMemberEntity receiver = activeMember(groupId, request.receiverMemberId());
        Map<Long, BigDecimal> net = balanceService.calculateNet(groupId);
        BigDecimal payerBalance = net.getOrDefault(payer.getId(), BigDecimal.ZERO);
        BigDecimal receiverBalance = net.getOrDefault(receiver.getId(), BigDecimal.ZERO);
        if (payerBalance.signum() >= 0)
            throw conflict("Payer has no outstanding debt.");
        if (receiverBalance.signum() <= 0)
            throw conflict("Receiver has no outstanding credit.");
        BigDecimal maximum = payerBalance.negate().min(receiverBalance);
        if (amount.compareTo(maximum) > 0)
            throw conflict("Settlement amount exceeds the current debt.");

        Instant now = Instant.now();
        SettlementEntity saved = settlementRepository.saveAndFlush(new SettlementEntity(
            group, payer, receiver, actor, amount, request.settlementDate(),
            normalizeNote(request.note()), requestId, hash, now));
        return toSettlement(saved);
    }

    @Transactional
    public FundEntryResponse createFundEntry(Long userId, Long groupId,
                                              FundEntryCreateRequest request, String key) {
        groupService.ensureActiveUser(userId);
        GroupMemberEntity actor = groupService.requireActiveMember(groupId, userId);
        groupService.requireOwner(groupId, userId);
        GroupEntity group = groupService.lockGroup(groupId);
        if (group.isArchived()) throw conflict("Archived groups are read-only.");
        String requestId = normalizeRequestId(userId, key);
        String hash = hashFund(groupId, request);
        var existing = fundRepository.findByRequestId(requestId);
        if (existing.isPresent()) {
            if (!existing.get().getGroupWallet().getGroup().getId().equals(groupId)
                || !existing.get().getRequestHash().equals(hash))
                throw conflict("Idempotency key was reused with different or cross-group data.");
            return toFund(existing.get());
        }
        if (!"CONTRIBUTION".equals(request.type()) && !"REFUND".equals(request.type()))
            throw badRequest("Fund entry type must be CONTRIBUTION or REFUND.");
        if (!request.amount().currency().name().equals(group.getCurrencyCode()))
            throw badRequest("Fund entry currency must match the group currency.");
        BigDecimal amount;
        try { amount = Money.of(group.getCurrencyCode(), request.amount().toBigDecimal()).amount(); }
        catch (RuntimeException ex) { throw badRequest(ex.getMessage()); }
        if (amount.signum() <= 0) throw badRequest("Fund entry amount must be greater than zero.");
        GroupMemberEntity member = activeMember(groupId, request.memberId());
        var wallet = walletRepository.findByGroup_Id(groupId)
            .orElseThrow(() -> new IllegalStateException("Group shared wallet is missing."));
        if ("REFUND".equals(request.type())) {
            BigDecimal balance = walletRepository.computeBalance(wallet.getId());
            if (balance == null) balance = BigDecimal.ZERO;
            if (balance.compareTo(amount) < 0) throw conflict("Shared fund balance is insufficient.");
        }
        Instant now = Instant.now();
        GroupFundEntryEntity saved = fundRepository.saveAndFlush(new GroupFundEntryEntity(
            wallet, member, null, actor, request.type(), amount, request.entryDate(),
            normalizeNote(request.note()), requestId, hash, now));
        return toFund(saved);
    }

    @Transactional(readOnly = true)
    public SettlementPageResponse listSettlements(Long userId, Long groupId, String cursor, int size) {
        groupService.ensureActiveUser(userId);
        groupService.requireActiveMember(groupId, userId);
        if (size < 1 || size > 100) throw badRequest("pageSize must be between 1 and 100.");
        Cursor parsed = parseCursor(cursor);
        List<SettlementEntity> fetched = settlementRepository.findPageByGroupId(
            groupId, parsed == null ? MAX_DATE : parsed.date(), parsed == null ? 0L : parsed.id(),
            PageRequest.of(0, size + 1));
        boolean more = fetched.size() > size;
        List<SettlementEntity> page = more ? fetched.subList(0, size) : fetched;
        String next = more ? encodeCursor(page.get(page.size() - 1).getSettlementDate(),
            page.get(page.size() - 1).getId()) : null;
        return new SettlementPageResponse(page.stream().map(this::toSettlement).toList(),
            new PageInfo(next, more));
    }

    @Transactional(readOnly = true)
    public FundEntryPageResponse listFundEntries(Long userId, Long groupId, String cursor, int size) {
        groupService.ensureActiveUser(userId);
        groupService.requireActiveMember(groupId, userId);
        if (size < 1 || size > 100) throw badRequest("pageSize must be between 1 and 100.");
        var wallet = walletRepository.findByGroup_Id(groupId)
            .orElseThrow(() -> new IllegalStateException("Group shared wallet is missing."));
        List<GroupFundEntryEntity> all = fundRepository.findByGroupWallet_IdOrderByEntryDateDescIdDesc(wallet.getId());
        int from;
        try {
            from = cursor == null || cursor.isBlank() ? 0 : Integer.parseInt(cursor);
        } catch (NumberFormatException ex) {
            throw badRequest("Fund entry cursor is invalid.");
        }
        if (from < 0 || from >= all.size() && !all.isEmpty()) throw badRequest("Fund entry cursor is invalid.");
        int end = Math.min(from + size, all.size());
        List<GroupFundEntryEntity> page = all.subList(from, end);
        String next = end < all.size() ? String.valueOf(end) : null;
        return new FundEntryPageResponse(page.stream().map(this::toFund).toList(), new PageInfo(next, end < all.size()));
    }

    private GroupMemberEntity activeMember(Long groupId, Long memberId) {
        GroupMemberEntity member = memberRepository.findByIdAndGroup_Id(memberId, groupId)
            .orElseThrow(() -> badRequest("Member must belong to this group."));
        if (!member.isActive()) throw badRequest("Member must be active.");
        return member;
    }

    private SettlementResponse toSettlement(SettlementEntity s) {
        return new SettlementResponse(s.getId().toString(),
            s.getPayer().getId().toString(), s.getPayer().getDisplayName(),
            s.getReceiver().getId().toString(), s.getReceiver().getDisplayName(),
            MoneyValue.of(CurrencyCode.valueOf(s.getGroup().getCurrencyCode()), s.getAmount()),
            s.getSettlementDate(), s.getNote(), s.getStatus());
    }

    private FundEntryResponse toFund(GroupFundEntryEntity e) {
        return new FundEntryResponse(e.getId().toString(), e.getType(),
            e.getMember() == null ? null : e.getMember().getId().toString(),
            e.getMember() == null ? null : e.getMember().getDisplayName(),
            MoneyValue.of(CurrencyCode.valueOf(e.getGroupWallet().getGroup().getCurrencyCode()), e.getAmount()),
            e.getEntryDate(), e.getNote());
    }

    private static String normalizeRequestId(Long userId, String key) {
        if (key == null || key.isBlank() || key.length() > 100)
            throw badRequest("Idempotency-Key is required and must contain at most 100 characters.");
        try { return userId + ":" + UUID.fromString(key.trim()); }
        catch (IllegalArgumentException ex) { throw badRequest("Idempotency-Key must be a UUID."); }
    }

    private static String hashSettlement(Long groupId, SettlementCreateRequest r) {
        return sha256(groupId + "|" + r.payerMemberId() + "|" + r.receiverMemberId() + "|" +
            r.amount().currency().name() + "|" + r.amount().toBigDecimal().stripTrailingZeros().toPlainString()
            + "|" + r.settlementDate() + "|" + normalizeNoteStatic(r.note()));
    }

    private static String hashFund(Long groupId, FundEntryCreateRequest r) {
        return sha256(groupId + "|" + r.type() + "|" + r.memberId() + "|" +
            r.amount().currency().name() + "|" + r.amount().toBigDecimal().stripTrailingZeros().toPlainString()
            + "|" + r.entryDate() + "|" + normalizeNoteStatic(r.note()));
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("SHA-256 is not available.", ex); }
    }

    private static String normalizeNote(String note) {
        if (note == null) return null;
        String trimmed = note.trim();
        if (trimmed.length() > 2000) throw badRequest("Note must contain at most 2000 characters.");
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeNoteStatic(String note) {
        return note == null ? "" : note.trim();
    }

    private record Cursor(LocalDate date, Long id) {}

    private static Cursor parseCursor(String token) {
        if (token == null || token.isBlank()) return null;
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", -1);
            if (parts.length != 2) throw new IllegalArgumentException();
            return new Cursor(LocalDate.parse(parts[0]), Long.parseLong(parts[1]));
        } catch (IllegalArgumentException ex) { throw badRequest("Settlement cursor is invalid."); }
    }

    private static String encodeCursor(LocalDate date, Long id) {
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString((date + ":" + id).getBytes(StandardCharsets.UTF_8));
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
