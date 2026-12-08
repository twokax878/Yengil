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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HistoryScreen(profile: Profile, norm: NormResult) {
    var off by rememberSaveable { mutableIntStateOf(0) }
    val to = today() - off * 7L; val from = to - 6
    val meals by remember(from) { Graph.dao.mealsBetween(from, to) }.collectAsState(initial = emptyList())
    val water by remember(from) { Graph.dao.waterBetween(from, to) }.collectAsState(initial = emptyList())
    val steps by remember(from) { Graph.dao.stepsBetween(from, to) }.collectAsState(initial = emptyList())
    val works by remember(from) { Graph.dao.workoutsBetween(from, to) }.collectAsState(initial = emptyList())
    val weights by remember { Graph.dao.weights() }.collectAsState(initial = emptyList())

    val days = (from..to).toList()
    val perDay = days.map { d -> meals.filter { it.day == d }.sumOf { it.kcal } }
    val logged = perDay.filter { it > 0 }
    val avg = if (logged.isEmpty()) 0.0 else logged.sum() / logged.size
    val within = logged.count { it <= norm.kcal * 1.05 }
    val wk = weights.filter { it.day in from..to }
    val before = weights.lastOrNull { it.day < from }
    val a = (wk.firstOrNull() ?: before)?.kg; val b = wk.lastOrNull()?.kg
    val dW = if (a != null && b != null) b - a else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text("Hafta", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Card2 {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton({ off++ }, Modifier.tag("prevWeek")) { Icon(Icons.Default.KeyboardArrowLeft, "Oldingi hafta") }
                Text("${shortDate(from)} – ${shortDate(to)}", fontWeight = FontWeight.Bold)
                IconButton({ off-- }, enabled = off > 0) { Icon(Icons.Default.KeyboardArrowRight, "Keyingi hafta") }
            }
            BarChart(perDay, norm.kcal.toDouble(), days.map { weekday(it) })
            Sub("Punktir chiziq — kunlik me'yor (${norm.kcal} kkal)")
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(f0(avg), "o'rtacha kkal", KcalC, Modifier.weight(1f))
            Tile("$within/${logged.size}", "me'yorda kun", ProteinC, Modifier.weight(1f))
            Tile(dW?.let { (if (it > 0) "+" else "") + f1(it) } ?: "—", "kg o'zgarish", CarbC, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(f0(water.sumOf { it.ml } / 7.0), "ml suv/kun", WaterC, Modifier.weight(1f))
            Tile("${steps.sumOf { it.steps }}", "qadam", StepC, Modifier.weight(1f))
            Tile("${works.sumOf { it.minutes }}", "daq mashq", FatC, Modifier.weight(1f))
        }
        if (logged.size >= 3) Card2(color = KcalC.copy(alpha = 0.10f)) {
            Text(when {
                norm.deficitPercent == 0 -> "👍 Rejim barqaror."
                within >= logged.size * 0.7 -> "🔥 Zo'r hafta, davom eting!"
                else -> "💪 Keyingi kundan davom eting."
            }, fontWeight = FontWeight.SemiBold)
        }
    }
}
