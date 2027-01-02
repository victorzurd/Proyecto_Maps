package es.uji.wise.maps.ui.theme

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import es.uji.wise.maps.R

// Temporary aliases for screens still using the original palette.
val WisePlum = Color(0xFF00685F)
val WiseOrange = Color(0xFFA36700)
val WiseOrangeContainer = Color(0xFFFFDDB8)
val WiseOnOrangeContainer = Color(0xFF653E00)
val WiseTeal = Color(0xFF00685F)
val WiseTealContainer = Color(0xFFD8F6F2)

private val WiseLightColorScheme = lightColorScheme(
    primary = Color(0xFF00685F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F6F2),
    onPrimaryContainer = Color(0xFF005049),
    secondary = Color(0xFF565E74),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDAE2FD),
    onSecondaryContainer = Color(0xFF3F465C),
    tertiary = Color(0xFF925B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDB8),
    onTertiaryContainer = Color(0xFF653E00),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF0B1C30),
    surface = Color.White,
    onSurface = Color(0xFF0B1C30),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEFF4FF),
    surfaceContainer = Color(0xFFE5EEFF),
    surfaceContainerHigh = Color(0xFFDCE9FF),
    surfaceContainerHighest = Color(0xFFD3E4FE),
    surfaceVariant = Color(0xFFEFF4FF),
    onSurfaceVariant = Color(0xFF3D4947),
    outline = Color(0xFF6D7A77),
    outlineVariant = Color(0xFFBCC9C6),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A)
)

private val WiseDarkColorScheme = darkColorScheme(
    primary = Color(0xFF6BD8CB),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF124E49),
    onPrimaryContainer = Color(0xFF89F5E7),
    secondary = Color(0xFFBEC6E0),
    secondaryContainer = Color(0xFF384560),
    onSecondaryContainer = Color(0xFFDAE2FD),
    tertiary = Color(0xFFFFB95F),
    onTertiary = Color(0xFF462A00),
    tertiaryContainer = Color(0xFF653E00),
    onTertiaryContainer = Color(0xFFFFDDB8),
    background = Color(0xFF0B1421),
    onBackground = Color(0xFFE5EEFF),
    surface = Color(0xFF142133),
    onSurface = Color(0xFFE5EEFF),
    surfaceContainerLowest = Color(0xFF0F1B2A),
    surfaceContainerLow = Color(0xFF1E2D41),
    surfaceContainer = Color(0xFF26364C),
    surfaceContainerHigh = Color(0xFF30415B),
    surfaceContainerHighest = Color(0xFF3A4B64),
    surfaceVariant = Color(0xFF1E2D41),
    onSurfaceVariant = Color(0xFFBCC9C6),
    outline = Color(0xFF899592),
    outlineVariant = Color(0xFF394954)
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val Inter = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.inter, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    }
)

private fun inter(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp,
        lineHeight = line.sp, letterSpacing = tracking.sp)

private val WiseTypography = Typography(
    headlineLarge = inter(32, 40, FontWeight.SemiBold, -0.32),
    headlineMedium = inter(26, 34, FontWeight.SemiBold, -0.26),
    headlineSmall = inter(22, 28, FontWeight.SemiBold),
    titleLarge = inter(18, 24, FontWeight.SemiBold),
    titleMedium = inter(16, 22, FontWeight.SemiBold),
    titleSmall = inter(14, 20, FontWeight.SemiBold),
    bodyLarge = inter(16, 24, FontWeight.Normal),
    bodyMedium = inter(14, 20, FontWeight.Normal),
    bodySmall = inter(12, 16, FontWeight.Normal),
    labelLarge = inter(14, 20, FontWeight.SemiBold, 0.14),
    labelMedium = inter(12, 16, FontWeight.SemiBold, 0.24),
    labelSmall = inter(11, 14, FontWeight.Medium, 0.33)
)

private val WiseShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun WiseMapsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) WiseDarkColorScheme else WiseLightColorScheme,
        typography = WiseTypography,
        shapes = WiseShapes,
        content = content
    )
}
