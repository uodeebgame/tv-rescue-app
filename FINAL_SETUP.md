# Final Setup: Google Play Console + AdMob + Firebase

## 1. Google Play Console

### Create the App
1. Go to [Play Console](https://play.google.com/console)
2. **Create app** → App name: "TV Rescue"
3. Package name: `com.egyphs.tvrescue.ynvecd` (must match `applicationId` in `app/build.gradle.kts`)
4. Default language: English (United States)
5. App type: App, Free
6. TV app: Select "Yes — this is an Android TV app"

### Store Listings (EN + AR)
Upload the listing files already created:
- `android/app/src/main/play/listings/en-US/title.txt` → "TV Rescue"
- `android/app/src/main/play/listings/en-US/short-description.txt`
- `android/app/src/main/play/listings/en-US/full-description.txt`
- `android/app/src/main/play/listings/ar/title.txt` → "TV Rescue"
- `android/app/src/main/play/listings/ar/short-description.txt`
- `android/app/src/main/play/listings/ar/full-description.txt`

### Assets (generated + real ✅ — upload via Play Console UI)
- `android/app/src/main/play/images/icon/ic_launcher.png` → 512×512 PNG app icon (generated from brand logo)
- `android/app/src/main/play/images/featureGraphic/feature_graphic.png` → 1024×500 PNG (generated)
- `android/app/src/main/play/images/tvScreenshots/` → 5× TV screenshots 2400×1080 (**real** — captured from emulator):
  - `tv_screenshot_01.png` — Home screen
  - `tv_screenshot_02.png` — Egypt/egyphs splash screen
  - `tv_screenshot_03.png` — App logo splash screen
  - `tv_screenshot_04.png` — Rescue scan orbit screen
  - `tv_screenshot_05.png` — Active app screen
- `android/app/src/main/play/images/phoneScreenshots/` → 2× phone screenshots 1080×2400 (generated placeholders — replace with real device screenshots)

### Release
1. **Internal Testing** → Create release → Upload `app-release.aab`
2. Add testers → Approve → Publish to internal track
3. After first manual upload, CI/CD `publishRelease` will work

## 2. AdMob

### Create AdMob Account & App
1. Go to [AdMob](https://apps.admob.com)
2. **Add app** → Select "TV Rescue" from Play Console (or add manually)
3. App ID format: `ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY`

### Create Ad Units
| Ad Unit | Format | Purpose |
|---------|--------|---------|
| `ca-app-pub-4489770480754566/5860767427` | Rewarded | "Watch Short Ad (+1 Scan)" bonus |
| `ca-app-pub-4489770480754566/5421462922` | Interstitial | Post-workflow (90s cooldown, skip session 1) |
| `ca-app-pub-XXXX/XXXX` | App Open | Cold launch (suppressed per UX policy) |

### Link AdMob to Play Console
1. AdMob → **Apps** → Select app → **Link to Play Console**
2. Select your "TV Rescue" app
3. This enables `app-ads.txt` verification

### app-ads.txt
Already hosted at `https://egyphs-entertainment.web.app/app-ads.txt`:
```
google.com, pub-4489770480754566, DIRECT, f08c47fec0942fa0
```
This links your publisher ID `pub-4489770480754566` to the website domain.

## 3. Firebase

### Project Setup
1. Go to [Firebase Console](https://console.firebase.google.com)
2. **Add project** → Name: "egyphs-entitlement" (matching `.firebaserc`)
3. Enable **Google Analytics** (optional)
4. Register Android app: package `com.egyphs.tvrescue.ynvecd`
5. Download `google-services.json` → place in `app/`

### Firebase Hosting (Domain A — Studio Web Hub)
The website `egyphs-entertainment.web.app` is already deployed with:
- `/app-ads.txt` (AdMob domain verification)
- `/catalog.json` (CORS-enabled game catalog)
- `/privacy.html` and `/delete-data.html`

### Firebase AI / Gemini
- `.env.example` has `GEMINI_API_KEY` placeholder
- Get API key from [Google AI Studio](https://aistudio.google.com/app/apikey)
- Add to `.env` for local AI scan features

## 4. GitHub Secrets for CI/CD

Add these in GitHub repo Settings → Secrets:

| Secret | Value |
|--------|-------|
| `KEYSTORE_BASE64` | Base64 of `upload-keystore.jks` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | `upload` |
| `KEY_PASSWORD` | Key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Full JSON from Google Cloud service account |

## 5. Local Environment (Reduce Manual Interference)

Create `e:\GAMES-2026\egyphs-studio\tv-rescue-app\.env`:

```
ADMOB_APP_ID=ca-app-pub-TEST_APP_ID~TEST
PROD_ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
GEMINI_API_KEY=your_gemini_api_key
```

Run locally:
```powershell
# Debug build + install on emulator
./gradlew assembleDebug --no-daemon
adb install app/build/outputs/apk/debug/app-debug.apk

# Release AAB build
./gradlew bundleRelease --no-daemon
```

## 6. Order of Operations

1. [ ] Generate `upload-keystore.jks` (run `KEYSTORE_SETUP.md` steps)
2. [ ] Create Play Console app with package `com.egyphs.tvrescue.ynvecd`
3. [ ] Upload listing files (EN + AR)
4. [ ] Create AdMob app + ad units, get production IDs
5. [ ] Create Firebase project + register Android app
6. [ ] Add GitHub secrets for CI/CD
7. [ ] Manual first AAB upload to Play Console Internal Testing
8. [ ] Push tag `v1.0.0` to trigger CI/CD release
9. [ ] Manual test on emulator per `EMULATOR_TEST_GUIDE.md`
10. [ ] Promote to Production track
