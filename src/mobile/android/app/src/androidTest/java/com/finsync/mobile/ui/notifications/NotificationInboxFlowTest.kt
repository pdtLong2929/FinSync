package com.finsync.mobile.ui.notifications

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.data.remote.NotificationItemDto
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationInboxFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun inboxShowsReadStateAndInvokesAuthorizedOpenAndReadActions() {
        var state by mutableStateOf(
            NotificationUiState(
                items = listOf(
                    NotificationItemDto(
                        id = "11",
                        type = "BUDGET_80",
                        title = "Budget warning",
                        body = "Food spending is close to the limit.",
                        budgetId = "4",
                        createdAt = "2026-06-15T10:00:00Z",
                    ),
                    NotificationItemDto(
                        id = "10",
                        type = "SYSTEM",
                        title = "Account update",
                        body = "Your account is ready.",
                        readAt = "2026-06-15T09:00:00Z",
                        createdAt = "2026-06-15T08:00:00Z",
                    ),
                ),
                hasMore = true,
            ),
        )
        val opened = mutableListOf<String>()
        val markedRead = mutableListOf<String>()
        var loadedMore = false

        composeRule.setContent {
            MaterialTheme {
                NotificationInboxScreen(
                    state = state,
                    onLoad = {},
                    onLoadMore = { loadedMore = true },
                    onMarkRead = { markedRead += it },
                    onOpen = { opened += it },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("notification-11").assertIsDisplayed()
        composeRule.onNodeWithTag("notification-read-state-11").assertIsDisplayed()
        composeRule.onNodeWithTag("notification-mark-read-11").performClick()
        composeRule.onNodeWithTag("notification-open-11").performClick()
        composeRule.onNodeWithTag("notification-read-state-10").assertIsDisplayed()
        composeRule.onAllNodesWithTag("notification-mark-read-10").assertCountEquals(0)
        composeRule.onNodeWithTag("notifications-load-more").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("11"), markedRead)
        assertEquals(listOf("11"), opened)
        assertEquals(true, loadedMore)
    }

    @Test
    fun inboxShowsAnExplicitEmptyState() {
        composeRule.setContent {
            MaterialTheme {
                NotificationInboxScreen(
                    state = NotificationUiState(),
                    onLoad = {},
                    onLoadMore = {},
                    onMarkRead = {},
                    onOpen = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("notifications-empty").assertIsDisplayed()
    }
}
