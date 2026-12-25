# Roadmap

Trunk 1.3 ships the complete planned toolkit, smarter photo cleanup, content-first screens and a full visual identity. Everything listed under **Available now** is implemented in `v1.3.0`; the sections after it are honest limits and ideas that are *not* built.

## Available now — v1.3.0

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
- **Similar & burst photos:** combined 64-bit **dHash** (gradient) and **pHash** (DCT structure), similar aspect, 24-hour window. Every photo is analysed at a fixed 256 px size: **focus** = 55% best-region tile Laplacian variance + 25% global Laplacian variance + 20% Tenengrad Sobel energy; **exposure** = brightness, clipping and contrast; plus resolution and bits-per-pixel detail. Composite quality picks the keeper and names the reason (*Sharpest of the group*, *Best exposed*, *Highest resolution*, *Best overall*). Tiles show megapixels, sharpness %, lighting and quality, with Kept/Trash borders and blur badges; preview shows the same metrics; Keep this instead, extra ticks, Keep all.
- **Blurry photos:** part of the same check; **Very blurry** (focus < 0.27) and **Soft** (< 0.40), blurriest first. Very blurry photos are pre-ticked except recent-guard files; soft ones unticked; low-contrast scenes, tiny images and screenshots skipped; each row shows sharpness % and lighting; Undo like everywhere.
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
- **Settings:** default output folder, retention, auto-purge, recent-file guard (Off / 3 / 7 / 14 days), protected folders list, theme System / Light / Dark (fixed palette; no Material You), sound effects.
- **Design — Parchment & Ember (v1.3):** warm parchment + pine + marigold + coral in light, ember charcoal + honey + mint + coral in dark; fanned keepsake-card hero; painted canvas with soft amber/mint washes; Bricolage editorial headings with colored margin ticks; paper-strip rows with animated selection borders; ticket basket dock; docked nav with filled primary pill; real file icons (Android robot for APKs, document icon for Other, extension badges for APK/ZIP/DB…); protected backups marked **Backup · protected** with a shield and no checkbox (never selectable, excluded from Select all, Large files, duplicates and zero-byte suggestions); Material You / wallpaper colors removed. Material 3 Expressive, bundled Bricolage Grotesque / Instrument Sans / Geist Mono, finished logo in-app and as adaptive icon, 4-tab floating pill nav, screen crossfades, animated bars/progress/checkboxes/tabs, synthesized sound pack, logo in Home, onboarding and Settings.
- **Compact, content-first screens:** title row with ⓘ details/actions sheet; Explore keeps one search row plus a filter & sort icon (badge + removable active chips + “Show N files” sheet); category/folder sort is a heading dropdown and folder actions live in the ⓘ sheet; review screens and tools move explanations to ⓘ sheets, use one-line destination strips, a Preset row for video, a Group-by + Compressible-only row for period archives, and a WhatsApp breakdown sheet (backups remain a thin protected line); bulk Select all shown / Deselect shown lives in the contextual basket bar once files are selected; Map mode hides filter chrome.

## Known limits (not built)

- **No physical-device verification yet:** 90 JVM unit tests pass, lint is clean and the release build is verified, but connected tests (migration/archive/trash instrumented suites), UI QA of the compact layouts at 200% font scale, the Media3 1.11.2 video path, real encoders, blur thresholds on a real photo library and benchmarks still need a phone run.
- **Photo picking has no face, closed-eye or aesthetic scoring:** it uses sharpness, lighting, resolution and detail; no ML models are bundled.
- **No foreground service:** jobs run inside the app process. Keep Trunk open for very large video batches; there is no pause/resume, only Cancel. Interrupted jobs are marked failed on next launch.
- **Video:** only H.264/AAC MP4 output; HDR detection relies on color-transfer/standard metadata (10-bit SDR not separately detected); Fit-under offers 16 MB and 50 MB, no custom size entry.
- **Photos:** HEIC/HEIF and GIF are not re-encoded; only JPEG and PNG. Screenshots in PNG use lossless WebP.
- **Audio:** only 16-bit 16 kHz–192 kHz mono/stereo PCM WAV; no MP3/Opus re-encoding by design.
- **Uninstalled-app leftovers** are not detected because `Android/data` and `Android/obb` are excluded from scans.
- **No cloud/cross-device, no scheduling/background guardians, no CSV/JSON export, no 7z/zstd, no password archives.** Removable volumes are out of scope.
- **Instrumented tests** compile but have not run on hardware; Room schema is version 2 (1 → 2 drops and rebuilds `image_signatures`; files, hashes, Trash, jobs and archives are preserved).

## Ideas after 1.0

- Foreground service with pause/resume and notification progress for long video batches.
- Custom "Fit under" size and optional HEVC/H.265 when the phone's encoder supports it.
- Android/data access via optional Usage Access storage stats for app-specific leftovers.
- Saved filters, richer comparison (pinch-zoom, side-by-side swipe) in similar photos.
