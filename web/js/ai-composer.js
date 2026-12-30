/**
 * Sol:OS Offline-First AI Shim Composer, Multi-Turn Refiner, SolShimCodec (solshim/1.0) & SolShimVerifier
 * Compiles & iteratively refines natural-language prompts into schema-valid .solshim v1 artifacts
 * with Tier 0–3 Capability Nutrition Labels, auto-generated liveControls, and locked-knob preservation.
 */
(function () {
  const ALLOWED_URI_SCHEMES = new Set([
    'https', 'todoist', 'zoomus', 'spotify', 'mailto', 'googlecalendar', 'anki'
  ]);

  const SOLOS_GRAYSCALE_TOKENS = new Set([
    '--os-0', '--os-50', '--os-100', '--os-150', '--os-200', '--os-300',
    '--os-400', '--os-800', '--os-900', '--os-1000',
    '#FFFFFF', '#F7F7F7', '#DCD5C9', 'rgba(0,0,0,0.08)', '#F5F5F5',
    '#CCCCCC', '#858585', '#535353', '#343434', '#1A1A1A', '#000000',
    '#CECECE', '#9D9D9E', '#6C6C6D', 'transparent'
  ]);

  const TIER_META = {
    0: { tier: 0, label: 'Tier 0 · Visual Overlay', badge: 'Auto-approved · Read-only visual' },
    1: { tier: 1, label: 'Tier 1 · Hardware Frontlight', badge: 'Device ergonomics · Auto-restores on exit' },
    2: { tier: 2, label: 'Tier 2 · Clipboard / Intent', badge: 'Cross-app bridge · Preview before pin' },
    3: { tier: 3, label: 'Tier 3 · Accessibility / Write', badge: 'Explicit consent · Dry-run staging' }
  };

  function clamp(n, min, max) {
    return Math.max(min, Math.min(max, n));
  }

  function deepClone(obj) {
    return JSON.parse(JSON.stringify(obj));
  }

  function sanitizeId(raw) {
    const s = String(raw || 'ai_shim')
      .toLowerCase()
      .replace(/[^a-z0-9_.-]/g, '_')
      .replace(/^[^a-z]+/, 's_');
    return s.slice(0, 63);
  }

  function normalizeColorToken(hex) {
    if (!hex) return '#FFFFFF';
    const upper = String(hex).trim().toUpperCase();
    if (SOLOS_GRAYSCALE_TOKENS.has(upper)) return upper;
    if (SOLOS_GRAYSCALE_TOKENS.has(hex)) return hex;
    // Coerce any non-calibrated hex (e.g., #FFFBF0) to nearest calibrated Sol:OS gray
    const m = upper.match(/^#([0-9A-F]{6})$/);
    if (!m) return '#FFFFFF';
    const r = parseInt(m[1].slice(0, 2), 16);
    const g = parseInt(m[1].slice(2, 4), 16);
    const b = parseInt(m[1].slice(4, 6), 16);
    const lum = 0.2126 * r + 0.7152 * g + 0.0722 * b;
    if (lum >= 250) return '#FFFFFF';
    if (lum >= 235) return '#F7F7F7';
    if (lum >= 180) return '#CCCCCC';
    if (lum >= 110) return '#858585';
    if (lum >= 65) return '#535353';
    if (lum >= 35) return '#343434';
    if (lum >= 12) return '#1A1A1A';
    return '#000000';
  }

  function buildCapabilities(shim, app) {
    const t = shim.type;
    const cfg = shim.config || {};
    const caps = [];
    const pkgList = app && app.packageName ? [app.packageName] : undefined;

    if (t === 'light_ring') {
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Draws a pure-white (#FFFFFF) touch-passthrough perimeter frame over the active call.'
      });
      if (cfg.boostBrightness !== false) {
        caps.push({
          capability: 'display.brightness_override',
          tier: 1,
          tierLabel: TIER_META[1].label,
          rationale: 'Temporarily boosts LivePaper window luminance with automatic restore on disable.',
          scopeConstraints: { maxBrightnessCap: clamp(Number(cfg.targetBrightness ?? 1.0), 0.1, 1.0) }
        });
      }
      caps.push({
        capability: 'display.frontlight_warmth',
        tier: 1,
        tierLabel: TIER_META[1].label,
        optional: true,
        rationale: 'Sets DC1 amber warmth register (256..511) and restores prior warmth on exit.',
        scopeConstraints: { minAmberRate: 256, maxAmberRate: 511 }
      });
    } else if (t === 'overlay_bar') {
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Displays a compact floating monochrome HUD pill at the top or bottom edge.'
      });
    } else if (t === 'floating_drawer') {
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Opens a slide-over Sol:OS paper sheet for quick notes or templates.'
      });
      caps.push({
        capability: 'storage.local_kv',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Stores local scratchpad entries privately on device.',
        scopeConstraints: { kvNamespace: sanitizeId(cfg.persistKey || 'solos_drawer') }
      });
      if (['quick_task', 'inbox_reply_snippets', 'prompt_templates'].includes(cfg.drawerKind)) {
        caps.push({
          capability: 'clipboard.bridge',
          tier: 2,
          tierLabel: TIER_META[2].label,
          optional: true,
          rationale: 'Bridges captured entries or reply snippets into the target app.'
        });
      }
    } else if (t === 'focus_mask') {
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Draws a monochrome paper mat, veil, or reading ruler over visual clutter.'
      });
    } else if (t === 'ink_checklist_modal') {
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Renders the lined Sol:OS checklist notebook modal above Todoist.'
      });
      caps.push({
        capability: 'stylus.emr_capture',
        tier: 1,
        tierLabel: TIER_META[1].label,
        rationale: 'Captures pressure-sensitive Wacom EMR strokes and sketches.'
      });
      caps.push({
        capability: 'ocr.ink_extract',
        tier: 2,
        tierLabel: TIER_META[2].label,
        rationale: 'Segments handwriting vs. diagrams and extracts digital tasks with proximity-matched PNG crops.',
        scopeConstraints: { ocrMode: 'hybrid_with_consent' }
      });
      caps.push({
        capability: 'network.allowlisted_api',
        tier: 3,
        tierLabel: TIER_META[3].label,
        optional: true,
        rationale: 'Creates confirmed tasks & diagram attachments via pinned Todoist API with dry-run staging.',
        scopeConstraints: { allowedDomains: ['api.todoist.com'] }
      });
    } else if (t === 'automation') {
      caps.push({
        capability: 'notification.filter',
        tier: 2,
        tierLabel: TIER_META[2].label,
        rationale: 'Applies Quiet/DND and session macros with rollback on toggle-off.'
      });
      caps.push({
        capability: 'display.frontlight_warmth',
        tier: 1,
        tierLabel: TIER_META[1].label,
        optional: true,
        rationale: 'Adjusts LivePaper brightness & amber warmth for calm focus.',
        scopeConstraints: { minAmberRate: 256, maxAmberRate: 511 }
      });
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        optional: true,
        rationale: 'Activates companion HUD or paper veil defined by the macro.'
      });
    } else if (t === 'quick_action') {
      if (cfg.actionKind === 'media_control') {
        caps.push({
          capability: 'media.session_control',
          tier: 1,
          tierLabel: TIER_META[1].label,
          rationale: 'Dispatches playback or favorite actions to the active media session.'
        });
      } else {
        caps.push({
          capability: 'intent.launch',
          tier: 2,
          tierLabel: TIER_META[2].label,
          rationale: 'Launches an allowlisted deep-link or system action for the foreground app.',
          scopeConstraints: {
            allowedPackages: pkgList,
            allowedIntentSchemes: ['https', 'todoist', 'zoomus', 'spotify', 'mailto']
          }
        });
      }
    }

    const maxTier = caps.reduce((m, c) => Math.max(m, c.tier), 0);
    return {
      list: caps,
      maxTier,
      maxTierMeta: TIER_META[maxTier] || TIER_META[0],
      requiresConsent: maxTier >= 2
    };
  }

  function buildLiveControls(shim) {
    const t = shim.type;
    const cfg = shim.config || {};
    if (t === 'light_ring') {
      return [
        { paramPath: 'thicknessDp', label: 'Ring Width', controlType: 'slider', min: 16, max: 96, step: 2, unit: 'dp', value: cfg.thicknessDp ?? 44 },
        { paramPath: 'topMultiplier', label: 'Top Fill', controlType: 'slider', min: 0.5, max: 2.0, step: 0.1, unit: '×', value: cfg.edgeMultipliers?.top ?? 1.2 },
        { paramPath: 'innerFeatherDp', label: 'Feather', controlType: 'slider', min: 0, max: 32, step: 2, unit: 'dp', value: cfg.innerFeatherDp ?? cfg.featherDp ?? 8 },
        { paramPath: 'targetBrightness', label: 'Luminance', controlType: 'slider', min: 0.4, max: 1.0, step: 0.05, unit: '%', value: cfg.targetBrightness ?? 1.0 }
      ];
    }
    if (t === 'overlay_bar') {
      return [
        { paramPath: 'durationMinutes', label: 'Duration', controlType: 'slider', min: 3, max: 90, step: 1, unit: 'm', value: cfg.durationMinutes ?? 15 },
        { paramPath: 'position', label: 'Edge Dock', controlType: 'segmented', options: ['top_pill', 'bottom_pill'], value: cfg.position === 'bottom_bar' ? 'bottom_pill' : (cfg.position || 'top_pill') }
      ];
    }
    if (t === 'focus_mask') {
      if (cfg.maskKind === 'reading_ruler') {
        return [
          { paramPath: 'windowHeightDp', label: 'Band Height', controlType: 'slider', min: 48, max: 200, step: 4, unit: 'dp', value: cfg.windowHeightDp ?? 96 },
          { paramPath: 'opacity', label: 'Dim Level', controlType: 'slider', min: 0.15, max: 0.85, step: 0.05, unit: '%', value: cfg.opacity ?? 0.28 }
        ];
      }
      return [
        { paramPath: 'opacity', label: 'Veil Opacity', controlType: 'slider', min: 0.15, max: 0.96, step: 0.05, unit: '%', value: cfg.opacity ?? 0.55 },
        { paramPath: 'maskRegion', label: 'Mask Area', controlType: 'segmented', options: ['full', 'peripheral_edges', 'bottom_half'], value: cfg.maskRegion || 'full' }
      ];
    }
    if (t === 'automation') {
      return [
        { paramPath: 'warmth', label: 'Amber Tone', controlType: 'slider', min: 0, max: 1, step: 0.05, unit: '%', value: 0.85 },
        { paramPath: 'rollbackOnDisable', label: 'Auto-Restore', controlType: 'toggle', value: cfg.rollbackOnDisable !== false }
      ];
    }
    if (t === 'ink_checklist_modal') {
      return [
        { paramPath: 'autoAttachDiagrams', label: 'Auto-Attach Sketches', controlType: 'toggle', value: cfg.autoAttachDiagrams !== false },
        { paramPath: 'enablePressureWidth', label: 'EMR Pressure', controlType: 'toggle', value: cfg.enablePressureWidth !== false }
      ];
    }
    return [
      { paramPath: 'allowDraw', label: 'Stylus Ink Pad', controlType: 'toggle', value: Boolean(cfg.allowDraw) }
    ];
  }

  /**
   * <5ms Deterministic SolShimVerifier
   * Enforces LivePaper grayscale purity, touch-lockout immunity, amber floor >=256, and strict URI scheme allowlist.
   */
  function verifyShim(tile, app) {
    const warnings = [];
    const errors = [];
    const shim = tile && tile.shim ? tile.shim : { type: 'quick_action', config: {} };
    const cfg = shim.config || {};

    // 1. Touch-lockout immunity for Light Ring
    if (shim.type === 'light_ring') {
      shim.touchPassthrough = true;
      cfg.color = normalizeColorToken(cfg.color || '#FFFFFF');
      if (cfg.color !== '#FFFFFF' && cfg.color !== '#F7F7F7') {
        cfg.color = '#FFFFFF';
        warnings.push('Normalized light_ring fill to pure LivePaper #FFFFFF.');
      }
      cfg.thicknessDp = clamp(Number(cfg.thicknessDp) || 36, 16, 96);
      cfg.innerFeatherDp = clamp(Number(cfg.innerFeatherDp ?? cfg.featherDp ?? 8), 0, 48);
      cfg.featherDp = cfg.innerFeatherDp;
      if (cfg.amberRateTarget != null) {
        const clampedAmber = clamp(Math.round(Number(cfg.amberRateTarget)), 256, 511);
        if (clampedAmber !== cfg.amberRateTarget) {
          warnings.push(`Clamped amberRateTarget to DC1 hardware range [256..511].`);
        }
        cfg.amberRateTarget = clampedAmber;
      }
      if (cfg.edgeMultipliers) {
        for (const side of ['top', 'right', 'bottom', 'left']) {
          if (cfg.edgeMultipliers[side] != null) {
            cfg.edgeMultipliers[side] = clamp(Number(cfg.edgeMultipliers[side]), 0, 2.5);
          }
        }
      }
    }

    // 2. ink_checklist_modal must NOT be touchPassthrough
    if (shim.type === 'ink_checklist_modal' && shim.touchPassthrough === true) {
      shim.touchPassthrough = false;
      warnings.push('Enforced touchPassthrough=false for ink_checklist_modal.');
    }

    // 3. Normalize position enum (`bottom_bar` -> `bottom_pill` in solshim, keep runtime compatible)
    if (shim.type === 'overlay_bar' && cfg.position === 'bottom_bar') {
      cfg.position = 'bottom_pill';
    }

    // 4. Normalize focus_mask region & grayscale color
    if (shim.type === 'focus_mask') {
      if (cfg.maskRegion === 'peripheral_vignette' || cfg.maskRegion === 'peripheral_dim') {
        cfg.maskRegion = 'peripheral_edges';
      }
      cfg.color = normalizeColorToken(cfg.color || '#1A1A1A');
      cfg.opacity = clamp(Number(cfg.opacity ?? 0.55), 0.15, 0.98);
    }

    // 5. Strict URI scheme allowlist check
    if (shim.type === 'quick_action' && cfg.intentUri) {
      const m = String(cfg.intentUri).trim().match(/^([a-zA-Z][a-zA-Z0-9+.-]*):/);
      if (m) {
        const scheme = m[1].toLowerCase();
        if (!ALLOWED_URI_SCHEMES.has(scheme)) {
          errors.push(`Blocked unsafe URI scheme "${scheme}:" (allowlist: ${[...ALLOWED_URI_SCHEMES].join(', ')})`);
          cfg.intentUri = '';
        }
      }
    }

    return {
      ok: errors.length === 0,
      errors,
      warnings,
      checkedAtMs: Date.now()
    };
  }

  /**
   * SolShimCodec: Emits 100% schema-valid `solshim/1.0` JSON matching `spec/solshim-v1.schema.json`.
   */
  function toSolShimV1(tile, app, meta) {
    const shim = tile.shim || { type: 'quick_action', config: {} };
    const cfg = shim.config || {};
    const capsInfo = buildCapabilities(shim, app);
    const liveControls = buildLiveControls(shim);
    // Strip `.value` when serializing into solshim/1.0 ($defs/LiveControl forbids `value`)
    const cleanControls = liveControls.map((ctrl) => {
      const copy = Object.assign({}, ctrl);
      delete copy.value;
      return copy;
    });
    const nowIso = new Date().toISOString();

    const validDrawerKinds = new Set([
      'meeting_notes', 'quick_task', 'quick_reply', 'quote_clipper',
      'prompt_library', 'prompt_templates', 'agenda_peek',
      'anki_cloze_builder', 'card_scratchpad', 'scratchpad'
    ]);

    let uiObj;
    if (shim.type === 'light_ring') {
      uiObj = {
        primitive: 'light_ring',
        touchPassthrough: true,
        thicknessDp: clamp(Number(cfg.thicknessDp) || 36, 12, 120),
        minThicknessDp: cfg.minThicknessDp ?? 16,
        maxThicknessDp: cfg.maxThicknessDp ?? 96,
        edgeMultipliers: cfg.edgeMultipliers || { top: 1.2, right: 1.0, bottom: 0.35, left: 1.0 },
        innerCornerRadiusDp: cfg.innerCornerRadiusDp ?? 24,
        innerFeatherDp: cfg.innerFeatherDp ?? cfg.featherDp ?? 8,
        archCutoutDp: cfg.archCutoutDp ?? 64,
        fillToken: '#FFFFFF',
        innerStrokeToken: '--os-100',
        opacity: clamp(Number(cfg.opacity ?? 1.0), 0.2, 1.0),
        opticalRampMs: 300,
        frontlight: {
          boostBrightness: cfg.boostBrightness !== false,
          targetBrightness: clamp(Number(cfg.targetBrightness ?? 1.0), 0.1, 1.0),
          preferPaperWhiteFrontlight: cfg.preferPaperWhiteFrontlight !== false,
          amberRateTarget: clamp(Math.round(Number(cfg.amberRateTarget ?? 256)), 256, 511)
        },
        liveControls: cleanControls
      };
    } else if (shim.type === 'overlay_bar') {
      uiObj = {
        primitive: 'overlay_bar',
        position: cfg.position === 'bottom_bar' ? 'bottom_pill' : (cfg.position || 'top_pill'),
        mode: cfg.mode || 'pomodoro',
        durationMinutes: cfg.durationMinutes ?? 15,
        labelPrefix: (cfg.labelPrefix || tile.label || 'Timer').slice(0, 36),
        showControls: cfg.showControls !== false,
        touchPassthroughOutside: true,
        liveControls: cleanControls
      };
    } else if (shim.type === 'floating_drawer') {
      const dk = validDrawerKinds.has(cfg.drawerKind) ? cfg.drawerKind : 'meeting_notes';
      uiObj = {
        primitive: 'floating_drawer',
        drawerKind: dk,
        title: (cfg.title || tile.label || 'Notes').slice(0, 48),
        placeholder: (cfg.placeholder || 'Capture notes...').slice(0, 120),
        presets: Array.isArray(cfg.presets) ? cfg.presets.slice(0, 6) : [],
        persistKey: sanitizeId(cfg.persistKey || tile.id).slice(0, 47),
        allowStylusInk: Boolean(cfg.allowDraw || cfg.allowStylusInk),
        liveControls: cleanControls
      };
    } else if (shim.type === 'focus_mask') {
      const mr = cfg.maskRegion === 'peripheral_vignette' ? 'peripheral_edges' : (cfg.maskRegion || 'full');
      uiObj = {
        primitive: 'focus_mask',
        touchPassthrough: cfg.touchPassthrough !== false,
        maskKind: cfg.maskKind || 'dim_veil',
        maskRegion: mr,
        fillToken: normalizeColorToken(cfg.color || '#1A1A1A'),
        opacity: clamp(Number(cfg.opacity ?? 0.55), 0.05, 1.0),
        windowHeightDp: clamp(Math.round(Number(cfg.windowHeightDp ?? 96)), 40, 480),
        draggable: Boolean(cfg.draggable),
        liveControls: cleanControls
      };
      if (mr === 'custom_rect') {
        uiObj.boundsDp = cfg.boundsDp || { chromeAnchor: 'bottom_right_pip' };
      }
    } else if (shim.type === 'ink_checklist_modal') {
      uiObj = {
        primitive: 'ink_checklist_modal',
        touchPassthrough: false,
        title: (cfg.title || 'Todoist Ink Checklist').slice(0, 48),
        paperStyle: {
          ruling: 'lined_checklist',
          lineSpacingDp: clamp(Math.round(Number(cfg.lineSpacingDp ?? 44)), 24, 64)
        },
        stylus: {
          palmRejection: true,
          pressureSensitive: cfg.enablePressureWidth !== false,
          eraserToolSupport: true
        },
        pipeline: {
          classifyStrokes: {
            textVsDiagram: true,
            allowManualLassoOverride: true
          },
          ocrBackend: 'gemini_vision_hybrid',
          spatialDiagramAttachment: {
            enabled: cfg.autoAttachDiagrams !== false,
            distanceMetric: 'bbox_euclidean_weighted_y',
            cropFormat: 'png_grayscale_8bit',
            cropPaddingDp: 16
          }
        },
        dispatch: {
          targetAdapter: 'todoist_api_v1',
          fallbackMode: 'local_outbox_and_share',
          persistOutboxKey: sanitizeId(cfg.persistKey || 'todoist_ink_outbox').slice(0, 47)
        },
        liveControls: cleanControls
      };
    } else if (shim.type === 'quick_action') {
      const akMap = {
        android_intent: 'android_intent',
        voice_capture: 'voice_capture',
        media_control: 'media_action',
        media_action: 'media_action',
        timestamp_bookmark: 'timestamp_bookmark',
        clipboard_capture: 'clipboard_capture'
      };
      uiObj = {
        primitive: 'quick_action',
        actionKind: akMap[cfg.actionKind] || 'android_intent',
        feedbackToast: (cfg.feedbackToast || tile.label || 'Action executed').slice(0, 120),
        liveControls: cleanControls
      };
      if (cfg.intentAction) uiObj.intentAction = String(cfg.intentAction).slice(0, 96);
      if (cfg.intentUri) uiObj.intentUri = String(cfg.intentUri).slice(0, 256);
    } else {
      const safeSteps = Array.isArray(cfg.steps) && cfg.steps.length
        ? cfg.steps.map((st) => ({
            op: st.op === 'set_media_volume' ? 'volume_fade' : st.op,
            params: st.params || {}
          }))
        : [{ op: 'toast', params: { message: cfg.feedbackToast || tile.label } }];
      uiObj = {
        primitive: 'action_macro',
        summaryBadge: (cfg.summaryBadge || tile.label || 'AI Macro').slice(0, 24),
        rollbackOnDisable: cfg.rollbackOnDisable !== false,
        steps: safeSteps,
        liveControls: cleanControls
      };
    }

    return {
      schemaVersion: 'solshim/1.0',
      metadata: {
        id: sanitizeId(tile.id),
        name: (tile.label || 'Custom Shim').slice(0, 64),
        shortLabel: (tile.label || 'AI Shim').slice(0, 18),
        subtitle: (tile.subtitle || 'Custom').slice(0, 28),
        description: (tile.description || '').slice(0, 280),
        icon: sanitizeId(tile.icon || 'sparkles').slice(0, 31),
        version: (meta && meta.version) || '1.0.0',
        provenance: 'ai_synthesized',
        featured: Boolean(tile.featured),
        author: {
          kind: 'user_ai',
          synthesizerModel: 'solos-offline-composer-v2',
          originalPrompt: ((meta && meta.originalPrompt) || tile.prompt || '').slice(0, 500),
          refinementHistory: ((meta && meta.refinementHistory) || []).slice(0, 16),
          createdAt: (meta && meta.createdAt) || nowIso,
          updatedAt: nowIso
        }
      },
      target: {
        matchMode: app && app.packageName ? 'exact' : 'any',
        appId: app ? app.id : 'zoom',
        packages: app && app.packageName ? [app.packageName] : undefined
      },
      lifecycle: {
        toggleable: tile.toggleable !== false,
        defaultActive: false,
        scope: tile.toggleable === false ? 'one_shot' : 'app_session',
        triggers: [{ kind: 'manual_qs_tap' }],
        keepAliveOnShadeOpen: true
      },
      capabilities: capsInfo.list.map((c) => {
        const out = { capability: c.capability, tier: c.tier, rationale: c.rationale };
        if (c.optional) out.optional = true;
        if (c.scopeConstraints) out.scopeConstraints = c.scopeConstraints;
        return out;
      }),
      appearance: {
        displayProfile: 'dc1_livepaper_grayscale',
        forbidEpdWorkarounds: true,
        tokens: {
          surface: '--os-0',
          ink: '--os-900',
          secondaryInk: '--os-400',
          border: '--os-100',
          accentFill: '--os-900'
        },
        contrastMinRatio: 7.0,
        honorDarkModeInversion: shim.type !== 'light_ring',
        motion: {
          targetRefreshHz: 120,
          enterDurationMs: shim.type === 'light_ring' ? 300 : 140,
          easing: 'solos_soft'
        }
      },
      ui: uiObj,
      teardown: {
        restoreDisplayBrightness: shim.type === 'light_ring' || shim.type === 'automation',
        restoreAmberWarmth: shim.type === 'light_ring' || shim.type === 'automation',
        restoreSystemSettings: shim.type === 'automation' ? ['quiet'] : [],
        dismissOverlaysOnExit: true,
        onProcessDeathRestore: true,
        onAppBackgroundAction: 'restore_and_pause'
      }
    };
  }

  function deriveShortLabel(prompt, recipe, appName, extracted) {
    const clean = prompt.trim();
    const lower = clean.toLowerCase();

    if (recipe.id === 'recipe_light_ring') {
      if (lower.includes('warm') || lower.includes('amber')) return 'Warm Light Ring';
      if (lower.includes('softbox')) return 'Studio Softbox';
      if (lower.includes('rachel')) return 'Rachel Light Ring';
      if (extracted.thicknessDp && extracted.thicknessDp >= 56) return 'Wide Light Ring';
      return 'Custom Light Ring';
    }
    if (recipe.id === 'recipe_pomodoro_pill') {
      const m = extracted.durationMinutes || 25;
      if (lower.includes('coach') || lower.includes('rachel')) return `${m}m Coach Bar`;
      if (lower.includes('sleep') || lower.includes('bed')) return `${m}m Sleep Fade`;
      if (lower.includes('sprint')) return `${m}m Sprint`;
      return `${m}m Focus Bar`;
    }
    if (recipe.id === 'recipe_reading_pacer') {
      const wpm = extracted.targetWpm;
      return wpm ? `Pacer ${wpm} WPM` : 'Custom Pacer';
    }
    if (recipe.id === 'recipe_floating_scratchpad') {
      if (lower.includes('rachel')) return "Rachel's Notes";
      if (lower.includes('action')) return 'Action Pad';
      if (lower.includes('prompt')) return 'Prompt Pad';
      if (lower.includes('quote') || lower.includes('highlight')) return 'Quote Clipper';
      if (lower.includes('anki') || lower.includes('card')) return 'Card Scratchpad';
      if (lower.includes('todo') || lower.includes('task')) return 'Task Capture';
      return `${appName} Pad`;
    }
    if (recipe.id === 'recipe_reading_ruler') return 'Reading Ruler';
    if (recipe.id === 'recipe_screen_dimmer_mask') {
      if (lower.includes('edge') || lower.includes('periph')) return 'Edge Dimmer';
      if (lower.includes('privacy') || lower.includes('hide')) return 'Privacy Veil';
      return 'Focus Veil';
    }
    if (recipe.id === 'recipe_voice_capture') return `${appName} Voice`;
    if (recipe.id === 'recipe_ink_checklist_modal') return 'Ink Checklist';
    if (recipe.id === 'recipe_night_focus_automation') {
      return lower.includes('night') || lower.includes('amber') ? 'Night Mode' : 'Calm Macro';
    }
    const words = clean
      .replace(/[^a-zA-Z0-9\s-]/g, '')
      .split(/\s+/)
      .filter((w) => w.length > 2 && !/^(add|make|create|build|for|the|with|and|into|from|that|this)$/i.test(w));
    if (words.length >= 2) {
      return (words[0][0].toUpperCase() + words[0].slice(1) + ' ' + words[1][0].toUpperCase() + words[1].slice(1)).slice(0, 18);
    }
    return recipe.defaultLabel || 'AI Shim';
  }

  function scoreRecipe(promptLower, recipe) {
    let score = 0;
    for (const kw of recipe.keywords || []) {
      const k = kw.toLowerCase();
      if (promptLower.includes(k)) score += k.includes(' ') ? 5 : 3;
    }
    if (recipe.id === 'recipe_light_ring' && /(light\s*ring|ring\s*light|softbox|border\s*light|illuminate|face|dp\s*border|white\s*border|thick.*ring)/i.test(promptLower)) {
      score += 8;
    }
    if (recipe.id === 'recipe_reading_ruler' && /(ruler|line\s*focus|reading\s*guide|track\s*lines)/i.test(promptLower)) {
      score += 8;
    }
    if (recipe.id === 'recipe_reading_pacer' && /(wpm|words\s*per\s*minute|sec\/card|pacer)/i.test(promptLower)) {
      score += 7;
    }
    if (recipe.id === 'recipe_floating_scratchpad' && /(scratchpad|drawer|pad|notes|action\s*items|takeaways|snippet|capture)/i.test(promptLower)) {
      score += 5;
    }
    if (recipe.id === 'recipe_ink_checklist_modal' && /(stylus|handwrit|ink\s*check|wacom|ocr|diagram)/i.test(promptLower)) {
      score += 9;
    }
    if (recipe.id === 'recipe_voice_capture' && /\b(voice|speak|dictat\w*|mic)\b/i.test(promptLower)) {
      score += 9;
    }
    if (recipe.id === 'recipe_screen_dimmer_mask' && /(paper\s*mat|cover\s*self|hide\s*self|hide\s*sidebar|cover\s*feed)/i.test(promptLower)) {
      score += 9;
    }
    return score;
  }

  function computeSubtitle(tile) {
    const shim = tile.shim || {};
    const cfg = shim.config || {};
    if (shim.type === 'light_ring') {
      const tone = (cfg.amberRateTarget || 256) > 300 ? 'Warm' : 'Pure white';
      const topTag = cfg.edgeMultipliers && cfg.edgeMultipliers.top >= 1.4 ? ' · Top+' : '';
      return `${cfg.thicknessDp || 36}dp · ${tone}${topTag}`;
    }
    if (shim.type === 'overlay_bar') {
      const posTag = (cfg.position === 'bottom_pill' || cfg.position === 'bottom_bar') ? ' · Bottom' : '';
      if (cfg.targetWpm) return `${cfg.targetWpm} WPM · ${cfg.durationMinutes || 20}m`;
      return `${cfg.durationMinutes || 15}m${posTag}`;
    }
    if (shim.type === 'focus_mask') {
      if (cfg.maskKind === 'reading_ruler') return `${cfg.windowHeightDp || 96}dp ruler`;
      const pct = Math.round((cfg.opacity ?? 0.55) * 100);
      return cfg.maskRegion === 'peripheral_edges' ? `Edges · ${pct}%` : `Veil · ${pct}%`;
    }
    if (shim.type === 'ink_checklist_modal') return 'Stylus → OCR';
    if (shim.type === 'floating_drawer') return 'AI slide-over';
    if (shim.type === 'automation') return cfg.summaryBadge || 'AI Macro';
    return '1-tap action';
  }

  function synthesize(prompt, appId, catalog) {
    const cleanPrompt = (prompt || '').trim() || 'Add a 48dp light ring for night calls';
    const promptLower = cleanPrompt.toLowerCase();
    const apps = (catalog && catalog.apps) || {};
    const app = apps[appId] || apps.zoom || { id: appId || 'zoom', name: 'Zoom', packageName: 'us.zoom.videomeetings' };
    const recipes = (catalog && catalog.aiRecipes) ? [...catalog.aiRecipes] : [];

    if (!recipes.some((r) => r.id === 'recipe_ink_checklist_modal')) {
      recipes.push({
        id: 'recipe_ink_checklist_modal',
        name: 'Stylus Ink Checklist & Diagram OCR Modal',
        keywords: ['stylus', 'handwrit', 'ink', 'sketch', 'diagram', 'notebook', 'ocr', 'draw', 'wacom', 'emr'],
        defaultLabel: 'Ink Checklist',
        icon: 'stylus',
        extractParams: {},
        template: {
          toggleable: true,
          defaultActive: false,
          shim: {
            type: 'ink_checklist_modal',
            androidSurface: 'overlay_sheet',
            touchPassthrough: false,
            config: {
              title: 'Sol:OS Ink Checklist',
              paperStyle: 'lined_checklist',
              enablePressureWidth: true,
              autoAttachDiagrams: true,
              ocrMode: 'hybrid'
            }
          }
        }
      });
    }

    let best = recipes[0];
    let bestScore = -1;
    for (const r of recipes) {
      const s = scoreRecipe(promptLower, r);
      if (s > bestScore) {
        bestScore = s;
        best = r;
      }
    }

    const template = deepClone(best.template);
    const shim = template.shim;
    const cfg = shim.config || {};
    const extracted = {};

    const ep = best.extractParams || {};
    for (const [paramKey, rule] of Object.entries(ep)) {
      if (rule.regex) {
        const m = cleanPrompt.match(new RegExp(rule.regex, 'i'));
        if (m && m[1]) {
          extracted[paramKey] = clamp(parseInt(m[1], 10), rule.min ?? 1, rule.max ?? 999);
        } else if (typeof rule.default !== 'undefined') {
          extracted[paramKey] = rule.default;
        }
      } else if (rule.keywords) {
        extracted[paramKey] = rule.keywords.some((k) => promptLower.includes(k.toLowerCase()));
      }
    }

    if (shim.type === 'light_ring') {
      let thickness = extracted.thicknessDp || cfg.thicknessDp || 44;
      if (/\b(thicker|wide|extra\s*wide|thick|studio)\b/i.test(promptLower) && !cleanPrompt.match(/\d{2,3}\s*(?:dp|px)/i)) {
        thickness = 60;
      } else if (/\b(thin|slim|subtle)\b/i.test(promptLower) && !cleanPrompt.match(/\d{2,3}\s*(?:dp|px)/i)) {
        thickness = 22;
      }
      cfg.thicknessDp = clamp(thickness, 16, 96);
      cfg.innerFeatherDp = /\b(soft|feather|diffus)/i.test(promptLower) ? 18 : 8;
      cfg.featherDp = cfg.innerFeatherDp;
      cfg.archCutoutDp = app.id === 'zoom' ? 68 : 0;
      cfg.edgeMultipliers = {
        top: /\btop\b/i.test(promptLower) ? 1.5 : 1.2,
        right: 1.0,
        bottom: app.id === 'zoom' ? 0.25 : 1.0,
        left: 1.0
      };
      // Distinguish "warm/amber" from "soft" (soft controls feathering, NOT amber!)
      const wantsWarm = /\b(warm|amber|candle)\b/i.test(promptLower);
      cfg.amberRateTarget = wantsWarm ? 380 : 256;
      cfg.preferPaperWhiteFrontlight = !wantsWarm;
      cfg.color = '#FFFFFF';
    } else if (shim.type === 'overlay_bar') {
      const mins = extracted.durationMinutes || cfg.durationMinutes || 15;
      cfg.durationMinutes = mins;
      if (extracted.targetWpm) {
        cfg.targetWpm = extracted.targetWpm;
        cfg.labelPrefix = `Pacer · ${extracted.targetWpm} WPM`;
      } else {
        cfg.labelPrefix = (promptLower.includes('coach') || promptLower.includes('rachel'))
          ? 'Coaching Pace'
          : promptLower.includes('sleep')
            ? 'Sleep Fade'
            : `${app.name} Timer`;
        if (promptLower.includes('bottom')) cfg.position = 'bottom_pill';
      }
    } else if (shim.type === 'floating_drawer') {
      const isRachel = promptLower.includes('rachel');
      const isTodo = app.id === 'todoist' || promptLower.includes('task') || promptLower.includes('action');
      cfg.title = isRachel ? "Rachel's Action Items" : isTodo ? `${app.name} Quick Capture` : `${app.name} AI Scratchpad`;
      cfg.drawerKind = isTodo ? 'quick_task' : 'meeting_notes';
      cfg.persistKey = `ai_drawer_${app.id}_${Date.now().toString(36).slice(-4)}`;
      if (isRachel) {
        cfg.presets = ['[Action] Follow up w/ Rachel: ', '[Commitment] Next week goal: ', '[Reflection] Key insight: '];
      }
    } else if (shim.type === 'focus_mask') {
      if (cfg.maskKind === 'reading_ruler') {
        cfg.windowHeightDp = extracted.windowHeightDp || 96;
      } else if (/(paper\s*mat|cover\s*self|hide\s*self|cover\s*feed|hide\s*sidebar)/i.test(promptLower)) {
        cfg.maskKind = 'paper_mat';
        cfg.color = '#FFFFFF';
        cfg.opacity = 1.0;
        cfg.maskRegion = /self/i.test(promptLower) ? 'bottom_right_pip' : (/sidebar|toolbar|chrome/i.test(promptLower) ? 'top_and_bottom_chrome' : 'bottom_half');
        cfg.headline = /self/i.test(promptLower) ? 'Self-View Covered' : 'Paper Mat Active';
      } else {
        const pct = extracted.opacityPercent || 50;
        cfg.opacity = clamp(pct / 100, 0.15, 0.96);
        if (/\b(edge|periph|margin)\b/i.test(promptLower)) {
          cfg.maskRegion = 'peripheral_edges';
          cfg.headline = '';
        }
      }
    } else if (shim.type === 'automation') {
      const mins = extracted.durationMinutes || 25;
      cfg.summaryBadge = `AI Macro · ${mins}m`;
      if (Array.isArray(cfg.steps)) {
        cfg.steps.forEach((step) => {
          if (step.op === 'activate_shim' && step.params?.config?.durationMinutes) {
            step.params.config.durationMinutes = mins;
          }
        });
      }
    } else if (shim.type === 'quick_action') {
      cfg.feedbackToast = `${app.name}: ${cleanPrompt.slice(0, 48)}`;
    } else if (shim.type === 'ink_checklist_modal') {
      cfg.title = `${app.name} Ink Checklist`;
    }

    const label = deriveShortLabel(cleanPrompt, best, app.name, extracted);
    const id = sanitizeId(`ai_${app.id}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 5)}`);

    const tile = {
      id,
      label,
      subtitle: '',
      icon: best.icon || 'sparkles',
      description: `Synthesized from: "${cleanPrompt}"`,
      toggleable: template.toggleable !== false,
      defaultActive: false,
      source: 'ai',
      prompt: cleanPrompt,
      shim
    };
    tile.subtitle = computeSubtitle(tile);

    const verification = verifyShim(tile, app);
    const capsInfo = buildCapabilities(shim, app);
    const liveControls = buildLiveControls(shim);
    const createdAt = new Date().toISOString();
    const solshim = toSolShimV1(tile, app, {
      version: '1.0.0',
      originalPrompt: cleanPrompt,
      refinementHistory: [],
      createdAt
    });

    const draft = {
      tile,
      solshim,
      matchedRecipe: best.name,
      capabilities: capsInfo.list,
      capabilitySummary: capsInfo,
      liveControls,
      verification,
      revision: 1,
      diffSummary: `Initial v1 · ${label} (${tile.subtitle})`,
      lockedParams: [],
      appId: app.id,
      originalPrompt: cleanPrompt,
      refinementHistory: [],
      createdAt,
      summary: `${label} (${shim.type.replace('_', ' ')}) for ${app.name} — ${tile.subtitle}`
    };
    draft.history = [deepClone({ revision: 1, tile, solshim, liveControls, diffSummary: draft.diffSummary })];
    return draft;
  }

  /**
   * Stateful Multi-Turn Conversational Refinement (`refine`)
   * Updates ONLY targeted fields of `baseDraft`, preserves `lockedParams` touched by human knobs,
   * and appends to the revision history stack for instant <16ms v1↔v2 Hold-to-Compare & Undo!
   */
  function refine(baseDraft, deltaPrompt, lockedParamsInput, catalog) {
    if (!baseDraft || !baseDraft.tile) {
      return synthesize(deltaPrompt, baseDraft?.appId || 'zoom', catalog);
    }
    const cleanDelta = (deltaPrompt || '').trim();
    if (!cleanDelta) return baseDraft;

    const lower = cleanDelta.toLowerCase();
    const locked = new Set(Array.isArray(lockedParamsInput) ? lockedParamsInput : (lockedParamsInput instanceof Set ? [...lockedParamsInput] : (baseDraft.lockedParams || [])));
    const apps = (catalog && catalog.apps) || {};
    const app = apps[baseDraft.appId] || apps.zoom || { id: baseDraft.appId || 'zoom', name: 'Zoom', packageName: 'us.zoom.videomeetings' };

    const nextTile = deepClone(baseDraft.tile);
    const shim = nextTile.shim;
    const cfg = shim.config || {};
    const changes = [];
    const keptLocked = [];

    const trySet = (key, applyFn, desc) => {
      if (locked.has(key)) {
        keptLocked.push(key);
        return false;
      }
      applyFn();
      changes.push(desc);
      return true;
    };

    if (shim.type === 'light_ring') {
      const dpMatch = cleanDelta.match(/(\d{2,3})\s*(?:dp|px)/i);
      if (/\btop\b/i.test(lower) && /\b(thick\w*|wid\w*|more|heav\w*|boost|big\w*)\b/i.test(lower)) {
        trySet('topMultiplier', () => {
          cfg.edgeMultipliers = Object.assign({ top: 1.2, right: 1.0, bottom: 0.25, left: 1.0 }, cfg.edgeMultipliers || {});
          cfg.edgeMultipliers.top = clamp(Number((cfg.edgeMultipliers.top + 0.4).toFixed(2)), 0.5, 2.2);
        }, `top ×${clamp((cfg.edgeMultipliers?.top ?? 1.2) + 0.4, 0.5, 2.2).toFixed(1)}`);
      } else if (dpMatch) {
        const val = clamp(parseInt(dpMatch[1], 10), 16, 96);
        trySet('thicknessDp', () => { cfg.thicknessDp = val; }, `width ${val}dp`);
      } else if (/\b(thicker|wider|bigger|more light|heavier)\b/i.test(lower)) {
        const val = clamp((cfg.thicknessDp || 36) + 14, 16, 96);
        trySet('thicknessDp', () => { cfg.thicknessDp = val; }, `width → ${val}dp`);
      } else if (/\b(thinner|slimmer|narrower|smaller)\b/i.test(lower)) {
        const val = clamp((cfg.thicknessDp || 36) - 12, 16, 96);
        trySet('thicknessDp', () => { cfg.thicknessDp = val; }, `width → ${val}dp`);
      }

      if (/\b(soft|softer|feather|diffus|gentle)\b/i.test(lower)) {
        const f = clamp((cfg.innerFeatherDp ?? cfg.featherDp ?? 8) + 10, 0, 36);
        trySet('innerFeatherDp', () => { cfg.innerFeatherDp = f; cfg.featherDp = f; }, `feather → ${f}dp`);
      } else if (/\b(crisp|sharp|hard edge)\b/i.test(lower)) {
        trySet('innerFeatherDp', () => { cfg.innerFeatherDp = 0; cfg.featherDp = 0; }, 'feather → 0dp (crisp)');
      }

      if (/\b(warm|warmer|amber|candle)\b/i.test(lower)) {
        trySet('amberRateTarget', () => {
          cfg.amberRateTarget = clamp((cfg.amberRateTarget || 256) + 90, 256, 511);
          cfg.preferPaperWhiteFrontlight = false;
        }, `warmth → ${clamp((cfg.amberRateTarget || 256) + 90, 256, 511)}`);
      } else if (/\b(white|cooler|paper white|pure white)\b/i.test(lower)) {
        trySet('amberRateTarget', () => {
          cfg.amberRateTarget = 256;
          cfg.preferPaperWhiteFrontlight = true;
        }, 'pure paper-white (256)');
      }

      if (/\b(arch|cutout|unblock|controls|buttons)\b/i.test(lower)) {
        trySet('archCutoutDp', () => {
          cfg.archCutoutDp = 72;
          cfg.edgeMultipliers = Object.assign({ top: 1.3, right: 1.0, bottom: 0.2, left: 1.0 }, cfg.edgeMultipliers || {});
          cfg.edgeMultipliers.bottom = 0.2;
        }, 'bottom control cutout ON');
      }

      const pctMatch = cleanDelta.match(/(\d{2,3})\s*%/);
      if (pctMatch) {
        const b = clamp(parseInt(pctMatch[1], 10) / 100, 0.35, 1.0);
        trySet('targetBrightness', () => { cfg.targetBrightness = b; }, `luminance → ${Math.round(b * 100)}%`);
      } else if (/\b(dimmer|less bright)\b/i.test(lower)) {
        const b = clamp(Number(((cfg.targetBrightness ?? 1.0) - 0.15).toFixed(2)), 0.4, 1.0);
        trySet('targetBrightness', () => { cfg.targetBrightness = b; }, `luminance → ${Math.round(b * 100)}%`);
      } else if (/\b(brighter|max)\b/i.test(lower)) {
        trySet('targetBrightness', () => { cfg.targetBrightness = 1.0; }, 'luminance → 100%');
      }
    } else if (shim.type === 'overlay_bar') {
      if (/\b(bottom|lower|down)\b/i.test(lower)) {
        trySet('position', () => { cfg.position = 'bottom_pill'; }, 'docked to bottom');
      } else if (/\b(top|upper|up)\b/i.test(lower)) {
        trySet('position', () => { cfg.position = 'top_pill'; }, 'docked to top');
      }
      const mMatch = cleanDelta.match(/(\d{1,3})\s*(?:m|min|minute)/i);
      if (mMatch) {
        const m = clamp(parseInt(mMatch[1], 10), 1, 180);
        trySet('durationMinutes', () => { cfg.durationMinutes = m; }, `duration → ${m}m`);
      } else if (/\b(longer|add|more)\b/i.test(lower)) {
        const m = clamp((cfg.durationMinutes || 15) + 5, 1, 180);
        trySet('durationMinutes', () => { cfg.durationMinutes = m; }, `duration → ${m}m`);
      } else if (/\b(shorter|less|faster)\b/i.test(lower)) {
        const m = clamp((cfg.durationMinutes || 15) - 5, 1, 180);
        trySet('durationMinutes', () => { cfg.durationMinutes = m; }, `duration → ${m}m`);
      }
    } else if (shim.type === 'focus_mask') {
      const pctMatch = cleanDelta.match(/(\d{1,3})\s*%/);
      if (pctMatch) {
        const o = clamp(parseInt(pctMatch[1], 10) / 100, 0.15, 0.96);
        trySet('opacity', () => { cfg.opacity = o; }, `opacity → ${Math.round(o * 100)}%`);
      } else if (/\b(darker|stronger|more dim|heavier)\b/i.test(lower)) {
        const o = clamp(Number(((cfg.opacity ?? 0.5) + 0.15).toFixed(2)), 0.15, 0.96);
        trySet('opacity', () => { cfg.opacity = o; }, `opacity → ${Math.round(o * 100)}%`);
      } else if (/\b(lighter|softer|subtler|less)\b/i.test(lower)) {
        const o = clamp(Number(((cfg.opacity ?? 0.5) - 0.15).toFixed(2)), 0.15, 0.96);
        trySet('opacity', () => { cfg.opacity = o; }, `opacity → ${Math.round(o * 100)}%`);
      }
      if (/\b(edge|periph|margin)\b/i.test(lower)) {
        trySet('maskRegion', () => { cfg.maskRegion = 'peripheral_edges'; }, 'region → peripheral edges');
      } else if (/\b(bottom|lower)\b/i.test(lower)) {
        trySet('maskRegion', () => { cfg.maskRegion = 'bottom_half'; }, 'region → bottom half');
      }
      const dpMatch = cleanDelta.match(/(\d{2,3})\s*(?:dp|px)/i);
      if (dpMatch && cfg.maskKind === 'reading_ruler') {
        const h = clamp(parseInt(dpMatch[1], 10), 48, 220);
        trySet('windowHeightDp', () => { cfg.windowHeightDp = h; }, `band → ${h}dp`);
      }
    } else if (shim.type === 'floating_drawer') {
      if (/\b(draw|sketch|stylus|ink|handwrit)\b/i.test(lower)) {
        trySet('allowDraw', () => { cfg.allowDraw = true; }, 'enabled stylus sketch canvas');
      }
      if (/\b(rachel|coach)\b/i.test(lower)) {
        cfg.title = "Rachel's Session Notes";
        changes.push('renamed for Rachel');
      }
    }

    // Additive composition ("also add a 10m timer", "plus quiet DND") -> promotes to composable multi-step automation!
    const wantsAdditive = /\b(also|plus|and\s+add|with\s+a?)\b/i.test(lower) && /\b(timer|countdown|min|minute|dnd|quiet|paper\s*mat|cover\s*self)\b/i.test(lower);
    if (wantsAdditive) {
      const baseSteps = shim.type === 'automation' && Array.isArray(cfg.steps)
        ? deepClone(cfg.steps)
        : [{ op: 'activate_shim', params: { shimType: shim.type, config: deepClone(cfg) } }];
      const minMatch = cleanDelta.match(/(\d{1,3})\s*(?:m|min|minute)/i);
      if (/\b(timer|countdown|bar|pill|min|minute)\b/i.test(lower)) {
        const mins = clamp(minMatch ? parseInt(minMatch[1], 10) : 10, 1, 180);
        baseSteps.push({
          op: 'activate_shim',
          params: {
            shimType: 'overlay_bar',
            config: { position: /\bbottom\b/i.test(lower) ? 'bottom_pill' : 'top_pill', mode: 'pomodoro', durationMinutes: mins, labelPrefix: `${mins}m Timer`, showControls: true }
          }
        });
        changes.push(`+ ${mins}m timer bar`);
      }
      if (/\b(dnd|quiet|silence)\b/i.test(lower)) {
        baseSteps.push({ op: 'set_system_setting', params: { key: 'quiet', value: true } });
        changes.push('+ Quiet DND');
      }
      if (/(paper\s*mat|cover\s*self|hide\s*self)/i.test(lower)) {
        baseSteps.push({
          op: 'activate_shim',
          params: {
            shimType: 'focus_mask',
            config: { maskKind: 'paper_mat', color: '#FFFFFF', opacity: 1.0, maskRegion: /self/i.test(lower) ? 'bottom_right_pip' : 'bottom_half', headline: 'Paper Mat', touchPassthrough: true }
          }
        });
        changes.push('+ Paper Mat');
      }
      nextTile.shim = {
        type: 'automation',
        androidSurface: 'service_macro',
        touchPassthrough: true,
        config: {
          summaryBadge: `${nextTile.label.slice(0, 14)} +`,
          rollbackOnDisable: true,
          steps: baseSteps
        }
      };
    }

    // Subtractive paper mat refinement on focus_mask
    if (nextTile.shim.type === 'focus_mask' && /(paper\s*mat|cover\s*self|hide\s*self)/i.test(lower)) {
      const mCfg = nextTile.shim.config;
      mCfg.maskKind = 'paper_mat';
      mCfg.color = '#FFFFFF';
      mCfg.opacity = 1.0;
      if (/self/i.test(lower)) mCfg.maskRegion = 'bottom_right_pip';
      changes.push('Paper Mat (#FFFFFF)');
    }

    // Fallback when user requested a gentle tweak we didn't explicitly regex-match
    if (changes.length === 0 && keptLocked.length === 0) {
      nextTile.description = `${nextTile.description} · Refined: "${cleanDelta}"`;
      changes.push(`applied note "${cleanDelta.slice(0, 32)}"`);
    }

    nextTile.subtitle = computeSubtitle(nextTile);
    const verification = verifyShim(nextTile, app);
    const capsInfo = buildCapabilities(shim, app);
    const liveControls = buildLiveControls(shim);
    const nextRev = (baseDraft.revision || 1) + 1;
    const refHistory = [...(baseDraft.refinementHistory || []), cleanDelta];
    const solshim = toSolShimV1(nextTile, app, {
      version: `1.${nextRev - 1}.0`,
      originalPrompt: baseDraft.originalPrompt || nextTile.prompt,
      refinementHistory: refHistory,
      createdAt: baseDraft.createdAt
    });

    const diffParts = [];
    if (changes.length) diffParts.push(changes.join(' · '));
    if (keptLocked.length) diffParts.push(`🔒 kept ${keptLocked.join(', ')}`);
    const diffSummary = `v${nextRev}: ${diffParts.join(' — ')}`;

    const prevHistory = Array.isArray(baseDraft.history) ? deepClone(baseDraft.history) : [];
    prevHistory.push(deepClone({ revision: nextRev, tile: nextTile, solshim, liveControls, diffSummary }));

    return {
      tile: nextTile,
      solshim,
      matchedRecipe: baseDraft.matchedRecipe,
      capabilities: capsInfo.list,
      capabilitySummary: capsInfo,
      liveControls,
      verification,
      revision: nextRev,
      diffSummary,
      lockedParams: [...locked],
      appId: app.id,
      originalPrompt: baseDraft.originalPrompt || nextTile.prompt,
      refinementHistory: refHistory,
      createdAt: baseDraft.createdAt,
      history: prevHistory.slice(-8),
      summary: `${nextTile.label} (v${nextRev}) — ${nextTile.subtitle}`
    };
  }

  window.SolOSAiComposer = {
    synthesize,
    refine,
    verify: verifyShim,
    toSolShimV1,
    buildLiveControls,
    buildCapabilities,
    TIER_META
  };
})();
