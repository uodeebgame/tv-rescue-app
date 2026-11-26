# TV Rescue by Egyphs Entertainment
## Google AI Studio Build Handoff — Android TV System Maintenance

**Document status:** implementation source of truth for the next native build  
**Product:** TV Rescue by Egyphs Entertainment  
**Former working name:** RAM Cleaner  
**Package:** `com.egyphs.tvrescue`  
**Platform:** Android TV OS and Google TV devices  
**Target build:** Kotlin + Jetpack Compose for TV in Android Studio / Google AI Studio-assisted development  
**Languages:** English and Arabic, including RTL layout  
**Brand asset to upload with this document:** `/home/ubuntu/upload/icon-512.png`  

---

## 0. Instructions for Google AI Studio

Build a **native Android TV application**, not a web app and not a phone-first Android application. Use Kotlin, Jetpack Compose for TV, Material 3 TV-compatible components, a single-activity architecture, and a small local-only codebase.

The app must be functional on a real Android TV device or Android TV emulator. Do not create a fake dashboard that only displays hardcoded RAM numbers. Use fixture data only in an explicit Preview/Design mode. On a real device, every unavailable metric must render as `Not available on this TV` / `غير متاح على هذا التلفاز` rather than an invented value.

The primary user situation is: **the TV feels slow, one app is frozen, or the TV is not responding normally.** The app must present one obvious action called **RESCUE MY TV** / **إنقاذ التلفاز الآن**.

Build the application around a visible rescue routine:

1. Read supported device-health signals.
2. Clean TV Rescue’s own temporary files directly.
3. Offer a direct, system-mediated clear-cache action where the OS, permission state, and OEM support allow it.
4. Open Android app controls for a selected frozen app.
5. Show the user exactly where Android’s own Force stop / Clear cache confirmation appears.
6. Re-check what can be re-read.
7. Recommend or open the system restart/update surface when appropriate.
8. End with a result card that reports completed actions, skipped actions, and the next best action.

Do not make unsupported claims such as “kill all apps,” “double your RAM,” “guaranteed 2× speed,” or “one-tap reboot.” Do not add an AccessibilityService, VPN, overlay, root bridge, hidden API, Shizuku dependency, or device-owner provisioning flow to the normal consumer Play build.

Google AI Studio is an assisted generation environment, not proof that the app is TV-compatible. After generation, open the project in Android Studio, compile it with the Android TV SDK, run it on an Android TV emulator and real hardware, and validate every Settings/storage intent on the target OEMs.

---

## 1. Product definition

### 1.1 Product name and brand

Use **TV Rescue** as the product name in the UI, launcher, store listing, and spoken copy. Use **by Egyphs Entertainment** as the parent-brand lockup. The term **RAM Cleaner** may appear only as a temporary subtitle or search-discovery phrase during validation, for example:

> TV Rescue  
> RAM Cleaner & TV Performance Assistant

Do not let “RAM Cleaner” define the product architecture. The product is a system-maintenance assistant covering memory pressure, cache/storage pressure, frozen apps, updates, restarts, and safe recovery.

### 1.2 Brand promise

> **When your TV feels stuck, TV Rescue gives you the safest fast path back to normal.**

Arabic:

> **عندما يصبح التلفاز بطيئاً أو يتوقف، يمنحك TV Rescue أسرع طريق آمن للعودة إلى الأداء الطبيعي.**

### 1.3 Product personality

The product must feel capable, calm, premium, and transparent. It is not a cartoon broom, fake booster, aggressive optimizer, or red-alert antivirus. It should show that work happened, but it must distinguish between:

- **Completed automatically by TV Rescue.**
- **Started directly through an Android system screen.**
- **Waiting for the user to confirm in Android.**
- **Unavailable on the current TV.**

### 1.4 Primary personas

| Persona | Situation | Desired outcome |
|---|---|---|
| Everyday TV owner | Netflix/YouTube navigation is slow after many days of use. | Tap one action and know whether the TV needs a restart or storage cleanup. |
| Family problem solver | One streaming app freezes or crashes. | Choose the affected app and reach its Android controls quickly. |
| TV enthusiast | Wants measurable device information without root or risky permissions. | See memory/storage signals, run safe maintenance, and inspect details. |

---

## 2. Important capability truth: how other maintenance apps do it

Different apps appear to “close apps” or “clear cache” because they are operating in different capability tiers. TV Rescue must detect and label its tier instead of pretending every installation has system privileges.

### 2.1 Capability tiers

| Tier | How it works | Can it directly manage other apps? | TV Rescue decision |
|---|---|---|---|
| **Consumer Play app** | Ordinary app UID and public Android APIs. | Limited. It can inspect supported signals, clean its own cache, launch system settings, and invoke system storage consent flows when eligible. | Default product. |
| **System/OEM privileged app** | Signed with the firmware key, installed in `/system` or `/product`, and allowlisted for signature/privileged permissions. | Often yes, depending on OEM implementation. | Separate OEM partnership build only; never assume on Play. |
| **Device Owner / DPC** | Provisioned as a fully managed device or dedicated-device controller. | Has device-policy capabilities such as managed app control and, on supported API levels, clearing application user data or rebooting. | Separate enterprise/dedicated-TV build; provisioning is destructive/administrative and not a consumer feature. |
| **Root / ADB / Shizuku bridge** | User or technician grants shell/root-like access outside the ordinary app sandbox. | Can invoke privileged shell/service operations depending on access. | Not part of the Play consumer build. Detect only if a future sideload edition explicitly supports it. |
| **Accessibility automation** | An accessibility service clicks through Settings screens. | It can automate UI but does not gain a legitimate system API privilege. | Do not use. High privacy, reliability, and Play-policy risk. |
| **Legacy Android behavior** | Older Android versions historically allowed more process-management behavior. | `killBackgroundProcesses()` is not the same as user-confirmed Force stop and is restricted on Android 14+. | Never make the product depend on it. |

### 2.2 Why a cleaner may appear to close other apps

A maintenance app may be:

1. Calling `ActivityManager.killBackgroundProcesses()` on an older Android version. This is not a reliable Force stop and Android 14 limits it to the caller’s own app. Android also warns that killing cached apps unnecessarily can reduce performance because apps must restart instead of resuming.
2. Opening Android’s own App Info screen and relying on the user to press Force stop.
3. Invoking `StorageManager.ACTION_CLEAR_APP_CACHE`, which launches a system dialog and asks the user to approve clearing external cache directories. This is a legitimate direct **system-mediated** action, not silent deletion. It is documented from API 30 and requires `MANAGE_EXTERNAL_STORAGE`; Play eligibility for broad storage access must be reviewed before using it in a consumer listing.
4. Running as an OEM/system app with privileged permissions.
5. Running as a Device Owner/DPC in an enterprise or dedicated-device deployment.
6. Using root, ADB, or Shizuku, which is outside the normal Play sandbox.

The implementation must show a capability badge:

- `STANDARD TV MODE` / `الوضع القياسي`
- `SYSTEM STORAGE ACTION AVAILABLE` / `إجراء تخزين النظام متاح`
- `MANAGED DEVICE MODE` / `وضع الجهاز المُدار`
- `ADVANCED ACCESS NOT ENABLED` / `الوصول المتقدم غير مفعّل`

Never present a privileged-only result as if it happened in Standard TV Mode.

---

## 3. Direct actions the consumer app must implement

“Direct action” means TV Rescue performs a real action itself or launches the official Android system action immediately. It does not mean the app silently bypasses Android security.

### 3.1 Direct action matrix

| User intent | Default behavior | Result state |
|---|---|---|
| Check health | Read `ActivityManager.MemoryInfo`; read storage using safe APIs; record limitations. | Completed automatically. |
| Clean TV Rescue | Delete TV Rescue’s own cache/temp files and report bytes removed. | Completed automatically. |
| Clear app caches | If API, permission, and intent are available, launch `StorageManager.ACTION_CLEAR_APP_CACHE` with `startActivityForResult`; system asks user to confirm. Otherwise open storage management or explain the limitation. | Started through system / waiting for user / unavailable. |
| Fix a frozen app | Let user select a visible app candidate, then launch `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` with `package:<packageName>`. | System app-controls screen opened. |
| Force stop a selected app | Do not silently emulate Settings. The user presses Android’s own Force stop button. On return, TV Rescue records that the user visited the app-controls flow; do not claim success unless the result is verifiable. | User-confirmed system action. |
| Clear a selected app cache | Same app-details handoff. User presses Clear cache. Do not use Clear storage/data for a normal rescue flow. | User-confirmed system action. |
| Manage low storage | Launch `StorageManager.ACTION_MANAGE_STORAGE`, optionally with `EXTRA_REQUESTED_BYTES` when a real allocation need exists. | System storage management. |
| Restart | Launch a resolvable system settings surface or show exact steps. Do not call hidden reboot APIs. | Restart guidance. |
| Unresponsive TV | Show full power-cycle steps: unplug for one minute, reconnect, then press Power. | Emergency guidance. |
| App updates | Launch the Play Store update/manage surface when resolvable; otherwise show manual steps. | System update surface. |
| System updates | Launch device/system update settings when resolvable; otherwise show manual steps. | System update surface. |
| Factory reset | Never start it. Link to manufacturer support guidance only. | Out of scope. |

### 3.2 Own-cache cleanup Kotlin contract

Implement own-cache cleanup on an IO dispatcher. Report the before size, deleted size, and failures. Never traverse another package’s private directory.

```kotlin
class OwnCacheCleaner(private val context: Context) {
    suspend fun clear(): OwnCacheResult = withContext(Dispatchers.IO) {
        val beforeBytes = directorySize(context.cacheDir) +
            context.externalCacheDir?.let(::directorySize).orZero()

        var deletedBytes = 0L
        var failures = 0
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { root ->
            root.walkBottomUp().forEach { file ->
                if (file != root && file.exists()) {
                    val size = if (file.isFile) file.length() else 0L
                    if (file.delete()) deletedBytes += size else failures++
                }
            }
        }

        OwnCacheResult(
            beforeBytes = beforeBytes,
            deletedBytes = deletedBytes,
            failures = failures,
        )
    }
}
```

Display `0 B cleaned` as a valid result. Do not display `RAM freed` for this action because the action is storage cleanup.

### 3.3 System-mediated all-cache cleanup Kotlin contract

Use feature detection. `ACTION_CLEAR_APP_CACHE` was added in API 30. Android documents that it opens a confirmation dialog and does not clear caches automatically. It requires `MANAGE_EXTERNAL_STORAGE`, which may make it inappropriate for the ordinary Play build. The app must not crash or show a dead button if the permission or intent is unavailable.

```kotlin
class SystemStorageActions(private val activity: Activity) {
    fun canOfferAllCacheClear(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        if (!Environment.isExternalStorageManager()) return false
        val intent = Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
        return intent.resolveActivity(activity.packageManager) != null
    }

    fun launchAllCacheClear(): Boolean {
        if (!canOfferAllCacheClear()) return false
        val intent = Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
        activity.startActivityForResult(intent, REQUEST_CLEAR_APP_CACHE)
        return true
    }

    fun launchStorageManagement(): Boolean {
        val intent = Intent(StorageManager.ACTION_MANAGE_STORAGE)
        if (intent.resolveActivity(activity.packageManager) == null) return false
        activity.startActivityForResult(intent, REQUEST_MANAGE_STORAGE)
        return true
    }

    companion object {
        const val REQUEST_CLEAR_APP_CACHE = 7001
        const val REQUEST_MANAGE_STORAGE = 7002
    }
}
```

If `MANAGE_EXTERNAL_STORAGE` is used, isolate it behind a build/configuration flag and document the Play policy review. Do not automatically send a consumer user to a confusing “All files access” screen without first explaining why it is needed. The safe fallback is `ACTION_MANAGE_STORAGE` or the app’s own storage explanation.

### 3.4 App-details direct handoff Kotlin contract

```kotlin
fun openAppDetails(activity: Activity, packageName: String): Boolean {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$packageName")
    )
    if (intent.resolveActivity(activity.packageManager) == null) return false
    activity.startActivity(intent)
    return true
}
```

The pre-handoff screen must state:

> Android will open the selected app’s controls. If available, choose **Force stop** for a frozen app or **Clear cache** for storage cleanup. TV Rescue will not erase app data without a separate destructive confirmation.

Arabic:

> سيفتح Android إعدادات التطبيق المحدد. إذا كان الخيار متاحاً، اختر **فرض الإيقاف** للتطبيق المتجمد أو **مسح ذاكرة التخزين المؤقت** لتنظيف التخزين. لن يحذف TV Rescue بيانات التطبيق دون تأكيد منفصل وواضح.

### 3.5 Device-owner / enterprise extension

Keep this out of the consumer build, but document a separate `tvrescue-dpc` flavor for dedicated TVs owned by a business, hotel, school, or fleet operator. A Device Owner can use `DevicePolicyManager` APIs unavailable to an ordinary app, including managed app controls and, on supported versions, `clearApplicationUserData()` or reboot-related management actions.

This mode must:

- Require explicit device provisioning by the owner.
- Show `MANAGED DEVICE MODE` in the UI.
- Never be activated by a hidden trick or ordinary user consent screen.
- Have separate privacy, support, and Play distribution documentation.
- Never claim that a consumer Play installation has these capabilities.

---

## 4. User experience and information architecture

### 4.1 Main navigation

```text
TV Rescue
├── Home / Rescue dashboard
├── Rescue My TV
│   ├── Symptom selection
│   ├── Device health scan
│   ├── Own-cache cleanup
│   ├── System cache action, if eligible
│   ├── Frozen-app recovery
│   ├── Restart / power-cycle path
│   └── Result
├── Apps needing attention
├── Storage
├── History
└── Learn
```

The home screen must not use a phone-style bottom tab bar. Use a TV rail or large cards only if the focus order remains obvious. The first focus is always the primary rescue action.

### 4.2 Home screen — English

**Header:**

- `TV RESCUE`
- `by EGYPHS ENTERTAINMENT`
- `TV READY`

**Hero:**

- `IS YOUR TV FEELING SLOW?`
- `Run a safe rescue routine and see exactly what happened.`
- Primary button: `RESCUE MY TV`
- Helper: `Check → clean our temporary files → take the next safe action`

**Symptom cards:**

- `TV feels slow`
- `An app is frozen`
- `TV is not responding`

**Health panel:**

- `MEMORY`
- `STORAGE`
- `LAST RESCUE`
- `CAPABILITY MODE`

**Footer trust line:**

- `No account · Works offline · No background service`

### 4.3 Home screen — Arabic

Arabic strings must be real translations, not transliterated English. Use RTL layout direction for all cards, action rails, icons, and progress visuals. Preserve Latin brand names and package names where appropriate.

**Header:**

- `إنقاذ التلفاز`
- `من EGYPHS ENTERTAINMENT`
- `التلفاز جاهز`

**Hero:**

- `هل أصبح التلفاز بطيئاً؟`
- `شغّل روتين إنقاذ آمناً وشاهد ما تم إنجازه بالتحديد.`
- Primary button: `إنقاذ التلفاز الآن`
- Helper: `فحص ← تنظيف ملفاتنا المؤقتة ← تنفيذ الخطوة الآمنة التالية`

**Symptom cards:**

- `التلفاز بطيء`
- `تطبيق متجمد`
- `التلفاز لا يستجيب`

**Health panel:**

- `الذاكرة`
- `التخزين`
- `آخر عملية إنقاذ`
- `وضع الصلاحيات`

**Footer trust line:**

- `بدون حساب · يعمل دون اتصال · بدون خدمة تعمل في الخلفية`

### 4.4 Rescue routine states

Use a five-step visual timeline:

1. `CHECKING DEVICE HEALTH` / `فحص حالة الجهاز`
2. `CLEANING TV RESCUE TEMPORARY FILES` / `تنظيف الملفات المؤقتة لـ TV Rescue`
3. `CHECKING STORAGE ACTIONS` / `فحص إجراءات التخزين`
4. `OPENING APP RECOVERY` / `فتح استعادة التطبيق`
5. `CHOOSING THE NEXT SAFE STEP` / `اختيار الخطوة الآمنة التالية`

Each step has one of these statuses:

- `RUNNING` / `جارٍ التنفيذ`
- `DONE` / `تم`
- `WAITING FOR YOU` / `بانتظارك`
- `NOT AVAILABLE ON THIS TV` / `غير متاح على هذا التلفاز`
- `SKIPPED` / `تم التخطي`

### 4.5 Result cards

**Recovered:**

- English: `YOUR TV IS READY`
- Arabic: `التلفاز جاهز الآن`
- Show completed actions and exact measurements.

**System action available:**

- English: `ANDROID CAN CLEAR APP CACHES`
- Arabic: `يمكن لـ Android مسح ذاكرة التخزين المؤقت للتطبيقات`
- CTA: `OPEN SYSTEM CLEANUP` / `فتح تنظيف النظام`

**Frozen app:**

- English: `ONE APP MAY NEED ATTENTION`
- Arabic: `قد يحتاج أحد التطبيقات إلى تدخل`
- CTA: `OPEN APP CONTROLS` / `فتح إعدادات التطبيق`

**Restart recommended:**

- English: `A RESTART IS THE NEXT BEST STEP`
- Arabic: `إعادة التشغيل هي الخطوة الأفضل الآن`
- CTA: `SHOW RESTART STEPS` / `عرض خطوات إعادة التشغيل`

**Power cycle:**

- English: `USE A FULL POWER CYCLE`
- Arabic: `نفّذ دورة تشغيل كاملة`
- Body: `Unplug the TV or streaming device for one minute, reconnect it, then press Power.`
- Arabic body: `افصل التلفاز أو جهاز البث من الكهرباء لمدة دقيقة، ثم أعد توصيله واضغط زر التشغيل.`

---

## 5. Visual design and brand system

### 5.1 Brand asset handling

Use the supplied Egyphs Entertainment logo as the parent brand asset. In Google AI Studio, ask the user to upload the provided image as `egyphs_entertainment_logo.png` and create:

- `tv_rescue_launcher_icon.png`: clean square product icon, no baked-in rounded corners.
- `tv_rescue_banner_320x180.png`: readable TV banner with `TV RESCUE` and the Egyphs mark.
- `tv_rescue_monochrome.png`: one-color mark.

Do not distort the supplied logo. Keep the parent mark legible and use a separate compact TV/shield product symbol for the product icon.

### 5.2 Color tokens

```text
ink                 #0D1014
panel               #151A20
panelRaised         #1B222A
panelSoft           #202933
line                #2B3540
text                #F3F5F7
muted               #9AA5B1
brass               #C9A45C
brassHighlight      #E7D4A7
healthyMint         #84D8B0
attentionAmber      #F2C66D
recoveryCoral       #F08D82
supportBlue         #8AB4F8
```

Use brass for brand, focus, and confirmed action. Use mint for stable/complete. Use amber for attention. Use coral for urgent next steps. Never use a frightening red error state for ordinary memory pressure.

### 5.3 TV layout rules

- Landscape only for the TV activity.
- 5–6% outer safe margin on 1080p; validate overscan.
- 8 px spacing grid.
- Minimum focus target 64×64 px.
- Primary action height 88–104 px.
- Display values 52–68 px equivalent.
- Action labels 20–24 px.
- Helper text 16–18 px.
- Visible 3–5 px brass focus outline plus soft glow.
- No action triggered by focus alone.
- Back returns from child screens to Home; Back from Home exits to Android TV Home.
- Never require touch, a menu key, typing, or a smartphone companion to complete rescue.

### 5.4 ZOZ / 2026 design direction

Use **calm tactile instrumentation** rather than decorative 3D. The premium feel comes from exaggerated hierarchy, bold typography, brass focus glow, soft raised panels, precise motion, and clear state transitions. Use motion only to communicate progress:

- 180–240 ms screen transitions.
- 120 ms focus response.
- 240 ms progress/check completion.
- No infinite spinner, particle burst, or rotating broom.
- No glassmorphism that reduces text contrast.

---

## 6. Technical architecture

### 6.1 Project structure

```text
app/
  tv/                         TvActivity, manifest, launcher
  navigation/                 TVNavGraph, back behavior
  feature/home/               HomeScreen, symptom cards
  feature/rescue/             RescueScreen, RescueViewModel
  feature/apps/               AppCandidateScreen, app-details handoff
  feature/storage/            StorageScreen and system storage actions
  feature/restart/            Restart and power-cycle guidance
  feature/history/            Local history
  design/                     BrandTheme, focus components, RTL helpers
  domain/model/               DeviceSnapshot, RescuePlan, RescueResult
  domain/action/              MaintenanceAction, ActionCapability
  data/system/                ActivityManager, StorageManager, PackageManager
  data/local/                 DataStore preferences and history
  test/                       Unit, instrumented, fake-device tests
```

### 6.2 State model

```kotlin
enum class UserSymptom {
    SLOW_TV,
    FROZEN_APP,
    UNRESPONSIVE_TV,
}

enum class CapabilityMode {
    STANDARD_TV,
    SYSTEM_STORAGE_AVAILABLE,
    MANAGED_DEVICE,
}

enum class ActionState {
    RUNNING,
    DONE,
    WAITING_FOR_USER,
    NOT_AVAILABLE,
    SKIPPED,
    FAILED_SAFE,
}

data class RescueUiState(
    val locale: AppLocale,
    val symptom: UserSymptom = UserSymptom.SLOW_TV,
    val capabilityMode: CapabilityMode = CapabilityMode.STANDARD_TV,
    val memoryAvailableBytes: Long? = null,
    val memoryTotalBytes: Long? = null,
    val storageAvailableBytes: Long? = null,
    val storageTotalBytes: Long? = null,
    val ownCacheBytesBefore: Long? = null,
    val ownCacheBytesDeleted: Long? = null,
    val candidateApps: List<AppCandidate> = emptyList(),
    val steps: List<RescueStepState> = emptyList(),
    val result: RescueResult? = null,
)
```

### 6.3 Health collection

Use `ActivityManager.MemoryInfo` for available/total memory and low-memory status where available. Use a documented storage API such as `StorageStatsManager` or `StatFs` for the device storage snapshot. Use `PackageManager` only for resolvable app metadata and settings intents. Do not label a process as “the cause” unless the OS actually exposes reliable evidence.

Catch `SecurityException`, `UnsupportedOperationException`, missing package labels, missing activities, and OEM-specific intent failures. Convert every failure into a visible limitation object.

### 6.4 No server required

The rescue flow must work offline. Do not require authentication, a cloud database, a remote API, analytics SDK, or network permission for the MVP. Store only local run history and user preferences. The optional Premium phase can be designed later.

### 6.5 Manifest requirements

The native TV manifest must include:

```xml
<uses-feature
    android:name="android.software.leanback"
    android:required="true" />

<uses-feature
    android:name="android.hardware.touchscreen"
    android:required="false" />

<application
    android:theme="@style/Theme.TvRescue"
    android:icon="@mipmap/ic_launcher"
    android:banner="@drawable/tv_rescue_banner"
    android:label="TV Rescue">

    <activity
        android:name=".tv.TvActivity"
        android:screenOrientation="landscape"
        android:exported="true">
        <intent-filter>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
        </intent-filter>
    </activity>
</application>
```

Target a TV-compatible minimum SDK of 31 or lower, deliver an Android App Bundle, support 32-bit and 64-bit architectures, and test 16 KB page-size compatibility for the production release.

---

## 7. Arabic/English localization implementation

Use Android resources, not hardcoded UI strings:

```text
res/values/strings.xml       English source strings
res/values-ar/strings.xml    Arabic translations
res/values/colors.xml        Brand colors
res/values/themes.xml        TV theme
```

Persist the chosen language locally, but default to the device locale. Provide a visible language switch under Settings/Preferences. Use `LayoutDirection.Rtl` for Arabic and verify:

- Hero/action alignment mirrors correctly.
- Back/forward icons mirror where semantically directional.
- Progress indicators remain understandable.
- Numbers and storage units remain readable.
- Brand names and package names remain in their intended Latin form.
- D-pad focus order is logical in both directions.

Required key strings:

```xml
<string name="app_name">TV Rescue</string>
<string name="rescue_my_tv">Rescue My TV</string>
<string name="symptom_slow_tv">TV feels slow</string>
<string name="symptom_frozen_app">An app is frozen</string>
<string name="symptom_unresponsive_tv">TV is not responding</string>
<string name="clean_own_cache">Clean TV Rescue temporary files</string>
<string name="open_system_cleanup">Open system cleanup</string>
<string name="open_app_controls">Open app controls</string>
<string name="show_restart_steps">Show restart steps</string>
<string name="not_available_on_tv">Not available on this TV</string>
<string name="waiting_for_user">Waiting for you</string>
<string name="done">Done</string>
```

Arabic:

```xml
<string name="app_name">TV Rescue</string>
<string name="rescue_my_tv">إنقاذ التلفاز الآن</string>
<string name="symptom_slow_tv">التلفاز بطيء</string>
<string name="symptom_frozen_app">تطبيق متجمد</string>
<string name="symptom_unresponsive_tv">التلفاز لا يستجيب</string>
<string name="clean_own_cache">تنظيف الملفات المؤقتة لـ TV Rescue</string>
<string name="open_system_cleanup">فتح تنظيف النظام</string>
<string name="open_app_controls">فتح إعدادات التطبيق</string>
<string name="show_restart_steps">عرض خطوات إعادة التشغيل</string>
<string name="not_available_on_tv">غير متاح على هذا التلفاز</string>
<string name="waiting_for_user">بانتظارك</string>
<string name="done">تم</string>
```

---

## 8. Quality, UX, and security requirements

### 8.1 UX audit gates

- The primary action is visible without scrolling.
- The first focus is `RESCUE MY TV`.
- Every action has a label, icon, helper text, and visible focus state.
- No dead ends after a missing intent or unsupported metric.
- Every action reports feedback within one second or shows a cancellable progress state.
- The result screen tells the truth about automatic work versus system/user work.
- Arabic RTL has been tested on every screen.
- Error messages explain what to do next in plain language.

### 8.2 Performance gates

- First actionable dashboard under 1.5 seconds on a representative low-RAM TV.
- No foreground/background service for the core flow.
- No polling loop.
- No auto-run on boot.
- No large remote images or network dependency.
- Rescue actions run off the main thread.
- App memory use is profiled so the cleaner does not create its own pressure.

### 8.3 Security and policy gates

- No AccessibilityService in the consumer build.
- No root, ADB, Shizuku, hidden API, or shell command execution in the Play build.
- No `QUERY_ALL_PACKAGES` unless a policy-justified use case is documented and approved.
- No broad storage access request without a valid, documented Play use case.
- No automated clicks inside other apps.
- No app-data deletion in the normal rescue path.
- No factory reset.
- No deceptive “RAM freed” metric when the action only cleaned disk cache.
- Respect `FLAG_SECURE` and never capture other apps’ screens.

---

## 9. Test plan

### 9.1 Device matrix

Test at minimum on:

- Google TV / Android TV emulator.
- One low-RAM Android TV box.
- One current Google TV device.
- One OEM device with missing or changed settings intents.
- English locale.
- Arabic locale with RTL.
- Offline mode.
- Storage nearly full.
- Low-memory signal true and false.
- `ACTION_CLEAR_APP_CACHE` unavailable.
- `ACTION_CLEAR_APP_CACHE` available but permission absent.
- App-details intent unavailable.

### 9.2 Critical scenarios

1. Slow TV → Rescue My TV → own cache cleanup → healthy result.
2. Slow TV → system cache action available → Android confirmation → return result.
3. Frozen app → select app → open App Info → user presses Force stop → return to TV Rescue.
4. Frozen app → select app → Clear cache → return to TV Rescue.
5. Unresponsive TV → show power-cycle guidance without claiming execution.
6. Missing metric → display unavailable state, never zero.
7. Arabic locale → all focus order, copy, icon direction, and result states correct.
8. Back at every step → no accidental destructive action.
9. Repeated run → no duplicated history or broken state.
10. App process recreated → local state restores safely.

### 9.3 Success metrics

- Rescue routine completion rate.
- Own-cache cleanup completion rate.
- System cleanup launch and confirmation rate.
- App-details handoff completion rate.
- Restart-guidance completion intent.
- Crash-free sessions and ANR rate.
- Repeat use within 7 and 30 days.
- User review sentiment about “did something real happen?”
- Uninstall rate after first rescue.

---

## 10. Google AI Studio execution sequence

Ask Google AI Studio to work in this order:

1. Generate the Kotlin/Compose for TV project skeleton and manifest.
2. Add the brand theme, upload-aware logo assets, TV banner placeholders, focusable button primitives, and English/Arabic resources.
3. Build Home, Symptom Selection, Rescue Routine, Result, App Recovery, Storage, Restart Guidance, History, and Learn screens.
4. Implement fake adapters and Preview fixtures first so the UI can be reviewed without a TV.
5. Implement real `ActivityManager`, storage, `PackageManager`, Settings intents, own-cache cleanup, and system-storage action adapters.
6. Add capability detection and visible capability-mode badges.
7. Add unit tests for action policy and intent availability.
8. Add instrumented tests for D-pad navigation, Back behavior, RTL, and result accuracy.
9. Remove fixture values from release builds.
10. Produce an Android App Bundle for internal Play testing.

### Exact build prompt

> Build the Android TV native app described in this document as **TV Rescue by Egyphs Entertainment**, package `com.egyphs.tvrescue`. Use Kotlin and Jetpack Compose for TV. The app must be landscape, D-pad-first, offline-first, Arabic/English, RTL-aware, and brandable with the supplied Egyphs logo asset. Implement the visible `Rescue My TV` flow with real device adapters, own-cache cleanup, `ActivityManager.MemoryInfo`, safe storage metrics, `StorageManager.ACTION_CLEAR_APP_CACHE` feature detection, `StorageManager.ACTION_MANAGE_STORAGE` fallback, `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for frozen-app recovery, and explicit restart/power-cycle guidance. Keep automatic actions, system-mediated actions, user-confirmed actions, unavailable actions, and managed-device-only actions visibly distinct. Do not fake metrics, use accessibility automation, use root/ADB/Shizuku, or claim to force-stop all apps on a normal Play installation. Generate the project in small compile-safe steps, run tests after each step, and preserve the acceptance criteria and copy in this handoff.

---

## 11. Research references

1. [Android ActivityManager reference](https://developer.android.com/reference/android/app/ActivityManager) — memory information, process visibility, and process-kill behavior.
2. [Android 14 behavior changes](https://developer.android.com/about/versions/14/behavior-changes-all) — third-party apps can kill only their own background processes and should not try to influence other apps unnecessarily.
3. [StorageManager ACTION_CLEAR_APP_CACHE](https://developer.android.com/reference/android/os/storage/StorageManager#ACTION_CLEAR_APP_CACHE) — system-mediated cache clearing with user confirmation; API 30+ and permission requirements.
4. [Android storage management guidance](https://developer.android.com/about/versions/11/privacy/storage) — `ACTION_MANAGE_STORAGE` and `ACTION_CLEAR_APP_CACHE` use cases.
5. [Android app-specific storage](https://developer.android.com/training/data-storage/app-specific) — own cache directories and user-approved all-cache cleanup.
6. [Settings ACTION_APPLICATION_DETAILS_SETTINGS](https://developer.android.com/reference/android/provider/Settings#ACTION_APPLICATION_DETAILS_SETTINGS) — supported app-details handoff using a `package:` URI.
7. [DevicePolicyManager](https://developer.android.com/reference/android/app/admin/DevicePolicyManager) — device-owner/profile-owner application-management capabilities.
8. [Dedicated-device lock task mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode) — managed/dedicated device context.
9. [Android TV app quality](https://developer.android.com/docs/quality-guidelines/tv-app-quality) — Leanback launcher, D-pad, landscape, touchscreen, TV assets, App Bundle, 32/64-bit, and 16 KB page-size requirements.
10. [Android TV project creation](https://developer.android.com/training/tv/get-started/create) — TV activity, launcher, banner, and device support setup.
11. [Google TV: fix a slow or laggy device](https://support.google.com/googletv/answer/12364830?hl=en-GB) — restart, force-stop recently opened apps, app updates, and system updates.
12. [Google TV: fix an unresponsive device](https://support.google.com/googletv/answer/12360626?hl=en-GB) — one-minute power-cycle guidance and manufacturer support.
13. [Google Play Device and Network Abuse policy](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en) — restrictions on unauthorized interference with devices and other apps.

---

## Final product rule

**TV Rescue must always do the strongest real action available in the current capability tier, but it must never hide the tier.**

For a normal Play installation, the strongest useful flow is:

> **Read health → clean TV Rescue’s own cache → invoke system cache cleanup when eligible → open App Info for a frozen app → guide Force stop/Clear cache → guide restart or power-cycle → report the result.**

That is direct, useful, technically honest, and extensible to OEM or managed-device editions later.
