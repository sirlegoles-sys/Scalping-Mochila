package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BasketBlock
import com.example.ui.ScalpingUiState
import com.example.ui.components.SemanticPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer

/**
 * Mercados & Canasta 10+10 + Colombia: tapping any asset opens its universal live chart sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MercadosScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onFilterChange: (BasketBlock?) -> Unit,
    onToggleGlobal: (String) -> Unit,
    onToggleIntraday: (String) -> Unit,
    onToggleLab: (String) -> Unit,
    onSimulateHttp400: (String) -> Unit,
    onResetCircuit: (String) -> Unit,
    onKrakenCrossCheck: (String) -> Unit,
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Column {
                Text(
                    text = "Mercados y Canasta 10+10",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Toca cualquier activo para abrir su curva en tiempo real, rupturas y niveles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Category Panorama Strip
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Categorías monitoreadas en paralelo", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Divisas 10 (en vivo)", "Cripto 10 (Spot)", "Colombia USD/COP", "Real Brasileño", "Peso Mexicano", "ETFs y Planes").forEach { cat ->
                        SemanticPill(cat, CyanContainer.copy(alpha = 0.6f), CyanOnContainer)
                    }
                }
            }
        }

        BasketScreen(
            state = state,
            onFilterChange = onFilterChange,
            onToggleGlobal = onToggleGlobal,
            onToggleIntraday = onToggleIntraday,
            onToggleLab = onToggleLab,
            onSimulateHttp400 = onSimulateHttp400,
            onResetCircuit = onResetCircuit,
            onKrakenCrossCheck = onKrakenCrossCheck,
            onOpenAsset = onOpenAsset,
            modifier = Modifier.weight(1f)
        )
    }
}
