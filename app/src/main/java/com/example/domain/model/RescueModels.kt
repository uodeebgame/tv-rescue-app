package com.example.domain.model

import androidx.annotation.StringRes

enum class UserSymptom {
    SLOW_TV,
    FROZEN_APP,
    UNRESPONSIVE_TV,
}

enum class CapabilityMode {
    STANDARD_TV,
    SYSTEM_STORAGE_AVAILABLE,
    MANAGED_DEVICE,
}

enum class ActionState {
    RUNNING,
    DONE,
    WAITING_FOR_USER,
    NOT_AVAILABLE,
    SKIPPED,
    FAILED_SAFE,
}

enum class ActionProvenance {
    AUTOMATIC,
    SYSTEM_MEDIATED,
    USER_CONFIRMED,
    UNAVAILABLE,
}

enum class PressureBand {
    HEALTHY,
    ELEVATED,
    CRITICAL,
    UNAVAILABLE,
}

enum class ThermalStatusBand {
    COOL,
    LIGHT,
    MODERATE,
    SEVERE,
    CRITICAL,
    UNAVAILABLE,
}

enum class AppLocaleOption {
    SYSTEM,
    ENGLISH,
    ARABIC,
}

enum class AppFilter {
    ALL,
    ACTIVE,
    STREAMING,
    GAMES,
    RECENTLY_UPDATED,
}

enum class AppCategory {
    STREAMING,
    GAME,
    UTILITY,
}

enum class HandoffType {
    APP_CONTROLS,
    CLOSE_QUEUE_APP,
    SYSTEM_CLEAR_CACHE,
    STORAGE_SETTINGS,
    ALL_APPS_SETTINGS,
    USAGE_ACCESS,
    DEVICE_SETTINGS,
    RESTART_SETTINGS,
    PLAY_UPDATES,
}

enum class RescueOutcomeType {
    RECOVERED,
    SYSTEM_CACHE_AVAILABLE,
    FROZEN_APP,
    RESTART_RECOMMENDED,
    POWER_CYCLE,
}

enum class RescueCoreState {
    IDLE,
    ACTIVE,
    SYSTEM_CONFIRMATION,
    COMPLETE,
    UNAVAILABLE,
}

enum class DeepScanActionType {
    CLOSE_ACTIVE_APPS,
    CLEAN_OWN_CACHE,
    OPEN_STORAGE_SETTINGS,
    GRANT_USAGE_ACCESS,
    OPEN_APP_DETAILS,
    RESTART_TV,
}

enum class DeepScanSeverity {
    GOOD,
    INFO,
    ATTENTION,
    CRITICAL,
}

enum class AppActivityStatus {
    LIVE_PROCESS,
    USAGE_ACTIVE,
    USAGE_RECENT,
    UNSTOPPED,
    FORCE_STOPPED,
}

sealed interface UiText {
    data class Plain(val text: String) : UiText
    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText
}

data class DeviceLimitation(
    val source: String,
    val detail: String,
)

data class SystemPermissionsStatus(
    val hasKillBackgroundPermission: Boolean = true,
    val hasUsageStatsAccess: Boolean = false,
    val canClearAllAppCache: Boolean = false,
    val canOpenStorageSettings: Boolean = false,
    val canOpenAllAppsSettings: Boolean = false,
    val canOpenTvSettings: Boolean = false,
    val canOpenPlayStore: Boolean = false,
    val isSystemOrDeviceOwner: Boolean = false,
    val canDirectReboot: Boolean = false,
)

data class DeviceSnapshot(
    val capturedAtMillis: Long,
    val memoryAvailableBytes: Long?,
    val memoryTotalBytes: Long?,
    val memoryLowThresholdBytes: Long?,
    val isLowMemoryFlag: Boolean?,
    val isLowRamDevice: Boolean,
    val storageAvailableBytes: Long?,
    val storageTotalBytes: Long?,
    val allocatableCacheBytes: Long?,
    val ownCacheBytes: Long,
    val capabilityMode: CapabilityMode,
    val canLaunchAllCacheClear: Boolean,
    val canLaunchStorageSettings: Boolean,
    val limitations: List<DeviceLimitation> = emptyList(),
    val ownCacheFileCount: Int = 0,
    val cacheQuotaBytes: Long? = null,
    val memoryClassMb: Int? = null,
    val thermalStatus: ThermalStatusBand = ThermalStatusBand.UNAVAILABLE,
    val runningProcessesCount: Int = 0,
    val systemUptimeMillis: Long? = null,
    val isPowerSaveMode: Boolean? = null,
)

data class KernelMemoryAudit(
    val pageCacheBytes: Long? = null,
    val buffersBytes: Long? = null,
    val reclaimableSlabBytes: Long? = null,
    val swapTotalBytes: Long? = null,
    val swapFreeBytes: Long? = null,
    val cpuLoad1m: String? = null,
    val cpuLoad5m: String? = null,
    val cpuCores: Int = 1,
    val thermalHeadroomFraction: Float? = null,
    val reservedSystemStorageBytes: Long? = null,
    val deviceModel: String = "",
    val androidVersion: String = "",
    val securityPatch: String? = null,
    val psiSomeAvg10: Float? = null,
    val psiFullAvg10: Float? = null,
) {
    val swapUsedBytes: Long?
        get() = if (swapTotalBytes != null && swapFreeBytes != null && swapTotalBytes > 0L) {
            (swapTotalBytes - swapFreeBytes).coerceAtLeast(0L)
        } else {
            null
        }
}

data class RescueDelta(
    val baselineSnapshot: DeviceSnapshot,
    val currentSnapshot: DeviceSnapshot,
    val visitedHandoff: HandoffType?,
    val verifiedAtMillis: Long,
) {
    val memoryDeltaBytes: Long?
        get() {
            val before = baselineSnapshot.memoryAvailableBytes ?: return null
            val after = currentSnapshot.memoryAvailableBytes ?: return null
            return after - before
        }

    val storageDeltaBytes: Long?
        get() {
            val before = baselineSnapshot.storageAvailableBytes ?: return null
            val after = currentSnapshot.storageAvailableBytes ?: return null
            return after - before
        }
}

data class AppCandidate(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    val isSystemApp: Boolean,
    val lastUpdateTimeMillis: Long,
    val supportsAppDetails: Boolean,
    val apkFootprintBytes: Long = 0L,
    val versionName: String? = null,
    val isLikelyActive: Boolean = false,
    val lastUsedTimeMillis: Long = 0L,
    val activityStatus: AppActivityStatus = if (isLikelyActive) AppActivityStatus.LIVE_PROCESS else AppActivityStatus.FORCE_STOPPED,
    val isNotForceStopped: Boolean = isLikelyActive,
    val cacheBytes: Long? = null,
    val dataBytes: Long? = null,
    val foregroundTimeTodayMillis: Long = 0L,
    val pssBytes: Long? = null,
    val isProtected: Boolean = false,
    val isImmutableCore: Boolean = false,
    @StringRes val protectedReasonRes: Int? = null,
)

data class RescueStepState(
    val stepIndex: Int,
    @StringRes val titleRes: Int,
    val state: ActionState,
    val provenance: ActionProvenance,
    val detailMessage: String = "",
    val detailText: UiText? = null,
    val metricBadge: String? = null,
    val actionHintRes: Int? = null,
)

data class RescueProgressState(
    val phaseIndex: Int = 0,
    val totalPhases: Int = 6,
    val progressFraction: Float = 0f,
    val statusText: UiText? = null,
    val currentTarget: String? = null,
    val filesScannedSoFar: Int = 0,
    val bytesCleanedSoFar: Long = 0L,
    val appsScannedSoFar: Int = 0,
    val activeAppsFoundSoFar: Int = 0,
    val processesSignaledSoFar: Int = 0,
    val ramFreedSoFarBytes: Long = 0L,
)

data class CloseAppsQueueState(
    val queue: List<AppCandidate> = emptyList(),
    val currentIndex: Int = 0,
    val reviewedPackages: Set<String> = emptySet(),
    val skippedPackages: Set<String> = emptySet(),
    val totalRamFreedBytes: Long = 0L,
    val lastAppDeltaBytes: Long? = null,
    val isActive: Boolean = false,
) {
    val currentApp: AppCandidate?
        get() = queue.getOrNull(currentIndex)

    val isCompleted: Boolean
        get() = isActive && (queue.isEmpty() || currentIndex >= queue.size)
}

data class RescueResult(
    val outcomeType: RescueOutcomeType,
    val completedActions: List<String>,
    val skippedActions: List<String>,
    val ownCacheBeforeBytes: Long,
    val ownCacheDeletedBytes: Long,
    val ownCacheFailures: Int,
    val delta: RescueDelta? = null,
    val ownCacheFilesScanned: Int = 0,
    val ownCacheFilesDeleted: Int = 0,
    val allocatableCacheBytes: Long? = null,
    val discoveredAppsCount: Int = 0,
    val activeAppsCount: Int = 0,
    val processesSignaledCount: Int = 0,
    val ramReclaimedBytes: Long = 0L,
    val appsClosedPackages: List<String> = emptyList(),
    val restartedAfterSettleCount: Int = 0,
    val durableReclaimedBytes: Long = 0L,
    val settledAtMillis: Long? = null,
)

data class RescueRunRecord(
    val id: String,
    val timestampMillis: Long,
    val symptom: UserSymptom,
    val outcomeType: RescueOutcomeType,
    val cleanedBytes: Long,
    val memoryDeltaBytes: Long?,
    val capabilityMode: CapabilityMode,
    val appsClosedCount: Int = 0,
)

data class DeepScanFinding(
    val id: String,
    @StringRes val titleRes: Int,
    val detailText: UiText,
    val severity: DeepScanSeverity,
    val actionType: DeepScanActionType? = null,
    @StringRes val actionLabelRes: Int? = null,
    val targetPackageName: String? = null,
)

data class DeepScanReport(
    val capturedAtMillis: Long,
    val snapshot: DeviceSnapshot,
    val memoryPressure: PressureBand,
    val storagePressure: PressureBand,
    val permissionsStatus: SystemPermissionsStatus,
    val activeApps: List<AppCandidate>,
    val heaviestApps: List<AppCandidate>,
    val totalDiscoveredApps: Int,
    val healthScorePercent: Int?,
    val findings: List<DeepScanFinding>,
    val kernelAudit: KernelMemoryAudit = KernelMemoryAudit(),
    val cacheHogApps: List<AppCandidate> = emptyList(),
    val totalAppsCacheBytes: Long? = null,
    val unstoppedAppsCount: Int = 0,
    val weightedHealthBreakdown: WeightedHealthBreakdown? = null,
    val priorityRecommendations: List<PriorityRecommendation> = emptyList(),
)

data class AdMonetizationState(
    val isAdFreeUser: Boolean = false,
    val isInterstitialReady: Boolean = false,
    val isRewardedReady: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val completedDiagnosesCount: Int = 0,
    val lastInterstitialTimestamp: Long = 0L,
    val dailyFreeScansLimit: Int = 1,
    val scansUsedToday: Int = 0,
    val bonusAiScansToday: Int = 0,
) {
    val remainingAiScansToday: Int
        get() = (dailyFreeScansLimit + bonusAiScansToday - scansUsedToday).coerceAtLeast(0)

    val isQuotaReached: Boolean
        get() = !isAdFreeUser && remainingAiScansToday <= 0
}

data class RescueUiState(
    val locale: AppLocaleOption = AppLocaleOption.SYSTEM,
    val reduceMotion: Boolean = false,
    val largeTextMode: Boolean = false,
    val soundMuted: Boolean = false,
    val snapshot: DeviceSnapshot? = null,
    val permissionsStatus: SystemPermissionsStatus = SystemPermissionsStatus(),
    val memoryPressure: PressureBand = PressureBand.UNAVAILABLE,
    val storagePressure: PressureBand = PressureBand.UNAVAILABLE,
    val selectedSymptom: UserSymptom = UserSymptom.SLOW_TV,
    val appFilter: AppFilter = AppFilter.ALL,
    val candidateApps: List<AppCandidate> = emptyList(),
    val selectedApp: AppCandidate? = null,
    val steps: List<RescueStepState> = emptyList(),
    val progress: RescueProgressState = RescueProgressState(),
    val closeAppsQueue: CloseAppsQueueState = CloseAppsQueueState(),
    val isRescueRunning: Boolean = false,
    val result: RescueResult? = null,
    val baselineSnapshot: DeviceSnapshot? = null,
    val latestDelta: RescueDelta? = null,
    val pendingHandoff: HandoffType? = null,
    val history: List<RescueRunRecord> = emptyList(),
    @StringRes val feedbackMessageRes: Int? = null,
    val feedbackText: UiText? = null,
    val feedbackIsError: Boolean = true,
    val liveAnnouncement: UiText? = null,
    val isRefreshing: Boolean = false,
    val isRamCleaning: Boolean = false,
    val isCacheCleaning: Boolean = false,
    val ramCleanProgress: Float? = null,
    val cacheCleanProgress: Float? = null,
    val isDeepScanning: Boolean = false,
    val deepScanProgressFraction: Float = 0f,
    val deepScanStatusText: UiText? = null,
    val deepScanReport: DeepScanReport? = null,
    val showRestartConfirmDialog: Boolean = false,
    val isScreenTestPatternActive: Boolean = false,
    val modules: MaintenanceModulesState = MaintenanceModulesState(),
    val ads: AdMonetizationState = AdMonetizationState(),
) {
    val activeUserAppsCount: Int
        get() = candidateApps.count { it.isLikelyActive }

    val unstoppedUserAppsCount: Int
        get() = candidateApps.count { it.isNotForceStopped }

    val rescueCoreState: RescueCoreState
        get() = when {
            pendingHandoff != null -> RescueCoreState.SYSTEM_CONFIRMATION
            isRescueRunning -> RescueCoreState.ACTIVE
            result != null -> RescueCoreState.COMPLETE
            else -> RescueCoreState.IDLE
        }
}
