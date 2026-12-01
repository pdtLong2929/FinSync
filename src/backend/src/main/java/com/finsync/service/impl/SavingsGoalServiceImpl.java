package com.finsync.service.impl;

import com.finsync.dto.BudgetAndSavingsDtos.CreateSavingsContributionRequest;
import com.finsync.dto.BudgetAndSavingsDtos.CreateSavingsGoalRequest;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsContributionResponse;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsGoalDetailResponse;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsGoalResponse;
import com.finsync.dto.BudgetAndSavingsDtos.UpdateSavingsGoalRequest;
import com.finsync.dto.BudgetAndSavingsDtos.WalletSavingsAllocation;
import com.finsync.entity.PersonalWallet;
import com.finsync.entity.SavingsContribution;
import com.finsync.entity.SavingsGoal;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.SavingsContributionType;
import com.finsync.exception.ApiException;
import com.finsync.repository.SavingsContributionRepository;
import com.finsync.repository.SavingsGoalRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.SavingsGoalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SavingsGoalServiceImpl implements SavingsGoalService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final SavingsGoalRepository goals;
    private final SavingsContributionRepository contributions;

    @Override
    @Transactional(readOnly = true)
    public List<SavingsGoalResponse> listGoals(SessionPrincipal principal, boolean includeArchived) {
        User user = access.requireActiveUser(principal);
        return goals.findByUser_IdOrderByCreatedAtDesc(user.getId()).stream()
                .filter(g -> includeArchived || !g.isArchived())
                .map(this::toGoalResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SavingsGoalDetailResponse getGoalDetail(SessionPrincipal principal, UUID goalId) {
        User user = access.requireActiveUser(principal);
        SavingsGoal goal = goals.findByIdAndUser_Id(goalId, user.getId())
                .orElseThrow(() -> new ApiException(404, "SAVINGS_GOAL_NOT_FOUND", "Savings goal not found"));
        List<SavingsContribution> rows = contributions.findByGoalIdWithWalletOrderByDateDesc(goal.getId());

        Map<UUID, PersonalWallet> walletById = new LinkedHashMap<>();
        Map<UUID, BigDecimal> netByWallet = new LinkedHashMap<>();
        BigDecimal totalSaved = BigDecimal.ZERO;
        List<SavingsContributionResponse> contributionResponses = new ArrayList<>(rows.size());
        for (SavingsContribution row : rows) {
            PersonalWallet wallet = row.getWallet();
            walletById.putIfAbsent(wallet.getId(), wallet);
            BigDecimal signed = row.getType() == SavingsContributionType.ALLOCATE
                    ? row.getAmount() : row.getAmount().negate();
            totalSaved = totalSaved.add(signed);
            netByWallet.merge(wallet.getId(), signed, BigDecimal::add);
            contributionResponses.add(toContributionResponse(row, goal));
        }

        List<WalletSavingsAllocation> allocations = netByWallet.entrySet().stream()
                .filter(e -> e.getValue().signum() > 0)
                .map(e -> {
                    PersonalWallet w = walletById.get(e.getKey());
                    return new WalletSavingsAllocation(
                            w.getId(),
                            w.getName(),
                            w.isArchived(),
                            MoneyValidation.format(e.getValue())
                    );
                })
                .toList();

        return new SavingsGoalDetailResponse(
                toGoalResponse(goal, totalSaved),
                allocations,
                contributionResponses
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<SavingsContributionResponse> listContributions(SessionPrincipal principal, UUID goalId) {
        User user = access.requireActiveUser(principal);
        SavingsGoal goal = goals.findByIdAndUser_Id(goalId, user.getId())
                .orElseThrow(() -> new ApiException(404, "SAVINGS_GOAL_NOT_FOUND", "Savings goal not found"));
        return contributions.findByGoalIdWithWalletOrderByDateDesc(goal.getId()).stream()
                .map(c -> toContributionResponse(c, goal))
                .toList();
    }

    @Override
    @Transactional
    public SavingsGoalResponse createGoal(SessionPrincipal principal, CreateSavingsGoalRequest request) {
        User user = balanceSupport.lockActiveUser(principal);
        String name = normalizeRequiredName(request.name());
        BigDecimal targetAmount = MoneyValidation.requirePositiveAmount(
                request.targetAmount(), request.currencyCode(), "targetAmount");
        validateDateRange(request.startDate(), request.targetDate());

        SavingsGoal goal = new SavingsGoal();
        goal.setUser(user);
        goal.setName(name);
        goal.setCurrencyCode(request.currencyCode());
        goal.setTargetAmount(targetAmount);
        goal.setStartDate(request.startDate());
        goal.setTargetDate(request.targetDate());
        goal.setNote(normalizeOptionalNote(request.note()));
        goal = goals.saveAndFlush(goal);
        return toGoalResponse(goal, BigDecimal.ZERO);
    }

    @Override
    @Transactional
    public SavingsGoalResponse updateGoal(SessionPrincipal principal, UUID goalId, UpdateSavingsGoalRequest request) {
        User user = balanceSupport.lockActiveUser(principal);
        SavingsGoal goal = goals.findByIdAndUserIdForUpdate(goalId, user.getId())
                .orElseThrow(() -> new ApiException(404, "SAVINGS_GOAL_NOT_FOUND", "Savings goal not found"));
        if (!goal.getVersion().equals(request.version())) {
            throw new ApiException(409, "SAVINGS_GOAL_VERSION_CONFLICT", "Savings goal changed; reload before saving");
        }
        if (goal.isArchived()) {
            throw new ApiException(409, "SAVINGS_GOAL_ARCHIVED", "Archived savings goal cannot be updated");
        }
        if (request.name() != null) {
            goal.setName(normalizeRequiredName(request.name()));
        }

        CurrencyCode targetCurrency = request.currencyCode() != null ? request.currencyCode() : goal.getCurrencyCode();
        if (request.currencyCode() != null && request.currencyCode() != goal.getCurrencyCode()) {
            if (contributions.existsByGoal_Id(goal.getId())) {
                throw new ApiException(409, "CURRENCY_IMMUTABLE",
                        "Goal currency cannot change after contributions exist");
            }
            goal.setCurrencyCode(targetCurrency);
        }

        if (request.targetAmount() != null) {
            goal.setTargetAmount(MoneyValidation.requirePositiveAmount(
                    request.targetAmount(), targetCurrency, "targetAmount"));
        }

        LocalDate nextStartDate = request.startDate() != null ? request.startDate() : goal.getStartDate();
        LocalDate nextTargetDate = Boolean.TRUE.equals(request.clearTargetDate())
                ? null
                : (request.targetDate() != null ? request.targetDate() : goal.getTargetDate());
        validateDateRange(nextStartDate, nextTargetDate);
        goal.setStartDate(nextStartDate);
        goal.setTargetDate(nextTargetDate);

        if (request.note() != null) {
            goal.setNote(normalizeOptionalNote(request.note()));
        }
        goals.flush();
        return toGoalResponse(goal);
    }

    @Override
    @Transactional
    public SavingsGoalResponse archiveGoal(SessionPrincipal principal, UUID goalId) {
        User user = balanceSupport.lockActiveUser(principal);
        SavingsGoal goal = goals.findByIdAndUserIdForUpdate(goalId, user.getId())
                .orElseThrow(() -> new ApiException(404, "SAVINGS_GOAL_NOT_FOUND", "Savings goal not found"));
        if (goal.isArchived()) {
            throw new ApiException(409, "SAVINGS_GOAL_ALREADY_ARCHIVED", "Savings goal is already archived");
        }
        BigDecimal totalSaved = contributions.sumNetSavedByGoalId(goal.getId());
        if (totalSaved.signum() > 0) {
            throw new ApiException(409, "SAVINGS_GOAL_HAS_RESERVE",
                    "Release all reserved savings before archiving this goal");
        }
        goal.setArchivedAt(Instant.now());
        goals.flush();
        return toGoalResponse(goal, totalSaved);
    }

    @Override
    @Transactional
    public SavingsGoalResponse unarchiveGoal(SessionPrincipal principal, UUID goalId) {
        User user = balanceSupport.lockActiveUser(principal);
        SavingsGoal goal = goals.findByIdAndUserIdForUpdate(goalId, user.getId())
                .orElseThrow(() -> new ApiException(404, "SAVINGS_GOAL_NOT_FOUND", "Savings goal not found"));
        if (!goal.isArchived()) {
            throw new ApiException(409, "SAVINGS_GOAL_NOT_ARCHIVED", "Savings goal is not archived");
        }
        goal.setArchivedAt(null);
        goals.flush();
        return toGoalResponse(goal);
    }

    @Override
    @Transactional
    public SavingsContributionResponse recordContribution(
            SessionPrincipal principal,
            UUID goalId,
            CreateSavingsContributionRequest request
    ) {
        // Strict lock order per database_design.md §4.5: users -> personal_wallets -> savings_goals.
        User user = balanceSupport.lockActiveUser(principal);
        PersonalWallet wallet = balanceSupport.lockOwnedWallet(request.walletId(), user.getId());
        SavingsGoal goal = goals.findByIdAndUserIdForUpdate(goalId, user.getId())
                .orElseThrow(() -> new ApiException(404, "SAVINGS_GOAL_NOT_FOUND", "Savings goal not found"));

        if (wallet.getCurrencyCode() != goal.getCurrencyCode()) {
            throw ApiException.invalid("walletId", "Wallet currency must match the savings goal currency");
        }
        BigDecimal amount = MoneyValidation.requirePositiveAmount(
                request.amount(), goal.getCurrencyCode(), "amount");
        String note = normalizeOptionalNote(request.note());

        String requestHash = IdempotencySupport.sha256(String.join("|",
                user.getId().toString(),
                goal.getId().toString(),
                wallet.getId().toString(),
                request.type().name(),
                MoneyValidation.format(amount),
                request.entryDate().toString(),
                note == null ? "" : note
        ));

        var existing = contributions.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            SavingsContribution found = existing.get();
            if (!found.getGoal().getUser().getId().equals(user.getId())
                    || !found.getGoal().getId().equals(goal.getId())) {
                throw new ApiException(409, "IDEMPOTENCY_CONFLICT", "requestId belongs to another user or goal");
            }
            IdempotencySupport.verifySameHash(found.getRequestHash(), requestHash);
            return toContributionResponse(found, goal);
        }

        if (goal.isArchived()) {
            throw new ApiException(409, "SAVINGS_GOAL_ARCHIVED", "Archived savings goal cannot receive contributions");
        }

        if (request.type() == SavingsContributionType.ALLOCATE) {
            balanceSupport.requireWalletActive(wallet);
            BigDecimal currentBalance = balanceSupport.computeWalletBalance(wallet);
            BigDecimal totalReserved = balanceSupport.computeWalletReserved(wallet.getId());
            BigDecimal available = currentBalance.subtract(totalReserved);
            if (amount.compareTo(available) > 0) {
                throw new ApiException(422, "INSUFFICIENT_AVAILABLE_BALANCE",
                        "Available wallet balance after existing savings reserves is insufficient");
            }
        } else {
            BigDecimal pairReserved = contributions.sumNetReservedByGoalIdAndWalletId(goal.getId(), wallet.getId());
            if (amount.compareTo(pairReserved) > 0) {
                throw new ApiException(422, "INSUFFICIENT_SAVINGS_RESERVE",
                        "Release amount exceeds the net savings reserved from this wallet for the goal");
            }
        }

        SavingsContribution entry = new SavingsContribution();
        entry.setGoal(goal);
        entry.setWallet(wallet);
        entry.setType(request.type());
        entry.setAmount(amount);
        entry.setEntryDate(request.entryDate());
        entry.setNote(note);
        entry.setRequestId(request.requestId());
        entry.setRequestHash(requestHash);
        entry = contributions.saveAndFlush(entry);
        return toContributionResponse(entry, goal);
    }

    private SavingsGoalResponse toGoalResponse(SavingsGoal goal) {
        return toGoalResponse(goal, contributions.sumNetSavedByGoalId(goal.getId()));
    }

    private SavingsGoalResponse toGoalResponse(SavingsGoal goal, BigDecimal savedAmount) {
        BigDecimal remaining = goal.getTargetAmount().subtract(savedAmount);
        if (remaining.signum() < 0) {
            remaining = BigDecimal.ZERO;
        }
        BigDecimal progress = BudgetAndSavingsMath.computePercentage(savedAmount, goal.getTargetAmount());
        boolean completed = savedAmount.compareTo(goal.getTargetAmount()) >= 0;
        return new SavingsGoalResponse(
                goal.getId(),
                goal.getName(),
                goal.getCurrencyCode(),
                MoneyValidation.format(goal.getTargetAmount()),
                MoneyValidation.format(savedAmount),
                MoneyValidation.format(remaining),
                MoneyValidation.format(progress),
                completed,
                goal.getStartDate(),
                goal.getTargetDate(),
                goal.getNote(),
                goal.isArchived(),
                goal.getArchivedAt(),
                goal.getVersion(),
                goal.getCreatedAt()
        );
    }

    private static SavingsContributionResponse toContributionResponse(SavingsContribution c, SavingsGoal goal) {
        return new SavingsContributionResponse(
                c.getId(),
                goal.getId(),
                c.getWallet().getId(),
                c.getWallet().getName(),
                goal.getCurrencyCode(),
                c.getType(),
                MoneyValidation.format(c.getAmount()),
                c.getEntryDate(),
                c.getNote(),
                c.getRequestId(),
                c.getCreatedAt()
        );
    }

    private static void validateDateRange(LocalDate startDate, LocalDate targetDate) {
        if (targetDate != null && targetDate.isBefore(startDate)) {
            throw ApiException.invalid("targetDate", "targetDate must be on or after startDate");
        }
    }

    private static String normalizeRequiredName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.invalid("name", "name must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 150) {
            throw ApiException.invalid("name", "Maximum length is 150");
        }
        return trimmed;
    }

    private static String normalizeOptionalNote(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }
}
