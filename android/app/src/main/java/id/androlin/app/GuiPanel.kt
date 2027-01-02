package id.androlin.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.security.SecureRandom
import kotlinx.coroutines.delay

private const val ORIGIN = "http://127.0.0.1:6087/"
private const val HIDE_NOVNC_FULLSCREEN =
    "var s=document.createElement('style');" +
        "s.textContent='#noVNC_fullscreen_button{display:none!important}';" +
        "document.head.appendChild(s);"

/** Disimpan di luar komposisi agar bertahan saat berpindah panel. */
private object GuiSession {
    var id by mutableIntStateOf(0)
    var password = ""
    var ready by mutableStateOf(false)
    var fullscreen by mutableStateOf(false)
}

/** Layar penuh hanya berlaku selama sesi GUI berjalan. */
val guiFullscreen: Boolean get() = GuiSession.fullscreen && GuiSession.id != 0

/** 0 berarti tidak ada sesi GUI. */
val guiSessionId: Int get() = GuiSession.id

fun stopGui(core: CoreClient) {
    core.ask("term_close") { put("id", GuiSession.id) }
    GuiSession.id = 0
    GuiSession.ready = false
    GuiSession.fullscreen = false
}

private fun newPassword(): String {
    val chars = "abcdefghjkmnpqrstuvwxyz23456789"
    val random = SecureRandom()
    return String(CharArray(8) { chars[random.nextInt(chars.length)] })
}

/** Membuka sesi terminal baru dan menjalankan skrip GUI di dalamnya. */
private fun runScript(context: Context, core: CoreClient, arguments: String): Int? {
    val script = File(sharedDir(context), ".androlin-gui.sh")
    // Hapus dulu: jika Ubuntu menggantinya dengan symlink, jangan ditulis menembus.
    script.delete()
    context.assets.open("gui.sh").use { input ->
        java.nio.file.Files.copy(input, script.toPath())
    }
    val id = core.ask("term_open") {
        put("native_dir", context.applicationInfo.nativeLibraryDir)
        put("rootfs", RootfsInstaller.target(context).path)
        put("tmp_dir", File(context.cacheDir, "proot").path)
        put("shared_dir", sharedDir(context).path)
        put("rows", 24)
        put("cols", 80)
    }?.getInt("id") ?: return null
    core.ask("term_write") {
        put("id", id)
        // Spasi di depan: tidak disimpan di riwayat Bash.
        put("data", " sh /root/shared/.androlin-gui.sh $arguments\r")
    }
    return id
}

private fun alive(core: CoreClient, id: Int): Boolean {
    val ids = core.ask("term_list")?.optJSONArray("ids") ?: return false
    return (0 until ids.length()).any { ids.getInt(it) == id }
}

@Composable
fun GuiPanel(core: CoreClient) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }

    if (GuiSession.id != 0 && !alive(core, GuiSession.id)) {
        GuiSession.id = 0
        GuiSession.ready = false
        GuiSession.fullscreen = false
    }

    // Tombol kembali keluar dari layar penuh.
    BackHandler(enabled = guiFullscreen) { GuiSession.fullscreen = false }
    HideSystemBars(guiFullscreen)

    WhileVisible(GuiSession.id) {
        while (GuiSession.id != 0 && !GuiSession.ready) {
            val lines = core.ask("term_read") {
                put("id", GuiSession.id)
                put("seen", 0)
                put("scroll", 0)
            }?.optJSONArray("lines") ?: break
            GuiSession.ready = (0 until lines.length()).any { "proxying from" in lines.getString(it) }
            delay(500)
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column {
            if (GuiSession.id == 0) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Desktop Linux (eksperimen)", style = MaterialTheme.typography.titleLarge)
                    if (!RootfsInstaller.isInstalled(context)) {
                        Text("Pasang Ubuntu dulu lewat menu pengaturan.")
                    } else {
                        Text("Pasang paket sekali saja (perlu internet), tunggu sampai selesai di terminal >_, lalu mulai.")
                        OutlinedButton({
                            message = if (runScript(context, core, "pasang") != null) {
                                "Pemasangan berjalan. Lihat sesi terbaru di terminal >_."
                            } else {
                                core.error
                            }
                        }) { Text("Pasang paket GUI") }
                        Button({
                            GuiSession.password = newPassword()
                            GuiSession.ready = false
                            val id = runScript(context, core, "mulai ${GuiSession.password}")
                            if (id != null) GuiSession.id = id else message = core.error
                        }) { Text("Mulai GUI") }
                    }
                    message?.let { Text(it) }
                }
            } else {
                if (!GuiSession.fullscreen) {
                    Row {
                        TextButton({ stopGui(core) }) { Text("Hentikan GUI") }
                        TextButton({ GuiSession.fullscreen = true }) { Text("Layar penuh") }
                    }
                }
                if (GuiSession.ready) {
                    VncView(Modifier.weight(1f).fillMaxWidth(), GuiSession.password)
                } else {
                    Text("Menyiapkan... Jika lama, buka terminal >_ untuk melihat pesannya.", Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HideSystemBars(hide: Boolean) {
    val view = LocalView.current
    DisposableEffect(hide) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        if (hide) {
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { if (hide) bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun VncView(modifier: Modifier, password: String) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                // Tanpa ukuran penuh, tinggi halaman bisa dianggap nol dan layar VNC tidak terlihat.
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    // Hanya halaman noVNC lokal yang boleh dibuka.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                        !request.url.toString().startsWith(ORIGIN)

                    // Tombol layar penuh noVNC tidak didukung WebView; diganti tombol aplikasi.
                    override fun onPageFinished(view: WebView, url: String) {
                        view.evaluateJavascript(HIDE_NOVNC_FULLSCREEN, null)
                    }
                }
                loadUrl("${ORIGIN}vnc.html?autoconnect=1&resize=remote&password=$password")
            }
        },
        onRelease = { it.destroy() },
    )
}
