# Carbon Advisor #1 Review — Sol:OS Industrial Design & LivePaper Ergonomics Purist

**Reviewer:** `adv-carbon-ux` (`gemini-4-carbon-high` · Sol:OS Industrial Design & LivePaper Ergonomics Purist)  
**Scope Audited (Read-Only):**
- **PWA Core & Runtime:** `web/index.html`, `web/styles/tokens.css`, `web/styles/base.css`, `web/styles/ink-checklist.css`, `web/js/main.js`, `web/js/store.js`, `web/js/shim-runtime.js`, `web/js/app-simulator.js`, `web/js/icons.js`, `web/js/ink-checklist-modal.js`
- **PWA UX Permutations & Customizer:** `web/styles/perm-abc.css`, `web/styles/perm-de.css`, `web/js/permutations/perm-a-carousel.js`, `perm-b-context-peek.js`, `perm-c-card-widgets.js`, `perm-d-thumb-spine.js`, `perm-e-ambient-forge.js`, `web/js/customize-modal.js`
- **Android DC1 Native Shade & Optics:** `android/src/com/daylight/solos/contextual/shade/ShadePanelView.java`, `SolTheme.java`, `ContextualShadeService.java`, `engine/LightRingEngine.java`, `engine/LightRingView.java`
- **Reference Specs:** `docs/SOLOS_GROUND_TRUTH.md`, `docs/product-thinking/memo-carbon-1-calm-ergonomics.md`

---

## Executive Verdict

Wave 1 delivered an impressive functional skeleton — a working 8-app monochrome simulator, an `EVEN_ODD` 4-edge `#FFFFFF` Light Ring on both Web and Android, a pressure-sensitive Wacom Ink Checklist, and 5 mounted Quick Settings permutations with zero E-Ink/EPD screen-flash anti-patterns.

**However, from a Daylight Sol:OS industrial design and human-factors standpoint, Wave 1 fails five real-world hardware and ergonomic tests that must be fixed in Wave 2 before shipping to Anjan:**

1. **You Literally Tune the Zoom Light Ring Blind (The Shade-Occlusion Paradox — Broken Even in `Peek` Mode):** Opening Quick Settings covers **80%–90%** of the `1184×1584` viewport with an opaque `#FFFFFF` sheet (`base.css:810-832`), completely burying Coach Rachel, 3 of 4 Light Ring edges, and your self-view PiP while you scrub ring thickness or frontlight warmth. Worse: clicking **`Peek`** or **`Test Live`** inside `customize-modal.js:646-695` dims the *modal* (`z-index: 80`) only to reveal the **still-open, 100%-opaque Quick Settings shade (`z-index: 42`) underneath** — not Zoom!
2. **Dark Mode & Focus Mask Contrast Collapses to `1.61:1` and `1.00:1` (Illegible / Black-on-Black):** On Android (`ShadePanelView.java:901`), active tiles in Dark Mode paint `OS_200` (`#CCCCCC`) subtitles onto `OS_0` (`#FFFFFF`) fills (**`1.61:1` contrast**), while modals and slider labels hardcode Day tokens (`#535353` on `#121212` = **`2.39:1`**). On Web (`shim-runtime.js:208, 237-238`, `base.css:574-579`), dark focus masks (`cal_quiet_hours_mask`, AI dimmer masks) render hardcoded `#1A1A1A` text on `#1A1A1A` backgrounds (**`1.00:1` invisible black-on-black**).
3. **LivePaper Optical Fidelity Leaks (`#FFFBF0` RGB Pixel Tint & Inverted Frontlight Z-Index):** `shim-runtime.js:100` paints warm-cream RGB (`#FFFBF0`) directly into the LCD pixel buffer instead of pure grayscale `#FFFFFF`, while `.dc1-frontlight-layer` (`z-index: 45`, `base.css:363`) sits *below* `#dc1-modal-mount` (`z-index: 60`) and `.dc1-toast` (`z-index: 75`), allowing modals to escape the physical frontlight waveguide simulation.
4. **The Ejection-Seat Hazard Is Live Across Permutations A–E & Android:** Page 0 (`Pinned Apps`) and Page 1 (`Active App Shims`) share **100% identical tile silhouettes** in the exact same coordinates. Perm A opens on Page 0 (`perm-a-carousel.js:25`), Perm C/D/E fail to reset `currentPage = 1` when re-opening the shade (`perm-c:1063`, `perm-d:713`, `perm-e:783`), and a mere `46px` (`0.18 × width`, `perm-b:400`) thumb drift onto Page 0 turns a tap into an immediate app switch that **kills the active Zoom Light Ring (`store.js:600-606`)** or backgrounds Zoom on Android (`ShadePanelView.java:772`).
5. **Insufficient Philosophical Differentiation & Sub-Fitts Touch Targets (`6px`–`20px`):** All 5 permutations repeat the *exact* same 3-page horizontal carousel skeleton; Perm A and B are ~88% clones, Perm D couples a *vertical* scrub rail to a *horizontal* track while cramping tiles to `~95px` width, Perm E overflows `92%` height with cockpit clutter, and critical controls (`16×16px` ring `−/+` buttons, `6×6px` page dots, `19×19px` edit buttons, `6dp×6dp` Android dots, `0ms` dark-room brightness step on Android) violate Sol:OS tactile craft.

---

## Deep-Dive Interrogation Across the 5 Mandate Axes

### 1. Strict DC1 LivePaper 8-Bit Grayscale & Zero-EPD Purity

- **Zero-EPD Audit (PASS):** Confirmed zero `ACTION_REFRESH_SCREEN` broadcasts, zero waveform inversion flashes, and zero artificial dismissal delays across both `web/` and `android/`.
- **RGB Color Leak Inside DC1 Pixel Plane (`web/js/shim-runtime.js:99-100` — FAIL):**
  - Line 100 computes `const fill = amber > 300 ? '#FFFBF0' : (cfg.color || '#FFFFFF');`.
  - On a real DC1 8-bit grayscale panel, pixel subpixels are monochrome (`R = G = B`, `L0..L255`); `#FFFBF0` (`rgb(255, 251, 240)`) is an impossible chromatic tint inside the LCD framebuffer and drops reflectance below `L255`. Warmth on DC1 comes *exclusively* from the hardware amber frontlight LEDs (`#dc1-frontlight-layer` / `screen_brightness_amber_rate`).
- **Inverted Optical Waveguide Z-Stacking & Broken Luminance Preview (`web/styles/base.css:359-366, 859-891` & `web/js/main.js:66-70` — FAIL):**
  - `.dc1-frontlight-layer` is `z-index: 45`, while `.dc1-modal-mount` is `z-index: 60` and `.dc1-toast` is `z-index: 75`. Opening the Todoist Ink Checklist or Customizer Modal renders bright, untinted `#FFFFFF` *on top of* the simulated hardware frontlight!
  - In `web/js/main.js:69`, `const dimAlpha = ringActive ? 0 : ...` forces `dimAlpha = 0` whenever Light Ring is active, even if the user turns `Luminance Boost` OFF or drags `Brightness Boost` down to `50%` (`customize-modal.js:343`).
- **Computed WCAG 2.1 Contrast Audit (Day & Night Polarities — FAIL):**

  | Location | Foreground | Background | Ratio | WCAG AA (`4.5:1`) |
  |---|---|---|---|---|
  | `shim-runtime.js:208, 237` (`.shim-mask-bottom-half` w/ `#1A1A1A` mask, e.g. `cal_quiet_hours_mask`) | `#1A1A1A` (hardcoded inline) | `#1A1A1A` | **`1.00:1`** | **CATASTROPHIC FAIL** |
  | `ShadePanelView.java:901` (Active tile subtitle in Dark Mode) | `OS_200` (`#CCCCCC`) | `activeFill(true)` = `OS_0` (`#FFFFFF`) | **`1.61:1`** | **CATASTROPHIC FAIL** |
  | `ShadePanelView.java:297, 320, 338, 361` (Slider labels in Dark Mode) | `OS_400` (`#535353` hardcoded) | `NIGHT_BG` (`#121212`) | **`2.39:1`** | **CATASTROPHIC FAIL** |
  | `perm-abc.css:471`, `perm-de.css:942` (`--os-300` on `--os-150` / `--os-50`) | `--os-300` (`#858585`) | `#F5F5F5` / `#F7F7F7` | **`3.38:1` – `3.44:1`** | **FAIL** |
  | `perm-abc.css:298, 627, 735`, `perm-d:365`, `perm-e:333`, `ShadePanelView.java:490, 1036, 1101` (`9–10px` copy in `--os-300`) | `--os-300` (`#858585`) | `--os-0` (`#FFFFFF`) | **`3.69:1`** | **FAIL** (`SOLOS_GROUND_TRUTH.md:58` restricts `--os-300` to decorative glyphs / `≥24sp` only!) |
  | Standard secondary copy (`--os-400` on `--os-50` / `--os-0`) | `--os-400` (`#535353`) | `#F7F7F7` / `#FFFFFF` | **`7.18:1` – `7.69:1`** | **PASS (AAA)** |

- **Token Drift & Muddy Inactive Tile Hairlines (`web/styles/tokens.css:46`, `perm-abc.css:199, 416, 714, 867`):**
  - `tokens.css:46` sets `--os-100: rgba(0, 0, 0, 0.1)` (vs. official `rgba(0,0,0,0.08)` / `#DCD5C9`), while `perm-abc.css` introduces off-palette grays (`#ebebeb`, `#f0f0f0`, `#e6e6e6`, `rgba(128,128,128,0.14)`). On an 8-bit reflective panel, `--os-50` (`L247`) cards bordered by `rgba(0,0,0,0.08)` (`L235`) against `--os-0` (`L255`) separate by only 8–12 gray levels and look washed out under ambient desk lighting; inactive interactive tiles need a crisp `1px solid var(--os-200)` (or `#DCD5C9` / `rgba(0,0,0,0.16)`) perimeter.
- **Dark-Room Ocular Strobe on Light Ring Activation (`LightRingEngine.java:105-124`, `store.js:508`):**
  - In a `14 lux` room, Android `LightRingEngine.activate()` jumps `screenBrightness` and `#FFFFFF` ring opacity in **`0 ms`** (`windowManager.addView` + instant `setLinearBrightnessFraction`). LivePaper runs at 60–120Hz with zero EPD step constraints — Light Ring activation and deactivation must ramp smoothly over **`280–320 ms`** like a physical rotary dimmer.

---

### 2. The Shade-Occlusion Paradox & Exact Live-Peek Architecture

#### Why Current Tuning Is Broken
1. **Opaque Shade Covers 85% of the Viewport:** `.dc1-shade-sheet` (`base.css:810-828`) is an opaque `var(--dc-bg)` top sheet at `z-index: 42` above `.dc1-shim-layer` (`z-index: 30` / `.shim-light-ring` `z-index: 38`). When `pabc-tuning-strip` (`perm-a:210`, `perm-b:230`), `perm-c`'s expanded Light Ring widget (`perm-c:105`), or `perm-d`'s Quick-Tune Strip (`perm-d:141`) is visible, the shade itself covers ~`480–530 CSS px` vertically — occluding Coach Rachel, the top/left/right Light Ring borders, and the self-view face illumination meter!
2. **`customize-modal.js` "Peek" Bug (`customize-modal.js:646-695`, `perm-de.css:1190-1203`):**
   - Tapping `Peek`, `Test`, or `Test Live` toggles `.sol-cm-backdrop.is-peeking` (`z-index: 80`), fading `.sol-cm-sheet` to `opacity: 0.24; transform: translateY(38%)`.
   - **Bug A:** `state.shadeOpen` is still `true`, so `#dc1-shade-sheet` (`z-index: 42`) remains **100% opaque directly behind the modal**, completely blocking Zoom and the Light Ring!
   - **Bug B:** `perm-de.css:1200` has `.sol-cm-backdrop.is-peeking .sol-cm-sheet:hover { opacity: 0.96; transform: translateY(0); }` — on desktop, the instant the cursor touches the lower half of the screen, the modal pops back up to full height and re-occludes everything!
3. **Android Shade Occludes Live SeekBars (`ShadePanelView.java:303-355, 591-643`):** Scrubbing `brightnessSeek`, `warmthSeek`, `ringThicknessSeek`, or `ringLuminanceSeek` leaves the `0x55000000` full-screen dim scrim (`L116`) and opaque `sheetContainer` covering the top ~`540dp` of Zoom.

#### Exact, Implementable Wave 2 Fix: **Auto-Live-Peek Retraction (`shadePeekMode`)**
Implement a shared 120Hz **Live-Peek Glass Mode** across Web (`@pwa-core` + `@pwa-ux-abc` + `@pwa-ux-de`) and Android (`@plumbing-engines`):

1. **Core State & CSS (`@pwa-core` in `store.js`, `main.js`, `base.css`):**
   - Add `state.shadePeekMode` (`false` | `'scrub'` | `'modal'`) and `api.setShadePeek(mode)` to `window.SolOSProto`.
   - Toggle `.is-peeking` on `#dc1-shade-sheet` and `#dc1-shade-backdrop` whenever `Boolean(state.shadePeekMode)` is active:
     - `.dc1-shade-backdrop.is-peeking { opacity: 0 !important; pointer-events: none; }`
     - When `state.shadePeekMode === 'modal'`: `.dc1-shade-sheet.is-peeking { transform: translateY(-104%) !important; pointer-events: none; }` so the shade retracts completely out of sight while the Customizer docks as a compact bottom **Vellum Tune Bar** (`max-height: 168px`, crisp `opacity: 0.96`, zero `:hover` jump-back!), leaving **80%+ of Rachel's Zoom call, all 4 Light Ring edges, and your self-view PiP 100% visible**; closing or exiting Peek smoothly restores the shade if it was open.
     - When `state.shadePeekMode === 'scrub'` (user presses/drags any optical/spatial slider inside Permutations A–E: `brightness`, `warmth`, `ring-thickness`, `widget-ring-dp`, `widget-mask-opacity`, or holds `−/+` ring step): add `.is-scrub-peeking` to `#dc1-shade-sheet`, fading non-active shade sections (`.pabc-header`, `.pabc-split`, `.pabc-footer`, `.sol-de-header`, `.sol-de-split`, `.sol-de-footer-bar`) to `opacity: 0.06` and `#dc1-shade-sheet` background/shadow to `rgba(255, 255, 255, 0.10); border-bottom-color: transparent; box-shadow: none` over `140ms var(--ease-livepaper)` while keeping **only the active slider card / tuning strip at `opacity: 1; background: var(--dc-bg); border: 1.5px solid var(--dc-border-strong)`**! On `pointerup` / `pointercancel`, hold for `220ms` then smoothly restore `opacity: 1`.
2. **Android Native Parity (`@plumbing-engines` in `ShadePanelView.java`):**
   - Add `setLivePeekScrubbing(boolean active)` wired to `OnSeekBarChangeListener.onStartTrackingTouch` / `onStopTrackingTouch` on `brightnessSeek`, `warmthSeek`, `ringThicknessSeek`, and `ringLuminanceSeek`: animate `ShadePanelView` scrim alpha `0x55 -> 0x00` and fade non-active child bands of `sheetContainer` to `0.08f` (`120ms` `DecelerateInterpolator`) while keeping the active slider container opaque, restoring cleanly on release.

---

### 3. The Ejection-Seat Hazard & Spatial Constancy

1. **Identical Visual Grammar for Global App Launchers vs. In-App Toggles (`perm-a/b/c/d/e` + `ShadePanelView.java:765-799`):**
   - Page 0 (`Pinned Apps`) and Page 1 (`Active App Shims`) render identical rounded cards in the same 2×3 slots.
   - **Perm A (`perm-a-carousel.js:25`)** starts on `currentPage = 0`, placing 5 app-ejection triggers under the user's thumb when opening Quick Settings during a Zoom call.
   - **Perm C (`perm-c:1063`), Perm D (`perm-d:713`), and Perm E (`perm-e:783`)** fail to reset `currentPage = 1` when `state.shadeOpen` transitions `false -> true` (only `perm-b:752` checks `shadeJustOpened`!). If a user visited Page 0 or Page 2 earlier, their next pull-down mid-call lands on the wrong page.
   - **Hair-Trigger Swipe Threshold (`perm-b:400`, `perm-a:368`, `perm-d:522`):** `width * 0.18` on a `~255px` left pane is only **`46px`** — a diagonal thumb reach easily crosses onto Page 0.
   - **Destructive Single-Tap App Ejection (`store.js:597-613`, `ShadePanelView.java:770-774`):** Tapping any non-current Page 0 app immediately leaves Zoom and tears down active Zoom Light Ring / call shims without warning.
2. **Spatial Constancy Violation in Permutation C (`perm-abc.css:926`, `perm-c-card-widgets.js:1050-1055`):**
   - `.perm-c-grid` sets `grid-auto-flow: dense;`. Expanding Slot #2 (Row 1, Col 2) to `grid-column: 1 / -1` pulls Slot #3 *up* into Row 1, Col 2 above Slot #2 — scrambling physical slot coordinates and breaking muscle memory.

---

### 4. Honest Critique of Visual & Philosophical Differentiation (Permutations A–E)

Right now, **all 5 permutations share the exact same macro-layout** (`Header → Dual Sliders → Split 3-Page Left Carousel | Anchored Right System 2×3 → Bottom Bar`). That does not give Anjan 5 genuinely distinct hypotheses to evaluate:

| Permutation | Current State Assessment | Wave 2 Differentiation Mandate |
|---|---|---|
| **A · Home Screen Carousel** (`@pwa-ux-abc`) | Clean baseline literal implementation of the 3-page (`Pinned → App → AI`) Left-6 horizontal carousel, except Page 0 tiles look identical to Page 1 tools. | Keep as the **pure literal 3-page control benchmark**, add distinct Page-0 launcher chrome (`↗` glyph + recessed icon badge + `SWITCH APP` eyebrow) and Auto-Live-Peek tuning. |
| **B · Context-First Peek** (`@pwa-ux-abc`) | **88% visual & code duplicate of Perm A.** Adds a redundant `.perm-b-ribbon` duplicating the header's Active App pill (`+40px` vertical bloat) and `14px` side padding with `8px` vertical text that squeezes tile labels. | **Transform B into the "Zero-Swipe Calm Switchboard" (`memo-carbon-1` §2):** Evict Page 0 Pinned App launchers & horizontal swiping completely! Left 2×3 displays **only the Active App's tools + 1 quiet `+ Craft` vellum slot** (`0` swipe tax, `0%` ejection hazard), and tapping `Tune` or `+ Craft` immediately retracts the shade into **Live-Glass Vellum Mode**! |
| **C · Live Micro-Widgets** (`@pwa-ux-abc`) | Genuinely distinct & delightful 2×1 inline widgets (Spotify scrubber, Anki progress, Light Ring slider, Todoist task entry), **but** auto-expanding on boot (`perm-c:1053`) + `grid-auto-flow: dense` makes the grid tall and shuffles slot positions. | Default to **serene collapsed 2×3 at rest** (1 tap on any tile's generous expand pill morphs 2×1 *in strict row order*, no `dense` shuffling) + Auto-Live-Peek when scrubbing optical sliders. |
| **D · Thumb-Arc Spine** (`@pwa-ux-de`) | **Directional metaphor clash + horizontal cramping:** A *vertical* 3-stop scrub rail (`44px`) drives a *horizontal* carousel track while keeping redundant `● ○ ○` horizontal dots, squeezing Left-6 tiles to `~95px` wide. | Make the Left-6 pager **translate vertically (`translate3d(0, -N%, 0)`) in 1:1 physical lockstep** with the vertical thumb rail! Remove the redundant horizontal `● ○ ○` header row to reclaim vertical space, widen split ratio or compact rail to `38px`, and enable 120Hz focus-preserving Quick-Tune Strip nudges. |
| **E · Ambient Inline Forge** (`@pwa-ux-de`) | Strong "zero-modal" thesis, **but severe cockpit clutter at rest:** tabs + `Swap` button + corner `1..6` slot numbers + persistent AI input + 4 suggestion chips + huge multi-row forged card overflows `92%` shade height. | **Calm progressive disclosure:** Hide suggestion chips until input focus, show `1..6` slot numbers *only* during `Swap` mode or active Forged drop, and when **`Try Live`** is active on a forged card, **auto-collapse the upper 6+6 grid (`Live-Peek Forge`)** so the user sees their newly synthesized shim over 75% of the live app! |

---

### 5. Tactile Sol:OS Craft: Typography, Touch Targets, 120Hz Motion & Responsive Fit

1. **Sub-Fitts Touch Targets (`<24px` Web / `<32dp` Android):**
   - **Web `@pwa-ux-abc` (`perm-abc.css`):** `.pabc-ring-step` is **`16×16px`** (L600); `.pabc-dot` is **`6×6px`** (L321); `.perm-b-edge-tap` is **`16px` wide** (L876); `.pabc-nav-arrow`, `.pabc-tile-edit`, and `.perm-c-expand-btn` are **`20×20px`** (L343, L527, L935); `.pabc-range-input` is **`18px` tall** with a **`14×14px`** thumb (L216, L226).
   - **Web `@pwa-ux-de` (`perm-de.css`):** `.sol-pd-dot` is **`6×6px`** (L666); `.sol-de-tile-edit` is **`19×19px`** (L420); `.sol-pd-qt-btn` is **`24×22px`** (L761); `.sol-pe-slot-btn` is **`24×24px`** (L1119); `.sol-de-range` is **`18px` tall** (L199).
   - **Android `@plumbing-engines` (`ShadePanelView.java`):** `pageDotViews` are **`6dp × 6dp`** clickable Views (L417); `pageTabViews` are **`~18dp` tall** (L399); `paperWhiteBtn` is **`~22dp` tall** (L562); `makeFooterButton` is **`~28dp` tall** (L970); modal `"×"` close button has `0dp` vertical padding (L1162).
2. **60–120Hz Motion Killers & Blinking Tinnitus:**
   - **Full `innerHTML` Wipe Kills Tile Toggle Transitions (`perm-a:688`, `perm-b:771`, `perm-c:1085`, `perm-d:730`, `perm-e:799`):** Toggling any tile destroys and recreates `container.innerHTML`, preventing CSS `transition: background 140ms` from running and dropping keyboard focus on `perm-d` Quick-Tune `−/+` buttons!
   - **Android `HorizontalScrollView` Swallows Fling Velocity (`ShadePanelView.java:432-442, 725-730`):** Calling `snapToNearestPage()` immediately on `ACTION_UP` reads static `scrollX` and cancels natural fling momentum — short fast thumb flicks snap *backward* instead of paging!
   - **Infinite Pulsing Dot (`base.css:525`):** `.shim-bar-dot` runs `solPulse 1.6s infinite`, violating Sol:OS Calm-Tech Law 4 (zero blinking peripheral tickers while reading/studying).
3. **Sub-10px Flyspeck Typography (`22` rules at `8px–9.5px`):**
   - Badges, slot numbers, spine labels, and hints drop to `8px`–`9.5px` across `perm-abc.css` and `perm-de.css`. Enforce a **`10px` (`10sp`) minimum floor**.
4. **Responsive Fit Breaks at Both Extremes (Mobile `375px` & Physical DC1 Fullscreen `1184×1584`):**
   - **On Real DC1 Browser in Fullscreen (`base.css:298-305`):** `.dc1-screen` expands to `701–947 CSS px` wide, yet tiles (`54–66px` height) and fonts (`11–12px`) were hardcoded for a `480px` laptop mockup — looking miniaturized and under-scaled on actual DC1 glass!
   - **On Mobile (`≤480px`):** `perm-abc.css:1217` crushes 4 tile columns (`2+2`) into `340px` (`~76px`/tile) causing header nav collision and severe label truncation, while `perm-de.css:1785` stacks Left-6 and Right-6 into a `720px`-tall scrolling tower.

---

## Actionable Wave 2 Directives (Prioritized & Owner-Tagged)

### P0 — Must-Fix in Wave 2 (Blockers for Hardware Truth, Visibility & Safety)

#### `[P0-1]` Eliminate the Shade-Occlusion Paradox via 120Hz Auto-Live-Peek Glass Mode
- **Target Owners:** `@pwa-core`, `@pwa-ux-de`, `@pwa-ux-abc`, `@plumbing-engines`
- **Files:** `web/js/store.js`, `web/js/main.js`, `web/styles/base.css:795-833`, `web/js/customize-modal.js:646-695, 749-786`, `web/styles/perm-de.css:1190-1203`, `web/js/permutations/perm-*.js`, `android/src/com/daylight/solos/contextual/shade/ShadePanelView.java:303-355, 591-643`
- **Acceptance Criteria:**
  1. `@pwa-core`: Add `state.shadePeekMode` (`false | 'scrub' | 'modal'`) + `api.setShadePeek(mode)` and `.is-peeking` / `.is-scrub-peeking` rules on `#dc1-shade-backdrop` and `#dc1-shade-sheet`.
  2. `@pwa-ux-de`: In `customize-modal.js`, clicking `Peek`, `Test`, `Test Live`, or dragging (`pointerdown` → `pointerup`) any `[data-cm-tune]` slider sets `api.setShadePeek('modal')` (retracting `#dc1-shade-sheet` out of the viewport!) and docks `.sol-cm-sheet` cleanly at the bottom (`<=170px` tall, `opacity: 0.96` crisp readable controls — **delete** the `.sol-cm-sheet:hover` snap-back bug in `perm-de.css:1200-1203`!).
  3. `@pwa-ux-abc` & `@pwa-ux-de`: Dragging (`pointerdown` → `pointerup`) any live optical/spatial slider (`brightness`, `warmth`, `ring-thickness`, `widget-ring-dp`, `widget-mask-opacity`) triggers `api.setShadePeek('scrub')` so Coach Rachel, all 4 Light Ring edges, and the self-view lux meter are clearly visible in real time at 60–120Hz.
  4. `@plumbing-engines`: In `ShadePanelView.java`, `onStartTrackingTouch` / `onStopTrackingTouch` on all 4 `SeekBar`s fades the shade scrim and non-active rows to `<=0.08f` alpha (`120ms`) so real DC1 tuning is unoccluded.

#### `[P0-2]` Fix Catastrophic Dark Mode (`1.61:1`) & Focus Mask (`1.00:1`) Contrast Collapses + LivePaper Optical Purity
- **Target Owners:** `@plumbing-engines`, `@pwa-core`
- **Files:** `android/src/com/daylight/solos/contextual/shade/SolTheme.java:99-106`, `ShadePanelView.java:297-369, 490, 550-564, 901, 988-1171`, `web/js/shim-runtime.js:99-100, 208, 236-263`, `web/styles/base.css:359-366, 570-591, 637`, `web/js/main.js:63-78`
- **Acceptance Criteria:**
  1. `@plumbing-engines`: Add `SolTheme.activeSecondaryInk(boolean dark)` returning `OS_400` (`#535353`, `7.69:1`) in Dark Mode and `OS_200` (`#CCCCCC`, `10.84:1`) in Day Mode; replace all hardcoded `SolTheme.OS_*` colors in `ShadePanelView` sliders, dividers, `"SYSTEM"` header (`use inkSecondary`), Light Ring strip, and modals (`makeModalCard`, `showAppSwitcherModal`, `showCustomizeModal`) with `darkMode`-aware `SolTheme` getters refreshed in `applyThemeSurface()`.
  2. `@pwa-core`: Remove `#FFFBF0` RGB pixel tint from `shim-runtime.js:100` (Light Ring SVG pixels must be pure grayscale `#FFFFFF`; warmth renders strictly via `#dc1-frontlight-layer`).
  3. `@pwa-core`: Move `.dc1-frontlight-layer` to `z-index: 95` (`base.css:363`, above `#dc1-modal-mount` `60` and `.dc1-toast` `75`) and update `main.js:66-70` so `dimAlpha` & `amberAlpha` respond accurately to Light Ring `boostBrightness` and `targetBrightness` (`50%..100%`).
  4. `@pwa-core`: In `shim-runtime.js:203-267` & `base.css:570-591`, compute foreground ink from mask luminance (`#000000`/`#1A1A1A`/`#343434` dark masks MUST use `#FFFFFF` headline + `#CCCCCC` subtext, never `#1A1A1A` black-on-black!).

#### `[P0-3]` Defuse the Page-0 Ejection-Seat Hazard & Fix Shade Re-Open Landing
- **Target Owners:** `@pwa-core`, `@pwa-ux-abc`, `@pwa-ux-de`, `@plumbing-engines`
- **Files:** `web/js/store.js:597-613`, `web/js/permutations/perm-a-carousel.js`, `perm-b-context-peek.js`, `perm-c-card-widgets.js:1063`, `perm-d-thumb-spine.js:713`, `perm-e-ambient-forge.js:783`, `android/src/com/daylight/solos/contextual/shade/ShadePanelView.java:761-776`
- **Acceptance Criteria:**
  1. **Distinct Page-0 Launcher Grammar (`@pwa-ux-abc`, `@pwa-ux-de`, `@plumbing-engines`):** Page 0 Pinned App tiles must look unmistakably like external app launchers (recessed app-icon badge + top-right `↗` external-launch indicator + `SWITCH APP` eyebrow), never identical to Page 1 in-app toggle switches.
  2. **Consistent Context-First Re-Open (`@pwa-ux-abc`, `@pwa-ux-de`):** Permutations C, D, and E must reset `currentPage = 1` whenever `state.shadeOpen` transitions from `false` to `true` (matching Perm B).
  3. **Stronger Page-0 Guard & Active-Call Confirm (`@pwa-core`, `@pwa-ux-abc`, `@pwa-ux-de`, `@plumbing-engines`):** Raise horizontal drag threshold for entering Page 0 from `0.18–0.20` to `0.28` width, and when active session shims (e.g. Zoom Light Ring) are running, tapping a *different* app on Page 0 requires a 2-tap confirm state (`Tap again to leave Zoom ↗` for `2.5s`) instead of immediately killing Light Ring on a single accidental tap.

#### `[P0-4]` Differentiate Permutations B, D, and E into Genuinely Distinct Interaction Philosophies
- **Target Owners:** `@pwa-ux-abc`, `@pwa-ux-de`
- **Files:** `web/js/permutations/perm-b-context-peek.js`, `perm-c-card-widgets.js`, `perm-d-thumb-spine.js`, `perm-e-ambient-forge.js`, `web/styles/perm-abc.css`, `web/styles/perm-de.css`
- **Acceptance Criteria:**
  1. **`@pwa-ux-abc` — Upgrade Perm B into "Zero-Swipe Calm Switchboard":** Remove the duplicate `.perm-b-ribbon` and 3-page horizontal carousel from Perm B; render a calm, zero-swipe Left 2×3 active-app switchboard (top 5 active-app tools + 1 dashed `+ Craft` slot, zero Page 0 launchers, zero `14px` cramping) where `Tune` / `+ Craft` auto-retracts the shade into Live-Peek Vellum Mode.
  2. **`@pwa-ux-abc` — Fix Perm C Spatial Constancy:** Remove `grid-auto-flow: dense` (`perm-abc.css:926`) so expanding a `2×1` widget never pulls lower slots up above it, and start Perm C collapsed at rest (1 tap expands hero/any widget cleanly).
  3. **`@pwa-ux-de` — Align Perm D Spine Direction:** Make Perm D's Left-6 pager translate **vertically** (`translate3d(0, -N%, 0)`) in 1:1 physical lockstep with the vertical thumb-spine scrub, remove the redundant horizontal `● ○ ○` dots row, and slim the spine to `38px` so tiles breathe.
  4. **`@pwa-ux-de` — De-Clutter Perm E Resting State:** Hide `.sol-pe-chips` until `#sol-pe-forge-input` is focused (or `+ Forge Below` tapped), hide `.sol-pe-slot-num` (`1..6`) unless `Swap` mode or `forgedResult` is active, and auto-collapse the upper split grid into **Live-Peek Forge** while `Try Live` is active on a forged preview card.

---

### P1 — High-Impact Craft & Hardware Ergonomics Upgrades

#### `[P1-1]` Enforce WCAG AA (`>=4.5:1`) Contrast Across All Micro-Copy & Crisp Inactive Borders
- **Target Owners:** `@pwa-ux-abc`, `@pwa-ux-de`, `@plumbing-engines`, `@pwa-core`
- **Files:** `web/styles/tokens.css:46`, `web/styles/perm-abc.css:298, 416, 471, 627, 735, 1159`, `web/styles/perm-de.css:306, 942`, `ShadePanelView.java:490, 1036, 1041, 1101`
- **Acceptance Criteria:**
  1. Replace every `--os-300` / `--de-muted` / `SolTheme.OS_300` usage on `<18px` text, hints, placeholders, and empty-slot buttons with `--os-400` (`#535353` Day / `#CCCCCC`+ Night, `>=7.0:1`).
  2. Replace off-token hexes (`#ebebeb`, `#f0f0f0`, `#e6e6e6`) with official `--os-*` tokens, align `--os-100` to `rgba(0,0,0,0.08)` / `#DCD5C9`, and use crisp `1px solid var(--os-200)` (or `rgba(0,0,0,0.16)`) borders on inactive `--os-50` tiles so 8-bit LivePaper separation is unmistakable.

#### `[P1-2]` Upgrade Sub-Fitts Touch Targets (`>=32–36px` Scaled Sim / `>=48dp` Native Android) & Minimum `10px` Type Floor
- **Target Owners:** `@pwa-ux-abc`, `@pwa-ux-de`, `@plumbing-engines`
- **Files:** `web/styles/perm-abc.css:186-235, 320-352, 523-537, 597-612, 931-945`, `web/styles/perm-de.css:195-224, 416-430, 665-674, 757-773, 1118-1131`, `ShadePanelView.java:395-425, 556-564, 964-975, 1158-1164`
- **Acceptance Criteria:**
  1. Expand hit areas (via dimensions or invisible hit-padding) to `>=28–32px` in the scaled web simulator for `.pabc-ring-step` (currently `16px`), `.pabc-tile-edit` / `.sol-de-tile-edit` (`19–20px`), `.perm-c-expand-btn` (`20px`), `.sol-pd-qt-btn` (`22px`), `.sol-pe-slot-btn` (`24px`), slider tracks (`>=28px` touch wrap, `18px` thumb), and page dot buttons (`>=24px` tap target around the `6px` visual pill).
  2. On Android `ShadePanelView.java`, enforce `minHeight >= SolTheme.dp(ctx, 44)` (target `48dp`) on `pageTabViews`, `dotsRow` hit targets, `paperWhiteBtn`, `makeFooterButton`, and modal close `"×"`.
  3. Raise all `8px–9.5px` CSS font rules to a hard **`10px` minimum floor**.

#### `[P1-3]` True 60–120Hz LivePaper Motion: Ocular Dimmer Ramp, Velocity Fling & Zero-Blink Calm
- **Target Owners:** `@plumbing-engines`, `@pwa-core`, `@pwa-ux-de`
- **Files:** `android/src/com/daylight/solos/contextual/engine/LightRingEngine.java:105-176`, `ShadePanelView.java:432-442, 725-743`, `web/styles/base.css:465, 525`, `web/js/permutations/perm-d-thumb-spine.js:627-644`
- **Acceptance Criteria:**
  1. `@plumbing-engines` & `@pwa-core`: Ramp Light Ring opacity and frontlight boost smoothly over **`280–320ms`** (`ValueAnimator` on Android; `300ms var(--ease-livepaper)` on Web) on both toggle-ON and toggle-OFF — zero dark-room strobe.
  2. `@plumbing-engines`: Add `VelocityTracker` X-velocity detection (`|vx| > SolTheme.dpf(ctx, 450f)`) to `ShadePanelView`'s `leftPagerScroll` so quick horizontal thumb flicks advance pages naturally at 120Hz instead of snapping backward.
  3. `@pwa-core`: Remove `animation: solPulse 1.6s infinite` from `.shim-bar-dot` (`base.css:525`); use a calm static ink dot.
  4. `@pwa-ux-de`: Preserve button focus (or patch text in-place) when clicking `−/+` nudges in Perm D's Quick-Tune Strip so rapid multi-taps/Enter presses don't drop focus.

#### `[P1-4]` Responsive Scaling on Physical DC1 Fullscreen (`1184×1584`) & Narrow Mobile Viewports
- **Target Owners:** `@pwa-core`, `@pwa-ux-abc`, `@pwa-ux-de`
- **Files:** `web/styles/base.css:247-305, 1466-1481`, `web/styles/perm-abc.css:1217-1242`, `web/styles/perm-de.css:1780-1795`
- **Acceptance Criteria:**
  1. When `.dc1-screen` renders in `body.fullscreen-pwa` or on native DC1 tablet widths (`>=700px` CSS width), scale shade typography, tile heights (`min-height: 84–96px`), icons (`22–24px`), and slider thumbs proportionally (via container query `container-type: inline-size` on `.dc1-screen` or a `fullscreen-pwa` CSS scale token) so controls meet true physical `>=48dp` ergonomics on DC1 glass.
  2. At narrow mobile preview widths (`<=440px`), switch `.pabc-split` cleanly or compact `.pabc-pane-head` (hide nav arrows when `<400px`, keep dots + swipe) so tile labels never crush to 6 characters.

---

### P2 — Polish & Sol:OS Signature Details

#### `[P2-1]` Unify Sol:OS Verbal Battery & Live Warmth Zone Labels Across Web and Android
- **Target Owners:** `@pwa-ux-abc`, `@pwa-ux-de`, `@plumbing-engines`
- **Files:** `web/js/permutations/perm-*.js`, `ShadePanelView.java:357-365`
- **Acceptance Criteria:**
  1. Display Sol:OS signature verbal battery (`plenty · 86%` in editorial/serif) in Web permutation headers matching `ShadePanelView.readVerbalBattery()`.
  2. Update `ShadePanelView.java:358` (`wEnd`) dynamically as `warmthSeek` moves (`paper white` → `warm paper` → `pure amber`) matching `brightnessZoneLabel`.

#### `[P2-2]` Universal `<Esc>` / One-Tap "Clear Active Tools" Panic Reflex in Header
- **Target Owners:** `@pwa-core`, `@plumbing-engines`
- **Files:** `web/index.html:74`, `web/js/main.js:126-130, 242-251`, `ShadePanelView.java:263-279`
- **Acceptance Criteria:**
  1. Make the status-bar active shim badge (`2 shims live` in `main.js:128`) and an in-shade pill (`Clear All` when `activeShims.length > 0`) clickable to strip all active overlays and restore baseline brightness/warmth in `<16ms` (`1` VSYNC frame).
