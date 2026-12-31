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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.AccountFinanceConfig
import com.example.data.FinancialControlSnapshot
import com.example.data.HoldingAssetKind
import com.example.data.PortfolioHoldingRecord
import com.example.data.SavedInvestmentPlan
import com.example.data.SavedPlanMode
import com.example.data.TradeEntryRecord
import com.example.data.TradeExecutionMode
import com.example.data.network.FinanceDocumentAiParser
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import kotlinx.coroutines.launch
import java.util.Locale

private enum class CreatedTradesFilter(val label: String) {
    TODAS("Todas"),
    REALES("Reales"),
    VIRTUALES("Simulación (Virtual)")
}

/**
 * Unified Tab 2 ("Entradas y Cartera"):
 * 1) Account balance, Linked Real Investment Plans, Add Stocks & Crypto holdings, and Broker % Calibration Adjustment.
 * 2) Complete XTB/Broker Trade Simulator (Manual OR Auto-Fill from Photo via Gemini AI) with live Margin, Spread, Risk/Reward.
 * 3) "Entradas creadas" list strictly separating Real vs Simulación (Virtual) with Manual or Virtual Live Close!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TradeSimulatorTabSection(
    snapshot: FinancialControlSnapshot,
    savedPlans: List<SavedInvestmentPlan>,
    brokerName: String,
    isEffectivePro: Boolean,
    livePriceLookup: (String) -> Double?,
    onSaveConfig: (AccountFinanceConfig) -> Unit,
    onUpsertTrade: (TradeEntryRecord) -> Unit,
    onDeleteTrade: (String) -> Unit,
    onUpsertHolding: (PortfolioHoldingRecord) -> Unit,
    onDeleteHolding: (String) -> Unit,
    onOpenPlanSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val parser = remember(context) { FinanceDocumentAiParser(context) }

    // Account & Broker % Adjustment inputs
    var cashInput by remember(snapshot.config.accountCashUsd) {
        mutableStateOf(String.format(Locale.US, "%.2f", snapshot.config.accountCashUsd))
    }
    var adjPctInput by remember(snapshot.config.brokerAdjustmentPct) {
        mutableStateOf(String.format(Locale.US, "%.2f", snapshot.config.brokerAdjustmentPct))
    }

    // Add Stock / Crypto Holding state
    var showAddHolding by remember { mutableStateOf(false) }
    var holdingKind by remember { mutableStateOf(HoldingAssetKind.ACCION) }
    var holdingSymbol by remember { mutableStateOf("") }
    var holdingQtyInput by remember { mutableStateOf("1") }
    var holdingPriceInput by remember { mutableStateOf("") }

    // Trade Entry Simulator state
    var tradeMode by remember { mutableStateOf(TradeExecutionMode.VIRTUAL) }
    var symbolInput by remember { mutableStateOf("EUR/USD") }
    var directionInput by remember { mutableStateOf("ALZA") }
    var volumeInput by remember { mutableStateOf("0.10") }
    var contractInput by remember { mutableStateOf("100000") }
    var entryPriceInput by remember { mutableStateOf("") }
    var spreadInput by remember { mutableStateOf("0.0002") }
    var commissionInput by remember { mutableStateOf("0.0") }
    var leverageInput by remember { mutableStateOf("30") }
    var stopLossInput by remember { mutableStateOf("") }
    var takeProfitInput by remember { mutableStateOf("") }
    var closePriceInput by remember { mutableStateOf("") }
    var manualPnlInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var aiReadingPhoto by remember { mutableStateOf(false) }
    var simFeedback by remember { mutableStateOf<String?>(null) }

    // Created trades list filter + inline close state
    var createdFilter by remember { mutableStateOf(CreatedTradesFilter.TODAS) }
    var closingTradeId by remember { mutableStateOf<String?>(null) }
    var closingPriceDraft by remember { mutableStateOf("") }
    var closingManualPnlDraft by remember { mutableStateOf("") }

    val tradePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            aiReadingPhoto = true
            simFeedback = "Leyendo captura de entrada con IA..."
            scope.launch {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                runCatching { parser.parseTradeEntryAttachment(uri, mime) }
                    .onSuccess { draft ->
                        aiReadingPhoto = false
                        symbolInput = draft.symbol
                        directionInput = draft.direction
                        volumeInput = String.format(Locale.US, "%.4f", draft.volumeLots).trimEnd('0').trimEnd('.')
                        contractInput = String.format(Locale.US, "%.0f", TradeEntryRecord.defaultContractSizeFor(draft.symbol))
                        if (draft.entryPrice > 0.0) entryPriceInput = draft.entryPrice.toString()
                        spreadInput = draft.spreadPts.toString()
                        commissionInput = draft.commissionSwapUsd.toString()
                        leverageInput = draft.leverage.toString()
                        stopLossInput = draft.stopLoss?.toString().orEmpty()
                        takeProfitInput = draft.takeProfit?.toString().orEmpty()
                        closePriceInput = draft.closePrice?.toString().orEmpty()
                        manualPnlInput = draft.realizedPnlUsd?.toString().orEmpty()
                        notesInput = draft.notes
                        simFeedback = "Formulario llenado automáticamente desde foto: ${draft.symbol} (${draft.direction}). Revisa y guarda."
                    }
                    .onFailure { e ->
                        aiReadingPhoto = false
                        simFeedback = e.localizedMessage ?: "No se pudo leer la foto. Puedes llenar los datos manualmente."
                    }
            }
        }
    }

    // Live consolidated wealth calculation (Account Cash + Linked Real Plans + Stocks + Crypto + Real Trades P&L)
    val realPlans = remember(savedPlans) { savedPlans.filter { it.mode == SavedPlanMode.REAL } }
    val linkedRealPlansValue = remember(realPlans, snapshot.config.linkedRealPlanIds) {
        realPlans.filter { snapshot.config.linkedRealPlanIds.isEmpty() || it.id in snapshot.config.linkedRealPlanIds }
            .sumOf { it.capitalUsd }
    }
    val stocksValue = snapshot.holdings.filter { it.kind == HoldingAssetKind.ACCION }
        .sumOf { it.currentValueUsd(livePriceLookup(it.symbol)) }
    val cryptoValue = snapshot.holdings.filter { it.kind == HoldingAssetKind.CRIPTO }
        .sumOf { it.currentValueUsd(livePriceLookup(it.symbol)) }
    val realTradesPnl = snapshot.trades.filter { it.mode == TradeExecutionMode.REAL }
        .sumOf { it.computeNetPnlUsd(livePriceLookup(it.symbol)) }
    val virtualTradesPnl = snapshot.trades.filter { it.mode == TradeExecutionMode.VIRTUAL }
        .sumOf { it.computeNetPnlUsd(livePriceLookup(it.symbol)) }

    val consolidatedRefUsd = snapshot.config.accountCashUsd + linkedRealPlansValue + stocksValue + cryptoValue + realTradesPnl
    val adjustedBrokerUsd = consolidatedRefUsd * (1.0 + snapshot.config.brokerAdjustmentPct / 100.0)

    // Preview ticket calculation
    val previewRecord = TradeEntryRecord(
        mode = tradeMode,
        symbol = symbolInput.trim().uppercase().ifBlank { "EUR/USD" },
        direction = directionInput,
        volumeLots = volumeInput.toDoubleOrNull()?.coerceAtLeast(0.0001) ?: 0.1,
        contractSize = contractInput.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 1.0,
        entryPrice = entryPriceInput.toDoubleOrNull() ?: (livePriceLookup(symbolInput) ?: 0.0),
        spreadPts = spreadInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        commissionSwapUsd = commissionInput.toDoubleOrNull() ?: 0.0,
        leverage = leverageInput.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 10.0,
        stopLoss = stopLossInput.toDoubleOrNull(),
        takeProfit = takeProfitInput.toDoubleOrNull(),
        closePrice = closePriceInput.toDoubleOrNull(),
        isClosed = closePriceInput.toDoubleOrNull() != null || manualPnlInput.toDoubleOrNull() != null,
        manualPnlOverrideUsd = manualPnlInput.toDoubleOrNull(),
        notes = notesInput.trim()
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. UNIFIED ACCOUNT BALANCE + REAL PLANS + STOCKS/CRYPTO + BROKER % ADJUSTMENT
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("card_account_finance_control"),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Control Financiero de Cuenta ($brokerName)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = "Unifica efectivo, planes reales, acciones, cripto, entradas y % de ajuste de tu bróker.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SemanticPill(
                        text = "Ref. Total: $${"%.2f".format(Locale.US, consolidatedRefUsd)}",
                        containerColor = CyanContainer.copy(alpha = 0.65f),
                        contentColor = CyanOnContainer
                    )
                    SemanticPill(
                        text = "Ajustado Bróker (${"%+.1f".format(Locale.US, snapshot.config.brokerAdjustmentPct)}%): $${"%.2f".format(Locale.US, adjustedBrokerUsd)}",
                        containerColor = EmeraldContainer.copy(alpha = 0.75f),
                        contentColor = EmeraldOnContainer
                    )
                    SemanticPill(
                        text = "P&L Real: ${"%+.2f".format(Locale.US, realTradesPnl)} USD",
                        containerColor = if (realTradesPnl >= 0.0) EmeraldContainer else CrimsonContainer,
                        contentColor = if (realTradesPnl >= 0.0) EmeraldOnContainer else CrimsonOnContainer
                    )
                    SemanticPill(
                        text = "P&L Simulado: ${"%+.2f".format(Locale.US, virtualTradesPnl)} USD",
                        containerColor = AmberContainer.copy(alpha = 0.7f),
                        contentColor = AmberOnContainer
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cashInput,
                        onValueChange = { cashInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Saldo cuenta USD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_account_cash")
                    )
                    OutlinedTextField(
                        value = adjPctInput,
                        onValueChange = { adjPctInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                        label = { Text("% Ajuste bróker") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_broker_adj_pct")
                    )
                }
                OutlinedButton(
                    onClick = {
                        val cash = cashInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: snapshot.config.accountCashUsd
                        val adj = adjPctInput.toDoubleOrNull()?.coerceIn(-50.0, 50.0) ?: 0.0
                        onSaveConfig(snapshot.config.copy(accountCashUsd = cash, brokerAdjustmentPct = adj))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_account_config")
                ) {
                    Text("Guardar saldo y porcentaje de ajuste bróker", fontWeight = FontWeight.Bold)
                }

                // Link Real Investment Plans
                if (realPlans.isNotEmpty()) {
                    Text(
                        text = "Planes de inversión reales vinculados (${realPlans.size}):",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        realPlans.forEach { plan ->
                            val isLinked = snapshot.config.linkedRealPlanIds.isEmpty() || plan.id in snapshot.config.linkedRealPlanIds
                            FilterChip(
                                selected = isLinked,
                                onClick = {
                                    val baseSet = if (snapshot.config.linkedRealPlanIds.isEmpty()) {
                                        realPlans.map { it.id }.toSet()
                                    } else {
                                        snapshot.config.linkedRealPlanIds
                                    }
                                    val next = if (plan.id in baseSet) baseSet - plan.id else baseSet + plan.id
                                    onSaveConfig(snapshot.config.copy(linkedRealPlanIds = next))
                                },
                                label = { Text("${plan.name} ($${"%.0f".format(Locale.US, plan.capitalUsd)})") }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Stocks & Crypto Holdings Manager
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Acciones ($${"%.0f".format(Locale.US, stocksValue)}) y Cripto ($${"%.0f".format(Locale.US, cryptoValue)})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${snapshot.holdings.size} posiciones registradas con lote y precio.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddHolding = !showAddHolding },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_toggle_add_holding")
                    ) {
                        Text(if (showAddHolding) "Cerrar" else "+ Acción / Cripto")
                    }
                }

                if (showAddHolding) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldingAssetKind.entries.forEach { k ->
                            FilterChip(
                                selected = holdingKind == k,
                                onClick = { holdingKind = k },
                                label = { Text(k.labelEs) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }
                    }
                    UniversalInstrumentSearchBox(
                        query = holdingSymbol,
                        onQueryChange = { holdingSymbol = it },
                        onSelectInstrument = { picked ->
                            holdingSymbol = picked.symbol
                            livePriceLookup(picked.symbol)?.let { holdingPriceInput = it.toString() }
                        },
                        label = if (holdingKind == HoldingAssetKind.CRIPTO) "Buscar cripto (BTC, ETH, SOL...)" else "Buscar acción (NVDA, KO, AAPL...)",
                        testTagPrefix = "holding_search"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = holdingQtyInput,
                            onValueChange = { holdingQtyInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Lote / Cantidad") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = holdingPriceInput,
                            onValueChange = { holdingPriceInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Precio compra USD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val sym = holdingSymbol.trim().uppercase()
                            val qty = holdingQtyInput.toDoubleOrNull() ?: 0.0
                            val px = holdingPriceInput.toDoubleOrNull() ?: (livePriceLookup(sym) ?: 0.0)
                            if (sym.isNotBlank() && qty > 0.0 && px > 0.0) {
                                onUpsertHolding(
                                    PortfolioHoldingRecord(
                                        kind = holdingKind,
                                        symbol = sym,
                                        quantityLots = qty,
                                        avgBuyPrice = px,
                                        brokerNote = brokerName
                                    )
                                )
                                holdingSymbol = ""
                                holdingQtyInput = "1"
                                holdingPriceInput = ""
                                showAddHolding = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_confirm_add_holding")
                    ) {
                        Text("Adicionar ${holdingKind.labelEs} al control financiero")
                    }
                }

                snapshot.holdings.forEach { h ->
                    val livePx = livePriceLookup(h.symbol)
                    val pnl = h.unrealizedPnlUsd(livePx)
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${h.kind.labelEs} · ${h.symbol} (${h.quantityLots} u. @ $${"%.2f".format(Locale.US, h.avgBuyPrice)})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Actual: $${"%.2f".format(Locale.US, h.currentValueUsd(livePx))} USD (${"%+.2f".format(Locale.US, pnl)} USD)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pnl >= 0.0) EmeraldOnContainer else CrimsonOnContainer
                                )
                            }
                            IconButton(onClick = { onDeleteHolding(h.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar ${h.symbol}", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // 2. XTB-STYLE TRADE ENTRY SIMULATOR (MANUAL + AI PHOTO AUTO-FILL)
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("card_trade_entry_simulator"),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Simulador y Registro de Entradas ($brokerName)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = "Registra manual o adjunta una foto de tu entrada para llenarla con IA. Elige si es Real o Simulación (Virtual).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Real vs Simulation toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TradeExecutionMode.entries.forEach { m ->
                        FilterChip(
                            selected = tradeMode == m,
                            onClick = { tradeMode = m },
                            label = { Text(m.labelEs, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sim_mode_${m.code.lowercase()}")
                        )
                    }
                }

                // Auto-fill from Photo with Gemini AI (Zero-permission Photo Picker)
                OutlinedButton(
                    onClick = {
                        if (isEffectivePro) {
                            tradePhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            onOpenPlanSettings()
                        }
                    },
                    enabled = !aiReadingPhoto,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_autofill_trade_photo_ai")
                ) {
                    if (aiReadingPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Leyendo foto con IA...")
                    } else {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEffectivePro) "Llenar entrada desde foto con IA (automático)" else "Llenar entrada desde foto con IA (Plan Pro)")
                    }
                }

                simFeedback?.let {
                    Surface(
                        color = CyanContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = CyanOnContainer, modifier = Modifier.padding(8.dp))
                    }
                }

                UniversalInstrumentSearchBox(
                    query = symbolInput,
                    onQueryChange = { symbolInput = it },
                    onSelectInstrument = { picked ->
                        symbolInput = picked.symbol
                        contractInput = String.format(Locale.US, "%.0f", TradeEntryRecord.defaultContractSizeFor(picked.symbol))
                        livePriceLookup(picked.symbol)?.let { entryPriceInput = it.toString() }
                    },
                    label = "Instrumento (ej. EUR/USD, BTC/USD, XAU/USD, NVDA)",
                    testTagPrefix = "trade_sim_symbol"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALZA" to "Compra (Alza ↑)", "BAJA" to "Venta (Baja ↓)").forEach { (dir, lbl) ->
                        FilterChip(
                            selected = directionInput == dir,
                            onClick = { directionInput = dir },
                            label = { Text(lbl) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = volumeInput,
                        onValueChange = { volumeInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Volumen / Lote") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sim_volume_input")
                    )
                    OutlinedTextField(
                        value = contractInput,
                        onValueChange = { contractInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Tamaño contrato") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = entryPriceInput,
                        onValueChange = { entryPriceInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Precio entrada") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sim_entry_price_input")
                    )
                    OutlinedTextField(
                        value = spreadInput,
                        onValueChange = { spreadInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Spread") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sim_spread_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = leverageInput,
                        onValueChange = { leverageInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Apalancamiento 1:x") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = commissionInput,
                        onValueChange = { commissionInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                        label = { Text("Comisión/Swap USD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stopLossInput,
                        onValueChange = { stopLossInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Stop Loss (opc.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = takeProfitInput,
                        onValueChange = { takeProfitInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Take Profit (opc.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = closePriceInput,
                        onValueChange = { closePriceInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Precio cierre (opc.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = manualPnlInput,
                        onValueChange = { manualPnlInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                        label = { Text("Utilidad USD (opc.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live Ticket Calculation Strip
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPill("Margen: $${"%.2f".format(Locale.US, previewRecord.requiredMarginUsd)}", CyanContainer, CyanOnContainer)
                        SemanticPill("Spread: $${"%.2f".format(Locale.US, previewRecord.spreadCostUsd)}", AmberContainer, AmberOnContainer)
                        previewRecord.estimatedRiskUsd?.let {
                            SemanticPill("Riesgo SL: -$${"%.2f".format(Locale.US, it)}", CrimsonContainer, CrimsonOnContainer)
                        }
                        previewRecord.estimatedRewardUsd?.let {
                            SemanticPill("Meta TP: +$${"%.2f".format(Locale.US, it)}", EmeraldContainer, EmeraldOnContainer)
                        }
                        previewRecord.riskRewardRatio?.let {
                            SemanticPill("R:R 1:${"%.2f".format(Locale.US, it)}", EmeraldContainer, EmeraldOnContainer)
                        }
                    }
                }

                Button(
                    onClick = {
                        if (previewRecord.symbol.isNotBlank() && previewRecord.entryPrice > 0.0) {
                            onUpsertTrade(previewRecord)
                            simFeedback = "Entrada creada en «Entradas creadas (${previewRecord.mode.labelEs})»."
                            closePriceInput = ""
                            manualPnlInput = ""
                            notesInput = ""
                        } else {
                            simFeedback = "Ingresa el instrumento y un precio de entrada válido."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_trade_entry")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Crear entrada (${tradeMode.labelEs})", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. "ENTRADAS CREADAS" LIST (REAL & SIMULACIÓN / VIRTUAL)
        val filteredTrades = remember(snapshot.trades, createdFilter) {
            when (createdFilter) {
                CreatedTradesFilter.TODAS -> snapshot.trades
                CreatedTradesFilter.REALES -> snapshot.trades.filter { it.mode == TradeExecutionMode.REAL }
                CreatedTradesFilter.VIRTUALES -> snapshot.trades.filter { it.mode == TradeExecutionMode.VIRTUAL }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Entradas creadas (${filteredTrades.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CreatedTradesFilter.entries.forEach { f ->
                    FilterChip(
                        selected = createdFilter == f,
                        onClick = { createdFilter = f },
                        label = { Text(f.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_created_trades_${f.name.lowercase()}")
                    )
                }
            }

            if (filteredTrades.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aún no tienes entradas creadas en esta vista. Usa el simulador de arriba en modo Real o Simulación (Virtual).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                filteredTrades.forEach { trade ->
                    val livePx = livePriceLookup(trade.symbol)
                    val pnl = trade.computeNetPnlUsd(livePx)
                    val isWin = pnl >= 0.0
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${trade.symbol} · ${trade.direction} · Lote ${trade.volumeLots}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${trade.mode.labelEs} · Entrada ${trade.entryPrice}${trade.closePrice?.let { " → Cierre $it" } ?: " (Abierta)"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SemanticPill(
                                    text = "${"%+.2f".format(Locale.US, pnl)} USD",
                                    containerColor = if (isWin) EmeraldContainer else CrimsonContainer,
                                    contentColor = if (isWin) EmeraldOnContainer else CrimsonOnContainer
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!trade.isClosed) {
                                    OutlinedButton(
                                        onClick = {
                                            closingTradeId = if (closingTradeId == trade.id) null else trade.id
                                            closingPriceDraft = livePx?.toString().orEmpty()
                                            closingManualPnlDraft = ""
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Registrar resultado")
                                    }
                                } else {
                                    SemanticPill("Cerrada", CyanContainer.copy(alpha = 0.6f), CyanOnContainer)
                                }
                                IconButton(onClick = { onDeleteTrade(trade.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Borrar entrada", tint = MaterialTheme.colorScheme.error)
                                }
                            }

                            if (closingTradeId == trade.id) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = closingPriceDraft,
                                        onValueChange = { closingPriceDraft = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                        label = { Text("Precio cierre") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = closingManualPnlDraft,
                                        onValueChange = { closingManualPnlDraft = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                                        label = { Text("Utilidad USD (opc.)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val cp = closingPriceDraft.toDoubleOrNull() ?: livePx ?: trade.entryPrice
                                            val mp = closingManualPnlDraft.toDoubleOrNull()
                                            onUpsertTrade(
                                                trade.copy(
                                                    closePrice = cp,
                                                    manualPnlOverrideUsd = mp,
                                                    isClosed = true,
                                                    closedAtMs = System.currentTimeMillis()
                                                )
                                            )
                                            closingTradeId = null
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("Guardar cierre manual")
                                    }
                                    if (livePx != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onUpsertTrade(
                                                    trade.copy(
                                                        closePrice = livePx,
                                                        isClosed = true,
                                                        closedAtMs = System.currentTimeMillis()
                                                    )
                                                )
                                                closingTradeId = null
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Text("Cierre virtual vivo")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
