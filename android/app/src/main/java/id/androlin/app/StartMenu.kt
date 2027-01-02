package id.androlin.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Menu Mulai: pencarian aplikasi atau perintah, sematan, terbaru, dan semua aplikasi. */
@Composable
fun StartMenu(
    apps: List<AppEntry>,
    pinned: Set<String>,
    recent: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
    onCommand: (String) -> Unit,
    onSettings: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val text = query.trim()
    val found = apps.filter { it.label.contains(text, ignoreCase = true) }

    Surface(
        Modifier.fillMaxSize().padding(horizontal = 8.dp),
        shape = RoundedCornerShape(18.dp),
        color = Term.Panel,
        contentColor = Term.Text,
        border = BorderStroke(1.dp, Term.Border),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                prefix = { Text("$ ", color = Term.Green) },
                placeholder = { Text("aplikasi atau perintah", color = Term.Muted) },
                singleLine = true,
            )
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f).fillMaxWidth()) {
                fun heading(title: String) = item(key = title, span = { GridItemSpan(maxLineSpan) }) {
                    Text(title, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                }
                fun section(prefix: String, list: List<AppEntry>) = items(list, key = { prefix + it.key }) { app ->
                    AppTile(app, app.key in pinned, onOpen, onTogglePin)
                }
                if (text.isEmpty()) {
                    val own = apps.filter { it.key in pinned }
                    if (own.isNotEmpty()) {
                        heading("Disematkan")
                        section("p:", own)
                    }
                    if (recent.isNotEmpty()) {
                        heading("Terbaru")
                        section("r:", recent)
                    }
                    heading("Semua aplikasi (tahan untuk sematkan)")
                } else {
                    item(key = "command", span = { GridItemSpan(maxLineSpan) }) {
                        OutlinedButton({ onCommand(text) }, Modifier.fillMaxWidth()) {
                            Text("Jalankan di terminal: $text", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                section("a:", found)
            }
            TextButton(onSettings, Modifier.align(Alignment.End)) { Text("⚙ Setelan") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(app: AppEntry, pinned: Boolean, onOpen: (AppEntry) -> Unit, onTogglePin: (AppEntry) -> Unit) {
    Column(
        Modifier
            // Klik kanan tetikus sama dengan tekan lama.
            .pointerInput(app.key) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            onTogglePin(app)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .combinedClickable(onClick = { onOpen(app) }, onLongClick = { onTogglePin(app) })
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(app.icon, app.label, Modifier.size(Appearance.iconSize.dp))
        Text(
            (if (pinned) "• " else "") + app.label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
