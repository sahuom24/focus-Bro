# FocusBro 1.2.2

The signed production build is [FocusBro-1.2.2-release.aab](FocusBro-1.2.2-release.aab) (version code 10). Use this `.aab` in Google Play Console. See [submission materials](FocusBro-Play-submission.txt), [checksums](SHA256SUMS.txt), and [phone screenshots](screenshots).

Release verification on this host passed `compileReleaseKotlin`, `bundleRelease`, `assembleRelease` (local signed APK), `compileDebugUnitTestKotlin`, 9 JVM unit tests (`FocusBlockerPolicyTest`: 5/5; `ScheduleFormattingTest`: 4/4), `keytool` signing verification, and `lintRelease` (7 `GradleDependency` warnings, 0 code warnings, 0 errors). Robolectric unit test execution requires an x64 JDK (the Windows ARM64 host only has an `aarch64` JDK). Device-level verification and Play approval require separate verification.
