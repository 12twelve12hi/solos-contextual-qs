# 05 — Sol:OS Universal I/O Interaction, Spatial Direct-Manipulation & Iteration Language

> **Document Role:** Canonical UX, Spatial Gesture & Multimodal Iteration Specification (`Wave 3 · Universal App I/O`)  
> **Companion Memos & Schemas:** [`think-tank/memo-2-interaction-language.md`](./think-tank/memo-2-interaction-language.md) · [`spec/solshim-v2.schema.json`](../../spec/solshim-v2.schema.json) · [`docs/SOLOS_GROUND_TRUTH.md`](../SOLOS_GROUND_TRUTH.md)  
> **Hardware Target:** Daylight Computer DC1 (`vext_jagar`) — **60–120 Hz LivePaper Reflective/Transflective LCD**, `1184 × 1584` active logical viewport (`OVR`), 8-bit 256-level grayscale (`--os-0`..`--os-1000`), dual paper-white + pure-amber frontlight (`256..511`), 120 Hz Wacom EMR stylus with barrel button. **Zero E-Ink / EPD workarounds.**

---

## 1. Hardware, Optical & Latency Invariants

Every interaction across all four Universal I/O pillars MUST satisfy six non-negotiable DC1 LivePaper constraints:

1. **60–120 Hz Fluid Frame Budget (Zero EPD Assumptions):**
   - Never emit `ACTION_REFRESH_SCREEN`, waveform flashes, or artificial post-dismiss settle delays.
   - All sheet slides, Nib Whisper blooms, knob updates, and resize handles animate smoothly on `Choreographer` / `requestAnimationFrame` using `--ease-livepaper: cubic-bezier(0.22, 0.61, 0.36, 1)` (`130 ms` fast, `220 ms` base).
2. **Strict 8-Bit Monochrome Token Discipline:**
   - Every pixel rendered by the Universal I/O layer MUST draw exclusively from `--os-0` (`#FFFFFF`) through `--os-1000` (`#000000`) plus calibrated brand grays (`#CECECE`, `#9D9D9E`, `#6C6C6D`), automatically honoring `[data-dc1-theme="dark"]` night polarity.
   - Zero chromatic accents (no blue selection boxes, no green confirm buttons, no red delete badges, no amber-tinted RGB `#FFFBF0` fills). Differentiate pillars through **line weight, dash cadence, surface elevation (`--os-0` / `--os-50` / `--os-150`), and typography (`ABC Arizona Sans`, `ABC Arizona Flare`, `ABC ROM Mono`, `PP Editorial New`)**.
3. **Active Logical Viewport (`1184 × 1584` OVR) & Density Independence:**
   - All spatial ink coordinates normalize to `boundsPct: { x, y, w, h }` in `[0.0, 1.0]` percentages of the active logical window (`1184 × 1584` portrait / `1584 × 1184` landscape, respecting the firmware `8 px` bezel-ink inset), scaling cleanly across `200 dpi` (`density = 1.25`) and `270 dpi` (`density = 1.6875`) DC1 units.
4. **Latency Contract:**
   - Physical keyboard passthrough & `<Esc>` panic teardown: **`< 16 ms`** (sub-frame).
   - Freeze-dried daily tool toggles & Optometrist `Hold-to-Compare` (`v1 ↔ v2` / `Hold: Original`): **`< 16 ms`** (1 VSYNC frame, zero LLM in path).
   - Wacom clutched drafting ink: **`< 10 ms`** front-buffer preview (`120 Hz`).
   - Spatial snap & `✗` Subtractive Paper Mat placement: **`< 120 ms`** deterministic local commit.
   - Progressive View Transform / Voice-to-Action staging skeleton: **`< 150 ms`** skeleton mount, **`< 800 ms`** local semantic extraction, streaming tokens thereafter.

---

## 2. One Unified Human Grammar Across All 4 Pillars

### 2.1 User-Facing Vocabulary vs. Internal Schema Mapping

Users never choose an architectural class before expressing intent. Sol:OS infers the pillar from **spatial gesture + natural language + target topology**, then communicates behavior and blast radius through four calm prepositional archetypes:

| Internal Schema Pillar (`pillar`) | User-Facing Verb Phrase | Tile / Card Badge (`ABC ROM Mono` `10px`) | Monochrome Vector Glyph (`16–20dp`, `1.75dp` stroke) | Surface & Border Physics (Day Polarity; auto-inverts in Dark) | Touch & Blast-Radius Contract |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`input`** | **Speak / Write IN** | `INPUT` *(compact: `⇥ IN`)* | Inward nib/arrow into page (`⇥`) | **Recessed Action Well:** `--os-150` input track inside `--os-0` card, `1px solid var(--os-900)` crisp frame, `--radius-md` (`12px`). | Captures voice, Wacom ink, or bulk-lassoed targets; **stages exact target mutations** before firing (`action_macro` reversible). |
| **`view`** *(sub-kinds: `semantic_lens`, `paper_mat`, `optic_lamp`)* | **Reshape VIEW** | `VIEW` *(sub-badges: `MAT`, `OPTIC`)* | Quiet frame / loupe (`◫`) | **Flush Tracing Vellum / Paper Mat:** `--os-0` or `--os-50` surface, `1px solid var(--os-100-solid)` (`#DCD5C9`) hairline crease + top-right `8dp` dog-ear fold for `Hold: Original`. (`paper_mat`: opaque `--os-50`, optional `1px dashed var(--os-200)` edge.) | **100% Non-Destructive Read-Only.** `FLAG_NOT_TOUCHABLE` on passive mats/lamps; `<16 ms` `Hold: Original` reveals untouched app pixels. |
| **`applet`** | **Drop TOOL** | `APPLET` *(human verb: `⊞ TOOL`)* | Tactile keycap / vernier dial (`⊞`) | **Tactile Desk Instrument:** `--os-50` card, `1.5px solid var(--os-900)` border + crisp `2px` bottom printmaker relief (`box-shadow: 0 2px 0 var(--os-900)`, zero blur), `--radius-md` (`12px`), `[—]` collapse button. | **Bounded Interactive State Machine:** `FLAG_NOT_TOUCH_MODAL`, capped at `<= 35%` viewport area, `<= 20` state vars, zero silent background network/app writes. |
| **`pipe`** | **Send OUT** | `PIPE` *(human verb: `↗ OUT`)* | Outward margin dispatch arrow (`↗`) | **Perforated Courier Slip:** `--os-0` surface, `1.5px dashed var(--os-400)` (`#535353`) border + inverted `--os-900` destination tag (`→ ANKI`, `→ VAULT`). | **Cross-App / Memory Vault Flow:** Enforces taint-checked `Source ──▸ Sink` Visual Courier Staging + idempotency-backed `[Undo Pipe]`. |

### 2.2 Visual Restraint Rules for Pillar Badges
- **In Quick Settings Tiles (Permutations A–E):** Show at most a **single quiet `9–10px` `ABC ROM Mono` pill** (`letter-spacing: 0.06em`, `padding: 1px 5px`, `border: 1px solid var(--os-200)`, `color: var(--os-400)`, inverted to `border-color: rgba(255,255,255,0.35); color: var(--os-0)` when tile is active). Never stack multiple badges or colored tags on a tile.
- **In AI Preview & Live-Glass Vellum Bar:** Pair the pillar badge directly beside the **1-Line Capability & Data-Flow Nutrition Label** so intent and privacy read as one calm sentence:
  - `VIEW · Reads: Email Thread · Writes: None · Hold to peek original`
  - `APPLET · Bounded Card (32% × 16%) · Media Transport · Network: None`
  - `PIPE · Reads: Kindle Quote · Writes: Anki + Local Memory · Staged 2s`
  - `INPUT · Modifies: 4 Todoist Tasks (Due Date → Fri) · Reversible Undo`

---

## 3. Spatial Direct Manipulation ("Draw on Glass") Specification

### 3.1 Invocation State Machine & Zero-Hijack Clutch

```mermaid
stateDiagram-v2
    [*] --> AppPassThrough: Default (0px Sol:OS chrome, <16ms touch/key passthrough)
    AppPassThrough --> ClutchedDraftingPlane: Wacom Barrel Hold (BUTTON_STYLUS_PRIMARY)\nOR Tap "✎ Draw on Glass" / "✗ Mask" in Vellum Bar
    ClutchedDraftingPlane --> AppPassThrough: Esc key / Tap Cancel / Empty Barrel Release
    ClutchedDraftingPlane --> StrokeClassifyAndSnap: Pointer/Pen Up (stroke path >= 16dp)
    StrokeClassifyAndSnap --> ImmediatePaperMat: Mark == SCRIBBLE_OUT (✗)\n(<120ms zero-LLM --os-50 mat + Undo pill)
    StrokeClassifyAndSnap --> NibWhisperBar: Mark in {CIRCLE, RECT_FRAME, MULTI_LASSO, ARROW_OUT}
    NibWhisperBar --> PreviewOrStage: Voice endpoint / Tap Chip / Submit 3–8 word prompt
    PreviewOrStage --> LiveSculptSession: VIEW or APPLET (Live-Glass Knobs + Resize Handles + Hold-Compare)
    PreviewOrStage --> VisualCourierStaging: INPUT or PIPE (Before→After Diff / Source→Sink Slip)
    LiveSculptSession --> AppPassThrough: "Use Tonight" / "+ Pin to Slot" (locks spatialBounds)
    VisualCourierStaging --> AppPassThrough: Confirm / 2s Trusted Glide (spawns 10s [Undo] receipt)
```

#### Drafting Plane Visual Affordances (While Clutched or `✎ Draw on Glass` Active)
- **Retracted Shade:** Quick Settings immediately enters `peek` (`modal`) state, sliding clear so `>= 90%` of the active foreground app is directly visible and drawable.
- **Drafting Reticle:** A `1px dashed var(--os-400)` inset border (`8px` inside the `1184 × 1584` screen frame) + precision crosshair cursor (`cursor: crosshair`) + top-center status pill (`--os-900` fill, `--os-0` `ABC ROM Mono` `11px` ink):
  - General mode: `DRAW ON GLASS · Drag box, circle, arrow ↗, or ✗ to mask · Esc cancel`
  - Mask quick-mode: `DRAW ✗ TO MASK · Drag over any noisy region to cover with Paper Mat · Esc cancel`
- **Live Ink Trail (`60–120 Hz`):** Drawn strokes render at `2px solid var(--os-900)` with a live bounding guide (`1px dashed var(--os-400)`, `rgba(26, 26, 26, 0.05)` translucent wash—strictly monochrome).

### 3.2 Deterministic 5-Mark Geometric × Semantic Classifier

Given a completed pointer/stylus gesture $S = \{(x_i, y_i, t_i)\}_{i=1}^k$ normalized to `[0..100%]` of the active app viewport and the Display-0 semantic region map $\mathcal{R} = \{r_1, \dots, r_m\}$ (from Android `AccessibilityNodeInfo` bounds or PWA semantic app regions):

| Mark ID | Geometric Signature | Semantic Topology Match | Default Pillar Bias & Resolved Binding |
| :--- | :--- | :--- | :--- |
| **`1. SCRIBBLE_OUT` (`✗` / `∿`)** | **(a)** Two strokes within `450 ms` intersecting inside central `60%` of joint bbox; **OR (b)** single stroke with $\ge 3$ acute reversals ($\Delta\theta > 135^\circ$) and path-length/diagonal $L/D > 2.4$; **OR (c)** explicit `✗ Mask` sub-mode drag (`w, h >= 4%`). | Snaps to tightest semantic distraction node $r^* \in \mathcal{R}$ with $\text{IoU}(\text{bbox}(S), r^*) \ge 0.45$ (e.g., `zoom.self_view_pip`, `email.right_sidebar`, `anki.streak_banner`); else uses exact drawn `boundsPct`. | **`view` (`paper_mat`) — Zero-Prompt Instant Commit (`<120 ms`):** Mounts opaque `--os-50` Paper Mat over resolved bounds, locks `spatialBounds`, and shows quiet floating pill: `Paper Mat placed · [Resize] [Undo]`. |
| **`2. ARROW_OUT` (`↗` / `→`)** | Open vector ($\|P_k - P_1\| > 0.55 L$) where tail $P_1$ starts inside content ($x,y \in [8\%, 92\%]$) and head $P_k$ either **(a)** enters the **`48 dp` Bezel-Exit Zone** (`x <= 4%`, `x >= 96%`, `y <= 4%`, or `y >= 96%`) **OR (b)** has a 2-stroke chevron arrowhead within `450 ms`. | Resolves **Source Node** $r_{\text{src}}$ containing $P_1$ (selected highlight, quote block, email message, or call transcript card). | **`pipe` (`OUT`) — Bezel Courier Tab:** Highlights $r_{\text{src}}$ with `1.5px dashed var(--os-400)` and docks a Courier Pill at $P_k$: `↗ Send [Quote · 38w] to: [Anki] [Todoist] [Memory Vault] [🎙]`. |
| **`3. MULTI_LASSO` (`⬭` over $N \ge 2$ peers)** | Closed loop ($\|P_k - P_1\| \le 0.28 D$, hull/bbox ratio $\in [0.50, 0.82)$) enclosing centerpoints of **$N \ge 2$ sibling `CollectionItem` nodes** ($r_{j_1}, \dots, r_{j_N}$ sharing parent list/grid role). | Collects discrete sibling IDs `targetNodeIds[]` (e.g., 4 overdue Todoist tasks, 5 newsletter rows, 3 Calendar events). | **`input` (`IN`) — Multi-Row Selection Receipt:** Outlines all $N$ rows (`1.5px solid var(--os-900)` + corner count badge `4 selected`) and opens Nib Whisper Bar pre-seeded with bulk input chips (`Push to Friday`, `Archive 4`). |
| **`4. REGION_CIRCLE` (`◯` over 1 container)** | Closed loop ($\|P_k - P_1\| \le 0.28 D$) enclosing **1 primary prose/container node** (or overlapping text paragraphs without discrete sibling list items). | Resolves container $r_{\text{focus}}$ (e.g., Gmail thread body, Kindle page passage, ChatGPT response) + `boundsPct`. | **`view` (`semantic_lens`) — Deictic Focus Lens:** Frames $r_{\text{focus}}$ and opens Nib Whisper Bar pre-seeded with View Transform chips (`3-bullet decision card`, `Concept map`), while allowing `OUT` or `TOOL` via voice/text. |
| **`5. RECT_FRAME` (`▭` footprint)** | Single drag-rectangle (in pointer box-draw mode) **OR** closed quadrilateral stroke with $\text{Area}_{\text{hull}} / \text{Area}_{\text{bbox}} \ge 0.82$ ($w \ge 12\%, h \ge 8\%$). | Resolves named anchor region (`Placed over Spotify · Lower Deck (78% × 16%)` or `Zoom · Top-Right (34% × 24%)`) and writes exact `boundsPct: { x, y, w, h }`. | **`applet` (`TOOL`) or Placed `view`:** Locks `spatialBounds` (`🔒`) immediately! If an active preview/tool is currently being tuned, **instantly teleports & resizes it into `boundsPct`**; if crafting fresh, opens Nib Whisper Bar for bounded card synthesis. |

#### Honest Opaque-Surface & `FLAG_SECURE` Fallback Rules
- **Opaque Canvas / Flutter / WebView (Non-Secure):** When $\mathcal{R}$ exposes no fine-grained child nodes inside `boundsPct`, spatial placement (`RECT_FRAME` for `MicroApplets`, `SCRIBBLE_OUT` for `Paper Mats`, placed `View Cards`) continues to work **100% deterministically** using normalized screen percentages. Content-reading gestures (`REGION_CIRCLE`, `ARROW_OUT`) invoke scoped local OCR on the cropped `boundsPct` bitmap (`<800 ms`) or clipboard selection bridge.
- **`FLAG_SECURE` / Banking / Password / DRM Lockout:** `StrokeClassifyAndSnap` **hard-disables** pixel capture, semantic text read, and `OUT` pipes at the OS boundary—displaying a calm monochrome notice (`Protected window · Screen reading & pipes disabled; optical Lamp & opaque Paper Mat only`).

### 3.3 Concrete Walkthroughs of the 5 Canonical Spatial Flows

1. **Circle an Email Thread $\rightarrow$ *"Turn this into a 3-bullet decision card"* (`VIEW`):**
   - User clutches Wacom barrel (or taps `✎ Draw on Glass`) over Gmail and circles a sprawling 14-reply budget thread (`boundsPct: { x: 18, y: 16, w: 76, h: 58 }`).
   - Classifier detects `REGION_CIRCLE` over `email.thread_body` (`14 messages`). Nib Whisper Pill blooms `12 dp` below: `◯ Email Thread (14 msgs) · [3-bullet decision card] [Extract asks → Todoist] [🎙]`.
   - User taps `[3-bullet decision card]` (or speaks it while circling). Within `<150 ms`, a `--os-0` Vellum Lens Card mounts cleanly inside `{ x: 18, y: 16, w: 76, h: 32 }` with `VIEW` badge, 3 crisp decision bullets, semantic knobs (`Density: [3 Bullets 🔒]`, `Focus: [Decisions]`), and a top-right dog-ear **`Hold: Original`** (`<16 ms` lift to inspect raw emails).

2. **Drag a Box on Spotify $\rightarrow$ *"Put an A–B practice looper right here"* (`APPLET`):**
   - Practicing a guitar solo on Spotify, user drags an empty `78% × 16%` box right between the album art and the bottom playback scrub bar (`boundsPct: { x: 11, y: 66, w: 78, h: 16 }`).
   - Classifier resolves `RECT_FRAME` (`Placed over Spotify · Lower Deck (78% × 16%)`, `🔒 spatialBounds`).
   - User speaks/taps *"A–B practice looper"*. Sol:OS mounts a bounded `MicroApplet` (`1.5px solid --os-900` + `2px` hard bottom relief) strictly inside `{ 11%, 66%, 78%, 16% }` with tactile monochrome buttons (`[Set A 01:12]`, `[Set B 01:28]`, `[⟲ Loop ON]`, `[-2s Lead]`) wired to `MediaSession` seek transport + vernier knobs (`Pre-Roll: 2.0s`, `Nudge: 1.0s`).

3. **Draw an Arrow from a Kindle Quote to the Right Edge $\rightarrow$ *"Send highlights like this to Anki"* (`PIPE`):**
   - Reading on Kindle, user draws an arrow starting on a highlighted paragraph (`P_start = (42%, 44%)`) straight off the right bezel (`P_end = (98%, 44%)`).
   - Classifier triggers `ARROW_OUT` (`Bezel-Exit`). A perforated Courier Tab docks at `(96%, 44%)`: `↗ Kindle Quote (38w) → [Anki Cloze] [Memory Vault] [🎙]`.
   - User says *"Send highlights like this to Anki"*. The **Visual Courier Staging Slip** opens in-place showing `Source: Kindle ("The impediment to action advances action...") ──▸ Sink: Anki Deck 'Stoicism' [Cloze: {{c1::impediment to action}}]`, with knobs (`Format: [Cloze]`, `Context: [+Book & Author]`) and `[Send & Save Pipe]`.

4. **Lasso 4 Overdue Todoist Tasks $\rightarrow$ *"Push these to Friday"* (`INPUT`):**
   - In Todoist, user lassoes 4 overdue rows (`Tue` / `Wed`). Classifier matches $N = 4$ sibling `todoist.task_row` items (`MULTI_LASSO`) and frames all 4 rows (`4 overdue tasks selected`).
   - User says *"Push these to Friday"*. Visual Staging renders inline `Tue → Fri` diff pills beside each of the 4 tasks with per-row `[×]` exclude buttons, `Target: [Fri]` knob, and `[Apply 4 Tasks]` (followed by a 10-second `[Undo]` macro rollback pill).

5. **Scribble `✗` Over Zoom Self-View $\rightarrow$ *"Hide this"* (`VIEW / paper_mat`):**
   - Mid-call with Coach Rachel, user's own bottom-right PiP mirror is distracting. User holds barrel button (or taps `✗ Mask`) and scribbles `✗` over the bottom-right corner.
   - Classifier recognizes `SCRIBBLE_OUT` intersecting `zoom.self_view_pip` (`IoU = 0.71`), snaps to `{ x: 74, y: 66, w: 22, h: 18 }`, and mounts an opaque `--os-50` touch-transparent Paper Mat (`Self-View Covered`) in **`<120 ms`**—zero typing, zero modal, zero LLM delay.

### 3.4 Generalized Spatial Interactions Across Unseen App Archetypes (MS Word Track Changes & PDF Textbooks)

The 5-Mark Deictic Grammar is **package-independent**—operating identically across any app matched via `spec/app-archetypes.json` (`word_doc_editor`, `pdf_textbook_reader`, `code_issue_tracker`, `web_longform_browser`, etc.):

1. **Lawyers & Editors in Microsoft Word / Docs (`word_doc_editor` — Monochrome Track Changes & Clause Pipes):**
   - *Problem on 8-Bit Grayscale:* Word's red (`#C00000`) vs. blue (`#0070C0`) multi-author Track Changes collapse to nearly identical dark grays (`L ≈ 41` vs. `L ≈ 67`) on monochrome glass, and Office canvases often strip `ForegroundColorSpan` from A11y nodes.
   - *Spatial Gesture (`◯` Circle Clause):* Lawyer circles Clause 4.2 in `com.microsoft.office.word`. On-demand cropped buffer readback inspects the **pre-monochrome `RGBA_8888` surface** (`<40 ms` HSV chroma clustering) and mounts a crisp monochrome **Redline Diff Lens (`VIEW`)** encoding Counsel vs. Counterparty edits via typographic double-underlines (`[+ Added]`), crisp center strikethroughs (`[- Struck]`), and left-margin author pills—paired with **`[🎙 Dictate Margin Comment]` (`INPUT`)** and **`[↗ Pipe Obligations → Calendar + Todoist]` (`PIPE`)**.
2. **Students & Researchers in Any PDF Textbook / Paper Reader (`pdf_textbook_reader` — Xodo, ReadEra, Adobe, VitalSource, arXiv):**
   - *Problem on Opaque PDF Canvases:* PDF engines (PDFium/MuPDF) render flat bitmaps with zero per-equation or per-figure A11y nodes, while outer window chrome still exposes a native page indicator (`"142 / 890"`).
   - *Spatial Gesture (`◯` Circle Equation/Diagram or `↗` Bezel-Exit Arrow):* Student circles a thermodynamics diagram or organic chemistry mechanism on page 142 and flicks `↗` to the right bezel. `StrokeClassifyAndSnap` executes **Dual Region-Crop + Chrome Page-Anchor** (`<35 ms` crisp 8-bit grayscale PNG crop + toolbar `"p. 142"` anchor + local OCR) and opens the **Visual Courier Slip** with **1-tap Image-Occlusion box tapping** directly inside the cropped diagram preview before piping to **AnkiDroid** (`com.ichi2.anki.flashcards`) or a **Page-Synced Margin Study Slip** keyed to `(docTitle, p. 142)`.

---

## 4. Cross-Pillar Iteration Specification ("When V1 Is Wrong")

Every synthesized or active Universal I/O artifact shares a single docked **Live-Glass Vellum Sculpt Bar** (`height <= 172 px` at bottom bezel, `0%` app center occlusion, movable to top edge if target sits at bottom `y > 72%`) exposing four unified iteration mechanisms:

### 4.1 Semantic, Behavioral & Spatial Locked Knobs (`liveControls[]` + `lockedParams[]`)

1. **Four Standardized Monochrome Control Primitives (`>= 44 px` touch height):**
   - `slider`: Continuous Braun-style horizontal vernier (`Ring Width: 44dp`, `Pre-Roll: 2.0s`, `Opacity: 94%`).
   - `segmented`: 2–3 discrete semantic stops (`Density: [1-Line | 3 Bullets | Brief]`, `Format: [Cloze | Q&A | Quote]`, `Target: [Thu | Fri | Mon]`).
   - `stepper`: Crisp `- / +` integer quantum (`Max Items: 3`, `Loop Count: 5`).
   - `toggle`: Binary constraint (`Keep P1 Today: ON`, `Paper-White Boost: ON`).
2. **Automatic Human-Touch Lock Invariant (`🔒`):**
   - Touching any `liveControl` OR dragging/drawing `spatialBounds` (`8 dp` monochrome corner handles on glass) immediately appends its canonical JSON path (e.g., `"viewConfig.maxBullets"`, `"appletConfig.preRollSec"`, `"spatialBounds"`) to `metadata.lockedParams[]` and illuminates a crisp `🔒` pill next to the control.
   - **Refinement Preservation Guarantee:** On every subsequent multi-turn prompt (`refineShim(draft, deltaPrompt, lockedParams)`), the synthesizer MUST treat `lockedParams[]` as **immutable equality constraints**—never moving a user-drawn box or resetting a user-selected `Cloze` format—unless the user taps `🔒` to unlock or explicitly names that parameter in `deltaPrompt`.

### 4.2 `<16 ms` Optometrist Hold-to-Compare & Anti-Hallucination Peek

Every multi-turn refinement maintains an in-memory bounded revision ring (`revisions[v1, v2, v3]`, max 5 snapshots) so `pointerdown` / `keydown` on Compare swaps in **1 VSYNC frame (`<16 ms`, zero network/LLM call)**:

| Pillar | Button 1: `Hold: Compare v1` (`v_{n-1} ↔ v_n`) | Button 2: `Hold: Peek Original` (Raw Glass Ground Truth) |
| :--- | :--- | :--- |
| **`VIEW`** | Swaps instantaneously between `v1` and `v2` distilled cards / masks + shows 1-line mono diff receipt (`v2: +deadlines · kept 3 bullets 🔒`). | Sets overlay plane `opacity: 0` in `<16 ms` while held so the user verifies raw underlying Gmail/Kindle text against AI hallucinations! |
| **`APPLET`** | Hot-swaps `v1` and `v2` declarative UI + reducer schemas **while preserving matching `state.*` keys** (`pointA`, `pointB`, `checkedIds`) in RAM. | Fades applet card to `8%` wireframe ghost outline so underlying app controls underneath the card footprint can be inspected. |
| **`INPUT`** | Flips `<16 ms` between `v1` and `v2` staged mutation diffs (`4 tasks → Fri` vs. `3 tasks → Fri, P1 kept`). | Temporarily hides inline diff badges to show current unmodified list state. |
| **`PIPE`** | Flips `<16 ms` between `v1` and `v2` rendered sink payloads (e.g., `Raw Quote` vs. `Cloze Deletion` Anki card). | Highlights exact source character span inside the underlying app. |

### 4.3 Visual Staging & Reversible Commit Protocol (`INPUT` & `PIPE`)

External or cross-app state mutations NEVER execute silently on synthesis:

1. **Runs 1–3 (Explicit Staging Mode):**
   - Renders the **Visual Courier / Mutation Staging Slip** (`--os-0` background, `1.5px dashed --os-400` for `PIPE` or `1.5px solid --os-900` for `INPUT`):
     - **Header:** Pillar badge + Data-Flow Nutrition Label (`PIPE · Kindle → Anki + Local Memory · Network: None`).
     - **Body:** Editable payload rows / fields + dashed spatial tether line (`1.5px dashed --os-400`) connecting source selection to sink preview + 1-tap row/sink exclusion (`[×]`).
     - **Footer:** `[Cancel]` · `[✎ Teach / Refine]` · **`[Confirm & Send]`** (`--os-900` inverted primary button).
2. **Trusted Mode (`trustedPipe: true` after explicit user opt-in):**
   - Triggering the gesture mounts a compact **2.0-Second Bezel Glide Toast** with a smooth 60–120 Hz linear hairline progress bar (`--os-900` fill, `2000 ms linear`, zero pulsing): `Sending Cloze to Anki... [Pause / Edit] [Cancel]`. Touching `[Pause / Edit]` freezes the timer and expands full Visual Staging.
3. **Post-Commit `[Undo]` Contract (`10 Seconds` + Audit Log):**
   - Every committed `INPUT` macro or `PIPE` dispatch records an `UndoReceipt { transactionId, inverseOps[], sinkRecordIds[], expiresAt }` and shows a quiet 10-second pill (`Sent to Anki · [Undo Pipe]`). Tapping `[Undo Pipe]` executes the inverse delete/restore transaction and confirms `Reverted cleanly`.

### 4.4 1-Tap Example-Based Teaching (`EditDelta` $\rightarrow$ `teachingRules[]`)

Whenever a user manually edits a staged item or adjusts a spatial anchor inside Vellum Studio, the local `ExampleRuleExtractor` inspects the structural `EditDelta` and offers **at most one quiet, non-modal footer whisper**:

```
┌─────────────────────────────────────────────────────────────────────────┐
│  Excluded P1 task "File Q4 taxes" from Friday defer                     │
│  Rule whisper:  [ Just this time ]   [ + Always keep P1 tasks on Today ]│
└─────────────────────────────────────────────────────────────────────────┘
```

- **Zero Modal Interruption:** Ignoring the whisper and tapping `[Confirm & Send]` treats the edit as `"Just this time"` with zero extra clicks.
- **Inspectable Rule Chips:** Tapping `[+ Always ...]` appends a structured declarative rule `{ id, naturalSummary, triggerPredicate, patchAction, enabled: true }` to `teachingRules[]`, rendered as a removable monochrome chip (`Rule: Keep P1 on Today [×]`) inside the tool's `Tune` drawer—never hidden inside an opaque system prompt!
- **De-Personalized Export Safety:** Exporting a tool as a shared Recipe Card strips personal entity rules (`"Rachel"`, book titles, folder names) unless explicitly generalized into template variables.

---

## 5. Calm Ergonomics, Keyboard Parity & Accessibility Contract

### 5.1 Anti-Clutter & Viewport Budgets
- **Resting Chrome Budget = `0 px`:** No floating action buttons, persistent side handles, or badge counters over third-party apps when Quick Settings and Vellum Studio are closed.
- **`MicroApplet` Footprint Ceiling:** Any single `applet` card MUST fit within `maxAreaPct <= 35%` of `1184 × 1584` (`maxWidthPct <= 88%`, `maxHeightPct <= 48%`) and MUST render a `28 × 28 dp` (`44 dp` hit slop) `[—]` minimize control that tucks the applet into a quiet `18 dp` bezel margin tab while preserving its live state.
- **Max Concurrent Active Surfaces:** At most **3** concurrent visual overlays per app (e.g., 1 Optical Lamp + 1 Paper Mat + 1 MicroApplet or View Card); activating a conflicting surface in the same `spatialBounds` slot cleanly crossfades or stacks via explicit user choice.

### 5.2 Physical Keyboard & Accessibility Parity (`<16 ms`)
- `<Esc>`: Universal Panic / Step-Back (`DraftingPlane → Cancel Stroke` $\rightarrow$ `StagingSlip → Cancel Write` $\rightarrow$ `Shade/Modal → Close` $\rightarrow$ `Second <Esc> within 600ms → Suspend all active app overlays & restore frontlight lease in <16ms`).
- `Space`: Toggle Quick Settings shade (when not focused inside a text input).
- `1`–`5`: Switch UX Permutations A–E instantaneously in simulator workbench.
- `D` (inside Vellum Tune/Craft bar, outside text input) or `Ctrl/⌘ + Shift + D`: Toggle `✎ Draw on Glass` spatial placement mode; arrow keys nudge selected `spatialBounds` by `2%` (`Shift + Arrows` resizes by `2%`) for full non-pointer keyboard accessibility!
- `Hold Alt` (or `Hold` on `[Hold: Compare v1]` / `[Hold: Original]` button): Instant `<16 ms` VSYNC preview swap while held; releases cleanly on `keyup` / `pointerup` / `pointercancel`.
- **WCAG Contrast Floor on 8-Bit LivePaper:** Primary copy `--os-900` on `--os-0`/`--os-50` (`>= 16.0:1` AAA); secondary labels & mono pillar badges `--os-400` on `--os-0`/`--os-50` (`>= 7.1:1` AAA); drafting dashed reticles `--os-400` (`>= 7.1:1`), never faint `--os-200` for actionable affordances.

---

## 6. `.solshim/2.0` Spatial & Iteration Schema Binding Contract

To keep Web (`web/js/customize-modal.js`, `web/js/io/*`, `web/js/shim-runtime.js`) and Android (`spec/solshim-v2.schema.json`, `SolShimVerifier.java`, `ContextualSlotProvider.java`) 100% isomorphic, spatial placement and cross-pillar iteration bind to the following canonical fields:

```json
{
  "schemaVersion": "solshim/2.0",
  "pillar": "applet",
  "metadata": {
    "id": "spotify.applet.ab_practice_looper",
    "name": "A–B Practice Section Looper",
    "shortLabel": "A–B Looper",
    "pillarBadge": "APPLET",
    "lockedParams": ["spatialBounds", "applet.config.preRollSec"]
  },
  "spatialBinding": {
    "gestureKind": "rect_frame",
    "boundsPct": { "x": 11.0, "y": 66.0, "w": 78.0, "h": 16.0 },
    "semanticAnchor": {
      "regionId": "spotify.lower_deck",
      "humanLabel": "Placed over Spotify · Lower Deck (78% × 16%)",
      "fallbackPolicy": "keep_bounds_pct"
    },
    "collapsibleToMargin": true
  },
  "liveControls": [
    {
      "paramPath": "applet.config.preRollSec",
      "label": "Lead-In",
      "controlType": "slider",
      "min": 0,
      "max": 5,
      "step": 0.5,
      "unit": "s"
    },
    {
      "paramPath": "applet.config.nudgeStepSec",
      "label": "Nudge Step",
      "controlType": "segmented",
      "options": ["0.5s", "1s", "5s"]
    }
  ],
  "stagingPolicy": {
    "mode": "none_local_sandbox",
    "requireStagingOnExternalBridge": true,
    "undoWindowSec": 10
  },
  "teachingRules": [
    {
      "id": "rule.dock_above_lyrics",
      "naturalSummary": "Nudge above Lyrics drawer when expanded",
      "triggerPredicate": "anchor_visible('spotify.lyrics_drawer')",
      "patchAction": { "op": "offset_y_pct", "value": -14.0 },
      "enabled": true
    }
  ]
}
```
