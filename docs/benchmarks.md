# Trunk — Scan Benchmarks

> Fill from a **real device** run. Never invent numbers here. Until a device is attached, this file is a template.

## Device under test

| Field | Value |
|---|---|
| Phone model | _pending device_ |
| Android version | _pending_ |
| CPU cores / RAM | _pending_ |
| Storage type | _pending_ |
| App build | debug 0.1.0 (Plan 1) |

## Scans

| Run | Files indexed | Dirs | First scan? | Duration | Files/sec | Rows inserted | Rows updated | Rows deleted | Free/total (scan row) |
|---|---|---|---|---|---|---|---|---|---|
| 1 | | | yes | | | | | | |
| 2 (no changes) | | | no | | | | | | |
| 3 (after adding 1 test file) | | | no | | | | | | |

## Database & memory

| Metric | Value |
|---|---|
| DB file size (PRAGMA page_count × page_size) | _pending_ |
| `dumpsys dbinfo` pool/config notes | _pending_ |
| Peak RSS (optional, `adb shell dumpsys meminfo`) | _pending_ |

## How to capture

```bash
adb logcat -c
# run scan in app
adb logcat -d -s AuditorBench
adb shell dumpsys dbinfo dev.shreyas.storageauditor > artifacts/m1-dbinfo.txt
adb exec-out screencap -p > artifacts/m1-dashboard.png
```

`AuditorBench` log line format:
`scan files=<n> dirs=<n> durationMs=<ms> filesPerSec=<n> inserted=<n> updated=<n> deleted=<n>`
`dashboard files=<n> totalAlloc=<bytes> dbSize=<bytes>`

## Target vs measured

| Metric | Target (§7.15) | Measured |
|---|---|---|
| Typical phone 20k–60k files | ~1.5–6 s | _pending_ |
| 100k files mid-range | ≤ 10 s | _pending_ |
| Rescan (no changes) | comparable walk, zero file-row writes | _pending_ |
| Dashboard aggregate queries | < 50 ms | _pending_ |
