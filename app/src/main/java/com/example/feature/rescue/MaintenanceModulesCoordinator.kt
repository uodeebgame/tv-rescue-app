package com.example.feature.rescue

import android.app.Application
import android.net.Uri
import com.example.data.local.db.BloatwareBackupEntity
import com.example.data.local.db.LocalMaintenanceRepository
import com.example.data.local.db.TvRescueDatabase
import com.example.data.shell.PrivilegedShell
import com.example.data.shell.PrivilegedShellStatus
import com.example.data.system.AndroidDeviceTelemetryAdapter
import com.example.data.system.NetworkDiagnosticsService
import com.example.data.system.TweaksAndSafManager
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.AnimationScaleOption
import com.example.domain.model.AppCandidate
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.KernelMemoryAudit
import com.example.domain.model.MaintenanceModulesState
import com.example.domain.model.NetworkDiagnostics
import com.example.domain.model.SafJunkSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt

class MaintenanceModulesCoordinator(
    application: Application,
    val privilegedShell: PrivilegedShell,
    private val realAdapter: AndroidDeviceTelemetryAdapter,
) {
    private val database = TvRescueDatabase.getInstance(application)
    val maintenanceRepo = LocalMaintenanceRepository(database)
    val networkService = NetworkDiagnosticsService(application, privilegedShell)
    val tweaksAndSafManager = TweaksAndSafManager(application, privilegedShell, maintenanceRepo)

    suspend fun buildModulesState(
        snapshot: DeviceSnapshot?,
        apps: List<AppCandidate>,
        hasUsageStatsAccess: Boolean,
        protectedPackages: Set<String>,
        bloatwareBackups: List<BloatwareBackupEntity>,
        hasTweakBackup: Boolean,
        existingNetwork: NetworkDiagnostics,
        existingSaf: SafJunkSummary,
        shellStatus: PrivilegedShellStatus = privilegedShell.status.value,
        kernelAudit: KernelMemoryAudit = KernelMemoryAudit(),
    ): MaintenanceModulesState = coroutineScope {
        val categoriesDef = async { realAdapter.buildStorageBreakdown(snapshot, apps) }
        val unusedDef = async { realAdapter.discoverUnusedApps(apps) }
        val bloatwareDef = async { realAdapter.discoverBloatwareCandidates(bloatwareBackups) }
        val tweaksDef = async { tweaksAndSafManager.readTweaksState(hasTweakBackup) }
        val passiveNetDef = async {
            val passive = networkService.inspectPassiveState()
            if (existingNetwork.lastMeasuredMillis != null) {
                existingNetwork.copy(
                    isConnected = passive.isConnected,
                    isEthernet = passive.isEthernet,
                    isWifi = passive.isWifi,
                    transportLabel = passive.transportLabel,
                    wifiBandLabel = passive.wifiBandLabel,
                    rssiDbm = passive.rssiDbm,
                    linkSpeedMbps = passive.linkSpeedMbps,
                    privateDnsMode = passive.privateDnsMode,
                    privateDnsSpecifier = passive.privateDnsSpecifier,
                )
            } else {
                passive
            }
        }

        val storageCategories = categoriesDef.await()
        val unusedApps = unusedDef.await()
        val bloatware = bloatwareDef.await()
        val tweaksState = tweaksDef.await()
        val netDiag = passiveNetDef.await()

        val avail = snapshot?.storageAvailableBytes
        val total = snapshot?.storageTotalBytes
        val freePct = if (avail != null && total != null && total > 0L) {
            ((avail.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else null
        val below20 = freePct != null && freePct < 20

        val activeCount = apps.count { it.isLikelyActive }
        val unstoppedCount = apps.count { it.isNotForceStopped }

        val weighted = HeadroomAnalyzer.computeWeightedHealthScore(
            snapshot = snapshot,
            activeAppsCount = activeCount,
            unstoppedAppsCount = unstoppedCount,
            kernelAudit = kernelAudit,
            networkDiagnostics = netDiag,
        )
        val recommendations = HeadroomAnalyzer.buildPriorityRecommendations(
            snapshot = snapshot,
            activeAppsCount = activeCount,
            unstoppedAppsCount = unstoppedCount,
            kernelAudit = kernelAudit,
            networkDiagnostics = netDiag,
            tweaksState = tweaksState,
            shellTier = shellStatus.tier,
            hasUsageStatsAccess = hasUsageStatsAccess,
        )

        MaintenanceModulesState(
            shellStatus = shellStatus,
            weightedHealth = weighted,
            priorityRecommendations = recommendations,
            protectedPackages = protectedPackages,
            networkDiagnostics = netDiag,
            speedUpTweaks = tweaksState,
            bloatwareCandidates = bloatware,
            bloatwareDisabledCount = bloatware.count { it.isDisabled },
            storageCategories = storageCategories,
            unusedApps = unusedApps,
            storageFreePercent = freePct,
            storageBelow20Percent = below20,
            safJunkSummary = existingSaf,
        )
    }

    suspend fun setAppProtected(packageName: String, label: String, protect: Boolean) {
        maintenanceRepo.setAppProtected(packageName, label, protect)
    }

    suspend fun runNetworkBenchmark(): NetworkDiagnostics {
        val result = networkService.runFullDiagnostics()
        maintenanceRepo.recordBenchmark(
            kind = "network_benchmark",
            metricSummary = "${result.transportLabel}: ${result.downloadMbps ?: 0.0} Mbps · ${result.latencyMs ?: -1} ms",
        )
        return result
    }

    suspend fun applyPrivateDns(hostname: String?): Boolean = networkService.applyPrivateDns(hostname)

    suspend fun applyAnimationPreset(option: AnimationScaleOption): Boolean =
        tweaksAndSafManager.applyAnimationPreset(option)

    suspend fun undoAnimationPreset(): Boolean = tweaksAndSafManager.restoreAnimationSnapshots()

    suspend fun disableBloatware(packageName: String, label: String, brandTag: String): Boolean {
        val res = privilegedShell.disablePackageUser0(packageName)
        if (res.success) {
            maintenanceRepo.saveBloatwareBackup(
                packageName = packageName,
                label = label,
                oemBrand = brandTag,
                previousState = "enabled",
            )
        }
        return res.success
    }

    suspend fun enableBloatware(packageName: String): Boolean {
        val res = privilegedShell.enablePackage(packageName)
        if (res.success) {
            maintenanceRepo.removeBloatwareBackup(packageName)
        }
        return res.success
    }

    suspend fun restoreAllBloatware(): Int {
        val backups = maintenanceRepo.getBloatwareBackupsOnce()
        var restored = 0
        for (item in backups) {
            val res = privilegedShell.enablePackage(item.packageName)
            if (res.success) {
                maintenanceRepo.removeBloatwareBackup(item.packageName)
                restored++
            }
        }
        return restored
    }

    suspend fun scanSafFolder(treeUri: Uri): SafJunkSummary = tweaksAndSafManager.scanSafTree(treeUri)

    suspend fun deleteSafJunk(summary: SafJunkSummary): Int = tweaksAndSafManager.deleteSafFiles(summary.files)
}
