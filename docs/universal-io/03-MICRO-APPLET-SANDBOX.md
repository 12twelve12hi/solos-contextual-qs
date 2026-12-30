# Pillar 3 — Bounded `MicroApplet` Sandbox (Universal New Functionality)

> **Sol:OS Universal Third-Party App I/O & Transformation Layer (`.solshim/2.0`)**  
> **Hardware Target**: Daylight Computer DC1 — Custom Reflective/Transflective LCD (**LivePaper**, 60–120Hz native VSYNC, 8-bit grayscale `--os-0`..`--os-1000`, pure amber frontlight, **zero EPD/E-Ink workarounds**).

---

## 1. Product Thesis: Breaking Through the Malleability Ceiling

Static overlays and 1-tap shortcuts only go so far. The **Malleability Ceiling** occurs when a user needs genuinely *new stateful interactive functionality* that a sealed 3rd-party app refuses to build:

- **Spotify** has no **A–B Practice Section Looper & Tempo Trainer** with a practice rep counter for musicians or language learners.
- **Anki** does not show a **live hesitation-time sparkline** across your last 10 cards with automatic slow-card leech detection (`>8s`) and 1-tap mnemonic synthesis.
- **Zoom** has no **live time-boxed Coaching Agenda & Talking-Time Balance tracker** wired straight to Todoist action capture.
- **ChatGPT** has no persistent **Framing Comparator & Prompt Pinboard** to switch and compare reusable analytical lenses before injecting into a thread.

Allowing AI to emit raw JavaScript, WebViews, or arbitrary Android APKs would destroy security, battery life, and Sol:OS visual calm. Instead, Sol:OS introduces the **Bounded-Card `MicroApplet` Sandbox**: a strictly declarative, deterministic state-machine Intermediate Representation (IR) that renders as a native Sol:OS monochrome floating card (`<= 340dp × 280dp`) with **zero `eval()`**, **zero full-screen touch hijack**, **zero raw network/Android APIs**, and **100% Sol:OS grayscale token lock**.

---

## 2. Architecture Overview

```mermaid
flowchart LR
    P["Plain-English User Prompt\n('build an A-B looper for Spotify')"] --> C["Daylight AI Compiler\n(NL → MicroAppletSpec JSON)"]
    C --> V["Static Sandbox Verifier\n(<5ms Budget & Token Gate)"]
    V -->|"PASS"| R["MicroAppletRuntime\n(Deterministic ActionReducer)"]
    V -->|"REJECT"| E["Actionable Violation Report\n(Zero Execution)"]
    R --> UI["Bounded Sol:OS Card Surface\n(<=340dp x 280dp, Drag/Minimize/Dismiss)"]
    R -->|"Allowlisted emit_bridge"| B["Host Bridge Broker\n(Media / Anki / Pipe / Chat / Toast)"]
    UI -->|"User Tap / Scrub / Tick"| R
```

### Core Security Invariants (Non-Negotiable)

| Invariant | Enforcement Rule |
|---|---|
| **Zero Code Execution** | No `eval()`, no `new Function()`, no WebView JS injection, no reflection, no DexClassLoader. All behavior is interpreted from a closed set of 7 pure reducer opcodes. |
| **Bounded Card Geometry** | Every MicroApplet renders inside a draggable, minimizable, instantly dismissible card strictly capped at **`340dp × 280dp`** (or clamped normalized `boundsPct` `w <= 0.78`, `h <= 0.56` from Draw-on-Glass). Never full-screen touch hijack; all touches outside the card pass straight through to the underlying 3rd-party app (`FLAG_NOT_TOUCH_MODAL`). |
| **Deterministic State Budget** | Max **20 state variables**, max **32 UI widgets**, max **32 named actions**, max **8 reducer ops per action**, max **32 elements per history array**, max **100ms** reducer wall-clock budget (typical execution `< 0.5ms`). |
| **Zero Raw Network / Android APIs** | MicroApplets cannot open sockets, read arbitrary files, query contacts, or launch raw `Intent`s. Side effects only occur via an explicit, audited **Host Bridge Intent allowlist** (`emit_bridge`). |
| **Strict Sol:OS Grayscale Lock** | All surfaces and glyphs use `--os-0`..`--os-1000` (`#FFFFFF`..`#000000`) with WCAG AA/AAA contrast (`>= 4.5:1` / `>= 7.0:1`). Off-chroma hex values are rejected or coerced to luminance-matched grayscale. |
| **LivePaper 60–120Hz Native Pipeline** | Driven by Android Choreographer / VSYNC / Skia HWUI (`FLAG_HARDWARE_ACCELERATED`) and fluid CSS transitions on web. **Zero** EPD waveform flashes, zero `ACTION_REFRESH_SCREEN` broadcasts, zero artificial modal delays. |

---

## 3. Declarative `MicroAppletSpec` IR Schema (`.solshim/2.0`)

A `MicroApplet` is embedded inside a `.solshim/2.0` payload under `shim.type = "micro_applet"` (or `microApplet` root object):

```json
{
  "schemaVersion": "solshim/2.0",
  "id": "spotify_ab_looper",
  "appId": "spotify",
  "packageName": "com.spotify.music",
  "title": "A–B Practice Looper",
  "subtitle": "Section loop · Tempo · Reps",
  "sandboxBudget": {
    "maxStateVars": 20,
    "maxWidgets": 32,
    "maxActions": 32,
    "maxOpsPerAction": 8,
    "maxHistoryLength": 32,
    "maxReducerMs": 100,
    "maxCardWidthDp": 340,
    "maxCardHeightDp": 280,
    "allowEval": false,
    "allowRawNetwork": false,
    "colorTokenPolicy": "solos_grayscale_strict"
  },
  "boundsDp": { "width": 320, "height": 248 },
  "boundsPct": { "x": 0.08, "y": 0.44, "w": 0.84, "h": 0.36 },
  "tickIntervalMs": 1000,
  "tickAction": "on_tick",
  "state": {
    "loopA": { "type": "number", "initial": 180, "min": 0, "max": 1039 },
    "loopB": { "type": "number", "initial": 240, "min": 0, "max": 1039 },
    "cursor": { "type": "number", "initial": 214, "min": 0, "max": 1039 },
    "loopActive": { "type": "boolean", "initial": true },
    "tempo": { "type": "string", "initial": "1.0×" },
    "reps": { "type": "number", "initial": 4, "min": 0, "max": 999 }
  },
  "computed": {
    "spanSec": { "op": "diff", "a": "loopB", "b": "loopA", "format": "duration_sec" },
    "loopStatus": { "op": "ternary", "cond": "loopActive", "whenTrue": "LOOPING A↔B", "whenFalse": "PAUSED" }
  },
  "widgets": [ ... ],
  "actions": { ... },
  "bridgeIntents": ["media.seek", "media.set_tempo", "host.toast"]
}
```

### 3.1 Typed State Variables (`state`)

Every state variable is declared upfront with an explicit primitive type:

| Type | Representation | Constraints |
|---|---|---|
| `number` | IEEE-754 double (clamped to `[min, max]` if specified) | Finite only (`NaN`/`Infinity` rejected) |
| `boolean` | `true` / `false` | — |
| `string` | UTF-8 string | Max length **280 chars** |
| `history` | Ordered array of finite numbers | Max length **`<= 32`** (FIFO eviction) |
| `checklist` | Ordered array of `{ id, label, detail, minutes, done }` | Max **12 items** |

### 3.2 Pure Computed Readouts (`computed`)

Computed values are pure, side-effect-free projections evaluated on render from `state`:

- `diff`: `max(0, state[a] - state[b])`
- `avg`: arithmetic mean of a `history` array
- `max`: maximum value of a `history` array
- `count_gt`: count of elements in `history` strictly greater than `threshold`
- `count_done`: count of checked items in a `checklist` array
- `gt_flag`: boolean `state[source] > threshold` (used for Anki `>8s` Slow Card / Leech alert)
- `ternary`: selects `whenTrue` or `whenFalse` string based on boolean state or computed flag
- `lookup`: maps a string state key (e.g., active ChatGPT framing lens) to a static dictionary string

### 3.3 Sol:OS Monochrome UI Primitives (`widgets[]`)

MicroApplets may ONLY instantiate these **7 closed UI primitives**, all bound to Sol:OS `--os-*` tokens:

1. **`metric`**: High-contrast KPI readout row or card (`label`, `stateKey` or `computedKey`, `format` [`plain`, `mmss`, `sec`, `ratio`, `badge`], optional `alertComputedKey` that inverts `--os-900` fill / `--os-0` ink when triggered).
2. **`sparkline`**: Crisp monochrome SVG (Web) / Canvas `View` (Android) polyline + baseline + optional dashed `threshold` line (e.g., `8s` on Anki) plotting a `history` state array. Points exceeding `threshold` render as high-contrast inverted circles (`#1A1A1A` fill, `#FFFFFF` ring).
3. **`stepper`**: Tactile `−` / value / `+` control bound to a `number` state variable (`stateKey`, `label`, `decrementAction`, `incrementAction`, optional `unit`).
4. **`slider`**: Bounded horizontal scrub bar (`stateKey`, `min`, `max`, `step`, `changeAction`). Supports `variant: "ab_waveform"` which renders a deterministic monochrome waveform with live `A` and `B` loop markers and animated 60Hz playhead cursor.
5. **`checklist`**: Interactive monochrome task/agenda list bound to a `checklist` state var (`stateKey`, `toggleAction`, optional `showTimeBox: true` rendering calibrated `--os-200`/`--os-900` duration bars).
6. **`segment_bar`**: Mutually exclusive monochrome pill selector (`stateKey`, `options[]`, `selectAction`) — active pill renders inverted (`--os-900` bg, `--os-0` ink).
7. **`button_row`**: 1–4 equal-width tactile buttons (`buttons: [{ label, action, style: "primary" | "secondary" | "ghost", activeStateKey? }]`).

---

## 4. Deterministic Action Reducer Execution Model

Every user interaction or periodic timer tick dispatches an `ActionDispatch(actionId, payload)` into the **Deterministic Action Reducer**.

### 4.1 Closed Opcode Set (Zero Loops, Zero Branching Jumps, Zero `eval`)

An action is an ordered list of at most **8 atomic operations** (`maxOpsPerAction = 8`):

| Opcode | Fields | Deterministic Semantics |
|---|---|---|
| `set` | `target`, `value` \| `fromState` \| `fromPayload` | Assigns clamped value to `state[target]`. |
| `increment` | `target`, `delta` (default `1`), `min?`, `max?`, `wrapToState?`, `wrapIfGtState?` | Adds `delta` to numeric `state[target]`; if `wrapIfGtState` is set and value exceeds `state[wrapIfGtState]`, wraps to `state[wrapToState]` (enabling A–B loop tick without `eval`!). Optionally increments `onWrapIncrement` (auto rep counter!). |
| `decrement` | `target`, `delta` (default `1`), `min?`, `max?` | Subtracts `delta`, clamped to `[min, max]`. |
| `toggle` | `target`, `itemIndex?` \| `fromPayloadIndex` | Flips boolean `state[target]`, or toggles `done` on `checklist` item at index. |
| `append_history` | `target`, `value` \| `fromState` \| `fromPayload`, `maxLen` (`<= 32`) | Appends finite number to `history` array, evicting oldest entry if length `> maxLen`. |
| `reset` | `target` (`"*"` or specific key) | Restores one or all state variables to their declared `initial` values. |
| `emit_bridge` | `intent`, `payload` (static + `{{stateKey}}` template interpolation) | Queues an allowlisted `BridgeEmission` returned to the host runtime after state reduction succeeds. |

### 4.2 Conditional Guard (`when`)

Any single op may include an optional pure predicate `when: { stateKey, equals? , gt?, lt? }`. Because ops execute strictly sequentially from index `0..N-1` (`N <= 8`) with no backward jumps, **halting is mathematically guaranteed in $O(1)$ time** (`<= 8` ops per dispatch).

### 4.3 Budget Guardrails & Wall-Clock Cap

Before executing any dispatch:
1. Validate `spec` against `SandboxBudget` (`state.size <= 20`, `widgets.size <= 32`, `actions.size <= 32`, every action `ops.size <= 8`, zero forbidden keys like `eval`/`script`/`javascript:`/`actionRefreshScreen`).
2. Record `t0 = System.nanoTime()` (Android) / `performance.now()` (Web).
3. Clone state transactionally (copy-on-write snapshot).
4. Execute ops sequentially; if elapsed time exceeds `maxReducerMs` (`100ms`), abort transaction, roll back to snapshot, and return `ReducerResult.budgetExceeded(...)`.
5. Commit next state and flush allowlisted `BridgeEmission`s to the host.

---

## 5. Allowlisted Host Bridge Intents

MicroApplets have **zero direct access** to Android `Context`, `ContentResolver`, `HttpURLConnection`, `fetch()`, or DOM globals. Cross-app interactions flow strictly through named, host-brokered intents declared in `spec.bridgeIntents[]`:

| Bridge Intent | Purpose | Capability Tier |
|---|---|---|
| `media.seek` | Seek foreground media player to `{ positionSec }` | Tier 1 (App Control) |
| `media.set_tempo` | Request playback tempo `{ tempo }` (`0.75×`..`1.25×`) | Tier 1 (App Control) |
| `media.play_pause` | Toggle foreground playback | Tier 1 (App Control) |
| `anki.synthesize_mnemonic` | Generate an on-device monochrome mnemonic cue for the active slow card | Tier 1 (Local AI) |
| `anki.next_card` | Advance active Anki review card & reset hesitation timer | Tier 1 (App Control) |
| `pipe.capture_todoist` | Stage/capture structured action item into Todoist + Memory Vault via `CrossAppPipeEngine` / `SolOSIOOutput` | Tier 2 (Cross-App Pipe) |
| `pipe.append_memory` | Append coaching session note to Personal OS Memory Vault | Tier 2 (Memory Vault) |
| `chat.inject_prompt` | Inject selected framing rubric + prompt into active ChatGPT composer | Tier 1 (App Control) |
| `host.toast` | Show a calm Sol:OS monochrome status toast | Tier 0 (UI Feedback) |
| `host.clipboard` | Copy computed readout to system clipboard | Tier 1 (Clipboard) |

Any intent not in this allowlist is **hard-rejected** at verification time.

---

## 6. The 4 Flagship Built-In MicroApplets

### 6.1 Spotify — A–B Practice Section Looper & Tempo Trainer (`spotify_ab_looper`)
- **Problem**: Spotify offers no section looper, granular practice tempo bar, or rep counter for musicians, dancers, or podcast/language shadowing.
- **State**: `loopA` (`180s`), `loopB` (`240s`), `cursor` (`214s`), `loopActive` (`true`), `tempo` (`"1.0×"`), `reps` (`4`).
- **Widgets**:
  - `metric`: Active section readout (`03:00 ↔ 04:00 · 60s span`) + `LOOPING A↔B` badge.
  - `slider` (`variant: "ab_waveform"`): Interactive monochrome waveform with tappable/draggable playhead and pinned `A` / `B` loop rails. Live 1s tick advances `cursor`, automatically wraps `cursor > loopB -> loopA`, increments `reps`, and emits `media.seek`!
  - `button_row`: `Set A`, `Set B`, `Loop A↔B` toggle, `Jump A`.
  - `segment_bar`: Tempo selector `0.75×`, `0.9×`, `1.0×`, `1.25×` (emits `media.set_tempo`).
  - `stepper`: Practice `Reps` counter (`−1` / `+1`).

### 6.2 Anki — Hesitation-Time Sparkline & Leech Coach (`anki_hesitation_coach`)
- **Problem**: Anki tracks pass/fail buttons, not *retrieval hesitation latency* across your recent cards, nor does it surface a live leech detector with instant mnemonic coaching.
- **State**: `currentSec` (`0`), `history` (`[3.2, 4.1, 2.8, 9.4, 5.0, 3.6, 11.2, 4.4, 6.1, 8.7]`), `thresholdSec` (`8`), `timerRunning` (`true`), `mnemonicText` (`""`), `leechesFixed` (`1`).
- **Widgets**:
  - `metric`: Live seconds-to-reveal timer (`currentSec`) + `SLOW CARD / LEECH (>8s)` inverted alert badge when `currentSec > thresholdSec` or last recorded latency `> thresholdSec`.
  - `sparkline`: Crisp monochrome SVG/Canvas sparkline of last 10 cards with dashed `8s` threshold rail and high-contrast inverted dots on leech spikes (`9.4s`, `11.2s`, `8.7s`).
  - `button_row`: `Reveal & Log` (appends `currentSec` to `history`, resets timer), `Next Card` (`anki.next_card`), `Synthesize Mnemonic` (`anki.synthesize_mnemonic` -> populates monochrome mnemonic card inline!).
  - `metric` (conditional readout): Displays synthesized mnemonic cue right inside the card.

### 6.3 Zoom — Live Coaching Agenda & Action-Item Card (`zoom_coaching_agenda`)
- **Problem**: During a live coaching call with Rachel, switching apps to check agenda items or log action items breaks eye contact and triggers Zoom PiP clutter.
- **State**: `agenda` (3 structured time-boxed items: *Q3 Product Clarity · 15m*, *Light Ring Prototype Review · 15m*, *Commitments & Next Steps · 15m*), `talkBalance` (`"Balanced"`), `elapsedMin` (`18`), `capturedCount` (`0`), `selectedAction` (`"Ship Sol:OS Universal I/O demo to Rachel by Fri"`).
- **Widgets**:
  - `metric`: Progress (`1/3 Done · 18m / 45m`) + live talking-time split indicator.
  - `checklist` (`showTimeBox: true`): Interactive 3-item session agenda with monochrome time-box progress bars.
  - `segment_bar`: Talking-time balance toggle (`Rachel`, `Balanced`, `You`).
  - `button_row`: `Capture Action → Todoist` (emits `pipe.capture_todoist` -> live cross-app Todoist task + Memory Vault note!) & `Log Note → Memory`.

### 6.4 ChatGPT — Framing Comparator & Prompt Pinboard (`chatgpt_framing_board`)
- **Problem**: Power users re-type the same analytical personas/output constraints in every thread and cannot quickly compare how two different framings reshape their ask.
- **State**: `activeLens` (`"3-Bullet Exec"`), `compareMode` (`false`), `compareLens` (`"First-Principles Crit"`), `injectedCount` (`0`).
- **Widgets**:
  - `segment_bar`: Reusable lens selector (`3-Bullet Exec`, `Socratic Coach`, `First-Principles Crit`).
  - `metric`: Live lens rubric preview (and side-by-side comparison rubric when `compareMode = true`).
  - `button_row`: `Compare Lenses` toggle + `Inject Lens → Chat` (emits `chat.inject_prompt` -> inserts framed prompt into active ChatGPT thread!).

---

## 7. Daylight AI Prompt-to-MicroApplet Compiler

When a user types or speaks a request into the Sol:OS AI Forge (e.g., *"add a habit counter"*, *"build an A-B looper"*, *"track how long each Anki card takes"*, *"create a 3-item coaching agenda"*):

1. **Intent Classification**: Identifies whether the request requires stateful new functionality (`micro_applet`) vs. a stateless view lens, input commander, or cross-app pipe.
2. **Template & Slot Synthesis**: Emits a pure JSON `MicroAppletSpec` declaring typed `state`, `computed`, `widgets[]`, `actions{}`, and minimal `bridgeIntents[]` — never code strings.
3. **Static Verification Gate (`MicroAppletRuntime.validate(spec)`)**:
   - Checks `state.size <= 20`, `widgets.size <= 32`, `actions.size <= 32`, every action `ops.size <= 8`.
   - Rejects any forbidden script/eval/EPD/network key.
   - Verifies every widget `stateKey`/`computedKey` and action reference resolves cleanly.
   - Verifies all `bridgeIntents` belong to the host allowlist.
   - Clamps `boundsDp` to `<= 340dp × 280dp` and coerces any non-grayscale color token.
4. **Live Bounded Mounting**: Mounts immediately at 60–120Hz in a draggable, minimizable Sol:OS monochrome card (or inside the user's custom "Draw on Glass" `boundsPct` rectangle) with 1-tap `×` instant dismiss.

---

## 8. Cross-Platform Implementation Map

| Layer | File | Key Public Surface |
|---|---|---|
| **Android Runtime** | `android/src/com/daylight/solos/contextual/io/MicroAppletRuntime.java` | `MicroAppletSpec`, `SandboxBudget`, `ValidationResult`, `ActionReducer`, `AppletInstance`, `createPreset(String)`, `synthesizeFromPrompt(String, String)`, `validate(MicroAppletSpec)`, `activate(String, ShimSpec, DismissCallback)`, `deactivate()`, `dispatchAction(String, JSONObject)` |
| **Web Simulator Engine** | `web/js/io/io-applet-engine.js` | `window.SolOSIOApplet = { openApplet, closeApplet, renderActiveApplets, synthesizeAppletFromPrompt, getAppletCatalog, validateSpec, reduceAction }` |
| **Schema Integration** | `spec/solshim-v2.schema.json` | `microApplet` object + `sandboxBudget` + `spatialPlacement.boundsPct` |
