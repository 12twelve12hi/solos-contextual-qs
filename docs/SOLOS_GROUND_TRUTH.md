# Sol:OS & Daylight DC-1 Ground Truth Reference

> **Purpose:** Verified hardware, visual design, Android build toolchain, and system-integration ground truth extracted from local Daylight / Sol:OS repositories on this Mac for **Sol:OS Contextual Quick Settings** (`/Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs`).
>
> **Sources audited (read-only):**
> - `/Users/anjan/Code/DC1-DISPLAY-GEOMETRY.md`
> - `/Users/anjan/Code/daylight-shade` (`build.sh`, `DISPLAY-GEOMETRY-NOTE.md`, `design/`, `decisions/`, `tools/grant-access.sh`, `app/src/`)
> - `/Users/anjan/Code/shade-onglass-worktree` (`signing/dcc.keystore`)
> - `/Users/anjan/Code/daylight-design-system` & `/Users/anjan/.gemini/antigravity/scratch/daylight_ds` (`tokens/`, `assets/fonts/`, `ui_kits/sol-os/`)
> - `/Users/anjan/.gemini/antigravity/scratch/sol-shim` (`SolPalette.kt`, `PeekOverlayPill.kt`, `SolShimAccessibilityService.kt`, `A11yServiceRegistry.kt`)
> - `/Users/anjan/Code/solos-vs-stock` (`MAC-STUDIO-PROMPT.md`, `review/sol-pass2-review.md`)
> - `/Users/anjan/.gemini/antigravity/scratch/sol_forge` (`PROJECT.md`)

---

## 1. Critical DC-1 Hardware & Display Geometry Specification

### 1.1 Display Architecture — LivePaper Reflective LCD (NEVER E-Ink / EPD)
- **Panel Technology:** Custom **Reflective / Transflective LCD ("LivePaper")**, monochrome, sunlit-readable, illuminated by a dual white + pure-amber frontlight (`lcd-backlight` + `lcd-backlight-amber`).
- **Refresh Rate:** Fluid **60Hz–120Hz** native refresh (`solos-vs-stock` records Stock OS running 120Hz Smooth Display and Sol:OS configured 45–90Hz dynamic; standard Android `SurfaceFlinger` / `Choreographer` / `HWUI` GPU double/triple-buffered pipeline).
- **Color Depth:** **8-bit grayscale (256 discrete levels of gray)**.
- **Strict Non-EPD Rule:**
  - **ZERO waveforms, ZERO electrophoretic particle refreshes, ZERO physical ghosting.**
  - **NEVER** broadcast `ACTION_REFRESH_SCREEN`, never insert flash clears, and never add artificial pauses on modal/panel dismissal.
  - Animations (horizontal Quick Settings left-side pager swipe, sheet slide-in/out, slider drag) should run smoothly at 60–120fps.

### 1.2 Display Geometry & Density Rules (Canonical)
Measured across three DC-1 units including stock consumer builds (`JP4R01422`, `JP4R03005`, `JMBR00930` — see `/Users/anjan/Code/DC1-DISPLAY-GEOMETRY.md`):

| Layer | Dimensions | Notes |
|---|---|---|
| Physical Panel (`wm size` physical) | `1200 × 1600` (~190.404 optical dpi) | Glass grid only. **NEVER use in app layout or UI coordinates.** |
| **Active Logical Viewport (`OVR`)** | **`1184 × 1584`** (portrait) / **`1584 × 1184`** (landscape) | Firmware excludes an **8 px bezel-ink inset** on all four sides (`ro.hw.display.area.{left,top,right,bottom} = 8, 8, 1192, 1592`). Every app window, `screencap`, and `MotionEvent` operates here. |
| System Chrome Overlays (portrait @270) | StatusBar `14 px` top, ScreenDecorOverlay `14 px` top/bottom, Taskbar `101 px` bottom | Overlays full-bleed windows rather than shrinking them. |

**Fleet Density Caveat (NOT uniform):**
- Rooted dev DC-1 units (`rooted 1–4`): `wm density` = **270 dpi** (`DisplayMetrics.density = 1.6875`, so `1 dp = 1.6875 px` ≈ 1.42× physical scale).
- Stock consumer DC-1 (`JP4R03005`): `wm density` = **200 dpi** (`DisplayMetrics.density = 1.25`).
- **Rules for code & mocks:**
  1. Always compute pixel sizes from `DisplayMetrics.density` (`dp(v)`); never hardcode `1200×1600` or assume density `270`.
  2. Never run `wm size reset` or `wm density reset` (pushes UI underneath bezel ink).
  3. **Text Crispness (`DISPLAY-GEOMETRY-NOTE.md`):** Never render UI into a fixed `1200×1600` offscreen bitmap and downscale to `1184×1584` (`0.9867` scaling smears glyph stems). Draw directly via native Android Views, `Canvas.drawText`, and vector drawables.

---

## 2. Sol:OS Visual Design System & Quick Settings Spec

### 2.1 Official Sol:OS Grayscale Token Scale
Canonical source: `/Users/anjan/Code/daylight-design-system/tokens/colors.css` and `sol-shim/.../SolPalette.kt`.

| Token | Day Mode (Light) | Night Mode (`data-theme="dark"`) | High Contrast (`hc`) | Role / Contrast Notes |
|---|---|---|---|---|
| `--os-0` | `#FFFFFF` (L255) | `#1A1A1A` (`--bg-base: #000000`) | `#FFFFFF` | Base paper ground / active inverted ink |
| `--os-50` | `#F7F7F7` (L247) | `#1A1A1A` | `#FFFFFF` | Surface panels / tiles / cards (pair with `--os-100` border) |
| `--os-100` | `rgba(0,0,0,0.08)` / `#DCD5C9` (solid) | `rgba(255,255,255,0.33)` / `#545454` | `#000000` | Hairline border (1dp) and dividers |
| `--os-150` | `#F5F5F5` (L245) | `#454545` | `#FFFFFF` | Recessed canvas / input well / track |
| `--os-200` | `#CCCCCC` (L204) | `#B2B2B2` | `#000000` | Disabled borders / inactive elements |
| `--os-300` | `#858585` (L133) | `#B2B2B2` | `#000000` | Decorative glyphs & ≥24sp placeholders only (3.69:1 on `#FFF`) |
| `--os-400` | `#535353` (L83) | `#D9D9D9` | `#000000` | Secondary text, subtitles, metadata (7.69:1 AAA on `#FFF`) |
| `--os-800` | `#343434` (L52) | `#E6E6E6` | `#000000` | Pressed dark fields / active secondary fills (12.45:1) |
| `--os-900` | `#1A1A1A` (L26) | `#FFFFFF` | `#000000` | Primary text ink, headlines, active pill fill (17.40:1 AAA) |
| `--os-1000` | `#000000` (L0) | `#FFFFFF` | `#000000` | Max black ink, focus rings, bold Shade borders (21:1 AAA) |
| **Brand Grays** | Yellow `#CECECE` · Amber `#9D9D9E` · Orange `#6C6C6D` | Hardware Amber `#FF9D00` (glow on accent graphics only) | `#000000` | Evenly spaced by 49 gray levels for on-device differentiability |

### 2.2 Typography
Two complementary layers exist across the repos:
1. **Official Sol:OS Design System (`/Users/anjan/Code/daylight-design-system/tokens/typography.css` + `assets/fonts/`):**
   - **Primary UI Sans (`--font-sans`):** `"ABC Arizona Sans"` (`ABCArizonaSansVariable.ttf`) — body (`16px` / `-0.02em`), meta (`14px`), label (`12px`, weight 500).
   - **Display / Titles (`--font-display`):** `"ABC Arizona Flare"` (`ABCArizonaFlareVariable.ttf`) — tight optical tracking (`-0.04em` to `-0.05em`), sentence case.
   - **Mono Eyebrows / Metadata (`--font-mono`):** `"ABC ROM Mono"` (`ABCROMMono-Regular.otf`, `ABCROMMono-Medium.otf`) — `11–12px`, `+0.03em` to `+0.09em`, uppercase sparingly for section labels.
   - **Editorial Serif (`--font-editorial`):** `"PP Editorial New"` (`PPEditorialNew-Regular.otf`, `Ultralight.otf`).
   - *Local font files are directly available at `/Users/anjan/Code/daylight-design-system/assets/fonts/` for web simulator bundling or reference, with graceful system fallback.*
2. **Daylight Shade On-Device Edition (`daylight-shade/app/src/.../ui/Ui.java` + `design/mock.html`):**
   - Zero-asset native Android approach using `Typeface.SERIF` (Georgia in web) for clock/titles/tiles/body and `Typeface.SANS_SERIF` / `ui-monospace` for small-caps section eyebrows (`11–12sp`, `0.09em` tracking).
   - **Guidance for Contextual Quick Settings:** Follow official Sol:OS tokens (`--os-0`..`--os-1000`), `ABC Arizona Sans` / `ABC Arizona Flare` / `ABC ROM Mono` (with clean Georgia/Serif + system-sans fallback on zero-dep APK), crisp borders (`1–2dp` `--os-100` / `--os-900`), generous touch targets (`≥48dp`), and sentence case.

### 2.3 Spacing, Radii & LivePaper Motion
From `/Users/anjan/Code/daylight-design-system/tokens/spacing.css` and `PanelView.java`:
- **Grid:** 8px base (`4px` half-steps: `4, 8, 12, 16, 20, 24, 32`).
- **Radii:** `--radius-sm: 8px`, `--radius-md: 12px` (tiles/cards), `--radius-lg: 20px` (panels/sheets), `--radius-pill: 100px` (sliders, badges, chips).
- **Touch Floor:** `--min-target: 48px` (`48dp` minimum on Android; `daylight-shade` uses `64–72dp` tiles and `60–72dp` slider rows).
- **Fluid LivePaper Motion (60–120Hz):**
  - `--ease-soft: cubic-bezier(0.22, 0.61, 0.36, 1)`
  - `--duration-fast: 140ms` (tile press/toggle, sheet open `130ms` / close `110ms` in `PanelView.java`)
  - `--duration-base: 240ms` (left-pane horizontal page swipe / snap settle)
  - `--duration-slow: 420ms` (drawer expand)

### 2.4 Ground-Truth Quick Settings Layout Audit & Split 6+6 Architecture
**Repo audit finding:**
- `daylight-design-system/ui_kits/sol-os/screens.jsx` implements 11 screens (Home, All Apps, Library, Reader, Notes, Player, Typewriter, Dive AI, Files, Settings, Onboarding) — it has **no** Quick Settings pull-down yet.
- `daylight-shade` (`PanelView.java`, `design/panel-portrait-2026-08-05.png`) implements a **single-column 6-tile sheet** (`660dp` portrait / `880dp` landscape) with:
  1. **Header:** `40sp` bold clock (left), `17sp` verbal battery (`full` / `plenty` / `low · 22%` / `full by 9:40`, right), `15sp` date + next alarm below.
  2. **Dual Light Sliders:**
     - **Brightness (`72dp` row):** Perceptual logarithmic dial (`raw = 153^p` soft cap ≈ 60% hardware max; raw `1` = off; raw `2` dead rung skipped) with live italic zone label above thumb (`pure reflective` → `candlelit` [≤15%] → `paper-like` [≤30%] → `screen-like`).
     - **Amber Warmth (`60dp` row):** Amber-left → Paper-white-right (`position = 1 - warmth`), backed by `Settings.System screen_brightness_amber_rate` (`256` white to `511` full amber).
  3. **6 System Controls (Founder ruling 2026-07-12 — Apple vocabulary, plain `on`/`off` sublabels):**
     - `Wi-Fi` & `Bluetooth` (Connection)
     - `Do Not Disturb` & `Airplane Mode` (Attention)
     - `Dark Mode` & `Rotation Lock` (Page)
     - Active tile = inverted (`--os-900`/`--os-1000` fill, `--os-0` text); inactive = `--os-0`/`--os-50` fill with visible border; tap toggles, long-press opens deeper picker/settings.
- **Target Sol:OS Contextual Quick Settings Split Layout (6 + 6):**
  Combine the Sol:OS visual system + `daylight-shade`'s header & light sliders with the **Split 6 + 6 Quick Settings grid** (fits naturally in a `660dp`–`880dp` sheet on `1184×1584` portrait and `1584×1184` landscape):
  - **Top Band:** Status header (Clock, Date, Verbal Battery, Active Foreground App pill) + Brightness & Amber Warmth sliders.
  - **Middle Split Band (2 equal halves separated by a `1–2dp` hairline divider):**
    - **Left Half (Swipeable Horizontal Pager — 2×3 = 6 slots):**
      - Smooth 60–120Hz horizontal swipe (`ViewPager`-style / `HorizontalScrollView` snap on Android; pointer-drag + CSS scroll-snap/spring on Web) with subtle page indicator dots (`● ○ ○`) and section eyebrow.
      - **Page 0:** 6 Pinned App Shortcuts (2 cols × 3 rows).
      - **Page 1:** 6 Contextual Shortcuts / Shims for the active foreground app (e.g., Zoom → **Light Ring**, etc.).
      - **Page 2:** Custom AI Shims & "+ Ask AI" slot (or inline Customize/AI modal on long-press/button).
    - **Right Half (Anchored / Fixed — 2×3 = 6 System Settings):**
      - Stays pinned in place while the Left half swipes.
      - 6 System Controls (`Wi-Fi`, `Bluetooth`, `Do Not Disturb`, `Dark Mode`, `Rotation Lock`, `Airplane Mode`) in 2 cols × 3 rows, matching the exact row height of the Left half (`68–76dp` per tile, `8–10dp` grid gap).
  - **Icons:** Clean crisp vector / geometric Canvas paths (`20–24dp`, `1.75–2dp` stroke), monochrome only — zero color icons or bitmap icons.

---

## 3. Verified Android & Web Build Toolchain on This Mac

### 3.1 Verified Environment & Binary Paths
All paths below were verified directly on this Mac (`arm64` macOS):

| Tool | Verified Path / Version | Notes |
|---|---|---|
| `ANDROID_HOME` / `ANDROID_SDK_ROOT` | `/Users/anjan/Library/Android/sdk` | Set in shell environment |
| JDK (`java`, `javac`, `jar`, `keytool`) | OpenJDK `17.0.19` (Temurin) — `/usr/bin/{java,javac,jar,keytool}` | Use `javac --release 11` for clean Android bytecode |
| `zip` | `/usr/bin/zip` | Used for APK `classes.dex` packaging |
| `aapt2` | `/Users/anjan/Library/Android/sdk/build-tools/35.0.0/aapt2` (also `34.0.0`, `36.0.0`) | Compiles & links resources + `AndroidManifest.xml` |
| `d8` | `/Users/anjan/Library/Android/sdk/build-tools/35.0.0/d8` (also `34.0.0`, `36.0.0`) | **Use build-tools 34+ `d8`** (r33 `d8` crashes on JDK 17 classes) |
| `zipalign` | `/Users/anjan/Library/Android/sdk/build-tools/35.0.0/zipalign` | 4-byte APK alignment |
| `apksigner` | `/Users/anjan/Library/Android/sdk/build-tools/35.0.0/apksigner` | Signs & verifies v2/v3 APK |
| Android Platform JARs | `/Users/anjan/Library/Android/sdk/platforms/android-33/android.jar` (also `34`, `35`, `36`, `37.0`) | DC-1 runs Android 13 (API 33) |
| Signing Keystores | `~/.android/debug.keystore` (debug) · `/Users/anjan/Code/shade-onglass-worktree/signing/dcc.keystore` (club key, `pass:android`) | Either works; generate/use debug keystore by default for portability |
| `adb` | `/Users/anjan/Library/Android/sdk/platform-tools/adb` | Currently **0 devices attached** (no DC-1 plugged in right now) |
| `gradle` / `kotlinc` | **Not installed globally on PATH** (`~/.gradle/wrapper/dists` has cached `8.14.6`, `9.1.0`, `9.8.0` wrappers) | Gradle requires bundling a wrapper + network plugin downloads |
| `node` / `npm` / `python3` | `/opt/homebrew/bin/node` (`v26.5.0`), `/opt/homebrew/bin/npm`, `/usr/bin/python3` | Available for Web Simulator & validation scripts |
| `gh` (GitHub CLI) | `/Users/anjan/.local/bin/gh` — Active account **`12twelve12hi`** (`https`, scopes: `gist, read:org, repo, workflow`) | Verified via `gh api user` — ready to create new repo |

### 3.2 Recommended Android Build Pipeline (`daylight-shade/build.sh` Zero-Dep Pattern)
**Strongly recommended over Gradle** for this project's Android DC-1 APK:
- Zero external Maven dependencies, zero Gradle daemon overhead, works 100% offline, builds & verifies a complete APK in **~2 seconds**, and produces a crisp `<150 KB` APK with zero third-party bloat.
- Pipeline steps (proven in `/Users/anjan/Code/daylight-shade/build.sh`):
  ```bash
  BT="${ANDROID_HOME:-$HOME/Library/Android/sdk}/build-tools/35.0.0"
  JAR="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-33/android.jar"

  "$BT/aapt2" compile --dir app/res -o build/res.zip
  "$BT/aapt2" link -o build/unsigned.apk -I "$JAR" \
      --manifest app/AndroidManifest.xml --java build/gen \
      --min-sdk-version 33 --target-sdk-version 33 \
      -A app/assets \
      build/res.zip
  javac --release 11 -Xlint:-options,-deprecation -classpath "$JAR" \
      -d build/classes $(find app/src build/gen -name '*.java')
  jar cf build/classes.jar -C build/classes .
  "$BT/d8" --release --lib "$JAR" --min-api 33 --output build/dex build/classes.jar
  (cd build/dex && zip -qj ../unsigned.apk classes.dex)
  "$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
  "$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
      --out dist/solos-contextual-qs.apk build/aligned.apk
  "$BT/apksigner" verify dist/solos-contextual-qs.apk
  ```
- **Asset note:** Pass `-A app/assets` to `aapt2 link` so `spec/contextual-shortcuts.json` (copied/linked into `app/assets/contextual-shortcuts.json`) is packaged directly inside the APK and read via `context.getAssets().open(...)` using built-in `org.json.JSONObject` (part of `android.jar`, zero dependencies!).
- **Keystore fallback:** Check `~/.android/debug.keystore` first (password `android`, alias `androiddebugkey`), or auto-generate a local keystore with `keytool` if missing so `build.sh` works on any machine.

---

## 4. Battle-Tested Android Patterns from `daylight-shade` & `sol-shim`

### 4.1 Overlay Window Flags & Touch-Passthrough (`ShadeService.java` & `PeekOverlayPill.kt`)
1. **Interactive Quick Settings Panel Overlay (`ShadeService.java:176-184`):**
   - `WindowManager.LayoutParams.MATCH_PARENT × MATCH_PARENT`
   - `type = TYPE_APPLICATION_OVERLAY` (or `TYPE_ACCESSIBILITY_OVERLAY` if bound via `AccessibilityService` on Display 0)
   - `flags = FLAG_LAYOUT_IN_SCREEN | FLAG_HARDWARE_ACCELERATED`
   - `format = PixelFormat.TRANSLUCENT`, `gravity = Gravity.TOP | Gravity.START`, `lp.setFitInsetsTypes(0)` (full-bleed edge-to-edge under status bar/taskbar).
   - Focus handling (`PanelView.java:748-752`): call `setFocusableInTouchMode(true)` to capture `KEYCODE_BACK`, and only `requestFocus()` in `onLayout` when `findFocus() == null` so an open EditText (e.g. "Ask AI" prompt input) never loses IME focus.
2. **Non-Blocking / Touch-Passthrough Shim Overlay — e.g. Zoom "Light Ring" (`PeekOverlayPill.kt:55-58` + Android WindowManager):**
   - `width = MATCH_PARENT`, `height = MATCH_PARENT`
   - `type = TYPE_APPLICATION_OVERLAY` (preferred with `SYSTEM_ALERT_WINDOW`) or `TYPE_ACCESSIBILITY_OVERLAY` (from bound `AccessibilityService` Display-0 context)
   - `flags = FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS | FLAG_HARDWARE_ACCELERATED`
   - `format = PixelFormat.TRANSLUCENT`, `lp.setFitInsetsTypes(0)`
   - Because of `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`, 100% of touch, stylus, and keyboard events pass straight through the `#FFFFFF` border ring to Zoom underneath, and the IME is never disrupted.
3. **Interactive Floating Shim (e.g., Scratchpad Drawer, Timer Pill, Peek Return Pill — `PeekOverlayPill.kt:55-58, 378-388`):**
   - `width = WRAP_CONTENT`, `height = WRAP_CONTENT` (sized to pill/drawer)
   - `flags = FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL | FLAG_LAYOUT_IN_SCREEN` (drop `FLAG_NOT_FOCUSABLE` only while an input field inside a drawer is actively being typed into, then restore immediately).
4. **Top-Edge Pull-Down Catch Strip (`ShadeService.java:120-139, 289-327`):**
   - Invisible strip across top edge (`MATCH_PARENT × max(statusBarHeight, 24dp)`), `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN`, `y = statusBarHeight` on sideloads (`y = 0` with `TYPE_STATUS_BAR_SUB_PANEL = 2017` only if platform-blessed with `INTERNAL_SYSTEM_WINDOW`).
   - Uses `VelocityTracker` + `10dp` drag slop to pull panel down smoothly with finger (`setDragOffset`), settling open if `velocityY > 400 || shown > 40%`.
   - Also expose a `TileService` (`ShadeTileService.java` + translucent `PanelTrampolineActivity`) so users can launch Contextual QS from the stock Quick Settings shade in one tap.

### 4.2 Foreground App Detection (`SolShimAccessibilityService.kt` + Fallbacks)
To drive the Left-6 contextual shortcuts automatically when the user pulls down Quick Settings:
1. **Primary (Real-time, Zero-PII, `<5ms`):** Lightweight `AccessibilityService` listening ONLY to `TYPE_WINDOW_STATE_CHANGED` on `Display.DEFAULT_DISPLAY` (`SolShimAccessibilityService.kt:142-155`).
   - **CRITICAL DC-1 Latency Invariant (`SolShimAccessibilityService.kt:40-42`):** Explicitly **FORBID** `FLAG_REQUEST_TOUCH_EXPLORATION_MODE` and `FLAG_REQUEST_FILTER_KEY_EVENTS` so physical keyboard latency stays `<16ms`.
   - Ignore own package (`selfPackage`), system UI (`com.android.systemui`), and IME packages when updating `lastForegroundAppPackage` so pulling down the QS overlay does not clobber the active app (e.g. Zoom remains active while QS is open!).
   - Suspend work on `ACTION_SCREEN_OFF` for ~0% idle battery drain.
2. **Secondary Fallback (No A11y needed):** `UsageStatsManager.queryEvents(now - 60_000, now)` scanning for the most recent `UsageEvents.Event.ACTIVITY_RESUMED` (`MOVE_TO_FOREGROUND`), requiring `PACKAGE_USAGE_STATS` (`appops set <pkg> GET_USAGE_STATS allow`).
3. **Demo / Manual Override:** Allow tapping the foreground-app badge in the QS header to cycle/select any of the 8 preset apps manually — essential for testing and demos even without all 8 apps installed on a tablet.

### 4.3 DC-1 Brightness & Amber Frontlight Control (`Brightness.java`, `Warmth.java`, `decisions/2026-08-05-amber-needs-a-brightness-poke.md`)
- **Brightness (`WRITE_SETTINGS` — works on any DC-1 today):**
  - `Settings.System.SCREEN_BRIGHTNESS_MODE` → `SCREEN_BRIGHTNESS_MODE_MANUAL`
  - `Settings.System.SCREEN_BRIGHTNESS` → `1..255` (normal slider uses perceptual log curve capped at `CAP = 153`; raw `1` = backlight off; raw `2` = dead rung → coerce to `3`).
  - **Light Ring Boost:** When Zoom's **Light Ring** shim activates with brightness boost enabled, save the user's prior `(SCREEN_BRIGHTNESS_MODE, SCREEN_BRIGHTNESS)` and temporarily boost `SCREEN_BRIGHTNESS` to `255` (or configured level) AND optionally set `WindowManager.LayoutParams.screenBrightness = 1.0f` on the Light Ring overlay window (note: per-window `screenBrightness` works even WITHOUT `WRITE_SETTINGS`!), cleanly restoring on toggle-off / service destroy.
- **Amber Warmth (`screen_brightness_amber_rate`):**
  - Hardware key: `Settings.System "screen_brightness_amber_rate"` in range `256` (paper white) to `511` (full amber). **Never write below 256** (MTK sentinel).
  - **Passive Side-Channel Discovery:** Writing `screen_brightness_amber_rate` alone does NOT move the LED driver; LightsService only re-reads it on a *different* `SCREEN_BRIGHTNESS` write (`pokeBacklight`: nudge `b → b-1 → b`, or `b → b+1 → b` when `b ≤ 3`).
  - **Permission Reality:** Writing custom `Settings.System` keys requires `FLAG_SYSTEM` residency (`/system_ext/app/`), not `pm grant`. On standard sideloads, gracefully show the warmth slider state / honest status or apply a subtle non-destructive preview indicator while keeping brightness and per-window Light Ring boost 100% functional.

### 4.4 Permissions & Zero-Tap ADB Provisioning (`daylight-shade/tools/grant-access.sh`)
Provide a `tools/grant-access.sh` script for instant DC-1 testing over ADB (no root needed):
- `appops set <pkg> SYSTEM_ALERT_WINDOW allow` (overlay windows: QS panel + Light Ring + shims)
- `appops set <pkg> WRITE_SETTINGS allow` (brightness + rotation lock)
- `appops set <pkg> GET_USAGE_STATS allow` (fallback foreground app detection)
- `cmd notification allow_dnd <pkg>` (Do Not Disturb toggle)
- `pm grant <pkg> android.permission.POST_NOTIFICATIONS` (foreground service channel)
- `pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS` (Dark Mode flip via `ui_night_mode` + momentary car-mode nudge)
- Optional: append AccessibilityService to `settings put secure enabled_accessibility_services` (merging with existing colon-delimited entries, never clobbering!).
