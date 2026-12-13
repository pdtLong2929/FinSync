package com.finsync.mobile.ui.groups

import com.finsync.mobile.data.remote.AddMemberDto
import com.finsync.mobile.data.remote.AuthResponseDto
import com.finsync.mobile.data.remote.BudgetCreateDto
import com.finsync.mobile.data.remote.BudgetDto
import com.finsync.mobile.data.remote.BudgetListDto
import com.finsync.mobile.data.remote.BudgetUpdateDto
import com.finsync.mobile.data.remote.CategoryListDto
import com.finsync.mobile.data.remote.CategoryReportDto
import com.finsync.mobile.data.remote.CompareReportDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.GroupCreateDto
import com.finsync.mobile.data.remote.GroupDto
import com.finsync.mobile.data.remote.GroupExpenseDto
import com.finsync.mobile.data.remote.GroupExpenseInputDto
import com.finsync.mobile.data.remote.GroupExpensePageDto
import com.finsync.mobile.data.remote.GroupExpensePreviewDto
import com.finsync.mobile.data.remote.GroupListDto
import com.finsync.mobile.data.remote.GroupMemberDto
import com.finsync.mobile.data.remote.GroupWalletDto
import com.finsync.mobile.data.remote.InvitationAcceptDto
import com.finsync.mobile.data.remote.InvitationCreateDto
import com.finsync.mobile.data.remote.InvitationDto
import com.finsync.mobile.data.remote.InvitationListDto
import com.finsync.mobile.data.remote.LoginRequestDto
import com.finsync.mobile.data.remote.OverviewDto
import com.finsync.mobile.data.remote.PageInfoDto
import com.finsync.mobile.data.remote.RegisterRequestDto
import com.finsync.mobile.data.remote.TransactionAttachmentDto
import com.finsync.mobile.data.remote.TransactionCreateDto
import com.finsync.mobile.data.remote.TransactionDto
import com.finsync.mobile.data.remote.TransactionPageDto
import com.finsync.mobile.data.remote.TransactionUpdateDto
import com.finsync.mobile.data.remote.TransferConfirmationDto
import com.finsync.mobile.data.remote.TransferDto
import com.finsync.mobile.data.remote.TransferInputDto
import com.finsync.mobile.data.remote.TransferPageDto
import com.finsync.mobile.data.remote.TransferPreviewDto
import com.finsync.mobile.data.remote.TrendReportDto
import com.finsync.mobile.data.remote.UndoReceiptDto
import com.finsync.mobile.data.remote.UpdateMemberDto
import com.finsync.mobile.data.remote.WalletCreateDto
import com.finsync.mobile.data.remote.WalletDto
import com.finsync.mobile.data.remote.WalletListDto
import com.finsync.mobile.data.remote.WalletUpdateDto
import com.finsync.mobile.data.repository.GroupRepository
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupViewModelTest {

    @Test
    fun repositoryMapsGroupWithOwnerAndZeroSharedWallet() = runBlocking {
        val repo = GroupRepository(FakeGroupApi())
        val groups = repo.listGroups()

        assertEquals(1, groups.size)
        assertEquals("OWNER", groups[0].currentUserRole)
        assertEquals("0", groups[0].sharedWallet.balance)
        assertTrue(groups[0].members.any { it.isGuest })
    }

    private class FakeGroupApi : FinSyncApi {
        override suspend fun getGroups() = GroupListDto(
            items = listOf(
                GroupDto(
                    id = "1",
                    name = "Trip",
                    description = null,
                    currency = "VND",
                    archived = false,
                    currentUserRole = "OWNER",
                    sharedWallet = GroupWalletDto("10", "Shared fund", "VND", "0"),
                    members = listOf(
                        GroupMemberDto("1", "1", "Alice", "OWNER", "ACTIVE", false, 0),
                        GroupMemberDto("2", null, "Guest", "MEMBER", "ACTIVE", true, 1),
                    ),
                ),
            ),
        )

        override suspend fun createGroup(request: GroupCreateDto): GroupDto = error("unused")
        override suspend fun getGroup(groupId: String): GroupDto = error("unused")
        override suspend fun archiveGroup(groupId: String): GroupDto = error("unused")
        override suspend fun restoreGroup(groupId: String): GroupDto = error("unused")
        override suspend fun addGroupMember(groupId: String, request: AddMemberDto): GroupMemberDto = error("unused")
        override suspend fun updateGroupMember(groupId: String, memberId: String, request: UpdateMemberDto): GroupMemberDto = error("unused")
        override suspend fun leaveGroup(groupId: String, memberId: String): GroupMemberDto = error("unused")
        override suspend fun removeGroupMember(groupId: String, memberId: String): GroupMemberDto = error("unused")
        override suspend fun getGroupInvitations(groupId: String): InvitationListDto = error("unused")
        override suspend fun createGroupInvitation(groupId: String, request: InvitationCreateDto): InvitationDto = error("unused")
        override suspend fun revokeGroupInvitation(groupId: String, invitationId: String) = Unit
        override suspend fun acceptGroupInvitation(request: InvitationAcceptDto): GroupMemberDto = error("unused")
        override suspend fun previewGroupExpense(groupId: String, request: GroupExpenseInputDto): GroupExpensePreviewDto = error("unused")
        override suspend fun getGroupExpenses(groupId: String, cursor: String?, pageSize: Int): GroupExpensePageDto = error("unused")
        override suspend fun createGroupExpense(groupId: String, idempotencyKey: String, request: GroupExpenseInputDto): GroupExpenseDto = error("unused")

        override suspend fun register(request: RegisterRequestDto): AuthResponseDto = error("unused")
        override suspend fun login(request: LoginRequestDto): AuthResponseDto = error("unused")
        override suspend fun overview(periodStart: String?, periodEnd: String?): OverviewDto = error("unused")
        override suspend fun wallets(includeArchived: Boolean): WalletListDto = error("unused")
        override suspend fun createWallet(request: WalletCreateDto): WalletDto = error("unused")
        override suspend fun updateWallet(walletId: String, request: WalletUpdateDto): WalletDto = error("unused")
        override suspend fun archiveWallet(walletId: String): WalletDto = error("unused")
        override suspend fun restoreWallet(walletId: String): WalletDto = error("unused")
        override suspend fun previewTransfer(request: TransferInputDto): TransferPreviewDto = error("unused")
        override suspend fun createTransfer(idempotencyKey: String, request: TransferConfirmationDto): TransferDto = error("unused")
        override suspend fun transfers(walletId: String?, cursor: String?, pageSize: Int): TransferPageDto = error("unused")
        override suspend fun categories(type: String?): CategoryListDto = error("unused")
        override suspend fun transactions(query: String?, type: String?, walletId: String?, categoryId: String?, dateFrom: String?, dateTo: String?, amountFrom: String?, amountTo: String?, cursor: String?, pageSize: Int): TransactionPageDto = error("unused")
        override suspend fun createTransaction(idempotencyKey: String, request: TransactionCreateDto): TransactionDto = error("unused")
        override suspend fun transaction(transactionId: String): TransactionDto = error("unused")
        override suspend fun updateTransaction(transactionId: String, request: TransactionUpdateDto): TransactionDto = error("unused")
        override suspend fun deleteTransaction(transactionId: String): UndoReceiptDto = error("unused")
        override suspend fun restoreTransaction(transactionId: String): TransactionDto = error("unused")
        override suspend fun uploadTransactionAttachment(transactionId: String, file: MultipartBody.Part): TransactionAttachmentDto = error("unused")
        override suspend fun downloadTransactionAttachment(transactionId: String, attachmentId: String, accessToken: String): ResponseBody = error("unused")
        override suspend fun getBudgets(currency: String): BudgetListDto = error("unused")
        override suspend fun createBudget(request: BudgetCreateDto): BudgetDto = error("unused")
        override suspend fun updateBudget(budgetId: Long, request: BudgetUpdateDto): BudgetDto = error("unused")
        override suspend fun deleteBudget(budgetId: Long) = Unit
        override suspend fun getBudgetTransactions(budgetId: Long) = TransactionPageDto(emptyList(), PageInfoDto(null, false))
        override suspend fun getCategoryReport(currency: String, from: String, to: String, categoryId: Long?): CategoryReportDto = error("unused")
        override suspend fun getCompareReport(currency: String, from: String, to: String): CompareReportDto = error("unused")
        override suspend fun getTrendReport(currency: String, from: String, to: String): TrendReportDto = error("unused")
        override suspend fun getDrillDown(currency: String, from: String, to: String, categoryId: Long?) = TransactionPageDto(emptyList(), PageInfoDto(null, false))
    }
}
