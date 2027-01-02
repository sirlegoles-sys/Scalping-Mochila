package com.example.data

import android.content.Context
import com.example.domain.GlobalMarketCatalog
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomBasket(
    val id: String,
    val name: String,
    val instrumentIds: List<String>,
    val enabled: Boolean = true,
    val isObservationOnly: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CustomBasketState(
    val baskets: List<CustomBasket> = emptyList(),
    val favoriteIds: Set<String> = emptySet()
)

/**
 * Persisted CRUD store for user-defined custom baskets & favorites.
 * Guarantees:
 * - Deleting or editing a basket NEVER deletes any instrument from GlobalMarketCatalog.
 * - Custom baskets & universal consultations are strictly decoupled from Radar alert emission
 *   (searching or adding to a custom basket NEVER activates alerts or creates folios).
 */
class CustomBasketStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CustomBasketState {
        val rawBaskets = prefs.getString(KEY_BASKETS_JSON, null)
        val baskets = parseBaskets(rawBaskets)
        val favs = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet()
        return CustomBasketState(baskets = baskets, favoriteIds = favs)
    }

    fun createBasket(name: String, initialInstrumentIds: List<String> = emptyList()): CustomBasket {
        val cleanName = name.trim().ifBlank { "Canasta personalizada" }
        val now = System.currentTimeMillis()
        val created = CustomBasket(
            id = "basket_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            instrumentIds = initialInstrumentIds.distinct(),
            enabled = true,
            isObservationOnly = true,
            createdAtMs = now,
            updatedAtMs = now
        )
        val current = load().baskets + created
        saveBaskets(current)
        return created
    }

    fun renameBasket(basketId: String, newName: String): List<CustomBasket> {
        val clean = newName.trim()
        if (clean.isBlank()) return load().baskets
        val updated = load().baskets.map { b ->
            if (b.id == basketId) b.copy(name = clean, updatedAtMs = System.currentTimeMillis()) else b
        }
        saveBaskets(updated)
        return updated
    }

    fun duplicateBasket(basketId: String): CustomBasket? {
        val current = load().baskets
        val source = current.firstOrNull { it.id == basketId } ?: return null
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = "basket_${UUID.randomUUID().toString().take(8)}",
            name = "${source.name} (copia)",
            createdAtMs = now,
            updatedAtMs = now
        )
        saveBaskets(current + copy)
        return copy
    }

    fun setBasketEnabled(basketId: String, enabled: Boolean): List<CustomBasket> {
        val updated = load().baskets.map { b ->
            if (b.id == basketId) b.copy(enabled = enabled, updatedAtMs = System.currentTimeMillis()) else b
        }
        saveBaskets(updated)
        return updated
    }

    /** Deletes ONLY the custom basket container; global catalog instruments remain intact. */
    fun deleteBasket(basketId: String): List<CustomBasket> {
        val updated = load().baskets.filterNot { it.id == basketId }
        saveBaskets(updated)
        return updated
    }

    fun addInstrumentToBasket(basketId: String, instrumentId: String): List<CustomBasket> {
        val updated = load().baskets.map { b ->
            if (b.id == basketId) {
                b.copy(
                    instrumentIds = (b.instrumentIds + instrumentId).distinct(),
                    updatedAtMs = System.currentTimeMillis()
                )
            } else b
        }
        saveBaskets(updated)
        return updated
    }

    fun removeInstrumentFromBasket(basketId: String, instrumentId: String): List<CustomBasket> {
        val updated = load().baskets.map { b ->
            if (b.id == basketId) {
                b.copy(
                    instrumentIds = b.instrumentIds.filterNot { it.equals(instrumentId, ignoreCase = true) },
                    updatedAtMs = System.currentTimeMillis()
                )
            } else b
        }
        saveBaskets(updated)
        return updated
    }

    fun toggleFavorite(instrumentId: String): Set<String> {
        val current = load().favoriteIds.toMutableSet()
        if (!current.add(instrumentId)) {
            current.remove(instrumentId)
        }
        prefs.edit().putStringSet(KEY_FAVORITES, current).apply()
        return current
    }

    /**
     * Explicit safety check: returns true if an instrument is consultation/observation-only
     * and MUST NOT generate Radar alerts or folios automatically.
     */
    fun isConsultationOnly(instrumentId: String): Boolean {
        val rec = GlobalMarketCatalog.findById(instrumentId) ?: GlobalMarketCatalog.findBySymbol(instrumentId)
        return rec?.isRadarAuthorized != true
    }

    private fun saveBaskets(baskets: List<CustomBasket>) {
        val arr = JSONArray()
        baskets.forEach { b ->
            val obj = JSONObject()
                .put("id", b.id)
                .put("name", b.name)
                .put("enabled", b.enabled)
                .put("isObservationOnly", b.isObservationOnly)
                .put("createdAtMs", b.createdAtMs)
                .put("updatedAtMs", b.updatedAtMs)
                .put("instrumentIds", JSONArray(b.instrumentIds))
            arr.put(obj)
        }
        prefs.edit().putString(KEY_BASKETS_JSON, arr.toString()).apply()
    }

    private fun parseBaskets(raw: String?): List<CustomBasket> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val idsArr = obj.optJSONArray("instrumentIds") ?: JSONArray()
                    val ids = buildList {
                        for (j in 0 until idsArr.length()) {
                            val v = idsArr.optString(j)
                            if (v.isNotBlank()) add(v)
                        }
                    }
                    add(
                        CustomBasket(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Canasta"),
                            instrumentIds = ids,
                            enabled = obj.optBoolean("enabled", true),
                            isObservationOnly = obj.optBoolean("isObservationOnly", true),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            updatedAtMs = obj.optLong("updatedAtMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "mochila_custom_baskets_v2"
        private const val KEY_BASKETS_JSON = "custom_baskets_json"
        private const val KEY_FAVORITES = "favorite_instrument_ids"
    }
}
