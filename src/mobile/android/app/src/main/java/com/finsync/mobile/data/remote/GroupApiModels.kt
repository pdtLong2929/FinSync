package com.finsync.mobile.data.remote

data class GroupCreateDto(
    val name: String,
    val currency: String,
    val description: String? = null,
)

data class AddMemberDto(
    val displayName: String,
)

data class UpdateMemberDto(
    val displayName: String? = null,
    val role: String? = null,
)

data class InvitationCreateDto(
    val targetMemberId: Long? = null,
    val maxUses: Int = 1,
    val expiresAt: String? = null,
)

data class InvitationAcceptDto(
    val token: String,
)

data class GroupMemberDto(
    val id: String,
    val userId: String?,
    val displayName: String,
    val role: String,
    val status: String,
    val isGuest: Boolean,
    val memberOrder: Int,
)

data class GroupWalletDto(
    val id: String,
    val name: String,
    val currency: String,
    val balance: String,
)

data class GroupDto(
    val id: String,
    val name: String,
    val description: String?,
    val currency: String,
    val archived: Boolean,
    val currentUserRole: String,
    val sharedWallet: GroupWalletDto,
    val members: List<GroupMemberDto> = emptyList(),
)

data class GroupListDto(
    val items: List<GroupDto> = emptyList(),
)

data class InvitationDto(
    val id: String,
    val groupId: String,
    val targetMemberId: String?,
    val token: String?,
    val expiresAt: String,
    val maxUses: Int,
    val useCount: Int,
    val revoked: Boolean,
)

data class InvitationListDto(
    val items: List<InvitationDto> = emptyList(),
)

data class SplitInputDto(
    val memberId: Long,
    val inputValue: String? = null,
    val splitOrder: Int,
)

data class GroupExpenseInputDto(
    val categoryId: Long,
    val title: String,
    val note: String? = null,
    val amount: MoneyDto,
    val expenseDate: String,
    val fundingSource: String,
    val paidByMemberId: Long? = null,
    val splitMode: String,
    val splits: List<SplitInputDto>,
)

data class SplitAllocationDto(
    val memberId: String,
    val displayName: String,
    val amount: MoneyDto,
    val inputValue: String? = null,
    val splitOrder: Int,
)

data class GroupExpensePreviewDto(
    val total: MoneyDto,
    val fundingSource: String,
    val paidByMemberId: String? = null,
    val splitMode: String,
    val allocations: List<SplitAllocationDto> = emptyList(),
)

data class GroupExpenseDto(
    val id: String,
    val groupId: String,
    val categoryId: String,
    val categoryName: String,
    val title: String,
    val note: String?,
    val amount: MoneyDto,
    val expenseDate: String,
    val fundingSource: String,
    val paidByMemberId: String?,
    val paidByDisplayName: String?,
    val splitMode: String,
    val splits: List<SplitAllocationDto> = emptyList(),
)

data class GroupExpensePageDto(
    val items: List<GroupExpenseDto> = emptyList(),
    val page: PageInfoDto,
)

data class MemberBalanceDto(
    val memberId: String,
    val displayName: String,
    val netBalance: MoneyDto,
)

data class DebtSuggestionDto(
    val payerMemberId: String,
    val receiverMemberId: String,
    val amount: MoneyDto,
)

data class GroupBalancesDto(
    val currency: String,
    val members: List<MemberBalanceDto> = emptyList(),
    val suggestions: List<DebtSuggestionDto> = emptyList(),
)

data class SettlementCreateDto(
    val payerMemberId: Long,
    val receiverMemberId: Long,
    val amount: MoneyDto,
    val settlementDate: String,
    val note: String? = null,
)

data class SettlementDto(
    val id: String,
    val payerMemberId: String,
    val payerDisplayName: String,
    val receiverMemberId: String,
    val receiverDisplayName: String,
    val amount: MoneyDto,
    val settlementDate: String,
    val note: String?,
    val status: String,
)

data class SettlementPageDto(
    val items: List<SettlementDto> = emptyList(),
    val page: PageInfoDto,
)

data class FundEntryCreateDto(
    val type: String,
    val memberId: Long,
    val amount: MoneyDto,
    val entryDate: String,
    val note: String? = null,
)

data class FundEntryDto(
    val id: String,
    val type: String,
    val memberId: String?,
    val memberDisplayName: String?,
    val amount: MoneyDto,
    val entryDate: String,
    val note: String?,
)

data class FundEntryPageDto(
    val items: List<FundEntryDto> = emptyList(),
    val page: PageInfoDto,
)
