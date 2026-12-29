package com.example

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SignalFolioEntity
import com.example.data.local.toDomain
import com.example.data.network.ScalpingForegroundService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `foreground service start and stop never crash on launch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ScalpingForegroundService.start(context)
        ScalpingForegroundService.stop(context)
        assertTrue(true)
    }

    @Test
    fun `legacy SignalFolioEntity missing entryRefPrice and unknown enums deserializes safely`() {
        val legacyEntity = SignalFolioEntity(
            signalId = "LEGACY-01",
            episodeId = "ep_legacy_01",
            symbol = "EUR/USD",
            basket = "UNKNOWN_LEGACY_BASKET",
            strategyName = "Estrategia antigua",
            engineId = 1,
            direction = "UNKNOWN_DIR",
            sessionName = "Sesión Londres",
            cotDisplayTime = "18/12 10:00 AM COT",
            validityLabel = "Vigente",
            horizonLabel = "30m",
            rankLive = 82,
            rankAtEmission = 82,
            rankExclusionReason = null,
            governanceState = "LEGACY_STATE",
            confidenceBand = "LEGACY_BAND",
            outcomeLight = "LEGACY_LIGHT",
            outcomeDetail = "Detalle legado",
            lateRecoveryNote = null,
            sourceLabel = "YAHOO_FX_REF",
            isActive = true,
            isWithinLastSix = true,
            isNonViableOrNoEval = false,
            isLiveCaptured = true,
            barsJson = """[{"symbol":"EUR/USD","open":1.08,"high":1.09,"low":1.07,"close":1.085}]""",
            annotationJson = """{"floorPrice":1.07,"ceilingPrice":1.09,"invalidationPrice":1.075}""",
            createdAtUtc = "2026-12-18T15:00:00Z"
        )
        val domain = legacyEntity.toDomain()
        assertEquals("LEGACY-01", domain.signalId)
        assertEquals(1.085, domain.annotation.entryRefPrice, 0.0001)
    }

    @Test
    fun `main activity launches into welcome auth screen with educational disclaimer and google sign in`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_disclaimer_card").assertExists()
        composeRule.onNodeWithTag("auth_disclaimer_checkbox").assertExists()
        composeRule.onNodeWithTag("btn_google_sign_in").assertExists()

        // Toggle educational disclaimer off and back on cleanly without crashing
        composeRule.onNodeWithTag("auth_disclaimer_checkbox").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_disclaimer_checkbox").performClick()
        composeRule.waitForIdle()
    }
}
