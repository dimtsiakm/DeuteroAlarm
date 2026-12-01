package gr.deftero.alarm.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Pastel {
    val Cream = Color(0xFFFFF8F0)
    val Lavender = Color(0xFFCDB4DB)
    val LavenderDeep = Color(0xFF9D7FB8)
    val Pink = Color(0xFFFFC8DD)
    val PinkDeep = Color(0xFFF497B6)
    val Blue = Color(0xFFBDE0FE)
    val BlueDeep = Color(0xFF7FB3E8)
    val Mint = Color(0xFFCDEAC0)
    val MintDeep = Color(0xFF7DBE92)
    val Peach = Color(0xFFFFDAB9)
    val PeachDeep = Color(0xFFF2A57A)
    val Butter = Color(0xFFFFF1B8)
    val Ink = Color(0xFF3D3A4B)
    val InkSoft = Color(0xFF7A7590)

    val bars = listOf(Lavender, Pink, Blue, Mint, Peach)
}

private val scheme = lightColorScheme(
    primary = Pastel.LavenderDeep,
    onPrimary = Color.White,
    primaryContainer = Pastel.Lavender,
    onPrimaryContainer = Pastel.Ink,
    secondary = Pastel.PinkDeep,
    onSecondary = Color.White,
    secondaryContainer = Pastel.Pink,
    tertiary = Pastel.MintDeep,
    background = Pastel.Cream,
    onBackground = Pastel.Ink,
    surface = Color.White,
    onSurface = Pastel.Ink,
    surfaceVariant = Color(0xFFF3EEF8),
    onSurfaceVariant = Pastel.InkSoft,
    outline = Pastel.Lavender,
)

private val type = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Pastel.Ink),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Pastel.Ink),
    bodyMedium = TextStyle(fontSize = 15.sp, color = Pastel.Ink),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
)

@Composable
fun PastelTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}

/** Απαλό φόντο με διαβαθμίσεις και «σύννεφα» χρώματος. */
@Composable
fun PastelBackground(
    top: Color = Pastel.Lavender,
    middle: Color = Pastel.Pink,
    bottom: Color = Pastel.Blue,
) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(top.copy(alpha = 0.55f), middle.copy(alpha = 0.35f), bottom.copy(alpha = 0.45f), Pastel.Cream),
            ),
        )
        drawCircle(
            Brush.radialGradient(
                listOf(Pastel.Peach.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(size.width * 0.9f, size.height * 0.12f),
                radius = size.width * 0.55f,
            ),
            radius = size.width * 0.55f,
            center = Offset(size.width * 0.9f, size.height * 0.12f),
        )
        drawCircle(
            Brush.radialGradient(
                listOf(Pastel.Mint.copy(alpha = 0.5f), Color.Transparent),
                center = Offset(size.width * 0.05f, size.height * 0.62f),
                radius = size.width * 0.6f,
            ),
            radius = size.width * 0.6f,
            center = Offset(size.width * 0.05f, size.height * 0.62f),
        )
    }
}

@Composable
fun PastelCard(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    alpha: Float = 0.82f,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = tint.copy(alpha = alpha),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}
