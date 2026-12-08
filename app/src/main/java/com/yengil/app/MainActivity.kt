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
import kotlinx.coroutines.flow.map

private val LightColors = lightColorScheme(primary = Color(0xFF2E7D32), secondary = Color(0xFF558B2F), tertiary = Color(0xFFEF6C00))
private val DarkColors = darkColorScheme(primary = Color(0xFF81C784), secondary = Color(0xFFAED581), tertiary = Color(0xFFFFB74D))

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
                Surface(Modifier.fillMaxSize()) { Root(theme, testUri) { theme = it; Graph.prefs.theme = it } }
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
    val tabs = listOf("Bosh" to Icons.Default.Home, "Kundalik" to Icons.Default.DateRange, "Faoliyat" to Icons.Default.Favorite,
        "Tarix" to Icons.AutoMirrored.Filled.List, "Sozlama" to Icons.Default.Settings)
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, (n, ic) ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(ic, n) }, label = { Text(n) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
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
