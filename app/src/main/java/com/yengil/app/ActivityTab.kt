package com.yengil.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ActivityScreen(profile: Profile, norm: NormResult) {
    val ctx = LocalContext.current
    val d = today()
    val weights by remember { Graph.dao.weights() }.collectAsState(initial = emptyList())
    val water by remember { Graph.dao.waterBetween(d, d) }.collectAsState(initial = emptyList())
    val steps by remember { Graph.dao.stepsBetween(d, d) }.collectAsState(initial = emptyList())
    val works by remember { Graph.dao.workoutsBetween(d - 6, d) }.collectAsState(initial = emptyList())
    var stepsDialog by remember { mutableStateOf(false) }
    var workDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text("Faollik", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)

        // ---- Vazn
        val last = weights.lastOrNull()?.kg ?: profile.weightKg
        var wv by remember(last) { mutableDoubleStateOf(last) }
        Card2 {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Sub("⚖ Vazn"); Text("${f1(last)} kg", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold) }
                Pill("Maqsad ${f1(profile.goalKg)}", KcalC)
            }
            LineChart(weights.takeLast(30).map { it.day to it.kg }, profile.goalKg)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(f1(wv), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Slider(wv.toFloat(), { wv = (it * 10).roundToInt() / 10.0 }, Modifier.weight(1f).tag("wSlider"), valueRange = 30f..200f)
                BigBtn("Yozish", {
                    Graph.scope.launch {
                        Graph.dao.putWeight(WeightEntry(today(), wv))
                        Graph.dao.profileOnce()?.let { Graph.dao.saveProfile(it.copy(weightKg = wv)) } // me'yor qayta hisoblanadi
                    }
                }, Modifier.tag("wSave"))
            }
        }

        // ---- Suv
        val ml = water.firstOrNull()?.ml ?: 0
        val goalMl = (Math.round(profile.weightKg * 30 / 50.0) * 50).toInt()
        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                GlassView(ml.toFloat() / goalMl)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Sub("💧 Suv")
                    Text("$ml / $goalMl ml", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(-250, 200, 250, 500).forEach { a ->
                            FilledTonalButton({ Graph.scope.launch { Graph.dao.putWater(WaterEntry(today(), (ml + a).coerceAtLeast(0))) } },
                                contentPadding = PaddingValues(0.dp), modifier = Modifier.weight(1f).tag("w$a")) { Text(if (a > 0) "+$a" else "$a", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }

        // ---- Qadamlar
        val n = steps.firstOrNull()?.steps ?: 0
        val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { StepTracker.start(ctx) }
        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Ring(n / STEP_GOAL.toFloat(), if (n >= STEP_GOAL) GoalC else StepC, size = 108.dp, stroke = 12.dp) { Text("$n", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Sub("👟 Qadamlar · maqsad 10 000")
                    if (n >= STEP_GOAL) Pill("🎉 Maqsad bajarildi", GoalC)
                    Pill("${f1(Norm.walkDistanceKm(n, profile.heightCm))} km", StepC)
                    Pill("≈ ${Norm.walkKcal(n, profile.heightCm, profile.weightKg)} kkal", FatC)
                }
                IconButton({ stepsDialog = true }, Modifier.tag("stepsEdit")) { Icon(Icons.Default.Edit, "Qo'lda") }
            }
            if (StepTracker.available(ctx) && !StepTracker.permitted(ctx))
                BigBtn("Sensor ruxsati", { permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) }, tonal = true)
            if (!StepTracker.available(ctx)) Sub("Sensor yo'q — qo'lda kiriting")
        }

        // ---- Mashqlar
        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🏃 Mashqlar", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                BigBtn("+ Mashq", { workDialog = true }, Modifier.tag("addWork"), tonal = true)
            }
            if (works.isEmpty()) Sub("Hali mashq yo'q")
            works.forEach { x ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(x.name, fontWeight = FontWeight.SemiBold); Sub(shortDate(x.day)) }
                    Pill("${x.minutes} daq" + if (x.kcal > 0) " · ${x.kcal} kkal" else "", StepC)
                    IconButton({ Graph.scope.launch { Graph.dao.deleteWorkout(x.id) } }) { Icon(Icons.Default.Delete, "O'chirish", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }

    if (stepsDialog) {
        var v by remember { mutableStateOf("") }
        AlertDialog({ stepsDialog = false }, title = { Text("Bugungi qadamlar") },
            text = { NumField("Jami qadam", v, { v = it }, Modifier.tag("stepsField"), decimal = false) },
            confirmButton = { TextButton({ v.trim().toIntOrNull()?.takeIf { it in 0..100000 }?.let { StepTracker.setToday(it); stepsDialog = false } }, Modifier.tag("stepsOk")) { Text("Saqlash") } },
            dismissButton = { TextButton({ stepsDialog = false }) { Text("Yopish") } })
    }
    if (workDialog) {
        var name by remember { mutableStateOf("") }; var min by remember { mutableFloatStateOf(30f) }; var kc by remember { mutableStateOf("") }
        AlertDialog({ workDialog = false }, title = { Text("Mashq") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Yugurish", "Yurish", "Velosiped", "Suzish", "Kuch")) { n -> AssistChip({ name = n }, { Text(n) }, Modifier.tag("chip_$n")) }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nomi") }, singleLine = true, modifier = Modifier.tag("wname"))
                Text("${min.roundToInt()} daqiqa", fontWeight = FontWeight.Bold)
                Slider(min, { min = (it / 5).roundToInt() * 5f }, Modifier.tag("wmin"), valueRange = 5f..180f)
                NumField("kkal (ixtiyoriy)", kc, { kc = it }, decimal = false)
            }
        }, confirmButton = {
            TextButton({
                if (name.isNotBlank()) Graph.scope.launch {
                    Graph.dao.addWorkout(Workout(0, today(), name.trim(), min.roundToInt(), kc.trim().toIntOrNull() ?: 0)); workDialog = false
                }
            }, Modifier.tag("workOk")) { Text("Qo'shish") }
        }, dismissButton = { TextButton({ workDialog = false }) { Text("Yopish") } })
    }
}
