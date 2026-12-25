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
| `SavingsEstimatorTest` | ZIP / WebP / FLAC / video savings estimates and expected ZIP sizes |
| `StorageBarModelTest` | Storage-bar segmentation, merging small categories into Other, Everything else and Free |
| `SimilarityTest` | dHash, Hamming distance, combined dHash + pHash lookalike rule, burst grouping, aspect/time rejection, transitive clusters |
| `PhotoHashTest` | pHash stability under uniform brightness/contrast change, structure separation, dHash on gradients, 32×32 luma grid |
| `PhotoQualityTest` | Sharp texture vs blurred copy scores, low-contrast scenes not labelled blurry, exposure/lighting ordering, blur thresholds, resolution/detail bounds |
| `PhotoPicksTest` | Recent-file guard: recent non-keepers kept by default, keeper excluded, disabled guard, zero mtime |
| `ArchiveNamesTest` | ZIP entry sanitising (traversal, absolute paths, backslashes), collision suffixing before the extension |
| `DetailCodecTest` | Detail back-stack round trip for every screen, unicode/space/query paths, corrupt entries decode to null |
| `UniqueRestoreFileTest` | Trash restore naming never overwrites an existing file |
| `SquarifyTest` | Treemap layout covers the unit square, keeps indices, no overlaps |
| `PeriodsTest` | Year / Quarter / Month buckets, ZIP names, month grouping and year rollover |
| `VideoPresetsTest` | Preset caps/bitrates, Fit-under bitrate math, non-negative estimates |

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
| `MigrationTest` | Real Room 1 → 2 migration using the exported schema JSON: files/hashes preserved, `image_signatures` rebuilt and accepts richer rows |
| `ArchiveManagerTest` | Device ZIP build/verify/list, unique archive names, hostile `../../` entry confinement, no-overwrite extraction (extract cases need All Files Access, otherwise skipped) |
| `TrashManagerTest` | Move → restore → purge with reclaimed bytes, retention days recorded at trash time, protected-folder blocking, unique restore names (needs All Files Access, otherwise skipped) |

Compile instrumented tests without a device:

```bash
./gradlew :app:assembleDebugAndroidTest
```

## Device QA checklist (v1.0)

Run on a physical phone with USB debugging on, Android 11–16, using **copies of a few files** in a scratch folder first:

1. `adb devices` lists the device; `./gradlew :app:connectedDebugAndroidTest` passes.
2. `adb install -r dist/trunk-1.3.0.apk`, then launch `dev.shreyas.storageauditor/.MainActivity`.
3. Onboarding shows the Trunk logo and permission card. "Grant All Files Access" opens the system screen; the App Info fallback opens app settings. Granting returns to Home. Revoking access and resuming returns to onboarding.
4. Home shows logo, free space, storage bar, cleanup card and categories. Start a scan; confirm progress updates and completes; the status line shows "Index updated".
5. **Freshness:** add a file in a file manager, leave and return to Trunk (or wait > 10 min) → the index refreshes and the file appears; delete a file externally → it disappears after refresh. Tap Re-index on Home and Clean.
6. **Selection & compact controls:** in a category, tap a row → preview opens; tick the circle → basket bar appears with Select all shown / Deselect shown; open Explore: search row + filter/sort badge, filter & sort sheet (category chips, sort chips, Reset, Show N files), active chips removable, List/Map switch in title row hides filter chrome in Map; tap ⓘ → explanation/stats/folder actions sheet; basket Review → remove one item; preview → Remove from basket.
7. **Clean suggestions:** empty folders, zero-byte files, thumbnail caches lists load; tick/untick; Move to Trash → confirm → Undo snackbar → item returns.
8. **Duplicates:** put two identical files on the phone, run the check, confirm group appears; switch keeper; Keep all; move one copy to Trash; Undo.
9. **Similar & blurry photos:** run the check on a burst and a few deliberately blurred photos; confirm the keeper reason matches the tiles, keep another photo instead, check blur badges and metrics in tiles/preview, run **Blurry photos**, confirm only very blurry ones are pre-ticked, move extras, Undo. Also verify an upgraded install from 1.0.0 keeps files/hashes and asks to re-check photos.
10. **WhatsApp files:** folder/month breakdowns; filter chips clear selection; backups card visible and never selectable; move one media item and Undo.
11. **Explore Map:** toggle List / Map, tap a folder block to zoom, use crumbs / Up, tap a file block → preview.
12. **Compression:** copy a JPEG/PNG, a 16-bit WAV and a short MP4 to a scratch folder; run each tool on its own file; verify the output folder copy, that originals moved to Trash, that the job screen lists any skips with reasons, and that cancelling mid-job leaves originals safe. Try a file that won't shrink and confirm it is skipped.
13. **Archive by period + Archives:** archive a few text files by Month; open Archives, extract selected entries, check files in `<output folder>/<archive>/`, move the archive to Trash.
14. **Settings:** change output folder (and see it used by a new job), retention, recent guard, theme (System/Light/Dark — fixed palette, no wallpaper colors), sound effects; protect a folder from its folder screen and confirm Trash is blocked there, then unprotect.
15. **App caches:** open App caches → allow Usage Access → list loads with sizes; App info opens the system page.
16. **Identity & fixes:** confirm only one basket dock on Explore and none duplicated elsewhere; APK tiles show the robot or “APK” badge and Other files show a file icon/extension badge; `msgstore.db.crypt15` shows “Backup · protected” with a shield and no checkbox; light and dark themes use Parchment & Ember (no wallpaper colors in Settings); fanned cards visible behind the Home hero; rows are paper strips; check 200% font scale, landscape, TalkBack labels on checkboxes/rows, silent/vibrate mode (no sounds), and `adb logcat -d -s AuditorBench` on a no-change rescan (`inserted=0 updated=0 deleted=0`).

## Fixture and safety rules

- Destructive or write tests only run on synthetic fixtures under `/sdcard/Download/AuditorTest-<timestamp>/` or app cache directories.
- Never modify the user's real photos, documents or WhatsApp directories during QA.
- Real-storage scans are read-only and only run with the phone owner's go-ahead.
- The index database uses schema version 1; schema JSON is committed at `app/schemas/dev.shreyas.storageauditor.data.db.AppDatabase/1.json`. Room migrations must be added before any schema change after release.

## Verified so far

- Host: JDK 21, Gradle wrapper 9.9.4, AGP 9.5.3, Android SDK platform 37.2, targetSdk 37 installed.
- `./gradlew :app:testDebugUnitTest` → **90 tests pass** (scan core, storage-bar segmentation, savings and ZIP estimates, similarity clustering, photo quality/hashing, squarify treemap layout, period buckets, video presets, recent-guard picks, archive names, detail-stack codec, restore names).
- `./gradlew :app:assembleDebug` → builds `app/build/outputs/apk/debug/app-debug.apk`.
- `./gradlew :app:assembleRelease` → builds a minified unsigned `app-release-unsigned.apk`; zipalign + apksigner produce the signed `dist/trunk-1.3.0.apk` (4.8 MB, versionCode 10).
- `./gradlew :app:assembleDebugAndroidTest` → instrumented tests compile (now including `MigrationTest`, `ArchiveManagerTest`, `TrashManagerTest`; schema JSONs bundled as test assets).
- `./gradlew :app:compileDebugKotlin` clean with Media3 Transformer 1.11.2 (new `onCompleted`/`onError` listener API) and ExifInterface 1.4.2.
- `./gradlew :app:lintDebug` → **0 errors, 0 warnings**.
- **Not yet verified on a device:** connected tests, permission flow, real scans, thumbnails on large libraries, codecs/encoders (WebP, FLAC, video), archive extraction, Usage Access, sound playback, animations, screenshots and benchmarks. No performance numbers are claimed until those runs exist.

## Known gaps

- Most UI strings are still inline Kotlin literals rather than `strings.xml` resources.
- No on-device visual confirmation of 200% font scale, landscape, large libraries, TalkBack or performance.
- Instrumented tests have not been executed on hardware.
- Jobs run in-process (no foreground service, pause/resume); see the release notes for other limits.


## Release signing (maintainer notes)

The prebuilt releases are signed with a local release key kept outside the repository (`~/.config/trunk-release/trunk-release.jks`, password file alongside it, both chmod 600). Build `:app:assembleRelease`, zipalign with build-tools 36.0.0, then `apksigner sign` with that keystore; never commit the keystore or passwords. Keep the same key for all future releases so installed builds upgrade in place. Certificate SHA-256 for v1.3.0: `e3468ced3182dec8beda10ab5caf08b9c3eb7aaee04715bfbd4803e23819215f`.
