package id.androlin.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableIntStateOf

class MainActivity : ComponentActivity() {
    // Naik setiap aktivitas kembali aktif, supaya daftar aplikasi dimuat ulang.
    private val resumeCount = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val core = CoreClient(applicationContext)
        val info = runCatching { NativeBridge.coreInfo() }
            .getOrElse { "Gagal memuat inti Rust: ${it.message}" }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Desktop(core, info, resumeCount.intValue)
            }
        }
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
