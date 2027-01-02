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
 * Temas visuales globales de Scalping Mochila (Escudo León Fuerza):
 * - Default ("Escudo Fuerza"): Combina encabezados oscuros en Obsidiana Naval (#0A192C)
 *   con tarjetas claras de máximo contraste (#FFFFFF sobre #F2F6FA), azul cobalto (#1B5E9E),
 *   esmeralda firme (#0F8A5F) y oro metálico (#D99216).
 * - Mantiene los IDs existentes para 100% compatibilidad con Firestore y preferencias guardadas.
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
        label = "Escudo Fuerza (Claro + Oscuro)",
        subtitle = "Obsidiana naval en comandos, tarjetas blancas nítidas, oro y esmeralda",
        previewPrimary = Color(0xFF0A192C),
        previewBg = Color(0xFFF2F6FA),
        heroGradientStart = Color(0xFF0A192C),
        heroGradientEnd = Color(0xFF1A3554),
        isDark = false
    ),
    BOSQUE_MENTA(
        id = "BOSQUE_MENTA",
        label = "Esmeralda Acero",
        subtitle = "Alto contraste con acento esmeralda y pizarra oscura",
        previewPrimary = Color(0xFF0F8A5F),
        previewBg = Color(0xFFF1F8F5),
        heroGradientStart = Color(0xFF0D2820),
        heroGradientEnd = Color(0xFF134535),
        isDark = false
    ),
    PASTEL_DIA(
        id = "PASTEL_DIA",
        label = "Cobalto Ejecutivo",
        subtitle = "Azul cobalto intenso y blanco nítido de precisión",
        previewPrimary = Color(0xFF1B5E9E),
        previewBg = Color(0xFFF0F5FB),
        heroGradientStart = Color(0xFF0D2542),
        heroGradientEnd = Color(0xFF1B4B80),
        isDark = false
    ),
    ARENA_CALIDA(
        id = "ARENA_CALIDA",
        label = "Oro Obsidiana",
        subtitle = "Contraste claro con acentos de oro metálico del león",
        previewPrimary = Color(0xFFD99216),
        previewBg = Color(0xFFF7F8FA),
        heroGradientStart = Color(0xFF1A2230),
        heroGradientEnd = Color(0xFF2D3A4F),
        isDark = false
    ),
    NOCHE_SUAVE(
        id = "NOCHE_SUAVE",
        label = "Obsidiana Nocturna",
        subtitle = "Modo oscuro profundo de alto impacto con oro y esmeralda",
        previewPrimary = Color(0xFF38BDF8),
        previewBg = Color(0xFF0A1624),
        heroGradientStart = Color(0xFF0D1E32),
        heroGradientEnd = Color(0xFF1A3350),
        isDark = true
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: OBSIDIANA_PRO
    }
}

private val EscudoFuerzaColorScheme = lightColorScheme(
    primary = Color(0xFF1B5E9E),             // Azul cobalto firme
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCECF9),
    onPrimaryContainer = Color(0xFF0D3559),
    secondary = Color(0xFF0F8A5F),           // Verde esmeralda alcista
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F3E8),
    onSecondaryContainer = Color(0xFF094E35),
    tertiary = Color(0xFFD99216),            // Oro metálico del león
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF704804),
    error = Color(0xFFC83232),               // Rojo señal firme
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFF2F6FA),          // Lienzo hielo fresco
    onBackground = Color(0xFF0F1E2E),        // Tinta naval profunda
    surface = Color(0xFFFFFFFF),             // Tarjetas blanco puro
    onSurface = Color(0xFF0F1E2E),
    surfaceVariant = Color(0xFFE8EFF6),
    onSurfaceVariant = Color(0xFF3E546B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F9FC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE8EFF6),
    surfaceContainerHighest = Color(0xFFDCE6F1),
    outline = Color(0xFFB5C7D9),
    outlineVariant = Color(0xFFCFDCE8)
)

private val EsmeraldaAceroColorScheme = lightColorScheme(
    primary = Color(0xFF0F8A5F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8F3E8),
    onPrimaryContainer = Color(0xFF094E35),
    secondary = Color(0xFF1B5E9E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCECF9),
    onSecondaryContainer = Color(0xFF0D3559),
    tertiary = Color(0xFFD99216),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF704804),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFF2F6FA),
    onBackground = Color(0xFF0F1E2E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1E2E),
    surfaceVariant = Color(0xFFE8EFF6),
    onSurfaceVariant = Color(0xFF3E546B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F9FC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE8EFF6),
    surfaceContainerHighest = Color(0xFFDCE6F1),
    outline = Color(0xFFB5C7D9),
    outlineVariant = Color(0xFFCFDCE8)
)

private val CobaltoEjecutivoColorScheme = lightColorScheme(
    primary = Color(0xFF164E8A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E7FA),
    onPrimaryContainer = Color(0xFF0A2A4D),
    secondary = Color(0xFF0F8A5F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F3E8),
    onSecondaryContainer = Color(0xFF094E35),
    tertiary = Color(0xFFD99216),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF704804),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFF0F5FB),
    onBackground = Color(0xFF0F1E2E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1E2E),
    surfaceVariant = Color(0xFFE4EEF8),
    onSurfaceVariant = Color(0xFF3D526B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F9FD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE4EEF8),
    surfaceContainerHighest = Color(0xFFD5E4F4),
    outline = Color(0xFFB4C8DE),
    outlineVariant = Color(0xFFCDDCEC)
)

private val OroObsidianaColorScheme = lightColorScheme(
    primary = Color(0xFF0F2B47),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFEF0CF),
    onPrimaryContainer = Color(0xFF704804),
    secondary = Color(0xFF0F8A5F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F3E8),
    onSecondaryContainer = Color(0xFF094E35),
    tertiary = Color(0xFFD99216),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF0CF),
    onTertiaryContainer = Color(0xFF704804),
    error = Color(0xFFC83232),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE2E2),
    onErrorContainer = Color(0xFF7D1616),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF0F1E2E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1E2E),
    surfaceVariant = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFF425466),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFECEFF4),
    surfaceContainerHighest = Color(0xFFDFE5EE),
    outline = Color(0xFFBEC8D6),
    outlineVariant = Color(0xFFD4DCE7)
)

private val ObsidianaNocturnaColorScheme = darkColorScheme(
    primary = Color(0xFF4EA8DE),
    onPrimary = Color(0xFF061524),
    primaryContainer = Color(0xFF163859),
    onPrimaryContainer = Color(0xFFD6ECFC),
    secondary = Color(0xFF2CC28C),
    onSecondary = Color(0xFF052116),
    secondaryContainer = Color(0xFF0E4532),
    onSecondaryContainer = Color(0xFFC5F5E2),
    tertiary = Color(0xFFF0B429),
    onTertiary = Color(0xFF291B00),
    tertiaryContainer = Color(0xFF4D3608),
    onTertiaryContainer = Color(0xFFFDE8B0),
    error = Color(0xFFEF5A5A),
    onError = Color(0xFF2E0808),
    errorContainer = Color(0xFF5C1919),
    onErrorContainer = Color(0xFFFCD6D6),
    background = Color(0xFF0A1624),
    onBackground = Color(0xFFF5F8FC),
    surface = Color(0xFF122338),
    onSurface = Color(0xFFF5F8FC),
    surfaceVariant = Color(0xFF1A314C),
    onSurfaceVariant = Color(0xFFB4C6D9),
    surfaceContainerLowest = Color(0xFF07101B),
    surfaceContainerLow = Color(0xFF0E1C2E),
    surfaceContainer = Color(0xFF122338),
    surfaceContainerHigh = Color(0xFF1A314C),
    surfaceContainerHighest = Color(0xFF234061),
    outline = Color(0xFF39597D),
    outlineVariant = Color(0xFF26405E)
)

val ScalpingShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ScalpingMochilaTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.OBSIDIANA_PRO,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.OBSIDIANA_PRO -> EscudoFuerzaColorScheme
        AppThemeStyle.BOSQUE_MENTA -> EsmeraldaAceroColorScheme
        AppThemeStyle.PASTEL_DIA -> CobaltoEjecutivoColorScheme
        AppThemeStyle.ARENA_CALIDA -> OroObsidianaColorScheme
        AppThemeStyle.NOCHE_SUAVE -> ObsidianaNocturnaColorScheme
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
