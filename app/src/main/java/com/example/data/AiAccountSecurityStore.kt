package com.example.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

data class AiAccessSecurityState(
    val ownerEmail: String = AiAccountSecurityStore.DEFAULT_OWNER_EMAIL,
    val aiServiceEnabled: Boolean = true,
    val hasPersonalGeminiKey: Boolean = false,
    val maskedPersonalKey: String = "",
    val passwordProtectionEnabled: Boolean = false,
    val hasPasswordConfigured: Boolean = false,
    val isUnlockedThisSession: Boolean = true
)

/**
 * Local on-device security & per-user Gemini API key settings store:
 * - Never hardcodes API keys or passwords.
 * - Lets each signed-in user toggle the AI consultant ON/OFF and link their own Google AI Studio API key
 *   privately in MODE_PRIVATE SharedPreferences on their device.
 * - Optional third-party access password is stored strictly as an iterated salted SHA-256 hash.
 */
class AiAccountSecurityStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readState(sessionUnlocked: Boolean, activeUserEmail: String? = null): AiAccessSecurityState {
        val persistedEmail = prefs.getString(KEY_OWNER_EMAIL, null)?.trim()?.takeIf { it.isNotBlank() }
        val ownerEmail = activeUserEmail?.trim()?.takeIf { it.isNotBlank() }
            ?: persistedEmail
            ?: DEFAULT_OWNER_EMAIL
        val aiEnabled = prefs.getBoolean(KEY_AI_SERVICE_ENABLED, true)
        val apiKey = prefs.getString(KEY_PERSONAL_GEMINI_KEY, "").orEmpty().trim()
        val hasHash = !prefs.getString(KEY_PASSWORD_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PASSWORD_SALT, null).isNullOrBlank()
        val lockEnabled = prefs.getBoolean(KEY_PASSWORD_LOCK_ENABLED, false) && hasHash
        return AiAccessSecurityState(
            ownerEmail = ownerEmail,
            aiServiceEnabled = aiEnabled,
            hasPersonalGeminiKey = apiKey.isNotBlank(),
            maskedPersonalKey = maskKey(apiKey),
            passwordProtectionEnabled = lockEnabled,
            hasPasswordConfigured = hasHash,
            isUnlockedThisSession = !lockEnabled || sessionUnlocked
        )
    }

    fun updateActiveUserEmail(email: String?) {
        val clean = email?.trim()?.takeIf { it.isNotBlank() } ?: return
        prefs.edit().putString(KEY_OWNER_EMAIL, clean).commit()
    }

    fun setAiServiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_SERVICE_ENABLED, enabled).commit()
    }

    fun getPersonalGeminiKey(): String? {
        if (!prefs.getBoolean(KEY_AI_SERVICE_ENABLED, true)) return null
        return prefs.getString(KEY_PERSONAL_GEMINI_KEY, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun savePersonalGeminiKey(rawKey: String): Result<String> {
        val cleaned = rawKey.trim()
        if (cleaned.length < 20 || cleaned.contains(" ") || cleaned.contains("\n")) {
            return Result.failure(
                IllegalArgumentException("La clave no tiene un formato válido. Cópiala completa desde Google AI Studio sin espacios.")
            )
        }
        prefs.edit()
            .putString(KEY_PERSONAL_GEMINI_KEY, cleaned)
            .putBoolean(KEY_AI_SERVICE_ENABLED, true)
            .commit()
        return Result.success("Tu clave personal de Gemini quedó vinculada localmente (${maskKey(cleaned)}).")
    }

    fun clearPersonalGeminiKey() {
        prefs.edit().remove(KEY_PERSONAL_GEMINI_KEY).commit()
    }

    fun clearAllLocalAiData() {
        prefs.edit().clear().commit()
    }

    fun setPasswordLockEnabled(enabled: Boolean): Result<Unit> {
        val hasHash = !prefs.getString(KEY_PASSWORD_HASH, null).isNullOrBlank()
        if (enabled && !hasHash) {
            return Result.failure(
                IllegalStateException("Primero crea una contraseña confirmando tu correo registrado.")
            )
        }
        prefs.edit().putBoolean(KEY_PASSWORD_LOCK_ENABLED, enabled).commit()
        return Result.success(Unit)
    }

    fun setOrUpdatePassword(
        confirmationEmail: String,
        newPassword: String
    ): Result<String> {
        val registeredEmail = prefs.getString(KEY_OWNER_EMAIL, DEFAULT_OWNER_EMAIL)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_OWNER_EMAIL

        if (!confirmationEmail.trim().equals(registeredEmail, ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("El correo no coincide con la cuenta activa ($registeredEmail).")
            )
        }
        val cleanPwd = newPassword.trim()
        if (cleanPwd.length < 6) {
            return Result.failure(
                IllegalArgumentException("La contraseña debe tener al menos 6 caracteres.")
            )
        }
        val salt = generateSaltBytes()
        val hash = hashPasswordSha256(cleanPwd, salt)
        prefs.edit()
            .putString(KEY_PASSWORD_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PASSWORD_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .commit()
        return Result.success("Contraseña guardada de forma cifrada para $registeredEmail.")
    }

    fun verifyPassword(candidatePassword: String): Boolean {
        val saltB64 = prefs.getString(KEY_PASSWORD_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PASSWORD_HASH, null) ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        return verifyPasswordAgainstHash(candidatePassword.trim(), salt, expected)
    }

    companion object {
        const val DEFAULT_OWNER_EMAIL = "sirlegoles@gmail.com"
        const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/app/apikey"
        private const val PREFS_NAME = "scalping_ai_account_security_prefs"
        private const val KEY_OWNER_EMAIL = "owner_email"
        private const val KEY_AI_SERVICE_ENABLED = "ai_service_enabled"
        private const val KEY_PERSONAL_GEMINI_KEY = "personal_gemini_api_key"
        private const val KEY_PASSWORD_LOCK_ENABLED = "ai_password_lock_enabled"
        private const val KEY_PASSWORD_SALT = "ai_password_salt"
        private const val KEY_PASSWORD_HASH = "ai_password_hash"

        fun maskKey(key: String): String {
            if (key.length < 10) return if (key.isBlank()) "" else "••••"
            return "${key.take(6)}••••••${key.takeLast(4)}"
        }

        fun generateSaltBytes(): ByteArray {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return bytes
        }

        fun hashPasswordSha256(password: String, salt: ByteArray): ByteArray {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(salt)
            var digest = md.digest(password.toByteArray(Charsets.UTF_8))
            repeat(10_000) {
                md.reset()
                md.update(salt)
                digest = md.digest(digest)
            }
            return digest
        }

        fun verifyPasswordAgainstHash(candidate: String, salt: ByteArray, expectedHash: ByteArray): Boolean {
            if (candidate.isEmpty() || expectedHash.isEmpty()) return false
            val actual = hashPasswordSha256(candidate, salt)
            return MessageDigest.isEqual(actual, expectedHash)
        }
    }
}
