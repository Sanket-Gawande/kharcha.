package com.kharcha.app.ui

import android.app.Application
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kharcha.app.BuildConfig
import com.kharcha.app.data.Api
import com.kharcha.app.data.ApiException
import com.kharcha.app.data.Biometrics
import com.kharcha.app.data.Expense
import com.kharcha.app.data.ExpensePatch
import com.kharcha.app.data.HomeResponse
import com.kharcha.app.data.Insights
import com.kharcha.app.data.NewExpense
import com.kharcha.app.data.SecureStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.util.UUID

enum class Screen { Setup, Lock, Home, Insights }

data class Toast(val text: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val store = SecureStore(app)
    private var token: String? = null
    private val api = Api(BuildConfig.API_URL, { token })

    var screen by mutableStateOf(if (store.device() == null) Screen.Setup else Screen.Lock)
        private set
    var busy by mutableStateOf(false)
        private set
    var setupError by mutableStateOf<String?>(null)
        private set
    /** Bumped on every setup failure so the PIN screen can shake and clear. */
    var setupErrorTick by mutableStateOf(0)
        private set
    /** The server already has an account, so this phone must enter that PIN. */
    var setupExisting by mutableStateOf(false)
        private set
    var setupBioOffer by mutableStateOf(false)
        private set
    var lockError by mutableStateOf<String?>(null)
        private set

    var home by mutableStateOf<HomeResponse?>(null)
        private set
    var pending by mutableStateOf<List<Expense>>(emptyList())
        private set
    var homeLoading by mutableStateOf(false)
        private set

    var insights by mutableStateOf<Insights?>(null)
        private set
    var insightsMonth by mutableStateOf(YearMonth.now())
        private set
    var insightsLoading by mutableStateOf(false)
        private set

    var category by mutableStateOf(store.lastCategory ?: "Food")
        private set
    var entryDate by mutableStateOf(LocalDate.now())

    var toast by mutableStateOf<Toast?>(null)
    var offerBiometric by mutableStateOf(false)
        private set

    private var lastPin: String? = null
    private var backgroundedAt = 0L
    private var insightsJob: Job? = null

    val biometricReady: Boolean
        get() = store.biometricEnabled && Biometrics.available(getApplication())

    val categories: List<String> get() = home?.categories ?: listOf("Food", "Groceries", "Travel", "Shopping", "Bills", "Health", "Fun", "Other")

    // ---- Lifecycle: lock again after a minute in the background ----

    fun onBackground() {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    fun onForeground() {
        if (token != null && backgroundedAt > 0 && SystemClock.elapsedRealtime() - backgroundedAt > 60_000) lock()
        backgroundedAt = 0
    }

    fun lock() {
        token = null
        home = null
        insights = null
        pending = emptyList()
        lockError = null
        setupBioOffer = false
        screen = if (store.device() == null) Screen.Setup else Screen.Lock
    }

    // ---- Setup & unlock ----

    fun setupMismatch() = failSetup("PINs didn't match. Try again.")

    fun clearSetupError() {
        setupError = null
    }

    private fun failSetup(message: String) {
        setupError = message
        setupErrorTick++
    }

    fun register(pin: String) {
        if (busy || !pin.matches(Regex("\\d{6}"))) return
        busy = true
        setupError = null
        viewModelScope.launch {
            try {
                val name = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android phone" }.take(60)
                val reg = api.register(pin, name)
                store.saveDevice(reg.deviceId, reg.deviceSecret)
                signIn(pin, fromSetup = true)
            } catch (e: ApiException) {
                when (e.code) {
                    "wrong_pin" ->
                        if (!setupExisting) {
                            setupExisting = true
                            failSetup("You already have an account. Enter its PIN.")
                        } else {
                            failSetup("Wrong PIN" + (e.attemptsLeft?.let { " · $it tries left" } ?: ""))
                        }
                    "locked" -> failSetup("Too many tries. Wait ${waitText(e.retryAfterSec)} and try again.")
                    else -> failSetup(e.message)
                }
            } catch (e: IOException) {
                failSetup("Can't reach the server. Check your connection.")
            } finally {
                busy = false
            }
        }
    }

    fun warmUp() {
        viewModelScope.launch { runCatching { api.warmUp() } }
    }

    fun unlockWithPin(pin: String) {
        if (busy) return
        busy = true
        lockError = null
        viewModelScope.launch {
            try {
                signIn(pin)
            } catch (e: ApiException) {
                when (e.code) {
                    "wrong_pin" -> {
                        if (store.biometricPin() == pin) store.disableBiometric()
                        lockError = "Wrong PIN" + (e.attemptsLeft?.let { " · $it tries left" } ?: "")
                    }
                    "locked" -> lockError = "Too many tries. Try again in ${waitText(e.retryAfterSec)}."
                    "invalid_device" -> {
                        store.clearDevice()
                        screen = Screen.Setup
                        setupError = "This phone was signed out. Set it up again."
                    }
                    else -> lockError = e.message
                }
            } catch (e: IOException) {
                lockError = "Can't reach the server. Check your connection."
            } finally {
                busy = false
            }
        }
    }

    fun unlockWithBiometric() {
        store.biometricPin()?.let(::unlockWithPin)
    }

    private suspend fun signIn(pin: String, fromSetup: Boolean = false) {
        val (id, secret) = store.device() ?: throw ApiException(401, "invalid_device", "Not set up")
        val res = api.login(id, secret, pin)
        token = res.token
        lastPin = pin
        if (store.biometricEnabled && store.biometricPin() != pin) store.enableBiometric(pin)
        val canOffer = !store.biometricEnabled && !store.biometricOffered && Biometrics.available(getApplication())
        setupError = null
        setupExisting = false
        if (fromSetup && canOffer) {
            setupBioOffer = true
        } else {
            offerBiometric = canOffer
            screen = Screen.Home
        }
        refreshHome()
    }

    fun answerSetupBiometric(enable: Boolean) {
        if (enable) lastPin?.let(store::enableBiometric)
        store.biometricOffered = true
        setupBioOffer = false
        screen = Screen.Home
    }

    fun answerBiometricOffer(enable: Boolean) {
        if (enable) lastPin?.let(store::enableBiometric)
        store.biometricOffered = true
        offerBiometric = false
    }

    // ---- Home ----

    fun refreshHome() {
        launchSafe {
            homeLoading = true
            try {
                val res = api.home(YearMonth.now(), LocalDate.now())
                home = res
                if (category !in res.categories && res.categories.isNotEmpty()) category = res.categories.first()
            } finally {
                homeLoading = false
            }
        }
    }

    fun pickCategory(name: String) {
        category = name
        store.lastCategory = name
    }

    /** Returns true when the text was understood (so the input can be cleared). */
    fun submit(text: String): String? {
        return when (val e = parseEntry(text)) {
            is Entry.Invalid -> e.reason
            is Entry.Budget -> {
                setBudget(e.amount)
                null
            }
            is Entry.Spend -> {
                val cat = matchCategory(e.categoryHint, categories) ?: category
                addExpense(e.amount, e.note, cat, entryDate)
                entryDate = LocalDate.now()
                null
            }
        }
    }

    private fun addExpense(amount: Double, note: String, cat: String, date: LocalDate) {
        val draft = Expense(
            id = UUID.randomUUID().toString(),
            date = date.toString(),
            amount = amount,
            category = cat,
            note = note,
            createdAt = OffsetDateTime.now().toString(),
        )
        pending = pending + draft
        viewModelScope.launch {
            try {
                api.addExpense(NewExpense(draft.id, draft.amount, draft.category, draft.note, draft.date))
                if (YearMonth.from(date) != YearMonth.now()) {
                    toast = Toast("Added to ${monthName(YearMonth.from(date))}")
                }
                reloadAfterChange()
            } catch (e: Exception) {
                toast = Toast(errorText(e), "Retry") { addExpense(amount, note, cat, date) }
                if (e is ApiException && e.status == 401) lock()
            } finally {
                pending = pending.filterNot { it.id == draft.id }
            }
        }
    }

    fun updateExpense(e: Expense, amount: Double, note: String, cat: String, date: LocalDate) {
        launchSafe {
            api.updateExpense(e.id, ExpensePatch(amount = amount, note = note, category = cat, date = date.toString()))
            reloadAfterChange()
        }
    }

    fun deleteExpense(e: Expense) {
        launchSafe {
            api.deleteExpense(e.id)
            reloadAfterChange()
            toast = Toast("Deleted ${rupees(e.amount)}", "Undo") {
                launchSafe {
                    api.addExpense(NewExpense(e.id, e.amount, e.category, e.note, e.date))
                    reloadAfterChange()
                }
            }
        }
    }

    fun setBudget(amount: Double) {
        launchSafe {
            api.setBudget(YearMonth.now(), amount)
            toast = Toast("${monthName(YearMonth.now())} budget set to ${rupees(amount)}")
            reloadAfterChange()
        }
    }

    fun clearBudget() {
        launchSafe {
            api.clearBudget(YearMonth.now())
            reloadAfterChange()
        }
    }

    fun addCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || categories.any { it.equals(clean, ignoreCase = true) }) return
        launchSafe {
            val saved = api.saveCategories(categories + clean)
            home = home?.copy(categories = saved)
            pickCategory(clean)
        }
    }

    private suspend fun reloadAfterChange() {
        home = api.home(YearMonth.now(), LocalDate.now())
        if (screen == Screen.Insights) loadInsights(insightsMonth)
    }

    // ---- Insights ----

    fun openInsights() {
        screen = Screen.Insights
        loadInsights(YearMonth.now())
    }

    fun closeInsights() {
        screen = Screen.Home
    }

    fun shiftInsightsMonth(delta: Long) {
        val next = insightsMonth.plusMonths(delta)
        if (next.isAfter(YearMonth.now())) return
        loadInsights(next)
    }

    private fun loadInsights(month: YearMonth) {
        insightsMonth = month
        insightsJob?.cancel()
        insightsJob = launchSafe {
            insightsLoading = true
            try {
                insights = api.insights(month, LocalDate.now())
            } finally {
                insightsLoading = false
            }
        }
    }

    // ---- Helpers ----

    private fun launchSafe(block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: ApiException) {
            if (e.status == 401) {
                if (e.code == "invalid_device") store.clearDevice()
                lock()
            } else {
                toast = Toast(e.message)
            }
        } catch (e: IOException) {
            toast = Toast("Can't reach the server. Check your connection.")
        }
    }

    private fun errorText(e: Exception) = when (e) {
        is ApiException -> e.message
        is IOException -> "Couldn't save — no connection"
        else -> "Something went wrong"
    }

    private fun waitText(sec: Int?): String {
        val s = sec ?: 60
        return if (s < 90) "$s seconds" else if (s < 5400) "${(s + 59) / 60} minutes" else "${(s + 3599) / 3600} hours"
    }
}
