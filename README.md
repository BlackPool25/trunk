<p align="center">
  <img src="docs/assets/banner.png" alt="Trunk — Storage, accounted for." width="100%">
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-1D6B4C?style=flat-square" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/platform-Android%2011%E2%80%9316-1D6B4C?style=flat-square" alt="Platform: Android 11–16">
  <img src="https://img.shields.io/badge/Kotlin-2.5-9C3D64?style=flat-square" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Compose-BOM%202026.12.00-3E6F8E?style=flat-square" alt="Compose BOM 2026.12.00">
  <img src="https://img.shields.io/badge/Material%203-Expressive-2E8B57?style=flat-square" alt="Material 3 Expressive">
  <img src="https://img.shields.io/badge/network-none-B4501F?style=flat-square" alt="No network permission">
</p>

**Trunk** is a fast, private, on-device storage auditor for Android. It shows where your phone's space really goes — by file type, folder and age — and makes it safe to reclaim space without losing the things that matter.

No account. No network permission. No root. No ads. Just your storage, accounted for.

> [!NOTE]
> **Status: v1.3.0 — Parchment & Ember.** A curated keepsake identity replaces the flat green-on-black look: warm parchment + pine + marigold + coral in light, ember charcoal + honey + mint + coral in dark; fanned-card Home hero, painted gradient canvas, editorial Bricolage headings with colored margin ticks, paper-strip rows, ticket basket dock and real file-type badges (APK robot, extension badges). Material You/wallpaper colors removed. Also fixed: duplicate basket bar on Explore, protected WhatsApp backups (msgstore) now marked **Backup · protected** and never selectable or suggested, and compact content-first screens from 1.2. Everything from 1.0–1.2 is included (live index refresh, Explore List & Map treemap, Clean hub, duplicates, scored similar/burst picking, blurry photos, WhatsApp, App caches, WebP/FLAC/video compression, period ZIPs, Archives, Settings, sounds). No internet permission; 90 JVM tests pass, lint is clean (0 errors, 0 warnings), instrumented migration/archive/trash tests compile, and the signed release verifies — still no physical-device QA, so see the [v1.3.0 release notes](docs/releases/v1.3.0.md) for known limits and the audit fixes included in this build.

---

## Why Trunk?

Most "cleaner" apps are noisy and risky: they auto-delete, hide space in opaque bins, show a mysterious "Other" bucket, hang on large WhatsApp folders, or call zipping JPEGs "compression".

Trunk takes the opposite approach:

- **Metadata-only scans.** A scan lists directories and reads `lstat` data — names, sizes, allocated blocks, timestamps. It does not open file contents. Hashing, decoding and transcoding happen only for files you choose.
- **Honest numbers.** Allocated bytes, a labelled *Everything else* bucket for apps/system/protected data, and savings estimates that say when an action saves nothing.
- **Reversible by default.** Cleanup moves items to Trash; replaced originals stay restorable until verified and purged. Space is counted only when it is actually freed.
- **Never touches system data.** `Android/data`, `Android/obb`, `Android/sandbox`, system-reserved folders and the app's own directory are excluded from the start.
- **Fast and incremental.** Parallel `Os.lstat` walking feeds a single batched SQLite writer. A directory diff writes only additions, updates and deletions; unchanged files cost zero writes.

## Features

| Area | Available now (v1.3.0) |
|---|---|
| Scanning & freshness | Parallel metadata-only walk (`Os.lstat` once per entry), exclusions, symlink skipping, read-error safety, cancellation, persistent Room index, incremental rescan. **Auto-refresh** when Trunk opens if the index is older than 10 minutes or unfinished, a **Re-index** button on Home and Clean, background re-index after every Trash, archive, compression or extraction, and live list reloads when a scan finishes |
| Classification | Images, videos, audio, documents, APKs, archives, other; `YYYYMM` age buckets; WhatsApp regular / Business / legacy folders, `Sent`, `.Statuses`, `.Thumbnails`, protected backups |
| Home | Logo header, free-space hero, animated segmented storage bar, cleanup summary card ("N cleanup picks · X" → Clean), animated category breakdown, biggest folders, Everything-else accounting, scan progress, index stats, Re-index |
| Explore | Search by name or path, category chips, paged list with sorting, **List / Map toggle** with a rounded squarified treemap, breadcrumb zoom, folder/file tap targets |
| Category & folder detail | Explanation, total size, share, count, largest file, date range, subfolders, paged files, thumbnails, preview, sort menu, Select all shown / Deselect shown, folder → Trash, **Protect folder** and Unprotect |
| Preview & thumbnails | Image thumbnails and video frame posters with play badge, memory-bounded LRU cache, Preview dialog (large preview, path, sizes, dates, dimensions/duration, estimate, context action) |
| Basket | App-wide selection that survives navigation; review, remove, clear; savings estimates; **separate Archive and Trash** actions with their own confirm dialogs; verified ZIP to the default output folder; Trash with Undo |
| Clean | Instant suggestions (large files, old WhatsApp media, leftover APKs, thumbnail caches, empty folders, zero-byte files) with review lists and smart pre-selection; **duplicate files** (SHA-256) with keep-one / keep-all; **similar & burst photos** (dHash + pHash, 24 h window) scored for sharpness (best tiles + Laplacian + Tenengrad), lighting and resolution — best frame marked **Kept** with the reason it won; **Blurry photos** (Very blurry / Soft) review; **WhatsApp files** by folder and month with filters and protected backups; **App caches** via optional Usage Access |
| Compression | **Photos → WebP** (JPEG q80, PNG/screenshots lossless, 2560 px cap, EXIF copied, ≥3% smaller); **WAV → FLAC** (lossless, length/readability verified); **Videos → H.264/AAC MP4** (Balanced 1080p, Save space 720p, Fit under 16 MB / 50 MB; duration verified, HDR skipped); copies saved in the default output folder, originals → Trash |
| Archives | One verified ZIP per Year / Quarter / Month (compressible-only default), basket Archive; **Archives** list with savings, entry viewer, extract selected or all into the output folder, move archive to Trash |
| Jobs | Live progress with per-item percent for video, Cancel, result summary with saved bytes and every skipped/failed file with its reason; recent jobs in History; active-job banner on Clean |
| Trash & History | Restorable Trash for files and folders, configurable 7–60 day expiry, auto-purge, restore / purge / empty, reclaimed ledger, Archives section, recent jobs, recent scans |
| Settings | Default output folder, Trash retention + auto-purge, recent-file guard (Off / 3 / 7 / 14 days), protected folders list, theme System / Light / Dark (fixed palette, no Material You), sound effects |
| Interface & feel | **Content-first compact screens:** title row + ⓘ details/actions sheet, single search row with filter & sort sheet (badge, active chips, Show N files), compact preset/prep pills, one-line destination strips, bulk selection in the contextual basket bar; row tap = preview, checkbox = add/remove, confirmations that explain recovery, Undo in snackbars; animated bars, progress, checkboxes, tabs, basket bar and screen fades; synthesized Parchment & Ember sounds; **visual identity:** parchment/ember palette with warm amber & coral accents, fanned-card hero, painted gradient canvas, editorial Bricolage headings with colored ticks, paper-strip rows, ticket basket dock, extension badges + Android robot for APKs/others, protected backups marked with a shield, Trunk logo in Home, onboarding and Settings; 4-tab pill navigation |

## Install

### Download the APK

Grab the latest APK from **[Releases](https://github.com/BlackPool25/trunk/releases)** — for v1.3.0: [`trunk-1.3.0.apk`](https://github.com/BlackPool25/trunk/releases/download/v1.3.0/trunk-1.3.0.apk) (4.8 MB, signed release build, SHA-256 in the release notes). Allow install from unknown sources, open Trunk and grant All Files Access.

### Build from source

**Requirements:** Android 11 (API 30) through Android 16 (API 36), arm64 or x86_64 device. Building requires JDK 17+ (21 tested) and the Android SDK with platform `android-37.2` and build-tools `36.0.0` (the Gradle wrapper fetches Gradle 9.9.4 and AGP 9.5.3 itself).

```bash
git clone https://github.com/BlackPool25/trunk.git
cd trunk

# Debug build
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Release build (signed locally with your own keystore; see docs/testing.md)
./gradlew :app:assembleRelease
```

On first launch, Trunk asks for **All Files Access** (`MANAGE_EXTERNAL_STORAGE`), which Android requires for reading shared storage. The onboarding screen opens the right system setting and includes an App Info fallback for OEMs that hide the direct screen. If you build with `adb` and want to grant it from a shell:

```bash
adb shell appops set dev.shreyas.storageauditor MANAGE_EXTERNAL_STORAGE allow
```

Granting the permission is the only setup step. Tap **Scan storage** on Home.

## How it works

```mermaid
flowchart LR
    UI["Compose UI<br/>Home dashboard"] --> VM["DashboardViewModel"]
    VM --> C["ScanCoordinator"]
    C --> W["ScanWalker<br/>3–8 workers"]
    W --> S["Os.lstat<br/>one syscall per entry"]
    W --> CL["Classifier<br/>extension + path rules"]
    C --> DBW["ScanDatabaseWriter<br/>single writer, batched"]
    DBW --> R["DirReconciler<br/>insert / update / delete"]
    DBW --> DB[("Room / SQLite<br/>WAL")]
    C --> RU["RollupCalculator<br/>folder totals"]
    DB --> F["Room Flows"]
    F --> VM
```

1. **Walk.** Workers list a directory with `File.list()` and call `android.system.Os.lstat` once per entry. Symlinks and excluded paths are skipped; failures are recorded instead of dropped.
2. **Classify.** Extension and path rules assign category, compressibility, month bucket, WhatsApp source/sub-source and backup protection. No file contents are read.
3. **Reconcile.** Snapshots arrive parent-before-child in a bounded flow. Batches of up to 64 directories or 2,000 files are written in one transaction; a pure diff inserts, updates or deletes only what changed. Read errors and unresolved stats never delete rows.
4. **Roll up.** Folder sizes and file counts are computed bottom-up once at the end; dashboard queries are simple indexed aggregates.
5. **Show.** Room `Flow`s drive the dashboard. Scanning progress is throttled to ~100 ms updates; cancel marks the scan incomplete and keeps completed work.

Full diagrams — scan sequence, ER model, safety boundaries, storage accounting — live in [`docs/architecture.md`](docs/architecture.md).

## Design

Trunk uses **Parchment & Ember**: warm parchment and pine with marigold amber and berry coral accents in light; ember charcoal with honey, mint and coral in dark; layered paper cards, fanned keepsake cards behind the hero, editorial Bricolage headings and precise mono figures. No wallpaper-derived colors — the identity never changes to Material You. The full token set, measured contrast, component states and accessibility rules are in [`DESIGN.md`](DESIGN.md); the product flows and screen breakdowns are in [`docs/design.md`](docs/design.md).

| Role | Light | Dark |
|---|---|---|
| Background | `#F6EFE1` | `#141210` |
| Surface | `#FFFCF5` | `#1E1B17` |
| Ink | `#1D2A20` | `#F4ECDF` |
| Primary (pine / honey) | `#1F6B4F` | `#FFC15E` |
| Secondary (marigold / mint) | `#A55A16` | `#8FE0BD` |
| Tertiary (coral) | `#B23E4B` | `#FF9D7E` |
| Error | `#B3261E` | `#FFB4AB` |

- **Typography:** Bricolage Grotesque for display, Instrument Sans for UI and body, Geist Mono for numbers, sizes and paths — three OFL variable fonts bundled in the APK. Hero figures use Geist Mono at 46 sp; screen titles use Bricolage at 28 sp; body copy is 15–16 sp; captions 13 sp. All contrast pairs are measured and documented.
- **Category tones:** eight tones (Images, Videos, Audio, Documents, WhatsApp, Apps/APKs, Archives, Other), each with a fill, container and on-container ink so treemap cells and icon tiles stay legible in both themes. Color always pairs with an icon or label.
- **Components:** 28 dp cards, 20 dp info cards, 14 dp icon tiles, 56 dp pill buttons, a floating 64 dp pill navigation bar (Home · Explore · Clean · History) and edge-to-edge insets. Material 3 Expressive provides the theme, typography and spring motion scheme.
- **Motion:** standard springs for routine UI; expressive springs reserved for the scan-complete hero moment, treemap zoom and job success. Reduced motion falls back to crossfades.
- **Voice:** sentence case, verb-first buttons, numbers first, no "Oops", no exclamation marks, no "junk" or "boost". Errors say what failed and the next step; destructive actions state the consequence instead of asking "Are you sure?".

<p>
  <img src="docs/assets/icon.png" alt="Trunk app icon" width="112">
</p>

**Logo:** three fanned keepsake cards — mint and clay behind a sage-cream card with a negative-space T, mint folded corner and flat pine offset shadows. Brand artwork lives in [`docs/assets/`](docs/assets/).

## Privacy and safety

- **No `INTERNET` permission** and no network libraries, analytics or crash reporting.
- **Two permissions at most:** All Files Access (`MANAGE_EXTERNAL_STORAGE`) to read shared storage and manage files you explicitly select, plus optional Usage Access (`PACKAGE_USAGE_STATS`) used only by the App caches screen to read app storage sizes. Nothing is modified through Usage Access.
- **What a scan reads:** directory names and `lstat` metadata (name, logical and allocated size, timestamps, inode, link count, type), plus `StatFs` for free/total space. Nothing else.
- **What is never touched:** `Android/data`, `Android/obb`, `Android/sandbox`, `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`, the app's own directory, system partitions, and symlinks.
- **All analysis and processing stay on the device.** The index and content hashes live in the app's private database; previews, hashing, photo/audio/video compression, archiving and extraction run locally. Backup is disabled (`android:allowBackup="false"`).
- **Safety rails for every cleanup:** Trash on the same volume with a 7–60 day restore window (30 default, Undo on batch moves), verified originals (ZIP entry sizes, decoded WebP, FLAC track/duration, video duration) before replacements, protected folders, a recent-file guard (3 days default) that keeps fresh files out of cleanup pre-selection, WhatsApp backup databases locked from bulk actions, and MediaStore refreshes after every change.

Read the full [privacy notes](docs/privacy.md).

## Performance

The scan path is built for large phones: one syscall per entry, bounded queues, batched transactions, zero writes for unchanged files and index-only dashboard aggregates. Targets (to be confirmed by a measured device run, recorded in [`docs/benchmarks.md`](docs/benchmarks.md)):

| Metric | Target |
|---|---|
| Typical phone (20k–60k files), first scan | 1.5–6 s |
| 100k files, mid-range phone | ≤ 10 s |
| Rescan with no changes | Comparable walk time, zero file-row writes |
| Dashboard aggregates | < 50 ms |
| Release APK size | ~4.7 MB signed (R8; includes Media3 Transformer and ExifInterface) |

Capture your own numbers with `adb logcat -s AuditorBench` while scanning.

## Project layout

```text
app/src/main/java/dev/shreyas/storageauditor/
  core/         path normalization, exclusions, storage root
  model/        categories, sources, protection, trash/job/archive enums
  scan/         StatProvider, AndroidStatProvider, Classifier, ScanWalker,
                DirReconciler, RollupCalculator, ScanDatabaseWriter, ScanCoordinator, IndexRefresher
  data/         StatsRepository, SelectionBasket, AppPreferences, Room entities, DAOs, AppDatabase
  clean/        CleanAnalyzer (duplicate hashes, photo signatures), Similarity, CleanRepository
  archive/      ArchiveManager (ZIP create/verify/extract), Periods, OutputFolders
  jobs/         JobRunner, PhotoCompressor (WebP), FlacEncoder, VideoCompressor (Media3), VideoPresets
  trash/        TrashManager (move/restore/purge, protection, retention)
  permissions/  All Files Access intents
  ui/           AppRoot shell, theme, dashboard, browser, basket, history, settings, onboarding,
                clean (hub + reviews + duplicates + similar + WhatsApp + compression + period archives),
                treemap, archives, jobs, apps, sound
docs/           architecture, design, roadmap, privacy, testing, benchmarks, licenses, assets
DESIGN.md       design system source of truth
```

## Documentation

| Document | What's inside |
|---|---|
| [Architecture](docs/architecture.md) | System diagram, scan sequence, ER model, reconciliation rules, safety boundaries, accounting, module map |
| [Design](docs/design.md) | Why Trunk exists, goals, user flows, screen specs, safety/undo model, format research |
| [Design system](DESIGN.md) | Palette with measured contrast, category tones, type scale, spacing, components, motion, accessibility |
| [Roadmap](docs/roadmap.md) | What ships in each upcoming release |
| [Privacy](docs/privacy.md) | Permissions, what is read, what is never touched, local data |
| [Testing](docs/testing.md) | Unit and instrumented test suites, device QA checklist, known gaps |
| [Benchmarks](docs/benchmarks.md) | Device measurement template and capture commands |
| [Licenses](docs/licenses.md) | GPL-3.0, bundled OFL fonts, Apache-2.0 components |
| [Releases](docs/releases/v1.3.0.md) | Release notes for v1.3.0, including known limits |

## Roadmap at a glance

| Release | Focus |
|---|---|
| **v0.1** | Scan core, Room index, Home dashboard, permission flow, design system |
| **v0.2** | Explore browse/search, category & folder details, app-wide Basket, Trash + Undo, History ledger, fixed storage bar |
| **v0.3** | Thumbnails, video frames, preview, sorting, savings estimates, default output folder, basket Archive separated from Trash |
| **v1.0** | Clean hub (suggestions, duplicates, similar photos, WhatsApp files, App caches), Explore Map treemap, photo/audio/video compression with jobs, period ZIP archives, Archives viewer + extraction, protected folders, recent guard, retention, sound effects, live index refresh, animations and logo in the app |
| **v1.1** | Better burst/lookalike grouping (dHash + pHash), sharpness where detail should be + lighting + resolution scoring, named keeper reason, chosen/not-chosen visuals, **Blurry photos** review, richer previews |
| **v1.2** | Content-first compact screens: options, explanations and folder actions in ⓘ/filter/breakdown/preset bottom sheets, active filter chips only when used, one-line destination strips, contextual Select all shown / Deselect shown in the basket bar, compact Clean/WhatsApp/archive layouts |
| **v1.3** (now) | Parchment & Ember visual identity (light parchment/pine/amber/coral, dark ember charcoal/honey/mint/coral), fanned-card hero, painted canvas, editorial headings, paper-strip rows, ticket basket dock, APK/extension badges, protected-backup shields, duplicate basket fixed, Material You removed |

Details and acceptance notes: [`docs/roadmap.md`](docs/roadmap.md).

## Contributing

Issues and pull requests are welcome. Please read [`CONTRIBUTING.md`](CONTRIBUTING.md) first — Trunk stays offline, metadata-only and safety-first. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` before opening a PR.

## License

Trunk is released under the **GNU General Public License v3.0** (`GPL-3.0-only`) — see [`LICENSE`](LICENSE). You may use, study, share and modify it; any distributed copy or derivative must also be open source under the same license. It cannot be turned into closed-source or proprietary software.

Bundled fonts are under the SIL Open Font License 1.1; AndroidX, Kotlinx Coroutines and Material Symbols are used under Apache 2.0. Details in [`NOTICE`](NOTICE) and [`docs/licenses.md`](docs/licenses.md).

<p align="center"><sub>Trunk — Storage, accounted for.</sub></p>
