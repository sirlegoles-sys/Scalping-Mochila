package com.example.data

import android.content.Context
import com.example.ui.AppScreen

/**
 * Persists user-customized bottom navigation shortcuts and their display order (M-04 / NAV-02).
 *
 * Hard safety invariants:
 * - [AppScreen.INICIO] (Radar) and [AppScreen.MAS] (Más) are always present and accessible.
 * - Customizing shortcuts only changes presentation, never permissions, Firebase/auth, or engine state.
 * - Bar size stays between 4 and 5 items for ergonomic Android reachability.
 */
class CustomNavPreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<AppScreen> {
        val raw = prefs.getString(KEY_SCREENS, null).orEmpty()
        if (raw.isBlank()) return DEFAULT_SCREENS
        val parsed = raw.split(",")
            .mapNotNull { token ->
                val cleaned = token.trim()
                AppScreen.entries.firstOrNull { it.name == cleaned }
            }
            .filter { it in ALLOWED_CUSTOM_SCREENS }
            .distinct()
        return normalize(parsed)
    }

    fun save(screens: List<AppScreen>): List<AppScreen> {
        val normalized = normalize(screens)
        prefs.edit().putString(KEY_SCREENS, normalized.joinToString(",") { it.name }).apply()
        return normalized
    }

    fun toggleScreen(screen: AppScreen): List<AppScreen> {
        if (screen in LOCKED_SCREENS || screen !in ALLOWED_CUSTOM_SCREENS) {
            return load()
        }
        val current = load().toMutableList()
        val updated = if (screen in current) {
            // Keep at least 4 slots (INICIO + 2 middle + MAS)
            if (current.size <= MIN_SLOTS) current else current.filterNot { it == screen }
        } else {
            val masIndex = current.indexOf(AppScreen.MAS).takeIf { it >= 0 } ?: current.size
            if (current.size < MAX_SLOTS) {
                current.add(masIndex, screen)
                current
            } else {
                // Replace the last non-locked slot before MAS so total stays <= 5
                val replaceIdx = current.indexOfLast { it !in LOCKED_SCREENS }
                if (replaceIdx >= 0) {
                    current[replaceIdx] = screen
                }
                current
            }
        }
        return save(updated)
    }

    fun moveScreen(fromIndex: Int, toIndex: Int): List<AppScreen> {
        val current = load().toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
            return current
        }
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        return save(current)
    }

    fun resetToDefault(): List<AppScreen> = save(DEFAULT_SCREENS)

    companion object {
        private const val PREFS_NAME = "mochila_custom_nav_prefs_v1"
        private const val KEY_SCREENS = "pinned_bottom_screens"
        const val MIN_SLOTS = 4
        const val MAX_SLOTS = 5

        val LOCKED_SCREENS: Set<AppScreen> = setOf(AppScreen.INICIO, AppScreen.MAS)

        val DEFAULT_SCREENS: List<AppScreen> = listOf(
            AppScreen.INICIO,
            AppScreen.AVISOS,
            AppScreen.VOLATILIDAD,
            AppScreen.INVERSION,
            AppScreen.MAS
        )

        val ALLOWED_CUSTOM_SCREENS: List<AppScreen> = listOf(
            AppScreen.INICIO,
            AppScreen.AVISOS,
            AppScreen.TENDENCIAS,
            AppScreen.VOLATILIDAD,
            AppScreen.EFECTIVIDAD,
            AppScreen.INVERSION,
            AppScreen.NOTICIAS,
            AppScreen.GRAFICA,
            AppScreen.COMPARADOR,
            AppScreen.ESTRATEGIAS,
            AppScreen.SESIONES,
            AppScreen.MERCADOS,
            AppScreen.MAS
        )

        fun normalize(input: List<AppScreen>): List<AppScreen> {
            val clean = input
                .filter { it in ALLOWED_CUSTOM_SCREENS }
                .distinct()
                .toMutableList()

            if (AppScreen.INICIO !in clean) {
                clean.add(0, AppScreen.INICIO)
            }
            if (AppScreen.MAS !in clean) {
                clean.add(AppScreen.MAS)
            }

            // Fill with defaults if fewer than MIN_SLOTS
            for (fallback in DEFAULT_SCREENS) {
                if (clean.size >= MIN_SLOTS) break
                if (fallback !in clean) {
                    val masPos = clean.indexOf(AppScreen.MAS).takeIf { it >= 0 } ?: clean.size
                    clean.add(masPos, fallback)
                }
            }

            // Trim excess non-locked screens if > MAX_SLOTS
            while (clean.size > MAX_SLOTS) {
                val removeIdx = clean.indexOfLast { it !in LOCKED_SCREENS }
                if (removeIdx >= 0) clean.removeAt(removeIdx) else break
            }

            return clean
        }

        fun shortNavLabel(screen: AppScreen): String = when (screen) {
            AppScreen.INICIO -> "Radar"
            AppScreen.AVISOS -> "Avisos"
            AppScreen.TENDENCIAS -> "Tendencias"
            AppScreen.VOLATILIDAD -> "Volatilidad"
            AppScreen.EFECTIVIDAD -> "Efectividad"
            AppScreen.INVERSION -> "Inversión"
            AppScreen.NOTICIAS -> "Noticias"
            AppScreen.GRAFICA -> "Gráfica"
            AppScreen.COMPARADOR -> "Comparar"
            AppScreen.ESTRATEGIAS -> "Estrategias"
            AppScreen.SESIONES -> "Sesiones"
            AppScreen.MERCADOS -> "Mercados"
            AppScreen.MAS -> "Más"
            else -> screen.label
        }
    }
}
