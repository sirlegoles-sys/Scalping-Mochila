package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AssetPolicyEntity::class,
        MarketBarEntity::class,
        EpisodeEntity::class,
        OutboxEntity::class,
        CaptureTraceEntity::class,
        FxReferenceRateEntity::class,
        SignalFolioEntity::class,
        JournalEntryEntity::class,
        NineDayStudyEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ScalpingDatabase : RoomDatabase() {
    abstract fun dao(): ScalpingDao

    companion object {
        @Volatile
        private var INSTANCE: ScalpingDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journal_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `accountType` TEXT NOT NULL,
                        `symbol` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `strategyTag` TEXT NOT NULL,
                        `sessionTag` TEXT NOT NULL,
                        `entryPrice` REAL,
                        `exitPrice` REAL,
                        `grossPnlUsd` REAL NOT NULL,
                        `feesUsd` REAL NOT NULL,
                        `netPnlUsd` REAL NOT NULL,
                        `radarAdvised` INTEGER NOT NULL,
                        `priceHitTarget` INTEGER NOT NULL,
                        `riskRespected` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestampUtc` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nine_day_studies` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `symbol` TEXT NOT NULL,
                        `hypothesis` TEXT NOT NULL,
                        `phase` TEXT NOT NULL,
                        `daysCompleted` INTEGER NOT NULL,
                        `verdict` TEXT NOT NULL,
                        `structuralNotes` TEXT NOT NULL,
                        `updatedAtUtc` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ScalpingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScalpingDatabase::class.java,
                    "scalping_mochila_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
