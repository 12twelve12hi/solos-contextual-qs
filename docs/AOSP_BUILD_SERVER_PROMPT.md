# Sol:OS AOSP Build Server Handoff Prompt — V3 Production Architecture (Astra 6.3 Standard)

> **How to use this document:**  
> Copy everything below the line labeled **`COPY EVERYTHING BELOW THIS LINE`** and paste it directly into an Antigravity session connected to the **Daylight Sol:OS AOSP build servers**.
>
> This V3 handoff replaces the Wave-2 monolithic-APK prompt and incorporates every merge-gate remediation from the **ChatGPT Astra 6.3 4-Archetype Council** (`docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md` & `docs/reviews/astra-archetype-4-os-systems.md`):
> - **Option B Privileged Execution Boundary:** Thin SystemUI client (Permutation B Zero-Swipe Switchboard) + Narrow OS Capability Broker + Separate Restricted Middleware Process + Per-User Encrypted Artifact Store.
> - **Option B Immutable Source of Truth:** Versioned `CapturedArtifact` (`artifact/1.0`) + `solos://doc-anchor/v1` resolver + truthful 5-state `ExecutionReceipt` (zero commit-time recomputation, zero fake `"Applied"` receipts).
> - **Toggleable Privacy Mode (`MODE_LOCAL_STRICT` ↔ `MODE_CLOUD_CONSENT`):** Hardware-backed `AndroidKeyStore` AES-256-GCM storage, Intune/Android Enterprise `HardExclusionPolicy`, zero automatic clipboard escape hatch, and zero opt-out payload retention.
> - **Android 12+ Untrusted-Touch Safe Light Ring & IBinder-Atomic Display Lease:** Bounded 4-edge optical bars or platform-owned `PRIVATE_FLAG_TRUSTED_OVERLAY` + `INTERNAL_SYSTEM_WINDOW`, solving `LayoutParams.alpha` `α_combined` touch obscuration on `vext_jagar`.
> - **Production Soong / SELinux / FGS / Async IPC:** Source-built `Android.bp` (`system_ext_specific: true`), `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`, split `privapp-permissions`, explicit Android 14+ FGS types, async `completed`/`queued_async`/`timed_out` IPC, and a **Concrete 3-Sprint `vext_jagar` Execution Plan + Explicit v1 Cut List**.

---
<!-- COPY EVERYTHING BELOW THIS LINE -->
---

# TASK: Build & Qualify Sol:OS Contextual Quick Settings V3 (Thin SystemUI Perm B + Narrow OS Capability Broker + Immutable `CapturedArtifact`) on AOSP (`vext_jagar`)

You are working inside the **Daylight Sol:OS AOSP tree** on the Daylight Computer build server targeting the **Daylight Computer DC1** (`vext_jagar`, Android 13 / AOSP 13 → 16+, reference hardware `rooted 3` = `JMBR00380` and `rooted 4` = `JMBR00405`).

**Program Governance Gate:** Work strictly on an isolated, feature-flagged AOSP integration branch (`config_solos_contextual_qs_enabled = false` by default). **Do NOT merge into production SystemUI** until all 3 Sprint exit gates pass on both physical DC1 units (`JMBR00380` and `JMBR00405`). Stock Quick Settings MUST remain 100% functional if the contextual middleware is disabled, absent, slow, or killed.

---

## 1. CRITICAL HARDWARE & DISPLAY INVARIANTS (DAYLIGHT DC1 LIVEPAPER)

Obey these invariants in every layout, Surface, animation, WindowManager flag, and SELinux rule:

1. **Display Technology — Reflective / Transflective LCD ("LivePaper"), NEVER E-Ink / EPD:**
   - **ZERO waveforms, ZERO electrophoretic microcapsules, ZERO physical ghosting.**
   - **FORBIDDEN:** Never broadcast `ACTION_REFRESH_SCREEN`, never trigger screen-flash clears, and never inject artificial delays on modal/shade dismissal.
   - **Standard Android Display Pipeline (60–120 Hz):** Render natively via `SurfaceFlinger`, `Choreographer`, HWUI, and Skia with GPU double/triple buffering. Frame deadlines are **16.67 ms at 60 Hz** and **8.33 ms at 120 Hz**. Physical keyboard events (`<Esc>`, `<Enter>`, `<1..4>`) MUST execute in `<16 ms` (`ACTION_DOWN`, `repeatCount == 0`).
2. **Active Logical Viewport, Rotation & Fleet Density:**
   - Physical panel is `1200 × 1600`; **active logical OVR viewport is `1184 × 1584` portrait / `1584 × 1184` landscape** (`+8 px` bezel-ink inset via `ro.hw.display.area.*`). Never hardcode `1200 × 1600` or render into rescaled offscreen bitmaps.
   - Fleet density varies (`270 dpi` dev units vs. `200 dpi` consumer units). Size all UI in `dp`/`sp` via `DisplayMetrics` and handle portrait ↔ landscape `onConfigurationChanged` cleanly.
3. **Official Sol:OS 8-Bit Grayscale Token Scale (256 Monochrome Levels — Zero RGB Accent Leaks):**
   - `--os-0` `#FFFFFF` (base paper ground / active inverted ink / optical ring white)
   - `--os-50` `#F7F7F7` (surface panels / inactive tiles)
   - `--os-100` `#DCD5C9` / `rgba(0,0,0,0.08)` (`1dp` hairline borders & split divider)
   - `--os-150` `#F5F5F5` (recessed slider track / wells)
   - `--os-200` `#CCCCCC` (disabled controls)
   - `--os-300` `#858585` (low-emphasis / decorative glyphs only — never `<18sp` body text)
   - `--os-400` `#535353` (secondary text ink / inactive icons — `>= 7.0:1` AAA on `#FFFFFF`)
   - `--os-800` `#343434` (pressed states / dark fields)
   - `--os-900` `#1A1A1A` (primary ink / active tile fill)
   - `--os-1000` `#000000` (max black ink / focus rings)
   - Never paint warm RGB hexes (`#FFFBF0`, etc.) into the monochrome framebuffer; warmth belongs strictly on the hardware amber LED rail.
4. **DC1 Dual Frontlight & Amber Register (`LightsService` Side-Channel):**
   - Perceptual brightness dial: `raw = round(153^p)` (soft cap `153`, raw `1` = off, **skip dead rung `2` → `3`**).
   - Amber warmth register: `Settings.System "screen_brightness_amber_rate"` in range **`256` (paper white) to `511` (full amber)**. **NEVER write `< 256`** (MTK sentinel).
   - **Mandatory `pokeBacklight` on BOTH write AND restore:** `LightsService` only latches `screen_brightness_amber_rate` into the physical LED driver when `Settings.System.SCREEN_BRIGHTNESS` changes value. On restore, nudge `SCREEN_BRIGHTNESS` (`b → b-1 → b`, or `b → b+1 → b` if `b ≤ 3`) and verify physical LED behavior independently of Settings values.
5. **LivePaper Compositor Bandwidth Guard:**
   - One additional full-frame `RGBA_8888` read/write pass at `1184 × 1584 @ 120 Hz` represents **`~1.8 GB/s` theoretical bandwidth** before intermediate surfaces or HWC-to-client composition fallback. **Do NOT implement global `RenderEngine` SkSL chroma remapping in v1.** Use semantic monochrome typography (bold double-underline insertions, strikethrough deletions, author badges) first.

---

## 2. PRIVILEGED EXECUTION BOUNDARY (OPTION B — MANDATORY ARCHITECTURE)

**Reject a monolithic, broadly privileged platform-signed middleware APK.** Partition authority across **four explicit failure domains** from Sprint 1 before writing a single line of IPC or storage:

```
┌──────────────────────────────────────────────────────────────────────────────┐
│ 1. THIN SYSTEMUI QS CLIENT (frameworks/base/packages/SystemUI/)              │
│    • Permutation B Zero-Swipe Switchboard (2–4 active tools + "+ Sculpt")    │
│    • Header Privacy Stance Pill (Local-First ↔ Cloud AI Consent)             │
│    • Stationary Right-6 SystemTileGrid + untouched QuickQSPanel / QSAnimator │
│    • Authoritative TaskStackChangeListener (user/display/task/generation)    │
│    • KeyguardStateController gate & trusted confirmation dialogs             │
│    ✗ ZERO LLM inference · ZERO networking · ZERO doc parsing · ZERO applets  │
└───────────────────────────────┬──────────────────────────────────────────────┘
                                │ Versioned Async IPC (solos-contextual-contract)
                                ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│ 2. NARROW OS CAPABILITY BROKER (SolosCapabilityBroker, system_ext priv-app)  │
│    • Enforces caller UID/signature, Android user/profile & managed-work-     │
│      profile isolation (Intune / DevicePolicyManager HardExclusionPolicy)    │
│    • Scoped artifact acquisition: VoiceInteractionSession / AssistContent,   │
│      SAF document URIs, explicit shares, bounded sub-rect region crops       │
│    • IBinder-atomic Display Frontlight/Amber Lease (linkToDeath recovery)    │
│    • Bounded optical edge overlays (4-edge bars or trusted WMS surface)      │
│    ✗ ZERO internet access (NO net_domain!) · ZERO untrusted parsing          │
└───────────────────────────────┬──────────────────────────────────────────────┘
                                │ Scoped Capability Tokens + Immutable Artifact
                                ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│ 3. RESTRICTED MIDDLEWARE PROCESS (SolosContextualRuntime, isolated process)  │
│    • Declarative .solshim/2.0 runtime & ArchetypeClassifier (11 archetypes)  │
│    • Local Wacom ink classification (StrokeClassifier / SpatialDiagramMatcher)│
│    • Wacom Image Occlusion editor & bounded MicroAppletRuntime               │
│    • Destination adapter orchestration (AnkiDroid media/note API, Todoist,   │
│      Calendar) & optional opt-in Cloud AI calls (ONLY under Cloud Consent)   │
└───────────────────────────────┬──────────────────────────────────────────────┘
                                │ Encrypted Scoped Read/Write (User-Isolated)
                                ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│ 4. PER-USER ENCRYPTED ARTIFACT & CONSENT STORE (Credential-Encrypted Storage)│
│    • AndroidKeyStore AES-256-GCM (probe StrongBox; hardware TEE fallback)    │
│    • NO deprecated EncryptedSharedPreferences · NO plaintext JSON vault      │
│    • Stores CapturedArtifact refs, ConsentRecords, idempotency keys,         │
│      content-free receipts, teachingRules[], and encrypted retry outboxes    │
└──────────────────────────────────────────────────────────────────────────────┘
```

### 2.1 Thin SystemUI QS Client — Permutation B Zero-Swipe Switchboard (`frameworks/base/packages/SystemUI/`)

Commit to **Permutation B (`Context Peek` Zero-Swipe Switchboard)** + **Live-Glass Sculpting**; retire competing 3-page carousel / expanding-widget / multi-page spine layouts from SystemUI:

```
┌────────────────────────────────────────────────────────────────────────┐
│ HEADER: Clock · Date · Battery · [App Badge] · [Local-First | Cloud]  │
├────────────────────────────────────────────────────────────────────────┤
│ Brightness Slider (raw = 153^p)  ·  Amber Warmth Slider (256..511)     │
├───────────────────────────────────┬────────────────────────────────────┤
│ LEFT: Permutation B Switchboard   │ RIGHT: Stationary SystemTileGrid   │
│ (Zero-Swipe · 2×3 max · No Pager) │ (Anchored · 2 × 3 native QSTiles)  │
│                                   │                                    │
│ ┌─────────────┐ ┌─────────────┐   │ ┌─────────────┐ ┌─────────────┐    │
│ │  Tool 0     │ │  Tool 1     │   │ │   Wi-Fi     │ │  Bluetooth  │    │
│ ├─────────────┤ ├─────────────┤   │ ├─────────────┤ ├─────────────┤    │
│ │  Tool 2     │ │  Tool 3     │   │ │   Quiet     │ │    Dark     │    │
│ ├─────────────┤ ├─────────────┤   │ ├─────────────┤ ├─────────────┤    │
│ │  Tool 4*    │ │ + Sculpt    │   │ │  Rotation   │ │  Airplane   │    │
│ └─────────────┘ └─────────────┘   │ └─────────────┘ └─────────────┘    │
├───────────────────────────────────┴────────────────────────────────────┤
│ LIVE-PEEK TUNING STRIP (GONE unless active shim exposes liveControls)  │
│ Dragging fades shade scrim to <=0.08 alpha; 220ms post-release settle  │
└────────────────────────────────────────────────────────────────────────┘
```

*(Single authoritative visible-slot model: show 2–4 active tools — up to 5 pinned — plus permanent `+ Sculpt` tile in a 2×3 grid so newly created tools NEVER vanish into an unrendered slot 6!)*

**Mandatory SystemUI Integration Invariants:**
1. **Default-Off Feature Flag:** Gate all Sol:OS contextual QS mounting behind `R.bool.config_solos_contextual_qs_enabled` (default `false` in Sprint 1). When disabled or when the broker is absent/crashed, SystemUI renders stock QS with zero crashes.
2. **Preserve `QuickQSPanel` (`QQS`) & `QSAnimator`:** `QSPanelController.getTileLayout()` MUST continue returning **only** the Right-6 native `SystemTileGrid` `QSTileView`s so `QSAnimator` cleanly interpolates `QQS ↔ Right-6` without NPEs or `ClassCastException`. Fade the Left Permutation B panel smoothly using expansion fraction (`alpha = clamp((expansion - 0.35f) / 0.65f)`).
3. **Dagger Lifecycle:** Bind `ContextualBrokerClient` and `SolosForegroundTaskBridge` as `@SysUISingleton`; bind `SolosSwitchboardController` as `@QSScope` (`ViewController`), attaching observers in `onViewAttached()` and detaching cleanly in `onViewDetached()`.
4. **`KeyguardStateController` Security Gate:** Whenever `!keyguardStateController.isUnlocked()`, redact personal contextual tool subtitles, memory badges, and privacy controls on the Left panel (show calm `"Unlock for app tools"`), and gate any interactive/write tool or `+ Sculpt` tap behind `activityStarter.postQSRunnableDismissingKeyguard(...)`.
5. **Live-Peek Optical Scrubbing:** While dragging Brightness, Warmth, or Light Ring controls (`ACTION_DOWN` → `ACTION_UP`), fade non-active shade chrome to `<= 0.08` alpha, throttle parameter updates to VSYNC (`~16 ms`), persist ONLY on `ACTION_UP` (zero UI-thread `fsync()`), and allow `220 ms` post-release visual settle.
6. **Authoritative Foreground Task Identity (Decoupled from Capture Suppression!):**
   - Implement `@SysUISingleton SolosForegroundTaskBridge` via `TaskStackChangeListeners` restricted to `Display.DEFAULT_DISPLAY`, tracking `(userId, displayId, taskId, packageName, taskGeneration)`.
   - **CRITICAL DECOUPLING:** Preserving `lastForegroundPackage` across transient system UI (QS shade, IME, share sheet) is **SEPARATE** from capture/overlay suppression! Whenever a permission dialog (`PermissionController`), keyguard, `FLAG_SECURE` window, or work-profile lock appears, **immediately suspend all capture and overlays** even while retaining the underlying task identity for post-dismissal recovery.

---

## 3. IMMUTABLE `CapturedArtifact` + `solos://doc-anchor/v1` SOURCE OF TRUTH (OPTION B)

**Eliminate all synthetic context stubs** (`captureFromSynthetic`, hardcoded `"Active Session"` / `"Rachel"`, `isSecureWindow = false`, and commit-time recomputation). Every lens, ink annotation, occlusion mask, and output pipe MUST consume one immutable, versioned **`CapturedArtifact` (`artifact/1.0`)**:

```json
{
  "schemaVersion": "artifact/1.0",
  "artifactId": "art_01J...",
  "userId": 0,
  "profileKind": "personal",
  "sourcePackage": "com.xodo.pdf.reader",
  "sourceAppId": "pdf_textbook",
  "docAnchorUri": "solos://doc-anchor/v1?app=pdf_textbook&doc=linear-algebra&page=142&section=4.3&rect=0.14,0.28,0.72,0.31&quote=...",
  "title": "Introduction to Linear Algebra · p.142",
  "contentText": null,
  "imagePathOrDataUri": "content://com.daylight.solos.contextual.artifacts/art_01J.../crop.png",
  "provenance": "explicit_region_crop",
  "capturedAtMs": 1767074062000,
  "contentHash": "sha256:...",
  "privacyModeAtCapture": "local_strict",
  "taintLevel": "user_selected",
  "allowedSinks": ["anki", "markdown_vault"],
  "revision": "rev_1",
  "expiresAtMs": 1767074962000
}
```

### 3.1 Supported Acquisition Paths (No Continuous Scraping!)
1. **Explicit User Shares & Authorized SAF Document URIs (`ACTION_SEND`, `DocumentsContract` / `ContentResolver`):** First-class Sprint-1 path with full document fidelity and zero accessibility overhead.
2. **Demand-Driven `VoiceInteractionSession.onHandleAssist()` / `AssistContent` Broker:** Evaluated ONLY on explicit user invocation (QS tap or modal ink capture), after authoritative WMS/keyguard/profile policy checks. Remember `AssistContent` availability is app-dependent and upstream assist APIs enforce privileged permission checks — when unavailable, report an honest **`UNAVAILABLE`** state rather than fabricating content!
3. **Bounded Sub-Rect Region Extraction (`DocumentRegionExtractor`):** For opaque PDF/Canvas renderers (`SurfaceView`/MuPDF/Skia), capture ONLY the user-circled sub-rect in RAM (strictly denied on `FLAG_SECURE`, zero full-screen disk writes), preserving **both original and contrast-enhanced crops** independently of OCR so a valid diagram remains usable even when OCR fails.
4. **Canonical `solos://doc-anchor/v1` Resolver (`DocAnchorResolver`):** Parse, validate (strict URI-injection rejection, allowlisted parameters `app`, `doc`, `page`, `section`, `rect`, `quote`), and resolve jump-back intents/deep links across document reopen, rotation, and zoom changes.
5. **Immutable Staging & Zero Commit-Time Recomputation:**
   - Staging creates an immutable `stageId` bound to `(artifactId, payloadDigest, selectedSinks[], userId, sourceRevision, expiresAtMs)`.
   - **Commit MUST execute the exact reviewed `staged_payload_json` / `staged_artifact_json`** — NEVER recompute via `runPipe()` at commit time! If source revision, identity, policy, or destination changed, invalidate pending approval and require fresh confirmation.
   - Persist durable **idempotency keys** BEFORE external dispatch to guarantee zero duplicate external records across retries, offline recovery, or process death.
6. **Strict 5-State Truthful `ExecutionReceipt`:**
   - Allowed statuses ONLY: **`PREVIEWED` · `APPLIED` · `QUEUED` · `NEEDS_USER_ACTION` · `UNAVAILABLE`** (plus `failed`/`unknown` audit detail).
   - Required fields: `status`, `target`, `summary`, `remoteId` (nullable — populated ONLY from verified remote read-back, never locally fabricated), `undoScope` (`FULL_LOCAL` | `LOCAL_RECORD_ONLY` | `REMOTE_REVERSIBLE` | `NOT_APPLICABLE`), `artifactId`, `timestampMs`.
   - **Hard Honesty Invariant:** Launching an `ACTION_INSERT` / `ACTION_SEND` intent proves handoff (`NEEDS_USER_ACTION`), **NEVER** `APPLIED`. Local rollback NEVER claims external reversal. Unchanged plain prose NEVER becomes `[OP] INS:` redlines. Missing calendar timestamps NEVER substitute `System.currentTimeMillis() + 30 min`.

---

## 4. TOGGLEABLE LOCAL-FIRST ↔ CLOUD CONSENT PRIVACY & ENTERPRISE POLICY

### 4.1 `PrivacyModeController` (OS-Wide User Stance Toggle)
Expose a persistent, user-isolated stance controller toggled directly from the Perm B QS header and `ContextualSlotContract`:
- **`MODE_LOCAL_STRICT` (Default):** Zero cloud OCR, zero cloud LLM synthesis, zero external telemetry. Strictly deterministic on-device pipelines and local adapters. Cloud-dependent actions return `NEEDS_USER_ACTION` explaining that Local-First Strict mode is active.
- **`MODE_CLOUD_CONSENT`:** Opt-in cloud AI/vision inference gated by a mandatory per-action **Nutrition Consent Label** (`ConsentRecord`: `artifactId`, `destination`, `fieldsShared[]`, `approvedByUser`, `timestampMs`) displayed BEFORE any data leaves the device. Enterprise/Intune device policy can hard-lock the device to `MODE_LOCAL_STRICT`.

### 4.2 Stage-0 `HardExclusionPolicy` (Intune / Android Enterprise Compliant)
Execute inside `SolosCapabilityBroker` **BEFORE** archetype classification, reading, pixel capture, overlay mounting, audio capture, persistence, or export:
- Query authoritative **WMS `FLAG_SECURE`**, **`KeyguardStateController.isUnlocked()`**, **`DevicePolicyManager`** (screen capture disabled, cross-profile data sharing restrictions, managed work-profile suspension), and **sensitive package exclusions** (banking/finance/wallets, password managers, 2FA/authenticators, medical portals, `PermissionController` — using segment-bounded matching so `com.uworld.qbank` is NOT false-blocked!).
- Separate policy decisions for: `read_text`, `capture_pixels`, `show_overlay`, `record_audio`, `persist_local`, and `export_sink`.
- **Default-Deny:** If window identity, user/profile, or policy state cannot be established authoritatively, deny acquisition and show a clear `"Protected surface — capture unavailable"` state.
- **ZERO Automatic Clipboard Escape Hatch:** Never fall back to `ClipboardManager` when a sink fails (`EXTRA_IS_SENSITIVE` controls preview UI only — it is NOT encrypted storage and does NOT prevent clipboard inspection). Clipboard is permitted ONLY as an explicit, user-selected destination.

### 4.3 Per-User Encrypted Storage & True Zero-Retention Opt-Out
- **Encryption:** Store persisted artifacts, OAuth tokens (Todoist, etc.), consent records, and retry outboxes strictly in per-user credential-encrypted storage wrapped by **`AndroidKeyStore` AES-256-GCM**. Probe `StrongBox` availability/latency at runtime and fall back cleanly to reviewed hardware-backed TEE (**never assume DC1 has StrongBox; never build new storage on deprecated `EncryptedSharedPreferences`**).
- **Zero Production Seed Entities:** Delete all seeded fictional personal records (`mem_person_rachel`, etc.) from production storage.
- **True Opt-Out & Complete Purge:** Keep unconfirmed staging ephemeral in RAM with expiry. When `saveToMemory == false` (or enterprise memory-off policy is active), persist **ZERO** extracted payloads across vault, `PipeExecutionRecord` history, failed-delivery outboxes (`solos_pipe_todoist_outbox.json`), rollback snapshots, or logcat. `purgeAll()` MUST cryptographically destroy/overwrite ALL stores including retry outboxes.
- **11 Canonical App Archetypes (`spec/app-archetypes.json` ↔ `spec/solshim-v2.schema.json`):** Sync all 11 canonical archetypes — including **`exam_qbank`** (`com.uworld.qbank`, `com.amboss.medical.knowledge`, `com.kaplan.qbank`) with distinct Timed Block vs. Post-Block Error Diagnosis tools — and never confuse archetype classification with runtime adapter capability.

---

## 5. ANDROID 12+ UNTRUSTED-TOUCH SAFE LIGHT RING, DISPLAY LEASE & STYLUS

### 5.1 Solving Android 12+ Touch Obscuration (`α_combined`) on `vext_jagar`
In Android 12+ (API 31+), `View` paint alpha (`ringOpacity`) and `WindowManager.LayoutParams.alpha` are **independent**. Android's `InputDispatcher` evaluates touch obscuration using **window geometry and `LayoutParams.alpha`**. For overlapping application overlays from the same UID:

$$\alpha_{\mathrm{combined}} = 1 - \prod_i (1 - \alpha_i)$$

Two overlapping windows at `0.6` yield `0.84`, exceeding the default `InputManager.getMaximumObscuringOpacityForTouch()` (`0.8f`) and silently dropping taps on Zoom's Mute/Video/Chat/Leave controls! Query `getMaximumObscuringOpacityForTouch()` on the actual `vext_jagar` build and implement one of these two **qualified architectures**:

1. **Option 1 — Bounded 4-Edge Non-Overlapping Optical Bars (Preferred Default):**
   - Compose the Light Ring as **4 strictly bounded, non-overlapping edge windows** (Top, Left, Right, Bottom with arch safe-zone cutout over Zoom controls), leaving the **central interactive aperture 100% uncovered by any overlay window**. Zero touch obscuration over app controls even without privileged trust flags.
2. **Option 2 — Dedicated Platform-Owned Optical Surface (Privileged SystemUI/Broker):**
   - If a unified optical surface is required, host it inside the privileged platform-signed `SolosCapabilityBroker` / SystemUI layer with **`INTERNAL_SYSTEM_WINDOW`** AND narrowly reviewed WMS **`PRIVATE_FLAG_TRUSTED_OVERLAY`**. (**Note:** `INPUT_FEATURE_NO_INPUT_CHANNEL` alone does **NOT** establish trusted-overlay status in upstream AOSP `WindowState`!)
- Qualify real touch delivery on Zoom controls, edge gestures, overlapping masks, rotation (`1184×1584` ↔ `1584×1184`), IME, split-screen, and overlay suppression on **both `JMBR00380` and `JMBR00405`**.

### 5.2 IBinder-Atomic Display Frontlight & Amber Lease
- Move frontlight brightness + `screen_brightness_amber_rate` lease management out of app-side `SharedPreferences` into **`SolosCapabilityBroker` / `DisplayManagerService`**, keyed by caller `IBinder` token (`linkToDeath`).
- On normal release, caller process death, user switch, or reboot: restore exact baseline brightness mode, brightness value, and amber rate (performing `pokeBacklight` + verifying restoration succeeded **before** clearing the lease!).
- Preserve user manual slider edits made while a lease is active rather than clobbering them on teardown. Inspect the actual `vext_jagar` Lights HAL path before proposing any HAL changes.

### 5.3 Modal Wacom Stylus First (No Global Pilfering in v1)
- Ship **explicitly activated modal ink surfaces** (Ink Checklist, Wacom Image Occlusion mask editor, Recall Scratchpad) in v1 while preserving ordinary foreground app stylus dispatch everywhere else.
- Mandatory fixes already landed in `ink/`:
  - **`ACTION_CANCEL` Rollback:** Never persist interrupted strokes on `ACTION_CANCEL` (and handle `FLAG_CANCELED`).
  - **Timed Palm-Rejection Window:** Replace permanent `stylusEverSeen` finger lockout with a timed `1200 ms` palm-rejection window after last stylus hover/contact so finger taps/scrolls recover immediately when the pen lifts.
  - **Spatial Distance Cutoff (`<= 280 dp/px`):** Unrelated distant sketches stay cleanly unattached (`matchedTaskIndex = -1`) instead of binding `>900 px` away.
  - **Off-Main-Thread Draft Serialization:** Never flush ink drafts synchronously on stroke `ACTION_UP`.
- **Defer** system-wide `InputDispatcher` barrel-button clutch pilfering until input-stack qualification (pilfering after `DOWN` races foreground gesture ownership).

---

## 6. EXACT VERSIONED ASYNC IPC CONTRACT (`ContextualSlotContract`)

Share `ContextualSlotContract` as a small compile-time **`java_library` (`solos-contextual-contract`)** linked by SystemUI, `SolosCapabilityBroker`, and `SolosContextualRuntime`.

### 6.1 Hardened Provider & Async Lifecycle Rules
1. **Manifest + Method Authorization:** Declare **`android:permission="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS"`** directly on the `<provider>` tag in the OS-specific `AndroidManifest.xml`, PLUS method-level caller UID/signature, `UserHandle`, and operation checks. **Remove test-only shell/root authorization paths and standalone `catchStripView` sticky-restart mode from production OS builds!**
2. **Non-Blocking Lifecycle:** Move heavyweight storage/registry initialization OUT of `ContentProvider.onCreate()`. Bound payload sizes, concurrent calls, and outstanding operations.
3. **Versioned Async Operation States (Zero `runOnMainSync()` Lies!):** Replace `runOnMainSync()` with monotonic operation IDs, deadlines, cancellation tokens, task/user generation checks, and explicit `RESULT_OP_STATUS ("op_status")` values:
   - **`"completed"`** (`OP_STATUS_COMPLETED`) — operation verified complete.
   - **`"queued_async"`** (`OP_STATUS_QUEUED_ASYNC`) — accepted and executing off-Binder; authoritative state arrives via `ContentObserver` / targeted broadcast.
   - **`"timed_out"`** (`OP_STATUS_TIMED_OUT`) — caller budget exceeded and cancellation requested; **NEVER return `{ ok: true, is_active: false }`** while an overlay is still mounting!
   - Drop stale completions if `(userId, taskId, taskGeneration)` changed before commit.

### 6.2 Authority, Reactive URIs & Exact `ContentResolver.call()` Table (1:1 Synced with `ContextualSlotContract.java`)

- **Authority:** `"com.daylight.solos.contextual.provider"` (`content://com.daylight.solos.contextual.provider`)
- **Permission:** `"com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS"` (`signature|privileged`)
- **Reactive `ContentObserver` URIs:** `URI_ACTIVE_APP` (`/active_app`), `URI_SLOTS` (`/slots`), `URI_ACTIVE_SHIMS` (`/active_shims`), `URI_CATALOG` (`/catalog`), `URI_MEMORY_VAULT` (`/memory_vault`), **`URI_PRIVACY_MODE` (`/privacy_mode`)**

| Method Constant | Exact String | Request `Bundle` Extras | Response `Bundle` Keys |
|---|---|---|---|
| `METHOD_GET_ACTIVE_SLOTS` | `"GET_ACTIVE_SLOTS"` | `"package"` *(from SystemUI `TaskStackChangeListener`)* | `"ok"`, `"active_app_json"`, `"profile_json"`, `"slots_json"`, `"pinned_apps_json"`, `"system_settings_json"`, `"active_shims_json"`, `"privacy_mode_json"` |
| `METHOD_TOGGLE_SHIM` | `"TOGGLE_SHIM"` | `"package"`, `"slot_id"`, `"active"` *(opt bool)* | `"ok"`, `"is_active"`, **`"op_status"`** (`completed`\|`queued_async`\|`timed_out`), **`"receipt_json"`**, `"active_shims_json"`, `"error"` |
| `METHOD_UPDATE_SHIM_PARAM` | `"UPDATE_SHIM_PARAM"` | `"package"`, `"slot_id"`, `"param_key"`, `"param_value"`, `"param_type"` | `"ok"`, `"slot_json"`, `"op_status"`, `"error"` |
| `METHOD_SWAP_SLOT` | `"SWAP_SLOT"` | `"package"`, `"slot_index"` (`0..4`), `"slot_json"` or `"slot_id"` | `"ok"`, `"slots_json"`, `"error"` |
| `METHOD_SYNTHESIZE_AI_SHIM` | `"SYNTHESIZE_AI_SHIM"` | `"package"`, `"prompt"`, `"bind_slot_index"`, `"dry_run"` *(bool)*, `"voice_transcript"` *(opt)* | `"ok"`, `"slot_json"`, `"solshim_v1_json"`, `"solshim_v2_json"`, `"verification_json"`, `"live_controls_json"`, `"diff_summary"`, `"receipt_json"`, `"slots_json"`, `"error"` |
| `METHOD_REFINE_AI_SHIM` | `"REFINE_AI_SHIM"` | `"package"`, `"base_slot_json"`, `"prompt"`, `"locked_params"`, `"dry_run"`, `"bind_slot_index"` | `"ok"`, `"slot_json"`, `"solshim_v2_json"`, `"verification_json"`, `"live_controls_json"`, `"diff_summary"`, `"receipt_json"`, `"slots_json"`, `"error"` |
| `METHOD_RUN_CROSS_APP_PIPE` | `"RUN_CROSS_APP_PIPE"` | `"package"`, `"pipe_id"` / `"pipe_spec_json"`, `"payload_json"`, **`"staged_artifact_json"`**, **`"artifact_id"`**, **`"stage_id"`**, **`"staged_payload_json"`**, `"dry_run"`, `"user_confirmed"` | `"ok"`, `"pipe_result_json"`, **`"receipt_json"`**, **`"op_status"`**, `"taint_decision_json"`, `"error"` *(executes exact reviewed stage — zero commit-time recomputation!)* |
| `METHOD_EVAL_VIEW_TRANSFORM` | `"EVAL_VIEW_TRANSFORM"` | `"package"`, `"lens_kind"`, `"screen_snapshot_json"`, `"staged_artifact_json"`, `"bounds_json"` | `"ok"`, `"view_transform_json"`, `"receipt_json"`, `"taint_decision_json"`, `"error"` |
| `METHOD_RUN_MICRO_APPLET` | `"RUN_MICRO_APPLET"` | `"package"`, `"applet_id"` / `"applet_spec_json"`, `"applet_action"`, `"payload_json"`, `"bounds_json"` | `"ok"`, `"applet_state_json"`, `"solshim_v2_json"`, `"receipt_json"`, `"error"` |
| `METHOD_QUERY_MEMORY_VAULT` | `"QUERY_MEMORY_VAULT"` | `"memory_op"` (`query`\|`add`\|`upsert`\|`append_note`\|`list_history`\|`undo_last`\|`purge`), `"memory_query"`, `"package"`, `"memory_entry_json"` | `"ok"`, `"memory_json"`, `"receipt_json"`, `"error"` |
| **`METHOD_GET_PRIVACY_MODE`** | **`"GET_PRIVACY_MODE"`** | *(none)* | `"ok"`, **`"privacy_mode_json"`** (`mode`, `cloudAllowed`, `consentLogCount`), `"error"` |
| **`METHOD_SET_PRIVACY_MODE`** | **`"SET_PRIVACY_MODE"`** | **`"privacy_mode"`** (`"local_strict"` \| `"cloud_consent"`) | `"ok"`, **`"privacy_mode_json"`**, **`"receipt_json"`**, `"error"` *(notifies `URI_PRIVACY_MODE`)* |
| **`METHOD_RESOLVE_DOC_ANCHOR`** | **`"RESOLVE_DOC_ANCHOR"`** | **`"doc_anchor_uri"`** (`solos://doc-anchor/v1?...`), `"package"` *(opt)* | `"ok"`, **`"doc_anchor_json"`** (parsed anchor + resolved target intent/package), **`"receipt_json"`**, `"error"` |
| `METHOD_LIST_CATALOG` / `GET_ACTIVE_SHIMS` / `RESET_APP` / `EXPORT_BUNDLE` / `IMPORT_BUNDLE` | *(exact names)* | `"package"` / `"bundle_json"` | `"ok"`, corresponding `*_json`, `"error"` |

---

## 7. SOURCE-BUILT `Android.bp`, SPLIT `privapp-permissions`, FGS TYPES & SELINUX (`system_ext`)

### 7.1 Source-Built `Android.bp` (NEVER Import Debug Prebuilt APKs!)
Build from reviewed source with an **OS-specific `AndroidManifest.xml`** (removing sideload standalone catch-strip components & test auth backdoors), pinned assets (`app-archetypes.json`, `contextual-shortcuts.json`), and a shared contract library:

```bp
// Shared IPC contract linked by SystemUI, Capability Broker, and Restricted Runtime
java_library {
    name: "solos-contextual-contract",
    srcs: [
        "src/com/daylight/solos/contextual/ipc/ContextualSlotContract.java",
        "src/com/daylight/solos/contextual/artifact/CapturedArtifact.java",
        "src/com/daylight/solos/contextual/artifact/DocAnchorResolver.java",
        "src/com/daylight/solos/contextual/artifact/ExecutionReceipt.java",
    ],
    sdk_version: "system_current",
    system_ext_specific: true,
}

// Narrow OS Capability Broker (privileged system_ext — NO internet/net_domain!)
android_app {
    name: "SolosCapabilityBroker",
    srcs: ["src/com/daylight/solos/contextual/broker/**/*.java"],
    manifest: "AndroidManifest.broker.os.xml",
    resource_dirs: ["res"],
    static_libs: ["solos-contextual-contract"],
    platform_apis: true,
    certificate: "platform",
    privileged: true,
    system_ext_specific: true,
    required: ["privapp_whitelist_com.daylight.solos.broker"],
}

// Restricted Middleware Runtime (separate process, non-privileged or tightly scoped)
android_app {
    name: "SolosContextualQS",
    srcs: ["src/com/daylight/solos/contextual/**/*.java"],
    exclude_srcs: ["src/com/daylight/solos/contextual/broker/**/*.java"],
    manifest: "AndroidManifest.os.xml",
    resource_dirs: ["res"],
    asset_dirs: ["assets"],
    static_libs: ["solos-contextual-contract"],
    sdk_version: "current",
    certificate: "platform", // Shared signature only for broker/SystemUI IPC; NOT privileged unless verified needed
    system_ext_specific: true,
    required: ["privapp_whitelist_com.daylight.solos.contextual"],
}

prebuilt_etc {
    name: "privapp_whitelist_com.daylight.solos.broker",
    sub_dir: "permissions",
    src: "etc/permissions/privapp-permissions-solos-broker.xml",
    filename_from_src: true,
    system_ext_specific: true,
}

prebuilt_etc {
    name: "privapp_whitelist_com.daylight.solos.contextual",
    sub_dir: "permissions",
    src: "etc/permissions/privapp-permissions-solos-contextual.xml",
    filename_from_src: true,
    system_ext_specific: true,
}
```

### 7.2 Split `privapp-permissions` XMLs & Android 14+ Foreground Service (`FGS`) Types
**DO NOT mix signature permissions, privileged permissions, ordinary permissions, and AppOps in one blanket XML!** Resolve every permission against the pinned AOSP framework `AndroidManifest.xml` for `/system_ext`:
- **Privileged grants ONLY (`privapp-permissions-*.xml`):** List ONLY permissions with `protectionLevel="...|privileged"` that are actually declared in that APK's `<uses-permission>` (never dump ordinary permissions like `RECEIVE_BOOT_COMPLETED` or AppOp permissions like `SYSTEM_ALERT_WINDOW` / `WRITE_SETTINGS` into `privapp-permissions` without checking framework definitions!).
  - **`privapp-permissions-com.android.systemui.xml`** (additive):
    ```xml
    <privapp-permissions package="com.android.systemui">
        <permission name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />
    </privapp-permissions>
    ```
  - **`privapp-permissions-solos-broker.xml`** (minimal — audit every line against actual broker code):
    ```xml
    <permissions>
        <privapp-permissions package="com.daylight.solos.broker">
            <permission name="android.permission.WRITE_SECURE_SETTINGS" />
            <permission name="android.permission.START_ACTIVITIES_FROM_BACKGROUND" />
            <permission name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />
        </privapp-permissions>
    </permissions>
    ```
  - *(Signature-only permissions such as `INTERNAL_SYSTEM_WINDOW` are granted via platform signing + manifest declaration, NOT privileged allowlisting; AppOps such as `PACKAGE_USAGE_STATS` / `SYSTEM_ALERT_WINDOW` are managed via AppOps / default-permissions where genuinely needed; `android:allowBackup="false"` is mandatory on BOTH manifests!)*
- **Android 14+ Foreground Service (`FGS`) Types:** Verify the pinned `targetSdkVersion` of `vext_jagar` (API 33 vs. 34+). Explicitly declare `android:foregroundServiceType` (e.g., `specialUse` with `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" .../>` or `shortService`) on any foreground service, declare the corresponding `FOREGROUND_SERVICE_*` permission, and **remove unbounded sticky foreground services** (`START_STICKY` restarting standalone overlay mode is forbidden in OS builds).

### 7.3 Treble-Clean SELinux Policy (`PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`)
**CRITICAL BUILD-SYSTEM FIX:**
- **NEVER use `BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`** (wrong variable from V2!). Register the policy directory in `device/daylight/vext_jagar/device.mk` using **`PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`** (and verify whether your pinned AOSP branch maps `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` or `SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` in `system/sepolicy/README.md`).
- Never place `coredomain` policy under `vendor/` (fails Treble `neverallow`).
- **Verify SystemUI's actual SELinux domain** on `vext_jagar` (`adb shell ps -AZ | grep systemui` — stock AOSP uses `platform_app`, some forks define a custom domain).
- **Network Isolation:** Note that `net_domain(...)` does **NOT** enforce a hostname allowlist! Therefore:
  - **`solos_capability_broker`** MUST **NOT** have `net_domain` (zero network socket access!).
  - Only **`solos_contextual_runtime`** (the unprivileged/restricted middleware process) may hold `net_domain` for opt-in allowlisted adapters when `MODE_CLOUD_CONSENT` or explicit user-configured Todoist/Anki sync is invoked.

```makefile
# In device/daylight/vext_jagar/device.mk
PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS += \
    device/daylight/vext_jagar/sepolicy/system_ext/private

PRODUCT_PACKAGES += \
    SolosCapabilityBroker \
    SolosContextualQS \
    privapp_whitelist_com.daylight.solos.broker \
    privapp_whitelist_com.daylight.solos.contextual
```

```te
# device/daylight/vext_jagar/sepolicy/system_ext/private/seapp_contexts
user=_app isPrivApp=true seinfo=platform name=com.daylight.solos.broker domain=solos_capability_broker type=privapp_data_file levelFrom=all
user=_app seinfo=platform name=com.daylight.solos.contextual domain=solos_contextual_runtime type=app_data_file levelFrom=all
```

```te
# device/daylight/vext_jagar/sepolicy/system_ext/private/solos_capability_broker.te
type solos_capability_broker, domain, coredomain;
app_domain(solos_capability_broker)
# INTENTIONALLY NO net_domain(solos_capability_broker) — zero network exfiltration surface!

binder_call(platform_app, solos_capability_broker)
binder_call(solos_capability_broker, platform_app)
binder_call(solos_capability_broker, solos_contextual_runtime)
binder_call(solos_contextual_runtime, solos_capability_broker)
binder_call(solos_capability_broker, system_server)

allow solos_capability_broker activity_service:service_manager find;
allow solos_capability_broker activity_task_service:service_manager find;
allow solos_capability_broker window_service:service_manager find;
```

```te
# device/daylight/vext_jagar/sepolicy/system_ext/private/solos_contextual_runtime.te
type solos_contextual_runtime, domain, coredomain;
app_domain(solos_contextual_runtime)
net_domain(solos_contextual_runtime) # Only when user authorizes sync or MODE_CLOUD_CONSENT

binder_call(platform_app, solos_contextual_runtime)
binder_call(solos_contextual_runtime, platform_app)
binder_call(solos_contextual_runtime, system_server)

allow solos_contextual_runtime activity_service:service_manager find;
allow solos_contextual_runtime media_session_service:service_manager find;
allow solos_contextual_runtime notification_service:service_manager find;
```

---

## 8. CONCRETE 3-SPRINT `vext_jagar` EXECUTION PLAN & EXPLICIT v1 CUT LIST

**v1 Program Scope:** One feature-flagged AOSP branch, one immutable `CapturedArtifact` contract, one qualified external destination adapter (AnkiDroid note/media API), three native interaction families (Modal Ink Checklist, Wacom PDF→Anki Image Occlusion + `solos://doc-anchor/v1`, Bounded Light Ring + Display Lease), and a synthetic-document read-only legal review pilot.

### Sprint 1 — Establish the OS Boundary & Prove Trustworthy Context
**Objective:** Boot a production-shaped `vext_jagar` image with `config_solos_contextual_qs_enabled = false` by default.
1. Pin exact `vext_jagar` repo manifest, platform branch, vendor revisions, target SDK, and existing SystemUI QS implementation.
2. Source-build `solos-contextual-contract`, `SolosCapabilityBroker`, and `SolosContextualQS` via `Android.bp` (`system_ext_specific: true`), OS-specific manifests, split `privapp-permissions`, and `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`.
3. Wire thin SystemUI Permutation B Switchboard + Header Privacy Toggle + `SolosForegroundTaskBridge` while preserving `QuickQSPanel`, `QSAnimator`, keyguard redaction, and stock QS fallback.
4. Implement versioned async IPC (`completed` / `queued_async` / `timed_out`), operation IDs, deadlines, cancellation, task/user generations, and service-death recovery.
5. Wire `HardExclusionPolicy` (WMS `FLAG_SECURE`, keyguard, `DevicePolicyManager`, segment-bounded exclusions) and immutable `CapturedArtifact` staging for explicit shares & authorized SAF URIs.
6. Add CI Draft 2020-12 JSON Schema validation (`spec/solshim-v2.schema.json`), multi-pillar round-trip tests, and framework instrumentation tests.

**Sprint 1 Exit Gates:**
- Clean `m SystemUI SolosCapabilityBroker SolosContextualQS` and full `vext_jagar` product build.
- Enforcing SELinux boot with zero new unexplained `avc: denied` or `privapp-permissions` violations.
- Stock QS stays 100% functional with broker/runtime disabled, absent, slow, or killed.
- Zero stale activations or misleading success states across `1,000` automated lifecycle transitions.
- Protected or unidentified surfaces refuse acquisition BEFORE reading a single byte.

### Sprint 2 — Prove Three Trustworthy Native Interactions & Encrypted Storage (Both DC1s)
**Objective:** Qualify real end-to-end interactions on `JMBR00380` and `JMBR00405` using synthetic/dedicated test accounts.
1. **Per-User Encrypted Store & Privacy Toggle:** `AndroidKeyStore` AES-256-GCM (StrongBox probe + hardware TEE fallback), `PrivacyModeController` (`MODE_LOCAL_STRICT` ↔ `MODE_CLOUD_CONSENT`), immutable `ConsentRecord`s, pre-dispatch idempotency keys, and zero opt-out payload retention across vault, history, and retry outboxes.
2. **Modal Wacom Ink Checklist + `EditDelta → teachingRules[]`:** Editable transcription, explicit unresolved-row states, `ACTION_CANCEL` rollback, `1200 ms` palm-rejection recovery, `<= 280 dp` diagram distance cutoff, off-main-thread encrypted drafts, and explicit user-saved personal rules. Keep external Todoist write adapter gated until it meets remote-receipt & idempotency parity.
3. **Textbook Figure → Wacom Image Occlusion → Anki + `solos://doc-anchor/v1`:** `DocumentRegionExtractor` preserving original + enhanced crops, native Wacom mask editor, real AnkiDroid note/media API adapter (with truthful `NEEDS_USER_ACTION` fallback when unavailable), and verified `solos://doc-anchor/v1` jump-back across reopen, rotation, and zoom.
4. **Bounded Light Ring & IBinder-Atomic Display Lease:** 4-edge non-overlapping bars (or reviewed `PRIVATE_FLAG_TRUSTED_OVERLAY`), display-service lease with `linkToDeath` recovery, manual-edit preservation, and physically verified LED restoration.

**Sprint 2 Exit Gates (on BOTH `JMBR00380` and `JMBR00405`):**
- Zero invented content, zero unrelated mutations, and zero retained source payloads after `saveToMemory: false` or `MODE_LOCAL_STRICT` opt-out.
- Zero duplicate destination records across retry, offline recovery, and `am force-stop` restart tests.
- Six independently reviewable Anki occlusion cards created in **`< 15 s` including confirmation** *(proposed product acceptance target)* with verified `solos://doc-anchor/v1` return to the exact source figure.
- Zoom Mute/Video/Chat/Leave controls remain 100% touch-operable under active Light Ring (zero `Untrusted touch due to occlusion` logcat drops in portrait & landscape).
- Brightness mode, brightness, and amber rate recover physically after clean toggle-off, `am force-stop`, and reboot.

### Sprint 3 — Silicon Qualification, Compatibility, Perfetto & Rollback
**Objective:** Produce an evidence-backed release candidate (proposed acceptance thresholds — no physical qualification is claimed until measured on both DC1s).
1. **Perfetto 60 Hz & 120 Hz Traces:** Capture matched stock-vs-enabled traces covering `FrameTimeline`, `SurfaceFlinger`, HWUI, Input, Binder, CPU/GPU frequency, and thermals under Zoom + Light Ring, Wacom Ink, PDF Occlusion, shade expansion, and sustained 45-min mixed study workloads.
2. **Wacom & Windowing Matrix:** Test primary/secondary stylus buttons, hover, palm-first/finger-first sequences, `ACTION_CANCEL`, rotation (`1184×1584` ↔ `1584×1184`), split-screen, IME transitions, and concurrent overlays.
3. **Compatibility Suites:** Run SystemUI `atest`, CTS (window management, input, accessibility, permissions, providers, device-policy/work-profile), and applicable VTS (graphics, lights, SELinux) suites against the pinned `vext_jagar` build.
4. **Operational Safety:** Validate OTA upgrade, rollback, locked boot, multi-user switching, work profiles, Intune-managed exclusion tests, and feature-flag disablement.

**Sprint 3 Proposed Release Gates:**

| Metric | Required Gate |
|---|---|
| **SystemUI Stability** | Zero attributable crashes, ANRs, or restart loops across qualification |
| **Frame Pacing (60 / 120 Hz)** | Explicit `16.67 ms` / `8.33 ms` `FrameTimeline` deadline analysis; `<= 1` percentage-point additional missed frames vs. matched stock baseline |
| **Input & Stylus** | Zero incorrect gesture ownership; zero `Untrusted touch` drops on Zoom controls |
| **Display & Frontlight** | Zero stranded frontlight leases across toggle, force-stop, user-switch, and reboot matrix |
| **Privacy & Policy** | Zero protected-window captures, zero unauthorized writes, zero opt-out payload persistence |
| **Compatibility** | Zero new unexplained `atest` / CTS / VTS failures |
| **Reversibility** | `config_solos_contextual_qs_enabled = false` restores stock QS independently of middleware availability |

### Explicit v1 Cut / Defer List (DO NOT BUILD IN v1)
1. **Global `RenderEngine` / SkSL chroma remapping** (unmeasured `~1.8 GB/s` full-frame pass & HWC fallback thermal cost).
2. **System-wide Wacom barrel clutch & `InputDispatcher` pilfering** (gesture-ownership races with foreground apps).
3. **Continuous `AccessibilityService` scraping or automatic background screenshot OCR** (privacy & IPC jitter).
4. **Universal AI-generated `MicroApplet` execution** (lossy interchange & missing adapters — ship qualified built-ins only).
5. **Autonomous cross-app voice/lasso mutations** (require explicit reviewed staging & real adapter receipts).
6. **General-purpose persistent Personal Memory Vault** (ship matter/user-isolated encrypted artifact store with memory-off default first).
7. **Spotify A–B looping & tempo manipulation** (no verified session-specific seek/speed adapter).
8. **Universal multi-destination pipes with one-tap global undo** (external transactional guarantees unavailable).
9. **Mandatory 6-tile, 3-page QS carousel redesign** (unnecessary SystemUI regression surface — ship Permutation B).
10. **Unconsented cloud AI processing of arbitrary foreground windows** (strictly gated behind `MODE_CLOUD_CONSENT` + per-action Nutrition Consent Label).

---

## 9. OWNER-COORDINATED DUAL-DC1 QUALIFICATION HARNESS (`JMBR00380` & `JMBR00405`)

**Multi-Thread Hardware Etiquette:** Before touching `JMBR00380` (`rooted 3`) or `JMBR00405` (`rooted 4`), verify no other session holds a lease on that serial. Always trap exits to **preserve logs and restore baseline brightness, amber rate, privacy mode, and package enabled state** on failure!

```bash
#!/usr/bin/env bash
set -euo pipefail
SERIAL="${1:?Usage: $0 <adb-serial e.g. JMBR00380 or JMBR00405>}"
ADB="adb -s $SERIAL"
AUTH="content://com.daylight.solos.contextual.provider"
LOGDIR="/tmp/solos_v3_qual_${SERIAL}_$(date +%Y%m%d_%H%M%S)"
mkdir -p "$LOGDIR"

BASE_BRIGHT="$($ADB shell settings get system screen_brightness | tr -d '\r')"
BASE_AMBER="$($ADB shell settings get system screen_brightness_amber_rate | tr -d '\r')"
SYSUI_PID_BEFORE="$($ADB shell pidof com.android.systemui | tr -d '\r')"

cleanup() {
    local rc=$?
    echo "==> [cleanup rc=$rc] Saving logs to $LOGDIR & restoring baseline device state..."
    $ADB logcat -d > "$LOGDIR/logcat.txt" || true
    $ADB shell dumpsys window windows > "$LOGDIR/windows.txt" || true
    $ADB shell pm enable com.daylight.solos.contextual >/dev/null 2>&1 || true
    $ADB shell content call --uri "$AUTH" --method SET_PRIVACY_MODE --extra privacy_mode:s:local_strict >/dev/null 2>&1 || true
    $ADB shell settings put system screen_brightness_amber_rate "$BASE_AMBER" >/dev/null 2>&1 || true
    $ADB shell settings put system screen_brightness "$BASE_BRIGHT" >/dev/null 2>&1 || true
    echo "==> Logs preserved in $LOGDIR"
    exit $rc
}
trap cleanup EXIT

$ADB logcat -c
echo "==> 1. Verify Privacy Mode default (local_strict) & round-trip toggle"
$ADB shell content call --uri "$AUTH" --method GET_PRIVACY_MODE | grep -q "local_strict"
$ADB shell content call --uri "$AUTH" --method SET_PRIVACY_MODE --extra privacy_mode:s:cloud_consent | grep -q "cloud_consent"
$ADB shell content call --uri "$AUTH" --method SET_PRIVACY_MODE --extra privacy_mode:s:local_strict | grep -q "local_strict"

echo "==> 2. Verify solos://doc-anchor/v1 resolver & exam_qbank archetype classification"
$ADB shell content call --uri "$AUTH" --method RESOLVE_DOC_ANCHOR \
    --extra doc_anchor_uri:s:"solos://doc-anchor/v1?app=pdf_textbook&doc=linear-algebra&page=142&section=4.3" \
    | grep -q "ok=true"
$ADB shell content call --uri "$AUTH" --method GET_ACTIVE_SLOTS \
    --extra package:s:com.uworld.qbank | grep -q "qbank_timed_block_pacer"

echo "==> 3. Verify Light Ring + Android 12+ Untrusted-Touch check + IBinder death restore"
$ADB shell content call --uri "$AUTH" --method TOGGLE_SHIM \
    --extra package:s:us.zoom.videomeetings --extra slot_id:s:zoom_light_ring --extra active:b:true \
    | grep -Eq "op_status=(completed|queued_async)"
sleep 1
$ADB shell dumpsys window windows | grep -qi "LightRing"
# Simulate tap inside central Zoom aperture & check zero untrusted-touch occlusion drops
$ADB shell input tap 592 792
if $ADB logcat -d | grep -qi "Untrusted touch due to occlusion"; then
    echo "FAIL: Android 12+ untrusted touch occlusion detected under Light Ring!"; exit 1
fi
# Kill runtime process & verify display lease restores baseline brightness + amber
$ADB shell am force-stop com.daylight.solos.contextual
sleep 1
$ADB shell content call --uri "$AUTH" --method GET_ACTIVE_SHIMS >/dev/null
sleep 1
[[ "$($ADB shell settings get system screen_brightness | tr -d '\r')" == "$BASE_BRIGHT" ]] || { echo "FAIL: brightness not restored"; exit 1; }
[[ "$($ADB shell settings get system screen_brightness_amber_rate | tr -d '\r')" == "$BASE_AMBER" ]] || { echo "FAIL: amber not restored"; exit 1; }

echo "==> 4. Verify SystemUI survives middleware disablement & zero SELinux denials"
$ADB shell pm disable-user --user 0 com.daylight.solos.contextual >/dev/null
$ADB shell cmd statusbar expand-settings && sleep 1 && $ADB shell cmd statusbar collapse
$ADB shell pm enable com.daylight.solos.contextual >/dev/null
[[ "$($ADB shell pidof com.android.systemui | tr -d '\r')" == "$SYSUI_PID_BEFORE" ]] || { echo "FAIL: SystemUI crashed!"; exit 1; }
if $ADB logcat -d | grep -E "avc: denied.*(platform_app|solos_capability_broker|solos_contextual_runtime)"; then
    echo "FAIL: SELinux denials detected!"; exit 1
fi

echo "==> 5. Capture 60/120Hz framestats baseline"
$ADB shell dumpsys gfxinfo com.android.systemui framestats > "$LOGDIR/sysui_framestats.txt"
echo "ALL V3 QUALIFICATION SMOKE CHECKS PASSED on $SERIAL (artifacts in $LOGDIR)."
```
