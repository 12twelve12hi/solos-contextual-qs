# Carbon Advisor #4 Review — Daylight AI Runtime, Sandboxing & Iteration-Loop Audit

**Reviewer:** `adv-carbon-ai` (Carbon Advisor #4 — Daylight AI Runtime, Sandboxing & Iteration-Loop Architect)  
**Target Hardware:** Daylight Computer DC1 — LivePaper Reflective/Transflective LCD (`1184 × 1584` active logical viewport, 60–120 Hz fluid VSYNC, 8-bit 256-level grayscale `--os-0`..`--os-1000`, dual paper-white + pure-amber frontlight `256..511`, Wacom EMR stylus; **zero E-Ink/EPD workarounds**)  
**Audit Scope (Read-Only):**
- `spec/solshim-v1.schema.json`, `spec/contextual-shortcuts.json`, `spec/ARCHITECTURE.md`
- `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md`, `docs/product-thinking/memo-carbon-2-ai-iteration.md`, `docs/product-thinking/memo-neon-2-os-malleable.md`
- `android/src/com/daylight/solos/contextual/ai/AiShimSynthesizer.java`, `model/ShimSpec.java`, `model/ShortcutSlot.java`, `ipc/ContextualSlotContract.java`, `ipc/ContextualSlotProvider.java`, `engine/{ShimEngineCoordinator,LightRingEngine,LightRingGeometry,LightRingView,FocusMaskEngine,OverlayBarEngine,QuickActionEngine}.java`, `shade/ShadePanelView.java`
- `web/js/ai-composer.js`, `web/js/customize-modal.js`, `web/js/permutations/perm-e-ambient-forge.js`, `web/js/shim-runtime.js`, `web/js/store.js`

---

## 0. Executive Verdict & Audit Scorecard

Wave 1 nails the **core architectural thesis**: compiling user intent into a declarative, `<4 KB` intermediate representation (`.solshim`) executed by native 60–120 Hz OS primitives with hardware state-restore guarantees is **categorically superior** to raw APK compilation or floating WebViews on Sol:OS.

However, **ruthless code-vs-spec interrogation reveals a severe gap between what `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md` promises and what `AiShimSynthesizer.java` + `web/js/ai-composer.js` + `customize-modal.js` + `perm-e-ambient-forge.js` actually execute today:**

| Audit Dimension | Architecture Doc Claim | Actual Wave 1 Code Reality | Grade |
|---|---|---|---|
| **1. Multi-Turn Iteration & `v1↔v2` Undo** | Stage 7 (`DAYLIGHT_AI_WIDGET_RUNTIME.md:88-91`) patches `{ currentSolShimJson, refinementPrompt }` at 60–120 Hz (`1.0.0 → 1.1.0`). | **0% implemented.** Both synthesizers are stateless one-shot template cloners. Follow-up prompts (*"make it warmer"*, *"move it to the bottom"*) destroy the active shim and replace it with an unrelated preset—and **leak orphaned live preview overlays** on the PWA canvas. | **F (P0)** |
| **2. Auto-Generated Tactile Knobs & Lock** | Surfaces 2–3 highest-leverage `liveControls` and preserves human knob turns across follow-up prompts. | `customize-modal.js` Ask AI tab renders **0 knobs**; `perm-e-ambient-forge.js` hardcodes `-8dp/+8dp` buttons *only* for `light_ring` (0 knobs for 6/7 shim types); human knob turns are wiped on re-prompt; `UiLightRing` is the *only* `$def` in `solshim-v1.schema.json` that even permits `liveControls`. | **D+ (P1)** |
| **3. Composable Primitives vs. Preset Ceiling** | 7 composable OS affordances (`DAYLIGHT_AI_WIDGET_RUNTIME.md:21-34`) + `UiMicroWidget` escape hatch. | `solshim-v1.schema.json:283` locks `ui` into a singular `oneOf` 7 rigid templates; `UiMicroWidget` crashes `ShimSpec.fromJson`; `edgeMultipliers` (top-heavy webcam ring) is unimplemented in all engines; subtractive `custom_rect` has zero coordinate properties in schema; `#FFFBF0` RGB color leaks into `shim-runtime.js:100`. | **C- (P0/P1)** |
| **4. Trust, Capability Tiers & Dry-Run** | Static `SolShimVerifier (<15 ms)` + 4-Tier capability consent badges + ephemeral `PreviewSession`. | `SolShimVerifier` **does not exist** in Android or Web. Android models omit `capabilities[]`, extract arbitrary `URI_PATTERN` schemes (`file://`, `intent://`, `javascript:`) into `Intent.ACTION_VIEW`, and `SYNTHESIZE_AI_SHIM` IPC mutates persistent storage with no `dry_run` mode. | **D (P0)** |
| **5. Android ↔ PWA ↔ Schema Parity** | "Exact same JSON runs in DC1 APK, AOSP SystemUI, and Web PWA" (`DAYLIGHT_AI_WIDGET_RUNTIME.md:107`). | **3-way schema schism.** `ai-composer.js:326-348` emits a `solshim` object failing **100% of required root keys** in `solshim-v1.schema.json`. Concrete enum/field mismatches (`peripheral_edges` vs `peripheral_vignette`, `bottom_bar` vs `bottom_pill`, `featherDp` vs `innerFeatherDp`, `ink_checklist_modal` `touchPassthrough`) cause broken cross-platform rendering today. | **D- (P0)** |

---

## 1. Deep Interrogation Findings (With Exact File & Line Evidence)

### 1.1 Multi-Turn Conversational Iteration Fails Catastrophically (And Leaks Orphan Shims)

Suppose Anjan opens Zoom at night, forges V1 (`"64dp light ring for Rachel"`), tests it live, and says any of the four natural follow-ups from our mandate. Here is the exact execution trace today:

1. **Follow-Up A: *"Make the top border thicker and softer!"***
   - **Schema/Doc claim (`DAYLIGHT_AI_WIDGET_RUNTIME.md:90, 226-228`):** Patches `ui.edgeMultipliers.top = 1.6`, `ui.innerFeatherDp = 18`, `version = "1.1.0"`.
   - **Actual Android trace (`AiShimSynthesizer.java:240-258`, `LightRingGeometry.java:97-100`, `LightRingView.java:103`):**
     - `AiShimSynthesizer` has **zero** parsing for per-edge multipliers (`top`/`bottom`/`left`/`right`) and **zero** support for `featherDp`/`innerFeatherDp`.
     - Worse: `"softer"` matches `lower.contains("soft")` at `AiShimSynthesizer.java:249`, which flips `warm = true` → sets `amberRateTarget = 380` (amber frontlight!) and overwrites `thicknessDp` from `64dp` to `64dp` uniform on all 4 sides!
     - Neither `LightRingGeometry.Bounds` (`LightRingGeometry.java:97-100`) nor PWA `renderLightRing` (`web/js/shim-runtime.js:102-105`) supports asymmetric per-edge thickness (`top != bottom`), making top-webcam bias (lighting the user's face without occluding Zoom's bottom Mute/Leave toolbar) physically impossible to render!
2. **Follow-Up B: *"Make it warmer"***
   - **Actual Android trace (`AiShimSynthesizer.java:117-150` + `spec/contextual-shortcuts.json:2080`):**
     - `recipe_light_ring.keywords` (`contextual-shortcuts.json:2080`) does **not** contain `"warm"` or `"warmer"` (`"warm"` only appears inside `extractParams.warm.keywords` at L2085, which `AiShimSynthesizer` ignores during scoring!).
     - `scoreRecipe("make it warmer", ...)` returns **`0`** for every recipe. `selectBestRecipe` falls through to `line 148` (`recipe_floating_scratchpad`)—**destroying the user's Light Ring and replacing it with `"Zoom Notes"` (`floating_drawer`)!**
   - **Actual PWA trace (`web/js/ai-composer.js:157-165, 219`):**
     - All recipes score `0`, so `best` defaults to `recipes[0]` (`recipe_light_ring`), **clobbering the user's `64dp` width back to `44dp`**, wiping `"Rachel Light Ring"` → `"Warm Light Ring"`, and minting a new random ID (`L309`).
3. **Follow-Up C: *"Move it to the bottom"*** (e.g., after creating a `300 WPM reading pacer` in Kindle)
   - **Actual PWA trace (`web/js/ai-composer.js:157-165`):** `"move it to the bottom"` scores `0` on `recipe_reading_pacer` and `0` on all recipes → falls back to `recipes[0]` (**`recipe_light_ring`**), **destroying the Reading Pacer and turning on a 44dp Light Ring!**
   - **Actual Android trace (`AiShimSynthesizer.java:148`):** Falls back to `recipe_floating_scratchpad`, **replacing the Reading Pacer with `"Kindle Notes"`!**
4. **Follow-Up D: *"Add a 10m timer"*** (while holding an active Light Ring draft)
   - Both `ai-composer.js` and `AiShimSynthesizer.java` match `MIN_PATTERN` / `"timer"` → `recipe_pomodoro_pill` and **blindly overwrite** the Light Ring instead of composing `[light_ring + overlay_bar]` into a compound shim/automation!
5. **CRITICAL LIVE BUG — Orphaned `Try Live` Overlay Leak in PWA (`perm-e-ambient-forge.js` & `customize-modal.js`):**
   - In `perm-e-ambient-forge.js:660-668`, clicking **`Try Live`** calls `api.testShimLive(forgedResult.tile, state.activeAppId)`, which inserts `state.activeShims[tile.id]` (`web/js/store.js:521`), even though `tile.id` is **not** in `slotOverrides` or `customShimsByApp`.
   - When the user types a refinement and clicks **`Forge`** (`perm-e-ambient-forge.js:393-401`) or clicks **`✕` Dismiss** (`L703-708`), `forgedResult` is overwritten with a brand-new `tile.id` (or `null`) **without calling `api.setShimActive(oldTileId, false)`**!
   - The exact same leak occurs in `customize-modal.js:676-693, 832-845` (`Test Live` → `Synthesize` again or `Close`). The old preview shim remains **permanently stuck ON over the DC1 screen** with zero UI tile on Page 1 or Page 2 to turn it off!

---

### 1.2 Auto-Generated Tactile Knobs Are Missing From Synthesis Cards & Unlocked Across Prompts

1. **Zero Knobs in `Ask AI` Modal (`web/js/customize-modal.js:197-255`) & Android (`ShadePanelView.java:1022-1093`):**
   - After synthesizing a shim in `customize-modal.js`, the user gets `Inspect JSON`, `Slot 1..6`, `Test Live`, and `Pin`. To adjust a slider, they must commit it to a slot (which closes the modal at L698), re-open the customizer on that slot, and switch to Tab 3 (`Tune Params`).
   - On Android (`ShadePanelView.java:1081-1092`), tapping `"Synthesize & Bind to Slot"` has **no preview card at all**—it immediately writes to disk and closes the modal.
2. **Hardcoded `light_ring`-Only Nudge in Permutation E (`web/js/perm-e-ambient-forge.js:165-169`):**
   - Inline Forge only renders `-8dp` / `+8dp` buttons when `tile.shim.type === 'light_ring'`. Synthesizing a timer pill, reading pacer, focus veil, reading ruler, or ink checklist renders **zero inline knobs**.
3. **Dead Schema Metadata (`liveControls` vs `adjustableControls`):**
   - `spec/solshim-v1.schema.json` defines `$defs/LiveControl` (`L556-569`), but **only attaches `liveControls` to `UiLightRing` (`L609-613`)**. Because every `$def` sets `"additionalProperties": false`, adding `liveControls` to `UiOverlayBar`, `UiFocusMask`, `UiFloatingDrawer`, or `UiInkChecklistModal` **fails JSON Schema validation**!
   - Meanwhile, `spec/contextual-shortcuts.json` (`L191, 348, 2106`) uses `config.adjustableControls: ["thicknessDp", ...]`, which is read by **zero** files in `web/` or `android/`.
4. **No `lockedParams` Constraint Preservation:**
   - If a user nudges Light Ring width to `60dp` in Permutation E (`L673-683`) and then types a follow-up prompt, re-synthesis has no `lockedParams` set and resets width back to `44dp`.

---

### 1.3 Closed Preset Ceiling vs. Composable Primitives (+ LivePaper RGB Leak)

1. **Singular `ui: oneOf` Blocks Multi-Primitive Composition (`spec/solshim-v1.schema.json:281-292`):**
   - A `.solshim` v1 artifact can only hold **one** UI primitive. Even on Android, `ShimEngineCoordinator.deactivateConflictingSurface` (`ShimEngineCoordinator.java:383`) and single-view fields in `FocusMaskEngine.java:45` (`View maskRoot`) / `OverlayBarEngine.java:41` (`View pillRoot`) prevent stacking two `focus_mask` Paper Mats (e.g., *Hide Zoom Self-View PiP* + *Mask Top Recording Banner*) simultaneously!
2. **`UiMicroWidget` (`solshim-v1.schema.json:862-910`) Is Unimplemented Vaporware:**
   - `UiMicroWidget` (`primitive: "micro_widget"`) is advertised in the schema and runtime doc (`L75`) as the composable layout tree (`row`, `column`, `metric`, `progress_bar`, `chip_button`, `slider`) for long-tail custom widgets.
   - **Code reality:** `ShimSpec.isValidType` (`ShimSpec.java:47-55`) **throws `JSONException("Unsupported shim type: micro_widget")`**, and `web/js/shim-runtime.js` (`L310-322`) silently drops it! Any schema-constrained LLM connected to `LlmBackend` that emits a valid `UiMicroWidget` will fail at runtime.
3. **Subtractive "Paper Mats" & `custom_rect` Schema Bug (`solshim-v1.schema.json:732-775`):**
   - `UiFocusMask.properties.maskRegion` (`L752`) includes `"custom_rect"`, and `UiFocusMask` sets `"additionalProperties": false` (`L734`), **yet defines zero `rectDp` / `x` / `y` / `width` / `height` / `anchorSelector` properties!** It is literally impossible to write a schema-valid `custom_rect` Paper Mat to cover noisy 3rd-party UI chrome.
4. **DC1 LivePaper 8-Bit Grayscale Violation (`web/js/shim-runtime.js:100`):**
   - Line 100 of `web/js/shim-runtime.js` computes:
     ```js
     const fill = amber > 300 ? '#FFFBF0' : (cfg.color || '#FFFFFF');
     ```
   - `#FFFBF0` is a warm **yellow-cream RGB color**, violating the official 8-bit monochrome Sol:OS palette (`--os-0` `#FFFFFF` .. `--os-1000` `#000000`) and `UiLightRing.fillToken` (`solshim-v1.schema.json:596`). Physical frontlight warmth on DC1 is an optical LED rail property (`screen_brightness_amber_rate`), never tinted RGB pixels drawn into the monochrome framebuffer!

---

### 1.4 Trust, Capability Sandboxing & Dry-Run Gaps

1. **`SolShimVerifier` Does Not Exist (`DAYLIGHT_AI_WIDGET_RUNTIME.md:72-79`):**
   - Zero static verification exists in `android/` or `web/`. In `AiShimSynthesizer.java:95-98`, LLM JSON output is accepted if `ShimSpec.isValidType(normalized.shim.type)` returns `true`—with **no touch-lockout check** (an LLM emitting a full-screen `focus_mask` with `touchPassthrough: false`, `opacity: 1.0`, `maskKind: "dim_veil"` will intercept touches; while `FocusMaskEngine.java:129` makes non-passthrough `dim_veil` tap-to-dismiss, `web/js/shim-runtime.js:235, 266` hardcodes `pointer-events:none` ignoring `touchPassthrough: false`, creating divergent touch semantics!), **no WCAG contrast check**, and **no `amberRateTarget` `[256..511]` verifier pass** prior to storage.
2. **Unvalidated Arbitrary URI Dispatch on Android (`AiShimSynthesizer.java:60, 365-373` → `QuickActionEngine.java:120-138`):**
   - `URI_PATTERN = Pattern.compile("([a-zA-Z][a-zA-Z0-9+.-]*://\\S+)")` extracts *any* scheme from a prompt (`intent://`, `file://`, `content://`, `javascript://`, `tel://`, arbitrary `http://`) and `QuickActionEngine` launches `new Intent(ACTION_VIEW, Uri.parse(intentUri))` with `FLAG_ACTIVITY_NEW_TASK` and **zero `allowedIntentSchemes` validation or Tier-2 confirmation dialog**.
3. **No Dry-Run Synthesis on Android IPC (`ContextualSlotProvider.java:243-266`):**
   - `handleSynthesizeAiShim` unconditionally calls `s.addCustomAiShim(pkg, result.slot, bindIndex)` (`L253`), mutating `filesDir/user_shims_v1.json` and firing `notifyChange()` before the user has ever previewed or approved the shim's capabilities.
4. **Under-Reported & Untiered Capabilities in PWA (`web/js/ai-composer.js:74-96`):**
   - `inferCapabilities(shim)` returns raw strings (`network.allowlisted_api`) with **no Tier (`0..3`)**, **no pinned domain (`api.todoist.com`)**, and **no rationale**. Worse, it omits `notification.filter` for `focus_mask` VIP curtains and omits `accessibility.node_read` (Tier 3) + `clipboard.bridge` (Tier 2) for `floating_drawer` clippers.

---

### 1.5 Complete Android ↔ PWA ↔ Catalog ↔ Schema Drift Matrix

Every row below is an active mismatch discovered across `spec/solshim-v1.schema.json`, `spec/contextual-shortcuts.json`, `AiShimSynthesizer.java` / Android engines, and `web/js/ai-composer.js` / PWA runtime:

| Area / Field | `solshim-v1.schema.json` | `contextual-shortcuts.json` | Android (`AiShimSynthesizer` / `ShimSpec` / Engines) | PWA (`ai-composer.js` / `shim-runtime.js` / `store.js`) | Runtime Impact Today |
|---|---|---|---|---|---|
| **Top-level `.solshim` envelope** | `schemaVersion: "solshim/1.0"`, `metadata`, `target`, `lifecycle`, `capabilities[]` (objects), `appearance`, `ui`, `teardown` | Uses `ContextualTile` (`id`, `label`, `shim: { type, config }`) | `ShortcutSlot` + `ShimSpec` (`ContextualTile` shape only; no `.solshim` serializer) | `ai-composer.js:326-348` emits `schema: "solshim/v1"`, `displayPolicy`, `trigger`, `primitive`, `capabilities: string[]` | **"Inspect JSON" in PWA fails 100% of `solshim-v1.schema.json` checks.** |
| **Provenance enum** | `metadata.provenance`: `"ai_synthesized"` (`L68`) | *(implicit)* | `ShortcutSlot.SOURCE_AI = "ai"` (`L16`) | `source: "ai"` (`ai-composer.js:319`) | Schema rejects `"ai"`. |
| **Primitive type names** | `light_ring`, `overlay_bar`, `floating_drawer`, `focus_mask`, `ink_checklist_modal`, **`micro_widget`**, **`action_macro`** (`L283-291`) | Uses **`quick_action`** & **`automation`**; omits `micro_widget` & `action_macro` | `ShimSpec.isValidType` (`L47-55`) accepts `quick_action` & `automation`; **rejects `micro_widget` & `action_macro`** | Handles `quick_action` & `automation`; **ignores `micro_widget` & `action_macro`** | Schema-valid `action_macro` & `micro_widget` fail on both Android & PWA. |
| **Macro sub-shim step `op`** | `"activate_ui"` (`L921`) | `"activate_shim"` (`L238, 557, 2289`) | `"activate_shim"` (`ShimEngineCoordinator.java:308`) | `"activate_shim"` (`store.js:423`) | Schema-valid `"activate_ui"` is a silent no-op on Android & Web. |
| **Light Ring feather key** | `innerFeatherDp` (`L595`) | *(omitted)* | `featherDp` in `LightRingEngine.java:93`; **never emitted** by `AiShimSynthesizer.java` | `featherDp` (`ai-composer.js:227`, `customize-modal.js:298`, `shim-runtime.js:51`) | Schema rejects `featherDp`; Android AI ignores `"soft"`/`"feather"`. |
| **Light Ring per-edge bias** | `edgeMultipliers: { top, bottom, left, right }` (`L583-593`) | *(omitted)* | **Unimplemented** in `AiShimSynthesizer`, `LightRingGeometry`, `LightRingView` | **Unimplemented** in `ai-composer`, `customize-modal`, `shim-runtime` | Cannot thicken top webcam edge without crowding bottom Zoom controls. |
| **Light Ring color & frontlight** | `fillToken` + nested `frontlight: { boostBrightness, targetBrightness, preferPaperWhiteFrontlight, amberRateTarget }` + `liveControls` | Flat `color`, flat frontlight keys, `adjustableControls: string[]` | Flat `color` & flat frontlight keys (`LightRingEngine.java:94-103`) | Flat `color` (`shim-runtime.js:100` leaks `#FFFBF0` RGB!) & flat frontlight keys | Nested `.solshim` `frontlight.*` config is ignored by both runtimes. |
| **`focus_mask` peripheral & chrome regions** | `maskRegion`: `full`, `top_half`, `bottom_half`, `center_band`, `bottom_right_pip`, **`peripheral_vignette`**, `custom_rect` (`L752`) | Uses **`top_and_bottom_chrome`** (`L1767`) & `maskKind`: **`hide_sidebar`** (`L1764`), **`answer_reveal_mask`** (`L1914`) | `AiShimSynthesizer.java:319-320` emits **`peripheral_edges`** & **`peripheral_dim`**; **`FocusMaskEngine.java` handles neither** (draws full-screen veil!) | `ai-composer.js:282` emits **`peripheral_vignette`**; `shim-runtime.js:233` also checks `bottom_third` | **BUG:** `"dim peripheral edges 40%"` on Android draws a full-screen veil instead of edge vignette; Android export breaks on Web! |
| **`overlay_bar` `position` enum** | `top_pill`, **`bottom_pill`**, `top_strip`, **`bottom_strip`**, `floating_corner` (`L624`) | Emits **`bottom_bar`** (`L1996`) | `AiShimSynthesizer.java:264` emits **`bottom_bar`**; `OverlayBarEngine.java:115` accepts `bottom_bar` or `bottom_pill` | `ai-composer.js:253`, `customize-modal.js:436`, `shim-runtime.js:145` ONLY check **`bottom_bar`** | Schema rejects `"bottom_bar"`; schema-valid `"bottom_pill"` renders at the **TOP** in PWA! |
| **`overlay_bar` `mode` enum** | `call_timer`, `pomodoro`, `reading_pacer`, `meeting_countdown`, `card_pace`, **`sleep_fade`**, `custom_hud` (`L628`) | Also uses **`daily_goal`** (`L1997`) & **`podcast_controls`** | `AiShimSynthesizer.java:288` emits **`sleep_timer`** | `ai-composer.js:249` leaves `mode: "pomodoro"` on sleep prompts | Schema rejects `sleep_timer`, `daily_goal`, `podcast_controls`. |
| **`floating_drawer` keys & `drawerKind`** | Requires `anchor`; uses **`allowStylusInk`** (`L709`); `drawerKind` has `prompt_library`, `scratchpad` (`L678, 681`) | Omits `anchor`; uses **`allowDraw`**; `drawerKind` uses **`prompt_templates`** (`L1788`), **`card_scratchpad`** (`L1892`) | Ignores `anchor` & `allowStylusInk` | Uses `allowDraw`; omits `anchor` | Catalog tiles `chatgpt_context_blocks` & `anki_scratchpad` fail schema validation. |
| **`ink_checklist_modal` config & passthrough** | Nested `paperStyle.ruling: "ruled_checklist"`, `stylus`, `pipeline.ocrBackend`, `dispatch`; `touchPassthrough` not true | Flat `paperStyle: "lined_checklist"`, `ocrMode: "hybrid"`, `touchPassthrough: false` | **`ShimSpec.java:236` defaults `touchPassthrough = true` when omitted!** | `store.js:969-977` fallback uses `androidSurface: "overlay_modal"`, `ocrPipeline`, `attachDiagramsByProximity` | 4 incompatible config shapes; `ShimSpec.fromJson` wrong passthrough default. |
| **Icon registry parity** | Pattern `^[a-z][a-z0-9_]{1,31}$` | Uses `edit` for `recipe_ink_checklist_modal` (`L2334`) | `SolIconView.java` | `ai-composer.js:135` dead fallback uses `stylus`; `DAYLIGHT_AI_WIDGET_RUNTIME.md` uses **`pen_checklist`**, **`flashcard`**, **`moon_music`** | Doc recipe icons missing from `web/js/icons.js` (silently degrade to `sparkles`). |

---

## 2. Prioritized Wave 2 Directives (Tagged by Owner)

### P0 — Must-Fix in Wave 2 (Correctness, Multi-Turn Loop, Schema Parity & Safety)

#### P0-1: Stateful Multi-Turn Refinement Loop (`v1 → v2 → v3`), Parameter Diffs, `<16ms` Hold-to-Compare Rollback & Orphan Preview Cleanup
- **Owners:** `@pwa-core` (`web/js/ai-composer.js`, `web/js/store.js`), `@plumbing-core` (`AiShimSynthesizer.java`, `ContextualSlotContract.java`, `ContextualSlotProvider.java`), `@pwa-ux-de` (`web/js/customize-modal.js`, `web/js/permutations/perm-e-ambient-forge.js`)
- **Required Changes:**
  1. **Stateful Refinement API (`@pwa-core`, `@plumbing-core`):**
     - Add `SolOSAiComposer.refine(currentDraft, deltaPrompt, lockedParams, catalog)` (and pass optional `{ baseDraft, lockedParams }` into `synthesize`).
     - On Android, add `AiShimSynthesizer.refine(ShortcutSlot baseSlot, String deltaPrompt, Set<String> lockedParamKeys, String packageOrAppId)` and evolve `LlmBackend` with a default method `refineSlotJson(ShortcutSlot baseSlot, List<String> history, Set<String> lockedKeys, String deltaPrompt, AppContextualProfile profile)`.
     - Support deterministic delta operators over *any* active draft without losing its `shim.type` or `id`:
       - **Dimensional & Optical Deltas:** `"thicker"` / `"wider"` (`+16dp`), `"thinner"` / `"slimmer"` (`-12dp`), `"top border thicker"` (`edgeMultipliers.top = 1.6`, `bottom = 0.85`), `"softer"` / `"feather"` (`innerFeatherDp = Math.min(36, prev + 12)` — **do NOT hijack `"soft"` as `warm` when modifying edge geometry!**), `"warmer"` / `"amber"` (`amberRateTarget = Math.min(480, prev + 80)`, `preferPaperWhiteFrontlight = false`), `"cooler"` / `"paper white"` (`amberRateTarget = 256`), `"brighter"` / `"dimmer"` (`±0.15`), `"longer"` / `"shorter"` (`±10m`).
       - **Positional Deltas:** `"move to bottom"` / `"at the bottom"` → mutates `overlay_bar.position = "bottom_pill"`, `floating_drawer.anchor = "bottom"`, `focus_mask.maskRegion = "bottom_half"`, or `light_ring.edgeMultipliers = { top: 0.5, bottom: 1.8, left: 0.8, right: 0.8 }` **in-place** without ever falling back to `recipe_light_ring` or `recipe_floating_scratchpad`!
       - **Additive Composition Deltas:** `"also add a 10m timer"` / `"plus quiet DND"` on an existing visual shim promotes the draft to a multi-surface layer / `automation` macro preserving the V1 shim as step 1 + adding the new `overlay_bar` / `set_system_setting` step 2!
  2. **Revision Stack (`v1 · v2 · v3`), Diff Receipt & `<16ms` Hold-to-Compare (`@pwa-ux-de`, `@pwa-core`):**
     - When `openState.synthesis` (`customize-modal.js`) or `forgedResult` (`perm-e-ambient-forge.js`) already exists, switch the prompt bar CTA to **`Refine v2`** (with a small **`+ New`** reset button beside it).
     - Store `revisions: [{ version: '1.0.0', prompt, tile, solshim, diffSummary, lockedParams }]` (up to 8 snapshots, `<4 KB` each).
     - Display a crisp 1-line **Monochrome Diff Chip** (e.g., `v1 → v2: topEdge 1.0× → 1.6× · innerFeatherDp 6dp → 18dp`) and a tactile **`[ ⟲ v1 | v2 ]` + `[Hold: Compare]`** segmented pill that swaps the live overlay + frontlight state in `<16ms` (single frame, zero modal flash).
  3. **Fix Orphaned Live-Preview Overlay Leak (`@pwa-core`, `@pwa-ux-de`):**
     - Track `activePreviewTileId` in `store.js` (`api.startPreviewSession(tile, appId)` / `api.endPreviewSession({ commit })`). Whenever a preview is refined (keeping a stable preview `id`), dismissed (`✕`), or closed without pinning, atomically tear down the ephemeral preview shim and restore `priorDisplaySnapshot`!

#### P0-2: Unify `.solshim` v1 Schema, Catalog, Android & PWA Codec + Implement Asymmetric `edgeMultipliers`
- **Owners:** `@ai-widget-architect` (`spec/solshim-v1.schema.json`, `spec/contextual-shortcuts.json`, `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md`), `@plumbing-core` (`ShimSpec.java`, `ShortcutSlot.java`, `AiShimSynthesizer.java` + coordinate with `@plumbing-engines` on `LightRingGeometry.java` / `LightRingView.java` / `FocusMaskEngine.java`), `@pwa-core` (`web/js/ai-composer.js`, `web/js/shim-runtime.js`, `web/js/store.js`)
- **Required Changes:**
  1. **Real `SolShimCodec` (`@pwa-core`, `@plumbing-core`):** Fix `web/js/ai-composer.js:326-348` (and add `SolShimCodec.java` on Android) so `"Inspect JSON"` and bundle export emit **100% valid `solshim/1.0` documents** passing `spec/solshim-v1.schema.json` (`schemaVersion: "solshim/1.0"`, `metadata`, `target`, `lifecycle`, `CapabilityDeclaration[]`, `appearance`, `ui`, `teardown`).
  2. **Reconcile Every Drifted Field & Enum (`@ai-widget-architect`, `@plumbing-core`, `@pwa-core`):**
     - **`focus_mask`:** Standardize on `maskRegion: "peripheral_vignette"` in `AiShimSynthesizer.java:319` (accepting `"peripheral_edges"` as legacy alias) AND implement vignette/edge + `top_and_bottom_chrome` rendering in `FocusMaskEngine.java` so peripheral dimming on Android no longer draws a full-screen opaque veil! Add `hide_sidebar`, `top_and_bottom_chrome`, and `custom_rect` `boundsDp: { left, top, right, bottom }` to `solshim-v1.schema.json`; normalize `answer_reveal_mask` ↔ `answer_mask`.
     - **`overlay_bar`:** Accept `"bottom_pill"`, `"bottom_strip"`, and legacy `"bottom_bar"` identically in `solshim-v1.schema.json`, `shim-runtime.js:145`, `customize-modal.js:436`, and `OverlayBarEngine.java:115`. Standardize `"sleep_fade"` across `AiShimSynthesizer.java:288` and `ai-composer.js:249` (and add `"daily_goal"` + `"podcast_controls"` to `solshim-v1.schema.json:628`).
     - **`light_ring`:** Standardize `innerFeatherDp` (reading `featherDp` as alias), remove the illegal `#FFFBF0` RGB hex from `web/js/shim-runtime.js:100` (use `--os-0` `#FFFFFF` or `--os-50` `#F7F7F7` strictly!), and implement `edgeMultipliers: { top, right, bottom, left }` in `LightRingGeometry.java` (`innerTop = thicknessPx * topMult`, etc.), `LightRingView.java`, and `web/js/shim-runtime.js:102-105`!
     - **`ink_checklist_modal` & `floating_drawer`:** Fix `ShimSpec.java:236` so `TYPE_INK_CHECKLIST_MODAL` defaults to `touchPassthrough = false` (never `true`!); clean up the rogue `overlay_modal` stub in `web/js/store.js:969`; align `allowStylusInk` / `allowDraw`, `anchor`, `prompt_library`, and `scratchpad` across catalog and schema; add missing `pen_checklist`, `flashcard`, `moon_music` glyphs to `web/js/icons.js` (or update doc recipes to `edit`, `layers`, `music`).
     - **Macro/Primitive parity:** Alias `automation` ↔ `action_macro` and `activate_shim` ↔ `activate_ui` cleanly in `SolShimCodec`, and add `quick_action` (or compile `quick_action` to a 1-step `action_macro`) so zero catalog tiles fail schema validation.
  3. **Automated Parity Gate:** Add a Node/JVM test (`SmokeTest` + `node` check) verifying every tile and `aiRecipe` in `spec/contextual-shortcuts.json` + 20 synthesized outputs validate cleanly with zero drift across `spec/`, `web/data/`, and `android/assets/`.

#### P0-3: Implement `SolShimVerifier`, Tier 0–3 Capability Nutrition Labels, URI Scheme Guardrails & Android `DRY_RUN` Preview
- **Owners:** `@plumbing-core` (`SolShimVerifier.java`, `AiShimSynthesizer.java`, `ContextualSlotContract.java`, `ContextualSlotProvider.java`), `@pwa-core` (`web/js/ai-composer.js`, `web/js/store.js`), `@pwa-ux-de` (`web/js/customize-modal.js`, `web/js/permutations/perm-e-ambient-forge.js`)
- **Required Changes:**
  1. **Deterministic `<5ms` `SolShimVerifier` (`@plumbing-core`, `@pwa-core`):**
     - Enforce before any preview or pin:
       - *Touch-Lockout Immunity:* Force `touchPassthrough = true` on `light_ring`; require `tapToDismiss = true` (or explicit dismiss button) on any full-screen `focus_mask` with `touchPassthrough == false` and `opacity > 0.35`. (Also fix `web/js/shim-runtime.js:235, 266` to honor `touchPassthrough: false` + `tapToDismiss` instead of hardcoding `pointer-events:none`!)
       - *DC1 Hardware Guardrails:* Clamp `amberRateTarget` to `[256, 511]`, `thicknessDp` to `[12, 120]`, `forbidEpdWorkarounds = true`, and verify all color tokens belong to `SolOsGrayscaleColor` with `>= 4.5:1` (`7.0:1` body) WCAG luminance contrast.
       - *Intent & Network Pinning:* Restrict `AiShimSynthesizer.java:365` `URI_PATTERN` and `QuickActionEngine` to an explicit scheme allowlist (`https://`, `mailto:`, `todoist://`, `anki://`, `googlecalendar://`, `spotify:`)—**hard-rejecting `file://`, `content://`, `javascript:`, `intent://` arbitrary component injection, and unpinned `http://`**.
  2. **Android Non-Mutating `EXTRA_DRY_RUN` Synthesis (`@plumbing-core`):**
     - Add `EXTRA_DRY_RUN = "dry_run"` to `ContextualSlotContract.METHOD_SYNTHESIZE_AI_SHIM` (`ContextualSlotProvider.java:243`). When `dry_run == true`, return `{ slot_json, capabilities_json, verifier_report_json, summary }` **without** writing to `ShimRegistryStore` until the user explicitly confirms `Pin`!
  3. **Human-Readable Tier 0–3 Capability Nutrition Label & Dry-Run Staging (`@pwa-ux-de`, `@pwa-core`):**
     - Replace raw developer strings (`network.allowlisted_api`) on AI preview cards with structured Tier badges:
       - `Tier 0 · Visual & Local Only` (auto-approved)
       - `Tier 1 · DC1 Frontlight / Audio (Auto-restores on exit)`
       - `Tier 2 · External Bridge → api.todoist.com / Intent` (**shows 1-tap Dry-Run Simulation / Visual Staging Gate** before writing real tasks or firing external intents)
       - `Tier 3 · Reads Active App Selection (Scoped to <package>, passwords stripped)` (**requires explicit 1-tap per-app consent toggle before Pin**).

---

### P1 — High-Impact Wave 2 Upgrades (Tactile Knobs, Live-Glass Peek & Composable Layer Graph)

#### P1-1: Auto-Generated Tactile Knobs (`liveControls`) on Every AI Synthesis Card + Pinned User-Knob Lock + Auto-Peek
- **Owners:** `@pwa-ux-de` (`customize-modal.js`, `perm-e-ambient-forge.js`), `@pwa-core` (`ai-composer.js`), `@ai-widget-architect` (`solshim-v1.schema.json`), `@plumbing-core` (`AiShimSynthesizer.java`)
- **Required Changes:**
  1. Add optional `"liveControls": { "type": "array", "maxItems": 3, "items": { "$ref": "#/$defs/LiveControl" } }` to **every** UI `$def` in `solshim-v1.schema.json` (not only `UiLightRing`).
  2. Have `ai-composer.js` and `AiShimSynthesizer.java` emit 2–3 context-ranked `liveControls` for **every** synthesized shim:
     - `light_ring`: `Ring Width (16–96dp)`, `Top Edge Bias (0.8×–2.0×)`, `Warmth (256 Paper ↔ 480 Amber)` (or `Inner Feather 0–32dp` when `"soft"` is requested).
     - `overlay_bar`: `Duration (1–120m)`, `Pace (WPM or s/card)` / `Wrap Alert (1–15m)`, `Position (Top ↔ Bottom)`.
     - `focus_mask`: `Veil Opacity (15–98%)`, `Aperture / Height (48–320dp)`.
     - `ink_checklist_modal`: `Line Spacing (28–56dp)`, `Send Mode (Visual Staging ↔ Instant)`.
  3. Render these 2–3 scrubbers **directly inside the Ask AI synthesis card** (`customize-modal.js` & `perm-e-ambient-forge.js`) so users tune V1 at 60–120 Hz *before* pinning—and **auto-engage translucent Live-Glass Peek** while a slider is actively dragged so the Quick Settings shade doesn't blind the user from seeing Rachel's Zoom video or Kindle's text underneath!
  4. **Pinned Knob Invariant:** Record any user-adjusted `paramPath` in `draft.lockedParams`. Subsequent `Refine` prompts MUST hold `lockedParams` fixed unless the user's new prompt explicitly names that dimension.

#### P1-2: Evolve Singular `ui` Into a Composable 4-Plane Graph (`surfaces[] × input × hardware × bridges[]`) + First-Class Subtractive "Paper Mats"
- **Owners:** `@ai-widget-architect` (`solshim-v1.schema.json`, `DAYLIGHT_AI_WIDGET_RUNTIME.md`), `@pwa-core` (`shim-runtime.js`, `ai-composer.js`), `@plumbing-core` (coordinate multi-instance surface keying with `@plumbing-engines`)
- **Required Changes:**
  1. Allow `surfaces: UiPrimitive[]` (`maxItems: 4`, backwards-compatible with singular `ui`) so a single AI shim can stack e.g. **Top-Biased Light Ring** + **Hide Self-View Paper Mat** + **45m Coaching Timer Pill** as one coherent *"Rachel Night Call"* layer, rather than forcing awkward single-type clobbering (`ShimEngineCoordinator.java:383`).
  2. Add first-class **Subtractive "Paper Mats"** (`maskKind: "paper_mat"`, `fillToken: "--os-0" | "--os-50"`, `boundsDp: { x, y, width, height }` or semantic region `bottom_right_pip` | `bottom_nav_bar` | `top_toolbar` | `feed_below_fold`) so users can ask AI to *"cover the distracting self-view / feed / bottom bar with clean paper"*.
  3. Either implement a compact, real **`UiMicroWidget` renderer** (~100 LOC DOM/LinearLayout interpreter for `row`, `column`, `text`, `metric`, `progress_bar`, `chip_button`, `slider`) in `web/js/shim-runtime.js` + Android, **or** remove `UiMicroWidget` from the v1 `oneOf` grammar passed to `LlmBackend` so constrained LLM decoding never emits an unexecutable primitive.

---

### P2 — Strategic Polish (Session Jigs, Fork-and-Feel Recipe Cards & Safe Self-Healing)

#### P2-1: Zero-Ceremony Ephemeral Session Mode ("Use Just for Tonight")
- **Owners:** `@pwa-ux-de`, `@pwa-core`, `@plumbing-core`
- Add a **`Use Tonight (Session)`** action alongside `Pin to Slot`: runs the synthesized shim immediately with `scope: "app_session"`, auto-restores frontlight/DND when leaving the app, and surfaces a calm post-session toast (`Night Light Ring restored warmth · [Pin to Zoom] [Done]`) instead of cluttering permanent slots with one-off experiments.

#### P2-2: De-Personalized `.solshim` Export ("Fork-and-Feel" Community Recipes)
- **Owners:** `@ai-widget-architect`, `@pwa-core`, `@plumbing-core`
- When exporting a `.solshim` JSON card, strip personal strings (`"Rachel"`, `"@daylightcomputer.com"`, raw prompt PII) into `templateVariables` (`vipSenders`), never include API tokens, and flag `liveControls` as `unlockedOnImport: true` so recipients open shared recipes directly in Live Preview with 3 tuning knobs active.

#### P2-3: Split Read-Only vs. Action-Dispatch Self-Healing Policy
- **Owners:** `@ai-widget-architect`, `@plumbing-core`
- In `solshim-v1.schema.json` (`selfHealing`, `L293-309`), enforce that silent fallback (`fallback_to_clipboard`) applies *only* to `accessibility.node_read`; when a 3rd-party app update breaks an `accessibility.action_dispatch` selector, require `prompt_user_rebind` (1-stroke stylus circle re-anchor) rather than silently guess-clicking mutated UI.

---

## 3. Summary Owner Action Matrix for Wave 2

| Owner | Must-Land Wave 2 Deliverables |
|---|---|
| **`@ai-widget-architect`** | Fix `solshim-v1.schema.json` (`liveControls` on all primitives, `custom_rect` `boundsDp`, `surfaces[]` multi-primitive array + Paper Mat anchors, unified `overlay_bar`/`focus_mask`/`floating_drawer`/`action_macro` enums, read-vs-write `selfHealing` rule, valid icon keys in `DAYLIGHT_AI_WIDGET_RUNTIME.md`). |
| **`@plumbing-core`** | Add stateful `AiShimSynthesizer.refine(...)` + `lockedKeys` + positional/edge/additive delta rules; implement `SolShimCodec.java` & `<5ms` `SolShimVerifier.java` (touch-lockout, contrast, URI scheme allowlist); add `EXTRA_DRY_RUN` to `ContextualSlotContract.METHOD_SYNTHESIZE_AI_SHIM`; fix `ShimSpec.java:236` `ink_checklist_modal` `touchPassthrough` default (`false`); normalize `peripheral_vignette` & `sleep_fade`. |
| **`@pwa-core`** | Add `SolOSAiComposer.refine(...)` with `lockedParams` + `edgeMultipliers` + real `solshim/1.0` `SolShimCodec` (`ai-composer.js:326-348`); implement `SolOSShimVerifier` + transactional `PreviewSession` in `store.js` (fixing the orphaned `Try Live` overlay leak!); remove `#FFFBF0` RGB leak in `shim-runtime.js:100`; render asymmetric `edgeMultipliers` & `"bottom_pill"` / `touchPassthrough: false` focus masks in `shim-runtime.js`; add missing icons in `icons.js`. |
| **`@pwa-ux-de`** | Transform Ask AI (`customize-modal.js`) & Inline Forge (`perm-e-ambient-forge.js`) from one-shot overwrite boxes into a true **Multi-Turn Sculpt Loop**: `Refine v2` mode + `+ New`, `[ ⟲ v1 | v2 | v3 ]` `<16ms` rollback & Hold-to-Compare, 1-line parameter diff chip, auto-generated 2–3 `liveControls` scrubbers right on the preview card with auto-translucent **Live-Glass Peek**, and Tier 0–3 Capability Nutrition Label + Tier 2/3 Dry-Run/Consent gate. |
