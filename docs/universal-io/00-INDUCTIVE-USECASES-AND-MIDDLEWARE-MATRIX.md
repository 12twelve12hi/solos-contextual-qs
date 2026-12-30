# Inductive Use-Case Discovery, App Archetypes & Generalized Sol:OS Middleware Matrix

> **Sol:OS Universal Third-Party App I/O & Transformation Architecture (`.solshim/2.0`)**  
> **Hardware Target**: Daylight Computer DC1 — Custom Reflective/Transflective LCD (**LivePaper**, 60–120Hz native VSYNC, 8-bit grayscale `--os-0`..`--os-1000`, pure amber frontlight, **zero EPD/E-Ink workarounds**, Wacom EMR stylus).  
> **Machine-Readable Companion Spec**: [`spec/app-archetypes.json`](../../spec/app-archetypes.json)

---

## 1. Strategic Mandate & Inductive Methodology

A common trap in OS prototyping is **demo overfitting**: designing a clever per-app hack for 6–8 flagship apps (`if (pkg == "us.zoom.videomeetings") ...`) and falling back to a bland generic timer + scratchpad for the remaining 99.9% of Android apps on the Play Store, Aurora Store, and F-Droid.

Daylight DC1 owners do not only use Zoom, Todoist, Calendar, Email, Spotify, Kindle, ChatGPT, and Anki. Those 8 apps are **first-class priority exemplars**, not the boundary of the platform. Real Daylight buyers spend hours every day in:

- **PDF textbooks & academic papers** (Xodo, ReadEra, Adobe Acrobat, Foxit, Librera, VitalSource, Libby, Zotero, arXiv)
- **Word processors & legal redlines** (Microsoft Word with Track Changes, Google Docs, Collabora Office, WPS Office, iA Writer)
- **Course LMS & lecture slides** (Canvas, Blackboard, Google Classroom, PowerPoint/Slides)
- **Longform journalism, legal research & PKM** (Substack, Readwise Reader, Chrome/Firefox, Westlaw/Lexis, Obsidian, Notion)
- **Music & language practice** (Spotify, YouTube, Pocket Casts, Audible, MobileSheets/forScore, Duolingo)
- **Coaching, clinical telehealth & executive workflows** (Zoom, Google Meet, Teams, Outlook, Slack, WhatsApp)
- **Engineering & design critique** (GitHub, Linear, Jira, Figma, Termux/SSH)

Instead of guessing abstractions top-down, this study works **bottom-up inductively**:

1. **Catalogue concrete friction and untapped leverage** across **7 real Daylight buyer personas** and **35+ distinct Android apps** (giving Anjan's 8 named apps first-class priority).
2. **Design positive-sum 4-Pillar transformations** (New Input, New View/Transform, New Functionality via bounded `MicroApplet`, New Output via Cross-App Pipes & Personal OS Memory) for each persona.
3. **Cluster all 35+ apps into 10 Package-Independent App Archetypes** (`spec/app-archetypes.json`) with **zero-hardcode runtime classification** (using Android MIME handlers, `ApplicationInfo.category`, active `MediaSession`, `Camera`/`AudioManager` live streams, and Accessibility `ViewTree` fingerprints).
4. **Derive the minimal orthogonal set of 9 Reusable OS Middleware Services** that power **>95%** of all discovered use cases without per-app spaghetti.

```mermaid
flowchart TB
    P["7 Daylight Buyer Personas\n35+ Real-World Android Apps\n(8 Priority + 27+ Generalized)"] --> T["4-Pillar Transformations\nNew Input · New View · MicroApplet · Output Pipe"]
    T --> A["10 Package-Independent App Archetypes\n(Zero-Hardcode Multi-Signal Classifier)"]
    A --> M["9 Reusable Sol:OS Middleware Services\n(Archetype · Semantic/PDF · Chroma→Mono · Spatial Input\nMicroApplet · Pipe Broker · Memory Vault · Bridges · HW Lease)"]
    M --> ANY["ANY Unseen Play Store / Aurora / F-Droid App\nGets Rich 4-Pillar Sol:OS Capabilities on Day 1"]
```

---

## 2. Bottom-Up Persona Discovery (7 Buyer Personas · 35+ Apps)

### Persona 1: Students & Exam Prep (High School, Undergrad, Med/Law School)
**Primary Apps**: **Anki** *(priority)*, **Kindle** *(priority)*, **ChatGPT** *(priority)*, Xodo PDF, ReadEra, Adobe Reader, Foxit, Librera, VitalSource Bookshelf, Libby, Canvas, Blackboard, PowerPoint/Slides, Notion, Obsidian.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Equations & diagrams are trapped in opaque PDF textbooks**: Copying a linear-algebra proof or anatomy diagram from Xodo/ReadEra/VitalSource into Anki takes 6 clumsy steps (screenshot → crop → switch app → paste → type citation). | **P1 Input + P4 Pipe**: EMR stylus **Spatial Lasso** circles any equation/diagram on page 142 → captures cropped pixel region + OCR/LaTeX + page citation → **Crop → Anki Pipe** generates a Cloze / Image-Occlusion card directly in the live deck. | `pdf_textbook_reader` | `mw_spatial_input_router`, `mw_semantic_extractor`, `mw_cross_app_pipe_broker`, `mw_connected_bridges` |
| **Multi-color textbook highlights collapse on 8-bit grayscale**: Yellow = definition, pink = exam trap, blue = professor note become indistinguishable mid-grays on monochrome LivePaper. | **P2 View**: **Chroma-to-Monochrome Semantic Remapper** converts highlight colors into explicit grayscale patterns + compact margin tags (`[DEF]`, `[TRAP]`, `[PROF]`). | `pdf_textbook_reader` | `mw_chroma_remapper`, `mw_semantic_extractor` |
| **Switching back and forth between PDF textbook & note app breaks reading flow**: Margin notes detach from the textbook page when reopened days later. | **P3 Applet**: **Page-Anchored Margin Drawer** + **Textbook Study Pacer** (`MicroApplet`) bound to document URI + page number, tracking pages/hr and prompting 5-page active recall. | `pdf_textbook_reader` | `mw_personal_memory_vault`, `mw_micro_applet_runtime` |
| **Anki hides slow "leech" cards and lacks EMR scratch space**: Students struggle to write equations/kanji from memory before flipping and don't notice hesitation creep. | **P3 Applet + P1 Input**: **Hesitation Sparkline MicroApplet** (`>8s` slow-card alert + 1-tap mnemonic synthesis) + **120Hz Ink Recall Scratchpad** (auto-clears on next card) + **Voice Review Grader**. | `flashcard_spaced_rep` | `mw_micro_applet_runtime`, `mw_spatial_input_router`, `mw_cross_app_pipe_broker` |
| **Syllabi & Canvas/Blackboard assignment portals scatter due dates**: Deadlines stay buried inside PDF syllabi or LMS webviews. | **P4 Pipe + P2 View**: **Rubric Decision Lens** + **Due Dates → Calendar & Todoist Pipe** with 1-tap exam-block scheduling. | `web_longform_browser` / `pdf_textbook_reader` | `mw_semantic_extractor`, `mw_cross_app_pipe_broker`, `mw_connected_bridges` |

---

### Persona 2: Lawyers, Policy Analysts & Professional Editors
**Primary Apps**: **Microsoft Word (Track Changes)**, **Email (Gmail/Outlook)** *(priority)*, **Calendar** *(priority)*, Google Docs, Collabora Office, WPS Office, Adobe/Xodo PDF Contracts, Westlaw/LexisNexis web.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Color-coded Word Track Changes are unreadable on monochrome displays**: Microsoft Word differentiates Author A (red), Author B (blue), insertions, and deletions primarily by hue. On 8-bit reflective LCD, red and blue collapse into near-identical grays — making legal redlining dangerous! | **P2 View**: **Sol:OS Redline Diff Lens** uses the **Chroma-to-Monochrome Semantic Remapper** to render insertions as **crisp bold + double-underline (`#000000`)**, deletions as **muted strikethrough (`#535353`)**, and opposing-counsel vs. internal edits with high-contrast **margin author pills (`[OP]`, `[AK]`)**. | `word_doc_editor` | `mw_chroma_remapper`, `mw_semantic_extractor`, `mw_archetype_classifier` |
| **Mobile Word ribbons make clause-by-clause review agonizing**: Accepting/rejecting 40 tracked changes and typing margin comments on a tablet keyboard is slow and error-prone. | **P1 Input + P3 Applet**: **Voice Margin Commenter** (*"Flag Section 4.2 indemnity cap as 12 months fees and assign to opposing counsel"*) + **Redline Review Queue MicroApplet** (Accept / Reject / Defer / Risk-Tag stepping card). | `word_doc_editor` | `mw_spatial_input_router`, `mw_micro_applet_runtime`, `mw_connected_bridges` |
| **Contract obligations, notice periods & renewal dates stay trapped inside `.docx` / PDF contracts**: Lawyers manually re-type closing dates and 30-day cancellation notices into Calendar and Todoist. | **P4 Pipe**: **Clause → Calendar & Todoist Pipe** extracts dates, deliverables, notice windows, and party obligations into Calendar reminders, Todoist tasks, and the Client Memory Vault (with full rollback). | `word_doc_editor` / `pdf_textbook_reader` | `mw_semantic_extractor`, `mw_cross_app_pipe_broker`, `mw_personal_memory_vault`, `mw_connected_bridges` |
| **Comparing current redline wording against prior version or firm playbook requires constant split-screen juggling**: Subtle shifts (*"12 months"* → *"36 months uncapped"*) get missed. | **P2 View**: **Clause Diff & Memory Context Lens** pulls the prior clause snapshot from Personal OS Memory Vault alongside the active section. | `word_doc_editor` | `mw_personal_memory_vault`, `mw_semantic_extractor` |
| **Dense Office ribbons & formatting bars clutter legal reading**: Mobile Office UI eats 25% of vertical height. | **P2 View**: **Clean Draft Paper Mat** covers the top formatting ribbon with serene `#FFFFFF` LivePaper while keeping Track Changes crisp. | `word_doc_editor` | `mw_hardware_lease_manager` |

---

### Persona 3: Academic Researchers & Graduate Students
**Primary Apps**: Zotero, arXiv PDFs, Xodo/ReadEra, Google Scholar, **Kindle** *(priority)*, **ChatGPT** *(priority)*, Obsidian, Logseq, Readwise Reader.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Jumping to the References section loses your place in 2-column arXiv PDFs**: Checking `[14]` or `Eq. (7)` forces endless scrolling back and forth. | **P2 View**: **Concept & Citation Hover Lens** surfaces the referenced footnote, bibliography entry, or equation in a calm floating monochrome card without scrolling the PDF. | `pdf_textbook_reader` | `mw_semantic_extractor`, `mw_personal_memory_vault` |
| **Extracting paper figures/tables into Obsidian/Markdown strips citations**: Cropping Figure 3 loses author, year, DOI, and BibTeX key. | **P1 Input + P4 Pipe**: **Spatial Lasso → Figure-to-Vault Pipe** crops the visual figure/table + binds structured DOI/BibTeX metadata straight into Obsidian/Markdown Vault & Personal Memory. | `pdf_textbook_reader` | `mw_spatial_input_router`, `mw_semantic_extractor`, `mw_cross_app_pipe_broker` |
| **Dense 2-column papers induce visual fatigue and weak synthesis**: Hard to track core claims vs. methodological limitations across 30 papers. | **P2 View + P3 Applet**: **Two-Column Reading Ruler** + **Concept Map Lens** (Claim → Evidence → Limitation graph) + **DOI-Anchored Literature Notes Drawer**. | `pdf_textbook_reader` | `mw_semantic_extractor`, `mw_micro_applet_runtime`, `mw_personal_memory_vault` |

---

### Persona 4: Writers, Journalists & Substack / Longform Readers
**Primary Apps**: Substack, Readwise Reader, Pocket, Chrome/Firefox, NYT, Medium, **Kindle** *(priority)*, iA Writer, Google Docs, Obsidian.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Web longform is polluted by sticky headers, subscribe modals, and share bars**: Cluttered browser chrome ruins the calm paper feel of LivePaper. | **P2 View**: **Web Paper Mat** + **Article Distillation Lens** (Thesis + Key Claims + Quotables card). | `web_longform_browser` | `mw_semantic_extractor`, `mw_hardware_lease_manager` |
| **Great quotes, statistics, and counter-arguments get stranded in browser tabs**: Copy-pasting URL + quote + note across apps kills momentum. | **P4 Pipe + P1 Input**: **Quote → Vault / Anki Pipe** (preserves canonical URL + author + date) + **Voice Takeaway Clip** anchored to the active article. | `web_longform_browser` | `mw_cross_app_pipe_broker`, `mw_spatial_input_router`, `mw_personal_memory_vault` |
| **Kindle highlights never enter active memory or writing drafts**: Reading remains passive consumption. | **P4 Pipe + P2 View**: **Kindle → Anki Cloze Pipe** + **Concept Map Lens** + Personal OS Memory book graph (resurfacing relevant quotes later when writing in Docs/Obsidian!). | `pdf_textbook_reader` | `mw_cross_app_pipe_broker`, `mw_personal_memory_vault`, `mw_connected_bridges` |

---

### Persona 5: Musicians, Language Learners & Audio Practitioners
**Primary Apps**: **Spotify** *(priority)*, YouTube, Pocket Casts, Audible, Snipd, MobileSheets / forScore (sheet music PDFs), **Anki** *(priority)*, Duolingo.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Spotify & YouTube lack an A–B practice section looper & rep tracker**: Musicians transcribing a solo or language learners shadowing a 12-second native clip must constantly scrub tiny progress bars. | **P3 Applet**: **A–B Practice Looper MicroApplet** (`Set A`, `Set B`, `0.75× / 0.9× / 1.0×` tempo, automatic loop bounce, practice rep counter) driven via Android `MediaSession` bridge. | `media_audio_practice` | `mw_micro_applet_runtime`, `mw_connected_bridges`, `mw_archetype_classifier` |
| **Foreign-language sentences & podcast insights evaporate once the audio moves on**: Hard to capture timestamped vocabulary into Anki hands-free. | **P4 Pipe + P2 View + P1 Input**: **Clean Transcript & Vocab Lens** + **Clip → Anki / Vault Pipe** + **Voice Media Commands** (*"Rewind 15s, save that phrase to Anki"*). | `media_audio_practice` | `mw_semantic_extractor`, `mw_cross_app_pipe_broker`, `mw_spatial_input_router` |
| **Musicians holding an instrument cannot swipe sheet-music PDFs**: Touch page turns break tempo. | **P1 Input**: **Hands-Free Page-Turn Macro** binding DC1 volume keys, Bluetooth foot pedals, or edge gestures with `<16ms` LivePaper frame pacing. | `pdf_textbook_reader` | `mw_spatial_input_router`, `mw_hardware_lease_manager` |

---

### Persona 6: Coaches, Therapists, Doctors & Executives
**Primary Apps**: **Zoom** *(priority)*, **Calendar** *(priority)*, **Email (Gmail/Outlook)** *(priority)*, **Todoist** *(priority)*, Google Meet, Microsoft Teams, Slack, WhatsApp, SimplePractice/Telehealth.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Low-light night calls look dim on DC1 without front-facing studio fill**: Ambient-reflective panels don't illuminate a user's face in a dark room unless driven intentionally. | **P2/Optic**: **Zoom Light Ring** (`#FFFFFF` touch-passthrough perimeter + reversible DC1 white frontlight register lease `amberRateTarget=256`, `brightness=1.0`, guaranteed restore on exit). | `video_meeting` | `mw_hardware_lease_manager`, `mw_archetype_classifier` |
| **Entering a coaching/clinical/exec call without instant memory of last session**: Notes live in email, Todoist, and old scratchpads. | **P2 View + P3 Applet**: **Personal Context Briefing Lens** (*"Last talked to Rachel about Q3 launch priorities; 2 open commitments"*) + **Time-Boxed Coaching Agenda MicroApplet**. | `video_meeting` | `mw_personal_memory_vault`, `mw_semantic_extractor`, `mw_micro_applet_runtime` |
| **Post-session commitments get lost between Zoom, Todoist, and client records**: Re-entering action items takes 10 minutes after every call. | **P4 Pipe**: **Zoom → Todoist + Person Memory Pipe** creates live Todoist tasks AND appends session takeaways straight back to Rachel's Memory record (immediately enriching the *next* call & Calendar preview!). | `video_meeting` | `mw_cross_app_pipe_broker`, `mw_personal_memory_vault`, `mw_connected_bridges` |
| **Verbose email threads & packed calendars waste executive cognitive bandwidth**: Reading 9-reply threads and manually scanning grids for free 90m focus windows is friction-heavy. | **P2 View + P1 Input + P4 Pipe**: **Email 3-Bullet Decision Card**, **Email → Calendar + Todoist Pipe**, **Calendar Free-Blocks Inverter Lens**, **Voice-to-Action Batch Rescheduler**, and **Todoist 120Hz Ink Checklist**. | `inbox_messaging` / `task_calendar_planner` | `mw_semantic_extractor`, `mw_spatial_input_router`, `mw_cross_app_pipe_broker`, `mw_connected_bridges` |

---

### Persona 7: Builders, Designers & Engineers
**Primary Apps**: GitHub, Linear, Jira, GitLab, Slack/Discord, Figma, Termux/SSH, **ChatGPT** *(priority)*, **Todoist** *(priority)*.

| Concrete Friction / Untapped Opportunity | 4-Pillar Sol:OS Transformation | App Archetype | Required Middleware |
|---|---|---|---|
| **Green/red GitHub PR diffs lose semantic contrast on 8-bit grayscale**: Additions (pale green) and deletions (pale red) look almost identical in monochrome luminance! | **P2 View**: **Monochrome Diff Lens** (`mw_chroma_remapper` profile `git_pr_diff_mono`) maps additions to solid `#000000` left-gutter `+` bars and deletions to hatched `#535353` left-gutter `−` bars + hunk risk summaries. | `code_issue_tracker` | `mw_chroma_remapper`, `mw_semantic_extractor` |
| **Visual design/UI bugs spotted on tablet take forever to turn into Linear/GitHub issues**: Screenshot → markup → copy → open Linear → fill fields. | **P1 Input + P4 Pipe**: **Stylus Redline Crop → Issue Pipe** circles the broken region on Figma or any screen, dictates the repro note, and stages a ticket straight to Linear/GitHub/Todoist. | `code_issue_tracker` | `mw_spatial_input_router`, `mw_semantic_extractor`, `mw_cross_app_pipe_broker`, `mw_connected_bridges` |
| **AI chat workbenches (ChatGPT/Claude/Gemini) are dead-end silos with no reusable prompt framing**: Insights stay stuck in scrollback. | **P3 Applet + P4 Pipe**: **Framing Comparator Pinboard MicroApplet** (First-Principles, Steelman, Legal Risk, Socratic) + **AI → Multi-Sink Export Pipe** (Todoist / Anki / Markdown Vault). | `ai_chat_workbench` | `mw_micro_applet_runtime`, `mw_cross_app_pipe_broker`, `mw_personal_memory_vault` |

---

## 3. The 10 Package-Independent App Archetypes (Generalization Proof)

Inductive clustering collapses **35+ apps across all 7 personas** into **exactly 10 orthogonal, package-independent App Archetypes** (machine-encoded in [`spec/app-archetypes.json`](../../spec/app-archetypes.json)):

| # | Archetype ID | Priority 8 Covered | Generalized 3rd-Party Apps Covered Automatically | Flagship 4-Pillar Default Shims (6 per Archetype) |
|---|---|---|---|---|
| 1 | **`pdf_textbook_reader`** | **Kindle** | Xodo, ReadEra, Adobe Acrobat, Foxit, Librera, VitalSource, Libby, Moon+ Reader, Zotero PDF, arXiv, PowerPoint/Slides, MobileSheets | Crop→Anki Pipe · Concept/Citation Lens · Spatial Lasso Explain · Page-Anchored Margin Drawer · Study Pacer Applet · Exam Paper Mat |
| 2 | **`word_doc_editor`** | *(Generalized Flagship)* | **Microsoft Word (Track Changes)**, Google Docs, Collabora Office, WPS Office, OnlyOffice, iA Writer, Obsidian, Notion, OneNote, Logseq | **Mono Redline Diff Lens** · **Voice Margin Comment** · **Redline Review Queue Applet** · **Clause→Calendar/Todoist Pipe** · Ink Proofread Slip · Clean Draft Mat |
| 3 | **`video_meeting`** | **Zoom** | Google Meet, Microsoft Teams, Webex, Jitsi, WhatsApp Video, SimplePractice / Doxy Telehealth | Light Ring (Optic) · Person Context Briefing Lens · Call Agenda Applet · Call→Todoist+Memory Pipe · Voice Action Log · Privacy Veil |
| 4 | **`inbox_messaging`** | **Email (Gmail)** | Microsoft Outlook, Fastmail, ProtonMail, Spark, Slack, WhatsApp, Signal, Discord | 3-Bullet Decision Card · Mail→Cal/Task Pipe · Voice Triage Commander · Sender Memory Brief · 15m Triage Timer · Calm Inbox Mat |
| 5 | **`task_calendar_planner`** | **Todoist**, **Calendar** | TickTick, Microsoft To Do, aCalendar, Proton Calendar, Any.do | 120Hz Ink Checklist · Voice Batch Rescheduler · Free-Blocks Inverter Lens · Bulk Stylus Lasso · Top-3 Focus Mat · Task→Calendar Block Pipe |
| 6 | **`media_audio_practice`** | **Spotify** | YouTube, Pocket Casts, Audible, Snipd, Apple Music, VLC, Voice Recorder | A–B Practice Looper Applet · Audio Clip→Anki/Vault Pipe · Clean Transcript/Vocab Lens · Voice Media Commands · Calm Cover Mat · Wind-Down Macro |
| 7 | **`flashcard_spaced_rep`** | **Anki** | RemNote, Quizlet, Duolingo, Brainscape, Mochi Cards | Hesitation Sparkline Applet · 120Hz Ink Recall Scratchpad · Hands-Free Voice Grader · Leech→Study Guide Pipe · Progressive Hint Lens · Calm Drill Macro |
| 8 | **`web_longform_browser`** | *(Generalized Core)* | Chrome, Firefox, Brave, Substack, Readwise Reader, Pocket, NYT, Medium, Wikipedia, Westlaw/Lexis Web, Canvas/Blackboard LMS | Article Distillation Lens · Quote→Vault/Anki Pipe · Chrome Paper Mat · URL-Anchored Margin Notes · Voice Clip · 20m Read Sprint |
| 9 | **`ai_chat_workbench`** | **ChatGPT** | Claude, Google Gemini, Perplexity, Poe, NotebookLM | Framing Comparator Pinboard Applet · AI→Todoist/Anki/Vault Pipe · Memory Context Lens · 3-Bullet Response Lens · Voice Prompt Structurer · Ink Sketch Pad |
| 10 | **`code_issue_tracker`** | *(Generalized Core)* | GitHub, Linear, Jira, GitLab, Figma, Termux/SSH | Mono PR Diff Lens · Stylus Annotate→Issue Pipe · Voice Issue Triage · PR Review Gate Applet · Arch Ink Notes · Calm Diff Mat |

---

## 4. Zero-Hardcode Runtime Archetype Classification Engine

How does Sol:OS know that a newly sideloaded app it has **never heard of** (e.g., `com.university.medpdfviewer`, `org.collabora.libreoffice`, or `io.newclient.gitreview`) should immediately receive `pdf_textbook_reader`, `word_doc_editor`, or `code_issue_tracker` shims?

Sol:OS runs a deterministic, local, sub-2ms **Multi-Signal Archetype Classifier (`mw_archetype_classifier`)** requiring **zero cloud calls and zero hardcoded app allowlists**:

```mermaid
flowchart LR
    FG["Foreground App Event\n(pkg, activity, window)"] --> SEC{"Security Exclusion Gate\nBanking / 2FA / Wallet /\nFLAG_SECURE?"}
    SEC -->|"BLOCKED"| SAFE["Optic & Local Timer Only\n(Zero Read / Zero Pipe)"]
    SEC -->|"ALLOWED"| SIG["Collect 6 Local Signals\n1. Package Hint (optional fast-path)\n2. Active HW Streams (Camera/Mic/MediaSession)\n3. PackageManager Intent/MIME Filters\n4. Accessibility ViewTree Fingerprint\n5. Package Name Token Heuristics\n6. ApplicationInfo.category"]
    SIG --> SCORE["Weighted Additive Score\nper Archetype (0.0 – 2.0+)"]
    SCORE --> PICK{"Top Score >= 0.45?"}
    PICK -->|"YES"| ARCH["Bind Matched Archetype\n(6 Contextual Defaults + 2 Alternates)"]
    PICK -->|"NO"| FB["Fallback Archetype:\nweb_longform_browser"]
```

### Signal Table & Android OS Plumbing

| Signal Layer | Weight | Android API Source | Concrete Unknown-App Examples |
|---|---|---|---|
| **1. Exact Package Hint** *(optional acceleration)* | `1.00` | Local `app-archetypes.json` table | `com.microsoft.office.word` → `word_doc_editor`; `com.xodo.pdf.reader` → `pdf_textbook_reader` |
| **2. Active Hardware / Media Stream** | `0.55` | `AudioManager.getMode() == MODE_IN_COMMUNICATION`, `CameraManager.AvailabilityCallback`, `MediaSessionManager.getActiveSessions()` | Any unseen telehealth app with active cam + VoIP mic → `video_meeting`; any unseen podcast player with active `MediaSession` → `media_audio_practice` |
| **3. Declared `Intent` & MIME Capabilities** | `0.45` | `PackageManager.queryIntentActivities()` inspecting `VIEW`/`EDIT`/`SENDTO` filters | Any app declaring `VIEW application/pdf` or `application/epub+zip` → `pdf_textbook_reader`; any app declaring `EDIT .../wordprocessingml.document` or `.odt` → `word_doc_editor`; `SENDTO mailto:` → `inbox_messaging` |
| **4. Live Accessibility `ViewTree` Fingerprint** | `0.40` | Scoped `AccessibilityNodeInfo` root inspection (non-sensitive apps only) | Text tokens `"Track Changes"`, `"Accept"`, `"Reject"` → `word_doc_editor`; `"Show Answer"`, `"Again"`, `"Good"` → `flashcard_spaced_rep`; `"Pull Request"`, `"Files changed"` → `code_issue_tracker`; `"Page 142 of 584"` + `SurfaceView`/`PdfView` → `pdf_textbook_reader` |
| **5. Package Token Heuristics** | `0.30` | Substring tokenization of `packageName` | `com.acme.pdfreader` (`pdf`, `reader`) → `pdf_textbook_reader`; `org.open.markdownwriter` (`markdown`, `writer`) → `word_doc_editor` |
| **6. `ApplicationInfo.category`** | `0.20` | Android API 26+ `ApplicationInfo.category` | `CATEGORY_AUDIO` → `media_audio_practice`; `CATEGORY_NEWS` → `web_longform_browser` |

**Hard Security Gate (Zero-Bypass)**: Before signals #4 or any Semantic Screen Reader / Pipe runs, `blockedSecurityExclusion` checks banking, payment wallet, password manager, 2FA authenticator patterns AND `WindowManager.LayoutParams.FLAG_SECURE`. Restricted apps are **hard-locked out** of screen perception and cross-app pipes — only local Tier-0 optical/timer controls remain available.

---

## 5. Inductive Derivation: The 9 Core Reusable OS Middleware Services

Every single feature across all 7 personas, 35+ apps, and 10 archetypes reduces cleanly to **9 orthogonal, reusable OS middleware services**. Adding support for the 50th or 500th app requires **zero new middleware code** — only declarative `.solshim/2.0` composition!

| # | Middleware Service ID & Name | Architectural Responsibility | Hard Problem Solved (Beyond Toy Demos) | Primary Archetypes Served |
|---|---|---|---|---|
| **1** | **`mw_archetype_classifier`**<br>Archetype & Context Classifier | Maps any foreground Android package + live context to 1 of 10 Archetypes in `<2ms`. | Eliminates hardcoded `if (pkg == ...)` branching; classifies brand-new Play Store/F-Droid apps on first launch. | **All 10 / 10** |
| **2** | **`mw_semantic_extractor`**<br>Semantic ViewTree + Document/PDF Region Extractor | Extracts structured DOM (`titles`, `paragraphs`, `contacts`, `actions`), open SAF Document URIs, page numbers, AND cropped pixel regions (`MediaProjection` / `SurfaceControl` regional capture + local OCR/LaTeX). | **Solves opaque `SurfaceView`/`Canvas` PDF & Office renderers** (Xodo, Adobe, VitalSource, Word) where standard Accessibility trees expose zero inner text! | **All 10 / 10** |
| **3** | **`mw_chroma_remapper`**<br>Chroma-to-Monochrome Semantic Remapper | Translates color-only UI semantics into crisp 8-bit grayscale typography, underlines, strikethroughs, left-gutter symbols, hatching, and margin pills (`--os-0`..`--os-1000`). | **Critical LivePaper superpower**: makes Microsoft Word red/blue Track Changes, GitHub red/green PR diffs, multi-color PDF textbook highlights, and Todoist/Linear priority colors 100% legible at 60–120Hz without any EPD tricks! | `word_doc_editor`, `pdf_textbook_reader`, `code_issue_tracker`, `task_calendar_planner`, `web_longform_browser` |
| **4** | **`mw_spatial_input_router`**<br>Universal Spatial Input & Ink-Region Router | Unifies Wacom EMR stylus lassos, 120Hz ink-to-structured-checklist capture, Voice-to-Action `ParsedInputPlan` (with preview + rollback), and hardware key/pedal macros. | Turns passive touch-only mobile apps into fluid stylus-first, voice-first, and hands-free tools across textbooks, Word contracts, calendars, and sheet music. | **All 10 / 10** |
| **5** | **`mw_micro_applet_runtime`**<br>Bounded `MicroApplet` State-Machine Runtime | Runs zero-`eval()`, deterministic declarative floating cards (`<=340×280dp`, `<=20` state vars, `<=32` widgets, `<100ms` reducer budget) with allowlisted Host Bridge intents. | Breaks the **Malleability Ceiling** safely — powering Spotify A–B Looper, Word Redline Triage Queue, PDF Study Pacer, Anki Hesitation Sparkline, Zoom Agenda, and PR Review Gate from **one** engine! | `media_audio_practice`, `word_doc_editor`, `pdf_textbook_reader`, `flashcard_spaced_rep`, `video_meeting`, `ai_chat_workbench`, `code_issue_tracker` |
| **6** | **`mw_cross_app_pipe_broker`**<br>Cross-App Entity Extractor & Pipe Broker | Orchestrates `Source → EntityExtractor → Consent Staging Sheet → Multi-Sink Dispatch` with taint policy enforcement and 1-tap `Undo Pipe`. | Breaks the 15-year **App Silo Monopoly** — one broker runs `PDF/Kindle → Anki`, `Word Clauses → Calendar/Todoist`, `Zoom → Todoist + Memory`, `Email → Calendar + Todoist`, `Figma/Code → Linear`, and `ChatGPT → Vault`. | **All 10 / 10** |
| **7** | **`mw_personal_memory_vault`**<br>Personal OS Memory & Document-Page Vault | Local-first, inspectable JSON knowledge graph linking **People**, **Projects**, **Books/PDFs (with URI + Page anchors)**, **Contracts/Clauses**, and **Session Notes**. | Makes every app smarter from work done in every other app: Zoom knows Rachel's last session, Word knows prior MSA clause v3, PDFs remember your page-142 margin notes, ChatGPT can pull your real project context! | **All 10 / 10** |
| **8** | **`mw_connected_bridges`**<br>System OAuth & Document-URI Connected Bridges | 4-tier write-adapter ladder: **(1) Direct OAuth REST API** (Todoist/Calendar/Linear/GitHub) → **(2) Android ContentProvider / SAF / Intent** (AnkiDroid, CalendarContract, `.docx`/Markdown SAF) → **(3) Scoped A11y Action** → **(4) Visual Staging / Clipboard**. | Guarantees graceful, high-reliability execution across both open-API apps and closed mobile apps with zero brittle scraping. | `task_calendar_planner`, `word_doc_editor`, `flashcard_spaced_rep`, `video_meeting`, `inbox_messaging`, `code_issue_tracker` |
| **9** | **`mw_hardware_lease_manager`**<br>Hardware Optical & Audio Lease Manager | Manages reversible leases on DC1 LivePaper hardware registers (white vs. amber `screen_brightness_amber_rate`, `SCREEN_BRIGHTNESS`, `FLAG_NOT_TOUCHABLE` optical borders, DND/Quiet, audio routing) with guaranteed teardown on exit/crash. | Delivers native hardware superpowers (Zoom Night Light Ring, Wind-Down amber fade, Paper Mats, distraction curtains) cleanly via standard Android SurfaceFlinger/Choreographer 60–120Hz pipeline. | `video_meeting`, `pdf_textbook_reader`, `word_doc_editor`, `media_audio_practice`, `web_longform_browser`, `inbox_messaging` |

---

## 6. Deep Dive on Two Critical Generalized Middleware Innovations

### 6.1 Service #3: Chroma-to-Monochrome Semantic Remapper (`mw_chroma_remapper`)
Third-party Android apps assume an RGB OLED screen. On an **8-bit grayscale reflective LivePaper LCD**, color-only encodings fail silently in three high-value knowledge workflows:

| App Class | RGB Encoding That Collapses in Grayscale | Sol:OS Monochrome Semantic Remapping (8-bit `--os-0`..`--os-1000`) |
|---|---|---|
| **Microsoft Word / Google Docs Track Changes** (`word_doc_editor`) | Author A red (`#D93025`) vs. Author B blue (`#1A73E8`) vs. green formatting edits | **Insertions**: `#000000` bold + **double underline**; **Deletions**: `#535353` **strikethrough**; **Authors**: inverted monochrome margin badges (`[OP]` `#1A1A1A` fill / `#FFFFFF` ink vs. `[AK]` `#F7F7F7` fill / `1.5px #1A1A1A` border). |
| **GitHub / GitLab PR Diffs** (`code_issue_tracker`) | Pale green (`#E6FFEC`) added lines vs. pale red (`#FFEBE9`) deleted lines | **Added lines**: solid `3px #000000` left-gutter bar + `+` glyph on `#FFFFFF` paper; **Removed lines**: diagonal-hatched `3px #535353` left-gutter bar + `−` glyph on `#F5F5F5` recessed tint. |
| **PDF Textbook Highlights** (`pdf_textbook_reader`) | Yellow, pink, green, blue highlighter sweeps all flatten into mid-gray | **Semantic Pattern Legend**: solid underline (`[DEF]`), dashed box (`[EXAM TRAP]`), thick left-margin rule (`[PROOF]`), dotted tint (`[QUOTE]`) + instant monochrome highlight-type filter. |

Because the DC1 LivePaper panel runs at **native 60–120Hz via Android SurfaceFlinger/Skia HWUI**, these remapped semantic lenses update in `<16ms` with **zero ghosting, zero flashes, and zero EPD workarounds**.

### 6.2 Service #2: Opaque PDF / Canvas Region Extraction (`mw_semantic_extractor`)
Many popular Android PDF readers (Xodo, Adobe, Foxit, VitalSource, Librera) render pages onto an opaque `SurfaceView`, `TextureView`, or native MuPDF `Canvas` that exposes **zero readable text nodes** to Android's `AccessibilityNodeInfo` tree.

Sol:OS solves this universally across **all** PDF and document apps via a **3-Layer Hybrid Perception Fallback**:
1. **Layer A — Structured Accessibility & `AssistContent`**: Fast-path extraction for webviews, email, Todoist, Calendar, Word Accessibility spans, and document titles/page counters (`"Page 142 of 584"`).
2. **Layer B — SAF / Open Document URI Inspection**: Resolves the active file path/URI and page index so margin notes, citations, and Anki cards stay durably anchored to `(documentHash, pageNumber)` even if the user closes and reopens the PDF next week.
3. **Layer C — Stylus-Bounded Pixel Region Capture + On-Device Math/Text OCR**: When the user lassos an equation (`A^T A x̂ = A^T b`), circuit diagram, or anatomy figure on an opaque PDF `SurfaceView`, Sol:OS captures *only* the user-drawn bounding box (`boundsPct`), runs local OCR/LaTeX recognition, and keeps the crisp monochrome bitmap crop ready for **Anki Image Occlusion**, **Obsidian Markdown**, or **AI Explanation** — never requiring the PDF app's cooperation!

---

## 7. Complete Traceability Matrix (Persona → App → Archetype → 4 Pillars → Middleware)

| Persona | Representative App(s) | Priority? | Archetype | P1 Input | P2 View | P3 Applet | P4 Output Pipe | Core Middleware Services |
|---|---|---|---|---|---|---|---|---|
| **Students & Exam Prep** | Xodo, ReadEra, Adobe, Foxit, VitalSource, Libby | Generalized Flagship | `pdf_textbook_reader` | Spatial Lasso Explain | Concept/Formula Lens + Mono Highlight Legend | Page Margin + Study Pacer | Crop→Anki Cloze/Occlusion | `mw_1, mw_2, mw_3, mw_4, mw_5, mw_6, mw_7` |
| **Students & Exam Prep** | **AnkiDroid**, RemNote, Quizlet, Duolingo | **Priority 8** | `flashcard_spaced_rep` | Voice Grader + Key Macro | Progressive Hint Lens | Hesitation Sparkline + Ink Recall | Leech→Study Sheet | `mw_1, mw_2, mw_4, mw_5, mw_6, mw_7` |
| **Lawyers & Editors** | **MS Word (Track Changes)**, Google Docs, Collabora | Generalized Flagship | `word_doc_editor` | Voice Margin Comment + Ink Proofread | **Mono Redline Diff Lens** + Clean Mat | Redline Review Queue | **Clause→Cal/Todoist + Memory** | `mw_1, mw_2, mw_3, mw_4, mw_5, mw_6, mw_7, mw_8` |
| **Researchers & Academics** | Zotero, arXiv PDFs, Scholar, **Kindle** | **Priority 8** + Gen | `pdf_textbook_reader` | Stylus Theorem Lasso | Citation Hover + Concept Map | DOI Literature Drawer | Fig+BibTeX→Obsidian / **Kindle→Anki** | `mw_1, mw_2, mw_4, mw_5, mw_6, mw_7` |
| **Writers & Journalists** | Substack, Readwise, Chrome, NYT, Obsidian | Generalized Core | `web_longform_browser` | Voice Clip + Lasso | Article Lens + Paper Mat | URL Margin Pad + Read Sprint | Quote+URL→Vault/Anki | `mw_1, mw_2, mw_4, mw_6, mw_7, mw_9` |
| **Musicians & Lang. Learners** | **Spotify**, YouTube, Pocket Casts, Audible, MobileSheets | **Priority 8** + Gen | `media_audio_practice` | Voice Media + Pedal Turn | Transcript/Vocab Lens + Calm Cover | **A–B Practice Looper** | Audio Clip→Anki/Vault | `mw_1, mw_2, mw_4, mw_5, mw_6, mw_8, mw_9` |
| **Coaches, Doctors & Execs** | **Zoom**, Google Meet, Teams, Telehealth | **Priority 8** + Gen | `video_meeting` | Voice Action Note | **Light Ring** + **Person Context Brief** | Time-Boxed Call Agenda | **Zoom→Todoist + Memory** | `mw_1, mw_2, mw_5, mw_6, mw_7, mw_8, mw_9` |
| **Coaches, Doctors & Execs** | **Email (Gmail)**, Outlook, Slack, WhatsApp | **Priority 8** + Gen | `inbox_messaging` | Voice Triage + Bulk Lasso | **3-Bullet Decision Card** + Sender Brief | 15m Triage Timer | **Email→Cal + Todoist** | `mw_1, mw_2, mw_4, mw_6, mw_7, mw_8` |
| **Coaches, Doctors & Execs** | **Todoist**, **Calendar**, TickTick | **Priority 8** + Gen | `task_calendar_planner` | **120Hz Ink Checklist** + **Voice Plan** | **Free-Blocks Lens** + Top-3 Mat | Focus Sprint Bar | Task→Calendar Block | `mw_1, mw_2, mw_3, mw_4, mw_6, mw_7, mw_8` |
| **Builders & Engineers** | **ChatGPT**, Claude, Gemini, Perplexity | **Priority 8** + Gen | `ai_chat_workbench` | Voice Prompt + Ink Sketch | Memory Context + 3-Bullet Lens | **Framing Comparator Board** | **AI→Todoist/Anki/Vault** | `mw_1, mw_2, mw_4, mw_5, mw_6, mw_7` |
| **Builders & Engineers** | GitHub, Linear, Jira, Figma, Termux | Generalized Core | `code_issue_tracker` | Voice Issue Triage + Stylus Redline | **Mono PR Diff Lens** + Calm Diff Mat | PR Review Gate + Arch Pad | Annotate→Linear/GitHub | `mw_1, mw_2, mw_3, mw_4, mw_5, mw_6, mw_8` |

---

## 8. Proof of Non-Overfitting (Coverage Metrics)

- **Apps Analyzed**: 35+ real Android apps across 7 distinct Daylight DC1 buyer personas (including all 8 priority apps).
- **Hardcoded Per-App Engine Branches Required**: **0** — every app resolves cleanly to 1 of **10 Archetypes** (`spec/app-archetypes.json`) and executes on the **same 9 Middleware Services**.
- **Pillar Balance Across `spec/app-archetypes.json` (80 Archetype Shims = 60 Defaults + 20 Alternates)**:
  - **Pillar 1 — New Input (`input`)**: `24` shims (`voice_commander`, `spatial_lasso`, `ink_checklist_modal`, hardware/key macros)
  - **Pillar 2 — New View / Transform (`view`)**: `24` shims (`view_transform` lenses including Mono Redline Diff, Decision Card, Concept Map, Context Briefing, Free Blocks; plus `focus_mask` Paper Mats)
  - **Pillar 3 — New Functionality (`applet`)**: `20` shims (`micro_applet` bounded cards + anchored `floating_drawer`s + `overlay_bar` pacers)
  - **Pillar 4 — New Output & Cross-App Pipes (`pipe`)**: `11` shims (cross-app pipes feeding Anki, Todoist, Calendar, Markdown/Obsidian Vault, and Personal OS Memory)
  - **Optical Hardware Lease (`optic`)**: `1` flagship shim (Zoom / Video Meeting Light Ring)
- **Live Generalized Simulator Validation Targets**:
  - `word` (`com.microsoft.office.word` → `word_doc_editor`): Track Changes MSA Redline v4 with Monochrome Redline Diff Lens, Voice Margin Comment, Redline Review Queue, and Clause → Calendar/Todoist Pipe.
  - `pdf_textbook` (`com.xodo.pdf.reader` → `pdf_textbook_reader`): Linear Algebra p.142 with Stylus Region Crop → Anki Pipe, Concept/Formula Lens, and Page-Anchored Margin Notes.
