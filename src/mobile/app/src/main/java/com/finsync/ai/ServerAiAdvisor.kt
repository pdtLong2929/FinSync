package com.finsync.ai

import androidx.compose.runtime.compositionLocalOf
import com.finsync.auth.AccountApiException
import com.finsync.auth.AuthFailure
import com.finsync.auth.HttpAuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.util.UUID

internal val LocalServerAiAdvisor = compositionLocalOf<ServerAiAdvisor?> { null }

internal data class AiAnomaly(
    val categoryId: String,
    val categoryName: String,
    val explanation: String,
    val personalSpending: BigDecimal,
    val groupSpending: BigDecimal,
    val baselineAverage: BigDecimal,
    val reasonCode: String,
)

internal data class AiBudgetSuggestion(
    val categoryId: String,
    val categoryName: String,
    val suggestedLimit: BigDecimal,
    val explanation: String,
)

internal data class AiGoalAssessment(
    val goalId: String,
    val goalName: String,
    val status: String,
    val explanation: String,
)

internal data class AiApplicationRecord(
    val appliedAt: String,
    val itemCount: Int,
)

internal data class AiAnalysis(
    val id: String,
    val analysisMonth: String,
    val currencyCode: String,
    val source: String,
    val generationNumber: Int,
    val limitedHistory: Boolean,
    val baselineMonthCount: Int,
    val incomeBaseline: BigDecimal,
    val generatedAt: String,
    val summary: String,
    val anomalies: List<AiAnomaly>,
    val budgetSuggestions: List<AiBudgetSuggestion>,
    val savingsReserve: BigDecimal?,
    val goalAssessments: List<AiGoalAssessment>,
    val applicationHistory: List<AiApplicationRecord>,
    val version: Long,
)

internal data class AiAdvisorState(
    val analyses: List<AiAnalysis> = emptyList(),
    val selectedMonth: String = "",
    val loading: Boolean = false,
    val generating: Boolean = false,
    val applying: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
) {
    val activeAnalysis: AiAnalysis?
        get() = analyses.find { it.analysisMonth == selectedMonth } ?: analyses.firstOrNull()
}

internal class ServerAiAdvisor(private val auth: HttpAuthRepository) {
    private val mutable = MutableStateFlow(AiAdvisorState())
    val state = mutable.asStateFlow()
    private val lock = Mutex()

    fun selectMonth(month: String) {
        mutable.value = mutable.value.copy(selectedMonth = month, error = null, notice = null)
    }

    fun clearFeedback() {
        mutable.value = mutable.value.copy(error = null, notice = null)
    }

    suspend fun loadHistory() = lock.withLock {
        mutable.value = mutable.value.copy(loading = true, error = null)
        try {
            val categoryNames = fetchCategoryNames()
            val reply = call("GET", "ai/analyses")
            val list = reply.optJSONArray("items").orEmptyObjects()
                .map { parseAnalysis(it, categoryNames) }
                .sortedByDescending { it.analysisMonth }
            val currentMonth = mutable.value.selectedMonth.ifBlank {
                list.firstOrNull()?.analysisMonth.orEmpty()
            }
            mutable.value = mutable.value.copy(
                analyses = list,
                selectedMonth = currentMonth,
                loading = false,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            mutable.value = mutable.value.copy(loading = false, error = failureMessage(e))
        }
    }

    suspend fun generateOrGet(month: String, currencyCode: String = "VND", regenerate: Boolean = false) = lock.withLock {
        mutable.value = mutable.value.copy(
            selectedMonth = month,
            generating = true,
            error = null,
            notice = null,
        )
        try {
            val categoryNames = fetchCategoryNames()
            val payload = JSONObject()
                .put("month", month)
                .put("currencyCode", currencyCode)
                .put("regenerate", regenerate)
            val reply = call("POST", "ai/analyses", payload)
            val parsed = parseAnalysis(reply, categoryNames)
            val updated = (listOf(parsed) + mutable.value.analyses.filterNot { it.analysisMonth == parsed.analysisMonth })
                .sortedByDescending { it.analysisMonth }
            mutable.value = mutable.value.copy(
                analyses = updated,
                selectedMonth = parsed.analysisMonth,
                generating = false,
                notice = if (parsed.source == "BASIC") {
                    "AI is temporarily unavailable. Showing a basic analysis."
                } else {
                    "AI analysis updated for ${parsed.analysisMonth}."
                },
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            mutable.value = mutable.value.copy(generating = false, error = failureMessage(e))
        }
    }

    suspend fun applyBudgets(
        analysis: AiAnalysis,
        selectedCategoryIds: Set<String>,
        overIncomeConfirmed: Boolean,
    ) = lock.withLock {
        if (selectedCategoryIds.isEmpty()) return@withLock
        val chosen = analysis.budgetSuggestions.filter { it.categoryId in selectedCategoryIds }
        if (chosen.isEmpty()) return@withLock

        mutable.value = mutable.value.copy(applying = true, error = null, notice = null)
        try {
            val categoryNames = fetchCategoryNames()
            val items = JSONArray().apply {
                chosen.forEach { item ->
                    put(
                        JSONObject()
                            .put("categoryId", item.categoryId)
                            .put("limitAmount", item.suggestedLimit)
                    )
                }
            }
            val payload = JSONObject()
                .put("requestId", UUID.randomUUID().toString())
                .put("analysisVersion", analysis.version)
                .put("generationNumber", analysis.generationNumber)
                .put("overIncomeConfirmed", overIncomeConfirmed)
                .put("items", items)

            val reply = call("POST", "ai/analyses/${analysis.id}/apply", payload)
            val updatedItem = parseAnalysis(reply, categoryNames)
            val updatedList = (listOf(updatedItem) + mutable.value.analyses.filterNot { it.id == updatedItem.id })
                .sortedByDescending { it.analysisMonth }
            mutable.value = mutable.value.copy(
                analyses = updatedList,
                applying = false,
                notice = "Applied ${chosen.size} budget suggestion${if (chosen.size == 1) "" else "s"}.",
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            mutable.value = mutable.value.copy(applying = false, error = failureMessage(e))
        }
    }

    private suspend fun fetchCategoryNames(): Map<String, String> = runCatching {
        call("GET", "categories").optJSONArray("items").orEmptyObjects()
            .associate { it.getString("id") to it.getString("name") }
    }.getOrDefault(emptyMap())

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        val reply = auth.aiRequest(method, path, body)
        if (reply.status in 200..299) return reply.body
        if (reply.status == 401) throw AccountApiException(AuthFailure.SessionExpired)
        val code = reply.body.optString("code")
        val message = when {
            code == "INSUFFICIENT_FINANCIAL_DATA" ->
                "Not enough data yet. Add transactions to receive AI advice."
            reply.status == 429 ->
                "You have reached today's limit (5/day). Try again tomorrow."
            reply.status == 409 ->
                "Analysis or budget changed concurrently. Refresh and try again."
            reply.status == 400 || reply.status == 422 ->
                reply.body.optString("message").takeIf { it.isNotBlank() }
                    ?: "Not enough data or invalid parameters for this analysis."
            reply.status == 404 ->
                "No AI analysis found for this month."
            else ->
                "AI advisor is temporarily unavailable. Try again later."
        }
        throw IllegalStateException(message)
    }

    private fun failureMessage(error: Exception): String = when (error) {
        is AccountApiException -> when (error.reason) {
            AuthFailure.SessionExpired -> "Your session expired. Sign in again."
            AuthFailure.Offline -> "Can't reach the server. Check your connection and retry."
            AuthFailure.RateLimited -> "You have reached today's limit (5/day). Try again tomorrow."
            else -> "AI advisor is temporarily unavailable. Try again."
        }
        is IllegalStateException -> error.message ?: "Unable to complete AI advisor request."
        else -> "Unable to read AI advisor response. Please try again."
    }

    private fun parseAnalysis(obj: JSONObject, fallbackCategories: Map<String, String>): AiAnalysis {
        val snapshot = obj.optJSONObject("inputSnapshot") ?: JSONObject()
        val snapshotCategories = snapshot.optJSONArray("categories").orEmptyObjects()
            .associate { it.optString("category_id") to it.optString("category_name") }
        val categoryNames = fallbackCategories + snapshotCategories.filterValues { it.isNotBlank() }
        val goalNames = snapshot.optJSONArray("goals").orEmptyObjects()
            .associate { it.optString("goal_id") to it.optString("goal_name") }
            .filterValues { it.isNotBlank() }
        val incomeBaseline = snapshot.optJSONObject("baseline")
            ?.optString("income_baseline")
            ?.toBigDecimalOrNull()
            ?: BigDecimal.ZERO

        val result = obj.optJSONObject("result") ?: JSONObject()
        val anomalies = result.optJSONArray("anomalies").orEmptyObjects().map { row ->
            val catId = row.optString("category_id")
            AiAnomaly(
                categoryId = catId,
                categoryName = categoryNames[catId] ?: "Category",
                explanation = row.optString("explanation"),
                personalSpending = row.optString("personal_spending").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                groupSpending = row.optString("group_spending").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                baselineAverage = row.optString("baseline_average").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                reasonCode = row.optString("reason_code"),
            )
        }
        val suggestions = result.optJSONArray("budget_suggestions").orEmptyObjects().map { row ->
            val catId = row.optString("category_id")
            AiBudgetSuggestion(
                categoryId = catId,
                categoryName = categoryNames[catId] ?: "Category",
                suggestedLimit = row.optString("suggested_limit").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                explanation = row.optString("explanation"),
            )
        }
        val reserve = result.optString("savings_reserve")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.toBigDecimalOrNull()
        val assessments = result.optJSONArray("goal_assessments").orEmptyObjects().map { row ->
            val goalId = row.optString("goal_id")
            AiGoalAssessment(
                goalId = goalId,
                goalName = goalNames[goalId] ?: "Savings Goal",
                status = row.optString("status"),
                explanation = row.optString("explanation"),
            )
        }
        val history = obj.optJSONArray("applicationHistory").orEmptyObjects().map { row ->
            val count = row.optJSONArray("changes")?.length()
                ?: row.optJSONArray("items")?.length()
                ?: row.optInt("item_count", 0)
            AiApplicationRecord(
                appliedAt = row.optString("applied_at").takeIf { it.isNotBlank() } ?: row.optString("appliedAt"),
                itemCount = count,
            )
        }

        return AiAnalysis(
            id = obj.getString("id"),
            analysisMonth = obj.getString("analysisMonth").take(7),
            currencyCode = obj.optString("currencyCode", "VND"),
            source = obj.optString("source", "BASIC"),
            generationNumber = obj.optInt("generationNumber", 1),
            limitedHistory = obj.optBoolean("limitedHistory", false),
            baselineMonthCount = obj.optInt("baselineMonthCount", 0),
            incomeBaseline = incomeBaseline,
            generatedAt = obj.optString("generatedAt"),
            summary = result.optString("summary"),
            anomalies = anomalies,
            budgetSuggestions = suggestions,
            savingsReserve = reserve,
            goalAssessments = assessments,
            applicationHistory = history,
            version = obj.optLong("version", 0L),
        )
    }
}

private fun JSONArray?.orEmptyObjects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
