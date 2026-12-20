package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.RiskGate
import com.example.ui.AppScreen
import com.example.ui.ScalpingUiState
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

/**
 * PDF p.2 / p.11–12: Clean Inicio hub with capture status + direct one-tap tiles to every independent screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InicioScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    onTriggerLiveScan: () -> Unit,
    onToggleAutoScan: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val viableCount = state.folios.count {
        val open = state.assetPolicies.firstOrNull { p -> p.symbol == it.symbol }?.circuitBreakerOpen ?: false
        RiskGate.assessFolio(it, state.riskBaseUsd, spreadVerified = false, assetCircuitOpen = open).allowedToNotify
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brand & Capture Status Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radar,
                                contentDescription = "Mi Radar",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Mi Radar · Scalping Mochila",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Un toque, una pantalla · Informativo (no es orden)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill(
                            text = if (state.totalStoredBars > 0) "SQLite: ${state.totalStoredBars} velas M5/M1" else "Sin captura en vivo aún",
                            containerColor = if (state.totalStoredBars > 0) EmeraldContainer.copy(alpha = 0.6f) else AmberContainer.copy(alpha = 0.6f),
                            contentColor = if (state.totalStoredBars > 0) EmeraldOnContainer else AmberOnContainer
                        )
                        SemanticPill(
                            text = if (state.alertsPaused) "Avisos en pausa" else "Solo VIABLE notifica",
                            containerColor = if (state.alertsPaused) AmberContainer.copy(alpha = 0.6f) else CyanContainer.copy(alpha = 0.55f),
                            contentColor = if (state.alertsPaused) AmberOnContainer else CyanOnContainer,
                            icon = if (state.alertsPaused) Icons.Filled.PauseCircle else Icons.Filled.Notifications
                        )
                        SemanticPill(
                            text = "Ref. USD 8/5 (no reglas fijas)",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "Hora Colombia",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${state.sessionEvaluation.cotDisplay} · NYSE ${state.sessionEvaluation.nyseDisplay}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = state.scanProgressText ?: state.lastScanSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onTriggerLiveScan,
                            enabled = !state.isScanning,
                            modifier = Modifier.testTag("btn_live_scan")
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                            }
                            Text(
                                text = if (state.isScanning) "Capturando..." else "Escanear mercado real",
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "5 min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = state.autoScanEnabled,
                                onCheckedChange = onToggleAutoScan,
                                modifier = Modifier.testTag("switch_auto_scan")
                            )
                        }
                    }
                }
            }
        }

        // 2-Column Direct Screen Access Tiles (matching PDF p.2 & p.12!)
        item {
            Text(
                text = "Accesos directos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeAccessTile(
                        title = "Avisos",
                        subtitle = "$viableCount viables · ${state.folios.size} folios",
                        icon = Icons.Filled.Notifications,
                        accentBg = CyanContainer.copy(alpha = 0.55f),
                        accentFg = CyanOnContainer,
                        onClick = { onNavigate(AppScreen.AVISOS) },
                        modifier = Modifier.weight(1f).testTag("tile_avisos")
                    )
                    HomeAccessTile(
                        title = "Estrategias",
                        subtitle = "Intradía y 3+3+3 en pausa",
                        icon = Icons.Filled.Layers,
                        accentBg = EmeraldContainer.copy(alpha = 0.5f),
                        accentFg = EmeraldOnContainer,
                        onClick = { onNavigate(AppScreen.ESTRATEGIAS) },
                        modifier = Modifier.weight(1f).testTag("tile_estrategias")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeAccessTile(
                        title = "Actividad",
                        subtitle = "${state.captureTraces.size} cortes · interno",
                        icon = Icons.Filled.ShowChart,
                        accentBg = AmberContainer.copy(alpha = 0.5f),
                        accentFg = AmberOnContainer,
                        onClick = { onNavigate(AppScreen.ACTIVIDAD) },
                        modifier = Modifier.weight(1f).testTag("tile_actividad")
                    )
                    HomeAccessTile(
                        title = "Mercados",
                        subtitle = "${state.activeCryptoCount}+${state.activeTradCount} canasta 10+10",
                        icon = Icons.Filled.BarChart,
                        accentBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                        accentFg = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigate(AppScreen.MERCADOS) },
                        modifier = Modifier.weight(1f).testTag("tile_mercados")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeAccessTile(
                        title = "Bitácora",
                        subtitle = "${state.journalEntries.size} reg. · informes",
                        icon = Icons.Filled.ReceiptLong,
                        accentBg = EmeraldContainer.copy(alpha = 0.45f),
                        accentFg = EmeraldOnContainer,
                        onClick = { onNavigate(AppScreen.BITACORA) },
                        modifier = Modifier.weight(1f).testTag("tile_bitacora")
                    )
                    HomeAccessTile(
                        title = "Ajustes",
                        subtitle = "Reglas fijas y permisos",
                        icon = Icons.Filled.Tune,
                        accentBg = CyanContainer.copy(alpha = 0.45f),
                        accentFg = CyanOnContainer,
                        onClick = { onNavigate(AppScreen.AJUSTES) },
                        modifier = Modifier.weight(1f).testTag("tile_ajustes")
                    )
                }
            }
        }

        // Honest XTB & Source Disclaimer Footer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Coinbase/Kraken son Spot indicativo; BCE FX es referencia diaria (no CFD M5). La app nunca lee margen, contraseñas ni ejecuta órdenes en XTB.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeAccessTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentBg: Color,
    accentFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = accentBg,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentFg,
                    modifier = Modifier.padding(8.dp).size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}
