package id.androlin.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PANEL_NAMES = mapOf(
    "DRAWER" to "Aplikasi",
    "SETTINGS" to "Pengaturan",
    "TERMINAL" to "Terminal",
    "GUI" to "Desktop Linux",
    "TASKS" to "Tugas",
)

private fun sessions(core: CoreClient): List<Int> {
    val ids = core.ask("term_list")?.optJSONArray("ids") ?: return emptyList()
    return List(ids.length()) { ids.getInt(it) }
}

/** Ikhtisar ruang kerja dan semua yang sedang berjalan di dalam Androlin. */
@Composable
fun TasksPanel(
    core: CoreClient,
    panels: List<String>,
    workspace: Int,
    onWorkspace: (Int) -> Unit,
    onTerminal: (Int) -> Unit,
    onGui: () -> Unit,
) {
    var running by remember { mutableStateOf(sessions(core)) }

    Surface(Modifier.fillMaxSize(), color = Color(0xEE111111), contentColor = Color.White) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ruang kerja", style = MaterialTheme.typography.titleMedium)
            panels.forEachIndexed { index, panel ->
                OutlinedButton({ onWorkspace(index) }, Modifier.fillMaxWidth(), enabled = index != workspace) {
                    Text("${index + 1}: ${PANEL_NAMES[panel] ?: "Desktop"}")
                }
            }
            Text("Yang berjalan", style = MaterialTheme.typography.titleMedium)
            if (running.isEmpty()) Text("Tidak ada sesi.")
            running.forEachIndexed { index, id ->
                val gui = id == guiSessionId
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ if (gui) onGui() else onTerminal(id) }, Modifier.weight(1f)) {
                        Text(if (gui) "Desktop Linux (GUI)" else "Terminal, sesi ${index + 1}")
                    }
                    TextButton({
                        if (gui) stopGui(core) else core.ask("term_close") { put("id", id) }
                        running = sessions(core)
                    }) { Text("Tutup") }
                }
            }
        }
    }
}
