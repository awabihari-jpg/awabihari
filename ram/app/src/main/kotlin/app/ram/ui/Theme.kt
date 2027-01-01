package app.ram.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ram.R

object Ink {
    val Carbon = Color(0xFF070807)
    val Obsidian = Color(0xFF101210)
    val Ivory = Color(0xFFF3EEE5)
    val Clay = Color(0xFFB84F2F)
    val Gold = Color(0xFFC8A46A)
    val Forest = Color(0xFF16372F)
    val Steel = Color(0xFF8E9693)
    val Success = Color(0xFF87D8A1)
    val Warning = Color(0xFFE4B45B)
    val Error = Color(0xFFE56A67)
    val Rule = Color(0xFF262A27)
}

private val Serif = FontFamily(Font(R.font.rozha))
private val Sans = FontFamily(Font(R.font.poppins), Font(R.font.poppins_medium, FontWeight.Medium), Font(R.font.poppins_semibold, FontWeight.SemiBold))
private val Mono = FontFamily(Font(R.font.plex_mono), Font(R.font.plex_mono_medium, FontWeight.Medium))

object Type {
    val Display = TextStyle(fontFamily = Serif, fontSize = 38.sp, lineHeight = 44.sp, color = Ink.Ivory)
    val Title = TextStyle(fontFamily = Serif, fontSize = 30.sp, lineHeight = 36.sp, color = Ink.Ivory)
    val Head = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp, color = Ink.Ivory)
    val Body = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 24.sp, color = Ink.Ivory)
    val Small = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp, color = Ink.Steel)
    val Action = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, color = Ink.Ivory)
    val Figure = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, color = Ink.Ivory)
    val BigFigure = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 34.sp, color = Ink.Ivory)
}

@Composable
fun RamTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Ink.Clay, onPrimary = Ink.Ivory, background = Ink.Carbon, onBackground = Ink.Ivory, surface = Ink.Obsidian, onSurface = Ink.Ivory,
        surfaceVariant = Ink.Rule, onSurfaceVariant = Ink.Steel, outline = Ink.Steel, error = Ink.Error, surfaceContainerHigh = Ink.Obsidian,
        secondaryContainer = Ink.Forest, onSecondaryContainer = Ink.Ivory,
    ),
    content = content,
)

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, color: Color = Ink.Clay, enabled: Boolean = true, onClick: () -> Unit) = Box(
    modifier.clip(RoundedCornerShape(6.dp)).background(if (enabled) color else Ink.Rule)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).defaultMinSize(minHeight = 52.dp).padding(horizontal = 24.dp, vertical = 12.dp),
    contentAlignment = Alignment.Center,
) { Text(text, style = Type.Action, color = if (enabled) Ink.Ivory else Ink.Steel) }

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, color: Color = Ink.Ivory, onClick: () -> Unit) = Box(
    modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onClick).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
) { Text(text, style = Type.Body.copy(fontWeight = FontWeight.Medium), color = color) }

@Composable
fun Section(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Type.Head, modifier = modifier.padding(top = 28.dp, bottom = 8.dp).semantics { heading() })

@Composable
fun Rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.Rule))

/** One line of a list: words on the left, a figure on the right. */
@Composable
fun Line(title: String, sub: String? = null, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) = Row(
    modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(PaddingValues(vertical = 10.dp)), verticalAlignment = Alignment.CenterVertically,
) {
    androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(title, style = Type.Body)
        if (sub != null) Text(sub, style = Type.Small)
    }
    end()
}
