package com.example

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.CustomNavPreferencesStore
import com.example.data.NotificationCategory
import com.example.data.NotificationPreferences
import com.example.data.NotificationPreferencesStore
import com.example.data.network.LocalNotifier
import com.example.ui.AppScreen
import com.example.ui.theme.AppThemeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated JVM / Robolectric acceptance suite for the approved MOCHILA interface redesign
 * (VIS-01, VIS-02, VIS-03, NAV-01, NAV-02, NOT-01, NOT-02, REG-01).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MochilaInterfaceAcceptanceTest {

    private fun appContext(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun vis01_and_vis02_approvedBrandStringsAndNoConceptNumber() {
        val ctx = appContext()
        val appName = ctx.getString(R.string.app_name)
        val descriptor = ctx.getString(R.string.brand_descriptor)
        val tagline = ctx.getString(R.string.tagline)
        val taglineDetail = ctx.getString(R.string.tagline_detail)
        val startJourney = ctx.getString(R.string.start_journey)

        assertEquals("MOCHILA", appName)
        assertEquals("SWING & SCALPING", descriptor)
        assertEquals("Cada decisión, un destino.", tagline)
        assertEquals("Porque los mercados son parte de tu viaje.", taglineDetail)
        assertEquals("Inicia tu viaje", startJourney)
        assertFalse("No debe contener número de concepto 21", appName.contains("21") || descriptor.contains("21"))
    }

    @Test
    fun vis03_fourApprovedThemesAndLegacyMigration() {
        val labels = AppThemeStyle.entries.map { it.label }
        assertEquals(listOf("Bosque", "Marfil", "Salvia", "Lavanda"), labels)
        assertEquals(AppThemeStyle.BOSQUE, AppThemeStyle.fromId("BOSQUE"))
        assertEquals(AppThemeStyle.MARFIL, AppThemeStyle.fromId("MARFIL"))
        assertEquals(AppThemeStyle.SALVIA, AppThemeStyle.fromId("SALVIA"))
        assertEquals(AppThemeStyle.LAVANDA, AppThemeStyle.fromId("LAVANDA"))
        // Backward compatibility with legacy persisted IDs
        assertEquals(AppThemeStyle.BOSQUE, AppThemeStyle.fromId("OBSIDIANA_PRO"))
        assertEquals(AppThemeStyle.MARFIL, AppThemeStyle.fromId("ARENA_CALIDA"))
        assertEquals(AppThemeStyle.SALVIA, AppThemeStyle.fromId("BOSQUE_MENTA"))
        assertEquals(AppThemeStyle.LAVANDA, AppThemeStyle.fromId("PASTEL_DIA"))
    }

    @Test
    fun nav01_and_nav02_independentChartExistsAndCustomNavPersistsWithRadarAndMasLocked() {
        val ctx = appContext()
        assertTrue(AppScreen.entries.contains(AppScreen.GRAFICA))

        val store = CustomNavPreferencesStore(ctx)
        store.resetToDefault()
        assertEquals(CustomNavPreferencesStore.DEFAULT_SCREENS, store.load())

        // Attempt to remove locked screens must keep Radar (INICIO) and Más (MAS)
        store.toggleScreen(AppScreen.INICIO)
        store.toggleScreen(AppScreen.MAS)
        assertTrue(AppScreen.INICIO in store.load())
        assertTrue(AppScreen.MAS in store.load())

        // Toggle TENDENCIAS into the bar and reorder, then reload from a fresh store instance
        val afterToggle = store.toggleScreen(AppScreen.TENDENCIAS)
        assertTrue(AppScreen.TENDENCIAS in afterToggle)
        assertTrue(afterToggle.size in CustomNavPreferencesStore.MIN_SLOTS..CustomNavPreferencesStore.MAX_SLOTS)

        val moved = store.moveScreen(1, 2)
        val reloaded = CustomNavPreferencesStore(ctx).load()
        assertEquals(moved, reloaded)
        assertTrue(AppScreen.INICIO in reloaded)
        assertTrue(AppScreen.MAS in reloaded)
    }

    @Test
    fun not01_and_not02_compactMonochromeGroupedSilentAndPrivacyRespected() {
        val ctx = appContext()
        NotificationPreferencesStore.init(ctx)

        // NOT-01: Local fictitious test spec (no real trading signal emitted)
        val signalSpec = LocalNotifier.buildCompactSpec(
            requestedId = 5001,
            title = "🚨 RÁPIDA · BTC/USD ALZA · Escenario de prueba muy largo que debe compactarse limpiamente",
            body = "Dirección: alza · Ver ficha. Detalle extendido para expansión nativa con soporte, resistencia y contexto.",
            category = NotificationCategory.RAPID_SIGNAL,
            signalId = "TEST-FOLIO-01",
            prefs = NotificationPreferences(
                silentInformativeCategories = true,
                lockScreenPrivacyEnabled = true
            )
        )
        assertEquals(R.drawable.ic_notification_mochila, signalSpec.smallIconRes)
        assertFalse("Título compacto no debe tener sirenas", signalSpec.compactTitle.contains("🚨"))
        assertTrue("Título compacto debe ser breve (<=48)", signalSpec.compactTitle.length <= 48)
        assertTrue("Resumen compacto debe ser breve (<=68)", signalSpec.compactSummary.length <= 68)
        assertTrue("Texto expandido conserva el detalle completo", signalSpec.expandedBody.contains("soporte, resistencia"))
        assertEquals(LocalNotifier.GROUP_VIABILITY, signalSpec.groupKey)
        assertTrue(signalSpec.onlyAlertOnce)
        assertFalse("Viabilidad confirmada no es silenciosa", signalSpec.silent)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, signalSpec.visibility)

        // NOT-02: Repeated informative events share stable ID, group key, and silent channel
        val news1 = LocalNotifier.buildCompactSpec(
            requestedId = 9001,
            title = "🚨 NOTICIA VOLATILIDAD · Tasas de interés de prueba",
            body = "Impacta: EUR/USD. Primer evento ficticio de noticias.",
            category = NotificationCategory.HIGH_IMPACT_NEWS,
            prefs = NotificationPreferences(silentInformativeCategories = true)
        )
        val news2 = LocalNotifier.buildCompactSpec(
            requestedId = 9002,
            title = "🚨 NOTICIA VOLATILIDAD · Actualización de tasas",
            body = "Impacta: USD/JPY. Segundo evento ficticio que actualiza el mismo aviso.",
            category = NotificationCategory.HIGH_IMPACT_NEWS,
            prefs = NotificationPreferences(silentInformativeCategories = true)
        )
        assertEquals("Eventos repetidos de noticias deben reutilizar el mismo ID estable", news1.stableId, news2.stableId)
        assertEquals(LocalNotifier.GROUP_NEWS, news1.groupKey)
        assertEquals(LocalNotifier.SILENT_INFO_CHANNEL_ID, news1.channelId)
        assertTrue("Noticias informativas llegan en silencio por defecto", news1.silent)
        assertTrue(news1.onlyAlertOnce)
    }

    @Test
    fun reg01_applicationIdAndVersionCodeUpgradeCompatible() {
        assertEquals("com.aistudio.applet.zlivyx", BuildConfig.APPLICATION_ID)
        assertTrue("versionCode debe ser superior a v1.0.38 (>=39)", BuildConfig.VERSION_CODE >= 39)
    }
}
