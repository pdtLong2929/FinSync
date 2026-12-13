package com.finsync.mobile.ui.budgets

import com.finsync.mobile.data.remote.AuthResponseDto
import com.finsync.mobile.data.remote.BudgetCreateDto
import com.finsync.mobile.data.remote.BudgetDto
import com.finsync.mobile.data.remote.BudgetListDto
import com.finsync.mobile.data.remote.BudgetUpdateDto
import com.finsync.mobile.data.remote.CategoryListDto
import com.finsync.mobile.data.remote.CategoryReportDto
import com.finsync.mobile.data.remote.CategoryReportItemDto
import com.finsync.mobile.data.remote.CompareReportDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.AddMemberDto
import com.finsync.mobile.data.remote.GroupCreateDto
import com.finsync.mobile.data.remote.GroupDto
import com.finsync.mobile.data.remote.GroupExpenseDto
import com.finsync.mobile.data.remote.GroupExpenseInputDto
import com.finsync.mobile.data.remote.GroupExpensePageDto
import com.finsync.mobile.data.remote.GroupExpensePreviewDto
import com.finsync.mobile.data.remote.GroupListDto
import com.finsync.mobile.data.remote.GroupMemberDto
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
import com.finsync.mobile.data.repository.BudgetRepository
import com.finsync.mobile.data.repository.ReportRepository
import com.finsync.mobile.ui.reports.ReportViewModel
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BudgetReportViewModelTest {

    @Test
    fun budgetRepositoryPreservesPercentageAbove100() = runBlocking {
        val repo = BudgetRepository(FakeFinSyncApi())
        val items = repo.getBudgetsWithStatus("VND")

        assertEquals(1, items.size)
        assertEquals(125.0, items[0].percentage, 0.01)
        assertEquals(BigDecimal("1000"), items[0].limitAmount)
        assertEquals(BigDecimal("1250"), items[0].spentAmount)
    }

    @Test
    fun reportRepositoryMapsZeroBaselineAsNullGrowthAndViewModelRejectsInvalidDateRange() = runBlocking {
        val repo = ReportRepository(FakeFinSyncApi())
        val (current, previous, growth) = repo.getCompareReport(
            "VND",
            LocalDate.of(2026, 6, 1),
            LocalDate.of(2026, 6, 30),
        )
        assertEquals(BigDecimal("500"), current)
        assertEquals(BigDecimal.ZERO, previous)
        assertNull(growth)

        val vm = ReportViewModel(repo)
        vm.loadCategoryReport("VND", LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 1))
        assertEquals("Start date must be before end date", vm.state.value.dateRangeError)
    }

    private class FakeFinSyncApi : FinSyncApi {
        override suspend fun getBudgets(currency: String) = BudgetListDto(
            items = listOf(
                BudgetDto(
                    id = 1L,
                    categoryId = 5L,
                    categoryName = "Food",
                    currency = currency,
                    periodType = "MONTHLY",
                    periodStart = "2026-06-01",
                    periodEnd = "2026-06-30",
                    limitAmount = "1000",
                    spentAmount = "1250",
                    percentage = 125.0,
                ),
            ),
        )

        override suspend fun getCategoryReport(currency: String, from: String, to: String, categoryId: Long?) =
            CategoryReportDto(
                items = listOf(CategoryReportItemDto(5L, "Food", "500", currency)),
            )

        override suspend fun getCompareReport(currency: String, from: String, to: String) =
            CompareReportDto(current = "500", previous = "0", currency = currency, growthPercent = null)

        override suspend fun getTrendReport(currency: String, from: String, to: String) = TrendReportDto()
        override suspend fun getDrillDown(currency: String, from: String, to: String, categoryId: Long?) =
            TransactionPageDto(emptyList(), PageInfoDto(null, false))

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
        override suspend fun createBudget(request: BudgetCreateDto): BudgetDto = error("unused")
        override suspend fun updateBudget(budgetId: Long, request: BudgetUpdateDto): BudgetDto = error("unused")
        override suspend fun deleteBudget(budgetId: Long) = Unit
        override suspend fun getBudgetTransactions(budgetId: Long) =
            TransactionPageDto(emptyList(), PageInfoDto(null, false))
        override suspend fun getGroups(): GroupListDto = error("unused")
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
    }
}
