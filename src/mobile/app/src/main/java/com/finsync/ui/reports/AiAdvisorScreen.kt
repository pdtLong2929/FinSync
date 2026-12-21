package com.finsync.ui.reports

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.finsync.auth.HttpAuthRepository
import com.finsync.ui.components.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.YearMonth
import java.util.UUID

internal val LocalAiAccount = staticCompositionLocalOf<HttpAuthRepository?> { null }

private data class Suggestion(val categoryId: String, val name: String, val limit: BigDecimal, val explanation: String)
private data class Finding(val name: String, val explanation: String)
private data class BudgetReview(val suggestion: Suggestion, val currentLimit: String?, val budgetVersion: Long?)
private data class Analysis(
    val id: UUID, val month: String, val currency: String, val source: String,
    val version: Long, val generation: Int, val summary: String, val limitedHistory: Boolean,
    val incomeBaseline: BigDecimal?, val findings: List<Finding>, val goals: List<Finding>,
    val suggestions: List<Suggestion>,
)

private fun JSONObject.rows(field: String): List<JSONObject> {
    val array = optJSONArray(field) ?: return emptyList()
    return List(array.length()) { array.getJSONObject(it) }
}

private fun parseAnalysis(body: JSONObject): Analysis {
    val snapshot = body.getJSONObject("inputSnapshot")
    val categories = snapshot.rows("categories").associate { it.getString("category_id") to it.getString("category_name") }
    val goals = snapshot.rows("goals").associate { it.getString("goal_id") to it.getString("goal_name") }
    val result = body.getJSONObject("result")
    return Analysis(
        UUID.fromString(body.getString("id")), body.getString("analysisMonth"),
        body.getString("currencyCode"), body.getString("source"), body.getLong("version"),
        body.getInt("generationNumber"), result.getString("summary"), body.getBoolean("limitedHistory"),
        snapshot.optJSONObject("baseline")?.optString("income_baseline")?.toBigDecimalOrNull(),
        result.rows("anomalies").map {
            Finding(categories[it.getString("category_id")] ?: "Spending category", it.getString("explanation"))
        },
        result.rows("goal_assessments").map {
            Finding(goals[it.getString("goal_id")] ?: "Savings goal", it.getString("explanation"))
        },
        result.rows("budget_suggestions").mapNotNull {
            val id = it.getString("category_id")
            val name = categories[id] ?: return@mapNotNull null
            val limit = it.getString("suggested_limit").toBigDecimal()
            if (limit.signum() > 0) Suggestion(id, name, limit, it.getString("explanation")) else null
        },
    )
}

@Composable
internal fun AiAdvisorScreen(onBack: () -> Unit) {
    val account = LocalAiAccount.current
    val scope = rememberCoroutineScope()
    val months = remember { (0L..12L).map { YearMonth.now().plusMonths(1).minusMonths(it).toString() } }
    var month by rememberSaveable { mutableStateOf(months.first()) }
    var result by remember { mutableStateOf<Analysis?>(null) }
    var review by remember { mutableStateOf<BudgetReview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingApply by remember { mutableStateOf<JSONObject?>(null) }
    val analysis = result
    val budgetReview = review
    val suggestion = budgetReview?.suggestion
    val overIncome = analysis?.incomeBaseline?.let { baseline ->
        suggestion?.limit?.let { it > baseline }
    } == true

    fun submit(path: String, payload: JSONObject, applied: Boolean = false) {
        if (busy || account == null) return
        busy = true
        error = null
        message = null
        scope.launch {
            try {
                val reply = account.aiRequest(path, payload)
                if (reply.status in 200..299) {
                    result = parseAnalysis(reply.body)
                    pendingApply = null
                    if (applied) message = "Budget saved on the server."
                } else {
                    error = when (reply.status) {
                        401, 403 -> "Sign in again to use the advisor."
                        404 -> "The AI advisor is unavailable on this server."
                        409 -> "The server record changed. Load the latest analysis before applying a budget."
                        422 -> if (reply.body.optString("code") == "INSUFFICIENT_FINANCIAL_DATA")
                            "There is not enough server activity for this month. Choose another month."
                        else "The server rejected this request. Review the analysis and budget limits."
                        429 -> "Too many requests. Try again in a moment."
                        else -> "The server could not complete this request."
                    }
                    if (reply.status in 400..499 && reply.status != 429) pendingApply = null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = if (applied) "Could not verify the budget update. Retry the same request to check its status."
                else "Could not load the analysis. Check your connection and try again."
            } finally {
                busy = false
            }
        }
    }

    fun prepareReview(analysis: Analysis, suggestion: Suggestion) {
        if (busy || account == null) return
        busy = true
        error = null
        scope.launch {
            try {
                val reply = account.monthlyBudgetsForAi(analysis.month, analysis.currency).checked()
                val existing = reply.rows("items").firstOrNull {
                    it.getString("categoryId") == suggestion.categoryId &&
                        it.getString("periodStart") == "${analysis.month}-01"
                }
                review = BudgetReview(suggestion, existing?.getString("limitAmount"), existing?.getLong("version"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Could not verify the current server budget. Try reviewing again."
            } finally {
                busy = false
            }
        }
    }

    FeaturePage("AI Financial Advisor", onBack) {
        item {
            if (account == null) Text("Sign in to analyze your server ledger.")
            else Text("Select a budget month. The advisor reviews server activity for ${YearMonth.parse(month).minusMonths(1)}.")
        }
        if (account != null) item {
            if (!busy && pendingApply == null) OptionPicker("Budget month", month, months) {
                month = it
                result = null
                error = null
                message = null
            } else Text("Budget month · $month")
            ChromeButton(onClick = {
                submit("ai/analyses", JSONObject().put("month", month).put("currencyCode", "VND").put("regenerate", false))
            }, enabled = !busy && pendingApply == null) { Text("Analyze spending") }
            if (analysis != null) {
                TextButton(onClick = {
                    submit("ai/analyses", JSONObject().put("month", month)
                        .put("currencyCode", "VND").put("regenerate", true))
                }, enabled = !busy && pendingApply == null) { Text("Refresh analysis · uses one daily request") }
            }
        }
        if (busy) item { LinearProgressIndicator(); Text("Waiting for the server…") }
        error?.let { item { ErrorText(it) } }
        message?.let { item { Text(it) } }
        pendingApply?.let { pending ->
            if (analysis != null && !busy) item {
                ChromeButton(onClick = { submit("ai/analyses/${analysis.id}/apply", pending, applied = true) }) {
                    Text("Retry budget request")
                }
            }
        }
        if (analysis != null) {
            item { FinanceCard {
                Text(if (analysis.source == "AI") "AI analysis" else "Basic server analysis", style = MaterialTheme.typography.titleLarge)
                Text("Budget month · ${analysis.month}")
                if (analysis.limitedHistory) Text("Limited spending history is available.")
                Text(analysis.summary)
            } }
            if (analysis.findings.isNotEmpty()) item { SectionHeading("Unusual spending") }
            items(analysis.findings) { FinanceCard { Text(it.name); Text(it.explanation) } }
            if (analysis.suggestions.isNotEmpty()) item { SectionHeading("Suggested budgets") }
            items(analysis.suggestions, key = { it.categoryId }) { candidate ->
                FinanceCard {
                    Text(candidate.name, style = MaterialTheme.typography.titleMedium)
                    Text("${candidate.limit.toPlainString()} ${analysis.currency}")
                    Text(candidate.explanation)
                    TextButton(onClick = { prepareReview(analysis, candidate) }, enabled = !busy && pendingApply == null) {
                        Text("Review budget")
                    }
                }
            }
            if (analysis.goals.isNotEmpty()) item { SectionHeading("Savings progress") }
            items(analysis.goals) { FinanceCard { Text(it.name); Text(it.explanation) } }
        }
    }

    if (analysis != null && budgetReview != null && suggestion != null) AlertDialog(
        onDismissRequest = { review = null },
        title = { Text("Apply budget suggestion?") },
        text = {
            val current = budgetReview.currentLimit?.let { " Current limit: $it ${analysis.currency}." }.orEmpty()
            Text("Set ${suggestion.name} to ${suggestion.limit.toPlainString()} ${analysis.currency} for ${analysis.month}.$current" +
                if (overIncome) " This amount exceeds the income baseline." else "")
        },
        dismissButton = { TextButton(onClick = { review = null }) { Text("Cancel") } },
        confirmButton = { TextButton(onClick = {
            val item = JSONObject().put("categoryId", suggestion.categoryId).put("limitAmount", suggestion.limit)
            budgetReview.budgetVersion?.let { item.put("expectedBudgetVersion", it) }
            val payload = JSONObject().put("requestId", UUID.randomUUID().toString())
                .put("analysisVersion", analysis.version).put("generationNumber", analysis.generation)
                .put("overIncomeConfirmed", overIncome).put("items", JSONArray().put(item))
            review = null
            pendingApply = payload
            submit("ai/analyses/${analysis.id}/apply", payload, applied = true)
        }) { Text(if (overIncome) "Confirm above income" else "Apply budget") } },
    )
}
