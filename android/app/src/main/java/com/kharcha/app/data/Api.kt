package com.kharcha.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.TimeUnit

class ApiException(
    val status: Int,
    val code: String,
    override val message: String,
    val attemptsLeft: Int? = null,
    val retryAfterSec: Int? = null,
) : Exception(message)

/** Thin client for the kharcha backend. All calls run on the IO dispatcher. */
class Api(private val baseUrl: String, private val token: () -> String?) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private suspend fun <T> call(
        method: String,
        path: String,
        out: KSerializer<T>,
        body: String? = null,
    ): T = withContext(Dispatchers.IO) {
        val url = baseUrl.trim().trimEnd('/') + path
        val builder = try {
            Request.Builder().url(url)
        } catch (e: IllegalArgumentException) {
            throw ApiException(0, "bad_url", "The server address isn't valid")
        }
        val requestBody = when {
            body != null -> body.toRequestBody(jsonType)
            method == "POST" || method == "PUT" || method == "PATCH" -> "{}".toRequestBody(jsonType)
            else -> null
        }
        builder.method(method, requestBody).header("Accept", "application/json")
        token()?.let { builder.header("Authorization", "Bearer $it") }

        client.newCall(builder.build()).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val err = runCatching { json.decodeFromString(ErrorBody.serializer(), text) }.getOrNull()
                throw ApiException(
                    status = res.code,
                    code = err?.error ?: "http_${res.code}",
                    message = err?.message ?: "Server error (${res.code})",
                    attemptsLeft = err?.attemptsLeft,
                    retryAfterSec = err?.retryAfterSec,
                )
            }
            json.decodeFromString(out, text)
        }
    }

    private fun <T> enc(s: KSerializer<T>, v: T): String = json.encodeToString(s, v)

    /** Wakes the server and opens the connection the login will reuse. */
    suspend fun warmUp() {
        call("GET", "/api/health?warm=1", ErrorBody.serializer())
    }

    suspend fun register(pin: String, deviceName: String) =
        call("POST", "/api/auth/register", RegisterResponse.serializer(),
            enc(RegisterRequest.serializer(), RegisterRequest(pin, deviceName)))

    suspend fun login(deviceId: String, deviceSecret: String, pin: String) =
        call("POST", "/api/auth/login", LoginResponse.serializer(),
            enc(LoginRequest.serializer(), LoginRequest(deviceId, deviceSecret, pin)))

    suspend fun changePin(current: String, new: String) =
        call("POST", "/api/auth/pin", LoginResponse.serializer(),
            enc(ChangePinRequest.serializer(), ChangePinRequest(current, new)))

    suspend fun home(month: YearMonth, today: LocalDate) =
        call("GET", "/api/home?month=$month&today=$today", HomeResponse.serializer())

    suspend fun insights(month: YearMonth, today: LocalDate) =
        call("GET", "/api/insights?month=$month&today=$today", Insights.serializer())

    suspend fun addExpense(e: NewExpense): Expense =
        call("POST", "/api/expenses", ExpenseEnvelope.serializer(), enc(NewExpense.serializer(), e)).expense

    suspend fun updateExpense(id: String, patch: ExpensePatch): Expense =
        call("PATCH", "/api/expenses/$id", ExpenseEnvelope.serializer(), enc(ExpensePatch.serializer(), patch)).expense

    suspend fun deleteExpense(id: String) {
        call("DELETE", "/api/expenses/$id", ErrorBody.serializer())
    }

    suspend fun setBudget(month: YearMonth, amount: Double) {
        call("PUT", "/api/budgets/$month", ErrorBody.serializer(), enc(BudgetRequest.serializer(), BudgetRequest(amount)))
    }

    suspend fun clearBudget(month: YearMonth) {
        call("DELETE", "/api/budgets/$month", ErrorBody.serializer())
    }

    suspend fun saveCategories(list: List<String>): List<String> =
        call("PUT", "/api/categories", CategoriesBody.serializer(), enc(CategoriesBody.serializer(), CategoriesBody(list))).categories
}
