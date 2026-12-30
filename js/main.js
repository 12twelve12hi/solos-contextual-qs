/**
 * Sol:OS Contextual Quick Settings & Universal App I/O PWA — Main Orchestrator (Wave 3)
 * Boots store, LivePaper optical frontlight layer (z-index 95), 8+2 App Simulator,
 * Executable ShimRuntime + 4 Universal I/O Pillar Engines (Input, View, Applet, Pipe),
 * Live-Peek Glass Mode, 1-Click Flagship Showcase Strip, and 5 UX Permutations.
 */
(function () {
  const PERM_ORDER = ['a', 'b', 'c', 'd', 'e'];
  const PERM_FALLBACK_LABELS = {
    a: 'A · Carousel',
    b: 'B · Zero-Swipe',
    c: 'C · Micro-Widgets',
    d: 'D · Thumb Spine',
    e: 'E · Inline Forge'
  };

  let mountedPermId = null;
  let mountedPermDef = null;
  let heroTimer = null;

  async function boot() {
    const api = window.SolOSProto.getApi();

    const permSwitchEl = document.getElementById('proto-perm-switcher');
    const appSwitchEl = document.getElementById('proto-app-switcher');
    const permTaglineEl = document.getElementById('proto-perm-tagline');
    const shadeBtn = document.getElementById('proto-toggle-shade');
    const nightBtn = document.getElementById('proto-toggle-night');
    const fullBtn = document.getElementById('proto-toggle-full');
    const exitFullBtn = document.getElementById('dc1-exit-fullscreen');

    const heroZoomBtn = document.getElementById('hero-test-zoom-ring');
    const heroInkBtn = document.getElementById('hero-test-todoist-ink');
    const heroInputBtn = document.getElementById('hero-pillar-input');
    const heroViewBtn = document.getElementById('hero-pillar-view');
    const heroAppletBtn = document.getElementById('hero-pillar-applet');
    const heroPipeBtn = document.getElementById('hero-pillar-pipe');
    const heroAiBtn = document.getElementById('hero-test-ai-forge');
    const resetBtn = document.getElementById('hero-reset-demo');

    const screenEl = document.getElementById('dc1-screen');
    const frontlightEl = document.getElementById('dc1-frontlight-layer');
    const statusBarEl = document.getElementById('dc1-status-bar');
    const statusAppEl = document.getElementById('dc1-status-app');
    const statusShimsEl = document.getElementById('dc1-status-shims');
    const pullPillBtn = document.getElementById('dc1-pull-pill');
    const appViewportEl = document.getElementById('dc1-app-viewport');
    const shimLayerEl = document.getElementById('dc1-shim-layer');
    const shadeBackdropEl = document.getElementById('dc1-shade-backdrop');
    const shadeSheetEl = document.getElementById('dc1-shade-sheet');
    const shadeMountEl = document.getElementById('dc1-shade-mount');
    const shadeGrabberEl = document.getElementById('dc1-shade-grabber');
    const toastEl = document.getElementById('dc1-toast');

    const shimRuntime = window.SolOSShimRuntime.create(shimLayerEl, api);
    const appSim = window.SolOSAppSimulator.create(appViewportEl, api, shimRuntime.getLightRingMetrics);

    try {
      await window.SolOSProto.init();
    } catch (err) {
      shadeMountEl.innerHTML = `<div style="padding:20px;font-family:var(--font-mono);font-size:12px;">Failed to load Sol:OS catalog: ${err.message}</div>`;
      return;
    }

    function renderChrome(state) {
      document.body.classList.toggle('night-ambience', Boolean(state.nightAmbience));
      screenEl.setAttribute('data-dc1-theme', state.systemSettings.dark ? 'dark' : 'light');

      // LivePaper physical frontlight optical layer (z-index: 95)
      const warmth = state.warmth ?? 0.35;
      const ring = shimRuntime.getLightRingMetrics();
      const effectiveBrightness = (ring.active && ring.boostBrightness)
        ? ring.brightness
        : (state.brightness ?? 0.65);

      const amberAlpha = warmth * 0.16;
      const dimAlpha = Math.max(0, (1 - effectiveBrightness) * (state.nightAmbience ? 0.36 : 0.14));
      if (amberAlpha > 0.005 || dimAlpha > 0.005) {
        const r = Math.round(255 - dimAlpha * 165);
        const g = Math.round(255 - dimAlpha * 165 - amberAlpha * 95);
        const b = Math.round(255 - dimAlpha * 165 - amberAlpha * 210);
        frontlightEl.style.backgroundColor = `rgb(${r}, ${g}, ${b})`;
        frontlightEl.style.opacity = '1';
      } else {
        frontlightEl.style.opacity = '0';
      }

      // Permutation Switcher pills
      permSwitchEl.innerHTML = PERM_ORDER.map((id) => {
        const def = window.SolOSProto.getPermutation(id);
        const label = def?.shortName || PERM_FALLBACK_LABELS[id];
        return `<button class="proto-pill ${state.activePermId === id ? 'is-active' : ''}" data-perm-id="${id}">${label}</button>`;
      }).join('');
      permSwitchEl.querySelectorAll('[data-perm-id]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setActivePerm(btn.getAttribute('data-perm-id'));
          api.setShadeOpen(true);
          syncUrl(api.getState());
        });
      });

      const activeDef = window.SolOSProto.getPermutation(state.activePermId);
      permTaglineEl.innerHTML = activeDef
        ? `<strong>${activeDef.name}</strong> — ${activeDef.tagline || ''}`
        : `<strong>${PERM_FALLBACK_LABELS[state.activePermId] || 'Loading'}</strong>`;

      // 8 Priority Apps + Generalized Archetype Apps (MS Word, PDF Textbook)
      const allApps = api.getAppsList();
      const coreApps = allApps.filter((a) => !a.isGeneralizedArchetype);
      const archetypeApps = allApps.filter((a) => a.isGeneralizedArchetype);
      const renderAppPill = (app) => `
        <button class="proto-pill ${state.activeAppId === app.id ? 'is-active' : ''}" data-app-id="${app.id}" title="${app.category || app.name}">
          ${api.icon(app.icon, 12)} ${app.name}
        </button>
      `;
      appSwitchEl.innerHTML =
        coreApps.map(renderAppPill).join('') +
        (archetypeApps.length ? '<span class="proto-hero-divider" aria-hidden="true"></span>' + archetypeApps.map(renderAppPill).join('') : '');

      appSwitchEl.querySelectorAll('[data-app-id]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.setActiveApp(btn.getAttribute('data-app-id'));
          syncUrl(api.getState());
        });
      });

      // Top view toggles
      shadeBtn.classList.toggle('is-active', state.shadeOpen);
      shadeBtn.textContent = state.shadeOpen ? 'Hide Shade' : 'Pull Shade';
      nightBtn.classList.toggle('is-active', state.nightAmbience);
      nightBtn.textContent = state.nightAmbience ? 'Night Room' : 'Daylight Room';

      // Status bar inside DC1
      const activeApp = state.catalog?.apps[state.activeAppId];
      statusAppEl.textContent = activeApp ? `${activeApp.name} · ${activeApp.accentTag || ''}` : 'Sol:OS';
      const activeShims = api.getAllActiveShims();
      statusShimsEl.innerHTML = activeShims.length
        ? `<span class="dc1-active-shim-badge">${activeShims.length} live</span>`
        : `<span>86%</span>`;

      // Shade open/closed + Live-Peek Glass Mode
      const peek = state.shadePeekMode;
      shadeBackdropEl.classList.toggle('is-open', state.shadeOpen && peek !== 'modal');
      shadeBackdropEl.classList.toggle('is-peek-scrub', peek === 'scrub');
      shadeBackdropEl.classList.toggle('is-peek-modal', peek === 'modal');

      shadeSheetEl.classList.toggle('is-open', state.shadeOpen && peek !== 'modal');
      shadeSheetEl.classList.toggle('is-peek-scrub', peek === 'scrub');
      shadeSheetEl.classList.toggle('is-peek-modal', peek === 'modal');

      // Toast
      if (state.toast) {
        toastEl.textContent = state.toast.message;
        toastEl.classList.add('is-visible');
      } else {
        toastEl.classList.remove('is-visible');
      }
    }

    function mountOrUpdatePermutation(state, changeType) {
      const targetId = state.activePermId;
      const def = window.SolOSProto.getPermutation(targetId);

      if (!def) {
        shadeMountEl.innerHTML = `<div style="padding:24px;text-align:center;font-family:var(--font-mono);font-size:12px;color:var(--dc-ink-secondary);">Permutation "${targetId.toUpperCase()}" loading...</div>`;
        return;
      }

      if (mountedPermId !== targetId) {
        if (mountedPermDef && typeof mountedPermDef.destroy === 'function') {
          try { mountedPermDef.destroy(); } catch (_) {}
        }
        shadeMountEl.innerHTML = '';
        mountedPermId = targetId;
        mountedPermDef = def;
        def.render(shadeMountEl, api);
      } else if (changeType !== 'toast' && changeType !== 'peek') {
        if (typeof def.onStateChange === 'function') {
          def.onStateChange(state, api, changeType);
        } else if (['app', 'slots', 'shims', 'shimConfig', 'system', 'display', 'prefs', 'shade'].includes(changeType)) {
          def.render(shadeMountEl, api);
        }
      }
    }

    function syncUrl(state) {
      try {
        const url = new URL(window.location.href);
        url.searchParams.set('perm', state.activePermId);
        url.searchParams.set('app', state.activeAppId);
        window.history.replaceState({}, '', url.toString());
      } catch (_) {}
    }

    // Bind chrome controls
    shadeBtn.addEventListener('click', () => api.toggleShade());
    pullPillBtn.addEventListener('click', () => api.toggleShade());
    shadeBackdropEl.addEventListener('click', () => api.setShadeOpen(false));
    shadeGrabberEl.addEventListener('click', () => api.setShadeOpen(false));
    nightBtn.addEventListener('click', () => api.setNightAmbience(!api.getState().nightAmbience));
    fullBtn.addEventListener('click', () => document.body.classList.toggle('fullscreen-pwa'));
    exitFullBtn.addEventListener('click', () => document.body.classList.remove('fullscreen-pwa'));

    // Hero #1: Zoom Light Ring (500ms Dark-Before -> 300ms rotary ramp)
    heroZoomBtn.addEventListener('click', () => {
      if (heroTimer) clearTimeout(heroTimer);
      api.setNightAmbience(true);
      api.setActiveApp('zoom');
      api.setShadeOpen(false);
      if (api.isShimActive('zoom_light_ring')) {
        api.setShimActive('zoom_light_ring', false, 'zoom', { silent: true });
      }
      api.showToast('Night Call w/ Rachel (14 lux) — activating Light Ring...');
      heroTimer = setTimeout(() => {
        api.setShimActive('zoom_light_ring', true, 'zoom');
      }, 500);
    });

    // Hero #2: Todoist Stylus Ink Checklist
    heroInkBtn.addEventListener('click', () => {
      if (heroTimer) clearTimeout(heroTimer);
      api.setNightAmbience(false);
      api.setActiveApp('todoist');
      api.setShadeOpen(false);
      api.setShimActive('todoist-ink-checklist', true, 'todoist');
    });

    // Pillar 1 (INPUT): Voice-to-Action Commander (Calendar / Todoist)
    if (heroInputBtn) {
      heroInputBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        const cur = api.getState().activeAppId;
        const targetApp = cur === 'calendar' ? 'todoist' : 'calendar';
        api.setActiveApp(targetApp, { closeShade: true });
        const tileId = targetApp === 'calendar' ? 'cal_voice_rescheduler' : 'todoist_voice_commander';
        api.triggerTile(tileId, targetApp);
        syncUrl(api.getState());
      });
    }

    // Pillar 2 (VIEW): View Transform Lens (Email 3-Bullet Decision Card / Zoom Rachel Context Briefing)
    if (heroViewBtn) {
      heroViewBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        const cur = api.getState().activeAppId;
        if (cur === 'email') {
          api.setNightAmbience(true);
          api.setActiveApp('zoom', { closeShade: true });
          api.setShimActive('zoom_rachel_context_lens', true, 'zoom');
        } else {
          api.setNightAmbience(false);
          api.setActiveApp('email', { closeShade: true });
          api.setShimActive('email_decision_card', true, 'email');
        }
        syncUrl(api.getState());
      });
    }

    // Pillar 3 (APPLET): Bounded MicroApplet (Spotify A-B Practice Looper / Anki Hesitation Sparkline)
    if (heroAppletBtn) {
      heroAppletBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        const cur = api.getState().activeAppId;
        if (cur === 'spotify') {
          api.setActiveApp('anki', { closeShade: true });
          api.setShimActive('anki_hesitation_coach', true, 'anki');
        } else {
          api.setActiveApp('spotify', { closeShade: true });
          api.setShimActive('spotify_ab_looper', true, 'spotify');
        }
        syncUrl(api.getState());
      });
    }

    // Pillar 4 (PIPE): Live Cross-App Output Pipe (Kindle -> Anki Cloze + Memory Vault)
    if (heroPipeBtn) {
      heroPipeBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        api.setActiveApp('kindle', { closeShade: true });
        api.triggerTile('kindle_pipe_anki', 'kindle');
        syncUrl(api.getState());
      });
    }

    // Ask Daylight AI 4-Pillar Studio
    if (heroAiBtn) {
      heroAiBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setShadeOpen(true);
        api.openCustomizer(api.getState().activeAppId, 0, { tab: 'ai' });
      });
    }

    // Fresh Demo Reset
    if (resetBtn) {
      resetBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        appSim.closeDiagramLightbox();
        api.resetDemo();
      });
    }

    // Top-edge pull-down drag gesture
    let dragStartY = null;
    statusBarEl.addEventListener('pointerdown', (e) => {
      if (e.target.closest('button')) return;
      dragStartY = e.clientY;
      statusBarEl.setPointerCapture(e.pointerId);
    });
    statusBarEl.addEventListener('pointerup', (e) => {
      if (dragStartY === null) return;
      const dy = e.clientY - dragStartY;
      dragStartY = null;
      if (dy > 24) api.setShadeOpen(true);
    });

    // Grabber drag-up to dismiss
    let grabStartY = null;
    shadeGrabberEl.addEventListener('pointerdown', (e) => {
      grabStartY = e.clientY;
      shadeGrabberEl.setPointerCapture(e.pointerId);
    });
    shadeGrabberEl.addEventListener('pointerup', (e) => {
      if (grabStartY === null) return;
      const dy = e.clientY - grabStartY;
      grabStartY = null;
      if (dy < -20) api.setShadeOpen(false);
    });

    // Instant <16ms keyboard shortcuts
    window.addEventListener('keydown', (e) => {
      const tag = (e.target && e.target.tagName) || '';
      if (tag === 'INPUT' || tag === 'TEXTAREA') {
        if (e.key === 'Escape') e.target.blur();
        return;
      }
      if (e.key === 'Escape') {
        if (document.getElementById('sol-draw-on-glass')) {
          api.cancelDrawOnGlass();
        } else if (document.getElementById('sol-diagram-lightbox')) {
          appSim.closeDiagramLightbox();
        } else if (window.SolOSIOOutput?.isOpen?.()) {
          window.SolOSIOOutput.close();
        } else if (window.SolOSIOInput?.isOpen?.()) {
          window.SolOSIOInput.close();
        } else if (window.SolOSInkChecklist?.isOpen?.()) {
          window.SolOSInkChecklist.close();
        } else if (window.SolOSCustomizeModal?.isOpen?.()) {
          api.closeCustomizer();
        } else if (api.getState().shadeOpen) {
          api.setShadeOpen(false);
        }
        return;
      }
      if (e.key >= '1' && e.key <= '5' && !e.metaKey && !e.ctrlKey && !e.altKey) {
        api.setActivePerm(PERM_ORDER[Number(e.key) - 1]);
        api.setShadeOpen(true);
        syncUrl(api.getState());
        return;
      }
      if (e.key === ' ' && !e.metaKey && !e.ctrlKey) {
        e.preventDefault();
        api.toggleShade();
        return;
      }
      if (api.getState().shadeOpen && mountedPermDef && typeof mountedPermDef.onKeyDown === 'function') {
        mountedPermDef.onKeyDown(e, api);
      }
    });

    api.subscribe((state, changeType) => {
      renderChrome(state);
      mountOrUpdatePermutation(state, changeType);
    });

    const initialState = api.getState();
    renderChrome(initialState);
    appSim.render();
    shimRuntime.render();
    mountOrUpdatePermutation(initialState, 'ready');

    if ('serviceWorker' in navigator && (location.protocol === 'https:' || location.hostname === 'localhost' || location.hostname === '127.0.0.1')) {
      navigator.serviceWorker.register('./sw.js').catch(() => {});
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', boot);
  } else {
    boot();
  }
})();
