package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FinancialControlSnapshot
import com.example.data.HoldingAssetKind
import com.example.data.ImportedBrokerReportSummary
import com.example.data.SavedInvestmentPlan
import com.example.data.SavedPlanMode
import com.example.data.TradeEntryRecord
import com.example.data.TradeExecutionMode
import com.example.data.network.FinanceDocumentAiParser
import com.example.ui.ExecutiveFinanceAnalytics
import com.example.ui.ExecutiveReportPdfExporter
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.LocalMochilaTokens
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private enum class ExecutiveReportScope(val label: String) {
    REAL("Cuenta Real"),
    VIRTUAL("Simulación (Virtual)"),
    AMBAS("Combinado")
}

/**
 * Unified Tab 3 ("Informes Gerenciales"):
 * - Separates Real vs Simulated executive metrics (Net P&L, Win Rate %, Best/Worst/Most Assertive Assets)
 * - Interactive Smooth Equity Curve + Per-Asset Profitability & Assertiveness Ranking Bars
 * - Attach Broker Statement (PDF / CSV / Photo) analyzed by Gemini AI (zero runtime storage permissions)
 * - Export & Download native Executive PDF report ("Informe_Gerencial_Scalping_Mochila.pdf")
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExecutiveReportsTabSection(
    snapshot: FinancialControlSnapshot,
    savedPlans: List<SavedInvestmentPlan>,
    brokerName: String,
    isEffectivePro: Boolean,
    livePriceLookup: (String) -> Double?,
    onAddImportedReport: (ImportedBrokerReportSummary) -> Unit,
    onDeleteImportedReport: (String) -> Unit,
    onImportRealTrades: (List<TradeEntryRecord>) -> Unit,
    onOpenPlanSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val parser = remember(context) { FinanceDocumentAiParser(context) }

    var reportScope by remember { mutableStateOf(ExecutiveReportScope.REAL) }
    var analyzingReport by remember { mutableStateOf(false) }
    var aiStatusNote by remember { mutableStateOf<String?>(null) }
    var pendingExtractedTrades by remember { mutableStateOf<List<TradeEntryRecord>>(emptyList()) }

    val realTrades = remember(snapshot.trades) { snapshot.trades.filter { it.mode == TradeExecutionMode.REAL } }
    val virtualTrades = remember(snapshot.trades) { snapshot.trades.filter { it.mode == TradeExecutionMode.VIRTUAL } }
    val scopedTrades = remember(snapshot.trades, reportScope) {
        when (reportScope) {
            ExecutiveReportScope.REAL -> realTrades
            ExecutiveReportScope.VIRTUAL -> virtualTrades
            ExecutiveReportScope.AMBAS -> snapshot.trades
        }
    }

    val realMetrics = remember(realTrades) {
        ExecutiveFinanceAnalytics.computeMetrics(realTrades, "Cuenta Real", livePriceLookup)
    }
    val virtualMetrics = remember(virtualTrades) {
        ExecutiveFinanceAnalytics.computeMetrics(virtualTrades, "Simulación", livePriceLookup)
    }
    val activeMetrics = remember(scopedTrades, reportScope) {
        ExecutiveFinanceAnalytics.computeMetrics(scopedTrades, reportScope.label, livePriceLookup)
    }

    val realPlansVal = savedPlans.filter { it.mode == SavedPlanMode.REAL }.sumOf { it.capitalUsd }
    val holdingsVal = snapshot.holdings.sumOf { it.currentValueUsd(livePriceLookup(it.symbol)) }
    val consolidatedRefUsd = snapshot.config.accountCashUsd + realPlansVal + holdingsVal + realMetrics.netPnlUsd
    val adjustedEquityUsd = consolidatedRefUsd * (1.0 + snapshot.config.brokerAdjustmentPct / 100.0)

    fun processBrokerAttachment(uri: android.net.Uri, mimeType: String, label: String) {
        if (!isEffectivePro) {
            onOpenPlanSettings()
            return
        }
        analyzingReport = true
        aiStatusNote = "Analizando extracto de $brokerName con Gemini..."
        scope.launch {
            runCatching { parser.analyzeBrokerReportAttachment(uri, mimeType, label) }
                .onSuccess { res ->
                    analyzingReport = false
                    onAddImportedReport(res.summary)
                    pendingExtractedTrades = res.extractedRealTrades
                    aiStatusNote = "Informe gerencial generado (${res.summary.totalTradesCount} operaciones analizadas)."
                }
                .onFailure { e ->
                    analyzingReport = false
                    aiStatusNote = e.localizedMessage ?: "No se pudo analizar el archivo adjunto."
                }
        }
    }

    val pdfDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            processBrokerAttachment(uri, mime, "PDF / Extracto $brokerName")
        }
    }

    val reportPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            processBrokerAttachment(uri, mime, "Captura $brokerName")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. EXECUTIVE HEADER & DOWNLOADABLE PDF + ATTACH BROKER REPORT CONTROLS
        val tokens = LocalMochilaTokens.current
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("card_executive_reports_header"),
            color = tokens.heroBannerBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, tokens.headerDivider)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "INFORME GERENCIAL · REAL VS SIMULACIÓN",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                )
                Text(
                    text = "Evalúa rentabilidad neta, activos más asertivos, mayores pérdidas, descarga tu PDF gerencial o adjunta un informe de $brokerName (PDF o foto) para análisis con IA.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.heroBannerContent.copy(alpha = 0.88f)
                )
                Button(
                    onClick = {
                        val ok = ExecutiveReportPdfExporter.generateAndShare(
                            context = context,
                            brokerName = brokerName,
                            snapshot = snapshot,
                            savedPlans = savedPlans,
                            realMetrics = realMetrics,
                            virtualMetrics = virtualMetrics,
                            consolidatedEquityUsd = consolidatedRefUsd,
                            adjustedEquityUsd = adjustedEquityUsd,
                            latestImportedReport = snapshot.importedReports.firstOrNull()
                        )
                        if (!ok) {
                            Toast.makeText(context, "No se pudo generar el PDF gerencial.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_export_executive_pdf")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generar y descargar Informe Gerencial PDF", fontWeight = FontWeight.Bold)
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isEffectivePro) {
                                pdfDocLauncher.launch(arrayOf("application/pdf", "text/csv", "text/plain"))
                            } else {
                                onOpenPlanSettings()
                            }
                        },
                        enabled = !analyzingReport,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_attach_broker_pdf")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEffectivePro) "Adjuntar PDF bróker (IA)" else "Adjuntar PDF (Pro)", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = {
                            if (isEffectivePro) {
                                reportPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                onOpenPlanSettings()
                            }
                        },
                        enabled = !analyzingReport,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_attach_broker_photo")
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEffectivePro) "Adjuntar foto informe (IA)" else "Adjuntar foto (Pro)", color = Color.White)
                    }
                }

                if (analyzingReport) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.tertiaryContainer, strokeWidth = 2.dp)
                        Text("Procesando informe con Gemini AI...", style = MaterialTheme.typography.labelMedium, color = tokens.heroBannerContent)
                    }
                }
                aiStatusNote?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiaryContainer)
                }
                if (pendingExtractedTrades.isNotEmpty()) {
                    Button(
                        onClick = {
                            onImportRealTrades(pendingExtractedTrades)
                            aiStatusNote = "Se importaron ${pendingExtractedTrades.size} operaciones reales a «Entradas creadas (Real)»."
                            pendingExtractedTrades = emptyList()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_import_extracted_real_trades")
                    ) {
                        Text("Importar ${pendingExtractedTrades.size} entradas detectadas a Cuenta Real")
                    }
                }
            }
        }

        // 2. SCOPE FILTER: REAL VS SIMULACIÓN VS COMBINADO
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExecutiveReportScope.entries.forEach { s ->
                FilterChip(
                    selected = reportScope == s,
                    onClick = { reportScope = s },
                    label = { Text(s.label, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("report_scope_${s.name.lowercase()}")
                )
            }
        }

        // 3. EXECUTIVE KPI SUMMARY CARD
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Resumen Gerencial · ${activeMetrics.modeLabel}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SemanticPill(
                        text = "Neto: ${"%+.2f".format(Locale.US, activeMetrics.netPnlUsd)} USD",
                        containerColor = if (activeMetrics.netPnlUsd >= 0.0) EmeraldContainer else CrimsonContainer,
                        contentColor = if (activeMetrics.netPnlUsd >= 0.0) EmeraldOnContainer else CrimsonOnContainer
                    )
                    SemanticPill(
                        text = "Asertividad: ${"%.1f".format(Locale.US, activeMetrics.assertivenessPct)}%",
                        containerColor = CyanContainer,
                        contentColor = CyanOnContainer
                    )
                    SemanticPill(
                        text = "Operaciones: ${activeMetrics.totalTrades} (${activeMetrics.wins}✓ / ${activeMetrics.losses}✗)",
                        containerColor = AmberContainer,
                        contentColor = AmberOnContainer
                    )
                    SemanticPill(
                        text = "Factor: ${"%.2f".format(Locale.US, activeMetrics.profitFactor)}",
                        containerColor = EmeraldContainer.copy(alpha = 0.6f),
                        contentColor = EmeraldOnContainer
                    )
                }

                HorizontalDivider()

                Text(
                    text = "• Más rentable: ${activeMetrics.topProfitable?.let { "${it.symbol} (${"%+.2f".format(Locale.US, it.netPnlUsd)} USD)" } ?: "Sin datos aún"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = EmeraldOnContainer
                )
                Text(
                    text = "• Mayor pérdida: ${activeMetrics.worstLoss?.let { "${it.symbol} (${"%+.2f".format(Locale.US, it.netPnlUsd)} USD)" } ?: "Sin pérdidas registradas"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = CrimsonOnContainer
                )
                Text(
                    text = "• Más asertivo: ${activeMetrics.mostAssertive?.let { "${it.symbol} (${"%.0f".format(Locale.US, it.assertivenessPct)}% en ${it.totalTrades} op.)" } ?: "Sin datos aún"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = CyanOnContainer
                )
            }
        }

        // 4. INTERACTIVE CUMULATIVE EQUITY CURVE (REAL VS SIMULATED)
        if (scopedTrades.size >= 2) {
            val sorted = scopedTrades.sortedBy { it.createdAtMs }
            var running = 0.0
            val equityPoints = sorted.map { t ->
                running += t.computeNetPnlUsd(livePriceLookup(t.symbol))
                running
            }
            val labels = sorted.mapIndexed { i, t -> "#${i + 1} ${t.symbol}" }
            InteractiveSmoothCurveChart(
                xLabels = labels,
                seriesList = listOf(
                    SmoothCurveSeries(
                        name = "Utilidad acumulada (${reportScope.label})",
                        values = equityPoints,
                        color = if ((equityPoints.lastOrNull() ?: 0.0) >= 0.0) EmeraldPrimary else CrimsonBlocked,
                        fillGradient = true
                    )
                ),
                yAxisTitle = "USD acumulados",
                xAxisTitle = "Secuencia de operaciones (${reportScope.label})",
                explanation = "Muestra la evolución acumulada de tu ganancia o pérdida neta en ${reportScope.label} operación tras operación, permitiendo detectar rachas positivas o retrocesos.",
                chartHeightDp = 195
            )
        }

        // 5. PER-INSTRUMENT EFFICIENCY & PROFITABILITY BARS
        if (activeMetrics.perAssetRanking.isNotEmpty()) {
            val maxAbs = activeMetrics.perAssetRanking.maxOf { abs(it.netPnlUsd) }.coerceAtLeast(1.0)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Ranking de eficiencia por instrumento",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Compara utilidad neta y % de asertividad de cada instrumento para concentrarte en los que mejor te rinden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    activeMetrics.perAssetRanking.forEach { stat ->
                        val frac = (abs(stat.netPnlUsd) / maxAbs).toFloat().coerceIn(0.08f, 1f)
                        val barColor = if (stat.netPnlUsd >= 0.0) EmeraldPrimary else CrimsonBlocked
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${stat.symbol} (${stat.totalTrades} op. · ${"%.0f".format(Locale.US, stat.assertivenessPct)}% asert.)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${"%+.2f".format(Locale.US, stat.netPnlUsd)} USD",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = barColor
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. AI-ANALYZED ATTACHED BROKER REPORTS
        if (snapshot.importedReports.isNotEmpty()) {
            Text(
                text = "Informes de bróker analizados con IA (${snapshot.importedReports.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
            )
            snapshot.importedReports.forEach { rep ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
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
                            Text(
                                text = rep.sourceLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteImportedReport(rep.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar informe", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Text(rep.executiveSummary, style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SemanticPill("Neto: ${"%+.2f".format(Locale.US, rep.reportedNetPnlUsd)} USD", if (rep.reportedNetPnlUsd >= 0.0) EmeraldContainer else CrimsonContainer, if (rep.reportedNetPnlUsd >= 0.0) EmeraldOnContainer else CrimsonOnContainer)
                            SemanticPill("Asertividad: ${"%.1f".format(Locale.US, rep.reportedWinRatePct)}%", CyanContainer, CyanOnContainer)
                            SemanticPill("Top: ${rep.topProfitableAsset}", EmeraldContainer.copy(alpha = 0.65f), EmeraldOnContainer)
                            SemanticPill("Mayor pérdida: ${rep.worstLossAsset}", CrimsonContainer.copy(alpha = 0.65f), CrimsonOnContainer)
                        }
                        rep.keyFindings.forEach { f ->
                            Text("• $f", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        rep.recommendations.forEach { r ->
                            Text("→ $r", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
