/**
 * Sol:OS Shared Slot Customizer & Ask Daylight AI Studio (Wave 3 — Universal 4-Pillar I/O + Draw on Glass)
 * - Live "Draw on Glass" Spatial Direct-Manipulation (`✎ Draw on Glass` + `Draw ✗ to Mask (Paper Mat)`)
 *   inside Live-Glass Vellum Tune Bar, Ask AI tab, and Tune Params tab!
 * - Resolves drawn `boundsPct: { x, y, w, h }` against 8-app semantic regions, immediately repositions/resizes
 *   active View Lenses, Paper Mats, or MicroApplets, and locks `spatialBounds` against future AI refinements.
 * - 4-Pillar Inspiration Chips (INPUT · VIEW · APPLET · PIPE · OPTIC) across all 8 apps + Data-Flow Taint Preview.
 * - Multi-Turn AI Refinement (`api.refineShim` + `[ ⟲ v1 | v2 ]` + `<16ms` Hold-to-Compare + locked knobs `🔒`).
 * - Strict Daylight DC1 LivePaper 60–120Hz reflective LCD, 8-bit grayscale (`--os-0`..`--os-1000`), zero EPD hacks.
 */
(function () {
  let activeApi = null;
  let unsubStore = null;
  let keyHandler = null;
  let openState = null;
  let activeDrawCancel = null;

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

  function getScreenRoot() {
    return (
      document.getElementById('dc1-screen') ||
      document.querySelector('.dc1-screen') ||
      document.body
    );
  }

  function getAppMeta(api, appId) {
    const state = api.getState();
    return (state.catalog && state.catalog.apps && state.catalog.apps[appId]) || {
      id: appId,
      name: appId ? (appId[0].toUpperCase() + appId.slice(1)) : 'App',
      aiPromptChips: []
    };
  }

  // ---- 4-Pillar Vocabulary & Badge Resolver ----

  function resolvePillarTag(api, tile) {
    if (api && typeof api.getActivePillarTag === 'function' && tile) {
      const res = api.getActivePillarTag(tile);
      if (res && res.tag) return res;
    }
    const rawPillar = (tile && (tile.pillar || tile.shim?.pillar || '')).toLowerCase();
    const t = tile && tile.shim ? tile.shim.type : '';
    if (rawPillar === 'input' || ['voice_commander', 'ink_checklist_modal', 'spatial_lasso'].includes(t)) {
      return { pillar: 'input', tag: 'INPUT', label: 'New Input', verb: 'Speak/Write IN' };
    }
    if (rawPillar === 'view' || ['view_transform', 'focus_mask'].includes(t)) {
      return { pillar: 'view', tag: 'VIEW', label: 'View Transform', verb: 'Reshape VIEW' };
    }
    if (rawPillar === 'applet' || ['micro_applet', 'floating_drawer'].includes(t)) {
      return { pillar: 'applet', tag: 'APPLET', label: 'MicroApplet', verb: 'Drop TOOL' };
    }
    if (rawPillar === 'pipe' || t === 'cross_app_pipe') {
      return { pillar: 'pipe', tag: 'PIPE', label: 'Output Pipe', verb: 'Send OUT' };
    }
    return { pillar: 'optic', tag: 'OPTIC', label: 'Optic / HUD', verb: 'Tune OPTIC' };
  }

  function renderPillarBadgeHtml(api, tile, extraClass) {
    const p = resolvePillarTag(api, tile);
    return `<span class="sol-pillar-badge ${extraClass || ''}" data-pillar="${esc(p.pillar)}" title="${esc(p.label)} (${esc(p.verb)})">${esc(p.tag)}</span>`;
  }

  function isTunableTile(tile) {
    if (!tile || !tile.shim) return false;
    return [
      'light_ring',
      'overlay_bar',
      'focus_mask',
      'floating_drawer',
      'automation',
      'view_transform',
      'micro_applet',
      'voice_commander',
      'cross_app_pipe'
    ].includes(tile.shim.type);
  }

  function isSpatialTile(tile) {
    if (!tile || !tile.shim) return false;
    return ['view_transform', 'micro_applet', 'focus_mask', 'floating_drawer', 'overlay_bar'].includes(tile.shim.type);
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

  // ---- 4-Pillar Curated Inspiration Chips Across All 8 Apps ----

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

  function inferChipPillar(prompt) {
    const p = String(prompt || '').toLowerCase();
    if (/(pipe|send.*to|export|cloze|memory|vault)/i.test(p)) return { pillar: 'pipe', tag: 'PIPE' };
    if (/(looper|applet|sparkline|agenda|pinboard|tracker|coach|counter|framing)/i.test(p)) return { pillar: 'applet', tag: 'APPLET' };
    if (/(voice|lasso|stylus|ink\s*check|reschedule|defer|archive)/i.test(p)) return { pillar: 'input', tag: 'INPUT' };
    if (/(decision\s*card|concept\s*map|free\s*deep|blocks\s*view|notes\s*with\s*rachel|paper\s*mat|hide|briefing|lens|ruler)/i.test(p)) return { pillar: 'view', tag: 'VIEW' };
    return { pillar: 'optic', tag: 'OPTIC' };
  }

  function getInspirationChips(appMeta) {
    const appId = (appMeta && appMeta.id) || 'zoom';
    const curated = PILLAR_CHIPS_BY_APP[appId] || [];
    const appSpecific = Array.isArray(appMeta && appMeta.aiPromptChips) ? appMeta.aiPromptChips : [];
    const universal = [
      { prompt: 'Hide clutter (Paper Mat)', pillar: 'view', tag: 'VIEW' },
      { prompt: 'Pipe notes to Todoist + Memory', pillar: 'pipe', tag: 'PIPE' }
    ];
    const seen = new Set();
    const out = [];
    for (const item of curated) {
      const key = item.prompt.toLowerCase();
      if (!seen.has(key)) {
        seen.add(key);
        out.push(item);
      }
    }
    for (const raw of appSpecific) {
      const text = typeof raw === 'string' ? raw : raw?.prompt;
      if (!text) continue;
      const key = text.toLowerCase();
      if (!seen.has(key) && out.length < 5) {
        seen.add(key);
        const inferred = inferChipPillar(text);
        out.push({ prompt: text, pillar: inferred.pillar, tag: inferred.tag });
      }
    }
    for (const item of universal) {
      if (out.length >= 4) break;
      const key = item.prompt.toLowerCase();
      if (!seen.has(key)) {
        seen.add(key);
        out.push(item);
      }
    }
    return out.slice(0, 5);
  }

  function getRefinementChips(shimType) {
    if (shimType === 'light_ring') {
      return ['Thicker top', 'Softer inner edge', 'Warmer', 'Bottom control cutout', 'Pure paper-white'];
    }
    if (shimType === 'view_transform') {
      return ['Compact 3-bullet mode', 'Pin to top-right', 'Add Memory Vault link', 'Collapsible card'];
    }
    if (shimType === 'micro_applet') {
      return ['Add rep counter', 'Compact pill mode', 'Pin to bottom-right', 'Bridge action to Todoist'];
    }
    if (shimType === 'cross_app_pipe') {
      return ['Also log to Memory Vault', 'Require 2s visual staging', 'Strict local-only', 'Add Todoist sink'];
    }
    if (shimType === 'voice_commander') {
      return ['Require visual staging', 'Add Undo banner', 'Also notify Rachel', 'Dry-run only'];
    }
    if (shimType === 'overlay_bar') {
      return ['Move to bottom', 'Move to top', '+5m longer', '-5m shorter'];
    }
    if (shimType === 'focus_mask') {
      return ['Opaque Paper Mat', 'Darker veil', 'Peripheral edges only', 'Bottom half'];
    }
    if (shimType === 'floating_drawer') {
      return ['Enable stylus sketch pad', 'Rename for Rachel'];
    }
    return ['Compact layout', 'Move to bottom', 'Strict local-only'];
  }

  // ---- Semantic Region Resolver for Draw-on-Glass (All 8 Apps) ----

  function resolveSemanticRegion(appId, boundsPct) {
    const cx = boundsPct.x + boundsPct.w / 2;
    const cy = boundsPct.y + boundsPct.h / 2;

    if (appId === 'zoom') {
      if (cx >= 56 && cy >= 48 && cy <= 86) return 'Self-View PiP';
      if (cy >= 82) return 'Bottom Call Bar';
      if (cy <= 22) return 'Top Call Header';
      if (cx >= 56 && cy < 48) return 'Top-Right Stage';
      if (cx <= 44 && cy < 48) return 'Top-Left Stage';
      return 'Main Video Stage';
    }
    if (appId === 'email') {
      if (cy <= 18) return 'Inbox Header';
      if (cy <= 48) return 'Inbox Thread List';
      if (cy >= 72) return 'Reply & Draft Zone';
      return 'Thread Body';
    }
    if (appId === 'kindle') {
      if (cy <= 15) return 'Book Header';
      if (cy >= 85) return 'Page Footer';
      if (cx >= 62) return 'Right Reading Margin';
      if (cx <= 38) return 'Left Reading Margin';
      return 'Chapter Body';
    }
    if (appId === 'spotify') {
      if (cy <= 18) return 'Output Header';
      if (cy <= 56) return 'Album Stage';
      if (cy <= 76) return 'Scrubber Bar';
      return 'Playback Controls';
    }
    if (appId === 'todoist') {
      if (cy <= 18) return 'Today Header';
      if (cy <= 55) return 'Priority Tasks';
      return 'Backlog / Lower Tasks';
    }
    if (appId === 'calendar') {
      if (cy <= 18) return 'Day Header';
      if (cy >= 48 && cy <= 78) return 'Now / Evening Block';
      return 'Day Timeline';
    }
    if (appId === 'chatgpt') {
      if (cy <= 18) return 'Thread Header';
      if (cy <= 55) return 'Prompt History';
      return 'Assistant Response';
    }
    if (appId === 'anki') {
      if (cy <= 18) return 'Deck Streak Bar';
      if (cy <= 55) return 'Flashcard Front';
      return 'Answer & Rating Zone';
    }
    if (appId === 'word') {
      if (cy <= 18) return 'Document Ribbon';
      if (cx >= 64) return 'Redline Margin Comments';
      return 'Clause Body & Track Changes';
    }
    if (appId === 'pdf' || appId === 'pdf_textbook') {
      if (cy <= 16) return 'PDF Page Header';
      if (cy >= 86) return 'Page Scrubber Footer';
      if (cx >= 66) return 'Right Study Margin';
      return 'Textbook Figure / Body';
    }

    const vPos = cy < 36 ? 'Top' : cy > 66 ? 'Bottom' : 'Center';
    const hPos = cx < 38 ? 'Left' : cx > 62 ? 'Right' : 'Center';
    if (vPos === 'Center' && hPos === 'Center') return 'Center';
    if (hPos === 'Center') return `${vPos} Band`;
    return `${vPos}-${hPos}`;
  }

  // ---- Data-Flow Taint & Capability Preview Formatter ----

  function deriveDataFlowSummary(draft, appMeta) {
    const sol = draft && draft.solshim ? draft.solshim : null;
    const pol = (draft && draft.dataFlowPolicy) || (sol && sol.dataFlowPolicy) || null;
    const shim = draft && draft.tile ? draft.tile.shim : null;
    const t = shim ? shim.type : '';
    const cfg = (shim && shim.config) || {};
    const appName = (appMeta && appMeta.name) || 'App';

    if (pol) {
      return {
        reads: pol.readsLabel || (Array.isArray(pol.reads) ? pol.reads.join(', ') : pol.sourceTaint || 'Scoped screen'),
        writes: pol.writesLabel || (Array.isArray(pol.writes) ? pol.writes.join(', ') : 'Local overlay'),
        network: pol.networkPolicy || pol.network || 'Local-only',
        hardExcluded: pol.hardExclusions !== false
      };
    }

    if (t === 'cross_app_pipe') {
      const sinks = Array.isArray(cfg.sinks) && cfg.sinks.length
        ? cfg.sinks.join(' + ')
        : (cfg.destination || 'Todoist + Memory Vault');
      return {
        reads: `${appName} active selection`,
        writes: sinks,
        network: 'Local-first + Allowlisted sink',
        hardExcluded: true
      };
    }
    if (t === 'view_transform') {
      return {
        reads: `${appName} semantic tree + Memory`,
        writes: 'Read-only Sol:OS Lens',
        network: 'None (on-device)',
        hardExcluded: true
      };
    }
    if (t === 'micro_applet') {
      return {
        reads: 'Bounded applet state (<=20 vars)',
        writes: 'Sandboxed card · Zero eval()',
        network: 'None (local sandbox)',
        hardExcluded: true
      };
    }
    if (t === 'voice_commander') {
      return {
        reads: 'Voice transcript + app list',
        writes: `Staged ${appName} mutations (Undo)`,
        network: 'On-device intent router',
        hardExcluded: true
      };
    }
    if (t === 'ink_checklist_modal') {
      return {
        reads: 'Wacom EMR ink strokes',
        writes: 'Todoist tasks + PNG crops',
        network: 'Allowlisted api.todoist.com',
        hardExcluded: false
      };
    }
    if (t === 'focus_mask' || t === 'light_ring' || t === 'overlay_bar') {
      return {
        reads: 'None (zero content access)',
        writes: 'Visual LivePaper overlay only',
        network: 'None',
        hardExcluded: false
      };
    }
    return {
      reads: `${appName} context`,
      writes: 'Local Sol:OS storage',
      network: 'None',
      hardExcluded: false
    };
  }

  function setPeekMode(active) {
    if (!openState || !activeApi) return;
    openState.peeking = Boolean(active);
    if (typeof activeApi.setShadePeek === 'function') {
      activeApi.setShadePeek(openState.peeking ? 'modal' : false);
    }
  }

  function cancelActiveDraw() {
    if (typeof activeDrawCancel === 'function') {
      try { activeDrawCancel(); } catch (_) {}
      activeDrawCancel = null;
    }
    if (activeApi && typeof activeApi.cancelDrawOnGlass === 'function') {
      try { activeApi.cancelDrawOnGlass(); } catch (_) {}
    }
    const leftover = document.querySelector('[data-cm-dog-fallback]');
    if (leftover) leftover.remove();
    if (openState && openState.drawOnGlass) {
      openState.drawOnGlass = null;
    }
  }

  function formatKnobValue(ctrl, val) {
    if (ctrl.controlType === 'toggle') return val ? 'ON' : 'OFF';
    if (ctrl.controlType === 'segmented') return String(val).replace(/_/g, ' ');
    if (ctrl.unit === '%') return `${Math.round(Number(val) * (Number(ctrl.max) <= 1 ? 100 : 1))}%`;
    if (ctrl.unit === '×') return `${Number(val).toFixed(1)}×`;
    return `${val}${ctrl.unit || ''}`;
  }

  function toSchemaBoundsPct(boundsPct) {
    if (!boundsPct) return null;
    const rawW = Number(boundsPct.w ?? boundsPct.width ?? 34);
    const rawH = Number(boundsPct.h ?? boundsPct.height ?? 24);
    const rawX = Number(boundsPct.x ?? 0);
    const rawY = Number(boundsPct.y ?? 0);
    const scale = (rawW > 1 || rawH > 1 || rawX > 1 || rawY > 1) ? 0.01 : 1;
    const clamp = (v, lo, hi) => Math.round(Math.max(lo, Math.min(hi, v)) * 1000) / 1000;
    return {
      x: clamp(rawX * scale, 0, 0.95),
      y: clamp(rawY * scale, 0, 0.95),
      w: clamp(rawW * scale, 0.05, 1),
      h: clamp(rawH * scale, 0.04, 1)
    };
  }

  function toSchemaSpatialPlacement(boundsPct, regionLabel, locked) {
    const norm = toSchemaBoundsPct(boundsPct);
    const out = {
      layoutMode: 'floating_card',
      lockedByUserGesture: Boolean(locked)
    };
    if (norm) out.boundsPct = norm;
    const label = String(regionLabel || '').trim().slice(0, 48);
    if (label) out.semanticRegionLabel = label;
    return out;
  }

  function syncDraftSolShim(draft) {
    if (!draft || !activeApi || !window.SolOSAiComposer) return;
    const tile = draft.tile;
    const app = getAppMeta(activeApi, openState.appId);
    if (typeof window.SolOSAiComposer.buildLiveControls === 'function') {
      draft.liveControls = window.SolOSAiComposer.buildLiveControls(tile.shim);
    }
    const meta = {
      version: `2.${(draft.revision || 1) - 1}.0`,
      originalPrompt: draft.originalPrompt,
      refinementHistory: draft.refinementHistory,
      createdAt: draft.createdAt
    };
    if (typeof window.SolOSAiComposer.toSolShimV2 === 'function') {
      draft.solshim = window.SolOSAiComposer.toSolShimV2(tile, app, meta);
    } else if (typeof window.SolOSAiComposer.toSolShimV1 === 'function') {
      draft.solshim = window.SolOSAiComposer.toSolShimV1(tile, app, meta);
    }
    if (draft.solshim && tile.shim?.config?.boundsPct) {
      const region = tile.shim.config.regionLabel || resolveSemanticRegion(openState.appId, tile.shim.config.boundsPct);
      draft.solshim.spatialPlacement = toSchemaSpatialPlacement(
        tile.shim.config.boundsPct,
        region,
        openState.lockedParams.has('spatialBounds')
      );
    }
    if (draft.solshim && draft.solshim.metadata && openState.lockedParams.size > 0) {
      draft.solshim.metadata.lockedParams = [...openState.lockedParams];
    }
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
    syncDraftSolShim(draft);
  }

  // ---- Live "Draw on Glass" Direct-Manipulation Engine ----

  function resolveDrawTargetTile() {
    if (!openState || !activeApi) return null;
    if (openState.tab === 'ai' && openState.synthesis && openState.synthesis.tile) {
      return openState.synthesis.tile;
    }
    if (openState.tileId) {
      const explicit = activeApi.getTileById(openState.tileId, openState.appId);
      if (explicit && isSpatialTile(explicit)) return explicit;
    }
    const active = activeApi.getActiveShimsForApp(openState.appId);
    const activeSpatial = active.find((s) => isSpatialTile(s.tile));
    if (activeSpatial) return activeSpatial.tile;

    const slots = activeApi.getContextualSlots(openState.appId);
    const slotSpatial = slots.find((t) => isSpatialTile(t));
    if (slotSpatial) return slotSpatial;

    return resolveTunableTile(activeApi, openState.appId, openState.slotIndex, openState.tileId);
  }

  function cleanRegionLabel(rawLabel, appName) {
    let s = String(rawLabel || '').trim();
    if (!s) return '';
    // Strip trailing "(34% × 24%)" or "(34% x 24%)" if store.js already included dims
    s = s.replace(/\s*\(\s*\d+(?:\.\d+)?%\s*[×x]\s*\d+(?:\.\d+)?%\s*\)\s*$/i, '').trim();
    // Strip leading "<appName> · " if store.js already prefixed app name
    if (appName) {
      const escapedApp = String(appName).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      s = s.replace(new RegExp(`^${escapedApp}\\s*[·:-]\\s*`, 'i'), '').trim();
    }
    return s;
  }

  function renderLockSvg(api, size) {
    if (api && typeof api.icon === 'function') return api.icon('lock', size || 11);
    return '<svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>';
  }

  function applyDrawnPlacement(result, requestedMode) {
    if (!openState || !activeApi || !result || !result.boundsPct) return;
    const api = activeApi;
    const appId = openState.appId;
    const appMeta = getAppMeta(api, appId);
    const raw = result.boundsPct;
    const boundsPct = {
      x: Math.max(0, Math.min(88, Math.round(Number(raw.x) || 0))),
      y: Math.max(0, Math.min(86, Math.round(Number(raw.y) || 0))),
      w: Math.max(12, Math.min(100, Math.round(Number(raw.w) || 34))),
      h: Math.max(10, Math.min(100, Math.round(Number(raw.h) || 24)))
    };
    if (boundsPct.x + boundsPct.w > 100) boundsPct.w = Math.max(12, 100 - boundsPct.x);
    if (boundsPct.y + boundsPct.h > 100) boundsPct.h = Math.max(10, 100 - boundsPct.y);

    const regionLabel = cleanRegionLabel(result.regionLabel, appMeta.name) || resolveSemanticRegion(appId, boundsPct);
    const isMask = requestedMode === 'mask' || result.gestureType === 'mask_x';

    // Mode 1: Draw ✗ to Mask (Opaque --os-0 Paper Mat)
    if (isMask) {
      const matId = `paper_mat_${appId}_drawn`;
      const matTile = {
        id: matId,
        label: `Paper Mat · ${regionLabel}`,
        subtitle: `${boundsPct.w}% × ${boundsPct.h}%`,
        description: `Opaque --os-0 Paper Mat drawn over ${appMeta.name} (${regionLabel})`,
        icon: 'eye_off',
        pillar: 'view',
        toggleable: true,
        source: 'ai',
        shim: {
          type: 'view_transform',
          pillar: 'view',
          touchPassthrough: false,
          config: {
            lensKind: 'paper_mat',
            maskKind: 'paper_mat',
            maskRegion: 'custom_rect',
            color: '#FFFFFF',
            opacity: 1.0,
            headline: `Paper Mat · ${regionLabel}`,
            boundsPct,
            spatialBounds: boundsPct,
            regionLabel
          }
        }
      };

      // Route through ViewTransformEngine (`view_transform`) when loaded, else fallback to `focus_mask`
      if (!window.SolOSIOView) {
        matTile.shim.type = 'focus_mask';
      }

      if (typeof api.applySpatialBounds === 'function') {
        api.applySpatialBounds(matId, boundsPct);
      }
      if (typeof api.beginPreviewSession === 'function') {
        api.beginPreviewSession(matTile, appId);
      } else {
        api.setShimActive(matTile, true, appId, { keepShadeOpen: true });
      }

      openState.lockedParams.add('spatialBounds');
      openState.lockedParams.add('boundsPct');
      openState.tileId = matId;
      openState.lastPlacement = {
        appName: appMeta.name,
        regionLabel,
        boundsPct,
        isMask: true,
        tileLabel: matTile.label
      };
      api.showToast(`Paper Mat placed over ${appMeta.name} · ${regionLabel} (${boundsPct.w}% × ${boundsPct.h}%)`);
      return;
    }

    // Mode 2: Place / Resize Active View Lens, MicroApplet, or Overlay in Exact Drawn Rectangle
    let targetTile = resolveDrawTargetTile();
    if (!targetTile) {
      // Synthesize a sensible spatial lens for this app so Draw-on-Glass ALWAYS produces a live result
      const defaultPrompt = (PILLAR_CHIPS_BY_APP[appId] && PILLAR_CHIPS_BY_APP[appId][0]?.prompt) || 'Show context lens';
      openState.synthesis = api.synthesizeShim(defaultPrompt, appId);
      targetTile = openState.synthesis.tile;
    }

    if (!targetTile.shim) targetTile.shim = { type: 'view_transform', config: {} };
    if (!targetTile.shim.config) targetTile.shim.config = {};
    targetTile.shim.config.boundsPct = boundsPct;
    targetTile.shim.config.spatialBounds = boundsPct;
    targetTile.shim.config.regionLabel = regionLabel;
    if (targetTile.shim.type === 'focus_mask') {
      targetTile.shim.config.maskRegion = 'custom_rect';
    }

    // Persist & live-apply via Wave 3 `api.applySpatialBounds` + `updateShimConfig`
    if (typeof api.applySpatialBounds === 'function') {
      api.applySpatialBounds(targetTile.id, boundsPct);
    }
    api.updateShimConfig(targetTile.id, {
      boundsPct,
      spatialBounds: boundsPct,
      regionLabel,
      spatialPlacement: toSchemaSpatialPlacement(boundsPct, regionLabel, true)
    });

    // Ensure the placed View Lens / MicroApplet / Overlay is visible live immediately at those exact bounds!
    const shimType = targetTile.shim.type;
    if (shimType === 'view_transform' && window.SolOSIOView && typeof window.SolOSIOView.toggleLens === 'function') {
      const kind = targetTile.shim.config.lensKind || 'context_briefing';
      if (!api.isShimActive(targetTile.id)) {
        if (typeof api.beginPreviewSession === 'function') api.beginPreviewSession(targetTile, appId);
        else api.setShimActive(targetTile, true, appId, { keepShadeOpen: true });
      }
      if (typeof window.SolOSIOView.updateLensBounds === 'function') {
        window.SolOSIOView.updateLensBounds(targetTile.id, boundsPct);
      } else if (typeof window.SolOSIOView.createCustomLens === 'function' && !api.isShimActive(targetTile.id)) {
        window.SolOSIOView.toggleLens(kind, appId, api, boundsPct);
      }
    } else if (shimType === 'micro_applet' && window.SolOSIOApplet) {
      if (!api.isShimActive(targetTile.id)) {
        if (typeof api.beginPreviewSession === 'function') api.beginPreviewSession(targetTile, appId);
        else api.setShimActive(targetTile, true, appId, { keepShadeOpen: true });
      }
      const aid = targetTile.shim.config.appletId || targetTile.shim.config.presetId || targetTile.id;
      if (typeof window.SolOSIOApplet.updateAppletBounds === 'function') {
        const s = (boundsPct.w > 1 || boundsPct.h > 1 || boundsPct.x > 1 || boundsPct.y > 1) ? 0.01 : 1;
        window.SolOSIOApplet.updateAppletBounds(aid, {
          x: boundsPct.x * s,
          y: boundsPct.y * s,
          w: boundsPct.w * s,
          h: boundsPct.h * s
        });
      }
    } else {
      if (openState.tab === 'ai' && openState.synthesis && openState.synthesis.tile.id === targetTile.id) {
        if (typeof api.beginPreviewSession === 'function') api.beginPreviewSession(targetTile, appId);
      } else if (!api.isShimActive(targetTile.id)) {
        api.setShimActive(targetTile, true, appId, { keepShadeOpen: true });
      }
    }

    // Lock `spatialBounds` against future AI refinements!
    openState.lockedParams.add('spatialBounds');
    openState.lockedParams.add('boundsPct');
    if (openState.synthesis) {
      if (openState.synthesis.tile && openState.synthesis.tile.shim) {
        openState.synthesis.tile.shim.config = Object.assign({}, openState.synthesis.tile.shim.config, {
          boundsPct,
          spatialBounds: boundsPct,
          regionLabel
        });
      }
      openState.synthesis.lockedParams = [...openState.lockedParams];
      openState.synthesis.diffSummary = `Spatial bounds locked: ${appMeta.name} · ${regionLabel} (${boundsPct.w}% × ${boundsPct.h}%)`;
      syncDraftSolShim(openState.synthesis);
    }

    openState.tileId = targetTile.id;
    openState.lastPlacement = {
      appName: appMeta.name,
      regionLabel,
      boundsPct,
      isMask: false,
      tileLabel: targetTile.label
    };
    api.showToast(`Placed over ${appMeta.name} · ${regionLabel} (${boundsPct.w}% × ${boundsPct.h}%)`);
  }

  function mountFallbackDrawOverlay(mode, onResolved) {
    const screen = getScreenRoot();
    if (!screen) return () => {};
    const existing = screen.querySelector('[data-cm-dog-fallback]');
    if (existing) existing.remove();

    const appId = openState.appId;
    const appMeta = getAppMeta(activeApi, appId);
    const isMaskMode = mode === 'mask';

    const overlay = document.createElement('div');
    overlay.className = 'sol-dog-overlay sol-cm-dog-fallback';
    overlay.setAttribute('data-cm-dog-fallback', '1');
    overlay.innerHTML = `
      <div class="sol-dog-banner">
        <span>${isMaskMode ? '✗ Drag or scribble over clutter to place opaque Paper Mat' : `✎ Drag rectangle on ${esc(appMeta.name)} to place & lock bounds`}</span>
        <button type="button" class="sol-dog-cancel" data-dog-cancel="1">Cancel</button>
      </div>
      <svg class="sol-dog-svg-trail" aria-hidden="true">
        <polyline class="sol-cm-dog-polyline" points="" fill="none" stroke="var(--dc-ink-max, #1A1A1A)" stroke-width="2" stroke-dasharray="4 3" stroke-linecap="round" stroke-linejoin="round"></polyline>
      </svg>
      <div class="sol-dog-rect ${isMaskMode ? 'is-mask' : ''}" data-dog-rect="1">
        <div class="sol-dog-callout" data-dog-callout="1"></div>
      </div>
    `;

    const rectEl = overlay.querySelector('[data-dog-rect]');
    const calloutEl = overlay.querySelector('[data-dog-callout]');
    const polyEl = overlay.querySelector('.sol-cm-dog-polyline');
    const cancelBtn = overlay.querySelector('[data-dog-cancel]');

    let dragging = false;
    let points = [];
    let startX = 0;
    let startY = 0;

    function cleanup() {
      overlay.remove();
    }

    if (cancelBtn) {
      cancelBtn.addEventListener('pointerdown', (e) => e.stopPropagation());
      cancelBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        cleanup();
        if (openState) {
          openState.drawOnGlass = null;
          render();
        }
      });
    }

    function getLocalPoint(e) {
      const r = overlay.getBoundingClientRect();
      return {
        x: Math.max(0, Math.min(r.width, e.clientX - r.left)),
        y: Math.max(0, Math.min(r.height, e.clientY - r.top)),
        w: Math.max(1, r.width),
        h: Math.max(1, r.height)
      };
    }

    function computeBoxFromPoints(pts, ovW, ovH) {
      let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity;
      for (const p of pts) {
        if (p.x < minX) minX = p.x;
        if (p.y < minY) minY = p.y;
        if (p.x > maxX) maxX = p.x;
        if (p.y > maxY) maxY = p.y;
      }
      const xPct = Math.round((minX / ovW) * 100);
      const yPct = Math.round((minY / ovH) * 100);
      const wPct = Math.max(14, Math.round(((maxX - minX) / ovW) * 100));
      const hPct = Math.max(12, Math.round(((maxY - minY) / ovH) * 100));
      return {
        px: { left: minX, top: minY, width: Math.max(44, maxX - minX), height: Math.max(36, maxY - minY) },
        boundsPct: { x: xPct, y: yPct, w: Math.min(100 - xPct, wPct), h: Math.min(100 - yPct, hPct) }
      };
    }

    function detectScribbleX(pts) {
      if (pts.length < 8) return false;
      let dirChangesX = 0;
      let dirChangesY = 0;
      let lastDx = 0;
      let lastDy = 0;
      for (let i = 1; i < pts.length; i++) {
        const dx = pts[i].x - pts[i - 1].x;
        const dy = pts[i].y - pts[i - 1].y;
        if (Math.abs(dx) > 4) {
          if (lastDx !== 0 && Math.sign(dx) !== Math.sign(lastDx)) dirChangesX++;
          lastDx = dx;
        }
        if (Math.abs(dy) > 4) {
          if (lastDy !== 0 && Math.sign(dy) !== Math.sign(lastDy)) dirChangesY++;
          lastDy = dy;
        }
      }
      return dirChangesX >= 2 && dirChangesY >= 2;
    }

    overlay.addEventListener('pointerdown', (e) => {
      if (e.target.closest('[data-dog-cancel]')) return;
      e.preventDefault();
      try { overlay.setPointerCapture(e.pointerId); } catch (_) {}
      dragging = true;
      const pt = getLocalPoint(e);
      startX = pt.x;
      startY = pt.y;
      points = [{ x: pt.x, y: pt.y }];
      rectEl.classList.add('is-active');
      rectEl.style.left = `${pt.x}px`;
      rectEl.style.top = `${pt.y}px`;
      rectEl.style.width = '12px';
      rectEl.style.height = '12px';
    });

    overlay.addEventListener('pointermove', (e) => {
      if (!dragging) return;
      const pt = getLocalPoint(e);
      points.push({ x: pt.x, y: pt.y });
      if (polyEl) {
        polyEl.setAttribute('points', points.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' '));
      }
      const box = computeBoxFromPoints(points, pt.w, pt.h);
      const isX = isMaskMode || detectScribbleX(points);
      rectEl.classList.toggle('is-mask', isX);
      rectEl.style.left = `${box.px.left}px`;
      rectEl.style.top = `${box.px.top}px`;
      rectEl.style.width = `${box.px.width}px`;
      rectEl.style.height = `${box.px.height}px`;
      const reg = resolveSemanticRegion(appId, box.boundsPct);
      if (calloutEl) {
        calloutEl.textContent = `${isX ? 'Mask ✗' : 'Place'} · ${appMeta.name} · ${reg} (${box.boundsPct.w}% × ${box.boundsPct.h}%)`;
      }
    });

    const finish = (e) => {
      if (!dragging) return;
      dragging = false;
      const pt = getLocalPoint(e);
      if (points.length < 2) {
        // Single tap quick-places a clean 40%×28% box centered on tap
        points = [
          { x: Math.max(8, startX - pt.w * 0.2), y: Math.max(8, startY - pt.h * 0.14) },
          { x: Math.min(pt.w - 8, startX + pt.w * 0.2), y: Math.min(pt.h - 8, startY + pt.h * 0.14) }
        ];
      }
      const box = computeBoxFromPoints(points, pt.w, pt.h);
      const isX = isMaskMode || detectScribbleX(points);
      const regionLabel = resolveSemanticRegion(appId, box.boundsPct);
      cleanup();
      onResolved({
        boundsPct: box.boundsPct,
        regionLabel,
        gestureType: isX ? 'mask_x' : 'rect',
        appId
      });
    };

    overlay.addEventListener('pointerup', finish);
    overlay.addEventListener('pointercancel', () => {
      dragging = false;
      cleanup();
      if (openState) {
        openState.drawOnGlass = null;
        render();
      }
    });

    screen.appendChild(overlay);
    return cleanup;
  }

  function startDrawOnGlass(mode) {
    if (!openState || !activeApi) return;
    cancelActiveDraw();

    const effectiveMode = mode === 'mask' ? 'mask' : 'place';
    const targetTile = resolveDrawTargetTile();
    const appMeta = getAppMeta(activeApi, openState.appId);

    openState.drawOnGlass = { active: true, mode: effectiveMode };
    setPeekMode(true);
    render();

    const onResolved = (result) => {
      activeDrawCancel = null;
      if (!openState) return;
      openState.drawOnGlass = null;
      if (result && result.boundsPct) {
        applyDrawnPlacement(result, effectiveMode);
      }
      render();
    };

    if (typeof activeApi.beginDrawOnGlass === 'function') {
      const handle = activeApi.beginDrawOnGlass(onResolved, {
        mode: effectiveMode,
        hint: effectiveMode === 'mask'
          ? `Draw ✗ or drag over ${appMeta.name} clutter to place Paper Mat`
          : `Drag box over ${appMeta.name} to place ${targetTile ? targetTile.label : 'Lens / Applet'}`,
        targetTileId: targetTile ? targetTile.id : undefined,
        onCancel: () => {
          activeDrawCancel = null;
          if (openState && openState.drawOnGlass) {
            openState.drawOnGlass = null;
            render();
          }
        }
      });
      activeDrawCancel = handle && typeof handle.cancel === 'function' ? handle.cancel : null;
    } else {
      activeDrawCancel = mountFallbackDrawOverlay(effectiveMode, onResolved);
    }
  }

  // ---- Renderers ----

  function renderPlacementCalloutHtml() {
    if (!openState || !openState.lastPlacement) return '';
    const lp = openState.lastPlacement;
    const isLocked = openState.lockedParams.has('spatialBounds');
    return `
      <div class="sol-cm-placement-callout" role="status">
        <div class="sol-cm-placement-text">
          <strong>${lp.isMask ? 'Paper Mat' : 'Placed'} over ${esc(lp.appName)} · ${esc(lp.regionLabel)}</strong>
          <span class="sol-cm-placement-dims">(${lp.boundsPct.w}% × ${lp.boundsPct.h}%)</span>
        </div>
        <div class="sol-cm-placement-actions">
          <button
            type="button"
            class="sol-ai-lock-btn ${isLocked ? 'is-locked' : ''}"
            data-cm-action="toggle-lock"
            data-param="spatialBounds"
            title="${isLocked ? 'Spatial bounds locked against AI refinements' : 'Tap to lock drawn bounds'}"
          >${isLocked ? `${renderLockSvg(activeApi, 11)} Spatial Bounds Locked` : '○ Unlocked'}</button>
          <button type="button" class="sol-cm-btn is-ghost" style="min-height:24px;padding:2px 7px;font-size:10px;" data-cm-action="draw-place">Redraw</button>
        </div>
      </div>
    `;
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
                    >${isLocked ? renderLockSvg(activeApi, 11) : '○'}</button>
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
                  <button type="button" class="sol-ai-lock-btn ${isLocked ? 'is-locked' : ''}" data-cm-action="toggle-lock" data-param="${esc(ctrl.paramPath)}">${isLocked ? renderLockSvg(activeApi, 11) : '○'}</button>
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
    const drawState = openState.drawOnGlass;

    if (drawState && drawState.active) {
      return `
        <div class="sol-cm-vellum-bar is-drafting">
          <div class="sol-cm-vellum-head">
            <span class="sol-cm-vellum-title">
              <span>${drawState.mode === 'mask' ? '✗' : '✎'}</span>
              <span>Draw on Glass · ${esc(appMeta.name)}</span>
              <span class="sol-cm-badge">${drawState.mode === 'mask' ? 'PAPER MAT' : 'PLACE BOX'}</span>
            </span>
            <div style="display:flex;align-items:center;gap:5px;">
              <button type="button" class="sol-cm-dog-btn ${drawState.mode === 'place' ? 'is-active' : ''}" data-cm-action="draw-place">✎ Place</button>
              <button type="button" class="sol-cm-dog-btn ${drawState.mode === 'mask' ? 'is-active' : ''}" data-cm-action="draw-mask">✗ Mask</button>
              <button type="button" class="sol-cm-btn" data-cm-action="cancel-draw">Cancel</button>
            </div>
          </div>
          <div class="sol-cm-dog-hint">
            ${drawState.mode === 'mask'
              ? 'Drag or scribble ✗ over any noisy region above to snap a clean opaque --os-0 Paper Mat'
              : 'Drag a rectangle with stylus or pointer directly over the live app to place & lock spatial bounds'}
          </div>
        </div>
      `;
    }

    if (!tile) {
      return `
        <div class="sol-cm-vellum-bar">
          <div class="sol-cm-vellum-head">
            <span class="sol-cm-vellum-title">${api.icon('eye', 14)} Live-Glass Peek · ${esc(appMeta.name)}</span>
            <div style="display:flex;align-items:center;gap:5px;">
              <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place" title="Sketch placement rectangle over live app">✎ Draw on Glass</button>
              <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-mask" title="Draw ✗ to cover noisy region with opaque Paper Mat">✗ Mask</button>
              <button type="button" class="sol-cm-btn is-primary" data-cm-action="exit-peek">Expand</button>
            </div>
          </div>
          ${renderPlacementCalloutHtml()}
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
            <span>${esc(tile.label)}</span>
            ${renderPillarBadgeHtml(api, tile)}
            ${isAi ? `<span class="sol-cm-badge">v${draft.revision || 1}</span>` : ''}
          </span>
          <div style="display:flex;align-items:center;gap:5px;flex-wrap:wrap;justify-content:flex-end;">
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place" title="Draw a rectangle on glass to reposition & resize">✎ Draw on Glass</button>
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-mask" title="Draw ✗ over clutter to snap an opaque --os-0 Paper Mat">✗ Mask</button>
            ${hasHistory ? `
              <button type="button" class="sol-ai-compare-btn" data-cm-hold-compare="1" title="Hold to compare v1 vs current">
                Hold: v1
              </button>
            ` : ''}
            <button type="button" class="sol-cm-btn" data-cm-action="exit-peek">Expand</button>
            <button type="button" class="sol-cm-btn is-primary" data-cm-action="close">Done</button>
          </div>
        </div>

        ${renderPlacementCalloutHtml()}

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
                ${renderPillarBadgeHtml(api, tile)}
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
                ${renderPillarBadgeHtml(api, currentTile)}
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
            : '<div class="sol-cm-item-desc">All alternate shims are already placed. Try Ask Daylight AI to forge a custom 4-pillar tool!</div>'}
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
    const schemaVer = (synthesis && synthesis.solshim && synthesis.solshim.schemaVersion) || 'solshim/2.0';
    const dataFlow = synthesis ? deriveDataFlowSummary(synthesis, appMeta) : null;

    return `
      <div class="sol-cm-prompt-box">
        <div class="sol-cm-section-head" style="margin-bottom:0;">
          <span class="sol-cm-section-title">
            ${isRefining ? `Refine v${synthesis.revision || 1} for ${esc(appMeta.name)}` : `Transform ${esc(appMeta.name)} across 4 Pillars`}
          </span>
          <div style="display:flex;align-items:center;gap:5px;flex-wrap:wrap;">
            <span class="sol-cm-badge">${esc(schemaVer)}</span>
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place" title="Retract studio and draw exact placement box on live app">✎ Draw on Glass</button>
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-mask" title="Draw ✗ over clutter to place opaque --os-0 Paper Mat">✗ Mask</button>
            ${isRefining ? `<button type="button" class="sol-cm-btn is-ghost" style="min-height:26px;padding:2px 8px;" data-cm-action="reset-ai-draft">+ New</button>` : ''}
          </div>
        </div>
        <textarea
          class="sol-cm-textarea"
          id="sol-cm-ai-input"
          placeholder="${isRefining
            ? 'Tell AI what to adjust: e.g. "Make it more compact", "Also log to Memory Vault", "Thicker top"...'
            : 'Describe a new Input, View Lens, MicroApplet, or Output Pipe (or tap ✎ Draw on Glass to place spatially)...'}"
        >${esc(prompt)}</textarea>
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;">
          <span style="font-size:10.5px;color:var(--cm-sub);">
            ${isRefining ? 'Locked knobs &amp; drawn spatial bounds stay fixed across refinements' : 'Input · View · Applet · Pipe · SolShimVerifier active'}
          </span>
          <div style="display:flex;align-items:center;gap:6px;">
            ${typeof api.openMemoryVault === 'function' ? `
              <button type="button" class="sol-cm-btn is-ghost" style="min-height:28px;padding:3px 9px;" data-cm-action="open-memory-vault">
                ${api.icon('layers', 12)} Memory Vault
              </button>
            ` : ''}
            <button type="button" class="sol-cm-btn is-primary" data-cm-action="${isRefining ? 'refine' : 'synthesize'}">
              ${api.icon('sparkles', 14)} ${isRefining ? `Refine → v${(synthesis.revision || 1) + 1}` : 'Synthesize .solshim'}
            </button>
          </div>
        </div>
      </div>

      ${renderPlacementCalloutHtml()}

      <div>
        <div class="sol-cm-section-head">
          <span class="sol-cm-section-title">${isRefining ? '1-Tap Refinement Deltas' : '4-Pillar Inspiration'}</span>
        </div>
        <div class="sol-cm-chips">
          ${isRefining
            ? chips.map((chip) => `
                <button type="button" class="sol-cm-chip" data-cm-action="pick-refine-chip" data-prompt="${esc(chip)}">
                  ${esc(chip)}
                </button>
              `).join('')
            : chips.map((chip) => `
                <button type="button" class="sol-cm-chip is-pillar-chip" data-cm-action="pick-chip" data-prompt="${esc(chip.prompt)}">
                  <span class="sol-chip-pillar" data-pillar="${esc(chip.pillar)}">${esc(chip.tag)}</span>
                  <span>${esc(chip.prompt)}</span>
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
                  ${renderPillarBadgeHtml(api, synthesis.tile)}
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
              <div style="display:flex;align-items:center;gap:5px;">
                <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place" title="Place this shim directly on the live app glass">
                  ✎ Place on Glass
                </button>
                ${history.length > 1 ? `
                  <button type="button" class="sol-ai-compare-btn" data-cm-hold-compare="1" title="Press & hold to compare v1 live (<16ms)">
                    Hold: Compare v1
                  </button>
                ` : ''}
              </div>
            </div>
          ` : ''}

          ${synthesis.diffSummary ? `<div class="sol-ai-diff-chip">${esc(synthesis.diffSummary)}</div>` : ''}

          <!-- Auto-Generated Tactile Knobs (liveControls) -->
          ${renderLiveKnobsHtml(synthesis, false)}

          <!-- Data-Flow Taint & Privacy Nutrition Strip -->
          ${dataFlow ? `
            <div class="sol-taint-strip" aria-label="Data-Flow Taint Preview">
              <span class="sol-taint-pill">Reads: ${esc(dataFlow.reads)}</span>
              <span class="sol-taint-pill">Writes: ${esc(dataFlow.writes)}</span>
              <span class="sol-taint-pill">Net: ${esc(dataFlow.network)}</span>
              ${dataFlow.hardExcluded ? '<span class="sol-taint-pill is-strict">Banking/Auth Locked</span>' : ''}
            </div>
          ` : ''}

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
                  <span>Approve Tier ${capSum.maxTier} capability for ${esc(appMeta.name)} (Dry-Run &amp; Taint policy verified)</span>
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
          <input type="range" class="sol-de-range" min="15" max="100" step="1" value="${opacityPct}" data-cm-tune="opacity" data-tile-id="${esc(tile.id)}" />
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
    } else if (shimType === 'view_transform' || shimType === 'micro_applet') {
      const bp = cfg.boundsPct;
      controlsHtml = `
        <div class="sol-cm-toggle-row">
          <div class="sol-cm-toggle-text">
            <span class="sol-cm-toggle-title">Spatial Placement ("Draw on Glass")</span>
            <span class="sol-cm-toggle-sub">
              ${bp ? `Locked to ${esc(cfg.regionLabel || resolveSemanticRegion(appId, bp))} (${bp.w}% × ${bp.h}%)` : `Drag a rectangle over ${esc(appMeta.name)} to place & resize`}
            </span>
          </div>
          <div style="display:flex;gap:5px;">
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place">✎ Draw Box</button>
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-mask">✗ Mask</button>
          </div>
        </div>
      `;
    } else {
      controlsHtml = `
        <div class="sol-cm-item-desc">
          Universal I/O shim (${esc(shimType.replace(/_/g, ' '))}). Toggle it live below, draw spatial bounds on glass, or adjust app-exit restoration.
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

      ${renderPlacementCalloutHtml()}

      <div class="sol-cm-tune-card">
        <div class="sol-cm-spec-head">
          <div class="sol-cm-spec-meta">
            <span class="sol-cm-item-icon" style="${isActive ? 'background:var(--cm-ink);color:var(--cm-bg);' : ''}">
              ${api.icon(tile.icon, 18)}
            </span>
            <div style="min-width:0;">
              <div class="sol-cm-item-name">
                <span>${esc(tile.label)}</span>
                ${renderPillarBadgeHtml(api, tile)}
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
            <span class="sol-cm-toggle-title">Spatial Direct Manipulation</span>
            <span class="sol-cm-toggle-sub">Sketch placement bounds or ✗ Paper Mat directly over ${esc(appMeta.name)}</span>
          </div>
          <div style="display:flex;gap:5px;">
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place">✎ Draw</button>
            <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-mask">✗ Mask</button>
          </div>
        </div>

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
      : 'Universal I/O Studio';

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
              <div class="sol-cm-eyebrow">Sol:OS 4-Pillar Studio · ${esc(appMeta.name)} · ${esc(slotText)}</div>
              <h3 class="sol-cm-title">Customize &amp; Ask Daylight AI</h3>
            </div>
            <div class="sol-cm-head-actions">
              <button type="button" class="sol-cm-dog-btn" data-cm-action="draw-place" title="Draw placement box directly over live app">
                ✎ Draw
              </button>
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
              ${api.icon('sparkles', 13)} Ask AI (4 Pillars)
            </button>
            <button type="button" role="tab" aria-selected="${openState.tab === 'tune'}" class="sol-cm-tab ${openState.tab === 'tune' ? 'is-active' : ''}" data-cm-tab="tune">
              ${api.icon('sliders', 13)} Tune &amp; Place
            </button>
          </div>

          <div class="sol-cm-body">
            ${tabContent}
          </div>

          <div class="sol-cm-footer">
            <span style="font-size:10.5px;color:var(--cm-sub);font-family:var(--font-mono,monospace);">
              LivePaper 120Hz · Knobs + ✎ Draw on Glass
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
        cancelActiveDraw();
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
        cancelActiveDraw();
        setPeekMode(false);
        render();
      } else if (action === 'draw-place') {
        startDrawOnGlass('place');
      } else if (action === 'draw-mask') {
        startDrawOnGlass('mask');
      } else if (action === 'cancel-draw') {
        cancelActiveDraw();
        render();
      } else if (action === 'open-memory-vault') {
        if (typeof api.openMemoryVault === 'function') {
          close({ keepPreview: true });
          api.openMemoryVault();
        } else if (window.SolOSIOOutput && typeof window.SolOSIOOutput.openMemoryVaultModal === 'function') {
          close({ keepPreview: true });
          window.SolOSIOOutput.openMemoryVaultModal(api);
        }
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
        openState.lastPlacement = null;
        render();
      } else if (action === 'pick-chip') {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        const p = actEl.getAttribute('data-prompt') || '';
        openState.prompt = '';
        openState.lockedParams = new Set();
        openState.consentChecked = false;
        openState.lastPlacement = null;
        openState.synthesis = api.synthesizeShim(p, openState.appId);
        render();
      } else if (action === 'synthesize') {
        if (typeof api.endPreviewSession === 'function') api.endPreviewSession();
        const input = host.querySelector('#sol-cm-ai-input');
        const p = (input ? input.value : openState.prompt).trim() || 'Show my last coaching notes with Rachel';
        openState.prompt = '';
        openState.lockedParams = new Set();
        openState.consentChecked = false;
        openState.lastPlacement = null;
        openState.synthesis = api.synthesizeShim(p, openState.appId);
        render();
      } else if (action === 'pick-refine-chip' || action === 'refine') {
        const input = host.querySelector('#sol-cm-ai-input');
        const delta = action === 'pick-refine-chip'
          ? (actEl.getAttribute('data-prompt') || '')
          : (input ? input.value : openState.prompt).trim();
        if (!delta || !openState.synthesis) return;
        const wasLive = api.isShimActive(openState.synthesis.tile.id);
        const lockedBounds = openState.lockedParams.has('spatialBounds')
          ? openState.synthesis.tile?.shim?.config?.boundsPct
          : null;
        const lockedRegion = openState.lockedParams.has('spatialBounds')
          ? openState.synthesis.tile?.shim?.config?.regionLabel
          : null;
        openState.synthesis = api.refineShim(openState.synthesis, delta, openState.lockedParams);
        // Guarantee locked drawn spatialBounds survive any refinement!
        if (lockedBounds && openState.synthesis?.tile?.shim?.config) {
          openState.synthesis.tile.shim.config.boundsPct = lockedBounds;
          openState.synthesis.tile.shim.config.spatialBounds = lockedBounds;
          if (lockedRegion) openState.synthesis.tile.shim.config.regionLabel = lockedRegion;
          syncDraftSolShim(openState.synthesis);
        }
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
        if (openState.lockedParams.has(param)) {
          openState.lockedParams.delete(param);
          if (param === 'spatialBounds') openState.lockedParams.delete('boundsPct');
        } else {
          openState.lockedParams.add(param);
          if (param === 'spatialBounds') openState.lockedParams.add('boundsPct');
        }
        if (openState.synthesis) {
          openState.synthesis.lockedParams = [...openState.lockedParams];
          syncDraftSolShim(openState.synthesis);
        }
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
          if (lockBtn) { lockBtn.classList.add('is-locked'); lockBtn.innerHTML = renderLockSvg(activeApi, 11); }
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
    cancelActiveDraw();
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
      peeking: Boolean(opts.peek || opts.drawOnGlass),
      drawOnGlass: null,
      lastPlacement: null
    };

    if (openState.peeking && typeof activeApi.setShadePeek === 'function') {
      activeApi.setShadePeek('modal');
    }

    if (!keyHandler) {
      keyHandler = (e) => {
        if (e.key === 'Escape' && openState) {
          e.preventDefault();
          if (openState.drawOnGlass && openState.drawOnGlass.active) {
            cancelActiveDraw();
            render();
          } else {
            close();
          }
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

    if (opts.drawOnGlass) {
      startDrawOnGlass(opts.drawOnGlass === 'mask' ? 'mask' : 'place');
    }
  }

  function close(opts) {
    cancelActiveDraw();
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

  const modalApi = { open, close, isOpen, resolveSemanticRegion, PILLAR_CHIPS_BY_APP };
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
