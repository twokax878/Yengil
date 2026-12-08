package com.yengil.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(profile: Profile, norm: NormResult, theme: Int, onTheme: (Int) -> Unit) {
    val ctx = LocalContext.current
    val p = Graph.prefs
    var editing by remember { mutableStateOf(false) }
    if (editing) { ProfileScreen(profile, firstTime = false, onDone = { editing = false }); return }
    var hasKey by remember { mutableStateOf(!p.apiKey.isNullOrBlank()) }
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(p.model) }
    var walk by remember { mutableStateOf(p.walkNotify) }
    var rf by remember { mutableStateOf(p.remindFood) }
    var rw by remember { mutableStateOf(p.remindWater) }
    var rg by remember { mutableStateOf(p.remindWeigh) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) Graph.scope.launch { msg = try { Backup.export(ctx, u); "Zaxira nusxa saqlandi." } catch (e: Exception) { "Xatolik: ${e.message}" } }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) Graph.scope.launch {
            msg = Backup.import(ctx, u) ?: "Tiklandi."
            Notify.scheduleReminders(ctx)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Section("Profil va me'yor") {
            Text("${profile.name}, ${profile.age} yosh, ${f0(profile.heightCm)} sm, ${f1(profile.weightKg)} kg → ${f1(profile.goalKg)} kg")
            Text("Me'yor: ${norm.kcal} kkal (taqchillik ${norm.deficitPercent}%) · O ${norm.protein} Y ${norm.fat} U ${norm.carbs} g")
            Text("Me'yor vazn yoki profil o'zgarganda avtomatik qayta hisoblanadi.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton({ editing = true }) { Text("Profilni tahrirlash") }
        }
        Section("Gemini API kaliti") {
            Text(if (hasKey) "Kalit saqlangan (shifrlangan holda)." else if (p.hasBuiltinKey) "Kalit kiritilmagan — o'rnatilgan kalit ishlatiladi." else "Kalit kiritilmagan — suratdan tahlil ishlamaydi.")
            OutlinedTextField(key, { key = it }, label = { Text("API kalit") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ if (key.isNotBlank()) { p.apiKey = key; key = ""; hasKey = true; msg = "Kalit saqlandi." } }) { Text("Saqlash") }
                OutlinedButton({ p.apiKey = null; hasKey = false; msg = "Kalit o'chirildi." }, enabled = hasKey) { Text("O'chirish") }
            }
            OutlinedTextField(model, { model = it }, label = { Text("Model nomi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton({ if (model.isNotBlank()) { p.model = model; msg = "Model saqlandi." } }) { Text("Modelni saqlash") }
            Text("Kalit olish: aistudio.google.com/apikey (bepul). Kalit zaxira nusxaga kiritilmaydi.", style = MaterialTheme.typography.bodySmall)
        }
        Section("Mavzu") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Tizim", "Yorug'", "Qorong'i").forEachIndexed { i, n -> FilterChip(theme == i, { onTheme(i) }, label = { Text(n) }) }
            }
        }
        Section("Eslatmalar") {
            @Composable fun sw(label: String, v: Boolean, set: (Boolean) -> Unit) =
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f)); Switch(v, { set(it); Notify.scheduleReminders(ctx) })
                }
            sw("Ovqatdan keyin sayr haqida eslatma", walk) { walk = it; p.walkNotify = it }
            sw("Ovqat eslatmalari", rf) { rf = it; p.remindFood = it }
            sw("Suv eslatmalari", rw) { rw = it; p.remindWater = it }
            sw("Tarozi eslatmasi", rg) { rg = it; p.remindWeigh = it }
            Text("22:00 dan 08:00 gacha bildirishnomalar yuborilmaydi.", style = MaterialTheme.typography.bodySmall)
        }
        Section("Ma'lumotlar") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ export.launch("yengil-zaxira.json") }) { Text("Zaxira nusxa") }
                OutlinedButton({ import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Tiklash") }
            }
            OutlinedButton({ confirmWipe = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Barcha ma'lumotlarni o'chirish") }
            Text("Ma'lumotlar faqat shu telefonda saqlanadi. Surat tahlil uchun Gemini ga yuboriladi.", style = MaterialTheme.typography.bodySmall)
        }
        msg?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary) }
        Text("Yengil 1.0 · Natijalar taxminiy, tibbiy maslahat emas.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
    }
    if (confirmWipe) AlertDialog(onDismissRequest = { confirmWipe = false }, title = { Text("O'chirishni tasdiqlang") },
        text = { Text("Profil, kundalik, vazn va kalit — hammasi o'chadi. Avval zaxira nusxa oling.") },
        confirmButton = { TextButton({ confirmWipe = false; Graph.scope.launch { Backup.wipe(ctx) } }) { Text("O'chirish") } },
        dismissButton = { TextButton({ confirmWipe = false }) { Text("Bekor qilish") } })
}
