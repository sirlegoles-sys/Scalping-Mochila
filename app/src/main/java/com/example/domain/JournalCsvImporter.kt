package com.example.domain

import com.example.data.JournalAccountType
import com.example.data.local.JournalEntryEntity
import java.security.MessageDigest

data class CsvPreviewRow(
    val dedupeKey: String,
    val isDuplicate: Boolean,
    val entry: JournalEntryEntity,
    val rawLine: String,
    val currency: String
)

data class CsvImportPreview(
    val rows: List<CsvPreviewRow>,
    val validCount: Int,
    val duplicateCount: Int,
    val skippedLines: Int,
    val isSyntheticFixture: Boolean
)

/**
 * PDF p.2: Private CSV/TSV dry-run importer for the Financial Journal.
 * Always produces a read-only preview BEFORE any write to SQLite:
 * - Preserves date/zone & currency
 * - Deduplicates deterministically against existing rows + within batch
 * - Separates trades from deposits/withdrawals and Real/Demo/Sim
 * - Includes clearly labelled synthetic fixture for testing without private XTB exports
 */
object JournalCsvImporter {

    val syntheticTestFixtureCsv: String = """
        timestamp_utc,account_type,symbol,direction,gross_usd,fees_usd,currency,strategy,notes
        2026-12-18T14:00:00Z,DEPOSITO,USD,CASHFLOW,100.00,0.00,USD,Deposito,FIXTURE SINTETICO (no XTB real)
        2026-12-18T15:15:00Z,REAL,BTC/USD,LONG,6.50,0.60,USD,Tendencia #4,FIXTURE SINTETICO (no XTB real)
        2026-12-18T16:10:00Z,DEMO,EUR/USD,SHORT,3.20,0.20,USD,Ruptura #2,FIXTURE SINTETICO (no XTB real)
        2026-12-18T15:15:00Z,REAL,BTC/USD,LONG,6.50,0.60,USD,Tendencia #4,DUPLICADO INTENCIONAL (dedupe)
    """.trimIndent()

    fun buildPreview(
        rawText: String,
        existingEntries: List<JournalEntryEntity>,
        isSyntheticFixture: Boolean = false
    ): CsvImportPreview {
        val existingKeys = existingEntries.map { e ->
            computeKey(e.timestampUtc, e.accountType, e.symbol, e.direction, e.grossPnlUsd, e.feesUsd)
        }.toMutableSet()

        val lines = rawText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()

        val previewRows = mutableListOf<CsvPreviewRow>()
        var skipped = 0

        lines.forEachIndexed { idx, line ->
            // Skip header row
            if (idx == 0 && (line.contains("timestamp", ignoreCase = true) || line.contains("symbol", ignoreCase = true))) {
                return@forEachIndexed
            }
            val delimiter = if (line.contains('\t')) '\t' else if (line.contains(';')) ';' else ','
            val cols = line.split(delimiter).map { it.trim() }
            if (cols.size < 5) {
                skipped++
                return@forEachIndexed
            }

            val ts = cols[0].ifBlank { SessionCalendar.formatUtcIso(System.currentTimeMillis()) }
            val acct = runCatching { JournalAccountType.valueOf(cols[1].uppercase()) }
                .getOrElse {
                    when {
                        cols[1].contains("DEP", ignoreCase = true) -> JournalAccountType.DEPOSITO
                        cols[1].contains("RET", ignoreCase = true) || cols[1].contains("WITH", ignoreCase = true) -> JournalAccountType.RETIRO
                        cols[1].contains("DEMO", ignoreCase = true) -> JournalAccountType.DEMO
                        cols[1].contains("SIM", ignoreCase = true) -> JournalAccountType.SIMULACION
                        else -> JournalAccountType.REAL
                    }
                }
            val isCash = acct == JournalAccountType.DEPOSITO || acct == JournalAccountType.RETIRO
            val symbol = cols[2].uppercase().ifBlank { if (isCash) "USD" else "SIN_SIMBOLO" }
            val dir = if (isCash) "CASHFLOW" else cols[3].uppercase().ifBlank { "LONG" }
            val gross = cols[4].replace(",", ".").toDoubleOrNull()
            if (gross == null) {
                skipped++
                return@forEachIndexed
            }
            val fees = cols.getOrNull(5)?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
            val currency = cols.getOrNull(6)?.uppercase()?.ifBlank { "USD" } ?: "USD"
            val strategy = cols.getOrNull(7)?.ifBlank { if (isCash) acct.label else "Importado CSV" } ?: "Importado CSV"
            val notes = cols.getOrNull(8).orEmpty()
            val signedGross = if (acct == JournalAccountType.RETIRO) -kotlin.math.abs(gross) else gross

            val key = computeKey(ts, acct.name, symbol, dir, signedGross, fees)
            val dup = !existingKeys.add(key)

            val entry = JournalEntryEntity(
                accountType = acct.name,
                symbol = symbol,
                direction = dir,
                strategyTag = strategy,
                sessionTag = "CSV ($currency)",
                entryPrice = null,
                exitPrice = null,
                grossPnlUsd = signedGross,
                feesUsd = fees,
                netPnlUsd = if (isCash) signedGross else signedGross - fees,
                radarAdvised = false,
                priceHitTarget = false,
                riskRespected = true,
                notes = if (isSyntheticFixture) "[SINTÉTICO] $notes" else notes,
                timestampUtc = ts
            )
            previewRows.add(
                CsvPreviewRow(
                    dedupeKey = key,
                    isDuplicate = dup,
                    entry = entry,
                    rawLine = line,
                    currency = currency
                )
            )
        }

        val valid = previewRows.count { !it.isDuplicate }
        val dups = previewRows.count { it.isDuplicate }
        return CsvImportPreview(
            rows = previewRows,
            validCount = valid,
            duplicateCount = dups,
            skippedLines = skipped,
            isSyntheticFixture = isSyntheticFixture
        )
    }

    private fun computeKey(
        ts: String,
        acct: String,
        sym: String,
        dir: String,
        gross: Double,
        fees: Double
    ): String {
        val raw = "$ts|$acct|$sym|$dir|${"%.4f".format(java.util.Locale.US, gross)}|${"%.4f".format(java.util.Locale.US, fees)}"
        return MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(16)
    }
}
