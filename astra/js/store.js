/**
 * Sol:OS Contextual Quick Settings — Reactive State Store & Universal App I/O API (Wave 3)
 * Exposes `window.SolOSProto` for all 5 UX Permutations, Customize/AI Studio, Draw-on-Glass,
 * Ink Checklist Modal, and all 4 Universal Third-Party App I/O Pillars (Input, View, Applet, Pipe).
 * Also supports Archetype-Driven Generalization (`app-archetypes.json` + MS Word & PDF Textbook).
 */
(function () {
  const STORAGE_KEY = 'solos_contextual_qs_state_v2';

  const DEFAULT_APP_DATA = {
    zoom: {
      muted: false,
      videoOff: false,
      callSeconds: 18 * 60 + 24,
      speakerName: 'Coach Rachel',
      sessionTitle: 'Weekly Founder Coaching · Night Session',
      bookmarks: ['12:04 · Clarified Q2 product focus']
    },
    todoist: {
      filter: 'today',
      tasks: [
        { id: 't1', title: 'Prep 3 reflection questions for Rachel', meta: 'Today · 8:00 PM', due: 'Today', priority: 1, done: false },
        { id: 't2', title: 'Review Sol:OS Split 6+6 Quick Settings spec', meta: 'Today · Daylight', due: 'Today', priority: 1, done: false },
        { id: 't3', title: 'Test Light Ring touch-passthrough on DC1', meta: 'Today · Hardware', due: 'Today', priority: 2, done: false },
        { id: 't4', title: 'Send summary note to design team', meta: 'Today · Ops', due: 'Today', priority: 3, done: false },
        { id: 't5', title: 'Archive old reading highlights into Anki', meta: 'Backlog · Study', due: 'Upcoming', priority: 4, done: false },
        { id: 't6', title: 'Order replacement USB-C braided cable', meta: 'Backlog · Errands', due: 'Upcoming', priority: 4, done: false }
      ]
    },
    calendar: {
      dateLabel: 'Tue, Dec 29',
      activeBlockId: 'e3',
      events: [
        { id: 'e1', time: '09:00', duration: '60m', title: 'LivePaper Typography Review', location: 'Studio / DC1', past: true },
        { id: 'e2', time: '13:30', duration: '90m', title: 'Deep Work: Contextual Shims', location: 'Quiet Block', past: true },
        { id: 'e3', time: '20:00', duration: '45m', title: 'Coaching Session w/ Rachel', location: 'Zoom · Night Call', current: true },
        { id: 'e4', time: '21:15', duration: '30m', title: 'Evening Reading (Kindle)', location: 'Night Paper Mode', past: false }
      ]
    },
    email: {
      activeEmailId: 'm1',
      composeOpen: false,
      draftReply: '',
      sentReplies: [],
      emails: [
        {
          id: 'm1',
          from: 'Rachel Kim',
          subject: 'Questions before tonight’s 8pm coaching call',
          time: '7:42 PM',
          unread: true,
          vip: true,
          preview: 'Looking forward to catching up tonight! Bring one decision you want clarity on...',
          body: 'Hi Anjan,\n\nLooking forward to our session tonight. Bring the one product decision you want real clarity on this week, plus one thing you are proud of shipping.\n\nCan we also lock Thursday 2:00 PM for our Q3 product narrative review?\n\nSee you on Zoom at 8pm!\n— Rachel'
        },
        {
          id: 'm2',
          from: 'Daylight Systems',
          subject: 'DC1 LivePaper 120Hz frame pacing notes',
          time: '5:18 PM',
          unread: true,
          vip: true,
          preview: 'Updated Choreographer vsync metrics for overlay windows on 1184×1584...',
          body: 'Quick note: Overlay windows with FLAG_HARDWARE_ACCELERATED hold a flat 120fps across both 200dpi and 270dpi DC1 units with zero frame drops.'
        },
        {
          id: 'm3',
          from: 'Substack Weekly',
          subject: 'Calm Computing & Spatial Interfaces',
          time: '2:05 PM',
          unread: true,
          vip: false,
          preview: 'Why humane computers put context at your fingertips instead of burying settings...',
          body: 'The best personal tools adapt quietly to what you are doing right now without demanding a new mental model for every app.'
        }
      ]
    },
    spotify: {
      playing: true,
      liked: false,
      speed: 1.0,
      trackTitle: 'Ambient 1: Music for Airports (1/1)',
      artist: 'Brian Eno · Calm Focus Radio',
      positionSec: 214,
      durationSec: 1039,
      volume: 65,
      outputDevice: 'AirPods Pro'
    },
    kindle: {
      bookTitle: 'The Timeless Way of Building',
      author: 'Christopher Alexander',
      chapter: 'Chapter 4 · The Quality Without a Name',
      page: 64,
      totalPages: 552,
      highlights: ['A tool becomes calm when its affordances appear exactly when needed and disappear the moment they are done.']
    },
    chatgpt: {
      voiceActive: false,
      messages: [
        { role: 'user', text: 'How should an OS surface per-app custom AI tools without adding app clutter?' },
        { role: 'assistant', text: 'Anchor them to an existing muscle-memory gesture. In Sol:OS Quick Settings, swiping the Left-6 shortcut grid reveals 6 contextual tools bound to the foreground app—keeping hardware controls stationary on the right while giving AI shims a calm, predictable home.' }
      ]
    },
    anki: {
      deckName: 'Systems & Design First Principles',
      due: 42,
      done: 8,
      target: 50,
      flipped: false,
      cardIndex: 0,
      cards: [
        {
          front: 'What is the active logical viewport (OVR) of the Daylight Computer DC1, and why does it differ from the physical panel?',
          back: '1184 × 1584 px (portrait). Firmware masks an 8 px bezel-ink inset on all four sides of the 1200 × 1600 physical LivePaper reflective LCD.'
        },
        {
          front: 'Which WindowManager flags make a Zoom Light Ring 100% touch-passthrough on Android?',
          back: 'FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS (with TYPE_APPLICATION_OVERLAY).'
        },
        {
          front: 'Why does changing screen_brightness_amber_rate on DC1 require a brightness poke?',
          back: 'LightsService only re-reads the amber register (256=white .. 511=amber) when SCREEN_BRIGHTNESS changes to a distinct value.'
        }
      ]
    },
    word: {
      docTitle: 'Hardware Supply & IP License Agreement — v4.docx',
      packageName: 'com.microsoft.office.word',
      archetype: 'word_doc_editor',
      trackChangesEnabled: true,
      clauses: [
        {
          id: 'c42',
          number: '§4.2',
          heading: 'Delivery Acceptance Window',
          delText: 'thirty (30) business days',
          insText: 'ten (10) calendar days',
          author: 'J. Vance (Opposing)',
          risk: 'HIGH · Tightened SLA',
          status: 'pending'
        },
        {
          id: 'c71',
          number: '§7.1',
          heading: 'Liability Cap & Indemnification',
          delText: 'two times (2×) trailing 12-month fees',
          insText: 'aggregate fees paid in prior 3 months',
          author: 'J. Vance (Opposing)',
          risk: 'HIGH · Cap reduced ~8×',
          status: 'pending'
        },
        {
          id: 'c94',
          number: '§9.4',
          heading: 'Notice & Cure Period',
          delText: 'written notice via certified mail',
          insText: 'electronic notice with 15-day cure window',
          author: 'M. Chen (Internal)',
          risk: 'LOW · Modernized',
          status: 'accepted'
        }
      ],
      comments: [
        { id: 'wc1', clause: '§4.2', author: 'Anjan', text: 'Push back to 20 business days — hardware QA needs burn-in time.' }
      ]
    },
    pdf_textbook: {
      bookTitle: 'Linear Algebra & Dynamical Systems (3rd Ed.)',
      readerName: 'Xodo / ReadEra PDF',
      packageName: 'com.xodo.pdf.reader',
      archetype: 'pdf_textbook_reader',
      page: 142,
      totalPages: 488,
      section: '§4.3 · Eigenvalues, Spectral Decomposition & Stability',
      equation: 'A v = λ v   ⇒   det(A − λ I) = 0',
      theorem: 'For any real symmetric matrix A = Aᵀ, all eigenvalues λᵢ are real and eigenvectors corresponding to distinct eigenvalues are orthogonal.',
      diagramCaption: 'Fig 4.8 · Phase portrait: λ₁ < 0 < λ₂ (saddle) vs. Re(λ) < 0 (stable spiral)',
      marginNotes: [
        'p.142 · Exam shortcut: trace(A) = Σλᵢ and det(A) = Πλᵢ'
      ]
    }
  };

  function buildGeneralizedArchetypeApps() {
    return {
      word: {
        id: 'word',
        name: 'MS Word',
        packageName: 'com.microsoft.office.word',
        category: 'Document Editor · Archetype',
        archetype: 'word_doc_editor',
        isGeneralizedArchetype: true,
        icon: 'edit',
        accentTag: 'Track Changes · Archetype',
        aiPromptChips: [
          'Monochrome Redline Diff Lens over Track Changes',
          'Voice margin comment on Clause 4.2',
          'Pipe contract obligations to Calendar + Todoist',
          'Hide Word ribbon chrome (Paper Mat)'
        ],
        defaults: [
          {
            id: 'word_redline_diff_lens',
            label: 'Redline Lens',
            subtitle: 'Mono Track Changes',
            icon: 'eye',
            pillar: 'view',
            description: 'Converts indistinguishable color Track Changes into crisp monochrome double-underlines, strikethroughs, author pills, and risk badges.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'view_transform',
              androidSurface: 'overlay_card',
              touchPassthrough: false,
              config: {
                lensKind: 'redline_diff',
                title: 'Monochrome Redline Diff Lens',
                sourcePackage: 'com.microsoft.office.word',
                boundsPct: { x: 4, y: 12, w: 92, h: 48 }
              }
            }
          },
          {
            id: 'word_voice_margin_comment',
            label: 'Voice Comment',
            subtitle: 'Dictate redline note',
            icon: 'mic',
            pillar: 'input',
            description: 'Dictate margin comments and accept/reject clause edits via staged Voice Commander.',
            toggleable: false,
            defaultActive: false,
            shim: {
              type: 'voice_commander',
              androidSurface: 'overlay_sheet',
              touchPassthrough: false,
              config: {
                modality: 'voice',
                title: 'Word Voice Margin Comment',
                targetPackage: 'com.microsoft.office.word',
                presetTranscript: 'Add margin comment on §7.1: Restore 12-month liability cap before signing',
                visualStaging: true,
                allowUndo: true
              }
            }
          },
          {
            id: 'word_pipe_obligations',
            label: 'Pipe Deadlines',
            subtitle: 'Word → Cal + Tasks',
            icon: 'send',
            pillar: 'pipe',
            description: 'Extracts contract deadlines & review actions from active redlines into Calendar + Todoist + Memory Vault.',
            toggleable: false,
            defaultActive: false,
            shim: {
              type: 'cross_app_pipe',
              androidSurface: 'overlay_sheet',
              touchPassthrough: false,
              config: {
                pipeId: 'email_to_calendar_todoist',
                title: 'Word Contract → Calendar + Todoist',
                sourceApp: 'word',
                sourcePackage: 'com.microsoft.office.word',
                sinks: ['calendar', 'todoist', 'memory_vault'],
                requiresConsent: true,
                visualStaging: true
              }
            }
          },
          {
            id: 'word_clause_notes',
            label: 'Redline Pad',
            subtitle: 'Stylus margin sheet',
            icon: 'note_pad',
            pillar: 'applet',
            description: 'Slide-over stylus & text scratchpad anchored to the active contract revision.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'floating_drawer',
              androidSurface: 'overlay_sheet',
              touchPassthrough: false,
              config: {
                drawerKind: 'meeting_notes',
                title: 'Contract Redline Notes',
                allowDraw: true,
                persistKey: 'word_redline_notes',
                placeholder: 'Capture clause counter-proposal...',
                presets: ['[§4.2] Counter: 20 business days', '[§7.1] Reject 3-month cap', '[Signoff] Route to outside counsel']
              }
            }
          },
          {
            id: 'word_focus_mat',
            label: 'Hide Ribbon',
            subtitle: 'Paper Mat chrome',
            icon: 'eye_off',
            pillar: 'view',
            description: 'Clean monochrome Paper Mat veiling Word ribbon clutter during close legal reading.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'focus_mask',
              androidSurface: 'overlay_view',
              touchPassthrough: true,
              config: {
                maskKind: 'paper_mat',
                maskRegion: 'top_and_bottom_chrome',
                color: '#FFFFFF',
                opacity: 0.96,
                headline: 'Word Ribbon Veiled'
              }
            }
          },
          {
            id: 'word_review_pace',
            label: '25m Review',
            subtitle: 'Contract focus pill',
            icon: 'timer',
            pillar: 'view',
            description: 'Compact monochrome timer pill pacing deep contract review without notifications.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'overlay_bar',
              androidSurface: 'overlay_pill',
              touchPassthrough: true,
              config: {
                position: 'top_pill',
                mode: 'pomodoro',
                durationMinutes: 25,
                labelPrefix: 'Redline Review',
                showControls: true
              }
            }
          }
        ],
        alternates: []
      },
      pdf_textbook: {
        id: 'pdf_textbook',
        name: 'PDF Textbook',
        packageName: 'com.xodo.pdf.reader',
        category: 'PDF / Textbook · Archetype',
        archetype: 'pdf_textbook_reader',
        isGeneralizedArchetype: true,
        icon: 'book_open',
        accentTag: 'p.142 · Any PDF Reader',
        aiPromptChips: [
          'Pipe p.142 Eigenvalue equation + Fig 4.8 to Anki',
          'Show Concept Map lens for §4.3',
          'Open Reading Ruler over proof',
          'Open Study Hesitation Sparkline applet'
        ],
        defaults: [
          {
            id: 'pdf_equation_pipe_anki',
            label: 'Eq → Anki',
            subtitle: 'Pipe p.142 Cloze',
            icon: 'send',
            pillar: 'pipe',
            description: 'Crops active equation & Fig 4.8 from page 142 and pipes a Cloze flashcard directly into Anki + Memory Vault.',
            toggleable: false,
            defaultActive: false,
            shim: {
              type: 'cross_app_pipe',
              androidSurface: 'overlay_sheet',
              touchPassthrough: false,
              config: {
                pipeId: 'kindle_to_anki',
                title: 'PDF p.142 Equation → Anki Cloze',
                sourceApp: 'pdf_textbook',
                sourcePackage: 'com.xodo.pdf.reader',
                sinks: ['anki', 'memory_vault'],
                requiresConsent: true,
                visualStaging: true
              }
            }
          },
          {
            id: 'pdf_concept_map_lens',
            label: 'Concept Map',
            subtitle: '§4.3 visual thesis',
            icon: 'layers',
            pillar: 'view',
            description: 'Re-projects the active textbook page into a crisp monochrome concept map with 1-tap Anki pipe.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'view_transform',
              androidSurface: 'overlay_card',
              touchPassthrough: false,
              config: {
                lensKind: 'concept_map',
                title: '§4.3 Eigenvalues Concept Map',
                sourcePackage: 'com.xodo.pdf.reader',
                boundsPct: { x: 4, y: 12, w: 92, h: 48 }
              }
            }
          },
          {
            id: 'pdf_study_applet',
            label: 'Recall Coach',
            subtitle: 'Hesitation sparkline',
            icon: 'target',
            pillar: 'applet',
            description: 'Bounded study recall MicroApplet tracking proof comprehension latency and mnemonics.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'micro_applet',
              androidSurface: 'overlay_card',
              touchPassthrough: false,
              config: {
                appletId: 'anki_hesitation_coach',
                title: 'Textbook Recall Coach',
                allowEval: false,
                boundsPct: { x: 6, y: 54, w: 88, h: 36 }
              }
            }
          },
          {
            id: 'pdf_margin_ink',
            label: 'Margin Ink',
            subtitle: 'Stylus sketch → OCR',
            icon: 'stylus',
            pillar: 'input',
            description: 'Opens Wacom EMR stylus sheet to sketch equations/proofs and export clean study tasks.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'ink_checklist_modal',
              androidSurface: 'overlay_sheet',
              touchPassthrough: false,
              config: {
                title: 'PDF p.142 Margin Ink Notes',
                paperStyle: 'lined_checklist',
                enablePressureWidth: true,
                autoAttachDiagrams: true
              }
            }
          },
          {
            id: 'pdf_reading_ruler',
            label: 'Reading Ruler',
            subtitle: '96dp proof guide',
            icon: 'align_left',
            pillar: 'view',
            description: 'Draggable 120Hz LivePaper focus band isolating dense mathematical proofs line by line.',
            toggleable: true,
            defaultActive: false,
            shim: {
              type: 'focus_mask',
              androidSurface: 'overlay_view',
              touchPassthrough: true,
              config: {
                maskKind: 'reading_ruler',
                maskRegion: 'full',
                color: '#1A1A1A',
                opacity: 0.28,
                windowHeightDp: 96,
                draggable: true
              }
            }
          },
          {
            id: 'pdf_voice_study',
            label: 'Voice Study',
            subtitle: 'Speak study tasks',
            icon: 'mic',
            pillar: 'input',
            description: 'Voice-to-Action Commander for queuing textbook problem sets or saving highlights.',
            toggleable: false,
            defaultActive: false,
            shim: {
              type: 'voice_commander',
              androidSurface: 'overlay_sheet',
              touchPassthrough: false,
              config: {
                modality: 'voice',
                title: 'PDF Study Voice Commander',
                targetPackage: 'com.xodo.pdf.reader',
                presetTranscript: "Add 'Solve §4.3 Eigenvalue problems 1-8' tomorrow p1",
                visualStaging: true,
                allowUndo: true
              }
            }
          }
        ],
        alternates: []
      }
    };
  }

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

  function clamp(n, min, max) {
    return Math.max(min, Math.min(max, n));
  }

  /**
   * Normalizes boundsPct to 0..100 percentages regardless of whether input is 0..1 fractional or 0..100 pct.
   */
  function normalizeBoundsPct(b) {
    if (!b || typeof b !== 'object') return null;
    const rawX = Number(b.x);
    const rawY = Number(b.y);
    const rawW = Number(b.w);
    const rawH = Number(b.h);
    if ([rawX, rawY, rawW, rawH].some((v) => !Number.isFinite(v))) return null;
    const isFractional = rawW <= 1 && rawH <= 1 && rawX <= 1 && rawY <= 1;
    const scale = isFractional ? 100 : 1;
    const x = clamp(Math.round(rawX * scale), 0, 82);
    const y = clamp(Math.round(rawY * scale), 0, 82);
    const w = clamp(Math.round(rawW * scale), 18, 100 - x);
    const h = clamp(Math.round(rawH * scale), 12, 100 - y);
    return { x, y, w, h };
  }

  function loadPersisted() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? JSON.parse(raw) : {};
    } catch (_) {
      return {};
    }
  }

  function savePersisted(state) {
    try {
      localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({
          slotOverrides: state.slotOverrides,
          customShimsByApp: state.customShimsByApp,
          shimConfigOverrides: state.shimConfigOverrides,
          drawerNotes: state.drawerNotes,
          prefs: state.prefs
        })
      );
    } catch (_) {}
  }

  const persisted = loadPersisted();

  const state = {
    ready: false,
    catalog: null,
    archetypes: null,
    activeAppId: 'zoom',
    activePermId: 'b',
    shadeOpen: false,
    shadePeekMode: false, // false | 'scrub' | 'modal'
    nightAmbience: true,
    brightness: 0.56,
    warmth: 0.42,
    priorDisplaySnapshot: null,
    previewSession: null, // { tileId, appId, tile }
    systemSettings: {
      wifi: true,
      bluetooth: true,
      quiet: false,
      dark: false,
      rotation: true,
      airplane: false
    },
    activeShims: {},
    slotOverrides: persisted.slotOverrides || {},
    customShimsByApp: persisted.customShimsByApp || {},
    shimConfigOverrides: persisted.shimConfigOverrides || {},
    drawerNotes: persisted.drawerNotes || {
      notes_zoom_session: [
        '20:06 · Focus Q2 launch narrative on LivePaper calm computing',
        '20:14 · Action: Demo Light Ring on Zoom night call'
      ]
    },
    prefs: Object.assign(
      {
        contextFirst: true,
        autoOffOnAppExit: true
      },
      persisted.prefs || {}
    ),
    appData: deepClone(DEFAULT_APP_DATA),
    toast: null
  };

  const listeners = new Set();
  const permutations = new Map();
  let customizerImpl = null;
  let toastTimer = null;
  let activeDrawSession = null;

  function emit(changeType) {
    for (const fn of listeners) {
      try {
        fn(state, changeType || 'state');
      } catch (err) {
        console.error('[SolOSProto] subscriber error:', err);
      }
    }
  }

  function getApp(appId) {
    const id = appId || state.activeAppId;
    return state.catalog && state.catalog.apps ? state.catalog.apps[id] || null : null;
  }

  function mergeTileConfig(tile, ignoreOverrides) {
    if (!tile) return null;
    const copy = deepClone(tile);
    const override = ignoreOverrides ? null : state.shimConfigOverrides[tile.id];
    if (override && copy.shim && copy.shim.config) {
      copy.shim.config = Object.assign({}, copy.shim.config, override);
    }
    if (copy.shim && copy.shim.config && copy.shim.config.boundsPct) {
      copy.shim.config.boundsPct = normalizeBoundsPct(copy.shim.config.boundsPct);
    }
    if (copy.id === 'spotify_like_track') {
      copy.isActive = Boolean(state.appData.spotify.liked);
      copy.liveSubtitle = copy.isActive ? 'Saved ♥' : 'Save to Liked';
    } else {
      copy.isActive = Boolean(state.activeShims[tile.id]);
    }
    if (copy.shim && copy.shim.type === 'light_ring' && copy.shim.config) {
      const dp = copy.shim.config.thicknessDp || 36;
      const pct = Math.round((copy.shim.config.targetBrightness ?? 1.0) * 100);
      copy.liveSubtitle = copy.isActive ? `ON · ${dp}dp · ${pct}%` : `Face fill · ${dp}dp`;
    }
    return copy;
  }

  function findRawTileById(tileId, appId) {
    if (!state.catalog) return null;
    const targetApps = appId ? [appId] : Object.keys(state.catalog.apps);
    for (const aid of targetApps) {
      const app = state.catalog.apps[aid];
      if (app) {
        const inDef = (app.defaults || []).find((t) => t.id === tileId);
        if (inDef) return { tile: inDef, appId: aid };
        const inAlt = (app.alternates || []).find((t) => t.id === tileId);
        if (inAlt) return { tile: inAlt, appId: aid };
      }
      const inCustom = (state.customShimsByApp[aid] || []).find((t) => t.id === tileId);
      if (inCustom) return { tile: inCustom, appId: aid };
    }
    if (appId) return findRawTileById(tileId, null);
    return null;
  }

  function getContextualSlots(appId) {
    const id = appId || state.activeAppId;
    const app = getApp(id);
    if (!app) return [];
    const overrides = state.slotOverrides[id];
    if (Array.isArray(overrides) && overrides.length === 6) {
      return overrides.map((tid, idx) => {
        const found = findRawTileById(tid, id);
        return mergeTileConfig(found ? found.tile : app.defaults[idx]);
      });
    }
    return (app.defaults || []).slice(0, 6).map((t) => mergeTileConfig(t));
  }

  function getSafeOpticalSlotsForExcluded(pkg) {
    return [
      {
        id: 'safe_light_ring',
        label: 'Light Ring',
        subtitle: 'Optical · No Read',
        icon: 'light_ring',
        pillar: 'optic',
        description: `Pure optical frontlight border only (reads & pipes hard-blocked on ${pkg}).`,
        toggleable: true,
        defaultActive: false,
        shim: { type: 'light_ring', touchPassthrough: true, config: { thicknessDp: 36, color: '#FFFFFF', opacity: 1.0 } }
      },
      {
        id: 'safe_privacy_curtain',
        label: 'Privacy Veil',
        subtitle: 'Opaque · No Read',
        icon: 'shield',
        pillar: 'view',
        description: 'Pure opaque monochrome screen shield (zero semantic reading).',
        toggleable: true,
        defaultActive: false,
        shim: { type: 'focus_mask', touchPassthrough: false, config: { maskKind: 'privacy_curtain', maskRegion: 'full', color: '#FFFFFF', opacity: 0.98, headline: 'Screen Shielded' } }
      },
      {
        id: 'safe_focus_timer',
        label: '15m Timer',
        subtitle: 'HUD · No Read',
        icon: 'timer',
        pillar: 'view',
        description: 'Local monochrome countdown pill (zero app content access).',
        toggleable: true,
        defaultActive: false,
        shim: { type: 'overlay_bar', touchPassthrough: true, config: { position: 'top_pill', mode: 'pomodoro', durationMinutes: 15, labelPrefix: 'Focus' } }
      }
    ].map((t) => mergeTileConfig(t));
  }

  function getContextualSlotsWithArchetypeFallback(appId, runtimeSignals) {
    const id = appId || state.activeAppId;
    const app = getApp(id);
    if (app) {
      const overrides = state.slotOverrides[id];
      if (Array.isArray(overrides) && overrides.length === 6) {
        return overrides.map((tid, idx) => {
          const found = findRawTileById(tid, id);
          return mergeTileConfig(found ? found.tile : app.defaults[idx]);
        });
      }
      return (app.defaults || []).slice(0, 6).map((t) => mergeTileConfig(t));
    }
    // Unseen Android package -> Archetype-driven resolution from app-archetypes.json (never 0 slots!)
    const arch = resolveArchetype(id, runtimeSignals);
    if (arch && arch.blocked) {
      return getSafeOpticalSlotsForExcluded(id);
    }
    if (arch && Array.isArray(arch.defaults) && arch.defaults.length > 0) {
      return arch.defaults.slice(0, 6).map((t) => mergeTileConfig(t));
    }
    return [];
  }

  function getAlternateTiles(appId, runtimeSignals) {
    const id = appId || state.activeAppId;
    const app = getApp(id);
    if (!app) {
      const arch = resolveArchetype(id, runtimeSignals);
      if (arch && !arch.blocked && Array.isArray(arch.alternates)) {
        return arch.alternates.map((t) => mergeTileConfig(t));
      }
      return [];
    }
    const alts = (app.alternates || []).map((t) => mergeTileConfig(t));
    const customs = (state.customShimsByApp[id] || []).map((t) => mergeTileConfig(t));
    const defaults = (app.defaults || []).map((t) => mergeTileConfig(t));
    const currentIds = new Set(getContextualSlotsWithArchetypeFallback(id).map((t) => t.id));
    const displacedDefaults = defaults.filter((t) => !currentIds.has(t.id));
    const seen = new Set();
    const out = [];
    for (const t of [...alts, ...customs, ...displacedDefaults]) {
      if (!seen.has(t.id)) {
        seen.add(t.id);
        out.push(t);
      }
    }
    return out;
  }

  function getCrossAppAlternates(appId) {
    if (!state.catalog) return [];
    const id = appId || state.activeAppId;
    const picks = [];
    for (const [aid, app] of Object.entries(state.catalog.apps)) {
      if (aid === id) continue;
      if (app.defaults && app.defaults[0]) {
        const t = mergeTileConfig(app.defaults[0]);
        t.fromAppName = app.name;
        picks.push(t);
      }
    }
    return picks;
  }

  function getCustomShims(appId) {
    const id = appId || state.activeAppId;
    return (state.customShimsByApp[id] || []).map((t) => mergeTileConfig(t));
  }

  function getPinnedApps() {
    if (!state.catalog) return [];
    return state.catalog.pinnedApps.map((p) =>
      Object.assign({}, p, { isCurrent: p.appId === state.activeAppId })
    );
  }

  function getSystemSettings() {
    if (!state.catalog) return [];
    return state.catalog.systemSettings.map((s) => {
      const active = Boolean(state.systemSettings[s.settingKey]);
      return Object.assign({}, s, {
        active,
        currentSubtitle: active ? s.activeSubtitle : s.defaultSubtitle
      });
    });
  }

  function showToast(message, receiptStatus) {
    if (toastTimer) clearTimeout(toastTimer);
    let status = receiptStatus || null;
    if (!status && typeof message === 'string') {
      const m = message.match(/^(Previewed|Applied|Queued|Needs your action|Unavailable)\s*[·:\-]/i);
      if (m) status = m[1];
    }
    state.toast = { message, status, ts: Date.now() };
    emit('toast');
    toastTimer = setTimeout(() => {
      state.toast = null;
      emit('toast');
    }, 3200);
  }

  function shouldAutoDismissShade(tile) {
    if (!tile || !tile.shim) return false;
    const t = tile.shim.type;
    const cfg = tile.shim.config || {};
    if (['floating_drawer', 'ink_checklist_modal', 'voice_commander', 'spatial_lasso', 'view_transform', 'micro_applet', 'cross_app_pipe'].includes(t)) {
      return true;
    }
    if (t === 'focus_mask' && ['reading_ruler', 'privacy_curtain', 'answer_reveal_mask', 'paper_mat'].includes(cfg.maskKind)) {
      return true;
    }
    return false;
  }

  function dispatchVoiceOrLasso(tile, appId) {
    const cfg = (tile.shim && tile.shim.config) || {};
    const aid = appId || state.activeAppId;
    const arch = resolveArchetype(aid);
    const isLasso = tile.shim?.type === 'spatial_lasso' || cfg.modality === 'spatial_lasso' || cfg.inputMode === 'spatial_lasso';

    state.shadeOpen = false;
    state.shadePeekMode = false;
    emit('shade');

    if (window.SolOSIOInput) {
      if (isLasso && typeof window.SolOSIOInput.openBulkLasso === 'function') {
        window.SolOSIOInput.openBulkLasso(api, aid);
        return true;
      }
      if (typeof window.SolOSIOInput.openVoiceCommander === 'function') {
        const preset = cfg.presetTranscript || (Array.isArray(cfg.exampleCommands) && cfg.exampleCommands[0]) || '';
        const domainApp = ['calendar', 'todoist', 'email', 'spotify', 'zoom', 'kindle', 'chatgpt', 'anki'].includes(aid)
          ? aid
          : (arch.id === 'word_doc_editor' ? 'email' : 'todoist');
        window.SolOSIOInput.openVoiceCommander(api, domainApp, preset);
        if (arch.id === 'word_doc_editor' || arch.id === 'pdf_textbook_reader') {
          showToast(`Voice Commander (${arch.name || arch.id}) staged with Undo`);
        }
        return true;
      }
    }
    showToast('Voice-to-Action engine loading...');
    return false;
  }

  function dispatchCrossAppPipe(tile, appId) {
    const cfg = (tile.shim && tile.shim.config) || {};
    const aid = appId || state.activeAppId;
    const arch = resolveArchetype(aid);
    // Strictly honor saveToMemory: false / writeToMemoryVault: false across EVERY branch
    const optOutMemory = cfg.saveToMemory === false
      || cfg.writeToMemoryVault === false
      || (tile && (tile.saveToMemory === false || tile.writeToMemoryVault === false));
    const stripMemory = (list) => (Array.isArray(list)
      ? (optOutMemory ? list.filter((s) => String(s || '').trim().toLowerCase() !== 'memory_vault') : list.slice())
      : undefined);
    // Honor both `sinks` and `targetSinks` (100% parity with spec/app-archetypes.json)
    const rawSinks = Array.isArray(cfg.sinks) && cfg.sinks.length
      ? cfg.sinks
      : (Array.isArray(cfg.targetSinks) && cfg.targetSinks.length ? cfg.targetSinks : undefined);
    const resolvedSinks = stripMemory(rawSinks);

    state.shadeOpen = false;
    state.shadePeekMode = false;
    emit('shade');

    const CORE_8_APPS = new Set(['zoom', 'todoist', 'calendar', 'email', 'spotify', 'kindle', 'chatgpt', 'anki']);
    if (window.SolOSIOOutput && typeof window.SolOSIOOutput.openPipeStudio === 'function') {
      if (aid === 'pdf_textbook' || (!CORE_8_APPS.has(aid) && arch.id === 'pdf_textbook_reader')) {
        const pdf = state.appData.pdf_textbook;
        const front = `Eigenvalue Characteristic Equation ({{c1::det(A − λI) = 0}}): For any real symmetric matrix A = Aᵀ, all eigenvalues are {{c2::real}} and eigenvectors are {{c3::orthogonal}}.`;
        const back = `${pdf.equation} — ${pdf.theorem} (${pdf.bookTitle}, p.${pdf.page}, ${pdf.diagramCaption})`;
        const citation = `${pdf.bookTitle} · p.${pdf.page} (${pdf.readerName})`;
        const docAnchorUri = window.SolOSArtifact && typeof window.SolOSArtifact.buildDocAnchor === 'function'
          ? window.SolOSArtifact.buildDocAnchor({ app: 'pdf_textbook', doc: pdf.bookTitle || 'linear-algebra', page: pdf.page || 142, section: pdf.section || '4.3', quote: pdf.equation || '' })
          : `solos://doc-anchor/v1?app=pdf_textbook&doc=linear-algebra&page=${encodeURIComponent(pdf.page || 142)}&section=4.3`;
        const pdfSinks = (resolvedSinks && resolvedSinks.length)
          ? resolvedSinks
          : (optOutMemory ? ['anki'] : ['anki', 'memory_vault']);
        window.SolOSIOOutput.openPipeStudio({
          pipeId: 'pdf_region_to_anki',
          sourceApp: aid,
          sinks: pdfSinks,
          saveToMemory: !optOutMemory && pdfSinks.includes('memory_vault'),
          writeToMemoryVault: !optOutMemory && pdfSinks.includes('memory_vault'),
          dryRunOnly: Boolean(cfg.dryRunOnly),
          docAnchorUri,
          title: `PDF Textbook p.${pdf.page || 142} → Anki Cloze Card`,
          front,
          back,
          citation,
          card: { front, back, clozeHint: 'det(A − λI) = 0', citation, docAnchorUri, deck: 'Linear Algebra · Exam Prep' }
        }, api);
        return true;
      }
      if (aid === 'word' || (!CORE_8_APPS.has(aid) && arch.id === 'word_doc_editor')) {
        const w = state.appData.word;
        const eventTitle = 'Redline Review: §4.2 SLA & §7.1 Liability Cap';
        const taskTitle = `Counter J. Vance redlines on ${w.docTitle} (§4.2 & §7.1)`;
        const wordSinks = (resolvedSinks && resolvedSinks.length)
          ? resolvedSinks
          : (optOutMemory ? ['calendar', 'todoist'] : ['calendar', 'todoist', 'memory_vault']);
        window.SolOSIOOutput.openPipeStudio({
          pipeId: 'doc_obligations_to_calendar_todoist',
          sourceApp: aid,
          sinks: wordSinks,
          saveToMemory: !optOutMemory && wordSinks.includes('memory_vault'),
          writeToMemoryVault: !optOutMemory && wordSinks.includes('memory_vault'),
          dryRunOnly: Boolean(cfg.dryRunOnly),
          title: 'MS Word Redlines → Calendar + Todoist',
          eventTitle,
          eventTime: '15:00',
          eventDuration: '45m',
          taskTitle,
          calendarBlock: { title: eventTitle, time: '15:00', duration: '45m', location: 'MS Word Track Changes', attendees: [] },
          tasks: [{ title: taskTitle, due: 'Today', priority: 1 }]
        }, api);
        return true;
      }
      const pipePayload = Object.assign(
        {},
        cfg,
        resolvedSinks ? { sinks: resolvedSinks } : {},
        optOutMemory ? { saveToMemory: false, writeToMemoryVault: false } : {}
      );
      window.SolOSIOOutput.openPipeStudio(pipePayload, api);
      return true;
    }
    showToast('Unavailable · Cross-App Pipe engine loading...', 'Unavailable');
    return false;
  }

  function executeQuickAction(tile, appId) {
    const shimType = tile && tile.shim && tile.shim.type;
    if (shimType === 'voice_commander' || shimType === 'spatial_lasso') {
      dispatchVoiceOrLasso(tile, appId);
      return;
    }
    if (shimType === 'cross_app_pipe') {
      dispatchCrossAppPipe(tile, appId);
      return;
    }

    const cfg = (tile.shim && tile.shim.config) || {};
    const kind = cfg.actionKind || 'generic';
    const aid = appId || state.activeAppId;

    if (kind === 'teaching_rule' || (cfg.teachingRule && typeof cfg.teachingRule === 'object')) {
      const rule = cfg.teachingRule || {
        appId: aid || 'todoist',
        kind: 'prefix_tag',
        trigger: cfg.trigger || '[R]',
        action: cfg.ruleAction || 'tag:@Rachel;due:Friday',
        label: cfg.ruleLabel || tile.label || 'Personal Teaching Rule'
      };
      if (window.SolOSArtifact && window.SolOSArtifact.TeachingRulesStore && typeof window.SolOSArtifact.TeachingRulesStore.addTeachingRule === 'function') {
        window.SolOSArtifact.TeachingRulesStore.addTeachingRule(rule);
      }
      showToast(`Applied · Saved teaching rule: ${rule.label || rule.trigger}`, 'Applied');
      emit('appData');
      return;
    } else if (kind === 'timestamp_bookmark') {
      const key = cfg.persistKey || `notes_${aid}`;
      const stamp = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
      const entry = `${stamp} · ${cfg.prefix || 'Bookmark'} (${aid})`;
      if (!state.drawerNotes[key]) state.drawerNotes[key] = [];
      state.drawerNotes[key].unshift(entry);
      if (aid === 'zoom') state.appData.zoom.bookmarks.unshift(entry);
      savePersisted(state);
    } else if (kind === 'clipboard_capture') {
      const key = cfg.persistKey || 'todoist_inbox_drafts';
      const activeMail = state.appData.email.emails.find((m) => m.id === state.appData.email.activeEmailId);
      const title = activeMail ? `Reply: ${activeMail.subject}` : `${cfg.prefix || 'Clipped item'}`;
      state.appData.todoist.tasks.unshift({
        id: 't_' + Date.now().toString(36),
        title,
        meta: 'Today · From Email',
        due: 'Today',
        priority: 2,
        done: false
      });
      if (!state.drawerNotes[key]) state.drawerNotes[key] = [];
      state.drawerNotes[key].unshift(title);
      savePersisted(state);
    } else if (kind === 'media_control' && cfg.mediaAction === 'toggle_favorite') {
      state.appData.spotify.liked = !state.appData.spotify.liked;
      showToast(state.appData.spotify.liked ? 'Track saved to Liked Songs ♥' : 'Removed from Liked Songs');
      emit('appData');
      return;
    } else if (kind === 'voice_capture') {
      if (aid === 'chatgpt') {
        state.appData.chatgpt.voiceActive = !state.appData.chatgpt.voiceActive;
      } else if (window.SolOSIOInput && typeof window.SolOSIOInput.openVoiceCommander === 'function') {
        dispatchVoiceOrLasso(tile, aid);
        return;
      } else if (aid === 'todoist') {
        state.appData.todoist.tasks.unshift({
          id: 't_v_' + Date.now().toString(36),
          title: 'Voice capture: Follow up with Coach Rachel tomorrow',
          meta: 'Today · Voice Inbox',
          due: 'Today',
          priority: 2,
          done: false
        });
      }
    } else if (kind === 'android_intent') {
      if (aid === 'email' && (cfg.intentUri || '').startsWith('mailto')) {
        state.appData.email.composeOpen = true;
        state.shadeOpen = false;
      } else if (aid === 'todoist') {
        state.appData.todoist.filter = state.appData.todoist.filter === 'today' ? 'all' : 'today';
        showToast(`Todoist filter: ${state.appData.todoist.filter === 'today' ? 'Today' : 'All Tasks'}`);
        emit('appData');
        return;
      } else if (aid === 'calendar') {
        state.appData.calendar.activeBlockId = 'e3';
      }
    } else if (kind === 'audio_route') {
      const devices = ['AirPods Pro', 'DC1 Stereo Speakers', 'Desk DAC'];
      const idx = (devices.indexOf(state.appData.spotify.outputDevice) + 1) % devices.length;
      state.appData.spotify.outputDevice = devices[idx];
      showToast(`Audio output: ${state.appData.spotify.outputDevice}`);
      emit('appData');
      return;
    }

    showToast(cfg.feedbackToast || `${tile.label} executed`);
    emit('appData');
  }

  function runAutomationSteps(tileId, tile, appId) {
    const cfg = (tile.shim && tile.shim.config) || {};
    const steps = [...(cfg.steps || [])];

    if (tileId === 'todoist_today_triage' && !steps.some((s) => s.op === 'activate_shim' && s.params?.shimType === 'focus_mask')) {
      steps.push({
        op: 'activate_shim',
        params: {
          shimType: 'focus_mask',
          config: {
            maskKind: 'distraction_blinder',
            color: '#F7F7F7',
            opacity: 0.92,
            maskRegion: 'bottom_half',
            headline: 'Focus on Top 3 First',
            touchPassthrough: true
          }
        }
      });
    }

    const rollback = { systemSettings: {}, display: null, subShimIds: [] };

    for (const step of steps) {
      const p = step.params || {};
      if (step.op === 'set_system_setting' && p.key in state.systemSettings) {
        rollback.systemSettings[p.key] = state.systemSettings[p.key];
        state.systemSettings[p.key] = Boolean(p.value);
      } else if (step.op === 'set_display') {
        if (!rollback.display) rollback.display = { brightness: state.brightness, warmth: state.warmth };
        if (typeof p.brightness === 'number') state.brightness = p.brightness;
        if (typeof p.warmth === 'number') state.warmth = p.warmth;
      } else if (step.op === 'set_media_volume' && typeof p.percent === 'number') {
        state.appData.spotify.volume = p.percent;
      } else if (step.op === 'activate_shim' && p.shimType) {
        const subId = `${tileId}__sub_${rollback.subShimIds.length}`;
        rollback.subShimIds.push(subId);
        state.activeShims[subId] = {
          tileId: subId,
          parentTileId: tileId,
          appId,
          tile: {
            id: subId,
            label: tile.label,
            icon: tile.icon,
            shim: { type: p.shimType, config: deepClone(p.config || {}) }
          },
          config: deepClone(p.config || {}),
          startedAt: Date.now(),
          paused: false,
          hiddenFromCount: true
        };
      } else if (step.op === 'toast' && p.message) {
        showToast(p.message);
      }
    }
    return rollback;
  }

  function rollbackAutomation(entry) {
    const rb = entry && entry.rollback;
    if (!rb) return;
    for (const [k, v] of Object.entries(rb.systemSettings || {})) {
      state.systemSettings[k] = v;
    }
    if (rb.display) {
      state.brightness = rb.display.brightness;
      state.warmth = rb.display.warmth;
    }
    for (const subId of rb.subShimIds || []) {
      delete state.activeShims[subId];
    }
  }

  function setShimActive(tileOrId, active, appId, opts) {
    const tileObj = typeof tileOrId === 'string'
      ? (findRawTileById(tileOrId, appId)?.tile || state.activeShims[tileOrId]?.tile)
      : tileOrId;
    if (!tileObj) return;

    const merged = mergeTileConfig(tileObj, Boolean(opts && opts.isPreview));
    const tileId = merged.id;
    const aid = appId || state.activeAppId;
    const shimType = merged.shim && merged.shim.type;

    if (tileId === 'spotify_like_track') {
      state.appData.spotify.liked = Boolean(active);
      if (state.appData.spotify.liked) {
        state.activeShims[tileId] = {
          tileId, appId: aid, tile: merged, config: deepClone(merged.shim?.config || {}), startedAt: Date.now(), paused: false
        };
      } else {
        delete state.activeShims[tileId];
      }
      if (!opts?.silent) showToast(state.appData.spotify.liked ? 'Track saved to Liked Songs ♥' : 'Removed from Liked Songs');
      emit('appData');
      emit('shims');
      return;
    }

    // One-shot Universal I/O Pillars: Voice Commander, Bulk-Lasso, Cross-App Pipe
    if (shimType === 'voice_commander' || shimType === 'spatial_lasso' || shimType === 'cross_app_pipe') {
      if (active) executeQuickAction(merged, aid);
      return;
    }

    if (!merged.toggleable) {
      executeQuickAction(merged, aid);
      return;
    }

    if (active) {
      // Only one floating_drawer at a time
      if (shimType === 'floating_drawer') {
        for (const [k, v] of Object.entries(state.activeShims)) {
          if (v.tile?.shim?.type === 'floating_drawer' && k !== tileId) {
            delete state.activeShims[k];
          }
        }
      }

      // Light Ring frontlight boost snapshot
      if (shimType === 'light_ring' && merged.shim.config?.boostBrightness !== false) {
        if (!state.priorDisplaySnapshot) {
          state.priorDisplaySnapshot = { brightness: state.brightness, warmth: state.warmth };
        }
        state.brightness = merged.shim.config.targetBrightness ?? 1.0;
        if (merged.shim.config.preferPaperWhiteFrontlight !== false) {
          state.warmth = 0.0;
        } else if (typeof merged.shim.config.amberRateTarget === 'number') {
          state.warmth = Math.max(0, Math.min(1, (merged.shim.config.amberRateTarget - 256) / 255));
        }
      }

      let rollback = null;
      if (shimType === 'automation') {
        rollback = runAutomationSteps(tileId, merged, aid);
      }

      const cfgCopy = deepClone((merged.shim && merged.shim.config) || {});
      if (cfgCopy.boundsPct) cfgCopy.boundsPct = normalizeBoundsPct(cfgCopy.boundsPct);

      state.activeShims[tileId] = {
        tileId,
        appId: aid,
        tile: merged,
        config: cfgCopy,
        startedAt: Date.now(),
        paused: false,
        isPreview: Boolean(opts && opts.isPreview),
        rollback
      };

      if (!opts?.keepShadeOpen && shouldAutoDismissShade(merged)) {
        state.shadeOpen = false;
        state.shadePeekMode = false;
        emit('shade');
      }

      if (!opts?.silent) {
        if (shimType === 'light_ring') {
          showToast(`Light Ring ON · ${cfgCopy.thicknessDp || 36}dp · Touch-passthrough active`);
        } else if (shimType === 'view_transform') {
          showToast(`View Lens active · ${cfgCopy.title || merged.label}`);
        } else if (shimType === 'micro_applet') {
          showToast(`MicroApplet live · ${cfgCopy.title || merged.label}`);
        } else {
          showToast(`${merged.label} enabled`);
        }
      }
      emit('shims');
    } else {
      const existing = state.activeShims[tileId];
      if (!existing) return;

      if (existing.tile?.shim?.type === 'automation' && existing.tile.shim.config?.rollbackOnDisable !== false) {
        rollbackAutomation(existing);
      }
      if (existing.tile?.shim?.type === 'micro_applet' && window.SolOSIOApplet && typeof window.SolOSIOApplet.closeApplet === 'function') {
        try { window.SolOSIOApplet.closeApplet(existing.config?.appletId || tileId); } catch (_) {}
      }
      delete state.activeShims[tileId];

      const anyRingLeft = Object.values(state.activeShims).some((s) => s.tile?.shim?.type === 'light_ring');
      if (!anyRingLeft && state.priorDisplaySnapshot) {
        state.brightness = state.priorDisplaySnapshot.brightness;
        state.warmth = state.priorDisplaySnapshot.warmth;
        state.priorDisplaySnapshot = null;
      }

      if (!opts?.silent) showToast(`${existing.tile.label} off`);
      emit('shims');
    }
  }

  function triggerTile(tileOrId, appId) {
    const id = typeof tileOrId === 'string' ? tileOrId : tileOrId.id;
    const tileObj = typeof tileOrId === 'string' ? findRawTileById(id, appId)?.tile : tileOrId;
    if (!tileObj) return;
    if (id === 'spotify_like_track') {
      setShimActive(tileObj, !state.appData.spotify.liked, appId || state.activeAppId);
      return;
    }
    const shimType = tileObj.shim && tileObj.shim.type;
    if (!tileObj.toggleable || ['voice_commander', 'spatial_lasso', 'cross_app_pipe'].includes(shimType)) {
      executeQuickAction(mergeTileConfig(tileObj), appId || state.activeAppId);
      return;
    }
    setShimActive(tileObj, !Boolean(state.activeShims[id]), appId || state.activeAppId);
  }

  function beginPreviewSession(tile, appId) {
    if (!tile) return null;
    if (state.previewSession && state.previewSession.tileId && state.previewSession.tileId !== tile.id) {
      setShimActive(state.previewSession.tileId, false, state.previewSession.appId, { silent: true });
    }
    const aid = appId || state.activeAppId;
    const shimType = tile.shim && tile.shim.type;
    if (tile.toggleable === false || ['voice_commander', 'spatial_lasso', 'cross_app_pipe'].includes(shimType)) {
      executeQuickAction(tile, aid);
      state.previewSession = null;
      return null;
    }
    state.previewSession = { tileId: tile.id, appId: aid, tile: deepClone(tile) };
    setShimActive(tile, true, aid, { isPreview: true, keepShadeOpen: true, silent: true });
    showToast(`Live Preview: ${tile.label}`);
    return state.previewSession;
  }

  function endPreviewSession(opts) {
    if (!state.previewSession) return;
    const prev = state.previewSession;
    state.previewSession = null;
    if (!opts?.keepActive && state.activeShims[prev.tileId]?.isPreview) {
      setShimActive(prev.tileId, false, prev.appId, { silent: true });
    }
  }

  function updateShimConfig(tileId, partialConfig) {
    if (!state.shimConfigOverrides[tileId]) state.shimConfigOverrides[tileId] = {};
    const normalizedPartial = Object.assign({}, partialConfig);
    if (normalizedPartial.boundsPct) {
      normalizedPartial.boundsPct = normalizeBoundsPct(normalizedPartial.boundsPct);
    }
    Object.assign(state.shimConfigOverrides[tileId], normalizedPartial);

    if (typeof normalizedPartial.topMultiplier === 'number') {
      const existing = state.shimConfigOverrides[tileId].edgeMultipliers ||
        state.activeShims[tileId]?.config?.edgeMultipliers ||
        { top: 1.25, right: 1.0, bottom: 0.25, left: 1.0 };
      const nextMult = Object.assign({}, existing, { top: normalizedPartial.topMultiplier });
      state.shimConfigOverrides[tileId].edgeMultipliers = nextMult;
      normalizedPartial.edgeMultipliers = nextMult;
    }
    if (typeof normalizedPartial.featherDp === 'number' && normalizedPartial.innerFeatherDp == null) {
      normalizedPartial.innerFeatherDp = normalizedPartial.featherDp;
      state.shimConfigOverrides[tileId].innerFeatherDp = normalizedPartial.featherDp;
    } else if (typeof normalizedPartial.innerFeatherDp === 'number' && normalizedPartial.featherDp == null) {
      normalizedPartial.featherDp = normalizedPartial.innerFeatherDp;
      state.shimConfigOverrides[tileId].featherDp = normalizedPartial.innerFeatherDp;
    }

    const active = state.activeShims[tileId];
    if (active) {
      Object.assign(active.config, normalizedPartial);
      if (active.tile?.shim?.config) Object.assign(active.tile.shim.config, normalizedPartial);
      if (active.tile?.shim?.type === 'light_ring') {
        if (typeof normalizedPartial.targetBrightness === 'number' && active.config.boostBrightness !== false) {
          state.brightness = normalizedPartial.targetBrightness;
        }
        if (typeof normalizedPartial.amberRateTarget === 'number') {
          state.warmth = Math.max(0, Math.min(1, (normalizedPartial.amberRateTarget - 256) / 255));
        }
      }
    }
    savePersisted(state);
    emit('shimConfig');
  }

  function applySpatialBounds(tileId, boundsPct) {
    const norm = normalizeBoundsPct(boundsPct);
    if (!norm) return null;
    if (tileId) {
      updateShimConfig(tileId, { boundsPct: norm, dockPosition: 'custom_bounds' });
      const entry = state.activeShims[tileId];
      if (entry && entry.tile?.shim?.type === 'view_transform' && window.SolOSIOView && typeof window.SolOSIOView.toggleLens === 'function') {
        // Re-render happens automatically on 'shimConfig' emit in ShimRuntime
      }
      if (entry && entry.tile?.shim?.type === 'micro_applet' && window.SolOSIOApplet && typeof window.SolOSIOApplet.openApplet === 'function') {
        // Re-render happens automatically on 'shimConfig' emit in ShimRuntime
      }
    }
    return norm;
  }

  /**
   * Live "Draw on Glass" Spatial Direct-Manipulation Overlay (`beginDrawOnGlass` / `cancelDrawOnGlass`)
   * Retracts shade, mounts a 120Hz monochrome drafting reticle over `#dc1-screen`,
   * resolves rectangle OR `×` scribble into normalized `boundsPct` + semantic `regionLabel`.
   */
  function describeRegion(boundsPct, appId) {
    const cx = boundsPct.x + boundsPct.w / 2;
    const cy = boundsPct.y + boundsPct.h / 2;
    const v = cy < 34 ? 'Top' : cy > 66 ? 'Bottom' : 'Center';
    const h = cx < 34 ? 'Left' : cx > 66 ? 'Right' : 'Center';
    const appName = getApp(appId)?.name || appId || 'Screen';
    const pos = v === 'Center' && h === 'Center' ? 'Center' : (v === 'Center' ? h : (h === 'Center' ? v : `${v}-${h}`));
    return `${appName} · ${pos} (${Math.round(boundsPct.w)}% × ${Math.round(boundsPct.h)}%)`;
  }

  function cancelDrawOnGlass(invokeCancelCallback) {
    if (!activeDrawSession) return;
    const s = activeDrawSession;
    activeDrawSession = null;
    if (s.overlayEl && s.overlayEl.parentNode) s.overlayEl.parentNode.removeChild(s.overlayEl);
    if (s.keyHandler) window.removeEventListener('keydown', s.keyHandler);
    if (invokeCancelCallback !== false && typeof s.onCancel === 'function') {
      try { s.onCancel(); } catch (_) {}
    }
  }

  function beginDrawOnGlass(callback, opts) {
    cancelDrawOnGlass();
    const options = opts || {};
    const mode = options.mode === 'mask' ? 'mask' : 'place';
    const screenEl = document.getElementById('dc1-screen') || document.body;

    // Retract shade cleanly so user draws directly onto the live foreground app
    state.shadeOpen = false;
    state.shadePeekMode = false;
    emit('shade');

    const overlay = document.createElement('div');
    overlay.className = 'sol-dog-overlay';
    overlay.id = 'sol-draw-on-glass';
    overlay.setAttribute('role', 'region');
    overlay.setAttribute('aria-label', 'Draw on Glass spatial placement');

    const hint = options.hint || (mode === 'mask'
      ? 'Drag box or scribble ✗ over any region to place Paper Mat'
      : 'Drag box with stylus/pointer where you want this tool placed');

    overlay.innerHTML = `
      <div class="sol-dog-banner">
        <span>✎ ${mode === 'mask' ? 'DRAW ✗ TO MASK' : 'DRAW ON GLASS'} · ${esc(hint)}</span>
        <button type="button" class="sol-dog-cancel" data-dog-cancel="1">Cancel</button>
      </div>
      <svg class="sol-dog-svg-trail" preserveAspectRatio="none"></svg>
      <div class="sol-dog-rect ${mode === 'mask' ? 'is-mask' : ''}" data-dog-rect="1">
        <span class="sol-dog-callout" data-dog-callout="1"></span>
      </div>
    `;

    const rectEl = overlay.querySelector('[data-dog-rect]');
    const calloutEl = overlay.querySelector('[data-dog-callout]');
    const svgEl = overlay.querySelector('.sol-dog-svg-trail');
    const cancelBtn = overlay.querySelector('[data-dog-cancel]');

    let startPt = null;
    let points = [];
    let currentBounds = null;

    function getLocalPct(ev) {
      const r = overlay.getBoundingClientRect();
      const x = clamp(((ev.clientX - r.left) / Math.max(1, r.width)) * 100, 0, 100);
      const y = clamp(((ev.clientY - r.top) / Math.max(1, r.height)) * 100, 0, 100);
      return { x, y, px: ev.clientX - r.left, py: ev.clientY - r.top };
    }

    function detectScribbleX(pts) {
      if (mode === 'mask') return true;
      if (pts.length < 8) return false;
      let dirChangesX = 0;
      let lastDx = 0;
      for (let i = 1; i < pts.length; i++) {
        const dx = pts[i].px - pts[i - 1].px;
        if (Math.abs(dx) > 4) {
          if (lastDx !== 0 && Math.sign(dx) !== Math.sign(lastDx)) dirChangesX++;
          lastDx = dx;
        }
      }
      return dirChangesX >= 3;
    }

    overlay.addEventListener('pointerdown', (e) => {
      if (e.target.closest('[data-dog-cancel]')) return;
      e.preventDefault();
      if (overlay.setPointerCapture) {
        try { overlay.setPointerCapture(e.pointerId); } catch (_) {}
      }
      startPt = getLocalPct(e);
      points = [startPt];
      rectEl.classList.add('is-active');
      rectEl.style.left = `${startPt.x}%`;
      rectEl.style.top = `${startPt.y}%`;
      rectEl.style.width = '4%';
      rectEl.style.height = '4%';
    });

    overlay.addEventListener('pointermove', (e) => {
      if (!startPt) return;
      const cur = getLocalPct(e);
      points.push(cur);

      const minX = Math.min(...points.map((p) => p.x));
      const maxX = Math.max(...points.map((p) => p.x));
      const minY = Math.min(...points.map((p) => p.y));
      const maxY = Math.max(...points.map((p) => p.y));

      const w = clamp(Math.round(maxX - minX), 18, 96);
      const h = clamp(Math.round(maxY - minY), 12, 86);
      const x = clamp(Math.round(minX), 2, 100 - w);
      const y = clamp(Math.round(minY), 2, 100 - h);

      currentBounds = { x, y, w, h };
      rectEl.style.left = `${x}%`;
      rectEl.style.top = `${y}%`;
      rectEl.style.width = `${w}%`;
      rectEl.style.height = `${h}%`;

      const isMaskX = detectScribbleX(points);
      rectEl.classList.toggle('is-mask', isMaskX);
      calloutEl.textContent = (isMaskX ? '✗ Paper Mat · ' : '') + describeRegion(currentBounds, state.activeAppId);

      // Crisp 120Hz monochrome stylus ink trail (adapts automatically to Day & Dark Mode)
      const poly = points.map((p) => `${p.px.toFixed(1)},${p.py.toFixed(1)}`).join(' ');
      svgEl.innerHTML = `<polyline points="${poly}" fill="none" stroke="var(--dc-ink-max, #1A1A1A)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" stroke-dasharray="${isMaskX ? 'none' : '4 3'}" opacity="0.72"/>`;
    });

    const finish = () => {
      if (!startPt) return;
      const finalBounds = currentBounds || {
        x: clamp(Math.round(startPt.x - 18), 4, 56),
        y: clamp(Math.round(startPt.y - 12), 4, 64),
        w: 40,
        h: 28
      };
      const gestureType = detectScribbleX(points) ? 'mask_x' : 'rect';
      const regionLabel = describeRegion(finalBounds, state.activeAppId);
      const appId = state.activeAppId;

      startPt = null;
      if (activeDrawSession) activeDrawSession.onCancel = null;
      cancelDrawOnGlass(false);

      if (options.targetTileId) {
        applySpatialBounds(options.targetTileId, finalBounds);
      }

      if (typeof callback === 'function') {
        try {
          callback({ boundsPct: finalBounds, regionLabel, gestureType, appId });
        } catch (err) {
          console.error('[SolOSProto] beginDrawOnGlass callback error:', err);
        }
      }
    };

    overlay.addEventListener('pointerup', finish);
    overlay.addEventListener('pointercancel', cancelDrawOnGlass);
    cancelBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      cancelDrawOnGlass();
      showToast('Draw on Glass cancelled');
    });

    const keyHandler = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        cancelDrawOnGlass();
      }
    };
    window.addEventListener('keydown', keyHandler);

    screenEl.appendChild(overlay);
    activeDrawSession = { overlayEl: overlay, keyHandler, onCancel: typeof options.onCancel === 'function' ? options.onCancel : null };
    return { cancel: () => cancelDrawOnGlass(true) };
  }

  function getActivePillarTag(tile) {
    if (window.SolOSAiComposer && typeof window.SolOSAiComposer.getPillarForShim === 'function') {
      return window.SolOSAiComposer.getPillarForShim(tile);
    }
    const t = tile && tile.shim && tile.shim.type;
    if (['voice_commander', 'spatial_lasso', 'ink_checklist_modal'].includes(t)) {
      return { pillar: 'input', tag: 'INPUT', label: 'New Input', verb: 'Speak / Write IN' };
    }
    if (['view_transform', 'focus_mask', 'overlay_bar'].includes(t)) {
      return { pillar: 'view', tag: 'VIEW', label: 'View Transform', verb: 'Reshape VIEW' };
    }
    if (['micro_applet', 'floating_drawer'].includes(t)) {
      return { pillar: 'applet', tag: 'APPLET', label: 'MicroApplet', verb: 'Drop TOOL' };
    }
    if (t === 'cross_app_pipe') {
      return { pillar: 'pipe', tag: 'PIPE', label: 'Cross-App Pipe', verb: 'Send OUT' };
    }
    return { pillar: 'optic', tag: 'OPTIC', label: 'Optical / Hardware', verb: 'Adapt DC1' };
  }

  function openMemoryVault(opts) {
    state.shadeOpen = false;
    state.shadePeekMode = false;
    emit('shade');
    if (window.SolOSIOOutput && typeof window.SolOSIOOutput.openMemoryVaultModal === 'function') {
      return window.SolOSIOOutput.openMemoryVaultModal(api, opts);
    }
    showToast('Personal OS Memory Vault loading...');
    return null;
  }

  function getPillarSummary(appId) {
    const aid = appId || state.activeAppId;
    const slots = getContextualSlots(aid);
    const counts = { input: 0, view: 0, applet: 0, pipe: 0, optic: 0 };
    for (const s of slots) {
      const p = getActivePillarTag(s).pillar;
      if (p in counts) counts[p]++;
    }
    const activeEntries = Object.values(state.activeShims).filter((s) => s.appId === aid && !s.hiddenFromCount);
    const activeByPillar = { input: 0, view: 0, applet: 0, pipe: 0, optic: 0 };
    for (const a of activeEntries) {
      const p = getActivePillarTag(a.tile).pillar;
      if (p in activeByPillar) activeByPillar[p]++;
    }
    const vaultSnap = window.SolOSIOOutput && typeof window.SolOSIOOutput.getVaultSnapshot === 'function'
      ? window.SolOSIOOutput.getVaultSnapshot()
      : null;
    const pipeHistory = window.SolOSIOOutput && typeof window.SolOSIOOutput.getPipeHistory === 'function'
      ? window.SolOSIOOutput.getPipeHistory()
      : [];

    return {
      appId: aid,
      counts,
      activeCount: activeEntries.length,
      activeByPillar,
      totalSlots: slots.length,
      memoryCount: vaultSnap && Array.isArray(vaultSnap.entries) ? vaultSnap.entries.length : 0,
      pipeHistoryCount: Array.isArray(pipeHistory) ? pipeHistory.length : 0
    };
  }

  const HARD_EXCLUDED_SEGMENT_RE = /(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank|banking|chase|wellsfargo|bofa|citi|citimobile|amex|schwab|fidelity|vanguard|capitalone|paypal|venmo|cashapp|coinbase|robinhood|password|onepassword|1password|bitwarden|lastpass|dashlane|yubico|aegis|authenticator|authy|duosecurity|wallet|keychain|passkey|samsungpass|2fa|totp|mychart|healthconnect|betterhelp|talkspace|permissioncontroller|packageinstaller|keyguard)([._-]|$)|banking|bankofamerica|wellsfargomobile|proton\.android\.pass|gms\.auth/i;

  function resolveArchetype(pkgOrAppId, runtimeSignals) {
    const signals = runtimeSignals || {};
    const raw = String(pkgOrAppId || state.activeAppId || '').toLowerCase();
    const isExcludedPkg = window.SolOSAiComposer && typeof window.SolOSAiComposer.isPackageHardExcluded === 'function'
      ? window.SolOSAiComposer.isPackageHardExcluded(pkgOrAppId)
      : HARD_EXCLUDED_SEGMENT_RE.test(raw);

    // Stage 0: Hard Exclusion Envelope (BEFORE dynamic sub-mode FSM or archetype matching!)
    if (signals.isFlagSecure || signals.isLockscreen || signals.hasPasswordField || isExcludedPkg) {
      const reason = signals.isFlagSecure ? 'FLAG_SECURE window'
        : signals.isLockscreen ? 'Lockscreen / Keyguard'
          : signals.hasPasswordField ? 'Password input field visible'
            : `Excluded security/finance package (${pkgOrAppId})`;
      return {
        id: 'blocked_security_exclusion',
        name: 'Hard-Excluded Surface',
        blocked: true,
        reason
      };
    }

    const list = (state.archetypes && (state.archetypes.archetypes || state.archetypes)) || null;
    const findById = (id) => {
      if (Array.isArray(list)) return list.find((a) => a.id === id) || null;
      if (list && typeof list === 'object') return list[id] || null;
      return null;
    };

    // Dynamic Sub-Mode FSM overrides (Slack Huddle -> video_meeting; Browser PDF -> pdf_textbook_reader)
    if (signals.activeVoiceOrCam) {
      return findById('video_meeting') || { id: 'video_meeting', name: 'Video Meeting (Active Stream)' };
    }
    if (signals.openMime && String(signals.openMime).toLowerCase().includes('pdf')) {
      return findById('pdf_textbook_reader') || { id: 'pdf_textbook_reader', name: 'PDF / Textbook Reader' };
    }
    if (signals.openMime && /(wordprocessingml|msword|opendocument\.text)/i.test(String(signals.openMime))) {
      return findById('word_doc_editor') || { id: 'word_doc_editor', name: 'Document Editor (Track Changes)' };
    }
    if (signals.activeMediaSession) {
      return findById('media_audio_practice') || { id: 'media_audio_practice', name: 'Media / Audio Practice' };
    }

    if (Array.isArray(list)) {
      const exact = list.find((a) =>
        a.id === raw ||
        (Array.isArray(a.packageHints) && a.packageHints.some((p) => raw.includes(String(p).toLowerCase()))) ||
        (Array.isArray(a.examplePackages) && a.examplePackages.some((p) => raw.includes(String(p).toLowerCase()))) ||
        (a.detectionSignals && Array.isArray(a.detectionSignals.packageKeywords) && a.detectionSignals.packageKeywords.some((kw) => raw.includes(String(kw).toLowerCase())))
      );
      if (exact) return exact;
    } else if (list && typeof list === 'object') {
      for (const [k, a] of Object.entries(list)) {
        if (k === raw || a.id === raw) return a;
        const hints = a.packageHints || a.examplePackages || a.packages || [];
        if (Array.isArray(hints) && hints.some((p) => raw.includes(String(p).toLowerCase()))) return a;
      }
    }
    const app = getApp(raw);
    if (app && app.archetype) return findById(app.archetype) || { id: app.archetype, name: app.category || app.archetype };
    if (/word|docs|office|writer|collabora/.test(raw)) return findById('word_doc_editor') || { id: 'word_doc_editor', name: 'Document Editor (Track Changes)' };
    if (/pdf|xodo|readera|adobe|librera|foxit|vitalbook|textbook/.test(raw)) return findById('pdf_textbook_reader') || { id: 'pdf_textbook_reader', name: 'PDF / Textbook Reader' };
    if (/whatsapp|telegram|signal|slack|discord|mail|inbox|outlook|spark/.test(raw)) return findById('inbox_messaging') || { id: 'inbox_messaging', name: 'Inbox & Messaging' };
    if (/teams|meet|zoom|webex|facetime/.test(raw)) return findById('video_meeting') || { id: 'video_meeting', name: 'Video Meeting' };
    if (/notion|obsidian|todoist|ticktick|calendar|things|linear/.test(raw)) return findById('task_calendar_planner') || { id: 'task_calendar_planner', name: 'Task & Calendar Planner' };
    return findById('web_longform_browser') || { id: 'general_app', name: 'General Sol:OS App' };
  }

  function setActiveApp(appId, opts) {
    if (!state.catalog || !state.catalog.apps[appId]) return;
    endPreviewSession();
    cancelDrawOnGlass(false);
    const prev = state.activeAppId;
    if (prev !== appId && state.prefs.autoOffOnAppExit) {
      for (const [tid, entry] of Object.entries(state.activeShims)) {
        if (entry.appId === prev && !entry.config?.keepAcrossApps && !entry.parentTileId) {
          setShimActive(tid, false, prev, { silent: true });
        }
      }
      // Also close imperative View Lenses & non-pinned MicroApplets scoped to `prev` so zero overlays bleed across apps!
      if (window.SolOSIOView && typeof window.SolOSIOView.closeAllLenses === 'function') {
        try { window.SolOSIOView.closeAllLenses(prev, api); } catch (_) {}
      }
      if (window.SolOSIOApplet && typeof window.SolOSIOApplet.getActiveApplets === 'function' && typeof window.SolOSIOApplet.closeApplet === 'function') {
        try {
          for (const ap of window.SolOSIOApplet.getActiveApplets()) {
            if (ap && ap.appId === prev && !ap.keepAcrossApps) {
              window.SolOSIOApplet.closeApplet(ap.id);
            }
          }
        } catch (_) {}
      }
    }
    state.activeAppId = appId;
    if (opts && opts.closeShade) {
      state.shadeOpen = false;
      state.shadePeekMode = false;
    }
    emit('app');
  }

  function swapSlot(appId, slotIndex, newTileOrId) {
    const aid = appId || state.activeAppId;
    const app = getApp(aid);
    if (!app || slotIndex < 0 || slotIndex > 5) return;
    const current = getContextualSlots(aid).map((t) => t.id);
    const newId = typeof newTileOrId === 'string' ? newTileOrId : newTileOrId.id;

    if (typeof newTileOrId === 'object' && !findRawTileById(newId, aid)) {
      if (!state.customShimsByApp[aid]) state.customShimsByApp[aid] = [];
      state.customShimsByApp[aid].unshift(deepClone(newTileOrId));
    }

    const existingIdx = current.indexOf(newId);
    if (existingIdx !== -1 && existingIdx !== slotIndex) {
      const tmp = current[slotIndex];
      current[slotIndex] = newId;
      current[existingIdx] = tmp;
    } else {
      current[slotIndex] = newId;
    }

    state.slotOverrides[aid] = current;
    savePersisted(state);
    const tile = findRawTileById(newId, aid)?.tile;
    showToast(`Slot ${slotIndex + 1} updated → ${tile ? tile.label : newId}`);
    emit('slots');
  }

  function reorderSlots(appId, fromIndex, toIndex) {
    const aid = appId || state.activeAppId;
    if (fromIndex === toIndex || fromIndex < 0 || toIndex < 0 || fromIndex > 5 || toIndex > 5) return;
    const current = getContextualSlots(aid).map((t) => t.id);
    const tmp = current[fromIndex];
    current[fromIndex] = current[toIndex];
    current[toIndex] = tmp;
    state.slotOverrides[aid] = current;
    savePersisted(state);
    emit('slots');
  }

  function addCustomShim(appId, tile, bindToSlotIndex) {
    const aid = appId || state.activeAppId;
    if (state.previewSession && state.previewSession.tileId === tile.id) {
      if (state.activeShims[tile.id]) state.activeShims[tile.id].isPreview = false;
      state.previewSession = null;
    }
    if (!state.customShimsByApp[aid]) state.customShimsByApp[aid] = [];
    const copy = deepClone(tile);
    copy.source = 'ai';
    state.customShimsByApp[aid] = state.customShimsByApp[aid].filter((t) => t.id !== copy.id);
    state.customShimsByApp[aid].unshift(copy);
    if (typeof bindToSlotIndex === 'number' && bindToSlotIndex >= 0 && bindToSlotIndex <= 5) {
      swapSlot(aid, bindToSlotIndex, copy.id);
    } else {
      savePersisted(state);
      showToast(`Added "${copy.label}" to ${getApp(aid)?.name || aid} AI Shims`);
      emit('slots');
    }
    return copy;
  }

  function removeCustomShim(appId, tileId) {
    const aid = appId || state.activeAppId;
    if (state.activeShims[tileId]) setShimActive(tileId, false, aid);
    if (state.customShimsByApp[aid]) {
      state.customShimsByApp[aid] = state.customShimsByApp[aid].filter((t) => t.id !== tileId);
    }
    savePersisted(state);
    emit('slots');
  }

  function resetAppSlots(appId) {
    const aid = appId || state.activeAppId;
    delete state.slotOverrides[aid];
    savePersisted(state);
    showToast(`${getApp(aid)?.name || aid} shortcuts reset to defaults`);
    emit('slots');
  }

  function resetDemo() {
    endPreviewSession();
    cancelDrawOnGlass();
    if (window.SolOSIOInput && typeof window.SolOSIOInput.close === 'function') window.SolOSIOInput.close();
    if (window.SolOSIOView && typeof window.SolOSIOView.closeAllLenses === 'function') window.SolOSIOView.closeAllLenses();
    if (window.SolOSIOApplet && typeof window.SolOSIOApplet.closeApplet === 'function') window.SolOSIOApplet.closeApplet();
    if (window.SolOSIOOutput && typeof window.SolOSIOOutput.close === 'function') window.SolOSIOOutput.close();
    if (window.SolOSIOOutput && typeof window.SolOSIOOutput.resetVault === 'function') window.SolOSIOOutput.resetVault();
    if (window.SolOSImageOcclusion && typeof window.SolOSImageOcclusion.close === 'function') window.SolOSImageOcclusion.close();
    for (const tid of Object.keys(state.activeShims)) {
      delete state.activeShims[tid];
    }
    state.priorDisplaySnapshot = null;
    state.slotOverrides = {};
    state.customShimsByApp = {};
    state.shimConfigOverrides = {};
    state.appData = deepClone(DEFAULT_APP_DATA);
    state.activeAppId = 'zoom';
    state.shadeOpen = false;
    state.shadePeekMode = false;
    state.nightAmbience = true;
    state.brightness = 0.56;
    state.warmth = 0.42;
    state.systemSettings = { wifi: true, bluetooth: true, quiet: false, dark: false, rotation: true, airplane: false };
    try { localStorage.removeItem(STORAGE_KEY); } catch (_) {}
    showToast('Prototype reset to fresh DC1 Universal I/O state');
    emit('app');
    emit('shims');
    emit('shade');
  }

  function formatBrightnessZone(val) {
    if (val <= 0.03) return 'pure reflective';
    if (val <= 0.25) return 'candlelit';
    if (val <= 0.6) return 'paper-like';
    return 'bright fill';
  }

  const api = {
    getState: () => state,
    subscribe(fn) {
      listeners.add(fn);
      return () => listeners.delete(fn);
    },

    // Catalog & derived getters
    getAppsList() {
      return state.catalog ? Object.values(state.catalog.apps) : [];
    },
    getPinnedApps,
    getSystemSettings,
    getContextualSlots: getContextualSlotsWithArchetypeFallback,
    getAlternateTiles,
    getCrossAppAlternates,
    getCustomShims,
    getActiveShimsForApp(appId) {
      const aid = appId || state.activeAppId;
      return Object.values(state.activeShims).filter((s) => s.appId === aid && !s.hiddenFromCount);
    },
    getAllActiveShims() {
      return Object.values(state.activeShims).filter((s) => !s.hiddenFromCount);
    },
    isShimActive(tileId) {
      if (tileId === 'spotify_like_track') return Boolean(state.appData.spotify.liked);
      return Boolean(state.activeShims[tileId]);
    },
    isSessionGuardActive(appId) {
      const aid = appId || state.activeAppId;
      return Object.values(state.activeShims).some((s) => s.appId === aid && !s.hiddenFromCount && !s.isPreview);
    },
    getTileById(tileId, appId) {
      const found = findRawTileById(tileId, appId);
      return found ? mergeTileConfig(found.tile) : null;
    },
    getShimConfig(tileId) {
      const active = state.activeShims[tileId];
      if (active) return active.config;
      const t = this.getTileById(tileId);
      return t?.shim?.config || {};
    },

    // Universal App I/O & Draw-on-Glass Helpers (for UX Studio & Permutations)
    beginDrawOnGlass,
    cancelDrawOnGlass,
    applySpatialBounds,
    getActivePillarTag,
    openMemoryVault,
    getPillarSummary,
    resolveArchetype,
    normalizeBoundsPct,

    // Mutations
    setActiveApp,
    setActivePerm(permId) {
      if (!permId) return;
      state.activePermId = permId.toLowerCase();
      emit('perm');
    },
    setShadeOpen(open) {
      state.shadeOpen = Boolean(open);
      if (!state.shadeOpen) state.shadePeekMode = false;
      emit('shade');
    },
    setShadePeek(mode) {
      const next = mode === 'scrub' || mode === 'modal' ? mode : false;
      if (state.shadePeekMode === next) return;
      state.shadePeekMode = next;
      emit('peek');
    },
    closeShade() {
      state.shadeOpen = false;
      state.shadePeekMode = false;
      emit('shade');
    },
    dismissShade() {
      state.shadeOpen = false;
      state.shadePeekMode = false;
      emit('shade');
    },
    toggleShade() {
      state.shadeOpen = !state.shadeOpen;
      if (!state.shadeOpen) state.shadePeekMode = false;
      emit('shade');
    },
    getMountElement() {
      return document.getElementById('dc1-screen') || document.querySelector('.dc1-screen') || document.body;
    },
    addTodoistTasks(tasks) {
      if (!Array.isArray(tasks) || tasks.length === 0) return;
      const incoming = tasks.map((t, idx) => ({
        id: 't_ink_' + Date.now().toString(36) + '_' + idx,
        title: (t.title || 'Handwritten task').trim(),
        due: t.due || 'Today',
        meta: [t.due || 'Today', t.attachments && t.attachments.length ? `Ink OCR · ${t.attachments.length} diagram${t.attachments.length > 1 ? 's' : ''}` : 'Ink OCR'].join(' · '),
        priority: Number(t.priority) || 4,
        done: Boolean(t.completed),
        fromInk: true,
        attachments: Array.isArray(t.attachments)
          ? t.attachments.map((a) => ({
              label: a.label || 'Sketch',
              dataUrl: a.dataUrl || '',
              width: a.width || 0,
              height: a.height || 0,
              distancePx: a.distancePx
            }))
          : []
      }));
      state.appData.todoist.tasks = [...incoming, ...state.appData.todoist.tasks];
      state.appData.todoist.filter = 'today';
      if (state.activeAppId !== 'todoist') state.activeAppId = 'todoist';
      state.shadeOpen = false;
      state.shadePeekMode = false;
      const attachCount = incoming.reduce((acc, x) => acc + (x.attachments?.length || 0), 0);
      showToast(
        attachCount > 0
          ? `Added ${incoming.length} Todoist task${incoming.length > 1 ? 's' : ''} + ${attachCount} diagram attachment${attachCount > 1 ? 's' : ''}`
          : `Added ${incoming.length} Todoist task${incoming.length > 1 ? 's' : ''} from Ink Checklist`
      );
      emit('appData');
    },
    setNightAmbience(val) {
      state.nightAmbience = Boolean(val);
      emit('ambience');
    },
    setBrightness(val) {
      state.brightness = Math.max(0, Math.min(1, Number(val)));
      emit('display');
    },
    setWarmth(val) {
      state.warmth = Math.max(0, Math.min(1, Number(val)));
      emit('display');
    },
    toggleSystemSetting(key) {
      if (!(key in state.systemSettings)) return;
      state.systemSettings[key] = !state.systemSettings[key];
      if (key === 'airplane' && state.systemSettings.airplane) {
        state.systemSettings.wifi = false;
        state.systemSettings.bluetooth = false;
      }
      const meta = (state.catalog?.systemSettings || []).find((s) => s.settingKey === key);
      showToast(`${meta ? meta.label : key}: ${state.systemSettings[key] ? 'On' : 'Off'}`);
      emit('system');
    },
    triggerTile,
    setShimActive,
    updateShimConfig,
    swapSlot,
    reorderSlots,
    addCustomShim,
    removeCustomShim,
    resetAppSlots,
    resetDemo,
    setPref(key, value) {
      state.prefs[key] = value;
      savePersisted(state);
      emit('prefs');
    },
    showToast,
    updateAppData(appId, updater) {
      const target = state.appData[appId];
      if (!target) return;
      if (typeof updater === 'function') updater(target);
      else if (updater && typeof updater === 'object') Object.assign(target, updater);
      if (appId === 'spotify') {
        if (state.appData.spotify.liked && !state.activeShims.spotify_like_track) {
          const t = findRawTileById('spotify_like_track', 'spotify')?.tile;
          if (t) state.activeShims.spotify_like_track = { tileId: t.id, appId: 'spotify', tile: mergeTileConfig(t), config: {}, startedAt: Date.now(), paused: false };
        } else if (!state.appData.spotify.liked && state.activeShims.spotify_like_track) {
          delete state.activeShims.spotify_like_track;
        }
      }
      emit('appData');
    },
    addDrawerNote(persistKey, text) {
      const clean = (text || '').trim();
      if (!clean) return;
      if (!state.drawerNotes[persistKey]) state.drawerNotes[persistKey] = [];
      state.drawerNotes[persistKey].unshift(clean);
      if (persistKey === 'todoist_inbox_drafts' || persistKey === 'notes_zoom_followup') {
        state.appData.todoist.tasks.unshift({
          id: 't_d_' + Date.now().toString(36),
          title: clean,
          due: 'Today',
          meta: 'Today · Quick Capture',
          priority: 2,
          done: false
        });
      } else if (persistKey === 'calendar_quick_events') {
        state.appData.calendar.events.push({
          id: 'e_' + Date.now().toString(36),
          time: '21:45',
          duration: '30m',
          title: clean,
          location: 'Added via Sol:OS Shim',
          past: false
        });
      } else if (persistKey === 'kindle_vocab' || persistKey === 'anki_new_cards') {
        const parts = clean.split(/::|—|-/);
        state.appData.anki.cards.unshift({
          front: (parts[0] || clean).trim(),
          back: (parts[1] || 'Added from Kindle/Anki contextual shim.').trim()
        });
        state.appData.anki.due += 1;
      } else if (persistKey === 'chatgpt_prompts') {
        state.appData.chatgpt.messages.push({ role: 'user', text: clean });
        state.appData.chatgpt.messages.push({
          role: 'assistant',
          text: `Applying prompt template to current context: "${clean.slice(0, 72)}" — ready for next step.`
        });
      } else if (persistKey === 'email_reply_snippets') {
        state.appData.email.draftReply = clean;
      } else if (persistKey === 'word_redline_notes') {
        state.appData.word.comments.unshift({
          id: 'wc_' + Date.now().toString(36),
          clause: '§4.2',
          author: 'Anjan',
          text: clean
        });
      }
      savePersisted(state);
      emit('appData');
    },
    getDrawerNotes(persistKey) {
      return state.drawerNotes[persistKey] || [];
    },

    // AI, Refinement, Verification & Transactional Preview
    synthesizeShim(prompt, appId) {
      if (!window.SolOSAiComposer) throw new Error('SolOSAiComposer not loaded');
      return window.SolOSAiComposer.synthesize(prompt, appId || state.activeAppId, state.catalog);
    },
    refineShim(baseDraft, deltaPrompt, lockedParams) {
      if (!window.SolOSAiComposer) throw new Error('SolOSAiComposer not loaded');
      return window.SolOSAiComposer.refine(baseDraft, deltaPrompt, lockedParams, state.catalog);
    },
    verifyShim(tile, appId) {
      if (!window.SolOSAiComposer) return { ok: true, errors: [], warnings: [] };
      return window.SolOSAiComposer.verify(tile, getApp(appId));
    },
    beginPreviewSession,
    endPreviewSession,
    testShimLive(tile, appId) {
      return beginPreviewSession(tile, appId);
    },
    openCustomizer(appId, slotIndex, options) {
      const impl = customizerImpl || window.SolOSCustomizeModal;
      if (impl && typeof impl.open === 'function') {
        impl.open(appId || state.activeAppId, slotIndex, options || {}, api);
      } else {
        showToast('Customizer loading...');
      }
    },
    closeCustomizer() {
      endPreviewSession();
      state.shadePeekMode = false;
      emit('peek');
      const impl = customizerImpl || window.SolOSCustomizeModal;
      if (impl && typeof impl.close === 'function') impl.close();
    },

    // UI utilities
    icon(name, size) {
      return window.SolOSIcons ? window.SolOSIcons.render(name, size) : '';
    },
    formatBrightnessZone,
    formatTime: () => '8:18',
    formatDate: () => 'Tue, Dec 29 · Night'
  };

  async function initCatalog() {
    const urls = ['./data/contextual-shortcuts.json', '../spec/contextual-shortcuts.json'];
    let data = null;
    for (const url of urls) {
      try {
        const res = await fetch(url);
        if (res.ok) {
          data = await res.json();
          break;
        }
      } catch (_) {}
    }
    if (!data) throw new Error('Failed to load contextual-shortcuts.json');

    // Load generalized app-archetypes.json cleanly if available
    for (const aUrl of ['./data/app-archetypes.json', '../spec/app-archetypes.json']) {
      try {
        const res = await fetch(aUrl);
        if (res.ok) {
          state.archetypes = await res.json();
          break;
        }
      } catch (_) {}
    }

    // Merge generalized archetype demo apps (MS Word Track Changes & PDF Textbook) alongside the 8 priority apps!
    const generalized = buildGeneralizedArchetypeApps();
    if (!data.apps.word) data.apps.word = generalized.word;
    if (!data.apps.pdf_textbook) data.apps.pdf_textbook = generalized.pdf_textbook;

    if (data.apps?.zoom?.defaults) {
      const ring = data.apps.zoom.defaults.find((t) => t.id === 'zoom_light_ring');
      if (ring && ring.shim && ring.shim.config) {
        if (ring.shim.config.archCutoutDp == null) ring.shim.config.archCutoutDp = 68;
        if (ring.shim.config.innerFeatherDp == null) ring.shim.config.innerFeatherDp = 8;
        if (!ring.shim.config.edgeMultipliers) {
          ring.shim.config.edgeMultipliers = { top: 1.25, right: 1.0, bottom: 0.25, left: 1.0 };
        }
      }
    }

    state.catalog = data;
    state.ready = true;

    try {
      const qs = new URLSearchParams(window.location.search);
      const p = qs.get('perm');
      if (p && ['a', 'b', 'c', 'd', 'e'].includes(p.toLowerCase())) state.activePermId = p.toLowerCase();
      const a = qs.get('app');
      if (a && data.apps[a.toLowerCase()]) state.activeAppId = a.toLowerCase();
      const sh = qs.get('shade');
      if (sh === '0' || sh === 'false') state.shadeOpen = false;
      if (sh === '1' || sh === 'true') state.shadeOpen = true;
      const n = qs.get('night');
      if (n === '0' || n === 'false') state.nightAmbience = false;
      if (n === '1' || n === 'true') state.nightAmbience = true;
    } catch (_) {}

    emit('ready');
    return state;
  }

  window.SolOSProto = {
    registerPermutation(id, def) {
      const key = String(id).toLowerCase();
      permutations.set(key, Object.assign({ id: key }, def));
      emit('permutationRegistered');
    },
    registerCustomizer(impl) {
      customizerImpl = impl;
    },
    getPermutation(id) {
      return permutations.get(String(id).toLowerCase()) || null;
    },
    getPermutations() {
      return ['a', 'b', 'c', 'd', 'e'].map((k) => permutations.get(k)).filter(Boolean);
    },
    getApi: () => api,
    init: initCatalog
  };
})();
