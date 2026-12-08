package com.yengil.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun today(): Long = LocalDate.now().toEpochDay()
fun dateStr(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
fun shortDate(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("dd.MM"))
fun String.num(): Double? = replace(',', '.').trim().toDoubleOrNull()
fun f0(d: Double): String = Math.round(d).toString()
fun f1(d: Double): String = String.format(Locale.US, "%.1f", d)
val MEAL_TYPES = listOf("Nonushta", "Tushlik", "Kechki ovqat", "Tamaddi")
fun defaultMealType(): Int {
    val h = LocalTime.now().hour
    return when (h) { in 5..10 -> 0; in 11..15 -> 1; in 16..21 -> 2; else -> 3 }
}
fun Profile.toInput() = NormInput(male, age, heightCm, weightKg, goalKg, activity, pregnant, breastfeeding, diabetes)

@Composable
fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = true) =
    OutlinedTextField(
        value, onChange, label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number)
    )

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }

@Composable
fun LineChart(pts: List<Pair<Long, Double>>, goal: Double?, modifier: Modifier = Modifier.fillMaxWidth().height(150.dp)) {
    val line = MaterialTheme.colorScheme.primary
    val gc = MaterialTheme.colorScheme.tertiary
    Canvas(modifier) {
        if (pts.isEmpty()) return@Canvas
        val vals = pts.map { it.second } + listOfNotNull(goal)
        var lo = vals.min(); var hi = vals.max()
        if (hi - lo < 1.0) { lo -= 0.5; hi += 0.5 }
        val pad = (hi - lo) * 0.1; lo -= pad; hi += pad
        val x0 = pts.first().first; val x1 = pts.last().first
        fun px(d: Long) = if (x1 == x0) size.width / 2 else (d - x0).toFloat() / (x1 - x0) * size.width
        fun py(v: Double) = size.height - ((v - lo) / (hi - lo)).toFloat() * size.height
        goal?.let { drawLine(gc, Offset(0f, py(it)), Offset(size.width, py(it)), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))) }
        for (i in 1 until pts.size) drawLine(line, Offset(px(pts[i - 1].first), py(pts[i - 1].second)), Offset(px(pts[i].first), py(pts[i].second)), 5f)
        pts.forEach { drawCircle(line, 7f, Offset(px(it.first), py(it.second))) }
    }
}
