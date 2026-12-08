package com.yengil.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

@Composable
fun DiaryScreen(norm: NormResult) {
    var day by rememberSaveable { mutableLongStateOf(today()) }
    val meals by remember(day) { Graph.dao.mealsOn(day) }.collectAsState(initial = emptyList())
    var adding by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<Meal?>(null) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val total = meals.sumOf { it.kcal }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = 24)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text("Ovqat kundaligi", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        androidx.compose.foundation.lazy.LazyRow(state = listState, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items((today() - 29..today()).toList()) { d ->
                val sel = d == day
                Surface(Modifier.clickable { day = d }.tag("day$d"), shape = RoundedCornerShape(18.dp), color = if (sel) KcalC else MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(weekday(d), fontSize = 12.sp, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(dayNum(d), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color.Unspecified)
                    }
                }
            }
        }
        Card2 {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Ring((total / norm.kcal).toFloat(), if (total <= norm.kcal) KcalC else RedC, size = 72.dp, stroke = 8.dp) {
                    Text("${f0(total / norm.kcal * 100)}%", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Column {
                    Text("${f0(total)} / ${norm.kcal}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Sub("kkal · ${dateStr(day)}")
                }
            }
        }
        MEAL_TYPES.forEachIndexed { t, title ->
            val list = meals.filter { it.type == t }
            Card2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(listOf("🌅", "☀️", "🌙", "🍎")[t] + " " + title, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (list.isNotEmpty()) Pill("${f0(list.sumOf { it.kcal })} kkal", KcalC)
                    FilledTonalIconButton({ adding = t }, Modifier.padding(start = 8.dp).tag("add$t")) { Icon(Icons.Default.Add, "Qo'shish") }
                }
                list.forEach { m ->
                    Row(Modifier.fillMaxWidth().clickable { editing = m }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontWeight = FontWeight.SemiBold)
                            Sub("${f0(m.grams)} g · O ${f0(m.protein)} Y ${f0(m.fat)} U ${f0(m.carbs)}")
                        }
                        Text((if (m.approx) "≈ " else "") + f0(m.kcal), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        IconButton({ Graph.scope.launch { Notify.cancelWalk(ctx, m.id); Graph.dao.deleteMeal(m.id) } }) { Icon(Icons.Default.Delete, "O'chirish", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
    adding?.let { t -> AddFoodDialog(t, onDismiss = { adding = null }) { m -> Graph.scope.launch { Graph.dao.addMeal(m.copy(day = day, type = t)) }; adding = null } }
    editing?.let { m -> EditMealDialog(m, { editing = null }) { nm -> Graph.scope.launch { Graph.dao.updateMeal(nm) }; editing = null } }
}

@Composable
fun EditMealDialog(m: Meal, onDismiss: () -> Unit, onSave: (Meal) -> Unit) {
    var name by remember { mutableStateOf(m.name) }
    var grams by remember { mutableStateOf(f0(m.grams)) }
    var kcal by remember { mutableStateOf(f0(m.kcal)) }
    var p by remember { mutableStateOf(f1(m.protein)) }
    var f by remember { mutableStateOf(f1(m.fat)) }
    var c by remember { mutableStateOf(f1(m.carbs)) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Tuzatish") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Nomi") }, singleLine = true)
            NumField("Gramm (o'zgarsa, qiymatlar mutanosib o'zgaradi)", grams, { v ->
                grams = v
                val g = v.num()
                if (g != null && g > 0 && m.grams > 0) {
                    val k = g / m.grams
                    kcal = f0(m.kcal * k); p = f1(m.protein * k); f = f1(m.fat * k); c = f1(m.carbs * k)
                }
            })
            NumField("Kaloriya (kkal)", kcal, { kcal = it })
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NumField("Oqsil", p, { p = it }, Modifier.weight(1f)); NumField("Yog'", f, { f = it }, Modifier.weight(1f)); NumField("Ugl.", c, { c = it }, Modifier.weight(1f))
            }
        }
    }, confirmButton = {
        TextButton({
            val g = grams.num(); val k = kcal.num()
            if (name.isNotBlank() && g != null && g > 0 && k != null && k >= 0)
                onSave(m.copy(name = name.trim(), grams = g, kcal = k, protein = p.num() ?: 0.0, fat = f.num() ?: 0.0, carbs = c.num() ?: 0.0, approx = false))
        }) { Text("Saqlash") }
    }, dismissButton = { TextButton(onDismiss) { Text("Bekor qilish") } })
}

@Composable
fun AddFoodDialog(type: Int, onDismiss: () -> Unit, onAdd: (Meal) -> Unit) {
    val saved by remember { Graph.dao.saved() }.collectAsState(initial = emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf<Food?>(null) }
    var grams by remember { mutableStateOf("") }
    // yangi o'z taomi
    var nn by remember { mutableStateOf("") }; var nk by remember { mutableStateOf("") }
    var np by remember { mutableStateOf("") }; var nf by remember { mutableStateOf("") }
    var nc by remember { mutableStateOf("") }; var ng by remember { mutableStateOf("100") }
    var err by remember { mutableStateOf<String?>(null) }

    fun pick(f: Food) { sel = f; grams = f0(f.grams) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${MEAL_TYPES[type]}: ovqat qo'shish", style = MaterialTheme.typography.titleMedium)
                TabRow(tab) {
                    listOf("Baza", "Saqlangan", "Yangi").forEachIndexed { i, n -> Tab(tab == i, { tab = i; sel = null }, text = { Text(n) }) }
                }
                val s = sel
                if (s != null) {
                    Text(s.name, style = MaterialTheme.typography.titleSmall)
                    Text("100 g da: ${f0(s.kcal)} kkal · O ${f0(s.p)} Y ${f0(s.f)} U ${f0(s.c)}", style = MaterialTheme.typography.bodySmall)
                    NumField("Gramm", grams, { grams = it })
                    val g = grams.num() ?: 0.0
                    Text("Jami: ${f0(s.kcal * g / 100)} kkal", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button({
                            if (g > 0) { val k = g / 100; onAdd(Meal(0, today(), System.currentTimeMillis(), type, s.name, g, s.kcal * k, s.p * k, s.f * k, s.c * k)) }
                        }) { Text("Qo'shish") }
                        if (tab == 0) OutlinedButton({
                            Graph.scope.launch { Graph.dao.addSaved(SavedFood(0, s.name, s.kcal, s.p, s.f, s.c, if (g > 0) g else s.grams, false)) }
                        }) { Text("Saqlash") }
                        TextButton({ sel = null }) { Text("Orqaga") }
                    }
                } else when (tab) {
                    0 -> {
                        OutlinedTextField(q, { q = it }, label = { Text("Qidirish") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        val res = remember(q) { FoodDb.search(q) }
                        LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            items(res) { f ->
                                Column(Modifier.fillMaxWidth().clickable { pick(f) }.padding(vertical = 6.dp)) {
                                    Text(f.name + if (f.uz) " ★" else "")
                                    Text("${f0(f.kcal)} kkal / 100 g", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    1 -> {
                        if (saved.isEmpty()) Text("Hozircha bo'sh. «Baza» dan «Saqlash» yoki «Yangi» orqali qo'shing.")
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(saved, key = { it.id }) { sf ->
                                Row(Modifier.fillMaxWidth().clickable { pick(Food(sf.name, sf.kcal100, sf.p100, sf.f100, sf.c100, sf.grams)) }, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                        Text(sf.name + if (sf.custom) " (o'zimniki)" else "")
                                        Text("${f0(sf.kcal100)} kkal / 100 g", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton({ Graph.scope.launch { Graph.dao.deleteSaved(sf.id) } }) { Icon(Icons.Default.Delete, "O'chirish") }
                                }
                            }
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("O'z taomingiz (100 g uchun qiymatlar):", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(nn, { nn = it }, label = { Text("Nomi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NumField("kkal", nk, { nk = it }, Modifier.weight(1f)); NumField("Oqsil", np, { np = it }, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NumField("Yog'", nf, { nf = it }, Modifier.weight(1f)); NumField("Uglevod", nc, { nc = it }, Modifier.weight(1f))
                        }
                        NumField("Odatiy porsiya (g)", ng, { ng = it }, Modifier.fillMaxWidth())
                        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Button({
                            val k = nk.num(); val g = ng.num()
                            if (nn.isBlank() || k == null || k < 0 || g == null || g <= 0) err = "Nomi, kkal va porsiyani to'g'ri kiriting."
                            else {
                                err = null
                                Graph.scope.launch { Graph.dao.addSaved(SavedFood(0, nn.trim(), k, np.num() ?: 0.0, nf.num() ?: 0.0, nc.num() ?: 0.0, g, true)) }
                                nn = ""; nk = ""; np = ""; nf = ""; nc = ""; tab = 1
                            }
                        }) { Text("Saqlash") }
                    }
                }
                TextButton(onDismiss, Modifier.align(Alignment.End)) { Text("Yopish") }
            }
        }
    }
}
