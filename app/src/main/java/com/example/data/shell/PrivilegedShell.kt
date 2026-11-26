package com.example.data.shell

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Unified Capability Tier & Privileged Shell router:
 * Root (`su`) -> Device Owner -> Shizuku (`moe.shizuku.privileged.api`) -> Wireless ADB (`127.0.0.1`) -> Tier 0 Standard.
 */
class PrivilegedShell(private val context: Context) : PrivilegedShellGateway {

    private val shizukuBridge = ShizukuShellBridge(context)
    private val adbClient = AdbLoopbackClient(context)
    private val rootBridge = RootShellBridge()

    private val _status = MutableStateFlow(PrivilegedShellStatus())
    override val status: StateFlow<PrivilegedShellStatus> = _status.asStateFlow()

    override suspend fun probeCapabilities(): PrivilegedShellStatus = coroutineScope {
        val shizukuDef = async { shizukuBridge.probe() }
        val rootDef = async { rootBridge.probeRoot() }
        val adbPort = adbClient.currentPort()
        val adbConnected = adbClient.isConnected()

        val shizuku = shizukuDef.await()
        val rootOk = rootDef.await()
        val isDeviceOwner = runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.isDeviceOwnerApp(context.packageName) == true
        }.getOrDefault(false)

        val hasWriteSecure = runCatching {
            context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val transport = when {
            rootOk -> ShellTransport.ROOT_SU
            isDeviceOwner -> ShellTransport.DEVICE_OWNER
            shizuku.binderAlive && shizuku.permissionGranted -> ShellTransport.SHIZUKU
            adbConnected -> ShellTransport.WIRELESS_ADB
            else -> ShellTransport.NONE
        }

        val tier = when (transport) {
            ShellTransport.ROOT_SU, ShellTransport.DEVICE_OWNER -> CapabilityTier.TIER_2_ROOT_OR_OWNER
            ShellTransport.SHIZUKU, ShellTransport.WIRELESS_ADB -> CapabilityTier.TIER_1_PRIVILEGED_SHELL
            ShellTransport.NONE -> CapabilityTier.TIER_0_STANDARD
        }

        val newStatus = PrivilegedShellStatus(
            tier = tier,
            transport = transport,
            shizukuInstalled = shizuku.installed,
            shizukuBinderAlive = shizuku.binderAlive,
            shizukuPermissionGranted = shizuku.permissionGranted,
            adbConnected = adbConnected,
            adbPort = adbPort,
            discoveredAdbPort = _status.value.discoveredAdbPort,
            rootAvailable = rootOk,
            isDeviceOwner = isDeviceOwner,
            hasWriteSecureSettings = hasWriteSecure,
            lastProbeMillis = System.currentTimeMillis(),
            lastError = _status.value.lastError,
        )
        _status.value = newStatus
        newStatus
    }

    override suspend fun discoverAdbPort(): Int? {
        val port = adbClient.discoverLocalAdbPort()
        if (port != null) {
            _status.value = _status.value.copy(discoveredAdbPort = port, lastError = null)
        }
        return port
    }

    override suspend fun connectAdbLoopback(port: Int): ShellCommandResult {
        val res = adbClient.connectAndVerify(port)
        _status.value = _status.value.copy(
            lastError = if (res.success) null else res.stderr.takeIf { it.isNotBlank() },
        )
        probeCapabilities()
        return res
    }

    override suspend fun disconnectAdb() {
        adbClient.disconnect()
        probeCapabilities()
    }

    override suspend fun runCommand(command: String): ShellCommandResult {
        val current = probeIfStale()
        val res = when (current.transport) {
            ShellTransport.ROOT_SU -> rootBridge.execute(command)
            ShellTransport.SHIZUKU -> shizukuBridge.execute(command)
            ShellTransport.WIRELESS_ADB -> adbClient.execute(command)
            ShellTransport.DEVICE_OWNER, ShellTransport.NONE -> {
                if (adbClient.isConnected()) {
                    adbClient.execute(command)
                } else {
                    ShellCommandResult(
                        success = false,
                        stderr = "Privileged shell unavailable (Tier 0)",
                        transportUsed = ShellTransport.NONE,
                    )
                }
            }
        }
        if (!res.success && res.stderr.isNotBlank()) {
            _status.value = _status.value.copy(lastError = res.stderr)
        }
        return res
    }

    override suspend fun forceStopPackage(packageName: String): ShellCommandResult {
        if (!SAFE_PKG_REGEX.matches(packageName) || packageName == context.packageName) {
            return ShellCommandResult(success = false, stderr = "Invalid or protected target")
        }
        return runCommand("am force-stop $packageName")
    }

    override suspend fun trimCaches(targetBytes: Long): ShellCommandResult {
        val bounded = targetBytes.coerceAtLeast(100L * 1024L * 1024L)
        return runCommand("pm trim-caches $bounded")
    }

    override suspend fun disablePackageUser0(packageName: String): ShellCommandResult {
        if (!SAFE_PKG_REGEX.matches(packageName) || packageName == context.packageName) {
            return ShellCommandResult(success = false, stderr = "Invalid or protected target")
        }
        return runCommand("pm disable-user --user 0 $packageName")
    }

    override suspend fun enablePackage(packageName: String): ShellCommandResult {
        if (!SAFE_PKG_REGEX.matches(packageName)) {
            return ShellCommandResult(success = false, stderr = "Invalid target")
        }
        return runCommand("pm enable $packageName")
    }

    override suspend fun putGlobalSetting(key: String, value: String): ShellCommandResult {
        if (!SAFE_SETTING_REGEX.matches(key) || !SAFE_SETTING_VALUE_REGEX.matches(value)) {
            return ShellCommandResult(success = false, stderr = "Unsafe setting key or value")
        }
        return runCommand("settings put global $key $value")
    }

    override suspend fun setStandbyBucket(packageName: String, bucket: String): ShellCommandResult {
        if (!SAFE_PKG_REGEX.matches(packageName) || bucket !in ALLOWED_STANDBY_BUCKETS) {
            return ShellCommandResult(success = false, stderr = "Invalid standby bucket parameters")
        }
        return runCommand("am set-standby-bucket $packageName $bucket")
    }

    override suspend fun setAppOpsBackground(packageName: String, ignore: Boolean): ShellCommandResult {
        if (!SAFE_PKG_REGEX.matches(packageName) || packageName == context.packageName) {
            return ShellCommandResult(success = false, stderr = "Invalid or protected target")
        }
        val mode = if (ignore) "ignore" else "allow"
        val r1 = runCommand("cmd appops set $packageName RUN_IN_BACKGROUND $mode")
        val r2 = runCommand("cmd appops set $packageName RUN_ANY_IN_BACKGROUND $mode")
        return if (r1.success || r2.success) r1.copy(success = true) else r1
    }

    override suspend fun rebootDevice(): ShellCommandResult {
        return runCommand("svc power reboot || reboot")
    }

    private suspend fun probeIfStale(): PrivilegedShellStatus {
        val current = _status.value
        val now = System.currentTimeMillis()
        return if (current.lastProbeMillis == 0L || now - current.lastProbeMillis > 8_000L) {
            probeCapabilities()
        } else {
            current
        }
    }

    private companion object {
        val SAFE_PKG_REGEX = Regex("^[a-zA-Z0-9._]+$")
        val SAFE_SETTING_REGEX = Regex("^[a-z0-9_]+$")
        val SAFE_SETTING_VALUE_REGEX = Regex("^[a-zA-Z0-9._-]+$")
        val ALLOWED_STANDBY_BUCKETS = setOf("active", "working_set", "frequent", "rare", "restricted")
    }
}
