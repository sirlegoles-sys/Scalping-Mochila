package com.example.data

/**
 * Canonical governance state emitted by every v355 evaluation cycle.
 */
enum class GovernanceState(val label: String) {
    BLOQUEA("BLOQUEA"),
    SOLO_LABORATORIO("SOLO_LABORATORIO"),
    PROCESA_EN_LABORATORIO("PROCESA_EN_LABORATORIO")
}

/**
 * Operational classification required by the consolidated Scalping Mochila handoff.
 * Strictly separates internal tracking/rejections from green VIABLE alerts (zero spam).
 */
enum class OperationalStatus(val label: String) {
    VIABLE("VIABLE"),
    SEGUIMIENTO("SEGUIMIENTO"),
    NO_VIABLE("NO VIABLE"),
    NO_EVALUABLE("NO EVALUABLE")
}

enum class JournalAccountType(val label: String) {
    REAL("Real"),
    DEMO("Demo"),
    SIMULACION("Simulación"),
    DEPOSITO("Depósito"),
    RETIRO("Retiro")
}

enum class ReportPeriod(val label: String) {
    DIARIO("Diario"),
    SEMANAL("Semanal"),
    MENSUAL("Mensual"),
    ANUAL("Anual"),
    TODO("Todo")
}

enum class NineDayPhase(val label: String) {
    INVESTIGACION_D1_D3("Días 1–3 · Investigación"),
    VERIFICACION_D4_D6("Días 4–6 · Verificación"),
    CONSOLIDACION_D7_D9("Días 7–9 · Consolidación")
}

enum class NineDayVerdict(val label: String) {
    PENDIENTE("Pendiente"),
    VIABLE("Viable"),
    NO_VIABLE("No viable"),
    MUESTRA_INSUFICIENTE("Muestra insuficiente")
}

/**
 * Strict 10+10 intraday basket partition.
 * USD/COP belongs exclusively to OBSERVATION_LAB and never generates intraday alerts.
 */
enum class BasketBlock(val label: String) {
    CRYPTO_10("Cripto 10 (USD)"),
    TRAD_10("Forex 10 (CFD Ref)"),
    STOCKS_10("Acciones CFD 10"),
    OBSERVATION_LAB("Observación / Lab")
}

enum class Timeframe { M1, M5, M15 }

enum class SignalDirection(val label: String) {
    LONG("ALZA"),
    SHORT("BAJA"),
    NEUTRAL("NEUTRAL")
}

enum class ConfidenceBand(val label: String) {
    LAB("LAB"),
    PRIMARY("PRIMARY"),
    VERIFIED("VERIFIED")
}

enum class OutcomeTrafficLight(val label: String) {
    VERDE("Verde · Objetivo"),
    AMARILLO("Amarillo · Tras retroceso"),
    ROJO("Rojo · Protección / Invalidado"),
    BLANCO("Blanco · Sin evidencia / Indeterm.")
}

enum class OutboxChannel { LAB_UI, TELEGRAM, WEBHOOK }

enum class OutboxStatus { PENDING, SENT, SUPPRESSED, FAILED }

data class MarketBar(
    val symbol: String,
    val basket: BasketBlock,
    val timeframe: Timeframe,
    val openTimeUtc: String,
    val closeTimeUtc: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val isClosed: Boolean,
    val source: String, // "WS", "REST_BACKFILL", "COINBASE_SPOT", "BIQUOTE_REF"
    val ingestedAtUtc: String
)

data class Episode(
    val episodeId: String,
    val symbol: String,
    val engineId: Int, // 1..8
    val familyId: Int, // 1..11
    val anchorTimeUtc: String,
    val confirmationDueUtc: String,
    val m1ClosedCount: Int,
    val state: GovernanceState,
    val reasonCode: String,
    val band: ConfidenceBand = ConfidenceBand.LAB
)

data class ChartAnnotation(
    val floorPrice: Double,
    val ceilingPrice: Double,
    val entryRefPrice: Double,
    val invalidationPrice: Double,
    val anchorBarIndex: Int,
    val confirmationBarIndex: Int?,
    val ruleSummary: String,
    val levelsExplanation: String
)

data class SignalFolio(
    val signalId: String,
    val episodeId: String,
    val symbol: String,
    val basket: BasketBlock,
    val strategyName: String,
    val engineId: Int,
    val direction: SignalDirection,
    val sessionName: String,
    val cotDisplayTime: String,
    val validityLabel: String,
    val horizonLabel: String,
    val rankLive: Int?, // null if not in active ranking
    val rankAtEmission: Int?,
    val rankExclusionReason: String?,
    val governanceState: GovernanceState,
    val confidenceBand: ConfidenceBand,
    val outcomeLight: OutcomeTrafficLight,
    val outcomeDetail: String,
    val lateRecoveryNote: String?,
    val sourceLabel: String,
    val isActive: Boolean,
    val isWithinLastSix: Boolean,
    val isNonViableOrNoEval: Boolean,
    val bars: List<MarketBar>,
    val annotation: ChartAnnotation,
    val payloadVersion: String = "v355"
) {
    val isLongTerm: Boolean
        get() = horizonLabel.contains("Largo", ignoreCase = true) ||
            horizonLabel.contains("Swing", ignoreCase = true) ||
            horizonLabel.contains("16h", ignoreCase = true) ||
            strategyName.contains("Largo", ignoreCase = true) ||
            strategyName.contains("Swing", ignoreCase = true)
}

data class NotificationOutboxEntry(
    val outboxId: String,
    val signalId: String,
    val channel: OutboxChannel,
    val status: OutboxStatus,
    val reason: String,
    val createdAtUtc: String
)

data class AssetPolicy(
    val symbol: String,
    val basket: BasketBlock,
    val sourceRef: String,
    val contractNote: String,
    val globalEnabled: Boolean,
    val intradayEnabled: Boolean,
    val labEnabled: Boolean,
    val circuitBreakerOpen: Boolean = false,
    val consecutiveHttp400: Int = 0,
    val lastHttpCode: Int? = null,
    val lastCutoffNote: String = "OK"
) {
    val isSelectedForIntraday: Boolean
        get() = basket != BasketBlock.OBSERVATION_LAB && globalEnabled && intradayEnabled
}

data class SessionEvaluation(
    val cotDisplay: String,
    val nyseDisplay: String,
    val sessionLabel: String,
    val morningWindowOpen: Boolean,
    val afternoonNyseWindowOpen: Boolean,
    val isHolidayOrReduced: Boolean,
    val exceptionNote: String?,
    val tradBlockState: GovernanceState,
    val cryptoBlockState: GovernanceState,
    val reasonCode: String
)

data class FixtureResult(
    val fixtureId: String,
    val title: String,
    val simulatedInput: String,
    val expectedSummary: String,
    val actualSummary: String,
    val stateEmitted: GovernanceState,
    val reasonCode: String,
    val passed: Boolean,
    val alertsEmitted: Int,
    val duplicatesDetected: Int
)

data class EngineSpec(
    val engineId: Int,
    val name: String,
    val role: String,
    val strictGuard: String,
    val forbiddenSubstitution: String?,
    val statusBadge: String
)

data class AuditIssue(
    val id: String,
    val priority: String,
    val title: String,
    val symptom: String,
    val mitigation: String,
    val status: String
)

data class AuditCounters(
    val primaryClosures: Int = 9,
    val primaryTotal: Int = 61,
    val localMasterVerified: Int = 831,
    val localMasterTotal: Int = 886,
    val documentedImprovements: Int = 35,
    val indexedVideos: Int = 111,
    val baselineCommit: String = "fdd6b76",
    val version: String = "v355"
)
