# Roadmap

Trunk 1.0 ships the complete planned toolkit. Everything listed under **Available now** is implemented in `v1.0.0`; the sections after it are honest limits and ideas that are *not* built.

## Available now — v1.0.0

### Find and understand
- **Scanning:** metadata-only parallel walk (`Os.lstat` once per entry), read-error safety, symlink skipping, exclusions for system-reserved folders and the app's own directory; cancellable scans; persistent Room/SQLite index with per-directory reconciliation and bottom-up folder rollups.
- **Fresh index:** automatic refresh when Trunk returns to the foreground if the last complete scan is older than 10 minutes or unfinished; **Re-index** on Home and the Clean tab; automatic re-index after Trash, restore, archive, compression and extraction; open screens reload when a scan finishes; Trash auto-purge on app open when enabled.
- **Home:** logo header, free-space hero, animated segmented storage bar, cleanup summary card, category breakdown with animated bars, biggest folders, Everything-else accounting, scan progress, index stats.
- **Category & folder detail:** explanation, total size, share, count, largest file, date range, paged files, thumbnails, preview, sorting, Select all shown / Deselect shown, folder → Trash, Protect / Unprotect folder.
- **Explore:** search, category chips, paged sorted list, and a **Map** view — rounded squarified treemap with breadcrumb zoom, sizes drawn inside blocks, folder/file tap targets.
- **Thumbnails & preview:** image thumbnails and video frame posters, LRU memory-bounded loader, Preview dialog with dimensions/duration, dates, estimate and the contextual action button.
- **Classification:** images, videos, audio, documents, APKs, archives, other; `YYYYMM` buckets; WhatsApp regular, Business and legacy layouts, `Sent`, `.Statuses`, `.Thumbnails`, protected backup databases.

### Clean
- **Clean hub:** instant suggestions (Large files 100 MB+, Old WhatsApp media 6+ months, Leftover installers 30+ days, Thumbnail caches, Empty folders, Zero-byte files) each with count, size and a review list; analysis card; tools.
- **Duplicate files:** size → 64 KiB head/tail SHA-256 → full SHA-256 (cached by size and mtime). One **Kept** copy per group; other copies ticked for Trash; change keeper, untick extra copies, Keep all.
- **Similar photos:** 64-bit difference hash + Laplacian sharpness for images, clustered within a day and similar aspect; sharpest suggested as keeper; Keep this instead, extra ticks, Keep all.
- **WhatsApp files:** by-folder and by-month breakdowns, Sent / Statuses / Thumbnails filters, protected chat-backup card, paged selection.
- **App caches:** optional Usage Access lists launchable apps by cache size with data size; **App info** opens system settings for manual clearing. Trunk cannot clear other apps' caches and does not try.
- **Review lists:** smart pre-selection with recent-file guard and recent badges, Select all / Clear, Move-to-Trash confirmation, Undo snackbar, background re-index.

### Compress, archive, jobs
- **Basket:** app-wide selection, review, remove, clear, per-item and total estimates; **two separated actions**:
  - **Archive:** verified ZIP in the default output folder, then originals move to Trash.
  - **Trash:** confirmed batch Move to Trash with Undo.
- **Photos → WebP:** JPEG quality 80, PNG/screenshots lossless WebP, 2560 px cap, EXIF/GPS copied, rotated upright, kept only if ≥3% smaller and decodable.
- **WAV → FLAC:** 16-bit PCM mono/stereo via platform FLAC encoder in an OGG container, verified for track and length.
- **Videos → H.264/AAC MP4:** Balanced (up to 1080p, 4 Mbps), Save space (up to 720p, 1.5 Mbps), Fit under 16 MB and Fit under 50 MB with adaptive bitrate/resolution; duration verified, must be smaller, HDR skipped.
- **Output policy:** compressed copies are saved in the default output folder mirroring the source's relative path (unique names, never overwriting); originals move to Trash only after the copy verifies.
- **Archive by period:** Year (default) / Quarter / Month; compressible files only by default, or everything; one verified ZIP per period (`Trunk-2026.zip`, `Trunk-2026-Q4.zip`, `Trunk-2026-11.zip`); originals → Trash; records kept in the archives table.
- **Archives:** list with totals and savings, entry viewer with sizes, extract selected or whole archive into `<output folder>/<archive name>/` (path-safe, never overwrites), move archive to Trash.
- **Jobs:** one job at a time with live progress and per-item percent for video, Cancel, result summary with saved bytes, skipped/failed list with reasons; jobs recorded in History; active-job banner on Clean.

### Safety, settings and feel
- **Trash & History:** `Android/media/<package>/.trash/` with JSONL sidecar; restore, purge, empty; configurable retention 7 / 14 / 30 / 60 days; auto-purge toggle; reclaimed ledger; Archives, recent jobs and recent scans sections.
- **Settings:** default output folder, retention, auto-purge, recent-file guard (Off / 3 / 7 / 14 days), protected folders list, theme System / Light / Dark, wallpaper colors (Android 12+), sound effects.
- **Design:** Calm Grove light + dark, Material 3 Expressive, bundled Bricolage Grotesque / Instrument Sans / Geist Mono, finished logo in-app and as adaptive icon, 4-tab floating pill nav, screen crossfades, animated bars/progress/checkboxes/tabs, synthesized sound pack, logo in Home, onboarding and Settings.

## Known limits (not built)

- **No physical-device verification yet:** 69 JVM unit tests pass and the release build is verified, but connected tests, UI QA at 200% font scale, real encoders and benchmarks still need a phone run.
- **No foreground service:** jobs run inside the app process. Keep Trunk open for very large video batches; there is no pause/resume, only Cancel. Interrupted jobs are marked failed on next launch.
- **Video:** only H.264/AAC MP4 output; HDR detection relies on color-transfer/standard metadata (10-bit SDR not separately detected); Fit-under offers 16 MB and 50 MB, no custom size entry.
- **Photos:** HEIC/HEIF and GIF are not re-encoded; only JPEG and PNG. Screenshots in PNG use lossless WebP.
- **Audio:** only 16-bit 16 kHz–192 kHz mono/stereo PCM WAV; no MP3/Opus re-encoding by design.
- **Uninstalled-app leftovers** are not detected because `Android/data` and `Android/obb` are excluded from scans.
- **No cloud/cross-device, no scheduling/background guardians, no CSV/JSON export, no 7z/zstd, no password archives.** Removable volumes are out of scope.
- **Instrumented tests** compile but have not run on hardware; Room schema is version 1 (no migration needed since 0.3.1).

## Ideas after 1.0

- Foreground service with pause/resume and notification progress for long video batches.
- Custom "Fit under" size and optional HEVC/H.265 when the phone's encoder supports it.
- Android/data access via optional Usage Access storage stats for app-specific leftovers.
- Saved filters, richer comparison (pinch-zoom, side-by-side swipe) in similar photos.
