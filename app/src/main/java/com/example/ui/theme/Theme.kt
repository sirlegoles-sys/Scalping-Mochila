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
 * Temas visuales globales de Scalping Mochila basados en el Escudo del León Mochilero:
 * - Default ("Escudo Claro"): Blanco hielo (#F8FAFC), tarjetas blanco puro (#FFFFFF),
 *   azul cerúleo (#4A90B8), verde jade (#3FA37C), ámbar dorado (#E5A93C) y azul pizarra (#263A4D).
 * - Cero colores neón, cero fluorescentes, cero tonos café claros.
 * - Mantiene los IDs existentes para compatibilidad 100% con Firestore y preferencias guardadas.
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
        label = "Escudo Claro",
        subtitle = "Blanco hielo, azul cerúleo, verde jade y ámbar dorado",
        previewPrimary = Color(0xFF4A90B8),
        previewBg = Color(0xFFF8FAFC),
        heroGradientStart = Color(0xFFFFFFFF),
        heroGradientEnd = Color(0xFFF1F6FA),
        isDark = false
    ),
    BOSQUE_MENTA(
        id = "BOSQUE_MENTA",
        label = "Jade Limpio",
        subtitle = "Claro minimalista con acento verde jade",
        previewPrimary = Color(0xFF3FA37C),
        previewBg = Color(0xFFF6FAF8),
        heroGradientStart = Color(0xFFFFFFFF),
        heroGradientEnd = Color(0xFFEAF5F0),
        isDark = false
    ),
    PASTEL_DIA(
        id = "PASTEL_DIA",
        label = "Brisa Cerúlea",
        subtitle = "Azul pizarra suave y blanco puro",
        previewPrimary = Color(0xFF3B7DA6),
        previewBg = Color(0xFFF4F8FC),
        heroGradientStart = Color(0xFFFFFFFF),
        heroGradientEnd = Color(0xFFE7F2F8),
        isDark = false
    ),
    ARENA_CALIDA(
        id = "ARENA_CALIDA",
        label = "Ámbar Perla",
        subtitle = "Blanco hielo con acento ámbar dorado",
        previewPrimary = Color(0xFFD6982E),
        previewBg = Color(0xFFFAFBFD),
        heroGradientStart = Color(0xFFFFFFFF),
        heroGradientEnd = Color(0xFFFDF5E4),
        isDark = false
    ),
    NOCHE_SUAVE(
        id = "NOCHE_SUAVE",
        label = "Pizarra Nocturna",
        subtitle = "Oscuro suave sin neón para lectura nocturna",
        previewPrimary = Color(0xFF5CA5CC),
        previewBg = Color(0xFF16222E),
        heroGradientStart = Color(0xFF1F2E3D),
        heroGradientEnd = Color(0xFF263A4D),
        isDark = true
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: OBSIDIANA_PRO
    }
}

/**
 * Paleta Maestra del Escudo del León Mochilero:
 * Fondo #F8FAFC · Tarjetas #FFFFFF · Primario #4A90B8 · Alcista #3FA37C · Ámbar #E5A93C · Texto #263A4D · Bajista #D96B6B
 */
private val EscudoClaroColorScheme = lightColorScheme(
    primary = Color(0xFF4A90B8),             // Azul cerúleo
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7F2F8),    // Cerúleo muy suave
    onPrimaryContainer = Color(0xFF23526E),
    secondary = Color(0xFF3FA37C),           // Verde jade alcista
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2F4EC),
    onSecondaryContainer = Color(0xFF1D6247),
    tertiary = Color(0xFFE5A93C),            // Ámbar dorado
    onTertiary = Color(0xFF263A4D),
    tertiaryContainer = Color(0xFFFDF3DC),
    onTertiaryContainer = Color(0xFF8C600C),
    error = Color(0xFFD96B6B),               // Coral suave apagado
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCECEC),
    onErrorContainer = Color(0xFF913333),
    background = Color(0xFFF8FAFC),          // Blanco hielo suave
    onBackground = Color(0xFF263A4D),        // Azul pizarra profundo
    surface = Color(0xFFFFFFFF),             // Tarjetas blanco puro
    onSurface = Color(0xFF263A4D),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF53697D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F5F9),
    surfaceContainerHighest = Color(0xFFE6EEF5),
    outline = Color(0xFFCBD8E4),
    outlineVariant = Color(0xFFE2E8F0)
)

private val JadeLimpioColorScheme = lightColorScheme(
    primary = Color(0xFF3FA37C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2F4EC),
    onPrimaryContainer = Color(0xFF1D6247),
    secondary = Color(0xFF4A90B8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7F2F8),
    onSecondaryContainer = Color(0xFF23526E),
    tertiary = Color(0xFFE5A93C),
    onTertiary = Color(0xFF263A4D),
    tertiaryContainer = Color(0xFFFDF3DC),
    onTertiaryContainer = Color(0xFF8C600C),
    error = Color(0xFFD96B6B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCECEC),
    onErrorContainer = Color(0xFF913333),
    background = Color(0xFFF6FAF8),
    onBackground = Color(0xFF263A4D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF263A4D),
    surfaceVariant = Color(0xFFEDF5F1),
    onSurfaceVariant = Color(0xFF506962),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6FAF8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDF5F1),
    surfaceContainerHighest = Color(0xFFE0EFE8),
    outline = Color(0xFFC8DDD4),
    outlineVariant = Color(0xFFDFECE6)
)

private val BrisaCeruleaColorScheme = lightColorScheme(
    primary = Color(0xFF3B7DA6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2EFF7),
    onPrimaryContainer = Color(0xFF1E4963),
    secondary = Color(0xFF3FA37C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2F4EC),
    onSecondaryContainer = Color(0xFF1D6247),
    tertiary = Color(0xFFE5A93C),
    onTertiary = Color(0xFF263A4D),
    tertiaryContainer = Color(0xFFFDF3DC),
    onTertiaryContainer = Color(0xFF8C600C),
    error = Color(0xFFD96B6B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCECEC),
    onErrorContainer = Color(0xFF913333),
    background = Color(0xFFF4F8FC),
    onBackground = Color(0xFF263A4D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF263A4D),
    surfaceVariant = Color(0xFFEBF2F8),
    onSurfaceVariant = Color(0xFF53697D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F8FC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEBF2F8),
    surfaceContainerHighest = Color(0xFFDFEAF3),
    outline = Color(0xFFC6D6E4),
    outlineVariant = Color(0xFFDCE7F1)
)

private val AmbarPerlaColorScheme = lightColorScheme(
    primary = Color(0xFF4A90B8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFDF3DC),
    onPrimaryContainer = Color(0xFF8C600C),
    secondary = Color(0xFF3FA37C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2F4EC),
    onSecondaryContainer = Color(0xFF1D6247),
    tertiary = Color(0xFFE5A93C),
    onTertiary = Color(0xFF263A4D),
    tertiaryContainer = Color(0xFFFDF3DC),
    onTertiaryContainer = Color(0xFF8C600C),
    error = Color(0xFFD96B6B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCECEC),
    onErrorContainer = Color(0xFF913333),
    background = Color(0xFFFAFBFD),
    onBackground = Color(0xFF263A4D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF263A4D),
    surfaceVariant = Color(0xFFF3F6F9),
    onSurfaceVariant = Color(0xFF53697D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF3F6F9),
    surfaceContainerHighest = Color(0xFFE9EEF3),
    outline = Color(0xFFD3DCE5),
    outlineVariant = Color(0xFFE5ECF2)
)

private val PizarraNocturnaColorScheme = darkColorScheme(
    primary = Color(0xFF5CA5CC),
    onPrimary = Color(0xFF0E1B26),
    primaryContainer = Color(0xFF223E52),
    onPrimaryContainer = Color(0xFFD5ECF8),
    secondary = Color(0xFF4AB58B),
    onSecondary = Color(0xFF0B2118),
    secondaryContainer = Color(0xFF1D4334),
    onSecondaryContainer = Color(0xFFCDEEE0),
    tertiary = Color(0xFFE8B24B),
    onTertiary = Color(0xFF241904),
    tertiaryContainer = Color(0xFF4A3712),
    onTertiaryContainer = Color(0xFFFBE7BD),
    error = Color(0xFFE07D7D),
    onError = Color(0xFF2B1010),
    errorContainer = Color(0xFF4D2323),
    onErrorContainer = Color(0xFFFBD4D4),
    background = Color(0xFF16222E),
    onBackground = Color(0xFFF4F7FA),
    surface = Color(0xFF1F2E3D),
    onSurface = Color(0xFFF4F7FA),
    surfaceVariant = Color(0xFF263A4D),
    onSurfaceVariant = Color(0xFFB3C4D4),
    surfaceContainerLowest = Color(0xFF111B24),
    surfaceContainerLow = Color(0xFF1B2835),
    surfaceContainer = Color(0xFF1F2E3D),
    surfaceContainerHigh = Color(0xFF263A4D),
    surfaceContainerHighest = Color(0xFF2F465C),
    outline = Color(0xFF3E566E),
    outlineVariant = Color(0xFF2D4154)
)

val ScalpingShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ScalpingMochilaTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.OBSIDIANA_PRO,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.OBSIDIANA_PRO -> EscudoClaroColorScheme
        AppThemeStyle.BOSQUE_MENTA -> JadeLimpioColorScheme
        AppThemeStyle.PASTEL_DIA -> BrisaCeruleaColorScheme
        AppThemeStyle.ARENA_CALIDA -> AmbarPerlaColorScheme
        AppThemeStyle.NOCHE_SUAVE -> PizarraNocturnaColorScheme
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
        themeStyle = if (darkTheme) AppThemeStyle.NOCHE_SUAVE else AppThemeStyle.OBSIDIANA_PRO,
        content = content
    )
}
