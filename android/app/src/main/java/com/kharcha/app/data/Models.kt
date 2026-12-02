package com.kharcha.app.data

import kotlinx.serialization.Serializable

@Serializable
data class Expense(
    val id: String,
    val date: String,
    val amount: Double,
    val category: String,
    val note: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class Summary(
    val month: String,
    val budget: Double? = null,
    val budgetSource: String = "none",
    val budgetFromMonth: String? = null,
    val spent: Double = 0.0,
    val left: Double? = null,
    val perDay: Double? = null,
    val usedPct: Double? = null,
    val daysInMonth: Int = 30,
    val dayOfMonth: Int = 0,
    val daysLeft: Int = 0,
    val state: String = "current",
)

@Serializable
data class HomeResponse(
    val summary: Summary,
    val items: List<Expense> = emptyList(),
    val categories: List<String> = emptyList(),
)

@Serializable
data class CategoryStat(
    val category: String,
    val total: Double,
    val count: Int,
    val share: Double,
    val average: Double,
)

@Serializable
data class DayPoint(val day: Int, val spent: Double, val total: Double)

@Serializable
data class Pace(
    val expectedByToday: Double,
    val underBy: Double,
    val projectedMonthTotal: Double,
    val projectedLeft: Double,
)

@Serializable
data class TrendPoint(val month: String, val spent: Double, val budget: Double? = null, val over: Double = 0.0)

@Serializable
data class Insights(
    val month: String,
    val budget: Double? = null,
    val budgetSource: String = "none",
    val budgetFromMonth: String? = null,
    val spent: Double = 0.0,
    val left: Double? = null,
    val perDay: Double? = null,
    val daysInMonth: Int = 30,
    val dayOfMonth: Int = 0,
    val daysLeft: Int = 0,
    val state: String = "current",
    val count: Int = 0,
    val dailyAverage: Double = 0.0,
    val byCategory: List<CategoryStat> = emptyList(),
    val cumulative: List<DayPoint> = emptyList(),
    val pace: Pace? = null,
    val top: List<Expense> = emptyList(),
    val trend: List<TrendPoint> = emptyList(),
)

// ---- Requests / responses ----

@Serializable data class RegisterRequest(val pin: String, val deviceName: String)
@Serializable data class RegisterResponse(val deviceId: String, val deviceSecret: String, val isNewOwner: Boolean = false)
@Serializable data class LoginRequest(val deviceId: String, val deviceSecret: String, val pin: String)
@Serializable data class LoginResponse(val token: String, val expiresAt: String)
@Serializable data class NewExpense(val id: String, val amount: Double, val category: String, val note: String, val date: String)
@Serializable data class ExpensePatch(val amount: Double? = null, val category: String? = null, val note: String? = null, val date: String? = null)
@Serializable data class ExpenseEnvelope(val expense: Expense)
@Serializable data class BudgetRequest(val amount: Double)
@Serializable data class CategoriesBody(val categories: List<String>)
@Serializable data class ChangePinRequest(val currentPin: String, val newPin: String)

@Serializable
data class ErrorBody(
    val error: String = "error",
    val message: String = "Something went wrong",
    val attemptsLeft: Int? = null,
    val retryAfterSec: Int? = null,
)
