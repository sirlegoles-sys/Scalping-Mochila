package com.example.data

import android.content.Context
import android.net.Uri
import com.example.domain.SessionCalendar
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class MembershipPlan(
    val code: String,
    val labelEs: String,
    val badgeEs: String,
    val priceTagEs: String
) {
    FREE("FREE", "Plan Gratis", "GRATIS", "$0 / mes"),
    PRO("PRO", "Plan Pro", "PRO", "Suscripción Pro");

    companion object {
        fun fromCode(raw: String?): MembershipPlan =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: FREE
    }
}

data class LocalUserAccountState(
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarLocalPath: String = "",
    val photoUrl: String = "",
    val authMethod: String = "CORREO", // "GOOGLE" | "CORREO"
    val biometricEnabled: Boolean = false,
    val legalDisclaimerAcceptedAtUtc: String = "",
    val personalDataConsentAcceptedAtUtc: String = "",
    val financialControlConsentAcceptedAtUtc: String = "",
    val emailVerificationVersion: Int = 0,
    val emailVerifiedAtUtc: String = "",
    val membershipPlan: MembershipPlan = MembershipPlan.FREE,
    val hasVerifiedPaidPro: Boolean = false
) {
    val isEffectivePro: Boolean
        get() = com.example.domain.ProAccessGate.hasEffectiveProAccess(this)

    val hasLegalAndDataConsent: Boolean
        get() = legalDisclaimerAcceptedAtUtc.isNotBlank() && personalDataConsentAcceptedAtUtc.isNotBlank()

    val hasFinancialControlConsent: Boolean
        get() = financialControlConsentAcceptedAtUtc.isNotBlank()

    val isEmailVerificationUpToDate: Boolean
        get() = emailVerificationVersion >= UserAccountStore.REQUIRED_EMAIL_VERIFICATION_VERSION &&
            emailVerifiedAtUtc.isNotBlank()

    val effectiveAvatarModel: Any?
        get() {
            if (avatarLocalPath.isNotBlank()) {
                val f = File(avatarLocalPath)
                if (f.exists() && f.length() > 0L) return f
            }
            return photoUrl.takeIf { it.isNotBlank() }
        }
}

/**
 * Persistent per-user account, face/avatar photo, biometric lock preference,
 * membership plan (Gratis vs Pro), email verification policy state, and legal/data/financial consent audit trail.
 */
class UserAccountStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): LocalUserAccountState {
        val email = prefs.getString(KEY_EMAIL, "") ?: ""
        val paidPro = prefs.getBoolean(KEY_VERIFIED_PAID_PRO, false)
        val storedPlan = MembershipPlan.fromCode(prefs.getString(KEY_MEMBERSHIP_PLAN, MembershipPlan.FREE.code))
        val effectivePlan = if (storedPlan == MembershipPlan.PRO && !com.example.domain.ProAccessGate.canActivateProDirectly(email, paidPro)) {
            MembershipPlan.FREE
        } else {
            storedPlan
        }
        return LocalUserAccountState(
            isSignedIn = prefs.getBoolean(KEY_SIGNED_IN, false),
            uid = prefs.getString(KEY_UID, "") ?: "",
            displayName = prefs.getString(KEY_NAME, "") ?: "",
            email = email,
            avatarLocalPath = prefs.getString(KEY_AVATAR_PATH, "") ?: "",
            photoUrl = prefs.getString(KEY_PHOTO_URL, "") ?: "",
            authMethod = prefs.getString(KEY_AUTH_METHOD, "CORREO") ?: "CORREO",
            biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC, false),
            legalDisclaimerAcceptedAtUtc = prefs.getString(KEY_LEGAL_AT, "") ?: "",
            personalDataConsentAcceptedAtUtc = prefs.getString(KEY_DATA_AT, "") ?: "",
            financialControlConsentAcceptedAtUtc = prefs.getString(KEY_FIN_AT, "") ?: "",
            emailVerificationVersion = prefs.getInt(KEY_EMAIL_VERIF_VERSION, 0),
            emailVerifiedAtUtc = prefs.getString(KEY_EMAIL_VERIF_AT, "") ?: "",
            membershipPlan = effectivePlan,
            hasVerifiedPaidPro = paidPro
        )
    }

    fun signInWithEmailProfile(
        displayName: String,
        email: String,
        avatarLocalPath: String = read().avatarLocalPath,
        enableBiometric: Boolean = false,
        emailVerifiedConfirmed: Boolean = true,
        membershipPlan: MembershipPlan = read().membershipPlan
    ): LocalUserAccountState {
        val now = SessionCalendar.formatUtcIso(System.currentTimeMillis())
        val existingUid = prefs.getString(KEY_UID, "").orEmpty()
        val uid = existingUid.ifBlank { "usr_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val cleanName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "Trader" } }
        val cleanEmail = email.trim().lowercase()
        val paidPro = prefs.getBoolean(KEY_VERIFIED_PAID_PRO, false)
        val allowedPlan = if (membershipPlan == MembershipPlan.PRO && !com.example.domain.ProAccessGate.canActivateProDirectly(cleanEmail, paidPro)) {
            MembershipPlan.FREE
        } else {
            membershipPlan
        }
        val editor = prefs.edit()
            .putBoolean(KEY_SIGNED_IN, true)
            .putString(KEY_UID, uid)
            .putString(KEY_NAME, cleanName)
            .putString(KEY_EMAIL, cleanEmail)
            .putString(KEY_AVATAR_PATH, avatarLocalPath)
            .putString(KEY_AUTH_METHOD, "CORREO")
            .putBoolean(KEY_BIOMETRIC, enableBiometric)
            .putString(KEY_LEGAL_AT, now)
            .putString(KEY_DATA_AT, now)
            .putString(KEY_MEMBERSHIP_PLAN, allowedPlan.code)
        if (emailVerifiedConfirmed) {
            editor.putInt(KEY_EMAIL_VERIF_VERSION, REQUIRED_EMAIL_VERIFICATION_VERSION)
            editor.putString(KEY_EMAIL_VERIF_AT, now)
        }
        editor.apply()
        return read()
    }

    fun syncGoogleSignInProfile(
        uid: String,
        displayName: String?,
        email: String?,
        photoUrl: String?,
        enableBiometric: Boolean? = null,
        markEmailVerified: Boolean = true,
        membershipPlan: MembershipPlan? = null
    ): LocalUserAccountState {
        val now = SessionCalendar.formatUtcIso(System.currentTimeMillis())
        val current = read()
        val resolvedName = displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: current.displayName.takeIf { it.isNotBlank() }
            ?: email?.substringBefore("@")?.ifBlank { "Trader" }
            ?: "Trader"
        val resolvedEmail = email?.trim().orEmpty().ifBlank { current.email }
        val requestedPlan = membershipPlan ?: current.membershipPlan
        val allowedPlan = if (requestedPlan == MembershipPlan.PRO && !com.example.domain.ProAccessGate.canActivateProDirectly(resolvedEmail, current.hasVerifiedPaidPro)) {
            MembershipPlan.FREE
        } else {
            requestedPlan
        }
        val editor = prefs.edit()
            .putBoolean(KEY_SIGNED_IN, true)
            .putString(KEY_UID, uid)
            .putString(KEY_NAME, resolvedName)
            .putString(KEY_EMAIL, resolvedEmail)
            .putString(KEY_PHOTO_URL, photoUrl?.trim().orEmpty().ifBlank { current.photoUrl })
            .putString(KEY_AUTH_METHOD, "GOOGLE")
            .putBoolean(KEY_BIOMETRIC, enableBiometric ?: current.biometricEnabled)
            .putString(KEY_LEGAL_AT, current.legalDisclaimerAcceptedAtUtc.ifBlank { now })
            .putString(KEY_DATA_AT, current.personalDataConsentAcceptedAtUtc.ifBlank { now })
            .putString(KEY_MEMBERSHIP_PLAN, allowedPlan.code)
        if (markEmailVerified) {
            editor.putInt(KEY_EMAIL_VERIF_VERSION, REQUIRED_EMAIL_VERIFICATION_VERSION)
            editor.putString(KEY_EMAIL_VERIF_AT, now)
        }
        editor.apply()
        return read()
    }

    fun setMembershipPlan(plan: MembershipPlan): LocalUserAccountState {
        val current = read()
        val allowed = if (plan == MembershipPlan.PRO && !com.example.domain.ProAccessGate.canActivateProDirectly(current.email, current.hasVerifiedPaidPro)) {
            MembershipPlan.FREE
        } else {
            plan
        }
        prefs.edit().putString(KEY_MEMBERSHIP_PLAN, allowed.code).apply()
        return read()
    }

    fun updateProfileDetails(
        displayName: String,
        email: String? = null,
        avatarLocalPath: String? = null
    ): LocalUserAccountState {
        val edit = prefs.edit()
        if (displayName.isNotBlank()) edit.putString(KEY_NAME, displayName.trim())
        if (!email.isNullOrBlank()) edit.putString(KEY_EMAIL, email.trim().lowercase())
        if (avatarLocalPath != null) edit.putString(KEY_AVATAR_PATH, avatarLocalPath)
        edit.apply()
        return read()
    }

    fun setBiometricEnabled(enabled: Boolean): LocalUserAccountState {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
        return read()
    }

    fun acceptFinancialControlConsent(): LocalUserAccountState {
        val now = SessionCalendar.formatUtcIso(System.currentTimeMillis())
        prefs.edit().putString(KEY_FIN_AT, now).apply()
        return read()
    }

    fun signOut(): LocalUserAccountState {
        prefs.edit()
            .putBoolean(KEY_SIGNED_IN, false)
            .putInt(KEY_EMAIL_VERIF_VERSION, 0)
            .putString(KEY_EMAIL_VERIF_AT, "")
            .apply()
        return read()
    }

    fun clearAll(): LocalUserAccountState {
        runCatching {
            val f = File(appContext.filesDir, AVATAR_FILE_NAME)
            if (f.exists()) f.delete()
        }
        prefs.edit().clear().apply()
        return read()
    }

    fun saveAvatarFromPickerUri(uri: Uri): String? {
        return runCatching {
            val target = File(appContext.filesDir, AVATAR_FILE_NAME)
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
            if (target.exists() && target.length() > 0L) {
                prefs.edit().putString(KEY_AVATAR_PATH, target.absolutePath).apply()
                target.absolutePath
            } else {
                null
            }
        }.getOrNull()
    }

    companion object {
        const val REQUIRED_EMAIL_VERIFICATION_VERSION = 4
        private const val PREFS_NAME = "scalping_user_account_v1"
        private const val AVATAR_FILE_NAME = "profile_avatar.jpg"
        private const val KEY_SIGNED_IN = "signed_in"
        private const val KEY_UID = "uid"
        private const val KEY_NAME = "display_name"
        private const val KEY_EMAIL = "email"
        private const val KEY_AVATAR_PATH = "avatar_local_path"
        private const val KEY_PHOTO_URL = "photo_url"
        private const val KEY_AUTH_METHOD = "auth_method"
        private const val KEY_BIOMETRIC = "biometric_enabled"
        private const val KEY_LEGAL_AT = "legal_disclaimer_at"
        private const val KEY_DATA_AT = "personal_data_consent_at"
        private const val KEY_FIN_AT = "financial_control_consent_at"
        private const val KEY_EMAIL_VERIF_VERSION = "email_verification_version"
        private const val KEY_EMAIL_VERIF_AT = "email_verified_at"
        private const val KEY_MEMBERSHIP_PLAN = "membership_plan"
        private const val KEY_VERIFIED_PAID_PRO = "verified_paid_pro"
    }
}
