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
  <a href="https://github.com/BlackPool25/trunk/actions/workflows/android.yml"><img src="https://github.com/BlackPool25/trunk/actions/workflows/android.yml/badge.svg" alt="Android CI"></a>
</p>

**Trunk** is a fast, private, on-device storage auditor for Android. It shows where your phone's space really goes — by file type, folder and age — and makes it safe to reclaim space without losing the things that matter.

No account. No network permission. No root. No ads. Just your storage, accounted for.

> [!NOTE]
> **Status: v0.3.1 — scan core, Home, Explore, Basket, Trash, History, thumbnails, preview, sorting, savings estimates and Archive from the basket.** Tap any category or folder for an explanation and its contents, preview images and videos, sort lists, collect files from anywhere in an app-wide basket, see estimated savings, and archive selected basket files into verified ZIPs in your chosen default folder, or move items to a restorable Trash with Undo. The Clean tab, period archives, extraction and compression presets are still planned — see the [roadmap](docs/roadmap.md). Device benchmarks are recorded only from physical-phone runs.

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

| Area | Available now (v0.3.1) | Planned |
|---|---|---|
| Scanning | Parallel metadata-only walk (3–8 workers), exclusions, symlink skipping, read-error safety, cancellation, persistent Room index, incremental rescan | — |
| Classification | Images, videos, audio, documents, APKs, archives, other; `YYYYMM` age buckets; WhatsApp regular / Business / legacy folders, `Sent`, `.Statuses`, `.Thumbnails`, protected backups | More MIME sniffing and screenshot detection |
| Home | Free-space hero, fixed segmented storage bar, category breakdown, biggest folders, Everything-else accounting, scan progress, index stats | Reclaimable suggestions |
| Category & folder detail | Tap any category or folder: explanation, total size, share, count, largest file, date range, subfolders, paged files, thumbnails/preview, folder → Trash | Saved filters, protected folders |
| Preview & sorting | Image thumbnails, video frame posters with play badge, preview dialog (large preview, path, sizes, dates, dimensions/duration, estimate, basket toggle), sort by size/date/name | — |
| Explore | Search by name/path, category filter chips, largest-first paged file list | Rounded squarified treemap, breadcrumb zoom |
| Basket | App-wide selection across categories, folders and search; review, remove, clear; per-item and total savings estimates; **separate Archive and Trash actions** with their own confirm dialogs; verified ZIP archive to the default output folder; Trash with Undo | Period auto-archives, extraction, compression presets |
| Settings | Default output folder for archives and compressed files (stored locally) | Retention, recent guard, sound pack, wallpaper colors |
| Trash & History | Restorable Trash for files and folders, 30-day expiry, restore / purge / empty, reclaimed ledger, recent scans | Verified-originals purge, activity log |
| Clean | — | Duplicates, similar/burst photos with compare view, old WhatsApp media, hidden `.thumbnails` cleanup, large files/APKs/empty folders, orphan suggestions |
| Compress | — | Photos → WebP (EXIF preserved), WAV → FLAC (lossless, verified), video presets (HEVC/H.264, fit-under-size), period ZIP archives + extract |
| Apps & caches | — | Optional Usage Access per-app code/data/cache breakdown |
| Design | Calm Grove system, Material 3 Expressive theme, 3 bundled fonts, finished app icon, light/dark, floating pill navigation | Expressive hero motion, optional 3-sound pack, wallpaper-color toggle |

## Install

### Download the APK

Grab the latest APK from **[Releases](https://github.com/BlackPool25/trunk/releases)** — for v0.3.1: [`trunk-0.3.1.apk`](https://github.com/BlackPool25/trunk/releases/download/v0.3.1/trunk-0.3.1.apk) (3.3 MB, signed release build, SHA-256 in the release notes). Allow install from unknown sources, open Trunk and grant All Files Access.

### Build from source

**Requirements:** Android 11 (API 30) through Android 16 (API 36), arm64 or x86_64 device. Building requires JDK 17+ (21 tested) and the Android SDK with platform `android-37.2` and build-tools `36.0.0` (the Gradle wrapper fetches Gradle 9.6.0 and AGP 9.5.3 itself).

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

Trunk uses **Calm Grove**: warm sage paper, deep pine action, clay for reclaimable savings, soft rounded geometry, hairline outlines and precise mono figures. The full token set, component states and accessibility rules are in [`DESIGN.md`](DESIGN.md); the product flows and screen breakdowns are in [`docs/design.md`](docs/design.md).

| Role | Light | Dark |
|---|---|---|
| Background | `#F3F6F0` | `#0F1512` |
| Surface | `#FCFEFB` | `#16201A` |
| Ink | `#14201A` | `#E8F0E8` |
| Primary (pine) | `#1D6B4C` | `#8BD8B1` |
| Reclaim accent (clay) | `#B4501F` | `#FFB18F` |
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
- **Only one permission** is declared today: All Files Access (`MANAGE_EXTERNAL_STORAGE`) to read shared storage and manage files you explicitly select.
- **What a scan reads:** directory names and `lstat` metadata (name, logical and allocated size, timestamps, inode, link count, type), plus `StatFs` for free/total space. Nothing else.
- **What is never touched:** `Android/data`, `Android/obb`, `Android/sandbox`, `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`, the app's own directory, system partitions, and symlinks.
- **All data stays on the device.** The index lives in the app's private database and backup is disabled (`android:allowBackup="false"`).
- **Safety rails for cleanup (as features land):** Trash on the same volume with restore window, verified replacements, protected folders, a 7-day recent-file guard, WhatsApp backup databases locked from bulk actions, and MediaStore refreshes after every move.

Read the full [privacy notes](docs/privacy.md).

## Performance

The scan path is built for large phones: one syscall per entry, bounded queues, batched transactions, zero writes for unchanged files and index-only dashboard aggregates. Targets (to be confirmed by a measured device run, recorded in [`docs/benchmarks.md`](docs/benchmarks.md)):

| Metric | Target |
|---|---|
| Typical phone (20k–60k files), first scan | 1.5–6 s |
| 100k files, mid-range phone | ≤ 10 s |
| Rescan with no changes | Comparable walk time, zero file-row writes |
| Dashboard aggregates | < 50 ms |
| Release APK size | ~2.4 MB unsigned (R8) |

Capture your own numbers with `adb logcat -s AuditorBench` while scanning.

## Project layout

```text
app/src/main/java/dev/shreyas/storageauditor/
  core/         path normalization, exclusions, storage root
  model/        categories, sources, protection, trash/job/archive enums
  scan/         StatProvider, AndroidStatProvider, Classifier, ScanWalker,
                DirReconciler, RollupCalculator, ScanDatabaseWriter, ScanCoordinator
  data/         StatsRepository, Room entities, DAOs, AppDatabase
  permissions/  All Files Access intents
  ui/           AppRoot shell, onboarding, dashboard, formatting, theme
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
| [Releases](docs/releases/v0.3.1.md) | Release notes for v0.3.1 |

## Roadmap at a glance

| Release | Focus |
|---|---|
| **v0.1** | Scan core, Room index, Home dashboard, permission flow, design system |
| **v0.2** | Explore browse/search, category & folder details, app-wide Basket, Trash + Undo, History ledger, fixed storage bar |
| **v0.3** (now) | Thumbnails, video frame posters, file preview, sorting, savings estimates in Basket/Preview, default output folder setting, basket Archive + Trash separation |
| **v0.4** | Clean insights: duplicates, similar photos, WhatsApp screen, hidden caches, suggestions, Explore treemap |
| **v0.5** | Photo → WebP, WAV → FLAC, period ZIP archives + extract, persistent job service |
| **v0.6** | Video presets: Balanced, Save space, Fit under size |
| **v0.7** | Apps & caches, protected folders, more settings, hardening, device QA, release signing |

Details and acceptance notes: [`docs/roadmap.md`](docs/roadmap.md).

## Contributing

Issues and pull requests are welcome. Please read [`CONTRIBUTING.md`](CONTRIBUTING.md) first — Trunk stays offline, metadata-only and safety-first. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` before opening a PR.

## License

Trunk is released under the **GNU General Public License v3.0** (`GPL-3.0-only`) — see [`LICENSE`](LICENSE). You may use, study, share and modify it; any distributed copy or derivative must also be open source under the same license. It cannot be turned into closed-source or proprietary software.

Bundled fonts are under the SIL Open Font License 1.1; AndroidX, Kotlinx Coroutines and Material Symbols are used under Apache 2.0. Details in [`NOTICE`](NOTICE) and [`docs/licenses.md`](docs/licenses.md).

<p align="center"><sub>Trunk — Storage, accounted for.</sub></p>
