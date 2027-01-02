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
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AppScreen
import com.example.ui.ManualPdfExporter
import com.example.ui.ScalpingUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CeruleanContainer
import com.example.ui.theme.CeruleanOnContainer
import com.example.ui.theme.CommandGoldAccent
import com.example.ui.theme.CommandNavyDark
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.util.Locale

/**
 * Clean Shield Daylight "Más / Explorar" menu using only official Shield palette tokens
 * (Cerulean, Jade, Golden Amber, Soft Coral on pure white cards over Ice White).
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
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Más herramientas",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Todas las secciones de Scalping Mochila en hora Colombia (COT).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Newspaper,
                iconBg = CrimsonContainer,
                iconTint = CrimsonOnContainer,
                title = "Noticias y Tendencias",
                subtitle = "Noticias HOY y MAÑANA por activo, tasas de interés y explicación de volatilidad",
                testTag = "mas_noticias"
            ) {
                onNavigate(AppScreen.NOTICIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.School,
                iconBg = CeruleanContainer,
                iconTint = CeruleanOnContainer,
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
                iconBg = CeruleanContainer,
                iconTint = CeruleanOnContainer,
                title = "Comparador de gráficas en vivo",
                subtitle = "Superposición de curvas y divergencia multi-activo en tiempo real",
                isPro = true,
                testTag = "mas_comparador"
            ) {
                onNavigate(AppScreen.COMPARADOR)
            }
        }
        item {
            val effSub = if (globalEff != null && (globalEff.rapidWinsCount + globalEff.rapidLossesCount + globalEff.longWinsCount + globalEff.longLossesCount) > 0) {
                "Rápidas 30m: ${globalEff.rapidWinsCount}✓/${globalEff.rapidLossesCount}✗ · Largo 16h: ${globalEff.longWinsCount}✓/${globalEff.longLossesCount}✗ · Global ${"%.0f".format(Locale.US, globalEff.hitRatePct)}%"
            } else {
                "Ganada/Perdida Rápida (30m), Largo Plazo (16h) y Seguimiento Rápida → Largo"
            }
            MenuLinkRow(
                icon = Icons.Rounded.EmojiEvents,
                iconBg = EmeraldContainer,
                iconTint = EmeraldOnContainer,
                title = "Resultados y Efectividad",
                subtitle = effSub,
                isPro = true,
                testTag = "mas_efectividad"
            ) {
                onNavigate(AppScreen.EFECTIVIDAD)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.AccountBalanceWallet,
                iconBg = AmberContainer,
                iconTint = AmberOnContainer,
                title = "Inversión y Finanzas (${state.selectedBroker})",
                subtitle = "Planes, Simulador de Entradas (Manual o Foto IA) e Informes Gerenciales PDF",
                testTag = "mas_inversion_finanzas"
            ) {
                onNavigate(AppScreen.INVERSION)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Schedule,
                iconBg = AmberContainer,
                iconTint = AmberOnContainer,
                title = "Sesiones y Horarios",
                subtitle = "NY, Londres, Tokio (7pm) y Cripto 24/7 en hora Colombia"
            ) {
                onNavigate(AppScreen.SESIONES)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.AutoAwesome,
                iconBg = CeruleanContainer,
                iconTint = CeruleanOnContainer,
                title = "Estrategias (4 bloques activos)",
                subtitle = "Rápidas (30m), Largo Plazo (16h), Divergencia y Resultados unificados"
            ) {
                onNavigate(AppScreen.ESTRATEGIAS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Tune,
                iconBg = CeruleanContainer,
                iconTint = CeruleanOnContainer,
                title = "Perfil, Huella y Ajustes",
                subtitle = "Tu foto, cuenta, huella digital, país/idioma, estilos y actualizar APK"
            ) {
                onNavigate(AppScreen.AJUSTES)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.CurrencyExchange,
                iconBg = EmeraldContainer,
                iconTint = EmeraldOnContainer,
                title = "Mercados 10+10 + Colombia",
                subtitle = "Cripto 10, Divisas 10, USD/COP, Real Brasileño y Peso Mexicano"
            ) {
                onNavigate(AppScreen.MERCADOS)
            }
        }
        item {
            MenuLinkRow(
                icon = Icons.Rounded.Description,
                iconBg = AmberContainer,
                iconTint = AmberOnContainer,
                title = "Manual Visual PDF (español)",
                subtitle = "Guía ilustrada de 4 páginas con flechas, gráficas y paso a paso"
            ) {
                val ok = ManualPdfExporter.generateAndShare(context)
                if (!ok) {
                    Toast.makeText(context, "No se pudo generar el Manual PDF.", Toast.LENGTH_SHORT).show()
                }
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
    isPro: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = if (isPro) 1.2.dp else 1.dp,
            color = if (isPro) CommandGoldAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(13.dp),
                color = iconBg,
                border = BorderStroke(1.dp, iconTint.copy(alpha = 0.22f)),
                shadowElevation = 1.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPro) {
                        Surface(
                            color = CommandNavyDark,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, CommandGoldAccent)
                        ) {
                            Text(
                                text = "PRO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                color = CommandGoldAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = if (isPro) CommandGoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
