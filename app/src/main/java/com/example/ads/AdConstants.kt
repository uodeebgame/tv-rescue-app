package com.example.ads

/**
 * Centralized AdMob configuration for TV Rescue.
 *
 * Keep [IS_PRODUCTION] set to `false` during development and QA so all placements
 * use official Google AdMob test ad units. Flip to `true` only after replacing
 * the PROD_* constants with verified AdMob production IDs.
 */
object AdConstants {
    const val IS_PRODUCTION: Boolean = false

    // Official Google AdMob Test IDs
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    // Production AdMob ID placeholders (replace before setting IS_PRODUCTION = true)
    const val PROD_APP_ID = "ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY"
    const val PROD_INTERSTITIAL_ID = "ca-app-pub-XXXXXXXXXXXXXXXX/2222222222"
    const val PROD_REWARDED_ID = "ca-app-pub-XXXXXXXXXXXXXXXX/3333333333"

    val appId: String
        get() = if (IS_PRODUCTION) PROD_APP_ID else TEST_APP_ID

    val interstitialAdUnitId: String
        get() = if (IS_PRODUCTION) PROD_INTERSTITIAL_ID else TEST_INTERSTITIAL_ID

    val rewardedAdUnitId: String
        get() = if (IS_PRODUCTION) PROD_REWARDED_ID else TEST_REWARDED_ID

    const val INTERSTITIAL_COOLDOWN_MS: Long = 90_000L
    const val MIN_DIAGNOSES_BEFORE_INTERSTITIAL: Int = 1
    const val DAILY_FREE_AI_SCANS: Int = 1
    const val REWARDED_SCAN_BONUS: Int = 1
}
