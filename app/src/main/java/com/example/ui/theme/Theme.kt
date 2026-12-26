package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 4 selectable visual themes persisted in SharedPreferences so the user
 * can switch the entire interface live with 1 tap.
 */
enum class AppThemeStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val previewPrimary: Color,
    val previewBg: Color,
    val isDark: Boolean = false
) {
    PASTEL_DIA(
        id = "PASTEL_DIA",
        label = "Pastel Día",
        subtitle = "Cielo suave y tarjetas limpias",
        previewPrimary = Color(0xFF3E6AE1),
        previewBg = Color(0xFFF4F7FB),
        isDark = false
    ),
    ARENA_CALIDA(
        id = "ARENA_CALIDA",
        label = "Arena Cálida",
        subtitle = "Marfil cálido y terracota",
        previewPrimary = Color(0xFFC46334),
        previewBg = Color(0xFFFAF5EE),
        isDark = false
    ),
    BOSQUE_MENTA(
        id = "BOSQUE_MENTA",
        label = "Bosque Menta",
        subtitle = "Menta botánica y esmeralda",
        previewPrimary = Color(0xFF147A5B),
        previewBg = Color(0xFFF0F7F4),
        isDark = false
    ),
    NOCHE_SUAVE(
        id = "NOCHE_SUAVE",
        label = "Noche Suave",
        subtitle = "Crepúsculo oscuro descansado",
        previewPrimary = Color(0xFF8FB0FF),
        previewBg = Color(0xFF121824),
        isDark = true
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: PASTEL_DIA
    }
}

private val PastelLightColorScheme = lightColorScheme(
    primary = CyanLab,
    onPrimary = Color.White,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = EmeraldPrimary,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldOnContainer,
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    error = CrimsonBlocked,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonOnContainer,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = Color(0xFFE4ECF7),
    outline = SlateBorder,
    outlineVariant = Color(0xFFE4EBF4)
)

private val ArenaCalidaColorScheme = lightColorScheme(
    primary = Color(0xFFC46334),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFDE6D8),
    onPrimaryContainer = Color(0xFF7B3312),
    secondary = Color(0xFF2D7D63),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3EA),
    onSecondaryContainer = Color(0xFF124D3A),
    tertiary = Color(0xFF3E6D9C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDFEBF7),
    onTertiaryContainer = Color(0xFF1D4369),
    error = CrimsonBlocked,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonOnContainer,
    background = Color(0xFFFAF5EE),
    onBackground = Color(0xFF2B211A),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF2B211A),
    surfaceVariant = Color(0xFFF3EAE0),
    onSurfaceVariant = Color(0xFF6B5B4E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFBF5),
    surfaceContainer = Color(0xFFFFFDF9),
    surfaceContainerHigh = Color(0xFFF3EAE0),
    surfaceContainerHighest = Color(0xFFEAE0D4),
    outline = Color(0xFFDDD0C2),
    outlineVariant = Color(0xFFEBE1D6)
)

private val BosqueMentaColorScheme = lightColorScheme(
    primary = Color(0xFF147A5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F3E8),
    onPrimaryContainer = Color(0xFF0A4D38),
    secondary = Color(0xFF2D6CB5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEAF9),
    onSecondaryContainer = Color(0xFF174378),
    tertiary = Color(0xFFC67A28),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCECD7),
    onTertiaryContainer = Color(0xFF7A450A),
    error = CrimsonBlocked,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonOnContainer,
    background = Color(0xFFF0F7F4),
    onBackground = Color(0xFF132620),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF132620),
    surfaceVariant = Color(0xFFE4F1EC),
    onSurfaceVariant = Color(0xFF476359),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FBF9),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE4F1EC),
    surfaceContainerHighest = Color(0xFFD7EAE2),
    outline = Color(0xFFC6DDD4),
    outlineVariant = Color(0xFFDCEBE5)
)

private val PastelTwilightColorScheme = darkColorScheme(
    primary = Color(0xFF8FB0FF),
    onPrimary = TwilightBg,
    primaryContainer = Color(0xFF243866),
    onPrimaryContainer = Color(0xFFDBE6FF),
    secondary = Color(0xFF6CD9B4),
    onSecondary = TwilightBg,
    secondaryContainer = Color(0xFF164A39),
    onSecondaryContainer = Color(0xFFCFF7E8),
    tertiary = Color(0xFFF6C270),
    onTertiary = TwilightBg,
    tertiaryContainer = Color(0xFF5A3B12),
    onTertiaryContainer = Color(0xFFFEECC8),
    error = Color(0xFFF38DA0),
    onError = TwilightBg,
    errorContainer = Color(0xFF642334),
    onErrorContainer = Color(0xFFFEDBE2),
    background = TwilightBg,
    onBackground = TwilightTextPrimary,
    surface = TwilightSurface,
    onSurface = TwilightTextPrimary,
    surfaceVariant = TwilightCard,
    onSurfaceVariant = TwilightTextSecondary,
    surfaceContainerLowest = TwilightBg,
    surfaceContainerLow = TwilightSurface,
    surfaceContainer = TwilightCard,
    surfaceContainerHigh = Color(0xFF27344D),
    surfaceContainerHighest = Color(0xFF2F3E5B),
    outline = TwilightBorder,
    outlineVariant = TwilightBorder.copy(alpha = 0.65f)
)

val ScalpingShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ScalpingMochilaTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.PASTEL_DIA,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.PASTEL_DIA -> PastelLightColorScheme
        AppThemeStyle.ARENA_CALIDA -> ArenaCalidaColorScheme
        AppThemeStyle.BOSQUE_MENTA -> BosqueMentaColorScheme
        AppThemeStyle.NOCHE_SUAVE -> PastelTwilightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ScalpingShapes,
        content = content
    )
}

@Composable
fun ScalpingMochilaTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    ScalpingMochilaTheme(
        themeStyle = if (darkTheme) AppThemeStyle.NOCHE_SUAVE else AppThemeStyle.PASTEL_DIA,
        content = content
    )
}
