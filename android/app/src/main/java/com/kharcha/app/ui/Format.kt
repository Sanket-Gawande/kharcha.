package com.kharcha.app.ui

import java.text.NumberFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val IN = Locale.forLanguageTag("en-IN")

/** ₹12,640 — Indian grouping (₹1,25,000), decimals only when needed. */
fun rupees(v: Double): String {
    val whole = abs(v - v.roundToLong()) < 0.005
    val nf = NumberFormat.getNumberInstance(IN).apply {
        minimumFractionDigits = if (whole) 0 else 2
        maximumFractionDigits = if (whole) 0 else 2
    }
    return (if (v < 0) "-₹" else "₹") + nf.format(abs(v))
}

/** Whole rupees, rounded down: for "per day" style figures. */
fun rupeesFloor(v: Double): String = rupees(kotlin.math.floor(v))

/** Short form for chart labels: 640, 12.6K, 1.2L. */
fun short(v: Double): String = when {
    v >= 100_000 -> trim(v / 100_000) + "L"
    v >= 1_000 -> trim(v / 1_000) + "K"
    else -> v.roundToLong().toString()
}

private fun trim(v: Double): String {
    val s = String.format(Locale.US, "%.1f", v)
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

fun monthName(m: YearMonth, full: Boolean = true): String =
    m.month.getDisplayName(if (full) TextStyle.FULL else TextStyle.SHORT, IN)

fun shortMonth(m: YearMonth): String = m.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

private val dayLabel = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
private val dayShort = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

fun dayHeading(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(dayLabel)
}

fun chipDate(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(dayShort)
}

fun shortDate(date: String): String = runCatching { LocalDate.parse(date).format(dayShort) }.getOrDefault(date)

fun timeOf(iso: String): String = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(timeFmt).lowercase()
}.getOrDefault("")

fun roundTo(v: Double, step: Int): Double = (v / step).roundToLong() * step.toDouble()
