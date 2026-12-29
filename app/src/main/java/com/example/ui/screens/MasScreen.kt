package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import java.util.Locale

/**
 * Modern borderless fintech "Explorar / Más" menu with circular tinted icon badges
 * and soft-elevated rounded cards (zero rigid grid borders).
 */
@Composable
fun MasScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val globalEff = state.effectivenessBoard?.global

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Explorar",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Todas las herramientas en tiempo real con horario de Colombia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Newspaper,
                iconBg = Color(0xFFFFE4E6),
                iconTint = Color(0xFFB71C1C),
                title = "Noticias y Tendencias",
                subtitle = "Noticias por activo, pisos/techos y qué se espera esta y la próxima semana",
                testTag = "mas_noticias"
            ) {
                onNavigate(AppScreen.NOTICIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.School,
                iconBg = Color(0xFFE0E7FF),
                iconTint = Color(0xFF4F46E5),
                title = "Formación y Diccionario",
                subtitle = "Todas las estrategias explicadas fácil, guía gráfica de indicadores y glosario",
                testTag = "mas_formacion"
            ) {
                onNavigate(AppScreen.FORMACION)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.AutoGraph,
                iconBg = Color(0xFFECE8FF),
                iconTint = Color(0xFF6347F5),
                title = "Comparador de gráficas en vivo",
                subtitle = "Lienzo en blanco para superponer divisas, criptos y Colombia",
                testTag = "mas_comparador"
            ) {
                onNavigate(AppScreen.COMPARADOR)
            }
        }
        item {
            val effSub = if (globalEff != null && globalEff.evaluatedCount > 0) {
                "Acierto global ${"%.0f".format(Locale.US, globalEff.hitRatePct)}% · ${globalEff.hitsCount}/${globalEff.evaluatedCount} (meta ≥ $0.50 USD)"
            } else {
                "Seguimiento 24/7 por divisa, cripto y total (meta ≥ $0.50 USD)"
            }
            MenuLinkRow(
                icon = Icons.Rounded.EmojiEvents,
                iconBg = Color(0xFFD9F6EC),
                iconTint = Color(0xFF0E8F6B),
                title = "Resultados y Efectividad",
                subtitle = effSub,
                testTag = "mas_efectividad"
            ) {
                onNavigate(AppScreen.EFECTIVIDAD)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.AccountBalanceWallet,
                iconBg = Color(0xFFFFECE3),
                iconTint = Color(0xFFD9653B),
                title = "Control Financiero y XTB",
                subtitle = "Entradas, informes diarios/semanales/mensuales y CSV (${state.journalEntries.size} reg.)"
            ) {
                onNavigate(AppScreen.BITACORA)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.TrendingUp,
                iconBg = Color(0xFFDFEEFF),
                iconTint = Color(0xFF1976D2),
                title = "Tendencias M15 / H1",
                subtitle = "Escalera % desde apertura y lectura limpia (${state.trendSnapshots.size} activos)"
            ) {
                onNavigate(AppScreen.TENDENCIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Schedule,
                iconBg = Color(0xFFFFF1D6),
                iconTint = Color(0xFFD98A1C),
                title = "Sesiones y Horarios",
                subtitle = "NY, Londres, Tokio (7pm) y Cripto 24/7 en hora Colombia"
            ) {
                onNavigate(AppScreen.SESIONES)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.AutoAwesome,
                iconBg = Color(0xFFFCE6F2),
                iconTint = Color(0xFFC23C7E),
                title = "Estrategias (17 + 9 Internet activas)",
                subtitle = "Apertura % (#17), Pivotes INT-09, Intradía, Volatilidad zigzag, Divergencia y Noticias"
            ) {
                onNavigate(AppScreen.ESTRATEGIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Tune,
                iconBg = Color(0xFFECE8FF),
                iconTint = Color(0xFF6347F5),
                title = "Estilos y Ajustes",
                subtitle = "4 temas visuales, avisos ≥80%, servicio 24/7 y actualizar APK"
            ) {
                onNavigate(AppScreen.AJUSTES)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.CurrencyExchange,
                iconBg = Color(0xFFDCF5F8),
                iconTint = Color(0xFF148E9E),
                title = "Mercados 10+10 + Colombia",
                subtitle = "Cripto 10, Divisas 10, USD/COP, Real Brasileño y Peso Mexicano"
            ) {
                onNavigate(AppScreen.MERCADOS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Insights,
                iconBg = Color(0xFFD9F6EC),
                iconTint = Color(0xFF0E8F6B),
                title = "Actividad y Seguimientos",
                subtitle = "Trazas en vivo y seguimiento histórico (${state.captureTraces.size} registros)"
            ) {
                onNavigate(AppScreen.ACTIVIDAD)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Description,
                iconBg = Color(0xFFFFECE3),
                iconTint = Color(0xFFD9653B),
                title = "Manual PDF (español)",
                subtitle = "Guía rápida de 2 páginas lista para abrir o compartir"
            ) {
                val ok = ManualPdfExporter.generateAndShare(context)
                if (!ok) {
                    Toast.makeText(context, "No se pudo generar el Manual PDF.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Science,
                iconBg = Color(0xFFDFEEFF),
                iconTint = Color(0xFF1976D2),
                title = "Pruebas técnicas",
                subtitle = "Paridad determinista, calendario y auditoría interna"
            ) {
                onNavigate(AppScreen.PARIDAD)
            }
        }
    }
}

@Composable
private fun MenuLinkRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
