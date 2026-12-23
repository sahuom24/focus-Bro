# FocusBro 1.4.0

- **Direct Test APK:** [FocusBro-1.4.0-release.apk](FocusBro-1.4.0-release.apk) (version code 13)
- **Play Store Bundle:** [FocusBro-1.4.0-release.aab](FocusBro-1.4.0-release.aab) (version code 13)
- **Checksums & Notes:** [SHA256SUMS.txt](SHA256SUMS.txt), [FocusBro-Play-submission.txt](FocusBro-Play-submission.txt), and [phone screenshots](screenshots)

Release verification on this host passed `compileReleaseKotlin`, `bundleRelease`, `assembleRelease` (signed APK), `compileDebugUnitTestKotlin`, 16 JVM unit tests (`FocusBlockerPolicyTest`: 5/5; `ScheduleFormattingTest`: 4/4; `FocusScheduleManagerTest`: 3/3; `BreakStatsTest`: 4/4), `keytool` certificate verification (`CN=Break Mode`), and `lintRelease` (7 `GradleDependency` warnings, 0 code warnings, 0 errors). Robolectric unit test execution requires an x64 JDK (the Windows ARM64 host only has an `aarch64` JDK).
