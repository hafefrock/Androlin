package id.androlin.app

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val ACCENTS = listOf(
    "Terminal" to Color(0xFF8AE234),
    "Ungu" to Color(0xFFD0BCFF),
    "Biru" to Color(0xFF90CAF9),
    "Hijau" to Color(0xFFA5D6A7),
    "Jingga" to Color(0xFFFFCC80),
)
private val ICON_SIZES = listOf(40, 48, 60)

/** Pilihan tampilan; perubahan langsung berlaku karena berupa state Compose. */
object Appearance {
    var accentIndex by mutableIntStateOf(0)
        private set
    var iconSize by mutableIntStateOf(48)
        private set
    var showRecent by mutableStateOf(true)
        private set

    val accent: Color get() = ACCENTS[accentIndex].second

    private fun store(context: Context) = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun load(context: Context) {
        val saved = store(context)
        accentIndex = saved.getInt("accent", 0).coerceIn(ACCENTS.indices)
        iconSize = saved.getInt("icon_size", 48).coerceIn(ICON_SIZES.first(), ICON_SIZES.last())
        showRecent = saved.getBoolean("show_recent", true)
    }

    fun nextAccent(context: Context) {
        accentIndex = (accentIndex + 1) % ACCENTS.size
        store(context).edit().putInt("accent", accentIndex).apply()
    }

    fun nextIconSize(context: Context) {
        iconSize = ICON_SIZES[(ICON_SIZES.indexOf(iconSize) + 1) % ICON_SIZES.size]
        store(context).edit().putInt("icon_size", iconSize).apply()
    }

    fun setRecent(context: Context, value: Boolean) {
        showRecent = value
        store(context).edit().putBoolean("show_recent", value).apply()
    }

    val accentName: String get() = ACCENTS[accentIndex].first
}

@Composable
fun AppearanceSettings() {
    val context = LocalContext.current
    TextButton({ Appearance.nextAccent(context) }) { Text("Warna aksen: ${Appearance.accentName}") }
    TextButton({ Appearance.nextIconSize(context) }) { Text("Ukuran ikon laci: ${Appearance.iconSize}") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Tampilkan aplikasi terbaru ")
        Switch(Appearance.showRecent, { Appearance.setRecent(context, it) })
    }
}
