package com.example.data.shell

import kotlinx.coroutines.flow.StateFlow

enum class CapabilityTier {
    TIER_0_STANDARD,
    TIER_1_PRIVILEGED_SHELL,
    TIER_2_ROOT_OR_OWNER,
}

enum class ShellTransport {
    NONE,
    DEVICE_OWNER,
    SHIZUKU,
    WIRELESS_ADB,
    ROOT_SU,
}

data class ShellCommandResult(
    val success: Boolean,
    val exitCode: Int = -1,
    val stdout: String = "",
    val stderr: String = "",
    val transportUsed: ShellTransport = ShellTransport.NONE,
)

data class PrivilegedShellStatus(
    val tier: CapabilityTier = CapabilityTier.TIER_0_STANDARD,
    val transport: ShellTransport = ShellTransport.NONE,
    val shizukuInstalled: Boolean = false,
    val shizukuBinderAlive: Boolean = false,
    val shizukuPermissionGranted: Boolean = false,
    val adbConnected: Boolean = false,
    val adbPort: Int? = null,
    val discoveredAdbPort: Int? = null,
    val rootAvailable: Boolean = false,
    val isDeviceOwner: Boolean = false,
    val hasWriteSecureSettings: Boolean = false,
    val lastProbeMillis: Long = 0L,
    val lastError: String? = null,
) {
    val hasPrivilegedShell: Boolean
        get() = tier != CapabilityTier.TIER_0_STANDARD
}

interface PrivilegedShellGateway {
    val status: StateFlow<PrivilegedShellStatus>
    suspend fun probeCapabilities(): PrivilegedShellStatus
    suspend fun runCommand(command: String): ShellCommandResult
    suspend fun connectAdbLoopback(port: Int): ShellCommandResult
    suspend fun disconnectAdb()
    suspend fun discoverAdbPort(): Int?
    suspend fun forceStopPackage(packageName: String): ShellCommandResult
    suspend fun trimCaches(targetBytes: Long): ShellCommandResult
    suspend fun disablePackageUser0(packageName: String): ShellCommandResult
    suspend fun enablePackage(packageName: String): ShellCommandResult
    suspend fun putGlobalSetting(key: String, value: String): ShellCommandResult
    suspend fun setStandbyBucket(packageName: String, bucket: String): ShellCommandResult
    suspend fun setAppOpsBackground(packageName: String, ignore: Boolean): ShellCommandResult
    suspend fun rebootDevice(): ShellCommandResult
}
