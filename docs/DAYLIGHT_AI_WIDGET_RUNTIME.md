# Daylight AI Widget Runtime — Sol:OS Shim Forge Architecture

> **Canonical IR Schemas:** [`spec/solshim-v1.schema.json`](../spec/solshim-v1.schema.json) (`schemaVersion: "solshim/1.0"`) · **[`spec/solshim-v2.schema.json`](../spec/solshim-v2.schema.json) (`schemaVersion: "solshim/2.0"` — Universal Third-Party App I/O & Transformation Layer)**  
> **Product Thesis Companion:** [`docs/product-thinking/TEAM_PRODUCT_THESIS.md`](./product-thinking/TEAM_PRODUCT_THESIS.md)  
> **Hardware Target:** Daylight Computer DC1 — LivePaper Reflective/Transflective LCD (`1184 × 1584` active logical viewport, 60–120 Hz fluid refresh, 8-bit 256-level grayscale, dual paper-white + pure-amber frontlight `256..511`, Wacom EMR stylus with barrel button). **Zero E-Ink / EPD assumptions.**  
> **OS Home:** Sol:OS Contextual Quick Settings (calm Switchboard + auto-retracting Live-Glass Vellum Sculpt Strip) and Clutched Wacom Barrel-Button Express.

---

## 1. Architectural Thesis: *Living Vellum* Over Unmodified 3rd-Party Apps

Third-party Android apps — Zoom, Todoist, Kindle, Spotify, Anki, Gmail, Google Calendar, ChatGPT — were built for emissive RGB phones operated by thumbs. They ignore the Daylight DC1's three signature physical affordances:

1. **Reflective LivePaper Display + Dual Frontlight (Hero Test #1 — Zoom Light Ring):** At night in a dim room, a reflective LCD keeps eyes serene instead of blasting harsh blue glare. During an evening Zoom call with Coach Rachel, however, the front camera sees mostly shadow. **Sol:OS Shim Forge synthesizes an asymmetric, touch-transparent `#FFFFFF` Arch Light Ring with a gentle `300 ms` rotary-dimmer ramp and crash-proof frontlight lease in `<1 second`.**
2. **Wacom EMR Paper-First Stylus (Hero Test #2 — Todoist Ink Checklist + Spatial Diagram Attachment):** Writing a quick list and sketching a bracket or flowchart with a 120 Hz EMR pen is dramatically faster than mobile form entry. **Sol:OS Shim Forge layers a ruled Vellum Slip over Todoist, persists every stroke locally in `<5 ms` (`SlipRoll`), segments handwritten rows from sketches, runs OCR, crops each sketch to grayscale PNG, shows a 2-second Visual Staging Preview with draggable proximity tethers, and dispatches tasks + image attachments via Todoist's `/api/v1` API or System OAuth Bridge Vault.**
3. **Calm Monochrome Focus & Subtractive Paper Mats:** Sealed third-party apps shout with unread badges, self-view mirrors, upsells, and noisy feeds. Sol:OS treats **Subtractive Paper Mats** (laying quiet `--os-0` / `--os-50` paper rectangles over noisy app chrome) as an equal first-class pillar alongside **Lamps** (optical/ambient) and **Vellum Slips** (stylus capture & app bridges).

---

## 2. The 7 Android / Sol:OS Affordance Primitives & 4-Plane Composable Graph

Daylight AI never patches APKs or requires vendor SDKs. Instead, the Sol:OS Shim Runtime exposes **7 sandboxed OS primitives** organized into a **4-Plane Composable Declarative Graph (`surfaces[] × input × hardware × bridges[]`)** locked strictly to Sol:OS grayscale stationery physics (`--os-0`..`--os-1000`):

- **Why a 4-Plane Composable Graph beats closed presets:** Rather than limiting users to 7 mutually-exclusive monoliths, `.solshim/1.0` supports stackable `surfaces[]` (backwards-compatible with singular `ui`), allowing one coherent layer (e.g., *"Rachel Night Call"*) to compose an asymmetric **Top-Biased Arch Light Ring** + a **Hide Self-View Subtractive Paper Mat** + a **45m Call Pace Pill** while keeping deterministic AST diffs and `<16 ms` freeze-dried execution.

| # | Affordance Primitive | Capability IDs | Underlying Android / DC1 Mechanism | Example Superpowers |
|---|---|---|---|---|
| **1** | **Window Overlay, Subtractive Paper Mats & Surface Layering** | `overlay.draw` | `WindowManager` `TYPE_APPLICATION_OVERLAY` / `TYPE_ACCESSIBILITY_OVERLAY`, `FLAG_NOT_TOUCHABLE \| FLAG_NOT_FOCUSABLE` (100% passthrough) vs `FLAG_NOT_TOUCH_MODAL` (interactive pills/drawers), `boundsDp` / `chromeAnchor` Paper Mats, native Skia/HWUI on `1184 × 1584` OVR viewport at 60–120 Hz | Zoom Arch Light Ring (`archCutoutDp`), Subtractive Paper Mats (Hide Self-View, Feed Blinder, Top/Bottom Chrome Veil), Reading Ruler, Pomodoro Pill |
| **2** | **DC1 LivePaper Optical & Frontlight Control** | `display.brightness_override`, `display.frontlight_warmth` | Non-destructive per-window `LayoutParams.screenBrightness` (`0f..1f`, kernel-reverted on process death!), perceptual log dial (`raw = 153^p`, skip dead rung `2`), DC1 `screen_brightness_amber_rate` (`256` white ↔ `511` amber) + mandatory `pokeBacklight` on both write & restore, `~300 ms` rotary-dimmer `ValueAnimator` ramp | Night Face-Fill White Boost (`amber=256`, `300 ms` gentle ramp), Kindle Candlelit Warm Mode (`amber=480`) |
| **3** | **Wacom EMR Stylus Capture & Spatial Vision/OCR** | `stylus.emr_capture`, `ocr.ink_extract` | `MotionEvent.TOOL_TYPE_STYLUS`, `TOOL_TYPE_ERASER`, barrel-clutch erase, stylus-priority palm rejection, `<5 ms` local `SlipRoll` persistence, row-protected `StrokeClassifier`, `SpatialDiagramMatcher` (weighted bbox proximity + parent-above affinity), off-main-thread `OcrPipeline` (`LocalHeuristic` / on-device ML Kit / opt-in Gemini Vision) | Todoist Ink Checklist + Closest-Task Diagram PNG Attachment, Anki Hand-Drawn Recall Scratchpad |
| **4** | **Scoped Accessibility Node Read & Semantic Action** | `accessibility.node_read`, `accessibility.action_dispatch` | Zero-PII Display-0 `AccessibilityService` (`event.getDisplayId() == DEFAULT_DISPLAY`) with **strict ban** on `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` & `FLAG_REQUEST_FILTER_KEY_EVENTS` (`<16 ms` keyboard latency invariant); split read-vs-write self-healing selectors | Kindle Selected-Text Clip → Anki, Self-Healing Read Fallbacks, 1-Stroke Stylus Re-Anchor on App Updates |
| **5** | **Intent, Deep-Link, Clipboard & System OAuth Bridge Vault** | `intent.launch`, `clipboard.bridge`, `network.allowlisted_api` | Strict URI scheme allowlist (`https`, `mailto`, `todoist`, `anki`, `googlecalendar`, `spotify`, `zoomus` — blocking `file://`, `content://`, `javascript:`), TTL-bounded clipboard handoff, and hostname-pinned HTTPS REST clients backed by the **Sol:OS System OAuth Connected Bridges Vault** (AndroidKeyStore — users never paste raw API tokens!) | Todoist `/api/v1/{tasks,uploads,comments}` + `ACTION_SEND_MULTIPLE` fallback, Kindle → Anki Cloze Card Intent |
| **6** | **MediaSession & Audio Transport Control** | `media.session_control` | `MediaSessionManager` + `MediaController.TransportControls`, logarithmic `AudioManager` volume fade ramps, live `MediaMetadata` track/position reads | Spotify 20-Min Logarithmic Sleep Fade, Podcast ±15s Bar, One-Tap Track Timestamp Bookmark |
| **7** | **Notification Interception, VIP Curtains & Reversible Macros** | `notification.filter`, `storage.local_kv` | `NotificationListenerService` + DND VIP sender allowlist, sandboxed per-shim KV/JSONL storage (`filesDir/shim_kv/<ns>`), and transactional multi-step `action_macro` rollback | Email VIP Quiet Curtain (Coach Rachel & Team Only), Zoom Audio-Only Mode, Anki Study Lock |

### LivePaper Rendering Invariants (Enforced Across All 7 Primitives)
- **Active Logical Geometry:** Every overlay uses a proper Display-0 `WindowContext` (`DisplayMetrics.density` handles `200 dpi` consumer and `270 dpi` dev DC1 units identically) and responds to `onConfigurationChanged` (`1184 × 1584` portrait ↔ `1584 × 1184` landscape) without stale clipping.
- **Strict 8-Bit Grayscale Pixel Plane:** Pixel fills are strictly restricted to `--os-0`..`--os-1000` (`#FFFFFF`..`#000000`). Warmth lives strictly on the physical amber LED frontlight channel—never tinted RGB pixels like `#FFFBF0`!
- **Zero EPD Hacks:** Never broadcast `ACTION_REFRESH_SCREEN`, never flash-clear on dismiss, never add artificial settle delays. All transitions and `~300 ms` optical ramps run smoothly on `Choreographer` VSYNC at 60–120 Hz.

---

## 3. End-to-End AI Synthesis & 4-Channel Iteration Pipeline ("Sol:OS Shim Forge")

Real users rarely get V1 perfect in one shot—spatial geometry, optical glare, and personal notation are tacit until experienced live on glass. Shim Forge replaces blind one-shot chat with a **deterministic 7-stage synthesis + 4-channel multimodal iteration loop** completing initial synthesis in **`<1.5 s`** (`<25 ms` local recipe hits) and live refinements in **`<16 ms`–`800 ms`**:

```mermaid
flowchart LR
    A["1. Prompt + Live Context\n(pkg, lux, time, opt-in A11y bounds)"] --> B["2. Capability Planner\n(Local Recipe vs LLM Router)"]
    B --> C["3. .solshim/1.0 Compiler\n(Constrained Schema + AST Diff)"]
    C --> D["4. Static SolShimVerifier\n(<5ms Safety + Contrast + URI Gate)"]
    D -->|Pass| E["5. Transactional PreviewSession\n(Live-Glass Peek over Active App)"]
    D -->|Auto-Repair / Reject| B
    E -->|Use Tonight / Pin| F["6. Commit to Switchboard\n(ShimRegistryStore + IPC)"]
    E -->|"4-Channel Refine\n(Knobs · Pen Marks · Prompt · Staging)"| G["7. Stateful AST Diff + Locked Knobs\n(v1·v2·v3 <16ms Hold-to-Compare)"]
    G --> C
```

### The 4-Channel Iteration Loop (*"V1 Is Always Wrong"*)

When the user taps **`Tune`** or **`+ Ask AI / Craft`**, Quick Settings auto-retracts (**Live-Glass Peek**) so `>=90%` of the live app underneath stays visible while iterating across four native channels:

1. **Channel 1 — Auto-Generated Live Tactile Knobs (`liveControls`) + Pinned-Knob Lock (`lockedParams`):**
   - Every synthesized `.solshim` primitive emits its 2–4 highest-entropy continuous parameters as `liveControls` right on the preview card (e.g., Light Ring: `Ring Width`, `Top Bias`, `Bottom Arch Cutout`, `Warmth`; Timer: `Duration`, `Position`; Paper Mat: `Opacity`, `Aperture`).
   - Dragging any slider fades the shade scrim (`<= 0.08` alpha) so you watch Rachel's face or Kindle's margins update live at 60–120 Hz.
   - **Immutable Constraint Guarantee:** Every knob the human touches is recorded in `metadata.lockedParams[]` (shown with a subtle `🔒` lock pill). Subsequent conversational refinements (`refine(baseDraft, deltaPrompt, lockedParams)`) **mathematically preserve** human-tuned parameters unless the prompt explicitly targets that dimension—eliminating Prompt Whack-a-Mole!
2. **Channel 2 — Wacom EMR 4-Mark Spatial Deictic Ink:**
   - Directly over the live app, the user can draw four calm drafting marks with the stylus—`[Box: put/mask here]`, `[Circle: target or avoid]`, `[Scribble-Out ✗: cover with Paper Mat]`, `[Arrow: route A → B]`—packaged as normalized coordinates on `1184 × 1584` alongside Display-0 semantic bounds (`boundsDp`).
3. **Channel 3 — Stateful Multi-Turn AST Diffs + `<16 ms` Hold-to-Compare (`v1 · v2 · v3`):**
   - Follow-up prompts (*"make the top border thicker and softer"*, *"move it to the bottom"*, *"also add a 10m timer"*) invoke `refine()` in-place—preserving `metadata.id`, bumping `metadata.version` (`1.0.0 → 1.1.0`), emitting a crisp 1-line monochrome diff receipt (`topEdge 1.0× → 1.6× · innerFeatherDp 6dp → 18dp`), and keeping a bounded revision stack `[ ⟲ v1 | v2 | v3 ]` with `<16 ms` single-frame **Hold-to-Compare** rollback.
   - **Transactional `PreviewSession`:** Re-synthesizing or dismissing (`✕`) atomically tears down the previous preview ID and restores hardware state—zero orphaned stuck overlays!
4. **Channel 4 — 2-Second Visual Ink Staging + 1-Tap Example-Based Teaching:**
   - For external write-action shims (Todoist Ink Checklist, Kindle → Anki), a 2-second in-place Visual Staging Preview displays transcribed tasks + cropped grayscale sketches + dashed proximity tether arrows. Dragging a misrouted arrow (`[→ Task #2 ▾]`) or editing an OCR shorthand immediately fixes the payload *and* offers a quiet 1-tap rule-learning whisper (`[Just once | Always prefer task above]`).

### Static Safety & LivePaper Contrast Verifier (`SolShimVerifier`, `<5 ms`)
Every compiled or refined `.solshim` passes a deterministic on-device verifier before a single pixel renders:
- **Touch-Lockout Immunity:** Forces `touchPassthrough: true` on `light_ring`; requires `tapToDismiss: true` or explicit dismiss affordance on any full-screen opaque `focus_mask`; enforces `touchPassthrough: false` on interactive `ink_checklist_modal`.
- **DC1 Hardware Guardrails:** Clamps `amberRateTarget` strictly to `[256, 511]` (never `<256` MTK sentinel), `thicknessDp` to `[12, 120]`, enforces `forbidEpdWorkarounds: true`, and requires `teardown.onProcessDeathRestore: true`.
- **LivePaper 8-Bit Grayscale & Contrast Check:** Rejects any color outside `SolOsGrayscaleColor` (blocking RGB leaks like `#FFFBF0`) and verifies `>= 4.5:1` (`>= 7.0:1` body) WCAG luminance contrast.
- **URI Scheme & Domain Pinning:** Hard-rejects `file://`, `content://`, `javascript:`, arbitrary `intent://` component injection, and wildcard/plaintext `http://` domains; permits only declared schemes (`https`, `mailto`, `todoist`, `anki`, `googlecalendar`, `spotify`, `zoomus`) and exact HTTPS hosts (`api.todoist.com`).
- **v1 Runtime Gate:** Excludes experimental `micro_widget` (`runtimeGate: "v2_bounded_card"`) from v1 constrained LLM grammars so valid outputs never crash `ShimSpec.fromJson`.

---

## 4. Why Declarative `.solshim` IR + Sandboxed Primitives Beats Raw APK / WebView Codegen

| Engineering Axis | Declarative `.solshim` IR + Native Primitives | Raw APK Codegen | Floating WebView / JS Codegen |
|---|---|---|---|
| **Synthesis & Refinement Latency** | **`<25 ms` (local) / `<1.5 s` (LLM)**; `<16 ms` `v1↔v2` swap | `30–90 s` (compile, dex, sign, install) | `3–8 s` + Chromium cold start |
| **RAM & Battery Overhead** | **`<2 MB` shared runtime**, zero idle wakeups | Separate process (`35–80 MB` each) | `60–140 MB` per WebView renderer |
| **Guaranteed State Restore** | **Crash-proof hardware lease journal** + kernel `lp.screenBrightness` revert | Buggy code leaks `SCREEN_BRIGHTNESS=255` | Cannot safely control DC1 frontlight registers |
| **Multi-Turn Iteration Fidelity** | **Typed AST diffs + mathematically pinned `lockedParams`** | Full source regeneration breaks prior tweaks | Prompt Whack-a-Mole overwrites manual edits |
| **Self-Healing Across App Updates** | **Split read-vs-write policy:** silent clipboard fallback on reads; 1-stroke stylus re-anchor on writes | Hardcoded view IDs break silently | Cannot inspect or anchor native Android views |
| **Security & Auditability** | **Decidable `<5 ms` `SolShimVerifier`** + Tier 0–3 Nutrition Labels | Arbitrary bytecode requires malware review | Arbitrary JS / XSS / covert network risk |
| **LivePaper 8-Bit Fidelity** | **Native HWUI/Skia** locked to `--os-0`..`--os-1000` at 60–120 Hz | Emits Material RGB color accents | Subpixel RGB anti-aliasing smears grayscale text |

---

## 5. Security, Privacy & Trust Model

Every `.solshim` artifact exposes a human-readable **Tier 0–3 Capability Nutrition Label** before activation:

| Tier | Capabilities | UX Gate | Runtime Guardrails |
|---|---|---|---|
| **Tier 0 — Visual & Local** | `overlay.draw`, `storage.local_kv`, `stylus.emr_capture` (inside active modal) | **Auto-approved** (zero friction) | Touch-passthrough or explicit dismiss rule; isolated `kvNamespace`; zero network access. |
| **Tier 1 — DC1 Ergonomics & Media** | `display.brightness_override`, `display.frontlight_warmth`, `media.session_control`, on-device `ocr.ink_extract` | **Auto-approved w/ inline status pill** | Synchronous `.commit()` hardware lease journal + `BootRestoreReceiver`; `~300 ms` rotary ramp; `amberRate` clamped `[256..511]`. |
| **Tier 2 — Bridges & Filtering** | `clipboard.bridge`, `intent.launch`, `notification.filter`, `network.allowlisted_api`, cloud `ocr.ink_extract` | **1-time calm confirmation + Dry-Run / Visual Staging** | Strict URI scheme & exact HTTPS domain allowlist; credentials live in **Sol:OS System OAuth Connected Bridges Vault** (AndroidKeyStore, `allowBackup="false"`), never inside `.solshim` JSON. |
| **Tier 3 — App Introspection & Control** | `accessibility.node_read`, `accessibility.action_dispatch` | **Explicit per-app consent toggle + static live dot** | Scoped strictly to `target.packages` on `Display.DEFAULT_DISPLAY`; `isPassword()` & banking/auth activities stripped; **split self-healing** forbids silent guess-clicking on broken write targets (`onWriteSelectorMiss: "prompt_user_rebind"`). |

### Crash-Proof Persistent Hardware Lease Journal (`SharedPreferences.commit()`)
1. `LightRingEngine` drives screen luminance via **`WindowManager.LayoutParams.screenBrightness`** (so `WindowManagerService` automatically reverts luminance in kernel/system_server even on `SIGKILL` or `am force-stop` without overwriting global `Settings.System.SCREEN_BRIGHTNESS`!).
2. Before modifying `screen_brightness_amber_rate` (or macro `DND`/brightness), `ShimRuntimeHost` atomically commits (`SharedPreferences("solos_hardware_lease_journal").edit()...commit()`) the pre-activation baseline `{ leaseActive: true, brightnessMode, brightnessRaw, amberRate, hasAmber }`—only when `leaseActive` is not already `true` so nested shims never clobber the clean baseline.
3. On toggle OFF, app background, `ShimRuntimeHost` restart (`ContextualSlotProvider.onCreate()`), or `BootRestoreReceiver` (`BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`), `DisplayFrontlightController.restoreSnapshot()` writes the exact baseline AND **always invokes `pokeBacklight()`** so MTK `LightsService` latches the restored amber warmth into the physical LEDs!

### Ephemeral Sessions & Fork-and-Feel Community Recipes
- **Ephemeral Default ("Use Tonight"):** New AI experiments can run with `lifecycle.ephemeralSession: true` (`scope: "app_session"`) without cluttering permanent slots; exiting the app restores hardware warmth and shows one quiet toast (`[Pin to App] [Done]`).
- **De-Personalized Recipe Export:** Exporting a `.solshim` strips personal strings (`"Rachel"`, `"@daylightcomputer.com"`) into `metadata.templateVariables[]`, strips all OAuth/API tokens, and opens for recipients with `liveControls[].unlockedOnImport: true` so every shared recipe arrives ready to tune.

---

## 6. Five Worked Concrete Recipes (Prompt → Valid `.solshim/1.0` JSON → Android Execution Trace)

Every artifact below strictly conforms to [`spec/solshim-v1.schema.json`](../spec/solshim-v1.schema.json) and uses verified Sol:OS vector icon keys.

---

### Recipe 1 (Hero Test #1): Zoom Night Arch Light Ring + Self-View Paper Mat (Composable `surfaces[]` + Multi-Turn Refinement)

- **Initial Prompt:** *"Give me a bright pure-white light ring around Zoom so Coach Rachel can see my face on night calls, without hiding Zoom's Mute/Leave buttons."*
- **Refinement Turn (`v1.0.0 → v1.1.0`):** *"Make the top bar thicker and softer, and put a clean paper mat over my bottom-right self-view."* (User's hand-tuned `thicknessDp: 44` stays pinned in `lockedParams`!)

```json
{
  "schemaVersion": "solshim/1.0",
  "metadata": {
    "id": "zoom.light_ring.rachel_night",
    "name": "Night Arch Light Ring + Calm Self-View",
    "shortLabel": "Light Ring",
    "subtitle": "Arch fill · 44dp",
    "description": "Illuminates top and sides in pure #FFFFFF with a bottom control safe-zone arch cutout, 300ms rotary frontlight ramp, and a quiet paper mat masking self-view.",
    "icon": "light_ring",
    "stationeryKind": "lamp",
    "version": "1.1.0",
    "provenance": "ai_synthesized",
    "featured": true,
    "tags": ["zoom", "lighting", "night", "paper-mat"],
    "lockedParams": ["surfaces[0].thicknessDp"],
    "templateVariables": [
      { "key": "call_label", "label": "Session Label", "paramPath": "metadata.name", "placeholder": "Evening Video Call" }
    ],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-local-v1",
      "originalPrompt": "Give me a bright pure-white light ring around Zoom so Coach Rachel can see my face on night calls, without hiding Zoom's Mute/Leave buttons.",
      "refinementHistory": [
        {
          "version": "1.1.0",
          "prompt": "Make the top bar thicker and softer, and put a clean paper mat over my bottom-right self-view.",
          "diffSummary": "topEdge 1.0x -> 1.6x · innerFeatherDp 0 -> 18dp · +surfaces[1] paper_mat(bottom_right_pip)",
          "channel": "prompt"
        }
      ]
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "zoom",
    "packages": ["us.zoom.videomeetings"]
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "ephemeralSession": false,
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": true,
    "triggers": [
      { "kind": "manual_qs_tap" },
      {
        "kind": "on_ambient_dark",
        "maxLuxThreshold": 18,
        "hysteresisLux": 6,
        "afterLocalTime": "18:30",
        "beforeLocalTime": "06:30",
        "autoPromptConfirm": true
      }
    ]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Draws a touch-transparent pure-white arch ring and a quiet self-view paper mat over Zoom."
    },
    {
      "capability": "display.brightness_override",
      "tier": 1,
      "rationale": "Smoothly boosts window luminance during the call via kernel-reverted LayoutParams.screenBrightness.",
      "scopeConstraints": { "maxBrightnessCap": 1.0 }
    },
    {
      "capability": "display.frontlight_warmth",
      "tier": 1,
      "optional": true,
      "rationale": "Shifts DC1 frontlight to paper-white (256) and restores prior amber warmth via crash-proof lease journal.",
      "scopeConstraints": { "minAmberRate": 256, "maxAmberRate": 511 }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": false,
    "contrastMinRatio": 7.0,
    "tokens": {
      "surface": "#FFFFFF",
      "ink": "#1A1A1A",
      "border": "rgba(0,0,0,0.08)"
    },
    "motion": { "targetRefreshHz": 60, "enterDurationMs": 140, "opticalRampMs": 300, "easing": "solos_soft" }
  },
  "surfaces": [
    {
      "primitive": "light_ring",
      "touchPassthrough": true,
      "thicknessDp": 44,
      "minThicknessDp": 16,
      "maxThicknessDp": 96,
      "edgeMultipliers": { "top": 1.6, "bottom": 0.45, "left": 1.0, "right": 1.0 },
      "archCutoutDp": 84,
      "innerCornerRadiusDp": 28,
      "innerFeatherDp": 18,
      "fillToken": "#FFFFFF",
      "innerStrokeToken": "rgba(0,0,0,0.08)",
      "opacity": 0.94,
      "opticalRampMs": 300,
      "frontlight": {
        "boostBrightness": true,
        "targetBrightness": 1.0,
        "preferPaperWhiteFrontlight": true,
        "amberRateTarget": 256
      },
      "liveControls": [
        { "paramPath": "surfaces[0].thicknessDp", "label": "Ring Width", "controlType": "slider", "min": 16, "max": 96, "step": 4, "unit": "dp", "unlockedOnImport": true },
        { "paramPath": "surfaces[0].edgeMultipliers.top", "label": "Top Bias", "controlType": "slider", "min": 0.8, "max": 2.0, "step": 0.1, "unit": "x", "unlockedOnImport": true },
        { "paramPath": "surfaces[0].innerFeatherDp", "label": "Soft Feather", "controlType": "slider", "min": 0, "max": 36, "step": 2, "unit": "dp", "unlockedOnImport": true },
        { "paramPath": "surfaces[0].frontlight.amberRateTarget", "label": "Warmth", "controlType": "slider", "min": 256, "max": 480, "step": 16, "unit": "", "unlockedOnImport": true }
      ]
    },
    {
      "primitive": "focus_mask",
      "maskKind": "paper_mat",
      "maskRegion": "custom_rect",
      "boundsDp": { "right": 16, "bottom": 104, "width": 118, "height": 156, "chromeAnchor": "bottom_right_pip" },
      "fillToken": "#F7F7F7",
      "opacity": 0.98,
      "headline": "Self-View Covered",
      "draggable": false,
      "touchPassthrough": true
    }
  ],
  "compositionPlanes": {
    "input": { "mode": "touch_passthrough", "preserveKeyboardSubFrameMs": true },
    "hardware": { "frontlightLease": true, "warmthLease": true }
  },
  "teardown": {
    "restoreDisplayBrightness": true,
    "restoreAmberWarmth": true,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "restore_and_pause",
    "maxActiveDurationMinutes": 180
  }
}
```

**Android OS Runtime Execution Trace:**
1. User enters Zoom (`us.zoom.videomeetings`) in a `9 lux` room; `TaskStackListener` (`<16 ms` in AOSP) updates Left Page 1 to Zoom. User toggles **Light Ring**.
2. `ShimRuntimeHost` synchronously commits `{ leaseActive: true, brightnessRaw: 68, amberRate: 412 }` to `SharedPreferences("solos_hardware_lease_journal")`.
3. `LightRingEngine` attaches `LightRingView` on a Display-0 `WindowContext` (`LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`, `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS | FLAG_HARDWARE_ACCELERATED`) and ramps `opacity (0 → 0.94)` + `lp.screenBrightness (current → 1.0f)` smoothly over **`300 ms`** (`CubicBezier(0.22, 0.61, 0.36, 1)`).
4. `LightRingGeometry` computes asymmetric edges (`top = 70.4dp`, `left/right = 44dp`, bottom arched around the `84dp` Mute/Video/Leave control zone) with an `18dp` soft monochrome inner feather. Simultaneously, `FocusMaskEngine` mounts `surfaces[1]` (the `118 × 156dp` `--os-50` Paper Mat over the bottom-right self-view PiP).
5. Dragging the **Top Bias** slider triggers Live-Glass Peek (shade scrim fades to `<= 0.08` alpha) and dispatches zero-`fsync` `coordinator.onUpdateShimParam()` ticks at 120 Hz, committing once on `ACTION_UP`.
6. On toggle OFF, Zoom exit, or even `am force-stop`, `WindowManagerService` immediately drops `lp.screenBrightness`, and `DisplayFrontlightController.restoreSnapshot()` writes `amberRate = 412` **+ `pokeBacklight()`** so the physical DC1 amber LEDs return to their exact pre-call warmth.

---

### Recipe 2 (Hero Test #2): Todoist Wacom EMR Stylus Ink Checklist → OCR + Closest-Task Diagram Attachment

- **User Prompt:** *"When Todoist is open, let me open a lined notebook with my Daylight stylus to handwrite todos and sketch diagrams next to tasks, preview the OCR & sketch arrows, and send real tasks with cropped PNG attachments to Todoist."*

```json
{
  "schemaVersion": "solshim/1.0",
  "metadata": {
    "id": "todoist.ink_checklist.emr_ocr",
    "name": "Ink Checklist (Stylus OCR + Sketch Attach)",
    "shortLabel": "Ink Checklist",
    "subtitle": "Write & sketch",
    "description": "Opens a lined Sol:OS Wacom EMR Vellum Slip over Todoist. Saves strokes locally in <5ms, previews OCR rows + closest-task sketch tethers, and dispatches via Todoist API v1.",
    "icon": "stylus",
    "stationeryKind": "vellum_slip",
    "version": "1.0.0",
    "provenance": "preset",
    "featured": true,
    "tags": ["todoist", "stylus", "emr", "ocr", "diagrams"],
    "author": {
      "kind": "system",
      "synthesizerModel": "solos-shim-forge-v1",
      "originalPrompt": "When Todoist is open, let me open a lined notebook with my Daylight stylus to handwrite todos and sketch diagrams next to tasks, preview the OCR & sketch arrows, and send real tasks with cropped PNG attachments to Todoist."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "todoist",
    "packages": ["com.todoist"]
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": false,
    "triggers": [
      { "kind": "manual_qs_tap" },
      { "kind": "stylus_barrel_clutch" }
    ]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Displays the lined Sol:OS checklist Vellum Slip over Todoist."
    },
    {
      "capability": "stylus.emr_capture",
      "tier": 0,
      "rationale": "Captures Wacom EMR stylus strokes, pressure, palm rejection, and barrel/tail eraser."
    },
    {
      "capability": "ocr.ink_extract",
      "tier": 1,
      "rationale": "Transcribes handwritten task rows off-main-thread while cropping nearby sketches to grayscale PNG.",
      "scopeConstraints": { "ocrMode": "hybrid_with_consent" }
    },
    {
      "capability": "network.allowlisted_api",
      "tier": 2,
      "optional": true,
      "rationale": "Creates digital Todoist tasks and uploads cropped diagram PNG attachments via System OAuth Vault.",
      "scopeConstraints": { "allowedDomains": ["api.todoist.com"], "oauthVaultProvider": "todoist" }
    },
    {
      "capability": "intent.launch",
      "tier": 2,
      "optional": true,
      "rationale": "Falls back to Android ACTION_SEND_MULTIPLE / Todoist deep-link when offline or disconnected.",
      "scopeConstraints": { "allowedIntentSchemes": ["todoist"], "allowedIntentActions": ["android.intent.action.SEND_MULTIPLE", "android.intent.action.VIEW"] }
    },
    {
      "capability": "storage.local_kv",
      "tier": 0,
      "rationale": "Persists Sacred Ink SlipRoll strokes (<5ms) and drainable outbox PNGs in app-private storage.",
      "scopeConstraints": { "kvNamespace": "todoist.ink_captures" }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": {
      "surface": "#FFFFFF",
      "ink": "#1A1A1A",
      "secondaryInk": "#535353",
      "border": "#DCD5C9",
      "accentFill": "#1A1A1A"
    },
    "motion": { "targetRefreshHz": 120, "enterDurationMs": 140, "easing": "solos_soft" }
  },
  "ui": {
    "primitive": "ink_checklist_modal",
    "touchPassthrough": false,
    "title": "Todoist Ink Checklist",
    "placement": "centered_modal",
    "paperStyle": {
      "ruling": "ruled_checklist",
      "lineSpacingDp": 44,
      "showCheckboxMargin": true,
      "surfaceToken": "#FFFFFF",
      "ruleLineToken": "#DCD5C9",
      "inkToken": "#000000"
    },
    "stylus": {
      "palmRejection": true,
      "pressureSensitive": true,
      "eraserToolSupport": true,
      "barrelClutchErase": true,
      "minStrokeWidthDp": 1.2,
      "maxStrokeWidthDp": 4.2,
      "allowTouchFallback": true,
      "slipRollPersist": true
    },
    "pipeline": {
      "classifyStrokes": {
        "textVsDiagram": true,
        "detectCheckboxGlyphs": true,
        "protectCollinearTextRows": true,
        "allowManualLassoOverride": true
      },
      "ocrBackend": "gemini_vision_hybrid",
      "visualStagingDefault": true,
      "spatialDiagramAttachment": {
        "enabled": true,
        "distanceMetric": "bbox_euclidean_weighted_y",
        "cropFormat": "png_grayscale_8bit",
        "cropPaddingDp": 16,
        "maxAttachmentWidthPx": 960
      }
    },
    "dispatch": {
      "targetAdapter": "todoist_api_v1",
      "authSource": "system_oauth_vault",
      "uploadAttachmentsAsComments": true,
      "fallbackMode": "local_outbox_and_share",
      "persistOutboxKey": "todoist_ink_outbox"
    },
    "liveControls": [
      { "paramPath": "ui.paperStyle.lineSpacingDp", "label": "Line Spacing", "controlType": "slider", "min": 28, "max": 56, "step": 4, "unit": "dp", "unlockedOnImport": true },
      { "paramPath": "ui.pipeline.visualStagingDefault", "label": "Visual Staging", "controlType": "toggle", "unlockedOnImport": true }
    ]
  },
  "compositionPlanes": {
    "input": { "mode": "modal_focus", "preserveKeyboardSubFrameMs": true },
    "bridges": ["system_oauth_vault", "ocr_spatial_tether", "slip_roll_outbox", "android_share_intent"]
  },
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "pause_visual_keep_state"
  }
}
```

**Android OS Runtime Execution Trace:**
1. With Todoist (`com.todoist`) open, user pulls down QS (or clicks the Wacom barrel clutch) and taps **Ink Checklist** (Slot #1). Shade auto-dismisses so `StylusChecklistOverlay` opens unoccluded at 120 Hz (`onConfigurationChanged`-safe for both `1184 × 1584` and `1584 × 1184`).
2. Every `ACTION_UP` stroke persists in `<5 ms` to `filesDir/ink_captures/slip_roll_active.json` (**Sacred Ink**—never lost on accidental tap-outside or Back).
3. Tapping **Stage & Preview** dispatches stroke classification + OCR + PNG cropping on a background `ExecutorService` (never on Main Thread; recycles full-canvas `Bitmap` in `finally`):
   - `StrokeClassifier` pre-protects collinear horizontal text rows (preventing tall cursive ascenders `f`/`g`/`y` from swallowing a whole handwritten task line) while isolating multi-stroke drawings & right-margin sketches.
   - `SpatialDiagramMatcher` pairs each `DiagramCluster` to the closest `TaskLineCluster` (prioritizing vertical top/overlap alignment for right-margin sketches and `0.68×` parent-above affinity for indented drawings below a task) and crops each sketch into a crisp 8-bit grayscale PNG.
4. The **2-Second Visual Staging Preview** renders dashed proximity tether arrows on the canvas plus editable task titles, 1-tap `Task ↔ Diagram` flip, and 1-tap `[→ Task #N ▾]` diagram re-assign (redrawing the tether live at 120 Hz).
5. Tapping **Confirm & Send** invokes `TodoistApiClient` against Todoist's active unified API (`POST https://api.todoist.com/api/v1/tasks` with `X-Request-Id` idempotency, `POST /api/v1/uploads`, `POST /api/v1/comments` with file attachment) using the System OAuth Vault token—or drains cleanly via local outbox + `ACTION_SEND_MULTIPLE` when offline.

---

### Recipe 3: Kindle Highlight → Anki Cloze Card (Split Read-vs-Write Self-Healing)

- **User Prompt:** *"When I'm reading in Kindle, give me a 1-tap button to turn my highlighted passage into an Anki cloze flashcard without losing my page."*

```json
{
  "schemaVersion": "solshim/1.0",
  "metadata": {
    "id": "kindle.highlight_to_anki_cloze",
    "name": "Kindle Highlight to Anki Cloze",
    "shortLabel": "To Anki Cloze",
    "subtitle": "Clip highlight",
    "description": "Reads the active Kindle highlight (with silent clipboard fallback on read miss), wraps one key phrase in {{c1::...}}, and pushes a Cloze card into AnkiDroid.",
    "icon": "layers",
    "stationeryKind": "bridge",
    "version": "1.0.0",
    "provenance": "ai_synthesized",
    "tags": ["kindle", "anki", "reading", "spaced-repetition"],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v1",
      "originalPrompt": "When I'm reading in Kindle, give me a 1-tap button to turn my highlighted passage into an Anki cloze flashcard without losing my page."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "kindle",
    "packages": ["com.amazon.kindle"]
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 2, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": false,
    "triggers": [{ "kind": "manual_qs_tap" }]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Shows the compact Anki cloze editor sheet over Kindle."
    },
    {
      "capability": "accessibility.node_read",
      "tier": 3,
      "optional": true,
      "rationale": "Reads the currently selected Kindle highlight text and book title.",
      "scopeConstraints": { "allowedPackages": ["com.amazon.kindle"], "redactPasswordFields": true }
    },
    {
      "capability": "clipboard.bridge",
      "tier": 2,
      "rationale": "Silently falls back to the copied Kindle highlight if Accessibility text is unavailable."
    },
    {
      "capability": "intent.launch",
      "tier": 2,
      "rationale": "Dispatches the formatted Cloze card to AnkiDroid via allowlisted Intent.",
      "scopeConstraints": {
        "allowedPackages": ["com.ichi2.anki"],
        "allowedIntentSchemes": ["anki"],
        "allowedIntentActions": ["android.intent.action.SEND", "com.ichi2.anki.ADD_NOTE"]
      }
    },
    {
      "capability": "storage.local_kv",
      "tier": 0,
      "rationale": "Queues unsent cards locally if AnkiDroid is not installed.",
      "scopeConstraints": { "kvNamespace": "kindle.anki_queue" }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": { "surface": "#F7F7F7", "ink": "#1A1A1A", "secondaryInk": "#535353", "border": "#DCD5C9" }
  },
  "ui": {
    "primitive": "floating_drawer",
    "drawerKind": "anki_cloze_builder",
    "anchor": "bottom",
    "title": "Kindle → Anki Cloze Card",
    "placeholder": "Highlight text appears here; tap a phrase to wrap {{c1::...}}",
    "presets": ["Deck: Reading", "Deck: Philosophy", "Tag: kindle-dc1"],
    "fields": [
      { "key": "cloze_text", "label": "Cloze Front", "fieldType": "multiline" },
      { "key": "source_book", "label": "Book / Source", "fieldType": "text" },
      { "key": "deck_name", "label": "Anki Deck", "fieldType": "chips", "defaultValue": "Reading", "options": ["Reading", "Coaching", "Research"] }
    ],
    "persistKey": "kindle_anki_drafts",
    "onOpenSteps": [
      { "op": "read_a11y_node", "outputVar": "raw_quote", "params": { "selectorKey": "kindle_selection" } },
      { "op": "clipboard_read", "outputVar": "clip_quote", "params": { "onlyIfVarEmpty": "raw_quote" } }
    ],
    "submitAction": {
      "label": "Add to Anki",
      "dismissAfterSubmit": true,
      "steps": [
        { "op": "store_kv_append", "params": { "namespace": "kindle.anki_queue", "payload": "{{cloze_text}} — {{source_book}}" } },
        {
          "op": "launch_intent",
          "params": {
            "action": "android.intent.action.SEND",
            "packageName": "com.ichi2.anki",
            "mimeType": "text/plain",
            "extraSubject": "{{deck_name}} · {{source_book}}",
            "extraText": "{{cloze_text}}"
          }
        },
        { "op": "toast", "params": { "message": "Cloze card sent to Anki ({{deck_name}})" } }
      ]
    },
    "liveControls": [
      { "paramPath": "ui.anchor", "label": "Dock Edge", "controlType": "segmented", "options": ["bottom", "docked_margin_right"], "unlockedOnImport": true }
    ]
  },
  "selfHealing": {
    "selectors": [
      { "key": "kindle_selection", "semanticRole": "selected_text", "accessKind": "read", "classNameHint": "android.widget.TextView" }
    ],
    "onReadSelectorMiss": "fallback_to_clipboard",
    "onWriteSelectorMiss": "prompt_user_rebind"
  },
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "teardown"
  }
}
```

**Android OS Runtime Execution Trace:**
1. User highlights a passage in Kindle and taps **To Anki Cloze**; shade auto-closes and `FloatingDrawerEngine` mounts the bottom sheet (or right Docked Margin on AOSP Tier C).
2. `onOpenSteps` queries Display-0 `AccessibilityNodeInfo` for `selected_text` (`accessKind: "read"`). When Kindle renders onto a custom Canvas without exposing text nodes, **`onReadSelectorMiss: "fallback_to_clipboard"`** smoothly pulls the copied passage from clipboard without error. (Conversely, any broken `write_action` selector would pause for a 1-stroke stylus re-anchor via `onWriteSelectorMiss: "prompt_user_rebind"`.)
3. Submitting saves a copy via unified `ShimRegistryStore` KV (`EXPORT_BUNDLE`-safe), validates the explicit `com.ichi2.anki` intent via `SolShimVerifier`, dispatches, and returns straight to Kindle's exact page.

---

### Recipe 4: Email VIP Quiet Curtain (Subtractive Paper Mat + De-Personalized Fork-and-Feel Recipe)

- **User Prompt:** *"Give me a calm focus curtain for Email that silences non-VIP notifications and hides everything below the top priority threads except messages from Rachel or my team."*

```json
{
  "schemaVersion": "solshim/1.0",
  "metadata": {
    "id": "email.vip_quiet_curtain",
    "name": "Email VIP Quiet Curtain",
    "shortLabel": "VIP Curtain",
    "subtitle": "VIPs only · Paper mat",
    "description": "Lays a draggable Sol:OS paper mat over inbox clutter below the top priority threads and filters notifications so only VIP senders break through.",
    "icon": "shield",
    "stationeryKind": "paper_mat",
    "version": "1.0.0",
    "provenance": "ai_synthesized",
    "tags": ["email", "focus", "vip", "paper-mat"],
    "templateVariables": [
      { "key": "vip_senders", "label": "VIP Senders / Domains", "paramPath": "ui.vipAllowlist", "placeholder": "Coach, @yourteam.com" }
    ],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v1",
      "originalPrompt": "Give me a calm focus curtain for Email that silences non-VIP notifications and hides everything below the top priority threads except messages from Rachel or my team."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "email",
    "packages": ["com.google.android.gm"]
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 2 },
    "keepAliveOnShadeOpen": true,
    "triggers": [
      { "kind": "manual_qs_tap" },
      { "kind": "on_schedule", "daysOfWeek": ["mon", "tue", "wed", "thu", "fri"], "afterLocalTime": "09:00", "beforeLocalTime": "12:00", "autoPromptConfirm": true }
    ]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Lays a draggable calm Sol:OS paper mat over the lower inbox list."
    },
    {
      "capability": "notification.filter",
      "tier": 2,
      "rationale": "Suppresses non-VIP email notifications while the curtain is active and restores prior filter on exit."
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": { "surface": "#F7F7F7", "ink": "#1A1A1A", "secondaryInk": "#535353", "border": "#DCD5C9" }
  },
  "ui": {
    "primitive": "focus_mask",
    "maskKind": "vip_curtain",
    "maskRegion": "bottom_half",
    "fillToken": "#F7F7F7",
    "opacity": 0.96,
    "headline": "VIP Focus Active",
    "subtext": "Only VIP senders break through · Drag top hairline to peek",
    "vipAllowlist": ["Rachel", "@daylightcomputer.com"],
    "draggable": true,
    "touchPassthrough": false,
    "tapToDismiss": false,
    "companionSteps": [
      { "op": "notification_filter", "params": { "mode": "vip_allowlist", "allowlist": ["Rachel", "@daylightcomputer.com"], "packages": ["com.google.android.gm"] } }
    ],
    "liveControls": [
      { "paramPath": "ui.opacity", "label": "Mat Density", "controlType": "slider", "min": 0.4, "max": 1.0, "step": 0.05, "unit": "%", "unlockedOnImport": true },
      { "paramPath": "ui.maskRegion", "label": "Cover Area", "controlType": "segmented", "options": ["bottom_half", "bottom_third", "feed_below_fold"], "unlockedOnImport": true }
    ]
  },
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": ["notification_filter"],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "restore_and_pause"
  }
}
```

**Android OS Runtime Execution Trace:**
1. Tapping **VIP Curtain** in Gmail mounts a draggable `#F7F7F7` (`--os-50`) Paper Mat over the lower inbox list (`onConfigurationChanged` recalculates `height / 2` smoothly on portrait ↔ landscape rotation).
2. `companionSteps` applies a temporary `NotificationListenerService` allowlist for `com.google.android.gm`; on export as a shared Recipe Card, `templateVariables` strips `"Rachel"` and `"@daylightcomputer.com"` automatically.
3. Leaving Gmail or toggling OFF removes the mat and restores normal notification delivery.

---

### Recipe 5: Spotify Sleep Fade + Track Bookmark

- **User Prompt:** *"Add a 20-minute Spotify sleep bar that gently fades audio down over the last 2 minutes and gives me a 1-tap button to bookmark the current song or podcast timestamp."*

```json
{
  "schemaVersion": "solshim/1.0",
  "metadata": {
    "id": "spotify.sleep_fade_bookmark",
    "name": "Sleep Fade + Track Bookmark",
    "shortLabel": "Sleep + Mark",
    "subtitle": "20m fade · bookmark",
    "description": "Pins a calm 20-minute Spotify sleep pill that smoothly ramps media volume down over the final 2 minutes, pauses playback, and saves 1-tap track/podcast timestamps.",
    "icon": "music",
    "stationeryKind": "lamp",
    "version": "1.0.0",
    "provenance": "ai_synthesized",
    "tags": ["spotify", "sleep", "audio", "bookmark"],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v1",
      "originalPrompt": "Add a 20-minute Spotify sleep bar that gently fades audio down over the last 2 minutes and gives me a 1-tap button to bookmark the current song or podcast timestamp."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "spotify",
    "packages": ["com.spotify.music"]
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "global_pinned",
    "slotPlacement": { "page": 2, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": true,
    "triggers": [{ "kind": "manual_qs_tap" }]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Pins the compact countdown & bookmark pill at the top or bottom of the screen."
    },
    {
      "capability": "media.session_control",
      "tier": 1,
      "rationale": "Reads active Spotify track metadata/position, fades media volume, and pauses playback on completion."
    },
    {
      "capability": "storage.local_kv",
      "tier": 0,
      "rationale": "Saves timestamped track and podcast bookmarks locally.",
      "scopeConstraints": { "kvNamespace": "spotify.bookmarks" }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": { "surface": "#FFFFFF", "ink": "#1A1A1A", "secondaryInk": "#535353", "border": "#1A1A1A" }
  },
  "ui": {
    "primitive": "overlay_bar",
    "position": "top_pill",
    "mode": "sleep_fade",
    "labelPrefix": "Sleep",
    "durationMinutes": 20,
    "warnRemainingMinutes": 2,
    "showControls": true,
    "draggable": true,
    "touchPassthroughOutside": true,
    "actions": [
      {
        "id": "bookmark_now",
        "label": "Mark",
        "icon": "bookmark",
        "steps": [
          { "op": "media_control", "outputVar": "now_playing", "params": { "command": "read_metadata_and_position" } },
          { "op": "store_kv_append", "params": { "namespace": "spotify.bookmarks", "payload": "{{now_playing}}" } },
          { "op": "toast", "params": { "message": "Bookmarked: {{now_playing}}" } }
        ]
      }
    ],
    "onCompleteSteps": [
      { "op": "volume_fade", "params": { "stream": "music", "toPercent": 0, "durationSeconds": 120, "curve": "logarithmic" } },
      { "op": "media_control", "params": { "command": "pause" } },
      { "op": "toast", "params": { "message": "Spotify paused · Sleep fade complete" } }
    ],
    "liveControls": [
      { "paramPath": "ui.durationMinutes", "label": "Sleep Timer", "controlType": "slider", "min": 5, "max": 90, "step": 5, "unit": "m", "unlockedOnImport": true },
      { "paramPath": "ui.position", "label": "Position", "controlType": "segmented", "options": ["top_pill", "bottom_pill"], "unlockedOnImport": true }
    ]
  },
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": ["media_volume"],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "keep_active",
    "maxActiveDurationMinutes": 120
  }
}
```

**Android OS Runtime Execution Trace:**
1. Tapping **Sleep + Mark** mounts a draggable `WRAP_CONTENT` pill (`FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`) below the status bar (`top: 40px` / `bottom_pill` if refined via `"move it to the bottom"`). Because `scope: "global_pinned"` and `onAppBackgroundAction: "keep_active"`, playback countdown persists cleanly while reading in Kindle.
2. Tapping **[Mark]** queries `MediaSessionManager.getActiveSessions()` for `com.spotify.music` and appends `{ title, artist, position }` to `spotify.bookmarks`.
3. At `02:00` remaining, `AudioManager` steps `STREAM_MUSIC` down logarithmically, dispatches `transportControls.pause()`, and restores morning media volume (`restoreSystemSettings: ["media_volume"]`).

---

## 7. Phased Engineering Roadmap (Tier A → Tier B → Tier C)

| Phase | Target Platform | Key Capabilities Delivered |
|---|---|---|
| **v1 — Tier A Standalone APK (Shipped Today)** | Stock & Rooted Daylight DC1 (Android 13+, zero AOSP rebuild required) | Standalone `solos-contextual-qs.apk` + signature-guarded `ContextualSlotProvider` IPC + headless `ShimRuntimeHost`; Hero Test #1 (Zoom Arch Light Ring w/ `300 ms` ramp & crash-proof lease journal); Hero Test #2 (Todoist Wacom EMR Ink Checklist → `<5 ms` `SlipRoll`, visual staging, `/api/v1` upload); multi-turn `refine()` + `SolShimVerifier` + `SolShimCodec`. |
| **v2 — Tier B Native Sol:OS `/system_ext` + On-Device AI** | Sol:OS AOSP SystemUI (`frameworks/base/packages/SystemUI` + `/system_ext/priv-app/SolosContextualQS`) | Native Split 6+6 (or Zero-Swipe) SystemUI Quick Settings bound to `ContextualSlotProvider` (see [`docs/AOSP_BUILD_SERVER_PROMPT.md`](./AOSP_BUILD_SERVER_PROMPT.md)); `TaskStackListener` `<16 ms` foreground tracking; platform-signed `screen_brightness_amber_rate` + `pokeBacklight`; **System OAuth Connected Bridges Vault**; on-device **Gemma / Gemini Nano** `.solshim` compiler + local vision OCR. |
| **v3 — Tier C Deep AOSP Sovereignty & Shim Commons** | Deep Sol:OS AOSP (`InputDispatcher`, `WindowManager`, `RenderEngine`, `LightsService`) | Barrel-clutched `InputDispatcher` finger-vs-stylus splitting (`<10 ms` ink anywhere while bare pen tip stays untouched); deliberate `WindowManager` `InsetsFrameProvider` **Docked Side Margins** reflowing Todoist/Kindle cleanly beside a `320 dp` ink rail; `RenderEngine` 120 Hz RGB-to-LivePaper semantic remapping; de-personalized **Fork-and-Feel Recipe Cards** & optional v2 bounded-card `MicroWidget` sandbox. |


---
---

# Part II: Universal Third-Party App I/O & Transformation Layer (`.solshim/2.0`)

> **Canonical v2.0 IR Schema:** [`spec/solshim-v2.schema.json`](../spec/solshim-v2.schema.json) (`schemaVersion: "solshim/2.0"`, Draft 2020-12)  
> **App-Agnostic Archetype Catalog:** [`spec/app-archetypes.json`](../spec/app-archetypes.json) (`target.matchMode: "archetype"`)  
> **Hardware & Craft Invariant (Unchanged):** Strict Daylight DC1 **LivePaper Reflective LCD** (`1184 × 1584`, 60–120 Hz, 8-bit `--os-0`..`--os-1000` monochrome, zero EPD hacks) — separating **calm monochrome aesthetic restraint** from **radical I/O capability ambition**.

---

## 8. Elevating `.solshim` Beyond Hardware Patches: The 4 Equal First-Class Pillars

Iteration 1 proved that Daylight AI can layer calm DC1-native ergonomics (*Zoom Light Ring*, *Todoist Wacom EMR Ink Checklist*, *Subtractive Paper Mats*) onto sealed apps. Over the fullness of time, however, the far larger positive-sum opportunity is treating **every third-party Android app as malleable raw material** across **four equal first-class I/O & transformation pillars** — while generalizing inductively across *every* app class on Daylight (not just a hardcoded list of 8 apps):

| Pillar | `.solshim/2.0` Field | What It Unlocks Over Any Sealed App | Middleware Engines (`com.daylight.solos.contextual.io`) |
|---|---|---|---|
| **1. New Input** | `inputs[]` (`voice_commander`, `spatial_lasso`, `ink_checklist_modal`, `macro_sequence`, `micro_form`) | Inject natural-language **Voice-to-Action** batch mutations (*"push non-urgent afternoon meetings to Thursday & ping Rachel"*), **Spatial Bulk-Lasso** over lists/emails, **Wacom EMR Ink Checklists**, and multi-step macros — all with a 2-second Visual Staging Plan & 1-tap `Undo`. | `VoiceCommandRouter`, `InputModalityEngine`, `StylusChecklistOverlay` |
| **2. New View / Transform** | `views[]` (`decision_card`, `context_briefing`, `concept_map`, `free_blocks`, `redline_diff_lens`, `paper_mat`, `light_ring`, `focus_mask`, `overlay_bar`) | Re-project rigid third-party UIs into calm Sol:OS **View Lenses**: Email 3-Bullet Decision Cards, Zoom/Calendar Personal Context Briefings, Kindle Chapter Concept Maps, Calendar Free Deep-Work Blocks, **MS Word Monochrome Track-Changes Redline Lenses**, and Draw-on-Glass Subtractive Paper Mats. | `SemanticScreenReader`, `ViewTransformEngine`, `LightRingEngine`, `FocusMaskEngine` |
| **3. New Functionality** | `microApplet` (`runtimeGate: "v2_bounded_card"`) | Break the malleability ceiling safely with **Bounded-Card Declarative `MicroApplets`** — genuine new interactive functionality apps refuse to ship (*Spotify A–B Practice Section Looper*, *Anki Hesitation-Time Sparkline*, *Zoom Live Coaching Agenda*, *ChatGPT Framing Comparator*) with zero `eval()` and strict resource/viewport budgets. | `MicroAppletRuntime` (`MicroAppletSpec`, deterministic `ActionReducer`) |
| **4. New Output & Cross-App Pipes** | `outputPipes[]` + `memoryBindings` (`sourceAdapter → entityExtractor → consentPolicy → sinks[]`) | Break the 15-year app silo monopoly: extract structured entities or PDF/document pixel+text regions from *any* app and pipe them cleanly into Anki, Todoist, Calendar, Obsidian/Markdown, or the local-first **Personal OS Memory Vault** — with explicit taint rules, 2-second Visual Staging, and 1-tap `Undo Pipe`. | `CrossAppPipeEngine`, `MemoryVaultStore` |

```mermaid
flowchart TB
    subgraph S["1. Context & Archetype Layer (Zero Hardcoded App Lists)"]
        A1["ArchetypeClassifier\n(MIME · MediaSession · Camera/Mic · ViewTree)"]
        A2["SemanticScreenReader + DocumentRegionExtractor\n(Display-0 A11y · AssistContent · Pixel Crop)\n[Hard Block: Banking / Auth / 2FA / FLAG_SECURE / Keyguard]"]
    end

    subgraph P["2. Four Equal Universal App I/O Pillars (.solshim/2.0)"]
        P1["Pillar 1: inputs[]\nVoice Commander · Bulk Lasso · Ink Slip · Macros"]
        P2["Pillar 2: views[]\nDecision Card · Context Briefing · Concept Map\nFree Blocks · Redline Diff Lens · Paper Mat · Light Ring"]
        P3["Pillar 3: microApplet\nDeterministic State Machine Card\n(0 eval · <=20 vars · <=32 widgets · <=100ms)"]
        P4["Pillar 4: outputPipes[]\nSourceAdapter -> EntityExtractor -> Visual Staging -> Sinks[]"]
    end

    subgraph T["3. Zero-Trust Gate, Memory & Spatial Iteration"]
        G1["SolShimVerifier v2\nTaint Lattice · Sandbox Budget · LivePaper Contrast"]
        G2["Personal OS Memory Vault\n(solos_memory_vault_v1.json · Local-First · 1-Tap Undo)"]
        G3["Draw-on-Glass + Multi-Turn Iteration\nboundsPct {x,y,w,h} · Locked Knobs · <16ms v1↔v2"]
    end

    A1 --> P
    A2 --> P2
    A2 --> P4
    P --> G1
    G1 --> P4
    P2 <--> G2
    P4 <--> G2
    P1 <--> G2
    G3 --> P
```

### Inductive Generalization: App Archetypes, Chroma-to-Grayscale Diffs & Document-Region Extraction

`.solshim/2.0` elevates **`target.matchMode: "archetype"`** alongside `"exact"`, `"regex"`, `"category"`, and `"any"` so a single authored transformation works immediately on *any* unseen Android app matching its behavioral archetype (`spec/app-archetypes.json`):

- **`pdf_textbook_reader`** (Xodo, ReadEra, Adobe Acrobat, Foxit, Librera, VitalSource): Enables **Universal Document-Region Extraction (`sourceAdapter.kind: "document_region_crop"`)** — circling an equation, figure, or table on page 142 of an opaque `SurfaceView`/`Canvas` PDF captures both a crisp 8-bit grayscale PNG crop *and* the SAF document URI + page citation for Anki Image-Occlusion/Cloze or Obsidian notes.
- **`word_doc_editor`** (Microsoft Word, Google Docs, Collabora Office, WPS): Enables **`viewKind: "redline_diff_lens"`** — a **Semantic Color-to-Grayscale Diff & Annotation Middleware** that solves a critical 8-bit monochrome limitation for lawyers, policy analysts, and editors: red insertions, blue deletions, and multi-author comments that collapse to similar gray values on monochrome panels are remapped into unambiguous **double-underlines, `--os-400` strikethroughs, hatched callout boxes, and left-margin author pills**, paired with voice-dictated margin comments and contract obligation extraction (`contract_obligation_batch` → Calendar/Todoist).
- **`video_meeting`**, **`inbox_messaging`**, **`task_calendar_planner`**, **`media_audio_practice`**, **`flashcard_spaced_rep`**, **`web_longform_browser`**, **`ai_chat_workbench`**, **`code_issue_tracker`**: Automatically classify unseen apps via `PackageManager` MIME/intent queries, active `MediaSession`, camera/mic streams, and Display-0 A11y view-tree structure.

---

## 9. Zero-Trust Data-Flow Taint Lattice, Bounded `MicroApplet` Sandbox & Draw-on-Glass Spatial Placement

Every `.solshim/2.0` document MUST declare an explicit **`dataFlowPolicy`** verified statically by `SolShimVerifier` before preview or execution:

1. **Monotonic Taint Lattice (`PUBLIC` → `APP_CONTEXT` → `SENSITIVE_PERSONAL` → `RESTRICTED_EXCLUDED`):**
   - `allowExternalExfiltration: false` (const) — unlisted external HTTP endpoints, background uploads, and third-party analytics are statically rejected.
   - `excludeBankingAndAuth: true`, `forbidFlagSecureCapture: true`, `forbidLockscreenRead: true`, and `stripPasswordAndOtpFields: true` (all `const: true`) — enforced at the OS `SemanticScreenReader` and `CrossAppPipeEngine` boundary regardless of what a shim requests.
   - Every source (`screen_a11y_text`, `document_region_crop`, `voice_transcript`, `stylus_ink_ocr`, `memory_vault_entry`, `media_metadata`, `clipboard_text`) declares exact `allowedSinks[]`, `forbiddenSinks[]`, and `requireUserConfirm`.
   - Human-readable **Capability + Data-Flow Nutrition Label** (`nutritionLabel: { reads, writes, network, undoable }`) renders before activation, paired with 2-second Visual Staging and 1-tap `Undo Pipe`.
2. **Bounded `MicroApplet` Sandbox Budget (`microApplet.sandboxBudget`):**
   - `forbidEval: true`, `forbidBytecodeAndWebView: true`, `forbidFullScreenTouchHijack: true`, `forbidDirectNetwork: true`, `humanTriggeredWritesOnly: true` (all `const: true`).
   - Hard structural caps enforced in both JSON Schema and `SolShimVerifier`: `maxStateVars <= 20` (`state.maxProperties: 20`), `maxWidgets <= 32` (`widgets.maxItems: 32`), `maxReducerDurationMs <= 100`, `maxCardWidthDp <= 420` (default `340dp`), `maxCardHeightDp <= 360` (default `280dp`), and UI-only timers strictly `>= 250 ms` (forbidden from invoking `emit_bridge`).
   - Pure deterministic reducer ops only: `set`, `increment`, `decrement`, `toggle`, `clamp`, `append_history`, `reset`, and allowlisted `emit_bridge` intents (`media_seek_ab`, `media_set_tempo`, `pipe_to_todoist`, `pipe_to_anki`, `append_memory_vault`, `inject_chat_prompt`, `toast`).
3. **Draw-on-Glass Spatial Placement (`spatialPlacement`):**
   - Stores density- and rotation-independent normalized viewport coordinates **`boundsPct: { x, y, w, h }`** (`0.0..1.0`), optionally paired with a Display-0 **`a11yAnchor`** (`selector` + `relation`: `over`, `above`, `below`, `docked_margin_right`, `docked_margin_bottom`).
   - Setting `lockedByUserGesture: true` and recording `"spatialPlacement.boundsPct"` in `metadata.lockedParams[]` mathematically guarantees subsequent conversational AI refinements never displace where the user sketched the card or Paper Mat on glass.

---

## 10. Five Schema-Validated `.solshim/2.0` Worked Recipes

Every JSON document below is strictly validated against [`spec/solshim-v2.schema.json`](../spec/solshim-v2.schema.json) (`schemaVersion: "solshim/2.0"`).

---

### Recipe V2-1 (Pillar 2 — New View / Transform): Email → 3-Bullet Decision Card Lens

- **User Prompt:** *"Turn long email threads into a calm 3-bullet decision card right above the body with the explicit ask, a 1-tap draft reply, and a button to send follow-ups to Todoist."*
- **Draw-on-Glass Refinement (`v1.0.0 → v1.1.0`):** User sketches a rectangle across the upper third of Gmail (`boundsPct: { x: 0.04, y: 0.14, w: 0.92, h: 0.34 }`), locking `spatialPlacement.boundsPct` in `lockedParams[]`.

```json
{
  "schemaVersion": "solshim/2.0",
  "metadata": {
    "id": "email.view.decision_card_3bullet",
    "name": "Email 3-Bullet Decision Card",
    "shortLabel": "Decision Card",
    "subtitle": "3 bullets · Ask · Reply",
    "description": "Distills sprawling email threads into a calm Sol:OS monochrome card showing 3 TL;DR bullets, the explicit decision ask, 1-tap draft replies, and a Todoist follow-up hook.",
    "icon": "layers",
    "pillar": "view",
    "pillars": ["view"],
    "stationeryKind": "view_lens",
    "version": "1.1.0",
    "provenance": "ai_synthesized",
    "featured": true,
    "tags": ["email", "view-lens", "decision", "triage"],
    "lockedParams": ["spatialPlacement.boundsPct"],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v2",
      "originalPrompt": "Turn long email threads into a calm 3-bullet decision card right above the body with the explicit ask, a 1-tap draft reply, and a button to send follow-ups to Todoist.",
      "refinementHistory": [
        {
          "version": "1.1.0",
          "prompt": "Placed Decision Card via Draw-on-Glass over upper Gmail thread",
          "diffSummary": "spatialPlacement.boundsPct -> {0.04, 0.14, 0.92, 0.34} (locked)",
          "channel": "draw_on_glass"
        }
      ]
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "email",
    "packages": ["com.google.android.gm"],
    "excludeSensitiveCategories": true
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": true,
    "triggers": [{ "kind": "manual_qs_tap" }]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Renders the collapsible Sol:OS grayscale Decision Card over the active email thread."
    },
    {
      "capability": "screen.semantic_read",
      "tier": 2,
      "rationale": "Reads sanitized visible Gmail subject, sender, and body text via SemanticScreenReader (stripping OTPs/passwords).",
      "scopeConstraints": {
        "allowedPackages": ["com.google.android.gm"],
        "redactPasswordFields": true,
        "maxSnapshotChars": 6000
      }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": {
      "surface": "#FFFFFF",
      "ink": "#1A1A1A",
      "secondaryInk": "#535353",
      "border": "#1A1A1A",
      "accentFill": "#F7F7F7"
    },
    "motion": { "targetRefreshHz": 60, "enterDurationMs": 140, "easing": "solos_soft" }
  },
  "spatialPlacement": {
    "layoutMode": "floating_card",
    "boundsPct": { "x": 0.04, "y": 0.14, "w": 0.92, "h": 0.34 },
    "a11yAnchor": {
      "selector": { "key": "gmail_thread_body", "semanticRole": "email_thread_body", "accessKind": "read" },
      "relation": "above",
      "fallbackToBoundsPct": true
    },
    "semanticRegionLabel": "Gmail · Upper Thread",
    "draggable": true,
    "minimizable": true,
    "snapToEdges": true,
    "avoidSystemBars": true,
    "orientationAdaptive": true,
    "lockedByUserGesture": true
  },
  "dataFlowPolicy": {
    "taintLevel": "SENSITIVE_PERSONAL",
    "allowExternalExfiltration": false,
    "excludeBankingAndAuth": true,
    "forbidFlagSecureCapture": true,
    "forbidLockscreenRead": true,
    "stripPasswordAndOtpFields": true,
    "requireVisualStagingForExternalWrites": true,
    "requireExplicitConsentForCrossAppPipe": true,
    "taintRules": [
      {
        "source": "screen_a11y_text",
        "taintLevel": "SENSITIVE_PERSONAL",
        "allowedSinks": ["in_app_overlay_only", "in_app_draft_reply", "todoist_api_v1", "calendar_contract_intent"],
        "forbiddenSinks": ["unlisted_http", "background_silent_upload", "third_party_analytics"],
        "maxPayloadBytes": 16384,
        "requireUserConfirm": true
      }
    ],
    "nutritionLabel": {
      "reads": "Visible Gmail thread subject & body (on-device sanitized)",
      "writes": "Overlay card only (opt-in draft reply or Todoist stage on tap)",
      "network": "None (local distillation)",
      "undoable": true
    }
  },
  "views": [
    {
      "viewKind": "decision_card",
      "title": "Decision Card",
      "sourceSelector": { "key": "gmail_thread_body", "semanticRole": "email_thread_body", "accessKind": "read" },
      "maxBullets": 3,
      "extractDecisionAsk": true,
      "suggestDraftReplies": true,
      "maxDraftReplies": 2,
      "tonePreset": "concise",
      "inlineActions": ["accept_draft_reply", "edit_draft_reply", "pipe_to_todoist", "pipe_to_calendar"],
      "touchPassthroughOutside": true
    }
  ],
  "liveControls": [
    { "paramPath": "views[0].maxBullets", "label": "Bullets", "controlType": "slider", "min": 1, "max": 5, "step": 1, "unlockedOnImport": true },
    { "paramPath": "views[0].tonePreset", "label": "Reply Tone", "controlType": "segmented", "options": ["concise", "warm", "direct", "executive"], "unlockedOnImport": true },
    { "paramPath": "views[0].suggestDraftReplies", "label": "Draft Chips", "controlType": "toggle", "unlockedOnImport": true }
  ],
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "pause_visual_keep_state"
  }
}
```

---

### Recipe V2-2 (Pillar 3 — New Functionality): Spotify → Bounded A–B Practice Section Looper & Tempo Trainer (`MicroApplet`)

- **User Prompt:** *"Add an A–B practice section looper over Spotify so I can mark A and B on a guitar solo, loop it at 0.75× or 0.9× tempo, and count practice reps."*

```json
{
  "schemaVersion": "solshim/2.0",
  "metadata": {
    "id": "spotify.applet.ab_practice_looper",
    "name": "A-B Practice Looper & Tempo Trainer",
    "shortLabel": "A-B Looper",
    "subtitle": "Loop · Tempo · Reps",
    "description": "Bounded declarative MicroApplet adding A-B section looping, playback tempo controls (0.75x-1.25x), and a practice rep counter over Spotify with zero eval().",
    "icon": "music",
    "pillar": "applet",
    "pillars": ["applet"],
    "stationeryKind": "micro_applet",
    "version": "1.0.0",
    "provenance": "ai_synthesized",
    "featured": true,
    "tags": ["spotify", "micro-applet", "practice", "music", "looper"],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v2",
      "originalPrompt": "Add an A-B practice section looper over Spotify so I can mark A and B on a guitar solo, loop it at 0.75x or 0.9x tempo, and count practice reps."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "spotify",
    "packages": ["com.spotify.music"],
    "excludeSensitiveCategories": true
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": true,
    "triggers": [{ "kind": "manual_qs_tap" }]
  },
  "capabilities": [
    {
      "capability": "applet.sandbox_host",
      "tier": 0,
      "rationale": "Mounts the bounded deterministic A-B Practice Looper card (<=340x260dp) with touch passthrough outside the card."
    },
    {
      "capability": "media.session_control",
      "tier": 1,
      "rationale": "Reads active track position and dispatches allowlisted seek/tempo bridge intents to Spotify MediaSession."
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": {
      "surface": "#FFFFFF",
      "ink": "#1A1A1A",
      "secondaryInk": "#535353",
      "border": "#1A1A1A",
      "accentFill": "#F5F5F5"
    },
    "motion": { "targetRefreshHz": 60, "enterDurationMs": 140, "easing": "solos_soft" }
  },
  "spatialPlacement": {
    "layoutMode": "floating_card",
    "boundsPct": { "x": 0.08, "y": 0.56, "w": 0.84, "h": 0.25 },
    "semanticRegionLabel": "Spotify · Above Transport",
    "draggable": true,
    "minimizable": true,
    "snapToEdges": true,
    "avoidSystemBars": true,
    "orientationAdaptive": true
  },
  "dataFlowPolicy": {
    "taintLevel": "APP_CONTEXT",
    "allowExternalExfiltration": false,
    "excludeBankingAndAuth": true,
    "forbidFlagSecureCapture": true,
    "forbidLockscreenRead": true,
    "stripPasswordAndOtpFields": true,
    "requireVisualStagingForExternalWrites": false,
    "taintRules": [
      {
        "source": "media_metadata",
        "taintLevel": "APP_CONTEXT",
        "allowedSinks": ["in_app_overlay_only"],
        "forbiddenSinks": ["unlisted_http", "background_silent_upload", "third_party_analytics"],
        "requireUserConfirm": false
      }
    ],
    "nutritionLabel": {
      "reads": "Active Spotify track title & playback timestamp",
      "writes": "MediaSession seek/tempo commands on explicit button tap",
      "network": "None (100% deterministic local state machine)",
      "undoable": true
    }
  },
  "microApplet": {
    "appletId": "spotify_ab_looper",
    "title": "A-B Practice Looper",
    "subtitle": "Bounded Practice Card",
    "runtimeGate": "v2_bounded_card",
    "touchPassthroughOutside": true,
    "sandboxBudget": {
      "forbidEval": true,
      "forbidBytecodeAndWebView": true,
      "forbidFullScreenTouchHijack": true,
      "forbidDirectNetwork": true,
      "humanTriggeredWritesOnly": true,
      "maxStateVars": 20,
      "maxWidgets": 32,
      "maxReducerDurationMs": 100,
      "maxCardWidthDp": 340,
      "maxCardHeightDp": 260,
      "maxTimerIntervalMs": 500
    },
    "state": {
      "pointASec": 42,
      "pointBSec": 78,
      "playheadSec": 42,
      "durationSec": 214,
      "loopEnabled": true,
      "tempo": 0.9,
      "reps": 0
    },
    "computed": [
      { "id": "loopSpanSec", "op": "diff", "inputs": ["pointBSec", "pointASec"] },
      { "id": "playheadLabel", "op": "format_mmss", "inputs": ["playheadSec"] }
    ],
    "actions": [
      {
        "id": "set_point_a",
        "label": "Set A",
        "reducers": [
          { "op": "set", "targetVar": "pointASec", "fromVar": "playheadSec" },
          { "op": "emit_bridge", "bridgeIntent": "media_seek_ab", "bridgePayloadTemplate": { "a": "{{pointASec}}", "b": "{{pointBSec}}" } }
        ]
      },
      {
        "id": "set_point_b",
        "label": "Set B",
        "reducers": [
          { "op": "set", "targetVar": "pointBSec", "fromVar": "playheadSec" },
          { "op": "emit_bridge", "bridgeIntent": "media_seek_ab", "bridgePayloadTemplate": { "a": "{{pointASec}}", "b": "{{pointBSec}}" } }
        ]
      },
      {
        "id": "toggle_loop",
        "label": "Loop A-B",
        "reducers": [
          { "op": "toggle", "targetVar": "loopEnabled" }
        ]
      },
      {
        "id": "set_tempo",
        "label": "Tempo",
        "reducers": [
          { "op": "clamp", "targetVar": "tempo", "min": 0.5, "max": 1.5 },
          { "op": "emit_bridge", "bridgeIntent": "media_set_tempo", "bridgePayloadTemplate": { "tempo": "{{tempo}}" } }
        ]
      },
      {
        "id": "bump_rep",
        "label": "+1 Rep",
        "reducers": [
          { "op": "increment", "targetVar": "reps", "delta": 1 }
        ]
      },
      {
        "id": "reset_reps",
        "label": "Reset",
        "reducers": [
          { "op": "reset", "targetVar": "reps", "value": 0 }
        ]
      },
      {
        "id": "tick_playhead",
        "reducers": [
          { "op": "increment", "targetVar": "playheadSec", "delta": 0.5 }
        ]
      }
    ],
    "timers": [
      { "id": "loop_progress_tick", "intervalMs": 500, "enabledWhenVar": "loopEnabled", "actionId": "tick_playhead" }
    ],
    "widgets": [
      { "id": "ab_wave", "type": "waveform_ab", "label": "Section A-B", "aVar": "pointASec", "bVar": "pointBSec", "posVar": "playheadSec", "max": 214, "colorToken": "#1A1A1A" },
      {
        "id": "ab_controls",
        "type": "button_row",
        "buttons": [
          { "label": "Set A", "actionId": "set_point_a", "emphasis": "secondary" },
          { "label": "Set B", "actionId": "set_point_b", "emphasis": "secondary" },
          { "label": "Loop A-B", "actionId": "toggle_loop", "activeWhenVar": "loopEnabled", "emphasis": "primary" }
        ]
      },
      { "id": "tempo_seg", "type": "segment_bar", "label": "Tempo", "bindVar": "tempo", "options": [0.75, 0.9, 1.0, 1.25], "unit": "x", "actionId": "set_tempo" },
      { "id": "rep_stepper", "type": "stepper", "label": "Practice Reps", "bindVar": "reps", "min": 0, "max": 99, "step": 1, "actionId": "bump_rep" },
      { "id": "span_metric", "type": "metric", "label": "Loop Window", "bindComputed": "loopSpanSec", "unit": "s", "colorToken": "#535353" }
    ],
    "allowedBridges": ["media_seek_ab", "media_set_tempo", "toast"]
  },
  "liveControls": [
    { "paramPath": "microApplet.state.tempo", "label": "Default Tempo", "controlType": "segmented", "options": ["0.75", "0.9", "1.0", "1.25"], "unit": "x", "unlockedOnImport": true },
    { "paramPath": "microApplet.sandboxBudget.maxCardWidthDp", "label": "Card Width", "controlType": "slider", "min": 240, "max": 380, "step": 20, "unit": "dp", "unlockedOnImport": true }
  ],
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "pause_visual_keep_state"
  }
}
```

---

### Recipe V2-3 (Pillar 4 — New Output & Cross-App Pipe): Kindle → Anki Cloze Flashcard Pipe + Personal OS Memory Vault

- **User Prompt:** *"Pipe my highlighted Kindle passage straight into an Anki Cloze flashcard with book and page citation, show a quick preview before sending, and save the highlight into my Personal Memory Vault."*

```json
{
  "schemaVersion": "solshim/2.0",
  "metadata": {
    "id": "kindle.pipe.highlight_to_anki_cloze",
    "name": "Kindle -> Anki Cloze Pipe + Memory",
    "shortLabel": "Kindle->Anki",
    "subtitle": "Cloze card + Vault",
    "description": "Extracts active Kindle highlight and citation, stages an editable Cloze flashcard preview, dispatches to AnkiDroid, and records the quote in the local Personal OS Memory Vault with 1-tap Undo.",
    "icon": "layers",
    "pillar": "pipe",
    "pillars": ["pipe"],
    "stationeryKind": "output_pipe",
    "version": "1.0.0",
    "provenance": "ai_synthesized",
    "featured": true,
    "tags": ["kindle", "anki", "pipe", "memory-vault", "cloze"],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v2",
      "originalPrompt": "Pipe my highlighted Kindle passage straight into an Anki Cloze flashcard with book and page citation, show a quick preview before sending, and save the highlight into my Personal Memory Vault."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "kindle",
    "packages": ["com.amazon.kindle"],
    "excludeSensitiveCategories": true
  },
  "lifecycle": {
    "toggleable": false,
    "defaultActive": false,
    "scope": "one_shot",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": false,
    "triggers": [
      { "kind": "manual_qs_tap" },
      { "kind": "stylus_barrel_clutch" }
    ]
  },
  "capabilities": [
    {
      "capability": "screen.semantic_read",
      "tier": 2,
      "optional": true,
      "rationale": "Reads active highlighted passage and book title from Kindle Display-0 tree.",
      "scopeConstraints": { "allowedPackages": ["com.amazon.kindle"], "redactPasswordFields": true }
    },
    {
      "capability": "clipboard.bridge",
      "tier": 2,
      "rationale": "Falls back cleanly to copied highlight when Kindle renders via opaque canvas."
    },
    {
      "capability": "pipe.cross_app_dispatch",
      "tier": 2,
      "rationale": "Runs the staged Kindle -> Anki cross-app pipe with 1-tap Undo.",
      "scopeConstraints": {
        "allowedPackages": ["com.ichi2.anki"],
        "allowedPipeSinks": ["anki_intent", "memory_vault", "clipboard_ttl"]
      }
    },
    {
      "capability": "memory.vault_write",
      "tier": 2,
      "rationale": "Saves the cited quote under the book record in local-first Personal OS Memory Vault.",
      "scopeConstraints": { "allowedMemoryEntityTypes": ["book", "flashcard"] }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": { "surface": "#FFFFFF", "ink": "#1A1A1A", "secondaryInk": "#535353", "border": "#1A1A1A" }
  },
  "dataFlowPolicy": {
    "taintLevel": "SENSITIVE_PERSONAL",
    "allowExternalExfiltration": false,
    "excludeBankingAndAuth": true,
    "forbidFlagSecureCapture": true,
    "forbidLockscreenRead": true,
    "stripPasswordAndOtpFields": true,
    "requireVisualStagingForExternalWrites": true,
    "requireExplicitConsentForCrossAppPipe": true,
    "taintRules": [
      {
        "source": "screen_a11y_text",
        "taintLevel": "SENSITIVE_PERSONAL",
        "allowedSinks": ["anki_intent", "memory_vault", "clipboard_ttl"],
        "forbiddenSinks": ["unlisted_http", "background_silent_upload", "third_party_analytics"],
        "maxPayloadBytes": 8192,
        "requireUserConfirm": true
      }
    ],
    "nutritionLabel": {
      "reads": "Active Kindle highlight & book citation (or clipboard fallback)",
      "writes": "AnkiDroid Cloze card + local Memory Vault book record",
      "network": "None (100% local Android Intent & encrypted local vault)",
      "undoable": true
    }
  },
  "outputPipes": [
    {
      "pipeId": "kindle_to_anki",
      "name": "Kindle Highlight -> Anki Cloze + Book Vault",
      "sourceAdapter": {
        "kind": "a11y_selection",
        "sourcePackages": ["com.amazon.kindle"],
        "selectors": [
          { "key": "kindle_highlight", "semanticRole": "selected_text", "accessKind": "read" }
        ],
        "fallbackToClipboard": true,
        "taintLabel": "screen_a11y_text"
      },
      "entityExtractor": {
        "mode": "on_device_llm",
        "entitySchema": "cloze_flashcard",
        "redactPiiBeforeCloud": true,
        "fields": [
          { "key": "cloze_front", "label": "Cloze Card Front", "required": true, "editableInStaging": true },
          { "key": "cloze_hint", "label": "Cloze Hint", "required": false, "editableInStaging": true, "defaultTemplate": "Key concept" },
          { "key": "source_book", "label": "Book Title", "required": true, "editableInStaging": true },
          { "key": "page_ref", "label": "Page / Location", "required": false, "editableInStaging": true },
          { "key": "anki_deck", "label": "Anki Deck", "required": true, "editableInStaging": true, "defaultTemplate": "Reading" }
        ]
      },
      "consentPolicy": {
        "mode": "visual_staging_preview",
        "stagingTimeoutHintMs": 2000,
        "allowFieldEditBeforeSend": true,
        "requireUndoHandle": true,
        "recordInPipeHistory": true
      },
      "sinks": [
        {
          "sinkId": "anki_droid_cloze",
          "kind": "anki_intent",
          "targetPackage": "com.ichi2.anki",
          "intentAction": "android.intent.action.SEND",
          "payloadMapping": {
            "subject": "{{anki_deck}} · {{source_book}} ({{page_ref}})",
            "text": "{{cloze_front}} [Hint: {{cloze_hint}}]"
          },
          "fallbackKind": "local_outbox_and_share",
          "rollbackStrategy": "archive_local_entry"
        },
        {
          "sinkId": "memory_vault_book",
          "kind": "memory_vault",
          "payloadMapping": {
            "entityType": "book",
            "title": "{{source_book}}",
            "note": "{{cloze_front}} ({{page_ref}})"
          },
          "fallbackKind": "memory_vault_only",
          "rollbackStrategy": "revert_memory_revision"
        }
      ],
      "memoryVaultBindings": {
        "vaultVersion": "2.0.0",
        "storageMode": "local_first_encrypted",
        "forbidCloudSyncWithoutOptIn": true,
        "writes": [
          { "entityType": "book", "mergeStrategy": "append_highlight", "requireConsent": true, "undoable": true }
        ]
      }
    }
  ],
  "memoryBindings": {
    "vaultVersion": "2.0.0",
    "storageMode": "local_first_encrypted",
    "forbidCloudSyncWithoutOptIn": true,
    "writes": [
      { "entityType": "book", "mergeStrategy": "append_highlight", "requireConsent": true, "undoable": true }
    ]
  },
  "liveControls": [
    { "paramPath": "outputPipes[0].consentPolicy.mode", "label": "Confirm Mode", "controlType": "segmented", "options": ["visual_staging_preview", "explicit_confirm_dialog", "trusted_with_undo_toast"], "unlockedOnImport": true }
  ],
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "teardown"
  }
}
```

---

### Recipe V2-4 (Pillar 1 — New Input): Calendar → Voice-to-Action Batch Rescheduler & Status Ping

- **User Prompt:** *"Let me speak a natural command over Calendar like 'push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late', preview the exact batch mutations first, and apply with 1-tap Undo."*

```json
{
  "schemaVersion": "solshim/2.0",
  "metadata": {
    "id": "calendar.input.voice_batch_rescheduler",
    "name": "Voice Schedule Commander",
    "shortLabel": "Voice Plan",
    "subtitle": "Speak -> Stage -> Apply",
    "description": "Parses natural-language scheduling and status-ping voice commands over Calendar into a staged, previewable batch mutation plan with 1-tap Apply and Undo.",
    "icon": "mic",
    "pillar": "input",
    "pillars": ["input"],
    "stationeryKind": "input_modality",
    "version": "1.0.0",
    "provenance": "ai_synthesized",
    "featured": true,
    "tags": ["calendar", "voice", "input", "batch", "reschedule"],
    "author": {
      "kind": "user_ai",
      "synthesizerModel": "solos-shim-forge-v2",
      "originalPrompt": "Let me speak a natural command over Calendar like 'push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late', preview the exact batch mutations first, and apply with 1-tap Undo."
    }
  },
  "target": {
    "matchMode": "exact",
    "appId": "calendar",
    "packages": ["com.google.android.calendar"],
    "excludeSensitiveCategories": true
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": false,
    "triggers": [
      { "kind": "manual_qs_tap" },
      { "kind": "voice_push_to_talk" }
    ]
  },
  "capabilities": [
    {
      "capability": "overlay.draw",
      "tier": 0,
      "rationale": "Displays the Voice-to-Action Commander modal and 2-second Visual Staging Plan."
    },
    {
      "capability": "voice.speech_capture",
      "tier": 1,
      "rationale": "Captures foreground push-to-talk speech only while the Voice Commander modal is open (zero background listening).",
      "scopeConstraints": { "requireForegroundMicIndicator": true }
    },
    {
      "capability": "memory.vault_read",
      "tier": 1,
      "optional": true,
      "rationale": "Resolves participant names like 'Rachel' against local Personal OS Memory Vault records.",
      "scopeConstraints": { "allowedMemoryEntityTypes": ["person", "commitment"] }
    },
    {
      "capability": "intent.launch",
      "tier": 2,
      "rationale": "Dispatches confirmed Calendar mutations and status ping drafts via allowlisted Intents.",
      "scopeConstraints": {
        "allowedIntentSchemes": ["googlecalendar", "mailto"],
        "allowedIntentActions": ["android.intent.action.EDIT", "android.intent.action.INSERT", "android.intent.action.SENDTO"]
      }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": { "surface": "#FFFFFF", "ink": "#1A1A1A", "secondaryInk": "#535353", "border": "#1A1A1A" }
  },
  "spatialPlacement": {
    "layoutMode": "modal_sheet",
    "boundsPct": { "x": 0.06, "y": 0.22, "w": 0.88, "h": 0.56 },
    "draggable": false,
    "minimizable": false,
    "orientationAdaptive": true
  },
  "dataFlowPolicy": {
    "taintLevel": "SENSITIVE_PERSONAL",
    "allowExternalExfiltration": false,
    "excludeBankingAndAuth": true,
    "forbidFlagSecureCapture": true,
    "forbidLockscreenRead": true,
    "stripPasswordAndOtpFields": true,
    "requireVisualStagingForExternalWrites": true,
    "taintRules": [
      {
        "source": "voice_transcript",
        "taintLevel": "SENSITIVE_PERSONAL",
        "allowedSinks": ["calendar_contract_intent", "in_app_draft_reply", "memory_vault"],
        "forbiddenSinks": ["unlisted_http", "background_silent_upload", "third_party_analytics"],
        "maxPayloadBytes": 4096,
        "requireUserConfirm": true
      }
    ],
    "nutritionLabel": {
      "reads": "Push-to-talk voice transcript + local participant memory hints",
      "writes": "Staged Calendar reschedules & status ping drafts (1-tap Undo)",
      "network": "None (on-device VoiceCommandRouter)",
      "undoable": true
    }
  },
  "inputs": [
    {
      "modality": "voice_commander",
      "title": "Voice Schedule Commander",
      "placeholder": "Speak or pick a batch schedule command...",
      "speechBackend": "on_device_speech",
      "requireVisualStaging": true,
      "allowOneTapUndo": true,
      "confidenceThreshold": 0.78,
      "maxStepsPerPlan": 6,
      "allowedMutationOps": ["reschedule_event", "create_event", "send_ping", "append_note", "set_timer"],
      "exampleCommands": [
        "Push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late",
        "Block 90 minutes of deep work tomorrow morning before 11am",
        "Move my 4pm sync to Friday 10am and add agenda note"
      ]
    }
  ],
  "memoryBindings": {
    "vaultVersion": "2.0.0",
    "storageMode": "local_first_encrypted",
    "forbidCloudSyncWithoutOptIn": true,
    "reads": [
      { "entityTypes": ["person", "commitment"], "matchBy": "active_participant", "maxResults": 4 }
    ]
  },
  "liveControls": [
    { "paramPath": "inputs[0].confidenceThreshold", "label": "Min Confidence", "controlType": "slider", "min": 0.55, "max": 0.95, "step": 0.05, "unlockedOnImport": true },
    { "paramPath": "inputs[0].maxStepsPerPlan", "label": "Max Actions", "controlType": "slider", "min": 2, "max": 8, "step": 1, "unlockedOnImport": true }
  ],
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "teardown"
  }
}
```

---

### Recipe V2-5 (Inductive Archetype Generalization — `word_doc_editor`): Any Document Editor → Monochrome Track-Changes Redline Lens + Obligation Pipe

- **Generalization Proof (`target.matchMode: "archetype"`):** Zero hardcoded single-vendor lock-in — binds automatically to **Microsoft Word**, **Google Docs**, **Collabora Office**, or any unseen `.docx` editor via `archetypes: ["word_doc_editor"]` and MIME signal `application/vnd.openxmlformats-officedocument.wordprocessingml.document`. Converts unreadable monochrome red/blue Track Changes into crisp typographic redlines + pipes extracted contract deadlines to Todoist/Calendar!

```json
{
  "schemaVersion": "solshim/2.0",
  "metadata": {
    "id": "archetype.word_redline_diff_and_obligations",
    "name": "Track-Changes Redline Lens + Obligation Pipe",
    "shortLabel": "Redline Lens",
    "subtitle": "Mono diffs + Deadlines",
    "description": "Remaps color-coded Word/Docs Track Changes into unambiguous monochrome underlines, strikethroughs, and author margin pills, and pipes extracted contract obligations to Todoist/Calendar.",
    "icon": "layers",
    "pillar": "composite",
    "pillars": ["view", "pipe"],
    "stationeryKind": "view_lens",
    "version": "1.0.0",
    "provenance": "preset",
    "featured": true,
    "tags": ["word", "redline", "legal", "archetype", "track-changes"],
    "author": {
      "kind": "system",
      "synthesizerModel": "solos-shim-forge-v2",
      "originalPrompt": "Make Microsoft Word Track Changes and redlines crystal clear on 8-bit grayscale LivePaper and let me pipe contract deadlines straight into Calendar and Todoist."
    }
  },
  "target": {
    "matchMode": "archetype",
    "archetypes": ["word_doc_editor"],
    "archetypeSignals": {
      "mimeTypes": [
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/msword"
      ],
      "viewTreeHints": ["Track Changes", "Reviewing", "Comments"]
    },
    "excludeSensitiveCategories": true
  },
  "lifecycle": {
    "toggleable": true,
    "defaultActive": false,
    "scope": "app_session",
    "slotPlacement": { "page": 1, "preferredSlotIndex": 0 },
    "keepAliveOnShadeOpen": true,
    "triggers": [{ "kind": "manual_qs_tap" }]
  },
  "capabilities": [
    {
      "capability": "display.chroma_remap",
      "tier": 1,
      "rationale": "Applies 120Hz semantic color-to-grayscale redline styling (double-underline insertions, hatched deletions, author margin pills)."
    },
    {
      "capability": "document.region_extract",
      "tier": 2,
      "rationale": "Captures circled clause text and document/section anchor for obligation extraction."
    },
    {
      "capability": "pipe.cross_app_dispatch",
      "tier": 2,
      "rationale": "Pipes staged contract deadlines into Calendar and Todoist with 1-tap Undo.",
      "scopeConstraints": {
        "allowedPipeSinks": ["todoist_api_v1", "calendar_contract_intent", "memory_vault"]
      }
    }
  ],
  "appearance": {
    "displayProfile": "dc1_livepaper_grayscale",
    "forbidEpdWorkarounds": true,
    "honorDarkModeInversion": true,
    "contrastMinRatio": 7.0,
    "tokens": { "surface": "#FFFFFF", "ink": "#1A1A1A", "secondaryInk": "#535353", "border": "#1A1A1A", "accentFill": "#F5F5F5" }
  },
  "spatialPlacement": {
    "layoutMode": "docked_margin_right",
    "boundsPct": { "x": 0.66, "y": 0.08, "w": 0.32, "h": 0.84 },
    "semanticRegionLabel": "Document · Right Redline Gutter",
    "draggable": true,
    "minimizable": true,
    "orientationAdaptive": true
  },
  "dataFlowPolicy": {
    "taintLevel": "SENSITIVE_PERSONAL",
    "allowExternalExfiltration": false,
    "excludeBankingAndAuth": true,
    "forbidFlagSecureCapture": true,
    "forbidLockscreenRead": true,
    "stripPasswordAndOtpFields": true,
    "requireVisualStagingForExternalWrites": true,
    "requireExplicitConsentForCrossAppPipe": true,
    "taintRules": [
      {
        "source": "document_region_crop",
        "taintLevel": "SENSITIVE_PERSONAL",
        "allowedSinks": ["in_app_overlay_only", "todoist_api_v1", "calendar_contract_intent", "memory_vault"],
        "forbiddenSinks": ["unlisted_http", "background_silent_upload", "third_party_analytics"],
        "maxPayloadBytes": 16384,
        "requireUserConfirm": true
      }
    ],
    "nutritionLabel": {
      "reads": "Active document redline spans & circled clause region (local)",
      "writes": "Monochrome margin overlay + opt-in Calendar/Todoist obligations",
      "network": "None (allowlisted Todoist OAuth only on explicit Send)",
      "undoable": true
    }
  },
  "views": [
    {
      "viewKind": "redline_diff_lens",
      "title": "Monochrome Redline Diff",
      "semanticMode": "word_track_changes",
      "insertionStyle": "double_underline_bold",
      "deletionStyle": "strikethrough_os400",
      "showAuthorMarginPills": true,
      "extractObligationsToPipe": "word_clause_to_obligations",
      "allowVoiceMarginComment": true,
      "touchPassthroughOutside": true
    }
  ],
  "outputPipes": [
    {
      "pipeId": "word_clause_to_obligations",
      "name": "Contract Clause -> Obligations & Deadlines",
      "sourceAdapter": {
        "kind": "document_region_crop",
        "documentAnchor": {
          "capturePixelCropPng": true,
          "cropFormat": "png_grayscale_8bit",
          "includeDocumentUri": true,
          "includePageOrClauseRef": true
        },
        "fallbackToClipboard": true,
        "taintLabel": "document_region_crop"
      },
      "entityExtractor": {
        "mode": "on_device_llm",
        "entitySchema": "contract_obligation_batch",
        "redactPiiBeforeCloud": true,
        "fields": [
          { "key": "obligation_summary", "label": "Obligation", "required": true, "editableInStaging": true },
          { "key": "due_date", "label": "Deadline Date", "required": true, "editableInStaging": true },
          { "key": "clause_ref", "label": "Section / Clause", "required": true, "editableInStaging": true }
        ]
      },
      "consentPolicy": {
        "mode": "visual_staging_preview",
        "stagingTimeoutHintMs": 2000,
        "allowFieldEditBeforeSend": true,
        "requireUndoHandle": true,
        "recordInPipeHistory": true
      },
      "sinks": [
        {
          "sinkId": "calendar_deadline",
          "kind": "calendar_contract_intent",
          "intentAction": "android.intent.action.INSERT",
          "payloadMapping": {
            "title": "[Contract {{clause_ref}}] {{obligation_summary}}",
            "beginDate": "{{due_date}}"
          },
          "fallbackKind": "local_outbox_and_share",
          "rollbackStrategy": "archive_local_entry"
        },
        {
          "sinkId": "memory_vault_doc",
          "kind": "memory_vault",
          "payloadMapping": {
            "entityType": "document",
            "title": "{{clause_ref}}",
            "note": "{{obligation_summary}} (Due {{due_date}})"
          },
          "fallbackKind": "memory_vault_only",
          "rollbackStrategy": "revert_memory_revision"
        }
      ]
    }
  ],
  "liveControls": [
    { "paramPath": "views[0].insertionStyle", "label": "Insertions", "controlType": "segmented", "options": ["double_underline_bold", "solid_pill_os900", "bracketed_mono"], "unlockedOnImport": true },
    { "paramPath": "views[0].deletionStyle", "label": "Deletions", "controlType": "segmented", "options": ["strikethrough_os400", "hatched_box_os150", "collapsed_chip"], "unlockedOnImport": true },
    { "paramPath": "views[0].showAuthorMarginPills", "label": "Author Pills", "controlType": "toggle", "unlockedOnImport": true }
  ],
  "teardown": {
    "restoreDisplayBrightness": false,
    "restoreAmberWarmth": false,
    "restoreSystemSettings": [],
    "dismissOverlaysOnExit": true,
    "onProcessDeathRestore": true,
    "onAppBackgroundAction": "pause_visual_keep_state"
  }
}
```
