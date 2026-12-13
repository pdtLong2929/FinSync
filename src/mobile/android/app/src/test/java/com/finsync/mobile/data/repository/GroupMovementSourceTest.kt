package com.finsync.mobile.data.repository

import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.FundEntry
import com.finsync.mobile.domain.model.GroupExpense
import com.finsync.mobile.domain.model.GroupMember
import com.finsync.mobile.domain.model.GroupWallet
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Settlement
import com.finsync.mobile.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupMovementSourceTest {

    @Test
    fun sourceOptionsIncludeOnlyCurrentMembersEligibleEventsAndDeriveDirection() {
        val group = ExpenseGroup(
            id = "5",
            name = "Weekend trip",
            description = null,
            currency = "VND",
            archived = false,
            currentUserRole = "MEMBER",
            sharedWallet = GroupWallet("6", "Shared fund", "VND", "0"),
            members = listOf(
                GroupMember("10", "7", "Alex", "MEMBER", "ACTIVE", false, 0),
                GroupMember("11", "8", "Sam", "MEMBER", "ACTIVE", false, 1),
            ),
        )
        val sources = mapEligibleGroupMovementSources(
            group = group,
            currentUserId = "7",
            expenses = listOf(
                expense("101", "10", "MEMBERS"),
                expense("102", "11", "MEMBERS"),
                expense("103", "10", "GROUP_FUND"),
            ),
            settlements = listOf(
                settlement("201", payer = "10", receiver = "11", status = "CONFIRMED"),
                settlement("202", payer = "11", receiver = "10", status = "CONFIRMED"),
                settlement("203", payer = "10", receiver = "11", status = "PENDING"),
                settlement("204", payer = "11", receiver = "11", status = "CONFIRMED"),
            ),
            fundEntries = listOf(
                fundEntry("301", "CONTRIBUTION", "10"),
                fundEntry("302", "REFUND", "10"),
                fundEntry("303", "CONTRIBUTION", "11"),
                fundEntry("304", "EXPENSE", "10"),
            ),
        )

        assertEquals(
            setOf("expense:101", "settlement:201", "settlement:202", "fund:301", "fund:302"),
            sources.map { it.key }.toSet(),
        )
        assertEquals(TransactionType.EXPENSE, sources.single { it.key == "settlement:201" }.type)
        assertEquals(TransactionType.INCOME, sources.single { it.key == "settlement:202" }.type)
        assertEquals(TransactionType.EXPENSE, sources.single { it.key == "fund:301" }.type)
        assertEquals(TransactionType.INCOME, sources.single { it.key == "fund:302" }.type)
    }

    @Test
    fun sourceOptionsRequireAnActiveMembershipForTheSignedInUser() {
        val group = ExpenseGroup(
            id = "5",
            name = "Weekend trip",
            description = null,
            currency = "VND",
            archived = false,
            currentUserRole = "MEMBER",
            sharedWallet = GroupWallet("6", "Shared fund", "VND", "0"),
            members = listOf(GroupMember("10", "7", "Alex", "MEMBER", "LEFT", false, 0)),
        )

        val sources = mapEligibleGroupMovementSources(
            group = group,
            currentUserId = "7",
            expenses = listOf(expense("101", "10", "MEMBERS")),
            settlements = emptyList(),
            fundEntries = emptyList(),
        )

        assertTrue(sources.isEmpty())
    }

    private fun expense(id: String, payerId: String, fundingSource: String) = GroupExpense(
        id = id,
        groupId = "5",
        categoryId = "1",
        categoryName = "Food",
        title = "Dinner",
        note = null,
        amount = Money("1000", "VND"),
        expenseDate = "2026-06-01",
        fundingSource = fundingSource,
        paidByMemberId = payerId,
        paidByDisplayName = "Alex",
        splitMode = "EQUAL",
        splits = emptyList(),
    )

    private fun settlement(id: String, payer: String, receiver: String, status: String) = Settlement(
        id = id,
        payerMemberId = payer,
        payerDisplayName = "Alex",
        receiverMemberId = receiver,
        receiverDisplayName = "Sam",
        amount = Money("1000", "VND"),
        settlementDate = "2026-06-02",
        note = null,
        status = status,
    )

    private fun fundEntry(id: String, type: String, memberId: String) = FundEntry(
        id = id,
        type = type,
        memberId = memberId,
        memberDisplayName = "Alex",
        amount = Money("1000", "VND"),
        entryDate = "2026-06-03",
        note = null,
    )
}
