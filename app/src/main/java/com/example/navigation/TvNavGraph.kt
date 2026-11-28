package com.example.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.egyphs.tvrescue.R
import com.example.ads.AdManager
import com.example.design.LocalReduceMotion
import com.example.design.TvHeader
import com.example.design.TvOverscanCanvas
import com.example.domain.model.DeepScanActionType
import com.example.domain.model.RecommendationActionType
import com.example.domain.model.RescueUiState
import com.example.domain.model.UserSymptom
import com.example.feature.apps.AppsScreen
import com.example.feature.bloatware.BloatwareScreen
import com.example.feature.deepscan.DeepScanScreen
import com.example.feature.history.HistoryScreen
import com.example.feature.home.HomeScreen
import com.example.feature.network.NetworkScreen
import com.example.feature.rescue.RescueScreen
import com.example.feature.rescue.RescueViewModel
import com.example.feature.restart.RestartScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.storage.StorageScreen
import com.example.feature.tiersetup.TierSetupScreen
import com.example.feature.tweaks.TweaksScreen

object TvRoutes {
    const val HOME = "home"
    const val RESCUE = "rescue"
    const val DEEP_SCAN = "deep_scan"
    const val APPS = "apps"
    const val STORAGE = "storage"
    const val NETWORK = "network"
    const val TWEAKS = "tweaks"
    const val BLOATWARE = "bloatware"
    const val TIER_SETUP = "tier_setup"
    const val RESTART = "restart"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

@Composable
fun TvNavGraph(
    uiState: RescueUiState,
    viewModel: RescueViewModel,
    launchSystemIntentForResult: (Intent) -> Unit,
    modifier: Modifier = Modifier,
    activity: Activity? = null,
    onPickSafFolder: () -> Unit = {},
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: TvRoutes.HOME
    val context = LocalContext.current
    val resolvedActivity = activity ?: context.findActivity()
    val reduceMotion = LocalReduceMotion.current

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToRescue() {
        navController.navigate(TvRoutes.RESCUE) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    var isHandlingBack = remember { mutableStateOf(false) }
    BackHandler(enabled = true) {
        if (isHandlingBack.value) return@BackHandler
        isHandlingBack.value = true
        try {
            when (currentRoute) {
                TvRoutes.HOME -> {
                    // On home, back exits to TV home screen (predictive back gesture)
                    resolvedActivity?.onBackPressed()
                }
                TvRoutes.RESCUE -> {
                    // Back from rescue returns to home
                    navController.popBackStack(TvRoutes.HOME, inclusive = false)
                }
                else -> {
                    navController.popBackStack(TvRoutes.HOME, inclusive = false)
                }
            }
        } finally {
            isHandlingBack.value = false
        }
    }

    val isMainStageRoute = currentRoute == TvRoutes.HOME || currentRoute == TvRoutes.RESCUE

    TvOverscanCanvas(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isMainStageRoute) {
                    TvHeader(
                        onToggleLanguage = viewModel::toggleQuickLanguage,
                        onOpenSettings = {
                            if (currentRoute != TvRoutes.SETTINGS) {
                                navigateTopLevel(TvRoutes.SETTINGS)
                            }
                        },
                        isRefreshing = uiState.isRefreshing || uiState.isDeepScanning,
                        onRefreshTelemetry = when (currentRoute) {
                            TvRoutes.DEEP_SCAN -> viewModel::startDeepScan
                            TvRoutes.NETWORK -> viewModel::runNetworkBenchmark
                            TvRoutes.APPS, TvRoutes.STORAGE, TvRoutes.RESTART -> viewModel::refreshTelemetry
                            else -> null
                        },
                        onBackClick = {
                            viewModel.clearFeedbackMessage()
                            navController.popBackStack()
                        },
                        backTitle = screenTitleForRoute(currentRoute),
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = TvRoutes.HOME,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    enterTransition = { fadeIn(animationSpec = tween(if (reduceMotion) 120 else 200)) },
                    exitTransition = { fadeOut(animationSpec = tween(if (reduceMotion) 100 else 160)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(if (reduceMotion) 120 else 200)) },
                    popExitTransition = { fadeOut(animationSpec = tween(if (reduceMotion) 100 else 160)) },
                ) {
                    composable(TvRoutes.HOME) {
                        HomeScreen(
                            uiState = uiState,
                            onStartRescue = { symptom: UserSymptom ->
                                viewModel.startRescue(symptom)
                                navigateToRescue()
                            },
                            onStartCloseAppsQueue = {
                                viewModel.startCloseAppsQueue()
                                navigateTopLevel(TvRoutes.APPS)
                            },
                            onOpenApps = {
                                viewModel.prepareActiveAppsView(preferActiveFilter = false)
                                navigateTopLevel(TvRoutes.APPS)
                            },
                            onOpenActiveApps = {
                                viewModel.prepareActiveAppsView(preferActiveFilter = true)
                                navigateTopLevel(TvRoutes.APPS)
                            },
                            onRamClear = {
                                viewModel.closeBackgroundAppsStandalone {
                                    if (navController.currentBackStackEntry?.destination?.route == TvRoutes.HOME) {
                                        navigateToRescue()
                                    }
                                }
                            },
                            onOpenCacheStorage = {
                                navigateTopLevel(TvRoutes.STORAGE)
                            },
                            onCacheClean = {
                                viewModel.cleanOwnCacheStandalone {
                                    if (navController.currentBackStackEntry?.destination?.route == TvRoutes.HOME) {
                                        navigateTopLevel(TvRoutes.STORAGE)
                                    }
                                }
                            },
                            onOpenDeepScan = {
                                viewModel.startDeepScan()
                                navigateTopLevel(TvRoutes.DEEP_SCAN)
                            },
                            onOpenRestartGuide = {
                                navigateTopLevel(TvRoutes.RESTART)
                            },
                            onOpenNetwork = {
                                navigateTopLevel(TvRoutes.NETWORK)
                            },
                            onOpenTweaks = {
                                navigateTopLevel(TvRoutes.TWEAKS)
                            },
                            onOpenBloatware = {
                                navigateTopLevel(TvRoutes.BLOATWARE)
                            },
                            onOpenTierSetup = {
                                navigateTopLevel(TvRoutes.TIER_SETUP)
                            },
                            onOpenHistory = {
                                navigateTopLevel(TvRoutes.HISTORY)
                            },
                            onOpenSettings = {
                                navigateTopLevel(TvRoutes.SETTINGS)
                            },
                            onToggleLanguage = viewModel::toggleQuickLanguage,
                            onRefreshTelemetry = viewModel::refreshTelemetry,
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                        )
                    }

                    composable(TvRoutes.RESCUE) {
                        RescueScreen(
                            uiState = uiState,
                            onCancelRescue = {
                                viewModel.cancelRescue()
                                navController.popBackStack(TvRoutes.HOME, inclusive = false)
                            },
                            onRunAgain = {
                                viewModel.startRescue(uiState.selectedSymptom)
                            },
                            onRefreshTelemetry = viewModel::refreshTelemetry,
                            onCleanOwnCache = viewModel::cleanOwnCacheStandalone,
                            onOpenSystemCleanup = {
                                viewModel.buildClearCacheIntentOrLaunchStorageSettings(
                                    activity = resolvedActivity,
                                    launchForResult = launchSystemIntentForResult,
                                )
                            },
                            onOpenAppRecovery = {
                                viewModel.prepareActiveAppsView(preferActiveFilter = false)
                                navigateTopLevel(TvRoutes.APPS)
                            },
                            onStartCloseAppsQueue = viewModel::startCloseAppsQueue,
                            onLaunchCurrentQueueApp = {
                                viewModel.launchCurrentQueueApp(resolvedActivity)
                            },
                            onSkipCurrentQueueApp = viewModel::skipCurrentQueueApp,
                            onFinishCloseAppsQueue = viewModel::finishCloseAppsQueue,
                            onLaunchAppDetails = { pkg ->
                                viewModel.launchAppDetails(resolvedActivity, pkg)
                            },
                            onOpenRestartGuide = {
                                navigateTopLevel(TvRoutes.RESTART)
                            },
                            onReturnHome = {
                                val sessionKey = uiState.result?.settledAtMillis?.let { "rescue_$it" }
                                viewModel.completeDiagnosticAndReturnHome(
                                    activity = resolvedActivity,
                                    sessionKey = sessionKey,
                                    onNavigateHome = {
                                        navController.popBackStack(TvRoutes.HOME, inclusive = false)
                                    },
                                )
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            onOpenStorage = {
                                navigateTopLevel(TvRoutes.STORAGE)
                            },
                            onOpenDeepScan = {
                                viewModel.startDeepScan()
                                navigateTopLevel(TvRoutes.DEEP_SCAN)
                            },
                            onOpenSettings = {
                                navigateTopLevel(TvRoutes.SETTINGS)
                            },
                            onToggleLanguage = viewModel::toggleQuickLanguage,
                            onOpenPlayUpdates = {
                                viewModel.launchPlayStoreUpdates(resolvedActivity)
                            },
                            onSaveRepairReport = {
                                val sessionKey = uiState.result?.settledAtMillis?.let { "rescue_$it" }
                                viewModel.saveRepairReport(
                                    activity = resolvedActivity,
                                    sessionKey = sessionKey,
                                )
                            },
                            onReportInaccurateAiAdvice = { summary ->
                                viewModel.reportInaccurateAiAdvice("rescue", summary)
                            },
                        )
                    }

                    composable(TvRoutes.DEEP_SCAN) {
                        DeepScanScreen(
                            uiState = uiState,
                            onStartDeepScan = viewModel::startDeepScan,
                            onExecuteFindingAction = { actionType, targetPackage ->
                                when (actionType) {
                                    DeepScanActionType.CLOSE_ACTIVE_APPS -> {
                                        viewModel.prepareActiveAppsView(preferActiveFilter = true)
                                        navigateTopLevel(TvRoutes.APPS)
                                    }
                                    DeepScanActionType.CLEAN_OWN_CACHE -> {
                                        viewModel.cleanOwnCacheStandalone {
                                            viewModel.startDeepScan()
                                        }
                                    }
                                    DeepScanActionType.OPEN_STORAGE_SETTINGS -> {
                                        navigateTopLevel(TvRoutes.STORAGE)
                                    }
                                    DeepScanActionType.GRANT_USAGE_ACCESS -> {
                                        viewModel.launchUsageAccessSettings(resolvedActivity)
                                    }
                                    DeepScanActionType.OPEN_APP_DETAILS -> {
                                        if (!targetPackage.isNullOrBlank()) {
                                            viewModel.launchAppDetails(resolvedActivity, targetPackage)
                                        } else {
                                            viewModel.prepareActiveAppsView(preferActiveFilter = false)
                                            navigateTopLevel(TvRoutes.APPS)
                                        }
                                    }
                                    DeepScanActionType.RESTART_TV -> {
                                        viewModel.openRestartConfirmDialog()
                                        navigateTopLevel(TvRoutes.RESTART)
                                    }
                                }
                            },
                            onOpenAppDetails = { pkg ->
                                viewModel.launchAppDetails(resolvedActivity, pkg)
                            },
                            onExecuteRecommendation = { actionType ->
                                when (actionType) {
                                    RecommendationActionType.FREE_STORAGE -> navigateTopLevel(TvRoutes.STORAGE)
                                    RecommendationActionType.TRIM_BACKGROUND -> {
                                        viewModel.prepareActiveAppsView(preferActiveFilter = true)
                                        navigateTopLevel(TvRoutes.APPS)
                                    }
                                    RecommendationActionType.RESTART_TV -> {
                                        viewModel.openRestartConfirmDialog()
                                        navigateTopLevel(TvRoutes.RESTART)
                                    }
                                    RecommendationActionType.OPTIMIZE_DNS -> navigateTopLevel(TvRoutes.NETWORK)
                                    RecommendationActionType.REDUCE_ANIMATIONS -> navigateTopLevel(TvRoutes.TWEAKS)
                                    RecommendationActionType.TIER_SETUP -> navigateTopLevel(TvRoutes.TIER_SETUP)
                                    RecommendationActionType.USAGE_ACCESS -> viewModel.launchUsageAccessSettings(resolvedActivity)
                                }
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            onWatchRewardedForScans = {
                                AdManager.showRewardedAd(
                                    activity = resolvedActivity,
                                    onUserEarnedReward = { bonus ->
                                        viewModel.grantRewardedAiScans(bonus)
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.reward_scans_unlocked_toast),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                )
                            },
                            onSaveRepairReport = {
                                val sessionKey = uiState.deepScanReport?.capturedAtMillis?.let { "deep_$it" }
                                viewModel.saveRepairReport(
                                    activity = resolvedActivity,
                                    sessionKey = sessionKey,
                                )
                            },
                            onDone = {
                                val sessionKey = uiState.deepScanReport?.capturedAtMillis?.let { "deep_$it" }
                                viewModel.completeDiagnosticAndReturnHome(
                                    activity = resolvedActivity,
                                    sessionKey = sessionKey,
                                    onNavigateHome = {
                                        navController.popBackStack(TvRoutes.HOME, inclusive = false)
                                    },
                                )
                            },
                            onReportInaccurateAiAdvice = { summary ->
                                viewModel.reportInaccurateAiAdvice("deep_scan", summary)
                            },
                        )
                    }

                    composable(TvRoutes.APPS) {
                        AppsScreen(
                            uiState = uiState,
                            onSelectFilter = viewModel::setAppFilter,
                            onSelectApp = viewModel::selectApp,
                            onOpenAppControls = { pkg ->
                                viewModel.launchAppDetails(resolvedActivity, pkg)
                            },
                            onOpenAllAppsSettings = {
                                viewModel.launchAllAppsSettings(resolvedActivity)
                            },
                            onCloseBackgroundAppsNow = {
                                viewModel.closeBackgroundAppsStandalone()
                                navigateToRescue()
                            },
                            onStartCloseAppsQueue = viewModel::startCloseAppsQueue,
                            onLaunchCurrentQueueApp = {
                                viewModel.launchCurrentQueueApp(resolvedActivity)
                            },
                            onSkipCurrentQueueApp = viewModel::skipCurrentQueueApp,
                            onFinishCloseAppsQueue = viewModel::finishCloseAppsQueue,
                            onRefreshTelemetry = viewModel::refreshTelemetry,
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            loadAppIcon = viewModel::loadAppIcon,
                            onGrantUsageAccess = {
                                viewModel.launchUsageAccessSettings(resolvedActivity)
                            },
                            onToggleAppProtected = viewModel::toggleAppProtected,
                            onForceStopAppTier1 = viewModel::forceStopAppTier1,
                            onRestrictBackgroundTier1 = viewModel::restrictAppBackgroundTier1,
                        )
                    }

                    composable(TvRoutes.STORAGE) {
                        StorageScreen(
                            uiState = uiState,
                            onCleanOwnCache = viewModel::cleanOwnCacheStandalone,
                            onOpenSystemCleanup = {
                                viewModel.buildClearCacheIntentOrLaunchStorageSettings(
                                    activity = resolvedActivity,
                                    launchForResult = launchSystemIntentForResult,
                                )
                            },
                            onOpenManageStorage = {
                                viewModel.launchStorageSettings(launchSystemIntentForResult)
                            },
                            onRefreshTelemetry = viewModel::refreshTelemetry,
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            onPickSafFolder = onPickSafFolder,
                            onDeleteSafJunk = viewModel::deleteSafJunk,
                            onUninstallPackage = { pkg ->
                                viewModel.launchUninstallPrompt(resolvedActivity, pkg)
                            },
                            onTrimCachesTier1 = viewModel::trimSystemCachesTier1,
                        )
                    }

                    composable(TvRoutes.NETWORK) {
                        NetworkScreen(
                            uiState = uiState,
                            onRunBenchmark = viewModel::runNetworkBenchmark,
                            onApplyPrivateDns = viewModel::applyPrivateDns,
                            onOpenNetworkSettings = {
                                viewModel.openNetworkSettings(resolvedActivity)
                            },
                            onOpenTierSetup = {
                                navigateTopLevel(TvRoutes.TIER_SETUP)
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                        )
                    }

                    composable(TvRoutes.TWEAKS) {
                        TweaksScreen(
                            uiState = uiState,
                            onApplyAnimationPreset = viewModel::applyAnimationPreset,
                            onUndoAnimationPreset = viewModel::undoAnimationPreset,
                            onLaunchStreamingMode = { pkg ->
                                viewModel.launchStreamingMode(pkg, resolvedActivity)
                            },
                            onOpenDeveloperOptions = {
                                viewModel.openDeveloperOptions(resolvedActivity)
                            },
                            onOpenTierSetup = {
                                navigateTopLevel(TvRoutes.TIER_SETUP)
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            onSetScreenTestPatternActive = viewModel::setScreenTestPatternActive,
                            onGrantUsageAccess = {
                                viewModel.launchUsageAccessSettings(resolvedActivity)
                            },
                        )
                    }

                    composable(TvRoutes.BLOATWARE) {
                        BloatwareScreen(
                            uiState = uiState,
                            onDisablePackage = viewModel::disableBloatware,
                            onEnablePackage = viewModel::enableBloatware,
                            onRestoreAll = viewModel::restoreAllBloatware,
                            onOpenAppDetails = { pkg ->
                                viewModel.launchAppDetails(resolvedActivity, pkg)
                            },
                            onOpenTierSetup = {
                                navigateTopLevel(TvRoutes.TIER_SETUP)
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                        )
                    }

                    composable(TvRoutes.TIER_SETUP) {
                        TierSetupScreen(
                            uiState = uiState,
                            onProbeCapabilities = viewModel::probeCapabilities,
                            onDiscoverAdbPort = viewModel::discoverAdbPort,
                            onConnectAdbPort = viewModel::connectAdbPort,
                            onDisconnectAdb = viewModel::disconnectAdb,
                            onOpenShizuku = {
                                viewModel.openShizuku(resolvedActivity)
                            },
                            onOpenDeveloperOptions = {
                                viewModel.openDeveloperOptions(resolvedActivity)
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                        )
                    }

                    composable(TvRoutes.RESTART) {
                        RestartScreen(
                            uiState = uiState,
                            onOpenDeviceSettings = {
                                viewModel.launchDeviceSettings(resolvedActivity)
                            },
                            onOpenPlayUpdates = {
                                viewModel.launchPlayStoreUpdates(resolvedActivity)
                            },
                            onRefreshTelemetry = viewModel::refreshTelemetry,
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            onRequestRestartConfirm = viewModel::openRestartConfirmDialog,
                            onConfirmRestart = {
                                viewModel.confirmAndExecuteRestart(resolvedActivity)
                            },
                            onDismissRestartConfirm = viewModel::dismissRestartConfirmDialog,
                        )
                    }

                    composable(TvRoutes.HISTORY) {
                        HistoryScreen(
                            uiState = uiState,
                            onClearHistory = viewModel::clearHistory,
                        )
                    }

                    composable(TvRoutes.SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onSelectLocale = viewModel::setLocale,
                            onToggleReduceMotion = viewModel::setReduceMotion,
                            onToggleLargeText = viewModel::setLargeTextMode,
                            onToggleSoundMuted = viewModel::setSoundMuted,
                            onOpenUsageAccess = {
                                viewModel.launchUsageAccessSettings(resolvedActivity)
                            },
                            onDismissFeedback = viewModel::clearFeedbackMessage,
                            onOpenPrivacyPreferences = {
                                viewModel.openPrivacyPreferences(resolvedActivity)
                            },
                            onToggleAdFreeUser = viewModel::setAdFreeUser,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun screenTitleForRoute(route: String): String = when (route) {
    TvRoutes.DEEP_SCAN -> stringResource(R.string.nav_deep_scan)
    TvRoutes.APPS -> stringResource(R.string.nav_apps)
    TvRoutes.STORAGE -> stringResource(R.string.nav_storage)
    TvRoutes.NETWORK -> stringResource(R.string.nav_network)
    TvRoutes.TWEAKS -> stringResource(R.string.nav_tweaks)
    TvRoutes.BLOATWARE -> stringResource(R.string.nav_bloatware)
    TvRoutes.TIER_SETUP -> stringResource(R.string.nav_tier_setup)
    TvRoutes.RESTART -> stringResource(R.string.nav_restart)
    TvRoutes.HISTORY -> stringResource(R.string.nav_history)
    TvRoutes.SETTINGS -> stringResource(R.string.nav_settings)
    else -> stringResource(R.string.brand_lockup_title)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
