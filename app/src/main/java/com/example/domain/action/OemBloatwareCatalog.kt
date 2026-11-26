package com.example.domain.action

import com.example.domain.model.BloatwareSafety

data class BloatwareCatalogEntry(
    val packageName: String,
    val brandTag: String,
    val safety: BloatwareSafety,
    val description: String,
)

/**
 * Bundled OEM Android TV & Google TV package safety database covering major TV brands
 * (Sony, Xiaomi, TCL, Hisense, Philips, Nvidia Shield, Chromecast / Google TV, Samsung, LG).
 */
object OemBloatwareCatalog {

    private val ENTRIES: List<BloatwareCatalogEntry> = listOf(
        // Generic Google TV / Android TV telemetry & promotional bloat
        BloatwareCatalogEntry(
            "com.google.android.tvrecommendations",
            "Google TV",
            BloatwareSafety.CAUTION,
            "Powers Android TV Discover / Sponsored Home row recommendations.",
        ),
        BloatwareCatalogEntry(
            "com.google.android.backdrop",
            "Google TV",
            BloatwareSafety.SAFE,
            "Ambient Mode screensaver artwork service; safe to disable if unused.",
        ),
        BloatwareCatalogEntry(
            "com.google.android.feedback",
            "Google TV",
            BloatwareSafety.SAFE,
            "Crash & usage feedback uploader; safe to disable for fewer background wakes.",
        ),
        BloatwareCatalogEntry(
            "com.google.android.marvin.talkback",
            "Google TV",
            BloatwareSafety.CAUTION,
            "Accessibility screen reader; keep enabled if you rely on voice feedback.",
        ),
        BloatwareCatalogEntry(
            "com.google.android.katniss",
            "Google TV",
            BloatwareSafety.CAUTION,
            "Google Assistant voice service; disables voice search on remote mic if turned off.",
        ),
        BloatwareCatalogEntry(
            "com.android.retaildemo",
            "Android TV",
            BloatwareSafety.SAFE,
            "In-store retail demo loop package; completely safe to disable.",
        ),

        // Sony Bravia
        BloatwareCatalogEntry(
            "com.sony.dtv.demos",
            "Sony",
            BloatwareSafety.SAFE,
            "Sony store demo video & retail attract loop; safe to disable.",
        ),
        BloatwareCatalogEntry(
            "com.sony.dtv.braviashop",
            "Sony",
            BloatwareSafety.SAFE,
            "Sony promotional storefront app; safe to disable.",
        ),
        BloatwareCatalogEntry(
            "com.sony.dtv.livingdecor",
            "Sony",
            BloatwareSafety.SAFE,
            "Sony Living Decor ambient wallpaper slideshow.",
        ),
        BloatwareCatalogEntry(
            "com.sony.dtv.smarthelp",
            "Sony",
            BloatwareSafety.SAFE,
            "Sony built-in Help & marketing tips companion.",
        ),
        BloatwareCatalogEntry(
            "com.sony.dtv.tvx",
            "Sony",
            BloatwareSafety.DO_NOT_TOUCH,
            "Core Sony Bravia TV tuner & HDMI input UI.",
        ),

        // Xiaomi / Mi TV / PatchWall
        BloatwareCatalogEntry(
            "com.mitv.tvhome",
            "Xiaomi",
            BloatwareSafety.CAUTION,
            "Xiaomi PatchWall alternative launcher; safe only if using standard Android TV Home.",
        ),
        BloatwareCatalogEntry(
            "com.xiaomi.mitv.upgrade",
            "Xiaomi",
            BloatwareSafety.CAUTION,
            "Xiaomi OEM OTA updater; disabling stops manufacturer firmware checks.",
        ),
        BloatwareCatalogEntry(
            "com.xiaomi.mibox.gamecenter",
            "Xiaomi",
            BloatwareSafety.SAFE,
            "Xiaomi preinstalled promotional game store.",
        ),
        BloatwareCatalogEntry(
            "com.xiaomi.mitv.shop",
            "Xiaomi",
            BloatwareSafety.SAFE,
            "Xiaomi shopping / promo storefront channel.",
        ),
        BloatwareCatalogEntry(
            "com.miui.tv.analytics",
            "Xiaomi",
            BloatwareSafety.SAFE,
            "Xiaomi usage analytics & ad telemetry background daemon.",
        ),

        // TCL
        BloatwareCatalogEntry(
            "com.tcl.tclplus",
            "TCL",
            BloatwareSafety.SAFE,
            "TCL Channel free ad-supported streaming aggregator.",
        ),
        BloatwareCatalogEntry(
            "com.tcl.version",
            "TCL",
            BloatwareSafety.SAFE,
            "TCL promotional showcase & manual viewer.",
        ),
        BloatwareCatalogEntry(
            "com.tcl.bi",
            "TCL",
            BloatwareSafety.SAFE,
            "TCL telemetry & diagnostics analytics service.",
        ),
        BloatwareCatalogEntry(
            "com.tcl.tvweishi",
            "TCL",
            BloatwareSafety.SAFE,
            "TCL Safety Guard / redundant background optimizer.",
        ),

        // Hisense
        BloatwareCatalogEntry(
            "com.hisense.vidaaassistant",
            "Hisense",
            BloatwareSafety.SAFE,
            "Hisense secondary voice/promo assistant service.",
        ),
        BloatwareCatalogEntry(
            "com.hisense.store.tv",
            "Hisense",
            BloatwareSafety.SAFE,
            "Hisense retail demo & showcase module.",
        ),
        BloatwareCatalogEntry(
            "com.hisense.analytics",
            "Hisense",
            BloatwareSafety.SAFE,
            "Hisense background usage telemetry reporter.",
        ),

        // Philips
        BloatwareCatalogEntry(
            "org.droidtv.nettv.market",
            "Philips",
            BloatwareSafety.SAFE,
            "Philips Smart TV legacy app gallery.",
        ),
        BloatwareCatalogEntry(
            "org.droidtv.ambilight",
            "Philips",
            BloatwareSafety.DO_NOT_TOUCH,
            "Philips Ambilight LED hardware controller.",
        ),
        BloatwareCatalogEntry(
            "org.droidtv.eum",
            "Philips",
            BloatwareSafety.SAFE,
            "Philips built-in electronic user manual.",
        ),

        // Nvidia Shield
        BloatwareCatalogEntry(
            "com.nvidia.tegrazone3",
            "Nvidia Shield",
            BloatwareSafety.SAFE,
            "NVIDIA Games hub & GeForce NOW promo row.",
        ),
        BloatwareCatalogEntry(
            "com.nvidia.shield.welcome",
            "Nvidia Shield",
            BloatwareSafety.SAFE,
            "NVIDIA Shield first-run onboarding tour.",
        ),
        BloatwareCatalogEntry(
            "com.nvidia.stats",
            "Nvidia Shield",
            BloatwareSafety.SAFE,
            "NVIDIA telemetry & feedback collector.",
        ),

        // Samsung / LG companion & carrier boxes
        BloatwareCatalogEntry(
            "com.samsung.android.tvplus",
            "Samsung",
            BloatwareSafety.SAFE,
            "Samsung TV Plus promo streaming app (when sideloaded/preloaded).",
        ),
        BloatwareCatalogEntry(
            "com.lge.app1",
            "LG",
            BloatwareSafety.SAFE,
            "LG companion promotional channel helper.",
        ),
    )

    private val BY_PACKAGE = ENTRIES.associateBy { it.packageName }

    fun lookup(packageName: String, isImmutableCore: Boolean): BloatwareCatalogEntry? {
        if (isImmutableCore) {
            return BloatwareCatalogEntry(
                packageName = packageName,
                brandTag = "Core OS",
                safety = BloatwareSafety.DO_NOT_TOUCH,
                description = "Essential Android TV subsystem required for launcher, remote, DRM, or Play Store.",
            )
        }
        BY_PACKAGE[packageName]?.let { return it }

        val lower = packageName.lowercase()
        return when {
            lower.contains("retaildemo") || lower.contains("demo") -> BloatwareCatalogEntry(
                packageName = packageName,
                brandTag = "OEM Demo",
                safety = BloatwareSafety.SAFE,
                description = "Preinstalled retail demonstration package.",
            )
            lower.contains("analytics") || lower.contains("telemetry") || lower.contains("logd") -> BloatwareCatalogEntry(
                packageName = packageName,
                brandTag = "Telemetry",
                safety = BloatwareSafety.SAFE,
                description = "Background OEM analytics/logging service.",
            )
            lower.startsWith("com.sony.") || lower.startsWith("com.tcl.") ||
                lower.startsWith("com.hisense.") || lower.startsWith("com.xiaomi.") ||
                lower.startsWith("com.nvidia.") || lower.startsWith("org.droidtv.") -> BloatwareCatalogEntry(
                packageName = packageName,
                brandTag = detectBrand(lower),
                safety = BloatwareSafety.CAUTION,
                description = "OEM-bundled package; review before disabling and restore anytime.",
            )
            else -> null
        }
    }

    private fun detectBrand(lowerPkg: String): String = when {
        lowerPkg.startsWith("com.sony.") -> "Sony"
        lowerPkg.startsWith("com.tcl.") -> "TCL"
        lowerPkg.startsWith("com.hisense.") -> "Hisense"
        lowerPkg.startsWith("com.xiaomi.") || lowerPkg.startsWith("com.miui.") -> "Xiaomi"
        lowerPkg.startsWith("com.nvidia.") -> "Nvidia Shield"
        lowerPkg.startsWith("org.droidtv.") -> "Philips"
        lowerPkg.startsWith("com.samsung.") -> "Samsung"
        lowerPkg.startsWith("com.lge.") -> "LG"
        else -> "Google TV"
    }
}
