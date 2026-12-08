package com.yengil.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.map

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F9E62), onPrimary = Color.White, primaryContainer = Color(0xFFDDF3E6), onPrimaryContainer = Color(0xFF0B3D22),
    secondary = Color(0xFF3B82F6), tertiary = Color(0xFFFF8A3D), background = Color(0xFFF4F7F3), onBackground = Color(0xFF1B2A22),
    surface = Color.White, onSurface = Color(0xFF1B2A22), surfaceVariant = Color(0xFFE9F0EA), onSurfaceVariant = Color(0xFF6B7B71),
    secondaryContainer = Color(0xFFE3F4EA), onSecondaryContainer = Color(0xFF0B3D22), error = Color(0xFFE5484D)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF5CCB8A), onPrimary = Color(0xFF06281A), primaryContainer = Color(0xFF1B4D33), background = Color(0xFF0F1512),
    surface = Color(0xFF18211C), surfaceVariant = Color(0xFF24302A), onSurfaceVariant = Color(0xFFA3B3A9), secondaryContainer = Color(0xFF24402F)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notify.channel(this)
        // Faqat debug-qurilmada: sinov uchun surat yo'lini intent orqali berish
        val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        val testUri = if (debuggable) intent.getStringExtra("test_photo")?.let { android.net.Uri.parse(it) } else null
        setContent {
            var theme by remember { mutableIntStateOf(Graph.prefs.theme) }
            val dark = when (theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            MaterialTheme(colorScheme = if (dark) DarkColors else LightColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Root(theme, testUri) { theme = it; Graph.prefs.theme = it } }
            }
        }
    }
    override fun onResume() { super.onResume(); StepTracker.start(this) }
    override fun onPause() { super.onPause(); StepTracker.stop() }
}

private data class ProfileBox(val p: Profile?)

@Composable
fun Root(theme: Int, testUri: android.net.Uri?, onTheme: (Int) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val box by remember { Graph.dao.profile().map { ProfileBox(it) } }.collectAsState(initial = null)
    val b = box
    if (b == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    val profile = b.p
    if (profile == null) { ProfileScreen(null, firstTime = true, onDone = {}); return }

    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { StepTracker.start(ctx) }
    LaunchedEffect(Unit) {
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) need += Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= 29) need += Manifest.permission.ACTIVITY_RECOGNITION
        val missing = need.filter { ctx.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) perms.launch(missing.toTypedArray()) else StepTracker.start(ctx)
        Notify.scheduleReminders(ctx)
    }

    val norm = remember(profile) { Norm.calc(profile.toInput()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Bosh" to Icons.Default.Home, "Ovqat" to Icons.Default.DateRange, "Faollik" to Icons.Default.Favorite,
        "Hafta" to Icons.AutoMirrored.Filled.List, "Profil" to Icons.Default.Person)
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            tabs.forEachIndexed { i, (n, ic) ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(ic, n) },
                    label = { Text(n, fontSize = 11.sp, maxLines = 1, softWrap = false) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).statusBarsPadding().fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(profile, norm, testUri)
                1 -> DiaryScreen(norm)
                2 -> ActivityScreen(profile, norm)
                3 -> HistoryScreen(profile, norm)
                else -> SettingsScreen(profile, norm, theme, onTheme)
            }
        }
    }
}
