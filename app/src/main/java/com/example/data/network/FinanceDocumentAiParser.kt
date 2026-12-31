package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.ImportedBrokerReportSummary
import com.example.data.TradeEntryRecord
import com.example.data.TradeExecutionMode
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private const val TAG = "FinanceDocAiParser"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // < 20MB limit

data class ParsedTradeTicketDraft(
    val symbol: String,
    val direction: String,
    val volumeLots: Double,
    val entryPrice: Double,
    val closePrice: Double?,
    val spreadPts: Double,
    val commissionSwapUsd: Double,
    val leverage: Double,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val realizedPnlUsd: Double?,
    val notes: String
)

data class ParsedRealPlanAsset(
    val symbol: String,
    val amountUsd: Double,
    val weightPct: Int,
    val avgPrice: Double
)

data class ParsedRealPlanDraft(
    val planName: String,
    val totalCapitalUsd: Double,
    val brokerName: String,
    val assets: List<ParsedRealPlanAsset>,
    val summaryNote: String
)

data class ParsedBrokerStatementResult(
    val summary: ImportedBrokerReportSummary,
    val extractedRealTrades: List<TradeEntryRecord>
)

/**
 * Multimodal Gemini AI parser (Firebase AI Logic + App Check) for:
 * 1) Trade ticket screenshots (XTB, MT4/MT5, Binance, etc.) -> auto-fills Trade Simulator form.
 * 2) Real investment plan screenshots/PDFs -> auto-fills "Adicionar Plan Real Existente".
 * 3) Broker account statements (PDF / CSV / photo) -> generates Executive Managerial Report + imports trades.
 *
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL).
 */
class FinanceDocumentAiParser(private val appContext: Context) {

    private val transientStatusRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientStatusRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientPhrases = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private fun ensureFirebaseReady() {
        val ready = FirebaseApp.getApps(appContext).isNotEmpty() ||
            runCatching { FirebaseApp.initializeApp(appContext) != null }.getOrDefault(false)
        if (!ready) {
            throw IllegalStateException("Firebase AI no está inicializado en esta compilación. Verifica tu conexión o configuración.")
        }
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || nonTransientStatusRegex.containsMatchIn(msg)) return false
            return transientStatusRegex.containsMatchIn(msg) || transientPhrases.any { it in msg }
        }
        return false
    }

    private fun createStructuredModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private suspend fun runStructuredJsonWithFailover(
        schema: Schema,
        promptContent: Content
    ): String {
        ensureFirebaseReady()
        val primary = createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, schema)
        val fallback = createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, schema)

        suspend fun streamFrom(model: GenerativeModel): String {
            val sb = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            return sb.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamFrom(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { streamFrom(fallback) }
    }

    private fun loadScaledBitmap(uri: Uri): Bitmap {
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("No se pudo leer la imagen seleccionada.")
        if (bytes.size > MAX_INLINE_BYTES) {
            throw IllegalArgumentException("La imagen supera el límite de 18 MB.")
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val maxSide = maxOf(opts.outWidth, opts.outHeight)
        val sample = if (maxSide > 1600) (maxSide / 1600).coerceAtLeast(1) else 1
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: throw IllegalArgumentException("Formato de imagen no válido.")
    }

    private fun readAttachmentBytes(uri: Uri): ByteArray {
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("No se pudo leer el archivo adjunto.")
        if (bytes.size > MAX_INLINE_BYTES) {
            throw IllegalArgumentException("El archivo supera el límite de 18 MB.")
        }
        return bytes
    }

    private fun buildMediaPrompt(uri: Uri, mimeType: String, instructionText: String): Content {
        val cleanMime = mimeType.lowercase().ifBlank { "image/jpeg" }
        return if (cleanMime.startsWith("image/")) {
            val bmp = loadScaledBitmap(uri)
            content {
                image(bmp)
                text(instructionText)
            }
        } else if (cleanMime.contains("pdf")) {
            val pdfBytes = readAttachmentBytes(uri)
            content {
                inlineData(pdfBytes, "application/pdf")
                text(instructionText)
            }
        } else {
            val rawText = readAttachmentBytes(uri).toString(Charsets.UTF_8).take(40_000)
            content {
                text("$instructionText\n\nCONTENIDO DEL ARCHIVO ADJUNTO:\n$rawText")
            }
        }
    }

    // -------------------------------------------------------------------------
    // 1. Parse Trade Ticket Photo -> Auto-fill Entry Simulator Form
    // -------------------------------------------------------------------------
    suspend fun parseTradeEntryAttachment(uri: Uri, mimeType: String): ParsedTradeTicketDraft = withContext(Dispatchers.IO) {
        val schema = Schema.obj(
            properties = mapOf(
                "symbol" to Schema.string(description = "Ticker o símbolo del instrumento (ej. BTC/USD, EUR/USD, US100, NVDA, XAU/USD)"),
                "direction" to Schema.enumeration(listOf("ALZA", "BAJA"), description = "ALZA si es Compra/Buy/Long, BAJA si es Venta/Sell/Short"),
                "volumeLots" to Schema.double(description = "Volumen o cantidad de lotes/acciones"),
                "entryPrice" to Schema.double(description = "Precio de apertura o entrada"),
                "closePrice" to Schema.double(description = "Precio de cierre o actual si aparece", nullable = true),
                "spreadPts" to Schema.double(description = "Spread en puntos o diferencia si aparece, 0 si no aparece"),
                "commissionSwapUsd" to Schema.double(description = "Comisión o swap en USD (valor positivo), 0 si no aparece"),
                "leverage" to Schema.double(description = "Apalancamiento numérico (ej. 10, 20, 100), 10 si no aparece"),
                "stopLoss" to Schema.double(description = "Nivel de Stop Loss si aparece", nullable = true),
                "takeProfit" to Schema.double(description = "Nivel de Take Profit si aparece", nullable = true),
                "realizedPnlUsd" to Schema.double(description = "Utilidad o pérdida neta en USD si aparece (negativa si pérdida)", nullable = true),
                "notes" to Schema.string(description = "Resumen corto en español de los datos extraídos")
            ),
            optionalProperties = listOf("closePrice", "stopLoss", "takeProfit", "realizedPnlUsd")
        )
        val prompt = buildMediaPrompt(
            uri = uri,
            mimeType = mimeType,
            instructionText = "Eres un extractor financiero exacto para tickets de bróker (XTB, MT4, MT5, Binance, Interactive Brokers). " +
                "Lee la captura o documento adjunto y extrae los datos de la operación para llenar un simulador de entrada. " +
                "Normaliza el símbolo (ej. EURUSD -> EUR/USD, GOLD -> XAU/USD, BITCOIN -> BTC/USD, US100 -> QQQ o US100). " +
                "Responde únicamente en JSON válido según el esquema."
        )
        val rawJson = runStructuredJsonWithFailover(schema, prompt)
        val o = JSONObject(rawJson)
        ParsedTradeTicketDraft(
            symbol = o.optString("symbol", "EUR/USD").trim().uppercase(),
            direction = if (o.optString("direction", "ALZA").equals("BAJA", ignoreCase = true)) "BAJA" else "ALZA",
            volumeLots = o.optDouble("volumeLots", 0.1).takeIf { it > 0.0 } ?: 0.1,
            entryPrice = o.optDouble("entryPrice", 0.0).coerceAtLeast(0.0),
            closePrice = if (o.has("closePrice") && !o.isNull("closePrice")) o.optDouble("closePrice").takeIf { it > 0.0 } else null,
            spreadPts = o.optDouble("spreadPts", 0.0).coerceAtLeast(0.0),
            commissionSwapUsd = o.optDouble("commissionSwapUsd", 0.0),
            leverage = o.optDouble("leverage", 10.0).coerceAtLeast(1.0),
            stopLoss = if (o.has("stopLoss") && !o.isNull("stopLoss")) o.optDouble("stopLoss").takeIf { it > 0.0 } else null,
            takeProfit = if (o.has("takeProfit") && !o.isNull("takeProfit")) o.optDouble("takeProfit").takeIf { it > 0.0 } else null,
            realizedPnlUsd = if (o.has("realizedPnlUsd") && !o.isNull("realizedPnlUsd")) o.optDouble("realizedPnlUsd") else null,
            notes = o.optString("notes", "Extraído automáticamente desde adjunto.")
        )
    }

    // -------------------------------------------------------------------------
    // 2. Parse Real Investment Plan Attachment (Photo or PDF)
    // -------------------------------------------------------------------------
    suspend fun parseRealInvestmentPlanAttachment(uri: Uri, mimeType: String): ParsedRealPlanDraft = withContext(Dispatchers.IO) {
        val assetSchema = Schema.obj(
            properties = mapOf(
                "symbol" to Schema.string(description = "Símbolo del ETF, acción o cripto (ej. VOO, NVDA, BTC/USD, KO)"),
                "amountUsd" to Schema.double(description = "Valor invertido en USD"),
                "weightPct" to Schema.integer(description = "Peso porcentual entero (0-100)"),
                "avgPrice" to Schema.double(description = "Precio promedio o actual en USD, 0 si no aparece")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "planName" to Schema.string(description = "Nombre sugerido del plan real"),
                "totalCapitalUsd" to Schema.double(description = "Capital total invertido en USD"),
                "brokerName" to Schema.string(description = "Nombre del bróker si aparece (ej. XTB, Trii, IBKR)"),
                "assets" to Schema.array(items = assetSchema, description = "Lista de activos en el plan"),
                "summaryNote" to Schema.string(description = "Resumen breve en español")
            )
        )
        val prompt = buildMediaPrompt(
            uri = uri,
            mimeType = mimeType,
            instructionText = "Extrae un Plan de Inversión real existente desde esta imagen o documento PDF del bróker. " +
                "Identifica el nombre del plan, capital total en USD y los activos/ETFs/acciones/cripto con su porcentaje (suman 100%) y monto. " +
                "Responde únicamente en JSON válido según el esquema."
        )
        val rawJson = runStructuredJsonWithFailover(schema, prompt)
        val o = JSONObject(rawJson)
        val arr = o.optJSONArray("assets")
        val assets = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val sym = item.optString("symbol").trim().uppercase()
                    if (sym.isNotBlank()) {
                        add(
                            ParsedRealPlanAsset(
                                symbol = sym,
                                amountUsd = item.optDouble("amountUsd", 0.0).coerceAtLeast(0.0),
                                weightPct = item.optInt("weightPct", 0).coerceIn(1, 100),
                                avgPrice = item.optDouble("avgPrice", 0.0).coerceAtLeast(0.0)
                            )
                        )
                    }
                }
            }
        }
        ParsedRealPlanDraft(
            planName = o.optString("planName", "Plan Real Importado").ifBlank { "Plan Real Importado" },
            totalCapitalUsd = o.optDouble("totalCapitalUsd", 500.0).coerceAtLeast(10.0),
            brokerName = o.optString("brokerName", "Bróker"),
            assets = assets,
            summaryNote = o.optString("summaryNote", "Plan real leído con IA desde adjunto.")
        )
    }

    // -------------------------------------------------------------------------
    // 3. Analyze Broker Statement (PDF / CSV / Photo) -> Executive Report + Trades
    // -------------------------------------------------------------------------
    suspend fun analyzeBrokerReportAttachment(
        uri: Uri,
        mimeType: String,
        sourceLabel: String
    ): ParsedBrokerStatementResult = withContext(Dispatchers.IO) {
        val tradeRowSchema = Schema.obj(
            properties = mapOf(
                "symbol" to Schema.string(description = "Símbolo del instrumento"),
                "direction" to Schema.enumeration(listOf("ALZA", "BAJA")),
                "volumeLots" to Schema.double(description = "Volumen o lote"),
                "entryPrice" to Schema.double(description = "Precio entrada"),
                "closePrice" to Schema.double(description = "Precio cierre"),
                "netPnlUsd" to Schema.double(description = "Utilidad o pérdida neta en USD")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "executiveSummary" to Schema.string(description = "Resumen gerencial en español claro (3-4 líneas)"),
                "reportedNetPnlUsd" to Schema.double(description = "Ganancia o pérdida neta total en USD"),
                "reportedWinRatePct" to Schema.double(description = "Porcentaje de acierto (0-100)"),
                "totalTradesCount" to Schema.integer(description = "Cantidad total de operaciones encontradas"),
                "topProfitableAsset" to Schema.string(description = "Instrumento más rentable con su ganancia"),
                "worstLossAsset" to Schema.string(description = "Instrumento con mayor pérdida"),
                "mostAssertiveAsset" to Schema.string(description = "Instrumento más asertivo (% aciertos)"),
                "keyFindings" to Schema.array(items = Schema.string(), description = "3 a 5 hallazgos ejecutivos clave"),
                "recommendations" to Schema.array(items = Schema.string(), description = "2 a 4 recomendaciones técnicas de mejora"),
                "trades" to Schema.array(items = tradeRowSchema, description = "Hasta 25 operaciones reales detectadas en el informe")
            ),
            optionalProperties = listOf("trades")
        )
        val prompt = buildMediaPrompt(
            uri = uri,
            mimeType = mimeType,
            instructionText = "Eres un director de análisis cuantitativo y control financiero. Analiza este informe/extracto de bróker (ej. XTB, PDF, CSV o captura). " +
                "Genera un informe gerencial en español identificando: utilidad/pérdida neta, asertividad global, instrumento más rentable, instrumento con más pérdidas, " +
                "instrumento más asertivo, hallazgos clave, recomendaciones de gestión de riesgo y lista de operaciones reales detectadas. Responde únicamente JSON."
        )
        val rawJson = runStructuredJsonWithFailover(schema, prompt)
        val o = JSONObject(rawJson)
        val findings = buildList {
            val arr = o.optJSONArray("keyFindings")
            if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
        }
        val recs = buildList {
            val arr = o.optJSONArray("recommendations")
            if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
        }
        val trades = buildList {
            val arr = o.optJSONArray("trades")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val t = arr.getJSONObject(i)
                    val sym = t.optString("symbol").trim().uppercase()
                    if (sym.isNotBlank()) {
                        add(
                            TradeEntryRecord(
                                mode = TradeExecutionMode.REAL,
                                symbol = sym,
                                direction = if (t.optString("direction").equals("BAJA", ignoreCase = true)) "BAJA" else "ALZA",
                                volumeLots = t.optDouble("volumeLots", 0.1).coerceAtLeast(0.001),
                                contractSize = TradeEntryRecord.defaultContractSizeFor(sym),
                                entryPrice = t.optDouble("entryPrice", 0.0),
                                closePrice = t.optDouble("closePrice", 0.0).takeIf { it > 0.0 },
                                isClosed = true,
                                manualPnlOverrideUsd = t.optDouble("netPnlUsd", 0.0),
                                notes = "Importado desde $sourceLabel"
                            )
                        )
                    }
                }
            }
        }
        ParsedBrokerStatementResult(
            summary = ImportedBrokerReportSummary(
                sourceLabel = sourceLabel,
                executiveSummary = o.optString("executiveSummary", "Informe procesado correctamente."),
                reportedNetPnlUsd = o.optDouble("reportedNetPnlUsd", 0.0),
                reportedWinRatePct = o.optDouble("reportedWinRatePct", 0.0).coerceIn(0.0, 100.0),
                totalTradesCount = o.optInt("totalTradesCount", trades.size),
                topProfitableAsset = o.optString("topProfitableAsset", "N/A"),
                worstLossAsset = o.optString("worstLossAsset", "N/A"),
                mostAssertiveAsset = o.optString("mostAssertiveAsset", "N/A"),
                keyFindings = findings,
                recommendations = recs
            ),
            extractedRealTrades = trades
        )
    }
}
