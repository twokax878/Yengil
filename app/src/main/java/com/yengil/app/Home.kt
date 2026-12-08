package com.yengil.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private sealed class PhotoState {
    object Idle : PhotoState()
    object Loading : PhotoState()
    data class Msg(val text: String, val retry: Boolean = false) : PhotoState()
    data class Done(val meal: Meal) : PhotoState()
}

object PhotoFlow {
    sealed class Outcome { data class Done(val meal: Meal) : Outcome(); data class Msg(val text: String, val retry: Boolean = false) : Outcome() }

    suspend fun run(ctx: android.content.Context, uri: Uri, progress: ((Int) -> Unit)? = null): Outcome {
        val key = Graph.prefs.effectiveKey
        if (key.isNullOrBlank()) return Outcome.Msg("Avval Sozlamalarda Gemini API kalitini kiriting.")
        val jpeg = ImageUtil.prepare(ctx, uri) ?: return Outcome.Msg("Rasmni o'qib bo'lmadi.")
        return when (val r = GeminiClient.analyze(jpeg, key, Graph.prefs.model, progress)) {
            is Analysis.Food -> {
                val f = r.food
                val m = Meal(0, today(), System.currentTimeMillis(), defaultMealType(), f.dish, f.grams, f.kcal, f.protein, f.fat, f.carbs, true)
                val id = Graph.dao.addMeal(m)
                Notify.scheduleWalk(ctx, id)
                Outcome.Done(m.copy(id = id))
            }
            is Analysis.NotFood -> Outcome.Msg("Suratda ovqat topilmadi — kundalikka yozilmadi.")
            is Analysis.Fail -> Outcome.Msg(if (r.kind == Analysis.Kind.NO_INTERNET && !Net.online(ctx)) "Internet yo'q. Ulanishni tekshiring." else GeminiParser.message(r),
                retry = r.kind in listOf(Analysis.Kind.BUSY, Analysis.Kind.NO_INTERNET, Analysis.Kind.OTHER, Analysis.Kind.BAD_RESPONSE))
        }
    }
}

@Composable
fun HomeScreen(profile: Profile, norm: NormResult, testUri: Uri? = null) {
    val ctx = LocalContext.current
    val d = today()
    val meals by remember { Graph.dao.mealsOn(d) }.collectAsState(initial = emptyList())
    val water by remember { Graph.dao.waterBetween(d, d) }.collectAsState(initial = emptyList())
    val steps by remember { Graph.dao.stepsBetween(d, d) }.collectAsState(initial = emptyList())
    var state by remember { mutableStateOf<PhotoState>(PhotoState.Idle) }
    var thumb by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var camUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var editing by remember { mutableStateOf<Meal?>(null) }
    var tipIdx by rememberSaveable { mutableIntStateOf((today() % 1000).toInt()) }

    var lastUri by remember { mutableStateOf<Uri?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    fun analyze(uri: Uri) {
        lastUri = uri; attempt = 0
        state = PhotoState.Loading
        Graph.scope.launch {
            if (thumb == null || state == PhotoState.Loading) thumb = ImageUtil.thumb(ctx, uri)
            state = when (val o = PhotoFlow.run(ctx, uri) { attempt = it }) {
                is PhotoFlow.Outcome.Done -> PhotoState.Done(o.meal)
                is PhotoFlow.Outcome.Msg -> PhotoState.Msg(o.text, o.retry)
            }
        }
    }
    LaunchedEffect(testUri) { if (testUri != null) analyze(testUri) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = camUri
        if (ok && u != null) analyze(u)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) analyze(u) }

    val eaten = meals.sumOf { it.kcal }; val p = meals.sumOf { it.protein }; val fa = meals.sumOf { it.fat }; val c = meals.sumOf { it.carbs }
    val remain = norm.kcal - eaten
    val ml = water.firstOrNull()?.ml ?: 0
    val goalMl = (Math.round(profile.weightKg * 30 / 50.0) * 50).toInt()
    val stepsN = steps.firstOrNull()?.steps ?: 0

    val openDays = remember { Streak.parse(Graph.prefs.openDays) + today() }
    val streak = Streak.current(openDays, today())

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Sub("Xush kelibsiz")
                Text("Salom, ${profile.name} 👋", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
            Pill("🔥 $streak kun", FatC, Modifier.tag("streak"))
        }

        Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), shape = RoundedCornerShape(32.dp), shadowElevation = 6.dp) {
            Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF1E4FD8), Color(0xFF3B82F6), Color(0xFF60A5FA)))).padding(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Ring(eaten.toFloat() / norm.kcal, if (remain >= 0) Color.White else Color(0xFFFFB4B4), size = 220.dp, stroke = 22.dp) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CountText(Math.abs(remain).roundToInt(), 46, Modifier.tag("remain"), Color.White)
                                Text(if (remain >= 0) "kkal qoldi" else "kkal oshdi", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        HeroPill("🍽 ${f0(eaten)} kkal"); HeroPill("🎯 ${norm.kcal} kkal")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        HeroBar("Oqsil", p, norm.protein, Modifier.weight(1f))
                        HeroBar("Yog'", fa, norm.fat, Modifier.weight(1f))
                        HeroBar("Uglevod", c, norm.carbs, Modifier.weight(1f))
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val busy = state == PhotoState.Loading
            BigBtn("📷  Kamera", {
                val f = File(ctx.cacheDir, "images").apply { mkdirs() }.let { File(it, "p_${System.currentTimeMillis()}.jpg") }
                camUri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                take.launch(camUri!!)
            }, Modifier.weight(1f).height(58.dp).tag("camera"), enabled = !busy)
            BigBtn("🖼  Galereya", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                Modifier.weight(1f).height(58.dp).tag("gallery"), tonal = true, enabled = !busy)
        }

        AnimatedVisibility(state !is PhotoState.Idle, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Card2(color = if (state is PhotoState.Msg) RedC.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface) {
                thumb?.let { bm ->
                    androidx.compose.foundation.Image(bm.asImageBitmap(), null, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(20.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                when (val s = state) {
                    PhotoState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 4.dp); Text("Tahlil qilinmoqda…" + if (attempt > 1) " ($attempt)" else "", fontWeight = FontWeight.SemiBold)
                    }
                    is PhotoState.Msg -> {
                        Text(s.text, color = RedC, fontWeight = FontWeight.Medium)
                        val u = lastUri
                        if (s.retry && u != null) BigBtn("🔄  Qayta urinish", { analyze(u) }, Modifier.fillMaxWidth().tag("retry"))
                    }
                    is PhotoState.Done -> {
                        val m = s.meal
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("${f0(m.kcal)} kkal", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = KcalC)
                                Sub("${f0(m.grams)} g · ${MEAL_TYPES[m.type]}")
                            }
                            Ring(m.kcal.toFloat() / norm.kcal, KcalC, size = 76.dp, stroke = 8.dp) { Text("${f0(m.kcal / norm.kcal * 100)}%", fontWeight = FontWeight.Bold) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill("O ${f0(m.protein)}", ProteinC); Pill("Y ${f0(m.fat)}", FatC); Pill("U ${f0(m.carbs)}", CarbC)
                        }
                        Pill("≈ taxminiy", FatC)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BigBtn("Tuzatish", { editing = m }, Modifier.weight(1f), tonal = true)
                            BigBtn("Bekor qilish", {
                                Graph.scope.launch { Notify.cancelWalk(ctx, m.id); Graph.dao.deleteMeal(m.id); state = PhotoState.Idle }
                            }, Modifier.weight(1f), tonal = true)
                        }
                    }
                    PhotoState.Idle -> {}
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.weight(1f), shape = RoundedCornerShape(24.dp), shadowElevation = 2.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("💧 Suv", fontWeight = FontWeight.Bold)
                    Text("$ml / $goalMl ml", fontSize = 13.sp)
                    LinearProgressIndicator({ (ml.toFloat() / goalMl).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = WaterC, trackColor = WaterC.copy(alpha = 0.18f))
                    FilledTonalButton({ Graph.scope.launch { Graph.dao.putWater(WaterEntry(today(), ml + 250)) } }, Modifier.fillMaxWidth().tag("water250"), contentPadding = PaddingValues(0.dp)) { Text("+250") }
                }
            }
            Surface(Modifier.weight(1f), shape = RoundedCornerShape(24.dp), shadowElevation = 2.dp) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("👟 Qadam", fontWeight = FontWeight.Bold)
                    Ring(stepsN / STEP_GOAL.toFloat(), if (stepsN >= STEP_GOAL) GoalC else StepC, size = 84.dp, stroke = 9.dp) { Text("$stepsN", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
                    Sub(if (stepsN >= STEP_GOAL) "🎉 Maqsad bajarildi!" else "/ 10 000")
                }
            }
        }

        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🔥", fontSize = 30.sp)
                Column(Modifier.weight(1f)) {
                    Text("$streak kun ketma-ket", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Sub("Rekord: ${maxOf(Graph.prefs.bestStreak, streak)} kun")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (today() - 6..today()).forEach { dd ->
                    val on = dd in openDays
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(Modifier.size(30.dp), shape = androidx.compose.foundation.shape.CircleShape, color = if (on) KcalC else KcalC.copy(alpha = 0.12f)) {
                            Box(contentAlignment = Alignment.Center) { if (on) Text("✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                        }
                        Sub(weekday(dd))
                    }
                }
            }
        }

        if (norm.noDeficitReasons.isNotEmpty()) Card2(color = FatC.copy(alpha = 0.12f)) {
            Text("⚠ Vazn saqlash rejimi", fontWeight = FontWeight.Bold)
            norm.noDeficitReasons.forEach { Text("• $it", fontSize = 13.sp) }
            Text("Vazn tushirish haqida shifokor bilan maslahatlashing.", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        val sug = remember(remain.toInt() / 20) { Tips.suggest(remain) }
        if (sug.isNotEmpty()) {
            Title("Nima yesam?", Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(sug) { (f, k) ->
                    Surface(Modifier.clickable {
                        Graph.scope.launch {
                            val g = f.grams; val q = g / 100
                            Graph.dao.addMeal(Meal(0, today(), System.currentTimeMillis(), defaultMealType(), f.name, g, f.kcal * q, f.p * q, f.f * q, f.c * q))
                            android.widget.Toast.makeText(ctx, "Qo'shildi: ${f.name}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }, shape = RoundedCornerShape(20.dp), shadowElevation = 2.dp) {
                        Column(Modifier.padding(14.dp)) {
                            Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Sub("${f0(f.grams)} g · $k kkal")
                        }
                    }
                }
            }
        }

        Card2(Modifier.clickable { tipIdx++ }) { Text("💡 ${Tips.adviceFor(tipIdx)}", fontSize = 14.sp) }
    }
    editing?.let { m ->
        EditMealDialog(m, onDismiss = { editing = null }, onSave = { nm ->
            Graph.scope.launch { Graph.dao.updateMeal(nm); if (state is PhotoState.Done) state = PhotoState.Done(nm) }
            editing = null
        })
    }
}
