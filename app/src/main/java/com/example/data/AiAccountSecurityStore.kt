package com.example.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

data class AiAccessSecurityState(
    val ownerEmail: String = AiAccountSecurityStore.DEFAULT_OWNER_EMAIL,
    val hasPersonalGeminiKey: Boolean = false,
    val maskedPersonalKey: String = "",
    val passwordProtectionEnabled: Boolean = false,
    val hasPasswordConfigured: Boolean = false,
    val isUnlockedThisSession: Boolean = true
)

/**
 * Local on-device security & personal Gemini account settings store:
 * - Never hardcodes API keys or passwords.
 * - Stores an optional user-entered personal Gemini API key privately in MODE_PRIVATE SharedPreferences
 *   so GitHub-compiled APKs work seamlessly with the owner's paid Google/Gemini account across updates.
 * - Stores optional third-party access password strictly as salted SHA-256 hash (16-byte SecureRandom salt)
 *   verified in constant time, and requires confirming the registered owner email (sirlegoles@gmail.com)
 *   to create or modify the password.
 */
class AiAccountSecurityStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readState(sessionUnlocked: Boolean): AiAccessSecurityState {
        val ownerEmail = prefs.getString(KEY_OWNER_EMAIL, DEFAULT_OWNER_EMAIL)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_OWNER_EMAIL
        val apiKey = prefs.getString(KEY_PERSONAL_GEMINI_KEY, "").orEmpty().trim()
        val hasHash = !prefs.getString(KEY_PASSWORD_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PASSWORD_SALT, null).isNullOrBlank()
        val lockEnabled = prefs.getBoolean(KEY_PASSWORD_LOCK_ENABLED, false) && hasHash
        return AiAccessSecurityState(
            ownerEmail = ownerEmail,
            hasPersonalGeminiKey = apiKey.isNotBlank(),
            maskedPersonalKey = maskKey(apiKey),
            passwordProtectionEnabled = lockEnabled,
            hasPasswordConfigured = hasHash,
            isUnlockedThisSession = !lockEnabled || sessionUnlocked
        )
    }

    fun getPersonalGeminiKey(): String? {
        return prefs.getString(KEY_PERSONAL_GEMINI_KEY, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun savePersonalGeminiKey(rawKey: String): Result<String> {
        val cleaned = rawKey.trim()
        if (cleaned.length < 20 || cleaned.contains(" ") || cleaned.contains("\n")) {
            return Result.failure(
                IllegalArgumentException("La clave no tiene un formato válido. Cópiala completa desde Google AI Studio sin espacios.")
            )
        }
        prefs.edit().putString(KEY_PERSONAL_GEMINI_KEY, cleaned).commit()
        return Result.success("Cuenta Gemini vinculada localmente en este celular (${maskKey(cleaned)}).")
    }

    fun clearPersonalGeminiKey() {
        prefs.edit().remove(KEY_PERSONAL_GEMINI_KEY).commit()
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

    /**
     * Creates or rotates the third-party access password after verifying the registered owner email.
     */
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
                IllegalArgumentException("El correo no coincide con la cuenta titular registrada ($registeredEmail).")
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

        /**
         * Pure-JVM iterated salted SHA-256 key derivation for local device lock verification.
         */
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
