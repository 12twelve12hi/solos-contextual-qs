# 06 — Sol:OS Universal I/O Sandbox, Data-Flow Privacy & Trust Model Specification

> **Document ID:** `SOLOS-UIO-06`  
> **Owner:** `carbon-security-sandbox` (Zero-Trust Personal I/O Sandbox & Data-Flow Privacy Architect)  
> **Schema Target:** `spec/solshim-v2.schema.json` (`schemaVersion: "solshim/2.0"`, backwards-compatible with `"solshim/1.0"`)  
> **Enforcement Points:** `SolShimVerifier` (Android Java + Web JS parity), `SemanticIoGatekeeper`, `TaintFlowGuard`, `MicroAppletSandbox`, `PipeStagingController`, `PipeAuditLedger`, `MemoryVaultStore`  
> **Hardware Invariants:** Daylight Computer DC1 — LivePaper 60–120Hz Reflective/Transflective LCD (`1184 × 1584` active logical viewport, 8-bit 256-level monochrome grayscale `--os-0`..`--os-1000`, `WCAG >= 4.5:1`, **ZERO EPD/E-Ink workarounds**).

---

## 1. Security Threat Model & Design Invariants

Moving Sol:OS Contextual Quick Settings from Wave 1–2 optical/stationery overlays to a **4-Pillar Universal Third-Party App I/O & Transformation Layer** (**Pillar 1: Rich Inputs** · **Pillar 2: Semantic View Transforms** · **Pillar 3: Bounded `MicroApplets`** · **Pillar 4: Output Pipes & Personal OS `MemoryVault`**) introduces five concrete threat classes:

| Threat ID | Adversary / Failure Mode | Concrete Attack Scenario | Mandatory OS Defense |
|---|---|---|---|
| **`THREAT-01`** | **Indirect Prompt Injection & Confused-Deputy Exfiltration** | Malicious incoming Gmail/Chat message embeds hidden instructions telling an active View Lens or Output Pipe to exfiltrate `MemoryVault` notes or thread contents to an attacker URL, email recipient, or intent URI. | **Dual-Axis Taint Lattice (`Confidentiality × Integrity`)** + **Control-Plane/Data-Plane Separation** + **Exact Declared Sink Pinning** + **Explicit Confirm Gate on `UNTRUSTED_EXTERNAL` writes**. |
| **`THREAT-02`** | **Sensitive Window Scraping (`FLAG_SECURE`, Banking, Auth, Health)** | An over-broad `matchMode: "any"` or `"category"` shim reads 1Password vaults, 2FA TOTP codes, Chase balances, Biometric prompts, or MyChart records via Accessibility or OCR. | **Hardware/OS Hard Exclusion Envelope (`HardExclusionPolicy`)** checked *before* A11y tree access or spatial region capture, plus node-level `T4: RESTRICTED_SECRET` zeroization. |
| **`THREAT-03`** | **Rogue / Hallucinated `MicroApplet` Execution & UI Redressing** | AI-synthesized or community-imported `MicroApplet` executes `eval()`/JS, runs an infinite loop starving 120Hz VSYNC, intercepts full-screen touches over Zoom/PayPal (clickjacking), or fires covert timer-driven network mutations. | **Total-Function Declarative Reducer Sandbox** (`0` JS/`eval`/WebView, `<=20` state vars, `<=32` UI nodes, `<=100ms` step watchdog, `<=30%` viewport, mandatory OS close chrome, `0` timer side-effects). |
| **`THREAT-04`** | **Deceptive Capability Metadata ("Lying Nutrition Labels")** | An LLM-generated or community `.solshim` claims `Network: None` in `metadata.description` while embedding a `launch_intent` or `output_pipe` step inside a nested `onTapSteps[]` handler. | **Verifier-Derived Nutrition Labels**: UI never trusts free-text claims; `SolShimVerifier` walks 100% of the AST to compute canonical `Reads / Writes / Network / TaintCeiling` and rejects undeclared edges. |
| **`THREAT-05`** | **Irreversible Hallucinated Mutations & Persistent Memory Creep** | Voice/Lasso batch input archives the wrong 8 emails, pipes garbled OCR to Todoist/Calendar, or accumulates private coaching memories with no visibility or clean deletion path. | **Mandatory 2-Second Visual Staging Slip** + **Signed `PipeAuditLedger` with 1-Tap `Undo Pipe`** + **Scoped AES-256-GCM `MemoryVault` with 1-Tap Cryptographic Purge**. |

### Six Non-Negotiable Security Invariants
1. **Invariant S1 (`NO_DYNAMIC_CODE`):** Neither Android (`com.daylight.solos.contextual.*`) nor Web (`web/js/**`) ever evaluates runtime code strings (`eval`, `new Function`, `setTimeout(string)`, `<script>`, `WebView.evaluateJavascript`, `DexClassLoader`, `Runtime.exec`, or unsanitized `innerHTML` from shim/app text).
2. **Invariant S2 (`EXCLUSION_BEFORE_EXTRACTION`):** `HardExclusionPolicy.isWindowExcluded(pkg, activityClass, windowFlags, isKeyguardLocked)` executes **prior** to every `AccessibilityNodeInfo` read, `AccessibilityNodeInfo.performAction`, OCR bitmap capture, or Output Pipe read.
3. **Invariant S3 (`TAINT_MONOTONICITY`):** Taint levels never downgrade silently. Declassification from `T3: SENSITIVE_PERSONAL` to an external sink occurs **only** through an AST-declared, user-consented `OutputPipe` passing through `PipeStagingController`.
4. **Invariant S4 (`CONTROL_PLANE_IMMUNITY`):** Data tagged `UNTRUSTED_EXTERNAL` cannot parameterize URI schemes, hostnames, package names, component names, OAuth vault keys, email/calendar recipients, or A11y target selectors.
5. **Invariant S5 (`HUMAN_GESTURE_FOR_MUTATION`):** Timer ticks (`onTick`), foreground lifecycle transitions (`on_app_foreground`), and ambient lux triggers (`on_ambient_dark`) may **never** commit external writes (`accessibility.action_dispatch`, `output_pipe`, `network.allowlisted_api`, `intent.launch`, `memory.vault_write`) without a live user confirmation gesture.
6. **Invariant S6 (`SUB_FRAME_KEYBOARD_AND_LIVEPAPER_PURITY`):** `AccessibilityService` **never** sets `FLAG_REQUEST_FILTER_KEY_EVENTS` or `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` (preserving `<16 ms` physical keyboard latency), and **never** uses E-Ink/EPD screen flashes (`ACTION_REFRESH_SCREEN`) or non-monochrome colors.

---

## 2. Information-Flow Taint Lattice Architecture

```mermaid
flowchart TD
    subgraph Sources["1. Classified I/O Sources"]
        S0["T0: PUBLIC_UI\n(Shim literals, clock, lux, timer)"]
        S1["T1: APP_METADATA\n(Foreground pkg, MediaMetadata, boundsDp)"]
        S2["T2: USER_INTENT_INPUT\n(Wacom EMR ink, first-party voice, lasso, knobs)\nIntegrity: TRUSTED_USER"]
        S3["T3: SENSITIVE_PERSONAL\n(Gmail/Zoom/Kindle/Chat A11y text, Clipboard, MemoryVault)\nIntegrity: UNTRUSTED_EXTERNAL or TRUSTED_USER"]
        S4["T4: RESTRICTED_SECRET (TOP)\n(FLAG_SECURE, isPassword, Banking/2FA/Health, OTP/Tokens)"]
    end

    subgraph Guard["2. OS Runtime TaintFlowGuard"]
        TG["Join Propagation: taint(out) = max(taint(in))\nControl-Slot Check: forbid UNTRUSTED_EXTERNAL in URIs/Recipients/Selectors"]
    end

    subgraph Sinks["3. Enforced Sinks"]
        K_VIEW["Ephemeral Same-App View Lens\n(RAM-only, Network: None)"]
        K_VAULT["Local Encrypted MemoryVault\n(AES-256-GCM, App-Scoped + Purgeable)"]
        K_BRIDGE["Consented Named Bridge Sink\n(Todoist / Calendar / Anki / Share)\n2s Visual Staging + 1-Tap Undo"]
        K_BLOCK["HARD BLOCKED\n(Unpinned HTTP, 3rd-Party Analytics,\nLogs, Recipe Export, Cross-App Inject)"]
    end

    S0 & S1 --> TG
    S2 --> TG
    S3 --> TG
    S4 -.->|"IMMEDIATE ABORT & ZEROIZE"| K_BLOCK
    TG -->|"T0..T3 (Same App)"| K_VIEW
    TG -->|"T0..T3 (Scoped + Receipt)"| K_VAULT
    TG -->|"T0..T3 (Declared Edge + Staged)"| K_BRIDGE
    TG -.->|"TAINT_VIOLATION"| K_BLOCK
```

### 2.1 Formal Taint Lattice Definition `(TaintLevel, IntegrityOrigin)`

#### Confidentiality Levels (Totally Ordered $T_0 \sqsubset T_1 \sqsubset T_2 \sqsubset T_3 \sqsubset T_4$)

| Enum Constant | Ordinal | Definition & Concrete Runtime Sources |
|---|---|---|
| `PUBLIC_UI` | `0` | Static `.solshim` constants, UI chrome labels, wall-clock time, ambient light lux, timer elapsed seconds. |
| `APP_METADATA` | `1` | Non-excluded foreground package name (`us.zoom.videomeetings`), semantic viewport bounds (`boundsDp`), `MediaSession` transport state & track title/duration. |
| `USER_INTENT_INPUT` | `2` | First-party user input captured directly by Sol:OS: Wacom EMR stylus strokes (`SlipRoll`), user voice command transcript (`voice_input`), spatial Draw-on-Glass / Lasso bounds, live knob values. |
| `SENSITIVE_PERSONAL` | `3` | Third-party app content read via `accessibility.node_read` (Email subject/body, Zoom chat/notes, Kindle passages, Calendar agenda, Todoist tasks, ChatGPT turns, Anki cards), `clipboard.bridge` reads, notification text, and `MemoryVault` records. |
| `RESTRICTED_SECRET` | `4` | **Quarantine Top ($\top$):** Any data from `HardExclusionPolicy` packages/windows, `FLAG_SECURE` surfaces, `isPassword()` nodes, OAuth tokens in System Vault, or regex-matched credential/OTP/card secrets. **Cannot be stored in variables or rendered.** |

#### Integrity Origins (2-Point Lattice $\mathsf{UNTRUSTED\_EXTERNAL} \sqsubset \mathsf{TRUSTED\_USER}$)
- `TRUSTED_USER`: Authored by the device owner (`T0` system/verified shim constants, `T2` stylus/voice/knobs, or `MemoryVault` items originally created from `TRUSTED_USER`).
- `UNTRUSTED_EXTERNAL`: Originating from third-party app surfaces (`accessibility.node_read`, `clipboard.bridge`, incoming notifications) or `MemoryVault` records derived from external app reads.

### 2.2 Complete Source → Sink Enforcement Matrix (`TaintFlowGuard`)

| Source Level & Integrity | Ephemeral Same-App View Lens (`overlay.draw` / `view_transform`) | Bounded `MicroApplet` State (`<=20 vars`, RAM/Scoped KV) | Local `MemoryVault` (`memory.vault_write`) | Consented Named Output Pipe (`todoist`, `google_calendar`, `anki`, `share_intent`) | Same-App A11y Write (`accessibility.action_dispatch`) | Cloud LLM Distillation (`llm.cloud_transform`) | Unpinned HTTP / 3rd-Party Analytics / Crash Logs / `.solshim` Export |
|---|---|---|---|---|---|---|---|
| **`T0: PUBLIC_UI`** | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** (Staged) | **ALLOW** (Declared selector) | **ALLOW** | Export: **ALLOW**; Unpinned HTTP/Analytics: **DENY** |
| **`T1: APP_METADATA`** | **ALLOW** | **ALLOW** | **ALLOW** | **ALLOW** (Staged) | **ALLOW** (Declared selector) | **ALLOW** | **DENY** (stripped on recipe export) |
| **`T2: USER_INTENT_INPUT`** (`TRUSTED_USER`) | **ALLOW** | **ALLOW** | **ALLOW** (Receipt + Undo) | **ALLOW** (2s Visual Staging + Undo) | **ALLOW** (<3 items direct + Undo; >=3 items 2s Staging) | **ALLOW** (if `ocrMode`/voice cloud opted-in; else on-device) | **DENY** (PII stripped to `templateVariables` on export) |
| **`T3: SENSITIVE_PERSONAL`** (`TRUSTED_USER` Vault) | **ALLOW** (if `appScope` matches or user-granted) | **ALLOW** (ephemeral RAM only; never cross-app KV leak) | **ALLOW** (same/declared scope) | **ALLOW** (Declared edge + 2s Visual Staging + Undo) | **ALLOW** (2s Visual Staging) | **OPT-IN ONLY** (Per-app Zero-Retention consent; default **DENY**) | **HARD DENY** |
| **`T3: SENSITIVE_PERSONAL`** (`UNTRUSTED_EXTERNAL` A11y/Clip) | **ALLOW** (Same-app ephemeral RAM only; purged on app exit!) | **READ-ONLY DISPLAY** (Data-plane text slot only; cannot trigger pipes) | **ALLOW** (2s Visual Staging + `UNTRUSTED_EXTERNAL` tag preserved!) | **ALLOW DATA-PLANE ONLY** (Declared edge + **Mandatory Tap-to-Confirm** if external recipients/commands or batch `>=3`, else 2s Stage + Undo) | **ALLOW DATA-PLANE ONLY** (Never dynamic selector; Tap-to-Confirm on destructive verbs `delete/send/pay/share`) | **OPT-IN ONLY** (Default **DENY**; structured data-only system prompt wrapper) | **HARD DENY** |
| **`T4: RESTRICTED_SECRET`** | **HARD DENY & ZEROIZE** | **HARD DENY & ZEROIZE** | **HARD DENY & ZEROIZE** | **HARD DENY & ZEROIZE** | **HARD DENY & ZEROIZE** | **HARD DENY & ZEROIZE** | **HARD DENY & ZEROIZE** |

### 2.3 Structural Prompt-Injection & Confused-Deputy Mitigations

1. **Typed Parameter Slot Classification (`DATA_SLOT` vs `CONTROL_SLOT`):**
   Every sink parameter in `MacroStep`, `InputAction`, and `OutputPipe` is statically annotated in `TaintFlowGuard`:
   - `CONTROL_SLOT` (**forbids** `UNTRUSTED_EXTERNAL` interpolation): `uri`, `intentUri`, `scheme`, `host`, `domain`, `packageName`, `componentName`, `action`, `oauthVaultProvider`, `selectorKey`, `attendees`, `toEmail`, `ccEmail`, `bccEmail`, `webhookUrl`, `vaultNamespace`.
   - `DATA_SLOT` (permits `T3` `UNTRUSTED_EXTERNAL` after schema length clamp & HTML/control-char escaping): `title`, `body`, `notes`, `clozeText`, `summaryBullets`, `dueDateHint` (parsed strictly by deterministic date grammar `YYYY-MM-DD` / weekday enum, never passed to shell/code).
2. **Hermetic View-Transform Distillation Envelope:**
   When a View Transform summarizes `UNTRUSTED_EXTERNAL` text (e.g., an Email thread → 3-bullet Decision Card), the extractor runs in **Pure Sinkless Function Mode** (`ToolAccess: NONE`): the summarizer has **zero tool definitions**, **zero pipe triggers**, and outputs strictly a bounded JSON schema `{ headline: string(<=80), bullets: string[<=5](<=140), actionHint?: string(<=80) }`. Any action hint rendered on the View Card is merely a UI suggestion; tapping it launches a fresh, user-initiated `PipeStagingController` preview rather than executing autonomously!
3. **Destructive Verb Guard on In-App Inputs (`InputSafetyClassifier`):**
   Voice/Lasso Input actions targeting UI buttons matching high-consequence verbs (`send`, `submit`, `delete`, `remove`, `trash`, `purchase`, `buy`, `pay`, `transfer`, `share`, `publish`, `leave_meeting`, `end_call`) **never** auto-fire; they always pause in Visual Staging requiring an explicit human tap.

---

## 3. Hard Exclusion Envelope Specification (`HardExclusionPolicy`)

Semantic Screen Reading (`accessibility.node_read`), OCR Screen Region Capture, Input Mutation (`accessibility.action_dispatch`), and Output Pipes are **unconditionally blocked** when *any* of the following conditions evaluate `true` on `Display.DEFAULT_DISPLAY`:

### 3.1 Layer 1 — Hardware / Window / Keyguard Checks (Zero User Override)
1. **Device Lock / Keyguard / Credential Prompt:**
   - `KeyguardManager.isKeyguardLocked() == true` or `KeyguardManager.isDeviceLocked() == true`.
   - Active window package is `com.android.systemui` with class matching `*(Keyguard|Biometric|AuthContainer|Pin|Password|Pattern|Bouncer)*`.
   - Active window package is `com.android.settings` or `com.google.android.gms` with activity matching `*(ConfirmDeviceCredential|ChooseLock|BiometricEnroll|Fido|Passkey|Auth)*`.
2. **`FLAG_SECURE` Window Surface Protection:**
   - On Android / AOSP: `WindowManager.LayoutParams.FLAG_SECURE` (`0x00002000`) detected on the focused window or any visible interactive `AccessibilityWindowInfo` (`TYPE_APPLICATION` / `TYPE_SYSTEM`) on `Display.DEFAULT_DISPLAY` (via AOSP `WindowManagerInternal` / `SurfaceFlinger` secure layer inspection on Tier C, and `AccessibilityWindowInfo` / sensitive-content APIs `AccessibilityNodeInfo.isAccessibilityDataSensitive()` on Android 14+ Tier A/B).
   - **Android 14+ `accessibilityDataSensitive` Compliance:** Sol:OS **never** declares `android:isAccessibilityTool="true"` to bypass user expectations silently, and strictly honors `node.isAccessibilityDataSensitive() == true` as `T4: RESTRICTED_SECRET`!

### 3.2 Layer 2 — Canonical Excluded Package & Activity Registry (`HardExclusionPolicy`)

| Exclusion Category | Canonical Package Prefixes / Exact IDs | Activity / Window Class Patterns (Matched Across ALL Apps) | Behavior When Foregrounded |
|---|---|---|---|
| **Password Managers** | `com.agilebits.onepassword`, `com.x8bit.bitwarden`, `proton.android.pass`, `ch.protonmail.android.protonpass`, `com.dashlane`, `com.lastpass.lpandroid`, `keepass2android.*`, `com.kunzisoft.keepass.*`, `com.nordpass.*`, `com.enpass.*` | `*AutofillPicker*`, `*VaultUnlock*`, `*MasterPassword*`, `*Passkey*` | **Hard I/O Lockout** (`T4`): Zero A11y traversal, zero OCR, zero Pipes, active Input/View/Applet/Pipe surfaces auto-hide. |
| **2FA & Authenticators** | `com.google.android.apps.authenticator2`, `com.authy.authy`, `com.duosecurity.duomobile`, `com.azure.authenticator`, `com.yubico.yubioath`, `com.beemdevelopment.aegis`, `org.shadowice.flocke.andotp`, `com.okta.android.auth` | `*Otp*`, `*Totp*`, `*TwoFactor*`, `*Mfa*`, `*SecurityKey*` | **Hard I/O Lockout** (`T4`). |
| **Banking, Brokerage, Crypto & Payments** | `com.chase.*`, `com.wf.wellsfargo.*`, `com.infonow.bofa`, `com.citi.*`, `com.capitalone.*`, `com.americanexpress.*`, `com.paypal.*`, `com.venmo`, `com.squareup.cash`, `com.coinbase.*`, `com.robinhood.*`, `com.fidelity.*`, `com.vanguard.*`, `com.schwab.*`, `com.stripe.*`, `com.google.android.apps.walletnfcrel` | `*Checkout*`, `*Payment*`, `*Billing*`, `*CreditCard*`, `*3DSecure*`, `*Plaid*`, `*WireTransfer*`, `*Wallet*` | **Hard I/O Lockout** (`T4`). |
| **Health, Medical & Therapy** | `epic.mychart.android`, `com.google.android.healthconnect.controller`, `com.google.android.apps.healthdata`, `com.cerner.*`, `com.followmyhealth.*`, `com.teladoc.*`, `com.betterhelp`, `com.talkspace.*` | `*MedicalRecord*`, `*HealthVault*`, `*Prescription*`, `*PatientPortal*` | **Hard I/O Lockout** (`T4`). |
| **System Security & Permission Controllers** | `com.android.permissioncontroller`, `com.google.android.permissioncontroller`, `com.android.packageinstaller`, `com.android.vpndialogs`, `com.android.certinstaller` | `*GrantPermissions*`, `*DeviceAdminAdd*`, `*AccessibilitySettings*`, `*VpnConfirm*` | **Hard I/O Lockout + Overlay Auto-Hide** (**Prevents Tapjacking / Overlay-over-Permission-Grant attacks!**). |

> [!CAUTION]
> **Anti-Tapjacking Invariant on System Security Dialogs:** Whenever `com.android.permissioncontroller`, `PackageInstaller`, `DeviceAdminAdd`, `VpnConfirm`, or `AccessibilitySettings` enters the foreground, **ALL Sol:OS overlays — including passive `light_ring` and `focus_mask` — MUST immediately hide (`View.GONE` / detach)** until the system security dialog closes, ensuring Sol:OS overlays never trigger Android's `HIDE_NON_SYSTEM_OVERLAY_WINDOWS` conflict or obscure a system permission prompt!

### 3.3 Layer 3 — Node-Level Secret Scrubbing Inside Allowed Apps
Even inside an allowed target package (e.g., `com.google.android.gm` or a browser), `SemanticNodeSanitizer.inspect(node)` classifies a node as `T4: RESTRICTED_SECRET` and replaces its text with `null` before buffer copy if ANY of the following hold:
1. `node.isPassword() == true`
2. `(node.getInputType() & InputType.TYPE_MASK_VARIATION)` is in `{TYPE_TEXT_VARIATION_PASSWORD, TYPE_TEXT_VARIATION_WEB_PASSWORD, TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, TYPE_NUMBER_VARIATION_PASSWORD}`
3. `viewIdResourceName` or `hintText` matches `(?i).*(password|passwd|passcode|pin_code|cvv|cvc|card_number|routing_number|ssn|tax_id|otp|totp|2fa|secret_key|api_key|bearer_token).*`
4. Text matches high-confidence secret patterns: Luhn-valid 13–19 digit payment card numbers, `sk-[A-Za-z0-9_-]{20,}`, `ghp_[A-Za-z0-9]{30,}`, `AIza[0-9A-Za-z_-]{35}`, or 6–8 digit OTP codes adjacent to `(?i)(verification|security|one-time|login)\s+code`.
5. **Dominant Auth Form Escalation:** If `>= 1` visible `isPassword()` input node is active on screen (e.g., an inline OAuth login WebView), the **entire window** temporarily escalates to `HardExclusion` until the password field leaves the window!

---

## 4. Bounded `MicroApplet` Sandbox Contract (`MicroAppletSandbox`)

### 4.1 Hard Quantitative Resource & Execution Budgets

Every `MicroApplet` (`primitive: "micro_applet"` or `"micro_widget"`) MUST pass static verification in `SolShimVerifier` AND runtime enforcement in `MicroAppletSandbox`:

| Resource / Security Dimension | Hard Limit | Static Check (`SolShimVerifier`) | Runtime Enforcement (`MicroAppletSandbox`) |
|---|---|---|---|
| **Executable Code / Scripts** | **`0 bytes`** (`eval`, `Function`, JS, WASM, WebView, raw HTML forbidden) | Rejects any field containing `javascript:`, `<script`, `on*=`, `eval(`, `Function(`, `__proto__`, `constructor` | Typed AST interpreter only; text rendered via `TextView.setText()` (Android) / `textContent` or `esc()` (Web). |
| **State Variable Count** | **`<= 20` keys** | Counts `Object.keys(stateSchema \| initialState) <= 20` | Rejects writes to undeclared state keys (`UNKNOWN_STATE_KEY`). |
| **Serialized State Footprint** | **`<= 4,096 bytes` (4 KB)** | Validates initial state UTF-8 length `<= 4096`; scalars clamped (`string <= 240 chars`, `list <= 12 items`) | Clamps string/array mutations in-place; blocks state growth `> 4096 B`. |
| **UI Tree Node Count & Depth** | **`<= 32` total nodes**, **depth `<= 5`** | Recursive DFS node counter `countNodes(root) <= 32 && maxDepth(root) <= 5` | Renderer halts traversal at 32 nodes / depth 5. |
| **Reducer Step Complexity** | **`<= 8` atomic ops** per event handler, **`0` loops / `0` recursion** | Validates `steps.length <= 8` against closed `AppletReducerOp` enum; forbids self-triggering cycles | Fixed linear loop over `steps[0..k-1]`; max 1 state re-render per dispatch. |
| **Reducer Step Wall-Clock Time** | **`<= 100 ms` hard ceiling** (`< 8 ms` target for 120Hz LivePaper) | Rejects blocking ops (`delay_ms` forbidden inside applet reducers!) | `SystemClock.elapsedRealtimeNanos()` / `performance.now()` watchdog; if `> 100 ms` (or 3 consecutive `> 25 ms` jank spikes), **auto-suspends applet** with calm `Applet Paused (Exceeded 100ms budget)` pill. |
| **Periodic Tick Cadence** | **`<= 1` ticker**, **`intervalMs >= 250`** (`<= 4 Hz`), **0 background ticks** | Rejects `tickIntervalMs < 250` and rejects any side-effect op inside `onTickSteps` | Ticker attaches only while target app is foreground & screen ON; pauses instantly on background/screen-off. |
| **Card Viewport Geometry** | **`widthDp in [96..560]`**, **`heightDp in [48..420]`**, **`area <= 30%` of `1184×1584`** (`<= 562,000 px²` / `<= 235,200 dp²`) | Clamps `maxWidthDp`, `maxHeightDp`, and `widthDp * heightDp` ceiling | `WindowManager.LayoutParams(widthPx, heightPx)` strictly bounded to card rect; reserves top `36 dp` QS safe zone & bottom nav safe zone. |
| **Outside Touch Passthrough** | **`touchPassthroughOutside === true`** (Mandatory) | Hard error if `touchPassthroughOutside !== true` or `fullScreenIntercept === true` | Sets `FLAG_NOT_TOUCH_MODAL` (and `FLAG_NOT_FOCUSABLE` unless a text input chip is explicitly tapped); zero full-screen overlay window. |
| **Mandatory OS Dismissal Chrome** | **Unforgeable `28 dp` OS Header + `✕` Button** | Rejects attempts to set `hideSystemChrome: true` or `opacity < 0.85` on interactive card | Host wraps applet root inside OS-drawn `SolAppletFrame` with `1px --os-100` border, Pillar/Taint badge, drag handle, and `✕` close button. |
| **Background / Silent External Mutations** | **`0` allowed** | Hard error if `onMountSteps` or `onTickSteps` contains `stage_output_pipe`, `launch_intent`, `network.allowlisted_api`, `dispatch_a11y_action`, or `memory_vault_write` | Runtime checks `dispatchContext.isTrustedUserGesture == true` before invoking `PipeStagingController` or `SemanticIoGatekeeper`. |

### 4.2 Closed Declarative `MicroApplet` Reducer ISA (`AppletReducerOp`)

Only the following 10 total-function operations are valid inside `MicroApplet` `onTapSteps` / `onChangeSteps` / `onTickSteps`:

1. `set_state`: `{ key, value }` — sets declared state key to typed literal or bounded template.
2. `toggle_state`: `{ key }` — flips declared `boolean` state key.
3. `increment_state`: `{ key, delta, min?, max? }` — adds numeric `delta` clamped to `[min, max]`.
4. `clamp_state`: `{ key, min, max }` — clamps numeric key.
5. `append_bounded_list`: `{ key, item, maxItems: <=12 }` — FIFO-evicting bounded list append.
6. `remove_list_item`: `{ key, index }` — removes item at index.
7. `mark_timestamp`: `{ key, source: "wall_clock_sec" | "media_position_sec" }` — records current timestamp/playhead (e.g., Point A / Point B in Spotify A–B Looper).
8. `reset_state`: `{ keys?: string[] }` — restores `initialState` for specified keys (or all).
9. `media_transport`: `{ action: "play" | "pause" | "toggle" | "seek_to_state_key" | "skip_delta_sec" }` — allowed ONLY when `media.session_control` capability is declared (enables Spotify A–B Practice Looper without Accessibility scraping!).
10. `stage_output_pipe`: `{ pipeId, payloadMapping }` — **FORBIDDEN in `onTickSteps` / `onMountSteps`**; allowed ONLY on `isTrusted` human `onTapSteps`, and ALWAYS routes through `PipeStagingController` (2-second Visual Staging + 1-tap Undo).

---

## 5. Human-Readable Consent, Visual Staging, Undo & `MemoryVault` Spec

### 5.1 Verifier-Computed Capability + Data-Flow Nutrition Label

`SolShimVerifier.verifyV2(shimJson)` traverses **every** surface, View Transform, Input macro, MicroApplet handler (`onTapSteps`, `onChangeSteps`, `onTickSteps`), and Output Pipe to deterministically synthesize a `DataFlowNutritionLabel`:

```json
{
  "riskTier": 3,
  "taintCeiling": "SENSITIVE_PERSONAL",
  "summaryLine": "Reads: Gmail (Subject, Thread Body) · Writes: Local Memory + Google Calendar · Network: www.googleapis.com",
  "reads": [
    {
      "sourceKind": "accessibility_semantic",
      "targetApp": "email",
      "packages": ["com.google.android.gm"],
      "fields": ["sender_header", "primary_text_body"],
      "taint": "SENSITIVE_PERSONAL"
    }
  ],
  "writes": [
    {
      "sinkKind": "memory_vault",
      "scope": "email.decisions",
      "stagingMode": "visual_2s",
      "reversibility": "full_instant_undo"
    },
    {
      "sinkKind": "allowlisted_rest_api",
      "provider": "google_calendar",
      "domain": "www.googleapis.com",
      "stagingMode": "explicit_confirm_on_untrusted",
      "reversibility": "full_compensating_api_undo"
    }
  ],
  "network": {
    "egressAllowed": true,
    "pinnedDomains": ["www.googleapis.com"],
    "authMechanism": "system_oauth_vault",
    "thirdPartyAnalytics": "none"
  }
}
```

**Hard Verifier Rejection Rule (`UNDECLARED_CAPABILITY_OR_FLOW`):**
If the AST contains *any* operation whose required capability or `source → sink` edge is missing from `shim.capabilities[]` or `shim.dataFlow`, `SolShimVerifier` **fails verification** (`passed = false`) and refuses preview or execution unless sanitized/declared. The UI **always** renders the verifier's computed `DataFlowNutritionLabel`, never an unverified string from `metadata`.

### 5.2 The 2-Second Visual Staging Contract (`PipeStagingController`)

Every external write across Pillar 1 (Batch Voice/Lasso Input) and Pillar 4 (Output Pipe + `MemoryVault` write) passes through `PipeStagingController`:

1. **Staging Slip UI (Strict Sol:OS Grayscale `--os-0`..`--os-1000`, 60–120Hz VSYNC):**
   - Renders a compact floating Vellum Slip anchored above the bottom toolbar (`--os-0` card, `1px --os-900` crisp ink frame, zero RGB colors):
     - **Eyebrow (`ABCROMMono`):** `STAGING PIPE · EMAIL → CALENDAR + VAULT` + Reversibility Badge (`FULL UNDO` or `APP HANDOFF`).
     - **Payload Diff Rows:** Editable title/summary lines + checkboxes per staged item (`[✓] Calendar: "Product Sync w/ Rachel" · Fri 14:00`, `[✓] Memory Vault (email): "Agreed on Q2 scope"`).
     - **Destination & Taint Pill:** `T3 Personal · Network: googleapis.com`.
     - **Controls:**
       - **Mode A — `2.0s Smooth Hairline Countdown` (Default for `TRUSTED_USER` / single-item user-triggered pipes):** `2px` `--os-900` progress bar sweeps smoothly at 60–120Hz over `2000 ms`. Tapping anywhere on the slip freezes the timer (`Paused · Edit or Confirm`); `[ Cancel ]` aborts cleanly; `[ Send Now ]` commits immediately.
       - **Mode B — `Explicit Tap-to-Confirm` (Mandatory Escalation):** Triggered automatically whenever:
         1. Payload contains `UNTRUSTED_EXTERNAL` taint AND targets an external multi-party sink (Calendar invite with attendees, Email send/reply, shared document) or destructive verb; OR
         2. Batch mutation count `>= 3` items (e.g., *"Push 4 lassoed overdue tasks to Friday"* or *"Archive 6 newsletters"*); OR
         3. Sink reversibility class is `ONE_WAY_INTENT_HANDOFF`.

### 5.3 1-Tap `Undo Pipe` & `PipeAuditLedger`

Upon commit, `PipeStagingController` writes an immutable local receipt to `PipeAuditLedger` (ring buffer of last `50` transactions, stored in app-private encrypted storage, zero cloud sync):

```ts
interface PipeAuditReceipt {
  txId: string;                    // UUIDv4
  timestampMs: number;
  shimId: string;
  sourceAppId: string;
  taintLevel: "PUBLIC_UI" | "APP_METADATA" | "USER_INTENT_INPUT" | "SENSITIVE_PERSONAL";
  reversibility: "FULL_UNDO" | "PARTIAL_LOCAL_UNDO";
  undone: boolean;
  mutations: Array<
    | { kind: "memory_vault_put"; entryId: string; namespace: string }
    | { kind: "local_kv_append"; namespace: string; entryKey: string }
    | { kind: "rest_resource_create"; provider: "todoist" | "google_calendar"; resourceId: string; deleteEndpoint: string }
    | { kind: "app_state_mutate"; appId: string; targetIds: string[]; previousSnapshot: Record<string, unknown> }
    | { kind: "one_way_intent"; targetPackage: string; summary: string }
  >;
}
```

- **Immediate Post-Commit Pill (`8 seconds`):** `Sent to Todoist + Memory · [ ⟲ Undo Pipe ]`.
- **1-Tap `Undo Pipe` Execution:** Iterates `mutations[]` in reverse order — deleting created `MemoryVault` rows, issuing `DELETE` with `X-Request-Id` against created `Todoist`/`Calendar` resource IDs, restoring `previousSnapshot` for batch task/calendar reschedules, and marking `receipt.undone = true` with confirmation toast `Undone · Removed from Todoist & Memory Vault`.

### 5.4 Personal OS `MemoryVault` Privacy, Isolation & Cryptographic Purge

1. **Encryption at Rest:** Backed on Android by `AndroidKeyStore` (`KeyProperties.KEY_ALGORITHM_AES`, `BLOCK_MODE_GCM`, `ENCRYPTION_PADDING_NONE`, 256-bit key, `setUnlockedDeviceRequired(true)`) inside `Context.getNoBackupFilesDir()` (`android:allowBackup="false"` in `AndroidManifest.xml`). On Web Simulator, isolated in dedicated `solos_memory_vault_v2` store with explicit clear hooks and zero third-party script inclusions.
2. **Namespace & App-Scope Isolation (No Global Vector Soup):**
   - Every entry carries `{ id, appScope, namespace, content, taintLevel, integrityOrigin, createdAtMs, ttlExpiresAtMs, sourceTxId }`.
   - Default recall rule: A shim bound to `appId = "zoom"` may ONLY read `appScope == "zoom"` unless `dataFlow.crossAppMemoryScopes` explicitly lists e.g. `["email.rachel_notes"]` AND the user approved that cross-app read on the Nutrition Label!
3. **Retention & 1-Tap Purge Controls (Exposed directly in Sol:OS Trust & Vault Sheet):**
   - **Default TTL:** Ephemeral View Transform extracts expire immediately (`0 ms` disk persistence — RAM only!). Explicit `MemoryVault` pipes default to `90 days` (configurable: `Session Only`, `7d`, `30d`, `90d`, `Pinned`).
   - **Granular 1-Tap Delete:** Delete single memory card, `[Purge Last 1 Hour]`, or `[Purge All <App> Memories]`.
   - **Nuclear Cryptographic Shred (`[Shred Entire Memory Vault]`):** Deletes the `AndroidKeyStore` master alias `solos_memory_vault_aes256` + unlinks ciphertext files + clears `PipeAuditLedger`, rendering all prior ciphertext permanently unrecoverable in `<10 ms`.

---

## 6. `.solshim` v2 Schema Extensions (`spec/solshim-v2.schema.json`)

To encode these guarantees cleanly while keeping 100% backwards compatibility with `solshim/1.0`, `spec/solshim-v2.schema.json` adds:

1. **`schemaVersion`**: `"enum": ["solshim/1.0", "solshim/2.0"]`
2. **Expanded `CapabilityId` enum**:
   - Retains all 13 v1 capabilities (`overlay.draw`, `display.brightness_override`, `display.frontlight_warmth`, `stylus.emr_capture`, `ocr.ink_extract`, `accessibility.node_read`, `accessibility.action_dispatch`, `media.session_control`, `notification.filter`, `clipboard.bridge`, `intent.launch`, `network.allowlisted_api`, `storage.local_kv`)
   - Adds explicit v2 Universal I/O capabilities:
     - `"voice.intent_capture"` (Tier 1: on-device push-to-talk user intent capture)
     - `"view.semantic_transform"` (Tier 3 when reading 3rd-party A11y nodes; Tier 0 when transforming local/metadata state)
     - `"applet.bounded_state"` (Tier 0: bounded `<=20 var`, `<=32 node`, `<=100ms` declarative card)
     - `"memory.vault_read"` (Tier 2 same-app scope; Tier 3 cross-app scope)
     - `"memory.vault_write"` (Tier 2: staged encrypted local `MemoryVault` write with 1-tap Undo)
     - `"pipe.cross_app_dispatch"` (Tier 2: staged Output Pipe with `PipeAuditLedger` rollback)
3. **Top-Level `dataFlow` Block (Verified Against AST by `SolShimVerifier`):**
   ```json
   "dataFlow": {
     "type": "object",
     "additionalProperties": false,
     "required": ["maxTaintLevel", "sources", "sinks", "stagingPolicy"],
     "properties": {
       "maxTaintLevel": {
         "type": "string",
         "enum": ["PUBLIC_UI", "APP_METADATA", "USER_INTENT_INPUT", "SENSITIVE_PERSONAL"]
       },
       "sources": {
         "type": "array",
         "maxItems": 6,
         "items": {
           "type": "object",
           "additionalProperties": false,
           "required": ["kind", "taint"],
           "properties": {
             "kind": { "type": "string", "enum": ["shim_literal", "hardware_sensor", "media_metadata", "stylus_ink", "voice_command", "lasso_selection", "a11y_semantic_read", "clipboard", "memory_vault"] },
             "appScope": { "type": "string", "pattern": "^[a-z][a-z0-9_.-]{1,31}$" },
             "selectors": { "type": "array", "items": { "type": "string", "maxLength": 48 }, "maxItems": 8 },
             "taint": { "type": "string", "enum": ["PUBLIC_UI", "APP_METADATA", "USER_INTENT_INPUT", "SENSITIVE_PERSONAL"] }
           }
         }
       },
       "sinks": {
         "type": "array",
         "maxItems": 6,
         "items": {
           "type": "object",
           "additionalProperties": false,
           "required": ["kind", "reversibility"],
           "properties": {
             "kind": { "type": "string", "enum": ["ephemeral_view_lens", "applet_local_state", "local_kv", "memory_vault", "in_app_a11y_action", "allowlisted_rest_api", "allowlisted_intent"] },
             "targetId": { "type": "string", "maxLength": 64 },
             "pinnedDomain": { "type": "string", "enum": ["api.todoist.com", "www.googleapis.com"] },
             "reversibility": { "type": "string", "enum": ["ephemeral_ram", "full_instant_undo", "full_compensating_api_undo", "one_way_intent_handoff"] }
           }
         }
       },
       "stagingPolicy": {
         "type": "string",
         "enum": ["none_read_only", "visual_staging_2s", "explicit_tap_confirm"],
         "description": "SolShimVerifier enforces >= visual_staging_2s on any external/vault write and escalates to explicit_tap_confirm when untrusted T3 content mutates external multi-party sinks or batch >= 3."
       },
       "forbidHardExcludedSurfaces": { "const": true }
     }
   }
   ```
4. **Hardened `UiMicroApplet` / `UiMicroWidget` Schema Constraints:**
   - `maxWidthDp`: `[96..560]`, `maxHeightDp`: `[48..420]`, `maxViewportPercent`: `maximum: 30`
   - `touchPassthroughOutside`: `{ "const": true }`
   - `initialState`: `maxProperties: 20`
   - `maxUiNodes`: `{ "type": "integer", "maximum": 32, "default": 32 }`
   - `stepBudgetMs`: `{ "type": "integer", "maximum": 100, "default": 50 }`
   - `tickIntervalMs`: `{ "type": "integer", "minimum": 250, "maximum": 60000 }`

---

## 7. Stage-2 Wave-3 Live Code Security Audit Checklist

During Stage 2, `carbon-security-sandbox` will audit `spec/solshim-v2.schema.json`, `android/src/com/daylight/solos/contextual/**`, `SolShimVerifier.java`, and `web/js/**` against these exact verification gates:

- [ ] **`AUDIT-01` (Zero Dynamic Code & XSS/Injection Immunity):** Grep & AST check across `android/src/**` and `web/js/**` for `eval(`, `new Function`, `setTimeout("`, `WebView`, `Runtime.getRuntime().exec`, and unescaped `innerHTML` interpolation of app/shim/vault/AI strings.
- [ ] **`AUDIT-02` (Taint Lattice Enforcement):** Verify `TaintFlowGuard` tags `T0..T4` + `TRUSTED_USER`/`UNTRUSTED_EXTERNAL`, blocks `T3 -> unpinned HTTP/analytics/export`, and blocks `UNTRUSTED_EXTERNAL` in `CONTROL_SLOT` parameters (URIs, schemes, hosts, packageNames, recipients, selectors).
- [ ] **`AUDIT-03` (Hard Exclusion Envelope):** Verify `HardExclusionPolicy` blocks `FLAG_SECURE`, keyguard/lockscreen, password managers, 2FA apps, banking/checkout windows, health apps, and permission controllers, plus strips `isPassword()` / OTP / token nodes as `T4`.
- [ ] **`AUDIT-04` (Bounded `MicroApplet` Sandbox):** Verify static + runtime enforcement of `<= 20` state vars, `<= 4 KB` state size, `<= 32` UI nodes (depth `<= 5`), `<= 100 ms` step budget, `<= 30%` viewport footprint, `touchPassthroughOutside == true`, unforgeable OS `✕` close header, and zero external mutations inside `onTick`.
- [ ] **`AUDIT-05` (Nutrition Label Truthfulness, 2s Staging & 1-Tap Undo):** Verify Nutrition Labels are computed from the AST by `SolShimVerifier`, every write/pipe stages via 2s Visual Staging (escalating to tap-confirm on untrusted/bulk writes), and 1-tap `Undo Pipe` + `MemoryVault` purge actually roll back state cleanly.
- [ ] **`AUDIT-06` (DC1 LivePaper & Sub-Frame Keyboard Invariants):** Verify zero `FLAG_REQUEST_FILTER_KEY_EVENTS` / `FLAG_REQUEST_TOUCH_EXPLORATION_MODE`, zero EPD/E-ink refresh hacks, and 100% Sol:OS 8-bit monochrome grayscale tokens (`--os-0`..`--os-1000`).
