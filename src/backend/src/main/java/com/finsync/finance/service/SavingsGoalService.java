package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.SavingsGoalDtos.ContributionRequest;
import com.finsync.finance.dto.SavingsGoalDtos.ContributionResponse;
import com.finsync.finance.dto.SavingsGoalDtos.GoalCreateRequest;
import com.finsync.finance.dto.SavingsGoalDtos.GoalListResponse;
import com.finsync.finance.dto.SavingsGoalDtos.GoalResponse;
import com.finsync.finance.dto.SavingsGoalDtos.GoalUpdateRequest;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.entity.PersonalWalletEntity;
import com.finsync.finance.entity.SavingsContributionEntity;
import com.finsync.finance.entity.SavingsGoalEntity;
import com.finsync.finance.repository.SavingsContributionRepository;
import com.finsync.finance.repository.SavingsGoalRepository;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SavingsGoalService {
    private final SavingsGoalRepository goalRepository;
    private final SavingsContributionRepository contributionRepository;
    private final WalletRepository walletRepository;

    public SavingsGoalService(SavingsGoalRepository goalRepository,
                              SavingsContributionRepository contributionRepository,
                              WalletRepository walletRepository) {
        this.goalRepository = goalRepository;
        this.contributionRepository = contributionRepository;
        this.walletRepository = walletRepository;
    }

    @Transactional(readOnly = true)
    public GoalListResponse list(Long userId) {
        ensureActiveUser(userId);
        return new GoalListResponse(goalRepository.findByUserIdOrderByIdDesc(userId).stream()
            .map(this::toResponse).toList());
    }

    @Transactional(readOnly = true)
    public GoalResponse get(Long userId, Long goalId) {
        ensureActiveUser(userId);
        return goalRepository.findByIdAndUserId(goalId, userId)
            .map(this::toResponse).orElseThrow(() -> notFound("Savings goal not found."));
    }

    @Transactional
    public GoalResponse create(Long userId, GoalCreateRequest request) {
        ensureActiveUser(userId);
        String name = normalizeName(request.name());
        validateDates(request.startDate(), request.targetDate());
        BigDecimal target = normalize(request.targetAmount(), request.currency().name());
        if (target.signum() <= 0) throw badRequest("Target amount must be greater than zero.");
        Instant now = Instant.now();
        SavingsGoalEntity saved = goalRepository.saveAndFlush(new SavingsGoalEntity(
            userId, name, request.currency().name(), target, request.startDate(), request.targetDate(), now));
        return toResponse(saved);
    }

    @Transactional
    public GoalResponse update(Long userId, Long goalId, GoalUpdateRequest request) {
        ensureActiveUser(userId);
        SavingsGoalEntity goal = goalRepository.findByIdAndUserIdForUpdate(goalId, userId)
            .orElseThrow(() -> notFound("Savings goal not found."));
        if (goal.isArchived()) throw conflict("Archived goals are read-only.");
        if (request.version() != goal.getVersion()) throw conflict("Goal has changed; reload and try again.");
        validateDates(goal.getStartDate(), request.targetDate());
        BigDecimal target = request.targetAmount() == null ? null :
            normalize(request.targetAmount(), goal.getCurrencyCode());
        if (target != null && target.signum() <= 0) throw badRequest("Target amount must be greater than zero.");
        String name = request.name() == null ? null : normalizeName(request.name());
        goal.update(name, target, request.targetDate(), Instant.now());
        goalRepository.saveAndFlush(goal);
        return toResponse(goal);
    }

    @Transactional
    public GoalResponse archive(Long userId, Long goalId) {
        ensureActiveUser(userId);
        SavingsGoalEntity goal = goalRepository.findByIdAndUserIdForUpdate(goalId, userId)
            .orElseThrow(() -> notFound("Savings goal not found."));
        if (goal.isArchived()) return toResponse(goal);
        BigDecimal progress = contributionRepository.computeGoalProgress(goalId);
        if (progress == null) progress = BigDecimal.ZERO;
        if (progress.signum() != 0) throw conflict("A goal can be archived only when no funds remain allocated.");
        goal.archive(Instant.now());
        goalRepository.saveAndFlush(goal);
        return toResponse(goal);
    }

    @Transactional
    public ContributionResponse allocate(Long userId, Long goalId,
                                         ContributionRequest request, String key) {
        return mutate(userId, goalId, request, key, "ALLOCATE");
    }

    @Transactional
    public ContributionResponse release(Long userId, Long goalId,
                                        ContributionRequest request, String key) {
        return mutate(userId, goalId, request, key, "RELEASE");
    }

    private ContributionResponse mutate(Long userId, Long goalId, ContributionRequest request,
                                        String key, String type) {
        ensureActiveUser(userId);
        walletRepository.lockActiveUser(userId).orElseThrow(() -> forbidden("Active user account required."));
        SavingsGoalEntity goal = goalRepository.findByIdAndUserIdForUpdate(goalId, userId)
            .orElseThrow(() -> notFound("Savings goal not found."));
        if (goal.isArchived()) throw conflict("Archived goals are read-only.");
        String requestId = normalizeRequestId(userId, key);
        String hash = hash(goalId, type, request);
        var existing = contributionRepository.findByRequestId(requestId);
        if (existing.isPresent()) {
            if (!existing.get().getGoal().getUserId().equals(userId)
                || !existing.get().getRequestHash().equals(hash))
                throw conflict("Idempotency key was reused with different or cross-user data.");
            return toContribution(existing.get());
        }

        PersonalWalletEntity wallet = walletRepository.findByIdAndUserIdForUpdate(request.walletId(), userId)
            .orElseThrow(() -> notFound("Wallet not found."));
        if (wallet.getArchivedAt() != null) throw badRequest("Allocations require an active wallet.");
        if (!wallet.getCurrencyCode().equals(goal.getCurrencyCode()))
            throw badRequest("Wallet currency must match the savings goal currency.");
        BigDecimal amount = normalize(request.amount(), goal.getCurrencyCode());
        if (amount.signum() <= 0) throw badRequest("Contribution amount must be greater than zero.");

        if ("ALLOCATE".equals(type)) {
            var balanceRow = walletRepository.findBalance(userId, wallet.getId())
                .orElseThrow(() -> notFound("Wallet not found."));
            BigDecimal reserved = walletRepository.computeReservedBalance(wallet.getId());
            if (reserved == null) reserved = BigDecimal.ZERO;
            BigDecimal available = balanceRow.getBalance().subtract(reserved);
            if (available.compareTo(amount) < 0)
                throw conflict("Wallet has insufficient available balance after existing allocations.");
        } else {
            BigDecimal goalProgress = contributionRepository.computeGoalProgress(goalId);
            if (goalProgress == null) goalProgress = BigDecimal.ZERO;
            if (goalProgress.compareTo(amount) < 0)
                throw conflict("Release amount cannot exceed the goal's allocated progress.");
        }

        Instant now = Instant.now();
        SavingsContributionEntity saved = contributionRepository.saveAndFlush(
            new SavingsContributionEntity(goal, wallet, type, amount, request.entryDate(),
                requestId, hash, now));
        return toContribution(saved);
    }

    private GoalResponse toResponse(SavingsGoalEntity goal) {
        CurrencyCode currency = CurrencyCode.valueOf(goal.getCurrencyCode());
        BigDecimal progress = contributionRepository.computeGoalProgress(goal.getId());
        if (progress == null) progress = BigDecimal.ZERO;
        return new GoalResponse(
            goal.getId().toString(), goal.getName(), currency,
            MoneyValue.of(currency, goal.getTargetAmount()),
            goal.getStartDate(), goal.getTargetDate(),
            MoneyValue.of(currency, progress), goal.isArchived(), goal.getVersion());
    }

    private ContributionResponse toContribution(SavingsContributionEntity entry) {
        CurrencyCode currency = CurrencyCode.valueOf(entry.getGoal().getCurrencyCode());
        return new ContributionResponse(
            entry.getId().toString(), entry.getGoal().getId().toString(),
            entry.getWallet().getId().toString(), entry.getType(),
            MoneyValue.of(currency, entry.getAmount()), entry.getEntryDate());
    }

    private void ensureActiveUser(Long userId) {
        if (userId == null || !walletRepository.isActiveUser(userId))
            throw forbidden("Active user account required.");
    }

    private static void validateDates(java.time.LocalDate start, java.time.LocalDate target) {
        if (target != null && target.isBefore(start))
            throw badRequest("Target date must not be before the start date.");
    }

    private static String normalizeName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty() || value.length() > 100)
            throw badRequest("Goal name must contain between 1 and 100 characters.");
        return value;
    }

    private static BigDecimal normalize(MoneyValue value, String currency) {
        try {
            if (!value.currency().name().equals(currency))
                throw badRequest("Goal amount currency must be " + currency + ".");
            return Money.of(currency, value.toBigDecimal()).amount();
        } catch (IllegalArgumentException | ArithmeticException ex) {
            throw badRequest(ex.getMessage());
        }
    }

    private static String normalizeRequestId(Long userId, String key) {
        if (key == null || key.isBlank() || key.length() > 100)
            throw badRequest("Idempotency-Key is required and must contain at most 100 characters.");
        try {
            return userId + ":" + UUID.fromString(key.trim());
        } catch (IllegalArgumentException ex) {
            throw badRequest("Idempotency-Key must be a UUID.");
        }
    }

    private static String hash(Long goalId, String type, ContributionRequest request) {
        String canonical = goalId + "|" + type + "|" + request.walletId() + "|" +
            request.amount().currency().name() + "|" +
            request.amount().toBigDecimal().stripTrailingZeros().toPlainString() + "|" +
            request.entryDate();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 is not available.", ex);
        }
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
    private static ResponseStatusException forbidden(String message) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
    }
}
