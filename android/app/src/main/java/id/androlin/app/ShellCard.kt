package id.androlin.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.delay
import org.json.JSONObject

/** Uji shell: satu perintah, bukan terminal interaktif (itu Tahap 4). */
@Composable
fun ShellCard(core: CoreClient) {
    val context = LocalContext.current
    var script by rememberSaveable { mutableStateOf("uname -a; head -n 3 /etc/os-release; whoami") }
    var status by remember { mutableStateOf(core.shell("shell_status")) }

    LaunchedEffect(status.running) {
        while (status.running) {
            delay(500)
            status = core.shell("shell_status")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(script, { script = it }, Modifier.fillMaxWidth(), label = { Text("Perintah Ubuntu") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                {
                    status = core.shell("shell_start") {
                        put("script", script)
                        put("native_dir", context.applicationInfo.nativeLibraryDir)
                        put("rootfs", RootfsInstaller.target(context).path)
                        put("tmp_dir", File(context.cacheDir, "proot").path)
                        put("shared_dir", sharedDir(context).path)
                    }
                },
                enabled = !status.running,
            ) { Text("Jalankan") }
            OutlinedButton({ status = core.shell("shell_stop") }, enabled = status.running) { Text("Hentikan") }
        }
        Text(
            when {
                status.running -> "Berjalan..."
                status.exit != null -> "Selesai, kode ${status.exit}"
                else -> ""
            },
        )
        SelectionContainer { Text(status.output, fontFamily = FontFamily.Monospace) }
    }
}
