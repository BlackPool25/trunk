# Trunk Design System

App: **Trunk** — *Storage, accounted for.*
Package: `dev.shreyas.storageauditor` · Platform: Android 11–16, Jetpack Compose, Material 3 Expressive (material3 1.5.0 via Compose BOM 2026.12.00)
Design direction: **Calm Grove** (chosen 2026-12-25)

## 0. Research Log

- **Embedded references:** shortlisted Raycast (utility chrome, keyboard-speed feel), Linear (precision/density), Notion/Claude (warm editorial). No Layer B brand was applied verbatim because curated web brand systems do not carry Android Material 3 Expressive tokens; loaded Layer A/execution discipline from `frontend`, `better-colors`, `better-typography`, `better-layout`, `better-ui`, `better-motion`, `better-writing`, `better-accessibility`, `better-interface`, `emil-design-eng`. Android-specific research: Material 3 Expressive stable in `material3 1.5.0` (verified BOM `2026.12.00` → material3 1.5.0, ui 1.13.1), Material motion physics (springs), Android haptics design principles, Vico 3.3.1 reviewed (not used), custom Canvas squarified treemap chosen, OFL fonts from `google/fonts`.
- **ui-ux-db lookup:** ran `search.py` for a "storage analyzer audit utility dashboard calm premium warm" Jetpack Compose design system; it suggested Liquid Glass + Lora/Raleway — rejected as generic and off-brief.
- **Lazyweb:** skipped (not run); substituted searxng web research on Material 3 Expressive, Android storage utilities, haptics, and user complaints.
- **Imagen drafts:** attempted 3 mockup generations (Home / Explore / Clean); image provider returned a quota/billing error; user chose to skip mockups and implement directly. Tokens and screen composition below are the contract.
- **Naming research:** five app-naming patterns (borrowed real word, plain-benefit, compound, invented, keyword-forward); "Trunk" chosen (keepsake trunk + tree trunk, 5 letters, verbable, fits grove direction).

## 1. Atmosphere & Identity

A quiet, well-kept storage instrument: warm sage-paper surfaces, deep pine for action, clay for the money moment ("reclaimable"), soft rounded geometry, and precise mono figures. It should feel like a trusted ledger for your phone — calm, legible, honest — never like a "booster" or a junk-sweeper. **Signature:** the rounded **treemap** ("the Trunk map") and the **segmented storage bar** with the big tabular free-space figure. One hero per screen; lists, filters and navigation stay familiar.

**Voice:** plain, concrete, numbers-first, honest.
- Sentence case everywhere; buttons are verb-first (`Scan storage`, `Move to Trash`, `Purge 4.2 GB`).
- Numbers over adjectives: `Reclaimable 12.4 GB · after trash purge`, not "Huge savings!".
- Honest labels: `Everything else` explains apps/system/protected; `Originals are in Trash — restore for 30 days`.
- No "junk", no "boost", no "optimize your phone", no exclamation marks, no "Oops", no "successfully", no "Please", no "Are you sure?", no OK/Yes/No buttons, no emoji.
- Errors say what failed and the next step: `Scan didn't finish: <reason>. Try again.`
- Vocabulary (one word per thing): Trash, Move to Trash, Purge, Reclaimable, Compress, Archive, Keep, Protected, Backup, Scan.

## 2. Color

### Palette — semantic roles (Calm Grove)

| Role | Token | Light | Dark | Usage |
|---|---|---|---|---|
| Background | `--bg` | `#F3F6F0` | `#0F1512` | App canvas (sage paper / forest night) |
| Surface | `--surface` | `#FCFEFB` | `#16201A` | Cards, sheets, nav bar |
| Surface raised | `--surface-raised` | `#E6EDE3` | `#1E2B23` | Info cards, icon tiles, tracks |
| Outline | `--outline` | `#C9D5C5` | `#3A4A40` | Hairline borders, dividers |
| Outline strong | `--outline-strong` | `#75857B` | `#6B7C71` | Input/control boundaries (≥3:1) |
| Ink | `--ink` | `#14201A` | `#E8F0E8` | Primary text |
| Ink muted | `--ink-muted` | `#56655B` | `#A2B3A7` | Secondary text, captions |
| Primary | `--primary` | `#1D6B4C` | `#8BD8B1` | Filled primary actions, active indicator |
| On primary | `--on-primary` | `#FFFFFF` | `#003822` | Text/icons on primary |
| Primary container | `--primary-container` | `#C6E9D4` | `#1E4D36` | Selected nav pill, tonal fills, brand mark |
| On primary container | `--on-primary-container` | `#052F1C` | `#C6E9D4` | Content on primary container |
| Secondary | `--secondary` | `#53685C` | `#B8CFC0` | Supporting actions/tiles |
| Secondary container | `--secondary-container` | `#D7E7DB` | `#3A4D41` | Folder tiles, tonal chips |
| On secondary container | `--on-secondary-container` | `#111F18` | `#D4E8DA` | Content on secondary container |
| Tertiary (reclaim accent) | `--accent` | `#B4501F` | `#FFB18F` | Clay: reclaimable, savings, highlights |
| Tertiary container | `--accent-container` | `#FFDBCA` | `#5A2A12` | Reclaim chips/cards |
| On tertiary container | `--on-accent-container` | `#3A1200` | `#FFDBCA` | Content on accent container |
| Error | `--error` | `#B3261E` | `#FFB4AB` | Failures and destructive emphasis |
| Error container | `--error-container` | `#F9DEDC` | `#93000A` | Error cards/banner backgrounds |
| On error container | `--on-error-container` | `#410E0B` | `#FFDAD6` | Error text on container |
| Scrim | `--scrim` | `#000000` | `#000000` | Modal scrims |

**Measured contrast (WCAG relative luminance, computed 2026-12-25):** light ink/bg 15.39, ink/surface 16.55, muted/surface 6.08, muted/raised 5.16, onPrimary/primary 6.44, onPrimaryContainer/primaryContainer 11.20, onAccentContainer/accentContainer 12.82, accent/surface 5.04, error/surface 6.45. Dark ink/surface 14.38, muted/surface 7.60, muted/raised 6.70, onPrimary/primary 7.90, onAccentContainer/accentContainer 9.15, accent/surface 9.51, error/surface 9.85. All body/label pairs pass 4.5:1; large text and UI graphics pass 3:1. Re-measure after any change.

### Category tones

Categories always pair color with an icon and a text label (never color alone). Each category has `fill` (bars, dots, small glyph accents; on light ≥3:1 vs surface), `container` (icon tile / treemap cell background), and `onContainer` (icon/text on container).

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
- Color tokens only; no raw hex in components. Add a role here before using a new color.
- One filled primary action per view. Tertiary/clay is the reclaim/savings accent — never error; error is reserved for failures and destructive controls.
- Fixed brand palette is the default. An optional Settings toggle "Use wallpaper colors" (off by default, later plan) maps dynamic Material You colors onto the same roles; category tones stay fixed so the map stays legible.
- Treemap cells use `container` + `onContainer`; bars/dots use `fill`.

## 3. Typography

Three bundled OFL variable families (licences in `docs/licenses/fonts/`): justified because the product's identity is **instrument data** (mono) + **calm editorial** (display) + **clear UI** (sans).
- Display: **Bricolage Grotesque** (`res/font/bricolage_grotesque.ttf`)
- UI/body: **Instrument Sans** (`res/font/instrument_sans.ttf`)
- Data: **Geist Mono** (`res/font/geist_mono.ttf`)

| Role | Compose style | Family | Size / line / weight | Tracking | Usage |
|---|---|---|---|---|---|
| Hero figure | `displayLarge` | Geist Mono | 46 / 50 / 500 | -0.02em | Free-space figure only |
| Brand title | `displaySmall` | Bricolage | 34 / 40 / 600 | -0.01em | Large brand moments (future) |
| Screen title | `headlineMedium` | Bricolage | 28 / 34 / 600 | -0.01em | Screen and app-bar titles (`Trunk`, `Explore`) |
| Section | `titleLarge` | Instrument Sans | 20 / 26 / 600 | 0 | Section headings |
| Row/card title | `titleMedium` | Instrument Sans | 17 / 23 / 600 | 0 | Category/folder names |
| Body large | `bodyLarge` | Instrument Sans | 16 / 24 / 400 | 0 | Onboarding and lead copy |
| Body | `bodyMedium` | Instrument Sans | 15 / 22 / 400 | 0 | Standard copy |
| Caption | `bodySmall` | Instrument Sans | 13 / 18 / 400 | 0 | Meta, helper text |
| Button | `labelLarge` | Instrument Sans | 15 / 20 / 600 | 0.1sp | Primary/tonal buttons |
| Label | `labelMedium` | Instrument Sans | 13 / 17 / 500 | 0 | Chips, small controls |
| Micro label | `labelSmall` | Instrument Sans | 12 / 16 / 500 | 0.2sp | Nav labels, dense labels |
| Overline | `labelSmall` + 1.2sp | Instrument Sans | 12 / 16 / 500 | 0.3em-ish (1.2sp) | Only tiny uppercase labels (`FREE SPACE`) |
| Data | `MonoStyle` | Geist Mono | 13 / 18 / 500 | 0 | Sizes, counts, paths, index stats |

### Rules
- Tabular figures for everything numeric: Geist Mono is fixed-width by design; the hero figure uses it so digits never shift.
- No weight below 400 under 18sp. Weights 500–600 carry hierarchy; never fake bold.
- Sentence case everywhere; uppercase only for the micro-label pattern (≤ 12sp) with positive tracking.
- Body copy ≥ 15sp on mobile; respect system font scale up to 200% — no fixed-height text containers; dense rows ellipsize (1 line) with the full value reachable in a detail sheet.
- Typographic punctuation in UI strings: `…`, `·`, `—`, `’`.

## 4. Spacing & Layout

- Base unit **4dp**. Tokens: `2, 4, 8, 12, 16, 20, 24, 32, 48`.
- Screen gutter **16dp**; card padding **20–24dp** (hero 24, info 16); within-group gap 4–8dp, between groups 20–32dp; section title padding top 8 / bottom 4.
- Shapes: `extraSmall 8dp` · `small 12dp` · `medium 20dp` · `large 28dp` · `extraLarge 36dp`. Cards **28dp**; info cards **20dp**; icon tiles **14dp** (44×44dp); nav bar **32dp**; primary buttons **pill 28dp**, height **56dp**; sheets top corners **28dp**.
- Touch targets ≥ **48dp** (rows ≥ 56dp, nav 64dp, buttons 56dp); icon tiles 44dp sit inside padded rows.
- Edge-to-edge: `enableEdgeToEdge()`, content applies `statusBarsPadding()`, bottom bar applies `navigationBarsPadding()`; Scaffold content insets are zero and padding comes from the bar measurement.
- IA — **4-tab floating pill bottom bar:** `Home` (hero + breakdown + scan), `Explore` (treemap map, filters, browser), `Clean` (duplicates, similar photos, WhatsApp, compress, archive), `History` (scans, reclaims, jobs, trash). Home hosts the primary scan action; one primary per screen.
- **Home composition (top→bottom):** brand header ("Trunk" + tagline) → HeroCard (overline, hero figure, free-of line, segmented bar, accounting summary line, 56dp primary Scan button, progress/status line) → optional error card → "What's in your storage" category rows → "Biggest folders" rows (root excluded) → "Everything else" info card → footnote (index stats, freed so far).
- **Explore composition (Plan 2):** header + `Map · List` ButtonGroup + search; breadcrumb chips; rounded treemap hero (~44% viewport) with 4–6dp gaps and 6–10dp cell radius; linked child list; filter sheet; selection transforms bottom bar into contextual pill (`N selected · X GB`).
- **Clean composition (Plan 2+):** reclaimable hero card + stacked action rows with tonal icon tiles; review sheets before any job.
- Rules: one hero per screen; one primary action; content wraps naturally (no fixed heights for text blocks); long strings ellipsize with a way to the full value; RTL uses logical start/end padding.

## 5. Components

Implemented in M1 (code in `ui/`):
- **TrunkBottomBar** — floating `Surface` (radius 32dp, surface, shadow 10dp, 8dp vertical / 16dp horizontal margin) wrapping a 64dp Row of 4 tabs (22dp icon + 12sp label, 4dp inner padding, selected tab gets a 28dp-radius `primaryContainer` pill). States: selected / unselected / pressed (selectable ripple). Accessibility: `selectableGroup`, each tab `Role.Tab` with visible label; icons decorative (`contentDescription = null`); 64dp targets. Motion: standard selection change now; shared indicator spring in M2. Layout: fixed bottom chrome owned by `Scaffold.bottomBar`.
- **HeroCard** — `Surface` radius 28dp, `--surface`, 1dp `--outline` at 45% alpha. Structure: overline → `displayLarge` figure → "free of …" → `StorageBar` → accounting summary line → 56dp pill primary `Button` → status line. States: loading (`—`, "Reading storage…"), populated, scanning (disabled button with 18dp indeterminate ring + "Scanning…", indeterminate rounded 6dp progress bar, live `N files seen · size · folder`), empty (no scan: helper line "Trunk reads file names, sizes and dates only. Nothing leaves your phone."), error (separate `ErrorCard`). Accessibility: figure and summary are plain text; button label changes to "Scanning…" while disabled. Motion: standard press ripple; expressive spring on data change and reclaim chip is a Plan 2 enhancement (hero update moment).
- **StorageBar** — Canvas, 14dp tall, fully rounded pill segments with 3dp gaps; segments = categories (`fill`, descending) + Everything else (`--outline`) + Free (`--surface-variant`); skips segments narrower than gap; empty state draws one `--surface-variant` pill. Accessibility: never the only carrier — the summary line states the same numbers in text. No animation in M1.
- **CategoryRow** — 44dp tonal icon tile (`container` + `onContainer` glyph) + title (`titleMedium`) + meta (`bodySmall`: "N files · P% of your files") + 4dp proportion bar (track `--surface-variant`, fill category `fill`, rounded ends) + right-aligned mono size. States: default only in M1; becomes pressable filter in M2. Accessibility: icon decorative; all values textual.
- **FolderRow** — 44dp `secondaryContainer` tile with folder glyph + folder name (`titleMedium`, 1-line ellipsis) + relative path (`bodySmall`, ellipsis; "Internal storage" for root) + right column mono size and file count. States: default; pressable in M2.
- **InfoCard** ("Everything else") / **ErrorCard** — `Surface` radius 20dp, `surfaceVariant` at 55% or `errorContainer`; title + body text. Shows only when a scan exists (`storageTotal > 0`).
- **PrimaryButton** — 56dp, pill, `primary`/`onPrimary`; disabled `primaryContainer`/`onPrimaryContainer`; loading variant with ring; label sentence-case verb-first.
- **OnboardingScreen** — brand mark (72dp circle, `primaryContainer`, folder glyph), "Trunk" + tagline, lead copy, "One permission" info card, 56dp "Grant All Files Access" button, "Can't find the toggle? Open App Info" text button; re-checks permission on resume; settings-intent falls back to App Info if the OEM lacks the direct intent.
- **SectionTitle / FirstScanNote / FootNote** — typography and tonal patterns above.

Planned shared primitives (must be added here before/with implementation in later plans): Treemap canvas, FilterChipGroup, BottomSheetReview, SelectionBar, JobProgressSheet, UndoSnackbar, ComparePager.

## 6. Motion & Interaction

Theme uses `MaterialExpressiveTheme` with `MotionScheme.standard()` for routine UI; hero/success moments opt into expressive spring specs explicitly.

| Type | Value | Usage |
|---|---|---|
| Press | scale `0.96` (future interactive surfaces), ripple, 100–150ms ease-out | Buttons, rows, tabs |
| Standard | spring specs from `MotionScheme.standard()`, ~200–300ms | Tab change, sheet open, list updates |
| Expressive hero | `MotionScheme.expressive()` spatial spring, ~400–600ms, no bounce > subtle | Scan complete hero update, reclaim chip, treemap zoom (Plan 2), job success |
| Fade | opacity 150–200ms ease-out | Content swaps, reduced-motion fallback |

Rules: motion only for state change, spatial continuity or feedback; never per-tap decoration; skip entrance animations on first mount; only one hero moment per screen; every animated change leaves a static cue (label/icon/color). **Reduced motion** (system animator scale 0 / remove animations) → crossfade only, no movement, treemap zoom becomes instant breadcrumb swap. Haptics: `HapticFeedbackConstants.CONFIRM` on completed scan/cleanup, `REJECT` on failure, `CLOCK_TICK`/`GESTURE_END` sparingly for selection; respect system touch-vibration setting (Plan 2).

**Sound pack (optional, off by default):** 3 original short OGG assets played via `SoundPool` (`USAGE_ASSISTANCE_SONIFICATION`, volume 0.5, only when ringer mode is NORMAL):
1. `settle` — scan complete: soft two-note wooden pluck (~250ms)
2. `sweep` — cleanup complete: low airy whoosh + soft chime (~400ms)
3. `return` — restore from trash: warm pop (~150ms)
Never on taps/scrolls; toggle in Settings default OFF; respects silent/vibrate; assets and synthesis script recorded in `res/raw/` + `docs/` when added (Plan 2/M4). If the toggle is off, zero audio is loaded.

## 7. Depth & Surface

**Strategy: tonal-shift + hairline borders (no glass, no gradients, no drop shadows on content).**

| Level | Light | Dark | Usage |
|---|---|---|---|
| Canvas | `#F3F6F0` | `#0F1512` | Background |
| Card | `#FCFEFB` + 1dp `#C9D5C5` at 45% | `#16201A` + 1dp `#3A4A40` at 45% | Hero, sheets, content cards |
| Raised tonal | `#E6EDE3` (55–100%) | `#1E2B23` | Info cards, tracks, tonal fills |
| Floating chrome | `#FCFEFB`, shadow 10dp, radius 32dp | `#16201A`, shadow 10dp | Bottom nav bar only |

Density: comfortable; card radius 28dp with inner tiles 14dp (concentric: 28 = 14 + ~12 padding visual); no nested cards inside cards without a tonal shift.

## 8. Accessibility Constraints & Accepted Debt

**Constraints (apply to every screen):** WCAG 2.2 AA targets — text contrast ≥ 4.5:1, large text & UI graphics ≥ 3:1 (measured pairs in §2); touch targets ≥ 48dp with ≥ 8dp separation (bottom bar tabs ≥ 64dp height, icon buttons 48dp); color is never the only cue (category = color + icon + label; states = text/icon); TalkBack names: all controls have visible text labels or a descriptive `contentDescription` naming the action; decoding/DB never on main thread; text scales up to 200% without clipping (fixed heights only for buttons/tiles/nav); reduced-motion and silent-mode honored; destructive actions go to Trash with undo.

**Accepted debt (recorded at acceptance, not silent):**

| Item | Location | Why accepted | Owner / exit |
|---|---|---|---|
| Placeholder tabs for Explore, Clean, History | `ui/AppRoot.kt` | M1 scope is scan core + Home; placeholder copy names the next build | Plan 2 (M2) |
| No expressive hero spring / press-scale yet | HeroCard, buttons | M1 prioritizes verified data pipeline; motion polish follows once screens exist | Plan 2 |
| No dynamic-color toggle | Theme | Fixed Calm Grove palette for identity/contrast; optional wallpaper colors planned in Settings | Plan 2 |
| No focus-ring/keyboard D-pad verification | App-wide | Touch-first phone target; instrumented/visual QA blocked on no attached device | Device QA in M2 with phone attached |
| Sound pack not implemented | Settings/sound | Needs Clean/Trash flows to attach to; needs asset synthesis | Plan 2/4 |
