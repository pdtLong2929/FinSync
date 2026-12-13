package com.finsync.mobile.ui.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationInboxScreen(
    state: NotificationUiState,
    onLoad: () -> Unit,
    onLoadMore: () -> Unit,
    onMarkRead: (String) -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications-back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.error != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            state.error,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("notifications-error"),
                        )
                        Button(onClick = onLoad, modifier = Modifier.testTag("notifications-retry")) {
                            Text("Retry")
                        }
                    }
                }
            }
            if (state.isLoading) {
                item { CircularProgressIndicator(modifier = Modifier.testTag("notifications-loading")) }
            }
            if (!state.isLoading && state.items.isEmpty() && state.error == null) {
                item {
                    Text(
                        "No notifications yet.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notifications-empty")
                            .semantics { contentDescription = "No notifications yet" },
                    )
                }
            }
            items(state.items, key = { it.id }) { notification ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notification-${notification.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                notification.title,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (notification.readAt == null) "Unread" else "Read",
                                modifier = Modifier
                                    .testTag("notification-read-state-${notification.id}")
                                    .semantics {
                                        contentDescription =
                                            if (notification.readAt == null) "Unread notification"
                                            else "Read notification"
                                    },
                            )
                        }
                        Text(notification.body)
                        Text(notification.createdAt)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onOpen(notification.id) },
                                enabled = state.openingId == null,
                                modifier = Modifier.testTag("notification-open-${notification.id}"),
                            ) {
                                Text(if (state.openingId == notification.id) "Opening..." else "Open")
                            }
                            if (notification.readAt == null) {
                                OutlinedButton(
                                    onClick = { onMarkRead(notification.id) },
                                    modifier = Modifier.testTag("notification-mark-read-${notification.id}"),
                                ) { Text("Mark as read") }
                            }
                        }
                    }
                }
            }
            if (state.hasMore) {
                item {
                    Button(
                        onClick = onLoadMore,
                        enabled = !state.isLoadingMore,
                        modifier = Modifier.testTag("notifications-load-more"),
                    ) {
                        Text(if (state.isLoadingMore) "Loading..." else "Load more")
                    }
                }
            }
        }
    }
}
