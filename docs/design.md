# Product & UX Design

Trunk is a storage auditor for Android 11–16. It shows where shared storage actually goes, then makes it safe and simple to reclaim space without losing anything.

## Why Trunk exists

People run out of phone storage and reach for "cleaner" apps, which are often misleading: they delete the wrong files, hide space until a trash is emptied, report "Other" as a mystery, or claim to optimize things they cannot touch. Storage is full of personal memories — photos of people, chats, voice notes — so the tool should be honest and careful first.

What people actually struggle with:

- **Data loss fear** from over-eager cleaners that auto-delete or destroy originals.
- **"Other" and "System"** showing tens of gigabytes with no explanation (apps, system, protected app data).
- **Hidden `.thumbnails`** folders that balloon with previews of photos the user already deleted.
- **WhatsApp media** spread across folders (`WhatsApp Images`, `Video`, `Voice Notes`, `Documents`, hidden `.Statuses`/`.Thumbnails`, `Sent` copies), with deleting files breaking old chats ("file missing").
- **Duplicate and near-duplicate photos** — exact copies, burst shots, repeated selfies, screenshots.
- **Slow scans** that hang on big WhatsApp folders or take minutes.
- **Compression uncertainty** — unknown quality loss, overheating phones, corrupted outputs, or "compression" that saves almost nothing.

## Goals

1. A complete, fast, cached breakdown of shared storage by type, folder, age, size and chat source.
2. Honest numbers: allocated bytes, a clear "everything else" bucket, estimated savings labelled before any action.
3. Safe cleanup: trash with restore window, verified replacements, protected folders, no system or app-private data.
4. Real savings: duplicate removal, photo/video/WAV re-encoding, and period archives for compressible documents.
5. Works the same on friends' phones: sideloaded APK, Android 11–16, no root, no ADB.
6. No network permission, no accounts, no telemetry.

## Non-goals

- No root, Shizuku or ADB dependency.
- No scan of `Android/data`, `Android/obb`, `Android/sandbox`, system partitions or other apps' private data. `Android/data` is shown only inside "Everything else".
- No background monitoring or scheduled scans. Everything is user-initiated.
- No cloud backup, file transfer, media playback or general file manager.
- No flexible archive formats (7z/zstd/RAR) in the initial releases; ZIP only.
- No lossy audio re-encoding; lossless WAV → FLAC only.
- No CSV/JSON export in the first releases.
- No Play Store distribution constraints; All Files Access is required.

## Product principles

- **Keep what matters.** The product is framed around what you keep, not what you delete. Copy never says "junk" or "boost".
- **Metadata first.** Scanning reads file names, sizes, dates and allocated blocks. It does not open file contents.
- **Nothing disappears silently.** Deletes go to Trash with a restore window; replacements and archives keep originals until verified, and originals only free space when the user purges Trash.
- **Numbers must be true.** Every estimator is a conservative range told plainly; if an action saves nothing (e.g. zipping JPEGs), the UI says so.
- **One hero per screen.** The Home hero is free space; Explore's hero is the treemap; Clean's hero is reclaimable space.

## Information architecture

Four destinations in a floating pill bottom navigation bar:

```mermaid
flowchart LR
    Home["Home<br/>Free space, scan, category breakdown, biggest folders"]
    Explore["Explore<br/>Treemap, folder drill-down, filters, browser"]
    Clean["Clean<br/>Duplicates, similar photos, WhatsApp, compress, archive"]
    History["History<br/>Scans, reclaimed bytes, jobs, trash"]
    Home --> Explore
    Home --> Clean
    Home --> History
```

- **Home** is the default and owns the primary **Scan storage** action.
- **Explore** turns the index into a visual map and filterable browser.
- **Clean** groups every space-saving workflow with review-first steps.
- **History** records what happened (scans, reclaims, jobs) and hosts Trash.

## Core user flows

### First run and permission

```mermaid
flowchart TD
    A[Open Trunk] --> B{All Files Access granted?}
    B -- no --> C[Onboarding: what Trunk reads and why]
    C --> D[Button: Grant All Files Access]
    D --> E[System All Files Access screen]
    E --> F[Return to Trunk]
    F --> B
    C --> G[Button: Open App Info<br/>fallback when OEM lacks direct screen]
    G --> E
    B -- yes --> H[Home dashboard]
```

### Scan

```mermaid
flowchart TD
    A[Home] --> B{Already indexed?}
    B -- no --> C[Tap Scan storage]
    B -- yes --> D[Existing breakdown is shown instantly]
    D --> E[Tap Scan again / rescan]
    C --> F[Progress: files seen, bytes, current folder, Cancel]
    E --> F
    F --> G[Live rows appear: categories, biggest folders]
    G --> H[Scan completes: free space, breakdown, index stats]
```

Rescans reconcile every directory against the index and write only additions, updates and deletions.

### Cleanup and undo (v0.2+)

```mermaid
flowchart TD
    A[Pick a workflow: duplicate, WhatsApp age, large file, hidden cache] --> B[Review list with sizes and explanations]
    B --> C[Select items; guards block protected folders, recent files and backups]
    C --> D[Review action sheet: count, total size, what happens]
    D --> E[Job runs in foreground or background service with progress]
    E --> F[Items move to Trash]
    F --> G{Undo?}
    G -- yes --> H[Restore from Trash]
    G -- no --> I[Snackbar offers Undo]
    I --> J[Trash keeps items for chosen window]
    J --> K[Purge Trash manually or when expired → space is actually freed]
```

Space savings are counted only when bytes are actually released by a purge (`reclaims` table), so the History ledger is accurate.

### Period archive (v0.4+)

```mermaid
flowchart TD
    A[Clean → Archive by period] --> B[Choose scope: folder, category, WhatsApp docs]
    B --> C[Choose period: Year default, Quarter, Month, Custom]
    C --> D[Choose destination: next to source or StorageAuditor/Archives]
    D --> E[Preview groups: source folder × period; estimated size]
    E --> F[Build ZIP to temp file]
    F --> G[Verify central directory and entry sizes]
    G --> H[Move originals to Trash]
    H --> I[Archives list: extract or delete]
```

### WhatsApp cleanup (v0.2+)

```mermaid
flowchart TD
    A[Clean or Home → WhatsApp] --> B[Cards per WhatsApp media folder with size and count]
    B --> C[Filter by age and type; Sent, Statuses and Thumbnails filters]
    C --> D[Warning: deleting here removes media from chats; old chats may show file missing]
    D --> E[Backup databases are never bulk-selectable]
    E --> F[Move selected media to Trash]
```

## Screen designs

### Onboarding

- Brand mark on a primary-container circle, wordmark "Trunk", tagline "Storage, accounted for."
- Lead copy: "See what is really using your phone's storage, and keep what matters."
- "One permission" surface explaining All Files Access, metadata-only scan and no internet permission.
- Primary pill button "Grant All Files Access"; text button "Can't find the toggle? Open App Info".
- Re-checks permission on resume; granting returns to Home.

### Home (implemented)

Top to bottom, inside 16 dp gutters with edge-to-edge insets:

1. **Brand header** — wordmark "Trunk" (Bricolage Grotesque, 28 sp) and tagline in muted ink.
2. **Hero card** (28 dp radius, surface + hairline outline)
   - Overline `FREE SPACE`; hero figure in Geist Mono 46 sp (`62.4 GB`), line "free of 256 GB".
   - Segmented storage bar: rounded pill segments per category, then "Everything else", then Free.
   - Accounting line: "Your files X · Everything else Y · Free Z".
   - Primary pill button (56 dp): "Scan storage" / "Scan again"; while scanning it shows an 18 dp progress ring and "Scanning…".
   - Status line: while scanning an indeterminate rounded bar plus "N files seen · size · current folder"; when idle "Scanned 2 min ago · 12,345 files · 4.2 s · 3,900 files/s"; before any scan, the privacy note "Trunk reads file names, sizes and dates only. Nothing leaves your phone."
3. **Error card** (only on failure) — "Scan didn't finish: <reason>. Try again."
4. **"What's in your storage"** — category rows sorted by allocated bytes: 44 dp tonal icon tile, label, "N files · P% of your files", 4 dp proportion bar, mono size. Empty state before first scan explains that a scan usually takes a few seconds.
5. **"Biggest folders"** — top six folders excluding the storage root: folder tile, name, relative path, mono size, file count.
6. **"Everything else"** — explains the remainder (apps, system, protected data) and shows its size.
7. **Footnote** — reclaimed total (once any exists) and index stats: files, folders, index size on disk.

Phone behaviour: long names truncate with ellipsis; numbers are fixed-width; dark mode uses the Grove night tokens; the bottom pill bar floats above the content with navigation-bar insets.

### Explore (v0.2)

- Header with screen title, `Map · List` toggle and search action; breadcrumb chips (`Internal › DCIM › Camera`).
- **Hero: rounded squarified treemap** (about 44% of viewport) with 4–6 dp gaps, 6–10 dp cell radius and labels only where they fit. Cells use category containers with on-container ink, so contrast holds across the whole palette.
- Tap selects (bottom detail sheet with preview, size, date, folder, actions); tap again or chevron zooms with spring continuity. Back zooms out.
- "In this folder" list below the map mirrors the map contents with icon tiles, meta, mono size and proportion bars.
- Filter sheet: category, source (including WhatsApp subfolders), age presets and custom range, size range, folder scope, compressible flag, hide-protected toggle; sticky footer "Show N items · X GB".
- Selection switches the bottom bar into a contextual pill: "N selected · X GB" with Move to Trash (destructive) and eligible actions (Compress, Archive, More).

### Clean hub (v0.2–v0.5)

- Title "Clean" and subtitle "Review first. Nothing is deleted without you."
- Reclaimable hero card with the sum of current suggestions, "after trash purge" caption and a clay "Review suggestions" button.
- Stacked action rows with tonal icon tiles, description, size and chevron:
  - Duplicates — exact copies found by size → head/tail hash → full SHA-256
  - Similar photos — burst and near-duplicates via perceptual hash, swipe/zoom compare
  - Old WhatsApp media — images, video, voice notes; age filters; backup protection
  - Compress media — photos to WebP, videos with hardware encoders, WAV to FLAC
  - Archive by period — ZIP old compressible files by year, quarter or month
  - Large files, APKs and empty folders; hidden `.thumbnails` cache; orphan suggestions
- Every workflow opens a review screen before anything runs.

### History and Trash (v0.2)

- Timeline of scans (files, duration, free space) and reclaim events (bytes actually freed).
- Trash list with restore, purge item, empty all, retention setting, verified-originals group and "space is reclaimed when trash is purged" explanation.
- Jobs list with progress, pause, resume and cancel.

### Apps & caches (v0.2, optional Usage Access)

- Explainer and permission button; per-app list sorted by total or cache, showing code/data/cache bytes with an "App info" button into system settings.

## Safety and undo model

- **Trash location:** `Android/media/<package>/.trash/` — same volume as shared storage, so moving a file or folder is an atomic rename. Hidden files and a JSONL sidecar index keep entries recoverable even if app data is cleared.
- **Folders** are trashed as a single directory rename and restored as a tree.
- **Retention:** default 30 days (options 7, 30, 90, never); expired items are purged when the app opens and on job completion.
- **Verified originals:** re-encoded and archived originals carry a `verified_replace` flag. They are offered as a group for purging, because space is not freed until purge.
- **Protected folders:** user-defined paths are never pre-selected by suggestions or bulk actions; single-item manual actions still require a confirmation.
- **Recent guard:** files modified in the last 7 days (configurable) are never pre-selected.
- **WhatsApp backups:** `msgstore*.crypt*` and anything under `WhatsApp/Databases/` cannot be selected in bulk, archived, compressed or deduplicated; a single-file delete requires an explicit hold-to-confirm warning.
- **No permanent delete before purge;** purge verifies every path is inside Trash before removing it.
- **MediaStore refresh:** every move, replace, restore or purge calls `MediaScannerConnection.scanFile` for old and new paths so gallery apps stay consistent.

## Saving space: what works and how much

| Approach | Expected result | Notes |
|---|---|---|
| Exact duplicates | Full copy back per duplicate | Size → 64 KiB head/tail SHA-256 → full SHA-256 on survivors; cache invalidated by size or mtime |
| Similar/burst photos | 1–2 MB per removed frame | Opt-in scan; 64-bit dHash; compare view with swipe/zoom; keep-best by resolution, size, sharpness |
| Photos → WebP | 25–34% smaller than JPEG at equal quality; ~26% smaller than PNG lossless | Quality 80, long edge cap 2560 px; EXIF copied, orientation normalized; skip animated, HEIC, HDR/Ultra HDR, MPO, non-sRGB |
| Screenshots → WebP lossless | ~26% smaller than PNG | Lossless default for screenshots |
| Video → HEVC/hardware | ~30–50% smaller at good quality | Hardware HEVC when available, H.264 fallback; skip HDR/10-bit, Dolby Vision, small or low-bitrate files; skip if predicted savings < 25% |
| Video "Fit under size" | Target 16/50 MB | CBR bitrate from duration, resolution ladder 1080p→720p→480p, retry once at 0.85×; VBR avoided because Android 12+ enforces a minimum quality floor in VBR |
| WAV → FLAC | 30–50% smaller, lossless | Pure Java encoder; decode round-trip PCM comparison with platform FLAC decoder; 16-bit mono/stereo up to 48 kHz |
| ZIP archives of documents/text | Depends on content: text 60–75%, PDF modest, WAV ~40–50% | DEFLATE level 6, STORED for already-compressed; media in ZIP saves ~0 and is opt-in with a warning |
| Everything else | Little or none | Zipping JPEG/MP4, re-encoding thumbnails or voice notes saves ~0; UI hides no-op suggestions |

Format and tool decisions:

- **WebP over AVIF/HEIC:** AVIF saves 20–50% more than WebP but encodes slowly, lacks broad hardware/encoder support and cannot decode on Android 11; Android has no platform AVIF/HEIC encoder.
- **HEVC over AV1:** AV1 hardware encode exists only on the newest 2025+ flagships and compatibility is poor; hardware HEVC/H.264 is universal across Android 11–16.
- **Media3 Transformer over FFmpeg:** FFmpegKit was retired in January 2025 with binaries removed; Media3 uses the phone's hardware encoders and keeps the APK small and license-clean.
- **ZIP over 7z/zstd:** ZIP is universally openable on Android and PCs without extra apps or native libraries. 7z/tar.zst shrink compressible data by roughly 25–27% more but require extra dependencies and recipient tools. ZIP64 handles archives over 4 GB.
- **Period archives default to Year:** quarter, month and custom ranges are available; one ZIP per source folder × period with preserved relative paths and a `_auditor_manifest.json` entry; verification runs before originals move to Trash; archives can be extracted in-app.
- **Archive space caveat:** creating a ZIP needs free space for the temporary archive while originals still exist, and trashing originals frees nothing until Trash is purged, so the UI pre-flights space and suggests deletion or re-encoding first when storage is nearly full.

## Design system summary

Full details live in [`/DESIGN.md`](../DESIGN.md).

- **Direction:** Parchment & Ember (v1.3) — warm parchment, pine, marigold and coral in light; ember charcoal, honey, mint and coral in dark; painted gradient canvas with soft color washes; fanned keepsake cards behind the hero; paper-strip rows; editorial Bricolage headings with colored ticks; fixed palette (no Material You).
- **Logo:** stacked keepsake cards (mint and clay behind a sage-cream card with a negative-space T, mint folded corner, clay bookmark legacy) on a deep pine tile with flat pine offset shadows; raster master at `docs/assets/icon.png` (`1024×1024`), README banner at `docs/assets/banner.png`.
- **Palette:** light background `#F3F6F0`, surface `#FCFEFB`, ink `#14201A`, primary `#1D6B4C`, reclaim accent `#B4501F`; dark background `#0F1512`, surface `#16201A`, ink `#E8F0E8`, primary `#8BD8B1`, accent `#FFB18F`. Eight category tones (Images, Videos, Audio, Documents, WhatsApp, Apps/APKs, Archives, Other) with containers and on-container inks.
- **Type:** Bricolage Grotesque for display, Instrument Sans for UI/body, Geist Mono for numbers, sizes and paths; hero figure 46 sp mono, screen titles 28 sp display, body 15–16 sp, captions 13 sp, labels 12–15 sp.
- **Shape & spacing:** 4 dp base; 16 dp screen gutters; 28 dp cards; 20 dp info cards; 14 dp icon tiles; pill buttons 56 dp; floating 64 dp bottom bar with 32 dp radius.
- **Motion:** Material 3 Expressive theme with standard springs for routine UI; expressive springs reserved for the scan-complete hero moment, treemap zoom and job success; reduced motion falls back to crossfades.
- **Sound (optional, off by default):** three short synthesized sounds — `settle` (scan complete), `sweep` (cleanup complete), `return` (restore) — played through SoundPool only in normal ringer mode.
- **Haptics:** confirm on completed actions, reject on errors, light tick for selection; respects system settings.

## Voice and copy

- Plain, concrete and numbers-first. Sentence case everywhere; verb-first button labels (`Scan storage`, `Move to Trash`, `Purge 4.2 GB`).
- Honest labels: "Everything else" always explains what it contains; savings are labelled "estimated" or "reclaimable after trash purge".
- Destructive actions repeat the consequence, not "Are you sure?": title names the action and object, body states what is lost and whether it is recoverable.
- Errors say what failed and the next step.
- Vocabulary: Trash, Move to Trash, Purge, Reclaimable, Compress, Archive, Keep, Protected, Backup, Scan.
- Avoid: "junk", "boost", "cleaner", "optimize your phone", exclamation marks, "Oops", "successfully", "Please", OK/Yes/No dialog buttons, emoji, marketing fluff.

## Accessibility

- WCAG 2.2 AA contrast targets: 4.5:1 body text, 3:1 large text and UI boundaries; pairs are measured in `DESIGN.md`.
- Color is never the only cue: categories pair color with icon and label; the storage bar is backed by a textual summary.
- Touch targets: 48 dp minimum (56 dp buttons, 64 dp nav, rows ≥ 56 dp).
- TalkBack: visible labels on navigation and actions; decorative icons are unlabelled; icon-only controls name their action.
- Text scales up to 200% without clipping; fixed heights exist only for buttons, tiles and the nav bar.
- System reduce-motion and silent/vibrate modes are respected.
- Destructive actions are reversible through Trash, with confirmation for purge and backup deletion.
