package com.example

import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.AppCandidate
import com.example.domain.model.AppCategory
import com.example.domain.model.CapabilityMode
import com.example.domain.model.DeepScanActionType
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.HandoffType
import com.example.domain.model.KernelMemoryAudit
import com.example.domain.model.PressureBand
import com.example.domain.model.RescueDelta
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.SystemPermissionsStatus
import com.example.domain.model.ThermalStatusBand
import com.example.domain.model.UserSymptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadroomAnalyzerTest {

    private fun snapshot(
        memAvail: Long? = 800L * 1024 * 1024,
        memTotal: Long? = 2048L * 1024 * 1024,
        memThreshold: Long? = 240L * 1024 * 1024,
        lowMemFlag: Boolean? = false,
        storageAvail: Long? = 3000L * 1024 * 1024,
        storageTotal: Long? = 8192L * 1024 * 1024,
        allocatableCache: Long? = null,
        ownCacheBytes: Long = 0L,
        ownCacheFileCount: Int = 0,
        capabilityMode: CapabilityMode = CapabilityMode.STANDARD_TV,
        canClearAll: Boolean = false,
        canOpenStorageSettings: Boolean = true,
        thermalStatus: ThermalStatusBand = ThermalStatusBand.COOL,
    ) = DeviceSnapshot(
        capturedAtMillis = 1000L,
        memoryAvailableBytes = memAvail,
        memoryTotalBytes = memTotal,
        memoryLowThresholdBytes = memThreshold,
        isLowMemoryFlag = lowMemFlag,
        isLowRamDevice = true,
        storageAvailableBytes = storageAvail,
        storageTotalBytes = storageTotal,
        allocatableCacheBytes = allocatableCache,
        ownCacheBytes = ownCacheBytes,
        ownCacheFileCount = ownCacheFileCount,
        capabilityMode = capabilityMode,
        canLaunchAllCacheClear = canClearAll,
        canLaunchStorageSettings = canOpenStorageSettings,
        thermalStatus = thermalStatus,
    )

    @Test
    fun `missing metrics classify as UNAVAILABLE never zero`() {
        val missing = snapshot(memAvail = null, storageAvail = null)
        assertEquals(PressureBand.UNAVAILABLE, HeadroomAnalyzer.analyzeMemory(missing))
        assertEquals(PressureBand.UNAVAILABLE, HeadroomAnalyzer.analyzeStorage(missing))
        assertNull(HeadroomAnalyzer.computeHealthScorePercent(missing, activeAppsCount = 0))
    }

    @Test
    fun `low memory flag or near-threshold headroom classifies as CRITICAL`() {
        val lowFlag = snapshot(lowMemFlag = true)
        assertEquals(PressureBand.CRITICAL, HeadroomAnalyzer.analyzeMemory(lowFlag))

        val nearThreshold = snapshot(memAvail = 250L * 1024 * 1024, memThreshold = 240L * 1024 * 1024)
        assertEquals(PressureBand.CRITICAL, HeadroomAnalyzer.analyzeMemory(nearThreshold))
    }

    @Test
    fun `outcome policy respects symptom, thermal severity, capability tier, and allocatable cache`() {
        val healthy = snapshot()
        assertEquals(
            RescueOutcomeType.RECOVERED,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.SLOW_TV, healthy, hasCandidateApps = true),
        )
        assertEquals(
            RescueOutcomeType.FROZEN_APP,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.FROZEN_APP, healthy, hasCandidateApps = true),
        )
        assertEquals(
            RescueOutcomeType.POWER_CYCLE,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.UNRESPONSIVE_TV, healthy, hasCandidateApps = true),
        )

        val hotDevice = snapshot(thermalStatus = ThermalStatusBand.SEVERE)
        assertEquals(
            RescueOutcomeType.RESTART_RECOMMENDED,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.SLOW_TV, hotDevice, hasCandidateApps = true),
        )

        val healthyWithAllocatableNoClearAll = snapshot(
            allocatableCache = 128L * 1024 * 1024,
            canClearAll = false,
            canOpenStorageSettings = true,
        )
        assertEquals(
            RescueOutcomeType.RECOVERED,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.SLOW_TV, healthyWithAllocatableNoClearAll, hasCandidateApps = true),
        )

        val reclaimableSnapshot = snapshot(
            allocatableCache = 128L * 1024 * 1024,
            canClearAll = true,
            canOpenStorageSettings = true,
        )
        assertEquals(
            RescueOutcomeType.SYSTEM_CACHE_AVAILABLE,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.SLOW_TV, reclaimableSnapshot, hasCandidateApps = true),
        )

        val lowStorageSystem = snapshot(
            storageAvail = 500L * 1024 * 1024,
            capabilityMode = CapabilityMode.SYSTEM_STORAGE_AVAILABLE,
            canClearAll = true,
        )
        assertEquals(
            RescueOutcomeType.SYSTEM_CACHE_AVAILABLE,
            HeadroomAnalyzer.recommendOutcome(UserSymptom.SLOW_TV, lowStorageSystem, hasCandidateApps = true),
        )
    }

    @Test
    fun `deep scan report computes health score, active and heaviest apps, and actionable findings`() {
        val pressured = snapshot(
            memAvail = 260L * 1024 * 1024,
            memThreshold = 240L * 1024 * 1024,
            storageAvail = 600L * 1024 * 1024,
            ownCacheBytes = 12_288L,
            ownCacheFileCount = 3,
            thermalStatus = ThermalStatusBand.SEVERE,
        )
        val apps = listOf(
            AppCandidate(
                packageName = "com.example.stream",
                label = "StreamTV",
                category = AppCategory.STREAMING,
                isSystemApp = false,
                lastUpdateTimeMillis = 1000L,
                supportsAppDetails = true,
                apkFootprintBytes = 85L * 1024L * 1024L,
                isLikelyActive = true,
            ),
            AppCandidate(
                packageName = "com.example.game",
                label = "HeavyGame",
                category = AppCategory.GAME,
                isSystemApp = false,
                lastUpdateTimeMillis = 900L,
                supportsAppDetails = true,
                apkFootprintBytes = 240L * 1024L * 1024L,
                isLikelyActive = false,
            ),
        )
        val report = HeadroomAnalyzer.buildDeepScanReport(
            snapshot = pressured,
            permissions = SystemPermissionsStatus(hasUsageStatsAccess = false),
            discoveredApps = apps,
        )

        val score = report.healthScorePercent
        assertNotNull(score)
        assertTrue(score!! < 50)
        assertEquals(1, report.activeApps.size)
        assertEquals("com.example.game", report.heaviestApps.first().packageName)
        assertTrue(report.findings.any { it.id == "mem_critical" && it.actionType == DeepScanActionType.CLOSE_ACTIVE_APPS })
        assertTrue(report.findings.any { it.id == "thermal_elevated" })
        assertTrue(report.findings.any { it.id == "storage_pressure" && it.actionType == DeepScanActionType.OPEN_STORAGE_SETTINGS })
        assertTrue(report.findings.any { it.id == "own_cache" && it.actionType == DeepScanActionType.CLEAN_OWN_CACHE })
        assertTrue(report.findings.any { it.id == "usage_access_missing" && it.actionType == DeepScanActionType.GRANT_USAGE_ACCESS })
    }

    @Test
    fun `deep scan forensic audit detects ZRAM swap pressure, kernel page cache, app cache hog, and long uptime`() {
        val snap = snapshot(
            memAvail = 900L * 1024 * 1024,
            memTotal = 2048L * 1024 * 1024,
        ).copy(
            systemUptimeMillis = 72L * 3_600_000L,
        )
        val kernel = KernelMemoryAudit(
            pageCacheBytes = 420L * 1024 * 1024,
            buffersBytes = 32L * 1024 * 1024,
            reclaimableSlabBytes = 96L * 1024 * 1024,
            swapTotalBytes = 1024L * 1024 * 1024,
            swapFreeBytes = 128L * 1024 * 1024,
            cpuLoad1m = "2.40",
            cpuLoad5m = "1.95",
            cpuCores = 4,
            thermalHeadroomFraction = 0.88f,
            deviceModel = "Google TV Box",
            androidVersion = "Android 14",
        )
        val apps = listOf(
            AppCandidate(
                packageName = "com.example.cachehog",
                label = "CacheHog",
                category = AppCategory.STREAMING,
                isSystemApp = false,
                lastUpdateTimeMillis = 1000L,
                supportsAppDetails = true,
                apkFootprintBytes = 75L * 1024 * 1024,
                isLikelyActive = false,
                isNotForceStopped = true,
                cacheBytes = 190L * 1024 * 1024,
                dataBytes = 320L * 1024 * 1024,
            ),
        )
        val report = HeadroomAnalyzer.buildDeepScanReport(
            snapshot = snap,
            permissions = SystemPermissionsStatus(hasUsageStatsAccess = true),
            discoveredApps = apps,
            kernelAudit = kernel,
        )

        assertEquals(190L * 1024 * 1024, report.totalAppsCacheBytes)
        assertEquals(1, report.cacheHogApps.size)
        assertEquals(1, report.unstoppedAppsCount)
        assertTrue(report.findings.any { it.id == "swap_pressure" })
        val hogFinding = report.findings.firstOrNull { it.id == "app_cache_hog" }
        assertNotNull(hogFinding)
        assertEquals(DeepScanActionType.OPEN_APP_DETAILS, hogFinding!!.actionType)
        assertEquals("com.example.cachehog", hogFinding.targetPackageName)
        assertTrue(report.findings.any { it.id == "kernel_page_cache" })
        assertTrue(report.findings.any { it.id == "long_uptime" && it.actionType == DeepScanActionType.RESTART_TV })
        assertTrue(report.findings.any { it.id == "thermal_elevated" })
    }

    @Test
    fun `rescue delta and uptime formatting work accurately`() {
        val before = snapshot(memAvail = 300L * 1024 * 1024, storageAvail = 1000L * 1024 * 1024)
        val after = snapshot(memAvail = 450L * 1024 * 1024, storageAvail = 1200L * 1024 * 1024)
        val delta = RescueDelta(before, after, HandoffType.APP_CONTROLS, 2000L)

        assertEquals(150L * 1024 * 1024, delta.memoryDeltaBytes)
        assertEquals(200L * 1024 * 1024, delta.storageDeltaBytes)
        assertEquals("+150 MB", HeadroomAnalyzer.formatSignedDeltaBytes(delta.memoryDeltaBytes!!))

        val missingDelta = RescueDelta(before.copy(memoryAvailableBytes = null), after, null, 2000L)
        assertNull(missingDelta.memoryDeltaBytes)

        assertEquals("2h 15m", HeadroomAnalyzer.formatUptime(2 * 3_600_000L + 15 * 60_000L))
        assertEquals("42m", HeadroomAnalyzer.formatUptime(42 * 60_000L))
        assertNull(HeadroomAnalyzer.formatUptime(0L))
    }
}
