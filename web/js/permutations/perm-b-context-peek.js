/**
 * Permutation B — Zero-Swipe Calm Switchboard (Wave 2 Flagship Upgrade)
 * Sol:OS Contextual Quick Settings Interactive PWA (Daylight DC1 LivePaper 60-120Hz)
 *
 * Incorporates Carbon Advisor #1 + Product Think Tank's flagship calm-ergonomics thesis:
 * - Evicts Page-0 app launchers and horizontal swiping completely (0 swipe tax, 0% ejection hazard!).
 * - Left 2x3 Calm Switchboard opens immediately to the Active App's top 5 contextual switches +
 *   1 quiet dashed "+ Craft" vellum slot with generous breathing room.
 * - Tapping "+ Craft" or "Tune" opens the Live-Glass Vellum Customizer/AI Forge (auto-retracting
 *   the shade via `api.setShadePeek('modal')` so Rachel's Zoom call / Todoist stays visible live).
 * - Scrubbing Light, Warmth, or Light Ring thickness activates 120Hz Live-Peek (`setShadePeek('scrub')`).
 * - Right 2x3 System Settings remain completely anchored.
 */
(function () {
  if (!window.SolOSProto) {
    console.warn('[perm-b] window.SolOSProto missing');
    return;
  }

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  let rootEl = null;
  let activeApi = null;
  let eventsAbort = null;
  let isSliderDragging = false;
  let scrubReleaseTimer = null;
  let suppressClickUntil = 0;
  let longPressTimer = null;
  let longPressEl = null;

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

  function beginLivePeekScrub(sliderEl, api) {
    if (scrubReleaseTimer) {
      clearTimeout(scrubReleaseTimer);
      scrubReleaseTimer = null;
    }
    isSliderDragging = true;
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
      const card = sliderEl.closest('.pabc-slider-card, .pabc-tuning-strip');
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

  function renderSwitchboardTile(tile, slotIdx, api, activeAppId) {
    const isRing = tile.shim && tile.shim.type === 'light_ring';
    const isActive = Boolean(tile.isActive);
    const sub = tile.liveSubtitle || tile.subtitle || '';
    const dp = (tile.shim && tile.shim.config && tile.shim.config.thicknessDp) || 36;
    const pTag = resolvePillarTag(api, tile);
    const cls = [
      'pabc-tile',
      isActive ? 'is-active' : '',
      tile.featured ? 'is-featured' : ''
    ]
      .filter(Boolean)
      .join(' ');

    const ringPill =
      isRing && isActive
        ? `
          <div class="pabc-ring-pill" data-no-drag="1">
            <button type="button" class="pabc-ring-step" data-action="ring-step" data-tile-id="${esc(tile.id)}" data-delta="-8" aria-label="Decrease Light Ring thickness">−</button>
            <span>${dp}dp</span>
            <button type="button" class="pabc-ring-step" data-action="ring-step" data-tile-id="${esc(tile.id)}" data-delta="8" aria-label="Increase Light Ring thickness">+</button>
          </div>
        `
        : '';

    return `
      <div class="${cls}" role="button" tabindex="0"
           data-action="trigger-tile"
           data-tile-id="${esc(tile.id)}"
           data-slot-index="${slotIdx}"
           data-app-id="${esc(activeAppId)}"
           data-customizable-slot="1"
           aria-pressed="${isActive ? 'true' : 'false'}">
        <div class="pabc-tile-top">
          <span class="pabc-tile-icon">${api.icon(tile.icon, 19)}</span>
          <span class="pabc-tile-actions">
            ${isActive ? '<span class="pabc-live-dot" title="Active"></span>' : ''}
            <span class="sol-pillar-badge" data-pillar="${esc(pTag.pillar)}">${esc(pTag.tag)}</span>
            <button type="button" class="pabc-tile-edit" data-action="tune-slot" data-slot-index="${slotIdx}" data-tile-id="${esc(tile.id)}" data-no-drag="1" title="Tune or swap tool" aria-label="Tune or swap ${esc(tile.label)}">
              ${api.icon('sliders', 14)}
            </button>
          </span>
        </div>
        <div class="pabc-tile-text">
          <span class="pabc-tile-label">${esc(tile.label)}</span>
          ${ringPill || `<span class="pabc-tile-sub">${esc(sub)}</span>`}
        </div>
      </div>
    `;
  }

  function renderCalmSwitchboardGrid(api, activeApp) {
    const activeAppId = activeApp ? activeApp.id : api.getState().activeAppId;
    const appName = activeApp ? activeApp.name : 'App';
    // Top 5 active-app contextual switches + 1 quiet dashed "+ Craft" vellum slot
    const slots = api.getContextualSlots(activeAppId).slice(0, 5);
    const customCount = api.getCustomShims(activeAppId).length;
    const tilesHtml = slots
      .map((tile, idx) => renderSwitchboardTile(tile, idx, api, activeAppId))
      .join('');

    const craftSlot = `
      <button type="button" class="pabc-tile perm-b-craft-tile" data-action="open-craft" data-app-id="${esc(activeAppId)}" title="Open Live-Glass Vellum AI Forge">
        <div class="pabc-tile-top">
          <span class="pabc-tile-icon">${api.icon('sparkles', 19)}</span>
          <span class="pabc-hero-tag">+ Craft</span>
        </div>
        <div class="pabc-tile-text">
          <span class="pabc-tile-label">Craft / AI</span>
          <span class="pabc-tile-sub">${customCount > 0 ? `${customCount} custom · ` : ''}Vellum Forge</span>
        </div>
      </button>
    `;

    return `${tilesHtml}${craftSlot}`;
  }

  function renderSystemGrid(api) {
    return api
      .getSystemSettings()
      .map((s) => {
        const cls = ['pabc-tile', s.active ? 'is-active' : ''].filter(Boolean).join(' ');
        return `
          <button type="button" class="${cls}" data-action="toggle-system" data-setting="${esc(s.settingKey)}" aria-pressed="${s.active ? 'true' : 'false'}">
            <div class="pabc-tile-top">
              <span class="pabc-tile-icon">${api.icon(s.icon, 19)}</span>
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

  function renderActiveTuningStrip(api) {
    const activeRing = api
      .getAllActiveShims()
      .find((s) => s.tile && s.tile.shim && s.tile.shim.type === 'light_ring');
    if (!activeRing) return '';

    const cfg = activeRing.config || {};
    const dp = cfg.thicknessDp || 36;
    const minDp = cfg.minThicknessDp || 16;
    const maxDp = cfg.maxThicknessDp || 96;
    const pct = Math.round(((dp - minDp) / (maxDp - minDp)) * 100);
    const boostOn = cfg.boostBrightness !== false;

    return `
      <div class="pabc-tuning-strip" data-no-drag="1">
        <span class="pabc-tuning-title">
          ${api.icon('light_ring', 14)}
          <span>Light Ring</span>
        </span>
        <div class="pabc-tuning-controls">
          <div class="pabc-range-wrap pabc-tuning-slider">
            <div class="pabc-range-track"><div class="pabc-range-fill" data-ring-fill style="width:${pct}%"></div></div>
            <input type="range" class="pabc-range-input" data-slider="ring-thickness" data-tile-id="${esc(activeRing.tileId)}" min="${minDp}" max="${maxDp}" step="2" value="${dp}" aria-label="Light Ring Border Width">
          </div>
          <span class="pabc-slider-readout" data-ring-readout>${dp}dp</span>
          <button type="button" class="pabc-pill-btn ${boostOn ? 'is-active' : ''}" data-action="toggle-ring-boost" data-tile-id="${esc(activeRing.tileId)}">Boost</button>
          <button type="button" class="pabc-pill-btn" data-action="open-live-tune" data-tile-id="${esc(activeRing.tileId)}">Tune</button>
          <button type="button" class="pabc-pill-btn" data-action="turn-off-shim" data-tile-id="${esc(activeRing.tileId)}">Off</button>
        </div>
      </div>
    `;
  }

  function updateDisplaySlidersInPlace(state, api) {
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

    // Long-press on any switchboard tile opens Vellum Customizer cleanly
    container.addEventListener('pointerdown', (e) => {
      if (e.target.matches('[data-slider]')) {
        beginLivePeekScrub(e.target, api);
        return;
      }
      if (e.target.closest('[data-no-drag="1"]')) return;
      const slotEl = e.target.closest('[data-customizable-slot="1"]');
      if (slotEl) {
        clearLongPress();
        longPressEl = slotEl;
        slotEl.classList.add('is-longpressing');
        const slotIdx = Number(slotEl.getAttribute('data-slot-index'));
        const appId = slotEl.getAttribute('data-app-id');
        longPressTimer = setTimeout(() => {
          suppressClickUntil = Date.now() + 450;
          clearLongPress();
          if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
          api.openCustomizer(appId, slotIdx, { tab: 'swap' });
        }, 420);
      }
    }, opts);

    const onEndPointer = () => {
      clearLongPress();
      endLivePeekScrub(api);
    };
    container.addEventListener('pointerup', onEndPointer, opts);
    container.addEventListener('pointercancel', onEndPointer, opts);
    window.addEventListener('pointerup', onEndPointer, opts);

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
      } else if (action === 'clear-app-shims') {
        const active = api.getActiveShimsForApp(api.getState().activeAppId);
        active.forEach((s) => api.setShimActive(s.tileId, false));
        api.showToast('Cleared active tools');
      } else if (action === 'ring-step') {
        e.stopPropagation();
        const tileId = btn.getAttribute('data-tile-id');
        const delta = Number(btn.getAttribute('data-delta'));
        const cfg = api.getShimConfig(tileId);
        const min = cfg.minThicknessDp || 16;
        const max = cfg.maxThicknessDp || 96;
        const next = Math.max(min, Math.min(max, (cfg.thicknessDp || 36) + delta));
        api.updateShimConfig(tileId, { thicknessDp: next });
      } else if (action === 'tune-slot') {
        e.stopPropagation();
        const slotIdx = Number(btn.getAttribute('data-slot-index'));
        const tileId = btn.getAttribute('data-tile-id');
        const tile = api.getTileById(tileId);
        const tab = tile && (tile.isActive || tile.shim?.type === 'light_ring') ? 'tune' : 'swap';
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(api.getState().activeAppId, slotIdx, { tab, tileId });
      } else if (action === 'open-live-tune') {
        const tileId = btn.getAttribute('data-tile-id');
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(api.getState().activeAppId, 0, { tab: 'tune', tileId });
      } else if (action === 'open-craft') {
        const appId = btn.getAttribute('data-app-id') || api.getState().activeAppId;
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(appId, null, { tab: 'ai' });
      } else if (action === 'open-swap') {
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(api.getState().activeAppId, 0, { tab: 'swap' });
      } else if (action === 'trigger-tile') {
        const tileId = btn.getAttribute('data-tile-id');
        const appId = btn.getAttribute('data-app-id') || api.getState().activeAppId;
        api.triggerTile(tileId, appId);
      } else if (action === 'toggle-system') {
        api.toggleSystemSetting(btn.getAttribute('data-setting'));
      } else if (action === 'toggle-ring-boost') {
        const tileId = btn.getAttribute('data-tile-id');
        const cfg = api.getShimConfig(tileId);
        api.updateShimConfig(tileId, { boostBrightness: cfg.boostBrightness === false });
      } else if (action === 'turn-off-shim') {
        const tileId = btn.getAttribute('data-tile-id');
        api.setShimActive(tileId, false);
      }
    }, opts);

    container.addEventListener('keydown', (e) => {
      if ((e.key === 'Enter' || e.key === ' ') && e.target.getAttribute('role') === 'button') {
        e.preventDefault();
        e.target.click();
      }
    }, opts);

    container.addEventListener('input', (e) => {
      const slider = e.target.getAttribute('data-slider');
      if (!slider) return;
      const val = Number(e.target.value);
      if (slider === 'brightness') {
        api.setBrightness(val / 100);
      } else if (slider === 'warmth') {
        api.setWarmth(val / 100);
      } else if (slider === 'ring-thickness') {
        const tileId = e.target.getAttribute('data-tile-id');
        const min = Number(e.target.min) || 16;
        const max = Number(e.target.max) || 96;
        const pct = Math.round(((val - min) / (max - min)) * 100);
        const fill = rootEl && rootEl.querySelector('[data-ring-fill]');
        const readout = rootEl && rootEl.querySelector('[data-ring-readout]');
        if (fill) fill.style.width = `${pct}%`;
        if (readout) readout.textContent = `${val}dp`;
        api.updateShimConfig(tileId, { thicknessDp: val });
      }
    }, opts);
  }

  function buildFullDom(container, api) {
    const state = api.getState();
    const activeApp = state.catalog && state.catalog.apps ? state.catalog.apps[state.activeAppId] : null;
    const appName = activeApp ? activeApp.name : 'App';
    const bPct = Math.round(state.brightness * 100);
    const wPct = Math.round(state.warmth * 100);
    const activeShimsCount = api.getActiveShimsForApp(state.activeAppId).length;

    container.innerHTML = `
      <section class="pabc-shade perm-b-shade" aria-label="Sol:OS Quick Settings — Zero-Swipe Calm Switchboard">
        <header class="pabc-header">
          <div class="pabc-header-left">
            <span class="pabc-clock">${esc(api.formatTime())}</span>
            <span class="pabc-date">${esc(api.formatDate())}</span>
          </div>
          <div class="pabc-header-right">
            <button type="button" class="pabc-app-pill" data-action="cycle-app" title="Switch simulated foreground app">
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
              <span class="pabc-eyebrow"><strong>${esc(appName)}</strong> · Switchboard</span>
              ${
                activeShimsCount > 0
                  ? `<button type="button" class="perm-b-status-pill has-active" data-action="clear-app-shims" title="Clear all active tools for ${esc(appName)}">
                       <span class="pabc-live-dot"></span>
                       <span>${activeShimsCount} Live · Clear</span>
                     </button>`
                  : `<span class="pabc-anchored-tag">Zero-Swipe</span>`
              }
            </div>

            <div class="perm-b-grid" data-switchboard-grid>
              ${renderCalmSwitchboardGrid(api, activeApp)}
            </div>
          </div>

          <div class="pabc-divider" aria-hidden="true"></div>

          <div class="pabc-pane" data-system-pane>
            <div class="pabc-pane-head">
              <span class="pabc-eyebrow"><strong>System</strong></span>
              <span class="pabc-anchored-tag">Anchored</span>
            </div>
            <div class="perm-b-grid" data-system-grid>
              ${renderSystemGrid(api)}
            </div>
          </div>
        </div>

        <div data-tuning-host data-scrub-group="tuning">${renderActiveTuningStrip(api)}</div>

        <footer class="pabc-footer">
          <button type="button" class="pabc-pill-btn" data-action="open-swap">
            ${api.icon('swap', 12)}
            <span>Swap Tools</span>
          </button>
          <span class="pabc-footer-hint">Zero-swipe · No app launchers · Live-Glass Vellum Craft</span>
        </footer>
      </section>
    `;

    rootEl = container.firstElementChild;
  }

  window.SolOSProto.registerPermutation('b', {
    name: 'Zero-Swipe Calm Switchboard',
    shortName: 'B · Calm Switch',
    tagline: 'Zero-swipe active-app switchboard + Live-Glass Vellum Craft (zero ejection hazard)',

    render(container, api) {
      activeApi = api;
      if (eventsAbort) eventsAbort.abort();
      eventsAbort = new AbortController();
      bindEvents(container, api, eventsAbort.signal);
      buildFullDom(container, api);
    },

    onStateChange(state, api) {
      activeApi = api;
      if (!rootEl) return;

      if (isSliderDragging) {
        updateDisplaySlidersInPlace(state, api);
        const ring = api.getAllActiveShims().find((s) => s.tile?.shim?.type === 'light_ring');
        if (ring) {
          const dp = ring.config?.thicknessDp || 36;
          const tilePill = rootEl.querySelector(`[data-tile-id="${ring.tileId}"] .pabc-ring-pill span`);
          if (tilePill) tilePill.textContent = `${dp}dp`;
        }
        return;
      }
      const container = rootEl.parentElement;
      if (container) buildFullDom(container, api);
    },

    onKeyDown() {
      // Zero-swipe calm switchboard intentionally has no horizontal page shifting
    },

    destroy() {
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
      rootEl = null;
    }
  });
})();
