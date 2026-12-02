package com.kharcha.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.data.Insights
import java.time.YearMonth

@Composable
fun InsightsScreen(vm: AppViewModel) {
    val k = K
    BackHandler(onBack = vm::closeInsights)
    val ins = vm.insights?.takeIf { it.month == vm.insightsMonth.toString() }
    val month = vm.insightsMonth
    val canNext = month.isBefore(YearMonth.now())

    Column(
        Modifier
            .fillMaxSize()
            .background(k.ground)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconCircle(KIcons.Back, "Back to home", onClick = vm::closeInsights, background = k.card, tint = k.ink, border = k.line)
            Text("Insights", style = jakarta(22.sp, FontWeight.ExtraBold, k.ink, -0.02f), modifier = Modifier.weight(1f))
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(k.card).border(1.dp, k.line, RoundedCornerShape(22.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 36.dp, height = 44.dp).clickable(role = Role.Button) { vm.shiftInsightsMonth(-1) }, contentAlignment = Alignment.Center) {
                    Icon(KIcons.Prev, "Previous month", Modifier.size(16.dp), tint = k.sub)
                }
                Text("${shortMonth(month)} ${month.year}", style = jakarta(14.sp, FontWeight.Bold, k.ink))
                Box(Modifier.size(width = 36.dp, height = 44.dp).clickable(enabled = canNext, role = Role.Button) { vm.shiftInsightsMonth(1) }, contentAlignment = Alignment.Center) {
                    Icon(KIcons.Next, "Next month", Modifier.size(16.dp), tint = if (canNext) k.sub else k.dashed)
                }
            }
        }

        if (ins == null) {
            Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                Text(if (vm.insightsLoading) "Crunching your numbers…" else "Couldn't load insights", style = jakarta(14.sp, FontWeight.SemiBold, k.sub))
            }
            return@Column
        }

        Column(Modifier.alpha(if (vm.insightsLoading) 0.6f else 1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Finding(ins, month)
            Tiles(ins)
            WhereItWent(ins, vm.categories, month)
            if (ins.budget != null && ins.dayOfMonth > 0) {
                Section("Spending pace", "Total spent so far vs. an even spread of ${rupees(ins.budget)} across ${monthName(month)}") {
                    PaceChart(ins, k)
                }
            }
            Trend(ins)
            if (ins.top.isNotEmpty()) BiggestSpends(ins, vm.categories)
        }
    }
}

@Composable
private fun Finding(ins: Insights, month: YearMonth) {
    val k = K
    val pace = ins.pace
    val budget = ins.budget
    val good: Boolean?
    val headline: String
    val sub: String
    when {
        ins.count == 0 -> {
            good = null; headline = "Nothing spent yet"; sub = "Spends you add for ${monthName(month)} will show up here."
        }
        budget == null -> {
            good = null; headline = "${rupees(ins.spent)} spent"
            sub = "Set a budget from Home to see your pace and what's left."
        }
        ins.state == "past" -> {
            val diff = budget - ins.spent
            val ok = diff >= 0
            good = ok
            headline = if (ok) "${rupees(diff)} under budget" else "${rupees(-diff)} over budget"
            sub = "${monthName(month)} closed at ${rupees(ins.spent)} of ${rupees(budget)}."
        }
        pace != null -> {
            val ok = pace.underBy >= 0
            good = ok
            headline = if (ok) "${rupees(pace.underBy)} under your budget pace" else "${rupees(-pace.underBy)} over your budget pace"
            val near = rupees(roundTo(pace.projectedMonthTotal, 100))
            sub = "Day ${ins.dayOfMonth} of ${ins.daysInMonth}. At this rate ${monthName(month)} ends near $near, " +
                if (pace.projectedLeft >= 0) "inside your ${rupees(budget)} budget." else "${rupees(roundTo(-pace.projectedLeft, 100))} over your ${rupees(budget)} budget."
        }
        else -> {
            good = null; headline = "${rupees(ins.spent)} spent"; sub = ""
        }
    }
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (good != null) {
            Row(
                Modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(if (good) k.okBg else k.warnBg).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val ink = if (good) k.okInk else k.warnInk
                Icon(if (good) KIcons.Check else KIcons.Alert, null, Modifier.size(13.dp), tint = ink)
                Text(if (good) "On track" else "Over pace", style = jakarta(12.sp, FontWeight.Bold, ink))
            }
        }
        Text(headline, style = jakarta(30.sp, FontWeight.ExtraBold, k.ink, -0.03f).copy(lineHeight = 33.sp))
        if (sub.isNotEmpty()) Text(sub, style = jakarta(15.sp, FontWeight.Medium, k.sub2).copy(lineHeight = 22.sp))
    }
}

@Composable
private fun Tiles(ins: Insights) {
    val k = K
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile("Spent", rupees(ins.spent), k.card, k.ink, k.sub, Modifier.weight(1f), border = true)
        Tile("Daily average", rupees(ins.dailyAverage.let { kotlin.math.round(it) }), k.card, k.ink, k.sub, Modifier.weight(1f), border = true)
        Tile(
            if ((ins.left ?: 0.0) < 0) "Over" else "Left",
            ins.left?.let { rupees(kotlin.math.abs(it)) } ?: "—",
            k.violet, Color.White, k.onVioletMuted, Modifier.weight(1f),
        )
    }
}

@Composable
private fun Tile(label: String, value: String, bg: Color, ink: Color, sub: Color, modifier: Modifier, border: Boolean = false) {
    val k = K
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(bg).then(if (border) Modifier.border(1.dp, k.line, shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = jakarta(12.sp, FontWeight.SemiBold, sub), maxLines = 1)
        Text(value, style = jakarta(if (value.length > 8) 16.sp else 19.sp, FontWeight.ExtraBold, ink, -0.02f), maxLines = 1)
    }
}

@Composable
private fun Section(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    val k = K
    Column(
        Modifier.fillMaxWidth().kCard(k).padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = jakarta(18.sp, FontWeight.ExtraBold, k.ink))
        if (subtitle != null) Text(subtitle, style = jakarta(13.sp, FontWeight.Medium, k.sub), modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

@Composable
private fun WhereItWent(ins: Insights, categories: List<String>, month: YearMonth) {
    val k = K
    Section("Where it went") {
        if (ins.byCategory.isEmpty()) {
            Text("No spends in ${monthName(month)}.", style = jakarta(14.sp, FontWeight.Medium, k.sub))
            return@Section
        }
        val colorOf = { name: String -> k.categoryColor(categories.indexOf(name)) }
        // Donut slices in category order so each colour always means the same category.
        val ordered = ins.byCategory.sortedBy { categories.indexOf(it.category).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Donut(ordered.map { colorOf(it.category) to it.total })
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(rupees(ins.spent), style = jakarta(if (ins.spent >= 100_000) 15.sp else 18.sp, FontWeight.ExtraBold, k.ink))
                    Text("spent", style = jakarta(12.sp, FontWeight.SemiBold, k.sub))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val top = ins.byCategory.first()
                val bodyStyle = jakarta(14.sp, FontWeight.Medium, k.sub2).copy(lineHeight = 20.sp)
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = k.ink)) { append(top.category) }
                    append(" is your biggest slice at ${top.share.toInt()}%.")
                }, style = bodyStyle)
                val frequent = ins.byCategory.maxByOrNull { it.count }
                if (frequent != null && frequent.count > 1) {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = k.ink)) { append(frequent.category) }
                        append(" is the most frequent: ${frequent.count} spends, ${rupees(kotlin.math.round(frequent.average))} each on average.")
                    }, style = bodyStyle)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val max = ins.byCategory.maxOf { it.total }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ins.byCategory.forEach { c ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Dot(colorOf(c.category), 10.dp)
                        Text(buildAnnotatedString {
                            append(c.category)
                            withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = k.sub)) {
                                append(" · ${c.count} spend${if (c.count == 1) "" else "s"}")
                            }
                        }, style = jakarta(15.sp, FontWeight.Bold, k.ink), modifier = Modifier.weight(1f), maxLines = 1)
                        Text(rupees(c.total), style = jakarta(15.sp, FontWeight.ExtraBold, k.ink))
                        Text("${kotlin.math.round(c.share).toInt()}%", style = jakarta(13.sp, FontWeight.SemiBold, k.sub), modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    }
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(k.track)) {
                        Box(Modifier.fillMaxWidth((c.total / max).toFloat().coerceIn(0.02f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(colorOf(c.category)))
                    }
                }
            }
        }
    }
}

@Composable
private fun Trend(ins: Insights) {
    val k = K
    var selected by remember(ins.month) { mutableStateOf<Int?>(null) }
    Section("Last 6 months") {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(k.violetChart))
                Text("Spent", style = jakarta(12.sp, FontWeight.SemiBold, k.sub2))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(width = 14.dp, height = 2.dp).background(k.budgetTick))
                Text("Budget", style = jakarta(12.sp, FontWeight.SemiBold, k.sub2))
            }
        }
        TrendChart(ins.trend, k, selected, onSelect = { selected = if (selected == it) null else it })
        val caption = selected?.let { i ->
            val p = ins.trend[i]
            val m = runCatching { monthName(YearMonth.parse(p.month)) }.getOrDefault(p.month)
            when {
                p.budget == null -> "$m: ${rupees(p.spent)} spent, no budget."
                p.over > 0 -> "$m: ${rupees(p.spent)} of ${rupees(p.budget)}, over by ${rupees(p.over)}."
                else -> "$m: ${rupees(p.spent)} of ${rupees(p.budget)}, ${rupees(p.budget - p.spent)} to spare."
            }
        } ?: run {
            val overs = ins.trend.dropLast(1).filter { it.over > 0 }
            val nowText = "${monthName(YearMonth.parse(ins.month))} so far is ${rupees(ins.spent)}."
            when (overs.size) {
                0 -> "No month went over budget. $nowText"
                else -> "Over budget ${if (overs.size == 1) "once" else "${overs.size} times"}: " +
                    overs.joinToString(" and ") { "${shortMonth(YearMonth.parse(it.month))} by ${rupees(it.over)}" } + ". $nowText"
            }
        }
        Text(caption, style = jakarta(13.sp, FontWeight.Medium, k.sub2).copy(lineHeight = 20.sp), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun BiggestSpends(ins: Insights, categories: List<String>) {
    val k = K
    Section("Biggest spends") {
        ins.top.forEachIndexed { i, e ->
            val color = k.categoryColor(categories.indexOf(e.category))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Dot(color, 12.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(e.note.ifBlank { e.category }, style = jakarta(15.sp, FontWeight.Bold, k.ink), maxLines = 1)
                    Text("${e.category} · ${shortDate(e.date)}", style = jakarta(12.sp, FontWeight.SemiBold, k.sub))
                }
                Text(rupees(e.amount), style = jakarta(15.sp, FontWeight.ExtraBold, k.ink))
            }
            if (i < ins.top.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(k.track))
        }
    }
}
