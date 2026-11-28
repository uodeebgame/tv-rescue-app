# Android TV Emulator Setup & Manual Test Guide

## Prerequisites

- Android Studio installed (latest stable)
- Android SDK with Android TV system image (API 34+)
- TV Rescue app built as debug APK: `./gradlew assembleDebug --no-daemon`

## Step 1: Create Android TV Emulator

1. Open Android Studio → **Device Manager** → **Create device**
2. Select a **TV** category device (e.g., "Android TV 1080p")
3. Select system image: **Android 14.0 (API 34)** or higher with **Google Play**
4. Finish creation

## Step 2: Launch Emulator

```powershell
# From Android Studio Device Manager, click the Play button
# Or via command line:
emulator -avd <your_avd_name>
```

## Step 3: Install Debug APK

```powershell
# Install debug build
adb install app/build/outputs/apk/debug/app-debug.apk

# Verify install
adb shell pm list packages | findstr com.egyphs.tvrescue
```

## Step 4: Manual Test Checklist

### A. Launch & Splash
- [ ] App launches from TV launcher (Leanback launcher icon visible)
- [ ] Cold splash shows with Egyphs branding
- [ ] Splash auto-advances to home screen

### B. Home Screen
- [ ] All category cards visible (Rescue, Apps, Storage, Network, etc.)
- [ ] Language toggle works (EN ↔ AR)
- [ ] RTL layout applies correctly in Arabic
- [ ] No hardcoded colors outside theme tokens
- [ ] All touch targets ≥ 48.dp

### C. Rescue Flow
- [ ] Start Rescue → Orbital stage shows progress arc
- [ ] 6 orbit nodes animate correctly
- [ ] Back button from Rescue → returns to Home (predictive back)
- [ ] Footer action buttons work (48.dp min height)
- [ ] "Watch Short Ad (+1 Scan)" triggered only after session 1
- [ ] Interstitial only post-workflow with 90s cooldown

### D. Settings
- [ ] Locale selection (EN/AR) persists
- [ ] Reduce Motion toggle works
- [ ] Large Text Mode toggle works
- [ ] Sound Muted toggle works
- [ ] Ad-Free user toggle suppresses all ads
- [ ] UMP privacy options form accessible
- [ ] Usage Access settings link opens system settings

### E. Deep Scan
- [ ] Deep scan runs and completes
- [ ] Rewarded ad for bonus scans works
- [ ] Repair report saved locally

### F. AdMob Compliance
- [ ] App Open never shows on cold launch (suppressed)
- [ ] No persistent banners on TV/D-pad screens
- [ ] UMP consent initialized before any ad request
- [ ] Test ad IDs used in debug (`IS_PRODUCTION = false`)

## Step 5: Release Build

```powershell
# Build release AAB (requires signing config)
./gradlew bundleRelease --no-daemon

# Output: app/build/outputs/bundle/release/app-release.aab
```

## Troubleshooting

| Issue | Fix |
|-------|-----|
| `ADMOB_APP_ID` not set | Add to `.env` or environment variable |
| Keystore not found | Generate `upload-keystore.jks` per KEYSTORE_SETUP.md |
| Emulator no Google Play | Use system image with Google Play (not vanilla) |
| UMP consent not showing | Check internet connectivity; test IDs work without consent in debug |
