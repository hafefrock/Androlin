package id.androlin.app

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private data class View(
    val lines: List<String> = emptyList(),
    val cursorRow: Int = -1,
    val cursorColumn: Int = -1,
    val appCursor: Boolean = false,
    val scroll: Int = 0,
)

/** Sesi yang diminta dibuka dari panel Tugas. */
object TerminalSelection {
    var requested: Int? = null
    /** Perintah dari menu Mulai, dijalankan di sesi baru. */
    var command: String? = null
}

private const val ESC = "\u001b"
private val SENTINEL = TextFieldValue("  ", TextRange(2))

private fun sessionIds(core: CoreClient): List<Int> {
    val ids = core.ask("term_list")?.optJSONArray("ids") ?: JSONArray()
    return List(ids.length()) { ids.getInt(it) }
}

@Composable
fun TerminalPanel(core: CoreClient) {
    val context = LocalContext.current
    if (!RootfsInstaller.isInstalled(context)) {
        Surface(Modifier.fillMaxSize(), color = Term.Background, contentColor = Term.Text) {
            Text("Pasang Ubuntu dulu lewat menu ⚙.", Modifier.padding(16.dp))
        }
        TerminalSelection.command = null
        return
    }

    var sessions by remember { mutableStateOf(sessionIds(core)) }
    var current by rememberSaveable { mutableIntStateOf(sessions.lastOrNull() ?: 0) }
    var size by remember { mutableStateOf(0 to 0) } // baris, kolom
    var view by remember { mutableStateOf(View()) }
    var exit by remember { mutableStateOf<Int?>(null) }
    var scroll by remember { mutableIntStateOf(0) }
    var ctrl by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(SENTINEL) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun open() {
        val reply = core.ask("term_open") {
            put("native_dir", context.applicationInfo.nativeLibraryDir)
            put("rootfs", RootfsInstaller.target(context).path)
            put("tmp_dir", File(context.cacheDir, "proot").path)
            put("shared_dir", sharedDir(context).path)
            put("rows", size.first)
            put("cols", size.second)
        }
        error = if (reply == null) core.error else null
        sessions = sessionIds(core)
        if (reply != null) {
            current = reply.getInt("id")
            activeProfile(context)?.let { profile ->
                core.ask("term_write") {
                    put("id", current)
                    put("data", profile.command + "\r")
                }
            }
        }
    }

    fun send(data: String) {
        if (data.isEmpty()) return
        var out = data
        if (ctrl) {
            val c = data[0].uppercaseChar()
            if (c in '@'..'_') out = (c.code - 64).toChar() + data.drop(1)
            ctrl = false
        }
        scroll = 0
        core.ask("term_write") {
            put("id", current)
            put("data", out)
        }
    }

    fun arrow(letter: Char) = send(ESC + (if (view.appCursor) "O" else "[") + letter)

    LaunchedEffect(Unit) {
        TerminalSelection.requested?.let { if (it in sessions) current = it }
        TerminalSelection.requested = null
    }
    LaunchedEffect(size.first > 0) {
        if (size.first > 0) {
            val command = TerminalSelection.command
            TerminalSelection.command = null
            if (command != null) {
                open()
                if (error == null) send(command + "\r")
            } else if (sessions.isEmpty()) {
                open()
            }
        }
    }
    LaunchedEffect(current, size) {
        if (current in sessions && size.first > 0) {
            core.ask("term_resize") {
                put("id", current)
                put("rows", size.first)
                put("cols", size.second)
            }
        }
    }
    LaunchedEffect(current, scroll, sessions) {
        view = View()
        exit = null
    }
    WhileVisible(current, scroll, sessions) {
        var seen = 0L
        while (current in sessions) {
            val reply = core.ask("term_read") {
                put("id", current)
                put("seen", seen)
                put("scroll", scroll)
            } ?: break
            exit = if (reply.isNull("exit")) null else reply.getInt("exit")
            if (reply.getBoolean("changed")) {
                seen = reply.getLong("version")
                view = reply.toView()
            }
            delay(80)
        }
    }

    Surface(Modifier.fillMaxSize(), color = Term.Background, contentColor = Term.Text) {
        Column {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                sessions.forEachIndexed { index, id ->
                    TextButton({ current = id; scroll = 0 }) {
                        Text(if (id == current) "[Sesi ${index + 1}]" else "Sesi ${index + 1}")
                    }
                }
                TextButton({ open() }) { Text("+ Baru") }
                TextButton(
                    {
                        core.ask("term_close") { put("id", current) }
                        sessions = sessionIds(core)
                        current = sessions.lastOrNull() ?: 0
                    },
                    enabled = current in sessions,
                ) { Text("Tutup") }
                TextButton(
                    {
                        val text = core.ask("term_text") { put("id", current) }?.getString("text")
                        notice = if (text != null) saveOutput(context, text) else core.error
                    },
                    enabled = current in sessions,
                ) { Text("Simpan") }
            }
            error?.let { Text(it, color = Color.Red) }
            notice?.let { Text(it, Modifier.clickable { notice = null }, color = Color.Green) }
            exit?.let { Text("Proses selesai, kode $it", color = Color.Yellow) }

            val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = terminalFontSize(context).sp, color = Color(0xFFDDDDDD))
            val measurer = rememberTextMeasurer()
            val cell = remember(measurer, style.fontSize) { measurer.measure("MMMMMMMMMM", style).size }
            val cellHeight = with(LocalDensity.current) { cell.height.toDp() }
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().clickable {
                    focus.requestFocus()
                    keyboard?.show()
                }.pointerInput(Unit) {
                    // Roda tetikus menggulir riwayat.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type != PointerEventType.Scroll) continue
                            val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            val from = if (view.lines.isEmpty()) scroll else view.scroll
                            if (delta < 0) scroll = from + 3
                            if (delta > 0) scroll = (from - 3).coerceAtLeast(0)
                        }
                    }
                },
            ) {
                val rows = constraints.maxHeight / cell.height
                val columns = constraints.maxWidth * 10 / cell.width
                LaunchedEffect(rows, columns) {
                    if (rows >= 2 && columns >= 10) size = rows to columns
                }
                Column {
                    view.lines.forEachIndexed { row, line ->
                        val text = buildAnnotatedString {
                            if (row == view.cursorRow) {
                                val padded = line.padEnd(view.cursorColumn + 1)
                                val column = view.cursorColumn.coerceIn(0, padded.length - 1)
                                append(padded.substring(0, column))
                                withStyle(SpanStyle(color = Color.Black, background = Color.White)) {
                                    append(padded[column])
                                }
                                append(padded.substring(column + 1))
                            } else {
                                append(line)
                            }
                        }
                        Text(text, Modifier.height(cellHeight), style = style, maxLines = 1, softWrap = false)
                    }
                }
                // Kolom teks tak terlihat untuk menerima ketikan dari papan ketik.
                BasicTextField(
                    value = field,
                    onValueChange = { new ->
                        val old = field.text
                        val same = old.commonPrefixWith(new.text).length
                        val added = new.text.substring(same)
                        send("\u007f".repeat(old.length - same) + added.replace('\n', '\r'))
                        field = if (new.text.length < 2 || new.text.length > 200 || '\n' in added) SENTINEL else new
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.size(1.dp).alpha(0f).focusRequester(focus).onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val code = event.nativeKeyEvent.keyCode
                        when {
                            event.key == Key.DirectionUp -> arrow('A')
                            event.key == Key.DirectionDown -> arrow('B')
                            event.key == Key.DirectionRight -> arrow('C')
                            event.key == Key.DirectionLeft -> arrow('D')
                            event.key == Key.Tab -> send("\t")
                            event.key == Key.Escape -> send(ESC)
                            event.isCtrlPressed && code in android.view.KeyEvent.KEYCODE_A..android.view.KeyEvent.KEYCODE_Z ->
                                send((code - android.view.KeyEvent.KEYCODE_A + 1).toChar().toString())
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    },
                )
            }

            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton({ send(ESC) }) { Text("Esc") }
                TextButton({ send("\t") }) { Text("Tab") }
                TextButton({ ctrl = !ctrl }) { Text(if (ctrl) "[Ctrl]" else "Ctrl") }
                TextButton({ send("\u0003") }) { Text("^C") }
                TextButton({ arrow('A') }) { Text("↑") }
                TextButton({ arrow('B') }) { Text("↓") }
                TextButton({ arrow('D') }) { Text("←") }
                TextButton({ arrow('C') }) { Text("→") }
                TextButton({ scroll = view.scroll + size.first / 2 }) { Text("Riwayat ▲") }
                TextButton({ scroll = (view.scroll - size.first / 2).coerceAtLeast(0) }) { Text("▼") }
            }
        }
    }
}

/** Nama berkas baru setiap kali; tidak menimpa atau mengikuti tautan yang sudah ada. */
private fun saveOutput(context: Context, text: String): String = runCatching {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val file = File(sharedDir(context), "sesi-$stamp.txt")
    check(file.createNewFile()) { "berkas sudah ada, coba lagi" }
    file.writeText(text)
    "Disimpan di folder bersama: ${file.name}"
}.getOrElse { "Gagal menyimpan: ${it.message}" }

private fun JSONObject.toView(): View {
    val lines = getJSONArray("lines")
    val cursor = optJSONArray("cursor")
    return View(
        lines = List(lines.length()) { lines.getString(it) },
        cursorRow = cursor?.getInt(0) ?: -1,
        cursorColumn = cursor?.getInt(1) ?: -1,
        appCursor = getBoolean("app_cursor"),
        scroll = getInt("scroll"),
    )
}
