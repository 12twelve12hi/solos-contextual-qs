/**
 * Sol:OS Contextual Quick Settings — Permutation D: Thumb-Arc Spine & Edge Rail (Wave 2)
 * - 1:1 Vertical Lockstep: Left-Edge Thumb Spine (38px) translates the Left-6 tile track VERTICALLY!
 * - Zero horizontal dot clash · Distinct Page-0 External Launcher grammar (`↗` + 2-tap active-session guard)
 * - Resets to Page 1 on shade re-open · Live-Peek optical scrubbing (`api.setShadePeek('scrub')`)
 * - Zero-focus-drop in-place Quick-Tune Pill Strip nudges + Sol:OS Verbal Battery
 */
(function () {
  function esc(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function shortSpineName(appName) {
    const clean = (appName || 'APP').trim().toUpperCase();
    if (clean.length <= 4) return clean;
    if (clean === 'TODOIST') return 'TODO';
    if (clean === 'CALENDAR') return 'CAL';
    if (clean === 'SPOTIFY') return 'SPOT';
    if (clean === 'CHATGPT') return 'GPT';
    if (clean === 'KINDLE') return 'READ';
    return clean.slice(0, 4);
  }

  let mountEl = null;
  let currentApi = null;
  let currentPage = 1; // Active App Contextual by default
  let lastAppId = null;
  let prevShadeOpen = false;
  let confirmLeaveAppId = null;
  let confirmLeaveTimer = null;
  let peekReleaseTimer = null;
  let longPressTimer = null;
  let suppressNextClick = false;
  let cleanupFns = [];

  function runCleanups() {
    while (cleanupFns.length) {
      try { cleanupFns.pop()(); } catch (_) {}
    }
  }

  function clearConfirmLeave() {
    confirmLeaveAppId = null;
    if (confirmLeaveTimer) { clearTimeout(confirmLeaveTimer); confirmLeaveTimer = null; }
  }

  function setPage(pageIdx, animate) {
    const clamped = Math.max(0, Math.min(2, pageIdx));
    currentPage = clamped;
    if (!mountEl) return;

    const vtrack = mountEl.querySelector('.sol-pd-vtrack');
    const thumb = mountEl.querySelector('.sol-pd-spine-thumb');
    const eyebrow = mountEl.querySelector('[data-pd-page-title]');

    if (vtrack) {
      vtrack.classList.toggle('is-dragging', animate === false);
      vtrack.style.transform = `translate3d(0, -${(clamped * 100) / 3}%, 0)`;
    }
    if (thumb) {
      thumb.style.transform = `translate3d(0, ${clamped * 100}%, 0)`;
    }
    mountEl.querySelectorAll('.sol-pd-spine-stop').forEach((btn, idx) => {
      btn.classList.toggle('is-active', idx === clamped);
      btn.setAttribute('aria-pressed', String(idx === clamped));
    });
    if (eyebrow && currentApi) {
      const st = currentApi.getState();
      const app = st.catalog?.apps?.[st.activeAppId];
      const names = ['SWITCH APP ↗', `${app ? app.name : st.activeAppId} SHIMS`, 'CUSTOM AI SHIMS'];
      eyebrow.textContent = names[clamped];
    }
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

  function renderTile(api, tile, opts) {
    const isCtx = opts && opts.contextual;
    const slotIndex = opts ? opts.slotIndex : null;
    const isActive = Boolean(tile.isActive);
    const sub = tile.liveSubtitle || tile.subtitle || '';
    const isTunable = tile.shim && ['light_ring', 'overlay_bar', 'focus_mask', 'view_transform', 'micro_applet', 'voice_commander', 'cross_app_pipe'].includes(tile.shim.type);
    const pTag = resolvePillarTag(api, tile);

    return `
      <div
        class="sol-de-tile ${isActive ? 'is-active' : ''} ${tile.featured ? 'is-featured' : ''}"
        role="button"
        tabindex="0"
        data-pd-tile="${esc(tile.id)}"
        ${slotIndex !== null ? `data-pd-slot="${slotIndex}"` : ''}
        ${isCtx ? 'data-pd-ctx="1"' : ''}
        aria-pressed="${tile.toggleable ? String(isActive) : 'false'}"
        title="${esc(tile.description || tile.label)}"
      >
        <div class="sol-de-tile-top">
          <span class="sol-de-tile-icon">${api.icon(tile.icon, 18)}</span>
          <span class="sol-de-tile-badges">
            ${tile.source === 'ai' ? '<span class="sol-de-ai-tag">AI</span>' : `<span class="sol-pillar-badge" data-pillar="${esc(pTag.pillar)}">${esc(pTag.tag)}</span>`}
            ${isActive ? '<span class="sol-de-live-dot" aria-hidden="true"></span>' : ''}
            ${isCtx ? `
              <button
                type="button"
                class="sol-de-tile-edit"
                data-pd-edit-slot="${slotIndex}"
                data-pd-edit-tile="${esc(tile.id)}"
                data-pd-edit-tab="${isActive && isTunable ? 'tune' : 'swap'}"
                aria-label="Customize ${esc(tile.label)}"
                title="${isActive && isTunable ? 'Tune parameters' : 'Swap or customize slot'}"
              >${api.icon(isActive && isTunable ? 'sliders' : 'more', 14)}</button>
            ` : ''}
          </span>
        </div>
        <div class="sol-de-tile-text">
          <div class="sol-de-tile-label">${esc(tile.label)}</div>
          <div class="sol-de-tile-sub" data-pd-tile-sub="${esc(tile.id)}">${esc(sub)}</div>
        </div>
      </div>
    `;
  }

  function renderQuickTuneStrip(api, activeApp) {
    const activeShims = api.getActiveShimsForApp(activeApp.id);
    if (!activeShims.length) {
      const hero = api.getContextualSlots(activeApp.id)[0];
      return `
        <div class="sol-pd-qt-empty">
          <span class="sol-pd-qt-hint">
            ${api.icon('sliders', 13)}
            <span>Quick-Tune Strip · Active ${esc(activeApp.name)} shims dock here</span>
          </span>
          ${hero ? `
            <button type="button" class="sol-de-pill-btn" data-pd-quick-trigger="${esc(hero.id)}">
              ${api.icon(hero.icon, 12)} Try ${esc(hero.label)}
            </button>
          ` : ''}
        </div>
      `;
    }

    return activeShims
      .map((entry) => {
        const tile = api.getTileById(entry.tileId, entry.appId) || entry.tile;
        const cfg = Object.assign({}, tile.shim?.config || {}, entry.config || {});
        const type = tile.shim?.type || 'quick_action';

        if (type === 'light_ring') {
          const dp = Number(cfg.thicknessDp ?? 36);
          const pct = Math.round(Number(cfg.targetBrightness ?? 1.0) * 100);
          return `
            <div class="sol-pd-qt-pill is-hero">
              <span class="sol-pd-qt-info">
                ${api.icon('light_ring', 14)}
                <span>${esc(tile.label)}</span>
                <span class="sol-pd-qt-metrics" data-pd-qt-metric="${esc(tile.id)}">· ${dp}dp · ${pct}%</span>
              </span>
              <span class="sol-pd-qt-controls">
                <button type="button" class="sol-pd-qt-btn" data-pd-nudge="${esc(tile.id)}" data-key="thicknessDp" data-delta="-8" aria-label="Decrease ring width">−</button>
                <button type="button" class="sol-pd-qt-btn" data-pd-nudge="${esc(tile.id)}" data-key="thicknessDp" data-delta="8" aria-label="Increase ring width">+</button>
                <button type="button" class="sol-pd-qt-btn" data-pd-open-tune="${esc(tile.id)}" aria-label="Tune Light Ring" title="Open Live-Glass sliders">${api.icon('sliders', 12)}</button>
                <button type="button" class="sol-pd-qt-btn is-off" data-pd-shim-off="${esc(tile.id)}">Off</button>
              </span>
            </div>
          `;
        }

        if (type === 'overlay_bar') {
          const mins = Number(cfg.durationMinutes ?? 25);
          return `
            <div class="sol-pd-qt-pill">
              <span class="sol-pd-qt-info">
                ${api.icon(tile.icon, 14)}
                <span>${esc(tile.label)}</span>
                <span class="sol-pd-qt-metrics" data-pd-qt-metric="${esc(tile.id)}">· ${mins}m</span>
              </span>
              <span class="sol-pd-qt-controls">
                <button type="button" class="sol-pd-qt-btn" data-pd-nudge="${esc(tile.id)}" data-key="durationMinutes" data-delta="-5">−5m</button>
                <button type="button" class="sol-pd-qt-btn" data-pd-nudge="${esc(tile.id)}" data-key="durationMinutes" data-delta="5">+5m</button>
                <button type="button" class="sol-pd-qt-btn is-off" data-pd-shim-off="${esc(tile.id)}">Off</button>
              </span>
            </div>
          `;
        }

        if (type === 'focus_mask') {
          const pct = Math.round(Number(cfg.opacity ?? 0.55) * 100);
          return `
            <div class="sol-pd-qt-pill">
              <span class="sol-pd-qt-info">
                ${api.icon(tile.icon, 14)}
                <span>${esc(tile.label)}</span>
                <span class="sol-pd-qt-metrics" data-pd-qt-metric="${esc(tile.id)}">· ${pct}%</span>
              </span>
              <span class="sol-pd-qt-controls">
                <button type="button" class="sol-pd-qt-btn" data-pd-nudge="${esc(tile.id)}" data-key="opacity" data-delta="-0.1">−</button>
                <button type="button" class="sol-pd-qt-btn" data-pd-nudge="${esc(tile.id)}" data-key="opacity" data-delta="0.1">+</button>
                <button type="button" class="sol-pd-qt-btn is-off" data-pd-shim-off="${esc(tile.id)}">Off</button>
              </span>
            </div>
          `;
        }

        if (type === 'view_transform' || type === 'micro_applet') {
          return `
            <div class="sol-pd-qt-pill">
              <span class="sol-pd-qt-info">
                ${api.icon(tile.icon, 14)}
                <span>${esc(tile.label)}</span>
                <span class="sol-pd-qt-metrics">· ${type === 'micro_applet' ? 'APPLET' : 'LENS'}</span>
              </span>
              <span class="sol-pd-qt-controls">
                <button type="button" class="sol-pd-qt-btn" data-pd-draw-place="${esc(tile.id)}" title="Draw on Glass to place &amp; resize">✎ Place</button>
                <button type="button" class="sol-pd-qt-btn is-off" data-pd-shim-off="${esc(tile.id)}">Off</button>
              </span>
            </div>
          `;
        }

        return `
          <div class="sol-pd-qt-pill">
            <span class="sol-pd-qt-info">
              ${api.icon(tile.icon, 14)}
              <span>${esc(tile.label)}</span>
              <span class="sol-pd-qt-metrics">· Active</span>
            </span>
            <span class="sol-pd-qt-controls">
              <button type="button" class="sol-pd-qt-btn" data-pd-open-tune="${esc(tile.id)}">Tune</button>
              <button type="button" class="sol-pd-qt-btn is-off" data-pd-shim-off="${esc(tile.id)}">Off</button>
            </span>
          </div>
        `;
      })
      .join('');
  }

  function renderHtml(api) {
    const state = api.getState();
    const activeApp = (state.catalog && state.catalog.apps[state.activeAppId]) || {
      id: 'zoom',
      name: 'Zoom',
      icon: 'video',
      accentTag: ''
    };
    const pinnedApps = api.getPinnedApps();
    const contextualSlots = api.getContextualSlots(activeApp.id);
    const customShims = api.getCustomShims(activeApp.id);
    const systemSettings = api.getSystemSettings();
    const activeCount = api.getActiveShimsForApp(activeApp.id).length;

    const brightnessPct = Math.round((state.brightness ?? 0.58) * 100);
    const warmthPct = Math.round((state.warmth ?? 0.42) * 100);
    const zone = api.formatBrightnessZone(state.brightness ?? 0.58);
    const pageTitles = ['SWITCH APP ↗', `${activeApp.name} SHIMS`, 'CUSTOM AI SHIMS'];

    const aiTilesHtml = customShims
      .slice(0, 5)
      .map((t) => renderTile(api, t, { contextual: false }))
      .join('');
    const addAiTileHtml = `
      <div class="sol-de-tile is-ai-add" role="button" tabindex="0" data-pd-open-ai="1" aria-label="Ask Daylight AI to create a custom shim">
        <span class="sol-de-tile-icon">${api.icon('sparkles', 18)}</span>
        <div class="sol-de-tile-label">+ Ask AI</div>
        <div class="sol-de-tile-sub">Forge for ${esc(activeApp.name)}</div>
      </div>
    `;

    return `
      <section class="sol-pd-panel" aria-label="Sol:OS Thumb-Arc Spine Quick Settings">
        <header class="sol-de-header">
          <div class="sol-de-timeblock">
            <span class="sol-de-clock">${esc(api.formatTime())}</span>
            <span class="sol-de-date">${esc(api.formatDate())}</span>
          </div>
          <div class="sol-de-header-right">
            <button type="button" class="sol-de-app-pill" data-pd-cycle-app="1" title="Switch simulated foreground app">
              ${api.icon(activeApp.icon, 13)}
              <span>${esc(activeApp.name)}</span>
              ${activeApp.accentTag ? `<span class="sol-de-app-pill-tag">${esc(activeApp.accentTag)}</span>` : ''}
            </button>
            <span class="sol-de-battery" title="DC1 Battery">plenty · 86%</span>
            <button type="button" class="sol-de-icon-btn" data-pd-close-shade="1" aria-label="Close Quick Settings" title="Close Shade">
              ${api.icon('chevron_up', 15)}
            </button>
          </div>
        </header>

        <div class="sol-de-sliders">
          <label class="sol-de-slider-card" data-pd-slider-wrap="brightness">
            <div class="sol-de-slider-meta">
              <span class="sol-de-slider-label" data-pd-light-label="1">${api.icon('sun', 12)} Light · ${brightnessPct}%</span>
              <span class="sol-de-slider-zone" data-pd-light-zone="1">${esc(zone)}</span>
            </div>
            <input type="range" class="sol-de-range" min="0" max="100" value="${brightnessPct}" data-pd-slider="brightness" aria-label="Frontlight brightness" />
          </label>
          <label class="sol-de-slider-card" data-pd-slider-wrap="warmth">
            <div class="sol-de-slider-meta">
              <span class="sol-de-slider-label">${api.icon('warmth', 12)} Warmth</span>
              <span class="sol-de-slider-zone" data-pd-warmth-zone="1">${warmthPct <= 10 ? 'paper white' : warmthPct >= 85 ? 'pure amber' : `${warmthPct}% amber`}</span>
            </div>
            <input type="range" class="sol-de-range" min="0" max="100" value="${warmthPct}" data-pd-slider="warmth" aria-label="Amber frontlight warmth" />
          </label>
        </div>

        <div class="sol-de-split">
          <div class="sol-pd-left-wrap">
            <!-- Slim 38px Vertical Left-Edge Spine Rail (1:1 Lockstep with Vertical Tile Track) -->
            <div class="sol-pd-spine" role="group" aria-label="Vertical Thumb-Arc Page Spine Rail" title="Slide thumb vertically along spine to scroll pages">
              <div class="sol-pd-spine-thumb" style="transform:translate3d(0, ${currentPage * 100}%, 0);"></div>
              <button type="button" class="sol-pd-spine-stop ${currentPage === 0 ? 'is-active' : ''}" data-pd-spine-page="0" aria-pressed="${currentPage === 0}">
                ${api.icon('layers', 13)}
                <span class="sol-pd-spine-stop-text">APPS</span>
              </button>
              <button type="button" class="sol-pd-spine-stop ${currentPage === 1 ? 'is-active' : ''}" data-pd-spine-page="1" aria-pressed="${currentPage === 1}">
                ${api.icon(activeApp.icon, 13)}
                <span class="sol-pd-spine-stop-text">${esc(shortSpineName(activeApp.name))}</span>
                ${activeCount > 0 ? `<span class="sol-pd-spine-count">${activeCount}</span>` : ''}
              </button>
              <button type="button" class="sol-pd-spine-stop ${currentPage === 2 ? 'is-active' : ''}" data-pd-spine-page="2" aria-pressed="${currentPage === 2}">
                ${api.icon('sparkles', 13)}
                <span class="sol-pd-spine-stop-text">AI</span>
                ${customShims.length > 0 ? `<span class="sol-pd-spine-count">${customShims.length}</span>` : ''}
              </button>
            </div>

            <!-- Left-6 2x3 Vertical Lockstep Pager -->
            <div class="sol-pd-pager-col">
              <div class="sol-de-zone-head">
                <span class="sol-de-eyebrow" data-pd-page-title="1">${esc(pageTitles[currentPage])}</span>
                <span class="sol-de-eyebrow">↕ SPINE</span>
              </div>

              <div class="sol-pd-vviewport">
                <div class="sol-pd-vtrack" style="transform:translate3d(0, -${(currentPage * 100) / 3}%, 0);">
                  <!-- Page 0: Distinct External App Launchers -->
                  <div class="sol-pd-vpage">
                    <div class="sol-de-grid">
                      ${pinnedApps.map((p) => {
                        const isConfirming = confirmLeaveAppId === p.appId;
                        return `
                          <div
                            class="sol-de-tile is-launcher ${p.isCurrent ? 'is-current-app' : ''} ${isConfirming ? 'is-confirm-leave' : ''}"
                            role="button"
                            tabindex="0"
                            data-pd-pin-app="${esc(p.appId)}"
                          >
                            <div class="sol-de-tile-top">
                              <span class="sol-de-launcher-squircle">${api.icon(p.icon, 15)}</span>
                              <span class="sol-de-launch-arrow">${p.isCurrent ? 'OPEN' : '↗'}</span>
                            </div>
                            <div class="sol-de-tile-text">
                              <div class="sol-de-tile-label">${esc(isConfirming ? `Leave ${activeApp.name}?` : p.label)}</div>
                              <div class="sol-de-tile-sub">${esc(isConfirming ? `Tap again → ${p.label} ↗` : p.subtitle)}</div>
                            </div>
                          </div>
                        `;
                      }).join('')}
                    </div>
                  </div>

                  <!-- Page 1: Active App Contextual Shortcuts -->
                  <div class="sol-pd-vpage">
                    <div class="sol-de-grid">
                      ${contextualSlots.map((t, idx) => renderTile(api, t, { contextual: true, slotIndex: idx })).join('')}
                    </div>
                  </div>

                  <!-- Page 2: Custom AI Shims -->
                  <div class="sol-pd-vpage">
                    <div class="sol-de-grid">
                      ${aiTilesHtml}
                      ${addAiTileHtml}
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="sol-de-divider" aria-hidden="true"></div>

          <!-- Anchored Right-6 System Settings -->
          <div class="sol-de-zone-right">
            <div class="sol-de-zone-head">
              <span class="sol-de-eyebrow">System</span>
              <span class="sol-de-eyebrow">ANCHORED</span>
            </div>
            <div class="sol-de-grid">
              ${systemSettings.map((s) => `
                <button
                  type="button"
                  class="sol-de-tile ${s.active ? 'is-active' : ''}"
                  data-pd-sys="${esc(s.settingKey)}"
                  aria-pressed="${s.active}"
                >
                  <div class="sol-de-tile-top">
                    <span class="sol-de-tile-icon">${api.icon(s.icon, 17)}</span>
                    ${s.active ? '<span class="sol-de-live-dot" aria-hidden="true"></span>' : ''}
                  </div>
                  <div class="sol-de-tile-text">
                    <div class="sol-de-tile-label">${esc(s.label)}</div>
                    <div class="sol-de-tile-sub">${esc(s.currentSubtitle)}</div>
                  </div>
                </button>
              `).join('')}
            </div>
          </div>
        </div>

        <!-- Bottom Quick-Tune Pill Strip -->
        <div class="sol-pd-quicktune" data-pd-quicktune="1" aria-label="Active Shim Quick-Tune Strip">
          ${renderQuickTuneStrip(api, activeApp)}
        </div>

        <footer class="sol-de-footer-bar">
          <button type="button" class="sol-de-pill-btn" data-pd-open-ai="1">
            ${api.icon('sparkles', 12)} Customize / Ask AI
          </button>
          <span style="font-family:var(--font-mono,monospace);font-size:10px;color:var(--de-sub);">Thumb-Slide Spine ↕ · ↑/↓</span>
        </footer>
      </section>
    `;
  }

  function wireInteractions(container, api) {
    runCleanups();
    const panel = container.querySelector('.sol-pd-panel');
    if (!panel) return;

    const spine = panel.querySelector('.sol-pd-spine');
    const spineThumb = panel.querySelector('.sol-pd-spine-thumb');
    const vtrack = panel.querySelector('.sol-pd-vtrack');
    const vviewport = panel.querySelector('.sol-pd-vviewport');

    // 1. Vertical Spine Rail thumb-slide scrubbing (1:1 lockstep with vertical tile track!)
    if (spine && spineThumb && vtrack) {
      let scrubbing = false;
      let moved = false;
      let startY = 0;

      const onSpineDown = (e) => {
        if (e.button !== 0 && e.pointerType === 'mouse') return;
        scrubbing = true;
        moved = false;
        startY = e.clientY;
        try { spine.setPointerCapture(e.pointerId); } catch (_) {}
      };

      const onSpineMove = (e) => {
        if (!scrubbing) return;
        if (Math.abs(e.clientY - startY) > 6) moved = true;
        if (!moved) return;

        spine.classList.add('is-scrubbing');
        vtrack.classList.add('is-dragging');
        const rect = spine.getBoundingClientRect();
        const rel = Math.max(0, Math.min(1, (e.clientY - rect.top) / Math.max(1, rect.height)));
        const continuousPage = Math.max(0, Math.min(2, rel * 3 - 0.5));
        spineThumb.style.transform = `translate3d(0, ${continuousPage * 100}%, 0)`;
        vtrack.style.transform = `translate3d(0, -${(continuousPage * 100) / 3}%, 0)`;

        const nearest = Math.round(continuousPage);
        spine.querySelectorAll('.sol-pd-spine-stop').forEach((btn, idx) => {
          btn.classList.toggle('is-active', idx === nearest);
        });
      };

      const onSpineUp = (e) => {
        if (!scrubbing) return;
        scrubbing = false;
        spine.classList.remove('is-scrubbing');
        vtrack.classList.remove('is-dragging');
        if (moved) {
          const rect = spine.getBoundingClientRect();
          const rel = Math.max(0, Math.min(1, (e.clientY - rect.top) / Math.max(1, rect.height)));
          const target = Math.max(0, Math.min(2, Math.floor(rel * 3)));
          setPage(target, true);
          suppressNextClick = true;
          setTimeout(() => { suppressNextClick = false; }, 60);
        }
      };

      spine.addEventListener('pointerdown', onSpineDown);
      spine.addEventListener('pointermove', onSpineMove);
      spine.addEventListener('pointerup', onSpineUp);
      spine.addEventListener('pointercancel', onSpineUp);
    }

    // 2. Vertical pointer-drag swipe directly on Left-6 viewport (1:1 synchronized with spine!)
    if (vviewport && vtrack && spineThumb && spine) {
      let dragging = false;
      let startY = 0;
      let dy = 0;
      let locked = false;

      const onDown = (e) => {
        if (e.target.closest('button')) return;
        dragging = true;
        locked = false;
        dy = 0;
        startY = e.clientY;
      };

      const onMove = (e) => {
        if (!dragging) return;
        const curDy = e.clientY - startY;
        if (!locked && Math.abs(curDy) > 10) {
          locked = true;
          if (longPressTimer) { clearTimeout(longPressTimer); longPressTimer = null; }
          vtrack.classList.add('is-dragging');
          spine.classList.add('is-scrubbing');
        }
        if (!locked) return;

        dy = curDy;
        const h = Math.max(1, vviewport.clientHeight);
        const continuous = Math.max(-0.18, Math.min(2.18, currentPage - dy / h));
        vtrack.style.transform = `translate3d(0, -${(continuous * 100) / 3}%, 0)`;
        spineThumb.style.transform = `translate3d(0, ${Math.max(0, Math.min(2, continuous)) * 100}%, 0)`;
      };

      const onUp = () => {
        if (!dragging) return;
        dragging = false;
        if (!locked) return;
        spine.classList.remove('is-scrubbing');
        vtrack.classList.remove('is-dragging');
        const h = Math.max(1, vviewport.clientHeight);
        let next = currentPage;
        // Higher threshold (0.28) when crossing up into Page 0 App Launchers!
        const upThresh = currentPage === 1 ? h * 0.28 : h * 0.2;
        if (dy < -h * 0.2) next = Math.min(2, currentPage + 1);
        else if (dy > upThresh) next = Math.max(0, currentPage - 1);
        setPage(next, true);
        suppressNextClick = true;
        setTimeout(() => { suppressNextClick = false; }, 60);
      };

      vviewport.addEventListener('pointerdown', onDown);
      window.addEventListener('pointermove', onMove);
      window.addEventListener('pointerup', onUp);
      window.addEventListener('pointercancel', onUp);
      cleanupFns.push(() => {
        window.removeEventListener('pointermove', onMove);
        window.removeEventListener('pointerup', onUp);
        window.removeEventListener('pointercancel', onUp);
      });
    }

    // 3. Long-press on contextual tiles opens Customize/AI modal
    panel.addEventListener('pointerdown', (e) => {
      const tileEl = e.target.closest('[data-pd-ctx="1"]');
      if (!tileEl || e.target.closest('[data-pd-edit-slot]')) return;
      const slotIdx = Number(tileEl.getAttribute('data-pd-slot'));
      const tileId = tileEl.getAttribute('data-pd-tile');
      longPressTimer = setTimeout(() => {
        longPressTimer = null;
        suppressNextClick = true;
        api.openCustomizer(api.getState().activeAppId, slotIdx, { tab: 'swap', tileId });
        setTimeout(() => { suppressNextClick = false; }, 120);
      }, 420);
    });

    const cancelLP = () => { if (longPressTimer) { clearTimeout(longPressTimer); longPressTimer = null; } };
    panel.addEventListener('pointerup', cancelLP);
    panel.addEventListener('pointerleave', cancelLP);
    panel.addEventListener('pointercancel', cancelLP);

    // 4. Unified click handler
    panel.addEventListener('click', (e) => {
      if (suppressNextClick) return;
      const state = api.getState();

      const editBtn = e.target.closest('[data-pd-edit-slot]');
      if (editBtn) {
        e.stopPropagation();
        const slot = Number(editBtn.getAttribute('data-pd-edit-slot'));
        const tileId = editBtn.getAttribute('data-pd-edit-tile');
        const tab = editBtn.getAttribute('data-pd-edit-tab') || 'swap';
        api.openCustomizer(state.activeAppId, slot, { tab, tileId });
        return;
      }

      const spineBtn = e.target.closest('[data-pd-spine-page]');
      if (spineBtn) {
        setPage(Number(spineBtn.getAttribute('data-pd-spine-page')), true);
        return;
      }

      // Page-0 External App Launcher with 2-Tap Guard when active session shims are running!
      const pinApp = e.target.closest('[data-pd-pin-app]');
      if (pinApp) {
        const targetApp = pinApp.getAttribute('data-pd-pin-app');
        if (targetApp === state.activeAppId) {
          clearConfirmLeave();
          setPage(1, true);
          return;
        }
        const guarded = typeof api.isSessionGuardActive === 'function' && api.isSessionGuardActive(state.activeAppId);
        if (guarded && confirmLeaveAppId !== targetApp) {
          confirmLeaveAppId = targetApp;
          if (confirmLeaveTimer) clearTimeout(confirmLeaveTimer);
          confirmLeaveTimer = setTimeout(() => {
            confirmLeaveAppId = null;
            if (mountEl) render(mountEl, api);
          }, 2500);
          api.showToast(`Active session running — tap ${state.catalog?.apps?.[targetApp]?.name || targetApp} again to switch ↗`);
          render(mountEl, api);
          return;
        }
        clearConfirmLeave();
        api.setActiveApp(targetApp, { closeShade: false });
        setPage(1, true);
        return;
      }

      const tileEl = e.target.closest('[data-pd-tile]');
      if (tileEl) {
        api.triggerTile(tileEl.getAttribute('data-pd-tile'), state.activeAppId);
        return;
      }

      const sysBtn = e.target.closest('[data-pd-sys]');
      if (sysBtn) {
        api.toggleSystemSetting(sysBtn.getAttribute('data-pd-sys'));
        return;
      }

      if (e.target.closest('[data-pd-open-ai]')) {
        api.openCustomizer(state.activeAppId, null, { tab: 'ai' });
        return;
      }

      const quickTrig = e.target.closest('[data-pd-quick-trigger]');
      if (quickTrig) {
        api.triggerTile(quickTrig.getAttribute('data-pd-quick-trigger'), state.activeAppId);
        return;
      }

      // Zero-focus-drop in-place Quick-Tune Strip nudge + brief Live-Peek flash!
      const nudgeBtn = e.target.closest('[data-pd-nudge]');
      if (nudgeBtn) {
        const tid = nudgeBtn.getAttribute('data-pd-nudge');
        const key = nudgeBtn.getAttribute('data-key');
        const delta = Number(nudgeBtn.getAttribute('data-delta'));
        const cfg = api.getShimConfig(tid) || {};
        const qtStrip = panel.querySelector('[data-pd-quicktune]');
        if (qtStrip && typeof api.setShadePeek === 'function') {
          qtStrip.classList.add('sol-peek-keep');
          api.setShadePeek('scrub');
          if (peekReleaseTimer) clearTimeout(peekReleaseTimer);
          peekReleaseTimer = setTimeout(() => {
            qtStrip.classList.remove('sol-peek-keep');
            api.setShadePeek(false);
          }, 550);
        }
        const metricEl = panel.querySelector(`[data-pd-qt-metric="${tid}"]`);
        const tileSubEl = panel.querySelector(`[data-pd-tile-sub="${tid}"]`);
        if (key === 'thicknessDp') {
          const next = Math.max(16, Math.min(96, Number(cfg.thicknessDp ?? 36) + delta));
          const pct = Math.round(Number(cfg.targetBrightness ?? 1.0) * 100);
          api.updateShimConfig(tid, { thicknessDp: next });
          if (metricEl) metricEl.textContent = `· ${next}dp · ${pct}%`;
          if (tileSubEl) tileSubEl.textContent = `ON · ${next}dp · ${pct}%`;
        } else if (key === 'durationMinutes') {
          const next = Math.max(1, Math.min(180, Number(cfg.durationMinutes ?? 25) + delta));
          api.updateShimConfig(tid, { durationMinutes: next });
          if (metricEl) metricEl.textContent = `· ${next}m`;
        } else if (key === 'opacity') {
          const next = Math.max(0.15, Math.min(0.98, Math.round((Number(cfg.opacity ?? 0.55) + delta) * 100) / 100));
          api.updateShimConfig(tid, { opacity: next });
          if (metricEl) metricEl.textContent = `· ${Math.round(next * 100)}%`;
        }
        return;
      }

      const drawPlaceBtn = e.target.closest('[data-pd-draw-place]');
      if (drawPlaceBtn) {
        api.openCustomizer(state.activeAppId, null, { tab: 'tune', tileId: drawPlaceBtn.getAttribute('data-pd-draw-place'), drawOnGlass: 'place' });
        return;
      }

      const openTune = e.target.closest('[data-pd-open-tune]');
      if (openTune) {
        api.openCustomizer(state.activeAppId, null, { tab: 'tune', tileId: openTune.getAttribute('data-pd-open-tune'), peek: true });
        return;
      }

      const offBtn = e.target.closest('[data-pd-shim-off]');
      if (offBtn) {
        api.setShimActive(offBtn.getAttribute('data-pd-shim-off'), false, state.activeAppId);
        return;
      }

      const cycleApp = e.target.closest('[data-pd-cycle-app]');
      if (cycleApp) {
        const apps = api.getAppsList();
        const idx = apps.findIndex((a) => a.id === state.activeAppId);
        const nextApp = apps[(idx + 1) % apps.length];
        if (nextApp) {
          clearConfirmLeave();
          api.setActiveApp(nextApp.id, { closeShade: false });
          setPage(1, true);
        }
        return;
      }

      if (e.target.closest('[data-pd-close-shade]')) {
        api.setShadeOpen(false);
      }
    });

    panel.addEventListener('keydown', (e) => {
      if ((e.key === 'Enter' || e.key === ' ') && e.target.getAttribute('role') === 'button') {
        e.preventDefault();
        e.target.click();
      }
    });

    // 5. Live-Peek Optical Sliders (brightness / warmth fade shade on pointerdown!)
    panel.querySelectorAll('[data-pd-slider]').forEach((slider) => {
      const kind = slider.getAttribute('data-pd-slider');
      const wrap = slider.closest('[data-pd-slider-wrap]');
      const startPeek = () => {
        if (peekReleaseTimer) clearTimeout(peekReleaseTimer);
        if (wrap) wrap.classList.add('sol-peek-keep');
        if (typeof api.setShadePeek === 'function') api.setShadePeek('scrub');
      };
      const endPeek = () => {
        if (peekReleaseTimer) clearTimeout(peekReleaseTimer);
        peekReleaseTimer = setTimeout(() => {
          if (wrap) wrap.classList.remove('sol-peek-keep');
          if (typeof api.setShadePeek === 'function') api.setShadePeek(false);
        }, 220);
      };
      slider.addEventListener('pointerdown', startPeek);
      slider.addEventListener('pointerup', endPeek);
      slider.addEventListener('pointercancel', endPeek);
      slider.addEventListener('input', () => {
        const val = Number(slider.value) / 100;
        if (kind === 'brightness') api.setBrightness(val);
        else if (kind === 'warmth') api.setWarmth(val);
      });
    });
  }

  function render(container, api) {
    mountEl = container;
    currentApi = api;
    const st = api.getState();
    // Reset to Page 1 on app switch OR whenever shade re-opens (false -> true)
    if ((lastAppId && lastAppId !== st.activeAppId) || (!prevShadeOpen && st.shadeOpen)) {
      currentPage = 1;
      clearConfirmLeave();
    }
    lastAppId = st.activeAppId;
    prevShadeOpen = Boolean(st.shadeOpen);
    container.innerHTML = renderHtml(api);
    wireInteractions(container, api);
  }

  function onStateChange(state, api, changeType) {
    if (!mountEl) return;
    if (changeType === 'peek') return;

    // Preserve focus during Quick-Tune Strip nudges!
    if (changeType === 'shimConfig' && document.activeElement && document.activeElement.hasAttribute('data-pd-nudge')) {
      return;
    }

    // Fast-path slider scrub without rebuilding DOM
    const activeSlider = document.activeElement && document.activeElement.getAttribute('data-pd-slider');
    if (activeSlider) {
      const bPct = Math.round((state.brightness ?? 0.58) * 100);
      const wPct = Math.round((state.warmth ?? 0.42) * 100);
      const lz = mountEl.querySelector('[data-pd-light-zone]');
      const wz = mountEl.querySelector('[data-pd-warmth-zone]');
      const bl = mountEl.querySelector('[data-pd-light-label]');
      if (lz) lz.textContent = api.formatBrightnessZone(state.brightness ?? 0.58);
      if (wz) wz.textContent = wPct <= 10 ? 'paper white' : wPct >= 85 ? 'pure amber' : `${wPct}% amber`;
      if (bl && activeSlider === 'brightness') bl.innerHTML = `${api.icon('sun', 12)} Light · ${bPct}%`;
      return;
    }
    render(mountEl, api);
  }

  function onKeyDown(e) {
    if (window.SolOSCustomizeModal && window.SolOSCustomizeModal.isOpen()) return;
    if (e.target && ['INPUT', 'TEXTAREA'].includes(e.target.tagName)) return;

    if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') {
      e.preventDefault();
      setPage(currentPage - 1, true);
    } else if (e.key === 'ArrowRight' || e.key === 'ArrowDown') {
      e.preventDefault();
      setPage(currentPage + 1, true);
    }
  }

  function destroy() {
    runCleanups();
    clearConfirmLeave();
    if (longPressTimer) { clearTimeout(longPressTimer); longPressTimer = null; }
    if (peekReleaseTimer) { clearTimeout(peekReleaseTimer); peekReleaseTimer = null; }
    if (currentApi && typeof currentApi.setShadePeek === 'function') currentApi.setShadePeek(false);
    mountEl = null;
  }

  function register() {
    if (window.SolOSProto && typeof window.SolOSProto.registerPermutation === 'function') {
      window.SolOSProto.registerPermutation('d', {
        name: 'Thumb-Arc Spine & Edge Rail',
        shortName: 'D · Thumb Spine',
        tagline: 'Vertical 1:1 lockstep thumb spine + quick-tune pill strip',
        render,
        onStateChange,
        onKeyDown,
        destroy
      });
    }
  }

  if (window.SolOSProto) register();
  else window.addEventListener('DOMContentLoaded', register);
})();
