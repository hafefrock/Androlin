package id.androlin.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val info = runCatching { NativeBridge.coreInfo() }
            .getOrElse { "Gagal memuat inti Rust: ${it.message}" }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(24.dp)) {
                        Text("Androlin", style = MaterialTheme.typography.headlineMedium)
                        Text(info)
                        Text("ABI perangkat: ${Build.SUPPORTED_ABIS.joinToString()}")
                        Text("ABI 32-bit: ${if (Build.SUPPORTED_32_BIT_ABIS.isEmpty()) "tidak ada" else "ada"}")
                    }
                }
            }
        }
    }
}
