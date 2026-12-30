/**
 * Sol:OS Contextual Quick Settings — Permutation E: Ambient Dock + Zero-Modal Inline AI Forge (Wave 2)
 * - Full Multi-Turn Inline AI Refinement (`api.refineShim` + `[ ⟲ v1 | v2 ]` + `<16ms` Hold-to-Compare + diff chip)
 * - Auto-Generated Tactile Knobs (`liveControls`) with `🔒` Locked-Knob Preservation
 * - Tier 0–3 Capability Nutrition Labels & Tier 2/3 Consent Gate
 * - Transactional Preview (`api.beginPreviewSession` / `endPreviewSession`) + Live-Peek Forge Collapse (zero orphaned overlays!)
 * - Desktop Mouse + Touch Horizontal Swipe when `!reorderMode`, Drag-and-Drop + Click-to-Swap in `Swap` mode
 * - Progressive disclosure resting state · Page-0 External Launcher grammar (`↗` + 2-tap active-session guard)
 */
(function () {
  function esc(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  let mountEl = null;
  let currentApi = null;
  let currentPage = 1;
  let lastAppId = null;
  let prevShadeOpen = false;

  // Persistent inline forge & reorder state
  let forgeDraft = '';
  let forgeExpanded = false;
  let forgedResult = null;
  let forgedLockedParams = new Set();
  let forgedConsent = false;
  let forgeLivePeek = false;
  let showForgeJson = false;

  let reorderMode = false;
  let swapSourceIdx = null;
  let draggingSlotIdx = null;
  let draggingForged = false;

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

  const PILLAR_CHIPS_BY_APP = {
    zoom: [
      { prompt: 'Show my last coaching notes with Rachel', pillar: 'view', tag: 'VIEW' },
      { prompt: 'Coaching Agenda tracker card', pillar: 'applet', tag: 'APPLET' },
      { prompt: 'Pipe call notes to Todoist + Memory', pillar: 'pipe', tag: 'PIPE' },
      { prompt: 'Thicker top Light Ring', pillar: 'optic', tag: 'OPTIC' }
    ],
    email: [
      { prompt: '3-bullet decision card over this thread', pillar: 'view', tag: 'VIEW' },
      { prompt: 'Pipe meeting ask to Calendar + Todoist', pillar: 'pipe', tag: 'PIPE' },
      { prompt: 'Voice archive newsletters', pillar: 'input', tag: 'INPUT' }
    ],
    spotify: [
      { prompt: 'A–B practice section looper applet', pillar: 'applet', tag: 'APPLET' },
      { prompt: '20m sleep fade', pillar: 'optic', tag: 'OPTIC' }
    ],
    kindle: [
      { prompt: 'Pipe highlight to Anki Cloze card', pillar: 'pipe', tag: 'PIPE' },
      { prompt: 'Chapter concept map lens', pillar: 'view', tag: 'VIEW' }
    ],
    calendar: [
      { prompt: 'Voice reschedule afternoon meetings', pillar: 'input', tag: 'INPUT' },
      { prompt: 'Free deep-work blocks view', pillar: 'view', tag: 'VIEW' }
    ],
    anki: [
      { prompt: 'Hesitation-time sparkline coach', pillar: 'applet', tag: 'APPLET' },
      { prompt: 'Hide streak anxiety (Paper Mat)', pillar: 'view', tag: 'VIEW' }
    ],
    todoist: [
      { prompt: 'Stylus Ink Checklist + diagram crop', pillar: 'input', tag: 'INPUT' },
      { prompt: 'Bulk-lasso defer overdue', pillar: 'input', tag: 'INPUT' }
    ],
    chatgpt: [
      { prompt: 'Persona framing pinboard applet', pillar: 'applet', tag: 'APPLET' },
      { prompt: 'Pipe bullets to Todoist/Vault', pillar: 'pipe', tag: 'PIPE' }
    ],
    word: [
      { prompt: 'Monochrome Track Changes redline diff lens', pillar: 'view', tag: 'VIEW' },
      { prompt: 'Voice dictate margin comment on clause', pillar: 'input', tag: 'INPUT' },
      { prompt: 'Pipe contract obligations to Calendar + Todoist', pillar: 'pipe', tag: 'PIPE' }
    ],
    pdf: [
      { prompt: 'Crop equation/diagram to Anki Cloze card', pillar: 'pipe', tag: 'PIPE' },
      { prompt: 'Chapter concept map & formula lens', pillar: 'view', tag: 'VIEW' },
      { prompt: 'Hide textbook margins (Paper Mat)', pillar: 'view', tag: 'VIEW' }
    ]
  };
  PILLAR_CHIPS_BY_APP.pdf_textbook = PILLAR_CHIPS_BY_APP.pdf;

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

  function renderPillarBadge(api, tile) {
    const p = resolvePillarTag(api, tile);
    return `<span class="sol-pillar-badge" data-pillar="${esc(p.pillar)}">${esc(p.tag)}</span>`;
  }

  function deriveForgeTaintSummary(draft, activeApp) {
    const pol = (draft && draft.dataFlowPolicy) || (draft && draft.solshim && draft.solshim.dataFlowPolicy);
    if (pol) {
      return {
        reads: pol.readsLabel || (Array.isArray(pol.reads) ? pol.reads.join(', ') : pol.sourceTaint || 'Scoped screen'),
        writes: pol.writesLabel || (Array.isArray(pol.writes) ? pol.writes.join(', ') : 'Local overlay'),
        network: pol.networkPolicy || pol.network || 'Local-only',
        hardExcluded: pol.hardExclusions !== false
      };
    }
    const t = draft?.tile?.shim?.type || '';
    const appName = (activeApp && activeApp.name) || 'App';
    if (t === 'cross_app_pipe') return { reads: `${appName} selection`, writes: 'Target App + Memory', network: 'Local-first', hardExcluded: true };
    if (t === 'view_transform') return { reads: `${appName} semantic tree`, writes: 'Read-only Lens', network: 'None', hardExcluded: true };
    if (t === 'micro_applet') return { reads: 'Bounded state (<=20)', writes: 'Sandbox card · Zero eval', network: 'None', hardExcluded: true };
    if (t === 'voice_commander') return { reads: 'Voice + app items', writes: `Staged ${appName} Undo`, network: 'On-device', hardExcluded: true };
    if (t === 'ink_checklist_modal') return { reads: 'EMR ink strokes', writes: 'Todoist + PNG crops', network: 'Allowlisted API', hardExcluded: false };
    return { reads: 'None', writes: 'Visual overlay only', network: 'None', hardExcluded: false };
  }

  function getForgeChips(appMeta) {
    if (forgedResult) {
      const t = forgedResult.tile?.shim?.type;
      if (t === 'light_ring') return ['Thicker top', 'Softer inner edge', 'Warmer', 'Bottom cutout'];
      if (t === 'view_transform') return ['Compact 3 bullets', 'Pin top-right', 'Add Memory link', 'Collapsible'];
      if (t === 'micro_applet') return ['Add rep counter', 'Compact pill', 'Pin bottom-right', 'Bridge to Todoist'];
      if (t === 'cross_app_pipe') return ['Also log to Memory', 'Require 2s stage', 'Strict local-only'];
      if (t === 'voice_commander') return ['Visual staging', 'Add Undo banner', 'Dry-run only'];
      if (t === 'overlay_bar') return ['Move to bottom', 'Move to top', '+5m longer', '-5m shorter'];
      if (t === 'focus_mask') return ['Opaque Paper Mat', 'Darker veil', 'Peripheral edges', 'Bottom half'];
      return ['Compact layout', 'Move to bottom', 'Strict local-only'];
    }
    const appId = (appMeta && appMeta.id) || 'zoom';
    const curated = PILLAR_CHIPS_BY_APP[appId] || [];
    const seen = new Set();
    const out = [];
    for (const item of curated) {
      const k = item.prompt.toLowerCase();
      if (!seen.has(k)) { seen.add(k); out.push(item); }
      if (out.length >= 4) break;
    }
    if (out.length < 4) {
      const fallback = [
        { prompt: 'Hide clutter (Paper Mat)', pillar: 'view', tag: 'VIEW' },
        { prompt: 'Pipe notes to Todoist + Memory', pillar: 'pipe', tag: 'PIPE' }
      ];
      for (const item of fallback) {
        const k = item.prompt.toLowerCase();
        if (!seen.has(k)) { seen.add(k); out.push(item); }
        if (out.length >= 4) break;
      }
    }
    return out;
  }

  function formatKnobValue(ctrl, val) {
    if (ctrl.controlType === 'toggle') return val ? 'ON' : 'OFF';
    if (ctrl.controlType === 'segmented') return String(val).replace(/_/g, ' ');
    if (ctrl.unit === '%') return `${Math.round(Number(val) * (Number(ctrl.max) <= 1 ? 100 : 1))}%`;
    if (ctrl.unit === '×') return `${Number(val).toFixed(1)}×`;
    return `${val}${ctrl.unit || ''}`;
  }

  function toSchemaSpatialPlacement(boundsPct, regionLabel, locked) {
    const out = {
      layoutMode: 'floating_card',
      lockedByUserGesture: Boolean(locked)
    };
    if (boundsPct) {
      const rawW = Number(boundsPct.w ?? boundsPct.width ?? 34);
      const rawH = Number(boundsPct.h ?? boundsPct.height ?? 24);
      const rawX = Number(boundsPct.x ?? 0);
      const rawY = Number(boundsPct.y ?? 0);
      const scale = (rawW > 1 || rawH > 1 || rawX > 1 || rawY > 1) ? 0.01 : 1;
      const clamp = (v, lo, hi) => Math.round(Math.max(lo, Math.min(hi, v)) * 1000) / 1000;
      out.boundsPct = {
        x: clamp(rawX * scale, 0, 0.95),
        y: clamp(rawY * scale, 0, 0.95),
        w: clamp(rawW * scale, 0.05, 1),
        h: clamp(rawH * scale, 0.04, 1)
      };
    }
    const label = String(regionLabel || '').trim().slice(0, 48);
    if (label) out.semanticRegionLabel = label;
    return out;
  }

  function applyKnobToForged(paramPath, value, api) {
    if (!forgedResult || !forgedResult.tile?.shim?.config) return;
    const tile = forgedResult.tile;
    const cfg = tile.shim.config;

    if (paramPath === 'topMultiplier') {
      cfg.edgeMultipliers = Object.assign({ top: 1.2, right: 1.0, bottom: 0.25, left: 1.0 }, cfg.edgeMultipliers || {});
      cfg.edgeMultipliers.top = Number(value);
      api.updateShimConfig(tile.id, { topMultiplier: Number(value) });
    } else if (paramPath === 'innerFeatherDp') {
      cfg.innerFeatherDp = Number(value);
      cfg.featherDp = Number(value);
      api.updateShimConfig(tile.id, { innerFeatherDp: Number(value), featherDp: Number(value) });
    } else {
      cfg[paramPath] = value;
      api.updateShimConfig(tile.id, { [paramPath]: value });
    }

    forgedLockedParams.add(paramPath);
    forgedResult.lockedParams = [...forgedLockedParams];

    if (window.SolOSAiComposer) {
      forgedResult.liveControls = window.SolOSAiComposer.buildLiveControls(tile.shim);
      const app = api.getState().catalog?.apps?.[forgedResult.appId];
      const meta = {
        version: `2.${(forgedResult.revision || 1) - 1}.0`,
        originalPrompt: forgedResult.originalPrompt,
        refinementHistory: forgedResult.refinementHistory,
        createdAt: forgedResult.createdAt
      };
      if (typeof window.SolOSAiComposer.toSolShimV2 === 'function') {
        forgedResult.solshim = window.SolOSAiComposer.toSolShimV2(tile, app, meta);
      } else if (typeof window.SolOSAiComposer.toSolShimV1 === 'function') {
        forgedResult.solshim = window.SolOSAiComposer.toSolShimV1(tile, app, meta);
      }
      if (forgedResult.solshim && tile.shim?.config?.boundsPct) {
        forgedResult.solshim.spatialPlacement = toSchemaSpatialPlacement(
          tile.shim.config.boundsPct,
          tile.shim.config.regionLabel || '',
          forgedLockedParams.has('spatialBounds')
        );
      }
      if (forgedResult.solshim && forgedResult.solshim.metadata && forgedLockedParams.size > 0) {
        forgedResult.solshim.metadata.lockedParams = [...forgedLockedParams];
      }
    }
  }

  function setPage(pageIdx, animate) {
    const clamped = Math.max(0, Math.min(2, pageIdx));
    currentPage = clamped;
    if (!mountEl) return;

    const track = mountEl.querySelector('.sol-pe-track');
    if (track) {
      track.classList.toggle('is-dragging', animate === false);
      track.style.transform = `translate3d(-${(clamped * 100) / 3}%, 0, 0)`;
    }
    mountEl.querySelectorAll('.sol-pe-tab').forEach((tab, idx) => {
      tab.classList.toggle('is-active', idx === clamped);
      tab.setAttribute('aria-selected', String(idx === clamped));
    });
  }

  function renderContextualTile(api, tile, slotIdx) {
    const isActive = Boolean(tile.isActive);
    const isSelected = reorderMode && swapSourceIdx === slotIdx;
    const sub = tile.liveSubtitle || tile.subtitle || '';
    const isTunable = tile.shim && ['light_ring', 'overlay_bar', 'focus_mask', 'view_transform', 'micro_applet', 'voice_commander', 'cross_app_pipe'].includes(tile.shim.type);
    const showSlotBadge = reorderMode || Boolean(forgedResult);

    return `
      <div
        class="sol-de-tile ${isActive ? 'is-active' : ''} ${tile.featured ? 'is-featured' : ''} ${isSelected ? 'is-swap-selected' : ''}"
        role="button"
        tabindex="0"
        draggable="${reorderMode ? 'true' : 'false'}"
        data-pe-tile="${esc(tile.id)}"
        data-pe-slot="${slotIdx}"
        data-pe-ctx="1"
        aria-pressed="${tile.toggleable ? String(isActive) : 'false'}"
        title="${reorderMode ? 'Drag or tap two tiles to swap slots' : esc(tile.description || tile.label)}"
      >
        <div class="sol-de-tile-top">
          <span class="sol-de-tile-icon">${api.icon(reorderMode ? 'grip' : tile.icon, 17)}</span>
          <span class="sol-de-tile-badges">
            ${tile.source === 'ai' ? '<span class="sol-de-ai-tag">AI</span>' : renderPillarBadge(api, tile)}
            ${isActive ? '<span class="sol-de-live-dot" aria-hidden="true"></span>' : ''}
            <button
              type="button"
              class="sol-de-tile-edit"
              data-pe-edit-slot="${slotIdx}"
              data-pe-edit-tile="${esc(tile.id)}"
              data-pe-edit-tab="${isActive && isTunable ? 'tune' : 'swap'}"
              aria-label="Customize ${esc(tile.label)}"
              title="${isActive && isTunable ? 'Tune parameters' : 'Swap or customize slot'}"
            >${api.icon(isActive && isTunable ? 'sliders' : 'more', 14)}</button>
          </span>
        </div>
        <div class="sol-de-tile-text">
          <div class="sol-de-tile-label">${esc(tile.label)}</div>
          <div class="sol-de-tile-sub">${esc(sub)}</div>
        </div>
        ${showSlotBadge ? `<span class="sol-pe-slot-num">${slotIdx + 1}</span>` : ''}
      </div>
    `;
  }

  function renderLockSvg(api, size) {
    if (api && typeof api.icon === 'function') return api.icon('lock', size || 11);
    return '<svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>';
  }

  function cleanRegionLabel(rawLabel, appName) {
    let s = String(rawLabel || '').trim();
    if (!s) return '';
    s = s.replace(/\s*\(\s*\d+(?:\.\d+)?%\s*[×x]\s*\d+(?:\.\d+)?%\s*\)\s*$/i, '').trim();
    if (appName) {
      const escapedApp = String(appName).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      s = s.replace(new RegExp(`^${escapedApp}\\s*[·:-]\\s*`, 'i'), '').trim();
    }
    return s;
  }

  function renderForgedKnobs(draft, api) {
    const controls = Array.isArray(draft.liveControls) ? draft.liveControls.slice(0, 4) : [];
    if (!controls.length) return '';

    return `
      <div class="sol-ai-knobs">
        ${controls.map((ctrl) => {
          const isLocked = forgedLockedParams.has(ctrl.paramPath);
          const disp = formatKnobValue(ctrl, ctrl.value);
          if (ctrl.controlType === 'slider') {
            return `
              <div class="sol-ai-knob ${isLocked ? 'is-locked' : ''}" data-pe-knob-wrap="${esc(ctrl.paramPath)}">
                <div class="sol-ai-knob-head">
                  <span>${esc(ctrl.label)}</span>
                  <span class="sol-ai-knob-right">
                    <span data-pe-knob-val="${esc(ctrl.paramPath)}">${esc(disp)}</span>
                    <button type="button" class="sol-ai-lock-btn ${isLocked ? 'is-locked' : ''}" data-pe-toggle-lock="${esc(ctrl.paramPath)}" title="${isLocked ? 'Locked against AI refinements' : 'Lock this knob'}">${isLocked ? renderLockSvg(api, 11) : '○'}</button>
                  </span>
                </div>
                <input type="range" class="sol-de-range" min="${ctrl.min}" max="${ctrl.max}" step="${ctrl.step}" value="${ctrl.value}" data-pe-knob-slider="${esc(ctrl.paramPath)}" aria-label="${esc(ctrl.label)}" />
              </div>
            `;
          }
          if (ctrl.controlType === 'segmented') {
            return `
              <div class="sol-ai-knob ${isLocked ? 'is-locked' : ''}">
                <div class="sol-ai-knob-head">
                  <span>${esc(ctrl.label)}</span>
                  <button type="button" class="sol-ai-lock-btn ${isLocked ? 'is-locked' : ''}" data-pe-toggle-lock="${esc(ctrl.paramPath)}">${isLocked ? renderLockSvg(api, 11) : '○'}</button>
                </div>
                <div class="sol-ai-seg-group">
                  ${(ctrl.options || []).map((opt) => `
                    <button type="button" class="sol-ai-seg-btn ${ctrl.value === opt ? 'is-active' : ''}" data-pe-set-knob="${esc(ctrl.paramPath)}" data-val="${esc(opt)}">${esc(String(opt).replace(/_/g, ' '))}</button>
                  `).join('')}
                </div>
              </div>
            `;
          }
          return `
            <div class="sol-ai-knob ${isLocked ? 'is-locked' : ''}">
              <div class="sol-ai-knob-head">
                <span>${esc(ctrl.label)}</span>
                <button type="button" class="sol-ai-seg-btn ${ctrl.value ? 'is-active' : ''}" style="flex:0 0 auto;padding:2px 9px;" data-pe-set-knob="${esc(ctrl.paramPath)}" data-val="${!ctrl.value}">${ctrl.value ? 'ON' : 'OFF'}</button>
              </div>
            </div>
          `;
        }).join('')}
      </div>
    `;
  }

  function renderForgePreview(api, activeApp) {
    if (!forgedResult) return '';
    const tile = forgedResult.tile;
    const isLive = api.isShimActive(tile.id);
    const history = Array.isArray(forgedResult.history) ? forgedResult.history : [];
    const capSum = forgedResult.capabilitySummary;
    const requiresConsent = Boolean(capSum && capSum.requiresConsent);
    const canDrop = !requiresConsent || forgedConsent;
    const taint = deriveForgeTaintSummary(forgedResult, activeApp);
    const schemaVer = (forgedResult.solshim && forgedResult.solshim.schemaVersion) || 'solshim/2.0';

    return `
      <div class="sol-pe-preview" draggable="true" data-pe-forged-card="1" title="Drag onto Slot 1–6 above or tap a slot button below">
        <div class="sol-pe-preview-head">
          <div class="sol-pe-preview-id">
            <span class="sol-pe-preview-grip" title="Drag onto any contextual slot above">
              ${api.icon('grip', 14)}
            </span>
            <span class="sol-pe-preview-icon">${api.icon(tile.icon, 16)}</span>
            <div style="min-width:0;">
              <div class="sol-pe-preview-title">
                <span>${esc(tile.label)}</span>
                ${renderPillarBadge(api, tile)}
                ${capSum ? `<span class="sol-ai-tier-pill ${capSum.maxTier >= 2 ? 'is-high-tier' : ''}" style="padding:1px 6px;">T${capSum.maxTier}</span>` : ''}
              </div>
              <div class="sol-pe-preview-sub">${esc(forgedResult.summary)}</div>
            </div>
          </div>
          <div style="display:flex;align-items:center;gap:4px;flex-shrink:0;">
            <button type="button" class="sol-pe-slot-btn" data-pe-toggle-json="1" title="Inspect ${esc(schemaVer)} JSON">
              ${showForgeJson ? 'Hide' : '{ }'}
            </button>
            <button type="button" class="sol-pe-slot-btn" data-pe-dismiss-forge="1" aria-label="Dismiss forged preview">
              ${api.icon('x', 12)}
            </button>
          </div>
        </div>

        ${history.length > 0 ? `
          <div class="sol-ai-rev-bar">
            <div class="sol-ai-rev-group">
              ${history.map((rev) => `
                <button type="button" class="sol-ai-rev-btn ${rev.revision === forgedResult.revision ? 'is-active' : ''}" data-pe-jump-rev="${rev.revision}">${rev.revision === 1 ? '⟲ v1' : `v${rev.revision}`}</button>
              `).join('')}
            </div>
            <div style="display:flex;align-items:center;gap:4px;">
              <button type="button" class="sol-cm-dog-btn" data-pe-draw-glass="1" title="Draw exact placement rectangle over live app">✎ Place</button>
              ${history.length > 1 ? `
                <button type="button" class="sol-ai-compare-btn" data-pe-hold-compare="1">Hold: Compare v1</button>
              ` : ''}
            </div>
          </div>
        ` : ''}

        ${forgedResult.diffSummary ? `<div class="sol-ai-diff-chip">${esc(forgedResult.diffSummary)}</div>` : ''}

        ${renderForgedKnobs(forgedResult, api)}

        <div class="sol-taint-strip" aria-label="Data-Flow Taint Preview">
          <span class="sol-taint-pill">Reads: ${esc(taint.reads)}</span>
          <span class="sol-taint-pill">Writes: ${esc(taint.writes)}</span>
          <span class="sol-taint-pill">Net: ${esc(taint.network)}</span>
          ${taint.hardExcluded ? '<span class="sol-taint-pill is-strict">Banking Locked</span>' : ''}
        </div>

        ${capSum ? `
          <div class="sol-ai-nutrition">
            <div class="sol-ai-tier-head">
              <span class="sol-ai-tier-pill ${capSum.maxTier >= 2 ? 'is-high-tier' : ''}">${esc(capSum.maxTierMeta.label)}</span>
              <span class="sol-ai-tier-desc">${esc(capSum.maxTierMeta.badge)}</span>
            </div>
            ${requiresConsent ? `
              <label class="sol-ai-consent-row">
                <input type="checkbox" data-pe-consent="1" ${forgedConsent ? 'checked' : ''} />
                <span>Approve Tier ${capSum.maxTier} capability for ${esc(activeApp.name)} before pinning</span>
              </label>
            ` : ''}
          </div>
        ` : ''}

        ${showForgeJson ? `<pre class="sol-pe-json-box">${esc(JSON.stringify(forgedResult.solshim, null, 2))}</pre>` : ''}

        <div class="sol-pe-preview-actions">
          <div style="display:inline-flex;align-items:center;gap:5px;">
            <button type="button" class="sol-de-pill-btn ${isLive ? 'is-solid' : ''}" data-pe-try-live="1">
              ${api.icon(isLive ? 'pause' : 'play', 12)} ${isLive ? 'Stop Preview' : 'Try Live'}
            </button>
          </div>

          <div class="sol-pe-slot-drops">
            <span class="sol-pe-drop-label">Drop →</span>
            ${[0, 1, 2, 3, 4, 5].map((i) => `
              <button type="button" class="sol-pe-slot-btn" data-pe-drop-slot="${i}" ${canDrop ? '' : 'disabled'} title="Place into Slot ${i + 1}">${i + 1}</button>
            `).join('')}
            <button type="button" class="sol-pe-slot-btn" data-pe-drop-slot="shelf" ${canDrop ? '' : 'disabled'} title="Save to Page 2 AI Shims">+AI</button>
          </div>
        </div>
      </div>
    `;
  }

  function renderHtml(api) {
    const state = api.getState();
    const activeApp = (state.catalog && state.catalog.apps[state.activeAppId]) || {
      id: 'zoom',
      name: 'Zoom',
      icon: 'video',
      accentTag: '',
      aiPromptChips: []
    };

    const pinnedApps = api.getPinnedApps();
    const contextualSlots = api.getContextualSlots(activeApp.id);
    const customShims = api.getCustomShims(activeApp.id);
    const systemSettings = api.getSystemSettings();
    const chips = getForgeChips(activeApp);
    const isRefining = Boolean(forgedResult);

    const brightnessPct = Math.round((state.brightness ?? 0.58) * 100);
    const warmthPct = Math.round((state.warmth ?? 0.42) * 100);
    const zone = api.formatBrightnessZone(state.brightness ?? 0.58);

    const aiPageCards = customShims
      .slice(0, 5)
      .map((t) => `
        <div class="sol-de-tile ${t.isActive ? 'is-active' : ''}" role="button" tabindex="0" data-pe-tile="${esc(t.id)}">
          <div class="sol-de-tile-top">
            <span class="sol-de-tile-icon">${api.icon(t.icon, 17)}</span>
            <span class="sol-de-tile-badges">
              <span class="sol-de-ai-tag">AI</span>
              ${t.isActive ? '<span class="sol-de-live-dot"></span>' : ''}
            </span>
          </div>
          <div class="sol-de-tile-text">
            <div class="sol-de-tile-label">${esc(t.label)}</div>
            <div class="sol-de-tile-sub">${esc(t.liveSubtitle || t.subtitle || '')}</div>
          </div>
        </div>
      `)
      .join('');

    const showUpperGrid = !(forgeLivePeek && forgedResult);

    return `
      <section class="sol-pe-panel ${forgeLivePeek ? 'is-forge-live-peek' : ''}" aria-label="Sol:OS Ambient Dock & Inline AI Forge Quick Settings">
        ${showUpperGrid ? `
          <header class="sol-de-header">
            <div class="sol-de-timeblock">
              <span class="sol-de-clock">${esc(api.formatTime())}</span>
              <span class="sol-de-date">${esc(api.formatDate())}</span>
            </div>
            <div class="sol-de-header-right">
              <button type="button" class="sol-de-app-pill" data-pe-cycle-app="1" title="Switch simulated foreground app">
                ${api.icon(activeApp.icon, 13)}
                <span>${esc(activeApp.name)}</span>
                ${activeApp.accentTag ? `<span class="sol-de-app-pill-tag">${esc(activeApp.accentTag)}</span>` : ''}
              </button>
              <span class="sol-de-battery">plenty · 86%</span>
              <button type="button" class="sol-de-icon-btn" data-pe-close-shade="1" aria-label="Close Quick Settings">
                ${api.icon('chevron_up', 15)}
              </button>
            </div>
          </header>

          <div class="sol-de-sliders">
            <label class="sol-de-slider-card" data-pe-slider-wrap="brightness">
              <div class="sol-de-slider-meta">
                <span class="sol-de-slider-label" data-pe-light-label="1">${api.icon('sun', 12)} Light · ${brightnessPct}%</span>
                <span class="sol-de-slider-zone" data-pe-light-zone="1">${esc(zone)}</span>
              </div>
              <input type="range" class="sol-de-range" min="0" max="100" value="${brightnessPct}" data-pe-slider="brightness" aria-label="Frontlight brightness" />
            </label>
            <label class="sol-de-slider-card" data-pe-slider-wrap="warmth">
              <div class="sol-de-slider-meta">
                <span class="sol-de-slider-label">${api.icon('warmth', 12)} Warmth</span>
                <span class="sol-de-slider-zone" data-pe-warmth-zone="1">${warmthPct <= 10 ? 'paper white' : warmthPct >= 85 ? 'pure amber' : `${warmthPct}% amber`}</span>
              </div>
              <input type="range" class="sol-de-range" min="0" max="100" value="${warmthPct}" data-pe-slider="warmth" aria-label="Amber frontlight warmth" />
            </label>
          </div>

          <div class="sol-de-split">
            <!-- Left-6 Swipeable Contextual Dock -->
            <div class="sol-pe-left-wrap">
              <div class="sol-de-zone-head">
                <div class="sol-pe-tabs" role="tablist">
                  <button type="button" role="tab" aria-selected="${currentPage === 0}" class="sol-pe-tab ${currentPage === 0 ? 'is-active' : ''}" data-pe-tab="0">Apps ↗</button>
                  <button type="button" role="tab" aria-selected="${currentPage === 1}" class="sol-pe-tab ${currentPage === 1 ? 'is-active' : ''}" data-pe-tab="1">${esc(activeApp.name)}</button>
                  <button type="button" role="tab" aria-selected="${currentPage === 2}" class="sol-pe-tab ${currentPage === 2 ? 'is-active' : ''}" data-pe-tab="2">AI${customShims.length ? ` (${customShims.length})` : ''}</button>
                </div>
                <button type="button" class="sol-pe-reorder-btn ${reorderMode ? 'is-active' : ''}" data-pe-toggle-reorder="1" title="Drag-and-drop or tap two tiles to reorder slots">
                  ${api.icon('swap', 12)} ${reorderMode ? 'Done' : 'Swap'}
                </button>
              </div>

              ${reorderMode ? `
                <div class="sol-pe-swap-banner">
                  <span>${swapSourceIdx === null ? 'Drag any tile or tap two slots to swap' : `Selected Slot #${swapSourceIdx + 1} — tap target slot`}</span>
                  <button type="button" class="sol-pe-slot-btn" data-pe-toggle-reorder="1">Done</button>
                </div>
              ` : ''}

              <div class="sol-pe-viewport">
                <div class="sol-pe-track" style="transform:translate3d(-${(currentPage * 100) / 3}%, 0, 0);">
                  <!-- Page 0: Distinct External App Launchers -->
                  <div class="sol-pe-page">
                    <div class="sol-de-grid">
                      ${pinnedApps.map((p) => {
                        const isConfirming = confirmLeaveAppId === p.appId;
                        return `
                          <div class="sol-de-tile is-launcher ${p.isCurrent ? 'is-current-app' : ''} ${isConfirming ? 'is-confirm-leave' : ''}" role="button" tabindex="0" data-pe-pin-app="${esc(p.appId)}">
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
                  <div class="sol-pe-page">
                    <div class="sol-de-grid">
                      ${contextualSlots.map((t, idx) => renderContextualTile(api, t, idx)).join('')}
                    </div>
                  </div>

                  <!-- Page 2: Custom AI Shims -->
                  <div class="sol-pe-page">
                    <div class="sol-de-grid">
                      ${aiPageCards}
                      <div class="sol-de-tile is-ai-add" role="button" tabindex="0" data-pe-focus-forge="1">
                        <span class="sol-de-tile-icon">${api.icon('sparkles', 17)}</span>
                        <div class="sol-de-tile-label">+ Forge Below</div>
                        <div class="sol-de-tile-sub">Zero-modal AI bar</div>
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
                  <button type="button" class="sol-de-tile ${s.active ? 'is-active' : ''}" data-pe-sys="${esc(s.settingKey)}" aria-pressed="${s.active}">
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
        ` : `
          <div class="sol-pe-live-banner">
            <span>${api.icon('eye', 13)} Live-Peek Forge · Testing over ${esc(activeApp.name)}</span>
            <button type="button" class="sol-pe-live-banner-btn" data-pe-exit-live-peek="1">Show 6+6 Grid</button>
          </div>
        `}

        <!-- Zero-Modal Persistent Inline AI Forge Bar -->
        <div class="sol-pe-forge ${forgeExpanded || isRefining ? 'is-expanded' : ''}" data-pe-forge="1" aria-label="Inline Daylight AI Shim Forge">
          <form class="sol-pe-forge-bar" data-pe-forge-form="1">
            <span class="sol-pe-forge-icon">${api.icon('sparkles', 15)}</span>
            <input
              type="text"
              class="sol-pe-forge-input"
              id="sol-pe-forge-input"
              value="${esc(forgeDraft)}"
              placeholder="${isRefining ? `Refine v${forgedResult.revision || 1}: "thicker top", "warmer", "bottom"...` : `Ask Daylight AI for ${esc(activeApp.name)}...`}"
              autocomplete="off"
              aria-label="Ask Daylight AI for ${esc(activeApp.name)}"
            />
            ${isRefining ? `<button type="button" class="sol-pe-slot-btn" data-pe-reset-forge="1" title="Start a brand-new shim">+New</button>` : ''}
            <button type="submit" class="sol-pe-forge-submit">${isRefining ? `Refine v${(forgedResult.revision || 1) + 1}` : 'Forge'}</button>
          </form>

          <div class="sol-pe-chips" aria-label="${isRefining ? 'Refinement suggestions' : '4-Pillar AI suggestions'}">
            ${isRefining
              ? chips.map((c) => `<button type="button" class="sol-pe-chip" data-pe-chip="${esc(c)}">${esc(c)}</button>`).join('')
              : chips.map((c) => `
                  <button type="button" class="sol-pe-chip is-pillar-chip" data-pe-chip="${esc(c.prompt)}">
                    <span class="sol-chip-pillar" data-pillar="${esc(c.pillar)}">${esc(c.tag)}</span>
                    <span>${esc(c.prompt)}</span>
                  </button>
                `).join('')}
          </div>

          ${renderForgePreview(api, activeApp)}
        </div>

        ${showUpperGrid ? `
          <footer class="sol-de-footer-bar">
            <button type="button" class="sol-de-pill-btn" data-pe-open-modal="1">
              ${api.icon('sliders', 12)} Full Studio
            </button>
            <span style="font-family:var(--font-mono,monospace);font-size:10px;color:var(--de-sub);">Swipe ←/→ · Tap Forge for live AI chips</span>
          </footer>
        ` : ''}
      </section>
    `;
  }

  function runForgeOrRefine(promptText, api) {
    const appId = api.getState().activeAppId;
    const clean = (promptText || '').trim();
    if (forgedResult && clean) {
      const wasLive = api.isShimActive(forgedResult.tile.id);
      const lockedBounds = forgedLockedParams.has('spatialBounds')
        ? forgedResult.tile?.shim?.config?.boundsPct
        : null;
      const lockedRegion = forgedLockedParams.has('spatialBounds')
        ? forgedResult.tile?.shim?.config?.regionLabel
        : null;
      forgedResult = api.refineShim(forgedResult, clean, forgedLockedParams);
      if (lockedBounds && forgedResult?.tile?.shim?.config) {
        forgedResult.tile.shim.config.boundsPct = lockedBounds;
        forgedResult.tile.shim.config.spatialBounds = lockedBounds;
        if (lockedRegion) forgedResult.tile.shim.config.regionLabel = lockedRegion;
        if (forgedResult.solshim) {
          forgedResult.solshim.spatialPlacement = toSchemaSpatialPlacement(lockedBounds, lockedRegion || '', true);
          if (forgedResult.solshim.metadata) {
            forgedResult.solshim.metadata.lockedParams = [...forgedLockedParams];
          }
        }
      }
      forgeDraft = '';
      if (wasLive && typeof api.beginPreviewSession === 'function') {
        api.beginPreviewSession(forgedResult.tile, appId);
      }
      if (mountEl) render(mountEl, api);
      return;
    }

    if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
    const effective = clean || 'Thick 64dp night light ring for Rachel';
    forgeDraft = '';
    forgeExpanded = true;
    forgedLockedParams = new Set();
    forgedConsent = false;
    forgeLivePeek = false;
    forgedResult = api.synthesizeShim(effective, appId);
    showForgeJson = false;
    if (mountEl) render(mountEl, api);
  }

  function wireInteractions(container, api) {
    runCleanups();
    const panel = container.querySelector('.sol-pe-panel');
    if (!panel) return;

    // 1. Inline AI Forge form & progressive chip reveal on focus
    const forgeBox = panel.querySelector('[data-pe-forge]');
    const form = panel.querySelector('[data-pe-forge-form]');
    const input = panel.querySelector('#sol-pe-forge-input');
    if (input) {
      input.addEventListener('focus', () => {
        if (!forgeExpanded) {
          forgeExpanded = true;
          if (forgeBox) forgeBox.classList.add('is-expanded');
        }
      });
      input.addEventListener('input', () => { forgeDraft = input.value; });
    }
    if (form) {
      form.addEventListener('submit', (e) => {
        e.preventDefault();
        runForgeOrRefine(input ? input.value : forgeDraft, api);
      });
    }

    // 2. Drag-and-Drop (enabled when reorderMode === true OR dragging a forged preview card)
    const slotTiles = panel.querySelectorAll('[data-pe-ctx="1"]');
    slotTiles.forEach((el) => {
      const idx = Number(el.getAttribute('data-pe-slot'));
      el.addEventListener('dragstart', (e) => {
        if (!reorderMode) { e.preventDefault(); return; }
        draggingSlotIdx = idx;
        draggingForged = false;
        el.classList.add('is-dragging');
        if (e.dataTransfer) { e.dataTransfer.effectAllowed = 'move'; e.dataTransfer.setData('text/plain', `slot:${idx}`); }
      });
      el.addEventListener('dragend', () => {
        draggingSlotIdx = null;
        el.classList.remove('is-dragging');
        panel.querySelectorAll('.is-drop-target').forEach((n) => n.classList.remove('is-drop-target'));
      });
      el.addEventListener('dragover', (e) => {
        if ((draggingSlotIdx !== null && draggingSlotIdx !== idx) || (draggingForged && forgedResult)) {
          e.preventDefault();
          el.classList.add('is-drop-target');
        }
      });
      el.addEventListener('dragleave', () => { el.classList.remove('is-drop-target'); });
      el.addEventListener('drop', (e) => {
        e.preventDefault();
        el.classList.remove('is-drop-target');
        const appId = api.getState().activeAppId;
        if (draggingForged && forgedResult) {
          const capSum = forgedResult.capabilitySummary;
          if (capSum && capSum.requiresConsent && !forgedConsent) {
            api.showToast(`Approve Tier ${capSum.maxTier} capability checkbox before dropping`);
            return;
          }
          api.addCustomShim(appId, forgedResult.tile, idx);
          forgedResult = null;
          forgeLivePeek = false;
          forgeDraft = '';
          draggingForged = false;
          setPage(1, true);
          return;
        }
        if (draggingSlotIdx !== null && draggingSlotIdx !== idx) {
          api.reorderSlots(appId, draggingSlotIdx, idx);
          api.showToast(`Swapped Slot #${draggingSlotIdx + 1} ↔ Slot #${idx + 1}`);
          draggingSlotIdx = null;
        }
      });
    });

    const forgedCard = panel.querySelector('[data-pe-forged-card]');
    if (forgedCard) {
      forgedCard.addEventListener('dragstart', (e) => {
        if (forgeLivePeek) { forgeLivePeek = false; }
        draggingForged = true;
        draggingSlotIdx = null;
        if (currentPage !== 1) setPage(1, true);
        if (e.dataTransfer) { e.dataTransfer.effectAllowed = 'copyMove'; e.dataTransfer.setData('text/plain', 'forged-shim'); }
      });
      forgedCard.addEventListener('dragend', () => {
        draggingForged = false;
        panel.querySelectorAll('.is-drop-target').forEach((n) => n.classList.remove('is-drop-target'));
      });
    }

    // 3. Horizontal swipe (Desktop Mouse + Touch!) whenever !reorderMode
    const viewport = panel.querySelector('.sol-pe-viewport');
    const track = panel.querySelector('.sol-pe-track');
    if (viewport && track) {
      let swiping = false;
      let startX = 0;
      let startY = 0;
      let dx = 0;
      let locked = false;

      const onDown = (e) => {
        if (reorderMode) return;
        if (e.button !== 0 && e.pointerType === 'mouse') return;
        if (e.target.closest('button')) return;
        swiping = true;
        locked = false;
        dx = 0;
        startX = e.clientX;
        startY = e.clientY;
      };

      const onMove = (e) => {
        if (!swiping) return;
        const curDx = e.clientX - startX;
        const curDy = e.clientY - startY;
        if (!locked) {
          if (Math.abs(curDx) > 10 && Math.abs(curDx) > Math.abs(curDy)) {
            locked = true;
            if (longPressTimer) { clearTimeout(longPressTimer); longPressTimer = null; }
            track.classList.add('is-dragging');
          } else if (Math.abs(curDy) > 14) {
            swiping = false;
            return;
          }
        }
        if (!locked) return;
        dx = curDx;
        const width = Math.max(1, viewport.clientWidth);
        const continuous = Math.max(-0.18, Math.min(2.18, currentPage - dx / width));
        track.style.transform = `translate3d(-${(continuous * 100) / 3}%, 0, 0)`;
      };

      const onUp = () => {
        if (!swiping) return;
        swiping = false;
        if (!locked) return;
        track.classList.remove('is-dragging');
        const width = Math.max(1, viewport.clientWidth);
        let next = currentPage;
        // Higher 0.28 threshold entering Page 0 App Launchers
        const rightThresh = currentPage === 1 ? width * 0.28 : width * 0.2;
        if (dx < -width * 0.2) next = Math.min(2, currentPage + 1);
        else if (dx > rightThresh) next = Math.max(0, currentPage - 1);
        setPage(next, true);
        suppressNextClick = true;
        setTimeout(() => { suppressNextClick = false; }, 60);
      };

      viewport.addEventListener('pointerdown', onDown);
      window.addEventListener('pointermove', onMove);
      window.addEventListener('pointerup', onUp);
      window.addEventListener('pointercancel', onUp);
      cleanupFns.push(() => {
        window.removeEventListener('pointermove', onMove);
        window.removeEventListener('pointerup', onUp);
        window.removeEventListener('pointercancel', onUp);
      });
    }

    // 4. Long-press on contextual slot opens full Customize Studio
    panel.addEventListener('pointerdown', (e) => {
      if (reorderMode) return;
      const tileEl = e.target.closest('[data-pe-ctx="1"]');
      if (!tileEl || e.target.closest('[data-pe-edit-slot]')) return;
      const slot = Number(tileEl.getAttribute('data-pe-slot'));
      const tid = tileEl.getAttribute('data-pe-tile');
      longPressTimer = setTimeout(() => {
        longPressTimer = null;
        suppressNextClick = true;
        api.openCustomizer(api.getState().activeAppId, slot, { tab: 'swap', tileId: tid });
        setTimeout(() => { suppressNextClick = false; }, 120);
      }, 450);
    });
    const clearLP = () => { if (longPressTimer) { clearTimeout(longPressTimer); longPressTimer = null; } };
    panel.addEventListener('pointerup', clearLP);
    panel.addEventListener('pointerleave', clearLP);
    panel.addEventListener('pointercancel', clearLP);

    // 5. Tier 2/3 consent checkbox
    const consentCb = panel.querySelector('[data-pe-consent]');
    if (consentCb) {
      consentCb.addEventListener('change', () => {
        forgedConsent = consentCb.checked;
        panel.querySelectorAll('[data-pe-drop-slot]').forEach((b) => { b.disabled = !forgedConsent; });
      });
    }

    // 6. <16ms Hold-to-Compare (v1 vs current)
    panel.querySelectorAll('[data-pe-hold-compare]').forEach((btn) => {
      const startCompare = (e) => {
        e.preventDefault();
        if (!forgedResult || !forgedResult.history || !forgedResult.history[0]) return;
        btn.classList.add('is-holding');
        btn.textContent = 'Viewing v1…';
        if (typeof api.beginPreviewSession === 'function') {
          api.beginPreviewSession(forgedResult.history[0].tile, api.getState().activeAppId);
        }
      };
      const endCompare = () => {
        if (!btn.classList.contains('is-holding')) return;
        btn.classList.remove('is-holding');
        btn.textContent = 'Hold: Compare v1';
        if (forgedResult && typeof api.beginPreviewSession === 'function') {
          api.beginPreviewSession(forgedResult.tile, api.getState().activeAppId);
        }
      };
      btn.addEventListener('pointerdown', startCompare);
      btn.addEventListener('pointerup', endCompare);
      btn.addEventListener('pointerleave', endCompare);
      btn.addEventListener('pointercancel', endCompare);
    });

    // 7. Live Forged Knobs (auto-lock + Live-Peek on drag!)
    panel.querySelectorAll('[data-pe-knob-slider]').forEach((range) => {
      const param = range.getAttribute('data-pe-knob-slider');
      range.addEventListener('pointerdown', () => {
        if (forgeBox) forgeBox.classList.add('sol-peek-keep');
        if (typeof api.setShadePeek === 'function') api.setShadePeek('scrub');
      });
      const release = () => {
        if (peekReleaseTimer) clearTimeout(peekReleaseTimer);
        peekReleaseTimer = setTimeout(() => {
          if (forgeBox) forgeBox.classList.remove('sol-peek-keep');
          if (typeof api.setShadePeek === 'function') api.setShadePeek(false);
        }, 220);
      };
      range.addEventListener('pointerup', release);
      range.addEventListener('pointercancel', release);
      range.addEventListener('input', () => {
        const val = Number(range.value);
        applyKnobToForged(param, val, api);
        const ctrl = forgedResult?.liveControls?.find((c) => c.paramPath === param);
        const out = panel.querySelector(`[data-pe-knob-val="${param}"]`);
        if (out && ctrl) out.textContent = formatKnobValue(ctrl, val);
        const wrap = panel.querySelector(`[data-pe-knob-wrap="${param}"]`);
        if (wrap) {
          wrap.classList.add('is-locked');
          const lockBtn = wrap.querySelector('.sol-ai-lock-btn');
          if (lockBtn) { lockBtn.classList.add('is-locked'); lockBtn.innerHTML = renderLockSvg(api, 11); }
        }
      });
    });

    // 8. Click handlers
    panel.addEventListener('click', (e) => {
      if (suppressNextClick) return;
      const state = api.getState();

      const editBtn = e.target.closest('[data-pe-edit-slot]');
      if (editBtn) {
        e.stopPropagation();
        const slot = Number(editBtn.getAttribute('data-pe-edit-slot'));
        const tid = editBtn.getAttribute('data-pe-edit-tile');
        const tab = editBtn.getAttribute('data-pe-edit-tab') || 'swap';
        api.openCustomizer(state.activeAppId, slot, { tab, tileId: tid });
        return;
      }

      const tabBtn = e.target.closest('[data-pe-tab]');
      if (tabBtn) { setPage(Number(tabBtn.getAttribute('data-pe-tab')), true); return; }

      if (e.target.closest('[data-pe-toggle-reorder]')) {
        reorderMode = !reorderMode;
        swapSourceIdx = null;
        if (reorderMode) currentPage = 1;
        render(mountEl, api);
        return;
      }

      // Page-0 External App Launcher with 2-Tap Active-Session Guard
      const pinApp = e.target.closest('[data-pe-pin-app]');
      if (pinApp) {
        const targetApp = pinApp.getAttribute('data-pe-pin-app');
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

      const tileEl = e.target.closest('[data-pe-tile]');
      if (tileEl) {
        const isCtx = tileEl.getAttribute('data-pe-ctx') === '1';
        if (isCtx && reorderMode) {
          const idx = Number(tileEl.getAttribute('data-pe-slot'));
          if (swapSourceIdx === null) { swapSourceIdx = idx; render(mountEl, api); }
          else if (swapSourceIdx === idx) { swapSourceIdx = null; render(mountEl, api); }
          else {
            const from = swapSourceIdx;
            swapSourceIdx = null;
            api.reorderSlots(state.activeAppId, from, idx);
            api.showToast(`Swapped Slot #${from + 1} ↔ Slot #${idx + 1}`);
          }
          return;
        }
        api.triggerTile(tileEl.getAttribute('data-pe-tile'), state.activeAppId);
        return;
      }

      const sysBtn = e.target.closest('[data-pe-sys]');
      if (sysBtn) { api.toggleSystemSetting(sysBtn.getAttribute('data-pe-sys')); return; }

      const chipBtn = e.target.closest('[data-pe-chip]');
      if (chipBtn) { runForgeOrRefine(chipBtn.getAttribute('data-pe-chip'), api); return; }

      if (e.target.closest('[data-pe-focus-forge]')) {
        forgeExpanded = true;
        if (forgeBox) forgeBox.classList.add('is-expanded');
        const inp = panel.querySelector('#sol-pe-forge-input');
        if (inp) inp.focus();
        return;
      }

      if (e.target.closest('[data-pe-reset-forge]')) {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        forgedResult = null;
        forgeLivePeek = false;
        forgeDraft = '';
        forgedLockedParams = new Set();
        forgedConsent = false;
        render(mountEl, api);
        return;
      }

      if (e.target.closest('[data-pe-exit-live-peek]')) {
        forgeLivePeek = false;
        render(mountEl, api);
        return;
      }

      if (e.target.closest('[data-pe-draw-glass]')) {
        if (forgedResult) {
          const tile = forgedResult.tile;
          if (typeof api.beginDrawOnGlass === 'function') {
            api.beginDrawOnGlass((res) => {
              if (!res || !res.boundsPct || !forgedResult) return;
              const appName = state.catalog?.apps?.[state.activeAppId]?.name || state.activeAppId;
              const cleanReg = cleanRegionLabel(res.regionLabel, appName) || 'Canvas';
              if (forgedResult.tile?.shim?.config) {
                forgedResult.tile.shim.config.boundsPct = res.boundsPct;
                forgedResult.tile.shim.config.spatialBounds = res.boundsPct;
                forgedResult.tile.shim.config.regionLabel = cleanReg;
              }
              forgedLockedParams.add('spatialBounds');
              forgedLockedParams.add('boundsPct');
              forgedResult.lockedParams = [...forgedLockedParams];
              forgedResult.diffSummary = `Placed over ${appName} · ${cleanReg} (${res.boundsPct.w}% × ${res.boundsPct.h}%) · Spatial Bounds Locked`;
              if (forgedResult.solshim) {
                forgedResult.solshim.spatialPlacement = toSchemaSpatialPlacement(res.boundsPct, cleanReg, true);
                if (forgedResult.solshim.metadata) {
                  forgedResult.solshim.metadata.lockedParams = [...forgedLockedParams];
                }
              }
              if (typeof api.applySpatialBounds === 'function') {
                api.applySpatialBounds(tile.id, res.boundsPct);
              }
              if (typeof api.beginPreviewSession === 'function') {
                api.beginPreviewSession(forgedResult.tile, state.activeAppId);
              }
              forgeLivePeek = true;
              if (typeof api.setShadeOpen === 'function') api.setShadeOpen(true);
              if (mountEl) render(mountEl, api);
            }, {
              mode: 'place',
              targetTileId: tile.id,
              onCancel: () => {
                if (typeof api.setShadeOpen === 'function') api.setShadeOpen(true);
                if (mountEl) render(mountEl, api);
              }
            });
          } else {
            api.openCustomizer(state.activeAppId, null, { tab: 'ai', tileId: tile.id, drawOnGlass: 'place' });
          }
        }
        return;
      }

      if (e.target.closest('[data-pe-try-live]')) {
        if (forgedResult) {
          const t = forgedResult.tile;
          if (api.isShimActive(t.id)) {
            if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
            else api.setShimActive(t.id, false, state.activeAppId);
            forgeLivePeek = false;
          } else {
            if (typeof api.beginPreviewSession === 'function') api.beginPreviewSession(t, state.activeAppId);
            else api.testShimLive(t, state.activeAppId);
            forgeLivePeek = true;
          }
          render(mountEl, api);
        }
        return;
      }

      const revBtn = e.target.closest('[data-pe-jump-rev]');
      if (revBtn && forgedResult) {
        const revNum = Number(revBtn.getAttribute('data-pe-jump-rev'));
        const snap = forgedResult.history?.find((h) => h.revision === revNum);
        if (snap) {
          forgedResult.revision = snap.revision;
          forgedResult.tile = JSON.parse(JSON.stringify(snap.tile));
          forgedResult.solshim = JSON.parse(JSON.stringify(snap.solshim));
          forgedResult.liveControls = JSON.parse(JSON.stringify(snap.liveControls || []));
          forgedResult.diffSummary = snap.diffSummary;
          if (snap.tile?.shim?.config) {
            api.updateShimConfig(snap.tile.id, JSON.parse(JSON.stringify(snap.tile.shim.config)));
          }
          if (api.isShimActive(snap.tile.id) && typeof api.beginPreviewSession === 'function') {
            api.beginPreviewSession(forgedResult.tile, state.activeAppId);
          }
          render(mountEl, api);
        }
        return;
      }

      const lockBtn = e.target.closest('[data-pe-toggle-lock]');
      if (lockBtn) {
        const param = lockBtn.getAttribute('data-pe-toggle-lock');
        if (forgedLockedParams.has(param)) forgedLockedParams.delete(param);
        else forgedLockedParams.add(param);
        if (forgedResult) forgedResult.lockedParams = [...forgedLockedParams];
        render(mountEl, api);
        return;
      }

      const segBtn = e.target.closest('[data-pe-set-knob]');
      if (segBtn) {
        const param = segBtn.getAttribute('data-pe-set-knob');
        const raw = segBtn.getAttribute('data-val');
        const val = raw === 'true' ? true : raw === 'false' ? false : raw;
        applyKnobToForged(param, val, api);
        render(mountEl, api);
        return;
      }

      const dropBtn = e.target.closest('[data-pe-drop-slot]');
      if (dropBtn && forgedResult) {
        const raw = dropBtn.getAttribute('data-pe-drop-slot');
        const bindIdx = raw === 'shelf' ? undefined : Number(raw);
        api.addCustomShim(state.activeAppId, forgedResult.tile, bindIdx);
        forgedResult = null;
        forgeLivePeek = false;
        forgeDraft = '';
        forgedLockedParams = new Set();
        forgedConsent = false;
        currentPage = raw === 'shelf' ? 2 : 1;
        render(mountEl, api);
        return;
      }

      if (e.target.closest('[data-pe-toggle-json]')) {
        showForgeJson = !showForgeJson;
        render(mountEl, api);
        return;
      }

      if (e.target.closest('[data-pe-dismiss-forge]')) {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        forgedResult = null;
        forgeLivePeek = false;
        showForgeJson = false;
        render(mountEl, api);
        return;
      }

      if (e.target.closest('[data-pe-open-modal]')) {
        api.openCustomizer(state.activeAppId, 0, { tab: 'swap' });
        return;
      }

      const cycleApp = e.target.closest('[data-pe-cycle-app]');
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

      if (e.target.closest('[data-pe-close-shade]')) {
        api.setShadeOpen(false);
      }
    });

    panel.addEventListener('keydown', (e) => {
      if ((e.key === 'Enter' || e.key === ' ') && e.target.getAttribute('role') === 'button') {
        e.preventDefault();
        e.target.click();
      }
    });

    // 9. Live-Peek Optical Sliders (brightness / warmth)
    panel.querySelectorAll('[data-pe-slider]').forEach((slider) => {
      const kind = slider.getAttribute('data-pe-slider');
      const wrap = slider.closest('[data-pe-slider-wrap]');
      slider.addEventListener('pointerdown', () => {
        if (peekReleaseTimer) clearTimeout(peekReleaseTimer);
        if (wrap) wrap.classList.add('sol-peek-keep');
        if (typeof api.setShadePeek === 'function') api.setShadePeek('scrub');
      });
      const end = () => {
        if (peekReleaseTimer) clearTimeout(peekReleaseTimer);
        peekReleaseTimer = setTimeout(() => {
          if (wrap) wrap.classList.remove('sol-peek-keep');
          if (typeof api.setShadePeek === 'function') api.setShadePeek(false);
        }, 220);
      };
      slider.addEventListener('pointerup', end);
      slider.addEventListener('pointercancel', end);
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

    const wasFocused = document.activeElement && document.activeElement.id === 'sol-pe-forge-input';
    const selStart = wasFocused ? document.activeElement.selectionStart : null;
    const selEnd = wasFocused ? document.activeElement.selectionEnd : null;

    if ((lastAppId && lastAppId !== st.activeAppId) || (!prevShadeOpen && st.shadeOpen)) {
      currentPage = 1;
      swapSourceIdx = null;
      clearConfirmLeave();
      if (lastAppId && lastAppId !== st.activeAppId && forgedResult && forgedResult.appId !== st.activeAppId) {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        forgedResult = null;
        forgeLivePeek = false;
      }
    }
    lastAppId = st.activeAppId;
    prevShadeOpen = Boolean(st.shadeOpen);

    container.innerHTML = renderHtml(api);
    wireInteractions(container, api);

    if (wasFocused) {
      const nextInp = container.querySelector('#sol-pe-forge-input');
      if (nextInp) {
        nextInp.focus();
        if (selStart !== null && selEnd !== null) {
          try { nextInp.setSelectionRange(selStart, selEnd); } catch (_) {}
        }
      }
    }
  }

  function onStateChange(state, api, changeType) {
    if (!mountEl) return;
    if (changeType === 'peek') return;

    // Avoid rebuilding DOM while scrubbing inline forge knobs or optical sliders!
    if (document.activeElement && document.activeElement.hasAttribute('data-pe-knob-slider')) return;
    const activeSlider = document.activeElement && document.activeElement.getAttribute('data-pe-slider');
    if (activeSlider) {
      const bPct = Math.round((state.brightness ?? 0.58) * 100);
      const wPct = Math.round((state.warmth ?? 0.42) * 100);
      const lz = mountEl.querySelector('[data-pe-light-zone]');
      const wz = mountEl.querySelector('[data-pe-warmth-zone]');
      const bl = mountEl.querySelector('[data-pe-light-label]');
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

    if (e.key === 'ArrowLeft') {
      e.preventDefault();
      setPage(currentPage - 1, true);
    } else if (e.key === 'ArrowRight') {
      e.preventDefault();
      setPage(currentPage + 1, true);
    }
  }

  function destroy() {
    runCleanups();
    clearConfirmLeave();
    if (longPressTimer) { clearTimeout(longPressTimer); longPressTimer = null; }
    if (peekReleaseTimer) { clearTimeout(peekReleaseTimer); peekReleaseTimer = null; }
    if (currentApi) {
      if (typeof currentApi.endPreviewSession === 'function') currentApi.endPreviewSession();
      if (typeof currentApi.setShadePeek === 'function') currentApi.setShadePeek(false);
    }
    mountEl = null;
  }

  function register() {
    if (window.SolOSProto && typeof window.SolOSProto.registerPermutation === 'function') {
      window.SolOSProto.registerPermutation('e', {
        name: 'Ambient Dock + Inline AI Forge',
        shortName: 'E · Inline Forge',
        tagline: 'Zero-modal multi-turn AI forge + live knobs + drag-to-slot',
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
