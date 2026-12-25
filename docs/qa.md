# Trunk — QA Log

## 2026-12-25 — Plan 1 (M0/M1) host verification

Environment: Linux host, JDK 21.0.6 Temurin, Gradle wrapper 9.6.0, Android SDK `~/Android/Sdk` (platforms 33–36, 37.0, 37.2 installed today; build-tools 34.0.0/36.0.0), adb 1.0.41. **No device attached** (`adb devices` → empty list).

Commands run and results:
- `./gradlew :app:testDebugUnitTest` → **BUILD SUCCESSFUL**, 36 tests, 0 failures.
  - Suites: SafePathsTest, AllocRuleTest, ClassifierTest, ScanWalkerTest, DirReconcilerTest, RollupCalculatorTest, ByteFormatTest.
- `./gradlew :app:assembleDebug` → **BUILD SUCCESSFUL**; APK at `app/build/outputs/apk/debug/app-debug.apk` (~34 MB debug, includes Compose tooling and 3 bundled fonts).
- `./gradlew :app:assembleDebugAndroidTest` → **BUILD SUCCESSFUL** (instrumented test sources compile; APK built).
  - Suites written: DatabaseTest, ScanDatabaseWriterTest, ScanCoordinatorTest, StatsRepositoryTest.
- Room schema exported and committed: `app/schemas/dev.shreyas.storageauditor.data.db.AppDatabase/1.json`.

Blocked / not verified:
- `./gradlew :app:connectedDebugAndroidTest` — **blocked: no Android device attached**.
- On-device install, All Files Access grant flow, scan progress UI, real-storage read-only scan, screenshots — **blocked: no device attached**.
- Real-device benchmark numbers — pending device (`docs/benchmarks.md` left as template; no invented numbers).

Notes from build setup:
- Compose BOM 2026.12.00 requires compileSdk 37.1+; installed `platforms;android-37.2` via sdkmanager and configured `compileSdk { version = release(37) { minorApiLevel = 2 } }`.
- Material 3 Expressive theme (`MaterialExpressiveTheme`, `MotionScheme.standard()`) resolves against material3 1.5.0 from BOM 2026.12.00.
- System Gradle 8.12 cannot run AGP 9.5.3; Gradle wrapper 9.6.0 generated in a temp dir (Gradle 8.12 wrapper task needs a settings file) and committed.

## Pending checklist for when a phone is connected (USB debugging on)

1. `adb devices` shows the device; `./gradlew :app:connectedDebugAndroidTest` passes (Database/Writer/Coordinator/StatsRepository suites).
2. `adb install -r app/build/outputs/apk/debug/app-debug.apk`; launch `dev.shreyas.storageauditor/.MainActivity`.
3. Onboarding appears; "Grant All Files Access" opens the system screen (fallback path works); granting returns to Home.
4. Run a read-only scan of real storage (with user OK); confirm progress line updates and completes; screenshot `artifacts/m1-dashboard.png`.
5. Run "Scan again" with no changes; `adb logcat -d -s AuditorBench` shows `updated=0 deleted=0 inserted=0` (and capture `artifacts/m1-bench-logcat.txt`).
6. `adb shell dumpsys dbinfo dev.shreyas.storageauditor` captured to `artifacts/m1-dbinfo.txt`; fill `docs/benchmarks.md` with measured values.

Destructive or fixture testing rule: only ever test on synthetic fixtures under `/sdcard/Download/AuditorTest-<ts>/` or app cache; never modify the user's real photos/WhatsApp data during QA.
