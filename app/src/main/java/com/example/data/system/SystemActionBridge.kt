package com.example.data.system

import android.app.Activity
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import com.example.data.shell.PrivilegedShellGateway
import com.example.data.shell.ShizukuShellBridge

enum class RestartExecutionOutcome {
    DIRECT_REBOOT_TRIGGERED,
    OPENED_SYSTEM_RESTART_UI,
    UNAVAILABLE,
}

enum class UsageAccessLaunchOutcome {
    OPENED_USAGE_ACCESS,
    FELL_BACK_TO_APP_SETTINGS,
    UNAVAILABLE,
}

class SystemActionBridge(private val context: Context) {

    fun hasKillBackgroundPermission(): Boolean {
        return try {
            context.checkSelfPermission(android.Manifest.permission.KILL_BACKGROUND_PROCESSES) ==
                PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun hasUsageStatsAccess(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            } else {
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun canResolveUsageAccessSettings(): Boolean = firstResolvable(usageAccessCandidates()) != null

    fun openUsageAccessSettings(activity: Activity?): Boolean =
        openUsageAccessSettingsWithFallback(activity) != UsageAccessLaunchOutcome.UNAVAILABLE

    fun openUsageAccessSettingsWithFallback(activity: Activity?): UsageAccessLaunchOutcome {
        val usageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        val hasPrimary = runCatching { usageIntent.resolveActivity(context.packageManager) != null }
            .getOrDefault(false)
        if (hasPrimary) {
            try {
                if (activity != null) {
                    activity.startActivity(usageIntent)
                } else {
                    usageIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(usageIntent)
                }
                return UsageAccessLaunchOutcome.OPENED_USAGE_ACCESS
            } catch (_: ActivityNotFoundException) {
                // Fall through to Application Settings when TV firmware hides Usage Access
            } catch (_: SecurityException) {
                // Fall through to Application Settings
            }
        }

        val appSettingsIntent = Intent(Settings.ACTION_APPLICATION_SETTINGS)
        val hasAppSettings = runCatching { appSettingsIntent.resolveActivity(context.packageManager) != null }
            .getOrDefault(false)
        if (hasAppSettings) {
            try {
                if (activity != null) {
                    activity.startActivity(appSettingsIntent)
                } else {
                    appSettingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(appSettingsIntent)
                }
                return UsageAccessLaunchOutcome.FELL_BACK_TO_APP_SETTINGS
            } catch (_: ActivityNotFoundException) {
                // Continue to generic settings fallback
            } catch (_: SecurityException) {
                // Continue
            }
        }

        return if (launchSafely(activity, Intent(Settings.ACTION_SETTINGS))) {
            UsageAccessLaunchOutcome.FELL_BACK_TO_APP_SETTINGS
        } else {
            UsageAccessLaunchOutcome.UNAVAILABLE
        }
    }

    fun canOfferAllCacheClear(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            if (!Environment.isExternalStorageManager()) return false
            val intent = Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
            intent.resolveActivity(context.packageManager) != null
        } catch (_: Throwable) {
            false
        }
    }

    fun buildAllCacheClearIntent(): Intent? {
        if (!canOfferAllCacheClear()) return null
        return Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
    }

    /**
     * Routes directly to Android TV's Internal Storage / Apps Settings (where Cached Data and
     * per-app storage controls live), avoiding StorageManager.ACTION_MANAGE_STORAGE which opens
     * an empty "Nothing to remove" media picker on Android TV.
     */
    fun canOfferStorageSettings(): Boolean = firstResolvable(storageSettingsCandidates()) != null

    fun buildStorageSettingsIntent(): Intent? = firstResolvable(storageSettingsCandidates())

    fun canResolveAppDetails(packageName: String): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            )
            intent.resolveActivity(context.packageManager) != null
        } catch (_: Throwable) {
            false
        }
    }

    fun openAppDetails(activity: Activity?, packageName: String): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        )
        return launchSafely(activity, intent)
    }

    fun canResolveAllAppsSettings(): Boolean = firstResolvable(allAppsSettingsCandidates()) != null

    fun openAllAppsSettings(activity: Activity?): Boolean =
        launchFirstResolvable(activity, allAppsSettingsCandidates())

    fun canResolveTvSettings(): Boolean = firstResolvable(tvSettingsCandidates()) != null

    fun openDeviceSettingsForRestartOrUpdate(activity: Activity?): Boolean =
        launchFirstResolvable(activity, tvRestartCandidates())

    fun isDeviceOwnerWithAdmin(): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.isDeviceOwnerApp(context.packageName) == true && findActiveAdminComponent(dpm) != null
        } catch (_: Throwable) {
            false
        }
    }

    fun executeConfirmedRestart(activity: Activity?): RestartExecutionOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                val admin = findActiveAdminComponent(dpm)
                if (dpm != null && dpm.isDeviceOwnerApp(context.packageName) && admin != null) {
                    dpm.reboot(admin)
                    return RestartExecutionOutcome.DIRECT_REBOOT_TRIGGERED
                }
            } catch (_: SecurityException) {
                // Fall through to official Android TV Restart / System settings shortcut
            } catch (_: Throwable) {
                // Fall through safely
            }
        }
        return if (launchFirstResolvable(activity, tvRestartCandidates())) {
            RestartExecutionOutcome.OPENED_SYSTEM_RESTART_UI
        } else {
            RestartExecutionOutcome.UNAVAILABLE
        }
    }

    suspend fun executeConfirmedRestartWithShell(
        activity: Activity?,
        privilegedShell: PrivilegedShellGateway?,
    ): RestartExecutionOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                val admin = findActiveAdminComponent(dpm)
                if (dpm != null && dpm.isDeviceOwnerApp(context.packageName) && admin != null) {
                    dpm.reboot(admin)
                    return RestartExecutionOutcome.DIRECT_REBOOT_TRIGGERED
                }
            } catch (_: Throwable) {
                // Continue to privileged shell or Settings shortcut
            }
        }
        if (privilegedShell != null && privilegedShell.status.value.hasPrivilegedShell) {
            val res = privilegedShell.rebootDevice()
            if (res.success) return RestartExecutionOutcome.DIRECT_REBOOT_TRIGGERED
        }
        return if (launchFirstResolvable(activity, tvRestartCandidates())) {
            RestartExecutionOutcome.OPENED_SYSTEM_RESTART_UI
        } else {
            RestartExecutionOutcome.UNAVAILABLE
        }
    }

    fun launchUninstallPrompt(activity: Activity?, packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
        return launchSafely(activity, intent)
    }

    fun openDeveloperOptions(activity: Activity?): Boolean =
        launchFirstResolvable(
            activity,
            listOf(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )

    fun openNetworkSettings(activity: Activity?): Boolean =
        launchFirstResolvable(
            activity,
            listOf(
                Intent(Settings.ACTION_WIFI_SETTINGS),
                Intent(Settings.ACTION_WIRELESS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )

    fun launchAppByPackage(activity: Activity?, packageName: String): Boolean {
        val pm = context.packageManager
        val leanback = runCatching { pm.getLeanbackLaunchIntentForPackage(packageName) }.getOrNull()
        val normal = runCatching { pm.getLaunchIntentForPackage(packageName) }.getOrNull()
        val intent = leanback ?: normal ?: return false
        return launchSafely(activity, intent)
    }

    fun openShizukuApp(activity: Activity?): Boolean {
        val launch = runCatching {
            context.packageManager.getLaunchIntentForPackage(ShizukuShellBridge.SHIZUKU_PACKAGE)
        }.getOrNull() ?: return false
        return launchSafely(activity, launch)
    }

    fun canResolvePlayStoreUpdates(): Boolean = firstResolvable(playStoreCandidates()) != null

    fun openPlayStoreUpdates(activity: Activity?): Boolean =
        launchFirstResolvable(activity, playStoreCandidates())

    private fun findActiveAdminComponent(dpm: DevicePolicyManager?): ComponentName? {
        if (dpm == null) return null
        return try {
            dpm.activeAdmins?.firstOrNull { it.packageName == context.packageName }
        } catch (_: Throwable) {
            null
        }
    }

    private fun usageAccessCandidates(): List<Intent> = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_SETTINGS),
        Intent(Settings.ACTION_SECURITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun storageSettingsCandidates(): List<Intent> = listOf(
        Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        Intent(Settings.ACTION_MEMORY_CARD_SETTINGS),
        Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun allAppsSettingsCandidates(): List<Intent> = listOf(
        Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun tvRestartCandidates(): List<Intent> = listOf(
        Intent("android.settings.SYSTEM_SETTINGS"),
        Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun tvSettingsCandidates(): List<Intent> = listOf(
        Intent(Settings.ACTION_SETTINGS),
        Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
    )

    private fun playStoreCandidates(): List<Intent> {
        val playLaunchIntent = try {
            context.packageManager.getLaunchIntentForPackage("com.android.vending")
        } catch (_: Throwable) {
            null
        }
        val myAppsIntent = Intent("com.google.android.finsky.VIEW_MY_DOWNLOADS").apply {
            setPackage("com.android.vending")
        }
        return listOfNotNull(playLaunchIntent, myAppsIntent)
    }

    private fun firstResolvable(intents: List<Intent>): Intent? {
        return try {
            intents.firstOrNull { it.resolveActivity(context.packageManager) != null }
        } catch (_: Throwable) {
            null
        }
    }

    private fun launchFirstResolvable(activity: Activity?, intents: List<Intent>): Boolean {
        for (intent in intents) {
            if (launchSafely(activity, intent)) return true
        }
        return false
    }

    private fun launchSafely(activity: Activity?, intent: Intent): Boolean {
        return try {
            if (intent.resolveActivity(context.packageManager) == null) {
                false
            } else if (activity != null) {
                activity.startActivity(intent)
                true
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
