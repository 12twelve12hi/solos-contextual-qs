# External Cross-Model Review — ChatGPT Astra 6.3 (`gpt-6.3-astra`)

> **Review Provenance (Verbatim Unedited Output)**
> - **Model:** `gpt-6.3-astra` (`model_reasoning_effort = "high"`)
> - **CLI:** `/Applications/ChatGPT.app/Contents/Resources/codex-cli/CodexCLI.app/Contents/MacOS/codex` (`codex-cli 0.180.0-alpha.5.1`; read-only sandbox `-s read-only`; note `/opt/homebrew/bin/codex` `0.145.0` returned `model_not_found` for `gpt-6.3-astra`)
> - **Session ID:** `01a2c524-cbe2-7433-ab47-330d420946cc`
> - **Executed:** `2026-12-30T04:10:50Z` – `2026-12-30T04:21:58Z` (Duration: `11m6s`, `258,823` tokens)
> - **Target Repo:** `/Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs` (HEAD `06e80d32bd6c8a392c067827aaccdf8f5f7c816f` + live working tree)

---

## 1. Overall Grade & Candid Executive Verdict

# C+ overall — compelling product direction, unreliable execution

| Dimension | Grade | Verdict |
|---|---|---|
| Product Vision | **A−** | The team has genuinely escaped hardware-deficit thinking at the conceptual level. |
| Architecture / Schema | **C+** | Sensible abstractions, undermined by multiple incompatible representations of the same functionality. |
| Android Implementation | **D+** | Substantial engineering, but several flagship experiences terminate in synthetic data, disconnected bridges, or misleading success states. |
| PWA Prototype | **B−** | Useful interaction laboratory. Its simulated outcomes currently give misleading evidence about product feasibility. |

**My recommendation to Anjan: continue investing in the product thesis. Stop expanding the feature surface. Do not authorize production SystemUI integration in its current form.**

The most important discovery is that the team has repeated its original strategic mistake in a subtler form.

Iteration 1 overfit to **two hardware demonstrations**. Iteration 2 has overfit to **a catalog of named demonstrations**, while surrounding them with generalized architectural vocabulary.

There is a real product hiding inside this repository. It is the ability to take something meaningful from an existing application, reshape it according to personal preferences, and carry it into another workflow without losing context.

That would be valuable even on a perfect display, with a perfect keyboard, on a device without a stylus.

The repository has articulated that opportunity convincingly. It has yet to establish that it can reliably deliver it.

### What I independently verified

I inspected the working tree directly, including modified and untracked files, against Git HEAD `06e80d32bd6c8a392c067827aaccdf8f5f7c816f`. Other processes were actively modifying the repository during the review. I repeated the affected tests and checked file hashes through approximately 20:19 PST, December 29.

| Independent check | Result |
|---|---|
| Android Java compilation against Android 33, Java 11 compatibility | **PASS** — 194 compiled classes |
| Host-side Java compilation with repository test substitutes | **PASS** |
| JavaScript syntax checks | **PASS** |
| Five documented v2 JSON recipes against the actual schema | **5/5 PASS** |
| Android codec exports against v2 schema | **123/172 PASS — 49 failures** |
| PWA codec exports against v2 schema | **161/172 PASS — 11 failures** |
| Shared catalog checksums across spec, Android, and web | **PASS** |
| Real DC1 interaction, SystemUI builds, external app mutations | **UNVERIFIED** |

The schema tests used Ajv Draft 2020-12 against the actual exported documents, with format assertions disabled. The 172 cases comprise 92 named-app catalog entries and 80 archetype entries.

I compiled Java in memory and exercised the actual host-compatible classes and PWA modules with synthetic data. I did not modify the checkout, install an APK, or touch live accounts. The security assessment covers defensive implementation and declared privacy guarantees. Exploit discovery and bypass development are outside its scope.

**Android citation convention:** paths beginning with `engine/`, `io/`, `ai/`, `model/`, `ink/`, `ipc/`, `store/`, or `shade/` are relative to `android/src/com/daylight/solos/contextual/`.

### Did the four-pillar vision actually generalize?

| Experience | What exists | Assessment |
|---|---|---|
| Zoom Light Ring | Real Android window, animated geometry, frontlight controls | Credible native prototype. Requires hardware qualification. |
| Todoist handwritten checklist | Real ink capture, segmentation, diagram association, REST client | Strongest substantial end-to-end implementation. Offline recognition remains incomplete. |
| Word Track Changes | Explicit simulator data and an Android decision-card substitution | **Unproven** |
| PDF textbook → Anki | A compelling interaction design with incorrect source and destination handling | **Broken** |
| WhatsApp | Messaging archetype assignment | Classification demonstrated. Semantic operation unproven. |
| Notion | Document-editor classification | No demonstration of block-level reading, editing, or grounded writing. |
| Spotify practice looper | Stateful reducer and simulator playback changes | Native media control disconnected. |

The manifesto's claim that all 24 transformations map cleanly onto the middleware is premature. See `docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md:224-253` and `docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md:234-246`.

**Counting recipes measures catalog coverage. It tells you almost nothing about operational generalization.**

---

## 2. Top 5 Strengths

### 1. The product team correctly identified its original conceptual failure

The strongest strategic document is `docs/product-thinking/ROOT_CAUSE_ANALYSIS_INTENT_DRIFT.md:93-123`.

Its distinction between aesthetic restraint and functional ambition is important. The original stationery metaphor was becoming a restriction on what software could do.

The question at lines 120–123 about whether the product retains value after removing DC1's hardware limitations is an excellent permanent investment criterion.

The second iteration genuinely improves the catalog. I counted the following among the 48 named-app defaults.

| New primitive | Defaults |
|---|---:|
| Semantic view transforms | 5 |
| Voice / lasso input | 5 |
| Stateful microapplets | 4 |
| Cross-app pipes | 4 |

That is meaningful movement away from a collection of timers, masks and scratchpads.

### 2. A bounded declarative applet is the right architectural bet

`io/MicroAppletRuntime.java:78-107,547-548,629-634,729-735` implements explicit budgets, a closed reducer vocabulary, state validation, and execution-time checks.

The PWA has corresponding machinery in `web/js/io/io-applet-engine.js:52-69,727-739`.

This is a defensible middle ground between a fixed collection of manually authored widgets and arbitrary generated software.

The genuinely interesting opportunity is a user-created instrument with its own temporary state, lightweight controls, and carefully mediated interactions with the host application.

The current implementations need a common executable contract, but the underlying choice deserves investment.

### 3. The Todoist implementation goes significantly deeper than an ink demonstration

There is real engineering here.

- `ink/StylusChecklistOverlay.java:1187-1204` associates diagram attachments with individual task rows.
- `ink/OcrPipeline.java:205-239` separates asynchronous recognition from the drawing interaction.
- `ink/TodoistApiClient.java:324-365` implements task creation, PNG upload, attachment comments and completion.
- `ink/TodoistApiClient.java:515-532` carries request identifiers into network submission.

The ability to preserve a diagram's relationship to a handwritten task is a differentiated Daylight experience.

This deserves to be treated as a standalone product-quality workflow.

### 4. The display implementation understands DC1's actual hardware

`engine/LightRingEngine.java:138-167,246-260` uses standard Android window rendering, per-window brightness and an animated ramp.

`engine/DisplayFrontlightController.java:310-345` explicitly handles the Daylight amber-rate register and the brightness change needed to latch a restored value.

The implementation is correctly grounded in LivePaper's reflective/transflective LCD architecture, grayscale rendering and normal Android composition pipeline.

I found no reason to introduce EPD-style refresh or waveform machinery here.

### 5. The best design memos already contain the right product constraints

Three particularly valuable decisions deserve to survive the next iteration.

- Intent-first interaction instead of asking users to understand the four architectural pillars. `docs/universal-io/think-tank/memo-2-interaction-language.md:16-27`
- Demand-driven screen reading and explicit recognition of opaque application surfaces. `docs/universal-io/think-tank/memo-4-adversarial-feasibility.md:26-38`
- Separation of user-authored information, external content, and control decisions. `docs/universal-io/think-tank/memo-3-sandbox-privacy.md:43-63`

The engineering team should turn these into executable acceptance criteria.

---

## 3. P0 Must-Fix Bugs / Security / Schema / UX Issues

Ordered by severity. P0 here means a blocker for real-user deployment, production integration, or reliance on the prototype as evidence that a flagship experience works.

### P0.1 — Android generates invented content for real application workflows

**Evidence**

- `engine/ShimEngineCoordinator.java:353-370`
- `io/CrossAppPipeEngine.java:246-258,775-807,845-875`
- `spec/app-archetypes.json:239-266`
- `android/test/SmokeTest.java:418-423`

The coordinator constructs a source context using only the package, slot identifier and tile label.

I reproduced the resulting extraction behavior using the compiled Java classes.

| Requested action | Actual staged data |
|---|---|
| Zoom → Todoist | Two invented tasks about Rachel and the Sol:OS product narrative |
| PDF equation → Anki | A ChatGPT design quotation about contextual shortcuts |
| PDF destination | Memory Vault and clipboard instead of Anki |

The PDF problem is particularly revealing. `PipeSpec.builtin()` recognizes four named recipes. Its unknown-ID fallback constructs a generic structured export with different destinations.

The current coordinator also stores a single pending pipe and displays a confirmation toast. `confirmPendingStagedPipe()` exists at `engine/ShimEngineCoordinator.java:209-217`, but I found no caller in Android production source.

**Why it matters:** A user cannot distinguish an actual extracted commitment from a fabricated demonstration. The latest staging change prevents the original immediate dispatch on this tile path, but leaves a broken confirmation experience.

**Fix:** Move every invented entity into test fixtures. Require an actual source artifact, provenance, and explicit destination list before staging. Implement a real editable confirmation surface tied to the exact staged operation. Missing data must produce an empty or unavailable state.

### P0.2 — The Android privacy labels contradict actual execution

**Evidence**

- `model/SolShimCodec.java:211-253`
- `ink/OcrPipeline.java:213-225,314-337`
- `ink/TodoistApiClient.java:324-365`
- `io/MemoryVaultStore.java:779-795`
- `docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md:21-29,45-53`

The codec derives its data-flow declarations primarily from the shim type.

For the ink checklist, this produces a particularly serious mismatch.

| Declared property | Actual capability |
|---|---|
| `PUBLIC` | Handwritten personal task content |
| Local overlay only | Todoist task and attachment creation |
| Network none | Optional Gemini recognition and Todoist API requests |
| Undoable | No demonstrated compensating remote deletion |

Additionally, the trust model promises an encrypted, purgeable Memory Vault. The inspected persistence implementation serializes the vault directly into UTF-8 JSON.

Android's sandbox and device-level storage protection are useful, but they do not establish the documented application-level encryption and deletion guarantees.

**Why it matters:** Daylight's credibility depends on people being able to trust what the computer says about their information.

**Fix:** Derive disclosures from the actual operations and selected providers. Model handwriting, cloud recognition, attachment upload, destination writes, retention, and reversibility independently. Implement and verify the promised vault storage lifecycle before enabling personal content.

### P0.3 — Android reports successful operations before it knows whether they succeeded

**Evidence**

- `io/CrossAppPipeEngine.java:674-696,954-955,1112-1140`
- `io/MemoryVaultStore.java:478-506`
- `docs/universal-io/04-NEW-OUTPUT-CROSS-APP-PIPES.md:145-150`

The Todoist sink schedules asynchronous work and returns a successful receipt immediately. The network implementation calls `getResponseCode()` without evaluating the result.

Meanwhile, the overall execution is recorded as committed.

The rollback implementation removes local memory entries and notes. It does not establish that the corresponding remote task, event, or card was reversed.

**Why it matters:** A network failure can leave the user believing an important commitment was saved. An Undo operation can leave external changes intact.

**Fix:** Implement per-destination transaction states.

`Draft → Confirmed → Pending → Committed / Failed / Unknown → Reversed`

Persist stable request IDs, remote record identifiers and individual delivery outcomes. Distinguish opening another app's insertion screen from successfully creating a record. Offer Undo only when the destination supports a verified inverse operation.

Reuse the more developed `ink/TodoistApiClient.java` infrastructure.

### P0.4 — Word's Android Redline Lens can display fictional coaching information

**Evidence**

- `spec/app-archetypes.json:580-603`
- `engine/ShimEngineCoordinator.java:472-488`
- `io/ViewTransformEngine.java:313-349`
- `io/SemanticScreenReader.java:272-283,389-396`
- `android/res/xml/accessibility_foreground_observer.xml:10-15`

The coordinator translates the requested redline lens into `LENS_DECISION_CARD`.

It constructs a synthetic screen snapshot containing the tile label and empty paragraphs.

The decision-card implementation supplies fallback content about Rachel, an 8 PM Zoom session, and product decisions.

The accessibility service explicitly declares `canRetrieveWindowContent="false"`. The live accessibility-tree capture helper has no production caller in the source I inspected.

**Why it matters:** This is an entirely different experience from the promised legal document transformation.

Android requires the appropriate declared capability to retrieve an active window's accessibility root. [Android AccessibilityService reference](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)

**Fix:** Disable semantic lenses when genuine source content is unavailable. Implement separate adapters for structured text, user-shared content, explicitly authorized document access, and supported visual regions. Require source attribution on each generated result.

### P0.5 — `.solshim/2.0` is still an unreliable interchange format

**Evidence**

- `spec/solshim-v2.schema.json:7-25,34,1429-1438,1525-1544`
- `model/SolShimCodec.java:194-207,366-403,803-865`
- `model/ShimSpec.java:49-73,305-325`
- `ai/SolShimVerifier.java:300-315,382-397`
- `web/js/ai-composer.js:1180-1218,1278-1288,1820-1826`
- `android/test/SmokeTest.java:482-505`

I tested the real serializers, not hand-written example documents.

| Serializer | Valid | Invalid | Pass rate |
|---|---:|---:|---:|
| Documented recipe examples | 5 | 0 | 100% |
| Android | 123 | 49 | 71.5% |
| PWA | 161 | 11 | 93.6% |

Every PWA catalog entry passed its internal verifier in my test. Eleven still failed JSON Schema validation.

One concrete example is `top_bottom_chrome` in `spec/app-archetypes.json:391`, versus `top_and_bottom_chrome` in `spec/solshim-v2.schema.json:1438`.

The more serious problem is **semantic loss even when a document validates**.

- The worked Word recipe contains both a view and an output pipe at `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md:1750-1763`.
- Android's decoder takes the first matching pillar through an `if/else if` chain at `model/SolShimCodec.java:814-865`.
- I decoded the worked recipe and obtained a single `view_transform`. The obligations pipe disappeared.
- The Java applet serializer generates a default toggle and metric. The web serializer generates `active` and `reps` controls. Neither reliably serializes the actual behavior of the supplied applet.
- The schema accepts `clamp`. Android and web omit it from their reducer vocabularies at `io/MicroAppletRuntime.java:97-100` and `web/js/io/io-applet-engine.js:52-60`.

The existing round-trip tests largely assert preservation of `shim.type`, which allows these losses to survive.

**Fix:** Establish one canonical typed representation that preserves multiple operations, source and destination mappings, controls, and reducer semantics. Put schema validation and behavioral round-trip tests into CI for every catalog entry and worked recipe. Reject unsupported constructs explicitly.

### P0.6 — Native voice commands and spatial lasso simulate successful execution

**Evidence**

- `engine/ShimEngineCoordinator.java:106`
- `io/InputModalityEngine.java:203-215,307-311,869-913,972-984,1046-1060`
- `io/VoiceCommandRouter.java:391-414`
- `android/AndroidManifest.xml:10-25`

The default execution bridge writes a string into a local rollback map and reports `"Applied"`.

Undo removes that string.

The lasso's default target list contains predefined labels and synthetic screen rectangles. The voice fallback inserts an example transcript.

The manifest also lacks `RECORD_AUDIO`, required for Android's speech recognizer. [Android SpeechRecognizer reference](https://developer.android.com/reference/android/speech/SpeechRecognizer)

**Why it matters:** The system can appear to reschedule meetings or defer tasks without performing those mutations.

**Fix:** Separate demo and production execution bridges at build time. The production default must report unsupported when no adapter exists. Bind selections to real object identifiers and revisions. Require real permission and recognition results, with typed input as an honest fallback.

### P0.7 — The PWA commits a different document from the one the user reviewed

**Evidence**

- `web/js/store.js:801-825`
- `web/js/io/io-output-engine.js:461-478,513-534,756-758,1731-1748`
- `web/js/io/io-view-engine.js:910-912`

I reproduced both failures directly.

| Interaction | Preview/request | Result |
|---|---|---|
| PDF → Anki | Linear Algebra, page 142, eigenvalue equation | Kindle quotation from *The Timeless Way of Building*, page 64 |
| Word → Calendar | Redline review, 15:00, 45 minutes | Rachel coaching preparation, 19:30, 30 minutes |

The PDF staging sheet produces nested card data. Commit invokes extraction again, and the extractor expects flat fields. The reviewed card is discarded.

The Word workflow similarly provides `eventTitle`, `eventTime` and `eventDuration` to an email extractor expecting a `calendarBlock` object.

**Fix:** Commit the reviewed, typed payload exactly once. Never run extraction again during commit. Add assertions for the final text, citation, destination and scheduled time.

### P0.8 — The PWA ignores the user's decision to disable memory

**Evidence**

- `web/js/ai-composer.js:1705-1723`
- `web/js/io/io-output-engine.js:782-788,929-946`

I synthesized a Kindle-to-Anki request specifying **no memory**.

The resulting configuration contained `saveToMemory: false` alongside a destination list containing `memory_vault`.

Execution produced both an Anki receipt and a Memory Vault receipt.

**Fix:** Have one authoritative list of user-approved destinations. Consent, display, execution and history must all derive from that same list. An explicit opt-out must survive compilation, refinement, preview and commit.

### P0.9 — The ink workflow can lose a newer draft or submit a duplicate

**Evidence**

- `ink/StylusChecklistOverlay.java:374,672-676,1199-1224,1303-1327,1370-1374`
- `ink/TodoistApiClient.java:65-79,395-409`
- `ink/OcrPipeline.java:472-495`

The submission callback always changes the button to `Sent ✓`, archives the current strokes and deletes the shared active draft file.

This happens even when the report describes queued work.

A late completion from one submission can clear a newer draft saved under the same filename. The original staged submission can also be sent again with fresh request identifiers.

The offline OCR fallback introduces another problem. For ordinary handwriting without sample hints, it produces an `Ink task #...` placeholder with a confidence of `0.72`.

That is a word-count estimate, not handwriting recognition.

**Fix:** Give every draft an immutable revision and every submission a stable operation ID. Archive only the submitted revision. Clear it only after confirmed delivery or verified durable outbox storage. Require correction of unresolved handwriting before submission.

### P0.10 — The Light Ring's passthrough and crash-recovery guarantees are unqualified

**Evidence**

- `engine/LightRingEngine.java:99-110,295-322`
- `engine/DisplayFrontlightController.java:164-177,212-237,319-345`
- `docs/AOSP_BUILD_SERVER_PROMPT.md:331-334`

The Light Ring uses a full-screen `TYPE_APPLICATION_OVERLAY` with `FLAG_NOT_TOUCHABLE`.

Android 12+ imposes additional touch-obscuration restrictions on application overlays. A transparent visual center and `FLAG_NOT_TOUCHABLE` do not independently establish successful touch delivery to the underlying app. [Android 12 untrusted-touch behavior](https://developer.android.com/about/versions/12/behavior-changes-all#untrusted-touch-events)

This is a **device qualification blocker**, not a claim that I observed Zoom failing on DC1.

Separately, the display lease implementation ignores several persistence results and clears the recovery journal after calling a restore function that can return early or partially fail.

**Fix:** Test real Zoom controls under the ring on the target Sol:OS build, including overlapping surfaces and rotation. Retain the lease journal until restoration is verified. Exercise process death, interrupted restoration and manual brightness changes.

### P0.11 — SystemUI can receive a successful response for a command that has not finished

**Evidence**

- `engine/ShimEngineCoordinator.java:49,278-289,814-844`
- `ipc/ContextualSlotProvider.java:268-276`
- `docs/AOSP_BUILD_SERVER_PROMPT.md:160-166`

The coordinator posts work to the main thread and waits up to 250 ms.

On timeout, it stops waiting. The posted operation can still execute afterward.

The provider publishes the returned boolean and constructs an OK response.

The resulting failure mode is a tile that appears inactive while the actual overlay activates later.

**Fix:** Introduce operation IDs and explicit `pending`, `completed`, `failed` and `timed_out` results. Publish authoritative state only following completion. Reject stale operations when their foreground context has changed.

---

## 4. P1 High-Leverage Product & Architecture Improvements

### 4.1 Replace the archetype-first architecture with capability-first execution

This is my most important architectural recommendation.

The current classifier is useful for suggesting recipes. It is insufficient for deciding whether those recipes will work.

`spec/app-archetypes.json:9-20` describes weighted multi-signal classification. The Android implementation instead uses ordered conditionals and string matching at `store/ArchetypeClassifier.java:98-175`.

More importantly, the production fallback path calls the package-only overload.

- `store/ShimRegistryStore.java:168-175,636-638`
- `store/ArchetypeClassifier.java:90-91,182-201`

The PWA is even more constrained. It explicitly adds Word and PDF demonstration profiles at `web/js/store.js:1974-1977`.

I exercised its package-based APIs.

| Package | Classified archetype | Returned contextual slots |
|---|---|---:|
| `com.whatsapp` | Messaging | 0 |
| `notion.id` | Document editor | 0 |
| `com.collabora.libreoffice` | Document editor | 0 |
| `org.readera` | PDF reader | 0 |
| `com.microsoft.teams` | Video meeting | 0 |

The disconnect is visible at `web/js/store.js:661-672,1466-1530`.

A better architecture would look like this.

```text
Current foreground task
        │
        ▼
Available capabilities and user permissions
        │
        ├── Selected text?
        ├── User-shared document?
        ├── Accessible structured content?
        ├── Supported media controls?
        ├── Verified writable destination?
        └── Reliable undo operation?
        │
        ▼
Eligible transformations
        │
        ▼
Rank by app archetype and personal history
        │
        ▼
One or two relevant contextual tools
```

Archetypes should help with ranking. Capability availability should determine eligibility.

A WhatsApp conversation, Word document and Notion database can all support text extraction while requiring completely different write semantics.

### 4.2 Make the four pillars composable around a common artifact

The current `.solshim` vocabulary is ambitious, but the useful abstraction is the object moving between operations.

For a PDF exercise, that object might contain:

```text
Source       Linear Algebra, edition 3, page 142
Selection    Equation and diagram region
Content      Image + optional recognized expression
Confidence   Region verified, expression unverified
Provenance   User-selected document and page
Transform    Cloze question
Destination  Anki deck chosen by user
Receipt      Created card identifier
```

That same artifact should support a view lens, handwritten annotation, a study applet and an output pipe.

At present, these engines reconstruct information separately. The consequences are visible in the PDF and Word failures.

**Build the artifact and its lifecycle before adding another app archetype.**

### 4.3 Narrow the AOSP roadmap to what each privilege tier genuinely enables

| Capability | Realistic implementation boundary |
|---|---|
| Ink notebook, timers, floating tools | Ordinary application and permitted overlays |
| Structured semantic reading | Demand-driven accessibility, supported assist content, or user-shared data |
| PDF extraction | Authorized document access or supported capture with provenance |
| Foreground task lifecycle | OEM integration with explicit task and window state |
| SystemUI presentation | Dedicated native client with asynchronous IPC |
| Docked application margins | WindowManager and task-layout engineering |
| Live chroma remapping | Dedicated compositor integration and device measurements |

The feasibility memo at `docs/universal-io/think-tank/memo-4-adversarial-feasibility.md:26-47` is considerably more realistic than the manifesto's claim at `docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md:219-220`.

Specific cliffs:

- **WebView:** Accessible content can vary substantially by application and rendering structure.
- **Canvas and SurfaceView:** Pixels do not establish document semantics, author identities or stable editable objects.
- **Word:** Color clustering cannot reliably determine revision authorship or distinguish every insertion, deletion, highlight and formatting change.
- **PDF:** A page number alone is insufficient to identify a document across editions or files.
- **SurfaceFlinger:** DC1's grayscale output does not prove that every proposed capture path exposes the required original chroma information.
- **Protected applications:** `FLAG_SECURE` and Android's separate overlay suppression mechanism must be respected. [Android sensitive activity protections](https://developer.android.com/security/fraud-prevention/activities)
- **Privileged permissions:** The AOSP handoff lists `INTERNAL_SYSTEM_WINDOW` at `docs/AOSP_BUILD_SERVER_PROMPT.md:217`, while the APK manifest does not request it. Verify each requested permission against actual signing, partition and framework rules. [AOSP privileged permission allowlisting](https://source.android.com/docs/core/permissions/perms-allowlist)

Play Protect and Play Store distribution also require separate evaluation. Play Protect checks applications from outside Google Play, and Google Play imposes specific accessibility automation restrictions. Neither rejection nor approval is established here. [Play Protect documentation](https://support.google.com/googleplay/answer/2812853?hl=en) · [AccessibilityService policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)

### 4.4 Turn the privacy model into a shared runtime responsibility

`docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md:23-29,68-97` describes a substantially more sophisticated system than the implementation currently demonstrates.

The specification itself also has competing definitions.

| Contract | Representation |
|---|---|
| Trust-model document | Five levels, T0–T4, plus origin integrity |
| JSON schema | Four confidentiality levels at `spec/solshim-v2.schema.json:849-852` |
| Java codec | Rules synthesized from primitive type |
| PWA composer | Rules partly inferred from named app identities |

Consolidate these into a single policy model with independently tested behavior.

Every real operation should carry its source, category, origin, intended destinations, retention, user authorization and reversibility. The resulting disclosure should be generated from those facts.

The trust model's unchecked audit checklist at `docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md:355-364` should become a release gate with attached evidence.

### 4.5 Finish one genuine MicroApplet before expanding the sandbox

Spotify's A–B looper is the best test.

`io/MicroAppletRuntime.java:1248-1266` emits media commands. The installed coordinator bridge at `engine/ShimEngineCoordinator.java:109-130` implements toast and pipe handling, with no equivalent media-seek or tempo handler.

The web implementation updates the simulator's Spotify object at `web/js/io/io-applet-engine.js:1169-1180`.

There is another revealing mismatch. The Word redline review applet declared at `spec/app-archetypes.json:633-653` is outside the four Android presets at `io/MicroAppletRuntime.java:1152-1166`. The generic synthesis fallback ultimately creates a habit counter at lines 1198–1201.

A valid habit counter does not demonstrate a working document review queue.

**Acceptance criterion:** The practice looper must control actual playback, survive track changes, report unsupported operations honestly, and preserve its intended behavior through export and reimport.

### 4.6 Pick one product interaction model now

My recommendation is **Permutation B, simplified further**.

| Permutation | Assessment |
|---|---|
| A — Carousel | Useful baseline. Retains launcher/contextual page ambiguity. `web/js/permutations/perm-a-carousel.js:238,735-755` |
| B — Context Peek | Best daily-use foundation. Currently displays five tools plus Craft. `web/js/permutations/perm-b-context-peek.js:171-182` |
| C — Card Widgets | Strong for learning and richer manipulation. Risks turning QS into another application. `web/js/permutations/perm-c-card-widgets.js:561,883-907` |
| D — Thumb Spine | Worth testing ergonomically on real hardware. Still carries navigation complexity. `web/js/permutations/perm-d-thumb-spine.js:261,325,634-651` |
| E — Ambient Forge | Valuable authoring experiment. Excessive for routine use. `web/js/permutations/perm-e-ambient-forge.js:321,483,557` |

The original team thesis recommended one to four pinned tools at `docs/product-thinking/TEAM_PRODUCT_THESIS.md:19-24`.

Yet the PWA defaults to A at `web/js/store.js:561`, and the AOSP handoff still specifies a three-page interaction at `docs/AOSP_BUILD_SERVER_PROMPT.md:86,106-107`.

I would ship:

- Two relevant actions by default.
- Up to four explicitly pinned tools.
- One quiet Craft entry.
- One expanded interactive card at a time.
- Automatic dismissal of temporary transformations.

The one-card rule already exists in `docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md:60`. Android's conflict resolution currently compares identical shim types at `engine/ShimEngineCoordinator.java:690-704`, allowing different interactive surface types to coexist.

### 4.7 Repair the simulator before using it for founder decisions

Three additional reproducible defects deserve attention.

| Defect | Evidence | Fix |
|---|---|---|
| Calendar ignores requested cutoff | `web/js/io/io-input-engine.js:243-253,744-761` | Apply the actual predicate and preserve event time. Return zero matches when appropriate. |
| Undo erases unrelated work | `web/js/io/io-input-engine.js:734-736,1117-1123` | Record and reverse individual operations using stable record IDs. |
| Later tiles ignore customization overrides | `web/js/store.js:619-622,672-681` | Replace `.map(mergeTileConfig)` with `.map(tile => mergeTileConfig(tile))`. The array index currently becomes `ignoreOverrides`. |

I reproduced the calendar command to move non-urgent events after 10 PM. It moved the 21:15 event and replaced its time with `Thu`.

I subsequently created an Anki card and undid the calendar command. The newly created card disappeared while pipe history still reported a committed operation.

The simulator currently makes incorrect automation feel successful.

### 4.8 Replace the AOSP prose handoff with executable contract tests

The handoff still contains mismatched IPC expectations.

- `docs/AOSP_BUILD_SERVER_PROMPT.md:157-158` documents memory operations including `upsert`, `append_note` and `undo_last`.
- `ipc/ContextualSlotProvider.java:695-722` recognizes `add`, `undo_last_pipe` and `history`.
- `ipc/ContextualSlotContract.java:75` defines a voice transcript extra, but the synthesis path reads the prompt at `ipc/ContextualSlotProvider.java:348`.
- `ipc/ContextualSlotProvider.java:673-689` constructs a fresh applet instance for each call, which does not establish persistent interactive applet state.

Additionally, `shade/ContextualShadeService.java:124-145` falls back to standalone mode on a null restart intent despite the headless keepalive path returning `START_STICKY`.

The SystemUI integration needs versioned request/response fixtures, lifecycle tests, timeout testing and restart testing before it is incorporated into the OS.

For DC1 performance, measure actual frame times and interaction latency. A 120 Hz frame budget is **8.33 ms**. A blanket `<16 ms` target is insufficient evidence of uninterrupted 120 Hz performance.

### 4.9 What I would build next

I would freeze the other workstreams and qualify three experiences.

| Priority | Experience | What it proves |
|---|---|---|
| **1** | Handwrite tasks and diagrams → editable Todoist submission | New input, spatial understanding, durable execution |
| **2** | Select a textbook region → create a cited Anki card across three independent PDF readers | Genuine cross-app generalization |
| **3** | Open a live document or email → grounded decision card → explicitly approved task | Semantic transformation, provenance and cross-app operations |

Keep the Zoom Light Ring as a separately qualified hardware utility.

For the PDF experience, require a fourth reader chosen **after implementation**, with no new package-specific code. For the decision card, use previously unseen material and score factual grounding. For Todoist, test interruptions, retries, duplicate submission and preservation of ink.

These three experiences would tell you more about the viability of this company-level product bet than another hundred recipes.

---

## 5. 3 Sharp Questions Astra 6.3 Would Ask Anjan Directly

### 1. If Quick Settings disappeared tomorrow, would you still want to build this product?

If yes, the strategic asset is a personal transformation layer that understands the relationship between the user's information and their intentions.

Quick Settings is simply one invocation surface.

Would you be willing to discard the original six-slot requirement entirely if selecting something directly inside an application proved dramatically more natural?

### 2. Which promise are you willing to make when someone trusts Daylight with a private document?

A founder reading acquisition terms, a doctor reviewing notes and a student reading a textbook have radically different expectations.

Will Daylight guarantee that sensitive material stays local unless the user deliberately authorizes a specific external action, even when that decision substantially limits AI functionality?

This choice determines the architecture, model strategy, hardware budget, distribution model and ultimately the brand.

### 3. What would convince you that Sol:OS has genuinely made third-party software malleable?

My proposed test is simple.

Give an ordinary Daylight owner an unfamiliar application that no engineer has prepared for. Let them express an improvement in their own words or with their pen. Have them refine it, use it repeatedly, and recover from an incorrect result without engineering intervention.

**Would you make passing that test a prerequisite for calling this a universal platform?**

Because until the system can do that, you have an ambitious collection of contextual tools with a promising architecture.

Once it can, you may have a genuinely different kind of operating system.
