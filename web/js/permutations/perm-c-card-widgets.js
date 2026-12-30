/**
 * Permutation C — Expandable Live Micro-Widget Deck (Wave 2 Hardened)
 * Sol:OS Contextual Quick Settings Interactive PWA (Daylight DC1 LivePaper 60-120Hz)
 *
 * - Wave 2 Upgrades:
 *   1. Starts cleanly collapsed at rest (serene symmetrical 2x3 balanced with Right-6) —
 *      1 tap on any tile's generous >=28px expand chevron morphs it inline into a 2x1 live
 *      micro-widget in strict row order (removed `grid-auto-flow: dense` so slots NEVER scramble).
 *   2. 120Hz Auto-Live-Peek (`api.setShadePeek('scrub')`) when scrubbing Brightness, Warmth,
 *      Light Ring Border Width, or Focus Mask opacity so Rachel & all 4 ring edges remain visible!
 *   3. Tapping the Light Ring widget header OR live mini ring preview toggles Light Ring ON/OFF.
 *   4. Distinct Page-0 external app launcher grammar (`↗`, icon squircle, `SWITCH APP` eyebrow),
 *      higher 0.28 right-drag guard, 2-tap active-session leave confirm, and `shadeOpen` false->true
 *      re-open reset to Page 1!
 */
(function () {
  if (!window.SolOSProto) {
    console.warn('[perm-c] window.SolOSProto missing');
    return;
  }

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function formatSec(sec) {
    const s = Math.max(0, Math.floor(sec || 0));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${m}:${r < 10 ? '0' : ''}${r}`;
  }

  let currentPage = 1; // Opens to Page 1 (Contextual Micro-Widget Deck)
  let expandedTileId = null; // Wave 2: Starts collapsed at rest for calm spatial constancy
  let lastAppId = null;
  let lastShadeOpen = null;
  let todoistDraftPriority = 1;
  let rootEl = null;
  let activeApi = null;
  let dragCleanup = null;
  let eventsAbort = null;
  let isSliderDragging = false;
  let scrubReleaseTimer = null;
  let suppressClickUntil = 0;
  let longPressTimer = null;
  let longPressEl = null;
  let pendingLeaveAppId = null;
  let pendingLeaveTimer = null;

  function clearLongPress() {
    if (longPressTimer) {
      clearTimeout(longPressTimer);
      longPressTimer = null;
    }
    if (longPressEl) {
      longPressEl.classList.remove('is-longpressing');
      longPressEl = null;
    }
  }

  function clearPendingLeave() {
    pendingLeaveAppId = null;
    if (pendingLeaveTimer) {
      clearTimeout(pendingLeaveTimer);
      pendingLeaveTimer = null;
    }
  }

  function isSessionGuarded(api) {
    if (typeof api.isSessionGuardActive === 'function') {
      return api.isSessionGuardActive();
    }
    return api.getActiveShimsForApp().length > 0;
  }

  function beginLivePeekScrub(sliderEl, api) {
    const sliderType = sliderEl.getAttribute('data-slider');
    const isOptical =
      sliderType === 'brightness' ||
      sliderType === 'warmth' ||
      sliderType === 'widget-ring-dp' ||
      sliderType === 'widget-mask-opacity';

    if (scrubReleaseTimer) {
      clearTimeout(scrubReleaseTimer);
      scrubReleaseTimer = null;
    }
    isSliderDragging = true;

    if (!isOptical) return;
    if (rootEl) {
      rootEl.classList.add('is-scrubbing');
      rootEl.querySelectorAll('[data-scrub-active="1"]').forEach((el) => {
        el.removeAttribute('data-scrub-active');
        el.classList.remove('sol-peek-keep');
      });
      rootEl.querySelectorAll('[data-scrub-has-active="1"]').forEach((el) => {
        el.removeAttribute('data-scrub-has-active');
        el.classList.remove('sol-peek-keep');
      });
      const card = sliderEl.closest('.pabc-slider-card, .perm-c-widget');
      if (card) {
        card.setAttribute('data-scrub-active', '1');
        card.classList.add('sol-peek-keep');
        const group = card.closest('[data-scrub-group]');
        if (group) {
          group.setAttribute('data-scrub-has-active', '1');
          group.classList.add('sol-peek-keep');
        }
      }
    }
    if (typeof api.setShadePeek === 'function') {
      api.setShadePeek('scrub');
    }
  }

  function endLivePeekScrub(api) {
    if (!isSliderDragging) return;
    isSliderDragging = false;
    if (scrubReleaseTimer) clearTimeout(scrubReleaseTimer);
    scrubReleaseTimer = setTimeout(() => {
      scrubReleaseTimer = null;
      if (rootEl) {
        rootEl.classList.remove('is-scrubbing');
        rootEl.querySelectorAll('[data-scrub-active="1"]').forEach((el) => {
          el.removeAttribute('data-scrub-active');
          el.classList.remove('sol-peek-keep');
        });
        rootEl.querySelectorAll('[data-scrub-has-active="1"]').forEach((el) => {
          el.removeAttribute('data-scrub-has-active');
          el.classList.remove('sol-peek-keep');
        });
      }
      if (typeof api.setShadePeek === 'function') {
        api.setShadePeek(false);
      }
    }, 220);
  }

  function resolvePillarTag(api, tile) {
    if (api && typeof api.getActivePillarTag === 'function' && tile) {
      const r = api.getActivePillarTag(tile);
      if (r && r.tag) return r;
    }
    const raw = (tile && (tile.pillar || tile.shim?.pillar || '')).toLowerCase();
    const t = tile && tile.shim ? tile.shim.type : '';
    if (raw === 'input' || ['voice_commander', 'ink_checklist_modal', 'spatial_lasso'].includes(t)) return { pillar: 'input', tag: 'INPUT' };
    if (raw === 'view' || ['view_transform', 'focus_mask'].includes(t)) return { pillar: 'view', tag: 'VIEW' };
    if (raw === 'applet' || ['micro_applet', 'floating_drawer'].includes(t)) return { pillar: 'applet', tag: 'APPLET' };
    if (raw === 'pipe' || t === 'cross_app_pipe') return { pillar: 'pipe', tag: 'PIPE' };
    return { pillar: 'optic', tag: 'OPTIC' };
  }

  function getWidgetKind(tile, appId) {
    const shimType = tile.shim && tile.shim.type;
    if (shimType === 'light_ring') return 'light_ring';
    if (shimType === 'ink_checklist_modal' || tile.id === 'todoist-ink-checklist' || tile.id === 'todoist_ink_checklist') {
      return 'ink_checklist';
    }
    if (shimType === 'view_transform') return 'io_view_lens';
    if (shimType === 'micro_applet') return 'io_micro_applet';
    if (shimType === 'voice_commander') return 'io_voice_input';
    if (shimType === 'cross_app_pipe') return 'io_output_pipe';
    if (appId === 'spotify' && (tile.id === 'spotify_skip_bar' || tile.id === 'spotify_sleep_timer' || tile.id === 'spotify_like_track' || tile.featured)) {
      return 'spotify_scrubber';
    }
    if (appId === 'anki' && (tile.id === 'anki_card_pace' || tile.id === 'anki_daily_goal' || tile.featured)) {
      return 'anki_progress';
    }
    if (appId === 'calendar' && (tile.id === 'cal_next_up' || tile.id === 'cal_agenda_peek' || tile.featured)) {
      return 'calendar_countdown';
    }
    if (appId === 'todoist' && (tile.id === 'todoist_quick_capture' || tile.featured)) {
      return 'todoist_quick_input';
    }
    if (appId === 'kindle' && (tile.id === 'kindle_reading_pacer' || tile.id === 'kindle_reading_ruler' || tile.featured)) {
      return 'kindle_reader';
    }
    if (appId === 'email' && (tile.id === 'email_quick_replies' || tile.featured)) {
      return 'email_replies';
    }
    if (appId === 'chatgpt' && (tile.id === 'chatgpt_prompt_snippets' || tile.featured)) {
      return 'chatgpt_prompts';
    }
    if (shimType === 'overlay_bar') return 'generic_timer';
    if (shimType === 'focus_mask') return 'generic_mask';
    if (shimType === 'floating_drawer') return 'generic_drawer';
    return 'generic_control';
  }

  function isExpandable(tile) {
    return Boolean(tile && tile.shim);
  }

  function renderExpandedMicroWidget(tile, slotIdx, api, activeAppId) {
    const state = api.getState();
    const kind = getWidgetKind(tile, activeAppId);
    const isActive = Boolean(tile.isActive);
    const cfg = (tile.shim && tile.shim.config) || {};
    let bodyHtml = '';
    let headerBadge = `<button type="button" class="perm-c-widget-badge ${isActive ? 'is-on' : ''}" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">${isActive ? 'ON' : 'OFF'}</button>`;

    if (kind === 'light_ring') {
      const dp = cfg.thicknessDp || 36;
      const minDp = cfg.minThicknessDp || 16;
      const maxDp = cfg.maxThicknessDp || 96;
      const pct = Math.round(((dp - minDp) / (maxDp - minDp)) * 100);
      const boostOn = cfg.boostBrightness !== false;
      const isPaperWhite = cfg.preferPaperWhiteFrontlight !== false && (cfg.amberRateTarget == null || cfg.amberRateTarget <= 280);
      const previewPad = Math.max(2, Math.min(9, Math.round(dp / 10)));

      bodyHtml = `
        <div class="perm-c-row">
          <button type="button" class="perm-c-ring-preview ${isActive ? 'is-lit' : ''}" data-widget-ring-preview data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}" style="padding:${previewPad}px" title="Tap to toggle Light Ring ON/OFF" aria-label="Toggle Light Ring">
            <span class="perm-c-ring-preview-inner"></span>
          </button>
          <div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:2px;">
            <div class="perm-c-row">
              <span class="perm-c-mono">Border Width (hold for Peek)</span>
              <span class="perm-c-strong-mono" data-widget-ring-readout>${dp}dp</span>
            </div>
            <div class="pabc-range-wrap">
              <div class="pabc-range-track"><div class="pabc-range-fill" data-widget-ring-fill style="width:${pct}%"></div></div>
              <input type="range" class="pabc-range-input" data-slider="widget-ring-dp" data-tile-id="${esc(tile.id)}" min="${minDp}" max="${maxDp}" step="2" value="${dp}" aria-label="Light Ring Border Width">
            </div>
          </div>
        </div>
        <div class="perm-c-pills">
          <button type="button" class="perm-c-chip ${boostOn ? 'is-active' : ''}" data-action="widget-ring-boost" data-tile-id="${esc(tile.id)}">
            Luminance Boost ${boostOn ? 'ON' : 'OFF'}
          </button>
          <button type="button" class="perm-c-chip ${isPaperWhite ? 'is-active' : ''}" data-action="widget-ring-tone" data-tile-id="${esc(tile.id)}">
            ${isPaperWhite ? 'Paper-White' : 'Soft Amber'}
          </button>
        </div>
      `;
    } else if (kind === 'spotify_scrubber') {
      const sp = state.appData.spotify;
      const pct = Math.min(100, Math.round((sp.positionSec / Math.max(1, sp.durationSec)) * 100));
      const speeds = [0.8, 1.0, 1.25, 1.5, 2.0];
      bodyHtml = `
        <div class="perm-c-row">
          <span class="perm-c-mono" style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${esc(sp.trackTitle)}</span>
          <span class="perm-c-strong-mono" data-spotify-time>${formatSec(sp.positionSec)} / ${formatSec(sp.durationSec)}</span>
        </div>
        <div class="pabc-range-wrap">
          <div class="pabc-range-track"><div class="pabc-range-fill" data-spotify-fill style="width:${pct}%"></div></div>
          <input type="range" class="pabc-range-input" data-slider="spotify-pos" min="0" max="${sp.durationSec}" value="${sp.positionSec}" aria-label="Track position">
        </div>
        <div class="perm-c-row">
          <div class="perm-c-pills">
            <button type="button" class="perm-c-chip" data-action="spotify-skip" data-sec="-15">−15s</button>
            <button type="button" class="perm-c-chip is-active" data-action="spotify-playpause">${sp.playing ? 'Pause' : 'Play'}</button>
            <button type="button" class="perm-c-chip" data-action="spotify-skip" data-sec="30">+30s</button>
            <button type="button" class="perm-c-chip ${sp.liked ? 'is-active' : ''}" data-action="spotify-like">${sp.liked ? '♥' : '♡'}</button>
          </div>
        </div>
        <div class="perm-c-pills">
          <span class="perm-c-mono">Speed:</span>
          ${speeds
            .map(
              (spd) =>
                `<button type="button" class="perm-c-chip ${Number(sp.speed) === spd ? 'is-active' : ''}" data-action="spotify-speed" data-speed="${spd}">${spd}×</button>`
            )
            .join('')}
        </div>
      `;
    } else if (kind === 'anki_progress') {
      const anki = state.appData.anki;
      const pct = Math.min(100, Math.round((anki.done / Math.max(1, anki.target)) * 100));
      const etaMin = Math.max(1, Math.round((anki.due * 8) / 60));
      bodyHtml = `
        <div class="perm-c-row">
          <span class="perm-c-mono">${esc(anki.deckName)}</span>
          <span class="perm-c-strong-mono">${anki.done}/${anki.target} · ${anki.due} due</span>
        </div>
        <div class="perm-c-progress-bar" aria-label="Anki daily progress">
          <div class="perm-c-progress-fill" style="width:${pct}%"></div>
        </div>
        <div class="perm-c-row">
          <span class="perm-c-mono">Pace ~8s/card · ETA ${etaMin}m</span>
          <div class="perm-c-pills">
            <button type="button" class="perm-c-chip" data-action="anki-flip">${anki.flipped ? 'Show Front' : 'Flip Card'}</button>
            <button type="button" class="perm-c-chip is-active" data-action="anki-good">Good +1</button>
          </div>
        </div>
      `;
    } else if (kind === 'calendar_countdown') {
      const cal = state.appData.calendar;
      const currentEv = (cal.events || []).find((ev) => ev.current) || (cal.events || [])[0];
      bodyHtml = `
        <div class="perm-c-row">
          <span style="font-size:11.5px;font-weight:600;color:var(--os-1000,#000);">${esc(currentEv ? currentEv.title : 'Coaching w/ Rachel')}</span>
          <span class="perm-c-strong-mono">12m left</span>
        </div>
        <div class="perm-c-row">
          <span class="perm-c-mono">${esc(currentEv ? `${currentEv.time} · ${currentEv.duration} · ${currentEv.location}` : '20:00 · 45m · Zoom')}</span>
        </div>
        <div class="perm-c-pills">
          <button type="button" class="perm-c-chip is-active" data-action="cal-join-zoom">Join Zoom</button>
          <button type="button" class="perm-c-chip ${isActive ? 'is-active' : ''}" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">${isActive ? 'Unpin Pill' : 'Pin Top Pill'}</button>
        </div>
      `;
    } else if (kind === 'ink_checklist') {
      headerBadge = `<button type="button" class="perm-c-widget-badge" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">STYLUS</button>`;
      bodyHtml = `
        <div class="perm-c-ink-preview">
          <span class="perm-c-ink-caption">Handwrite todos + sketch diagrams → OCR &amp; attach to closest task</span>
          <button type="button" class="perm-c-submit-btn" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">Open Pad</button>
        </div>
        <form class="perm-c-input-row" data-form="todoist-quick">
          <input type="text" class="perm-c-text-input" data-input="todoist-task" placeholder="Or type a quick task for Today..." aria-label="Quick Todoist task">
          <button type="submit" class="perm-c-submit-btn">Add</button>
        </form>
      `;
    } else if (kind === 'todoist_quick_input') {
      const count = (state.appData.todoist.tasks || []).filter((t) => !t.done).length;
      headerBadge = `<span class="perm-c-widget-badge">${count} open</span>`;
      bodyHtml = `
        <form class="perm-c-input-row" data-form="todoist-quick">
          <input type="text" class="perm-c-text-input" data-input="todoist-task" placeholder="Add task to Todoist Today..." aria-label="New Todoist task">
          <button type="submit" class="perm-c-submit-btn">Add</button>
        </form>
        <div class="perm-c-row">
          <div class="perm-c-pills">
            <span class="perm-c-mono">Priority:</span>
            ${[1, 2, 3]
              .map(
                (p) =>
                  `<button type="button" class="perm-c-chip ${todoistDraftPriority === p ? 'is-active' : ''}" data-action="todoist-prio" data-prio="${p}">P${p}</button>`
              )
              .join('')}
          </div>
          <button type="button" class="perm-c-chip" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">Drawer</button>
        </div>
      `;
    } else if (kind === 'kindle_reader') {
      const k = state.appData.kindle;
      const pct = Math.min(100, Math.round((k.page / Math.max(1, k.totalPages)) * 100));
      const curWpm = cfg.targetWpm || 260;
      bodyHtml = `
        <div class="perm-c-row">
          <span class="perm-c-mono" style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${esc(k.bookTitle)}</span>
          <span class="perm-c-strong-mono">p.${k.page}/${k.totalPages}</span>
        </div>
        <div class="perm-c-progress-bar"><div class="perm-c-progress-fill" style="width:${pct}%"></div></div>
        <div class="perm-c-pills">
          <span class="perm-c-mono">WPM:</span>
          ${[220, 260, 320]
            .map(
              (w) =>
                `<button type="button" class="perm-c-chip ${curWpm === w ? 'is-active' : ''}" data-action="widget-set-wpm" data-tile-id="${esc(tile.id)}" data-wpm="${w}">${w}</button>`
            )
            .join('')}
        </div>
      `;
    } else if (kind === 'email_replies') {
      const snippets = (cfg.presets || ['Got it — tonight.', 'Sync Thu PM.', 'Confirmed!']).slice(0, 3);
      bodyHtml = `
        <span class="perm-c-mono">1-tap reply into active thread:</span>
        <div class="perm-c-pills">
          ${snippets
            .map(
              (sn) =>
                `<button type="button" class="perm-c-chip" data-action="email-snippet" data-snippet="${esc(sn)}">${esc(sn.length > 26 ? sn.slice(0, 24) + '…' : sn)}</button>`
            )
            .join('')}
        </div>
      `;
    } else if (kind === 'chatgpt_prompts') {
      const prompts = (cfg.presets || ['Challenge my assumptions.', 'Distill into 5 bullets.']).slice(0, 2);
      bodyHtml = `
        <div class="perm-c-pills">
          ${prompts
            .map(
              (pr) =>
                `<button type="button" class="perm-c-chip" data-action="chatgpt-send" data-prompt="${esc(pr)}">${esc(pr.length > 28 ? pr.slice(0, 26) + '…' : pr)}</button>`
            )
            .join('')}
        </div>
        <form class="perm-c-input-row" data-form="chatgpt-quick">
          <input type="text" class="perm-c-text-input" data-input="chatgpt-prompt" placeholder="Send prompt to active thread..." aria-label="Quick ChatGPT prompt">
          <button type="submit" class="perm-c-submit-btn">Send</button>
        </form>
      `;
    } else if (kind === 'generic_timer') {
      const dur = cfg.durationMinutes || 15;
      bodyHtml = `
        <div class="perm-c-row">
          <span class="perm-c-mono">${esc(tile.description || 'Floating HUD timer bar')}</span>
        </div>
        <div class="perm-c-pills">
          <span class="perm-c-mono">Duration:</span>
          ${[5, 15, 25, 45]
            .map(
              (m) =>
                `<button type="button" class="perm-c-chip ${dur === m ? 'is-active' : ''}" data-action="widget-set-dur" data-tile-id="${esc(tile.id)}" data-min="${m}">${m}m</button>`
            )
            .join('')}
        </div>
      `;
    } else if (kind === 'generic_mask') {
      const op = Math.round((cfg.opacity != null ? cfg.opacity : 0.6) * 100);
      bodyHtml = `
        <div class="perm-c-row">
          <span class="perm-c-mono">Veil Density (hold for Peek)</span>
          <span class="perm-c-strong-mono" data-mask-readout>${op}%</span>
        </div>
        <div class="pabc-range-wrap">
          <div class="pabc-range-track"><div class="pabc-range-fill" data-mask-fill style="width:${op}%"></div></div>
          <input type="range" class="pabc-range-input" data-slider="widget-mask-opacity" data-tile-id="${esc(tile.id)}" min="15" max="98" value="${op}" aria-label="Focus mask density">
        </div>
      `;
    } else if (kind === 'io_view_lens' || kind === 'io_micro_applet') {
      const labelWord = kind === 'io_micro_applet' ? 'Bounded MicroApplet' : 'Semantic View Lens';
      bodyHtml = `
        <span class="perm-c-mono">${esc(tile.description || labelWord)}</span>
        <div class="perm-c-pills">
          <button type="button" class="perm-c-chip is-active" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">${isActive ? 'Hide' : 'Open Live'}</button>
          <button type="button" class="perm-c-chip" data-action="widget-draw-place" data-tile-id="${esc(tile.id)}">✎ Place on Glass</button>
          <button type="button" class="perm-c-chip" data-action="edit-slot" data-slot-index="${slotIdx}" data-tile-id="${esc(tile.id)}">Swap / Tune</button>
        </div>
      `;
    } else if (kind === 'io_voice_input' || kind === 'io_output_pipe') {
      const cta = kind === 'io_output_pipe' ? 'Stage Pipe →' : 'Open Commander →';
      bodyHtml = `
        <span class="perm-c-mono">${esc(tile.description || tile.subtitle || 'Universal I/O Action')}</span>
        <div class="perm-c-pills">
          <button type="button" class="perm-c-chip is-active" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">${cta}</button>
          <button type="button" class="perm-c-chip" data-action="edit-slot" data-slot-index="${slotIdx}" data-tile-id="${esc(tile.id)}">Swap / Tune</button>
        </div>
      `;
    } else {
      bodyHtml = `
        <span class="perm-c-mono">${esc(tile.description || tile.subtitle || 'Live contextual control')}</span>
        <div class="perm-c-pills">
          <button type="button" class="perm-c-chip is-active" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}">${isActive ? 'Turn Off' : 'Activate'}</button>
          <button type="button" class="perm-c-chip" data-action="edit-slot" data-slot-index="${slotIdx}" data-tile-id="${esc(tile.id)}">Swap / Tune</button>
        </div>
      `;
    }

    const pTag = resolvePillarTag(api, tile);

    return `
      <div class="perm-c-widget ${isActive ? 'is-active-widget' : ''}" data-no-drag="1" data-expanded-widget="${esc(tile.id)}">
        <div class="perm-c-widget-head">
          <button type="button" class="perm-c-widget-title-btn" data-action="trigger-tile" data-tile-id="${esc(tile.id)}" data-app-id="${esc(activeAppId)}" title="Tap to toggle ${esc(tile.label)}">
            ${api.icon(tile.icon, 16)}
            <span class="perm-c-widget-title">${esc(tile.label)}</span>
            <span class="sol-pillar-badge" data-pillar="${esc(pTag.pillar)}">${esc(pTag.tag)}</span>
          </button>
          <span class="perm-c-widget-head-actions">
            ${headerBadge}
            <button type="button" class="pabc-tile-edit" data-action="edit-slot" data-slot-index="${slotIdx}" data-tile-id="${esc(tile.id)}" title="Swap or customize slot" aria-label="Swap ${esc(tile.label)}">
              ${api.icon('more', 14)}
            </button>
            <button type="button" class="perm-c-expand-btn" data-action="toggle-expand" data-tile-id="${esc(tile.id)}" title="Collapse widget" aria-label="Collapse ${esc(tile.label)}">
              ${api.icon('chevron_up', 14)}
            </button>
          </span>
        </div>
        <div class="perm-c-widget-body">
          ${bodyHtml}
        </div>
      </div>
    `;
  }

  function renderContextualTileOrWidget(tile, slotIdx, api, activeAppId) {
    if (expandedTileId && expandedTileId === tile.id) {
      return renderExpandedMicroWidget(tile, slotIdx, api, activeAppId);
    }

    const isActive = Boolean(tile.isActive);
    const sub = tile.liveSubtitle || tile.subtitle || '';
    const canExpand = isExpandable(tile);
    const pTag = resolvePillarTag(api, tile);
    const cls = [
      'pabc-tile',
      isActive ? 'is-active' : '',
      tile.featured ? 'is-featured' : ''
    ]
      .filter(Boolean)
      .join(' ');

    return `
      <div class="${cls}" role="button" tabindex="0"
           data-action="trigger-tile"
           data-tile-id="${esc(tile.id)}"
           data-slot-index="${slotIdx}"
           data-app-id="${esc(activeAppId)}"
           data-customizable-slot="1"
           aria-pressed="${isActive ? 'true' : 'false'}">
        <div class="pabc-tile-top">
          <span class="pabc-tile-icon">${api.icon(tile.icon, 18)}</span>
          <span class="pabc-tile-actions">
            ${isActive ? '<span class="pabc-live-dot" title="Active"></span>' : ''}
            <span class="sol-pillar-badge" data-pillar="${esc(pTag.pillar)}">${esc(pTag.tag)}</span>
            ${
              canExpand
                ? `<button type="button" class="perm-c-expand-btn" data-action="toggle-expand" data-tile-id="${esc(tile.id)}" data-no-drag="1" title="Expand live micro-widget" aria-label="Expand ${esc(tile.label)} widget">
                     ${api.icon('chevron_down', 14)}
                   </button>`
                : ''
            }
          </span>
        </div>
        <div class="pabc-tile-text">
          <span class="pabc-tile-label">${esc(tile.label)}</span>
          <span class="pabc-tile-sub">${esc(sub)}</span>
        </div>
      </div>
    `;
  }

  function renderPinnedPage(api, activeAppName) {
    const pinned = api.getPinnedApps();
    const tilesHtml = pinned
      .map((app) => {
        const isConfirm = pendingLeaveAppId === app.appId && !app.isCurrent;
        const cls = [
          'pabc-tile',
          'pabc-tile-launcher',
          app.isCurrent ? 'is-current-app' : '',
          isConfirm ? 'is-confirm-leave' : ''
        ]
          .filter(Boolean)
          .join(' ');
        const subText = isConfirm
          ? `Tap again to leave ${activeAppName} ↗`
          : app.isCurrent
            ? 'Current app'
            : app.subtitle;
        return `
          <button type="button" class="${cls}" data-action="launch-app" data-app-id="${esc(app.appId)}" aria-pressed="${app.isCurrent ? 'true' : 'false'}">
            <div class="pabc-tile-top">
              <span class="pabc-launcher-icon-box">${api.icon(app.icon, 16)}</span>
              ${
                app.isCurrent
                  ? '<span class="pabc-hero-tag">Open</span>'
                  : '<span class="pabc-launch-arrow" aria-hidden="true">↗</span>'
              }
            </div>
            <div class="pabc-tile-text">
              <span class="pabc-tile-label">${esc(app.label)}</span>
              <span class="pabc-tile-sub">${esc(subText)}</span>
            </div>
          </button>
        `;
      })
      .join('');
    return `<div class="pabc-carousel-page" data-page="0"><div class="pabc-grid-2x3">${tilesHtml}</div></div>`;
  }

  function renderContextualPage(api, activeAppId) {
    const slots = api.getContextualSlots(activeAppId);
    const itemsHtml = slots.map((tile, idx) => renderContextualTileOrWidget(tile, idx, api, activeAppId)).join('');
    return `<div class="pabc-carousel-page" data-page="1"><div class="perm-c-grid">${itemsHtml}</div></div>`;
  }

  function renderAiPage(api, activeApp) {
    const activeAppId = activeApp ? activeApp.id : api.getState().activeAppId;
    const customs = api.getCustomShims(activeAppId).slice(0, 5);
    const cells = [];

    customs.forEach((tile) => {
      const isActive = Boolean(tile.isActive);
      const sub = tile.liveSubtitle || tile.subtitle || 'Custom AI';
      const cls = ['pabc-tile', isActive ? 'is-active' : ''].filter(Boolean).join(' ');
      cells.push(`
        <div class="${cls}" role="button" tabindex="0"
             data-action="trigger-tile"
             data-tile-id="${esc(tile.id)}"
             data-app-id="${esc(activeAppId)}"
             aria-pressed="${isActive ? 'true' : 'false'}">
          <div class="pabc-tile-top">
            <span class="pabc-tile-icon">${api.icon(tile.icon, 18)}</span>
            <span class="pabc-tile-actions">
              ${isActive ? '<span class="pabc-live-dot"></span>' : '<span class="pabc-hero-tag">AI</span>'}
              <button type="button" class="pabc-tile-edit" data-action="edit-ai-tile" data-tile-id="${esc(tile.id)}" data-no-drag="1" title="Configure AI shim">
                ${api.icon('sliders', 14)}
              </button>
            </span>
          </div>
          <div class="pabc-tile-text">
            <span class="pabc-tile-label">${esc(tile.label)}</span>
            <span class="pabc-tile-sub">${esc(sub)}</span>
          </div>
        </div>
      `);
    });

    cells.push(`
      <button type="button" class="pabc-tile is-ai-cta" data-action="open-ai" data-app-id="${esc(activeAppId)}">
        <div class="pabc-tile-top">
          <span class="pabc-tile-icon">${api.icon('sparkles', 18)}</span>
          <span class="pabc-hero-tag">+ AI</span>
        </div>
        <div class="pabc-tile-text">
          <span class="pabc-tile-label">+ Ask AI</span>
          <span class="pabc-tile-sub">Create ${esc(activeApp ? activeApp.name : 'app')} widget</span>
        </div>
      </button>
    `);

    while (cells.length < 6) {
      cells.push(`
        <button type="button" class="pabc-tile is-empty-slot" data-action="open-ai" data-app-id="${esc(activeAppId)}">
          ${api.icon('plus', 16)}
          <span class="pabc-tile-sub">AI Widget</span>
        </button>
      `);
    }

    return `<div class="pabc-carousel-page" data-page="2"><div class="pabc-grid-2x3">${cells.join('')}</div></div>`;
  }

  function renderSystemGrid(api) {
    return api
      .getSystemSettings()
      .map((s) => {
        const cls = ['pabc-tile', s.active ? 'is-active' : ''].filter(Boolean).join(' ');
        return `
          <button type="button" class="${cls}" data-action="toggle-system" data-setting="${esc(s.settingKey)}" aria-pressed="${s.active ? 'true' : 'false'}">
            <div class="pabc-tile-top">
              <span class="pabc-tile-icon">${api.icon(s.icon, 18)}</span>
              ${s.active ? '<span class="pabc-live-dot"></span>' : ''}
            </div>
            <div class="pabc-tile-text">
              <span class="pabc-tile-label">${esc(s.label)}</span>
              <span class="pabc-tile-sub">${esc(s.currentSubtitle)}</span>
            </div>
          </button>
        `;
      })
      .join('');
  }

  function getPageTitle(pageIdx, app) {
    const appName = app ? app.name : 'App';
    if (pageIdx === 0) return `<strong>Switch App</strong> · Launchers`;
    if (pageIdx === 1) return `<strong>${esc(appName)}</strong> · Micro-Widgets`;
    return `<strong>${esc(appName)}</strong> · AI Shims`;
  }

  function updatePageVisuals(animate) {
    if (!rootEl || !activeApi) return;
    const state = activeApi.getState();
    const app = state.catalog && state.catalog.apps ? state.catalog.apps[state.activeAppId] : null;
    const track = rootEl.querySelector('[data-carousel-track]');
    if (track) {
      track.classList.toggle('is-dragging', !animate);
      track.style.transform = `translate3d(${-currentPage * 100}%, 0, 0)`;
    }
    const titleEl = rootEl.querySelector('[data-left-title]');
    if (titleEl) titleEl.innerHTML = getPageTitle(currentPage, app);

    rootEl.querySelectorAll('[data-page-dot]').forEach((dot) => {
      const idx = Number(dot.getAttribute('data-page-dot'));
      dot.classList.toggle('is-active', idx === currentPage);
      dot.setAttribute('aria-selected', idx === currentPage ? 'true' : 'false');
    });

    const prevBtn = rootEl.querySelector('[data-action="page-prev"]');
    const nextBtn = rootEl.querySelector('[data-action="page-next"]');
    if (prevBtn) prevBtn.disabled = currentPage <= 0;
    if (nextBtn) nextBtn.disabled = currentPage >= 2;
  }

  function goToPage(idx) {
    clearPendingLeave();
    currentPage = Math.max(0, Math.min(2, idx));
    updatePageVisuals(true);
  }

  function attachSwipePhysics(viewport, track) {
    let dragging = false;
    let lockedAxis = null;
    let startX = 0;
    let startY = 0;
    let startTime = 0;
    let lastDx = 0;
    let activePointerId = null;

    function onPointerDown(e) {
      if (e.button !== 0 && e.pointerType === 'mouse') return;
      if (e.target.closest('[data-no-drag="1"], input, textarea, select, form')) return;

      activePointerId = e.pointerId;
      startX = e.clientX;
      startY = e.clientY;
      startTime = performance.now();
      lastDx = 0;
      lockedAxis = null;
      dragging = true;

      clearLongPress();
      const slotEl = e.target.closest('[data-customizable-slot="1"]');
      if (slotEl) {
        longPressEl = slotEl;
        slotEl.classList.add('is-longpressing');
        const slotIdx = Number(slotEl.getAttribute('data-slot-index'));
        const appId = slotEl.getAttribute('data-app-id');
        longPressTimer = setTimeout(() => {
          suppressClickUntil = Date.now() + 450;
          clearLongPress();
          dragging = false;
          if (activeApi) activeApi.openCustomizer(appId, slotIdx);
        }, 420);
      }
    }

    function onPointerMove(e) {
      if (!dragging || e.pointerId !== activePointerId) return;
      const dx = e.clientX - startX;
      const dy = e.clientY - startY;

      if (Math.abs(dx) > 7 || Math.abs(dy) > 7) {
        clearLongPress();
      }

      if (!lockedAxis) {
        if (Math.abs(dx) > 10 && Math.abs(dx) > Math.abs(dy) * 1.15) {
          lockedAxis = 'x';
          viewport.classList.add('is-dragging');
          track.classList.add('is-dragging');
          try {
            viewport.setPointerCapture(e.pointerId);
          } catch (_) {}
        } else if (Math.abs(dy) > 10) {
          lockedAxis = 'y';
          dragging = false;
          return;
        } else {
          return;
        }
      }

      if (lockedAxis === 'x') {
        lastDx = dx;
        let effectiveDx = dx;
        if ((currentPage === 0 && dx > 0) || (currentPage === 2 && dx < 0)) {
          effectiveDx = dx * 0.28;
        }
        const width = viewport.clientWidth || 1;
        const pctOffset = (effectiveDx / width) * 100;
        track.style.transform = `translate3d(${-currentPage * 100 + pctOffset}%, 0, 0)`;
      }
    }

    function onPointerEnd(e) {
      if (e.pointerId !== activePointerId) return;
      clearLongPress();
      if (!dragging) return;
      dragging = false;
      activePointerId = null;

      if (lockedAxis === 'x') {
        viewport.classList.remove('is-dragging');
        track.classList.remove('is-dragging');
        const width = viewport.clientWidth || 1;
        const dt = Math.max(1, performance.now() - startTime);
        const velocity = lastDx / dt;

        // Higher drag threshold (0.28) when entering Page 0 external launchers
        const rightThreshold = currentPage === 1 ? 0.28 : 0.2;
        const rightVelocity = currentPage === 1 ? 0.45 : 0.35;

        let target = currentPage;
        if (lastDx < -width * 0.2 || velocity < -0.35) {
          target = Math.min(2, currentPage + 1);
        } else if (lastDx > width * rightThreshold || velocity > rightVelocity) {
          target = Math.max(0, currentPage - 1);
        }
        suppressClickUntil = Date.now() + 260;
        goToPage(target);
      }
      lockedAxis = null;
    }

    viewport.addEventListener('pointerdown', onPointerDown);
    viewport.addEventListener('pointermove', onPointerMove);
    viewport.addEventListener('pointerup', onPointerEnd);
    viewport.addEventListener('pointercancel', onPointerEnd);

    return () => {
      clearLongPress();
      viewport.removeEventListener('pointerdown', onPointerDown);
      viewport.removeEventListener('pointermove', onPointerMove);
      viewport.removeEventListener('pointerup', onPointerEnd);
      viewport.removeEventListener('pointercancel', onPointerEnd);
    };
  }

  function updateSlidersInPlace(state, api) {
    if (!rootEl) return;
    const bPct = Math.round(state.brightness * 100);
    const wPct = Math.round(state.warmth * 100);

    const bFill = rootEl.querySelector('[data-fill="brightness"]');
    const bInput = rootEl.querySelector('[data-slider="brightness"]');
    const bReadout = rootEl.querySelector('[data-readout="brightness"]');
    const bZone = rootEl.querySelector('[data-zone="brightness"]');
    if (bFill) bFill.style.width = `${bPct}%`;
    if (bInput && !isSliderDragging) bInput.value = String(bPct);
    if (bReadout) bReadout.textContent = `· ${bPct}%`;
    if (bZone) bZone.textContent = api.formatBrightnessZone(state.brightness);

    const wFill = rootEl.querySelector('[data-fill="warmth"]');
    const wInput = rootEl.querySelector('[data-slider="warmth"]');
    const wReadout = rootEl.querySelector('[data-readout="warmth"]');
    if (wFill) wFill.style.width = `${wPct}%`;
    if (wInput && !isSliderDragging) wInput.value = String(wPct);
    if (wReadout) wReadout.textContent = wPct < 20 ? 'Paper' : wPct > 80 ? 'Amber' : `${wPct}%`;
  }

  function bindEvents(container, api, signal) {
    const opts = signal ? { signal } : undefined;

    container.addEventListener('click', (e) => {
      if (Date.now() < suppressClickUntil) {
        e.preventDefault();
        e.stopPropagation();
        return;
      }

      const btn = e.target.closest('[data-action]');
      if (!btn) return;
      const action = btn.getAttribute('data-action');

      if (action === 'close-shade') {
        api.setShadeOpen(false);
      } else if (action === 'cycle-app') {
        const apps = api.getAppsList();
        const cur = api.getState().activeAppId;
        const idx = apps.findIndex((a) => a.id === cur);
        const next = apps[(idx + 1) % apps.length];
        if (next) api.setActiveApp(next.id);
      } else if (action === 'page-prev') {
        goToPage(currentPage - 1);
      } else if (action === 'page-next') {
        goToPage(currentPage + 1);
      } else if (action === 'page-jump') {
        goToPage(Number(btn.getAttribute('data-page-target')));
      } else if (action === 'launch-app') {
        const appId = btn.getAttribute('data-app-id');
        const st = api.getState();
        if (appId === st.activeAppId) {
          goToPage(1);
          return;
        }
        // Anti-Ejection-Seat Guard: 2-tap confirm when active session shims are running
        if (isSessionGuarded(api) && pendingLeaveAppId !== appId) {
          clearPendingLeave();
          pendingLeaveAppId = appId;
          const activeName = st.catalog?.apps?.[st.activeAppId]?.name || st.activeAppId;
          const targetName = st.catalog?.apps?.[appId]?.name || appId;
          api.showToast(`Active shim running in ${activeName} — tap ${targetName} again to switch`);
          buildFullDom(container, api);
          pendingLeaveTimer = setTimeout(() => {
            if (pendingLeaveAppId === appId) {
              pendingLeaveAppId = null;
              if (rootEl && rootEl.parentElement) buildFullDom(rootEl.parentElement, api);
            }
          }, 2500);
          return;
        }
        clearPendingLeave();
        currentPage = 1;
        expandedTileId = null;
        api.setActiveApp(appId, { closeShade: false });
      } else if (action === 'toggle-expand') {
        e.stopPropagation();
        const tid = btn.getAttribute('data-tile-id');
        expandedTileId = expandedTileId === tid ? null : tid;
        buildFullDom(container, api);
      } else if (action === 'expand-hero') {
        const slots = api.getContextualSlots();
        const hero = slots.find((t) => t.featured) || slots[0];
        if (hero) {
          expandedTileId = expandedTileId === hero.id ? null : hero.id;
          currentPage = 1;
          buildFullDom(container, api);
        }
      } else if (action === 'edit-slot') {
        e.stopPropagation();
        const slotIdx = Number(btn.getAttribute('data-slot-index'));
        const tileId = btn.getAttribute('data-tile-id');
        api.openCustomizer(api.getState().activeAppId, slotIdx, { tileId });
      } else if (action === 'edit-ai-tile') {
        e.stopPropagation();
        const tileId = btn.getAttribute('data-tile-id');
        api.openCustomizer(api.getState().activeAppId, null, { tab: 'tune', tileId });
      } else if (action === 'open-ai') {
        const appId = btn.getAttribute('data-app-id') || api.getState().activeAppId;
        api.openCustomizer(appId, null, { tab: 'ai' });
      } else if (action === 'open-customizer') {
        api.openCustomizer(api.getState().activeAppId, 0, { tab: 'swap' });
      } else if (action === 'trigger-tile') {
        const tileId = btn.getAttribute('data-tile-id');
        const appId = btn.getAttribute('data-app-id') || api.getState().activeAppId;
        api.triggerTile(tileId, appId);
      } else if (action === 'toggle-system') {
        api.toggleSystemSetting(btn.getAttribute('data-setting'));
      }
      // Micro-widget interactive controls
      else if (action === 'widget-ring-boost') {
        const tileId = btn.getAttribute('data-tile-id');
        const cfg = api.getShimConfig(tileId);
        const nextBoost = cfg.boostBrightness === false;
        api.updateShimConfig(tileId, { boostBrightness: nextBoost, targetBrightness: nextBoost ? 1.0 : 0.65 });
      } else if (action === 'widget-ring-tone') {
        const tileId = btn.getAttribute('data-tile-id');
        const cfg = api.getShimConfig(tileId);
        const currentlyWhite = cfg.preferPaperWhiteFrontlight !== false && (cfg.amberRateTarget == null || cfg.amberRateTarget <= 280);
        api.updateShimConfig(tileId, {
          preferPaperWhiteFrontlight: !currentlyWhite,
          amberRateTarget: currentlyWhite ? 380 : 256
        });
      } else if (action === 'spotify-playpause') {
        api.updateAppData('spotify', (s) => {
          s.playing = !s.playing;
        });
      } else if (action === 'spotify-skip') {
        const sec = Number(btn.getAttribute('data-sec'));
        api.updateAppData('spotify', (s) => {
          s.positionSec = Math.max(0, Math.min(s.durationSec, s.positionSec + sec));
        });
      } else if (action === 'spotify-like') {
        api.updateAppData('spotify', (s) => {
          s.liked = !s.liked;
        });
        api.showToast(api.getState().appData.spotify.liked ? 'Saved to Liked Songs ♥' : 'Removed from Liked Songs');
      } else if (action === 'spotify-speed') {
        const spd = Number(btn.getAttribute('data-speed'));
        api.updateAppData('spotify', (s) => {
          s.speed = spd;
        });
        api.showToast(`Playback speed: ${spd}×`);
      } else if (action === 'anki-flip') {
        api.updateAppData('anki', (a) => {
          a.flipped = !a.flipped;
        });
      } else if (action === 'anki-good') {
        api.updateAppData('anki', (a) => {
          a.done = Math.min(a.target, a.done + 1);
          a.due = Math.max(0, a.due - 1);
          a.flipped = false;
          a.cardIndex = (a.cardIndex + 1) % Math.max(1, (a.cards || []).length);
        });
        api.showToast('Card marked Good (+1)');
      } else if (action === 'cal-join-zoom') {
        api.setActiveApp('zoom', { closeShade: false });
        api.showToast('Switched to Zoom · Coaching w/ Rachel');
      } else if (action === 'todoist-prio') {
        todoistDraftPriority = Number(btn.getAttribute('data-prio')) || 1;
        buildFullDom(container, api);
      } else if (action === 'widget-set-wpm') {
        const tileId = btn.getAttribute('data-tile-id');
        const wpm = Number(btn.getAttribute('data-wpm'));
        api.updateShimConfig(tileId, { targetWpm: wpm, labelPrefix: `Pacer · ${wpm} WPM` });
        api.showToast(`Reading pacer set to ${wpm} WPM`);
      } else if (action === 'email-snippet') {
        const sn = btn.getAttribute('data-snippet');
        api.addDrawerNote('email_reply_snippets', sn);
        api.showToast('Reply snippet inserted into draft');
      } else if (action === 'chatgpt-send') {
        const pr = btn.getAttribute('data-prompt');
        api.addDrawerNote('chatgpt_prompts', pr);
        api.showToast('Sent prompt template to ChatGPT');
      } else if (action === 'widget-draw-place') {
        const tileId = btn.getAttribute('data-tile-id');
        api.openCustomizer(api.getState().activeAppId, null, { tab: 'tune', tileId, drawOnGlass: 'place' });
      } else if (action === 'widget-set-dur') {
        const tileId = btn.getAttribute('data-tile-id');
        const mins = Number(btn.getAttribute('data-min'));
        api.updateShimConfig(tileId, { durationMinutes: mins });
        api.showToast(`Timer duration set to ${mins}m`);
      }
    }, opts);

    container.addEventListener('submit', (e) => {
      const formType = e.target.getAttribute('data-form');
      if (!formType) return;
      e.preventDefault();

      if (formType === 'todoist-quick') {
        const input = e.target.querySelector('[data-input="todoist-task"]');
        const text = (input && input.value ? input.value : '').trim();
        if (!text) return;
        api.updateAppData('todoist', (td) => {
          td.tasks.unshift({
            id: 't_mw_' + Date.now().toString(36),
            title: text,
            meta: 'Today · Micro-Widget',
            priority: todoistDraftPriority,
            done: false
          });
        });
        input.value = '';
        api.showToast(`Added P${todoistDraftPriority} task to Todoist Today`);
      } else if (formType === 'chatgpt-quick') {
        const input = e.target.querySelector('[data-input="chatgpt-prompt"]');
        const text = (input && input.value ? input.value : '').trim();
        if (!text) return;
        api.addDrawerNote('chatgpt_prompts', text);
        input.value = '';
        api.showToast('Sent prompt to ChatGPT');
      }
    }, opts);

    container.addEventListener('keydown', (e) => {
      if ((e.key === 'Enter' || e.key === ' ') && e.target.getAttribute('role') === 'button') {
        e.preventDefault();
        e.target.click();
      }
    }, opts);

    container.addEventListener('pointerdown', (e) => {
      if (e.target.matches('[data-slider]')) {
        beginLivePeekScrub(e.target, api);
      }
    }, opts);
    const onEndSlider = () => endLivePeekScrub(api);
    container.addEventListener('pointerup', onEndSlider, opts);
    container.addEventListener('pointercancel', onEndSlider, opts);
    window.addEventListener('pointerup', onEndSlider, opts);

    container.addEventListener('input', (e) => {
      const slider = e.target.getAttribute('data-slider');
      if (!slider) return;
      const val = Number(e.target.value);

      if (slider === 'brightness') {
        api.setBrightness(val / 100);
      } else if (slider === 'warmth') {
        api.setWarmth(val / 100);
      } else if (slider === 'widget-ring-dp') {
        const tileId = e.target.getAttribute('data-tile-id');
        const min = Number(e.target.min) || 16;
        const max = Number(e.target.max) || 96;
        const pct = Math.round(((val - min) / (max - min)) * 100);
        const fill = rootEl && rootEl.querySelector('[data-widget-ring-fill]');
        const readout = rootEl && rootEl.querySelector('[data-widget-ring-readout]');
        const preview = rootEl && rootEl.querySelector('[data-widget-ring-preview]');
        if (fill) fill.style.width = `${pct}%`;
        if (readout) readout.textContent = `${val}dp`;
        if (preview) {
          preview.style.padding = `${Math.max(2, Math.min(9, Math.round(val / 10)))}px`;
          preview.classList.add('is-lit');
        }
        if (!api.isShimActive(tileId)) {
          api.setShimActive(tileId, true);
        }
        api.updateShimConfig(tileId, { thicknessDp: val });
      } else if (slider === 'spotify-pos') {
        const sp = api.getState().appData.spotify;
        const pct = Math.min(100, Math.round((val / Math.max(1, sp.durationSec)) * 100));
        const fill = rootEl && rootEl.querySelector('[data-spotify-fill]');
        const timeEl = rootEl && rootEl.querySelector('[data-spotify-time]');
        if (fill) fill.style.width = `${pct}%`;
        if (timeEl) timeEl.textContent = `${formatSec(val)} / ${formatSec(sp.durationSec)}`;
        api.updateAppData('spotify', (s) => {
          s.positionSec = val;
        });
      } else if (slider === 'widget-mask-opacity') {
        const tileId = e.target.getAttribute('data-tile-id');
        const fill = rootEl && rootEl.querySelector('[data-mask-fill]');
        const readout = rootEl && rootEl.querySelector('[data-mask-readout]');
        if (fill) fill.style.width = `${val}%`;
        if (readout) readout.textContent = `${val}%`;
        if (!api.isShimActive(tileId)) {
          api.setShimActive(tileId, true);
        }
        api.updateShimConfig(tileId, { opacity: val / 100 });
      }
    }, opts);
  }

  function buildFullDom(container, api) {
    if (dragCleanup) {
      dragCleanup();
      dragCleanup = null;
    }

    const state = api.getState();
    const activeApp = state.catalog && state.catalog.apps ? state.catalog.apps[state.activeAppId] : null;
    const appName = activeApp ? activeApp.name : 'App';
    const bPct = Math.round(state.brightness * 100);
    const wPct = Math.round(state.warmth * 100);

    container.innerHTML = `
      <section class="pabc-shade perm-c-shade" aria-label="Sol:OS Quick Settings — Expandable Live Micro-Widget Deck">
        <header class="pabc-header">
          <div class="pabc-header-left">
            <span class="pabc-clock">${esc(api.formatTime())}</span>
            <span class="pabc-date">${esc(api.formatDate())}</span>
          </div>
          <div class="pabc-header-right">
            <button type="button" class="pabc-app-pill" data-action="cycle-app" title="Switch foreground app">
              ${api.icon(activeApp ? activeApp.icon : 'sparkles', 13)}
              <span>${esc(appName)}</span>
              ${activeApp && activeApp.accentTag ? `<span class="pabc-app-pill-tag">· ${esc(activeApp.accentTag)}</span>` : ''}
            </button>
            <span class="pabc-battery" title="Battery: plenty · 86%">
              ${api.icon('battery', 15)}
              <span>plenty ·</span>
              <span class="pabc-battery-pct">86%</span>
            </span>
            <button type="button" class="pabc-icon-btn" data-action="close-shade" title="Close Quick Settings" aria-label="Close Quick Settings">
              ${api.icon('chevron_up', 14)}
            </button>
          </div>
        </header>

        <div class="pabc-sliders" data-scrub-group="sliders">
          <div class="pabc-slider-card">
            <div class="pabc-slider-meta">
              <span class="pabc-slider-label">${api.icon('sun', 13)} Light</span>
              <span>
                <span class="pabc-slider-zone" data-zone="brightness">${esc(api.formatBrightnessZone(state.brightness))}</span>
                <span class="pabc-slider-readout" data-readout="brightness">· ${bPct}%</span>
              </span>
            </div>
            <div class="pabc-range-wrap">
              <div class="pabc-range-track"><div class="pabc-range-fill" data-fill="brightness" style="width:${bPct}%"></div></div>
              <input type="range" class="pabc-range-input" data-slider="brightness" min="0" max="100" value="${bPct}" aria-label="Frontlight Brightness">
            </div>
          </div>

          <div class="pabc-slider-card">
            <div class="pabc-slider-meta">
              <span class="pabc-slider-label">${api.icon('warmth', 13)} Amber Warmth</span>
              <span class="pabc-slider-readout" data-readout="warmth">${wPct < 20 ? 'Paper' : wPct > 80 ? 'Amber' : `${wPct}%`}</span>
            </div>
            <div class="pabc-range-wrap">
              <div class="pabc-range-track"><div class="pabc-range-fill" data-fill="warmth" style="width:${wPct}%"></div></div>
              <input type="range" class="pabc-range-input" data-slider="warmth" min="0" max="100" value="${wPct}" aria-label="Amber Frontlight Warmth">
            </div>
          </div>
        </div>

        <div class="pabc-split" data-scrub-group="split">
          <div class="pabc-pane">
            <div class="pabc-pane-head">
              <span class="pabc-eyebrow" data-left-title>${getPageTitle(currentPage, activeApp)}</span>
              <div class="pabc-pager-nav">
                <button type="button" class="pabc-nav-arrow" data-action="page-prev" aria-label="Previous page" ${currentPage <= 0 ? 'disabled' : ''}>
                  ${api.icon('chevron_left', 13)}
                </button>
                <div class="pabc-dots" role="tablist" aria-label="Micro-widget pages">
                  <button type="button" class="pabc-dot ${currentPage === 0 ? 'is-active' : ''}" data-action="page-jump" data-page-target="0" data-page-dot="0" role="tab" aria-label="Switch App Launchers"></button>
                  <button type="button" class="pabc-dot ${currentPage === 1 ? 'is-active' : ''}" data-action="page-jump" data-page-target="1" data-page-dot="1" role="tab" aria-label="${esc(appName)} Micro-Widgets"></button>
                  <button type="button" class="pabc-dot ${currentPage === 2 ? 'is-active' : ''}" data-action="page-jump" data-page-target="2" data-page-dot="2" role="tab" aria-label="Custom AI Shims"></button>
                </div>
                <button type="button" class="pabc-nav-arrow" data-action="page-next" aria-label="Next page" ${currentPage >= 2 ? 'disabled' : ''}>
                  ${api.icon('chevron_right', 13)}
                </button>
              </div>
            </div>

            <div class="pabc-carousel-viewport" data-carousel-viewport>
              <div class="pabc-carousel-track" data-carousel-track style="transform:translate3d(${-currentPage * 100}%, 0, 0)">
                ${renderPinnedPage(api, appName)}
                ${renderContextualPage(api, state.activeAppId)}
                ${renderAiPage(api, activeApp)}
              </div>
            </div>

            <div class="pabc-swipe-hint">
              <span>Tap ⌄ on any tile to morph 2×1 live</span>
              <button type="button" class="pabc-page-tab ${expandedTileId ? 'is-active' : ''}" data-action="expand-hero">
                ${expandedTileId ? 'Collapse' : 'Expand Hero'}
              </button>
            </div>
          </div>

          <div class="pabc-divider" aria-hidden="true"></div>

          <div class="pabc-pane" data-system-pane>
            <div class="pabc-pane-head">
              <span class="pabc-eyebrow"><strong>System</strong></span>
              <span class="pabc-anchored-tag">Anchored</span>
            </div>
            <div class="pabc-grid-2x3" data-system-grid>
              ${renderSystemGrid(api)}
            </div>
          </div>
        </div>

        <footer class="pabc-footer">
          <button type="button" class="pabc-pill-btn" data-action="open-customizer">
            ${api.icon('sparkles', 12)}
            <span>Customize / + AI</span>
          </button>
          <span class="pabc-footer-hint">Strict row-order morph · Live-Peek optical scrub</span>
        </footer>
      </section>
    `;

    rootEl = container.firstElementChild;
    const viewport = rootEl.querySelector('[data-carousel-viewport]');
    const track = rootEl.querySelector('[data-carousel-track]');
    if (viewport && track) {
      dragCleanup = attachSwipePhysics(viewport, track);
    }
  }

  window.SolOSProto.registerPermutation('c', {
    name: 'Live Micro-Widgets',
    shortName: 'C · Micro-Widgets',
    tagline: 'Collapsed calm 2×3 deck where any tile morphs 2×1 in strict row order',

    render(container, api) {
      activeApi = api;
      const st = api.getState();
      lastAppId = st.activeAppId;
      lastShadeOpen = st.shadeOpen;
      currentPage = 1;
      expandedTileId = null; // Wave 2: Serene collapsed 2x3 at rest
      clearPendingLeave();

      if (eventsAbort) eventsAbort.abort();
      eventsAbort = new AbortController();
      bindEvents(container, api, eventsAbort.signal);
      buildFullDom(container, api);
    },

    onStateChange(state, api) {
      activeApi = api;
      if (!rootEl) return;

      // Reset to Page 1 whenever shade re-opens (false -> true) or active app switches
      const shadeJustOpened = state.shadeOpen && lastShadeOpen === false;
      const appChanged = state.activeAppId !== lastAppId;
      if (shadeJustOpened) {
        currentPage = 1;
        clearPendingLeave();
      }
      if (appChanged) {
        lastAppId = state.activeAppId;
        currentPage = 1;
        expandedTileId = null;
        clearPendingLeave();
      }
      lastShadeOpen = state.shadeOpen;

      const activeEl = document.activeElement;
      const hasFocusedInput =
        activeEl && rootEl.contains(activeEl) && activeEl.tagName === 'INPUT' && activeEl.type === 'text';
      if (isSliderDragging || hasFocusedInput) {
        updateSlidersInPlace(state, api);
        return;
      }

      const container = rootEl.parentElement;
      if (container) buildFullDom(container, api);
    },

    onKeyDown(e) {
      const tag = e.target && e.target.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || e.target?.isContentEditable) return;
      if (e.key === 'ArrowLeft') {
        e.preventDefault();
        goToPage(currentPage - 1);
      } else if (e.key === 'ArrowRight') {
        e.preventDefault();
        goToPage(currentPage + 1);
      }
    },

    destroy() {
      if (dragCleanup) {
        dragCleanup();
        dragCleanup = null;
      }
      if (eventsAbort) {
        eventsAbort.abort();
        eventsAbort = null;
      }
      if (scrubReleaseTimer) {
        clearTimeout(scrubReleaseTimer);
        scrubReleaseTimer = null;
      }
      if (activeApi && typeof activeApi.setShadePeek === 'function') {
        activeApi.setShadePeek(false);
      }
      clearLongPress();
      clearPendingLeave();
      rootEl = null;
    }
  });
})();
