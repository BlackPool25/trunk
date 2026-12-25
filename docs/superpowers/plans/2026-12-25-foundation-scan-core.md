# Storage Auditor — Plan 1: Foundation & Scan Core (M0–M1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stand up the Storage Auditor Android app and ship a fast, crash-safe, persistent shared-storage scanner with a dashboard showing the real storage breakdown and measured scan benchmarks.

**Architecture:** Kotlin + Jetpack Compose single-Activity app. A pure, testable pipeline: `ScanWalker` (parallel `Os.lstat` directory walking via a `StatProvider` abstraction) emits `DirSnapshot`s through a bounded flow → a single serialized `ScanDatabaseWriter` reconciles each directory against Room/SQLite (insert/update/delete only what changed) → `ScanCoordinator` batches writes, computes folder rollups, records the scan and progress. Dashboard reads Room `Flow`s plus `StatFs`. Only this plan's files exist after it finishes; all permissions except All Files Access/notifications stay undeclared until the plans that need them.

**Tech Stack:** AGP 9.5.3 (built-in Kotlin), Gradle 9.6.0 wrapper, Kotlin 2.5.0 + Compose compiler plugin, Compose BOM 2026.12.00, Kotlin Coroutines 1.11.0, Room 2.8.5 + KSP 2.3.15, KSP schema export, JUnit 4, AndroidX test runner. compileSdk/targetSdk 36, minSdk 30, JDK 21 (source/target 17).

**Spec:** `~/projects/android-storage-auditor/docs/superpowers/specs/2026-12-25-android-storage-auditor-design.md` (approved v3). Read §7.2–7.5, §7.12, §7.15–7.19 and §8 while executing this plan.

**Scope:** This is Plan 1 of several. Later plans (each produces working, testable software on its own):
- Plan 2 — Browse, filters, treemap, trash (files+folders), suggestions, WhatsApp screen, Apps & caches, History, protected folders (M2)
- Plan 3 — Duplicate finder + similar/burst photo compare (M3)
- Plan 4 — Photo re-encode, WAV→FLAC, ZIP archives + extract (M4)
- Plan 5 — Video transcode presets incl. Fit under size (M5)
- Plan 6 — Hardening, release APK, visual QA (M6)

## Global Constraints

- Package/namespace `dev.shreyas.storageauditor`; app name "Storage Auditor"; minSdk 30; compileSdk 36; targetSdk 36.
- No `INTERNET` permission, no analytics, no network libraries, no Coil, no WorkManager, no ffmpeg, no Hilt/DI framework.
- Every mutation goes through `SafePaths`/`FileOps` guards; never touch system dirs; excluded relative paths: `Android/data`, `Android/obb`, `Android/sandbox`, `Android/media/<own pkg>`, `LOST.DIR`, `.android_secure`, `$RECYCLE.BIN`, `System Volume Information`.
- Scan reads metadata only: directory names + one `Os.lstat` per entry. No file content opens, no hashing, no EXIF, no thumbnails, no MediaStore in the scan path.
- DB: single Room singleton, WAL, one serialized writer (`Dispatchers.IO.limitedParallelism(1)`), batch ≤ 64 dirs / ≤ 2,000 entries per transaction, no DB I/O on main thread, `PRAGMA optimize` after completed scan, no manual `mmap_size`.
- Single Activity; Compose; lightweight theme.
- File LOC target ≤ 250 per Kotlin file; one responsibility per file. Follow existing style if any (none exists yet).
- Kotlin: strict types, no `!!` on nullable platform data, no swallowed exceptions (log or return typed errors), immutable data classes at boundaries.
- Never run destructive tests against real user storage; test fixtures live under app cache/temp dirs or (for device QA) `/sdcard/Download/AuditorTest-<ts>/`.
- Plan refinements vs spec §7.3/7.4 (documented here, implement as written): one snapshot per directory (no partial snapshot chunking in M1 — a giant directory's name list is held as one list; revisit only if device memory measurement shows pressure); unused speculative columns dropped from schema v1 (`folders.kind`, `last_seen_scan` columns, `files.last_seen_scan`, `trash.verified_replace` stays in schema because plans 2/4 use it). All tables from spec exist in schema v1.
- **Executed state (2026-12-25):** project name/app label is **Trunk**; package stays `dev.shreyas.storageauditor`. compileSdk is `release(37) { minorApiLevel = 2 }` (platform `android-37.2` installed) because Compose BOM 2026.12.00 requires compileSdk ≥ 37.1; Gradle wrapper 9.6.0 was generated in a temp dir and copied in (system Gradle 8.12 cannot configure AGP 9.5). Fonts added to `res/font/` (bricolage_grotesque.ttf, instrument_sans.ttf, geist_mono.ttf) with licences in `docs/licenses/fonts/`. Theme is `MaterialExpressiveTheme` (material3 1.5.0, `MotionScheme.standard()`). UI strings name the app "Trunk". Design system lives in `DESIGN.md`. No device was attached during implementation, so all instrumented tests and Task 13 device QA/benchmark steps are compiled/pending until the phone is plugged in.
- Working directory for all commands: `/home/shreyas/projects/android-storage-auditor`.

## Review Focus (spec-implied failure modes with no explicit task test otherwise; tests live in the named tasks)

1. A directory that becomes unreadable or vanishes mid-scan must NOT delete its already-indexed children — Task 5 (`readError` snapshot) and Task 7 (reconciler returns empty diff on `readError`).
2. Renaming/deleting a whole folder must remove its entire descendant folder+file subtree, not leave orphans — Task 7 (`deleteSubdirIds`) and Task 10 (instrumented subtree delete test); hashes/signatures cascade.
3. Path edge cases: traversal (`..`), root lookalikes (`/storage/emulated/0x`), excluded-prefix lookalikes (`Android/data2`, `DCIM/Android/data`) — Task 2 tests.
4. WhatsApp Business (`com.whatsapp.w4b`), legacy `/WhatsApp/Media`, `Sent`, `.Statuses`, `.Thumbnails`, and backup DBs (`Databases/msgstore*.crypt*`) misclassification — Task 3 tests.
5. Non-regular entries (symlinks, FIFOs) and hidden files in a directory: symlinks must be skipped without aborting the directory; dotfiles must be indexed and counted — Task 5 tests.

---

### Task 1: Bootstrap the Gradle/Compose project

**Files:**
- Create: `.gitignore`, `local.properties` (gitignored), `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- Create: `app/build.gradle.kts`, `app/proguard-rules.pro`
- Create: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `app/src/main/java/dev/shreyas/storageauditor/MainActivity.kt`, `ui/theme/Theme.kt`

**Interfaces:**
- Produces: buildable `:app` module; `MainActivity`; `StorageAuditorTheme { content }`; package root `dev.shreyas.storageauditor`.

- [ ] **Step 1: Init git and wrapper**

Run:
```bash
cd /home/shreyas/projects/android-storage-auditor
git init -b main
printf 'sdk.dir=/home/shreyas/Android/Sdk\n' > local.properties
printf '.gradle/\nbuild/\n**/build/\nlocal.properties\n.idea/\n*.iml\ncaptures/\n*.keystore\n*.jks\n' > .gitignore
gradle wrapper --gradle-version 9.6.0 --distribution-type bin
./gradlew --version
```
Expected: Gradle 9.6.0 reported. (`gradle` on PATH is 8.12; the wrapper downloads 9.6.0, required by AGP 9.5.) If `gradle wrapper` refuses to run in an empty directory, write `settings.gradle.kts` and `gradle.properties` from Step 2 first, then run the wrapper command again.

- [ ] **Step 2: Write build files**

`settings.gradle.kts`:
```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "StorageAuditor"
include(":app")
```

`gradle/libs.versions.toml`:
```toml
[versions]
agp = "9.5.3"
kotlin = "2.5.0"
ksp = "2.3.15"
composeBom = "2026.12.00"
activityCompose = "1.13.1"
lifecycle = "2.11.1"
room = "2.8.5"
coroutines = "1.11.0"
coreKtx = "1.20.0"
junit = "4.13.2"
androidxTestJunit = "1.3.0"
androidxTestRunner = "1.7.0"

[libraries]
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
androidx-room-testing = { group = "androidx.room", name = "room-testing", version.ref = "room" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-test-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxTestJunit" }
androidx-test-runner = { group = "androidx.test", name = "runner", version.ref = "androidxTestRunner" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
compose-compiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

Root `build.gradle.kts`:
```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
}
```

`gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
```

`app/build.gradle.kts`:
```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

android {
    namespace = "dev.shreyas.storageauditor"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.shreyas.storageauditor"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
```
Notes: AGP 9 has built-in Kotlin — do NOT apply `org.jetbrains.kotlin.android`. If KSP 2.3.15 rejects Kotlin 2.5.0, bump `ksp` to `2.3.16` (latest Maven Central) and record it. If Kotlin jvmTarget mismatch errors appear, add `kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }` inside `android { }`-sibling top level of the module.

- [ ] **Step 3: Manifest, resources, minimal Activity/theme**

`app/src/main/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-permission
        android:name="android.permission.MANAGE_EXTERNAL_STORAGE"
        tools:ignore="ScopedStorage" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <application
        android:allowBackup="false"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher"
        android:supportsRtl="true"
        android:theme="@style/Theme.StorageAuditor">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```
`strings.xml`: `<string name="app_name">Storage Auditor</string>`.
`themes.xml`: `<style name="Theme.StorageAuditor" parent="android:Theme.Material.Light.NoActionBar" />`.
`colors.xml`: `<color name="ic_launcher_background">#1B4332</color>`.
`drawable/ic_launcher_foreground.xml`: simple 108dp vector (drawn rounded rectangle or database glyph; any valid `<vector>`).
`mipmap-anydpi-v26/ic_launcher.xml`:
```xml
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
```
`ui/theme/Theme.kt`: `@Composable fun StorageAuditorTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)` using `MaterialTheme(colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme(), content = content)`.
`MainActivity.kt`: `ComponentActivity` with `setContent { StorageAuditorTheme { Text("Storage Auditor") } }`.

- [ ] **Step 4: Build and verify**

Run: `./gradlew :app:assembleDebug :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL; `app/build/outputs/apk/debug/app-debug.apk` exists.
If a device is attached (`adb devices` shows one): run `adb install -r app/build/outputs/apk/debug/app-debug.apk && adb shell am start -n dev.shreyas.storageauditor/.MainActivity` and confirm it launches without crash. If none attached, note it and continue (Task 13 covers device QA).

- [ ] **Step 5: Commit**

```bash
git add .gitignore gradle gradlew gradlew.bat build.gradle.kts settings.gradle.kts gradle.properties app
git commit -m "chore: bootstrap Android Compose project (M0)"
```

---

### Task 2: Path safety rules (`SafePaths`)

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/core/SafePaths.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/core/SafePathsTest.kt`

**Interfaces:**
- Produces:
```kotlin
object SafePaths {
    val EXCLUDED_RELATIVE_PREFIXES: List<String> // Android/data, Android/obb, Android/sandbox, LOST.DIR, .android_secure, $RECYCLE.BIN, System Volume Information
    fun normalize(path: String): String
    fun isUnderRoot(path: String, root: String): Boolean
    fun relativeTo(path: String, root: String): String
    fun isExcludedRelative(relPath: String): Boolean
    fun isOwnAppDir(relPath: String, appPackage: String): Boolean // relative prefix Android/media/<pkg>
}
```
Behavior: `normalize` collapses `//`, resolves `.` and `..` lexically, strips trailing `/` (root `/` stays `/`). `isUnderRoot` compares normalized paths with a separator boundary (root itself is true; `/storage/emulated/0x/...` is false; escapes via `..` are false). `relativeTo` returns normalized relative path (`""` for root) and throws `IllegalArgumentException` if not under root. `isExcludedRelative` matches an excluded prefix exactly or followed by `/` (case-sensitive; `Android/data2` is NOT excluded; `DCIM/Android/data` is NOT excluded). `isOwnAppDir` matches `Android/media/<pkg>` exactly or with `/` suffix.

- [ ] **Step 1: Write failing tests**

`SafePathsTest.kt`:
```kotlin
class SafePathsTest {
    private val root = "/storage/emulated/0"

    @Test fun `isUnderRoot accepts root and descendants`() {
        assertTrue(SafePaths.isUnderRoot(root, root))
        assertTrue(SafePaths.isUnderRoot("$root/DCIM/a.jpg", root))
    }
    @Test fun `isUnderRoot rejects lookalike prefix and traversal`() {
        assertFalse(SafePaths.isUnderRoot("/storage/emulated/0x/DCIM/a", root))
        assertFalse(SafePaths.isUnderRoot("$root/../data/x", root))
    }
    @Test fun `relativeTo returns normalized relative path`() {
        assertEquals("DCIM/a.jpg", SafePaths.relativeTo("$root/DCIM//a.jpg", root))
        assertEquals("", SafePaths.relativeTo(root, root))
    }
    @Test fun `excluded prefixes match exact and nested only`() {
        assertTrue(SafePaths.isExcludedRelative("Android/data"))
        assertTrue(SafePaths.isExcludedRelative("Android/data/com.x/f"))
        assertTrue(SafePaths.isExcludedRelative("LOST.DIR/123"))
        assertFalse(SafePaths.isExcludedRelative("Android/data2/x"))
        assertFalse(SafePaths.isExcludedRelative("DCIM/Android/data/x"))
        assertFalse(SafePaths.isExcludedRelative("lost.dir"))
    }
    @Test fun `own app dir matches only own package`() {
        assertTrue(SafePaths.isOwnAppDir("Android/media/dev.shreyas.storageauditor/.trash/a", "dev.shreyas.storageauditor"))
        assertFalse(SafePaths.isOwnAppDir("Android/media/com.whatsapp/WhatsApp/Media/a.jpg", "dev.shreyas.storageauditor"))
        assertFalse(SafePaths.isOwnAppDir("Android/media/dev.shreyas.storageauditor2/x", "dev.shreyas.storageauditor"))
    }
    @Test fun `normalize resolves dot segments`() {
        assertEquals("/a/c", SafePaths.normalize("/a/b/../c/"))
        assertEquals("/", SafePaths.normalize("/"))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.shreyas.storageauditor.core.SafePathsTest"`
Expected: FAIL (unresolved reference `SafePaths`).

- [ ] **Step 3: Implement `SafePaths.kt`**

Implement pure string logic as specified. Normalization: split on `/`, drop empty and `.`, pop on `..` (never above root), re-join with leading `/`. `relativeTo`: normalize both; if equal return `""`; require normalized path starts with `"$normRoot/"` (or root=="/") else throw; return substring after prefix+`/`. Excluded match: `rel == prefix || rel.startsWith("$prefix/")`; do not normalize case; treat an input with trailing slash by normalizing relative leading/trailing slashes first? Keep simple: strip leading `/` and trailing `/` before checking.

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.shreyas.storageauditor.core.SafePathsTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/core/SafePaths.kt app/src/test/java/dev/shreyas/storageauditor/core/SafePathsTest.kt
git commit -m "feat: add path safety rules for shared storage"
```

---

### Task 3: Domain enums + file classifier

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/model/Enums.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/ClassifierTables.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/Classifier.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/scan/ClassifierTest.kt`

**Interfaces:**
- Produces (`model/Enums.kt`, all top-level enums in this single file):
```kotlin
enum class Category { IMAGE, VIDEO, AUDIO, DOCUMENT, APK, ARCHIVE, OTHER }
enum class Source { OTHER, WHATSAPP_IMAGE, WHATSAPP_VIDEO, WHATSAPP_VOICE, WHATSAPP_AUDIO, WHATSAPP_DOC, WHATSAPP_STICKER, WHATSAPP_STATUS, WHATSAPP_GIF, WHATSAPP_OTHER, WHATSAPP_BACKUP }
enum class SubSource { NONE, SENT, STATUSES, THUMBNAILS, BACKUP }
enum class ProtectedKind { NONE, WHATSAPP_BACKUP, USER_PROTECTED, SYSTEM_RESERVED }
enum class EntryKind { FILE, DIR, OTHER }
enum class TrashKind { FILE, FOLDER }
enum class TrashOrigin { USER, JOB, REPLACE, ARCHIVE, AUTO }
enum class JobType { DELETE, COMPRESS_IMAGES, COMPRESS_WAV_FLAC, TRANSCODE_VIDEOS, ARCHIVE, EXTRACT_ARCHIVE, PURGE_TRASH, PURGE_VERIFIED }
enum class JobState { PLANNED, RUNNING, PAUSED, DONE, FAILED, CANCELLED }
enum class JobItemKind { FILE, FOLDER }
enum class JobItemState { PENDING, DONE, FAILED, SKIPPED }
enum class PeriodGranularity { YEAR, QUARTER, MONTH, CUSTOM }
enum class ReclaimKind { TRASH_PURGE, VERIFIED_ORIGINALS_PURGE }
```
- Produces (`scan/Classifier.kt`):
```kotlin
data class FileClass(
    val category: Category, val ext: String, val source: Source, val subSource: SubSource,
    val compressible: Boolean, val protectedKind: ProtectedKind, val month: Int,
)
object Classifier {
    fun classify(relativePath: String, name: String, mtimeMs: Long, zone: ZoneId = ZoneId.systemDefault()): FileClass
}
```
Rules:
- `ext` = lowercase extension after last `.` of `name`, `""` if none. `month` = local-time `YYYYMM` int from `mtimeMs` in `zone`.
- Category map: jpg/jpeg/png/webp/gif/heic/heif/bmp/avif/dng → IMAGE; mp4/mkv/mov/webm/3gp/m4v/avi → VIDEO; mp3/aac/m4a/ogg/opus/wav/flac/amr → AUDIO; pdf/txt/md/csv/json/xml/log/html/htm/svg/rtf/doc/docx/xls/xlsx/ppt/pptx/odt/ods/epub → DOCUMENT; apk/xapk/apks → APK; zip/rar/7z/tar/gz/bz2/xz → ARCHIVE; rest → OTHER.
- `compressible = true` only for: txt, md, csv, json, xml, log, html, htm, svg, rtf, pdf, wav. Everything else false (matches §7.9 ratios; docx/epub/apk/media false).
- WhatsApp detection on normalized relative path (strip leading `/`); rules in order:
  1. Backup: rel contains `/WhatsApp/Databases/` or `/WhatsApp Business/Databases/`, or name matches `msgstore*.crypt*` → `source=WHATSAPP_BACKUP, subSource=BACKUP, protectedKind=WHATSAPP_BACKUP`, category still from extension.
  2. Media roots: rel contains `Android/media/com.whatsapp/WhatsApp/Media/` or `Android/media/com.whatsapp.w4b/WhatsApp Business/Media/` (also accept `Android/media/com.whatsapp.w4b/WhatsApp/Media/`), or starts with `WhatsApp/Media/` or `WhatsApp Business/Media/` (legacy). Take the path segment after `Media/`:
     - first segment `.Statuses` → `source=WHATSAPP_STATUS, subSource=STATUSES`.
     - first segment `.Thumbnails` → `source=WHATSAPP_OTHER, subSource=THUMBNAILS`.
     - folder names (case-sensitive as WhatsApp writes them): `WhatsApp Images`→WHATSAPP_IMAGE, `WhatsApp Video`→WHATSAPP_VIDEO, `WhatsApp Voice Notes`→WHATSAPP_VOICE, `WhatsApp Audio`→WHATSAPP_AUDIO, `WhatsApp Documents`→WHATSAPP_DOC, `WhatsApp Stickers`→WHATSAPP_STICKER, `WhatsApp Animated Gifs`→WHATSAPP_GIF, anything else → WHATSAPP_OTHER. If next segment is `Sent` → `subSource=SENT`.
     - Category stays extension-derived except `.opus` voice notes extension maps AUDIO naturally.
  3. Otherwise `source=OTHER, subSource=NONE, protectedKind=NONE`.
- Keep tables in `ClassifierTables.kt` (extension→category sets, compressible set, WhatsApp folder→source map) so `Classifier.kt` stays short.

- [ ] **Step 1: Write failing tests** (`ClassifierTest.kt`)

```kotlin
private const val T = 1_773_576_000_000L // 2026-03-15T10:40:00Z; adjust constant so UTC month == 202603 (verify with Instant)
private val utc: ZoneId = ZoneId.of("UTC")
```
Tests (each asserts the full `FileClass` or named fields):
- categories & ext: `photo.JPG`→IMAGE/ext "jpg"/compressible false; `notes.txt`→DOCUMENT true; `doc.pdf`→DOCUMENT true; `doc.docx`→DOCUMENT false; `data.csv`→DOCUMENT true; `clip.MP4`→VIDEO; `song.mp3`→AUDIO; `rec.wav`→AUDIO true; `app.apk`→APK; `pack.zip`→ARCHIVE; `weird.xyz`→OTHER/ext "xyz"/false; `noext`→OTHER/ext "".
- month: known UTC timestamp → `202603`; timestamp `2026-01-01T00:00:00Z` → `202601`.
- WhatsApp regular + business + legacy + Sent + hidden:
  - `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/IMG-1.jpg` → WHATSAPP_IMAGE, NONE
  - `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent/IMG-2.jpg` → WHATSAPP_IMAGE, SENT
  - `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video/VID-1.mp4` → WHATSAPP_VIDEO
  - `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/PTT-1.opus` → WHATSAPP_VOICE
  - `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents/doc.pdf` → WHATSAPP_DOC
  - `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers/s.webp` → WHATSAPP_STICKER
  - `Android/media/com.whatsapp/WhatsApp/Media/.Statuses/x.jpg` → WHATSAPP_STATUS, STATUSES
  - `Android/media/com.whatsapp/WhatsApp/Media/.Thumbnails/t.jpg` → subSource THUMBNAILS
  - `Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Images/p.jpg` → WHATSAPP_IMAGE
  - `WhatsApp/Media/WhatsApp Images/old.jpg` → WHATSAPP_IMAGE; `WhatsApp/Media/WhatsApp Images/Sent/old2.jpg` → SENT
- backup: `Android/media/com.whatsapp/WhatsApp/Databases/msgstore-2026-01-01.1.db.crypt14` → WHATSAPP_BACKUP, BACKUP, ProtectedKind.WHATSAPP_BACKUP; `msgstore.db.crypt15` at root → same protectedKind.
- not-WhatsApp: `Download/WhatsApp Images/x.jpg` → OTHER, NONE; `WhatsApp/Media2/x.jpg` → not matched.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.shreyas.storageauditor.scan.ClassifierTest"`
Expected: FAIL (unresolved references).

- [ ] **Step 3: Implement enums, tables, `Classifier.classify`** per rules above. Use `java.time.Instant.ofEpochMilli(mtimeMs).atZone(zone)` → `year*100 + monthValue`. Compute the test timestamp constant explicitly in test from `Instant.parse("2026-03-15T10:40:00Z").toEpochMilli()`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.shreyas.storageauditor.scan.ClassifierTest"` → PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/model app/src/main/java/dev/shreyas/storageauditor/scan/Classifier*.kt app/src/test/java/dev/shreyas/storageauditor/scan/ClassifierTest.kt
git commit -m "feat: classify files by extension, month and WhatsApp source"
```

---

### Task 4: `StatProvider` abstraction + `AndroidStatProvider`

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/StatProvider.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/AndroidStatProvider.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/scan/AllocRuleTest.kt`

**Interfaces:**
- Produces:
```kotlin
data class RawStat(
    val size: Long, val alloc: Long, val mtimeMs: Long, val ctimeMs: Long,
    val inode: Long, val nlink: Int, val isDir: Boolean, val isRegularFile: Boolean, val isSymlink: Boolean,
)
interface StatProvider {
    fun list(dirPath: String): List<String>?
    fun lstat(path: String): RawStat?
}
fun allocFromStat(stBlocks: Long, size: Long): Long
class AndroidStatProvider : StatProvider
```
- `allocFromStat`: `stBlocks > 0 → stBlocks * 512`; else `size == 0 → 0`; else round `size` up to next 4096 multiple.
- `AndroidStatProvider.list`: `File(dirPath).list()` (returns null on failure/not-a-dir/empty? Note `File.list()` returns empty array for empty dir and null on failure). `lstat`: `android.system.Os.lstat(path)` inside try/catch `ErrnoException`/`IOException` → null; flags via `OsConstants.S_ISDIR/S_ISREG/S_ISLNK(st.st_mode)`; times `st_mtime * 1000` (seconds→ms), `st_ctime * 1000`; `alloc = allocFromStat(st.st_blocks, st.st_size)`.

- [ ] **Step 1: Write failing JVM test** `AllocRuleTest.kt`:
  - `allocFromStat(8, 3000) == 4096`
  - `allocFromStat(1, 1) == 512`
  - `allocFromStat(0, 0) == 0`
  - `allocFromStat(0, 1) == 4096`
  - `allocFromStat(0, 4097) == 8192`
  - `allocFromStat(0, 4096) == 4096`

- [ ] **Step 2: Run test to verify it fails** (`--tests "dev.shreyas.storageauditor.scan.AllocRuleTest"`) → FAIL.

- [ ] **Step 3: Implement `StatProvider.kt` (+ `allocFromStat`) and `AndroidStatProvider.kt`**. Note `Os.lstat` throws `ErrnoException` (subclass of Exception); catch `Exception` only for that syscall result and return null (no content reads). `AndroidStatProvider` file imports `android.system.Os`, `android.system.OsConstants`, `android.system.StructStat`, `java.io.File`.

- [ ] **Step 4: Run test** → PASS. Also `./gradlew :app:assembleDebug` to ensure Android APIs compile.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/scan/StatProvider.kt app/src/main/java/dev/shreyas/storageauditor/scan/AndroidStatProvider.kt app/src/test/java/dev/shreyas/storageauditor/scan/AllocRuleTest.kt
git commit -m "feat: add StatProvider with direct Os.lstat Android implementation"
```

---

### Task 5: `ScanWalker` — parallel, bounded directory traversal

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/ScanModels.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/ScanWalker.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/scan/ScanWalkerTest.kt`
- Test helper: `app/src/test/java/dev/shreyas/storageauditor/scan/TestStatProviders.kt`

**Interfaces:**
- Produces (`scan/ScanModels.kt`):
```kotlin
data class DirEntry(val name: String, val kind: EntryKind, val size: Long, val alloc: Long, val mtimeMs: Long, val ctimeMs: Long, val inode: Long, val nlink: Int)
data class ScannedFile(val entry: DirEntry, val fileClass: FileClass)
data class DirSnapshot(val dirPath: String, val parentPath: String?, val name: String, val files: List<ScannedFile>, val subdirs: List<String>, val readError: Boolean = false)
```
- Produces (`scan/ScanWalker.kt`):
```kotlin
class ScanWalker(
    private val statProvider: StatProvider,
    private val root: String,
    private val workers: Int = defaultWorkers(),
    private val excluded: (relativePath: String) -> Boolean = { SafePaths.isExcludedRelative(it) },
) {
    fun snapshots(): Flow<DirSnapshot>
    companion object { fun defaultWorkers(): Int = minOf(8, maxOf(3, Runtime.getRuntime().availableProcessors())) }
}
```
Behavior:
- Emits exactly one snapshot per visited directory. `dirPath`/`parentPath` absolute (normalized root + relative joined with `/`), `name` last segment.
- For each `statProvider.list(dir)`: `null` → emit `DirSnapshot(..., files = emptyList(), subdirs = emptyList(), readError = true)` and do not descend. Otherwise for each child name: `lstat`; `null` → skip; `isSymlink` → skip (never follow); `isDir` → add to `subdirs` only if relative child path is not excluded (and if any component of the relative path is excluded it never gets enqueued because parents are filtered); `isRegularFile` → classify via `Classifier.classify(relPath, name, mtimeMs)` and add `ScannedFile`; other kinds skip. Dotfiles included.
- Parallelism: a `Channel<String>` work queue (capacity 256) seeded with root; `workers` coroutines consume; each sends its snapshot to `channelFlow` output **before** enqueueing its non-excluded subdirectories. Termination: `AtomicInteger pending` starting at 1; for each enqueued subdir increment pending; after enqueuing a dir's subdirs and sending snapshot decrement; when it hits 0 close the work channel. Root parentPath = null.
- Parent-before-child order guaranteed by send-before-enqueue.
- Cancellation: structured `channelFlow`; closing/cancelling propagates; no leaked coroutines.
- Test providers in test source: `LocalFileStatProvider(root)` using `java.io.File` (alloc = `allocFromStat(0, size)`; `mtime = file.lastModified()`, ctime same, inode 0, nlink 1; symlinks via `Files.isSymbolicLink`), plus a configurable `FakeStatProvider` wrapper/delegate to mark paths symlink/skip or return null list for chosen dirs and count lstat calls.

- [ ] **Step 1: Write failing tests** (`ScanWalkerTest.kt`, JUnit temporary folder `@Rule @JvmField val tmp = TemporaryFolder()`, `runBlocking`, `kotlinx.coroutines.flow.toList`):
  - `walk emits one snapshot per directory, parent before child`: dirs `a/`, `a/sub/`, `b/`; assert snapshot dirPath set == all 4, size 4, index(root) == 0, index(a) < index(a/sub).
  - `excluded directories are pruned`: create `Android/data/x.bin` and `DCIM/android/data`? Use literal `Android/data/x.bin` (excluded) and `Android/data2/keep.jpg` (not excluded); assert no snapshot for `Android/data`, no entry from its file anywhere, and `Android/data2` snapshot exists with keep.jpg.
  - `symlinks are skipped without aborting directory`: create file `real.jpg` and (if OS supports) symlink `link.jpg`; using `FakeStatProvider` marking `link.jpg` as symlink is more deterministic — assert snapshot has real.jpg but not link.jpg, no readError.
  - `files are classified and hidden files included`: `.nomedia` and `PHOTO.JPG` present; assert `fileClass` matches Classifier and both are in snapshot.files.
  - `unreadable directory yields readError snapshot`: FakeStatProvider returns `list(dir) = null` for `secret`; assert a snapshot with dirPath ending `/secret`, readError true, files/subdirs empty.
  - `subdirectories with excluded names are not in subdirs list`: assert root.subdirs does not contain `Android` when only excluded content? Note: root `Android` itself is NOT excluded (only `Android/data` etc.) — create `Android/data` only; root.subdirs contains "Android"; walking `Android` shows subdirs empty because `data` is excluded. Assert `Android` snapshot has no `data` in subdirs and no snapshot for `Android/data`.
  - `custom excluded predicate prunes own app dir`: create `Android/media/dev.shreyas.storageauditor/.trash/x.bin`; construct `ScanWalker(provider, root, excluded = { rel -> SafePaths.isExcludedRelative(rel) || SafePaths.isOwnAppDir(rel, "dev.shreyas.storageauditor") })`; assert no snapshot/entry under that `.trash` path.
  - `defaultWorkers is between 3 and 8`.

- [ ] **Step 2: Run tests to verify they fail** (`--tests "dev.shreyas.storageauditor.scan.ScanWalkerTest"`) → FAIL.

- [ ] **Step 3: Implement `ScanModels.kt` and `ScanWalker.kt`**. Relative path computation uses `SafePaths.relativeTo(childPath, root)`. Guard against root not existing: emits root snapshot readError=true. Sort nothing (order irrelevant); keep names as returned by provider.

- [ ] **Step 4: Run tests** → PASS (also run full unit suite).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/scan/ScanModels.kt app/src/main/java/dev/shreyas/storageauditor/scan/ScanWalker.kt app/src/test/java/dev/shreyas/storageauditor/scan/ScanWalkerTest.kt app/src/test/java/dev/shreyas/storageauditor/scan/TestStatProviders.kt
git commit -m "feat: add parallel bounded directory walker with exclusions and read-error handling"
```

---

### Task 6: Room v1 schema (all entities) + DAOs for scan/dashboard

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/data/db/Entities.kt` (small entities: Hash, ImageSignature, Trash, Job, JobItem, Archive, Reclaim, Scan)
- Create: `app/src/main/java/dev/shreyas/storageauditor/data/db/FolderEntity.kt`, `FileEntity.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/data/db/AggregateRows.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/data/db/FolderDao.kt`, `FileDao.kt`, `ScanDao.kt`, `ReclaimDao.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/data/db/AppDatabase.kt`
- Test: `app/src/androidTest/java/dev/shreyas/storageauditor/data/db/DatabaseTest.kt`
- Generated: `app/schemas/dev.shreyas.storageauditor.data.db.AppDatabase/1.json` (commit it)

**Interfaces:**
- `FolderEntity(tableName="folders", indices=[Index("parent_id"), Index("alloc"), Index(value=["path"], unique=true)])` fields: `id: Long = 0 @PrimaryKey(autoGenerate=true)`, `parentId: Long?` (`parent_id`), `path: String`, `name: String`, `alloc: Long = 0`, `ownAlloc: Long = 0` (`own_alloc`), `fileCount: Int = 0` (`file_count`), `directFileCount: Int = 0` (`direct_file_count`), `childDirCount: Int = 0` (`child_dir_count`), `protected: Boolean = false`.
- `FileEntity(tableName="files", foreignKeys=[ForeignKey(FolderEntity::class, ["id"], ["folder_id"], onDelete=CASCADE)], indices=[Index("folder_id"), Index(value=["path"], unique=true), Index("category","alloc"), Index("source","mtime","alloc"), Index("month","category","alloc"), Index("size"), Index("folder_id","alloc"), Index("compressible","mtime"), Index("name")])` fields: `id: Long = 0` PK auto, `folderId: Long` (`folder_id`), `name`, `path`, `size: Long`, `alloc: Long`, `mtime: Long`, `ctime: Long`, `inode: Long`, `category: Category`, `ext: String`, `source: Source`, `subSource: SubSource` (`sub_source`), `compressible: Boolean`, `protectedKind: ProtectedKind` (`protected_kind`), `month: Int`, `meta: String? = null`.
- Small entities (all with `@Entity`):
  - `HashEntity(tableName="hashes", foreignKeys=[ForeignKey(FileEntity::class, ["id"], ["file_id"], onDelete=CASCADE)])`: `fileId: Long @PrimaryKey`, `algo: Int = 1`, `size: Long`, `mtime: Long`, `headLen: Long = 65536`, `headHash: ByteArray? = null`, `fullHash: ByteArray? = null`, `headAt: Long? = null`, `fullAt: Long? = null`.
  - `ImageSignatureEntity(tableName="image_signatures", FK files cascade)`: `fileId: Long @PrimaryKey`, `size: Long`, `mtime: Long`, `dhash: Long`, `sharpness: Double`, `width: Int`, `height: Int`, `scanBatch: Long`.
  - `TrashEntity(tableName="trash", indices=[Index(value=["trashed_path"], unique=true), Index("expires_at")])`: `id: Long = 0` PK, `kind: TrashKind`, `originalPath: String`, `trashedPath: String`, `name: String`, `size: Long`, `itemCount: Int`, `category: Category?`, `deletedAt: Long`, `expiresAt: Long`, `origin: TrashOrigin`, `originJobId: Long? = null`, `verifiedReplace: Boolean = false`, `restoredAt: Long? = null`.
  - `JobEntity(tableName="jobs")`: `id: Long = 0` PK, `type: JobType`, `state: JobState`, `createdAt: Long`, `startedAt: Long? = null`, `finishedAt: Long? = null`, `bytesBefore: Long = 0`, `bytesAfter: Long = 0`, `itemsTotal: Int = 0`, `itemsDone: Int = 0`, `params: String? = null`, `note: String? = null`.
  - `JobItemEntity(tableName="job_items", indices=[Index("job_id")])`: `id: Long = 0` PK, `jobId: Long`, `kind: JobItemKind`, `fileId: Long? = null`, `srcPath: String`, `tmpPath: String? = null`, `dstPath: String? = null`, `state: JobItemState`, `bytesBefore: Long = 0`, `bytesAfter: Long = 0`, `error: String? = null`, `meta: String? = null`.
  - `ArchiveEntity(tableName="archives", indices=[Index(value=["zip_path"], unique=true)])`: `id: Long = 0` PK, `zipPath: String`, `sourceRoot: String`, `periodStart: Long`, `periodEnd: Long`, `periodGranularity: PeriodGranularity`, `entryCount: Int`, `sourceBytes: Long`, `zipBytes: Long`, `createdAt: Long`, `jobId: Long? = null`, `verified: Boolean`.
  - `ReclaimEntity(tableName="reclaims", indices=[Index("ts")])`: `id: Long = 0` PK, `ts: Long`, `bytes: Long`, `kind: ReclaimKind`, `jobId: Long? = null`, `note: String? = null`.
  - `ScanEntity(tableName="scans")`: `id: Long = 0` PK, `startedAt: Long`, `finishedAt: Long? = null`, `files: Int = 0`, `dirs: Int = 0`, `bytes: Long = 0`, `freeBytes: Long = 0`, `totalBytes: Long = 0`, `workers: Int = 0`, `durationMs: Long = 0`, `complete: Boolean = false`.
- `AggregateRows.kt`:
```kotlin
data class CategoryAggregate(val category: Category, val alloc: Long, val count: Int)
data class FolderRollupRow(val id: Long, @ColumnInfo(name="parent_id") val parentId: Long?, @ColumnInfo(name="own_alloc") val ownAlloc: Long)
data class FolderRefRow(val id: Long, val name: String)
data class FolderDirectTotal(@ColumnInfo(name="folder_id") val folderId: Long, @ColumnInfo(name="file_count") val fileCount: Int, @ColumnInfo(name="own_alloc") val ownAlloc: Long)
data class ExistingFileRow(val id: Long, val name: String, val size: Long, val alloc: Long, val mtime: Long, val inode: Long, val category: Category, val source: Source, @ColumnInfo(name="sub_source") val subSource: SubSource, val compressible: Boolean, @ColumnInfo(name="protected_kind") val protectedKind: ProtectedKind, val month: Int)
data class FolderStatsRow(val id: Long, val alloc: Long, @ColumnInfo(name="own_alloc") val ownAlloc: Long, @ColumnInfo(name="file_count") val fileCount: Int, @ColumnInfo(name="direct_file_count") val directFileCount: Int, @ColumnInfo(name="child_dir_count") val childDirCount: Int)
```
- `FolderDao`:
```kotlin
@Query("SELECT * FROM folders WHERE path = :path LIMIT 1") suspend fun findByPath(path: String): FolderEntity?
@Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(folder: FolderEntity): Long
@Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAll(folders: List<FolderEntity>): List<Long>
@Query("UPDATE folders SET alloc=:alloc, own_alloc=:ownAlloc, file_count=:fileCount, direct_file_count=:directFileCount, child_dir_count=:childDirCount WHERE id=:id")
suspend fun updateRollup(id: Long, alloc: Long, ownAlloc: Long, fileCount: Int, directFileCount: Int, childDirCount: Int)
@Query("DELETE FROM folders WHERE id=:id") suspend fun deleteById(id: Long)
@Query("SELECT id, parent_id, own_alloc FROM folders") suspend fun rollupRows(): List<FolderRollupRow>
@Query("SELECT id, name FROM folders WHERE parent_id = :parentId") suspend fun childrenOf(parentId: Long): List<FolderRefRow>
@Query("SELECT id FROM folders WHERE parent_id = :parentId") suspend fun childIds(parentId: Long): List<Long>
@Query("SELECT id, alloc, own_alloc, file_count, direct_file_count, child_dir_count FROM folders") suspend fun statsRows(): List<FolderStatsRow>
@Query("SELECT * FROM folders ORDER BY alloc DESC, path ASC LIMIT :limit") fun observeTopFolders(limit: Int): Flow<List<FolderEntity>>
@Query("SELECT COALESCE(SUM(alloc),0) FROM folders WHERE id=:id") suspend fun allocOf(id: Long): Long
```
- `FileDao`:
```kotlin
@Query("SELECT id, name, size, alloc, mtime, inode, category, source, sub_source, compressible, protected_kind, month FROM files WHERE folder_id = :folderId") suspend fun existingInFolder(folderId: Long): List<ExistingFileRow>
@Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAll(files: List<FileEntity>): List<Long>
@Query("UPDATE files SET name=:name, path=:path, size=:size, alloc=:alloc, mtime=:mtime, ctime=:ctime, inode=:inode, category=:category, ext=:ext, source=:source, sub_source=:subSource, compressible=:compressible, protected_kind=:protectedKind, month=:month WHERE id=:id")
suspend fun updateFile(id: Long, name: String, path: String, size: Long, alloc: Long, mtime: Long, ctime: Long, inode: Long, category: Category, ext: String, source: Source, subSource: SubSource, compressible: Boolean, protectedKind: ProtectedKind, month: Int): Int
@Query("DELETE FROM files WHERE id IN (:ids)") suspend fun deleteByIds(ids: List<Long>)
@Query("SELECT COALESCE(SUM(alloc),0) FROM files") fun observeTotalAlloc(): Flow<Long>
@Query("SELECT category, SUM(alloc) AS alloc, COUNT(*) AS count FROM files GROUP BY category") fun observeByCategory(): Flow<List<CategoryAggregate>>
@Query("SELECT folder_id, COUNT(*) AS file_count, COALESCE(SUM(alloc),0) AS own_alloc FROM files GROUP BY folder_id") suspend fun directTotalsByFolder(): List<FolderDirectTotal>
@Query("SELECT COALESCE(SUM(alloc),0) FROM files") suspend fun totalAlloc(): Long
@Query("SELECT COUNT(*) FROM files") suspend fun count(): Int
@Query("SELECT COUNT(*) FROM files WHERE folder_id=:folderId") suspend fun countInFolder(folderId: Long): Int
```
(Update DAO uses explicit `updateFile` params rather than `@Update` list to keep updates small/simple; writer loops updates in the transaction.)
- `ScanDao`: `@Insert suspend fun insert(scan: ScanEntity): Long`; `@Query("UPDATE scans SET finished_at=:finishedAt, files=:files, dirs=:dirs, bytes=:bytes, free_bytes=:freeBytes, total_bytes=:totalBytes, workers=:workers, duration_ms=:durationMs, complete=:complete WHERE id=:id") suspend fun finish(...)`; `@Query("SELECT * FROM scans ORDER BY id DESC LIMIT 1") fun observeLatest(): Flow<ScanEntity?>`; same `suspend fun latest(): ScanEntity?`.
- `ReclaimDao`: `@Insert suspend fun insert(reclaim: ReclaimEntity): Long`; `@Query("SELECT COALESCE(SUM(bytes),0) FROM reclaims") fun observeTotalFreed(): Flow<Long>`; `@Query("SELECT * FROM reclaims ORDER BY ts DESC") fun observeAll(): Flow<List<ReclaimEntity>>`.
- `AppDatabase`:
```kotlin
@Database(entities = [FolderEntity::class, FileEntity::class, HashEntity::class, ImageSignatureEntity::class, TrashEntity::class, JobEntity::class, JobItemEntity::class, ArchiveEntity::class, ReclaimEntity::class, ScanEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun fileDao(): FileDao
    abstract fun scanDao(): ScanDao
    abstract fun reclaimDao(): ReclaimDao
    companion object {
        fun build(context: Context, name: String = "auditor.db"): AppDatabase // Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING).build()
        fun buildInMemory(context: Context): AppDatabase // allowMainThreadQueries not needed; in-memory builder for tests
        fun get(context: Context): AppDatabase // double-checked singleton
    }
}
```
No fallbackToDestructiveMigration (version 1 only). Enums rely on Room built-in enum↔String conversion; if KSP complains, add explicit `@TypeConverter` methods in `Converters.kt` registered via `@TypeConverters(Converters::class)`.

- [ ] **Step 1: Write failing instrumented test** `DatabaseTest.kt` (uses `AndroidJUnit4`, `ApplicationProvider.getApplicationContext<Context>()`, in-memory DB):
  - `insert and read back folder and file`: insert folder, insert file with all enum fields; `existingInFolder(folderId)` returns 1 row with same enums/month.
  - `unique path constraint fails`: inserting two files with same path throws `SQLiteConstraintException`.
  - `foreign key cascade deletes files and hashes`: insert folder+file+hash+signature; `folderDao.deleteById(folderId)`; assert `fileDao.count() == 0`; (hash/signature rows gone — query via raw `SELECT COUNT(*)` on tables using `db.openHelper.readableDatabase` or add DAO count helpers only in test via `db.query`).
  - `category aggregate query sums alloc and counts`: 2 IMAGE files (alloc 10, 20), 1 VIDEO (alloc 5) → map category→(30/2, 5/1).
  - `observeTopFolders orders by alloc desc` using `.first()` from `kotlinx.coroutines.flow.first`.
  - `reclaim total freed sums bytes`.
- [ ] **Step 2: Compile instrumented tests** (no device needed): `./gradlew :app:assembleDebugAndroidTest` → expected: succeeds after implementation, fails now with unresolved refs.
- [ ] **Step 3: Implement entities/DAOs/database** as above. Build: `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest`. Confirm generated schema at `app/schemas/dev.shreyas.storageauditor.data.db.AppDatabase/1.json`.
- [ ] **Step 4: Run instrumented tests if a device is attached** (`adb devices`): `./gradlew :app:connectedDebugAndroidTest`. Expected: all pass. If no device, record "blocked: no device attached" in `docs/qa.md` (Task 13) and rely on compile success now; rerun in Task 13.
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/data app/src/androidTest/java/dev/shreyas/storageauditor/data app/schemas
git commit -m "feat: add Room v1 schema and DAOs for scan index and dashboard"
```

---

### Task 7: `DirReconciler` — pure per-directory diff

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/DirReconciler.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/scan/DirReconcilerTest.kt`

**Interfaces:**
- Produces:
```kotlin
data class ExistingFile(val id: Long, val name: String, val size: Long, val alloc: Long, val mtimeMs: Long, val category: Category, val source: Source, val subSource: SubSource, val compressible: Boolean, val protectedKind: ProtectedKind, val month: Int)
data class FolderRef(val id: Long, val name: String)
data class FileUpdate(val id: Long, val scanned: ScannedFile)
data class DirDiff(val inserts: List<ScannedFile>, val updates: List<FileUpdate>, val deleteFileIds: List<Long>, val insertSubdirs: List<String>, val deleteSubdirIds: List<Long>)
object DirReconciler {
    fun diff(existingFiles: List<ExistingFile>, existingSubdirs: List<FolderRef>, snapshot: DirSnapshot): DirDiff
}
```
Rules:
- `snapshot.readError == true` → `DirDiff(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())` (never deletes on read failure).
- Files matched by `name`. New name → `inserts`. Existing name: compare `size, alloc, mtimeMs, category, source, subSource, compressible, protectedKind, month`; any difference → `updates` with existing id; equal → no-op (inode/ctime changes alone do not trigger update). Existing file name not present in scanned files → `deleteFileIds`. Scanned file with same name that is now a directory cannot occur in one snapshot (FS guarantees); subdir names compared separately.
- Subdirs: `snapshot.subdirs` names not in existing subdirs → `insertSubdirs`; existing subdir ids whose name not in `snapshot.subdirs` → `deleteSubdirIds`. No duplicates expected.

- [ ] **Step 1: Write failing tests** (`DirReconcilerTest.kt`): helper builders `existing(...)`, `snap(files=..., subdirs=..., readError=false)`, `scanned(name, size, mtime, ...)`.
  - `new files and subdirs are inserts`
  - `unchanged files produce empty diff` (all compared fields equal)
  - `changed size or mtime updates with same id`
  - `changed classification updates` (e.g. source OTHER → WHATSAPP_IMAGE / protectedKind → WHATSAPP_BACKUP)
  - `missing file is deleted`
  - `changed subdir set inserts and deletes folders`
  - `read error snapshot deletes nothing and inserts nothing` (existing files + subdirs present, snapshot.readError = true, empty files/subdirs → all diff lists empty)
- [ ] **Step 2: Run test to verify it fails** (`--tests "dev.shreyas.storageauditor.scan.DirReconcilerTest"`).
- [ ] **Step 3: Implement `DirReconciler.kt`**. Convert `ExistingFileRow` → `ExistingFile` with an extension mapper in `scan/DirReconciler.kt`? No — keep domain pure; writer maps rows. Use `associateBy { it.name }` maps.
- [ ] **Step 4: Run tests** → PASS.
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/scan/DirReconciler.kt app/src/test/java/dev/shreyas/storageauditor/scan/DirReconcilerTest.kt
git commit -m "feat: add per-directory reconciliation diff logic"
```

---

### Task 8: `RollupCalculator` — folder tree totals

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/RollupCalculator.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/scan/RollupCalculatorTest.kt`

**Interfaces:**
```kotlin
object RollupCalculator {
    data class Input(val id: Long, val parentId: Long?, val ownAlloc: Long, val directFileCount: Int)
    data class Output(val alloc: Long, val fileCount: Int, val childDirCount: Int)
    fun compute(folders: List<Input>): Map<Long, Output>
}
```
Behavior: `childDirCount` = number of folders whose `parentId == id` (regardless of loaded state); `alloc`/`fileCount` = own + sum of all descendant folders' own values. Handles arbitrary depth; orphans (parentId not in list) still counted in their own output; cycles must not hang (visited guard) — but valid data has no cycles.

- [ ] **Step 1: Write failing tests**: single root; nested tree from spec (root own 100/1 file; a own 200/2; b own 50/1; c child of a own 300/3 → root alloc 650 files 7 childDirs 2; a alloc 500 files 5 childDirs 1; b alloc 50 files 1 childDirs 0; c alloc 300 files 3 childDirs 0); empty folder returns zero totals.
- [ ] **Step 2: Run test → FAIL.**
- [ ] **Step 3: Implement `RollupCalculator.kt`**: build children map; iterative post-order or recursive with visited set (depth can be ~50, recursion safe; still add visited).
- [ ] **Step 4: Run test → PASS.**
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/scan/RollupCalculator.kt app/src/test/java/dev/shreyas/storageauditor/scan/RollupCalculatorTest.kt
git commit -m "feat: add folder rollup calculator"
```

---

### Task 9: `ScanDatabaseWriter` — Room persistence of directory snapshots

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/ScanDatabaseWriter.kt`
- Test: `app/src/androidTest/java/dev/shreyas/storageauditor/scan/ScanDatabaseWriterTest.kt`

**Interfaces:**
```kotlin
class ScanDatabaseWriter(private val db: AppDatabase) {
    data class WriteCounters(val filesInserted: Int = 0, val filesUpdated: Int = 0, val filesDeleted: Int = 0, val foldersInserted: Int = 0, val foldersDeleted: Int = 0)
    suspend fun ensureRoot(rootPath: String, name: String): Long // returns folder id, inserts if absent, adds to folderIds? see writeBatch
    suspend fun writeBatch(snapshots: List<DirSnapshot>, folderIds: MutableMap<String, Long>): WriteCounters
    suspend fun rollup(): Int // number of folder rows updated
}
```
Behavior:
- All methods assume caller wraps them in a Room transaction (or wrap themselves with `db.withTransaction`); implement `writeBatch` and `rollup` each inside `db.withTransaction` so instrumented tests can call directly.
- `ensureRoot`: find by path; if absent insert folder(parentId=null, path=rootPath, name); put in cache externally? Signature returns id; writer's `writeBatch` also does `folderIds[snapshot.dirPath] ?: folderDao.findByPath(...)!!.id`; for root the caller pre-populates the cache (document this). `ensureRoot` idempotent.
- `writeBatch` per snapshot:
  - Skip if `readError` (no writes, no deletes) — still count nothing.
  - Resolve folder id for `snapshot.dirPath` from `folderIds` cache or DB lookup; if missing (shouldn't happen in ordered walk), insert folder row using `snapshot.parentPath` to resolve parent id (cache or DB lookup) and cache it.
  - Load existing files (`existingInFolder`) → map to `ExistingFile`; existing subdirs (`childrenOf`) → `FolderRef`; call `DirReconciler.diff`.
  - Inserts: `FileEntity(folderId=id, name, path="${snapshot.dirPath}/$name", size, alloc, mtime=entry.mtimeMs, ctime=entry.ctimeMs, inode=entry.inode, category, ext, source, subSource, compressible, protectedKind, month)`; insertAll in chunks of 500.
  - Updates: call `fileDao.updateFile(...)` for each `FileUpdate` (path = folderPath + "/" + name; fields from scanned).
  - Deletes: `fileDao.deleteByIds` in chunks of 500.
  - Subdir inserts: insert folder rows (`parentId = id`, `path = "${snapshot.dirPath}/$sub"`, `name = sub`, rollups 0) via `insertAll`; cache returned ids keyed by path.
  - Subdir deletes: for each deleted folder id, collect full descendant id set via BFS `folderDao.childIds` (children map), delete deepest-first with `folderDao.deleteById`; remove every deleted path from `folderIds` cache. Folders cascade-delete their files (and hashes/signatures by FK cascade). Verify FK pragma is on (Room default).
  - Sum counters for the batch.
- `rollup`: load `folderDao.rollupRows()` → map to RollupCalculator.Input using direct totals from `fileDao.directTotalsByFolder()` (map folderId→(fileCount, ownAlloc); folders with no files get 0); compute outputs; load current rows via `folderDao.statsRows()`; for rows where any stored value (`alloc`, `ownAlloc`, `fileCount`, `directFileCount`, `childDirCount`) differs from computed, call `updateRollup(id, output.alloc, ownAlloc, output.fileCount, directFileCount, output.childDirCount)`; return updated count. Runs in one transaction.

- [ ] **Step 1: Write failing instrumented test** `ScanDatabaseWriterTest.kt` (in-memory DB, `runBlocking`, helper `file(name, size, mtime, class...)`, helper `snapshot(dirPath, parentPath, name, files, subdirs)`):
  - `first write inserts folder, files and subfolders with rollups`: root `/r` ensured; snapshot `/r` with 2 files (alloc 4096, 8192) + subdir "DCIM"; snapshot `/r/DCIM` with 1 file alloc 4096; write both (second batch or same batch parent-first); rollup → root alloc 16384 files 3 childDirCount 1; DCIM alloc 4096 files 1. Assert rows via DAOs.
  - `second identical write performs zero writes`: call writeBatch again with same snapshots → counters all zero; rollup returns 0 updated.
  - `changed file updates and missing file deletes`: snapshot drops one file, changes size of other → counters filesDeleted 1, filesUpdated 1, filesInserted 0; DB reflects.
  - `missing subfolder deletes whole subtree`: second batch root snapshot omits "DCIM" → foldersDeleted count includes DCIM subtree rows; assert `folders` has only root; files count 0.
  - `readError snapshot leaves rows untouched`.
  - `hash cascades`: insert hash row for a file via raw SQL, then delete file/subtree → `hashes` count 0.
- [ ] **Step 2: Compile**: `./gradlew :app:assembleDebugAndroidTest` (expect FAIL unresolved `ScanDatabaseWriter`); if device attached run `./gradlew :app:connectedDebugAndroidTest --tests "*ScanDatabaseWriterTest"`.
- [ ] **Step 3: Implement `ScanDatabaseWriter.kt`** as specified (split helper functions `deleteFolderSubtrees` and `buildFileEntity` to stay under 250 LOC; if file grows > 250 LOC split `FolderSubtreeDeleter.kt`).
- [ ] **Step 4: Verify**: `./gradlew :app:assembleDebugAndroidTest :app:testDebugUnitTest`; run connected test if device attached → PASS.
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/scan/ScanDatabaseWriter.kt app/src/main/java/dev/shreyas/storageauditor/data/db app/src/androidTest/java/dev/shreyas/storageauditor/scan/ScanDatabaseWriterTest.kt
git commit -m "feat: persist directory snapshots with reconciliation and rollups"
```

---

### Task 10: `ScanCoordinator` — scan lifecycle, batching, progress, crash/cancel safety

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/ScanProgress.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/scan/ScanCoordinator.kt`
- Test: `app/src/androidTest/java/dev/shreyas/storageauditor/scan/ScanCoordinatorTest.kt`

**Interfaces:**
```kotlin
enum class ScanPhase { ENUMERATING, WRITING, ROLLUP, DONE, FAILED, CANCELLED }
data class ScanProgress(val phase: ScanPhase, val dirsDone: Int = 0, val filesSeen: Int = 0, val bytesSeen: Long = 0, val currentDir: String? = null, val errorDirs: Int = 0, val message: String? = null)
data class ScanStats(val files: Int, val dirs: Int, val bytes: Long, val filesInserted: Int, val filesUpdated: Int, val filesDeleted: Int, val foldersInserted: Int, val foldersDeleted: Int)
data class ScanResult(val scanId: Long, val complete: Boolean, val stats: ScanStats, val durationMs: Long, val error: String? = null)
data class BatchLimits(val maxDirsPerBatch: Int = 64, val maxFilesPerBatch: Int = 2000)
class ScanCoordinator(
    private val db: AppDatabase,
    private val statProvider: StatProvider,
    private val root: String,
    private val workers: Int = ScanWalker.defaultWorkers(),
    private val freeSpaceProvider: (String) -> Pair<Long, Long> = { path -> val s = StatFs(path); s.availableBytes to s.totalBytes },
    private val limits: BatchLimits = BatchLimits(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    val progress: StateFlow<ScanProgress?>
    suspend fun scan(): ScanResult
}
```
Behavior:
1. `scan()` serialized with a `Mutex`; throws `IllegalStateException` if called concurrently. Set progress ENUMERATING zeros.
2. Insert `scans` row (startedAt=now, workers, complete=false). `writer.ensureRoot(root, root.substringAfterLast('/').ifEmpty { root })`, prefill `folderIds[root] = rootId`.
3. Collect `ScanWalker(statProvider, root, workers).snapshots().buffer(32)` on `Dispatchers.IO.limitedParallelism(1)` (single writer context); accumulate snapshots into a batch until adding another would exceed `limits.maxDirsPerBatch` or `limits.maxFilesPerBatch` → flush by calling `writer.writeBatch(batch, folderIds)` (wrapped in `db.withTransaction` inside writer) and add counters. Accumulate dirsDone/filesSeen/bytesSeen (sum of file `entry.alloc`)/errorDirs. Progress emit throttle: update `progress` at most every 100 ms (track `lastEmitAt`), phase ENUMERATING; `currentDir` = last snapshot dirPath. Also update progress once on DONE/ROLLUP.
4. After flow completes, flush remaining batch; phase ROLLUP; `writer.rollup()`; `PRAGMA optimize` via `db.openHelper.writableDatabase.execSQL("PRAGMA optimize")` inside try/catch (non-fatal); read `files = fileDao.count()`, `bytes = fileDao.totalAlloc()`; `(free, total) = freeSpaceProvider(root)`; finish scan row (complete=true, finishedAt, files, dirs, bytes, free/total, workers, durationMs=now-startedAt); phase DONE; return `ScanResult(scanId, true, stats.copy(files, bytes), durationMs)`.
5. CancellationException: in `withContext(NonCancellable)` finish scan row (complete=false, stats so far, free/total, duration), set progress CANCELLED, rethrow.
6. Other Exception: in `withContext(NonCancellable)` finish row complete=false; progress FAILED with message; return `ScanResult(scanId, false, stats, durationMs, error = message)` (do not rethrow).
7. Debug logging: `Log.i("AuditorBench", "scan files=... dirs=... durationMs=... filesPerSec=... inserted=... updated=... deleted=...")` after completion/cancel/error.

- [ ] **Step 1: Write failing instrumented tests** `ScanCoordinatorTest.kt` (in-memory DB; temp root `File(context.cacheDir, "scan-test-${UUID.randomUUID()}")`; `AndroidStatProvider`; `freeSpaceProvider = { 100L to 200L }`; `runBlocking`):
  - `first scan indexes nested tree with rollups`: seed `a.txt` (100 bytes), `DCIM/photo.jpg` (5000 bytes), `DCIM/sub/clip.mp4` (300 bytes), `.hidden` (1 byte), `Android/data/skip.bin` (excluded); scan; assert result.complete; stats.filesInserted == 4; `fileDao.count() == 4`; root folder alloc == sum of file allocs; DCIM folder contains photo.jpg with source OTHER; no row path contains `Android/data`; scans latest complete true and freeBytes 100 totalBytes 200.
  - `rescan without changes performs no file row writes`: second scan → stats.filesInserted == 0, filesUpdated == 0, filesDeleted == 0; count still 4.
  - `modified file produces one update`: append 10 bytes and `setLastModified(old+5000)` → rescan → filesUpdated == 1, inserted == 0, deleted == 0.
  - `deleted folder removes its subtree`: `DCIM.deleteRecursively()` → rescan → filesDeleted == 2, foldersDeleted ≥ 2; DB has no `DCIM` paths; folders `alloc` updated.
  - `cancelled scan is marked incomplete and keeps written rows`: use `BatchLimits(maxDirsPerBatch = 2, maxFilesPerBatch = 100)`; seed dirs `a/f.txt`, `b/f.txt`, `gate/f.bin`; wrap AndroidStatProvider in a `GatedStatProvider` whose `lstat` suspends on a `CompletableDeferred` only for paths ending `gate/f.bin` before delegating; launch `coordinator.scan()` in `async(Dispatchers.IO)`; await gate-entered, then wait (poll with timeout) until `fileDao.count() > 0` so at least one batch flushed, then cancel the scan job; join; assert the job was cancelled, latest `scans` row has `complete == false`, previously written file rows remain, and a subsequent scan on the same root completes (`complete == true`).
  - `progress reaches DONE and has seen counts`: collect `progress` in a separate coroutine (`stateIn` or `toList` with `launch`), after scan assert latest value phase DONE and filesSeen == 4.
- [ ] **Step 2: Compile** `./gradlew :app:assembleDebugAndroidTest` (expect FAIL unresolved `ScanCoordinator`); run connected test when device attached.
- [ ] **Step 3: Implement `ScanProgress.kt` and `ScanCoordinator.kt`** (use `MutableStateFlow<ScanProgress?>(null)` for progress; counters in local vars; `batch` list + flush lambda; ensure progress throttle uses injected `now`). Split batch flush/writer invocation helpers if file > 250 LOC.
- [ ] **Step 4: Verify**: `./gradlew :app:testDebugUnitTest :app:assembleDebugAndroidTest`; connected test when device attached → PASS.
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/scan/ScanProgress.kt app/src/main/java/dev/shreyas/storageauditor/scan/ScanCoordinator.kt app/src/androidTest/java/dev/shreyas/storageauditor/scan/ScanCoordinatorTest.kt
git commit -m "feat: add scan coordinator with batching, progress, cancellation and bench logging"
```

---

### Task 11: Permission gate, onboarding, app root wiring

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/permissions/AllFilesAccess.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/ui/onboarding/OnboardingScreen.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/ui/AppRoot.kt`
- Modify: `app/src/main/java/dev/shreyas/storageauditor/MainActivity.kt`

**Interfaces:**
```kotlin
object AllFilesAccess {
    fun isGranted(context: Context): Boolean // Environment.isExternalStorageManager()
    fun manageAllFilesIntent(context: Context): Intent // Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION with package: Uri "package:${context.packageName}", catch ActivityNotFoundException fallback to ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
    fun appDetailsIntent(context: Context): Intent // Settings.ACTION_APPLICATION_DETAILS_SETTINGS, package uri
}
@Composable fun OnboardingScreen(onGrantClick: () -> Unit, onAppInfoClick: () -> Unit)
@Composable fun AppRoot() // if AllFilesAccess.isGranted(context) -> DashboardRoute() (Task 12; until then placeholder Text), else OnboardingScreen
```
Onboarding: title, short copy: needs All Files Access to read shared storage metadata and manage files; nothing leaves the phone; no internet permission. Button "Grant All Files Access" → launches `manageAllFilesIntent` via `rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult())`; secondary text button "Can't find the toggle? Open App Info" → `appDetailsIntent`. Re-checks permission on every `LifecycleResumeEffect` (androidx.lifecycle.compose) and calls `onGranted` callback/state flip to show Dashboard. `AppRoot` holds `var granted by remember { mutableStateOf(AllFilesAccess.isGranted(context)) }`; `OnboardingScreen` supplies an `LaunchedEffect`/resume recheck that updates it. DashboardRoute placeholder `Text("Granted")` here; Task 12 replaces it.

- [ ] **Step 1: Implement** files above (UI task: no unit test; verified by compile + manual QA).
- [ ] **Step 2: Verify build**: `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL. If device attached: install, launch, confirm onboarding appears; press Grant → Settings all-files screen opens; grant → returns to app showing placeholder; revoke → onboarding returns.
- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/permissions app/src/main/java/dev/shreyas/storageauditor/ui app/src/main/java/dev/shreyas/storageauditor/MainActivity.kt
git commit -m "feat: add All Files Access gate and onboarding screen"
```

---

### Task 12: Stats repository, dashboard view model, dashboard screen, formatting

**Files:**
- Create: `app/src/main/java/dev/shreyas/storageauditor/data/StatsRepository.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/ui/format/ByteFormat.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/ui/dashboard/DashboardUiState.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/ui/dashboard/DashboardViewModel.kt`
- Create: `app/src/main/java/dev/shreyas/storageauditor/ui/dashboard/DashboardScreen.kt`
- Modify: `app/src/main/java/dev/shreyas/storageauditor/ui/AppRoot.kt`
- Test: `app/src/test/java/dev/shreyas/storageauditor/ui/format/ByteFormatTest.kt`
- Test: `app/src/androidTest/java/dev/shreyas/storageauditor/data/StatsRepositoryTest.kt`

**Interfaces:**
```kotlin
class StatsRepository(private val db: AppDatabase) {
    fun observeByCategory(): Flow<List<CategoryAggregate>>
    fun observeTopFolders(limit: Int = 5): Flow<List<FolderEntity>>
    fun observeLatestScan(): Flow<ScanEntity?>
    fun observeTotalAlloc(): Flow<Long>
    fun observeTotalFreed(): Flow<Long>
    suspend fun fileCount(): Int
    suspend fun dbSizeBytes(): Long // PRAGMA page_count × page_size via db.openHelper.readableDatabase (query each)
}
object ByteFormat { fun format(bytes: Long): String }
```
`ByteFormat.format`: negative → same as abs with leading "-" not expected; `< 1024` → "$bytes B"; otherwise divide by 1024 through units B, KB, MB, GB, TB with 1 decimal (`String.format(Locale.US, "%.1f %s", value, unit)`); example: 0 → "0 B"; 1023 → "1023 B"; 1024 → "1.0 KB"; 1536 → "1.5 KB"; 1048576 → "1.0 MB"; 1500000000 → "1.4 GB".

```kotlin
@Immutable data class CategorySlice(val category: Category, val alloc: Long, val count: Int)
@Immutable data class FolderItem(val path: String, val alloc: Long, val fileCount: Int)
@Immutable data class ScanSummary(val files: Int, val dirs: Int, val bytes: Long, val durationMs: Long, val complete: Boolean, val finishedAt: Long, val filesPerSec: Int)
@Immutable data class DashboardUiState(
    val scanning: Boolean = false,
    val progress: ScanProgress? = null,
    val totalAlloc: Long = 0,
    val fileCount: Int = 0,
    val categories: List<CategorySlice> = emptyList(),
    val topFolders: List<FolderItem> = emptyList(),
    val latestScan: ScanSummary? = null,
    val freedSinceFirst: Long = 0,
    val storageTotal: Long = 0,
    val storageFree: Long = 0,
    val dbSizeBytes: Long = 0,
    val error: String? = null,
)
class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    val uiState: StateFlow<DashboardUiState>
    fun scan() // launches in viewModelScope; guards re-entry while scanning
    fun refreshStorage() // updates StatFs total/free
}
```
ViewModel behavior: constructs `AppDatabase.get(app)`, `StatsRepository`, `ScanCoordinator(db, AndroidStatProvider(), StorageRoots.primaryRoot())` (create `core/StorageRoots.kt`: `object StorageRoots { fun primaryRoot(): String = Environment.getExternalStorageDirectory().absolutePath }`). Collects DB flows in `viewModelScope` + combines with mutable scanning/progress/storage state into `uiState` (use `MutableStateFlow` fields + `combine`, or `update` copy). `scan()`: if scanning return; set scanning true, error null; call `coordinator.scan()` on `Dispatchers.IO`; afterwards refresh storage + `fileCount` + dbSize; scanning false; if result.error != null set error; log via `Log.i("AuditorBench", ...)` (coordinator already logs summary; VM logs `ui dashboard files=.. totalAlloc=.. dbSize=..`). `refreshStorage()`: `StatFs(root)` on IO → totalBytes/availableBytes. Latest scan → `ScanSummary(filesPerSec = if (durationMs > 0) (files * 1000L / durationMs).toInt() else 0)`. `freedSinceFirst = observeTotalFreed()`.

`DashboardScreen` (Composable taking `state`, `onScan`, `onRefresh`): top app bar "Storage Auditor"; if `latestScan == null && !scanning` show empty state with copy "No scan yet. Scan this phone's shared storage to see what's using space." + prominent "Scan storage" button. Else:
- storage bar (used = total − free, free, total; use `LinearProgressIndicator` or simple Box bars) + text formatted with `ByteFormat.format`.
- scan card: button label "Scan storage" or "Rescan"; when scanning show `ScanProgress` (phase, files seen, dirs, formatted bytes, current folder, errorDirs) + `LinearProgressIndicator` indeterminate; cancel not exposed in M1 (scan is expected to be seconds; Task 10 supports cancellation structurally).
- "Your files: X (N files) · Trash/app trash: from DB not yet (M2) · Everything else (apps, system & protected): total − user files" — compute remainder in UI from state fields; guard negative with coerceAtLeast(0).
- category list rows: category name, count, formatted alloc, percentage of totalAlloc.
- top folders rows: path, formatted alloc, file count.
- last scan footer: files, dirs, duration (seconds with one decimal), files/sec, DB size, complete flag; if error show error text.
- `AppRoot`: when granted show `DashboardRoute()` = `val vm: DashboardViewModel = viewModel()` + `val state by vm.uiState.collectAsStateWithLifecycle()` + `LaunchedEffect(Unit) { vm.refreshStorage() }` + `DashboardScreen(state, vm::scan, vm::refreshStorage)`.

- [ ] **Step 1: Write failing tests**
  - JVM `ByteFormatTest`: cases above (0, 1023, 1024, 1536, 1048576, 1500000000 → "1.4 GB").
  - Instrumented `StatsRepositoryTest`: in-memory DB seeded with 2 folders + 3 files + scan row + reclaim row; assert each flow/function: categories aggregated, top folders ordered, latest scan, total alloc, total freed, fileCount, dbSizeBytes > 0.
- [ ] **Step 2: Run/compile to verify failing** (`--tests "*ByteFormatTest"` FAIL; `:app:assembleDebugAndroidTest` FAIL).
- [ ] **Step 3: Implement** repository, formatting, UI state, view model, screen, `StorageRoots.kt`, AppRoot wiring.
- [ ] **Step 4: Verify**: `./gradlew :app:testDebugUnitTest :app:assembleDebug` PASS; connected `StatsRepositoryTest` when device attached PASS.
- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/shreyas/storageauditor/core/StorageRoots.kt app/src/main/java/dev/shreyas/storageauditor/data/StatsRepository.kt app/src/main/java/dev/shreyas/storageauditor/ui app/src/test/java/dev/shreyas/storageauditor/ui app/src/androidTest/java/dev/shreyas/storageauditor/data
git commit -m "feat: add dashboard repository, view model and storage breakdown screen"
```

---

### Task 13: M1 device verification, benchmarks, docs

**Files:**
- Create: `README.md`
- Create: `docs/qa.md`
- Create: `docs/benchmarks.md`
- Create: `artifacts/.gitkeep`

**Interfaces:** none (verification + documentation task).

- [ ] **Step 1: Full verification commands**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```
Expected: all unit tests pass, APK built.
If device attached (`adb devices` lists a device):
```bash
./gradlew :app:connectedDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.shreyas.storageauditor/.MainActivity
```
Complete onboarding on device. Then in the app run a **read-only scan of real storage** (only if user has plugged in their phone and agreed — it only reads metadata; nothing is modified): wait for completion, record on-screen numbers. Capture evidence:
```bash
mkdir -p artifacts
adb exec-out screencap -p > artifacts/m1-dashboard.png
adb logcat -d -s AuditorBench > artifacts/m1-bench-logcat.txt
adb shell dumpsys dbinfo dev.shreyas.storageauditor > artifacts/m1-dbinfo.txt
```
Then run a second scan (rescan) and capture `adb logcat -d -s AuditorBench` again; verify rescan logs `updated=0 deleted=0 inserted=0` when nothing changed.

- [ ] **Step 2: Fill `docs/benchmarks.md`** with the measured run (phone model/Android version/cores, file count, directory count, first scan duration & files/sec, rows inserted, rescan duration & rows written, DB size, peak memory if observed, dashboard query feel). If no device was attached, leave the table with header and a "pending device connection" note; do not invent numbers.
- [ ] **Step 3: Write `docs/qa.md`** recording: commands run, pass/fail, device info, what was verified on device vs compiled-only, known gaps (instrumented tests pending device).
- [ ] **Step 4: Write `README.md`**: project purpose (one paragraph), current milestone status (M0–M1 done; M2+ planned), build/test/install commands, link to spec and plans, policy (no internet, never touch protected dirs, metadata-only scan), directory map.
- [ ] **Step 5: Commit**

```bash
git add README.md docs artifacts
git commit -m "docs: record M1 verification, benchmarks and QA evidence"
```

---

## Self-Review Notes

- **Spec coverage (M0–M1 portion):** scan engine §7.3 → Tasks 4,5,7,8,9,10; safety model §7.2 → Tasks 2,5 (exclusions; protected-dir skip in walker; own-app dir handled in M2 when trash exists — note: `ScanWalker` default `excluded` only covers `SafePaths.isExcludedRelative`; own-app dir `Android/media/<pkg>` is not excluded from indexing yet because no trash exists in M1; Task 5 must accept an `excluded` predicate so M2 can pass a lambda that also excludes `isOwnAppDir`; no M1 code writes trash so nothing is indexed from it yet); schema §7.4 → Task 6 (with documented refinements); query/dashboard §7.5/7.12 → Tasks 11,12; permissions/onboarding → Task 11; benchmarks/perf §7.15 → Task 13; testing §8 → each task + Task 13. M2–M6 items intentionally out of scope (later plans).
- **Deferred spec items not in this plan:** own-app trash dir exclusion wiring (M2 with TrashStore), protected folders/WhatsApp backup selection guards (M2 planners), `PRAGMA optimize` + manual compact UI (optimize done in Task 10; compact index UI M2).
- **Type consistency check:** `ExistingFileRow` maps to `ExistingFile` in writer; `FolderRefRow` → `FolderRef`; `FolderStatsRow` fields used by writer rollup match Task 6 (updated shape defined in Task 9 step 3); `ScanProgress`/`ScanResult`/`ScanStats` shared by Tasks 10 & 12; `CategoryAggregate` shared by Tasks 6 & 12.
- **Review Focus mapping:** (1) Tasks 5 & 7 tests; (2) Tasks 7, 9, 10 tests; (3) Task 2 tests; (4) Task 3 tests; (5) Task 5 tests.
