@file:OptIn(ExperimentalMaterial3Api::class)

package com.kharcha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.data.Expense
import com.kharcha.app.data.Summary
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@Composable
private fun KSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val k = K
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = k.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 4.dp).width(40.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(k.handle))
        },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content() }
    }
}

private fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
    )
}

@Composable
fun CategorySheet(
    categories: List<String>,
    selected: String,
    onPick: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val k = K
    var adding by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    KSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text("Pick a category", style = jakarta(20.sp, FontWeight.ExtraBold, k.ink))
            Text("Stays picked for next time", style = jakarta(13.sp, FontWeight.SemiBold, k.sub))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            categories.withIndex().chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (i, name) ->
                        val sel = name == selected
                        Row(
                            Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (sel) k.selectedBg else k.field)
                                .border(1.5.dp, if (sel) k.violetText else k.line, RoundedCornerShape(18.dp))
                                .clickable(role = Role.Button) { onPick(name) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Dot(k.categoryColor(i), 12.dp)
                            Text(name, style = jakarta(15.sp, FontWeight.Bold, k.ink), maxLines = 1)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (adding) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KField(newName, { newName = it.take(32) }, "New category", Modifier.weight(1f), placeholder = "e.g. Rent")
                PrimaryButton("Add", onClick = { if (newName.isNotBlank()) onAdd(newName) }, modifier = Modifier.width(88.dp))
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .dashedBorder(k.dashed, 18.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button) { adding = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(KIcons.Plus, null, Modifier.size(16.dp), tint = k.violetText)
                Spacer(Modifier.width(8.dp))
                Text("New category", style = jakarta(15.sp, FontWeight.Bold, k.violetText))
            }
        }
    }
}

@Composable
fun BudgetSheet(summary: Summary?, onSave: (Double) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val k = K
    val month = summary?.month?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: YearMonth.now()
    var text by remember { mutableStateOf(summary?.budget?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    KSheet(onDismiss) {
        Text("${monthName(month)} budget", style = jakarta(20.sp, FontWeight.ExtraBold, k.ink))
        Text(
            when (summary?.budgetSource) {
                "carried" -> "Right now this month uses ${rupees(summary?.budget ?: 0.0)} carried over from earlier. Set a new amount for this month and later months will carry it."
                "set" -> "Months without their own budget carry this one forward."
                else -> "Months without their own budget carry the last one forward."
            },
            style = jakarta(14.sp, FontWeight.Medium, k.sub2),
        )
        KField(
            text, { text = it.filter { c -> c.isDigit() || c == '.' }.take(10); error = null }, "Amount",
            prefix = "₹", placeholder = "30000", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        error?.let { Text(it, style = jakarta(13.sp, FontWeight.SemiBold, k.warnInk)) }
        PrimaryButton("Save", onClick = {
            val v = text.toDoubleOrNull()
            if (v == null || v <= 0) error = "Enter an amount above ₹0" else onSave(v)
        }, modifier = Modifier.fillMaxWidth())
        if (summary?.budgetSource == "set") {
            TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                Text("Remove and use the previous month's budget", style = jakarta(14.sp, FontWeight.Bold, k.violetText))
            }
        }
    }
}

@Composable
fun EditSheet(
    expense: Expense,
    categories: List<String>,
    onSave: (Double, String, String, LocalDate) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val k = K
    val haptics = rememberHaptics()
    var amount by remember { mutableStateOf(rupees(expense.amount).removePrefix("₹").replace(",", "")) }
    var note by remember { mutableStateOf(expense.note) }
    var cat by remember { mutableStateOf(expense.category) }
    var date by remember { mutableStateOf(LocalDate.parse(expense.date)) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val allCats = if (cat in categories) categories else categories + cat

    KSheet(onDismiss) {
        Text("Edit spend", style = jakarta(20.sp, FontWeight.ExtraBold, k.ink))
        KField(
            amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(10); error = null }, "Amount",
            prefix = "₹", keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        KField(note, { note = it.take(200) }, "Note", placeholder = "What was it for?")
        Text("Category", style = jakarta(13.sp, FontWeight.SemiBold, k.sub))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            allCats.forEachIndexed { i, name ->
                val sel = name == cat
                Row(
                    Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (sel) k.selectedBg else k.field)
                        .border(1.5.dp, if (sel) k.violetText else k.line, RoundedCornerShape(20.dp))
                        .clickable(role = Role.Button) { haptics.tap(); cat = name }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Dot(k.categoryColor(categories.indexOf(name).takeIf { it >= 0 } ?: i), 10.dp)
                    Text(name, style = jakarta(14.sp, FontWeight.Bold, k.ink))
                }
            }
        }
        PillButton(
            chipDate(date), onClick = { picking = true }, trailing = KIcons.ChevronDown,
            leading = { Icon(KIcons.Calendar, null, Modifier.size(15.dp), tint = k.violetText) },
        )
        error?.let { Text(it, style = jakarta(13.sp, FontWeight.SemiBold, k.warnInk)) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconCircle(KIcons.Trash, "Delete", onClick = onDelete, background = k.warnBg, tint = k.warnInk, size = 52.dp)
            PrimaryButton("Save", onClick = {
                val v = amount.toDoubleOrNull()
                if (v == null || v <= 0) error = "Enter an amount above ₹0" else onSave(v, note.trim(), cat, date)
            }, modifier = Modifier.weight(1f))
        }
    }
    if (picking) DateDialog(date, onPick = { date = it; picking = false }, onDismiss = { picking = false })
}

@Composable
fun DateDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val k = K
    val todayMs = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMs
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text("Done", style = jakarta(15.sp, FontWeight.Bold, k.violetText)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = jakarta(15.sp, FontWeight.Bold, k.sub)) }
        },
    ) { DatePicker(state = state) }
}
