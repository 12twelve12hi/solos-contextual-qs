> **Synthesizer:** ChatGPT Astra 6.3 (`gpt-6.3-astra`, `model_reasoning_effort=high`, Codex CLI `--sandbox read-only`)
> **Council Scope:** 4-Archetype Executive Synthesis (`astra-archetype-1-lawyer.md`, `astra-archetype-2-student.md`, `astra-archetype-3-founder.md`, `astra-archetype-4-os-systems.md`)
> **Baseline & Date:** `solos-contextual-qs` @ `9eab335` (Daylight DC1 / `vext_jagar`) — 2026-12-30

# Sol:OS Contextual Quick Settings — 4-Archetype Council Synthesis

**For Anjan · Daylight · Astra 6.3 Independent Review Council · December 2026**  
**Repository baseline** `9eab335` · **Target** DC1 / `vext_jagar` · **Decision** Authorize three integration sprints. Block production merge.

## 1. Cross-Archetype Executive Verdict

**The council believes Sol:OS has discovered a compelling reason to buy Daylight. It has yet to deliver that reason reliably on Android.**

All four reviewers independently arrived at the same fundamental conclusion. The most valuable product is the ability to change how existing applications work around the user's intentions, while preserving their original information, attention and authority.

The current prototype demonstrates that possibility exceptionally well. Its execution layer repeatedly undermines it.

### The council at a glance

| | Corporate / Litigation Attorney | Med / STEM Grad Student | High-Agency Founder | Principal AOSP Engineer |
|---|---|---|---|---|
| **Buying trigger** | Source-verifiable monochrome contract review | Textbook diagram → six Anki cards → exact source | Personally adaptable software across existing apps | Maintainable OS capabilities with bounded authority |
| **Killer workflow** | Redline Diff Lens + private margin notes | Wacom Image Occlusion | Todoist Ink Checklist + learned corrections | Contextual QS + ink + verified document transfer |
| **Greatest fear** | Fabricated revisions, privilege leakage, missed deadlines | Rehearsing incorrect material for weeks | Software confidently doing the wrong thing | Privileged, unreliable middleware destabilizing SystemUI |
| **Critical constraint** | Intune, matter isolation, auditability | Under 15 seconds for six confirmed cards | Effortless invention and refinement | Narrow capabilities, lifecycle integrity, real silicon |
| **Current verdict** | Synthetic pilot only. Veto live matters. | Strong purchase intent, incomplete learning loop | Ship permutation B after behavioral repairs | B− prototype. Production integration blocked. |
| **Proof of success** | Reopened document and independently verified records | Correct cards, working backlinks, improved retention | Five ordinary daily workflows plus one unanticipated invention | Two qualified DC1s with reproducible evidence |

### Where all four agree

- **Depth beats breadth.** One complete workflow is worth more than dozens of superficially functional transformations.
- **Source fidelity is foundational.** A contract revision, anatomical figure, email instruction or handwritten task must remain independently inspectable.
- **Unavailable is a legitimate product state.** Invented content and false confirmations destroy trust faster than missing functionality.
- **The user must retain authority.** Explicit selection, editable previews, meaningful corrections and accurate delivery status matter more than autonomous execution.
- **DC1's hardware creates genuine differentiation.** Reflective monochrome reading, fluid Wacom manipulation and controllable illumination deserve purpose-built interactions.
- **Simulator success cannot qualify an OS product.** None of the four reports establishes physical DC1 readiness.

### Where their priorities legitimately collide

| Structural tension | Council resolution |
|---|---|
| Lawyer demands Intune enforcement and privilege lockdown. Founder wants effortless cross-app plasticity. | Make capabilities depend on source, profile, policy and destination. Personal freedom expands within authorized boundaries. |
| Student needs six cards in under 15 seconds. Lawyer needs explicit verification of consequential actions. | Scale confirmation to consequence. Batch low-risk study actions. Individually approve material legal actions. |
| Founder wants software that remembers personal corrections. Lawyer wants zero unauthorized retention. | Separate optional personal learning from source retention. Provide firm-controlled, memory-off behavior across every persistence path. |
| Founder wants live-glass sculpting anywhere. Engineer rejects global stylus interception. | Start with explicitly activated modal ink over the active app. Earn system-wide gestures through input qualification. |
| Product wants universal reach. Engineer needs narrowly verified adapters. | Universalize the interaction model and artifact contract. Expand executable capabilities individually. |

**Strategic recommendation:** Build a common, trustworthy foundation beneath three exceptional product experiences. Make personal plasticity the long-term ambition and verified behavior the immediate release criterion.

**Evidence base:** [Attorney report](docs/reviews/astra-archetype-1-lawyer.md) · [Student report](docs/reviews/astra-archetype-2-student.md) · [Founder report](docs/reviews/astra-archetype-3-founder.md) · [OS Systems report](docs/reviews/astra-archetype-4-os-systems.md)

## 2. The 5 Highest-Signal Consensus Wins Worth Betting the Company On

### 1. Source-verifiable monochrome reading lenses

**The bet:** Make Daylight the best device for understanding consequential documents originally designed around color.

- **Attorney:** MSA §4.2 changes a liability cap from twelve to thirty-six months and introduces uncapped data-breach exposure. Missing the second change could alter the entire negotiation.
- **Student:** Anatomical pathways, chemical bonds, superscripts and graph traces can lose essential distinctions when rendered in grayscale.
- **Founder:** A Decision Card should identify the controlling sentence and let the user hold to inspect the original.
- **Engineer:** Document semantics must establish revision identity. Color alone cannot establish authorship.

**Build:** Verified author badges, bold double-underlined insertions, legible strikethrough deletions, linked moves, pattern distinctions and instant original comparison.

`ViewTransformEngine.formatRedlineSpan()` already implements real Android typography. `io-view-engine.js:renderRedlineDiffBody()` demonstrates the richer visual vocabulary.

**DC1 leverage:** The 8-bit reflective LivePaper LCD makes semantic typography particularly valuable. Fluid 60–120Hz scrolling and comparison make these lenses practical throughout long reading sessions.

**Defensibility:** A consistent visual language for complex information across applications, informed by the actual display and document semantics.

### 2. Capture once, transform repeatedly, return precisely

**The bet:** Every useful selection becomes a permission-bound artifact with a reliable path back to its original context.

- **Student:** Fail an anatomy card next Thursday, tap `Gray's Anatomy · p.197`, reopen the exact figure.
- **Attorney:** Inspect the exact wording, document version, revision identity and surrounding clause behind any assertion.
- **Founder:** Route Gmail decisions, Kindle quotations and ChatGPT insights through the same interaction.
- **Engineer:** Establish one immutable source contract shared by lenses, ink, transformations and destinations.

**Build:** `DocumentRegionExtractor`, `CapturedArtifact` and the proposed `solos://doc-anchor/v1` resolver from `07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md` §§4.2–4.3.

Preserve original crops independently of OCR. Track document identity, version, page, normalized bounds, exact quotation, surrounding context and extraction confidence.

**DC1 leverage:** Wacom EMR makes spatial selection natural. The reflective reading surface rewards staying inside the source document.

**Defensibility:** Reliable cross-application provenance and return navigation become reusable OS capabilities that compound with every supported reader.

### 3. Handwriting as a first-class way to operate software

**The bet:** Let people express intent using the pen they already hold.

- **Founder:** Write three tasks and a sketch beside today's Todoist list. Repair an incorrect association once and optionally teach the convention.
- **Student:** Circle a brachial plexus diagram, tap six labels, choose Hide One or Hide All, create six independently reviewable cards.
- **Attorney:** Anchor private handwritten comments to precise contract passages without contaminating the outgoing file.

There is substantial engineering worth preserving.

- `StrokeClassifier.java:148–218` distinguishes handwriting, structural axes and diagram clusters.
- `SpatialDiagramMatcher.java:234–307` uses geometric relationships to associate drawings with tasks.
- `StylusChecklistOverlay.java:1725–1811` processes pressure, historical samples, erasing and palm-related input.

**Build:** Reusable ink capture, editable associations, explicit unresolved states, original-stroke preservation and destination-specific interpretations.

**DC1 leverage:** Continuous pen interaction on a high-refresh reflective LCD allows drawing, correcting, masking and reading in one physical space.

**Defensibility:** Personal spatial conventions and accumulated corrections can make Sol:OS progressively better at understanding an individual's working style, with explicit consent.

### 4. Context Peek plus live-glass creation

**The bet:** Quick Settings becomes a small, predictable place to use personal tools. The active application becomes the place to create and refine them.

**Use:** Pull down → choose one of two relevant tools → immediately return attention to the application.

**Create:** Ask → Try → Adjust → Keep.

- Retain B's `beginLivePeekScrub()` and 220ms post-release breathing room.
- Borrow E's press-and-hold comparison and D's compact quick-tuning controls.
- Let manually adjusted parameters outrank subsequent AI refinements.
- Replace visible middleware vocabulary with familiar actions such as **Make Card**, **Hide Labels**, **Margin Note** and **Face Light**.

The founder explicitly selected B. The student independently rejected the customization burden. The attorney valued immediate original access. The engineer favored minimal changes to stock QS.

**DC1 leverage:** Immediate visual feedback makes brightness, amber illumination, masks and spatial placement feel directly adjustable.

**Defensibility:** Daylight can integrate pen, display, hardware controls and application context into one coherent creation experience.

### 5. Trustworthy cross-app actions with visible outcomes

**The bet:** Make it possible to finish meaningful work without repeatedly reconstructing context or wondering what actually happened.

- **Attorney:** A verified obligation register with source clauses, approved calculations and authoritative destination records.
- **Student:** Real AnkiDroid notes, attached media, correct decks and working source links.
- **Founder:** Handwritten tasks delivered exactly once, genuine calendar changes and reliable restoration.
- **Engineer:** Immutable reviewed payloads, durable submission identifiers and per-destination receipts.

**Build:** One staging and execution model with editable fields, explicit destinations, scoped consent, deduplication, retries and independently verified outcomes.

**DC1 leverage:** A quiet, legible confirmation surface lets the user inspect consequential details without abandoning the document or task.

**Defensibility:** Every qualified adapter extends a shared trust and execution framework. Reliable completion becomes a reason to prefer Sol:OS across applications.

## 3. The 6 Unanimous "Kill / Fix Before Shipping" Structural Truths

The six conclusions below synthesize convergent findings. The specific architectural remedies reflect the reviewers' respective specialties.

### 1. Kill second-order demo-breadth drift

The original RCA correctly identified excessive anchoring to two hardware examples. V2 replaced that constraint with four pillars, ten archetypes, 24 flagships and 172 schema-valid entries.

**The underlying problem survived. The team optimized the demonstration of malleability without proving personal malleability.**

- Founder tested 137 offered refinements across seven apps. **98 left executable behavior unchanged.** Of those, 75 fell through to descriptive notes in `ai-composer.js:2213–2216`.
- A request to tag `[R]` tasks for Rachel's Friday agenda generated **Rachel Light Ring** and passed verification.
- Student found `com.uworld.qbank` correctly escaped banking exclusion but resolved to `web_longform_browser`.
- Attorney and engineer found Word redline triage falling back to `custom_habit_counter`.
- Engineer independently verified **172/172 Java and 172/172 JavaScript schema exports**, yet the worked Word recipe lost its output pipe during Java round-trip.

**Fix:** Freeze catalog expansion. Replace coverage scores with behavioral tests, unfamiliar inputs, executable refinement checks and independently verified user outcomes.

### 2. Kill false success, invented content and silent fallback text

| Reproduced failure | Source | Required behavior |
|---|---|---|
| Ordinary prose becomes an opposing-counsel insertion | `ViewTransformEngine.java:378–394` | Revision metadata unavailable |
| “File by 5 pm.” becomes nonurgent | `io-view-engine.js:366–417` | Preserve the exact instruction |
| Rachel cancels tonight's session and receives a confirmation recommendation | Same sender-specific branch | Ground the decision in the latest message |
| Anatomy cloze hides “gives rise to” and supplies an eigenvalue hint | `io-output-engine.js:391–415,527–543` | User-selected answer span or unresolved draft |
| Zero qualifying calendar events still moves the last event | `io-input-engine.js:756–761` | Zero changes |
| Reviewed Calendar time becomes execution time plus 30 minutes | `CrossAppPipeEngine.java:1292–1301` | Preserve approved absolute time and zone |
| Voice execution reports “Applied” after writing a local map | `InputModalityEngine.java:972–984` | Require actual adapter evidence |
| Placeholder ink transcription receives 0.72 confidence | `OcrPipeline.java:479–494` | Explicit transcription unavailable |

**Fix:** Remove production fixture injection, artificial results and unsupported success paths. Reopen the affected P0s in `FINAL_CARBON_HOLISTIC_AUDIT_V2.md`.

Use **Previewed · Awaiting approval · Queued · Handed off · Confirmed · Failed · Unknown · Unavailable**.

An intent launch proves handoff. Remote confirmation requires destination evidence. Local rollback must never imply external reversal.

### 3. Kill competing shade architectures. Commit to B and live-glass sculpting.

**Keep B.** Retire A's carousel, C's expanding widget navigation and D's multipage spine. Retain E as an interaction research prototype.

Fix the immediate ownership-breaking defects.

- `perm-b-context-peek.js` renders `.slice(0,5)` while `customize-modal.js` defaults new creations to slot 6. The founder reproduced **“Slot 6 updated”** with no visible creation.
- `ai-composer.js:2203–2210` changed locked opacity from `0.4` to `0.98`.
- A configured two-bullet Decision Card still rendered three.
- `store.js:beginDrawOnGlass()` records geometry, but cannot guarantee a Zoom self-view mask follows its subject after rotation or layout changes.

**Fix:** Use one authoritative visible-slot model, enforce locks across every conversion and renderer, and require semantic anchoring or explicit re-placement when geometry becomes stale.

Start with modal pen interaction. Defer global barrel-button interception until Android input ownership is qualified.

### 4. Establish immutable `CapturedArtifact` as the source of truth

The current architecture repeatedly confuses knowing which application is foregrounded with knowing what the user selected.

`ShimEngineCoordinator.java:502–510` builds a synthetic snapshot from a shortcut label and empty paragraphs. Its pipe path supplies package, slot and title.

`accessibility_foreground_observer.xml` explicitly disables window-content retrieval. No production caller of `captureFromAccessibilityTree()` was identified.

The student found no implemented document-anchor resolver. The attorney found a 420-character item limit capable of dropping the operative exception from a clause.

**Required shared contract**

| Layer | Mandatory information |
|---|---|
| Source | Artifact ID, user/profile, app, document/message identity, revision and acquisition method |
| Content | Original text, image or ink, spatial bounds, coverage, confidence and source anchor |
| Authority | Applicable policy, permitted uses, authorized destinations, retention and expiry |
| Review | Immutable stage ID, transformed payload digest, selected destinations and explicit approval |
| Execution | Idempotency key, destination-specific result, remote identity where available and actual undo scope |

`ContextualSlotProvider.java:557–565` currently stages one request and recomputes through `runPipe()` on commit. Eliminate that path.

**Fix:** Commit exactly the reviewed payload. Invalidate approval when source revision, identity, policy or destination changes. Keep unconfirmed content ephemeral by default.

### 5. Keep SystemUI thin. Put protected operations behind a narrow capability broker.

The engineer's proposed separation resolves the attorney's policy requirements while preserving the founder's ability to create new workflows.

| Component | Owns |
|---|---|
| **SystemUI** | Contextual presentation, authoritative foreground identity, trusted confirmation and lifecycle |
| **OS capability broker** | User/profile checks, protected-window policy, scoped acquisition, display leases and privileged operations |
| **Restricted middleware** | Document parsing, ink interpretation, declarative transformations, model inference and adapter orchestration |
| **Artifact store** | Authorized per-user persistence, encryption, consent records, retention, receipts and recovery |

Current blockers include an exported provider without a manifest permission, synchronous initialization, uncancelled timeout work and a sticky restart capable of installing a standalone shade catch strip.

Privacy defects are independently corroborated.

- `MemoryVaultStore.java` reports `plaintext_private_nobackup`. Failed Todoist dispatch has a separate plaintext outbox.
- `CrossAppPipeEngine.java:835–848` retains extracted payloads regardless of Memory destination selection.
- The engineer reproduced memory receipts in **3/3** PWA opt-out cases. The attorney found Casey's synthetic TRO email associated with `mem_person_rachel`.

**Fix:** Default-deny protected operations, enforce caller and profile checks, use Keystore-backed authenticated encryption, separate matter access from relevance ranking and eliminate automatic clipboard fallback.

Memory-off must cover history, retries, diagnostics and derived records. Legal deployments additionally require firm-controlled retention and preservation policies.

### 6. Qualify real DC1 silicon before claiming readiness

**DC1 uses a custom 60–120Hz reflective LivePaper LCD with 256 grayscale levels, Wacom EMR and the standard Android Choreographer, HWUI, Skia and SurfaceFlinger pipeline.**

The engineering challenges are frame pacing, grayscale information preservation, input ownership, power, overlays and physical illumination.

- `LightRingEngine.java:295–322` creates a fullscreen non-touchable overlay. Paint opacity and Android window opacity are independent.
- Two overlapping windows at 0.6 opacity combine to 0.84, above the standard 0.8 obscuration threshold. Verify the actual fork and touch behavior.
- `DisplayFrontlightController.java:212–237,319–345` can clear a lease after incomplete restoration.
- `StylusChecklistOverlay.java` saves cancelled strokes and can suppress subsequent finger input indiscriminately.
- An additional full-frame RGBA8 read/write pass at 1184 × 1584 and 120Hz represents approximately **1.8 GB/s theoretical bandwidth**. Actual compositor and thermal costs remain unmeasured.

**Fix:** Qualify both `JMBR00380` and `JMBR00405`. Prefer bounded optical edge surfaces, display-service-managed leases and semantic typography before global compositor modifications.

## 4. Unified 3-Sprint Execution Plan

**Program scope:** One feature-flagged AOSP branch, one artifact contract, one qualified external destination, three native interaction families and a read-only legal pilot using synthetic documents.

All thresholds below are proposed acceptance criteria. No physical qualification is implied.

### Sprint 1 — Establish the OS boundary and prove trustworthy context

**User-visible deliverable:** Context Peek over a real foreground application, explicitly shared document content, reversible local ink and a source-grounded read-only review lens.

**Engineering work**

- Pin the `vext_jagar` manifest, platform branch, vendor revisions, target SDK and current SystemUI implementation.
- Source-build `SolosContextualQS` through `Android.bp`, `system_ext_specific: true`, an OS-specific manifest and shared Java/AIDL contract.
- Preserve `QuickQSPanel`, `QSAnimator`, keyguard and stock shade behavior behind a default-off feature flag.
- Implement versioned asynchronous IPC, operation IDs, deadlines, cancellation, generation checks and service-death recovery.
- Establish the capability broker, minimal SELinux policy, signature permissions and authoritative task/user/display identity.
- Introduce immutable `CapturedArtifact` and in-memory staging. Support explicit text shares and authorized document URIs first.
- Repair B's slot ownership, locked parameters, schema round-trips and unsupported-operation rejection.

**End-to-end demonstrations**

| Attorney | Student | Founder |
|---|---|---|
| Open synthetic MSA §4.2 with verified revision metadata. Refuse ordinary prose as a revision. | Select an authorized textbook source and inspect its original figure and citation. | Activate Context Peek, adjust a tool, keep it and reopen it from its visible slot. |

**Exit gates**

- Clean `m SystemUI SolosContextualQS` and complete `vext_jagar` product build.
- Enforcing SELinux boot with zero new unexplained denials or privileged-permission violations.
- Stock QS remains functional with middleware disabled, absent, slow or killed.
- Zero stale activations or incorrect successes across 1,000 automated lifecycle transitions.
- Passing Java/JavaScript schema validation and semantic multi-pillar round-trip tests.
- Protected or unidentified sources refuse acquisition before reading content.

### Sprint 2 — Deliver the three native interactions and trustworthy storage

**User-visible deliverable:** Functional handwriting, textbook-to-Anki execution and independently gated Zoom Face Light, alongside a synthetic legal review workspace.

**Engineering work**

- Implement per-user encrypted artifact storage, isolated drafts, content-free receipts, explicit retention and opt-out propagation.
- Bind confirmation to exact reviewed content. Persist idempotency identifiers before external dispatch.
- Build `DocumentRegionExtractor`, document-anchor resolution and a native Wacom mask editor.
- Implement a supported AnkiDroid note/media adapter. Expose truthful handoff when verified creation is unavailable.
- Repair ink cancellation, unresolved transcription, diagram-distance thresholds, draft generations and late completion handling.
- Implement bounded Light Ring geometry and a display-service lease with death recovery and manual-edit preservation.

**End-to-end demonstrations**

- **Attorney:** Review verified §4.2 edits, reveal original wording, attach a private matter-bound note and confirm the outgoing source remains unchanged.
- **Student:** Circle a diagram, place six masks, select a deck, create independent cards and return to the exact source figure.
- **Founder:** Write three tasks and a diagram, repair the association, preserve the draft through interruption and explicitly save a personal convention.
- **Founder:** Adjust Face Light gently from the existing amber environment without obscuring Zoom controls.

**Exit gates on both DC1s**

- Zero invented content, unrelated mutations or source payloads retained after explicit memory opt-out.
- Zero duplicate records across retry, offline recovery and process restart tests.
- Drafts survive process death and late callbacks without overwriting newer edits.
- Six independently reviewable Anki cards in **under 15 seconds including confirmation**, measured as the flagship product target.
- Correct source resolution after document reopening, rotation and zoom changes.
- Zoom controls remain operable. Brightness mode, brightness and amber recover after dismissal, process death and reboot.

Keep external Todoist delivery separately gated until its adapter meets the same receipt standard. Keep legal writeback and docketing disabled.

### Sprint 3 — Qualify silicon, prove outcomes and establish rollback

**User-visible deliverable:** An evidence-backed release candidate for qualified capabilities, with unsupported features absent or explicitly unavailable.

**Engineering work**

- Capture matched stock-versus-enabled Perfetto traces at 60Hz and 120Hz covering FrameTimeline, SurfaceFlinger, HWUI, Binder, input, scheduling, CPU/GPU frequency and thermals.
- Exercise Wacom buttons, hover, cancellation, palm-first and finger-first sequences, rotation, split-screen, IME transitions and concurrent overlays.
- Run relevant SystemUI `atest`, CTS window/input/accessibility/permission/provider/device-policy and applicable VTS graphics/lights/SELinux suites.
- Validate OTA upgrade, rollback, locked boot, user switching, work profiles, feature disablement and failure recovery.

**Product qualification**

| Archetype | Acceptance evidence |
|---|---|
| Attorney | Synthetic multiparty revisions, short negations, truncated clauses, identical contacts across isolated matters and approved Intune enrollment tests. |
| Student | Real deck and media inspection, failed-card backlinks, technically sensitive figures and a timed 45-minute study session. |
| Founder | Morning ink planning, grounded email decisions, scoped calendar behavior, reading continuity and controlled evening illumination. Unqualified adapters remain disabled. |
| Engineer | Reproducible build, boot, performance, compatibility, privacy and rollback evidence from both physical devices. |

**Release gates**

| Metric | Required result |
|---|---|
| SystemUI stability | Zero attributable crashes, ANRs or restart loops |
| Frame pacing | 8.33ms at 120Hz / 16.67ms at 60Hz deadline analysis, ≤1 percentage-point additional missed frames versus matched baseline |
| Input | Zero incorrect gesture ownership and no systematic regression beyond agreed tolerance |
| Display | Zero stranded frontlight leases and physically verified restoration |
| Privacy | Zero protected captures, unauthorized writes or opt-out payload persistence |
| Compatibility | Zero new unexplained CTS/VTS failures |
| Reversibility | Feature-off restores stock QS independently of middleware availability |

**Separate commercial gates:** Live legal deployment requires enrolled-device policy qualification, native document fidelity and independent destination verification. Educational efficacy requires a longitudinal student trial. Neither follows automatically from OS qualification.

**Defer beyond v1:** Global RenderEngine chroma remapping, system-wide barrel clutch, continuous screen scraping, autonomous voice/lasso mutations, universal generated applets, general-purpose persistent Memory Vault, Spotify looping and universal multi-destination undo.

## 5. The 8 Distilled Founder Questions

Choose one letter per question. **Bold options are the council's recommended defaults.**

### Lawyer — Corporate / Litigation Attorney

**1. Which legal market commitment should Daylight make first?**

- A. Personal document review on unmanaged devices.
- **B. Synthetic-matter pilot followed by qualification under an actual firm's Intune policies.**
- C. Full enterprise legal workspace with native Word integration, matter governance and docketing from launch.

**2. What evidence must exist before Sol:OS claims a legal action succeeded?**

- A. User-approved preview and successful application handoff.
- **B. Reopened document or authoritative calendar readback, source identity and matter-specific receipt.**
- C. Require the same evidence plus independent firm approval before every consequential operation.

### Med / STEM Student

**3. Would you delay ten other contextual features to finish textbook-to-Anki?**

- **A. Yes. Prioritize six-label Image Occlusion in under 15 seconds, verified creation and exact source backlinks.**
- B. Ship text-only cards first and defer diagram masking.
- C. Continue developing the broader study suite in parallel at equal priority.

**4. What should define success in the serious student market?**

- A. Comfortable study hours and subjective preference.
- B. Cards created per hour and reduced administrative time.
- **C. Retention per hour, repeated mistakes and administrative time, measured against existing workflows in a four-week trial with 30 medical students.**

### Founder — High-Agency Daily Driver

**5. Where should the next six months of product engineering concentrate?**

- **A. Five exceptional daily workflows, plus one mandatory demonstration of a genuinely unanticipated user-created behavior.**
- B. A general authoring engine capable of inventing arbitrary workflows, accepting lower initial polish.
- C. Maximum application coverage through a larger curated catalog.

**6. When an application withholds information or control, what should Sol:OS promise?**

- A. Best-effort AI interaction where permitted, with explicit uncertainty.
- **B. Predictable verified behavior, graceful unavailability and permitted manual alternatives.**
- C. Support only applications with formal partner integrations.

### OS Systems Engineer

**7. Where should privileged execution live?**

- A. One broadly privileged, platform-signed middleware APK for faster initial development.
- **B. Thin SystemUI, narrowly scoped OS capability broker and separately restricted middleware process.**
- C. Entirely unprivileged application with limited OS integration.

**8. What should be the fundamental source of truth for every transformation?**

- A. Dynamically inferred application context from package, accessibility and visible pixels.
- **B. Explicit, immutable, versioned `CapturedArtifact` with provenance, permissions, reviewed payload and approved destinations.**
- C. Separate source models for each application's integration.

**Recommended decision sequence:** `1B · 2B · 3A · 4C · 5A · 6B · 7B · 8B`

**Council sign-off:** Authorize the three-sprint program. Freeze catalog expansion. Keep production integration blocked until both DC1s demonstrate trustworthy end-to-end behavior. Daylight's opportunity is to make existing software personally adaptable while giving users complete confidence in what they saw, what they changed and what actually happened.
