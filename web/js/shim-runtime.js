/**
 * Sol:OS Executable ShimRuntime (Web LivePaper Simulator — Wave 2)
 * Renders & executes all 7 declarative shim primitives inside `#dc1-shim-layer`:
 *   light_ring (Arch Safe-Zone Cutout + edgeMultipliers + 300ms rotary ramp + pure #FFFFFF)
 *   overlay_bar (top_pill / bottom_pill clean stacking + live 1s timers)
 *   floating_drawer (interactive paper sheet + real stylus sketch canvas when allowDraw=true)
 *   focus_mask (auto WCAG contrast ink, peripheral_edges, Anki Tap-to-Reveal, Email Thread Focus)
 *   quick_action | automation | ink_checklist_modal
 */
(function () {
  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function formatMMSS(totalSec) {
    const s = Math.max(0, Math.floor(totalSec));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${String(m).padStart(2, '0')}:${String(r).padStart(2, '0')}`;
  }

  function isDarkHex(hex) {
    const m = String(hex || '').trim().match(/^#([0-9a-fA-F]{6})$/);
    if (!m) return false;
    const r = parseInt(m[1].slice(0, 2), 16);
    const g = parseInt(m[1].slice(2, 4), 16);
    const b = parseInt(m[1].slice(4, 6), 16);
    return (0.2126 * r + 0.7152 * g + 0.0722 * b) < 128;
  }

  function createShimRuntime(layerEl, api) {
    let rulerYPercent = 36;
    let activeInkTileId = null;
    let tickInterval = null;
    let barTimerState = {};
    let rampedRingIds = new Set();

    function getLightRingMetrics() {
      const state = api.getState();
      const rings = Object.values(state.activeShims).filter(
        (s) => s.tile && s.tile.shim && s.tile.shim.type === 'light_ring'
      );
      if (rings.length === 0) {
        return { active: false, thicknessDp: 0, brightness: 0, boostBrightness: false, luxBoost: 0 };
      }
      const r = rings[rings.length - 1];
      const cfg = r.config || {};
      const thicknessDp = Number(cfg.thicknessDp) || 36;
      const mult = cfg.edgeMultipliers || { top: 1.25, right: 1.0, bottom: 0.25, left: 1.0 };
      const effectiveWidth = thicknessDp * ((mult.top + mult.left + mult.right + mult.bottom) / 4);
      const boostBrightness = cfg.boostBrightness !== false;
      const targetBrightness = cfg.targetBrightness != null ? Number(cfg.targetBrightness) : 1.0;
      const opacity = cfg.opacity != null ? Number(cfg.opacity) : 1.0;
      const areaFactor = Math.min(1.0, Math.max(0.15, (effectiveWidth - 10) / 70));
      const luxBoost = Math.round((44 + areaFactor * 82) * targetBrightness * opacity);
      return {
        active: true,
        tileId: r.tileId,
        thicknessDp,
        edgeMultipliers: mult,
        archCutoutDp: Number(cfg.archCutoutDp ?? 0),
        brightness: targetBrightness,
        boostBrightness,
        opacity,
        featherDp: Number(cfg.innerFeatherDp ?? cfg.featherDp ?? 8),
        innerCornerRadiusDp: Number(cfg.innerCornerRadiusDp) || 24,
        amberRateTarget: Number(cfg.amberRateTarget) || 256,
        luxBoost
      };
    }

    function syncInkChecklistModal(state) {
      const inkEntry = Object.values(state.activeShims).find(
        (s) => s.tile && s.tile.shim && s.tile.shim.type === 'ink_checklist_modal'
      );
      if (inkEntry && activeInkTileId !== inkEntry.tileId) {
        activeInkTileId = inkEntry.tileId;
        if (window.SolOSInkChecklist && typeof window.SolOSInkChecklist.open === 'function') {
          api.setShadeOpen(false);
          window.SolOSInkChecklist.open(api, {
            tile: inkEntry.tile,
            onDismiss: () => {
              const tid = activeInkTileId;
              activeInkTileId = null;
              if (tid && api.isShimActive(tid)) {
                api.setShimActive(tid, false, inkEntry.appId);
              }
            }
          });
        } else {
          api.showToast('Ink Checklist modal loading...');
        }
      } else if (!inkEntry && activeInkTileId) {
        activeInkTileId = null;
        if (window.SolOSInkChecklist && typeof window.SolOSInkChecklist.close === 'function' && window.SolOSInkChecklist.isOpen?.()) {
          window.SolOSInkChecklist.close();
        }
      }
    }

    function renderLightRing(entry) {
      const cfg = entry.config || {};
      const state = api.getState();
      const rect = layerEl.getBoundingClientRect();
      const w = Math.max(300, rect.width || 440);
      // Starts cleanly below the 30px status bar so Quick Settings pill is ALWAYS visible & clickable
      const topOffset = 30;
      const h = Math.max(370, (rect.height || 588) - topOffset);
      const scale = w / 460;

      const baseDp = Number(cfg.thicknessDp) || 36;
      const mult = cfg.edgeMultipliers || (
        state.activeAppId === 'zoom'
          ? { top: 1.25, right: 1.0, bottom: 0.25, left: 1.0 }
          : { top: 1.0, right: 1.0, bottom: 1.0, left: 1.0 }
      );

      // Compute per-edge thicknesses (clamped safely so inner viewport stays spacious)
      const tTop = Math.max(8, Math.min(h * 0.24, baseDp * (mult.top ?? 1.0) * scale));
      const tLeft = Math.max(8, Math.min(w * 0.22, baseDp * (mult.left ?? 1.0) * scale));
      const tRight = Math.max(8, Math.min(w * 0.22, baseDp * (mult.right ?? 1.0) * scale));
      const archCutoutPx = Math.max(0, Number(cfg.archCutoutDp ?? (state.activeAppId === 'zoom' ? 68 : 0)) * scale);
      // In Arch / Safe-Zone Cutout mode (Zoom call controls), keep bottom lip ultra-slim (6–12px) or cutout around controls
      const rawBottom = baseDp * (mult.bottom ?? 1.0) * scale;
      const tBottom = archCutoutPx > 0
        ? Math.min(rawBottom, 10)
        : Math.max(8, Math.min(h * 0.22, rawBottom));

      const r = Math.max(6, Math.min(44, (Number(cfg.innerCornerRadiusDp) || 24) * scale));
      const opacity = cfg.opacity != null ? Number(cfg.opacity) : 1.0;
      const feather = Math.max(0, Number(cfg.innerFeatherDp ?? cfg.featherDp ?? 8) * scale);

      // STRICT 8-bit grayscale pixel plane: ALWAYS pure #FFFFFF (warmth is strictly on frontlight layer!)
      const fill = '#FFFFFF';

      const ix = tLeft;
      const iy = tTop;
      const iw = Math.max(40, w - tLeft - tRight);
      const ih = Math.max(40, h - tTop - tBottom - (archCutoutPx > 0 ? archCutoutPx : 0));
      const cr = Math.min(r, iw / 2, ih / 2);

      // Outer perimeter stops cleanly above Zoom's bottom control bar when archCutoutPx > 0 (leaving Mute/Cam/Leave 100% legible!)
      const outerH = archCutoutPx > 0 ? Math.max(ih + tTop + 8, h - archCutoutPx) : h;
      const outerPath = `M 0 0 H ${w} V ${outerH} H 0 Z`;
      const innerPath =
        `M ${ix + cr} ${iy}` +
        ` H ${ix + iw - cr}` +
        ` A ${cr} ${cr} 0 0 1 ${ix + iw} ${iy + cr}` +
        ` V ${iy + ih - cr}` +
        ` A ${cr} ${cr} 0 0 1 ${ix + iw - cr} ${iy + ih}` +
        ` H ${ix + cr}` +
        ` A ${cr} ${cr} 0 0 1 ${ix} ${iy + ih - cr}` +
        ` V ${iy + cr}` +
        ` A ${cr} ${cr} 0 0 1 ${ix + cr} ${iy} Z`;

      const featherStroke = feather > 1
        ? `<rect x="${ix}" y="${iy}" width="${iw}" height="${ih}" rx="${cr}" fill="none" stroke="#FFFFFF" stroke-opacity="0.42" stroke-width="${feather * 1.4}" filter="url(#sol-ring-blur)"/>`
        : '';

      const alreadyRamped = rampedRingIds.has(entry.tileId);

      return `
        <div class="shim-light-ring ${alreadyRamped ? 'is-ramped' : ''}" data-shim-id="${esc(entry.tileId)}" data-target-opacity="${opacity}" style="top:${topOffset}px;height:${h}px;--ring-opacity:${opacity};">
          <svg viewBox="0 0 ${w} ${h}" preserveAspectRatio="none" aria-hidden="true">
            <defs>
              <filter id="sol-ring-blur" x="-10%" y="-10%" width="120%" height="120%">
                <feGaussianBlur stdDeviation="${Math.max(1, feather * 0.45)}"/>
              </filter>
            </defs>
            ${featherStroke}
            <path d="${outerPath} ${innerPath}" fill="${fill}" fill-rule="evenodd"/>
            <rect x="${ix}" y="${iy}" width="${iw}" height="${ih}" rx="${cr}" fill="none" stroke="rgba(0,0,0,0.12)" stroke-width="1"/>
          </svg>
        </div>
      `;
    }

    function renderOverlayBar(entry, stackIndex, isBottom) {
      const cfg = entry.config || {};
      const posClass = isBottom ? 'pos-bottom_bar' : 'pos-top_pill';
      const offsetPx = isBottom ? (16 + stackIndex * 42) : (40 + stackIndex * 42);
      const offsetStyle = isBottom ? `bottom:${offsetPx}px;` : `top:${offsetPx}px;`;
      const mode = cfg.mode || 'pomodoro';

      if (!barTimerState[entry.tileId]) {
        barTimerState[entry.tileId] = { elapsedSec: 0, paused: false };
      }
      const ts = barTimerState[entry.tileId];
      const durSec = (Number(cfg.durationMinutes) || 15) * 60;
      const remaining = Math.max(0, durSec - ts.elapsedSec);
      const prefix = cfg.labelPrefix || entry.tile.label;

      if (mode === 'podcast_controls') {
        const sp = api.getState().appData.spotify;
        return `
          <div class="shim-overlay-bar ${posClass}" style="${offsetStyle}" data-bar-id="${esc(entry.tileId)}">
            <button class="shim-bar-btn" data-bar-action="skip-back">-${cfg.skipBackSeconds || 15}s</button>
            <button class="shim-bar-btn" data-bar-action="toggle-play">${sp.playing ? 'Pause' : 'Play'}</button>
            <button class="shim-bar-btn" data-bar-action="skip-fwd">+${cfg.skipForwardSeconds || 30}s</button>
            <span class="shim-bar-time">${formatMMSS(sp.positionSec)}</span>
            <button class="shim-bar-btn" data-bar-action="close" title="Dismiss">✕</button>
          </div>
        `;
      }

      if (mode === 'daily_goal') {
        const anki = api.getState().appData.anki;
        return `
          <div class="shim-overlay-bar ${posClass}" style="${offsetStyle}" data-bar-id="${esc(entry.tileId)}">
            <span class="shim-bar-dot"></span>
            <span>Daily Goal</span>
            <span class="shim-bar-time">${anki.done}/${anki.target} cards</span>
            <button class="shim-bar-btn" data-bar-action="close">✕</button>
          </div>
        `;
      }

      let readout = formatMMSS(remaining);
      if (mode === 'call_timer') {
        readout = `${formatMMSS(ts.elapsedSec + 18 * 60)} · -${formatMMSS(remaining)}`;
      } else if (mode === 'reading_pacer') {
        readout = `${cfg.targetWpm || 260} WPM · ${formatMMSS(remaining)}`;
      } else if (mode === 'card_pace') {
        const cardSec = ts.elapsedSec % (Number(cfg.targetSecondsPerCard) || 8);
        readout = `${cardSec}s/${cfg.targetSecondsPerCard || 8}s · ${formatMMSS(remaining)}`;
      }

      return `
        <div class="shim-overlay-bar ${posClass}" style="${offsetStyle}" data-bar-id="${esc(entry.tileId)}">
          <span class="shim-bar-dot" style="${ts.paused ? 'opacity:0.35;' : ''}"></span>
          <span>${esc(prefix)}</span>
          <span class="shim-bar-time" data-bar-clock="${esc(entry.tileId)}">${readout}</span>
          ${cfg.showControls !== false ? `
            <button class="shim-bar-btn" data-bar-action="pause">${ts.paused ? 'Resume' : 'Pause'}</button>
            <button class="shim-bar-btn" data-bar-action="close" title="Dismiss">✕</button>
          ` : ''}
        </div>
      `;
    }

    function renderFocusMask(entry) {
      const cfg = entry.config || {};
      const state = api.getState();
      const kind = cfg.maskKind || 'dim_veil';
      const region = cfg.maskRegion || 'full';
      const opacity = cfg.opacity != null ? cfg.opacity : 0.6;
      const color = cfg.color || '#1A1A1A';
      const darkBg = isDarkHex(color);
      // Automatic WCAG AAA (>=12:1) foreground ink based on mask luminance!
      const fgInk = darkBg ? '#FFFFFF' : '#000000';
      const fgSub = darkBg ? '#D9D9D9' : '#343434';
      const btnBg = darkBg ? '#FFFFFF' : '#1A1A1A';
      const btnFg = darkBg ? '#000000' : '#FFFFFF';

      if (kind === 'reading_ruler') {
        const winH = Math.max(48, Math.min(200, Number(cfg.windowHeightDp) || 96));
        const topPct = Math.max(5, Math.min(75, rulerYPercent));
        return `
          <div class="shim-reading-ruler" data-mask-id="${esc(entry.tileId)}">
            <div class="shim-ruler-top" style="top:0;height:${topPct}%;opacity:${Math.min(0.85, opacity * 2.2)}"></div>
            <div class="shim-ruler-window" style="top:${topPct}%;height:${winH}px;">
              <div class="shim-ruler-handle" data-ruler-drag="1">⇅ RULER</div>
            </div>
            <div class="shim-ruler-bottom" style="top:calc(${topPct}% + ${winH}px);bottom:0;opacity:${Math.min(0.85, opacity * 2.2)}"></div>
          </div>
        `;
      }

      if (region === 'bottom_right_pip' || kind === 'hide_self_view') {
        return `
          <div class="shim-focus-mask shim-mask-pip" style="background:${color};opacity:${opacity};color:${fgInk};pointer-events:none;">
            ${api.icon('eye_off', 22)}
            <span>${esc(cfg.headline || 'Self-View Masked')}</span>
          </div>
        `;
      }

      if (kind === 'answer_reveal_mask') {
        return `
          <div class="shim-focus-mask shim-mask-bottom-half" style="background:${color};opacity:${opacity};height:46%;color:${fgInk};pointer-events:none;">
            <strong style="font-family:var(--font-display);font-size:15px;color:${fgInk};">${esc(cfg.headline || 'Recall Answer Before Revealing')}</strong>
            <button class="shim-focus-dismiss" style="background:${btnBg};color:${btnFg};pointer-events:auto;" data-anki-reveal="${esc(entry.tileId)}">Tap to Reveal Answer</button>
          </div>
        `;
      }

      if (region === 'bottom_half' || region === 'bottom_third') {
        const hPct = region === 'bottom_third' ? 32 : 48;
        return `
          <div class="shim-focus-mask shim-mask-bottom-half" style="background:${color};opacity:${opacity};height:${hPct}%;border-top-color:${fgInk};color:${fgInk};pointer-events:none;">
            <strong style="font-family:var(--font-display);font-size:15px;color:${fgInk};">${esc(cfg.headline || 'Focus Blinder Active')}</strong>
            <span style="font-family:var(--font-mono);font-size:10px;color:${fgSub};">Protected zone · Toggle off in Quick Settings</span>
          </div>
        `;
      }

      if (region === 'top_and_bottom_chrome') {
        // On Email Thread Focus, mask the inbox list header cleanly while keeping the email body 100% readable!
        if (state.activeAppId === 'email') {
          return `
            <div class="shim-focus-mask" style="top:30px;left:0;right:0;height:210px;background:${color};opacity:${opacity};border-bottom:1.5px solid ${fgInk};display:flex;align-items:flex-end;justify-content:space-between;padding:10px 16px;color:${fgInk};pointer-events:none;">
              <span style="font-family:var(--font-mono);font-size:10px;color:${fgSub};">THREAD FOCUS · INBOX LIST VEILED</span>
              <button class="shim-bar-btn" style="pointer-events:auto;" data-mask-dismiss="${esc(entry.tileId)}">Show Inbox</button>
            </div>
          `;
        }
        return `
          <div class="shim-focus-mask shim-mask-chrome-top" style="background:${color};opacity:${opacity};pointer-events:none;"></div>
          <div class="shim-focus-mask shim-mask-chrome-bottom" style="background:${color};opacity:${opacity};pointer-events:none;"></div>
        `;
      }

      if (region === 'peripheral_edges' || region === 'peripheral_dim' || region === 'peripheral_vignette') {
        const alpha = Math.min(0.82, opacity);
        return `<div class="shim-focus-mask shim-mask-vignette" style="box-shadow:inset 0 0 64px 30px rgba(0,0,0,${alpha});pointer-events:none;"></div>`;
      }

      if (kind === 'privacy_curtain') {
        return `
          <div class="shim-focus-mask full privacy-card" style="background:${color};opacity:${opacity};color:${fgInk};pointer-events:auto;">
            ${api.icon('shield', 34)}
            <div class="shim-focus-mask-title" style="color:${fgInk};">${esc(cfg.headline || 'Privacy Guard Active')}</div>
            <div class="shim-focus-mask-sub" style="color:${fgSub};">${esc(cfg.subtext || 'Tap below to return to the active app.')}</div>
            <button class="shim-focus-dismiss" style="background:${btnBg};color:${btnFg};" data-mask-dismiss="${esc(entry.tileId)}">Return to Call</button>
          </div>
        `;
      }

      return `<div class="shim-focus-mask full" style="background:${color};opacity:${opacity};pointer-events:none;"></div>`;
    }

    function renderFloatingDrawer(entry) {
      const cfg = entry.config || {};
      const key = cfg.persistKey || `notes_${entry.tileId}`;
      const notes = api.getDrawerNotes(key);
      const presets = Array.isArray(cfg.presets) ? cfg.presets : [];
      const allowDraw = Boolean(cfg.allowDraw || cfg.allowStylusInk);

      return `
        <div class="shim-floating-drawer" data-drawer-id="${esc(entry.tileId)}" data-persist-key="${esc(key)}">
          <div class="shim-drawer-head">
            <div class="shim-drawer-title">
              ${api.icon(entry.tile.icon || 'note_pad', 16)}
              <span>${esc(cfg.title || entry.tile.label)}</span>
            </div>
            <div style="display:flex;gap:6px;">
              ${allowDraw ? '<button class="shim-bar-btn" data-drawer-clear-canvas="1">Clear Ink</button>' : ''}
              <button class="shim-bar-btn" data-drawer-close="${esc(entry.tileId)}">Done</button>
            </div>
          </div>
          ${allowDraw ? `
            <div class="shim-drawer-canvas-wrap">
              <canvas class="shim-drawer-canvas" data-drawer-canvas="1" width="420" height="128" aria-label="Active recall stylus scratchpad"></canvas>
              <span class="shim-drawer-canvas-hint">Sketch equations, Kanji, or recall notes</span>
            </div>
          ` : ''}
          ${presets.length ? `
            <div class="shim-drawer-presets">
              ${presets.map((p) => `<button class="shim-preset-chip" data-drawer-preset="${esc(p)}">${esc(p)}</button>`).join('')}
            </div>
          ` : ''}
          <form class="shim-drawer-input-row" data-drawer-form="${esc(entry.tileId)}">
            <input class="shim-drawer-input" type="text" placeholder="${esc(cfg.placeholder || 'Type a note or quick entry...')}" autocomplete="off"/>
            <button class="shim-drawer-submit" type="submit">Save</button>
          </form>
          ${notes.length ? `
            <div class="shim-drawer-notes">
              ${notes.slice(0, 5).map((n) => `<div class="shim-drawer-note">${esc(n)}</div>`).join('')}
            </div>
          ` : ''}
        </div>
      `;
    }

    function render() {
      const state = api.getState();
      syncInkChecklistModal(state);

      const entries = Object.values(state.activeShims);
      const html = [];

      // Track active ring IDs so removed rings ramp cleanly on next activation
      const currentRingIds = new Set(entries.filter((e) => e.tile?.shim?.type === 'light_ring').map((e) => e.tileId));
      for (const oldId of [...rampedRingIds]) {
        if (!currentRingIds.has(oldId)) rampedRingIds.delete(oldId);
      }

      for (const e of entries) {
        if (e.tile?.shim?.type === 'focus_mask') html.push(renderFocusMask(e));
      }

      // Stack top_pill and bottom_pill / bottom_bar cleanly without overlapping
      let topBarIdx = 0;
      let bottomBarIdx = 0;
      for (const e of entries) {
        if (e.tile?.shim?.type === 'overlay_bar') {
          const pos = e.config?.position || 'top_pill';
          const isBottom = pos === 'bottom_bar' || pos === 'bottom_pill';
          html.push(renderOverlayBar(e, isBottom ? bottomBarIdx++ : topBarIdx++, isBottom));
        }
      }

      for (const e of entries) {
        if (e.tile?.shim?.type === 'floating_drawer') html.push(renderFloatingDrawer(e));
      }
      for (const e of entries) {
        if (e.tile?.shim?.type === 'light_ring') html.push(renderLightRing(e));
      }

      layerEl.innerHTML = html.join('');

      // Trigger smooth 300ms rotary-dimmer optical ramp on newly mounted Light Ring!
      const newRings = layerEl.querySelectorAll('.shim-light-ring:not(.is-ramped)');
      if (newRings.length) {
        requestAnimationFrame(() => {
          requestAnimationFrame(() => {
            newRings.forEach((el) => {
              el.classList.add('is-ramped');
              const sid = el.getAttribute('data-shim-id');
              if (sid) rampedRingIds.add(sid);
            });
          });
        });
      }

      const deviceEl = document.querySelector('.dc1-device');
      const ringMetrics = getLightRingMetrics();
      if (deviceEl) deviceEl.classList.toggle('has-light-ring', ringMetrics.active);

      bindLayerInteractions();
    }

    function bindLayerInteractions() {
      // Bar buttons
      layerEl.querySelectorAll('[data-bar-action]').forEach((btn) => {
        btn.addEventListener('click', (e) => {
          e.stopPropagation();
          const bar = btn.closest('[data-bar-id]');
          const id = bar && bar.getAttribute('data-bar-id');
          const action = btn.getAttribute('data-bar-action');
          if (!id) return;
          if (action === 'close') {
            const entry = api.getState().activeShims[id];
            api.setShimActive(entry?.parentTileId || id, false);
          } else if (action === 'pause') {
            if (barTimerState[id]) {
              barTimerState[id].paused = !barTimerState[id].paused;
              render();
            }
          } else if (action === 'skip-back') {
            api.updateAppData('spotify', (sp) => { sp.positionSec = Math.max(0, sp.positionSec - 15); });
          } else if (action === 'skip-fwd') {
            api.updateAppData('spotify', (sp) => { sp.positionSec = Math.min(sp.durationSec, sp.positionSec + 30); });
          } else if (action === 'toggle-play') {
            api.updateAppData('spotify', (sp) => { sp.playing = !sp.playing; });
          }
        });
      });

      // Mask dismiss & Anki Tap-to-Reveal
      layerEl.querySelectorAll('[data-mask-dismiss]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setShimActive(btn.getAttribute('data-mask-dismiss'), false);
        });
      });
      layerEl.querySelectorAll('[data-anki-reveal]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setShimActive(btn.getAttribute('data-anki-reveal'), false);
          api.updateAppData('anki', (an) => { an.flipped = true; });
        });
      });

      // Draggable Reading Ruler (smooth 120Hz vertical drag)
      const rulerHandle = layerEl.querySelector('[data-ruler-drag]');
      if (rulerHandle) {
        rulerHandle.addEventListener('pointerdown', (e) => {
          e.preventDefault();
          rulerHandle.setPointerCapture(e.pointerId);
          const rect = layerEl.getBoundingClientRect();
          const onMove = (ev) => {
            const pct = ((ev.clientY - rect.top - 30) / Math.max(100, rect.height - 30)) * 100 - 8;
            rulerYPercent = Math.max(4, Math.min(72, pct));
            const topEl = layerEl.querySelector('.shim-ruler-top');
            const winEl = layerEl.querySelector('.shim-ruler-window');
            const botEl = layerEl.querySelector('.shim-ruler-bottom');
            if (topEl && winEl && botEl) {
              const winH = winEl.style.height || '96px';
              topEl.style.height = `${rulerYPercent}%`;
              winEl.style.top = `${rulerYPercent}%`;
              botEl.style.top = `calc(${rulerYPercent}% + ${winH})`;
            }
          };
          const onUp = () => {
            rulerHandle.removeEventListener('pointermove', onMove);
            rulerHandle.removeEventListener('pointerup', onUp);
          };
          rulerHandle.addEventListener('pointermove', onMove);
          rulerHandle.addEventListener('pointerup', onUp);
        });
      }

      // Floating Drawer sketch canvas (Anki Recall Pad allowDraw=true!)
      const canvas = layerEl.querySelector('[data-drawer-canvas]');
      if (canvas) {
        const ctx = canvas.getContext('2d');
        ctx.strokeStyle = '#1A1A1A';
        ctx.lineCap = 'round';
        ctx.lineJoin = 'round';
        let drawing = false;
        let lastPt = null;
        const getPt = (e) => {
          const r = canvas.getBoundingClientRect();
          return { x: ((e.clientX - r.left) / r.width) * canvas.width, y: ((e.clientY - r.top) / r.height) * canvas.height };
        };
        canvas.addEventListener('pointerdown', (e) => {
          e.preventDefault();
          canvas.setPointerCapture(e.pointerId);
          drawing = true;
          lastPt = getPt(e);
          const hint = canvas.parentElement?.querySelector('.shim-drawer-canvas-hint');
          if (hint) hint.style.display = 'none';
        });
        canvas.addEventListener('pointermove', (e) => {
          if (!drawing || !lastPt) return;
          const pt = getPt(e);
          ctx.lineWidth = Math.max(1.6, (e.pressure || 0.5) * 4.2);
          ctx.beginPath();
          ctx.moveTo(lastPt.x, lastPt.y);
          ctx.lineTo(pt.x, pt.y);
          ctx.stroke();
          lastPt = pt;
        });
        const stopDraw = () => { drawing = false; lastPt = null; };
        canvas.addEventListener('pointerup', stopDraw);
        canvas.addEventListener('pointercancel', stopDraw);

        const clearCanvas = () => {
          ctx.clearRect(0, 0, canvas.width, canvas.height);
          const hint = canvas.parentElement?.querySelector('.shim-drawer-canvas-hint');
          if (hint) hint.style.display = '';
          api.showToast('Recall scratchpad cleared');
        };
        const clearBtn = layerEl.querySelector('[data-drawer-clear-canvas]');
        if (clearBtn) clearBtn.addEventListener('click', clearCanvas);
        canvas._clearPad = clearCanvas;
      }

      // Floating Drawer controls
      layerEl.querySelectorAll('[data-drawer-close]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setShimActive(btn.getAttribute('data-drawer-close'), false);
        });
      });

      layerEl.querySelectorAll('[data-drawer-preset]').forEach((chip) => {
        chip.addEventListener('click', () => {
          const drawer = chip.closest('[data-drawer-id]');
          const val = chip.getAttribute('data-drawer-preset') || '';
          // Intercept "Clear pad" so it clears the sketch canvas instead of saving literal text!
          if (/^clear\s*pad$/i.test(val.trim())) {
            const c = drawer && drawer.querySelector('[data-drawer-canvas]');
            if (c && c._clearPad) c._clearPad();
            else api.showToast('Scratchpad cleared');
            return;
          }
          if (/^mark\s*as\s*hard$/i.test(val.trim()) && api.getState().activeAppId === 'anki') {
            api.updateAppData('anki', (an) => { an.flipped = false; an.cardIndex += 1; });
            api.showToast('Card marked Hard — queued for sooner review');
            return;
          }
          const input = drawer && drawer.querySelector('.shim-drawer-input');
          if (input) {
            if (val.endsWith(' ')) {
              input.value = val;
              input.focus();
            } else {
              const key = drawer.getAttribute('data-persist-key');
              api.addDrawerNote(key, val);
              api.showToast('Saved preset entry');
            }
          }
        });
      });

      layerEl.querySelectorAll('[data-drawer-form]').forEach((form) => {
        form.addEventListener('submit', (e) => {
          e.preventDefault();
          const drawer = form.closest('[data-drawer-id]');
          const key = drawer.getAttribute('data-persist-key');
          const input = form.querySelector('.shim-drawer-input');
          if (input && input.value.trim()) {
            api.addDrawerNote(key, input.value.trim());
            input.value = '';
            api.showToast('Saved to active app');
          }
        });
      });
    }

    // 1s live timer tick for overlay_bar pills + Spotify playback progression
    tickInterval = setInterval(() => {
      const state = api.getState();
      for (const e of Object.values(state.activeShims)) {
        if (e.tile?.shim?.type === 'overlay_bar') {
          const ts = barTimerState[e.tileId];
          if (ts && !ts.paused) {
            ts.elapsedSec += 1;
            const clockEl = layerEl.querySelector(`[data-bar-clock="${CSS.escape(e.tileId)}"]`);
            if (clockEl) {
              const cfg = e.config || {};
              const durSec = (Number(cfg.durationMinutes) || 15) * 60;
              const rem = Math.max(0, durSec - ts.elapsedSec);
              if (cfg.mode === 'call_timer') {
                clockEl.textContent = `${formatMMSS(ts.elapsedSec + 18 * 60)} · -${formatMMSS(rem)}`;
              } else if (cfg.mode === 'reading_pacer') {
                clockEl.textContent = `${cfg.targetWpm || 260} WPM · ${formatMMSS(rem)}`;
              } else if (cfg.mode === 'card_pace') {
                const c = ts.elapsedSec % (Number(cfg.targetSecondsPerCard) || 8);
                clockEl.textContent = `${c}s/${cfg.targetSecondsPerCard || 8}s · ${formatMMSS(rem)}`;
              } else {
                clockEl.textContent = formatMMSS(rem);
              }
            }
          }
        }
      }
      // Fixed: Always advance Spotify playback when playing (even when Sleep Timer / HUD bar is active!)
      if (state.activeAppId === 'spotify' && state.appData.spotify.playing) {
        state.appData.spotify.positionSec = (state.appData.spotify.positionSec + 1) % state.appData.spotify.durationSec;
        const posEl = document.querySelector('[data-sp-pos]');
        const fillEl = document.querySelector('[data-sp-fill]');
        if (posEl) posEl.textContent = formatMMSS(state.appData.spotify.positionSec);
        if (fillEl) fillEl.style.width = `${Math.min(100, Math.round((state.appData.spotify.positionSec / state.appData.spotify.durationSec) * 100))}%`;
      }
    }, 1000);

    window.addEventListener('resize', () => {
      if (getLightRingMetrics().active) render();
    });

    api.subscribe((_, changeType) => {
      if (['shims', 'shimConfig', 'app', 'appData', 'ready'].includes(changeType)) {
        render();
      }
    });

    return {
      render,
      getLightRingMetrics,
      destroy() {
        if (tickInterval) clearInterval(tickInterval);
      }
    };
  }

  window.SolOSShimRuntime = {
    create: createShimRuntime
  };
})();
