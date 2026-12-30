/**
 * Pillar 3: Bounded-Card MicroApplet Sandbox Engine (Sol:OS Web LivePaper Simulator)
 *
 * Breaks through the Malleability Ceiling with a strictly declarative, zero-eval()
 * state-machine interpreter & Sol:OS monochrome bounded-card renderer.
 *
 * Hardware Target: Daylight DC1 LivePaper 60-120Hz reflective LCD, 8-bit grayscale
 * (--os-0..--os-1000). ZERO EPD / E-Ink workarounds.
 *
 * Public API:
 *   window.SolOSIOApplet = {
 *     openApplet(appletIdOrSpec, api, customBounds?),
 *     closeApplet(appletId?),
 *     renderActiveApplets(container, state, api),
 *     synthesizeAppletFromPrompt(prompt, appId),
 *     getAppletCatalog(appId?),
 *     validateSpec(spec),
 *     reduceAction(spec, state, actionId, payload),
 *     evaluateComputed(spec, state),
 *     getActiveApplets(),
 *     updateAppletBounds(appletId, boundsPct),
 *     dispatchAppletAction(appletId, actionId, payload, api)
 *   }
 */
(function (root) {
  'use strict';

  const SANDBOX_LIMITS = Object.freeze({
    maxStateVars: 20,
    maxWidgets: 32,
    maxActions: 32,
    maxOpsPerAction: 8,
    maxHistoryLength: 32,
    maxChecklistItems: 12,
    maxStringLength: 280,
    maxReducerMs: 100,
    maxCardWidthDp: 340,
    maxCardHeightDp: 280,
    minTickIntervalMs: 500
  });

  const ALLOWED_WIDGET_TYPES = new Set([
    'metric',
    'sparkline',
    'stepper',
    'slider',
    'checklist',
    'segment_bar',
    'button_row'
  ]);

  const ALLOWED_REDUCER_OPS = new Set([
    'set',
    'increment',
    'decrement',
    'clamp',
    'toggle',
    'append_history',
    'reset',
    'emit_bridge'
  ]);

  const ALLOWED_BRIDGE_INTENTS = new Set([
    'media.seek',
    'media.set_tempo',
    'media.play_pause',
    'anki.synthesize_mnemonic',
    'anki.next_card',
    'pipe.capture_todoist',
    'pipe.append_memory',
    'chat.inject_prompt',
    'host.toast',
    'host.clipboard'
  ]);

  const FORBIDDEN_TOKENS = [
    'eval(',
    'new function',
    'javascript:',
    '<script',
    'action_refresh_screen',
    'actionrefreshscreen',
    'epdwaveform',
    'einkflash',
    'fetch(',
    'xmlhttprequest',
    'websocket'
  ];

  // ---------------------------------------------------------------------------
  // Utilities
  // ---------------------------------------------------------------------------

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function deepClone(obj) {
    return JSON.parse(JSON.stringify(obj));
  }

  function nowMs() {
    if (typeof performance !== 'undefined' && typeof performance.now === 'function') {
      return performance.now();
    }
    return Date.now();
  }

  function formatMMSS(totalSec) {
    const s = Math.max(0, Math.floor(Number(totalSec) || 0));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${String(m).padStart(2, '0')}:${String(r).padStart(2, '0')}`;
  }

  function clampNumber(val, def) {
    let n = Number(val);
    if (!Number.isFinite(n)) n = 0;
    if (def && def.min != null) n = Math.max(Number(def.min), n);
    if (def && def.max != null) n = Math.min(Number(def.max), n);
    return n;
  }

  function isGrayscaleHex(hex) {
    if (typeof hex !== 'string') return false;
    const u = hex.trim().toUpperCase();
    if (u === '#DCD5C9') return true;
    if (!/^#[0-9A-F]{6}$/.test(u)) return false;
    const r = parseInt(u.slice(1, 3), 16);
    const g = parseInt(u.slice(3, 5), 16);
    const b = parseInt(u.slice(5, 7), 16);
    return Math.abs(r - g) <= 2 && Math.abs(g - b) <= 2;
  }

  function truncateString(val) {
    const s = val == null ? '' : String(val);
    return s.length > SANDBOX_LIMITS.maxStringLength
      ? s.slice(0, SANDBOX_LIMITS.maxStringLength)
      : s;
  }

  function clampBoundsPct(bounds) {
    if (!bounds || typeof bounds !== 'object') return null;
    const rawW = Number(bounds.w);
    const rawH = Number(bounds.h);
    const rawX = Number(bounds.x);
    const rawY = Number(bounds.y);
    const s = (rawW > 1 || rawH > 1 || rawX > 1 || rawY > 1) ? 0.01 : 1;
    const w = Math.max(0.42, Math.min(0.90, Number.isFinite(rawW) && rawW > 0 ? rawW * s : 0.84));
    let h = Math.max(0.14, Math.min(0.58, Number.isFinite(rawH) && rawH > 0 ? rawH * s : 0.40));
    if (w * h > 0.35) {
      h = Math.max(0.14, Number((0.35 / w).toFixed(3)));
    }
    const x = Math.max(0.03, Math.min(0.97 - w, Number.isFinite(rawX) ? rawX * s : (1 - w) / 2));
    const y = Math.max(0.08, Math.min(0.96 - h, Number.isFinite(rawY) ? rawY * s : 0.46));
    return { x, y, w, h };
  }

  function cssEscape(val) {
    const s = String(val == null ? '' : val);
    if (typeof CSS !== 'undefined' && typeof CSS.escape === 'function') {
      return CSS.escape(s);
    }
    return s.replace(/[^a-zA-Z0-9_-]/g, '\\$&');
  }

  // ---------------------------------------------------------------------------
  // Built-in Flagship MicroApplet Specs (4 Flagship + Custom Synthesis)
  // ---------------------------------------------------------------------------

  function createDefaultBudget() {
    return {
      maxStateVars: SANDBOX_LIMITS.maxStateVars,
      maxWidgets: SANDBOX_LIMITS.maxWidgets,
      maxActions: SANDBOX_LIMITS.maxActions,
      maxOpsPerAction: SANDBOX_LIMITS.maxOpsPerAction,
      maxHistoryLength: SANDBOX_LIMITS.maxHistoryLength,
      maxReducerMs: SANDBOX_LIMITS.maxReducerMs,
      maxCardWidthDp: SANDBOX_LIMITS.maxCardWidthDp,
      maxCardHeightDp: SANDBOX_LIMITS.maxCardHeightDp,
      allowEval: false,
      allowRawNetwork: false,
      forbidExternalBridgesInTimers: true,
      colorTokenPolicy: 'solos_grayscale_strict'
    };
  }

  function buildFlagshipCatalog() {
    return [
      // 1. Spotify — A–B Practice Section Looper & Tempo Trainer
      {
        schemaVersion: 'solshim/2.0',
        id: 'spotify_ab_looper',
        appId: 'spotify',
        packageName: 'com.spotify.music',
        pillar: 'applet',
        title: 'A–B Practice Looper',
        subtitle: 'Section loop · Tempo · Reps',
        description: 'Interactive A–B section looper, waveform scrubber, 0.75×–1.25× tempo bar & rep counter.',
        sandboxBudget: createDefaultBudget(),
        boundsDp: { width: 328, height: 268 },
        defaultBoundsPct: { x: 0.09, y: 0.38, w: 0.82, h: 0.425 },
        tickIntervalMs: 1000,
        tickAction: 'on_tick',
        state: {
          loopA: { type: 'number', initial: 180, min: 0, max: 1039 },
          loopB: { type: 'number', initial: 240, min: 0, max: 1039 },
          cursor: { type: 'number', initial: 214, min: 0, max: 1039 },
          loopActive: { type: 'boolean', initial: true },
          tempo: { type: 'string', initial: '1.0×' },
          reps: { type: 'number', initial: 4, min: 0, max: 999 }
        },
        computed: {
          spanSec: { op: 'diff', a: 'loopB', b: 'loopA' },
          loopBadge: { op: 'ternary', cond: 'loopActive', whenTrue: 'LOOPING A↔B', whenFalse: 'PAUSED' }
        },
        widgets: [
          {
            type: 'metric',
            label: 'Section Playhead',
            stateKey: 'cursor',
            format: 'mmss',
            secondaryFormat: 'ab_range',
            badgeComputedKey: 'loopBadge'
          },
          {
            type: 'slider',
            variant: 'ab_waveform',
            label: 'A–B Waveform',
            stateKey: 'cursor',
            markerAKey: 'loopA',
            markerBKey: 'loopB',
            min: 0,
            max: 1039,
            changeAction: 'scrub_cursor'
          },
          {
            type: 'button_row',
            buttons: [
              { label: 'Set A', action: 'set_a', style: 'secondary' },
              { label: 'Set B', action: 'set_b', style: 'secondary' },
              { label: 'Loop A↔B', action: 'toggle_loop', style: 'primary', activeStateKey: 'loopActive' },
              { label: '↺ A', action: 'jump_a', style: 'ghost' }
            ]
          },
          {
            type: 'segment_bar',
            label: 'Practice Tempo',
            stateKey: 'tempo',
            selectAction: 'set_tempo',
            options: ['0.75×', '0.9×', '1.0×', '1.25×']
          },
          {
            type: 'stepper',
            label: 'Practice Reps',
            stateKey: 'reps',
            unit: 'reps',
            decrementAction: 'dec_reps',
            incrementAction: 'inc_reps'
          }
        ],
        actions: {
          on_tick: [
            {
              op: 'increment',
              target: 'cursor',
              delta: 1,
              when: { stateKey: 'loopActive', equals: true },
              wrapIfGtState: 'loopB',
              wrapToState: 'loopA',
              onWrapIncrement: 'reps',
              onWrapBridge: 'media.seek'
            }
          ],
          scrub_cursor: [
            { op: 'set', target: 'cursor', fromPayload: 'value' },
            { op: 'emit_bridge', intent: 'media.seek', payload: { positionSec: '{{cursor}}' } }
          ],
          set_a: [
            { op: 'set', target: 'loopA', fromState: 'cursor' },
            { op: 'emit_bridge', intent: 'host.toast', payload: { message: 'Loop A pinned at {{loopA}}s' } }
          ],
          set_b: [
            { op: 'set', target: 'loopB', fromState: 'cursor' },
            { op: 'emit_bridge', intent: 'host.toast', payload: { message: 'Loop B pinned at {{loopB}}s' } }
          ],
          jump_a: [
            { op: 'set', target: 'cursor', fromState: 'loopA' },
            { op: 'emit_bridge', intent: 'media.seek', payload: { positionSec: '{{cursor}}' } }
          ],
          toggle_loop: [
            { op: 'toggle', target: 'loopActive' },
            { op: 'emit_bridge', intent: 'media.play_pause', payload: { loopActive: '{{loopActive}}' } }
          ],
          set_tempo: [
            { op: 'set', target: 'tempo', fromPayload: 'value' },
            { op: 'emit_bridge', intent: 'media.set_tempo', payload: { tempo: '{{tempo}}' } }
          ],
          inc_reps: [{ op: 'increment', target: 'reps', delta: 1 }],
          dec_reps: [{ op: 'decrement', target: 'reps', delta: 1 }]
        },
        bridgeIntents: ['media.seek', 'media.set_tempo', 'media.play_pause', 'host.toast']
      },

      // 2. Anki — Hesitation-Time Sparkline & Leech Coach
      {
        schemaVersion: 'solshim/2.0',
        id: 'anki_hesitation_coach',
        appId: 'anki',
        packageName: 'com.ichi2.anki',
        pillar: 'applet',
        title: 'Hesitation Sparkline',
        subtitle: 'Live reveal timer · Leech (>8s) · Mnemonic',
        description: 'Tracks live seconds-to-reveal per Anki card with monochrome SVG sparkline, >8s leech detector & 1-tap mnemonic coach.',
        sandboxBudget: createDefaultBudget(),
        boundsDp: { width: 332, height: 274 },
        defaultBoundsPct: { x: 0.09, y: 0.38, w: 0.82, h: 0.425 },
        tickIntervalMs: 1000,
        tickAction: 'on_tick',
        state: {
          currentSec: { type: 'number', initial: 5, min: 0, max: 180 },
          thresholdSec: { type: 'number', initial: 8, min: 2, max: 30 },
          timerRunning: { type: 'boolean', initial: true },
          cardPhase: { type: 'string', initial: 'CARD_SHOWN' },
          revealLogged: { type: 'boolean', initial: false },
          history: { type: 'history', initial: [3.2, 4.1, 2.8, 9.4, 5.0, 3.6, 11.2, 4.4, 6.1, 8.7] },
          mnemonicText: { type: 'string', initial: '' },
          leechesFixed: { type: 'number', initial: 1, min: 0, max: 999 }
        },
        computed: {
          isSlowCard: { op: 'gt_flag', source: 'currentSec', thresholdState: 'thresholdSec' },
          avgSec: { op: 'avg', source: 'history' },
          leechCount: { op: 'count_gt', source: 'history', threshold: 8 },
          statusBadge: {
            op: 'ternary',
            cond: 'isSlowCard',
            whenTrue: 'SLOW CARD / LEECH (>8s)',
            whenFalse: 'CRISP RECALL'
          }
        },
        widgets: [
          {
            type: 'metric',
            label: 'Seconds to Reveal',
            stateKey: 'currentSec',
            format: 'sec',
            badgeComputedKey: 'statusBadge',
            alertComputedKey: 'isSlowCard',
            metaComputedKey: 'avgSec',
            metaSuffix: 's avg · 10 cards'
          },
          {
            type: 'sparkline',
            label: 'Last 10 Cards Hesitation (Dashed = 8s Leech)',
            stateKey: 'history',
            threshold: 8,
            unit: 's'
          },
          {
            type: 'button_row',
            buttons: [
              { label: 'Log Reveal', action: 'log_reveal', style: 'secondary' },
              { label: 'Synthesize Mnemonic', action: 'synth_mnemonic', style: 'primary' },
              { label: 'Next Card', action: 'next_card', style: 'ghost' }
            ]
          },
          {
            type: 'metric',
            label: 'Mnemonic Coach',
            stateKey: 'mnemonicText',
            format: 'plain',
            hideWhenEmpty: true
          }
        ],
        actions: {
          on_tick: [
            {
              op: 'increment',
              target: 'currentSec',
              delta: 1,
              when: { stateKey: 'timerRunning', equals: true }
            }
          ],
          log_reveal: [
            { op: 'append_history', target: 'history', fromState: 'currentSec', maxLen: 10, when: { stateKey: 'revealLogged', equals: false } },
            { op: 'set', target: 'revealLogged', value: true },
            { op: 'set', target: 'cardPhase', value: 'ANSWER_REVEALED' },
            { op: 'set', target: 'timerRunning', value: false },
            { op: 'emit_bridge', intent: 'host.toast', payload: { message: 'Applied · Hesitation logged (ANSWER_REVEALED)' } }
          ],
          grade_card: [
            { op: 'append_history', target: 'history', fromState: 'currentSec', maxLen: 10, when: { stateKey: 'revealLogged', equals: false } },
            { op: 'set', target: 'revealLogged', value: true },
            { op: 'set', target: 'cardPhase', value: 'GRADED' },
            { op: 'set', target: 'timerRunning', value: false },
            { op: 'emit_bridge', intent: 'host.toast', payload: { message: 'Applied · Card graded (GRADED)' } }
          ],
          synth_mnemonic: [
            { op: 'increment', target: 'leechesFixed', delta: 1 },
            {
              op: 'emit_bridge',
              intent: 'anki.synthesize_mnemonic',
              payload: { elapsedSec: '{{currentSec}}' }
            }
          ],
          next_card: [
            { op: 'append_history', target: 'history', fromState: 'currentSec', maxLen: 10, when: { stateKey: 'revealLogged', equals: false } },
            { op: 'set', target: 'currentSec', value: 0 },
            { op: 'set', target: 'revealLogged', value: false },
            { op: 'set', target: 'cardPhase', value: 'CARD_SHOWN' },
            { op: 'set', target: 'timerRunning', value: true },
            { op: 'set', target: 'mnemonicText', value: '' },
            { op: 'emit_bridge', intent: 'anki.next_card', payload: {} }
          ]
        },
        bridgeIntents: ['anki.synthesize_mnemonic', 'anki.next_card', 'host.toast']
      },

      // 3. Zoom — Live Coaching Agenda & Action-Item Card
      {
        schemaVersion: 'solshim/2.0',
        id: 'zoom_coaching_agenda',
        appId: 'zoom',
        packageName: 'us.zoom.videomeetings',
        pillar: 'applet',
        title: 'Coaching Agenda',
        subtitle: 'Rachel · 45m Time-Box · Todoist Bridge',
        description: '3-item time-boxed coaching agenda, live talking-time balance toggle & 1-tap Capture Action → Todoist pipe.',
        sandboxBudget: createDefaultBudget(),
        boundsDp: { width: 332, height: 278 },
        defaultBoundsPct: { x: 0.09, y: 0.38, w: 0.82, h: 0.425 },
        tickIntervalMs: 0,
        tickAction: '',
        state: {
          agenda: {
            type: 'checklist',
            initial: [
              { id: 'a1', label: 'Q3 Product Clarity & Decision', minutes: 15, progressPct: 100, done: true },
              { id: 'a2', label: 'DC1 Light Ring & Universal I/O Review', minutes: 15, progressPct: 60, done: false },
              { id: 'a3', label: 'Commitments & Next-Week Actions', minutes: 15, progressPct: 10, done: false }
            ]
          },
          talkBalance: { type: 'string', initial: 'Balanced' },
          capturedCount: { type: 'number', initial: 0, min: 0, max: 99 },
          actionTitle: { type: 'string', initial: 'Send Universal I/O demo recap to Rachel by Fri' }
        },
        computed: {
          progress: { op: 'count_done', source: 'agenda' },
          balanceCaption: {
            op: 'lookup',
            source: 'talkBalance',
            map: {
              Rachel: 'Rachel 65% · You 35%',
              Balanced: 'Rachel 50% · You 50%',
              You: 'Rachel 35% · You 65%'
            }
          }
        },
        widgets: [
          {
            type: 'metric',
            label: 'Rachel Session Progress',
            computedKey: 'progress',
            format: 'plain',
            badgeComputedKey: 'balanceCaption'
          },
          {
            type: 'checklist',
            label: 'Time-Boxed Agenda',
            stateKey: 'agenda',
            showTimeBox: true,
            toggleAction: 'toggle_agenda'
          },
          {
            type: 'segment_bar',
            label: 'Talking-Time Balance',
            stateKey: 'talkBalance',
            selectAction: 'set_balance',
            options: ['Rachel', 'Balanced', 'You']
          },
          {
            type: 'button_row',
            buttons: [
              { label: 'Capture Action → Todoist', action: 'capture_todoist', style: 'primary' },
              { label: 'Log Memory', action: 'save_memory', style: 'secondary' }
            ]
          }
        ],
        actions: {
          toggle_agenda: [
            { op: 'toggle', target: 'agenda', fromPayloadIndex: true }
          ],
          set_balance: [
            { op: 'set', target: 'talkBalance', fromPayload: 'value' }
          ],
          capture_todoist: [
            { op: 'increment', target: 'capturedCount', delta: 1 },
            {
              op: 'emit_bridge',
              intent: 'pipe.capture_todoist',
              payload: {
                title: '{{actionTitle}}',
                sourceApp: 'zoom',
                contact: 'Rachel',
                talkBalance: '{{talkBalance}}'
              }
            }
          ],
          save_memory: [
            {
              op: 'emit_bridge',
              intent: 'pipe.append_memory',
              payload: {
                entity: 'Rachel',
                note: 'Coaching session ({{talkBalance}}): {{actionTitle}}'
              }
            }
          ]
        },
        bridgeIntents: ['pipe.capture_todoist', 'pipe.append_memory', 'host.toast']
      },

      // 4. ChatGPT — Framing Comparator & Prompt Pinboard
      {
        schemaVersion: 'solshim/2.0',
        id: 'chatgpt_framing_board',
        appId: 'chatgpt',
        packageName: 'com.openai.chatgpt',
        pillar: 'applet',
        title: 'Framing Pinboard',
        subtitle: 'Reusable persona lenses · Compare · 1-Tap Inject',
        description: 'Switch between saved analytical lenses, compare framings side-by-side & 1-tap inject directly into ChatGPT.',
        sandboxBudget: createDefaultBudget(),
        boundsDp: { width: 332, height: 246 },
        defaultBoundsPct: { x: 0.09, y: 0.42, w: 0.82, h: 0.40 },
        tickIntervalMs: 0,
        tickAction: '',
        state: {
          activeLens: { type: 'string', initial: '3-Bullet Exec' },
          compareMode: { type: 'boolean', initial: false },
          injectedCount: { type: 'number', initial: 0, min: 0, max: 99 }
        },
        computed: {
          lensRubric: {
            op: 'lookup',
            source: 'activeLens',
            map: {
              '3-Bullet Exec': 'Output strictly 3 bullets: Decision, Core Trade-off, Immediate Next Step (<=60 words).',
              'Socratic Coach': 'Do not answer yet—ask 3 sharp questions exposing hidden assumptions in my framing.',
              'First-Principles Crit': 'Deconstruct from physical/system constraints and steel-man the strongest objection.'
            }
          },
          compareRubric: {
            op: 'lookup',
            source: 'activeLens',
            map: {
              '3-Bullet Exec': 'Alt [First-Principles Crit]: Challenge assumptions before recommending a decision.',
              'Socratic Coach': 'Alt [3-Bullet Exec]: Skip questions and give a decisive 3-bullet call.',
              'First-Principles Crit': 'Alt [Socratic Coach]: Guide discovery through 3 probing questions instead of critique.'
            }
          },
          modeBadge: {
            op: 'ternary',
            cond: 'compareMode',
            whenTrue: 'COMPARE: 2 LENSES',
            whenFalse: 'SINGLE LENS'
          }
        },
        widgets: [
          {
            type: 'segment_bar',
            label: 'Reusable Persona / Output Lens',
            stateKey: 'activeLens',
            selectAction: 'select_lens',
            options: ['3-Bullet Exec', 'Socratic Coach', 'First-Principles Crit']
          },
          {
            type: 'metric',
            label: 'Active Framing Rubric',
            computedKey: 'lensRubric',
            format: 'plain',
            badgeComputedKey: 'modeBadge',
            compareComputedKey: 'compareRubric',
            compareFlagStateKey: 'compareMode'
          },
          {
            type: 'button_row',
            buttons: [
              { label: 'Compare Lenses', action: 'toggle_compare', style: 'secondary', activeStateKey: 'compareMode' },
              { label: 'Inject Lens → Chat', action: 'inject_prompt', style: 'primary' }
            ]
          }
        ],
        actions: {
          select_lens: [
            { op: 'set', target: 'activeLens', fromPayload: 'value' }
          ],
          toggle_compare: [
            { op: 'toggle', target: 'compareMode' }
          ],
          inject_prompt: [
            { op: 'increment', target: 'injectedCount', delta: 1 },
            {
              op: 'emit_bridge',
              intent: 'chat.inject_prompt',
              payload: {
                lens: '{{activeLens}}',
                compareMode: '{{compareMode}}'
              }
            }
          ]
        },
        bridgeIntents: ['chat.inject_prompt', 'host.toast']
      }
    ];
  }

  const BUILTIN_CATALOG = buildFlagshipCatalog();

  function findBuiltinById(id) {
    if (!id) return null;
    const key = String(id).trim().toLowerCase();
    const hit = BUILTIN_CATALOG.find((s) => s.id === key);
    return hit ? deepClone(hit) : null;
  }

  // ---------------------------------------------------------------------------
  // Static Validator (<5ms budget & safety gate — ZERO eval())
  // ---------------------------------------------------------------------------

  function validateSpec(rawSpec) {
    const errors = [];
    const warnings = [];
    if (!rawSpec || typeof rawSpec !== 'object') {
      return { valid: false, errors: ['MicroApplet spec must be an object'], warnings };
    }

    const spec = rawSpec.microApplet && typeof rawSpec.microApplet === 'object'
      ? rawSpec.microApplet
      : rawSpec;

    // 1. Scan raw JSON for forbidden script / eval / EPD / raw network tokens
    const rawStr = JSON.stringify(spec).toLowerCase();
    for (const tok of FORBIDDEN_TOKENS) {
      if (rawStr.includes(tok)) {
        errors.push(`Forbidden unsafe/EPD token detected: ${tok}`);
      }
    }

    // 2. Sandbox budget invariants
    const budget = spec.sandboxBudget || {};
    if (budget.allowEval === true) errors.push('sandboxBudget.allowEval MUST be false');
    if (budget.allowRawNetwork === true) errors.push('sandboxBudget.allowRawNetwork MUST be false');
    if (budget.forbidExternalBridgesInTimers === false) {
      errors.push('sandboxBudget.forbidExternalBridgesInTimers MUST be true');
    }
    if (spec.boundsDp) {
      if (spec.boundsDp.width > SANDBOX_LIMITS.maxCardWidthDp || spec.boundsDp.height > SANDBOX_LIMITS.maxCardHeightDp) {
        warnings.push(`Card bounds clamped to <= ${SANDBOX_LIMITS.maxCardWidthDp}x${SANDBOX_LIMITS.maxCardHeightDp}dp`);
      }
    }

    // 3. State variables
    const stateSchema = spec.state && typeof spec.state === 'object' ? spec.state : {};
    const stateKeys = Object.keys(stateSchema);
    if (stateKeys.length > SANDBOX_LIMITS.maxStateVars) {
      errors.push(`State variable count ${stateKeys.length} exceeds ceiling ${SANDBOX_LIMITS.maxStateVars}`);
    }
    const declaredState = new Set(stateKeys);
    for (const k of stateKeys) {
      const def = stateSchema[k];
      if (!def || typeof def !== 'object') {
        errors.push(`State '${k}' must be a typed descriptor`);
        continue;
      }
      if (!['number', 'boolean', 'string', 'history', 'checklist'].includes(def.type)) {
        errors.push(`Unsupported state type '${def.type}' for '${k}'`);
      }
      if (def.type === 'history' && Array.isArray(def.initial) && def.initial.length > SANDBOX_LIMITS.maxHistoryLength) {
        errors.push(`History '${k}' exceeds max length ${SANDBOX_LIMITS.maxHistoryLength}`);
      }
    }

    // 4. Bridge allowlist
    const declaredBridges = new Set();
    if (Array.isArray(spec.bridgeIntents)) {
      for (const intent of spec.bridgeIntents) {
        if (!ALLOWED_BRIDGE_INTENTS.has(intent)) {
          errors.push(`Disallowed bridge intent: ${intent}`);
        } else {
          declaredBridges.add(intent);
        }
      }
    }

    // 5. Widgets
    const widgets = Array.isArray(spec.widgets) ? spec.widgets : [];
    if (widgets.length === 0) errors.push('MicroApplet must declare at least 1 widget');
    if (widgets.length > SANDBOX_LIMITS.maxWidgets) {
      errors.push(`Widget count ${widgets.length} exceeds ceiling ${SANDBOX_LIMITS.maxWidgets}`);
    }
    widgets.forEach((w, idx) => {
      if (!w || typeof w !== 'object') {
        errors.push(`Widget[${idx}] must be an object`);
        return;
      }
      if (!ALLOWED_WIDGET_TYPES.has(w.type)) {
        errors.push(`Unsupported widget type '${w.type}' at index ${idx}`);
      }
      if (w.stateKey && !declaredState.has(w.stateKey)) {
        errors.push(`Widget[${idx}] references undeclared stateKey '${w.stateKey}'`);
      }
      if (w.color && !isGrayscaleHex(w.color)) {
        errors.push(`Widget[${idx}] violates Sol:OS grayscale token lock: ${w.color}`);
      }
    });

    // 6. Actions & reducer ops
    const actions = spec.actions && typeof spec.actions === 'object' ? spec.actions : {};
    const actionKeys = Object.keys(actions);
    if (actionKeys.length > SANDBOX_LIMITS.maxActions) {
      errors.push(`Action count ${actionKeys.length} exceeds ceiling ${SANDBOX_LIMITS.maxActions}`);
    }
    for (const aKey of actionKeys) {
      const ops = actions[aKey];
      if (!Array.isArray(ops)) {
        errors.push(`Action '${aKey}' must be an array of reducer ops`);
        continue;
      }
      if (ops.length > SANDBOX_LIMITS.maxOpsPerAction) {
        errors.push(`Action '${aKey}' exceeds maxOpsPerAction (${ops.length} > ${SANDBOX_LIMITS.maxOpsPerAction})`);
      }
      ops.forEach((opObj, idx) => {
        if (!opObj || typeof opObj !== 'object') {
          errors.push(`Action '${aKey}' op[${idx}] must be an object`);
          return;
        }
        if (!ALLOWED_REDUCER_OPS.has(opObj.op)) {
          errors.push(`Action '${aKey}' uses disallowed reducer op '${opObj.op}'`);
        }
        if (opObj.op === 'emit_bridge') {
          if (!ALLOWED_BRIDGE_INTENTS.has(opObj.intent)) {
            errors.push(`Action '${aKey}' emits disallowed bridge intent '${opObj.intent}'`);
          } else if (!declaredBridges.has(opObj.intent)) {
            errors.push(`Action '${aKey}' emits undeclared bridge intent '${opObj.intent}' missing from spec.bridgeIntents[]`);
          }
        } else {
          if (opObj.onWrapBridge) {
            if (!ALLOWED_BRIDGE_INTENTS.has(opObj.onWrapBridge)) {
              errors.push(`Action '${aKey}' uses disallowed onWrapBridge '${opObj.onWrapBridge}'`);
            } else if (!declaredBridges.has(opObj.onWrapBridge)) {
              errors.push(`Action '${aKey}' uses undeclared onWrapBridge '${opObj.onWrapBridge}' missing from spec.bridgeIntents[]`);
            }
          }
          if (opObj.op !== 'reset' && !declaredState.has(opObj.target)) {
            errors.push(`Action '${aKey}' targets undeclared state '${opObj.target}'`);
          }
        }
      });
    }

    if (spec.tickAction) {
      const tickOps = actions[spec.tickAction];
      if (!Array.isArray(tickOps)) {
        errors.push(`tickAction '${spec.tickAction}' not found in actions`);
      } else {
        tickOps.forEach((opObj) => {
          if (!opObj || typeof opObj !== 'object') return;
          if (opObj.op === 'emit_bridge') {
            errors.push(`tickAction '${spec.tickAction}' forbids emit_bridge (forbidExternalBridgesInTimers)`);
          }
          if (opObj.onWrapBridge && opObj.onWrapBridge !== 'media.seek') {
            errors.push(`tickAction '${spec.tickAction}' forbids non-media.seek onWrapBridge '${opObj.onWrapBridge}'`);
          }
        });
      }
    }

    return { valid: errors.length === 0, errors, warnings };
  }

  // ---------------------------------------------------------------------------
  // Deterministic Initializer, Pure Computed Evaluator & Action Reducer
  // ---------------------------------------------------------------------------

  function createInitialState(spec) {
    const out = {};
    const schema = spec.state || {};
    for (const [k, def] of Object.entries(schema)) {
      if (def.type === 'number') {
        out[k] = clampNumber(def.initial ?? 0, def);
      } else if (def.type === 'boolean') {
        out[k] = Boolean(def.initial);
      } else if (def.type === 'history') {
        const src = Array.isArray(def.initial) ? def.initial : [];
        out[k] = src.slice(0, SANDBOX_LIMITS.maxHistoryLength).map((v) => Number(v) || 0);
      } else if (def.type === 'checklist') {
        const src = Array.isArray(def.initial) ? def.initial : [];
        out[k] = deepClone(src.slice(0, SANDBOX_LIMITS.maxChecklistItems));
      } else {
        out[k] = truncateString(def.initial ?? '');
      }
    }
    return out;
  }

  function evaluateComputed(spec, state) {
    const out = {};
    const defs = spec.computed || {};
    for (const [k, def] of Object.entries(defs)) {
      if (!def || typeof def !== 'object') continue;
      if (def.op === 'diff') {
        out[k] = Math.max(0, (Number(state[def.a]) || 0) - (Number(state[def.b]) || 0));
      } else if (def.op === 'avg') {
        const arr = Array.isArray(state[def.source]) ? state[def.source] : [];
        const avg = arr.length ? arr.reduce((a, b) => a + (Number(b) || 0), 0) / arr.length : 0;
        out[k] = Math.round(avg * 10) / 10;
      } else if (def.op === 'max') {
        const arr = Array.isArray(state[def.source]) ? state[def.source] : [];
        out[k] = arr.length ? Math.max(...arr.map((v) => Number(v) || 0)) : 0;
      } else if (def.op === 'count_gt') {
        const arr = Array.isArray(state[def.source]) ? state[def.source] : [];
        const th = Number(def.threshold ?? 8);
        out[k] = arr.filter((v) => Number(v) > th).length;
      } else if (def.op === 'count_done') {
        const arr = Array.isArray(state[def.source]) ? state[def.source] : [];
        const done = arr.filter((item) => item && item.done).length;
        out[k] = `${done}/${arr.length}`;
      } else if (def.op === 'gt_flag') {
        const val = Number(state[def.source]) || 0;
        const th = def.thresholdState ? Number(state[def.thresholdState]) : Number(def.threshold ?? 8);
        out[k] = val > th;
      } else if (def.op === 'ternary') {
        const cond = k in out ? Boolean(out[def.cond]) : (def.cond in out ? Boolean(out[def.cond]) : Boolean(state[def.cond]));
        out[k] = cond ? (def.whenTrue ?? 'ON') : (def.whenFalse ?? 'OFF');
      } else if (def.op === 'lookup') {
        const keyVal = String(state[def.source] ?? '');
        out[k] = (def.map && keyVal in def.map) ? def.map[keyVal] : (def.fallback ?? keyVal);
      }
    }
    return out;
  }

  function evaluateWhen(when, state) {
    if (!when || !when.stateKey) return true;
    const cur = state[when.stateKey];
    if ('equals' in when) return cur === when.equals;
    if ('gt' in when) return Number(cur) > Number(when.gt);
    if ('lt' in when) return Number(cur) < Number(when.lt);
    return true;
  }

  function interpolateTemplate(tpl, state, payload) {
    const out = {};
    if (!tpl || typeof tpl !== 'object') return out;
    for (const [k, raw] of Object.entries(tpl)) {
      if (typeof raw === 'string') {
        const exact = raw.match(/^\{\{\s*([a-zA-Z0-9_]+)\s*\}\}$/);
        if (exact) {
          const ref = exact[1];
          out[k] = ref in state ? state[ref] : (ref in payload ? payload[ref] : '');
        } else {
          out[k] = truncateString(
            raw.replace(/\{\{\s*([a-zA-Z0-9_]+)\s*\}\}/g, (_, ref) =>
              ref in state ? String(state[ref]) : (ref in payload ? String(payload[ref]) : '')
            )
          );
        }
      } else {
        out[k] = raw;
      }
    }
    return out;
  }

  function reduceAction(spec, currentState, actionId, payload) {
    const t0 = nowMs();
    if (!spec || !actionId) {
      return { ok: false, error: 'Spec or actionId missing', elapsedMs: 0, nextState: currentState, bridgeEmissions: [] };
    }
    const ops = spec.actions && spec.actions[actionId];
    if (!Array.isArray(ops)) {
      return { ok: false, error: `Unknown action: ${actionId}`, elapsedMs: nowMs() - t0, nextState: currentState, bridgeEmissions: [] };
    }
    if (ops.length > SANDBOX_LIMITS.maxOpsPerAction) {
      return { ok: false, error: `Action exceeds maxOpsPerAction (${SANDBOX_LIMITS.maxOpsPerAction})`, elapsedMs: nowMs() - t0, nextState: currentState, bridgeEmissions: [] };
    }

    const maxMs = Math.min(SANDBOX_LIMITS.maxReducerMs, spec.sandboxBudget?.maxReducerMs || SANDBOX_LIMITS.maxReducerMs);
    const nextState = deepClone(currentState || createInitialState(spec));
    const safePayload = payload && typeof payload === 'object' ? payload : {};
    const schema = spec.state || {};
    const bridgeEmissions = [];

    for (let i = 0; i < ops.length; i++) {
      if (nowMs() - t0 > maxMs) {
        return { ok: false, error: `Reducer exceeded ${maxMs}ms budget`, elapsedMs: nowMs() - t0, nextState: currentState, bridgeEmissions: [] };
      }
      const opObj = ops[i];
      if (!opObj || !evaluateWhen(opObj.when, nextState)) continue;

      const op = opObj.op;
      const target = opObj.target;
      const varDef = schema[target];

      if (op === 'set') {
        const val = opObj.fromState
          ? nextState[opObj.fromState]
          : (opObj.fromPayload ? safePayload[opObj.fromPayload] : opObj.value);
        if (varDef?.type === 'number') nextState[target] = clampNumber(val, varDef);
        else if (varDef?.type === 'boolean') nextState[target] = Boolean(val);
        else if (varDef?.type === 'string') nextState[target] = truncateString(val);
        else nextState[target] = val;
      } else if (op === 'increment') {
        const delta = opObj.fromPayload ? Number(safePayload[opObj.fromPayload] ?? 1) : Number(opObj.delta ?? 1);
        let next = (Number(nextState[target]) || 0) + delta;
        let wrapped = false;
        if (opObj.wrapIfGtState && opObj.wrapIfGtState in nextState) {
          const upper = Number(nextState[opObj.wrapIfGtState]);
          if (next > upper) {
            next = opObj.wrapToState ? Number(nextState[opObj.wrapToState]) : 0;
            wrapped = true;
          }
        }
        next = clampNumber(next, {
          min: opObj.min != null ? opObj.min : varDef?.min,
          max: opObj.max != null ? opObj.max : varDef?.max
        });
        nextState[target] = next;
        if (wrapped) {
          if (opObj.onWrapIncrement && opObj.onWrapIncrement in nextState) {
            nextState[opObj.onWrapIncrement] = clampNumber(
              (Number(nextState[opObj.onWrapIncrement]) || 0) + 1,
              schema[opObj.onWrapIncrement]
            );
          }
          const allowWrapBridge = opObj.onWrapBridge
            && ALLOWED_BRIDGE_INTENTS.has(opObj.onWrapBridge)
            && (!(spec.tickAction && actionId === spec.tickAction) || opObj.onWrapBridge === 'media.seek');
          if (allowWrapBridge) {
            bridgeEmissions.push({ intent: opObj.onWrapBridge, payload: { positionSec: next } });
          }
        }
      } else if (op === 'decrement') {
        const delta = Number(opObj.delta ?? 1);
        const next = clampNumber((Number(nextState[target]) || 0) - delta, {
          min: opObj.min != null ? opObj.min : varDef?.min,
          max: opObj.max != null ? opObj.max : varDef?.max
        });
        nextState[target] = next;
      } else if (op === 'clamp') {
        const raw = opObj.fromState
          ? Number(nextState[opObj.fromState])
          : (opObj.fromPayload ? Number(safePayload[opObj.fromPayload]) : Number(nextState[target]));
        nextState[target] = clampNumber(Number.isFinite(raw) ? raw : 0, {
          min: opObj.min != null ? opObj.min : varDef?.min,
          max: opObj.max != null ? opObj.max : varDef?.max
        });
      } else if (op === 'toggle') {
        if (varDef?.type === 'checklist' && Array.isArray(nextState[target])) {
          const idx = opObj.fromPayloadIndex ? Number(safePayload.index) : Number(opObj.itemIndex ?? safePayload.index);
          if (idx >= 0 && idx < nextState[target].length) {
            nextState[target][idx].done = !nextState[target][idx].done;
          }
        } else {
          nextState[target] = !Boolean(nextState[target]);
        }
      } else if (op === 'append_history') {
        if (!Array.isArray(nextState[target])) nextState[target] = [];
        const rawVal = opObj.fromState
          ? nextState[opObj.fromState]
          : (opObj.fromPayload ? safePayload[opObj.fromPayload] : opObj.value);
        const numVal = Number(rawVal);
        if (Number.isFinite(numVal)) {
          nextState[target].push(Math.round(numVal * 10) / 10);
          const maxLen = Math.max(1, Math.min(SANDBOX_LIMITS.maxHistoryLength, Number(opObj.maxLen) || 10));
          while (nextState[target].length > maxLen) nextState[target].shift();
        }
      } else if (op === 'reset') {
        const init = createInitialState(spec);
        if (!target || target === '*') {
          Object.assign(nextState, init);
        } else if (target in init) {
          nextState[target] = init[target];
        }
      } else if (op === 'emit_bridge') {
        if (spec.tickAction && actionId === spec.tickAction) {
          return { ok: false, error: 'Blocked emit_bridge inside tickAction (forbidExternalBridgesInTimers)', elapsedMs: nowMs() - t0, nextState: currentState, bridgeEmissions: [] };
        }
        if (!ALLOWED_BRIDGE_INTENTS.has(opObj.intent)) {
          return { ok: false, error: `Blocked disallowed bridge intent: ${opObj.intent}`, elapsedMs: nowMs() - t0, nextState: currentState, bridgeEmissions: [] };
        }
        bridgeEmissions.push({
          intent: opObj.intent,
          payload: interpolateTemplate(opObj.payload, nextState, safePayload)
        });
      } else {
        return { ok: false, error: `Disallowed reducer op: ${op}`, elapsedMs: nowMs() - t0, nextState: currentState, bridgeEmissions: [] };
      }
    }

    return { ok: true, error: null, elapsedMs: nowMs() - t0, nextState, bridgeEmissions };
  }

  // ---------------------------------------------------------------------------
  // Dynamic Plain-English Prompt -> MicroAppletSpec Synthesizer
  // ---------------------------------------------------------------------------

  function synthesizeAppletFromPrompt(prompt, appId) {
    const raw = String(prompt || '').trim();
    const p = raw.toLowerCase();
    const targetApp = String(appId || 'universal').toLowerCase();

    if (/\ba[\s–-]b\b|looper|loop section|tempo trainer|practice loop/.test(p)) {
      const spec = findBuiltinById('spotify_ab_looper');
      const tempoMatch = p.match(/(0\.75|0\.9|1\.0|1\.25)/);
      if (tempoMatch) spec.state.tempo.initial = `${tempoMatch[1]}×`;
      return spec;
    }

    if (/hesitation|sparkline|leech|mnemonic|how long each.*card|anki.*time|reveal time/.test(p)) {
      const spec = findBuiltinById('anki_hesitation_coach');
      const thMatch = p.match(/(\d{1,2})\s*s/);
      if (thMatch) {
        const th = Math.max(2, Math.min(30, Number(thMatch[1])));
        spec.state.thresholdSec.initial = th;
        spec.computed.leechCount.threshold = th;
        spec.computed.statusBadge.whenTrue = `SLOW CARD / LEECH (>${th}s)`;
        spec.widgets[1].threshold = th;
        spec.widgets[1].label = `Last 10 Cards Hesitation (Dashed = ${th}s Leech)`;
      }
      return spec;
    }

    if (/coaching agenda|session agenda|talking[\s-]?time|rachel.*agenda|meeting agenda/.test(p)) {
      return findBuiltinById('zoom_coaching_agenda');
    }

    if (/framing|pinboard|persona lens|socratic|prompt board|compare.*prompt/.test(p)) {
      return findBuiltinById('chatgpt_framing_board');
    }

    // Generalized: Lawyer / Editor Word Track Changes Clause Checklist MicroApplet
    if (/redline|clause|track changes|contract review|legal/.test(p)) {
      return {
        schemaVersion: 'solshim/2.0',
        id: 'custom_redline_tracker_' + Date.now().toString(36).slice(-4),
        appId: targetApp,
        pillar: 'applet',
        title: 'Redline Clause Tracker',
        subtitle: 'Track Changes review · Monochrome',
        description: 'Tracks reviewed clauses, risk flags & open redlines without color dependency.',
        sandboxBudget: createDefaultBudget(),
        boundsDp: { width: 324, height: 266 },
        defaultBoundsPct: { x: 0.07, y: 0.44, w: 0.86, h: 0.42 },
        tickIntervalMs: 0,
        tickAction: '',
        state: {
          clauses: {
            type: 'checklist',
            initial: [
              { id: 'c1', label: '§4.2 Liability Cap (Mutual 12m)', minutes: 5, progressPct: 100, done: true },
              { id: 'c2', label: '§7.1 IP Assignment Carve-Out', minutes: 8, progressPct: 40, done: false },
              { id: 'c3', label: '§9.4 Termination Notice (30d)', minutes: 4, progressPct: 0, done: false }
            ]
          },
          posture: { type: 'string', initial: 'Balanced' },
          flags: { type: 'number', initial: 2, min: 0, max: 99 }
        },
        computed: {
          reviewed: { op: 'count_done', source: 'clauses' }
        },
        widgets: [
          { type: 'metric', label: 'Clauses Cleared', computedKey: 'reviewed', format: 'plain', badgeStateKey: 'posture' },
          { type: 'checklist', label: 'Active Redlines', stateKey: 'clauses', showTimeBox: true, toggleAction: 'toggle_clause' },
          { type: 'segment_bar', label: 'Negotiation Posture', stateKey: 'posture', selectAction: 'set_posture', options: ['Strict', 'Balanced', 'Fast-Close'] },
          { type: 'button_row', buttons: [{ label: 'Capture Issue → Todoist', action: 'capture_issue', style: 'primary' }] }
        ],
        actions: {
          toggle_clause: [{ op: 'toggle', target: 'clauses', fromPayloadIndex: true }],
          set_posture: [{ op: 'set', target: 'posture', fromPayload: 'value' }],
          capture_issue: [
            { op: 'increment', target: 'flags', delta: 1 },
            { op: 'emit_bridge', intent: 'pipe.capture_todoist', payload: { title: 'Resolve redline clause ({{posture}} posture)', sourceApp: targetApp } }
          ]
        },
        bridgeIntents: ['pipe.capture_todoist', 'host.toast']
      };
    }

    // Generalized: Habit Counter / Hydration / Rep / Study Tally MicroApplet
    const isWater = /water|hydrat/.test(p);
    const isStudy = /study|textbook|page|chapter|pomodoro/.test(p);
    const customTitle = isWater
      ? 'Hydration Counter'
      : isStudy
        ? 'Study Recall Tally'
        : (/habit|counter|tally|track/.test(p) ? 'Habit Counter' : (raw.slice(0, 26) || 'Custom MicroApplet'));

    return {
      schemaVersion: 'solshim/2.0',
      id: 'custom_applet_' + customTitle.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '').slice(0, 20),
      appId: targetApp,
      pillar: 'applet',
      title: customTitle,
      subtitle: 'AI-Synthesized · Bounded Sandbox',
      description: raw || 'Declarative bounded MicroApplet with counter, trend sparkline & daily target.',
      sandboxBudget: createDefaultBudget(),
      boundsDp: { width: 318, height: 268 },
      defaultBoundsPct: { x: 0.08, y: 0.44, w: 0.84, h: 0.42 },
      tickIntervalMs: 0,
      tickAction: '',
      state: {
        count: { type: 'number', initial: 3, min: 0, max: 999 },
        goal: { type: 'string', initial: '8' },
        history: { type: 'history', initial: [4, 6, 5, 8, 7, 6, 3] }
      },
      computed: {
        avgVal: { op: 'avg', source: 'history' },
        goalReached: { op: 'gt_flag', source: 'count', threshold: 7 },
        statusBadge: { op: 'ternary', cond: 'goalReached', whenTrue: 'TARGET HIT', whenFalse: 'IN PROGRESS' }
      },
      widgets: [
        {
          type: 'metric',
          label: isWater ? 'Glasses Today' : (isStudy ? 'Concepts Mastered' : 'Daily Tally'),
          stateKey: 'count',
          format: 'plain',
          badgeComputedKey: 'statusBadge',
          alertComputedKey: 'goalReached'
        },
        {
          type: 'stepper',
          label: isWater ? 'Log Glass' : 'Quick Counter',
          stateKey: 'count',
          decrementAction: 'dec',
          incrementAction: 'inc'
        },
        {
          type: 'sparkline',
          label: '7-Session Trend (Dashed = Goal 8)',
          stateKey: 'history',
          threshold: 8
        },
        {
          type: 'segment_bar',
          label: 'Daily Goal',
          stateKey: 'goal',
          selectAction: 'set_goal',
          options: ['5', '8', '12']
        },
        {
          type: 'button_row',
          buttons: [
            { label: 'Log to Sparkline', action: 'log_snap', style: 'primary' },
            { label: 'Reset', action: 'reset_count', style: 'ghost' }
          ]
        }
      ],
      actions: {
        inc: [{ op: 'increment', target: 'count', delta: 1 }],
        dec: [{ op: 'decrement', target: 'count', delta: 1 }],
        set_goal: [{ op: 'set', target: 'goal', fromPayload: 'value' }],
        log_snap: [
          { op: 'append_history', target: 'history', fromState: 'count', maxLen: 12 },
          { op: 'emit_bridge', intent: 'host.toast', payload: { message: `${customTitle}: logged {{count}}` } }
        ],
        reset_count: [{ op: 'reset', target: 'count' }]
      },
      bridgeIntents: ['host.toast']
    };
  }

  // ---------------------------------------------------------------------------
  // Host Bridge Execution (Connects Applets -> Live Simulated Apps & Output Bus)
  // ---------------------------------------------------------------------------

  function executeBridgeEmissions(instance, emissions, api) {
    if (!Array.isArray(emissions) || !emissions.length) return;
    const stateObj = api && typeof api.getState === 'function' ? api.getState() : null;

    for (const em of emissions) {
      const intent = em.intent;
      const p = em.payload || {};

      if (intent === 'media.seek' && api?.updateAppData) {
        const pos = Math.max(0, Math.round(Number(p.positionSec) || 0));
        api.updateAppData('spotify', (sp) => {
          sp.positionSec = pos;
        });
      } else if (intent === 'media.set_tempo' && api?.updateAppData) {
        const numeric = parseFloat(String(p.tempo || '1.0').replace(/[^\d.]/g, '')) || 1.0;
        api.updateAppData('spotify', (sp) => {
          sp.speed = numeric;
        });
        api?.showToast?.(`Spotify practice tempo → ${numeric}×`);
      } else if (intent === 'media.play_pause' && api?.updateAppData) {
        const active = Boolean(p.loopActive);
        api.updateAppData('spotify', (sp) => {
          sp.playing = active;
        });
      } else if (intent === 'anki.synthesize_mnemonic') {
        const anki = stateObj?.appData?.anki;
        const card = anki && anki.cards ? anki.cards[anki.cardIndex % anki.cards.length] : null;
        let cue = 'Visual Anchor: Chunk the key number into a 2-step vivid physical image.';
        if (card && /1184|OVR|bezel/i.test(card.front + ' ' + card.back)) {
          cue = 'Mnemonic: "1200×1600 shaved by 8px on BOTH sides → 1184×1584 LivePaper OVR."';
        } else if (card && /FLAG_NOT_TOUCHABLE|Light Ring/i.test(card.front + ' ' + card.back)) {
          cue = 'Mnemonic: "NO Focus, NO Touch, IN Screen, NO Limits" → 4-flag glass ring.';
        } else if (card && /amber|poke|256/i.test(card.front + ' ' + card.back)) {
          cue = 'Mnemonic: "256 = White Paper, 511 = Pure Amber — always poke Brightness to wake LightsService."';
        } else if (card) {
          cue = `Mnemonic: Link "${card.front.slice(0, 34)}…" → "${card.back.slice(0, 44)}…"`;
        }
        instance.state.mnemonicText = cue;
        api?.showToast?.('Synthesized monochrome mnemonic cue');
      } else if (intent === 'anki.next_card' && api?.updateAppData) {
        api.updateAppData('anki', (ak) => {
          ak.cardIndex = (ak.cardIndex + 1) % Math.max(1, ak.cards.length);
          ak.flipped = false;
          ak.done = Math.min(ak.target, (ak.done || 0) + 1);
          ak.due = Math.max(0, (ak.due || 0) - 1);
        });
        api?.showToast?.('Logged hesitation & advanced Anki card');
      } else if (intent === 'pipe.capture_todoist') {
        const title = String(p.title || 'Follow up on coaching action item').trim();
        let stagedViaBus = false;
        if (root.SolOSIOOutput && typeof root.SolOSIOOutput.openPipeStudio === 'function') {
          try {
            root.SolOSIOOutput.openPipeStudio(
              {
                pipeId: 'zoom_to_todoist_memory',
                sourceApp: p.sourceApp || 'zoom',
                sinks: ['todoist', 'memory_vault'],
                tasks: [{ title, priority: 1, due: 'Today' }],
                contact: p.contact || 'Rachel',
                memoryNote: `Agenda action (${p.talkBalance || 'Balanced'}): ${title}`
              },
              api
            );
            stagedViaBus = true;
          } catch (_) {
            stagedViaBus = false;
          }
        }
        if (!stagedViaBus && api?.updateAppData) {
          api.updateAppData('todoist', (td) => {
            td.tasks.unshift({
              id: 't_ap_' + Date.now().toString(36),
              title,
              due: 'Today',
              meta: 'Today · Captured from Zoom Agenda',
              priority: 1,
              done: false
            });
          });
          api.updateAppData('zoom', (z) => {
            if (Array.isArray(z.bookmarks)) {
              z.bookmarks.unshift(`Action → Todoist: ${title}`);
            }
          });
          api?.showToast?.(`Captured to Todoist: "${title.slice(0, 34)}…"`);
        }
      } else if (intent === 'pipe.append_memory') {
        const note = String(p.note || 'Session takeaway logged').trim();
        if (root.SolOSIOOutput && typeof root.SolOSIOOutput.addMemoryEntry === 'function') {
          try {
            root.SolOSIOOutput.addMemoryEntry({
              type: 'note',
              title: `${p.entity || 'Rachel'} · Coaching Agenda`,
              summary: note,
              contactKey: (p.entity || 'rachel').toLowerCase(),
              sourceApp: 'zoom'
            });
          } catch (_) {}
        }
        api?.updateAppData?.('zoom', (z) => {
          if (Array.isArray(z.bookmarks)) z.bookmarks.unshift(note);
        });
        api?.showToast?.('Appended coaching note to Personal Memory Vault');
      } else if (intent === 'chat.inject_prompt' && api?.updateAppData) {
        const lens = String(p.lens || '3-Bullet Exec');
        const compare = Boolean(p.compareMode) || String(p.compareMode) === 'true';
        const promptMap = {
          '3-Bullet Exec': '[Lens: 3-Bullet Exec] Summarize our Universal App I/O rollout in 3 crisp bullets: Decision, Core Trade-off, Next Action.',
          'Socratic Coach': '[Lens: Socratic Coach] Before proposing solutions, ask me 3 probing questions about our Sol:OS MicroApplet constraints.',
          'First-Principles Crit': '[Lens: First-Principles Crit] Stress-test our Bounded MicroApplet sandbox from first principles and steel-man the sharpest critique.'
        };
        const replyMap = {
          '3-Bullet Exec': '• Decision: Ship 4-pillar .solshim/2.0 with strictly bounded declarative MicroApplets.\n• Trade-off: Closed 7-widget IR trades infinite flexibility for <1ms determinism & zero touch hijack.\n• Next: Validate live on DC1 120Hz LivePaper across 8+ app archetypes.',
          'Socratic Coach': '1) Which user workflow breaks first if a MicroApplet cannot cross 340×280dp?\n2) Where is the sharpest boundary between a stateless View Lens and a stateful MicroApplet?\n3) What trust cue convinces a user that zero raw data leaves their DC1?',
          'First-Principles Crit': 'Constraint check: A 7-opcode reducer guarantees O(1) halting and zero eval() attack surface. Strongest counter-argument: power users may request custom expressions—solved cleanly by adding pure computed projections rather than opening JS eval.'
        };
        const userText = compare
          ? `[Compare Mode: ${lens} vs Counter-Lens] ${promptMap[lens] || promptMap['3-Bullet Exec']}`
          : (promptMap[lens] || `[Lens: ${lens}] Apply this framing to our current thread.`);
        const assistantText = compare
          ? `A) ${lens}:\n${replyMap[lens] || ''}\n\nB) Contrast View:\n${lens === '3-Bullet Exec' ? replyMap['First-Principles Crit'] : replyMap['3-Bullet Exec']}`
          : (replyMap[lens] || 'Lens applied cleanly.');
        api.updateAppData('chatgpt', (cg) => {
          cg.messages.push({ role: 'user', text: userText });
          cg.messages.push({ role: 'assistant', text: assistantText });
        });
        api?.showToast?.(`Injected "${lens}"${compare ? ' (Compare Mode)' : ''} into ChatGPT`);
      } else if (intent === 'host.toast') {
        api?.showToast?.(String(p.message || 'MicroApplet updated'));
      } else if (intent === 'host.clipboard') {
        try {
          if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
            navigator.clipboard.writeText(String(p.text || ''));
          }
        } catch (_) {}
        api?.showToast?.('Copied to clipboard');
      }
    }
  }

  // ---------------------------------------------------------------------------
  // Active Runtime Manager (Multiple Bounded Cards, Live Ticking, Drag/Minimize)
  // ---------------------------------------------------------------------------

  const activeApplets = new Map(); // id -> { spec, state, minimized, boundsPct, tileId, appId, pinned, lastTickAt }
  let lastContainer = null;
  let lastApi = null;
  let lastRenderedAppId = null;
  let tickTimer = null;
  let isDraggingApplet = false;
  let stylesInjected = false;

  function ensureScopedFallbackStyles() {
    if (stylesInjected || typeof document === 'undefined') return;
    stylesInjected = true;
    if (document.getElementById('sol-applet-engine-fallback-css')) return;
    const style = document.createElement('style');
    style.id = 'sol-applet-engine-fallback-css';
    style.textContent = `
      .sol-applet-card {
        position: absolute;
        z-index: 32;
        display: flex;
        flex-direction: column;
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border: 1.5px solid var(--dc-border-strong, #1A1A1A);
        border-radius: 14px;
        box-shadow: 0 8px 22px rgba(0, 0, 0, 0.16);
        overflow: hidden;
        pointer-events: auto;
        font-family: var(--font-sans, sans-serif);
        transition: box-shadow 130ms cubic-bezier(0.22, 0.61, 0.36, 1);
      }
      .sol-applet-card.is-minimized {
        height: auto !important;
        width: auto !important;
        min-width: 170px;
        max-width: 86%;
        border-radius: 999px;
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .sol-applet-head {
        display: flex;
        align-items: center;
        gap: 6px;
        padding: 5px 8px;
        background: var(--dc-surface, #F7F7F7);
        border-bottom: 1px solid var(--dc-border, rgba(0,0,0,0.12));
        cursor: grab;
        user-select: none;
        touch-action: none;
      }
      .sol-applet-card.is-minimized .sol-applet-head {
        background: transparent;
        border-bottom: none;
        padding: 6px 10px;
      }
      .sol-applet-grip {
        font-family: var(--font-mono, monospace);
        font-size: 12px;
        color: var(--dc-ink-secondary, #535353);
        line-height: 1;
      }
      .sol-applet-card.is-minimized .sol-applet-grip { color: inherit; opacity: 0.75; }
      .sol-applet-title-wrap { flex: 1; min-width: 0; }
      .sol-applet-title {
        font-size: 11.5px;
        font-weight: 600;
        line-height: 1.15;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        display: flex;
        align-items: center;
        gap: 5px;
      }
      .sol-applet-badge {
        font-family: var(--font-mono, monospace);
        font-size: 8px;
        letter-spacing: 0.04em;
        padding: 1px 4px;
        border-radius: 999px;
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        text-transform: uppercase;
      }
      .sol-applet-sub {
        font-family: var(--font-mono, monospace);
        font-size: 8.5px;
        line-height: 1.15;
        color: var(--dc-ink-secondary, #535353);
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      .sol-applet-head-btn {
        border: 1px solid var(--dc-border, rgba(0,0,0,0.18));
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border-radius: 999px;
        width: 20px;
        height: 20px;
        font-family: var(--font-mono, monospace);
        font-size: 10.5px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        cursor: pointer;
        padding: 0;
        flex-shrink: 0;
      }
      .sol-applet-head-btn:hover { background: var(--dc-surface-recessed, #F5F5F5); }
      .sol-applet-body {
        padding: 5px 8px 6px;
        display: flex;
        flex-direction: column;
        gap: 4.5px;
        overflow-y: auto;
        flex: 1;
        min-height: 0;
      }
      .sol-ap-metric {
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.14));
        border-radius: 9px;
        padding: 4px 7px;
      }
      .sol-ap-metric.is-alert {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        border-color: var(--dc-border-strong, #000000);
      }
      .sol-ap-metric-top {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 6px;
        font-size: 9.5px;
        color: var(--dc-ink-secondary, #535353);
      }
      .sol-ap-metric.is-alert .sol-ap-metric-top { color: inherit; opacity: 0.85; }
      .sol-ap-metric-val {
        font-family: var(--font-mono, monospace);
        font-size: 11.5px;
        font-weight: 600;
        margin-top: 1px;
        line-height: 1.2;
      }
      .sol-ap-metric-val.is-prose {
        font-family: var(--font-sans, sans-serif);
        font-size: 10px;
        font-weight: 500;
      }
      .sol-ap-metric-compare {
        margin-top: 4px;
        padding-top: 4px;
        border-top: 1px dashed var(--dc-border-strong, #535353);
        font-size: 9.5px;
        color: var(--dc-ink-secondary, #535353);
      }
      .sol-ap-pill {
        font-family: var(--font-mono, monospace);
        font-size: 8px;
        padding: 1px 5px;
        border-radius: 999px;
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        white-space: nowrap;
      }
      .sol-ap-metric.is-alert .sol-ap-pill {
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
      }
      .sol-ap-spark-box {
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.14));
        border-radius: 9px;
        padding: 4px 7px;
      }
      .sol-ap-widget-lbl {
        font-family: var(--font-mono, monospace);
        font-size: 8.5px;
        color: var(--dc-ink-secondary, #535353);
        margin-bottom: 2px;
        display: flex;
        justify-content: space-between;
      }
      .sol-ap-wave {
        position: relative;
        height: 24px;
        display: flex;
        align-items: center;
        gap: 2px;
        padding: 1px 0;
        cursor: ew-resize;
        user-select: none;
        touch-action: none;
      }
      .sol-ap-wave-bar {
        flex: 1;
        border-radius: 2px;
        background: var(--os-200, #CCCCCC);
        transition: background 100ms ease;
      }
      .sol-ap-wave-bar.in-loop { background: var(--dc-ink, #1A1A1A); }
      .sol-ap-wave-cursor {
        position: absolute;
        top: 0;
        bottom: 0;
        width: 2px;
        background: var(--dc-ink-max, #000000);
        pointer-events: none;
      }
      .sol-ap-wave-pin {
        position: absolute;
        top: -2px;
        transform: translateX(-50%);
        font-family: var(--font-mono, monospace);
        font-size: 7.5px;
        font-weight: 700;
        padding: 0 3px;
        border-radius: 3px;
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        pointer-events: none;
      }
      .sol-ap-btn-row { display: flex; gap: 4px; }
      .sol-ap-btn {
        flex: 1;
        border-radius: 7px;
        padding: 4px 4px;
        font-family: var(--font-sans, sans-serif);
        font-size: 9.5px;
        font-weight: 600;
        cursor: pointer;
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        text-align: center;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      .sol-ap-btn.is-primary {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .sol-ap-btn.is-ghost {
        border-color: var(--dc-border, rgba(0,0,0,0.2));
        background: var(--dc-surface, #F7F7F7);
      }
      .sol-ap-seg {
        display: flex;
        gap: 3px;
      }
      .sol-ap-seg-opt {
        flex: 1;
        font-family: var(--font-mono, monospace);
        font-size: 9px;
        padding: 3.5px 3px;
        border-radius: 7px;
        border: 1px solid var(--dc-border, rgba(0,0,0,0.18));
        background: var(--dc-surface, #F7F7F7);
        color: var(--dc-ink, #1A1A1A);
        cursor: pointer;
        text-align: center;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      .sol-ap-seg-opt.is-active {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        border-color: var(--dc-border-strong, #000000);
      }
      .sol-ap-stepper {
        display: flex;
        align-items: center;
        justify-content: space-between;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.14));
        border-radius: 9px;
        padding: 3.5px 7px;
        font-size: 10.5px;
        font-weight: 600;
      }
      .sol-ap-step-ctrl { display: flex; align-items: center; gap: 7px; }
      .sol-ap-step-btn {
        width: 20px;
        height: 20px;
        border-radius: 999px;
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        font-family: var(--font-mono, monospace);
        font-size: 12px;
        cursor: pointer;
        display: inline-flex;
        align-items: center;
        justify-content: center;
      }
      .sol-ap-step-val { font-family: var(--font-mono, monospace); font-size: 12px; min-width: 22px; text-align: center; }
      .sol-ap-checklist { display: flex; flex-direction: column; gap: 4px; }
      .sol-ap-check-item {
        display: flex;
        flex-direction: column;
        gap: 3px;
        padding: 5px 7px;
        border-radius: 8px;
        border: 1px solid var(--dc-border, rgba(0,0,0,0.14));
        background: var(--dc-bg, #FFFFFF);
        cursor: pointer;
        text-align: left;
        color: var(--dc-ink, #1A1A1A);
      }
      .sol-ap-check-item.is-done {
        background: var(--dc-surface-recessed, #F5F5F5);
        opacity: 0.72;
      }
      .sol-ap-check-row {
        display: flex;
        align-items: center;
        gap: 6px;
        font-size: 10.5px;
        font-weight: 600;
      }
      .sol-ap-check-lbl { flex: 1; }
      .sol-ap-check-item.is-done .sol-ap-check-lbl { text-decoration: line-through; }
      .sol-ap-timebox {
        height: 3px;
        border-radius: 99px;
        background: var(--os-200, #CCCCCC);
        overflow: hidden;
      }
      .sol-ap-timebox-fill {
        height: 100%;
        background: var(--dc-ink, #1A1A1A);
      }
    `;
    document.head.appendChild(style);
  }

  function ensureTicker() {
    if (tickTimer) return;
    if (typeof setInterval !== 'function') return;
    tickTimer = setInterval(() => {
      if (activeApplets.size === 0) {
        clearInterval(tickTimer);
        tickTimer = null;
        return;
      }
      let anyChanged = false;
      const now = Date.now();
      const currentAppId = lastApi?.getState?.()?.activeAppId || null;
      for (const inst of activeApplets.values()) {
        if (currentAppId && !inst.pinned && inst.appId && inst.appId !== 'universal' && inst.appId !== currentAppId) {
          continue;
        }
        const interval = Number(inst.spec.tickIntervalMs) || 0;
        if (interval >= SANDBOX_LIMITS.minTickIntervalMs && inst.spec.tickAction) {
          if (now - (inst.lastTickAt || 0) >= interval - 50) {
            inst.lastTickAt = now;
            const res = reduceAction(inst.spec, inst.state, inst.spec.tickAction, null);
            if (res.ok) {
              inst.state = res.nextState;
              // Enforce forbidExternalBridgesInTimers: only local media.seek loop wrap is allowed on timer ticks
              const safeTimerEmissions = (res.bridgeEmissions || []).filter((em) => em && em.intent === 'media.seek');
              executeBridgeEmissions(inst, safeTimerEmissions, lastApi);
              anyChanged = true;
            }
          }
        }
      }
      if (anyChanged && !isDraggingApplet && lastContainer && lastApi) {
        renderActiveApplets(lastContainer, lastApi.getState?.(), lastApi);
      }
    }, 1000);
  }

  function resolveSpecInput(appletIdOrSpec, api) {
    if (!appletIdOrSpec) {
      const appId = api?.getState?.()?.activeAppId;
      const byApp = BUILTIN_CATALOG.find((s) => s.appId === appId);
      return deepClone(byApp || BUILTIN_CATALOG[0]);
    }
    if (typeof appletIdOrSpec === 'string') {
      return findBuiltinById(appletIdOrSpec) || synthesizeAppletFromPrompt(appletIdOrSpec, api?.getState?.()?.activeAppId);
    }
    if (typeof appletIdOrSpec === 'object') {
      if (appletIdOrSpec.microApplet && typeof appletIdOrSpec.microApplet === 'object') {
        return deepClone(appletIdOrSpec.microApplet);
      }
      if (appletIdOrSpec.presetId || appletIdOrSpec.appletId) {
        const preset = findBuiltinById(appletIdOrSpec.presetId || appletIdOrSpec.appletId);
        if (preset) return preset;
      }
      if (appletIdOrSpec.widgets && appletIdOrSpec.state) {
        return deepClone(appletIdOrSpec);
      }
      if (appletIdOrSpec.prompt) {
        return synthesizeAppletFromPrompt(appletIdOrSpec.prompt, appletIdOrSpec.appId || api?.getState?.()?.activeAppId);
      }
    }
    return deepClone(BUILTIN_CATALOG[0]);
  }

  function openApplet(appletIdOrSpec, api, customBounds, meta) {
    if (api) lastApi = api;
    const spec = resolveSpecInput(appletIdOrSpec, api || lastApi);
    const check = validateSpec(spec);
    if (!check.valid) {
      api?.showToast?.(`Sandbox rejected MicroApplet: ${check.errors[0]}`);
      return { ok: false, errors: check.errors };
    }

    const bounds = clampBoundsPct(customBounds || spec.boundsPct || spec.defaultBoundsPct);
    const instance = {
      id: spec.id,
      spec,
      state: createInitialState(spec),
      minimized: false,
      boundsPct: bounds,
      tileId: meta?.tileId || null,
      appId: meta?.appId || api?.getState?.()?.activeAppId || spec.appId || 'universal',
      pinned: Boolean(meta?.pinned),
      lastTickAt: Date.now()
    };

    // Keep single active applet per ID (clean replace)
    activeApplets.set(spec.id, instance);
    ensureTicker();

    const mount = lastContainer || (typeof document !== 'undefined' ? document.getElementById('dc1-shim-layer') : null);
    if (mount) {
      renderActiveApplets(mount, (api || lastApi)?.getState?.(), api || lastApi);
    }
    return { ok: true, id: spec.id, instance };
  }

  function closeApplet(appletId) {
    if (!appletId) {
      activeApplets.clear();
    } else {
      activeApplets.delete(appletId);
    }
    if (activeApplets.size === 0 && tickTimer) {
      clearInterval(tickTimer);
      tickTimer = null;
    }
    if (lastContainer) {
      renderActiveApplets(lastContainer, lastApi?.getState?.(), lastApi);
    }
  }

  function updateAppletBounds(appletId, boundsPct) {
    const inst = appletId ? activeApplets.get(appletId) : Array.from(activeApplets.values())[0];
    if (!inst) return false;
    inst.boundsPct = clampBoundsPct(boundsPct);
    if (lastContainer) {
      renderActiveApplets(lastContainer, lastApi?.getState?.(), lastApi);
    }
    return true;
  }

  function dispatchAppletAction(appletId, actionId, payload, api) {
    const inst = activeApplets.get(appletId);
    if (!inst) return { ok: false, error: `Applet not active: ${appletId}` };
    const useApi = api || lastApi;
    const res = reduceAction(inst.spec, inst.state, actionId, payload);
    if (res.ok) {
      inst.state = res.nextState;
      executeBridgeEmissions(inst, res.bridgeEmissions, useApi);
      if (lastContainer) {
        renderActiveApplets(lastContainer, useApi?.getState?.(), useApi);
      }
    }
    return res;
  }

  // ---------------------------------------------------------------------------
  // Declarative Monochrome Widget Rendering (Zero eval, Strict --os-* Tokens)
  // ---------------------------------------------------------------------------

  function renderSparklineSvg(points, threshold) {
    const w = 260;
    const h = 48;
    const pad = 6;
    const list = Array.isArray(points) && points.length ? points.map((v) => Number(v) || 0) : [0];
    const maxVal = Math.max(threshold ? threshold * 1.25 : 1, ...list, 1);
    const coords = list.map((v, i) => {
      const x = list.length === 1 ? w / 2 : pad + ((w - pad * 2) * i) / (list.length - 1);
      const y = pad + (h - pad * 2) - (v / maxVal) * (h - pad * 2);
      return { x: Number(x.toFixed(1)), y: Number(y.toFixed(1)), v };
    });
    const polyline = coords.map((c) => `${c.x},${c.y}`).join(' ');
    const area = `${pad},${h - pad} ${polyline} ${coords[coords.length - 1].x},${h - pad}`;
    const thY = threshold > 0
      ? Number((pad + (h - pad * 2) - (threshold / maxVal) * (h - pad * 2)).toFixed(1))
      : null;

    const dots = coords.map((c) => {
      const over = threshold > 0 && c.v > threshold;
      return over
        ? `<circle cx="${c.x}" cy="${c.y}" r="4.5" fill="var(--dc-ink, #1A1A1A)" stroke="var(--dc-bg, #FFFFFF)" stroke-width="1.5"><title>${c.v}s (Slow / Leech)</title></circle>`
        : `<circle cx="${c.x}" cy="${c.y}" r="2.6" fill="var(--dc-ink, #1A1A1A)"><title>${c.v}s</title></circle>`;
    }).join('');

    return `
      <svg viewBox="0 0 ${w} ${h}" width="100%" height="48" role="img" aria-label="Hesitation sparkline">
        <polygon points="${area}" fill="var(--dc-ink, #1A1A1A)" opacity="0.08"/>
        ${thY != null ? `<line x1="${pad}" y1="${thY}" x2="${w - pad}" y2="${thY}" stroke="var(--dc-ink-secondary, #535353)" stroke-width="1" stroke-dasharray="4 3"/>` : ''}
        <polyline points="${polyline}" fill="none" stroke="var(--dc-ink, #1A1A1A)" stroke-width="2" stroke-linejoin="round" stroke-linecap="round"/>
        ${dots}
      </svg>
    `;
  }

  function renderWidgetHtml(appletId, w, state, computed) {
    if (w.type === 'metric') {
      const raw = w.computedKey ? computed[w.computedKey] : state[w.stateKey];
      if (w.hideWhenEmpty && (!raw || String(raw).trim() === '')) return '';
      let display = '';
      if (w.format === 'mmss') display = formatMMSS(raw);
      else if (w.format === 'sec') display = `${Number(raw || 0).toFixed(1)}s`;
      else display = String(raw ?? '');

      if (w.secondaryFormat === 'ab_range') {
        const a = formatMMSS(state.loopA);
        const b = formatMMSS(state.loopB);
        display = `${display}  ·  ${a} ↔ ${b}`;
      }

      const badge = w.badgeComputedKey
        ? computed[w.badgeComputedKey]
        : (w.badgeStateKey ? state[w.badgeStateKey] : '');
      const alert = Boolean(w.alertComputedKey && computed[w.alertComputedKey]);
      const isProse = display.length > 34;
      const compareText = w.compareFlagStateKey && state[w.compareFlagStateKey] && w.compareComputedKey
        ? computed[w.compareComputedKey]
        : '';
      const meta = w.metaComputedKey ? `${computed[w.metaComputedKey]}${w.metaSuffix || ''}` : '';

      return `
        <div class="sol-ap-metric ${alert ? 'is-alert' : ''}">
          <div class="sol-ap-metric-top">
            <span>${esc(w.label)}${meta ? ` · ${esc(meta)}` : ''}</span>
            ${badge ? `<span class="sol-ap-pill">${esc(badge)}</span>` : ''}
          </div>
          <div class="sol-ap-metric-val ${isProse ? 'is-prose' : ''}">${esc(display)}</div>
          ${compareText ? `<div class="sol-ap-metric-compare">${esc(compareText)}</div>` : ''}
        </div>
      `;
    }

    if (w.type === 'sparkline') {
      const pts = state[w.stateKey] || [];
      const thresholdNum = Number(w.threshold) || 0;
      const leeches = thresholdNum > 0 ? pts.filter((v) => Number(v) > thresholdNum).length : 0;
      return `
        <div class="sol-ap-spark-box">
          <div class="sol-ap-widget-lbl">
            <span>${esc(w.label)}</span>
            <span>${thresholdNum > 0 ? `${leeches} >${thresholdNum}${esc(w.unit || '')}` : `${pts.length} pts`}</span>
          </div>
          ${renderSparklineSvg(pts, thresholdNum)}
        </div>
      `;
    }

    if (w.type === 'slider') {
      const min = Number(w.min ?? 0);
      const max = Math.max(min + 1, Number(w.max ?? 100));
      const val = Number(state[w.stateKey] ?? min);
      const pct = Math.max(0, Math.min(100, ((val - min) / (max - min)) * 100));
      const mA = w.markerAKey ? Number(state[w.markerAKey]) : -1;
      const mB = w.markerBKey ? Number(state[w.markerBKey]) : -1;
      const lo = Math.min(mA, mB);
      const hi = Math.max(mA, mB);
      const aPct = mA >= 0 ? Math.max(2, Math.min(98, ((mA - min) / (max - min)) * 100)) : null;
      const bPct = mB >= 0 ? Math.max(2, Math.min(98, ((mB - min) / (max - min)) * 100)) : null;

      const bars = [];
      const count = 28;
      for (let i = 0; i < count; i++) {
        const pos = min + ((max - min) * i) / (count - 1);
        const inLoop = mA >= 0 && mB >= 0 && pos >= lo && pos <= hi;
        const heightPct = Math.round(28 + 68 * Math.abs(Math.sin(i * 0.65 + 0.4)));
        bars.push(`<span class="sol-ap-wave-bar ${inLoop ? 'in-loop' : ''}" style="height:${heightPct}%;"></span>`);
      }

      return `
        <div class="sol-ap-spark-box">
          <div class="sol-ap-widget-lbl">
            <span>${esc(w.label)}</span>
            <span>${formatMMSS(val)} / ${formatMMSS(max)}</span>
          </div>
          <div class="sol-ap-wave" data-ap-slider="${esc(appletId)}" data-ap-action="${esc(w.changeAction)}" data-min="${min}" data-max="${max}">
            ${bars.join('')}
            ${aPct != null ? `<span class="sol-ap-wave-pin" style="left:${aPct.toFixed(1)}%;">A</span>` : ''}
            ${bPct != null ? `<span class="sol-ap-wave-pin" style="left:${bPct.toFixed(1)}%;">B</span>` : ''}
            <span class="sol-ap-wave-cursor" style="left:${pct.toFixed(1)}%;"></span>
          </div>
        </div>
      `;
    }

    if (w.type === 'stepper') {
      const val = Math.round(Number(state[w.stateKey] || 0));
      return `
        <div class="sol-ap-stepper">
          <span>${esc(w.label)}</span>
          <div class="sol-ap-step-ctrl">
            <button type="button" class="sol-ap-step-btn" data-ap-act="${esc(w.decrementAction)}" data-ap-id="${esc(appletId)}" aria-label="Decrease ${esc(w.label)}">−</button>
            <span class="sol-ap-step-val">${val}</span>
            <button type="button" class="sol-ap-step-btn" data-ap-act="${esc(w.incrementAction)}" data-ap-id="${esc(appletId)}" aria-label="Increase ${esc(w.label)}">+</button>
          </div>
        </div>
      `;
    }

    if (w.type === 'checklist') {
      const items = Array.isArray(state[w.stateKey]) ? state[w.stateKey] : [];
      return `
        <div class="sol-ap-checklist">
          ${items.map((item, idx) => {
            const mins = Math.max(0, Math.round(Number(item.minutes) || 0));
            const prog = Math.max(0, Math.min(100, Number(item.progressPct ?? 35) || 0));
            return `
            <button type="button" class="sol-ap-check-item ${item.done ? 'is-done' : ''}" data-ap-act="${esc(w.toggleAction)}" data-ap-id="${esc(appletId)}" data-ap-index="${idx}">
              <div class="sol-ap-check-row">
                <span>${item.done ? '☑' : '☐'}</span>
                <span class="sol-ap-check-lbl">${esc(item.label)}</span>
                ${w.showTimeBox && mins > 0 ? `<span style="font-family:var(--font-mono);font-size:9px;opacity:0.75;">${mins}m</span>` : ''}
              </div>
              ${w.showTimeBox ? `<div class="sol-ap-timebox"><div class="sol-ap-timebox-fill" style="width:${item.done ? 100 : prog}%;"></div></div>` : ''}
            </button>
          `;
          }).join('')}
        </div>
      `;
    }

    if (w.type === 'segment_bar') {
      const opts = Array.isArray(w.options) ? w.options : [];
      const cur = String(state[w.stateKey] ?? '');
      return `
        <div>
          ${w.label ? `<div class="sol-ap-widget-lbl"><span>${esc(w.label)}</span></div>` : ''}
          <div class="sol-ap-seg">
            ${opts.map((opt) => `
              <button type="button" class="sol-ap-seg-opt ${opt === cur ? 'is-active' : ''}" data-ap-act="${esc(w.selectAction)}" data-ap-id="${esc(appletId)}" data-ap-value="${esc(opt)}">${esc(opt)}</button>
            `).join('')}
          </div>
        </div>
      `;
    }

    if (w.type === 'button_row') {
      const btns = Array.isArray(w.buttons) ? w.buttons : [];
      return `
        <div class="sol-ap-btn-row">
          ${btns.map((b) => {
            const isActive = b.style === 'primary' || (b.activeStateKey && Boolean(state[b.activeStateKey]));
            const cls = isActive ? 'is-primary' : (b.style === 'ghost' ? 'is-ghost' : '');
            return `<button type="button" class="sol-ap-btn ${cls}" data-ap-act="${esc(b.action)}" data-ap-id="${esc(appletId)}">${esc(b.label)}</button>`;
          }).join('')}
        </div>
      `;
    }

    return '';
  }

  function renderActiveApplets(container, state, api) {
    if (!container) return;
    lastContainer = container;
    if (api) lastApi = api;
    ensureScopedFallbackStyles();

    // Sync any micro_applet tiles activated via ShimRuntime (store.state.activeShims)
    if (state && state.activeShims) {
      const activeTileAppletIds = new Set();
      for (const entry of Object.values(state.activeShims)) {
        if (entry?.tile?.shim?.type === 'micro_applet') {
          const cfg = entry.config || entry.tile.shim.config || {};
          const resolvedId = cfg.presetId || cfg.appletId || cfg.microApplet?.id || entry.tileId;
          activeTileAppletIds.add(resolvedId);
          if (!activeApplets.has(resolvedId)) {
            const spec = resolveSpecInput(cfg.microApplet || cfg.presetId || cfg.appletId || cfg.prompt || entry.tile.label, api || lastApi);
            if (validateSpec(spec).valid) {
              activeApplets.set(spec.id, {
                id: spec.id,
                spec,
                state: createInitialState(spec),
                minimized: false,
                boundsPct: clampBoundsPct(cfg.boundsPct || spec.defaultBoundsPct),
                tileId: entry.tileId,
                appId: entry.appId,
                lastTickAt: Date.now()
              });
              ensureTicker();
            }
          } else if (cfg.boundsPct) {
            activeApplets.get(resolvedId).boundsPct = clampBoundsPct(cfg.boundsPct);
          }
        }
      }
      // Close tile-owned applets that were toggled OFF in the shade
      for (const [id, inst] of Array.from(activeApplets.entries())) {
        if (inst.tileId && !state.activeShims[inst.tileId]) {
          activeApplets.delete(id);
        }
      }
    }

    // Scope imperative applets to activeAppId & prune non-pinned ones on app switch (zero bleed)
    const activeAppId = state?.activeAppId || null;
    if (activeAppId) {
      const autoOff = state?.prefs?.autoOffOnAppExit !== false;
      if (lastRenderedAppId && lastRenderedAppId !== activeAppId && autoOff) {
        for (const [id, inst] of Array.from(activeApplets.entries())) {
          if (!inst.pinned && inst.appId && inst.appId !== activeAppId) {
            activeApplets.delete(id);
          }
        }
      }
      lastRenderedAppId = activeAppId;
    }

    const visibleApplets = Array.from(activeApplets.values()).filter((inst) => {
      if (!activeAppId || inst.pinned) return true;
      return !inst.appId || inst.appId === 'universal' || inst.appId === activeAppId;
    });

    // Remove previous applet mount host inside container without disturbing other shim overlays
    let host = container.querySelector('.sol-applet-host');
    if (visibleApplets.length === 0) {
      if (host) host.remove();
      if (activeApplets.size === 0 && tickTimer) {
        clearInterval(tickTimer);
        tickTimer = null;
      }
      return;
    }
    if (!host) {
      host = document.createElement('div');
      host.className = 'sol-applet-host';
      host.style.cssText = 'position:absolute;inset:0;pointer-events:none;z-index:32;';
      container.appendChild(host);
    }

    const htmlParts = [];
    for (const inst of visibleApplets) {
      const b = inst.boundsPct || clampBoundsPct(inst.spec.defaultBoundsPct) || { x: 0.06, y: 0.44, w: 0.88, h: 0.42 };
      const computed = evaluateComputed(inst.spec, inst.state);
      const posStyle = inst.minimized
        ? `left:${(b.x * 100).toFixed(1)}%;top:${(b.y * 100).toFixed(1)}%;`
        : `left:${(b.x * 100).toFixed(1)}%;top:${(b.y * 100).toFixed(1)}%;width:${(b.w * 100).toFixed(1)}%;height:auto;max-height:${(b.h * 100).toFixed(1)}%;`;

      if (inst.minimized) {
        htmlParts.push(`
          <section class="sol-applet-card is-minimized" data-applet-card="${esc(inst.id)}" style="${posStyle}" role="region" aria-label="${esc(inst.spec.title)} minimized">
            <div class="sol-applet-head" data-ap-drag="${esc(inst.id)}">
              <span class="sol-applet-grip">⋮</span>
              <div class="sol-applet-title-wrap">
                <div class="sol-applet-title">${esc(inst.spec.title)}</div>
              </div>
              <button type="button" class="sol-applet-head-btn" data-ap-min="${esc(inst.id)}" title="Expand">⤢</button>
              <button type="button" class="sol-applet-head-btn" data-ap-close="${esc(inst.id)}" title="Dismiss">×</button>
            </div>
          </section>
        `);
        continue;
      }

      const bodyHtml = (inst.spec.widgets || [])
        .map((w) => renderWidgetHtml(inst.id, w, inst.state, computed))
        .join('');

      htmlParts.push(`
        <section class="sol-applet-card" data-applet-card="${esc(inst.id)}" style="${posStyle}" role="region" aria-label="${esc(inst.spec.title)} MicroApplet">
          <header class="sol-applet-head" data-ap-drag="${esc(inst.id)}">
            <span class="sol-applet-grip" aria-hidden="true">⋮</span>
            <div class="sol-applet-title-wrap">
              <div class="sol-applet-title">
                <span>${esc(inst.spec.title)}</span>
                <span class="sol-applet-badge">APPLET</span>
              </div>
              ${inst.spec.subtitle ? `<div class="sol-applet-sub">${esc(inst.spec.subtitle)}</div>` : ''}
            </div>
            <button type="button" class="sol-applet-head-btn" data-ap-min="${esc(inst.id)}" title="Minimize to pill">–</button>
            <button type="button" class="sol-applet-head-btn" data-ap-close="${esc(inst.id)}" title="Dismiss">×</button>
          </header>
          <div class="sol-applet-body">${bodyHtml}</div>
        </section>
      `);
    }

    host.innerHTML = htmlParts.join('');
    bindHostEvents(host, container, api || lastApi);
  }

  function bindHostEvents(host, container, api) {
    // Action button / segment / checklist / stepper clicks
    host.querySelectorAll('[data-ap-act]').forEach((el) => {
      el.addEventListener('click', (e) => {
        e.stopPropagation();
        const appletId = el.getAttribute('data-ap-id');
        const actionId = el.getAttribute('data-ap-act');
        const payload = {};
        if (el.hasAttribute('data-ap-value')) payload.value = el.getAttribute('data-ap-value');
        if (el.hasAttribute('data-ap-index')) payload.index = Number(el.getAttribute('data-ap-index'));
        dispatchAppletAction(appletId, actionId, payload, api);
      });
    });

    // Minimize / Expand
    host.querySelectorAll('[data-ap-min]').forEach((el) => {
      el.addEventListener('click', (e) => {
        e.stopPropagation();
        const id = el.getAttribute('data-ap-min');
        const inst = activeApplets.get(id);
        if (inst) {
          inst.minimized = !inst.minimized;
          renderActiveApplets(container, api?.getState?.(), api);
        }
      });
    });

    // Instant Dismiss
    host.querySelectorAll('[data-ap-close]').forEach((el) => {
      el.addEventListener('click', (e) => {
        e.stopPropagation();
        const id = el.getAttribute('data-ap-close');
        const inst = activeApplets.get(id);
        const tileId = inst?.tileId;
        const appId = inst?.appId;
        closeApplet(id);
        if (tileId && api?.setShimActive && api?.isShimActive?.(tileId)) {
          api.setShimActive(tileId, false, appId);
        }
      });
    });

    // Interactive Waveform / Slider scrubbing
    host.querySelectorAll('[data-ap-slider]').forEach((el) => {
      const scrub = (clientX) => {
        const rect = el.getBoundingClientRect();
        const frac = Math.max(0, Math.min(1, (clientX - rect.left) / Math.max(1, rect.width)));
        const min = Number(el.getAttribute('data-min') || 0);
        const max = Number(el.getAttribute('data-max') || 100);
        const val = Math.round(min + frac * (max - min));
        dispatchAppletAction(el.getAttribute('data-ap-slider'), el.getAttribute('data-ap-action'), { value: val }, api);
      };
      el.addEventListener('pointerdown', (e) => {
        e.stopPropagation();
        scrub(e.clientX);
      });
    });

    // Smooth 60-120Hz Dragging by header handle
    host.querySelectorAll('[data-ap-drag]').forEach((handle) => {
      handle.addEventListener('pointerdown', (e) => {
        if (e.target.closest('button')) return;
        const id = handle.getAttribute('data-ap-drag');
        const inst = activeApplets.get(id);
        const card = host.querySelector(`[data-applet-card="${cssEscape(id)}"]`);
        if (!inst || !card) return;
        const cRect = container.getBoundingClientRect();
        if (!cRect.width || !cRect.height) return;

        isDraggingApplet = true;
        const startX = e.clientX;
        const startY = e.clientY;
        const baseX = inst.boundsPct.x;
        const baseY = inst.boundsPct.y;

        const onMove = (ev) => {
          const dx = (ev.clientX - startX) / cRect.width;
          const dy = (ev.clientY - startY) / cRect.height;
          inst.boundsPct = clampBoundsPct({
            x: baseX + dx,
            y: baseY + dy,
            w: inst.boundsPct.w,
            h: inst.boundsPct.h
          });
          card.style.left = `${(inst.boundsPct.x * 100).toFixed(1)}%`;
          card.style.top = `${(inst.boundsPct.y * 100).toFixed(1)}%`;
        };

        const onUp = () => {
          isDraggingApplet = false;
          window.removeEventListener('pointermove', onMove);
          window.removeEventListener('pointerup', onUp);
          window.removeEventListener('pointercancel', onUp);
          if (inst.tileId && api && typeof api.applySpatialBounds === 'function') {
            api.applySpatialBounds(inst.tileId, inst.boundsPct);
          }
        };

        window.addEventListener('pointermove', onMove);
        window.addEventListener('pointerup', onUp);
        window.addEventListener('pointercancel', onUp);
      });
    });
  }

  function getAppletCatalog(appId) {
    if (!appId) return deepClone(BUILTIN_CATALOG);
    const key = String(appId).toLowerCase();
    const matched = BUILTIN_CATALOG.filter((s) => s.appId === key);
    return deepClone(matched.length ? matched : BUILTIN_CATALOG);
  }

  function getActiveApplets() {
    return Array.from(activeApplets.values()).map((inst) => ({
      id: inst.id,
      title: inst.spec.title,
      appId: inst.appId,
      minimized: inst.minimized,
      boundsPct: deepClone(inst.boundsPct),
      state: deepClone(inst.state),
      computed: evaluateComputed(inst.spec, inst.state)
    }));
  }

  const SolOSIOApplet = {
    SANDBOX_LIMITS,
    ALLOWED_WIDGET_TYPES: Array.from(ALLOWED_WIDGET_TYPES),
    ALLOWED_REDUCER_OPS: Array.from(ALLOWED_REDUCER_OPS),
    ALLOWED_BRIDGE_INTENTS: Array.from(ALLOWED_BRIDGE_INTENTS),
    openApplet,
    closeApplet,
    renderActiveApplets,
    synthesizeAppletFromPrompt,
    getAppletCatalog,
    validateSpec,
    reduceAction,
    evaluateComputed,
    getActiveApplets,
    updateAppletBounds,
    dispatchAppletAction
  };

  root.SolOSIOApplet = SolOSIOApplet;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = SolOSIOApplet;
  }
})(typeof window !== 'undefined' ? window : globalThis);
