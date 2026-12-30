/**
 * Sol:OS Executable ShimRuntime (Web LivePaper Simulator — Wave 3 Universal App I/O)
 * Renders & executes all declarative shim primitives inside `#dc1-shim-layer`:
 *   - Classic/Optical: light_ring, overlay_bar, floating_drawer, focus_mask, ink_checklist_modal
 *   - Pillar 1 (INPUT): voice_commander, spatial_lasso (delegated to window.SolOSIOInput)
 *   - Pillar 2 (VIEW):  view_transform (delegated to window.SolOSIOView + built-in Word Redline Diff Lens!)
 *   - Pillar 3 (APPLET): micro_applet (delegated to window.SolOSIOApplet)
 *   - Pillar 4 (PIPE):  cross_app_pipe (delegated to window.SolOSIOOutput)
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

  function safeHexColor(hex, fallback) {
    const s = String(hex || '').trim();
    return /^#[0-9a-fA-F]{6}$/.test(s) ? s : (fallback || '#1A1A1A');
  }

  function safeNum(val, fallback, min, max) {
    const n = Number(val);
    const base = Number.isFinite(n) ? n : fallback;
    if (min != null && base < min) return min;
    if (max != null && base > max) return max;
    return base;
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

    // Dedicated core child so SolOSIOView & SolOSIOApplet sibling hosts inside layerEl are never wiped!
    function ensureCoreHost() {
      let core = layerEl.querySelector('[data-shim-core-host="1"]');
      if (!core) {
        core = document.createElement('div');
        core.className = 'dc1-shim-core-layer';
        core.setAttribute('data-shim-core-host', '1');
        core.style.cssText = 'position:absolute;inset:0;pointer-events:none;';
        layerEl.prepend(core);
      }
      return core;
    }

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
      const topOffset = 30;
      const h = Math.max(370, (rect.height || 588) - topOffset);
      const scale = w / 460;

      const baseDp = Number(cfg.thicknessDp) || 36;
      const mult = cfg.edgeMultipliers || (
        state.activeAppId === 'zoom'
          ? { top: 1.25, right: 1.0, bottom: 0.25, left: 1.0 }
          : { top: 1.0, right: 1.0, bottom: 1.0, left: 1.0 }
      );

      const tTop = Math.max(8, Math.min(h * 0.24, baseDp * (mult.top ?? 1.0) * scale));
      const tLeft = Math.max(8, Math.min(w * 0.22, baseDp * (mult.left ?? 1.0) * scale));
      const tRight = Math.max(8, Math.min(w * 0.22, baseDp * (mult.right ?? 1.0) * scale));
      const archCutoutPx = Math.max(0, Number(cfg.archCutoutDp ?? (state.activeAppId === 'zoom' ? 68 : 0)) * scale);
      const rawBottom = baseDp * (mult.bottom ?? 1.0) * scale;
      const tBottom = archCutoutPx > 0
        ? Math.min(rawBottom, 10)
        : Math.max(8, Math.min(h * 0.22, rawBottom));

      const r = Math.max(6, Math.min(44, (Number(cfg.innerCornerRadiusDp) || 24) * scale));
      const opacity = cfg.opacity != null ? Number(cfg.opacity) : 1.0;
      const feather = Math.max(0, Number(cfg.innerFeatherDp ?? cfg.featherDp ?? 8) * scale);
      const fill = '#FFFFFF';

      const ix = tLeft;
      const iy = tTop;
      const iw = Math.max(40, w - tLeft - tRight);
      const ih = Math.max(40, h - tTop - tBottom - (archCutoutPx > 0 ? archCutoutPx : 0));
      const cr = Math.min(r, iw / 2, ih / 2);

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
        const skipBack = Math.round(safeNum(cfg.skipBackSeconds, 15, 1, 300));
        const skipFwd = Math.round(safeNum(cfg.skipForwardSeconds, 30, 1, 300));
        return `
          <div class="shim-overlay-bar ${posClass}" style="${offsetStyle}" data-bar-id="${esc(entry.tileId)}">
            <button class="shim-bar-btn" data-bar-action="skip-back">-${skipBack}s</button>
            <button class="shim-bar-btn" data-bar-action="toggle-play">${sp.playing ? 'Pause' : 'Play'}</button>
            <button class="shim-bar-btn" data-bar-action="skip-fwd">+${skipFwd}s</button>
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
        const wpm = Math.round(safeNum(cfg.targetWpm, 260, 60, 1200));
        readout = `${wpm} WPM · ${formatMMSS(remaining)}`;
      } else if (mode === 'card_pace') {
        const spc = Math.round(safeNum(cfg.targetSecondsPerCard, 8, 1, 180));
        const cardSec = ts.elapsedSec % spc;
        readout = `${cardSec}s/${spc}s · ${formatMMSS(remaining)}`;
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
      const opacity = safeNum(cfg.opacity, 0.6, 0.05, 1.0);
      const color = safeHexColor(cfg.color, '#1A1A1A');
      const darkBg = isDarkHex(color);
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

    /**
     * Generalized Archetype Lens: Monochrome Word Track-Changes Redline Diff Lens
     * Converts color-dependent Word redlines into crisp 8-bit LivePaper double-underlines,
     * strikethroughs, left-margin author pills, and 1-tap Accept/Counter/Pipe actions.
     */
    function renderWordRedlineLens(entry, state) {
      const w = state.appData.word;
      if (!w) return '';
      const cfg = entry.config || {};
      const b = api.normalizeBoundsPct ? api.normalizeBoundsPct(cfg.boundsPct) : null;
      const style = b
        ? `left:${b.x}%;top:calc(30px + ${b.y}%);width:${b.w}%;height:${b.h}%;right:auto;max-height:none;`
        : 'top:42px;left:12px;right:12px;max-height:62%;';

      return `
        <div class="sol-view-lens-card ${b ? 'is-custom-bounds' : ''}" style="${style}z-index:37;" data-word-lens="${esc(entry.tileId)}">
          <div class="sol-view-lens-head">
            <div class="sol-view-lens-title">
              <span class="sol-pillar-badge" data-pillar="view">VIEW</span>
              <span>Monochrome Redline Diff Lens</span>
            </div>
            <button class="shim-bar-btn" data-mask-dismiss="${esc(entry.tileId)}">✕ Close</button>
          </div>
          <div class="sol-view-lens-body">
            <div class="sol-taint-strip">
              <span class="sol-taint-pill">${w.writebackMode === 'ooxml_writeback' ? 'OOXML WRITEBACK' : 'READ-ONLY LENS'}</span>
              <span>${w.writebackMode === 'ooxml_writeback' ? 'OOXML writeback enabled' : 'Local preview only (no .docx OOXML writeback)'}</span>
            </div>
            ${w.clauses.map((c) => {
              const delT = c.delText != null ? c.delText : (c.deletedText || '');
              const insT = c.insText != null ? c.insText : (c.insertedText || '');
              return `
              <div class="sol-view-decision-box" style="display:flex;flex-direction:column;gap:4px;">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;">
                  <strong>${esc(c.number || c.section || '')} ${esc(c.heading || '')}</strong>
                  <span class="sol-taint-pill ${String(c.risk || '').startsWith('HIGH') ? 'is-strict' : ''}">${esc(c.risk || '')}</span>
                </div>
                <div style="font-size:11.5px;line-height:1.45;">
                  ${delT ? `<span style="text-decoration:line-through;opacity:0.6;">[DEL: ${esc(delT)}]</span>` : ''}
                  ${delT && insT ? ' → ' : ''}
                  ${insT ? `<span style="border-bottom:2px double var(--dc-ink-max);font-weight:600;">[INS: ${esc(insT)}]</span>` : ''}
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;font-family:var(--font-mono);font-size:9.5px;color:var(--dc-ink-secondary);">
                  <span>Author: ${esc(c.author || 'Editor')} · Status: ${esc((c.status || 'pending').toUpperCase())}</span>
                  <div style="display:flex;gap:4px;">
                    <button class="shim-bar-btn" data-word-clause-act="accept::${esc(c.id)}">Accept</button>
                    <button class="shim-bar-btn" data-word-clause-act="counter::${esc(c.id)}">Flag Counter</button>
                  </div>
                </div>
              </div>
            `;
            }).join('')}
          </div>
          <div class="sol-view-lens-actions">
            <button class="sol-io-btn is-sm is-primary" data-word-pipe-obligations="1">Pipe Deadlines → Calendar + Todoist</button>
            <button class="sol-io-btn is-sm" data-word-add-comment="1">+ Voice Margin Comment</button>
          </div>
        </div>
      `;
    }

    function render() {
      const state = api.getState();
      syncInkChecklistModal(state);

      const coreHost = ensureCoreHost();
      const entries = Object.values(state.activeShims);
      const html = [];

      const currentRingIds = new Set(entries.filter((e) => e.tile?.shim?.type === 'light_ring').map((e) => e.tileId));
      for (const oldId of [...rampedRingIds]) {
        if (!currentRingIds.has(oldId)) rampedRingIds.delete(oldId);
      }

      for (const e of entries) {
        if (e.tile?.shim?.type === 'focus_mask') html.push(renderFocusMask(e));
      }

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
      const hasSolOSIOView = Boolean(window.SolOSIOView && typeof window.SolOSIOView.renderActiveLenses === 'function');
      if (!hasSolOSIOView) {
        for (const e of entries) {
          if (e.tile?.shim?.type === 'view_transform' && (e.config?.lensKind === 'redline_diff' || e.config?.lensKind === 'redline_diff_lens')) {
            html.push(renderWordRedlineLens(e, state));
          }
        }
      }
      for (const e of entries) {
        if (e.tile?.shim?.type === 'light_ring') html.push(renderLightRing(e));
      }

      coreHost.innerHTML = html.join('');

      // Delegate Pillar 2 (View Transforms — including first-class `redline_diff` / `redline_diff_lens`) & Pillar 3 (Bounded MicroApplets) non-destructively!
      if (hasSolOSIOView) {
        try {
          window.SolOSIOView.renderActiveLenses(layerEl, state, api);
        } catch (err) {
          console.error('[ShimRuntime] SolOSIOView render error:', err);
        }
      }
      if (window.SolOSIOApplet && typeof window.SolOSIOApplet.renderActiveApplets === 'function') {
        try {
          // Normalize archetype appletId aliases (`anki_hesitation_sparkline` -> `anki_hesitation_coach`),
          // synthesize unknown archetype applets via prompt compiler, and convert 0..100 Draw-on-Glass boundsPct -> 0..1 fractions!
          const APPLET_ALIASES = {
            anki_hesitation_sparkline: 'anki_hesitation_coach'
          };
          const KNOWN_PRESETS = new Set([
            'spotify_ab_looper', 'anki_hesitation_coach', 'zoom_coaching_agenda', 'chatgpt_framing_board'
          ]);
          const appletShims = {};
          for (const [k, v] of Object.entries(state.activeShims || {})) {
            if (v?.tile?.shim?.type === 'micro_applet') {
              const nextCfg = Object.assign({}, v.config || {});
              const rawId = nextCfg.presetId || nextCfg.appletId;
              if (rawId && APPLET_ALIASES[rawId]) {
                nextCfg.appletId = APPLET_ALIASES[rawId];
                nextCfg.presetId = APPLET_ALIASES[rawId];
              } else if (rawId && !KNOWN_PRESETS.has(rawId) && !nextCfg.microApplet && typeof window.SolOSIOApplet.synthesizeAppletFromPrompt === 'function') {
                nextCfg.microApplet = window.SolOSIOApplet.synthesizeAppletFromPrompt(
                  `${nextCfg.title || v.tile.label || rawId} ${v.tile.subtitle || ''}`,
                  v.appId || state.activeAppId
                );
              }
              if (nextCfg.boundsPct) {
                const b = nextCfg.boundsPct;
                const needsScale = b.w > 1 || b.h > 1 || b.x > 1 || b.y > 1;
                nextCfg.boundsPct = needsScale
                  ? { x: b.x / 100, y: b.y / 100, w: b.w / 100, h: b.h / 100 }
                  : b;
              }
              appletShims[k] = Object.assign({}, v, { config: nextCfg });
            } else {
              appletShims[k] = v;
            }
          }
          const appletState = Object.assign({}, state, { activeShims: appletShims });
          window.SolOSIOApplet.renderActiveApplets(layerEl, appletState, api);
        } catch (err) {
          console.error('[ShimRuntime] SolOSIOApplet render error:', err);
        }
      }

      // Smooth 300ms rotary-dimmer optical ramp on newly mounted Light Ring
      const newRings = coreHost.querySelectorAll('.shim-light-ring:not(.is-ramped)');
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

      bindLayerInteractions(coreHost);
    }

    function bindLayerInteractions(coreHost) {
      coreHost.querySelectorAll('[data-bar-action]').forEach((btn) => {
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

      coreHost.querySelectorAll('[data-mask-dismiss]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setShimActive(btn.getAttribute('data-mask-dismiss'), false);
        });
      });
      coreHost.querySelectorAll('[data-anki-reveal]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setShimActive(btn.getAttribute('data-anki-reveal'), false);
          api.updateAppData('anki', (an) => { an.flipped = true; });
        });
      });

      // Word Redline Lens actions
      coreHost.querySelectorAll('[data-word-clause-act]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const [act, cid] = (btn.getAttribute('data-word-clause-act') || '').split('::');
          api.updateAppData('word', (w) => {
            const cl = w.clauses.find((c) => c.id === cid);
            if (!cl) return;
            cl.status = act === 'accept' ? 'accepted' : 'countered';
            if (act === 'counter') {
              w.comments.unshift({
                id: 'wc_' + Date.now().toString(36),
                clause: cl.number,
                author: 'Anjan',
                text: `Flagged ${cl.heading} for counter-proposal (${cl.risk})`
              });
            }
          });
          api.showToast(act === 'accept' ? 'Clause redline accepted' : 'Clause flagged for counter-proposal');
        });
      });
      const wordPipeBtn = coreHost.querySelector('[data-word-pipe-obligations]');
      if (wordPipeBtn) {
        wordPipeBtn.addEventListener('click', () => api.triggerTile('word_pipe_obligations', 'word'));
      }
      const wordVoiceBtn = coreHost.querySelector('[data-word-add-comment]');
      if (wordVoiceBtn) {
        wordVoiceBtn.addEventListener('click', () => api.triggerTile('word_voice_margin_comment', 'word'));
      }

      // Draggable Reading Ruler
      const rulerHandle = coreHost.querySelector('[data-ruler-drag]');
      if (rulerHandle) {
        rulerHandle.addEventListener('pointerdown', (e) => {
          e.preventDefault();
          rulerHandle.setPointerCapture(e.pointerId);
          const rect = layerEl.getBoundingClientRect();
          const onMove = (ev) => {
            const pct = ((ev.clientY - rect.top - 30) / Math.max(100, rect.height - 30)) * 100 - 8;
            rulerYPercent = Math.max(4, Math.min(72, pct));
            const topEl = coreHost.querySelector('.shim-ruler-top');
            const winEl = coreHost.querySelector('.shim-ruler-window');
            const botEl = coreHost.querySelector('.shim-ruler-bottom');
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

      // Floating Drawer sketch canvas
      const canvas = coreHost.querySelector('[data-drawer-canvas]');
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
        const clearBtn = coreHost.querySelector('[data-drawer-clear-canvas]');
        if (clearBtn) clearBtn.addEventListener('click', clearCanvas);
        canvas._clearPad = clearCanvas;
      }

      coreHost.querySelectorAll('[data-drawer-close]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setShimActive(btn.getAttribute('data-drawer-close'), false);
        });
      });

      coreHost.querySelectorAll('[data-drawer-preset]').forEach((chip) => {
        chip.addEventListener('click', () => {
          const drawer = chip.closest('[data-drawer-id]');
          const val = chip.getAttribute('data-drawer-preset') || '';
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

      coreHost.querySelectorAll('[data-drawer-form]').forEach((form) => {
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
