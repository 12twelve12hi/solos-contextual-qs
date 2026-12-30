> **Reviewer:** ChatGPT Astra 6.3 (`gpt-6.3-astra`, `model_reasoning_effort=high`, Codex CLI `--sandbox read-only`)
> **Archetype #2:** Exhausted Med / STEM Grad Student Studying for Boards on Daylight DC1 (`astra-arch-student`)
> **Scope & Date:** Full verbatim source-level evaluation of V2 Contextual QS & Universal I/O (`solos-contextual-qs`) — 2026-12-30

# Archetype #2 — The exhausted med student

It's 11:47 p.m. I've done 312 Anki reviews, missed 14 questions on my last UWorld block, and I'm staring at a brachial plexus diagram that I've apparently learned and forgotten four separate times.

I have another 80 cards to make before bed.

**Anjan, if you can let me circle something in a textbook, turn it into a genuinely good flashcard, and get back to the exact paragraph I was reading without breaking concentration, I will evangelize this device to my entire medical school.**

That's the product I see underneath V2. It's also the product that the current implementation doesn't quite deliver.

I read all 14 requested files, traced the Android integration paths, and ran synthetic study examples against the JavaScript engines. This is a source-level evaluation with working simulator checks. I haven't validated these workflows on physical DC1 hardware or against a live AnkiDroid collection.

---

# 1. What Genuinely Accelerates Studying on DC1

## 1.1. PDF → Anki is the reason I would buy this

**Potential value: 10/10.**

My existing workflow for making an anatomy card is ridiculous.

1. Find the diagram in Xodo.
2. Screenshot it.
3. Crop it.
4. Switch to AnkiDroid.
5. Create a note and attach the image.
6. Mask the relevant structures.
7. Remember which textbook and page it came from.
8. Return to Xodo and recover my train of thought.

Multiply that by every useful figure in a 900-page textbook.

You understand this problem remarkably well in [`00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md`, lines 42–51](docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md#L42).

The `pdf_textbook_reader` archetype in [`app-archetypes.json`, lines 113–318](spec/app-archetypes.json#L113) explicitly covers Xodo, ReadEra, Librera, VitalSource and Kindle. Its `pdf_region_to_anki` configuration has exactly the right intentions.

- `captureMode: "spatial_region_crop"`
- `cardFormat: "cloze_with_region_crop"`
- `includePageCitation: true`
- Anki and Memory Vault destinations

And then I found the genuinely exciting part in [`07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md`, lines 319–349](docs/universal-io/07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md#L319).

The proposed `solos://doc-anchor/v1` URI preserves document identity, page, spatial rectangle, quoted text and surrounding context.

**This might be more valuable than the flashcard generation itself.**

When I fail a card three weeks later, I rarely need another isolated explanation. I need the paragraph immediately above the diagram that explained why everything connects.

Imagine tapping a tiny `Gray's Anatomy · p.197 ↗` underneath my failed card and landing on the exact figure, briefly outlined in black.

That's a serious learning advantage.

The specification is excellent. The missing implementation is my biggest concern below.

## 1.2. The Anki hesitation sparkline understands something important about studying

I can get a card right and still be dangerously shaky on it.

If I retrieve an answer in two seconds, great. If I spend 13 seconds mentally reconstructing an entire pathway before eventually getting it right, I want to revisit that pathway.

[`03-MICRO-APPLET-SANDBOX.md`, §6.2](docs/universal-io/03-MICRO-APPLET-SANDBOX.md#L199) proposes exactly that distinction through `anki_hesitation_coach`.

I like the combination of:

- Last ten retrieval times.
- A dashed eight-second threshold.
- High-contrast dots for unusually slow answers.
- A mnemonic intervention.
- An EMR scratchpad before revealing the answer.

The `flashcard_spaced_rep` defaults even specify `clearOnNextCard: true` for `srs_ink_recall_pad`. See [`app-archetypes.json`, lines 1987–2034](spec/app-archetypes.json#L1987).

That's beautiful for organic chemistry, metabolic pathways and calculations. Let me reconstruct something with my hand before revealing it.

The DC1 has a real hardware advantage here. I can write, erase and scroll continuously on the reflective LivePaper LCD. There's no E-Ink refresh cycle to design around.

**I would use a tiny, quiet retrieval graph every single day, provided I could trust its measurements.**

## 1.3. Somebody actually thought about UWorld

I noticed this immediately.

[`CrossAppPipeEngine.java`, lines 147–153](android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java#L147) explicitly mentions `com.uworld.qbank` when explaining why banking exclusions use segment-bounded matching.

The same consideration exists in [`io-output-engine.js`, lines 84–88](web/js/io/io-output-engine.js#L84).

I ran the actual JavaScript check.

```js
isSourcePackageBlocked("com.uworld.qbank")
// false
```

Thank you. I would have been unbelievably annoyed if the OS interpreted my question bank as a financial institution.

However, I also tested the archetype resolver using the repository's actual JSON.

| Package | Resolved archetype |
|---|---|
| `com.xodo.pdf.reader` | `pdf_textbook_reader` |
| `com.amazon.kindle` | `pdf_textbook_reader` |
| `com.ichi2.anki` | `flashcard_spaced_rep` |
| `com.uworld.qbank` | `web_longform_browser` |

The Android classifier has the same generic fallback in [`ArchetypeClassifier.java`, lines 147–175](android/src/com/daylight/solos/contextual/store/ArchetypeClassifier.java#L147).

You've cleared an important prerequisite. My actual exam-block workflow is still missing.

## 1.4. Kindle Concept Map could make reading substantially less passive

The interaction in [`io-view-engine.js`, lines 1146–1202](web/js/io/io-view-engine.js#L1146) is genuinely appealing.

Tap a node, inspect its key claim, then pipe that claim into Anki.

I would love to finish a chapter and see something like this.

```text
              RENAL PHYSIOLOGY
                      │
         ┌────────────┴────────────┐
    Filtration                 Reabsorption
         │                         │
   Pressure gradients        Transport mechanisms
         │                         │
         └────── Clinical cases ───┘
```

Then I could tap a relationship I don't understand, revisit the source, or generate a question about it.

The combination of `concept_map`, `kindle_to_anki` and a persistent book-specific memory is genuinely compelling.

For technical reading, I want to leave a chapter with a mental model I can reconstruct tomorrow.

## 1.5. The handwritten diagram implementation deserves more attention

This was my favorite actual engineering discovery.

[`StrokeClassifier.java`, lines 148–218](android/src/com/daylight/solos/contextual/ink/StrokeClassifier.java#L148) uses several sensible geometric heuristics.

- Wide straight strokes exceeding `2.15 × rowH` can become structural axes.
- Protected handwriting rows raise the tall-stroke threshold from `1.30 × rowH` to `1.65 × rowH`.
- Multi-stroke boxes, closed shapes and diagonal connectors seed diagram clusters.
- Isolated right-margin sketches receive special treatment.

Then [`SpatialDiagramMatcher.java`, lines 234–307](android/src/com/daylight/solos/contextual/ink/SpatialDiagramMatcher.java#L234) scores which handwritten task belongs to which diagram.

For right-margin sketches, it combines top alignment, center alignment and horizontal distance. For diagrams between two tasks, it favors the preceding task when appropriately indented.

That means I could theoretically write:

```text
□ Relearn brachial plexus       C5 ──╲
                                C6 ───┤
                                C7 ───┼── …
□ Review forearm muscles        C8 ───┤
                                T1 ──╱
```

And keep my sketch attached to the relevant study item.

[`StylusChecklistOverlay.java`, lines 1725–1811](android/src/com/daylight/solos/contextual/ink/StylusChecklistOverlay.java#L1725) also handles the practical Wacom details I care about, including palm rejection, barrel-button erasing, historical motion samples and pressure.

The manual diagram reassignment and Task ↔ Diagram correction controls are particularly thoughtful.

**You have the beginnings of an intelligent handwritten study notebook buried inside a Todoist feature.**

Please take that seriously.

---

# 2. Where It Breaks or Adds Friction During a 4-Hour Cram Session

## 2.1. The flagship PDF crop workflow currently falls apart at the first step

This is the biggest discrepancy between the product vision and the code.

The middleware matrix describes three extraction layers for opaque PDF canvases in [§6.2](docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md#L206).

1. Accessibility-tree extraction.
2. SAF document and page resolution.
3. Stylus-bounded pixel capture with local OCR/LaTeX.

That's the architecture I need.

Here's what I actually found.

| Step | What the current code does |
|---|---|
| Tap Crop → Anki | `ShimEngineCoordinator` supplies the package, slot ID and title to the pipe. |
| Capture the selected figure | The spatial lasso operates on selectable list items and default example rows. |
| Extract diagram content | `extractEntities()` expects existing text, a highlight, equation, theorem or supplied card front. |
| Receive only a bitmap | The Android extractor returns `awaiting_user_input` without recognized text or a supplied front. |
| Create a backlink | The card contains a citation string. I found no implemented `solos://doc-anchor/v1` resolver in the Android or web source. |
| Send to AnkiDroid | A `text/plain` sharing intent opens an external compose flow. |

Sources:

- [`ShimEngineCoordinator.java`, lines 376–392](android/src/com/daylight/solos/contextual/engine/ShimEngineCoordinator.java#L376)
- [`InputModalityEngine.java`, lines 255–256, 309–311 and 353–358](android/src/com/daylight/solos/contextual/io/InputModalityEngine.java#L255)
- [`CrossAppPipeEngine.java`, lines 903–961 and 1189–1223](android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java#L903)

This matters enormously. A PDF rendered through MuPDF, Skia or a `SurfaceView` may expose almost nothing useful through accessibility.

Recognizing that I'm inside Xodo doesn't give you the pixels of the diagram I'm pointing at.

And VitalSource or another protected reader may restrict capture altogether. Respect those restrictions. Give me a manual, source-linked note when extraction is unavailable.

**I need the product to tell me honestly when it can't see the page.**

## 2.2. Your current Cloze generator would make me actively worse at studying

I tested `pdf_region_to_anki` with this synthetic anatomy sentence.

> The posterior cord gives rise to the axillary and radial nerves.

The actual JavaScript output was:

> The posterior cord **{{c1::gives rise to}}** the axillary and radial nerves.

The hint was:

> eigenvalue theorem

I'm laughing, but I'm also dying inside.

The information I wanted to retrieve was sitting there completely visible.

Both [`CrossAppPipeEngine.java`, lines 1505–1535](android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java#L1505) and [`io-output-engine.js`, lines 391–415](web/js/io/io-output-engine.js#L391) implement `buildClozeDeletion()` using a handful of predefined phrases such as `calm computing` and `attention residue`, followed by positional word selection.

I also supplied a synthetic crop URI and document anchor without source text to the web engine.

It generated an eigenvalue equation and cited my fictional neuroanatomy textbook.

That's coming from the simulator defaults in [`io-output-engine.js`, lines 527–543](web/js/io/io-output-engine.js#L527).

I understand these are demonstration fixtures. They expose exactly why the demo's apparent success cannot be used to judge extraction quality.

**A bad flashcard is worse than an unmade flashcard. I will spend weeks rehearsing whatever mistake gets through.**

## 2.3. Math, chemistry and medical diagrams are exceptionally unforgiving

Look at how little has to change to corrupt a technical card.

| Original | Possible transcription error |
|---|---|
| `10⁻³` | `10³` |
| `Ca²⁺` | `Ca2` |
| `α₁` | `a1` |
| `∂` | `d` |
| `≤` | `<` |
| Dashed stereochemical bond | Ordinary solid bond |

An OCR system can get almost every character correct and still destroy the meaning of the question.

And grayscale introduces its own problems.

A textbook might distinguish arteries and veins through hue, or distinguish pathways using blue, green and red lines of nearly identical luminance. Under the amber frontlight, I still have an 8-bit grayscale image. The missing color distinctions don't magically return.

I love the proposed `[DEF]`, `[TRAP]` and `[PROOF]` pattern remapping in [`00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md`, lines 195–202](docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md#L195).

But I need the same rigor applied to:

- Fine anatomical leader lines.
- Histology contrast.
- Chemical wedges and dashed bonds.
- Superscripts and subscripts.
- Overlapping graph traces.

The proposed adaptive leveling in the infrastructure document is promising. Aggressive whitening could also erase faint structures in scanned images.

Keep the original crop available. Always.

## 2.4. Where is Image Occlusion?

I mean the actual masking interface.

I have a Krebs cycle diagram. I want to hide six enzyme labels and create six independently reviewable cards.

My ideal workflow is:

```text
Circle figure
      ↓
Tap six labels
      ↓
[ Hide one ] [ Hide all ]
      ↓
Create 6 cards
      ↓
Continue reading
```

The infrastructure spec describes tapping one to three labels to place masks. The V2 schema even recognizes `image_occlusion_card`.

But the implemented web staging sheet in [`io-output-engine.js`, lines 1463–1488](web/js/io/io-output-engine.js#L1463) gives me:

- Cloze front
- Hint
- Target deck
- Source citation
- Card back

Where is the image editor? Where are mask coordinates, mask groups, resize handles, sibling generation and hide-one-guess-one behavior?

The Android `dispatchToAnki()` path sends text. It doesn't attach the cropped image or transmit masks.

And the PNG generation in `SpatialDiagramMatcher.renderDiagramPng()` redraws my own pen strokes on a fresh background, with a maximum dimension of 960 pixels. It cannot substitute for textbook figure extraction.

**Image Occlusion is a core purchase criterion for anatomy-heavy students. Right now, it's a specification.**

## 2.5. The Anki Leech Coach has a measurement problem

I ran the actual `reduceAction()` implementation in [`io-applet-engine.js`, lines 375–405](web/js/io/io-applet-engine.js#L375).

I simulated spending 11 seconds recalling a card, logging the reveal, reading its answer for two seconds and advancing.

| Action | Last recorded values |
|---|---|
| Log Reveal | `… 8.7, 11` |
| Read answer for two seconds | `… 8.7, 11` |
| Next Card | `… 11, 2` |

**One card produced two retrieval measurements.**

Both `log_reveal` and `next_card` append to history and reset `currentSec`.

The Android preset duplicates this behavior in [`MicroAppletRuntime.java`, lines 1320–1341](android/src/com/daylight/solos/contextual/io/MicroAppletRuntime.java#L1320).

There are several additional problems.

- Android initializes the timer at four seconds. Web initializes it at five.
- Both start with ten synthetic historical measurements.
- `leechesFixed` starts at one and increments when I request a mnemonic.
- Android's preset mnemonic is hardcoded around the DC1's `1184×1584` display geometry.
- The Android coordinator's bridge handler doesn't implement `anki.next_card` or `anki.synthesize_mnemonic`.

See [`MicroAppletRuntime.java`, lines 1280–1348](android/src/com/daylight/solos/contextual/io/MicroAppletRuntime.java#L1280), [`io-applet-engine.js`, lines 1183–1205](web/js/io/io-applet-engine.js#L1183) and [`ShimEngineCoordinator.java`, lines 121–153](android/src/com/daylight/solos/contextual/engine/ShimEngineCoordinator.java#L121).

Even with perfect measurement, eight seconds is an extremely blunt threshold.

Eight seconds on a simple vocabulary card worries me. Eight seconds on a multistep calculation might be excellent. Sometimes I'm slowly recalling something because I'm deliberately drawing it.

Please don't train me to rush through material just to make a sparkline look pretty.

## 2.6. The Kindle concept map currently creates the illusion of comprehension

I passed `extractKindleConceptMap()` a synthetic Kindle book titled *Renal Physiology*, page 233, with a highlight about salt and water balance.

The actual returned nodes were:

- Timeless Pattern
- Quiet Affordances
- Contextual Shims
- Dissolved OS

They're predefined in [`io-view-engine.js`, lines 515–565](web/js/io/io-view-engine.js#L515). The PDF path similarly contains a predefined eigenvalue graph.

The Android implementation has a more general heuristic. [`ViewTransformEngine.java`, lines 635–666](android/src/com/daylight/solos/contextual/io/ViewTransformEngine.java#L635) takes up to three paragraphs, derives labels from their first three words and assigns `supports` relationships.

The coordinator also constructs a synthetic snapshot from the slot label in the current lens activation path.

For medical studying, relationships matter more than the nouns themselves. *Inhibits*, *causes*, *compensates for*, *is contraindicated with* and *is an exception to* are fundamentally different relationships.

I need every edge in that graph to earn its existence through a passage I can inspect.

## 2.7. You're making me operate the middleware

I have enormous respect for how much flexibility is in [`customize-modal.js`](web/js/customize-modal.js).

I also have absolutely no desire to think about it at hour nine.

The customizer exposes:

- Swap Shortcut
- Ask AI (4 Pillars)
- Tune & Place
- Draw on Glass
- Spatial bounds
- Locked knobs
- Refinement chips
- Data-flow previews

See [lines 1224–1280](web/js/customize-modal.js#L1224) and [1713–1734](web/js/customize-modal.js#L1713).

I want to think in verbs.

**Make card. Hide labels. Explain. Scribble. Resume.**

There's also a very concrete speed problem.

The web pipe has a hardcoded **720 ms delay** before `commitStaged()` in [`io-output-engine.js`, lines 1880–1899](web/js/io/io-output-engine.js#L1880).

Across 80 individual cards, that alone is **57.6 seconds of programmed waiting**.

Every additional ten seconds of interaction per card costs me another thirteen minutes and twenty seconds.

The Android side is potentially worse. Its current staging overlay renders a JSON preview truncated to 260 characters and presents `Confirm & Send`, followed by external app confirmation when the Anki intent opens.

See [`ShimEngineCoordinator.java`, lines 874–921](android/src/com/daylight/solos/contextual/engine/ShimEngineCoordinator.java#L874).

The web simulator inserts a card into its own array and increments the due count. The native adapter reports `intent_launched` with external confirmation pending. [`04-NEW-OUTPUT-CROSS-APP-PIPES.md`, lines 38–74](docs/universal-io/04-NEW-OUTPUT-CROSS-APP-PIPES.md#L38) documents the distinction.

I need to know whether the card actually exists in my chosen deck.

## 2.8. Your ink intelligence still thinks in tasks

The classification is clever. The semantics are extremely limited.

A long fraction bar could look like a structural axis. Two chemical rings could look like a flowchart. A large summation sign could become a diagram seed.

`SpatialDiagramMatcher.findClosestTaskIndex()` always chooses the lowest-scoring available task, without a maximum acceptable distance.

I tested its web counterpart with a drawing over 900 pixels below the only task. It still assigned the drawing to that task.

And [`ink-checklist-modal.js`, lines 1591–1642](web/js/ink-checklist-modal.js#L1591) falls back to labels such as `Ink task #1 (3 words)` for freehand input without sample hints. Its primary dispatch path is [`dispatchTasksToTodoist()`](web/js/ink-checklist-modal.js#L1937).

Android's local OCR fallback behaves similarly in [`OcrPipeline.java`, lines 470–496](android/src/com/daylight/solos/contextual/ink/OcrPipeline.java#L470).

If I draw the entire urea cycle, I want to rehearse that drawing, compare my attempt against the original and preserve my mistakes.

I don't want an editable Todoist task called “Ink diagram note.”

---

# 3. Top 5 Concrete Product & Middleware Upgrades

These are ranked in the order I would want you to build them.

## #1 — Build a real, source-preserving textbook capture engine

**Modules:** `pdf_textbook_reader`, `InputModalityEngine`, `SemanticScreenReader`, `CrossAppPipeEngine`.

Implement the proposed `DocumentRegionExtractor` as a shared service.

Every capture should produce a durable object along these lines:

```json
{
  "regionKind": "DIAGRAM_OR_FIGURE",
  "originalCropUri": "content://...",
  "enhancedCropUri": "content://...",
  "documentId": "book_83af",
  "page": 197,
  "rect": [0.14, 0.28, 0.72, 0.31],
  "recognizedText": null,
  "latex": null,
  "confidence": null,
  "docAnchorUri": "solos://doc-anchor/v1?doc=book_83af&page=197"
}
```

Make three decisions independently.

- Can I capture the region with permission?
- Can I accurately transcribe it?
- Can I reliably return to it?

A valid image should remain usable when OCR fails. A protected surface should offer a manual note or permitted reference workflow.

Implement and test the anchor resolver across readers, zoom levels, rotations and reopened documents.

**My acceptance test:** I make a card tonight, fail it next Thursday, tap its source and land back on the correct figure.

## #2 — Make Image Occlusion a first-class Wacom interaction

**Modules:** `pdf_region_to_anki`, `SpatialDiagramMatcher`, `StylusChecklistOverlay`, `io-output-engine.js`, `CrossAppPipeEngine.dispatchToAnki()`.

Give me a native mask editor that appears immediately after circling a figure.

```text
┌────────────────────────────────────┐
│ Brachial plexus          6 masks   │
│                                    │
│    C5 ──────── [ 1 ]               │
│    C6 ───┬──── [ 2 ]               │
│    C7 ───┼──── [ 3 ] ─── [ 4 ]     │
│    C8 ───┤                         │
│    T1 ───┴──── [ 5 ] ─── [ 6 ]     │
│                                    │
│ Hide one ●      Hide all ○         │
│ Deck · Anatomy / Upper Limb        │
│                                    │
│ Undo         [ Create 6 cards ]    │
└────────────────────────────────────┘
```

- Tap a detected label to mask it.
- Drag the stylus to manually mask anything.
- Barrel-button erase a mask.
- Keep the previous deck and note type.
- Store one source image with multiple mask definitions.
- Support an Anki-compatible note and media integration with verified creation receipts.

For text cards, let me underline precisely what I want hidden. My pen already communicates the answer span.

**My acceptance test:** Six independently reviewable cards from a diagram in under 15 seconds, including confirmation. That's a proposed product target, not a measured result.

## #3 — Give UWorld its own Exam Block archetype

**Modules:** `app-archetypes.json`, `ArchetypeClassifier.java`, `MicroAppletRuntime`, `io-applet-engine.js`, `srs_leeches_to_study_sheet`.

Add `exam_qbank` with two dramatically different states.

| During a timed block | During post-block review |
|---|---|
| Minimal pace indicator | Missed-concept notebook |
| Optional blank scratchpad | My reasoning versus correct reasoning |
| Quiet elapsed-time display | Knowledge gap / reasoning error / misread |
| No answers or unsolicited coaching | Create personal recall cards |
| No automatic question extraction | Export my own synthesis to Obsidian |

Respect protected content and app restrictions. I can enter my own observations where source extraction is unavailable.

What I desperately want at the end of a block is a diagnosis of my studying.

```text
40 QUESTIONS · 14 MISSED

6  Knowledge gaps
4  Misread the question
3  Changed a correct answer
1  Ran out of time

Tonight
□ Reconstruct two weak pathways
□ Review three recurring distinctions
□ Make eight targeted cards
```

I would use this for every practice block.

Law students could use the same structure for bar-prep questions. Engineering students could use it for timed problem sets.

## #4 — Replace the fixed leech alert with an actual retrieval coach

**Modules:** `anki_hesitation_coach`, `MicroAppletRuntime.buildAnkiHesitationCoach()`, `io-applet-engine.js`, `srs_ink_recall_pad`.

Build the measurement around an explicit card lifecycle.

```text
CARD_SHOWN
    ↓
RECALL_STARTED
    ↓
ANSWER_REVEALED  ← record latency once
    ↓
GRADED
    ↓
NEXT_CARD
```

Use a supported review integration where available. Provide a clearly labeled manual mode otherwise.

Track:

- One latency per card.
- Actual grading outcome.
- Repeated difficulty across sessions.
- Card type and approximate complexity.
- Time spent writing versus staring.
- Whether I improve after an intervention.

Use my historical baseline for comparable cards. Treat an isolated slow response as a weak signal.

Move the coaching intervention to the end of my review block unless I explicitly summon it.

I would much rather see this:

> **You hesitated on four cards involving the same pathway.**  
> Reconstruct it once from memory?

Than a giant `SLOW CARD / LEECH (>8s)` appearing while I'm still thinking.

## #5 — Ship one opinionated Study Mode with a persistent capture tray

**Modules:** `customize-modal.js`, `io-view-engine.js`, `ink-checklist-modal.js`, `CrossAppPipeEngine`, Memory Vault.

Give me six stable contextual actions when I'm studying.

| | |
|---|---|
| **Crop → Card** | **Hide Labels** |
| **Recall Pad** | **Explain Selection** |
| **Margin Note** | **Review Tray · 12** |

Keep the underlying configurability for people who want it.

My everyday interaction should be absurdly simple.

1. Circle or underline something.
2. See an immediate preview.
3. Add it to a local review tray.
4. Continue reading.
5. Review and explicitly commit the batch when I'm ready.

Preserve local drafts, deduplicate captures, flag uncertain extractions and distinguish successfully created cards from pending external confirmations.

Every captured item should remember its source. Every generated concept-map relationship should link to supporting text. Every handwritten sketch should have a destination beyond task management.

**The killer feature is being able to read for 45 uninterrupted minutes and come out with 20 useful, reviewable learning artifacts.**

---

# 4. Two Sharp Questions for Anjan

### 1. Are you willing to make the textbook-to-Anki workflow so good that you would delay ten other contextual features to finish it?

Because I think you're dangerously close to building an extraordinary general-purpose middleware platform while leaving the single workflow that could sell thousands of devices unfinished.

I'd happily give up most of the AI customization studio tomorrow for reliable figure capture, six-label occlusion, genuine AnkiDroid integration and working source backlinks.

Would you make that trade?

### 2. What is Daylight ultimately optimizing for in the serious student market — comfortable hours spent studying, or material genuinely retained per hour?

My eyes already love the DC1.

The harder question is whether, after four weeks of studying on it, I can demonstrate that I remember more, repeatedly miss fewer concepts, and spend substantially less time administering my study materials.

Would you put the DC1 in the hands of 30 medical students during dedicated exam preparation and measure those outcomes against their existing workflows, even if the results force you to rethink the product?

---

**My verdict as a student**

The hardware gets me through ten-hour study days. The software could give me some of those hours back.

You already have promising ingredients in the spatial ink classifier, diagram attachments, bounded applets, cross-app staging and document-anchor architecture.

Finish the learning loop.

**Let me read something, struggle with it, draw it, turn it into a card, forget it, and find my way back to the exact place where I first understood it.**

That's the Daylight I'd tell every exhausted person in my cohort to buy.
