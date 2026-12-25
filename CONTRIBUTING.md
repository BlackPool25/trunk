# Contributing to Trunk

Thanks for wanting to improve Trunk.

## Ground rules

- Trunk is licensed under GPL-3.0. By contributing you agree your changes are released under the same license.
- Keep trunk **offline**: no `INTERNET` permission, no analytics, no network libraries.
- Scans stay **metadata-only**. Reading file contents belongs to explicit user actions.
- Never touch Android system directories, `Android/data`, `Android/obb`, `Android/sandbox`, or other apps' private data.
- Every storage mutation must go through the safety guards and be reversible through Trash until purge.
- Design changes follow `DESIGN.md` (Calm Grove, Material 3 Expressive, tokens only, measured contrast, accessible copy).

## Development

Requirements: JDK 17+ (21 tested), Android SDK with platform `android-37.2` and build-tools 36.0.0. The Gradle wrapper downloads Gradle 9.6.0.

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleDebugAndroidTest   # compiles instrumented tests
./gradlew :app:connectedDebugAndroidTest  # requires an attached device
```

Before opening a pull request:

1. Unit tests pass, debug APK builds, instrumented tests compile.
2. New pure logic has JVM tests; new database or scan behavior has instrumented tests (or a note that a device was unavailable).
3. UI changes were checked in light and dark, 200% font scale, and against the accessibility rules in `DESIGN.md`.
4. Copy follows the voice rules in `DESIGN.md` and `docs/design.md` (sentence case, verb-first buttons, no "Oops"/exclamation marks, honest numbers).
5. Docs updated if behavior, permissions, schema or roadmap changes.

## Code style

- Kotlin, 4-space indentation, files focused on one responsibility (aim for under 250 lines).
- No `!!` on nullable platform data; handle failures with typed results or explicit errors.
- Database access off the main thread; single serialized writer for scans; pure diff/classification logic stays in testable functions.
- Strings live in `res/values/strings.xml` when added to UI (v0.2 cleanup moves the remaining hardcoded strings).
- Commit messages: imperative summary, e.g. `fix: avoid walker deadlock on wide directory fan-out`.

## Reporting bugs

Include phone model, Android version, steps to reproduce, expected vs actual behavior, and whether the issue concerns scan accuracy, performance, UI, or data safety. Do not attach personal photos or WhatsApp content; synthetic examples are best.

## Security and privacy

This app handles personal storage metadata, so privacy issues are taken seriously. If you find a path-safety, deletion or data-exposure issue, describe the smallest reproduction and the affected code path before sharing any logs that contain personal filenames.
