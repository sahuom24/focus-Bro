# FocusBro

[![Download APK](https://img.shields.io/badge/Download_APK-v2.0.1-0F766E?style=for-the-badge&logo=android&logoColor=white)](https://github.com/sahuom24/focus-Bro/releases/download/v2.0.1/FocusBro-2.0.1-release.apk)
[![Get it on Google Play](https://img.shields.io/badge/Google_Play-Get_it_on_Google_Play-1E293B?style=for-the-badge&logo=google-play&logoColor=white)](https://play.google.com/store/apps/details?id=com.focusbro.myapp)
[![GitHub Releases](https://img.shields.io/badge/GitHub-Releases-334155?style=for-the-badge&logo=github&logoColor=white)](https://github.com/sahuom24/focus-Bro/releases/latest)

**FocusBro** (`com.focusbro.myapp`) is an offline-first Android focus timer built with Kotlin and Jetpack Compose. Pick which essential apps stay within reach, start a focus session, or automate recurring routines — with **zero internet permission**, **zero trackers**, and **on-device storage only**.

---

## Download & Test (`v2.0.1`)

- **Direct Android APK Download:** **[FocusBro-2.0.1-release.apk](https://github.com/sahuom24/focus-Bro/releases/download/v2.0.1/FocusBro-2.0.1-release.apk)** (signed release build, Android 8.0+ / API 26+)
- **Google Play Store:** **[FocusBro on Google Play](https://play.google.com/store/apps/details?id=com.focusbro.myapp)**
- **SHA-256 Verification:** See [release/SHA256SUMS.txt](release/SHA256SUMS.txt) (`5d7444f4b3e65adad1af993692c1feba7b70021f3c88fc5030fcf5b96a629646`)

> **How to install the test APK on Android:** Tap **[Download APK](https://github.com/sahuom24/focus-Bro/releases/download/v2.0.1/FocusBro-2.0.1-release.apk)** on your phone, open the downloaded file, and allow installation from your browser/files app if prompted.

---

![FocusBro home screen](release/screenshots/Home.jpg)

| Home | Tasks | Essential Apps | Schedule | Stats | Settings |
| :---: | :---: | :---: | :---: | :---: | :---: |
| ![Home](release/screenshots/Home.jpg) | ![Tasks](release/screenshots/Tasks.jpg) | ![Apps](release/screenshots/Apps.jpg) | ![Schedule](release/screenshots/Schedule.jpg) | ![Stats](release/screenshots/Stats.jpg) | ![Settings](release/screenshots/Settings.jpg) |

## Key Capabilities
- **3 Focus Modes (`Home`):** **Timer** (15m–16h countdown), **Pomodoro** (`Classic 25/5×4`, `Deep 50/10×3`, `Quick 15/3×4`, or custom rounds + auto-start breaks), and open-ended **Stopwatch** with offline synthesized **Ambient Sound** (`Warm Drift` / `Soft Rain`).
- **Study Tasks (`Tasks`):** Create study tasks with target minutes, priority (`High` / `Medium` / `Low`), and linked app bags — completed focus and stopwatch sessions log time directly onto the attached task.
- **Essential App Bags (`Apps`):** Configure up to 3 reusable app bags (`Default`, `Study`, `Travel`) with up to 6 chosen apps each. Phone, Messages, dedicated UPI/banking, Settings, keyboards, and in-flow OEM Game Boosters remain available without breaking allowed apps.
- **Alarm-Style Routines (`Plan`):** Toggle recurring schedules on/off in one tap, add or delete up to 6 routines, and edit routine times (`Starts` / `Ends` + duration presets), repeat days (`S M T W T F S`), and allowed app bags cleanly.
- **Study Buddy Stats (`Stats`) & `Settings`:** Track your daily goal ring, 7-day progress rings (`S M T W T F S`), streak count, and monthly stamp calendar in **Stats**; customize wallpapers (`Pure Black`, `Midnight`, `Dusk`, `Forest`, `Aurora`), daily goal, Banking-safe auto-off, and privacy disclosures via the top-right **Settings** gear.
- **Strict Daily Life & Landscape Focus Screen:** 1 daily emergency exit **Life** (midnight reset; once spent, sessions stay strictly locked until completion), plus responsive landscape/horizontal layout for desk stands.

---

## Repository Structure

```text
FocusBro/
├── app/
│   ├── build.gradle.kts                 # App config (minSdk 26, targetSdk 36, Compose BOM, signing hook)
│   └── src/
│       ├── main/AndroidManifest.xml     # Permissions, narrow <queries>, unexported receivers, service meta
│       ├── main/java/dev/breakmode/
│       │   ├── apps/                    # Launcher catalog & Phone/SMS/UPI/Search resolvers
│       │   ├── blocker/                 # FocusAccessibilityService + pure FocusBlockerPolicy engine
│       │   ├── session/                 # BreakRepository, models, alarms, schedules, notifications, DND
│       │   └── ui/                      # MainActivity, ViewModel, Compose screens & glass components
│       └── test/java/dev/breakmode/     # JVM policy/formatting tests & Robolectric Compose/repo tests
├── docs/
│   ├── ARCHITECTURE.md                  # Full architecture, blocker pipeline, security & build runbook
│   ├── privacy.html                     # Static HTML Privacy Policy
│   └── moto-unplugged-research.md       # Initial product design reference notes
├── release/
│   ├── FocusBro-2.0.1-release.apk       # Signed sideloadable APK for direct testing
│   ├── FocusBro-2.0.1-release.aab       # Signed Play Store App Bundle (versionCode 15)
│   ├── FocusBro-Play-submission.txt     # Store listing copy, release notes & reviewer instructions
│   ├── README.md                        # Release verification summary
│   ├── SHA256SUMS.txt                   # APK & AAB checksums
│   └── screenshots/                     # Reference Play Store screenshots
├── PRIVACY_POLICY.md                    # Markdown Privacy Policy
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew / gradlew.bat
```

---

## Build, Test & Release Quick Start

Requires **JDK 17** and **Android SDK 36** (`ANDROID_HOME` or `local.properties`).

```powershell
# Run pure-JVM unit tests (FocusBlockerPolicy + ScheduleFormatting)
.\gradlew.bat testDebugUnitTest --tests dev.breakmode.blocker.FocusBlockerPolicyTest --tests dev.breakmode.ui.components.ScheduleFormattingTest

# Run full test suite (Robolectric tests require an x64 JDK on Windows)
.\gradlew.bat testDebugUnitTest

# Run Release Lint
.\gradlew.bat lintRelease

# Build signed Play Store .aab and test .apk (requires git-ignored keystore.properties)
.\gradlew.bat bundleRelease assembleRelease
```

Signing credentials (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) live in git-ignored `keystore.properties` (or `FOCUSBRO_SIGNING_PROPERTIES`).

See **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** for the full architecture diagram, Accessibility blocker pipeline, security guarantees, and Play Store release guide. See **[PRIVACY_POLICY.md](PRIVACY_POLICY.md)** for data-handling details.
