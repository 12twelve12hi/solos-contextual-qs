# Carbon Advisor #2 — Android Systems, Security & Hardware Reliability Audit

**Auditor:** `adv-carbon-android` (AOSP / Android Systems, Security & Hardware Reliability Skeptic)  
**Target Codebase:** `/Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs`  
**Hardware Invariant:** Daylight Computer DC1 (`vext_jagar`, Android 13 / API 33 → AOSP 16+, LivePaper 60–120 Hz Reflective/Transflective 8-bit Grayscale LCD, `1184 × 1584` active logical `OVR` viewport with `+8 px` bezel inset, `200 dpi` consumer / `270 dpi` dev fleet, dual paper-white + pure-amber frontlight `256..511`, zero EPD/e-ink workarounds).

---

## 0. Executive Verdict

Wave 1 delivered a fast, zero-dependency APK pipeline (`android/build.sh`), clean model/JSON parity, pure-vector monochrome rendering (`SolIconView`, `LightRingView` `EVEN_ODD` path), and strict exclusion of Accessibility key-filtering and touch-exploration flags. **Respecting DC1's 60–120 Hz LivePaper pipeline (zero EPD refresh flashes or pauses) was executed properly.**

However, **Wave 1 will fail on real DC1 hardware and break an AOSP build on Day 1** if shipped as-is. Ruthless line-by-line inspection uncovered **7 P0 bugs** and **6 P1 architectural hazards** across process-death display recovery, headless IPC execution, wide-open `ContentProvider` privilege escalation, 120 Hz UI-thread `fsync()` jank, top-toolbar touch hijacking, landscape clipping, and guaranteed AOSP `sepolicy` / `QSAnimator` build-and-boot crashes.

### Master Findings Matrix

| ID | Sev | Owner(s) | Subsystem / File | Failure Summary |
|---|---|---|---|---|
| **P0-1** | **P0** | `@plumbing-core` `@plumbing-engines` | `ContextualSlotProvider.java:169-175` | **Headless AOSP IPC Fake-Out:** When SystemUI calls `TOGGLE_SHIM` without `ContextualShadeService` pre-started, `executionDelegate == null`; provider lies `is_active: true` while rendering **zero overlays and zero frontlight boost**. |
| **P0-2** | **P0** | `@plumbing-engines` | `LightRingEngine.java:39,82,224` `DisplayFrontlightController.java:207` | **Crash / `force-stop` / LMK Stranded Brightness & Missing Restore `pokeBacklight`:** `savedSnapshot` lives only in volatile RAM (`DAYLIGHT_AI_WIDGET_RUNTIME.md:123` claims `active_restore_journal.json` exists—it does not!). `am force-stop` or crash strands the user at raw `255` brightness + `256` paper-white permanently; `restoreSnapshot()` also omits `pokeBacklight()` when `brightnessRaw` is unchanged, leaving hardware LEDs stuck at `256`. |
| **P0-3** | **P0** | `@plumbing-core` | `AndroidManifest.xml:63-66` `ContextualSlotProvider.java:88,332` | **Unprotected Exported `ContentProvider` (`exported="true"`, Zero Auth):** Any 3rd-party app can exfiltrate all notes/prompts (`EXPORT_BUNDLE`), spoof foreground app (`SET_SIMULATED_APP`), or inject/trigger arbitrary `Intent`s, clipboard reads, and phishing overlays (`SWAP_SLOT` + `TOGGLE_SHIM`). |
| **P0-4** | **P0** | `@plumbing-engines` | `ContextualShadeService.java:257-345` | **Top-Toolbar Dead Zone (`y = 14px..54px`):** `catchStripView` sits below the status bar over every app's top toolbar and returns `true` on `ACTION_DOWN`, **swallowing single taps** on Zoom/Kindle/Chrome top buttons and fighting native SystemUI in AOSP mode. |
| **P0-5** | **P0** | `@plumbing-engines` | `ShadePanelView.java:118-153` `StylusChecklistOverlay.java:216-228` `FocusMaskEngine.java:115` | **Portrait ↔ Landscape Rotation (`1184×1584` ↔ `1584×1184`) Clipping & Stale Bounds:** `sheetWidth`, `maxCardH (860dp = 1451px > 1184px!)`, and blinder height are baked once at construction with zero `onConfigurationChanged` handling. In landscape @ 270 dpi (`701.6dp` tall), `StylusChecklistOverlay` clips both Close `[×]` and `[Convert & Send]`, and `ShadePanelView` clips its footer/tuning strip. |
| **P0-6** | **P0** | `@ai-widget-architect` | `docs/AOSP_BUILD_SERVER_PROMPT.md:179-229, 50-108` | **AOSP Build-Break & SystemUI Bootloop Landmines:** `sepolicy` references non-existent domain `systemui` (AOSP uses `platform_app`) and non-existent `settings_service` + puts `coredomain` in `vendor/`; `privapp-permissions` omits SystemUI's own permission grant for `ACCESS_CONTEXTUAL_SLOTS` and mixes debug-signed `presigned: true` with `seinfo=platform`; SystemUI spec omits `QSAnimator` / `QuickQSPanel` compatibility and Keyguard lock checks. |
| **P0-7** | **P0** | `@plumbing-engines` | `StylusChecklistOverlay.java:567` `OcrPipeline.java:134,190` | **`NetworkOnMainThreadException` Kills Gemini OCR 100% of the Time + Bitmap Leak:** `runAnalysisAndPreview()` calls `GeminiVisionOcrProvider.recognize()` (`HttpURLConnection`) synchronously on the UI thread; Android throws `NetworkOnMainThreadException`, `OcrPipeline` silently swallows it, and `fullBmp` (`~4.5 MB`/tap) is never recycled. |
| **P1-1** | **P1** | `@plumbing-core` `@plumbing-engines` | `ShadePanelView.java:601,635` `ShimRegistryStore.java:297,854` | **120 Hz Slider `fsync()` + Full View-Tree Rebuild Jank:** Every `SeekBar.onProgressChanged` tick during Light Ring tuning runs synchronous flash `fos.getFD().sync()` on the UI thread AND fires `onSlotsUpdated` → `refreshAll()` (`removeAllViews()` across all 24 tiles on every drag frame!). |
| **P1-2** | **P1** | `@plumbing-engines` | `LightRingEngine.java:105-124,224` | **Dark-Room Ocular Flash Shock & Slider Baseline Clobber:** Instant `0 ms` jump from candlelit `raw=18 / amber=440` to `raw=255 / amber=256` blasts night-adapted eyes; redundant global `SCREEN_BRIGHTNESS=255` write duplicates `lp.screenBrightness`; manual QS slider edits while Light Ring is active get clobbered on toggle-off. |
| **P1-3** | **P1** | `@plumbing-core` | `ForegroundAppObserverService.java:105-172` `ForegroundAppPoller.java:118-131` | **Transient Dialog & Virtual-Display Clobber Kills Light Ring Mid-Call:** Missing `event.getDisplayId() == Display.DEFAULT_DISPLAY` check; `shouldIgnorePackage` misses `com.google.android.permissioncontroller` & `com.android.intentresolver`, so a permission/share dialog mid-Zoom call tears down Light Ring; `registerReceiver` lacks `RECEIVER_NOT_EXPORTED` for API 34+ (AOSP 14–16). |
| **P1-4** | **P1** | `@plumbing-core` `@plumbing-engines` | `ShimEventBus.java:140,160,200` `ShimEngineCoordinator.java:166,484` | **Self-Scoped Broadcasts Blind SystemUI + `3000ms` vs `400ms` IPC Timeout Race:** `intent.setPackage(ctx.getPackageName())` prevents `com.android.systemui` from ever receiving `ShimEventBus` broadcasts; `runOnMainSync` blocks Binder threads up to `3000ms` against SystemUI's `400ms` timeout. |
| **P1-5** | **P1** | `@plumbing-engines` | `ShadePanelView.java:190,1039` `FloatingDrawerEngine.java:174,261` | **`<16 ms` Physical Keyboard Latency Violation (`ACTION_UP` vs `ACTION_DOWN`):** `<Esc>`, `<Back>`, and `<1..3>` fire on `ACTION_UP` (adding `60–140 ms` key-dwell lag) instead of `ACTION_DOWN` (`repeatCount == 0`); `<Enter>` in AI prompt / drawer inserts newline instead of submitting. |
| **P1-6** | **P1** | `@plumbing-core` `@plumbing-engines` | `FloatingDrawerEngine.java:37,62` `ShimRegistryStore.java:63,327` `AndroidManifest.xml:18` | **Split-Brain Drawer Notes & Cleartext API Keys in Cloud Backup:** `FloatingDrawerEngine` writes to `SharedPreferences` while `ShimRegistryStore` exports an unused `drawerNotes` map (`EXPORT_BUNDLE` loses all notes!); Todoist & Gemini keys sit unencrypted with `allowBackup="true"` and Gemini key leaks in URL query string. |
| **P2-1** | **P2** | `@ai-widget-architect` | `docs/AOSP_BUILD_SERVER_PROMPT.md` | **Missing AOSP Phase-2 `WindowManager` Dynamic Inset (`InsetsFrameProvider`) Roadmap & Page-2 JSON Path Documentation:** Document `profile_json.customAiShims` for Page 2 and add clean seam guidance for deliberate Docked Margins vs. zero-reflow Light Ring. |
| **P2-2** | **P2** | `@plumbing-engines` `@plumbing-core` | `android/grant-access.sh` `android/test/SmokeTest.java` | **Multi-DC1 ADB Etiquette (`JMBR00380` / `JMBR00405`), Duplicate A11y Component String, & Missing Systems Regression Tests:** Disambiguate multi-tablet ADB serials, deduplicate short/long `ComponentName` in `enabled_accessibility_services`, and add crash-journal, rotation, and IPC security tests to `SmokeTest.java`. |

---

## 1. Deep Interrogation by Mandate Axis

### Axis 1: Light Ring Crash / Process-Death Safety & Ocular Comfort

1. **The Process-Death Blinding Trap (`LightRingEngine.java:39, 82-84, 224-241`):**
   - When Light Ring activates with `WRITE_SETTINGS` granted, `LightRingEngine.applySystemFrontlightBoost()` mutates **global persistent OS settings** via `DisplayFrontlightController`:
     - `Settings.System.SCREEN_BRIGHTNESS_MODE` → `MANUAL`
     - `Settings.System.SCREEN_BRIGHTNESS` → `255` (167% of DC1's normal `PERCEPTUAL_CAP = 153`)
     - `Settings.System "screen_brightness_amber_rate"` → `256` (max paper-white)
   - Yet `savedSnapshot` (`LightRingEngine.java:39`) and `macroDisplaySnapshot` (`ShimEngineCoordinator.java:43`) exist **solely in volatile Java heap memory**.
   - Note the direct contradiction with `docs/DAYLIGHT_AI_WIDGET_RUNTIME.md:122-129`, which claims `ShimEngineCoordinator` writes `filesDir/active_restore_journal.json` and replays it on crash / restart / `BOOT_COMPLETED`. **No such file or code exists.**
   - Look at `docs/AOSP_BUILD_SERVER_PROMPT.md:247`: the verification checklist explicitly instructs testing `am force-stop com.daylight.solos.contextual` while Light Ring is ON and asserting baseline brightness/amber restoration. **`am force-stop` (and LMK `SIGKILL`) kills the Linux process without running `Service.onDestroy()`!** The user is left stranded at `SCREEN_BRIGHTNESS = 255` and `amber = 256` permanently, and when the process later restarts, `new DisplayFrontlightController(this)` (`ContextualShadeService.java:88`) calls `syncFromSystem()`, **adopting the leaked `255 / 256` state as the user's new baseline!**

2. **Hardware LED Latch Bug in `restoreSnapshot()` (`DisplayFrontlightController.java:207-226`):**
   - As documented in `SOLOS_GROUND_TRUTH.md:206`, DC1's MTK `LightsService` only latches `screen_brightness_amber_rate` into the physical LED driver when `Settings.System.SCREEN_BRIGHTNESS` **changes value**.
   - In `DisplayFrontlightController.restoreSnapshot()` (`lines 214-223`), the code writes `KEY_AMBER_RATE` and then writes `snap.brightnessRaw`—**without calling `pokeBacklight(cr)`**.
   - Whenever `snap.brightnessRaw` equals the current `SCREEN_BRIGHTNESS` (e.g., if `LightRingEngine` switches to `lp.screenBrightness`-only boost, or if the user's `targetBrightness` matched their prior `SCREEN_BRIGHTNESS`, or if an automation macro only changed `warmth` via `set_display: { warmth: 0.8 }` without changing `brightness`!), `SettingsProvider` treats the identical `SCREEN_BRIGHTNESS` write as a no-op. `Settings.System.getInt` returns the restored amber number, **while the physical DC1 frontlight LEDs stay stuck at `256` paper-white!**

3. **Unnecessary Global `SCREEN_BRIGHTNESS` Mutation & Dark-Room Flashbang (`LightRingEngine.java:206-233`):**
   - `LightRingEngine` sets `lp.screenBrightness = targetBrightness` (`0.25f..1.0f`) on its `WindowManager.LayoutParams` (`line 206`) **AND** overwrites `Settings.System.SCREEN_BRIGHTNESS = round(targetBrightness * 255)` (`line 227`).
   - In Android's `DisplayPowerController`, `lp.screenBrightness` on a visible window **already overrides hardware panel backlight luminance non-destructively** and automatically reverts in `WindowManagerService` the instant the process dies or removes the window—even on `SIGKILL`! The *only* hardware register that `WindowManager.LayoutParams` cannot override per-window on DC1 is `screen_brightness_amber_rate` (`256..511`), which merely needs a 1-rung `pokeBacklight()` nudge around the existing brightness.
   - Furthermore, jumping instantaneously (`0 ms`) from `raw = 18` (`candlelit`, `amber = 440`) to `100%` `#FFFFFF` ring + `1.0f` backlight causes harsh pupil shock in a dark room. A `300 ms` `Choreographer`-synced `ValueAnimator` (`CubicBezier(0.22, 0.61, 0.36, 1)`) ramping `LightRingView` alpha and `lp.screenBrightness` feels like turning up a warm physical studio dimmer—silky 60–120 Hz LivePaper motion with zero EPD delay.

---

### Axis 2: DC1 Hardware Geometry, Rotation (`1184×1584` ↔ `1584×1184`), Bezel Inset & 200/270 DPI

1. **What Works Properly:**
   - `LightRingGeometry.compute()` scales cleanly via `DisplayMetrics.density` across both consumer `200 dpi` (`density = 1.25`, `36dp → 45.0px`) and dev `270 dpi` (`density = 1.6875`, `36dp → 60.75px`), clamps inner aperture to preserve `>= 40%` center width/height, and draws directly inside the `1184 × 1584` active logical `OVR` viewport (`ro.hw.display.area.*` already insets the `+8 px` bezel mask at the firmware `DisplayManager` layer, so `getWidth() × getHeight()` is `1184 × 1584` portrait / `1584 × 1184` landscape with zero `0.9867×` bitmap downscaling smear).

2. **Where Rotation & Density Changes Break:**
   - **Non-Window `ApplicationContext` Usage (`LightRingEngine.java:49`, `FocusMaskEngine.java:52`, `FloatingDrawerEngine.java:60`, `OverlayBarEngine.java:78`, `StylusChecklistOverlay.java:152`):** All overlay engines pass `context.getApplicationContext()` into `getSystemService(Context.WINDOW_SERVICE)` and `getResources().getDisplayMetrics()`. On Android 11–13+ (API 30–33), `ApplicationContext` is not a UI `WindowContext` (triggers `StrictMode` `IncorrectContextUseViolation` and can lag runtime `wm density 200 ↔ 270` or orientation configuration changes). Use `context.createDisplayContext(display).createWindowContext(TYPE_APPLICATION_OVERLAY, null)` on API 30+.
   - **Landscape Cutout Policy (`LightRingEngine.java:200-202`):** Uses `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` instead of `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` (API 30+), risking long-edge inset gaps in landscape (`1584 × 1184`).
   - **Landscape Vertical Overflow & Stale Widths:**
     - On a `270 dpi` DC1 (`density = 1.6875`), landscape height `1184 px` equals **`701.6 dp`**.
     - `StylusChecklistOverlay.java:218` computes `maxCardH = Math.min(dm.heightPixels - dp(40), dp(860))` **once** at open time. Opening Ink Checklist in portrait (`maxCardH = 860dp = 1451px`) and rotating to landscape (`1184px` tall) leaves a `1451px` modal centered inside `1184px`, **clipping `133px` off the top (hiding the Close `×` button) and `134px` off the bottom (hiding `Convert & Send to Todoist`)!**
     - `ShadePanelView.java:118-125` uses a non-scrollable vertical `LinearLayout` whose height with `lightRingStrip == VISIBLE` reaches `~660–730dp`, clipping the Footer (`Customize / + AI`, `Pin Shims`, `Done`) in landscape (`701.6dp` @ 270 dpi, or whenever font scale is `1.15×`), and never updates `sheetContainer.LayoutParams.width` on `onConfigurationChanged`.
     - `FocusMaskEngine.java:115` hardcodes `dm.heightPixels / 2` at activation time (`792px` in portrait → covers `67%` of screen height after rotating to landscape).
   - **Bitmap Memory Leaks (`StylusChecklistOverlay.java:566`, `SpatialDiagramMatcher.java:261`):**
     - `notebookView.renderCleanSnapshot()` allocates a full-canvas `ARGB_8888` `Bitmap` (`~4.5 MB`) on every preview/sample click and never calls `fullBmp.recycle()`. `lastAttachments` (`previewBitmap`) are also never recycled on `hidePreview()` or `dismissInternal()`.

---

### Axis 3: IPC Contract & Security (`ContextualSlotProvider`)

1. **Zero Authentication on `ContextualSlotProvider` (`AndroidManifest.xml:63-66`, `ContextualSlotProvider.java:88-128`):**
   - `ContextualSlotProvider` is declared `android:exported="true"` with **no permission attribute** and **no caller UID/signature check**.
   - Any unprivileged 3rd-party app on the device can invoke all 11 `call()` methods and all 4 `query()` URIs:
     - **Data Exfiltration:** `EXPORT_BUNDLE` and `LIST_CATALOG` dump user-authored AI prompts and stored shim configs across all packages.
     - **Confused-Deputy Intent & Clipboard Hijack:** `SWAP_SLOT` (accepts arbitrary `slot_json`!) or `IMPORT_BUNDLE` followed by `TOGGLE_SHIM` executes `QuickActionEngine` inside `com.daylight.solos.contextual`'s UID—firing arbitrary `Intent`s (which in AOSP `/system_ext/priv-app` carries `START_ACTIVITIES_FROM_BACKGROUND`!), capturing the user's clipboard (`actionKind: "clipboard_capture"`), mutating system DND/brightness/night-mode (`automation` `set_system_setting` / `set_display`), or drawing full-screen overlays over other apps without holding `SYSTEM_ALERT_WINDOW`!
     - **UI State Spoofing:** `SET_SIMULATED_APP` lets any background app hijack SystemUI's active app context.

2. **Headless IPC Execution Gap (`ContextualSlotProvider.java:169-175`):**
   - In AOSP SystemUI mode (and after `am force-stop`), Android initializes `ContextualSlotProvider.onCreate()` without starting `ContextualShadeService`. Because `ShimEngineCoordinator` is owned exclusively by `ContextualShadeService` (`ContextualShadeService.java:90`), `ShimEventBus.getInstance().getExecutionDelegate()` is `null`.
   - Instead of lazily initializing a headless `ShimRuntimeHost` or returning an error, `handleToggleShim` executes `resultingActive = slot.toggleable && requestedActive;` (`line 173`), persisting a phantom `true` state in `ShimEventBus` while **zero `WindowManager` overlays or frontlight writes happen**!

---

### Axis 4: Zero-PII Accessibility & `<16 ms` Latency

1. **Zero-PII & Input Pipeline Audit (`ForegroundAppObserverService.java`, `accessibility_foreground_observer.xml`):**
   - **Verified Clean on Key/Touch Filtering:** `canRetrieveWindowContent="false"`, `eventTypes="typeWindowStateChanged"`, and explicit bitmask clearing of `FLAG_REQUEST_TOUCH_EXPLORATION_MODE`, `FLAG_REQUEST_FILTER_KEY_EVENTS`, and `FLAG_RETRIEVE_INTERACTIVE_WINDOWS` (`lines 96-98`) guarantee that Android's `InputDispatcher` never routes physical keyboard or Wacom EMR stylus streams through `AccessibilityInputFilter`.
   - **Bugs Requiring Wave-2 Fix:**
     1. **Missing `Display.DEFAULT_DISPLAY` check (`line 106`):** `if (event.getDisplayId() != Display.DEFAULT_DISPLAY) return;` is omitted, allowing virtual/cast displays to trigger false app transitions.
     2. **Transient System Packages Tear Down Active Shims (`ForegroundAppPoller.java:118-131`):** `shouldIgnorePackage()` does not filter `com.google.android.permissioncontroller`, `com.android.permissioncontroller`, `com.android.intentresolver`, `com.android.packageinstaller`, or `com.android.mtp`. If Zoom pops a runtime mic/camera permission dialog or share sheet, `ShimEngineCoordinator.onActiveAppChanged()` treats it as leaving Zoom and **kills the user's Light Ring mid-call**.
     3. **Android 14+ (AOSP 14–16) Receiver Crash (`ForegroundAppObserverService.java:171`):** `registerReceiver(screenReceiver, filter)` omits `Context.RECEIVER_NOT_EXPORTED`, which throws `SecurityException` when targeting SDK 34+ in AOSP 14–16.

2. **Top-Edge Touch Hijacking & `<16 ms` Keyboard `ACTION_UP` Lag:**
   - **`catchStripView` (`ContextualShadeService.java:257-345`):** Placed at `lp.y = statusBarHeight` (`14px`) with `height = 24dp` (`40px`), covering `y = 14..54px`. `TopPullTouchListener` returns `true` on `ACTION_DOWN`, permanently consuming every tap in the top `40px` of the active app's toolbar even when `!dragging`!
   - **Physical Keyboard `ACTION_UP` Delay (`ShadePanelView.java:190`, `FloatingDrawerEngine.java:174`):** `<Esc>`, `<Back>`, and `<1..3>` trigger on `KeyEvent.ACTION_UP` rather than `KeyEvent.ACTION_DOWN` (`repeatCount == 0`), adding `60–140 ms` human key-release latency (violating the `<16 ms` sub-frame requirement).

---

### Axis 5: AOSP Build Server Prompt Audit (`docs/AOSP_BUILD_SERVER_PROMPT.md`)

If an Antigravity agent pastes `docs/AOSP_BUILD_SERVER_PROMPT.md` into the Sol:OS AOSP build server tomorrow, **it will fail to compile `sepolicy`, fail `privapp-permissions` enforcement on boot, and crash `com.android.systemui` during shade expansion**:

1. **Fatal `sepolicy` Compile Errors (`§4.3, lines 203-228`):**
   - `binder_call(systemui, solos_contextual_app)` and `systemui.te`: **AOSP has no SELinux type named `systemui`!** In AOSP 13–16 (`system/sepolicy/private/seapp_contexts`), `com.android.systemui` runs in **`platform_app`** (or `systemui_app` only if vendor-overridden). Referencing `systemui` aborts `checkpolicy` immediately.
   - `allow solos_contextual_app settings_service:service_manager find;`: **There is no `settings_service` in AOSP `service_contexts`!** `Settings` is a `ContentProvider` hosted inside `system_server` (accessed via `activity_service` + `binder_call(solos_contextual_app, system_server)`).
   - `type solos_contextual_app, domain, coredomain;` under `vendor/daylight/sepolicy/`: **Violates Treble `neverallow`** in `system/sepolicy/public/domain.te` (`vendor` policy cannot assign `coredomain`). Must be placed strictly in `system_ext` private sepolicy (`BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` / `PRODUCT_PRIVATE_SEPOLICY_DIRS`).

2. **Fatal `privapp-permissions` & Signing Mismatch (`§4.2, lines 179-198`):**
   - Line 196 offers `presigned: true` on `solos-contextual-qs.apk`. Because `android/build.sh` signs the APK with `~/.android/debug.keystore`, using `presigned: true` means the APK does **not** carry the AOSP `platform` certificate:
     - `seapp_contexts` (`seinfo=platform`) fails to match!
     - `INTERNAL_SYSTEM_WINDOW` (`protectionLevel="signature"`, **not** `signature|privileged`!) is silently denied!
     - `com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS` (`signature|privileged`) is **denied to `com.android.systemui`** unless: (a) `SolosContextualQS` uses `certificate: "platform"` (`presigned: false` / omitted), (b) `frameworks/base/packages/SystemUI/AndroidManifest.xml` declares `<uses-permission android:name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />`, and (c) `/system_ext/etc/permissions/privapp-permissions-platform.xml` (or SystemUI's whitelist) grants `ACCESS_CONTEXTUAL_SLOTS` to `com.android.systemui`!
   - Meanwhile, `android/AndroidManifest.xml` currently omits `<uses-permission>` for `WRITE_SECURE_SETTINGS`, `MEDIA_CONTENT_CONTROL`, `START_ACTIVITIES_FROM_BACKGROUND`, and `RECEIVE_BOOT_COMPLETED`, so whitelisting them in `privapp-permissions-solos-contextual.xml` has zero effect until declared in the manifest!

3. **Fatal SystemUI `QSAnimator` / `QuickQSPanel` / Keyguard Omissions (`§2.1–2.2, lines 50-108`):**
   - In AOSP `frameworks/base/packages/SystemUI/src/com/android/systemui/qs/`, `QSAnimator.java` interpolates tiles between collapsed `QuickQSPanel` (`QQS`) and expanded `QSPanel` by querying `QSPanelController.getTileLayout()`. Replacing `QSPanel`'s tile container without keeping `QuickQSPanel` intact and guarding `QSAnimator` against non-`QSTile` left-pager views causes an immediate `NullPointerException` / `ClassCastException` in `com.android.systemui` on first swipe down.
   - `ViewPager2` is typically not linked in `SystemUI-core` `Android.bp`; mandating `RecyclerView` + `PagerSnapHelper` (already linked in `SystemUI-core`) avoids `Android.bp` dependency churn.
   - Missing `FalsingManager` integration and **Keyguard lockscreen gating** (`KeyguardStateController.isUnlocked()`): pulling down QS on a locked DC1 must never allow opening private coaching notes drawers, Todoist ink capture, or AI prompt mutation without `ActivityStarter.postQSRunnableDismissingKeyguard()`.
   - Missing Page-2 data path in `§3.2`: `GET_ACTIVE_SLOTS` returns Page-1 tiles in `slots_json`, whereas Page-2 Custom AI Shims live inside `profile_json.customAiShims` (and tuning controls metadata lives in `shim.config.adjustableControls`).

---

## 2. Prioritized Wave-2 Action Directives

### P0 — Must-Fix in Wave 2 (Blockers for Hardware Safety, Security & AOSP Boot)

#### `[P0-1]` Decouple Headless `ShimRuntimeHost` from `ContextualShadeService` so AOSP SystemUI IPC Actually Executes Shims
- **Owners:** `@plumbing-core`, `@plumbing-engines`
- **Files:** `ContextualSlotProvider.java:169-175`, `ContextualShadeService.java:83-102`, new `engine/ShimRuntimeHost.java`
- **Directive:**
  1. Extract a process-wide singleton `ShimRuntimeHost.getInstance(Context)` owning `DisplayFrontlightController`, `SystemSettingsController`, and `ShimEngineCoordinator`, and call `ShimRuntimeHost.getInstance(ctx).ensureAttached()` inside `ContextualSlotProvider.onCreate()`.
  2. When `ShimEngineCoordinator` has `>= 1` active overlay/shim and `ContextualShadeService` is not running in standalone mode, promote `ContextualShadeService` in **headless engine-keepalive mode** (`ACTION_KEEPALIVE_HEADLESS` — posts minimal foreground notification so LMK treats active Light Ring with `FOREGROUND_SERVICE` priority, **without** attaching `catchStripView`!) and `stopSelf()` cleanly once active shims drop to `0`.
- **Acceptance Criteria:** After `adb shell am force-stop com.daylight.solos.contextual`, running `adb shell content call --uri content://com.daylight.solos.contextual.provider --method TOGGLE_SHIM --extra package:s:us.zoom.videomeetings --extra slot_id:s:zoom_light_ring --extra active:b:true` immediately mounts `LightRingView` on glass (`dumpsys window windows | grep LightRing`) without opening `MainActivity` or attaching `catchStripView`.

#### `[P0-2]` Persistent Crash-Recovery Display Lease Journal + Mandatory `pokeBacklight` on Restore
- **Owner:** `@plumbing-engines`
- **Files:** `DisplayFrontlightController.java:121-226`, `LightRingEngine.java:81-85, 224-241`, `ShimEngineCoordinator.java:296-306, 371-381`, `AndroidManifest.xml`
- **Directive:**
  1. Stop mutating global `Settings.System.SCREEN_BRIGHTNESS` inside `LightRingEngine` when `lp.screenBrightness` (`0.25f..1.0f`) is active on `LightRingView`—`WindowManagerService` already boosts hardware panel luminance via `lp.screenBrightness` and **kernel/system_server auto-restores it on `SIGKILL` / `force-stop`**!
  2. Before mutating `screen_brightness_amber_rate` (or `SCREEN_BRIGHTNESS` / `DND` in `automation` macros), **synchronously commit (`.commit()`, not `.apply()`)** the pre-activation baseline `{ leaseActive: true, brightnessMode, brightnessRaw, amberRate, hasAmber, dndFilter }` to `SharedPreferences("solos_hardware_lease_journal")`—*only if `leaseActive` is not already `true`* (preventing nested shims or restarts from overwriting the true clean baseline!).
  3. On `ShimRuntimeHost` init (which runs inside `ContextualSlotProvider.onCreate()` on every process birth!) AND in a new `BootAndPackageRestoreReceiver` (`ACTION_BOOT_COMPLETED`, `ACTION_MY_PACKAGE_REPLACED`), check `if (journal.isLeaseActive() && !coordinator.hasActiveDisplayLease())` → immediately replay `restoreSnapshot()` and clear `leaseActive = false`.
  4. Fix `DisplayFrontlightController.restoreSnapshot()`: **always call `pokeBacklight(cr)`** after restoring `KEY_AMBER_RATE` whenever `snap.brightnessRaw` equals the current `Settings.System.SCREEN_BRIGHTNESS` so MTK `LightsService` actually latches the restored amber warmth into the physical LEDs!
- **Acceptance Criteria:** Activate Light Ring (`amber=256`), run `adb shell am force-stop com.daylight.solos.contextual`, then trigger any provider query or reboot → `screen_brightness` and `screen_brightness_amber_rate` (and physical amber LEDs via `pokeBacklight`) restore 100% to baseline.

#### `[P0-3]` Lock Down `ContextualSlotProvider` with Signature Permission + Caller UID Verification + Input Sanitization
- **Owner:** `@plumbing-core`
- **Files:** `AndroidManifest.xml:5-16, 63-66`, `ContextualSlotProvider.java:88, 332`
- **Directive:**
  1. Declare in `AndroidManifest.xml`:
     ```xml
     <permission
         android:name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS"
         android:protectionLevel="signature|privileged" />
     <uses-permission android:name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />
     ```
     and add `android:permission="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS"` on `<provider android:name=".ipc.ContextualSlotProvider" ... />` (or enforce programmatically in `call()`/`query()` if `adb shell` convenience without custom permission grant is desired—see rule 2!).
  2. Add `enforceAuthorizedCaller()` at the top of `ContextualSlotProvider.call()` and `query()` using `Binder.getCallingUid()`:
     - Permit ONLY: `callingUid == Process.myUid()`, `callingUid == Process.SYSTEM_UID (1000)`, `callingUid == Process.SHELL_UID (2000)` (preserves `adb shell content call` smoke tests!), packages matching `PackageManager.checkSignatures(Process.myUid(), callingUid) == PackageManager.SIGNATURE_MATCH`, or `com.android.systemui` verified with `ApplicationInfo.FLAG_SYSTEM` + `checkCallingPermission(PERM) == PERMISSION_GRANTED`.
     - Throw `SecurityException` for all 3rd-party UIDs!
  3. Validate `SWAP_SLOT` / `IMPORT_BUNDLE` `QuickAction` intents: reject `intent://` with arbitrary `component` targeting internal non-exported components or `file://` URIs.
- **Acceptance Criteria:** `SmokeTest` verifies unauthorized UIDs throw `SecurityException`, while `myUid()`, `SHELL_UID (2000)`, and `SystemUI` succeed.

#### `[P0-4]` Fix `catchStripView` Top-Toolbar Touch Hijacking
- **Owner:** `@plumbing-engines`
- **Files:** `ContextualShadeService.java:257-345`
- **Directive:**
  1. Never attach `catchStripView` in headless/SystemUI mode (only on explicit `ACTION_START_STANDALONE_SHADE`).
  2. In standalone mode, shrink `catchStripView` to a subtle centered top-bezel pill handle (e.g., `220dp` wide × `14dp` tall at `Gravity.TOP | Gravity.CENTER_HORIZONTAL`, `y = 0`) OR pass `FLAG_WATCH_OUTSIDE_TOUCH` / narrow edge zone so top-left Back arrows and top-right app overflow menus (`⋮`, Zoom speaker toggle, Kindle bookmark) are **100% unobstructed**.
- **Acceptance Criteria:** Single-tapping app toolbar buttons along `y = 16..56px` on left and right edges delivers clicks straight to the underlying app on the first tap.

#### `[P0-5]` Fix Landscape (`1584 × 1184`) Clipping, Dynamic `onConfigurationChanged`, and `WindowContext` Sizing
- **Owner:** `@plumbing-engines`
- **Files:** `ShadePanelView.java:118-153, 461`, `StylusChecklistOverlay.java:194-248`, `FocusMaskEngine.java:108-120`, `FloatingDrawerEngine.java:90-108`, `LightRingEngine.java:48, 200`
- **Directive:**
  1. Wrap `ShadePanelView`'s middle/tuning region (or `sheetContainer` body below header) in a `ScrollView` capped to `dm.heightPixels - dp(32)` and override `onConfigurationChanged(Configuration)` on `ShadePanelView`, `StylusChecklistOverlay.rootScrim`, `FocusMaskEngine`, and `FloatingDrawerEngine` to recompute `width`, `maxCardH` (`Math.min(dm.heightPixels - dp(32), dp(860))`), and `heightPixels / 2` dynamically on `1184×1584` ↔ `1584×1184` rotation and `200 ↔ 270 dpi` changes!
  2. Upgrade `LightRingEngine.buildOverlayParams()` to `WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` (API 30+) and create a proper UI `WindowContext` (`context.createDisplayContext(dm.getDisplay(Display.DEFAULT_DISPLAY)).createWindowContext(TYPE_APPLICATION_OVERLAY, null)`).
- **Acceptance Criteria:** Rotate DC1 between `1184×1584` and `1584×1184` at both `270 dpi` and `200 dpi` while Light Ring, ShadePanelView (with Live Tuning Strip open), and Todoist Ink Checklist are open → zero clipped header/footer buttons, zero stale widths.

#### `[P0-6]` Fix AOSP Build-Break & SystemUI Crash Landmines in `docs/AOSP_BUILD_SERVER_PROMPT.md`
- **Owner:** `@ai-widget-architect`
- **File:** `docs/AOSP_BUILD_SERVER_PROMPT.md`
- **Directive — Make these 6 exact corrections in the copy-paste AOSP prompt:**
  1. **Fix `sepolicy` domains & paths (`§4.3`):**
     - Place policy strictly under `device/daylight/vext_jagar/sepolicy/system_ext/private/` (`BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS`), **never** `vendor/daylight/sepolicy/` (which breaks Treble `coredomain` `neverallow`).
     - Replace non-existent `systemui` domain with **`platform_app`** (`binder_call(platform_app, solos_contextual_app)` and `binder_call(solos_contextual_app, platform_app)` + `binder_call(solos_contextual_app, system_server)`).
     - Remove non-existent `allow solos_contextual_app settings_service:service_manager find;`.
  2. **Fix `Android.bp` signing & SystemUI `privapp-permissions` (`§4.2`):**
     - Mandate `certificate: "platform"` (explicitly **forbid** `presigned: true` on debug-signed `dist/solos-contextual-qs.apk`, which breaks `seinfo=platform`, `INTERNAL_SYSTEM_WINDOW`, and `signature` IPC!).
     - Explicitly instruct adding `<uses-permission android:name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />` to **`frameworks/base/packages/SystemUI/AndroidManifest.xml`** AND adding `ACCESS_CONTEXTUAL_SLOTS` to SystemUI's `privapp-permissions-platform.xml` (plus syncing `<uses-permission>` entries in `android/AndroidManifest.xml` for every permission listed in `privapp-permissions-solos-contextual.xml`).
  3. **Fix SystemUI `QSAnimator` / `QuickQSPanel` & `Android.bp` (`§2.1–2.2`):**
     - Specify keeping collapsed `QuickQSPanel` (`QQS`, 6 compact system tiles) intact and updating `QSAnimator.java` to animate **only** the Right-6 `SystemTileGrid` `QSTileView`s (skipping Left-6 `ContextualShortcutPager` so `QSAnimator` never NPEs!).
     - Mandate `RecyclerView` + `PagerSnapHelper` (already in `SystemUI-core`) instead of unlinked `ViewPager2`, plus Dagger `@SysUISingleton` (`ContextualBridgeClient`, `SolosForegroundAppBridge`) and `@QSScope` (`SolosSplitQSController`, `FalsingManager` integration).
  4. **Add Keyguard / Lockscreen Security Gate (`§2.2` & `§3.3`):**
     - When `!keyguardStateController.isUnlocked()`, gate Tier-2/3 shims (`floating_drawer`, `ink_checklist_modal`, `SWAP_SLOT`, `SYNTHESIZE_AI_SHIM`) behind `activityStarter.postQSRunnableDismissingKeyguard(...)` so private notes/tasks are never exposed on a locked DC1.
  5. **Document Page-2 JSON Payload Path (`§3.2`):**
     - Explicitly note that Page-1 tiles come from `RESULT_SLOTS_JSON` (`activeSlots[0..5]`), while Page-2 Custom AI Shims come from `RESULT_PROFILE_JSON` → `customAiShims[]`, and live tuning sliders inspect `slot.shim.config.adjustableControls`.
  6. **Verify Headless `force-stop` Recovery in `§5.2` Smoke Script:**
     - Add a post-`force-stop` `TOGGLE_SHIM` check in Step 8 confirming headless provider activation + crash-journal display restore work after process death!

#### `[P0-7]` Move Gemini Vision OCR Off the Main Thread & Recycle Canvas Bitmaps
- **Owner:** `@plumbing-engines` (coordinate with `@ink-checklist-dev` if active; `@plumbing-engines` owns APK build verification)
- **Files:** `StylusChecklistOverlay.java:554-584, 273-286, 760`, `OcrPipeline.java:134, 190`
- **Directive:**
  1. Run `OcrPipeline.extractTasks(...)` + `SpatialDiagramMatcher.matchAndCrop(...)` on a background `ExecutorService` thread (showing `"Analyzing ink..."` in `statusBadge`), posting UI updates back to `MAIN`—eliminating `NetworkOnMainThreadException` so `GeminiVisionOcrProvider` actually works on Android!
  2. Pass Gemini API key via `conn.setRequestProperty("x-goog-api-key", apiKey)` instead of the URL query string (`?key=`), and call `fullBmp.recycle()` in a `finally` block (plus recycle replaced `previewBitmap`s on `hidePreview()` / `dismissInternal()`).

---

### P1 — High-Impact Wave-2 Upgrades (Performance, Ocular Comfort & Ergonomic Reliability)

#### `[P1-1]` Eliminate 120 Hz Slider `fsync()` & Full 24-Tile Rebuild During Live Light Ring Scrubbing
- **Owners:** `@plumbing-core`, `@plumbing-engines`
- **Files:** `ShadePanelView.java:592-641`, `ShimRegistryStore.java:249-302, 840-869`, `ContextualShadeService.java:149-153`
- **Directive:**
  1. In `ShadePanelView`, while `fromUser == true` during `onProgressChanged` on `ringThicknessSeek` / `ringLuminanceSeek`, call **`coordinator.onUpdateShimParam(...)` ONLY** (zero disk writes, zero `refreshAll()`, `<0.2 ms` VSYNC path so `LightRingView.invalidate()` runs at locked 120 Hz!), and call `store.updateShimParam(...)` **once** inside `onStopTrackingTouch(SeekBar)`.
  2. In `ShimRegistryStore`, move `persistOverridesLocked()` (`fsync`) onto a single coalesced background `Executor` (`250 ms` debounce, with a `flushSync()` hook for tests/export) so high-frequency `ContentProvider.call("UPDATE_SHIM_PARAM")` from SystemUI never blocks Binder threads on flash I/O.

#### `[P1-2]` Add `300 ms` 60–120 Hz LivePaper Luminance Ramp & Slider Baseline Sync to `LightRingEngine`
- **Owner:** `@plumbing-engines`
- **Files:** `LightRingEngine.java:105-125, 161-177`, `ShadePanelView.java:308-311, 346-351`
- **Directive:**
  1. Animate Light Ring activation (`280 ms` `ValueAnimator`, `PathInterpolator(0.22f, 0.61f, 0.36f, 1f)`) ramping `LightRingView` opacity from `0f → targetOpacity` and `lp.screenBrightness` from current perceptual fraction → `targetBrightness` (and `180 ms` smooth fade-out before `removeViewImmediate` on `deactivate()`).
  2. If the user manually drags the main QS Brightness or Warmth slider while Light Ring is active, update the active lease journal baseline so toggling Light Ring OFF honors the user's newly dialed warmth/brightness rather than reverting to a stale pre-call snapshot.

#### `[P1-3]` Harden `ForegroundAppObserverService` Against Virtual Displays, Transient System Sheets & API 34+ Receiver Rules
- **Owner:** `@plumbing-core`
- **Files:** `ForegroundAppObserverService.java:105-173`, `ForegroundAppPoller.java:118-131`
- **Directive:**
  1. Guard `onAccessibilityEvent`: `if (event.getDisplayId() != Display.DEFAULT_DISPLAY) return;`.
  2. Expand `ForegroundAppPoller.shouldIgnorePackage()` to ignore transient system overlays/sheets so they never tear down active app shims: `com.google.android.permissioncontroller`, `com.android.permissioncontroller`, `com.android.intentresolver`, `com.android.packageinstaller`, `com.android.captiveportallogin`, `com.android.bluetooth`, and window classes `android.app.Dialog` / `android.app.AlertDialog` when package is `"com.android.settings"` audio/panel slice.
  3. Pass `Context.RECEIVER_NOT_EXPORTED` (`0x4` on API 33+) to `registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)` for AOSP 14–16 compatibility.

#### `[P1-4]` Fix `ShimEventBus` SystemUI Broadcast Targeting & Non-Blocking Main-Thread IPC Dispatch
- **Owners:** `@plumbing-core`, `@plumbing-engines`
- **Files:** `ShimEventBus.java:138-209`, `ShimEngineCoordinator.java:161-168, 466-496`
- **Directive:**
  1. In `ShimEventBus`, emit broadcasts both intra-package (`setPackage(ctx.getPackageName())`) and explicitly to `com.android.systemui` guarded by receiver permission `"com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS"`.
  2. Cap `runOnMainSync` wait in `ShimEngineCoordinator.onToggleShim` to `250 ms` (well inside SystemUI's `400 ms` budget) and pre-check `Settings.canDrawOverlays(context)` synchronously on the Binder thread before posting to main so fast-path state resolution never stalls IPC.

#### `[P1-5]` Sub-Frame `<16 ms` Physical Keyboard Handling (`ACTION_DOWN` + `<Enter>` Submit)
- **Owner:** `@plumbing-engines`
- **Files:** `ShadePanelView.java:189-220, 1039-1051`, `FloatingDrawerEngine.java:172-180, 261-294`
- **Directive:**
  1. Switch `KEYCODE_ESCAPE`, `KEYCODE_BACK`, `KEYCODE_DPAD_LEFT/RIGHT`, and `KEYCODE_1..3` in `ShadePanelView` and `FloatingDrawerEngine` to trigger on **`KeyEvent.ACTION_DOWN` when `event.getRepeatCount() == 0`** (consuming the matching `ACTION_UP`), cutting `60–140 ms` of key-release dwell latency.
  2. Wire `setSingleLine(true)` + `KEYCODE_ENTER` / `IME_ACTION_DONE` on `ShadePanelView`'s AI `promptInput` and `FloatingDrawerEngine`'s `inputField` so hitting physical `<Enter>` executes instant synthesis/capture in `<16 ms`.

#### `[P1-6]` Unify Split-Brain Drawer Notes Store & Harden Local Credential Storage
- **Owners:** `@plumbing-core`, `@plumbing-engines`
- **Files:** `FloatingDrawerEngine.java:37, 137-168`, `ShimRegistryStore.java:327-341`, `AndroidManifest.xml:18`
- **Directive:**
  1. Route `FloatingDrawerEngine.loadEntries()` / `saveEntries()` directly through `ShimRegistryStore.getDrawerNotes()` / `saveDrawerNotes()` so `EXPORT_BUNDLE`, `IMPORT_BUNDLE`, and `RESET_APP` actually preserve and manage user notes!
  2. Set `android:allowBackup="false"` in `AndroidManifest.xml` so raw Todoist/Gemini API tokens in `SharedPreferences` are never uploaded to cloud backups (and wrap stored API tokens with AndroidKeyStore AES-GCM key).

---

### P2 — Polish, Tooling Etiquette & AOSP Forward Roadmap

#### `[P2-1]` Add AOSP Phase-2 `WindowManager` Dynamic Inset (`InsetsFrameProvider`) Roadmap to `docs/AOSP_BUILD_SERVER_PROMPT.md`
- **Owner:** `@ai-widget-architect`
- **File:** `docs/AOSP_BUILD_SERVER_PROMPT.md` (new `§4.4`)
- **Directive:** Document the clean v2 architectural boundary for Sol:OS `WindowManagerService`:
  - **Optical / Passthrough Frames (`light_ring`):** Keep zero-reflow `FLAG_NOT_TOUCHABLE` overlay compositing (never shrink Zoom's window dynamically mid-call, which triggers `onConfigurationChanged` layout reloads in WebView/video apps!).
  - **Deliberate Docked Margins (`floating_drawer` / side scratchpad / Todoist ink rail):** Use AOSP `InsetsFrameProvider` (`WindowInsets.Type.mandatorySystemGestures()` / custom `ITaskOrganizer` bounds inset) so docking a `320dp` Wacom note margin cleanly reflows Kindle or Todoist beside it without occluding any app controls underneath.

#### `[P2-2]` Multi-DC1 ADB Serial Guard in `grant-access.sh` & Expanded Systems `SmokeTest`
- **Owners:** `@plumbing-engines`, `@plumbing-core`
- **Files:** `android/grant-access.sh`, `android/test/SmokeTest.java`
- **Directive:**
  1. In `grant-access.sh`: detect when `adb devices` lists multiple attached DC1 units (`JMBR00380` `rooted 3` + `JMBR00405` `rooted 4`) without `$1` and exit cleanly with usage prompt (respecting multi-thread DC1 concurrency rules); also check both `$PKG/$PKG.core.ForegroundAppObserverService` and `$PKG/.core.ForegroundAppObserverService` before appending to `enabled_accessibility_services`.
  2. Add unit assertions to `SmokeTest.java` covering:
     - Landscape `1584 × 1184` `LightRingGeometry.compute()` across `1.25f` (`200 dpi`) and `1.6875f` (`270 dpi`).
     - `ForegroundAppPoller.shouldIgnorePackage()` rejecting `com.google.android.permissioncontroller` and `com.android.intentresolver`.
     - Display lease journal crash-recovery snapshot serialization & restore logic.
     - Unified `ShimRegistryStore` drawer notes round-trip through `exportBundleJson()` / `importBundleJson()`.
