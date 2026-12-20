package com.example.ui.screens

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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.ScalpingUiState

/**
 * PDF p.12: "Más" hub routing directly to Actividad, Mercados, Bitácora/Diario, Ajustes/Reglas, and Paridad.
 */
@Composable
fun MasScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Más módulos", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Cada sección abre su propia pantalla independiente sin desplazar listados largos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            MenuLinkRow(Icons.Filled.ShowChart, "Actividad", "Seguimientos internos, cortes HTTP y volatilidad (${state.captureTraces.size} trazas)") {
                onNavigate(AppScreen.ACTIVIDAD)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.BarChart, "Mercados y Canasta 10+10", "Categorías, evaluación Pilar 1, Kraken y circuitos HTTP") {
                onNavigate(AppScreen.MERCADOS)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.ReceiptLong, "Bitácora y Diario financiero", "Pilar 4: Real/Demo/Sim, informes, curva de capital y exportar JSON (${state.journalEntries.size} reg.)") {
                onNavigate(AppScreen.BITACORA)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.Tune, "Ajustes, Reglas fijas e Inventario", "Pausa de avisos, receptor Android, R-01..R-12 y barrido T-01..T-15") {
                onNavigate(AppScreen.AJUSTES)
            }
        }
        item {
            MenuLinkRow(Icons.Filled.Science, "Paridad v355 y Pruebas", "Fixtures FX-01..FX-04, reloj COT/NYSE, ING-03, errores y guía APK") {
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
