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
 * 4 vibrant, modern fintech themes (inspired by top-chart mobile apps like Nubank, Revolut, Robinhood)
 * with distinct multi-stop hero gradients, floating dock accents, and organic rounded geometry.
 */
enum class AppThemeStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val previewPrimary: Color,
    val previewBg: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val isDark: Boolean = false
) {
    OBSIDIANA_PRO(
        id = "OBSIDIANA_PRO",
        label = "Obsidiana Trading",
        subtitle = "Estilo TradingView / Webull oscuro de alto contraste",
        previewPrimary = Color(0xFF089981),
        previewBg = Color(0xFF131722),
        heroGradientStart = Color(0xFF0B1220),
        heroGradientEnd = Color(0xFF172133),
        isDark = true
    ),
    PASTEL_DIA(
        id = "PASTEL_DIA",
        label = "Lila Fintech",
        subtitle = "Violeta vibrante y tarjetas suaves",
        previewPrimary = Color(0xFF6347F5),
        previewBg = Color(0xFFF6F5FC),
        heroGradientStart = Color(0xFF563CEB),
        heroGradientEnd = Color(0xFF9356FF),
        isDark = false
    ),
    ARENA_CALIDA(
        id = "ARENA_CALIDA",
        label = "Coral Solar",
        subtitle = "Atardecer coral y crema cálida",
        previewPrimary = Color(0xFFE5534B),
        previewBg = Color(0xFFFFF7F2),
        heroGradientStart = Color(0xFFE2494B),
        heroGradientEnd = Color(0xFFF58E3C),
        isDark = false
    ),
    BOSQUE_MENTA(
        id = "BOSQUE_MENTA",
        label = "Menta Viva",
        subtitle = "Esmeralda fresca y turquesa",
        previewPrimary = Color(0xFF0E8F6B),
        previewBg = Color(0xFFF1FAF6),
        heroGradientStart = Color(0xFF0B8562),
        heroGradientEnd = Color(0xFF16A6BA),
        isDark = false
    ),
    NOCHE_SUAVE(
        id = "NOCHE_SUAVE",
        label = "Noche Neón",
        subtitle = "Oscuro elegante con brillo índigo",
        previewPrimary = Color(0xFF8C9EFF),
        previewBg = Color(0xFF0E121D),
        heroGradientStart = Color(0xFF232C57),
        heroGradientEnd = Color(0xFF54308A),
        isDark = true
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: OBSIDIANA_PRO
    }
}

private val ObsidianaProColorScheme = darkColorScheme(
    primary = Color(0xFF089981),           // TradingView institutional bullish emerald
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF0E3831),
    onPrimaryContainer = Color(0xFF7AF0D8),
    secondary = Color(0xFFF59E0B),         // Burnished gold brand accent (matches Scalping Mochila shield)
    onSecondary = Color(0xFF1F1400),
    secondaryContainer = Color(0xFF3A2909),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFF2962FF),          // TradingView signature cobalt blue accent
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF13295E),
    onTertiaryContainer = Color(0xFFBFD4FF),
    error = Color(0xFFF23645),             // TradingView institutional bearish crimson
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF47141C),
    onErrorContainer = Color(0xFFFFC7CD),
    background = Color(0xFF131722),        // Layered charcoal-navy canvas (zero pure black eye strain)
    onBackground = Color(0xFFE6E9F0),
    surface = Color(0xFF1E222D),           // Elevated card layer
    onSurface = Color(0xFFE6E9F0),
    surfaceVariant = Color(0xFF252A38),
    onSurfaceVariant = Color(0xFF9598A1),
    surfaceContainerLowest = Color(0xFF0E121B),
    surfaceContainerLow = Color(0xFF181C27),
    surfaceContainer = Color(0xFF1E222D),
    surfaceContainerHigh = Color(0xFF262B38),
    surfaceContainerHighest = Color(0xFF2E3444),
    outline = Color(0xFF363C4E),
    outlineVariant = Color(0xFF2A2E39)
)

private val LilaFintechColorScheme = lightColorScheme(
    primary = Color(0xFF6347F5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE6FF),
    onPrimaryContainer = Color(0xFF2F189C),
    secondary = Color(0xFF0E9F72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F7EC),
    onSecondaryContainer = Color(0xFF06593F),
    tertiary = Color(0xFFEA7A36),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBDD),
    onTertiaryContainer = Color(0xFF8C3B0B),
    error = Color(0xFFE04867),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4EA),
    onErrorContainer = Color(0xFF8E1A35),
    background = Color(0xFFF6F5FC),
    onBackground = Color(0xFF18162B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF18162B),
    surfaceVariant = Color(0xFFEEEBF9),
    onSurfaceVariant = Color(0xFF5F5A7A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF9FE),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0EDF9),
    surfaceContainerHighest = Color(0xFFE6E1F5),
    outline = Color(0xFFDAD4EE),
    outlineVariant = Color(0xFFECE8F7)
)

private val CoralSolarColorScheme = lightColorScheme(
    primary = Color(0xFFE24E4B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5E0),
    onPrimaryContainer = Color(0xFF8A1F1D),
    secondary = Color(0xFF128C7E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F4F0),
    onSecondaryContainer = Color(0xFF085249),
    tertiary = Color(0xFFF08B32),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBD6),
    onTertiaryContainer = Color(0xFF874408),
    error = Color(0xFFD93855),
    onError = Color.White,
    errorContainer = Color(0xFFFFE2E8),
    onErrorContainer = Color(0xFF89162E),
    background = Color(0xFFFFF7F2),
    onBackground = Color(0xFF281915),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF281915),
    surfaceVariant = Color(0xFFFAECE4),
    onSurfaceVariant = Color(0xFF725A52),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFBF8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFAECE4),
    surfaceContainerHighest = Color(0xFFF3E1D6),
    outline = Color(0xFFEAD5C8),
    outlineVariant = Color(0xFFF4E6DD)
)

private val MentaVivaColorScheme = lightColorScheme(
    primary = Color(0xFF0E8F6B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F5E9),
    onPrimaryContainer = Color(0xFF06503B),
    secondary = Color(0xFF1B76D2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEDFF),
    onSecondaryContainer = Color(0xFF0C427D),
    tertiary = Color(0xFFE69128),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEED6),
    onTertiaryContainer = Color(0xFF824B05),
    error = Color(0xFFE04867),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4EA),
    onErrorContainer = Color(0xFF8E1A35),
    background = Color(0xFFF1FAF6),
    onBackground = Color(0xFF10241E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10241E),
    surfaceVariant = Color(0xFFE3F4EC),
    onSurfaceVariant = Color(0xFF47665B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FCFA),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE3F4EC),
    surfaceContainerHighest = Color(0xFFD5ECE2),
    outline = Color(0xFFC7E2D6),
    outlineVariant = Color(0xFFDCEEE6)
)

private val NocheNeonColorScheme = darkColorScheme(
    primary = Color(0xFF9B8CFF),
    onPrimary = Color(0xFF101324),
    primaryContainer = Color(0xFF2B275C),
    onPrimaryContainer = Color(0xFFE7E2FF),
    secondary = Color(0xFF4CE0B3),
    onSecondary = Color(0xFF0A1D18),
    secondaryContainer = Color(0xFF124639),
    onSecondaryContainer = Color(0xFFC9FAEA),
    tertiary = Color(0xFFFFB86C),
    onTertiary = Color(0xFF221506),
    tertiaryContainer = Color(0xFF563712),
    onTertiaryContainer = Color(0xFFFFE9CD),
    error = Color(0xFFFF7B98),
    onError = Color(0xFF2B0B14),
    errorContainer = Color(0xFF631E31),
    onErrorContainer = Color(0xFFFFDAE3),
    background = Color(0xFF0E121D),
    onBackground = Color(0xFFF3F5FC),
    surface = Color(0xFF151B2C),
    onSurface = Color(0xFFF3F5FC),
    surfaceVariant = Color(0xFF1E263D),
    onSurfaceVariant = Color(0xFFA7B3CF),
    surfaceContainerLowest = Color(0xFF0E121D),
    surfaceContainerLow = Color(0xFF151B2C),
    surfaceContainer = Color(0xFF1B2338),
    surfaceContainerHigh = Color(0xFF232D47),
    surfaceContainerHighest = Color(0xFF2C3857),
    outline = Color(0xFF334163),
    outlineVariant = Color(0xFF26314D)
)

val ScalpingShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun ScalpingMochilaTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.OBSIDIANA_PRO,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.OBSIDIANA_PRO -> ObsidianaProColorScheme
        AppThemeStyle.PASTEL_DIA -> LilaFintechColorScheme
        AppThemeStyle.ARENA_CALIDA -> CoralSolarColorScheme
        AppThemeStyle.BOSQUE_MENTA -> MentaVivaColorScheme
        AppThemeStyle.NOCHE_SUAVE -> NocheNeonColorScheme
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
        themeStyle = if (darkTheme) AppThemeStyle.OBSIDIANA_PRO else AppThemeStyle.PASTEL_DIA,
        content = content
    )
}
