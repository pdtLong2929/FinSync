package com.finsync.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Surface
import com.finsync.mobile.ui.theme.FinSyncTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.ui.auth.AuthScreen
import com.finsync.mobile.ui.auth.AuthViewModel
import com.finsync.mobile.ui.analysis.AnalysisViewModel
import com.finsync.mobile.ui.budgets.BudgetViewModel
import com.finsync.mobile.ui.groups.GroupViewModel
import com.finsync.mobile.ui.goals.SavingsGoalViewModel
import com.finsync.mobile.ui.navigation.AppNavigation
import com.finsync.mobile.ui.notifications.NotificationViewModel
import com.finsync.mobile.ui.overview.WalletViewModel
import com.finsync.mobile.ui.profile.ProfileViewModel
import com.finsync.mobile.ui.reports.ReportViewModel
import com.finsync.mobile.ui.transactions.BankAlertViewModel
import com.finsync.mobile.ui.transactions.TransactionEditorScreen
import com.finsync.mobile.ui.transactions.TransactionViewModel
import com.finsync.mobile.ui.wallets.TransferViewModel
import com.finsync.mobile.ui.wallets.WalletEditorScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ApiClient.initialize(applicationContext)
        setContent {
            FinSyncTheme {
                FinSyncApp()
            }
        }
    }
}

@Composable
fun FinSyncApp() {
    val authViewModel: AuthViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()
    val walletViewModel: WalletViewModel = viewModel()
    val walletState by walletViewModel.uiState.collectAsState()
    val transactionViewModel: TransactionViewModel = viewModel()
    val transactionState by transactionViewModel.uiState.collectAsState()
    val transferViewModel: TransferViewModel = viewModel()
    val transferState by transferViewModel.uiState.collectAsState()
    val budgetViewModel: BudgetViewModel = viewModel()
    val budgetState by budgetViewModel.uiState.collectAsState()
    val reportViewModel: ReportViewModel = viewModel()
    val reportState by reportViewModel.state.collectAsState()
    val groupViewModel: GroupViewModel = viewModel()
    val groupState by groupViewModel.uiState.collectAsState()
    val savingsGoalViewModel: SavingsGoalViewModel = viewModel()
    val savingsGoalState by savingsGoalViewModel.state.collectAsState()
    val analysisViewModel: AnalysisViewModel = viewModel()
    val analysisState by analysisViewModel.state.collectAsState()
    val notificationViewModel: NotificationViewModel = viewModel()
    val notificationState by notificationViewModel.uiState.collectAsState()
    val profileViewModel: ProfileViewModel = viewModel()
    val profileState by profileViewModel.uiState.collectAsState()
    val bankAlertViewModel: BankAlertViewModel = viewModel()
    val bankAlertState by bankAlertViewModel.uiState.collectAsState()
    var budgetCurrency by rememberSaveable { mutableStateOf("VND") }
    val context = LocalContext.current

    LaunchedEffect(authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            walletViewModel.refresh()
            transactionViewModel.refresh()
            transferViewModel.refresh()
            profileViewModel.loadProfile()
        } else {
            walletViewModel.clearForSignOut()
            transactionViewModel.clearForSignOut()
            transferViewModel.clearForSignOut()
            budgetViewModel.clearForSignOut()
            reportViewModel.clearForSignOut()
            groupViewModel.clearForSignOut()
            savingsGoalViewModel.clearForSignOut()
            analysisViewModel.clearForSignOut()
            notificationViewModel.clearForSignOut()
            profileViewModel.clearForSignOut()
            bankAlertViewModel.clear()
        }
    }
    LaunchedEffect(authState.currentUserId) {
        transactionViewModel.updateCurrentUserId(authState.currentUserId)
    }
    LaunchedEffect(walletState.wallets) {
        transactionViewModel.updateWallets(walletState.wallets)
        transferViewModel.updateWallets(walletState.wallets)
    }
    LaunchedEffect(transactionState.walletRefreshKey) {
        if (transactionState.walletRefreshKey > 0) {
            walletViewModel.refresh()
        }
    }
    LaunchedEffect(transferState.walletRefreshKey) {
        if (transferState.walletRefreshKey > 0) {
            walletViewModel.refresh()
        }
    }
    LaunchedEffect(authViewModel) {
        ApiClient.sessionExpired.collect {
            authViewModel.signOut()
        }
    }
    Surface {
        if (authState.isAuthenticated) {
                AppNavigation(
                    state = walletState,
                    transactionState = transactionState,
                    onRefresh = walletViewModel::refresh,
                    onAddWallet = { walletViewModel.openEditor() },
                    onEditWallet = walletViewModel::openEditor,
                    onArchiveWallet = walletViewModel::archiveWallet,
                    onRestoreWallet = walletViewModel::restoreWallet,
                    onToggleArchived = walletViewModel::toggleArchived,
                    onToggleAmountPrivacy = walletViewModel::toggleAmountPrivacy,
                    onSignOut = authViewModel::signOut,
                    onCreateTransaction = { transactionViewModel.openEditor() },
                    onApplyTransactionFilters = transactionViewModel::applyFilters,
                    onClearTransactionFilters = transactionViewModel::clearFilters,
                    onLoadMoreTransactions = transactionViewModel::loadMore,
                    onSelectTransaction = transactionViewModel::loadTransaction,
                    onLoadTransaction = transactionViewModel::loadTransaction,
                    onEditTransaction = transactionViewModel::openEditor,
                    onDeleteTransaction = transactionViewModel::deleteSelectedTransaction,
                    onUndoTransaction = transactionViewModel::undoDelete,
                    onReceiptSelected = { uri ->
                        if (uri != null) {
                            transactionViewModel.uploadReceipt(context, uri)
                        }
                    },
                    onOpenReceipt = transactionViewModel::openReceipt,
                    transferState = transferState,
                    onLoadTransfers = transferViewModel::refresh,
                    onPreviewTransfer = transferViewModel::preview,
                    onUpdateTransferDraft = transferViewModel::updateDraft,
                    onConfirmTransfer = transferViewModel::confirm,
                    onCancelTransferReview = transferViewModel::cancelReview,
                    onDismissTransferMessage = transferViewModel::dismissMessage,
                    budgetState = budgetState,
                    budgetCurrency = budgetCurrency,
                    onBudgetCurrencyChange = { budgetCurrency = it },
                    onLoadBudgets = budgetViewModel::loadBudgets,
                    onCreateBudget = budgetViewModel::createBudget,
                    onUpdateBudgetLimit = budgetViewModel::updateBudgetLimit,
                    onDeleteBudget = budgetViewModel::deleteBudget,
                    onLoadBudgetDrillDown = budgetViewModel::loadDrillDown,
                    onClearBudgetDrillDown = budgetViewModel::clearDrillDown,
                    reportState = reportState,
                    onLoadCategoryReport = reportViewModel::loadCategoryReport,
                    onLoadCompareReport = reportViewModel::loadCompareReport,
                    onLoadTrendReport = reportViewModel::loadTrendReport,
                    onLoadReportDrillDown = reportViewModel::loadDrillDown,
                    onClearReportDrillDown = reportViewModel::clearDrillDown,
                    groupState = groupState,
                    onLoadGroups = groupViewModel::loadGroups,
                    onCreateGroup = groupViewModel::createGroup,
                    onLoadGroupDetails = groupViewModel::loadGroupDetails,
                    onAddGuestMember = groupViewModel::addGuestMember,
                    onCreateGroupInvitation = groupViewModel::createInvitation,
                    onRevokeGroupInvitation = groupViewModel::revokeInvitation,
                    onArchiveGroup = groupViewModel::archiveGroup,
                    onRestoreGroup = groupViewModel::restoreGroup,
                    onRemoveGroupMember = groupViewModel::removeMember,
                    onTransferGroupOwnership = groupViewModel::transferOwnership,
                    onAcceptInvitation = groupViewModel::acceptInvitation,
                    onClearInvitationStatus = groupViewModel::clearJoinStatus,
                    onPreviewGroupExpense = groupViewModel::previewGroupExpense,
                    onConfirmGroupExpense = groupViewModel::confirmGroupExpense,
                    onClearGroupExpenseEditor = groupViewModel::clearExpenseEditorState,
                    onLoadGroupBalances = groupViewModel::loadBalances,
                    onOpenSettlement = groupViewModel::openSettlement,
                    onConfirmSettlement = groupViewModel::confirmSettlement,
                    onCancelSettlement = groupViewModel::cancelSettlement,
                    onSendGroupDebtReminder = groupViewModel::sendDebtReminder,
                    onClearGroupReminderMessage = groupViewModel::clearReminderMessage,
                    savingsGoalState = savingsGoalState,
                    onLoadGoals = savingsGoalViewModel::load,
                    onCreateGoal = savingsGoalViewModel::create,
                    onOpenGoalAllocation = savingsGoalViewModel::openAllocation,
                    onAllocateGoal = savingsGoalViewModel::allocate,
                    onReleaseGoal = savingsGoalViewModel::release,
                    onCloseGoalAllocation = savingsGoalViewModel::closeAllocation,
                    analysisState = analysisState,
                    onLoadAnalysis = analysisViewModel::load,
                    onGenerateAnalysis = analysisViewModel::generate,
                    onApplyAnalysisSuggestions = analysisViewModel::apply,
                    notificationState = notificationState,
                    onLoadNotifications = notificationViewModel::load,
                    onLoadMoreNotifications = notificationViewModel::loadMore,
                    onMarkNotificationRead = notificationViewModel::markRead,
                    onOpenNotification = notificationViewModel::open,
                    onClearNotificationDestination = notificationViewModel::clearDestination,
                    onOpenBudgetNotification = { budgetId, currency ->
                        budgetCurrency = currency
                        budgetViewModel.clearDrillDown()
                        budgetViewModel.loadDrillDown(budgetId)
                    },
                    profileState = profileState,
                    onLoadProfile = profileViewModel::loadProfile,
                    onSaveProfile = profileViewModel::updateProfile,
                    onChangePassword = profileViewModel::changePassword,
                    onUploadAvatar = { uri -> profileViewModel.uploadAvatar(context, uri) },
                    onClearProfileFeedback = profileViewModel::clearFeedback,
                    bankAlertState = bankAlertState,
                    onParseBankAlert = bankAlertViewModel::parse,
                    onConfirmBankAlertDraft = { prefill ->
                        transactionViewModel.openEditorWithPrefill(prefill)
                    },
                )
                if (walletState.isEditorOpen) {
                    WalletEditorScreen(
                        wallet = walletState.editorWallet,
                        isSaving = walletState.isSaving,
                        error = walletState.error,
                        onSave = walletViewModel::saveWallet,
                        onDismiss = walletViewModel::closeEditor,
                    )
                }
                if (transactionState.isEditorOpen) {
                    TransactionEditorScreen(
                        wallets = walletState.wallets,
                        categories = transactionState.history.categories,
                        transaction = transactionState.editorTransaction,
                        isSaving = transactionState.isSaving,
                        error = transactionState.editorError,
                        groupMovementSources = transactionState.groupMovementSources,
                        isLoadingGroupMovementSources = transactionState.isLoadingGroupMovementSources,
                        groupMovementSourcesLoaded = transactionState.groupMovementSourcesLoaded,
                        groupMovementSourceError = transactionState.groupMovementSourceError,
                        onLoadGroupMovementSources = transactionViewModel::loadGroupMovementSources,
                        prefill = transactionState.editorPrefill,
                        onSave = transactionViewModel::saveTransaction,
                        onDismiss = transactionViewModel::closeEditor,
                    )
                }
            } else {
                AuthScreen(
                    state = authState,
                    onSubmit = authViewModel::authenticate,
                )
            }
    }
}
