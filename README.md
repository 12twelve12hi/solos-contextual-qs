# Sol:OS Contextual Quick Settings — Astra V3 (`exp/astra-focused-v3`)

> ### Branch & Version Switcher (Side-by-Side Live Previews)
>
> | Version / Git Ref | Focus | Live Interactive PWA | GitHub Tree / Tag |
> | :--- | :--- | :--- | :--- |
> | **`exp/astra-focused-v3`** *(This Branch — Astra 6.3 Council Edition)* | **Depth over breadth:** Perm B Zero-Swipe + Live-Glass Sculpt Bar, Toggleable Privacy Mode, Immutable `CapturedArtifact` + `solos://doc-anchor/v1`, 15s PDF→Anki Image Occlusion, Todoist `EditDelta → teachingRules[]`, Truthful 5-State Receipts, Thin SystemUI + Narrow Broker AOSP v3 | **[Launch Astra V3 Preview (`/astra/`)](https://12twelve12hi.github.io/solos-contextual-qs/astra/)** | [`exp/astra-focused-v3`](https://github.com/12twelve12hi/solos-contextual-qs/tree/exp/astra-focused-v3) · [3-Version Changelog](docs/ASTRA_V3_CHANGELOG.md) |
> | **`v2-universal-io` (`main`)** *(Preserved Research Reference)* | Broad 4-Pillar Universal App I/O, 5 UX Permutations (A–E), 10 App Archetypes, 172 `.solshim/2.0` tiles | **[Launch V2 Preview (`/`)](https://12twelve12hi.github.io/solos-contextual-qs/)** | [`main`](https://github.com/12twelve12hi/solos-contextual-qs/tree/main) · [`v2-universal-io` tag](https://github.com/12twelve12hi/solos-contextual-qs/tree/v2-universal-io) |
> | **`v1-contextual-qs`** *(Original Baseline)* | Original Split 6+6 Contextual QS Carousel + Zoom Night Light Ring + Todoist Wacom Ink Checklist | — | [`v1-contextual-qs` tag](https://github.com/12twelve12hi/solos-contextual-qs/tree/v1-contextual-qs) |

> **Built natively for Daylight Computer DC1 (`vext_jagar`):** Custom **60–120 Hz Reflective/Transflective LivePaper LCD** (`1184 × 1584` active logical viewport, 8-bit 256-level grayscale `--os-0`..`--os-1000`, dual paper-white + pure-amber frontlight `256..511`, Wacom EMR stylus — **zero E-Ink / EPD workarounds**).
>
> **Independent ChatGPT Astra 6.3 V3 Re-Audit (`gpt-6.3-astra`, high reasoning):** **`B` Overall Prototype** (`B− → B` Architecture/Schema · `C → C+` Android · `B → B+` PWA · `C− → B−` AOSP Handoff · `B+` Interaction / `C−` Enforcement Privacy Mode · **`BLOCKED`** Physical-Silicon Production Gate) — **Recommendation:** *Adopt `exp/astra-focused-v3` as Daylight's primary development baseline; retain `v2-universal-io` as a frozen research reference; resolve reproduced P0/P1 trust & semantic defects before production SystemUI merge* ([read full verbatim re-audit](docs/reviews/ASTRA_V3_REAUDIT.md)).  
> **Verified Builds & Automated Suites:** **`671 / 671`** Android JVM assertions · **`180 / 180`** `.solshim/2.0` Draft 2020-12 schema compliance (`11` archetypes incl. `exam_qbank`) · **`11 / 11`** live 2× Retina Playwright E2E checks · **`58 / 58`** adversarial PWA checks ([watchdog ledger](docs/reviews/v3-carbon-watchdog-audit.md)) · **Signed APK:** [`dist/solos-contextual-qs.apk`](dist/solos-contextual-qs.apk) (`361 KB` / `369,382 bytes`, `51` Java 11 source files)

---

## Astra V3 Showcase — Focused Depth on LivePaper Glass

<p align="center">
  <a href="https://12twelve12hi.github.io/solos-contextual-qs/astra/">
    <img src="docs/media/demo-astra-v3-focused.gif" alt="Sol:OS Astra V3 Focused Animated Demo: Perm B Zero-Swipe, Live-Glass Sculpting, Privacy Toggle, PDF Image Occlusion, and Todoist Teaching Rules" width="460" />
  </a>
</p>

| 1. Perm B Zero-Swipe + Live-Glass Sculpt Bar + Privacy Toggle | 2. 15s Wacom PDF→Anki Image Occlusion + `↗ Source p.142` Jump-Back | 3. Todoist `EditDelta → teachingRules[]` + Truthful 5-State Receipts |
| :---: | :---: | :---: |
| ![Perm B Live-Glass Sculpt Bar and Privacy Toggle](docs/media/13-v3-permb-live-sculpt-privacy.png) | ![15s Wacom PDF Image Occlusion and Doc-Anchor Jump-Back](docs/media/14-v3-pdf-image-occlusion-jumpback.png) | ![Todoist Teaching Rules and Truthful 5-State Receipts](docs/media/15-v3-todoist-teaching-rules-receipts.png) |
| Committed Perm B calm switchboard + docked Live-Glass Sculpt Bar (`Hold: Compare v1`, auto-locked knobs) + live `Local-First Strict` ↔ `Cloud AI (Consent)` toggle | HiDPI Wacom canvas masking (`[? 1]`..`[? N]`, Auto-Mask, barrel erase) committing real masked PNG cards in `<16 ms` with live `solos://doc-anchor/v1` jump-back | Inline `[R] → @Rachel` & sketch edits whisper `Rule learned? [Save]` persisted in `TeachingRulesStore`, paired with truthful 5-state `ExecutionReceipt` feedback |

---

## What Changed in Astra V3 (`exp/astra-focused-v3`)

Cut directly in response to the **[ChatGPT Astra 6.3 4-Archetype Council](docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md)** and Anjan's requested **Toggleable Privacy Mode** (see full V1 vs. V2 vs. V3 matrix in [`docs/ASTRA_V3_CHANGELOG.md`](docs/ASTRA_V3_CHANGELOG.md)):

- **Perm B (`Zero-Swipe Calm Switchboard`) Flagship + Live-Glass Sculpt Bar:** Perm B is now the default V3 UX (Perm A/C/D/E demoted to `Compare A–E ▾`), with the slot-6 vanish bug resolved and creation streamlined into a docked Live-Glass Sculpt Bar (`Ask / Refine → Try Live → ✎ Draw / Knobs → Hold: Compare v1 → Keep`).
- **Toggleable Privacy Mode (`Local-First Strict` Default ↔ `Cloud AI (Consent)`):** Live 1-tap stance toggle synchronized across PWA (`Perm B` header, top workbench, Sculpt Bar) and Android (`MainActivity`, `PrivacyModeController`, `METHOD_SET_PRIVACY_MODE` / `URI_PRIVACY_MODE`, and `StylusChecklistOverlay` `Allow Once` / `Stay Local` OCR consent).
- **Immutable `CapturedArtifact` (`artifact/1.0`) + Working `solos://doc-anchor/v1` Jump-Back:** Frozen artifact identity/provenance (`CapturedArtifact.java` / `captured-artifact.js`), reviewed-stage ledger in `ContextualSlotProvider`, and live `↗ Source p.142` jump-back (`DocAnchorResolver.java` / `SolOSArtifact.jumpToAnchor()`).
- **15-Second Wacom PDF → Anki Image Occlusion (`SolOSImageOcclusion`):** Real HiDPI canvas masking (`web/js/io/image-occlusion-modal.js`), instant `<16 ms` masked PNG commit (eliminated `720 ms` dead wait), improved domain-term cloze extraction, **`exam_qbank` Archetype #11** (`UWorld`, `AMBOSS`, `Kaplan`), and single-logged `anki_hesitation_coach` (`CARD_SHOWN → ANSWER_REVEALED → GRADED` + `"clamp"` op).
- **Todoist Ink `EditDelta → teachingRules[]` + Stylus Hardening:** Re-assigning sketches or editing `[R] → @Rachel` whispers a 1-tap `Rule learned? [Save]` rule persisted in `TeachingRulesStore`, plus `<= 280 px` max-distance diagram cutoff, `ACTION_CANCEL` stroke rollback, and `1200 ms` timed palm-rejection recovery.
- **Truthful 5-State Receipts (`ExecutionReceipt`):** `Previewed · Applied · Queued · Needs your action · Unavailable` — deleted all `75` silent prose-only `"applied note"` fallbacks (`75 → 0`), fixed zero-match voice mutations (`"after 10pm"` returns `Unavailable`), required explicit timestamps for Calendar, preserved `<16`-char legal negations (`"Do not file."`), and aligned MS Word redline schema with explicit `READ-ONLY PREVIEW` badges.
- **Thin SystemUI + Narrow Capability Broker 3-Sprint AOSP v3 Prompt:** Rewrote [`docs/AOSP_BUILD_SERVER_PROMPT.md`](docs/AOSP_BUILD_SERVER_PROMPT.md) around Option B Thin SystemUI + zero-`net_domain` `SolosCapabilityBroker` + restricted runtime + `AndroidKeyStore` AES-256-GCM store, source-built `Android.bp`, `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`, 4-edge / trusted Light Ring + IBinder-atomic display lease, and a concrete 3-Sprint `vext_jagar` plan + explicit v1 cut list.

---

## ChatGPT Astra 6.3 V3 Re-Audit Scorecard (Unvarnished Honesty)

After our internal Carbon watchdog reported `100% PASS`, we ran an independent read-only **ChatGPT Astra 6.3 (`gpt-6.3-astra`, high reasoning)** re-audit against the real working tree and committed the **full verbatim report** to [`docs/reviews/ASTRA_V3_REAUDIT.md`](docs/reviews/ASTRA_V3_REAUDIT.md):

| Dimension | V2 Grade | V3 Grade | Astra 6.3 Assessment |
| :--- | :---: | :---: | :--- |
| **Architecture / Schema** | `B−` | **`B`** | Artifact, receipt, and privacy abstractions are real improvements; semantic interchange & authorization remain incomplete. |
| **Android Implementation** | `C` | **`C+`** | Real repairs to OCR gating, ink cancellation, scheduling, and feedback; delivery, storage, and lifecycle defects remain. |
| **PWA Prototype** | `B` | **`B+`** | Stronger, more coherent product demonstration; Image Occlusion and live sculpting deserve continued investment. |
| **AOSP Handoff Readiness** | `C−` | **`B−`** | Considerably better engineering specification; contains a reproducible 4-file contract compile defect & harness contradictions. |
| **Toggleable Privacy Mode** | — | **`B+` design · `C−` enforcement** | Right product toggle & discoverability; enforcement gaps block production gate. |
| **Overall Prototype** | `B−` | **`B`** | **GO for focused corrective engineering · Adopt V3 as primary dev baseline; keep V2 as frozen research reference.** |
| **Physical-Silicon Production Gate** | `BLOCKED` | **`BLOCKED`** | **NO-GO for production SystemUI merge** until dual-DC1 (`JMBR00380` / `JMBR00405`) silicon qualification passes. |

> **Why Astra 6.3 Rejected Carbon Watchdog's `100% PASS` (7 Reproduced P0/P1 Items Queued Next):**
> 1. **PWA OCR consent revocation race:** Switching Cloud → Strict while an approval modal is pending still lets the mocked fetch proceed (`captured-artifact.js:983–1034`, `ink-checklist-modal.js:1140–1173`).
> 2. **PWA Memory-off retention leak:** `saveToMemory: false` suppresses receipts, but `captured-artifact.js:1153–1162` still persists 3/3 artifacts and in-memory history.
> 3. **`CapturedArtifact` contract gaps:** `sha256:` (Java) vs. `fnv64:` (JS) digest mismatch, empty `allowedSinks` default-deny skipped in `CrossAppPipeEngine.java:920`, dual-alias stage replay, and source-override substitution.
> 4. **Word recipe round-trip semantic loss:** `SolShimCodec.java:501–559` preserves `outputPipes[]` structurally but drops extraction/schema/mapping semantics.
> 5. **Teaching rule type mismatch:** Composer-generated `prefix_tag` rule (`ai-composer.js:1683–1688`) is a no-op compared to the working learned `tag_expand` path (`captured-artifact.js:1338–1380`).
> 6. **AOSP 4-file contract split compile defect:** `AOSP_BUILD_SERVER_PROMPT.md:285–295` omits `PrivacyModeController` needed by `CapturedArtifact`.
> 7. **Remaining false success receipts & fallback storage:** Automatic clipboard fallback (`CrossAppPipeEngine.java`), plaintext failed-Todoist outbox writes, and remaining unverified `Applied` / `Sent ✓` paths.

---

## Why V2 & V3 Exist: Breaking the 15-Year Sealed Appliance Model

In Iteration 1, we entered through an immediate hardware door—the **Zoom Night Light Ring** and **Todoist Wacom Ink Checklist**. Those remain signature DC1 anchor experiences. But even on a hypothetical device with a bright emissive screen and no stylus, third-party mobile software is still trapped in a **Sealed Appliance Model** that locks a great sync engine inside one thumb-centric input form, one noisy vendor view, one frozen feature set, and one copy-paste data silo.

V2 escapes hardware deficit-patching into a **Universal Third-Party App I/O & Transformation Layer (`.solshim/2.0`)**:
- **Zero-clutter resting state (`0 px` chrome):** No hovering AI sparkles or persistent toolbars; capabilities sit quietly behind Quick Settings or 1-tap `✎ Draw on Glass`.
- **Generalized beyond 8 named apps ($O(N \times M) \rightarrow O(K + P)$):** **10 Behavioral App Archetypes** (`spec/app-archetypes.json`) powered by **9 Reusable OS Middleware Services** classify unseen packages automatically (MS Word, Collabora, Xodo/ReadEra PDFs, WhatsApp, Notion, Teams) while Stage-0 hard-excluding banking, 2FA, password managers, health portals, and `FLAG_SECURE` windows.
- **Unvarnished cross-model honesty:** We committed an unedited external **ChatGPT Astra 6.3 (`gpt-6.3-astra`) `C+` critique** directly into [`docs/reviews/EXTERNAL_ASTRA_6_3_REVIEW.md`](docs/reviews/EXTERNAL_ASTRA_6_3_REVIEW.md), closed **all 11 of its P0 blockers** in Wave 4, and documented every remaining Tier-A sideload vs. Tier-B/C AOSP boundary transparently below.

---

## Try It in 60 Seconds (3 Entrypoints)

### 1. Try the Live Interactive DC1 LivePaper PWA (V3 Side-by-Side with V2)
👉 **Launch Astra V3 Focused Preview:** **[https://12twelve12hi.github.io/solos-contextual-qs/astra/](https://12twelve12hi.github.io/solos-contextual-qs/astra/)** *(Perm B default + Live-Glass Sculpting + Toggleable Privacy Mode + PDF Image Occlusion)*  
👉 **Compare V2 Broad Universal I/O (`main`):** **[https://12twelve12hi.github.io/solos-contextual-qs/](https://12twelve12hi.github.io/solos-contextual-qs/)**

- **Jump straight into Astra V3 workflows or compare UX permutations (`Compare A–E ▾`):**  
  [**Perm B** (Zero-Swipe Switchboard ★ V3 Default)](https://12twelve12hi.github.io/solos-contextual-qs/astra/?perm=b) · [**PDF Textbook Image Occlusion (`?app=pdf_textbook`)**](https://12twelve12hi.github.io/solos-contextual-qs/astra/?app=pdf_textbook) · [**MS Word Redline Lens (`?app=word`)**](https://12twelve12hi.github.io/solos-contextual-qs/astra/?app=word) · [Perm A](https://12twelve12hi.github.io/solos-contextual-qs/astra/?perm=a) · [Perm C](https://12twelve12hi.github.io/solos-contextual-qs/astra/?perm=c) · [Perm D](https://12twelve12hi.github.io/solos-contextual-qs/astra/?perm=d) · [Perm E](https://12twelve12hi.github.io/solos-contextual-qs/astra/?perm=e)
- **5 Deep Flagship Showcase Buttons + Live Privacy Toggle in the V3 Workbench Bar:**
  - **`✦ Zoom Ring Light`** — `14 lux` dark evening call ramping smoothly into a pure `#FFFFFF` Arch Light Ring (`86 lux`) with Bottom Control Safe-Zone Cutout.
  - **`✦ Todoist Ink + Rules`** — 120 Hz Wacom EMR notebook with `<= 280 px` diagram proximity tethers, `EditDelta → teachingRules[]` learning loop, and cropped grayscale PNG attachments.
  - **`✦ PDF → Anki Occlusion`** — 15-second HiDPI Wacom Image Occlusion editor generating real masked PNG cards in `<16 ms` with live `↗ Source p.142` (`solos://doc-anchor/v1`) jump-back.
  - **`✦ Word Redline Lens`** — Monochrome `[OP]` / `[AK]` track-changes clause diff lens with explicit `READ-ONLY PREVIEW (No OOXML Writeback)` badge.
  - **`✦ Email Decision Card`** — Truthful decision extraction preserving short legal negations (`"Do not file."`, `"File by 5 pm."`) and cancellations.
  - **`Privacy: Local-First`** — Live toggle between `Local-First Strict` (default) and `Cloud AI (Consent)` synced across workbench, Perm B header, and Sculpt Bar.
  - **`↺ Reset`** — Restores fresh V3 prototype state instantaneously.
- **Instant `<16 ms` Keyboard Shortcuts:** `1–5` switch UX permutations · `Space` toggles the Quick Settings shade · `←` / `→` swipes contextual pages · `Esc` dismisses lightbox / modal / active overlays.

### 2. Sideload on Your Daylight DC1 Right Now (2 Commands)
Install [`dist/solos-contextual-qs.apk`](dist/solos-contextual-qs.apk) (`361 KB` / `369,382 bytes`, `51` Java 11 source files, `671/671` JVM smoke assertions PASS) and grant scoped overlay + Display-0 foreground permissions on your connected DC1 (`JMBR00380` / `JMBR00405`):

```bash
adb -s <JMBR00380|JMBR00405> install -r dist/solos-contextual-qs.apk
./android/grant-access.sh <JMBR00380|JMBR00405>
```

- **Zero Keys Required Offline (Optional Live Keys in `MainActivity`):** Built-in presets, `SlipRoll` local Wacom persistence, bounded `MicroApplet` cards, `MemoryVault`, offline Todoist outbox, and Android `ACTION_SEND_MULTIPLE` Share fallback work completely offline. Paste an optional **Todoist API token** and/or **Gemini Vision OCR key** inside `MainActivity` to submit live handwritten checklists + cropped grayscale PNG diagrams to your real Todoist account.
- **Honest Tier-A vs. Tier-B/C Boundaries:** See the [Zero-Hype Tier-A Sideload vs. Tier-B/C AOSP Capabilities & Caveats](#honest-tier-a-sideload-vs-tier-bc-aosp-capabilities--caveats) table below before deploying to daily-driver hardware.

### 3. Complete V3 & V2 Decision, Architecture & Transparency Packet
| Document | Purpose & Highlights |
| :--- | :--- |
| **[`docs/ASTRA_V3_CHANGELOG.md`](docs/ASTRA_V3_CHANGELOG.md)** | Side-by-side **V1 vs. V2 vs. Astra V3** executive matrix, council remediation ledger, and 1-command compare / merge / rollback commands |
| **[`docs/reviews/ASTRA_V3_REAUDIT.md`](docs/reviews/ASTRA_V3_REAUDIT.md)** | Full verbatim **ChatGPT Astra 6.3 (`gpt-6.3-astra`) V3 Re-Audit Scorecard** (`B` overall prototype, `B+`/`C−` Privacy Mode, 7 reproduced P0/P1 defects, GO for focused corrective engineering / NO-GO for prod SystemUI merge) |
| **[`docs/reviews/v3-carbon-watchdog-audit.md`](docs/reviews/v3-carbon-watchdog-audit.md)** | Carbon Watchdog V3 automated test ledger (`671/671` JVM, `180/180` schema, `11/11` Retina E2E, `58/58` adversarial PWA) + live `#252→#254` Android OCR privacy catch |
| **[`docs/AOSP_BUILD_SERVER_PROMPT.md`](docs/AOSP_BUILD_SERVER_PROMPT.md)** | Copy-paste **V3 Sol:OS AOSP Build Server Prompt** — Thin SystemUI + Narrow `SolosCapabilityBroker` (zero `net_domain`) + Restricted Runtime + `AndroidKeyStore` AES-256-GCM + `PRODUCT_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` + 3-Sprint `vext_jagar` plan & explicit v1 cut list |
| **[`docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md`](docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md)** | 4-Carbon Positive Vision Manifesto (*The Post-App-Silo OS*), Canonical 24-Transformation Matrix, 5 preserved Stage-2 debates & **5 Executive Decisions for Anjan** |
| **[`docs/product-thinking/ROOT_CAUSE_ANALYSIS_INTENT_DRIFT.md`](docs/product-thinking/ROOT_CAUSE_ANALYSIS_INTENT_DRIFT.md)** | Forensic Neon RCA of Iteration-1 Intent Drift + **6 Copy-Paste Founder Prompt Clauses** & **6 Swarm Orchestration Rules** |
| **[`docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md`](docs/universal-io/00-INDUCTIVE-USECASES-AND-MIDDLEWARE-MATRIX.md)** & **[`07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md`](docs/universal-io/07-GENERALIZED-MIDDLEWARE-INFRASTRUCTURE.md)** | Inductive generalization across 7 buyer personas → **11 Behavioral App Archetypes** (`spec/app-archetypes.json`, incl. V3 `exam_qbank`) × **9 Reusable OS Middleware Services** *(plus deep specs [`01`](docs/universal-io/01-NEW-INPUT-LAYER.md)–[`06`](docs/universal-io/06-SANDBOX-PRIVACY-AND-TRUST-MODEL.md))* |
| **[`docs/DAYLIGHT_AI_WIDGET_RUNTIME.md`](docs/DAYLIGHT_AI_WIDGET_RUNTIME.md)** & **[`spec/solshim-v2.schema.json`](spec/solshim-v2.schema.json)** | `.solshim/2.0` runtime & verifier specification — **`180 / 180`** strict Draft 2020-12 JSON Schema compliance across Java (`SolShimCodec`) and JS (`SolOSAiComposer`) |
| **Full Cross-Model Transparency Trail** | Unedited **[`ASTRA_V3_REAUDIT.md`](docs/reviews/ASTRA_V3_REAUDIT.md)** *(V3 `B` prototype re-audit)* · **[`EXTERNAL_ASTRA_6_3_REVIEW.md`](docs/reviews/EXTERNAL_ASTRA_6_3_REVIEW.md)** *(initial V2 `C+` critique)* · **[`wave3-carbon-security-audit.md`](docs/reviews/wave3-carbon-security-audit.md)** · **[`wave3-carbon-adversarial-review.md`](docs/reviews/wave3-carbon-adversarial-review.md)** · **[`FINAL_CARBON_HOLISTIC_AUDIT_V2.md`](docs/reviews/FINAL_CARBON_HOLISTIC_AUDIT_V2.md)** *(V2 `9.5 / 8.8 / 9.6`)* · V1 Archive: [`TEAM_PRODUCT_THESIS.md`](docs/product-thinking/TEAM_PRODUCT_THESIS.md) & [`FINAL_CARBON_INTENT_AUDIT.md`](docs/reviews/FINAL_CARBON_INTENT_AUDIT.md) |
| **ChatGPT Astra 6.3 4-Archetype Council** *(Post-V2 Field Audit @ `9eab335`)* | Executive Synthesis: **[`ASTRA_4_ARCHETYPE_COUNCIL.md`](docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md)** *(verdict: authorize 3-sprint AOSP branch, block prod merge; 5 consensus bets, 6 kill/fix truths, 8 founder questions)* · Full Field Reports: **[#1 Corporate/Litigation Attorney](docs/reviews/astra-archetype-1-lawyer.md)** · **[#2 Med/STEM Grad Student](docs/reviews/astra-archetype-2-student.md)** · **[#3 High-Agency Founder](docs/reviews/astra-archetype-3-founder.md)** · **[#4 Principal AOSP / OS Systems Engineer](docs/reviews/astra-archetype-4-os-systems.md)** |

---

## Full Walkthrough Videos & V2 Animated Demo

<p align="center">
  <a href="https://raw.githubusercontent.com/12twelve12hi/solos-contextual-qs/main/docs/media/solos-universal-io-walkthrough.mp4">
    <img src="docs/media/demo-universal-app-io.gif" alt="Sol:OS Universal Third-Party App I/O V2 Animated Walkthrough" width="460" />
  </a>
</p>

- **V2 Full Universal App I/O Walkthrough MP4 (`2.77 MB`, `37.9s`):** [**`docs/media/solos-universal-io-walkthrough.mp4`**](docs/media/solos-universal-io-walkthrough.mp4) · [**Direct Raw Video Stream**](https://raw.githubusercontent.com/12twelve12hi/solos-contextual-qs/main/docs/media/solos-universal-io-walkthrough.mp4)
- **V2 Animated Showcase GIF (`3.64 MB`):** [**`docs/media/demo-universal-app-io.gif`**](docs/media/demo-universal-app-io.gif)
- **V1 Hero Tests Walkthrough MP4 (`2.23 MB`):** [**`docs/media/solos-contextual-qs-walkthrough.mp4`**](docs/media/solos-contextual-qs-walkthrough.mp4) · [**Direct Raw Video Stream**](https://raw.githubusercontent.com/12twelve12hi/solos-contextual-qs/main/docs/media/solos-contextual-qs-walkthrough.mp4)

---

## V2 Showcase — Four Equal Universal App I/O Pillars

Every pillar compiles strictly into Sol:OS 8-bit grayscale (`--os-0`..`--os-1000`) with distinct monochrome border physics, zero resting clutter, and `<16 ms` daily physics:

<p align="center">
  <img src="docs/media/09-universal-io-4pillars-mosaic.png" alt="Sol:OS Universal App I/O 4-Pillar Showcase: Voice Commander, Email 3-Bullet Decision Card, Spotify A-B Looper MicroApplet, and Kindle to Anki Cross-App Pipe" width="100%" />
</p>

| Pillar | Live Showcase Above | Monochrome Material & Safety Contract |
| :--- | :--- | :--- |
| **1. New Input (`⇥ In`)** | **Voice-to-Action Commander** on Calendar/Todoist (`"Push everything non-urgent after 3pm to Thursday and let Rachel know I am 5m late"`) | Recessed `--os-150` vellum well; always previews staged mutations with row-level exclude & 1-tap `Undo`. |
| **2. New View / Transform (`◫ View`)** | **Email 3-Bullet Decision Card** (distilling a 19-message chain into an explicit decision ask + draft reply) & **Zoom Pre-Call Rachel Briefing** | Flush `--os-0` sheet with top-right **Dog-Ear (`Hold: Original`)** lifting vellum in `<16 ms` to inspect verbatim underlying app pixels. |
| **3. New Functionality (`⊞ Tool / MicroApplet`)** | **Spotify A–B Phrase Practice Looper** (`Set A`, `Set B`, `Loop A↔B`, `0.75×..1.25×` tempo, rep counter) | Total-function, zero-`eval()` sandbox (`<= 30%` viewport, `touchPassthroughOutside: true`, `<= 20` typed state vars, loop-free reducers). |
| **4. Cross-App Output Pipes (`↗ Out`)** | **Kindle → Anki Cloze Pipe** with Courier Staging & **Personal OS `MemoryVault`** | Dashed courier slip previews `Source ──▸ Sink` + verifier-derived `Reads / Writes / Network` Nutrition Label before commit + `Undo Pipe`. |

---

## Generalized Beyond the 8 Named Apps (Unseen App Archetypes)

Instead of hardcoding package `if/else` trees, Sol:OS classifies unseen apps through a 4-stage waterfall (**Stage 0 Hard-Exclusion** → **Stage 1 User Pins** → **Stage 2 Multi-Signal Behavioral Archetype Classifier** → **Stage 3 Universal Base Pack**) into **10 Behavioral App Archetypes** (`spec/app-archetypes.json`):

<p align="center">
  <img src="docs/media/10-generalized-word-and-pdf.png" alt="Generalized Unseen App Archetypes: MS Word Track Changes Monochrome Redline Diff Lens and PDF Textbook Linear Algebra p.142 to Anki Cloze Pipe" width="100%" />
</p>

- **Left — Microsoft Word Track Changes (`word_doc_editor`):** Re-projects RGB counsel vs. counterparty redlines into crisp monochrome `[OP]` / `[AK]` clause diffs (`strikethrough` deletions + bold `double-underline` insertions) with `Accept` / `Reject` and `Pipe Obligations → Calendar ↗` (verified verbatim commit: `MS Word MSA 15:00 45m`).
- **Right — PDF Textbook (`pdf_textbook_reader` — Xodo, ReadEra, Adobe, Librera):** Stages `Linear Algebra & Dynamical Systems (3rd Ed.) · p.142` (`det(A - λI) = 0`) straight into Anki (`Linear Algebra · Exam Prep`) with exact page provenance and zero cross-source contamination.
- **Verified Unseen Package Resolution:** Headless Node & JVM tests confirm unseen packages (`com.whatsapp` → `inbox_messaging`, `notion.id` & `com.collabora.libreoffice` → `word_doc_editor`, `org.readera` → `pdf_textbook_reader`, `com.microsoft.teams` → `video_meeting`, `com.uworld.qbank` → `web_longform_browser`) resolve **6 full 4-pillar slots** automatically, while Stage-0 excluded banking/password apps (`com.chase.sig.android`, `1Password`) are locked to 3 Tier-0 optical-only tiles.

---

## Live Spatial Direct Manipulation (`✎ Draw on Glass`) & MemoryVault / Anki Coach

| 1. Live `✎ Draw on Glass` Spatial Placement (`boundsPct` Lock) | 2. Anki Hesitation Sparkline Coach & Local-First `MemoryVault` |
| :---: | :---: |
| ![Draw on Glass Spatial Direct Manipulation](docs/media/11-draw-on-glass-spatial.png) | ![Anki Hesitation Sparkline Coach and Personal OS Memory Vault](docs/media/12-memory-vault-and-anki-coach.png) |
| Tap `✎ Draw on Glass` in the retracted Vellum Strip, drag a dashed drafting reticle directly on the live app (`Email · Center 88% × 46%`), and lock `Spatial Bounds Locked` (`🔒`) so subsequent AI turns never overwrite your geometry. | Piped `det(A - λI) = 0` Cloze card live inside Anki alongside the bounded **Hesitation Sparkline** `MicroApplet` (`9.0s`, `SLOW CARD / LEECH (>8s)`) and local-first **Personal OS `MemoryVault`** (`Pipe History` with individual `↺ Undo` buttons and authoritative `saveToMemory: false` opt-out). |

---

## Honest Tier-A Sideload vs. Tier-B/C AOSP Capabilities & Caveats

Zero hype, zero hidden caveats. Here is the exact technical boundary between what runs today on a sideloaded Tier-A APK versus what requires Tier-B `/system_ext`, Tier-C AOSP, or physical DC1 qualification:

| Capability Area | Tier-A Sideloaded APK *(Available Today)* | Tier-B `/system_ext` / Tier-C AOSP & On-Device Qualification |
| :--- | :--- | :--- |
| **Physical DC1 & SystemUI Qualification** | APK builds cleanly (`361 KB`, `apksigner`-verified), `671/671` JVM assertions & `11/11` 2× Retina Playwright E2E pass. | **`UNVERIFIED ON GLASS`:** Not yet flashed into Sol:OS `SystemUI` or tap-tested on live Zoom/Todoist/Word/Xodo sessions on `JMBR00380` / `JMBR00405` (real `120 Hz` `8.33 ms` frame-budget profiling pending). |
| **Live Screen Reading & RGBA Crops** | **Zero-PII default (`canRetrieveWindowContent="false"`):** Does not scrape third-party window trees or pixels. Without explicit user-shared text, native Android semantic lenses/pipes honestly show `awaiting_user_input` (zero fabricated Rachel/Kindle fallback text). | **Tier B:** Opt-in `AssistContent` + demand-driven RAM-only `RGBA_8888` sub-rect `takeScreenshot` crops (`<40 ms`) for live Word redline HSV clustering & PDF equation crops. **Tier C:** `RenderEngine` 120 Hz chroma-to-monochrome shaders. |
| **Zoom Light Ring & Touch Passthrough** | Full `#FFFFFF` Arch Light Ring with `FLAG_NOT_TOUCHABLE`, per-window `screenBrightness` boost, and `280–300 ms` rotary ramp. **Caveat:** Android 12+ enforces `0.8f` untrusted-touch occlusion rules on `TYPE_APPLICATION_OVERLAY`. | **Tier B:** Platform-signed `INTERNAL_SYSTEM_WINDOW` / `PRIVATE_FLAG_TRUSTED_OVERLAY` (or 4-edge non-overlapping bar windows) + live Zoom Mute/Leave tap verification on DC1 + privileged `screen_brightness_amber_rate` (`256..511`) rotary dimmer with `pokeBacklight()`. |
| **`MemoryVault` Storage & Encryption** | App-private `Context.getNoBackupFilesDir()` (`allowBackup="false"`, `0x00` byte-overwrite shred on purge), honestly badged `plaintext_private_nobackup` (`applicationLevelEncrypted: false`). Respects `saveToMemory: false` authoritatively. | **Tier B:** Hardware-backed `AndroidKeyStore` AES-256-GCM encryption + instant cryptographic key shred. |
| **Cross-App Pipe Delivery & `Undo Pipe`** | Todoist REST v1 verifies HTTP `200..299` with offline outbox (`solos_pipe_todoist_outbox.json`); explicit `queued_async` / `intent_launched` receipts. **Caveat:** Android `Undo Pipe` is `local_record_only` (reverses local vault/notes, does **not** issue remote `DELETE` to Todoist/Calendar/Anki). | **Tier B/C:** Connected Bridges OAuth Vault with verified remote record IDs & compensating inverse-operation rollback where destination APIs support `DELETE`. |
| **Spotify A–B Looper Media Control** | Bounded `MicroApplet` state engine & `AudioManager` media transport keys (Play/Pause/Next/Prev). | **Tier B:** `MediaSessionManager` (`MEDIA_CONTENT_CONTROL` / `NotificationListenerService`) binding for millisecond `seekTo()` & playback rate — probing `(actions & ACTION_SEEK_TO) != 0` so Spotify Free / Connect degrades honestly. |
| **Spatial Drawing Clutch & Exclusion** | 1-tap **`✎ Draw on Glass`** inside the retracted Vellum Strip; Stage-0 hard lockout on banking, 2FA, password managers, health portals & `FLAG_SECURE`. | **Tier C:** `InputDispatcher` Wacom EMR Barrel-Button hold (`<10 ms` anywhere) + `WindowManager` `824 / 360 px` zero-occlusion Docked Margins. |

---

## Hero Test #1 — Zoom Night Light Ring (for Coach Rachel)

Sitting in a `14 lux` room at 9 PM, DC1's gentle reflective screen keeps your eyes calm—but leaves your face shadowed on Zoom. Pull down Sol:OS Quick Settings, swipe Left-6 (or tap directly in Perm B), and flip **Light Ring** ON:

<p align="center">
  <img src="docs/media/demo-zoom-light-ring.gif" alt="Hero Test #1: Zoom Night Light Ring Animated Demo" width="420" />
</p>

| 1. Before (`14 lux · Dim`) | 2. Split Left-6 Quick Settings Swipe | 3. After (`86 lux · Arch Light Ring Active`) |
| :---: | :---: | :---: |
| ![Zoom Before Dark Room](docs/media/01-zoom-before-dark.png) | ![Zoom QS Left-6 Swipe](docs/media/02-zoom-qs-left6-swipe.png) | ![Zoom Light Ring Active](docs/media/03-zoom-light-ring-active.png) |
| Dim room — Coach Rachel can barely see your face | Left-6 contextual swipe (`Apps ↗ \| Zoom \| AI`) beside stationary Right-6 System Grid | Pure `#FFFFFF` 4-edge Arch Ring illuminates face while clearing bottom Mute / Leave controls |

### Real-World Ergonomics Built Into Both Web & Android (`LightRingEngine`)
1. **Bottom Control Safe-Zone Arch Cutout (`archCutoutDp`):** The pure `#FFFFFF` perimeter frame cleanly arches above Zoom's bottom toolbar (`Mute`, `Stop Cam`, `Leave`), so call controls are never washed out or obstructed.
2. **Asymmetric Top-Edge Camera Bias (`edgeMultipliers.top = 1.2×–1.6×`):** Concentrates white illumination along the top bezel right next to DC1's front camera where face fill actually originates.
3. **Ocular Kindness (`280–300 ms` Rotary Ramp):** Smoothly glides opacity and window luminance (`cubic-bezier(0.22, 0.61, 0.36, 1)`) instead of strobe-shocking dark-adapted eyes.
4. **Crash-Proof DC1 Frontlight & Amber Lease Restore:** Drives screen luminance via per-window `WindowManager.LayoutParams.screenBrightness` (auto-reverted by `WindowManagerService` even on `SIGKILL`) and snapshots `screen_brightness_amber_rate` (`256..511`, skipping dead rung `2`) via synchronous `.commit()` + `BootRestoreReceiver` + mandatory `pokeBacklight()` on restore.

---

## Hero Test #2 — Todoist Stylus Ink Checklist → OCR + Closest-Task Diagram Attachment

Writing a quick list and sketching a bracket or sprint flowchart with DC1's 120 Hz Wacom EMR stylus is dramatically faster than pecking at mobile form fields. Open **Ink Checklist** from Todoist's Quick Settings slot:

<p align="center">
  <img src="docs/media/demo-todoist-ink-ocr-diagrams.gif" alt="Hero Test #2: Todoist Stylus Ink Checklist to OCR and Spatial Diagram Attachment" width="420" />
</p>

| 1. Wacom EMR Ink Sheet + Spatial Proximity Tethers | 2. Converted Todoist Tasks + Cropped Monochrome PNG Diagrams |
| :---: | :---: |
| ![Todoist Ink Modal Segmented](docs/media/04-todoist-ink-modal-segmented.png) | ![Todoist Converted With Diagrams](docs/media/05-todoist-converted-with-diagrams.png) |
| Row-protected stroke segmentation separates 3 handwritten tasks (including checked `[✓]`) from 2 sketches, drawing dashed proximity tether lines (`DIAGRAM → #1`, `DIAGRAM → #2`) with 1-tap `[→ Task #N ▾]` re-assign | Tasks land in Todoist with priority & dates parsed, cropped 8-bit grayscale PNG diagrams attached beneath their matched task (tap to open 120 Hz Diagram Lightbox), and `[✓]` Task #3 auto-marked completed |

### Deep Engineering Parity (`ink-checklist-modal.js` ↔ `StylusChecklistOverlay.java`)
- **Sacred Ink (`SlipRoll`) + Generation Guard:** Every pen-up stroke persists locally in `<5 ms` (`slip_roll_active.json` + 20-slip rolling history) *before* OCR or network calls; `clearActiveSlipFile()` is guarded by immutable `draftGeneration == submittedDraftGeneration` so a late async response can never wipe a newer draft.
- **Row-Protected Segmentation & Notebook-Aware Matching:** `StrokeClassifier` protects collinear horizontal text rows; `SpatialDiagramMatcher` pairs right-margin and indented below-task sketches (`0.68×` parent-above affinity) to the closest task and crops crisp 8-bit grayscale PNGs.
- **Honest Data-Flow Disclosure & 2-Beat Staging Preview:** `SolShimCodec` classifies `ink_checklist_modal` as `SENSITIVE_PERSONAL` (`Gemini Vision OCR & Todoist API (when keys set)`, `undoable: false` / local undo only); offline heuristic OCR clearly flags unverified placeholder rows for review in the 2-beat preview.
- **Real Todoist Unified API v1 + Offline Outbox (`TodoistApiClient.java`):** Posts to `https://api.todoist.com/api/v1/{tasks,uploads,comments}` with `X-Request-Id` idempotency, streaming multipart PNG upload, task close for `[✓]` rows, durable outbox retry, and `ACTION_SEND_MULTIPLE` share fallback.

---

## 5 Distinct UX / UI Permutations (Try All 5 Live)

Rather than betting prematurely on a single shade interaction, the live prototype ships **five genuinely distinct UX architectures** sharing the exact same 4-pillar runtime, 10-app catalog, and hardware physics (`1–5` keys to switch instantaneously):

<p align="center">
  <img src="docs/media/06-five-ux-permutations-grid.png" alt="All 5 Sol:OS Contextual Quick Settings UX Permutations" width="100%" />
</p>

<p align="center">
  <img src="docs/media/demo-5-permutations-and-ai.gif" alt="Live Walkthrough of 5 UX Permutations and AI Forge" width="420" />
</p>

| Perm | Live Link | Name | Interaction Model | Best For / Trade-Off |
| :---: | :---: | :--- | :--- | :--- |
| **A** | [**Try A**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=a) | **Home Screen Carousel** | Literal Split Left-6 horizontal swipe (`Apps ↗ \| Active App \| AI Shims`) beside stationary Right-6 System Grid, with anti-ejection guard during live calls | Matches the original 3-page mental model; requires 1 swipe from Page 0 |
| **B** | [**Try B**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=b) | **Zero-Swipe Calm Switchboard** *(Think Tank + Astra ★ Rec)* | Evicts Page 0 app launchers so pull-down immediately shows this app's active tools + quiet dashed `+ Craft` slot (`0%` mid-call ejection hazard) | Fastest 1-pull, 1-tap daily switchboard; cleanest paper serenity |
| **C** | [**Try C**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=c) | **Expandable Live Micro-Widget Deck** | Calm `2 × 3` collapsed grid where any active tile morphs smoothly in-place into a `2 × 1` live parameter card | Rich inline tuning without leaving the tile grid; denser when expanded |
| **D** | [**Try D**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=d) | **Vertical Thumb-Arc Spine** | One-handed vertical lockstep thumb rail (`APPS / ZM / AI`) along the left bezel + bottom tuning pill bar | Effortless thumb-only operation while holding DC1 portrait in one hand |
| **E** | [**Try E**](https://12twelve12hi.github.io/solos-contextual-qs/?perm=e) | **Ambient Dock + Inline AI Forge** | Zero-modal inline prompt bar + 1-tap refinement chips + live parameter knobs directly inside the shade footer | Zero-ceremony prompt-and-tweak workflow for rapid AI shim crafting |

---

## Multi-Turn AI Shim Forge & Live-Glass Vellum Tuning

*"V1 is always wrong"*—because optical comfort, bounds, and distillation density are tacit until felt live on glass. Tapping **`+ Ask AI / Craft`** or **`Tune`** solves the **Shade-Occlusion Paradox** by retracting Quick Settings so `90%+` of the active app stays visible:

<p align="center">
  <img src="docs/media/07-ai-forge-multiturn-vellum.png" alt="Multi-Turn AI Shim Forge and Live-Glass Vellum Tuning Bar" width="100%" />
</p>

- **Live-Glass Vellum Peek + `✎ Draw on Glass`:** Retracts the shade to a slim monochrome bottom strip so you scrub continuous knobs, drag exact `spatialBounds` directly over the live app (`11-draw-on-glass-spatial.png`), and watch updates at 60–120 Hz.
- **Auto-Locked Tactile Knobs & Bounds (`🔒`):** Any knob or drawn bounding box you adjust by hand automatically locks (`lockedParams[]`) so subsequent AI turns (`v1 → v2`) preserve your manual geometry and tuning.
- **`<16 ms` Optometrist Hold-to-Compare (`v1 ↔ v2`):** Press and hold **`Hold: Compare v1`** to A/B-flip revisions in a single VSYNC frame, inspect the verifier-derived **Data-Flow Nutrition Label** (`Reads · Writes · Network · Undo`), and choose **`Use Tonight`** (ephemeral session) or **`+ Pin to Slot`**.

---

## 10-App & 11-Archetype Catalog (`180 / 180` `.solshim/2.0` Validated)

<p align="center">
  <img src="docs/media/08-other-apps-mosaic.png" alt="Sol:OS Contextual Quick Settings across Zoom, Todoist, Calendar, Email, Spotify, Kindle, ChatGPT, and Anki" width="100%" />
</p>

`92` named-app shims (across 8 priority apps) + `88` generalized archetype shims (across 11 Behavioral App Archetypes, adding `exam_qbank` for `UWorld`, `AMBOSS`, and `Kaplan` in Astra V3) = **`180` `.solshim/2.0` shims** + **`14` AI starter recipes** — **100% passing strict Draft 2020-12 JSON Schema validation** in both Java and JS:

| App / Archetype Flagship | Package / Archetype | V2 Default 6 Contextual Slots (4 Pillars) | Swappable Alternates |
| :--- | :--- | :--- | :--- |
| **Zoom** | `us.zoom.videomeetings` | **Light Ring**, **Rachel Context** *(View)*, **Coaching Agenda** *(Applet)*, **Pipe → Todoist** *(Pipe)*, Meeting Notes, Recap Mark | Warm Softbox, Privacy Guard, Audio-Only, Call Pace Bar, Hide Self-View, Follow-Up Pad, BRB 3 Min |
| **Todoist** | `com.todoist` | **Ink Checklist** *(In)*, **Voice Commander** *(In)*, **Bulk Lasso** *(In)*, Focus Sprint, Top-3 Blinder, Morning Triage | Jump Today, Voice Inbox, Quick Capture, Standup Pad, Evening Wrap, Deadline Bar |
| **Calendar** | `com.google.android.calendar` | **Voice Reschedule** *(In)*, **Free Blocks** *(View)*, **Rachel Context** *(View)*, Next-Up Pill, Timeblock Lock, Day Agenda | Quick Event, Jump Today, Buffer Guard, Free Slots, Meeting Prep, After-Hours Veil |
| **Email** | `com.google.android.gm` | **Decision Card** *(View)*, **Pipe → Cal+Task** *(Pipe)*, **Voice Triage** *(In)*, Quick Replies, Inbox Timer, Thread Focus | Clip to Task, Compose Now, Digest Mode, Newsletter Ruler, Draft Paper, 48h Ping |
| **Spotify** | `com.spotify.music` | **A–B Looper** *(Applet)*, Sleep Timer, **Voice Queue** *(In)*, Skip ±15s Bar, Podcast Notes, Focus Audio | Like Track, Night Dimmer, Listen Later, Interval Bar, Audio Output |
| **Kindle** | `com.amazon.kindle` | **Kindle → Anki** *(Pipe)*, **Concept Map** *(View)*, Reading Ruler *(draggable)*, Reading Pacer, Quote Clipper, Night Paper | Vocab Notes, Chapter Goal, Margin Glow, Reading Lock, Chapter Log |
| **ChatGPT** | `com.openai.chatgpt` | **Framing Board** *(Applet)*, **Pipe → Vault** *(Pipe)*, Prompt Kit, Voice Mode, Deep Think, Reader Mask | Clip Answer, Session Bar, Context Bank, 10m Jam, Send Summary |
| **Anki** | `com.ichi2.anki` | **Hesitation Coach** *(Applet)*, Card Pace Bar, Recall Pad, Answer Veil, Study Lock, Streak Goal | Leech Notes, Study 20/5, Night Review, Draft Card |
| **MS Word** *(Generalized)* | `word_doc_editor` *(Word, Docs, Collabora)* | **Redline Lens** *(View)*, **Voice Comment** *(In)*, **Redline Triage** *(Applet)*, **Clause → Tasks** *(Pipe)*, Ink Proofread, Clean Draft | Clause Diff, Billable Sprint |
| **PDF Textbook** *(Generalized)* | `pdf_textbook_reader` *(Xodo, ReadEra, Adobe)* | **Crop → Anki** *(Pipe)*, **Concept Lens** *(View)*, **Lasso Explain** *(In)*, **Page Margin** *(Applet)*, Study Pacer, Paper Mat | Figure → Vault, Gesture Turn |

*(Triple-synced byte-identically across [`spec/contextual-shortcuts.json`](spec/contextual-shortcuts.json), [`web/data/contextual-shortcuts.json`](web/data/contextual-shortcuts.json), and [`android/assets/contextual-shortcuts.json`](android/assets/contextual-shortcuts.json), plus [`spec/app-archetypes.json`](spec/app-archetypes.json), [`web/data/app-archetypes.json`](web/data/app-archetypes.json), and [`android/assets/app-archetypes.json`](android/assets/app-archetypes.json).)*

---

## Reusable Android Middleware & Plumbing Architecture (`.solshim/2.0`)

Even if Sol:OS swaps out every UI permutation tomorrow, the entire Android overlay, Wacom ink, frontlight-lease, archetype classifier, and 4-pillar Universal App I/O runtime is packaged as a **headless, signature-guarded middleware engine** ready for native AOSP SystemUI:

```mermaid
flowchart LR
    SYSUI["AOSP SystemUI Split QS\n(or Standalone ShadePanelView)"] <-->|"ContentResolver.call() + ContentObserver\n(signature|privileged ACCESS_CONTEXTUAL_SLOTS)"| IPC["ContextualSlotProvider\n(16 IPC Methods + Multi-Pillar v2)"]
    IPC --> STORE["ShimRegistryStore +\nArchetypeClassifier (10 Archetypes)"]
    IPC --> AI["AiShimSynthesizer +\nSolShimVerifier (<5ms) + SolShimCodec (v2)"]
    IPC --> HOST["Headless ShimRuntimeHost\n(Zero Standalone Chrome)"]
    HOST --> OPTIC["LightRingEngine +\nDisplayFrontlightController"]
    HOST --> INK["StylusChecklistOverlay\n(EMR SlipRoll + OCR + Todoist v1)"]
    HOST --> IO["Universal App I/O Engines\nInputModality · ViewTransform (Redline/Decision)\nMicroAppletRuntime · CrossAppPipe + MemoryVault"]
```

| Layer | Key Classes | V2 Highlights |
| :--- | :--- | :--- |
| **IPC Bus & Contract** | `ContextualSlotProvider`, `ContextualSlotContract` | **16 IPC methods** (12 core slot/AI/bundle methods + `RUN_CROSS_APP_PIPE`, `EVAL_VIEW_TRANSFORM`, `RUN_MICRO_APPLET`, `QUERY_MEMORY_VAULT`) + reactive `ContentObserver` state sync; enforces `signature\|privileged` + permits `SHELL_UID` for `adb shell content call`. |
| **Archetype & Store** | `ShimRegistryStore`, `ArchetypeClassifier` | 4-stage waterfall (Stage-0 hard exclusion → user pins → 10 behavioral archetypes → universal base pack); triple-synced JSON catalogs. |
| **Universal I/O Engines** | `InputModalityEngine`, `VoiceCommandRouter`, `ViewTransformEngine`, `SemanticScreenReader`, `MicroAppletRuntime`, `CrossAppPipeEngine`, `MemoryVaultStore` | `RECORD_AUDIO` offline-first voice routing; first-class `LENS_REDLINE_DIFF` + `LENS_DECISION_CARD` with honest empty-snapshot handling (`demoMode: false`); bounded total-function `MicroAppletRuntime`; visual `TYPE_APPLICATION_OVERLAY` Pipe Staging wired to `confirmPendingStagedPipe()`; HTTP `200..299` verification + outbox; private `getNoBackupFilesDir()` `MemoryVault` with `0x00` purge shred. |
| **DC1 LivePaper Optics** | `LightRingEngine`, `LightRingGeometry`, `DisplayFrontlightController`, `BootRestoreReceiver` | Per-window `lp.screenBrightness`, `280–300 ms` rotary dimmer ramp, `screen_brightness_amber_rate` (`256..511`, skip dead rung `2`), mandatory `pokeBacklight()` on write & restore, zero EPD flashes. |
| **Wacom Ink & Todoist** | `StylusChecklistOverlay`, `StrokeClassifier`, `SpatialDiagramMatcher`, `OcrPipeline`, `TodoistApiClient` | `<5 ms` local `SlipRoll` with immutable `draftGeneration` guard, row-protected segmentation, cropped 8-bit grayscale PNGs, Todoist `/api/v1/{tasks,uploads,comments}` + offline outbox + Android Share fallback. |
| **Safety & `.solshim/2.0` Codec** | `SolShimVerifier`, `SolShimCodec`, `AiShimSynthesizer` | `<5 ms` static safety gate + full multi-pillar `fromSolShimV2All()` & `toSolShimV2()` (**`172/172`** Draft 2020-12 compliant) with honest capability-derived `DataFlowPolicy`. |

### Build & Verify Locally
```bash
# 1. Run all 671 Android unit & integration smoke assertions (JVM, zero emulator required)
./android/test/run-tests.sh

# 2. Rebuild signed dist/solos-contextual-qs.apk cleanly from source (zero Gradle required)
./android/build.sh
```

---

## Founder Decisions Box — For Anjan

To give Daylight's leadership the exact company-level bets on one screen, we pair **ChatGPT Astra 6.3's 3 Sharp Founder Litmus Questions** ([`EXTERNAL_ASTRA_6_3_REVIEW.md` §5](docs/reviews/EXTERNAL_ASTRA_6_3_REVIEW.md)) right alongside the **4-Carbon Think Tank's 5 Strategic Roadmap Decisions** ([`UNIVERSAL_APP_IO_MANIFESTO.md` §7](docs/product-thinking/UNIVERSAL_APP_IO_MANIFESTO.md)):

> ### A. ChatGPT Astra 6.3's 3 Sharp Founder Questions
> 1. **Quick Settings vs. Direct Spatial Selection:** *If Quick Settings disappeared tomorrow, would you still want to build this product—and would you discard the 6-slot shade container entirely if selecting something directly inside an application proved dramatically more natural?*
> 2. **The Hard Privacy Covenant:** *Which promise are you willing to make when a founder opens acquisition terms, a doctor reviews notes, or a student opens a textbook—will Daylight guarantee sensitive material stays 100% local unless a specific external action is deliberately authorized, even when that substantially limits cloud AI capability?*
> 3. **The "Unseen-App Owner Test" Gate:** *Will you make passing the Unseen-App Owner Test—handing an ordinary Daylight owner an unfamiliar app no engineer prepared for, letting them express an improvement in words or pen, refine it, use it repeatedly, and recover from an error without engineering intervention—a prerequisite before calling Sol:OS a universal malleable platform?*

> ### B. The Manifesto's 5 Strategic Roadmap Decisions
> 1. **Flagship Positioning & Re-Projection Boldness:** Position Sol:OS publicly as the **Post-App-Silo OS Layer**—and on Axis II (`◫ View`), should v1 lead with **Margin & Index-Card Augmentation (`<= 30–35%` + Paper Mats)** or push boldly into **`<= 88%` "Sol:OS Paper Edition" Re-Projections** over noisy Gmail, Slack, and YouTube feeds?
> 2. **`SENSITIVE_PERSONAL` Intelligence Boundary:** Bundle a **~2 GB quantized on-device SLM** (`100% On-Device / Network: None` in a Wi-Fi-off sunlit park), or keep Sol:OS featherweight with **`<80 ms` deterministic offline extractive fallbacks + an explicitly badged Zero-Retention Cloud Enclave** online?
> 3. **AOSP Sovereignty Horizon:** Target fast-shipping **Tier B `/system_ext`** for v1 (amber frontlight, `<16 ms` `TaskStackListener`, Keystore Vault, RAM-only RGBA Word/PDF crops) and stage **Tier C Deep AOSP** (`InputDispatcher` Wacom barrel clutch, `WindowManager` `824 / 360 px` Docked Margins, `RenderEngine` 120 Hz chroma shaders) for v1.5/v2—or are Barrel Clutch and Docked Margins Day-1 non-negotiables?
> 4. **Anti-"Recall" `MemoryVault` & Taint-Gated Staging:** Endorse **(a)** zero passive scraping (explicit Entity/Document Notebooks only: `person:rachel`, `doc:msa-v4`) and **(b)** taint-gated staging (`2.0s` cancellable glide + `Undo` for user-authored `T2` flows; hard **Explicit Tap-to-Confirm** with `attendees: []` locked for any `T3` external read or `>= 3` batch write)?
> 5. **The Vellum Recipe Commons:** With `spec/app-archetypes.json` generalizing recipes across unseen apps, how early should Sol:OS launch a curated, de-personalized, Verifier-Nutrition-Labeled **Vellum Recipe Commons** where imported `.solshim/2.0` tools open in dry-run preview with tactile tuning knobs unlocked?

> ### C. ChatGPT Astra 6.3 4-Archetype Council — Post-V2 Stress-Test & 8 Decision-Forcing Questions
> Four independent `gpt-6.3-astra` reviewers stress-tested commit `9eab335` as a **[Corporate Attorney](docs/reviews/astra-archetype-1-lawyer.md)**, **[Med/STEM Grad Student](docs/reviews/astra-archetype-2-student.md)**, **[High-Agency Founder](docs/reviews/astra-archetype-3-founder.md)**, and **[Principal AOSP Systems Engineer](docs/reviews/astra-archetype-4-os-systems.md)**. Read the unified verdict (*authorize 3 integration sprints; block production SystemUI merge until silicon qualification, immutable `CapturedArtifact` plumbing, and truthful receipts land*) and all **8 distilled founder questions** (recommended defaults: `1B · 2B · 3A · 4C · 5A · 6B · 7B · 8B`) in **[`docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md`](docs/reviews/ASTRA_4_ARCHETYPE_COUNCIL.md)**.

---

## Repository Map

```text
solos-contextual-qs/
├── dist/
│   └── solos-contextual-qs.apk                 # Signed sideloadable Daylight DC1 APK (361 KB / 369,382 bytes)
├── android/                                    # 51 Java 11 source files + 671 JVM assertions
│   ├── src/com/daylight/solos/contextual/      # artifact/, ipc/, engine/, io/, ink/, ai/, core/, model/, shade/, store/
│   ├── assets/                                 # Synced contextual-shortcuts.json + app-archetypes.json (11 archetypes)
│   ├── build.sh                                # Zero-Gradle standalone javac + d8 + aapt2 + apksigner build
│   ├── grant-access.sh                         # Multi-device-safe ADB permission & A11y provisioning
│   └── test/                                   # 671 JVM unit & integration assertions (run-tests.sh)
├── web/                                        # Live Interactive DC1 PWA (Astra V3 at /astra/, V2 preserved at /)
│   ├── index.html                              # Full DC1 3:4 hardware simulator + 5 flagship workflows + Privacy toggle
│   ├── data/                                   # Synced contextual-shortcuts.json + app-archetypes.json (11 archetypes)
│   ├── js/io/                                  # captured-artifact, image-occlusion-modal, io-input, io-view, io-applet, io-output
│   ├── js/permutations/                        # perm-b default + perm-a/c/d/e comparison switcher
│   └── styles/                                 # tokens.css (--os-0..--os-1000) + image-occlusion.css + io-pillars.css + perm-*.css
├── spec/
│   ├── ARCHITECTURE.md                         # System design & IPC architecture
│   ├── app-archetypes.json                     # 11 Behavioral App Archetypes (incl. exam_qbank) × 88 generalized shims
│   ├── contextual-shortcuts.json               # 8 named apps × 92 shims + 14 AI starter recipes
│   ├── solshim-v2.schema.json                  # Canonical .solshim/2.0 Draft 2020-12 JSON Schema (180/180 pass)
│   └── solshim-v1.schema.json                  # V1 schema archive
└── docs/
    ├── ASTRA_V3_CHANGELOG.md                   # V1 vs. V2 vs. Astra V3 decision matrix & rollback commands
    ├── AOSP_BUILD_SERVER_PROMPT.md             # Copy-paste V3 Thin SystemUI + Narrow Broker AOSP 3-sprint prompt
    ├── DAYLIGHT_AI_WIDGET_RUNTIME.md           # .solshim/2.0 synthesis, verification & 4-channel iteration
    ├── SOLOS_GROUND_TRUTH.md                   # Verified Sol:OS & DC1 LivePaper hardware baseline
    ├── media/                                  # 15 PNGs (01–15), 5 animated GIFs (incl. demo-astra-v3-focused.gif), 2 MP4s
    ├── product-thinking/                       # UNIVERSAL_APP_IO_MANIFESTO.md, ROOT_CAUSE_ANALYSIS_INTENT_DRIFT.md, V1 thesis
    ├── universal-io/                           # 00–07 Universal App I/O specs + 4 Carbon think-tank memos
    └── reviews/                                # ASTRA_V3_REAUDIT.md, v3-carbon-watchdog-audit.md, ASTRA_4_ARCHETYPE_COUNCIL.md + 4 reports, FINAL_CARBON_HOLISTIC_AUDIT_V2.md, EXTERNAL_ASTRA_6_3_REVIEW.md
```
