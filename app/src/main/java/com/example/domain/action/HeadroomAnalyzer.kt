package com.example.domain.action

import com.egyphs.tvrescue.R
import com.example.data.shell.CapabilityTier
import com.example.domain.model.AppActivityStatus
import com.example.domain.model.AppCandidate
import com.example.domain.model.CapabilityMode
import com.example.domain.model.DeepScanActionType
import com.example.domain.model.DeepScanFinding
import com.example.domain.model.DeepScanReport
import com.example.domain.model.DeepScanSeverity
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.KernelMemoryAudit
import com.example.domain.model.NetworkDiagnostics
import com.example.domain.model.PressureBand
import com.example.domain.model.PriorityRecommendation
import com.example.domain.model.RecommendationActionType
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.SpeedUpTweaksState
import com.example.domain.model.StreamingVerdict
import com.example.domain.model.SystemPermissionsStatus
import com.example.domain.model.ThermalStatusBand
import com.example.domain.model.UiText
import com.example.domain.model.UserSymptom
import com.example.domain.model.WeightedHealthBreakdown
import java.util.Locale
import kotlin.math.roundToInt

object HeadroomAnalyzer {

    private const val CRITICAL_STORAGE_BYTES = 700L * 1024L * 1024L
    private const val ELEVATED_STORAGE_BYTES = 1_600L * 1024L * 1024L

    fun analyzeMemory(snapshot: DeviceSnapshot?): PressureBand {
        if (snapshot == null) return PressureBand.UNAVAILABLE
        val avail = snapshot.memoryAvailableBytes ?: return PressureBand.UNAVAILABLE
        val total = snapshot.memoryTotalBytes ?: return PressureBand.UNAVAILABLE
        if (total <= 0L) return PressureBand.UNAVAILABLE

        if (snapshot.isLowMemoryFlag == true) return PressureBand.CRITICAL

        val threshold = snapshot.memoryLowThresholdBytes
        if (threshold != null && threshold > 0L) {
            if (avail <= (threshold * 1.15).toLong()) return PressureBand.CRITICAL
            if (avail <= (threshold * 1.60).toLong()) return PressureBand.ELEVATED
        }

        val freeRatio = avail.toDouble() / total.toDouble()
        return when {
            freeRatio < 0.14 -> PressureBand.CRITICAL
            freeRatio < 0.25 -> PressureBand.ELEVATED
            else -> PressureBand.HEALTHY
        }
    }

    fun analyzeStorage(snapshot: DeviceSnapshot?): PressureBand {
        if (snapshot == null) return PressureBand.UNAVAILABLE
        val avail = snapshot.storageAvailableBytes ?: return PressureBand.UNAVAILABLE
        val total = snapshot.storageTotalBytes ?: return PressureBand.UNAVAILABLE
        if (total <= 0L) return PressureBand.UNAVAILABLE

        val freeRatio = avail.toDouble() / total.toDouble()
        return when {
            avail < CRITICAL_STORAGE_BYTES || freeRatio < 0.10 -> PressureBand.CRITICAL
            avail < ELEVATED_STORAGE_BYTES || freeRatio < 0.18 -> PressureBand.ELEVATED
            else -> PressureBand.HEALTHY
        }
    }

    fun memoryMarginAboveThreshold(snapshot: DeviceSnapshot?): Long? {
        val avail = snapshot?.memoryAvailableBytes ?: return null
        val threshold = snapshot.memoryLowThresholdBytes ?: return null
        return avail - threshold
    }

    /**
     * Exact Android TV Maintenance Guide Health Score (0–100):
     * Storage 30% + Background Load 25% + RAM & PSI Pressure 15% + Thermal 10% + Uptime 10% + Network 10%.
     */
    fun computeWeightedHealthScore(
        snapshot: DeviceSnapshot?,
        activeAppsCount: Int,
        unstoppedAppsCount: Int = activeAppsCount,
        kernelAudit: KernelMemoryAudit = KernelMemoryAudit(),
        networkDiagnostics: NetworkDiagnostics? = null,
    ): WeightedHealthBreakdown? {
        if (snapshot == null || (snapshot.memoryAvailableBytes == null && snapshot.storageAvailableBytes == null)) return null

        val storageScore = run {
            val avail = snapshot.storageAvailableBytes
            val total = snapshot.storageTotalBytes
            if (avail != null && total != null && total > 0L) {
                val freeRatio = (avail.toDouble() / total.toDouble()).coerceIn(0.0, 1.0)
                when {
                    freeRatio < 0.10 -> (freeRatio / 0.10 * 35.0).roundToInt().coerceIn(5, 35)
                    freeRatio < 0.20 -> (35.0 + ((freeRatio - 0.10) / 0.10) * 35.0).roundToInt().coerceIn(35, 70)
                    else -> (70.0 + ((freeRatio - 0.20) / 0.35).coerceIn(0.0, 1.0) * 30.0).roundToInt().coerceIn(70, 100)
                }
            } else {
                80
            }
        }

        val effectiveLoad = activeAppsCount * 10 + (unstoppedAppsCount - activeAppsCount).coerceAtLeast(0) * 3
        val backgroundScore = (100 - effectiveLoad).coerceIn(15, 100)

        val ramPsiScore = run {
            val baseRam = when (analyzeMemory(snapshot)) {
                PressureBand.HEALTHY -> 92
                PressureBand.ELEVATED -> 58
                PressureBand.CRITICAL -> 24
                PressureBand.UNAVAILABLE -> 75
            }
            val psiPenalty = ((kernelAudit.psiSomeAvg10 ?: 0f) * 1.4f + (kernelAudit.psiFullAvg10 ?: 0f) * 2.5f)
                .roundToInt()
                .coerceIn(0, 40)
            (baseRam - psiPenalty).coerceIn(10, 100)
        }

        val thermalScore = when (snapshot.thermalStatus) {
            ThermalStatusBand.COOL -> 100
            ThermalStatusBand.LIGHT -> 85
            ThermalStatusBand.MODERATE -> 60
            ThermalStatusBand.SEVERE -> 30
            ThermalStatusBand.CRITICAL -> 10
            ThermalStatusBand.UNAVAILABLE -> 85
        }

        val uptimeHours = (snapshot.systemUptimeMillis ?: 0L) / 3_600_000.0
        val uptimeScore = when {
            uptimeHours <= 0.0 -> 90
            uptimeHours < 24.0 -> 100
            uptimeHours < 48.0 -> 82
            uptimeHours < 96.0 -> 62
            else -> 40
        }

        val networkScore = when {
            networkDiagnostics == null -> 85
            !networkDiagnostics.isConnected -> 25
            networkDiagnostics.streamingVerdict == StreamingVerdict.READY_4K -> 100
            networkDiagnostics.streamingVerdict == StreamingVerdict.HD_ONLY -> 78
            networkDiagnostics.streamingVerdict == StreamingVerdict.BUFFER_RISK -> 45
            networkDiagnostics.latencyMs != null -> when {
                networkDiagnostics.latencyMs <= 35L -> 95
                networkDiagnostics.latencyMs <= 80L -> 75
                else -> 50
            }
            else -> 85
        }

        val weightedOverall = (
            storageScore * 0.30 +
                backgroundScore * 0.25 +
                ramPsiScore * 0.15 +
                thermalScore * 0.10 +
                uptimeScore * 0.10 +
                networkScore * 0.10
            ).roundToInt().coerceIn(0, 100)

        return WeightedHealthBreakdown(
            overallScore = weightedOverall,
            storageScore = storageScore,
            backgroundScore = backgroundScore,
            ramPsiScore = ramPsiScore,
            thermalScore = thermalScore,
            uptimeScore = uptimeScore,
            networkScore = networkScore,
        )
    }

    fun selectSmartMemoryTargets(
        apps: List<AppCandidate>,
        staleThresholdDays: Int = 3,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<AppCandidate> {
        val staleCutoffMs = nowMillis - staleThresholdDays * 86_400_000L
        return apps.filter { app ->
            !app.isProtected &&
                !app.isImmutableCore &&
                app.activityStatus != AppActivityStatus.FORCE_STOPPED &&
                (app.isLikelyActive || !app.isSystemApp)
        }.sortedWith(
            compareByDescending<AppCandidate> { it.isLikelyActive }
                .thenByDescending { it.pssBytes ?: 0L }
                .thenBy { if (it.lastUsedTimeMillis > 0L && it.lastUsedTimeMillis < staleCutoffMs) 0 else 1 }
                .thenByDescending { it.cacheBytes ?: 0L }
        )
    }

    fun buildPriorityRecommendations(
        snapshot: DeviceSnapshot?,
        activeAppsCount: Int,
        unstoppedAppsCount: Int,
        kernelAudit: KernelMemoryAudit,
        networkDiagnostics: NetworkDiagnostics,
        tweaksState: SpeedUpTweaksState,
        shellTier: CapabilityTier,
        hasUsageStatsAccess: Boolean,
    ): List<PriorityRecommendation> {
        if (snapshot == null) return emptyList()
        val list = mutableListOf<PriorityRecommendation>()

        val storAvail = snapshot.storageAvailableBytes
        val storTotal = snapshot.storageTotalBytes
        if (storAvail != null && storTotal != null && storTotal > 0L) {
            val freePct = ((storAvail.toDouble() / storTotal.toDouble()) * 100.0).roundToInt()
            if (freePct < 20) {
                list += PriorityRecommendation(
                    id = "rec_storage_low",
                    titleRes = R.string.rec_storage_low_title,
                    detailText = UiText.Resource(R.string.rec_storage_low_detail, listOf(freePct, formatBytes(storAvail))),
                    severity = if (freePct < 10) DeepScanSeverity.CRITICAL else DeepScanSeverity.ATTENTION,
                    impactLabelRes = R.string.rec_impact_high,
                    actionType = RecommendationActionType.FREE_STORAGE,
                    actionLabelRes = R.string.rec_action_open_storage,
                )
            }
        }

        if (activeAppsCount >= 2 || unstoppedAppsCount >= 4) {
            list += PriorityRecommendation(
                id = "rec_bg_apps",
                titleRes = R.string.rec_bg_apps_title,
                detailText = UiText.Resource(R.string.rec_bg_apps_detail, listOf(maxOf(activeAppsCount, unstoppedAppsCount))),
                severity = if (activeAppsCount >= 4) DeepScanSeverity.CRITICAL else DeepScanSeverity.ATTENTION,
                impactLabelRes = R.string.rec_impact_high,
                actionType = RecommendationActionType.TRIM_BACKGROUND,
                actionLabelRes = R.string.rec_action_trim_apps,
            )
        }

        val uptimeHours = (snapshot.systemUptimeMillis ?: 0L) / 3_600_000L
        if (uptimeHours >= 48L) {
            list += PriorityRecommendation(
                id = "rec_uptime",
                titleRes = R.string.rec_uptime_title,
                detailText = UiText.Resource(R.string.rec_uptime_detail, listOf(formatUptime(snapshot.systemUptimeMillis) ?: "${uptimeHours}h")),
                severity = DeepScanSeverity.ATTENTION,
                impactLabelRes = R.string.rec_impact_medium,
                actionType = RecommendationActionType.RESTART_TV,
                actionLabelRes = R.string.deep_scan_action_restart,
            )
        }

        if (tweaksState.windowScale >= 1.0f || tweaksState.transitionScale >= 1.0f) {
            list += PriorityRecommendation(
                id = "rec_animations",
                titleRes = R.string.rec_animations_title,
                detailText = UiText.Resource(R.string.rec_animations_detail),
                severity = DeepScanSeverity.INFO,
                impactLabelRes = R.string.rec_impact_medium,
                actionType = RecommendationActionType.REDUCE_ANIMATIONS,
                actionLabelRes = R.string.rec_action_tweaks,
                requiredTier = CapabilityTier.TIER_1_PRIVILEGED_SHELL,
            )
        }

        if (!networkDiagnostics.isConnected ||
            networkDiagnostics.streamingVerdict == StreamingVerdict.BUFFER_RISK ||
            (networkDiagnostics.latencyMs ?: 0L) > 65L
        ) {
            list += PriorityRecommendation(
                id = "rec_network",
                titleRes = R.string.rec_network_title,
                detailText = UiText.Resource(R.string.rec_network_detail),
                severity = DeepScanSeverity.ATTENTION,
                impactLabelRes = R.string.rec_impact_medium,
                actionType = RecommendationActionType.OPTIMIZE_DNS,
                actionLabelRes = R.string.rec_action_network,
            )
        }

        if (!hasUsageStatsAccess) {
            list += PriorityRecommendation(
                id = "rec_usage_access",
                titleRes = R.string.deep_scan_finding_usage_title,
                detailText = UiText.Resource(R.string.deep_scan_finding_usage_detail),
                severity = DeepScanSeverity.INFO,
                impactLabelRes = R.string.rec_impact_medium,
                actionType = RecommendationActionType.USAGE_ACCESS,
                actionLabelRes = R.string.perm_grant_usage_cta,
            )
        }

        if (shellTier == CapabilityTier.TIER_0_STANDARD) {
            list += PriorityRecommendation(
                id = "rec_tier1_setup",
                titleRes = R.string.rec_tier1_title,
                detailText = UiText.Resource(R.string.rec_tier1_detail),
                severity = DeepScanSeverity.INFO,
                impactLabelRes = R.string.rec_impact_high,
                actionType = RecommendationActionType.TIER_SETUP,
                actionLabelRes = R.string.rec_action_tier_setup,
            )
        }

        return list.sortedByDescending { it.severity.ordinal }
    }

    fun computeHealthScorePercent(
        snapshot: DeviceSnapshot?,
        activeAppsCount: Int,
    ): Int? {
        return computeWeightedHealthScore(
            snapshot = snapshot,
            activeAppsCount = activeAppsCount,
        )?.overallScore
    }

    fun buildDeepScanReport(
        snapshot: DeviceSnapshot,
        permissions: SystemPermissionsStatus,
        discoveredApps: List<AppCandidate>,
        kernelAudit: KernelMemoryAudit = KernelMemoryAudit(),
        capturedAtMillis: Long = System.currentTimeMillis(),
        networkDiagnostics: NetworkDiagnostics = NetworkDiagnostics(),
        tweaksState: SpeedUpTweaksState = SpeedUpTweaksState(),
        shellTier: CapabilityTier = CapabilityTier.TIER_0_STANDARD,
    ): DeepScanReport {
        val memBand = analyzeMemory(snapshot)
        val storBand = analyzeStorage(snapshot)
        val activeApps = discoveredApps.filter { it.isLikelyActive }
        val unstoppedCount = discoveredApps.count { it.isNotForceStopped }
        val heaviestApps = discoveredApps
            .filter { it.apkFootprintBytes > 0L || (it.cacheBytes ?: 0L) > 0L }
            .sortedByDescending { it.apkFootprintBytes }
            .take(5)
        val cacheHogApps = discoveredApps
            .filter { (it.cacheBytes ?: 0L) > 0L || (it.dataBytes ?: 0L) > 0L || it.apkFootprintBytes > 0L }
            .sortedByDescending { (it.cacheBytes ?: 0L) * 4L + (it.dataBytes ?: 0L) + it.apkFootprintBytes }
            .take(6)
        val readableCacheValues = discoveredApps.mapNotNull { it.cacheBytes }
        val totalAppsCacheBytes = if (readableCacheValues.isNotEmpty()) readableCacheValues.sum() else null

        val findings = mutableListOf<DeepScanFinding>()
        val hasActionableApps = activeApps.isNotEmpty() || unstoppedCount > 0

        when (memBand) {
            PressureBand.CRITICAL -> findings += DeepScanFinding(
                id = "mem_critical",
                titleRes = R.string.deep_scan_finding_mem_critical_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_mem_detail,
                    listOf(
                        snapshot.memoryAvailableBytes?.let(::formatBytes) ?: "0 B",
                        snapshot.memoryTotalBytes?.let(::formatBytes) ?: "0 B",
                    ),
                ),
                severity = DeepScanSeverity.CRITICAL,
                actionType = if (hasActionableApps) DeepScanActionType.CLOSE_ACTIVE_APPS else DeepScanActionType.RESTART_TV,
                actionLabelRes = if (hasActionableApps) R.string.deep_scan_action_close_apps else R.string.deep_scan_action_restart,
            )
            PressureBand.ELEVATED -> findings += DeepScanFinding(
                id = "mem_elevated",
                titleRes = R.string.deep_scan_finding_mem_elevated_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_mem_detail,
                    listOf(
                        snapshot.memoryAvailableBytes?.let(::formatBytes) ?: "0 B",
                        snapshot.memoryTotalBytes?.let(::formatBytes) ?: "0 B",
                    ),
                ),
                severity = DeepScanSeverity.ATTENTION,
                actionType = if (hasActionableApps) DeepScanActionType.CLOSE_ACTIVE_APPS else DeepScanActionType.RESTART_TV,
                actionLabelRes = if (hasActionableApps) R.string.deep_scan_action_close_apps else R.string.deep_scan_action_restart,
            )
            PressureBand.HEALTHY -> findings += DeepScanFinding(
                id = "mem_healthy",
                titleRes = R.string.deep_scan_finding_mem_healthy_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_mem_detail,
                    listOf(
                        snapshot.memoryAvailableBytes?.let(::formatBytes) ?: "0 B",
                        snapshot.memoryTotalBytes?.let(::formatBytes) ?: "0 B",
                    ),
                ),
                severity = DeepScanSeverity.GOOD,
            )
            PressureBand.UNAVAILABLE -> Unit
        }

        val swapTotal = kernelAudit.swapTotalBytes
        val swapUsed = kernelAudit.swapUsedBytes
        if (swapTotal != null && swapUsed != null && swapTotal > 0L) {
            val swapRatio = swapUsed.toDouble() / swapTotal.toDouble()
            if (swapRatio >= 0.65) {
                findings += DeepScanFinding(
                    id = "swap_pressure",
                    titleRes = R.string.deep_scan_finding_swap_title,
                    detailText = UiText.Resource(
                        R.string.deep_scan_finding_swap_detail,
                        listOf(formatBytes(swapUsed), formatBytes(swapTotal)),
                    ),
                    severity = if (swapRatio >= 0.85) DeepScanSeverity.CRITICAL else DeepScanSeverity.ATTENTION,
                    actionType = if (hasActionableApps) DeepScanActionType.CLOSE_ACTIVE_APPS else DeepScanActionType.RESTART_TV,
                    actionLabelRes = if (hasActionableApps) R.string.deep_scan_action_close_apps else R.string.deep_scan_action_restart,
                )
            }
        }

        val topCacheHog = discoveredApps
            .filter { (it.cacheBytes ?: 0L) >= 40L * 1024L * 1024L }
            .maxByOrNull { it.cacheBytes ?: 0L }
        if (topCacheHog != null) {
            findings += DeepScanFinding(
                id = "app_cache_hog",
                titleRes = R.string.deep_scan_finding_cache_hog_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_cache_hog_detail,
                    listOf(topCacheHog.label, formatBytes(topCacheHog.cacheBytes ?: 0L)),
                ),
                severity = if ((topCacheHog.cacheBytes ?: 0L) >= 200L * 1024L * 1024L) {
                    DeepScanSeverity.ATTENTION
                } else {
                    DeepScanSeverity.INFO
                },
                actionType = DeepScanActionType.OPEN_APP_DETAILS,
                actionLabelRes = R.string.deep_scan_action_open_top_app,
                targetPackageName = topCacheHog.packageName,
            )
        }

        val pageCache = kernelAudit.pageCacheBytes
        if (pageCache != null && pageCache > 0L) {
            val slabStr = formatBytes(kernelAudit.reclaimableSlabBytes ?: 0L)
            findings += DeepScanFinding(
                id = "kernel_page_cache",
                titleRes = R.string.deep_scan_finding_page_cache_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_page_cache_detail,
                    listOf(formatBytes(pageCache), slabStr),
                ),
                severity = DeepScanSeverity.INFO,
            )
        }

        if (snapshot.thermalStatus == ThermalStatusBand.SEVERE ||
            snapshot.thermalStatus == ThermalStatusBand.CRITICAL ||
            snapshot.thermalStatus == ThermalStatusBand.MODERATE ||
            (kernelAudit.thermalHeadroomFraction ?: 0f) >= 0.85f
        ) {
            findings += DeepScanFinding(
                id = "thermal_elevated",
                titleRes = R.string.deep_scan_finding_thermal_title,
                detailText = UiText.Resource(R.string.deep_scan_finding_thermal_detail),
                severity = if (snapshot.thermalStatus == ThermalStatusBand.MODERATE ||
                    (snapshot.thermalStatus == ThermalStatusBand.COOL && (kernelAudit.thermalHeadroomFraction ?: 0f) >= 0.85f)
                ) {
                    DeepScanSeverity.ATTENTION
                } else {
                    DeepScanSeverity.CRITICAL
                },
                actionType = if (hasActionableApps) DeepScanActionType.CLOSE_ACTIVE_APPS else DeepScanActionType.RESTART_TV,
                actionLabelRes = if (hasActionableApps) R.string.deep_scan_action_close_apps else R.string.deep_scan_action_restart,
            )
        }

        if (storBand == PressureBand.CRITICAL || storBand == PressureBand.ELEVATED) {
            findings += DeepScanFinding(
                id = "storage_pressure",
                titleRes = R.string.deep_scan_finding_storage_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_storage_detail,
                    listOf(snapshot.storageAvailableBytes?.let(::formatBytes) ?: "0 B"),
                ),
                severity = if (storBand == PressureBand.CRITICAL) DeepScanSeverity.CRITICAL else DeepScanSeverity.ATTENTION,
                actionType = DeepScanActionType.OPEN_STORAGE_SETTINGS,
                actionLabelRes = R.string.nav_storage,
            )
        }

        val uptimeMillis = snapshot.systemUptimeMillis
        if (uptimeMillis != null && uptimeMillis >= 48L * 3_600_000L) {
            val uptimeStr = formatUptime(uptimeMillis)
            if (uptimeStr != null) {
                findings += DeepScanFinding(
                    id = "long_uptime",
                    titleRes = R.string.deep_scan_finding_uptime_title,
                    detailText = UiText.Resource(
                        R.string.deep_scan_finding_uptime_detail,
                        listOf(uptimeStr),
                    ),
                    severity = DeepScanSeverity.INFO,
                    actionType = DeepScanActionType.RESTART_TV,
                    actionLabelRes = R.string.deep_scan_action_restart,
                )
            }
        }

        if (snapshot.ownCacheBytes > 0L) {
            findings += DeepScanFinding(
                id = "own_cache",
                titleRes = R.string.deep_scan_finding_own_cache_title,
                detailText = UiText.Resource(
                    R.string.deep_scan_finding_own_cache_detail,
                    listOf(formatBytes(snapshot.ownCacheBytes), snapshot.ownCacheFileCount),
                ),
                severity = DeepScanSeverity.INFO,
                actionType = DeepScanActionType.CLEAN_OWN_CACHE,
                actionLabelRes = R.string.deep_scan_action_clean_cache,
            )
        }

        if (!permissions.hasUsageStatsAccess) {
            findings += DeepScanFinding(
                id = "usage_access_missing",
                titleRes = R.string.deep_scan_finding_usage_title,
                detailText = UiText.Resource(R.string.deep_scan_finding_usage_detail),
                severity = DeepScanSeverity.INFO,
                actionType = DeepScanActionType.GRANT_USAGE_ACCESS,
                actionLabelRes = R.string.perm_grant_usage_cta,
            )
        }

        val weighted = computeWeightedHealthScore(
            snapshot = snapshot,
            activeAppsCount = activeApps.size,
            unstoppedAppsCount = unstoppedCount,
            kernelAudit = kernelAudit,
            networkDiagnostics = networkDiagnostics,
        )
        val recs = buildPriorityRecommendations(
            snapshot = snapshot,
            activeAppsCount = activeApps.size,
            unstoppedAppsCount = unstoppedCount,
            kernelAudit = kernelAudit,
            networkDiagnostics = networkDiagnostics,
            tweaksState = tweaksState,
            shellTier = shellTier,
            hasUsageStatsAccess = permissions.hasUsageStatsAccess,
        )

        return DeepScanReport(
            capturedAtMillis = capturedAtMillis,
            snapshot = snapshot,
            memoryPressure = memBand,
            storagePressure = storBand,
            permissionsStatus = permissions,
            activeApps = activeApps,
            heaviestApps = heaviestApps,
            totalDiscoveredApps = discoveredApps.size,
            healthScorePercent = weighted?.overallScore,
            findings = findings,
            kernelAudit = kernelAudit,
            cacheHogApps = cacheHogApps,
            totalAppsCacheBytes = totalAppsCacheBytes,
            unstoppedAppsCount = unstoppedCount,
            weightedHealthBreakdown = weighted,
            priorityRecommendations = recs,
        )
    }

    fun recommendOutcome(
        symptom: UserSymptom,
        snapshot: DeviceSnapshot,
        hasCandidateApps: Boolean,
    ): RescueOutcomeType {
        if (symptom == UserSymptom.UNRESPONSIVE_TV) {
            return RescueOutcomeType.POWER_CYCLE
        }
        if (symptom == UserSymptom.FROZEN_APP && hasCandidateApps) {
            return RescueOutcomeType.FROZEN_APP
        }

        val memoryBand = analyzeMemory(snapshot)
        val storageBand = analyzeStorage(snapshot)

        if (memoryBand == PressureBand.CRITICAL ||
            snapshot.thermalStatus == ThermalStatusBand.SEVERE ||
            snapshot.thermalStatus == ThermalStatusBand.CRITICAL
        ) {
            return RescueOutcomeType.RESTART_RECOMMENDED
        }

        if (storageBand == PressureBand.CRITICAL || storageBand == PressureBand.ELEVATED) {
            if (snapshot.capabilityMode == CapabilityMode.SYSTEM_STORAGE_AVAILABLE &&
                snapshot.canLaunchAllCacheClear
            ) {
                return RescueOutcomeType.SYSTEM_CACHE_AVAILABLE
            }
            if (snapshot.canLaunchStorageSettings) {
                return RescueOutcomeType.SYSTEM_CACHE_AVAILABLE
            }
        }

        if (memoryBand == PressureBand.ELEVATED) {
            return RescueOutcomeType.RESTART_RECOMMENDED
        }

        val allocatable = snapshot.allocatableCacheBytes ?: 0L
        if (allocatable >= 64L * 1024L * 1024L && snapshot.canLaunchAllCacheClear) {
            return RescueOutcomeType.SYSTEM_CACHE_AVAILABLE
        }

        if (symptom == UserSymptom.FROZEN_APP) {
            return RescueOutcomeType.FROZEN_APP
        }

        return RescueOutcomeType.RECOVERED
    }

    fun formatBytes(bytes: Long): String {
        val absBytes = kotlin.math.abs(bytes)
        val sign = if (bytes < 0) "-" else ""
        return when {
            absBytes < 1024L -> "$sign$absBytes B"
            absBytes < 1024L * 1024L ->
                String.format(Locale.US, "%s%.1f KB", sign, absBytes / 1024.0)
            absBytes < 1024L * 1024L * 1024L ->
                String.format(Locale.US, "%s%.0f MB", sign, absBytes / (1024.0 * 1024.0))
            else ->
                String.format(Locale.US, "%s%.2f GB", sign, absBytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatSignedDeltaBytes(deltaBytes: Long): String {
        val prefix = if (deltaBytes > 0L) "+" else ""
        return "$prefix${formatBytes(deltaBytes)}"
    }

    fun formatUptime(uptimeMillis: Long?): String? {
        if (uptimeMillis == null || uptimeMillis <= 0L) return null
        val totalMins = uptimeMillis / 60_000L
        val hours = totalMins / 60L
        val mins = totalMins % 60L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"
    }
}
