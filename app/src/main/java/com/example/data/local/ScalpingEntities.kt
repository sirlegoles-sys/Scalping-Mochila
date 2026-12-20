package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.AssetPolicy
import com.example.data.BasketBlock
import com.example.data.ChartAnnotation
import com.example.data.ConfidenceBand
import com.example.data.Episode
import com.example.data.GovernanceState
import com.example.data.MarketBar
import com.example.data.NotificationOutboxEntry
import com.example.data.OutboxChannel
import com.example.data.OutboxStatus
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.data.Timeframe
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "asset_policies")
data class AssetPolicyEntity(
    @PrimaryKey val symbol: String,
    val basket: String,
    val sourceRef: String,
    val contractNote: String,
    val globalEnabled: Boolean,
    val intradayEnabled: Boolean,
    val labEnabled: Boolean,
    val circuitBreakerOpen: Boolean,
    val consecutiveHttp400: Int,
    val lastHttpCode: Int?,
    val lastCutoffNote: String
)

fun AssetPolicyEntity.toDomain(): AssetPolicy = AssetPolicy(
    symbol = symbol,
    basket = BasketBlock.valueOf(basket),
    sourceRef = sourceRef,
    contractNote = contractNote,
    globalEnabled = globalEnabled,
    intradayEnabled = intradayEnabled,
    labEnabled = labEnabled,
    circuitBreakerOpen = circuitBreakerOpen,
    consecutiveHttp400 = consecutiveHttp400,
    lastHttpCode = lastHttpCode,
    lastCutoffNote = lastCutoffNote
)

fun AssetPolicy.toEntity(): AssetPolicyEntity = AssetPolicyEntity(
    symbol = symbol,
    basket = basket.name,
    sourceRef = sourceRef,
    contractNote = contractNote,
    globalEnabled = globalEnabled,
    intradayEnabled = intradayEnabled,
    labEnabled = labEnabled,
    circuitBreakerOpen = circuitBreakerOpen,
    consecutiveHttp400 = consecutiveHttp400,
    lastHttpCode = lastHttpCode,
    lastCutoffNote = lastCutoffNote
)

/**
 * Composite PK guarantees strict idempotency per symbol + timeframe + candle open + source (ING-03 / ERR-05).
 */
@Entity(
    tableName = "market_bars",
    primaryKeys = ["symbol", "timeframe", "openTimeUtc", "source"]
)
data class MarketBarEntity(
    val symbol: String,
    val basket: String,
    val timeframe: String,
    val openTimeUtc: String,
    val closeTimeUtc: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val isClosed: Boolean,
    val source: String,
    val ingestedAtUtc: String
)

fun MarketBarEntity.toDomain(): MarketBar = MarketBar(
    symbol = symbol,
    basket = BasketBlock.valueOf(basket),
    timeframe = Timeframe.valueOf(timeframe),
    openTimeUtc = openTimeUtc,
    closeTimeUtc = closeTimeUtc,
    open = open,
    high = high,
    low = low,
    close = close,
    volume = volume,
    isClosed = isClosed,
    source = source,
    ingestedAtUtc = ingestedAtUtc
)

fun MarketBar.toEntity(): MarketBarEntity = MarketBarEntity(
    symbol = symbol,
    basket = basket.name,
    timeframe = timeframe.name,
    openTimeUtc = openTimeUtc,
    closeTimeUtc = closeTimeUtc,
    open = open,
    high = high,
    low = low,
    close = close,
    volume = volume,
    isClosed = isClosed,
    source = source,
    ingestedAtUtc = ingestedAtUtc
)

@Entity(tableName = "episodes")
data class EpisodeEntity(
    @PrimaryKey val episodeId: String,
    val symbol: String,
    val engineId: Int,
    val familyId: Int,
    val anchorTimeUtc: String,
    val confirmationDueUtc: String,
    val m1ClosedCount: Int,
    val state: String,
    val reasonCode: String,
    val band: String
)

fun EpisodeEntity.toDomain(): Episode = Episode(
    episodeId = episodeId,
    symbol = symbol,
    engineId = engineId,
    familyId = familyId,
    anchorTimeUtc = anchorTimeUtc,
    confirmationDueUtc = confirmationDueUtc,
    m1ClosedCount = m1ClosedCount,
    state = GovernanceState.valueOf(state),
    reasonCode = reasonCode,
    band = ConfidenceBand.valueOf(band)
)

fun Episode.toEntity(): EpisodeEntity = EpisodeEntity(
    episodeId = episodeId,
    symbol = symbol,
    engineId = engineId,
    familyId = familyId,
    anchorTimeUtc = anchorTimeUtc,
    confirmationDueUtc = confirmationDueUtc,
    m1ClosedCount = m1ClosedCount,
    state = state.name,
    reasonCode = reasonCode,
    band = band.name
)

/**
 * Separates queued, OS-accepted (SENT), suppressed, failed, and actually shown receipts (ING-08).
 */
@Entity(tableName = "notification_outbox")
data class OutboxEntity(
    @PrimaryKey val outboxId: String,
    val signalId: String,
    val symbol: String,
    val title: String,
    val body: String,
    val channel: String,
    val status: String,
    val reason: String,
    val createdAtUtc: String,
    val acceptedByOsAtUtc: String? = null,
    val shownInAndroid: Boolean = false
)

fun OutboxEntity.toDomain(): NotificationOutboxEntry = NotificationOutboxEntry(
    outboxId = outboxId,
    signalId = signalId,
    channel = OutboxChannel.valueOf(channel),
    status = OutboxStatus.valueOf(status),
    reason = reason,
    createdAtUtc = createdAtUtc
)

/**
 * Persisted HTTP & rotation capture log per symbol/cut (ING-01 / ING-02).
 */
@Entity(tableName = "capture_traces")
data class CaptureTraceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampUtc: String,
    val cotDisplay: String,
    val symbol: String,
    val timeframe: String,
    val source: String,
    val httpStatus: Int?,
    val latencyMs: Long,
    val candlesReceived: Int,
    val closedCount: Int,
    val reasonCode: String,
    val detail: String
)

/**
 * Persisted FX indicative daily reference quotes (Frankfurter / ECB — explicitly NOT M5 CFD).
 */
@Entity(tableName = "fx_reference_rates")
data class FxReferenceRateEntity(
    @PrimaryKey val symbol: String,
    val rate: Double,
    val referenceDate: String,
    val source: String,
    val fetchedAtUtc: String
)

/**
 * Persisted live & reference SignalFolios so history survives app restarts without overwriting.
 */
@Entity(tableName = "signal_folios")
data class SignalFolioEntity(
    @PrimaryKey val signalId: String,
    val episodeId: String,
    val symbol: String,
    val basket: String,
    val strategyName: String,
    val engineId: Int,
    val direction: String,
    val sessionName: String,
    val cotDisplayTime: String,
    val validityLabel: String,
    val horizonLabel: String,
    val rankLive: Int?,
    val rankAtEmission: Int?,
    val rankExclusionReason: String?,
    val governanceState: String,
    val confidenceBand: String,
    val outcomeLight: String,
    val outcomeDetail: String,
    val lateRecoveryNote: String?,
    val sourceLabel: String,
    val isActive: Boolean,
    val isWithinLastSix: Boolean,
    val isNonViableOrNoEval: Boolean,
    val isLiveCaptured: Boolean,
    val barsJson: String,
    val annotationJson: String,
    val createdAtUtc: String
)

fun SignalFolio.toEntity(isLiveCaptured: Boolean, createdAtUtc: String): SignalFolioEntity {
    val barsArr = JSONArray()
    bars.forEach { b ->
        barsArr.put(
            JSONObject().apply {
                put("symbol", b.symbol)
                put("basket", b.basket.name)
                put("timeframe", b.timeframe.name)
                put("openTimeUtc", b.openTimeUtc)
                put("closeTimeUtc", b.closeTimeUtc)
                put("open", b.open)
                put("high", b.high)
                put("low", b.low)
                put("close", b.close)
                put("volume", b.volume)
                put("isClosed", b.isClosed)
                put("source", b.source)
                put("ingestedAtUtc", b.ingestedAtUtc)
            }
        )
    }
    val annObj = JSONObject().apply {
        put("floorPrice", annotation.floorPrice)
        put("ceilingPrice", annotation.ceilingPrice)
        put("entryRefPrice", annotation.entryRefPrice)
        put("invalidationPrice", annotation.invalidationPrice)
        put("anchorBarIndex", annotation.anchorBarIndex)
        put("confirmationBarIndex", annotation.confirmationBarIndex ?: JSONObject.NULL)
        put("ruleSummary", annotation.ruleSummary)
        put("levelsExplanation", annotation.levelsExplanation)
    }
    return SignalFolioEntity(
        signalId = signalId,
        episodeId = episodeId,
        symbol = symbol,
        basket = basket.name,
        strategyName = strategyName,
        engineId = engineId,
        direction = direction.name,
        sessionName = sessionName,
        cotDisplayTime = cotDisplayTime,
        validityLabel = validityLabel,
        horizonLabel = horizonLabel,
        rankLive = rankLive,
        rankAtEmission = rankAtEmission,
        rankExclusionReason = rankExclusionReason,
        governanceState = governanceState.name,
        confidenceBand = confidenceBand.name,
        outcomeLight = outcomeLight.name,
        outcomeDetail = outcomeDetail,
        lateRecoveryNote = lateRecoveryNote,
        sourceLabel = sourceLabel,
        isActive = isActive,
        isWithinLastSix = isWithinLastSix,
        isNonViableOrNoEval = isNonViableOrNoEval,
        isLiveCaptured = isLiveCaptured,
        barsJson = barsArr.toString(),
        annotationJson = annObj.toString(),
        createdAtUtc = createdAtUtc
    )
}

fun SignalFolioEntity.toDomain(): SignalFolio {
    val parsedBars = mutableListOf<MarketBar>()
    val barsArr = JSONArray(barsJson)
    for (i in 0 until barsArr.length()) {
        val o = barsArr.getJSONObject(i)
        parsedBars.add(
            MarketBar(
                symbol = o.getString("symbol"),
                basket = BasketBlock.valueOf(o.getString("basket")),
                timeframe = Timeframe.valueOf(o.getString("timeframe")),
                openTimeUtc = o.getString("openTimeUtc"),
                closeTimeUtc = o.getString("closeTimeUtc"),
                open = o.getDouble("open"),
                high = o.getDouble("high"),
                low = o.getDouble("low"),
                close = o.getDouble("close"),
                volume = o.getDouble("volume"),
                isClosed = o.getBoolean("isClosed"),
                source = o.getString("source"),
                ingestedAtUtc = o.getString("ingestedAtUtc")
            )
        )
    }
    val a = JSONObject(annotationJson)
    val confIdx = if (a.isNull("confirmationBarIndex")) null else a.getInt("confirmationBarIndex")
    val ann = ChartAnnotation(
        floorPrice = a.getDouble("floorPrice"),
        ceilingPrice = a.getDouble("ceilingPrice"),
        entryRefPrice = a.getDouble("entryRefPrice"),
        invalidationPrice = a.getDouble("invalidationPrice"),
        anchorBarIndex = a.getInt("anchorBarIndex"),
        confirmationBarIndex = confIdx,
        ruleSummary = a.getString("ruleSummary"),
        levelsExplanation = a.getString("levelsExplanation")
    )
    return SignalFolio(
        signalId = signalId,
        episodeId = episodeId,
        symbol = symbol,
        basket = BasketBlock.valueOf(basket),
        strategyName = strategyName,
        engineId = engineId,
        direction = SignalDirection.valueOf(direction),
        sessionName = sessionName,
        cotDisplayTime = cotDisplayTime,
        validityLabel = validityLabel,
        horizonLabel = horizonLabel,
        rankLive = rankLive,
        rankAtEmission = rankAtEmission,
        rankExclusionReason = rankExclusionReason,
        governanceState = GovernanceState.valueOf(governanceState),
        confidenceBand = ConfidenceBand.valueOf(confidenceBand),
        outcomeLight = OutcomeTrafficLight.valueOf(outcomeLight),
        outcomeDetail = outcomeDetail,
        lateRecoveryNote = lateRecoveryNote,
        sourceLabel = sourceLabel,
        isActive = isActive,
        isWithinLastSix = isWithinLastSix,
        isNonViableOrNoEval = isNonViableOrNoEval,
        bars = parsedBars,
        annotation = ann
    )
}

/**
 * Pillar 4 — User-supplied operation & cashflow journal (strictly separates Real / Demo / Sim / Deposit / Withdrawal).
 */
@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountType: String, // JournalAccountType.name
    val symbol: String,
    val direction: String, // LONG / SHORT / CASHFLOW
    val strategyTag: String,
    val sessionTag: String,
    val entryPrice: Double?,
    val exitPrice: Double?,
    val grossPnlUsd: Double,
    val feesUsd: Double,
    val netPnlUsd: Double,
    val radarAdvised: Boolean,
    val priceHitTarget: Boolean,
    val riskRespected: Boolean,
    val notes: String,
    val timestampUtc: String
)

/**
 * Pillar 2 — Nueve Días (3+3+3) Observer & Structural Volatility / Bubble-Panic study tracker.
 * Kept strictly separated from intraday alert firing.
 */
@Entity(tableName = "nine_day_studies")
data class NineDayStudyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val symbol: String,
    val hypothesis: String,
    val phase: String, // NineDayPhase.name
    val daysCompleted: Int,
    val verdict: String, // NineDayVerdict.name
    val structuralNotes: String,
    val updatedAtUtc: String
)
