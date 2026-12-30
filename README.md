# Sol:OS Contextual Quick Settings — Daylight DC1

> **Personal software over glass for the Daylight Computer DC1 (`vext_jagar`).**  
> Built natively for DC1's **60–120 Hz LivePaper Reflective LCD** (`1184 × 1584` active logical viewport, 8-bit 256-level grayscale `--os-0`..`--os-1000`, pure amber frontlight `256..511`, Wacom EMR stylus — **zero E-Ink / EPD workarounds**).  
> **Final Carbon Intent & Soul Audit:** **`9.5 / 10 — APPROVED FOR PUBLISH`** ([read audit](docs/reviews/FINAL_CARBON_INTENT_AUDIT.md)) · **Tests:** `206 / 206` Android smoke tests · `33 / 33` Playwright E2E checks · **APK:** [`dist/solos-contextual-qs.apk`](dist/solos-contextual-qs.apk) (`189 KB`)

---

## Try It in 60 Seconds (3 Entrypoints)

### 1. Try the Live Interactive DC1 PWA (All 5 UX Permutations)
👉 **Launch Live Prototype:** **[https://12twelve12hi.github.io/solos-contextual-qs/](https://12twelve12hi.github.io/solos-contextual-qs/)**

- **Jump straight into any UX permutation:**  
  [**Perm A** (Carousel)](https://12twelve12hi.github.io/solos-contextual-qs/?perm=a) · [**Perm B** (Zero-Swipe Switchboard)](https://12twelve12hi.github.io/solos-contextual-qs/?perm=b) · [**Perm C** (Live Micro-Widgets)](https://12twelve12hi.github.io/solos-contextual-qs/?perm=c) · [**Perm D** (Thumb-Arc Spine)](https://12twelve12hi.github.io/solos-contextual-qs/?perm=d) · [**Perm E** (Inline AI Forge)](https://12twelve12hi.github.io/solos-contextual-qs/?perm=e)
- **One-Click Hero Tests in the top workbench bar:**
  - **`✦ Test #1: Zoom Light Ring`** — Watch a `14 lux` dark evening call ramp smoothly into a pure `#FFFFFF` Arch Light Ring (`86 lux`) with Bottom Control Safe-Zone Cutout.
  - **`✦ Test #2: Todoist Ink`** — Open the ruled Wacom EMR notebook, segment handwritten tasks + sketches with spatial proximity tethers, and convert to digital Todoist tasks with cropped grayscale PNG diagram attachments.
  - **`✦ Test #3: AI Forge`** — Multi-turn `v1 → v2` refinement with auto-locked tactile knobs (`🔒`), `<16 ms` `Hold: Compare v1`, and Live-Glass Vellum Peek.
- **Instant `<16 ms` Keyboard Shortcuts:** `1–5` switch UX permutations · `Space` toggles the Quick Settings shade · `←` / `→` swipes contextual pages · `Esc` dismisses lightbox / modal / shade.

### 2. Sideload on Your Daylight DC1 Right Now (2 Commands)
Install [`dist/solos-contextual-qs.apk`](dist/solos-contextual-qs.apk) (`189 KB`) and grant scoped overlay + Display-0 foreground permissions on your connected DC1 (`JMBR00380` / `JMBR00405`):

```bash
adb -s <JMBR00380|JMBR00405> install -r dist/solos-contextual-qs.apk
./android/grant-access.sh <JMBR00380|JMBR00405>
```

- **Companion Console (`MainActivity`) Optional Keys:** Paste your **Todoist API token** and/or **Gemini Vision OCR key** inside `MainActivity` to convert live freehand Wacom handwriting straight into real tasks + uploaded grayscale PNG diagram comments in your Todoist account. *(Zero keys needed to test: built-in sample presets, local heuristic OCR, offline outbox, and Android `ACTION_SEND_MULTIPLE` Share fallback work completely offline!)*
- **Tier-A Sideload (Today) vs. Tier-B `/system_ext` (AOSP):** On any sideloaded DC1 today (Tier A), the pure `#FFFFFF` 4-edge Arch Light Ring, `100%` per-window luminance boost, `FLAG_NOT_TOUCHABLE` touch passthrough, and Todoist Ink Checklist work immediately out of the box. Shifting DC1's privileged `screen_brightness_amber_rate` (`256..511`) paper-white frontlight register unlocks automatically when built into `/system_ext/priv-app` via [`docs/AOSP_BUILD_SERVER_PROMPT.md`](docs/AOSP_BUILD_SERVER_PROMPT.md) (Tier B).

### 3. Go Deeper (Architecture, AOSP Handoff, AI Runtime & Product Thesis)
| Document | Purpose |
|---|---|
| **[`docs/AOSP_BUILD_SERVER_PROMPT.md`](docs/AOSP_BUILD_SERVER_PROMPT.md)** | Copy-paste handoff prompt for an Antigravity agent connected to Sol:OS AOSP build servers (`QSAnimator`, `Keyguard`, `<16 ms` `TaskStackListener`, `system_ext` Treble `sepolicy`, 11-step ADB test script) |
| **[`docs/DAYLIGHT_AI_WIDGET_RUNTIME.md`](docs/DAYLIGHT_AI_WIDGET_RUNTIME.md)** & **[`spec/solshim-v1.schema.json`](spec/solshim-v1.schema.json)** | How Daylight AI synthesizes, verifies (`<5 ms`), and refines `.solshim/1.0` overlays over unmodified 3rd-party apps (7 OS primitives, 4-channel iteration loop, 5 worked JSON recipes) |
| **[`docs/product-thinking/TEAM_PRODUCT_THESIS.md`](docs/product-thinking/TEAM_PRODUCT_THESIS.md)** | 4-person (2 Neon + 2 Carbon) UX Product Thinking Group thesis (*Living Vellum*) + **Top 7 Strategic Questions for Anjan** |
| **[`docs/reviews/FINAL_CARBON_INTENT_AUDIT.md`](docs/reviews/FINAL_CARBON_INTENT_AUDIT.md)** | **9.5 / 10** Final Carbon Intent & Soul Audit + all 5 Carbon Advisor reviews in [`docs/reviews/`](docs/reviews/) |

---

## Full Walkthrough Video

<p align="center">
  <a href="https://raw.githubusercontent.com/12twelve12hi/solos-contextual-qs/main/docs/media/solos-contextual-qs-walkthrough.mp4">
    <img src="docs/media/demo-zoom-light-ring.gif" alt="Sol:OS Contextual Quick Settings Walkthrough Preview" width="420" />
  </a>
</p>

- **Download / Watch Full Walkthrough MP4 (`2.2 MB`):** [**`docs/media/solos-contextual-qs-walkthrough.mp4`**](docs/media/solos-contextual-qs-walkthrough.mp4) · [**Direct Raw Video Stream**](https://raw.githubusercontent.com/12twelve12hi/solos-contextual-qs/main/docs/media/solos-contextual-qs-walkthrough.mp4)

---

## Hero Test #1 — Zoom Night Light Ring (for Coach Rachel)

Sitting in a `14 lux` room at 9 PM, DC1's gentle reflective screen keeps your eyes calm—but leaves your face shadowed on Zoom. Pull down Sol:OS Quick Settings, swipe Left-6 (or tap directly in Perm B), and flip **Light Ring** ON:

<p align="center">
  <img src="docs/media/demo-zoom-light-ring.gif" alt="Hero Test #1: Zoom Night Light Ring Animated Demo" width="420" />
</p>

| 1. Before (`14 lux · Dim`) | 2. Split Left-6 Quick Settings Swipe | 3. After (`86 lux · Arch Light Ring Active`) |
| :---: | :---: | :---: |
| ![Zoom Before Dark Room](docs/media/01-zoom-before-dark.png) | ![Zoom QS Left-6 Swipe](docs/media/02-zoom-qs-left6-swipe.png) | ![Zoom Light Ring Active](docs/media/03-zoom-light-ring-active.png) |
| Dim room — Coach Rachel can barely see your face | Left-6 contextual swipe (`Apps ↗ \| Zoom \| AI`) beside stationary Right-6 System Grid | Pure `#FFFFFF` 4-edge Arch Ring illuminates face while clearing bottom Mute / Leave controls |

### Real-World Ergonomics Built Into Both Web & Android (`LightRingEngine`)
1. **Bottom Control Safe-Zone Arch Cutout (`archCutoutDp`):** The pure `#FFFFFF` perimeter frame cleanly arches above Zoom's bottom toolbar (`Mute`, `Stop Cam`, `Leave`), so call controls are never washed out or obstructed. *(Note: on the simulated web PiP preview, very wide ring widths can softly overlap the rightmost border characters of the mock self-view card; touch passthrough remains 100% unobstructed.)*
2. **Asymmetric Top-Edge Camera Bias (`edgeMultipliers.top = 1.2×–1.6×`):** Concentrates white illumination along the top bezel right next to DC1's front camera where face fill actually originates.
3. **Ocular Kindness (`280–300 ms` Rotary Ramp) & `FLAG_NOT_TOUCHABLE`:** Smoothly glides opacity and window luminance (`cubic-bezier(0.22, 0.61, 0.36, 1)`) instead of strobe-shocking dark-adapted eyes, with kernel-enforced touch passthrough.
4. **Crash-Proof DC1 Frontlight & Amber Lease Restore:** Drives screen luminance via per-window `WindowManager.LayoutParams.screenBrightness` (automatically reverted by `WindowManagerService` even on `SIGKILL`) and snapshots `screen_brightness_amber_rate` (`256..511`, skipping dead rung `2`) via synchronous `.commit()` + `BootRestoreReceiver` + mandatory `pokeBacklight()` on restore.

---

## Hero Test #2 — Todoist Stylus Ink Checklist → OCR + Closest-Task Diagram Attachment

Writing a quick list and sketching a bracket or sprint flowchart with DC1's 120 Hz Wacom EMR stylus is dramatically faster than pecking at mobile form fields. Open **Ink Checklist** from Todoist's Quick Settings slot:

<p align="center">
  <img src="docs/media/demo-todoist-ink-ocr-diagrams.gif" alt="Hero Test #2: Todoist Stylus Ink Checklist to OCR and Spatial Diagram Attachment" width="420" />
</p>

| 1. Wacom EMR Ink Sheet + Spatial Proximity Tethers | 2. Converted Todoist Tasks + Cropped Monochrome PNG Diagrams |
| :---: | :---: |
| ![Todoist Ink Modal Segmented](docs/media/04-todoist-ink-modal-segmented.png) | ![Todoist Converted With Diagrams](docs/media/05-todoist-converted-with-diagrams.png) |
| Row-protected stroke segmentation separates 3 handwritten tasks (including checked `[✓]`) from 2 sketches, drawing dashed proximity tether lines (`DIAGRAM → #1`, `DIAGRAM → #2`) with 1-tap `[→ Task #N ▾]` re-assign | Tasks land in Todoist with priority & dates parsed, cropped 8-bit grayscale PNG diagrams attached beneath their matched task (tap to open 120 Hz Diagram Lightbox), and `[✓]` Task #3 auto-marked completed |

### Deep Engineering Parity (`ink-checklist-modal.js` ↔ `StylusChecklistOverlay.java`)
- **Sacred Ink (`SlipRoll`):** Every pen-up stroke persists locally in `<5 ms` (`slip_roll_active.json` + 20-slip rolling history) *before* OCR or network calls—accidental dismissal never loses ink.
- **Row-Protected Segmentation & Notebook-Aware Matching:** `StrokeClassifier` protects collinear horizontal text rows so tall cursive ascenders/descenders don't get misclassified as drawings; `SpatialDiagramMatcher` pairs right-margin and indented below-task sketches (`0.68×` parent-above affinity) to the closest task and crops crisp 8-bit grayscale PNGs.
- **2-Beat Visual Staging Preview:** Edit OCR text, flip `Task ↔ Diagram`, or re-route any sketch via `[→ Task #N ▾]` before sending.
- **Real Todoist Unified API v1 + Offline Outbox (`TodoistApiClient.java`):** Posts to `https://api.todoist.com/api/v1/{tasks,uploads,comments}` with `X-Request-Id` idempotency, streaming multipart PNG upload, task close for `[✓]` rows, automatic local outbox retry, and `ACTION_SEND_MULTIPLE` share fallback.

---

## 5 Distinct UX / UI Permutations (Try All 5 Live)

Rather than betting prematurely on a single shade interaction, the live prototype ships **five genuinely distinct UX architectures** sharing the exact same app catalog, shim runtime, and hardware physics (`1–5` keys to switch instantaneously):

<p align="center">
  <img src="docs/media/06-five-ux-permutations-grid.png" alt="All 5 Sol:OS Contextual Quick Settings UX Permutations" width="100%" />
</p>

<p align="center">
  <img src="docs/media/demo-5-permutations-and-ai.gif" alt="Live Walkthrough of 5 UX Permutations and AI Forge" width="420" />
</p>

| Perm | Live Link | Name | Interaction Model | Best For / Trade-Off |
| :---: | :---: | :--- | :--- | :--- |
| **A** | [**Try A**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=a) | **Home Screen Carousel** | Literal Split Left-6 horizontal swipe (`Apps ↗ \| Active App \| AI Shims`) beside stationary Right-6 System Grid, with anti-ejection guard during live calls | Matches the original 3-page mental model; requires 1 swipe from Page 0 |
| **B** | [**Try B**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=b) | **Zero-Swipe Calm Switchboard** *(Think Tank ★ Rec)* | Evicts Page 0 app launchers so pull-down immediately shows this app's active tools + quiet dashed `+ Craft` slot (`0%` mid-call ejection hazard) | Fastest 1-pull, 1-tap daily switchboard; cleanest paper serenity |
| **C** | [**Try C**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=c) | **Expandable Live Micro-Widget Deck** | Calm `2 × 3` collapsed grid where any active tile morphs smoothly in-place into a `2 × 1` live parameter card (`Border Width`, `Luminance`, `Paper-White`) | Rich inline tuning without leaving the tile grid; denser when expanded |
| **D** | [**Try D**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=d) | **Vertical Thumb-Arc Spine** | One-handed vertical lockstep thumb rail (`APPS / ZM / AI`) along the left bezel + bottom tuning pill bar | Effortless thumb-only operation while holding DC1 portrait in one hand |
| **E** | [**Try E**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=e) | **Ambient Dock + Inline AI Forge** | Zero-modal inline prompt bar + 1-tap refinement chips + live parameter knobs directly inside the shade footer | Zero-ceremony prompt-and-tweak workflow for rapid AI shim crafting |

---

## Multi-Turn AI Shim Forge & Live-Glass Vellum Tuning

*"V1 is always wrong"*—because optical comfort, border widths, and margins are tacit until felt live on glass. Tapping **`+ Ask AI / Craft`** or **`Tune`** solves the **Shade-Occlusion Paradox** by retracting Quick Settings so `90%+` of the active app stays visible:

<p align="center">
  <img src="docs/media/07-ai-forge-multiturn-vellum.png" alt="Multi-Turn AI Shim Forge and Live-Glass Vellum Tuning Bar" width="100%" />
</p>

- **Live-Glass Vellum Peek:** When tuning **Ring Width**, **Top Fill**, or **Soft Feather**, the shade retracts to a slim monochrome bottom bar so you watch Coach Rachel and your lit self-view update at 60–120 Hz.
- **Auto-Locked Tactile Knobs (`🔒` — Zero Prompt Whack-a-Mole):** Any knob you adjust by hand automatically locks (`lockedParams[]`) so subsequent AI refinements (`v1 → v2`, e.g., *"thicker top near camera"*) preserve your manual tuning instead of overwriting it.
- **`<16 ms` Optometrist Hold-to-Compare (`v1 ↔ v2`):** Press and hold **`Hold: Compare v1`** to A/B-flip revisions in a single VSYNC frame, inspect the 1-line diff receipt (`v2: top ×1.6`), and review the **Tier 0–3 Capability Nutrition Label** before choosing **`Use Tonight`** (ephemeral session) or **`+ Pin to Slot`**.
- **Transparent Phase-2 Seam Note:** While tactile Live-Glass knobs (`🔒`), multi-turn prompt diffs (`v1 ↔ v2`), draggable overlays (Kindle Reading Ruler), and Todoist stylus diagram tether reassignment are live today, **freeform Wacom barrel-clutch box/arrow drawing directly over arbitrary third-party app views to place a new AI overlay** is specified in [`docs/DAYLIGHT_AI_WIDGET_RUNTIME.md`](docs/DAYLIGHT_AI_WIDGET_RUNTIME.md) (Channel 2) as the Phase-2 Studio unlock. *(On Android, `ContextualSlotProvider` and `AiShimSynthesizer` already expose full multi-turn `REFINE_AI_SHIM` + `lockedParams` over IPC, while the standalone Android modal exposes 1-step synthesis + Live-Peek slider today.)*

---

## All 8 Everyday Apps (74 Contextual Tiles + 10 AI Starter Recipes)

<p align="center">
  <img src="docs/media/08-other-apps-mosaic.png" alt="Sol:OS Contextual Quick Settings across Zoom, Todoist, Calendar, Email, Spotify, Kindle, ChatGPT, and Anki" width="100%" />
</p>

| App | Package Name | Default 6 Contextual Slots | Swappable Alternates |
| :--- | :--- | :--- | :--- |
| **Zoom** | `us.zoom.videomeetings` | **Light Ring**, Privacy Guard, Audio-Only, Meeting Notes, Call Pace Bar, Recap Mark | Warm Softbox, Hide Self-View *(Paper Mat)*, Follow-Up Pad, BRB 3 Min |
| **Todoist** | `com.todoist` | **Ink Checklist**, Focus Sprint, Voice Inbox, Top-3 Blinder, Morning Triage, Jump Today | Quick Capture, Standup Pad, Evening Wrap, Deadline Bar |
| **Calendar** | `com.google.android.calendar` | Next-Up Pill, Quick Event, Timeblock Lock, Day Agenda, Jump Today, Buffer Guard | Free Slots, Meeting Prep, After-Hours Veil |
| **Email** | `com.google.android.gm` | Quick Replies, Inbox Timer, Thread Focus, Clip to Task, Compose Now, Digest Mode | Newsletter Ruler, Draft Paper, 48h Ping |
| **Spotify** | `com.spotify.music` | Sleep Timer, Like Track, Skip ±15s Bar, Podcast Notes, Focus Audio, Night Dimmer | Listen Later, Interval Bar, Audio Output |
| **Kindle** | `com.amazon.kindle` | Reading Ruler *(draggable)*, Reading Pacer, Quote Clipper, Night Paper, Vocab Notes, Chapter Goal | Margin Glow, Reading Lock, Chapter Log |
| **ChatGPT** | `com.openai.chatgpt` | Prompt Kit, Voice Mode, Clip Answer, Deep Think, Session Bar, Reader Mask | Context Bank, 10m Jam, Send Summary |
| **Anki** | `com.ichi2.anki` | Card Pace Bar, Recall Pad, Answer Veil, Study Lock, Leech Notes, Streak Goal | Study 20/5, Night Review, Draft Card |

*(Triple-synced byte-identically across [`spec/contextual-shortcuts.json`](spec/contextual-shortcuts.json), [`web/data/contextual-shortcuts.json`](web/data/contextual-shortcuts.json), and [`android/assets/contextual-shortcuts.json`](android/assets/contextual-shortcuts.json).)*

---

## Reusable Android Middleware & Plumbing Architecture

Even if Sol:OS swaps out every UI permutation tomorrow, the entire Android overlay, Wacom ink, frontlight-lease, and AI verification runtime is packaged as a **headless, signature-guarded middleware engine** ready for native AOSP SystemUI:

```mermaid
flowchart LR
    SYSUI["AOSP SystemUI Split QS\n(or Standalone ShadePanelView)"] <-->|"ContentResolver.call() + ContentObserver\n(signature|privileged ACCESS_CONTEXTUAL_SLOTS)"| IPC["ContextualSlotProvider\n(12 IPC Methods + Dry-Run)"]
    IPC --> STORE["ShimRegistryStore\n(1:1 Catalog + User Slots)"]
    IPC --> AI["AiShimSynthesizer +\nSolShimVerifier (<5ms)"]
    IPC --> HOST["Headless ShimRuntimeHost\n(Zero Standalone Chrome)"]
    HOST --> LR["LightRingEngine\n(Arch Ring + Crash Lease)"]
    HOST --> INK["StylusChecklistOverlay\n(EMR SlipRoll + OCR + Todoist v1)"]
    HOST --> OVR["FocusMask / OverlayBar /\nFloatingDrawer / QuickAction"]
```

| Layer | Key Classes | Highlights |
| :--- | :--- | :--- |
| **IPC Bus & Contract** | `ContextualSlotProvider`, `ContextualSlotContract` | 12 synchronous methods (`GET_ACTIVE_SLOTS`, `TOGGLE_SHIM`, `UPDATE_SHIM_PARAM`, `SWAP_SLOT`, `SYNTHESIZE_AI_SHIM` w/ `dry_run`, `REFINE_AI_SHIM` w/ `locked_params`, `EXPORT_BUNDLE`, `IMPORT_BUNDLE`, etc.) + reactive `ContentObserver` URIs; enforces `signature\|privileged` + permits `SHELL_UID` for `adb shell content call`. |
| **Headless Runtime** | `ShimRuntimeHost`, `ShimEngineCoordinator`, `BootRestoreReceiver` | Attaches headlessly from `ContextualSlotProvider.onCreate()` (`ACTION_KEEPALIVE_HEADLESS`), heals orphaned frontlight leases on restart/boot, enforces `<16 ms` `<Esc>` panic teardown. |
| **DC1 LivePaper Optics** | `LightRingEngine`, `LightRingGeometry`, `DisplayFrontlightController` | Per-window `lp.screenBrightness` (`0..1f`), `280–300 ms` rotary dimmer ramp, `screen_brightness_amber_rate` (`256..511`, skip dead rung `2`), mandatory `pokeBacklight()` on write & restore, zero EPD flashes. |
| **Wacom Ink & Todoist** | `StylusChecklistOverlay`, `StrokeClassifier`, `SpatialDiagramMatcher`, `OcrPipeline`, `TodoistApiClient` | `<5 ms` local `SlipRoll`, row-protected segmentation, cropped 8-bit grayscale PNGs, Todoist `/api/v1/{tasks,uploads,comments}` + offline outbox + Android Share fallback. |
| **Safety & Codec** | `SolShimVerifier`, `SolShimCodec`, `AiShimSynthesizer` | `<5 ms` static safety gate (blocks RGB leaks, EPD flags, touch-lockout, unsafe URI schemes, `<256` MTK amber sentinels) + JSON round-trip codec matching [`spec/solshim-v1.schema.json`](spec/solshim-v1.schema.json). |

### Build & Verify Locally
```bash
# 1. Run all 206 Android unit & integration smoke tests (JVM, zero emulator required)
./android/test/run-tests.sh

# 2. Rebuild dist/solos-contextual-qs.apk cleanly from source
./android/build.sh
```

---

## UX Product Thinking Group Highlights & Top 7 Questions for Anjan

Our 4-person independent Product Thinking Group (2 Neon + 2 Carbon) stepped back from literal feature requests to first-principles Daylight philosophy in **[`docs/product-thinking/TEAM_PRODUCT_THESIS.md`](docs/product-thinking/TEAM_PRODUCT_THESIS.md)**:

- **Category Reframe — *Living Vellum (Stationery Over Glass)*:** Frame personal app adaptations around three tactile desk objects — **Lamps** (optical/ambient), **Paper Mats** (*subtractive* calm masks that hide noisy self-views, feeds, and badges), and **Vellum Slips** (120 Hz Wacom capture & cross-app bridges).
- **Two Structural Diagnoses:** Flagged the **Ejection-Seat Hazard** (Page 0 app launchers sharing coordinates with Page 1 in-app switches) and the **Shade-Occlusion Paradox** (tuning overlays behind an opaque shade), producing the **3–1 recommendation** of a **Zero-Swipe Switchboard (Perm B) + Auto-Retracting Live-Glass Vellum Studio + Clutched Wacom Barrel-Button Express**.
- **The 3-Tier OS Sovereignty Ladder:** Pragmatic Tier-A Sideload → Tier-B `/system_ext` Privileged App (amber frontlight, `<16 ms` `TaskStackListener`, System OAuth Bridge Vault) → Tier-C Deep AOSP Moat (`InputDispatcher` barrel-clutched stylus, `WindowManager` Docked Side Margins, `RenderEngine` RGB-to-LivePaper semantic hatching).

### Top 7 Strategic Questions for Anjan
1. **Evict Pinned Apps for a Zero-Swipe Switchboard — Plus Wacom Barrel Clutch?** Should Quick Settings drop Page 0 app launchers so pull-down immediately shows this app's 1–4 tools with zero horizontal swipe (and auto-retracts into Live-Glass Studio on `Tune`/`+ Craft`), paired with a Wacom barrel clutch—or keep a non-shade trigger like Corner Peel?
2. **Empty Desk & Subtractive "Paper Mats" vs. Pre-Stocked Grids?** Should an app's switchboard open serene and sparse (1–2 signature tools + ephemeral *"Just for Tonight"* mods + subtractive Paper Mats) with Starter Recipes tucked inside `+ Craft`, or ship 6 pre-populated tiles per app?
3. **AOSP Sovereignty Horizon — Tier B `/system_ext` First, or Commit to Tier C Deep AOSP Now?** Target fast-shipping Tier B `/system_ext` for v1 and stage Tier C (`InputDispatcher` barrel clutch, `WindowManager` Docked Margins, `RenderEngine` semantic hatching) for v2—or are Docked Margins and Barrel Stylus Day-1 non-negotiables?
4. **Expressive Ceiling — Declarative Stationery Graph vs. Bounded Custom-Logic Cards?** Keep AI mods strictly inside the 4-family declarative primitive graph (`Surface × Input × Hardware × Bridge`, guaranteeing `<16 ms` execution & mathematically pinned knob diffs), or also allow bounded-card sandboxed custom micro-logic?
5. **Write-Action Trust — 2-Second Visual Staging + Teaching vs. Instant Zero-Click Send?** Should external mutations (Todoist Ink + Sketch Attach, Kindle → Anki) default to the 2-second Visual Staging Preview with 1-tap rule teaching until marked "Trusted", or instant commit with Undo?
6. **Third-Party App Surgery & Credential Boundary:** Comfortable pairing a System OAuth Bridge Vault with privileged visual Paper Mats & Accessibility-anchored bridges (hard-excluding banking, password managers, auth, DRM, and requiring 1-stroke Wacom re-anchor when app updates move a write target)?
7. **Strict Silence vs. Earned Ambient Whispers & Community Recipes:** After using Zoom's Light Ring three dark evenings in a row, should Sol:OS stay **100% silent** or show an opt-in **3-second whisper** (`Dark room · [Light Ring?]`)—and how early do you want de-personalized *Fork-and-Feel* Recipe Cards?

*Read the full synthesis and preserved 3–1 debates in [`TEAM_PRODUCT_THESIS.md`](docs/product-thinking/TEAM_PRODUCT_THESIS.md) and the 4 individual memos ([Neon-1 Interaction](docs/product-thinking/memo-neon-1-interaction.md) · [Neon-2 OS Malleability](docs/product-thinking/memo-neon-2-os-malleable.md) · [Carbon-1 Calm Ergonomics](docs/product-thinking/memo-carbon-1-calm-ergonomics.md) · [Carbon-2 AI Iteration](docs/product-thinking/memo-carbon-2-ai-iteration.md)).*

---

## Repository Map

```text
solos-contextual-qs/
├── dist/
│   └── solos-contextual-qs.apk            # Sideloadable Daylight DC1 APK (189 KB)
├── android/                               # Complete Android middleware, engines, UI & 206 smoke tests
│   ├── src/com/daylight/solos/contextual/ # ipc/, engine/, ink/, ai/, core/, model/, shade/, store/
│   ├── build.sh                           # Zero-Gradle standalone javac + d8 + aapt2 + apksigner build
│   ├── grant-access.sh                    # Multi-device-safe ADB permission & A11y provisioning
│   └── test/                              # 206 JVM unit & integration smoke tests (run-tests.sh)
├── web/                                   # Live Interactive DC1 PWA (deployed to GitHub Pages)
│   ├── index.html                         # Full DC1 3:4 hardware simulator + 1-click Hero Test bar
│   ├── js/permutations/                   # perm-a..perm-e (all 5 distinct UX architectures)
│   └── styles/tokens.css                  # Official Sol:OS 8-bit grayscale token scale
├── spec/
│   ├── ARCHITECTURE.md                    # System design & IPC architecture
│   ├── contextual-shortcuts.json          # Canonical 8-app, 74-tile catalog + 10 AI starter recipes
│   └── solshim-v1.schema.json             # Canonical .solshim/1.0 JSON Schema
└── docs/
    ├── AOSP_BUILD_SERVER_PROMPT.md        # Copy-paste AOSP SystemUI integration prompt
    ├── DAYLIGHT_AI_WIDGET_RUNTIME.md      # Shim Forge AI synthesis & 4-channel iteration architecture
    ├── SOLOS_GROUND_TRUTH.md              # Verified Sol:OS & DC1 LivePaper hardware baseline
    ├── media/                             # 8 PNG screenshots, 3 animated GIFs, 1 walkthrough MP4
    ├── product-thinking/                  # TEAM_PRODUCT_THESIS.md + 4 Neon/Carbon memos
    └── reviews/                           # FINAL_CARBON_INTENT_AUDIT.md + 5 Carbon Advisor reports
```
