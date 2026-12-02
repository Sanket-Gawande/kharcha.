package com.kharcha.app.ui

/**
 * Reads what's typed in the chat box:
 *   "250, lunch with team"   → ₹250, note "lunch with team"
 *   "1,200 groceries #groc"  → ₹1,200, note "groceries", category starting with "groc"
 *   "lunch 250"              → amount at the end works too
 *   "budget 30000"           → set this month's budget
 */
sealed interface Entry {
    data class Spend(val amount: Double, val note: String, val categoryHint: String?) : Entry
    data class Budget(val amount: Double) : Entry
    data class Invalid(val reason: String) : Entry
}

private val BUDGET = Regex("""^\s*(?:budget|b)\s+₹?\s*((?:\d{1,3}(?:,\d{2,3})+|\d+)(?:\.\d{1,2})?)\s*$""", RegexOption.IGNORE_CASE)
private val LEADING = Regex("""^\s*₹?\s*((?:\d{1,3}(?:,\d{2,3})+|\d+)(?:\.\d{1,2})?)(?=$|[\s,;:\-])\s*[,;:\-]?\s*(.*)$""")
private val TRAILING = Regex("""^(.*?)[\s,]+₹?\s*(\d+(?:\.\d{1,2})?)\s*$""")
private val HASHTAG = Regex("""#(\w+)""")

fun parseEntry(raw: String): Entry {
    val text = raw.trim()
    if (text.isEmpty()) return Entry.Invalid("Type an amount, like 250, lunch")

    BUDGET.matchEntire(text)?.let { m ->
        val amount = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return Entry.Invalid("Budget amount isn't a number")
        return if (amount > 0) Entry.Budget(amount) else Entry.Invalid("Budget must be more than ₹0")
    }

    var amountText: String? = null
    var rest = ""
    LEADING.matchEntire(text)?.let {
        amountText = it.groupValues[1]
        rest = it.groupValues[2]
    } ?: TRAILING.matchEntire(text)?.let {
        amountText = it.groupValues[2]
        rest = it.groupValues[1]
    }
    val amount = amountText?.replace(",", "")?.toDoubleOrNull()
        ?: return Entry.Invalid("Start with the amount, like 250, lunch")
    if (amount <= 0) return Entry.Invalid("Amount must be more than ₹0")
    if (amount > 10_000_000) return Entry.Invalid("That amount looks too large")

    val hint = HASHTAG.find(rest)?.groupValues?.get(1)
    val note = rest.replace(HASHTAG, "").replace(Regex("\\s+"), " ").trim().trim(',', ';', '-').trim()
    if (note.length > 200) return Entry.Invalid("Keep the note under 200 characters")
    return Entry.Spend(amount, note, hint)
}

/** Picks the category a #hashtag points to (case-insensitive prefix match). */
fun matchCategory(hint: String?, categories: List<String>): String? {
    if (hint.isNullOrBlank()) return null
    val h = hint.lowercase()
    return categories.firstOrNull { it.lowercase() == h } ?: categories.firstOrNull { it.lowercase().startsWith(h) }
}
