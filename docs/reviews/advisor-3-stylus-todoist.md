# Carbon Advisor #3 Review — Wacom EMR Stylus & Todoist Ink-to-OCR + Spatial Diagram Pipeline

**Reviewer:** `adv-carbon-stylus` (Carbon Advisor #3 — Wacom EMR Stylus & Todoist Ink-to-OCR+Diagram Realist)  
**Target Platform:** Daylight Computer DC1 (LivePaper 60–120 Hz Reflective/Transflective LCD · 8-bit 256-Level Grayscale · Wacom EMR Stylus · Zero EPD/E-Ink Workarounds)  
**Audit Scope (Hero Test #2):**
- Android: `android/src/com/daylight/solos/contextual/ink/{InkStroke,StrokeClassifier,SpatialDiagramMatcher,OcrPipeline,TodoistApiClient,StylusChecklistOverlay}.java`, `ShimEngineCoordinator.java`, `ContextualShadeService.java`, `MainActivity.java`, `android/test/{SmokeTest.java,run-tests.sh}`
- Web PWA: `web/js/ink-checklist-modal.js`, `web/styles/ink-checklist.css`, `web/js/app-simulator.js`, `web/js/store.js`, `web/js/shim-runtime.js`, `web/js/main.js`, `web/styles/base.css`, `spec/contextual-shortcuts.json`

---

## Executive Verdict

Wave 1 delivered an impressive end-to-end skeleton for **Hero Test #2**: both Android and the PWA render a lined monochrome notebook modal, segment strokes into task lines vs. diagram clusters, compute proximity connectors, crop real grayscale PNGs with Sol:OS dot-grid paper backgrounds, and inject tasks + thumbnails into Todoist.

**However, ruthless interrogation and empirical execution of the actual geometry math expose why the built-in Sample Notes look great while real freehand Wacom EMR writing breaks immediately:**
1. **Sample Notes Cheat the Classifier:** Both `StylusChecklistOverlay.java:1262-1282` and `ink-checklist-modal.js:744-776` stamp every sample handwriting stroke with `manualTag = "task"` and `sampleHint = "<exact OCR string>"`, bypassing Stage 1 & Stage 2 auto-classification and row clustering. When a human writes freehand in default `Tag: Auto` mode, **a single tall cursive `f`/`g`/`y` (`h > 1.25 × rowH`) triggers a 12-hop Stage 2 region-grow chain reaction that devours the entire handwritten task line into a "Diagram."**
2. **Zero Post-Hoc Human Correction:** Once segmented, `DiagramAttachment.matchedTaskIndex` is immutable in UI — **there is no 1-tap way to re-assign a sketch from Task #1 to Task #2**, no way to flip a misclassified Task ↔ Diagram box without erasing and redrawing, and on freehand strokes in the PWA, clicking **Convert & Send to Todoist** runs segmentation and `closeModal()` in the *exact same synchronous tick (`0 ms`)* so the user never even sees the bounding boxes, tether lines, or editable preview before the modal vanishes.
3. **Zero Sacred Ink Persistence (`SlipRoll` Missing):** Tapping the outer scrim, pressing `<Esc>`/`Back`, or receiving an Android app-switch event immediately destroys all in-memory strokes (`InkStroke.toJson()`/`fromJson()` exist in `InkStroke.java:255-291` but are **never called anywhere**).
4. **Live Android OCR & Todoist Sync Will Fail on Real Hardware:** `StylusChecklistOverlay.runAnalysisAndPreview()` calls `GeminiVisionOcrProvider` (`HttpURLConnection`) **synchronously on the Android Main UI Thread**, throwing `NetworkOnMainThreadException` (silently swallowed at `OcrPipeline.java:134`, so Gemini OCR *never* succeeds on DC1). Meanwhile, `TodoistApiClient.java:47-49` targets sunsetted Todoist `/rest/v2/*` and `/sync/v9/uploads` endpoints (`410 Gone` vs. unified `/api/v1/*`), and writes offline `outbox_*.json` files to a write-only folder that nothing ever drains or retries.
5. **PWA Payoff Missing Tap-to-Zoom Lightbox & Palm Rejection:** Cropped PNG thumbnails in `app-simulator.js:178-184` (`max-height: 92px`) and `StylusChecklistOverlay.java:681-689` (`56×40dp`) have zero tap-to-zoom lightbox, and `ink-checklist-modal.js` lacks Wacom palm rejection and multi-pointer `pointerId` isolation.

---

## Empirical Geometry & Metadata Test Bench Results

Executing `window.SolOSInkChecklist._internals` (`classifyStrokes`, `matchAndCropDiagrams`, `parseInlineMetadata` — identical 1:1 math to `StrokeClassifier.java` & `SpatialDiagramMatcher.java` with `rowH = 44`) against 8 realistic freehand cases produced 8 concrete failures:

| # | Real-World Stylus Scenario (Untagged Freehand `manualTag = null`) | Actual Wave 1 Output | Root Cause (Exact Lines) |
|---|---|---|---|
| **T1** | Handwritten task `[ ] Call for quote` where cursive **`f`** spans ascender-to-descender (`y = 4..62`, `h = 58px` on `44px` line) | **`diagrams: 1` (3 words eaten!)**, `tasks: 1` (empty checkbox only) | `StrokeClassifier.java:150` / `ink-checklist-modal.js:185`: `h > rowH * 1.24` (`54.6px`) flags `"for"` as diagram seed; Stage 2 (`growRadius = 20.2px`) transitively absorbs `"Call"` and `"quote"`. |
| **T2** | Right-margin diagram (`x = 230..325`) drawn `14px` right of Task 2's final word (`[ ] Send spec today`, `x = 54..216`) | **Entire Task 2 (`"Send spec today"`) swallowed into Diagram #1** (`diagramBoundsLeft: 54`) | `StrokeClassifier.java:165-197` / `ink-checklist-modal.js:195-220`: 12-iteration transitive region-grow absorbs any stroke `< 3.0 × rowH` wide (`132px`) within `20.2px` of *any* already-absorbed stroke, eating the sentence word-by-word right-to-left. |
| **T3** | Horizontal timeline / 2-stroke open L-boxes (`h = 32px, w = 220px`) drawn below Task 1 | **`diagrams: 0`, `tasks: 2`** (wireframe turned into fake `"Handwritten task #2"`) | `StrokeClassifier.java:150-159`: requires *single-stroke* `isClosedLoop()` or `h > 1.25 × rowH`. Humans routinely sketch boxes in 2–4 strokes and draw horizontal timelines `< 1.1 × rowH` tall. |
| **T4** | Small margin arrow + icon (`30×32px`) drawn to the right of Task 1 (`x = 260..345`) | **`diagrams: 0`** — merged directly into Task 1 text row (`bounds.right = 345`) | `buildTaskLineClusters` (`StrokeClassifier.java:342-373`) merges all non-diagram strokes within `|cy - rowCenter| <= 0.56 × rowH` regardless of a `100px+` horizontal margin gap. |
| **T5** | Diagram sketched **`18px` below Task 1** (`y = 48..100`), then Task 2 written on the next free ruled line **`10px` below diagram** (`y = 110..124`) | **Matched to `Task #2` (`matchedTaskIndex: 1`)** instead of `Task #1` | `SpatialDiagramMatcher.java:124-126` / `ink-checklist-modal.js:416`: `0.92` below-affinity (`18 × 0.92 = 16.56`) loses whenever the next task line sits `<= 16px` under the sketch's bottom edge. |
| **T6** | Tall right-margin sketch (`x = 240..350, y = 14..80`) aligned top-to-top with **short Task 1** (`"Fix lamp"`, `right = 130, y = 16..30`) while overlapping **long Task 2** (`right = 225, y = 60..74`) | **Matched to `Task #2`** (`score = 13.2` vs `96.8`) | `SpatialDiagramMatcher.java:110,120`: `rectEdgeDistance` penalizes short task titles by `95px` horizontal whitespace, and `sameVerticalBand` (`±12px`) matches *both* tasks equally instead of weighting top-edge / vertical-overlap alignment. |
| **T7** | `parseInlineMetadata("Clean garage Saturday p2")` & `"Buy brass lamp bracket"` in PWA | `Saturday` ignored → **`due: "Today"`**; no-due task forced to **`due: "Today"`** | `ink-checklist-modal.js:369,377`: hardcodes default `due = 'Today'` (unlike Android's `""`) and omits `saturday\|sunday\|sat\|sun` from regex. |
| **T8** | `parseInlineMetadata("Read Friday report tomorrow p1")` in both Android & PWA | Sets **`due: "Friday"`** and leaves `"tomorrow"` dangling in title | `OcrPipeline.java:323` & `ink-checklist-modal.js:377`: non-global first-match picks mid-sentence `"Friday"` instead of trailing due token `"tomorrow"`. |

---

## P0 Directives — Must-Fix in Wave 2

### P0-1 · 1-Tap Human-in-the-Loop Diagram Re-Assignment, Task↔Diagram Flip & Two-Beat Visual Staging
- **Owners:** `@ink-checklist-dev` (Android `StylusChecklistOverlay.java`, `SpatialDiagramMatcher.java`, `OcrPipeline.java` + PWA `web/js/ink-checklist-modal.js`, `web/styles/ink-checklist.css`)
- **Evidence:**
  - `SpatialDiagramMatcher.java:27` makes `matchedTaskIndex` `final`; `StylusChecklistOverlay.java:674-708` and `ink-checklist-modal.js:1089-1119` render static attachment cards with **zero UI to move a diagram from Task #1 to Task #2 (or detach it)**.
  - `StylusChecklistOverlay.java:369-382` and `ink-checklist-modal.js:1415` only allow tagging *future* strokes before drawing; `StrokeClassifier.applyManualTagToRegion()` (`StrokeClassifier.java:225`) is dead code never wired to UI.
  - `ink-checklist-modal.js:1129-1201`: clicking **Convert & Send to Todoist** after drawing freehand runs `runSegmentationAndPreview()` at line `1131` and immediately calls `closeModal()` at line `1200` (`0 ms` later), so the user **never sees the segmentation overlay or edits `"Handwritten task #1"`** before tasks are injected and the modal closes.
  - `StylusChecklistOverlay.java:622-631`: Android preview cards lack tap-to-toggle checkbox completion, priority cycling (`P1..P4`), due-date toggle, and task-row delete (`×`).
- **Required Fix & Acceptance Criteria:**
  1. **1-Tap Diagram Re-Assignment Pill:** On every cropped diagram card in the preview panel (both Android & PWA) *and* on tapping a `[DIAGRAM → TASK #N]` tag on the canvas, provide a 1-tap target selector (`[→ Task #1 ▾]` / cycle chip `#1 → #2 → … → Unattached`) that mutates `att.matchedTaskIndex`, recomputes `att.connector` (`computeConnectorEndpoints`), and immediately updates both the preview card placement and the live dashed proximity tether on the canvas at 60–120 Hz.
  2. **1-Tap Post-Hoc Task ↔ Diagram Flip:** Tapping any `[TASK #N]` or `[DIAGRAM]` bounding-box header pill on the canvas (or a `[⇄ Sketch]` / `[⇄ Task]` chip on the preview row) sets `manualTag` (`"diagram"` or `"task"`) on all strokes in that cluster and re-runs `classify` + `matchAndCrop` in `<10 ms`.
  3. **Full Inline Task Metadata Editing:** Make checkbox (`[ ]`/`[✓]`), Priority pill (`P1 → P2 → P3 → P4`), Due pill (`Today → Tomorrow → Next Week → None`), and row delete (`×`) interactive 1-tap controls in both Android and PWA.
  4. **Two-Beat Visual Staging on Freehand Draw:** When `analysisState` / `lastClassification` is not yet staged, tapping the primary CTA runs **Stage & Preview** (revealing bounding boxes, dashed tethers, cropped PNGs, and inline editors, while updating the primary button to **`Confirm & Send N Tasks →`**). A second tap (or `<Enter>`) commits to Todoist. (Sample Note buttons already run Stage & Preview on load, so sending a sample remains 1 tap.)

---

### P0-2 · Sacred Ink `SlipRoll` Persistence ("Paper Never Evaporates")
- **Owners:** `@ink-checklist-dev` (`InkStroke.java`, `StylusChecklistOverlay.java`, `web/js/ink-checklist-modal.js`), `@plumbing-engines` (`ShimEngineCoordinator.java`)
- **Evidence:**
  - `StylusChecklistOverlay.java:198-214`: single tap on `rootScrim` or `KEYCODE_BACK`/`KEYCODE_ESCAPE` calls `dismiss()`, permanently wiping `InkNotebookView.strokes`. `InkStroke.toJson()`/`fromJson()` (`InkStroke.java:255-291`) are completely unused.
  - `ShimEngineCoordinator.java:149-158`: if any notification/call changes the foreground app away from `com.todoist`, `deactivateForPackage` calls `StylusChecklistOverlay.dismiss()`, destroying in-progress ink without warning.
  - `ink-checklist-modal.js:1383,1448-1450,1513-1517`: clicking outside `.ink-modal-card` or pressing `<Esc>` calls `closeModal()`, and next `openModal()` resets `strokes = []` with zero `localStorage` persistence.
- **Required Fix & Acceptance Criteria:**
  1. **Immediate Stroke-Level `SlipRoll` Auto-Save (`<5 ms`):** Persist the active ink canvas (`strokes`, `manualTag`s, staged `parsedTasks` title edits, and `matchedTaskIndex` overrides) on every stroke completion (`ACTION_UP` / `pointerup`), `Undo`, `Erase`, and `dismiss()`/`closeModal()`:
     - **Android:** `filesDir/ink_captures/slip_roll_active.json` (atomic temp-file rename via `InkStroke.toJson()`) + `filesDir/ink_captures/slip_roll_history.json` (ring buffer of last 20 slips).
     - **PWA:** `localStorage['solos_todoist_slip_roll_v1']` (`{ activeDraft, history }` capped to 20 slips).
  2. **Automatic Draft Restoration on Re-Open:** Opening `Ink Checklist` when `activeDraft.strokes.length > 0` immediately restores every stroke onto the lined canvas (even after outside-tap, `<Esc>`, Android `Back`, app-switch, or page reload) and shows a calm status pill: `"Restored draft (N strokes) · [Recent Slips]"`.
  3. **Safe Clear & Post-Send Archive:** `Clear` pushes the current non-empty slip onto the Undo stack *and* `history` before clearing so 1 tap on `Undo` (or `Recent Slips`) recovers an accidental clear. `activeDraft` is cleared only after successful Todoist dispatch, archiving the sent slip into `history`.

---

### P0-3 · Fix `StrokeClassifier` Cursive-Ascender Contagion & Multi-Stroke Open Diagram Blindness
- **Owners:** `@ink-checklist-dev` (`StrokeClassifier.java`, `web/js/ink-checklist-modal.js`, plus new headless JVM tests in `android/test/`)
- **Evidence:**
  - Empirical Tests **T1** & **T2**: `StrokeClassifier.java:150` (`h > rowH * 1.25f`) + Stage 2 transitive loop (`StrokeClassifier.java:165-197`, `ink-checklist-modal.js:195-220`) misclassifies cursive `f`/`g`/`y` ascender-descender strokes as diagram seeds and then transitively eats adjacent words `< 3.0 × rowH` wide across the entire task line.
  - Empirical Tests **T3** & **T4**: Multi-stroke rectangles (2 L-strokes), horizontal wireframes/timelines (`h <= 1.2 × rowH`), and right-margin icons fail all 3 single-stroke diagram seed checks and become bogus task lines.
  - `android/test/run-tests.sh:14-27`: **zero unit tests compile or test `com.daylight.solos.contextual.ink.*`**.
- **Required Fix & Acceptance Criteria:**
  1. **Protect Text Rows Against Ascender False Positives & Region-Grow Contagion:**
     - Pre-identify **Horizontal Text Row Candidates** first: clusters of `>= 2` strokes sharing a ruled baseline band (`|centerY - rowY| <= 0.42 * rowH`, individual stroke height `< 1.65 * rowH`, left-to-right word spacing `< 1.1 * rowH`, or anchored by a left-gutter checkbox).
     - Raise bare single-stroke `isTallDiagramStroke` to **`h > 1.65 * rowH`** when a stroke sits inline with left/right word neighbors on a text row; keep `1.30 * rowH` only for spatially isolated/right-margin strokes or closed/orthogonal shapes.
     - **Bound Stage 2 Region-Growing:** Measure distance strictly to the **Stage-1 seed cluster bounds** (`<= 0.38 * rowH` or interior containment), max 2 hops, and **never** absorb strokes belonging to a checkbox-anchored or multi-word horizontal text row!
  2. **Detect Multi-Stroke Open Boxes, Horizontal Wireframes & Right-Margin Sketches:**
     - Add multi-stroke structural seed detection: (a) 2–4 strokes within `0.30 * rowH` whose combined `unionBounds` forms a box/enclosure (`area > (0.8 * rowH)^2`) where stroke endpoints meet near corners or perimeter ratio matches a frame; (b) wide non-checkbox strokes (`w > 2.2 * rowH` with straight-line linearity `pathLen / hypot(w, h) < 1.22`, e.g., timeline axes/dividers); (c) isolated right-margin clusters (`left > checkboxMarginX + 4.2 * rowH` separated from the nearest left text stroke on that row by `> 1.25 * rowH` horizontal gap).
  3. **Automated Geometry Unit Suite in `run-tests.sh`:** Add pure-JVM geometry tests covering **T1–T8** (using a pure-Java `RectF` test shim in `android/test/android/graphics/RectF.java`, just like `android/test/org/json/`) AND a Node test script validating `window.SolOSInkChecklist._internals` parity.

---

### P0-4 · Fix Android Main-Thread Network Exception / ANR in `OcrPipeline` & Migrate `TodoistApiClient` to Unified API v1 + Working Outbox Drain
- **Owners:** `@ink-checklist-dev` (`OcrPipeline.java`, `StylusChecklistOverlay.java`, `TodoistApiClient.java`), `@plumbing-engines` (`MainActivity.java`)
- **Evidence:**
  - `StylusChecklistOverlay.java:567-579`: calls `OcrPipeline.extractTasks()` and `SpatialDiagramMatcher.matchAndCrop()` (PNG compression + disk write) **on the Main UI Thread**. `GeminiVisionOcrProvider.recognize()` (`OcrPipeline.java:190-209`) performs blocking `HttpURLConnection` I/O on the UI thread, throwing `android.os.NetworkOnMainThreadException` on Android 13 (caught & silently ignored at `OcrPipeline.java:134`, permanently breaking Gemini Vision OCR!).
  - `TodoistApiClient.java:47-49`: uses sunsetted `https://api.todoist.com/rest/v2/tasks`, `/rest/v2/comments`, and `/sync/v9/uploads` (which now return HTTP `410 Gone`), ignores `task.completed` when creating tasks (`327-334`), never reads `conn.getErrorStream()`, doesn't sanitize quotes/`\r\n` in multipart `fileName` (`371-376`), writes `outbox_*.json` even on 100% online success (`254`), and has **zero code to read, retry, or drain `outbox_*.json`**!
- **Required Fix & Acceptance Criteria:**
  1. **100% Off-Main-Thread OCR & PNG Encoding (`OcrPipeline.extractTasksAsync`):**
     - Immediately render fast geometric segmentation (`StrokeClassifier` + `SpatialDiagramMatcher.findClosestTaskIndex` + local draft titles) in `<8 ms` on the UI thread so the 120 Hz LivePaper overlay responds instantaneously, while running `Bitmap` PNG compression, disk writes, and `GeminiVisionOcrProvider` on a background `ExecutorService` (with request-generation cancellation and a subtle monochrome `"Refining OCR…"` pill).
  2. **Upgrade `TodoistApiClient` to Unified Todoist API v1 (`https://api.todoist.com/api/v1/`):**
     - Update endpoints to `POST https://api.todoist.com/api/v1/tasks`, `POST https://api.todoist.com/api/v1/uploads`, and `POST https://api.todoist.com/api/v1/comments`.
     - Sanitize multipart `fileName` (`replaceAll("[^A-Za-z0-9._-]", "_")`), set `conn.setFixedLengthStreamingMode(...)`, include `X-Request-Id` idempotency keys persisted per task in the outbox (preventing duplicate task creation on `"Send Again"` or partial-batch retries!), include `file_size`, `image_width`, `image_height` in comment `attachment`, close completed tasks (`POST /api/v1/tasks/{id}/close`) when `task.completed == true`, and surface HTTP error stream bodies cleanly.
  3. **Real Drainable Offline Outbox Queue:**
     - Persist *only* unsynced/failed submissions into `filesDir/ink_captures/pending_outbox.json`, add `TodoistApiClient.drainPendingOutboxAsync(context, callback)` + `getPendingOutboxCount(context)`, automatically trigger drain when saving a token in `MainActivity.java:231` or opening `StylusChecklistOverlay`, and upgrade `launchTodoistShareFallback` (`TodoistApiClient.java:272-317`) to attach the actual cropped PNG files via `ACTION_SEND_MULTIPLE` / clip URI when present.

---

### P0-5 · Add Tap-to-Zoom Monochrome Diagram Lightbox in Live Todoist App & Ink Preview
- **Owners:** `@pwa-core` (`web/js/app-simulator.js`, `web/styles/base.css`, `web/js/store.js`), `@ink-checklist-dev` (`web/js/ink-checklist-modal.js`, `StylusChecklistOverlay.java`)
- **Evidence:**
  - `web/js/app-simulator.js:175-186` & `web/styles/base.css:1214-1235`: attached cropped diagram PNGs inside Todoist render at `max-width: 170px; max-height: 92px` with **zero click handler and no tap-to-zoom lightbox** (and `StylusChecklistOverlay.java:681-689` renders `56×40dp` thumbnails with no zoom view).
  - Also in `web/js/store.js:775`: `priority: Number(t.priority) || 1` erroneously defaults normal untagged tasks to **P1 Urgent** instead of **P4 Normal** (`Number(t.priority) || 4`), and `base.css:1221` hardcodes `background: #FFFFFF; border: 1px solid var(--dc-border-strong)` on `.sim-diagram-card`, causing white-on-white border clash in Sol:OS Dark polarity (`[data-dc1-theme="dark"]`).
- **Required Fix & Acceptance Criteria:**
  1. **120 Hz Tap-to-Zoom Diagram Lightbox (`app-simulator.js` + `ink-checklist-modal.js` + `StylusChecklistOverlay.java`):**
     - Tapping any `.sim-diagram-card` thumbnail in the live Todoist app (or `.ink-attachment-thumb` inside the Ink Checklist preview) opens a crisp Sol:OS monochrome Lightbox modal inside `#dc1-modal-mount` (and a zoomed preview dialog on Android) showing:
       - Full-resolution `2×` HiDPI cropped grayscale diagram PNG on Sol:OS dot-grid paper;
       - Parent Todoist task title, priority badge, and spatial provenance caption (`Matched via 18px proximity · 268×164 px PNG`);
       - `[Download PNG]` button and instant `<Esc>` / backdrop tap dismissal (`130 ms` `--ease-livepaper`, zero EPD flashes).
  2. **Todoist Landing Polish (`store.js` & `app-simulator.js`):**
     - Fix `store.js:775` fallback priority to `4`; sort newly injected open ink tasks above already-completed `[✓]` ink tasks; add a crisp monochrome `INK SLIP` pill badge on `.sim-task-row.is-from-ink`; and fix `.sim-diagram-card` border in `[data-dc1-theme="dark"]` (`border: 1.5px solid var(--os-200)` around the `#FFFFFF` paper thumbnail so it frames cleanly in both Day and Night polarity).

---

## P1 Directives — High-Impact Wave 2 Upgrades

### P1-1 · Upgrade Spatial Proximity Scoring for "Between-Two-Tasks" Indented Sketches & Right-Margin Vertical Alignment
- **Owners:** `@ink-checklist-dev` (`SpatialDiagramMatcher.java:108-137`, `web/js/ink-checklist-modal.js:404-427`)
- **Problem (Empirical Tests T5 & T6):**
  - When a sketch sits vertically *between* Task 1 (`y = 16..30`, gap `18px`) and Task 2 (`y = 110..124`, gap `10px`), the weak `0.92` multiplier attaches Task 1's indented sub-sketch to Task 2 below it.
  - When a right-margin sketch (`x = 240..350, y = 14..80`) aligns top-to-top with a short 2-word Task 1 (`right = 130`), `rectEdgeDistance` penalizes Task 1's trailing whitespace (`dx = 110px` vs. Task 2's `dx = 15px`) and pairs the sketch with Task 2.
- **Required Upgrade:**
  1. **Right-Margin Band Matching (`diagram.left >= task.right - rowH * 0.4`):** When a diagram lies in the right margin overlapping one or more task rows vertically, score primarily by **vertical alignment (`0.65 * |diagram.top - task.top| + 0.35 * |diagram.centerY - task.centerY|`)** and vertical overlap ratio — *discounting* `dxGap` by `0.20×` so short task titles aren't punished for having whitespace to their right!
  2. **Notebook Sub-Sketch Indentation Rule (Between Two Tasks):** When a diagram sits vertically between `Task[k]` above and `Task[k+1]` below (both within `1.2 * rowH` vertical gap) and is indented (`diagram.left >= Task[k].left`), strengthen parent-above affinity (`0.68×` vs `1.0×` for task-below) unless an explicit arrow/tether stroke points downward into `Task[k+1]`.

---

### P1-2 · Richer "Colored-in-Grayscale" Bounding Zones, Directional Tethers & Non-Clipping Canvas Layout
- **Owners:** `@ink-checklist-dev` (`web/js/ink-checklist-modal.js:588-660,1298-1308`, `web/styles/ink-checklist.css:187-235`, `StylusChecklistOverlay.java:466-493,1165-1200`)
- **Problem:**
  1. **Canvas Clipping When Preview Opens:** When `.ink-preview-panel` (`flex: 0 1 38%`) un-hides on laptop/mobile viewports, `.ink-canvas-wrap` shrinks to `~200–225px` height and `ResizeObserver` calls `resizeCanvas()`, **visually chopping off Row 5–6 (`y = 253px`, e.g., Sample 1's Task #3 `"SEND RACHEL RECAP"`)** with no scroll or scale-to-fit!
  2. **Visual Differentiation in 8-Bit Grayscale:** Task boxes and Diagram boxes are both unfilled outlines (`#1A1A1A` dashed vs. `#535353` solid), and Android (`StylusChecklistOverlay.java:1190-1198`) draws two dots on the connector line with **no directional arrowhead** pointing to the target task.
- **Required Upgrade:**
  1. **Never Clip Drawn Ink When Preview Drawer Expands:** Maintain a minimum virtual page height (`virtualHeight = Math.max(canvasCssHeight, maxStrokeBottom + 64, LINE_SPACING_CSS * 7)`) inside a vertically scrollable `.ink-canvas-scroll` container (or auto-fit camera scale when preview opens) so all 6–7 notebook rows remain 100% visible when reviewing matches!
  2. **Distinct Calibrated Sol:OS Grayscale Tonal Fills ("Colored-in-Grayscale"):**
     - **Task Row Boxes:** subtle `rgba(26, 26, 26, 0.035)` paper tint + solid `3px` `--os-900` left index bar + `TASK #N` pill.
     - **Diagram Crop Boxes:** calibrated Sol:OS brand-gray wash (`rgba(157, 157, 158, 0.13)` — `--os-brand-amber` @ 13% alpha) + crisp `L`-shaped architectural crop corner ticks (`--os-900`, `2.2px`) + dashed Bézier/orthogonal tether with a directional arrowhead on **both** Android and PWA + a tappable midpoint pill (`→ #1 · 18px`).

---

### P1-3 · Wacom EMR Palm Rejection, Pointer-ID Isolation & Barrel-Button Clutch in PWA + Android
- **Owners:** `@ink-checklist-dev` (`web/js/ink-checklist-modal.js:1207-1296`, `StylusChecklistOverlay.java:1016-1093`)
- **Problem:**
  - `ink-checklist-modal.js:1239-1295` has **zero palm rejection** and stores `activeStroke` in a single unguarded variable: on a real DC1 browser, resting a palm (`pointerType === 'touch'`) while writing with the Wacom pen (`pointerType === 'pen'`) draws stray palm lines and its `pointerup` sets `activeStroke = null`, slicing the active pen stroke in half!
  - `StylusChecklistOverlay.java:1030` checks `TOOL_TYPE_ERASER` (tail eraser) but misses `MotionEvent.BUTTON_STYLUS_PRIMARY` (Wacom side barrel button clutch-erase).
- **Required Upgrade:**
  - Track `activePointerId` on `pointerdown` and ignore all other `pointerId`s until `pointerup`/`pointercancel` of that exact ID.
  - Add a `Palm Reject: On` chip to the PWA toolbar (default `ON`): once `e.pointerType === 'pen'` is observed (or when `Palm Reject: On` is active on touch+pen hardware), reject `pointerType === 'touch'` contacts on the canvas and flash `"Palm Rejected"` in `.ink-emr-pill`.
  - Honor Wacom side barrel button (`(e.buttons & 2) !== 0` for `pointerType === 'pen'` in PWA; `(event.getButtonState() & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0` in Android) as momentary clutch-eraser!

---

### P1-4 · Harden Gemini Vision OCR Row Alignment & Unify `parseInlineMetadata` Across Android & PWA
- **Owners:** `@ink-checklist-dev` (`OcrPipeline.java:170-245,308-337`, `web/js/ink-checklist-modal.js:366-390`)
- **Problem:**
  - `OcrPipeline.java:170-177` sends the *entire* unmasked snapshot (including ruled background lines and flowchart text labels like `PLAN -> BUILD -> SHIP`) to Gemini Vision and zips the returned JSON array by positional index `i` (`line 228-230`), risking off-by-one task-to-diagram mismatches if Gemini reads a diagram label as a task.
  - Empirical Tests **T7** & **T8**: PWA `parseInlineMetadata` hardcodes `due = 'Today'` even when no due date was written, misses `saturday|sunday|sat|sun`, and both platforms match the *first* weekday word in a sentence (`"Read Friday report tomorrow"` → `due = "Friday"`).
- **Required Upgrade:**
  1. Render an **OCR-clean task-only bitmap** (white background, `taskLines` strokes only — diagram strokes masked out — with crisp `[#1]`, `[#2]` margin markers drawn at each `TaskLineCluster.bounds.centerY()`) and key Gemini's JSON objects by explicit `"lineIndex"` so spatial pairing never drifts!
  2. Unify `parseInlineMetadata` across Java & JS: include all 7 weekdays + `tonight|today|tomorrow|next week`, match the **last** (trailing) due-date token rather than mid-sentence nouns, and keep `due = ""` when none is written (letting Todoist / UI display `"Inbox"` or `"Today"` cleanly without fabricating a due date).

---

### P1-5 · Zero-Friction First Impression on `✦ Test #2: Todoist Ink Checklist` Hero Pill
- **Owners:** `@pwa-core` (`web/js/main.js:201-206`, `web/js/shim-runtime.js:58-79`), `@ink-checklist-dev` (`web/js/ink-checklist-modal.js:1425-1428,1521`)
- **Problem:**
  - Clicking `✦ Test #2: Todoist Ink Checklist` in the top workbench bar (`main.js:201`) opens an empty ruled pad with `Preview` hidden; a first-time reviewer must read 9.5px hint text to discover `Sample 1: Desk Lamp + Sprint`. Meanwhile `options.autoloadSample` already exists at `ink-checklist-modal.js:1521`!
- **Required Upgrade:**
  - When `Ink Checklist` opens with **0 strokes** (no restored `SlipRoll` draft), render an inviting, centered empty-state watermark overlay directly on the paper (`Write with stylus/mouse anywhere — or try a handwritten sample: [Load Sample 1: Desk Lamp + Sprint] [Load Sample 2: DC1 Spec]`) that disappears the instant the pen touches the glass — AND when invoked specifically via the `#hero-test-todoist-ink` quick-demo CTA (if no user draft exists), pass `autoloadSample: 1` so Anjan immediately sees the handwritten tasks, L-bracket + Sprint flowchart, grayscale bounding boxes, dashed proximity tethers, and cropped PNG previews ready to send or edit in 1 click!

---

## P2 Directives — Polish & Hardening

### P2-1 · Configurable `lineSpacingDp` & DC1 Multi-Density Scaling (`200 dpi` vs. `270 dpi`)
- **Owners:** `@ink-checklist-dev` (`StylusChecklistOverlay.java:937-943`, `web/js/ink-checklist-modal.js:11,1380`), `@pwa-core` (`spec/contextual-shortcuts.json:466`)
- **Detail:** `spec/contextual-shortcuts.json:466` defines `"lineSpacingDp": 38`, whereas `StylusChecklistOverlay.java:938` hardcodes `dp(44)` and `ink-checklist-modal.js:11` hardcodes `44`. Read `lineSpacingDp` from the active `ShimSpec` / `tile.shim.config` (defaulting to `42dp`, clamped `[32..56]`) so users can tune wide vs. college-ruled spacing in the Customizer, and verify layout comfort on both `200 dpi` (`density = 1.25`) consumer DC1s and `270 dpi` (`density = 1.6875`) dev DC1s.

### P2-2 · Clean Up Orphaned Cropped PNG Files & Bitmap Memory in `ink_captures/`
- **Owners:** `@ink-checklist-dev` (`SpatialDiagramMatcher.java:306-314`, `StylusChecklistOverlay.java:573-580`)
- **Detail:** Every tap on `Segment & Preview` or `Sample 1`/`Sample 2` writes brand-new `ink_diagram_<ts>_<idx>.png` files into `filesDir/ink_captures/` without pruning unsubmitted preview PNGs or recycling superseded `previewBitmap`s. Keep preview crops in memory (`byte[]` + `Bitmap`) during interactive staging/re-assignment, write to `filesDir/ink_captures/` only on final commit/SlipRoll save, and cap archived PNG storage to the last 50 captures.

---

## Wave 2 Owner Checklist Summary

| Priority | ID | Owner(s) | Core Deliverable |
|---|---|---|---|
| **P0** | **P0-1** | `@ink-checklist-dev` | 1-tap diagram→task re-assignment, 1-tap Task↔Diagram flip on canvas/cards, full inline metadata toggles, 2-beat visual staging before close |
| **P0** | **P0-2** | `@ink-checklist-dev`, `@plumbing-engines` | Stroke-level `SlipRoll` auto-save & instant draft restore across outside-tap, `<Esc>`, `Back`, app-switch, and accidental `Clear` |
| **P0** | **P0-3** | `@ink-checklist-dev` | Fix cursive-ascender region-grow contagion, add multi-stroke box/timeline/margin-sketch seeds, add JVM + Node `ink/` unit tests |
| **P0** | **P0-4** | `@ink-checklist-dev`, `@plumbing-engines` | Move Android `OcrPipeline` + PNG disk I/O off UI thread (fixes `NetworkOnMainThreadException`), migrate `TodoistApiClient` to `/api/v1/*` + drainable offline outbox |
| **P0** | **P0-5** | `@pwa-core`, `@ink-checklist-dev` | Tap-to-zoom 120 Hz monochrome Diagram Lightbox in live Todoist app & preview, fix `store.js` P4 priority default & Dark-mode thumbnail border |
| **P1** | **P1-1** | `@ink-checklist-dev` | Right-margin vertical-alignment scoring + notebook indented-below parent affinity in `SpatialDiagramMatcher` |
| **P1** | **P1-2** | `@ink-checklist-dev` | Scrollable/non-clipping canvas when preview drawer opens + distinct calibrated Sol:OS grayscale fills, crop ticks & Android tether arrowheads |
| **P1** | **P1-3** | `@ink-checklist-dev` | PWA Wacom EMR palm rejection, `activePointerId` stroke isolation, and Wacom side barrel-button clutch eraser (PWA + Android) |
| **P1** | **P1-4** | `@ink-checklist-dev` | Task-only masked OCR snapshot with `[#N]` row anchors for Gemini Vision + unified trailing-token `parseInlineMetadata` |
| **P1** | **P1-5** | `@pwa-core`, `@ink-checklist-dev` | Interactive empty-canvas sample invitation + `autoloadSample: 1` on `#hero-test-todoist-ink` demo pill |
| **P2** | **P2-1** | `@ink-checklist-dev`, `@pwa-core` | Wire `config.lineSpacingDp` dynamically across `200 dpi` / `270 dpi` DC1 units |
| **P2** | **P2-2** | `@ink-checklist-dev` | Defer `ink_diagram_*.png` disk writes until SlipRoll/Todoist commit & cap capture directory to 50 files |
