# Storage Auditor — Android Storage Audit & Cleanup App (Design)

- Date: 2026-12-25
- Status: Approved (v3) — implementation started; renamed **Trunk** (package stays `dev.shreyas.storageauditor`); visual system in `DESIGN.md`; Plan 1 (`docs/superpowers/plans/2026-12-25-foundation-scan-core.md`) implemented through M1 code
- Working name: **Trunk** — package `dev.shreyas.storageauditor`
- Project folder: `~/projects/android-storage-auditor`

## 1. Intent and why

The user wants a fast, trustworthy Android app that shows exactly where the phone's user storage is going, lets them filter and act on that breakdown, and makes it easy to reclaim space: find duplicates and near-duplicate/burst photos, clean old WhatsApp media by age, re-encode photos/videos (and lossless WAV→FLAC), archive old compressible files by time period into ZIPs, and clear large files, APKs, empty folders, hidden thumbnail caches, and leftover/orphan files. It must feel instantaneous on a large phone, use batching and parallel processing, keep a persistent SQLite index so rescans are incremental, and behave the same on friends' phones (sideloaded APK, Android 11–16). It must never touch Android system files or app-private data. Everything is on-device; no server, no network use.

Success: open app → grant one permission → full breakdown in seconds → drill into any category/source/date/folder → select waste → see honest estimated savings → run cleanup with undo → measured storage freed after trash purge. Works smoothly on a 128 GB+ phone with tens of thousands of files and is installable as an APK on other Android 11–16 phones.

## 2. Goals

1. Complete breakdown of shared storage: by category (images, videos, audio, documents, APKs, archives, other), by source (WhatsApp subfolders first-class), by age (date buckets), by folder (tree + treemap), by size range; all combinable as filters. Hidden/dot files and dirs are indexed and counted. An optional **Apps & caches** screen (Usage Access) breaks down per-app code/data/cache so the unaccounted remainder is explained honestly.
2. Fast scan: parallel batched directory traversal, one `lstat` per entry, bounded workers, batched SQLite writes, per-directory incremental reconciliation so unchanged files cost zero DB writes.
3. Persistent Room/SQLite index with indices covering every hot filter/sort/aggregate; rescan is incremental and crash-safe.
4. Cleanup actions:
   - Delete to an in-app trash on the same storage (files **or whole folders**) with restore window (default 30 days) and explicit purge.
   - Exact duplicate finder (size → 64 KB head/tail hash → full SHA-256, cached by size+mtime), plus an opt-in **similar/burst photo finder** (dHash grouping, swipe/zoom compare, keep-best heuristic) in v1.
   - Re-encode photos (JPEG/PNG/large WebP → lossy/lossless WebP, dimension cap, quality preset, EXIF preserved, before/after preview, verify before replace).
   - Re-encode videos (Media3 Transformer, hardware HEVC with H.264 fallback; presets Save space 720p, Balanced 1080p, **Fit under size**; skip HDR/10-bit; estimate savings first; abort if output isn't smaller).
   - **Lossless audio:** PCM WAV → FLAC (16-bit mono/stereo), verified by decoding back and comparing PCM; skip if not ≤ 85% of source.
   - WhatsApp media cleanup by age/type/subfolder (including `Sent`, `.Statuses`, `.Thumbnails`), clear "deleting here removes it from chats" warning, and WhatsApp backup DBs hard-blocked from all bulk/auto actions (single-file delete only behind an explicit hold-to-confirm).
   - Archive old files over a chosen time period into dated ZIPs: grouping picker Year (default) / Quarter / Month / Custom range; destination per job (next to source or `StorageAuditor/Archives`); default includes compressible types only with media opt-in + warning; verify ZIP then trash originals; in-app **Extract / Restore archive**.
   - Large files, leftover APKs, empty folders, **hidden thumbnail caches** (`.thumbnails`, `thumbdata*`), lightweight **orphan/leftover suggestions** (media folders of uninstalled packages, zero-byte files, stray APKs), and accessible visible caches.
   - **Safety extras:** user-defined protected folders; recent-file guard (files modified in the last 7 days never pre-selected).
   - **Storage history ledger:** free space at each scan, bytes actually reclaimed per purge, total freed since first scan, activity log.
5. Undo safety: nothing permanently deleted until trash purge; every replacement/archive verified; jobs persisted in Room and resumable after process death.
6. On-demand only: no background scans, no periodic work, no telemetry, no INTERNET permission.

## 3. Non-goals / anti-goals

- **Not** touching system files, `/data`, `/system`, `/proc`, `/storage/emulated/0/Android/data`, `Android/obb`, `Android/sandbox`, or app-private storage. Excluded from traversal and all mutations.
- **Not** Play Store distribution (sideload APK for user + friends), so no Play All-Files policy dance.
- **Not** root/Shizuku/ADB-dependent. Android/data etc. shown only as "not accessible" (no fake sizes).
- **Not** a background monitor/guardian; only a cancellable foreground scan and resumable cleanup jobs while a batch runs.
- **Not** a cloud/backup/transfer app, not a media player/gallery, not a general file manager.
- **Not** lossless-perfect archival of originals; compression is opt-in with preview and originals stay restorable from trash until purge.
- **Not** encoding AVIF/HEIC/JPEG XL; not re-encoding MP3/AAC/Opus/FLAC (only PCM WAV→FLAC); not 7z/zstd/RAR/password archives in v1 (see §7.20); no CSV/JSON report export in v1.
- **Not** managing other apps' trash bins (Google Photos bin, Files by Google trash, OEM recycle bins).
- **Not** scanning removable SD/USB volumes in v1 (primary shared storage only).
- Anti-goal: misleading numbers. Zipping JPEG/MP4 saves ~0; re-encoding WhatsApp thumbnails/voice notes saves ~0. Estimators show real expected bytes and hide no-op actions by default.

## 4. Constraints and platform facts (researched 2026-12-25)

| Topic | Fact | Consequence |
|---|---|---|
| Distribution | Sideload APK, Android 11–16 (API 30–36). | `minSdk 30`, `compileSdk/targetSdk 36`. |
| All Files Access | `MANAGE_EXTERNAL_STORAGE` + `Environment.isExternalStorageManager()`; grant via `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`. Grants full shared storage incl. `Android/media/com.whatsapp/...`. | Onboarding permission screen with Settings intent + fallback to App Info → Special access; handle revocation. |
| Protected dirs | `Android/data`, `Android/obb` not readable/writable by other apps on 11+ even with All Files Access; FUSE bypassed only for owner. | Skip, label "Not accessible". Overall used/free via `StatFs`; remainder = "Apps, system & protected data". |
| FUSE | Android 11+ routes `/storage/emulated/0` through FUSE (MediaProvider); AOSP tuned bulk ops for All-Files-access apps; sequential read ≈ MediaStore, random up to ~2× slower. Android 12+ FUSE passthrough reduces read/write overhead (kernel-dependent). | Scanning uses paths (need non-media + folder tree); MediaStore not source of truth. Hash/dedupe reads are sequential. |
| Per-file cost | `android.system.Os.lstat(path)` returns `StructStat` directly incl. `st_blocks`, `st_ino`, `st_dev`, `st_mode`, `st_size`, `st_mtime`, `st_nlink` in one syscall. | Walker: `File(dir).list()` names then `Os.lstat`; one syscall per entry; no symlink follow; alloc = `st_blocks*512` (fallback round-up if 0). Verify on device. |
| SQLite / Room | WAL + `synchronous=NORMAL` via framework; single DB instance; batch writes in transactions; no non-DB work in transactions; parameterized statements; `PRAGMA optimize`; no manual mmap. | Single Room singleton; WAL; chunks ~1,000 rows in `withTransaction` on one writer; covering indices; `PRAGMA optimize` after scans. |
| Media3 Transformer | Hardware `MediaCodec` transcode; `setVideoMimeType` (H.264/H.265), `DefaultEncoderFactory` with `VideoEncoderSettings` (bitrate, bitrateMode/profile/etc.; no fallback for incompatible settings) and `AudioEncoderSettings`; `setEnableFallback(true)`; progress/cancel; MP4 output. Pin exact API at scaffold time. | Video engine = Media3 Transformer only. No ffmpeg-kit (retired 2025). |
| MediaCodec quality floor | Since Android 12, video encoders enforce a **minimum quality floor in VBR** (not in CBR) for larger resolutions. | "Fit under size" uses CBR + resolution ladder + retry; not VBR. |
| Images | `ImageDecoder` (API 28+): applies EXIF orientation on decode, `setTargetSize` downsamples in decoder, default allocator HARDWARE → request `ALLOCATOR_SOFTWARE`. `Bitmap.compress(WEBP_LOSSY/WEBP_LOSSLESS)` (API 30+). No platform AVIF/HEIC/JXL encoder. `androidx.exifinterface` saves attributes on JPEG/PNG/WebP. | Photo engine = ImageDecoder → Bitmap → WebP + EXIF copy + verify. |
| Image format research | Lossy WebP 25–34% smaller than JPEG equivalent quality, encode 2–3× slower; lossless WebP ~26% smaller than PNG. AVIF 20–50% smaller than WebP but slow encode, rare hardware encode, no decode on Android 11. | WebP default; AJVIF skipped; PNG screenshots → lossless WebP. |
| Video codec research | HEVC targets ~50% bitrate at H.264 quality in ideal tests; real hardware-encoder gains lower and phone-dependent. AV1 hardware encode only newest flagships (Pixel 10, 2025), poor compatibility. | HEVC if hardware encoder exists else H.264; AV1 skipped. |
| Audio / FLAC | Android platform has FLAC **decoder** (MediaCodec `audio/flac`) but no platform FLAC encoder. Pure-Java encoder available (`com.github.axet:java-flac-encoder`, LGPL-2.1); FLAC ≈ 50–70% of WAV size; WAV in ZIP/DEFLATE similar but FLAC plays directly. | WAV→FLAC via pure-Java encoder, single worker, verified by decoding FLAC (platform MediaCodec) and comparing PCM with source WAV; skip exotic WAV (non-16-bit, >2 ch, >48 kHz). |
| Hashing | SHA-256 hardware-accelerated on ARMv8, zero deps; XXH3/BLAKE3 need native deps. | SHA-256 only on candidate subsets; cache head+full hash by size+mtime. |
| Trash | Rename within same FUSE mount is atomic; app-private external dir (`Android/data/<pkg>`) is a bypassed separate mount. | Trash at `/storage/emulated/0/Android/media/<pkg>/.trash/` (same mount, hidden, app-owned) → rename works; EXDEV fallback copy+fsync+verify+delete if free space allows else abort. |
| MediaStore freshness | File-API moves/deletes leave MediaStore stale; `MediaScannerConnection.scanFile` refreshes/removes entries. | Call scanFile on old+new paths after every move/delete/replace/restore/purge. |
| Foreground limits | Android 15+ caps `dataSync` (and `mediaProcessing`) FGS at 6 h per 24 h; Android 16 restricts boot-start FGS. | Batch jobs use one `dataSync` FGS only while user-started; per-item persistence; resumable; never boot-start. |
| Usage stats / apps | `StorageStatsManager.queryStatsForUid/queryStatsForPackage` reports app code/data/cache bytes; needs Usage Access special permission (`PACKAGE_USAGE_STATS` appop). Package visibility on 11+ needs `QUERY_ALL_PACKAGES` to list all installed apps (fine for sideload). | Optional Apps & caches screen; "Open app info" button for clearing cache in system Settings. |
| Hidden thumbnails | `DCIM/.thumbnails` (thumbdata files, JPEG thumbs) grows large, survives deletion of originals, rebuilds automatically; forensic/privacy concern. | Suggestion card; trash-delete (regenerates); safe. |
| ZIP / archive formats | ZIP/DEFLATE level 6 is speed/ratio sweet spot (level 9 saves ~0.25–3% for 25%+ more CPU); STORED for already-compressed; ZIP64 automatic >4 GB/65,535 entries; 7z/tar.zst ~25–27% smaller on compressible corpora but need extra native libs and recipient tools. WAV deflates ~50–60%. | ZIP only in v1; DEFLATE 6 for compressible, STORED otherwise; verify before trashing originals. |
| Testing setup | PC: SDK `~/Android/Sdk` (platforms 33–37, build-tools 34/36), Java 21, Gradle 8.12, adb 1.0.41, no device attached, no AVD images. | No SDK install needed; need user's phone via USB for real-device verification; can create AVD if needed. |

## 5. Decisions

From the user (multiple-choice Q&A):
- Distribution: APK sideload for self + friends. Access: shared storage only; no root/Shizuku. Android 11–16. Build/test via phone on this PC.
- On-demand cleanup tool (not background guardian). Stack: Kotlin + Compose. Scanning core: file-walk indexer + Room.
- v1 features: duplicate finder, photo+video re-encode, WhatsApp cleanup by age, ZIP archives by date, large files/APKs/caches, plus all listed "all of the above".
- Compression: re-encode for real savings + dated archives (ZIP only where it shrinks). Safety: app trash + restore window; originals kept until verified/purged.
- Chat apps: WhatsApp only (first-class). 
- Builder-check answers: folder-level trash supported; empty folders go to trash (no rmdir before purge); WhatsApp backup DBs hard-blocked in bulk, single-file delete only via explicit hold-to-confirm; dotfiles indexed; WhatsApp Business (`com.whatsapp.w4b`) + legacy `/WhatsApp` included; lightweight orphan detection in v1; OEM-generic.
- Research follow-ups: Apps & caches screen (Usage Access) in v1; `.thumbnails`/`thumbdata` cleanup in v1; full similar/burst photo compare UI in v1; video presets Save space + Balanced + Fit under size in v1; protected folders + 7-day recent guard in v1; storage history/savings ledger in v1; CSV/JSON export NOT in v1.
- Compression/archive follow-ups: archive grouping default Year (picker offers Year/Quarter/Month/Custom); destination choice per job; ZIP only; default compressible-only with media opt-in; prompt to purge verified originals when space is tight; **WAV→FLAC included in v1**.

My calls (call out if you disagree):
- Package `dev.shreyas.storageauditor`, app name **Trunk** ("Storage, accounted for."), minSdk 30 / targetSdk 36 / compileSdk 37.2 (required by Compose BOM 2026.12.00).
- Visual design (2026-12-25, see `DESIGN.md`): Calm Grove direction (sage paper, deep pine, clay reclaim accent); Material 3 Expressive theme (material3 1.5.0, standard motion for routine, expressive spring for hero moments); bundled OFL fonts Bricolage Grotesque (display) + Instrument Sans (UI) + Geist Mono (data); 4-tab floating pill nav (Home · Explore · Clean · History); rounded squarified treemap as Explore hero (Plan 2); optional 3-sound pack (off by default) with haptics; all buttons pill/rounded; fixed brand palette by default (optional wallpaper-colors toggle later). Mockup image generation was skipped by user decision (image quota failure); DESIGN.md tokens/layout are the contract.
- Trash at `Android/media/<pkg>/.trash` + JSONL sidecar index; default retention 30 days; purge expired on app open (auto-purge ON) + explicit buttons.
- No INTERNET permission; no analytics; no network deps.
- Video presets: Balanced = cap 1080p, HEVC if HW encoder else H.264, ~0.06 bits/pixel (HEVC) / ~0.09 (H.264) × fps clamped, audio AAC 128k, skip unless predicted savings ≥ 25%; Save space = 720p same formula; Fit under size = CBR targeted at size (16 MB/50 MB/custom) with resolution ladder and 1 retry at 0.85×.
- Photo default: lossy WebP q80, long edge cap 2560 px, skip if output > 85% of source; PNG screenshots → lossless WebP; skip animated/HEIC/HDR/Ultra-HDR/MPO in v1.
- Archive: ZIP/DEFLATE 6 with STORED for incompressible; entry paths relative to source folder; manifest inside; destination either same folder or `StorageAuditor/Archives/...` per job choice; default Year grouping; compressible-only default; verify central directory + entry count/sizes; then move originals to trash; archives list supports extract/restore.
- Duplicate default keep rule (exact): prefer non-WhatsApp path, then oldest mtime, then shortest path. Similar photos: default keep = highest resolution, then largest size, then highest sharpness (variance of Laplacian on 64×64 gray downsample); user overrides.
- Search: `LIKE` with debounce (no FTS in v1); prefix queries use path/name index.
- UI: single Activity + Compose; lightweight custom thumbnail cache (no Coil → no hidden network stack); video thumbnails placeholder in v1.
- Job runner: custom persistent Room job queue + one `dataSync` FGS; no WorkManager.
- Permissions: `MANAGE_EXTERNAL_STORAGE`, `POST_NOTIFICATIONS`, optional `PACKAGE_USAGE_STATS` (special, via Usage access settings), `QUERY_ALL_PACKAGES`. No INTERNET.
- Milestones M0–M6 (section 10).

## 6. Considered approaches

- **A. File-walk indexer + Room (chosen).** Parallel traversal with `Os.lstat`, persistent Room index, per-directory incremental reconciliation, all on-device. Most complete and predictable across OEMs; covers non-media, archives, empty dirs, WhatsApp; no MediaStore gaps.
- **B. MediaStore-first with walker fallback (rejected).** Faster on huge media libraries, EXIF free, but OEM MediaStore variance, misses non-media/hidden items, dedupe still reads files.
- **C. App + PC/ADB worker for heavy compression (rejected).** Not standalone on friends' phones.
- **ffmpeg-kit fork (dropped).** Retired Jan 2025, binaries removed, heavy APK/GPL baggage; Media3 covers transcode.

## 7. System design (the how)

### 7.1 Components (single app module, small packages, each file < ~250 LOC)

```
data/       Room DB, entities, DAOs, repositories, AppSettings (DataStore)
scan/       StorageWalker, EntryStat, Classifier, ScanCoordinator, DirReconciler, ScanProgress
query/      BreakdownQueries, FileBrowserQueries, FolderTreeQueries
dedupe/     DupPlanner, HeadHasher, FullHasher, HashCache, SimilarImageScanner
optimize/   ImageCompressor, VideoTranscoder, WavToFlacEncoder, ArchiveBuilder, ArchiveExtractor,
            SavingsEstimator, Verify
apps/       UsageStatsRepository (optional Usage Access), InstalledAppsProbe (orphans)
jobs/       JobQueue (Room), JobRunner, ForegroundJobService, BatteryThermalGate
trash/      TrashStore, TrashManager, TrashIndex
files/      FileOps (guarded rename/copy/delete), SafePaths, MediaStoreRefresh
ui/         Compose screens + view models: Onboarding, Dashboard, Treemap, Browse, Filters,
            Duplicates, SimilarCompare, Optimize, Archive, WhatsApp, Apps, Trash, History, Jobs, Settings
```

### 7.2 Safety model (every mutation)

- Allowed root: primary shared storage (`Environment.getExternalStorageDirectory()`), resolved once. Everything scanned/mutated must be under it.
- Excluded/protected relative paths: `Android/data`, `Android/obb`, `Android/sandbox`, `Android/media/<own pkg>`, `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`. Own trash excluded from index/totals.
- User-defined **protected folders** (DataStore list, e.g. `DCIM/Camera`, `Documents`): suggested actions never preselect files under them; bulk "select all in filter" skips them; single-item manual action still allowed after confirm.
- **Recent guard:** files with `mtime` newer than 7 days (configurable 0/7/30) are never pre-selected by suggestions/bulk select-all; manual single-item action allowed.
- **WhatsApp backup guard:** files under `WhatsApp/Databases` or named `msgstore*.crypt*` are `protectedKind = WHATSAPP_BACKUP`: excluded from all bulk selection, duplicate cleanup, archive/compress plans. Only a detail-screen hold-to-delete single-file action with warning can trash one.
- One guard function `SafePaths.isMutable(path)`: canonical parent check, under allowed root, not in protected set, not an ancestor of root, no symlink final component. All rename/delete/copy via `FileOps` asserting guard; typed errors.
- Symlinks never followed or mutated.
- Only primary volume scanned (removable SD/USB later).
- Storage accounting: `StatFs(root)` total/available; user file allocated = `sum(files.alloc)`; "Apps, system & protected" = remainder (labelled, explained by optional Apps screen); trash bytes shown separately (inside used) with its own card.

### 7.3 Scan engine

**Traversal (parallel, batched):**
1. Root seeded as first folder snapshot. Fixed pool `scanWorkers = min(8, max(3, cores))` pulls directories from bounded work queue (~256). Each worker: `File(dir).list()` names → `Os.lstat(dir/name)` per entry (one syscall; `st_mode` link check; skip symlinks/non-regular; skip excluded child names). One snapshot per directory (its name list is the memory bound; partial chunking deferred unless device memory measurements show pressure). Snapshot entries: `(name, size, alloc, mtime, ctime, ino, nlink, mode)` + subdirectory names.
2. Worker sends snapshot to bounded channel (~32) BEFORE enqueueing subdirectories (parent-before-child in DB writer).
3. Classification is pure, name/path only: lowercase extension → `category`, `isCompressible`, coarse mime; `source` from path (WhatsApp variants below); `month` bucket `YYYYMM`; age from mtime.
   - WhatsApp sources: `WHATSAPP_IMAGE`, `WHATSAPP_VIDEO`, `WHATSAPP_VOICE`, `WHATSAPP_AUDIO`, `WHATSAPP_DOC`, `WHATSAPP_STICKER`, `WHATSAPP_STATUS`, `WHATSAPP_GIF`, `WHATSAPP_OTHER`, plus subfolder markers stored in `subSource`: `SENT`, `STATUSES` (`.Statuses`), `THUMBNAILS` (`.Thumbnails`), and `WHATSAPP_BACKUP` (Databases/msgstore). Root patterns: `Android/media/com.whatsapp/WhatsApp/Media/...`, `Android/media/com.whatsapp.w4b/WhatsApp Business/Media/...` (Business variants), legacy `/WhatsApp/Media/...`. Clone/multi-user packages out of scope.
4. Progress emitted ~every 150 ms (dirs, files, bytes, current path); cooperative cancellation checked per directory and batch.

**DB writer (single coroutine):**
- Receives snapshots parent-before-child. Batches of ≤ 64 dirs / ≤ 2,000 entries in one Room `withTransaction`:
  - Upsert folder row (path, parent_id, name).
  - Load existing direct children in one indexed query `(id, name, kind, size, alloc, mtime, category, source, subSource)`.
  - Pure `DirReconciler.diff`: new → batched INSERT; changed → UPDATE; unchanged → no write; missing file → DELETE row (+ cascade hashes/signatures); missing folder → recursive subtree DELETE by `parent_id` (recursive CTE) + hashes.
  - Empty dirs tracked as `folders.kind=DIR, direct_file_count=0` so they can be suggested later.
- Unchanged files/folders produce **zero writes**.
- Scan completion transaction: compute rollups `SELECT folder_id, SUM(alloc), COUNT(*) FROM files GROUP BY folder_id` → bottom-up rollup into `folders.alloc`, `own_alloc`, `file_count`; batch-update only changed folder rows; `PRAGMA optimize`; write `scans` row incl. `free_bytes`/`total_bytes` from `StatFs`; append history event.
- Cancel/crash mid-scan: completed directory transactions remain; `scans.complete=false`; no destructive "delete unseen" pass, so partial scans never wipe valid rows. Next scan reconciles again.

**What scan does NOT do:** no file opens/reads, no hashing, no EXIF, no MediaMetadataRetriever, no thumbnails, no MediaStore query. Only directory listings + one `lstat` per entry + extension/path lookups + batched DB writes for changed rows.

**Cost expectations** (to measure on device in M1, recorded in `docs/benchmarks.md`):
- Per file cost: ~1 FUSE `lstat` + small string ops. DB write only for new/changed rows (~50k+ rows/s batched vs walk ~10k–40k files/s expected).
- Typical phone (20k–60k files): first scan ~1.5–6 s; rescan ~1–4 s (same stat walk required to detect changes, near-zero DB writes).
- 100k files: ~4–10 s mid-range; low-end/250k+ files: ~15–30 s with progress + cancel.
- Aggregate queries < ~50 ms; treemap data < ~100 ms. Targets, not guarantees; tuned after measurement.
- Memory: bounded queues/channels; DB page cache small; large directories chunked.

### 7.4 Database schema (Room, version 1)

All sizes `Long` bytes (`alloc` = allocated bytes, `size` = logical). Indices designed for the hot queries (covering where useful). The implemented schema v1 is defined by the entities in Plan 1 (`docs/superpowers/plans/2026-12-25-foundation-scan-core.md`, Task 6), which is the source of truth: relative to the draft list below it drops the unused `folders.kind` and all `last_seen_scan` columns, and enum fields are stored as their names via Room's built-in enum conversion.

- `folders`: `id PK`, `parent_id` (indexed), `path UNIQUE`, `name`, `kind` (DIR), `alloc`, `own_alloc`, `file_count`, `direct_file_count`, `child_dir_count`, `protected`, `last_seen_scan`. Indices: `(parent_id)`, `(alloc)`.
- `files`: `id PK`, `folder_id` (indexed), `name`, `path UNIQUE`, `size`, `alloc`, `mtime`, `ctime`, `inode`, `category`, `ext`, `source`, `sub_source`, `compressible`, `protected_kind` (0 none, 1 WHATSAPP_BACKUP, 2 user-protected-folder, 3 system-reserved), `month` (Int YYYYMM), `meta` (nullable short text), `last_seen_scan`.
  - indices: `(category, alloc)`, `(source, mtime, alloc)`, `(month, category, alloc)`, `(size)`, `(folder_id, alloc)`, `(compressible, mtime)`, `(name)`.
- `hashes`: `file_id PK (FK files cascade)`, `algo`, `size`, `mtime`, `head_len`, `head_hash BLOB(32)`, `full_hash BLOB(32)`, `head_at`, `full_at`. Valid iff `files.size`+`mtime` unchanged.
- `image_signatures`: `file_id PK`, `size`, `mtime`, `dhash` (Long), `sharpness` (Double), `width`, `height`, `scan_batch`.
- `trash`: `id PK`, `kind` (FILE|FOLDER), `original_path`, `trashed_path UNIQUE`, `name`, `size` (recursive alloc for folders), `item_count`, `category`, `deleted_at`, `expires_at`, `origin` (USER/JOB/REPLACE/ARCHIVE/AUTO), `origin_job_id`, `verified_replace` (bool), `restored_at` nullable. Folder trash keeps the tree under `.trash/<uuid>/tree/...`; restore moves whole tree back.
- `jobs`: `id PK`, `type` (DELETE, COMPRESS_IMAGES, COMPRESS_WAV_FLAC, TRANSCODE_VIDEOS, ARCHIVE, EXTRACT_ARCHIVE, PURGE_TRASH, PURGE_VERIFIED), `state` (PLANNED, RUNNING, PAUSED, DONE, FAILED, CANCELLED), `created_at`, `started_at`, `finished_at`, `bytes_before`, `bytes_after`, `items_total`, `items_done`, `params` (JSON-ish text e.g. presets, grouping, destination), `note`.
- `job_items`: `id PK`, `job_id` (indexed), `kind` (FILE|FOLDER), `file_id` nullable, `src_path`, `tmp_path`, `dst_path`, `state`, `bytes_before`, `bytes_after`, `error`, `meta` (e.g. period key, archive id).
- `archives`: `id PK`, `zip_path UNIQUE`, `source_root`, `period_start`, `period_end`, `period_granularity` (YEAR|QUARTER|MONTH|CUSTOM), `entry_count`, `source_bytes`, `zip_bytes`, `created_at`, `job_id`, `verified`.
- `reclaims`: `id PK`, `ts`, `bytes`, `kind` (TRASH_PURGE, VERIFIED_ORIGINALS_PURGE, ARCHIVE_SAVED?, REENCODE_SAVED?), `job_id` nullable, `note`. (Bytes recorded as actually freed on purge; savings ledger sums these.)
- `scans`: `id PK`, `started_at`, `finished_at`, `files`, `dirs`, `bytes`, `free_bytes`, `total_bytes`, `workers`, `duration_ms`, `complete`.

**Pragmas/config:** WAL + `synchronous=NORMAL` via framework defaults; single Room singleton; writer serialized (`Dispatchers.IO.limitedParallelism(1)`); readers use Room pool; chunks of 1,000 rows; no manual mmap; `PRAGMA optimize` after scans; manual "Compact index" checks `freelist_count*page_size` then optional `VACUUM`.

### 7.5 Query & aggregation layer

- Dashboard: `GROUP BY category`, `GROUP BY source/sub_source`, `GROUP BY month` on covering indices; top folders via `folders ORDER BY alloc DESC LIMIT n`; storage bar from `StatFs` + sum(alloc) + trash bytes.
- Browse/filter: WHERE from category multi, source/sub_source multi, age presets/date range, size min/max, folder subtree (`folders.path` prefix → folder ids), compressible flag, exclude protected-kind; ORDER BY size/date/name; Paging 3 page 60; summary query for count/sum. Selection planner applies protected-folder + recent guard + WhatsApp-backup guard.
- Search: prefix via `(name)` index; substring `LIKE '%q%'` debounced 250 ms `LIMIT 200`.
- Treemap: top-N children query per subtree; squarified layout computed off main thread; custom Canvas draw; tap zoom; back out.
- Suggestions computed in SQL/repo: hidden thumbnails (`.thumbnails` dirs, `thumbdata*` files), empty folders, large files, APKs, old WhatsApp media (age buckets + source), orphan candidates, old compressible files, duplicate summary, compressible photos/videos summary. All suggestion cards are review-first; nothing auto-selected without user tap, guards applied.

### 7.6 Duplicate engine

1. SQL candidates: `SELECT size, COUNT(*) c FROM files WHERE size >= :minSize GROUP BY size HAVING c > 1` (`(size)` index; default minSize 64 KB; zero-byte files listed separately).
2. Head hash: read first 64 KiB + last 64 KiB → SHA-256; cache in `hashes` keyed size+mtime; parallelism 2 (IO-bound).
3. Full hash: stream file 256 KiB buffer (no mmap) → SHA-256; parallel 2; group by (size, full_hash); ≥2 files per group.
4. Exact-duplicate default keep selection as §5; user overrides; "Trash N-1 duplicates" job (journaled trash moves).
5. Similar/burst photos (opt-in separate scan): scope picker (e.g. DCIM/Camera, Pictures, WhatsApp Images); decode 9×8 center-scaled thumb → 64-bit dHash + 64×64 gray Laplacian-variance sharpness + width/height; store in `image_signatures`; bucket by 16-bit dHash prefix, pair if Hamming ≤ 6; group UI + **swipe/zoom compare view** (pinch zoom, swipe between group members, before-delete preview), keep-best preselection (resolution → size → sharpness); never auto-runs during scan; uses `ALLOCATOR_SOFTWARE` software decode of sampled size only (low memory); skip animated/HDR/unsupported.
6. Cache validity: invalid when size/mtime change; cascade delete with file rows; orphan signature cleanup after scans.

### 7.7 Photo re-encode

- Eligibility: JPEG/JPG/PNG (and large WebP when quality lowering yields savings), readable; skip: GIF/animated WebP, HEIC/AVIF/JXL, Ultra HDR/MPO (detect XMP `hdrgm`/MPF markers in header), non-sRGB ICC (unless user opts in), files already below quality/size thresholds, tiny images (< 1280 px long edge optional skip).
- Presets: default lossy WebP q80, long edge cap 2560 px (`setTargetSize` preserving aspect, never upscale); PNG screenshots (path contains `Screenshots`/`Screenshot_`) default `WEBP_LOSSLESS`; quality slider 60–95; "cap resolution" toggle; before/after compare preview in result rows/detail (load both bitmaps at thumbnail size side by side or slider).
- Pipeline per item:
  1. Read EXIF map via `ExifInterface` (~20 tags: DateTimeOriginal, DateTime, OffsetTime*, Make, Model, LensModel, FNumber, ExposureTime, ISO, FocalLength, ImageDescription, UserComment, GPS*, Orientation→NORMAL).
  2. `ImageDecoder.decodeBitmap`: `setAllocator(SOFTWARE)`; `setTargetSize`/`setTargetSampleSize` if capping.
  3. Encode to temp `...webp.tmp` in SAME folder: `bitmap.compress(WEBP_LOSSY, quality, out)`; recycle bitmap.
  4. Copy EXIF to temp via `ExifInterface(tmp)` and set Orientation NORMAL; failure → abort item.
  5. Verify: bounds/format check (WebP, expected dimensions); `tmpBytes <= 0.85 × srcBytes` (threshold configurable); optional quick decode sample.
  6. Replace: src → trash (record trash row, `verified_replace`), tmp → `sameName.webp` (conflict → abort/restore), MediaStore refresh old+new, update DB + invalidate hashes, record result bytes.
  7. Failure/cancel mid-item: delete temp; if src in trash restore; item FAILED with reason.
- Concurrency: `min(2, max(1, cores/2))` workers, memory-capped (≤ 1 decode per ~64 MB memoryClass heuristic).

### 7.8 Video transcode

- Planning (lazy per file): `MediaMetadataRetriever` → duration, W/H, rotation, fps, bitrate (or size×8/duration), codec/MIME, audio presence/info. Skip: HDR/10-bit (HLG/PQ, High10/Main10), Dolby Vision, unsupported containers, < 5 MB, < 5 s, fps > 60, already low bitrate relative to target.
- Presets (target settings via Media3 `DefaultEncoderFactory` + `VideoEncoderSettings`/`AudioEncoderSettings`; exact API verified at scaffold):
  - **Balanced**: cap long edge 1080 (downscale only if larger, via Media3 effects/Presentation scaling); HEVC (`video/hevc`) if hardware encoder exists & supports size/bitrate else H.264 (`video/avc`); video bitrate = `width×height×fps×0.06` (HEVC) or `×0.09` (H.264), clamped 800 kbps–6 Mbps; audio AAC ~128 kbps (mono stays mono).
  - **Save space**: 720p, same formula.
  - **Fit under size**: target 16 MB / 50 MB / custom; total bitrate = `(targetBytes×8×0.98)/durationSec − audioBitrate`; if below sensible floor for chosen resolution, drop resolution ladder 1080p→720p→480p (portrait equivalent on long edge); use **CBR** (bitrateMode CBR) because VBR has the Android 12+ minimum quality floor; transcode; if final size still > target, retry once at 0.85× bitrate; if still over, fail with message (original untouched).
  - Savings estimate per preset = `(videoBitrate+audioBitrate)×duration/8×1.05`; Savings presets proceed only if estimate ≤ 75% of source (≥ 25% savings); target-size preset proceeds if target < source × 0.9.
- Pipeline per item:
  1. Pre-checks: free space ≥ estimatedOutput + safety (≥ 300 MB or 2× estimated) else refuse/wait with message; battery ≥ 20% or charging (else ≥ 30% if on battery); thermal < SEVERE (pause job on SEVERE).
  2. Transcode to temp next to source via Transformer with encoder factory settings, `setEnableFallback(true)`; progress every 500 ms; abort early if `tmp.length() > src.alloc × 0.9` (for savings presets).
  3. Verify: duration within ±2% (≥ ±100 ms), video + expected audio track present, dimensions within cap; fail → delete temp.
  4. Replace: src → trash (`verified_replace`), temp → `sameName.mp4` (conflict → abort/restore), MediaStore refresh, DB update, record bytes.
- Orchestration: one video at a time; yield between items for cancel/pause/thermal/battery checks; result screen shows estimated vs actual saved, before/after size.

### 7.9 Archive builder + extractor (ZIP, time-period archives)

- **Planning UI:** scope = folder subtree / category / source / WhatsApp docs / old files; period controls with **granularity Year (default) / Quarter / Month / Custom range** and period picker derived from file `mtime` (default) or photo EXIF DateTaken for photos only (option; read lazily on selected photos). Preview groups selected files by `(source root folder × period)`; shows per-group estimated ZIP size using ratios (text/log/csv/json/xml/svg ≈ 0.25–0.4 of source; pdf ≈ 0.85–0.95; docx/xlsx/pptx/epub/apk/zip/rar/7z/jpg/png/webp/mp4/mp3/aac/ogg/flac ≈ 1.0) and total headroom required. **Default contents = compressible types only**; user may include already-compressed media after seeing "saves ~0, grouping only" warning. Default excluded: WhatsApp backup DBs, protected folders (opt-in per job only), recent files (guard) unless explicitly chosen.
- **Destination choice per job:** (a) same folder as source files, or (b) `StorageAuditor/Archives/<relative source folder>/`; remembered per screen. File naming: `<sourceFolder>_<YYYY>.zip` (quarter `_YYYY-Qn`, month `_YYYY-MM`, custom `_<start>_to_<end>`), dedupe with `-part2` suffix if exists. Entry paths relative to the source folder (folder structure preserved); include a manifest entry `_auditor_manifest.json` (relative path, size, mtime, original absolute path) for restoration/inspection.
- **Space preflight:** estimated zip total + temp overhead must fit in free bytes (with 256 MB margin). Near-full phone → warn that archiving needs temp space and suggest purge/re-encode/delete first. Trashing originals frees nothing until purge.
- **Build (per group):** write `<name>.zip.tmp` in destination, then atomic rename. `ZipOutputStream` 64 KiB buffer; DEFLATED level 6 for `compressible`, STORED otherwise; preserve `lastModifiedTime`; sanitize entry names (no `..`, leading `/`, NUL); UTF-8 names; ZIP64 automatic. Progress per entry; cancel between entries; any failure deletes `.tmp`, originals untouched (partial archives never left at final name).
- **Verify:** reopen with `ZipFile`; entry count == planned; sum of entry sizes == source sizes; manifest parses; central directory intact; optional "Deep verify" streams entries (CRC check) for small archives. Only after verification: rename temp → final, insert `archives` row, then create job moving all originals → trash (journaled). Job bounds: stop before starting a new group if free space would drop below margin.
- **Archives screen / Extract-restore:** list archives (period, source folder, entry count, source bytes → zip bytes); actions: Extract… (destination: original paths if missing, or chosen folder inside allowed root), Delete archive to trash. Extraction uses `ZipFile` with zip-slip guard (`canonicalPath` stays under target root), skips existing files (reports), writes via temp+rename, verifies CRC during extraction (ZipFile input stream throws on bad CRC), refreshes MediaStore, rescans touched folders / next scan. Extraction requires free space ≥ uncompressed bytes of selected entries; preflight warns.
- **Expected savings honesty:** ZIP helps documents/text/WAV/PDF; media (JPEG/MP4/etc.) barely compresses (STORED); UI steers media to delete/re-encode instead.

### 7.10 WAV → FLAC (lossless)

- Eligibility: `.wav` RIFF/WAVE PCM, 16-bit, mono/stereo, 8–48 kHz; skip float/24-bit/multichannel/exotic → reported why. (Platform Android has no FLAC encoder.)
- Encoder: pure-Java FLAC encoder (`com.github.axet:java-flac-encoder` 0.3.8, LGPL-2.1, source in Maven Central; no native libs, 16KB-page-safe). Single worker per job; bounded memory streaming. Acceptable speed for typical voice recordings/music WAVs; if too slow on a file, user can cancel (job resumable/cancellable).
- Pipeline: read WAV header (sample rate, channels, bits, data offset/size) → encode to `<name>.flac.tmp` in same folder (block size default, compression level default/5) → verify losslessly by decoding the temp FLAC through platform `MediaExtractor` + `MediaCodec` (`audio/flac`) to PCM and comparing SHA-256 of PCM bytes + frame count with the source WAV `data` payload (handle PCM encoding endianness/float output conversion) → require `flacBytes <= 0.85 × wavBytes` → replace: source WAV → trash (`verified_replace`), temp → `<name>.flac` (conflict → abort/restore), MediaStore refresh, DB update, record savings. Failure restores original.
- Shown in Optimize as "Lossless audio (WAV→FLAC)" with count/bytes estimate (FLAC ≈ 50–70% of WAV). FLAC files are STORED in archives.

### 7.11 Trash, jobs, undo, free-space flow

- **Trash store:** `/storage/emulated/0/Android/media/<pkg>/.trash/`; per item dir `.trash/<uuid>/` with original basename for files, or `tree/<basename>/...` for folders; append JSONL `.trash/index.jsonl` with `{id, kind, originalPath, trashedPath, size, itemCount, deletedAt, expiresAt, origin}` so entries are recoverable even if app data is cleared; `.nomedia` files.
- **Operations:** `moveToTrash(path)` validates guard, `File.renameTo` (fallback copy+fsync+length verify+delete when free ≥ size + 100 MB else typed error), inserts row(s), MediaStore refresh for old path. Folder trash = one atomic directory rename (no count limit; whole tree preserved). `restore(id)`: create parent dirs (guard-checked), rename back; conflict → ` (restored)` suffix; refresh MediaStore. `purge(id)` / `purgeExpired()` / `emptyTrash()`: verify path is inside trash root before delete; delete rows; insert `reclaims` row with bytes; refresh MediaStore.
- **Verified originals flow:** re-encode/archive originals land in trash with `verified_replace=true`; job completion shows "Original files are in Trash (X MB). Purge verified originals to actually free space" with one-tap **Purge verified originals**; also auto-offered when free space was low pre-job. Default: they stay restorable until user purges or 30-day auto-purge fires.
- **Auto-purge:** on app open and after job completion; default ON, 30 days (options 7/30/90/never). Dashboard shows "Trash: X MB (recoverable)" and explains space reclaimed only after purge.
- **Jobs:** `JobQueue` in Room; UI creates PLANNED job + items in one transaction; runner executes in app process while foreground or via `ForegroundJobService` (type `dataSync`) when backgrounded, with determinate notification; pause/cancel cooperative flags persisted; on process start RUNNING jobs become PAUSED (resume button); per-item results written in small transactions (groups of ~50); stale temp files cleaned on startup if not referenced by an active job.
- **Free-space guard:** before starting/continuing jobs check `StatFs.availableBytes` vs needed (output estimate + margin); refuse with clear message and offer purge instead of failing mid-write.
- **MediaStore refresh:** after move/replace/restore/purge/extract call `MediaScannerConnection.scanFile(context, paths, null, null)` coalesced per job step.

### 7.12 Job runner, lifecycle, power

- Scanning/browsing: foreground UI only; cancellable.
- Batch jobs: one `dataSync` FGS, notification channel "Optimization", `POST_NOTIFICATIONS` requested on Android 13+; only starts from user action; obeys Android 15 6 h/24 h dataSync cap with resumable state; no boot receivers, no periodic work, no WorkManager.
- Battery/thermal gate between items: pause if battery < 20% and not charging (or < 30% while running on battery with user override), or `PowerManager.currentThermalStatus >= THERMAL_STATUS_SEVERE`; re-check on resume. FLAC/photo encode workers respect same gates.

### 7.13 UI (Compose)

- Single Activity; simple sealed-route navigation; Material 3, dark/light, dynamic color fallback, dense readable numbers (allocated sizes), accessible targets.
- Screens:
  1. **Onboarding:** why All Files Access, privacy (no internet), grant button + fallback path, re-check on resume.
  2. **Dashboard:** storage bar (used/total/free; user files, trash, remainder "Apps, system & protected"), last scan line (files, time, duration), Scan/Rescan + progress (files, dirs, GB, current folder, cancel), category cards, WhatsApp cards, top folders, **suggestion cards** (Hidden thumbnails caches, Old WhatsApp media, Duplicates, Similar photos, Large files, APKs, Empty folders, Orphan/leftover, Re-encode media, Archive old files, Lossless WAV→FLAC), "Freed X since first scan" + History entry.
  3. **Breakdown & Treemap:** squarified Canvas treemap with zoom; synced child list with size/% bars; category legend.
  4. **Browse / Filter:** filter sheet (category, source/subSource incl. WhatsApp Sent/Statuses/Thumbnails/Backups, age presets >30d/>6m/>1y/custom, size min/max, folder subtree, compressible, guard flags); sort; search; Paging list rows (thumb, name, folder, date, size, badges like "WhatsApp", "Protected", "Backup"); multi-select toolbar: Delete→Trash, Compress (eligible), WAV→FLAC, Archive, Select all in filter (respects guards), Clear. WhatsApp backup rows have no checkbox and show lock badge.
  5. **Duplicates:** exact groups with previews, keep radio, waste summary, "Trash unkept"; "Find similar photos" opt-in with scope picker → groups + **Compare view** (swipe/zoom, keep-best preselection, "Trash unkept").
  6. **Optimize (photos/videos/WAV):** per-mode cards with preset controls (quality slider, cap resolution, video preset incl. Fit under size target input), estimated savings, eligible list preview; job screen with per-item progress/results (Before → After, saved, failed reason, before/after compare preview for photos), pause/cancel/resume.
  7. **Archive:** scope/date/period granularity (Year default, Quarter, Month, Custom) picker, destination toggle, content toggle (compressible only default; media opt-in with warning), estimate + headroom check, preview, run; archives list (open → extract/delete); extract dialog with destination + space check.
  8. **WhatsApp:** cards per WhatsApp media folder/source with size/count, age chips, Sent / Statuses / Thumbnails quick filters, "select older than X" (guards applied), prominent warning "Deleting media here removes it from chats too — the chat may show 'file missing'", backup DB card (no bulk select).
  9. **Apps & caches:** optional Usage Access explainer + grant button; list apps sorted by total/cache with code/data/cache breakdown; actions: open system App Info (to clear cache/remove), refresh; explains "Apps, system & protected" bucket; hidden/empty when permission not granted.
  10. **Trash:** list files/folders with restore / purge / empty all, verified-originals group highlighted with "Purge to free X", retention setting; explains reclaim timing; folder entries restore whole tree.
  11. **History:** timeline of scans and reclaim events (bytes freed, source, date), "Freed since first scan" total.
  12. **Jobs:** running/history with progress, pause/cancel/resume.
  13. **Settings/About:** presets, trash retention, auto-purge, recent-guard days, protected folders list, index size + Compact/Rebuild index, privacy note, version, Android-16KB-page rebuilt release note.
- Compose perf: `@Immutable` UI models, stable keys, Paging 3 `collectAsStateWithLifecycle`, `derivedStateOf` selection sums, debounced search, no allocations in Canvas, custom `ThumbnailCache` (LruCache ≤ 1/8 heap, sampled decode), StrictMode debug, release R8 + resource shrinking, optional Baseline Profile in M6.

### 7.14 Concurrency budgets (initial, tune on device)

- Scan stat workers `min(8, max(3, cores))`; DB writer 1; snapshot channel 32; worker queue 256 dirs; DB batch ≤ 64 dirs / ≤ 2,000 entries; giant dir snapshot chunks 4,000 entries.
- Hashing: 2 workers, 256 KiB buffers.
- Photo re-encode: `min(2, max(1, cores/2))`, memory-aware.
- WAV→FLAC: 1 worker (pure-Java encoder CPU-bound), 64 KiB buffers.
- Video transcode: 1 at a time.
- Archive build/extract: 1 worker, 64 KiB buffers.
- Readers via Room Flow; heavy queries off main thread.

### 7.15 Performance targets & benchmarking

| Metric | Target (validate on device) |
|---|---|
| First scan — typical (20k–60k files) | ~1.5–6 s mid-range |
| First scan — 100k files | ≤ 10 s mid-range (record measured) |
| Rescan (no changes) | comparable walk time, ~zero file-row writes |
| Low-end / 250k files | ~15–30 s with progress + cancel |
| DB size 100k files | guideline < 40–60 MB incl. indices (measure) |
| Dashboard aggregates | < 50 ms |
| Filtered page query | < 30 ms |
| Photo re-encode | ~1–3 s per 12 MP (measure) |
| WAV→FLAC | measure × realtime; report |
| Video transcode | hardware; ≥ 1× realtime 1080p (measure) |
| UI | 60 fps scroll; no main-thread disk/DB (StrictMode debug) |

Debug Benchmarks screen (stage timings, files/s, worker config, DB write rate, peak RSS) + `adb shell dumpsys dbinfo` / `logcat`; results in `docs/benchmarks.md`. Phase M1 tunes worker counts/batch sizes before any cleanup features are built.

### 7.16 Hidden caches, orphans & suggestion rules

- **Hidden thumbnail caches:** any folder named `.thumbnails` (esp. `DCIM/.thumbnails`) and files named `thumbdata*`; suggestion card shows size/count + "safe to delete; previews regenerate; may contain previews of deleted photos". Deleting moves folder contents to trash (folder trash if whole dir).
- **Accessible visible caches:** `.cache` dirs, `Android/media/*/cache` (only if visible), `.Statuses`/`.Thumbnails` under WhatsApp; labelled "may be re-downloaded/recreated" — never auto-selected.
- **Empty folders:** folders with no files and no non-empty descendants; cleanup = move each empty folder into trash (whole-dir rename; no rmdir before purge).
- **Orphan/leftover suggestions (review-only):** (a) dirs under `Android/media/<pkg>` where `<pkg>` is an installed-package name from `PackageManager` and not currently installed (uninstalled-app leftover); unknown names shown separately as "unrecognized media folder" not auto-flagged orphan; (b) zero-byte files; (c) stray `.apk` files (labelled "installer file — may be your backup", default not preselected); (d) empty folders as above. No auto-delete.
- **Duplicate "(1)" style copies:** left to duplicate finder (exact hash), not orphan detection.
- Each suggestion computes total reclaimable (after purge) and opens a filtered Browse list.

### 7.17 Apps & caches screen (optional Usage Access)

- Optional `PACKAGE_USAGE_STATS` special access (Settings.ACTION_USAGE_ACCESS_SETTINGS); screen explains why + privacy (read locally, no internet). Without it, screen shows explanation only.
- With it: enumerate installed apps (`PackageManager.getInstalledPackages` with `QUERY_ALL_PACKAGES`), for each query `StorageStatsManager.queryStatsForUid(StorageManager.UUID_DEFAULT, uid)` → appBytes, dataBytes, cacheBytes, total; sort by total/cache; show app label/icon.
- Actions: "App info" intent (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS` package URI) where user can clear cache/storage or uninstall; refresh. No direct cache clearing (not possible for other apps without root).
- Explains the "Apps, system & protected" remainder; its totals are independent of the file index (not mixed into file filters).

### 7.18 Similar photo compare (details)

- Compare view composable: full-width image pager within a group, pinch-zoom (transformable), swipe between members, overlay showing resolution, size, mtime, sharpness score, "Keep" chip, delete checkbox; "Trash unkept" action → job.
- Group ordering by potential savings (sum of non-kept alloc); groups list virtualized.
- Cost guard: decode 9×8 and 64×64 tiny thumbnails only (via ImageDecoder target size, software allocator), never full bitmaps; skip images already in group? Process one image at a time, cancel between images.

### 7.19 History / savings ledger

- `scans` rows + `reclaims` rows power History: each scan (files, bytes, free space, duration), each purge (bytes freed, origin), job completions (bytes saved by verified replacements, recorded in `reclaims` only when purge actually frees, plus a "pending in trash" figure).
- Dashboard shows "Freed since first scan: X" summing `reclaims.bytes`; do not compute from free-space deltas (other apps change it).

### 7.20 Research notes — compression, archives, scan speed (sources §13)

- **Photo:** lossy WebP 25–34% smaller than JPEG at equal quality (Google study, reconfirmed), lossless WebP ~26% smaller than PNG; WebP encode 2–3× slower than JPEG; AVIF 20–50% smaller than WebP but slow encode, limited platform/hardware support, no Android 11 decode → skipped; HEIC encode not in platform API.
- **Video:** HEVC designed for ~50% bitrate at H.264 quality (ideal tests; real HW encoders often ~30–40%); AV1 HW encode only 2025+ flagships (Pixel 10 Tensor G5; Snapdragon 8 Elite Gen 5 chose HEVC), poor compatibility → skip. Hardware encoders vary by OEM → capability probe + fallback + verify. **Android 12+ minimum quality floor applies to VBR only** → target-size mode uses CBR + resolution ladder + retry. Container overhead ~1–2% included in bitrate math. Audio AAC ~128 kbps; no Opus container games for MP4 (AAC widely supported).
- **Audio:** Android platform FLAC decoder only, no encoder → pure-Java encoder (LGPL-2.1) + PCM round-trip verification. FLAC ~50–70% of WAV; ZIP/DEFLATE on WAV ~50–60% but FLAC is directly playable.
- **Archives:** ZIP universal; DEFLATE 6 sweet spot (level 9 ≈ +0.25–3% ratio for 25%+ more CPU); STORED for already-compressed; ZIP64 automatic; 7z (~27% smaller than ZIP on compressible corpora) and tar.zst (~25% smaller, faster) rejected for v1 (extra native libs, recipient compatibility); zpaq smaller but very slow. Media in ZIP saves ~0 → default compressible-only. Period archives best as one zip per source folder × period (Year default). Space math: need free bytes for temp zip while originals exist; trash purge required to actually free. Archive restore/extract required so archives aren't a one-way door.
- **Scan speed:** AOSP tuned FUSE for All-Files-access bulk ops; FUSE passthrough (Android 12+) cuts read/write overhead. Direct path stat per file is the dominant cost; our scan opens zero file contents and writes only changed rows. Expected 10k–40k files/s aggregate on mid-range hardware (to verify on device); DB batched inserts > 50k rows/s. MediaStore-first could be faster for media-only metadata but loses non-media/hidden/tree completeness and OEM consistency (rejected approach B).

## 8. Testing and verification strategy

- **JVM unit tests:** classifier (extensions, WhatsApp/Business/legacy paths, subSources, backup guard, compressible flags), `DirReconciler.diff` (insert/update/unchanged/delete/subtree), `SafePaths`/`FileOps` adversarial guards (traversal, symlinks, protected prefixes, user protected folders), selection planner guards (backups, recent files, protected dirs), savings estimators (photo, video presets incl. fit-under-size math, zip ratios, FLAC), bitrate formula/resolution ladder, duplicate keep rules, trash path mapping (files + folders), ZIP entry sanitization, manifest round-trip, archive period grouping (Year/Quarter/Month/Custom).
- **Instrumented tests (device/emulator):** DAO queries + plans (`EXPLAIN QUERY PLAN`), schema export, scan coordinator on seeded temp dir, reconciliation + rollups, trash file/folder move→restore→purge, job queue resume, FLAC round-trip (small WAV), archive build→verify→extract, MediaStore refresh call.
- **On-device QA via adb:** install debug APK, grant permissions through UI (optional `adb shell appops set dev.shreyas.storageauditor MANAGE_EXTERNAL_STORAGE allow`), seed synthetic fixtures under `/sdcard/Download/AuditorTest-<ts>/` (JPEGs/PNGs/screenshots, MP4 H.264/HEVC, WAV, WAVs, docs, duplicate copies, fake WhatsApp legacy layout? create fixtures only in AuditorTest; do not modify real WhatsApp dirs; read-only real-storage check only with user OK), screenshots via `adb exec-out screencap`, drive via `adb shell input`, verify on-device state via adb logs. **Never run destructive tests on real user files/WhatsApp data.**
- **Real-device validation:** with explicit go-ahead, read-only scan of user's phone first; report actual timings/counts; destructive tests only on fixtures/copies until user approves.
- **Gate per milestone:** build (`./gradlew assembleDebug`) + unit tests + instrumented tests (device attached) + QA evidence in `docs/qa.md`.

## 9. Build and toolchain setup

- Project `~/projects/android-storage-auditor`; git init; Gradle Kotlin DSL + version catalog.
- Existing SDK `~/Android/Sdk` (`ANDROID_HOME`/`local.properties`), JDK 21, Gradle 8.12 (wrapper pinned if compatible with chosen AGP/Kotlin).
- compileSdk 36 / targetSdk 36 / minSdk 30; Kotlin 2.x + Compose compiler plugin; Compose BOM stable; Material3; activity-compose; lifecycle-runtime-compose; Room + KSP; Paging 3 (runtime + compose); DataStore Preferences; Media3 (transformer, effect, common, exoplayer if needed); androidx.exifinterface; kotlinx-coroutines; `com.github.axet:java-flac-encoder:0.3.8` (LGPL-2.1, pure Java FLAC). No network/DI/image-loader/workmanager/ffmpeg libs. Pin current stables at scaffold time.
- Manifest permissions: `MANAGE_EXTERNAL_STORAGE`, `POST_NOTIFICATIONS`, `PACKAGE_USAGE_STATS` (special, optional), `QUERY_ALL_PACKAGES`. No INTERNET.
- Build outputs: debug APK + release APK (self-signed keystore generated locally, kept out of repo; note consistent-keystore requirement for upgrades on friends' phones).
- Docs/artifacts under `~/projects/android-storage-auditor/docs/` and `artifacts/`; sources/user data untouched.

## 10. Milestones

- **M0 — Scaffold & permission loop:** Gradle project builds, installs on phone (when attached), launches; onboarding grants All Files Access (fallback path); package/version; local test command documented.
- **M1 — Scan core + index + Dashboard + benchmark:** walker, classifier (incl. WhatsApp variants/guards), Room schema, per-directory reconciler, rollups, scan rows + history base, progress/cancel, Dashboard breakdown. Measure 100k scan/rescan/DB/queries on device, tune workers, record `docs/benchmarks.md`. Read-only check on real phone with user OK.
- **M2 — Browse, filters, treemap, trash (files+folders), suggestions, WhatsApp, Apps & caches, History, settings/protected folders:** full query layer, search, Paging, suggestion cards incl. hidden thumbnails/empty dirs/orphans/APKs/large files, WhatsApp screen with warnings, Usage Access apps screen, Trash restore/purge, History ledger.
- **M3 — Duplicates (exact) + Similar/burst photos with Compare UI:** hash cache, duplicate groups + trash action; opt-in similar scan + swipe/zoom compare + keep-best; guards enforced.
- **M4 — Photo re-encode + WAV→FLAC + Archive build/extract:** photo pipeline (EXIF, verify, before/after preview, trash), WAV→FLAC encoder + PCM round-trip verify, ZIP archive builder/extractor (period grouping, destination toggle, manifest, verify, steam), job queue + FGS + notifications + resume + purge-verified flow + free-space guards.
- **M5 — Video transcode:** Media3 Transformer pipeline, three presets (incl. Fit under size CBR + ladder + retry), metadata/savings gating, thermal/battery/space gates, verify/replace, result compare.
- **M6 — Hardening & delivery:** benchmark/tuning pass, StrictMode/leak checks, accessibility/visual QA, README + docs (architecture, benchmarks, QA evidence), release APK + keystore, install on friends' phone copy; final report with measured results.

## 11. Risks & mitigations

- **Media3/OEM encoder variance + VBR quality floor** → capability probe, fallback, CBR for target-size, resolution ladder, retry, verify, resumable items, SDR-only.
- **FUSE quirks** (EXDEV trash rename, odd `st_blocks`, stat latency) → verify on device in M1/M2, copy-fallback for trash, alloc fallback formula, worker/batch tuning.
- **Photo metadata/color loss** (EXIF, GPS, orientation, wide gamut, Ultra HDR) → copy EXIF + Orientation NORMAL, skip non-sRGB/HDR/MPO/animated, verify decode, originals in trash until purge, before/after preview.
- **WAV→FLAC encoder speed/format limits (pure Java, LGPL)** → 16-bit mono/stereo ≤ 48 kHz only, single worker, PCM round-trip verification with platform decoder, skip if > 85% size or failure; licence notice included.
- **Space exhaustion during replace/archive/FLAC** → pre-flight space guards (temp output + margin), same-folder temp files, purge-verified prompt, archive groups stop before margin; message explains trash-purge-to-free.
- **Trashing originals doesn't immediately free space** → explicit UI ("recoverable; purge to free"), verified-originals purge action, low-space prompt; free space guard accounts for it.
- **Room/SQLite write amplification** → per-directory reconciliation (zero writes for unchanged), batch transactions, no non-DB work in transactions, benchmark, optional compaction.
- **Android 15 FGS time cap / OEM killers** → resumable jobs, per-item persistence, user-started only, pause/resume UX.
- **Wrong destructive action** → trash-first, guards (protected folders, recent, WhatsApp backups), confirmation with counts/sizes, review-first suggestions, tests for guards.
- **Archive is one-way door if extract fails** → ZIP verification + manifest + in-app extract with zip-slip guard + CRC; originals trashed only after verify.
- **Scope creep** → v1 limits: WhatsApp only, primary volume, no background, ZIP only, no AVIF/audio lossy transcodes, no CSV export.

## 12. What's left to the builder

- Pin stable dependency versions and verify Media3 Transformer encoder API (`DefaultEncoderFactory`, `VideoEncoderSettings` incl. bitrateMode CBR, `AudioEncoderSettings`, scaling API) and FLAC encoder artifact API at scaffold time.
- Tune worker counts/batch sizes and thresholds (photo 85%, video savings 25%, duplicate min 64 KB, similar Hamming ≤ 6, recent guard 7 days) on the real phone; record benchmarks.
- Finalize schema DDL/DAOs + migration test; exact WhatsApp path pattern list (regular/Business/legacy + subfolders) and screenshot/compressible extension maps.
- Exact native-metadata/detection heuristics: Ultra HDR/MPO/animated WebP, HDR/10-bit video, WAV format validation.
- Treemap layout, thumbnail cache details, Compare view polish; optional Baseline Profile; UI polish via UI skills.
- Define FLAC encoder configuration (compression level/block size) empirically; confirm round-trip PCM comparison handles encoder output formats.
- If substring search is slow on 500k+ files, consider FTS5 later.

## 13. Sources (retrieved 2026-12-25)

- AOSP — Scoped storage / FUSE performance & tuning (source.android.com/docs/core/storage/scoped); FUSE passthrough (source.android.com/docs/core/storage/fuse-passthrough)
- Android Developers — SQLite performance best practices; Media3 Transformer; ImageDecoder reference; StructStat reference; Android 15 behavior changes (6 h dataSync cap); MediaCodec reference (minimum quality floor for VBR); supported media formats; StorageStatsManager; MediaScannerConnection
- AndroidX ExifInterface release notes (saveAttributes on JPEG/PNG/WebP); androidx/media `DefaultEncoderFactory` source (VideoEncoderSettings/AudioEncoderSettings, requested settings handling)
- WebP/AVIF comparisons: Google WebP study as cited by Elementor/compression guides (25–34% smaller than JPEG, 26% smaller than PNG); DEV/Imagerobo format benchmarks
- HEVC vs H.264 bitrate studies (TechnoLynx/NTIA citations); AV1 2026 adoption/hardware (Pixel 10 Tensor G5 AV1 encode, Snapdragon 8 Elite Gen 5 HEVC)
- Archive format benchmarks: ApyHub six-format test (ZIP 15.8 MB, 7z 6.9 MB, tar.zst 9.7 MB on source code corpus), ezyZip comparison (7z/tar.zst ~25–27% smaller than ZIP), ZIP64 guides, deflate level 6 vs 9 benchmarks
- FLAC encoding: platform FLAC decoder in AOSP media codecs XML; javaFlacEncoder (LGPLv2) / `com.github.axet:java-flac-encoder` 0.3.8 (Maven Central); WAV/FLAC ratio guides (FLAC 50–70% of WAV)
- User-problem research: Files by Google support threads (accidental deletion), cleaner-app safety guides, `.thumbnails` space/forensics articles, WhatsApp media location guides & Sent/hidden folder reports, Storage Analyzer Play Store review (missing files/totals discrepancy), SD Maid issue tracker (scanning WhatsApp hangs), duplicate-photo app reviews (near-dup/burst/screenshot value), WhatsApp storage manager limitations, "Other storage" explainers
