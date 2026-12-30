/**
 * Sol:OS Offline-First AI Shim Composer, Multi-Turn Refiner, SolShimCodec (solshim/1.0 + solshim/2.0) & SolShimVerifier
 * Compiles & iteratively refines natural-language prompts across ALL 4 Universal Third-Party App I/O Pillars:
 *   1. New Input        (`voice_commander`, `spatial_lasso`, `ink_checklist_modal`)
 *   2. New View/Lens    (`view_transform`, `focus_mask`, `overlay_bar`)
 *   3. New Functionality(`micro_applet` — bounded deterministic declarative sandbox, zero eval)
 *   4. New Output/Pipe  (`cross_app_pipe` + Personal OS Memory Vault)
 *   + Optical/Hardware  (`light_ring`, `automation`, `floating_drawer`, `quick_action`)
 * Emits schema-valid `solshim/2.0` (and backward-compatible `solshim/1.0`) with Tier 0–3 Capability & Data-Flow Taint labels.
 */
(function () {
  const ALLOWED_URI_SCHEMES = new Set([
    'https', 'todoist', 'zoomus', 'spotify', 'mailto', 'googlecalendar', 'anki'
  ]);

  const HARD_EXCLUDED_PACKAGES = [
    'com.android.settings',
    'com.android.permissioncontroller',
    'com.google.android.permissioncontroller',
    'com.android.packageinstaller',
    'com.google.android.gms.auth',
    'com.android.systemui.keyguard',
    'com.google.android.apps.walletnfcrel',
    'com.chase.sig.android',
    'com.infonow.bofa',
    'com.schwab.mobile',
    'com.fidelity.android',
    'com.vanguard',
    'com.konylabs.capitalone',
    'com.citi.citimobile',
    'com.onepassword.android',
    'com.bitwarden.vault',
    'proton.android.pass',
    'com.yubico.yubioath',
    'com.beemdevelopment.aegis',
    'com.google.android.apps.authenticator2',
    'com.authy.authy',
    'epic.mychart.android',
    'com.google.android.apps.healthdata',
    'com.google.android.healthconnect',
    'com.betterhelp',
    'com.talkspace'
  ];

  const ALLOWED_PIPE_SINKS = new Set([
    'anki', 'todoist', 'calendar', 'memory_vault', 'markdown_vault', 'email_draft', 'clipboard'
  ]);

  const SOLOS_GRAYSCALE_TOKENS = new Set([
    '--os-0', '--os-50', '--os-100', '--os-150', '--os-200', '--os-300',
    '--os-400', '--os-800', '--os-900', '--os-1000',
    '#FFFFFF', '#F7F7F7', '#DCD5C9', 'rgba(0,0,0,0.08)', '#F5F5F5',
    '#CCCCCC', '#858585', '#535353', '#343434', '#1A1A1A', '#000000',
    '#CECECE', '#9D9D9E', '#6C6C6D', 'transparent'
  ]);

  const TIER_META = {
    0: { tier: 0, label: 'Tier 0 · Visual / Bounded Read', badge: 'Auto-approved · Zero exfiltration' },
    1: { tier: 1, label: 'Tier 1 · Device / Bounded Applet', badge: 'Sandboxed · Auto-restores on exit' },
    2: { tier: 2, label: 'Tier 2 · Semantic Read / Pipe', badge: 'Local-first taint checked · Visual stage' },
    3: { tier: 3, label: 'Tier 3 · Cross-App Mutation', badge: 'Explicit consent · 2s staging + Undo' }
  };

  const PILLAR_META = {
    input: { pillar: 'input', tag: 'INPUT', label: 'New Input', verb: 'Speak / Write IN' },
    view: { pillar: 'view', tag: 'VIEW', label: 'View Transform', verb: 'Reshape VIEW' },
    applet: { pillar: 'applet', tag: 'APPLET', label: 'MicroApplet', verb: 'Drop TOOL' },
    pipe: { pillar: 'pipe', tag: 'PIPE', label: 'Cross-App Pipe', verb: 'Send OUT' },
    optic: { pillar: 'optic', tag: 'OPTIC', label: 'Optical / Hardware', verb: 'Adapt DC1' }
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

  function getPillarForShim(shimOrTile) {
    if (!shimOrTile) return PILLAR_META.optic;
    const explicit = shimOrTile.pillar || (shimOrTile.shim && shimOrTile.shim.pillar);
    if (explicit && PILLAR_META[explicit]) return PILLAR_META[explicit];
    const shim = shimOrTile.shim || shimOrTile;
    const t = shim.type || '';
    const cfg = shim.config || {};
    if (t === 'voice_commander' || t === 'spatial_lasso' || t === 'ink_checklist_modal') {
      return PILLAR_META.input;
    }
    if (t === 'quick_action' && cfg.actionKind === 'voice_capture') {
      return PILLAR_META.input;
    }
    if (t === 'view_transform' || t === 'focus_mask' || t === 'overlay_bar') {
      return PILLAR_META.view;
    }
    if (t === 'micro_applet' || t === 'floating_drawer') {
      return PILLAR_META.applet;
    }
    if (t === 'cross_app_pipe') {
      return PILLAR_META.pipe;
    }
    return PILLAR_META.optic;
  }

  const BLOCKED_PACKAGE_SEGMENT_RE = /(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank|banking|chase|wellsfargo|bofa|citi|citimobile|amex|schwab|fidelity|vanguard|capitalone|paypal|venmo|cashapp|coinbase|robinhood|password|onepassword|1password|bitwarden|lastpass|dashlane|proton\.android\.pass|yubico|aegis|authenticator|authy|duosecurity|wallet|keychain|passkey|samsungpass|2fa|totp|mychart|healthconnect|betterhelp|talkspace|permissioncontroller|packageinstaller|keyguard)([._-]|$)|banking|bankofamerica|wellsfargomobile|proton\.android\.pass|gms\.auth/i;

  function isPackageHardExcluded(pkg) {
    if (!pkg) return false;
    const str = String(pkg).trim();
    if (!str) return false;
    const lower = str.toLowerCase();
    if (HARD_EXCLUDED_PACKAGES.some((p) => lower === p || lower.startsWith(p + '.'))) return true;
    return BLOCKED_PACKAGE_SEGMENT_RE.test(lower);
  }
  const isHardExcludedPackage = isPackageHardExcluded;

  function mapSinkToV2Kind(raw) {
    const s = String(raw || '').toLowerCase();
    if (s === 'anki' || s === 'anki_intent') return 'anki_intent';
    if (s === 'todoist' || s === 'todoist_api_v1') return 'todoist_api_v1';
    if (s === 'calendar' || s === 'calendar_contract_intent') return 'calendar_contract_intent';
    if (s === 'memory_vault') return 'memory_vault';
    if (s === 'markdown_vault') return 'markdown_vault';
    if (s === 'email_draft' || s === 'in_app_draft_reply') return 'in_app_draft_reply';
    if (s === 'clipboard' || s === 'clipboard_ttl') return 'clipboard_ttl';
    return 'in_app_overlay_only';
  }

  function toV2BoundsPct(bounds) {
    if (!bounds || typeof bounds !== 'object') return null;
    const rawX = Number(bounds.x);
    const rawY = Number(bounds.y);
    const rawW = Number(bounds.w ?? bounds.width);
    const rawH = Number(bounds.h ?? bounds.height);
    if ([rawX, rawY, rawW, rawH].some((v) => !Number.isFinite(v))) return null;
    const scale = (rawW > 1 || rawH > 1 || rawX > 1 || rawY > 1) ? 0.01 : 1;
    const w = Number(clamp(rawW * scale, 0.05, 1.0).toFixed(3));
    const h = Number(clamp(rawH * scale, 0.04, 1.0).toFixed(3));
    const x = Number(clamp(rawX * scale, 0.0, Math.min(0.95, 1.0 - w)).toFixed(3));
    const y = Number(clamp(rawY * scale, 0.0, Math.min(0.95, 1.0 - h)).toFixed(3));
    return { x, y, w, h };
  }

  function buildDataFlowPolicy(shim, app) {
    const t = shim.type;
    const cfg = shim.config || {};
    const appName = (app && app.name) || 'Active App';
    const appId = (app && app.id) || 'zoom';

    if (t === 'ink_checklist_modal') {
      const offlineOnly = cfg.ocrMode === 'on_device_only' || cfg.ocrMode === 'local_heuristic_fallback';
      return {
        taintLevel: 'SENSITIVE_PERSONAL',
        allowExternalExfiltration: false,
        excludeBankingAndAuth: true,
        forbidFlagSecureCapture: true,
        forbidLockscreenRead: true,
        stripPasswordAndOtpFields: true,
        trustOrigin: 'TRUSTED_USER',
        lockControlPlaneSlots: true,
        astDerivedNutritionLabel: true,
        requireVisualStagingForExternalWrites: true,
        allowOneTapUndo: false,
        taintRules: [{
          source: 'stylus_ink_ocr',
          taintLevel: 'SENSITIVE_PERSONAL',
          allowedSinks: ['todoist_api_v1', 'memory_vault'],
          forbiddenSinks: ['unlisted_http', 'background_silent_upload', 'third_party_analytics'],
          requireUserConfirm: true
        }],
        nutritionLabel: {
          reads: 'Wacom EMR handwriting & sketched diagrams',
          writes: 'Todoist tasks + PNG crops (local outbox if offline; remote write not auto-reversed)',
          network: offlineOnly ? 'Todoist API v1 only (on-device OCR)' : 'Optional Gemini Vision OCR + Todoist API v1 (allowlisted)',
          undoable: false,
          undoScope: 'local_record_only'
        }
      };
    }

    if (t === 'cross_app_pipe') {
      const rawSinks = Array.isArray(cfg.sinks) && cfg.sinks.length
        ? cfg.sinks
        : (Array.isArray(cfg.targetSinks) && cfg.targetSinks.length ? cfg.targetSinks : null);
      const baseSinks = rawSinks || [cfg.targetSink || 'anki', ...(cfg.saveToMemory !== false ? ['memory_vault'] : [])];
      const sinks = cfg.saveToMemory === false
        ? baseSinks.filter((s) => s !== 'memory_vault')
        : baseSinks;
      const finalSinks = sinks.length ? sinks : [cfg.targetSink || 'anki'];
      const v2Sinks = [...new Set(finalSinks.map(mapSinkToV2Kind))];
      const hasRemoteSink = v2Sinks.includes('todoist_api_v1');
      const taintLevel = ['email', 'zoom', 'calendar', 'word'].includes(appId) ? 'SENSITIVE_PERSONAL' : 'APP_CONTEXT';
      const sourceKind = appId === 'pdf_textbook' || appId === 'word' ? 'document_region_crop' : 'screen_a11y_text';
      return {
        taintLevel,
        allowExternalExfiltration: false,
        excludeBankingAndAuth: true,
        forbidFlagSecureCapture: true,
        forbidLockscreenRead: true,
        stripPasswordAndOtpFields: true,
        trustOrigin: 'UNTRUSTED_EXTERNAL',
        lockControlPlaneSlots: true,
        astDerivedNutritionLabel: true,
        requireVisualStagingForExternalWrites: true,
        requireExplicitConsentForCrossAppPipe: true,
        allowOneTapUndo: !hasRemoteSink,
        taintRules: [{
          source: sourceKind,
          taintLevel,
          allowedSinks: v2Sinks,
          forbiddenSinks: ['unlisted_http', 'background_silent_upload', 'third_party_analytics'],
          requireUserConfirm: true
        }],
        nutritionLabel: {
          reads: `${appName} active selection / viewport`.slice(0, 120),
          writes: `${finalSinks.join(' + ')} (${hasRemoteSink ? 'local undo only for remote API' : 'reversible locally'})`.slice(0, 120),
          network: hasRemoteSink ? 'Allowlisted Todoist API v1 (when online)' : 'None (local OS pipe + allowlisted vault)',
          undoable: !hasRemoteSink,
          undoScope: hasRemoteSink ? 'local_record_only' : 'remote_reversible'
        }
      };
    }

    if (t === 'view_transform') {
      const readsStr = cfg.lensKind === 'context_briefing'
        ? `${appName} header + Local Memory Vault`
        : `${appName} visible viewport (scoped A11y)`;
      const writesStr = cfg.lensKind === 'free_blocks'
        ? 'Calendar focus block (on user confirm)'
        : cfg.lensKind === 'decision_card'
          ? 'Email draft reply (on user confirm)'
          : 'Monochrome overlay only (read-only)';
      const taintLevel = ['email', 'zoom', 'calendar', 'word'].includes(appId) ? 'SENSITIVE_PERSONAL' : 'APP_CONTEXT';
      const allowedSinks = cfg.lensKind === 'decision_card'
        ? ['in_app_overlay_only', 'in_app_draft_reply', 'todoist_api_v1']
        : cfg.lensKind === 'free_blocks'
          ? ['in_app_overlay_only', 'calendar_contract_intent']
          : ['in_app_overlay_only', 'memory_vault'];
      return {
        taintLevel,
        allowExternalExfiltration: false,
        excludeBankingAndAuth: true,
        forbidFlagSecureCapture: true,
        forbidLockscreenRead: true,
        stripPasswordAndOtpFields: true,
        trustOrigin: 'UNTRUSTED_EXTERNAL',
        lockControlPlaneSlots: true,
        astDerivedNutritionLabel: true,
        requireVisualStagingForExternalWrites: true,
        allowOneTapUndo: true,
        taintRules: [{
          source: cfg.lensKind === 'context_briefing' ? 'memory_vault_entry' : 'screen_a11y_text',
          taintLevel,
          allowedSinks,
          forbiddenSinks: ['unlisted_http', 'background_silent_upload', 'third_party_analytics'],
          requireUserConfirm: false
        }],
        nutritionLabel: {
          reads: readsStr.slice(0, 120),
          writes: writesStr.slice(0, 120),
          network: 'None (100% on-device)',
          undoable: true
        }
      };
    }

    if (t === 'voice_commander' || t === 'spatial_lasso') {
      const targetSink = appId === 'calendar' ? 'calendar_contract_intent'
        : appId === 'todoist' ? 'todoist_api_v1'
          : appId === 'email' ? 'in_app_draft_reply'
            : 'memory_vault';
      return {
        taintLevel: 'SENSITIVE_PERSONAL',
        allowExternalExfiltration: false,
        excludeBankingAndAuth: true,
        forbidFlagSecureCapture: true,
        forbidLockscreenRead: true,
        stripPasswordAndOtpFields: true,
        trustOrigin: 'TRUSTED_USER',
        lockControlPlaneSlots: true,
        astDerivedNutritionLabel: true,
        requireVisualStagingForExternalWrites: true,
        allowOneTapUndo: true,
        taintRules: [{
          source: t === 'spatial_lasso' ? 'screen_a11y_text' : 'voice_transcript',
          taintLevel: 'SENSITIVE_PERSONAL',
          allowedSinks: [...new Set([targetSink, 'memory_vault'])],
          forbiddenSinks: ['unlisted_http', 'background_silent_upload'],
          requireUserConfirm: true
        }],
        nutritionLabel: {
          reads: `On-device ${t === 'spatial_lasso' ? 'stylus lasso' : 'voice'} + ${appName} list`.slice(0, 120),
          writes: `${appName} staged batch mutations (1-tap Undo)`.slice(0, 120),
          network: 'None (local parser + staged commit)',
          undoable: true
        }
      };
    }

    if (t === 'micro_applet') {
      return {
        taintLevel: 'APP_CONTEXT',
        allowExternalExfiltration: false,
        excludeBankingAndAuth: true,
        forbidFlagSecureCapture: true,
        forbidLockscreenRead: true,
        stripPasswordAndOtpFields: true,
        trustOrigin: 'TRUSTED_USER',
        lockControlPlaneSlots: true,
        astDerivedNutritionLabel: true,
        requireVisualStagingForExternalWrites: true,
        allowOneTapUndo: true,
        taintRules: [{
          source: 'media_metadata',
          taintLevel: 'APP_CONTEXT',
          allowedSinks: ['in_app_overlay_only', 'memory_vault', 'todoist_api_v1'],
          forbiddenSinks: ['unlisted_http', 'background_silent_upload', 'third_party_analytics'],
          requireUserConfirm: false
        }],
        nutritionLabel: {
          reads: `${appName} active playback / card state`.slice(0, 120),
          writes: 'Bounded Applet local state (<=20 vars, zero eval)',
          network: 'None (sandboxed)',
          undoable: true
        }
      };
    }

    return {
      taintLevel: 'PUBLIC',
      allowExternalExfiltration: false,
      excludeBankingAndAuth: true,
      forbidFlagSecureCapture: true,
      forbidLockscreenRead: true,
      stripPasswordAndOtpFields: true,
      trustOrigin: 'TRUSTED_USER',
      lockControlPlaneSlots: true,
      astDerivedNutritionLabel: true,
      requireVisualStagingForExternalWrites: false,
      allowOneTapUndo: true,
      taintRules: [{
        source: 'screen_a11y_text',
        taintLevel: 'PUBLIC',
        allowedSinks: ['in_app_overlay_only'],
        forbiddenSinks: ['unlisted_http', 'third_party_analytics'],
        requireUserConfirm: false
      }],
      nutritionLabel: {
        reads: 'Foreground package ID only',
        writes: 'Monochrome Sol:OS overlay only',
        network: 'None',
        undoable: true
      }
    };
  }

  function buildCapabilities(shim, app) {
    const t = shim.type;
    const cfg = shim.config || {};
    const caps = [];
    const pkgList = app && app.packageName ? [app.packageName] : undefined;

    if (t === 'voice_commander' || t === 'spatial_lasso') {
      const isLasso = t === 'spatial_lasso' || cfg.modality === 'spatial_lasso' || cfg.inputMode === 'spatial_lasso';
      caps.push({
        capability: isLasso ? 'stylus.emr_capture' : 'voice.speech_capture',
        tier: isLasso ? 0 : 1,
        tierLabel: TIER_META[isLasso ? 0 : 1].label,
        rationale: isLasso
          ? 'Lets you circle multiple visible items on screen for one-tap batch triage.'
          : 'Parses natural-language voice commands into a staged, previewable mutation plan.',
        scopeConstraints: isLasso ? undefined : { requireForegroundMicIndicator: true }
      });
      caps.push({
        capability: 'accessibility.action_dispatch',
        tier: 3,
        tierLabel: TIER_META[3].label,
        rationale: 'Applies confirmed batch edits to the foreground app with 2-second Visual Staging and 1-tap Undo.',
        scopeConstraints: pkgList ? { allowedPackages: pkgList, redactPasswordFields: true } : { redactPasswordFields: true }
      });
    } else if (t === 'view_transform') {
      caps.push({
        capability: 'screen.semantic_read',
        tier: 2,
        tierLabel: TIER_META[2].label,
        rationale: 'Reads scoped semantic text from the foreground app (hard-blocked on banking/auth/FLAG_SECURE).',
        scopeConstraints: pkgList ? { allowedPackages: pkgList, redactPasswordFields: true } : { redactPasswordFields: true }
      });
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Composites a strict-monochrome Sol:OS View Lens with custom Draw-on-Glass bounds.'
      });
      if (cfg.lensKind === 'context_briefing') {
        caps.push({
          capability: 'memory.vault_read',
          tier: 1,
          tierLabel: TIER_META[1].label,
          rationale: 'Retrieves local-first personal notes for the active contact/meeting from Sol:OS Memory Vault.'
        });
      } else if (cfg.lensKind === 'redline_diff' || cfg.lensKind === 'redline_diff_lens') {
        caps.push({
          capability: 'display.chroma_remap',
          tier: 1,
          tierLabel: TIER_META[1].label,
          rationale: 'Maps color-coded Track Changes / diffs into crisp 8-bit monochrome typography and hatching.'
        });
      }
    } else if (t === 'micro_applet') {
      caps.push({
        capability: 'applet.sandbox_host',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Runs a deterministic declarative state machine (zero eval, <=20 vars, <=32 UI nodes, <=100ms budget).'
      });
      caps.push({
        capability: 'overlay.draw',
        tier: 0,
        tierLabel: TIER_META[0].label,
        rationale: 'Renders a draggable, minimizable Sol:OS monochrome card without full-screen touch hijacking.'
      });
    } else if (t === 'cross_app_pipe') {
      const rawSinks = Array.isArray(cfg.sinks) && cfg.sinks.length
        ? cfg.sinks
        : (Array.isArray(cfg.targetSinks) && cfg.targetSinks.length ? cfg.targetSinks : [cfg.targetSink || 'anki', 'memory_vault']);
      const v2Sinks = [...new Set(rawSinks.map(mapSinkToV2Kind))];
      caps.push({
        capability: 'screen.semantic_read',
        tier: 2,
        tierLabel: TIER_META[2].label,
        rationale: 'Extracts structured entities (quotes, action items, times) from the active app.',
        scopeConstraints: pkgList ? { allowedPackages: pkgList, redactPasswordFields: true } : { redactPasswordFields: true }
      });
      caps.push({
        capability: 'pipe.cross_app_dispatch',
        tier: 2,
        tierLabel: TIER_META[2].label,
        rationale: 'Routes staged entities to approved destination apps & Personal Memory Vault with 1-tap Undo.',
        scopeConstraints: { allowedPipeSinks: v2Sinks }
      });
      if (cfg.saveToMemory !== false) {
        caps.push({
          capability: 'memory.vault_write',
          tier: 2,
          tierLabel: TIER_META[2].label,
          optional: true,
          rationale: 'Records structured entity notes into local-first encrypted Personal OS Memory Vault.'
        });
      }
    } else if (t === 'light_ring') {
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
      requiresConsent: maxTier >= 2,
      dataFlowPolicy: buildDataFlowPolicy(shim, app)
    };
  }

  function buildLiveControls(shim) {
    const t = shim.type;
    const cfg = shim.config || {};
    if (t === 'voice_commander' || t === 'spatial_lasso') {
      return [
        { paramPath: 'inputMode', label: 'Modality', controlType: 'segmented', options: ['voice_commander', 'spatial_lasso'], value: cfg.inputMode || (t === 'spatial_lasso' ? 'spatial_lasso' : 'voice_commander') },
        { paramPath: 'enableUndo', label: '1-Tap Undo', controlType: 'toggle', value: cfg.enableUndo !== false }
      ];
    }
    if (t === 'view_transform') {
      const controls = [
        { paramPath: 'density', label: 'Detail Level', controlType: 'segmented', options: ['compact', 'balanced', 'detailed'], value: cfg.density || 'balanced' },
        { paramPath: 'dockPosition', label: 'Placement', controlType: 'segmented', options: ['top_card', 'bottom_card', 'custom_bounds'], value: cfg.boundsPct ? 'custom_bounds' : (cfg.dockPosition || 'top_card') }
      ];
      if (cfg.lensKind === 'decision_card') {
        controls.push({ paramPath: 'bulletCount', label: 'Bullets', controlType: 'slider', min: 2, max: 5, step: 1, unit: '', value: cfg.bulletCount ?? 3 });
      } else if (cfg.lensKind === 'paper_mat') {
        controls.push({ paramPath: 'opacity', label: 'Mat Opacity', controlType: 'slider', min: 0.4, max: 1.0, step: 0.05, unit: '%', value: cfg.opacity ?? 1.0 });
      }
      return controls;
    }
    if (t === 'micro_applet') {
      return [
        { paramPath: 'compactMode', label: 'Compact Card', controlType: 'toggle', value: Boolean(cfg.compactMode) },
        { paramPath: 'dockPosition', label: 'Card Dock', controlType: 'segmented', options: ['bottom_card', 'top_card', 'custom_bounds'], value: cfg.boundsPct ? 'custom_bounds' : (cfg.dockPosition || 'bottom_card') },
        { paramPath: 'keepAcrossApps', label: 'Keep Across Apps', controlType: 'toggle', value: Boolean(cfg.keepAcrossApps) }
      ];
    }
    if (t === 'cross_app_pipe') {
      return [
        { paramPath: 'targetSink', label: 'Destination', controlType: 'segmented', options: ['anki', 'todoist', 'calendar', 'memory_vault'], value: cfg.targetSink || 'anki' },
        { paramPath: 'saveToMemory', label: 'Save to Vault', controlType: 'toggle', value: cfg.saveToMemory !== false }
      ];
    }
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
   * <5ms Deterministic SolShimVerifier (v1 + v2 Universal I/O Pillars)
   * Enforces LivePaper grayscale purity, touch-lockout immunity, amber floor >=256,
   * MicroApplet sandbox budgets (zero eval, <=20 vars, <=32 nodes), and Cross-App Pipe taint/exclusion boundaries.
   */
  function verifyShim(tile, app) {
    const warnings = [];
    const errors = [];
    const shim = tile && tile.shim ? tile.shim : { type: 'quick_action', config: {} };
    const cfg = shim.config || {};

    // 0. Hard Exclusion Envelope (segment-bounded banking/auth/password/health/system surfaces blocked; student QBanks pass!)
    const hasAppletBridges = shim.type === 'micro_applet' && (
      (Array.isArray(cfg.bridgeIntents) && cfg.bridgeIntents.length > 0) ||
      (Array.isArray(cfg.allowedBridges) && cfg.allowedBridges.length > 0) ||
      (cfg.spec && Array.isArray(cfg.spec.bridgeIntents) && cfg.spec.bridgeIntents.length > 0)
    );
    if (['view_transform', 'cross_app_pipe', 'voice_commander', 'spatial_lasso', 'automation'].includes(shim.type) || hasAppletBridges) {
      const candidates = [app && app.packageName, cfg.targetPackage, cfg.sourcePackage].filter(Boolean);
      for (const pkg of candidates) {
        if (isPackageHardExcluded(pkg)) {
          errors.push(`Hard-blocked by Sol:OS Exclusion Envelope: "${pkg}" cannot be read, automated, or piped.`);
          break;
        }
      }
    }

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
          warnings.push('Clamped amberRateTarget to DC1 hardware range [256..511].');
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

    // 2. MicroApplet Bounded Sandbox Contract
    if (shim.type === 'micro_applet') {
      const rawJson = JSON.stringify(cfg);
      if (/\b(eval\s*\(|new\s+Function|javascript:|<script|document\.cookie|fetch\s*\()/i.test(rawJson)) {
        errors.push('Blocked unsafe dynamic code / network call inside Bounded MicroApplet spec.');
      }
      const spec = cfg.spec || {};
      const stateCount = Array.isArray(spec.stateVars)
        ? spec.stateVars.length
        : (spec.initialState ? Object.keys(spec.initialState).length : 0);
      const widgetCount = Array.isArray(spec.widgets) ? spec.widgets.length : 0;
      if (stateCount > 20) {
        errors.push(`MicroApplet exceeds sandbox state budget (${stateCount} > 20 state vars).`);
      }
      if (widgetCount > 32) {
        errors.push(`MicroApplet exceeds sandbox UI node budget (${widgetCount} > 32 widgets).`);
      }
    }

    // 3. Cross-App Output Pipe Taint Lattice Enforcement
    if (shim.type === 'cross_app_pipe') {
      const sinks = Array.isArray(cfg.sinks)
        ? cfg.sinks
        : (Array.isArray(cfg.targetSinks) ? cfg.targetSinks : (cfg.targetSink ? [cfg.targetSink] : []));
      for (const s of sinks) {
        if (!ALLOWED_PIPE_SINKS.has(String(s).toLowerCase())) {
          errors.push(`Blocked untrusted external pipe sink "${s}" (taint policy allows local OS sinks only).`);
        }
      }
      if (cfg.externalUrl || cfg.webhookUrl) {
        errors.push('Blocked external HTTP exfiltration endpoint in Cross-App Pipe.');
        delete cfg.externalUrl;
        delete cfg.webhookUrl;
      }
      cfg.requireStaging = cfg.requireStaging !== false;
    }

    // 4. Spatial bounds clamping (Draw-on-Glass normalized 0..100%)
    if (cfg.boundsPct && typeof cfg.boundsPct === 'object') {
      cfg.boundsPct.x = clamp(Number(cfg.boundsPct.x) || 4, 0, 82);
      cfg.boundsPct.y = clamp(Number(cfg.boundsPct.y) || 4, 0, 82);
      cfg.boundsPct.w = clamp(Number(cfg.boundsPct.w) || 60, 18, 100 - cfg.boundsPct.x);
      cfg.boundsPct.h = clamp(Number(cfg.boundsPct.h) || 34, 12, 100 - cfg.boundsPct.y);
    }

    // 5. ink_checklist_modal must NOT be touchPassthrough
    if (shim.type === 'ink_checklist_modal' && shim.touchPassthrough === true) {
      shim.touchPassthrough = false;
      warnings.push('Enforced touchPassthrough=false for ink_checklist_modal.');
    }

    // 6. Normalize overlay_bar position
    if (shim.type === 'overlay_bar' && cfg.position === 'bottom_bar') {
      cfg.position = 'bottom_pill';
    }

    // 7. Normalize focus_mask region & grayscale color
    if (shim.type === 'focus_mask') {
      if (cfg.maskRegion === 'peripheral_vignette' || cfg.maskRegion === 'peripheral_dim') {
        cfg.maskRegion = 'peripheral_edges';
      }
      cfg.color = normalizeColorToken(cfg.color || '#1A1A1A');
      cfg.opacity = clamp(Number(cfg.opacity ?? 0.55), 0.15, 0.98);
    }

    // 8. Strict URI scheme allowlist check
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
   * SolShimCodec v1: Emits schema-valid `solshim/1.0` JSON.
   */
  function toSolShimV1(tile, app, meta) {
    const shim = tile.shim || { type: 'quick_action', config: {} };
    const cfg = shim.config || {};
    const capsInfo = buildCapabilities(shim, app);
    const liveControls = buildLiveControls(shim);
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

    const VALID_OVERLAY_MODES = new Set([
      'call_timer', 'pomodoro', 'reading_pacer', 'meeting_countdown',
      'card_pace', 'sleep_fade', 'sleep_timer', 'daily_goal', 'podcast_controls', 'custom_hud'
    ]);
    const VALID_MACRO_OPS = new Set([
      'set_system_setting', 'set_display', 'activate_ui', 'activate_shim', 'deactivate_ui',
      'read_a11y_node', 'read_semantic_screen', 'dispatch_a11y_action', 'clipboard_copy',
      'clipboard_read', 'media_control', 'volume_fade', 'notification_filter', 'launch_intent',
      'store_kv_append', 'memory_vault_query', 'memory_vault_append', 'run_output_pipe',
      'transform_template', 'delay_ms', 'toast'
    ]);
    const normalizeOverlayMode = (m) => {
      if (VALID_OVERLAY_MODES.has(m)) return m;
      if (m === 'stopwatch_or_sprint') return 'pomodoro';
      return 'custom_hud';
    };
    const normalizeMacroOp = (op) => {
      if (VALID_MACRO_OPS.has(op)) return op;
      if (op === 'set_media_volume') return 'volume_fade';
      if (op === 'bind_hardware_keys') return 'dispatch_a11y_action';
      return 'toast';
    };
    const normalizeMaskRegion = (mr) => {
      const MAP = {
        peripheral_vignette: 'peripheral_edges',
        peripheral_dim: 'peripheral_edges',
        top_bottom_chrome: 'top_and_bottom_chrome',
        top_ribbon: 'top_toolbar',
        sidebar_and_badges: 'left_sidebar',
        lower_backlog: 'bottom_half',
        recommendations_feed: 'feed_below_fold'
      };
      const VALID = new Set([
        'full', 'top_half', 'bottom_half', 'bottom_third', 'center_band',
        'bottom_right_pip', 'peripheral_vignette', 'peripheral_edges',
        'top_and_bottom_chrome', 'top_toolbar', 'bottom_nav_bar', 'feed_below_fold', 'custom_rect'
      ]);
      const mapped = MAP[mr] || mr || 'full';
      return VALID.has(mapped) ? mapped : 'full';
    };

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
        mode: normalizeOverlayMode(cfg.mode || 'pomodoro'),
        durationMinutes: clamp(Math.round(Number(cfg.durationMinutes ?? 15)), 1, 240),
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
      const mr = normalizeMaskRegion(cfg.maskRegion);
      uiObj = {
        primitive: 'focus_mask',
        touchPassthrough: cfg.touchPassthrough !== false,
        maskKind: cfg.maskKind === 'answer_reveal_mask' ? 'answer_mask' : (cfg.maskKind || 'dim_veil'),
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
          classifyStrokes: { textVsDiagram: true, allowManualLassoOverride: true },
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
            op: normalizeMacroOp(st.op),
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

  /**
   * SolShimCodec v2: Emits 100% Draft 2020-12 schema-valid `solshim/2.0` Universal Third-Party App I/O JSON
   * conforming strictly to `spec/solshim-v2.schema.json` (0 schema errors across all 4 pillars + optics).
   */
  function toSolShimV2(tile, app, meta) {
    const v1 = toSolShimV1(tile, app, meta);
    const shim = tile.shim || { type: 'quick_action', config: {} };
    const cfg = shim.config || {};
    const pillarInfo = getPillarForShim(tile);
    const dataFlowPolicy = buildDataFlowPolicy(shim, app);
    const liveControls = buildLiveControls(shim).map((ctrl) => {
      const copy = Object.assign({}, ctrl);
      delete copy.value;
      return copy;
    });
    const lockedParams = Array.isArray(meta && meta.lockedParams)
      ? [...new Set(meta.lockedParams.map((p) => String(p).slice(0, 80)))].slice(0, 20)
      : [];

    const metadata = Object.assign({}, v1.metadata, {
      pillar: pillarInfo.pillar,
      lockedParams
    });

    const target = {
      matchMode: app && app.packageName ? 'exact' : 'any',
      appId: app ? sanitizeId(app.id).slice(0, 31) : 'zoom',
      excludeSensitiveCategories: true
    };
    if (app && app.packageName) target.packages = [app.packageName];

    const v2 = {
      schemaVersion: 'solshim/2.0',
      metadata,
      target,
      lifecycle: v1.lifecycle,
      capabilities: v1.capabilities,
      appearance: v1.appearance,
      dataFlowPolicy,
      liveControls,
      teardown: v1.teardown
    };

    const scaledBounds = toV2BoundsPct(cfg.boundsPct || cfg.spatialBounds);
    if (scaledBounds) {
      v2.spatialPlacement = {
        layoutMode: 'floating_card',
        boundsPct: scaledBounds,
        semanticRegionLabel: String(cfg.regionLabel || 'Custom Region').slice(0, 48),
        lockedByUserGesture: true
      };
    }

    if (shim.type === 'voice_commander' || shim.type === 'spatial_lasso') {
      const isLasso = shim.type === 'spatial_lasso' || cfg.modality === 'spatial_lasso' || cfg.inputMode === 'spatial_lasso';
      if (isLasso) {
        v2.inputs = [{
          modality: 'spatial_lasso',
          title: (cfg.title || tile.label || 'Spatial Bulk-Lasso').slice(0, 48),
          selectionGesture: 'drag_rect',
          maxSelectedItems: 20,
          requireVisualStaging: true,
          batchActions: [{
            id: 'defer_tomorrow',
            label: 'Defer Tomorrow',
            undoable: true,
            steps: [{ op: 'toast', params: { message: 'Deferred selected items to tomorrow' } }]
          }]
        }];
      } else {
        v2.inputs = [{
          modality: 'voice_commander',
          title: (cfg.title || tile.label || 'Voice Commander').slice(0, 48),
          speechBackend: 'web_speech_or_simulated',
          requireVisualStaging: true,
          allowOneTapUndo: true,
          allowedMutationOps: ['reschedule_event', 'create_task', 'defer_task', 'archive_email', 'draft_reply', 'send_ping'],
          exampleCommands: cfg.presetTranscript ? [String(cfg.presetTranscript).slice(0, 160)] : []
        }];
      }
    } else if (shim.type === 'ink_checklist_modal') {
      v2.inputs = [{
        modality: 'ink_checklist_modal',
        touchPassthrough: false,
        title: (cfg.title || 'Sol:OS Ink Checklist').slice(0, 48),
        paperStyle: v1.ui.paperStyle,
        stylus: v1.ui.stylus,
        pipeline: v1.ui.pipeline,
        dispatch: v1.ui.dispatch
      }];
    } else if (shim.type === 'view_transform') {
      const lk = cfg.lensKind || 'decision_card';
      const title = (cfg.title || tile.label || 'View Lens').slice(0, 48);
      let viewObj;
      if (lk === 'context_briefing') {
        viewObj = {
          viewKind: 'context_briefing',
          title,
          entityMatchStrategy: 'participant_name',
          memoryEntityTypes: ['person', 'commitment', 'note'],
          showOpenCommitments: true,
          allowQuickMemoryAppend: true,
          touchPassthroughOutside: true
        };
      } else if (lk === 'concept_map') {
        viewObj = {
          viewKind: 'concept_map',
          title,
          sourceKind: 'active_page_text',
          maxNodes: 7,
          maxEdges: 10,
          layoutAlgorithm: 'hierarchical_mono',
          showKeyClaims: true,
          touchPassthroughOutside: true
        };
      } else if (lk === 'free_blocks') {
        viewObj = {
          viewKind: 'free_blocks',
          title,
          workdayStartLocal: '09:00',
          workdayEndLocal: '20:00',
          minBlockMinutes: 60,
          maxBlocksShown: 4,
          allowOneTapReserve: true,
          hideBusyGridNoise: true,
          touchPassthroughOutside: true
        };
      } else if (lk === 'redline_diff' || lk === 'redline_diff_lens') {
        viewObj = {
          viewKind: 'redline_diff_lens',
          title,
          semanticMode: 'word_track_changes',
          insertionStyle: 'double_underline_bold',
          deletionStyle: 'strikethrough_os400',
          showAuthorMarginPills: true,
          allowVoiceMarginComment: true,
          touchPassthroughOutside: true
        };
      } else if (lk === 'paper_mat') {
        viewObj = {
          viewKind: 'paper_mat',
          maskRegion: 'custom_rect',
          fillToken: '#FFFFFF',
          opacity: clamp(Number(cfg.opacity ?? 0.98), 0.4, 1.0),
          allowLiftPeek: true,
          touchPassthrough: true
        };
      } else {
        viewObj = {
          viewKind: 'decision_card',
          title,
          maxBullets: clamp(Math.round(Number(cfg.bulletCount ?? cfg.maxBullets ?? 3)), 1, 5),
          extractDecisionAsk: true,
          suggestDraftReplies: true,
          tonePreset: cfg.density === 'compact' ? 'concise' : 'executive',
          inlineActions: ['accept_draft_reply', 'pipe_to_todoist'],
          touchPassthroughOutside: true
        };
      }
      if (v2.spatialPlacement) viewObj.spatialPlacement = deepClone(v2.spatialPlacement);
      v2.views = [viewObj];
    } else if (shim.type === 'micro_applet') {
      const appletId = sanitizeId(cfg.appletId || tile.id);
      v2.microApplet = {
        appletId,
        title: (cfg.title || tile.label || 'MicroApplet').slice(0, 48),
        runtimeGate: 'v2_bounded_card',
        touchPassthroughOutside: true,
        sandboxBudget: {
          forbidEval: true,
          forbidBytecodeAndWebView: true,
          forbidFullScreenTouchHijack: true,
          forbidDirectNetwork: true,
          humanTriggeredWritesOnly: true,
          maxStateVars: 20,
          maxWidgets: 32,
          maxReducerDurationMs: 100,
          maxCardWidthDp: 340,
          maxCardHeightDp: 280,
          maxStateBytes: 4096,
          maxViewportAreaPct: 0.30,
          forbidExternalBridgesInTimers: true
        },
        state: { active: false, reps: 0 },
        actions: [
          { id: 'toggle_active', label: 'Toggle', reducers: [{ op: 'toggle', targetVar: 'active' }] },
          { id: 'inc_reps', label: '+1 Rep', reducers: [{ op: 'increment', targetVar: 'reps', delta: 1 }] }
        ],
        widgets: [
          { id: 'rep_metric', type: 'metric', label: 'Reps', bindVar: 'reps' },
          {
            id: 'controls_row',
            type: 'button_row',
            buttons: [
              { label: 'Toggle', actionId: 'toggle_active', emphasis: 'primary' },
              { label: '+1 Rep', actionId: 'inc_reps', emphasis: 'secondary' }
            ]
          }
        ]
      };
      if (v2.spatialPlacement) v2.microApplet.spatialPlacement = deepClone(v2.spatialPlacement);
    } else if (shim.type === 'cross_app_pipe') {
      const rawSinks = Array.isArray(cfg.sinks) && cfg.sinks.length
        ? cfg.sinks
        : (Array.isArray(cfg.targetSinks) && cfg.targetSinks.length ? cfg.targetSinks : [cfg.targetSink || 'anki', ...(cfg.saveToMemory !== false ? ['memory_vault'] : [])]);
      const filteredSinks = cfg.saveToMemory === false
        ? rawSinks.filter((s) => s !== 'memory_vault')
        : rawSinks;
      const effectiveSinks = filteredSinks.length ? filteredSinks : [cfg.targetSink || 'anki'];
      const sinkObjects = [...new Set(effectiveSinks)].slice(0, 4).map((s, idx) => {
        const kind = mapSinkToV2Kind(s);
        return {
          sinkId: sanitizeId(`sink_${s}_${idx}`).slice(0, 47),
          kind,
          payloadMapping: { title: '{{title}}', body: '{{body}}' },
          fallbackKind: kind === 'memory_vault' ? 'memory_vault_only' : 'local_outbox_and_share',
          rollbackStrategy: kind === 'memory_vault' ? 'revert_memory_revision' : 'delete_created_record'
        };
      });
      const schemaKind = effectiveSinks.includes('anki') ? 'cloze_flashcard'
        : effectiveSinks.includes('calendar') ? 'calendar_event_block'
          : effectiveSinks.includes('todoist') ? 'todoist_task_batch'
            : 'structured_bullets';
      v2.outputPipes = [{
        pipeId: sanitizeId(cfg.pipeId || tile.id),
        name: (cfg.title || tile.label || 'Cross-App Pipe').slice(0, 64),
        sourceAdapter: {
          kind: (app && (app.id === 'pdf_textbook' || app.id === 'word')) ? 'document_region_crop' : 'semantic_screen_reader',
          taintLabel: (app && (app.id === 'pdf_textbook' || app.id === 'word')) ? 'document_region_crop' : 'screen_a11y_text',
          fallbackToClipboard: true
        },
        entityExtractor: {
          mode: 'hybrid_with_consent',
          entitySchema: schemaKind,
          redactPiiBeforeCloud: true,
          fields: [
            { key: 'title', label: 'Headline / Front', required: true, editableInStaging: true },
            { key: 'body', label: 'Detail / Back', required: false, editableInStaging: true }
          ]
        },
        consentPolicy: {
          mode: 'visual_staging_preview',
          stagingTimeoutHintMs: 2000,
          allowFieldEditBeforeSend: true,
          requireUndoHandle: true,
          recordInPipeHistory: true
        },
        sinks: sinkObjects
      }];
      if (cfg.saveToMemory !== false) {
        v2.memoryBindings = {
          vaultVersion: '2.0.0',
          storageMode: 'local_first_encrypted',
          forbidCloudSyncWithoutOptIn: true,
          writes: [{
            entityType: 'note',
            mergeStrategy: 'append_note',
            requireConsent: true,
            undoable: true
          }]
        };
      }
    } else if (shim.type === 'focus_mask') {
      const MASK_REGION_MAP = {
        peripheral_vignette: 'peripheral_edges',
        peripheral_dim: 'peripheral_edges',
        top_bottom_chrome: 'top_and_bottom_chrome',
        top_ribbon: 'top_toolbar',
        sidebar_and_badges: 'left_sidebar',
        lower_backlog: 'bottom_half',
        recommendations_feed: 'feed_below_fold'
      };
      const VALID_REGIONS = new Set([
        'full', 'top_half', 'bottom_half', 'bottom_third', 'center_band',
        'bottom_right_pip', 'peripheral_vignette', 'peripheral_edges',
        'top_and_bottom_chrome', 'top_toolbar', 'bottom_nav_bar', 'feed_below_fold', 'custom_rect'
      ]);
      const rawMr = MASK_REGION_MAP[cfg.maskRegion] || cfg.maskRegion || 'full';
      const mr = VALID_REGIONS.has(rawMr) ? rawMr : 'full';
      v2.views = [{
        viewKind: 'focus_mask',
        maskKind: cfg.maskKind === 'answer_reveal_mask' ? 'answer_mask' : (cfg.maskKind || 'dim_veil'),
        maskRegion: mr,
        fillToken: normalizeColorToken(cfg.color || '#1A1A1A'),
        opacity: clamp(Number(cfg.opacity ?? 0.55), 0.05, 1.0),
        windowHeightDp: clamp(Math.round(Number(cfg.windowHeightDp ?? 96)), 40, 480),
        draggable: Boolean(cfg.draggable),
        touchPassthrough: cfg.touchPassthrough !== false
      }];
    } else {
      v2.ui = v1.ui;
    }

    return v2;
  }

  function buildBuiltinPillarRecipes(app) {
    const appId = (app && app.id) || 'zoom';
    return [
      {
        id: 'recipe_voice_commander',
        name: 'Pillar 1 · Voice-to-Action Commander',
        pillar: 'input',
        keywords: ['voice', 'reschedule', 'defer', 'push meetings', 'batch', 'lasso', 'circle tasks', 'bulk', 'commander', 'running late', '5m late', 'archive newsletters'],
        defaultLabel: 'Voice Commander',
        icon: 'mic',
        extractParams: {},
        template: {
          toggleable: false,
          defaultActive: false,
          pillar: 'input',
          shim: {
            type: 'voice_commander',
            androidSurface: 'overlay_sheet',
            touchPassthrough: false,
            config: {
              inputMode: 'voice_commander',
              requireStaging: true,
              enableUndo: true,
              presetTranscript: ''
            }
          }
        }
      },
      {
        id: 'recipe_view_transform',
        name: 'Pillar 2 · Semantic View Transform Lens',
        pillar: 'view',
        keywords: ['decision card', '3-bullet', '3 bullet', 'summarize email', 'tldr', 'context briefing', 'rachel notes', 'last coaching', 'concept map', 'chapter map', 'free blocks', 'deep-work blocks', 'open slots', 'lens', 're-project', 'view transform'],
        defaultLabel: 'View Lens',
        icon: 'eye',
        extractParams: {
          bulletCount: { regex: '(\\d)\\s*(?:bullet|point)', min: 2, max: 5, default: 3 }
        },
        template: {
          toggleable: true,
          defaultActive: false,
          pillar: 'view',
          shim: {
            type: 'view_transform',
            androidSurface: 'overlay_card',
            touchPassthrough: false,
            config: {
              lensKind: appId === 'email' ? 'decision_card' : appId === 'kindle' ? 'concept_map' : appId === 'calendar' ? 'free_blocks' : 'context_briefing',
              density: 'balanced',
              bulletCount: 3,
              dockPosition: 'top_card'
            }
          }
        }
      },
      {
        id: 'recipe_micro_applet',
        name: 'Pillar 3 · Bounded MicroApplet Card',
        pillar: 'applet',
        keywords: ['a-b', 'a–b', 'looper', 'loop', 'practice section', 'tempo', 'hesitation', 'sparkline', 'leech', 'coaching agenda', 'agenda tracker', 'framing', 'pinboard', 'comparator', 'habit counter', 'counter', 'applet', 'microapplet', 'tracker card'],
        defaultLabel: 'MicroApplet',
        icon: 'layers',
        extractParams: {},
        template: {
          toggleable: true,
          defaultActive: false,
          pillar: 'applet',
          shim: {
            type: 'micro_applet',
            androidSurface: 'overlay_card',
            touchPassthrough: false,
            config: {
              appletId: appId === 'spotify' ? 'spotify_ab_looper' : appId === 'anki' ? 'anki_hesitation_coach' : appId === 'chatgpt' ? 'chatgpt_framing_board' : 'zoom_coaching_agenda',
              compactMode: false,
              dockPosition: 'bottom_card',
              keepAcrossApps: false
            }
          }
        }
      },
      {
        id: 'recipe_cross_app_pipe',
        name: 'Pillar 4 · Cross-App Output Pipe + Memory',
        pillar: 'pipe',
        keywords: ['pipe', 'send to anki', 'to anki', 'cloze', 'kindle to anki', 'to todoist', 'to calendar', 'memory vault', 'save to memory', 'export to', 'route to', 'highlight to anki', 'call notes to todoist'],
        defaultLabel: 'Cross-App Pipe',
        icon: 'send',
        extractParams: {},
        template: {
          toggleable: false,
          defaultActive: false,
          pillar: 'pipe',
          shim: {
            type: 'cross_app_pipe',
            androidSurface: 'overlay_sheet',
            touchPassthrough: false,
            config: {
              pipeId: appId === 'kindle' ? 'kindle_to_anki' : appId === 'zoom' ? 'zoom_to_todoist_memory' : appId === 'email' ? 'email_to_calendar_todoist' : 'chatgpt_to_vault',
              targetSink: appId === 'kindle' ? 'anki' : appId === 'email' ? 'calendar' : 'todoist',
              sinks: appId === 'kindle' ? ['anki', 'memory_vault'] : appId === 'email' ? ['calendar', 'todoist'] : ['todoist', 'memory_vault'],
              saveToMemory: true,
              requireStaging: true
            }
          }
        }
      }
    ];
  }

  function deriveShortLabel(prompt, recipe, appName, extracted) {
    const clean = prompt.trim();
    const lower = clean.toLowerCase();

    if (recipe.id === 'recipe_voice_commander') {
      if (/\b(lasso|circle|bulk|select)\b/i.test(lower)) return 'Bulk Lasso';
      if (/\b(reschedule|move|push|afternoon)\b/i.test(lower)) return 'Voice Reschedule';
      if (/\b(archive|newsletter)\b/i.test(lower)) return 'Voice Inbox';
      return `${appName} Voice`;
    }
    if (recipe.id === 'recipe_view_transform') {
      if (/(decision|3-?bullet|tldr|summar)/i.test(lower)) return `${extracted.bulletCount || 3}-Bullet Card`;
      if (/(rachel|briefing|context|memory|last\s+session)/i.test(lower)) return 'Context Briefing';
      if (/(concept|chapter|map|claim)/i.test(lower)) return 'Concept Map';
      if (/(free|deep-?work|open\s*slot|focus\s*block)/i.test(lower)) return 'Free Blocks';
      return `${appName} Lens`;
    }
    if (recipe.id === 'recipe_micro_applet') {
      if (/(a[-–]b|loop|tempo|practice)/i.test(lower)) return 'A–B Looper';
      if (/(hesitation|sparkline|leech|how\s+long)/i.test(lower)) return 'Hesitation Coach';
      if (/(agenda|coaching)/i.test(lower)) return 'Coaching Agenda';
      if (/(framing|pinboard|persona|compar)/i.test(lower)) return 'Framing Board';
      if (/(habit|counter|rep|tally)/i.test(lower)) return 'Habit Counter';
      return `${appName} Applet`;
    }
    if (recipe.id === 'recipe_cross_app_pipe') {
      if (/(anki|cloze|flashcard)/i.test(lower)) return 'Pipe → Anki';
      if (/(calendar.*todoist|todoist.*calendar)/i.test(lower)) return 'Pipe → Cal+Tasks';
      if (/(todoist|task)/i.test(lower)) return 'Pipe → Todoist';
      if (/(memory|vault)/i.test(lower)) return 'Pipe → Memory';
      return `Pipe → Out`;
    }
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
      if (promptLower.includes(k)) score += k.includes(' ') ? 6 : 3;
    }
    if (recipe.id === 'recipe_voice_commander' && /(voice\s*(reschedul|command|archive|triage|move|push)|bulk\s*lasso|lasso\s*(task|overdue|email)|push\s+.*(tomorrow|thursday|friday)|defer\s+overdue|running\s*\d+m?\s*late)/i.test(promptLower)) {
      score += 12;
    }
    if (recipe.id === 'recipe_view_transform' && /(redline|track\s*changes|diff\s*lens|clause\s*diff|3-?\s*bullet|decision\s*card|summariz\w*\s*(email|thread)|context\s*briefing|last\s+coaching\s+notes|show\s+.*rachel.*notes|concept\s*map|chapter\s*map|free\s*(deep-?work\s*)?blocks|open\s+focus\s+windows|view\s+lens)/i.test(promptLower)) {
      score += 13;
    }
    if (recipe.id === 'recipe_micro_applet' && /(a\s*[-–]\s*b\s*(practice|section)?\s*loop|practice\s*looper|tempo\s*trainer|hesitation|sparkline|leech\s*coach|coaching\s*agenda|framing\s*(board|pinboard|comparator)|persona\s*pinboard|habit\s*counter|micro\s*applet|applet|track\s+how\s+long\s+each\s+anki)/i.test(promptLower)) {
      score += 13;
    }
    if (recipe.id === 'recipe_cross_app_pipe' && /(pipe\s+.*to|send\s+(highlight|quote|claim|notes|bullets|action).*(to|into)\s*(anki|todoist|calendar|memory|vault)|kindle\s*(→|->|to)\s*anki|cloze\s*card|zoom\s*(→|->|to)\s*todoist|email\s*(→|->|to)\s*calendar|memory\s*vault)/i.test(promptLower)) {
      score += 14;
    }
    if (recipe.id === 'recipe_light_ring' && /(light\s*ring|ring\s*light|softbox|border\s*light|illuminate|face|dp\s*border|white\s*border|thick.*ring)/i.test(promptLower)) {
      score += 9;
    }
    if (recipe.id === 'recipe_reading_ruler' && /(ruler|line\s*focus|reading\s*guide|track\s*lines)/i.test(promptLower)) {
      score += 8;
    }
    if (recipe.id === 'recipe_reading_pacer' && /(wpm|words\s*per\s*minute|sec\/card|pacer)/i.test(promptLower)) {
      score += 7;
    }
    if (recipe.id === 'recipe_floating_scratchpad' && /(scratchpad|drawer|pad|takeaways|snippet|capture)/i.test(promptLower)) {
      score += 5;
    }
    if (recipe.id === 'recipe_ink_checklist_modal' && /(stylus|handwrit|ink\s*check|wacom|ocr|diagram)/i.test(promptLower)) {
      score += 10;
    }
    if (recipe.id === 'recipe_voice_capture' && /\b(voice|speak|dictat\w*|mic)\b/i.test(promptLower) && !/(reschedul|defer|archive|lasso|push|batch|plan)/i.test(promptLower)) {
      score += 7;
    }
    if (recipe.id === 'recipe_screen_dimmer_mask' && /(paper\s*mat|cover\s*self|hide\s*self|hide\s*sidebar|cover\s*feed|hide\s*streak)/i.test(promptLower)) {
      score += 10;
    }
    return score;
  }

  function computeSubtitle(tile) {
    const shim = tile.shim || {};
    const cfg = shim.config || {};
    if (shim.type === 'voice_commander' || shim.type === 'spatial_lasso') {
      return cfg.inputMode === 'spatial_lasso' ? 'Spatial Bulk Lasso' : 'Voice → Staged Plan';
    }
    if (shim.type === 'view_transform') {
      const kindLabels = {
        decision_card: `${cfg.bulletCount || 3}-Bullet Lens`,
        context_briefing: 'Memory Briefing',
        concept_map: 'Concept Diagram',
        free_blocks: 'Open Focus Slots',
        paper_mat: 'Paper Mat'
      };
      return kindLabels[cfg.lensKind] || 'View Lens';
    }
    if (shim.type === 'micro_applet') {
      return cfg.compactMode ? 'Compact Applet' : 'Bounded Applet';
    }
    if (shim.type === 'cross_app_pipe') {
      const sink = (cfg.targetSink || 'anki').replace(/_/g, ' ');
      return `Pipe → ${sink.charAt(0).toUpperCase() + sink.slice(1)}`;
    }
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

  function parseTeachingRuleFromPrompt(prompt, appId) {
    const clean = String(prompt || '').trim();
    const lower = clean.toLowerCase();
    const isTeachingRule = /\bwhenever\s+i\s+write\b|\bteaching\s*rule\b/i.test(lower)
      || (/\[[a-z0-9]{1,6}\]/i.test(clean) && /\b(tag|agenda|assign|todoist|route|move|put|friday|monday|tuesday|wednesday|thursday|saturday|sunday|label)\b/i.test(lower));
    if (!isTeachingRule) return null;
    const trigMatch = clean.match(/\[([^\]]{1,12})\]/);
    const trigger = trigMatch ? `[${trigMatch[1].trim()}]` : '[R]';
    const tagMatch = clean.match(/\btag\s+@?([A-Za-z0-9_-]{2,24})/i) || clean.match(/@([A-Za-z0-9_-]{2,24})/);
    const tag = tagMatch ? `@${tagMatch[1]}` : '@Tag';
    const dayMatch = clean.match(/\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|tomorrow|today)\b/i);
    const targetDay = dayMatch ? (dayMatch[1][0].toUpperCase() + dayMatch[1].slice(1).toLowerCase()) : '';
    const agendaPart = targetDay ? ` · ${targetDay} agenda` : '';
    return {
      appId: appId || 'todoist',
      kind: 'prefix_tag',
      trigger,
      tag,
      targetDay,
      action: targetDay ? `tag:${tag};due:${targetDay}` : `tag:${tag}`,
      label: `${trigger} → ${tag}${agendaPart}`
    };
  }

  function synthesize(prompt, appId, catalog) {
    const cleanPrompt = (prompt || '').trim() || 'Add a 48dp light ring for night calls';
    const promptLower = cleanPrompt.toLowerCase();
    const apps = (catalog && catalog.apps) || {};
    const app = apps[appId] || apps.zoom || { id: appId || 'zoom', name: 'Zoom', packageName: 'us.zoom.videomeetings' };

    // 1. First-class Todoist Teaching Rule routing (e.g. "Whenever I write [R] in front of a task, tag Rachel and put it in Friday's agenda")
    const parsedRule = parseTeachingRuleFromPrompt(cleanPrompt, app.id === 'zoom' ? 'todoist' : app.id);
    if (parsedRule) {
      const ruleId = sanitizeId(`ai_rule_${app.id}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 5)}`);
      const shim = {
        type: 'quick_action',
        androidSurface: 'overlay_sheet',
        touchPassthrough: false,
        config: {
          actionKind: 'teaching_rule',
          teachingRule: parsedRule,
          trigger: parsedRule.trigger,
          ruleAction: parsedRule.action,
          ruleLabel: parsedRule.label,
          dryRunOnly: false,
          strictLocalOnly: true,
          feedbackToast: `Applied · Teaching rule active: ${parsedRule.label}`
        }
      };
      const tile = {
        id: ruleId,
        label: `Rule ${parsedRule.trigger} → ${parsedRule.tag}`.slice(0, 18),
        subtitle: parsedRule.targetDay ? `Teach · ${parsedRule.targetDay}` : 'Todoist Rule',
        icon: 'stylus',
        pillar: 'input',
        description: `Personal Teaching Rule: ${parsedRule.label}`,
        toggleable: false,
        defaultActive: false,
        source: 'ai',
        prompt: cleanPrompt,
        shim
      };
      const verification = verifyShim(tile, app);
      const capsInfo = buildCapabilities(shim, app);
      const liveControls = buildLiveControls(shim);
      const pillarInfo = getPillarForShim({ pillar: 'input', shim });
      const createdAt = new Date().toISOString();
      const solshim = toSolShimV2(tile, app, {
        version: '2.0.0',
        originalPrompt: cleanPrompt,
        refinementHistory: [],
        createdAt,
        lockedParams: []
      });
      const draft = {
        supported: true,
        receiptStatus: 'Previewed',
        teachingRule: parsedRule,
        tile,
        solshim,
        pillar: pillarInfo,
        dataFlowPolicy: capsInfo.dataFlowPolicy,
        matchedRecipe: 'Personal Teaching Rule (Todoist)',
        capabilities: capsInfo.list,
        capabilitySummary: capsInfo,
        liveControls,
        verification,
        revision: 1,
        diffSummary: `Initial v1 · [INPUT] Teaching Rule: ${parsedRule.label}`,
        lockedParams: [],
        appId: parsedRule.appId,
        originalPrompt: cleanPrompt,
        refinementHistory: [],
        createdAt,
        summary: `[INPUT] Teaching Rule ${parsedRule.label} for ${app.name}`
      };
      draft.history = [deepClone({ revision: 1, tile, solshim, liveControls, diffSummary: draft.diffSummary })];
      return draft;
    }

    const recipes = [
      ...buildBuiltinPillarRecipes(app),
      ...((catalog && catalog.aiRecipes) ? catalog.aiRecipes : [])
    ];

    if (!recipes.some((r) => r.id === 'recipe_ink_checklist_modal')) {
      recipes.push({
        id: 'recipe_ink_checklist_modal',
        name: 'Stylus Ink Checklist & Diagram OCR Modal',
        pillar: 'input',
        keywords: ['stylus', 'handwrit', 'ink', 'sketch', 'diagram', 'notebook', 'ocr', 'draw', 'wacom', 'emr'],
        defaultLabel: 'Ink Checklist',
        icon: 'stylus',
        extractParams: {},
        template: {
          toggleable: true,
          defaultActive: false,
          pillar: 'input',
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
    let bestScore = 0;
    for (const r of recipes) {
      const s = scoreRecipe(promptLower, r);
      if (s > bestScore) {
        bestScore = s;
        best = r;
      }
    }

    // Refuse fake synthesis when NO recipe matched the prompt (never synthesize a bogus Light Ring!)
    if (bestScore <= 0) {
      const reason = 'Not directly supported as a standalone shim — try Todoist Teaching Rules or describe a Light Ring, View Lens, Timer, Voice Action, or Cross-App Pipe.';
      return {
        supported: false,
        receiptStatus: 'Needs your action',
        tile: null,
        solshim: null,
        pillar: PILLAR_META.input,
        dataFlowPolicy: null,
        matchedRecipe: null,
        capabilities: [],
        capabilitySummary: null,
        liveControls: [],
        verification: { ok: false, errors: [reason], warnings: [] },
        revision: 0,
        diffSummary: `Needs your action · ${reason}`,
        receipt: {
          status: 'Needs your action',
          target: app.name,
          summary: reason,
          undoScope: 'NOT_APPLICABLE',
          timestampMs: Date.now()
        },
        lockedParams: [],
        appId: app.id,
        originalPrompt: cleanPrompt,
        refinementHistory: [],
        createdAt: new Date().toISOString(),
        history: [],
        summary: `Needs your action · ${reason}`
      };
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

    // Configure each primitive cleanly
    if (shim.type === 'voice_commander') {
      const isLasso = /\b(lasso|circle|bulk\s*select|bulk-lasso)\b/i.test(promptLower);
      cfg.inputMode = isLasso ? 'spatial_lasso' : 'voice_commander';
      cfg.presetTranscript = isLasso ? '' : cleanPrompt;
      cfg.targetAppId = app.id;
      cfg.requireStaging = true;
      cfg.enableUndo = true;
    } else if (shim.type === 'view_transform') {
      if (/(redline|track\s*changes|diff\s*lens|clause\s*diff)/i.test(promptLower)) {
        cfg.lensKind = 'redline_diff_lens';
        cfg.title = 'Monochrome Redline Diff Lens';
      } else if (/(decision|3-?bullet|tldr|summar)/i.test(promptLower)) {
        cfg.lensKind = 'decision_card';
        cfg.bulletCount = extracted.bulletCount || 3;
        cfg.title = '3-Bullet Decision Card';
      } else if (/(rachel|briefing|context|memory|last\s+coaching)/i.test(promptLower)) {
        cfg.lensKind = 'context_briefing';
        cfg.title = 'Rachel · Context Briefing';
      } else if (/(concept|chapter|map|claim)/i.test(promptLower)) {
        cfg.lensKind = 'concept_map';
        cfg.title = 'Chapter Concept Map';
      } else if (/(free|deep-?work|open\s*slot|focus\s*block)/i.test(promptLower)) {
        cfg.lensKind = 'free_blocks';
        cfg.title = 'Free Deep-Work Blocks';
      } else {
        cfg.lensKind = cfg.lensKind || 'decision_card';
        cfg.title = `${app.name} View Lens`;
      }
      cfg.density = /\b(compact|short|brief|mini)\b/i.test(promptLower) ? 'compact' : (/\b(detail|full|deep)\b/i.test(promptLower) ? 'detailed' : 'balanced');
      cfg.dockPosition = /\bbottom\b/i.test(promptLower) ? 'bottom_card' : 'top_card';
    } else if (shim.type === 'micro_applet') {
      if (/(a\s*[-–]\s*b|loop|tempo|practice)/i.test(promptLower)) {
        cfg.appletId = 'spotify_ab_looper';
        cfg.title = 'A–B Practice Looper';
      } else if (/(hesitation|sparkline|leech|how\s+long)/i.test(promptLower)) {
        cfg.appletId = 'anki_hesitation_coach';
        cfg.title = 'Hesitation Sparkline Coach';
      } else if (/(agenda|coaching)/i.test(promptLower)) {
        cfg.appletId = 'zoom_coaching_agenda';
        cfg.title = 'Coaching Agenda Card';
      } else if (/(framing|pinboard|persona|compar)/i.test(promptLower)) {
        cfg.appletId = 'chatgpt_framing_board';
        cfg.title = 'Framing Pinboard';
      } else if (window.SolOSIOApplet && typeof window.SolOSIOApplet.synthesizeAppletFromPrompt === 'function') {
        const built = window.SolOSIOApplet.synthesizeAppletFromPrompt(cleanPrompt, app.id);
        cfg.appletId = built.id || sanitizeId(`custom_applet_${app.id}`);
        cfg.title = built.title || `${app.name} MicroApplet`;
        cfg.spec = built;
      } else {
        cfg.appletId = sanitizeId(`custom_${app.id}_counter`);
        cfg.title = `${app.name} Habit Counter`;
        cfg.spec = {
          id: cfg.appletId,
          title: cfg.title,
          appId: app.id,
          initialState: { count: 0, goal: 5 },
          widgets: [
            { type: 'metric', label: 'Count', bind: 'count' },
            { type: 'button_row', buttons: [{ label: '+1 Rep', action: { op: 'increment', var: 'count', by: 1 } }, { label: 'Reset', action: { op: 'reset' } }] }
          ]
        };
      }
      cfg.compactMode = /\b(compact|mini|small)\b/i.test(promptLower);
      cfg.dockPosition = /\btop\b/i.test(promptLower) ? 'top_card' : 'bottom_card';
    } else if (shim.type === 'cross_app_pipe') {
      const wantsMemory = !/\b(no|without|skip|disable)\s+(memory|vault)\b/i.test(promptLower);
      cfg.saveToMemory = wantsMemory;
      if (/(anki|cloze|flashcard)/i.test(promptLower)) {
        cfg.pipeId = 'kindle_to_anki';
        cfg.targetSink = 'anki';
        cfg.sinks = wantsMemory ? ['anki', 'memory_vault'] : ['anki'];
      } else if (app.id === 'zoom' || /(zoom.*todoist|call.*todoist|rachel.*memory)/i.test(promptLower)) {
        cfg.pipeId = 'zoom_to_todoist_memory';
        cfg.targetSink = 'todoist';
        cfg.sinks = wantsMemory ? ['todoist', 'memory_vault'] : ['todoist'];
      } else if (app.id === 'email' || /(email.*calendar|meeting\s+ask)/i.test(promptLower)) {
        cfg.pipeId = 'email_to_calendar_todoist';
        cfg.targetSink = 'calendar';
        cfg.sinks = wantsMemory ? ['calendar', 'todoist', 'memory_vault'] : ['calendar', 'todoist'];
      } else {
        cfg.pipeId = 'chatgpt_to_vault';
        cfg.targetSink = /\bcalendar\b/i.test(promptLower) ? 'calendar' : (/\bmemory|vault\b/i.test(promptLower) && wantsMemory ? 'memory_vault' : 'todoist');
        cfg.sinks = wantsMemory ? [...new Set([cfg.targetSink, 'memory_vault'])] : [cfg.targetSink];
      }
      cfg.requireStaging = true;
    } else if (shim.type === 'light_ring') {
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
      } else if (/(paper\s*mat|cover\s*self|hide\s*self|cover\s*feed|hide\s*sidebar|hide\s*streak)/i.test(promptLower)) {
        cfg.maskKind = 'paper_mat';
        cfg.color = '#FFFFFF';
        cfg.opacity = 1.0;
        cfg.maskRegion = /self/i.test(promptLower) ? 'bottom_right_pip' : (/sidebar|toolbar|chrome|streak/i.test(promptLower) ? 'top_and_bottom_chrome' : 'bottom_half');
        cfg.headline = /self/i.test(promptLower) ? 'Self-View Covered' : (/streak/i.test(promptLower) ? 'Streak Counter Veiled' : 'Paper Mat Active');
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
    const pillarInfo = getPillarForShim({ pillar: template.pillar || best.pillar, shim });

    const tile = {
      id,
      label,
      subtitle: '',
      icon: best.icon || 'sparkles',
      pillar: pillarInfo.pillar,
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
    const solshim = toSolShimV2(tile, app, {
      version: '2.0.0',
      originalPrompt: cleanPrompt,
      refinementHistory: [],
      createdAt,
      lockedParams: []
    });

    const draft = {
      supported: true,
      receiptStatus: 'Previewed',
      tile,
      solshim,
      pillar: pillarInfo,
      dataFlowPolicy: capsInfo.dataFlowPolicy,
      matchedRecipe: best.name,
      capabilities: capsInfo.list,
      capabilitySummary: capsInfo,
      liveControls,
      verification,
      revision: 1,
      diffSummary: `Initial v1 · [${pillarInfo.tag}] ${label} (${tile.subtitle})`,
      lockedParams: [],
      appId: app.id,
      originalPrompt: cleanPrompt,
      refinementHistory: [],
      createdAt,
      summary: `[${pillarInfo.tag}] ${label} for ${app.name} — ${tile.subtitle}`
    };
    draft.history = [deepClone({ revision: 1, tile, solshim, liveControls, diffSummary: draft.diffSummary })];
    return draft;
  }

  /**
   * Stateful Multi-Turn Conversational Refinement (`refine`) across all 4 Universal I/O Pillars + Optics.
   * Preserves `lockedParams` (including `spatialBounds` from Draw-on-Glass!).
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

    if (shim.type === 'voice_commander' || shim.type === 'spatial_lasso') {
      if (/\b(lasso|circle|bulk)\b/i.test(lower)) {
        trySet('inputMode', () => { cfg.inputMode = 'spatial_lasso'; }, 'modality → Spatial Bulk-Lasso');
      } else if (/\b(voice|speak|mic)\b/i.test(lower)) {
        trySet('inputMode', () => { cfg.inputMode = 'voice_commander'; }, 'modality → Voice Commander');
      }
      // Visual Staging is a non-disableable OS invariant (`requireStaging` stays true!)
      cfg.requireStaging = true;
    } else if (shim.type === 'view_transform') {
      const bMatch = cleanDelta.match(/(\d)\s*(?:bullet|point)/i);
      if (bMatch) {
        const b = clamp(parseInt(bMatch[1], 10), 2, 5);
        trySet('bulletCount', () => { cfg.bulletCount = b; }, `bullets → ${b}`);
      }
      if (/\b(compact|shorter|brief|smaller)\b/i.test(lower)) {
        trySet('density', () => { cfg.density = 'compact'; }, 'density → compact');
      } else if (/\b(detail|deeper|longer|full)\b/i.test(lower)) {
        trySet('density', () => { cfg.density = 'detailed'; }, 'density → detailed');
      }
      if (/\b(bottom|lower)\b/i.test(lower)) {
        if (!locked.has('spatialBounds')) {
          trySet('dockPosition', () => { cfg.dockPosition = 'bottom_card'; delete cfg.boundsPct; }, 'docked to bottom');
        } else {
          keptLocked.push('spatialBounds');
        }
      } else if (/\b(top|upper)\b/i.test(lower)) {
        if (!locked.has('spatialBounds')) {
          trySet('dockPosition', () => { cfg.dockPosition = 'top_card'; delete cfg.boundsPct; }, 'docked to top');
        } else {
          keptLocked.push('spatialBounds');
        }
      }
    } else if (shim.type === 'micro_applet') {
      if (/\b(compact|smaller|slim|mini)\b/i.test(lower)) {
        trySet('compactMode', () => { cfg.compactMode = true; }, 'compact card ON');
      } else if (/\b(expand|full|larger)\b/i.test(lower)) {
        trySet('compactMode', () => { cfg.compactMode = false; }, 'full card layout');
      }
      if (/\b(top|upper)\b/i.test(lower)) {
        if (!locked.has('spatialBounds')) {
          trySet('dockPosition', () => { cfg.dockPosition = 'top_card'; delete cfg.boundsPct; }, 'docked to top');
        } else {
          keptLocked.push('spatialBounds');
        }
      } else if (/\b(bottom|lower)\b/i.test(lower)) {
        if (!locked.has('spatialBounds')) {
          trySet('dockPosition', () => { cfg.dockPosition = 'bottom_card'; delete cfg.boundsPct; }, 'docked to bottom');
        } else {
          keptLocked.push('spatialBounds');
        }
      }
      if (/\b(keep|persist|across\s*apps|pin\s*globally)\b/i.test(lower)) {
        trySet('keepAcrossApps', () => { cfg.keepAcrossApps = true; }, 'persists across apps');
      }
    } else if (shim.type === 'cross_app_pipe') {
      if (/\banki\b/i.test(lower)) {
        trySet('targetSink', () => { cfg.targetSink = 'anki'; cfg.sinks = ['anki', ...(cfg.saveToMemory !== false ? ['memory_vault'] : [])]; }, 'destination → Anki');
      } else if (/\btodoist\b/i.test(lower)) {
        trySet('targetSink', () => { cfg.targetSink = 'todoist'; cfg.sinks = ['todoist', ...(cfg.saveToMemory !== false ? ['memory_vault'] : [])]; }, 'destination → Todoist');
      } else if (/\bcalendar\b/i.test(lower)) {
        trySet('targetSink', () => { cfg.targetSink = 'calendar'; cfg.sinks = ['calendar', ...(cfg.saveToMemory !== false ? ['memory_vault'] : [])]; }, 'destination → Calendar');
      }
      if (/\b(memory|vault)\b/i.test(lower)) {
        const disable = /\b(no|without|skip|disable)\s+(memory|vault)\b/i.test(lower);
        trySet('saveToMemory', () => {
          cfg.saveToMemory = !disable;
          const base = Array.isArray(cfg.sinks) ? cfg.sinks.filter((s) => s !== 'memory_vault') : [cfg.targetSink || 'anki'];
          cfg.sinks = disable ? (base.length ? base : [cfg.targetSink || 'anki']) : [...new Set([...base, 'memory_vault'])];
        }, disable ? 'Memory Vault OFF' : '+ Personal Memory Vault');
      }
    } else if (shim.type === 'light_ring') {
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

    // Additive composition ("also add a 10m timer", "plus quiet DND")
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

    // Universal executable safety & privacy refinements across ALL shim types
    if (/\b(dry[-\s]?run|preview\s*only|no\s*auto[-\s]?commit|simulate\s*only)\b/i.test(lower)) {
      trySet('dryRunOnly', () => {
        cfg.dryRunOnly = true;
        cfg.requireStaging = true;
      }, 'dry-run preview only (ON)');
    }
    if (/\b((?:strict\s+)?local[-\s]?only|offline\s*only|no\s*cloud|block\s*cloud|local[-\s]?first)\b/i.test(lower)) {
      trySet('strictLocalOnly', () => {
        cfg.strictLocalOnly = true;
        cfg.allowCloudAi = false;
        if (shim.type === 'cross_app_pipe' && cfg.saveToMemory !== true) {
          cfg.saveToMemory = false;
        }
        if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.setPrivacyMode === 'function') {
          window.SolOSArtifact.setPrivacyMode('local_strict');
        }
      }, 'strict local-only (cloud AI blocked)');
    }
    const refineRule = parseTeachingRuleFromPrompt(cleanDelta, app.id);
    if (refineRule) {
      trySet('teachingRules', () => {
        cfg.teachingRules = Array.isArray(cfg.teachingRules) ? [...cfg.teachingRules, refineRule] : [refineRule];
        if (shim.type === 'quick_action') {
          cfg.actionKind = 'teaching_rule';
          cfg.teachingRule = refineRule;
        }
        if (typeof window !== 'undefined' && window.SolOSArtifact?.TeachingRulesStore?.addTeachingRule) {
          window.SolOSArtifact.TeachingRulesStore.addTeachingRule(refineRule);
        }
      }, `teaching rule: ${refineRule.label}`);
    }

    // Subtractive paper mat refinement on focus_mask (strictly honors lockedParams!)
    if (nextTile.shim.type === 'focus_mask' && /(paper\s*mat|cover\s*self|hide\s*self)/i.test(lower)) {
      const mCfg = nextTile.shim.config;
      trySet('maskKind', () => {
        mCfg.maskKind = 'paper_mat';
        mCfg.color = '#FFFFFF';
      }, 'Paper Mat (#FFFFFF)');
      trySet('opacity', () => {
        mCfg.opacity = 1.0;
      }, 'opacity → 100%');
      if (/self/i.test(lower)) {
        trySet('maskRegion', () => {
          mCfg.maskRegion = 'bottom_right_pip';
        }, 'region → self-view PiP');
      }
    }

    // ZERO silent prose-only "applied note" fallback: return honest Needs your action receipt!
    if (changes.length === 0 && keptLocked.length === 0) {
      const guidance = 'Not directly supported as a toggle — try Todoist Teaching Rules or adjust parameters directly.';
      return Object.assign(deepClone(baseDraft), {
        supported: false,
        unsupportedDelta: cleanDelta,
        receiptStatus: 'Needs your action',
        diffSummary: `Needs your action · ${guidance}`,
        receipt: {
          status: 'Needs your action',
          target: baseDraft.tile.label,
          summary: `${guidance} ("${cleanDelta.slice(0, 48)}")`,
          undoScope: 'NOT_APPLICABLE',
          timestampMs: Date.now()
        }
      });
    }

    nextTile.subtitle = computeSubtitle(nextTile);
    const verification = verifyShim(nextTile, app);
    const capsInfo = buildCapabilities(nextTile.shim, app);
    const liveControls = buildLiveControls(nextTile.shim);
    const pillarInfo = getPillarForShim(nextTile);
    const nextRev = (baseDraft.revision || 1) + 1;
    const refHistory = [...(baseDraft.refinementHistory || []), cleanDelta];
    const solshim = toSolShimV2(nextTile, app, {
      version: `2.${nextRev - 1}.0`,
      originalPrompt: baseDraft.originalPrompt || nextTile.prompt,
      refinementHistory: refHistory,
      createdAt: baseDraft.createdAt,
      lockedParams: [...locked]
    });

    const diffParts = [];
    if (changes.length) diffParts.push(changes.join(' · '));
    if (keptLocked.length) diffParts.push(`[LOCKED] kept ${keptLocked.join(', ')}`);
    const diffSummary = `v${nextRev}: ${diffParts.join(' — ')}`;

    const prevHistory = Array.isArray(baseDraft.history) ? deepClone(baseDraft.history) : [];
    prevHistory.push(deepClone({ revision: nextRev, tile: nextTile, solshim, liveControls, diffSummary }));

    return {
      supported: true,
      receiptStatus: 'Applied',
      tile: nextTile,
      solshim,
      pillar: pillarInfo,
      dataFlowPolicy: capsInfo.dataFlowPolicy,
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
      summary: `[${pillarInfo.tag}] ${nextTile.label} (v${nextRev}) — ${nextTile.subtitle}`
    };
  }

  window.SolOSAiComposer = {
    synthesize,
    refine,
    verify: verifyShim,
    toSolShimV1,
    toSolShimV2,
    buildLiveControls,
    buildCapabilities,
    buildDataFlowPolicy,
    getPillarForShim,
    isPackageHardExcluded,
    PILLAR_META,
    TIER_META,
    HARD_EXCLUDED_PACKAGES
  };
})();
