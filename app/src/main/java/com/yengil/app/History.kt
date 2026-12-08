package com.yengil.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HistoryScreen(profile: Profile, norm: NormResult) {
    var off by rememberSaveable { mutableIntStateOf(0) } // 0 = oxirgi 7 kun
    val to = today() - off * 7L; val from = to - 6
    val meals by remember(from) { Graph.dao.mealsBetween(from, to) }.collectAsState(initial = emptyList())
    val water by remember(from) { Graph.dao.waterBetween(from, to) }.collectAsState(initial = emptyList())
    val steps by remember(from) { Graph.dao.stepsBetween(from, to) }.collectAsState(initial = emptyList())
    val works by remember(from) { Graph.dao.workoutsBetween(from, to) }.collectAsState(initial = emptyList())
    val weights by remember { Graph.dao.weights() }.collectAsState(initial = emptyList())

    val perDay = (from..to).map { d -> d to meals.filter { it.day == d }.sumOf { it.kcal } }
    val logged = perDay.filter { it.second > 0 }
    val avg = if (logged.isEmpty()) 0.0 else logged.sumOf { it.second } / logged.size
    val within = logged.count { it.second <= norm.kcal * 1.05 }
    val wk = weights.filter { it.day in from..to }
    val before = weights.lastOrNull { it.day < from }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton({ off++ }) { Icon(Icons.Default.KeyboardArrowLeft, "Oldingi hafta") }
            Text("${shortDate(from)} – ${shortDate(to)}", style = MaterialTheme.typography.titleMedium)
            IconButton({ off-- }, enabled = off > 0) { Icon(Icons.Default.KeyboardArrowRight, "Keyingi hafta") }
        }
        Section("Hafta yakuni") {
            Text("Yozilgan kunlar: ${logged.size} / 7")
            Text("O'rtacha: ${f0(avg)} kkal/kun (me'yor ${norm.kcal})")
            Text("Me'yor doirasida: $within kun")
            val a = (wk.firstOrNull() ?: before)?.kg; val b = wk.lastOrNull()?.kg
            Text(if (a != null && b != null) "Vazn o'zgarishi: ${if (b - a > 0) "+" else ""}${f1(b - a)} kg" else "Vazn o'zgarishi: ma'lumot yetarli emas")
            Text("O'rtacha suv: ${f0(water.sumOf { it.ml } / 7.0)} ml/kun")
            Text("Qadamlar: ${steps.sumOf { it.steps }} (jami)")
            Text("Mashqlar: ${works.size} ta, ${works.sumOf { it.minutes }} daqiqa")
            if (logged.size >= 3) Text(
                when {
                    norm.deficitPercent == 0 -> "Me'yor vaznni saqlash uchun belgilangan."
                    within >= logged.size * 0.7 -> "Yaxshi hafta — rejimni saqlab qoling!"
                    else -> "Bu hafta me'yordan ko'p oshgan kunlar bo'ldi. Hechqisi yo'q, keyingi kundan davom eting."
                }, style = MaterialTheme.typography.bodySmall)
        }
        Section("Kunlar") {
            perDay.reversed().forEach { (d, k) ->
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dateStr(d)); Text(if (k > 0) "${f0(k)} kkal" else "—")
                    }
                    LinearProgressIndicator(progress = { (k / norm.kcal).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
