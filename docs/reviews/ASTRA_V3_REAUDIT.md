> **Auditor:** ChatGPT Astra 6.3 (`gpt-6.3-astra`, `model_reasoning_effort=high`, Codex CLI `--sandbox read-only`)
> **Audit Scope:** Independent V3 Re-Audit Scorecard (`exp/astra-focused-v3` vs. `ASTRA_4_ARCHETYPE_COUNCIL.md` + Toggleable Privacy Mode)
> **Baseline & Date:** `solos-contextual-qs` (`exp/astra-focused-v3` working tree atop `6fe02bd`, Daylight DC1 / `vext_jagar`) — 2026-12-30

# Sol:OS Contextual QS — Independent V3 Re-Audit Scorecard

**For Anjan · Daylight Computer · December 29, 2026**  
**Target:** DC1 / `vext_jagar` · 8-bit reflective LivePaper LCD · 60–120 Hz  
**Decision:** Adopt V3 as the development direction. Retain V2 as the research reference. **Block production integration.**

V3 is a meaningful improvement. The team listened to the council, particularly on interaction design, execution honesty and architectural separation.

**I reject the Carbon watchdog's `100% PASS` conclusion.** Several consequential failures remain reproducible without touching physical hardware.

The most important discovery is that V3 now has much better representations of trust, consent and provenance than it has guarantees enforcing them.

## 1. Updated grades

| Dimension | V2 | V3 | Assessment |
|---|---:|---:|---|
| Architecture / Schema | B− | **B** | Artifact, receipt and privacy abstractions are substantial improvements. Semantic interchange and authorization remain incomplete. |
| Android Implementation | C | **C+** | Real repairs to OCR gating, ink cancellation, scheduling and execution feedback. Critical delivery, storage and lifecycle defects remain. |
| PWA Prototype | B | **B+** | Stronger, more coherent product demonstration. Image Occlusion and live sculpting deserve continued investment. |
| AOSP Handoff Readiness | C− | **B−** | Considerably better engineering specification. Contains a reproducible compilation defect and contradictory qualification instructions. |
| **Overall Prototype** | **B−** | **B** | **Worth adopting as the focused development baseline after immediate corrective work.** |
| **Physical-silicon production gate** | BLOCKED | **BLOCKED** | No qualifying dual-DC1 evidence established. |

V2 grades follow `docs/reviews/astra-archetype-4-os-systems.md:11–19`. The separate handoff grade is my retrospective assessment.

### Independent verification

| Check | Result |
|---|---|
| Java 11 compilation against Android 33, using existing generated resources | **PASS — 211 classes**, compiled in memory |
| Java + test sources and independent synthetic probes | **PASS compilation — 220 classes** |
| Eleven-archetype specification parity across Android, web and spec | **PASS — byte-identical** |
| Original founder refinement experiment | **Improved — 98 → 82 unchanged shims out of 137** |
| Worked Word recipe semantic interchange | **FAIL — pipe survives, behavior changes** |
| PWA Memory-off through Kindle, Word and PDF dispatch | **FAIL — 3/3 artifacts persisted** |
| PWA consent revocation during pending OCR | **FAIL — mocked network dispatch reached under Strict** |
| Proposed standalone AOSP contract compilation | **FAIL — missing dependency** |
| Full 671-assertion suite, APK rebuild, browser E2E | Previously reported, not independently rerun |
| AOSP image, physical DC1s, live destination writes | **BLOCKED — unqualified** |

**Repository warning.** `exp/astra-focused-v3`, `main` and `v2-universal-io` currently resolve to `6fe02bd`. I audited the actual working tree, including 43 modified tracked files and untracked V3 sources. The branch alone does not preserve this implementation.

The workspace is read-only. I ran in-memory Java and Node probes with synthetic data, leaving the checkout and devices untouched.

Java references below are relative to `android/src/com/daylight/solos/contextual/`. JavaScript references are relative to `web/js/`.

## 2. Council recommendations closure ledger

### Rule 1 — Kill second-order demo-breadth drift

**PARTIAL · Better focus, still shallow behavioral coverage.**

I repeated the founder's seven-app experiment using the real inspiration chips, refinement chips, catalog and composer.

| Behavioral measure | V2 | V3 |
|---|---:|---:|
| Offered refinements exercised | 137 | 137 |
| Executable shim changed | 39 | **55** |
| Executable shim unchanged | 98 | **82** |
| Silent prose-only fallback | 75 | **0** |
| Explicitly unsupported | — | **59** |
| Unchanged shim reported Applied | — | **23** |

- **Closed:** The prose-only fallback is gone. Unsupported synthesis and refinements have explicit failure paths (`ai-composer.js:1812–1830,2384–2400`).
- **Partial:** Executable changes increased from 28% to 40%. Some unchanged settings were already satisfied, but 23 unchanged results still received `Applied`.
- **Closed:** Java classified `com.uworld.qbank` as `exam_qbank` in my probe. The three shared archetype files agree.
- **Open:** Word Redline Triage still resolves to `custom_habit_counter`. I reproduced the Java synthesis fallback (`MicroAppletRuntime.java:1166–1215`, `ShimEngineCoordinator.java:639–660`).
- **Open:** The eleventh archetype expands catalog coverage before the original flagship workflows are complete.

**Decision:** Freeze additional archetypes. Measure completed user intentions and meaningful refinements.

### Rule 2 — Kill false success, invented content and silent fallback text

**PARTIAL · Several genuine repairs, several consequential failures.**

| Original council defect | V3 verdict |
|---|---|
| Ordinary Android prose becomes an insertion | **Partial.** Plain prose returns `UNAVAILABLE`, but `- Maintain coverage.` became `§1 [ED] DEL:Maintain coverage.` in my JVM probe. |
| Short legal deadlines and negations disappear | **Closed for tested PWA cases.** `File by 5 pm.` and `Do not file.` survived extraction. |
| Rachel cancellation becomes confirmation | **Closed for tested Decision Card.** Correct cancellation detected in Node. |
| Incorrect anatomy cloze and eigenvalue hint | **Partial.** PWA improved. Android still clozes `gives rise to` in the original anatomy sentence. |
| Zero matching meetings moves the last event | **Closed for reproduced case.** Zero mutations, `Unavailable` receipt. |
| Calendar substitutes now + 30 minutes | **Substantially closed.** Missing timestamp rejected and explicit ISO instant preserved in JVM probes. Missing zone can still default to the device zone. |
| Voice execution falsely reports Applied | **Partial.** Android's default bridge now refuses execution. PWA still substitutes example dictation on recognition failure. |
| Placeholder handwriting receives 0.72 confidence | **Partial.** Confidence is now zero, but unresolved placeholder titles remain submit-ready. |

Evidence includes `ViewTransformEngine.java:540–591`, `CrossAppPipeEngine.java:1616–1648,1896–1929`, `OcrPipeline.java:583–603`, `io-view-engine.js:342–448` and `io-input-engine.js:765–791,1754–1776`.

**Additional false confirmations remain:**

- `ShimEngineCoordinator.java:166–183` announces Anki advancement even when broadcast dispatch throws. Local mnemonic queuing consists of a toast.
- `StylusChecklistOverlay.java:1303–1330` accepts nonblank placeholders and sets **Sent ✓** even when delivery remains pending.
- `CrossAppPipeEngine.java:1753–1789` catches Markdown write failure and subsequently returns a successful export receipt.
- `io-output-engine.js:1151–1173` returns Applied even without an application-update adapter. I reproduced this in Node.
- `VoiceCommandRouter.java:992–1008` still supplies Rachel and a confirmation body when composing certain replies.

The five-state receipt model is useful. It still needs explicit distinctions between handoff, confirmed delivery, failure and unknown outcome.

### Rule 3 — Commit to B and live-glass sculpting

**SUBSTANTIALLY CLOSED IN PWA · OPEN ON ANDROID.**

- **Closed:** `store.js:561` defaults to B. The docked customization experience supports direct refinement, comparison and keeping a tool.
- **Closed:** `perm-b-context-peek.js:79–100` exposes a sixth customized slot. `customize-modal.js:97–108` defaults new B creations to visible slot four.
- **Residual:** B's picker still presents only five targets and converts explicitly supplied index five to index three (`customize-modal.js:97–113`).
- **Closed:** My locked-opacity test preserved `0.4` during Paper Mat refinement. The two-bullet Decision Card also honored its limit.
- **Open:** Draw-on-Glass stores normalized geometry and descriptive region labels. Zoom subject tracking and stale-placement invalidation remain unproven.
- **Open:** Native `ShadePanelView.java:497–542,901–934` still implements the three-page swipeable pager.

**Product judgment:** B is the correct production direction. Keep E for interaction research and remove competing navigation architectures from the release scope.

### Rule 4 — Establish immutable `CapturedArtifact` as the source of truth

**PARTIAL · Highest-priority architectural blocker.**

The new artifact classes are genuine engineering progress. They establish identity, content, provenance, allowed destinations and integrity verification.

Four independent problems prevent acceptance.

1. **Cross-platform incompatibility.** `CapturedArtifact.java:146–172` emits `sha256:` digests. `captured-artifact.js:142–164` emits `fnv64:` digests under the same schema version.
2. **Authority mismatch.** Java documents empty `allowedSinks` as default-deny. `CrossAppPipeEngine.java:920` skips that check when empty. My test staged and executed an Anki destination with an empty authorization list.
3. **Reviewed-stage integrity.** `ContextualSlotProvider.java:643–679` stores two ledger aliases, removes only the matched alias and stages anew on misses. Execution receives a literal `true` confirmation.
4. **Source substitution.** In my JVM probe, an artifact containing `Original quote` produced a card from unrelated override text. The artifact remained valid throughout.

`ShimEngineCoordinator.java:457–469,585–590` also continues to construct shortcut-derived context and synthetic snapshots.

**The Word round-trip repair is structural only.** I decoded and re-exported the actual recipe in `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md:1647–1834` through both Java codec paths.

| Property | Original | V3 re-export |
|---|---|---|
| Output pipe | Present | Present |
| Source | Document region crop | Semantic screen reader |
| Extraction | On-device LLM | Hybrid with consent |
| Entity schema | Contract obligation batch | Todoist task batch |
| Calendar mapping | Clause, obligation and due date | Generic `{{content}}` |

`SolShimCodec.java:501–559` reconstructs these semantics. `SmokeTest.java:1053–1074` checks array presence and length, missing the behavioral regression.

**Required fix:** One interoperable artifact contract, immutable reviewed payload, single-use stage identity, explicit expiry, source revision, user/profile binding and destination-specific idempotency.

### Rule 5 — Thin SystemUI and a narrow capability broker

**STRONG DESIGN IMPROVEMENT · IMPLEMENTATION OPEN.**

- The handoff correctly separates SystemUI, the capability broker, restricted runtime and encrypted artifact storage.
- `AndroidManifest.xml:77–80` still exports the provider without a manifest permission. Method-level authorization exists, including shell/root allowances.
- `ContextualSlotProvider.java:96–106` still initializes the registry and runtime synchronously.
- Timeout reporting improved. `ShimEngineCoordinator.java:1058–1089` still leaves the posted operation running after timeout.
- `ContextualShadeService.java:124–158` retains the sticky restart path into the standalone catch strip.
- Protected-window state, active user and enterprise policy still lack the proposed authoritative broker enforcement.

**Handoff defect:** Compiling precisely the four contract sources listed in `AOSP_BUILD_SERVER_PROMPT.md:285–295` produced three missing-symbol errors. `CapturedArtifact` depends on the omitted `PrivacyModeController`.

The qualification harness also depends on shell calls that §6.1 proposes removing. Its cleanup forces enabled/local state, omits brightness-mode restoration and clears existing logs (`:506–528`).

Repair the source split and qualification harness before giving the build server execution authority.

### Rule 6 — Qualify physical DC1 silicon

**BLOCKED · Some source repairs completed.**

- **Closed in source:** Cancelled stroke rollback, timed 1,200 ms finger recovery and distance-limited diagram matching.
- `SpatialDiagramMatcher.java:246–302` implements a 280 px baseline with scaling. Physical density and handwriting-distance calibration remain necessary.
- `StylusChecklistOverlay.java:879–884` can still replace newer edits when an OCR callback completes.
- `LightRingEngine.java:295–322` retains the fullscreen non-touchable overlay.
- `DisplayFrontlightController.java:212–237,319–345` still clears lease state after a potentially incomplete restoration.

DC1's reflective LivePaper LCD needs measured frame pacing, grayscale fidelity, Wacom ownership, thermal behavior and physical illumination recovery.

Neither a simulator nor a passing JVM suite establishes those properties.

## 3. Archetype-specific verdicts

| Archetype | What improved | What still blocks confidence |
|---|---|---|
| **Attorney** | Word field aliases, read-only preview, short negations and deadline recognition | Fabricated bullet deletions, heuristic author attribution, 420-character truncation, synthetic obligations, matter isolation and Intune enforcement |
| **Student** | Real canvas mask generation, improved web cloze, QBank classification, single-log hesitation tracking | Native document crop, AnkiDroid media creation, verified backlinks, accurate source-grounded concept maps and timed six-card workflow |
| **Founder** | B, docked sculpting, locks, honest unsupported responses and optional learned corrections | Generated teaching rules can do nothing, incomplete geometry tracking, simulated delivery and Spotify transport approximations |
| **OS engineer** | Explicit receipts, artifact classes, stronger integration plan, timeout visibility | Reviewed-payload enforcement, durable delivery, cancellation, broker isolation, encrypted storage and physical qualification |

Three especially important findings deserve emphasis.

- **Student:** `image-occlusion-modal.js:735–819` generates useful masked PNGs and updates `appData.anki.cards`. Android still uses text-sharing intents. The under-15-second real AnkiDroid workflow remains unproven.
- **Backlinks:** I supplied the wrong PDF with five pages. `captured-artifact.js:600–605,658–664` landed on page five and returned **Applied · p.142**. Android currently validates and previews the anchor.
- **Founder:** The exact `[R] → Rachel → Friday` request now generates `prefix_tag`. After storing and applying it, my test returned unchanged text, empty tags and no due date. The separate learned `tag_expand` path worked. Compare `ai-composer.js:1683–1688` with `captured-artifact.js:1338–1380`.

The attorney's Casey/Rachel contamination also remains reproducible. A synthetic Casey TRO email selected `mem_person_rachel` through `io-output-engine.js:158,815`.

## 4. Toggleable Privacy Mode

**Grade: B+ interaction design · C− enforcement · Production gate BLOCKED.**

Anjan's requested toggle is the right product decision. The implementation needs a clearer boundary between cloud inference, explicit external delivery and local retention.

| Guarantee | Android | PWA |
|---|---|---|
| Local-First Strict default | **Pass** | **Pass** |
| Normal Gemini OCR blocked under Strict | **Pass in tested gate** | **Pass in mocked test** |
| Per-action OCR approval | **Implemented** | **Implemented, revocation defect** |
| All external processing governed | **Fail** | **Incomplete** |
| Memory-off prevents payload retention | **Fail** | **Fail** |
| Enterprise-enforced mode lock | Planned | Absent |
| User-inspectable consent history | Partial | Partial |

### Android enforcement

- `PrivacyModeController.java:241–299` centralizes mode selection and consent decisions. My OCR gate results were **false / false / true** for Strict-approved, Cloud-unapproved and Cloud-approved respectively.
- `StylusChecklistOverlay.java:855–978` now offers genuine **Allow Once / Stay Local** interaction. `OcrPipeline.java:411–446` independently checks permission before cloud recognition.
- The controller records consent using SharedPreferences. Approval can be logged twice across the asynchronous and provider checks, with a generic OCR identifier.
- `MainActivity.java:117–142` exposes the switch clearly. `ContextualSlotProvider.java:911–937` exposes status, mutation and reactive notification.
- `CrossAppPipeEngine.java:955–958,1575–1586` records privacy mode but does not enforce it against remote Todoist delivery.
- `InputModalityEngine.java:1010–1047` requests preferred offline speech recognition without establishing guaranteed local processing.
- Automatic clipboard fallback survives for Anki and Todoist (`CrossAppPipeEngine.java:1557–1559,1607–1609`).
- Failed Todoist delivery still writes plaintext payloads without an opt-out check (`:1829–1855`).
- `MemoryVaultStore.purgeAll()` removes the pipe outbox. A separate `ink_captures/pending_outbox.json` remains under `TodoistApiClient`.

### PWA enforcement

- The workbench, B header, customization and ink surfaces share mode subscriptions. This is excellent discoverability.
- **Critical reproduced defect:** I opened an OCR approval in Cloud mode, switched to Strict and completed the pending approval. The mocked fetch recorded `local_strict`, and the consent log recorded approval under Strict.
- `captured-artifact.js:983–1034` accepts the pending decision without rechecking mode. `ink-checklist-modal.js:1140–1173` proceeds without a final authorization check.
- The consent dialog also treats a document-level Enter press as approval. Explicit confirmation should require focus on the intended action.
- `customize-modal.js:2260–2281` permits preapproval of an unspecified next prompt and records the raw pending prompt as the consent action label, including denials.
- The composer still performs local recipe matching. Its Cloud approval presentation should disclose that simulated synthesis does not establish actual Gemini execution.
- Browser speech recognition runs independently of the privacy toggle (`io-input-engine.js:1739–1770`).

### Memory-off is still materially broken

I repeated the original three-app opt-out experiment through store dispatch, substituting the modal handoff in Node.

| App | Memory receipt | Persisted artifact |
|---|---|---|
| Kindle | None | **Yes** |
| PDF | None | **Yes** |
| Word | None | **Yes** |

`io-output-engine.js:918–929` marks opt-out in metadata. `captured-artifact.js:1153–1162` unconditionally persists the artifact.

All three executions also entered in-memory history. A subsequent ordinary Memory-enabled execution serialized those earlier history records into the vault.

**This directly contradicts the stronger retention guarantee claimed in the changelog and watchdog report.**

My recommended privacy contract is simple:

- **Local-First Strict** — verifiably local inference, no implicit external processing.
- **Cloud AI Consent** — one explicitly approved payload, destination and purpose, revocable until transmission.
- **External delivery** — separate, explicit approval for Todoist, Anki, Calendar or another destination.
- **Remember this** — independent retention permission covering artifacts, history, retries, learned rules and diagnostics.

Expose a small, content-free **Privacy Activity** screen showing approved, declined, transmitted, retained and deleted operations.

## 5. Recommendation to Anjan

**Choose V3 as the primary engineering direction. Preserve V2 as a frozen research and comparison reference.**

Maintaining both as competing production architectures would recreate the fragmentation the council identified.

| Priority | Required next step |
|---|---|
| **P0 — Preserve** | Commit the complete V3 working tree, including untracked artifact sources. Pin a reviewable revision before branching or merging. |
| **P0 — Trust** | Repair consent revocation, retention, clipboard fallback, stage replay, empty destination policy and false success receipts. |
| **P0 — Semantics** | Require full Word recipe round-trip equivalence, executable teaching rules and rejection of unresolved handwriting. |
| **P1 — AOSP** | Repair the contract library and harness. Implement the default-off broker boundary and lifecycle cancellation. |
| **P1 — Product** | Deliver native modal ink, real PDF-to-AnkiDroid Image Occlusion and bounded Face Light. Keep legal review synthetic and read-only. |
| **P2 — Qualification** | Execute the complete dual-device acceptance program with owner-coordinated access. |

### Non-negotiable physical release gates

Both **`JMBR00380` and `JMBR00405`** must demonstrate:

- Reproducible `vext_jagar` build, enforcing SELinux boot and independently functional stock QS.
- Zero stale activations across 1,000 lifecycle transitions.
- Six verified Anki cards in under 15 seconds including confirmation, with correct media and reopened-source backlinks.
- Matched 60/120 Hz Perfetto traces, 16.67/8.33 ms deadline analysis and ≤1 percentage-point additional missed frames.
- Correct Wacom cancellation, palm rejection, overlay touch delivery and frontlight restoration through death and reboot.
- Zero unauthorized captures, deliveries or opt-out payload persistence, plus applicable `atest`, CTS, VTS and rollback qualification.

---

**Final verdict — B prototype. GO for focused corrective engineering. NO-GO for production SystemUI merge.**

V3 has earned the right to become Daylight's next development baseline. Its strongest achievement is that the product is becoming easier to understand and more honest about its limitations.

The next milestone should be three workflows that Anjan can genuinely trust on both DC1s. No additional catalog expansion until then.
