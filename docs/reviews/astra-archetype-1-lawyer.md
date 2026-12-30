> **Model:** ChatGPT Astra 6.3 (`gpt-6.3-astra`, `model_reasoning_effort="high"`, Codex CLI `0.180.0-alpha.5.1`, read-only sandbox)
> **Persona:** Archetype #1 — Skeptical Corporate / Litigation Attorney on Daylight DC1 (`astra-arch-lawyer`)
> **Commit / Target:** `9eab335` (`/Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs`)

# Archetype #1 — The corporate and litigation partner

**My buying decision today — I would buy a DC1 for reading. I would authorize a controlled pilot of Universal App I/O using synthetic matters. I would veto its use on live client matters in its current form.**

The Redline Diff Lens is the first feature here that could persuade me to make Daylight my primary document-review device. The Obligation Pipe is the first feature that would make me call our malpractice carrier.

The distinction comes down to one thing. **Can I establish exactly what the document said, who changed it, what I instructed the system to do, and what actually happened?**

I reviewed all twelve requested files at repository commit `9eab335`, followed the Android and Web integration paths, and executed synthetic tests against the actual JavaScript extractors. I did not test a physical DC1, an enrolled Intune device, or a live Word installation. The Android findings below are source-level findings.

For readable references, these are the principal source paths I cite throughout.

| Reference | Repository file |
|---|---|
| Spec | [spec/app-archetypes.json](spec/app-archetypes.json) |
| Matrix | [docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md](docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md) |
| Infrastructure | [docs/universal-io/07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md](docs/universal-io/07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md) |
| Trust Model | [docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md](docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md) |
| Manifesto | [docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md](docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md) |
| Android View | [ViewTransformEngine.java](android/src/com/daylight/solos/contextual/io/ViewTransformEngine.java) |
| Android Pipe | [CrossAppPipeEngine.java](android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java) |
| Reader | [SemanticScreenReader.java](android/src/com/daylight/solos/contextual/io/SemanticScreenReader.java) |
| Vault | [MemoryVaultStore.java](android/src/com/daylight/solos/contextual/io/MemoryVaultStore.java) |
| Web View | [web/js/io/io-view-engine.js](web/js/io/io-view-engine.js) |
| Web Pipe | [web/js/io/io-output-engine.js](web/js/io/io-output-engine.js) |
| Simulator | [web/js/app-simulator.js](web/js/app-simulator.js) |

---

# 1. What genuinely wins me over on Daylight DC1

## A. The Monochrome Redline Diff Lens could sell me the hardware

**This is the killer feature. Get this right and I will tolerate quite a few other shortcomings.**

At 11:40 p.m., on the fourth turn of an MSA, I am looking for the three words that change the economics of the entire transaction.

Your own `featuredGeneralizedApps[].simulatorSeed` in Spec lines 3031–3084 contains an excellent example.

### §4.2 — Limitation of Liability

| | Proposed language |
|---|---|
| **[OP] − DELETED** | ~~twelve (12) months of fees paid under this Agreement~~ |
| **[OP] + INSERTED** | **thirty-six (36) months of fees paid, uncapped for data-breach claims** |

My concern is the second half of that insertion. The counterparty has changed the multiplier and introduced potentially unlimited exposure for an entire category of claims.

If I see only the multiplier, I have missed the negotiation.

### Why LivePaper makes this particularly interesting

The DC1's 60–120Hz reflective LCD gives you the freedom to scroll, reposition a lens, reveal the original, and move between revisions fluidly. There is no electrophoretic refresh problem to solve. The problem is the loss of information when RGB semantics become monochrome luminance.

Infrastructure lines 166–175 identify `#005A9E` blue and `#C42B1C` red as the canonical collision.

I would qualify the exact numbers. The document says L75 versus L76. Using standard [linearized sRGB relative luminance](https://www.w3.org/WAI/WCAG22/Understanding/relative-luminance.html) and converting back to an 8-bit neutral gray, I calculate approximately 88 versus 103. I have no measured DC1 transfer curve establishing the claimed one-level difference.

The underlying product insight survives that correction. **I should never have to infer the legal meaning of an edit from two shades of gray.**

The Web implementation understands that.

[Web View lines 887–906](web/js/io/io-view-engine.js#L887) implements:

```css
.sol-vlen-del {
  text-decoration: line-through;
  color: var(--dc-ink-secondary, #535353);
}

.sol-vlen-ins {
  text-decoration: underline double;
  text-underline-offset: 2px;
  font-weight: 700;
  color: var(--dc-ink, #1A1A1A);
}
```

`renderRedlineDiffBody()` adds author pills, clause numbers, headings, pending counts, risk labels, and individual Accept/Reject controls.

That is an excellent visual vocabulary. I can distinguish the operation by typography and reserve the author badge for identity.

The Android counterpart, `ViewTransformEngine.formatRedlineSpan()` at lines 1096–1129, already uses real `StrikethroughSpan`, `UnderlineSpan`, and `StyleSpan(Typeface.BOLD)`.

There is genuine implementation here, although Android currently produces a single underline and a bold textual author prefix. The richer double underline and dedicated author pills remain unimplemented there.

**What I would pay for is that visual treatment applied faithfully to my actual Word document, while preserving Word's underlying revision model.**

## B. Voice Margin Comment fits how I already review documents

Spec lines 607–630 define `word_voice_margin_comment`, including:

- `domainGrammar: "legal_editorial_review"`
- `requirePreviewConfirmation: true`
- A specific example involving the §4.2 liability cap.

I would absolutely use this.

I would circle the carve-out and dictate:

> Internal only. Confirm the cyber policy sublimit with risk management. Counter at two times annual fees for data-security claims. Preserve the general twelve-month cap. Do not concede uncapped exposure.

That is the sort of instruction I currently interrupt my reading to type into a separate issues list, dictate to an associate, or put into a private document comment.

The actual [InputModalityEngine.java lines 614–721](android/src/com/daylight/solos/contextual/io/InputModalityEngine.java#L614) has an editable transcript, plan rendering, execution controls, and undo controls.

I like the two-stage interaction. Dictation is fast. Reviewing a proposed instruction before it is applied is essential.

The Word-specific execution path is where this falls apart, which I address below.

## C. Clause → Calendar could prevent consequential mistakes

The strongest example in your own MSA seed is §6.3.

- Original cancellation notice period — 90 days.
- Proposed notice period — 30 days.
- Renewal date — December 15.
- Internal reminder — 45 days before renewal.

Those represent **three different legal or operational facts**. A competent associate keeps them separate.

`word_obligations_pipe` in Spec lines 657–690 explicitly requests `deadlines`, `obligations`, `parties`, and `clause_refs`, with Calendar, Todoist, and Memory Vault destinations.

That is exactly the right starting point for a post-closing obligations register.

There are also sensible mechanisms in the Android Pipe:

- `stagePipe()` validates sensitive sources and allowed destinations.
- `executeStaged()` checks confirmation and refuses incomplete input.
- `extractEntities()` explicitly initializes `attendees` to an empty array.
- `SinkReceipt` distinguishes asynchronous delivery, intent handoff, and local undo scope.

The empty attendee list is particularly important. A counterparty's email should never be able to turn a proposed date into an invitation to everyone on the distribution list.

If this were reliable, I could finish reviewing an agreement and leave behind a verified list of notice obligations, renewal dates, insurance certificates, audit rights, and closing deliverables.

That would save real associate time.

## D. The Email Decision Card addresses a daily source of waste

Spec lines 1161–1180 define `inbox_decision_card` under `inbox_messaging`.

The proposed structure is excellent.

1. What decision is required?
2. What context controls that decision?
3. What response should I consider?

`renderDecisionCardBody()` in Web View lines 1029–1068 gives me editable suggested text, an explicit decision ask, and a separate action to populate a draft.

I especially like the separation between drafting and sending. `bindHostEvents()` at lines 1451–1468 updates the simulated `draftReply` and `composeOpen` fields. It does not automatically transmit the message.

On a 37-message closing thread, I want to know whether lender's counsel has actually released signature pages, whether the client has approved the funds flow, and which conditions remain outstanding.

A trustworthy version of that card would be one of my most-used features.

The existing extraction logic would be one of my least trusted.

## E. The understated features may earn their keep first

The PDF archetype's `pdf_margin_notes`, `anchorByDocumentPage`, and `allowDraw` fields at Spec lines 322–350 are valuable.

I spend hours switching between a contract, its exhibits, an amendment, and an earlier draft. Being able to return immediately to a specific paragraph with my private handwritten note would be useful even without any AI.

Likewise, `ViewTransformEngine.buildPaperMatView()` at lines 1131–1175 implements a draggable mat with a Lift Mat control that changes opacity to `0.18f`.

I like the ability to temporarily conceal interface chrome while preserving immediate access to the underlying document.

I would want the Track Changes state, document version, and save status permanently visible.

---

# 2. Where it breaks or loses my trust on a real $10M MSA

## My procurement assessment

| Capability | Current assessment |
|---|---|
| Monochrome revision typography | **Promising** |
| Live Word revision extraction | **BLOCKED** |
| Correct attribution across counsel | **FAIL** |
| Native Word comments and revision writeback | **BLOCKED** |
| Verified contract deadline extraction | **FAIL** |
| Email decision accuracy | **FAIL** |
| Document-bound PDF citations | **BLOCKED** |
| Intune and managed-profile qualification | **BLOCKED** |
| Matter isolation and confidential persistence | **FAIL** |
| Reliable external delivery and rollback | **FAIL** |

Here is what would happen when I moved beyond the demonstration.

## 2.1. My firm's managed Word environment may eliminate the entire proposition

The Manifesto, §3.2, expressly places Intune-managed legal documents among protected surfaces subject to hard exclusion.

The Trust Model, §3.1, promises enforcement before accessibility traversal, screen capture, input mutation, or pipes.

I support that policy. It creates a serious commercial question about the product's usefulness in my environment.

Microsoft Intune can restrict organizational screen capture, clipboard operations and transfer to unmanaged applications. Android device and profile owners can restrict accessibility services. Applications can separately suppress third-party overlays. These are distinct controls, and `FLAG_SECURE` alone does not establish whether every accessibility or overlay operation is permitted.

See [Microsoft's Android app protection settings](https://learn.microsoft.com/en-us/intune/app-management/protection/ref-settings-android), [Android DevicePolicyManager](https://developer.android.com/reference/android/app/admin/DevicePolicyManager) and [Android's secure-window and overlay guidance](https://developer.android.com/security/fraud-prevention/activities).

### What the repository actually does

`SemanticScreenReader.captureFromAccessibilityTree()` lines 272–322 receives a Boolean `isSecureWindow` from its caller.

`CrossAppPipeEngine.stagePipe()` lines 650–667 does this:

```java
boolean flagSecure = ctx.optBoolean("flagSecure", false);
```

Those checks are worthwhile when the caller supplies authoritative information.

The integration path is much more revealing.

[android/res/xml/accessibility_foreground_observer.xml](android/res/xml/accessibility_foreground_observer.xml) declares:

```xml
android:accessibilityEventTypes="typeWindowStateChanged"
android:canRetrieveWindowContent="false"
```

[ForegroundAppObserverService.java lines 106–135](android/src/com/daylight/solos/contextual/core/ForegroundAppObserverService.java#L106) also clears `FLAG_RETRIEVE_INTERACTIVE_WINDOWS`.

And [ShimEngineCoordinator.java lines 502–510](android/src/com/daylight/solos/contextual/engine/ShimEngineCoordinator.java#L502) constructs the lens input using:

```java
SemanticScreenReader.captureFromSynthetic(
    pkg, false,
    Collections.singletonList(slot.label),
    Collections.emptyList(),
    ...
);
```

**The normal Android lens activation path I inspected supplies the shortcut label and an empty paragraph list.**

I found no production caller of `captureFromAccessibilityTree()` in `android/src`.

That is good evidence against continuous document scraping. It is also decisive evidence that the inspected integration does not deliver live Word document understanding.

Meanwhile, `ViewTransformEngine.activate()` lines 781–818 requires overlay permission and creates a `TYPE_APPLICATION_OVERLAY` window. Its flags do not include `FLAG_SECURE` for the lens itself.

The proposed Tier-B HSV screenshot pipeline and Tier-C `RenderEngine` shader in Infrastructure §3 and Manifesto §4.3 remain architectural proposals in the inspected implementation.

I have neither evidence of an Intune bypass nor evidence of successful managed-document integration. I need proof of compliant operation before procurement.

## 2.2. The lens can manufacture a redline that never existed

**This is the most dangerous document-review defect I found.**

Read [ViewTransformEngine.java lines 378–394](android/src/com/daylight/solos/contextual/io/ViewTransformEngine.java#L378).

When structured revision data is absent, the engine interprets paragraphs beginning with `- ` as opposing-counsel deletions and `+ ` as internal insertions.

Then it does this for ordinary prose:

```java
redlines.add("§" + idx + " [OP] INS:"
    + (trimmed.length() > 120
       ? trimmed.substring(0, 119) + "…"
       : trimmed));
```

Suppose an accessibility snapshot contains an unchanged paragraph:

> Supplier shall maintain cyber liability insurance of not less than $5,000,000.

The projection can represent it as an insertion by opposing counsel.

It invents the revision type, author and section number. It then includes the result in the tracked-edit count.

No language model is required to produce this hallucination.

The function also stops at six revisions. Its output says `tracked edits`, without establishing completeness.

On an 80-page agreement, I need to distinguish all 147 revisions in the document from six visible items and six inferred guesses.

The only acceptable result when revision provenance is absent is **“Revision metadata unavailable. Open Word Review.”**

## 2.3. Your own MSA fixture fails your own Web redline extractor

I tested this directly in Node by passing `featuredGeneralizedApps`' actual Word `simulatorSeed` into `SolOSIOView.extractRedlineDiff()`.

The field contracts disagree.

| Spec MSA seed | Web and Android lens expect |
|---|---|
| `documentTitle` | `docTitle` |
| `section` | `number` and `heading` |
| `deletedText` | `delText` |
| `insertedText` | `insText` |
| `author: "OP"` | A descriptive author containing `opposing` |
| `comment` | No corresponding rendered clause-comment field |

The observed result for the liability clause was effectively:

```json
{
  "id": "c42",
  "number": "§2",
  "heading": "Tracked Revision",
  "delText": "",
  "insText": "",
  "author": "OP",
  "authorTag": "[ED]"
}
```

The extractor also replaced the document title with **Hardware Supply & IP License Agreement — v4.docx**.

The actual MSA was **Series A SaaS MSA — Mutual Redline v4.docx**.

That is reproducible using [Spec lines 3031–3084](spec/app-archetypes.json#L3031) and [Web View lines 421–456](web/js/io/io-view-engine.js#L421).

The normal simulator has a separate, compatible fixture in [web/js/store.js lines 126–165](web/js/store.js#L126). That explains why the polished demonstration can look correct while the canonical schema fails direct integration.

Worse, `renderWord()` in Simulator lines 444–475 wraps **every clause** in the same hardcoded sentence:

> Buyer shall have [deleted wording] [inserted wording] from delivery date.

Including the liability cap and notice provisions.

I cannot qualify a legal drafting product using a simulator that changes the substantive grammar of the contract.

## 2.4. Authorship breaks as soon as the third lawyer joins

A real MSA negotiation often involves:

- My associate.
- Me.
- Our client's general counsel.
- Opposing transactional counsel.
- Their privacy specialist.
- Sometimes the insurer or lender's counsel.

An editing operation and an author's identity are independent facts.

Android View lines 360–365 reduce authorship to:

```java
String tag = authorRaw.toLowerCase().contains("opposing")
    ? "[OP]"
    : (authorRaw.isEmpty() ? "[ED]" : "[AK]");
```

An actual `author: "OP"` from the canonical seed becomes `[AK]` on Android.

Web View lines 439–443 use a different heuristic. They recognize `opposing`, `internal`, `chen`, `anjan`, or `ak`. Everything else becomes `[ED]`.

Microsoft itself explains that [Word's reviewer colors can differ across computers](https://support.microsoft.com/en-gb/word/change-the-track-changes-color). Color cannot establish identity.

Neither projection models linked moves, nested revisions, formatting-only edits, comment threads, responses, resolved comments, or an author's authority to negotiate a particular provision.

Microsoft's [Open XML revision documentation](https://learn.microsoft.com/en-us/office/open-xml/word/how-to-accept-all-revisions-in-a-word-processing-document) illustrates why insertions and deletions alone are insufficient.

Consider this sequence:

1. Opposing counsel moves the damages exclusion into a different paragraph.
2. My associate deletes the word *indirect* inside the moved text.
3. The client's general counsel adds a private instruction about settlement authority.

Flattening that into a deletion and insertion destroys the legal history. Showing that private instruction alongside outward-facing comments creates a separate privilege risk.

## 2.5. When opposing counsel opens the `.docx`, what do they actually see?

**They see the revisions present in the file I sent them. There is no evidence that these lens actions modify that file.**

Web View lines 1532–1545 implement Accept and Reject by updating:

```javascript
api.updateAppData('word', (w) => {
  const found = w.clauses.find((c) => c.id === cid);
  if (found) found.status = nextStatus;
});
```

That changes JavaScript application state.

Android View lines 1008–1022 construct styled `TextView` rows. There is no Word revision acceptance operation there.

The voice path is even more concerning.

| Layer | Actual behavior |
|---|---|
| Spec `word_voice_margin_comment` | Declares a legal grammar and preview |
| [web/js/store.js:839–846](web/js/store.js#L839) | Routes the Word voice domain to `email` |
| [VoiceCommandRouter.java:698–710](android/src/com/daylight/solos/contextual/io/VoiceCommandRouter.java#L698) | Has no Word app resolution, falls back to `generic` |
| [VoiceCommandRouter.java:445–464](android/src/com/daylight/solos/contextual/io/VoiceCommandRouter.java#L445) | Unrecognized instructions become `generic_note` |
| [InputModalityEngine.java:972–986](android/src/com/daylight/solos/contextual/io/InputModalityEngine.java#L972) | Default execution bridge records the preview in `localRollbackJournal` and reports success |

The voice engine can even populate an example transcript after 1.4 seconds when recognition is unavailable, at lines 909–917.

That must never happen in a legal build.

The recognizer uses `EXTRA_PREFER_OFFLINE`, which [Android documents as implementation-dependent](https://developer.android.com/reference/android/speech/RecognizerIntent#EXTRA_PREFER_OFFLINE). That is insufficient evidence for confidential on-device dictation.

The promised `word_redline_triage` applet has a similar problem. [MicroAppletRuntime.createPreset()](android/src/com/daylight/solos/contextual/io/MicroAppletRuntime.java#L1152) contains four presets and no Word triage preset. The coordinator falls through to prompt synthesis, whose generic fallback builds a habit counter.

I would be furious if I spent an hour diligently rejecting revisions, received reassuring confirmations, and subsequently discovered the document still contained every disputed change.

## 2.6. The obligation extractor invents a calendar appointment

This is the clearest malpractice scenario.

Spec lines 657–690 promise contractual obligation extraction. The Matrix's lawyer persona at lines 55–64 promises deadlines, notice periods and full rollback.

Now follow the Android implementation.

### First, the wrong extractor

`CrossAppPipeEngine.PipeSpec.builtinOrNull()` lines 348–359 assigns the document obligation pipe:

```java
"email_schedule_task"
```

`extractEntities()` lines 1035–1092 shares the email workflow.

When supplied with document text but no explicit schedule, it creates:

- A generic focus-block title.
- A default time of `15:00`.
- A default duration of 30 minutes.
- A P1 task due `"Today"`.
- `provenance: "live_source"`.

It never calculates a contractual notice period.

### Second, the actual Android handoff ignores even the staged time

[CrossAppPipeEngine.java lines 1292–1301](android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java#L1292):

```java
long beginMs = System.currentTimeMillis()
        + (30L * 60_000L);
long endMs = beginMs + (durationMin * 60_000L);
```

The Calendar insert intent begins **30 minutes from execution**, regardless of the proposed time.

Even if I explicitly staged 4 p.m. next Thursday, this method does not use it.

It also launches an `ACTION_INSERT` activity requiring a user save. The `cal_...` identifier is locally generated. It is not a verified Calendar provider record ID.

### Third, the ordinary UI route is incomplete

In Android View lines 1065–1071, the Pipe Obligations button takes only the first bullet and emits `pipe_obligations`.

`ShimEngineCoordinator.onLensAction()` lines 523–546 handles `pipe_to_anki` and `pipe_to_todoist`. Other actions fall through to a toast.

The standalone pipe tile supplies package, slot ID and title at lines 376–387. Those fields alone do not satisfy the document extractor's live-content check.

So there are two separate defects. The ordinary UI can stall without source content, and the underlying extractor can fabricate a schedule when given content.

### I tested the Web implementation too

I supplied a synthetic clause containing the words *30 days before December 15*.

`extractFromSimulator()` at Web Pipe lines 598–636 returned:

| Field | Actual output |
|---|---|
| Event | Redline Review: §6.3 Renewal |
| Time | 15:00 |
| Duration | 45m |
| Task due | Today |
| Priority | 1 |

It did not calculate the notice date.

[web/js/store.js lines 887–903](web/js/store.js#L887) additionally hardcodes a review of §4.2 SLA and §7.1 Liability Cap. Web View lines 1548–1571 launch the email pipe with a similarly fixed review task.

**A review appointment is useful. Calling it an extracted contractual deadline is professionally unacceptable.**

A court deadline raises additional problems involving the triggering event, service method, jurisdiction, applicable rules, holidays, extensions and filing cutoff. None of that logic exists in this path.

## 2.7. The Decision Card can tell me an urgent court filing is nonurgent

I ran this exact synthetic input through `extractEmailDecision()` with no demo mode:

```javascript
{
  from: "Casey",
  subject: "TRO",
  body: "File by 5 pm."
}
```

The actual output included:

> No urgent deadline detected; suitable for batched review.

And:

> Optional follow-up or archive after quick skim.

I changed only the sender to `Rachel Jones`.

The result included:

> Session locked for tonight at 8:00 PM on Zoom.

This happens because [Web View lines 366–417](web/js/io/io-view-engine.js#L366) contain hardcoded sender and subject branches, discard sentences shorter than 16 characters, and manufacture filler bullets when fewer than three sentences survive.

The `daylight|livepaper|frame pacing` branch can similarly turn a legal email mentioning Daylight into an engineering approval recommendation.

Android's `buildDecisionCardProjection()` at lines 439–523 takes the first three qualifying sentences of at least 14 characters and generates a generic confirmation-oriented response.

These are precisely the sentences I cannot afford to lose:

- “Do not file.”
- “Deal is off.”
- “Hold funds.”
- “Not approved.”
- “Stay denied.”

There is no demonstrated reconstruction of an Outlook conversation, no binding to the latest message revision, no reliable distinction between quoted history and current instructions, and no source-linked quotation for the proposed decision.

The Manifesto line 239 promises quote anchors and Hold Original. That is the version I need.

## 2.8. An 80-page PDF cannot safely be understood through this snapshot

`SemanticScreenReader.java` lines 39–44 imposes these budgets.

| Limit | Value |
|---|---:|
| Accessibility nodes | 240 |
| Titles | 12 |
| Paragraphs | 24 |
| Characters per item | 420 |
| Action targets | 16 |

These restrictions make sense for responsiveness. They become dangerous when the resulting snapshot is represented as document understanding.

`traverseNode()` lines 324–382 converts `CharSequence` to a plain string, losing rich span metadata. It deduplicates content using `LinkedHashSet` and classifies text using visibility, length, position and clickability.

`sanitizeText()` lines 515–517 truncates long items.

Imagine the first 420 characters establish a liability cap and character 465 begins:

> Notwithstanding the foregoing, the limitations in this Section shall not apply to ...

That is the entire point of the clause.

Infrastructure §§4.2–4.3 propose a much stronger approach using `DocumentRegionExtractor`, SAF document access, local OCR, page coordinates, exact text, prefix matching and `solos://doc-anchor/v1`.

I found no implementation of that extraction and revalidation pipeline in the inspected Android source.

`CrossAppPipeEngine.buildCitation()` lines 1140–1156 merely concatenates supplied title, author, chapter and page.

The PDF implementation has another matter-isolation problem. Spec's `pdf_margin_notes` declares `anchorByDocumentPage: true`, but also uses the fixed `persistKey: "pdf_margin_vault"`. [FloatingDrawerEngine.java lines 88 and 159–178](android/src/com/daylight/solos/contextual/engine/FloatingDrawerEngine.java#L88) loads and saves using the persistence key without deriving a document or page identity there.

In Simulator lines 487–527 and 710–719, changing pages increments `pdf.page` while continuing to render the same equation, theorem and `marginNotes` array.

That demonstration establishes a page counter. It does not establish reliable page-bound legal annotations.

## 2.9. The Memory Vault is a firm-security rejection

The Trust Model §5.4 promises:

- Android Keystore-backed AES-256-GCM.
- App and namespace isolation.
- Taint and integrity metadata.
- Configurable expiration.
- Cryptographic destruction.

The Manifesto §3.4 presents this as a central confidentiality commitment.

Now compare [MemoryVaultStore.java lines 33–56](android/src/com/daylight/solos/contextual/io/MemoryVaultStore.java#L33).

```java
public static final String VAULT_FILENAME =
    "solos_memory_vault_v1.json";

public static final String STORAGE_MODE_PLAINTEXT_PRIVATE_NOBACKUP =
    "plaintext_private_nobackup";
```

`exportVaultJson()` explicitly writes:

```java
root.put("applicationLevelEncrypted", false);
```

`persistToDisk()` lines 800–831 serializes the vault to UTF-8 JSON, writes a temporary file, syncs it and renames it.

I appreciate the honest implementation comments. Android's private application directory, OS file-based encryption, `getNoBackupFilesDir()` and `android:allowBackup="false"` are meaningful protections.

They do not deliver the application's promised cryptographic and matter-isolation model.

### The more serious issue is what gets retained

`MemoryEntry` lines 70–81 contains `sourceApp`, `contactKey`, `tags`, `notes`, and `relatedPackages`.

It lacks a mandatory firm tenant, client, matter, ethical wall, privilege classification, expiration or authorized audience.

`scoreEntry()` lines 679–734 treats package matching partly as a relevance score. A nonempty keyword can return an entry even when its package does not match.

That is an unacceptable foundation for legal recall.

Consider two representations involving the same investment bank, the same individual, and similar acquisition structures. The existence of one engagement may itself be confidential to the other.

Then there is a concrete contamination mechanism.

`CrossAppPipeEngine` lines 335–346 assigns the standard email pipe the fixed memory target `mem_person_rachel`.

`dispatchToMemoryVault()` lines 1323–1334 appends the resulting note to that entry if it exists.

The entry is created by `seedBaselineEntitiesLocked()` at Vault lines 603–622.

I independently staged a synthetic TRO email from Casey through the Web Pipe. Its returned memory target was also `mem_person_rachel`.

That is a demonstrable incorrect association.

### Turning off Memory does not eliminate sensitive history

Android Pipe lines 836–848 record the entire serialized `staged.extractedEntities` in `PipeExecutionRecord`, independently of whether a Memory Vault destination was requested.

`MemoryVaultStore.markRolledBack()` retains `payloadJson` and `rollbackSnapshotJson`.

I tested the parallel Web behavior with a synthetic confidential event title and `saveToMemory: false`.

| State | Calendar events | Todoist tasks | Confidential title present in pipe history |
|---|---:|---:|---|
| After commit | 1 | 1 | **Yes** |
| After undo | 0 | 0 | **Yes** |

The Web test used an in-memory simulator API. `persistVault()` lines 313–319 additionally writes the vault to browser `localStorage` where available, under `solos_memory_vault_v1`.

Android's failed Todoist outbox at Pipe lines 1450–1464 creates a separate plaintext file, `solos_pipe_todoist_outbox.json`.

`MemoryVaultStore.purgeAll()` deletes the vault and temporary file. It does not encompass that separate outbox.

### Why my general counsel cares

ABA Model Rule 1.6(c) requires reasonable efforts to protect information relating to a representation. The analysis is contextual and depends on sensitivity, risk and available safeguards. [ABA Formal Opinion 483](https://www.americanbar.org/content/dam/aba/administrative/professional_responsibility/ethics-opinions/aba-formal-op-483.pdf#page=8) discusses that obligation.

I am not claiming that plaintext application storage automatically violates Rule 1.6 or waives privilege.

I am saying this product creates additional repositories of client information that my firm would have to govern, preserve, search, potentially collect, and review for privilege in discovery.

A subpoena does not automatically defeat privilege. It can still create considerable work identifying and defending protected material. Litigation holds also complicate automatic expiration and indiscriminate deletion. See [Federal Rule 45](https://www.law.cornell.edu/rules/frcp/rule_45) and [Federal Rule 37(e)](https://www.law.cornell.edu/rules/frcp/rule_37).

**Your personal memory feature could create an entirely new collection of firm records outside our document-management system.**

That alone can kill the enterprise sale.

## 2.10. The delivery and undo promises exceed what the adapters can establish

There are some commendably honest implementation details in `CrossAppPipeEngine`.

Todoist API dispatch reports `queued_async`. Calendar reports `intent_launched`. External actions receive `UNDO_SCOPE_LOCAL_RECORD_ONLY`.

Unfortunately, the aggregate status at lines 812–826 can still become `committed` when intent launches or clipboard fallbacks report success.

The problems compound:

- `postTasksToTodoistApi()` checks HTTP status without retaining a confirmed remote task ID for reversal.
- `dispatchToTodoist()` and `dispatchToCalendar()` can fall back to clipboard.
- `copyToClipboard()` marks the clip sensitive, but catches and ignores failures.
- `rollbackPipeExecution()` removes local entries and appended notes without deleting the external Calendar event or Todoist task.

The Trust Model §5.3 describes a materially stronger `PipeAuditLedger` with resource IDs and reverse operations.

The Web version's `commitStaged()` lines 975–1038 mutates simulated Calendar and Todoist arrays. I also reproduced a `committed` result with no application update API supplied.

The visual confirmation sheet deserves scrutiny as well. `ShimEngineCoordinator.showPipeStagingOverlay()` lines 874–884 displays a JSON serialization truncated to 260 characters. The Trust Model promises editable, individually selectable destination rows.

And there is a wonderfully revealing Calendar bug.

`ViewTransformEngine.java` lines 994–1000 changes the button to **Reserved ✓** immediately after emitting `reserve_focus_block`.

The coordinator handles that action through its generic toast fallback.

I would rather have an unavailable button than a reassuring checkmark for an appointment that does not exist.

---

# 3. The five upgrades that would get my firm to buy this

These are in procurement priority order.

## 1. Build a firm-managed, policy-aware legal workspace

**Give my CISO an enforceable answer to where client information can travel.**

Implement the Trust Model's `HardExclusionPolicy` as an authoritative platform service shared by the Reader, View, Input, Vault and Pipe engines.

I would require:

- Integration with applicable Android Enterprise device/profile policy and Microsoft-managed application policies through supported routes.
- Binding every operation to the Android user/profile, managed account, source document, current window and authorized destination.
- Separate decisions for reading text, capturing pixels, displaying overlays, recording audio, persisting data and exporting.
- A default-deny decision when policy or identity cannot be established.
- Immediate teardown on document switch, account switch, lock, work-profile suspension or policy revocation.
- A fully functional restricted mode with approved non-content-reading controls.

When managed Word prohibits capture, show me:

> **Protected firm document**  
> Screen reading and capture unavailable.  
> Approved document integration required.

Do not offer clipboard as an escape hatch. Do not use system privileges to defeat an employer's protection policy.

**Purchase test:** My IT team configures its actual Intune policies and demonstrates both successful permitted workflows and clean refusal of prohibited workflows on enrolled DC1 hardware.

## 2. Integrate with Word's actual document and revision model

**Make monochrome redlining the reason my partners choose Daylight over another tablet.**

Replace the ad hoc `clauses[]` representations in `buildRedlineDiffProjection()` and `extractRedlineDiff()` with one versioned revision schema.

At minimum, I want fields equivalent to:

```json
{
  "documentId": "managed-document-id",
  "documentVersion": "v4",
  "revisionId": "revision-184",
  "operation": "insert",
  "authorId": "verified-reviewer-id",
  "section": "4.2",
  "range": {
    "paragraphId": "p-219",
    "start": 84,
    "end": 118
  },
  "visibility": "external_draft",
  "verification": "document_metadata"
}
```

Use authorized document access or a supported Word-side integration. Where appropriate, read actual OOXML revision and comment structures, including `w:ins`, `w:del`, move ranges, formatting changes and comment references.

[Microsoft's comment implementation documentation](https://learn.microsoft.com/en-us/office/open-xml/word/how-to-insert-a-comment-into-a-word-processing-document) illustrates the range and document-part relationships required for native comments.

The LivePaper display should provide a redundant monochrome vocabulary.

| Operation | DC1 rendering |
|---|---|
| Insert | Bold double underline and `+` |
| Delete | Legible strike and `−` |
| Move | Linked origin/destination markers |
| Format | Distinct gutter symbol |
| Comment | Numbered annotation with audience |
| Author | Verified initials and expandable identity |
| Unknown attribution | Explicit unknown indicator |

Voice comments must have two visibly different destinations.

**Internal attorney work product** and **comment included in outgoing document**.

Require explicit confirmation to convert between them.

For unsupported writeback, offer a clearly labeled private review note. For supported writeback, verify the saved document version and reopen it to confirm the operation.

**Purchase test:** My associate opens the resulting `.docx` in desktop Word on a separate managed computer. The revision count, authors, comments, moved text and accepted/rejected changes match the approved actions. No private notes are present.

## 3. Replace personal memory with matter-isolated, firm-controlled storage

**The default legal workspace should remember nothing about client content unless firm policy authorizes retention.**

Rework `MemoryVaultStore`, its `PipeExecutionRecord`, drawer persistence, Web caches and Todoist outbox together.

I want:

- Per-tenant and per-matter encryption keys protected by Android Keystore, hardware-backed where supported.
- Authenticated encryption for records, temporary files, queues and relevant backups.
- Explicit access checks before retrieval, independently of relevance scoring.
- Mandatory matter identity and ethical-wall enforcement.
- No cross-matter search based merely on an email address or common contact.
- Content-free audit receipts by default.
- Firm-configurable retention, preservation holds, controlled collection and authorized cryptographic deletion.
- Verified removal of confidential derived data, including failed deliveries and rollback records.

Delete all production seed entities such as `mem_person_rachel`.

The UI should continuously show which matter owns a note.

> **Matter 2417 · Project Cedar · Internal legal team**  
> Private note · Excluded from outgoing document

**Purchase test:** Give two separate matters identical contact names and overlapping document language. Neither can retrieve the other's content, including through search, history, undo, diagnostics or failed-delivery queues.

## 4. Make every legal assertion independently verifiable

**Give me an evidence-linked reading and correspondence tool. Never manufacture completeness.**

Implement the dual anchoring proposed in Infrastructure §4.3, with authorization and encryption appropriate for confidential documents.

For every extracted proposition, retain or securely resolve:

- Document identity and version.
- Native page and displayed page.
- Section, paragraph and bounding rectangle.
- Exact quotation and surrounding context.
- Extraction method and coverage.
- Whether the language is deleted, proposed, accepted or operative.

When I hold a statement, show me the original.

For the MSA example, I want:

> **§4.2 · Proposed change · Opposing counsel**  
> General cap increased from twelve to thirty-six months.  
> Data-breach claims expressly excluded from the cap.  
> **View exact wording · Page 17 · Revision 184**

If OCR cannot distinguish `12` from `72`, show the image and refuse to populate the number.

For Outlook, replace the Rachel and Daylight branches with message-bound extraction. Preserve short negations. Identify the sender and timestamp of each instruction. Separate quoted earlier correspondence from the latest controlling message.

Remove the three-bullet minimum. One verified sentence is preferable to two invented ones.

**Purchase test:** Evaluate against a synthetic legal corpus containing negative instructions, rescinded approvals, ambiguous defined terms, cross-references, scanned exhibits and deliberately truncated clauses. Any unsupported material assertion blocks release.

## 5. Turn the Obligation Pipe into a supervised docketing workflow

**I want a deadline register my docketing clerk can reconcile.**

Replace `email_schedule_task` for documents with a dedicated `redline_obligations` extractor, as Infrastructure line 411 already recommends.

The schema should distinguish:

| Field | Example |
|---|---|
| Obligation | Deliver nonrenewal notice |
| Responsible party | Customer |
| Trigger | Renewal Date |
| Trigger date | December 15, 2027, assuming confirmed |
| Calculation | 30 calendar days before renewal |
| Contractual deadline | November 15, 2027, subject to verified counting rules |
| Internal reminder | October 31, 2027 |
| Delivery requirement | Verify against notices clause |
| Source | Executed MSA §6.3 and applicable definitions |
| Status | Pending attorney verification |

The example uses an illustrative year because the repository fixture supplies no year. The actual system must request or obtain that missing fact.

A proposed redline must never silently become an effective contractual obligation.

Court deadlines should have a separate workflow with validated jurisdiction-specific calendaring rules and firm docketing approval.

Then fix the adapters:

- Replace relative `now + 30 minutes` behavior with verified absolute dates and time zones.
- Support firm-approved Exchange/Outlook and docketing destinations.
- Require explicit approval for each material deadline.
- Read back the created resource and verify its account, date and reminder.
- Preserve remote resource IDs and stable idempotency identifiers.
- Display separate `Draft`, `Awaiting save`, `Queued`, `Confirmed`, `Failed` and `Reversed` states.

Todoist may be an acceptable personal follow-up destination under a firm's policy. I would not make it the authoritative docket.

**Purchase test:** Interrupt connectivity halfway through a multi-destination submission. Restart the DC1. Reconcile every intended deadline without duplicates, lost entries, unintended attendees or false confirmations.

---

# 4. Two questions I would ask Anjan

### 1. Will you demonstrate the entire product on a DC1 enrolled in my firm's actual Intune environment, with screen capture, unmanaged clipboard transfer and unauthorized accessibility access disabled, and show me exactly which legal workflows remain functional?

I am buying the capabilities that survive my firm's security configuration. Those are the capabilities on which I will calculate the hardware's return on investment.

### 2. When your product tells me that I rejected an uncapped indemnity provision and calendared a termination deadline, what independently verifiable evidence can you give me that the outgoing Word file and my firm's authoritative calendar actually reflect those instructions?

I want the reopened document, revision identity, source clause, approved calculation, confirmed calendar record and matter-specific audit receipt.

---

**My bottom line, Anjan.**

You have identified a genuinely distinctive legal product inside Universal App I/O.

I already own devices that can summarize email. I already have software that can create tasks. I have very few good ways to spend six uninterrupted hours reviewing dense, multiparty redlines on a reflective monochrome display.

Build me the world's best **secure, source-verifiable monochrome contract review desk**.

Start with the redline lens, native document fidelity and private margin notes. Earn the right to handle deadlines and correspondence afterward.

If you deliver that, I can walk into a technology committee meeting and make a credible case for buying a fleet of DC1s.
