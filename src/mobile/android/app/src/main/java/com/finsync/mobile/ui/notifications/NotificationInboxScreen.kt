package com.finsync.mobile.ui.notifications

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

@Composable
fun NotificationInboxScreen(
    state: NotificationUiState,
    onLoad: () -> Unit,
    onLoadMore: () -> Unit,
    onMarkRead: (String) -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    LiquidPage(
        title = "Notifications",
        onBack = onBack,
        backTestTag = "notifications-back",
    ) {
        if (state.error != null) {
            item {
                FinanceCard {
                    Text(
                        state.error,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("notifications-error"),
                    )
                    ChromeButton(onClick = onLoad, modifier = Modifier.testTag("notifications-retry")) {
                        Text("Retry")
                    }
                }
            }
        }
        if (state.isLoading) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).testTag("notifications-loading"),
                    color = LiquidTokens.violet,
                )
            }
        }
        if (!state.isLoading && state.items.isEmpty() && state.error == null) {
            item {
                LiquidCard {
                    Text(
                        "No notifications yet.",
                        color = LiquidTokens.mutedLight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notifications-empty")
                            .semantics { contentDescription = "No notifications yet" },
                    )
                }
            }
        }
        state.items.forEach { notification ->
            item(key = notification.id) {
                val unread = notification.readAt == null
                LiquidCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notification-${notification.id}"),
                    foil = unread,
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            notification.title,
                            fontWeight = FontWeight.SemiBold,
                            color = LiquidTokens.ink,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            label = if (unread) "Unread" else "Read",
                            accent = unread,
                            modifier = Modifier
                                .testTag("notification-read-state-${notification.id}")
                                .semantics {
                                    contentDescription =
                                        if (unread) "Unread notification"
                                        else "Read notification"
                                },
                        )
                    }
                    Text(notification.body, style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.ink)
                    Text(notification.createdAt, style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeButton(
                            onClick = { onOpen(notification.id) },
                            enabled = state.openingId == null,
                            modifier = Modifier.testTag("notification-open-${notification.id}"),
                        ) {
                            Text(if (state.openingId == notification.id) "Opening..." else "Open")
                        }
                        if (unread) {
                            MetalOutlineButton(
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
                ChromeButton(
                    onClick = onLoadMore,
                    enabled = !state.isLoadingMore,
                    modifier = Modifier.fillMaxWidth().testTag("notifications-load-more"),
                ) {
                    Text(if (state.isLoadingMore) "Loading..." else "Load more")
                }
            }
        }
    }
}
