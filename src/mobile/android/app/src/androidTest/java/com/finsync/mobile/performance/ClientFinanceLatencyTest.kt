package com.finsync.mobile.performance

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.finsync.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.util.UUID
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class ClientFinanceLatencyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overviewResponseIsDisplayedWithinSc009ReadTarget() = runBlocking {
        val token = InstrumentationRegistry.getArguments().getString("bearerToken")
        assumeTrue(
            "Pass bearerToken as an instrumentation argument to run the live-client benchmark.",
            !token.isNullOrBlank(),
        )
        val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/overview"
        val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(10)).build()
        var result by mutableStateOf("Waiting for overview")
        composeRule.setContent { MaterialTheme { Text(result) } }

        val samples = (1..20).map { sample ->
            val start = System.nanoTime()
            val responseValue = withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "Overview returned HTTP ${response.code()}." }
                    val body = response.body()?.string().orEmpty()
                    JSONObject(body).getJSONObject("balancesByCurrency").toString()
                }
            }
            val displayText = "$responseValue - sample $sample"
            composeRule.runOnUiThread { result = displayText }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(displayText)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            Duration.ofNanos(System.nanoTime() - start).toMillis()
        }.sorted()

        val p95 = samples[(samples.size * 0.95).toInt() - 1]
        assertTrue("Overview action-to-display p95 was ${p95}ms.", p95 < 2_000)
    }

    @Test
    fun transactionListResponseIsDisplayedWithinSc009ReadTarget() = runBlocking {
        val token = InstrumentationRegistry.getArguments().getString("bearerToken")
        assumeTrue(
            "Pass bearerToken as an instrumentation argument to run the live-client benchmark.",
            !token.isNullOrBlank(),
        )
        val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/transactions?pageSize=25"
        val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(10)).build()
        var result by mutableStateOf("Waiting for transaction history")
        composeRule.setContent { MaterialTheme { Text(result) } }

        val samples = (1..20).map { sample ->
            val start = System.nanoTime()
            val responseValue = withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "Transaction list returned HTTP ${response.code()}." }
                    val items = JSONObject(response.body()?.string().orEmpty()).getJSONArray("items")
                    if (items.length() == 0) "No transactions"
                    else items.getJSONObject(0).optString("title", "Transaction entry")
                }
            }
            val displayText = "$responseValue - sample $sample"
            composeRule.runOnUiThread { result = displayText }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(displayText)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            Duration.ofNanos(System.nanoTime() - start).toMillis()
        }.sorted()

        val p95 = samples[(samples.size * 0.95).toInt() - 1]
        assertTrue("Transaction-list action-to-display p95 was ${p95}ms.", p95 < 2_000)
    }

    @Test
    fun confirmedTransactionSaveIsDisplayedWithinSc009WriteTarget() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val token = arguments.getString("bearerToken")
        val payload = arguments.getString("transactionJson")
        assumeTrue(
            "Pass bearerToken and transactionJson for the disposable test account.",
            !token.isNullOrBlank() && !payload.isNullOrBlank(),
        )
        val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/transactions"
        val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(10)).build()
        var result by mutableStateOf("Waiting for transaction confirmation")
        composeRule.setContent { MaterialTheme { Text(result) } }

        val samples = (1..20).map { sample ->
            val start = System.nanoTime()
            val responseValue = withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .post(RequestBody.create(MediaType.parse("application/json"), payload!!))
                    .build()
                client.newCall(request).execute().use { response ->
                    check(response.isSuccessful) { "Transaction save returned HTTP ${response.code()}." }
                    val transaction = JSONObject(response.body()?.string().orEmpty())
                    "${transaction.getString("id")}: ${transaction.getString("title")}"
                }
            }
            val displayText = "$responseValue - sample $sample"
            composeRule.runOnUiThread { result = displayText }
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText(displayText)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            Duration.ofNanos(System.nanoTime() - start).toMillis()
        }.sorted()

        val p95 = samples[(samples.size * 0.95).toInt() - 1]
        assertTrue("Transaction action-to-display p95 was ${p95}ms.", p95 < 3_000)
    }
}
