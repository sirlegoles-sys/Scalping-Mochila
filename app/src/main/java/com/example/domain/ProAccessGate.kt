package com.example.domain

import com.example.data.LocalUserAccountState
import com.example.data.MembershipPlan

/**
 * Centralized commercial Pro entitlement gate.
 *
 * Only accounts with a verified paid subscription (or the internal founder testing whitelist)
 * can activate Plan Pro features. Unpaid third-party accounts remain in Plan Gratis.
 */
object ProAccessGate {

    // Internal founder whitelist kept strictly in code (never surfaced in user-facing copy).
    private val INTERNAL_FOUNDER_WHITELIST: Set<String> = setOf(
        "sirlegoles@gmail.com"
    )

    fun isComplimentaryProAccount(email: String?): Boolean {
        val clean = email?.trim()?.lowercase().orEmpty()
        return clean.isNotBlank() && clean in INTERNAL_FOUNDER_WHITELIST
    }

    /**
     * Returns true if the current user is allowed to use Plan Pro capabilities:
     * - If the user explicitly selected FREE (e.g. founder testing Free mode from scratch), returns false.
     * - If the user selected PRO, requires either a verified paid purchase or the internal founder whitelist.
     */
    fun hasEffectiveProAccess(account: LocalUserAccountState): Boolean {
        if (account.membershipPlan != MembershipPlan.PRO) return false
        return account.hasVerifiedPaidPro || isComplimentaryProAccount(account.email)
    }

    /**
     * Returns true if the given email can switch into PRO mode immediately without checkout.
     */
    fun canActivateProDirectly(email: String?, hasVerifiedPaidPro: Boolean): Boolean {
        return hasVerifiedPaidPro || isComplimentaryProAccount(email)
    }
}
