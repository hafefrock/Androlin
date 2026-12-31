package id.androlin.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Folder yang terlihat di Ubuntu sebagai /root/shared. */
fun sharedDir(context: Context) = File(context.filesDir, "shared").apply { mkdirs() }

/**
 * Hanya berkas biasa langsung di folder bersama. Symlink buatan Ubuntu ditolak
 * agar berkas privat aplikasi tidak bisa ikut diekspor.
 */
private fun sharedFiles(context: Context): List<File> =
    sharedDir(context).listFiles().orEmpty()
        .filter { it.isFile && it.name != ".androlin-gui.sh" && !Files.isSymbolicLink(it.toPath()) }
        .sortedBy { it.name }

private fun displayName(context: Context, uri: Uri): String {
    val queried = context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
    val name = File(queried ?: "berkas").name
    return if (name.isBlank() || name == "." || name == "..") "berkas" else name
}

private fun importFile(context: Context, uri: Uri) {
    val name = displayName(context, uri)
    var target = File(sharedDir(context), name)
    var n = 1
    while (target.exists() || Files.isSymbolicLink(target.toPath())) {
        target = File(sharedDir(context), "${n++}-$name")
    }
    context.contentResolver.openInputStream(uri).use { input ->
        checkNotNull(input) { "berkas tidak bisa dibuka" }
        // CREATE_NEW tidak pernah menulis menembus symlink.
        Files.newOutputStream(target.toPath(), StandardOpenOption.CREATE_NEW).use { input.copyTo(it) }
    }
}

private fun export(context: Context, file: File, uri: Uri) {
    context.contentResolver.openOutputStream(uri).use { output ->
        checkNotNull(output) { "tujuan tidak bisa ditulis" }
        file.inputStream().use { it.copyTo(output) }
    }
}

private fun share(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/octet-stream")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, file.name))
}

@Composable
fun SharedFilesCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(sharedFiles(context)) }
    var exporting by remember { mutableStateOf<String?>(null) }

    fun inBackground(done: String, work: () -> Unit) {
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching { work() }.fold({ done }, { "Gagal: ${it.message}" })
            }
            files = sharedFiles(context)
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) inBackground("Berkas diimpor") { uris.forEach { importFile(context, it) } }
    }
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val file = sharedFiles(context).find { it.name == exporting }
        if (uri != null && file != null) inBackground("Berkas disimpan") { export(context, file, uri) }
    }

    Column {
        Text("Berkas bersama (/root/shared)", style = MaterialTheme.typography.titleMedium)
        Row {
            TextButton({ importer.launch(arrayOf("*/*")) }) { Text("Impor") }
            TextButton({ files = sharedFiles(context) }) { Text("Segarkan") }
        }
        files.forEach { file ->
            Text(file.name)
            Row {
                TextButton({
                    exporting = file.name
                    exporter.launch(file.name)
                }) { Text("Simpan ke...") }
                TextButton({
                    runCatching { share(context, file) }.onFailure {
                        Toast.makeText(context, "Gagal: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Bagikan") }
            }
        }
    }
}
