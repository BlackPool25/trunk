# Licenses

## Trunk

Trunk's source code is licensed under the **GNU General Public License, version 3 (GPL-3.0-only)** — see `LICENSE`.

You may read, build and share Trunk, and you may modify it, provided any copy or modified version you distribute is also released under the GPL-3.0 and ships its complete source code. You cannot turn Trunk (or a derivative) into closed-source or proprietary software.

Copyright (C) 2026 Shreyas S Joshi.

## Bundled fonts (SIL Open Font License 1.1)

| Font | Used for | Authors | License text |
|---|---|---|---|
| Bricolage Grotesque | Display and screen titles | The Bricolage Grotesque Project Authors | `docs/licenses/fonts/BricolageGrotesque-OFL.txt` |
| Instrument Sans | UI and body text | The Instrument Sans Project Authors | `docs/licenses/fonts/InstrumentSans-OFL.txt` |
| Geist Mono | Figures, sizes, paths and data | The Geist Project Authors | `docs/licenses/fonts/GeistMono-OFL.txt` |

The font files are bundled in `app/src/main/res/font/` unmodified.

## Libraries and iconography (Apache License 2.0)

- **AndroidX / Jetpack** (Compose, Room, Lifecycle, Activity, ExifInterface)
- **AndroidX Media3** (Transformer, Effect, Common — video transcoding on device)
- **Kotlinx Coroutines**
- **Material 3, Material Symbols and Material Icons** — the vector icons in `app/src/main/res/drawable/ic_*.xml` are derived from Material Symbols / Material Icons.

Apache-2.0 components are compatible with distribution inside this GPL-3.0 application.

No network, analytics or advertising libraries are distributed with this app. Video/audio encoding uses Android's on-device MediaCodec and Media3 Transformer; no codec binaries are bundled.
