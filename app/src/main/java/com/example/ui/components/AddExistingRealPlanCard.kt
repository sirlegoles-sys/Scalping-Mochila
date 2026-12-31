package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SavedPlanMode
import com.example.data.network.FinanceDocumentAiParser
import com.example.domain.PlannedAllocationItem
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import kotlinx.coroutines.launch
import java.util.Locale

private data class DraftRealPlanRow(
    val symbol: String,
    val weightPct: Int,
    val entryPrice: Double
)

/**
 * Lets users add an ALREADY-EXISTING real investment plan (e.g. from XTB, Trii, IBKR)
 * either manually OR automatically via Photo/PDF attachment using Gemini AI (zero storage permissions).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExistingRealPlanCard(
    brokerName: String,
    countryCode: String,
    isEffectivePro: Boolean,
    livePriceLookup: (String) -> Double?,
    onOpenPlanSettings: () -> Unit,
    onSaveRealPlan: (
        name: String,
        mode: SavedPlanMode,
        countryCode: String,
        sectors: List<String>,
        capitalUsd: Double,
        horizonYears: Int,
        weightedAnnualRatePct: Double,
        allocations: List<PlannedAllocationItem>
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val parser = remember(context) { FinanceDocumentAiParser(context) }

    var expanded by remember { mutableStateOf(false) }
    var planName by remember { mutableStateOf("") }
    var capitalInput by remember { mutableStateOf("500") }
    var assetQuery by remember { mutableStateOf("") }
    var weightInput by remember { mutableStateOf("25") }
    var rows by remember { mutableStateOf<List<DraftRealPlanRow>>(emptyList()) }
    var aiLoading by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun handleAttachment(uri: android.net.Uri, mimeType: String) {
        if (!isEffectivePro) {
            errorMsg = "La lectura automática por foto/PDF con IA es exclusiva del Plan Pro. Puedes llenar el plan manualmente abajo."
            return
        }
        aiLoading = true
        errorMsg = null
        statusMsg = "Leyendo plan real con IA..."
        scope.launch {
            runCatching { parser.parseRealInvestmentPlanAttachment(uri, mimeType) }
                .onSuccess { draft ->
                    aiLoading = false
                    planName = draft.planName
                    capitalInput = String.format(Locale.US, "%.2f", draft.totalCapitalUsd)
                    rows = draft.assets.map { a ->
                        DraftRealPlanRow(
                            symbol = a.symbol,
                            weightPct = a.weightPct,
                            entryPrice = if (a.avgPrice > 0.0) a.avgPrice else (livePriceLookup(a.symbol) ?: 100.0)
                        )
                    }
                    statusMsg = "${draft.summaryNote} Revisa los campos y guarda tu plan real."
                }
                .onFailure { e ->
                    aiLoading = false
                    statusMsg = null
                    errorMsg = e.localizedMessage ?: "No se pudo leer el adjunto. Intenta con otra imagen/PDF o llena manualmente."
                }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            handleAttachment(uri, mime)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            handleAttachment(uri, mime)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_add_existing_real_plan"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Adicionar Plan Real Existente",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "¿Ya tienes un plan real en $brokerName u otro bróker? Cárgalo manual o con foto/PDF (IA).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_toggle_add_real_plan")
                ) {
                    Text(if (expanded) "Cerrar" else "+ Adicionar")
                }
            }

            if (expanded) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isEffectivePro) {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                onOpenPlanSettings()
                            }
                        },
                        enabled = !aiLoading,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_real_plan_photo_ai")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEffectivePro) "Foto con IA" else "Foto IA (Pro)")
                    }
                    OutlinedButton(
                        onClick = {
                            if (isEffectivePro) {
                                pdfPicker.launch(arrayOf("application/pdf", "text/csv", "text/plain"))
                            } else {
                                onOpenPlanSettings()
                            }
                        },
                        enabled = !aiLoading,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_real_plan_pdf_ai")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEffectivePro) "PDF / Archivo IA" else "PDF IA (Pro)")
                    }
                }

                if (aiLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Analizando adjunto con Gemini...", style = MaterialTheme.typography.labelMedium)
                    }
                }

                statusMsg?.let {
                    Surface(
                        color = EmeraldContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = EmeraldOnContainer, modifier = Modifier.padding(8.dp))
                    }
                }
                errorMsg?.let {
                    Surface(
                        color = AmberContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = AmberOnContainer, modifier = Modifier.padding(8.dp))
                    }
                }

                OutlinedTextField(
                    value = planName,
                    onValueChange = { planName = it },
                    label = { Text("Nombre del plan real (ej. Plan ETFs XTB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("real_plan_name_input")
                )
                OutlinedTextField(
                    value = capitalInput,
                    onValueChange = { capitalInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Capital actual invertido (USD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("real_plan_capital_input")
                )

                UniversalInstrumentSearchBox(
                    query = assetQuery,
                    onQueryChange = { assetQuery = it },
                    onSelectInstrument = { picked ->
                        val w = weightInput.toIntOrNull()?.coerceIn(1, 100) ?: 25
                        val px = livePriceLookup(picked.symbol) ?: 100.0
                        rows = rows.filterNot { it.symbol.equals(picked.symbol, ignoreCase = true) } +
                            DraftRealPlanRow(picked.symbol, w, px)
                        assetQuery = ""
                    },
                    label = "Agregar activo al plan real (busca símbolo o nombre)",
                    testTagPrefix = "real_plan_asset_search"
                )

                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Peso % para el próximo activo agregado (ej. 25)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (rows.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.forEach { row ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${row.symbol} · ${row.weightPct}% · Ref $${"%.2f".format(Locale.US, row.entryPrice)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { rows = rows.filterNot { it.symbol == row.symbol } }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Quitar ${row.symbol}", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val cap = capitalInput.toDoubleOrNull()?.coerceAtLeast(10.0) ?: 500.0
                        val finalRows = rows.ifEmpty {
                            listOf(DraftRealPlanRow("VOO", 100, livePriceLookup("VOO") ?: 500.0))
                        }
                        val sumW = finalRows.sumOf { it.weightPct }.coerceAtLeast(1)
                        val allocations = finalRows.map { r ->
                            val normW = ((r.weightPct * 100) / sumW).coerceIn(1, 100)
                            PlannedAllocationItem(
                                ticker = r.symbol,
                                name = r.symbol,
                                sector = com.example.domain.InvestmentSector.FONDOS_ETF,
                                weightPct = normW,
                                entryPrice = r.entryPrice,
                                expectedAnnualRatePct = 9.5,
                                justificationEs = "Plan real existente cargado por el usuario ($brokerName)."
                            )
                        }
                        onSaveRealPlan(
                            planName.trim().ifBlank { "Plan Real $brokerName" },
                            SavedPlanMode.REAL,
                            countryCode,
                            listOf("Plan Real ($brokerName)"),
                            cap,
                            3,
                            9.5,
                            allocations
                        )
                        statusMsg = "Plan Real guardado en «Planes creados (Real)»."
                        planName = ""
                        rows = emptyList()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_existing_real_plan")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar Plan Real Existente", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
