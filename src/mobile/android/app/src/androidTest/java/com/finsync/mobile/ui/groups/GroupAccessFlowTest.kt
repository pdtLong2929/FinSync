package com.finsync.mobile.ui.groups

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpense
import com.finsync.mobile.domain.model.GroupMember
import com.finsync.mobile.domain.model.GroupWallet
import com.finsync.mobile.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class GroupAccessFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun groupListShowsEmptyStateValidatesNameAndCreatesGroup() {
        val createdName = AtomicReference<String?>()
        composeRule.setContent {
            MaterialTheme {
                GroupListScreen(
                    state = GroupUiState(groups = emptyList()),
                    onLoadGroups = {},
                    onCreateGroup = { name, _, _ -> createdName.set(name) },
                    onSelectGroup = {},
                    onOpenJoinInvitation = {},
                )
            }
        }

        composeRule.onNodeWithTag("groups-empty-state").assertIsDisplayed()
        composeRule.onNodeWithTag("groups-create-first").performClick()

        composeRule.onNodeWithTag("group-save-button").performClick()
        composeRule.onNodeWithTag("group-validation-error").assertIsDisplayed()
        assertEquals(null, createdName.get())

        composeRule.onNodeWithTag("group-name-input").performTextInput("Da Nang Trip")
        composeRule.onNodeWithTag("group-save-button").performClick()
        composeRule.waitForIdle()

        assertEquals("Da Nang Trip", createdName.get())
    }

    @Test
    fun groupDetailsGatesOwnerControlsByRole() {
        val ownerGroup = ExpenseGroup(
            id = "1",
            name = "Housemates",
            description = null,
            currency = "VND",
            archived = false,
            currentUserRole = "OWNER",
            sharedWallet = GroupWallet("10", "Shared fund", "VND", "0"),
            members = listOf(
                GroupMember("1", "1", "Alice", "OWNER", "ACTIVE", false, 0),
                GroupMember("2", null, "Bob Guest", "MEMBER", "ACTIVE", true, 1),
            ),
        )
        var currentGroup by mutableStateOf(ownerGroup)

        composeRule.setContent {
            MaterialTheme {
                GroupDetailsScreen(
                    group = currentGroup,
                    invitations = emptyList(),
                    latestInvitationToken = null,
                    isLoading = false,
                    error = null,
                    onAddGuestMember = {},
                    onCreateInvitation = {},
                    onRevokeInvitation = {},
                    onArchiveGroup = {},
                    onRestoreGroup = {},
                    onRemoveMember = {},
                    onTransferOwnership = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("group-owner-controls").assertIsDisplayed()
        composeRule.onNodeWithTag("group-member-2").assertIsDisplayed()

        currentGroup = ownerGroup.copy(currentUserRole = "MEMBER")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("group-owner-controls").assertDoesNotExist()
    }

    @Test
    fun groupDetailsAllowsMemberAndExpenseWithSameId() {
        val group = ExpenseGroup(
            id = "1",
            name = "Housemates",
            description = null,
            currency = "VND",
            archived = false,
            currentUserRole = "OWNER",
            sharedWallet = GroupWallet("10", "Shared fund", "VND", "0"),
            members = listOf(
                GroupMember("1", "1", "Alice", "OWNER", "ACTIVE", false, 0),
            ),
        )
        val expense = GroupExpense(
            id = "1",
            groupId = "1",
            categoryId = "5",
            categoryName = "Food",
            title = "Dinner",
            note = null,
            amount = Money("100", "VND"),
            expenseDate = "2026-12-03",
            fundingSource = "PERSONAL",
            paidByMemberId = "1",
            paidByDisplayName = "Alice",
            splitMode = "EQUAL",
            splits = emptyList(),
        )

        composeRule.setContent {
            MaterialTheme {
                GroupDetailsScreen(
                    group = group,
                    invitations = emptyList(),
                    latestInvitationToken = null,
                    isLoading = false,
                    error = null,
                    onAddGuestMember = {},
                    onCreateInvitation = {},
                    onRevokeInvitation = {},
                    onArchiveGroup = {},
                    onRestoreGroup = {},
                    onRemoveMember = {},
                    onTransferOwnership = {},
                    onBack = {},
                    expenses = listOf(expense),
                )
            }
        }

        composeRule.onNodeWithTag("group-member-1").assertIsDisplayed()
        composeRule.onNodeWithTag("group-expense-1").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun invitationScreenValidatesEmptyTokenAndDisplaysInvalidTokenError() {
        val acceptedToken = AtomicReference<String?>()
        var joinError by mutableStateOf<String?>(null)

        composeRule.setContent {
            MaterialTheme {
                InvitationScreen(
                    isBusy = false,
                    joinMessage = null,
                    joinError = joinError,
                    onAcceptInvitation = {
                        acceptedToken.set(it)
                        joinError = "Invitation is invalid or expired."
                    },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("invitation-accept-button").performClick()
        composeRule.onNodeWithTag("invitation-error").assertIsDisplayed()
        assertEquals(null, acceptedToken.get())

        composeRule.onNodeWithTag("invitation-token-input").performTextInput("bad-token")
        composeRule.onNodeWithTag("invitation-accept-button").performClick()
        composeRule.waitForIdle()

        assertEquals("bad-token", acceptedToken.get())
        composeRule.onNodeWithText("Invitation is invalid or expired.").assertIsDisplayed()
    }
}
