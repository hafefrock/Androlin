package id.androlin.app

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Panel { NONE, DRAWER, SETTINGS }

@Composable
fun Desktop(prefs: Prefs, coreInfo: String, resumeCount: Int) {
    val context = LocalContext.current
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    var pinned by remember { mutableStateOf(prefs.pinned) }
    var wallpaperUri by remember { mutableStateOf(prefs.wallpaper) }
    var recent by rememberSaveable { mutableStateOf(listOf<String>()) }

    val apps by produceState(emptyList<AppEntry>(), resumeCount) {
        value = withContext(Dispatchers.IO) { loadApps(context) }
    }
    val wallpaper by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, wallpaperUri) {
        value = withContext(Dispatchers.IO) { wallpaperUri?.let { loadWallpaper(context, it) } }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            keepReadAccess(context, uri)
            prefs.wallpaper = uri.toString()
            wallpaperUri = uri.toString()
        }
    }

    val open: (AppEntry) -> Unit = { app ->
        if (launchApp(context, app)) {
            recent = (listOf(app.key) + recent.filter { it != app.key }).take(4)
            panel = Panel.NONE
        }
    }
    val togglePin: (AppEntry) -> Unit = { app ->
        pinned = if (app.key in pinned) pinned - app.key else pinned + app.key
        prefs.pinned = pinned
    }

    // Sebagai peluncur, tombol kembali hanya menutup panel.
    BackHandler { panel = Panel.NONE }

    Box(Modifier.fillMaxSize().background(Color(0xFF101828))) {
        wallpaper?.let {
            Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (panel) {
                    Panel.NONE -> Text(
                        "Androlin\n$coreInfo",
                        Modifier.padding(16.dp),
                        color = Color.White,
                    )
                    Panel.DRAWER -> Drawer(apps, pinned, open, togglePin)
                    Panel.SETTINGS -> SettingsPanel(
                        coreInfo = coreInfo,
                        onPickWallpaper = { picker.launch(arrayOf("image/*")) },
                        onResetWallpaper = {
                            prefs.wallpaper = null
                            wallpaperUri = null
                        },
                    )
                }
            }
            Taskbar(
                pinned = apps.filter { it.key in pinned },
                recent = recent.filter { it !in pinned }.mapNotNull { key -> apps.find { it.key == key } },
                onDrawer = { panel = if (panel == Panel.DRAWER) Panel.NONE else Panel.DRAWER },
                onSettings = { panel = if (panel == Panel.SETTINGS) Panel.NONE else Panel.SETTINGS },
                onOpen = open,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Drawer(
    apps: List<AppEntry>,
    pinned: Set<String>,
    onOpen: (AppEntry) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Surface(Modifier.fillMaxSize(), color = Color(0xEE111111)) {
        Column(Modifier.padding(12.dp)) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("Cari aplikasi (tahan untuk sematkan)") }, singleLine = true,
            )
            LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.fillMaxSize()) {
                items(apps.filter { it.label.contains(query, ignoreCase = true) }, key = { it.key }) { app ->
                    Column(
                        Modifier
                            .combinedClickable(onClick = { onOpen(app) }, onLongClick = { onTogglePin(app) })
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(app.icon, app.label, Modifier.size(48.dp))
                        Text(
                            (if (app.key in pinned) "• " else "") + app.label,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(coreInfo: String, onPickWallpaper: () -> Unit, onResetWallpaper: () -> Unit) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize(), color = Color(0xEE111111)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)
            Button(onPickWallpaper) { Text("Pilih wallpaper") }
            OutlinedButton(onResetWallpaper) { Text("Wallpaper bawaan") }
            OutlinedButton({
                runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            }) { Text("Jadikan peluncur utama") }
            Text(coreInfo)
            Text("ABI perangkat: ${Build.SUPPORTED_ABIS.joinToString()}")
            Text("ABI 32-bit: ${if (Build.SUPPORTED_32_BIT_ABIS.isEmpty()) "tidak ada" else "ada"}")
        }
    }
}

@Composable
private fun Taskbar(
    pinned: List<AppEntry>,
    recent: List<AppEntry>,
    onDrawer: () -> Unit,
    onSettings: () -> Unit,
    onOpen: (AppEntry) -> Unit,
) {
    val context = LocalContext.current
    val time by produceState("") {
        while (true) {
            value = DateFormat.getTimeFormat(context).format(Date())
            delay(1_000)
        }
    }
    Surface(color = Color(0xDD000000)) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onDrawer) { Text("Aplikasi") }
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pinned.forEach { DockIcon(it, onOpen) }
                if (recent.isNotEmpty()) Text("|", Modifier.padding(horizontal = 6.dp))
                recent.forEach { DockIcon(it, onOpen) }
            }
            Text(time, Modifier.clickable(onClick = onSettings).padding(8.dp))
            TextButton(onSettings) { Text("⚙") }
        }
    }
}

@Composable
private fun DockIcon(app: AppEntry, onOpen: (AppEntry) -> Unit) {
    Image(app.icon, app.label, Modifier.clickable { onOpen(app) }.padding(4.dp).size(36.dp))
}
