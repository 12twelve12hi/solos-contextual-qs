# Product Thinking Memo 1: Living Vellum & Spatial Co-Authoring on Glass
**Author:** Thinker 1 (`think-neon-1` — Interaction & Spatial Direct-Manipulation Product Thinker)  
**Target Platform:** Daylight Computer (DC1) · Sol:OS (60–120Hz LivePaper Reflective LCD, 8-bit Grayscale, Amber/White Frontlight, Wacom EMR Stylus)  
**Stage:** Stage 1 Independent First-Principles Memo  

---

## 1. Reframing the Highest-Level User Intent: From "App Shortcuts" to *Living Vellum*

When a user says *"I want to modify third-party apps when there's friction... overlay little modals or widgets... tell an AI what I want and iterate with knobs or my stylus,"* it is tempting to compress that into a **Quick Settings launcher problem** ("give me a shelf of contextual shortcuts per app").

That framing is too small by an order of magnitude.

### What Is Actually Broken
Third-party apps (Zoom, Todoist, Kindle, Spotify, Gmail, Anki) are **frozen, mass-market artifacts designed for glossy color phones and thumb taps**. When they run on a Daylight DC1—with a sunlit 60–120Hz monochrome reflective display, an amber frontlight, and a precision Wacom EMR stylus—there is a constant **ergonomic and contextual impedance mismatch**:
- **Hardware mismatch:** Zoom doesn't know the DC1's gentle reflective frontlight leaves your face dim on a 9pm call. Todoist doesn't know you have a zero-latency Wacom pen in your hand and think in sketches + checklists.
- **Attention mismatch:** Generic Android apps shout with badges, crowded chrome, and cramped touch targets that clash with Daylight's calm paper ethos.
- **Workflow mismatch:** Every user has idiosyncratic micro-workflows that no third-party developer will ever prioritize for 1% of their user base.

### The Real Reframing: *Personal Software Compositing via Living Vellum*
Think of how an architect works over a printed blueprint, or how an animator works over a background plate: they lay a sheet of **translucent drafting vellum (or clear acetate)** directly over the fixed drawing. They don't need the source files of the blueprint to tape a clip-on light to the frame, mask out visual noise, attach a lined margin pad, or annotate corrections with a pencil.

On Sol:OS, **every third-party app should live underneath an invisible, OS-owned Vellum Layer**—a zero-latency 60–120Hz glass plane where personal AI-synthesized micro-tools can:
1. **Illuminate or Veil** (pure compositing + hardware actuation — e.g., Zoom 4-edge Light Ring coupled to DC1's frontlight, distraction masks, focus dimmers).
2. **Bridge Input & Intent** (modality adapters — e.g., Todoist handwritten checklist + diagram notebook that OCRs tasks and attaches cropped sketches via Todoist's API/Intent).
3. **Reshape the Frame** (OS-level spatial layout — e.g., docking a stylus scratchpad into a reflowed side margin beside Kindle or Anki, rather than blindly covering the app).

### Why AI + Spatial Direct Manipulation Uniquely Unlock This Now
Overlay utilities (Tasker, Greasemonkey, Android floating widgets) have existed for 15 years and remained niche power-user toys for one reason: **the authoring and tuning tax was brutal.**

AI collapses the *first-draft cost* to five seconds—**but pure chat is a terrible interface for spatial geometry, feel, and thresholds.** Trying to tell a chatbot *"make the top bar of the light ring 15% thinner so it doesn't cover Zoom's participant strip, soften the inner edge a bit, and make sure diagrams within an inch of a bullet attach to that bullet"* is slow, fragile, and exasperating.

Conversely:
- **Language** is extraordinary at *semantic intent* ("OCR these bullets into Todoist and attach nearby sketches").
- **The Wacom Stylus** is extraordinary at *spatial intent* ("put it *here*, avoid *this* button, link *this* sketch to *that* line").
- **Tactile Live Knobs** are extraordinary at *continuous tuning* (ring thickness, frontlight intensity, crop padding, proximity radius at 120fps).

**Core Thesis:** The breakthrough interface is not "an AI widget generator inside Quick Settings." It is **Spatial Co-Authoring on Glass**: an OS-native **Vellum Layer** where *words* define what a mod does, *the stylus* defines where it lives and what it touches, and *AI-generated knobs* tune how it feels—live over the running app.

---

## 2. Mental Models & Invocation Surfaces: Head-to-Head Evaluation

Any universal home for contextual app mods must solve **two opposing moments** simultaneously:
- **Moment A — Everyday Use (Toggle / Invoke):** Sub-second muscle memory, identical physical location across every app, **zero persistent visual clutter** when idle.
- **Moment B — Creation & Iteration (Sculpt / Refine):** Must keep the **underlying app fully visible and live** so you can point at friction, draw bounds, and watch parameter adjustments happen in real time.

### Comparing 4 Candidate Mental Models

| Mental Model & Invocation | Core Metaphor | Everyday Toggle (Moment A) | Live Iteration (Moment B) | Sol:OS Calmness | Best Fit |
|---|---|---|---|---|---|
| **1. Contextual Quick Settings** *(Top-edge pull-down → Left-6 shelf)* | **Switchboard / Dashboard** | **Excellent** for finger-first binary switches (zero idle chrome, universal muscle memory, sits right next to Brightness/Warmth). | **Weak.** The shade pulls an opaque curtain *over* the app, breaking spatial reference. You cannot circle a Zoom button or watch a light ring illuminate your face while hidden behind a modal shade. Awkward with stylus in hand. | **High** (100% hidden until pulled). | Ambient/hardware toggles (e.g., Zoom Light Ring next to Brightness). |
| **2. Living Vellum** *(Top/Bottom-Right Corner Peel + Wacom Stylus Barrel Click)* | **Translucent Drafting Sheet laid over every app** | **Excellent.** Short corner peel (finger) or barrel tap (pen) lifts a minimal floating **Vellum Tray** (<15% of screen) showing this app's 3–6 mods—without hiding the app. | **Best-in-Class.** Full peel or barrel-hold enters **Vellum Studio** directly over the live app: draw boxes/circles with stylus, drag edges at 120Hz, turn live knobs while watching the real app respond underneath. | **High** (zero idle chrome; feels like lifting paper). | **Primary universal home** for all contextual overlays, modals, and sculpting. |
| **3. Living Margin** *(Side-bezel swipe → OS reflows app to open a docked gutter)* | **Book Margin / Drafting Desk Rail** | **Good** for persistent companions (Todoist pad, Kindle margin notes, Anki scratchpad), clunky for full-bleed overlays like Zoom Light Ring. | **Good** for docked tools; awkward for targeting elements inside the full-screen app. | **Medium-High** (quiet when tucked, structured when open). | **Layout mode** a mod can adopt (`Float` / `Full-Bleed` / `Docked Margin`), powered by OS WindowManager reflow. |
| **4. App Lens** *(X-Ray inspector overlay revealing view bounds & hooks)* | **Architect's Loupe / X-Ray Glass** | **Poor.** Too heavy and technical for turning on a ring light during a call. | **Very Strong** for debugging why an overlay missed a button or binding to an app's UI tree. | **Low** if exposed as primary UX. | **Sub-mode inside Vellum Studio** ("X-Ray" toggle when targeting underlying UI). |

### Strongest Proposal: **Living Vellum** (with Quick Settings as an Ambient Pin-Through)

Instead of forcing one surface to do incompatible jobs, separate **where mods live and are sculpted** from **ambient hardware switches**:

1. **Primary Universal Home — The Vellum Peel (Finger) & Barrel Click (Stylus):**
   - **Zero Idle Chrome:** When no mod is active, the screen is 100% pure app on calm LivePaper. No floating chat-head bubbles, no sticky side tabs cluttering Kindle or Zoom.
   - **Two Native Gestures, One Spatial Mental Model:**
     - **Finger (No pen in hand):** A silky 120Hz **Corner Peel** from the **top-right bezel corner** (distinct from top-center Quick Settings pull-down and left/right Android back-edge swipes).
       - *Quick flick / tap-peel (<30% drag):* Snaps open the **Vellum Tray**—a compact, monochrome paper capsule anchored near the corner (`--os-0` surface, `1.5dp` `--os-900` frame) listing the current app's contextual mods (`Light Ring`, `Mute Guard`, etc.) + a single `Sculpt / + New` button. Tap outside or peel back to dismiss in `110ms`.
       - *Deep peel (>35% drag):* Smoothly pulls translucent drafting gridlines across the active app and enters **Vellum Studio (Sculpt Mode)** directly on glass.
     - **Wacom EMR Stylus (Pen in hand):** Because DC1 owns the OS input pipeline, the **stylus barrel button** becomes the universal *Layer Switch*:
       - *Normal pen tip:* interacts with the app underneath (or writes inside an open Vellum notepad).
       - *Hold barrel button + touch/draw anywhere:* instantaneously engages **Vellum Layer**—drawing *above* the app rather than *in* it! (And a quick *hover + barrel click* opens the compact Vellum Tray right under the pen tip—zero arm travel across the 10.5" tablet.)
2. **Optional Pin-Through to Quick Settings:**
   - Any mod flagged as **Ambient / Hardware** (like Zoom's *Light Ring*, or a global *Reading Focus Veil*) can optionally appear as a contextual tile in the **Contextual Quick Settings Left-6 shelf** right beside Brightness & Amber Warmth. When you reach for lighting controls at 9pm, Zoom's Light Ring is right there; when you want to build, position, or refine *any* mod, you stay on the glass in Vellum.
3. **Three First-Class Mod Geometries (OS-Unlocked):**
   - **Frame / Veil** (full-bleed `1184×1584`, touch-passthrough except explicit controls — *Zoom Light Ring*).
   - **Floating Sheet / Modal** (draggable paper card/drawer over app — *Quick Calculator, Scratchpad*).
   - **Docked Margin** (OS WindowManager gently reflows the underlying app inward at 60–120Hz to open a crisp 240–360dp side or bottom gutter — *Todoist Ink Notepad, Kindle Marginalia*).

---

## 3. The Iteration Interface: Sculpting an AI Mod When v1 Is Wrong

Most AI software tools trap users in the **Blind Chat Loop**: describe a visual/behavioral problem in prose → wait 15 seconds → hope the LLM didn't break what already worked → repeat.

On Daylight DC1 (120Hz monochrome LivePaper + Wacom EMR stylus), we can replace the Blind Chat Loop with a **Three-Channel Direct-Manipulation Iteration Loop** inside **Vellum Studio**:

```
   ┌──────────────────────────────────────────────────────────────┐
   │  CHANNEL 1: DIRECT GEOMETRY & SPATIAL INK (Wacom Stylus)     │
   │  • Drag frame/edge handles directly at 120Hz (0ms, no LLM)   │
   │  • Circle / Box / Arrow / Scribble-Out + brief voice/ink     │
   │    note → sends Spatial Diff + OS A11y View Bounds to AI     │
   ├──────────────────────────────────────────────────────────────┤
   │  CHANNEL 2: AI-SYNTHESIZED LIVE KNOBS (Parametric Tuning)    │
   │  • Every mod declares 2–5 typed live parameters (vernier     │
   │    rulers, toggles, swatches) rendered in a slim drafting    │
   │    rail while the mod stays 100% live on screen              │
   ├──────────────────────────────────────────────────────────────┤
   │  CHANNEL 3: SAFE REVISIONING & DRY-RUN SANDBOX               │
   │  • Revision filmstrip (v1 · v2 · v3*) with instant 120Hz     │
   │    hot-swap + press-and-hold "Peek Before" (lift vellum)     │
   │  • Side-effecting mods (Todoist writes) default to Dry-Run   │
   │    Preview with live spatial overlays until verified         │
   └──────────────────────────────────────────────────────────────┘
```

### Channel 1: Spatial Stylus Markup ("Point & Draw, Don't Write Essays")
In **Vellum Studio**, the live app and live mod remain visible beneath a crisp monochrome drafting overlay (hairline `--os-300` registration marks; ink strokes in `--os-1000` with dashed callout leaders so everything pops cleanly on 8-bit grayscale).

1. **Zero-AI Direct Geometry Handles:** Every active mod exposes subtle corner/edge drafting handles while in Sculpt Mode. Want the Zoom Light Ring's top bar thinner or the Todoist notepad docked to the right half? **Just drag it with your pen or finger at 120fps.** Direct manipulation commits straight to the mod's layout parameters—zero LLM round-trip, zero risk of hallucinated regressions.
2. **A 4-Mark Drafting Grammar for Semantic AI Edits:** When you need to change *behavior or structure* (not just bounds), mark directly on top of the running app + mod and attach a 3–8 word voice or handwritten note:
   - **Draw a Box:** *"Put it here"* / *"Keep the light ring outside this zone."*
   - **Circle an Element:** *"Don't block this button"* / *"Match this font size."*
   - **Scribble-Out (zig-zag):** *"Remove this header / button."*
   - **Draw an Arrow:** *"Crop sketches near a bullet like this → attach to that task."*
3. **Why OS Ownership Makes Spatial Markup Uncanny:** When you circle Zoom's mute button or a clipped Todoist diagram, Sol:OS doesn't just send a flat screenshot to the model. It packages a **Multimodal Spatial Diff**:
   - Normalized stroke geometry on `1184×1584`
   - The exact underlying **Android Accessibility / View-Tree node IDs and bounding rects** intersected by your ink (e.g., `us.zoom.videomeetings:id/btnMute`)
   - Your short voice/handwritten instruction
   - The mod's current declarative spec & parameter schema.
   
   Two pen strokes + five words outperform three paragraphs of text chat.

### Channel 2: AI-Synthesized Tactile Knobs (Continuous Feel Without Re-Prompting)
**Design Rule:** *The AI never emits a frozen blob of UI; it emits a **parametric instrument** with 2–5 typed Live Knobs.*

When you tap **Tune** (or select a mod in Vellum Studio), a razor-thin **Drafting Rail** (`68dp` tall, anchored along the bottom edge so ~90% of the screen stays unobstructed) reveals tactile monochrome controls styled like a Braun caliper / architectural scale (`--os-0` paper strip, `--os-900` vernier ticks, high-contrast `--os-1000` needle, silky 120Hz scrubbing with finger or Wacom pen tip):

- **Zoom Light Ring — Auto-Generated Knobs:**
  1. `Frame Width` — Continuous vernier scrub (`16dp` ↔ `140dp`), live 120Hz resize.
  2. `Frontlight Boost` — Perceptual log dial synced directly to DC1 `SCREEN_BRIGHTNESS` (shows live face illumination in Zoom's self-view; restores prior amber level on toggle-off).
  3. `Inner Edge` — Segmented pills: `Crisp` · `Soft Feather` · `Corner Arch`.
  4. `Safe Zones` — Toggle chips: `Clear Top Bar` · `Clear Bottom Controls`.
- **Todoist Stylus Notebook — Auto-Generated Knobs:**
  1. `Placement` — `Float` · `Bottom Sheet` · `Dock Right Margin` (triggers live OS app reflow!).
  2. `Sketch Attach Radius` — Continuous dial (`20dp` ↔ `180dp`). As you scrub this knob with your pen, **faint dashed tether arcs** animate live at 120Hz between your handwritten diagrams and the nearest parsed checklist line—making an invisible AI heuristic *visibly tangible*!
  3. `Crop Padding` — Continuous dial updating the dashed crop rectangle around your sketch in real time.
  4. `Ruling` — `Blank` · `Lined` · `Dot Grid`.

**Bonus AI Pattern — "Promote to Knob":** Anytime you verbally ask for a tweak twice (*"a little softer"*, *"slightly wider"*), the system offers a one-tap chip: `+ Pin 'Feather Width' as a knob`. Conversely, you can long-press any knob to hide it once dialed in.

### Channel 3: Instant Version Filmstrip, "Lift the Vellum" A/B Peek, & Dry-Run Sandbox
Iteration only feels playful when **undoing is instantaneous and mistakes have zero blast radius**:
- **Revision Pills (`v1 · v2 · v3*`):** Live in the top-left of Vellum Studio. Tapping any prior version hot-swaps the mod at 120Hz in `<16ms`—compare v2 vs. v3 instantaneously without re-generating.
- **Press-and-Hold "Peek / Lift Vellum" (`Compare`):** Holding the `Peek` pill (or holding two fingers on the canvas) smoothly fades out the new version to reveal `v_prev` (or the raw unmodified app underneath)—just like lifting tracing paper off a blueprint to check alignment. Release to snap back.
- **Dry-Run Preview for Mutating Mods (The Todoist Problem):** When sculpting any mod that writes to an external service or triggers app actions (creating Todoist tasks, sending emails, clicking UI buttons), Vellum Studio automatically enters **Dry-Run Mode**:
  - You handwrite 3 tasks + draw a quick diagram on your new Todoist pad.
  - Instead of spamming your real Todoist inbox with half-baked v1 test data, a live monochrome **Parsed Preview Strip** shows the 3 extracted task strings, the cropped diagram thumbnails, and dashed lines mapping each sketch to its target task.
  - Notice the crop cut off your diagram's label? Circle the missed label with your pen → *"include labels just outside the box"* → watch the cropped thumbnail re-render in 3 seconds → scrub `Sketch Attach Radius` → hit **Commit to Todoist (3 tasks)** once verified!

---

## 4. End-to-End Concrete Sanity Check

### Grounding Example A: Zoom 4-Edge Light Ring
1. **Trigger:** Mid-call at 9:30pm, Rachel says your face is dark. You **deep-peel the top-right corner** (or hold the stylus barrel button and trace a rough rectangle around the screen border) and say: *"Bright white ring light around all 4 edges, boost frontlight, don't cover Zoom's mute bar."*
2. **Live v1 (~4s):** A `#FFFFFF` touch-passthrough frame fades in at 120Hz while DC1 boosts white frontlight. You see yourself brighten immediately in Zoom's preview.
3. **Sculpt (5 seconds):** Drag the bottom inner edge handle upward at 120Hz to clear Zoom's toolbar; scrub the `Frontlight Boost` vernier knob down to 75% so it's comfortable on your eyes; switch `Inner Edge` to `Soft Feather`. Tap `Done`.
4. **Next Call:** Quick corner flick (or tap the pinned `Light Ring` tile in Quick Settings right next to Brightness) → instant on. Hang up Zoom → Sol:OS detects Zoom leaving foreground/call and gently restores your warm amber frontlight.

### Grounding Example B: Todoist Ink-to-Task + Diagram Cropper
1. **Trigger:** Open Todoist with Wacom stylus. Hold **barrel button**, sketch a vertical box on the right half of the screen, and say: *"Lined notepad here where I handwrite checkboxes + sketches; OCR into Todoist tasks and crop any nearby sketch onto the closest task."*
2. **Live v1 in Dry-Run:** Sol:OS reflows Todoist into the left half (`Dock Right Margin`) and opens your lined paper sheet on the right. You jot 3 tasks + a small wireframe next to task #2. Live dashed tether lines show the wireframe snapping to task #2.
3. **Sculpt:** The crop is too tight—scrub `Crop Padding` knob out by `+16dp` and watch the dashed box expand smoothly at 120Hz. Circle a small arrow the crop missed and write *"merge arrows touching a sketch"*. Check `v2` preview, tap `Keep`, tap `Send 3 Tasks`.
4. **Next Week:** Open Todoist → quick hover + barrel click → tap `Ink Tasks` → write, sketch, commit.

---

## 5. Five Sharp Follow-Up Questions for Anjan

1. **Zero Idle Chrome vs. Whisper-Thin Contextual Cue:** When you open an app (like Zoom or Todoist) that *already has* personal mods built for it, should the screen stay **100% visually untouched** until you perform the universal gesture (Corner Peel / Quick Settings / Barrel Click), or would a subtle 2dp bezel-edge tick mark (signaling *"you have 2 mods for this app"*) help you remember they exist without violating Daylight's calm paper aesthetic?
2. **Stylus-First vs. Finger-First Balance:** When you imagine hitting third-party app friction on DC1, what percentage of the time is the Wacom stylus already in your hand vs. fingers-only (or keyboard)? Should the stylus barrel button be a *core pillar* of entering Vellum/Sculpt mode, or strictly a bonus shortcut alongside an equally effortless finger-only gesture?
3. **Glass Overlays vs. Deep App Surgery / API Bridges:** There is a steep reliability cliff between *pure composited overlays & hardware control* (Zoom Light Ring — zero breakage risk, works on every app) and *deep bridges that write data or hide internal views* (Todoist API/OAuth + OCR + attachments, or hiding UI inside Gmail). Where should Sol:OS place its primary bet first—**magical, zero-breakage visual/input companions & reflowed margins**, or **full bi-directional app modification & data bridging** even when it requires per-app credentials or accessibility fragility?
4. **Live-On-Canvas Sculpting vs. Safe Freeze-Frame:** If you're tweaking a mod *during* a live Zoom call or over a live inbox, do you want **live pass-through reality** (so you see your face brighten as you turn the knob), or should Sculpt Mode optionally offer a **one-tap Freeze-Frame** so accidental stylus marks never accidentally hang up a call or archive an email?
5. **Disposable Sticky Notes vs. Curated Permanent Tools:** Do you envision yourself conjuring **ephemeral 10-minute mods** (like slapping a quick tally counter or reading ruler onto an app for one session and tossing it), or curating a **small, refined shelf of 2–5 permanent "house tools" per app** that you polish over weeks (and potentially share with other Daylight owners)?
