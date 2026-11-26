package com.example

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.ads.AdConstants
import com.example.ads.AdManager
import com.example.data.local.LocalPreferencesRepository
import com.example.data.system.SystemActionBridge
import com.example.data.system.UsageAccessLaunchOutcome
import com.example.design.TvRescueTheme
import com.example.domain.model.AdMonetizationState
import com.example.domain.model.CapabilityMode
import com.example.domain.model.DeepScanReport
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.PressureBand
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.RescueResult
import com.example.domain.model.RescueUiState
import com.example.domain.model.SystemPermissionsStatus
import com.example.domain.model.ThermalStatusBand
import com.example.feature.deepscan.DeepScanScreen
import com.example.feature.home.HomeScreen
import com.example.feature.rescue.RescueScreen
import com.example.feature.rescue.RescueViewModel
import com.example.feature.settings.SettingsScreen
import com.example.feature.tweaks.TweaksScreen
import com.example.navigation.TvNavGraph
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AdMonetizationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        AdManager.resetForTesting()
        runBlocking {
            LocalPreferencesRepository(ApplicationProvider.getApplicationContext()).resetForTesting()
        }
    }

    @After
    fun tearDown() {
        AdManager.resetForTesting()
    }

    @Test
    fun `ad constants default to official Google AdMob Test IDs in dev mode`() {
        assertFalse(AdConstants.IS_PRODUCTION)
        assertEquals("ca-app-pub-3940256099942544~3347511713", AdConstants.appId)
        assertEquals("ca-app-pub-3940256099942544/1033173712", AdConstants.interstitialAdUnitId)
        assertEquals("ca-app-pub-3940256099942544/5224354917", AdConstants.rewardedAdUnitId)
        assertEquals(90_000L, AdConstants.INTERSTITIAL_COOLDOWN_MS)
        assertEquals(1, AdConstants.DAILY_FREE_AI_SCANS)
        assertEquals(1, AdConstants.REWARDED_SCAN_BONUS)
    }

    @Test
    fun `ad manager enforces first-session skip, 90s cooldown, silent completion, and ad-free suppression`() {
        var fakeNow = 1_000_000L
        AdManager.clockMillis = { fakeNow }

        // First diagnostic session: interstitial skipped and onComplete called immediately
        assertFalse(AdManager.isInterstitialEligibleNow(fakeNow))
        var completed = false
        val firstShown = AdManager.showInterstitialIfEligible(
            activity = null,
            sessionKey = "session_1",
            onComplete = { completed = true },
        )
        assertFalse(firstShown)
        assertTrue(completed)
        assertEquals(1, AdManager.completedDiagnosesCount.value)

        // Same first session report re-save still skips
        assertFalse(
            AdManager.showInterstitialIfEligible(
                activity = null,
                sessionKey = "session_1",
            )
        )

        // Second session becomes eligible when no prior interstitial was shown
        assertTrue(AdManager.isInterstitialEligibleNow(fakeNow))

        // Within 90s of last interstitial -> blocked by cooldown
        AdManager.setTestState(
            completedDiagnosesCount = 2,
            lastInterstitialTimestamp = fakeNow - 45_000L,
        )
        assertFalse(AdManager.isInterstitialEligibleNow(fakeNow))

        // Past 90s cooldown -> eligible again
        fakeNow += 50_000L
        assertTrue(AdManager.isInterstitialEligibleNow(fakeNow))

        // Ad-free toggle suppresses all ready states and interstitial eligibility
        AdManager.setTestState(
            isInterstitialReady = true,
            isRewardedReady = true,
        )
        AdManager.setAdFreeUser(true)
        assertFalse(AdManager.isInterstitialReady.value)
        assertFalse(AdManager.isRewardedReady.value)
        assertFalse(AdManager.isInterstitialEligibleNow(fakeNow))
    }

    @Test
    fun `home screen never renders any overlapping adaptive banner container`() {
        val state = mutableStateOf(
            RescueUiState(
                ads = AdMonetizationState(isAdFreeUser = false),
            )
        )

        composeRule.setContent {
            TvRescueTheme {
                HomeScreen(
                    uiState = state.value,
                    onStartRescue = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_center_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()

        state.value = state.value.copy(
            ads = state.value.ads.copy(isAdFreeUser = true),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()
    }

    @Test
    fun `deep scan hides rewarded CTA when offline or not ready and shows opt-in CTA plus completion buttons when ready`() {
        val snap = DeviceSnapshot(
            capturedAtMillis = 1000L,
            memoryAvailableBytes = 900L * 1024 * 1024,
            memoryTotalBytes = 2048L * 1024 * 1024,
            memoryLowThresholdBytes = 240L * 1024 * 1024,
            isLowMemoryFlag = false,
            isLowRamDevice = false,
            storageAvailableBytes = 4000L * 1024 * 1024,
            storageTotalBytes = 8192L * 1024 * 1024,
            allocatableCacheBytes = null,
            ownCacheBytes = 0L,
            capabilityMode = CapabilityMode.STANDARD_TV,
            canLaunchAllCacheClear = false,
            canLaunchStorageSettings = true,
            thermalStatus = ThermalStatusBand.COOL,
        )
        val report = DeepScanReport(
            capturedAtMillis = 2000L,
            snapshot = snap,
            memoryPressure = PressureBand.HEALTHY,
            storagePressure = PressureBand.HEALTHY,
            permissionsStatus = SystemPermissionsStatus(),
            activeApps = emptyList(),
            heaviestApps = emptyList(),
            totalDiscoveredApps = 0,
            healthScorePercent = 92,
            findings = emptyList(),
        )
        val state = mutableStateOf(
            RescueUiState(
                snapshot = snap,
                deepScanReport = report,
                ads = AdMonetizationState(
                    isAdFreeUser = false,
                    isRewardedReady = false,
                    scansUsedToday = 1,
                ),
            )
        )
        var watchedRewarded = false
        var savedReport = false
        var doneClicked = false

        composeRule.setContent {
            TvRescueTheme {
                DeepScanScreen(
                    uiState = state.value,
                    onStartDeepScan = {},
                    onExecuteFindingAction = { _, _ -> },
                    onDismissFeedback = {},
                    onWatchRewardedForScans = { watchedRewarded = true },
                    onSaveRepairReport = { savedReport = true },
                    onDone = { doneClicked = true },
                )
            }
        }
        composeRule.waitForIdle()

        // Quota badge shows 0 left after 1 daily free scan; offline/no-fill hides Rewarded CTA cleanly while explaining how to unlock
        composeRule.onNodeWithTag("ai_scans_remaining_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("unlock_deep_hardware_check_card").assertIsDisplayed()
        composeRule.onNodeWithTag("watch_rewarded_scans_button").assertDoesNotExist()

        // When Rewarded ad becomes ready, explicit opt-in CTA with exact copy appears immediately without extra taps
        state.value = state.value.copy(
            ads = state.value.ads.copy(isRewardedReady = true),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("watch_rewarded_scans_button").assertIsDisplayed().performTouchInput { click() }
        assertTrue(watchedRewarded)

        // Header action also triggers rewarded ad clearly when quota is reached and ad is ready
        watchedRewarded = false
        composeRule.onNodeWithTag("deep_scan_rescan_button").assertIsDisplayed().performTouchInput { click() }
        assertTrue(watchedRewarded)

        composeRule.onNodeWithTag("deep_scan_save_report_button").performScrollTo().assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("deep_scan_done_button").performScrollTo().assertIsDisplayed().performTouchInput { click() }
        assertTrue(savedReport)
        assertTrue(doneClicked)
    }

    @Test
    fun `nav graph renders no adaptive banner on home, tweaks checklist, deep scan, or fullscreen test pattern`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RescueViewModel(app)

        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            TvRescueTheme(reduceMotion = state.reduceMotion) {
                TvNavGraph(
                    uiState = state,
                    viewModel = vm,
                    launchSystemIntentForResult = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()

        // Navigate via Quick Tools drawer to Tweaks screen
        composeRule.onNodeWithTag("nav_menu_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tweaks").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()

        // Activate fullscreen TV Screen Test Pattern tool -> zero banner overlap
        composeRule.onNodeWithTag("tweaks_screen_test_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_test_pattern_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()

        // Close fullscreen tool -> still zero banner overlap
        composeRule.onNodeWithTag("close_screen_test_pattern_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_test_pattern_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()

        // Return to Home via TvHeader nav_back and navigate to Deep Scan -> zero banner overlap
        composeRule.onNodeWithTag("nav_back").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_wing_scan").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_banner_container").assertDoesNotExist()
    }

    @Test
    fun `settings screen exposes privacy options and ad-free demo toggle`() {
        var openedPrivacy = false
        var toggledAdFree: Boolean? = null

        composeRule.setContent {
            TvRescueTheme {
                SettingsScreen(
                    uiState = RescueUiState(
                        ads = AdMonetizationState(isAdFreeUser = false),
                    ),
                    onSelectLocale = {},
                    onOpenPrivacyPreferences = { openedPrivacy = true },
                    onToggleAdFreeUser = { toggledAdFree = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("privacy_ad_preferences_button").performScrollTo().assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("ad_free_user_toggle").performScrollTo().assertIsDisplayed().performTouchInput { click() }
        assertTrue(openedPrivacy)
        assertEquals(true, toggledAdFree)
    }

    @Test
    fun `merged debug manifest resolves ADMOB_APP_ID placeholder and strips unsupported adservices attribution permissions`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val appInfo = app.packageManager.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA)
        val manifestAdMobAppId = appInfo.metaData?.getString("com.google.android.gms.ads.APPLICATION_ID")
        assertEquals("ca-app-pub-3940256099942544~3347511713", manifestAdMobAppId)

        @Suppress("DEPRECATION")
        val pkgInfo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(requested.contains("android.permission.ACCESS_ADSERVICES_ATTRIBUTION"))
        assertFalse(requested.contains("android.permission.ACCESS_ADSERVICES_TOPICS"))
    }

    @Test
    fun `tweaks grant usage access falls back to application settings and shows snackbar when hidden on TV firmware`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)
        val settingsComponent = ComponentName("com.android.tv.settings", "com.android.tv.settings.AppsActivity")
        shadowPm.addActivityIfNotPresent(settingsComponent)
        shadowPm.addIntentFilterForActivity(
            settingsComponent,
            IntentFilter(Settings.ACTION_APPLICATION_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )

        val bridge = SystemActionBridge(app)
        assertEquals(UsageAccessLaunchOutcome.FELL_BACK_TO_APP_SETTINGS, bridge.openUsageAccessSettingsWithFallback(null))
        assertEquals(Settings.ACTION_APPLICATION_SETTINGS, Shadows.shadowOf(app).nextStartedActivity?.action)

        composeRule.setContent {
            TvRescueTheme {
                TweaksScreen(
                    uiState = RescueUiState(
                        permissionsStatus = SystemPermissionsStatus(hasUsageStatsAccess = false),
                    ),
                    onApplyAnimationPreset = {},
                    onUndoAnimationPreset = {},
                    onLaunchStreamingMode = {},
                    onOpenDeveloperOptions = {},
                    onOpenTierSetup = {},
                    onDismissFeedback = {},
                    onGrantUsageAccess = { bridge.openUsageAccessSettingsWithFallback(null) },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tweaks_grant_usage_access_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performTouchInput { click() }
        composeRule.waitForIdle()

        assertEquals(Settings.ACTION_APPLICATION_SETTINGS, Shadows.shadowOf(app).nextStartedActivity?.action)
        composeRule.onNodeWithText("Usage Access is hidden by this TV firmware. Opened Application Settings instead.")
            .assertIsDisplayed()
    }

    @Test
    fun `deep scan and rescue screens expose report inaccurate AI advice action and log feedback locally`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = RescueViewModel(app)
        val logFile = File(app.filesDir, "ai_feedback_logs/ai_feedback.log")
        logFile.delete()

        val snap = DeviceSnapshot(
            capturedAtMillis = 1000L,
            memoryAvailableBytes = 900L * 1024 * 1024,
            memoryTotalBytes = 2048L * 1024 * 1024,
            memoryLowThresholdBytes = 240L * 1024 * 1024,
            isLowMemoryFlag = false,
            isLowRamDevice = false,
            storageAvailableBytes = 4000L * 1024 * 1024,
            storageTotalBytes = 8192L * 1024 * 1024,
            allocatableCacheBytes = null,
            ownCacheBytes = 0L,
            capabilityMode = CapabilityMode.STANDARD_TV,
            canLaunchAllCacheClear = false,
            canLaunchStorageSettings = true,
            thermalStatus = ThermalStatusBand.COOL,
        )
        val deepReport = DeepScanReport(
            capturedAtMillis = 2000L,
            snapshot = snap,
            memoryPressure = PressureBand.HEALTHY,
            storagePressure = PressureBand.HEALTHY,
            permissionsStatus = SystemPermissionsStatus(),
            activeApps = emptyList(),
            heaviestApps = emptyList(),
            totalDiscoveredApps = 0,
            healthScorePercent = 91,
            findings = emptyList(),
        )
        val showRescue = mutableStateOf(false)

        composeRule.setContent {
            TvRescueTheme {
                if (!showRescue.value) {
                    DeepScanScreen(
                        uiState = RescueUiState(
                            snapshot = snap,
                            deepScanReport = deepReport,
                        ),
                        onStartDeepScan = {},
                        onExecuteFindingAction = { _, _ -> },
                        onDismissFeedback = {},
                        onReportInaccurateAiAdvice = { summary ->
                            vm.reportInaccurateAiAdvice("deep_scan", summary)
                        },
                    )
                } else {
                    RescueScreen(
                        uiState = RescueUiState(
                            snapshot = snap,
                            result = RescueResult(
                                outcomeType = RescueOutcomeType.RECOVERED,
                                completedActions = listOf("background_trim"),
                                skippedActions = emptyList(),
                                ownCacheBeforeBytes = 10L * 1024 * 1024,
                                ownCacheDeletedBytes = 8L * 1024 * 1024,
                                ownCacheFailures = 0,
                                ramReclaimedBytes = 64L * 1024 * 1024,
                                settledAtMillis = 5000L,
                            ),
                        ),
                        onCancelRescue = {},
                        onRunAgain = {},
                        onRefreshTelemetry = {},
                        onCleanOwnCache = {},
                        onOpenSystemCleanup = {},
                        onOpenAppRecovery = {},
                        onStartCloseAppsQueue = {},
                        onLaunchCurrentQueueApp = {},
                        onSkipCurrentQueueApp = {},
                        onFinishCloseAppsQueue = {},
                        onLaunchAppDetails = {},
                        onOpenRestartGuide = {},
                        onReturnHome = {},
                        onDismissFeedback = {},
                        onReportInaccurateAiAdvice = { summary ->
                            vm.reportInaccurateAiAdvice("rescue", summary)
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("deep_scan_report_inaccurate_ai_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performTouchInput { click() }
        composeRule.waitForIdle()

        assertEquals("AI accuracy feedback logged locally. Thank you.", ShadowToast.getTextOfLatestToast())
        assertTrue(logFile.exists())
        assertTrue(logFile.readText().contains("source=deep_scan"))

        showRescue.value = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rescue_report_inaccurate_ai_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performTouchInput { click() }
        composeRule.waitForIdle()

        assertEquals("AI accuracy feedback logged locally. Thank you.", ShadowToast.getTextOfLatestToast())
        assertTrue(logFile.readText().contains("source=rescue"))
    }

    @Test
    fun `daily quota allows 1 free scan then blocks until +1 bonus scan is granted, and Arabic avoids complex jargon`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = LocalPreferencesRepository(app)
        repo.resetForTesting()

        assertTrue(repo.consumeAiDiagnosticScan())
        assertFalse(repo.consumeAiDiagnosticScan())

        repo.addBonusAiScans(AdConstants.REWARDED_SCAN_BONUS)
        assertTrue(repo.consumeAiDiagnosticScan())
        assertFalse(repo.consumeAiDiagnosticScan())

        val arConfig = android.content.res.Configuration(app.resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("ar"))
        }
        val arCtx = app.createConfigurationContext(arConfig)
        assertFalse(arCtx.getString(R.string.home_wing_scan_idle).contains("العتاد"))
        assertFalse(arCtx.getString(R.string.deep_scan_thermal_card).contains("العتاد"))
        assertFalse(arCtx.getString(R.string.unlock_deep_hardware_check_title).contains("العتاد"))
        assertFalse(arCtx.getString(R.string.apps_close_bg_now).contains("تقليم"))
    }
}
