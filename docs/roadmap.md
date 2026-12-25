# Roadmap

Trunk ships in small, testable releases. Only what is listed under **Available now** is implemented; everything else is planned.

## Available now — v0.2

- **Scanning:** metadata-only parallel walk (`Os.lstat` once per entry), read-error safety, symlink skipping, exclusions for system-reserved folders and the app's own directory; cancellable scans; persistent Room/SQLite index with per-directory reconciliation and bottom-up folder rollups.
- **Classification:** images, videos, audio, documents, APKs, archives, other; `YYYYMM` age buckets; WhatsApp regular, Business and legacy layouts, `Sent`, `.Statuses`, `.Thumbnails` and protected backup databases.
- **Home:** free-space hero, fixed segmented storage bar, category breakdown, biggest folders, Everything-else accounting, scan progress, index stats, incomplete-scan warning.
- **Category & folder detail:** tap a category for its explanation, size, share, count, largest file, date range and largest-first file list; tap a folder for its explanation, stats, subfolders and files, with nested navigation.
- **Explore:** search by name or path, category filter chips, largest-first paged browsing of every indexed file.
- **Basket:** app-wide selection that survives navigation and back presses; review screen with remove/clear; confirmed batch Move to Trash with Undo.
- **Trash & History:** files and whole folders move to `Android/media/<package>/.trash/` (JSONL sidecar); restore, purge one, empty all; 30-day expiry auto-purge; reclaimed-bytes ledger; recent scans list; MediaStore refresh and index rescan after changes.
- **Design:** Calm Grove theme (light + dark), Material 3 Expressive, bundled Bricolage Grotesque / Instrument Sans / Geist Mono, finished app icon with adaptive + themed layers, 4-tab floating pill navigation.

## v0.3 — Clean insights

- Duplicates: exact copies (size → 64 KiB head/tail SHA-256 → full SHA-256, cached by size and mtime) with keep-selection and Trash action.
- Similar/burst photos: opt-in perceptual-hash scan, swipe/zoom compare view, keep-best suggestion.
- Suggestions on Home/Clean: hidden `.thumbnails` and `thumbdata*` caches, empty folders, larger-than-100 MB files, leftover APKs, zero-byte files, uninstalled-package media folders, old WhatsApp media.
- WhatsApp screen with per-folder cards, age buckets, `Sent` / `.Statuses` / `.Thumbnails` filters and backup protection warning.
- Explore treemap map view with rounded squarified cells and breadcrumb zoom.

## v0.4 — Compression, archives and jobs

- Photo re-encode to WebP (quality 80 default, 2560 px long-edge cap, EXIF copied, screenshots lossless WebP).
- WAV → FLAC with lossless round-trip verification.
- Period ZIP archives (Year default, Quarter, Month, Custom; next to source or `StorageAuditor/Archives`; compressible-only default; verification; in-app extract).
- Persistent job queue with progress notifications, pause/resume/cancel, free-space preflight and purge-verified-originals flow.

## v0.5 — Video compression

- Media3 Transformer presets: Balanced (1080p cap, HEVC when hardware supports it, H.264 fallback), Save space (720p), Fit under size (16 MB / 50 MB / custom CBR target with resolution ladder).
- Duration/track verification; skip HDR/10-bit; abort when output isn't smaller.

## v0.6 — Hardening and more

- Apps & caches via optional Usage Access; protected folders and recent-file guard; settings (trash retention, auto-purge, recent-guard days, sound pack, wallpaper-color toggle).
- Device benchmark pass and worker/batch tuning; accessibility and visual QA at 200% font scale; release signing for sideload upgrades.

## Out of scope for now

Removable SD/USB volumes, 7z/zstd archives, AVIF/HEIC encoding, lossy audio re-encoding, password-protected archives, CSV/JSON export, background guardians or scheduled scans, Play Store distribution.
