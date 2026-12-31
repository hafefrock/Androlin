package id.androlin.app

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import org.json.JSONObject

/** Mengunduh Ubuntu Base resmi, lalu memverifikasi dan mengekstraknya lewat inti Rust. */
object RootfsInstaller {
    private const val BASE = "https://cdimage.ubuntu.com/ubuntu-base/releases/26.04/release"

    private const val MIN_FREE = 500L * 1024 * 1024

    val arch: String get() = if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) "arm64" else "armhf"

    var status by mutableStateOf<String?>(null)
        private set

    var busy by mutableStateOf(false)
        private set

    fun target(context: Context) = File(context.filesDir, "linux/ubuntu/26.04/$arch")

    fun isInstalled(context: Context) = target(context).isDirectory

    @Synchronized
    fun install(context: Context) {
        if (busy) return
        busy = true
        val app = context.applicationContext
        thread {
            if (app.filesDir.usableSpace < MIN_FREE) {
                status = "Gagal: ruang kosong kurang dari ${MIN_FREE / 1_048_576} MB"
                busy = false
                return@thread
            }
            val name = "ubuntu-base-26.04.1-base-$arch.tar.gz"
            val archive = File(app.cacheDir, name)
            runCatching {
                status = "Mengambil SHA256SUMS..."
                val sums = open("$BASE/SHA256SUMS").use { it.reader().readText() }
                download("$BASE/$name", archive)
                status = "Memverifikasi dan mengekstrak..."
                val dest = target(app)
                dest.parentFile?.mkdirs()
                val reply = JSONObject(
                    NativeBridge.installRootfs(archive.path, sums, name, dest.path),
                )
                check(reply.getBoolean("ok")) { reply.optString("error") }
            }.onSuccess {
                status = "Rootfs $arch terpasang"
            }.onFailure {
                status = "Gagal: ${it.message}"
            }
            archive.delete()
            busy = false
        }
    }

    @Synchronized
    fun remove(context: Context) {
        if (busy) return
        busy = true
        val dest = target(context.applicationContext)
        status = "Menghapus Ubuntu..."
        thread {
            status = runCatching {
                val reply = JSONObject(NativeBridge.removeRootfs(dest.path))
                check(reply.getBoolean("ok")) { reply.optString("error") }
                "Ubuntu dihapus"
            }.getOrElse { "Gagal: ${it.message}" }
            busy = false
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).run {
        connectTimeout = 15_000
        readTimeout = 30_000
        check(responseCode == 200) { "HTTP $responseCode untuk $url" }
        inputStream
    }

    private fun download(url: String, file: File) {
        open(url).use { input ->
            file.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    total += n
                    status = "Mengunduh: ${total / 1_048_576} MB"
                }
            }
        }
    }
}
