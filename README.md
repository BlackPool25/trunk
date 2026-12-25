# Trunk

*Storage, accounted for.*

Trunk is a fast, on-device Android storage auditor for Android 11–16. It indexes shared storage in seconds, shows an honest breakdown by type, folder and age, and (in later plans) helps you safely reclaim space — duplicates, similar photos, old WhatsApp media, re-encoded photos/videos, WAV→FLAC, dated ZIP archives, and a restorable trash. No internet permission, no analytics, no root.

- **Design system:** [`DESIGN.md`](DESIGN.md) (Calm Grove, Material 3 Expressive, 3 bundled OFL fonts, 4-tab pill navigation)
- **Spec:** [`docs/superpowers/specs/2026-12-25-android-storage-auditor-design.md`](docs/superpowers/specs/2026-12-25-android-storage-auditor-design.md)
- **Plan 1 (implemented here):** [`docs/superpowers/plans/2026-12-25-foundation-scan-core.md`](docs/superpowers/plans/2026-12-25-foundation-scan-core.md)
- **QA evidence:** [`docs/qa.md`](docs/qa.md) · **Benchmarks:** [`docs/benchmarks.md`](docs/benchmarks.md)

## Status (Plan 1 — M0/M1)

Done and verified on this machine:
- Gradle/AGP 9.5.3 project with Gradle wrapper 9.6.0, built-in Kotlin 2.5.0, Compose BOM 2026.12.00 (Material 3 1.5.0 Expressive), Room 2.8.5 + KSP 2.3.15, compileSdk 37.2 / targetSdk 36 / minSdk 30.
- Calm Grove theme (light + dark tokens, category tones, 3 bundled OFL fonts, M3 Expressive theme).
- Scan core: `Os.lstat` walker (parallel, bounded, exclusions, symlink skip, read-error safety), pure classifier (types, months, WhatsApp regular/Business/legacy/Sent/Statuses/Thumbnails/Backups), per-directory reconciler, Room v1 schema (all 10 tables), serialized batched DB writer, folder rollups, resumable scan coordinator with progress + cancel + bench logging.
- Home: onboarding/All Files Access gate (with App Info fallback), hero free-space card, segmented storage bar, category breakdown, biggest folders, Everything-else card, Scan/Scan again with live progress, index footnote; floating 4-tab pill nav with Explore/Clean/History placeholders; 34+ passing unit tests; instrumented tests written and compiling.

Pending (needs a phone with USB debugging attached):
- Running instrumented tests (`connectedDebugAndroidTest`) and on-device QA/screenshots.
- Real-device scan benchmark numbers (`docs/benchmarks.md` is a template until then).

## Build & test

```bash
cd ~/projects/android-storage-auditor
./gradlew :app:testDebugUnitTest          # JVM unit tests
./gradlew :app:assembleDebug              # debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebugAndroidTest   # compiles instrumented tests
# with a phone attached (USB debugging on):
./gradlew :app:connectedDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.shreyas.storageauditor/.MainActivity
```

Requires JDK 17+ (21 installed) and the Android SDK at `~/Android/Sdk` (`local.properties`, not committed).

## How it works (short)

- **Scan reads metadata only:** directory names + one `android.system.Os.lstat` per entry (size, allocated blocks, mtime, inode, mode). No file opens, no hashing, no EXIF/thumbnails during a scan.
- **Index:** Room/SQLite in WAL mode; a single serialized writer batches directory snapshots (≤64 dirs / ≤2,000 entries per transaction); per-directory diff inserts/updates/deletes only what changed; unchanged files cost zero writes; folder sizes are rolled up at the end.
- **Safety:** never traverses `Android/data`, `Android/obb`, `Android/sandbox`, `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`, or the app's own directory; read errors never delete indexed rows; no destructive "delete unseen rows" pass.
- **No network:** no `INTERNET` permission, no analytics, no network libraries.

## Layout

```
app/src/main/java/dev/shreyas/storageauditor/
  core/        SafePaths, StorageRoots
  model/       Enums (categories, sources, jobs, trash, …)
  scan/        StatProvider, AndroidStatProvider, Classifier, ScanWalker,
               DirReconciler, RollupCalculator, ScanDatabaseWriter, ScanCoordinator, ScanProgress
  data/        StatsRepository, db/ (entities, DAOs, AppDatabase)
  permissions/ AllFilesAccess
  ui/          AppRoot (tabs), onboarding/, dashboard/, format/, theme/
docs/          superpowers spec + plan, licenses, qa, benchmarks
DESIGN.md      design system source of truth
```

## Next plans

- Plan 2 (M2): Explore treemap + browse/filters/search, Trash (files+folders), suggestions, WhatsApp screen, Apps & caches, History, protected folders, sound pack.
- Plan 3 (M3): exact duplicates + similar/burst photo compare.
- Plan 4 (M4): photo re-encode, WAV→FLAC, ZIP archives + extract, job service.
- Plan 5 (M5): video transcode presets incl. Fit under size.
- Plan 6 (M6): hardening, release APK, visual QA.
