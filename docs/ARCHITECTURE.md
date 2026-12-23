# FocusBro Architecture, Build & Release Guide

FocusBro (`com.focusbro.myapp`) is an offline-first Android focus timer built with Kotlin and Jetpack Compose. It lets users configure focus sessions, keep essential apps accessible in reusable bags, schedule recurring focus routines, optionally silence interruptions (DND), and optionally enforce app focus via Android's `AccessibilityService` API without collecting or transmitting any user data.

---

## 1. High-Level Architecture

```mermaid
flowchart TD
    UI["Compose UI (MainActivity, SetupScreen, SessionScreen, PickerScreen, RoutinesBlockItView)"]
    VM["BreakViewModel (StateFlow owner)"]
    Repo["BreakRepository (Single Source of Truth, Context.MODE_PRIVATE SharedPreferences)"]
    Catalog["AppCatalog & DefaultCommunicationApps (MAIN/LAUNCHER queries)"]
    Alarms["BreakAlarms & FocusScheduleManager + BootReceiver (AlarmManager)"]
    Notif["BreakNotifier & Interruptions (Notifications & DND)"]
    Acc["FocusAccessibilityService & FocusBlockerPolicy (TYPE_WINDOW_STATE_CHANGED)"]

    UI -->|user events| VM
    VM -->|state mutations| Repo
    VM -->|load launcher apps| Catalog
    Repo -->|StateFlow updates| VM
    Repo -->|arm/cancel| Alarms
    Repo -->|ongoing/done notices & DND| Notif
    Repo -->|active session & allowedPackages| Acc
    Alarms -->|timed start / expire| Repo
```

### Package & Module Breakdown

| Package | File | Responsibility |
| --- | --- | --- |
| `dev.breakmode.apps` | `AppCatalog.kt` | Queries user-facing `MAIN`/`LAUNCHER` apps via narrow `<queries>` intent visibility (`AppCatalog.load`) and resolves launch intents (`AppCatalog.launchIntent`). |
| `dev.breakmode.apps` | `DefaultCommunicationApps.kt` | Resolves the device's default Phone dialer, SMS Messages app, and UPI handler kept accessible automatically during sessions. |
| `dev.breakmode.blocker` | `FocusAccessibilityService.kt` | Enforces active focus sessions on `TYPE_WINDOW_STATE_CHANGED` events using `FocusBlockerPolicy.decide(...)`, while keeping `canRetrieveWindowContent="false"`. |
| `dev.breakmode.session` | `BreakModels.kt` | Core immutable models (`BreakSettings`, `FocusMode`, `PomodoroPreset`, `StudyTask`, `AppBucket`, `FocusSchedule`, `ActiveBreak`, `BreakRecord`, `Wallpaper`). |
| `dev.breakmode.session` | `BreakRepository.kt` | Thread-safe (`stateLock`) singleton backed by `break_mode_prefs` (`Context.MODE_PRIVATE`). Manages session start/end/extend (up to 4 extensions), daily 1x emergency exit, and 60-entry local history. |
| `dev.breakmode.session` | `BreakAlarms.kt` | Inexact safety-net `AlarmManager` broadcast (`BreakAlarmReceiver`) to close expired breaks cleanly even if the process died. |
| `dev.breakmode.session` | `FocusScheduleManager.kt` | Schedules the next upcoming enabled `FocusSchedule` alarm (`FocusScheduleReceiver`) and restores alarms/active sessions on reboot, clock/timezone changes, or exact-alarm grant via `BootReceiver`. |
| `dev.breakmode.session` | `BreakNotifier.kt` | Posts two status-only notifications (`break_in_progress` countdown and `break_complete`), never embedding app usage details. |
| `dev.breakmode.session` | `Interruptions.kt` | Reversible Do Not Disturb helper (`NotificationManager.setInterruptionFilter`), modifying DND only when granted access and only if DND was previously `INTERRUPTION_FILTER_ALL`. |
| `dev.breakmode.ui` | `MainActivity.kt` | Single `ComponentActivity` (`singleTop`), manages sequential runtime permissions, non-dismissible `AccessibilityService` prominent disclosure dialog (`Agree & Continue` / `Decline`), streak-break early-exit confirmation, and routes between `SetupScreen`, `SessionScreen`, and `PickerScreen`. |
| `dev.breakmode.ui` | `BreakViewModel.kt` | Connects Compose UI to `BreakRepository` and `AppCatalog` via `StateFlow`. |
| `dev.breakmode.ui` | `SetupScreen.kt` | 5-tab main hub: **Home** (Timer/Pomodoro/Stopwatch switcher, task chip, duration/presets, bucket chips, start), **Tasks** (`TasksTab`), **Apps** (3 customizable essential bags up to 6 apps each), **Plan** (up to 6 routines), **Stats** (`StatsTab`), plus top-right gear opening `SettingsScreen` (Focus Screen look picker, daily study goal, Banking-safe auto-off, DND/Accessibility toggles, disclosures, privacy policy link). |
| `dev.breakmode.ui.components` | `RoutinesBlockItView.kt` & `DayOfWeekSelector.kt` | Alarm-style schedule overview cards with per-routine `Switch` toggles, `+ Add` / `Delete`, and a `ModalBottomSheet` editor (`Starts`/`Ends` `TimePickerDialog`, duration presets, repeat day pills, and bag assignment). |
| `dev.breakmode.ui` | `SessionScreen.kt` & `PickerScreen.kt` | Active focus countdown display with user-selected `Wallpaper` look, emergency exit (`SlideToAction` / `"Life 1"`), persisted `+15 min` extend control, allowed-app dock, and searchable multi-select app picker. |
| `dev.breakmode.ui` | `Glass.kt` & `theme/Theme.kt` | Wallpaper backdrops (`Pure Black`, `Midnight`, `Dusk`, `Forest`, `Aurora`), layered liquid-glass surface borders (`glass`), bag emblems (`BucketEmblem`), and dark-only `BreakModeTheme`. |

---

## 2. How Enforcement Works (`FocusBlockerPolicy`)

During an active break (`BreakRepository.active.value != null`), `FocusAccessibilityService` receives `TYPE_WINDOW_STATE_CHANGED` events (only `packageName` and `className` — window contents and keystrokes are never read). Every event passes through `FocusBlockerPolicy.decide(...)` in exact precedence order:

1. **FocusBro itself** (`ownPackageName`) -> `ALLOW` (clears any transient `inAllowedAppFlow` state).
2. **Essential / Allowed Apps** (`allowedPackages`, default Phone/SMS, or UPI/banking apps) -> `ALLOW` (sets `inAllowedAppFlow = true`).
3. **Settings & Package Installers** (`com.android.settings*`, `PACKAGE_INSTALLER_PACKAGES`) -> `ALLOW` (per Google Play Accessibility Policy so users can always inspect, disable, or uninstall the app).
4. **System UI, Pickers, Biometrics & Auth Prompts** (`SYSTEM_PACKAGES`, `isBiometricOrSecurity`) -> `ALLOW` (notification shade, volume/DND controls, biometric lock prompts, `IntentResolver`, `DocumentsUI`, system Media/Photo Picker, WebView, Play Services).
5. **Input Methods (Keyboards)** (`KNOWN_IME_PACKAGES`, `DEFAULT_INPUT_METHOD`, `enabledInputMethodList`, `inputMethodList`) -> `ALLOW` (Gboard, Samsung Keyboard, SwiftKey, etc. remain functional inside allowed apps even if the keyboard has a launcher icon).
6. **OEM Game Boosters / Game Mode Helpers** (`inAllowedAppFlow && isGameBoosterOrHelper`) -> `ALLOW` (prevents Samsung/Xiaomi/OnePlus/Oppo/Vivo/Motorola game overlays from bouncing allowed games like Chess without allowing standalone apps with game tokens).
7. **In-Flow Helpers** (`inAllowedAppFlow && (packageName in ALLOWED_APP_HELPER_PACKAGES || isSystemCamera())`) -> `ALLOW` (permits system Camera capture or Google Play Games sign-in overlays when opened directly inside WhatsApp/UPI/Chess, while keeping standalone Camera/Play Games blocked if not added to essentials).
8. **Home Launchers** (`CATEGORY_HOME`) -> `RETURN_TO_FOCUS_HOME` (brings `MainActivity` back to the front).
9. **Non-Launcher Background Components** (`!isLaunchableFrontendApp()`) -> `ALLOW` (any deep OS daemon, thermal service, or overlay without an `ACTION_MAIN` + `CATEGORY_LAUNCHER` activity cannot falsely block focus).
10. **Disallowed Frontend Apps** -> `BLOCK` (brings `MainActivity` back to front and shows a rate-limited `"X is restricted during focus mode"` toast).

---

## 3. Security & Privacy Model

- **Zero Network Capability:** `AndroidManifest.xml` declares no `android.permission.INTERNET` and sets `android:usesCleartextTraffic="false"`.
- **No Cloud or Device-Transfer Backups:** `android:allowBackup="false"`, `android:fullBackupContent="false"`, and `data_extraction_rules.xml` prevent data extraction.
- **Minimal Visibility (`<queries>` instead of `QUERY_ALL_PACKAGES`):** Package queries are limited to `MAIN/LAUNCHER`, `MAIN/HOME`, `DIAL`, `SENDTO (smsto)`, `VIEW (upi)`, calendar `VIEW`, `InputMethod`, `IMAGE_CAPTURE`/`VIDEO_CAPTURE`, and standard Calendar/UPI/Search fallback packages.
- **Clock-Driven Timer Reliability:** `ActiveBreak` stores `startedAtMillis` and `endsAtMillis` rather than relying on an in-memory decrement ticker, so countdowns remain accurate across screen-off, process death, and device reboot.
- **Unexported Receivers:** `BreakAlarmReceiver`, `FocusScheduleReceiver`, and `BootReceiver` all set `android:exported="false"`.
- **Signed Builds Without Checked-In Secrets:** `.gitignore` excludes `keystore/`, `keystore.properties`, `*.jks`, and `*.keystore`.

---

## 4. Build, Test, Lint & Signing Runbook

### Prerequisites
- **JDK 17** (note: Robolectric native SQLite tests on Windows require an **x64** JDK; on Windows ARM64 with an `aarch64` JDK, pure-JVM unit tests run normally while Robolectric tests hit `UnsatisfiedLinkError`).
- **Android SDK** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`). Point `ANDROID_HOME` or `local.properties` (`sdk.dir=...`) at your SDK.

### Common Commands
Run from the repository root (`gradlew.bat` on Windows, `./gradlew` on macOS/Linux):

- **Compile debug & release Kotlin:**
  ```powershell
  .\gradlew.bat compileDebugKotlin compileReleaseKotlin
  ```
- **Run fast pure-JVM unit tests (works on ARM64 & x64):**
  ```powershell
  .\gradlew.bat testDebugUnitTest --tests dev.breakmode.blocker.FocusBlockerPolicyTest --tests dev.breakmode.ui.components.ScheduleFormattingTest
  ```
- **Run full unit & Robolectric UI suite (x64 JDK required):**
  ```powershell
  .\gradlew.bat testDebugUnitTest
  ```
- **Run Android Lint on release variant:**
  ```powershell
  .\gradlew.bat lintRelease
  ```
- **Build signed Play Store bundle (`.aab`) and sideloadable APK (`.apk`):**
  ```powershell
  .\gradlew.bat bundleRelease assembleRelease
  ```

### Release Signing Setup
Create a git-ignored `keystore.properties` in the repository root (or set `FOCUSBRO_SIGNING_PROPERTIES` to its path):
```properties
storeFile=keystore/breakmode-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
Verify the resulting bundle's signing certificate and checksum:
```powershell
keytool -printcert -jarfile release\FocusBro-2.0.1-release.aab
Get-FileHash release\FocusBro-2.0.1-release.aab -Algorithm SHA256
```

### Google Play Submission Checklist
1. Increment `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build signed artifacts via `.\gradlew.bat bundleRelease assembleRelease lintRelease`, copy outputs into `release/`, and update `release/SHA256SUMS.txt` and `release/README.md`.
3. Test `FocusBro-<version>-release.apk` on a physical Android phone (verify allowed games + Game Booster, WhatsApp/UPI keyboard & camera flows, Schedule routines, Settings/uninstall escape paths, and Accessibility disclosure).
4. Upload `release/FocusBro-<version>-release.aab` in Google Play Console (**Internal testing** / **Closed testing - Alpha** / **Production**), confirm store listing description & live privacy policy (`https://sites.google.com/view/focusbro-privacy-policy`), and submit for review.
