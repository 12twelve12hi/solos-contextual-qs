# Pillar 1: Universal New Input Layer — Architecture & Engineering Specification

> **Status:** Implemented (Android Zero-Dep Java 11 + Web LivePaper Simulator)
> **Hardware Profile:** Daylight Computer DC1 — Custom LivePaper Reflective/Transflective LCD (60–120Hz native fluid refresh, 8-bit 256-level grayscale `--os-0`..`--os-1000`, Wacom EMR stylus, zero EPD/e-ink workarounds).
> **Schema Alignment:** `.solshim/2.0` (`inputs[]`: `voice_commander`, `spatial_lasso`, `macro_sequence`, `ink_checklist_modal`, `micro_form`).

---

## 1. Thesis: Any Sealed Third-Party App Should Accept Modern, AI-Mediated Input

Most third-party Android apps (Calendar, Todoist, Email, Spotify, Zoom, Kindle, Anki, ChatGPT) expose narrow, single-item touch forms designed around 2014 phone ergonomics: tap `+`, type one field at a time, tap `Save`, repeat six times.

**Pillar 1 (Universal New Input Layer)** decouples *how the human expresses intent* from *which input widgets a sealed third-party app bothered to build*. Instead of restricting Daylight OS to patching hardware optics, Sol:OS intercepts high-bandwidth human input—**spoken multi-step intent**, **spatial bulk-lasso selection**, **1-tap multi-step macros**, **Wacom EMR stylus ink**, and **structured micro-forms**—and compiles every input into a **deterministic, previewable, atomically undoable `ParsedInputPlan`**.

```mermaid
flowchart LR
    U["Human Input (Voice / Lasso / Macro / EMR Ink / Form)"] --> M["InputModalityEngine (Sol:OS Overlay)"]
    M --> R["VoiceCommandRouter / Batch Planner"]
    R --> G{"Safety Policy Guard (Block Banking & Auth)"}
    G -- Blocked --> B["Hard Refuse + Calm Notice"]
    G -- Allowed --> P["Visual Staging Plan (ActionStep[] + Tier 0..3)"]
    P -- "1-Tap Apply / Ctrl+Enter" --> E["StepExecutionBridge + Rollback Journal"]
    E --> A["Target 3rd-Party App(s) via Intent / API / A11y"]
    E -- "1-Tap Undo" --> RB["Atomic Reverse-Order Rollback"]
```

---

## 2. Taxonomy of Universal Input Modalities

All five input modalities share one unified registration contract inside `InputModalityEngine.openModality(...)` and `.solshim/2.0`'s `inputs[]` array:

| Modality ID | UX Pattern | Flagship Examples | Typical Capability Tier | Rollback Semantics |
| :--- | :--- | :--- | :---: | :--- |
| `voice_commander` | Modal monochrome voice/text bar with live 60Hz waveform, 1-tap app presets, and Visual Staging Plan | Calendar: *"Push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late"*<br>Todoist: *"Add 'buy oats' tomorrow p2 and 'review deck' Friday"*<br>Email: *"Archive newsletters and draft reply to Rachel"*<br>Spotify: *"Queue focus playlist and set 20m sleep fade"* | Tier 0–2 | Deep snapshot / inverse token per `ActionStep` |
| `spatial_lasso` | Fullscreen 120Hz dashed marquee over live 3rd-party list rows + bottom batch dock | Todoist/Email/Calendar: drag marquee over 3 items → `Defer Tomorrow`, `Archive`, `Tag VIP`, `Pipe to Notes` | Tier 0–2 | Batch snapshot restoration of affected items |
| `macro_sequence` | 1-tap Quick Settings tile or keyboard chord firing a cross-UI sequence | Calendar `running_5m_late`: (1) Quick ping to Rachel → (2) Append `+5m ETA` to active event note → (3) Pin live `5:00` countdown pill | Tier 0–2 | Reverse-order execution of per-step rollback tokens |
| `ink_checklist_modal` | Wacom EMR lined notebook modal with live Task vs. Diagram classification & spatial crop tethering | Todoist: write 3 checkboxes + margin sketch → OCR + cropped diagram PNG attached to nearest task | Tier 0–2 | Sacred Ink `SlipRoll` auto-persistence + undoable clear |
| `micro_form` | Compact declarative 1–3 field monochrome capture card anchored to the foreground app | Kindle vocabulary clip, Anki Cloze card capture, Calendar quick time-block | Tier 0–2 | Local KV / outbox rollback prior to commit |

---

## 3. Staging, Capability Tiers & Rollback Contract

### 3.1 Structured Plan IR (`ParsedInputPlan` & `ActionStep`)
Every input modality compiles into the exact same JSON-serializable intermediate representation (`VoiceCommandRouter.ParsedInputPlan`):

```json
{
  "planId": "plan_a1b2c3d4",
  "modality": "voice_commander",
  "transcript": "Push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late",
  "targetPackage": "com.google.android.calendar",
  "targetAppId": "calendar",
  "summary": "3 staged actions across Calendar (Move non-urgent blocks after 3:00 PM → Thursday + 2 more)",
  "overallConfidence": 0.94,
  "maxCapabilityTier": 2,
  "blockedBySafetyPolicy": false,
  "steps": [
    {
      "id": "step_1",
      "action": "reschedule_events",
      "targetPackage": "com.google.android.calendar",
      "targetAppId": "calendar",
      "preview": "Move non-urgent blocks after 3:00 PM → Thursday",
      "confidence": 0.95,
      "capabilityTier": 2,
      "reversible": true,
      "requiresConfirmation": true,
      "params": { "cutoffTime": "3:00 PM", "targetDay": "Thursday", "filter": "non_urgent" }
    },
    {
      "id": "step_2",
      "action": "send_quick_ping",
      "targetPackage": "com.google.android.gm",
      "targetAppId": "email",
      "preview": "Ping Rachel: \"Running 5m late — joining shortly!\"",
      "confidence": 0.94,
      "capabilityTier": 2,
      "reversible": true,
      "requiresConfirmation": true,
      "params": { "recipient": "Rachel", "message": "Running 5m late — joining shortly!", "etaMinutes": "5" }
    },
    {
      "id": "step_3",
      "action": "start_countdown_pill",
      "targetPackage": "com.google.android.calendar",
      "targetAppId": "calendar",
      "preview": "Pin 5:00 countdown pill in top status margin",
      "confidence": 0.93,
      "capabilityTier": 0,
      "reversible": true,
      "requiresConfirmation": false,
      "params": { "minutes": "5", "label": "ETA · 5m" }
    }
  ]
}
```

### 3.2 Two-Beat Visual Staging Before Commit
Automated mutations over third-party apps must **never** fire silently on raw speech recognition:
1. **Stage & Preview:** Every parsed step displays its action type, capability tier (`T0..T3`), confidence percentage, and plain-English preview. Users can uncheck individual steps or edit the transcript inline before execution.
2. **Commit & Undo Receipt:** Executing a plan returns an immutable `ExecutionReceipt` pushed onto a bounded rollback stack (`MAX_HISTORY = 24` on Android, `16` in Web). Tapping **`↺ Undo`** reverses all succeeded reversible steps in strict reverse order (`N-1 .. 0`), restoring app state, notes, and spawned overlay pills atomically.

### 3.3 Hard Banking & Credential Safety Exclusion
`VoiceCommandRouter.isSensitiveRestrictedPackage(packageName)` enforces a non-overridable blocklist (`bank`, `chase`, `wellsfargo`, `bofa`, `citi`, `venmo`, `paypal`, `coinbase`, `1password`, `bitwarden`, `authenticator`, `wallet`, `keychain`, `settings.security`). When matched, `parse(...)` and `buildBatchLassoPlan(...)` immediately return `blockedBySafetyPolicy = true` with zero executable steps.

---

## 4. AOSP `InputDispatcher` & Daylight DC1 Overlay Routing

Because Daylight DC1 runs a **native 60–120Hz reflective LCD** (standard Android SurfaceFlinger + Choreographer + HWUI, **zero EPD refresh hooks**), input overlays behave with crisp sub-frame responsiveness:

1. **Window Z-Order & Touch Routing (`WindowManager.LayoutParams`)**:
   - **Voice-to-Action Commander:** `TYPE_APPLICATION_OVERLAY` with `FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED` (focusable while open so IME, `SpeechRecognizer`, and physical keyboard shortcuts work immediately; tapping scrim or pressing `<Esc>` dismisses in `<16ms` with zero artificial delay).
   - **Spatial Bulk-Lasso:** Fullscreen `TYPE_APPLICATION_OVERLAY` capturing `MotionEvent` drags (`ACTION_DOWN` / `ACTION_MOVE` / `ACTION_UP`) to draw a 120Hz dashed marquee (`DashPathEffect`) and intersect against live `AccessibilityNodeInfo` / `LassoTargetItem` screen rects. Once a batch action executes or user taps `Done`, the overlay detaches immediately so `InputDispatcher` resumes direct touch delivery to the underlying 3rd-party app.
   - **Post-Commit Countdown Pills & Floating Undo:** Use `FLAG_NOT_FOCUSABLE` (`SURFACE_OVERLAY_PILL`) so underlying app touch/scroll remains 100% unobstructed.
2. **Physical Keyboard Sub-Frame Latency (`<16ms`)**:
   - `<Esc>`: Dismisses Voice Commander or Spatial Bulk-Lasso immediately.
   - `<Ctrl+Enter>` / `<Cmd+Enter>`: Executes the staged plan.
   - `<1>`, `<2>`, `<3>`: Loads the corresponding contextual preset command when the text box is unfocused.
3. **Wacom EMR Stylus Compatibility**:
   - Spatial Bulk-Lasso accepts both finger touch (`TOOL_TYPE_FINGER`) and Wacom EMR pen (`TOOL_TYPE_STYLUS`) seamlessly for precision marquee selection over dense lists.
   - Stylus Ink Checklist (`StylusChecklistOverlay`) remains registered as a peer modality (`MODALITY_INK_CHECKLIST`) inside `InputModalityEngine`.
4. **Privileged AOSP Upgrade Path**:
   - In user-space sideloaded APK mode, `InputModalityEngine` routes mutations through `StepExecutionBridge` (Intents, MediaSession, allowlisted APIs, and local session overlays).
   - In privileged AOSP SystemUI builds, `StepExecutionBridge` upgrades transparently to bind `AccessibilityNodeInfo` list bounds for Spatial Bulk-Lasso and `InputManager.injectInputEvent()` / `AssistContent` for sealed apps without public APIs—while keeping the exact same `ParsedInputPlan` and rollback contract.

---

## 5. Reference Implementation Index

| Surface | File | Key Exports / Entry Points |
| :--- | :--- | :--- |
| **Android Pure-Java Router** | [`VoiceCommandRouter.java`](../../android/src/com/daylight/solos/contextual/io/VoiceCommandRouter.java) | `parse(transcript, targetPackage)`, `buildBatchLassoPlan(...)`, `buildMacroPlan(...)`, `ParsedInputPlan.toJson()`, `isSensitiveRestrictedPackage(...)` |
| **Android Overlay & Rollback Engine** | [`InputModalityEngine.java`](../../android/src/com/daylight/solos/contextual/io/InputModalityEngine.java) | `openModality(...)`, `activateVoiceCommander(...)`, `activateSpatialLasso(...)`, `executePlan(...)`, `rollbackLastExecution()`, `ExecutionReceipt` |
| **Web LivePaper Simulator** | [`io-input-engine.js`](../../web/js/io/io-input-engine.js) | `window.SolOSIOInput.{openVoiceCommander, openBulkLasso, parseVoiceCommand, buildBatchLassoPlan, buildMacroPlan, executePlan, undoLastPlan, close, isOpen}` |
