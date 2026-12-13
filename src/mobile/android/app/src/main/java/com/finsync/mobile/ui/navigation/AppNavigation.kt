package com.finsync.mobile.ui.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpenseDraft
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionAttachment
import com.finsync.mobile.domain.model.TransactionFilters
import com.finsync.mobile.domain.model.TransferDraft
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.data.remote.AnalysisSuggestionDto
import com.finsync.mobile.ui.analysis.AnalysisScreen
import com.finsync.mobile.ui.analysis.AnalysisUiState
import com.finsync.mobile.ui.analysis.SuggestionReviewScreen
import com.finsync.mobile.ui.budgets.BudgetScreen
import com.finsync.mobile.ui.budgets.BudgetUiState
import com.finsync.mobile.ui.groups.GroupDetailsScreen
import com.finsync.mobile.ui.groups.GroupExpenseEditorScreen
import com.finsync.mobile.ui.groups.GroupListScreen
import com.finsync.mobile.ui.groups.GroupUiState
import com.finsync.mobile.ui.groups.InvitationScreen
import com.finsync.mobile.ui.groups.GroupBalancesScreen
import com.finsync.mobile.ui.groups.SettlementScreen
import com.finsync.mobile.ui.goals.SavingsGoalsScreen
import com.finsync.mobile.ui.goals.GoalAllocationScreen
import com.finsync.mobile.ui.goals.SavingsGoalUiState
import com.finsync.mobile.ui.overview.OverviewScreen
import com.finsync.mobile.ui.overview.WalletOverviewUiState
import com.finsync.mobile.ui.notifications.NotificationInboxScreen
import com.finsync.mobile.ui.notifications.NotificationUiState
import com.finsync.mobile.ui.reports.ReportScreen
import com.finsync.mobile.ui.reports.ReportScreenState
import com.finsync.mobile.ui.transactions.TransactionDetailScreen
import com.finsync.mobile.ui.transactions.TransactionHistoryScreen
import com.finsync.mobile.ui.transactions.TransactionUiState
import com.finsync.mobile.ui.wallets.WalletListScreen
import com.finsync.mobile.ui.wallets.TransferScreen
import com.finsync.mobile.ui.wallets.TransferUiState
import java.math.BigDecimal
import java.time.LocalDate

@Composable
fun AppNavigation(
    state: WalletOverviewUiState,
    transactionState: TransactionUiState,
    onRefresh: () -> Unit,
    onAddWallet: () -> Unit,
    onEditWallet: (Wallet) -> Unit,
    onArchiveWallet: (Wallet) -> Unit,
    onRestoreWallet: (Wallet) -> Unit,
    onToggleArchived: () -> Unit,
    onToggleAmountPrivacy: () -> Unit,
    onSignOut: () -> Unit = {},
    onCreateTransaction: () -> Unit,
    onApplyTransactionFilters: (TransactionFilters) -> Unit,
    onClearTransactionFilters: () -> Unit,
    onLoadMoreTransactions: () -> Unit,
    onSelectTransaction: (Transaction) -> Unit,
    onLoadTransaction: (String) -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: () -> Unit,
    onUndoTransaction: () -> Unit,
    onReceiptSelected: (Uri?) -> Unit,
    onOpenReceipt: (TransactionAttachment) -> Unit,
    transferState: TransferUiState,
    onLoadTransfers: () -> Unit,
    onPreviewTransfer: (TransferDraft) -> Unit,
    onUpdateTransferDraft: (TransferDraft) -> Unit,
    onConfirmTransfer: () -> Unit,
    onCancelTransferReview: () -> Unit,
    onDismissTransferMessage: () -> Unit,
    budgetState: BudgetUiState = BudgetUiState(),
    budgetCurrency: String = "VND",
    onBudgetCurrencyChange: (String) -> Unit = {},
    onLoadBudgets: (String) -> Unit = {},
    onCreateBudget: (Long, String, String, LocalDate, BigDecimal) -> Unit = { _, _, _, _, _ -> },
    onUpdateBudgetLimit: (Long, BigDecimal, String) -> Unit = { _, _, _ -> },
    onDeleteBudget: (Long, String) -> Unit = { _, _ -> },
    onLoadBudgetDrillDown: (Long) -> Unit = {},
    onClearBudgetDrillDown: () -> Unit = {},
    reportState: ReportScreenState = ReportScreenState(),
    onLoadCategoryReport: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    onLoadCompareReport: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    onLoadTrendReport: (String, LocalDate, LocalDate) -> Unit = { _, _, _ -> },
    onLoadReportDrillDown: (Long, String, LocalDate, LocalDate) -> Unit = { _, _, _, _ -> },
    onClearReportDrillDown: () -> Unit = {},
    groupState: GroupUiState = GroupUiState(),
    onLoadGroups: () -> Unit = {},
    onCreateGroup: (String, String, String?) -> Unit = { _, _, _ -> },
    onLoadGroupDetails: (String) -> Unit = {},
    onAddGuestMember: (String, String) -> Unit = { _, _ -> },
    onCreateGroupInvitation: (String, Long?) -> Unit = { _, _ -> },
    onRevokeGroupInvitation: (String, String) -> Unit = { _, _ -> },
    onArchiveGroup: (String) -> Unit = {},
    onRestoreGroup: (String) -> Unit = {},
    onRemoveGroupMember: (String, String) -> Unit = { _, _ -> },
    onTransferGroupOwnership: (String, String) -> Unit = { _, _ -> },
    onAcceptInvitation: (String) -> Unit = {},
    onClearInvitationStatus: () -> Unit = {},
    onPreviewGroupExpense: (String, GroupExpenseDraft) -> Unit = { _, _ -> },
    onConfirmGroupExpense: (String, GroupExpenseDraft) -> Unit = { _, _ -> },
    onClearGroupExpenseEditor: () -> Unit = {},
    onLoadGroupBalances: (String) -> Unit = {},
    onOpenSettlement: (String, String, String) -> Unit = { _, _, _ -> },
    onConfirmSettlement: (String, Long, Long, String, String, String?) -> Unit = { _, _, _, _, _, _ -> },
    onCancelSettlement: () -> Unit = {},
    savingsGoalState: SavingsGoalUiState = SavingsGoalUiState(),
    onLoadGoals: () -> Unit = {},
    onCreateGoal: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onOpenGoalAllocation: (com.finsync.mobile.domain.model.SavingsGoal) -> Unit = {},
    onAllocateGoal: (Long, String, String) -> Unit = { _, _, _ -> },
    onReleaseGoal: (Long, String, String) -> Unit = { _, _, _ -> },
    onCloseGoalAllocation: () -> Unit = {},
    analysisState: AnalysisUiState = AnalysisUiState(),
    onLoadAnalysis: () -> Unit = {},
    onGenerateAnalysis: (String) -> Unit = {},
    onApplyAnalysisSuggestions: (List<AnalysisSuggestionDto>, Boolean) -> Unit = { _, _ -> },
    notificationState: NotificationUiState = NotificationUiState(),
    onLoadNotifications: () -> Unit = {},
    onLoadMoreNotifications: () -> Unit = {},
    onMarkNotificationRead: (String) -> Unit = {},
    onOpenNotification: (String) -> Unit = {},
    onClearNotificationDestination: () -> Unit = {},
    onOpenBudgetNotification: (Long, String) -> Unit = { _, _ -> },
    navController: NavHostController = rememberNavController(),
) {
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        onReceiptSelected(it)
    }
    val notificationDestination = notificationState.destination
    LaunchedEffect(notificationDestination) {
        when (notificationDestination?.kind) {
            "BUDGET" -> {
                val budgetId = notificationDestination.budgetId?.toLongOrNull()
                val currency = notificationDestination.currency
                if (budgetId != null && budgetId > 0 && currency != null && currency in setOf("VND", "USD")) {
                    onOpenBudgetNotification(budgetId, currency)
                    navController.navigate("budgets")
                }
                onClearNotificationDestination()
            }
            "NONE" -> onClearNotificationDestination()
        }
    }
    NavHost(navController = navController, startDestination = "overview") {
        composable("overview") {
            OverviewScreen(
                state = state,
                onRefresh = onRefresh,
                onAddWallet = onAddWallet,
                onEditWallet = onEditWallet,
                onArchiveWallet = onArchiveWallet,
                onRestoreWallet = onRestoreWallet,
                onToggleArchived = onToggleArchived,
                onToggleAmountPrivacy = onToggleAmountPrivacy,
                onSignOut = onSignOut,
                onViewAllWallets = { navController.navigate("wallets") },
                onViewTransactions = { navController.navigate("transactions") },
                onViewTransfers = { navController.navigate("transfers") },
                onViewBudgets = { navController.navigate("budgets") },
                onViewReports = { navController.navigate("reports") },
                onViewGroups = { navController.navigate("groups") },
                onViewGoals = { navController.navigate("goals") },
                onViewAnalysis = { navController.navigate("analysis") },
                onViewNotifications = { navController.navigate("notifications") },
            )
        }
        composable("notifications") {
            LaunchedEffect(Unit) { onLoadNotifications() }
            NotificationInboxScreen(
                state = notificationState,
                onLoad = onLoadNotifications,
                onLoadMore = onLoadMoreNotifications,
                onMarkRead = onMarkNotificationRead,
                onOpen = onOpenNotification,
                onBack = { navController.popBackStack() },
            )
        }
        composable("groups") {
            LaunchedEffect(Unit) { onLoadGroups() }
            GroupListScreen(
                state = groupState,
                onLoadGroups = onLoadGroups,
                onCreateGroup = onCreateGroup,
                onSelectGroup = { group -> navController.navigate("group/${group.id}") },
                onOpenJoinInvitation = {
                    onClearInvitationStatus()
                    navController.navigate("invitations/join")
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable("group/{groupId}") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId")
            LaunchedEffect(groupId) {
                if (groupId != null) {
                    onLoadGroupDetails(groupId)
                }
            }
            GroupDetailsScreen(
                group = groupState.selectedGroup,
                invitations = groupState.invitations,
                latestInvitationToken = groupState.latestInvitationToken,
                isLoading = groupState.isLoading,
                error = groupState.error,
                onAddGuestMember = { name -> if (groupId != null) onAddGuestMember(groupId, name) },
                onCreateInvitation = { targetId ->
                    if (groupId != null) onCreateGroupInvitation(groupId, targetId)
                },
                onRevokeInvitation = { invId ->
                    if (groupId != null) onRevokeGroupInvitation(groupId, invId)
                },
                onArchiveGroup = { if (groupId != null) onArchiveGroup(groupId) },
                onRestoreGroup = { if (groupId != null) onRestoreGroup(groupId) },
                onRemoveMember = { memberId ->
                    if (groupId != null) onRemoveGroupMember(groupId, memberId)
                },
                onTransferOwnership = { memberId ->
                    if (groupId != null) onTransferGroupOwnership(groupId, memberId)
                },
                onBack = { navController.popBackStack() },
                expenses = groupState.expenses,
                onAddExpense = {
                    if (groupId != null) {
                        onClearGroupExpenseEditor()
                        navController.navigate("group/$groupId/expense/new")
                    }
                },
                onOpenBalances = {
                    if (groupId != null) {
                        onLoadGroupBalances(groupId)
                        navController.navigate("group/$groupId/balances")
                    }
                },
            )
        }
        composable("group/{groupId}/balances") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId")
            LaunchedEffect(groupId) { if (groupId != null) onLoadGroupBalances(groupId) }
            GroupBalancesScreen(
                balances = groupState.balances,
                settlements = groupState.settlements,
                fundEntries = groupState.fundEntries,
                error = groupState.settlementError,
                onOpenSettlement = { payer, receiver, amount ->
                    onOpenSettlement(payer, receiver, amount)
                    if (groupId != null) navController.navigate("group/$groupId/settlement")
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable("group/{groupId}/settlement") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId")
            val draft = groupState.settlementDraft
            SettlementScreen(
                currency = groupState.balances?.currency ?: groupState.selectedGroup?.currency ?: "VND",
                payerMemberId = draft?.payerMemberId,
                receiverMemberId = draft?.receiverMemberId,
                initialAmount = draft?.amount ?: "",
                isSaving = groupState.isSaving,
                error = groupState.settlementError,
                onConfirm = { payer, receiver, amount, date, note ->
                    if (groupId != null) onConfirmSettlement(
                        groupId, payer, receiver, amount, date, note)
                },
                onCancel = {
                    onCancelSettlement()
                    navController.popBackStack()
                },
            )
        }
        composable("group/{groupId}/expense/new") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId")
            val group: ExpenseGroup? = groupState.selectedGroup
            LaunchedEffect(groupState.expenseSaved) {
                if (groupState.expenseSaved) {
                    onClearGroupExpenseEditor()
                    navController.popBackStack()
                }
            }
            if (group != null && groupId != null) {
                val expenseCategories = transactionState.history.categories.filter {
                    it.type.equals("EXPENSE", ignoreCase = true) && !it.archived
                }
                GroupExpenseEditorScreen(
                    group = group,
                    expenseCategories = expenseCategories,
                    preview = groupState.expensePreview,
                    isSaving = groupState.isSaving,
                    error = groupState.expenseError,
                    onPreview = { draft -> onPreviewGroupExpense(groupId, draft) },
                    onConfirm = { draft -> onConfirmGroupExpense(groupId, draft) },
                    onClearPreview = onClearGroupExpenseEditor,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        composable("invitations/join") {
            InvitationScreen(
                isBusy = groupState.isSaving,
                joinMessage = groupState.joinMessage,
                joinError = groupState.joinError,
                onAcceptInvitation = onAcceptInvitation,
                onBack = { navController.popBackStack() },
            )
        }
        composable("goals") {
            LaunchedEffect(Unit) { onLoadGoals() }
            SavingsGoalsScreen(
                goals = savingsGoalState.goals,
                isSaving = savingsGoalState.isSaving,
                error = savingsGoalState.error,
                onCreate = onCreateGoal,
                onOpenAllocation = { goal ->
                    onOpenGoalAllocation(goal)
                    navController.navigate("goal/allocation")
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable("goal/allocation") {
            GoalAllocationScreen(
                goal = savingsGoalState.selectedGoal,
                wallets = state.wallets,
                isSaving = savingsGoalState.isSaving,
                error = savingsGoalState.error,
                onAllocate = onAllocateGoal,
                onRelease = onReleaseGoal,
                onBack = {
                    onCloseGoalAllocation()
                    navController.popBackStack()
                },
            )
        }
        composable("analysis") {
            AnalysisScreen(
                state = analysisState,
                onLoad = onLoadAnalysis,
                onGenerate = onGenerateAnalysis,
                onReviewSuggestions = { navController.navigate("analysis/review") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("analysis/review") {
            SuggestionReviewScreen(
                analysis = analysisState.current,
                isSaving = analysisState.isSaving,
                error = analysisState.error,
                onApply = onApplyAnalysisSuggestions,
                onBack = { navController.popBackStack() },
            )
        }
        composable("budgets") {
            LaunchedEffect(budgetCurrency) { onLoadBudgets(budgetCurrency) }
            val expenseCategories = transactionState.history.categories.filter {
                it.type.equals("EXPENSE", ignoreCase = true) && !it.archived
            }
            BudgetScreen(
                state = budgetState,
                expenseCategories = expenseCategories,
                onLoadBudgets = { onLoadBudgets(budgetCurrency) },
                onCreateBudget = onCreateBudget,
                onUpdateLimit = { id, limit -> onUpdateBudgetLimit(id, limit, budgetCurrency) },
                onDeleteBudget = { id -> onDeleteBudget(id, budgetCurrency) },
                onDrillDown = onLoadBudgetDrillDown,
                onClearDrillDown = onClearBudgetDrillDown,
                defaultCurrency = budgetCurrency,
                onCurrencyChange = { newCurrency ->
                    onBudgetCurrencyChange(newCurrency)
                    onLoadBudgets(newCurrency)
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable("reports") {
            val today = LocalDate.now()
            val startOfMonth = today.withDayOfMonth(1)
            LaunchedEffect(Unit) { onLoadCategoryReport("VND", startOfMonth, today) }
            val expenseCategories = transactionState.history.categories.filter {
                it.type.equals("EXPENSE", ignoreCase = true)
            }
            ReportScreen(
                state = reportState,
                expenseCategories = expenseCategories,
                initialCurrency = "VND",
                initialFrom = startOfMonth,
                initialTo = today,
                onLoadCategoryReport = onLoadCategoryReport,
                onLoadCompareReport = onLoadCompareReport,
                onLoadTrendReport = onLoadTrendReport,
                onCategoryClick = onLoadReportDrillDown,
                onClearDrillDown = onClearReportDrillDown,
                onBack = { navController.popBackStack() },
            )
        }
        composable("transfers") {
            LaunchedEffect(Unit) { onLoadTransfers() }
            TransferScreen(
                state = transferState,
                onPreview = onPreviewTransfer,
                onConfirm = onConfirmTransfer,
                onCancelReview = onCancelTransferReview,
                onDismissMessage = onDismissTransferMessage,
                onBack = { navController.popBackStack() },
                onDraftChanged = onUpdateTransferDraft,
            )
        }
        composable("wallets") {
            WalletListScreen(
                state = state,
                onAddWallet = onAddWallet,
                onEditWallet = onEditWallet,
                onArchiveWallet = onArchiveWallet,
                onRestoreWallet = onRestoreWallet,
                onToggleArchived = onToggleArchived,
                onBack = { navController.popBackStack() },
            )
        }
        composable("transactions") {
            TransactionHistoryScreen(
                state = transactionState.history,
                onCreate = onCreateTransaction,
                onApplyFilters = onApplyTransactionFilters,
                onClearFilters = onClearTransactionFilters,
                onSelect = { transaction ->
                    onSelectTransaction(transaction)
                    navController.navigate("transaction/${transaction.id}")
                },
                onLoadMore = onLoadMoreTransactions,
            )
        }
        composable("transaction/{transactionId}") { backStackEntry ->
            val transactionId = backStackEntry.arguments?.getString("transactionId")
            LaunchedEffect(transactionId) {
                if (transactionId != null) {
                    onLoadTransaction(transactionId)
                }
            }
            TransactionDetailScreen(
                transaction = transactionState.selectedTransaction,
                isBusy = transactionState.isBusy || transactionState.isDetailLoading,
                error = transactionState.detailError,
                attachmentError = transactionState.attachmentError,
                undoExpiresAt = transactionState.undoExpiresAt,
                isDeleted = transactionState.isDeletedForUndo,
                receiptPreview = transactionState.receiptPreview,
                onEdit = {
                    transactionState.selectedTransaction?.let(onEditTransaction)
                },
                onDelete = onDeleteTransaction,
                onUndo = onUndoTransaction,
                onAttach = { receiptPicker.launch("image/*") },
                onOpenAttachment = onOpenReceipt,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
