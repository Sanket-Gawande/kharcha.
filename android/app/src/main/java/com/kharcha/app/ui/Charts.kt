package com.kharcha.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.data.Insights
import com.kharcha.app.data.TrendPoint
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Round axis: returns (step, top) so ticks are 0, step, … top (3–5 ticks). */
private fun niceAxis(maxValue: Double): Pair<Double, Double> {
    if (maxValue <= 0) return 1000.0 to 3000.0
    val raw = maxValue / 3
    val mag = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.first { it >= raw }
    return step to ceil(maxValue / step) * step
}

private fun DrawScope.label(
    tm: TextMeasurer, text: String, style: TextStyle, x: Float, y: Float,
    alignX: Float = 0f, alignY: Float = 0f,
) {
    val layout = tm.measure(text, style)
    drawText(layout, topLeft = Offset(x - layout.size.width * alignX, y - layout.size.height * alignY))
}

private fun DrawScope.tooltip(tm: TextMeasurer, text: String, x: Float, ink: Color, bg: Color) {
    val style = TextStyle(fontFamily = Jakarta, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = bg)
    val layout = tm.measure(text, style)
    val padX = 8.dp.toPx(); val padY = 5.dp.toPx()
    val w = layout.size.width + padX * 2; val h = layout.size.height + padY * 2
    val left = (x - w / 2).coerceIn(0f, size.width - w)
    drawRoundRect(ink, Offset(left, 0f), Size(w, h), CornerRadius(8.dp.toPx()))
    drawText(layout, topLeft = Offset(left + padX, padY))
}

/** Donut of spending by category, in the user's category order (colour follows the category). */
@Composable
fun Donut(slices: List<Pair<Color, Double>>, modifier: Modifier = Modifier) {
    Canvas(modifier.size(150.dp)) {
        val stroke = 20.dp.toPx()
        val total = slices.sumOf { it.second }
        if (total <= 0) {
            drawCircle(Color.Gray.copy(alpha = 0.2f), radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            return@Canvas
        }
        val gap = if (slices.count { it.second > 0 } > 1) 1.6f else 0f
        val d = size.minDimension - stroke
        var start = -90f
        slices.filter { it.second > 0 }.forEach { (color, v) ->
            val sweep = (360.0 * v / total).toFloat()
            drawArc(
                color = color,
                startAngle = start + gap / 2,
                sweepAngle = max(sweep - gap, 0.5f),
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(d, d),
                style = Stroke(stroke),
            )
            start += sweep
        }
    }
}

/** Running total for the month against an even spread of the budget. Tap or drag to read a day. */
@Composable
fun PaceChart(ins: Insights, k: KColors, modifier: Modifier = Modifier) {
    val budget = ins.budget ?: return
    val tm = rememberTextMeasurer()
    val dim = ins.daysInMonth
    val upto = when (ins.state) { "current" -> ins.dayOfMonth; "past" -> dim; else -> 0 }
    val points = ins.cumulative.take(upto)
    val (step, top) = niceAxis(max(budget, points.lastOrNull()?.total ?: 0.0))
    val month = runCatching { YearMonth.parse(ins.month) }.getOrNull()
    val mon = month?.let(::shortMonth) ?: ""
    var selected by remember(ins) { mutableStateOf<Int?>(null) }

    val axis = TextStyle(fontFamily = Jakarta, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = k.sub)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(190.dp)
            .pointerInput(ins) {
                val l = 36.dp.toPx(); val r = 8.dp.toPx()
                fun dayAt(x: Float) = (((x - l) / (size.width - l - r)) * dim).roundToInt().coerceIn(1, max(upto, 1))
                detectTapGestures { selected = if (upto > 0) dayAt(it.x) else null }
            }
            .pointerInput(ins) {
                val l = 36.dp.toPx(); val r = 8.dp.toPx()
                fun dayAt(x: Float) = (((x - l) / (size.width - l - r)) * dim).roundToInt().coerceIn(1, max(upto, 1))
                detectHorizontalDragGestures { change, _ -> if (upto > 0) selected = dayAt(change.position.x) }
            },
    ) {
        val l = 36.dp.toPx(); val r = 8.dp.toPx(); val t = 16.dp.toPx(); val b = 24.dp.toPx()
        val pw = size.width - l - r; val ph = size.height - t - b
        fun x(d: Double) = l + (pw * d / dim).toFloat()
        fun y(v: Double) = t + (ph * (1 - v / top)).toFloat()

        // Grid + y labels
        var v = 0.0
        while (v <= top + 0.001) {
            val yy = y(v)
            drawLine(if (v == 0.0) k.dashed else k.grid, Offset(l, yy), Offset(size.width - r, yy), 1.dp.toPx())
            label(tm, if (v == 0.0) "0" else short(v), axis, l - 6.dp.toPx(), yy, alignX = 1f, alignY = 0.5f)
            v += step
        }
        // X labels
        val ly = size.height - 2.dp.toPx()
        label(tm, "1 $mon", axis, x(1.0), ly, alignX = 0.2f, alignY = 1f)
        label(tm, "15", axis, x(15.0), ly, alignX = 0.5f, alignY = 1f)
        label(tm, "$dim", axis, x(dim.toDouble()), ly, alignX = 1f, alignY = 1f)

        // Even-pace line
        drawLine(k.paceLine, Offset(x(0.0), y(0.0)), Offset(x(dim.toDouble()), y(budget)), 1.5.dp.toPx(), cap = StrokeCap.Round)
        val px = dim * 0.78
        val paceLabelAbove = upto > dim * 0.6
        label(tm, "even pace", axis, x(px) + 4.dp.toPx(), y(budget * px / dim) + if (paceLabelAbove) -6.dp.toPx() else 8.dp.toPx(),
            alignY = if (paceLabelAbove) 1f else 0f)

        if (points.isNotEmpty()) {
            val line = Path().apply {
                moveTo(x(0.0), y(0.0))
                points.forEach { lineTo(x(it.day.toDouble()), y(it.total)) }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(x(points.last().day.toDouble()), y(0.0))
                close()
            }
            drawPath(area, k.violetChart.copy(alpha = 0.1f))
            drawPath(line, k.violetChart, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            val last = points.last()
            val ex = x(last.day.toDouble()); val ey = y(last.total)
            drawCircle(k.card, 7.dp.toPx(), Offset(ex, ey))
            drawCircle(k.violetChart, 5.dp.toPx(), Offset(ex, ey))

            if (selected == null) {
                val main = TextStyle(fontFamily = Jakarta, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = k.ink)
                val first = rupees(last.total) + if (ins.state == "current") " today" else " total"
                val pace = ins.pace
                val second = when {
                    pace == null -> ""
                    pace.underBy >= 0 -> "${rupees(pace.underBy)} under pace"
                    else -> "${rupees(-pace.underBy)} over pace"
                }
                val w = max(tm.measure(first, main).size.width, tm.measure(second, axis).size.width)
                val right = ex + 10.dp.toPx() + w < size.width
                val lx = if (right) ex + 10.dp.toPx() else ex - 10.dp.toPx()
                val ax = if (right) 0f else 1f
                label(tm, first, main, lx, ey + 6.dp.toPx(), alignX = ax)
                if (second.isNotEmpty()) label(tm, second, axis, lx, ey + 23.dp.toPx(), alignX = ax)
            }
        }

        selected?.let { d ->
            val p = points.getOrNull(d - 1) ?: return@let
            val sx = x(d.toDouble())
            drawLine(k.sub, Offset(sx, t), Offset(sx, y(0.0)), 1.dp.toPx())
            drawCircle(k.card, 6.dp.toPx(), Offset(sx, y(p.total)))
            drawCircle(k.violetChart, 4.dp.toPx(), Offset(sx, y(p.total)))
            tooltip(tm, "$d $mon · ${rupees(p.total)} so far · ${rupees(p.spent)} that day", sx, k.ink, k.card)
        }
    }
}

/** Six months of spending (columns) against each month's budget (tick). Tap a column to read it. */
@Composable
fun TrendChart(trend: List<TrendPoint>, k: KColors, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (trend.isEmpty()) return
    val tm = rememberTextMeasurer()
    val maxV = trend.maxOf { max(it.spent, it.budget ?: 0.0) }
    val (step, top) = niceAxis(maxV)
    val axis = TextStyle(fontFamily = Jakarta, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = k.sub)
    val monthStyle = TextStyle(fontFamily = Jakarta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = k.sub)
    val current = TextStyle(fontFamily = Jakarta, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = k.ink)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(180.dp)
            .pointerInput(trend) {
                val l = 36.dp.toPx(); val r = 4.dp.toPx()
                detectTapGestures { pos ->
                    val slot = (size.width - l - r) / trend.size
                    onSelect(((pos.x - l) / slot).toInt().coerceIn(0, trend.lastIndex))
                }
            },
    ) {
        val l = 36.dp.toPx(); val r = 4.dp.toPx(); val t = 20.dp.toPx(); val b = 26.dp.toPx()
        val pw = size.width - l - r; val ph = size.height - t - b
        fun y(v: Double) = t + (ph * (1 - v / top)).toFloat()
        val slot = pw / trend.size

        var v = 0.0
        while (v <= top + 0.001) {
            val yy = y(v)
            drawLine(if (v == 0.0) k.dashed else k.grid, Offset(l, yy), Offset(size.width - r, yy), 1.dp.toPx())
            label(tm, if (v == 0.0) "0" else short(v), axis, l - 6.dp.toPx(), yy, alignX = 1f, alignY = 0.5f)
            v += step
        }

        val colW = min(24.dp.toPx(), slot * 0.5f)
        val tickW = min(36.dp.toPx(), slot * 0.8f)
        val radius = 4.dp.toPx()
        trend.forEachIndexed { i, p ->
            val cx = l + slot * (i + 0.5f)
            val isLast = i == trend.lastIndex
            if (p.spent > 0) {
                val yt = y(p.spent)
                val rr = RoundRect(
                    left = cx - colW / 2, top = yt, right = cx + colW / 2, bottom = y(0.0),
                    topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                    bottomRightCornerRadius = CornerRadius.Zero, bottomLeftCornerRadius = CornerRadius.Zero,
                )
                drawPath(Path().apply { addRoundRect(rr) }, if (isLast || selected == i) k.violetChart else k.pastColumn)
            }
            p.budget?.let { bv ->
                drawLine(k.budgetTick, Offset(cx - tickW / 2, y(bv)), Offset(cx + tickW / 2, y(bv)), 2.dp.toPx(), cap = StrokeCap.Round)
            }
            val showValue = if (selected != null) selected == i else isLast
            if (showValue && p.spent > 0) {
                val valueStyle = TextStyle(fontFamily = Jakarta, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = k.ink)
                val ty = min(y(p.spent), p.budget?.let { y(it) } ?: Float.MAX_VALUE) - 4.dp.toPx()
                label(tm, "₹" + short(p.spent), valueStyle, cx, max(ty, tm.measure("0", valueStyle).size.height.toFloat()), alignX = 0.5f, alignY = 1f)
            }
            val m = runCatching { shortMonth(YearMonth.parse(p.month)) }.getOrDefault(p.month)
            label(tm, m, if (isLast) current else monthStyle, cx, size.height - 2.dp.toPx(), alignX = 0.5f, alignY = 1f)
        }
    }
}
