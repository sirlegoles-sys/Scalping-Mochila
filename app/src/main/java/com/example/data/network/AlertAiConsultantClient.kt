package com.example.data.network

import android.content.Context
import android.util.Log
import com.example.data.AiAccountSecurityStore
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog
import com.example.domain.MacroRiskSnapshot
import com.example.domain.RiskGate
import com.example.domain.TechnicalIndicatorsEngine
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "AlertAiConsultant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiSetupRequiredException(message: String) : IllegalStateException(message)

data class AlertAiMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

/**
 * Scientific, Probabilistic & Strictly Financial In-App Gemini AI Consultant:
 * - Primary cloud path in AI Studio builds: Firebase AI Logic (Firebase.ai + App Check)
 *   with gemini-4-hydrogen (ThinkingLevel.LOW) -> gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) failover.
 * - Direct personal Gemini account path for GitHub-compiled APKs installed on personal phones:
 *   uses the owner's own locally saved Gemini API key (stored privately in MODE_PRIVATE SharedPreferences,
 *   never hardcoded, never logged, sent exclusively via x-goog-api-key header over HTTPS).
 * - System persona is strictly scientific, probabilistic, and financial ONLY — always in clear Spanish,
 *   always explicit on ENTRADA AL ALZA ↑ vs ENTRADA A LA BAJA ↓, quantifying conditional probability,
 *   confluence, risk/reward (R:R), volatility regime, and exact technical invalidation.
 */
class AlertAiConsultantClient(
    private val appContext: Context? = null
) {

    private val securityStore: AiAccountSecurityStore? by lazy {
        appContext?.let { AiAccountSecurityStore(it) }
    }

    private val directHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val systemPromptContent: Content = content {
        text(SCIENTIFIC_FINANCIAL_SYSTEM_PROMPT)
    }

    private fun isFirebaseInitialized(): Boolean {
        val ctx = appContext ?: return true
        if (FirebaseApp.getApps(ctx).isNotEmpty()) return true
        return runCatching { FirebaseApp.initializeApp(ctx) != null }.getOrDefault(false) ||
            FirebaseApp.getApps(ctx).isNotEmpty()
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPromptContent
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun streamRatificationReply(
        folio: SignalFolio,
        macroSnapshot: MacroRiskSnapshot?,
        priorMessages: List<AlertAiMessage>,
        userQuestion: String,
        onChunkUpdate: (String) -> Unit
    ): String {
        val personalKey = securityStore?.getPersonalGeminiKey()
        val alertContextBlock = buildAlertContextPrompt(folio, macroSnapshot)
        val dirExplicit = when (folio.direction) {
            SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
            SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
            SignalDirection.NEUTRAL -> "OBSERVACIÓN"
        }
        val introAck = "Entendido. Evaluaré únicamente desde criterios científicos, probabilísticos y financieros este aviso ($dirExplicit) en ${InstrumentCatalog.shortFullName(folio.symbol)}."
        val sanitizedTurns = buildAlternatingHistoryPairs(priorMessages).takeLast(16)

        // 1. If the owner connected their personal Gemini account key on this phone, use it directly
        //    so GitHub-compiled APKs and sideloaded builds work 100% reliably with their paid account.
        if (!personalKey.isNullOrBlank()) {
            return callPersonalGeminiAccount(
                apiKey = personalKey,
                alertContextBlock = alertContextBlock,
                introAck = introAck,
                priorTurns = sanitizedTurns,
                userQuestion = userQuestion,
                onChunkUpdate = onChunkUpdate
            )
        }

        // 2. Otherwise use Firebase AI Logic (Firebase.ai + App Check) when Firebase is bundled
        if (!isFirebaseInitialized()) {
            throw AiSetupRequiredException(
                "Esta APK instalada desde GitHub no incluye el enlace automático de Firebase. " +
                    "Toca «Conectar mi cuenta Gemini» aquí abajo para vincular tu cuenta (${AiAccountSecurityStore.DEFAULT_OWNER_EMAIL}) una sola vez y dejar la IA funcionando en todas las actualizaciones."
            )
        }

        val history = mutableListOf<Content>()
        history.add(content("user") { text(alertContextBlock) })
        history.add(content("model") { text(introAck) })
        sanitizedTurns.forEach { msg ->
            history.add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
        }

        return try {
            runWithFallback { model ->
                val chat = model.startChat(history = history.toList())
                val accumulated = StringBuilder()
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunkUpdate(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val msgLower = e.message.orEmpty().lowercase()
            if ("app check" in msgLower || "403" in msgLower || "firebase" in msgLower) {
                throw AiSetupRequiredException(
                    "Firebase App Check rechazó esta compilación fuera del emulador. " +
                        "Toca «Conectar mi cuenta Gemini» abajo para enlazar tu cuenta (${AiAccountSecurityStore.DEFAULT_OWNER_EMAIL}) directamente en tu celular."
                )
            }
            throw e
        }
    }

    /**
     * Direct HTTPS call to Google Gemini API using ONLY the owner's own locally entered key
     * (transmitted in the x-goog-api-key header, never in URLs or logs).
     */
    private suspend fun callPersonalGeminiAccount(
        apiKey: String,
        alertContextBlock: String,
        introAck: String,
        priorTurns: List<AlertAiMessage>,
        userQuestion: String,
        onChunkUpdate: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val contents = JSONArray().apply {
            put(jsonTurn("user", alertContextBlock))
            put(jsonTurn("model", introAck))
            priorTurns.forEach { msg ->
                put(jsonTurn(if (msg.isUser) "user" else "model", msg.text))
            }
            put(jsonTurn("user", userQuestion))
        }
        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", SCIENTIFIC_FINANCIAL_SYSTEM_PROMPT)))
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.25)
                    .put("maxOutputTokens", 1200)
            )
        }.toString()

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val modelsToTry = listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite")
        var lastErrorMsg = "No se obtuvo respuesta de la cuenta Gemini."

        for (modelId in modelsToTry) {
            currentCoroutineContext().ensureActive()
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
            val req = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(mediaType))
                .build()

            try {
                val reply = withTimeout(PRIMARY_TIMEOUT_MS) {
                    directHttpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            extractTextFromGeminiRestJson(bodyStr)
                        } else {
                            val code = resp.code
                            val detail = runCatching {
                                JSONObject(bodyStr).optJSONObject("error")?.optString("message").orEmpty()
                            }.getOrDefault("")
                            if (code == 401 || code == 403) {
                                throw IllegalStateException(
                                    "Tu clave personal de Gemini fue rechazada (HTTP $code). Verifica o actualiza la clave en Ajustes → Cuenta IA Gemini."
                                )
                            }
                            lastErrorMsg = "Modelo $modelId respondió HTTP $code${if (detail.isNotBlank()) ": $detail" else ""}."
                            null
                        }
                    }
                }
                if (!reply.isNullOrBlank()) {
                    onChunkUpdate(reply)
                    return@withContext reply
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastErrorMsg = "Tiempo agotado consultando $modelId; intentando respaldo..."
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: Exception) {
                lastErrorMsg = e.localizedMessage ?: "Error de red al conectar con Gemini."
            }
        }
        throw IllegalStateException(lastErrorMsg)
    }

    private fun jsonTurn(role: String, text: String): JSONObject =
        JSONObject()
            .put("role", role)
            .put("parts", JSONArray().put(JSONObject().put("text", text)))

    private fun extractTextFromGeminiRestJson(rawJson: String): String {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val contentObj = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
        val parts = contentObj.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val t = part.optString("text", "")
            if (t.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append("\n")
                sb.append(t)
            }
        }
        return sb.toString().trim()
    }

    companion object {
        const val SCIENTIFIC_FINANCIAL_SYSTEM_PROMPT =
            "Eres un analista cuantitativo, científico y financiero especializado en microestructura de mercados, " +
                "estadística probabilística aplicada al trading intradía (scalping/swing) y gestión de riesgo. " +
                "REGLAS ESTRICTAS DE RESPUESTA:\n" +
                "1) Responde EXCLUSIVAMENTE desde criterios científicos, probabilísticos y financieros (estadística descriptiva, " +
                "probabilidad condicional, esperanza matemática, relación riesgo/beneficio R:R, régimen de volatilidad ATR/ADX/R², " +
                "confluencia de indicadores y liquidez/macroeconomía). Si el usuario pregunta algo ajeno a finanzas o mercados, " +
                "indica cortésmente que solo respondes análisis financiero científico y probabilístico.\n" +
                "2) Responde SIEMPRE en español claro, preciso y estructurado para que cualquier persona entienda la lógica técnica.\n" +
                "3) Empieza SIEMPRE declarando explícitamente el sesgo del aviso: ENTRADA AL ALZA ↑ o ENTRADA A LA BAJA ↓, " +
                "junto con una probabilidad condicional estimada basada en las confluencias medidas (nunca certezas absolutas ni promesas de ganancia).\n" +
                "4) Sustenta cada conclusión citando los datos numéricos exactos recibidos (EMA 9/20/50, VWAP, Pivotes PP/R1/S1, " +
                "Bollinger, RSI, Estocástico, MACD, ADX, ATR, R² y cruces detectados).\n" +
                "5) Cierra SIEMPRE con: (a) veredicto probabilístico (Ratifica / Cautela / Esperar confirmación), " +
                "(b) nivel exacto de invalidación estadística y (c) principal factor de riesgo. Máximo 3–4 bloques breves y directos."

        /**
         * Guarantees strict user -> model alternation ending on a model turn
         * so Gemini startChat(history) never rejects orphaned/failed user turns.
         */
        fun buildAlternatingHistoryPairs(messages: List<AlertAiMessage>): List<AlertAiMessage> {
            val result = mutableListOf<AlertAiMessage>()
            var pendingUser: AlertAiMessage? = null
            for (msg in messages) {
                if (msg.text.isBlank()) continue
                if (msg.isUser) {
                    pendingUser = msg
                } else if (pendingUser != null) {
                    result.add(pendingUser)
                    result.add(msg)
                    pendingUser = null
                }
            }
            return result
        }

        fun suggestedQuestionsFor(folio: SignalFolio): List<String> {
            val asset = InstrumentCatalog.shortFullName(folio.symbol)
            val dir = when (folio.direction) {
                SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
                SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
                SignalDirection.NEUTRAL -> "OBSERVACIÓN"
            }
            return listOf(
                "Evalúa probabilísticamente este aviso en $asset ($dir): ¿qué probabilidad condicional y esperanza R:R ves?",
                "Explica técnicamente por qué se confirmó la estrategia y qué curvas/indicadores coinciden ahora",
                "Según ADX, ATR, R² y Pivotes PP/R1/S1, ¿hay congestión o espacio estadístico limpio?",
                "¿Qué condición exacta en la próxima vela cerrada invalidaría estadísticamente este aviso?",
                "¿Qué impacto financiero o macro reciente puede alterar la volatilidad de $asset hoy?"
            )
        }

        fun followUpQuestionsAfterReply(folio: SignalFolio): List<String> {
            val asset = InstrumentCatalog.shortFullName(folio.symbol)
            return listOf(
                "Profundiza cuantitativamente en el riesgo principal que mencionaste",
                "Traduce tu análisis anterior a una explicación sencilla con ejemplo numérico",
                "Con base en tu respuesta, ¿qué señal exacta en $asset subiría la probabilidad a favor?",
                "Resume tu veredicto en 3 puntos: probabilidad a favor, riesgo en contra e invalidación"
            )
        }

        fun buildAlertContextPrompt(folio: SignalFolio, macroSnapshot: MacroRiskSnapshot?): String {
            val asset = InstrumentCatalog.displayName(folio.symbol)
            val dirExplicit = when (folio.direction) {
                SignalDirection.LONG -> "ENTRADA AL ALZA ↑ (Tendencia alcista)"
                SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓ (Tendencia bajista)"
                SignalDirection.NEUTRAL -> "OBSERVACIÓN (Sin dirección definitiva)"
            }
            val viable = RiskGate.assessViableSpot(folio)
            val simple = TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(folio)
            val tech = simple.technicalConfirmation
            val bundle = if (folio.bars.size >= 6) TechnicalIndicatorsEngine.compute(folio.bars) else null
            val macroHeadlines = macroSnapshot?.headlines?.take(4)?.joinToString(" | ") { it.title }
                ?: "Sin noticias macro destacadas en este corte."
            val adxText = bundle?.let { "%.1f".format(Locale.US, it.adx14) } ?: "N/D"
            val r2Text = bundle?.let { "%.2f".format(Locale.US, it.regressionRSquared) } ?: "N/D"
            val regimeText = bundle?.regime?.label ?: "Sin régimen calculado"
            val rsiText = bundle?.rsi14?.lastOrNull()?.let { "%.1f".format(Locale.US, it) } ?: "N/D"
            val stochText = if (bundle != null && bundle.stochK.isNotEmpty() && bundle.stochD.isNotEmpty()) {
                "%K=${"%.0f".format(Locale.US, bundle.stochK.last())} / %D=${"%.0f".format(Locale.US, bundle.stochD.last())}"
            } else "N/D"
            val pivotText = bundle?.pivots?.let {
                "PP=${"%.4f".format(Locale.US, it.pp)}, R1=${"%.4f".format(Locale.US, it.r1)}, S1=${"%.4f".format(Locale.US, it.s1)}"
            } ?: "N/D"

            return buildString {
                appendLine("DATOS CUANTITATIVOS EXACTOS DEL AVISO EN PANTALLA:")
                appendLine("- Instrumento: $asset (${folio.symbol})")
                appendLine("- Resultado y dirección del aviso: $dirExplicit")
                appendLine("- Estrategia: ${folio.strategyName} (Motor #${folio.engineId})")
                appendLine("- Hora Colombia (COT): ${folio.cotDisplayTime}")
                appendLine("- Confluencia medida: ${viable.scorePct}% (${viable.threeWayChecks.count { it.passed }}/3 verificaciones) · R:R indicativo ${"%.2f".format(Locale.US, viable.rrEstimate)}")
                appendLine("- Niveles clave: ${simple.actionZone}")
                appendLine("- Regla técnica de la estrategia: ${tech?.strategyFormulaRule ?: simple.strategyPlainGuide}")
                appendLine("- Confirmación técnica: ${tech?.confirmationVerdict ?: simple.whatHappened}")
                appendLine("- Cruces de curvas detectados: ${tech?.crossoverEvidence ?: "Ninguno reciente"}")
                appendLine("- Indicadores cuantitativos: Régimen=$regimeText · ADX(14)=$adxText · Regresión R²=$r2Text · RSI(14)=$rsiText · Estocástico $stochText · Pivotes: $pivotText")
                appendLine("- Detalle de cierre: ${folio.outcomeDetail}")
                appendLine("- Noticias recientes (≤7 días) en español: $macroHeadlines")
            }
        }
    }
}
