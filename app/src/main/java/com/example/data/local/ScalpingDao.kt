package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScalpingDao {

    // Asset Policies
    @Query("SELECT * FROM asset_policies ORDER BY basket ASC, symbol ASC")
    fun observePolicies(): Flow<List<AssetPolicyEntity>>

    @Query("SELECT COUNT(*) FROM asset_policies")
    suspend fun countPolicies(): Int

    @Query("SELECT * FROM asset_policies")
    suspend fun getAllPolicies(): List<AssetPolicyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicies(policies: List<AssetPolicyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicy(policy: AssetPolicyEntity)

    @Query("DELETE FROM asset_policies WHERE symbol = :symbol")
    suspend fun deletePolicyBySymbol(symbol: String)

    // Market Bars (idempotent insert: ignores duplicates so original first read is preserved!)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBarsIgnoreDuplicates(bars: List<MarketBarEntity>)

    @Query("SELECT * FROM market_bars WHERE symbol = :symbol AND timeframe = :timeframe ORDER BY openTimeUtc DESC LIMIT :limit")
    suspend fun getRecentBars(symbol: String, timeframe: String, limit: Int): List<MarketBarEntity>

    @Query("SELECT DISTINCT symbol FROM market_bars WHERE timeframe = 'M5' AND isClosed = 1 ORDER BY symbol ASC")
    suspend fun getSymbolsWithStoredM5(): List<String>

    @Query("SELECT * FROM (SELECT * FROM market_bars WHERE symbol = :symbol AND timeframe = 'M5' AND isClosed = 1 ORDER BY openTimeUtc DESC LIMIT 160) ORDER BY openTimeUtc ASC")
    suspend fun getClosedM5Asc(symbol: String): List<MarketBarEntity>

    @Query("DELETE FROM market_bars WHERE rowid NOT IN (SELECT rowid FROM market_bars ORDER BY openTimeUtc DESC LIMIT 6000)")
    suspend fun trimOldBars()

    @Query("SELECT COUNT(*) FROM market_bars")
    fun observeTotalBarsCount(): Flow<Int>

    // Episodes (deterministic SHA-256 episode_id)
    @Query("SELECT * FROM episodes ORDER BY anchorTimeUtc DESC LIMIT 100")
    fun observeEpisodes(): Flow<List<EpisodeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpisodeIgnoreDuplicate(episode: EpisodeEntity): Long

    @Query("SELECT * FROM episodes ORDER BY anchorTimeUtc DESC")
    suspend fun getAllEpisodes(): List<EpisodeEntity>

    // Notification Outbox
    @Query("SELECT * FROM notification_outbox ORDER BY createdAtUtc DESC LIMIT 100")
    fun observeOutbox(): Flow<List<OutboxEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOutboxIgnoreDuplicate(entry: OutboxEntity): Long

    @Query("SELECT * FROM notification_outbox ORDER BY createdAtUtc DESC")
    suspend fun getAllOutbox(): List<OutboxEntity>

    @Query("UPDATE notification_outbox SET status = :status, acceptedByOsAtUtc = :acceptedAtUtc, shownInAndroid = :shown, reason = :reason WHERE outboxId = :outboxId")
    suspend fun updateOutboxReceipt(
        outboxId: String,
        status: String,
        acceptedAtUtc: String?,
        shown: Boolean,
        reason: String
    )

    // Capture Traces (HTTP 200/400/404 audit trail)
    @Query("SELECT * FROM capture_traces ORDER BY id DESC LIMIT 120")
    fun observeCaptureTraces(): Flow<List<CaptureTraceEntity>>

    @Insert
    suspend fun insertCaptureTrace(trace: CaptureTraceEntity)

    @Query("DELETE FROM capture_traces WHERE id NOT IN (SELECT id FROM capture_traces ORDER BY id DESC LIMIT 400)")
    suspend fun trimOldTraces()

    @Query("SELECT * FROM capture_traces ORDER BY id DESC LIMIT 400")
    suspend fun getAllCaptureTraces(): List<CaptureTraceEntity>

    // FX Indicative Reference Rates
    @Query("SELECT * FROM fx_reference_rates ORDER BY symbol ASC")
    fun observeFxRates(): Flow<List<FxReferenceRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFxRates(rates: List<FxReferenceRateEntity>)

    @Query("SELECT * FROM fx_reference_rates ORDER BY symbol ASC")
    suspend fun getAllFxRates(): List<FxReferenceRateEntity>

    // Signal Folios (persisted live + reference — full historical inventory up to 5000 so no alert is silently dropped)
    @Query("SELECT * FROM signal_folios ORDER BY isLiveCaptured DESC, createdAtUtc DESC, signalId ASC LIMIT 5000")
    fun observeAllFolios(): Flow<List<SignalFolioEntity>>

    @Query("SELECT * FROM signal_folios WHERE isLiveCaptured = 1 ORDER BY createdAtUtc DESC LIMIT 5000")
    suspend fun getLiveFolios(): List<SignalFolioEntity>

    @Query("SELECT * FROM signal_folios ORDER BY isLiveCaptured DESC, createdAtUtc DESC, signalId ASC LIMIT 5000")
    suspend fun getAllFolios(): List<SignalFolioEntity>

    @Query("DELETE FROM signal_folios WHERE isLiveCaptured = 1 AND isActive = 0 AND signalId NOT IN (SELECT signalId FROM signal_folios WHERE isLiveCaptured = 1 ORDER BY createdAtUtc DESC LIMIT 5000)")
    suspend fun trimOldLiveFolios()

    @Query("SELECT COUNT(*) FROM signal_folios WHERE isLiveCaptured = 0")
    suspend fun countReferenceFolios(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFoliosIgnoreDuplicates(folios: List<SignalFolioEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFolioIgnoreDuplicate(folio: SignalFolioEntity): Long

    @Query("UPDATE signal_folios SET outcomeLight = :light, outcomeDetail = :detail, lateRecoveryNote = :lateNote, validityLabel = :validity, isNonViableOrNoEval = :isNoEval WHERE signalId = :signalId AND isLiveCaptured = 1")
    suspend fun updateLiveFolioOutcome(
        signalId: String,
        light: String,
        detail: String,
        lateNote: String?,
        validity: String,
        isNoEval: Boolean
    )

    @Query("SELECT * FROM signal_folios WHERE isLiveCaptured = 1 AND symbol = :symbol AND isActive = 1 AND outcomeLight != 'ROJO' ORDER BY createdAtUtc DESC LIMIT 1")
    suspend fun findActiveLiveFolioBySymbol(symbol: String): SignalFolioEntity?

    @Query("UPDATE signal_folios SET strategyName = :strategyName, cotDisplayTime = :cotDisplayTime, rankLive = :rankLive, outcomeDetail = :outcomeDetail, annotationJson = :annotationJson WHERE signalId = :signalId AND isLiveCaptured = 1")
    suspend fun ratifyLiveFolio(
        signalId: String,
        strategyName: String,
        cotDisplayTime: String,
        rankLive: Int,
        outcomeDetail: String,
        annotationJson: String
    )

    @Query("UPDATE signal_folios SET isActive = 0 WHERE isLiveCaptured = 1 AND symbol = :symbol AND direction != :currentDirection AND isActive = 1")
    suspend fun deactivateOppositeDirectionLiveFolios(
        symbol: String,
        currentDirection: String
    )

    @Query("UPDATE signal_folios SET isActive = 0 WHERE signalId = :signalId AND isLiveCaptured = 1")
    suspend fun deactivateLiveFolioById(signalId: String)

    // Pillar 4 — Financial Journal Entries
    @Query("SELECT * FROM journal_entries ORDER BY timestampUtc DESC, id DESC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY timestampUtc DESC, id DESC")
    suspend fun getAllJournalEntries(): List<JournalEntryEntity>

    @Insert
    suspend fun insertJournalEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteJournalEntry(id: Long)

    // Pillar 2 — Nueve Días (3+3+3) Observer Studies
    @Query("SELECT * FROM nine_day_studies ORDER BY updatedAtUtc DESC, id DESC")
    fun observeNineDayStudies(): Flow<List<NineDayStudyEntity>>

    @Query("SELECT * FROM nine_day_studies ORDER BY updatedAtUtc DESC, id DESC")
    suspend fun getAllNineDayStudies(): List<NineDayStudyEntity>

    @Insert
    suspend fun insertNineDayStudy(study: NineDayStudyEntity)

    @Query("UPDATE nine_day_studies SET daysCompleted = :days, phase = :phase, verdict = :verdict, updatedAtUtc = :updatedAtUtc WHERE id = :id")
    suspend fun updateNineDayStudyProgress(
        id: Long,
        days: Int,
        phase: String,
        verdict: String,
        updatedAtUtc: String
    )

    @Query("DELETE FROM nine_day_studies WHERE id = :id")
    suspend fun deleteNineDayStudy(id: Long)
}
