package com.yengil.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        if (u != null) Graph.scope.launch { msg = try { Backup.export(ctx, u); "✓ Zaxira nusxa saqlandi" } catch (e: Exception) { "Xatolik: ${e.message}" } }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) Graph.scope.launch { msg = Backup.import(ctx, u) ?: "✓ Tiklandi"; Notify.scheduleReminders(ctx) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text("Profil", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Avatar(profile.name.take(1).uppercase())
                Column(Modifier.weight(1f)) {
                    Text(profile.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Sub("${profile.age} yosh · ${f0(profile.heightCm)} sm · ${f1(profile.weightKg)} → ${f1(profile.goalKg)} kg")
                }
                IconButton({ editing = true }, Modifier.tag("editProfile")) { Icon(Icons.Default.Edit, "Tahrirlash") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Ring(1f, KcalC, size = 84.dp, stroke = 9.dp) { Text("${norm.kcal}", fontWeight = FontWeight.ExtraBold) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Sub("kkal / kun" + if (norm.deficitApplied) " · −${norm.deficitPercent}%" else "")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Pill("O ${norm.protein}", ProteinC); Pill("Y ${norm.fat}", FatC); Pill("U ${norm.carbs}", CarbC) }
                }
            }
        }
        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✨ Gemini", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (hasKey) Pill("✓ Kalit saqlangan", KcalC) else if (p.hasBuiltinKey) Pill("✓ O'rnatilgan kalit", KcalC) else Pill("Kalit yo'q", RedC)
            }
            OutlinedTextField(key, { key = it }, label = { Text("API kalit") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().tag("apiField"))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigBtn("Saqlash", { if (key.isNotBlank()) { p.apiKey = key; key = ""; hasKey = true; msg = "✓ Kalit saqlandi" } }, Modifier.weight(1f).tag("keySave"))
                BigBtn("O'chirish", { p.apiKey = null; hasKey = false; msg = "Kalit o'chirildi" }, Modifier.weight(1f).tag("keyDelete"), tonal = true, enabled = hasKey)
            }
            OutlinedTextField(model, { model = it; p.model = it }, label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Sub("aistudio.google.com/apikey")
        }
        Card2 {
            Text("🎨 Mavzu", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Tizim", "Yorug'", "Qorong'i").forEachIndexed { i, n -> FilterChip(theme == i, { onTheme(i) }, label = { Text(n) }) }
            }
        }
        Card2 {
            Text("🔔 Eslatmalar", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            @Composable fun sw(label: String, v: Boolean, set: (Boolean) -> Unit) =
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f)); Switch(v, { set(it); Notify.scheduleReminders(ctx) })
                }
            sw("🚶 Ovqatdan keyin sayr", walk) { walk = it; p.walkNotify = it }
            sw("🍽 Ovqat", rf) { rf = it; p.remindFood = it }
            sw("💧 Suv", rw) { rw = it; p.remindWater = it }
            sw("⚖ Tarozi", rg) { rg = it; p.remindWeigh = it }
            Sub("22:00–08:00 da jim")
        }
        Card2 {
            Text("💾 Ma'lumotlar", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigBtn("Zaxira", { export.launch("yengil-zaxira.json") }, Modifier.weight(1f), tonal = true)
                BigBtn("Tiklash", { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, Modifier.weight(1f), tonal = true)
            }
            TextButton({ confirmWipe = true }, Modifier.tag("wipe")) { Text("Barcha ma'lumotlarni o'chirish", color = RedC) }
            msg?.let { Text(it, color = KcalC, fontWeight = FontWeight.SemiBold) }
            Sub("Yengil 1.0 · faqat telefonda saqlanadi · tibbiy maslahat emas")
        }
    }
    if (confirmWipe) AlertDialog(onDismissRequest = { confirmWipe = false }, title = { Text("Hammasi o'chadi") },
        text = { Text("Profil, kundalik, vazn va kalit o'chiriladi.") },
        confirmButton = { TextButton({ confirmWipe = false; Graph.scope.launch { Backup.wipe(ctx) } }, Modifier.tag("wipeOk")) { Text("O'chirish", color = RedC) } },
        dismissButton = { TextButton({ confirmWipe = false }) { Text("Bekor qilish") } })
}
