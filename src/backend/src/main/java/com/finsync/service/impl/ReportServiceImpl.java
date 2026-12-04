package com.finsync.service.impl;

import com.finsync.dto.ReportDtos.CategoryBreakdownItem;
import com.finsync.dto.ReportDtos.CategoryMomComparison;
import com.finsync.dto.ReportDtos.CurrencyCashflowReport;
import com.finsync.dto.ReportDtos.DailyCashflowPoint;
import com.finsync.dto.ReportDtos.ExportedReportFile;
import com.finsync.dto.ReportDtos.GroupExpenseSummaryReportResponse;
import com.finsync.dto.ReportDtos.GroupMemberReportItem;
import com.finsync.dto.ReportDtos.PersonalCashflowReportResponse;
import com.finsync.dto.ReportDtos.PersonalMomComparisonResponse;
import com.finsync.dto.ReportExportFormat;
import com.finsync.entity.Category;
import com.finsync.entity.ExpenseGroup;
import com.finsync.entity.GroupExpense;
import com.finsync.entity.GroupExpenseSplit;
import com.finsync.entity.GroupFundEntry;
import com.finsync.entity.GroupMember;
import com.finsync.entity.GroupWallet;
import com.finsync.entity.PersonalTransaction;
import com.finsync.entity.Settlement;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.FundingSource;
import com.finsync.entity.enums.GroupFundEntryType;
import com.finsync.entity.enums.TransactionType;
import com.finsync.repository.GroupExpenseRepository;
import com.finsync.repository.GroupExpenseSplitRepository;
import com.finsync.repository.GroupFundEntryRepository;
import com.finsync.repository.GroupMemberRepository;
import com.finsync.repository.GroupWalletRepository;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.repository.SettlementRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final GroupAccessSupport access;
    private final PersonalTransactionRepository personalTransactions;
    private final GroupExpenseRepository groupExpenses;
    private final GroupExpenseSplitRepository splits;
    private final GroupWalletRepository groupWallets;
    private final GroupFundEntryRepository groupFundEntries;
    private final GroupMemberRepository members;
    private final SettlementRepository settlements;

    private static final class CategoryBucket {
        final Category category;
        BigDecimal total = BigDecimal.ZERO;
        long count = 0;

        CategoryBucket(Category category) {
            this.category = category;
        }

        void add(BigDecimal amount) {
            total = total.add(amount);
            count++;
        }
    }

    private static final class DailyBucket {
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
    }

    private static final class MomBucket {
        final Category category;
        final TransactionType type;
        BigDecimal current = BigDecimal.ZERO;
        BigDecimal previous = BigDecimal.ZERO;

        MomBucket(Category category, TransactionType type) {
            this.category = category;
            this.type = type;
        }
    }

    private static final class MemberReportBucket {
        final GroupMember member;
        BigDecimal paidOutOfPocket = BigDecimal.ZERO;
        BigDecimal totalShare = BigDecimal.ZERO;
        BigDecimal fundContributed = BigDecimal.ZERO;
        BigDecimal fundRefunded = BigDecimal.ZERO;
        BigDecimal settlementsPaid = BigDecimal.ZERO;
        BigDecimal settlementsReceived = BigDecimal.ZERO;

        MemberReportBucket(GroupMember member) {
            this.member = member;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalCashflowReportResponse getPersonalCashflow(
            SessionPrincipal principal,
            LocalDate fromDate,
            LocalDate toDate,
            CurrencyCode currencyCode
    ) {
        User user = access.requireActiveUser(principal);
        ReportAnalyticsMath.validateDateRange(fromDate, toDate, true);

        List<PersonalTransaction> rows = personalTransactions.findPersonalForReport(
                user.getId(), fromDate, toDate, currencyCode);

        Map<CurrencyCode, List<PersonalTransaction>> byCurrency = new EnumMap<>(CurrencyCode.class);
        for (PersonalTransaction tx : rows) {
            byCurrency.computeIfAbsent(tx.getWallet().getCurrencyCode(), ignored -> new ArrayList<>()).add(tx);
        }

        List<CurrencyCode> targetCurrencies = currencyCode != null
                ? List.of(currencyCode)
                : List.of(CurrencyCode.VND, CurrencyCode.USD);

        List<CurrencyCashflowReport> reports = targetCurrencies.stream()
                .map(cur -> buildCurrencyCashflow(cur, byCurrency.getOrDefault(cur, List.of())))
                .toList();

        return new PersonalCashflowReportResponse(fromDate, toDate, reports);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalMomComparisonResponse getPersonalMomComparison(
            SessionPrincipal principal,
            String month,
            CurrencyCode currencyCode
    ) {
        User user = access.requireActiveUser(principal);
        YearMonth currentMonth = ReportAnalyticsMath.parseYearMonth(month);
        YearMonth previousMonth = currentMonth.minusMonths(1);
        CurrencyCode effectiveCurrency = currencyCode != null ? currencyCode : user.getDefaultCurrency();

        LocalDate rangeStart = previousMonth.atDay(1);
        LocalDate rangeEnd = currentMonth.atEndOfMonth();
        LocalDate currentStart = currentMonth.atDay(1);

        List<PersonalTransaction> rows = personalTransactions.findPersonalForReport(
                user.getId(), rangeStart, rangeEnd, effectiveCurrency);

        BigDecimal currentIncome = BigDecimal.ZERO;
        BigDecimal previousIncome = BigDecimal.ZERO;
        BigDecimal currentExpense = BigDecimal.ZERO;
        BigDecimal previousExpense = BigDecimal.ZERO;

        Map<String, MomBucket> categoryBuckets = new HashMap<>();
        for (PersonalTransaction tx : rows) {
            boolean isCurrent = !tx.getTransactionDate().isBefore(currentStart);
            if (tx.getType() == TransactionType.INCOME) {
                if (isCurrent) {
                    currentIncome = currentIncome.add(tx.getAmount());
                } else {
                    previousIncome = previousIncome.add(tx.getAmount());
                }
            } else {
                if (isCurrent) {
                    currentExpense = currentExpense.add(tx.getAmount());
                } else {
                    previousExpense = previousExpense.add(tx.getAmount());
                }
            }

            String key = tx.getType().name() + ":" + tx.getCategory().getId();
            MomBucket bucket = categoryBuckets.computeIfAbsent(
                    key, ignored -> new MomBucket(tx.getCategory(), tx.getType()));
            if (isCurrent) {
                bucket.current = bucket.current.add(tx.getAmount());
            } else {
                bucket.previous = bucket.previous.add(tx.getAmount());
            }
        }

        BigDecimal incomeDelta = currentIncome.subtract(previousIncome);
        BigDecimal expenseDelta = currentExpense.subtract(previousExpense);
        BigDecimal currentNet = currentIncome.subtract(currentExpense);
        BigDecimal previousNet = previousIncome.subtract(previousExpense);
        BigDecimal netDelta = currentNet.subtract(previousNet);

        List<CategoryMomComparison> categoryComparisons = categoryBuckets.values().stream()
                .sorted(Comparator
                        .comparing((MomBucket b) -> b.current, Comparator.reverseOrder())
                        .thenComparing(b -> b.previous, Comparator.reverseOrder())
                        .thenComparing(b -> b.category.getName()))
                .map(b -> new CategoryMomComparison(
                        b.category.getId(),
                        b.category.getName(),
                        b.type,
                        MoneyValidation.format(b.current),
                        MoneyValidation.format(b.previous),
                        MoneyValidation.format(b.current.subtract(b.previous)),
                        ReportAnalyticsMath.computeGrowthPercent(b.current, b.previous)
                ))
                .toList();

        return new PersonalMomComparisonResponse(
                currentMonth.toString(),
                previousMonth.toString(),
                effectiveCurrency,
                MoneyValidation.format(currentIncome),
                MoneyValidation.format(previousIncome),
                MoneyValidation.format(incomeDelta),
                ReportAnalyticsMath.computeGrowthPercent(currentIncome, previousIncome),
                MoneyValidation.format(currentExpense),
                MoneyValidation.format(previousExpense),
                MoneyValidation.format(expenseDelta),
                ReportAnalyticsMath.computeGrowthPercent(currentExpense, previousExpense),
                MoneyValidation.format(currentNet),
                MoneyValidation.format(previousNet),
                MoneyValidation.format(netDelta),
                categoryComparisons
        );
    }

    @Override
    @Transactional(readOnly = true)
    public GroupExpenseSummaryReportResponse getGroupExpenseSummary(
            SessionPrincipal principal,
            UUID groupId,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        User user = access.requireActiveUser(principal);
        ExpenseGroup group = access.requireGroup(groupId);
        access.requireActiveMember(groupId, user.getId());
        ReportAnalyticsMath.validateDateRange(fromDate, toDate, false);

        CurrencyCode currency = group.getCurrencyCode();
        List<GroupMember> groupMembers = members.findByGroupIdOrderByMemberOrderAsc(groupId);
        Map<UUID, MemberReportBucket> memberBuckets = new LinkedHashMap<>();
        for (GroupMember m : groupMembers) {
            memberBuckets.put(m.getId(), new MemberReportBucket(m));
        }

        List<GroupExpense> expenses = groupExpenses.findByGroupIdForReport(groupId, fromDate, toDate);
        BigDecimal totalExpenses = BigDecimal.ZERO;
        BigDecimal membersFundedTotal = BigDecimal.ZERO;
        BigDecimal groupFundTotal = BigDecimal.ZERO;
        Map<UUID, CategoryBucket> categoryBuckets = new HashMap<>();

        for (GroupExpense expense : expenses) {
            totalExpenses = totalExpenses.add(expense.getAmount());
            if (expense.getFundingSource() == FundingSource.MEMBERS) {
                membersFundedTotal = membersFundedTotal.add(expense.getAmount());
                if (expense.getPaidByMember() != null) {
                    MemberReportBucket payerBucket = memberBuckets.get(expense.getPaidByMember().getId());
                    if (payerBucket != null) {
                        payerBucket.paidOutOfPocket = payerBucket.paidOutOfPocket.add(expense.getAmount());
                    }
                }
            } else {
                groupFundTotal = groupFundTotal.add(expense.getAmount());
            }
            categoryBuckets.computeIfAbsent(
                    expense.getCategory().getId(), ignored -> new CategoryBucket(expense.getCategory()))
                    .add(expense.getAmount());
        }

        if (!expenses.isEmpty()) {
            List<UUID> expenseIds = expenses.stream().map(GroupExpense::getId).toList();
            List<GroupExpenseSplit> expenseSplits = splits.findByExpenseIdInOrdered(expenseIds);
            for (GroupExpenseSplit split : expenseSplits) {
                MemberReportBucket bucket = memberBuckets.get(split.getMember().getId());
                if (bucket != null) {
                    bucket.totalShare = bucket.totalShare.add(split.getAmount());
                }
            }
        }

        BigDecimal totalContributions = BigDecimal.ZERO;
        BigDecimal totalRefunds = BigDecimal.ZERO;
        BigDecimal currentFundBalance = BigDecimal.ZERO;
        GroupWallet wallet = groupWallets.findByGroupId(groupId).orElse(null);
        if (wallet != null) {
            currentFundBalance = groupFundEntries.computeBalanceByWalletId(wallet.getId());
            for (GroupFundEntry entry : groupFundEntries.findByGroupWalletIdOrdered(wallet.getId())) {
                if (!withinOptionalRange(entry.getEntryDate(), fromDate, toDate)) {
                    continue;
                }
                if (entry.getType() == GroupFundEntryType.CONTRIBUTION) {
                    totalContributions = totalContributions.add(entry.getAmount());
                    if (entry.getMember() != null && memberBuckets.containsKey(entry.getMember().getId())) {
                        MemberReportBucket mb = memberBuckets.get(entry.getMember().getId());
                        mb.fundContributed = mb.fundContributed.add(entry.getAmount());
                    }
                } else if (entry.getType() == GroupFundEntryType.REFUND) {
                    totalRefunds = totalRefunds.add(entry.getAmount());
                    if (entry.getMember() != null && memberBuckets.containsKey(entry.getMember().getId())) {
                        MemberReportBucket mb = memberBuckets.get(entry.getMember().getId());
                        mb.fundRefunded = mb.fundRefunded.add(entry.getAmount());
                    }
                }
            }
        }

        BigDecimal totalSettlementsRecorded = BigDecimal.ZERO;
        long settlementCount = 0;
        for (Settlement s : settlements.findByGroupIdOrdered(groupId)) {
            if (!withinOptionalRange(s.getSettlementDate(), fromDate, toDate)) {
                continue;
            }
            totalSettlementsRecorded = totalSettlementsRecorded.add(s.getAmount());
            settlementCount++;
            MemberReportBucket payer = memberBuckets.get(s.getPayerMember().getId());
            if (payer != null) {
                payer.settlementsPaid = payer.settlementsPaid.add(s.getAmount());
            }
            MemberReportBucket receiver = memberBuckets.get(s.getReceiverMember().getId());
            if (receiver != null) {
                receiver.settlementsReceived = receiver.settlementsReceived.add(s.getAmount());
            }
        }

        Map<UUID, Long> netMinor = access.computeNetBalancesMinor(groupId, currency, groupMembers);
        List<CategoryBreakdownItem> categoryBreakdown = toBreakdownList(categoryBuckets, totalExpenses);
        List<GroupMemberReportItem> memberItems = memberBuckets.values().stream()
                .map(b -> {
                    BigDecimal net = MoneyValidation.fromMinorUnits(
                            netMinor.getOrDefault(b.member.getId(), 0L), currency);
                    return new GroupMemberReportItem(
                            b.member.getId(),
                            b.member.getDisplayName(),
                            b.member.getStatus(),
                            b.member.isGuest(),
                            MoneyValidation.format(b.paidOutOfPocket),
                            MoneyValidation.format(b.totalShare),
                            MoneyValidation.format(b.fundContributed),
                            MoneyValidation.format(b.fundRefunded),
                            MoneyValidation.format(b.settlementsPaid),
                            MoneyValidation.format(b.settlementsReceived),
                            MoneyValidation.format(net)
                    );
                })
                .toList();

        return new GroupExpenseSummaryReportResponse(
                group.getId(),
                group.getName(),
                currency,
                fromDate,
                toDate,
                MoneyValidation.format(totalExpenses),
                MoneyValidation.format(membersFundedTotal),
                MoneyValidation.format(groupFundTotal),
                expenses.size(),
                MoneyValidation.format(totalContributions),
                MoneyValidation.format(totalRefunds),
                MoneyValidation.format(currentFundBalance),
                MoneyValidation.format(totalSettlementsRecorded),
                settlementCount,
                categoryBreakdown,
                memberItems
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ExportedReportFile exportPersonalCashflow(
            SessionPrincipal principal,
            LocalDate fromDate,
            LocalDate toDate,
            CurrencyCode currencyCode,
            ReportExportFormat format
    ) {
        PersonalCashflowReportResponse report = getPersonalCashflow(principal, fromDate, toDate, currencyCode);
        return ReportExportSupport.exportPersonalCashflow(report, format);
    }

    @Override
    @Transactional(readOnly = true)
    public ExportedReportFile exportGroupExpenseSummary(
            SessionPrincipal principal,
            UUID groupId,
            LocalDate fromDate,
            LocalDate toDate,
            ReportExportFormat format
    ) {
        GroupExpenseSummaryReportResponse report = getGroupExpenseSummary(principal, groupId, fromDate, toDate);
        return ReportExportSupport.exportGroupSummary(report, format);
    }

    private CurrencyCashflowReport buildCurrencyCashflow(CurrencyCode currency, List<PersonalTransaction> rows) {
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpense = BigDecimal.ZERO;
        Map<UUID, CategoryBucket> expenseBuckets = new HashMap<>();
        Map<UUID, CategoryBucket> incomeBuckets = new HashMap<>();
        Map<LocalDate, DailyBucket> dailyBuckets = new TreeMap<>();

        for (PersonalTransaction tx : rows) {
            DailyBucket day = dailyBuckets.computeIfAbsent(tx.getTransactionDate(), ignored -> new DailyBucket());
            if (tx.getType() == TransactionType.INCOME) {
                totalIncome = totalIncome.add(tx.getAmount());
                day.income = day.income.add(tx.getAmount());
                incomeBuckets.computeIfAbsent(
                        tx.getCategory().getId(), ignored -> new CategoryBucket(tx.getCategory()))
                        .add(tx.getAmount());
            } else {
                totalExpense = totalExpense.add(tx.getAmount());
                day.expense = day.expense.add(tx.getAmount());
                expenseBuckets.computeIfAbsent(
                        tx.getCategory().getId(), ignored -> new CategoryBucket(tx.getCategory()))
                        .add(tx.getAmount());
            }
        }

        List<DailyCashflowPoint> dailySeries = dailyBuckets.entrySet().stream()
                .map(e -> {
                    DailyBucket d = e.getValue();
                    return new DailyCashflowPoint(
                            e.getKey(),
                            MoneyValidation.format(d.income),
                            MoneyValidation.format(d.expense),
                            MoneyValidation.format(d.income.subtract(d.expense))
                    );
                })
                .toList();

        return new CurrencyCashflowReport(
                currency,
                MoneyValidation.format(totalIncome),
                MoneyValidation.format(totalExpense),
                MoneyValidation.format(totalIncome.subtract(totalExpense)),
                rows.size(),
                toBreakdownList(expenseBuckets, totalExpense),
                toBreakdownList(incomeBuckets, totalIncome),
                dailySeries
        );
    }

    private static List<CategoryBreakdownItem> toBreakdownList(
            Map<UUID, CategoryBucket> buckets,
            BigDecimal grandTotal
    ) {
        return buckets.values().stream()
                .sorted(Comparator
                        .comparing((CategoryBucket b) -> b.total, Comparator.reverseOrder())
                        .thenComparing(b -> b.category.getName()))
                .map(b -> new CategoryBreakdownItem(
                        b.category.getId(),
                        b.category.getName(),
                        b.category.getColorKey(),
                        b.category.getIconKey(),
                        MoneyValidation.format(b.total),
                        ReportAnalyticsMath.computeSharePercent(b.total, grandTotal),
                        b.count
                ))
                .toList();
    }

    private static boolean withinOptionalRange(LocalDate date, LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && date.isBefore(fromDate)) {
            return false;
        }
        return toDate == null || !date.isAfter(toDate);
    }
}
