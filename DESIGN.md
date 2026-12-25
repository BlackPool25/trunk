# Trunk Design System

**Trunk** — *Storage, accounted for.*
Android 11–16 · Jetpack Compose · Material 3 Expressive (`material3 1.5.0`, Compose BOM `2026.12.00`).
Visual direction: **Calm Grove**.

## 0. References and research

- **Android design baseline:** Material 3 Expressive (research: 46 studies, 18k+ participants) — spring-based `MotionScheme`, expressive button groups/toggle groups/split buttons, shape morphing, `LoadingIndicator`, wavy progress, Material Shapes. Guidance applied: one hero per screen, keep lists and navigation familiar, dense tools should default to routine motion and use expressive motion for hero moments only.
- **Fonts (OFL 1.1, bundled):** Bricolage Grotesque, Instrument Sans, Geist Mono (`google/fonts`, licenses in `docs/licenses/fonts/`). No runtime font download because the app has no internet permission.
- **Icons:** Material Symbols / Material Icons vector paths (Apache-2.0) exported as local drawables; no icon library dependency and no emoji as icons.
- **Charts:** a custom Compose Canvas implementation is used for the storage bar and the squarified treemap (arriving with Explore); Vico 3.3.1 was evaluated and not needed.
- **Naming:** "Trunk" — keepsake trunk and tree trunk; five letters, verbable, fits the grove direction.

## 1. Atmosphere & Identity

A quiet, well-kept storage instrument: warm sage-paper surfaces, deep pine for action, clay for the reclaimable moment, soft rounded geometry and precise mono figures. It should feel like a trusted ledger for your phone — calm, legible, honest — never like a "booster" or a junk-sweeper.

**Signature mark:** three fanned keepsake cards — mint and clay cards behind a sage-cream card with a negative-space T, a mint folded corner and flat pine offset shadows. **Signature UI:** the rounded **treemap** ("the Trunk map", arrives with Explore) and the **segmented storage bar** anchored by the large tabular free-space figure. One hero per screen; lists, filters and navigation stay familiar.

**Voice:** plain, concrete, numbers-first, honest.
- Sentence case; verb-first buttons (`Scan storage`, `Move to Trash`, `Purge 4.2 GB`).
- Numbers over adjectives: `Reclaimable 12.4 GB · after trash purge`, not "Huge savings!".
- Honest labels: `Everything else` explains apps/system/protected data; `Originals are in Trash — restore for 30 days`.
- Never: "junk", "boost", "optimize your phone", exclamation marks, "Oops", "successfully", "Please", "Are you sure?", OK/Yes/No dialog buttons, emoji, marketing fluff.
- Errors say what failed and the next step: `Scan didn't finish: <reason>. Try again.`
- One word per thing: Trash, Move to Trash, Purge, Reclaimable, Compress, Archive, Keep, Protected, Backup, Scan.

## 2. Color

### Semantic palette (Calm Grove)

| Role | Token | Light | Dark | Usage |
|---|---|---|---|---|
| Background | `--bg` | `#F3F6F0` | `#0F1512` | App canvas |
| Surface | `--surface` | `#FCFEFB` | `#16201A` | Cards, sheets, nav bar |
| Surface raised | `--surface-raised` | `#E6EDE3` | `#1E2B23` | Info cards, icon tiles, tracks |
| Outline | `--outline` | `#C9D5C5` | `#3A4A40` | Hairline borders, dividers |
| Outline strong | `--outline-strong` | `#75857B` | `#6B7C71` | Input/control boundaries (≥3:1) |
| Ink | `--ink` | `#14201A` | `#E8F0E8` | Primary text |
| Ink muted | `--ink-muted` | `#56655B` | `#A2B3A7` | Secondary text, captions |
| Primary | `--primary` | `#1D6B4C` | `#8BD8B1` | Filled primary actions, active states |
| On primary | `--on-primary` | `#FFFFFF` | `#003822` | Content on primary |
| Primary container | `--primary-container` | `#C6E9D4` | `#1E4D36` | Selected nav pill, tonal fills |
| On primary container | `--on-primary-container` | `#052F1C` | `#C6E9D4` | Content on primary container |
| Secondary | `--secondary` | `#53685C` | `#B8CFC0` | Supporting tones |
| Secondary container | `--secondary-container` | `#D7E7DB` | `#3A4D41` | Folder tiles, tonal chips |
| On secondary container | `--on-secondary-container` | `#111F18` | `#D4E8DA` | Content on secondary container |
| Tertiary / reclaim accent | `--accent` | `#B4501F` | `#FFB18F` | Clay: reclaimable, savings, highlights |
| Tertiary container | `--accent-container` | `#FFDBCA` | `#5A2A12` | Reclaim chips and cards |
| On tertiary container | `--on-accent-container` | `#3A1200` | `#FFDBCA` | Content on accent container |
| Error | `--error` | `#B3261E` | `#FFB4AB` | Failures and destructive emphasis |
| Error container | `--error-container` | `#F9DEDC` | `#93000A` | Error cards and banners |
| On error container | `--on-error-container` | `#410E0B` | `#FFDAD6` | Error text on container |
| Scrim | `--scrim` | `#000000` | `#000000` | Modal scrims |

**Measured contrast (WCAG relative luminance, computed 2026-12-25):** light ink/bg 15.39, ink/surface 16.55, muted/surface 6.08, muted/raised 5.16, onPrimary/primary 6.44, onPrimaryContainer/primaryContainer 11.20, onAccentContainer/accentContainer 12.82, accent/surface 5.04, error/surface 6.45. Dark ink/surface 14.38, muted/surface 7.60, muted/raised 6.70, onPrimary/primary 7.90, onAccentContainer/accentContainer 9.15, accent/surface 9.51, error/surface 9.85. All body/label pairs meet 4.5:1; large text and UI graphics meet 3:1. Re-measure pairs after any token change.

### Category tones

Categories always pair color with an icon and a text label. `fill` is used for bars and dots (≥3:1 against the surface on light); `container` + `onContainer` are used for icon tiles and treemap cells.

| Category | Light fill / container / onContainer | Dark fill / container / onContainer | Measured onContainer/container (L / D) |
|---|---|---|---|
| Images | `#C05F32` / `#FBE4D8` / `#3A1606` | `#FFB18F` / `#4A2A1B` / `#FFDBCA` | 13.25 / 9.91 |
| Videos | `#9C3D64` / `#F7DCE6` / `#3A0D1F` | `#F2A0C0` / `#45202E` / `#FFD9E6` | 12.99 / 10.89 |
| Audio | `#6F5BB0` / `#E8E1F7` / `#201541` | `#C7B6FF` / `#2E2750` / `#E8E0FF` | 13.29 / 10.86 |
| Documents | `#3E6F8E` / `#D9EAF2` / `#0E2A3A` | `#9CC6E8` / `#16303F` / `#D9ECF7` | 12.05 / 11.31 |
| WhatsApp | `#2E8B57` / `#D5EFDF` / `#0B2E1B` | `#7FD9A6` / `#143A25` / `#D5F5E2` | 12.13 / 10.83 |
| Apps / APKs | `#5A6B7C` / `#DFE7EE` / `#1B2833` | `#A9BCCB` / `#22313D` / `#E1EAF1` | 12.02 / 10.95 |
| Archives | `#8A6A2F` / `#F3E7CF` / `#33240A` | `#E6C07A` / `#3B2D11` / `#F7E7C7` | 12.27 / 10.97 |
| Other | `#7B857C` / `#E5EAE5` / `#232A24` | `#B9C4BA` / `#26302A` / `#E4EBE5` | 12.07 / 11.25 |

### Rules

- Components use semantic tokens only; no raw hex. New roles are added to the table first.
- One filled primary action per view. Clay (`--accent`) marks reclaimable/savings highlights; error is reserved for failures and destructive controls.
- Fixed brand palette by default. An optional Settings toggle "Use wallpaper colors" (off by default, later release) can map dynamic Material You colors onto the same roles; category tones stay fixed so the map stays legible.
- Treemap cells use `container` + `onContainer`; bars and dots use `fill`.

## 3. Typography

Three bundled OFL variable families (licenses in `docs/licenses/fonts/`):
- Display: **Bricolage Grotesque** (`res/font/bricolage_grotesque.ttf`)
- UI/body: **Instrument Sans** (`res/font/instrument_sans.ttf`)
- Data: **Geist Mono** (`res/font/geist_mono.ttf`)

| Role | Compose style | Family | Size / line / weight | Tracking | Usage |
|---|---|---|---|---|---|
| Hero figure | `displayLarge` | Geist Mono | 46 / 50 / 500 | -0.02em | Free-space figure only |
| Brand title | `displaySmall` | Bricolage | 34 / 40 / 600 | -0.01em | Large brand moments |
| Screen title | `headlineMedium` | Bricolage | 28 / 34 / 600 | -0.01em | Screen and app-bar titles |
| Section | `titleLarge` | Instrument Sans | 20 / 26 / 600 | 0 | Section headings |
| Row/card title | `titleMedium` | Instrument Sans | 17 / 23 / 600 | 0 | Category and folder names |
| Body large | `bodyLarge` | Instrument Sans | 16 / 24 / 400 | 0 | Onboarding and lead copy |
| Body | `bodyMedium` | Instrument Sans | 15 / 22 / 400 | 0 | Standard copy |
| Caption | `bodySmall` | Instrument Sans | 13 / 18 / 400 | 0 | Meta and helper text |
| Button | `labelLarge` | Instrument Sans | 15 / 20 / 600 | 0.1sp | Primary/tonal buttons |
| Label | `labelMedium` | Instrument Sans | 13 / 17 / 500 | 0 | Chips, small controls |
| Micro label | `labelSmall` | Instrument Sans | 12 / 16 / 500 | 0.2sp | Nav labels, dense labels |
| Overline | `labelSmall` + 1.2sp | Instrument Sans | 12 / 16 / 500 | 1.2sp | Only small uppercase labels (`FREE SPACE`) |
| Data | `MonoStyle` | Geist Mono | 13 / 18 / 500 | 0 | Sizes, counts, paths, index stats |

### Rules

- Tabular figures for every number: Geist Mono is fixed-width, so digits never shift.
- No weight below 400 under 18 sp; 500–600 carry hierarchy.
- Sentence case; uppercase only for the micro-label pattern (≤ 12 sp) with positive tracking.
- Body copy ≥ 15 sp on mobile; respect font scale up to 200% (no fixed-height text containers); dense rows ellipsize on one line and the full value is reachable in a detail sheet.
- Typographic punctuation in UI strings: `…`, `·`, `—`, `’`.

## 4. Spacing & Layout

- Base unit **4 dp**; tokens `2, 4, 8, 12, 16, 20, 24, 32, 48`.
- Screen gutter **16 dp**; card padding 20–24 dp (hero 24, info 16); gaps inside a group 4–8 dp, between groups 20–32 dp; section headings top 8 / bottom 4.
- Shapes: `extraSmall 8dp` · `small 12dp` · `medium 20dp` · `large 28dp` · `extraLarge 36dp`. Cards 28 dp; info cards 20 dp; icon tiles 14 dp (44×44 dp); bottom bar 32 dp; primary buttons pill 28 dp, height 56 dp; sheets top corners 28 dp.
- Touch targets ≥ 48 dp (rows ≥ 56 dp, nav 64 dp, buttons 56 dp).
- Edge-to-edge: `enableEdgeToEdge()`; content applies `statusBarsPadding()`; bottom bar applies `navigationBarsPadding()`; Scaffold content insets are zero and spacing comes from bar measurement.
- **4-tab floating pill bottom bar:** Home · Explore · Clean · History. Home owns the primary scan action.
- **Home composition (v1.0):** logo header (Trunk emblem in a 15 dp rounded square, title, tagline, Settings gear) → HeroCard (overline, hero figure, free-of line, animated segmented bar, accounting line, Scan / Re-index button, progress/status line) → optional error card → cleanup shortcut card ("N cleanup picks · X" → Clean) → "What's in your storage" rows with animated bars → "Biggest folders" rows (root excluded) → "Everything else" card → footnote (reclaim total, index stats).
- **Compact screen pattern (v1.2, every content screen):** title row = back (optional) · title · view switch when relevant · ⓘ; then at most one primary control row (search + filter/sort icon with active-count badge on Explore); active filter chips appear only when non-default and are removable, with Clear; a single-line meta summary replaces tall header cards; explanations, stats and secondary actions live in a scrollable `ModalBottomSheet` opened from ⓘ; tool options (presets, period grouping, compressible-only) collapse into one compact row of dropdown/small switch; destination is a one-line strip "Saves to … · Change"; bulk actions (Select all shown / Deselect shown) appear in the contextual bottom basket bar only when something is selected. Map mode hides filter chrome.
- **Explore composition (v1.2):** title row with compact two-icon List/Map switch and ⓘ; search field + filter & sort icon; active chips when used; one-line meta; "Files" heading; rows where the row opens Preview and the 48 dp circle toggles basket selection. **Map:** breadcrumb chips + Up, summary card and rounded squarified treemap (3 dp gaps, 12 dp corner radius, labels/sizes only when the block is big enough), folder blocks zoom in, file blocks open Preview. **Filter & sort sheet:** Category chips (All + 7 categories), Sort chips (5 orders), Reset, "Show N files".
- **Clean composition (v1.1):** header → index strip ("Index updated …" + Re-index) → active-job banner → Photo & duplicate check card (progress / check button / result rows for Duplicate files, Similar photos and Blurry photos) → Suggested cleanups cards (icon tile, title, one-line reason, count · size) → Tools rows (WhatsApp, Archive by period, Archives, Compress photos/audio/video, App caches). Every tool opens a review list with an explicit selection bar and confirmation.
- **Similar & blurry photo review (v1.1):** similar groups are horizontal rows of 156 dp tiles, each with a 2 dp state border (primary = Kept, error = ticked for Trash, outline = kept extra), a Kept pill or Blurry/Soft badge, megapixels, sharpness %, lighting and quality. The group header states the keeper reason and moving count. Blurry photos are a single blurriest-first list with sharpness %/lighting badges and metric lines in preview.
- Content wraps naturally; long strings truncate with a path to the full value; RTL uses logical start/end padding.

## 5. Components

### Implemented (v0.1 → v1.0)

- **TrunkBottomBar** — floating `Surface` (32 dp radius, surface, 10 dp shadow, 16 dp horizontal / 8 dp vertical margins) around a 64 dp Row of four tabs: 22 dp icon + 12 sp label using `selectable` with `Role.Tab` inside a `selectableGroup`. Selected tab gets a 28 dp-radius `primaryContainer` pill and `onPrimaryContainer` content; unselected uses `onSurfaceVariant`; 64 dp targets; icons decorative. Press ripple; selected pill colour and icon scale spring-animate in v1.0 (160–220 ms).
- **HeroCard** — `Surface` 28 dp radius, `--surface`, 1 dp `--outline` at 45% alpha. Structure: overline → `displayLarge` figure → "free of …" → `StorageBar` → accounting summary → 56 dp pill primary `Button` → status line. States: loading (`—`, "Reading storage…"), populated, scanning (disabled button with 18 dp ring + "Scanning…"; indeterminate 6 dp rounded progress bar; live seen count/bytes/folder), empty (privacy helper line), error (separate `ErrorCard`). Accessibility: all values are text; button label switches to "Scanning…" while disabled. Motion: standard press ripple; the expressive spring on data change and the reclaim chip arrive with v0.2.
- **StorageBar** — Canvas, 14 dp high, pill segments with 3 dp gaps: category fills in descending size, then Everything else (`--outline`), then Free (`--surface-variant`); segments narrower than a gap are skipped; empty state is one `--surface-variant` pill. Never the only cue: the accounting summary states the same numbers. Segment fractions animate toward new values (550–650 ms, fast-out-slow-in).
- **CategoryRow** — 44 dp tonal icon tile + `titleMedium` label + caption "N files · P% of your files" + 4 dp proportion bar (track `--surface-variant`, fill category `fill`) + mono size. Tapping opens the category browser; the proportion bar animates with the storage bar.
- **FolderRow** — 44 dp `secondaryContainer` folder tile, folder name (`titleMedium`, one-line ellipsis), relative path (`bodySmall`, ellipsis; "Internal storage" for root), right column with mono size and file count.
- **InfoCard** ("Everything else") and **ErrorCard** — `Surface` 20 dp radius, `surfaceVariant` at 55% or `errorContainer`, title + body. InfoCard only appears once a scan exists.
- **PrimaryButton** — 56 dp pill, `primary`/`onPrimary`; disabled `primaryContainer`/`onPrimaryContainer`; loading variant with ring; verb-first sentence-case label.
- **OnboardingScreen** — 88 dp Trunk logo emblem (rounded 26 dp), "Trunk" + tagline, lead copy, "One permission" card, 56 dp "Grant All Files Access" button, "Can't find the toggle? Open App Info" text button. Re-checks permission on resume; falls back to App Info settings when the direct intent is unavailable. The same logo appears in the Home header and Settings → About.
- **SectionTitle / FirstScanNote / FootNote** — typographic and tonal patterns from §3–§4.

### Shared primitives shipped in v1.0

`TrunkCheckbox` (48 dp target, spring scale, sound) · `PickFileRow` · `SelectionActionBar` (count, bytes, scope note, one clearly named action) · `TrashConfirmDialog` · `ScreenHeader` · `InfoCard` · `DestinationRow` · `TreemapCanvas` · `UndoSnackbar` · Job progress + result cards · PreviewDialog with a contextual action.

## 6. Motion & Interaction

`MaterialExpressiveTheme` with `MotionScheme.standard()` for routine UI; expressive spring specs are used explicitly for hero and success moments.

| Type | Value | Usage |
|---|---|---|
| Press | ripple; scale `0.96` on custom surfaces; 100–150 ms ease-out | Buttons, rows, tabs |
| Standard | `MotionScheme.standard()` springs, ~200–300 ms | Tab change, sheet open, list updates |
| Expressive hero | `MotionScheme.expressive()` spatial spring, ~400–600 ms, no bounce | Scan-complete hero update, reclaim chip, treemap zoom, job success |
| Fade | opacity 150–200 ms ease-out | Content swaps, reduced-motion fallback |

Rules: motion only for state change, spatial continuity or feedback; never per-tap decoration; no entrance animations on first mount; one hero moment per screen; every animated change leaves a static cue (label, icon, color). **Reduced motion:** when the system animator scale is off / remove animations is on, only crossfades run; treemap zoom becomes an instant breadcrumb swap. **Haptics:** confirm on completed scan/cleanup, reject on failure, light tick for selection; respects system touch-vibration settings.

**Sound pack (v1.0, on by default, toggle in Settings):** six short synthesized tones generated on device into cache (no audio assets) and played with `SoundPool` on `USAGE_ASSISTANCE_SONIFICATION`: select tick (760 Hz), deselect tick (470 Hz), confirm (620→930 Hz), trash (250→165 Hz), done (660→880→1320 Hz) and error (330→260 Hz). Sounds are suppressed in silent/vibrate ringer mode, respect the Settings toggle, and never play on scrolling. Haptic confirmation remains the system default.

## 7. Depth & Surface

**Strategy: tonal shift + hairline borders; no glass, no gradients, no shadows on content.**

| Level | Light | Dark | Usage |
|---|---|---|---|
| Canvas | `#F3F6F0` | `#0F1512` | Background |
| Card | `#FCFEFB` + 1 dp `#C9D5C5` at 45% | `#16201A` + 1 dp `#3A4A40` at 45% | Hero, sheets, content cards |
| Raised tonal | `#E6EDE3` (55–100%) | `#1E2B23` | Info cards, tracks, tonal fills |
| Floating chrome | `#FCFEFB`, 10 dp shadow, 32 dp radius | `#16201A`, 10 dp shadow | Bottom nav bar only |

Density is comfortable; concentric radii (28 dp card with 14 dp tiles inside ~12 dp padding); no card inside a card without a tonal shift.

## 8. Accessibility

WCAG 2.2 AA targets apply to every screen:

- Text contrast ≥ 4.5:1, large text and UI graphics ≥ 3:1 (measured pairs in §2).
- Touch targets ≥ 48 dp with separation (nav tabs 64 dp, buttons 56 dp, icon buttons 48 dp).
- Color is never the only carrier: categories pair color with icon and label; the storage bar has a textual summary; states use text/icon.
- TalkBack: visible labels on controls; icons decorative unless they are the only control, in which case the accessible name names the action.
- Decoding and database work never run on the main thread.
- Text survives 200% font scale; fixed heights only on buttons, tiles and the nav bar.
- Reduced motion and silent/vibrate modes are honored; destructive actions are reversible through Trash.

Known limitations in v1.0:

| Item | Location | Note | Target |
|---|---|---|---|
| No on-device visual QA yet | App-wide | No physical device was attached while building; run the checklist in `docs/testing.md` (200% font scale, landscape, TalkBack, animations, sounds) | next device run |
| Jobs run in-process | `jobs/JobRunner.kt` | No foreground service, pause or resume; Cancel is available and interrupted jobs are marked failed on next launch | after 1.0 |
| Uninstalled-app leftovers not detected | Clean | `Android/data` and `Android/obb` stay excluded from scans by design | optional Usage Access approach |
| Video Fit-under presets fixed | `jobs/VideoPresets.kt` | 16 MB and 50 MB only; no custom size entry; H.264/AAC only | after 1.0 |
| HEIC/HEIF photos not re-encoded | `jobs/PhotoCompressor.kt` | Only JPEG and PNG are re-encoded to WebP | if encoders allow |
| Photo picking has no face, closed-eye or aesthetic scoring | `clean/PhotoQuality.kt` | Scores sharpness (best tiles, Laplacian, Tenengrad), lighting, resolution and detail; no ML models are bundled | if a small on-device model is ever added |
| Blur thresholds not calibrated on a real library | `clean/PhotoQuality.kt` | Synthetic tests pass; preview and Undo before deleting; only Very blurry is pre-ticked | next device run |
| Compact v1.2 layouts not screenshot-verified on a device | Browser, review screens, sheets | Built and unit-tested only; check spacing, chips wrapping, sheet height and 200% font scale on the phone | next device run |
