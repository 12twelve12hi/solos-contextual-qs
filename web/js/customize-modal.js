/**
 * Sol:OS Shared Slot Customizer & Ask Daylight AI Studio (Wave 2)
 * - Live-Glass Vellum Peek Mode (`api.setShadePeek('modal')` retracts shade; docked <=172px bottom bar, zero :hover snap-back)
 * - Multi-Turn AI Refinement (`api.refineShim` + `[ ⟲ v1 | v2 ]` + `<16ms` Hold-to-Compare + diff receipt)
 * - Auto-Generated Tactile Knobs (`liveControls`) with `🔒` Locked-Knob Preservation
 * - Tier 0–3 Capability Nutrition Labels & Tier 2/3 Dry-Run / Consent Gate
 * - Transactional Preview Session (`api.beginPreviewSession` / `api.endPreviewSession` — zero orphaned overlays!)
 * - Independent Top Fill & Bottom-Safe Arch Cutout tuning for Zoom Light Ring
 */
(function () {
  let activeApi = null;
  let unsubStore = null;
  let keyHandler = null;
  let openState = null;

  function esc(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function getMountRoot() {
    return (
      document.getElementById('dc1-modal-mount') ||
      document.getElementById('dc1-screen') ||
      document.body
    );
  }

  function getAppMeta(api, appId) {
    const state = api.getState();
    return (state.catalog && state.catalog.apps && state.catalog.apps[appId]) || {
      id: appId,
      name: appId,
      aiPromptChips: []
    };
  }

  function isTunableTile(tile) {
    if (!tile || !tile.shim) return false;
    return ['light_ring', 'overlay_bar', 'focus_mask', 'floating_drawer', 'automation'].includes(tile.shim.type);
  }

  function resolveTunableTile(api, appId, slotIndex, explicitTileId) {
    if (explicitTileId) {
      const found = api.getTileById(explicitTileId, appId);
      if (found) return found;
    }
    if (typeof slotIndex === 'number' && slotIndex >= 0 && slotIndex <= 5) {
      const slots = api.getContextualSlots(appId);
      if (slots[slotIndex]) return slots[slotIndex];
    }
    const active = api.getActiveShimsForApp(appId);
    if (active.length > 0) {
      return api.getTileById(active[0].tileId, appId) || active[0].tile;
    }
    const slots = api.getContextualSlots(appId);
    return slots.find(isTunableTile) || slots[0] || null;
  }

  function getInspirationChips(appMeta) {
    const universal = [
      'Thick 64dp night light ring for Rachel',
      '15m coaching timer bar',
      'Floating scratchpad for takeaways',
      'Dim screen edges 45%'
    ];
    const appSpecific = Array.isArray(appMeta.aiPromptChips) ? appMeta.aiPromptChips : [];
    const seen = new Set();
    const out = [];
    for (const c of [...appSpecific, ...universal]) {
      const key = c.toLowerCase();
      if (!seen.has(key)) {
        seen.add(key);
        out.push(c);
      }
      if (out.length >= 5) break;
    }
    return out;
  }

  function getRefinementChips(shimType) {
    if (shimType === 'light_ring') {
      return ['Thicker top', 'Softer inner edge', 'Warmer', 'Bottom control cutout', 'Pure paper-white'];
    }
    if (shimType === 'overlay_bar') {
      return ['Move to bottom', 'Move to top', '+5m longer', '-5m shorter'];
    }
    if (shimType === 'focus_mask') {
      return ['Darker veil', 'Lighter', 'Peripheral edges only', 'Bottom half'];
    }
    if (shimType === 'floating_drawer') {
      return ['Enable stylus sketch pad', 'Rename for Rachel'];
    }
    return ['Warmer', 'Move to bottom', 'Thicker top'];
  }

  function setPeekMode(active) {
    if (!openState || !activeApi) return;
    openState.peeking = Boolean(active);
    if (typeof activeApi.setShadePeek === 'function') {
      activeApi.setShadePeek(openState.peeking ? 'modal' : false);
    }
  }

  function formatKnobValue(ctrl, val) {
    if (ctrl.controlType === 'toggle') return val ? 'ON' : 'OFF';
    if (ctrl.controlType === 'segmented') return String(val).replace(/_/g, ' ');
    if (ctrl.unit === '%') return `${Math.round(Number(val) * (Number(ctrl.max) <= 1 ? 100 : 1))}%`;
    if (ctrl.unit === '×') return `${Number(val).toFixed(1)}×`;
    return `${val}${ctrl.unit || ''}`;
  }

  function applyKnobToDraft(paramPath, value) {
    if (!openState || !openState.synthesis || !activeApi) return;
    const draft = openState.synthesis;
    const tile = draft.tile;
    const cfg = tile.shim && tile.shim.config;
    if (!cfg) return;

    if (paramPath === 'topMultiplier') {
      cfg.edgeMultipliers = Object.assign({ top: 1.2, right: 1.0, bottom: 0.25, left: 1.0 }, cfg.edgeMultipliers || {});
      cfg.edgeMultipliers.top = Number(value);
      activeApi.updateShimConfig(tile.id, { topMultiplier: Number(value) });
    } else if (paramPath === 'innerFeatherDp') {
      cfg.innerFeatherDp = Number(value);
      cfg.featherDp = Number(value);
      activeApi.updateShimConfig(tile.id, { innerFeatherDp: Number(value), featherDp: Number(value) });
    } else {
      cfg[paramPath] = value;
      activeApi.updateShimConfig(tile.id, { [paramPath]: value });
    }

    // Lock human-tuned knob so subsequent AI refinements never overwrite it!
    openState.lockedParams.add(paramPath);
    draft.lockedParams = [...openState.lockedParams];

    // Keep liveControls + solshim JSON synchronized
    if (window.SolOSAiComposer) {
      draft.liveControls = window.SolOSAiComposer.buildLiveControls(tile.shim);
      const app = getAppMeta(activeApi, openState.appId);
      draft.solshim = window.SolOSAiComposer.toSolShimV1(tile, app, {
        version: `1.${(draft.revision || 1) - 1}.0`,
        originalPrompt: draft.originalPrompt,
        refinementHistory: draft.refinementHistory,
        createdAt: draft.createdAt
      });
    }
  }

  function renderLiveKnobsHtml(draft, compactOnly) {
    const controls = Array.isArray(draft.liveControls) ? draft.liveControls : [];
    const list = compactOnly ? controls.slice(0, 2) : controls.slice(0, 4);
    if (!list.length) return '';

    return `
      <div class="sol-ai-knobs">
        ${list.map((ctrl) => {
          const isLocked = openState.lockedParams.has(ctrl.paramPath);
          const disp = formatKnobValue(ctrl, ctrl.value);
          if (ctrl.controlType === 'slider') {
            return `
              <div class="sol-ai-knob ${isLocked ? 'is-locked' : ''}" data-cm-knob-wrap="${esc(ctrl.paramPath)}">
                <div class="sol-ai-knob-head">
                  <span>${esc(ctrl.label)}</span>
                  <span class="sol-ai-knob-right">
                    <span data-cm-knob-val="${esc(ctrl.paramPath)}">${esc(disp)}</span>
                    <button
                      type="button"
                      class="sol-ai-lock-btn ${isLocked ? 'is-locked' : ''}"
                      data-cm-action="toggle-lock"
                      data-param="${esc(ctrl.paramPath)}"
                      title="${isLocked ? 'Locked against AI refinements (tap to unlock)' : 'Tap to lock this knob against AI refinements'}"
                      aria-label="Lock ${esc(ctrl.label)}"
                    >${isLocked ? '🔒' : '○'}</button>
                  </span>
                </div>
                <input
                  type="range"
                  class="sol-de-range"
                  min="${ctrl.min}"
                  max="${ctrl.max}"
                  step="${ctrl.step}"
                  value="${ctrl.value}"
                  data-cm-knob-slider="${esc(ctrl.paramPath)}"
                  aria-label="${esc(ctrl.label)}"
                />
              </div>
            `;
          }
          if (ctrl.controlType === 'segmented') {
            return `
              <div class="sol-ai-knob ${isLocked ? 'is-locked' : ''}">
                <div class="sol-ai-knob-head">
                  <span>${esc(ctrl.label)}</span>
                  <button type="button" class="sol-ai-lock-btn ${isLocked ? 'is-locked' : ''}" data-cm-action="toggle-lock" data-param="${esc(ctrl.paramPath)}">${isLocked ? '🔒' : '○'}</button>
                </div>
                <div class="sol-ai-seg-group">
                  ${(ctrl.options || []).map((opt) => `
                    <button
                      type="button"
                      class="sol-ai-seg-btn ${ctrl.value === opt ? 'is-active' : ''}"
                      data-cm-action="set-knob"
                      data-param="${esc(ctrl.paramPath)}"
                      data-val="${esc(opt)}"
                    >${esc(String(opt).replace(/_/g, ' '))}</button>
                  `).join('')}
                </div>
              </div>
            `;
          }
          return `
            <div class="sol-ai-knob ${isLocked ? 'is-locked' : ''}">
              <div class="sol-ai-knob-head">
                <span>${esc(ctrl.label)}</span>
                <button
                  type="button"
                  class="sol-ai-seg-btn ${ctrl.value ? 'is-active' : ''}"
                  style="flex:0 0 auto;padding:2px 9px;"
                  data-cm-action="set-knob"
                  data-param="${esc(ctrl.paramPath)}"
                  data-val="${!ctrl.value}"
                >${ctrl.value ? 'ON' : 'OFF'}</button>
              </div>
            </div>
          `;
        }).join('')}
      </div>
    `;
  }

  function renderVellumPeekBar(api, appMeta) {
    const draft = openState.synthesis;
    const isAi = openState.tab === 'ai' && draft;
    const tuneTile = !isAi ? resolveTunableTile(api, openState.appId, openState.slotIndex, openState.tileId) : null;
    const tile = isAi ? draft.tile : tuneTile;

    if (!tile) {
      return `
        <div class="sol-cm-vellum-bar">
          <div class="sol-cm-vellum-head">
            <span class="sol-cm-vellum-title">${api.icon('eye', 14)} Live-Glass Peek · ${esc(appMeta.name)}</span>
            <button type="button" class="sol-cm-btn is-primary" data-cm-action="exit-peek">Expand Studio</button>
          </div>
        </div>
      `;
    }

    const cfg = Object.assign({}, tile.shim?.config || {}, api.getShimConfig(tile.id) || {});
    const isRing = tile.shim?.type === 'light_ring';
    const hasHistory = isAi && Array.isArray(draft.history) && draft.history.length > 1;

    return `
      <div class="sol-cm-vellum-bar">
        <div class="sol-cm-vellum-head">
          <span class="sol-cm-vellum-title">
            ${api.icon(tile.icon, 15)}
            <span>Live-Glass · ${esc(tile.label)}</span>
            ${isAi ? `<span class="sol-cm-badge">v${draft.revision || 1}</span>` : ''}
          </span>
          <div style="display:flex;align-items:center;gap:5px;">
            ${hasHistory ? `
              <button type="button" class="sol-ai-compare-btn" data-cm-hold-compare="1" title="Hold to compare v1 vs current">
                Hold: v1
              </button>
            ` : ''}
            <button type="button" class="sol-cm-btn" data-cm-action="exit-peek">Expand</button>
            <button type="button" class="sol-cm-btn is-primary" data-cm-action="close">Done</button>
          </div>
        </div>

        ${isAi ? renderLiveKnobsHtml(draft, true) : (isRing ? `
          <div class="sol-cm-vellum-sliders">
            <div class="sol-ai-knob">
              <div class="sol-ai-knob-head">
                <span>Ring Width</span>
                <span class="sol-ai-knob-right" data-cm-readout="thicknessDp">${Number(cfg.thicknessDp ?? 36)}dp</span>
              </div>
              <input type="range" class="sol-de-range" min="16" max="96" step="2" value="${Number(cfg.thicknessDp ?? 36)}" data-cm-tune="thicknessDp" data-tile-id="${esc(tile.id)}" />
            </div>
            <div class="sol-ai-knob">
              <div class="sol-ai-knob-head">
                <span>Top Fill</span>
                <span class="sol-ai-knob-right" data-cm-readout="topMultiplier">${Number(cfg.edgeMultipliers?.top ?? 1.2).toFixed(1)}×</span>
              </div>
              <input type="range" class="sol-de-range" min="0.5" max="2.0" step="0.1" value="${Number(cfg.edgeMultipliers?.top ?? 1.2)}" data-cm-tune="topMultiplier" data-tile-id="${esc(tile.id)}" />
            </div>
          </div>
        ` : `
          <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;font-size:11px;color:var(--cm-sub);">
            <span>Inspecting ${esc(tile.label)} over live ${esc(appMeta.name)} canvas</span>
            <button type="button" class="sol-cm-btn" data-cm-action="toggle-tune-live" data-tile-id="${esc(tile.id)}">
              ${api.isShimActive(tile.id) ? 'Turn Off' : 'Turn On'}
            </button>
          </div>
        `)}
      </div>
    `;
  }

  function renderSwapTab(api, appMeta) {
    const { appId, slotIndex } = openState;
    const slots = api.getContextualSlots(appId);
    const currentTile = typeof slotIndex === 'number' && slots[slotIndex] ? slots[slotIndex] : null;
    const alternates = api.getAlternateTiles(appId);
    const crossApp = api.getCrossAppAlternates(appId);
    const slotLabel = typeof slotIndex === 'number' ? `Slot #${slotIndex + 1}` : 'Slot #1';
    const effectiveSlot = typeof slotIndex === 'number' && slotIndex >= 0 && slotIndex <= 5 ? slotIndex : 0;

    const renderCard = (tile, extraBadge) => {
      const shimType = tile.shim && tile.shim.type ? tile.shim.type.replace(/_/g, ' ') : 'action';
      return `
        <div class="sol-cm-item">
          <div class="sol-cm-item-left">
            <span class="sol-cm-item-icon">${api.icon(tile.icon, 18)}</span>
            <div style="min-width:0;flex:1;">
              <div class="sol-cm-item-name">
                <span>${esc(tile.label)}</span>
                <span class="sol-cm-badge">${esc(shimType)}</span>
                ${extraBadge ? `<span class="sol-cm-badge">${esc(extraBadge)}</span>` : ''}
                ${tile.source === 'ai' ? '<span class="sol-cm-badge">AI</span>' : ''}
              </div>
              <div class="sol-cm-item-desc">${esc(tile.description || tile.subtitle || '')}</div>
            </div>
          </div>
          <div class="sol-cm-item-actions">
            <button type="button" class="sol-cm-btn is-ghost" data-cm-action="test-tile" data-tile-id="${esc(tile.id)}">Test</button>
            <button type="button" class="sol-cm-btn is-primary" data-cm-action="swap-in" data-tile-id="${esc(tile.id)}" data-slot="${effectiveSlot}">Swap In</button>
          </div>
        </div>
      `;
    };

    return `
      ${currentTile ? `
        <div class="sol-cm-item" style="background:var(--cm-bg);border-color:var(--cm-ink);">
          <div class="sol-cm-item-left">
            <span class="sol-cm-item-icon" style="background:var(--cm-ink);color:var(--cm-bg);">${api.icon(currentTile.icon, 18)}</span>
            <div style="min-width:0;flex:1;">
              <div class="sol-cm-item-name">
                <span>Current ${esc(slotLabel)}: ${esc(currentTile.label)}</span>
                ${currentTile.isActive ? '<span class="sol-cm-badge">ACTIVE</span>' : ''}
              </div>
              <div class="sol-cm-item-desc">${esc(currentTile.liveSubtitle || currentTile.subtitle || '')}</div>
            </div>
          </div>
          ${isTunableTile(currentTile) ? `
            <button type="button" class="sol-cm-btn" data-cm-action="goto-tune" data-tile-id="${esc(currentTile.id)}">
              ${api.icon('sliders', 13)} Tune
            </button>
          ` : ''}
        </div>
      ` : ''}

      <div>
        <div class="sol-cm-section-head">
          <span class="sol-cm-section-title">${esc(appMeta.name)} Alternate Shims (${alternates.length})</span>
          <button type="button" class="sol-cm-btn is-ghost" data-cm-action="reset-app">Reset Defaults</button>
        </div>
        <div class="sol-cm-list">
          ${alternates.length
            ? alternates.map((t) => renderCard(t, null)).join('')
            : '<div class="sol-cm-item-desc">All alternate shims are already placed. Try Ask Daylight AI to forge a custom shim!</div>'}
        </div>
      </div>

      <div>
        <div class="sol-cm-section-head">
          <span class="sol-cm-section-title">Cross-App Utility Shims</span>
        </div>
        <div class="sol-cm-list">
          ${crossApp.map((t) => renderCard(t, t.fromAppName ? `from ${t.fromAppName}` : null)).join('')}
        </div>
      </div>
    `;
  }

  function renderAiTab(api, appMeta) {
    const { prompt, synthesis, showJson, targetSlot, consentChecked } = openState;
    const isRefining = Boolean(synthesis);
    const chips = isRefining
      ? getRefinementChips(synthesis.tile?.shim?.type)
      : getInspirationChips(appMeta);
    const pinLabel = targetSlot === 'shelf' ? 'Save to AI Shelf' : `Pin to Slot #${Number(targetSlot) + 1}`;

    const capSum = synthesis && synthesis.capabilitySummary ? synthesis.capabilitySummary : null;
    const requiresConsent = Boolean(capSum && capSum.requiresConsent);
    const canPin = !requiresConsent || consentChecked;
    const history = (synthesis && Array.isArray(synthesis.history)) ? synthesis.history : [];

    return `
      <div class="sol-cm-prompt-box">
        <div class="sol-cm-section-head" style="margin-bottom:0;">
          <span class="sol-cm-section-title">
            ${isRefining ? `Refine v${synthesis.revision || 1} for ${esc(appMeta.name)}` : `Describe a custom shim for ${esc(appMeta.name)}`}
          </span>
          <div style="display:flex;align-items:center;gap:5px;">
            <span class="sol-cm-badge">solshim/1.0</span>
            ${isRefining ? `<button type="button" class="sol-cm-btn is-ghost" style="min-height:26px;padding:2px 8px;" data-cm-action="reset-ai-draft">+ New</button>` : ''}
          </div>
        </div>
        <textarea
          class="sol-cm-textarea"
          id="sol-cm-ai-input"
          placeholder="${isRefining
            ? 'Tell AI what to adjust: e.g. "Make the top border thicker and softer", "Warmer", "Move to bottom"...'
            : 'e.g. Thick 64dp pure-white night light ring for Rachel, or 15m coaching timer bar...'}"
        >${esc(prompt)}</textarea>
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;">
          <span style="font-size:10.5px;color:var(--cm-sub);">
            ${isRefining ? 'Locked knobs (🔒) stay fixed across refinements' : 'Offline deterministic composer · SolShimVerifier active'}
          </span>
          <button type="button" class="sol-cm-btn is-primary" data-cm-action="${isRefining ? 'refine' : 'synthesize'}">
            ${api.icon('sparkles', 14)} ${isRefining ? `Refine → v${(synthesis.revision || 1) + 1}` : 'Synthesize .solshim'}
          </button>
        </div>
      </div>

      <div>
        <div class="sol-cm-section-head">
          <span class="sol-cm-section-title">${isRefining ? '1-Tap Refinement Deltas' : 'Tappable Inspiration'}</span>
        </div>
        <div class="sol-cm-chips">
          ${chips.map((chip) => `
            <button type="button" class="sol-cm-chip" data-cm-action="${isRefining ? 'pick-refine-chip' : 'pick-chip'}" data-prompt="${esc(chip)}">
              ${esc(chip)}
            </button>
          `).join('')}
        </div>
      </div>

      ${synthesis ? `
        <div class="sol-cm-spec">
          <div class="sol-cm-spec-head">
            <div class="sol-cm-spec-meta">
              <span class="sol-cm-item-icon" style="background:var(--cm-ink);color:var(--cm-bg);">
                ${api.icon(synthesis.tile.icon, 18)}
              </span>
              <div style="min-width:0;">
                <div class="sol-cm-item-name">
                  <span>${esc(synthesis.tile.label)}</span>
                  <span class="sol-cm-badge">${esc((synthesis.tile.shim?.type || 'shim').replace(/_/g, ' '))}</span>
                </div>
                <div class="sol-cm-item-desc">${esc(synthesis.summary)}</div>
              </div>
            </div>
            <button type="button" class="sol-cm-btn is-ghost" data-cm-action="toggle-json">
              ${showJson ? 'Hide JSON' : 'Inspect JSON'}
            </button>
          </div>

          ${history.length > 0 ? `
            <div class="sol-ai-rev-bar">
              <div class="sol-ai-rev-group" role="group" aria-label="Revision History">
                ${history.map((rev) => `
                  <button
                    type="button"
                    class="sol-ai-rev-btn ${rev.revision === synthesis.revision ? 'is-active' : ''}"
                    data-cm-action="jump-rev"
                    data-rev="${rev.revision}"
                  >${rev.revision === 1 ? '⟲ v1' : `v${rev.revision}`}</button>
                `).join('')}
              </div>
              ${history.length > 1 ? `
                <button type="button" class="sol-ai-compare-btn" data-cm-hold-compare="1" title="Press & hold to compare v1 live (<16ms)">
                  Hold: Compare v1
                </button>
              ` : ''}
            </div>
          ` : ''}

          ${synthesis.diffSummary ? `<div class="sol-ai-diff-chip">${esc(synthesis.diffSummary)}</div>` : ''}

          <!-- Auto-Generated Tactile Knobs (liveControls) -->
          ${renderLiveKnobsHtml(synthesis, false)}

          <!-- Tier 0–3 Capability Nutrition Label -->
          ${capSum ? `
            <div class="sol-ai-nutrition">
              <div class="sol-ai-tier-head">
                <span class="sol-ai-tier-pill ${capSum.maxTier >= 2 ? 'is-high-tier' : ''}">
                  ${esc(capSum.maxTierMeta.label)}
                </span>
                <span class="sol-ai-tier-desc">${esc(capSum.maxTierMeta.badge)}</span>
              </div>
              <div class="sol-ai-cap-list">
                ${(synthesis.capabilities || []).map((c) => `
                  <span class="sol-ai-cap-chip" title="${esc(c.rationale || '')}">T${c.tier} · ${esc(c.capability)}</span>
                `).join('')}
              </div>
              ${requiresConsent ? `
                <label class="sol-ai-consent-row">
                  <input type="checkbox" data-cm-consent="1" ${consentChecked ? 'checked' : ''} />
                  <span>Approve Tier ${capSum.maxTier} capability for ${esc(appMeta.name)} (Dry-Run preview verified)</span>
                </label>
              ` : ''}
            </div>
          ` : ''}

          ${showJson ? `
            <pre class="sol-cm-json-pre">${esc(JSON.stringify(synthesis.solshim, null, 2))}</pre>
          ` : ''}

          <div>
            <div class="sol-cm-section-title" style="margin-bottom:5px;">Target Slot</div>
            <div class="sol-cm-slot-picker">
              ${[0, 1, 2, 3, 4, 5].map((idx) => `
                <button
                  type="button"
                  class="sol-cm-slot-pill ${targetSlot === idx ? 'is-selected' : ''}"
                  data-cm-action="select-target-slot"
                  data-slot="${idx}"
                >Slot ${idx + 1}</button>
              `).join('')}
              <button
                type="button"
                class="sol-cm-slot-pill ${targetSlot === 'shelf' ? 'is-selected' : ''}"
                data-cm-action="select-target-slot"
                data-slot="shelf"
              >AI Shelf</button>
            </div>
          </div>

          <div class="sol-cm-spec-actions">
            <button type="button" class="sol-cm-btn" data-cm-action="test-synthesized">
              ${api.icon('play', 13)} Test Live
            </button>
            <button type="button" class="sol-cm-btn is-ghost" data-cm-action="use-tonight" title="Run for this session only without filling a permanent slot">
              Use Tonight
            </button>
            <button type="button" class="sol-cm-btn is-primary" data-cm-action="pin-synthesized" ${canPin ? '' : 'disabled'}>
              ${api.icon('plus', 13)} ${esc(pinLabel)}
            </button>
          </div>
        </div>
      ` : ''}
    `;
  }

  function renderTuneTab(api, appMeta) {
    const { appId, slotIndex, tileId } = openState;
    const state = api.getState();
    const slots = api.getContextualSlots(appId);
    const activeForApp = api.getActiveShimsForApp(appId);
    const tile = resolveTunableTile(api, appId, slotIndex, tileId);

    const tunableCandidates = [];
    const seen = new Set();
    for (const entry of activeForApp) {
      const t = api.getTileById(entry.tileId, appId) || entry.tile;
      if (t && !seen.has(t.id)) { seen.add(t.id); tunableCandidates.push(t); }
    }
    for (const t of slots) {
      if (t && isTunableTile(t) && !seen.has(t.id)) { seen.add(t.id); tunableCandidates.push(t); }
    }

    if (!tile) {
      return '<div class="sol-cm-item-desc">No configurable shim selected.</div>';
    }

    const cfg = Object.assign({}, tile.shim?.config || {}, api.getShimConfig(tile.id) || {});
    const isActive = api.isShimActive(tile.id);
    const shimType = tile.shim?.type || 'quick_action';
    const autoOff = state.prefs?.autoOffOnAppExit !== false;
    const keepAcross = Boolean(cfg.keepAcrossApps);

    let controlsHtml = '';

    if (shimType === 'light_ring') {
      const thickness = Number(cfg.thicknessDp ?? 36);
      const topMult = Number(cfg.edgeMultipliers?.top ?? 1.2);
      const archOn = Number(cfg.archCutoutDp ?? 68) > 0;
      const brightnessPct = Math.round(Number(cfg.targetBrightness ?? 1.0) * 100);
      const featherDp = Number(cfg.innerFeatherDp ?? cfg.featherDp ?? 8);
      const amberRate = Number(cfg.amberRateTarget ?? 256);
      const warmthPct = Math.round(Math.max(0, Math.min(1, (amberRate - 256) / 255)) * 100);
      const boostOn = cfg.boostBrightness !== false;
      const thicknessPresets = [20, 36, 48, 64, 84];

      controlsHtml = `
        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Border Thickness (4-Edge Frame)</span>
            <span class="sol-cm-tune-val" data-cm-readout="thicknessDp">${thickness}dp</span>
          </div>
          <input type="range" class="sol-de-range" min="16" max="96" step="2" value="${thickness}" data-cm-tune="thicknessDp" data-tile-id="${esc(tile.id)}" aria-label="Border Thickness in dp" />
          <div class="sol-cm-presets">
            ${thicknessPresets.map((p) => `
              <button type="button" class="sol-cm-preset-chip ${thickness === p ? 'is-active' : ''}" data-cm-action="set-thickness" data-tile-id="${esc(tile.id)}" data-val="${p}">${p}dp</button>
            `).join('')}
          </div>
        </div>

        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Top Camera Edge Fill Bias</span>
            <span class="sol-cm-tune-val" data-cm-readout="topMultiplier">${topMult.toFixed(1)}×</span>
          </div>
          <input type="range" class="sol-de-range" min="0.5" max="2.0" step="0.1" value="${topMult}" data-cm-tune="topMultiplier" data-tile-id="${esc(tile.id)}" aria-label="Top Edge Multiplier" />
        </div>

        <div class="sol-cm-toggle-row">
          <div class="sol-cm-toggle-text">
            <span class="sol-cm-toggle-title">Bottom-Safe Arch Mode</span>
            <span class="sol-cm-toggle-sub">Carves a clean cutout over Zoom's Mute/Video/Leave bar while maximizing top &amp; side key light</span>
          </div>
          <button
            type="button"
            class="sol-cm-switch ${archOn ? 'is-on' : ''}"
            role="switch"
            aria-checked="${archOn}"
            data-cm-action="toggle-arch"
            data-tile-id="${esc(tile.id)}"
            data-next="${!archOn}"
          ></button>
        </div>

        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Brightness Boost</span>
            <span class="sol-cm-tune-val" data-cm-readout="targetBrightness">${brightnessPct}%</span>
          </div>
          <input type="range" class="sol-de-range" min="40" max="100" step="2" value="${brightnessPct}" data-cm-tune="targetBrightness" data-tile-id="${esc(tile.id)}" aria-label="Brightness Boost percentage" />
        </div>

        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Inner Feather Softness</span>
            <span class="sol-cm-tune-val" data-cm-readout="innerFeatherDp">${featherDp}dp</span>
          </div>
          <input type="range" class="sol-de-range" min="0" max="32" step="2" value="${featherDp}" data-cm-tune="innerFeatherDp" data-tile-id="${esc(tile.id)}" aria-label="Inner Feather Softness in dp" />
        </div>

        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Frontlight Warmth (Paper White ↔ Amber)</span>
            <span class="sol-cm-tune-val" data-cm-readout="amberRateTarget">${warmthPct === 0 ? 'Paper White' : `${warmthPct}% Amber`}</span>
          </div>
          <input type="range" class="sol-de-range" min="256" max="511" step="5" value="${amberRate}" data-cm-tune="amberRateTarget" data-tile-id="${esc(tile.id)}" aria-label="Frontlight Warmth" />
        </div>

        <div class="sol-cm-toggle-row">
          <div class="sol-cm-toggle-text">
            <span class="sol-cm-toggle-title">Frontlight Luminance Boost</span>
            <span class="sol-cm-toggle-sub">Smoothly ramps DC1 backlight while Light Ring is active</span>
          </div>
          <button type="button" class="sol-cm-switch ${boostOn ? 'is-on' : ''}" role="switch" aria-checked="${boostOn}" data-cm-action="toggle-cfg" data-tile-id="${esc(tile.id)}" data-key="boostBrightness" data-val="${!boostOn}"></button>
        </div>
      `;
    } else if (shimType === 'overlay_bar') {
      const mins = Number(cfg.durationMinutes ?? 25);
      const isBottom = cfg.position === 'bottom_pill' || cfg.position === 'bottom_bar';
      controlsHtml = `
        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Timer / Bar Duration</span>
            <span class="sol-cm-tune-val" data-cm-readout="durationMinutes">${mins} min</span>
          </div>
          <input type="range" class="sol-de-range" min="1" max="120" step="1" value="${mins}" data-cm-tune="durationMinutes" data-tile-id="${esc(tile.id)}" />
        </div>
        <div class="sol-cm-toggle-row">
          <div class="sol-cm-toggle-text">
            <span class="sol-cm-toggle-title">Dock Position</span>
            <span class="sol-cm-toggle-sub">Switch between Top Pill and Bottom Pill</span>
          </div>
          <button type="button" class="sol-cm-btn" data-cm-action="toggle-cfg" data-tile-id="${esc(tile.id)}" data-key="position" data-val="${isBottom ? 'top_pill' : 'bottom_pill'}">${isBottom ? 'Bottom Pill' : 'Top Pill'}</button>
        </div>
      `;
    } else if (shimType === 'focus_mask') {
      const opacityPct = Math.round(Number(cfg.opacity ?? 0.55) * 100);
      const rulerH = Number(cfg.windowHeightDp ?? 96);
      controlsHtml = `
        <div class="sol-cm-tune-row">
          <div class="sol-cm-tune-row-head">
            <span>Mask Opacity</span>
            <span class="sol-cm-tune-val" data-cm-readout="opacity">${opacityPct}%</span>
          </div>
          <input type="range" class="sol-de-range" min="15" max="98" step="1" value="${opacityPct}" data-cm-tune="opacity" data-tile-id="${esc(tile.id)}" />
        </div>
        ${cfg.maskKind === 'reading_ruler' ? `
          <div class="sol-cm-tune-row">
            <div class="sol-cm-tune-row-head">
              <span>Ruler Band Height</span>
              <span class="sol-cm-tune-val" data-cm-readout="windowHeightDp">${rulerH}dp</span>
            </div>
            <input type="range" class="sol-de-range" min="48" max="240" step="4" value="${rulerH}" data-cm-tune="windowHeightDp" data-tile-id="${esc(tile.id)}" />
          </div>
        ` : ''}
      `;
    } else {
      controlsHtml = `
        <div class="sol-cm-item-desc">
          Preset execution shim (${esc(shimType.replace(/_/g, ' '))}). Toggle it live below or adjust app-exit restoration.
        </div>
      `;
    }

    return `
      ${tunableCandidates.length > 1 ? `
        <div>
          <div class="sol-cm-section-title" style="margin-bottom:5px;">Select ${esc(appMeta.name)} Shim to Tune</div>
          <div class="sol-cm-slot-picker">
            ${tunableCandidates.map((t) => `
              <button type="button" class="sol-cm-slot-pill ${t.id === tile.id ? 'is-selected' : ''}" data-cm-action="select-tune-tile" data-tile-id="${esc(t.id)}">${esc(t.label)}${api.isShimActive(t.id) ? ' ●' : ''}</button>
            `).join('')}
          </div>
        </div>
      ` : ''}

      <div class="sol-cm-tune-card">
        <div class="sol-cm-spec-head">
          <div class="sol-cm-spec-meta">
            <span class="sol-cm-item-icon" style="${isActive ? 'background:var(--cm-ink);color:var(--cm-bg);' : ''}">
              ${api.icon(tile.icon, 18)}
            </span>
            <div style="min-width:0;">
              <div class="sol-cm-item-name">
                <span>${esc(tile.label)}</span>
                <span class="sol-cm-badge">${isActive ? 'LIVE ON' : 'STANDBY'}</span>
              </div>
              <div class="sol-cm-item-desc">${esc(tile.liveSubtitle || tile.subtitle || '')}</div>
            </div>
          </div>
          <button type="button" class="sol-cm-btn ${isActive ? '' : 'is-primary'}" data-cm-action="toggle-tune-live" data-tile-id="${esc(tile.id)}">${isActive ? 'Turn Off' : 'Turn On Live'}</button>
        </div>

        ${controlsHtml}

        <div class="sol-cm-toggle-row">
          <div class="sol-cm-toggle-text">
            <span class="sol-cm-toggle-title">Auto-Off on App Exit</span>
            <span class="sol-cm-toggle-sub">Cleanly restore display &amp; tear down overlays when leaving ${esc(appMeta.name)}</span>
          </div>
          <button type="button" class="sol-cm-switch ${autoOff && !keepAcross ? 'is-on' : ''}" role="switch" aria-checked="${autoOff && !keepAcross}" data-cm-action="toggle-auto-off" data-tile-id="${esc(tile.id)}"></button>
        </div>
      </div>
    `;
  }

  function render() {
    if (!openState || !activeApi) return;
    const mount = getMountRoot();
    if (!mount) return;

    const api = activeApi;
    const appMeta = getAppMeta(api, openState.appId);
    const slotText = typeof openState.slotIndex === 'number'
      ? `Slot #${openState.slotIndex + 1}`
      : 'Contextual Studio';

    const isFixed = mount === document.body;

    let host = mount.querySelector('[data-cm-host]');
    if (!host) {
      host = document.createElement('div');
      host.setAttribute('data-cm-host', '1');
      host.style.cssText = 'position:absolute;inset:0;pointer-events:none;';
      mount.appendChild(host);
    }

    if (openState.peeking) {
      host.innerHTML = `
        <div class="sol-cm-backdrop ${isFixed ? 'is-fixed' : ''} is-peeking" data-cm-backdrop="1" role="dialog" aria-label="Live-Glass Vellum Peek Bar">
          <div class="sol-cm-sheet">
            ${renderVellumPeekBar(api, appMeta)}
          </div>
        </div>
      `;
      bindEvents(host);
      return;
    }

    const tabContent =
      openState.tab === 'ai'
        ? renderAiTab(api, appMeta)
        : openState.tab === 'tune'
          ? renderTuneTab(api, appMeta)
          : renderSwapTab(api, appMeta);

    host.innerHTML = `
      <div class="sol-cm-backdrop ${isFixed ? 'is-fixed' : ''}" data-cm-backdrop="1" role="dialog" aria-modal="true" aria-label="Sol:OS Slot Customizer">
        <div class="sol-cm-sheet">
          <div class="sol-cm-head">
            <div class="sol-cm-title-wrap">
              <div class="sol-cm-eyebrow">Sol:OS Shim Studio · ${esc(appMeta.name)} · ${esc(slotText)}</div>
              <h3 class="sol-cm-title">Customize &amp; Ask Daylight AI</h3>
            </div>
            <div class="sol-cm-head-actions">
              <button type="button" class="sol-cm-peek-btn" data-cm-action="enter-peek" title="Retract shade &amp; dock as Live-Glass Vellum Bar">
                ${api.icon('eye', 13)} Live Peek
              </button>
              <button type="button" class="sol-cm-close" data-cm-action="close" aria-label="Close Customizer">
                ${api.icon('x', 16)}
              </button>
            </div>
          </div>

          <div class="sol-cm-tabs" role="tablist">
            <button type="button" role="tab" aria-selected="${openState.tab === 'swap'}" class="sol-cm-tab ${openState.tab === 'swap' ? 'is-active' : ''}" data-cm-tab="swap">
              ${api.icon('swap', 13)} Swap Shortcut
            </button>
            <button type="button" role="tab" aria-selected="${openState.tab === 'ai'}" class="sol-cm-tab ${openState.tab === 'ai' ? 'is-active' : ''}" data-cm-tab="ai">
              ${api.icon('sparkles', 13)} Ask AI
            </button>
            <button type="button" role="tab" aria-selected="${openState.tab === 'tune'}" class="sol-cm-tab ${openState.tab === 'tune' ? 'is-active' : ''}" data-cm-tab="tune">
              ${api.icon('sliders', 13)} Tune Params
            </button>
          </div>

          <div class="sol-cm-body">
            ${tabContent}
          </div>

          <div class="sol-cm-footer">
            <span style="font-size:10.5px;color:var(--cm-sub);font-family:var(--font-mono,monospace);">
              LivePaper 120Hz · Scrub sliders for Live-Glass Peek
            </span>
            <button type="button" class="sol-cm-btn" data-cm-action="close">Done</button>
          </div>
        </div>
      </div>
    `;

    bindEvents(host);
  }

  function runPreviewAndPeek(tile) {
    if (!activeApi || !tile) return;
    if (typeof activeApi.beginPreviewSession === 'function') {
      activeApi.beginPreviewSession(tile, openState.appId);
    } else {
      activeApi.testShimLive(tile, openState.appId);
    }
    setPeekMode(true);
    render();
  }

  function bindEvents(host) {
    const backdrop = host.querySelector('[data-cm-backdrop]');
    if (!backdrop) return;

    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop && !openState.peeking) {
        close();
        return;
      }

      const tabBtn = e.target.closest('[data-cm-tab]');
      if (tabBtn) {
        openState.tab = tabBtn.getAttribute('data-cm-tab');
        setPeekMode(false);
        render();
        return;
      }

      const actEl = e.target.closest('[data-cm-action]');
      if (!actEl) return;
      const action = actEl.getAttribute('data-cm-action');
      const api = activeApi;

      if (action === 'close') {
        close();
      } else if (action === 'enter-peek') {
        setPeekMode(true);
        render();
      } else if (action === 'exit-peek') {
        setPeekMode(false);
        render();
      } else if (action === 'swap-in') {
        const tid = actEl.getAttribute('data-tile-id');
        const slot = Number(actEl.getAttribute('data-slot') || 0);
        api.swapSlot(openState.appId, slot, tid);
        close();
      } else if (action === 'test-tile') {
        const tid = actEl.getAttribute('data-tile-id');
        const tile = api.getTileById(tid, openState.appId);
        if (tile) {
          openState.tileId = tile.id;
          runPreviewAndPeek(tile);
        }
      } else if (action === 'reset-app') {
        api.resetAppSlots(openState.appId);
        render();
      } else if (action === 'goto-tune') {
        openState.tileId = actEl.getAttribute('data-tile-id');
        openState.tab = 'tune';
        render();
      } else if (action === 'reset-ai-draft') {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        openState.synthesis = null;
        openState.prompt = '';
        openState.lockedParams = new Set();
        openState.consentChecked = false;
        render();
      } else if (action === 'pick-chip') {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        const p = actEl.getAttribute('data-prompt') || '';
        openState.prompt = '';
        openState.lockedParams = new Set();
        openState.consentChecked = false;
        openState.synthesis = api.synthesizeShim(p, openState.appId);
        render();
      } else if (action === 'synthesize') {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        const input = host.querySelector('#sol-cm-ai-input');
        const p = (input ? input.value : openState.prompt).trim() || 'Thick 64dp night light ring for Rachel';
        openState.prompt = '';
        openState.lockedParams = new Set();
        openState.consentChecked = false;
        openState.synthesis = api.synthesizeShim(p, openState.appId);
        render();
      } else if (action === 'pick-refine-chip' || action === 'refine') {
        const input = host.querySelector('#sol-cm-ai-input');
        const delta = action === 'pick-refine-chip'
          ? (actEl.getAttribute('data-prompt') || '')
          : (input ? input.value : openState.prompt).trim();
        if (!delta || !openState.synthesis) return;
        const wasLive = api.isShimActive(openState.synthesis.tile.id);
        openState.synthesis = api.refineShim(openState.synthesis, delta, openState.lockedParams);
        openState.prompt = '';
        if (wasLive && typeof api.beginPreviewSession === 'function') {
          api.beginPreviewSession(openState.synthesis.tile, openState.appId);
        }
        render();
      } else if (action === 'jump-rev') {
        const revNum = Number(actEl.getAttribute('data-rev'));
        const snap = openState.synthesis?.history?.find((h) => h.revision === revNum);
        if (snap) {
          openState.synthesis.revision = snap.revision;
          openState.synthesis.tile = JSON.parse(JSON.stringify(snap.tile));
          openState.synthesis.solshim = JSON.parse(JSON.stringify(snap.solshim));
          openState.synthesis.liveControls = JSON.parse(JSON.stringify(snap.liveControls || []));
          openState.synthesis.diffSummary = snap.diffSummary;
          if (snap.tile?.shim?.config) {
            api.updateShimConfig(snap.tile.id, JSON.parse(JSON.stringify(snap.tile.shim.config)));
          }
          if (api.isShimActive(snap.tile.id) && typeof api.beginPreviewSession === 'function') {
            api.beginPreviewSession(openState.synthesis.tile, openState.appId);
          }
          render();
        }
      } else if (action === 'toggle-lock') {
        const param = actEl.getAttribute('data-param');
        if (openState.lockedParams.has(param)) openState.lockedParams.delete(param);
        else openState.lockedParams.add(param);
        if (openState.synthesis) openState.synthesis.lockedParams = [...openState.lockedParams];
        render();
      } else if (action === 'set-knob') {
        const param = actEl.getAttribute('data-param');
        const raw = actEl.getAttribute('data-val');
        const val = raw === 'true' ? true : raw === 'false' ? false : raw;
        applyKnobToDraft(param, val);
        render();
      } else if (action === 'toggle-json') {
        openState.showJson = !openState.showJson;
        render();
      } else if (action === 'select-target-slot') {
        const raw = actEl.getAttribute('data-slot');
        openState.targetSlot = raw === 'shelf' ? 'shelf' : Number(raw);
        render();
      } else if (action === 'test-synthesized') {
        if (openState.synthesis) {
          runPreviewAndPeek(openState.synthesis.tile);
        }
      } else if (action === 'use-tonight') {
        if (openState.synthesis) {
          if (typeof api.beginPreviewSession === 'function') {
            api.beginPreviewSession(openState.synthesis.tile, openState.appId);
          }
          api.showToast(`"${openState.synthesis.tile.label}" active for this session (auto-restores on exit)`);
          close({ keepPreview: true });
        }
      } else if (action === 'pin-synthesized') {
        if (openState.synthesis) {
          const bindIdx = openState.targetSlot === 'shelf' ? undefined : Number(openState.targetSlot);
          api.addCustomShim(openState.appId, openState.synthesis.tile, bindIdx);
          close({ keepPreview: true });
        }
      } else if (action === 'select-tune-tile') {
        openState.tileId = actEl.getAttribute('data-tile-id');
        render();
      } else if (action === 'toggle-tune-live') {
        const tid = actEl.getAttribute('data-tile-id');
        const isOn = api.isShimActive(tid);
        api.setShimActive(tid, !isOn, openState.appId);
        render();
      } else if (action === 'set-thickness') {
        const tid = actEl.getAttribute('data-tile-id');
        const val = Number(actEl.getAttribute('data-val'));
        api.updateShimConfig(tid, { thicknessDp: val });
        render();
      } else if (action === 'toggle-arch') {
        const tid = actEl.getAttribute('data-tile-id');
        const nextOn = actEl.getAttribute('data-next') === 'true';
        api.updateShimConfig(tid, {
          archCutoutDp: nextOn ? 68 : 0,
          edgeMultipliers: nextOn
            ? { top: 1.25, right: 1.0, bottom: 0.22, left: 1.0 }
            : { top: 1.0, right: 1.0, bottom: 1.0, left: 1.0 }
        });
        render();
      } else if (action === 'toggle-cfg') {
        const tid = actEl.getAttribute('data-tile-id');
        const key = actEl.getAttribute('data-key');
        const rawVal = actEl.getAttribute('data-val');
        const val = rawVal === 'true' ? true : rawVal === 'false' ? false : rawVal;
        api.updateShimConfig(tid, { [key]: val });
        render();
      } else if (action === 'toggle-auto-off') {
        const tid = actEl.getAttribute('data-tile-id');
        const st = api.getState();
        const cfg = api.getShimConfig(tid) || {};
        const currentlyAutoOff = st.prefs?.autoOffOnAppExit !== false && !cfg.keepAcrossApps;
        api.setPref('autoOffOnAppExit', !currentlyAutoOff);
        api.updateShimConfig(tid, { keepAcrossApps: currentlyAutoOff });
        api.showToast(!currentlyAutoOff ? 'Auto-Off on app exit enabled' : 'Shim will stay active across apps');
        render();
      }
    });

    // Tier 2/3 Consent checkbox
    const consentCb = host.querySelector('[data-cm-consent]');
    if (consentCb) {
      consentCb.addEventListener('change', () => {
        openState.consentChecked = consentCb.checked;
        const pinBtn = host.querySelector('[data-cm-action="pin-synthesized"]');
        if (pinBtn) pinBtn.disabled = !openState.consentChecked;
      });
    }

    // <16ms Hold-to-Compare (press & hold swaps live preview to v1, release restores current!)
    host.querySelectorAll('[data-cm-hold-compare]').forEach((btn) => {
      const startCompare = (e) => {
        e.preventDefault();
        if (!openState.synthesis || !openState.synthesis.history || !openState.synthesis.history[0]) return;
        btn.classList.add('is-holding');
        btn.textContent = 'Viewing v1…';
        if (typeof activeApi.beginPreviewSession === 'function') {
          activeApi.beginPreviewSession(openState.synthesis.history[0].tile, openState.appId);
        }
      };
      const endCompare = () => {
        if (!btn.classList.contains('is-holding')) return;
        btn.classList.remove('is-holding');
        btn.textContent = 'Hold: Compare v1';
        if (openState.synthesis && typeof activeApi.beginPreviewSession === 'function') {
          activeApi.beginPreviewSession(openState.synthesis.tile, openState.appId);
        }
      };
      btn.addEventListener('pointerdown', startCompare);
      btn.addEventListener('pointerup', endCompare);
      btn.addEventListener('pointerleave', endCompare);
      btn.addEventListener('pointercancel', endCompare);
    });

    // AI prompt input
    const aiInput = host.querySelector('#sol-cm-ai-input');
    if (aiInput) {
      aiInput.addEventListener('input', () => { openState.prompt = aiInput.value; });
      aiInput.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && !e.shiftKey) {
          e.preventDefault();
          const btn = host.querySelector('[data-cm-action="refine"], [data-cm-action="synthesize"]');
          if (btn) btn.click();
        }
      });
    }

    // Auto-generated AI liveControls sliders (with Live-Glass Peek on drag + auto-lock!)
    host.querySelectorAll('[data-cm-knob-slider]').forEach((range) => {
      const param = range.getAttribute('data-cm-knob-slider');
      range.addEventListener('pointerdown', () => {
        if (typeof activeApi.setShadePeek === 'function') activeApi.setShadePeek('modal');
      });
      range.addEventListener('input', () => {
        const val = Number(range.value);
        applyKnobToDraft(param, val);
        const ctrl = openState.synthesis?.liveControls?.find((c) => c.paramPath === param);
        const out = host.querySelector(`[data-cm-knob-val="${param}"]`);
        if (out && ctrl) out.textContent = formatKnobValue(ctrl, val);
        const wrap = host.querySelector(`[data-cm-knob-wrap="${param}"]`);
        if (wrap) {
          wrap.classList.add('is-locked');
          const lockBtn = wrap.querySelector('.sol-ai-lock-btn');
          if (lockBtn) { lockBtn.classList.add('is-locked'); lockBtn.textContent = '🔒'; }
        }
      });
    });

    // Tune Tab 120Hz range sliders (auto-retract shade behind modal on drag!)
    host.querySelectorAll('[data-cm-tune]').forEach((range) => {
      range.addEventListener('pointerdown', () => {
        if (typeof activeApi.setShadePeek === 'function') activeApi.setShadePeek('modal');
      });
      range.addEventListener('pointerup', () => {
        if (!openState.peeking && typeof activeApi.setShadePeek === 'function') {
          setTimeout(() => { if (openState && !openState.peeking) activeApi.setShadePeek(false); }, 260);
        }
      });
      range.addEventListener('input', () => {
        const key = range.getAttribute('data-cm-tune');
        const tid = range.getAttribute('data-tile-id');
        const raw = Number(range.value);
        const readout = host.querySelector(`[data-cm-readout="${key}"]`);

        if (key === 'thicknessDp') {
          activeApi.updateShimConfig(tid, { thicknessDp: raw });
          if (readout) readout.textContent = `${raw}dp`;
          host.querySelectorAll('[data-cm-action="set-thickness"]').forEach((b) => {
            b.classList.toggle('is-active', Number(b.getAttribute('data-val')) === raw);
          });
        } else if (key === 'topMultiplier') {
          activeApi.updateShimConfig(tid, { topMultiplier: raw });
          if (readout) readout.textContent = `${raw.toFixed(1)}×`;
        } else if (key === 'targetBrightness') {
          activeApi.updateShimConfig(tid, { targetBrightness: raw / 100 });
          if (readout) readout.textContent = `${raw}%`;
        } else if (key === 'innerFeatherDp') {
          activeApi.updateShimConfig(tid, { innerFeatherDp: raw, featherDp: raw });
          if (readout) readout.textContent = `${raw}dp`;
        } else if (key === 'amberRateTarget') {
          const pct = Math.round(Math.max(0, Math.min(1, (raw - 256) / 255)) * 100);
          activeApi.updateShimConfig(tid, { amberRateTarget: raw, preferPaperWhiteFrontlight: raw <= 260 });
          if (readout) readout.textContent = pct === 0 ? 'Paper White' : `${pct}% Amber`;
        } else if (key === 'durationMinutes') {
          activeApi.updateShimConfig(tid, { durationMinutes: raw });
          if (readout) readout.textContent = `${raw} min`;
        } else if (key === 'opacity') {
          activeApi.updateShimConfig(tid, { opacity: raw / 100 });
          if (readout) readout.textContent = `${raw}%`;
        } else if (key === 'windowHeightDp') {
          activeApi.updateShimConfig(tid, { windowHeightDp: raw });
          if (readout) readout.textContent = `${raw}dp`;
        }
      });
    });
  }

  function open(appId, slotIndex, options, api) {
    activeApi = api || (window.SolOSProto && window.SolOSProto.getApi && window.SolOSProto.getApi());
    if (!activeApi) return;

    const opts = options || {};
    const aid = appId || activeApi.getState().activeAppId || 'zoom';
    const validSlot = typeof slotIndex === 'number' && slotIndex >= 0 && slotIndex <= 5 ? slotIndex : null;
    const defaultTab = opts.tab || (validSlot === null ? 'ai' : 'swap');

    openState = {
      appId: aid,
      slotIndex: validSlot,
      tab: defaultTab,
      tileId: opts.tileId || null,
      prompt: opts.prompt || '',
      synthesis: opts.prompt ? activeApi.synthesizeShim(opts.prompt, aid) : null,
      lockedParams: new Set(),
      consentChecked: false,
      showJson: false,
      targetSlot: validSlot !== null ? validSlot : 5,
      peeking: Boolean(opts.peek)
    };

    if (openState.peeking && typeof activeApi.setShadePeek === 'function') {
      activeApi.setShadePeek('modal');
    }

    if (!keyHandler) {
      keyHandler = (e) => {
        if (e.key === 'Escape' && openState) {
          e.preventDefault();
          close();
        }
      };
      window.addEventListener('keydown', keyHandler);
    }

    if (unsubStore) unsubStore();
    unsubStore = activeApi.subscribe((_st, changeType) => {
      if (!openState) return;
      if (['shimConfig', 'toast', 'display', 'peek'].includes(changeType)) return;
      if (document.activeElement && document.activeElement.id === 'sol-cm-ai-input') return;
      render();
    });

    render();
  }

  function close(opts) {
    const keepPreview = Boolean(opts && opts.keepPreview);
    openState = null;
    if (activeApi) {
      if (!keepPreview && typeof activeApi.endPreviewSession === 'function') {
        activeApi.endPreviewSession();
      }
      if (typeof activeApi.setShadePeek === 'function') {
        activeApi.setShadePeek(false);
      }
    }
    if (unsubStore) {
      unsubStore();
      unsubStore = null;
    }
    if (keyHandler) {
      window.removeEventListener('keydown', keyHandler);
      keyHandler = null;
    }
    const mount = getMountRoot();
    const host = (mount && mount.querySelector('[data-cm-host]')) || document.querySelector('[data-cm-host]');
    if (host) host.remove();
  }

  function isOpen() {
    return Boolean(openState);
  }

  const modalApi = { open, close, isOpen };
  window.SolOSCustomizeModal = modalApi;

  if (window.SolOSProto && typeof window.SolOSProto.registerCustomizer === 'function') {
    window.SolOSProto.registerCustomizer(modalApi);
  } else {
    window.addEventListener('DOMContentLoaded', () => {
      if (window.SolOSProto && typeof window.SolOSProto.registerCustomizer === 'function') {
        window.SolOSProto.registerCustomizer(modalApi);
      }
    });
  }
})();
