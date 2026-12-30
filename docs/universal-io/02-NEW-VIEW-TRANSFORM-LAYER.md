# Pillar 2 — Universal New View / Transform Layer

> **Scope**: Engineering specification for Semantic Screen Reading (`SemanticScreenReader`), Monochrome View-Transform Lenses (`ViewTransformEngine` / `window.SolOSIOView`), and Subtractive Paper Mats across sealed 3rd-party Android apps on Sol:OS.  
> **Hardware Target**: Daylight Computer DC1 **LivePaper** Reflective/Transflective LCD (`60–120Hz`, 8-bit 256-level grayscale, `--os-0` .. `--os-1000`, pure amber frontlight). **Zero** EPD/e-ink refresh workarounds, zero screen flashes, sub-frame (`<16ms`) physical keyboard & stylus response.

---

## 1. Product Thesis: Read-Transformation Over Sealed 3rd-Party Apps

Third-party mobile apps lock users into one vendor-dictated visual hierarchy—sprawling email threads, crowded calendar grids, noisy meeting chrome, and siloed reading pages stripped of personal context.

**Pillar 2** treats any foreground app's UI as **malleable semantic input** rather than fixed pixels. Without modifying or repackaging the target APK, Sol:OS reads a bounded, PII-sanitized semantic slice of the active Display-0 window, fuses it with the local **Personal OS Memory Vault**, and composites crisp, monochrome Sol:OS **View Lenses** over (or docked beside) the app:

| Lens Kind (`lensKind`) | Flagship App(s) | Semantic Input → Visual Re-Projection | Live Action Bridge |
|---|---|---|---|
| `decision_card` | Email | Active thread subject + body → **3-Bullet TL;DR · Explicit Decision Ask · Suggested 1-Tap Draft Reply** | `Accept & Draft Reply` (populates Email composer) + `Pin to Todoist` |
| `context_briefing` | Zoom, Calendar | Active speaker/invite contact + Personal OS Memory Vault → **Last Session Summary + Open Commitments + Live Memory Notes** | Check commitments + `+ Add Note to Rachel's Memory` (writes back to Vault) |
| `concept_map` | Kindle | Active chapter title + page passages → **Interactive Monochrome Node-and-Edge Thesis Diagram + Key Claims** | Tap any node to inspect claim + `Pipe to Anki` (Cloze card) |
| `free_blocks` | Calendar | Busy schedule intervals → **Open Deep-Work Focus Windows** (`10:30–12:00 · 90m`, etc.) stripping busy meeting clutter | 1-tap `Reserve Focus Block` (inserts live Calendar block & recomputes gaps) |
| `paper_mat` | Any App | Custom `boundsDp` / `boundsPct` from **Draw on Glass** (or preset chrome region) → **Opaque `--os-0` Stationery Mask** | `Lift Mat` momentary peek (`18%` ghost alpha) + drag + 1-tap dismiss |

---

## 2. Semantic Screen Reading (`SemanticScreenReader`)

Implemented in `android/src/com/daylight/solos/contextual/io/SemanticScreenReader.java` (`package com.daylight.solos.contextual.io`, zero external dependencies, compiles with `javac --release 11` against `platforms/android-33/android.jar`).

### 2.1 Scoped Display-0 Extraction Pipeline

```
Display-0 Foreground Window (AccessibilityNodeInfo / AssistContent)
   │
   ├─► [Gate 1: FLAG_SECURE Check] ──► if secure → ScreenSnapshot.blocked("FLAG_SECURE window excluded")
   ├─► [Gate 2: Package Allow/Block Gate] ──► banking/auth/2FA/password mgr → ScreenSnapshot.blocked(...)
   ├─► [Gate 3: Bounded Tree Walk (MAX_NODES=240)]
   │      ├─ Skip invisible nodes & node.isPassword() == true
   │      ├─ Partition text into: titles (<=12), paragraphs (<=24), contacts (<=12), actionTargets (<=16)
   │      └─ Enforce MAX_CHARS_PER_ITEM = 420 to preserve <2ms 120Hz frame pacing
   └─► [Gate 4: PII & Secret Sanitizer]
          ├─ Redact 13–19 digit credit card sequences → [REDACTED]
          ├─ Redact SSNs (\d{3}-\d{2}-\d{4}) → [REDACTED]
          ├─ Redact 4–8 digit OTP / 2FA codes → code [REDACTED]
          └─ Redact Bearer / sk- / ghp_ tokens → [REDACTED]
```

### 2.2 Hard Security & Exclusion Boundary

`SemanticScreenReader.isPackageBlocked(String packageName)` enforces an unbypassable deny-list covering:
- **Password Managers**: `com.1password`, `com.agilebits.onepassword`, `com.x8bit.bitwarden`, `com.lastpass`, `com.dashlane`, `keepass2android`.
- **2FA & System Auth**: `com.google.android.apps.authenticator2`, `com.authy`, `com.duosecurity`, `com.microsoft.azureauthenticator`, `com.google.android.gms.auth`, `com.android.keychain`, `com.android.settings.password`, `com.android.systemui.biometrics`.
- **Banking, Finance & Wallets**: `com.chase`, `com.wf.wellsfargomobile`, `com.bankofamerica`, `com.citi`, `com.konylabs.capitalone`, `com.americanexpress`, `com.schwab`, `com.fidelity`, `com.vanguard`, `com.coinbase`, `com.venmo`, `com.paypal`, `com.squareup.cash`, `com.robinhood`, `com.revolut`, `com.stripe`.
- **Keyword Heuristic Safety Net**: Any package containing `banking`, `.bank.`, `wallet`, `authenticator`, `password`, `passkey`, `keychain`, `biometric`, `crypto`, or `brokerage` (excluding `com.daylight.solos.*`).

> **Zero Pixel Exfiltration**: `SemanticScreenReader` never captures `MediaProjection` bitmaps or screenshots for semantic lenses. Only bounded, sanitized text tokens enter `ScreenSnapshot`.

### 2.3 `ScreenSnapshot` Canonical JSON Schema

```json
{
  "packageName": "com.google.android.gm",
  "appId": "email",
  "capturedAtMs": 1735520000000,
  "blocked": false,
  "blockReason": "",
  "titles": ["Questions before tonight's 8pm coaching call"],
  "paragraphs": ["Looking forward to our session tonight. Bring the one product decision..."],
  "contacts": ["Rachel Kim"],
  "actionTargets": ["Reply", "Archive"],
  "nodesVisited": 42,
  "redactedCount": 0
}
```

### 2.4 Pure-JVM Testability

Both live Android accessibility capture (`captureFromAccessibilityTree(packageName, root, isSecureWindow)`) and headless/IPC synthetic capture (`captureFromSynthetic(...)` / `ScreenSnapshot.fromJson(...)`) share the exact same security gates and PII redactor so `SmokeTest.java` and `ContextualSlotProvider` IPC (`EVAL_VIEW_TRANSFORM`) verify every path deterministically on host JVM.

---

## 3. View-Transform Engine & Overlay Architecture

Implemented in:
- **Android**: `android/src/com/daylight/solos/contextual/io/ViewTransformEngine.java`
- **Web PWA**: `web/js/io/io-view-engine.js` (`window.SolOSIOView`)

### 3.1 LivePaper Overlay Rendering Contract (Android)

- **Window Surface**: `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` created via Display-0 `createDisplayContext(DEFAULT_DISPLAY).createWindowContext(...)` (API 30+), with `FLAG_NOT_TOUCH_MODAL | FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED`.
- **Zero EPD Hacks**: Uses standard Android Skia/HWUI GPU rendering at native `60–120Hz` for smooth pointer dragging (`ACTION_DOWN`/`ACTION_MOVE` calling `updateViewLayout`), instant collapse/expand, and `<16ms` `<Esc>` / `<Back>` dismissal (`KeyEvent.ACTION_DOWN`, `repeatCount == 0`).
- **Calibrated Sol:OS Grayscale Polarity**: Strictly uses `SolTheme` (`OS_0` `#FFFFFF`, `OS_50` `#F7F7F7`, `OS_200` `#CCCCCC`, `OS_400` `#535353`, `OS_900` `#1A1A1A`, plus Night Polarity `NIGHT_BG`/`NIGHT_SURFACE`/`NIGHT_PRIMARY`) maintaining WCAG AAA (`>=7.0:1`) contrast for all body/secondary copy.
- **Custom Canvas Concept Map**: `ConceptMapCanvasView` draws crisp anti-aliased monochrome nodes and connecting vectors directly via Android `Canvas` without external charting libraries.

### 3.2 Spatial Placement Protocol (`boundsDp` & `boundsPct` from "Draw on Glass")

When a user sketches a placement rectangle directly over a foreground app via **Draw on Glass**:
- Web PWA emits normalized percentages: `boundsPct: { x, y, w, h }` (`0..100`% of viewport), clamped safely below the top status bar (`y >= 7%`) and within screen bounds.
- Android converts `boundsPct` → `BoundsDp.fromBoundsPct(pctJson, screenWidthDp, screenHeightDp)` or consumes explicit `boundsDp: { xDp, yDp, widthDp, heightDp }`, clamping safely across portrait (`1184×1584`) and landscape (`1584×1184`) rotations and across both `200 dpi` consumer and `270 dpi` dev DC1 panels.
- `ViewTransformEngine.updateBoundsDp(BoundsDp)` applies live resizes/repositions without tearing down the overlay window.

### 3.3 Subtractive Paper Mats (`paper_mat`)

Unlike semantic lenses, a **Paper Mat** requires **zero** screen reading (so it operates safely even when screen reading is disabled). It renders an opaque `--os-0` stationery surface with a faint hairline border over distracting 3rd-party UI regions (Zoom self-view preview, inbox unread counters, Anki streak anxiety badges, Kindle footer chrome):
- **Lift Mat Peek**: 1-tap toggle drops mat opacity to `18%` with a dashed hairline outline so the user can inspect underlying controls without losing placement, then tap `Drop Mat` to restore full opacity.
- **Multi-Mat Support**: `createCustomLens({ lensKind: 'paper_mat', boundsPct, label }, api)` allows placing multiple independent Paper Mats simultaneously on the same app screen.

---

## 4. Integration Interfaces

### 4.1 Android Java API (`com.daylight.solos.contextual.io`)

- **`SemanticScreenReader`**:
  - `isPackageBlocked(String packageName)`
  - `inferAppId(String packageName)`
  - `sanitizeText(String raw)` → `SanitizeResult { text, redactions }`
  - `captureFromAccessibilityTree(String packageName, AccessibilityNodeInfo root, boolean isSecureWindow)` → `ScreenSnapshot`
  - `captureFromSynthetic(String packageName, boolean isSecureWindow, List<String> titles, List<String> paragraphs, List<String> contacts, List<String> actions)` → `ScreenSnapshot`
  - `computeFreeBlocks(List<String> busyIntervals, int dayStartMin, int dayEndMin, int minBlockMin)` → `List<String>`
- **`ViewTransformEngine`**:
  - Constants: `LENS_DECISION_CARD`, `LENS_CONTEXT_BRIEFING`, `LENS_CONCEPT_MAP`, `LENS_FREE_BLOCKS`, `LENS_PAPER_MAT`, `isValidLensKind(String)`
  - Headless / IPC (`METHOD_EVAL_VIEW_TRANSFORM`): `evaluateLens(String lensKind, ScreenSnapshot snapshot, JSONObject config, JSONObject memoryContext)` → `LensProjection` (`.toJson()`)
  - Overlay Runtime: `activate(slotId, ShimSpec, ActionCallback)`, `activate(slotId, ShimSpec, ScreenSnapshot, JSONObject memoryContext, ActionCallback)`, `updateBoundsDp(BoundsDp)`, `deactivate()`, `isActive()`, `getActiveSlotId()`, `getActiveLensKind()`, `getActiveProjection()`

### 4.2 Web PWA API (`window.SolOSIOView`)

```js
window.SolOSIOView = {
  renderActiveLenses(container, state, api),        // Mounts/updates inside non-destructive [data-io-view-host]
  toggleLens(lensKind, appId, api, customBounds?),  // Toggles or repositions a built-in lens
  createCustomLens(config, api),                    // Creates custom lens or multi-instance Paper Mat
  getLensCatalogForApp(appId),                      // Returns lens definitions & defaultBoundsPct
  getActiveLenses(appId?),
  closeLens(lensId, api?),
  closeAllLenses(appId?, api?),
  isLensActive(lensKind, appId?),
  computeFreeBlocks(events, opts?),
  extractEmailDecision(emailObj),
  extractKindleConceptMap(kindleObj)
};
```

### 4.3 Cross-Pillar Bridges (Pillar 2 ↔ Pillar 4)

- **Context Briefing ↔ Personal OS Memory Vault**: Reads live from `window.SolOSIOOutput.getMemoryForContext(appId, 'Rachel')` (with built-in fallback) and persists new notes via `window.SolOSIOOutput.addMemoryEntry(...)` + `api.addDrawerNote(...)`.
- **Decision Card → Todoist Pipe**: Routes `Pin to Todoist` through `window.SolOSIOOutput.runPipe(...)` (or falls back directly to `api.updateAppData('todoist', ...)`).
- **Concept Map → Anki Cloze Pipe**: Routes `Pipe to Anki` through `window.SolOSIOOutput.openPipeStudio(...)` (or injects directly into `state.appData.anki.cards`).

---

## 5. Declarative `.solshim/2.0` View Lens Examples

### 5.1 Email → 3-Bullet Decision Card

```json
{
  "schemaVersion": "solshim/2.0",
  "id": "email_decision_card_lens",
  "pillar": "view",
  "targetApp": "email",
  "shim": {
    "type": "view_transform",
    "androidSurface": "overlay_sheet",
    "touchPassthrough": false,
    "config": {
      "lensKind": "decision_card",
      "label": "3-Bullet Decision Card",
      "boundsPct": { "x": 4, "y": 12, "w": 92, "h": 48 }
    }
  },
  "dataFlowPolicy": {
    "readsScreen": true,
    "excludesFlagSecure": true,
    "excludesSensitivePackages": true,
    "piiRedaction": "strict",
    "externalNetworkEgress": false
  }
}
```

### 5.2 Draw-on-Glass Subtractive Paper Mat

```json
{
  "schemaVersion": "solshim/2.0",
  "id": "zoom_hide_self_view_mat",
  "pillar": "view",
  "targetApp": "zoom",
  "shim": {
    "type": "view_transform",
    "androidSurface": "overlay_window",
    "touchPassthrough": false,
    "config": {
      "lensKind": "paper_mat",
      "label": "Hide Self-View Paper Mat",
      "boundsPct": { "x": 64, "y": 54, "w": 33, "h": 31 }
    }
  },
  "dataFlowPolicy": {
    "readsScreen": false,
    "externalNetworkEgress": false
  }
}
```
