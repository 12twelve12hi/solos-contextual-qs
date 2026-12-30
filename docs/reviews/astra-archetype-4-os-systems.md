> **Reviewer:** ChatGPT Astra 6.3 (`gpt-6.3-astra`, `model_reasoning_effort=high`, Codex CLI `--sandbox read-only`)
> **Archetype #4:** Hardened Principal AOSP / Android Systems & AI-Platform Engineer for Daylight DC1 (`vext_jagar`) (`astra-arch-os-systems`)
> **Scope & Date:** Full verbatim Wave-4 AOSP merge-gate re-evaluation & 3-sprint build-server roadmap (`solos-contextual-qs` @ `9eab335`) — 2026-12-30

## 1. Wave-4 Delta Grade (Before vs. After)

**MERGE GATE — BLOCKED.** Authorize an isolated, feature-flagged AOSP integration branch. Do not merge the middleware into production SystemUI or execute the build-server prompt verbatim.

Wave 4 materially improved serialization, staging, and disclosure. It has not established trustworthy execution on Android.

I inspected all 19 requested files at `9eab33538f16814696c94af22b46312f450981a8`, compared them with Astra's earlier review of `06e80d3` plus its live working tree, and independently exercised the current codecs and selected execution paths.

| Dimension | Astra 6.3 | Wave 4 | Engineering assessment |
|---|---:|---:|---|
| Architecture / Schema | C+ | **B−** | Catalog serialization repaired. Behavioral interchange and policy enforcement remain incomplete. |
| Android Implementation | D+ | **C** | Real middleware exists, but critical execution, persistence, lifecycle and consent paths remain unreliable. |
| PWA Prototype | B− | **B** | Better reviewed-payload fidelity and customization. Still contains consequential simulation and privacy defects. |
| **Overall** | **C+** | **B− as prototype / NO-GO as OS integration** | Worth continuing with substantially narrower scope. |

Original grades and verdict are at `docs/reviews/EXTERNAL_ASTRA_6_3_REVIEW.md:12–23`. I disagree with the blanket P0 closure assessment at `docs/reviews/FINAL_CARBON_HOLISTIC_AUDIT_V2.md:57–74`.

### Independent verification

| Check | Result |
|---|---|
| Java 11 source compilation against Android 33, in memory | **PASS — 194 classes** |
| Java catalog exports against actual Draft 2020-12 schema | **172/172 PASS**, previously 123/172 |
| JavaScript catalog exports against same schema | **172/172 PASS**, previously 161/172 |
| Five documented v2 recipes | **5/5 PASS** |
| Worked Word recipe → Java decode → re-export | **FAIL — output pipe disappears** |
| Java `saveToMemory:false` synthetic PDF execution | **FAIL — extracted payload retained in vault history** |
| PWA memory opt-out through tile dispatch | **FAIL — 3/3 synthetic cases produced memory receipts** |
| Full 589-assertion JVM suite | **Reported, not independently rerun** |
| AOSP build, SELinux boot, physical DC1, live destination writes | **BLOCKED — no qualification evidence** |

I used Ajv 2020 with format assertions disabled, matching Astra's methodology. The repository is read-only here, so I compiled and exercised Java in memory. The full smoke runner deletes and recreates build directories and requires filesystem-backed persistence tests (`android/test/run-tests.sh:9–44`, `android/test/SmokeTest.java:72–77`).

Crucially, `SmokeTest.java:638–678` counts exports and checks selected fields. It does **not** perform JSON Schema validation. Its compilation list also excludes the provider, coordinator, actual Light Ring window, stylus overlay and input execution bridge.

*Java paths below are relative to `android/src/com/daylight/solos/contextual/`.*

### Reopening the eleven Astra P0s

| P0 | Verdict | Direct source evidence |
|---|---|---|
| **1. Invented Android content** | **Partial** | `io/CrossAppPipeEngine.java:911–924,1048–1053` genuinely returns `awaiting_user_input`. `engine/ShimEngineCoordinator.java:376–395,842–920` now mounts confirmation, but supplies only package, slot and title. Preview truncates at 260 characters and offers no actual source editor. |
| **2. Privacy labels** | **Partial** | Ink disclosure is substantially corrected at `model/SolShimCodec.java:215–258`. Vault accurately declares plaintext at `io/MemoryVaultStore.java:573–585`. Actual storage protection remains unfinished. |
| **3. Delivery receipts** | **Partial** | `io/CrossAppPipeEngine.java:1240–1249,1436–1464` checks HTTP status and queues failures. However, `:817–848` can aggregate `intent_launched` into `committed`. Calendar dispatch at `:1292–1300` ignores the reviewed time and substitutes **now + 30 minutes**. |
| **4. Word Redline Lens** | **Partial** | `io/ViewTransformEngine.java:349–428,1112–1127` implements a genuine text projection. It invents author/edit semantics from ordinary paragraphs and uses a single `UnderlineSpan` plus bold. No chroma analysis exists. |
| **5. Schema/interchange** | **Partial** | Structural compliance genuinely repaired. `model/SolShimCodec.java:830–883` decodes multiple pillars, but `:194–208` exports one. `:835–838` short-circuits when `ui` exists. The worked Word recipe loses its pipe on re-export. |
| **6. Voice and lasso** | **OPEN** | `android/AndroidManifest.xml:26` adds `RECORD_AUDIO`. `io/InputModalityEngine.java:909–917` still inserts simulated speech and `:972–984` returns `"Applied"` after updating a local map. Production coordinator constructs this default bridge at `engine/ShimEngineCoordinator.java:118`. |
| **7. PWA reviewed payload** | **Substantially fixed** | `web/js/io/io-output-engine.js:1879–1897,930–951` commits staged entities directly. `web/js/store.js:870–902` still supplies canned textbook equations and Word obligations. |
| **8. Memory opt-out and overrides** | **OPEN** | Array callback overrides are fixed at `web/js/store.js:672,724–748`. But `:855–908` rebuilds configurations without preserving the opt-out. Android similarly chooses `PipeSpec.builtin(pipeId)` over customized configuration at `engine/ShimEngineCoordinator.java:382–385`. |
| **9. Ink draft race** | **Partial** | `ink/StylusChecklistOverlay.java:1211–1228,1308–1314` adds a meaningful generation guard. Completion still marks the submission sent and clears matching drafts without independently checking durable delivery. `ink/OcrPipeline.java:479–494` still gives invented placeholder text `0.72` confidence. |
| **10. Touch and frontlight** | **OPEN — documentation only** | The prompt now acknowledges the problem at `docs/AOSP_BUILD_SERVER_PROMPT.md:312–314`. The window and recovery code remain materially unchanged. |
| **11. IPC timeout** | **OPEN — documentation only** | Prompt `:162` specifies asynchronous states. `engine/ShimEngineCoordinator.java:309–312,976–1006` still times out without cancelling work. `ipc/ContextualSlotProvider.java:268–276` still publishes the returned boolean as success. |

Three additional results from my synthetic Java runs are particularly revealing:

- An ordinary unchanged paragraph became **`§1 [OP] INS:Ordinary unchanged text`**.
- `"word redline triage"` produced **`custom_habit_counter`**.
- A PDF pipe configured with Anki alone retained its extracted content in `pipeHistory`.

The PWA opt-out reproduction used the actual store, staging and commit functions with the modal handoff substituted in Node. Kindle, Word and PDF all generated `memory_vault` receipts under the tested configurations.

**Architecture penalty:** `spec/solshim-v2.schema.json:1575` accepts `clamp`, while `io/MicroAppletRuntime.java:97–100` rejects it. The schema permits `android_share_intent` at `:877,1901`, while `model/SolShimCodec.java:939–947` converts unrecognized sink kinds into `memory_vault`. Unsupported operations should fail explicitly.

---

## 2. Remaining Real-Hardware / AOSP Blockers (Merge Gate for `vext_jagar` / `JMBR00380` & `JMBR00405`)

### P0-A — Android 12+ touch occlusion

`engine/LightRingEngine.java:295–322` creates a fullscreen `TYPE_APPLICATION_OVERLAY` with `FLAG_NOT_TOUCHABLE`.

`setOpacity()` at `:195–196` changes `LightRingView.ringOpacity`. `engine/LightRingView.java:90–91,122–124` applies that opacity to paint. **The window's `LayoutParams.alpha` remains a separate quantity.**

Android evaluates obscuration using window geometry and window alpha. For overlapping application overlays from the same UID, combined opacity is

\[
\alpha_{\mathrm{combined}}=1-\prod_i(1-\alpha_i)
\]

Two overlapping windows at 0.6 produce 0.84, exceeding the standard 0.8 maximum. Query `InputManager.getMaximumObscuringOpacityForTouch()` on the actual build. Upstream AOSP also clamps certain non-touchable application overlays, potentially reducing the intended illumination. Verify the fork's behavior. [Android window rules](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_NOT_TOUCHABLE) · [AOSP DisplayPolicy](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/services/core/java/com/android/server/wm/DisplayPolicy.java)

**Required change**

- Prefer four genuinely bounded, nonoverlapping optical edge surfaces with an unobscured central aperture.
- For a privileged alternative, use a dedicated SystemUI-owned optical surface with narrowly reviewed WMS trust. `INPUT_FEATURE_NO_INPUT_CHANNEL` alone does not establish trusted-overlay status. [AOSP WindowState](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/wm/WindowState.java)
- Test Zoom controls, edge gestures, overlapping masks, rotation, keyboard, split-screen and overlay suppression on both devices.

**No observed Zoom failure is being asserted.** Touch delivery remains unqualified.

### P0-B — Foreground identity and semantic capture

`android/res/xml/accessibility_foreground_observer.xml:10–16` correctly sets `canRetrieveWindowContent="false"` and limits observation to window-state events.

The production implementation still has three conflicting assumptions:

- `io/SemanticScreenReader.java:272–378` implements accessibility traversal, but no production caller invokes that traversal.
- `engine/ShimEngineCoordinator.java:502–510` constructs synthetic snapshots.
- `ipc/ContextualSlotProvider.java:596–604,622` fabricates `"Active Session"`, `"Rachel"` and `isSecureWindow=false`, then queries memory.

Further, `spec/app-archetypes.json:9–23` specifies weighted classification. `store/ArchetypeClassifier.java:90–131,182–183` normally receives a package with null MIME and inactive hardware signals. Its six generated slots cannot establish runtime capabilities.

**Required architecture**

1. Obtain foreground identity from the existing SystemUI task-stack infrastructure, keyed by user, display, task and generation.
2. Preserve foreground identity across transient UI while independently suspending capture and overlays for permission dialogs, keyguard and protected windows. Prompt `:176–178` currently risks conflating those two responsibilities.
3. Prefer explicitly shared text, document URIs and supported assist data.
4. Evaluate `VoiceInteractionSession.onHandleAssist()` or a narrowly authorized `ActivityTaskManager` assist broker. `AssistContent` availability is app-dependent, and upstream assist requests enforce privileged permission checks. [VoiceInteractionSession](https://developer.android.com/reference/android/service/voice/VoiceInteractionSession) · [AOSP ActivityTaskManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/wm/ActivityTaskManagerService.java)
5. Require authoritative WMS/keyguard/profile checks before acquisition and again before disclosure. Treat missing provenance as unavailable.

Keep accessibility traversal demand-driven and off the UI critical path. A 240-node cap does not establish a latency bound across application IPC.

### P0-C — Vault, clipboard, credentials and transactional integrity

The most serious remaining product defect.

`io/MemoryVaultStore.java:297–302,603–614` seeds fictional personal records into an empty vault. `:800–832` serializes plaintext JSON and can silently fail persistence.

`io/CrossAppPipeEngine.java:835–848` records extracted entities regardless of whether the vault was selected as a destination. This independently explains the reproduced opt-out failure.

Additional exposure includes:

- Todoist token and Gemini key stored in ordinary preferences at `ink/TodoistApiClient.java:150–157` and `ink/OcrPipeline.java:113–123`.
- Plaintext failed-pipe outbox at `io/CrossAppPipeEngine.java:1450–1464`.
- Automatic clipboard fallback at `:1219–1222,1269–1272`. `EXTRA_IS_SENSITIVE` controls preview treatment. It does not provide encrypted storage or revoke clipboard access. [Android clipboard guidance](https://developer.android.com/develop/ui/views/touch-and-input/copy-paste)

**Required change**

- Separate per-user, credential-encrypted storage. Use AndroidKeyStore-backed AES-GCM for small records and key wrapping. Consider SQLCipher for a transactional, searchable vault, subject to dependency and licensing review.
- Probe StrongBox availability and performance. Support reviewed hardware-backed TEE fallback. Never assume DC1 has StrongBox.
- Avoid starting new infrastructure on deprecated `EncryptedSharedPreferences`. [Android Keystore](https://developer.android.com/privacy-and-security/keystore) · [EncryptedSharedPreferences](https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences)
- Keep unconfirmed staging in memory with expiry. Make clipboard an explicit destination. Delete opt-out payloads from history, retries, logs and analytics.
- Bind confirmation to an immutable stage ID, payload digest, sink list, user, source revision and expiry.
- Persist idempotency keys before external dispatch. Produce per-destination states such as `queued`, `handed_off`, `confirmed`, `failed` and `unknown`.

`ipc/ContextualSlotProvider.java:557–565` currently stages one request but recomputes on commit through `CrossAppPipeEngine.runPipe():864–866`. That violates reviewed-payload identity.

### P0-D — Binder, SystemUI lifecycle and build integration

| Blocker | Evidence and required correction |
|---|---|
| Provider authorization | `android/AndroidManifest.xml:75–80` exports the provider without a manifest permission. `ipc/ContextualSlotProvider.java:119–166` admits shell, root, system and matching-signature callers through different paths. Require manifest protection plus method-level caller, user and operation checks. Remove test-only authorization from production. |
| Binder lifecycle | Provider `onCreate():83–93` initializes storage/runtime synchronously. Move heavyweight initialization and execution off startup and Binder paths. Bound payload sizes, requests and outstanding work. |
| Timeout correctness | Replace `runOnMainSync()` with operation IDs, monotonic deadlines, generation checks, completion notifications and cancellation. A background executor with a 400 ms timeout cannot cancel an already accepted mutation. |
| Service restart | `shade/ContextualShadeService.java:124–145` maps a null sticky restart to standalone mode and installs a catch strip. Remove standalone shade behavior from the OS build. |
| Foreground service | `android/build.sh:46–47` targets 33. `android/AndroidManifest.xml:47–49` specifies no foreground service type. Resolve the product target SDK and actual service use before integration. [Android 14 FGS requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required) |
| Applet IPC | `ipc/ContextualSlotProvider.java:679–695` creates a fresh instance per action and omits the promised `solshim_v2_json`. The stateful contract at prompt `:305` is incomplete. |
| Soong | No checked-in `Android.bp`. Prompt `:188–197` proposes importing an APK. Build middleware directly from reviewed source with an OS-specific manifest, explicit assets and pinned dependencies. |
| SELinux | Prompt `:233` uses `BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`. Upstream documents `SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`. Verify the actual Sol:OS branch. `net_domain` at `:245` does not enforce a hostname allowlist. Verify SystemUI's actual domain before granting Binder access. [AOSP policy configuration](https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/main/README.md) |
| Privileged permissions | Prompt `:209–225` mixes signature permissions, privileged grants, ordinary permissions and AppOps. Resolve each against the product framework and installed partition. Do not grant the entire list. [AOSP permission allowlisting](https://source.android.com/docs/core/permissions/perms-allowlist) |

The build prompt's claim of zero SystemUI crash risk is unjustified.

### P0-E — LivePaper graphics and frontlight recovery

**DC1 is a 60–120 Hz, 256-level monochrome LivePaper LCD.** Standard VSYNC, Choreographer, HWUI, Skia and SurfaceFlinger engineering applies.

`LENS_REDLINE_DIFF` currently operates on strings and spans. There is no RenderEngine SkSL implementation.

Before authorizing compositor work:

- Locate the actual grayscale conversion stage in the DC1 graphics pipeline. Determine whether chroma survives application rendering, layer composition, HWC transforms and panel conversion.
- Establish source dataspace, transfer function, premultiplication and applicable accessibility/color transforms.
- Preserve secure/protected layers and HWC composition eligibility.
- Never infer revision authorship from color alone. Require document semantics or explicitly label a visual approximation.

At 1184 × 1584, one additional full-frame RGBA8 read/write pass represents approximately **1.8 GB/s at 120 Hz** before extra intermediate surfaces or overdraw. This is a theoretical bandwidth estimate. Actual GPU cost and thermal impact require traces. HWC-to-client composition fallback can materially change power consumption. [AOSP Hardware Composer](https://source.android.com/docs/core/graphics/hwc)

Frame deadlines are **16.67 ms at 60 Hz and 8.33 ms at 120 Hz**.

Separately, `engine/DisplayFrontlightController.java:212–237,319–345` clears its lease after a restore function that can return early or partially fail. `engine/LightRingEngine.java:325–344` updates window brightness and directly requests amber changes.

Move ownership into a display-service-managed lease with Binder death handling, recovery verification, current-user isolation and preservation of manual edits. Validate physical LED behavior independently of Settings values.

### P0-F — Stylus dispatch and palm rejection

`ink/StylusChecklistOverlay.java:1720–1746,1794–1833` demonstrates actual Wacom event processing, historical samples and pressure handling.

Remaining defects:

- Only `BUTTON_STYLUS_PRIMARY` is recognized, and it means erase.
- No secondary-button handling or system-wide barrel clutch exists.
- `stylusEverSeen` suppresses subsequent finger input indiscriminately.
- `ACTION_CANCEL` saves the interrupted stroke instead of rolling it back.
- No `FLAG_CANCELED` handling or complete multi-pointer ownership model.
- Stroke completion serializes the draft synchronously at `:1308–1335,1465–1476`.

**Ship modal ink first.** Use a bounded, explicitly activated drawing surface and retain ordinary application stylus dispatch everywhere else.

For a later system-wide implementation, characterize both physical buttons through the input stack. Evaluate a privileged input monitor against a narrowly scoped platform routing change. Pilfering cancels competing gesture ownership and introduces race conditions when the foreground app has already consumed `DOWN`. Never make blanket pilfering the default. [Android stylus cancellation guidance](https://developer.android.com/develop/ui/views/touch-and-input/stylus-input/advanced-stylus-features) · [AOSP InputManager](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/hardware/input/InputManager.java)

### P0-G — AI runtime and unsupported adapters

`ai/AiShimSynthesizer.java:125–157` supports an optional backend and deterministic recipe matching. No production backend registration was found.

`ai/SolShimVerifier.java:632–657` performs useful static sink checks. It cannot establish current window identity, valid consent, actual destination availability or successful delivery.

The media bridge at `engine/ShimEngineCoordinator.java:127–135` maps seek requests to rewind/fast-forward keys and tempo requests to a toast. `io/MicroAppletRuntime.java:1152–1201` falls back to a habit counter for unsupported applets.

These are valid prototype mechanisms. Production must reject unsupported requests and expose only capabilities whose adapters are installed and qualified.

---

## 3. Concrete 3-Sprint AOSP Build-Server Execution Sequence

**Recommended v1 scope:** contextual SystemUI actions, a local ink checklist, explicitly shared content into one supported destination, and a separately gated optical Light Ring.

### Sprint 1 — Establish the OS boundary

**Objective:** Boot a production-shaped build with the feature disabled by default.

1. Pin the real `vext_jagar` manifest, platform branch, vendor revisions, target SDK and existing SystemUI architecture.
2. Add source-built `SolosContextualQS` through `Android.bp`, `system_ext_specific: true`, an OS-specific manifest and `PRODUCT_PACKAGES`. Separate the contract into a small shared Java/AIDL module.
3. Introduce a thin SystemUI client under `frameworks/base/packages/SystemUI/`. Preserve existing `QuickQSPanel`, `QSAnimator`, keyguard and stock shade behavior.
4. Implement asynchronous, versioned IPC with authoritative state snapshots, task/user generations and service-death recovery.
5. Establish minimal partition-correct permission grants, signing requirements, AppOps and SELinux policy.
6. Add CI schema validation, semantic round-trip tests, real framework instrumentation and timeout/restart tests.

**Exit criteria**

- Clean `m SystemUI SolosContextualQS` and complete `vext_jagar` product build.
- Enforcing SELinux boot without new unexplained denials or privileged-permission violations.
- Stock QS remains functional with middleware absent, disabled, killed or slow.
- No stale activation or incorrect success across 1,000 automated lifecycle transitions.
- Exact Java/JS schema validation plus passing multi-pillar behavior tests.

### Sprint 2 — Prove three real interactions

**Objective:** Demonstrate trustworthy native execution with synthetic or dedicated test data.

1. **Ink checklist:** editable task transcription, explicit unresolved-row handling, independent draft revisions, encrypted outbox, stable submission IDs and verified retries.
2. **Shared document → Anki:** use explicit text/document input with source identity and citation. Implement one real destination adapter with truthful handoff or confirmed-write receipts.
3. **Light Ring:** bounded optical geometry, display-service lease and verified restoration. Inspect the existing Lights HAL path before introducing any HAL changes.
4. Add per-user encrypted storage, immutable consent records, opt-out propagation and account isolation.
5. Connect task identity through SystemUI. Keep continuous accessibility reading disabled.

**Exit criteria on both `JMBR00380` and `JMBR00405`**

- Zero unrelated or invented content in production interactions.
- Zero retained source payloads after explicit memory opt-out.
- No duplicate destination records during retry and restart testing.
- Verified draft preservation through process death and late completion.
- Zoom controls remain operable with the ring active.
- Brightness mode, brightness and amber state recover after normal dismissal, process death and reboot.

### Sprint 3 — Qualify silicon, compatibility and rollback

**Objective:** Produce an evidence-backed release candidate.

- Capture Perfetto traces covering `FrameTimeline`, SurfaceFlinger, HWUI, input, Binder, scheduling, CPU/GPU frequency and thermal state.
- Compare stock and feature-enabled builds at both refresh rates under Zoom, handwriting, scrolling, shade expansion and sustained mixed workloads.
- Exercise Wacom primary/secondary buttons, hover, finger-first/palm-first sequences, cancellation, rotation, IME transitions and multi-window.
- Run relevant SystemUI `atest` suites, CTS window management, input, accessibility, permission, provider and device-policy coverage. Run applicable VTS graphics, lights and SELinux suites against the pinned product.
- Validate OTA upgrade, rollback, user switching, locked boot, work profiles and feature disablement.
- Replace prompt `:350–438` with an owner-coordinated test harness that preserves logs and restores initial device state on failure.

**Proposed release gates**

| Metric | Exit requirement |
|---|---|
| SystemUI stability | Zero attributable crashes, ANRs or restart loops during qualification |
| 120 Hz / 60 Hz frame pacing | Explicit 8.33 / 16.67 ms deadline analysis, with ≤1 percentage-point additional missed frames versus matched baseline |
| Input | No incorrect gesture ownership and no measurable systematic regression beyond agreed baseline tolerance |
| Display | Zero stranded frontlight leases across the recovery matrix |
| Privacy | Zero protected-window captures, unauthorized writes or opt-out payload persistence |
| Compatibility | No new unexplained CTS/VTS failures |
| Reversibility | Feature-off path restores stock QS without requiring middleware availability |

These are proposed acceptance thresholds. Neither DC1 has been qualified in this review.

### Cut or Defer (Do Not Build in v1)

| Defer | Reason |
|---|---|
| Global RenderEngine/SkSL chroma remapping | Unknown source chroma availability, compositor and thermal cost |
| System-wide barrel clutch and InputDispatcher modification | Gesture ownership and application compatibility |
| Continuous accessibility scraping or automatic screenshot OCR | Privacy, IPC overhead and unreliable semantics |
| Universal generated MicroApplet execution | Lossy interchange, incomplete reducer vocabulary and missing adapters |
| Cross-app voice/lasso autonomous mutations | Default execution bridge still simulates success |
| General-purpose persistent MemoryVault | Encryption, provenance and retention semantics unfinished |
| Spotify A–B looping and tempo manipulation | No verified session-specific seek or playback-speed implementation |
| Universal multi-destination pipes with one-tap global undo | External transactional guarantees unavailable |
| Mandatory six-tile, three-page QS redesign | Unnecessary SystemUI regression surface before product validation |
| Cloud AI processing of arbitrary foreground content | Consent, provider routing and data-minimization boundaries unfinished |

---

## 4. 2 Sharp Technical Decisions for Anjan & Daylight's OS Team

### Decision 1 — Where does privileged execution live?

| | Option A | Option B |
|---|---|---|
| Architecture | Platform-signed, broadly privileged middleware APK with overlay, capture, networking and execution authority | Thin SystemUI client, narrow OS capability broker, separate restricted middleware process |
| Advantage | Faster initial integration | Smaller failure domain, enforceable permissions, replaceable AI runtime |
| Cost | Excessive shared authority, difficult lifecycle and security review | More initial IPC and capability design |

**Recommendation: Option B.**

SystemUI should own presentation, foreground identity and trusted confirmation. The OS broker should own protected capabilities. The middleware should own declarative interpretation, local computation and adapter orchestration.

Keep model inference, network access, document parsing and user-authored applets outside SystemUI. Establish this boundary before the first branch because migrating privileged state and IPC ownership later will be expensive.

### Decision 2 — What is the fundamental source of truth for transformations?

| | Option A | Option B |
|---|---|---|
| Architecture | Infer application semantics dynamically from package identity, accessibility trees and pixels | Require an explicit, versioned source artifact carrying provenance, content, permissions, revision and approved destinations |
| Advantage | Impressive breadth in demonstrations | Reproducible actions, reliable consent, meaningful offline operation and auditable data handling |
| Cost | Fragile inference, incorrect attribution and unpredictable privacy behavior | Less initial app coverage and more adapter work |

**Recommendation: Option B.**

Every lens, AI transformation, handwritten annotation and output pipe should consume the same immutable source artifact. Missing content produces an unavailable state. A changed source invalidates pending approval. Destination execution must consume exactly what the user reviewed.

This decision would eliminate several of the independently reproduced Wave-4 failures at their architectural source.

**Final sign-off: approve the three-sprint engineering program. Reject the current production merge and verbatim build-server handoff.** The product thesis deserves investment. The next milestone is three trustworthy interactions on both physical DC1s.
