package com.yengil.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File

private sealed class PhotoState {
    object Idle : PhotoState()
    object Loading : PhotoState()
    data class Msg(val text: String) : PhotoState()
    data class Done(val meal: Meal) : PhotoState()
}

object PhotoFlow {
    sealed class Outcome { data class Done(val meal: Meal) : Outcome(); data class Msg(val text: String) : Outcome() }

    suspend fun run(ctx: android.content.Context, uri: Uri): Outcome {
        val key = Graph.prefs.effectiveKey
        if (key.isNullOrBlank()) return Outcome.Msg("Avval Sozlamalarda Gemini API kalitini kiriting.")
        val jpeg = ImageUtil.prepare(ctx, uri) ?: return Outcome.Msg("Rasmni o'qib bo'lmadi.")
        return when (val r = GeminiClient.analyze(jpeg, key, Graph.prefs.model)) {
            is Analysis.Food -> {
                val f = r.food
                val m = Meal(0, today(), System.currentTimeMillis(), defaultMealType(), f.dish, f.grams, f.kcal, f.protein, f.fat, f.carbs, true)
                val id = Graph.dao.addMeal(m)
                Notify.scheduleWalk(ctx, id)
                Outcome.Done(m.copy(id = id))
            }
            is Analysis.NotFood -> Outcome.Msg("Suratda ovqat topilmadi — kundalikka yozilmadi.")
            is Analysis.Fail -> Outcome.Msg(GeminiParser.message(r))
        }
    }
}

@Composable
fun HomeScreen(profile: Profile, norm: NormResult, testUri: Uri? = null) {
    val ctx = LocalContext.current
    val meals by remember { Graph.dao.mealsOn(today()) }.collectAsState(initial = emptyList())
    var state by remember { mutableStateOf<PhotoState>(PhotoState.Idle) }
    var camUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var editing by remember { mutableStateOf<Meal?>(null) }
    var tipIdx by rememberSaveable { mutableIntStateOf((today() % 1000).toInt()) }

    fun analyze(uri: Uri) {
        state = PhotoState.Loading
        Graph.scope.launch {
            state = when (val o = PhotoFlow.run(ctx, uri)) {
                is PhotoFlow.Outcome.Done -> PhotoState.Done(o.meal)
                is PhotoFlow.Outcome.Msg -> PhotoState.Msg(o.text)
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Text("Salom, ${profile.name}!", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Section("Bugun") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("Yeyildi"); Text("${f0(eaten)} kkal", style = MaterialTheme.typography.titleLarge) }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (remain >= 0) "Qoldi" else "Oshdi")
                    Text("${f0(kotlin.math.abs(remain))} kkal", style = MaterialTheme.typography.titleLarge,
                        color = if (remain >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
            }
            LinearProgressIndicator(progress = { (eaten / norm.kcal).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
            Text("Me'yor: ${norm.kcal} kkal", style = MaterialTheme.typography.bodySmall)
            Text("Oqsil ${f0(p)}/${norm.protein} g · Yog' ${f0(fa)}/${norm.fat} g · Uglevod ${f0(c)}/${norm.carbs} g", style = MaterialTheme.typography.bodySmall)
        }
        if (norm.noDeficitReasons.isNotEmpty()) Section("Muhim eslatma") {
            Text("Sizga kaloriya taqchilligi (ochlik rejimi) qo'llanmadi, me'yor — vazningizni saqlash darajasida:")
            norm.noDeficitReasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            Text("Vazn tushirish haqida albatta shifokor bilan maslahatlashing.", style = MaterialTheme.typography.bodySmall)
        } else if (norm.deficitPercent == 0) Section("Eslatma") {
            Text("Xohlangan vazn hozirgidan past emas, shuning uchun me'yor vaznni saqlash darajasida.")
        }
        Section("Ovqatni suratga oling") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    val f = File(ctx.cacheDir, "images").apply { mkdirs() }.let { File(it, "p_${System.currentTimeMillis()}.jpg") }
                    camUri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                    take.launch(camUri!!)
                }, Modifier.weight(1f), enabled = state != PhotoState.Loading) { Text("Kamera") }
                OutlinedButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    Modifier.weight(1f), enabled = state != PhotoState.Loading) { Text("Galereya") }
            }
            when (val s = state) {
                PhotoState.Idle -> Text("Natija taxminiy bo'ladi va darhol kundalikka yoziladi.", style = MaterialTheme.typography.bodySmall)
                PhotoState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(24.dp)); Text("Tahlil qilinmoqda…")
                }
                is PhotoState.Msg -> Text(s.text, color = MaterialTheme.colorScheme.error)
                is PhotoState.Done -> {
                    val m = s.meal
                    Text("${m.name} — ${f0(m.grams)} g", style = MaterialTheme.typography.titleMedium)
                    Text("${f0(m.kcal)} kkal · O ${f0(m.protein)} · Y ${f0(m.fat)} · U ${f0(m.carbs)}")
                    Text("Kunlik me'yorning ${f0(m.kcal / norm.kcal * 100)}% i · taxminiy natija", style = MaterialTheme.typography.bodySmall)
                    Text("Kundalikka ${MEAL_TYPES[m.type].lowercase()} sifatida yozildi.", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ editing = m }) { Text("Tuzatish") }
                        OutlinedButton({
                            Graph.scope.launch { Notify.cancelWalk(ctx, m.id); Graph.dao.deleteMeal(m.id); state = PhotoState.Idle }
                        }) { Text("Bekor qilish") }
                    }
                }
            }
        }
        Section("Qolgan kaloriyaga nima yesam bo'ladi?") {
            val sug = remember(remain.toInt() / 20) { Tips.suggest(remain) }
            if (sug.isEmpty()) Text(if (remain < 60) "Bugungi me'yor deyarli to'ldi. Suv yoki shakarsiz choy iching." else "—")
            else sug.forEach { (f, k) -> Text("• ${f.name}, ${f0(f.grams)} g — $k kkal, oqsil ${f0(f.p * f.grams / 100)} g", style = MaterialTheme.typography.bodyMedium) }
        }
        Section("Maslahat") {
            Text(Tips.adviceFor(tipIdx))
            TextButton({ tipIdx++ }) { Text("Yana maslahat") }
        }
    }
    editing?.let { m ->
        EditMealDialog(m, onDismiss = { editing = null }, onSave = { nm ->
            Graph.scope.launch { Graph.dao.updateMeal(nm); if (state is PhotoState.Done) state = PhotoState.Done(nm) }
            editing = null
        })
    }
}
