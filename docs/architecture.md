# Architecture

Trunk is a single-module Android app (Kotlin, Jetpack Compose, Room) that indexes shared storage on-device. It never talks to a network and never reads file contents during a scan.

## Principles

1. **Metadata-only scans.** A scan lists directories and calls `Os.lstat()` once per entry. No file opens, hashing, EXIF parsing, thumbnailing or MediaStore queries happen in the scan path. Expensive work is deferred until the user chooses an action.
2. **Check what changed, write only what changed.** Every directory is reconciled against the index with a pure diff function. Unchanged files cost zero SQLite writes.
3. **Read errors are never destructive.** If a directory cannot be listed, its snapshot is marked `readError` and the reconciler returns an empty diff. Nothing is deleted on a failed read.
4. **Single writer, batched transactions.** Documented SQLite discipline: one Room singleton, WAL, `synchronous=NORMAL`, one serialized writer coroutine, batched inserts/deletes, no file I/O inside DB transactions.
5. **Guard every path.** All storage access is confined to the primary shared-storage root, with an explicit exclusion list for system-reserved directories and the app's own directory.

## System overview

```mermaid
flowchart TB
    subgraph UI["UI layer (Compose)"]
        Onboard["Onboarding / All Files Access"]
        Home["Home dashboard"]
        Tabs["Bottom navigation: Home · Explore · Clean · History"]
    end

    subgraph VM["Presentation"]
        DVM["DashboardViewModel"]
    end

    subgraph Domain["Scan core"]
        Coord["ScanCoordinator"]
        Walker["ScanWalker (worker pool)"]
        Stat["StatProvider → AndroidStatProvider (Os.lstat)"]
        Classifier["Classifier (extension + path rules)"]
        Recon["DirReconciler (pure diff)"]
        Rollup["RollupCalculator (pure tree sums)"]
    end

    subgraph Data["Storage"]
        Writer["ScanDatabaseWriter (single writer)"]
        DB[("Room / SQLite v1")]
        Repo["StatsRepository"]
    end

    Tabs --> Home
    Onboard --> Home
    Home --> DVM
    DVM --> Coord
    DVM --> Repo
    Coord --> Walker
    Walker --> Stat
    Walker --> Classifier
    Coord --> Writer
    Writer --> Recon
    Writer --> DB
    Coord --> Rollup
    DB --> Repo
    Repo --> DVM
```

The diagram shows the scan core; v1.0 wires it to the full UI. **Home** reads dashboard aggregates and starts scans. **Explore** pages files and draws the treemap from folder rollups. **Clean** runs `CleanAnalyzer` (content hashes and photo fingerprints/quality scores stored in `hashes` and `image_signatures`; see `PhotoHash` and `PhotoQuality`), `CleanRepository` (instant suggestions) and `JobRunner`, which drives `PhotoCompressor`, `FlacEncoder`, `VideoCompressor` (Media3 Transformer) and `ArchiveManager`. **History** shows Trash, the reclaim ledger, archives, jobs and scans. `IndexRefresher` schedules background scans when Trunk returns to the foreground and the index is stale; `ScanCoordinator` publishes shared `scanning`, `progress` and `dataVersion` flows so every open screen refreshes when a scan finishes.

## Scan pipeline

```mermaid
sequenceDiagram
    autonumber
    participant VM as DashboardViewModel
    participant C as ScanCoordinator
    participant W as ScanWalker
    participant P as AndroidStatProvider
    participant DB as ScanDatabaseWriter
    participant R as Room (SQLite)
    participant S as StatFs

    VM->>C: scan()
    C->>R: insert scans row (started, complete=false)
    C->>DB: ensureRoot(root)
    C->>W: snapshots() as Flow
    par Worker pool (3–8 coroutines)
        W->>P: File(dir).list()
        P-->>W: entry names
        loop each entry
            W->>P: Os.lstat(path)
            P-->>W: size, alloc, mtime, inode, mode
        end
        W->>W: Classifier.classify(relative path, name, mtime)
    end
    W-->>C: DirSnapshot (parent before child)
    C->>C: accumulate batch (≤64 dirs / ≤2,000 entries)
    C->>DB: writeBatch(snapshots)
    DB->>R: transaction: upsert folders, diff children, insert/update/delete
    C->>DB: rollup()
    DB->>R: recompute folder totals bottom-up, update changed rows
    C->>R: PRAGMA optimize
    C->>S: availableBytes / totalBytes
    C->>R: finish scans row (complete=true, stats, duration)
    C-->>VM: ScanResult
    R-->>VM: Room Flows update dashboard
```

### Directory snapshots

`ScanWalker` takes a `StatProvider` and a root path. A bounded work channel (capacity 256) holds directories to visit. Each worker:

1. Lists entry names with `File(dir).list()`.
2. Calls `statProvider.lstat(childPath)` for each child. Symlinks and non-regular entries are skipped; directories are queued unless excluded; regular files become `ScannedFile(entry, fileClass)`.
3. Emits a `DirSnapshot` to the flow **before** enqueueing that directory's subdirectories, which guarantees parent-before-child order for the writer even with parallel workers.
4. Tracks pending work with an atomic counter; the last worker closes the queue.

`DirSnapshot` carries `dirPath`, `parentPath`, `name`, `files`, `subdirs`, and `readError`.

### Reconciliation rules

`DirReconciler.diff(existingFiles, existingSubdirs, snapshot)` is pure and unit-tested:

| Situation | Result |
|---|---|
| `snapshot.readError = true` | Empty diff (no inserts, updates or deletes) |
| New file name | Insert |
| Existing name with changed size, alloc, mtime, category, source/sub-source, compressible flag, protection kind or month | Update (same row id) |
| Existing name unchanged on all compared fields | No write |
| Indexed file name missing from a successful snapshot | Delete row (cascades hashes and signatures) |
| New subdirectory name | Insert folder row |
| Indexed subdirectory name missing | Delete folder subtree (collect descendants, delete deepest first; files cascade) |

Deletions are derived only from successful directory listings; there is no "delete unseen rows" pass, so a cancelled, partial or failed scan cannot wipe valid index data.

### Batches and transactions

`ScanCoordinator` collects snapshots and flushes a batch when either 64 directories or 2,000 files accumulate. Each flush runs on a single-lane IO dispatcher inside one Room transaction. After the flow completes, the writer recomputes folder rollups in one transaction and runs `PRAGMA optimize` on a best-effort basis.

If the scan is cancelled, the scan row is finished with `complete = false` in a `NonCancellable` context and the cancellation is rethrown. Any other failure marks the row incomplete, updates progress to `FAILED`, and returns an error result. Previously committed directory transactions remain valid.

### Progress and cancellation

`ScanProgress` (phase, dirs, files, bytes, current folder, error dirs) is throttled to ~100 ms updates through a `StateFlow`. Cancellation is cooperative through structured coroutines: cancelling the collect coroutine cancels the walker, its workers and the channel flow.

## Data model

```mermaid
erDiagram
    FOLDERS ||--o{ FOLDERS : "parent_id"
    FOLDERS ||--o{ FILES : "folder_id"
    FILES ||--o| HASHES : "file_id"
    FILES ||--o| IMAGE_SIGNATURES : "file_id"

    FOLDERS {
        INTEGER id PK
        INTEGER parent_id FK
        TEXT path UK
        TEXT name
        INTEGER alloc
        INTEGER own_alloc
        INTEGER file_count
        INTEGER direct_file_count
        INTEGER child_dir_count
        INTEGER protected
    }

    FILES {
        INTEGER id PK
        INTEGER folder_id FK
        TEXT name
        TEXT path UK
        INTEGER size
        INTEGER alloc
        INTEGER mtime
        INTEGER ctime
        INTEGER inode
        TEXT category
        TEXT ext
        TEXT source
        TEXT sub_source
        INTEGER compressible
        TEXT protected_kind
        INTEGER month
        TEXT meta
    }

    HASHES {
        INTEGER file_id PK
        INTEGER algo
        INTEGER size
        INTEGER mtime
        INTEGER head_len
        BLOB head_hash
        BLOB full_hash
        INTEGER head_at
        INTEGER full_at
    }

    IMAGE_SIGNATURES {
        INTEGER file_id PK
        INTEGER size
        INTEGER mtime
        INTEGER dhash
        REAL sharpness
        INTEGER width
        INTEGER height
        INTEGER scan_batch
    }

    TRASH {
        INTEGER id PK
        TEXT kind
        TEXT original_path
        TEXT trashed_path UK
        TEXT name
        INTEGER size
        INTEGER item_count
        TEXT category
        INTEGER deleted_at
        INTEGER expires_at
        TEXT origin
        INTEGER origin_job_id
        INTEGER verified_replace
        INTEGER restored_at
    }

    JOBS ||--o{ JOB_ITEMS : "job_id"
    JOBS {
        INTEGER id PK
        TEXT type
        TEXT state
        INTEGER created_at
        INTEGER started_at
        INTEGER finished_at
        INTEGER bytes_before
        INTEGER bytes_after
        INTEGER items_total
        INTEGER items_done
        TEXT params
        TEXT note
    }
    JOB_ITEMS {
        INTEGER id PK
        INTEGER job_id FK
        TEXT kind
        INTEGER file_id
        TEXT src_path
        TEXT tmp_path
        TEXT dst_path
        TEXT state
        INTEGER bytes_before
        INTEGER bytes_after
        TEXT error
        TEXT meta
    }
    ARCHIVES {
        INTEGER id PK
        TEXT zip_path UK
        TEXT source_root
        INTEGER period_start
        INTEGER period_end
        TEXT period_granularity
        INTEGER entry_count
        INTEGER source_bytes
        INTEGER zip_bytes
        INTEGER created_at
        INTEGER job_id
        INTEGER verified
    }
    RECLAIMS {
        INTEGER id PK
        INTEGER ts
        INTEGER bytes
        TEXT kind
        INTEGER job_id
        TEXT note
    }
    SCANS {
        INTEGER id PK
        INTEGER started_at
        INTEGER finished_at
        INTEGER files
        INTEGER dirs
        INTEGER bytes
        INTEGER free_bytes
        INTEGER total_bytes
        INTEGER workers
        INTEGER duration_ms
        INTEGER complete
    }
```

Details:

- **`folders.alloc`** is the rolled-up allocated bytes of the folder and all descendants. **`own_alloc`** is direct files only. **`child_dir_count`** counts direct subfolders.
- **`files.alloc`** is allocated bytes (`st_blocks × 512`, falling back to 4 KB rounding when FUSE reports zero blocks). **`size`** is the logical byte length.
- **`files.month`** is an integer `YYYYMM` bucket computed from `mtime` in the device timezone.
- **Category** covers images, videos, audio, documents, APKs, archives and other. **Source** identifies WhatsApp media folders (`WhatsApp Images`, `WhatsApp Video`, `WhatsApp Voice Notes`, `WhatsApp Audio`, `WhatsApp Documents`, `WhatsApp Stickers`, `WhatsApp Animated Gifs`, `.Statuses`, `.Thumbnails`, and `Other`). **Sub-source** marks `Sent`, `Statuses`, `Thumbnails` and `Backup`. **Protection kind** marks WhatsApp backup databases (`msgbackup`-style `msgstore*.crypt*` or anything under `WhatsApp/Databases/`).
- **Hot-path indices** on `files`: unique `path`, `(category, alloc)` for category aggregates, `(folder_id, alloc)` for folder children and folder totals. On `folders`: unique `path`, `(parent_id)`, `(alloc)`. Additional indices for later features (size, source, month, name) will be added by Room migration when those queries ship, so scan writes stay lean now.
- **Cascades:** deleting a folder row cascades to its files and from files to hashes/signatures. Enforced by Room foreign keys.
- The unused-by-UI tables (`trash`, `jobs`, `job_items`, `archives`, `reclaims`, `hashes`, `image_signatures`) are created in schema version 1 so later feature releases do not need a destructive migration.

The schema JSON is committed at `app/schemas/dev.shreyas.storageauditor.data.db.AppDatabase/1.json`.

## Safety boundaries

```mermaid
flowchart LR
    A["Path candidate"] --> B{"Normalized and under primary root?"}
    B -- no --> X["Reject"]
    B -- yes --> C{"Excluded prefix?"}
    C -- "Android/data, Android/obb, Android/sandbox, LOST.DIR, .android_secure, $RECYCLE.BIN, System Volume Information" --> X
    C -- no --> D{"Own app directory?"}
    D -- yes --> X
    D -- no --> E{"Symlink?"}
    E -- yes --> X
    E -- no --> F{"User-protected folder?"}
    F -- "yes (move/archive only)" --> X
    F -- no --> G["Allow"]
```

- `SafePaths.normalize` resolves `.` and `..` lexically; `isUnderRoot` compares with a separator boundary so `/storage/emulated/0x` is not treated as a child of `/storage/emulated/0`.
- `isExcludedRelative` matches exact prefixes or `prefix/`, case-sensitively; `Android/data2` and `DCIM/Android/data` are not excluded.
- The walker's `excluded` predicate is injectable and excludes both `SafePaths.isExcludedRelative` and `SafePaths.isOwnAppDir(rel, packageName)`.
- Symlinks are detected by `lstat` mode and never followed.
- The manifest requests `MANAGE_EXTERNAL_STORAGE` (All Files Access) and optional `PACKAGE_USAGE_STATS` (Usage Access, read-only for the App caches screen); there is no `INTERNET` permission and no notifications permission.


## Mutations and jobs

Every shared-storage write goes through one of these paths:

- **Trash** — `TrashManager` moves files or folders into `Android/media/<package>/.trash/<uuid>/` on the same volume (rename, or copy-then-delete), records a `TrashEntity` plus JSONL sidecar, enforces exclusions and user-protected folders, and refreshes MediaStore. `restore` puts items back under a unique name; `purge` deletes permanently and writes a reclaim record.
- **Archive** — `ArchiveManager.buildZip` streams files into `.part`, verifies entry count and sizes by reopening the ZIP, renames it, then `JobRunner` or `BasketViewModel` moves originals to Trash. `extract` validates entry paths (no `..` or absolute paths), never overwrites, writes inside `<output folder>/<archive name>/`, and refreshes MediaStore.
- **Compression** — `PhotoCompressor`, `FlacEncoder` and `VideoCompressor` write a temporary copy into the default output folder, verify it (decode check, FLAC track/duration, video duration and size), and only then move the original to Trash and keep the copy. Anything that fails verification or is not smaller is deleted and the original stays.
- **Jobs** — `JobRunner` is an application-scoped, single-job queue (in-process). It persists `jobs` and `job_items`, exposes `ActiveJob` progress, supports Cancel, and marks stale running rows failed on next launch. Scans are serialized process-wide by a shared mutex in `ScanCoordinator`.

## Storage accounting

- `StatFs(root)` supplies total and available bytes.
- The index supplies user-file allocated bytes by category.
- Displayed "Everything else" = `(total − free) − indexed user files`, i.e. apps, system data and protected directories that All Files Access cannot read (`Android/data`, `Android/obb`).
- The bottom-bar segments show indexed categories, "everything else" and free space. The numbers are also repeated as text so the bar is never the only carrier of meaning.
- Trash bytes are shown separately in History; space is only counted as reclaimed after Trash is purged (`reclaims` ledger). Compression savings are reported by jobs as the verified difference between original and replacement sizes.

## Storage provider abstraction

```kotlin
data class RawStat(
    val size: Long, val alloc: Long, val mtimeMs: Long, val ctimeMs: Long,
    val inode: Long, val nlink: Int,
    val isDir: Boolean, val isRegularFile: Boolean, val isSymlink: Boolean,
)

interface StatProvider {
    fun list(dirPath: String): List<String>?
    fun lstat(path: String): RawStat?
}
```

`AndroidStatProvider` wraps `android.system.Os.lstat` (one syscall per entry; avoids NIO/File object overhead) and `File.list()` for names. Tests use `LocalFileStatProvider` and `FakeStatProvider` to simulate symlinks and unreadable directories without a device.

## Module map

```
app/src/main/java/dev/shreyas/storageauditor/
  core/         SafePaths, StorageRoots
  model/        Enums: categories, sources, protection, trash, jobs, archives, periods, reclaims
  scan/         StatProvider, AndroidStatProvider, Classifier, ClassifierTables, ScanModels,
                ScanProgress, ScanWalker, DirReconciler, RollupCalculator, ScanDatabaseWriter,
                ScanCoordinator, IndexRefresher
  data/         StatsRepository, SelectionBasket, AppPreferences
  data/db/      Entities, FolderEntity, FileEntity, AggregateRows, FolderDao, FileDao, CleanDao,
                JobDao, ArchiveDao, ScanDao, TrashDao, ReclaimDao, AppDatabase
  clean/        CleanAnalyzer, Similarity, PhotoQuality, PhotoHash, CleanModels, CleanRepository
  archive/      ArchiveManager, Periods, PeriodGrouping, OutputFolders
  jobs/         JobRunner, PhotoCompressor, FlacEncoder, VideoCompressor, VideoPresets
  trash/        TrashManager
  permissions/  AllFilesAccess
  ui/           AppRoot, theme (Color, Type, Theme, Motion), sound/SoundFx, onboarding, dashboard,
                browser (list, thumbnails, preview), treemap, clean (hub, review, duplicates,
                similar, WhatsApp, compression, period archive), archives, jobs, apps, basket,
                history, settings, format
```

Large screens are decomposed into small composables with shared primitives in `ui/clean/CleanComponents.kt`. Pure algorithms (squarify, similarity clustering, periods, video presets, savings, storage bar) live outside Android classes so they are unit tested on the JVM.

## Performance notes

| Operation | Mechanism |
|---|---|
| Directory walk | 3–8 parallel workers, one `Os.lstat` per entry, no `File` object per entry |
| DB writes | Only changed rows; 500-row insert/delete chunks inside one transaction per batch (≤64 dirs / ≤2,000 files) |
| Folder sizes | Bottom-up rollup after scan; dashboard reads `folders.alloc` directly |
| Dashboard totals | `SUM(alloc)` and `GROUP BY category` over covering indices |
| Queries | Room flows on IO; numbers formatted off the UI path |
| Progress | `StateFlow` throttled to ~100 ms |

Benchmarks are collected on a physical device via `adb logcat -s AuditorBench` (`scan files=… dirs=… durationMs=… filesPerSec=… inserted=… updated=… deleted=…`) and logged in `docs/benchmarks.md`. No device-measured numbers are claimed until that run exists.
