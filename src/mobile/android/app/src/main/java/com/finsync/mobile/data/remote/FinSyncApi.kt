package com.finsync.mobile.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Streaming

interface FinSyncApi {
    @POST("v1/auth/register")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("v1/auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @GET("v1/overview")
    suspend fun overview(
        @Query("periodStart") periodStart: String? = null,
        @Query("periodEnd") periodEnd: String? = null,
    ): OverviewDto

    @GET("v1/wallets")
    suspend fun wallets(
        @Query("includeArchived") includeArchived: Boolean = false,
    ): WalletListDto

    @POST("v1/wallets")
    suspend fun createWallet(@Body request: WalletCreateDto): WalletDto

    @PATCH("v1/wallets/{walletId}")
    suspend fun updateWallet(
        @Path("walletId") walletId: String,
        @Body request: WalletUpdateDto,
    ): WalletDto

    @POST("v1/wallets/{walletId}/archive")
    suspend fun archiveWallet(@Path("walletId") walletId: String): WalletDto

    @POST("v1/wallets/{walletId}/restore")
    suspend fun restoreWallet(@Path("walletId") walletId: String): WalletDto

    @POST("v1/transfers/preview")
    suspend fun previewTransfer(@Body request: TransferInputDto): TransferPreviewDto

    @POST("v1/transfers")
    suspend fun createTransfer(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: TransferConfirmationDto,
    ): TransferDto

    @GET("v1/transfers")
    suspend fun transfers(
        @Query("walletId") walletId: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): TransferPageDto

    @GET("v1/categories")
    suspend fun categories(@Query("type") type: String? = null): CategoryListDto

    @GET("v1/transactions")
    suspend fun transactions(
        @Query("q") query: String? = null,
        @Query("type") type: String? = null,
        @Query("walletId") walletId: String? = null,
        @Query("categoryId") categoryId: String? = null,
        @Query("dateFrom") dateFrom: String? = null,
        @Query("dateTo") dateTo: String? = null,
        @Query("amountFrom") amountFrom: String? = null,
        @Query("amountTo") amountTo: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): TransactionPageDto

    @POST("v1/transactions")
    suspend fun createTransaction(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: TransactionCreateDto,
    ): TransactionDto

    @GET("v1/transactions/{transactionId}")
    suspend fun transaction(@Path("transactionId") transactionId: String): TransactionDto

    @PATCH("v1/transactions/{transactionId}")
    suspend fun updateTransaction(
        @Path("transactionId") transactionId: String,
        @Body request: TransactionUpdateDto,
    ): TransactionDto

    @DELETE("v1/transactions/{transactionId}")
    suspend fun deleteTransaction(@Path("transactionId") transactionId: String): UndoReceiptDto

    @POST("v1/transactions/{transactionId}/restore")
    suspend fun restoreTransaction(@Path("transactionId") transactionId: String): TransactionDto

    @Multipart
    @POST("v1/transactions/{transactionId}/attachments")
    suspend fun uploadTransactionAttachment(
        @Path("transactionId") transactionId: String,
        @Part file: okhttp3.MultipartBody.Part,
    ): TransactionAttachmentDto

    @Streaming
    @GET("v1/transactions/{transactionId}/attachments/{attachmentId}")
    suspend fun downloadTransactionAttachment(
        @Path("transactionId") transactionId: String,
        @Path("attachmentId") attachmentId: String,
        @Header("X-Receipt-Access-Token") accessToken: String,
    ): okhttp3.ResponseBody

    // Budget endpoints
    @GET("v1/budgets")
    suspend fun getBudgets(@Query("currency") currency: String): BudgetListDto

    @POST("v1/budgets")
    suspend fun createBudget(@Body request: BudgetCreateDto): BudgetDto

    @PATCH("v1/budgets/{budgetId}")
    suspend fun updateBudget(
        @Path("budgetId") budgetId: Long,
        @Body request: BudgetUpdateDto,
    ): BudgetDto

    @DELETE("v1/budgets/{budgetId}")
    suspend fun deleteBudget(@Path("budgetId") budgetId: Long)

    @GET("v1/budgets/{budgetId}/transactions")
    suspend fun getBudgetTransactions(@Path("budgetId") budgetId: Long): TransactionPageDto

    // Report endpoints
    @GET("v1/reports/categories")
    suspend fun getCategoryReport(
        @Query("currency") currency: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("categoryId") categoryId: Long? = null,
    ): CategoryReportDto

    @GET("v1/reports/compare")
    suspend fun getCompareReport(
        @Query("currency") currency: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): CompareReportDto

    @GET("v1/reports/trend")
    suspend fun getTrendReport(
        @Query("currency") currency: String,
        @Query("from") from: String,
        @Query("to") to: String,
    ): TrendReportDto

    @GET("v1/reports/drilldown")
    suspend fun getDrillDown(
        @Query("currency") currency: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("categoryId") categoryId: Long? = null,
    ): TransactionPageDto

    // Group & Invitation endpoints
    @GET("v1/groups")
    suspend fun getGroups(): GroupListDto

    @POST("v1/groups")
    suspend fun createGroup(@Body request: GroupCreateDto): GroupDto

    @GET("v1/groups/{groupId}")
    suspend fun getGroup(@Path("groupId") groupId: String): GroupDto

    @POST("v1/groups/{groupId}/archive")
    suspend fun archiveGroup(@Path("groupId") groupId: String): GroupDto

    @POST("v1/groups/{groupId}/restore")
    suspend fun restoreGroup(@Path("groupId") groupId: String): GroupDto

    @POST("v1/groups/{groupId}/members")
    suspend fun addGroupMember(
        @Path("groupId") groupId: String,
        @Body request: AddMemberDto,
    ): GroupMemberDto

    @PATCH("v1/groups/{groupId}/members/{memberId}")
    suspend fun updateGroupMember(
        @Path("groupId") groupId: String,
        @Path("memberId") memberId: String,
        @Body request: UpdateMemberDto,
    ): GroupMemberDto

    @POST("v1/groups/{groupId}/members/{memberId}/leave")
    suspend fun leaveGroup(
        @Path("groupId") groupId: String,
        @Path("memberId") memberId: String,
    ): GroupMemberDto

    @POST("v1/groups/{groupId}/members/{memberId}/remove")
    suspend fun removeGroupMember(
        @Path("groupId") groupId: String,
        @Path("memberId") memberId: String,
    ): GroupMemberDto

    @GET("v1/groups/{groupId}/invitations")
    suspend fun getGroupInvitations(@Path("groupId") groupId: String): InvitationListDto

    @POST("v1/groups/{groupId}/invitations")
    suspend fun createGroupInvitation(
        @Path("groupId") groupId: String,
        @Body request: InvitationCreateDto,
    ): InvitationDto

    @POST("v1/groups/{groupId}/invitations/{invitationId}/revoke")
    suspend fun revokeGroupInvitation(
        @Path("groupId") groupId: String,
        @Path("invitationId") invitationId: String,
    )

    @POST("v1/invitations/accept")
    suspend fun acceptGroupInvitation(@Body request: InvitationAcceptDto): GroupMemberDto

    // Group Expense endpoints
    @POST("v1/groups/{groupId}/expenses/preview")
    suspend fun previewGroupExpense(
        @Path("groupId") groupId: String,
        @Body request: GroupExpenseInputDto,
    ): GroupExpensePreviewDto

    @GET("v1/groups/{groupId}/expenses")
    suspend fun getGroupExpenses(
        @Path("groupId") groupId: String,
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): GroupExpensePageDto

    @POST("v1/groups/{groupId}/expenses")
    suspend fun createGroupExpense(
        @Path("groupId") groupId: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: GroupExpenseInputDto,
    ): GroupExpenseDto

    @GET("v1/groups/{groupId}/balances")
    suspend fun getGroupBalances(@Path("groupId") groupId: String): GroupBalancesDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/groups/{groupId}/settlements")
    suspend fun createSettlement(
        @Path("groupId") groupId: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: SettlementCreateDto,
    ): SettlementDto = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/groups/{groupId}/settlements")
    suspend fun getSettlements(
        @Path("groupId") groupId: String,
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): SettlementPageDto
        = throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/groups/{groupId}/fund-entries")
    suspend fun createFundEntry(
        @Path("groupId") groupId: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: FundEntryCreateDto,
    ): FundEntryDto = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/groups/{groupId}/fund-entries")
    suspend fun getFundEntries(
        @Path("groupId") groupId: String,
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): FundEntryPageDto
        = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/goals")
    suspend fun getGoals(): GoalListDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/goals")
    suspend fun createGoal(@Body request: GoalCreateDto): SavingsGoalDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @PATCH("v1/goals/{goalId}")
    suspend fun updateGoal(@Path("goalId") goalId: String,
                           @Body request: GoalUpdateDto): SavingsGoalDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/goals/{goalId}/archive")
    suspend fun archiveGoal(@Path("goalId") goalId: String): SavingsGoalDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/goals/{goalId}/allocate")
    suspend fun allocateGoal(@Path("goalId") goalId: String,
                             @Header("Idempotency-Key") key: String,
                             @Body request: ContributionDto): com.finsync.mobile.data.remote.ContributionDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/goals/{goalId}/release")
    suspend fun releaseGoal(@Path("goalId") goalId: String,
                            @Header("Idempotency-Key") key: String,
                            @Body request: ContributionDto): com.finsync.mobile.data.remote.ContributionDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/analysis/current")
    suspend fun getCurrentAnalysis(@Query("month") month: String? = null): AnalysisDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/analysis")
    suspend fun getAnalysisHistory(
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): AnalysisPageDto = throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/analysis/generate")
    suspend fun generateAnalysis(@Body request: AnalysisGenerateDto): AnalysisDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/analysis/{analysisId}/applications")
    suspend fun applyAnalysisSuggestions(
        @Path("analysisId") analysisId: String,
        @Header("Idempotency-Key") key: String,
        @Body request: AnalysisApplicationDto,
    ): AnalysisApplicationResultDto = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/notifications")
    suspend fun getNotifications(
        @Query("cursor") cursor: String? = null,
        @Query("pageSize") pageSize: Int = 25,
    ): NotificationPageDto = throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/notifications/{notificationId}/read")
    suspend fun markNotificationRead(
        @Path("notificationId") notificationId: String,
    ): Unit = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/notifications/{notificationId}/destination")
    suspend fun getNotificationDestination(
        @Path("notificationId") notificationId: String,
    ): NotificationDestinationDto = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/users/me")
    suspend fun getMyProfile(): UserProfileDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @retrofit2.http.PUT("v1/users/me")
    suspend fun updateMyProfile(@Body request: UpdateProfileRequestDto): UserProfileDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @Multipart
    @POST("v1/users/me/avatar")
    suspend fun uploadMyAvatar(@Part file: okhttp3.MultipartBody.Part): UserProfileDto =
        throw UnsupportedOperationException("Not implemented by fake API")

    @Streaming
    @GET("v1/users/me/avatar")
    suspend fun downloadMyAvatar(): okhttp3.ResponseBody =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/users/me/change-password")
    suspend fun changeMyPassword(@Body request: ChangePasswordRequestDto): Unit =
        throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/groups/{groupId}/balances/remind")
    suspend fun sendGroupDebtReminder(
        @Path("groupId") groupId: String,
        @Body request: DebtReminderRequestDto,
    ): DebtReminderResultDto = throw UnsupportedOperationException("Not implemented by fake API")

    @GET("v1/group-reminders/notifications/{notificationId}")
    suspend fun getGroupNotificationDestination(
        @Path("notificationId") notificationId: String,
    ): GroupNotificationDestinationDto = throw UnsupportedOperationException("Not implemented by fake API")

    @POST("v1/notifications/parse-bank-alert")
    suspend fun parseBankAlert(@Body request: BankAlertParseRequestDto): BankAlertParseResponseDto =
        throw UnsupportedOperationException("Not implemented by fake API")
}
