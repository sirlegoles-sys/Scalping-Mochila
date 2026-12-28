package com.example.domain

import com.example.data.AssetPolicy
import com.example.data.BasketBlock
import com.example.data.Episode
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.NotificationOutboxEntry
import com.example.data.OutboxChannel
import com.example.data.OutboxStatus
import java.security.MessageDigest

/**
 * Deterministic Scalping Mochila v355 core rules engine.
 * Zero LLM decisions in the trading/evaluation path.
 *
 * Enforces:
 * - Strict 10+10 basket selector (ERR-02: ASSET_NOT_SELECTED)
 * - Per-symbol HTTP 400 circuit breaker isolation (ERR-01 / ING-01)
 * - Closed candles only (isClosed == true) (ERR-04)
 * - Motor #8: +8 min window with >= 3 consecutive closed M1 candles (ERR-04)
 * - Deterministic episode_id SHA-256 hash for reconnect idempotency (ERR-05)
 * - Immutable protection against replacing Motor #5 / #6 with RSI or squeeze proxies (ERR-03)
 */
object ScalpingEngine {

    const val CIRCUIT_BREAKER_THRESHOLD = 3
    const val MOTOR_8_REQUIRED_M1_CLOSED = 3
    const val MOTOR_8_OFFSET_MILLIS = 8 * 60 * 1000L

    private val FORBIDDEN_MOTOR_5_PROXIES = setOf("RSI", "STOCHASTIC", "OSCILLATOR_GENERIC")
    private val FORBIDDEN_MOTOR_6_PROXIES = setOf("BOLLINGER_SQUEEZE", "KELTNER_SQUEEZE", "SQUEEZE", "RSI")

    fun computeDeterministicEpisodeId(
        symbol: String,
        engineId: Int,
        anchorTimeUtc: String
    ): String {
        val raw = "${symbol.uppercase()}|E$engineId|$anchorTimeUtc"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "ep_" + digest.take(6).joinToString("") { "%02x".format(it) }
    }

    /**
     * Guards against accidentally degrading Motor #5 (Volatilidad de rango)
     * or Motor #6 (Divergencia M15) into generic RSI or squeeze oscillators.
     */
    fun validateEngineIntegrity(engineId: Int, detectorKey: String): Result<Unit> {
        val normalized = detectorKey.trim().uppercase()
        return when {
            engineId == 5 && FORBIDDEN_MOTOR_5_PROXIES.any { normalized.contains(it) } ->
                Result.failure(
                    IllegalStateException(
                        "ERR-03 BLOQUEADO: Motor #5 prohíbe sustituir rango/valle por $normalized."
                    )
                )
            engineId == 6 && FORBIDDEN_MOTOR_6_PROXIES.any { normalized.contains(it) } ->
                Result.failure(
                    IllegalStateException(
                        "ERR-03 BLOQUEADO: Motor #6 prohíbe sustituir comparación M15 por $normalized."
                    )
                )
            else -> Result.success(Unit)
        }
    }

    /**
     * Records a provider HTTP status for a single symbol without polluting the other 19 assets.
     */
    fun recordHttpStatus(policy: AssetPolicy, httpCode: Int): AssetPolicy {
        return if (httpCode == 400) {
            val count = policy.consecutiveHttp400 + 1
            val openCircuit = count >= CIRCUIT_BREAKER_THRESHOLD
            policy.copy(
                consecutiveHttp400 = count,
                circuitBreakerOpen = openCircuit,
                lastHttpCode = 400,
                lastCutoffNote = if (openCircuit) {
                    "Circuito abierto ($count× HTTP 400) · Aislado"
                } else {
                    "HTTP 400 ($count/$CIRCUIT_BREAKER_THRESHOLD)"
                }
            )
        } else {
            policy.copy(
                consecutiveHttp400 = 0,
                circuitBreakerOpen = false,
                lastHttpCode = httpCode,
                lastCutoffNote = "OK · HTTP $httpCode"
            )
        }
    }

    /**
     * Deterministic gate for incoming market bars and episode evaluation.
     * Notice: Staging ALWAYS writes outbox exclusively to LAB_UI channel.
     */
    fun evaluateBarGate(
        bar: MarketBar,
        policy: AssetPolicy?,
        engineId: Int,
        familyId: Int,
        closedM1SinceAnchor: List<MarketBar>,
        detectorKey: String,
        isBackfillReplay: Boolean = false,
        httpErrorCode: Int? = null,
        bypassLegacySessionGate: Boolean = false
    ): Pair<Episode, NotificationOutboxEntry> {
        val anchorMillis = SessionCalendar.parseUtcMillis(bar.openTimeUtc)
        val dueUtc = SessionCalendar.formatUtcIso(anchorMillis + MOTOR_8_OFFSET_MILLIS)
        val episodeId = computeDeterministicEpisodeId(bar.symbol, engineId, bar.openTimeUtc)

        // 1. Asset selector gate (ERR-02 / FX-02)
        if (policy == null || !policy.isSelectedForIntraday) {
            return buildDecision(
                episodeId = episodeId,
                symbol = bar.symbol,
                engineId = engineId,
                familyId = familyId,
                anchorUtc = bar.openTimeUtc,
                dueUtc = dueUtc,
                m1Closed = closedM1SinceAnchor.count { it.isClosed },
                state = GovernanceState.BLOQUEA,
                reason = "ASSET_NOT_SELECTED"
            )
        }

        // 2. Motor #5 & #6 integrity guard (ERR-03)
        val integrity = validateEngineIntegrity(engineId, detectorKey)
        if (integrity.isFailure) {
            return buildDecision(
                episodeId = episodeId,
                symbol = bar.symbol,
                engineId = engineId,
                familyId = familyId,
                anchorUtc = bar.openTimeUtc,
                dueUtc = dueUtc,
                m1Closed = closedM1SinceAnchor.count { it.isClosed },
                state = GovernanceState.BLOQUEA,
                reason = "FORBIDDEN_PROXY_SUBSTITUTION"
            )
        }

        // 3. Per-symbol HTTP 400 isolation & circuit breaker (ERR-01 / FX-01)
        if (httpErrorCode == 400 || policy.circuitBreakerOpen) {
            return buildDecision(
                episodeId = episodeId,
                symbol = bar.symbol,
                engineId = engineId,
                familyId = familyId,
                anchorUtc = bar.openTimeUtc,
                dueUtc = dueUtc,
                m1Closed = closedM1SinceAnchor.count { it.isClosed },
                state = if (isBackfillReplay) {
                    GovernanceState.PROCESA_EN_LABORATORIO
                } else {
                    GovernanceState.BLOQUEA
                },
                reason = "HTTP_400"
            )
        }

        // 4. Closed candle only rule (ERR-04)
        if (!bar.isClosed) {
            return buildDecision(
                episodeId = episodeId,
                symbol = bar.symbol,
                engineId = engineId,
                familyId = familyId,
                anchorUtc = bar.openTimeUtc,
                dueUtc = dueUtc,
                m1Closed = closedM1SinceAnchor.count { it.isClosed },
                state = GovernanceState.BLOQUEA,
                reason = "OPEN_CANDLE_FORBIDDEN"
            )
        }

        // 5. Replay / backfill routing (FX-04)
        if (isBackfillReplay || bar.source == "REST_BACKFILL") {
            return buildDecision(
                episodeId = episodeId,
                symbol = bar.symbol,
                engineId = engineId,
                familyId = familyId,
                anchorUtc = bar.openTimeUtc,
                dueUtc = dueUtc,
                m1Closed = closedM1SinceAnchor.count { it.isClosed },
                state = GovernanceState.PROCESA_EN_LABORATORIO,
                reason = "REPLAY_IDEMPOTENT_BACKFILL"
            )
        }

        // 6. Session & calendar gate (Motor #7 / FX-03).
        // Live radar scans are governed dynamically by SessionWindowEvaluator (NY, Londres, Tokio,
        // Apertura FX, Cierres, Cripto 24/7) so FX works during Tokio/Londres/NY without legacy 11:45 block.
        if (!bypassLegacySessionGate) {
            val session = SessionCalendar.evaluateAt(anchorMillis)
            val blockState = when (policy.basket) {
                BasketBlock.CRYPTO_10 -> session.cryptoBlockState
                BasketBlock.TRAD_10, BasketBlock.STOCKS_10 -> session.tradBlockState
                BasketBlock.OBSERVATION_LAB -> GovernanceState.SOLO_LABORATORIO
            }
            if (blockState == GovernanceState.BLOQUEA) {
                return buildDecision(
                    episodeId = episodeId,
                    symbol = bar.symbol,
                    engineId = engineId,
                    familyId = familyId,
                    anchorUtc = bar.openTimeUtc,
                    dueUtc = dueUtc,
                    m1Closed = closedM1SinceAnchor.count { it.isClosed },
                    state = GovernanceState.BLOQUEA,
                    reason = session.reasonCode
                )
            }
        }

        // 7. Motor #8 confirmation rule: +8 min and >= 3 closed M1 bars (ERR-04).
        // For live FX & Stock CFDs (TRAD_10 / STOCKS_10 via Yahoo M5 feed without M1 bars), M5 closed confirmation applies.
        val validClosedM1 = closedM1SinceAnchor.count { it.isClosed }
        val requireM1ForMotor8 = !(bypassLegacySessionGate && (policy.basket == BasketBlock.TRAD_10 || policy.basket == BasketBlock.STOCKS_10))
        if (engineId == 8 && requireM1ForMotor8 && validClosedM1 < MOTOR_8_REQUIRED_M1_CLOSED) {
            return buildDecision(
                episodeId = episodeId,
                symbol = bar.symbol,
                engineId = engineId,
                familyId = familyId,
                anchorUtc = bar.openTimeUtc,
                dueUtc = dueUtc,
                m1Closed = validClosedM1,
                state = GovernanceState.BLOQUEA,
                reason = "MISSING_M1"
            )
        }

        // Staging read-only: ALWAYS routes to SOLO_LABORATORIO and LAB_UI (no live push).
        return buildDecision(
            episodeId = episodeId,
            symbol = bar.symbol,
            engineId = engineId,
            familyId = familyId,
            anchorUtc = bar.openTimeUtc,
            dueUtc = dueUtc,
            m1Closed = validClosedM1,
            state = GovernanceState.SOLO_LABORATORIO,
            reason = "OK_STAGING_LAB"
        )
    }

    private fun buildDecision(
        episodeId: String,
        symbol: String,
        engineId: Int,
        familyId: Int,
        anchorUtc: String,
        dueUtc: String,
        m1Closed: Int,
        state: GovernanceState,
        reason: String
    ): Pair<Episode, NotificationOutboxEntry> {
        val episode = Episode(
            episodeId = episodeId,
            symbol = symbol,
            engineId = engineId,
            familyId = familyId,
            anchorTimeUtc = anchorUtc,
            confirmationDueUtc = dueUtc,
            m1ClosedCount = m1Closed,
            state = state,
            reasonCode = reason
        )
        val outboxStatus = when (state) {
            GovernanceState.BLOQUEA -> OutboxStatus.SUPPRESSED
            GovernanceState.SOLO_LABORATORIO,
            GovernanceState.PROCESA_EN_LABORATORIO -> OutboxStatus.PENDING
        }
        val outbox = NotificationOutboxEntry(
            outboxId = "out_$episodeId",
            signalId = "sig_$episodeId",
            channel = OutboxChannel.LAB_UI,
            status = outboxStatus,
            reason = reason,
            createdAtUtc = anchorUtc
        )
        return episode to outbox
    }
}
