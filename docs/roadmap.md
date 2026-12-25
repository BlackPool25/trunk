# Roadmap

Trunk ships in small, testable releases. Only what is listed under **Available now** is implemented; everything else is planned.

## Available now — v0.1 (scan core + Home)

- Onboarding with All Files Access grant flow and App Info fallback; permission re-checked on resume.
- Parallel, metadata-only scan (`Os.lstat` per entry; no file contents read) with exclusions for system-reserved directories (`Android/data`, `Android/obb`, `Android/sandbox`, `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`) and symlink skipping.
- File classification: images, videos, audio, documents, APKs, archives, other; `YYYYMM` age buckets; WhatsApp detection for regular, Business and legacy layouts, including `Sent`, `.Statuses`, `.Thumbnails` and backup databases.
- Persistent Room/SQLite v1 index with all feature tables created; per-directory reconciliation (unchanged files cost zero writes); bottom-up folder rollups; read-error safety; crash-safe and cancellable scans.
- Home dashboard: free/used storage, segmented storage bar, category breakdown, biggest folders, "Everything else" accounting, scan progress, index stats, error state.
- 4-tab shell (Home · Explore · Clean · History) with placeholders for the last three; Calm Grove design system; light and dark themes.

## v0.2 — Explore, trash and everyday cleanup

- **Explore:** rounded squarified treemap with breadcrumb drill-down and spring zoom, linked folder/file list, search, paging.
- **Filters:** category, source/WhatsApp subfolder, age presets and custom ranges, size range, folder scope, compressible flag, hide-protected toggle; live result count and size.
- **Multi-select and actions:** Move to Trash, eligibility-aware Compress/Archive, overflow actions.
- **Trash:** files and whole folders moved by atomic rename into `Android/media/<package>/.trash/`; restore, purge one, purge verified originals, empty all; retention 7/30/90/never; JSONL sidecar index.
- **Suggestions:** hidden `.thumbnails` and `thumbdata*` caches, empty folders, large files, leftover APKs, zero-byte files, folders under `Android/media` for uninstalled packages, old WhatsApp media, compressible files.
- **WhatsApp screen:** per-folder cards, age buckets, `Sent` / `.Statuses` / `.Thumbnails` filters, "deleting here removes it from chats" warning, backups unselectable.
- **Safety extras:** user-defined protected folders and 7-day recent-file guard; both block pre-selection.
- **Apps & caches (optional Usage Access):** per-app code/data/cache sizes and "App info" shortcut; explains the "Everything else" bucket.
- **History:** scan timeline, reclaim ledger, activity log.
- **Settings:** retention, auto-purge, recent-guard days, protected folders, index size, compact/rebuild index, optional 3-sound pack (off by default), optional wallpaper colors.
- **UI polish:** expressive hero spring on scan completion, press-scale feedback, ButtonGroup for filter presets, contextual selection bar.

## v0.3 — Duplicates and similar photos

- Exact duplicate finder: group by size → 64 KiB head/tail SHA-256 → full SHA-256 on survivors; hash cache invalidated by size or mtime; default keep rule (non-WhatsApp first, then oldest, then shortest path).
- Similar/burst photo finder: opt-in scan, 64-bit dHash + sharpness, compare view with swipe and pinch-zoom, keep-best preselection by resolution/size/sharpness.
- Move-unkept jobs with review sheet and Undo.

## v0.4 — Compression, archives and jobs

- **Photo re-encode:** JPEG/PNG/WebP → WebP (quality 80 default, 60–95 slider, 2560 px long-edge cap); screenshots default to lossless WebP; EXIF copied (GPS, date, camera); skip animated, HEIC/AVIF, Ultra HDR/MPO and non-sRGB; verify before replacing; originals to Trash.
- **WAV → FLAC:** pure-Java encoder for 16-bit mono/stereo up to 48 kHz; round-trip PCM comparison with the platform FLAC decoder; skip if not ≤ 85% of source.
- **Period archives:** ZIP per source folder × period; Year default, Quarter, Month, Custom; destination next to source or `StorageAuditor/Archives`; compressible files by default with media opt-in and warning; DEFLATE level 6 with STORED for incompressible types; `_auditor_manifest.json`; central-directory verification; extract/restore in-app.
- **Job system:** persistent Room queue, foreground service with progress notification, pause/resume/cancel, resume after process death, battery and thermal gates, free-space preflight, purge-verified-originals prompt.

## v0.5 — Video compression

- Media3 Transformer pipeline with hardware HEVC when available, H.264 fallback, SDR-only (skip HDR/10-bit/Dolby Vision).
- Presets: Balanced (1080p cap, predicted savings ≥ 25%), Save space (720p), Fit under size (16 MB / 50 MB / custom via CBR bitrate, resolution ladder 1080p→720p→480p, one 0.85× retry).
- Duration/track verification, early abort if output is not smaller, per-item results.

## v0.6 — Hardening and release

- Device benchmarks across phones; worker/batch tuning; performance notes filled in `docs/benchmarks.md`.
- Accessibility and visual QA on real devices, light and dark, 200% font scale.
- Release build with R8/resource shrinking and a self-signed keystore for sideload upgrades.
- Documentation and screenshots pass.

## Out of scope for now

Removable SD/USB volumes, 7z/zstd archives, AVIF/HEIC encoding, lossy audio re-encoding, password-protected archives, CSV/JSON report export, background guardians or scheduled scans, Play Store distribution.
