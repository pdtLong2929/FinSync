package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.AddMemberDto
import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.DebtReminderRequestDto
import com.finsync.mobile.data.remote.DebtReminderResultDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.GroupCreateDto
import com.finsync.mobile.data.remote.GroupDto
import com.finsync.mobile.data.remote.GroupExpenseDto
import com.finsync.mobile.data.remote.GroupExpenseInputDto
import com.finsync.mobile.data.remote.GroupExpensePreviewDto
import com.finsync.mobile.data.remote.GroupBalancesDto
import com.finsync.mobile.data.remote.SettlementCreateDto
import com.finsync.mobile.data.remote.FundEntryCreateDto
import com.finsync.mobile.data.remote.GroupMemberDto
import com.finsync.mobile.data.remote.InvitationAcceptDto
import com.finsync.mobile.data.remote.InvitationCreateDto
import com.finsync.mobile.data.remote.InvitationDto
import com.finsync.mobile.data.remote.MoneyDto
import com.finsync.mobile.data.remote.SplitAllocationDto
import com.finsync.mobile.data.remote.SplitInputDto
import com.finsync.mobile.data.remote.UpdateMemberDto
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpense
import com.finsync.mobile.domain.model.GroupExpenseDraft
import com.finsync.mobile.domain.model.GroupExpensePreview
import com.finsync.mobile.domain.model.GroupInvitation
import com.finsync.mobile.domain.model.GroupMember
import com.finsync.mobile.domain.model.GroupWallet
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.SplitAllocation
import com.finsync.mobile.domain.model.GroupBalances
import com.finsync.mobile.domain.model.MemberBalance
import com.finsync.mobile.domain.model.DebtSuggestion
import com.finsync.mobile.domain.model.Settlement
import com.finsync.mobile.domain.model.FundEntry
import com.finsync.mobile.domain.model.GroupMovementSource
import com.finsync.mobile.domain.model.GroupMovementSourceType
import com.finsync.mobile.domain.model.TransactionType
import java.time.LocalDate

class GroupRepository(
    private val api: FinSyncApi = ApiClient.api,
) {
    suspend fun listGroups(): List<ExpenseGroup> =
        api.getGroups().items.map { it.toDomain() }

    suspend fun listGroupMovementSources(currentUserId: String): List<GroupMovementSource> {
        require(currentUserId.isNotBlank()) { "The signed-in user could not be identified." }
        return listGroups().flatMap { group ->
            val hasActiveMembership = group.members.any {
                it.userId == currentUserId && it.status.equals("ACTIVE", ignoreCase = true)
            }
            if (!hasActiveMembership) return@flatMap emptyList()

            val expenses = loadAllGroupExpenses(group.id)
            val settlements = loadAllSettlements(group.id)
            val fundEntries = loadAllFundEntries(group.id)
            mapEligibleGroupMovementSources(group, currentUserId, expenses, settlements, fundEntries)
        }.sortedWith(compareByDescending<GroupMovementSource> { it.transactionDate }.thenBy { it.title })
    }

    suspend fun createGroup(name: String, currency: String, description: String?): ExpenseGroup =
        api.createGroup(GroupCreateDto(name = name, currency = currency, description = description)).toDomain()

    suspend fun getGroup(groupId: String): ExpenseGroup =
        api.getGroup(groupId).toDomain()

    suspend fun archiveGroup(groupId: String): ExpenseGroup =
        api.archiveGroup(groupId).toDomain()

    suspend fun restoreGroup(groupId: String): ExpenseGroup =
        api.restoreGroup(groupId).toDomain()

    suspend fun addGuestMember(groupId: String, displayName: String): GroupMember =
        api.addGroupMember(groupId, AddMemberDto(displayName = displayName)).toDomain()

    suspend fun updateMember(groupId: String, memberId: String, displayName: String?, role: String?): GroupMember =
        api.updateGroupMember(groupId, memberId, UpdateMemberDto(displayName = displayName, role = role)).toDomain()

    suspend fun leaveGroup(groupId: String, memberId: String): GroupMember =
        api.leaveGroup(groupId, memberId).toDomain()

    suspend fun removeMember(groupId: String, memberId: String): GroupMember =
        api.removeGroupMember(groupId, memberId).toDomain()

    suspend fun listInvitations(groupId: String): List<GroupInvitation> =
        api.getGroupInvitations(groupId).items.map { it.toDomain() }

    suspend fun createInvitation(groupId: String, targetMemberId: Long? = null, maxUses: Int = 1): GroupInvitation =
        api.createGroupInvitation(groupId, InvitationCreateDto(targetMemberId = targetMemberId, maxUses = maxUses)).toDomain()

    suspend fun revokeInvitation(groupId: String, invitationId: String) =
        api.revokeGroupInvitation(groupId, invitationId)

    suspend fun acceptInvitation(token: String): GroupMember =
        api.acceptGroupInvitation(InvitationAcceptDto(token = token)).toDomain()

    suspend fun listGroupExpenses(groupId: String): List<GroupExpense> =
        api.getGroupExpenses(groupId).items.map { it.toDomain() }

    private suspend fun loadAllGroupExpenses(groupId: String): List<GroupExpense> {
        val expenses = mutableListOf<GroupExpense>()
        var cursor: String? = null
        do {
            val page = api.getGroupExpenses(groupId, cursor, SOURCE_PAGE_SIZE)
            expenses += page.items.map { it.toDomain() }
            cursor = page.page.nextCursor
            if (page.page.hasMore && cursor == null) {
                throw IllegalStateException("Group expense history returned an invalid cursor.")
            }
        } while (page.page.hasMore)
        return expenses
    }

    suspend fun previewGroupExpense(groupId: String, draft: GroupExpenseDraft): GroupExpensePreview =
        api.previewGroupExpense(groupId, draft.toDto()).toDomain()

    suspend fun createGroupExpense(
        groupId: String,
        idempotencyKey: String,
        draft: GroupExpenseDraft,
    ): GroupExpense = api.createGroupExpense(groupId, idempotencyKey, draft.toDto()).toDomain()

    suspend fun getGroupBalances(groupId: String): GroupBalances =
        api.getGroupBalances(groupId).toDomain()

    suspend fun sendDebtReminder(
        groupId: String,
        payerMemberId: Long,
        receiverMemberId: Long,
    ): DebtReminderResultDto = api.sendGroupDebtReminder(
        groupId,
        DebtReminderRequestDto(payerMemberId, receiverMemberId),
    )

    suspend fun createSettlement(groupId: String, idempotencyKey: String,
                                 payerMemberId: Long, receiverMemberId: Long,
                                 amount: String, currency: String, date: String, note: String?): Settlement =
        api.createSettlement(groupId, idempotencyKey, SettlementCreateDto(
            payerMemberId, receiverMemberId, MoneyDto(amount, currency), date, note
        )).let { s ->
            Settlement(s.id, s.payerMemberId, s.payerDisplayName,
                s.receiverMemberId, s.receiverDisplayName,
                Money(s.amount.amount, s.amount.currency), s.settlementDate, s.note, s.status)
        }

    suspend fun listSettlements(groupId: String): List<Settlement> =
        api.getSettlements(groupId).items.map { s ->
            Settlement(s.id, s.payerMemberId, s.payerDisplayName,
                s.receiverMemberId, s.receiverDisplayName,
                Money(s.amount.amount, s.amount.currency), s.settlementDate, s.note, s.status)
        }

    private suspend fun loadAllSettlements(groupId: String): List<Settlement> {
        val settlements = mutableListOf<Settlement>()
        var cursor: String? = null
        do {
            val page = api.getSettlements(groupId, cursor, SOURCE_PAGE_SIZE)
            settlements += page.items.map { s ->
                Settlement(
                    s.id, s.payerMemberId, s.payerDisplayName,
                    s.receiverMemberId, s.receiverDisplayName,
                    Money(s.amount.amount, s.amount.currency), s.settlementDate, s.note, s.status,
                )
            }
            cursor = page.page.nextCursor
            if (page.page.hasMore && cursor == null) {
                throw IllegalStateException("Settlement history returned an invalid cursor.")
            }
        } while (page.page.hasMore)
        return settlements
    }

    suspend fun createFundEntry(groupId: String, idempotencyKey: String,
                                type: String, memberId: Long, amount: String,
                                currency: String, date: String, note: String?): FundEntry =
        api.createFundEntry(groupId, idempotencyKey,
            FundEntryCreateDto(type, memberId, MoneyDto(amount, currency), date, note)).let { e ->
            FundEntry(e.id, e.type, e.memberId, e.memberDisplayName,
                Money(e.amount.amount, e.amount.currency), e.entryDate, e.note)
        }

    suspend fun listFundEntries(groupId: String): List<FundEntry> =
        api.getFundEntries(groupId).items.map { e ->
            FundEntry(e.id, e.type, e.memberId, e.memberDisplayName,
                Money(e.amount.amount, e.amount.currency), e.entryDate, e.note)
        }

    private suspend fun loadAllFundEntries(groupId: String): List<FundEntry> {
        val entries = mutableListOf<FundEntry>()
        var cursor: String? = null
        do {
            val page = api.getFundEntries(groupId, cursor, SOURCE_PAGE_SIZE)
            entries += page.items.map { e ->
                FundEntry(
                    e.id, e.type, e.memberId, e.memberDisplayName,
                    Money(e.amount.amount, e.amount.currency), e.entryDate, e.note,
                )
            }
            cursor = page.page.nextCursor
            if (page.page.hasMore && cursor == null) {
                throw IllegalStateException("Group fund history returned an invalid cursor.")
            }
        } while (page.page.hasMore)
        return entries
    }

    private companion object {
        const val SOURCE_PAGE_SIZE = 100
    }
}

internal fun mapEligibleGroupMovementSources(
    group: ExpenseGroup,
    currentUserId: String,
    expenses: List<GroupExpense>,
    settlements: List<Settlement>,
    fundEntries: List<FundEntry>,
): List<GroupMovementSource> {
    val member = group.members.firstOrNull {
        it.userId == currentUserId && it.status.equals("ACTIVE", ignoreCase = true)
    } ?: return emptyList()
    return buildList {
        expenses.forEach { expense ->
            if (expense.fundingSource == "MEMBERS" && expense.paidByMemberId == member.id) {
                add(
                    GroupMovementSource(
                        key = "expense:${expense.id}",
                        groupName = group.name,
                        title = expense.title,
                        note = expense.note,
                        type = TransactionType.EXPENSE,
                        amount = expense.amount,
                        transactionDate = LocalDate.parse(expense.expenseDate),
                        sourceType = GroupMovementSourceType.GROUP_EXPENSE,
                        sourceId = expense.id,
                    ),
                )
            }
        }
        settlements.forEach { settlement ->
            if (settlement.status.equals("CONFIRMED", ignoreCase = true)
                && (settlement.payerMemberId == member.id || settlement.receiverMemberId == member.id)) {
                val isPayer = settlement.payerMemberId == member.id
                add(
                    GroupMovementSource(
                        key = "settlement:${settlement.id}",
                        groupName = group.name,
                        title = settlement.note?.takeIf(String::isNotBlank)
                            ?: "${settlement.payerDisplayName} → ${settlement.receiverDisplayName}",
                        note = settlement.note,
                        type = if (isPayer) TransactionType.EXPENSE else TransactionType.INCOME,
                        amount = settlement.amount,
                        transactionDate = LocalDate.parse(settlement.settlementDate),
                        sourceType = GroupMovementSourceType.SETTLEMENT,
                        sourceId = settlement.id,
                    ),
                )
            }
        }
        fundEntries.forEach { entry ->
            val type = when {
                entry.memberId != member.id -> null
                entry.type == "CONTRIBUTION" -> TransactionType.EXPENSE
                entry.type == "REFUND" -> TransactionType.INCOME
                else -> null
            }
            if (type != null) {
                add(
                    GroupMovementSource(
                        key = "fund:${entry.id}",
                        groupName = group.name,
                        title = entry.note?.takeIf(String::isNotBlank)
                            ?: "${entry.type.lowercase().replaceFirstChar(Char::uppercase)} · " +
                                (entry.memberDisplayName ?: member.displayName),
                        note = entry.note,
                        type = type,
                        amount = entry.amount,
                        transactionDate = LocalDate.parse(entry.entryDate),
                        sourceType = GroupMovementSourceType.GROUP_FUND_ENTRY,
                        sourceId = entry.id,
                    ),
                )
            }
        }
    }
}

private fun GroupBalancesDto.toDomain() = GroupBalances(
    currency = currency,
    members = members.map { MemberBalance(it.memberId, it.displayName,
        Money(it.netBalance.amount, it.netBalance.currency)) },
    suggestions = suggestions.map { DebtSuggestion(it.payerMemberId, it.receiverMemberId,
        Money(it.amount.amount, it.amount.currency)) },
)

private fun GroupExpenseDraft.toDto() = GroupExpenseInputDto(
    categoryId = categoryId,
    title = title,
    note = note,
    amount = MoneyDto(amount = amount, currency = currency),
    expenseDate = expenseDate,
    fundingSource = fundingSource,
    paidByMemberId = paidByMemberId,
    splitMode = splitMode,
    splits = splits.map { SplitInputDto(it.memberId, it.inputValue, it.splitOrder) },
)

private fun SplitAllocationDto.toDomain() = SplitAllocation(
    memberId = memberId,
    displayName = displayName,
    amount = Money(amount.amount, amount.currency),
    inputValue = inputValue,
    splitOrder = splitOrder,
)

private fun GroupExpensePreviewDto.toDomain() = GroupExpensePreview(
    total = Money(total.amount, total.currency),
    fundingSource = fundingSource,
    paidByMemberId = paidByMemberId,
    splitMode = splitMode,
    allocations = allocations.map { it.toDomain() },
)

private fun GroupExpenseDto.toDomain() = GroupExpense(
    id = id,
    groupId = groupId,
    categoryId = categoryId,
    categoryName = categoryName,
    title = title,
    note = note,
    amount = Money(amount.amount, amount.currency),
    expenseDate = expenseDate,
    fundingSource = fundingSource,
    paidByMemberId = paidByMemberId,
    paidByDisplayName = paidByDisplayName,
    splitMode = splitMode,
    splits = splits.map { it.toDomain() },
)

private fun GroupDto.toDomain() = ExpenseGroup(
    id = id,
    name = name,
    description = description,
    currency = currency,
    archived = archived,
    currentUserRole = currentUserRole,
    sharedWallet = GroupWallet(
        id = sharedWallet.id,
        name = sharedWallet.name,
        currency = sharedWallet.currency,
        balance = sharedWallet.balance,
    ),
    members = members.map { it.toDomain() },
)

private fun GroupMemberDto.toDomain() = GroupMember(
    id = id,
    userId = userId,
    displayName = displayName,
    role = role,
    status = status,
    isGuest = isGuest,
    memberOrder = memberOrder,
)

private fun InvitationDto.toDomain() = GroupInvitation(
    id = id,
    groupId = groupId,
    targetMemberId = targetMemberId,
    token = token,
    expiresAt = expiresAt,
    maxUses = maxUses,
    useCount = useCount,
    revoked = revoked,
)
