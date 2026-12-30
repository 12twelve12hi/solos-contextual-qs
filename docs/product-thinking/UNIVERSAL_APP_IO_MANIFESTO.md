# The Universal App I/O Manifesto: Sol:OS & the Post-App-Silo Operating System

**Authored by:** The 4-Carbon Product Think Tank & Advisory Council  
- **`carbon-vision-positive`** *(Convener — Positive Product Vision & Universal App-Reshaping Strategy)*
- **`carbon-ux-interaction`** *(Universal I/O Modalities & Spatial Direct-Manipulation Grammar)*
- **`carbon-security-sandbox`** *(Zero-Trust Personal I/O Sandbox & Data-Flow Privacy Architecture)*
- **`carbon-adversary`** *(Adversarial Android/AOSP Feasibility, Latency Physics & Anti-Bloat Stress Test)*

**Stage-1 Independent Source Memos:**
- [memo-1-positive-vision.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/think-tank/memo-1-positive-vision.md) — From Patching Hardware to the Post-App-Silo OS
- [memo-2-interaction-language.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/think-tank/memo-2-interaction-language.md) — Point, Speak, Sculpt: One Calm Human Grammar for Universal App I/O
- [memo-3-sandbox-privacy.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/think-tank/memo-3-sandbox-privacy.md) — Zero-Trust Personal I/O Sandbox & Data-Flow Privacy Architecture
- [memo-4-adversarial-feasibility.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/think-tank/memo-4-adversarial-feasibility.md) — Ruthless Adversarial Feasibility & Anti-Bloat Stress Test

**Companion Engineering Specifications & Schemas:**
- [spec/solshim-v2.schema.json](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/spec/solshim-v2.schema.json) · [spec/app-archetypes.json](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/spec/app-archetypes.json) · [TEAM_PRODUCT_THESIS.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/product-thinking/TEAM_PRODUCT_THESIS.md)
- [00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md) · [01-NEW-INPUT-LAYER.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/01-NEW-INPUT-LAYER.md) · [02-NEW-VIEW-TRANSFORM-LAYER.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/02-NEW-VIEW-TRANSFORM-LAYER.md) · [03-MICRO-APPLET-SANDBOX.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/03-MICRO-APPLET-SANDBOX.md) · [04-NEW-OUTPUT-CROSS-APP-PIPES.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/04-NEW-OUTPUT-CROSS-APP-PIPES.md) · [05-INTERACTION-AND-ITERATION-LANGUAGE.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/05-INTERACTION-AND-ITERATION-LANGUAGE.md) · [06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md) · [07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/docs/universal-io/07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md)

**Hardware Grounding:** Daylight Computer DC1 (`vext_jagar`) — **60–120 Hz LivePaper Reflective/Transflective LCD** (`1184 × 1584` active logical viewport, 8-bit 256-level grayscale `--os-0`..`--os-1000`, dual paper-white + pure-amber frontlight `256..511`, Wacom EMR stylus with barrel button, `<16 ms` physical input response, **zero E-Ink / EPD workarounds**).

---

## Executive Thesis: Beyond Patching Hardware — The Post-App-Silo Operating System

In Wave 1, we entered through an immediate physical door: third-party Android apps were built for glaring RGB phones and fat thumbs, so we built the **Zoom Night Light Ring** (compensating for low dark-room reflective luminance) and the **Todoist Stylus Ink Checklist** (honoring DC1's 120 Hz Wacom EMR pen).

Those remain beloved signature tools. **But mistaking those hardware compensations for the product's ceiling mistakes the beachhead for the continent.**

Even at noon in bright sunlight—or on any screen on Earth where zero hardware "patching" is needed—using third-party software today is profoundly broken. For fifteen years, the iOS and Android **Sealed Appliance Model** has shipped every app as a fused, take-it-or-leave-it monolith bundling four things that never belonged locked together:
1. **A live domain & sync engine** (Spotify's 100M-track stream, Gmail's mail threads, Todoist's task graph, Kindle's library, Microsoft Word's `.docx` redline model, Xodo's PDF renderer).
2. **One lowest-common-denominator input surface** optimized for five-second thumb taps.
3. **One vendor-monopolized view layout** laced with engagement hooks, unread counters, and algorithmic distractions.
4. **A walled output silo** where the human nervous system serves as the unpaid copy-paste bus shuttling commitments, citations, and flashcards across eight corporate silos.

**Our joint conviction across all four Carbon perspectives:**

> **Sol:OS + AI is the world's first *Universal Third-Party App I/O & Transformation Layer*.**
>
> Without begging vendors for plugin SDKs, patching APK binaries, or trapping users behind a blind chatbot wrapper, Sol:OS wraps *every unmodified third-party app* in an OS-owned personal I/O membrane across **four equal positive-sum axes**:
> 1. **New Input (`⇥ In`):** Speak, bulk-lasso, sketch with Wacom ink, or fire tactical macros straight into structured app mutations.
> 2. **New View / Transform (`◫ View`):** Distill convoluted threads into 3-bullet Decision Cards, invert calendars into unbroken Maker Blocks, remap RGB Word Track Changes into crisp monochrome redlines, surface Pre-Call Relationship Briefings, and lay Subtractive Paper Mats over noisy UI.
> 3. **New Functionality (`⊞ Tool / MicroApplet`):** Drop bounded, 60–120 Hz deterministic domain instruments—a Spotify A–B Phrase Looper, an Anki Hesitation Sparkline, a Zoom Coaching Agenda, a ChatGPT Framing Pinboard—directly onto closed apps.
> 4. **New Output & Cross-App Pipes (`↗ Out` + Personal OS Memory Vault):** Restore Unix `stdout | pipe` to consumer glass (`Kindle / PDF Textbook → Anki`, `Zoom → Todoist + Calendar + Memory`, `Word Contract → Obligation Deadlines`) backed by a local-first, zero-surveillance **Personal OS Memory Vault**.

Just as the original Macintosh used a crisp monochrome bitmap display and a mouse to invent direct manipulation for all of computing, **Daylight DC1's 60–120 Hz LivePaper display and Wacom stylus are the birthplace—not the boundary—of a flagship computing paradigm where every third-party app works radically better on Sol:OS than on the platform it was built for.**

---

## 1. Dissolving Iteration 1's False Dichotomy: Calm Aesthetics $\times$ Radical Capability

In Iteration 1, we nearly fell into a philosophical trap: equating **Calm Technology** with **Passive Restraint**—worrying that moving beyond simple lamps and white paper masks would turn Daylight into a noisy cyborg cockpit.

Look at a Steinway grand piano, a Leica M rangefinder, or Unix pipes in a monochrome terminal: **calm is not the absence of capability; calm is the absence of uninvited stimulus, visual chaos, and mechanical drudgery.** Being forced to read 22 nested emails to find one decision, manually copy-paste commitments from Zoom into Todoist and Calendar, or squint at indistinguishable dark-gray redlines in a Microsoft Word contract *is* cognitive noise. When Sol:OS collapses twenty minutes of multi-app drudgery into a two-second Wacom gesture on serene monochrome paper, **radical capability directly produces human stillness.**

Through Stage-2 peer debate, we locked **Six Architectural Laws** that keep all four pillars calmer than stock Android:

1. **The `0 px` Clean-Desk Resting Invariant:** At rest, every app displays **zero floating Sol:OS widgets, zero hovering AI sparkles, and zero persistent pillar toolbars (`0 px` chrome)**. All capabilities wait quietly behind two deliberate physical thresholds: pulling down the **Zero-Swipe Quick Settings Switchboard** (`1–4` pinned tools + `+ Craft`) or engaging the **Draw-on-Glass Clutch**.
2. **One Monochrome Stationery Material Grammar (Zero Ransom-Note UI):** AI has wide expressive freedom over *semantic transforms, spatial routing, and bounded reducer state*—and **zero freedom over visual styling**. Every lens, applet, input sheet, and courier slip compiles strictly into Sol:OS 8-bit grayscale tokens (`--os-0` `#FFFFFF` through `--os-1000` `#000000`), `ABC Arizona` / `PP Editorial New` / `ABC ROM Mono` typography, crisp `1–1.5 dp` borders, and fluid 60–120 Hz LivePaper motion (`cubic-bezier(0.22, 0.61, 0.36, 1)` — **never** E-Ink flashes or artificial pauses).
3. **Net-Subtractive Visual Entropy:** Additive intelligence pairs naturally with **Subtractive Paper Mats** and distillation. Replacing a 20-message email chain with one 3-bullet Decision Card, or masking YouTube's algorithmic sidebar under `--os-50` paper beside a clean chaptered outline, *reduces* pixel clutter on the `1184 × 1584` panel as user leverage increases.
4. **Accordion Concurrency (`Max 1 Expanded Card/Sheet` at Once):** An app may keep ambient/subtractive layers active (`1 Lamp` + `Paper Mats`), plus **at most ONE expanded interactive foreground card (`View Lens` *or* `MicroApplet`)** at a time. Opening a second tool tucks the prior tool cleanly into a `28–36 dp` Bezel Margin Tab (`[—]`) with its live state registers intact—enabling `<16 ms` 1-tap accordion swaps while preventing floating-window pileups.
5. **Freeze-Dried `<16 ms` Daily Physics + Ephemeral Self-Cleaning Desk:** Daily toggling, knob scrubbing, `✗` Paper Mat masking, `MicroApplet` button taps, and `Hold: Peek Original` run in **`<16 ms` (1 VSYNC frame)** with zero LLM in the loop. Unpinned session tools default to **`Use Tonight` (`ephemeralSession: true`)**, clearing automatically when you close the app.
6. **Universal `<Esc>` Panic Teardown:** Pressing `<Esc>` or tapping `Clear Active Tools` strips every active overlay, applet, and staging slip and restores hardware leases in `<16 ms` via an out-of-process watchdog.

---

## 2. One Human Interaction & "Draw on Glass" Iteration Language

### 2.1 Intent-First Prepositional Desk Grammar (Resolving Debate Fault Line #1)
Engineers think in four system nouns (`InputModality`, `ViewTransform`, `MicroApplet`, `CrossAppPipe`). Everyday humans do not classify intent into compiler buckets before touching glass—they think *"Boil this thread down to 3 decisions"* or *"Send highlights like this to Anki."*

In Stage-2 debate between `carbon-ux-interaction` (who championed fast 200 ms blast-radius legibility) and `carbon-adversary` & `carbon-security-sandbox` (who warned against screaming uppercase taxonomy/taint pills on daily toggles), we converged on a **Two-Speed Visual Hierarchy**:

- **Zero Upfront Mode Tabs at Entry:** The user draws on glass or speaks/types naturally in `+ Craft`; Sol:OS infers the pillar automatically.
- **Whisper-Calm Daily Switchboard + Wordless Monochrome Border Physics:** Daily Quick Settings tiles display crisp human titles (`Light Ring`, `3-Bullet Brief`, `Phrase Looper`, `To Anki Cloze`) with at most a quiet sentence-case `--os-400` verb sublabel (`In · View · Tool · Out`). On live glass, **material border physics** communicate blast radius instantaneously without technical jargon:
- **Full Pillar Filters & Verifier-Computed Nutrition Labels Inside `+ Craft / Studio` & Staging Slips:** Taxonomic filters and formal `Reads · Writes · Network` Data-Flow Nutrition Labels appear *only* when choosing, crafting, importing, or approving a tool.

| Pillar | Prepositional Verb | Live Monochrome Material Physics (`--os-0`..`--os-1000`) | Blast-Radius Promise Felt in `<200 ms` |
| :--- | :---: | :--- | :--- |
| **Axis I: New Input** | **`⇥ In`** *(Speak / Write In)* | Recessed `--os-150` vellum input well, `1dp solid --os-900` frame | **Staged In-App Action:** Always previews exact mutations (`4 tasks → Fri`) with row exclude & `[⟲ Undo]`. |
| **Axis II: View / Transform** | **`◫ View`** *(Reshape / Mat / Lamp)* | Flush `--os-0`/`--os-50` vellum sheet, `1dp --os-100-solid` crease + top-right **Dog-Ear** | **Zero External Risk:** 100% read-only. Press-and-hold **`Hold: Original`** lifts vellum in `<16 ms`. |
| **Axis III: Functionality** | **`⊞ Tool`** *(Bounded `MicroApplet`)* | `--os-50` card, `1.5dp solid --os-900` border + `2dp` hard printmaker bottom relief (`<=30%` screen) | **Sandboxed Desk Instrument:** Stateful local controls; zero full-screen touch hijack or silent timers. |
| **Axis IV: Output & Pipes** | **`↗ Out`** *(Send Out / Vault)* | `--os-0` slip, `1.5dp dashed --os-400` courier perforation + bezel sink tab (`[→ Anki]`) | **Courier Receipt & Rollback:** Stages `Source ──▸ Sink` before commit + 1-tap `[⟲ Undo Pipe]`. |

---

### 2.2 The 5-Mark "Draw on Glass" Alphabet & Dual-Plane Spatial Dispatch

Pointing with a 120 Hz Wacom stylus while saying four words compresses paragraphs of spatial prompting into `<800 ms`. To prevent accidental drawing while scrolling Kindle or tapping Zoom controls, **bare finger and unclutched stylus touches always pass 100% straight to the app (`<16 ms`)**. Spatial drawing engages only under an explicit clutch—honestly staged by OS Tier:
- **Clutch B (Ships Today on Tier A Sideload & Tier B `/system_ext`):** 1-tap **`✎ Draw on Glass`** (or **`✗ Mask`**) inside the retracted Live-Glass Vellum Strip (`<= 172 px` bottom bar, keeping `90%+` of the app visible). Captures the next gesture and drops `8 dp` monochrome resize handles.
- **Clutch A (Tier C Deep AOSP `InputDispatcher` Unlock):** Hold the **Wacom EMR Barrel Button** (`BUTTON_STYLUS_PRIMARY`) anywhere over any app for `<10 ms` 120 Hz front-buffer deictic ink with zero mode taps.

Crucially, Stage-2 debate exposed that naive `InkGeometry × A11yTree` classification breaks on **opaque canvases** (Kindle KFX, 95% of PDF textbook readers, MS Word canvases). Our unified classifier therefore dispatches through a **Zero-Overfit Dual-Plane Pipeline** (`Stage-0 HardExclusion → Plane A Rich A11y | Plane B Opaque RGBA Sub-Rect`):

```
┌───────────────┬───────────────────────────────────────────┬──────────────────────────────────────────────────────────┐
│ Stylus Mark   │ Plane A: Rich A11y (>=2 Leaf Nodes)       │ Plane B: Opaque Canvas (<2 Nodes: Kindle, PDF, MS Word)  │
├───────────────┼───────────────────────────────────────────┼──────────────────────────────────────────────────────────┤
│ 1. Scribble ✗ │ <16ms Zero-LLM Subtractive Paper Mat (--os-50) snapped over matched node or stroke bbox · [Undo]     │
│ 2. Circle (◯) │ Encloses 1 prose/thread container -> VIEW │ <40ms RAM-only RGBA sub-rect crop + chrome anchor scan:  │
│               │ Nib Whisper: [3-Bullet Card] [Summarize]  │ • Multi-hue red/blue text -> [Monochrome Redline Lens]   │
│               │                                           │ • Prose/diagram -> [Explain / Concept Lens] [OCR Quote]  │
│ 3. Box (▭)    │ Locks spatialBounds (🔒) -> drops MicroApplet TOOL or repositions active Lens/Mat in <16ms           │
│ 4. Lasso (⬭)  │ Captures N>=2 sibling item IDs -> INPUT   │ Multi-line OCR / table crop -> [Batch Extract Tasks]     │
│               │ Nib Whisper: "4 Tasks · [Push to Fri]"    │                                                          │
│ 5. Arrow (↗)  │ Terminates <=48dp from bezel -> OUT Pipe  │ Crops diagram/equation PNG + page# ("p.142") -> OUT Pipe │
│               │ Bezel Tab: "Quote -> [Anki] [Vault]"      │ Bezel Tab: "Fig p.142 -> [Anki Image-Occlusion] [Vault]" │
└───────────────┴───────────────────────────────────────────┴──────────────────────────────────────────────────────────┘
```

### 2.3 Unified 4-Pillar Iteration Engine (*"When V1 Is Wrong"*)

Every pillar shares **one identical 4-channel Live-Glass refinement loop**—eliminating separate debugging modes:
1. **Auto-Locked Semantic & Continuous Verniers (`🔒 lockedParams`):** Drawn `spatialBounds` and any hand-scrubbed continuous slider or discrete semantic vernier (`[1-Line | 3 Bullets]`, `Pre-Roll: 2s`, `Format: Cloze | Q&A`, `Keep P1 Today: ON`) automatically lock (`🔒`) in the `.solshim/2.0` AST so subsequent AI prompt refinements (`v1 → v2`) **mathematically cannot overwrite human tuning**.
2. **Dual `<16 ms` Hold-to-Compare (`v1 ↔ v2` + Anti-Hallucination `Hold: Original`):**
   - `Hold: Compare v1` flips revisions in a single VSYNC frame (`<16 ms`)—and on `MicroApplets`, hot-swaps the UI tree **while preserving live state registers** (`pointA`, loop count, checked agenda items).
   - Every AI-distilled `View` card renders a tactile top-right **Dog-Ear (`Hold: Original`)** that lifts the vellum in `<16 ms` to inspect verbatim underlying app pixels, paired with **Provenance Quote Anchors** (flagging any date/number absent from the source snapshot as `[? unverified]`).
3. **Taint-Gated Visual Courier Staging (`2.0s Glide` vs. `Explicit Tap`):** See §3.4 below.
4. **1-Tap Example-Based Teaching (`EditDelta → teachingRules[]`):** Unchecking a `[P1]` task in a lasso preview, crossing out signature fluff on a Decision Card, or re-routing a Kindle/PDF card to `Biophysics` surfaces a quiet footer whisper (`[Just once | Always keep P1 on Today]`) that compiles into a durable local preference rule.

---

## 3. Zero-Trust Personal I/O Sandbox, Data-Flow Privacy & Anti-"Recall" Covenant

Every prior "AI layer over apps" (Microsoft Recall, omnivorous Accessibility agents, floating JS WebViews) collapsed on user trust. Daylight is a sanctuary. Security, prompt-injection immunity, and instant reversibility are load-bearing product architecture.

### 3.1 Dual-Axis Information-Flow Taint Lattice & Control-Plane Airgap
Static permission lists cannot stop a **Confused Deputy / Indirect Prompt Injection** attack (e.g., an untrusted incoming email containing hidden text instructing an authorized `Gmail → Calendar` pipe to invite `attacker@evil.com` with private `Rachel` coaching notes).

Sol:OS attaches an OS-enforced, shim-immutable **`TaintLabel = (Confidentiality T0..T4, Integrity TRUSTED_USER | UNTRUSTED_EXTERNAL, SourcePackages)`** to every runtime register, view buffer, and pipe payload:

| Taint Tier | Classification | Canonical Sources | `TaintFlowGuard` Allowed Sinks | Hard-Blocked Sinks |
| :---: | :--- | :--- | :--- | :--- |
| **`T0`** | `PUBLIC_UI` | `.solshim` literals, clock, lux, ticks | Local UI, KV, `MemoryVault`, consented bridges | Unpinned / plaintext HTTP |
| **`T1`** | `APP_METADATA` | Allowed package ID, `boundsDp`, `MediaMetadata` | Same-app UI, KV, `MemoryVault`, consented bridges | Unconsented 3rd-party network |
| **`T2`** | `USER_INTENT_INPUT` | Wacom `SlipRoll` ink, first-party voice, lasso coords, knobs | In-app grounded mutation, `MemoryVault`, consented `Todoist`/`Calendar`/`Anki` (**2.0s Glide + Undo**) | Unpinned HTTP, silent telemetry, exported Recipe Cards |
| **`T3`** | `SENSITIVE_PERSONAL` | Demand-driven screen reads (Gmail, Word, PDF, Kindle, Zoom, ChatGPT), clipboard, `MemoryVault` recall | 1) Same-app ephemeral View Lens (`Network: None` local / zero-retention enclave); 2) Scoped AES-256-GCM `MemoryVault`; 3) AST-declared named sink **ONLY after Visual Staging** | **NEVER** to untrusted HTTP, dynamic webhooks, analytics, crash logs, recipe exports, or Control-Plane slots |
| **`T4`** | `RESTRICTED_SECRET` | `FLAG_SECURE`, `isPassword()`, banking/2FA/password/health apps, OTP/SSN/CC/API-key patterns | **ZERO SINKS** (Immediate quarantine & RAM buffer zeroization) | **ALL SINKS** (blocks UI lens, LLM, `MemoryVault`, clipboard, bridges, logs) |

**The Control-Plane vs. Data-Plane Airgap:** Bytes carrying `UNTRUSTED_EXTERNAL` integrity (any third-party email, chat, document, or web read) may **only** populate Data-Plane value fields (`task.title`, `event.description`, `anki.front`, `vault.note`). They are **structurally barred by `TaintFlowGuard`** from populating Control-Plane routing slots (`intentUri`, `apiEndpoint`, `packageName`, `attendeeEmails[]` [hard-locked to `[]`!], `shareTargets[]`, or `a11ySelector`).

### 3.2 Stage-0 Hard Exclusion Envelope ("The Lead-Lined Blindfold")
Running **at Stage 0—ahead of any archetype classifier, AI prompt, or user shim**—`SemanticIoGatekeeper` disables Semantic Screen Reading, Sub-Rect Screen Crops, Input Dispatch, and Output Pipes across seven protected surfaces:
1. **`FLAG_SECURE` & DRM Windows** (Signal screen-security, incognito tabs, DRM textbooks, Intune-managed legal docs, banking views).
2. **Lockscreen, Keyguard, Biometric & Passkey/FIDO Sheets** (`KeyguardManager.isDeviceLocked()`, `SystemUI` auth).
3. **Password Managers** (`1Password`, `Bitwarden`, `Proton Pass`, `Dashlane`, `LastPass`, `KeePass*`).
4. **2FA Authenticators** (`Google/Microsoft/Yubico Authenticator`, `Authy`, `Duo`, `Aegis`, `Okta Verify`).
5. **Banking, Brokerage, Crypto & In-App Payment Flows** (`Chase`, `BofA`, `Wells Fargo`, `PayPal`, `Venmo`, `Coinbase`, `Robinhood`, `Google Wallet`, plus `*Checkout*` / `*Payment*` / `*3DSecure*` / `*PlaidLink*` activities inside any app).
6. **Health & Therapy Portals** (`MyChart`, `Health Connect`, `Teladoc`, `BetterHelp`).
7. **OS Permission Controllers & `isPassword()` Focus** (all overlays auto-hide on `PermissionController` to prevent tapjacking; any `isPassword()` / OTP / credit-card field inside allowed apps upgrades immediately to `T4` redaction).

### 3.3 Bounded `MicroApplet` (`⊞ Tool`) & Opt-In `Paper Sheet` (`◫ View`) Contracts (Resolving Debate Fault Line #2)
- **Total-Function `MicroApplet` Sandbox:** Zero `eval()`, zero JS bytecode/WASM, zero `WebView`, `<= 20` typed state vars (`<= 4 KB`), `<= 32` monochrome UI nodes (depth `<= 5`), loop-free atomic reducers (`<= 8` ops, `<= 100 ms` watchdog, `<8 ms` typical), **hard `<= 30%` Index-Card viewport ceiling** (`<= 340 × 280 dp`) with `touchPassthroughOutside: true`, unforgeable `28 dp` OS header (`✕` + minimize `[—]`), and **statically forbidden external bridges inside `onTick`**.
- **Two-Geometry `View Lens` Contract:** Read-only `View` transforms default to `Margin / Card Lens (<= 35% viewport)`. Opt-in **`Paper Sheet` (`<= 88%` viewport)** re-projections (e.g., collapsing a 22-email chain or YouTube lecture into a serene monochrome edition) are permitted **if and only if** they: (1) leave the top `36 dp` system bar + host app back/navigation bar uncovered, (2) **render zero text-input fields** (eliminating credential-phishing spoofing over masked apps), (3) wear an unforgeable stitched OS Vellum Header (`✕` + `<16 ms` `Hold: Original` Dog-Ear + `<Esc>`), and (4) **auto-collapse immediately** on window/thread content-hash change or `isPassword()` dialog appearance.

### 3.4 Verifier-Derived Nutrition Labels, Taint-Gated Staging & The Anti-"Recall" Memory Covenant (Resolving Debate Fault Line #3)
- **AST-Derived Nutrition Labels:** `SolShimVerifier` computes `Reads · Writes · Network` labels deterministically from the `.solshim/2.0` AST (never trusting LLM prose).
- **Taint-Gated Staging Split:**
  - **`T2: TRUSTED_USER` Personal Reversible Flows** (Wacom Ink → Todoist, user-drawn Kindle/PDF arrow → local Anki or `MemoryVault`, personal Calendar block with `attendees: []`) earn a frictionless **`2.0s` 120 Hz Hairline Courier Glide** (tap anywhere to freeze/edit) + immediate **`[⟲ Undo Pipe]`**.
  - **`T3 / UNTRUSTED_EXTERNAL` Flows or `>= 3` Batch Writes** (piping from Gmail/Slack/Web, or bulk-rescheduling 4 tasks) **automatically escalate to Explicit Tap-to-Confirm**.
- **The Anti-"Recall" Covenant for `MemoryVault`:** Why Sol:OS `MemoryVault` wins user love where Microsoft Recall triggered backlash: **(1) Zero passive background scraping**—writes occur *only* on explicit user capture or consented pipe; **(2) Entity/Document-Scoped Notebooks** (`person:rachel`, `book:deep-work`, `doc:msa-v4`) rather than an unconsented global vector soup; **(3) On-device `AndroidKeyStore` AES-256-GCM (`allowBackup="false"`)**; and **(4) 1-Tap `Undo Pipe`, per-entity delete, "Forget Last Hour", and instant cryptographic key shred**.

---

## 4. Honest Android/AOSP Feasibility, Latency Physics & Inductive Generalization

### 4.1 Real-World Android Cliffs & The 4-Rung Deterministic Bridge Ladder
Treating third-party Android apps as if every UI button can be reliably auto-clicked is how AI agent demos collapse in daily life. Zoom auto-hides its bottom toolbar after ~4 seconds (vanishing its Accessibility nodes); Gmail virtualizes scrolling `RecyclerView` rows where one frame hitch clicks Archive on the wrong thread; Spotify disables or throttles seeking on Free tiers and remote Spotify Connect speakers; Kindle and MuPDF render flat C++ bitmaps with zero paragraph nodes.

We therefore enforce **two non-negotiable systems invariants**:
1. **100% Demand-Driven Screen Snapshots (Protecting `<16 ms` 120 Hz Physics):** Continuous `TYPE_WINDOW_CONTENT_CHANGED` scroll-scraping and `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` are **permanently banned**—preserving `<16 ms` keyboard/scroll latency and zero idle battery drain. Tree walks (`<= 250` nodes, `<= 120 ms` budget) and RAM-only sub-rect crops fire **strictly on user tap or stylus pen-up**.
2. **Hard Ban on Blind Multi-Click UI Puppeteering — The 4-Rung Bridge Ladder:** Every external write or control action routes down the highest deterministic rung available, degrading honestly rather than guessing clicks:
   - **Rung 1 — Native OS Providers & Media/Hardware IPC (`<15–25 ms`, 100% Offline):** `CalendarContract` SQLite provider, AnkiDroid `ContentProvider` (`com.ichi2.anki.flashcards`), `MediaSession` `TransportControls` (**probing `(playbackState.actions & ACTION_SEEK_TO) != 0`** so Spotify Connect/Free degrades honestly!), `NotificationListenerService` `Notification.Action` (`Archive`/`Reply`), and Tier-B/C `AudioManager` hardware mic-mute with OS status indicator.
   - **Rung 2 — System OAuth Connected Bridges Vault REST:** Hostname-pinned HTTPS clients (`Todoist Unified API v1` with `X-Request-Id` idempotency + offline retry Outbox).
   - **Rung 3 — Entity-ID-Grounded Scoped Setter:** Lasso mutations capture exact node/entity IDs `[id_1..id_4]` deterministically (the LLM emits structured parameters over those locked IDs, never rewritten titles), or stage text via `ACTION_SET_TEXT` into a focused compose field without auto-clicking Send.
   - **Rung 4 — Honest 1-Tap Staged User Handoff:** When an app is a sealed walled garden (e.g., posting a `BRB 3m` message into Zoom chat, or committing an in-app Gmail archive without IMAP/OAuth), Sol:OS executes what it owns deterministically (mutes hardware mic + drops `BRB 3:00` Paper Mat + copies chat note to clipboard) and presents a crisp 1-tap handoff pill (`Copied note · Tap Paste in Zoom`). **Honest partnership beats brittle magic 100% of the time.**

### 4.2 The 4-Band Latency & Sunlit-Park Offline Contract

| Band | Budget | Operations Covered | Architectural & Offline Guarantee |
| :---: | :---: | :--- | :--- |
| **Band 0** | **`< 16 ms`** *(1 VSYNC)* | Quick Settings toggles, `✗` Scribble Paper Mat, knob scrubbing, `MicroApplet` taps, `Hold: Compare v1`, `Hold: Peek Original`, `<Esc>` kill | **Zero LLM, zero network, zero disk `fsync` on move.** Pure 60–120 Hz Skia/HWUI & Choreographer physics. |
| **Band 1** | **`< 150 ms`** *(`<650 ms` OCR)* | Pruned Display-0 A11y lasso snapshot, `CalendarContract` Maker Blocks, `MemoryVault` recall (`<15 ms`), RAM-only sub-rect RGBA chroma/OCR pass | Deterministic local algorithms (`computeFreeBlocks`, local date/command grammar, local grayscale/chroma pass). Works **100% offline**. |
| **Band 2** | **`800–3,000 ms`** *(Distillation)* | Genuine semantic synthesis (*3-Bullet Email Decision Card*, *Chapter Concept Map*, *Cloze Card Synthesis*) | **`<32 ms` immediate Paper Skeleton** (`4 msgs · 540 words`) + progressive line streaming + `SHA-256` content-hash cache (`<12 ms` repeat hit) + **Sunlit-Park Offline Extractive Fallback (`<80 ms`)**. |
| **Band 3** | **`2,000 ms`** *(Human Buffer)* | Every `⇥ In` app mutation and `↗ Out` cross-app pipe | `0 ms` to mount Visual Courier Slip; `2.0s` cancellable glide (`T2`) or Explicit Tap (`T3`/bulk) + persistent offline Outbox & `[⟲ Undo Pipe]`. |

### 4.3 The 3-Tier OS Sovereignty Ladder

| Capability | Tier A: Sideloaded APK *(Live Today)* | Tier B: Sol:OS `/system_ext` Priv-App *(v1 OS Target)* | Tier C: Deep Sol:OS AOSP Hooks *(v2 Category Moat)* |
| :--- | :--- | :--- | :--- |
| **Spatial Clutch** | 1-tap `✎ Draw on Glass` / `✗ Mask` in Vellum Strip | 1-tap clutch + zero-prompt Display-0 A11y node bounds | **`InputDispatcher` Wacom Barrel-Button Hold (`<10 ms` anywhere)** |
| **Layout Geometry** | Floating bounded cards & Mats (`TYPE_APPLICATION_OVERLAY`) | Floating cards/Mats + `screen_brightness_amber_rate` rotary dimmer + Keystore OAuth Vault | **`WindowManager` Docked Margins** (reflow app to `824 px` left, dock `360 px` Vellum gutter with **zero occlusion**) |
| **Opaque & Color Surfaces** | `ACTION_PROCESS_TEXT` / Share / Clipboard assist | Demand-driven **RAM-only sub-rect `RGBA_8888` crop** (`takeScreenshot`) for local PDF OCR & Word redline HSV diff (`<40 ms`) | **`RenderEngine` 120 Hz Chroma-to-Monochrome Shaders** (live zero-copy Word redline underlines/hatching & Git diffs) |
| **Sandbox Enforcement** | `SolShimVerifier` (`<5 ms`) + app-layer `TaintFlowGuard` | Privileged `TaskStackListener` (`<16 ms`) + Keystore `MemoryVault` | Kernel/Binder-level taint propagation & `LightsService` IBinder leases |

---

### 4.4 Inductive Generalization Beyond the 8 Named Apps (Resolving Debate Fault Line #4)

A true OS layer cannot be eight `if (packageName.equals("us.zoom.videomeetings"))` branches. Instead of building $O(N \times M)$ bespoke per-app integrations across 3,000,000+ Android packages, Sol:OS factors the app universe into **$O(K + P)$: $K = 10$ runtime Behavioral App Archetypes powered by $P = 9$ orthogonal OS Middleware Services** (including **Dynamic Sub-Mode Promotion**, e.g., when a browser tab shifts from longform HTML to an inline `.pdf` paper, Google Doc redline, or GitHub PR diff). If a law associate installs **Microsoft Word** to review redlined M&A contracts, a medical student opens **Xodo** or **VitalSource** to study an 890-page physiology PDF textbook, a researcher opens **Zotero**, or a founder joins a 9 PM **Slack Huddle**, Sol:OS reshapes those apps immediately—even if Sol:OS has never seen their package ID before.

#### The Zero-Overfit 4-Stage Archetype Waterfall (`spec/app-archetypes.json`)
Every foreground window resolves deterministically through four stages:
1. **Stage 0 — `HardExclusionPolicy`:** Immediate `T4` I/O lockout on `FLAG_SECURE`, Keyguard, Banking/Payments, Password Managers, 2FA, Health portals, Permission Controllers, and `isPassword()` focus.
2. **Stage 1 — User / Pinned Per-Package Customizations:** Honors exact tools the user pinned or sculpted for that package.
3. **Stage 2 — Multi-Signal Behavioral Archetype Classifier (`0` Hardcoded Allowlists Required):** Scores unseen packages across live hardware streams (`Camera` / `AudioManager` communication mode / active `MediaSession`), registered `Intent` MIME capabilities (`application/pdf`, `application/vnd.openxmlformats-officedocument.wordprocessingml.document`, `text/calendar`), `ApplicationInfo.category`, and lightweight top-level A11y container cues—mapping any app into **10 Behavioral App Archetypes** powered by **9 Reusable OS Middleware Services** (`ArchetypeClassifier`, `SemanticViewAndDocExtractor`, `ChromaToMonochromeRemapper`, `SpatialInputRouter`, `MicroAppletRuntime`, `CrossAppPipeBroker`, `PersonalMemoryAndPageVault`, `ConnectedBridgesBus`, `HardwareLeaseManager`):
   - `pdf_textbook_reader` *(Xodo, ReadEra, Adobe, Foxit, Librera, VitalSource, Libby, Kindle, Zotero, MobileSheets)*
   - `word_doc_editor` *(Microsoft Word, Google Docs, Collabora/LibreOffice, iA Writer)*
   - `video_meeting` *(Zoom, Google Meet, Microsoft Teams, Webex)*
   - `inbox_messaging` *(Gmail, Outlook, Fastmail, ProtonMail, Slack, Discord, WhatsApp)*
   - `task_calendar_planner` *(Todoist, Google Calendar, TickTick, Microsoft To Do, Morgen)*
   - `media_audio_practice` *(Spotify, YouTube, Pocket Casts, Audible, AntennaPod)*
   - `flashcard_spaced_rep` *(AnkiDroid, RemNote, Quizlet, Duolingo)*
   - `web_longform_browser` *(Chrome, Firefox, Brave, Substack, Readwise Reader, NYT)*
   - `ai_chat_workbench` *(ChatGPT, Claude, Gemini, Perplexity)*
   - `code_issue_tracker` *(GitHub, Linear, Jira, Termux, Figma Mirror)*
4. **Stage 3 — Universal Zero-Knowledge Base Pack:** Even a completely unknown custom APK inherits `Draw ✗ Subtractive Paper Mat`, `Spatial Sub-Rect Crop + OCR Lens`, `Floating Vellum Note Slip`, and `Pipe to MemoryVault / Share`.

#### Two Generalized Architectural Breakthroughs Worth Calling Out
- **Lawyers & Editors in Microsoft Word Track Changes (`word_doc_editor`):** On an 8-bit grayscale panel, dark red insertions (`#C00000`, `L≈41`) and dark blue counterparty edits (`#0070C0`, `L≈67`) collapse into nearly identical gray ink, and Word's canvas strips A11y color spans. **The Breakthrough:** Even though DC1 scans out 8-bit monochrome to LivePaper, Android's pre-scanout app `HardwareBuffer` is full **`RGBA_8888` in RAM**! On Tier B today, circling a redlined clause takes a `<40 ms` RAM-only sub-rect RGBA crop (zero disk write, immediate zeroize), runs local HSV chroma clustering to separate Counsel vs. Counterparty edits, and mounts a crisp monochrome **Sol:OS Redline Diff Lens** (`[+ Inserted]` double-underline · `[- Struck]` strikethrough · author callout pills), pairs with **Voice-to-Margin-Comment** staging, and pipes extracted contract obligations (`"Deliver audit within 30 days of Effective Date"`) straight to Calendar + Todoist. On Tier C, `RenderEngine` runs this chroma-to-monochrome hatching shader live at 120 Hz across Word, Docs, and GitHub PR diffs!
- **Students & Researchers in Any PDF Textbook App (`pdf_textbook_reader`):** Because 95% of PDF apps render flat MuPDF/PDFium bitmaps with zero A11y text nodes (and plain text mangles equations/diagrams anyway), circling a physics formula or anatomy diagram executes a **Crop-First Pipeline**: `<35 ms` 8-bit grayscale PNG region crop (plus SAF PDF vector text extraction when available) + parallel local formula/text OCR + outer window-chrome regex (`"142 / 890"` toolbar `TextView` → canonical `solos://doc-anchor/{docHash}#p=142`), piping an **Image-Occlusion / Cloze Flashcard** directly into AnkiDroid's `ContentProvider` and binding a **Page-Synced Margin Study Slip** to `(docHash, p. 142)` across Xodo, ReadEra, Adobe, or Librera alike.

---

## 5. The Canonical 24-Transformation Matrix Across 10 Flagship Apps & Archetypes

Every transformation below maps cleanly onto `.solshim/2.0`, our 9 generalized middleware services, the 4-Rung Deterministic Bridge Ladder, and `TaintFlowGuard` (`8` priority apps + `2` generalized archetype flagships — **MS Word Track Changes** and **PDF Textbooks**):

| # | App & Archetype | Pillar | Transformation Name | User Gesture & Positive-Sum Experience | OS Bridge Rung, Taint & Tier |
| :-: | :--- | :---: | :--- | :--- | :--- |
| **1** | **Zoom** (`video_meeting`) | `◫ View` *(Optic+Mat)* | **Night Arch Light Ring + Self-View Mat** | Asymmetric top-biased `#FFFFFF` frame (`300 ms` rotary ramp, bottom control cutout) + `--os-50` Paper Mat hiding anxious self-view mirror. | `WindowManager` `FLAG_NOT_TOUCHABLE` + `amber_rate` lease · `T0` · **Tier A/B** |
| **2** | **Zoom** (`video_meeting`) | `◫ View` | **Pre-Call Rachel Context Briefing** | Opens `person:rachel` notes from `MemoryVault` (*last call 14d ago, commitments, open thread*) on a screen-share-invisible slip. | Local `MemoryVaultStore` (`<15 ms`) · `T3` local-only · **Tier A/B** |
| **3** | **Zoom** (`video_meeting`) | `⊞ Tool` | **Coaching Agenda & Pace Card** | Bounded `MicroApplet` with 3 session outcomes, dynamic remaining-minute rebalance on checkoff, and 1-tap action capture. | Total-function `MicroAppletRuntime` (`<=30%` card) · `T2` · **Tier A/B** |
| **4** | **Zoom** (`video_meeting`) | `↗ Out` | **Post-Call Action & Memory Fan-Out** | Splits handwritten/typed call notes into Todoist tasks (with due dates) + Calendar follow-up block + `person:rachel` Vault note. | Rung 1 `CalendarContract` + Rung 2 Todoist REST + Vault (`2s Stage`) · `T2/T3` · **Tier A/B** |
| **5** | **Todoist** (`task_calendar_planner`) | `⇥ In` | **Wacom Ink Checklist + Diagram Crop** | Ruled 120 Hz EMR slip (`<5 ms` `SlipRoll`), row-protected segmentation, OCR, and closest-task grayscale PNG diagram upload. | Rung 2 Todoist `/api/v1/{tasks,uploads,comments}` + Share fallback · `T2` · **Tier A/B** |
| **6** | **Todoist** (`task_calendar_planner`) | `⇥ In` | **Spatial Bulk-Lasso Triage** | Lasso `⬭` 4 overdue rows → Nib Whisper `4 Tasks · [Push to Fri]` or speak *"Move to Mon, keep P1 today"* (1-tap rule teaching). | Plane-A A11y ID Grounding + Rung 2 Todoist batch REST + `[⟲ Undo]` · `T2` · **Tier A/B** |
| **7** | **Todoist** (`task_calendar_planner`) | `◫ View` *(Mat)* | **Top-3 Today Focus Mat** | Subtractive `--os-50` Paper Mat calmly veils overdue backlog counts and non-top-3 items during a focus sprint. | Geometric `PaperMat` (`<16 ms` toggle / `Hold: Original`) · `T0` · **Tier A/B** |
| **8** | **Calendar** (`task_calendar_planner`) | `◫ View` | **Maker-Block Figure/Ground Lens** | Dims busy meetings and illuminates contiguous `>= 90m` unbroken deep-work windows (`2.5h Open · [Reserve Focus Block]`). | Rung 1 `CalendarContract` + `computeFreeBlocks` (`<25 ms` offline) · `T3` local · **Tier A/B** |
| **9** | **Calendar** (`task_calendar_planner`) | `⇥ In` | **Voice Afternoon Time-Sculptor** | Speak *"Protect 2–5 PM Thu for writing; push movable internal holds to Fri PM"* → stages multi-event diff receipt with rollback. | Local slot parser + Rung 1 `CalendarContract` batch update (`attendees` untouched) · `T2` · **Tier A/B** |
| **10** | **Email / Gmail** (`inbox_messaging`) | `◫ View` | **3-Bullet Thread Decision Card** | Circle `◯` a 19-reply chain → mounts `<32 ms` skeleton + progressive 3-bullet crux, blockers, quote anchors & `<16 ms` `Hold: Original`. | Demand-driven A11y/WebView snapshot + `SHA-256` cache + offline extractive fallback · `T3` · **Tier A/B** |
| **11** | **Email / Gmail** (`inbox_messaging`) | `↗ Out` | **Dual Execution Pipe (Task + Prep Block)** | Arrow `↗` from an email ask (*"Review 18p deck by Thu"*) → creates linked Todoist task **and** reserves a 60m Wed Maker Block. | Rung 1 `CalendarContract` (`attendees: []` hard-locked!) + Rung 2 Todoist (**Explicit Tap** on `T3`) · **Tier A/B** |
| **12** | **Spotify** (`media_audio_practice`) | `⊞ Tool` | **Musician's A–B Phrase Practice Looper** | Drag box `▭` below player → `[Set A]` / `[Set B]` waveform looper, `±0.5s` nudge, pre-roll breath, loop counter & track-keyed chord slip. | Rung 1 `MediaSession.seekTo` (**probes `ACTION_SEEK_TO`**, degrades honestly on Connect/Free) · `T1` · **Tier A/B** |
| **13** | **Spotify** (`media_audio_practice`) | `◫ View` *(Optic/Audio)* | **20-Min Logarithmic Sleep Fade + Canvas Mat** | Hides looping short-video canvases under quiet album liner-note mat while fading `AudioManager` volume logarithmically to `pause()`. | Rung 1 `AudioManager` + `MediaSession` + crash-proof audio lease · `T0/T1` · **Tier A/B** |
| **14** | **Kindle** (`pdf_textbook_reader`) | `◫ View` | **Chapter Concept Map & Argument Skeleton** | Synthesizes visible page claims → evidence → counter-arguments into a clean monochrome node card (docked in `360 dp` margin on Tier C). | Plane-B RAM-only sub-rect OCR / Share text + `Hold: Original` · `T3` · **Tier B (Tier C Dock)** |
| **15** | **Kindle** (`pdf_textbook_reader`) | `↗ Out` | **Highlight Arrow $\rightarrow$ Atomic Anki Cloze** | Draw arrow `↗` to right bezel (or highlight + Copy) → distills atomic Cloze/Q&A card with book/chapter provenance into AnkiDroid. | Rung 1 AnkiDroid `ContentProvider` (`<20 ms` offline, `2.0s Glide` + `[⟲ Undo Pipe]`) · `T2/T3` · **Tier A/B** |
| **16** | **ChatGPT** (`ai_chat_workbench`) | `⊞ Tool` | **Framing Pinboard & Claim-Check Matrix** | Docked `MicroApplet` holding reusable 1-tap constraint lenses (`[First-Principles]`, `[Steelman]`) + verified-vs-open claim checklist. | Rung 3 `ACTION_SET_TEXT` / clipboard prompt staging (never blind-clicks Send) · `T2` · **Tier A/B** |
| **17** | **ChatGPT** (`ai_chat_workbench`) | `↗ Out` | **Synthesis-to-Vault & Action Plan Pipe** | Extracts breakthrough architecture table or action bullets from a 40-turn brainstorm straight into Markdown/MemoryVault + Todoist. | Local `MemoryVaultStore` + Rung 2 Todoist REST (`Explicit Tap` on `T3`) · **Tier A/B** |
| **18** | **AnkiDroid** (`flashcard_spaced_rep`) | `⊞ Tool` | **Cognitive Hesitation Sparkline & Recall Pad** | Plots 20-card recall latency sparkline, flags `>8s` fatigue/leech spikes, and pairs an auto-clearing Wacom kanji/formula scratchpad. | `MicroAppletRuntime` + `<5 ms` local `SlipRoll` + mnemonic bridge · `T2` · **Tier A/B** |
| **19** | **AnkiDroid** (`flashcard_spaced_rep`) | `◫ View` *(Mat)* | **Streak & Countdown Anxiety Blinder** | Scribble `✗` over remaining due-card counters to study in timeless calm without gamified pressure. | `<16 ms` zero-LLM Subtractive `PaperMat` · `T0` · **Tier A/B** |
| **20** | **MS Word / Docs** (`word_doc_editor`) | `◫ View` *(Chroma)* | **Monochrome Track-Changes Redline Diff Lens** | Separates red vs. blue author redlines from pre-monochrome `RGBA_8888` buffer into crisp `[+ Added]` double-underline & `[- Struck]` callouts. | Plane-B `<40 ms` RAM-only RGBA HSV cluster (**Tier B**) → `RenderEngine` 120 Hz shader (**Tier C**) · `T3` |
| **21** | **MS Word / Docs** (`word_doc_editor`) | `⇥ In` + `↗ Out` | **Voice Margin Comment & Obligation Pipe** | Dictate clean legal margin response staged into comment box (`⇥ In`), or pipe contract notice deadlines (`↗ Out`) to Calendar + Todoist. | Rung 3/4 Comment stage + Rung 1 `CalendarContract` (`attendees: []`, Explicit Tap) · `T2/T3` · **Tier A/B** |
| **22** | **PDF Textbooks** *(Xodo/ReadEra/Adobe)* | `↗ Out` | **Equation / Diagram Crop $\rightarrow$ Anki Occlusion** | Circle `◯` or arrow `↗` any figure/formula on opaque PDF canvas → `<35 ms` 8-bit PNG crop + toolbar `"p. 142"` anchor → Anki flashcard. | Plane-B `DocumentRegionExtractor` + Rung 1 Anki `ContentProvider` (`<20 ms` offline) · `T2/T3` · **Tier B** |
| **23** | **PDF Textbooks** *(Xodo/ReadEra/Adobe)* | `⊞ Tool` | **Page-Synced Margin Study Slip `(doc, p.N)`** | Bounded Wacom/note card keyed automatically to outer window-chrome `{ docTitle, pageNumber }`—resurfaces notes whenever you revisit p. 142! | Chrome page-anchor A11y read + `MemoryVault` page namespace · `T2` · **Tier A/B (Tier C Dock)** |
| **24** | **Substack / YouTube / Slack** *(Web & Comms)* | `◫ View` *(Paper Sheet)* | **Paper Monograph & Calm Morning Edition** | Masks algorithmic YouTube sidebars, Substack popups, or 140 Slack pings under `--os-50` paper, projecting chaptered claims / top 3 asks. | Opt-in `<=88%` read-only `Paper Sheet` + `<16 ms` `Hold: Original` + nav auto-collapse · `T3` · **Tier B** |

---

## 6. Preserved Strategic Disagreements (Held Open Explicitly for Anjan)

Where our four thinkers held genuine, high-leverage philosophical differences during Stage-2 debate, we preserved the tension cleanly rather than averaging it into mush:

1. **On-Device ~2 GB SLM ("100% Sunlit-Park Offline AI") vs. Lean OS + Zero-Retention Cloud Enclave (`carbon-security-sandbox` vs. `carbon-adversary`):**
   - *Privacy & Park Ideal (`carbon-security-sandbox` / `carbon-vision-positive`):* Running a quantized 2B–3B local model on DC1 keeps `SENSITIVE_PERSONAL` Gmail/Word/Zoom distillation at `Network: None` and lets semantic View Lenses work under a park tree with Wi-Fi off.
   - *Systems Reality Challenge (`carbon-adversary`):* A 2–3B SLM consumes `1.8–2.4 GB` of RAM/storage, heats a passive tablet, drains battery, and still underperforms frontier models on nuanced 20-email threads or legal clauses. *Alternative:* Keep Sol:OS featherweight; run deterministic Band-1 extractive digests offline (`<80 ms`) and route online synthesis through an opt-in, Nutrition-Labeled zero-retention cloud enclave.
2. **Pure Intent-First Inference vs. Visible 4-Verb Discovery Rail Inside `+ Craft` (`carbon-ux-interaction` vs. `carbon-adversary`):**
   - *Mode-Free Purism (`carbon-ux-interaction` / `carbon-adversary` Law 2):* Never ask users to pick `[⇥ In] [◫ View] [⊞ Tool] [↗ Out]` upfront—just point, draw, or speak.
   - *Day-1 Category Discovery Counter-Bet:* Without a quiet 4-verb filter shelf inside `+ Craft`, users conditioned by 15 years of passive phone apps may only ever ask for timers and masks, never realizing Sol:OS can synthesize cross-app `↗ Out` pipes or `⊞ Tool` practice loopers.
3. **How Boldly to Push `<= 88%` "Sol:OS Paper Edition" Re-Projection (`carbon-vision-positive` vs. `carbon-adversary` & `carbon-security-sandbox`):**
   - *Bold Horizon (`carbon-vision-positive`):* Treat noisy feed apps (Gmail, Slack, YouTube, Substack) almost as headless sync engines beneath serene `88%` Sol:OS Paper Sheets—turning *every* app into a native Daylight reader.
   - *Adversarial & Anti-Spoofing Caution (`carbon-adversary` / `carbon-security-sandbox`):* Heavy `88%` masks risk hiding important native app state transitions or feeling disorienting if overused; v1 should lead with **unoccluded Margins / Bounded Cards (`<= 30–35%`) + surgical Subtractive Paper Mats**, keeping `88%` Paper Sheets strictly opt-in under our four anti-spoofing guards (§3.3).
4. **Simultaneous Wacom Barrel "Point-and-Speak" Audio Buffer vs. Explicit `[🎙]` Tap (`carbon-ux-interaction` vs. `carbon-security-sandbox`):**
   - *Zero-Tap Fluidity (`carbon-ux-interaction`):* Holding the Tier-C Wacom barrel button could open a RAM-only ephemeral push-to-talk ring buffer (discarded instantly if silent, e.g., `✗` masking) so circling 4 tasks while saying *"Push to Friday"* completes on pen-up with zero extra taps.
   - *Acoustic Sanctuary Rule (`carbon-security-sandbox`):* Even an ephemeral RAM mic buffer on stylus clutch may surprise privacy-conscious Daylight owners unless opted-in; an explicit `[🎙]` tap on the Nib Whisper Pill is `1` extra tap for unambiguous acoustic trust.
5. **Absolute Lockout on Finance/Health Apps vs. Hardware-Authenticated "60-Second Single-Capture Unlock" (`carbon-security-sandbox`):**
   - `FLAG_SECURE`, Keyguard, Password Managers, and 2FA must have **zero override ever**. Open question: if a user explicitly wants to lasso 5 Venmo rows into a personal budget note or summarize their own MyChart visit summary into their local health journal, should v1 keep Banking & Health **100% locked out** for bright-line safety, or permit a double-power-press / biometric 60-second single-capture override?

---

## 7. Top 5 Strategic Decisions for Anjan

Distilling all 19 Stage-1 thinker questions and our Stage-2 peer debate down to the **five executive decisions** that lock Sol:OS's v1 product spec and 3-year AOSP roadmap:

### Decision 1 — Flagship Positioning & Re-Projection Boldness (*Augment Apps vs. "Apps as Headless Engines"*)
Do you want Sol:OS positioned publicly as **the Post-App-Silo OS layer** (*"every third-party app runs calmer, smarter, and more interconnected on Daylight than on iPad or Android"*), and on Axis II (`◫ View`), how far should v1 push along the spectrum from **Margin & Index-Card Augmentation (`<= 30–35%` cards + Subtractive Paper Mats)** toward **Full `<= 88%` "Sol:OS Paper Edition" Re-Projections** that cover noisy Gmail, Slack, and YouTube feeds with a unified Daylight reading surface?

### Decision 2 — `SENSITIVE_PERSONAL` Intelligence Boundary (*On-Device SLM vs. Zero-Retention Enclave + Offline Extractive Fallback*)
When a lawyer distills a redlined Word clause, a founder summarizes a 19-email Gmail thread, or a student generates Anki cards in a Wi-Fi-off sunlit park: should we **bundle a ~2 GB quantized on-device SLM in Sol:OS** so `SENSITIVE_PERSONAL` reads default to `100% On-Device / Network: None`, or keep the OS lean with **deterministic `<80 ms` local extractive fallbacks offline + an explicitly badged Zero-Retention Cloud Enclave** online?

### Decision 3 — AOSP Sovereignty Horizon (*Ship Tier-B `/system_ext` Now vs. Gate v1 on Tier-C Deep AOSP Hooks*)
Tier B (`/system_ext` priv-app) ships fast across current Sol:OS builds and already unlocks rotary `amber_rate` frontlight leases, `<16 ms` `TaskStackListener`, Keystore OAuth & `MemoryVault`, 1-tap `✎ Draw on Glass`, and `<40 ms` RAM-only RGBA sub-rect crops for **MS Word redlines** and **PDF textbook equation pipes**. Should Tier B be our immediate v1 ship target while staging **Tier C Deep AOSP** (**`InputDispatcher` Wacom barrel-button clutch**, **`WindowManager` `824 / 360 px` zero-occlusion Docked Margins**, and **`RenderEngine` 120 Hz live chroma-to-monochrome redline shaders**) for v1.5/v2—or are Barrel-Clutch Drawing and Docked Margins non-negotiable Day-1 pillars?

### Decision 4 — Personal OS `MemoryVault` Scope & Pipe Autonomy (*Entity Notebooks + Taint-Gated 2s Glide*)
Do you endorse our **Anti-"Recall" Memory & Staging Covenant**:
- **(a) Zero ambient scraping:** `MemoryVault` records *only* explicit user captures/pipes, scoped into explicit **Entity & Document Notebooks** (`person:rachel`, `doc:msa-v4`, `book:physiology`) rather than auto-bleeding context across unrelated apps; and
- **(b) Taint-gated staging:** User-authored `T2` flows (Ink → Todoist, Kindle/PDF arrow → Anki) glide smoothly through a **2.0-second cancellable Courier Slip + `[⟲ Undo Pipe]`**, while *any* `T3` untrusted external screen read (Gmail/Slack/Web) or `>= 3` batch mutation hard-requires **Explicit Tap-to-Confirm** with `attendees: []` locked and zero fragile A11y UI auto-clicking?

### Decision 5 — From Personal Hacks to "The Vellum Commons" (*Archetype Packs & De-Personalized Recipe Exchange*)
With `spec/app-archetypes.json` automatically classifying unseen apps (from **Xodo / VitalSource PDF Textbooks** and **MS Word Track Changes** to **Spotify, Anki, Zoom, Obsidian, and Linear**), every perfected `.solshim/2.0` tool—a musician's *A–B Phrase Looper*, a lawyer's *Monochrome Redline Lens*, a med student's *PDF-to-Anki Diagram Pipe*—becomes immediately portable across every user of that app or archetype. How early should Sol:OS launch a curated, de-personalized, Verifier-Nutrition-Labeled **Vellum Recipe Commons** (where imported recipes open in dry-run preview with their tactile tuning knobs unlocked)?
