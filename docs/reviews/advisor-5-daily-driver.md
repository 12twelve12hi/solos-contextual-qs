# Carbon Advisor #5 — Ruthless DC1 Daily Driver & Hero-Test Customer Advocate Review

**Reviewer:** `adv-carbon-daily` (`gemini-4-carbon-high`)
**Persona:** **Anjan** — Daylight DC1 daily driver testing real-world night calls with Coach Rachel, Wacom EMR handwritten task + diagram capture into Todoist, 6 everyday apps (Calendar, Email, Spotify, Kindle, ChatGPT, Anki), all 5 UX Permutations (A–E), and the sideloaded DC1 Android APK.
**Audit Scope:** `spec/contextual-shortcuts.json`, `web/data/contextual-shortcuts.json`, `web/index.html`, `web/js/{main,store,app-simulator,shim-runtime,ink-checklist-modal,customize-modal,ai-composer}.js`, `web/js/permutations/*.js`, `web/styles/*.css`, `android/src/.../{MainActivity,ContextualShadeService,ShadePanelView,LightRingEngine,LightRingView,LightRingGeometry,ShimEngineCoordinator,StylusChecklistOverlay,OcrPipeline}.java`.

---

## Executive Verdict: Where the Magic Hits vs. Where It Breaks

The core thesis of this prototype is **genuinely electric**: anchoring per-app calm superpowers and custom `.solshim` overlays to the Left-6 pager of Sol:OS Quick Settings—while keeping Right-6 hardware settings anchored—feels like an authentic Sol:OS primitive rather than an AI gimmick. Both `spec/contextual-shortcuts.json`, `web/data/contextual-shortcuts.json`, and `android/assets/contextual-shortcuts.json` are in 1:1 byte sync (`diff = 0`), strict 8-bit grayscale tokens (`--os-0`..`--os-1000`) and Sol:OS fonts (`ABC Arizona Flare/Sans`, `ABC ROM Mono`, `PP Editorial New`) are respected with zero EPD/e-ink refresh anti-patterns, and **Sample 1 of the Todoist Ink Checklist** (spatial bounding boxes + `DIAGRAM → TASK #1 (px)` connector arrows + cropped dot-grid PNG thumbnails landing directly in Todoist) is a legitimate *"holy crap, ship this on my DC1 today"* moment.

**However, walking through the live experience cold as Anjan exposes 7 P0 "magic-killers" that will trip him up within the first 30 seconds if not fixed in Wave 2:**

1. **The Quick Settings Shade Blocks Almost Every Shim You Tap (`z-index: 42` over `z-index: 30`):** In the PWA, tapping `Meeting Notes`, `Quick Replies`, `Reading Ruler`, `Quote Clipper`, `Prompt Kit`, `Recall Pad`, or `Privacy Guard` activates the shim *underneath* the open Quick Settings sheet and leaves `shadeOpen = true`. Anjan hears/sees a toast (`"Meeting Notes enabled"`) while staring at the Quick Settings grid blocking 85% of the screen—he can't see or type into the drawer he just opened until he manually dismisses the shade.
2. **Light Ring Visually Whites Out Zoom's Bottom Mute/Cam Toolbar & Top Status Bar (PWA + Android):** `#dc1-shim-layer` (`z-index: 30/38`) paints an opaque `#FFFFFF` border (`opacity: 1.0`) over the entire outer perimeter. At default `36dp` (`~34px` in PWA) it wipes out the 30px `#dc1-status-bar` (`z-index: 25`) and paints solid white over the bottom 34px of Zoom's 56px Mute/Video control bar; at `64dp–96dp` it **100% obliterates Zoom's Mute/Cam buttons** so Anjan is clicking blind through white pixels.
3. **Light Ring Snaps On/Off in 0ms (Blinding Dark-Room Strobe, Zero Optical Ramp):** Both PWA (`layerEl.innerHTML = ...` inserting `.shim-light-ring` straight at `opacity: 1`) and Android (`LightRingEngine.java` adding `LightRingView` at `alpha = 255` + slamming `SCREEN_BRIGHTNESS` to `255` in one frame) have **zero entrance/exit ramp**. In a 14-lux room at night, 0ms full-white + max frontlight feels like a flashbang, not a calm Daylight lamp.
4. **Freehand Drawing in Todoist Ink Checklist Skips Preview & Sends Literal `"Handwritten task #1 (2 words)"` Junk:** If Anjan draws freehand with his stylus or trackpad (instead of clicking `Sample 1`) and taps the primary button **`Convert & Send to Todoist`**, `dispatchTasksToTodoist()` (`ink-checklist-modal.js:1129-1200`) computes segmentation, **never shows him the spatial match overlay or editable OCR preview** (closes the modal in the same synchronous tick!), and injects literal placeholder text **`"Handwritten task #1 (2 words)"`** into Todoist.
5. **First-Load Landing Hides Coach Rachel & Lands Permutation A on Page 0 (Pinned Apps):** Opening the PWA boots with `shadeOpen: true` covering Rachel's dark-room Zoom call, and Permutation A starts on `currentPage = 0` (`Pinned Apps`)—so **Light Ring isn't even on screen when the page loads**. Clicking `✦ Test #1: Zoom Light Ring` jumps straight to the *already-lit* state with the shade closed (skipping the dramatic 14-lux "before" silhouette AND hiding thickness controls).
6. **Android Top Pull-Down Catch Strip Dead-Zones Every App's Top ActionBar (`ContextualShadeService.java:273`):** `attachTopEdgeCatchStrip()` sets `lp.y = statusBarHeight` with `MATCH_PARENT` width and `onTouch` returning `true` on `ACTION_DOWN`. That places an invisible full-width touch-eating strip *below* the status bar (`y = 24dp..48dp`)—swallowing taps on the Back (`←`), Search, and `⋮` buttons of every foreground app on DC1!
7. **Broken/Fake Preset Behaviors Across the 8 Apps:** Anki's `Recall Pad` sets `allowDraw: true` ("write equations, vocab, or Kanji") yet renders no drawing canvas—and clicking its **`Clear pad`** preset button literally saves a text note saying `"Clear pad"` (`shim-runtime.js:417`)! Todoist's `Morning Triage` promises to open `Top-3 Blinder` in its description (`contextual-shortcuts.json:544`) but omits the step in JSON; Calendar's `Jump Today` mutates `activeBlockId` which `renderCalendar()` ignores; Email's `Thread Focus` masks the bottom half of the email body you are trying to read; and 16 of 48 default tiles are repetitive Pomodoro pills that overlap at `top: 40px` if two are active.

---

## 1. The 3-Second First-Impression Test

### What Happens Right Now When Anjan Opens the URL
1. **T = 0s (`store.js:158-161`, `perm-a-carousel.js:25`):**
   - `activeAppId = 'zoom'`, `activePermId = 'a'`, `shadeOpen = true`, `nightAmbience = true`.
   - Because `shadeOpen` is `true`, the white Quick Settings sheet covers the top ~80% of the DC1 screen. Anjan **cannot see Coach Rachel**, cannot read `"It’s a bit dark on your side..."`, and cannot see his dim `14 lux · Dim` self-view PiP.
   - Worse, Perm A boots onto **Page 0 (`Pinned · 6 Apps`)**. The 6 tiles Anjan sees first are app launchers (`Zoom`, `Todoist`, `Calendar`, `Email`, `Spotify`, `Kindle`) + 6 System Settings (`Wi-Fi`, `Bluetooth`, `Quiet`, `Dark`, `Rotation`, `Airplane`). **There is zero contextual shortcut and zero Light Ring visible on first paint.**
2. **T = 2s (Trying the Hero CTA pills in `index.html:50-55`, `main.js:194-206`):**
   - The two Hero Test buttons (`✦ Test #1: Zoom Light Ring`, `✦ Test #2: Todoist Ink Checklist`) are styled with a low-contrast `11px` dashed outline (`.proto-hero-cta` in `base.css:211-225`) tucked into the secondary subbar, visually drowned out by 8 solid app pills and 8 top bar pills.
   - When Anjan clicks `✦ Test #1: Zoom Light Ring`, `main.js:194-199` closes the shade and turns Light Ring ON instantaneously. Because he never saw the dark call *before* the ring turned on, the before/after contrast is lost—and because the shade closed, there is no thickness/warmth slider on screen to try!
   - When Anjan clicks `✦ Test #2: Todoist Ink Checklist`, `main.js:201-206` pops open an empty ruled canvas (`autoloadSample` is not set, and the empty canvas doesn't have an inline 1-tap sample card inside the paper area—only two small `10px` dashed chips in the top toolbar).
3. **Switching Across All 5 UX Permutations (`A`–`E`):**
   - Keyboard shortcuts `1`–`5` (`main.js:252-258`) and the top `UX Perm` pills switch permutations instantaneously (<16ms).
   - **Collision Bug (`main.js:252` vs `perm-a-carousel.js:700`, `perm-b:783`, `perm-c:1097`):** `main.js` intercepts keys `1`–`5` globally and `return`s on line 257 *before* calling `mountedPermDef.onKeyDown(e, api)` on line 265—so Perm A/B/C's `1`/`2`/`3` page-jump handlers are dead code! (Arrow keys `←`/`→` and `Space` work cleanly.)
   - **Desktop Mouse Swipe Broken in Perm E (`perm-e-ambient-forge.js:505`):** Perm A, B, C, and D all support pointer-drag horizontal swiping across the Left-6 grid with a mouse/trackpad. Perm E explicitly aborts on `if (e.pointerType === 'mouse') return;` to preserve HTML5 drag-and-drop on tiles—so when Anjan tries to swipe Perm E's Left-6 grid on his MacBook, he accidentally drags a tile ghost instead of swiping pages!
   - **Missing Repository `README.md`:** There is currently no `README.md` at the repo root—an immediate gap for GitHub visitors and DC1 testers.

---

## 2. Zoom Night Call Realism Audit (Hero Test #1)

| Realism Check | Current Implementation | Daily-Driver Verdict & Exact Defect |
| :--- | :--- | :--- |
| **4-Edge Illumination vs. Zoom Call Controls** | `shim-runtime.js:87-140` draws an SVG `evenodd` hollow path across `0..w, 0..h` inside `#dc1-shim-layer` (`z-index: 30/38`, `pointer-events: none`). Android `LightRingView.java:101-105` draws full-screen `0..w, 0..h` with `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_TOUCHABLE`. | **FAILS VISUAL OBSTRUCTION (P0):** Touch-passthrough works, **but pixels do not pass through `opacity: 1.0` `#FFFFFF`!** In PWA, `#dc1-status-bar` (`30px`, `z-index: 25`) is completely painted over at `36dp` (`~34px`), and Zoom's bottom toolbar (`.sim-zoom-controls`, `~56px` tall at `bottom: 0`) is half-covered in opaque white at `36dp` and **100% whited out at `64dp–96dp`**! On Android DC1 (`270dpi`), `64dp = 108px` and `96dp = 162px` of opaque white completely blind the user to Zoom's bottom Mute/Video/Leave bar. Also, Zoom's 5th control button is labeled `QS Shade` (`.is-end`) instead of a realistic `Leave` button, and `.shim-light-ring-tag` stamps debug text `LIGHT RING · 36dp · 100% · PASSTHROUGH` over the top-right ring. |
| **Top / Bottom / Side Thickness & Self-View Illumination** | Uniform `thicknessDp` (`16–96dp`) in `customize-modal.js:305-333` & `LightRingGeometry.java:90-105`. Self-view face (`app-simulator.js:26-34, 89-115`) switches SVG gradient `#3C3C3C → #E8E8E8` when `ring.active` and applies CSS `filter: brightness(litBrightness)`. | **PARTIAL (P1):** 1) **No asymmetric / bottom-safe thickness:** On a real night call, the DC1 camera is in the **top bezel**—you want a wide `56–80dp` Top + Left/Right arch for flattering key/fill light while clamping the Bottom edge (`16–20dp` or carving a bottom control cutout) so Zoom's Mute/Video/Leave bar stays 100% legible! 2) **Self-view saturation jump:** Because the SVG stops hard-jump to `#E8E8E8` even at `16dp @ 50%`, scrubbing `16dp → 96dp` mostly clips CSS `brightness(1.01 → 1.38)` to blown-out flat white instead of smoothly sculpting face fill + catchlights proportional to `luxBoost`. |
| **Smooth Optical Ramp (No Blinding Strobe)** | PWA replaces `layerEl.innerHTML` (`shim-runtime.js:323`) with `<div class="shim-light-ring" style="opacity:1">`. Android `LightRingEngine.java:109,164` calls `addView` at full alpha + `setLinearBrightnessFraction(1.0f)` (`raw = 255`) and `removeViewImmediate` on off. | **FAILS — 0ms STROBE (P0):** Inserting a fresh DOM node via `innerHTML` does **not** trigger CSS `transition: opacity`, and deleting it removes `#FFFFFF` in 0ms. On Android, jumping DC1 frontlight from `raw ~25` to `raw = 255` + full-white overlay in 0ms is a harsh dark-room strobe. Needs a **280–320ms rotary-dimmer optical ramp** on both turn-on and turn-off. |

---

## 3. Todoist Stylus Notebook Realism Audit (Hero Test #2)

### What Feels Magical Today (Keep & Protect!)
- **Spatial Proximity Geometry & Diagram Cropping (`ink-checklist-modal.js:392-502`, `SpatialDiagramMatcher.java`):** When loaded with `Sample 1: Desk Lamp + Sprint` or `Sample 2: DC1 Spec`, the ruled checkbox margin, dashed `TASK #1` / `DIAGRAM → TASK #1 (px)` proximity connector arrows, inline `p1`/`tomorrow` tag extraction, `[✓]` gutter checkbox detection, and crisp HiDPI dot-grid cropped PNG cards landing directly inside Todoist's task list (`app-simulator.js:175-187`) feel **100% like a signature Daylight DC1 superpower**.
- **Wacom EMR Pressure & Tail-Eraser Details (`ink-checklist-modal.js:1218-1244`):** Velocity-fallback pressure width + Wacom pen `e.pressure` + `e.buttons === 32` tail-eraser detection + `getCoalescedEvents()` high-rate stroke capture are genuinely thoughtful hardware touches.

### Where the Magic Breaks in Real User Testing
1. **P0 — Freehand "Convert & Send" Skips Preview & Injects `"Handwritten task #1 (2 words)"` (`ink-checklist-modal.js:981-986, 1129-1201`):**
   - If Anjan opens `Ink Checklist`, hand-writes two tasks + a sketch, and taps **`Convert & Send to Todoist`** without clicking `Analyze & Match` first:
     - `dispatchTasksToTodoist()` runs `runSegmentationAndPreview()` and calls `closeModal()` on line 1200 in the **exact same synchronous frame**—so Anjan **never sees** the dashed bounding boxes, never sees the `DIAGRAM → TASK` proximity arrows, and never gets a chance to edit/confirm the OCR text!
     - Because freehand strokes lack `sampleHint`, Todoist immediately receives tasks literally titled **`"Handwritten task #1 (2 words)"`**. That turns a 10/10 demo into an instant "oh, the OCR is fake" letdown.
   - **Fix (`@ink-checklist-dev`):**
     1. Run **live non-intrusive background segmentation** ~350ms after `pointerup` (or make the primary button **2-step when un-reviewed freehand strokes exist**: Step 1 `Analyze & Preview OCR` reveals the spatial arrows + auto-focuses/highlights task title inputs for quick confirmation; Step 2 `Send N Tasks to Todoist` dispatches).
     2. Add **real freehand recognition** in PWA: wire an offline stroke/glyph recognizer (at minimum matching printed uppercase/alphanumeric strokes against `GLYPHS` / directional features + browser Canvas OCR heuristic, PLUS an optional `Gemini Vision OCR` key hook in PWA matching Android's `OcrPipeline.GeminiVisionOcrProvider`!) so writing `"CALL RACHEL P1"` or `"FIX HINGE"` actually transcribes real words!
2. **P1 — No Empty-Canvas 1-Tap "Try Handwritten Demo" Prompt & No Diagram Re-Assign Control:**
   - When opened on a laptop without a stylus, the center of the blank canvas should offer a subtle Ghost Paper CTA (`[Load Handwritten Sample + Diagrams]` that vanishes on first pen stroke) so trackpad testers experience the full spatial diagram magic in 1 click.
   - In `.ink-preview-list` (`ink-checklist-modal.js:1089-1119`), add a 1-tap **`→ Task #1 ▾`** cycle chip on each cropped diagram attachment card so if two tasks are nearly equidistant, Anjan can reassign a diagram from Task #1 to Task #2 in one tap.
3. **P1 — Todoist Diagram Thumbnails Aren't Tappable & Tile Uses Generic `edit` Icon:**
   - In `spec/contextual-shortcuts.json:454`, change `"icon": "edit"` to `"icon": "stylus"` (already defined in `icons.js:54`).
   - In `app-simulator.js:178-184`, tapping a `.sim-diagram-card` thumbnail inside Todoist should open a crisp Sol:OS full-size diagram lightbox modal so Anjan can inspect his cropped schematic.

---

## 4. Ruthless Quality Audit of All 8 Apps & All 48 Default Contextual Tiles

### Global P0 Across All 8 Apps: Auto-Dismiss / Retract Shade on Interactive Shim Launch
In `store.js:463-572`, activating **any** `floating_drawer` (11 default tiles across the 8 apps!), `reading_ruler`, `privacy_curtain`, or app-mutating `quick_action` leaves `state.shadeOpen = true`. Because `.dc1-shade-sheet` (`z-index: 42`) sits above `.dc1-shim-layer` (`z-index: 30`), **every drawer and reading ruler opens hidden behind Quick Settings**. Match Android `ShimEngineCoordinator.java:216,236` by auto-closing the shade (`state.shadeOpen = false`) whenever a `floating_drawer`, `ink_checklist_modal`, `reading_ruler`, `privacy_curtain`, or `quick_action` is triggered from a tile tap (and prevent multiple `overlay_bar` pills from colliding at `top: 40px` by vertical stacking or single-bar replacement).

### Per-App Tile Audit (48 Default Tiles)

| App | Strong / Keep Tiles | Weak, Broken, or Generic Tiles Found | Exact Wave 2 Fix / Upgrade |
| :--- | :--- | :--- | :--- |
| **1. Zoom** | `Light Ring` (#1), `Privacy Guard` (#2), `Audio-Only` (#3), `Meeting Notes` (#4), `Recap Mark` (#6) | • **`Light Ring` (#1):** Whites out bottom Mute/Cam bar & top status bar; 0ms strobe; debug tag on ring.<br>• **`Call Pace Bar` (#5):** `warnRemainingMinutes: 5` (`contextual-shortcuts.json:296`) is ignored; freezes at `00:00`.<br>• **`Recap Mark` (#6):** Saves bookmark to `appData.zoom.bookmarks` (`store.js:345`), **which `renderZoom()` never renders anywhere on screen!**<br>• **`Hide Self-View` (Alt):** `.shim-mask-pip` is `bottom: 84px` (`base.css:625`), misaligned by `8px` from `.sim-zoom-self` (`bottom: 76px`, `base.css:1049`)! | • Add bottom call-control safe zone + independent Top/Sides/Bottom (or Arch) ring mode + 300ms optical ramp.<br>• Render a subtle bookmark tick/pill in Zoom when `Recap Mark` is tapped.<br>• Align `.shim-mask-pip` to `bottom: 76px` (`z-index` matched cleanly) and consider promoting **`Hide Self-View`** (a quintessential calm-computing "Paper Mat"!) into Zoom's default 6! |
| **2. Todoist** | `Ink Checklist` (#1), `Focus Sprint` (#2), `Voice Inbox` (#3), `Top-3 Blinder` (#4) | • **`Morning Triage` (#5):** JSON description promises *"opens the Top-3 Blinder"*, **but `steps` (`contextual-shortcuts.json:554-569`) forgot the `focus_mask` step!**<br>• **`Jump Today` (#6):** Sets `filter = 'today'` (already `'today'`), and `renderTodoist()` has no filter UI and still displays `"Backlog"` tasks `t5`/`t6`! | • Add the `Top-3 Blinder` `activate_shim` step to `Morning Triage`.<br>• Make `renderTodoist` actually filter out `Backlog` tasks when `Today` filter is active (with a `Today (4) / All (6)` toggle in Todoist header) **OR** promote **`Quick Capture`** (`todoist_quick_capture`) into Slot #6. |
| **3. Calendar** | `Next-Up Pill` (#1), `Timeblock Lock` (#3) | • **3 of 6 tiles (`#1`, `#3`, `#6 Buffer Guard`) just spawn top countdown pills** (which overlap at `top: 40px`!).<br>• **`Jump Today` (#5):** Sets `activeBlockId = 'e3'`, which `renderCalendar()` (`app-simulator.js:208`) **never reads** (100% visual no-op!).<br>• **`Day Agenda` (#4) & `Quick Event` (#2):** Both open identical generic text-input drawers; `Day Agenda` presets just toast `"Saved preset entry"` instead of showing open slots. | • Make `renderCalendar` visually highlight/scroll `activeBlockId` and let `Next-Up Pill` have a 1-tap **`Join Zoom`** button right inside the HUD pill (switching straight into Rachel's Zoom call!).<br>• Replace redundant `Day Agenda` or `Jump Today` with **`Free Slots`** (`cal_free_slots` — 1-tap copy open windows into clipboard/Email draft!). |
| **4. Email** | `Inbox Timer` (#2), `Clip to Task` (#4 — actually pushes real task to Todoist!) | • **`Thread Focus` (#3 `email_vip_mask`):** Masks `top: 30..94px` and `bottom: 0..64px`, which **covers the bottom of Rachel's email body** while leaving the other 2 unread emails visible!<br>• **`Quick Replies` (#1) & `Compose Now` (#5):** `Draft Reply` renders off-screen at the bottom of `.sim-body` with **no `Send` button** to actually send the reply in the simulator.<br>• **`Digest Mode` (#6):** Spawns another identical 15m timer pill duplicating `#2`. | • Fix `Thread Focus` in `renderEmail` / `FocusMaskEngine` so it **masks/collapses the inbox list** and spotlights the active email letter on clean paper (or swap in **`Newsletter Ruler`** `email_reading_ruler`, which feels magical on LivePaper!).<br>• Auto-scroll to `Draft Reply` and add a working **`Send Reply`** button in `renderEmail`. |
| **5. Spotify** | `Skip ±15s Bar` (#3), `Podcast Notes` (#4), `Focus Audio` (#5), `Night Dimmer` (#6) | • **`Sleep Timer` (#1):** Never pauses Spotify or dims display; freezes Spotify's 1s clock (`&& !anyTicked` bug in `shim-runtime.js:469`), and playback clock never updates DOM.<br>• **`Like Track` (#2):** Marked `toggleable: true` on a `quick_action`, causing QS tile active state to invert out of sync if user clicks `♡ Like` inside Spotify! | • Fix `shim-runtime.js:469` so Spotify's progress bar & `Skip ±15s Bar` clock visibly tick every second when playing.<br>• Sync `spotify_like_track` active state directly with `state.appData.spotify.liked` (and promote **`Audio Output`** cycler `AirPods Pro → DC1 Speakers → Desk DAC` or keep synced!). |
| **6. Kindle** | `Reading Ruler` (#1 — 120Hz draggable band is awesome!), `Night Paper` (#4 — pure amber 100% + 24% light + Quiet) | • **`Quote Clipper` (#3):** Saves to `kindle_quotes` drawer only—never adds to `state.appData.kindle.highlights` or shows a Marginalia card on the Kindle page.<br>• **`Vocab Notes` (#5):** Secretly creates a live Anki flashcard (`store.js:874`), **but toasts generic `"Saved to active app"`** so Anjan never discovers the Kindle → Anki bridge!<br>• **`Reading Pacer` (#2) & `Chapter Goal` (#6):** Duplicate top countdown pills; `260 WPM` is static text. | • Show a crisp toast `"Added flashcard to Anki Deck (43 due) →"` when saving a `Vocab Notes` entry, and render saved `Quote Clipper` marginalia footnotes in Kindle!<br>• Add a visual line-pacing tick or page-turn ETA calculation to `Reading Pacer`, and swap redundant `Chapter Goal` (#6) for **`Margin Glow`** (`kindle_margin_light`) or **`Stylus Margin Sketch`**. |
| **7. ChatGPT** | `Prompt Kit` (#1), `Clip Answer` (#3), `Deep Think` (#4), `Reader Mask` (#6) | • **`Voice Mode` (#2):** `toggleable: false` even though `store.js:370` toggles `voiceActive` on/off—tile never shows active dot when `● Voice Listening` is live!<br>• **`Session Bar` (#5):** Near-duplicate 15m Pomodoro pill right beside `Deep Think` (20m Pomodoro pill in Slot #4).<br>• Simulated ChatGPT screen (`app-simulator.js:321`) has **no message input bar** at the bottom. | • Make `Voice Mode` reflect `voiceActive` state and add a working bottom prompt input bar in `renderChatGPT` (whose chrome `Reader Mask` cleanly veils when reading!).<br>• Replace redundant `Session Bar` (#5) with **`Context Bank`** (`chatgpt_context_blocks`) or **`Ink Sketch Prompt`** (`ink_checklist_modal` adapted for sketching diagrams into ChatGPT!). |
| **8. Anki** | `Card Pace Bar` (#1), `Study Lock` (#4), `Leech Notes` (#5), `Streak Goal` (#6 — live `done/50` bottom bar!) | • **`Recall Pad` (#2 `anki_scratchpad`):** Sets `allowDraw: true` ("write equations, vocab, or Kanji"), **but has NO stylus drawing canvas**—and clicking the **`Clear pad`** preset chip literally saves `"Clear pad"` as a text note (`shim-runtime.js:417`)!<br>• **`Answer Veil` (#3):** Covers bottom 48% of card with **no tap-to-reveal button on the veil**, forcing a Quick Settings pull-down on every single flashcard! | • **Embed a compact Wacom stylus ink scratchpad canvas** inside `floating_drawer` whenever `cfg.allowDraw === true` with a real **`Clear Ink`** button (fixing the `"Clear pad"` bug!).<br>• Add an on-veil **`Tap to Reveal Answer`** toggle pill on `Answer Veil` (`maskKind === 'answer_reveal_mask'`) that auto-re-veils when Anjan taps `Again/Hard/Good/Easy` for the next card! |

---

## 5. Onboarding, Tryability & 2-Minute Guided Hero Tour

To let Anjan test every capability effortlessly in **under 2 minutes** on desktop or DC1:

### A. Upgrade Top Workbench Bar into a Guided 3-Stop Hero Tour + `Reset Demo`
1. **First-Paint Experience (`store.js` / `main.js`):**
   - Boot onto **Zoom Night Call (`nightAmbience: true`)** with **`shadeOpen: false`** (or Perm B `Context-First`) so Anjan immediately sees Coach Rachel in the dark room (`"It's a bit dark on your side..."`) and his dim `14 lux · Dim` face, accompanied by a non-blocking Sol:OS callout pill above/inside the bezel: **`▾ Pull Quick Settings (or run Hero Tour 1 → 2 → 3)`**.
   - If keeping **Permutation A** as default `?perm=a`, open Perm A on **`Page 1` (Active App Shortcuts)** whenever an app is active (or pulse the `Zoom` page tab) so Light Ring is 1 tap away, never buried behind Page 0 launchers.
2. **Make the 3 Guided Hero Pills High-Contrast & Educational (`index.html` + `main.js`):**
   - **`① Hero 1: Zoom Night Light Ring`** — Shows the dark 14-lux call for `500ms`, smoothly ramps the `#FFFFFF` Light Ring on over `300ms` (watching Rachel's quote & self-view lux transform live!), and opens the compact Light Ring thickness/arch tuner strip without covering Rachel's face.
   - **`② Hero 2: Todoist Stylus Ink → OCR`** — Switches to Todoist, opens `Ink Checklist`, and shows a 1-tap **`[Load Handwritten Sample + Diagrams]`** ghost card directly on the empty canvas (which disappears instantly on first Wacom pen/mouse stroke, or loads Sample 1 in 1 click).
   - **`③ Hero 3: AI `.solshim` Forge`** — Opens Permutation E (or Ask AI Studio) pre-filled with `"64dp warm softbox light ring for Rachel"`, synthesizes the inspectable `.solshim` v1 JSON + capabilities, and highlights **`Try Live`**.
   - **`↺ Reset`** button in `.proto-bar` — Clears `localStorage` (`solos_contextual_qs_state_v1`) and resets `appData` to clean defaults in 1 click.
3. **Collapse Workbench Chrome Automatically on Small Screens / DC1 Portrait:**
   - On `max-width: 768px`, collapse `.proto-bar` + `.proto-subbar` into a single compact 40px drawer header (`Perm A–E` | `Hero 1 · 2` | `Apps ▾`) so the DC1 3:4 hardware frame gets >88% of vertical viewport height.

### B. Recommended `README.md` 2-Minute Walkthrough Structure
Create `/README.md` structured specifically for Anjan's 2-minute evaluation:
1. **Live Interactive PWA Links (Zero Install):**
   - Primary link + deep-links straight into each Hero Test & UX Permutation:
     - `?perm=b&app=zoom&shade=0&night=1` (Hero #1: Zoom Night Call w/ Rachel)
     - `?perm=b&app=todoist&shade=1&night=0` (Hero #2: Todoist Wacom Stylus Ink Checklist)
     - `?perm=a` (Carousel) · `?perm=b` (Context-First Peek) · `?perm=c` (Live Micro-Widgets) · `?perm=d` (Thumb-Arc Spine) · `?perm=e` (Inline AI Forge)
2. **The 90-Second Hero Walkthrough (3 Concrete Moments):**
   - **0:00–0:30 — Night Call w/ Coach Rachel (`Zoom` → `Light Ring`):** Toggle on, scrub thickness/warmth, click `Mute` right through the ring (`FLAG_NOT_TOUCHABLE` / `pointer-events: none`), toggle off to verify frontlight restore.
   - **0:30–1:10 — Wacom Stylus Notebook (`Todoist` → `Ink Checklist`):** Draw tasks + adjacent diagrams (or tap `Sample 1`), see stroke segmentation + Euclidean proximity diagram-to-task arrows, send cropped PNG diagrams into Todoist.
   - **1:10–1:45 — Forge a Custom `.solshim` + Try All 8 Apps:** Synthesize a custom shim in Perm E / Ask AI, inspect `.solshim` JSON, and test `Kindle Reading Ruler`, `Anki Recall Pad`, and `Spotify Skip Bar`.
3. **Install & Test on Physical Daylight DC1 (`JMBR00380` / `JMBR00405`):**
   - Exact 3-line command: `./android/build.sh && adb install -r dist/solos-contextual-qs.apk && ./android/grant-access.sh` + optional Todoist REST v2 / Gemini Vision OCR keys in `MainActivity`.
4. **AOSP SystemUI Handoff Pointer:** Direct link to `docs/AOSP_BUILD_SERVER_PROMPT.md`, `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md`, and `spec/solshim-v1.schema.json`.

---

## 6. Prioritized Wave 2 Directives (Tagged by Owner)

### P0 — Must-Fix in Wave 2 (Showstoppers & Hero-Test Blockers)

- **`[P0-1]` `@plumbing-engines` — Fix Android Top Pull-Down Catch Strip Blocking Every App's Top Toolbar (`ContextualShadeService.java:257-345`)**
  - **Defect:** `lp.y = statusBarHeight` with `MATCH_PARENT` width and `onTouch` returning `true` on `ACTION_DOWN` places an invisible full-width touch blocker across `y = 24dp..48dp`, eating Back/Search/Menu taps in every foreground Android app on DC1.
  - **Fix:** Anchor `catchStripView` to `lp.y = 0`, constrain width to a centered top-bezel pill zone (e.g., `200dp` wide, `14dp` tall, `Gravity.TOP | Gravity.CENTER_HORIZONTAL`), and pass through pure taps (`!dragging`) cleanly.

- **`[P0-2]` `@pwa-core` & `@plumbing-engines` — Prevent Light Ring from Whiting Out Zoom's Mute/Video/Leave Bar + Add 300ms Optical Ramp (`shim-runtime.js:87-140, 323`, `base.css:370, 460-488`, `app-simulator.js:25-35, 128-149`, `LightRingView.java`, `LightRingEngine.java`)**
  - **Defect:** Opaque `#FFFFFF` ring (`z-index: 38`) covers `#dc1-status-bar` (`z-index: 25`) and completely obscures Zoom's bottom Mute/Cam toolbar at `36dp–96dp`; turns on/off in 0ms (strobe); displays debug `.shim-light-ring-tag`; lacks independent top/bottom edge control.
  - **Fix:**
    1. Keep Zoom's bottom call-control bar (and `#dc1-status-bar`) 100% legible—either via a rounded **Bottom Control Safe-Zone Cutout / Arch Mode** (thick Top + Left/Right key light, slim `14dp` bottom edge or pill cutout over `.sim-zoom-controls`) or viewport inset, and add a real `Leave` button in `.sim-zoom-controls`.
    2. Remove the permanent `.shim-light-ring-tag` debug badge (or auto-fade it out after `1.2s`).
    3. Animate Light Ring turn-on (`~300ms` ease-out ramp) and turn-off (`~220ms` ramp) in both PWA (keep persistent DOM layer or `@keyframes` fade instead of raw `innerHTML` snap) and Android (`ValueAnimator` on `LightRingView` alpha + stepped frontlight ramp in `LightRingEngine`).

- **`[P0-3]` `@ink-checklist-dev` — Fix Freehand "Convert & Send" Skipping Preview & Sending `"Handwritten task #1 (2 words)"` (`web/js/ink-checklist-modal.js:973-1019, 1129-1201`)**
  - **Defect:** Drawing freehand and clicking `Convert & Send to Todoist` immediately closes the modal in 0ms without showing spatial matching arrows or editable OCR cards, dumping `"Handwritten task #1 (2 words)"` into Todoist.
  - **Fix:**
    1. Run live stroke segmentation ~350ms after `pointerup` so `TASK #N` and `DIAGRAM → TASK #N (px)` arrows appear *live while sketching*, and when `Convert & Preview` is clicked on un-confirmed freehand strokes, open `.ink-preview-panel` first (selecting the task title input for instant confirmation/edit) before dispatching on `Send N Tasks to Todoist`.
    2. Add offline glyph/stroke character recognition (matching printed strokes + optional browser Gemini Vision API key in PWA matching `OcrPipeline.java`) + an empty-canvas `[Load Handwritten Sample + Diagrams]` 1-tap ghost button that clears on first pen stroke.

- **`[P0-4]` `@pwa-core` — Auto-Close Quick Settings Shade When Interactive Drawers, Rulers, Masks, or Quick-Actions Are Triggered (`web/js/store.js:463-572`, `web/js/shim-runtime.js:302-333`)**
  - **Defect:** `.dc1-shade-sheet` (`z-index: 42`) stays open on top of `.dc1-shim-layer` (`z-index: 30`), hiding all 11 `floating_drawer` tiles, `Reading Ruler`, and `Privacy Guard` when tapped.
  - **Fix:** Auto-set `state.shadeOpen = false` when activating `floating_drawer`, `ink_checklist_modal`, `focus_mask` (`reading_ruler` / `privacy_curtain`), or `quick_action`, and vertically stack (or replace) multiple `overlay_bar` pills so they never overlap at `top: 40px`.

- **`[P0-5]` `@pwa-core` — Fix Broken Tile Runtime Behaviors Across the 8 Apps (`spec/contextual-shortcuts.json`, `web/data/contextual-shortcuts.json`, `web/js/shim-runtime.js`, `web/js/app-simulator.js`, `web/js/store.js`)**
  - **Fix all 5 broken behaviors:**
    1. **Anki `Recall Pad` (`anki_scratchpad`):** Render a real Wacom stylus mini-canvas inside `floating_drawer` when `cfg.allowDraw === true`, and fix the `"Clear pad"` preset chip so it clears the pad instead of saving the string `"Clear pad"` as a note!
    2. **Todoist `Morning Triage` (`todoist_today_triage`):** Add the missing `Top-3 Blinder` (`focus_mask`) step promised by its description, and make Todoist's `Today` vs `All` filter visibly hide/show `Backlog` tasks.
    3. **Spotify (`spotify_sleep_timer` & `spotify_like_track`):** Fix `&& !anyTicked` in `shim-runtime.js:469` and emit/update DOM so Spotify's playback bar & `Skip ±15s Bar` tick live; sync `Like Track` active state to `appData.spotify.liked`.
    4. **Email `Thread Focus` (`email_vip_mask`) & `Draft Reply`:** Mask/collapse the *inbox list* rather than masking the bottom of Rachel's open email body, and add a working `Send Reply` button to `Draft Reply`.
    5. **Anki `Answer Veil` (`anki_answer_mask`) & Calendar `Jump Today`:** Add a 1-tap `Tap to Reveal` button directly on `Answer Veil` (auto-re-veiling on next card), and wire `activeBlockId` + a `Join Zoom` action pill in Calendar.

---

### P1 — High-Impact Daily-Driver Upgrades

- **`[P1-1]` `@pwa-core` & `@pwa-ux-abc` — Fix First-Impression Landing & Upgrade Hero Tour CTAs + Write `README.md` (`web/index.html`, `web/js/main.js`, `web/js/permutations/perm-a-carousel.js`, `README.md`)**
  - Boot with Rachel's dark-room Zoom call visible (`shadeOpen: false` or Perm B `Context-First`, and land Perm A on `Page 1` when switching apps from Page 0 or opening over an active app).
  - Upgrade `✦ Test #1` into a 500ms dark-before → 300ms smooth Light Ring ramp + live thickness tuner flow; add `✦ Test #3: AI Shim Forge` and `↺ Reset`; fix `main.js:252` `1`–`5` key interception conflict; write the 2-minute `README.md`.
- **`[P1-2]` `@pwa-ux-de` — Add Independent Top/Sides/Bottom ("Arch Mode") Light Ring Control in Tune Tab & Fix Perm E Mouse Swipe (`web/js/customize-modal.js:295-404`, `web/js/permutations/perm-e-ambient-forge.js:505`)**
  - Add a `Bottom-Safe Arch` toggle (or Top/Sides vs. Bottom thickness slider) in `Tune Params` for `light_ring`.
  - In `perm-e-ambient-forge.js:505`, only disable horizontal pointer-swipe on `mouse` when `reorderMode === true` (not during normal paging!).
- **`[P1-3]` `@pwa-ux-abc` — Polish Perm C Expanded Grid Symmetry & Card Tap Behavior (`web/js/permutations/perm-c-card-widgets.js`, `web/styles/perm-abc.css:922-970`)**
  - Keep Left and Right panes height-balanced when a 2×1 widget expands, and make tapping the Light Ring widget header/preview toggle ON/OFF intuitively (not just the tiny `9px` corner badge).
- **`[P1-4]` `@ink-checklist-dev` — Add 1-Tap Diagram Task Re-Assignment (`→ Task #N ▾`) & Todoist Diagram Lightbox (`web/js/ink-checklist-modal.js:1089-1120`, `web/js/app-simulator.js:175-188`)**
  - Let Anjan cycle which task a cropped diagram attaches to before sending, and click any attached PNG diagram in Todoist to view it full-size. Also update `todoist-ink-checklist` icon from `"edit"` to `"stylus"`.
- **`[P1-5]` `@pwa-core` — De-Duplicate Pomodoro Overload & Surface Cross-App Bridge Feedback (`spec/contextual-shortcuts.json`, `web/js/store.js:874-889`)**
  - Replace redundant timer pills (`chatgpt_session_bar`, `kindle_chapter_goal`, `cal_agenda_peek`) with DC1-native capabilities (`Context Bank` / `Ink Sketch Prompt`, `Margin Glow`, `Free Slots`), and toast explicit cross-app confirmation (`"Card added to Anki (43 due)"`) when `Kindle Vocab Notes` creates an Anki card.

---

### P2 — Polish & Hardware Refinement

- **`[P2-1]` `@pwa-core` — Mobile / DC1 Portrait Workbench Compaction (`web/styles/base.css:1465-1481`):** Collapse `.proto-bar` + `.proto-subbar` into a single compact toolbar below `768px` width so the DC1 bezel doesn't lose ~190px of vertical screen real estate.
- **`[P2-2]` `@pwa-core` — Smooth Self-View Face Sculpting & Continuous Warmth Interpolation (`web/js/app-simulator.js:26-35, 94-114`, `web/js/shim-runtime.js:98-101`):** Interpolate self-view SVG key-light gradient stops continuously with `luxBoost` (`0..120`) so scrubbing `16dp → 96dp` sculpts shadow fill rather than clipping CSS `brightness()`, and interpolate ring warmth smoothly across `amberRateTarget` `256..511`.
- **`[P2-3]` `@plumbing-engines` — `MainActivity.java` Dark-Card Light Ring Preview on Real DC1 (`MainActivity.java:140-162`):** Because `MainActivity` has a pure `#FFFFFF` (`OS_0`) background, toggling Light Ring while inside `MainActivity` blends white-on-white; either dim `MainActivity`'s hero preview card to `OS_900` when Light Ring is active or offer a 1-tap `Launch Zoom + Light Ring` button when `us.zoom.videomeetings` is installed.
