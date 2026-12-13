package com.finsync.mobile.domain.model

data class GroupMember(
    val id: String,
    val userId: String?,
    val displayName: String,
    val role: String,
    val status: String,
    val isGuest: Boolean,
    val memberOrder: Int,
)

data class GroupWallet(
    val id: String,
    val name: String,
    val currency: String,
    val balance: String,
)

data class ExpenseGroup(
    val id: String,
    val name: String,
    val description: String?,
    val currency: String,
    val archived: Boolean,
    val currentUserRole: String,
    val sharedWallet: GroupWallet,
    val members: List<GroupMember>,
)

data class GroupInvitation(
    val id: String,
    val groupId: String,
    val targetMemberId: String?,
    val token: String?,
    val expiresAt: String,
    val maxUses: Int,
    val useCount: Int,
    val revoked: Boolean,
)

data class SplitInput(
    val memberId: Long,
    val inputValue: String? = null,
    val splitOrder: Int,
)

data class SplitAllocation(
    val memberId: String,
    val displayName: String,
    val amount: Money,
    val inputValue: String?,
    val splitOrder: Int,
)

data class GroupExpensePreview(
    val total: Money,
    val fundingSource: String,
    val paidByMemberId: String?,
    val splitMode: String,
    val allocations: List<SplitAllocation>,
)

data class GroupExpenseDraft(
    val categoryId: Long,
    val title: String,
    val note: String?,
    val amount: String,
    val currency: String,
    val expenseDate: String,
    val fundingSource: String,
    val paidByMemberId: Long?,
    val splitMode: String,
    val splits: List<SplitInput>,
)

data class GroupExpense(
    val id: String,
    val groupId: String,
    val categoryId: String,
    val categoryName: String,
    val title: String,
    val note: String?,
    val amount: Money,
    val expenseDate: String,
    val fundingSource: String,
    val paidByMemberId: String?,
    val paidByDisplayName: String?,
    val splitMode: String,
    val splits: List<SplitAllocation>,
)

data class MemberBalance(
    val memberId: String,
    val displayName: String,
    val netBalance: Money,
)

data class DebtSuggestion(
    val payerMemberId: String,
    val receiverMemberId: String,
    val amount: Money,
)

data class GroupBalances(
    val currency: String,
    val members: List<MemberBalance>,
    val suggestions: List<DebtSuggestion>,
)

data class Settlement(
    val id: String,
    val payerMemberId: String,
    val payerDisplayName: String,
    val receiverMemberId: String,
    val receiverDisplayName: String,
    val amount: Money,
    val settlementDate: String,
    val note: String?,
    val status: String,
)

data class FundEntry(
    val id: String,
    val type: String,
    val memberId: String?,
    val memberDisplayName: String?,
    val amount: Money,
    val entryDate: String,
    val note: String?,
)
