package io.github.yuuarr.flowcast.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Brand colours: fresh lime on near-black, soft lime-grey background. */
object Brand {
    val Lime = Color(0xFFD4F36B)
    val LimeSoft = Color(0xFFEAF8C0)
    val LimeDeep = Color(0xFF9DC72E)
    val Ink = Color(0xFF151515)
    val InkSoft = Color(0xFF2A2A2A)
    val Paper = Color(0xFFE9EDDF)
    val Mist = Color(0xFF8E9188)
    val Danger = Color(0xFFE5484D)
}

private val Light = lightColorScheme(
    // Ink buttons and text accents stay readable on the light background; lime is the highlight colour.
    primary = Brand.Ink, onPrimary = Color.White,
    primaryContainer = Brand.Lime, onPrimaryContainer = Brand.Ink,
    secondary = Brand.Ink, onSecondary = Color.White,
    secondaryContainer = Brand.Lime, onSecondaryContainer = Brand.Ink,
    tertiary = Brand.LimeDeep, onTertiary = Brand.Ink,
    background = Brand.Paper, onBackground = Brand.Ink,
    surface = Color.White, onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFEEF1E4), onSurfaceVariant = Color(0xFF55584F),
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
    surfaceContainerLow = Color.White, surfaceContainerLowest = Color.White,
    outline = Color(0xFFADB2A2), outlineVariant = Color(0xFFD6DACB),
    error = Brand.Danger, errorContainer = Color(0xFFFFE4E1), onErrorContainer = Color(0xFF5C0F12),
)

private val Dark = darkColorScheme(
    primary = Brand.Lime, onPrimary = Brand.Ink,
    primaryContainer = Color(0xFF34401A), onPrimaryContainer = Brand.LimeSoft,
    secondary = Color.White, onSecondary = Brand.Ink,
    secondaryContainer = Brand.Lime, onSecondaryContainer = Brand.Ink,
    tertiary = Brand.LimeDeep, onTertiary = Brand.Ink,
    background = Color(0xFF080907), onBackground = Color.White,
    surface = Color(0xFF1E201B), onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2F28), onSurfaceVariant = Color(0xFFBDC0B5),
    surfaceContainer = Color(0xFF1E201B), surfaceContainerHigh = Color(0xFF262922),
    surfaceContainerHighest = Color(0xFF2E3129), surfaceContainerLow = Color(0xFF1E201B),
    surfaceContainerLowest = Color(0xFF161813),
    outline = Color(0xFF63675B), outlineVariant = Color(0xFF3A3E35),
    error = Color(0xFFFF6B6B),
)

private val Shapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val base = Typography()
private val Type = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
)

@Composable
fun FlowcastTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = Shapes, typography = Type, content = content)
}
