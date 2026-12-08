package com.yengil.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

val KcalC = Color(0xFF2F6BFF)
val ProteinC = Color(0xFF6366F1)
val FatC = Color(0xFFF59E0B)
val CarbC = Color(0xFF06B6D4)
val WaterC = Color(0xFF38BDF8)
val StepC = Color(0xFFFF7A45)
val GoalC = Color(0xFF10B981)
const val STEP_GOAL = 10000
val RedC = Color(0xFFE5484D)

fun weekday(day: Long) = listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya")[LocalDate.ofEpochDay(day).dayOfWeek.value - 1]
fun dayNum(day: Long) = LocalDate.ofEpochDay(day).dayOfMonth.toString()

@Composable
fun Card2(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surface, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), shape = RoundedCornerShape(24.dp), color = color, shadowElevation = 2.dp) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }

@Composable
fun Ring(progress: Float, color: Color, modifier: Modifier = Modifier, size: Dp = 200.dp, stroke: Dp = 18.dp, content: @Composable BoxScope.() -> Unit = {}) {
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(progress) { target = progress.coerceIn(0f, 1f) }
    val p by animateFloatAsState(target, tween(900), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val tl = Offset(s / 2, s / 2); val sz = Size(this.size.width - s, this.size.height - s)
            drawArc(color.copy(alpha = 0.15f), 0f, 360f, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
            if (p > 0.001f) drawArc(color, -90f, 360f * p, false, tl, sz, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun CountText(value: Int, fontSize: Int, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    var t by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { t = value }
    val v by animateIntAsState(t, tween(800), label = "count")
    Text("$v", modifier, color = color, fontSize = fontSize.sp, fontWeight = FontWeight.ExtraBold)
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) =
    Surface(modifier, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable
fun MacroBar(label: String, value: Double, goal: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(
            progress = { (value / goal.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = color, trackColor = color.copy(alpha = 0.18f)
        )
        Text("${f0(value)}/$goal", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun HeroPill(text: String) =
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.2f)) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }

@Composable
fun HeroBar(label: String, value: Double, goal: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
        LinearProgressIndicator(
            progress = { (value / goal.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Color.White, trackColor = Color.White.copy(alpha = 0.3f)
        )
        Text("${f0(value)}/$goal", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
fun BigBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, tonal: Boolean = false, enabled: Boolean = true) {
    val m = modifier.height(50.dp)
    val shape = RoundedCornerShape(25.dp)
    if (tonal) FilledTonalButton(onClick, m, enabled = enabled, shape = shape) { Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1) }
    else Button(onClick, m, enabled = enabled, shape = shape) { Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

@Composable
fun Tile(value: String, label: String, color: Color, modifier: Modifier = Modifier) =
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = color.copy(alpha = 0.12f)) {
        Column(Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = 18.sp, fontWeight = FontWeight.Bold)

@Composable
fun Sub(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Avatar(letter: String) =
    Surface(Modifier.size(52.dp), shape = CircleShape, color = KcalC) {
        Box(contentAlignment = Alignment.Center) { Text(letter, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
    }

@Composable
fun GlassView(frac: Float, modifier: Modifier = Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(frac) { t = frac.coerceIn(0f, 1f) }
    val lvl by animateFloatAsState(t, tween(800), label = "glass")
    Canvas(modifier.size(76.dp, 104.dp)) {
        val r = CornerRadius(22f, 22f)
        drawRoundRect(WaterC.copy(alpha = 0.12f), cornerRadius = r)
        val h = size.height * lvl
        if (h > 1f) drawRoundRect(WaterC, topLeft = Offset(0f, size.height - h), size = Size(size.width, h), cornerRadius = r)
    }
}

@Composable
fun BarChart(values: List<Double>, norm: Double, labels: List<String>, modifier: Modifier = Modifier) {
    val ok = KcalC; val over = StepC; val line = MaterialTheme.colorScheme.onSurfaceVariant
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(values) { t = 1f }
    val anim by animateFloatAsState(t, tween(700), label = "bars")
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val mx = maxOf(norm * 1.25, values.maxOrNull() ?: 0.0)
            val n = values.size; val gap = 14f; val w = (size.width - gap * (n - 1)) / n
            fun y(v: Double) = (size.height - (v / mx).toFloat() * size.height * anim)
            values.forEachIndexed { i, v ->
                if (v > 0) drawRoundRect(if (v <= norm * 1.05) ok else over, Offset(i * (w + gap), y(v)), Size(w, size.height - y(v)), CornerRadius(14f, 14f))
                else drawRoundRect(line.copy(alpha = 0.12f), Offset(i * (w + gap), size.height - 8f), Size(w, 8f), CornerRadius(4f, 4f))
            }
            val ny = (size.height - (norm / mx).toFloat() * size.height)
            drawLine(line, Offset(0f, ny), Offset(size.width, ny), 3f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

fun Modifier.tag(t: String) = this.testTag(t)
