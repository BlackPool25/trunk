# Trunk Design System

**Trunk** — *Storage, accounted for.*
Android 11–16 · Jetpack Compose · Material 3 Expressive (`material3 1.5.0`, Compose BOM `2026.12.00`).
Visual direction: **Parchment & Ember** (v1.3) — Trunk's keepsake identity.

## 0. References and research

- **Android design baseline:** Material 3 Expressive (research: 46 studies, 18k+ participants) — spring-based `MotionScheme`, expressive button groups/toggle groups/split buttons, shape morphing, `LoadingIndicator`, wavy progress, Material Shapes. Guidance applied: one hero per screen, keep lists and navigation familiar, dense tools should default to routine motion and use expressive motion for hero moments only.
- **Fonts (OFL 1.1, bundled):** Bricolage Grotesque, Instrument Sans, Geist Mono (`google/fonts`, licenses in `docs/licenses/fonts/`). No runtime font download because the app has no internet permission.
- **Icons:** Material Symbols / Material Icons vector paths (Apache-2.0) exported as local drawables; no icon library dependency and no emoji as icons.
- **Charts:** a custom Compose Canvas implementation is used for the storage bar and the squarified treemap (arriving with Explore); Vico 3.3.1 was evaluated and not needed.
- **Distinctiveness (v1.3 research):** AI-slop UI comes from defaults — one hue everywhere, identical cards/radii, generic glyphs, no dominant color + sharp accent, no texture or depth. Trunk locks exact tokens, a warm dominant palette with sharp amber/coral accents, one signature motif (fanned keepsake cards), editorial Bricolage headings with colored ticks, paper-strip rows and a painted canvas; the palette is fixed (no Material You / wallpaper colors).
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

### Semantic palette (Parchment & Ember)

| Role | Token | Light | Dark | Usage |
|---|---|---|---|---|
| Background | `--bg` | `#F6EFE1` | `#141210` | App canvas (plus soft amber/mint washes) |
| Surface | `--surface` | `#FFFCF5` | `#1E1B17` | Cards, paper strips, sheets, dock |
| Surface raised | `--surface-raised` | `#EFE4D0` | `#2A251F` | Info cards, tracks, tonal fills |
| Outline | `--outline` | `#D9CCB4` | `#453D34` | Hairline borders, dividers |
| Outline strong | `--outline-strong` | `#7B6F5C` | `#8B7F70` | Control boundaries (≥3:1) |
| Ink | `--ink` | `#1D2A20` | `#F4ECDF` | Primary text |
| Ink muted | `--ink-muted` | `#595F4F` | `#B6A997` | Secondary text, captions |
| Primary | `--primary` | `#1F6B4F` pine | `#FFC15E` honey | Filled primary actions, active pill, checks |
| On primary | `--on-primary` | `#FFFFFF` | `#3D2A00` | Content on primary |
| Primary container | `--primary-container` | `#CDE8D2` | `#5A3E12` | Selected rows, tonal fills |
| On primary container | `--on-primary-container` | `#052B18` | `#FFE3B0` | Content on primary container |
| Secondary | `--secondary` | `#A55A16` marigold | `#8FE0BD` mint | Supporting tones, chips |
| On secondary | `--on-secondary` | `#FFFFFF` | `#003824` | Content on secondary |
| Secondary container | `--secondary-container` | `#FFE2BE` | `#1F4A3A` | Fanned card, selected chips |
| On secondary container | `--on-secondary-container` | `#3A1E00` | `#C2F2DC` | Content on secondary container |
| Tertiary | `--tertiary` | `#B23E4B` coral | `#FF9D7E` coral | Reclaim/savings highlights, section ticks |
| On tertiary | `--on-tertiary` | `#FFFFFF` | `#551F09` | Content on tertiary |
| Tertiary container | `--tertiary-container` | `#FFDADC` | `#6B2C14` | Fanned card, reclaim chips, cleanup card |
| On tertiary container | `--on-tertiary-container` | `#3F0010` | `#FFDCCF` | Content on tertiary container |
| Error | `--error` | `#B3261E` | `#FFB4AB` | Failures and destructive emphasis |
| Error container | `--error-container` | `#F9DEDC` | `#93000A` | Error cards and banners |
| On error container | `--on-error-container` | `#410E0B` | `#FFDAD6` | Error text on container |
| Warm accent local | `LocalGroveAccent` | `#A55A16` | `#FFC15E` | Overlines, folder ticks, protected markers |
| Scrim | `--scrim` | `#000000` | `#000000` | Modal scrims |

**Measured contrast (WCAG relative luminance, computed 2026-12-25 for v1.3):** light ink/bg 13.07, ink/surface 14.59, muted/surface 6.46, muted/raised 5.25, primary/surface 6.26, onPrimary/primary 6.41, onPrimaryContainer/primaryContainer 11.77, secondary/surface 5.03, onSecondary/secondary 5.15, onSecondaryContainer/secondaryContainer 12.36, tertiary/surface 5.56, onTertiary/tertiary 5.70, onTertiaryContainer/tertiaryContainer 13.38, error/surface 6.38. Dark ink/surface 14.63, ink/bg 15.94, muted/surface 7.44, muted/raised 6.59, primary/surface 10.65, onPrimary/primary 8.53, onPrimaryContainer/primaryContainer 7.91, secondary/surface 11.08, onSecondary/secondary 8.53, onTertiary/tertiary 6.54, tertiary/surface 8.47, error/surface 10.10. All body/label pairs meet 4.5:1; large text and UI graphics meet 3:1. Re-measure pairs after any token change.

### Category tones

Categories always pair color with an icon or extension badge and a text label. `fill` is used for bars and bold marks (≥3:1 against the surface); `container` + `onContainer` are used for tiles and treemap cells. Dark containers are intentionally richer than v1.0 so tiles read as color, not grey.

| Category | Light fill / container / onContainer | Dark fill / container / onContainer | Measured onContainer/container (L / D) |
|---|---|---|---|
| Images | `#C2552A` / `#FCE2D3` / `#3D1706` | `#FFAE87` / `#5A2E1A` / `#FFDCC9` | 12.81 / 8.87 |
| Videos | `#A33B68` / `#FADBE8` / `#3F0C22` | `#FF9CC4` / `#5B2340` / `#FFD9E7` | 12.71 / 9.28 |
| Audio | `#6A57B5` / `#E8E1FA` / `#211547` | `#C9B6FF` / `#3B2D70` / `#E9E1FF` | 13.13 / 9.29 |
| Documents | `#2F6E92` / `#D6EAF4` / `#0C2838` | `#9FD0F0` / `#1C4359` / `#D6EEFB` | 12.30 / 8.76 |
| WhatsApp | `#2C8355` / `#D2EFDD` / `#0A2D1B` | `#86E3AE` / `#1D4E36` / `#D2F5E0` | 12.20 / 8.14 |
| Apps / APKs | `#4E657C` / `#DCE7F1` / `#16242F` | `#B4C9DE` / `#2E4256` / `#E2EDF8` | 12.61 / 8.72 |
| Archives | `#92701F` / `#F6E7C5` / `#352507` | `#F2C777` / `#503D15` / `#FBEAC6` | 12.09 / 8.76 |
| Other | `#7A6F60` / `#EDE5D8` / `#2B241A` | `#CDBFAE` / `#3A332B` / `#EFE6DA` | 12.26 / 10.07 |

### Rules

- Components use semantic tokens only; no raw hex. New roles are added to the table first.
- One filled primary action per view. Coral (`--tertiary`) marks reclaimable/savings highlights; warm accent (`LocalGroveAccent`) marks overlines, ticks and protected markers; error is reserved for failures and destructive controls.
- **Fixed palette — no Material You / wallpaper colors.** The identity never changes with the wallpaper; category tones and the accent warm stay curated and legible.
- **Identity motifs:** painted gradient canvas with amber top-right and mint bottom-left washes (`Modifier.groveBackground`); fanned keepsake cards behind the Home hero (amber + coral paper peeking at ±2°); Bricolage headings with a short colored margin tick (`GroveSectionTitle`); paper-strip rows (surface at 78% + hairline border + animated tint/border on selection); ticket-style basket dock; docked nav with a filled primary active pill; extension badges (`APK`, `ZIP`, `DB`…) for files where a glyph says less than the format, Android-robot icon for APKs, document icon for Other.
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
| Large title | `headlineLarge` | Bricolage | 36 / 42 / 700 | -0.02em | Hero statements |
| Screen title | `headlineMedium` | Bricolage | 29 / 34 / 700 | -0.02em | Screen and app-bar titles |
| Section | `titleLarge` | Bricolage | 21 / 26 / 600 | -0.01em | Section headings (with colored tick) |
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
| Canvas | `#F6EFE1` + amber/mint washes | `#141210` + warm washes | Painted background on every screen |
| Card / paper strip | `#FFFCF5` at 78–100% + 1 dp `#D9CCB4` at 45% | `#1E1B17` at 78–100% + 1 dp `#453D34` at 45%, plus fanned `#FFE2BE`/`#FFDADC` behind the hero (dark `#1F4A3A`/`#6B2C14`) | Hero, rows, sheets, content cards |
| Raised tonal | `#EFE4D0` (55–100%) | `#2A251F` | Info cards, tracks, tonal fills |
| Floating chrome | `#FFFCF5`, 1 dp outline, 14 dp shadow, 32 dp radius | `#1E1B17`, 1 dp outline, 14 dp shadow | Bottom nav dock and basket ticket |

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
