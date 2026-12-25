# Privacy

Trunk is built to work without a network connection and without collecting anything.

## The short version

- **No internet permission.** The app cannot send or receive data; no telemetry, crash reporting, accounts, ads or remote config.
- **Scans read metadata only.** Directory names and `lstat` information: file name, size, allocated bytes, timestamps, inode and type. File contents are not opened during a scan.
- **Everything stays on the device.** The index lives in the app's private storage (`databases/auditor.db`); no data leaves the phone.
- **System and app-private data are untouchable.** Trunk never enters `Android/data`, `Android/obb`, `Android/sandbox`, system partitions, or other apps' private files.

## What Trunk reads

During a scan, Trunk reads from the primary shared storage root only:

- directory entry names;
- allocated size, logical size, modification and change timestamps, inode number, link count and file type for each entry;
- free and total volume space via `StatFs`.

Classification uses the file extension and path (for example WhatsApp media folders) without reading the file.

Later features that read contents do so only for files you choose: hashing for duplicate candidates, image decoding for photo compression, audio decoding for WAV→FLAC verification, and video decoding for transcoding.

## What Trunk never touches

- `Android/data`, `Android/obb`, `Android/sandbox` (shown only as part of "Everything else")
- `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`
- Its own app directory (`Android/media/<package>`, trash, temporary files)
- `/data`, `/system`, `/vendor`, `/proc` and other system locations
- Symlinks (never followed)

Other apps' trash bins (Google Photos bin, Files by Google trash, OEM recycle bins) are outside Trunk's view; only Trunk's own Trash is managed.

## Permissions

| Permission | Why |
|---|---|
| `MANAGE_EXTERNAL_STORAGE` (All Files Access) | Read shared storage for the breakdown and manage files you explicitly select. Required on Android 11+. Granted in system settings. |
| `PACKAGE_USAGE_STATS` (Usage Access, optional) | Used only by the App caches screen to read launchable apps' cache and data sizes. Never modifies anything; the screen only opens system App info so you can clear cache yourself. Leave it off and everything else works. |

No other permissions are declared. There is no `INTERNET` permission and `android:allowBackup="false"` is set so Android cloud backup does not copy the index off-device. There are no notifications, package-listing or overlay permissions.

## Content processing (local only)

- **Hashing** for duplicate files reads the selected candidates' bytes (64 KiB head/tail, then full SHA-256 only for ties) and stores hashes in the app database.
- **Photo fingerprints** decode images to small in-memory bitmaps; nothing is written.
- **Compression** reads a file, writes a temporary copy in the output folder, verifies it, then moves the original to Trash. EXIF/GPS metadata from JPEG/PNG is copied into WebP copies.
- **Archives** read files and write ZIP copies in the output folder; extraction writes only inside `<output folder>/<archive name>/` with path-traversal protection.
- **Sound effects** are synthesized on the device into the app's cache directory; nothing is downloaded.
- **App caches** reads per-app storage statistics through Usage Access; it never clears or changes app data.

## Trash and temporary files

Trash lives at `Android/media/<package>/.trash/` on the same volume as shared storage. It contains copies of items you chose to move to Trash and a JSONL sidecar index. Purging Trash or uninstalling the app removes access to those files. Nothing is deleted permanently until you purge Trash or the retention window expires.

## Removing your data

Uninstalling Trunk removes the index database and settings. Files in Trash are removed by emptying Trash before uninstalling. Shared-storage files that Trunk only indexed are untouched by uninstalling.
