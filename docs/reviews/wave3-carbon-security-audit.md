# Wave 3 Carbon Security, Taint-Flow & Sandbox Audit

- **Document ID:** `SOLOS-AUDIT-W3-SEC`
- **Auditor:** `carbon-security-sandbox` (Carbon Thinker & Advisor #3 — Zero-Trust Personal I/O Sandbox & Data-Flow Privacy Architect)
- **Normative Baseline:** `docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md` (`SOLOS-UIO-06`), `spec/solshim-v2.schema.json`, and Daylight DC1 LivePaper Hardware Specification
- **Initial Audit Verdict (`#178`):** `NEEDS-FIX` (`4 P0` · `4 P1` · `3 P2` findings identified)
- **Final Re-Audit Signoff Verdict:** **`PASS — 11/11 Security, Taint, Sandbox, XSS & Schema Findings Resolved & Empirically Verified`**

---

## 1. Executive Security Signoff Verdict (`PASS`)

Wave 3 elevates Sol:OS Contextual Quick Settings from passive visual overlays into a **4-Pillar Universal Third-Party App I/O & Transformation Layer** (`New Input`, `View Transform`, `Bounded MicroApplet`, `Cross-App Pipe + MemoryVault`) across Android (`com.daylight.solos.contextual.io.*`, signed `dist/solos-contextual-qs.apk`) and the Web LivePaper Simulator (`web/js/io/*.js`) while **100% preserving Daylight DC1 LivePaper hardware invariants** (60–120Hz reflective/transflective LCD animations, 8-bit Sol:OS grayscale palette purity, zero EPD/E-Ink refresh hacks, and `<16ms` physical keyboard latency).

During the initial Wave-3 security audit (`#178`), static inspection and exploit reproduction uncovered **11 concrete security, taint-flow, sandbox, DOM XSS, prototype-pollution, store-verification, and `.solshim/2.0` schema defects** (`[P0-SEC-1]` through `[P2-SEC-11]`). Across fix wave `#181`–`#186`, all 6 engineering owners (`@io-view-neon`, `@io-applet-neon`, `@io-input-neon`, `@pwa-io-integrator`, `@io-output-neon`, `@android-io-integrator`) landed surgical fixes across every single gate.

Independent re-audit confirmed:
- **Android Build & JVM Smoke Suite:** `./android/build.sh && ./android/test/run-tests.sh` -> **PASS (`316/316` assertions verified; signed `dist/solos-contextual-qs.apk` `apksigner verify` PASS)**.
- **PWA Security Exploit & Schema Regression Suite:** `CARBON_SECURITY_PWA_REAUDIT_100_PCT_PASS` -> **PASS (`0` `.solshim/2.0` schema errors across all pillars, `0` unescaped `innerHTML` XSS sinks, `0` prototype-pollution vectors, `0` timer external-bridge leaks, `0` sink-escalation or unredacted PII/token leaks, `100%` Stage-0 hard-exclusion parity with student QBank false-positive immunity)**.

---

## 2. Verified Hardware & Baseline Security Posture

| Audit Domain | Result | Verified Evidence |
| :--- | :---: | :--- |
| **Zero Dynamic Code / Bytecode Execution** | **PASS** | Codebase-wide scan across `android/src/**` and `web/js/**` confirmed **0** calls to `eval()`, `new Function()`, `setTimeout("...")`, `WebView`, `DexClassLoader`, `Runtime.getRuntime().exec()`, or `ProcessBuilder`. Both `MicroAppletRuntime.java` and `io-applet-engine.js` use total-function closed op dispatchers with wall-clock step timers (`elapsedRealtimeNanos` / `performance.now()`). |
| **DC1 `<16ms` Keyboard Latency & Zero-PII Always-On A11y** | **PASS** | `android/res/xml/accessibility_foreground_observer.xml` keeps `canRetrieveWindowContent="false"` and `notificationTimeout="0"`; `ForegroundAppObserverService.java:78-84` explicitly clears `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` and `FLAG_REQUEST_FILTER_KEY_EVENTS`. |
| **DC1 LivePaper 60–120Hz Display & 8-Bit Monochrome Purity** | **PASS** | **0** EPD/E-Ink refresh broadcasts (`ACTION_REFRESH_SCREEN`), waveform flashes, or artificial modal dismissal delays; **0** chromatic hex leaks across `web/js/io/*.js`, `web/styles/io-pillars.css`, and Android `SolTheme` views. |
| **Privileged IPC Caller Gate & `allowBackup="false"`** | **PASS** | `AndroidManifest.xml:19,58` sets `android:allowBackup="false"` and protects `ContextualSlotProvider` with `ACCESS_CONTEXTUAL_SLOTS` (`signature\|privileged`), backed by runtime UID + signature enforcement in `ContextualSlotProvider.java:203-216`. |
| **`FLAG_SECURE`, Keyguard & Visible `isPassword()` Lockout** | **PASS** | `SemanticScreenReader.java:94-127, 232-246, 302-343` enforces `KeyguardManager.isKeyguardLocked()`, `WindowManager.LayoutParams.FLAG_SECURE`, whole-window `PASSWORD_SURFACE` abort on any visible `node.isPassword()`, `<=280` node traversal cap, and token/CC/SSN/OTP regex redaction. |
| **`.solshim/2.0` Normative Schema Conformance** | **PASS** | Both `SolShimCodec.toSolShimV2` (`7/7` Java docs = `0` errors) and `SolOSAiComposer.toSolShimV2` (`12/12` JS docs = `0` errors) validate cleanly against `spec/solshim-v2.schema.json` with `const` security invariants locked on. |

---

## 3. `SOLOS-UIO-06` Gate Compliance Matrix (`AUDIT-01` .. `AUDIT-06`)

| Gate ID | Security / Privacy Invariant (`SOLOS-UIO-06` §10) | Initial (`#178`) | Re-Audit (`#186`) | Verified Resolution |
| :--- | :--- | :---: | :---: | :--- |
| **`AUDIT-01`** | `TaintFlowGuard` source→sink lattice, Control-Plane airgap, PII/secret redaction | FAIL | **PASS** | `[P0-SEC-2]` resolved in `#185` |
| **`AUDIT-02`** | Unified Stage-0 `HardExclusionPolicy` across all 4 pillars + `isPassword()` + `PermissionController` | FAIL | **PASS** | `[P0-SEC-4]` resolved in `#181`, `#183`, `#184`, `#185`, `#186` |
| **`AUDIT-03`** | `MicroApplet` deterministic sandbox budgets, zero timer external bridges, `<=35%` viewport cap | FAIL | **PASS** | `[P0-SEC-1]` & `[P2-SEC-9]` resolved in `#182`, `#186` |
| **`AUDIT-04`** | Non-bypassable 2-second Visual Staging + 1-tap `Undo Pipe` on every cross-app write | FAIL | **PASS** | `[P0-SEC-3]` & `[P1-SEC-8]` resolved in `#181`, `#182`, `#184`, `#186` |
| **`AUDIT-05`** | Zero DOM XSS, zero prototype pollution, and full `SolShimVerifier` enforcement on bundle/param imports | FAIL | **PASS** | `[P1-SEC-5]`, `[P1-SEC-6]`, `[P1-SEC-7]` resolved in `#181`–`#186` |
| **`AUDIT-06`** | `.solshim/2.0` emitter conformance with `spec/solshim-v2.schema.json` & honest Nutrition Labels | FAIL | **PASS** | `[P1-SEC-8]`, `[P2-SEC-10]`, `[P2-SEC-11]` resolved in `#183`–`#186` |

---

## 4. Complete Finding Log & Verified Remediation Ledger (`11/11 RESOLVED`)

### `[P0-SEC-1]` Silent Timer-Driven External Bridge Mutations & Undeclared Capabilities in `MicroApplet` — **RESOLVED (`#182`, `#186`)**
- **Root Cause:** `MicroAppletRuntime.java` and `web/js/io/io-applet-engine.js` previously allowed `emit_bridge` inside `tickAction` (`500ms–1000ms` periodic background timers) and treated undeclared `bridgeIntents` as warnings; `SolShimVerifier.verifyMicroApplet` did not inspect `tickAction` or `actions`.
- **Verified Fix:**
  - `MicroAppletRuntime.java`, `SolShimVerifier.java:575-630`, and `web/js/io/io-applet-engine.js` now hard-reject (`valid: false`) any `emit_bridge` (and any `onWrapBridge != "media.seek"`) inside `tickAction`, as well as any `emit_bridge` intent absent from `spec.bridgeIntents[]` (even when `bridgeIntents` is empty).
  - Runtime defense-in-depth in `ActionReducer` / `tickRunnable` / `ensureTicker` drops all non-`media.seek` timer emissions.

### `[P0-SEC-2]` Control-Plane Sink-Override Taint Bypass, Clipboard Fallback Leak & Unredacted PII/Secrets in `CrossAppPipeEngine` — **RESOLVED (`#185`)**
- **Root Cause:** Runtime `sourceContext.sinks` previously overrode `spec.sinks` after `SolShimVerifier`, unknown sinks fell through to `copyToClipboard`, `extractEntities` / `extractFromSimulator` omitted `sanitizeText` PII/token redaction, and `attendees` scraped untrusted email addresses.
- **Verified Fix:**
  - `CrossAppPipeEngine.java` and `web/js/io/io-output-engine.js` strictly enforce `ALLOWED_SINKS` (`anki`, `todoist`, `calendar`, `memory_vault`, `markdown_vault`, `clipboard`) in both `stagePipe()` and `runPipe()`, require runtime `sinks` overrides to be a subset of `PipeSpec.sinks`, and return `blocked: true` (zero Clipboard fallback) on unknown or `http(s)://` sinks.
  - All extracted fields pass through `SemanticScreenReader.sanitizeText(...)` (Java) and matching `sanitizeText(...)` (JS), redacting Bearer/`sk-`/`ghp_`/`AIza`/`AKIA` tokens, 13–19 digit credit cards, SSNs, and OTP codes.
  - Automated `email_to_calendar_todoist` extraction locks `attendees: []`, and `copyToClipboard` sets `ClipDescription.EXTRA_IS_SENSITIVE = true`.

### `[P0-SEC-3]` Mandatory 2-Second Visual Staging Bypassed via Hardcoded `userConfirmed = true` — **RESOLVED (`#181`, `#182`, `#186`)**
- **Root Cause:** `ContextualSlotProvider.handleRunCrossAppPipe`, `ShimEngineCoordinator` (`TYPE_CROSS_APP_PIPE`, View Lens, and Applet bridge), `io-view-engine.js` (`pin-todoist`), and `io-applet-engine.js` (`pipe.capture_todoist`) committed cross-app pipes immediately without staging.
- **Verified Fix:**
  - `ContextualSlotProvider.java:554-560` checks `userConfirmed` (`EXTRA_USER_CONFIRMED = "user_confirmed"`) and returns `staged: true` (`requires_user_confirmed: true`) via `pipeEngine.stagePipe(...)` whenever `!userConfirmed && spec.requireConsent`.
  - `ShimEngineCoordinator` stages QS/View/Applet pipes via `stagePipe(...)` prior to commit, and both `web/js/io/io-view-engine.js` (`pin-todoist`) and `web/js/io/io-applet-engine.js` (`pipe.capture_todoist`) route through `SolOSIOOutput.openPipeStudio(...)`.

### `[P0-SEC-4]` Divergent Hard-Exclusion Envelope, `ArchetypeClassifier` Fallthrough, `openBulkLasso` Gap, Visible `isPassword()` Leak & `PermissionController` Overlay Auto-Pause — **RESOLVED (`#181`, `#183`, `#184`, `#185`, `#186`)**
- **Root Cause:** Exclusion lists diverged across 6 files (missing brokerages, Proton Pass/Yubico/Aegis, MyChart/Health Connect, PermissionController, while falsely blocking student `qbank` apps); `ArchetypeClassifier` fell through `"blocked_security_exclusion"` into full I/O slots; `openBulkLasso` skipped `isRestrictedPackage`; `SemanticScreenReader` continued scraping around visible `isPassword()` nodes; and `ShimEngineCoordinator` left overlays visible over `PermissionController`.
- **Verified Fix:**
  - Unified segment-bounded `BANKING_PACKAGE` regex (`com.uworld.qbank` & `org.medschool.questionbank` PASS) + complete vendor/password/2FA/health/system exclusion prefixes across `SolShimVerifier.java`, `SemanticScreenReader.java`, `CrossAppPipeEngine.java`, `VoiceCommandRouter.java`, `web/js/ai-composer.js`, `web/js/store.js`, `web/js/io/io-input-engine.js` (including `openBulkLasso`!), and `web/js/io/io-output-engine.js`.
  - `ArchetypeClassifier.java:217-255` & `web/js/store.js:resolveArchetype` explicitly handle `"blocked_security_exclusion"` at Stage 0, returning strictly Tier-0 optical-only tiles (`light_ring`, `focus_mask`, `overlay_bar`).
  - `SemanticScreenReader.java:306-308, 340-343` aborts the entire window capture with `PASSWORD_SURFACE` whenever `node.isVisibleToUser() && node.isPassword()`.
  - `ShimEngineCoordinator` auto-pauses/hides active overlays whenever `SolShimVerifier.isSystemSecurityDialog(pkg)` (`permissioncontroller`, `packageinstaller`, `keyguard`, `gms.auth`) enters the foreground.

### `[P1-SEC-5]` DOM XSS & CSS Selector Injection in Web Universal I/O Renderers — **RESOLVED (`#181`, `#182`, `#184`, `#185`)**
- **Verified Fix:** Escaped `${esc(w.unit || '')}`, `${esc(hint)}`, and `P${esc(Number(t.priority) || 2)}`; coerced numeric fields (`threshold`, `minutes`, `progressPct`, `opacity`, `skipBackSeconds`, `skipForwardSeconds`, `targetWpm`, `targetSecondsPerCard`); validated `safeHexColor(cfg.color)` (`/^#[0-9a-fA-F]{6}$/`); and wrapped `querySelector` attribute lookups in `cssEscape(...)` (`CSS.escape`).

### `[P1-SEC-6]` Prototype Pollution Gadget in `setNestedField` (`web/js/io/io-output-engine.js`) — **RESOLVED (`#185`)**
- **Verified Fix:** `setNestedField` rejects `__proto__`, `constructor`, and `prototype` segments and enforces `Object.prototype.hasOwnProperty.call`.

### `[P1-SEC-7]` Bundle Import & `shimConfigOverrides` Verifier Bypass (`ShimRegistryStore.java`) — **RESOLVED (`#186`)**
- **Verified Fix:** `ShimRegistryStore.parseOverridesLocked` (`line 708`) rejects imported custom shims failing `SolShimVerifier.verify(normalized, resolvedPkg).passed`; `updateShimParam` (`lines 316-321`) rejects invalid parameter overrides with `IllegalArgumentException`; and `applyParamOverridesListLocked` (`line 624`) runs `SolShimVerifier.verifyAndSanitize(...)` (which strips disallowed sinks/URIs/excluded source packages and forces `requiresConsent = true` / `respectFlagSecure = true`).

### `[P1-SEC-8]` `.solshim/2.0` Schema Conformance & Removal of User-Disableable Security Toggles — **RESOLVED (`#179`, `#184`, `#186`)**
- **Verified Fix:** Both `SolShimCodec.toSolShimV2` and `SolOSAiComposer.toSolShimV2` (plus `customize-modal.js` / `perm-e-ambient-forge.js`) emit 100% schema-valid `spec/solshim-v2.schema.json` documents (`metadata.pillar`, `metadata.lockedParams`, complete 9-field `DataFlowPolicy`, valid `CapabilityId`s, `0.0..1.0` `SpatialPlacement`), and user-disableable `respectFlagSecure` / `requireStaging` toggles were removed from `inferLiveControls`, `buildLiveControls`, and `refine()`.

### `[P2-SEC-9]` `MicroApplet` Web Viewport Footprint Area Cap (`<= 35%`) — **RESOLVED (`#182`)**
- **Verified Fix:** `clampBoundsPct` in `web/js/io/io-applet-engine.js` enforces `w * h <= 0.35`, matching `spec/solshim-v2.schema.json` `maxViewportAreaPct <= 0.35`.

### `[P2-SEC-10]` `MemoryVaultStore` `getNoBackupFilesDir()` + Zero-Overwrite Shred — **RESOLVED (`#185`)**
- **Verified Fix:** `MemoryVaultStore.java` uses `appCtx.getNoBackupFilesDir()` and overwrites vault bytes with `0x00` (+ `fsync`) prior to `delete()` in `purgeAll()`.

### `[P2-SEC-11]` On-Device Speech Recognition Preference Flag in `InputModalityEngine` — **RESOLVED (`#183`)**
- **Verified Fix:** `InputModalityEngine.startVoiceListening` sets `RecognizerIntent.EXTRA_PREFER_OFFLINE = true` to honor the `"Network: Local"` nutrition label whenever an on-device ASR pack is available.
