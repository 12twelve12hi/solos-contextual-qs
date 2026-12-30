# Sol:OS Contextual Quick Settings — Architecture & Interaction Spec

**Project:** `solos-contextual-qs`  
**Target Hardware:** Daylight Computer DC1 (LivePaper Reflective/Transflective LCD)  
**Operating System:** Sol:OS (Android 13 / AOSP 13 → 16+ portable overlay architecture)  
**Shared Catalog:** [`spec/contextual-shortcuts.json`](./contextual-shortcuts.json)

---

## 1. Hardware & Visual Foundation (Daylight DC1 LivePaper)

The Daylight Computer DC1 uses a **LivePaper custom Reflective / Transflective LCD** — **never** an Electronic Paper Display (EPD) or E-Ink panel.

| Property | Canonical Value | Engineering Implication |
|---|---|---|
| Display Technology | Reflective / Transflective LCD (LivePaper) | Zero microcapsules, zero ghosting, zero waveform flashes. Never broadcast `ACTION_REFRESH_SCREEN` or add modal dismissal pauses. |
| Refresh Rate | Native **60 Hz – 120 Hz** | Fluid, physics-driven horizontal paging, real-time slider scrubbing, and sub-16ms keyboard/touch latency via standard Android `SurfaceFlinger` + `Choreographer` + HWUI/Skia. |
| Color Depth | **8-bit Grayscale (256 discrete levels)** | Rely on crisp luminance steps, hairline borders, and typographic hierarchy rather than hue. |
| Physical Panel | `1200 × 1600 px` (~190.4 dpi) | Never used for app layout; 8 px outer perimeter is masked by rounded bezel ink. |
| Active Logical Viewport (`OVR`) | **`1184 × 1584 px`** (`+8 px` inset on all 4 sides) | Every window, screenshot, overlay, and Light Ring frame targets `1184 × 1584` (`logicalFrame`). |
| Frontlight & Warmth | Pure paper-white ↔ Pure amber LED dual-channel | Brightness: `Settings.System.SCREEN_BRIGHTNESS` (`0..255`) or `LayoutParams.screenBrightness` (`0f..1f`). Warmth: `Settings.System.screen_brightness_amber_rate = 256 + amber` (`256` = paper white, `511` = full amber; note `LightsService` re-reads warmth on brightness change). |

### Official Sol:OS Neutral Token Scale

Both the Android DC1 implementation and the interactive Web Simulator MUST use these exact grayscale tokens:

| Token | Value | Role |
|---|---|---|
| `--os-0` | `#FFFFFF` | Base paper ground, pure Light Ring illumination |
| `--os-50` | `#F7F7F7` | Card & inactive tile surface |
| `--os-100` | `#DCD5C9` / `rgba(0,0,0,0.08)` | Hairline borders & panel dividers |
| `--os-150` | `#F5F5F5` | Recessed slider track & pager well |
| `--os-200` | `#CCCCCC` | Disabled controls & inactive page dots |
| `--os-300` | `#858585` | Tertiary labels, timestamps, metadata |
| `--os-400` | `#535353` | Secondary text ink & inactive icons |
| `--os-800` | `#343434` | Pressed states & dark pill accents |
| `--os-900` | `#1A1A1A` | Primary text ink, active tile fill (Day theme) |
| `--os-1000` | `#000000` | Max black ink & high-contrast strokes |

---

## 2. Core UX & Interaction Specification

### 2.1 Split Quick Settings Panel Layout

When the user pulls down the Sol:OS Quick Settings shade from the top of the `1184 × 1584` viewport, the panel slides smoothly at 60–120 fps (`CubicBezier(0.22, 1, 0.36, 1)`, 220 ms) and displays:

```
┌──────────────────────────────────────────────────────────────────────┐
│  HEADER: 9:41 PM · Tue, Dec 29        [Active App: Zoom]   86% 🔋    │
├──────────────────────────────────────────────────────────────────────┤
│  ☀ Light   [━━━━━━━━━━━━━━●━━━━━━━━] 78%                             │
│  ◐ Warmth  [━━━━━━●━━━━━━━━━━━━━━━━] Paper ↔ Amber                   │
├──────────────────────────────────┬───────────────────────────────────┤
│  LEFT 6 (Swipeable Horizontal    │  RIGHT 6 (Anchored System         │
│  Pager · 2 cols × 3 rows)        │  Settings · 2 cols × 3 rows)      │
│                                  │                                   │
│  Header: [Pinned | Zoom | AI]    │  Header: System                   │
│  ● ○ ○   (60-120Hz swipe)        │                                   │
│                                  │                                   │
│  ┌────────────┐ ┌────────────┐   │  ┌────────────┐ ┌────────────┐    │
│  │  Slot 0    │ │  Slot 1    │   │  │   Wi-Fi    │ │ Bluetooth  │    │
│  ├────────────┤ ├────────────┤   │  ├────────────┤ ├────────────┤    │
│  │  Slot 2    │ │  Slot 3    │   │  │   Quiet    │ │   Dark     │    │
│  ├────────────┤ ├────────────┤   │  ├────────────┤ ├────────────┤    │
│  │  Slot 4    │ │  Slot 5    │   │  │  Rotation  │ │  Airplane  │    │
│  └────────────┘ └────────────┘   │  └────────────┘ └────────────┘    │
│  ← Swipe left for Zoom shims →   │  (Always stationary during swipe) │
├──────────────────────────────────┴───────────────────────────────────┤
│  ACTIVE SHIM CONTROLS BAR (appears when a configurable shim is ON)   │
│  e.g. Light Ring: Thickness [──●──] 36dp · Boost [ON] · White [ON]   │
├──────────────────────────────────────────────────────────────────────┤
│  FOOTER: [✦ Customize / + AI]   [Active App Switcher]   [Settings]   │
└──────────────────────────────────────────────────────────────────────┘
```

### 2.2 Independent Split Behavior (Left Pager vs. Anchored Right 6)

- **Right 6 (`systemSettings`) — Anchored:**
  - Always stays pinned in place: **Wi-Fi**, **Bluetooth**, **Quiet (DND)**, **Dark (Invert)**, **Rotation Lock**, **Airplane**.
  - Never scrolls or shifts when the user swipes the Left 6 grid, preserving muscle memory for core hardware toggles.
  - Tap toggles state; long-press opens detail/system sheet.
- **Left 6 — Horizontal Swipeable Pager (3 Pages):**
  - Smooth 60–120 Hz gesture-driven paging (`ViewPager2` / custom physics scroller on Android; pointer-drag + scroll-snap + arrow-key support on Web).
  - **Page 0 — Pinned Apps:** 6 global app launchers (Zoom, Todoist, Calendar, Email, Spotify, Kindle). Tap launches/switches app and dismisses shade.
  - **Page 1 — Active App Contextual Shortcuts (`apps[activeAppId].defaults`):**
    - Automatically bound to whichever app is currently open in the foreground (e.g., `us.zoom.videomeetings` → **Zoom**).
    - Displays an **App Context Badge** (`Zoom · In Call`) and 6 pre-suggested, high-utility contextual actions/widgets/shims tailored specifically to that app.
    - Tapping a tile executes or toggles its declarative shim immediately (active shims invert to `--os-900` fill with `--os-0` text/icon and show a live indicator dot).
    - For shims with live parameters (such as **Light Ring** thickness & frontlight boost), activating the shim reveals a compact **Live Shim Tuning Strip** inside the shade so the user can dial thickness/intensity without leaving Quick Settings.
  - **Page 2 — Custom AI Shims & Automations (Per-App):**
    - Displays user-generated or pinned custom shims for the active app (up to 5 custom slots) plus a permanent **`+ Ask AI`** tile in the next open slot (or bottom-right slot when full).
    - Gives per-app AI shims a calm, predictable, first-class OS home instead of burying them in a separate launcher or chat app.
  - **Page Indicators & Hints:**
    - 3 crisp pagination dots (`● ○ ○`) + subtle page label (`Pinned` / `<App Name>` / `AI Shims`) above the Left 6 grid.
    - Clicking/tapping a dot or page tab also animates directly to that page (keyboard accessible via `←` / `→` or `1` / `2` / `3`).

### 2.3 Slot Customization & Natural-Language AI Shim Studio

Every slot on **Page 1 (Contextual)** and **Page 2 (Custom AI)** is customizable:

1. **Trigger:** Long-press (~400 ms) any contextual tile, click its subtle `⋯` customize corner handle, or tap **`+ Ask AI`** on Page 2.
2. **Customize Sheet (2 Tabs):**
   - **Tab A — Swap from Library:** Shows the active app's `alternates` catalog (3–4 curated swap-in shims per app) plus any previously created custom shims. One tap swaps the tile into the chosen slot (persisted per-app in `SharedPreferences` / `localStorage`).
   - **Tab B — Ask AI to Build a Shim:**
     - Prompt input field (with 3 one-tap inspiration chips tailored to the active app, e.g., for Zoom: *"64dp studio light ring"*, *"15m coaching pace bar"*, *"Rachel session notes drawer"*).
     - **Offline-First Deterministic Synthesizer (`aiRecipes`):** Parses natural-language intent + numeric parameters (thickness in `dp`/`px`, duration in `min`, speed in `wpm`, opacity/dimming %, custom title) and immediately synthesizes a valid Declarative Shim JSON object — zero API key required.
     - **Optional Live LLM Hook:** If an API endpoint/key is configured in settings, sends the prompt + active app metadata + Declarative Shim JSON Schema to the model, validates the returned JSON against the schema, and falls back gracefully to `aiRecipes` on error/offline.
     - Shows a **Live Preview Card** (icon, label, shim type badge, config summary) with **"Bind to Slot"** and **"Test Now"** buttons.

---

## 3. Declarative Shim Schema (Shared Android + Web Contract)

Both the Android DC1 app and the Web Simulator read the exact same `spec/contextual-shortcuts.json` file and dispatch shims through a unified `ShimEngine` keyed by `shim.type`.

### 3.1 Tile Envelope

```ts
interface ContextualTile {
  id: string;                  // Unique stable ID (e.g., "zoom_light_ring")
  label: string;               // 1–2 word tile title (max ~16 chars)
  subtitle: string;            // Live or default short subtitle (e.g., "Face fill · 36dp")
  icon: string;                // Semantic icon key mapped to vector glyphs
  description: string;         // Human-readable explanation shown in customizer / tooltip
  featured?: boolean;          // Hero highlight (e.g., Zoom Light Ring)
  toggleable: boolean;         // true = stateful ON/OFF shim; false = one-shot trigger
  defaultActive?: boolean;     // Initial toggle state (default false)
  source?: "preset" | "alternate" | "ai"; // Provenance badge
  shim: ShimPayload;
}
```

### 3.2 Six Executable Shim Primitives (`shim.type`)

| `shim.type` | Surface | Touch Behavior | Use Cases | Key `config` Fields |
|---|---|---|---|---|
| `light_ring` | Full-screen 4-edge perimeter frame | **Full touch-passthrough** (`FLAG_NOT_TOUCHABLE`) | Zoom night face illumination, Kindle subtle margin light | `thicknessDp`, `minThicknessDp`, `maxThicknessDp`, `innerCornerRadiusDp`, `color`, `opacity`, `boostBrightness`, `targetBrightness`, `amberRateTarget`, `restoreOnDisable` |
| `overlay_bar` | Floating pill / top or bottom HUD strip | Interactive pill; passthrough everywhere else | Call pace timer, Pomodoro sprint, Reading WPM pacer, Anki sec/card pace, Spotify ±15s / sleep timer | `position`, `mode`, `durationMinutes`, `targetWpm`, `targetSecondsPerCard`, `labelPrefix`, `showControls` |
| `floating_drawer` | Calm Sol:OS slide-over sheet (bottom/side) | Focusable while open; dismissible to return to app | Meeting notes, Todoist quick capture, Email reply snippets, Kindle quote clipper, ChatGPT prompt library, Anki scratchpad | `drawerKind`, `title`, `placeholder`, `presets[]`, `persistKey`, `allowDraw` |
| `focus_mask` | Full-screen or banded grayscale overlay | Passthrough (or draggable handle for ruler) | Zoom privacy curtain / hide self-view, Kindle reading ruler, Todoist Top-3 blinder, Anki answer mask, Spotify night dimmer | `maskKind`, `opacity`, `color`, `windowHeightDp`, `maskRegion`, `draggable`, `touchPassthrough` |
| `quick_action` | Headless / instant OS or app dispatch | Instantaneous (no persistent window) | Recap bookmark, Voice capture, MediaSession Like, Android deep-link intent, Compose mail, Audio output picker | `actionKind`, `intentAction`, `intentUri`, `feedbackToast`, `activeLabel`, `mediaAction` |
| `automation` | Sequential multi-step macro | Executes step pipeline; optional rollback on toggle off | Zoom Audio-Only Mode, Kindle Night Paper Mode, Todoist Today Triage, Anki Study Lock, Spotify Focus Audio | `steps[]` (`{ op, params }`), `rollbackOnDisable`, `summaryBadge` |

### 3.3 Automation Step Operations (`automation.steps[].op`)

The `automation` runner supports composable built-in primitives:
- `set_system_setting`: `{ key: "quiet" | "dark" | "rotation" | "airplane", value: boolean }`
- `set_display`: `{ brightness?: number (0..1), warmth?: number (0..1, where 0=paper white, 1=full amber) }`
- `activate_shim`: `{ shimType, config }` (e.g., activate a `focus_mask` or `overlay_bar` as part of the macro)
- `launch_intent`: `{ action, uri?, packageName? }`
- `set_media_volume`: `{ percent: number }`
- `toast`: `{ message: string }`

---

## 4. Signature Hero Implementation: Zoom "Light Ring" on Daylight DC1

### 4.1 The Real-World Problem
During a nighttime Zoom call on the Daylight DC1 (for example, talking with coach Rachel in a dim room), the front-facing camera sees very little light from the reflective LivePaper display when the screen is mostly dark video UI or dim frontlight. The user's face falls into shadow.

### 4.2 The Solution
Tapping **Light Ring** in Zoom's contextual Quick Settings page illuminates a crisp, pure-white (`#FFFFFF`) frame around all four edges (top, bottom, left, right) of the `1184 × 1584` active logical display, boosts the DC1 frontlight to maximum paper-white luminance, and stays **100% touch-transparent** so every Zoom button (Mute, Video, End, Chat, Pin) remains completely clickable underneath.

### 4.3 Android DC1 WindowManager & Frontlight Specification

```java
// LightRingOverlay.java — Canonical DC1 WindowManager parameters
WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
    WindowManager.LayoutParams.MATCH_PARENT,
    WindowManager.LayoutParams.MATCH_PARENT,
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
    PixelFormat.TRANSLUCENT
);
lp.gravity = Gravity.TOP | Gravity.START;
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
    lp.layoutInDisplayCutoutMode =
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
}
// Instant, non-destructive luminance boost scoped cleanly to this overlay window:
// When Light Ring is active and boostBrightness == true, setting lp.screenBrightness = 1.0f
// elevates the display backlight immediately without overwriting the user's persisted
// Settings.System.SCREEN_BRIGHTNESS — and automatically restores when the view is removed!
if (config.boostBrightness) {
    lp.screenBrightness = config.targetBrightness; // 1.0f default
}
```

#### Geometry & Rendering (`LightRingView extends View`)
- **Viewport alignment:** Draws inside the `1184 × 1584` active logical frame (`getWidth()` × `getHeight()`). Never attempts to draw into the physically masked 8 px panel bezel.
- **Hollow Ring Path (`Path.FillType.EVEN_ODD`):**
  - Outer rect: `[0, 0, w, h]`
  - Inner rounded rect: `[t, t, w - t, h - t]` with corner radius `innerCornerRadiusPx` (default `24dp`), where `t = dpToPx(thicknessDp)` (default `36dp`, user-adjustable from `16dp` to `96dp`).
  - Fill paint: `Color.WHITE` (`#FFFFFF`) with configurable `alpha` (`0.3..1.0`, default `1.0`).
  - Inner hairline edge: `1dp` subtle `--os-100` (`rgba(0,0,0,0.08)`) stroke along the inner rounded rectangle so the ring has an intentional, refined Sol:OS paper-frame finish rather than looking like a rendering glitch.
- **Zero EPD hacks:** Rendered via standard hardware-accelerated Skia canvas at 60–120 Hz. Changing thickness from the shade's Live Shim Tuning Strip animates smoothly on every VSYNC frame.

#### Brightness & Amber Frontlight Restore Contract
1. **Primary (zero-permission / always safe):** Set `lp.screenBrightness = config.targetBrightness` (e.g., `1.0f`) on the overlay `WindowManager.LayoutParams`. When the user toggles Light Ring OFF (or leaves Zoom if auto-scope is enabled), removing the overlay window instantly reverts the screen brightness to the user's prior level with zero risk of getting stuck at 100%.
2. **Optional System/Privileged Frontlight Channel (Sol:OS priv-app / `WRITE_SETTINGS`):**
   - Snapshot `{ prevBrightness = Settings.System.SCREEN_BRIGHTNESS, prevAmberRate = Settings.System.screen_brightness_amber_rate }` before activation.
   - If `preferPaperWhiteFrontlight == true` and system write succeeds: set `screen_brightness_amber_rate = 256` (pure paper-white for cleaner face color/luminance on webcam) followed by a `SCREEN_BRIGHTNESS` poke (so `LightsService` re-reads the amber register).
   - On toggle OFF, app crash (`UncaughtExceptionHandler`), or service `onDestroy()`: restore exact `prevAmberRate` and `prevBrightness`.

---

## 5. Foreground App Detection & Lifecycle (Android DC1)

To make Left Page 1 automatically reflect the active app on the DC1:

1. **Primary (`UsageStatsManager`):** When the user pulls down the shade, query `UsageStatsManager.queryEvents(now - 60_000, now)` for the latest `ACTIVITY_RESUMED` event (excluding our own overlay package and launcher). Requires `PACKAGE_USAGE_STATS` (`AppOpsManager.OPSTR_GET_USAGE_STATS`).
2. **Optional Real-Time (`AccessibilityService`):** Listen to `TYPE_WINDOW_STATE_CHANGED` for sub-100 ms package transitions, enabling automatic shim scoping (e.g., optionally pausing Zoom's Light Ring if the user switches away from Zoom, or keeping it pinned if user locked it).
3. **Demo / Fallback Override:** In both the Android preview app and the Web Simulator, an **Active App Switcher** lets the user manually switch between all 8 supported apps (`Zoom`, `Todoist`, `Calendar`, `Email`, `Spotify`, `Kindle`, `ChatGPT`, `Anki`) at any time to test every contextual page and shim immediately.

---

## 6. Per-App Contextual Catalog Summary

All 8 required apps ship with **6 default contextual tiles** (Page 1) plus **3–4 curated alternate tiles** (Swap Library), defined completely in [`spec/contextual-shortcuts.json`](./contextual-shortcuts.json):

| App | Package Name | Hero / Highlight Shims |
|---|---|---|
| **Zoom** | `us.zoom.videomeetings` | **Light Ring** (`light_ring`), Privacy Guard (`focus_mask`), Audio-Only (`automation`), Meeting Notes (`floating_drawer`), Call Pace Bar (`overlay_bar`), Recap Bookmark (`quick_action`) |
| **Todoist** | `com.todoist` | Quick Capture (`floating_drawer`), Focus Sprint (`overlay_bar`), Voice to Inbox (`quick_action`), Top-3 Blinder (`focus_mask`), Today Triage (`automation`), Jump to Today (`quick_action`) |
| **Calendar** | `com.google.android.calendar` | Next-Up Pill (`overlay_bar`), Quick Event (`floating_drawer`), Timeblock Lock (`automation`), Day Agenda Peek (`floating_drawer`), Jump to Today (`quick_action`), Buffer Guard (`overlay_bar`) |
| **Email** | `com.google.android.gm` | Quick Replies (`floating_drawer`), Inbox Zero Timer (`overlay_bar`), VIP Focus Mask (`focus_mask`), Save to Todoist (`quick_action`), Compose Now (`quick_action`), Batch Digest (`automation`) |
| **Spotify** | `com.spotify.music` | Sleep Timer (`overlay_bar`), Like Track (`quick_action`), Skip ±15s Bar (`overlay_bar`), Podcast Notes (`floating_drawer`), Focus Audio (`automation`), Night Dimmer (`focus_mask`) |
| **Kindle** | `com.amazon.kindle` | Reading Ruler (`focus_mask`), Reading Pacer (`overlay_bar`), Quote Clipper (`floating_drawer`), Night Paper Mode (`automation`), Vocab Lookup (`floating_drawer`), Chapter Goal (`overlay_bar`) |
| **ChatGPT** | `com.openai.chatgpt` | Prompt Snippets (`floating_drawer`), Voice Session (`quick_action`), Response Clipper (`floating_drawer`), Deep Think Mode (`automation`), Turn Timer (`overlay_bar`), Clean Reader Mask (`focus_mask`) |
| **Anki** | `com.ichi2.anki` | Card Pace Bar (`overlay_bar`), Recall Scratchpad (`floating_drawer`), Answer Mask (`focus_mask`), Study Lock (`automation`), Leech Notes (`floating_drawer`), Daily Goal Pill (`overlay_bar`) |

---

## 7. Persistence & Data Flow

- **Catalog Source:** Bundled `spec/contextual-shortcuts.json` (read-only baseline).
- **User Customizations Store:**
  - Keyed by `appId`:
    - `slotOverrides[appId]`: array of 6 tile IDs for Page 1 (defaults to `apps[appId].defaults.map(t => t.id)`).
    - `customShims[appId]`: array of user-created AI `ContextualTile` objects shown on Page 2 (and swappable into Page 1).
    - `shimConfigOverrides[tileId]`: live user tweaks (e.g., preferred Light Ring `thicknessDp: 48`, `targetBrightness: 0.92`).
    - `drawerNotes[persistKey]`: persisted scratchpad/clipper entries per app.
- **Portability:** Identical JSON structure stored in `SharedPreferences` on Android DC1 and `localStorage` in the Web Simulator, with import/export JSON support.
