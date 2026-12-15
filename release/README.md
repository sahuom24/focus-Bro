# FocusBro 1.3.1

- **Direct Test APK:** [FocusBro-1.3.1-release.apk](FocusBro-1.3.1-release.apk) (version code 12)
- **Play Store Bundle:** [FocusBro-1.3.1-release.aab](FocusBro-1.3.1-release.aab) (version code 12)
- **Checksums & Notes:** [SHA256SUMS.txt](SHA256SUMS.txt), [FocusBro-Play-submission.txt](FocusBro-Play-submission.txt), and [phone screenshots](screenshots)

Release verification on this host passed `compileReleaseKotlin`, `bundleRelease`, `assembleRelease` (signed APK), `compileDebugUnitTestKotlin`, 15 JVM unit tests (`FocusBlockerPolicyTest`: 5/5; `ScheduleFormattingTest`: 4/4; `FocusScheduleManagerTest`: 3/3; `BreakStatsTest`: 3/3), `keytool` certificate verification (`CN=Break Mode`), and `lintRelease` (7 `GradleDependency` warnings, 0 code warnings, 0 errors). Robolectric unit test execution requires an x64 JDK (the Windows ARM64 host only has an `aarch64` JDK).
