package com.example.data.system

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.egyphs.tvrescue.R
import com.example.data.local.db.BloatwareBackupEntity
import com.example.data.shell.CapabilityTier
import com.example.data.shell.PrivilegedShellGateway
import com.example.domain.action.OemBloatwareCatalog
import com.example.domain.action.ProtectedAppsPolicy
import com.example.domain.model.AppActivityStatus
import com.example.domain.model.AppCandidate
import com.example.domain.model.AppCategory
import com.example.domain.model.BloatwareCandidate
import com.example.domain.model.BloatwareSafety
import com.example.domain.model.CapabilityMode
import com.example.domain.model.DeviceLimitation
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.KernelMemoryAudit
import com.example.domain.model.StorageCategoryItem
import com.example.domain.model.SystemPermissionsStatus
import com.example.domain.model.ThermalStatusBand
import com.example.domain.model.UnusedAppCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class AppScanProgress(
    val currentLabel: String,
    val currentPackage: String,
    val scannedCount: Int,
    val activeCount: Int,
    val totalDiscovered: Int,
)

interface DeviceTelemetryAdapter {
    suspend fun readSnapshot(): DeviceSnapshot
    suspend fun readPermissionsStatus(): SystemPermissionsStatus
    suspend fun readKernelAndHardwareAudit(): KernelMemoryAudit = KernelMemoryAudit()
    suspend fun discoverCandidateApps(
        onProgress: ((AppScanProgress) -> Unit)? = null,
        userProtectedPackages: Set<String> = emptySet(),
    ): List<AppCandidate>
    suspend fun discoverCandidateApps(
        onProgress: ((AppScanProgress) -> Unit)?,
    ): List<AppCandidate> = discoverCandidateApps(onProgress, emptySet())
    suspend fun killBackgroundAppProcess(packageName: String): Boolean = false
    suspend fun loadAppIcon(packageName: String): ImageBitmap?
    fun trimTransientCaches(): Int = 0
}

class AndroidDeviceTelemetryAdapter(
    private val context: Context,
    private val ownCacheCleaner: OwnCacheCleaner,
    private val systemActionBridge: SystemActionBridge,
    private val privilegedShell: PrivilegedShellGateway? = null,
) : DeviceTelemetryAdapter {

    private val iconCache = mutableMapOf<String, ImageBitmap>()

    override suspend fun readPermissionsStatus(): SystemPermissionsStatus = withContext(Dispatchers.IO) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val isDeviceOwner = try {
            dpm?.isDeviceOwnerApp(context.packageName) == true
        } catch (_: Throwable) {
            false
        }
        SystemPermissionsStatus(
            hasKillBackgroundPermission = systemActionBridge.hasKillBackgroundPermission(),
            hasUsageStatsAccess = systemActionBridge.hasUsageStatsAccess(),
            canClearAllAppCache = systemActionBridge.canOfferAllCacheClear(),
            canOpenStorageSettings = systemActionBridge.canOfferStorageSettings(),
            canOpenAllAppsSettings = systemActionBridge.canResolveAllAppsSettings(),
            canOpenTvSettings = systemActionBridge.canResolveTvSettings(),
            canOpenPlayStore = systemActionBridge.canResolvePlayStoreUpdates(),
            isSystemOrDeviceOwner = isDeviceOwner,
            canDirectReboot = systemActionBridge.isDeviceOwnerWithAdmin(),
        )
    }

    override suspend fun readSnapshot(): DeviceSnapshot = withContext(Dispatchers.IO) {
        val limitations = mutableListOf<DeviceLimitation>()

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        var memAvail: Long? = null
        var memTotal: Long? = null
        var memThreshold: Long? = null
        var isLowMem: Boolean? = null
        var isLowRam = false
        var memoryClassMb: Int? = null
        var runningProcessesCount = 0

        if (activityManager != null) {
            try {
                val memInfo = ActivityManager.MemoryInfo()
                activityManager.getMemoryInfo(memInfo)
                memAvail = memInfo.availMem
                memTotal = memInfo.totalMem
                memThreshold = memInfo.threshold
                isLowMem = memInfo.lowMemory
                isLowRam = activityManager.isLowRamDevice
                memoryClassMb = activityManager.memoryClass
                runningProcessesCount = queryRunningProcessImportanceMap().size
            } catch (e: SecurityException) {
                limitations += DeviceLimitation("MemoryInfo", e.message ?: "Restricted by OS")
            } catch (e: UnsupportedOperationException) {
                limitations += DeviceLimitation("MemoryInfo", e.message ?: "Unsupported on TV")
            }
        } else {
            limitations += DeviceLimitation("ActivityManager", "Service unavailable")
        }

        var storageAvail: Long? = null
        var storageTotal: Long? = null
        try {
            val statFs = StatFs(Environment.getDataDirectory().path)
            storageAvail = statFs.availableBytes
            storageTotal = statFs.totalBytes
        } catch (e: SecurityException) {
            limitations += DeviceLimitation("StorageStatFs", e.message ?: "Storage metric restricted")
        } catch (e: IllegalArgumentException) {
            limitations += DeviceLimitation("StorageStatFs", e.message ?: "Storage path unavailable")
        }

        var allocatableCache: Long? = null
        var cacheQuota: Long? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
                if (storageManager != null) {
                    allocatableCache = storageManager.getAllocatableBytes(StorageManager.UUID_DEFAULT)
                    cacheQuota = storageManager.getCacheQuotaBytes(StorageManager.UUID_DEFAULT)
                }
            } catch (_: Throwable) {
                // Optional telemetry; unavailable on some OEMs
            }
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalStatus = readThermalStatus(powerManager)
        val isPowerSaveMode = try {
            powerManager?.isPowerSaveMode
        } catch (_: Throwable) {
            null
        }
        val uptimeMillis = try {
            SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            null
        }

        val ownCache = ownCacheCleaner.measureCache()
        val canClearAll = systemActionBridge.canOfferAllCacheClear()
        val canOpenStorage = systemActionBridge.canOfferStorageSettings()
        val capabilityMode = detectCapabilityMode(canClearAll)

        DeviceSnapshot(
            capturedAtMillis = System.currentTimeMillis(),
            memoryAvailableBytes = memAvail,
            memoryTotalBytes = memTotal,
            memoryLowThresholdBytes = memThreshold,
            isLowMemoryFlag = isLowMem,
            isLowRamDevice = isLowRam,
            storageAvailableBytes = storageAvail,
            storageTotalBytes = storageTotal,
            allocatableCacheBytes = allocatableCache,
            ownCacheBytes = ownCache.totalBytes,
            capabilityMode = capabilityMode,
            canLaunchAllCacheClear = canClearAll,
            canLaunchStorageSettings = canOpenStorage,
            limitations = limitations,
            ownCacheFileCount = ownCache.fileCount,
            cacheQuotaBytes = cacheQuota,
            memoryClassMb = memoryClassMb,
            thermalStatus = thermalStatus,
            runningProcessesCount = runningProcessesCount,
            systemUptimeMillis = uptimeMillis,
            isPowerSaveMode = isPowerSaveMode,
        )
    }

    override suspend fun readKernelAndHardwareAudit(): KernelMemoryAudit = withContext(Dispatchers.IO) {
        val memInfoMap = readProcMemInfoKb()
        val (load1m, load5m) = readProcLoadAvg()

        var thermalHeadroom: Float? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val headroom = pm?.getThermalHeadroom(10)
                if (headroom != null && !headroom.isNaN() && headroom >= 0f) {
                    thermalHeadroom = headroom
                }
            }
        }

        var reservedStorage: Long? = null
        runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            reservedStorage = (statFs.freeBytes - statFs.availableBytes).coerceAtLeast(0L)
        }

        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val rawModel = Build.MODEL?.trim().orEmpty()
        val modelDisplay = when {
            manufacturer.isBlank() -> rawModel
            rawModel.startsWith(manufacturer, ignoreCase = true) -> rawModel
            else -> "$manufacturer $rawModel"
        }.trim()

        val (psiSome, psiFull) = readProcPsiMemory()

        KernelMemoryAudit(
            pageCacheBytes = memInfoMap["Cached"]?.times(1024L),
            buffersBytes = memInfoMap["Buffers"]?.times(1024L),
            reclaimableSlabBytes = memInfoMap["SReclaimable"]?.times(1024L),
            swapTotalBytes = memInfoMap["SwapTotal"]?.times(1024L),
            swapFreeBytes = memInfoMap["SwapFree"]?.times(1024L),
            cpuLoad1m = load1m,
            cpuLoad5m = load5m,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            thermalHeadroomFraction = thermalHeadroom,
            reservedSystemStorageBytes = reservedStorage,
            deviceModel = modelDisplay,
            androidVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else null,
            psiSomeAvg10 = psiSome,
            psiFullAvg10 = psiFull,
        )
    }

    override suspend fun discoverCandidateApps(
        onProgress: ((AppScanProgress) -> Unit)?,
        userProtectedPackages: Set<String>,
    ): List<AppCandidate> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val discoveredPackages = linkedMapOf<String, AppCandidate>()
        val now = System.currentTimeMillis()
        val hasUsageStats = systemActionBridge.hasUsageStatsAccess()
        val usageSignals = if (hasUsageStats) queryUsageSignals(now) else emptyMap()
        val runningImportanceMap = queryRunningProcessImportanceMap()
        val runningPssMap = queryRunningProcessPssBytesMap()
        val homeLauncherPkg = resolveDefaultHomePackage(pm)
        val enabledImes = queryEnabledImePackages()
        val storageStatsManager = if (hasUsageStats && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager }.getOrNull()
        } else {
            null
        }
        val myUser = Process.myUserHandle()

        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolveInfos = buildList {
            addAll(queryActivitiesCompat(pm, leanbackIntent))
            addAll(queryActivitiesCompat(pm, launcherIntent))
        }

        val uniqueInfos = resolveInfos.distinctBy { it.activityInfo?.packageName }
            .filter { info ->
                val pkg = info.activityInfo?.packageName
                pkg != null && pkg != context.packageName && pkg != homeLauncherPkg
            }

        var scannedCount = 0
        var activeCount = 0
        val recentUsageThresholdMs = now - 2 * 3_600_000L

        for (info in uniqueInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            try {
                val appInfo = getApplicationInfoCompat(pm, pkg)
                val pkgInfo = getPackageInfoCompat(pm, pkg)
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                val isSystemFlag = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val isStopped = (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0
                val category = classifyCategory(pkg, appInfo)
                val isCoreSettingsUtility = pkg in CORE_OS_SETTINGS_PACKAGES ||
                    (isSystemFlag && !isUpdatedSystem && category == AppCategory.UTILITY)
                val effectiveIsSystem = isSystemFlag && !isUpdatedSystem && category == AppCategory.UTILITY

                val usageSignal = usageSignals[pkg]
                val lastUsed = maxOf(
                    usageSignal?.lastUsedMillis ?: 0L,
                    usageSignal?.lastActiveEventMillis ?: 0L,
                )
                val procImportance = runningImportanceMap[pkg]
                val inRunningProcesses = procImportance != null
                val isForegroundOrServiceSticky = procImportance != null &&
                    procImportance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE

                val activityStatus = when {
                    isCoreSettingsUtility || isStopped -> AppActivityStatus.FORCE_STOPPED
                    isForegroundOrServiceSticky || inRunningProcesses -> AppActivityStatus.LIVE_PROCESS
                    hasUsageStats && usageSignal?.isAliveByEvent == true -> AppActivityStatus.USAGE_ACTIVE
                    hasUsageStats && lastUsed >= recentUsageThresholdMs -> AppActivityStatus.USAGE_RECENT
                    else -> AppActivityStatus.UNSTOPPED
                }

                // Strictly use authentic OS runtime / UsageStats signals for isLikelyActive.
                val isLikelyActive = activityStatus == AppActivityStatus.LIVE_PROCESS ||
                    activityStatus == AppActivityStatus.USAGE_ACTIVE ||
                    activityStatus == AppActivityStatus.USAGE_RECENT

                val isNotForceStopped = !isCoreSettingsUtility && !effectiveIsSystem && !isStopped

                var perAppCacheBytes: Long? = null
                var perAppDataBytes: Long? = null
                if (storageStatsManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        val s = storageStatsManager.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, myUser)
                        perAppCacheBytes = s.cacheBytes
                        perAppDataBytes = s.dataBytes
                    }
                }

                val supportsDetails = systemActionBridge.canResolveAppDetails(pkg)
                val apkFootprint = measureApkFootprintBytes(appInfo)
                val pssBytes = runningPssMap[pkg]
                val protection = ProtectedAppsPolicy.evaluate(
                    packageName = pkg,
                    selfPackageName = context.packageName,
                    defaultLauncherPackage = homeLauncherPkg,
                    enabledImePackages = enabledImes,
                    userProtectedPackages = userProtectedPackages,
                )

                scannedCount++
                if (isLikelyActive) activeCount++

                val candidate = AppCandidate(
                    packageName = pkg,
                    label = label,
                    category = category,
                    isSystemApp = effectiveIsSystem,
                    lastUpdateTimeMillis = pkgInfo?.lastUpdateTime ?: 0L,
                    supportsAppDetails = supportsDetails,
                    apkFootprintBytes = apkFootprint,
                    versionName = pkgInfo?.versionName,
                    isLikelyActive = isLikelyActive,
                    lastUsedTimeMillis = lastUsed,
                    activityStatus = activityStatus,
                    isNotForceStopped = isNotForceStopped && !protection.isProtected,
                    cacheBytes = perAppCacheBytes,
                    dataBytes = perAppDataBytes,
                    foregroundTimeTodayMillis = usageSignal?.totalTimeInForeground ?: 0L,
                    pssBytes = pssBytes,
                    isProtected = protection.isProtected,
                    isImmutableCore = protection.isImmutableCore,
                    protectedReasonRes = protection.reasonRes,
                )
                discoveredPackages[pkg] = candidate

                onProgress?.invoke(
                    AppScanProgress(
                        currentLabel = label,
                        currentPackage = pkg,
                        scannedCount = scannedCount,
                        activeCount = activeCount,
                        totalDiscovered = uniqueInfos.size,
                    )
                )
            } catch (_: PackageManager.NameNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }

        discoveredPackages.values.sortedWith(
            compareBy<AppCandidate> { it.isSystemApp }
                .thenByDescending { it.isLikelyActive }
                .thenByDescending { it.isNotForceStopped }
                .thenByDescending { it.lastUsedTimeMillis }
                .thenByDescending { it.cacheBytes ?: 0L }
                .thenBy { it.category.ordinal }
                .thenByDescending { it.apkFootprintBytes }
                .thenBy { it.label.lowercase() }
        )
    }

    override suspend fun killBackgroundAppProcess(packageName: String): Boolean = withContext(Dispatchers.IO) {
        if (packageName == context.packageName) return@withContext false
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@withContext false
        return@withContext try {
            am.killBackgroundProcesses(packageName)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    private data class UsageSignal(
        val lastUsedMillis: Long = 0L,
        val lastActiveEventMillis: Long = 0L,
        val totalTimeInForeground: Long = 0L,
        val isAliveByEvent: Boolean = false,
    )

    private fun readProcMemInfoKb(): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        runCatching {
            val file = File("/proc/meminfo")
            if (!file.canRead()) return@runCatching
            file.useLines { lines ->
                lines.forEach { line ->
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val key = line.substring(0, colon).trim()
                        if (key in PROC_MEM_KEYS) {
                            val numToken = line.substring(colon + 1)
                                .trim()
                                .split(Regex("\\s+"))
                                .firstOrNull()
                                ?.toLongOrNull()
                            if (numToken != null) {
                                result[key] = numToken
                            }
                        }
                    }
                }
            }
        }
        return result
    }

    private fun readProcLoadAvg(): Pair<String?, String?> {
        return runCatching {
            val file = File("/proc/loadavg")
            if (!file.canRead()) return@runCatching null to null
            val tokens = file.readText().trim().split(Regex("\\s+"))
            val l1 = tokens.getOrNull(0)
            val l5 = tokens.getOrNull(1)
            l1 to l5
        }.getOrElse { null to null }
    }

    private fun readProcPsiMemory(): Pair<Float?, Float?> {
        return runCatching {
            val file = File("/proc/pressure/memory")
            if (!file.canRead()) return@runCatching null to null
            var someAvg10: Float? = null
            var fullAvg10: Float? = null
            file.useLines { lines ->
                lines.forEach { line ->
                    val avgMatch = PSI_AVG10_REGEX.find(line)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                    if (line.startsWith("some") && avgMatch != null) someAvg10 = avgMatch
                    if (line.startsWith("full") && avgMatch != null) fullAvg10 = avgMatch
                }
            }
            someAvg10 to fullAvg10
        }.getOrElse { null to null }
    }

    private fun queryEnabledImePackages(): Set<String> {
        return runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.mapNotNull { it.packageName }?.toSet().orEmpty()
        }.getOrDefault(emptySet())
    }

    @Suppress("DEPRECATION")
    private fun queryRunningProcessPssBytesMap(): Map<String, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return emptyMap()
        return try {
            val running = am.runningAppProcesses.orEmpty()
            if (running.isEmpty()) return emptyMap()
            val bounded = running.take(40)
            val pids = bounded.map { it.pid }.toIntArray()
            val memInfos = am.getProcessMemoryInfo(pids)
            val result = mutableMapOf<String, Long>()
            bounded.forEachIndexed { idx, proc ->
                val pssKb = memInfos.getOrNull(idx)?.totalPss?.toLong() ?: 0L
                if (pssKb > 0L) {
                    val pssBytes = pssKb * 1024L
                    proc.pkgList?.forEach { pkg ->
                        result[pkg] = (result[pkg] ?: 0L) + pssBytes
                    }
                    if (proc.pkgList.isNullOrEmpty()) {
                        proc.processName?.substringBefore(':')?.takeIf { it.contains('.') }?.let { pkg ->
                            result[pkg] = (result[pkg] ?: 0L) + pssBytes
                        }
                    }
                }
            }
            result
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    suspend fun buildStorageBreakdown(
        snapshot: DeviceSnapshot?,
        apps: List<AppCandidate>,
    ): List<StorageCategoryItem> = withContext(Dispatchers.IO) {
        if (snapshot == null) return@withContext emptyList()
        val total = snapshot.storageTotalBytes ?: return@withContext emptyList()
        val free = (snapshot.storageAvailableBytes ?: 0L).coerceAtLeast(0L)
        val appCodeAndData = apps.sumOf { (it.apkFootprintBytes) + (it.dataBytes ?: 0L) }.coerceAtLeast(0L)
        val appCaches = apps.sumOf { it.cacheBytes ?: 0L } + (snapshot.ownCacheBytes)
        val used = (total - free).coerceAtLeast(0L)
        val otherSystem = (used - appCodeAndData - appCaches).coerceAtLeast(0L)

        listOf(
            StorageCategoryItem("apps", R.string.storage_cat_apps, appCodeAndData),
            StorageCategoryItem("cache", R.string.storage_cat_cache, appCaches),
            StorageCategoryItem("other", R.string.storage_cat_system_other, otherSystem),
            StorageCategoryItem("free", R.string.storage_cat_free, free),
        )
    }

    suspend fun discoverUnusedApps(
        apps: List<AppCandidate>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<UnusedAppCandidate> = withContext(Dispatchers.IO) {
        apps.filter { !it.isSystemApp && !it.isImmutableCore && it.packageName != context.packageName }
            .map { app ->
                val days = if (app.lastUsedTimeMillis > 0L) {
                    ((nowMillis - app.lastUsedTimeMillis) / 86_400_000L).toInt().coerceAtLeast(0)
                } else {
                    null
                }
                val totalBytes = app.apkFootprintBytes + (app.dataBytes ?: 0L) + (app.cacheBytes ?: 0L)
                UnusedAppCandidate(
                    packageName = app.packageName,
                    label = app.label,
                    daysSinceUsed = days,
                    totalBytes = totalBytes,
                    canUninstall = app.supportsAppDetails,
                )
            }
            .sortedWith(
                compareByDescending<UnusedAppCandidate> { it.daysSinceUsed ?: Int.MAX_VALUE }
                    .thenByDescending { it.totalBytes }
            )
    }

    suspend fun discoverBloatwareCandidates(
        backupEntities: List<BloatwareBackupEntity>,
    ): List<BloatwareCandidate> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val homeLauncherPkg = resolveDefaultHomePackage(pm)
        val enabledImes = queryEnabledImePackages()
        val backupMap = backupEntities.associateBy { it.packageName }
        val result = linkedMapOf<String, BloatwareCandidate>()

        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedPkgs = (queryActivitiesCompat(pm, leanbackIntent) + queryActivitiesCompat(pm, launcherIntent))
            .mapNotNull { it.activityInfo?.packageName }
            .toMutableSet()

        // Include backed-up disabled packages even if launcher activity is hidden while disabled!
        resolvedPkgs.addAll(backupMap.keys)

        for (pkg in resolvedPkgs) {
            val appInfo = runCatching { getApplicationInfoCompat(pm, pkg) }.getOrNull() ?: continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val protection = ProtectedAppsPolicy.evaluate(
                packageName = pkg,
                selfPackageName = context.packageName,
                defaultLauncherPackage = homeLauncherPkg,
                enabledImePackages = enabledImes,
            )
            val catalog = OemBloatwareCatalog.lookup(pkg, protection.isImmutableCore)
            if (catalog == null && !isSystem) continue

            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg).ifBlank { pkg }
            val isDisabled = !appInfo.enabled ||
                pm.getApplicationEnabledSetting(pkg) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                pm.getApplicationEnabledSetting(pkg) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED

            val safety = catalog?.safety ?: if (protection.isImmutableCore) BloatwareSafety.DO_NOT_TOUCH else BloatwareSafety.CAUTION
            val brand = catalog?.brandTag ?: "System"
            val desc = catalog?.description ?: "Preinstalled TV system package."

            result[pkg] = BloatwareCandidate(
                packageName = pkg,
                label = label,
                brandTag = brand,
                safety = safety,
                description = desc,
                isDisabled = isDisabled,
                isInRestoreBackup = backupMap.containsKey(pkg),
            )
        }

        result.values.sortedWith(
            compareBy<BloatwareCandidate> { it.safety.ordinal }
                .thenByDescending { it.isDisabled }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun readThermalStatus(powerManager: PowerManager?): ThermalStatusBand {
        if (powerManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return ThermalStatusBand.UNAVAILABLE
        }
        return try {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> ThermalStatusBand.COOL
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalStatusBand.LIGHT
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalStatusBand.MODERATE
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalStatusBand.SEVERE
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalStatusBand.CRITICAL
                else -> ThermalStatusBand.UNAVAILABLE
            }
        } catch (_: Throwable) {
            ThermalStatusBand.UNAVAILABLE
        }
    }

    private fun queryRunningProcessImportanceMap(): Map<String, Int> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return emptyMap()
        return try {
            val running = am.runningAppProcesses.orEmpty()
            val pkgs = mutableMapOf<String, Int>()
            for (proc in running) {
                if (proc.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED) continue
                proc.pkgList?.forEach { pkg ->
                    if (pkg != context.packageName) {
                        val prev = pkgs[pkg]
                        if (prev == null || proc.importance < prev) {
                            pkgs[pkg] = proc.importance
                        }
                    }
                }
                proc.processName?.substringBefore(':')?.takeIf { it.contains('.') && it != context.packageName }?.let { pkg ->
                    val prev = pkgs[pkg]
                    if (prev == null || proc.importance < prev) {
                        pkgs[pkg] = proc.importance
                    }
                }
            }
            pkgs
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    @Suppress("DEPRECATION")
    private fun queryUsageSignals(now: Long): Map<String, UsageSignal> {
        if (!systemActionBridge.hasUsageStatsAccess()) return emptyMap()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
            val result = mutableMapOf<String, UsageSignal>()

            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 24 * 3_600_000L, now)
            stats.orEmpty().forEach { stat ->
                if (stat.totalTimeInForeground > 0L || stat.lastTimeUsed > 0L) {
                    val prev = result[stat.packageName]
                    result[stat.packageName] = (prev ?: UsageSignal()).copy(
                        lastUsedMillis = maxOf(prev?.lastUsedMillis ?: 0L, stat.lastTimeUsed),
                        totalTimeInForeground = (prev?.totalTimeInForeground ?: 0L) + stat.totalTimeInForeground,
                    )
                }
            }

            val events = usm.queryEvents(now - 6 * 3_600_000L, now)
            val event = UsageEvents.Event()
            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val prev = result[pkg] ?: UsageSignal()
                val isForegroundEvent = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                            event.eventType == UsageEvents.Event.FOREGROUND_SERVICE_START))
                val isBackgroundStopEvent = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        (event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                            event.eventType == UsageEvents.Event.ACTIVITY_STOPPED ||
                            event.eventType == UsageEvents.Event.FOREGROUND_SERVICE_STOP))
                when {
                    isForegroundEvent -> {
                        result[pkg] = prev.copy(
                            lastActiveEventMillis = maxOf(prev.lastActiveEventMillis, event.timeStamp),
                            isAliveByEvent = true,
                        )
                    }
                    isBackgroundStopEvent -> {
                        result[pkg] = prev.copy(
                            lastUsedMillis = maxOf(prev.lastUsedMillis, event.timeStamp),
                            isAliveByEvent = false,
                        )
                    }
                }
            }
            result
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveDefaultHomePackage(pm: PackageManager): String? {
        return try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                pm.resolveActivity(homeIntent, 0)
            }
            resolved?.activityInfo?.packageName
        } catch (_: Throwable) {
            null
        }
    }

    private companion object {
        val CORE_OS_SETTINGS_PACKAGES = setOf(
            "com.android.tv.settings",
            "com.android.settings",
            "com.android.systemui",
        )
        val PROC_MEM_KEYS = setOf(
            "Cached",
            "Buffers",
            "SReclaimable",
            "SwapTotal",
            "SwapFree",
        )
        val PSI_AVG10_REGEX = Regex("avg10=([0-9]+(?:\\.[0-9]+)?)")
    }

    override suspend fun loadAppIcon(packageName: String): ImageBitmap? = withContext(Dispatchers.IO) {
        synchronized(iconCache) {
            iconCache[packageName]
        }?.let { return@withContext it }

        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = drawableToBoundedBitmap(drawable, 72)
            val imageBitmap = bitmap.asImageBitmap()
            synchronized(iconCache) {
                if (iconCache.size < 40) {
                    iconCache[packageName] = imageBitmap
                }
            }
            imageBitmap
        } catch (_: Throwable) {
            null
        }
    }

    override fun trimTransientCaches(): Int {
        synchronized(iconCache) {
            val count = iconCache.size
            iconCache.clear()
            return count
        }
    }

    private fun measureApkFootprintBytes(appInfo: ApplicationInfo): Long {
        var total = 0L
        appInfo.sourceDir?.let { path ->
            runCatching {
                val file = File(path)
                if (file.exists()) total += file.length()
            }
        }
        appInfo.splitSourceDirs?.forEach { splitPath ->
            runCatching {
                val file = File(splitPath)
                if (file.exists()) total += file.length()
            }
        }
        return total
    }

    private fun detectCapabilityMode(canClearAll: Boolean): CapabilityMode {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val isDeviceOwner = try {
            dpm?.isDeviceOwnerApp(context.packageName) == true
        } catch (_: Throwable) {
            false
        }
        return when {
            isDeviceOwner -> CapabilityMode.MANAGED_DEVICE
            canClearAll -> CapabilityMode.SYSTEM_STORAGE_AVAILABLE
            else -> CapabilityMode.STANDARD_TV
        }
    }

    @Suppress("DEPRECATION")
    private fun queryActivitiesCompat(pm: PackageManager, intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(intent, 0)
        }

    @Suppress("DEPRECATION")
    private fun getApplicationInfoCompat(pm: PackageManager, packageName: String) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            pm.getApplicationInfo(packageName, 0)
        }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(pm: PackageManager, packageName: String) =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageInfo(packageName, 0)
            }
        } catch (_: Throwable) {
            null
        }

    private fun classifyCategory(packageName: String, appInfo: ApplicationInfo): AppCategory {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAME
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_AUDIO -> return AppCategory.STREAMING
            }
        }
        val lower = packageName.lowercase()
        return when {
            listOf("netflix", "youtube", "disney", "prime", "hulu", "plex", "kodi", "twitch", "tv", "stream", "video", "iptv", "vlc", "spotify", "shahid", "watchit")
                .any { lower.contains(it) } -> AppCategory.STREAMING
            listOf("game", "play.games", "retro", "steam").any { lower.contains(it) } -> AppCategory.GAME
            else -> AppCategory.UTILITY
        }
    }

    private fun drawableToBoundedBitmap(drawable: Drawable, targetPx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, targetPx, targetPx, true)
        }
        val bitmap = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
