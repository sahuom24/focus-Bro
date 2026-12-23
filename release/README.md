# FocusBro 2.0.0

- **Direct Test APK:** [FocusBro-2.0.0-release.apk](FocusBro-2.0.0-release.apk) (version code 14)
- **Play Store Bundle:** [FocusBro-2.0.0-release.aab](FocusBro-2.0.0-release.aab) (version code 14)
- **Checksums & Notes:** [SHA256SUMS.txt](SHA256SUMS.txt), [FocusBro-Play-submission.txt](FocusBro-Play-submission.txt), and [phone screenshots](screenshots)

Release verification on this host passed `compileReleaseKotlin`, `bundleRelease`, `assembleRelease` (signed APK), `compileDebugUnitTestKotlin`, 17 JVM unit tests (`FocusBlockerPolicyTest`: 5/5; `ScheduleFormattingTest`: 4/4; `FocusScheduleManagerTest`: 3/3; `BreakStatsTest`: 5/5), `keytool` certificate verification (`CN=Break Mode`), and `lintRelease` (0 errors). Robolectric unit test execution requires an x64 JDK (the Windows ARM64 host only has an `aarch64` JDK).
