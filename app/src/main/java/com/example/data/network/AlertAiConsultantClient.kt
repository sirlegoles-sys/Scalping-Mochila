package com.example.data.network

import android.util.Log
import com.example.data.SignalFolio
import com.example.domain.InstrumentCatalog
import com.example.domain.MacroRiskSnapshot
import com.example.domain.RiskGate
import com.example.domain.TechnicalIndicatorsEngine
import com.google.firebase.Firebase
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.util.Locale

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

data class AlertAiMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

/**
 * In-App Gemini AI Alert Ratification Consultant via Firebase AI Logic (Firebase.ai + App Check):
 * - Lazily initializes primary (gemini-4-hydrogen, ThinkingLevel.LOW) and fallback
 *   (gemini-3.5-flash-lite, ThinkingLevel.MINIMAL) with shared Spanish non-financier system instructions.
 * - Uses streaming (sendMessageStream) + split-timeout failover (25s -> 35s) ONLY on transient errors.
 * - Never injects mock responses; surfaces real errors cleanly.
 */
class AlertAiConsultantClient {

    private val systemPromptContent: Content = content {
        text(
            "Eres el analista educativo de apoyo dentro de la app Mi Radar / Scalping Mochila. " +
                "Responde SIEMPRE en español claro, sencillo y cercano para personas que NO son financieras " +
                "(evita jerga complicada o explícala al instante con ejemplos cotidianos). " +
                "Tu misión es analizar el aviso exacto que está viendo el usuario, explicar por qué los indicadores " +
                "apoyan o generan cautela frente a la tendencia, buscar puntos a favor para ratificar el aviso y " +
                "advertir con honestidad dónde estaría el riesgo o punto de invalidación. " +
                "Nunca garantices ganancias ni envíes órdenes al bróker; responde de forma estructurada, concreta y breve (máximo 2–4 párrafos cortos o viñetas limpias)."
        )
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
        val alertContextBlock = buildAlertContextPrompt(folio, macroSnapshot)
        val history = mutableListOf<Content>()
        history.add(content("user") { text(alertContextBlock) })
        history.add(
            content("model") {
                text("Entendido. Tengo todos los datos exactos de este aviso sobre ${InstrumentCatalog.shortFullName(folio.symbol)}. ¿Qué deseas consultar o ratificar?")
            }
        )
        priorMessages.takeLast(8).forEach { msg ->
            history.add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
        }

        return runWithFallback { model ->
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
    }

    companion object {
        fun suggestedQuestionsFor(folio: SignalFolio): List<String> {
            val asset = InstrumentCatalog.shortFullName(folio.symbol)
            val dir = folio.direction.label
            return listOf(
                "¿Qué piensas de este aviso en $asset ($dir)? ¿Ratificas la tendencia o ves algún riesgo?",
                "Explícame paso a paso cómo funciona esta estrategia y sus indicadores sin palabras técnicas",
                "¿Conviene esperar una vela más para confirmar o los indicadores ya respaldan la dirección?",
                "¿Qué tendría que pasar en el gráfico para que este aviso deje de ser válido?",
                "¿Qué noticias o factores del mercado pueden afectar a $asset hoy?"
            )
        }

        fun buildAlertContextPrompt(folio: SignalFolio, macroSnapshot: MacroRiskSnapshot?): String {
            val asset = InstrumentCatalog.displayName(folio.symbol)
            val viable = RiskGate.assessViableSpot(folio)
            val simple = TechnicalIndicatorsEngine.buildSimpleExplanationSpanish(folio)
            val bundle = if (folio.bars.size >= 6) TechnicalIndicatorsEngine.compute(folio.bars) else null
            val macroHeadlines = macroSnapshot?.headlines?.take(4)?.joinToString(" | ") { it.title }
                ?: "Sin noticias macro destacadas en este corte."
            val adxText = bundle?.let { "%.1f".format(Locale.US, it.adx14) } ?: "N/D"
            val r2Text = bundle?.let { "%.2f".format(Locale.US, it.regressionRSquared) } ?: "N/D"
            val regimeText = bundle?.regime?.label ?: "Sin régimen calculado"

            return buildString {
                appendLine("DATOS EXACTOS DEL AVISO EN PANTALLA:")
                appendLine("- Instrumento: $asset (${folio.symbol})")
                appendLine("- Dirección sugerida: ${folio.direction.label}")
                appendLine("- Estrategia: ${folio.strategyName} (Motor #${folio.engineId})")
                appendLine("- Hora Colombia (COT): ${folio.cotDisplayTime}")
                appendLine("- Puntaje de confluencia: ${viable.scorePct}% (${viable.threeWayChecks.count { it.passed }}/3 verificaciones)")
                appendLine("- Zona de niveles: ${simple.actionZone}")
                appendLine("- Qué ocurrió: ${simple.whatHappened}")
                appendLine("- Cómo funciona la estrategia: ${simple.strategyPlainGuide}")
                appendLine("- Indicadores detectados: ${simple.indicatorsUsed.joinToString(", ")}")
                appendLine("- Estado de curva: $regimeText · ADX(14)=$adxText · Regresión R²=$r2Text")
                appendLine("- Detalle técnico: ${folio.outcomeDetail}")
                appendLine("- Noticias recientes en español: $macroHeadlines")
            }
        }
    }
}
