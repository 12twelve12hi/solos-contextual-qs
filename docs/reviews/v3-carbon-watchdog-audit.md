# V3 Honesty, Privacy-Toggle & Anti-Bloat Carbon Watchdog Audit (`exp/astra-focused-v3`)

- **Auditor:** `v3-carbon-watchdog` (`gemini-4-carbon-high` — Read-Only Source Guard & Adversarial Verifier)
- **Branch Audited:** `exp/astra-focused-v3` (vs. `v2-universal-io` / `main` @ `6fe02bd` and `v1-contextual-qs` @ `06e80d3`)
- **Mandate:** Verify 100% remediation of the **ChatGPT Astra 6.3 4-Archetype Council** findings (`docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md`), Anjan's **Toggleable Privacy Mode (`Local-First Strict` default ↔ `Cloud AI Consent`)**, Zero Fake Success Receipts / Zero Silent No-Ops, End-to-End Flagship Upgrades, and Daylight DC1 LivePaper 60–120 Hz Monochrome Hygiene.
- **Final Verdict:** **`[v3-watchdog] 100% PASS`** *(after catching & verifying 1 real Android P0 privacy-bypass + placeholder-confidence defect in `ink/OcrPipeline.java` & `ink/StylusChecklistOverlay.java` via `#252 → #253 → #254`)*

---

## 1. Executive Summary & Empirical Test Ledger

All 6 V3 builder slices (`v3-artifact-core`, `v3-pdf-occlusion`, `v3-pwa-flows`, `v3-pwa-permb`, `v3-android-broker`, `v3-aosp-plan`) plus live Retina browser QA (`v3-media-qa`) were audited independently through code inspection, pure-JVM smoke tests, APK signature & timestamp freshness verification, a 58-check adversarial Node runtime harness, and full-repo monochrome/EPD static scanners.

| Verification Suite | Command / Method | Result |
|---|---|---|
| **Android Pure-JVM Suite (`SmokeTest.java`)** | `./android/test/run-tests.sh` (`javac --release 11`, zero external deps) | **PASS — `671 / 671` assertions verified** |
| **Signed Android APK Freshness & Signature** | `apksigner verify --verbose dist/solos-contextual-qs.apk` + `find -newer` | **PASS — `369,382 bytes` (`361 KB`), APK Signature Scheme v3 valid, `0` stale sources** |
| **Adversarial PWA Runtime Harness** | `node` headless DOM/Canvas harness across all 14 PWA scripts | **PASS — `58 / 58` behavioral & adversarial checks** |
| **JS Syntax & Service Worker Asset Integrity** | `find web -name '*.js' -exec node --check {} +` & `web/sw.js` `ASSETS` check | **PASS — `21 / 21` JS files valid, `32 / 32` precached assets present (`solos-astra-v3`)** |
| **Live 2× Retina Browser E2E (`v3-media-qa`)** | Headless Chromium Playwright across all 5 flagship workflows + Sculpt Bar | **PASS — `11 / 11` E2E tests, `0` console/page errors, `max_chroma_delta <= 10`** |
| **3-Way Archetype & `.solshim/2.0` Schema Parity** | Byte-diff `spec/` ↔ `android/assets/` ↔ `web/data/` + Draft 2020-12 Ajv | **PASS — `100%` byte-identical (`11` archetypes incl. `exam_qbank`), `180 / 180` valid** |
| **DC1 LivePaper Hardware & Monochrome Hygiene** | Static scan across `web/` + `android/src/` + `android/res/` | **PASS — `0` EPD refresh hooks, `0` UI RGB color leaks, `0` UI color emojis** |

---

## 2. Live Watchdog Catch & Verified Remediation (`#252 → #253 → #254`)

During initial inspection of Gate 1 (Toggleable Privacy Mode) and Gate 2 (Zero Fake Confidence/Receipts), the Carbon Watchdog caught one genuine cross-platform discrepancy in Android `ink/`:

1. **Defect Caught (`#252`):**
   - While PWA `web/js/ink-checklist-modal.js:1125-1151` properly blocked Gemini Vision OCR under `local_strict` (`0` `fetch` calls) and required per-action Nutrition Consent under `cloud_consent`, Android `OcrPipeline.java` (`GeminiVisionOcrProvider.isAvailable()`) only checked whether a Gemini API key existed in `SharedPreferences`, and `StylusChecklistOverlay.java:851` auto-invoked `OcrPipeline.extractTasksAsync(...)` (`HttpURLConnection` to `generativelanguage.googleapis.com`) on staging — bypassing `PrivacyModeController` in `MODE_LOCAL_STRICT` and skipping per-action user approval in `MODE_CLOUD_CONSENT`.
   - Additionally, `OcrPipeline.java:480-484` still assigned fabricated `confidence = 0.72f` to unresolved freehand placeholder rows (`"Ink task #1 (... — tap to edit)"`), matching Astra Council Synthesis §3.2 Row 8 (`ASTRA_4_ARCHETYPE_COUNCIL.md:171`).
2. **Verified Fix (`#253` by `v3-pdf-occlusion` + `#254` by `v3-android-broker`):**
   - `OcrPipeline.java:239-300, 320-395, 550-565`: Added `evaluateCloudOcrGate(PrivacyModeController, boolean approvedByUser, int taskLineCount)` and `isCloudOcrPermitted(...)`. `MODE_LOCAL_STRICT` hard-blocks Gemini Vision (`allowed = false`, `ExecutionReceipt.Status.NEEDS_USER_ACTION`, `0` HTTP connections even if `approvedByUser == true`). `MODE_CLOUD_CONSENT` requires explicit `approvedByUser == true` logged as a `ConsentRecord`. Default 4-arg `extractTasksAsync` defaults `approvedByUser = false`. Unresolved freehand placeholder tasks without `sampleHint` now emit honest `confidence = 0.0f`.
   - `StylusChecklistOverlay.java:847-965`: Eliminated automatic `extractTasksAsync` on staging; renders a monochrome per-action Nutrition Consent bar (`Send task strokes to Gemini Vision? [Allow Once] [Stay Local]`) when `privacy.isCloudAllowed() && OcrPipeline.hasCloudOcrConfigured(appContext)`, invoking `extractTasksAsync(..., true, cb)` only on explicit `[Allow Once]`.
   - `SmokeTest.java` expanded from `665` → **`671` passing assertions** and `dist/solos-contextual-qs.apk` was cleanly rebuilt and re-verified (`369,382 bytes`).

---

## 3. Gate-by-Gate Forensic Verification

### Gate 1: Toggleable Privacy Mode (`Local-First Strict` Default ↔ `Cloud AI Consent`) — **PASS**

- **Android (`PrivacyModeController.java`, `MainActivity.java:118-143`, `ContextualSlotContract.java`, `ContextualSlotProvider.java:910-935`, `ShimEngineCoordinator.java:175-190`, `OcrPipeline.java:254-300`):**
  - Defaults strictly to `MODE_LOCAL_STRICT` (`"local_strict"`, `isLocalStrict() == true`, `isCloudAllowed() == false`).
  - Top-of-console monochrome **Privacy Stance Toggle** in `MainActivity.java` switches live between `Local-First Strict` and `Cloud AI (Consent)` and syncs over IPC via `METHOD_GET_PRIVACY_MODE`, `METHOD_SET_PRIVACY_MODE`, and reactive `URI_PRIVACY_MODE`.
  - Under `MODE_LOCAL_STRICT`, both `ShimEngineCoordinator` (`anki.synthesize_mnemonic`) and `OcrPipeline.evaluateCloudOcrGate` deny external cloud inference with `ExecutionReceipt.Status.NEEDS_USER_ACTION` even if `approvedByUser == true`.
  - Under `MODE_CLOUD_CONSENT`, cloud actions require explicit per-action user approval (`approvedByUser == true`) and record immutable `ConsentRecord` audit entries (`artifactId`, `destination`, `fieldsShared[]`, `approvedByUser`, `timestampMs`).
- **PWA (`web/js/io/captured-artifact.js:765-965`, `web/index.html:43-46,80-82`, `web/js/permutations/perm-b-context-peek.js:43-70`, `web/js/customize-modal.js`, `web/js/ink-checklist-modal.js:1125-1151`):**
  - `window.SolOSArtifact.getPrivacyMode()` defaults to `'local_strict'` and syncs bidirectionally across the top workbench toggle, subbar toggle, Perm B QS header pill, and Live-Glass Vellum Sculpt Bar via `subscribePrivacy()`.
  - Verified in headless Node harness: `requestCloudConsent()` in `'local_strict'` immediately returns `{ allowed: false, status: 'Needs your action' }`, and `ink-checklist-modal.js` performs **`0` external `fetch()` calls** even when `solos_ink_gemini_api_key` is populated in `localStorage`. Toggling to `'cloud_consent'` renders the monochrome per-action Nutrition Consent card (`Send to Gemini? [Allow Once] [Stay Local]`) and logs `ConsentRecord` decisions.

### Gate 2: Zero Fake Success Receipts & Zero Silent No-Ops — **PASS**

| Astra 6.3 Failure Vector | Verified V3 Behavior | Evidence |
|---|---|---|
| `InputModalityEngine.java` fake `"Applied"` without target bridge (Reopened P0.6) | Default `StepExecutionBridge` (`InputModalityEngine.java:1109-1121`) returns `succeeded = false` and `ExecutionReceipt.Status.NEEDS_USER_ACTION` (`0` fake `"Applied"` steps); Simulated speech auto-injection deleted (`1052-1055`). | `SmokeTest.java:962-988` + code audit |
| `ai-composer.js` silent prose `"applied note"` fallback & `"[R] tag Rachel"` → Rachel Light Ring | Silent prose fallback deleted (`ai-composer.js:2384-2400`): unsupported refinements and impossible synthesis prompts return `{ supported: false, receiptStatus: 'Needs your action' }`. `"[R] tag Rachel ... Friday's agenda"` routes to executable `quick_action` `teaching_rule` (`1699-1766`) across `todoist`, `zoom`, and `email` — never `light_ring`. `Dry-run only`, `Strict local-only`, and `lockedParams` (`opacity: 0.4` preserved on Paper Mat conversion) all verified executable. | `watchdog_pwa_audit.js` Gate 2A–2E (`10/10` PASS) |
| `io-input-engine.js` `"move meetings after 10pm"` zero-match moving Rachel's 8pm session | `io-input-engine.js:765-791` compares event minutes against parsed `cutoffMin` (`22:00`); zero-match mutates **`0` events** (Rachel's 8:00 PM session untouched) and returns `Unavailable · 0 matching events after 10:00 PM`. | `watchdog_pwa_audit.js` Gate 2F PASS |
| `ViewTransformEngine.java` fabricating `[OP] INS:` redlines from plain unchanged prose | `ViewTransformEngine.java:540-592` parses only genuine tracked-change markup (`DEL:`/`INS:`, `[+`/`[-`, `->`/`→`, leading `+/-`) or structured `redlineClauses`; plain unchanged prose emits `0` bullets and `ExecutionReceipt.Status.UNAVAILABLE`. | `SmokeTest.java:929-955` PASS |
| `CrossAppPipeEngine.java` substituting `now + 30 min` on missing Calendar timestamps & commit-time recomputation | `parseExplicitCalendarTimestampMs()` (`CrossAppPipeEngine.java:1616-1648`) requires explicit epoch or ISO-8601 date-time and returns `NEEDS_USER_ACTION` when absent. `ContextualSlotProvider.java:642-680` freezes staged payloads in `stagedPipeLedger` by `stageId`/`artifactId` — zero commit-time recomputation. | `SmokeTest.java:880-905` PASS |
| `saveToMemory: false` leaking into vault entries, history, or `memory_vault` receipts | Both `CrossAppPipeEngine.java:818-820, 914-917, 1101-1105` and `store.js:865-940` + `io-output-engine.js:539-580` produce **`0` Memory Vault writes** and **`0` `memory_vault` receipts** across every pipe when `saveToMemory: false`. `undoLastPipe()` scrubs confidential `extractedEntities`/`payloadJson`, and `MemoryVaultStore.purgeAll()` zero-overwrites & deletes `solos_pipe_todoist_outbox.json`. | `SmokeTest.java:855-879, 906-928` + `watchdog_pwa_audit.js` Gate 2G PASS |

### Gate 3: Working End-to-End Hero Upgrades — **PASS**

1. **PDF Textbook → 15s Wacom Image Occlusion → Anki + `solos://doc-anchor/v1` Jump-Back:**
   - `web/js/io/image-occlusion-modal.js` (`window.SolOSImageOcclusion`) renders the crisp monochrome HiDPI textbook figure (`A·v = λ·v ⇒ det(A − λI) = 0`, Fig 4.8 Phase Portrait), supports tap/drag numbered masks (`[ ? 1 ]`..`[ ? N ]`), 1-tap `Auto-Mask Key Terms (3)`, `Hide One` / `Hide All`, `Peek`, and Wacom barrel/eraser removal.
   - Generates real masked PNG data URLs and injects occlusion cards into `appData.anki.cards` with **`0 ms` artificial wait** (`commitStaged()` `720 ms` delay deleted in `io-output-engine.js`; measured `< 25 ms` end-to-end in Node), backed by frozen `CapturedArtifact` (`artifact/1.0`) and `solos://doc-anchor/v1?app=pdf_textbook&doc=linear-algebra&page=142&section=4.3`.
   - `web/js/app-simulator.js:401-435, 713-731` renders both occluded front PNGs and revealed answer PNGs plus a live **`↗ Back to p.142` / `↗ Source p.142`** button invoking `window.SolOSArtifact.jumpToAnchor(uri, api)`, verified in both Node and Playwright E2E to switch the simulator back to `pdf_textbook` page `142` with the monochrome anchor banner.
   - `io-output-engine.js:402-509` fixes `buildClozeDeletion()` and `deriveClozeHint()`: brachial plexus sentence (`"The brachial plexus gives rise to the musculocutaneous nerve from C5-C7."`) clozes the anatomical term rather than `"gives rise to"` and emits `"brachial plexus · nerve anatomy"` rather than `"eigenvalue"`.
2. **Todoist Ink Checklist Max-Distance Cutoff (`<= 280px`), Stylus Recovery & `EditDelta → teachingRules[]`:**
   - Both `SpatialDiagramMatcher.java:246-298` and `ink-checklist-modal.js:927-968` enforce `DEFAULT_MAX_ATTACH_DISTANCE_PX = 280` so sketches `>280px` / `>900px` away return `-1` (`Unattached · tap to assign`).
   - `StylusChecklistOverlay.java:1771-1776, 1863-1891` rolls back canceled strokes on `ACTION_CANCEL` / `FLAG_CANCELED` without saving and replaces permanent `stylusEverSeen` finger lockout with a `1200 ms` timed palm-rejection window (`shouldRejectFingerTouch()`).
   - `ink-checklist-modal.js:735-921` + `captured-artifact.js` `TeachingRulesStore` detect inline `EditDelta` corrections (e.g. `[R] → @Rachel`, due-date overrides, diagram above/below reassignments), whisper a 1-tap `Rule learned? [Save]` prompt, persist rules across reloads, and auto-expand `[R] Review Friday agenda` → `Review Friday agenda @Rachel` on subsequent conversions.
3. **Permutation B (`Zero-Swipe Calm Switchboard`) Default UX & Docked Live-Glass Sculpt Bar:**
   - `store.js` defaults `activePermId` to `'b'` (with `Astra V3 · Focused` badge, `← Compare V2` link, and `Compare A–E ▾` switcher in `web/index.html`).
   - Slot-6 vanish bug eliminated from both ends: `customize-modal.js:97-108` defaults unassigned Perm B pins to visible **Slot #4 (`targetSlot: 3`)**, and `perm-b-context-peek.js:79-100` (`resolveSwitchboardSlots`) automatically expands to render all 6 slots + a full-width `+ Sculpt on Glass` bar whenever slot index `5` holds an AI/custom override.
   - Tapping `+ Sculpt on Glass` opens directly in docked **Live-Glass Vellum Sculpt Mode** (`data-cm-mode="live-sculpt"`, `peeking: true`, 80%+ live app glass unoccluded, zero clipped knobs after `#249`) with single-row `Ask / Refine → Try Live → ✎ Draw / Knobs → Hold: Compare v1 → Keep · #4 ▾`.
4. **Email Decision Card & MS Word Redline Lens:**
   - `io-view-engine.js:342-449` preserves `<16`-char negations (`"Do not file."`) and short deadlines (`"File by 5 pm."`), detects cancellations (`Rachel canceling tonight's 8pm session`), honors `bulletCount: 2`, and removes all hardcoded Rachel/LivePaper branches.
   - `spec/app-archetypes.json` MS Word `simulatorSeed` and `io-view-engine.js:452-504` support dual field names (`docTitle`/`documentTitle`, `delText`/`deletedText`, `insText`/`insertedText`), render `[OP]`/`[AK]` clauses with zero blank diffs, remove the hardcoded `"Buyer shall have..."` wrapper, and display explicit `READ-ONLY PREVIEW (No OOXML Writeback)` badges.
   - `SolShimCodec.java` preserves secondary `outputPipes[]` across `fromSolShimV2()` / `fromSolShimV2All()` → `toSolShimV2()` re-export (`SmokeTest.java:1022-1044`).
5. **Anki Hesitation Coach Single-Log & `"clamp"` Reducer Op:**
   - Both `MicroAppletRuntime.java` and `io-applet-engine.js` support `"clamp"` in `ALLOWED_REDUCER_OPS` and enforce single-log `CARD_SHOWN → ANSWER_REVEALED → CARD_SHOWN` state transitions (`log_reveal` followed by `next_card` logs exactly once; `SmokeTest.java:990-1021` + `watchdog_pwa_audit.js` Gate 3F).
6. **AOSP Production Architecture Prompt (`docs/AOSP_BUILD_SERVER_PROMPT.md`) & 3-Version Changelog (`docs/ASTRA_V3_CHANGELOG.md`):**
   - `docs/AOSP_BUILD_SERVER_PROMPT.md` (568 lines, preserving `<!-- COPY EVERYTHING BELOW THIS LINE -->`) specifies Option B Thin SystemUI Perm B client + Narrow `SolosCapabilityBroker` (`system_ext`, **zero `net_domain`**) + separate `SolosContextualRuntime` + Per-User `AndroidKeyStore` AES-256-GCM store, Option B Immutable `CapturedArtifact` + `solos://doc-anchor/v1`, Toggleable `MODE_LOCAL_STRICT` ↔ `MODE_CLOUD_CONSENT` + Stage-0 Intune `HardExclusionPolicy` + zero clipboard fallback, Android 12+ untrusted-touch safe 4-edge Light Ring / `PRIVATE_FLAG_TRUSTED_OVERLAY` + `INTERNAL_SYSTEM_WINDOW` + IBinder-atomic display lease, source-built `Android.bp` (`system_ext_specific: true`), **`PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`** (fixing `BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`), split `privapp-permissions` + Android 14+ FGS types, 1:1 V3 `ContextualSlotContract` table, Concrete 3-Sprint `vext_jagar` Plan, Explicit 10-item v1 Cut List, and owner-coordinated dual-DC1 (`JMBR00380` / `JMBR00405`) harness.
   - `docs/ASTRA_V3_CHANGELOG.md` cleanly documents `v1-contextual-qs` vs. `v2-universal-io` vs. `exp/astra-focused-v3` with 1-command compare/merge/rollback instructions.

### Gate 4: Daylight DC1 Hardware & Hygiene — **PASS**

- **0 EPD / E-Ink Workarounds:** Zero `ACTION_REFRESH_SCREEN` broadcasts, waveform flashes, or artificial modal dismissal delays anywhere in `android/` or `web/` (`action_refresh_screen` appears solely inside the `FORBIDDEN_BRIDGE_DENYLIST` in `MicroAppletRuntime.java:112` and `io-applet-engine.js:81`).
- **0 RGB Color Leaks & 0 Color Emojis:** Strict 8-bit Sol:OS neutral monochrome palette (`--os-0` `#FFFFFF` .. `--os-1000` `#000000`) verified across all CSS, SVG, HTML, JS, and Android `SolTheme` views (`max_chroma_delta <= 10` across all captured 2× Retina PNGs `13`–`15` and `demo-astra-v3-focused.gif`).
- **11-Archetype 3-Way Spec Parity:** `spec/app-archetypes.json`, `android/assets/app-archetypes.json`, and `web/data/app-archetypes.json` are byte-for-byte identical (`11` canonical archetypes including `exam_qbank` for `com.uworld.qbank`, `com.amboss.medical.knowledge`, `com.kaplan.qbank`), synced with `$defs.ArchetypeId` in `spec/solshim-v2.schema.json`.

---

## 4. Governance Note on Physical Silicon Qualification

In accordance with the Astra 6.3 Council Synthesis (`docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md` §3.6 & §4), all software, architectural, privacy-toggle, receipt-honesty, and live simulator gates on `exp/astra-focused-v3` **PASS 100%**, authorizing execution of the **3-Sprint `vext_jagar` AOSP Integration Plan** while keeping production SystemUI merge gated on physical dual-DC1 (`JMBR00380` and `JMBR00405`) Perfetto 60/120 Hz, untrusted-touch, frontlight-lease, and CTS/VTS qualification.
