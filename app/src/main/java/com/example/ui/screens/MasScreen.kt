package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldContainer
import java.util.Locale

/**
 * Clean pastel "Más" menu keeping advanced tools neatly organized with direct shortcuts
 * to the Live Multi-Asset Chart Comparator and Continuous Effectiveness Verifier.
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Más herramientas",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Comparador de gráficas, efectividad real, estrategias activas, sesiones y control financiero.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.CompareArrows,
                title = "Comparador de gráficas en vivo",
                subtitle = "Lienzo en blanco para superponer en tiempo real todas las divisas, criptos y Colombia",
                containerColor = CyanContainer.copy(alpha = 0.45f),
                testTag = "mas_comparador"
            ) {
                onNavigate(AppScreen.COMPARADOR)
            }
        }
        item {
            val effSub = if (globalEff != null && globalEff.evaluatedCount > 0) {
                "Acierto global ${"%.0f".format(Locale.US, globalEff.hitRatePct)}% · ${globalEff.hitsCount}/${globalEff.evaluatedCount} señales (meta ≥ $0.50 USD)"
            } else {
                "Verifica 24/7 cada señal rápida (30–45m) y larga (8–12h) por divisa y cripto"
            }
            MenuLinkRow(
                icon = Icons.Filled.Verified,
                title = "Verificador de Efectividad",
                subtitle = effSub,
                containerColor = EmeraldContainer.copy(alpha = 0.45f),
                testTag = "mas_efectividad"
            ) {
                onNavigate(AppScreen.EFECTIVIDAD)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.ReceiptLong,
                title = "Control Financiero y Reportes XTB",
                subtitle = "Entradas, informes XTB (Diario/Semanal/Mensual), CSV y planes (${state.journalEntries.size} reg.)"
            ) {
                onNavigate(AppScreen.BITACORA)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.TrendingUp,
                title = "Tendencias M15 / H1",
                subtitle = "Escalera % desde apertura y lectura anti-mechas (${state.trendSnapshots.size} activos)"
            ) {
                onNavigate(AppScreen.TENDENCIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.Schedule,
                title = "Sesiones y Horarios (avisos)",
                subtitle = "NY, Londres, Tokio (7pm), Cripto 24/7 · Solo apaga avisos, datos siguen 24/7"
            ) {
                onNavigate(AppScreen.SESIONES)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.Layers,
                title = "Estrategias (16/16 activas)",
                subtitle = "Tendencia largo plazo, Volatilidad zigzag, Divergencia multi-ancla, Noticias y Colombia"
            ) {
                onNavigate(AppScreen.ESTRATEGIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.Tune,
                title = "Ajustes rápidos",
                subtitle = "Notificaciones ≥80%, frecuencia, servicio 24/7 y actualizar APK"
            ) {
                onNavigate(AppScreen.AJUSTES)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.BarChart,
                title = "Mercados 10+10 + Colombia",
                subtitle = "Cripto 10, Divisas 10, USD/COP, Real Brasileño y Peso Mexicano"
            ) {
                onNavigate(AppScreen.MERCADOS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.ShowChart,
                title = "Actividad y Seguimientos",
                subtitle = "Trazas de cortes HTTP y seguimiento de señales (${state.captureTraces.size} registros)"
            ) {
                onNavigate(AppScreen.ACTIVIDAD)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Filled.Description,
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
                icon = Icons.Filled.Science,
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
    title: String,
    subtitle: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clickable(onClick = onClick),
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
