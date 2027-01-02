package id.androlin.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Warna gaya "jendela ubin" Linux dengan sudut membulat. */
object Term {
    val Background = Color(0xFF0A0D14)
    val Panel = Color(0xF2161B28)
    val Window = Color(0xF211151F)
    val Border = Color(0xFF3A4356)
    val Text = Color(0xFFE6EAF2)
    val Muted = Color(0xFF8B97AD)
    val Green = Color(0xFF8AE234)
    val Orange = Color(0xFFE95420)
    val Yellow = Color(0xFFF4C542)
}

private fun monospace(base: Typography = Typography()) = Typography(
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Monospace),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Monospace),
    titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Monospace),
    bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.Monospace),
    bodySmall = base.bodySmall.copy(fontFamily = FontFamily.Monospace),
    labelLarge = base.labelLarge.copy(fontFamily = FontFamily.Monospace),
    labelMedium = base.labelMedium.copy(fontFamily = FontFamily.Monospace),
    labelSmall = base.labelSmall.copy(fontFamily = FontFamily.Monospace),
)

@Composable
fun AndrolinTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Appearance.accent,
        onPrimary = Term.Background,
        background = Term.Background,
        surface = Term.Background,
        onSurface = Term.Text,
        outline = Term.Border,
    )
    MaterialTheme(colorScheme = colors, typography = monospace(), content = content)
}

/** Kotak mirip jendela: bilah judul tipis dan isi. */
@Composable
fun Window(
    title: String,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val edge = if (focused) Appearance.accent else Term.Border
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Term.Window,
        contentColor = Term.Text,
        border = BorderStroke(2.dp, edge),
    ) {
        Column(Modifier.clickable(onClick = onClick)) {
            Surface(Modifier.fillMaxWidth(), color = edge, contentColor = if (focused) Term.Background else Term.Text) {
                Text(title, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start,
                content = content,
            )
        }
    }
}
