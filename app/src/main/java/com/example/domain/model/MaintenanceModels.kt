package com.example.domain.model

import androidx.annotation.StringRes
import com.example.data.shell.CapabilityTier
import com.example.data.shell.PrivilegedShellStatus

data class WeightedHealthBreakdown(
    val overallScore: Int,
    val storageScore: Int,      // Weight: 30%
    val backgroundScore: Int,   // Weight: 25%
    val ramPsiScore: Int,       // Weight: 15%
    val thermalScore: Int,      // Weight: 10%
    val uptimeScore: Int,       // Weight: 10%
    val networkScore: Int,      // Weight: 10%
)

enum class RecommendationActionType {
    FREE_STORAGE,
    TRIM_BACKGROUND,
    RESTART_TV,
    OPTIMIZE_DNS,
    REDUCE_ANIMATIONS,
    TIER_SETUP,
    USAGE_ACCESS,
}

data class PriorityRecommendation(
    val id: String,
    @StringRes val titleRes: Int,
    val detailText: UiText,
    val severity: DeepScanSeverity,
    val impactLabelRes: Int,
    val actionType: RecommendationActionType,
    @StringRes val actionLabelRes: Int,
    val requiredTier: CapabilityTier = CapabilityTier.TIER_0_STANDARD,
)

enum class StreamingVerdict {
    READY_4K,
    HD_ONLY,
    BUFFER_RISK,
    OFFLINE,
    UNMEASURED,
}

data class DnsServerProbe(
    val id: String,
    val name: String,
    val ipAddress: String,
    val privateDnsHostname: String,
    val latencyMs: Long?,
    val reachable: Boolean,
)

data class NetworkDiagnostics(
    val isConnected: Boolean = false,
    val isEthernet: Boolean = false,
    val isWifi: Boolean = false,
    val transportLabel: String = "Offline",
    val wifiBandLabel: String? = null,
    val rssiDbm: Int? = null,
    val linkSpeedMbps: Int? = null,
    val latencyMs: Long? = null,
    val jitterMs: Long? = null,
    val downloadMbps: Double? = null,
    val streamingVerdict: StreamingVerdict = StreamingVerdict.UNMEASURED,
    val privateDnsMode: String? = null,
    val privateDnsSpecifier: String? = null,
    val dnsProbes: List<DnsServerProbe> = emptyList(),
    val isMeasuring: Boolean = false,
    val lastMeasuredMillis: Long? = null,
    val errorDetail: String? = null,
)

enum class AnimationScaleOption(val value: Float) {
    NORMAL_1X(1.0f),
    FAST_0_5X(0.5f),
    OFF(0.0f),
}

data class SpeedUpTweaksState(
    val windowScale: Float = 1.0f,
    val transitionScale: Float = 1.0f,
    val animatorScale: Float = 1.0f,
    val hasSnapshotBackup: Boolean = false,
    val canWriteSettingsDirectly: Boolean = false,
    val isApplying: Boolean = false,
    val streamingModeActive: Boolean = false,
    val streamingTargetPkg: String? = null,
)

enum class BloatwareSafety {
    SAFE,
    CAUTION,
    DO_NOT_TOUCH,
}

data class BloatwareCandidate(
    val packageName: String,
    val label: String,
    val brandTag: String,
    val safety: BloatwareSafety,
    val description: String,
    val isDisabled: Boolean,
    val isInRestoreBackup: Boolean = false,
)

data class StorageCategoryItem(
    val id: String,
    @StringRes val labelRes: Int,
    val bytes: Long,
)

data class UnusedAppCandidate(
    val packageName: String,
    val label: String,
    val daysSinceUsed: Int?,
    val totalBytes: Long,
    val canUninstall: Boolean,
)

enum class SafJunkKind {
    APK,
    TEMP_OR_LOG,
    EMPTY_DIR,
}

data class SafJunkFile(
    val uriString: String,
    val name: String,
    val kind: SafJunkKind,
    val sizeBytes: Long,
)

data class SafJunkSummary(
    val treeUriString: String? = null,
    val treeDisplayName: String? = null,
    val apkCount: Int = 0,
    val tempOrLogCount: Int = 0,
    val emptyDirCount: Int = 0,
    val totalReclaimableBytes: Long = 0L,
    val files: List<SafJunkFile> = emptyList(),
    val isScanning: Boolean = false,
    val isDeleting: Boolean = false,
)

data class MaintenanceModulesState(
    val shellStatus: PrivilegedShellStatus = PrivilegedShellStatus(),
    val weightedHealth: WeightedHealthBreakdown? = null,
    val priorityRecommendations: List<PriorityRecommendation> = emptyList(),
    val protectedPackages: Set<String> = emptySet(),
    val networkDiagnostics: NetworkDiagnostics = NetworkDiagnostics(),
    val speedUpTweaks: SpeedUpTweaksState = SpeedUpTweaksState(),
    val bloatwareCandidates: List<BloatwareCandidate> = emptyList(),
    val bloatwareDisabledCount: Int = 0,
    val storageCategories: List<StorageCategoryItem> = emptyList(),
    val unusedApps: List<UnusedAppCandidate> = emptyList(),
    val storageFreePercent: Int? = null,
    val storageBelow20Percent: Boolean = false,
    val safJunkSummary: SafJunkSummary = SafJunkSummary(),
)
