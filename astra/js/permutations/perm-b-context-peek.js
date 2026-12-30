/**
 * Permutation B — Zero-Swipe Calm Switchboard (Astra V3 Flagship UX)
 * Sol:OS Contextual Quick Settings Interactive PWA (Daylight DC1 LivePaper 60-120Hz)
 *
 * Astra Council V3 Upgrades:
 * - Zero-swipe calm 2x3 Switchboard: shows active app's primary tools + explicit "+ Sculpt on Glass"
 *   tile; ZERO Slot-6 vanish bug (if a tool is ever pinned to slot 5/6, all 6 slots render visibly
 *   with a full-width "+ Sculpt on Glass" bar so NO pinned tool can ever disappear!).
 * - Live Privacy Stance Pill right in the QS header (`Local-First` <-> `Cloud AI`), synced 1:1 with
 *   `window.SolOSArtifact` so the user always sees and controls on-device vs. consented cloud AI.
 * - Tapping "+ Sculpt on Glass" opens directly in docked Live-Glass Vellum Sculpt Mode
 *   (`api.setShadePeek('modal')`) keeping 80%+ of the live app visible above the slim Sculpt Bar.
 * - Preserves silky 120Hz `beginLivePeekScrub()` (220ms post-release breathing room) for Light,
 *   Warmth, and Light Ring width, plus 1-tap `N Live · Clear` panic reset.
 * - Strict 8-bit monochrome grayscale (`--os-0`..`--os-1000`), zero EPD hacks, zero color emojis.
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
  let mountEl = null;
  let activeApi = null;
  let eventsAbort = null;
  let unsubPrivacy = null;
  let isSliderDragging = false;
  let scrubReleaseTimer = null;
  let suppressClickUntil = 0;
  let longPressTimer = null;
  let longPressEl = null;
  let fallbackPrivacyMode = 'local_strict';

  function getPrivacyMode() {
    if (window.SolOSArtifact && typeof window.SolOSArtifact.getPrivacyMode === 'function') {
      return window.SolOSArtifact.getPrivacyMode();
    }
    return fallbackPrivacyMode;
  }

  function togglePrivacyMode(api) {
    let next;
    if (window.SolOSArtifact && typeof window.SolOSArtifact.togglePrivacyMode === 'function') {
      next = window.SolOSArtifact.togglePrivacyMode();
    } else {
      fallbackPrivacyMode = fallbackPrivacyMode === 'cloud_consent' ? 'local_strict' : 'cloud_consent';
      next = fallbackPrivacyMode;
    }
    if (api && typeof api.showToast === 'function') {
      api.showToast(
        next === 'cloud_consent'
          ? 'Cloud AI enabled · Per-action consent required'
          : 'Local-First Strict · On-device only (cloud AI blocked)'
      );
    }
    const host = mountEl || (rootEl && rootEl.parentElement);
    if (host && activeApi) {
      buildFullDom(host, activeApi);
    }
    return next;
  }

  /**
   * Computes visible Switchboard slots for Perm B with an ironclad guarantee:
   * ZERO newly created or user-pinned tools can ever vanish!
   * - Default calm layout: 5 primary tools (slots 0..4) + explicit "+ Sculpt on Glass" tile = 2x3 grid.
   * - If slot index 5 holds an AI/custom tool OR an explicit user override, renders all 6 slots visibly
   *   plus a sleek full-width "+ Sculpt on Glass" strip so slot 6 is NEVER clipped away.
   */
  function resolveSwitchboardSlots(api, activeAppId) {
    const allSlots = api.getContextualSlots(activeAppId) || [];
    const state = api.getState ? api.getState() : {};
    const appDef = state.catalog && state.catalog.apps ? state.catalog.apps[activeAppId] : null;
    const overrides = state.slotOverrides ? state.slotOverrides[activeAppId] : null;
    const defaultSlot5Id = appDef && Array.isArray(appDef.defaults) && appDef.defaults[5]
      ? appDef.defaults[5].id
      : null;

    const slot5 = allSlots[5] || null;
    const hasPinnedSlot5 = Boolean(
      slot5 && (
        slot5.source === 'ai' ||
        (Array.isArray(overrides) && overrides[5] && overrides[5] !== defaultSlot5Id)
      )
    );

    if (hasPinnedSlot5) {
      return { slots: allSlots.slice(0, 6), fullWidthSculpt: true };
    }
    return { slots: allSlots.slice(0, 5), fullWidthSculpt: false };
  }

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

  function renderSwitchboardTile(tile, slotIdx, api, activeAppId) {
    const isRing = tile.shim && tile.shim.type === 'light_ring';
    const isActive = Boolean(tile.isActive);
    const sub = tile.liveSubtitle || tile.subtitle || '';
    const dp = (tile.shim && tile.shim.config && tile.shim.config.thicknessDp) || 36;
    const isCustom = tile.source === 'ai';
    const cls = [
      'pabc-tile',
      isActive ? 'is-active' : '',
      tile.featured ? 'is-featured' : '',
      isCustom ? 'is-custom-pinned' : ''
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
            ${isCustom ? '<span class="perm-b-custom-tag">Yours</span>' : ''}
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
    const { slots, fullWidthSculpt } = resolveSwitchboardSlots(api, activeAppId);
    const customShims = typeof api.getCustomShims === 'function' ? api.getCustomShims(activeAppId) : [];
    const customCount = customShims.length;

    const tilesHtml = slots
      .map((tile, idx) => renderSwitchboardTile(tile, idx, api, activeAppId))
      .join('');

    if (fullWidthSculpt) {
      const sculptStrip = `
        <button type="button"
                class="pabc-tile perm-b-craft-tile perm-b-sculpt-full"
                data-action="open-craft"
                data-app-id="${esc(activeAppId)}"
                title="Open docked Live-Glass Vellum Sculpt Bar over your live app">
          <span class="perm-b-sculpt-full-left">
            <span class="pabc-tile-icon">${api.icon('stylus', 17)}</span>
            <span class="pabc-tile-label">+ Sculpt on Glass</span>
          </span>
          <span class="pabc-tile-sub">${customCount > 0 ? `${customCount} yours · ` : ''}Ask · Draw · Compare</span>
        </button>
      `;
      return `${tilesHtml}${sculptStrip}`;
    }

    const sculptTile = `
      <button type="button"
              class="pabc-tile perm-b-craft-tile"
              data-action="open-craft"
              data-app-id="${esc(activeAppId)}"
              title="Open docked Live-Glass Vellum Sculpt Bar over your live app">
        <div class="pabc-tile-top">
          <span class="pabc-tile-icon">${api.icon('stylus', 19)}</span>
          <span class="pabc-hero-tag">+ Sculpt</span>
        </div>
        <div class="pabc-tile-text">
          <span class="pabc-tile-label">+ Sculpt on Glass</span>
          <span class="pabc-tile-sub">${customCount > 0 ? `${customCount} yours · ` : ''}Live over app</span>
        </div>
      </button>
    `;

    return `${tilesHtml}${sculptTile}`;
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

    // Long-press on any switchboard tile opens Slot Swap cleanly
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
          api.openCustomizer(appId, slotIdx, { tab: 'swap', expanded: true, fromPerm: 'b' });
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
      } else if (action === 'toggle-privacy-mode') {
        togglePrivacyMode(api);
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
        const isLiveTune = Boolean(tile && (tile.isActive || tile.shim?.type === 'light_ring'));
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(api.getState().activeAppId, slotIdx, {
          tab: isLiveTune ? 'tune' : 'swap',
          tileId,
          peek: isLiveTune,
          expanded: !isLiveTune,
          fromPerm: 'b'
        });
      } else if (action === 'open-live-tune') {
        const tileId = btn.getAttribute('data-tile-id');
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(api.getState().activeAppId, 0, { tab: 'tune', tileId, peek: true, fromPerm: 'b' });
      } else if (action === 'open-craft') {
        // Immediately open docked Live-Glass Vellum Sculpt Mode (app stays 80%+ visible!)
        const appId = btn.getAttribute('data-app-id') || api.getState().activeAppId;
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(appId, null, {
          tab: 'ai',
          peek: true,
          liveSculpt: true,
          fromPerm: 'b'
        });
      } else if (action === 'open-swap') {
        if (typeof api.setShadePeek === 'function') api.setShadePeek('modal');
        api.openCustomizer(api.getState().activeAppId, 0, { tab: 'swap', expanded: true, fromPerm: 'b' });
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
    const privacyMode = getPrivacyMode();
    const isCloud = privacyMode === 'cloud_consent';

    container.innerHTML = `
      <section class="pabc-shade perm-b-shade" aria-label="Sol:OS Quick Settings — Zero-Swipe Calm Switchboard">
        <header class="pabc-header">
          <div class="pabc-header-left">
            <span class="pabc-clock">${esc(api.formatTime())}</span>
            <span class="pabc-date">${esc(api.formatDate())}</span>
          </div>
          <div class="pabc-header-right">
            <button type="button"
                    class="perm-b-privacy-pill ${isCloud ? 'is-cloud' : 'is-local'}"
                    data-action="toggle-privacy-mode"
                    data-privacy-mode="${esc(privacyMode)}"
                    aria-pressed="${isCloud ? 'true' : 'false'}"
                    title="${isCloud ? 'Cloud AI (Per-Action Consent) active — tap to switch to Local-First Strict' : 'Local-First Strict (On-Device) — tap to enable Cloud AI with per-action consent'}">
              ${api.icon(isCloud ? 'shield' : 'lock', 12)}
              <span>${isCloud ? 'Cloud AI' : 'Local-First'}</span>
            </button>
            <button type="button" class="pabc-app-pill" data-action="cycle-app" title="Switch simulated foreground app">
              ${api.icon(activeApp ? activeApp.icon : 'sparkles', 13)}
              <span>${esc(appName)}</span>
              ${activeApp && activeApp.accentTag ? `<span class="pabc-app-pill-tag">· ${esc(activeApp.accentTag)}</span>` : ''}
            </button>
            <span class="pabc-battery" title="Battery: plenty · 86%">
              ${api.icon('battery', 15)}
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
              <span class="pabc-eyebrow"><strong>${esc(appName)}</strong></span>
              ${
                activeShimsCount > 0
                  ? `<button type="button" class="perm-b-status-pill has-active" data-action="clear-app-shims" title="Clear all active tools for ${esc(appName)}">
                       <span class="pabc-live-dot"></span>
                       <span>${activeShimsCount} Live · Clear</span>
                     </button>`
                  : `<button type="button" class="perm-b-status-pill" data-action="open-swap" title="Swap switchboard slots">
                       <span>Swap</span>
                     </button>`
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
      </section>
    `;

    mountEl = container;
    rootEl = container.firstElementChild;
  }

  window.SolOSPermB = {
    resolveSwitchboardSlots,
    getPrivacyMode
  };

  window.SolOSProto.registerPermutation('b', {
    name: 'Zero-Swipe Calm Switchboard',
    shortName: 'B · Calm Switch',
    tagline: 'Zero-swipe active-app switchboard · Live-Glass Sculpt · Toggleable Privacy Stance',

    render(container, api) {
      activeApi = api;
      if (eventsAbort) eventsAbort.abort();
      eventsAbort = new AbortController();
      if (unsubPrivacy) {
        unsubPrivacy();
        unsubPrivacy = null;
      }
      if (window.SolOSArtifact && typeof window.SolOSArtifact.subscribePrivacy === 'function') {
        unsubPrivacy = window.SolOSArtifact.subscribePrivacy(() => {
          const host = mountEl || (rootEl && rootEl.parentElement);
          if (host && activeApi && !isSliderDragging) {
            buildFullDom(host, activeApi);
          }
        });
      }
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
      if (unsubPrivacy) {
        unsubPrivacy();
        unsubPrivacy = null;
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
      mountEl = null;
    }
  });
})();
