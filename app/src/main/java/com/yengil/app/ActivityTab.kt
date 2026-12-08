package com.yengil.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ActivityScreen(profile: Profile, norm: NormResult) {
    val ctx = LocalContext.current
    val d = today()
    val weights by remember { Graph.dao.weights() }.collectAsState(initial = emptyList())
    val water by remember { Graph.dao.waterBetween(d, d) }.collectAsState(initial = emptyList())
    val steps by remember { Graph.dao.stepsBetween(d, d) }.collectAsState(initial = emptyList())
    val works by remember { Graph.dao.workoutsBetween(d - 6, d) }.collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        // ---- Vazn
        var w by remember { mutableStateOf("") }
        val last = weights.lastOrNull()?.kg ?: profile.weightKg
        Section("Vazn") {
            Text("Hozir: ${f1(last)} kg · Maqsad: ${f1(profile.goalKg)} kg · Farq: ${f1(last - profile.goalKg)} kg")
            LineChart(weights.takeLast(30).map { it.day to it.kg }, profile.goalKg)
            Text("Punktir chiziq — maqsad vazn", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                NumField("Bugungi vazn (kg)", w, { w = it }, Modifier.weight(1f))
                Button({
                    val v = w.num()
                    if (v != null && v in 30.0..300.0) Graph.scope.launch {
                        Graph.dao.putWeight(WeightEntry(today(), v))
                        Graph.dao.profileOnce()?.let { Graph.dao.saveProfile(it.copy(weightKg = v)) } // me'yor qayta hisoblanadi
                        w = ""
                    }
                }) { Text("Yozish") }
            }
            weights.takeLast(5).reversed().forEach { e ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${dateStr(e.day)} — ${f1(e.kg)} kg", Modifier.weight(1f))
                    IconButton({ Graph.scope.launch { Graph.dao.deleteWeight(e.day) } }) { Icon(Icons.Default.Delete, "O'chirish") }
                }
            }
        }
        // ---- Suv
        val ml = water.firstOrNull()?.ml ?: 0
        val goalMl = (Math.round(profile.weightKg * 30 / 50.0) * 50).toInt()
        Section("Suv") {
            Text("$ml / $goalMl ml")
            LinearProgressIndicator(progress = { (ml.toFloat() / goalMl).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(-250, 200, 250, 500).forEach { a ->
                    OutlinedButton({ Graph.scope.launch { Graph.dao.putWater(WaterEntry(today(), (ml + a).coerceAtLeast(0))) } },
                        contentPadding = PaddingValues(horizontal = 10.dp)) { Text(if (a > 0) "+$a" else "$a") }
                }
            }
        }
        // ---- Qadamlar
        val n = steps.firstOrNull()?.steps ?: 0
        var manual by remember { mutableStateOf("") }
        val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { StepTracker.start(ctx) }
        Section("Qadamlar") {
            Text("$n qadam · ${f1(Norm.walkDistanceKm(n, profile.heightCm))} km · ≈ ${Norm.walkKcal(n, profile.heightCm, profile.weightKg)} kkal")
            if (!StepTracker.available(ctx)) Text("Telefonda qadam sensori yo'q — qadamlarni qo'lda kiriting.", style = MaterialTheme.typography.bodySmall)
            else if (!StepTracker.permitted(ctx)) {
                Text("Sensor uchun ruxsat kerak.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton({ permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) }) { Text("Ruxsat berish") }
            } else Text("Qadamlar ilova ochilganda sensordan yangilanadi.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                NumField("Qo'lda (bugun jami)", manual, { manual = it }, Modifier.weight(1f), decimal = false)
                Button({ manual.trim().toIntOrNull()?.takeIf { it in 0..100000 }?.let { StepTracker.setToday(it); manual = "" } }) { Text("Saqlash") }
            }
            Text("Qadam kaloriyasi kunlik me'yorga qo'shilmaydi.", style = MaterialTheme.typography.bodySmall)
        }
        // ---- Mashqlar
        var wn by remember { mutableStateOf("") }; var wm by remember { mutableStateOf("") }; var wk by remember { mutableStateOf("") }
        Section("Mashqlar") {
            OutlinedTextField(wn, { wn = it }, label = { Text("Mashq nomi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Daqiqa", wm, { wm = it }, Modifier.weight(1f), decimal = false)
                NumField("kkal (ixtiyoriy)", wk, { wk = it }, Modifier.weight(1f), decimal = false)
            }
            Button({
                val m = wm.trim().toIntOrNull()
                if (wn.isNotBlank() && m != null && m > 0) Graph.scope.launch {
                    Graph.dao.addWorkout(Workout(0, today(), wn.trim(), m, wk.trim().toIntOrNull() ?: 0)); wn = ""; wm = ""; wk = ""
                }
            }) { Text("Qo'shish") }
            Text("Mashq kaloriyasi kunlik me'yorga qo'shilmaydi.", style = MaterialTheme.typography.bodySmall)
            works.forEach { x ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${shortDate(x.day)} ${x.name} — ${x.minutes} daq" + if (x.kcal > 0) ", ${x.kcal} kkal" else "", Modifier.weight(1f))
                    IconButton({ Graph.scope.launch { Graph.dao.deleteWorkout(x.id) } }) { Icon(Icons.Default.Delete, "O'chirish") }
                }
            }
        }
    }
}
