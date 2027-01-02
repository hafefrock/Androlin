package id.androlin.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay

/** Daftar proses milik Androlin, termasuk yang berjalan di dalam Ubuntu. */
@Composable
fun ProcessCard(core: CoreClient) {
    var shown by remember { mutableStateOf(false) }
    var lines by remember { mutableStateOf(emptyList<String>()) }

    WhileVisible(shown) {
        while (shown) {
            val list = core.ask("processes")?.optJSONArray("processes")
            lines = List(list?.length() ?: 0) {
                val process = list!!.getJSONObject(it)
                "%6d  %4d MB  %s".format(
                    process.getInt("pid"),
                    process.getLong("rss_kb") / 1024,
                    process.getString("name"),
                )
            }
            delay(2_000)
        }
    }

    Column {
        OutlinedButton({ shown = !shown }) { Text(if (shown) "Sembunyikan proses" else "Tampilkan proses") }
        if (shown) lines.forEach { Text(it, fontFamily = FontFamily.Monospace) }
    }
}
