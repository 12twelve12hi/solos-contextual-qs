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

    const permCompareEl = document.getElementById('proto-perm-compare');
    const permDropdownBtn = document.getElementById('proto-perm-dropdown-btn');
    const permCurrentLabelEl = document.getElementById('proto-perm-current-label');
    const permSwitchEl = document.getElementById('proto-perm-switcher');
    const privacyToggleBtn = document.getElementById('proto-privacy-toggle');
    const privacyIconEl = document.getElementById('proto-privacy-icon');
    const privacyLabelEl = document.getElementById('proto-privacy-label');
    const appSwitchEl = document.getElementById('proto-app-switcher');
    const permTaglineEl = document.getElementById('proto-perm-tagline');
    const shadeBtn = document.getElementById('proto-toggle-shade');
    const nightBtn = document.getElementById('proto-toggle-night');
    const fullBtn = document.getElementById('proto-toggle-full');
    const exitFullBtn = document.getElementById('dc1-exit-fullscreen');

    const heroZoomBtn = document.getElementById('hero-test-zoom-ring');
    const heroInkBtn = document.getElementById('hero-test-todoist-ink');
    const heroPdfOcclusionBtn = document.getElementById('hero-pdf-occlusion');
    const heroWordRedlineBtn = document.getElementById('hero-word-redline');
    const heroEmailDecisionBtn = document.getElementById('hero-email-decision');
    const heroPrivacyBtn = document.getElementById('hero-privacy-toggle');
    const resetBtn = document.getElementById('hero-reset-demo');

    const LOCK_SVG = '<svg width="12" height="12" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="7" width="10" height="7" rx="1.5"/><path d="M5 7V5a3 3 0 0 1 6 0v2"/></svg>';
    const CLOUD_SVG = '<svg width="12" height="12" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M4.5 12.5h7.2a2.8 2.8 0 0 0 .5-5.55A4 4 0 0 0 4.6 5.9 2.6 2.6 0 0 0 4.5 12.5z"/></svg>';

    function getPrivacyModeSafe() {
      if (window.SolOSArtifact && typeof window.SolOSArtifact.getPrivacyMode === 'function') {
        return window.SolOSArtifact.getPrivacyMode();
      }
      return 'local_strict';
    }

    function renderPrivacyToggle() {
      const mode = getPrivacyModeSafe();
      const isCloud = mode === 'cloud_consent';
      if (privacyToggleBtn) {
        privacyToggleBtn.classList.toggle('is-cloud', isCloud);
        privacyToggleBtn.setAttribute('aria-pressed', String(isCloud));
      }
      if (privacyIconEl) {
        privacyIconEl.innerHTML = isCloud ? CLOUD_SVG : LOCK_SVG;
      }
      if (privacyLabelEl) {
        privacyLabelEl.textContent = isCloud ? 'Cloud AI (Consent)' : 'Local-First';
      }
      if (heroPrivacyBtn) {
        heroPrivacyBtn.classList.toggle('is-primary-hero', isCloud);
        heroPrivacyBtn.textContent = isCloud ? 'Privacy: Cloud AI (Consent)' : 'Privacy: Local-First';
      }
    }

    function flipPrivacyMode() {
      const current = getPrivacyModeSafe();
      const next = current === 'cloud_consent' ? 'local_strict' : 'cloud_consent';
      if (window.SolOSArtifact && typeof window.SolOSArtifact.setPrivacyMode === 'function') {
        window.SolOSArtifact.setPrivacyMode(next);
      }
      renderPrivacyToggle();
      api.showToast(
        next === 'cloud_consent'
          ? 'Applied · Privacy Mode: Cloud AI (Per-Action Consent required)'
          : 'Applied · Privacy Mode: Local-First Strict (zero cloud calls)',
        'Applied'
      );
    }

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

      // Quiet Compare A–E Dropdown (Perm B is default V3 UX!)
      const currentPermDef = window.SolOSProto.getPermutation(state.activePermId);
      if (permCurrentLabelEl) {
        permCurrentLabelEl.textContent = currentPermDef?.shortName || PERM_FALLBACK_LABELS[state.activePermId] || 'B · Zero-Swipe';
      }
      if (permSwitchEl) {
        permSwitchEl.innerHTML = PERM_ORDER.map((id) => {
          const def = window.SolOSProto.getPermutation(id);
          const label = def?.shortName || PERM_FALLBACK_LABELS[id];
          const recTag = id === 'b' ? ' · Recommended' : '';
          return `<button class="proto-perm-menu-item ${state.activePermId === id ? 'is-active' : ''}" role="menuitem" data-perm-id="${id}"><span>${label}${recTag}</span>${state.activePermId === id ? '<span>●</span>' : ''}</button>`;
        }).join('');
        permSwitchEl.querySelectorAll('[data-perm-id]').forEach((btn) => {
          btn.addEventListener('click', () => {
            api.setActivePerm(btn.getAttribute('data-perm-id'));
            api.setShadeOpen(true);
            syncUrl(api.getState());
            permSwitchEl.hidden = true;
            if (permDropdownBtn) permDropdownBtn.setAttribute('aria-expanded', 'false');
          });
        });
      }
      renderPrivacyToggle();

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

      // Truthful 5-State Receipt Toast (Previewed · Applied · Queued · Needs your action · Unavailable)
      if (state.toast) {
        const status = state.toast.status;
        if (status) {
          toastEl.innerHTML = `<span class="dc1-toast-status" data-receipt-status="${status.toLowerCase().replace(/\s+/g, '_')}">${status}</span><span>${state.toast.message.replace(new RegExp('^' + status.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '\\s*[·:\\-]\\s*', 'i'), '')}</span>`;
        } else {
          toastEl.textContent = state.toast.message;
        }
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
    if (permDropdownBtn && permSwitchEl) {
      permDropdownBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        const nextOpen = permSwitchEl.hidden;
        permSwitchEl.hidden = !nextOpen;
        permDropdownBtn.setAttribute('aria-expanded', String(nextOpen));
      });
      document.addEventListener('click', (e) => {
        if (permCompareEl && !permCompareEl.contains(e.target)) {
          permSwitchEl.hidden = true;
          permDropdownBtn.setAttribute('aria-expanded', 'false');
        }
      });
    }
    if (privacyToggleBtn) privacyToggleBtn.addEventListener('click', flipPrivacyMode);
    if (heroPrivacyBtn) heroPrivacyBtn.addEventListener('click', flipPrivacyMode);
    if (window.SolOSArtifact && typeof window.SolOSArtifact.subscribePrivacy === 'function') {
      window.SolOSArtifact.subscribePrivacy(() => renderPrivacyToggle());
    }

    shadeBtn.addEventListener('click', () => api.toggleShade());
    pullPillBtn.addEventListener('click', () => api.toggleShade());
    shadeBackdropEl.addEventListener('click', () => api.setShadeOpen(false));
    shadeGrabberEl.addEventListener('click', () => api.setShadeOpen(false));
    nightBtn.addEventListener('click', () => api.setNightAmbience(!api.getState().nightAmbience));
    fullBtn.addEventListener('click', () => document.body.classList.toggle('fullscreen-pwa'));
    exitFullBtn.addEventListener('click', () => document.body.classList.remove('fullscreen-pwa'));

    // Workflow #1: Zoom Ring Light (14 lux dark call -> bounded Light Ring)
    if (heroZoomBtn) {
      heroZoomBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(true);
        api.setActiveApp('zoom');
        api.setShadeOpen(false);
        if (api.isShimActive('zoom_light_ring')) {
          api.setShimActive('zoom_light_ring', false, 'zoom', { silent: true });
        }
        api.showToast('Previewed · Night Call w/ Rachel (14 lux) — activating Light Ring', 'Previewed');
        heroTimer = setTimeout(() => {
          api.setShimActive('zoom_light_ring', true, 'zoom');
        }, 320);
        syncUrl(api.getState());
      });
    }

    // Workflow #2: Todoist Ink + Teaching Rules
    if (heroInkBtn) {
      heroInkBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        api.setActiveApp('todoist');
        api.setShadeOpen(false);
        api.setShimActive('todoist-ink-checklist', true, 'todoist');
        syncUrl(api.getState());
      });
    }

    // Workflow #3: PDF → Anki 15-Second Wacom Image Occlusion
    if (heroPdfOcclusionBtn) {
      heroPdfOcclusionBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        api.setActiveApp('pdf_textbook', { closeShade: true });
        if (window.SolOSImageOcclusion && typeof window.SolOSImageOcclusion.open === 'function') {
          window.SolOSImageOcclusion.open(api);
        } else {
          api.triggerTile('pdf_equation_pipe_anki', 'pdf_textbook');
        }
        syncUrl(api.getState());
      });
    }

    // Workflow #4: Word Monochrome Redline Lens (Read-Only Verified)
    if (heroWordRedlineBtn) {
      heroWordRedlineBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        api.setActiveApp('word', { closeShade: true });
        api.setShimActive('word_redline_diff_lens', true, 'word');
        syncUrl(api.getState());
      });
    }

    // Workflow #5: Truthful Email Decision Card (Zero-Negation-Strip)
    if (heroEmailDecisionBtn) {
      heroEmailDecisionBtn.addEventListener('click', () => {
        if (heroTimer) clearTimeout(heroTimer);
        api.setNightAmbience(false);
        api.setActiveApp('email', { closeShade: true });
        api.setShimActive('email_decision_card', true, 'email');
        syncUrl(api.getState());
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
        } else if (window.SolOSImageOcclusion?.isOpen?.()) {
          window.SolOSImageOcclusion.close();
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
