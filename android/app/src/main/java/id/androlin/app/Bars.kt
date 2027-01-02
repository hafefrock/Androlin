package id.androlin.app

import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Date
import kotlinx.coroutines.delay

/** Bilah atas: ruang kerja, memori, baterai, jam. */
@Composable
fun StatusBar(core: CoreClient, workspace: Int, count: Int, onWorkspace: (Int) -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    var memory by remember { mutableStateOf("") }
    var battery by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    WhileVisible {
        val manager = context.getSystemService(BatteryManager::class.java)
        while (true) {
            memory = core.ask("resources")?.optJSONObject("resources")?.let { "mem ${it.optLong("rss_kb") / 1024}M" }.orEmpty()
            battery = manager?.let { "bat ${it.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%" }.orEmpty()
            time = DateFormat.getTimeFormat(context).format(Date())
            delay(2_000)
        }
    }
    Row(
        Modifier.fillMaxWidth().background(Term.Background).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            val active = index == workspace
            Surface(
                Modifier.padding(vertical = 4.dp).clickable { onWorkspace(index) },
                shape = RoundedCornerShape(6.dp),
                color = if (active) Appearance.accent else Term.Border,
                contentColor = if (active) Term.Background else Term.Text,
            ) { Text("${index + 1}", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge) }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.clickable(onClick = onSettings).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(memory, color = Term.Muted, style = MaterialTheme.typography.labelMedium)
            Text(battery, color = Term.Yellow, style = MaterialTheme.typography.labelMedium)
            Text(time, color = Term.Text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun icon(path: String): ImageVector =
    ImageVector.Builder(defaultWidth = 22.dp, defaultHeight = 22.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            PathParser().parsePathString(path).toNodes(),
            stroke = androidx.compose.ui.graphics.SolidColor(Color.White),
            strokeLineWidth = 2f,
        )
        .build()

private val START = icon("M4 4h7v7H4z M13 4h7v7h-7z M4 13h7v7H4z M13 13h7v7h-7z")
private val TERMINAL = icon("M5 7l5 5-5 5 M13 17h6")
private val FILES = icon("M3 7h6l2 2h10v10H3z")
private val DESKTOP = icon("M3 4h18v12H3z M8 20h8 M12 16v4")
private val TASKS = icon("M8 8h12v12H8z M16 4H4v12")

@Composable
private fun TaskButton(name: String, image: ImageVector, active: Boolean, running: Boolean, tint: Color, onClick: () -> Unit) {
    Surface(
        Modifier.size(48.dp).semantics { contentDescription = name }.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) Term.Border else Color.Transparent,
        contentColor = tint,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(image, null)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.size(if (active) 16.dp else 6.dp, 3.dp).background(if (running) Appearance.accent else Color.Transparent))
        }
    }
}

/** Bilah tugas mengambang di tengah bawah. `active` adalah nama panel yang terbuka. */
@Composable
fun Taskbar(
    active: String,
    sessions: Boolean,
    gui: Boolean,
    onStart: () -> Unit,
    onTerminal: () -> Unit,
    onFiles: () -> Unit,
    onGui: () -> Unit,
    onTasks: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(18.dp), color = Term.Panel, border = BorderStroke(1.dp, Term.Border)) {
            Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TaskButton("Mulai", START, active == "DRAWER", false, Term.Orange, onStart)
                TaskButton("Terminal", TERMINAL, active == "TERMINAL", sessions, Term.Text, onTerminal)
                TaskButton("Berkas", FILES, active == "FILES", false, Term.Text, onFiles)
                TaskButton("Desktop Linux", DESKTOP, active == "GUI", gui, Term.Text, onGui)
                TaskButton("Tugas", TASKS, active == "TASKS", false, Term.Text, onTasks)
            }
        }
    }
}
