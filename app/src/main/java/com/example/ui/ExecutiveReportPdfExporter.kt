package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.FinancialControlSnapshot
import com.example.data.ImportedBrokerReportSummary
import com.example.data.SavedInvestmentPlan
import com.example.data.SavedPlanMode
import com.example.data.TradeEntryRecord
import com.example.data.TradeExecutionMode
import com.example.domain.SessionCalendar
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class AssetPerformanceStat(
    val symbol: String,
    val totalTrades: Int,
    val wins: Int,
    val losses: Int,
    val netPnlUsd: Double
) {
    val assertivenessPct: Double
        get() = if (totalTrades > 0) (wins.toDouble() / totalTrades.toDouble()) * 100.0 else 0.0
}

data class ExecutiveFinanceMetrics(
    val modeLabel: String,
    val totalTrades: Int,
    val wins: Int,
    val losses: Int,
    val netPnlUsd: Double,
    val assertivenessPct: Double,
    val profitFactor: Double,
    val topProfitable: AssetPerformanceStat?,
    val worstLoss: AssetPerformanceStat?,
    val mostAssertive: AssetPerformanceStat?,
    val perAssetRanking: List<AssetPerformanceStat>
)

object ExecutiveFinanceAnalytics {

    fun computeMetrics(
        trades: List<TradeEntryRecord>,
        modeLabel: String,
        livePriceLookup: (String) -> Double?
    ): ExecutiveFinanceMetrics {
        if (trades.isEmpty()) {
            return ExecutiveFinanceMetrics(
                modeLabel = modeLabel,
                totalTrades = 0,
                wins = 0,
                losses = 0,
                netPnlUsd = 0.0,
                assertivenessPct = 0.0,
                profitFactor = 0.0,
                topProfitable = null,
                worstLoss = null,
                mostAssertive = null,
                perAssetRanking = emptyList()
            )
        }
        val pnls = trades.map { it to it.computeNetPnlUsd(livePriceLookup(it.symbol)) }
        val wins = pnls.count { it.second > 0.0 }
        val losses = pnls.count { it.second < 0.0 }
        val grossProfit = pnls.filter { it.second > 0.0 }.sumOf { it.second }
        val grossLossAbs = pnls.filter { it.second < 0.0 }.sumOf { -it.second }
        val netPnl = pnls.sumOf { it.second }
        val pf = if (grossLossAbs > 0.001) grossProfit / grossLossAbs else if (grossProfit > 0.0) 9.9 else 0.0

        val byAsset = pnls.groupBy { it.first.symbol.uppercase(Locale.US) }
            .map { (sym, rows) ->
                AssetPerformanceStat(
                    symbol = sym,
                    totalTrades = rows.size,
                    wins = rows.count { it.second > 0.0 },
                    losses = rows.count { it.second < 0.0 },
                    netPnlUsd = rows.sumOf { it.second }
                )
            }
            .sortedByDescending { it.netPnlUsd }

        val topProfitable = byAsset.firstOrNull { it.netPnlUsd > 0.0 } ?: byAsset.firstOrNull()
        val worstLoss = byAsset.minByOrNull { it.netPnlUsd }?.takeIf { it.netPnlUsd < 0.0 }
        val mostAssertive = byAsset.sortedWith(
            compareByDescending<AssetPerformanceStat> { it.assertivenessPct }.thenByDescending { it.totalTrades }
        ).firstOrNull()

        return ExecutiveFinanceMetrics(
            modeLabel = modeLabel,
            totalTrades = trades.size,
            wins = wins,
            losses = losses,
            netPnlUsd = netPnl,
            assertivenessPct = (wins.toDouble() / trades.size.toDouble()) * 100.0,
            profitFactor = pf,
            topProfitable = topProfitable,
            worstLoss = worstLoss,
            mostAssertive = mostAssertive,
            perAssetRanking = byAsset
        )
    }
}

/**
 * Generates a clean executive PDF report ("Informe_Gerencial_Scalping_Mochila.pdf")
 * separating Real vs Simulated performance, Account/Plans/Stocks/Crypto balance with Broker % adjustment,
 * and AI executive insights using zero-permission Android PdfDocument + FileProvider.
 */
object ExecutiveReportPdfExporter {

    fun generateAndShare(
        context: Context,
        brokerName: String,
        snapshot: FinancialControlSnapshot,
        savedPlans: List<SavedInvestmentPlan>,
        realMetrics: ExecutiveFinanceMetrics,
        virtualMetrics: ExecutiveFinanceMetrics,
        consolidatedEquityUsd: Double,
        adjustedEquityUsd: Double,
        latestImportedReport: ImportedBrokerReportSummary?
    ): Boolean {
        return try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            val headerBg = Paint().apply { color = Color.parseColor("#0B1628") }
            c.drawRect(0f, 0f, 595f, 92f, headerBg)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E5B84B")
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B1628")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#263A4D")
                textSize = 10.5f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 9.5f
            }

            val dateCot = SessionCalendar.formatCotDisplay(System.currentTimeMillis())
            c.drawText("SCALPING MOCHILA · INFORME GERENCIAL FINANCIERO", 32f, 38f, titlePaint)
            c.drawText("Generado: $dateCot · Bróker: $brokerName", 32f, 60f, subPaint)
            c.drawText("Control unificado: Planes de Inversión · Entradas Real/Simulación · Acciones y Cripto", 32f, 78f, Paint(subPaint).apply { color = Color.LTGRAY; textSize = 9.5f })

            var y = 118f
            c.drawText("1. BALANCE PATRIMONIAL Y AJUSTE DE BRÓKER", 32f, y, sectionPaint)
            y += 18f
            val realPlansCount = savedPlans.count { it.mode == SavedPlanMode.REAL }
            val adjPct = snapshot.config.brokerAdjustmentPct
            c.drawText("• Efectivo en cuenta: $${"%.2f".format(Locale.US, snapshot.config.accountCashUsd)} USD  |  Planes Reales: $realPlansCount  |  Posiciones Acciones/Cripto: ${snapshot.holdings.size}", 36f, y, bodyPaint)
            y += 16f
            c.drawText("• Valor estimado de referencia: $${"%.2f".format(Locale.US, consolidatedEquityUsd)} USD", 36f, y, bodyPaint)
            y += 16f
            c.drawText("• Ajuste por desfase de bróker (${"%+.2f".format(Locale.US, adjPct)}%): $${"%.2f".format(Locale.US, adjustedEquityUsd)} USD (Valor ajustado)", 36f, y, Paint(bodyPaint).apply { typeface = Typeface.DEFAULT_BOLD })
            y += 26f

            fun drawMetricsSection(heading: String, m: ExecutiveFinanceMetrics) {
                c.drawText(heading, 32f, y, sectionPaint)
                y += 18f
                if (m.totalTrades == 0) {
                    c.drawText("• Sin operaciones registradas todavía en esta modalidad.", 36f, y, mutedPaint)
                    y += 20f
                    return
                }
                c.drawText(
                    "• Operaciones: ${m.totalTrades} (${m.wins} ganadas / ${m.losses} perdidas) · Asertividad: ${"%.1f".format(Locale.US, m.assertivenessPct)}% · Factor: ${"%.2f".format(Locale.US, m.profitFactor)}",
                    36f,
                    y,
                    bodyPaint
                )
                y += 16f
                c.drawText(
                    "• Ganancia / Pérdida Neta: ${"%+.2f".format(Locale.US, m.netPnlUsd)} USD",
                    36f,
                    y,
                    Paint(bodyPaint).apply {
                        typeface = Typeface.DEFAULT_BOLD
                        color = if (m.netPnlUsd >= 0.0) Color.parseColor("#0F8A5F") else Color.parseColor("#B91C1C")
                    }
                )
                y += 16f
                val bestTxt = m.topProfitable?.let { "${it.symbol} (${"%+.2f".format(Locale.US, it.netPnlUsd)} USD)" } ?: "N/A"
                val worstTxt = m.worstLoss?.let { "${it.symbol} (${"%+.2f".format(Locale.US, it.netPnlUsd)} USD)" } ?: "Sin pérdidas"
                val assertTxt = m.mostAssertive?.let { "${it.symbol} (${"%.0f".format(Locale.US, it.assertivenessPct)}% en ${it.totalTrades} op.)" } ?: "N/A"
                c.drawText("• Más rentable: $bestTxt  |  Mayor pérdida: $worstTxt", 36f, y, bodyPaint)
                y += 16f
                c.drawText("• Más asertivo: $assertTxt", 36f, y, bodyPaint)
                y += 18f
                m.perAssetRanking.take(5).forEach { row ->
                    c.drawText(
                        "   - ${row.symbol}: ${row.totalTrades} op. · ${"%.0f".format(Locale.US, row.assertivenessPct)}% asert. · Neto ${"%+.2f".format(Locale.US, row.netPnlUsd)} USD",
                        40f,
                        y,
                        mutedPaint
                    )
                    y += 14f
                }
                y += 10f
            }

            drawMetricsSection("2. DESEMPEÑO EN CUENTA REAL", realMetrics)
            drawMetricsSection("3. DESEMPEÑO EN SIMULACIÓN (VIRTUAL)", virtualMetrics)

            if (latestImportedReport != null && y < 740f) {
                c.drawText("4. ANÁLISIS GERENCIAL IA DE EXTRACTO ADJUNTO (${latestImportedReport.sourceLabel})", 32f, y, sectionPaint)
                y += 18f
                y = drawWrapped(c, latestImportedReport.executiveSummary, 36f, y, 520f, 14f, bodyPaint)
                y += 6f
                c.drawText(
                    "• Reporte Bróker: Neto ${"%+.2f".format(Locale.US, latestImportedReport.reportedNetPnlUsd)} USD · Asertividad ${"%.1f".format(Locale.US, latestImportedReport.reportedWinRatePct)}% · Top: ${latestImportedReport.topProfitableAsset}",
                    36f,
                    y,
                    bodyPaint
                )
                y += 16f
                latestImportedReport.recommendations.take(3).forEach { rec ->
                    if (y < 790f) {
                        y = drawWrapped(c, "• Recomendación: $rec", 36f, y, 520f, 13f, mutedPaint)
                    }
                }
            }

            c.drawText(
                "Documento informativo personal generado por Scalping Mochila. No constituye asesoría financiera.",
                32f,
                822f,
                mutedPaint
            )

            doc.finishPage(page)

            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val pdfFile = File(dir, "Informe_Gerencial_Scalping_Mochila.pdf")
            FileOutputStream(pdfFile).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Informe Gerencial - Scalping Mochila ($dateCot)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Descargar o compartir Informe Gerencial PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun drawWrapped(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        var y = startY
        val words = text.split(" ")
        val line = StringBuilder()
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line.clear()
                line.append(candidate)
            } else {
                if (line.isNotEmpty()) {
                    canvas.drawText(line.toString(), x, y, paint)
                    y += lineHeight
                }
                line.clear()
                line.append(word)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), x, y, paint)
            y += lineHeight
        }
        return y
    }
}
