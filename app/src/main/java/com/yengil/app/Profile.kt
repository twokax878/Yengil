package com.yengil.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(old: Profile?, firstTime: Boolean, onDone: () -> Unit) {
    var name by remember { mutableStateOf(old?.name ?: "") }
    var male by remember { mutableStateOf(old?.male ?: false) }
    var age by remember { mutableStateOf(old?.age?.toString() ?: "") }
    var height by remember { mutableStateOf(old?.heightCm?.let { f0(it) } ?: "") }
    var weight by remember { mutableStateOf(old?.weightKg?.let { f1(it) } ?: "") }
    var goal by remember { mutableStateOf(old?.goalKg?.let { f1(it) } ?: "") }
    var act by remember { mutableIntStateOf(old?.activity ?: 1) }
    var preg by remember { mutableStateOf(old?.pregnant ?: false) }
    var bf by remember { mutableStateOf(old?.breastfeeding ?: false) }
    var dia by remember { mutableStateOf(old?.diabetes ?: false) }
    var err by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (firstTime) "Yengil ilovasiga xush kelibsiz" else "Profilni tahrirlash", style = MaterialTheme.typography.headlineSmall)
        if (firstTime) Text("Kunlik kaloriya me'yorini hisoblash uchun ma'lumotlarni kiriting. Ular faqat telefoningizda saqlanadi.")
        OutlinedTextField(name, { name = it }, label = { Text("Ism") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!male, { male = false }, label = { Text("Ayol") })
            FilterChip(male, { male = true; preg = false; bf = false }, label = { Text("Erkak") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Yosh", age, { age = it }, Modifier.weight(1f), decimal = false)
            NumField("Bo'y (sm)", height, { height = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Vazn (kg)", weight, { weight = it }, Modifier.weight(1f))
            NumField("Xohlangan vazn (kg)", goal, { goal = it }, Modifier.weight(1f))
        }
        Text("Faollik darajasi", style = MaterialTheme.typography.titleSmall)
        ACTIVITY_NAMES.forEachIndexed { i, n ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(act == i, { act = i }); Text(n)
            }
        }
        if (!male) {
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(preg, { preg = it }); Text("Homiladorman") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(bf, { bf = it }); Text("Emizikliman") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(dia, { dia = it }); Text("Diabet bor") }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({
            val a = age.trim().toIntOrNull(); val h = height.num(); val w = weight.num(); val g = goal.num()
            err = when {
                name.isBlank() -> "Ismni kiriting."
                a == null || a !in 10..100 -> "Yosh 10 dan 100 gacha bo'lsin."
                h == null || h !in 100.0..250.0 -> "Bo'y 100–250 sm oralig'ida bo'lsin."
                w == null || w !in 30.0..300.0 -> "Vazn 30–300 kg oralig'ida bo'lsin."
                g == null || g !in 30.0..300.0 -> "Xohlangan vazn 30–300 kg oralig'ida bo'lsin."
                else -> null
            }
            if (err == null) Graph.scope.launch {
                Graph.dao.saveProfile(Profile(1, name.trim(), male, a!!, h!!, w!!, g!!, act, preg && !male, bf && !male, dia))
                if (old == null || old.weightKg != w) Graph.dao.putWeight(WeightEntry(today(), w))
                onDone()
            }
        }, Modifier.fillMaxWidth()) { Text("Saqlash") }
        if (!firstTime) OutlinedButton(onDone, Modifier.fillMaxWidth()) { Text("Bekor qilish") }
    }
}
