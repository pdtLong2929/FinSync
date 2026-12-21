package com.finsync

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finsync.auth.AuthHost
import com.finsync.auth.AuthViewModel
import com.finsync.ui.FinSyncApp
import com.finsync.ui.FinanceViewModel
import com.finsync.ui.dashboard.DashboardViewModel
import com.finsync.ui.theme.FinSyncTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import com.finsync.data.FileGroupLedgerStore
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.finsync.social.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val viewModel = ViewModelProvider(this)[DashboardViewModel::class.java]
        val finance = ViewModelProvider(this)[FinanceViewModel::class.java]
        val auth = ViewModelProvider(this)[AuthViewModel::class.java]
        setContent {
            val account by auth.controller.state.collectAsStateWithLifecycle()
            val workspace = account.user?.id?.let { "account:$it" } ?: "device"
            val personalAccount = (auth.repository as? com.finsync.auth.HttpAuthRepository)?.takeIf { account.authenticated }
            LaunchedEffect(workspace) {
                finance.selectPersonalWorkspace(workspace)
                finance.groupStorage.bind(workspace, FileGroupLedgerStore(applicationContext, workspace))
            }
            FinSyncTheme {
                key(workspace) {
                val serverGroups = remember(account.authenticated, auth.repository) {
                    (auth.repository as? com.finsync.auth.HttpAuthRepository)?.takeIf { account.authenticated }
                        ?.let { com.finsync.groups.ServerGroups(it) }
                }
                val localPeople = remember { PeopleController(DevicePeopleRepository(applicationContext, workspace, account.user?.email.orEmpty())) }
                val people = remember(personalAccount, serverGroups) {
                    val email = account.user?.email.orEmpty()
                    if (personalAccount != null && serverGroups != null)
                        PeopleController(ServerPeopleRepository(personalAccount, email) { serverGroups.refresh() })
                    else localPeople
                }
                LaunchedEffect(localPeople) { localPeople.reload() }
                LaunchedEffect(people) { if (people !== localPeople) people.reload() }
                CompositionLocalProvider(LocalPeopleController provides people, LocalDevicePeople provides localPeople,
                    com.finsync.groups.LocalServerGroups provides serverGroups,
                    com.finsync.ui.wallets.LocalPersonalAccount provides personalAccount,
                    com.finsync.ui.reports.LocalAiAccount provides personalAccount) {
                    AuthHost(auth.controller) { onAccount ->
                        FinSyncApp(
                            dashboardState = viewModel.uiState.collectAsStateWithLifecycle().value,
                            onRetry = viewModel::reload,
                            finance = finance,
                            onAccount = onAccount,
                        )
                    }
                }
                }
            }
        }
    }
}
