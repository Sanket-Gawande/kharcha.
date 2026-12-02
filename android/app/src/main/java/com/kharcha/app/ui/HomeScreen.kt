package com.kharcha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.data.Expense
import com.kharcha.app.data.Summary
import java.time.LocalDate
import java.time.YearMonth

private sealed interface FeedRow {
    val key: String
    data class Header(val date: LocalDate, val total: Double) : FeedRow { override val key = "h-$date" }
    data class Item(val expense: Expense, val pending: Boolean) : FeedRow { override val key = "e-${expense.id}" }
}

private fun buildFeed(items: List<Expense>, pending: List<Expense>): List<FeedRow> {
    val all = (items.map { it to false } + pending.map { it to true })
        .sortedWith(compareBy({ it.first.date }, { it.first.createdAt }))
    val rows = mutableListOf<FeedRow>()
    all.groupBy { it.first.date }.forEach { (date, list) ->
        rows += FeedRow.Header(LocalDate.parse(date), list.sumOf { it.first.amount })
        list.forEach { (e, p) -> rows += FeedRow.Item(e, p) }
    }
    return rows.asReversed() // newest at the bottom with reverseLayout
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val k = K
    val haptics = rememberHaptics()
    val home = vm.home
    var showCategories by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var input by rememberSaveable { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) }

    val categories = vm.categories
    val catIndex = categories.indexOf(vm.category)

    Column(Modifier.fillMaxSize().background(k.ground).imePadding()) {
        Row(
            Modifier.statusBarsPadding().fillMaxWidth().height(60.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Wordmark(24)
            PillButton(
                "Insights", onClick = vm::openInsights, height = 44.dp, background = k.card,
                leading = { Icon(KIcons.Chart, null, Modifier.size(18.dp), tint = k.violetText) },
            )
        }

        BudgetCard(home?.summary, onEdit = { showBudget = true })

        val feed = remember(home?.items, vm.pending) { buildFeed(home?.items.orEmpty(), vm.pending) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (home == null) {
                Text(
                    if (vm.homeLoading) "Loading…" else "Couldn't load your spends. Tap to retry.",
                    style = jakarta(14.sp, FontWeight.SemiBold, k.sub),
                    modifier = Modifier.align(Alignment.Center).clickable(enabled = !vm.homeLoading) { vm.refreshHome() }.padding(16.dp),
                )
            } else if (feed.isEmpty()) {
                Welcome(Modifier.align(Alignment.BottomStart)) { input = it }
            } else {
                LazyColumn(
                    reverseLayout = true,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(feed, key = { it.key }) { row ->
                        when (row) {
                            is FeedRow.Header -> DaySeparator(row)
                            is FeedRow.Item -> Bubble(row.expense, categories, row.pending) { if (!row.pending) editing = row.expense }
                        }
                    }
                }
            }
        }

        // Composer
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(k.card)
                .drawBehind { drawLine(k.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    vm.category, onClick = { showCategories = true }, trailing = KIcons.ChevronDown,
                    leading = { Dot(k.categoryColor(catIndex), 10.dp) },
                )
                PillButton(
                    chipDate(vm.entryDate), onClick = { showDate = true }, trailing = KIcons.ChevronDown,
                    leading = { Icon(KIcons.Calendar, null, Modifier.size(15.dp), tint = k.violetText) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                fun send() {
                    val problem = vm.submit(input)
                    hint = problem
                    if (problem == null) {
                        haptics.confirm()
                        input = ""
                    } else {
                        haptics.reject()
                    }
                }
                Row(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(k.field)
                        .border(1.dp, k.line, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("₹", style = jakarta(18.sp, FontWeight.ExtraBold, k.violetText))
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it.take(240); hint = null },
                        singleLine = true,
                        textStyle = jakarta(16.sp, FontWeight.SemiBold, k.ink),
                        cursorBrush = SolidColor(k.violetText),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (input.isEmpty()) Text("250, lunch with team", style = jakarta(16.sp, FontWeight.SemiBold, k.sub))
                                inner()
                            }
                        },
                    )
                }
                IconCircle(KIcons.Send, "Add expense", onClick = { send() }, background = k.violet, tint = Color.White, size = 52.dp, iconSize = 22.dp)
            }
            hint?.let { Text(it, style = jakarta(12.sp, FontWeight.SemiBold, k.warnInk)) }
        }
    }

    if (showCategories) {
        CategorySheet(
            categories = categories,
            selected = vm.category,
            onPick = { haptics.tap(); vm.pickCategory(it); showCategories = false },
            onAdd = { vm.addCategory(it); showCategories = false },
            onDismiss = { showCategories = false },
        )
    }
    if (showBudget) {
        BudgetSheet(
            summary = home?.summary,
            onSave = { vm.setBudget(it); showBudget = false },
            onClear = { vm.clearBudget(); showBudget = false },
            onDismiss = { showBudget = false },
        )
    }
    if (showDate) {
        DateDialog(vm.entryDate, onPick = { vm.entryDate = it; showDate = false }, onDismiss = { showDate = false })
    }
    editing?.let { e ->
        EditSheet(
            expense = e,
            categories = categories,
            onSave = { amount, note, cat, date -> vm.updateExpense(e, amount, note, cat, date); editing = null },
            onDelete = { haptics.heavy(); vm.deleteExpense(e); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun BudgetCard(s: Summary?, onEdit: () -> Unit) {
    val k = K
    val month = s?.month?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: YearMonth.now()
    val budget = s?.budget
    val left = s?.left
    val over = left != null && left < 0
    val label = when {
        budget == null -> "Spent in ${monthName(month)}"
        over -> "Over budget in ${monthName(month)}"
        else -> "Left to spend in ${monthName(month)}"
    }
    val big = when {
        s == null -> "₹—"
        budget == null -> rupees(s.spent)
        over -> rupees(-left!!)
        else -> rupees(left ?: 0.0)
    }
    Column(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(k.violet)
            .drawBehind {
                drawCircle(k.circleA, 85.dp.toPx(), Offset(size.width - 25.dp.toPx(), (-5).dp.toPx()))
                drawCircle(k.circleB, 50.dp.toPx(), Offset(size.width - 120.dp.toPx(), 120.dp.toPx()))
            }
            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = jakarta(13.sp, FontWeight.SemiBold, k.onVioletMuted))
            Box(
                Modifier.padding(end = 0.dp).size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                    .clickable(role = Role.Button, onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) { Icon(KIcons.Pencil, "Edit budget", Modifier.size(15.dp), tint = Color.White) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(big, style = jakarta(34.sp, FontWeight.ExtraBold, Color.White, -0.03f), maxLines = 1)
            if (s?.perDay != null && s.daysLeft > 0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("${rupeesFloor(s.perDay)}/day", style = jakarta(15.sp, FontWeight.ExtraBold, Color.White))
                    Text("for ${s.daysLeft} day${if (s.daysLeft == 1) "" else "s"}", style = jakarta(12.sp, FontWeight.SemiBold, k.onVioletMuted))
                }
            }
        }
        val pct = ((s?.usedPct ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.25f))) {
            if (budget != null) {
                Box(Modifier.fillMaxWidth(if (over) 1f else pct).height(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (over) Color(0xFFFFB4B4) else Color.White))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                when {
                    s == null -> " "
                    budget == null -> "Tap the pencil to set a monthly budget"
                    else -> "${rupees(s.spent)} spent of ${rupees(budget)}"
                },
                style = jakarta(12.sp, FontWeight.SemiBold, Color.White), maxLines = 1,
            )
            if (s?.budgetSource == "carried" && s.budgetFromMonth != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(KIcons.Carry, null, Modifier.size(12.dp), tint = k.onVioletMuted)
                    val from = runCatching { shortMonth(YearMonth.parse(s.budgetFromMonth)) }.getOrDefault(s.budgetFromMonth)
                    Text("Carried from $from", style = jakarta(12.sp, FontWeight.SemiBold, k.onVioletMuted), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DaySeparator(row: FeedRow.Header) {
    val k = K
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
        Text(
            "${dayHeading(row.date)} · ${rupees(row.total)}",
            style = jakarta(12.sp, FontWeight.Bold, k.sub2),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(k.pill).padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun Bubble(e: Expense, categories: List<String>, pending: Boolean, onClick: () -> Unit) {
    val k = K
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier
                .width(270.dp)
                .alpha(if (pending) 0.55f else 1f)
                .clip(shape)
                .background(k.card)
                .border(1.dp, k.line, shape)
                .clickable(enabled = !pending, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    e.note.ifBlank { e.category },
                    style = jakarta(15.sp, FontWeight.SemiBold, k.ink),
                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(rupees(e.amount), style = jakarta(15.sp, FontWeight.ExtraBold, k.ink), maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Dot(k.categoryColor(categories.indexOf(e.category)))
                val time = timeOf(e.createdAt)
                Text(
                    if (pending) "${e.category} · saving…" else if (time.isNotEmpty()) "${e.category} · $time" else e.category,
                    style = jakarta(12.sp, FontWeight.SemiBold, k.sub),
                )
            }
        }
    }
}

@Composable
private fun Welcome(modifier: Modifier, onExample: (String) -> Unit) {
    val k = K
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp)
    Column(
        modifier.padding(16.dp).width(290.dp).clip(shape).background(k.card).border(1.dp, k.line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Add a spend like a message", style = jakarta(16.sp, FontWeight.ExtraBold, k.ink))
        Text(
            "Type the amount, a comma, then a note. Pick the category and date with the chips. Type budget 30000 to set this month's budget.",
            style = jakarta(14.sp, FontWeight.Medium, k.sub2),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("250, lunch", "budget 30000").forEach { ex ->
                Text(
                    ex, style = jakarta(13.sp, FontWeight.Bold, k.violetText),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(k.selectedBg)
                        .clickable { onExample(ex) }.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}
