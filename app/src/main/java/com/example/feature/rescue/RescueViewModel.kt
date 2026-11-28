package com.example.feature.rescue

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.egyphs.tvrescue.R
import com.example.ads.AdConstants
import com.example.ads.AdManager
import com.example.data.local.LocalPreferencesRepository
import com.example.data.local.db.BloatwareBackupEntity
import com.example.data.shell.PrivilegedShell
import com.example.data.system.AndroidDeviceTelemetryAdapter
import com.example.data.system.OwnCacheCleaner
import com.example.data.system.RestartExecutionOutcome
import com.example.data.system.SystemActionBridge
import com.example.data.system.UsageAccessLaunchOutcome
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.ActionProvenance
import com.example.domain.model.ActionState
import com.example.domain.model.AnimationScaleOption
import com.example.domain.model.AppActivityStatus
import com.example.domain.model.AppCandidate
import com.example.domain.model.AppCategory
import com.example.domain.model.AppFilter
import com.example.domain.model.AppLocaleOption
import com.example.domain.model.CloseAppsQueueState
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.HandoffType
import com.example.domain.model.PressureBand
import com.example.domain.model.RescueDelta
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.RescueProgressState
import com.example.domain.model.RescueResult
import com.example.domain.model.RescueRunRecord
import com.example.domain.model.RescueStepState
import com.example.domain.model.RescueUiState
import com.example.domain.model.UiText
import com.example.domain.model.UserSymptom
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.util.Locale
import java.util.UUID

class RescueViewModel(application: Application) : AndroidViewModel(application) {

    private val ownCacheCleaner = OwnCacheCleaner(application)
    val systemActionBridge = SystemActionBridge(application)
    private val privilegedShell = PrivilegedShell(application)
    private val realAdapter = AndroidDeviceTelemetryAdapter(
        context = application,
        ownCacheCleaner = ownCacheCleaner,
        systemActionBridge = systemActionBridge,
        privilegedShell = privilegedShell,
    )
    private val preferencesRepository = LocalPreferencesRepository(application)
    private val coordinator = MaintenanceModulesCoordinator(application, privilegedShell, realAdapter)

    var settleDelayMillis: Long = 5_000L

    private val _uiState = MutableStateFlow(RescueUiState())
    val uiState: StateFlow<RescueUiState> = _uiState.asStateFlow()

    private var rescueJob: Job? = null
    private var deepScanJob: Job? = null
    private var cacheCleanJob: Job? = null
    private var lastQueueAppPreSnapshot: DeviceSnapshot? = null
    private var latestBloatwareBackups: List<BloatwareBackupEntity> = emptyList()
    private var latestHasTweakBackup: Boolean = false
    private var hasSyncedAdPrefs = false

    init {
        AdManager.setPersistenceCallback { count, ts ->
            viewModelScope.launch {
                preferencesRepository.saveAdTelemetry(count, ts)
            }
        }
        viewModelScope.launch {
            combine(
                AdManager.isInterstitialReady,
                AdManager.isRewardedReady,
                AdManager.isAdFreeUser,
                AdManager.isPrivacyOptionsRequired,
            ) { interstitialReady, rewardedReady, adFree, privacyRequired ->
                AdSignalsSnapshot(
                    isInterstitialReady = interstitialReady,
                    isRewardedReady = rewardedReady,
                    isAdFreeUser = adFree,
                    isPrivacyOptionsRequired = privacyRequired,
                )
            }.collect { signals ->
                _uiState.update { state ->
                    state.copy(
                        ads = state.ads.copy(
                            isInterstitialReady = signals.isInterstitialReady,
                            isRewardedReady = signals.isRewardedReady,
                            isAdFreeUser = signals.isAdFreeUser,
                            isPrivacyOptionsRequired = signals.isPrivacyOptionsRequired,
                            completedDiagnosesCount = AdManager.completedDiagnosesCount.value,
                            lastInterstitialTimestamp = AdManager.lastInterstitialTimestamp.value,
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                if (!hasSyncedAdPrefs) {
                    hasSyncedAdPrefs = true
                    AdManager.syncPersistedState(
                        isAdFree = prefs.isAdFreeUser,
                        completedDiagnoses = prefs.completedDiagnosesCount,
                        lastInterstitialTs = prefs.lastInterstitialTimestamp,
                    )
                }
                _uiState.update {
                    it.copy(
                        locale = prefs.locale,
                        reduceMotion = prefs.reduceMotion,
                        largeTextMode = prefs.largeTextMode,
                        soundMuted = prefs.soundMuted,
                        history = prefs.history,
                        ads = it.ads.copy(
                            isAdFreeUser = if (hasSyncedAdPrefs) AdManager.isAdFreeUser.value else prefs.isAdFreeUser,
                            completedDiagnosesCount = maxOf(prefs.completedDiagnosesCount, AdManager.completedDiagnosesCount.value),
                            lastInterstitialTimestamp = maxOf(prefs.lastInterstitialTimestamp, AdManager.lastInterstitialTimestamp.value),
                            dailyFreeScansLimit = AdConstants.DAILY_FREE_AI_SCANS,
                            scansUsedToday = prefs.aiScansUsedToday,
                            bonusAiScansToday = prefs.aiBonusScansToday,
                        ),
                    )
                }
                if (_uiState.value.snapshot == null) {
                    refreshTelemetry()
                }
            }
        }
        viewModelScope.launch {
            privilegedShell.probeCapabilities()
        }
        viewModelScope.launch {
            combine(
                coordinator.maintenanceRepo.protectedAppsFlow,
                coordinator.maintenanceRepo.bloatwareBackupsFlow,
                coordinator.maintenanceRepo.tweakSnapshotsFlow,
                privilegedShell.status,
            ) { protectedEntities, bloatBackups, tweakSnaps, shellStatus ->
                QuadrupleRoomState(
                    protectedPkgs = protectedEntities.map { it.packageName }.toSet(),
                    bloatBackups = bloatBackups,
                    hasTweakBackup = tweakSnaps.isNotEmpty(),
                    shellStatus = shellStatus,
                )
            }.collect { combined ->
                latestBloatwareBackups = combined.bloatBackups
                latestHasTweakBackup = combined.hasTweakBackup
                val currentState = _uiState.value
                val apps = if (currentState.candidateApps.isNotEmpty()) {
                    realAdapter.discoverCandidateApps(userProtectedPackages = combined.protectedPkgs)
                } else {
                    currentState.candidateApps
                }
                val modulesState = coordinator.buildModulesState(
                    snapshot = currentState.snapshot,
                    apps = apps,
                    hasUsageStatsAccess = currentState.permissionsStatus.hasUsageStatsAccess,
                    protectedPackages = combined.protectedPkgs,
                    bloatwareBackups = combined.bloatBackups,
                    hasTweakBackup = combined.hasTweakBackup,
                    existingNetwork = currentState.modules.networkDiagnostics,
                    existingSaf = currentState.modules.safJunkSummary,
                    shellStatus = combined.shellStatus,
                )
                _uiState.update { state ->
                    state.copy(
                        candidateApps = apps,
                        selectedApp = state.selectedApp?.let { prev -> apps.find { it.packageName == prev.packageName } } ?: state.selectedApp,
                        modules = modulesState,
                    )
                }
            }
        }
    }

    private data class QuadrupleRoomState(
        val protectedPkgs: Set<String>,
        val bloatBackups: List<BloatwareBackupEntity>,
        val hasTweakBackup: Boolean,
        val shellStatus: com.example.data.shell.PrivilegedShellStatus,
    )

    private data class AdSignalsSnapshot(
        val isInterstitialReady: Boolean,
        val isRewardedReady: Boolean,
        val isAdFreeUser: Boolean,
        val isPrivacyOptionsRequired: Boolean,
    )

    fun refreshTelemetry() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val protectedPkgs = _uiState.value.modules.protectedPackages
            val (snapshot, perms, apps) = coroutineScope {
                val snapDef = async { realAdapter.readSnapshot() }
                val permsDef = async { realAdapter.readPermissionsStatus() }
                val appsDef = async { realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs) }
                Triple(snapDef.await(), permsDef.await(), appsDef.await())
            }
            val current = _uiState.value
            val modulesState = coordinator.buildModulesState(
                snapshot = snapshot,
                apps = apps,
                hasUsageStatsAccess = perms.hasUsageStatsAccess,
                protectedPackages = protectedPkgs,
                bloatwareBackups = latestBloatwareBackups,
                hasTweakBackup = latestHasTweakBackup,
                existingNetwork = current.modules.networkDiagnostics,
                existingSaf = current.modules.safJunkSummary,
            )
            _uiState.update { state ->
                val preservedSelection = state.selectedApp?.let { prev ->
                    apps.find { it.packageName == prev.packageName }
                } ?: apps.firstOrNull()
                state.copy(
                    snapshot = snapshot,
                    permissionsStatus = perms,
                    memoryPressure = HeadroomAnalyzer.analyzeMemory(snapshot),
                    storagePressure = HeadroomAnalyzer.analyzeStorage(snapshot),
                    candidateApps = apps,
                    selectedApp = preservedSelection,
                    modules = modulesState,
                    isRefreshing = false,
                )
            }
        }
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? = realAdapter.loadAppIcon(packageName)

    fun selectSymptom(symptom: UserSymptom) {
        _uiState.update { it.copy(selectedSymptom = symptom) }
    }

    fun startDeepScan() {
        deepScanJob?.cancel()
        deepScanJob = viewModelScope.launch {
            val isAdFree = _uiState.value.ads.isAdFreeUser || AdManager.isAdFreeUser.value
            if (!isAdFree) {
                val consumed = preferencesRepository.consumeAiDiagnosticScan()
                if (!consumed) {
                    // Quota reached: keep UI unblocked with no error popup; user can opt in to Rewarded Ad when ready
                    if (_uiState.value.snapshot == null) {
                        refreshTelemetry()
                    }
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    isDeepScanning = true,
                    deepScanProgressFraction = 0.14f,
                    deepScanStatusText = UiText.Resource(R.string.deep_scan_phase_kernel),
                    feedbackMessageRes = null,
                    liveAnnouncement = UiText.Resource(R.string.deep_scan_running_title),
                )
            }
            yield()

            // Phase 1/4: Kernel /proc/meminfo, ZRAM Swap, CPU load & Hardware specs
            val kernelAudit = realAdapter.readKernelAndHardwareAudit()
            val perms = realAdapter.readPermissionsStatus()
            delay(140L)

            // Phase 2/4: Per-app Cache MB, Data MB, Usage & Stopped flags
            _uiState.update {
                it.copy(
                    permissionsStatus = perms,
                    deepScanProgressFraction = 0.36f,
                    deepScanStatusText = UiText.Resource(R.string.deep_scan_phase_apps, listOf(0, 0)),
                )
            }
            val protectedPkgs = _uiState.value.modules.protectedPackages
            val apps = realAdapter.discoverCandidateApps(
                onProgress = { scanProgress ->
                    val frac = if (scanProgress.totalDiscovered > 0) {
                        0.36f + 0.36f * (scanProgress.scannedCount.toFloat() / scanProgress.totalDiscovered.toFloat())
                    } else 0.56f
                    _uiState.update { state ->
                        state.copy(
                            deepScanProgressFraction = frac.coerceIn(0.36f, 0.72f),
                            deepScanStatusText = UiText.Resource(
                                R.string.deep_scan_phase_apps,
                                listOf(scanProgress.scannedCount, scanProgress.totalDiscovered),
                            ),
                        )
                    }
                },
                userProtectedPackages = protectedPkgs,
            )

            // Phase 3/4: Storage Quotas & Reserved Blocks
            _uiState.update {
                it.copy(
                    deepScanProgressFraction = 0.84f,
                    deepScanStatusText = UiText.Resource(R.string.deep_scan_phase_storage),
                )
            }
            val snapshot = realAdapter.readSnapshot()
            delay(120L)

            // Phase 4/4: Correlate Thermal Headroom & Forensic Findings
            _uiState.update {
                it.copy(
                    deepScanProgressFraction = 0.96f,
                    deepScanStatusText = UiText.Resource(R.string.deep_scan_phase_thermal),
                )
            }
            val curModules = _uiState.value.modules
            val report = HeadroomAnalyzer.buildDeepScanReport(
                snapshot = snapshot,
                permissions = perms,
                discoveredApps = apps,
                kernelAudit = kernelAudit,
                networkDiagnostics = curModules.networkDiagnostics,
                tweaksState = curModules.speedUpTweaks,
                shellTier = curModules.shellStatus.tier,
            )
            val modulesState = coordinator.buildModulesState(
                snapshot = snapshot,
                apps = apps,
                hasUsageStatsAccess = perms.hasUsageStatsAccess,
                protectedPackages = protectedPkgs,
                bloatwareBackups = latestBloatwareBackups,
                hasTweakBackup = latestHasTweakBackup,
                existingNetwork = curModules.networkDiagnostics,
                existingSaf = curModules.safJunkSummary,
                kernelAudit = kernelAudit,
            )
            delay(100L)

            _uiState.update { state ->
                val preservedSelection = state.selectedApp?.let { prev ->
                    apps.find { it.packageName == prev.packageName }
                } ?: apps.firstOrNull()
                state.copy(
                    snapshot = snapshot,
                    permissionsStatus = perms,
                    memoryPressure = report.memoryPressure,
                    storagePressure = report.storagePressure,
                    candidateApps = apps,
                    selectedApp = preservedSelection,
                    modules = modulesState,
                    isDeepScanning = false,
                    deepScanProgressFraction = 1f,
                    deepScanStatusText = null,
                    deepScanReport = report,
                    liveAnnouncement = UiText.Resource(R.string.deep_scan_complete_announce),
                )
            }
        }
    }

    fun startRescue(symptom: UserSymptom = UserSymptom.SLOW_TV) {
        rescueJob?.cancel()
        rescueJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedSymptom = symptom,
                    latestDelta = null,
                    steps = buildStepTemplates(),
                    isRescueRunning = true,
                    isRamCleaning = symptom != UserSymptom.UNRESPONSIVE_TV,
                    isCacheCleaning = false,
                    ramCleanProgress = if (symptom != UserSymptom.UNRESPONSIVE_TV) 0.08f else null,
                    cacheCleanProgress = null,
                    result = null,
                    feedbackMessageRes = null,
                    liveAnnouncement = UiText.Resource(R.string.close_apps_active_title),
                    closeAppsQueue = CloseAppsQueueState(),
                    progress = RescueProgressState(
                        phaseIndex = 1,
                        totalPhases = 6,
                        progressFraction = 0.08f,
                        statusText = UiText.Resource(R.string.progress_scanning_apps),
                        currentTarget = "ActivityManager",
                    ),
                )
            }
            yield()

            val baseline = realAdapter.readSnapshot()
            val perms = realAdapter.readPermissionsStatus()
            _uiState.update {
                it.copy(
                    snapshot = baseline,
                    baselineSnapshot = baseline,
                    permissionsStatus = perms,
                    memoryPressure = HeadroomAnalyzer.analyzeMemory(baseline),
                    storagePressure = HeadroomAnalyzer.analyzeStorage(baseline),
                )
            }

            // PROCESS 1: Close background apps first (honoring protected allowlist & Tier 1 force-stop)
            updateStep(1, ActionState.RUNNING, ActionProvenance.AUTOMATIC)
            val protectedPkgs = _uiState.value.modules.protectedPackages
            val discoveredApps = realAdapter.discoverCandidateApps(
                onProgress = { scanProgress ->
                    val frac = if (scanProgress.totalDiscovered > 0) {
                        0.08f + (0.08f * (scanProgress.scannedCount.toFloat() / scanProgress.totalDiscovered.toFloat()))
                    } else 0.12f
                    _uiState.update { state ->
                        state.copy(
                            progress = state.progress.copy(
                                phaseIndex = 1,
                                progressFraction = frac.coerceIn(0.08f, 0.16f),
                                statusText = UiText.Resource(
                                    R.string.progress_scanning_app_item,
                                    listOf(scanProgress.scannedCount, scanProgress.totalDiscovered, scanProgress.currentLabel),
                                ),
                                currentTarget = scanProgress.currentPackage,
                                appsScannedSoFar = scanProgress.scannedCount,
                                activeAppsFoundSoFar = scanProgress.activeCount,
                            )
                        )
                    }
                },
                userProtectedPackages = protectedPkgs,
            )

            val targetsToClose = HeadroomAnalyzer.selectSmartMemoryTargets(discoveredApps)
            val closedPkgs = mutableListOf<String>()
            val hasPrivileged = privilegedShell.status.value.hasPrivilegedShell
            if (symptom != UserSymptom.UNRESPONSIVE_TV && targetsToClose.isNotEmpty()) {
                targetsToClose.forEachIndexed { idx, app ->
                    val killFrac = 0.16f + (0.12f * ((idx + 1).toFloat() / targetsToClose.size.toFloat()))
                    _uiState.update { state ->
                        state.copy(
                            ramCleanProgress = (0.25f + 0.45f * ((idx + 1).toFloat() / targetsToClose.size.toFloat())).coerceIn(0.25f, 0.70f),
                            progress = state.progress.copy(
                                phaseIndex = 1,
                                progressFraction = killFrac.coerceIn(0.16f, 0.28f),
                                statusText = UiText.Resource(
                                    R.string.progress_closing_app_item,
                                    listOf(idx + 1, targetsToClose.size, app.label),
                                ),
                                currentTarget = app.packageName,
                                processesSignaledSoFar = idx + 1,
                            )
                        )
                    }
                    val killed = if (hasPrivileged) {
                        privilegedShell.forceStopPackage(app.packageName).success ||
                            realAdapter.killBackgroundAppProcess(app.packageName)
                    } else {
                        realAdapter.killBackgroundAppProcess(app.packageName)
                    }
                    if (killed) {
                        closedPkgs += app.packageName
                    }
                    delay(55L)
                }
            }
            if (symptom != UserSymptom.UNRESPONSIVE_TV) {
                realAdapter.trimTransientCaches()
            }

            // Honest 5-second settle window so restarted processes & real RAM headroom are exposed
            delay(settleDelayMillis)
            val appsAfterClose = realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs)
            val restartedAfterSettle = closedPkgs.count { pkg ->
                appsAfterClose.any { it.packageName == pkg && it.isLikelyActive }
            }
            val activeUserAppsAfter = appsAfterClose.filter { it.isLikelyActive }
            val unstoppedAfter = appsAfterClose.filter { it.isNotForceStopped }
            val actionableRemainingCount = if (activeUserAppsAfter.isNotEmpty()) {
                activeUserAppsAfter.size
            } else {
                unstoppedAfter.size
            }

            val step1State: ActionState
            val step1Provenance: ActionProvenance
            val step1Detail: UiText
            val step1Badge: String
            when {
                symptom == UserSymptom.UNRESPONSIVE_TV -> {
                    step1State = ActionState.SKIPPED
                    step1Provenance = ActionProvenance.AUTOMATIC
                    step1Detail = UiText.Resource(R.string.step4_detail_power_cycle)
                    step1Badge = getLocalizedString(R.string.status_skipped)
                }
                closedPkgs.isNotEmpty() -> {
                    step1State = if (actionableRemainingCount == 0) ActionState.DONE else ActionState.WAITING_FOR_USER
                    step1Provenance = if (actionableRemainingCount == 0) ActionProvenance.AUTOMATIC else ActionProvenance.USER_CONFIRMED
                    step1Detail = UiText.Resource(
                        R.string.step_apps_closed_detail,
                        listOf(closedPkgs.size, actionableRemainingCount),
                    )
                    step1Badge = "${closedPkgs.size}"
                }
                actionableRemainingCount > 0 -> {
                    step1State = ActionState.WAITING_FOR_USER
                    step1Provenance = ActionProvenance.USER_CONFIRMED
                    step1Detail = UiText.Resource(R.string.android_confirmation_detail)
                    step1Badge = "$actionableRemainingCount"
                }
                else -> {
                    step1State = ActionState.DONE
                    step1Provenance = ActionProvenance.AUTOMATIC
                    step1Detail = UiText.Resource(R.string.step4_detail_no_apps)
                    step1Badge = "0"
                }
            }
            updateStep(1, step1State, step1Provenance, step1Detail, metricBadge = step1Badge)
            _uiState.update {
                it.copy(
                    candidateApps = appsAfterClose,
                    liveAnnouncement = UiText.Resource(R.string.announce_close_apps_complete),
                    progress = it.progress.copy(
                        phaseIndex = 1,
                        progressFraction = 0.30f,
                        processesSignaledSoFar = closedPkgs.size,
                        activeAppsFoundSoFar = actionableRemainingCount,
                    ),
                )
            }
            delay(120L)

            // PROCESS 2: Reclaim & measure RAM headroom delta
            updateStep(2, ActionState.RUNNING, ActionProvenance.AUTOMATIC)
            _uiState.update {
                it.copy(
                    progress = it.progress.copy(
                        phaseIndex = 2,
                        progressFraction = 0.36f,
                        statusText = UiText.Resource(R.string.progress_analyzing_memory),
                        currentTarget = "ActivityManager.MemoryInfo",
                    )
                )
            }
            val postKillSnap = realAdapter.readSnapshot()
            val postKillMemBand = HeadroomAnalyzer.analyzeMemory(postKillSnap)
            val ramReclaimedBytes = if (baseline.memoryAvailableBytes != null && postKillSnap.memoryAvailableBytes != null) {
                (postKillSnap.memoryAvailableBytes - baseline.memoryAvailableBytes).coerceAtLeast(0L)
            } else 0L
            val memAvailStr = postKillSnap.memoryAvailableBytes?.let(HeadroomAnalyzer::formatBytes)
                ?: getLocalizedString(R.string.not_available_on_tv)
            val reclaimedStr = "+${HeadroomAnalyzer.formatBytes(ramReclaimedBytes)}"
            val step2Detail = UiText.Resource(R.string.ram_reclaimed_detail, listOf(reclaimedStr, memAvailStr))
            val step2State = if (postKillSnap.memoryAvailableBytes == null) ActionState.NOT_AVAILABLE else ActionState.DONE
            val step2Badge = if (ramReclaimedBytes > 0L) reclaimedStr else memAvailStr

            _uiState.update {
                it.copy(
                    snapshot = postKillSnap,
                    memoryPressure = postKillMemBand,
                    storagePressure = HeadroomAnalyzer.analyzeStorage(postKillSnap),
                    ramCleanProgress = if (symptom != UserSymptom.UNRESPONSIVE_TV) 0.96f else null,
                    progress = it.progress.copy(
                        phaseIndex = 2,
                        progressFraction = 0.46f,
                        currentTarget = memAvailStr,
                        ramFreedSoFarBytes = ramReclaimedBytes,
                    ),
                )
            }
            delay(200L)
            updateStep(2, step2State, ActionProvenance.AUTOMATIC, step2Detail, metricBadge = step2Badge)
            _uiState.update {
                it.copy(
                    isRamCleaning = false,
                    ramCleanProgress = null,
                    liveAnnouncement = UiText.Resource(R.string.announce_health_complete),
                )
            }
            delay(120L)

            // PROCESS 3: Own files cleanup
            updateStep(3, ActionState.RUNNING, ActionProvenance.AUTOMATIC)
            _uiState.update {
                it.copy(
                    isCacheCleaning = true,
                    cacheCleanProgress = 0.20f,
                    progress = it.progress.copy(
                        phaseIndex = 3,
                        progressFraction = 0.52f,
                        statusText = UiText.Resource(R.string.progress_clearing_cache),
                        currentTarget = "cacheDir / codeCacheDir",
                    )
                )
            }
            val cacheResult = ownCacheCleaner.clear { cp ->
                _uiState.update { state ->
                    state.copy(
                        cacheCleanProgress = (0.25f + (cp.filesScanned.coerceAtMost(20) / 20f) * 0.65f).coerceIn(0.25f, 0.90f),
                        progress = state.progress.copy(
                            phaseIndex = 3,
                            progressFraction = 0.60f,
                            statusText = UiText.Resource(
                                R.string.progress_clearing_cache_item,
                                listOf(cp.filesScanned, HeadroomAnalyzer.formatBytes(cp.bytesDeleted)),
                            ),
                            currentTarget = cp.currentPath,
                            filesScannedSoFar = cp.filesScanned,
                            bytesCleanedSoFar = cp.bytesDeleted,
                        )
                    )
                }
            }
            val cleanedFormatted = HeadroomAnalyzer.formatBytes(cacheResult.deletedBytes)
            val step3Detail = if (cacheResult.deletedBytes > 0L) {
                UiText.Resource(R.string.own_files_done_summary, listOf(cleanedFormatted))
            } else {
                UiText.Resource(R.string.step2_detail_already_clean, listOf(cacheResult.filesScanned))
            }
            delay(180L)
            updateStep(
                3,
                if (cacheResult.failures > 0 && cacheResult.deletedBytes == 0L) ActionState.FAILED_SAFE else ActionState.DONE,
                ActionProvenance.AUTOMATIC,
                step3Detail,
                metricBadge = cleanedFormatted,
            )
            _uiState.update {
                it.copy(
                    isCacheCleaning = false,
                    cacheCleanProgress = null,
                    liveAnnouncement = UiText.Resource(R.string.announce_own_files_complete),
                )
            }
            delay(120L)

            // PROCESS 4: TV storage & system cache check
            updateStep(4, ActionState.RUNNING, ActionProvenance.SYSTEM_MEDIATED)
            _uiState.update {
                it.copy(
                    progress = it.progress.copy(
                        phaseIndex = 4,
                        progressFraction = 0.72f,
                        statusText = UiText.Resource(R.string.progress_probing_storage),
                        currentTarget = "StorageManager",
                    )
                )
            }
            val refreshed = realAdapter.readSnapshot()
            val refreshedStorageBand = HeadroomAnalyzer.analyzeStorage(refreshed)
            val storAvailStr = refreshed.storageAvailableBytes?.let(HeadroomAnalyzer::formatBytes)
                ?: getLocalizedString(R.string.not_available_on_tv)
            val allocatableBytes = refreshed.allocatableCacheBytes ?: 0L
            val allocatableStr = HeadroomAnalyzer.formatBytes(allocatableBytes)
            val step4State: ActionState
            val step4Provenance: ActionProvenance
            val step4Detail: UiText
            val step4Badge: String
            when {
                refreshed.canLaunchAllCacheClear -> {
                    step4State = ActionState.WAITING_FOR_USER
                    step4Provenance = ActionProvenance.SYSTEM_MEDIATED
                    step4Detail = UiText.Resource(R.string.step3_detail_clear_all, listOf(allocatableStr))
                    step4Badge = allocatableStr
                }
                refreshed.canLaunchStorageSettings && refreshedStorageBand != PressureBand.HEALTHY -> {
                    step4State = ActionState.WAITING_FOR_USER
                    step4Provenance = ActionProvenance.SYSTEM_MEDIATED
                    step4Detail = if (allocatableBytes > 0L) {
                        UiText.Resource(R.string.step3_detail_manage_allocatable, listOf(allocatableStr))
                    } else {
                        UiText.Resource(R.string.step3_detail_manage_ready, listOf(storAvailStr))
                    }
                    step4Badge = storAvailStr
                }
                refreshed.canLaunchStorageSettings -> {
                    step4State = ActionState.DONE
                    step4Provenance = ActionProvenance.SYSTEM_MEDIATED
                    step4Detail = UiText.Resource(R.string.step3_detail_manage_ready, listOf(storAvailStr))
                    step4Badge = storAvailStr
                }
                else -> {
                    step4State = ActionState.NOT_AVAILABLE
                    step4Provenance = ActionProvenance.UNAVAILABLE
                    step4Detail = UiText.Resource(R.string.not_available_on_tv)
                    step4Badge = "N/A"
                }
            }
            delay(180L)
            updateStep(4, step4State, step4Provenance, step4Detail, metricBadge = step4Badge)
            delay(110L)

            // PROCESS 5: Thermal & Restart advisability evaluation
            updateStep(5, ActionState.RUNNING, ActionProvenance.AUTOMATIC)
            _uiState.update {
                it.copy(
                    progress = it.progress.copy(
                        phaseIndex = 5,
                        progressFraction = 0.84f,
                        statusText = UiText.Resource(R.string.restart_checking_title),
                        currentTarget = "PowerManager",
                    )
                )
            }
            val finalSnapshot = realAdapter.readSnapshot()
            val finalPerms = realAdapter.readPermissionsStatus()
            val finalMemBand = HeadroomAnalyzer.analyzeMemory(finalSnapshot)
            val finalStorageBand = HeadroomAnalyzer.analyzeStorage(finalSnapshot)
            val outcome = HeadroomAnalyzer.recommendOutcome(
                symptom = symptom,
                snapshot = finalSnapshot,
                hasCandidateApps = appsAfterClose.isNotEmpty(),
            )
            val restartAdvised = outcome == RescueOutcomeType.RESTART_RECOMMENDED ||
                outcome == RescueOutcomeType.POWER_CYCLE
            val step5State = if (restartAdvised) ActionState.WAITING_FOR_USER else ActionState.DONE
            val step5Detail = if (restartAdvised) {
                UiText.Resource(outcomeTitleRes(outcome))
            } else {
                UiText.Resource(R.string.restart_not_needed)
            }
            val step5Badge = if (restartAdvised) {
                getLocalizedString(R.string.restart_advised_badge)
            } else "OK"
            delay(160L)
            updateStep(5, step5State, ActionProvenance.SYSTEM_MEDIATED, step5Detail, metricBadge = step5Badge)
            delay(100L)

            // PROCESS 6: System Info & TV Tools check
            updateStep(6, ActionState.RUNNING, ActionProvenance.SYSTEM_MEDIATED)
            _uiState.update {
                it.copy(
                    progress = it.progress.copy(
                        phaseIndex = 6,
                        progressFraction = 0.94f,
                        statusText = UiText.Resource(R.string.updates_checking_title),
                        currentTarget = "Settings / Play Store",
                    )
                )
            }
            val hasTools = finalPerms.canOpenTvSettings || finalPerms.canOpenPlayStore
            val step6State = ActionState.DONE
            val step6Provenance = if (hasTools) ActionProvenance.SYSTEM_MEDIATED else ActionProvenance.AUTOMATIC
            val step6Detail = if (hasTools) {
                UiText.Resource(R.string.updates_ready_detail)
            } else {
                UiText.Resource(R.string.system_info_minimal_detail)
            }
            val step6Badge = if (hasTools) "Ready" else "OK"
            delay(160L)
            updateStep(6, step6State, step6Provenance, step6Detail, metricBadge = step6Badge)

            val delta = RescueDelta(
                baselineSnapshot = baseline,
                currentSnapshot = finalSnapshot,
                visitedHandoff = null,
                verifiedAtMillis = System.currentTimeMillis(),
            )
            val finalRamReclaimed = maxOf(
                ramReclaimedBytes,
                (delta.memoryDeltaBytes ?: 0L).coerceAtLeast(0L),
            )
            val durableReclaimed = (delta.memoryDeltaBytes ?: 0L).coerceAtLeast(0L)

            val result = RescueResult(
                outcomeType = outcome,
                completedActions = listOf(
                    "${getLocalizedString(R.string.orbit_step_apps)}: ${closedPkgs.size}",
                    "${getLocalizedString(R.string.orbit_step_ram)}: +${HeadroomAnalyzer.formatBytes(finalRamReclaimed)}",
                    "${getLocalizedString(R.string.orbit_step_own_files)}: $cleanedFormatted",
                ),
                skippedActions = if (symptom == UserSymptom.UNRESPONSIVE_TV) listOf(getLocalizedString(R.string.orbit_step_apps)) else emptyList(),
                ownCacheBeforeBytes = cacheResult.beforeBytes,
                ownCacheDeletedBytes = cacheResult.deletedBytes,
                ownCacheFailures = cacheResult.failures,
                delta = delta,
                ownCacheFilesScanned = cacheResult.filesScanned,
                ownCacheFilesDeleted = cacheResult.filesDeleted,
                allocatableCacheBytes = finalSnapshot.allocatableCacheBytes,
                discoveredAppsCount = appsAfterClose.size,
                activeAppsCount = actionableRemainingCount,
                processesSignaledCount = closedPkgs.size,
                ramReclaimedBytes = finalRamReclaimed,
                appsClosedPackages = closedPkgs,
                restartedAfterSettleCount = restartedAfterSettle,
                durableReclaimedBytes = durableReclaimed,
                settledAtMillis = System.currentTimeMillis(),
            )

            val needsUserAction = step1State == ActionState.WAITING_FOR_USER ||
                step4State == ActionState.WAITING_FOR_USER ||
                step5State == ActionState.WAITING_FOR_USER

            _uiState.update { state ->
                val preservedSelection = state.selectedApp?.let { prev ->
                    appsAfterClose.find { it.packageName == prev.packageName }
                } ?: appsAfterClose.firstOrNull()

                state.copy(
                    snapshot = finalSnapshot,
                    permissionsStatus = finalPerms,
                    memoryPressure = finalMemBand,
                    storagePressure = finalStorageBand,
                    candidateApps = appsAfterClose,
                    selectedApp = preservedSelection,
                    isRescueRunning = false,
                    result = result,
                    latestDelta = delta,
                    liveAnnouncement = UiText.Resource(
                        if (needsUserAction) R.string.announce_android_confirmation else R.string.announce_rescue_done
                    ),
                    progress = state.progress.copy(
                        phaseIndex = 6,
                        progressFraction = 1f,
                        statusText = UiText.Resource(R.string.progress_complete),
                        currentTarget = null,
                        filesScannedSoFar = cacheResult.filesScanned,
                        bytesCleanedSoFar = cacheResult.deletedBytes,
                        appsScannedSoFar = appsAfterClose.size,
                        activeAppsFoundSoFar = actionableRemainingCount,
                        processesSignaledSoFar = closedPkgs.size,
                        ramFreedSoFarBytes = finalRamReclaimed,
                    ),
                )
            }

            preferencesRepository.recordRescueRun(
                RescueRunRecord(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = System.currentTimeMillis(),
                    symptom = symptom,
                    outcomeType = outcome,
                    cleanedBytes = cacheResult.deletedBytes,
                    memoryDeltaBytes = delta.memoryDeltaBytes,
                    capabilityMode = finalSnapshot.capabilityMode,
                    appsClosedCount = closedPkgs.size,
                )
            )
        }
    }

    fun cancelRescue() {
        rescueJob?.cancel()
        cacheCleanJob?.cancel()
        _uiState.update {
            it.copy(
                isRescueRunning = false,
                isRamCleaning = false,
                isCacheCleaning = false,
                ramCleanProgress = null,
                cacheCleanProgress = null,
            )
        }
    }

    fun closeBackgroundAppsStandalone(onComplete: (() -> Unit)? = null) {
        rescueJob?.cancel()
        rescueJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    latestDelta = null,
                    steps = idleOrbitalStepTemplates(initialRunningFirst = true),
                    isRescueRunning = true,
                    isRamCleaning = true,
                    ramCleanProgress = 0.12f,
                    result = null,
                    feedbackMessageRes = null,
                    closeAppsQueue = CloseAppsQueueState(),
                    liveAnnouncement = UiText.Resource(R.string.close_apps_active_title),
                    progress = RescueProgressState(
                        phaseIndex = 1,
                        totalPhases = 2,
                        progressFraction = 0.15f,
                        statusText = UiText.Resource(R.string.progress_scanning_apps),
                        currentTarget = "ActivityManager",
                    ),
                )
            }
            yield()

            val baseline = realAdapter.readSnapshot()
            val protectedPkgs = _uiState.value.modules.protectedPackages
            val discovered = realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs)
            val targets = HeadroomAnalyzer.selectSmartMemoryTargets(discovered)
            val closedPkgs = mutableListOf<String>()
            val hasPrivileged = privilegedShell.status.value.hasPrivilegedShell
            if (targets.isEmpty()) {
                _uiState.update { it.copy(ramCleanProgress = 0.55f) }
                delay(180L)
            } else {
                targets.forEachIndexed { idx, app ->
                    val frac = 0.20f + (0.40f * ((idx + 1).toFloat() / targets.size.coerceAtLeast(1).toFloat()))
                    val wingFrac = 0.18f + (0.56f * ((idx + 1).toFloat() / targets.size.coerceAtLeast(1).toFloat()))
                    _uiState.update { state ->
                        state.copy(
                            ramCleanProgress = wingFrac.coerceIn(0.18f, 0.74f),
                            progress = state.progress.copy(
                                phaseIndex = 1,
                                totalPhases = 2,
                                progressFraction = frac.coerceIn(0.20f, 0.60f),
                                statusText = UiText.Resource(
                                    R.string.progress_closing_app_item,
                                    listOf(idx + 1, targets.size, app.label),
                                ),
                                currentTarget = app.packageName,
                                appsScannedSoFar = discovered.size,
                                processesSignaledSoFar = idx + 1,
                            )
                        )
                    }
                    val killed = if (hasPrivileged) {
                        privilegedShell.forceStopPackage(app.packageName).success ||
                            realAdapter.killBackgroundAppProcess(app.packageName)
                    } else {
                        realAdapter.killBackgroundAppProcess(app.packageName)
                    }
                    if (killed) {
                        closedPkgs += app.packageName
                    }
                    delay(45L)
                }
            }
            _uiState.update { it.copy(ramCleanProgress = 0.86f) }
            realAdapter.trimTransientCaches()
            delay(settleDelayMillis)
            val refreshed = realAdapter.readSnapshot()
            val perms = realAdapter.readPermissionsStatus()
            val appsAfter = realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs)
            val restartedAfterSettle = closedPkgs.count { pkg ->
                appsAfter.any { it.packageName == pkg && it.isLikelyActive }
            }
            val activeAfter = appsAfter.filter { it.isLikelyActive }
            val unstoppedAfter = appsAfter.filter { it.isNotForceStopped }
            val actionableCountAfter = if (activeAfter.isNotEmpty()) activeAfter.size else unstoppedAfter.size
            val ramDelta = if (baseline.memoryAvailableBytes != null && refreshed.memoryAvailableBytes != null) {
                (refreshed.memoryAvailableBytes - baseline.memoryAvailableBytes).coerceAtLeast(0L)
            } else 0L
            val delta = RescueDelta(baseline, refreshed, null, System.currentTimeMillis())

            val step1State = when {
                closedPkgs.isNotEmpty() && actionableCountAfter == 0 -> ActionState.DONE
                actionableCountAfter > 0 -> ActionState.WAITING_FOR_USER
                else -> ActionState.DONE
            }
            val step1Provenance = if (actionableCountAfter == 0) ActionProvenance.AUTOMATIC else ActionProvenance.USER_CONFIRMED
            val step1Detail = if (closedPkgs.isNotEmpty()) {
                UiText.Resource(R.string.step_apps_closed_detail, listOf(closedPkgs.size, actionableCountAfter))
            } else if (actionableCountAfter > 0) {
                UiText.Resource(R.string.android_confirmation_detail)
            } else {
                UiText.Resource(R.string.step4_detail_no_apps)
            }
            val memStr = refreshed.memoryAvailableBytes?.let(HeadroomAnalyzer::formatBytes)
                ?: getLocalizedString(R.string.not_available_on_tv)
            val reclaimedStr = "+${HeadroomAnalyzer.formatBytes(ramDelta)}"
            val outcome = if (activeAfter.isNotEmpty() || (ramDelta == 0L && unstoppedAfter.isNotEmpty())) {
                RescueOutcomeType.FROZEN_APP
            } else {
                HeadroomAnalyzer.recommendOutcome(
                    symptom = _uiState.value.selectedSymptom,
                    snapshot = refreshed,
                    hasCandidateApps = appsAfter.isNotEmpty(),
                )
            }
            val zeroBytesStr = HeadroomAnalyzer.formatBytes(0L)
            val summaryResult = RescueResult(
                outcomeType = outcome,
                completedActions = listOf(
                    "${getLocalizedString(R.string.orbit_step_apps)}: ${closedPkgs.size}",
                    "${getLocalizedString(R.string.orbit_step_ram)}: $reclaimedStr",
                ),
                skippedActions = emptyList(),
                ownCacheBeforeBytes = refreshed.ownCacheBytes,
                ownCacheDeletedBytes = 0L,
                ownCacheFailures = 0,
                delta = delta,
                ownCacheFilesScanned = 0,
                ownCacheFilesDeleted = 0,
                allocatableCacheBytes = refreshed.allocatableCacheBytes,
                discoveredAppsCount = appsAfter.size,
                activeAppsCount = actionableCountAfter,
                processesSignaledCount = closedPkgs.size,
                ramReclaimedBytes = ramDelta,
                appsClosedPackages = closedPkgs,
                restartedAfterSettleCount = restartedAfterSettle,
                durableReclaimedBytes = ramDelta,
                settledAtMillis = System.currentTimeMillis(),
            )

            _uiState.update { state ->
                val preservedSelection = state.selectedApp?.let { prev ->
                    appsAfter.find { it.packageName == prev.packageName }
                } ?: appsAfter.firstOrNull()
                state.copy(
                    snapshot = refreshed,
                    permissionsStatus = perms,
                    memoryPressure = HeadroomAnalyzer.analyzeMemory(refreshed),
                    storagePressure = HeadroomAnalyzer.analyzeStorage(refreshed),
                    candidateApps = appsAfter,
                    selectedApp = preservedSelection,
                    baselineSnapshot = state.baselineSnapshot ?: baseline,
                    latestDelta = delta,
                    isRescueRunning = false,
                    isRamCleaning = false,
                    ramCleanProgress = null,
                    result = summaryResult,
                    liveAnnouncement = UiText.Resource(R.string.announce_close_apps_complete),
                    progress = state.progress.copy(
                        phaseIndex = 2,
                        totalPhases = 2,
                        progressFraction = 1f,
                        statusText = UiText.Resource(R.string.progress_complete),
                        currentTarget = memStr,
                        appsScannedSoFar = appsAfter.size,
                        processesSignaledSoFar = closedPkgs.size,
                        activeAppsFoundSoFar = activeAfter.size,
                        ramFreedSoFarBytes = ramDelta,
                    ),
                )
            }
            updateStep(1, step1State, step1Provenance, step1Detail, metricBadge = "${closedPkgs.size}")
            updateStep(
                2,
                if (refreshed.memoryAvailableBytes == null) ActionState.NOT_AVAILABLE else ActionState.DONE,
                ActionProvenance.AUTOMATIC,
                UiText.Resource(R.string.ram_reclaimed_detail, listOf(reclaimedStr, memStr)),
                metricBadge = if (ramDelta > 0L) reclaimedStr else memStr,
            )
            updateStep(3, ActionState.SKIPPED, ActionProvenance.AUTOMATIC, metricBadge = zeroBytesStr)
            updateStep(4, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED)
            updateStep(5, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED)
            updateStep(6, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED)

            onComplete?.invoke()

            preferencesRepository.recordRescueRun(
                RescueRunRecord(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = System.currentTimeMillis(),
                    symptom = _uiState.value.selectedSymptom,
                    outcomeType = outcome,
                    cleanedBytes = 0L,
                    memoryDeltaBytes = delta.memoryDeltaBytes,
                    capabilityMode = refreshed.capabilityMode,
                    appsClosedCount = closedPkgs.size,
                )
            )
        }
    }

    fun startCloseAppsQueue() {
        viewModelScope.launch {
            val currentApps = _uiState.value.candidateApps.ifEmpty { realAdapter.discoverCandidateApps() }
            val queueCandidates = currentApps
                .filter { it.isLikelyActive }
                .ifEmpty { currentApps.filter { it.isNotForceStopped } }
                .ifEmpty { currentApps.filter { !it.isSystemApp } }
                .ifEmpty { currentApps }
            val baseSnapshot = _uiState.value.snapshot ?: realAdapter.readSnapshot()
            _uiState.update { state ->
                state.copy(
                    candidateApps = currentApps,
                    baselineSnapshot = state.baselineSnapshot ?: baseSnapshot,
                    closeAppsQueue = CloseAppsQueueState(queue = queueCandidates, currentIndex = 0, isActive = true),
                    selectedApp = queueCandidates.firstOrNull() ?: state.selectedApp,
                    feedbackMessageRes = null,
                )
            }
        }
    }

    fun launchCurrentQueueApp(activity: Activity?) {
        val targetApp = _uiState.value.closeAppsQueue.currentApp ?: return
        viewModelScope.launch {
            lastQueueAppPreSnapshot = realAdapter.readSnapshot()
            if (_uiState.value.baselineSnapshot == null) {
                _uiState.update { it.copy(baselineSnapshot = lastQueueAppPreSnapshot) }
            }
            if (systemActionBridge.openAppDetails(activity, targetApp.packageName)) {
                _uiState.update {
                    it.copy(
                        selectedApp = targetApp,
                        pendingHandoff = HandoffType.CLOSE_QUEUE_APP,
                        feedbackMessageRes = null,
                        liveAnnouncement = UiText.Resource(R.string.announce_android_confirmation),
                    )
                }
            } else {
                _uiState.update { it.copy(feedbackMessageRes = R.string.intent_unavailable_fallback) }
            }
        }
    }

    fun skipCurrentQueueApp() {
        _uiState.update { state ->
            val q = state.closeAppsQueue
            val app = q.currentApp ?: return@update state
            val nextIdx = q.currentIndex + 1
            state.copy(
                closeAppsQueue = q.copy(currentIndex = nextIdx, skippedPackages = q.skippedPackages + app.packageName),
                selectedApp = q.queue.getOrNull(nextIdx) ?: state.selectedApp,
            )
        }
    }

    fun finishCloseAppsQueue() {
        _uiState.update { it.copy(closeAppsQueue = CloseAppsQueueState()) }
    }

    fun cleanOwnCacheStandalone(onComplete: (() -> Unit)? = null) {
        cacheCleanJob?.cancel()
        cacheCleanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCacheCleaning = true,
                    cacheCleanProgress = 0.16f,
                    feedbackMessageRes = null,
                    feedbackText = null,
                    feedbackIsError = false,
                    liveAnnouncement = UiText.Resource(R.string.own_files_active_title),
                )
            }
            if (_uiState.value.steps.isNotEmpty() && !_uiState.value.isRescueRunning) {
                updateStep(3, ActionState.RUNNING, ActionProvenance.AUTOMATIC)
            }
            yield()

            val res = ownCacheCleaner.clear { cp ->
                _uiState.update { state ->
                    state.copy(
                        cacheCleanProgress = (0.24f + (cp.filesScanned.coerceAtMost(20) / 20f) * 0.46f).coerceIn(0.24f, 0.70f),
                        progress = state.progress.copy(
                            phaseIndex = 3,
                            progressFraction = 0.5f,
                            statusText = UiText.Resource(
                                R.string.progress_clearing_cache_item,
                                listOf(cp.filesScanned, HeadroomAnalyzer.formatBytes(cp.bytesDeleted)),
                            ),
                            currentTarget = cp.currentPath,
                            filesScannedSoFar = cp.filesScanned,
                            bytesCleanedSoFar = cp.bytesDeleted,
                        )
                    )
                }
            }
            if (onComplete != null || !_uiState.value.isRescueRunning) {
                _uiState.update { it.copy(cacheCleanProgress = 0.80f) }
                delay(140L)
            }
            _uiState.update { it.copy(cacheCleanProgress = 0.94f) }
            val (snapshot, perms, apps) = coroutineScope {
                val snapDef = async { realAdapter.readSnapshot() }
                val permsDef = async { realAdapter.readPermissionsStatus() }
                val appsDef = async { realAdapter.discoverCandidateApps() }
                Triple(snapDef.await(), permsDef.await(), appsDef.await())
            }
            val formatted = HeadroomAnalyzer.formatBytes(res.deletedBytes)
            val hasError = res.failures > 0 && res.deletedBytes == 0L
            val summaryText = when {
                hasError -> null
                res.deletedBytes > 0L -> UiText.Resource(
                    R.string.own_files_feedback_cleaned,
                    listOf(formatted, res.filesDeleted),
                )
                else -> UiText.Resource(
                    R.string.own_files_feedback_already_clean,
                    listOf(res.filesScanned),
                )
            }
            _uiState.update { state ->
                val preservedSelection = state.selectedApp?.let { prev ->
                    apps.find { it.packageName == prev.packageName }
                } ?: apps.firstOrNull()
                state.copy(
                    snapshot = snapshot,
                    permissionsStatus = perms,
                    memoryPressure = HeadroomAnalyzer.analyzeMemory(snapshot),
                    storagePressure = HeadroomAnalyzer.analyzeStorage(snapshot),
                    candidateApps = apps,
                    selectedApp = preservedSelection,
                    isCacheCleaning = false,
                    cacheCleanProgress = null,
                    result = state.result?.copy(
                        ownCacheBeforeBytes = res.beforeBytes,
                        ownCacheDeletedBytes = res.deletedBytes,
                        ownCacheFailures = res.failures,
                        ownCacheFilesScanned = res.filesScanned,
                        ownCacheFilesDeleted = res.filesDeleted,
                    ),
                    liveAnnouncement = UiText.Resource(R.string.announce_own_files_complete),
                    progress = state.progress.copy(
                        progressFraction = 1f,
                        statusText = if (res.deletedBytes > 0L) {
                            UiText.Resource(R.string.own_files_done_summary, listOf(formatted))
                        } else {
                            UiText.Resource(R.string.step2_detail_already_clean, listOf(res.filesScanned))
                        },
                        currentTarget = null,
                        filesScannedSoFar = res.filesScanned,
                        bytesCleanedSoFar = res.deletedBytes,
                    ),
                    feedbackMessageRes = if (hasError) R.string.status_failed_safe else null,
                    feedbackText = summaryText,
                    feedbackIsError = hasError,
                )
            }
            if (_uiState.value.steps.isNotEmpty()) {
                val detail = if (res.deletedBytes > 0L) {
                    UiText.Resource(R.string.own_files_done_summary, listOf(formatted))
                } else {
                    UiText.Resource(R.string.step2_detail_already_clean, listOf(res.filesScanned))
                }
                updateStep(
                    3,
                    if (hasError) ActionState.FAILED_SAFE else ActionState.DONE,
                    ActionProvenance.AUTOMATIC,
                    detail,
                    metricBadge = formatted,
                )
            }
            onComplete?.invoke()
        }
    }

    fun prepareActiveAppsView(preferActiveFilter: Boolean = true) {
        viewModelScope.launch {
            val protectedPkgs = _uiState.value.modules.protectedPackages
            val (perms, currentApps) = coroutineScope {
                val permsDef = async { realAdapter.readPermissionsStatus() }
                val appsDef = async { realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs) }
                permsDef.await() to appsDef.await()
            }
            val targetFilter = if (preferActiveFilter) AppFilter.ACTIVE else AppFilter.ALL
            val visibleApps = filterCandidateApps(currentApps, targetFilter, perms.hasUsageStatsAccess)
            _uiState.update { state ->
                val preserved = state.selectedApp?.takeIf { sel ->
                    visibleApps.any { it.packageName == sel.packageName }
                } ?: visibleApps.firstOrNull()
                state.copy(
                    permissionsStatus = perms,
                    candidateApps = currentApps,
                    appFilter = targetFilter,
                    closeAppsQueue = CloseAppsQueueState(),
                    selectedApp = preserved,
                    feedbackMessageRes = null,
                )
            }
        }
    }

    fun setAppFilter(filter: AppFilter) {
        _uiState.update { state ->
            val matching = filterCandidateApps(state.candidateApps, filter, state.permissionsStatus.hasUsageStatsAccess)
            val nextSelected = state.selectedApp?.takeIf { sel ->
                matching.any { it.packageName == sel.packageName }
            } ?: matching.firstOrNull()
            state.copy(
                appFilter = filter,
                selectedApp = nextSelected,
                closeAppsQueue = CloseAppsQueueState(),
            )
        }
        if (filter == AppFilter.ACTIVE) {
            viewModelScope.launch {
                val protectedPkgs = _uiState.value.modules.protectedPackages
                val (perms, liveApps) = coroutineScope {
                    val permsDef = async { realAdapter.readPermissionsStatus() }
                    val appsDef = async { realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs) }
                    permsDef.await() to appsDef.await()
                }
                _uiState.update { state ->
                    val matching = filterCandidateApps(liveApps, state.appFilter, perms.hasUsageStatsAccess)
                    val nextSelected = state.selectedApp?.takeIf { sel ->
                        matching.any { it.packageName == sel.packageName }
                    } ?: matching.firstOrNull()
                    state.copy(
                        permissionsStatus = perms,
                        candidateApps = liveApps,
                        selectedApp = nextSelected,
                    )
                }
            }
        }
    }

    fun selectApp(app: AppCandidate) {
        _uiState.update {
            it.copy(
                selectedApp = app,
                closeAppsQueue = CloseAppsQueueState(),
            )
        }
    }

    fun onSystemIntentLaunchFailed(fallbackMessageRes: Int = R.string.storage_unavailable_fallback) {
        _uiState.update {
            it.copy(
                pendingHandoff = null,
                feedbackMessageRes = fallbackMessageRes,
            )
        }
    }

    private fun filterCandidateApps(
        apps: List<AppCandidate>,
        filter: AppFilter,
        hasUsageStatsAccess: Boolean,
    ): List<AppCandidate> = when (filter) {
        AppFilter.ALL -> apps
        AppFilter.ACTIVE -> {
            val liveActive = apps.filter { it.isLikelyActive }
            if (liveActive.isNotEmpty() || hasUsageStatsAccess) {
                liveActive
            } else {
                apps.filter { it.isNotForceStopped }
            }
        }
        AppFilter.STREAMING -> apps.filter { it.category == AppCategory.STREAMING }
        AppFilter.GAMES -> apps.filter { it.category == AppCategory.GAME }
        AppFilter.RECENTLY_UPDATED -> apps.sortedByDescending { it.lastUpdateTimeMillis }
    }

    fun launchAppDetails(activity: Activity?, packageName: String) {
        val currentSnapshot = _uiState.value.snapshot
        if (currentSnapshot != null && _uiState.value.baselineSnapshot == null) {
            _uiState.update { it.copy(baselineSnapshot = currentSnapshot) }
        }
        if (systemActionBridge.openAppDetails(activity, packageName)) {
            _uiState.update {
                it.copy(
                    pendingHandoff = HandoffType.APP_CONTROLS,
                    feedbackMessageRes = null,
                    liveAnnouncement = UiText.Resource(R.string.announce_android_confirmation),
                )
            }
        } else {
            _uiState.update { it.copy(feedbackMessageRes = R.string.intent_unavailable_fallback) }
        }
    }

    fun launchAllAppsSettings(activity: Activity?) {
        if (systemActionBridge.openAllAppsSettings(activity)) markPendingHandoff(HandoffType.ALL_APPS_SETTINGS)
        else _uiState.update { it.copy(feedbackMessageRes = R.string.settings_intent_unavailable) }
    }

    fun launchUsageAccessSettings(activity: Activity?): UsageAccessLaunchOutcome {
        val outcome = systemActionBridge.openUsageAccessSettingsWithFallback(activity)
        when (outcome) {
            UsageAccessLaunchOutcome.OPENED_USAGE_ACCESS -> {
                markPendingHandoff(HandoffType.USAGE_ACCESS)
            }
            UsageAccessLaunchOutcome.FELL_BACK_TO_APP_SETTINGS -> {
                markPendingHandoff(HandoffType.USAGE_ACCESS)
                _uiState.update {
                    it.copy(
                        feedbackMessageRes = R.string.usage_access_fallback_snackbar,
                        feedbackText = null,
                        feedbackIsError = false,
                    )
                }
            }
            UsageAccessLaunchOutcome.UNAVAILABLE -> {
                _uiState.update {
                    it.copy(
                        feedbackMessageRes = R.string.usage_access_fallback_snackbar,
                        feedbackText = null,
                        feedbackIsError = true,
                    )
                }
            }
        }
        return outcome
    }

    fun buildClearCacheIntentOrLaunchStorageSettings(activity: Activity?, launchForResult: (Intent) -> Unit) {
        val clearIntent = systemActionBridge.buildAllCacheClearIntent()
        if (clearIntent != null) {
            markPendingHandoff(HandoffType.SYSTEM_CLEAR_CACHE)
            launchForResult(clearIntent)
            return
        }
        launchStorageSettings(launchForResult)
    }

    fun launchStorageSettings(launchForResult: (Intent) -> Unit) {
        val storageIntent = systemActionBridge.buildStorageSettingsIntent()
        if (storageIntent != null) {
            markPendingHandoff(HandoffType.STORAGE_SETTINGS)
            launchForResult(storageIntent)
        } else {
            _uiState.update { it.copy(feedbackMessageRes = R.string.storage_unavailable_fallback) }
        }
    }

    fun openRestartConfirmDialog() {
        _uiState.update { it.copy(showRestartConfirmDialog = true, feedbackMessageRes = null) }
    }

    fun dismissRestartConfirmDialog() {
        _uiState.update { it.copy(showRestartConfirmDialog = false) }
    }

    fun confirmAndExecuteRestart(activity: Activity?) {
        _uiState.update { it.copy(showRestartConfirmDialog = false) }
        viewModelScope.launch {
            when (systemActionBridge.executeConfirmedRestartWithShell(activity, privilegedShell)) {
                RestartExecutionOutcome.DIRECT_REBOOT_TRIGGERED -> {
                    _uiState.update {
                        it.copy(
                            feedbackMessageRes = R.string.restart_direct_triggered_notice,
                            liveAnnouncement = UiText.Resource(R.string.restart_direct_triggered_notice),
                        )
                    }
                }
                RestartExecutionOutcome.OPENED_SYSTEM_RESTART_UI -> {
                    markPendingHandoff(HandoffType.RESTART_SETTINGS)
                }
                RestartExecutionOutcome.UNAVAILABLE -> {
                    _uiState.update { it.copy(feedbackMessageRes = R.string.settings_intent_unavailable) }
                }
            }
        }
    }

    fun launchDeviceSettings(activity: Activity?) {
        if (systemActionBridge.openDeviceSettingsForRestartOrUpdate(activity)) markPendingHandoff(HandoffType.DEVICE_SETTINGS)
        else _uiState.update { it.copy(feedbackMessageRes = R.string.settings_intent_unavailable) }
    }

    fun launchPlayStoreUpdates(activity: Activity?) {
        if (systemActionBridge.openPlayStoreUpdates(activity)) markPendingHandoff(HandoffType.PLAY_UPDATES)
        else _uiState.update { it.copy(feedbackMessageRes = R.string.settings_intent_unavailable) }
    }

    // ---- MVP + v1.1 Module Operations ----

    fun toggleAppProtected(app: AppCandidate) {
        if (app.isImmutableCore) return
        viewModelScope.launch {
            coordinator.setAppProtected(app.packageName, app.label, !app.isProtected)
            _uiState.update { it.copy(feedbackMessageRes = R.string.feedback_action_applied) }
        }
    }

    fun forceStopAppTier1(packageName: String) {
        viewModelScope.launch {
            if (!privilegedShell.status.value.hasPrivilegedShell) {
                _uiState.update { it.copy(feedbackMessageRes = R.string.feedback_tier1_required) }
                return@launch
            }
            val res = privilegedShell.forceStopPackage(packageName)
            _uiState.update {
                it.copy(feedbackMessageRes = if (res.success) R.string.feedback_action_applied else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun restrictAppBackgroundTier1(packageName: String) {
        viewModelScope.launch {
            if (!privilegedShell.status.value.hasPrivilegedShell) {
                _uiState.update { it.copy(feedbackMessageRes = R.string.feedback_tier1_required) }
                return@launch
            }
            val resOps = privilegedShell.setAppOpsBackground(packageName, ignore = true)
            val resBucket = privilegedShell.setStandbyBucket(packageName, "restricted")
            val ok = resOps.success || resBucket.success
            _uiState.update {
                it.copy(feedbackMessageRes = if (ok) R.string.feedback_action_applied else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun trimSystemCachesTier1() {
        viewModelScope.launch {
            if (!privilegedShell.status.value.hasPrivilegedShell) {
                _uiState.update { it.copy(feedbackMessageRes = R.string.feedback_tier1_required) }
                return@launch
            }
            val res = privilegedShell.trimCaches(2L * 1024L * 1024L * 1024L)
            _uiState.update {
                it.copy(feedbackMessageRes = if (res.success) R.string.feedback_action_applied else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun runNetworkBenchmark() {
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    feedbackMessageRes = null,
                    modules = state.modules.copy(
                        networkDiagnostics = state.modules.networkDiagnostics.copy(isMeasuring = true)
                    ),
                )
            }
            val measured = coordinator.runNetworkBenchmark()
            val updatedModules = coordinator.buildModulesState(
                snapshot = _uiState.value.snapshot,
                apps = _uiState.value.candidateApps,
                hasUsageStatsAccess = _uiState.value.permissionsStatus.hasUsageStatsAccess,
                protectedPackages = _uiState.value.modules.protectedPackages,
                bloatwareBackups = latestBloatwareBackups,
                hasTweakBackup = latestHasTweakBackup,
                existingNetwork = measured,
                existingSaf = _uiState.value.modules.safJunkSummary,
            )
            _uiState.update { it.copy(modules = updatedModules) }
        }
    }

    fun applyPrivateDns(hostname: String?) {
        viewModelScope.launch {
            val ok = coordinator.applyPrivateDns(hostname)
            _uiState.update {
                it.copy(feedbackMessageRes = if (ok) R.string.feedback_action_applied else R.string.feedback_tier1_required)
            }
            refreshTelemetry()
        }
    }

    fun applyAnimationPreset(option: AnimationScaleOption) {
        viewModelScope.launch {
            val ok = coordinator.applyAnimationPreset(option)
            _uiState.update {
                it.copy(feedbackMessageRes = if (ok) R.string.feedback_action_applied else R.string.feedback_tier1_required)
            }
            refreshTelemetry()
        }
    }

    fun undoAnimationPreset() {
        viewModelScope.launch {
            val ok = coordinator.undoAnimationPreset()
            _uiState.update {
                it.copy(feedbackMessageRes = if (ok) R.string.feedback_action_applied else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun launchStreamingMode(packageName: String, activity: Activity?) {
        viewModelScope.launch {
            val targets = HeadroomAnalyzer.selectSmartMemoryTargets(_uiState.value.candidateApps)
                .filter { it.packageName != packageName }
            val hasPrivileged = privilegedShell.status.value.hasPrivilegedShell
            targets.forEach { app ->
                if (hasPrivileged) privilegedShell.forceStopPackage(app.packageName)
                else realAdapter.killBackgroundAppProcess(app.packageName)
            }
            realAdapter.trimTransientCaches()
            val launched = systemActionBridge.launchAppByPackage(activity, packageName)
            _uiState.update {
                it.copy(
                    feedbackMessageRes = if (launched) null else R.string.intent_unavailable_fallback,
                    modules = it.modules.copy(
                        speedUpTweaks = it.modules.speedUpTweaks.copy(
                            streamingModeActive = launched,
                            streamingTargetPkg = if (launched) packageName else null,
                        )
                    ),
                )
            }
        }
    }

    fun disableBloatware(packageName: String) {
        viewModelScope.launch {
            val item = _uiState.value.modules.bloatwareCandidates.find { it.packageName == packageName }
            val ok = coordinator.disableBloatware(
                packageName = packageName,
                label = item?.label ?: packageName,
                brandTag = item?.brandTag ?: "System",
            )
            _uiState.update {
                it.copy(feedbackMessageRes = if (ok) R.string.feedback_action_applied else R.string.feedback_tier1_required)
            }
            refreshTelemetry()
        }
    }

    fun enableBloatware(packageName: String) {
        viewModelScope.launch {
            val ok = coordinator.enableBloatware(packageName)
            _uiState.update {
                it.copy(feedbackMessageRes = if (ok) R.string.feedback_action_applied else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun restoreAllBloatware() {
        viewModelScope.launch {
            val count = coordinator.restoreAllBloatware()
            _uiState.update {
                it.copy(feedbackMessageRes = if (count > 0) R.string.feedback_bloatware_restored else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun scanSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    modules = it.modules.copy(
                        safJunkSummary = it.modules.safJunkSummary.copy(isScanning = true)
                    )
                )
            }
            val summary = coordinator.scanSafFolder(treeUri)
            _uiState.update {
                it.copy(modules = it.modules.copy(safJunkSummary = summary))
            }
        }
    }

    fun deleteSafJunk() {
        viewModelScope.launch {
            val curSaf = _uiState.value.modules.safJunkSummary
            if (curSaf.files.isEmpty()) return@launch
            _uiState.update {
                it.copy(
                    modules = it.modules.copy(
                        safJunkSummary = curSaf.copy(isDeleting = true)
                    )
                )
            }
            val deletedCount = coordinator.deleteSafJunk(curSaf)
            val refreshedSaf = curSaf.treeUriString?.let {
                runCatching { coordinator.scanSafFolder(Uri.parse(it)) }.getOrNull()
            } ?: curSaf.copy(files = emptyList(), apkCount = 0, tempOrLogCount = 0, emptyDirCount = 0, totalReclaimableBytes = 0L, isDeleting = false)
            _uiState.update {
                it.copy(
                    feedbackMessageRes = if (deletedCount > 0) R.string.feedback_saf_deleted else R.string.feedback_action_failed,
                    modules = it.modules.copy(safJunkSummary = refreshedSaf),
                )
            }
            refreshTelemetry()
        }
    }

    fun probeCapabilities() {
        viewModelScope.launch {
            privilegedShell.probeCapabilities()
            refreshTelemetry()
        }
    }

    fun discoverAdbPort() {
        viewModelScope.launch {
            val port = privilegedShell.discoverAdbPort()
            if (port == null) {
                _uiState.update { it.copy(feedbackMessageRes = R.string.feedback_action_failed) }
            }
        }
    }

    fun connectAdbPort(port: Int) {
        viewModelScope.launch {
            val res = privilegedShell.connectAdbLoopback(port)
            _uiState.update {
                it.copy(feedbackMessageRes = if (res.success) R.string.feedback_action_applied else R.string.feedback_action_failed)
            }
            refreshTelemetry()
        }
    }

    fun disconnectAdb() {
        viewModelScope.launch {
            privilegedShell.disconnectAdb()
            refreshTelemetry()
        }
    }

    fun launchUninstallPrompt(activity: Activity?, packageName: String) {
        if (systemActionBridge.launchUninstallPrompt(activity, packageName)) {
            markPendingHandoff(HandoffType.APP_CONTROLS)
        } else {
            _uiState.update { it.copy(feedbackMessageRes = R.string.intent_unavailable_fallback) }
        }
    }

    fun openDeveloperOptions(activity: Activity?) {
        if (!systemActionBridge.openDeveloperOptions(activity)) {
            _uiState.update { it.copy(feedbackMessageRes = R.string.settings_intent_unavailable) }
        }
    }

    fun openNetworkSettings(activity: Activity?) {
        if (systemActionBridge.openNetworkSettings(activity)) {
            markPendingHandoff(HandoffType.DEVICE_SETTINGS)
        } else {
            _uiState.update { it.copy(feedbackMessageRes = R.string.settings_intent_unavailable) }
        }
    }

    fun openShizuku(activity: Activity?) {
        if (!systemActionBridge.openShizukuApp(activity)) {
            _uiState.update { it.copy(feedbackMessageRes = R.string.intent_unavailable_fallback) }
        }
    }

    fun onSystemHandoffReturned() {
        val pending = _uiState.value.pendingHandoff
        if (pending == null) {
            refreshTelemetry()
            return
        }
        viewModelScope.launch {
            val protectedPkgs = _uiState.value.modules.protectedPackages
            val refreshed = realAdapter.readSnapshot()
            val perms = realAdapter.readPermissionsStatus()
            val apps = realAdapter.discoverCandidateApps(userProtectedPackages = protectedPkgs)
            val baseline = _uiState.value.baselineSnapshot ?: _uiState.value.snapshot ?: refreshed
            val delta = RescueDelta(baseline, refreshed, pending, System.currentTimeMillis())

            val preAppMem = lastQueueAppPreSnapshot?.memoryAvailableBytes
            val nowMem = refreshed.memoryAvailableBytes
            val perAppDelta = if (preAppMem != null && nowMem != null) nowMem - preAppMem else null
            lastQueueAppPreSnapshot = null

            val updatedModules = coordinator.buildModulesState(
                snapshot = refreshed,
                apps = apps,
                hasUsageStatsAccess = perms.hasUsageStatsAccess,
                protectedPackages = protectedPkgs,
                bloatwareBackups = latestBloatwareBackups,
                hasTweakBackup = latestHasTweakBackup,
                existingNetwork = _uiState.value.modules.networkDiagnostics,
                existingSaf = _uiState.value.modules.safJunkSummary,
            )

            _uiState.update { state ->
                val updatedQueue = if (pending == HandoffType.CLOSE_QUEUE_APP && state.closeAppsQueue.isActive) {
                    val q = state.closeAppsQueue
                    val cur = q.currentApp
                    q.copy(
                        currentIndex = q.currentIndex + 1,
                        reviewedPackages = if (cur != null) q.reviewedPackages + cur.packageName else q.reviewedPackages,
                        totalRamFreedBytes = delta.memoryDeltaBytes ?: (q.totalRamFreedBytes + (perAppDelta ?: 0L)),
                        lastAppDeltaBytes = perAppDelta,
                    )
                } else state.closeAppsQueue

                val updatedSteps = state.steps.map { step ->
                    when {
                        (pending in setOf(HandoffType.APP_CONTROLS, HandoffType.CLOSE_QUEUE_APP, HandoffType.ALL_APPS_SETTINGS)) && step.stepIndex == 1 ->
                            step.copy(state = ActionState.DONE, provenance = ActionProvenance.USER_CONFIRMED, detailText = UiText.Resource(R.string.delta_visited_system))
                        (pending in setOf(HandoffType.SYSTEM_CLEAR_CACHE, HandoffType.STORAGE_SETTINGS)) && step.stepIndex == 4 ->
                            step.copy(state = ActionState.DONE, provenance = ActionProvenance.SYSTEM_MEDIATED, detailText = UiText.Resource(R.string.delta_visited_system))
                        (pending == HandoffType.DEVICE_SETTINGS || pending == HandoffType.RESTART_SETTINGS) && step.stepIndex == 5 ->
                            step.copy(state = ActionState.DONE, provenance = ActionProvenance.SYSTEM_MEDIATED, detailText = UiText.Resource(R.string.delta_visited_system))
                        pending == HandoffType.PLAY_UPDATES && step.stepIndex == 6 ->
                            step.copy(state = ActionState.DONE, provenance = ActionProvenance.SYSTEM_MEDIATED, detailText = UiText.Resource(R.string.delta_visited_system))
                        else -> step
                    }
                }
                val updatedReport = state.deepScanReport?.let { prevReport ->
                    HeadroomAnalyzer.buildDeepScanReport(
                        snapshot = refreshed,
                        permissions = perms,
                        discoveredApps = apps,
                        kernelAudit = prevReport.kernelAudit,
                        networkDiagnostics = updatedModules.networkDiagnostics,
                        tweaksState = updatedModules.speedUpTweaks,
                        shellTier = updatedModules.shellStatus.tier,
                    )
                }
                state.copy(
                    snapshot = refreshed,
                    permissionsStatus = perms,
                    memoryPressure = HeadroomAnalyzer.analyzeMemory(refreshed),
                    storagePressure = HeadroomAnalyzer.analyzeStorage(refreshed),
                    candidateApps = apps,
                    selectedApp = updatedQueue.currentApp ?: state.selectedApp,
                    steps = updatedSteps,
                    closeAppsQueue = updatedQueue,
                    latestDelta = delta,
                    deepScanReport = updatedReport,
                    modules = updatedModules,
                    result = state.result?.let { prev ->
                        prev.copy(
                            delta = delta,
                            activeAppsCount = run {
                                val liveCount = apps.count { !it.isSystemApp && it.isLikelyActive }
                                if (liveCount > 0 || perms.hasUsageStatsAccess) {
                                    liveCount
                                } else {
                                    apps.count { !it.isSystemApp && it.isNotForceStopped }
                                }
                            },
                            ramReclaimedBytes = maxOf(
                                prev.ramReclaimedBytes,
                                (delta.memoryDeltaBytes ?: 0L).coerceAtLeast(0L),
                            ),
                        )
                    },
                    pendingHandoff = null,
                    liveAnnouncement = UiText.Resource(R.string.delta_visited_system),
                )
            }
        }
    }

    fun setLocale(option: AppLocaleOption) { viewModelScope.launch { preferencesRepository.setLocale(option) } }

    fun toggleQuickLanguage() {
        val currentIsArabic = when (_uiState.value.locale) {
            AppLocaleOption.ARABIC -> true
            AppLocaleOption.ENGLISH -> false
            AppLocaleOption.SYSTEM -> localizedContext().resources.configuration.locales[0].language.equals("ar", ignoreCase = true)
        }
        setLocale(if (currentIsArabic) AppLocaleOption.ENGLISH else AppLocaleOption.ARABIC)
    }

    fun setReduceMotion(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setReduceMotion(enabled) } }
    fun setLargeTextMode(enabled: Boolean) { viewModelScope.launch { preferencesRepository.setLargeTextMode(enabled) } }
    fun setSoundMuted(muted: Boolean) { viewModelScope.launch { preferencesRepository.setSoundMuted(muted) } }
    fun clearHistory() { viewModelScope.launch { preferencesRepository.clearHistory() } }
    fun clearFeedbackMessage() { _uiState.update { it.copy(feedbackMessageRes = null, feedbackText = null, feedbackIsError = true) } }

    fun setAdFreeUser(enabled: Boolean) {
        AdManager.setAdFreeUser(enabled)
        _uiState.update {
            it.copy(ads = it.ads.copy(isAdFreeUser = enabled))
        }
        viewModelScope.launch {
            preferencesRepository.setAdFreeUser(enabled)
        }
    }

    fun grantRewardedAiScans(bonusScans: Int = AdConstants.REWARDED_SCAN_BONUS) {
        viewModelScope.launch {
            preferencesRepository.addBonusAiScans(bonusScans)
            val shouldStartScan = _uiState.value.deepScanReport == null || _uiState.value.ads.remainingAiScansToday <= 0
            if (shouldStartScan) {
                startDeepScan()
            }
        }
    }

    fun setScreenTestPatternActive(active: Boolean) {
        _uiState.update { it.copy(isScreenTestPatternActive = active) }
    }

    fun openPrivacyPreferences(activity: Activity?) {
        AdManager.showPrivacyOptionsForm(
            activity = activity,
            onUnavailable = {
                _uiState.update {
                    it.copy(
                        feedbackMessageRes = R.string.settings_privacy_form_unavailable,
                        feedbackText = null,
                        feedbackIsError = false,
                    )
                }
            },
        )
    }

    fun completeDiagnosticAndReturnHome(
        activity: Activity?,
        sessionKey: String?,
        onNavigateHome: () -> Unit,
    ) {
        AdManager.showInterstitialIfEligible(
            activity = activity,
            sessionKey = sessionKey,
            onComplete = onNavigateHome,
        )
    }

    fun saveRepairReport(activity: Activity?, sessionKey: String? = null) {
        viewModelScope.launch {
            runCatching {
                val ctx = getApplication<Application>()
                val reportsDir = java.io.File(ctx.filesDir, "repair_reports").apply { mkdirs() }
                val ts = System.currentTimeMillis()
                val reportFile = java.io.File(reportsDir, "tv_rescue_report_$ts.txt")
                val state = _uiState.value
                val snap = state.snapshot
                val deep = state.deepScanReport
                val rescue = state.result
                val body = buildString {
                    appendLine("TV Rescue Repair Report")
                    appendLine("Generated: $ts")
                    appendLine("Memory Available: ${snap?.memoryAvailableBytes ?: -1} / ${snap?.memoryTotalBytes ?: -1}")
                    appendLine("Storage Available: ${snap?.storageAvailableBytes ?: -1} / ${snap?.storageTotalBytes ?: -1}")
                    appendLine("Thermal: ${snap?.thermalStatus ?: "N/A"}")
                    deep?.let {
                        appendLine("Deep Scan Score: ${it.healthScorePercent ?: -1}%")
                        appendLine("Findings: ${it.findings.size}")
                    }
                    rescue?.let {
                        appendLine("Rescue Outcome: ${it.outcomeType}")
                        appendLine("RAM Reclaimed: ${it.ramReclaimedBytes} bytes")
                        appendLine("Cache Deleted: ${it.ownCacheDeletedBytes} bytes")
                    }
                }
                reportFile.writeText(body)
            }
            _uiState.update {
                it.copy(
                    feedbackMessageRes = R.string.repair_report_saved_feedback,
                    feedbackText = null,
                    feedbackIsError = false,
                )
            }
            AdManager.showInterstitialIfEligible(
                activity = activity,
                sessionKey = sessionKey,
            )
        }
    }

    fun reportInaccurateAiAdvice(source: String, detailSummary: String = "") {
        viewModelScope.launch {
            runCatching {
                val ctx = getApplication<Application>()
                val logsDir = java.io.File(ctx.filesDir, "ai_feedback_logs").apply { mkdirs() }
                val logFile = java.io.File(logsDir, "ai_feedback.log")
                val entry = buildString {
                    append(System.currentTimeMillis())
                    append(" | source=")
                    append(source)
                    if (detailSummary.isNotBlank()) {
                        append(" | summary=")
                        append(detailSummary.replace('\n', ' '))
                    }
                    append('\n')
                }
                logFile.appendText(entry)
            }
            _uiState.update {
                it.copy(
                    feedbackMessageRes = R.string.ai_feedback_logged_toast,
                    feedbackText = null,
                    feedbackIsError = false,
                )
            }
        }
    }

    private fun markPendingHandoff(type: HandoffType) {
        val base = _uiState.value.baselineSnapshot ?: _uiState.value.snapshot
        _uiState.update {
            it.copy(
                baselineSnapshot = base,
                pendingHandoff = type,
                feedbackMessageRes = null,
                feedbackText = null,
                feedbackIsError = true,
                liveAnnouncement = UiText.Resource(R.string.announce_android_confirmation),
            )
        }
    }

    private fun updateStep(index: Int, state: ActionState, provenance: ActionProvenance, detail: UiText? = null, metricBadge: String? = null) {
        _uiState.update { current ->
            current.copy(
                steps = current.steps.map { step ->
                    if (step.stepIndex == index) {
                        step.copy(
                            state = state,
                            provenance = provenance,
                            detailText = detail ?: step.detailText,
                            metricBadge = metricBadge ?: step.metricBadge,
                        )
                    } else step
                }
            )
        }
    }

    private fun buildStepTemplates(): List<RescueStepState> = idleOrbitalStepTemplates(initialRunningFirst = true)

    private fun outcomeTitleRes(outcome: RescueOutcomeType): Int = when (outcome) {
        RescueOutcomeType.RECOVERED -> R.string.result_recovered_title
        RescueOutcomeType.SYSTEM_CACHE_AVAILABLE -> R.string.result_system_cache_title
        RescueOutcomeType.FROZEN_APP -> R.string.result_frozen_app_title
        RescueOutcomeType.RESTART_RECOMMENDED -> R.string.result_restart_title
        RescueOutcomeType.POWER_CYCLE -> R.string.result_power_cycle_title
    }

    private fun localizedContext(): Context {
        val base = getApplication<Application>()
        val targetLocale = when (_uiState.value.locale) {
            AppLocaleOption.SYSTEM -> return base
            AppLocaleOption.ENGLISH -> Locale.forLanguageTag("en")
            AppLocaleOption.ARABIC -> Locale.forLanguageTag("ar")
        }
        val config = Configuration(base.resources.configuration).apply { setLocale(targetLocale) }
        return base.createConfigurationContext(config)
    }

    private fun getLocalizedString(resId: Int, vararg formatArgs: Any): String =
        localizedContext().getString(resId, *formatArgs)

    companion object {
        fun idleOrbitalStepTemplates(initialRunningFirst: Boolean = false): List<RescueStepState> = listOf(
            RescueStepState(
                stepIndex = 1,
                titleRes = R.string.orbit_step_apps,
                state = if (initialRunningFirst) ActionState.RUNNING else ActionState.SKIPPED,
                provenance = ActionProvenance.AUTOMATIC,
            ),
            RescueStepState(2, R.string.orbit_step_ram, ActionState.SKIPPED, ActionProvenance.AUTOMATIC),
            RescueStepState(3, R.string.orbit_step_own_files, ActionState.SKIPPED, ActionProvenance.AUTOMATIC),
            RescueStepState(4, R.string.orbit_step_system_cache, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED),
            RescueStepState(5, R.string.orbit_step_restart, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED),
            RescueStepState(6, R.string.orbit_step_updates, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED),
        )
    }
}
