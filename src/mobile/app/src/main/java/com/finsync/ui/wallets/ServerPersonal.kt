package com.finsync.ui.wallets

import androidx.compose.runtime.staticCompositionLocalOf
import com.finsync.auth.AccountReply
import com.finsync.auth.HttpAuthRepository
import com.finsync.domain.*
import com.finsync.ui.FinanceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.*
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

internal val LocalPersonalAccount = staticCompositionLocalOf<HttpAuthRepository?> { null }

private interface PersonalApi {
    @GET("api/v1/wallets")
    suspend fun wallets(@Header("Authorization") token: String, @Query("includeArchived") archived: Boolean): Response<ResponseBody>

    @GET("api/v1/categories")
    suspend fun categories(@Header("Authorization") token: String): Response<ResponseBody>

    @GET("api/v1/transactions")
    suspend fun transactions(@Header("Authorization") token: String, @Query("scope") scope: String,
        @Query("page") page: Int, @Query("size") size: Int): Response<ResponseBody>

    @POST("api/v1/wallets")
    suspend fun createWallet(@Header("Authorization") token: String, @Body body: RequestBody): Response<ResponseBody>

    @PATCH("api/v1/wallets/{id}")
    suspend fun editWallet(@Header("Authorization") token: String, @Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>

    @POST("api/v1/wallets/{id}/{action}")
    suspend fun archiveWallet(@Header("Authorization") token: String, @Path("id") id: String, @Path("action") action: String): Response<ResponseBody>

    @GET("api/v1/transfers")
    suspend fun transfers(@Header("Authorization") token: String): Response<ResponseBody>

    @POST("api/v1/transfers")
    suspend fun createTransfer(@Header("Authorization") token: String, @Body body: RequestBody): Response<ResponseBody>

    @POST("api/v1/transactions")
    suspend fun createTransaction(@Header("Authorization") token: String, @Body body: RequestBody): Response<ResponseBody>

    @PATCH("api/v1/transactions/{id}")
    suspend fun editTransaction(@Header("Authorization") token: String, @Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>

    @DELETE("api/v1/transactions/{id}")
    suspend fun deleteTransaction(@Header("Authorization") token: String, @Path("id") id: String): Response<ResponseBody>

    @POST("api/v1/transactions/{id}/undo")
    suspend fun undoTransaction(@Header("Authorization") token: String, @Path("id") id: String): Response<ResponseBody>

    @POST("api/v1/transactions/{id}/attachments")
    suspend fun addAttachment(@Header("Authorization") token: String, @Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>

    @DELETE("api/v1/transactions/{id}/attachments/{attachmentId}")
    suspend fun deleteAttachment(@Header("Authorization") token: String, @Path("id") id: String, @Path("attachmentId") attachmentId: String): Response<ResponseBody>

    @GET("api/v1/budgets")
    suspend fun budgets(@Header("Authorization") token: String, @Query("currencyCode") currency: String,
        @Query("includeArchived") archived: Boolean): Response<ResponseBody>

    @POST("api/v1/budgets")
    suspend fun createBudget(@Header("Authorization") token: String, @Body body: RequestBody): Response<ResponseBody>

    @PATCH("api/v1/budgets/{id}")
    suspend fun editBudget(@Header("Authorization") token: String, @Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>

    @GET("api/v1/savings-goals")
    suspend fun goals(@Header("Authorization") token: String): Response<ResponseBody>

    @GET("api/v1/savings-goals/{id}")
    suspend fun goal(@Header("Authorization") token: String, @Path("id") id: String): Response<ResponseBody>

    @POST("api/v1/savings-goals")
    suspend fun createGoal(@Header("Authorization") token: String, @Body body: RequestBody): Response<ResponseBody>

    @PATCH("api/v1/savings-goals/{id}")
    suspend fun editGoal(@Header("Authorization") token: String, @Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>

    @POST("api/v1/savings-goals/{id}/contributions")
    suspend fun recordContribution(@Header("Authorization") token: String, @Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>

    @Streaming
    @GET("api/v1/reports/personal/export")
    suspend fun export(@Header("Authorization") token: String, @Query("fromDate") from: String,
        @Query("toDate") to: String, @Query("currencyCode") currency: String, @Query("format") format: String): Response<ResponseBody>
}

internal enum class PersonalExport(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

internal data class ServerPersonalSnapshot(
    val state: FinanceState,
    val walletVersions: Map<String, Long>,
    val transactionVersions: Map<String, Long>,
    val walletAvailable: Map<String, Long>,
)

internal class PersonalApiFailure(val status: Int, val code: String = "") : RuntimeException()

internal class ServerPersonal(private val auth: HttpAuthRepository) {
    private val owner = requireNotNull(auth.sessions.get())
    private val api = Retrofit.Builder()
        .baseUrl(auth.baseUrl.trimEnd('/') + "/")
        .client(OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build())
        .build().create(PersonalApi::class.java)

    private suspend fun call(request: suspend PersonalApi.(String) -> Response<ResponseBody>): JSONObject {
        val reply = auth.personalRequest(owner) { token ->
            val response = api.request("Bearer $token")
            withContext(Dispatchers.IO) {
                val raw = (response.body() ?: response.errorBody())?.use { body ->
                    val source = body.source()
                    require(!source.request(2_097_153))
                    source.readUtf8()
                }.orEmpty().trim()
                val json = when {
                    raw.startsWith("[") -> JSONObject().put("items", JSONArray(raw))
                    raw.startsWith("{") -> JSONObject(raw)
                    else -> JSONObject()
                }
                AccountReply(response.code(), json)
            }
        }
        if (reply.status !in 200..299) throw PersonalApiFailure(reply.status, reply.body.optString("code"))
        return reply.body
    }

    suspend fun load(): ServerPersonalSnapshot = try {
        readSnapshot()
    } catch (_: IOException) {
        // A stale connection can fail a read while switching screens. Never replay writes here.
        readSnapshot()
    }

    private suspend fun readSnapshot(): ServerPersonalSnapshot {
        val walletRows = call { wallets(it, true) }.rows("wallets").filter { it.getString("currencyCode") == "VND" }
        val wallets = walletRows.map {
            val type = it.getString("type")
            Wallet(it.getString("id"), it.getString("name"),
                if (type == "BANK") WalletType.BANK_ACCOUNT else WalletType.valueOf(type),
                it.getBoolean("archived"), it.getString("currentBalance").toBigDecimal().longValueExact()
                    .let { balance -> if (type == "CREDIT_CARD") Math.negateExact(balance) else balance })
        }
        val walletIds = wallets.map { it.id }.toSet()
        val categoryRows = call { categories(it) }.rows("items").filter { it.isNull("archivedAt") }
        val categories = categoryRows.map {
            Category(it.getString("name"), EntryType.valueOf(it.getString("type")), it.getString("id"))
        }
        val entries = mutableListOf<Pair<LedgerEntry, Long>>()
        var page = 0
        do {
            val result = call { transactions(it, "PERSONAL", page, 100) }
            for (row in result.rows("content")) {
                if (row.getString("walletId") !in walletIds || row.optBoolean("deleted")) continue
                val kind = EntryType.entries.find { it.name == row.getString("type") && it.isTransaction } ?: continue
                val category = row.optional("categoryName") ?: "Uncategorized"
                val attachments = if (row.has("attachments") && !row.isNull("attachments")) {
                    row.rows("attachments").map { att ->
                        ReceiptAttachment(
                            id = att.getString("id"),
                            storageKey = att.getString("storageKey"),
                            originalName = att.getString("originalName"),
                            contentType = att.getString("contentType"),
                            sizeBytes = att.getLong("sizeBytes"),
                        )
                    }
                } else emptyList()
                entries += LedgerEntry(
                    row.getString("id"), row.getString("walletId"), kind,
                    row.getString("amount").toBigDecimal().longValueExact(), category,
                    LocalDate.parse(row.getString("transactionDate")), row.optional("note") ?: row.optional("title").orEmpty(),
                    categoryId = row.optional("categoryId"),
                    attachments = attachments,
                ) to row.getLong("version")
            }
            page++
        } while (page < result.getInt("totalPages"))
        return ServerPersonalSnapshot(
            FinanceState(wallets = wallets, entries = entries.map { it.first }, categories = categories,
                budgets = budgets().filter { LocalDate.now().toString() in it.getString("periodStart")..it.getString("periodEnd") }.map {
                    Budget(it.getString("id"), it.getString("categoryName"), it.getString("limitAmount").toBigDecimal().longValueExact(),
                        if (it.getString("periodType") == "WEEKLY") BudgetCycle.Weekly else BudgetCycle.Monthly)
                }, goals = emptyList(), groups = emptyList(), groupExpenses = emptyList(),
                recentExpenseCategory = categories.firstOrNull { it.type == EntryType.EXPENSE }?.name.orEmpty()),
            walletRows.associate { it.getString("id") to it.getLong("version") },
            entries.associate { it.first.id to it.second },
            walletRows.associate { it.getString("id") to it.getString("availableBalance").toBigDecimal().longValueExact() },
        )
    }

    suspend fun saveWallet(wallet: Wallet?, version: Long?, name: String, type: WalletType, opening: String) {
        val body = JSONObject().put("name", name.trim())
        if (wallet == null) {
            body.put("type", if (type == WalletType.BANK_ACCOUNT) "BANK" else type.name)
            val balance = opening.trim().toBigDecimal()
            body.put("currencyCode", "VND").put("openingBalance", if (type == WalletType.CREDIT_CARD) balance.negate() else balance)
            call { createWallet(it, body.requestBody()) }
        } else {
            body.put("version", requireNotNull(version))
            call { editWallet(it, wallet.id, body.requestBody()) }
        }
    }

    suspend fun archive(wallet: Wallet) {
        call { archiveWallet(it, wallet.id, if (wallet.archived) "unarchive" else "archive") }
    }

    suspend fun transferHistory(): List<WalletTransfer> = call { transfers(it) }.rows("items")
        .filter { it.getString("currencyCode") == "VND" }
        .map { transfer ->
            WalletTransfer(transfer.getString("id"), transfer.getString("fromWalletId"),
                transfer.getString("toWalletId"), transfer.getString("amount").toBigDecimal().longValueExact(),
                transfer.optional("note").orEmpty(), LocalDate.parse(transfer.getString("transferDate")))
        }.asReversed()

    suspend fun saveTransfer(requestId: String, sourceId: String, destinationId: String,
        amount: String, note: String, date: LocalDate): String {
        val body = JSONObject().put("requestId", requestId).put("fromWalletId", sourceId)
            .put("toWalletId", destinationId).put("amount", amount.trim().toBigDecimal())
            .put("note", note.trim()).put("transferDate", date.toString())
        return call { createTransfer(it, body.requestBody()) }.getString("id")
    }

    suspend fun saveEntry(entry: LedgerEntry?, version: Long?, requestId: String, amount: String,
        walletId: String, type: EntryType, categoryId: String, date: String, note: String): String {
        val body = JSONObject().put("walletId", walletId).put("type", type.name).put("categoryId", categoryId)
            .put("amount", amount.toBigDecimal()).put("transactionDate", date).put("note", note.trim())
        val saved = if (entry == null) {
            body.put("scope", "PERSONAL").put("requestId", requestId)
            call { createTransaction(it, body.requestBody()) }
        } else {
            body.put("version", requireNotNull(version))
            call { editTransaction(it, entry.id, body.requestBody()) }
        }
        return saved.getString("id")
    }

    suspend fun delete(id: String) { call { deleteTransaction(it, id) } }
    suspend fun undo(id: String) { call { undoTransaction(it, id) } }

    suspend fun addAttachment(
        transactionId: String,
        storageKey: String,
        originalName: String,
        contentType: String,
        sizeBytes: Long,
    ): ReceiptAttachment {
        val body = JSONObject()
            .put("storageKey", storageKey)
            .put("originalName", originalName)
            .put("contentType", contentType)
            .put("sizeBytes", sizeBytes)
        val saved = call { addAttachment(it, transactionId, body.requestBody()) }
        return ReceiptAttachment(
            id = saved.getString("id"),
            storageKey = saved.getString("storageKey"),
            originalName = saved.getString("originalName"),
            contentType = saved.getString("contentType"),
            sizeBytes = saved.getLong("sizeBytes"),
        )
    }

    suspend fun deleteAttachment(transactionId: String, attachmentId: String) {
        call { deleteAttachment(it, transactionId, attachmentId) }
    }

    suspend fun expenseCategories(): List<Category> = call { categories(it) }.rows("items")
        .filter { it.isNull("archivedAt") && it.getString("type") == "EXPENSE" }
        .map { Category(it.getString("name"), EntryType.EXPENSE, it.getString("id")) }

    suspend fun budgets(): List<JSONObject> = call { budgets(it, "VND", false) }.rows("items")

    suspend fun saveBudget(id: String?, version: Long?, categoryId: String, cycle: BudgetCycle,
        limit: Long, date: LocalDate): JSONObject {
        val body = JSONObject().put("limitAmount", limit)
        return if (id == null) {
            body.put("categoryId", categoryId).put("currencyCode", "VND")
                .put("periodType", cycle.name.uppercase(java.util.Locale.ROOT)).put("referenceDate", date.toString())
            call { createBudget(it, body.requestBody()) }
        } else {
            body.put("version", requireNotNull(version))
            call { editBudget(it, id, body.requestBody()) }
        }
    }

    suspend fun goals(): List<JSONObject> = call { goals(it) }.rows("items")
        .filter { it.getString("currencyCode") == "VND" }

    suspend fun goal(id: String): JSONObject = call { goal(it, id) }

    suspend fun saveGoal(id: String?, version: Long?, name: String, target: Long,
        start: LocalDate, deadline: LocalDate?): JSONObject {
        val body = JSONObject().put("name", name.trim()).put("targetAmount", target)
        if (deadline != null) body.put("targetDate", deadline.toString())
        return if (id == null) {
            body.put("currencyCode", "VND").put("startDate", start.toString())
            call { createGoal(it, body.requestBody()) }
        } else {
            body.put("version", requireNotNull(version)).put("clearTargetDate", deadline == null)
            call { editGoal(it, id, body.requestBody()) }
        }
    }

    suspend fun contribute(id: String, requestId: String, walletId: String, allocate: Boolean,
        amount: Long, date: LocalDate): JSONObject {
        val body = JSONObject().put("requestId", requestId).put("walletId", walletId)
            .put("type", if (allocate) "ALLOCATE" else "RELEASE")
            .put("amount", amount).put("entryDate", date.toString())
        return call { recordContribution(it, id, body.requestBody()) }
    }

    suspend fun export(month: YearMonth, format: PersonalExport): ByteArray = try {
        downloadExport(month, format)
    } catch (_: IOException) {
        downloadExport(month, format)
    }

    private suspend fun downloadExport(month: YearMonth, format: PersonalExport): ByteArray {
        var content: ByteArray? = null
        val reply = auth.personalRequest(owner) { token ->
            val response = api.export("Bearer $token", month.atDay(1).toString(), month.atEndOfMonth().toString(),
                "VND", format.name)
            withContext(Dispatchers.IO) {
                if (response.isSuccessful) {
                    content = requireNotNull(response.body()).use { body ->
                        require(body.contentType()?.toString()?.substringBefore(';') == format.mimeType)
                        val source = body.source()
                        require(!source.request(20L * 1024 * 1024 + 1))
                        source.readByteArray()
                    }
                }
                val error = response.errorBody()?.use { body ->
                    val source = body.source()
                    if (source.request(65_537)) JSONObject()
                    else runCatching { JSONObject(source.readUtf8()) }.getOrDefault(JSONObject())
                } ?: JSONObject()
                AccountReply(response.code(), error)
            }
        }
        if (reply.status !in 200..299) throw PersonalApiFailure(reply.status)
        return requireNotNull(content).also {
            val signature = if (format == PersonalExport.PDF) "%PDF-" else "PK\u0003\u0004"
            require(it.size >= signature.length && it.decodeToString(0, signature.length) == signature)
        }
    }
}

internal fun JSONObject.rows(key: String): List<JSONObject> =
    getJSONArray(key).let { array -> List(array.length()) { array.getJSONObject(it) } }

private fun JSONObject.optional(key: String): String? = if (isNull(key)) null else getString(key)
private fun JSONObject.requestBody(): RequestBody = RequestBody.create(MediaType.get("application/json"), toString())
