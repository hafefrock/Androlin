package id.androlin.app

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    // Naik setiap aktivitas kembali aktif, supaya daftar aplikasi dimuat ulang.
    private val resumeCount = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val core = CoreClient(applicationContext)
        val info = runCatching { NativeBridge.coreInfo() }
            .getOrElse { "Gagal memuat inti Rust: ${it.message}" }
        Appearance.load(applicationContext)
        setContent {
            val colors = darkColorScheme(primary = Appearance.accent, onPrimary = Color(0xFF101010))
            MaterialTheme(colorScheme = colors) {
                // Panel memakai latar gelap khusus, jadi warna teks bawaan harus ditetapkan di sini.
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    Desktop(core, info, resumeCount.intValue)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val shortcut = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
            event.isCtrlPressed && event.isAltPressed
        if (shortcut && Shortcuts.handler?.invoke(event.keyCode) == true) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        resumeCount.intValue++
    }

    override fun onDestroy() {
        // Data sudah tersimpan setiap ada perubahan; di sini hanya menutup basis data.
        if (isFinishing) runCatching { NativeBridge.shutdown() }
        super.onDestroy()
    }
}
