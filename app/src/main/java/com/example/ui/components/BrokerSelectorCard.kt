package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.POPULAR_BROKERS
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer

/**
 * Reusable Broker Selector Card ("Tu Bróker / Plataforma") so the user is NEVER tied to any single broker.
 * Selecting a broker aligns TradingView symbol feeds and financial journal labels automatically.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrokerSelectorCard(
    selectedBroker: String,
    onSelectBroker: (String) -> Unit,
    brokerClockOffsetSec: Int = 0,
    onSetBrokerClockOffset: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var customBrokerInput by remember { mutableStateOf("") }
    var showCustomField by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("broker_selector_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tu Bróker / Plataforma de Trading",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Actual: $selectedBroker · Alinea tus enlaces a TradingView y reportes financieros.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                POPULAR_BROKERS.forEach { broker ->
                    val isSelected = selectedBroker.equals(broker, ignoreCase = true)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (broker == "Otro bróker") {
                                showCustomField = true
                            } else {
                                showCustomField = false
                                onSelectBroker(broker)
                            }
                        },
                        label = { Text(broker, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("broker_chip_${broker.lowercase().replace(" ", "_")}")
                    )
                }
            }

            if (showCustomField) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customBrokerInput,
                        onValueChange = { customBrokerInput = it },
                        label = { Text("Escribe el nombre de tu bróker") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (customBrokerInput.isNotBlank()) {
                                onSelectBroker(customBrokerInput.trim())
                                customBrokerInput = ""
                                showCustomField = false
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Usar")
                    }
                }
            }

            if (onSetBrokerClockOffset != null) {
                val offsets = listOf(-30, -15, -5, 0, 5, 15, 30)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Sincronización de reloj / curva con tu bróker (${if (brokerClockOffsetSec >= 0) "+${brokerClockOffsetSec}s" else "${brokerClockOffsetSec}s"})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Si notas adelanto o retraso entre la vela cerrada de la app y tu bróker, calibra aquí el desfase de reloj:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        offsets.forEach { sec ->
                            val lbl = when {
                                sec == 0 -> "0s (COT)"
                                sec > 0 -> "+${sec}s"
                                else -> "${sec}s"
                            }
                            FilterChip(
                                selected = brokerClockOffsetSec == sec,
                                onClick = { onSetBrokerClockOffset(sec) },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("broker_offset_$sec")
                            )
                        }
                    }
                }
            }

            Surface(
                color = CyanContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Nota de cotizaciones: cada bróker CFD aplica su propio spread y proveedor de liquidez (ej. Pepperstone, IC Markets, OANDA, Binance). Al elegir tu bróker aquí, TradingView abrirá el feed más cercano a tu plataforma.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanOnContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
