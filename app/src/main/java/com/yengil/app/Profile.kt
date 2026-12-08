package com.yengil.app

import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
private fun ChoiceCard(title: String, sub: String, selected: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Surface(modifier.tag(tag).clickable(onClick = onClick), shape = RoundedCornerShape(20.dp), color = bg, shadowElevation = if (selected) 0.dp else 2.dp,
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, KcalC) else null) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (sub.isNotEmpty()) Sub(sub)
        }
    }
}

@Composable
private fun SliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, tag: String, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = KcalC)
        }
        Slider(value.coerceIn(range), onChange, valueRange = range, modifier = Modifier.tag(tag))
    }
}

@Composable
fun ProfileScreen(old: Profile?, firstTime: Boolean, onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var male by remember { mutableStateOf(old?.male ?: false) }
    var age by remember { mutableIntStateOf(old?.age ?: 30) }
    var height by remember { mutableIntStateOf(old?.heightCm?.roundToInt() ?: 165) }
    var weight by remember { mutableDoubleStateOf(old?.weightKg ?: 70.0) }
    var goal by remember { mutableDoubleStateOf(old?.goalKg ?: 65.0) }
    var act by remember { mutableIntStateOf(old?.activity ?: 1) }
    var preg by remember { mutableStateOf(old?.pregnant ?: false) }
    var bf by remember { mutableStateOf(old?.breastfeeding ?: false) }
    var dia by remember { mutableStateOf(old?.diabetes ?: false) }
    val last = 3

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..last).forEach { i ->
                    Surface(Modifier.weight(1f).height(6.dp), shape = RoundedCornerShape(3.dp), color = if (i <= step) KcalC else KcalC.copy(alpha = 0.2f)) {}
                }
            }
            if (!firstTime) TextButton(onDone, Modifier.tag("closeProfile")) { Text("✕") }
        }
        Spacer(Modifier.height(16.dp))
        AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
            (slideInHorizontally { if (targetState > initialState) it else -it } + fadeIn()) togetherWith
                (slideOutHorizontally { if (targetState > initialState) -it else it } + fadeOut())
        }, label = "wizard") { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (s) {
                    0 -> {
                        Text("Tanishamiz 👋", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        OutlinedTextField(name, { name = it }, label = { Text("Ismingiz") }, singleLine = true,
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().tag("name"))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChoiceCard("👩 Ayol", "", !male, "female", Modifier.weight(1f)) { male = false }
                            ChoiceCard("👨 Erkak", "", male, "male", Modifier.weight(1f)) { male = true; preg = false; bf = false }
                        }
                    }
                    1 -> {
                        Text("Tana o'lchamlari", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        SliderRow("Yosh", "$age", age.toFloat(), 10f..100f, "age") { age = it.roundToInt() }
                        SliderRow("Bo'y, sm", "$height", height.toFloat(), 120f..220f, "height") { height = it.roundToInt() }
                        SliderRow("Vazn, kg", f1(weight), weight.toFloat(), 30f..200f, "weight") { weight = (it * 2).roundToInt() / 2.0 }
                        SliderRow("Maqsad, kg", f1(goal), goal.toFloat(), 30f..200f, "goal") { goal = (it * 2).roundToInt() / 2.0 }
                        val bmi = Norm.bmi(weight, height.toDouble())
                        Pill("TMI ${f1(bmi)}", if (bmi < 18.5 || bmi >= 30) RedC else if (bmi >= 25) FatC else KcalC)
                    }
                    2 -> {
                        Text("Qanchalik faolsiz?", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        val subs = listOf("Ofis, kam harakat", "Haftada 1–3 mashq", "Haftada 3–5 mashq", "Deyarli har kuni")
                        listOf("Kam", "Yengil", "O'rtacha", "Yuqori").forEachIndexed { i, t -> ChoiceCard(t, subs[i], act == i, "act$i", Modifier.fillMaxWidth()) { act = i } }
                    }
                    else -> {
                        Text("Salomatlik", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        if (!male) {
                            ChoiceCard("🤰 Homiladorlik", "", preg, "preg", Modifier.fillMaxWidth()) { preg = !preg }
                            ChoiceCard("🍼 Emizish", "", bf, "bf", Modifier.fillMaxWidth()) { bf = !bf }
                        }
                        ChoiceCard("🩺 Diabet", "", dia, "dia", Modifier.fillMaxWidth()) { dia = !dia }
                        val r = Norm.calc(NormInput(male, age, height.toDouble(), weight, goal, act, preg && !male, bf && !male, dia))
                        Card2(Modifier.padding(horizontal = 0.dp)) {
                            Sub("Kunlik me'yor")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Ring(1f, KcalC, size = 96.dp, stroke = 10.dp) { Text("${r.kcal}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp) }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("kkal / kun", fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Pill("O ${r.protein}", ProteinC); Pill("Y ${r.fat}", FatC); Pill("U ${r.carbs}", CarbC)
                                    }
                                    if (r.deficitApplied) Pill("−${r.deficitPercent}%", KcalC)
                                    else if (r.noDeficitReasons.isNotEmpty()) Pill("Shifokor bilan maslahatlashing", FatC)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step > 0) BigBtn("Orqaga", { step-- }, Modifier.weight(1f).tag("back"), tonal = true)
            if (step < last) BigBtn("Keyingi", { step++ }, Modifier.weight(1f).tag("next"), enabled = step != 0 || name.isNotBlank())
            else BigBtn(if (firstTime) "Boshlash" else "Saqlash", {
                Graph.scope.launch {
                    Graph.dao.saveProfile(Profile(1, name.trim(), male, age, height.toDouble(), weight, goal, act, preg && !male, bf && !male, dia))
                    if (old == null || old.weightKg != weight) Graph.dao.putWeight(WeightEntry(today(), weight))
                    onDone()
                }
            }, Modifier.weight(1f).tag("start"))
        }
    }
}
