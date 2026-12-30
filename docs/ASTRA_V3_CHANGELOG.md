# Sol:OS Contextual Quick Settings — V1 vs. V2 vs. Astra V3 Changelog & Decision Matrix

> **Purpose:** Give Anjan & Daylight engineering one crisp, side-by-side comparison of our **three preserved, named versions** so you can evaluate them independently, compare them live, merge selectively, or roll back in one git command.
>
> **Preserved Git Refs:**
> - **`v1-contextual-qs`** (git tag `v1-contextual-qs` @ `06e80d3`) — Original Split 6+6 Carousel + Zoom Light Ring + Todoist Ink
> - **`v2-universal-io`** (git tag `v2-universal-io` / branch `main` @ `6fe02bd`) — Broad 4-Pillar Universal App I/O, 5 UX Permutations A–E, 172 catalog tiles
> - **`exp/astra-focused-v3`** (active experiment branch) — **Astra 6.3 4-Archetype Council Edition** (Depth over Breadth + Toggleable Privacy Mode + Zero Fake Receipts)

---

## 1. Side-by-Side 3-Version Executive Matrix

| Dimension | `v1-contextual-qs` (Tag `06e80d3`) | `v2-universal-io` (`main` @ `6fe02bd`) | `exp/astra-focused-v3` (Astra Council Edition) |
|---|---|---|---|
| **Core Product Thesis** | Hardware-grounded contextual QS anchored on two hero shims (Zoom Light Ring + Todoist Wacom Ink). | Universal 3rd-Party App I/O across 4 Pillars (Input · View · MicroApplet · Output Pipe), 10 App Archetypes, 9 Middleware Services, 172 schema-valid tiles. | **Depth over breadth:** 5 deeply verified flagship workflows + 1 genuinely personal learning loop (`EditDelta → teachingRules[]`) backed by one immutable `CapturedArtifact` contract and truthful receipts. |
| **Default Quick Settings UX** | Split 6+6 QS: 3-page swipeable Left carousel (Pinned · App · AI) + stationary Right-6 System Grid. | 5 competing UX Permutations (A–E) side-by-side, heavy multi-tab AI Studio customizer (`customize-modal.js`), Perm B sliced `.slice(0,5)` hiding slot 6. | **Committed to Perm B (`Zero-Swipe Switchboard`) + Live-Glass Sculpting:** 2–4 calm active tools (up to 5) + permanent `+ Sculpt on Glass` (zero slot-6 vanish bug), Live-Peek 120 Hz scrubbing, docked unoccluded Sculpt Bar (`Ask → Try → Adjust → Hold: Compare v1 → Keep`). Perm A/C/D/E demoted to quiet `Compare A–E ▾`. |
| **Source of Truth & Provenance** | App package + hardcoded shortcut profile. | Dynamic inference from package hints + synthetic stubs (`captureFromSynthetic`, `"Active Session"`, `"Rachel"`), commit-time recomputation in `ContextualSlotProvider`, citation strings only. | **Immutable `CapturedArtifact` (`artifact/1.0`) + working `solos://doc-anchor/v1` resolver:** Frozen provenance, `contentHash`, `docAnchorUri` live jump-back to exact PDF/Kindle/Word source, and exact reviewed-stage execution (zero commit-time recomputation). |
| **Privacy & Cloud AI Model** | Local Android prefs + manual Todoist/Gemini key entry. | Plaintext `MemoryVaultStore`, seeded `mem_person_rachel`, `saveToMemory: false` leaked into `PipeExecutionRecord` & produced 3/3 PWA memory receipts, automatic clipboard fallback. | **Toggleable Privacy Mode (`Local-First Strict` default ↔ `Cloud AI Consent`):** 1-tap toggle in BOTH PWA (Perm B header + workbench) & Android (`MainActivity` + `METHOD_SET_PRIVACY_MODE`). Local-First blocks all cloud calls; Cloud AI requires per-action Nutrition Consent. `saveToMemory: false` = `0` vault writes/receipts; `purgeAll()` scrubs retry outboxes too; zero clipboard escape hatch. |
| **Execution Honesty & Receipts** | Simple boolean / toast feedback. | `InputModalityEngine.java` returned fake `"Applied"`, `ai-composer.js` fell through to 75 prose-only `"applied note"` no-ops (and turned `"[R] tag Rachel"` into a Rachel Light Ring!), `io-input-engine.js` moved Rachel's 8pm event on a zero-match `"after 10pm"` query, Calendar intent substituted `now + 30 min`. | **Strict 5-State Truthful `ExecutionReceipt` (`Previewed · Applied · Queued · Needs your action · Unavailable`):** Zero fake `"Applied"` receipts, zero silent prose fallbacks (unsupported refinements return `{ supported: false, receiptStatus: 'Needs your action' }`), zero-match voice returns `Unavailable`, explicit timestamps required for Calendar, `lockedParams` enforced across conversions. |
| **PDF Textbook → Anki Study Loop** | Basic Kindle → Anki text pipe. | Cloze text pipe with hardcoded `720 ms` dead wait, broken `buildClozeDeletion()` (`{{c1::gives rise to}}` + `eigenvalue theorem` hint), no Image Occlusion editor, no working anchor jump-back, UWorld fell back to `web_longform_browser`. | **15-Second Wacom Image Occlusion Editor (`SolOSImageOcclusion`):** HiDPI canvas masking (`[? 1]`..`[? N]`, Auto-Mask, barrel erase), instant `<16 ms` generation (zero `720 ms` wait) of masked PNG cards into live Anki with clickable **`↗ Source p.142`** (`solos://doc-anchor/v1`) jump-back, fixed domain-term cloze, **`exam_qbank` archetype #11** (`UWorld`, `AMBOSS`, `Kaplan`), and single-logged `anki_hesitation_coach` (`CARD_SHOWN → ANSWER_REVEALED → GRADED` + `clamp`). |
| **Todoist Ink & Personal Plasticity** | Wacom EMR checklist + diagram proximity tethering (no max-distance cutoff). | Same ink modal + broad AI prompt catalog, no correction-to-rule loop; sketches `>900 px` away still attached; `ACTION_CANCEL` saved interrupted strokes; `stylusEverSeen` permanently blocked fingers. | **`EditDelta → teachingRules[]` Compounding Loop:** Re-assigning a sketch or editing `[R] → @Rachel` whispers a 1-tap `Rule learned? [Save]` prompt persisted in `TeachingRulesStore` and auto-applied on future checklists. Added `<= 280 px` max-distance cutoff, `ACTION_CANCEL` stroke rollback, and `1200 ms` timed palm-rejection recovery. |
| **MS Word Redline & Legal Email** | Not modeled. | `ViewTransformEngine.java` invented `[OP] INS:` from unchanged prose; `spec/app-archetypes.json` MSA seed mismatched `extractRedlineDiff()` (`docTitle`/`delText`/`insText` → blank clauses); `app-simulator.js` wrapped every clause in `"Buyer shall have..."`; `extractEmailDecision()` stripped `<16`-char negations (`"Do not file."`) & hardcoded Rachel's 8pm Zoom. | **Source-Grounded Legal Review:** Zero invented `[OP]` redlines on plain prose; MS Word `simulatorSeed` aligned (`docTitle`+`documentTitle`, `delText`+`deletedText`, `insText`+`insertedText` → exact `§4.1 [OP]`, `§4.2 [OP]`, `§6.3 [AK]`); removed hardcoded clause wrapper; honest read-only vs. OOXML badge; `extractEmailDecision()` preserves short negations (`"Do not file."`) and removes hardcoded Rachel/Zoom branches. |
| **AOSP Integration Architecture (`vext_jagar`)** | Standalone sideload APK + early SystemUI split-QS notes. | Wave-2 prompt proposed monolithic platform-signed prebuilt APK (`android_app_import`), wrong `BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`, mixed `privapp-permissions`, fullscreen `TYPE_APPLICATION_OVERLAY` Light Ring, synchronous `runOnMainSync()`. | **Astra Principal-OS-Engineer V3 Standard (`docs/AOSP_BUILD_SERVER_PROMPT.md`):** Option B Thin SystemUI + Narrow OS Capability Broker (zero `net_domain`) + Separate Restricted Middleware + `AndroidKeyStore` AES-256-GCM store; source-built `Android.bp` (`system_ext_specific: true`); `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`; split `privapp-permissions` + FGS types; async `completed`/`queued_async`/`timed_out` IPC; bounded 4-edge / trusted Light Ring + IBinder-atomic display lease; Concrete 3-Sprint `vext_jagar` Plan + Explicit v1 Cut List. |
| **Hardware & Display Fidelity** | DC1 LivePaper 60–120 Hz, 8-bit grayscale, zero EPD workarounds. | Same LivePaper compliance across 5 perms + Android middleware. | Same strict LivePaper 60–120 Hz, 8-bit `--os-0`..`--os-1000` monochrome compliance, zero EPD workarounds, plus explicit `16.67 / 8.33 ms` Perfetto & `~1.8 GB/s` compositor bandwidth gates. |

---

## 2. Detailed Astra 6.3 Council Findings Remediated in `exp/astra-focused-v3`

### From Archetype #1 — Corporate / Litigation Attorney (`docs/reviews/astra-archetype-1-lawyer.md`)
- **MS Word `simulatorSeed` schema mismatch:** Aligned `spec/app-archetypes.json` (`docTitle` + `documentTitle`, `number`/`heading`/`section`, `delText` + `deletedText`, `insText` + `insertedText`, `author` + `authorInitials`, `risk`) and updated `extractRedlineDiff()` so zero blank clauses or wrong document titles occur.
- **No fabricated `[OP] INS:` redlines:** `ViewTransformEngine.java` no longer converts ordinary unchanged prose into opposing-counsel insertions; returns honest unavailable/empty state when structured revision metadata is absent.
- **Short legal negations preserved:** `extractEmailDecision()` no longer drops `<16`-character sentences (`"Do not file."`, `"Deal is off."`, `"Hold funds."`) and no longer injects hardcoded Rachel / 8pm Zoom recommendations.
- **True `saveToMemory: false` & Outbox Purge:** Both Java and JS guarantee zero vault writes and zero `memory_vault` receipts on opt-out, scrub confidential `extractedEntities` on undo, and include `solos_pipe_todoist_outbox.json` in `purgeAll()`.
- **Enterprise/Intune Privacy Architecture:** Documented Stage-0 `HardExclusionPolicy`, zero automatic clipboard escape hatch, and default `MODE_LOCAL_STRICT` privacy mode in `AOSP_BUILD_SERVER_PROMPT.md` + `PrivacyModeController`.

### From Archetype #2 — Med / STEM Grad Student (`docs/reviews/astra-archetype-2-student.md`)
- **15-Second Wacom Image Occlusion Editor:** Built `web/js/io/image-occlusion-modal.js` (`window.SolOSImageOcclusion`) generating real masked PNG Anki cards with instant `<16 ms` commit (eliminated the hardcoded `720 ms` delay).
- **Working `solos://doc-anchor/v1` Jump-Back:** Implemented `DocAnchorResolver.java` and `window.SolOSArtifact.jumpToAnchor()`, wired to live clickable `↗ Source p.142` buttons inside Anki.
- **Canonical Archetype #11 (`exam_qbank`):** Added `exam_qbank` to `spec/app-archetypes.json` and `$defs.ArchetypeId` in `spec/solshim-v2.schema.json` covering `com.uworld.qbank`, `com.amboss.medical.knowledge`, `com.kaplan.qbank` (Timed Block vs. Post-Block Error Diagnosis) so exam apps no longer fall back to `web_longform_browser`.
- **Cloze & Hesitation Coach Fixes:** Fixed `buildClozeDeletion()` domain-term selection (no more `{{c1::gives rise to}}` / hardcoded `eigenvalue theorem`), fixed `anki_hesitation_coach` double-logging across `CARD_SHOWN → ANSWER_REVEALED → GRADED`, added `"clamp"` op parity in `MicroAppletRuntime.java`, and wired `anki.next_card` / `anki.synthesize_mnemonic` bridge handlers.
- **Spatial Diagram Distance Cutoff:** Enforced `<= 280 px` max-distance threshold in both Android (`SpatialDiagramMatcher.java`) and JS (`ink-checklist-modal.js`) so distant sketches stay cleanly unattached.

### From Archetype #3 — High-Agency Founder (`docs/reviews/astra-archetype-3-founder.md`)
- **Permutation B Default + Slot-6 Fix:** Made Permutation B (`Zero-Swipe Switchboard`) the default V3 UX, fixed `.slice(0, 5)` vs. `targetSlot: 5` so created tools never vanish, and streamlined creation into a docked Live-Glass Sculpt Bar with `Hold: Compare v1`.
- **Eliminated Silent No-Op Refinements & Fake Synthesis:** Removed the silent prose-only `"applied note"` fallback in `ai-composer.js`, implemented real executable handlers (`Dry-run only`, `Strict local-only`, `[R] → @Rachel` Todoist teaching rule), fixed `lockedParams` preservation across mask conversions, and prevented novel prompts from generating bogus Light Rings.
- **Zero-Match Voice Query Fix:** `"move meetings after 10pm"` with zero matching events now returns truthful `Unavailable` instead of mutating Rachel's 8pm session.
- **Todoist `EditDelta → teachingRules[]` Loop:** Built live 1-tap rule learning inside Ink Checklist Visual Staging persisted in `TeachingRulesStore` and applied automatically on subsequent checklists.
- **Spotify `positionSec` Parity:** Fixed `ShimEngineCoordinator.java` to read `positionSec` alongside `deltaSec`.

### From Archetype #4 — Hardened Principal AOSP Systems Engineer (`docs/reviews/astra-archetype-4-os-systems.md`)
- **Option B Execution Boundary & Option B Immutable Artifact:** Rewrote `docs/AOSP_BUILD_SERVER_PROMPT.md` around Thin SystemUI + Narrow OS Capability Broker (zero `net_domain`) + Restricted Middleware + Per-User `AndroidKeyStore` AES-256-GCM store + Immutable `CapturedArtifact`.
- **Truthful Execution Receipts & Async IPC:** Added `ExecutionReceipt.java`, `METHOD_SET_PRIVACY_MODE`, `METHOD_GET_PRIVACY_MODE`, `METHOD_RESOLVE_DOC_ANCHOR`, `EXTRA_STAGED_ARTIFACT_JSON` / `EXTRA_STAGE_ID` (eliminating commit-time recomputation), and explicit `RESULT_OP_STATUS` (`completed` | `queued_async` | `timed_out`).
- **Multi-Pillar Codec Round-Trip:** Fixed `SolShimCodec.java` so worked multi-pillar recipes (e.g., Word Redline Lens + Obligations Pipe) preserve all pillars across decode → re-export.
- **Android 12+ Touch Obscuration & Stylus Hardening:** Specified 4-edge bounded optical bars / `PRIVATE_FLAG_TRUSTED_OVERLAY` + `INTERNAL_SYSTEM_WINDOW` + IBinder-atomic display lease; fixed `StylusChecklistOverlay.java` `ACTION_CANCEL` rollback & `1200 ms` palm-rejection window; replaced `BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` with `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` and source-built `Android.bp`.

---

## 3. Quick Commands to Compare, Merge, or Roll Back

```bash
# Inspect all three preserved versions side by side
git tag -l && git branch -a
# Tags:   v1-contextual-qs (06e80d3), v2-universal-io (6fe02bd)
# Branch: exp/astra-focused-v3

# Compare V2 (main) against Astra V3 (exp/astra-focused-v3)
git diff v2-universal-io..exp/astra-focused-v3 --stat

# Promote Astra V3 to main when ready
git checkout main && git merge --no-ff exp/astra-focused-v3

# Or roll back cleanly to V2 or V1 at any time
git checkout v2-universal-io   # Broad V2 Universal I/O
git checkout v1-contextual-qs  # Original V1 Split 6+6 Contextual QS
```
