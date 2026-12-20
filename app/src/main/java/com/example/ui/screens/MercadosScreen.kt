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
import androidx.compose.ui.unit.dp
import com.example.data.BasketBlock
import com.example.ui.ScalpingUiState
import com.example.ui.components.SemanticPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer

/**
 * PDF p.19: Mercados — category panorama strictly separated from intraday authorization.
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
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Column {
                Text("Mercados y Canasta 10+10", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Explorar un símbolo NO lo autoriza para intradía ni emite avisos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Category Panorama Strip (PDF p.19 #3)
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Categorías de contexto (solo consulta)", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Divisas (BCE ref.)", "Cripto (Spot)", "Oro (pend. CFD)", "Acciones (pend.)", "Índices (pend.)", "ETF (pend.)").forEach { cat ->
                        SemanticPill(cat, CyanContainer.copy(alpha = 0.4f), CyanOnContainer)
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
            modifier = Modifier.weight(1f)
        )
    }
}
