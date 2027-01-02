package id.androlin.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** Baris terakhir sesi terminal terbaru, atau `null` bila belum ada sesi. */
private fun preview(core: CoreClient): List<String>? {
    val ids = core.ask("term_list")?.optJSONArray("ids") ?: return null
    val id = (0 until ids.length()).map { ids.getInt(it) }.lastOrNull { it != guiSessionId } ?: return null
    val lines = core.ask("term_read") {
        put("id", id)
        put("seen", 0)
        put("scroll", 0)
    }?.optJSONArray("lines") ?: return null
    return List(lines.length()) { lines.getString(it) }.filter { it.isNotBlank() }.takeLast(6)
}

/** Beranda: jendela ubin berisi keadaan Linux dan aplikasi yang disematkan. */
@Composable
fun HomePanel(
    core: CoreClient,
    pinned: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
    onTerminal: () -> Unit,
    onFiles: () -> Unit,
    onGui: () -> Unit,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    var lines by remember { mutableStateOf<List<String>?>(null) }
    var now by remember { mutableStateOf(Date()) }
    var files by remember { mutableStateOf(emptyList<String>()) }

    WhileVisible {
        while (true) {
            now = Date()
            lines = preview(core)
            files = sharedDir(context).list()?.filter { !it.startsWith(".") }?.sorted().orEmpty()
            delay(2_000)
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        core.error?.let { Text(it, color = Term.Yellow) }
        Window("~ : bash", Modifier.fillMaxWidth().height(200.dp), focused = true, onClick = onTerminal) {
            val shown = lines ?: listOf(
                runtimeStatus(context, core),
                "",
                if (RootfsInstaller.isInstalled(context)) "Ketuk untuk membuka terminal." else "Pasang Ubuntu lewat Setelan.",
            )
            shown.forEach { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Clip) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Window("jam", Modifier.weight(1f).height(110.dp), onClick = onSettings) {
                Text(android.text.format.DateFormat.getTimeFormat(context).format(now), fontSize = 28.sp, maxLines = 1)
                Text(SimpleDateFormat("EEE dd MMM", Locale("id")).format(now), color = Term.Muted, style = MaterialTheme.typography.bodySmall)
            }
            Window("~/shared", Modifier.weight(1f).height(110.dp), onClick = onFiles) {
                files.take(2).forEach { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text("${files.size} berkas", color = Term.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (pinned.isEmpty()) {
            Window("aplikasi", Modifier.fillMaxWidth().height(80.dp), onClick = onMenu) {
                Text("Buka menu Mulai, tahan ikon untuk menyematkan.", style = MaterialTheme.typography.bodySmall)
            }
        }
        pinned.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { app ->
                    Window(app.label, Modifier.weight(1f).height(100.dp), onClick = { onOpen(app) }) {
                        Image(app.icon, app.label, Modifier.size(44.dp).align(Alignment.CenterHorizontally))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Window("startx", Modifier.weight(1f).height(90.dp), onClick = onGui) {
                Text("desktop linux", color = Term.Orange, style = MaterialTheme.typography.bodySmall)
                Text("buka GUI", color = Term.Muted, style = MaterialTheme.typography.bodySmall)
            }
            Window("htop", Modifier.weight(1f).height(90.dp), onClick = onSettings) {
                Text("proses", color = Term.Green, style = MaterialTheme.typography.bodySmall)
                Text("di Setelan", color = Term.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
