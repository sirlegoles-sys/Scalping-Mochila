package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserCloudProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Trader",
    val email: String = "",
    val themeStyle: String = "OBSIDIANA_PRO",
    val riskBaseUsd: Double = 10.0,
    val alertsPaused: Boolean = false,
    val viableOnlyNotifications: Boolean = true,
    val scanIntervalSeconds: Int = 30,
    val aiServiceEnabled: Boolean = true,
    val disclaimerAccepted: Boolean = true,
    val enabledWindows: List<String> = emptyList(),
    val favoriteSymbols: List<String> = emptyList(),
    val countryCode: String = "CO",
    val languageCode: String = "es",
    val timezoneId: String = "America/Bogota",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserJournalCloudEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val direction: String = "NEUTRAL",
    val strategyTag: String = "",
    val notes: String = "",
    val netPnlUsd: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
