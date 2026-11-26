package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Looper
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.room.Room
import com.example.data.local.db.LocalMaintenanceRepository
import com.example.data.local.db.TvRescueDatabase
import com.example.data.shell.CapabilityTier
import com.example.data.shell.PrivilegedShellStatus
import com.example.data.shell.PrivilegedShellGateway
import com.example.data.shell.ShellCommandResult
import com.example.data.shell.ShellTransport
import com.example.data.system.AndroidDeviceTelemetryAdapter
import com.example.data.system.OwnCacheCleaner
import com.example.data.system.SystemActionBridge
import com.example.data.system.TweaksAndSafManager
import com.example.design.TvRescueTheme
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.action.OemBloatwareCatalog
import com.example.domain.action.ProtectedAppsPolicy
import com.example.domain.model.ActionProvenance
import com.example.domain.model.ActionState
import com.example.domain.model.AnimationScaleOption
import com.example.domain.model.AppCandidate
import com.example.domain.model.AppCategory
import com.example.domain.model.AppFilter
import com.example.domain.model.AppLocaleOption
import com.example.domain.model.BloatwareSafety
import com.example.domain.model.CapabilityMode
import com.example.domain.model.CloseAppsQueueState
import com.example.domain.model.DeepScanActionType
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.DnsServerProbe
import com.example.domain.model.HandoffType
import com.example.domain.model.KernelMemoryAudit
import com.example.domain.model.MaintenanceModulesState
import com.example.domain.model.NetworkDiagnostics
import com.example.domain.model.RescueCoreState
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.RescueProgressState
import com.example.domain.model.RescueResult
import com.example.domain.model.RescueStepState
import com.example.domain.model.RescueUiState
import com.example.domain.model.SpeedUpTweaksState
import com.example.domain.model.StorageCategoryItem
import com.example.domain.model.StreamingVerdict
import com.example.domain.model.SystemPermissionsStatus
import com.example.domain.model.ThermalStatusBand
import com.example.domain.model.UiText
import com.example.domain.model.UnusedAppCandidate
import com.example.domain.model.UserSymptom
import com.example.feature.apps.AppsScreen
import com.example.feature.bloatware.BloatwareScreen
import com.example.feature.deepscan.DeepScanScreen
import com.example.feature.home.HomeScreen
import com.example.feature.network.NetworkScreen
import com.example.feature.rescue.RescueScreen
import com.example.feature.rescue.RescueViewModel
import com.example.feature.restart.RestartScreen
import com.example.feature.storage.StorageScreen
import com.example.feature.tiersetup.TierSetupScreen
import com.example.feature.tweaks.TweaksScreen
import com.example.navigation.TvNavGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        com.example.ads.AdManager.resetForTesting()
        runBlocking {
            com.example.data.local.LocalPreferencesRepository(
                ApplicationProvider.getApplicationContext()
            ).resetForTesting()
        }
    }

    @Test
    fun `read English and Arabic localized strings keep clean TV Rescue branding and updated labels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TV Rescue", context.getString(R.string.app_name))
        assertEquals("TV RESCUE", context.getString(R.string.brand_lockup_title))
        assertEquals("RESCUE MY TV", context.getString(R.string.rescue_my_tv))
        assertEquals("Deep Scan", context.getString(R.string.nav_deep_scan))
        assertEquals("Close Apps", context.getString(R.string.orbit_step_apps))
        assertEquals("RAM Reclaim", context.getString(R.string.orbit_step_ram))
        assertEquals("Own Files", context.getString(R.string.orbit_step_own_files))
        assertEquals("TV Storage", context.getString(R.string.orbit_step_system_cache))
        assertEquals("Restart", context.getString(R.string.orbit_step_restart))
        assertEquals("System Info", context.getString(R.string.orbit_step_updates))
        assertEquals("OPEN TV STORAGE SETTINGS", context.getString(R.string.storage_manage_cta))
        assertEquals("OPEN TV SETTINGS", context.getString(R.string.open_device_settings))
        assertEquals("OPEN PLAY STORE", context.getString(R.string.open_play_updates))
        assertEquals("RESTART TV NOW", context.getString(R.string.restart_now_cta))
        assertEquals("Confirm TV Restart?", context.getString(R.string.restart_confirm_title))
        assertEquals("RAM CLEAR", context.getString(R.string.home_wing_ram_title))
        assertEquals("CACHE CLEAN", context.getString(R.string.home_wing_cache_title))
        assertEquals("ACTIVE APPS", context.getString(R.string.home_wing_apps_title))
        assertEquals("DEEP SCAN", context.getString(R.string.home_wing_scan_title))
        assertEquals("START TV RESCUE", context.getString(R.string.home_start_rescue_title))
        assertEquals(
            "Trim signaled: 4 · +128 MB RAM · 12.0 KB cleaned",
            context.getString(R.string.result_closed_summary, 4, "128 MB", "12.0 KB"),
        )

        val arConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("ar"))
        }
        val arContext = context.createConfigurationContext(arConfig)
        assertEquals("TV RESCUE", arContext.getString(R.string.brand_lockup_title))
        assertEquals("إنقاذ التلفاز الآن", arContext.getString(R.string.rescue_my_tv))
        assertEquals("فحص شامل", arContext.getString(R.string.nav_deep_scan))
        assertEquals("إغلاق التطبيقات", arContext.getString(R.string.orbit_step_apps))
        assertEquals("فتح إعدادات التخزين في التلفاز", arContext.getString(R.string.storage_manage_cta))
        assertEquals("غير متاح على هذا التلفاز", arContext.getString(R.string.not_available_on_tv))
    }

    @Test
    fun `own cache cleaner scans and deletes temp files with progress callbacks`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cleaner = OwnCacheCleaner(context)

        val tempFile = File(context.cacheDir, "tv_rescue_temp.bin")
        tempFile.writeBytes(ByteArray(2048) { 1 })
        val codeTempFile = File(context.codeCacheDir, "shader_temp.bin")
        codeTempFile.writeBytes(ByteArray(1024) { 2 })
        assertTrue(tempFile.exists())
        assertTrue(codeTempFile.exists())

        val seenProgressPaths = mutableListOf<String>()
        val firstClean = cleaner.clear { progress ->
            seenProgressPaths.add(progress.currentPath)
        }
        assertTrue(firstClean.deletedBytes >= 3072L)
        assertTrue(firstClean.filesScanned >= 2)
        assertTrue(firstClean.filesDeleted >= 2)
        assertTrue(seenProgressPaths.isNotEmpty())
        assertEquals(0, firstClean.failures)
        assertFalse(tempFile.exists())
        assertFalse(codeTempFile.exists())

        val secondClean = cleaner.clear()
        assertEquals(0L, secondClean.deletedBytes)
        assertEquals(0, secondClean.filesDeleted)
        assertEquals(0, secondClean.failures)
    }

    @Test
    fun `system action bridge resolves internal storage settings and never uses ACTION_MANAGE_STORAGE`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.KILL_BACKGROUND_PROCESSES)

        val shadowPm = Shadows.shadowOf(app.packageManager)
        val settingsComponent = ComponentName("com.android.tv.settings", "com.android.tv.settings.SettingsActivity")
        shadowPm.addActivityIfNotPresent(settingsComponent)
        shadowPm.addIntentFilterForActivity(
            settingsComponent,
            IntentFilter(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply { addCategory("android.intent.category.DEFAULT") },
        )
        shadowPm.addIntentFilterForActivity(
            settingsComponent,
            IntentFilter(Settings.ACTION_SETTINGS).apply { addCategory("android.intent.category.DEFAULT") },
        )

        val bridge = SystemActionBridge(app)
        assertTrue(bridge.hasKillBackgroundPermission())
        assertFalse(bridge.canOfferAllCacheClear())
        assertFalse(bridge.openAppDetails(null, "com.nonexistent.tv.package"))
        assertFalse(bridge.canResolvePlayStoreUpdates())

        assertTrue(bridge.canOfferStorageSettings())
        val storageIntent = bridge.buildStorageSettingsIntent()
        assertNotNull(storageIntent)
        assertEquals(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, storageIntent?.action)
        assertNotEquals(StorageManager.ACTION_MANAGE_STORAGE, storageIntent?.action)
        assertTrue(bridge.canResolveTvSettings())
    }

    @Test
    fun `home screen symmetrical layout removes duplicate begin cta console and learn while routing deep scan cleanly`() {
        var startedSymptom: UserSymptom? = null
        var startedCloseQueue = false
        var openedApps = false
        var openedActiveApps = false
        var ramCleared = false
        var cacheCleaned = false
        var openedCacheStorage = false
        var openedDeepScan = false
        var openedRestart = false
        var openedHistory = false
        var openedSettings = false
        var toggledLang = false

        composeRule.setContent {
            TvRescueTheme {
                HomeScreen(
                    uiState = RescueUiState(
                        snapshot = DeviceSnapshot(
                            capturedAtMillis = 1000L,
                            memoryAvailableBytes = 960L * 1024 * 1024,
                            memoryTotalBytes = 2048L * 1024 * 1024,
                            memoryLowThresholdBytes = 240L * 1024 * 1024,
                            isLowMemoryFlag = false,
                            isLowRamDevice = true,
                            storageAvailableBytes = 4200L * 1024 * 1024,
                            storageTotalBytes = 8192L * 1024 * 1024,
                            allocatableCacheBytes = null,
                            ownCacheBytes = 0L,
                            capabilityMode = CapabilityMode.STANDARD_TV,
                            canLaunchAllCacheClear = false,
                            canLaunchStorageSettings = true,
                            thermalStatus = ThermalStatusBand.COOL,
                        ),
                        candidateApps = listOf(
                            AppCandidate("com.a", "App A", AppCategory.STREAMING, false, 1L, true, isLikelyActive = false, isNotForceStopped = true),
                            AppCandidate("com.b", "App B", AppCategory.STREAMING, false, 1L, true, isLikelyActive = false, isNotForceStopped = true),
                        ),
                        permissionsStatus = SystemPermissionsStatus(hasUsageStatsAccess = false),
                    ),
                    onStartRescue = { symptom -> startedSymptom = symptom },
                    onStartCloseAppsQueue = { startedCloseQueue = true },
                    onOpenApps = { openedApps = true },
                    onOpenActiveApps = { openedActiveApps = true },
                    onRamClear = { ramCleared = true },
                    onOpenCacheStorage = { openedCacheStorage = true },
                    onCacheClean = { cacheCleaned = true },
                    onOpenDeepScan = { openedDeepScan = true },
                    onOpenRestartGuide = { openedRestart = true },
                    onOpenHistory = { openedHistory = true },
                    onOpenSettings = { openedSettings = true },
                    onToggleLanguage = { toggledLang = true },
                )
            }
        }

        // Corner HUD & top header badges/icons (health, standard tier, refresh, standalone language) are removed
        composeRule.onNodeWithTag("home_hud_telemetry").assertDoesNotExist()
        composeRule.onNodeWithTag("home_health_score_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("home_tier_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("refresh_telemetry_button").assertDoesNotExist()
        composeRule.onNodeWithTag("language_quick_toggle").assertDoesNotExist()
        composeRule.onNodeWithText("2 Unstopped · Usage Off").assertIsDisplayed()
        composeRule.onNodeWithTag("rescue_my_tv_button").assertDoesNotExist()
        composeRule.onNodeWithTag("system_log_toggle_button").assertDoesNotExist()

        composeRule.onNodeWithTag("home_wing_ram").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("home_wing_cache").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("home_wing_apps").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("home_wing_scan").assertIsDisplayed().performTouchInput { click() }

        composeRule.waitForIdle()
        assertTrue(ramCleared)
        assertTrue(cacheCleaned)
        assertTrue(openedActiveApps)
        assertTrue(openedDeepScan)
        assertEquals(null, startedSymptom)

        // Single glowing Play orb triggers Rescue
        composeRule.onNodeWithTag("home_play_orb_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertEquals(UserSymptom.SLOW_TV, startedSymptom)

        // Hamburger menu houses Language, Settings, and all modules — never Learn
        composeRule.onNodeWithTag("nav_menu_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_learn").assertDoesNotExist()
        composeRule.onNodeWithTag("language_quick_toggle").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        openedDeepScan = false
        composeRule.onNodeWithTag("nav_menu_button").performTouchInput { click() }
        composeRule.onNodeWithTag("nav_deep_scan").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertTrue(openedDeepScan)

        composeRule.onNodeWithTag("nav_menu_button").performTouchInput { click() }
        composeRule.onNodeWithTag("nav_apps").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertTrue(openedApps)
        assertFalse(startedCloseQueue)

        composeRule.onNodeWithTag("nav_menu_button").performTouchInput { click() }
        composeRule.onNodeWithTag("nav_storage").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("nav_menu_button").performTouchInput { click() }
        composeRule.onNodeWithTag("nav_restart").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("nav_menu_button").performTouchInput { click() }
        composeRule.onNodeWithTag("nav_history").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("nav_menu_button").performTouchInput { click() }
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        assertTrue(toggledLang)
        assertTrue(openedSettings)
        assertTrue(openedCacheStorage)
        assertTrue(openedRestart)
        assertTrue(openedHistory)
    }

    @Test
    fun `rescue screen full-width stage renders health impact strip without aside and routes actions accurately`() {
        var clickedExternalSystemCleanup = false
        var openedInAppStorage = false
        var openedDeepScan = false
        var clickedCloseQueue = false
        var clickedCleanCache = false
        var launchedPkg: String? = null
        var dismissed = false
        var ranAgain = false
        var returnedHome = false

        val beforeSnap = DeviceSnapshot(
            capturedAtMillis = 900L,
            memoryAvailableBytes = 640L * 1024 * 1024,
            memoryTotalBytes = 2048L * 1024 * 1024,
            memoryLowThresholdBytes = 240L * 1024 * 1024,
            isLowMemoryFlag = false,
            isLowRamDevice = true,
            storageAvailableBytes = 3100L * 1024 * 1024,
            storageTotalBytes = 8192L * 1024 * 1024,
            allocatableCacheBytes = 120L * 1024 * 1024,
            ownCacheBytes = 4096L,
            capabilityMode = CapabilityMode.STANDARD_TV,
            canLaunchAllCacheClear = false,
            canLaunchStorageSettings = true,
            thermalStatus = ThermalStatusBand.COOL,
        )
        val afterSnap = beforeSnap.copy(
            capturedAtMillis = 1200L,
            memoryAvailableBytes = 768L * 1024 * 1024,
            ownCacheBytes = 0L,
        )

        val fakeState = RescueUiState(
            snapshot = afterSnap,
            baselineSnapshot = beforeSnap,
            candidateApps = listOf(
                AppCandidate(
                    packageName = "com.example.stream",
                    label = "StreamTV",
                    category = AppCategory.STREAMING,
                    isSystemApp = false,
                    lastUpdateTimeMillis = 1000L,
                    supportsAppDetails = true,
                    apkFootprintBytes = 42L * 1024L * 1024L,
                    isLikelyActive = true,
                )
            ),
            steps = listOf(
                RescueStepState(1, R.string.orbit_step_apps, ActionState.DONE, ActionProvenance.AUTOMATIC, detailText = UiText.Plain("Closed 2 apps"), metricBadge = "2"),
                RescueStepState(2, R.string.orbit_step_ram, ActionState.DONE, ActionProvenance.AUTOMATIC, detailText = UiText.Plain("+128 MB reclaimed"), metricBadge = "+128 MB"),
                RescueStepState(3, R.string.orbit_step_own_files, ActionState.DONE, ActionProvenance.AUTOMATIC, detailText = UiText.Plain("Removed 4.0 KB"), metricBadge = "4.0 KB"),
                RescueStepState(4, R.string.orbit_step_system_cache, ActionState.WAITING_FOR_USER, ActionProvenance.SYSTEM_MEDIATED, detailText = UiText.Plain("120 MB reclaimable"), metricBadge = "120 MB"),
                RescueStepState(5, R.string.orbit_step_restart, ActionState.DONE, ActionProvenance.AUTOMATIC, detailText = UiText.Resource(R.string.restart_not_needed), metricBadge = "OK"),
                RescueStepState(6, R.string.orbit_step_updates, ActionState.DONE, ActionProvenance.SYSTEM_MEDIATED, detailText = UiText.Resource(R.string.updates_ready_detail), metricBadge = "Ready"),
            ),
            result = RescueResult(
                outcomeType = RescueOutcomeType.SYSTEM_CACHE_AVAILABLE,
                completedActions = listOf("Check"),
                skippedActions = emptyList(),
                ownCacheBeforeBytes = 4096L,
                ownCacheDeletedBytes = 4096L,
                ownCacheFailures = 0,
                ownCacheFilesScanned = 1,
                ownCacheFilesDeleted = 1,
                allocatableCacheBytes = 120L * 1024L * 1024L,
                discoveredAppsCount = 1,
                activeAppsCount = 1,
                processesSignaledCount = 2,
                ramReclaimedBytes = 128L * 1024L * 1024L,
            ),
            feedbackMessageRes = R.string.storage_unavailable_fallback,
        )

        composeRule.setContent {
            TvRescueTheme {
                RescueScreen(
                    uiState = fakeState,
                    onCancelRescue = {},
                    onRunAgain = { ranAgain = true },
                    onRefreshTelemetry = {},
                    onCleanOwnCache = { clickedCleanCache = true },
                    onOpenSystemCleanup = { clickedExternalSystemCleanup = true },
                    onOpenAppRecovery = {},
                    onStartCloseAppsQueue = { clickedCloseQueue = true },
                    onLaunchCurrentQueueApp = {},
                    onSkipCurrentQueueApp = {},
                    onFinishCloseAppsQueue = {},
                    onLaunchAppDetails = { pkg -> launchedPkg = pkg },
                    onOpenRestartGuide = {},
                    onReturnHome = { returnedHome = true },
                    onDismissFeedback = { dismissed = true },
                    onOpenStorage = { openedInAppStorage = true },
                    onOpenDeepScan = { openedDeepScan = true },
                )
            }
        }

        composeRule.onNodeWithTag("rescue_health_summary_strip").assertDoesNotExist()
        composeRule.onNodeWithTag("dismiss_feedback_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("orbit_node_4").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("orbit_node_3").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("quick_app_chip_com.example.stream").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("rescue_close_apps_queue_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("rescue_deep_scan_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("run_rescue_again_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("result_return_home_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        assertTrue(dismissed)
        assertTrue(openedInAppStorage)
        assertTrue(openedDeepScan)
        assertFalse(clickedExternalSystemCleanup)
        assertTrue(clickedCloseQueue)
        assertTrue(clickedCleanCache)
        assertEquals("com.example.stream", launchedPkg)
        assertTrue(ranAgain)
        assertTrue(returnedHome)
    }

    @Test
    fun `deep scan screen displays health score 2x2 metrics and routes finding actions`() {
        val snap = DeviceSnapshot(
            capturedAtMillis = 1000L,
            memoryAvailableBytes = 260L * 1024 * 1024,
            memoryTotalBytes = 2048L * 1024 * 1024,
            memoryLowThresholdBytes = 240L * 1024 * 1024,
            isLowMemoryFlag = false,
            isLowRamDevice = true,
            storageAvailableBytes = 650L * 1024 * 1024,
            storageTotalBytes = 8192L * 1024 * 1024,
            allocatableCacheBytes = 64L * 1024 * 1024,
            ownCacheBytes = 8192L,
            ownCacheFileCount = 2,
            capabilityMode = CapabilityMode.STANDARD_TV,
            canLaunchAllCacheClear = false,
            canLaunchStorageSettings = true,
            thermalStatus = ThermalStatusBand.SEVERE,
            runningProcessesCount = 6,
            systemUptimeMillis = 90 * 60_000L,
            isPowerSaveMode = false,
        )
        val apps = listOf(
            AppCandidate(
                packageName = "com.example.stream",
                label = "StreamTV",
                category = AppCategory.STREAMING,
                isSystemApp = false,
                lastUpdateTimeMillis = 1000L,
                supportsAppDetails = true,
                apkFootprintBytes = 50L * 1024 * 1024,
                isLikelyActive = true,
                isNotForceStopped = true,
                cacheBytes = 96L * 1024 * 1024,
                dataBytes = 140L * 1024 * 1024,
            ),
        )
        val kernel = KernelMemoryAudit(
            pageCacheBytes = 320L * 1024 * 1024,
            buffersBytes = 24L * 1024 * 1024,
            reclaimableSlabBytes = 64L * 1024 * 1024,
            swapTotalBytes = 1024L * 1024 * 1024,
            swapFreeBytes = 128L * 1024 * 1024,
            cpuLoad1m = "1.82",
            cpuLoad5m = "1.45",
            cpuCores = 4,
            thermalHeadroomFraction = 0.78f,
            deviceModel = "Shield TV",
            androidVersion = "Android 14",
        )
        val report = HeadroomAnalyzer.buildDeepScanReport(
            snapshot = snap,
            permissions = SystemPermissionsStatus(hasUsageStatsAccess = true),
            discoveredApps = apps,
            kernelAudit = kernel,
        )
        val executedActions = mutableListOf<Pair<DeepScanActionType, String?>>()
        var managedAppPackage: String? = null
        var rescanned = false

        composeRule.setContent {
            TvRescueTheme {
                DeepScanScreen(
                    uiState = RescueUiState(
                        snapshot = snap,
                        permissionsStatus = SystemPermissionsStatus(hasUsageStatsAccess = true),
                        deepScanReport = report,
                    ),
                    onStartDeepScan = { rescanned = true },
                    onExecuteFindingAction = { action, targetPkg -> executedActions += action to targetPkg },
                    onOpenAppDetails = { pkg -> managedAppPackage = pkg },
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag("deep_scan_score_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_thermal_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_hw_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_mem_card").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_thermal_card").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_storage_card").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_consumers_card").assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_manage_app_com.example.stream").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("deep_scan_rescan_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("deep_scan_finding_swap_pressure").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_finding_app_cache_hog").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("deep_scan_action_mem_critical")
            .performScrollTo()
            .performTouchInput { click() }
        composeRule.waitForIdle()

        assertTrue(rescanned)
        assertEquals("com.example.stream", managedAppPackage)
        assertTrue(executedActions.any { it.first == DeepScanActionType.CLOSE_ACTIVE_APPS })
    }

    @Test
    fun `apps screen shows Usage Access banner when active filter lacks permission and supports close all`() {
        var clickedCloseBgNow = false
        var clickedGrantUsage = false

        val appsState = RescueUiState(
            appFilter = AppFilter.ACTIVE,
            candidateApps = listOf(
                AppCandidate("com.example.stream", "StreamTV", AppCategory.STREAMING, false, 1000L, true, isLikelyActive = true),
            ),
            permissionsStatus = SystemPermissionsStatus(
                hasUsageStatsAccess = false,
                canOpenAllAppsSettings = false,
            ),
        )

        composeRule.setContent {
            TvRescueTheme {
                AppsScreen(
                    uiState = appsState,
                    onSelectFilter = {},
                    onSelectApp = {},
                    onOpenAppControls = {},
                    onOpenAllAppsSettings = {},
                    onCloseBackgroundAppsNow = { clickedCloseBgNow = true },
                    onRefreshTelemetry = {},
                    onDismissFeedback = {},
                    loadAppIcon = { null },
                    onGrantUsageAccess = { clickedGrantUsage = true },
                )
            }
        }

        composeRule.onNodeWithTag("apps_usage_access_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("apps_grant_usage_access_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("apps_close_bg_now_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("open_all_apps_button").assertDoesNotExist()
        composeRule.waitForIdle()
        assertTrue(clickedGrantUsage)
        assertTrue(clickedCloseBgNow)
    }

    @Test
    fun `restart screen asks confirmation before triggering direct restart action`() {
        val showConfirmState = mutableStateOf(false)
        var confirmedRestart = false
        var cancelledRestart = false

        composeRule.setContent {
            TvRescueTheme {
                RestartScreen(
                    uiState = RescueUiState(
                        permissionsStatus = SystemPermissionsStatus(canOpenTvSettings = true),
                        showRestartConfirmDialog = showConfirmState.value,
                    ),
                    onOpenDeviceSettings = {},
                    onOpenPlayUpdates = {},
                    onRefreshTelemetry = {},
                    onDismissFeedback = {},
                    onRequestRestartConfirm = { showConfirmState.value = true },
                    onConfirmRestart = {
                        confirmedRestart = true
                        showConfirmState.value = false
                    },
                    onDismissRestartConfirm = {
                        cancelledRestart = true
                        showConfirmState.value = false
                    },
                )
            }
        }

        composeRule.onNodeWithTag("restart_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("restart_now_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("restart_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("restart_cancel_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertTrue(cancelledRestart)
        assertFalse(confirmedRestart)

        composeRule.onNodeWithTag("restart_now_button").performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("restart_confirm_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertTrue(confirmedRestart)
    }

    @Test
    fun `storage screen shows storage settings button only when resolvable`() {
        var openedSettings = false
        val storageState = RescueUiState(
            snapshot = DeviceSnapshot(
                capturedAtMillis = 1000L,
                memoryAvailableBytes = 900L * 1024 * 1024,
                memoryTotalBytes = 2048L * 1024 * 1024,
                memoryLowThresholdBytes = 240L * 1024 * 1024,
                isLowMemoryFlag = false,
                isLowRamDevice = true,
                storageAvailableBytes = 2000L * 1024 * 1024,
                storageTotalBytes = 8192L * 1024 * 1024,
                allocatableCacheBytes = 120L * 1024 * 1024,
                ownCacheBytes = 4096L,
                capabilityMode = CapabilityMode.STANDARD_TV,
                canLaunchAllCacheClear = false,
                canLaunchStorageSettings = true,
            ),
            permissionsStatus = SystemPermissionsStatus(canOpenStorageSettings = true),
        )

        composeRule.setContent {
            TvRescueTheme {
                StorageScreen(
                    uiState = storageState,
                    onCleanOwnCache = {},
                    onOpenSystemCleanup = {},
                    onOpenManageStorage = { openedSettings = true },
                    onRefreshTelemetry = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag("storage_manage_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertTrue(openedSettings)
    }

    @Test
    fun `rescue screen renders system confirmation state and reduce motion mode cleanly`() {
        val confirmationState = RescueUiState(
            pendingHandoff = HandoffType.APP_CONTROLS,
            reduceMotion = true,
            largeTextMode = true,
            steps = RescueViewModel.idleOrbitalStepTemplates(),
        )
        assertEquals(RescueCoreState.SYSTEM_CONFIRMATION, confirmationState.rescueCoreState)

        composeRule.setContent {
            TvRescueTheme(reduceMotion = true, largeTextMode = true) {
                RescueScreen(
                    uiState = confirmationState,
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
                )
            }
        }

        composeRule.onNodeWithTag("core_system_confirmation").assertIsDisplayed()
        composeRule.onNodeWithTag("orbit_node_6").assertIsDisplayed()
    }

    @Test
    fun `rescue screen renders guided close-all queue actions`() {
        var launchedCurrent = false
        var skippedCurrent = false
        var finishedQueue = false

        val runningQueueState = RescueUiState(
            isRescueRunning = false,
            progress = RescueProgressState(
                phaseIndex = 6,
                totalPhases = 6,
                progressFraction = 1f,
                statusText = UiText.Resource(R.string.progress_complete),
                filesScannedSoFar = 3,
                bytesCleanedSoFar = 8192L,
                appsScannedSoFar = 2,
                activeAppsFoundSoFar = 2,
                processesSignaledSoFar = 2,
            ),
            result = RescueResult(
                outcomeType = RescueOutcomeType.FROZEN_APP,
                completedActions = listOf("Cleared"),
                skippedActions = emptyList(),
                ownCacheBeforeBytes = 8192L,
                ownCacheDeletedBytes = 8192L,
                ownCacheFailures = 0,
                discoveredAppsCount = 2,
                activeAppsCount = 2,
                processesSignaledCount = 2,
                ramReclaimedBytes = 96L * 1024L * 1024L,
            ),
            closeAppsQueue = CloseAppsQueueState(
                queue = listOf(
                    AppCandidate("com.example.stream", "StreamTV", AppCategory.STREAMING, false, 1000L, true, isLikelyActive = true),
                    AppCandidate("com.example.game", "ArcadeTV", AppCategory.GAME, false, 900L, true, isLikelyActive = true),
                ),
                currentIndex = 0,
                isActive = true,
            ),
        )

        composeRule.setContent {
            TvRescueTheme {
                RescueScreen(
                    uiState = runningQueueState,
                    onCancelRescue = {},
                    onRunAgain = {},
                    onRefreshTelemetry = {},
                    onCleanOwnCache = {},
                    onOpenSystemCleanup = {},
                    onOpenAppRecovery = {},
                    onStartCloseAppsQueue = {},
                    onLaunchCurrentQueueApp = { launchedCurrent = true },
                    onSkipCurrentQueueApp = { skippedCurrent = true },
                    onFinishCloseAppsQueue = { finishedQueue = true },
                    onLaunchAppDetails = {},
                    onOpenRestartGuide = {},
                    onReturnHome = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag("queue_launch_app_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("queue_skip_app_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.onNodeWithTag("queue_finish_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        assertTrue(launchedCurrent)
        assertTrue(skippedCurrent)
        assertTrue(finishedQueue)
    }

    @Test
    fun `rescue view model runs live 6 phases deep scan restart confirm and sticky queue without demo mode`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.KILL_BACKGROUND_PROCESSES)

        val shadowPm = Shadows.shadowOf(app.packageManager)
        val ytPkg = "com.google.android.youtube.tv"
        val ytInfo = android.content.pm.PackageInfo().apply {
            packageName = ytPkg
            versionName = "2.0"
            applicationInfo = android.content.pm.ApplicationInfo().apply {
                packageName = ytPkg
                flags = android.content.pm.ApplicationInfo.FLAG_SYSTEM
                category = android.content.pm.ApplicationInfo.CATEGORY_VIDEO
                name = "YouTube TV"
            }
        }
        shadowPm.installPackage(ytInfo)
        val comp = ComponentName(ytPkg, "$ytPkg.MainActivity")
        shadowPm.addActivityIfNotPresent(comp)
        shadowPm.addIntentFilterForActivity(
            comp,
            IntentFilter(android.content.Intent.ACTION_MAIN).apply {
                addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER)
            },
        )

        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        Shadows.shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo(ytPkg, 2222, arrayOf(ytPkg)).apply {
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
                }
            )
        )

        val tempFile = File(app.cacheDir, "vm_real_cache.tmp")
        tempFile.writeBytes(ByteArray(4096) { 7 })

        val vm = RescueViewModel(app)
        val observedPhases = mutableListOf<Int>()
        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())

        // Verify quick language toggle + accessibility preference persistence
        vm.toggleQuickLanguage()
        vm.setReduceMotion(true)
        vm.setLargeTextMode(true)
        vm.setSoundMuted(true)
        val prefDeadline = System.currentTimeMillis() + 3000L
        while ((vm.uiState.value.locale != AppLocaleOption.ARABIC ||
                !vm.uiState.value.reduceMotion ||
                !vm.uiState.value.largeTextMode ||
                !vm.uiState.value.soundMuted) &&
            System.currentTimeMillis() < prefDeadline
        ) {
            mainLooper.idleFor(50, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        assertEquals(AppLocaleOption.ARABIC, vm.uiState.value.locale)
        assertTrue(vm.uiState.value.reduceMotion)
        assertTrue(vm.uiState.value.largeTextMode)
        assertTrue(vm.uiState.value.soundMuted)

        // Verify Deep Scan populates real DeepScanReport distinct from Rescue
        vm.startDeepScan()
        val deepDeadline = System.currentTimeMillis() + 6000L
        while ((vm.uiState.value.isDeepScanning || vm.uiState.value.deepScanReport == null) &&
            System.currentTimeMillis() < deepDeadline
        ) {
            mainLooper.idleFor(60, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        assertNotNull(vm.uiState.value.deepScanReport)
        assertTrue(vm.uiState.value.deepScanReport!!.totalDiscoveredApps >= 1)
        assertTrue(vm.uiState.value.deepScanReport!!.kernelAudit.cpuCores >= 1)
        assertTrue(vm.uiState.value.deepScanReport!!.kernelAudit.deviceModel.isNotBlank())

        // Verify Rescue flow runs all 6 phases and cleans own temp files
        vm.startRescue(UserSymptom.SLOW_TV)
        val deadline = System.currentTimeMillis() + 10000L
        while (vm.uiState.value.result == null && System.currentTimeMillis() < deadline) {
            mainLooper.idleFor(80, TimeUnit.MILLISECONDS)
            val phase = vm.uiState.value.progress.phaseIndex
            if (phase > 0 && observedPhases.lastOrNull() != phase) {
                observedPhases.add(phase)
            }
            Thread.sleep(10)
        }
        mainLooper.idleFor(300, TimeUnit.MILLISECONDS)

        val state = vm.uiState.value
        val result = state.result
        assertNotNull(result)
        assertEquals(6, state.steps.size)
        assertTrue(observedPhases.containsAll(listOf(1, 2, 3, 4, 5, 6)))
        assertEquals(1f, state.progress.progressFraction)
        assertTrue(state.progress.filesScannedSoFar >= 1)
        assertTrue(state.progress.bytesCleanedSoFar >= 4096L)
        assertTrue(result!!.ownCacheDeletedBytes >= 4096L)
        assertFalse(tempFile.exists())
        assertFalse(state.isRescueRunning)
        assertEquals(RescueCoreState.COMPLETE, state.rescueCoreState)

        // Verify Sticky Queue lifecycle
        vm.startCloseAppsQueue()
        val queueDeadline = System.currentTimeMillis() + 3000L
        while (!vm.uiState.value.closeAppsQueue.isActive && System.currentTimeMillis() < queueDeadline) {
            mainLooper.idleFor(50, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        assertTrue(vm.uiState.value.closeAppsQueue.isActive)
        val firstPkg = vm.uiState.value.closeAppsQueue.currentApp?.packageName
        assertNotNull(firstPkg)
        vm.skipCurrentQueueApp()
        assertTrue(vm.uiState.value.closeAppsQueue.skippedPackages.contains(firstPkg))
        vm.finishCloseAppsQueue()
        assertFalse(vm.uiState.value.closeAppsQueue.isActive)

        // Verify Restart confirmation dialog state toggles
        vm.openRestartConfirmDialog()
        assertTrue(vm.uiState.value.showRestartConfirmDialog)
        vm.dismissRestartConfirmDialog()
        assertFalse(vm.uiState.value.showRestartConfirmDialog)
    }

    @Test
    fun `tv buttons and cards invoke onClick exactly once per pointer click`() {
        var iconClicks = 0
        var pillClicks = 0
        var primaryClicks = 0
        var secondaryClicks = 0
        var cardClicks = 0

        composeRule.setContent {
            TvRescueTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.design.TvIconActionButton(
                        icon = Icons.Rounded.Home,
                        contentDescription = "menu",
                        onClick = { iconClicks++ },
                        testTag = "test_icon_btn",
                    )
                    com.example.design.TvSubtleUtilityPillButton(
                        label = "Pill",
                        icon = null,
                        onClick = { pillClicks++ },
                        testTag = "test_pill_btn",
                    )
                    com.example.design.TvPrimaryActionButton(
                        label = "Primary",
                        icon = Icons.Rounded.Home,
                        onClick = { primaryClicks++ },
                        testTag = "test_primary_btn",
                    )
                    com.example.design.TvSecondaryActionButton(
                        label = "Secondary",
                        icon = null,
                        onClick = { secondaryClicks++ },
                        testTag = "test_secondary_btn",
                    )
                    com.example.design.TvFocusableCard(
                        onClick = { cardClicks++ },
                        testTag = "test_card_btn",
                    ) {
                        androidx.tv.material3.Text("Card")
                    }
                }
            }
        }

        composeRule.onNodeWithTag("test_icon_btn").performTouchInput { click() }
        composeRule.onNodeWithTag("test_pill_btn").performTouchInput { click() }
        composeRule.onNodeWithTag("test_primary_btn").performTouchInput { click() }
        composeRule.onNodeWithTag("test_secondary_btn").performTouchInput { click() }
        composeRule.onNodeWithTag("test_card_btn").performTouchInput { click() }
        composeRule.waitForIdle()

        assertEquals("iconClicks", 1, iconClicks)
        assertEquals("pillClicks", 1, pillClicks)
        assertEquals("primaryClicks", 1, primaryClicks)
        assertEquals("secondaryClicks", 1, secondaryClicks)
        assertEquals("cardClicks", 1, cardClicks)
    }

    @Test
    fun `nav graph routes deep scan active apps wing close background apps and cache wing cleanly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)

        fun registerApp(pkg: String, label: String, flags: Int, category: Int) {
            val info = android.content.pm.PackageInfo().apply {
                packageName = pkg
                versionName = "1.0"
                applicationInfo = android.content.pm.ApplicationInfo().apply {
                    packageName = pkg
                    this.flags = flags
                    this.category = category
                    name = label
                }
            }
            shadowPm.installPackage(info)
            val comp = ComponentName(pkg, "$pkg.MainActivity")
            shadowPm.addActivityIfNotPresent(comp)
            shadowPm.addIntentFilterForActivity(
                comp,
                IntentFilter(android.content.Intent.ACTION_MAIN).apply {
                    addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER)
                },
            )
        }

        registerApp("com.google.android.youtube.tv", "YouTube TV", android.content.pm.ApplicationInfo.FLAG_SYSTEM, android.content.pm.ApplicationInfo.CATEGORY_VIDEO)
        registerApp("org.videolan.vlc", "VLC", 0, android.content.pm.ApplicationInfo.CATEGORY_VIDEO)

        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        Shadows.shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo("com.google.android.youtube.tv", 4100, arrayOf("com.google.android.youtube.tv")).apply {
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
                }
            )
        )

        val vm = RescueViewModel(app)
        vm.settleDelayMillis = 40L
        vm.setSoundMuted(true)
        vm.setReduceMotion(true)

        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())
        val setupDeadline = System.currentTimeMillis() + 3000L
        while (vm.uiState.value.candidateApps.isEmpty() && System.currentTimeMillis() < setupDeadline) {
            mainLooper.idleFor(50, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }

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

        // 1. Home "DEEP SCAN" wing routes directly to DeepScanScreen
        composeRule.onNodeWithTag("home_wing_scan").assertIsDisplayed().performTouchInput { click() }
        val deepDeadline = System.currentTimeMillis() + 5000L
        while ((vm.uiState.value.isDeepScanning || vm.uiState.value.deepScanReport == null) &&
            System.currentTimeMillis() < deepDeadline
        ) {
            mainLooper.idleFor(60, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("deep_scan_score_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_back").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        // 2. Home "ACTIVE APPS" wing opens AppsScreen filtered to ACTIVE with Close All button visible
        composeRule.onNodeWithTag("home_wing_apps").assertIsDisplayed().performTouchInput { click() }
        mainLooper.idleFor(200, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()

        assertEquals(AppFilter.ACTIVE, vm.uiState.value.appFilter)
        composeRule.onNodeWithTag("app_filter_active").assertIsDisplayed()
        composeRule.onNodeWithTag("apps_close_bg_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("app_candidate_com.google.android.youtube.tv").assertIsDisplayed()

        // 3. Empty filter ("GAMES") offers SHOW ALL TV APPS CTA and restores full list
        composeRule.onNodeWithTag("app_filter_games").performTouchInput { click() }
        composeRule.waitForIdle()
        assertEquals(AppFilter.GAMES, vm.uiState.value.appFilter)
        composeRule.onNodeWithTag("apps_show_all_filter_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        assertEquals(AppFilter.ALL, vm.uiState.value.appFilter)
        composeRule.onNodeWithTag("apps_candidate_list")
            .performScrollToNode(hasTestTag("app_candidate_org.videolan.vlc"))
        composeRule.onNodeWithTag("app_candidate_org.videolan.vlc").assertIsDisplayed()

        // 4. Clicking "CLOSE ALL BACKGROUND APPS" executes closure and navigates to RescueScreen results (no log overlay!)
        composeRule.onNodeWithTag("apps_close_bg_now_button").performTouchInput { click() }
        val closeDeadline = System.currentTimeMillis() + 6000L
        while ((vm.uiState.value.isRescueRunning || vm.uiState.value.result == null) &&
            System.currentTimeMillis() < closeDeadline
        ) {
            mainLooper.idleFor(100, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        composeRule.waitForIdle()

        assertNotNull(vm.uiState.value.result)
        assertNotNull(vm.uiState.value.result!!.settledAtMillis)
        composeRule.onNodeWithTag("system_log_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("rescue_health_summary_strip").assertDoesNotExist()
        composeRule.onNodeWithTag("result_return_home_button").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()

        // 5. Home "CACHE CLEAN" wing navigates to StorageScreen on finish
        composeRule.onNodeWithTag("home_wing_cache").assertIsDisplayed().performTouchInput { click() }
        val cacheDeadline = System.currentTimeMillis() + 6000L
        while (vm.uiState.value.isCacheCleaning && System.currentTimeMillis() < cacheDeadline) {
            mainLooper.idleFor(80, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("storage_clean_own_cache_button").assertIsDisplayed()

        // 6. Navigate back home and click "RAM CLEAR" wing -> executes close & routes to RescueScreen
        composeRule.onNodeWithTag("nav_back").assertIsDisplayed().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_wing_ram").assertIsDisplayed().performTouchInput { click() }
        val ramDeadline = System.currentTimeMillis() + 6000L
        while ((vm.uiState.value.isRescueRunning || vm.uiState.value.result == null) &&
            System.currentTimeMillis() < ramDeadline
        ) {
            mainLooper.idleFor(100, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        composeRule.waitForIdle()
        assertNotNull(vm.uiState.value.result)
        composeRule.onNodeWithTag("run_rescue_again_button").assertIsDisplayed()
    }

    @Test
    fun `home screen renders subtle progress indicators for RAM CLEAR and CACHE CLEAN only during active maintenance`() {
        val activeState = mutableStateOf(
            RescueUiState(
                isRamCleaning = false,
                isCacheCleaning = false,
            )
        )

        composeRule.setContent {
            TvRescueTheme {
                HomeScreen(
                    uiState = activeState.value,
                    onStartRescue = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_wing_ram_progress", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("home_wing_cache_progress", useUnmergedTree = true).assertDoesNotExist()

        activeState.value = RescueUiState(
            isRamCleaning = true,
            ramCleanProgress = 0.45f,
            isCacheCleaning = true,
            cacheCleanProgress = 0.72f,
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_wing_ram_progress", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.45f, 0f..1f))
        composeRule.onNodeWithTag("home_wing_cache_progress", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.72f, 0f..1f))
        composeRule.onNodeWithText("Reclaiming RAM · 45%").assertIsDisplayed()
        composeRule.onNodeWithText("Cleaning cache · 72%").assertIsDisplayed()
    }

    @Test
    fun `android telemetry adapter and active filter reflect live running processes and exclude stopped or idle apps`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)

        fun registerTvApp(
            pkg: String,
            label: String,
            flags: Int,
            category: Int,
        ) {
            val info = android.content.pm.PackageInfo().apply {
                packageName = pkg
                versionName = "1.0"
                applicationInfo = android.content.pm.ApplicationInfo().apply {
                    packageName = pkg
                    this.flags = flags
                    this.category = category
                    name = label
                }
            }
            shadowPm.installPackage(info)
            val comp = ComponentName(pkg, "$pkg.MainActivity")
            shadowPm.addActivityIfNotPresent(comp)
            shadowPm.addIntentFilterForActivity(
                comp,
                IntentFilter(android.content.Intent.ACTION_MAIN).apply {
                    addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER)
                },
            )
        }

        // Preinstalled TV streaming app actively running in OS process list -> active!
        registerTvApp(
            pkg = "com.google.android.youtube.tv",
            label = "YouTube TV",
            flags = android.content.pm.ApplicationInfo.FLAG_SYSTEM,
            category = android.content.pm.ApplicationInfo.CATEGORY_VIDEO,
        )
        // Third-party user streaming app that is NOT in running processes -> NOT active!
        registerTvApp(
            pkg = "com.example.idleplayer",
            label = "Idle Player",
            flags = 0,
            category = android.content.pm.ApplicationInfo.CATEGORY_VIDEO,
        )
        // Force-stopped app -> NOT active even if stale process info existed
        registerTvApp(
            pkg = "com.example.stoppedplayer",
            label = "Stopped Player",
            flags = android.content.pm.ApplicationInfo.FLAG_STOPPED,
            category = android.content.pm.ApplicationInfo.CATEGORY_VIDEO,
        )
        // Core TV settings utility -> NOT active kill candidate
        registerTvApp(
            pkg = "com.android.tv.settings",
            label = "Settings",
            flags = android.content.pm.ApplicationInfo.FLAG_SYSTEM,
            category = android.content.pm.ApplicationInfo.CATEGORY_UNDEFINED,
        )

        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        Shadows.shadowOf(am).setProcesses(
            listOf(
                ActivityManager.RunningAppProcessInfo("com.google.android.youtube.tv", 3001, arrayOf("com.google.android.youtube.tv")).apply {
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
                },
                ActivityManager.RunningAppProcessInfo("com.example.stoppedplayer", 3002, arrayOf("com.example.stoppedplayer")).apply {
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND
                },
                ActivityManager.RunningAppProcessInfo("com.android.tv.settings", 3003, arrayOf("com.android.tv.settings")).apply {
                    importance = ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND
                },
            )
        )

        val adapter = AndroidDeviceTelemetryAdapter(
            context = app,
            ownCacheCleaner = OwnCacheCleaner(app),
            systemActionBridge = SystemActionBridge(app),
        )
        val discovered = adapter.discoverCandidateApps()

        val yt = discovered.firstOrNull { it.packageName == "com.google.android.youtube.tv" }
        val idle = discovered.firstOrNull { it.packageName == "com.example.idleplayer" }
        val stopped = discovered.firstOrNull { it.packageName == "com.example.stoppedplayer" }
        val settings = discovered.firstOrNull { it.packageName == "com.android.tv.settings" }

        assertNotNull(yt)
        assertTrue("Running TV streaming app should be active", yt!!.isLikelyActive)
        assertNotNull(idle)
        assertFalse("Idle app with no running process or usage signal must NOT be guessed active", idle!!.isLikelyActive)
        assertNotNull(stopped)
        assertFalse("FLAG_STOPPED app must not be marked active", stopped!!.isLikelyActive)
        assertNotNull(settings)
        assertFalse("Core settings package must not be marked active", settings!!.isLikelyActive)

        composeRule.setContent {
            TvRescueTheme {
                AppsScreen(
                    uiState = RescueUiState(
                        candidateApps = discovered,
                        appFilter = AppFilter.ACTIVE,
                    ),
                    onSelectFilter = {},
                    onSelectApp = {},
                    onOpenAppControls = {},
                    onOpenAllAppsSettings = {},
                    onRefreshTelemetry = {},
                    onDismissFeedback = {},
                    loadAppIcon = { null },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_candidate_com.google.android.youtube.tv").assertIsDisplayed()
        composeRule.onNodeWithTag("app_candidate_com.example.idleplayer").assertDoesNotExist()
        composeRule.onNodeWithTag("app_candidate_com.example.stoppedplayer").assertDoesNotExist()
    }

    @Test
    fun `apps screen active filter falls back to unstopped apps when Usage Access is off and Android hides processes`() {
        val candidates = listOf(
            AppCandidate(
                packageName = "com.example.unstopped",
                label = "Unstopped Stream",
                category = AppCategory.STREAMING,
                isSystemApp = false,
                lastUpdateTimeMillis = 1000L,
                supportsAppDetails = true,
                isLikelyActive = false,
                activityStatus = com.example.domain.model.AppActivityStatus.UNSTOPPED,
                isNotForceStopped = true,
            ),
            AppCandidate(
                packageName = "com.example.forcestopped",
                label = "Stopped Stream",
                category = AppCategory.STREAMING,
                isSystemApp = false,
                lastUpdateTimeMillis = 900L,
                supportsAppDetails = true,
                isLikelyActive = false,
                activityStatus = com.example.domain.model.AppActivityStatus.FORCE_STOPPED,
                isNotForceStopped = false,
            ),
        )

        composeRule.setContent {
            TvRescueTheme {
                AppsScreen(
                    uiState = RescueUiState(
                        candidateApps = candidates,
                        appFilter = AppFilter.ACTIVE,
                        permissionsStatus = SystemPermissionsStatus(hasUsageStatsAccess = false),
                    ),
                    onSelectFilter = {},
                    onSelectApp = {},
                    onOpenAppControls = {},
                    onOpenAllAppsSettings = {},
                    onRefreshTelemetry = {},
                    onDismissFeedback = {},
                    loadAppIcon = { null },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("apps_usage_access_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("apps_start_close_queue_button").assertIsDisplayed()
        composeRule.onNodeWithTag("app_candidate_com.example.unstopped").assertIsDisplayed()
        composeRule.onNodeWithTag("app_candidate_com.example.forcestopped").assertDoesNotExist()
    }

    @Test
    fun `orbital rescue stage has zero bounding-box overlap between header, center circle, 6 nodes, and populated 5-button bottom actions`() {
        val state = RescueUiState(
            isRescueRunning = false,
            steps = RescueViewModel.idleOrbitalStepTemplates(),
            candidateApps = listOf(
                AppCandidate("com.stream.tv", "Stream TV", AppCategory.STREAMING, false, 1L, true, isLikelyActive = true),
                AppCandidate("com.game.tv", "Arcade TV", AppCategory.GAME, false, 1L, true, isLikelyActive = true),
            ),
            result = RescueResult(
                outcomeType = RescueOutcomeType.RECOVERED,
                completedActions = listOf("Close Apps: 2"),
                skippedActions = emptyList(),
                ownCacheBeforeBytes = 1024L,
                ownCacheDeletedBytes = 1024L,
                ownCacheFailures = 0,
                discoveredAppsCount = 4,
                activeAppsCount = 2,
                processesSignaledCount = 2,
                ramReclaimedBytes = 64L * 1024L * 1024L,
                restartedAfterSettleCount = 1,
                durableReclaimedBytes = 48L * 1024L * 1024L,
            ),
        )
        composeRule.setContent {
            TvRescueTheme(reduceMotion = true) {
                RescueScreen(
                    uiState = state,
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rescue_health_summary_strip").assertDoesNotExist()
        composeRule.onNodeWithTag("refresh_telemetry_button").assertDoesNotExist()
        composeRule.onNodeWithText("TV READY").assertDoesNotExist()
        composeRule.onNodeWithTag("rescue_close_apps_queue_button").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_app_chip_com.stream.tv").assertIsDisplayed()
        composeRule.onNodeWithTag("rescue_deep_scan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("run_rescue_again_button").assertIsDisplayed()
        composeRule.onNodeWithTag("result_return_home_button").assertIsDisplayed()

        val headerBackRect = composeRule.onNodeWithTag("nav_back").fetchSemanticsNode().boundsInRoot
        val centerRect = composeRule.onNodeWithTag("orbit_center_stage").fetchSemanticsNode().boundsInRoot
        val bottomRect = composeRule.onNodeWithTag("rescue_bottom_actions").fetchSemanticsNode().boundsInRoot
        assertFalse("Center orbit must not overlap bottom actions", centerRect.overlaps(bottomRect))
        assertFalse("Header must not overlap center orbit", headerBackRect.overlaps(centerRect))

        val nodeRects = (1..6).map { idx ->
            composeRule.onNodeWithTag("orbit_node_$idx").fetchSemanticsNode().boundsInRoot
        }
        nodeRects.forEachIndexed { i, rect ->
            assertFalse("Orbit node ${i + 1} must not overlap header", rect.overlaps(headerBackRect))
            assertFalse("Orbit node ${i + 1} must not overlap center stage", rect.overlaps(centerRect))
            assertFalse("Orbit node ${i + 1} must not overlap bottom actions", rect.overlaps(bottomRect))
            for (j in (i + 1) until nodeRects.size) {
                assertFalse("Orbit node ${i + 1} must not overlap node ${j + 1}", rect.overlaps(nodeRects[j]))
            }
        }
    }

    @Test
    fun `weighted health score applies exact 30-25-15-10-10-10 weights and prioritized recommendations`() {
        val snap = DeviceSnapshot(
            capturedAtMillis = 1000L,
            memoryAvailableBytes = 150L * 1024L * 1024L,
            memoryTotalBytes = 1000L * 1024L * 1024L,
            memoryLowThresholdBytes = 100L * 1024L * 1024L,
            isLowMemoryFlag = false,
            isLowRamDevice = true,
            storageAvailableBytes = 500L * 1024L * 1024L,
            storageTotalBytes = 10_000L * 1024L * 1024L, // 5% free (<20%!)
            allocatableCacheBytes = 0L,
            ownCacheBytes = 0L,
            ownCacheFileCount = 0,
            capabilityMode = CapabilityMode.STANDARD_TV,
            canLaunchAllCacheClear = false,
            canLaunchStorageSettings = true,
            thermalStatus = ThermalStatusBand.COOL,
            systemUptimeMillis = 72L * 3_600_000L,
        )
        val kernelAudit = KernelMemoryAudit(psiSomeAvg10 = 15f)
        val breakdown = HeadroomAnalyzer.computeWeightedHealthScore(
            snapshot = snap,
            activeAppsCount = 4,
            unstoppedAppsCount = 5,
            kernelAudit = kernelAudit,
            networkDiagnostics = NetworkDiagnostics(isConnected = true, streamingVerdict = StreamingVerdict.READY_4K),
        )!!

        val expected = kotlin.math.round(
            breakdown.storageScore * 0.30 +
                breakdown.backgroundScore * 0.25 +
                breakdown.ramPsiScore * 0.15 +
                breakdown.thermalScore * 0.10 +
                breakdown.uptimeScore * 0.10 +
                breakdown.networkScore * 0.10
        ).toInt().coerceIn(0, 100)
        assertEquals(expected, breakdown.overallScore)

        val recs = HeadroomAnalyzer.buildPriorityRecommendations(
            snapshot = snap,
            activeAppsCount = 4,
            unstoppedAppsCount = 5,
            kernelAudit = kernelAudit,
            networkDiagnostics = NetworkDiagnostics(isConnected = true),
            tweaksState = SpeedUpTweaksState(),
            hasUsageStatsAccess = false,
            shellTier = CapabilityTier.TIER_0_STANDARD,
        )
        assertTrue(recs.any { it.id == "rec_storage_low" })
        assertTrue(recs.any { it.id == "rec_bg_apps" })
        assertTrue(recs.any { it.id == "rec_tier1_setup" })
    }

    @Test
    fun `protected apps policy protects core tv packages and user-pinned apps persisted in Room`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TvRescueDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = LocalMaintenanceRepository(db)
            repo.setAppProtected("com.example.userfav", "User Fav", protect = true)

            val selfDecision = ProtectedAppsPolicy.evaluate(
                packageName = context.packageName,
                selfPackageName = context.packageName,
                defaultLauncherPackage = "com.google.android.tvlauncher",
            )
            assertTrue(selfDecision.isProtected && selfDecision.isImmutableCore)

            val launcherDecision = ProtectedAppsPolicy.evaluate(
                packageName = "com.google.android.tvlauncher",
                selfPackageName = context.packageName,
                defaultLauncherPackage = "com.google.android.tvlauncher",
            )
            assertTrue(launcherDecision.isProtected && launcherDecision.isImmutableCore)

            val userPinnedDecision = ProtectedAppsPolicy.evaluate(
                packageName = "com.example.userfav",
                selfPackageName = context.packageName,
                defaultLauncherPackage = "com.google.android.tvlauncher",
                userProtectedPackages = setOf("com.example.userfav"),
            )
            assertTrue(userPinnedDecision.isProtected)
            assertFalse(userPinnedDecision.isImmutableCore)

            val targets = HeadroomAnalyzer.selectSmartMemoryTargets(
                listOf(
                    AppCandidate("com.google.android.tvlauncher", "Launcher", AppCategory.UTILITY, true, 0L, true, isProtected = true, isLikelyActive = true),
                    AppCandidate("com.example.userfav", "User Fav", AppCategory.STREAMING, false, 0L, true, isProtected = true, isLikelyActive = true),
                    AppCandidate("com.example.heavy", "Heavy App", AppCategory.STREAMING, false, 0L, true, isProtected = false, isLikelyActive = true),
                )
            )
            assertEquals(listOf("com.example.heavy"), targets.map { it.packageName })
        } finally {
            db.close()
        }
    }

    @Test
    fun `tweaks snapshot undo and bloatware room backup restore work end to end`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TvRescueDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val executedCommands = mutableListOf<String>()
        val fakeGateway = object : PrivilegedShellGateway {
            override val status: StateFlow<PrivilegedShellStatus> = MutableStateFlow(
                PrivilegedShellStatus(tier = CapabilityTier.TIER_1_PRIVILEGED_SHELL, adbConnected = true, adbPort = 5555)
            )
            override suspend fun probeCapabilities() = status.value
            override suspend fun runCommand(command: String): ShellCommandResult {
                executedCommands += command
                return ShellCommandResult(true, 0, "ok")
            }
            override suspend fun connectAdbLoopback(port: Int) = ShellCommandResult(true, 0, "connected")
            override suspend fun disconnectAdb() {}
            override suspend fun discoverAdbPort(): Int? = 5555
            override suspend fun forceStopPackage(packageName: String) = runCommand("am force-stop $packageName")
            override suspend fun trimCaches(targetBytes: Long) = runCommand("pm trim-caches $targetBytes")
            override suspend fun disablePackageUser0(packageName: String) = runCommand("pm disable-user --user 0 $packageName")
            override suspend fun enablePackage(packageName: String) = runCommand("pm enable $packageName")
            override suspend fun putGlobalSetting(key: String, value: String) = runCommand("settings put global $key $value")
            override suspend fun setStandbyBucket(packageName: String, bucket: String) = runCommand("am set-standby-bucket $packageName $bucket")
            override suspend fun setAppOpsBackground(packageName: String, ignore: Boolean) = runCommand("cmd appops set $packageName RUN_IN_BACKGROUND ignore")
            override suspend fun rebootDevice() = runCommand("svc power reboot")
        }

        try {
            val repo = LocalMaintenanceRepository(db)
            val manager = TweaksAndSafManager(context, fakeGateway, repo)

            // Tweak snapshot + undo
            assertTrue(manager.applyAnimationPreset(AnimationScaleOption.FAST_0_5X))
            val snapshots = repo.getTweakSnapshotsOnce()
            assertEquals(3, snapshots.size)
            assertTrue(manager.restoreAnimationSnapshots())
            assertTrue(repo.getTweakSnapshotsOnce().isEmpty())

            // Bloatware catalog + backup restore
            val entry = OemBloatwareCatalog.lookup("com.sony.dtv.demos", isImmutableCore = false)
            assertNotNull(entry)
            assertEquals(BloatwareSafety.SAFE, entry!!.safety)

            repo.saveBloatwareBackup("com.sony.dtv.demos", "Sony Demo", "Sony")
            val backups = repo.getBloatwareBackupsOnce()
            assertEquals(1, backups.size)
            for (b in backups) {
                if (fakeGateway.enablePackage(b.packageName).success) {
                    repo.removeBloatwareBackup(b.packageName)
                }
            }
            assertTrue(repo.getBloatwareBackupsOnce().isEmpty())
            assertTrue(executedCommands.any { it.contains("pm enable com.sony.dtv.demos") })
        } finally {
            db.close()
        }
    }

    @Test
    fun `network, storage low-target banner, tweaks, bloatware, and tier setup screens render interactive actions`() {
        val sampleState = RescueUiState(
            snapshot = DeviceSnapshot(
                capturedAtMillis = 1000L,
                memoryAvailableBytes = 800L * 1024L * 1024L,
                memoryTotalBytes = 2048L * 1024L * 1024L,
                memoryLowThresholdBytes = 200L * 1024L * 1024L,
                isLowMemoryFlag = false,
                isLowRamDevice = false,
                storageAvailableBytes = 800L * 1024L * 1024L,
                storageTotalBytes = 8192L * 1024L * 1024L,
                allocatableCacheBytes = 64L * 1024L * 1024L,
                ownCacheBytes = 4096L,
                ownCacheFileCount = 1,
                capabilityMode = CapabilityMode.STANDARD_TV,
                canLaunchAllCacheClear = false,
                canLaunchStorageSettings = true,
                thermalStatus = ThermalStatusBand.COOL,
            ),
            modules = MaintenanceModulesState(
                shellStatus = PrivilegedShellStatus(
                    tier = CapabilityTier.TIER_0_STANDARD,
                    transport = ShellTransport.NONE,
                    discoveredAdbPort = 39881,
                ),
                storageFreePercent = 10,
                storageBelow20Percent = true,
                storageCategories = listOf(
                    StorageCategoryItem("apps", R.string.storage_cat_apps, 2_000_000_000L),
                    StorageCategoryItem("free", R.string.storage_cat_free, 800_000_000L),
                ),
                unusedApps = listOf(
                    UnusedAppCandidate("com.example.oldgame", "Old Game", 42, 320_000_000L, true),
                ),
                networkDiagnostics = NetworkDiagnostics(
                    isConnected = true,
                    isWifi = true,
                    transportLabel = "Wi-Fi",
                    downloadMbps = 34.5,
                    latencyMs = 18L,
                    jitterMs = 3L,
                    streamingVerdict = StreamingVerdict.READY_4K,
                    dnsProbes = listOf(
                        DnsServerProbe("cloudflare", "Cloudflare 1.1.1.1", "1.1.1.1", "one.one.one.one", 14L, true),
                    ),
                ),
                speedUpTweaks = SpeedUpTweaksState(hasSnapshotBackup = true),
            ),
        )

        var benchmarkTriggered = false
        var safPickTriggered = false
        var uninstallPkg: String? = null
        var discoverTriggered = false
        val activeScreen = mutableStateOf(0)

        composeRule.setContent {
            TvRescueTheme {
                when (activeScreen.value) {
                    0 -> StorageScreen(
                        uiState = sampleState,
                        onCleanOwnCache = {},
                        onOpenSystemCleanup = {},
                        onOpenManageStorage = {},
                        onRefreshTelemetry = {},
                        onDismissFeedback = {},
                        onPickSafFolder = { safPickTriggered = true },
                        onUninstallPackage = { uninstallPkg = it },
                    )
                    1 -> NetworkScreen(
                        uiState = sampleState,
                        onRunBenchmark = { benchmarkTriggered = true },
                        onApplyPrivateDns = {},
                        onOpenNetworkSettings = {},
                        onOpenTierSetup = {},
                        onDismissFeedback = {},
                    )
                    else -> TierSetupScreen(
                        uiState = sampleState,
                        onProbeCapabilities = {},
                        onDiscoverAdbPort = { discoverTriggered = true },
                        onConnectAdbPort = {},
                        onDisconnectAdb = {},
                        onOpenShizuku = {},
                        onOpenDeveloperOptions = {},
                        onDismissFeedback = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("storage_low_warning_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("storage_category_breakdown").assertIsDisplayed()
        composeRule.onNodeWithTag("storage_saf_scan_button").performTouchInput { click() }
        composeRule.onNodeWithTag("storage_uninstall_com.example.oldgame").performTouchInput { click() }
        assertTrue(safPickTriggered)
        assertEquals("com.example.oldgame", uninstallPkg)

        activeScreen.value = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("network_verdict_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("network_run_benchmark_button").performTouchInput { click() }
        composeRule.onNodeWithTag("dns_option_cloudflare").assertIsDisplayed()
        assertTrue(benchmarkTriggered)

        activeScreen.value = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tier_status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("tier_adb_discover_button").performTouchInput { click() }
        assertTrue(discoverTriggered)
    }

    @Test
    fun `clicking Own Files orbit node cleans real cache and shows visible feedback banner even when already clean`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RescueViewModel(app)
        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())

        val tempFile = File(app.cacheDir, "own_files_click_test.tmp")
        tempFile.writeBytes(ByteArray(4096) { 3 })
        assertTrue(tempFile.exists())

        composeRule.setContent {
            val state by vm.uiState.collectAsState()
            TvRescueTheme(reduceMotion = true) {
                RescueScreen(
                    uiState = state,
                    onCancelRescue = {},
                    onRunAgain = {},
                    onRefreshTelemetry = vm::refreshTelemetry,
                    onCleanOwnCache = vm::cleanOwnCacheStandalone,
                    onOpenSystemCleanup = {},
                    onOpenAppRecovery = {},
                    onStartCloseAppsQueue = {},
                    onLaunchCurrentQueueApp = {},
                    onSkipCurrentQueueApp = {},
                    onFinishCloseAppsQueue = {},
                    onLaunchAppDetails = {},
                    onOpenRestartGuide = {},
                    onReturnHome = {},
                    onDismissFeedback = vm::clearFeedbackMessage,
                )
            }
        }
        composeRule.waitForIdle()

        // Click via touch input on "Own Files" (orbit_node_3) while cache file exists
        composeRule.onNodeWithTag("orbit_node_3").assertIsDisplayed().performTouchInput { click() }

        val cleanDeadline = System.currentTimeMillis() + 5000L
        while ((vm.uiState.value.isCacheCleaning || vm.uiState.value.feedbackText == null) &&
            System.currentTimeMillis() < cleanDeadline
        ) {
            mainLooper.idleFor(50, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        composeRule.waitForIdle()

        assertFalse("Temp cache file must be deleted by clicking Own Files", tempFile.exists())
        composeRule.onNodeWithTag("feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_banner_text").assertTextContains("4.0 KB", substring = true)

        // Dismiss feedback banner, then click Own Files again via D-pad/accessibility performClick() when cache is 0 B
        composeRule.onNodeWithTag("dismiss_feedback_button").performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feedback_banner").assertDoesNotExist()

        composeRule.onNodeWithTag("orbit_node_3").performClick()

        val reCleanDeadline = System.currentTimeMillis() + 5000L
        while ((vm.uiState.value.isCacheCleaning || vm.uiState.value.feedbackText == null) &&
            System.currentTimeMillis() < reCleanDeadline
        ) {
            mainLooper.idleFor(50, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_banner_text").assertTextContains("0 B", substring = true)
    }
}
