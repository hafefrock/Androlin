package id.androlin.app

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext

private fun store(context: Context) = context.getSharedPreferences("runtime", Context.MODE_PRIVATE)

fun terminalFontSize(context: Context): Int = store(context).getInt("font_size", 12)

@Composable
fun FontSizeSetting() {
    val context = LocalContext.current
    var size by remember { mutableIntStateOf(terminalFontSize(context)) }
    fun set(value: Int) {
        size = value.coerceIn(8, 20)
        store(context).edit().putInt("font_size", size).apply()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Huruf terminal: $size")
        TextButton({ set(size - 1) }) { Text("−") }
        TextButton({ set(size + 1) }) { Text("+") }
    }
}

fun runtimeStatus(context: Context, core: CoreClient): String {
    if (RootfsInstaller.busy) return "Ubuntu: ${RootfsInstaller.status.orEmpty()}"
    if (!RootfsInstaller.isInstalled(context)) return "Ubuntu: belum terpasang"
    val sessions = core.ask("term_list")?.optJSONArray("ids")?.length() ?: 0
    return "Ubuntu ${RootfsInstaller.arch}: terpasang, sesi terminal: $sessions"
}
