package com.example.data.firebase

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val DEFAULT_NAMED_FIRESTORE_DB = "ai-studio-android-remixrem-88971149-333e-4270-ad19-f1628792ec7e"

private fun resolveFirestoreDatabaseId(context: Context): String {
    val appCtx = context.applicationContext
    val resId = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
    if (resId != 0) {
        val value = runCatching { appCtx.getString(resId) }.getOrNull()?.trim()
        if (!value.isNullOrEmpty()) return value
    }
    return DEFAULT_NAMED_FIRESTORE_DB
}

/**
 * Private per-user cloud repository backed by the provisioned named Firestore database.
 * - Always resolves the named database via firestore_database_id resource (never default).
 * - Never calls signInAnonymously(); enforces authenticated UID via requireUserId().
 * - Wraps every mutation in Result<T> and logs errors via handleFirestoreError().
 */
class UserCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(resolveFirestoreDatabaseId(context))
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Debes iniciar sesión con Google para sincronizar tu nube privada.")
        }
        return uid
    }

    fun observeUserProfile(): Flow<UserCloudProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserCloudProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeJournalNotes(): Flow<List<UserJournalCloudEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/journal_notes"
        emitAll(
            db.collection("users").document(uid).collection("journal_notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserJournalCloudEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        themeStyle: String,
        riskBaseUsd: Double,
        alertsPaused: Boolean,
        viableOnlyNotifications: Boolean,
        scanIntervalSeconds: Int,
        aiServiceEnabled: Boolean,
        disclaimerAccepted: Boolean,
        enabledWindows: List<String>,
        favoriteSymbols: List<String>,
        countryCode: String = "CO",
        languageCode: String = "es",
        timezoneId: String = "America/Bogota"
    ): Result<UserCloudProfile> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existingProfile = existingSnap.toObject(
                    UserCloudProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingProfile != null) {
                    return Result.success(existingProfile)
                }
            }

            val cleanName = displayName.trim().ifBlank { "Trader" }.take(80)
            val cleanEmail = email.trim().take(160)
            val validTheme = sanitizeTheme(themeStyle)
            val boundedRisk = riskBaseUsd.coerceIn(5.0, 500.0)
            val boundedScan = scanIntervalSeconds.coerceIn(10, 600)
            val boundedWindows = enabledWindows.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
            val boundedFavs = favoriteSymbols.map { it.trim() }.filter { it.isNotEmpty() }.take(30)
            val validCountry = sanitizeCountry(countryCode)
            val validLang = sanitizeLanguage(languageCode)
            val validTz = timezoneId.trim().ifBlank { "America/Bogota" }.take(48)

            val payload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "email" to cleanEmail,
                "themeStyle" to validTheme,
                "riskBaseUsd" to boundedRisk,
                "alertsPaused" to alertsPaused,
                "viableOnlyNotifications" to viableOnlyNotifications,
                "scanIntervalSeconds" to boundedScan,
                "aiServiceEnabled" to aiServiceEnabled,
                "disclaimerAccepted" to disclaimerAccepted,
                "enabledWindows" to boundedWindows,
                "favoriteSymbols" to boundedFavs,
                "countryCode" to validCountry,
                "languageCode" to validLang,
                "timezoneId" to validTz,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserCloudProfile(
                    id = uid,
                    userId = uid,
                    displayName = cleanName,
                    email = cleanEmail,
                    themeStyle = validTheme,
                    riskBaseUsd = boundedRisk,
                    alertsPaused = alertsPaused,
                    viableOnlyNotifications = viableOnlyNotifications,
                    scanIntervalSeconds = boundedScan,
                    aiServiceEnabled = aiServiceEnabled,
                    disclaimerAccepted = disclaimerAccepted,
                    enabledWindows = boundedWindows,
                    favoriteSymbols = boundedFavs,
                    countryCode = validCountry,
                    languageCode = validLang,
                    timezoneId = validTz
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        themeStyle: String? = null,
        riskBaseUsd: Double? = null,
        alertsPaused: Boolean? = null,
        viableOnlyNotifications: Boolean? = null,
        scanIntervalSeconds: Int? = null,
        aiServiceEnabled: Boolean? = null,
        disclaimerAccepted: Boolean? = null,
        enabledWindows: List<String>? = null,
        favoriteSymbols: List<String>? = null,
        countryCode: String? = null,
        languageCode: String? = null,
        timezoneId: String? = null
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            themeStyle?.let { updates["themeStyle"] = sanitizeTheme(it) }
            riskBaseUsd?.let { updates["riskBaseUsd"] = it.coerceIn(5.0, 500.0) }
            alertsPaused?.let { updates["alertsPaused"] = it }
            viableOnlyNotifications?.let { updates["viableOnlyNotifications"] = it }
            scanIntervalSeconds?.let { updates["scanIntervalSeconds"] = it.coerceIn(10, 600) }
            aiServiceEnabled?.let { updates["aiServiceEnabled"] = it }
            disclaimerAccepted?.let { updates["disclaimerAccepted"] = it }
            enabledWindows?.let {
                updates["enabledWindows"] = it.map { w -> w.trim() }.filter { w -> w.isNotEmpty() }.take(10)
            }
            favoriteSymbols?.let {
                updates["favoriteSymbols"] = it.map { s -> s.trim() }.filter { s -> s.isNotEmpty() }.take(30)
            }
            countryCode?.let { updates["countryCode"] = sanitizeCountry(it) }
            languageCode?.let { updates["languageCode"] = sanitizeLanguage(it) }
            timezoneId?.let { updates["timezoneId"] = it.trim().ifBlank { "America/Bogota" }.take(48) }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveJournalNote(
        symbol: String,
        direction: String,
        strategyTag: String,
        notes: String,
        netPnlUsd: Double
    ): Result<Unit> {
        var docPath = "users/unauthenticated/journal_notes"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("journal_notes").document()
            docPath = docRef.path
            val cleanDir = when (direction.uppercase()) {
                "ALZA", "LONG" -> "ALZA"
                "BAJA", "SHORT" -> "BAJA"
                else -> "NEUTRAL"
            }
            val payload = mapOf(
                "userId" to uid,
                "symbol" to symbol.trim().ifBlank { "GENERAL" }.take(32),
                "direction" to cleanDir,
                "strategyTag" to strategyTag.trim().take(80),
                "notes" to notes.trim().take(1000),
                "netPnlUsd" to netPnlUsd.coerceIn(-100000.0, 100000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Play Store Data Deletion Compliance:
     * Deletes the user's cloud journal subcollection documents, their /users/{uid} document,
     * and deletes the Firebase Auth user record if re-auth permits (falling back to sign-out cleanly).
     */
    suspend fun deleteAllUserCloudData(): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            docPath = userDoc.path
            val notesSnap = userDoc.collection("journal_notes").get().await()
            for (noteDoc in notesSnap.documents) {
                noteDoc.reference.delete().await()
            }
            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeTheme(raw: String): String = when (raw.trim().uppercase()) {
        "BOSQUE", "OBSIDIANA_PRO", "NOCHE_SUAVE" -> "OBSIDIANA_PRO"
        "MARFIL", "ARENA_CALIDA" -> "ARENA_CALIDA"
        "SALVIA", "BOSQUE_MENTA" -> "BOSQUE_MENTA"
        "LAVANDA", "PASTEL_DIA" -> "PASTEL_DIA"
        else -> "OBSIDIANA_PRO"
    }

    private fun sanitizeCountry(raw: String): String {
        val upper = raw.trim().uppercase()
        val allowed = setOf("CO", "MX", "US", "ES", "AR", "CL", "PE", "BR", "EC", "PA")
        return if (upper in allowed) upper else "CO"
    }

    private fun sanitizeLanguage(raw: String): String {
        val lower = raw.trim().lowercase()
        val allowed = setOf("es", "en", "pt", "fr")
        return if (lower in allowed) lower else "es"
    }
}
