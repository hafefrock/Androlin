package id.androlin.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.view.KeyEvent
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Panel { NONE, DRAWER, SETTINGS, TERMINAL, GUI, TASKS }

/** Harus sama dengan `desktop_core::WORKSPACES`. */
private const val WORKSPACES = 3

/** Pintasan Ctrl+Alt+tombol dari papan ketik fisik, diteruskan oleh MainActivity. */
object Shortcuts {
    var handler: ((Int) -> Boolean)? = null
}

@Composable
fun Desktop(core: CoreClient, coreInfo: String, resumeCount: Int) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(core.state) }
    // Panel terbuka diingat per ruang kerja oleh inti Rust.
    fun panelOf(name: String) = Panel.values().find { it.name == name } ?: Panel.NONE
    val panel = panelOf(state.panel)
    fun show(next: Panel) {
        state = core.setPanel(next.name)
    }
    fun toggle(target: Panel) = show(if (panelOf(state.panel) == target) Panel.NONE else target)
    fun switchTo(index: Int) {
        state = core.setWorkspace(index)
    }
    val workspaces = rememberSaveableStateHolder()

    DisposableEffect(Unit) {
        Shortcuts.handler = { key ->
            when (key) {
                KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3 -> switchTo(key - KeyEvent.KEYCODE_1)
                KeyEvent.KEYCODE_T -> toggle(Panel.TERMINAL)
                KeyEvent.KEYCODE_A -> toggle(Panel.DRAWER)
                KeyEvent.KEYCODE_S -> toggle(Panel.SETTINGS)
                else -> null
            } != null
        }
        onDispose { Shortcuts.handler = null }
    }
    val pinned = state.pinned.toSet()

    val apps by produceState(emptyList<AppEntry>(), resumeCount) {
        value = withContext(Dispatchers.IO) { loadApps(context) }
    }
    val wallpaper by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, state.wallpaper) {
        value = withContext(Dispatchers.IO) { state.wallpaper?.let { loadWallpaper(context, it) } }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            keepReadAccess(context, uri)
            state = core.setWallpaper(uri.toString())
        }
    }

    val open: (AppEntry) -> Unit = { app ->
        if (launchApp(context, app)) {
            state = core.recordLaunch(app.key)
            show(Panel.NONE)
        }
    }
    val togglePin: (AppEntry) -> Unit = { app ->
        state = core.togglePin(app.key)
    }

    // Penyiapan awal: ditawarkan sekali saja.
    val setup = remember { context.getSharedPreferences("setup", Context.MODE_PRIVATE) }
    var firstRun by remember {
        mutableStateOf(!setup.getBoolean("seen", false) && !RootfsInstaller.isInstalled(context))
    }
    if (firstRun) {
        val done = {
            setup.edit().putBoolean("seen", true).apply()
            firstRun = false
        }
        AlertDialog(
            onDismissRequest = done,
            title = { Text("Pasang Ubuntu?") },
            text = { Text("Mengunduh Ubuntu 26.04 (${RootfsInstaller.arch}) ke penyimpanan aplikasi. Disarankan memakai Wi-Fi.") },
            confirmButton = {
                TextButton({
                    done()
                    show(Panel.SETTINGS)
                    RootfsInstaller.install(context)
                }) { Text("Pasang") }
            },
            dismissButton = { TextButton(done) { Text("Nanti") } },
        )
    }

    // Sebagai peluncur, tombol kembali hanya menutup panel.
    BackHandler { show(Panel.NONE) }

    Box(Modifier.fillMaxSize().background(Color(0xFF101828))) {
        wallpaper?.let {
            Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                workspaces.SaveableStateProvider(state.workspace) {
                    when (panel) {
                        Panel.NONE -> Column(Modifier.padding(16.dp)) {
                            Text(listOfNotNull("Androlin", coreInfo, core.error).joinToString("\n"), color = Color.White)
                            Text(runtimeStatus(context, core), color = Color.White)
                        }
                        Panel.TERMINAL -> TerminalPanel(core)
                        Panel.GUI -> GuiPanel(core)
                        Panel.TASKS -> TasksPanel(
                            core = core,
                            panels = state.panels,
                            workspace = state.workspace,
                            onWorkspace = { switchTo(it) },
                            onTerminal = {
                                TerminalSelection.requested = it
                                show(Panel.TERMINAL)
                            },
                            onGui = { show(Panel.GUI) },
                        )
                        Panel.DRAWER -> Drawer(apps, pinned, open, togglePin)
                        Panel.SETTINGS -> SettingsPanel(
                            core = core,
                            onGui = { show(Panel.GUI) },
                            coreInfo = coreInfo,
                            resources = core.resources(),
                            onPickWallpaper = { picker.launch(arrayOf("image/*")) },
                            onResetWallpaper = { state = core.setWallpaper(null) },
                        )
                    }
                }
            }
            if (!(panel == Panel.GUI && guiFullscreen)) Taskbar(
                pinned = apps.filter { it.key in pinned },
                recent = state.recent.filter { Appearance.showRecent && it !in pinned }.mapNotNull { key -> apps.find { it.key == key } },
                workspace = state.workspace,
                onWorkspace = { switchTo((state.workspace + 1) % WORKSPACES) },
                onTasks = { toggle(Panel.TASKS) },
                onDrawer = { toggle(Panel.DRAWER) },
                onTerminal = { toggle(Panel.TERMINAL) },
                onSettings = { toggle(Panel.SETTINGS) },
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
    Surface(Modifier.fillMaxSize(), color = Color(0xEE111111), contentColor = Color.White) {
        Column(Modifier.padding(12.dp)) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("Cari aplikasi (tahan untuk sematkan)") }, singleLine = true,
            )
            LazyVerticalGrid(GridCells.Adaptive((Appearance.iconSize + 36).dp), Modifier.fillMaxSize()) {
                items(apps.filter { it.label.contains(query, ignoreCase = true) }, key = { it.key }) { app ->
                    Column(
                        Modifier
                            // Klik kanan tetikus sama dengan tekan lama.
                            .pointerInput(app.key) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                            onTogglePin(app)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            }
                            .combinedClickable(onClick = { onOpen(app) }, onLongClick = { onTogglePin(app) })
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(app.icon, app.label, Modifier.size(Appearance.iconSize.dp))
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
private fun SettingsPanel(onGui: () -> Unit, core: CoreClient, coreInfo: String, resources: String, onPickWallpaper: () -> Unit, onResetWallpaper: () -> Unit) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize(), color = Color(0xEE111111), contentColor = Color.White) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)
            Button(onPickWallpaper) { Text("Pilih wallpaper") }
            OutlinedButton(onResetWallpaper) { Text("Wallpaper bawaan") }
            OutlinedButton({
                runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            }) { Text("Jadikan peluncur utama") }
            val installed = !RootfsInstaller.busy && RootfsInstaller.isInstalled(context)
            Button({ RootfsInstaller.install(context) }, enabled = !RootfsInstaller.busy && !installed) {
                Text(if (installed) "Ubuntu ${RootfsInstaller.arch} terpasang" else "Pasang Ubuntu ${RootfsInstaller.arch}")
            }
            RootfsInstaller.status?.let { Text(it) }
            if (installed) {
                ShellCard(core)
                var confirm by remember { mutableStateOf(false) }
                OutlinedButton({ confirm = true }) { Text("Hapus Ubuntu") }
                if (confirm) {
                    AlertDialog(
                        onDismissRequest = { confirm = false },
                        title = { Text("Hapus Ubuntu?") },
                        text = { Text("Semua berkas dan paket di dalam Ubuntu akan hilang.") },
                        confirmButton = {
                            TextButton({
                                confirm = false
                                core.shell("shell_stop")
                                val ids = core.ask("term_list")?.optJSONArray("ids")
                                for (i in 0 until (ids?.length() ?: 0)) {
                                    core.ask("term_close") { put("id", ids!!.getInt(i)) }
                                }
                                RootfsInstaller.remove(context)
                            }) { Text("Hapus") }
                        },
                        dismissButton = { TextButton({ confirm = false }) { Text("Batal") } },
                    )
                }
            }
            OutlinedButton(onGui) { Text("Desktop Linux (eksperimen)") }
            AppearanceSettings()
            FontSizeSetting()
            ProfileSettings()
            SharedFilesCard()
            ProcessCard(core)
            Text("Versi ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}")
            Text(coreInfo)
            Text(resources)
            Text("ABI perangkat: ${Build.SUPPORTED_ABIS.joinToString()}")
            Text("ABI 32-bit: ${if (Build.SUPPORTED_32_BIT_ABIS.isEmpty()) "tidak ada" else "ada"}")
        }
    }
}

@Composable
private fun Taskbar(
    pinned: List<AppEntry>,
    recent: List<AppEntry>,
    workspace: Int,
    onWorkspace: () -> Unit,
    onTasks: () -> Unit,
    onDrawer: () -> Unit,
    onTerminal: () -> Unit,
    onSettings: () -> Unit,
    onOpen: (AppEntry) -> Unit,
) {
    val context = LocalContext.current
    var time by remember { mutableStateOf("") }
    WhileVisible {
        while (true) {
            time = DateFormat.getTimeFormat(context).format(Date())
            delay(1_000)
        }
    }
    Surface(color = Color(0xDD000000), contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(6.dp)) {
            // Dock di barisnya sendiri agar ikon tidak terdesak di layar sempit.
            if (pinned.isNotEmpty() || recent.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pinned.forEach { DockIcon(it, onOpen) }
                    if (recent.isNotEmpty()) Text("|", Modifier.padding(horizontal = 6.dp))
                    recent.forEach { DockIcon(it, onOpen) }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onDrawer) { Text("Aplikasi") }
                TextButton(onTerminal) { Text(">_") }
                Text("${workspace + 1}/$WORKSPACES", Modifier.clickable(onClick = onWorkspace).padding(10.dp))
                Text("▤", Modifier.clickable(onClick = onTasks).padding(10.dp))
                Spacer(Modifier.weight(1f))
                Text(time, Modifier.clickable(onClick = onSettings).padding(8.dp))
                TextButton(onSettings) { Text("⚙") }
            }
        }
    }
}

@Composable
private fun DockIcon(app: AppEntry, onOpen: (AppEntry) -> Unit) {
    Image(app.icon, app.label, Modifier.clickable { onOpen(app) }.padding(4.dp).size(36.dp))
}
