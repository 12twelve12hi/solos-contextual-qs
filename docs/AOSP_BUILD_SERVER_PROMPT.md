# Sol:OS AOSP Build Server Handoff Prompt (Wave 2 Hardened)

> **How to use this document:**  
> Copy everything below the line labeled **`COPY EVERYTHING BELOW THIS LINE`** and paste it directly into an Antigravity session connected to the **Sol:OS AOSP build servers**. It is 100% self-contained, audited against AOSP 13–16 `sepolicy`, `privapp-permissions`, `QSAnimator`/`QuickQSPanel`, `KeyguardStateController`, and mirrors the exact Wave-2 IPC contract and DC1 hardware constants built in `solos-contextual-qs`.

---
<!-- COPY EVERYTHING BELOW THIS LINE -->
---

# TASK: Wire Native Sol:OS Contextual Quick Settings (Split Left-6 Swipeable Pager + Anchored Right-6 System Grid) into AOSP SystemUI

You are working inside the **Sol:OS AOSP tree** on the Daylight Computer build server for the **Daylight Computer DC1** (`vext_jagar`, Android 13 / AOSP 13 → 16+).

We have already built, audited, and verified the companion middleware & headless shim execution engine (`com.daylight.solos.contextual`, APK `solos-contextual-qs.apk`) exposing a signature-protected `ContentProvider` IPC contract (`content://com.daylight.solos.contextual.provider`).

Your mission is to implement:
1. The **native AOSP SystemUI Quick Settings split UI** (with `QSAnimator` / `QuickQSPanel` safety & `KeyguardStateController` lockscreen gating),
2. The **SystemUI ↔ middleware IPC bridge** (headless `ShimRuntimeHost` activation, zero SystemUI crash risk),
3. The **native `TaskStackListener` `<16 ms` foreground app hook** (eliminating Accessibility/UsageStats polling),
4. **Platform signing (`Android.bp`), dual `privapp-permissions`, and Treble-clean `system_ext` `sepolicy` rules**, and
5. **On-glass DC1 verification** (both Hero Tests, crash-recovery display lease restore, and zero SELinux denials).

---

## 1. CRITICAL HARDWARE & DISPLAY INVARIANTS (DAYLIGHT DC1 LIVEPAPER)

You MUST obey these hardware constraints in every XML layout, View, animation, and SELinux rule:

1. **Display Technology:** Custom **Reflective / Transflective LCD ("LivePaper")** — **NEVER E-Ink / EPD.**
   - **ZERO waveforms, ZERO ghosting, ZERO particle refreshes.**
   - **FORBIDDEN:** Never broadcast `ACTION_REFRESH_SCREEN`, never trigger screen flash clears, and never add artificial delays on modal/shade dismissal.
   - **Fluid 60–120 Hz Pipeline:** Render directly via standard Android `SurfaceFlinger`, `Choreographer`, HWUI/Skia, and `RecyclerView` + `PagerSnapHelper` smooth fling physics (`cubic-bezier(0.22, 0.61, 0.36, 1)`, 140 ms press / 240 ms page settle / `~300 ms` rotary-dimmer optical ramp).
2. **Active Logical Viewport, Rotation & Fleet Density:**
   - Physical panel is `1200 × 1600`; **active logical viewport (`OVR`) is `1184 × 1584` portrait / `1584 × 1184` landscape** (`+8 px` bezel-ink inset excluded via `ro.hw.display.area.*`). Never hardcode `1200 × 1600` or render into a rescaled offscreen bitmap.
   - Fleet density varies (`270 dpi` on dev DC1 units vs `200 dpi` on consumer DC1 units). Size every tile, margin, border, and font in `dp`/`sp` via `DisplayMetrics` and handle portrait ↔ landscape `onConfigurationChanged` without clipping.
3. **Official Sol:OS 8-Bit Grayscale Token Scale (Strict Monochrome — Zero RGB Accent Bleed):**
   - `--os-0` `#FFFFFF` (base paper ground / active inverted text / Light Ring pure white)
   - `--os-50` `#F7F7F7` (inactive tile surface / cards)
   - `--os-100` `#DCD5C9` / `rgba(0,0,0,0.08)` (`1dp` hairline borders & split divider)
   - `--os-150` `#F5F5F5` (recessed slider track & pager well)
   - `--os-200` `#CCCCCC` (disabled controls / inactive page dots)
   - `--os-300` `#858585` (decorative glyphs only — never `<18sp` body text)
   - `--os-400` `#535353` (secondary labels / subtitles / inactive tile icons — `>=7.0:1` AAA on `#FFFFFF`)
   - `--os-800` `#343434` (pressed states)
   - `--os-900` `#1A1A1A` (primary ink / active tile fill in Day mode)
   - `--os-1000` `#000000` (max black ink / focus rings)
   - **Never** draw warm RGB tint hexes (like `#FFFBF0`) into the monochrome framebuffer; warmth belongs strictly on the hardware amber LED rail.
4. **DC1 Dual Frontlight & Amber Register (`LightsService` Side-Channel):**
   - Perceptual brightness dial: `raw = round(153^p)` (soft cap `153`, raw `1` = off, **skip dead rung `2` → `3`**).
   - Amber warmth register: `Settings.System "screen_brightness_amber_rate"` in range **`256` (paper white) to `511` (full amber)**. **NEVER write `< 256`** (MTK sentinel).
   - **Mandatory `pokeBacklight` on BOTH write AND restore:** `LightsService` only latches `screen_brightness_amber_rate` into the physical LED driver when `Settings.System.SCREEN_BRIGHTNESS` changes value. After writing `screen_brightness_amber_rate` (including during `restoreSnapshot()` when `brightnessRaw` did not change!), nudge `SCREEN_BRIGHTNESS` (`b → b-1 → b`, or `b → b+1 → b` if `b ≤ 3`).

---

## 2. SYSTEMUI QUICK SETTINGS ARCHITECTURE (`frameworks/base/packages/SystemUI`)

Inspect the current Sol:OS Quick Settings implementation under `frameworks/base/packages/SystemUI/src/com/android/systemui/qs/` (`QSPanel.java`, `QSPanelController.java`, `QuickQSPanel.java`, `QSAnimator.java`, `QSContainerImpl.java`, `QSTileViewImpl.kt`) and any existing Daylight overlays in `device/daylight/` or `system_ext`.

### 2.1 Split 6 + 6 Quick Settings Container Layout

Mount a **two-column split container** (`SolosSplitQuickSettingsView`) inside the expanded QS area directly below the Sol:OS Status Header (Clock, Date, Verbal Battery, Active App badge) and Dual Light Sliders (Brightness + Amber Warmth):

```
┌────────────────────────────────────────────────────────────────────────┐
│ HEADER: Clock · Date · Verbal Battery · [Active App Badge: Zoom]       │
├────────────────────────────────────────────────────────────────────────┤
│ Brightness Slider (raw = 153^p)  ·  Amber Warmth Slider (256..511)     │
├───────────────────────────────────┬────────────────────────────────────┤
│ LEFT HALF: ContextualShortcutPager│ RIGHT HALF: SystemTileGrid         │
│ (RecyclerView+PagerSnapHelper 2×3)│ (Anchored / Stationary · 2 × 3)    │
│                                   │                                    │
│ Header: [Pinned | Zoom | AI] ●○○  │ Header: System                     │
│ ┌─────────────┐ ┌─────────────┐   │ ┌─────────────┐ ┌─────────────┐    │
│ │   Slot 0    │ │   Slot 1    │   │ │   Wi-Fi     │ │  Bluetooth  │    │
│ ├─────────────┤ ├─────────────┤   │ ├─────────────┤ ├─────────────┤    │
│ │   Slot 2    │ │   Slot 3    │   │ │   Quiet     │ │    Dark     │    │
│ ├─────────────┤ ├─────────────┤   │ ├─────────────┤ ├─────────────┤    │
│ │   Slot 4    │ │   Slot 5    │   │ │  Rotation   │ │  Airplane   │    │
│ └─────────────┘ └─────────────┘   │ └─────────────┘ └─────────────┘    │
├───────────────────────────────────┴────────────────────────────────────┤
│ LIVE SHIM TUNING STRIP (visibility=GONE unless active shim has params) │
│ e.g. Light Ring: Width [───●───] 44dp · Top [1.6x] · Arch [ON] · White │
└────────────────────────────────────────────────────────────────────────┘
```

*(Note: Keep a clean feature flag `config_solos_qs_zero_swipe_default` so Sol:OS can optionally default Left-6 to Zero-Swipe Active-App mode — hiding Page 0 app launchers to prevent mid-call app-ejection — without changing any IPC plumbing.)*

### 2.2 Critical SystemUI Integration Rules (`QSAnimator`, `QuickQSPanel`, Dagger & Keyguard)

1. **Use `RecyclerView` + `PagerSnapHelper` (NOT unlinked `ViewPager2`):**
   - `SystemUI-core` `Android.bp` already links `androidx.recyclerview_recyclerview`. Implementing `ContextualShortcutPager` with a horizontal `RecyclerView` + `PagerSnapHelper` avoids `Android.bp` dependency churn and delivers locked 60–120 Hz fling physics.
   - Disambiguate horizontal swipe vs. vertical shade drag (`requestDisallowInterceptTouchEvent(true)` once `|dx| > touchSlop && |dx| > |dy|`) and wire `FalsingManager.isFalseTap(...)` / `isFalseTouch(...)` for touch safety.
2. **Guard `QSAnimator` & Keep `QuickQSPanel` (`QQS`) Intact (Prevents Day-1 SystemUI Crash!):**
   - Do **NOT** break or remove collapsed `QuickQSPanel` (`QQS` — 6 compact system tiles).
   - In `QSAnimator.java`, `QSPanelController.getTileLayout()` MUST continue returning **only** the Right-6 anchored `SystemTileGrid` `QSTileView`s so `QSAnimator` cleanly interpolates `QQS ↔ Right-6 SystemTileGrid` and **never** throws `NullPointerException` or `ClassCastException` on Left-6 `ContextualShortcutPager` views!
   - Fade `ContextualShortcutPager` in cleanly via `QSAnimator`'s expansion fraction (`alpha = clamp((expansion - 0.35f) / 0.65f)`) so the expand/collapse transition is silky at 60–120 Hz.
3. **Dagger Scopes & Lifecycle:**
   - Bind `ContextualBridgeClient` and `SolosForegroundAppBridge` as `@SysUISingleton` inside `QSModule` / `SystemUIModule`.
   - Bind `SolosSplitQSController` as `@QSScope` (`ViewController<SolosSplitQuickSettingsView>`), attaching `ContentObserver` in `onViewAttached()` and detaching cleanly in `onViewDetached()`.
4. **`KeyguardStateController` Lockscreen Security Gate (Mandatory!):**
   - Inject `KeyguardStateController` and `ActivityStarter` into `SolosSplitQSController`.
   - Whenever `!keyguardStateController.isUnlocked()`:
     - **Hide/redact** personal contextual details on Left Page 1 & Page 2 (no private coaching notes, Todoist task counts, or custom AI prompts visible on the lockscreen; show a calm `"Unlock for app tools"` placeholder or Page 0 only).
     - Gate any tap on interactive/write-capable shims (`floating_drawer`, `ink_checklist_modal`, `SWAP_SLOT`, `SYNTHESIZE_AI_SHIM`, Page 0 app launch) behind `activityStarter.postQSRunnableDismissingKeyguard(...)`.
5. **Left-6 Pager Pages, Live-Peek Scrubbing & Anchored Right-6:**
   - **Page 0 — Pinned Apps:** Bound to `RESULT_PINNED_APPS_JSON`. Give Page 0 distinct external-launcher visual grammar (`↗` badge, `SWITCH APP` eyebrow) and require a 2-tap confirmation when an active session shim (e.g., Zoom Light Ring) is running so users cannot accidentally eject themselves out of a live call.
   - **Page 1 — Active App Contextual Shortcuts:** Bound to `RESULT_SLOTS_JSON` (`activeSlots[0..5]`). Active toggleable tiles invert to `--os-900` fill / `--os-0` ink. Tapping an interactive modal shim (`ink_checklist_modal`, `floating_drawer`) calls `TOGGLE_SHIM` and collapses the shade so the modal is never hidden behind SystemUI!
   - **Page 2 — Custom AI Shims + `+ Ask AI`:** Bound to **`RESULT_PROFILE_JSON` → `customAiShims[]`** (up to 5 custom slots + permanent `+ Ask AI` tile invoking `METHOD_SYNTHESIZE_AI_SHIM` with `EXTRA_DRY_RUN = true` first for live preview/consent before pinning!).
   - **Live Shim Tuning Strip + Live-Peek Scrub:** Inspect `slot.shim.config.adjustableControls` (or `liveControls`) on active shims (e.g., Light Ring `thicknessDp`, `edgeMultipliers.top`, `archCutoutDp`, `innerFeatherDp`, `amberRateTarget`). While the user drags any Brightness, Warmth, or Light Ring slider (`ACTION_DOWN` → `ACTION_UP`), fade non-active shade chrome & scrim to `<= 0.08` alpha (**Live-Peek**) and throttle `METHOD_UPDATE_SHIM_PARAM` to VSYNC (`~16 ms`), persisting on `ACTION_UP` only (zero UI-thread flash `fsync()`!).
   - **Anchored Right-6 `SystemTileGrid`:** Stationary 2×3 native `QSTile` grid (`wifi`, `bt`, `dnd`, `dark`, `rotation`, `airplane`) separated by a `1dp` `--os-100` hairline divider. Support `<16 ms` physical keyboard `ACTION_DOWN` (`repeatCount == 0`) navigation (`<Esc>`, `<1..3>`, `<DPAD_LEFT/RIGHT>`).

---

## 3. EXACT IPC CONTRACT WITH EXISTING MIDDLEWARE (`com.daylight.solos.contextual`)

Do **NOT** duplicate shim registries, OCR pipelines, or overlay engines inside SystemUI. Bind directly to `com.daylight.solos.contextual.ipc.ContextualSlotContract`:

### 3.1 Authority & Reactive `ContentObserver` URIs

| Constant | Exact Value |
|---|---|
| Middleware Package | `com.daylight.solos.contextual` |
| Signature Permission | `com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS` (`signature\|privileged`) |
| `AUTHORITY` | `"com.daylight.solos.contextual.provider"` |
| `CONTENT_URI` | `content://com.daylight.solos.contextual.provider` |
| `URI_ACTIVE_APP` | `content://com.daylight.solos.contextual.provider/active_app` |
| `URI_SLOTS` | `content://com.daylight.solos.contextual.provider/slots` (and `/slots/<packageName>`) |
| `URI_ACTIVE_SHIMS` | `content://com.daylight.solos.contextual.provider/active_shims` |
| `URI_CATALOG` | `content://com.daylight.solos.contextual.provider/catalog` |
| `URI_MEMORY_VAULT` | `content://com.daylight.solos.contextual.provider/memory_vault` *(Wave 3 Universal App I/O Personal OS Memory Vault)* |

Register one `ContentObserver` (`notifyForDescendants = true`) on `CONTENT_URI` on SystemUI's `@Background Handler`. Also listen to broadcasts explicitly targeted to `com.android.systemui` (guarded by `ACCESS_CONTEXTUAL_SLOTS`):
- `com.daylight.solos.contextual.ACTION_ACTIVE_APP_CHANGED`
- `com.daylight.solos.contextual.ACTION_SLOTS_UPDATED`
- `com.daylight.solos.contextual.ACTION_SHIM_STATE_CHANGED`

### 3.2 `ContentResolver.call()` Method Contract (1:1 Match)

Call via `contentResolver.call(ContextualSlotContract.CONTENT_URI, method, arg, extras)`:

| Method Constant | Request `Bundle` Extras | Response `Bundle` Keys & Payload Notes |
|---|---|---|
| `"GET_ACTIVE_SLOTS"` | `"package"` *(optional override String from `TaskStackListener`)* | `"ok"` (bool), `"active_app_json"`, `"profile_json"` (**contains Page 2 `customAiShims[]` & `alternates[]`**), `"slots_json"` (**Page 1 `activeSlots[0..5]`**), `"pinned_apps_json"` (**Page 0**), `"system_settings_json"`, `"active_shims_json"` |
| `"TOGGLE_SHIM"` | `"package"` (String), `"slot_id"` (String), `"active"` *(optional bool)* | `"ok"`, `"is_active"` (bool), `"active_shims_json"`, `"error"` *(bootstraps headless `ShimRuntimeHost` in `ContextualSlotProvider.onCreate()` — mounts real overlays without standalone `catchStripView`!)* |
| `"UPDATE_SHIM_PARAM"` | `"package"`, `"slot_id"`, `"param_key"`, `"param_value"`, `"param_type"` (`"int"` / `"double"` / `"boolean"` / `"string"`) | `"ok"`, `"slot_json"`, `"error"` |
| `"SWAP_SLOT"` | `"package"`, `"slot_index"` (`0..5`), `"slot_json"` (or `"slot_id"`) | `"ok"`, `"slots_json"`, `"error"` |
| `"SYNTHESIZE_AI_SHIM"` | `"package"`, `"prompt"` (String), `"bind_slot_index"` *(int `-1` for Page 2 or `0..5`)*, **`"dry_run"`** *(optional bool — when `true`, synthesizes & runs `SolShimVerifier` WITHOUT mutating storage so SystemUI can show preview + Tier 0–3 capability badge first!)* | `"ok"`, `"slot_json"`, `"solshim_v1_json"`, `"verification_json"`, `"live_controls_json"`, `"diff_summary"`, `"slots_json"`, `"error"` |
| `"REFINE_AI_SHIM"` | `"package"`, **`"base_slot_json"`** (String JSON of current draft), `"prompt"` (delta refinement String), **`"locked_params"`** *(optional String[] / CSV of human-locked param keys)*, **`"dry_run"`** *(optional bool)*, `"bind_slot_index"` *(optional int)* | `"ok"`, `"slot_json"`, `"solshim_v1_json"`, `"verification_json"`, `"live_controls_json"`, **`"diff_summary"`**, `"slots_json"`, `"error"` |
| `"LIST_CATALOG"` | `"package"` *(optional)* | `"ok"`, `"catalog_json"`, `"profile_json"`, `"pinned_apps_json"`, `"system_settings_json"` |
| `"SET_SIMULATED_APP"` | `"package"` (String; empty clears override) | `"ok"`, `"active_app_json"`, `"slots_json"` |
| `"GET_ACTIVE_SHIMS"` | `"package"` *(optional)* | `"ok"`, `"active_shims_json"` |
| `"RESET_APP"` | `"package"` | `"ok"`, `"slots_json"` |
| `"EXPORT_BUNDLE"` | *(none)* | `"ok"`, `"bundle_json"` |
| `"IMPORT_BUNDLE"` | `"bundle_json"` | `"ok"`, `"error"` |
| `"RUN_CROSS_APP_PIPE"` | `"package"`, `"pipe_id"` (or `"pipe_spec_json"`), `"payload_json"`, **`"dry_run"`** *(optional bool for 2s Visual Staging)* | `"ok"`, `"pipe_result_json"`, `"taint_decision_json"`, `"error"` |
| `"EVAL_VIEW_TRANSFORM"` | `"package"`, `"lens_kind"` (`"decision_card"` \| `"context_briefing"` \| `"concept_map"` \| `"free_blocks"` \| `"redline_diff_lens"` \| `"redline_diff"` \| `"paper_mat"`), `"screen_snapshot_json"`, `"bounds_json"` *(optional Draw-on-Glass `boundsPct`/`boundsDp`)* | `"ok"`, `"view_transform_json"`, `"taint_decision_json"`, `"error"` |
| `"RUN_MICRO_APPLET"` | `"package"`, `"applet_id"` (or `"applet_spec_json"`), `"applet_action"`, `"payload_json"`, `"bounds_json"` *(optional)* | `"ok"`, `"applet_state_json"`, `"solshim_v2_json"`, `"error"` |
| `"QUERY_MEMORY_VAULT"` | `"memory_op"` (`"query"` \| `"add"` / `"upsert"` \| `"append_note"` \| `"list_history"` / `"history"` \| `"undo_last"` / `"undo_last_pipe"` \| `"purge"`), `"memory_query"`, `"package"`, `"memory_entry_json"` | `"ok"`, `"memory_json"`, `"error"` |

### 3.3 Headless Runtime & Crash-Resilience Invariants (Zero SystemUI Crash Risk)

1. **Never block SystemUI Main Thread & Explicit Async Operation States:** Run every `ContentResolver.call()` on `@Background Executor` with a strict `400 ms` timeout budget (middleware caps main-thread overlay dispatch to `250 ms`). **CRITICAL:** On a main-thread dispatch timeout, NEVER synthesize a misleading `{ ok: true, is_active: false }` response while the overlay is still mounting asynchronously; return explicit operation status (`pending` / `completed` / `failed` / `timed_out`) and publish authoritative tile state ONLY via `ContentObserver` / `ACTION_SHIM_STATE_CHANGED` once completion is verified (dropping stale operations if the foreground package changed). Measure real 120 Hz frame times (`<= 8.33 ms` per frame at 120 Hz; `<= 16.67 ms` at 60 Hz).
2. **Headless Middleware Activation (`ShimRuntimeHost`):** `ContextualSlotProvider.onCreate()` bootstraps `ShimRuntimeHost` + headless foreground keepalive (`ACTION_KEEPALIVE_HEADLESS`, **no `catchStripView`**) and replays any orphaned crash-recovery lease from `SharedPreferences("solos_hardware_lease_journal")` (persisted via synchronous `.commit()`, plus `BootRestoreReceiver` on `BOOT_COMPLETED`). Thus SystemUI NEVER needs to pre-launch `MainActivity` or `ContextualShadeService`!
3. **Graceful Degradation:** Probe `PackageManager.resolveContentProvider("com.daylight.solos.contextual.provider", 0)` (refreshed via `PackageMonitor`). Catch `SecurityException | IllegalArgumentException | IllegalStateException | DeadObjectException | JSONException`. If the middleware APK is absent, disabled, or restarting:
   - Right-6 `SystemTileGrid` continues working 100% natively via `QSHost`.
   - Left-6 collapses cleanly to Page 0 static fallback launchers (`Zoom`, `Todoist`, `Calendar`, `Email`, `Spotify`, `Kindle`) until the provider returns.

---

## 4. NATIVE AOSP PLUMBING ADDITIONS

### 4.1 Native `<16 ms` Foreground App Hook (`TaskStackListener` — Replaces A11y/UsageStats Polling)

Implement `@SysUISingleton SolosForegroundAppBridge implements TaskStackChangeListener` via `TaskStackChangeListeners.getInstance().registerTaskStackListener(this)`:
- Override `onTaskMovedToFront(ActivityManager.RunningTaskInfo taskInfo)` and `onTaskStackChanged()` restricted strictly to **`Display.DEFAULT_DISPLAY`**.
- **Ignore transients** so pulling down QS, typing, or dismissing a permission/share dialog NEVER clobbers the active foreground app (or kills Zoom's Light Ring mid-call!):
  - Ignore: `com.android.systemui`, `com.daylight.solos.contextual`, active IME packages (`InputMethodManager`), `com.google.android.permissioncontroller`, `com.android.permissioncontroller`, `com.android.intentresolver`, `com.android.packageinstaller`, `com.android.captiveportallogin`, and launcher transients.
- Cache `lastForegroundPackage` in SystemUI and pass it in `"package"` on `GET_ACTIVE_SLOTS` (plus async update to middleware on real foreground app switch) so Left Page 1 is warm in `<16 ms` with **zero AccessibilityService overhead**.

### 4.2 Platform Signing (`Android.bp`) & Dual `privapp-permissions`

Install `SolosContextualQS` into **`/system_ext/priv-app/SolosContextualQS/`** so it carries `FLAG_SYSTEM | FLAG_PRIVILEGED` (unlocking native writes to DC1's `Settings.System "screen_brightness_amber_rate"` register).

1. **CRITICAL SIGNING RULE (`Android.bp`):**
   - **NEVER use `presigned: true`** on a debug-signed APK (`dist/solos-contextual-qs.apk`)! A debug-signed `presigned: true` APK breaks `seinfo=platform`, silently denies `INTERNAL_SYSTEM_WINDOW` (`protectionLevel="signature"`), and breaks `signature|privileged` IPC with `com.android.systemui`!
   - Always sign with the AOSP **platform** certificate (`certificate: "platform"`):
     ```bp
     android_app_import {
         name: "SolosContextualQS",
         apk: "prebuilt/solos-contextual-qs.apk",
         certificate: "platform",
         privileged: true,
         system_ext_specific: true,
         required: ["privapp_whitelist_com.daylight.solos.contextual"],
     }
     ```
     *(Or build from source as `android_app` with `certificate: "platform"`, `privileged: true`, `system_ext_specific: true`.)*
2. **Grant `ACCESS_CONTEXTUAL_SLOTS` to `com.android.systemui` (Both Manifest & Whitelist!):**
   - In **`frameworks/base/packages/SystemUI/AndroidManifest.xml`**, add:
     ```xml
     <uses-permission android:name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />
     ```
   - In SystemUI's privapp whitelist (`/system_ext/etc/permissions/privapp-permissions-platform.xml` or `privapp-permissions-com.android.systemui.xml`), add:
     ```xml
     <privapp-permissions package="com.android.systemui">
         <permission name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />
     </privapp-permissions>
     ```
3. **Create `/system_ext/etc/permissions/privapp-permissions-solos-contextual.xml`** (CRITICAL: every permission listed in the privapp whitelist MUST have a matching `<uses-permission>` declared in `com.daylight.solos.contextual`'s `AndroidManifest.xml` — add `INTERNAL_SYSTEM_WINDOW` to `AndroidManifest.xml` when promoting from Tier-A sideload to Tier-B platform build — and verify `android:allowBackup="false"` is set!):
   ```xml
   <?xml version="1.0" encoding="utf-8"?>
   <permissions>
       <privapp-permissions package="com.daylight.solos.contextual">
           <permission name="android.permission.WRITE_SETTINGS" />
           <permission name="android.permission.WRITE_SECURE_SETTINGS" />
           <permission name="android.permission.SYSTEM_ALERT_WINDOW" />
           <permission name="android.permission.INTERNAL_SYSTEM_WINDOW" />
           <permission name="android.permission.PACKAGE_USAGE_STATS" />
           <permission name="android.permission.ACCESS_NOTIFICATION_POLICY" />
           <permission name="android.permission.MEDIA_CONTENT_CONTROL" />
           <permission name="android.permission.START_ACTIVITIES_FROM_BACKGROUND" />
           <permission name="android.permission.QUERY_ALL_PACKAGES" />
           <permission name="android.permission.RECEIVE_BOOT_COMPLETED" />
           <permission name="com.daylight.solos.permission.ACCESS_CONTEXTUAL_SLOTS" />
       </privapp-permissions>
   </permissions>
   ```
4. Add `SolosContextualQS` and `privapp_whitelist_com.daylight.solos.contextual` to `PRODUCT_PACKAGES` in the DC1 device makefile (`device/daylight/vext_jagar/device.mk`).

### 4.3 Treble-Clean SELinux Policy (`system_ext/sepolicy/private/`)

**CRITICAL TREBLE & DOMAIN RULES:**
- Place ALL policy files strictly under **`device/daylight/vext_jagar/sepolicy/system_ext/private/`** registered via `BOARD_SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS` (NEVER `vendor/` — placing `coredomain` in `vendor/` fails Treble `neverallow` at compile time!).
- In AOSP 13–16, `com.android.systemui` runs in **`platform_app`** (there is NO built-in domain named `systemui`!).
- Do NOT reference non-existent `settings_service` (`Settings` is a `ContentProvider` hosted inside `system_server`, accessed via `activity_service` + `binder_call(..., system_server)`).

1. **`seapp_contexts`** (`device/daylight/vext_jagar/sepolicy/system_ext/private/seapp_contexts`):
   ```
   user=_app isPrivApp=true seinfo=platform name=com.daylight.solos.contextual domain=solos_contextual_app type=privapp_data_file levelFrom=all
   ```
2. **`solos_contextual_app.te`**:
   ```te
   type solos_contextual_app, domain, coredomain;
   app_domain(solos_contextual_app)
   net_domain(solos_contextual_app) # Allowlisted HTTPS bridges only (api.todoist.com / optional OCR)

   # Allow SystemUI (platform_app) <-> solos_contextual_app ContentProvider & Binder IPC
   binder_call(platform_app, solos_contextual_app)
   binder_call(solos_contextual_app, platform_app)
   binder_call(solos_contextual_app, system_server)

   allow solos_contextual_app activity_service:service_manager find;
   allow solos_contextual_app activity_task_service:service_manager find;
   allow solos_contextual_app window_service:service_manager find;
   allow solos_contextual_app media_session_service:service_manager find;
   allow solos_contextual_app notification_service:service_manager find;
   ```
3. **`platform_app.te`** (additive in `system_ext/private/`):
   ```te
   # Allow SystemUI (platform_app) to invoke ContextualSlotProvider Binder IPC
   binder_call(platform_app, solos_contextual_app)
   ```

### 4.4 Phase-2 AOSP Sovereignty Roadmap (Clean Seams to Preserve Now)

Do NOT block v1 SystemUI integration on these, but preserve clean architectural seams for Sol:OS v2 ("Living Vellum"):
1. **`WindowManager` `InsetsFrameProvider` Docked Side Margins (Deliberate Reflow Only):**
   - **Keep optical frames (`light_ring`) zero-reflow `FLAG_NOT_TOUCHABLE` with `archCutoutDp`** — NEVER dynamically shrink Zoom's logical window mid-call (triggers `onConfigurationChanged` layout reloads & video drops in third-party apps!).
   - Reserve `InsetsFrameProvider` / `ITaskOrganizer` bounds insetting strictly for **deliberate Docked Margins** (e.g., docking a `320–360 dp` Todoist Wacom Ink Slip or Kindle Notes rail beside the reflowed app with zero occlusion).
2. **`InputDispatcher` Clutched Wacom Barrel-Button Split:**
   - Bare `TOOL_TYPE_STYLUS` tip taps ALWAYS pass straight to the foreground app. Only when holding `BUTTON_STYLUS_PRIMARY` (barrel clutch) does `InputDispatcher` divert strokes to `<10 ms` front-buffer Vellum ink.
3. **`RenderEngine` 120 Hz RGB-to-LivePaper Semantic Remapping:**
   - Zero-copy grayscale luminance + subtle hatching shader converting color-coded UI (Todoist P1–P4 flags, Calendar blocks) into distinct 8-bit neutral values.
4. **System OAuth Connected Bridges Vault:**
   - System-level AndroidKeyStore OAuth vault (`todoist`, `anki_connect`, `notion`) so shims authenticate cleanly to Todoist `/api/v1/*` without users ever pasting raw API keys.

### 4.5 Universal App I/O & Transformation Plumbing in AOSP (`.solshim/2.0`)

To elevate Sol:OS from hardware patches into a **Universal Third-Party App I/O & Transformation Layer** (New Input · New View/Transform · Bounded `MicroApplets` · Cross-App Output Pipes + Personal OS Memory Vault) generalizing across *every* app class (including PDF Textbooks and Microsoft Word Track Changes), wire these four AOSP-level plumbing surfaces cleanly alongside §4.1–§4.4:

#### 4.5.1 Privileged Semantic Screen Reader, Document-Region Extractor & Hard Exclusion Envelope
1. **Demand-Driven Display-0 Introspection (Zero Background Scraping, `canRetrieveWindowContent` Opt-In & 120 Hz Latency Invariant):**
   - **Baseline Zero-PII Default vs. Opt-In Content Read:** The standalone foreground-observer `AccessibilityService` (`android/res/xml/accessibility_foreground_observer.xml`) intentionally ships with **`android:canRetrieveWindowContent="false"`** as its zero-PII default (and is replaced entirely on Tier B/C by `TaskStackListener` in §4.1). Live `SemanticScreenReader` (`com.daylight.solos.contextual.io.SemanticScreenReader`) view-tree extraction requires **either** an explicit user-consented `AccessibilityService` profile with **`android:canRetrieveWindowContent="true"`** OR SystemUI's privileged `AssistContent` / `ActivityTaskManager.requestAssistContextExtras(...)` hook — **triggered ONLY on explicit user invocation** (Quick Settings tap, Draw-on-Glass stroke, or Voice Commander open). When live content access is unavailable or not granted, semantic lenses MUST report an honest empty/unavailable state rather than fabricating synthetic demo data.
   - **STRICTLY FORBIDDEN:** Never set `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` or `FLAG_REQUEST_FILTER_KEY_EVENTS`, and never subscribe to continuous `TYPE_WINDOW_CONTENT_CHANGED` scroll-scraping (preserves `<16 ms` keyboard latency and `8.33 ms` 120 Hz frame budget).
2. **OS-Enforced Hard Exclusion Envelope (Non-Bypassable):**
   - Before traversing a single node or pixel, enforce at the OS boundary (`WindowManager` + `KeyguardStateController` + `SemanticScreenReader.isPackageBlocked()`):
     - **Hard-block `WindowManager.LayoutParams.FLAG_SECURE` windows** (`isSecureWindow == true` → immediately return `blocked: true, blockReason: "flag_secure"`).
     - **Hard-block Lockscreen / Keyguard** (`!keyguardStateController.isUnlocked()` → zero semantic reads, zero Memory Vault briefings, zero pipe dispatches).
     - **Hard-block Sensitive Package Classes:** banking/finance/wallets, password managers (`1Password`, `Bitwarden`, `KeePass`), 2FA/authenticators, medical portals, and `PermissionController` / auth prompts.
     - **PII & Secret Redaction:** Drop all `node.isPassword() == true` subtrees and run `SemanticScreenReader.sanitizeText()` (stripping credit-card numbers, SSNs, 6–8 digit OTPs, and Bearer/API tokens) *before* constructing `ScreenSnapshot`.
3. **App-Agnostic Archetype Classifier (Stage-0 Exclusion First) + Universal Document-Region & Chroma-to-Grayscale Diff Middleware:**
   - **Stage-0 Ordering Invariant:** `HardExclusionPolicy` (`FLAG_SECURE` DRM/Intune docs, lockscreen/keyguard, banking/password/2FA/health packages, permission controllers, `isPassword()` nodes) MUST execute *before* archetype matching.
   - Load `spec/app-archetypes.json` (`android/assets/app-archetypes.json`, 10 canonical behavioral archetypes including `pdf_textbook_reader`, `word_doc_editor`, `video_meeting`, `inbox_messaging`, `task_calendar_planner`, `media_audio_practice`, `flashcard_spaced_rep`, `web_longform_browser`, `ai_chat_workbench`, `code_issue_tracker`) into `ArchetypeClassifier` so *any* unseen installed app (`com.microsoft.office.word`, `com.xodo.pdf.reader`, `org.readera`, `com.adobe.reader`, `md.obsidian`, `com.slack`) is classified dynamically via `PackageManager` MIME/intent filters (`application/pdf`, `.docx`), active `MediaSession`, camera/mic stream state, and Display-0 view-tree hints — **zero hardcoded single-app `if/else` walls**.
   - **Opaque PDF/Canvas Document-Region Extractor:** When a user circles an equation, figure, or contract clause inside an opaque `SurfaceView`/`Canvas` PDF reader or Word doc, capture a **sub-rect RAM-only** 8-bit grayscale PNG crop from Display-0 (strictly denied on `FLAG_SECURE`, zero full-screen disk writes, immediate `Bitmap.recycle()`) alongside a self-healing **`solos://doc-anchor/v1`** URI (`AssistContent` / SAF document URI + page/section counter + W3C `TextQuoteSelector`) for `document_region_crop` pipes (e.g., PDF Textbook → Anki Image Occlusion/Cloze).
   - **Semantic Color-to-Grayscale Diff Remapping (`redline_diff_lens` / `redline_diff`):** Pair pre-scanout `RGBA_8888` sub-rect HSV chroma clustering (Tier B) or `RenderEngine` 120 Hz luminance/hatching shaders (Tier C) with Display-0 span inspection so color-coded **Microsoft Word Track Changes** (red insertions vs. blue deletions vs. reviewer comments), Git PR diffs, and multi-color textbook highlights render unambiguously on 8-bit LivePaper (`double_underline_bold`, `strikethrough_os400`, hatched boxes, left-margin author pills).

#### 4.5.2 Cross-App Pipe Broker & Personal OS Memory Vault IPC Contract (1:1 Synced with `ContextualSlotContract`)
SystemUI, future Daylight AI agents, and privileged Sol:OS services invoke all 4 Universal I/O Pillars over the signature-protected `content://com.daylight.solos.contextual.provider` Binder IPC (`PERMISSION_ACCESS_CONTEXTUAL_SLOTS`):

| IPC Constant (`ContextualSlotContract`) | Exact String / URI | Request Extras (`Bundle`) | Response Keys (`Bundle`) |
|---|---|---|---|
| `URI_MEMORY_VAULT` | `content://com.daylight.solos.contextual.provider/memory_vault` | *(ContentObserver URI for live Memory Vault updates)* | — |
| `METHOD_RUN_CROSS_APP_PIPE` | `"RUN_CROSS_APP_PIPE"` | `EXTRA_PACKAGE ("package")`, `EXTRA_PIPE_ID ("pipe_id")` or `EXTRA_PIPE_SPEC_JSON ("pipe_spec_json")`, `EXTRA_PAYLOAD_JSON ("payload_json")`, `EXTRA_DRY_RUN ("dry_run")` | `RESULT_OK`, `RESULT_PIPE_RESULT_JSON ("pipe_result_json")`, `RESULT_TAINT_DECISION_JSON ("taint_decision_json")`, `RESULT_ERROR` |
| `METHOD_EVAL_VIEW_TRANSFORM` | `"EVAL_VIEW_TRANSFORM"` | `EXTRA_PACKAGE ("package")`, `EXTRA_LENS_KIND ("lens_kind")`, `EXTRA_SCREEN_SNAPSHOT_JSON ("screen_snapshot_json")`, `EXTRA_BOUNDS_JSON ("bounds_json")` | `RESULT_OK`, `RESULT_VIEW_TRANSFORM_JSON ("view_transform_json")`, `RESULT_TAINT_DECISION_JSON ("taint_decision_json")`, `RESULT_ERROR` |
| `METHOD_RUN_MICRO_APPLET` | `"RUN_MICRO_APPLET"` | `EXTRA_PACKAGE ("package")`, `EXTRA_APPLET_ID ("applet_id")` or `EXTRA_APPLET_SPEC_JSON ("applet_spec_json")`, `EXTRA_APPLET_ACTION ("applet_action")`, `EXTRA_PAYLOAD_JSON ("payload_json")`, `EXTRA_BOUNDS_JSON ("bounds_json")` | `RESULT_OK`, `RESULT_APPLET_STATE_JSON ("applet_state_json")`, `RESULT_SOLSHIM_V2_JSON ("solshim_v2_json")`, `RESULT_ERROR` |
| `METHOD_QUERY_MEMORY_VAULT` | `"QUERY_MEMORY_VAULT"` | `EXTRA_MEMORY_OP ("memory_op": "query" \| "add" \| "upsert" \| "append_note" \| "list_history" \| "history" \| "undo_last" \| "undo_last_pipe" \| "purge")`, `EXTRA_MEMORY_QUERY ("memory_query")`, `EXTRA_PACKAGE ("package")`, `EXTRA_MEMORY_ENTRY_JSON ("memory_entry_json")` | `RESULT_OK`, `RESULT_MEMORY_JSON ("memory_json")`, `RESULT_ERROR` |
| *(Voice Input extra)* | `EXTRA_VOICE_TRANSCRIPT` | `"voice_transcript"` (passed to `SYNTHESIZE_AI_SHIM` / `VoiceCommandRouter`) | `RESULT_SOLSHIM_V2_JSON ("solshim_v2_json")`, `RESULT_VERIFICATION_JSON` |

- **Dual-Axis Taint Flow & Anti-Prompt-Injection Gate:** `CrossAppPipeEngine` + `SolShimVerifier` enforce `dataFlowPolicy` on every `RUN_CROSS_APP_PIPE` call: `allowExternalExfiltration == false`, Control-Plane fields (target package, intent action, URI scheme, allowed sinks) are statically pinned in `.solshim/2.0` so untrusted Data-Plane screen text can NEVER hijack a sink, every external write stages for user confirmation (`EXTRA_DRY_RUN=true` preview), and `MemoryVaultStore` (`getNoBackupFilesDir()/solos_memory_vault_v1.json`, `allowBackup="false"`, upgraded from Tier-A `local_private_nobackup` to Tier-B/C AndroidKeyStore AES-256-GCM `EncryptedFile`) logs every `PipeExecutionRecord` for 1-tap `undo_last` / `undo_last_pipe` rollback (honestly marking `local_record_only` vs `remote_reversible`).

#### 4.5.3 Bounded `MicroApplet` Host Surface, Android 12+ Untrusted-Touch Qualification & Draw-on-Glass Protocol
1. **Android 12+ `TYPE_APPLICATION_OVERLAY` Untrusted-Touch Qualification (CRITICAL for Light Ring & Optical Overlays):**
   - On Android 12+ (API 31+), `FLAG_NOT_TOUCHABLE` alone on a full-screen `TYPE_APPLICATION_OVERLAY` does **NOT** guarantee underlying apps (e.g., Zoom's Mute/Video/Leave buttons) receive touch events — Android's `InputDispatcher` drops **untrusted touches** passing through non-trusted overlays whose window alpha exceeds `InputManager.getMaximumObscuringOpacityForTouch()` (`0.8f`)!
   - **Required Tier-B/C AOSP Fix:** Because `SolosContextualQS` is platform-signed (`certificate: "platform"`, `privileged: true`, `INTERNAL_SYSTEM_WINDOW`), either (a) set `WindowManager.LayoutParams.INPUT_FEATURE_NO_INPUT_CHANNEL` / trusted overlay flag (`PRIVATE_FLAG_TRUSTED_OVERLAY` for platform-signed Sol:OS optical frames), or (b) compose the 4 optical ring bars as separate edge-hugging windows outside the central interactive aperture rather than one obscuring full-screen window, AND qualify real touch taps on Zoom controls directly on DC1 hardware (see §5.1).
2. **Bounded `MicroApplet` Host Surface (`MicroAppletRuntime`):**
   - Renders exclusively native Android `View` primitives (`metric`, `sparkline`, `stepper`, `slider`, `checklist`, `segment_bar`, `button_row`) inside a hardware-accelerated `TYPE_APPLICATION_OVERLAY` (or `TYPE_ACCESSIBILITY_OVERLAY`) card bounded to **`<= 340 dp × 280 dp`** (hard schema ceiling `420 × 360 dp`, `<= 30%` viewport area) with mandatory **`FLAG_NOT_TOUCH_MODAL | FLAG_WATCH_OUTSIDE_TOUCH`** (`touchPassthroughOutside: true` — zero full-screen touch hijack!) and an unforgeable Sol:OS monochrome drag/minimize/`✕` chrome header.
   - **Zero `eval()` / Zero WebView / Zero Arbitrary Bytecode:** Executes only pure deterministic `ActionReducer` ops (`set`, `increment`, `decrement`, `toggle`, `clamp`, `append_history`, `reset`, `emit_bridge`) verified statically against `sandboxBudget` (`<= 20` state vars / `<= 4 KB`, `<= 32` widgets, `<= 32` actions, `<= 100 ms` reducer watchdog, zero external bridge emissions from UI tick timers).
3. **Draw-on-Glass Spatial Placement Overlay Protocol (`boundsPct` ↔ `BoundsDp`):**
   - When the user activates **`✎ Draw on Glass`** (or barrel-clutched stylus gesture in Tier C `InputDispatcher`), SystemUI collapses the Quick Settings shade and mounts a transient full-viewport monochrome drafting reticle (`1px dashed #535353`) over Display-0.
   - On `ACTION_UP`, the drawn stroke resolves into density- and rotation-independent **`boundsPct: { x, y, w, h }`** (`0.0..1.0`), converted cleanly to active OVR viewport `BoundsDp { xDp, yDp, widthDp, heightDp }` (`1184 × 1584` portrait ↔ `1584 × 1184` landscape), optionally bound to the nearest Display-0 `AccessibilityNodeInfo` (`a11yAnchor`), persisted via `EXTRA_BOUNDS_JSON`, and pinned in `metadata.lockedParams[]` (`"spatialPlacement.boundsPct"`) so subsequent AI prompt refinements never displace user-drawn geometry.
   - **Scribble `✗` Fast Path:** Crossing out a noisy region (`gestureType: "mask_x"`) mounts an opaque `--os-0`/`--os-50` Subtractive Paper Mat in `<16 ms` with zero LLM round-trip.

---

## 5. VERIFICATION CHECKLIST & ON-GLASS DC1 TEST SCRIPT

After building (`m SystemUI SolosContextualQS`) and flashing/pushing onto a connected DC1 (`rooted 3` `JMBR00380` or `rooted 4` `JMBR00405` — verify device lock/availability first!):

### 5.1 Verification Checklist
- [ ] **Build & Policy Clean:** `m SystemUI SolosContextualQS` compiles with zero Treble `neverallow`, zero `checkpolicy` errors, and zero `privapp-permissions` boot exceptions.
- [ ] **Split 6+6 Motion, `QSAnimator` & Rotation (`1184×1584` ↔ `1584×1184`):** Expanding/collapsing QS animates Right-6 smoothly with zero `QSAnimator` NPEs at both `270 dpi` and `200 dpi`, in both portrait and landscape; Left-6 swipes at 60–120 Hz while Right-6 stays stationary; zero EPD flash artifacts.
- [ ] **Keyguard Lockscreen Gate:** Pull down QS on locked DC1 → private Page 1/2 notes & AI shims are redacted; tapping gated actions triggers unlock first.
- [ ] **Zero-Latency Foreground Switch (`<16 ms`):** Switching between Zoom, Todoist, Kindle, and Spotify updates Left Page 1 immediately via `TaskStackListener` with `AccessibilityService` disabled; transient permission dialogs do NOT tear down active Zoom shims.
- [ ] **Headless IPC & Crash-Proof Hardware Lease Restore (Hero Test #1 — Zoom Light Ring):**
  1. `am force-stop com.daylight.solos.contextual`, then invoke `TOGGLE_SHIM` (`zoom_light_ring`, `active=true`) via IPC → verify `LightRingView` mounts headlessly (`dumpsys window windows | grep LightRing`) with `~300 ms` smooth ramp, bottom arch safe-zone cutout over Zoom controls, `screen_brightness_amber_rate == 256`, and **real Android 12+ untrusted-touch qualification**: actually tap Zoom's Mute, Video, and Chat buttons underneath the active Light Ring (confirm zero `Untrusted touch due to occlusion` drops in `logcat`, across both portrait and landscape!).
  2. Drag Ring Width / Top Bias slider → Live-Peek fades shade scrim and updates at 120 Hz with zero UI-thread `fsync()`.
  3. Test BOTH clean toggle OFF **and** `am force-stop` while active followed by provider wake/reboot → verify exact baseline `SCREEN_BRIGHTNESS` and `screen_brightness_amber_rate` (with physical LED `pokeBacklight`!) are restored!
- [ ] **Hero Test #2 — Todoist Wacom EMR Ink Checklist:**
  1. Launch Todoist (`com.todoist`) → pull down QS → tap **Ink Checklist** (Slot 0) → shade collapses automatically and lined EMR notebook opens.
  2. Handwrite 2–3 checklist rows + sketch a diagram nearby (verify palm rejection, `<5 ms` `SlipRoll` persistence across accidental dismiss, landscape safety).
  3. Tap **Stage & Preview** → verify off-main-thread OCR, dashed proximity tether arrows, 1-tap `[→ Task #N ▾]` re-assign, cropped 8-bit grayscale PNG, and `/api/v1/{tasks,uploads,comments}` (or `ACTION_SEND_MULTIPLE` offline outbox) dispatch.
- [ ] **Universal App I/O & Transformation Plumbing (§4.5 — `.solshim/2.0`):**
  1. Invoke `EVAL_VIEW_TRANSFORM` (`decision_card` over Gmail), `RUN_MICRO_APPLET` (`spotify_ab_looper` over Spotify), `RUN_CROSS_APP_PIPE` (`kindle_to_anki` with `dry_run=true` staging), and `QUERY_MEMORY_VAULT` (`memory_op=query`) → all return `ok=true` with valid JSON & taint decisions.
  2. Verify `SemanticScreenReader` hard-blocks `FLAG_SECURE` windows and banking/auth/password packages (`blocked=true`) and redacts personal lenses on lockscreen (`!isUnlocked()`).
  3. Verify `ArchetypeClassifier` classifies unseen apps (`com.microsoft.office.word`, `com.xodo.pdf.reader`) cleanly via `app-archetypes.json` without hardcoded app branches.

### 5.2 On-Glass ADB Smoke, Headless IPC & Crash-Restore Verification Script

```bash
#!/usr/bin/env bash
set -euo pipefail
SERIAL="${1:?Usage: $0 <adb-serial e.g. JMBR00380 or JMBR00405>}"
ADB="adb -s $SERIAL"
AUTH="content://com.daylight.solos.contextual.provider"

echo "==> 1. Verify zero SELinux denials & SystemUI baseline PID"
$ADB logcat -c
SYSUI_PID_BEFORE=$($ADB shell pidof com.android.systemui | tr -d '\r')
echo "SystemUI PID: $SYSUI_PID_BEFORE"

echo "==> 2. Verify ContentProvider IPC GET_ACTIVE_SLOTS (Page 1 slots + Page 2 customAiShims)"
$ADB shell content call --uri "$AUTH" --method GET_ACTIVE_SLOTS --extra package:s:us.zoom.videomeetings | grep -q "zoom_light_ring"

echo "==> 3. Verify DRY_RUN AI synthesis does NOT mutate storage"
$ADB shell content call --uri "$AUTH" --method SYNTHESIZE_AI_SHIM \
    --extra package:s:us.zoom.videomeetings \
    --extra prompt:s:"56dp soft top light ring" \
    --extra dry_run:b:true | grep -q "ok=true"

echo "==> 4. Capture baseline DC1 brightness & amber warmth"
BASE_BRIGHT=$($ADB shell settings get system screen_brightness | tr -d '\r')
BASE_AMBER=$($ADB shell settings get system screen_brightness_amber_rate | tr -d '\r')
echo "Baseline brightness=$BASE_BRIGHT amber=$BASE_AMBER"

echo "==> 5. Force-stop middleware, then verify HEADLESS IPC TOGGLE_SHIM mounts real LightRingView"
$ADB shell am force-stop com.daylight.solos.contextual
sleep 1
$ADB shell content call --uri "$AUTH" --method TOGGLE_SHIM \
    --extra package:s:us.zoom.videomeetings \
    --extra slot_id:s:zoom_light_ring \
    --extra active:b:true
sleep 1
$ADB shell dumpsys window windows | grep -qi "LightRing" || { echo "FAIL: Headless LightRingView not mounted!"; exit 1; }
ON_AMBER=$($ADB shell settings get system screen_brightness_amber_rate | tr -d '\r')
echo "Active headless Light Ring amber=$ON_AMBER (expected 256 paper-white)"

echo "==> 6. Live-tune Ring Width (36dp -> 64dp) via IPC"
$ADB shell content call --uri "$AUTH" --method UPDATE_SHIM_PARAM \
    --extra package:s:us.zoom.videomeetings \
    --extra slot_id:s:zoom_light_ring \
    --extra param_key:s:thicknessDp \
    --extra param_value:s:64 \
    --extra param_type:s:int
sleep 1

echo "==> 7. Simulate process death (am force-stop) while Light Ring is ON & verify crash-lease restore"
$ADB shell am force-stop com.daylight.solos.contextual
sleep 1
# Wake provider (simulates SystemUI query or BootRestoreReceiver) -> must replay hardware lease journal + pokeBacklight
$ADB shell content call --uri "$AUTH" --method GET_ACTIVE_SHIMS >/dev/null
sleep 1
RESTORED_BRIGHT=$($ADB shell settings get system screen_brightness | tr -d '\r')
RESTORED_AMBER=$($ADB shell settings get system screen_brightness_amber_rate | tr -d '\r')
echo "Post-crash restored brightness=$RESTORED_BRIGHT (base=$BASE_BRIGHT), amber=$RESTORED_AMBER (base=$BASE_AMBER)"
[[ "$RESTORED_BRIGHT" == "$BASE_BRIGHT" ]] || { echo "FAIL: brightness not restored after force-stop!"; exit 1; }
[[ "$RESTORED_AMBER" == "$BASE_AMBER" ]] || { echo "FAIL: amber warmth not restored after force-stop!"; exit 1; }

echo "==> 8. Verify Hero Test #2 (Todoist Slot 0 == todoist-ink-checklist)"
$ADB shell content call --uri "$AUTH" --method GET_ACTIVE_SLOTS --extra package:s:com.todoist | grep -q "ink_checklist_modal"

echo "==> 8b. Verify Wave 3 Universal App I/O IPC (View Transform, MicroApplet, Pipe Staging, Memory Vault)"
$ADB shell content call --uri "$AUTH" --method EVAL_VIEW_TRANSFORM \
    --extra package:s:com.google.android.gm \
    --extra lens_kind:s:decision_card | grep -q "ok=true"
$ADB shell content call --uri "$AUTH" --method RUN_MICRO_APPLET \
    --extra package:s:com.spotify.music \
    --extra applet_id:s:spotify_ab_looper \
    --extra applet_action:s:toggle_loop | grep -q "ok=true"
$ADB shell content call --uri "$AUTH" --method RUN_CROSS_APP_PIPE \
    --extra package:s:com.amazon.kindle \
    --extra pipe_id:s:kindle_to_anki \
    --extra dry_run:b:true | grep -q "ok=true"
$ADB shell content call --uri "$AUTH" --method QUERY_MEMORY_VAULT \
    --extra memory_op:s:query \
    --extra memory_query:s:Rachel | grep -q "ok=true"

echo "==> 9. Verify graceful degradation when middleware is disabled (SystemUI must survive)"
$ADB shell pm disable-user --user 0 com.daylight.solos.contextual >/dev/null
$ADB shell cmd statusbar expand-settings
sleep 1
$ADB shell cmd statusbar collapse
SYSUI_PID_AFTER=$($ADB shell pidof com.android.systemui | tr -d '\r')
$ADB shell pm enable com.daylight.solos.contextual >/dev/null
[[ "$SYSUI_PID_BEFORE" == "$SYSUI_PID_AFTER" ]] || { echo "FAIL: SystemUI crashed when middleware disabled!"; exit 1; }

echo "==> 10. Check for SELinux denials (platform_app & solos_contextual_app)"
DENIALS=$($ADB logcat -d | grep -E "avc: denied.*(platform_app|solos_contextual_app)" || true)
if [[ -n "$DENIALS" ]]; then
    echo "FAIL: SELinux denials detected:"
    echo "$DENIALS"
    exit 1
fi

echo "==> 11. Verify 60-120Hz framestats (zero EPD workarounds)"
$ADB shell dumpsys gfxinfo com.android.systemui framestats | head -n 30

echo "ALL CHECKS PASSED: Native Sol:OS Contextual Quick Settings verified on DC1 ($SERIAL)."
```
