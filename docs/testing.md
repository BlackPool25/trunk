# Testing

## Automated tests

### JVM unit tests

```bash
./gradlew :app:testDebugUnitTest
```

Covers pure logic without a device:

| Suite | What it protects |
|---|---|
| `SafePathsTest` | Normalization, root boundaries, prefix-lookalike exclusions, own-app directory matching |
| `AllocRuleTest` | Allocated-byte rule (`st_blocks × 512` with 4 KB fallback) |
| `ClassifierTest` | Extensions, month buckets, WhatsApp regular/Business/legacy paths, `Sent`, `.Statuses`, `.Thumbnails`, backup protection, non-WhatsApp lookalikes |
| `ScanWalkerTest` | One snapshot per directory, parent-before-child order, exclusions, custom predicate, symlink skip, hidden files, unreadable directories, missing root |
| `DirReconcilerTest` | Insert/update/unchanged/delete rules, subfolder diffs, read-error safety |
| `RollupCalculatorTest` | Nested tree totals, empty folders, orphans |
| `ByteFormatTest` | Size, relative-time and duration formatting |

### Instrumented tests (device or emulator)

```bash
./gradlew :app:connectedDebugAndroidTest
```

| Suite | What it protects |
|---|---|
| `DatabaseTest` | Room inserts/reads, unique path constraint, foreign-key cascade, category aggregate query, folder ordering, reclaim sums, scan latest row |
| `ScanDatabaseWriterTest` | First write, zero-write rescan, updates and deletes, subtree delete with hash cascade, read-error no-op |
| `ScanCoordinatorTest` | End-to-end scan on a temp tree, rescan zero writes, modified file update, deleted folder subtree, cancelled scan marked incomplete with earlier rows kept |
| `StatsRepositoryTest` | Dashboard aggregates, top folders, latest scan, total freed, file count, DB size |

Compile instrumented tests without a device:

```bash
./gradlew :app:assembleDebugAndroidTest
```

## Device QA checklist (v0.1)

Run on a physical phone with USB debugging on, Android 11–16:

1. `adb devices` lists the device; `./gradlew :app:connectedDebugAndroidTest` passes.
2. `adb install -r app/build/outputs/apk/debug/app-debug.apk`, then launch `dev.shreyas.storageauditor/.MainActivity`.
3. Onboarding shows on first launch. "Grant All Files Access" opens the system screen; the App Info fallback button opens app settings. Granting returns to Home. Revoking access and resuming returns to onboarding.
4. Home shows free space and the storage bar before any scan. Start a read-only scan of real storage; confirm progress (files seen, bytes, current folder) updates and completes; capture `artifacts/v01-dashboard.png`.
5. Run "Scan again" with no changes; `adb logcat -d -s AuditorBench` reports `inserted=0 updated=0 deleted=0`.
6. Check light and dark mode, 200% font scale, landscape, and a long folder name for clipping or overflow.
7. `adb shell dumpsys dbinfo dev.shreyas.storageauditor` and `adb shell dumpsys meminfo dev.shreyas.storageauditor` for DB and memory notes.

## Fixture and safety rules

- Destructive or write tests only run on synthetic fixtures under `/sdcard/Download/AuditorTest-<timestamp>/` or app cache directories.
- Never modify the user's real photos, documents or WhatsApp directories during QA.
- Real-storage scans are read-only and only run with the phone owner's go-ahead.
- The index database uses schema version 1; schema JSON is committed at `app/schemas/dev.shreyas.storageauditor.data.db.AppDatabase/1.json`. Room migrations must be added before any schema change after release.

## Verified so far

- Host: JDK 21, Gradle wrapper 9.6.0, Android SDK platform 37.2 installed.
- `./gradlew :app:testDebugUnitTest` → 52 tests pass (includes storage-bar segmentation, savings and zip-estimate rules, wide-tree deadlock regression, unresolved-lstat safety, inode/ctime change detection, backup-name false-positive cases).
- `./gradlew :app:assembleDebug` → builds `app/build/outputs/apk/debug/app-debug.apk`.
- `./gradlew :app:assembleRelease` → builds a minified unsigned `app-release-unsigned.apk` (~2.4 MB).
- `./gradlew :app:assembleDebugAndroidTest` → instrumented tests compile (suites updated for own-app directory exclusion, unreadable root, multi-batch folder resolution).
- Not yet verified on a device: connected tests, permission flow, real scan, screenshots, benchmarks. No performance numbers are claimed until those runs exist.

## Known gaps after the v0.1 review pass

- Most UI strings are still inline Kotlin literals rather than `strings.xml` resources.
- No on-device visual confirmation of 200% font scale, landscape, thumbnails on large libraries, or TalkBack behavior yet.
- Instrumented tests have not been executed on hardware.


## Release signing (maintainer notes)

The prebuilt releases are signed with a local release key kept outside the repository (`~/.config/trunk-release/trunk-release.jks`, password file alongside it, both chmod 600). Build `:app:assembleRelease`, zipalign with build-tools 36.0.0, then `apksigner sign` with that keystore; never commit the keystore or passwords. Keep the same key for all future releases so installed builds upgrade in place. Certificate SHA-256 for v0.3.1: `e3468ced3182dec8beda10ab5caf08b9c3eb7aaee04715bfbd4803e23819215f`.
