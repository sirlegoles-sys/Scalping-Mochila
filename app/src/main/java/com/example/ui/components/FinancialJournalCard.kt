package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.JournalAccountType
import com.example.data.ReportPeriod
import com.example.data.local.JournalEntryEntity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import com.example.domain.CsvImportPreview
import com.example.domain.FinancialReportEngine
import com.example.domain.InvestmentPortfolioEngine
import com.example.domain.JournalCsvImporter
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

/**
 * Pillar 4 — Financial Journal & Periodic Reports (Daily / Weekly / Monthly / Annual).
 * Strictly separates REAL vs DEMO vs SIMULATION vs DEPOSITS / WITHDRAWALS.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinancialJournalSection(
    entries: List<JournalEntryEntity>,
    onAddEntry: (JournalEntryEntity) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    hasFinancialConsent: Boolean = true,
    onAcceptFinancialConsent: () -> Unit = {},
    brokerName: String = "tu bróker",
    modifier: Modifier = Modifier
) {
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.SEMANAL) }
    var accountFilter by remember { mutableStateOf<JournalAccountType?>(JournalAccountType.REAL) }
    var showForm by remember { mutableStateOf(false) }
    var showXtbReportForm by remember { mutableStateOf(false) }
    var showCsvImporter by remember { mutableStateOf(false) }
    var pendingConsentAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var dialogResponsibilityChecked by remember { mutableStateOf(false) }
    var dialogPrivacyChecked by remember { mutableStateOf(false) }

    fun requireFinancialConsentThen(action: () -> Unit) {
        if (hasFinancialConsent) {
            action()
        } else {
            dialogResponsibilityChecked = false
            dialogPrivacyChecked = false
            pendingConsentAction = action
        }
    }

    if (pendingConsentAction != null) {
        AlertDialog(
            onDismissRequest = { pendingConsentAction = null },
            icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldPrimary) },
            title = {
                Text(
                    text = "Autorización de Control Financiero y Datos",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Antes de registrar tu primera entrada o informe financiero, confirma estas dos autorizaciones para tu protección:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = dialogResponsibilityChecked,
                            onCheckedChange = { dialogResponsibilityChecked = it },
                            modifier = Modifier.testTag("fin_consent_resp_check")
                        )
                        Text(
                            text = "Entiendo que el Control Financiero es una bitácora personal auto-gestionada. La aplicación no ejecuta operaciones, no custodia dinero ni ofrece asesoría financiera; toda decisión es responsabilidad exclusiva del usuario.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = dialogPrivacyChecked,
                            onCheckedChange = { dialogPrivacyChecked = it },
                            modifier = Modifier.testTag("fin_consent_data_check")
                        )
                        Text(
                            text = "Autorizo guardar mis registros financieros y métricas personales bajo mi perfil de usuario (local y/o mi nube privada), con derecho a exportarlos o eliminarlos en cualquier momento.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAcceptFinancialConsent()
                        val action = pendingConsentAction
                        pendingConsentAction = null
                        action?.invoke()
                    },
                    enabled = dialogResponsibilityChecked && dialogPrivacyChecked,
                    modifier = Modifier.testTag("btn_accept_financial_consent")
                ) {
                    Text("Autorizar y continuar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConsentAction = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
    var csvText by remember { mutableStateOf("") }
    var csvIsSynthetic by remember { mutableStateOf(false) }
    var csvPreview by remember { mutableStateOf<CsvImportPreview?>(null) }
    var csvImportFeedback by remember { mutableStateOf<String?>(null) }

    // Dedicated XTB Daily / Weekly / Monthly summary report form state
    var xtbPeriod by remember { mutableStateOf(ReportPeriod.SEMANAL) }
    var xtbAccount by remember { mutableStateOf(JournalAccountType.REAL) }
    var xtbGrossInput by remember { mutableStateOf("") }
    var xtbFeesInput by remember { mutableStateOf("0") }
    var xtbTradesCount by remember { mutableStateOf("") }
    var xtbEndingBalance by remember { mutableStateOf("") }
    var xtbNotes by remember { mutableStateOf("") }
    var xtbSavedFeedback by remember { mutableStateOf<String?>(null) }

    var formAccount by remember { mutableStateOf(JournalAccountType.REAL) }
    var formSymbol by remember { mutableStateOf("") }
    var formDirection by remember { mutableStateOf("LONG") }
    var formStrategy by remember { mutableStateOf("") }
    var formGross by remember { mutableStateOf("") }
    var formFees by remember { mutableStateOf("0") }
    var formRadarAdvised by remember { mutableStateOf(false) }
    var formPriceHit by remember { mutableStateOf(false) }
    var formRiskOk by remember { mutableStateOf(true) }
    var formNotes by remember { mutableStateOf("") }

    val report = remember(entries, selectedPeriod, accountFilter) {
        FinancialReportEngine.buildReport(entries, selectedPeriod, accountFilter)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Text(
                    text = "Control Financiero y Reportes ($brokerName)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(
                    text = "${entries.size} reg.",
                    containerColor = CyanContainer.copy(alpha = 0.55f),
                    contentColor = CyanOnContainer
                )
            }
            Text(
                text = "Registra tus entradas individuales, informes de $brokerName (Diario, Semanal, Mensual), CSV y planes de inversión. Separa Real, Demo, Simulación, Depósitos y Retiros.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SemanticPill(
                text = if (hasFinancialConsent) "✓ Permiso financiero y de datos autorizado" else "🔒 Requiere autorización legal en la primera entrada",
                containerColor = if (hasFinancialConsent) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.7f),
                contentColor = if (hasFinancialConsent) EmeraldOnContainer else AmberOnContainer
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ReportPeriod.entries) { p ->
                    FilterChip(
                        selected = selectedPeriod == p,
                        onClick = { selectedPeriod = p },
                        label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(JournalAccountType.REAL, JournalAccountType.DEMO, JournalAccountType.SIMULACION, null)) { acct ->
                    FilterChip(
                        selected = accountFilter == acct,
                        onClick = { accountFilter = acct },
                        label = { Text(acct?.label ?: "Todas op.", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Summary KPI strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniKpi(
                    label = "Neto USD",
                    value = "%+.2f".format(Locale.US, report.netPnlUsd),
                    positive = report.netPnlUsd >= 0.0,
                    modifier = Modifier.weight(1f)
                )
                MiniKpi(
                    label = "Días +/-",
                    value = "${report.positiveDays}/${report.negativeDays}",
                    positive = report.positiveDays >= report.negativeDays,
                    modifier = Modifier.weight(1f)
                )
                MiniKpi(
                    label = "Caída máx.",
                    value = "-${"%.2f".format(Locale.US, report.maxDrawdownUsd)}",
                    positive = report.maxDrawdownUsd <= 0.01,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.equityCurve.size >= 2) {
                EquityCurveChart(points = report.equityCurve)
            }

            // Grouped per-asset financial summary table
            val groupedByAsset = remember(entries, accountFilter) {
                entries
                    .filter { e ->
                        val isCash = e.accountType == JournalAccountType.DEPOSITO.name || e.accountType == JournalAccountType.RETIRO.name
                        !isCash && (accountFilter == null || e.accountType == accountFilter?.name)
                    }
                    .groupBy { it.symbol.ifBlank { "SIN_SIMBOLO" } }
                    .map { (sym, list) ->
                        val w = list.count { it.netPnlUsd > 0.0 }
                        val l = list.count { it.netPnlUsd < 0.0 }
                        val net = list.sumOf { it.netPnlUsd }
                        JournalAssetRow(symbol = sym, count = list.size, wins = w, losses = l, netUsd = net)
                    }
                    .sortedByDescending { kotlin.math.abs(it.netUsd) }
                    .take(8)
            }
            if (groupedByAsset.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("journal_grouped_assets_card"),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Totalizado por instrumento (${groupedByAsset.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        groupedByAsset.forEach { row ->
                            val sign = if (row.netUsd >= 0.0) "+" else "-"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${row.symbol} (${row.count} op. · ${row.wins}G/${row.losses}P)",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$sign$${"%.2f".format(Locale.US, kotlin.math.abs(row.netUsd))}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (row.netUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Bruto: ${"%+.2f".format(Locale.US, report.grossPnlUsd)} · Costos/comisiones: ${"%.2f".format(Locale.US, report.feesUsd)} · Depósitos: ${"%.2f".format(Locale.US, report.depositTotalUsd)} · Retiros: ${"%.2f".format(Locale.US, report.withdrawalTotalUsd)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "3 capas (${report.tradeCount} entradas): Radar avisó ${report.radarAdvisedCount} · Precio cumplió ${report.priceHitCount} · Riesgo respetado ${report.riskRespectedCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            // Actionable conclusions (Keep / Adjust / Restudy)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("• ${report.recommendationKeep}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("• ${report.recommendationAdjust}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• ${report.recommendationRestudy}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (showXtbReportForm) {
                            showXtbReportForm = false
                        } else {
                            requireFinancialConsentThen {
                                showXtbReportForm = true
                                showForm = false
                                showCsvImporter = false
                                xtbSavedFeedback = null
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_toggle_xtb_report_form")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(if (showXtbReportForm) "Cerrar informe" else "Cargar Informe ($brokerName)")
                }
                OutlinedButton(
                    onClick = {
                        if (showForm) {
                            showForm = false
                        } else {
                            requireFinancialConsentThen {
                                showForm = true
                                showXtbReportForm = false
                                showCsvImporter = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_toggle_journal_form")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(if (showForm) "Cerrar entrada" else "Registrar entrada")
                }
                OutlinedButton(
                    onClick = {
                        if (showCsvImporter) {
                            showCsvImporter = false
                        } else {
                            requireFinancialConsentThen {
                                showCsvImporter = true
                                showXtbReportForm = false
                                showForm = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_toggle_csv_importer")
                ) {
                    Text(if (showCsvImporter) "Cerrar CSV" else "Importar CSV")
                }
            }

            if (showXtbReportForm) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cargar Informe de Rendimiento ($brokerName)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ingresa el resumen de tu informe de $brokerName (Diario, Semanal o Mensual) para actualizar tu curva de capital y métricas locales (sin contraseñas).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(ReportPeriod.DIARIO, ReportPeriod.SEMANAL, ReportPeriod.MENSUAL)) { p ->
                                FilterChip(
                                    selected = xtbPeriod == p,
                                    onClick = { xtbPeriod = p },
                                    label = { Text("${p.label}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(JournalAccountType.REAL, JournalAccountType.DEMO).forEach { acct ->
                                FilterChip(
                                    selected = xtbAccount == acct,
                                    onClick = { xtbAccount = acct },
                                    label = { Text("Cuenta ${acct.label}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = xtbGrossInput,
                                onValueChange = { xtbGrossInput = it },
                                label = { Text("Ganancia/Pérdida USD") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_xtb_gross")
                            )
                            OutlinedTextField(
                                value = xtbFeesInput,
                                onValueChange = { xtbFeesInput = it },
                                label = { Text("Swaps/Comis. USD") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_xtb_fees")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = xtbTradesCount,
                                onValueChange = { raw -> xtbTradesCount = raw.filter { it.isDigit() } },
                                label = { Text("# Operaciones") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = xtbEndingBalance,
                                onValueChange = { xtbEndingBalance = it },
                                label = { Text("Saldo final ($brokerName USD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = xtbNotes,
                            onValueChange = { xtbNotes = it },
                            label = { Text("Observaciones del informe ($brokerName)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val gross = xtbGrossInput.replace(",", ".").toDoubleOrNull() ?: return@Button
                                val fees = kotlin.math.abs(xtbFeesInput.replace(",", ".").toDoubleOrNull() ?: 0.0)
                                val tradesPart = xtbTradesCount.takeIf { it.isNotBlank() }?.let { "$it op." }
                                val balPart = xtbEndingBalance.replace(",", ".").toDoubleOrNull()
                                    ?.let { "Saldo $brokerName: $${"%.2f".format(Locale.US, it)}" }
                                val noteSummary = listOfNotNull(tradesPart, balPart, xtbNotes.trim().takeIf { it.isNotBlank() })
                                    .joinToString(" · ")
                                val brokerTag = brokerName.uppercase().replace(" ", "_").take(10)
                                val entry = JournalEntryEntity(
                                    accountType = xtbAccount.name,
                                    symbol = "${brokerTag}_${xtbPeriod.name}",
                                    direction = if (gross >= 0.0) "LONG" else "SHORT",
                                    strategyTag = "Informe $brokerName ${xtbPeriod.label}",
                                    sessionTag = SessionCalendar.formatCotDisplay(System.currentTimeMillis()),
                                    entryPrice = null,
                                    exitPrice = null,
                                    grossPnlUsd = gross,
                                    feesUsd = fees,
                                    netPnlUsd = gross - fees,
                                    radarAdvised = true,
                                    priceHitTarget = gross > 0.0,
                                    riskRespected = true,
                                    notes = noteSummary.ifBlank { "Extracto ${xtbPeriod.label} ($brokerName)" },
                                    timestampUtc = SessionCalendar.formatUtcIso(System.currentTimeMillis())
                                )
                                onAddEntry(entry)
                                selectedPeriod = xtbPeriod
                                accountFilter = xtbAccount
                                xtbGrossInput = ""
                                xtbFeesInput = "0"
                                xtbTradesCount = ""
                                xtbEndingBalance = ""
                                xtbNotes = ""
                                showXtbReportForm = false
                                xtbSavedFeedback = "Informe $brokerName (${xtbPeriod.label}) guardado en tu Control Financiero."
                            },
                            enabled = xtbGrossInput.replace(",", ".").toDoubleOrNull() != null,
                            modifier = Modifier.fillMaxWidth().testTag("btn_save_xtb_report")
                        ) {
                            Text("Guardar Informe ${xtbPeriod.label}")
                        }
                    }
                }
            }

            xtbSavedFeedback?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldPrimary
                )
            }

            if (showCsvImporter) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Importador privado CSV/TSV (modo prueba sin escribir)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Formato: timestamp_utc,account_type,symbol,direction,gross_usd,fees_usd,currency,strategy,notes. No sube datos a terceros ni pide contraseñas de $brokerName.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = csvText,
                            onValueChange = {
                                csvText = it
                                csvIsSynthetic = false
                                csvPreview = null
                                csvImportFeedback = null
                            },
                            label = { Text("Pegar CSV/TSV o cargar fixture sintético") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_csv_dry_run")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    csvText = JournalCsvImporter.syntheticTestFixtureCsv
                                    csvIsSynthetic = true
                                    csvPreview = null
                                    csvImportFeedback = null
                                },
                                modifier = Modifier.testTag("btn_load_csv_synthetic_fixture")
                            ) {
                                Text("Cargar fixture sintético")
                            }
                            OutlinedButton(
                                onClick = {
                                    csvPreview = JournalCsvImporter.buildPreview(
                                        rawText = csvText,
                                        existingEntries = entries,
                                        isSyntheticFixture = csvIsSynthetic
                                    )
                                    csvImportFeedback = null
                                },
                                enabled = csvText.isNotBlank(),
                                modifier = Modifier.testTag("btn_preview_csv_dry_run")
                            ) {
                                Text("Vista previa (sin escribir)")
                            }
                        }

                        csvPreview?.let { preview ->
                            if (preview.isSyntheticFixture) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = AmberContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "FIXTURE SINTÉTICO DE PRUEBA: estos registros no provienen de una exportación real de tu bróker.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberOnContainer,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SemanticPill(
                                    text = "Válidos: ${preview.validCount}",
                                    containerColor = EmeraldContainer.copy(alpha = 0.55f),
                                    contentColor = EmeraldOnContainer
                                )
                                SemanticPill(
                                    text = "Duplicados: ${preview.duplicateCount}",
                                    containerColor = AmberContainer.copy(alpha = 0.55f),
                                    contentColor = AmberOnContainer
                                )
                                SemanticPill(
                                    text = "Omitidos: ${preview.skippedLines}",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            preview.rows.take(8).forEach { row ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "${if (row.isDuplicate) "[DUPLICADO] " else "[OK] "}${row.entry.accountType} · ${row.entry.symbol} · ${row.entry.direction} · ${"%+.2f".format(Locale.US, row.entry.netPnlUsd)} ${row.currency}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (row.isDuplicate) AmberOnContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${SessionCalendar.formatCotFromUtcIso(row.entry.timestampUtc)} · clave=${row.dedupeKey}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (preview.rows.size > 8) {
                                Text(
                                    text = "... y ${preview.rows.size - 8} filas adicionales en vista previa.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    val toInsert = preview.rows.filter { !it.isDuplicate }
                                    toInsert.forEach { onAddEntry(it.entry) }
                                    csvImportFeedback = "Importados ${toInsert.size} registros nuevos (${preview.duplicateCount} duplicados omitidos)."
                                    csvPreview = null
                                },
                                enabled = preview.validCount > 0,
                                modifier = Modifier.testTag("btn_confirm_csv_import")
                            ) {
                                Text("Confirmar e importar válidos (${preview.validCount})")
                            }
                        }

                        csvImportFeedback?.let { feedback ->
                            Text(
                                text = feedback,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }

            if (showForm) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(JournalAccountType.entries) { acct ->
                            FilterChip(
                                selected = formAccount == acct,
                                onClick = { formAccount = acct },
                                label = { Text(acct.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = formSymbol,
                        onValueChange = { formSymbol = it },
                        label = { Text("Instrumento (busca en base abierta o escribe cualquiera)") },
                        placeholder = { Text("Ej: BTC/USD, NVDA, Oro, Ecopetrol, EUR/USD...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_journal_open_symbol")
                    )
                    if (formAccount != JournalAccountType.DEPOSITO && formAccount != JournalAccountType.RETIRO) {
                        val openAssets = remember { InvestmentPortfolioEngine.allOpenCatalogAssets() }
                        val suggestedAssets = remember(openAssets, formSymbol) {
                            val q = formSymbol.trim()
                            if (q.isEmpty()) openAssets.take(12)
                            else openAssets.filter {
                                it.ticker.contains(q, ignoreCase = true) || it.name.contains(q, ignoreCase = true)
                            }.take(12)
                        }
                        if (suggestedAssets.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(suggestedAssets, key = { "j_${it.ticker}" }) { asset ->
                                    FilterChip(
                                        selected = formSymbol.equals(asset.ticker, ignoreCase = true),
                                        onClick = { formSymbol = asset.ticker },
                                        label = { Text(asset.ticker, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                    if (formAccount != JournalAccountType.DEPOSITO && formAccount != JournalAccountType.RETIRO) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("LONG", "SHORT").forEach { dir ->
                                FilterChip(
                                    selected = formDirection == dir,
                                    onClick = { formDirection = dir },
                                    label = { Text(dir) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = formStrategy,
                            onValueChange = { formStrategy = it },
                            label = { Text("Estrategia / etiqueta") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = formGross,
                            onValueChange = { formGross = it },
                            label = { Text(if (formAccount == JournalAccountType.DEPOSITO || formAccount == JournalAccountType.RETIRO) "Monto USD" else "Resultado bruto USD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = formFees,
                            onValueChange = { formFees = it },
                            label = { Text("Costos USD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (formAccount != JournalAccountType.DEPOSITO && formAccount != JournalAccountType.RETIRO) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = formRadarAdvised, onCheckedChange = { formRadarAdvised = it })
                            Text("Radar avisó", style = MaterialTheme.typography.bodySmall)
                            Checkbox(checked = formPriceHit, onCheckedChange = { formPriceHit = it })
                            Text("Precio cumplió", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = formRiskOk, onCheckedChange = { formRiskOk = it })
                            Text("Cumplió reglas de riesgo", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(
                        value = formNotes,
                        onValueChange = { formNotes = it },
                        label = { Text("Notas / extracto de $brokerName") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val gross = formGross.replace(",", ".").toDoubleOrNull() ?: return@Button
                            val fees = formFees.replace(",", ".").toDoubleOrNull() ?: 0.0
                            val isCash = formAccount == JournalAccountType.DEPOSITO || formAccount == JournalAccountType.RETIRO
                            val signedGross = if (formAccount == JournalAccountType.RETIRO) -kotlin.math.abs(gross) else gross
                            val entry = JournalEntryEntity(
                                accountType = formAccount.name,
                                symbol = formSymbol.trim().uppercase().ifBlank { if (isCash) "USD" else "SIN_SIMBOLO" },
                                direction = if (isCash) "CASHFLOW" else formDirection,
                                strategyTag = if (isCash) formAccount.label else formStrategy.trim().ifBlank { "Manual" },
                                sessionTag = SessionCalendar.formatCotDisplay(System.currentTimeMillis()),
                                entryPrice = null,
                                exitPrice = null,
                                grossPnlUsd = signedGross,
                                feesUsd = fees,
                                netPnlUsd = if (isCash) signedGross else signedGross - fees,
                                radarAdvised = !isCash && formRadarAdvised,
                                priceHitTarget = !isCash && formPriceHit,
                                riskRespected = isCash || formRiskOk,
                                notes = formNotes.trim(),
                                timestampUtc = SessionCalendar.formatUtcIso(System.currentTimeMillis())
                            )
                            onAddEntry(entry)
                            formSymbol = ""; formGross = ""; formFees = "0"; formNotes = ""; showForm = false
                        },
                        enabled = formGross.replace(",", ".").toDoubleOrNull() != null,
                        modifier = Modifier.testTag("btn_save_journal_entry")
                    ) {
                        Text("Guardar en SQLite local")
                    }
                }
            }

            if (entries.isNotEmpty()) {
                entries.take(10).forEach { e ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${e.symbol} · ${e.accountType} · ${e.direction}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Neto ${"%+.2f".format(Locale.US, e.netPnlUsd)} USD (costos ${"%.2f".format(Locale.US, e.feesUsd)}) · ${e.strategyTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (e.netPnlUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                                )
                                if (e.notes.isNotBlank()) {
                                    Text(
                                        text = e.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteEntry(e.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Eliminar registro")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniKpi(label: String, value: String, positive: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = if (positive) EmeraldPrimary else CrimsonBlocked
            )
        }
    }
}

private data class JournalAssetRow(
    val symbol: String,
    val count: Int,
    val wins: Int,
    val losses: Int,
    val netUsd: Double
)

@Composable
private fun EquityCurveChart(points: List<Double>) {
    val lineColor = if (points.last() >= 0.0) EmeraldPrimary else CrimsonBlocked
    val zeroColor = MaterialTheme.colorScheme.outline
    val minV = minOf(0.0, points.minOrNull() ?: 0.0)
    val maxV = maxOf(0.0, points.maxOrNull() ?: 0.0)
    val span = (maxV - minV).takeIf { it > 0.0 } ?: 1.0

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Curva de capital acumulado (USD)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val last = points.last()
                val sign = if (last >= 0.0) "+" else "-"
                Text(
                    text = "$sign$${"%.2f".format(Locale.US, kotlin.math.abs(last))}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = lineColor
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .padding(vertical = 4.dp)
            ) {
                val padY = 8f
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                fun yFor(v: Double): Float = padY + ((maxV - v) / span).toFloat() * usableH
                val zeroY = yFor(0.0)

                drawLine(
                    color = zeroColor.copy(alpha = 0.7f),
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )
                val linePath = Path()
                val fillPath = Path()
                val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
                points.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = yFor(v)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, zeroY)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo((points.size - 1) * stepX, zeroY)
                fillPath.close()
                drawPath(fillPath, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent)))
                drawPath(linePath, lineColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                points.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = yFor(v)
                    val dotC = if (idx == 0 || v >= points[idx - 1]) EmeraldPrimary else CrimsonBlocked
                    drawCircle(dotC, radius = 3.8f, center = Offset(x, y))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mín: ${"%+.1f".format(Locale.US, minV)} USD", style = MaterialTheme.typography.labelSmall, color = CrimsonBlocked)
                Text("Máx: ${"%+.1f".format(Locale.US, maxV)} USD", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
            }
        }
    }
}
