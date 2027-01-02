package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Tokens de superficie de marca MOCHILA para cabecera, barra inferior y motivos F1/F2.
 * Mantiene los colores semánticos de mercado (Alza/Baja/Volatilidad) estrictamente separados del tema.
 */
@Immutable
data class MochilaBrandTokens(
    val headerBg: Color,
    val headerContent: Color,
    val headerSubtle: Color,
    val headerDivider: Color,
    val dockBg: Color,
    val dockDivider: Color,
    val dockActivePill: Color,
    val dockActiveContent: Color,
    val dockInactiveContent: Color,
    val watermarkStroke: Color,
    val watermarkFill: Color,
    val heroBannerBg: Color,
    val heroBannerContent: Color,
    val isDarkCanvas: Boolean,
    val canvasGradientTop: Color = Color(0xFF0E3022),
    val canvasGradientBottom: Color = Color(0xFF184B36),
    val onCanvasAccent: Color = Color(0xFF9EE2BD),
    val chipContainer: Color = Color(0xFF1C4E39),
    val chipContent: Color = Color(0xFFF3EFE5),
    val chipSelectedContainer: Color = Color(0xFFFAF6EE),
    val chipSelectedContent: Color = Color(0xFF123526)
)

val LocalMochilaTokens = staticCompositionLocalOf {
    MochilaBrandTokens(
        headerBg = Color(0xFF0D2B1F),
        headerContent = Color(0xFFF7F4EC),
        headerSubtle = Color(0xFFC7DBD0),
        headerDivider = Color(0xFF285843),
        dockBg = Color(0xFF0D2B1F),
        dockDivider = Color(0xFF244D3B),
        dockActivePill = Color(0xFF2C664B),
        dockActiveContent = Color(0xFFFFFFFF),
        dockInactiveContent = Color(0xFFB7CFC1),
        watermarkStroke = Color(0xFF2B684E),
        watermarkFill = Color(0xFF1E523C),
        heroBannerBg = Color(0xFF102E22),
        heroBannerContent = Color(0xFFF7F4EC),
        isDarkCanvas = true,
        canvasGradientTop = Color(0xFF0E3022),
        canvasGradientBottom = Color(0xFF184B36),
        onCanvasAccent = Color(0xFF9EE2BD),
        chipContainer = Color(0xFF1B4C38),
        chipContent = Color(0xFFF3EFE5),
        chipSelectedContainer = Color(0xFFFAF6EE),
        chipSelectedContent = Color(0xFF123526)
    )
}

/**
 * Cuatro temas oficiales aprobados de MOCHILA (M-02 / VIS-03):
 * Bosque, Marfil, Salvia y Lavanda.
 * Todos conservan exactamente la misma funcionalidad y roles semánticos de mercado.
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
    BOSQUE(
        id = "BOSQUE",
        label = "Bosque",
        subtitle = "Pino profundo con tarjetas marfil de alto contraste",
        previewPrimary = Color(0xFF153B2C),
        previewBg = Color(0xFF1E4F3C),
        heroGradientStart = Color(0xFF102E22),
        heroGradientEnd = Color(0xFF1B4B38),
        isDark = false
    ),
    MARFIL(
        id = "MARFIL",
        label = "Marfil",
        subtitle = "Lienzo cálido luminoso con acento pino limpio",
        previewPrimary = Color(0xFF153B2C),
        previewBg = Color(0xFFF6F2E8),
        heroGradientStart = Color(0xFF153B2C),
        heroGradientEnd = Color(0xFF235741),
        isDark = false
    ),
    SALVIA(
        id = "SALVIA",
        label = "Salvia",
        subtitle = "Verde botánico sereno y lectura descansada",
        previewPrimary = Color(0xFF2B634A),
        previewBg = Color(0xFFE7EFE8),
        heroGradientStart = Color(0xFF23543E),
        heroGradientEnd = Color(0xFF39765B),
        isDark = false
    ),
    LAVANDA(
        id = "LAVANDA",
        label = "Lavanda",
        subtitle = "Niebla lavanda suave con contraste verificado",
        previewPrimary = Color(0xFF4B3F72),
        previewBg = Color(0xFFF0EDF7),
        heroGradientStart = Color(0xFF3B315E),
        heroGradientEnd = Color(0xFF5A4D85),
        isDark = false
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle = when (id?.trim()?.uppercase()) {
            "BOSQUE", "OBSIDIANA_PRO", "NOCHE_SUAVE" -> BOSQUE
            "MARFIL", "ARENA_CALIDA", "CLARIDAD" -> MARFIL
            "SALVIA", "BOSQUE_MENTA" -> SALVIA
            "LAVANDA", "PASTEL_DIA" -> LAVANDA
            else -> BOSQUE
        }
    }
}

private val BosqueColorScheme = lightColorScheme(
    primary = Color(0xFF1B523C),
    onPrimary = Color(0xFFF7F4EC),
    primaryContainer = Color(0xFFD8ECE1),
    onPrimaryContainer = Color(0xFF0E3022),
    secondary = Color(0xFF2D6E52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2F1E8),
    onSecondaryContainer = Color(0xFF133928),
    tertiary = Color(0xFFC98618),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF6B4405),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFF153B2C),          // Lienzo Bosque profundo (M-02 F1)
    onBackground = Color(0xFFF7F4EC),        // Texto marfil nítido sobre Bosque
    surface = Color(0xFFFAF8F2),             // Tarjetas marfil limpio sobre Bosque
    onSurface = Color(0xFF14261E),           // Tinta pino profundo (contraste > 13:1)
    surfaceVariant = Color(0xFFEBE7DC),
    onSurfaceVariant = Color(0xFF3E554B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EFE7),
    surfaceContainer = Color(0xFFFAF8F2),
    surfaceContainerHigh = Color(0xFFE9E6DC),
    surfaceContainerHighest = Color(0xFFDFDCD0),
    outline = Color(0xFF8FA89C),
    outlineVariant = Color(0xFFD2DDD6)
)

private val MarfilColorScheme = lightColorScheme(
    primary = Color(0xFF153B2C),
    onPrimary = Color(0xFFF7F4EC),
    primaryContainer = Color(0xFFDCECE2),
    onPrimaryContainer = Color(0xFF0D2B1F),
    secondary = Color(0xFF2E6B50),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4F0E8),
    onSecondaryContainer = Color(0xFF153B2C),
    tertiary = Color(0xFFC98618),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF6B4405),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFF6F2E8),          // Lienzo Marfil cálido (M-02 F2)
    onBackground = Color(0xFF14261E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14261E),
    surfaceVariant = Color(0xFFEDE8DC),
    onSurfaceVariant = Color(0xFF475B51),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF9F4),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEEEAE0),
    surfaceContainerHighest = Color(0xFFE4DFD3),
    outline = Color(0xFFB9B2A2),
    outlineVariant = Color(0xFFDFD9CA)
)

private val SalviaColorScheme = lightColorScheme(
    primary = Color(0xFF275C44),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1E6D7),
    onPrimaryContainer = Color(0xFF103324),
    secondary = Color(0xFF3E775C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFEFE4),
    onSecondaryContainer = Color(0xFF163C2B),
    tertiary = Color(0xFFC98618),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF6B4405),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFE8F0E8),          // Lienzo Salvia sereno
    onBackground = Color(0xFF152A20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF152A20),
    surfaceVariant = Color(0xFFDCE7DD),
    onSurfaceVariant = Color(0xFF3F594C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F8F4),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFDFEADF),
    surfaceContainerHighest = Color(0xFFD1E0D2),
    outline = Color(0xFFA2B9A8),
    outlineVariant = Color(0xFFC6D8C9)
)

private val LavandaColorScheme = lightColorScheme(
    primary = Color(0xFF4B3F72),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2DCF3),
    onPrimaryContainer = Color(0xFF251D42),
    secondary = Color(0xFF276850),           // Mantiene acento operativo verde sin velas moradas
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F0E5),
    onSecondaryContainer = Color(0xFF0E3E2C),
    tertiary = Color(0xFFC98618),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF6B4405),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFF1EEF7),          // Lienzo Lavanda suave
    onBackground = Color(0xFF221C35),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF221C35),
    surfaceVariant = Color(0xFFE5E0F0),
    onSurfaceVariant = Color(0xFF524A68),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F6FC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE9E4F3),
    surfaceContainerHighest = Color(0xFFDDD6EB),
    outline = Color(0xFFB5ACC9),
    outlineVariant = Color(0xFFD6CFE6)
)

private fun brandTokensFor(style: AppThemeStyle): MochilaBrandTokens = when (style) {
    AppThemeStyle.BOSQUE -> MochilaBrandTokens(
        headerBg = Color(0xFF0D2B1F),
        headerContent = Color(0xFFF7F4EC),
        headerSubtle = Color(0xFFC7DBD0),
        headerDivider = Color(0xFF285843),
        dockBg = Color(0xFF0D2B1F),
        dockDivider = Color(0xFF244D3B),
        dockActivePill = Color(0xFF2C664B),
        dockActiveContent = Color(0xFFFFFFFF),
        dockInactiveContent = Color(0xFFB7CFC1),
        watermarkStroke = Color(0xFF337356),
        watermarkFill = Color(0xFF1D513B),
        heroBannerBg = Color(0xFF0D2B1F),
        heroBannerContent = Color(0xFFF7F4EC),
        isDarkCanvas = true,
        canvasGradientTop = Color(0xFF0F3224),
        canvasGradientBottom = Color(0xFF194F39),
        onCanvasAccent = Color(0xFF9EE2BD),
        chipContainer = Color(0xFF1B4C38),
        chipContent = Color(0xFFF3EFE5),
        chipSelectedContainer = Color(0xFFFAF6EE),
        chipSelectedContent = Color(0xFF123526)
    )
    AppThemeStyle.MARFIL -> MochilaBrandTokens(
        headerBg = Color(0xFFF6F1E6),
        headerContent = Color(0xFF153B2C),
        headerSubtle = Color(0xFF475B51),
        headerDivider = Color(0xFFDFD9CA),
        dockBg = Color(0xFFFFFFFF),
        dockDivider = Color(0xFFDFD9CA),
        dockActivePill = Color(0xFFDCECE2),
        dockActiveContent = Color(0xFF153B2C),
        dockInactiveContent = Color(0xFF5A6D63),
        watermarkStroke = Color(0xFFD8D0C0),
        watermarkFill = Color(0xFFE7E0D1),
        heroBannerBg = Color(0xFF153B2C),
        heroBannerContent = Color(0xFFF7F4EC),
        isDarkCanvas = false,
        canvasGradientTop = Color(0xFFF7F3E9),
        canvasGradientBottom = Color(0xFFEEE8DA),
        onCanvasAccent = Color(0xFF153B2C),
        chipContainer = Color(0xFFFFFFFF),
        chipContent = Color(0xFF1E382C),
        chipSelectedContainer = Color(0xFF153B2C),
        chipSelectedContent = Color(0xFFF7F4EC)
    )
    AppThemeStyle.SALVIA -> MochilaBrandTokens(
        headerBg = Color(0xFFDCE8DD),
        headerContent = Color(0xFF153B2C),
        headerSubtle = Color(0xFF3A5749),
        headerDivider = Color(0xFFC0D4C3),
        dockBg = Color(0xFFF6FAF6),
        dockDivider = Color(0xFFC6D8C9),
        dockActivePill = Color(0xFFCBE2D0),
        dockActiveContent = Color(0xFF153B2C),
        dockInactiveContent = Color(0xFF4C685A),
        watermarkStroke = Color(0xFFBDD4C2),
        watermarkFill = Color(0xFFD2E4D6),
        heroBannerBg = Color(0xFF21523C),
        heroBannerContent = Color(0xFFFFFFFF),
        isDarkCanvas = false,
        canvasGradientTop = Color(0xFFEAF2EB),
        canvasGradientBottom = Color(0xFFDDEADE),
        onCanvasAccent = Color(0xFF1E523B),
        chipContainer = Color(0xFFFFFFFF),
        chipContent = Color(0xFF1A3A2B),
        chipSelectedContainer = Color(0xFF275C44),
        chipSelectedContent = Color(0xFFFFFFFF)
    )
    AppThemeStyle.LAVANDA -> MochilaBrandTokens(
        headerBg = Color(0xFFE9E4F4),
        headerContent = Color(0xFF322852),
        headerSubtle = Color(0xFF5A5175),
        headerDivider = Color(0xFFD3CBE4),
        dockBg = Color(0xFFFAF8FD),
        dockDivider = Color(0xFFD6CFE6),
        dockActivePill = Color(0xFFDFD8F0),
        dockActiveContent = Color(0xFF322852),
        dockInactiveContent = Color(0xFF635A7C),
        watermarkStroke = Color(0xFFD0C7E4),
        watermarkFill = Color(0xFFE1DAF0),
        heroBannerBg = Color(0xFF3B315E),
        heroBannerContent = Color(0xFFFFFFFF),
        isDarkCanvas = false,
        canvasGradientTop = Color(0xFFF3F0F9),
        canvasGradientBottom = Color(0xFFE7E1F4),
        onCanvasAccent = Color(0xFF4B3F72),
        chipContainer = Color(0xFFFFFFFF),
        chipContent = Color(0xFF2E2549),
        chipSelectedContainer = Color(0xFF4B3F72),
        chipSelectedContent = Color(0xFFFFFFFF)
    )
}

val ScalpingShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ScalpingMochilaTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.BOSQUE,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.BOSQUE -> BosqueColorScheme
        AppThemeStyle.MARFIL -> MarfilColorScheme
        AppThemeStyle.SALVIA -> SalviaColorScheme
        AppThemeStyle.LAVANDA -> LavandaColorScheme
    }
    val tokens = brandTokensFor(themeStyle)

    CompositionLocalProvider(LocalMochilaTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ScalpingShapes,
            content = content
        )
    }
}

@Composable
fun ScalpingMochilaTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    ScalpingMochilaTheme(
        themeStyle = if (darkTheme) AppThemeStyle.BOSQUE else AppThemeStyle.MARFIL,
        content = content
    )
}
