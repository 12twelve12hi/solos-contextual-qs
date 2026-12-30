# Memo 2: Sol:OS as a Malleable OS — Owning the Boundary Between Third-Party Apps and Daylight Hardware

**Author:** Thinker 2 (Neon — OS Primitives & Malleable Software Product Thinker)  
**Context:** First-principles product & OS-architecture exploration for Daylight DC-1 / Sol:OS (`solos-contextual-qs`)  
**Hardware Grounding:** DC-1 LivePaper Reflective/Transflective LCD (`1184 × 1584` active logical viewport, 60–120 Hz fluid refresh, 8-bit 256-level grayscale, dual paper-white + pure-amber frontlight, Wacom EMR stylus — zero E-Ink/EPD assumptions).

---

## Executive Thesis: Ending the Era of the "Read-Only App"

Modern mobile operating systems (iOS, stock Android) treat every third-party app as a **sealed sovereign fiefdom**. Once you open Zoom, Todoist, Kindle, or Spotify, that vendor owns your eyes (rendering), your hands and pen (input), your attention (badges and modals), and your data (export friction). Even worse, those apps are designed for emissive RGB phones operated by thumbs—actively fighting Daylight DC-1's physical gifts (reflective sunlight-readable 8-bit LivePaper, gentle amber frontlight, Wacom EMR stylus, and calm focus).

The web briefly escaped this trap with browser extensions (Greasemonkey, uBlock, Arc Boosts) *only because the browser sat between the website and the user, owning the DOM and compositor*. Native mobile apps have never had an equivalent—Apple forbids it, and Google monetizes apps rather than giving users sovereignty over them.

**Daylight owns both AOSP (Sol:OS) and an AI synthesizer.** That combination unlocks something neither a Play Store app nor a browser extension can ever touch: **Sol:OS can treat unmodified third-party Android apps as raw material—a base layer beneath user-owned, hardware-coupled, AI-sculpted software.**

The current prototype docs (`DAYLIGHT_AI_WIDGET_RUNTIME.md`) solve this well *as a sideloaded Android app* (`TYPE_APPLICATION_OVERLAY` + Accessibility + a Left-6 Quick Settings pager). That is a great wedge—but if we let sideload constraints define our product vision, we will build "a clever overlay launcher" when we could build **the first truly malleable consumer operating system**.

---

## 1. Beyond Passive Overlays: What Owning Sol:OS (AOSP) Uniquely Enables

A sideloaded Android app can only **put stickers on the glass**—slapping floating windows over an app while begging for fragile permissions (`SYSTEM_ALERT_WINDOW`, `WRITE_SETTINGS`, Accessibility). It cannot reflow the app underneath, cannot touch the DC-1 amber frontlight register cleanly (`FLAG_SYSTEM` required), and cannot split finger touch from Wacom EMR stylus strokes before the app sees them.

When Daylight owns **AOSP**, Sol:OS controls the five real choke points between any third-party app and the human using it:

| OS Boundary | What a Sideloaded Overlay Can Do ("Sticker on Glass") | What Owning Sol:OS (AOSP) Uniquely Unlocks ("Rewriting Reality") | Concrete DC-1 Superpower |
|---|---|---|---|
| **1. SurfaceFlinger & WindowManager** | Draw opaque/translucent shapes *on top* of an app, covering underlying buttons and drifting on scroll. | **Dynamic per-app Viewport Insetting** (`WindowManager` insets/cutout bounds) + **Per-Layer `RenderEngine` GPU Shaders** + **VSYNC-locked view masking/Zygote `View.GONE` reflow**. | **Zoom Light Ring** *insets* Zoom's logical window by 44dp so Zoom reflows its Mute/Camera buttons *inside* the glowing ring (never occluded!). **RGB-to-Grayscale Semantic Remapping** converts Todoist priority colors or Calendar color-blocks into distinct 8-bit luminance + subtle hatching *before* monochrome conversion, at 120 Hz zero-copy. |
| **2. InputFlinger / InputDispatcher (Wacom EMR)** | Only capture stylus inside a blocking full-screen modal that the user must explicitly open first. | **Hardware Tool-Type Splitting** before the app receives `MotionEvent`: route `TOOL_TYPE_FINGER` straight to the third-party app while routing `TOOL_TYPE_STYLUS` (or barrel-button + hover) to a live Sol:OS Tracing Layer with **120 Hz front-buffer low-latency ink**. | **Stylus-Everywhere**: Open Todoist or Kindle, scroll with your finger, and *just put pen to glass* (or press the EMR barrel button) to scribble margin notes, circle a task, or sketch a diagram directly over the live app—with <10 ms ink latency even over laggy React Native apps. Plus per-app hardware key remaps (`PhoneWindowManager`: Volume keys turn Kindle pages; `<Esc>` dismisses any layer in <16 ms). |
| **3. Lights HAL, Camera & AudioService** | Hacky `pokeBacklight` brightness nudges; blocked from `screen_brightness_amber_rate` on sideloads; crash leaks brightness/DND. | **Scoped, IBinder-death-linked Hardware Transactions** in `LightsService` / `DisplayPowerController` + **Closed-loop Camera AE → Frontlight control** + per-app `AudioFlinger` routing/fades. | **Auto-Metered Zoom Light Ring**: Sol:OS reads front-camera auto-exposure luminance and automatically dials paper-white frontlight (`amber=256`) + ring width *just enough* to light your face without glare, then atomically pops back to candlelit amber (`amber=480`) the millisecond Zoom backgrounds or dies. Impossible to get stranded at 100% brightness. |
| **4. Privileged ViewTree, Intents & Credential Vault** | Scary Accessibility prompts; broken background clipboard; users pasting raw API keys into JSON/settings. | **Silent Display-0 Semantic Tree** (zero touch-exploration/key-filter flags, preserving <16 ms keyboard latency) + **System Account/OAuth Bridge Vault** + universal cross-app pipes. | **Todoist Ink → Closest Task**: Sol:OS reads the bounding boxes of *existing* Todoist rows on screen (or rows written in an Ink Sheet), crops your hand-drawn diagram into an 8-bit grayscale PNG, and attaches it via system-brokered Todoist OAuth—falling back cleanly to Android Share / local outbox if offline. **Kindle highlight circle → Anki cloze card** without leaving Kindle. |
| **5. NotificationManager & ActivityTaskManager** | Coarse global DND toggles or fragile NotificationListener hacks. | **Per-App Attention Envelopes** and **Composed App Launchers**. | Opening Anki or Kindle automatically engages a VIP-only quiet curtain (only Coach Rachel / family get through) and holds everything else into a calm 1-line exit digest. Opening Zoom at night automatically enters *Meeting Envelope* (Light Ring + Hide Self-View + Margin Scratchpad). |

### Two Crucial Engineering Caveats (Staying Honest)
1. **Visual Surgery (`View.GONE` reflow) vs. Compositor Masking:** True DOM-style decluttering (removing Spotify's video feed or Kindle's upsell banner so the app reflows) is possible in AOSP via a user-controlled `View`/`PhoneWindow` hook in `ActivityThread`, *but* carries compatibility and Play Integrity risks. The right OS design uses a **graceful ladder**: (a) `WindowManager` viewport insetting & `RenderEngine` chroma-to-gray shaders first (100% app-agnostic, zero breakage), (b) VSYNC-tracked background-matched masking via semantic bounds second, and (c) opt-in `View` visibility rules only for explicitly supported/non-sensitive apps, with **hard kernel/service exclusions** for banking, password managers, and auth flows.
2. **Ship-Today Wedge vs. AOSP Moat:** We can architect a clean **3-Tier Sovereignty Ladder** behind one stable capability interface:
   - *Tier A (Sideloaded APK today):* Validates UX immediately on stock/dev DC-1s via `TYPE_APPLICATION_OVERLAY`, `UsageStats`/A11y, and `WRITE_SETTINGS`.
   - *Tier B (Sol:OS `/system_ext` Privileged App, v1):* Unlocks silent `screen_brightness_amber_rate`, `TaskStackListener`, zero-prompt Accessibility/Notification mediation, and `TYPE_STATUS_BAR_SUB_PANEL`.
   - *Tier C (Deep Sol:OS AOSP Hooks, v2):* Unlocks `InputDispatcher` finger-vs-stylus splitting, `WindowManager` dynamic insets, `RenderEngine` RGB-to-LivePaper remapping, and IBinder-atomic `LightsService` transactions.

---

## 2. The Right Mental Model: Separate the *Artifact* from the *Access Point*

A critical product mistake right now is conflating **where you toggle a modification** (Quick Settings) with **what the modification actually is**.

Let's pressure-test the four candidate mental models:

1. **"Quick Settings Shortcuts"**: Familiar and discoverable for flipping a switch (`Light Ring: on/off`), **but collapses under real malleability.** Quick Settings is a *utility switchboard*. It gives users no mental space to draw spatially over an app, stack three modifications on Zoom at once, inspect what's currently altering Todoist, or iterate visually when AI gets something slightly wrong.
2. **"AI Shims"**: Great internal engineering noun, terrible user-facing name. "Shim" sounds like a brittle mechanical wedge compensating for a defect. Nobody wants to show a friend *"the shim I generated."* It contradicts Daylight's tactile, calm, paper-craft identity.
3. **"Plugins / Mods"**: High agency (Arc Boosts, Obsidian plugins), but feels coder/gamer-coded and implies fragile code injected *inside* an app.
4. **"Tracing Paper / Vellum Sheets" (or "App Layers / Lenses")**: Think of placing a translucent sheet of architect's tracing paper over a printed page.
   - *Immediately intuitive safety*: The underlying app (Zoom, Todoist) is untouched; lift the sheet and it's gone.
   - *Naturally spatial & pen-first*: Of course you can mask out clutter on tracing paper, frame the edges in pure white light, rule lines to handwrite a checklist, or circle something to send it elsewhere.
   - *Naturally stackable*: Multiple sheets/layers can sit on one app (e.g., *Light Ring* + *Hide Self-View* + *Call Notes*).
   - *Where it stretches*: Purely invisible mods (Spotify 20-minute sleep fade, Email VIP quiet curtain) aren't visually "paper"—so the umbrella noun needs to hold both visual sheets and quiet behaviors cleanly.

### The Winning Two-Part Mental Model: **Layers (Sheets) + Two Surfaces (Switchboard vs. Studio)**

For users, keep the language **calm, plain, and Daylight-native** (in the spirit of Daylight's founder vocabulary—`candlelit`, `paper-like`, `plenty`). Call the user-facing artifact an **App Layer** (or **Sheet** when visual/ink-based), and organize **every** modification—from a 1-toggle Light Ring to a Todoist Ink-to-OCR+Diagram workflow—out of **four orthogonal building blocks**, not a chaotic zoo of 50 widget types:

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         AN APP LAYER (e.g., on Zoom)                    │
├──────────────────┬──────────────────┬──────────────────┬────────────────┤
│   1. SURFACE     │    2. INPUT      │   3. HARDWARE    │   4. BRIDGE    │
│  What you see    │  Pen/touch/keys  │  DC-1 body state │  Data in/out   │
├──────────────────┼──────────────────┼──────────────────┼────────────────┤
│ • Frame / Ring   │ • Passthrough    │ • Frontlight     │ • OCR + Crop   │
│ • Mask / Hide    │ • Stylus-capture │   brightness &   │ • Spatial link │
│ • Ink Pad / Card │ • Barrel trigger │   amber warmth   │ • OAuth API    │
│ • Grayscale map  │ • Key remap      │ • Audio / DND    │ • App Intent   │
└──────────────────┴──────────────────┴──────────────────┴────────────────┘
```

Watch how this single abstraction scales effortlessly without breaking:
- **Zoom Night Light Ring** = `Surface (inset white frame)` + `Input (100% passthrough)` + `Hardware (paper-white frontlight boost)`.
- **Todoist Ink Checklist + Sketch Attach** = `Surface (ruled ink sheet)` + `Input (Wacom EMR + palm reject)` + `Bridge (OCR + closest-task diagram crop → Todoist)`.
- **Kindle Calm Study** = `Surface (reading ruler + hide upsells)` + `Input (volume keys turn pages; stylus circle clips)` + `Hardware (candlelit amber + VIP DND)` + `Bridge (clip → Anki)`.
- **Spotify Sleep Fade** = `Surface (tiny countdown pill)` + `Hardware (20-min log volume fade + sleep)`.

And give this model **two distinct, complementary UX surfaces**—both reachable from the exact same consistent contextual home in every app:
1. **The Switchboard (Consistent Contextual Access — e.g., Pull-Down Quick Settings / Edge Drawer):**
   - For **1-second daily use**: toggle active layers for *this app*, drag 1–2 primary live knobs (Ring Width, Warmth), or tap **"Adjust / New Layer"** to enter Studio Mode.
   - Never force users to author spatial UI inside a cramped Quick Settings box!
2. **Direct Sculpting Mode ("Vellum / Live Edit Mode" directly on the running app):**
   - One tap (or a dedicated stylus gesture) puts a subtle hairline border around the active app and reveals a floating calm **Sculpt Bar** (Mic/Prompt + Stylus Mark + Undo + Pin).
   - **You manipulate the app directly on glass**: draw where a box should go, circle an element to hide it, drag the Light Ring's top edge thicker with your finger, or tap a misbehaving piece and say *"oh that's not right..."*.

---

## 3. What AI Uniquely Makes Possible at the OS Boundary

Malleable software failed for 20 years (Tasker, AppleScript, Xposed, GreaseMonkey) for one brutally simple reason: **the authoring cost exceeded the annoyance cost.** Nobody writes 400 lines of Android `WindowManager` + Todoist multipart upload code because their face looks dark on a Tuesday night Zoom call.

AI collapses authoring cost from **3 hours → 10 seconds**, unlocking four new OS-level capabilities:

### 3.1 Multimodal "Vibe-Modding" & Control-Surface Synthesis (Not Chat-Box Programming)
Typing layout coordinates into a chat box on a pen tablet is a terrible UX. At the OS boundary, AI sees **three things simultaneously**: the live app beneath you, your **Wacom stylus gesture on the glass**, and your **short spoken/typed intent**:
- *Deictic creation*: You open Zoom, trace a rough rectangle around the screen border with your stylus, and say *"bright white light ring for dark rooms, keep it off my Mute button."* Done in <2 seconds.
- *Synthesized Knobs ("AI builds the instrument, your hand tunes it")*: Chat is awful for fine-tuning (*"make it 15% thicker... no, back a little... slightly warmer"*). Every time AI generates or modifies a Layer, it should **automatically expose the 2–3 highest-leverage tactile knobs** (`Top Width`, `Softness`, `Warmth`; or `Line Spacing`, `Sketch Margin`) on a live 120 Hz tuning strip. You use **AI + stylus for structure**, **physical knobs for feel**, and **point-and-correct** (*"oh that's not right—this arrow is part of the diagram, not a separate task"*) to patch the underlying logic live on the strokes already on screen.

### 3.2 Ephemeral, Throwaway "Jig" Software
Woodworkers constantly clamp a scrap-wood jig to a saw for one afternoon's cut and throw it away afterward. Until now, software was too expensive to be a jig. With AI at the OS boundary, users can spin up **single-session layers** (*"For this 60-minute Zoom interview, put my 5 questions in a faint translucent strip near the camera and a 1-tap timestamp button—discard when I hang up"*). Lifecycles become first-class: **Just this session**, **Whenever this app is open**, or **Only at night / under 15 lux**.

### 3.3 Auto-Healing Across Third-Party App Updates
Every UI-automation platform dies the week Todoist or Zoom ships a redesign. At the OS boundary, Sol:OS can separate **what the user meant** (stored in the Layer manifest: *"attach cropped diagram to the spatially closest Todoist task"*) from **the cached UI/API binding**:
1. **Fast path (<5 ms, zero LLM cost):** Execute cached semantic selectors, OAuth APIs, or deterministic pipelines.
2. **Silent self-healing:** When a cached UI node vanishes or layout geometry shifts after a Play Store update, the OS captures a scoped, privacy-filtered accessibility/layout snapshot, asks AI to re-ground the semantic anchor, updates the cached binding, and continues seamlessly.
3. **Zero-data-loss fallback:** If an external API or UI bridge fails completely (offline, expired token), the OS preserves the user's work in a local outbox and offers a 1-tap Android Share handoff. Handwritten ink is sacred—never lost.

### 3.4 Architectural Warning: Don't Trap Malleability Inside a Closed Enum of Presets
Here is the sharpest critique of the current `solshim-v1.schema.json` runtime (`DAYLIGHT_AI_WIDGET_RUNTIME.md`):
- The current design gets **safety, `<2 MB` footprint, instant `<25 ms` execution, and atomic hardware rollback** right—and is 100% right to reject raw APK codegen and bloated WebViews.
- **However, a closed enum of monolithic primitives (`light_ring`, `ink_checklist_modal`, `reading_ruler`, `sleep_fade`) is secretly a parameterized preset engine, not true malleable software.** The moment a user asks for something slightly outside the 10 pre-coded Java engines—e.g., *"In Anki, measure how long I hesitate on each card, draw a tiny dot bar at the bottom, and auto-tag anything over 8 seconds as 'needs sketch'"*—a closed enum hits a brick wall.

**The Solution — Composable Primitives + Tiny Sandboxed State Logic:**
1. Decompose monolithic presets into **composable OS primitives** (`SurfaceCanvas`, `InsetFrame`, `MaskRegion`, `InkSurface`, `ControlKnob`, `OcrPipeline`, `SpatialMatcher`, `FrontlightTx`, `InputRoute`, `AppBridge`, `TriggerRule`).
2. Pair them with a **tiny, pure, capability-sandboxed logic layer** (restricted expression/state-machine bytecode or lightweight WASM/QuickJS isolate with *zero* raw Android APIs—it can only emit typed commands to the capability-verified Sol:OS host primitives).
3. Keep the **static capability verifier + IBinder hardware rollback watchdog** unchanged. Now AI can compose genuinely novel tools in <1.5 seconds while preserving 100% of LivePaper 8-bit fidelity, battery calm, and security guarantees.

---

## 4. Concrete End-to-End Walkthroughs

### Hero Case A: Zoom Night Light Ring
1. **Trigger/Create:** It's 8:30 PM (`8 lux`), Zoom is open. User pulls down the contextual switchboard (or taps the subtle dark-room prompt) → enters Sculpt Mode → traces a quick border with the stylus or says *"light up my face for Coach Rachel."*
2. **AOSP Execution:** `WindowManager` dynamically insets Zoom by `44dp` (so Zoom's Mute/Camera controls stay 100% clickable inside the frame); `SurfaceFlinger` renders a feathered pure `#FFFFFF` ring at 60–120 Hz; `LightsService` pushes an IBinder-linked hardware transaction shifting frontlight to paper-white (`amber=256`) and auto-metering luminance against front-camera AE exposure.
3. **Iterate ("oh that's not right"):** User drags the top edge directly downward with a finger to thicken top illumination, adjusts the floating `Softness` knob, or says *"don't inset the bottom, just keep light on top and sides"* → live 120 Hz morph, saved to Zoom's App Layers.
4. **Teardown:** Closing Zoom (or toggling off in the switchboard) drops the IBinder transaction; frontlight smoothly glides back to candlelit amber in 240 ms.

### Hero Case B: Todoist Stylus Ink Checklist + Closest-Task Sketch Attachment
1. **Trigger/Create:** User opens Todoist, taps **Ink Sheet** in the contextual switchboard (or presses the Wacom barrel button to pull out a translucent lined vellum sheet directly over Todoist).
2. **AOSP Execution:** `InputDispatcher` routes finger touches to scroll Todoist underneath while routing Wacom EMR stylus strokes straight to the 120 Hz front-buffer ink canvas with hardware palm rejection and tail-eraser support. User writes 3 checkbox tasks on the left and sketches a quick wireframe box + arrow to the right of Task #2.
3. **Spatial OCR & Bridge:** User taps **Send to Todoist** (or lifts the sheet). The pipeline separates text lines from diagram clusters, OCRs the 3 tasks, matches the wireframe bounding box to Task #2 via weighted vertical proximity, crops a crisp 8-bit grayscale PNG, and creates the tasks + attaches the diagram via Sol:OS's system-brokered Todoist bridge (falling back cleanly to Share/outbox offline).
4. **Iterate ("oh that's not right"):** An arrow next to the wireframe was accidentally OCR'd as a 4th task (`"->"`). User taps it with the pen and says *"treat arrows touching a drawing as part of the drawing"* → AI patches the stroke-grouping rule in the layer manifest and immediately re-runs grouping on the live strokes on glass before sending.

---

## 5. Five Sharp Follow-Up Questions for Anjan

1. **Sovereignty Target — Sol:OS AOSP First or Stock DC-1 Sideload First?**  
   Should we design the product around **true AOSP primitives** (`InputDispatcher` finger-vs-stylus splitting, `WindowManager` viewport insetting, native `LightsService` transactions, `RenderEngine` RGB-to-grayscale remapping) and treat a sideloaded APK merely as an early demo—or does v1 need to ship to existing stock DC-1 units *without* an OS update? This single decision determines whether "Stylus-Everywhere" and true visual reflow are Day-1 pillars or v2 dreams.
2. **Malleability Ceiling — Composable Building Blocks vs. Curated Presets?**  
   How open-ended do you want user-created layers to be in v1? Are we aiming for **true general-purpose vibe-modding** (arbitrary small state machines + composable UI/hardware/bridge primitives), or would you rather nail **6–8 rock-solid composable primitives** (Optics/Frames, Masks, Stylus Ink/OCR, Timers/Cards, Audio/DND, App Bridges) that cover 85% of real DC-1 pain points with zero jank?
3. **Where Does Creation & Repair Live — Quick Settings vs. Direct On-App Sculpting?**  
   Do you agree with splitting **daily toggling** (Contextual Quick Settings / switchboard) from **creation & iteration** (a direct-manipulation "Vellum / Sculpt Mode" right over the live app where you circle, sketch with the stylus, drag edges, and tune floating knobs)? Or do you want creation to start and stay anchored inside the Quick Settings sheet?
4. **The Third-Party Mutation & Trust Line:**  
   When modifying third-party apps (hiding UI clutter like Zoom self-view, clicking UI buttons, or injecting tasks into apps without public APIs), how bold should Sol:OS be? Are you comfortable with privileged Accessibility + visual masking/View-hiding for consumer apps while hard-excluding sensitive categories (banking, password managers, DRM) at the OS level?
5. **Personal Ephemeral Jigs vs. Remixable Community Library:**  
   Do you imagine most Daylight owners **vibe-modding from scratch** (disposable personal jigs), or starting from a **curated/shared gallery of App Layers** (*"Daylight's Todoist Ink Sheet"*, *"Night Zoom Light Ring"*) that they remix with knobs and voice? Designing for shareable, inspectable Layer files early has huge implications for permissions, capability receipts, and privacy.
