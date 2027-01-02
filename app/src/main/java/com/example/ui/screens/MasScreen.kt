package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import java.util.Locale

private data class MasTileSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String,
    val isPro: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Approved MOCHILA "Más" screen (M-03 / NAV-02):
 * - Clean 2-column outlined-icon directory avoiding long monotonous scrolling.
 * - Preserves ALL 10 real destinations plus independent Chart access ("Gráfica en vivo")
 *   and direct access to customize pinned bottom-bar shortcuts in Ajustes.
 */
@Composable
fun MasScreen(
    state: ScalpingUiState,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val globalEff = state.effectivenessBoard?.global
    val effSub = if (globalEff != null && (globalEff.rapidWinsCount + globalEff.rapidLossesCount + globalEff.longWinsCount + globalEff.longLossesCount) > 0) {
        "Global ${"%.0f".format(Locale.US, globalEff.hitRatePct)}%"
    } else {
        "30m y 16h"
    }

    val destinations = listOf(
        MasTileSpec(
            title = "Noticias y tendencias",
            subtitle = "Hoy, mañana y macro",
            icon = Icons.Outlined.Newspaper,
            testTag = "mas_noticias",
            onClick = { onNavigate(AppScreen.NOTICIAS) }
        ),
        MasTileSpec(
            title = "Tendencias (4 familias)",
            subtitle = "Proyecciones por horizonte",
            icon = Icons.Outlined.TrendingUp,
            testTag = "mas_tendencias",
            onClick = { onNavigate(AppScreen.TENDENCIAS) }
        ),
        MasTileSpec(
            title = "Formación",
            subtitle = "Guías y diccionario",
            icon = Icons.Outlined.School,
            testTag = "mas_formacion",
            onClick = { onNavigate(AppScreen.FORMACION) }
        ),
        MasTileSpec(
            title = "Comparador",
            subtitle = "Curvas multi-activo",
            icon = Icons.Outlined.CompareArrows,
            testTag = "mas_comparador",
            isPro = true,
            onClick = { onNavigate(AppScreen.COMPARADOR) }
        ),
        MasTileSpec(
            title = "Efectividad",
            subtitle = effSub,
            icon = Icons.Outlined.TrackChanges,
            testTag = "mas_efectividad",
            isPro = true,
            onClick = { onNavigate(AppScreen.EFECTIVIDAD) }
        ),
        MasTileSpec(
            title = "Inversión y finanzas",
            subtitle = state.selectedBroker,
            icon = Icons.Outlined.AccountBalanceWallet,
            testTag = "mas_inversion_finanzas",
            onClick = { onNavigate(AppScreen.INVERSION) }
        ),
        MasTileSpec(
            title = "Sesiones y horarios",
            subtitle = "NY · LON · TOK · 24/7",
            icon = Icons.Outlined.CalendarMonth,
            testTag = "mas_sesiones",
            onClick = { onNavigate(AppScreen.SESIONES) }
        ),
        MasTileSpec(
            title = "Estrategias",
            subtitle = "4 bloques activos",
            icon = Icons.Outlined.AutoAwesome,
            testTag = "mas_estrategias",
            onClick = { onNavigate(AppScreen.ESTRATEGIAS) }
        ),
        MasTileSpec(
            title = "Perfil y ajustes",
            subtitle = "Temas, accesos, avisos",
            icon = Icons.Outlined.Tune,
            testTag = "mas_ajustes",
            onClick = { onNavigate(AppScreen.AJUSTES) }
        ),
        MasTileSpec(
            title = "Mercados",
            subtitle = "Cripto, Forex y LATAM",
            icon = Icons.Outlined.Public,
            testTag = "mas_mercados",
            onClick = { onNavigate(AppScreen.MERCADOS) }
        ),
        MasTileSpec(
            title = "Manual visual",
            subtitle = "Guía PDF en español",
            icon = Icons.Outlined.Description,
            testTag = "mas_manual_pdf",
            onClick = {
                val ok = ManualPdfExporter.generateAndShare(context)
                if (!ok) {
                    Toast.makeText(context, "No se pudo generar el Manual PDF.", Toast.LENGTH_SHORT).show()
                }
            }
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("mas_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Más",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Todas las herramientas de MOCHILA en un solo toque.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                )
            }
        }

        // Direct 2-column grid of all 10 real destinations (matching Page 5 "04 MÁS")
        destinations.chunked(2).forEach { pair ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { spec ->
                        MasCompactCard(
                            spec = spec,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Independent Chart Quick Link
        item {
            Surface(
                onClick = { onNavigate(AppScreen.GRAFICA) },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("mas_grafica_independiente")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CandlestickChart,
                            contentDescription = "Gráfica en vivo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Gráfica en vivo",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Abrir ventana independiente de velas y EMA-5",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun MasCompactCard(
    spec: MasTileSpec,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 82.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = spec.onClick)
            .testTag(spec.testTag),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = spec.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (spec.isPro) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "PRO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = spec.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
