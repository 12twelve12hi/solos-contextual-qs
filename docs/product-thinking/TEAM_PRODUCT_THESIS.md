# Sol:OS Product Thesis: Living Vellum & Personal Software Over Glass
**Authored by:** The 4-Person UX Product Thinking Group (`think-neon-1` · Convener, `think-neon-2`, `think-carbon-1`, `think-carbon-2`)  
**Source Memos:**
- [memo-neon-1-interaction.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/product-thinking/memo-neon-1-interaction.md) — Interaction & Spatial Direct-Manipulation
- [memo-neon-2-os-malleable.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/product-thinking/memo-neon-2-os-malleable.md) — OS Primitives & Malleable Software
- [memo-carbon-1-calm-ergonomics.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/product-thinking/memo-carbon-1-calm-ergonomics.md) — Calm Technology & Behavioral Ergonomics
- [memo-carbon-2-ai-iteration.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/product-thinking/memo-carbon-2-ai-iteration.md) — AI Co-Creation, Iteration Loops & Personal Software

**Hardware Grounding:** Daylight Computer DC-1 — **60–120 Hz LivePaper Reflective LCD** (`1184 × 1584` active logical viewport, 8-bit 256-level grayscale, dual paper-white + pure-amber frontlight, Wacom EMR stylus with barrel button, zero E-Ink/EPD ghosting or waveform delays).

---

## Executive Summary

When stepping back from *"Left-6 horizontal swipe inside Quick Settings"* to Anjan's first-principles noticing, all four thinkers independently reached the same core conviction:

> **The product is not a contextual shortcut launcher. It is *Living Vellum* — an OS-owned personal software layer that turns sealed, phone-first third-party Android apps into calm, malleable, Daylight-native material.**

Our joint thesis rests on five pillars forged through two rounds of independent thinking and peer critique:
1. **Mental Model — *Stationery Over Glass (Living Vellum)*:** Frame personal app adaptations around three tangible desk objects (**Lamps** for optics/ambience, **Paper Mats** for *subtractive* noise-hiding, and **Vellum Slips** for stylus capture & app bridges) built from a **4-family composable declarative primitive graph** (`Surface × Input × Hardware × Bridge`) locked strictly to Sol:OS grayscale stationery physics (`--os-0`..`--os-1000`).
2. **Invocation Architecture — Split the *Switchboard* from the *Drafting Bench*:** We unanimously diagnosed two fatal flaws in the initial Quick Settings carousel — the **Ejection-Seat Hazard** (Page 0 app launchers sharing physical coordinates with Page 1 in-app switches) and the **Shade-Occlusion Paradox** (trying to create or tune an overlay while an opaque 660–880 dp shade hides the live app). Our **3–1 team recommendation** is a **Zero-Swipe Quick Settings Switchboard** (evict Page 0 launchers → Left pane shows *only* this app's 1–4 pinned tools + `+ Craft`) that **auto-retracts into unoccluded Live-Glass Vellum Studio** on `Tune`/`+ Craft`, paired with a **Clutched Wacom Barrel-Button Express** gesture for pen-in-hand flow.
3. **Iteration Loop — *"V1 Is Always Wrong"*:** Replace blind text chat with a **4-Channel Multimodal Co-Creation Loop** on live glass: (a) direct 120 Hz geometry handles + 4-mark Wacom spatial ink packaged with OS Accessibility bounds, (b) AI-synthesized live tactile vernier knobs whose human adjustments lock as **immutable constraints** across future AI diffs, (c) `<16 ms` Optometrist Hold-to-Compare (`v1 · v2 · v3`), and (d) 2-second Visual Ink Staging + **1-Tap Example-Based Teaching** on write actions.
4. **Organic Lifecycle & Physical-Switch Trust:** New mods default to **ephemeral ("Just for Tonight")** so the desk stays serene (`Hack → Habit → De-Personalized Recipe Card`). Pinned tools run **freeze-dried at `<16 ms` with zero LLM in the toggle path**, kernel-enforced `FLAG_NOT_TOUCHABLE` passthrough, `~300 ms` rotary-dimmer frontlight ramps, crash-proof hardware restore leases, and stroke-level local `SlipRoll` ink persistence.
5. **The Unfair Advantage — The 3-Tier OS Sovereignty Ladder:** Owning AOSP + AI + DC-1 hardware unlocks capabilities iOS, stock Android, and browser extensions can never touch — from `/system_ext` dual-frontlight control and a **System OAuth Bridge Vault** to deep AOSP `InputDispatcher` barrel-clutched stylus capture, `WindowManager` docked side margins, and `RenderEngine` RGB-to-LivePaper semantic remapping — bounded by honest real-world safety guardrails.

---

## 1. Reframing the Highest-Level Problem: From Sealed Phone Apps to *Living Vellum*

### The Structural Impedance Mismatch
Third-party Android apps (Zoom, Todoist, Kindle, Gmail, Spotify, Anki, ChatGPT) are **mass-manufactured sealed appliances** engineered for emissive RGB phones operated by thumbs in distracted five-second bursts. On a Daylight DC-1, they actively fight the hardware and the human:
- **Physical mismatch:** Zoom doesn't know DC-1's gentle reflective frontlight leaves your face dim during a 9 PM call with Coach Rachel. Todoist doesn't know you hold a 120 Hz Wacom EMR stylus and think in checklists paired with margin sketches.
- **Attention mismatch:** Generic Android apps shout with unread counters, self-view video mirrors, algorithmic feeds, and upsell banners that clash with Daylight's paper sanctuary.
- **Workflow mismatch:** Every person has situational micro-workflows no vendor will ever ship (or will bury as setting #417).

### Why Malleable Software Failed Before — And Why It Works Now
Overlay and automation tools (Tasker, Greasemonkey, Xposed, floating Accessibility widgets) remained niche tinker-boxes for 20 years for two reasons:
1. **The Authoring Tax exceeded the Annoyance Cost:** Nobody writes 400 lines of `WindowManager` + Todoist multipart upload code because their face looks dark on Tuesday night.
2. **Tinker-Box Entropy:** Floating chrome, gears, unstable scripts, and 12-slot widget dashboards turned calm computers into anxious cockpits.

**Sol:OS + AI + DC-1 Hardware resolves both.** Like an architect laying translucent **tracing paper (vellum)** over a fixed blueprint — or placing quiet physical stationery onto a desk — Sol:OS gives every unmodified third-party app an invisible, 60–120 Hz personal compositing plane above it:
- **Lamps (Optical / Environmental):** Modulate illumination, warmth, or audio contours without ever intercepting app touches (*Zoom 4-Edge Light Ring*, *Spotify Logarithmic Sleep Fade*).
- **Paper Mats (Subtractive):** Lay quiet opaque Sol:OS paper (`--os-0` / `--os-50`) over noisy regions of third-party apps to *remove* stimulus (*Zoom Hide Self-View*, *Email VIP Curtain*, *Kindle Upsell Cover*, *Anki Streak Blinder*). **Subtractive modding is an equal first-class pillar to additive modding.**
- **Vellum Slips (Stylus Capture & Cross-App Bridges):** Crisp 120 Hz Wacom EMR sheets or docked side margins that capture handwritten ink, run OCR + spatial diagram cropping, and bridge structured output cleanly into the underlying app (*Todoist Ink Checklist + Sketch Crop*, *Kindle Highlight → Anki Cloze*).

*User-Facing Vocabulary Rule:* Never call these "shims" or "widgets" in the UI. Call them **Layers / Tools** (specifically **Lamps**, **Mats**, and **Slips**), honoring Daylight's calm, tactile vocabulary (`candlelit`, `paper-like`, `plenty`).

---

## 2. Head-to-Head Comparison: Top 4 Mental Models & Invocation Surfaces

### Two Fatal Diagnoses of the Initial "Left-6 Horizontal Carousel in Quick Settings"
Before comparing alternatives, our group unanimously flagged two structural bugs in the initial *Split 6+6 QS Carousel (Page 0 Pinned Apps → Page 1 App Tools → Page 2 AI Shims)*:

1. **The Ejection-Seat Hazard:** Placing **Pinned App Launchers (Page 0)** at the exact same `(x, y)` tile coordinates as **In-App Tools (Page 1)** means an under-swiped drag during a live Zoom call causes tapping top-left to **eject you out of Rachel's call into Spotify or Todoist**. Global app-switching belongs in Home/Taskbar/`<Cmd+Tab>`, never stacked directly atop in-app controls.
2. **The Shade-Occlusion Paradox:** Pulling down an opaque `660–880 dp` Quick Settings shade covers 50–65% of the `1184 × 1584` viewport. Putting AI prompting or Light Ring tuning sliders *inside the open shade* forces you to **sculpt blind** — hiding Rachel's video feed and Todoist's task list beneath the very controls meant to adjust them.

### Comparison Matrix of the Top 4 Candidate Homes

| Mental Model & Invocation Surface | Resting Clutter (`0 px`?) | Pen-Free Speed *(Zoom on couch)* | Stylus Flow Speed *(Todoist / Kindle)* | Live App Visibility While Sculpting | Gesture Safety & Discoverability | Verdict |
|---|---|---|---|---|---|---|
| **1. Zero-Swipe Contextual Quick Settings + Auto-Retracting Vellum Studio** *(Evict Page 0 launchers; pull down → Left shows 1–4 active-app switches + `+ Craft`, Right = 6 System Hardware; `Tune`/`+ Craft` retracts shade)* | **Excellent** (`0 px`) | **Best** (1 pull → 1 tap, zero swipe, ambidextrous, next to Brightness/Warmth) | **Good** via pull-down; **Instant (`<150 ms`)** when paired with Clutched Wacom Barrel shortcut | **100% Unoccluded** (shade auto-retracts into slim bottom Sculpt Strip over live app) | **Highest.** Zero launcher collision; zero app-corner gesture clash; 100% universal muscle memory | **★ Unified Primary Recommendation** *(3–1 team vote)* |
| **2. Living Vellum Corner Peel + Stylus Barrel** *(Top-right corner peel: `<30%` drag opens floating Tray, `>35%` enters Studio; Wacom barrel switches layer)* | **Excellent** (`0 px`) | **Fast**, and even *toggling* keeps app visible underneath | **Instant** with pen barrel; moderate with finger | **100% Unoccluded** for both toggling and sculpting | **Fragile on 10.5" Android.** Collides with Kindle's top-right dog-ear bookmark, Zoom's view toggle, Android `⋮` menus, left-handed holds, and analog drag thresholds | **Preserved Trade-off / Power Option** *(Neon-1 championed; Carbon-1, Neon-2, Carbon-2 flagged collisions)* |
| **3. Living Margin (Docked Side/Bottom Gutter)** *(Side-bezel swipe → OS `WindowManager` reflows app inward to open a 240–360 dp gutter)* | **Excellent** when tucked (`0 px`) | Moderate (conflicts with Android edge-back gesture) | **Excellent** for side-by-side writing beside Todoist/Kindle without covering content | **Excellent** for side tools; poor for full-bleed overlays like Zoom Light Ring | High edge-back collision as a universal trigger, **superb as a Mod Layout Mode** | **★ First-Class Mod Geometry** (`Float` · `Full-Bleed` · `Docked Margin`), not sole invocation door |
| **4. App Lens / Persistent Floating Handle** *(Floating corner pill or X-Ray inspector overlay revealing A11y view bounds)* | **Fails Daylight ethos** (persistent visual tinnitus; palm/FAB clashes) | Fast 1-tap, at high calm-tech cost | Causes accidental palm/stylus hits | **Best** X-Ray view for debugging view-tree bindings | Visually nagging on every book/call | **Reject as primary home.** Keep **X-Ray Lens** strictly as an optional sub-toggle *inside* Vellum Studio |

### How the Winning Split-Duty Architecture Works (One Home, Two Doors)
- **Door 1 — Universal Finger Switchboard (Zero-Swipe Quick Settings):** Pull down from the top edge over any app → **Left pane immediately shows this app's 1–4 pinned tools + quiet whitespace + `+ Craft`** (no horizontal carousel, no `● ○ ○` dots, no Page 0 app launchers); **Right pane holds the 6 anchored system hardware switches** beneath Brightness & Amber Warmth. One tap toggles a tool in `<16 ms` and glides the shade shut.
- **Door 2 — Clutched Wacom Barrel-Button Express (Pen-in-Hand Flow):** Bare pen tip *always* passes cleanly to the app underneath (never breaking normal tapping or writing). Holding the **Wacom EMR barrel button** (`BUTTON_STYLUS_PRIMARY`) acts as a physical clutch: *hover + barrel click* opens a quiet compact Vellum Tray under the nib (or invokes that app's pinned primary Ink Slip like Todoist's notebook in `<150 ms`), while *barrel-hold + draw* sketches directly onto the Vellum Layer above the app.
- **Seamless Handoff to Live-Glass Vellum Studio:** Tapping **`+ Craft`** or long-pressing **`Tune`** on any tool **immediately retracts the Quick Settings shade**, revealing 92%+ of the live app beneath a faint `1 dp` `--os-200` drafting border and a slim, movable monochrome **Sculpt Strip** (`[Knobs] [Pen Mark] [Ask/Speak] [⟲ v1·v2] [Done]`).

---

## 3. The Iteration Loop Blueprint & Organic Mod Lifecycle

### Core Reality: *"V1 Is Always Wrong"*
V1 fails not because AI is dumb, but because **spatial geometry, optical comfort, and personal notation are tacit until experienced live on glass**:
- In **Zoom at 9 PM**, V1 draws a uniform `48 dp` `#FFFFFF` border at 100% paper-white. Instantly you feel the top edge needs to be 1.7× wider near the webcam, the bottom edge shouldn't crowd Mute, and 85% luminance with slight warmth (`amber ≈ 295`) feels far kinder on your eyes while keeping your face crisp for Rachel.
- In **Todoist**, V1 OCRs your ink checklist, but attaches a diagram tucked under Task #2 to Task #3 (5 px closer), misreads cursive `"Rachel"` as `"Rached"`, and leaves `"[R] ... -> Fri"` verbatim instead of `@Rachel` + `Friday`.

### The 4-Channel Native-Modality Iteration Loop (Inside Live-Glass Vellum Studio)

Route each dimension of human intent to its fastest, lowest-friction modality on DC-1:

```
┌──────────────────────────────────────────────────────────────────────────────┐
│ 1. DIRECT 120 Hz GEOMETRY & 4-MARK WACOM SPATIAL INK                         │
│    • Drag edge/frame handles directly at 120 Hz (<8 ms, zero LLM cost)       │
│    • 4-Mark Drafting Grammar: [Box: put here] [Circle: target/avoid]         │
│      [Scribble-Out ✗: mask/remove] [Arrow: route A → B]                      │
│    • Packaged as a Multimodal Spatial Diff: normalized strokes on 1184×1584  │
│      + underlying OS A11y View-Tree node IDs/bounds + 3–8 word voice/ink note│
├──────────────────────────────────────────────────────────────────────────────┤
│ 2. AI-SYNTHESIZED LIVE TACTILE KNOBS (USER-LOCKED CONSTRAINTS)               │
│    • Every mod exposes its 2–4 highest-entropy continuous parameters as      │
│      Braun-style monochrome vernier rulers on the 68 dp Sculpt Strip         │
│    • Zoom: [Frame Width] [Top Bias] [Luminance] [Soft Feather]               │
│    • Todoist: [Placement: Float|Dock Margin] [Sketch Attach Radius w/ live   │
│      120 Hz dashed tether arcs!] [Crop Padding] [Ruling]                     │
│    • HARD INVARIANT: Any knob/edge you hand-tune locks as a pinned constraint│
│      in the declarative AST — future AI prompts can NEVER overwrite it       │
├──────────────────────────────────────────────────────────────────────────────┤
│ 3. MINIMAL AST DIFFS + <16 ms OPTOMETRIST HOLD-TO-COMPARE                    │
│    • Refinements emit minimal typed patches (<400–900 ms), never scratch     │
│      rewrites — eliminating Prompt Whack-a-Mole                              │
│    • Revision pills [v1 · v2 · v3*] hot-swap in 1 VSYNC frame (<16 ms);      │
│      press-and-hold [Peek/Compare] lifts the vellum ("Better 1, or 2?")      │
├──────────────────────────────────────────────────────────────────────────────┤
│ 4. 2-SECOND VISUAL INK STAGING + 1-TAP EXAMPLE-BASED TEACHING                │
│    • Every write-action mod (Todoist tasks, Anki cards) defaults to an       │
│      in-place Visual Staging Preview backed by stroke-level local SlipRoll   │
│    • Shows transcribed tasks + dashed crop frames + tether arrows to tasks   │
│    • Drag one misrouted arrowhead to Task #2 or fix "[R] → @Rachel" → quiet  │
│      footer whisper: [Just once | Always prefer task above for under-sketch] │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Organic Lifecycle: *Hack → Habit → Community Recipe*
To defeat both **upfront creation ceremony** and **long-term junk-drawer clutter**:
1. **Stage 1 — Ephemeral Session Hack (*"Just for Tonight"*):** Conjuring a mod requires zero naming, icon picking, or slot assignment. It defaults to `scope: app_session`. When Zoom closes, Sol:OS gently restores your pre-call warmth and offers a single quiet post-call toast (never during the call): **`Night Light Ring restored warmth · [Pin to Zoom] [Done for tonight]`**. Unpinned experiments archive cleanly into *Recent History* without cluttering your desk.
2. **Stage 2 — Hardened Personal Habit (*"Freeze-Dried Switch"*):** Pinning (or reusing twice) folds away all sculpting scaffolding. The tool claims a fixed coordinate in that app's sparse switchboard (`1–4` slots max — **Blind Spatial Constancy**, never AI-shuffled!) and toggles at `<16 ms` offline. Only after repeated manual use in identical conditions (e.g., 3 evening Zoom calls under `15 lux`) may Sol:OS offer once to enable a quiet 3-second entry whisper (`Dark room · [Light Ring?]`).
3. **Stage 3 — De-Personalized *Fork-and-Feel* Recipe Cards (Solving Discovery Without Cluttering the Desk):** Keep the daily switchboard serene (**Empty Desk by Default**: 1–2 signature tools + whitespace + `+ Craft`, zero pre-filled WPM pacers or productivity timers). Place discovery *inside* `+ Craft` as a curated shelf of **Starter & Community Recipe Cards** spanning Lamps, Paper Mats, and Vellum Slips. Exporting a recipe automatically strips private entities (`"Rachel"`, OAuth tokens, handwriting lexicons), attaches a transparent **Capability Nutrition Label** (`Touches: Screen Frame + Frontlight · Network: None · Auto-restores`), and opens for recipients **with its 3 tuning knobs unlocked** so every shared recipe arrives as adaptable clay.

### Five Non-Negotiable Physical-Switch Trust Guarantees ("Rachel Call" & "Lost Sketch" Bar)
1. **Freeze-Dried Execution:** AI acts *only* at craft/refine time; daily toggling is 100% deterministic local execution in `<16 ms`, offline-capable.
2. **Kernel-Enforced Passthrough + Universal Panic Reflex:** Lamps/veils statically enforce `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`. Pressing `<Esc>`, tapping `Clear Active Tools (N)` in QS, or triggering the system cancel gesture strips all overlays and restores hardware state in `<16 ms` via an out-of-process OS watchdog.
3. **Ocular Kindness & Crash-Proof Hardware Leases:** No dark-room strobe shocks — frontlight luminance and ring opacity glide across **`280–350 ms`** (`cubic-bezier(0.22, 0.61, 0.36, 1)`) like a physical rotary dimmer. An atomic on-disk hardware snapshot guarantees full restoration (including `pokeBacklight`) across app exit, sleep cover close, or process crash.
4. **Sacred Ink (`SlipRoll`) & Honest Material Trace:** Every Wacom pen-up stroke persists locally in `<5 ms` *before* OCR or network calls — handwritten thought never evaporates. Any mod filtering notifications or masking content leaves a quiet, static physical trace (e.g., hairline mat crease or static ink dot in status bar) — zero Haunted Computer Syndrome.
5. **Constrained Craft Material (Zero Ransom-Note Drift):** AI shapes *geometry and behavior*, never colors, rogue fonts, or blinking tickers. Every tool compiles strictly into calibrated Sol:OS grayscale tokens (`--os-0`..`--os-1000`), `ABC Arizona` / `PP Editorial New`, and 60–120 Hz LivePaper physics.

---

## 4. The Unfair Advantage: What OS Ownership + AI + DC-1 Hardware Uniquely Unlock

Neither iOS (sealed sandboxes), stock Android Play Store apps ("stickers on glass" begging for scary permissions), nor browser extensions (web-only, hardware-blind) can deliver this stack.

### The 3-Tier OS Sovereignty Ladder (Pragmatic Wedge → Defensible Moat)

| Tier | Deployment Model | What It Unlocks | Honest Guardrails & Failure Boundaries |
|---|---|---|---|
| **Tier A: Sideloaded APK** *(Ship-Today Validation)* | Standard APK + `SYSTEM_ALERT_WINDOW`, `WRITE_SETTINGS`, scoped A11y | Immediate UX validation of Light Ring (`lp.screenBrightness` boost), Ink Checklist modal, Visual Staging, and 120 Hz Live-Glass Sculpting on existing DC-1 units. | Cannot write `screen_brightness_amber_rate`; requires manual permissions; cannot intercept Wacom barrel globally or reflow apps. |
| **Tier B: Sol:OS `/system_ext` Privileged App** *(v1 OS Target)* | Signed platform-blessed Sol:OS component | Silent `TaskStackListener` (`<16 ms` zero-PII app tracking, zero keyboard latency impact); native `screen_brightness_amber_rate` + `pokeBacklight` rotary ramps; zero-prompt Display-0 semantic view bounds for spatial sketching; **System OAuth / Connected Bridges Vault** (Todoist/Anki/Notion credentials stored in Android Keystore — users never paste raw API keys, with local `SlipRoll` + Android Share offline fallback); hard exclusions for banking, password managers, and auth flows. | Full-bleed overlays still composite *over* app bounds rather than resizing apps; Wacom barrel clutch limited if foreground apps consume stylus events. |
| **Tier C: Deep Sol:OS AOSP Hooks** *(v2 Category-Defining Moat)* | Native `InputDispatcher`, `WindowManager`, `SurfaceFlinger/RenderEngine`, `LightsService` | **1. `InputDispatcher` Barrel-Button Clutch:** Hardware-level split routing bare `TOOL_TYPE_STYLUS` & finger to the app while routing *barrel-clutched* stylus straight to 120 Hz front-buffer Vellum ink (`<10 ms` latency even over laggy React Native apps).<br>**2. `WindowManager` Docked Margins:** Deliberately reflow Todoist or Kindle into the left `824 px` while docking an Ink Slip cleanly in a `360 px` right gutter — zero occlusion.<br>**3. `RenderEngine` Chroma-to-LivePaper Shaders:** Zero-copy 120 Hz semantic remapping converting Todoist priority colors or Calendar color blocks into distinct 8-bit grayscale luminance + subtle hatching *before* monochrome output.<br>**4. IBinder-Atomic `LightsService` Transactions:** Kernel-enforced frontlight leases impossible to leak even on `SIGKILL`. | **Hard Engineering Boundaries (From Peer Audit):**<br>• *Never* hijack unclutched bare pen taps.<br>• *Never* continuously resize Zoom's window mid-call via `WindowManager` (triggers `onConfigurationChanged` reloads/video drops) — keep full-bleed `Lamp` frames zero-reflow `FLAG_NOT_TOUCHABLE` with safe-zone cutouts; reserve `WindowManager` reflow for deliberate **Docked Margins**.<br>• *Reject* closed-loop Camera-AE frontlight auto-metering (Camera2 lock contention with Zoom + brightness pumping + creepy optics) — use deterministic vernier knobs + ambient lux entry whisper only.<br>• *Never* silently AI-guess broken write/click anchors after an app update — pause and offer a 2-second **1-Stroke Wacom Re-Anchor** (*"App updated — circle where this button moved"*). |

### Architectural Fusion: Composable Primitive Graph Locked to Stationery Materials
To prevent hitting a malleability wall without descending into fragile AI codegen:
- **Decompose** monolithic presets (`light_ring`, `ink_checklist_modal`) into a **4-Family Declarative Composable Primitive Graph**:
  - `Surface` (`InsetFrame`, `PaperMat`, `RuledInkSheet`, `DockedMargin`, `ChromaRemap`, `MarginStrip`)
  - `Input` (`TouchPassthrough`, `BarrelClutchInk`, `KeyRemap`, `EdgeSlide`)
  - `Hardware` (`FrontlightLease`, `WarmthRamp`, `AudioFade`, `VipEnvelope`)
  - `Bridge` (`OcrPipeline`, `SpatialTetherMatcher`, `OAuthBridge`, `ShareIntent`, `SlipRollOutbox`)
- **Lock aesthetics** strictly to Sol:OS Stationery Material tokens so composition yields expressive behavioral freedom with zero visual ransom-note drift, deterministic pinned-knob AST diffs, and `<16 ms` freeze-dried execution.

---

## 5. Unresolved Product Tensions (Preserved Explicitly for Anjan)

Where Neon and Carbon held genuine, high-leverage philosophical disagreements, we intentionally preserved the tension rather than papering over it:

1. **Zero-Swipe Quick Settings vs. Top-Right Corner Peel (`Carbon-1 / Neon-2 / Carbon-2` vs. `Neon-1`):**
   - *Majority view (3–1):* Evict Page 0 launchers from Quick Settings so top pull-down immediately shows 1–4 active-app tools (ambidextrous, zero app-corner conflicts, sits right next to Brightness/Warmth) and auto-retracts into Vellum Studio on `Tune`/`+ Craft`.
   - *Neon-1's preserved minority challenge:* Even for *toggling*, pulling down a top shade momentarily covers the app. A spatial Corner Peel + Wacom Barrel model keeps the app visible 100% of the time if edge-collision ergonomics can be solved cleanly on DC-1 hardware.
2. **Expressive Ceiling — Strict Declarative Primitives vs. Bounded Sandboxed Custom Logic (`Carbon-1 / Carbon-2` vs. `Neon-2`):**
   - *Carbon caution:* Imperative LLM-generated JS/WASM breaks mathematically pinned user-knob AST diffs, invites Prompt Whack-a-Mole, and risks Haunted Computer background timers (e.g., an Anki timer auto-tagging cards while you peacefully gaze out the window).
   - *Neon-2 challenge:* Pure declarative graphs still hit a ceiling on long-tail personal inventions (a bespoke Anki hesitation sparkline, a guitar chord transposer over Spotify). Open bet: should v2 permit an opt-in **Bounded-Card `MicroApplet` Sandbox** strictly confined inside a single non-fullscreen paper card (zero full-screen touch or hardware leases, human-triggered writes only)?
3. **Empty Desk Minimalism vs. Day-1 Discovery & "Aha!" Density (`Carbon-1` vs. `Neon-2 / Carbon-2`):**
   - All agree on killing anxious productivity dashboards (WPM pacers, inbox countdowns) and keeping the daily switchboard sparse (`1–2` signature tools + whitespace). The remaining calibration is **how warm vs. austere** `+ Craft` should feel: should a new user immediately see 3 tempting *Fork-and-Feel Starter Recipes* per app when they tap `+ Craft`, or start from a quiet blank prompt/canvas?
4. **Tier-B `/system_ext` Pragmatism vs. Tier-C Deep AOSP Investment (`Ship-Today` vs. `Moat-First`):**
   - How much of v1 should be designed around Tier-B `/system_ext` capabilities that ship fast across existing Sol:OS builds vs. gating core hero flows on Tier-C AOSP changes (`InputDispatcher` barrel-clutching, `WindowManager` docked margins, `RenderEngine` chroma-to-grayscale shaders)?
5. **Strict Silence vs. Earned Ambient Whispers (`Carbon-1` vs. `Carbon-2`):**
   - When you open Zoom at 9 PM in an `8 lux` room after manually using Light Ring three evenings in a row, should Sol:OS stay **100% silent** (never initiating, purely reactive like physical paper) or offer an **earned, opt-in 3-second whisper** (`Dark room · [Light Ring?]`)?

---

## 6. Curated Top 7 Follow-Up Questions for Anjan

These seven sharp decisions will unlock the exact v1 product spec and AOSP roadmap:

1. **Evict Pinned Apps for a Zero-Swipe Switchboard — Plus Wacom Barrel Clutch?**  
   Are you willing to remove Page 0 Pinned App launchers from Quick Settings so pulling down shows **this app's 1–4 tools immediately with zero horizontal swipe** (eliminating accidental mid-call app ejection) and **auto-retracts into unoccluded Live-Glass Vellum Studio** whenever you tap `+ Craft` or `Tune` — paired with holding the **Wacom barrel button** as a pen-in-hand express clutch? *(Or do you want a non-shade trigger like Corner Peel even for toggling?)*
2. **Empty Desk & Subtractive "Paper Mats" vs. Pre-Stocked Grids?**  
   When opening an app for the first time, should the contextual switchboard feel **serene and sparse** (1–2 signature Daylight tools like *Light Ring* or *Ink Slip* + ephemeral *"Just for Tonight"* session mods + treating **subtractive Paper Mats** that hide distracting feeds/self-views/badges as equal to additive tools), with richer Starter Recipes tucked quietly *inside* `+ Craft` — or do you want 6 pre-populated widgets per app out of the box?
3. **AOSP Sovereignty Horizon — Tier B `/system_ext` First, or Commit to Tier C Deep AOSP Now?**  
   Should v1 target **Tier B `/system_ext`** (instant frontlight/amber control, silent app tracking, Display-0 spatial bounds, System OAuth Bridge Vault — fast to ship) while staging **Tier C Deep AOSP** (`InputDispatcher` barrel-clutched Stylus-Everywhere, `WindowManager` Docked Side Margins that reflow Todoist/Kindle, `RenderEngine` RGB-to-LivePaper semantic hatching) for v2 — or are Docked Margins and Barrel-Clutched Stylus non-negotiable Day-1 pillars?
4. **Expressive Ceiling — Declarative Stationery Graph vs. Bounded Custom-Logic Cards?**  
   Should Sol:OS keep AI mods strictly inside a **4-family composable declarative primitive graph** (`Surface × Input × Hardware × Bridge`, locked to Sol:OS grayscale physics — guaranteeing mathematically pinned knob diffs, `<16 ms` toggles, and zero regressions), or also invest in a **bounded-card sandboxed micro-logic runtime** so power users can invent arbitrary stateful mini-tools (like a chord transposer or custom tracker)?
5. **Write-Action Trust — 2-Second Visual Staging + Teaching vs. Instant Zero-Click Send?**  
   For tools that mutate external apps (Todoist Ink-to-Tasks + Closest-Sketch Attachment, Kindle → Anki), should a **2-second in-place Visual Staging Preview** (showing `[Task] ◂── [Cropped Sketch]` tether lines where dragging one misrouted arrow both fixes the task *and* offers a 1-tap rule-learning whisper) be the default until marked "Trusted", or do you prefer instant commit with an Undo toast?
6. **Third-Party App Surgery & Credential Boundary:**  
   How bold should Sol:OS be with third-party apps that lack public APIs? Are you comfortable combining a **System OAuth Bridge Vault** (for API-friendly apps like Todoist/Notion) with privileged **visual masking / Paper Mats and Accessibility-anchored bridges** on consumer apps — while hard-excluding sensitive categories (banking, password managers, auth, DRM) at the OS level and requiring 1-stroke Wacom re-anchoring whenever an app update breaks a write target?
7. **Strict Silence vs. Earned Ambient Whispers & Community Recipes:**  
   Two soul-of-Daylight choices: (a) After using Zoom's Light Ring three dark evenings in a row, should Sol:OS remain **strictly silent** or offer an opt-in **earned 3-second whisper** (`Dark room · [Light Ring?]`)? And (b) how early do you want **De-Personalized Fork-and-Feel Recipe Cards** so Daylight owners can share perfected mods (like *"Evening Zoom Face-Fill"* or *"Todoist Ink Margin"*) that arrive with their 3 tuning knobs unlocked?
