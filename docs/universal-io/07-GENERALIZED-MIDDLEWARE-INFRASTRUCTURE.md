# 07 — Generalized Sol:OS Middleware & Inductive App-Reshaping Infrastructure

> **Document ID:** `SOLOS-UIO-07`  
> **Owner:** `carbon-generalizer` (Carbon Inductive Middleware & Generalization Architect)  
> **Companion Specs:** [`00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md`](./00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md) · [`spec/app-archetypes.json`](../../spec/app-archetypes.json) · [`spec/solshim-v2.schema.json`](../../spec/solshim-v2.schema.json) · [`06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md`](./06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md)  
> **Hardware Target:** Daylight Computer DC1 — Custom **LivePaper** Reflective/Transflective LCD (`1184 × 1584` active logical viewport, native **60–120 Hz** VSYNC/Choreographer pipeline, **8-bit 256-level monochrome grayscale** `--os-0`..`--os-1000`, dual paper-white + pure-amber frontlight `256..511`, Wacom EMR stylus, **ZERO EPD/E-Ink workarounds**).

---

## 1. Strategic Mandate: Escaping the "8-App Demo Trap"

If Sol:OS builds bespoke, package-keyed shims for eight named demo apps (`Zoom`, `Todoist`, `Calendar`, `Gmail`, `Spotify`, `Kindle`, `ChatGPT`, `Anki`), the architecture will look magical in a 3-minute video and **collapse on Day 1 of real Daylight DC1 ownership**:

- A **medical or law student** opens a 1,200-page textbook in **Xodo** (`com.xodo.pdf.reader`), **ReadEra** (`org.readera`), **Librera** (`com.foobnix.pro.pdf.reader`), **Adobe Acrobat** (`com.adobe.reader`), or **VitalSource Bookshelf** (`com.vitalbook.android`). Their color-coded highlights (Yellow = Definition, Pink = Exam Critical, Blue = Case Holding) collapse into indistinguishable light-gray smudges, and circling an organic chemistry reaction or anatomy diagram has no way to capture **both** the crisp figure crop **and** the canonical `Page 142` anchor into **Anki** or **Obsidian**.
- A **corporate lawyer or policy editor** opens an 80-page contract in **Microsoft Word** (`com.microsoft.office.word`), **Collabora Office** (`com.collabora.libreoffice`), or **Google Docs** (`com.google.android.apps.docs.editors.docs`) with **Track Changes** enabled. Opposing counsel's red deletions (`#C42B1C`) and their own blue insertions (`#005A9E`) render at virtually **identical 8-bit grayscale luminance (`L76` vs. `L75`)**, turning contract redlining into a high-stakes guessing game.
- An **academic researcher** switches between an arXiv paper inside **Firefox**, **Zotero** (`org.zotero.android`), and a local Markdown vault in **Obsidian** (`md.obsidian`).
- A **musician** opens sheet music in **MobileSheets Pro** (`com.zubersoft.mobilesheetspro`) while looping an audio reference in **YouTube** or **AntennaPod**.
- A **founder or engineer** enters a live **Slack Huddle** (`com.Slack`) or **Microsoft Teams** call (`com.microsoft.teams`) at 9 PM in a dim room — needing the exact same **Night Light Ring**, **Relationship Context Briefing**, and **Takeaway → Task Pipe** that worked in Zoom, without waiting for Daylight to ship a "Slack Huddle Plugin."

> [!IMPORTANT]
> **The Inductive Factorization Principle ($O(N \times M) \rightarrow O(K + P)$):**  
> Never build $N \times M$ bespoke app integrations. Instead, factor the entire universe of 3,000,000+ Android packages through **$K = 10$ Behavioral App Archetypes** (resolved dynamically at runtime without hardcoded package allowlists) backed by **$P = 9$ Orthogonal OS Middleware Services**. Any unseen app installed from Play Store, Aurora, or F-Droid immediately inherits high-craft 4-Pillar capabilities (`Input` · `View` · `MicroApplet` · `Output Pipe`) tuned to its live behavioral state.

### 1.1 Three-Plane Generalized Middleware Stack

```mermaid
flowchart TB
    subgraph Apps["Unmodified 3rd-Party Android Apps (Any APK / WebView / Native Canvas)"]
        A1["PDF & Textbooks\n(Xodo, ReadEra, Adobe, VitalSource, Kindle)"]
        A2["Doc Editors & Redlines\n(MS Word, Google Docs, Collabora)"]
        A3["Research & Longform\n(Zotero, Obsidian, Substack, Browsers)"]
        A4["Meetings & Messaging\n(Zoom, Teams, Slack, Gmail, Outlook)"]
        A5["Practice, Study & Code\n(Spotify, YouTube, Anki, MobileSheets, GitHub)"]
    end

    subgraph Plane1["Plane 1 — App-Agnostic Signal & Archetype Classifier (<0.5ms cached / <20ms demand)"]
        GATE["HardExclusionPolicy Veto\n(FLAG_SECURE, Keyguard, Banking/2FA/Health -> T4 BLOCK)"]
        CLS["6-Signal ArchetypeClassifier + Dynamic Sub-Mode FSM\n(MIME Intents + Active Cam/Mic/MediaSession + Open SAF URI + A11y Topology)"]
    end

    subgraph Plane2["Plane 2 — Generalized Sol:OS Middleware Services (60-120Hz LivePaper Native)"]
        M1["ChromaSemanticRemapper\n(120Hz RenderEngine SkSL Shader + Redline/Highlight Span Lens)"]
        M2["DocumentRegionExtractor\n(Opaque Canvas Crop + SAF PDF Vector Text + solos://doc-anchor)"]
        M3["SemanticScreenReader\n(Demand-Driven Display-0 A11y Snapshot + PII Redactor)"]
        M4["InputModalityEngine\n(Voice-to-Action, Spatial Bulk-Lasso, Wacom Ink, Macros)"]
        M5["Bounded MicroAppletRuntime\n(Deterministic Zero-eval Card Sandbox <=340x280dp)"]
        M6["UniversalAdapterBus\n(4-Tier Fallback: OAuth API -> Provider/SAF/Intent -> Scoped A11y -> Staged Pill)"]
        M7["Memory & Doc-Anchor Vault\n(AES-256-GCM Entities, Citations, Reversible Undo Ledger)"]
    end

    subgraph Plane3["Plane 3 — Declarative Resolution & Calm Sol:OS Surfaces"]
        REG["Archetype-Driven ShimRegistryStore\n(Exact App Pack -> app-archetypes.json -> Sub-Mode Overlay)"]
        UI["Split 6+6 Quick Settings · Draw-on-Glass Vellum Reticle · 2s Visual Courier Staging"]
    end

    Apps --> GATE --> CLS --> Plane2 --> REG --> UI
```

### 1.2 Master Inductive Generalization Matrix (10 Archetypes × Real Apps × Middleware)

| Behavioral Archetype ID | Representative Apps (Priority 8 + Generalized Real-World Apps) | Primary Friction on Sealed Android & 8-Bit LivePaper | Generalized 4-Pillar Superpowers Unlocked Automatically | Core Middleware Services Invoked |
|---|---|---|---|---|
| **`pdf_textbook_reader`** | **Kindle**, **Xodo**, **ReadEra**, **Adobe Acrobat**, **Librera**, **VitalSource**, **Libby**, **Foxit** | Opaque C++/Pdfium `SurfaceView` has zero A11y text nodes; multi-color student highlights wash into identical pale gray; diagrams trapped on page. | **IN:** Margin stylus notes pinned to page · **VIEW:** 4-Color Highlight Pattern Remapper + Chapter Concept Map · **APPLET:** Reading Pace & Exam Timer · **PIPE:** Circle Equation/Diagram $\rightarrow$ Anki Cloze / Image-Occlusion + `solos://doc-anchor` | `ArchetypeClassifier`, `ChromaSemanticRemapper`, `DocumentRegionExtractor`, `UniversalAdapterBus` (Tier 2 Anki/SAF) |
| **`word_doc_editor`** | **Microsoft Word** (Track Changes), **Google Docs**, **Collabora Office**, **OnlyOffice**, **iA Writer** | Opposing-counsel red deletions (`#C42B1C`) and blue insertions (`#005A9E`) share ~identical grayscale luminance (`L76` vs `L75`); typing margin comments on glass is tedious. | **IN:** Voice-to-Margin-Comment & Clause Dictation · **VIEW:** **Monochrome Redline Diff Lens** (double-underline insertions, crisp strikethrough deletions, `[Author · §4.2]` pills) · **APPLET:** Redline Stepper & Issue Checklist · **PIPE:** Contract Obligation Extractor $\rightarrow$ Calendar + Todoist | `ChromaSemanticRemapper`, `DocumentRegionExtractor`, `SemanticScreenReader`, `UniversalAdapterBus` (Tier 1 Graph / Tier 3 `SET_TEXT` / Tier 4 Pill) |
| **`research_knowledge_vault`** | **Obsidian**, **Zotero**, **Notion**, **Logseq**, **OneNote** | Switching apps to clip figures, BibTeX citations, and syntheses breaks reading flow; mobile property editors require 12 taps. | **IN:** Voice-to-Typed-Frontmatter / Schema Form · **VIEW:** Backlink & Related Memory Briefing Lens · **APPLET:** Synthesis Claim Matrix Card · **PIPE:** Universal `solos://doc-anchor` Markdown + Cropped Figure Sink | `DocumentRegionExtractor`, `MemoryAndDocAnchorVault`, `UniversalAdapterBus` (Tier 1 Notion / Tier 2 SAF Vault) |
| **`web_longform_browser`** | **Substack**, **Readwise Reader**, **Pocket**, **Westlaw/Lexis Web**, **Chrome**, **Firefox**, **Brave** | Cookie banners, sticky nav bars, infinite feeds, and dynamic tabs changing from HTML articles to raw `.pdf` or GitHub PRs. | **IN:** Highlight + Voice Reaction Note · **VIEW:** Subtractive `✗` Paper Mats + 3-Bullet Claim Distillation Card + Dynamic Sub-Mode Promotion (PDF/Doc/Diff!) · **PIPE:** Article Claim + Quote Anchor $\rightarrow$ Anki / Obsidian | `ArchetypeClassifier` (Sub-Mode FSM), `SemanticScreenReader` (WebView virtual tree cap), `ViewTransformEngine` |
| **`video_meeting`** | **Zoom**, **Microsoft Teams**, **Google Meet**, **Webex**, **Slack Huddle** | Reflective panel provides low face illumination in dim rooms; self-view mirror creates fatigue; prior relationship notes live in another app. | **OPTIC:** Asymmetric Night Light Ring (`256` paper-white boost) · **IN:** `BRB 3m` Tactical Macro · **VIEW:** Relationship Memory Briefing + Self-View Paper Mat · **APPLET:** Coaching/Meeting Agenda Timer · **PIPE:** Call Takeaways $\rightarrow$ Todoist + Person Memory | `ArchetypeClassifier` (Cam/Mic stream detector), `LightRingEngine`, `MemoryAndDocAnchorVault`, `CrossAppPipeEngine` |
| **`inbox_messaging`** | **Gmail**, **Outlook**, **ProtonMail**, **Superhuman**, **Slack**, **Signal**, **Discord** | 20-message threads bury the single decision ask; unread counters create anxiety; action items require manual re-entry into Calendar/Todoist. | **IN:** Walk-and-Talk Structured Draft Staging + Bulk-Lasso Triage · **VIEW:** 3-Bullet Decision Card + Unread Counter Paper Mat · **PIPE:** Proposed Meeting + Action Ask $\rightarrow$ Calendar Block + Todoist Task | `SemanticScreenReader`, `ViewTransformEngine`, `InputModalityEngine`, `UniversalAdapterBus` (Tier 2 `Notification.Action` / `CalendarContract`) |
| **`task_calendar_planner`** | **Todoist**, **Google Calendar**, **TickTick**, **Outlook Calendar**, **Morgen** | Phone UIs force tedious 6-tap modal forms per task/event; calendar grids highlight busy bricks while hiding contiguous deep-work windows. | **IN:** Wacom Ink Checklist + Diagram Tether; Spatial Bulk-Lasso (`"Push 4 overdue to Friday"`); Voice Time-Sculpting · **VIEW:** Free Maker-Blocks Re-Projection + Priority Hatching | `StylusChecklistOverlay`, `InputModalityEngine`, `SemanticScreenReader.computeFreeBlocks`, `UniversalAdapterBus` (Tier 1 Todoist / Tier 2 `CalendarContract`) |
| **`media_audio_practice`** | **Spotify**, **YouTube**, **Pocket Casts**, **AntennaPod**, **MobileSheets Pro**, **Audible** | Passive consumer players lack musician/language A–B phrase looping, rep counting, and synced pedal/bookmark study tools. | **IN:** Hands-Free Timestamp Bookmark & Foot-Pedal/Key Macro · **VIEW:** Distraction Feed Paper Mat (YouTube) · **APPLET:** **A–B Practice Section Looper & Tempo Trainer** · **PIPE:** Timestamped Audio Quote $\rightarrow$ Notes/Anki | `ArchetypeClassifier` (`MediaSession` probe), `MicroAppletRuntime`, `UniversalAdapterBus` (Tier 2 `TransportControls` w/ `ACTION_SEEK_TO` guard) |
| **`flashcard_spaced_rep`** | **AnkiDroid**, **RemNote**, **Quizlet**, **Duolingo**, **Pleco** | Missing metacognitive hesitation tracking, scratchpad recall testing, and frictionless card ingestion from external textbooks. | **IN:** Wacom Recall Scratchpad Slip · **VIEW:** Streak-Anxiety Paper Mat · **APPLET:** **Hesitation-Time Sparkline & Leech Mnemonic Coach** · **PIPE:** Inbound `AnkiDroid ContentProvider` Cloze & Image-Occlusion Sink | `MicroAppletRuntime`, `UniversalAdapterBus` (Tier 2 `com.ichi2.anki.flashcards` + `collection.media`) |
| **`ai_code_workbench`** | **ChatGPT**, **Claude**, **Perplexity**, **GitHub Mobile**, **Linear**, **Jira**, **Termux** | Red/green PR syntax diffs collide in 8-bit grayscale; reusable analytical prompts get lost in chat scrollback; insights stay trapped in threads. | **IN:** 1-Tap Persona/Constraint Prefix Injection · **VIEW:** **Monochrome Git/PR Diff Shader** (`+`/`-` gutter bars & line hatching) · **APPLET:** Framing Comparator Pinboard · **PIPE:** Response Bullets / Redline Bug $\rightarrow$ Todoist / Linear / Markdown Vault | `ChromaSemanticRemapper`, `MicroAppletRuntime`, `CrossAppPipeEngine`, `UniversalAdapterBus` |

---

## 2. Hard Problem A — App-Agnostic Archetype Detection Engine (`ArchetypeClassifier`)

### 2.1 Why Package Allowlists Fail
A static lookup table (`"us.zoom.videomeetings" -> "zoom"`) fails in two ways:
1. **Unseen Long-Tail Apps:** It knows nothing about `com.foobnix.pro.pdf.reader` (Librera), `com.vitalbook.android` (VitalSource), `org.zotero.android`, or `com.collabora.libreoffice` — dumping an irrelevant generic fallback onto a lawyer or medical student.
2. **Multi-Mode "Super-Apps":** Modern apps change behavioral archetype *mid-session*. **Firefox** viewing Substack is `web_longform_browser`, viewing an arXiv `.pdf` is `pdf_textbook_reader`, viewing `docs.google.com` is `word_doc_editor`, and viewing a GitHub Pull Request is `ai_code_workbench:diff_review`. **Slack** is `inbox_messaging` until the user joins a Slack Huddle — at which moment camera/mic activate and it becomes `video_meeting`!

### 2.2 Six-Signal Feature Vector & Weighted Log-Odds Fusion

`ArchetypeClassifier` classifies any foreground `(packageName, activityName)` in **`< 0.4 ms`** (warm cache + live stream state) or **`< 20 ms`** (cold structural probe on Quick Settings pull-down / Draw-on-Glass clutch) using **zero hardcoded package requirements** (package patterns in `spec/app-archetypes.json` act solely as optional fast-path priors, never the sole classifier):

```
Score(archetype_k) = Prior_Static(pkg, k)
                   + W_hw   * Signal_HardwareStreams(pkg, k)
                   + W_doc  * Signal_OpenDocumentUri(task, k)
                   + W_a11y * Signal_WindowTopology(snapshot, k)
                   + W_sub  * Signal_SubModeTriggers(snapshot, chromaStats, k)
```

| Signal Plane | Android / AOSP Signal Source | Latency & Overhead | Concrete Features Extracted | Archetype Discrimination Power |
|---|---|---|---|---|
| **`S0: Security Veto`** *(Pre-Filter)* | `HardExclusionPolicy`: `WindowManager.LayoutParams.FLAG_SECURE`, `KeyguardManager.isKeyguardLocked()`, `isPassword()`, `ApplicationInfo` / finance-auth signatures | `< 0.1 ms` | Boolean `RESTRICTED_EXCLUDED` | Immediately aborts semantic readers/pipes on banking, 1Password, 2FA, biometric prompts, and DRM video. |
| **`S1: Static Capability Graph`** *(Indexed on Install/Boot)* | `PackageManager.queryIntentActivities()` across canonical MIME probes + `ApplicationInfo.category` + `PackageInfo.requestedPermissions` | `< 0.2 ms` (RAM cache invalidated on `ACTION_PACKAGE_ADDED`) | • Handles `ACTION_VIEW` `application/pdf` / `application/epub+zip`<br>• Handles `ACTION_EDIT` `.docx` / `oasis.opendocument.text`<br>• Handles `ACTION_SENDTO` `mailto:`<br>• Declares `MediaBrowserService` / `CATEGORY_AUDIO`<br>• Requests `CAMERA` + `RECORD_AUDIO` | Instantly separates unseen PDF readers (Xodo, ReadEra, Librera) from unseen Word/ODT editors (Collabora, OnlyOffice) and email clients (FairEmail, K-9) **before** opening a single window! |
| **`S2: Live Hardware & Media Streams`** *(Event-Driven)* | `AudioManager.AudioRecordingCallback` (`AUDIO_SOURCE_VOICE_COMMUNICATION`), `CameraManager.AvailabilityCallback`, `MediaSessionManager.getActiveSessions()` | `0 ms` (reactive state bitmask in `ShimRuntimeHost`) | • `isVoiceCommMicActive` (`VOICE_COMMUNICATION` stream owned by foreground UID)<br>• `isFrontCameraOpen`<br>• `hasActiveMediaSession` + `PlaybackState.actions` (`ACTION_SEEK_TO`, `ACTION_SET_PLAYBACK_SPEED`) | **Promotes ANY app (Slack Huddle, Teams, WhatsApp, Discord, WebRTC in Chrome) to `video_meeting` the instant a live call starts**, surfacing Night Light Ring & Call Notes automatically! |
| **`S3: Active Document / URI & Title Probe`** | `ActivityTaskManager` `RunningTaskInfo.baseIntent.getData()`, `AssistContent.getWebUri()`, `ContentResolver.getType(uri)`, Top Window Title | `< 2 ms` | • MIME of open `content://` URI (`application/pdf`, `...wordprocessingml.document`)<br>• Window title tokens: `\.(pdf\|docx\|epub\|md)\b`, `Page \d+ of \d+`, `p\. \d+`, `Pull Request #\d+` | Detects when **Chrome/Firefox** or **Files** opens a local textbook `.pdf` or Google Doc, dynamically shifting the active archetype! |
| **`S4: Demand-Driven A11y Topology`** *(On QS Open / Clutch Only)* | Bounded Display-0 `AccessibilityNodeInfo` structural pass (`MAX_NODES = 120`, **zero** `TYPE_WINDOW_CONTENT_CHANGED` scroll listeners!) | `8 – 18 ms` on-demand | • `opaqueCanvasRatio`: leaf `View`/`SurfaceView` covering `>= 55%` of `1184×1584` with `0` text children + page-scrubber sibling<br>• `editableRichDoc`: focused/focusable multi-line editor + formatting/review toolbar (`Track Changes`, `Accept`, `Reject`, `Comment`)<br>• `uniformRowList`: `RecyclerView` with `>= 4` checkable/timestamped rows | Distinguishes an opaque PDF page canvas (`pdf_textbook_reader`) from an editable rich contract (`word_doc_editor`) or task/inbox list (`task_calendar_planner` / `inbox_messaging`). |
| **`S5: Sub-Mode FSM`** | Fusion of `S2 + S3 + S4` + optional on-demand chroma/span check | `< 5 ms` delta | Sub-modes: `:track_changes`, `:scanned_canvas`, `:active_call`, `:diff_review`, `:sheet_music_practice` | Swaps in specialized high-leverage tiles (e.g., elevates **Redline Diff Lens** + **Voice Margin Comment** into Slot 1–2 when Word enters `:track_changes`). |

### 2.3 Dynamic Sub-Mode State Machine (Solving Multi-Mode Super-Apps)

```mermaid
stateDiagram-v2
    [*] --> BaseArchetype: TaskStackListener (<16ms)
    BaseArchetype --> video_meeting_active_call: AudioRecordingCallback(VOICE_COMM) || FrontCameraOpen
    video_meeting_active_call --> BaseArchetype: Call Stream Closed (Auto-Restore Hardware Leases)

    BaseArchetype --> pdf_textbook_reader: Open URI == application/pdf || (OpaqueCanvas >= 55% + PageScrubber)
    BaseArchetype --> word_doc_editor_redline: Review Toolbar ("Track Changes"/"Accept"/"Comment") || RevisionSpansDetected
    word_doc_editor_redline --> word_doc_editor_draft: Review Mode Exited
```

### 2.4 Zero-Dep Android Classifier Contract (`ArchetypeClassifier.java`)

```java
package com.daylight.solos.contextual.core;

import org.json.JSONObject;
import java.util.List;

/**
 * Package-agnostic behavioral archetype classifier backed by assets/app-archetypes.json
 * and live Android capability / stream / window topology signals.
 * Zero external dependencies (javac --release 11, android-33/android.jar).
 */
public final class ArchetypeClassifier {

    public static final class RuntimeSignals {
        public final String packageName;
        public final String activityName;
        public final int appCategory;              // ApplicationInfo.category
        public final List<String> handledMimes;    // Cached PackageManager MIME capabilities
        public final String openDocumentMime;      // Active content:// or window title MIME
        public final String windowTitle;
        public final boolean voiceCommMicActive;
        public final boolean frontCameraActive;
        public final boolean mediaSessionActive;
        public final boolean mediaSupportsSeek;
        public final float opaqueCanvasAreaRatio;  // 0.0f .. 1.0f from on-demand A11y topology
        public final boolean hasPageIndicatorHud;
        public final boolean hasRichDocumentEditor;
        public final boolean hasTrackChangesSignals;
        public final boolean isExcludedSecure;     // From HardExclusionPolicy
        // Constructor + builder omitted for brevity
    }

    public static final class ClassificationResult {
        public final String archetypeId;           // e.g. "pdf_textbook_reader", "word_doc_editor"
        public final String subMode;               // e.g. "track_changes", "active_call", "default"
        public final float confidence;             // 0.0f .. 1.0f
        public final List<String> matchedReasons;  // Human-inspectable audit trail ("handles application/pdf", "page HUD 142/1248")
        public final JSONObject toJson() { /* ... */ }
    }
}
```

---

## 3. Hard Problem B — Semantic Color-to-Grayscale Diff & Annotation Middleware (`ChromaSemanticRemapper`)

### 3.1 The Photometric Collision Proof on 8-Bit Monochrome LivePaper

Standard Android monochrome conversion projects sRGB `(R, G, B)` onto a single 8-bit scalar luminance $Y \in [0..255]$ via Rec.709 coefficients ($Y = 0.2126 R_{\text{lin}} + 0.7152 G_{\text{lin}} + 0.0722 B_{\text{lin}}$, gamma-encoded to perceptual lightness $L^*$):

| Real-World Knowledge-Work UI | Original RGB Color | Semantic Meaning | Naive 8-Bit Grayscale Value | Resulting Failure on LivePaper |
|---|---|---|---|---|
| **MS Word Track Changes — Insertion** | `#005A9E` (Word Corporate Blue) | Added contractual clause (`+`) | **`L75`** (`#4B4B4B`) | ** catastrophic `1-level` collision (`ΔL = 1/256`)!** Indistinguishable from deleted red text whenever strikethrough is disabled, subtle, or applied to formatting/numbering changes! |
| **MS Word Track Changes — Deletion** | `#C42B1C` (Word Redline Red) | Removed contractual clause (`-`) | **`L76`** (`#4C4C4C`) | Collides directly with `#005A9E` (`L75`) and Author-3 Teal (`#008272`, `L104`). |
| **MS Word Track Changes — Author 2** | `#7719AA` (Reviewer Purple) | Co-counsel revision | **`L64`** (`#404040`) | Indistinguishable from standard `--os-400` (`#535353`, `L83`) secondary ink. |
| **PDF Textbook 4-Color Highlights** | Yellow `#FFF59D` · Green `#C8E6C9` · Blue `#BBDEFB` · Pink `#F8BBD0` | `Def` vs `Statute` vs `Holding` vs `Exam!` | **`L243` · `L220` · `L217` · `L205`** | Green (`L220`) and Blue (`L217`) are **3 gray steps apart (`1.1%` ΔL)** — completely indistinguishable to the human eye! |
| **GitHub / Code Diff Backgrounds** | Deleted `#FFEBE9` vs Added `#E6FFEC` | Removed code vs Added code | **`L238` vs `L244`** | Only **6 gray levels apart (`2.3%` ΔL)**; washes out under bright outdoor sunlight. |

### 3.2 Key DC1 Hardware Architectural Insight: The `RGBA_8888` Framebuffer Advantage

> [!TIP]
> **Crucial Hardware Fact on Daylight DC1 (`vext_jagar`):**  
> Even though the physical DC1 LivePaper reflective LCD displays 8-bit monochrome (`256` gray levels), third-party Android apps and `SurfaceFlinger` render into standard **32-bit `RGBA_8888` `HardwareBuffer` graphic buffers** in system RAM/GPU! Monochrome scanout occurs downstream in the display pipeline.  
> **Implication:** Both AOSP `RenderEngine` (Tier C, 120 Hz zero-copy GPU) and `AccessibilityService.takeScreenshot(DEFAULT_DISPLAY)` (Tier B, demand-driven `HardwareBuffer`) have **100% lossless access to the original RGB hue angle $H$ and chroma $C$** that the human eye cannot see on the glass!

### 3.3 Dual-Plane Solution: 120 Hz `RenderEngine` Shader (Tier C) + Semantic Redline Overlay Lens (Tier A/B)

We solve chroma-to-monochrome encoding across two complementary planes so it works **today** on sideloaded/priv-app DC1 builds (Plane 2) and becomes **zero-latency 120 Hz universal compositor magic** in Sol:OS AOSP (Plane 1):

#### Plane 1 — Tier C AOSP `RenderEngine` 120 Hz Semantic Chroma Shader (`< 0.3 ms` GPU, Zero EPD Hacks)

Integrated as an `SkRuntimeEffect` inside `frameworks/native/libs/renderengine/skia/filters/SolosSemanticChromaFilter.cpp` (toggled per-window via `ArchetypeClassifier` or Quick Settings **`Monochrome Diff Clarity`** tile):

1. **Achromatic Identity Gate ($C_{\text{hsv}} < 0.08$):**
   - Any pixel with saturation $< 8\%$ (all Sol:OS `--os-0`..`--os-1000` surfaces, black/gray document typography, anti-aliased glyph edges, monochrome icons) returns its **exact unmodified luminance**. Zero font-stem thickening, zero contrast drift.
2. **Natural Photo & Video Bypass Gate:**
   - Hardware video overlays (`HAL_PIXEL_FORMAT_YCbCr_*` / `SurfaceView` media layers like Zoom video) and natural photographic bitmaps (detected via 2×2 neighbor hue-variance $\sigma_H > 28^\circ$) bypass pattern modulation completely, preserving smooth 256-level photographic halftones.
3. **Deterministic Screen-Space Procedural Pattern Encoding for High-Chroma UI Spans ($C \ge 0.14, \sigma_H \le 28^\circ$):**

| Hue Band $H$ | Source UI Semantics | Background Fill Encoding ($L > 0.72$, e.g. Highlights & Diff Rows) | Foreground Ink Encoding ($L \le 0.72$, e.g. Word Redline Text) |
|---|---|---|---|
| **Red / Crimson** (`335°..25°`) | Word Deletions, Git `-` Lines, Todoist P1, Error Spans | **`-45°` Crisp Diagonal Micro-Hatch** (`6 dp` pitch, `1 px` `L188` stroke over `L244` ground) | High-contrast dark ink (`L38`) + **1 px horizontal center strikethrough modulation** across glyph midline |
| **Blue / Indigo** (`190°..265°`) | Word Insertions (Author 1), Case Holding Highlights, Links | **Subtle Dotted Vellum Field** (`4 dp × 4 dp` `1 px` dot matrix at `L182` over `L247`) | Max-clarity primary ink (`L18` `--os-900`) + **crisp bottom double-baseline accent** |
| **Green / Emerald** (`80°..170°`) | Git `+` Lines, Statute Highlights, Success Badges | **`+45°` Forward Micro-Hatch** (`6 dp` pitch, `1 px` `L196` over `L248` — orthogonal to Red's `-45°`!) | Distinct charcoal ink (`L52` `--os-800`) |
| **Yellow / Amber** (`30°..79°`) | Primary Textbook Highlight (Definitions) | **Clean Solid `--os-150` (`L240`) Vellum Tint** bounded by `1 px` solid top/bottom edge rules at chroma boundary | Unmodified crisp dark text |
| **Pink / Purple** (`266°..334°`) | Exam-Critical Highlight / Reviewer Author 2 | **Cross-Stipple (`45° + -45°` sparse diamond dot)** (`8 dp` pitch, `L185`) | Distinct dark ink (`L28`) |

```glsl
// SolosSemanticChromaShader.sksl — AOSP RenderEngine 120Hz LivePaper Semantic Chroma Remapper
uniform shader inputTexture;
uniform float uDensity;        // DisplayMetrics.density (1.25 on 200dpi, 1.6875 on 270dpi)
uniform int uMode;             // 1 = Diff & Redline Mode, 2 = Textbook 4-Color Highlight Mode

half4 main(float2 fragCoord) {
    half4 c = inputTexture.eval(fragCoord);
    half maxC = max(c.r, max(c.g, c.b));
    half minC = min(c.r, min(c.g, c.b));
    half delta = maxC - minC;
    half lum = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));

    // Gate 1: Achromatic identity — preserve Sol:OS grayscale & black glyph stems 100% intact
    half sat = (maxC > 0.001) ? (delta / maxC) : 0.0;
    if (sat < 0.10) {
        return half4(lum, lum, lum, c.a);
    }

    // Gate 2: Local 1px neighbor chroma-coherence guard so natural photos are never hatched
    half4 cx = inputTexture.eval(fragCoord + float2(2.0, 0.0));
    if (length(c.rgb - cx.rgb) > 0.22 && lum < 0.85) {
        return half4(lum, lum, lum, c.a);
    }

    // Compute hue angle H in [0, 360)
    float hue = 0.0;
    if (delta > 0.001) {
        if (maxC == c.r) hue = mod((c.g - c.b) / delta, 6.0) * 60.0;
        else if (maxC == c.g) hue = (((c.b - c.r) / delta) + 2.0) * 60.0;
        else hue = (((c.r - c.g) / delta) + 4.0) * 60.0;
        if (hue < 0.0) hue += 360.0;
    }

    float2 dpCoord = fragCoord / max(uDensity, 1.0);
    bool isBgHighlight = (lum > 0.70);
    half outGray = lum;

    if (isBgHighlight) {
        if (hue >= 335.0 || hue <= 25.0) {
            // RED (Deleted diff / Urgent highlight): -45 deg diagonal hatch (6dp period)
            float stripe = mod(dpCoord.x - dpCoord.y, 6.0);
            outGray = (stripe < 1.0) ? half(0.73) : half(0.955);
        } else if (hue >= 80.0 && hue <= 170.0) {
            // GREEN (Added diff / Statute highlight): +45 deg orthogonal hatch (6dp period)
            float stripe = mod(dpCoord.x + dpCoord.y, 6.0);
            outGray = (stripe < 1.0) ? half(0.76) : half(0.968);
        } else if (hue >= 190.0 && hue <= 265.0) {
            // BLUE (Case holding / Comment span): crisp 4dp dot stipple
            bool dotPx = (mod(dpCoord.x, 4.0) < 1.1) && (mod(dpCoord.y, 4.0) < 1.1);
            outGray = dotPx ? half(0.71) : half(0.965);
        } else if (hue > 265.0 && hue < 335.0) {
            // PINK / PURPLE (Exam critical / Author 2): 7dp sparse diamond cross-dot
            bool d1 = (mod(dpCoord.x + dpCoord.y, 7.0) < 0.9) && (mod(dpCoord.x - dpCoord.y, 7.0) < 0.9);
            outGray = d1 ? half(0.66) : half(0.95);
        } else {
            // YELLOW / AMBER (Standard highlight): calm solid --os-150 vellum tint
            outGray = half(0.94);
        }
    } else {
        // High-chroma foreground ink (e.g. Word Redline Red vs Blue text): force distinct perceptual luminance rungs
        if (hue >= 335.0 || hue <= 25.0) {
            // Deletion Red Ink -> mid-dark L88 + subtle horizontal scanline notch so it visibly differs from Blue
            outGray = (mod(dpCoord.y, 3.0) < 0.8) ? half(0.42) : half(0.24);
        } else if (hue >= 190.0 && hue <= 265.0) {
            // Insertion Blue Ink -> crisp deep --os-900 ink (L18)
            outGray = half(0.08);
        } else if (hue > 265.0 && hue < 335.0) {
            // Reviewer 2 Purple Ink -> calibrated --os-400 (L83)
            outGray = half(0.32);
        }
    }
    return half4(outGray, outGray, outGray, c.a);
}
```

#### Plane 2 — Tier A/B Semantic Redline & Annotation Overlay Lens (`chroma_diff_lens` — Works Today in APK & PWA)

For lawyers in **Microsoft Word / Google Docs** and students in **PDF Readers** on today's sideloaded APK or `/system_ext` priv-app (without flashing a custom `RenderEngine`):

1. **Dual-Source Diff Extraction (`< 45 ms` Demand-Driven):**
   - **Source 1 — Rich A11y Spans & Revision Descriptions:** Traverses visible `AccessibilityNodeInfo` text (`CharSequence` carrying Parcelable `ForegroundColorSpan`, `BackgroundColorSpan`, `StrikethroughSpan`, `UnderlineSpan`) plus Word/Docs accessibility announcements (`"Inserted by Opposing Counsel: ..."`, `"Deleted: ..."`, `"Has comment from Sarah Chen"`).
   - **Source 2 — Non-Secure `RGBA_8888` Screenshot Chroma Clustering:** When the document renders onto an opaque canvas, runs a fast `4×`-subsampled HSV chroma pass over `AccessibilityService.takeScreenshot(DEFAULT_DISPLAY)` (strictly gated by `HardExclusionPolicy`), clustering bounding boxes of Red (`H ∈ [335°,25°]`), Blue (`H ∈ [190°,265°]`), Green (`H ∈ [80°,170°]`), and Yellow/Pink highlight regions.
2. **Monochrome Visual Re-Projection Over or Beside the Document:**
   - Draws **touch-passthrough monochrome semantic markers** aligned to detected change bounding boxes (`[+ INS]` double-underline callout pill in `--os-900`, `[− DEL]` strikethrough badge in `--os-50` w/ `1.5dp` dashed border, `[💬 CMT]` margin flag) OR docks a **Calm Sol:OS Redline Digest Card** listing every visible tracked change on the current page:
     - `§ 4.2 Liability Cap`: **`[− DELETED]`** *"exceeding twelve (12) months of fees"* $\rightarrow$ **`[+ INSERTED · Opposing Counsel]`** *"exceeding three (3) months of fees"*
     - Action Row: **`[↑ Prev]`** · **`[↓ Next]`** · **`[🎙 Dictate Margin Comment]`** · **`[↗ Pipe Obligations]`**

---

## 4. Hard Problem C — Universal Document-Anchor & Spatial Region Middleware (`DocumentRegionExtractor`)

### 4.1 The Real-World Problem: Opaque PDF Canvases & Lost Page Provenance

When a student circles a Krebs-cycle diagram or Fourier-transform equation on **Page 142 of a PDF textbook in Xodo or ReadEra** (or a lawyer circles Clause 4.2 in Adobe Acrobat / Word), naive Accessibility scrapers return **nothing**:
- PDF engines (`Pdfium`, `MuPDF`, Adobe C++, Kindle KFX) rasterize pages directly onto a single full-screen `SurfaceView` or custom `View` canvas with **zero child `AccessibilityNodeInfo` text nodes**.
- Turning on TalkBack `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` to force virtual PDF nodes is **strictly forbidden on DC1** (`Invariant S6` — it degrades OS-wide keyboard/stylus latency above `16 ms` and hijacks single-finger scrolling).
- Furthermore, capturing *only* OCR text mangles mathematical notation ($\nabla \times \mathbf{E} = -\frac{\partial \mathbf{B}}{\partial t}$) and loses diagrams, while capturing *only* a screenshot loses searchable text and **loses which book and page number it came from**!

### 4.2 Four-Source Hybrid Region & Anchor Pipeline (`< 350 ms` Total Budget)

```mermaid
flowchart LR
    LASSO["User Wacom Stroke\n(Draw-on-Glass boundsPct)"] --> G["HardExclusionPolicy\n(Block FLAG_SECURE / Banking)"]
    G --> P1["1. Chrome HUD Harvester (<12ms)\nToolbar/Scrubber A11y Nodes:\ndocTitle, page=142/1248, § heading"]
    G --> P2["2. Open SAF / URI Vector Probe (<40ms)\nIf content:// PDF/DOCX lease exists:\nLossless Unicode + PDF Page Coords"]
    G --> P3["3. Native 1184x1584 Grayscale Crop (<90ms)\nPaper-White Leveling -> 8-bit PNG\n+ Prose vs Equation vs Diagram Classifier"]
    P2 & P3 --> OCR["4. Scoped On-Device OCR (<220ms)\n(Run ONLY if P2 unavailable & region has text)"]
    P1 & P2 & P3 & OCR --> BUNDLE["CapturedDocumentRegion\n{ pngCropUri, cleanText, regionKind,\n  solos://doc-anchor/v1 URI }"]
```

1. **Stage 1 — Chrome HUD Metadata Harvester (`< 12 ms`):**
   - Even when a PDF/ebook canvas is 100% opaque, **95%+ of reader apps render native Android `TextView` chrome** in their top toolbar or bottom page scrubber (or window title).
   - `DocumentRegionExtractor` scans only the top `12%` and bottom `10%` chrome bands (`<= 40` A11y nodes) against universal pagination & title grammars (`Page (\d+) of (\d+)`, `(\d+)\s*/\s*(\d+)`, `p\.\s*(\d+)`, `Loc\s*(\d+)`, `([\w\- .]+\.(?:pdf|docx|epub))`) to harvest `{ documentTitle, pageNumber, totalPages, chapterOrSection }` instantaneously.
2. **Stage 2 — Open-URI / SAF Vector Layer Probe (`< 40 ms`, Zero-OCR Lossless Tier B/C Path):**
   - When the user opened the document from Sol:OS Files, Obsidian Vault, Zotero folder, or granted a one-time Storage Access Framework (`DocumentsContract`) read lease on their `Textbooks/` or `Contracts/` directory, Sol:OS holds a read-only `ParcelFileDescriptor` to the underlying `.pdf` or `.docx`.
   - Using `pageNumber` from Stage 1 + viewport scroll bounds, `DocumentRegionExtractor` extracts **100% lossless Unicode text** directly from the PDF text stream / DOCX XML (`word/document.xml`, including `<w:ins>` and `<w:del>` Track Changes author & timestamp attributes!).
3. **Stage 3 — Native `1184 × 1584` Grayscale Pixel Crop + Paper-White Adaptive Leveling (`< 90 ms`):**
   - Crops the Display-0 non-secure screenshot strictly to `boundsPct` (never downscaling through `1200 × 1600`, preserving razor-sharp DC1 glyph stems).
   - **LivePaper Adaptive Paper-White Normalization:** Scanned academic PDFs often have muddy gray `L225` backgrounds. The cropper maps the 90th-percentile background luminance cleanly to `#FFFFFF` (`--os-0`) and stretches foreground ink to `#1A1A1A` (`--os-900`), producing a print-grade 8-bit grayscale PNG (`filesDir/doc_crops/crop_<sha256_12>.png`, typically `18–45 KB`).
   - **Deterministic Region-Kind Classifier:**
     - `DIAGRAM_OR_FIGURE`: High multi-directional stroke/contour variance, sparse horizontal text baseline periodicity $\rightarrow$ defaults Anki pipe to **Image Card / On-Glass Image Occlusion** (allowing the student to tap 1–3 labels on the cropped figure to place `--os-900` `[ ? ]` occlusion masks before tapping `Commit to Anki`!).
     - `EQUATION_OR_FORMULA`: High density of sub/superscript vertical offsets and math operators ($\sum, \int, \partial, \rightarrow, \le$) $\rightarrow$ attaches **both** crisp equation PNG **and** text/LaTeX representation so Anki never shows mangled OCR gibberish!
     - `PROSE_CLAUSE`: Regular horizontal baseline periodicity $\rightarrow$ runs Stage 4 local OCR (if Stage 2 lossless stream wasn't present) and enables Cloze deletion / Redline diffing.

### 4.3 Canonical `solos://doc-anchor/v1` URI Specification & Self-Healing Re-Opener

Every extracted highlight, figure crop, Anki card, Obsidian note, or contract obligation carries a standardized, app-independent **Dual-Anchored Document URI**:

```text
solos://doc-anchor/v1?doc=<sha256_16_or_slug>
  &title=Organic_Chemistry_Clayden.pdf
  &uri=content%3A%2F%2Fcom.android.externalstorage.documents%2Fdocument%2Fprimary%253ATextbooks%252FClayden.pdf
  &pkg=com.xodo.pdf.reader
  &page=142
  &rect=0.140,0.280,0.720,0.310
  &exact=nucleophilic%20addition%20to%20the%20carbonyl%20group
  &prefix=Chapter%206%20%C2%B7%20
```

**Why Dual Spatial + W3C `TextQuoteSelector` Anchoring Is Indestructible:**
1. **Scanned PDFs / Pure Diagrams (No Text Layer):** Re-hydration resolves `(uri, page=142)` and flashes a calm `1.5s` monochrome ghost-reticle over `rect=0.14,0.28,0.72,0.31` so the student's eye lands straight on the exact diagram on Page 142!
2. **Living Word Contracts (Pages Shift as Clauses Are Added):** When Clause 4.2 shifts from Page 14 to Page 15 in `MSA_v5.docx`, W3C `TextQuoteSelector` (`prefix + exact`) relocates the exact sentence cleanly without breaking the citation!
3. **Reader-App Independence:** Tapping a `solos://doc-anchor/v1` link in Anki or Obsidian dispatches `Intent(Intent.ACTION_VIEW, contentUri)` passing universal page extras (`"page"` [1-based/0-based adapter], `EXTRA_PAGE_NUMBER`, PDF fragment `#page=142`). If the student switched from Adobe Reader to ReadEra last month, Sol:OS opens `Clayden.pdf` at Page 142 in ReadEra seamlessly!

---

## 5. Hard Problem D — Universal Adapter Bus (4-Tier Bridge Fallback Ladder)

To guarantee that **every** third-party Android app works reliably — without ever resorting to brittle, unsafe multi-step UI auto-clicking (`memo-4-adversarial-feasibility.md` §1.2) — all inbound mutations (Pillar 1) and outbound pipes (Pillar 4) route through **`UniversalAdapterBus`**.

### 5.1 The 4-Tier Capability Negotiation & Fallback Ladder

```mermaid
flowchart TD
    REQ["Staged User Mutation / Output Pipe\n(Taint-Checked & User-Confirmed)"] --> T1{"Tier 1 Available?\nAuthenticated Structured API\n(SystemOAuthVault / Local Loopback)"}
    T1 -->|"YES"| E1["Execute Transactional API Call\n(Todoist REST, MS Graph Word/Cal, GCal, Notion, GitHub)\n+ Persist Offline Outbox + Exact Resource Undo ID"]
    T1 -->|"NO / Unconfigured"| T2{"Tier 2 Available?\nNative Android OS IPC\n(ContentProvider / SAF / MediaSession / Intent / NotifAction)"}
    T2 -->|"YES"| E2["Execute Local OS Contract (<15-40ms, 100% Offline)\n(CalendarContract, AnkiDroid Provider + Media PNG,\nSAF Obsidian .md Append, TransportControls, ACTION_SEND_MULTIPLE)"]
    T2 -->|"NO / Sealed App"| T3{"Tier 3 Safe & Verified?\nSingle-Node Guarded A11y Semantic Action\n(Focused EditText SET_TEXT / 100%-Matched Anchor)"}
    T3 -->|"YES (Non-Destructive Stage Only)"| E3["Stage Text into Focused Input Field\n(e.g. Word Comment Box / ChatGPT / Slack Composer)\nNEVER Auto-Tap Send / Delete / Pay!"]
    T3 -->|"NO / Selector Miss"| E4["Tier 4 Universal Floor (100% Guaranteed)\nMount 36dp Floating 'Drop Staged Payload' Vellum Pill\n+ 60s Sensitive-Flagged TTL Clipboard + Target App Launch"]
```

### 5.2 Complete 4-Tier Fidelity, Undo & Safety Contract

| Tier | Mechanism & Real Examples | Typical Latency | Offline Support | Undo Fidelity | Hard Safety & Anti-Fragility Rules |
|---|---|---|---|---|---|
| **Tier 1: Direct Structured API** | • **Todoist REST v1** (`/tasks`, `/uploads`, `/comments` w/ `X-Request-Id`)<br>• **Microsoft Graph** (`/drive/items/{id}/workbook` or Word comments / To Do / Outlook)<br>• **Notion API** / **Linear GraphQL** / **GitHub Issues**<br>• **AnkiConnect** local loopback | `80 – 260 ms` (`< 10 ms` queued to local Outbox) | **Yes** (Durable SQLite/JSON Outbox replays w/ idempotency key on reconnect) | **100% Exact Rollback** (`DELETE` / patch prior resource snapshot by returned ID) | Tokens stored exclusively in `/system_ext` `AndroidKeyStore`-backed `SystemOAuthVault`; `TaintFlowGuard` pins exact endpoint domain (`CONTROL_SLOT` immune to screen text). |
| **Tier 2: Native Android OS IPC & SAF** | • **`CalendarContract.Events`** (`content://com.android.calendar`)<br>• **AnkiDroid `ContentProvider`** (`content://com.ichi2.anki.flashcards/notes` + cropped PNG copied via `FileProvider` into `collection.media`)<br>• **SAF `DocumentsContract`** (atomic Markdown + image crop append into **Obsidian** / **Logseq** / **Zotero** folder)<br>• **`MediaController.TransportControls`** (`seekTo`, `setPlaybackSpeed`)<br>• **`Notification.Action`** (`RemoteInput` reply / archive)<br>• **`ACTION_PROCESS_TEXT` / `ACTION_SEND_MULTIPLE`** | **`8 – 35 ms`** | **100% Offline Native** | **Exact URI Rollback** (`ContentResolver.delete(createdUri)` for Calendar/Anki/SAF file append offset) | Probes capability bitmasks before dispatch (e.g., checks `(playbackState.getActions() & ACTION_SEEK_TO) != 0` on Spotify/YouTube so free/Connect sessions degrade cleanly with an honest badge instead of failing silently!). |
| **Tier 3: Scoped Guarded A11y Action** | • `ACTION_SET_TEXT` staging dictated margin comment into **MS Word's** open comment `EditText`<br>• `ACTION_SET_TEXT` staging prompt framing into **ChatGPT / Claude**<br>• Single verified button toggle (`onWriteSelectorMiss: "prompt_user_rebind"`) | `20 – 55 ms` | **100% Offline Native** | **Input Buffer Restore** (caches prior `EditText` text for 1-tap revert) | **HARD BAN** on multi-step UI navigation, coordinate tap injection (`dispatchGesture` click-bots), scrolling `RecyclerView` batch-clicking, or auto-firing destructive/outbound verbs (`Send`, `Delete`, `Trash`, `Purchase`, `Leave`). |
| **Tier 4: Human-Assisted Staging Pill & TTL Clipboard** | • Sealed enterprise Word tenant, DRM VitalSource textbook, Westlaw WebView, WhatsApp, or any unknown app lacking Tiers 1–3 | **`< 12 ms`** | **100% Offline Native** | **1-Tap Clear Pill & Clipboard Wipe** | Copies formatted payload (text + `ClipData` image URI if supported) with `ClipDescription.EXTRA_IS_SENSITIVE = true` and a **60-second auto-purge TTL**, while mounting a tiny floating `[Paste Staged Redline ↗]` vellum chip over the target app. **Zero silent dead-ends across 3M+ apps.** |

### 5.3 Standardized `AdapterReceipt` Schema

Every adapter execution returns a transparent `AdapterReceipt` (persisted in `MemoryVaultStore.PipeExecutionRecord`) so the user and verifier always know *which* tier ran:

```json
{
  "targetSink": "anki",
  "targetArchetype": "flashcard_spaced_rep",
  "tierResolved": 2,
  "channel": "content_provider:com.ichi2.anki.flashcards",
  "fallbackChainAttempted": ["tier1:anki_connect_unconfigured", "tier2:ankidroid_provider_ok"],
  "attachedMediaUris": ["file:///data/user/0/com.daylight.solos.contextual/files/doc_crops/crop_9f41c2a08b12.png"],
  "docAnchorUri": "solos://doc-anchor/v1?doc=clayden_orgchem&pkg=com.xodo.pdf.reader&page=142&rect=0.14,0.28,0.72,0.31",
  "createdResourceUri": "content://com.ichi2.anki.flashcards/notes/1735521094",
  "deterministicUndoAvailable": true,
  "latencyMs": 19
}
```

---

## 6. Hard Problem E — Zero-Overfit Architecture Checklist (Concrete Code Audit & Enforcement)

To prevent our own `android/`, `web/`, and `spec/` codebase from regressing into hardcoded `if (app === 'zoom')` demo spaghetti, **every engineer and auditor MUST enforce the following 7 concrete code contracts**:

### 6.1 Concrete Code Audit of Existing 8-App Overfitting Seams (Action Required)

| # | File & Exact Location | Current Overfit Pattern Detected | Required Generalized Replacement | Owner |
|---|---|---|---|---|
| **1** | [`spec/solshim-v2.schema.json`](../../spec/solshim-v2.schema.json#L178-L221) | `target.matchMode` only allows `["exact", "regex", "category", "any"]` with 11 narrow categories; missing `pdf_textbook_reader`, `word_doc_editor`, `subMode`, `chroma_diff_lens`, and `doc_region_anchor`. | Add `"archetype"` to `target.matchMode` (`target.archetypes[]` matching all 10 canonical IDs in `spec/app-archetypes.json` + optional `target.subModes[]` like `"track_changes"`, `"active_call"`), add `"chroma_diff_lens"` & `"doc_region_card"` to `ViewTransform`, and add `docAnchor` to `OutputPipeSpec`. | `@schema-v2-neon` |
| **2** | [`ShimRegistryStore.java`](../../android/src/com/daylight/solos/contextual/store/ShimRegistryStore.java#L155-L164) & `#L610-L743` | `getProfileForPackage(pkg)` falls straight from `baselineByAppId` (8 apps) into `buildFallbackProfile(pkg)`, which gives **every** unknown app (`com.microsoft.office.word`, `com.xodo.pdf.reader`, `md.obsidian`) the exact same 6 generic tiles (`Light Ring`, `25m Timer`, `Quick Notes`, `Ruler`, `Calm Focus`, `Voice`). | Implement **3-Stage Profile Resolution**:<br>`1. Exact App Pack (contextual-shortcuts.json)` $\rightarrow$<br>`2. Archetype Profile (android/assets/app-archetypes.json via ArchetypeClassifier)` $\rightarrow$<br>`3. Minimal Universal Fallback`.<br>Opening `com.microsoft.office.word` MUST resolve `word_doc_editor` (Redline Diff Lens, Voice Margin Comment, Obligation → Calendar/Todoist Pipe, Clause Compare, Focus Mat)! Opening `com.xodo.pdf.reader` or `org.readera` MUST resolve `pdf_textbook_reader` (Diagram/Equation → Anki Crop, 4-Color Highlight Remapper, Page-Anchored Notes, Concept Map)! | `@android-io-integrator` |
| **3** | [`SemanticScreenReader.java`](../../android/src/com/daylight/solos/contextual/io/SemanticScreenReader.java#L239-L251) | `inferAppId(String packageName)` has an 8-branch `if (pkg.contains("zoom")) ... return "generic"` switch. | Delegate package-to-archetype resolution to `ArchetypeClassifier` (or enrich `ScreenSnapshot` with `archetypeId` + `subMode` + `pageAnchorHint`) while keeping `HardExclusionPolicy` (`isPackageBlocked` + `isSecureWindow`) as Gate #0. | `@android-io-integrator` / `@io-view-neon` |
| **4** | [`CrossAppPipeEngine.java`](../../android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java#L626-L757) | `extractEntities` branches on app-named constants (`PIPE_KINDLE_TO_ANKI`, `PIPE_ZOOM_TO_TODOIST_MEMORY`) with hardcoded book/Rachel fallback strings when context keys are absent. | Dispatch strictly by **Archetype-Agnostic `extractorKind`** (`"cloze_or_occlusion_card"`, `"redline_obligations"`, `"meeting_takeaways"`, `"email_schedule_task"`, `"citation_markdown_clip"`), accepting `docAnchorUri` + `croppedImageUri` from *any* `pdf_textbook_reader` or `word_doc_editor`! | `@android-io-integrator` / `@io-output-neon` |
| **5** | [`AiShimSynthesizer.java`](../../android/src/com/daylight/solos/contextual/ai/AiShimSynthesizer.java#L120-L158) & [`web/js/ai-composer.js`](../../web/js/ai-composer.js) | Prompt synthesis checks app IDs rather than active `archetype` capabilities when choosing default `ViewTransform`, `MicroApplet`, or `OutputPipe` templates. | Pass `{ appProfile, archetypeProfile, activeSubMode }` into `synthesize()` so asking *"make the red and blue track changes readable"* in Collabora/Word/Docs synthesizes `chroma_diff_lens`, and *"send diagram crops to Anki"* in Xodo/ReadEra/Adobe synthesizes `doc_region_to_anki`! | `@android-io-integrator` & `@pwa-io-integrator` |
| **6** | [`web/js/store.js`](../../web/js/store.js) & [`web/js/app-simulator.js`](../../web/js/app-simulator.js) | Simulator only models the 8 original apps and resolves tiles solely from `catalog.apps[appId]`. | Load `web/data/app-archetypes.json` alongside `contextual-shortcuts.json`; expose `api.classifyArchetype(pkgOrAppId, runtimeSignals)` for *any* arbitrary package string; include **MS Word (Track Changes Contract Redline)** and **PDF Textbook (Organic Chemistry / Physics Diagram + 4-Color Highlights)** as live interactive archetype showcase apps! | `@pwa-io-integrator` |
| **7** | `web/` & `android/` View / Pipe Dispatchers | Risk of scattering `if (appId === 'word')` or `if (appId === 'pdf')` checks when adding Word & PDF support (e.g. `web/js/store.js:764-765` aliasing `aid === 'word'` to `'email'` in `openVoiceCommander`). | **CRITICAL TRAP GUARD:** Do **NOT** fix the "8-app overfit" by turning it into a "10-app overfit" (`if (appId === 'word')`)! Key every new view lens (`redline_diff`, `doc_region_card`), voice domain (`config.exampleCommands` / `domainGrammar`), and pipe (`doc_region_to_anki`, `doc_obligations_to_calendar_todoist`) off **`archetypeId` / `lensKind` / `extractorKind` / `tile.shim.config`**, so testing with `com.collabora.libreoffice` or `org.readera` exercises the exact same code path as `com.microsoft.office.word` and `com.xodo.pdf.reader`! | All Engineers |

### 6.1.1 Live Cross-Layer Contract Audit of `spec/app-archetypes.json` (4 Surgical Fixes)

Auditing [`spec/app-archetypes.json`](../../spec/app-archetypes.json) and [`00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md`](./00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md) against `android/` and `web/` uncovered four concrete shallow-generalization seams that must remain aligned 1:1:

1. **`targetSinks` vs. `sinks` Key Alignment (`spec/app-archetypes.json` ↔ `CrossAppPipeEngine`):** All 11 archetype pipes in `spec/app-archetypes.json` declare `"targetSinks": [...]`, whereas `CrossAppPipeEngine.PipeSpec.fromJson()` reads `"sinks"`. Both `spec/app-archetypes.json` (emit `"sinks"` alongside `"targetSinks"`) and `PipeSpec.fromJson()` / `SolOSIOOutput` (accept `sinks || targetSinks`) should normalize both keys so unseen archetype apps (`org.readera`, `com.microsoft.office.word`) never drop `anki`, `calendar`, or `todoist` sinks!
2. **`lensKind: "redline_diff"` vs. `"redline_diff_lens"` Parity (`spec/app-archetypes.json` ↔ `solshim-v2.schema.json` ↔ `ViewTransformEngine` / `SolOSIOView`):** `spec/app-archetypes.json` (`word_redline_diff_lens`, `code_diff_lens`) emits `"lensKind": "redline_diff"`, `solshim-v2.schema.json` enumerates `"redline_diff_lens"`, and `ViewTransformEngine` / `io-view-engine.js` must explicitly recognize `"redline_diff"` / `"redline_diff_lens"` (rendering monochrome `[+ INS]` double-underline, `[− DEL]` strikethrough, and `[OP]`/`[AK]` author margin pills rather than falling through to a generic email card).
3. **Archetype `appletId` Preset Resolution (`spec/app-archetypes.json` ↔ `MicroAppletRuntime` / `SolOSIOApplet`):** `spec/app-archetypes.json` references `"anki_hesitation_sparkline"` (vs. runtime preset `"anki_hesitation_coach"`), `"word_redline_triage"`, `"pdf_study_pacer"`, and `"code_review_gate"`. Runtimes must alias `"anki_hesitation_sparkline" -> "anki_hesitation_coach"` and deterministically synthesize/resolve bounded state-machine specs for `"word_redline_triage"`, `"pdf_study_pacer"`, and `"code_review_gate"`.
4. **Dynamic Runtime Sub-Mode Promotion Beyond Static Package Substrings (`ArchetypeClassifier`):** `ArchetypeClassifier.classifyPackage(pkg)` currently evaluates package strings alone (and groups `md.obsidian` / `notion.id` under `word_doc_editor` and `org.zotero.android` / `powerpoint` under `pdf_textbook_reader`). Adding `classify(pkg, activeVoiceOrCam, openMime, hasMediaSession, a11ySignals)` ensures multi-mode apps promote dynamically (e.g., **Slack Huddle** $\rightarrow$ `video_meeting` surfacing Light Ring; **Firefox viewing `.pdf`** $\rightarrow$ `pdf_textbook_reader`; **Obsidian viewing `.pdf` vs `.md`** $\rightarrow$ context-accurate archetype).

### 6.2 Automated CI Zero-Overfit Verification Gate (`check-zero-overfit`)

Every PR and build verification pass must run these four structural assertions:

1. **Unseen-Package Generalization Test (`SmokeTest.java` & PWA Unit Test):**
   - Pass **10 brand-new package names that do NOT appear anywhere in `contextual-shortcuts.json`** (e.g., `org.readera`, `com.foobnix.pro.pdf.reader`, `com.collabora.libreoffice`, `org.zotero.android`, `com.zubersoft.mobilesheetspro`, `com.microsoft.teams`, `com.Slack` + `voiceCommMicActive=true`, `org.mozilla.firefox` + `openDocumentMime="application/pdf"`, `com.chase.sig.android` [must **HARD BLOCK**], `com.x8bit.bitwarden` [must **HARD BLOCK**]).
   - Assert each non-sensitive unseen package resolves a non-generic **Archetype Profile** (`isArchetypeMatched == true`) with domain-accurate 4-pillar tools, while banking/password packages return `blocked == true`.
2. **No App-Name Branching in Middleware Engines:**
   - Grep audit across `io/` and `engine/` ensuring middleware dispatch switches strictly on **capability / modality / lensKind / extractorKind / sinkKind / archetypeId**, never on brand names (`zoom`, `kindle`, `spotify`, `word`, `xodo`).
3. **100% Parity Between `spec/app-archetypes.json`, `android/assets/app-archetypes.json`, and `web/data/app-archetypes.json`:**
   - Byte-identical SHA-256 checksum across all three locations (mirroring `contextual-shortcuts.json` sync discipline).
4. **LivePaper Hardware Purity Check:**
   - Zero `ACTION_REFRESH_SCREEN`, zero waveform/e-ink flash delays, zero `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` or `FLAG_REQUEST_FILTER_KEY_EVENTS`, and 100% `--os-0`..`--os-1000` grayscale tokens across every new archetype lens (`chroma_diff_lens`, `doc_region_card`) and staging sheet.

---

## 7. Top 5 Generalized Middleware Insights (Executive Summary)

1. **Factor $N$ Apps $\times$ $M$ Goals Through Dynamic Behavioral Archetypes + Sub-Modes (Not Static Package Lists):** An app is not a static noun; it is a live state machine. Fusing 6 zero-allowlist signals (`PackageManager` MIME capabilities, live `AudioRecordingCallback`/`CameraManager`/`MediaSession` streams, open `content://` SAF URIs, and demand-driven A11y topology) lets Sol:OS classify unseen apps (`ReadEra`, `Collabora`, `VitalSource`, `MobileSheets`) *and* promote multi-mode super-apps mid-session (e.g., **Slack $\rightarrow$ Huddle** automatically becoming `video_meeting` and offering **Night Light Ring**, or **Firefox $\rightarrow$ arXiv PDF** becoming `pdf_textbook_reader`).
2. **Exploit DC1's Hidden `RGBA_8888` Framebuffer to Cure 8-Bit Monochrome Chroma Collisions at 120 Hz:** On an 8-bit reflective LCD, MS Word's Deletion Red (`#C42B1C`, `L76`) and Insertion Blue (`#005A9E`, `L75`) collide within `1/256` luminance level, and 4-color textbook highlights wash into indistinguishable pale gray. Because Android renders full RGB into `HardwareBuffer` RAM *before* monochrome panel scanout, Sol:OS's `ChromaSemanticRemapper` (`RenderEngine` 120 Hz `SkRuntimeEffect` shader + Tier A/B Redline Span/Cluster Lens) translates invisible hue angles into crisp monochrome hatch patterns, double-underlines, strikethroughs, and margin author pills — while leaving black glyph stems (`sat < 0.10`) and photos/video (`SurfaceView`) 100% untouched.
3. **Dual-Anchor Spatial Extraction (`Pixel Crop + W3C TextQuoteSelector + solos://doc-anchor/v1`) Defeats Opaque PDF Canvases Without `TOUCH_EXPLORATION`:** PDF textbooks (`Pdfium`/`MuPDF` in Xodo, ReadEra, Librera) expose zero paragraph A11y nodes unless `TOUCH_EXPLORATION` is forced on (which ruins `<16 ms` DC1 input latency). Combining **Chrome HUD page harvesting (`<12 ms`)**, **SAF vector PDF/DOCX stream probing (`<40 ms`)**, and **adaptive paper-white leveled `1184×1584` grayscale crops (`<90 ms`)** lets a single stylus circle capture both a print-crisp equation/diagram PNG (with on-glass Anki Image Occlusion!) and a self-healing `Page 142` deep-link anchor.
4. **A 4-Tier Universal Adapter Bus Eliminates Fragile UI Auto-Clicking While Guaranteeing a 100% Floor Across 3M+ Apps:** Every write/pipe negotiates cleanly down **Tier 1 (OAuth REST / Graph API w/ Offline Outbox & Exact Undo)** $\rightarrow$ **Tier 2 (Local OS `ContentProvider` / `CalendarContract` / AnkiDroid `flashcards`+`media` / SAF Obsidian Markdown / `MediaSession` w/ `ACTION_SEEK_TO` bitmask check)** $\rightarrow$ **Tier 3 (Read-Verified Single-Node `ACTION_SET_TEXT` Staging — never auto-clicking Send/Delete)** $\rightarrow$ **Tier 4 (36dp Floating "Drop Payload" Vellum Pill + 60s `EXTRA_IS_SENSITIVE` TTL Clipboard)**. Every app gets its highest safe fidelity with zero brittle screen-puppeteering.
5. **Anti-Overfit Discipline Must Be Architectural (`extractorKind` / `lensKind` / `archetypeId`), Never "10 Hardcoded Apps Instead of 8":** Adding Word and PDF support by writing `if (app === 'word' || app === 'xodo')` repeats the exact error Anjan warned against. Keying `ShimRegistryStore`, `AiShimSynthesizer`, `ViewTransformEngine`, and `CrossAppPipeEngine` strictly off `app-archetypes.json` capabilities and modality contracts ensures the 11th, 50th, and 1,000th app a Daylight user installs works out of the box.
