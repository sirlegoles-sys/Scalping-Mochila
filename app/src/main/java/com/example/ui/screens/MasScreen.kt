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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState

/**
 * Clean "Más" menu keeping advanced tools neatly organized out of the main radar flow.
 */
@Composable
fun MasScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Más",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Tendencias, sesiones, estrategias en paralelo y manual.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            MenuLinkRow(
                Icons.Filled.ReceiptLong,
                "Control Financiero y Reportes XTB",
                "Entradas, informes XTB (Diario/Semanal/Mensual), CSV y planes (${state.journalEntries.size} reg.)"
            ) {
                onNavigate(AppScreen.BITACORA)
            }
        }
        item {
            MenuLinkRow(
                Icons.Filled.TrendingUp,
                "Tendencias M15 / H1",
                "Escalera % desde apertura y lectura anti-mechas (${state.trendSnapshots.size} activos)"
            ) {
                onNavigate(AppScreen.TENDENCIAS)
            }
        }
        item {
            MenuLinkRow(
                Icons.Filled.Schedule,
                "Sesiones y Horarios (avisos)",
                "NY, Londres, Tokio (7pm), Cripto 24/7 · Solo apaga avisos, datos siguen 24/7"
            ) {
                onNavigate(AppScreen.SESIONES)
            }
        }
        item {
            MenuLinkRow(
                Icons.Filled.Layers,
                "Estrategias (todas activas)",
                "Tendencia largo plazo, Volatilidad zigzag, Divergencia, ALMA/EMA y Colombia USD/COP"
            ) {
                onNavigate(AppScreen.ESTRATEGIAS)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.Tune, "Ajustes rápidos", "Notificaciones, frecuencia, modo estricto y actualizar APK") {
                onNavigate(AppScreen.AJUSTES)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.BarChart, "Mercados 10+10 + Colombia", "Cripto 10, Divisas 10, USD/COP, Real Brasileño y Peso Mexicano") {
                onNavigate(AppScreen.MERCADOS)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.ShowChart, "Actividad", "Seguimientos y cortes HTTP (${state.captureTraces.size} registros)") {
                onNavigate(AppScreen.ACTIVIDAD)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.Description, "Manual PDF (español)", "Guía rápida de 2 páginas lista para abrir o compartir") {
                val ok = ManualPdfExporter.generateAndShare(context)
                if (!ok) {
                    Toast.makeText(context, "No se pudo generar el Manual PDF.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            MenuLinkRow(Icons.Filled.Science, "Pruebas técnicas", "Paridad determinista, calendario y auditoría interna") {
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
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
