/**
 * Permutation A — Home Screen Page Carousel (Literal Split 6+6)
 * Wave 2 Hardened for Daylight DC1 LivePaper (60-120Hz, 8-bit grayscale, WCAG AA)
 *
 * - Literal 3-page Left 2x3 horizontal swipe carousel (Page 0: Switch App Launchers,
 *   Page 1: Active App Contextual Shortcuts, Page 2: Custom AI Shims + "+ Ask AI")
 *   paired with Anchored Right 2x3 System Settings.
 * - Wave 2 Upgrades:
 *   1. Distinct Page-0 external app launcher grammar (recessed icon squircle, top-right ↗,
 *      "SWITCH APP" eyebrow) + higher 0.28 right-swipe threshold + 2-tap confirm guard when
 *      active session shims (e.g. Zoom Light Ring) are running.
 *   2. Lands cleanly on Page 1 (Active App Contextual) on first paint & app switch so Light Ring
 *      / Ink Checklist is 1 tap away, with crisp ← Apps / [App] / AI → page tabs & dots.
 *   3. 120Hz Auto-Live-Peek (`api.setShadePeek('scrub')`) when scrubbing Brightness, Warmth,
 *      or Light Ring Border Width so Rachel's Zoom call & 4-edge ring stay visible live!
 */
(function () {
  if (!window.SolOSProto) {
    console.warn('[perm-a] window.SolOSProto missing');
    return;
  }

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  let currentPage = 1; // Wave 2: Open clearly to Page 1 (Active App Contextual) with 1-swipe access to Page 0 Launchers & Page 2 AI
  let lastShadeOpen = null;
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

  function getPageTitle(pageIdx, app) {
    const appName = app ? app.name : 'App';
    if (pageIdx === 0) return `<strong>Switch App</strong> · Launchers`;
    if (pageIdx === 1) return `<strong>${esc(appName)}</strong> · 6 Shortcuts`;
    return `<strong>${esc(appName)}</strong> · AI Shims`;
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

  function renderContextualTile(tile, slotIdx, api, activeAppId) {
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
          <span class="pabc-tile-icon">${api.icon(tile.icon, 18)}</span>
          <span class="pabc-tile-actions">
            ${isActive ? '<span class="pabc-live-dot" title="Active"></span>' : ''}
            <span class="sol-pillar-badge" data-pillar="${esc(pTag.pillar)}">${esc(pTag.tag)}</span>
            <button type="button" class="pabc-tile-edit" data-action="edit-slot" data-slot-index="${slotIdx}" data-tile-id="${esc(tile.id)}" data-no-drag="1" title="Customize or Swap slot" aria-label="Customize ${esc(tile.label)}">
              ${api.icon('more', 14)}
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

  function renderContextualPage(api, activeAppId) {
    const slots = api.getContextualSlots(activeAppId);
    const tilesHtml = slots.map((tile, idx) => renderContextualTile(tile, idx, api, activeAppId)).join('');
    return `<div class="pabc-carousel-page" data-page="1"><div class="pabc-grid-2x3">${tilesHtml}</div></div>`;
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
              <button type="button" class="pabc-tile-edit" data-action="edit-ai-tile" data-tile-id="${esc(tile.id)}" data-no-drag="1" title="Configure AI shim" aria-label="Configure ${esc(tile.label)}">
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
          <span class="pabc-tile-sub">Build ${esc(activeApp ? activeApp.name : 'app')} shim</span>
        </div>
      </button>
    `);

    while (cells.length < 6) {
      cells.push(`
        <button type="button" class="pabc-tile is-empty-slot" data-action="open-ai" data-app-id="${esc(activeAppId)}">
          ${api.icon('plus', 16)}
          <span class="pabc-tile-sub">New AI Slot</span>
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
          <button type="button" class="pabc-pill-btn" data-action="turn-off-shim" data-tile-id="${esc(activeRing.tileId)}">Off</button>
        </div>
      </div>
    `;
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

    rootEl.querySelectorAll('[data-page-tab]').forEach((tab) => {
      const idx = Number(tab.getAttribute('data-page-tab'));
      tab.classList.toggle('is-active', idx === currentPage);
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
      if (e.target.closest('[data-no-drag="1"], input, textarea, select')) return;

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

        // Higher drag threshold (0.28) when entering Page 0 external launchers to prevent accidental ejection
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
        api.setActiveApp(appId, { closeShade: false });
        api.showToast(`Switched to ${st.catalog?.apps?.[appId]?.name || appId}`);
      } else if (action === 'ring-step') {
        e.stopPropagation();
        const tileId = btn.getAttribute('data-tile-id');
        const delta = Number(btn.getAttribute('data-delta'));
        const cfg = api.getShimConfig(tileId);
        const min = cfg.minThicknessDp || 16;
        const max = cfg.maxThicknessDp || 96;
        const next = Math.max(min, Math.min(max, (cfg.thicknessDp || 36) + delta));
        api.updateShimConfig(tileId, { thicknessDp: next });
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

    // 120Hz Live-Peek on optical sliders (Brightness, Warmth, Light Ring Thickness)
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
      <section class="pabc-shade perm-a-shade" aria-label="Sol:OS Quick Settings — Home Screen Carousel">
        <header class="pabc-header">
          <div class="pabc-header-left">
            <span class="pabc-clock">${esc(api.formatTime())}</span>
            <span class="pabc-date">${esc(api.formatDate())}</span>
          </div>
          <div class="pabc-header-right">
            <button type="button" class="pabc-app-pill" data-action="cycle-app" title="Switch active foreground app">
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
                <div class="pabc-dots" role="tablist" aria-label="Left shortcut pages">
                  <button type="button" class="pabc-dot ${currentPage === 0 ? 'is-active' : ''}" data-action="page-jump" data-page-target="0" data-page-dot="0" role="tab" aria-label="Switch App Launchers"></button>
                  <button type="button" class="pabc-dot ${currentPage === 1 ? 'is-active' : ''}" data-action="page-jump" data-page-target="1" data-page-dot="1" role="tab" aria-label="${esc(appName)} Contextual"></button>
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
              <div class="pabc-page-tabs">
                <button type="button" class="pabc-page-tab ${currentPage === 0 ? 'is-active' : ''}" data-action="page-jump" data-page-target="0" data-page-tab="0">Apps ↗</button>
                <button type="button" class="pabc-page-tab ${currentPage === 1 ? 'is-active' : ''}" data-action="page-jump" data-page-target="1" data-page-tab="1">${esc(appName)}</button>
                <button type="button" class="pabc-page-tab ${currentPage === 2 ? 'is-active' : ''}" data-action="page-jump" data-page-target="2" data-page-tab="2">AI Shims</button>
              </div>
              <span>← / →</span>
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

        <div data-tuning-host data-scrub-group="tuning">${renderActiveTuningStrip(api)}</div>

        <footer class="pabc-footer">
          <button type="button" class="pabc-pill-btn" data-action="open-customizer">
            ${api.icon('sparkles', 12)}
            <span>Customize / + AI</span>
          </button>
          <span class="pabc-footer-hint">Hold slider for Live-Peek · Long-press tile to swap</span>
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

  window.SolOSProto.registerPermutation('a', {
    name: 'Home Screen Carousel',
    shortName: 'A · Carousel',
    tagline: 'Literal split 6+6 horizontal pager with anti-ejection launcher guard',

    render(container, api) {
      activeApi = api;
      const st = api.getState();
      lastShadeOpen = st.shadeOpen;
      currentPage = 1;
      clearPendingLeave();
      if (eventsAbort) eventsAbort.abort();
      eventsAbort = new AbortController();
      bindEvents(container, api, eventsAbort.signal);
      buildFullDom(container, api);
    },

    onStateChange(state, api) {
      activeApi = api;
      if (!rootEl) return;

      const shadeJustOpened = state.shadeOpen && lastShadeOpen === false;
      if (shadeJustOpened) {
        currentPage = 1;
        clearPendingLeave();
      }
      lastShadeOpen = state.shadeOpen;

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
