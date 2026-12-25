# Roadmap

Trunk ships in small, testable releases. Only what is listed under **Available now** is implemented; everything else is planned.

## Available now — v0.3.1

- **Scanning:** metadata-only parallel walk (`Os.lstat` once per entry), read-error safety, symlink skipping, exclusions for system-reserved folders and the app's own directory; cancellable scans; persistent Room/SQLite index with per-directory reconciliation and bottom-up folder rollups.
- **Classification:** images, videos, audio, documents, APKs, archives, other; `YYYYMM` age buckets; WhatsApp regular, Business and legacy layouts, `Sent`, `.Statuses`, `.Thumbnails` and protected backup databases.
- **Home:** free-space hero, fixed segmented storage bar, category breakdown, biggest folders, Everything-else accounting, scan progress, index stats, incomplete-scan warning.
- **Category & folder detail:** explanation, total size, share, count, largest file, date range and paged file list; folders show subfolders and nested navigation, with whole-folder Move to Trash.
- **Explore:** search by name or path, category filter chips, paged browsing of every indexed file, with sorting.
- **Thumbnails & preview:** image thumbnails and video frame posters in lists, memory-bounded cache, background decoding, preview dialog with large image/frame, path, sizes, dates, dimensions/duration and estimate.
- **Sorting:** Largest first, Smallest first, Newest first, Oldest first, Name A–Z across category, folder and Explore lists.
- **Basket:** app-wide selection that survives navigation and back presses; review, remove, clear, per-item and total savings estimates; two separated actions with their own confirmation dialogs:
  - **Archive:** streams files into a verified ZIP in the default output folder (64 KiB buffer, DEFLATE level 6, relative paths, collision-safe names, temp file + verify + rename), then moves originals to Trash.
  - **Trash:** confirmed batch Move to Trash with Undo.
- **Archive records:** each verified ZIP is recorded in the archives table; MediaStore is refreshed and the index rescans.
- **Trash & History:** files and folders move to `Android/media/<package>/.trash/`; restore, purge, empty, 30-day expiry; reclaimed-bytes ledger; recent scans; MediaStore refresh and index rescan after changes.
- **Settings:** default output folder for archives and compressed files (local only).
- **Design:** Calm Grove theme (light + dark), Material 3 Expressive, bundled Bricolage Grotesque / Instrument Sans / Geist Mono, finished app icon with adaptive + themed layers, 4-tab floating pill navigation.

## v0.4 — Clean insights

- Duplicates: exact copies (size → 64 KiB head/tail SHA-256 → full SHA-256, cached by size and mtime) with keep-selection and Trash action.
- Similar/burst photos: opt-in perceptual-hash scan, swipe/zoom compare view, keep-best suggestion.
- Suggestions: hidden `.thumbnails` and `thumbdata*` caches, empty folders, large files, leftover APKs, zero-byte files, uninstalled-app leftovers, old WhatsApp media.
- WhatsApp screen with per-folder cards, age buckets, `Sent` / `.Statuses` / `.Thumbnails` filters and backup warnings.
- Explore treemap map view with rounded squarified cells and breadcrumb zoom.

## v0.5 — Selective compression, archives and jobs

- Photo re-encode to WebP (quality 80 default, 2560 px cap, EXIF copied, screenshots lossless WebP).
- WAV → FLAC with lossless round-trip verification.
- Period ZIP archives (Year default, Quarter, Month, Custom; auto-splitting by period; compressible-only default; in-app extract/list contents).
- Persistent job queue with progress notifications, pause/resume/cancel, free-space preflight, purge-verified-originals flow, live savings compared with the estimates shown in Basket.

## v0.6 — Video compression

- Media3 Transformer presets: Balanced (1080p cap, HEVC when hardware supports it, H.264 fallback), Save space (720p), Fit under size (16 MB / 50 MB / custom CBR target with resolution ladder).
- Duration/track verification; skip HDR/10-bit; abort when output isn't smaller.

## v0.7 — Hardening and more

- Apps & caches via optional Usage Access; protected folders and recent-file guard; settings (trash retention, auto-purge, recent-guard days, sound pack, wallpaper-color toggle).
- Device benchmark pass and worker/batch tuning; accessibility and visual QA at 200% font scale; release signing for sideload upgrades.

## Out of scope for now

Removable SD/USB volumes, 7z/zstd archives, AVIF/HEIC encoding, lossy audio re-encoding, password-protected archives, CSV/JSON export, background guardians or scheduled scans, Play Store distribution.
