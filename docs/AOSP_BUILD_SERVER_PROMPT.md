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

### 3.3 Headless Runtime & Crash-Resilience Invariants (Zero SystemUI Crash Risk)

1. **Never block SystemUI Main Thread:** Run every `ContentResolver.call()` on `@Background Executor` with a strict `400 ms` timeout budget (middleware caps main-thread overlay dispatch to `250 ms`).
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
3. **Create `/system_ext/etc/permissions/privapp-permissions-solos-contextual.xml`** (ensure every permission below has a matching `<uses-permission>` in `com.daylight.solos.contextual`'s `AndroidManifest.xml`, and `android:allowBackup="false"` is set!):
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

---

## 5. VERIFICATION CHECKLIST & ON-GLASS DC1 TEST SCRIPT

After building (`m SystemUI SolosContextualQS`) and flashing/pushing onto a connected DC1 (`rooted 3` `JMBR00380` or `rooted 4` `JMBR00405` — verify device lock/availability first!):

### 5.1 Verification Checklist
- [ ] **Build & Policy Clean:** `m SystemUI SolosContextualQS` compiles with zero Treble `neverallow`, zero `checkpolicy` errors, and zero `privapp-permissions` boot exceptions.
- [ ] **Split 6+6 Motion, `QSAnimator` & Rotation (`1184×1584` ↔ `1584×1184`):** Expanding/collapsing QS animates Right-6 smoothly with zero `QSAnimator` NPEs at both `270 dpi` and `200 dpi`, in both portrait and landscape; Left-6 swipes at 60–120 Hz while Right-6 stays stationary; zero EPD flash artifacts.
- [ ] **Keyguard Lockscreen Gate:** Pull down QS on locked DC1 → private Page 1/2 notes & AI shims are redacted; tapping gated actions triggers unlock first.
- [ ] **Zero-Latency Foreground Switch (`<16 ms`):** Switching between Zoom, Todoist, Kindle, and Spotify updates Left Page 1 immediately via `TaskStackListener` with `AccessibilityService` disabled; transient permission dialogs do NOT tear down active Zoom shims.
- [ ] **Headless IPC & Crash-Proof Hardware Lease Restore (Hero Test #1 — Zoom Light Ring):**
  1. `am force-stop com.daylight.solos.contextual`, then invoke `TOGGLE_SHIM` (`zoom_light_ring`, `active=true`) via IPC → verify `LightRingView` mounts headlessly (`dumpsys window windows | grep LightRing`) with `~300 ms` smooth ramp, bottom arch safe-zone cutout over Zoom controls, `screen_brightness_amber_rate == 256`, and 100% touch passthrough.
  2. Drag Ring Width / Top Bias slider → Live-Peek fades shade scrim and updates at 120 Hz with zero UI-thread `fsync()`.
  3. Test BOTH clean toggle OFF **and** `am force-stop` while active followed by provider wake/reboot → verify exact baseline `SCREEN_BRIGHTNESS` and `screen_brightness_amber_rate` (with physical LED `pokeBacklight`!) are restored!
- [ ] **Hero Test #2 — Todoist Wacom EMR Ink Checklist:**
  1. Launch Todoist (`com.todoist`) → pull down QS → tap **Ink Checklist** (Slot 0) → shade collapses automatically and lined EMR notebook opens.
  2. Handwrite 2–3 checklist rows + sketch a diagram nearby (verify palm rejection, `<5 ms` `SlipRoll` persistence across accidental dismiss, landscape safety).
  3. Tap **Stage & Preview** → verify off-main-thread OCR, dashed proximity tether arrows, 1-tap `[→ Task #N ▾]` re-assign, cropped 8-bit grayscale PNG, and `/api/v1/{tasks,uploads,comments}` (or `ACTION_SEND_MULTIPLE` offline outbox) dispatch.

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
