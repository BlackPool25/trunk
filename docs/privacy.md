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

Planned optional permissions (not yet requested in the app):

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` (Android 13+) | Progress and completion notifications while a user-started optimization batch is running. No notification prompt appears until job features ship. |
| `PACKAGE_USAGE_STATS` (Usage access) | Optional: show per-app code/data/cache sizes in the Apps & caches screen. Read locally; never transmitted. |
| `QUERY_ALL_PACKAGES` | Lets the app list installed packages for the Apps screen and to identify leftover folders in `Android/media` for uninstalled apps. |

No other permissions are declared. There is no `INTERNET` permission and `android:allowBackup="false"` is set so Android cloud backup does not copy the index off-device.

## Trash and temporary files

Trash lives at `Android/media/<package>/.trash/` on the same volume as shared storage. It contains copies of items you chose to move to Trash and a JSONL sidecar index. Purging Trash or uninstalling the app removes access to those files. Nothing is deleted permanently until you purge Trash or the retention window expires.

## Removing your data

Uninstalling Trunk removes the index database and settings. Files in Trash are removed by emptying Trash before uninstalling. Shared-storage files that Trunk only indexed are untouched by uninstalling.
