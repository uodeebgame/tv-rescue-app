package com.example.domain.action

import com.egyphs.tvrescue.R

data class ProtectionDecision(
    val isProtected: Boolean,
    val reasonRes: Int? = null,
    val isImmutableCore: Boolean = false,
)

/**
 * Prevents Smart Memory Management and Bloatware disable actions from ever touching
 * essential Android TV subsystems (launcher, active IMEs, TV input framework, Play Services,
 * Widevine DRM, Bluetooth/remote controls, or TV Rescue itself), plus user-pinned apps.
 */
object ProtectedAppsPolicy {

    private val CORE_PLAY_PACKAGES = setOf(
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.google.android.partnersetup",
    )

    private val CORE_TV_SYSTEM_PACKAGES = setOf(
        "com.android.systemui",
        "com.android.tv",
        "com.android.tv.settings",
        "com.android.settings",
        "com.google.android.tv",
        "com.android.providers.tv",
        "com.android.bluetooth",
        "com.android.bluetoothmidiservice",
        "com.android.providers.media",
        "com.android.providers.downloads",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
    )

    private val DRM_PREFIXES = listOf(
        "com.android.drm",
        "com.widevine",
        "com.google.android.drm",
    )

    private val TV_INPUT_PREFIXES = listOf(
        "com.android.tv.tuner",
        "com.google.android.tv.tif",
        "com.android.tv.input",
    )

    private val ACTIVE_MEDIA_PLAYBACK_HINTS = setOf(
        "android.media.session",
    )

    fun evaluate(
        packageName: String,
        selfPackageName: String,
        defaultLauncherPackage: String?,
        enabledImePackages: Set<String> = emptySet(),
        userProtectedPackages: Set<String> = emptySet(),
        activeMediaPackages: Set<String> = emptySet(),
    ): ProtectionDecision {
        return when {
            packageName == selfPackageName -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_self,
                isImmutableCore = true,
            )
            !defaultLauncherPackage.isNullOrBlank() && packageName == defaultLauncherPackage -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_launcher,
                isImmutableCore = true,
            )
            packageName in enabledImePackages -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_ime,
                isImmutableCore = true,
            )
            packageName in CORE_PLAY_PACKAGES -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_play_services,
                isImmutableCore = true,
            )
            packageName in CORE_TV_SYSTEM_PACKAGES ||
                TV_INPUT_PREFIXES.any { packageName.startsWith(it) } -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_tv_core,
                isImmutableCore = true,
            )
            DRM_PREFIXES.any { packageName.startsWith(it) } -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_drm,
                isImmutableCore = true,
            )
            packageName in activeMediaPackages -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_active_media,
                isImmutableCore = false,
            )
            packageName in userProtectedPackages -> ProtectionDecision(
                isProtected = true,
                reasonRes = R.string.protected_reason_user_pinned,
                isImmutableCore = false,
            )
            else -> ProtectionDecision(isProtected = false)
        }
    }
}
