package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.ContributionDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.GoalCreateDto
import com.finsync.mobile.data.remote.GoalUpdateDto
import com.finsync.mobile.data.remote.MoneyDto
import com.finsync.mobile.data.remote.SavingsGoalDto
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.SavingsGoal

class SavingsGoalRepository(private val api: FinSyncApi = ApiClient.api) {
    suspend fun list(): List<SavingsGoal> = api.getGoals().items.map { it.toDomain() }
    suspend fun create(name: String, currency: String, target: String, startDate: String): SavingsGoal =
        api.createGoal(GoalCreateDto(name, currency, MoneyDto(target, currency), startDate)).toDomain()
    suspend fun update(goal: SavingsGoal): SavingsGoal =
        api.updateGoal(goal.id, GoalUpdateDto(goal.version, goal.name,
            MoneyDto(goal.targetAmount.amount, goal.currency), goal.targetDate)).toDomain()
    suspend fun allocate(goalId: String, key: String, walletId: Long, amount: String,
                         currency: String, date: String) =
        api.allocateGoal(goalId, key, ContributionDto(walletId, MoneyDto(amount, currency), date))
    suspend fun release(goalId: String, key: String, walletId: Long, amount: String,
                        currency: String, date: String) =
        api.releaseGoal(goalId, key, ContributionDto(walletId, MoneyDto(amount, currency), date))

    private fun SavingsGoalDto.toDomain() = SavingsGoal(
        id, name, currency,
        Money(targetAmount.amount, targetAmount.currency),
        startDate, targetDate,
        Money(savedAmount.amount, savedAmount.currency),
        archived, version,
    )
}
