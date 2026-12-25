# Scan Benchmarks

No device-measured numbers are published yet. This file is the template to fill from a real phone; do not invent values.

## Device under test

| Field | Value |
|---|---|
| Phone model | _pending_ |
| Android version | _pending_ |
| CPU cores / RAM | _pending_ |
| Storage type | _pending_ |
| Build | debug v0.1 |

## Scans

| Run | Files indexed | Dirs | First scan? | Duration | Files/sec | Rows inserted | Rows updated | Rows deleted | Free / total |
|---|---|---|---|---|---|---|---|---|---|
| 1 | | | yes | | | | | | |
| 2 (no changes) | | | no | | | | | | |
| 3 (after adding one test file) | | | no | | | | | | |

## Database and memory

| Metric | Value |
|---|---|
| DB size (`PRAGMA page_count × page_size`) | _pending_ |
| `dumpsys dbinfo` pool/config notes | _pending_ |
| Peak memory (`dumpsys meminfo`) | _pending_ |

## How to capture

```bash
adb logcat -c
# run a scan in the app
adb logcat -d -s AuditorBench
adb shell dumpsys dbinfo dev.shreyas.storageauditor > artifacts/v01-dbinfo.txt
adb exec-out screencap -p > artifacts/v01-dashboard.png
```

`AuditorBench` log lines:

```
scan files=<n> dirs=<n> durationMs=<ms> filesPerSec=<n> inserted=<n> updated=<n> deleted=<n>
dashboard files=<n> totalAlloc=<bytes> dbSize=<bytes>
```

## Targets

| Metric | Target |
|---|---|
| Typical phone (20k–60k files), first scan | 1.5–6 s |
| 100k files, mid-range | ≤ 10 s |
| Rescan with no changes | Comparable walk time, zero file-row writes |
| Dashboard aggregate queries | < 50 ms |
| Filtered page query (v0.2) | < 30 ms |
| Index size for 100k files | Guideline under 40–60 MB including indices |
