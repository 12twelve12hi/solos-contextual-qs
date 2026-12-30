/**
 * Sol:OS Pillar 4 — Universal New Output, Cross-App Data Pipes & Personal OS Memory Vault
 *
 * Breaks the 3rd-party app silo monopoly on Daylight DC1 LivePaper (60–120Hz 8-bit grayscale):
 *   SourceAdapter ──▶ EntityExtractor ──▶ ConsentStage (Taint & Policy) ──▶ SinkAdapter + Memory Vault
 *
 * Flagship live cross-app pipes (real live mutations across the 8 simulated apps + 1-tap Undo):
 *   1. kindle_to_anki            : Kindle highlight ──▶ Anki Cloze Card + Memory Vault
 *   2. zoom_to_todoist_memory    : Zoom takeaways   ──▶ Todoist Tasks + Rachel Personal Memory
 *   3. email_to_calendar_todoist : Email proposal   ──▶ Calendar Focus Block + Todoist Follow-Up + Memory
 *   4. chatgpt_to_vault          : ChatGPT response ──▶ Multi-Sink (Todoist / Anki / Markdown Vault)
 *
 * Exposes `window.SolOSIOOutput`:
 *   openPipeStudio(pipeIdOrConfig, api)
 *   runPipe(pipeSpec, payload, api)
 *   getMemoryForContext(appId, query?)
 *   addMemoryEntry(entry)
 *   getPipeHistory()
 *   undoLastPipe(api)
 *   openMemoryVaultModal(api)
 */
(function (root) {
  'use strict';

  const STORAGE_KEY = 'solos_memory_vault_v1';
  const SCHEMA_VERSION = '2.0.0';
  const MODAL_ID = 'sol-io-output-modal';

  const ALLOWED_SINKS = new Set([
    'anki',
    'todoist',
    'calendar',
    'memory_vault',
    'markdown_vault',
    'clipboard'
  ]);

  const BLOCKED_PACKAGE_PREFIXES = [
    'com.chase.',
    'com.bankofamerica.',
    'com.wf.wellsfargomobile',
    'com.wellsfargo.',
    'com.citi.',
    'com.citibank.',
    'com.usbank.',
    'com.capitalone.',
    'com.pnc.',
    'com.ally.',
    'com.schwab.',
    'com.fidelity.',
    'com.vanguard.',
    'com.mybank.',
    'com.firstbank.',
    'com.americanexpress.',
    'com.paypal.',
    'com.venmo',
    'com.coinbase.',
    'com.robinhood.',
    'com.agilebits.onepassword',
    'com.onepassword.',
    'com.x8bit.bitwarden',
    'com.lastpass.',
    'com.dashlane',
    'com.google.android.apps.authenticator2',
    'com.authy.',
    'com.duosecurity.',
    'com.okta.',
    'com.azure.authenticator',
    'com.samsung.android.samsungpass',
    'proton.android.pass',
    'com.yubico.',
    'com.beemdevelopment.aegis',
    'epic.mychart',
    'com.google.android.healthconnect',
    'com.betterhelp.',
    'com.talkspace.',
    'com.android.permissioncontroller',
    'com.google.android.permissioncontroller',
    'com.android.packageinstaller',
    'com.android.gms.auth',
    'com.android.systemui.keyguard'
  ];

  // Segment-bounded banking match so student exam-prep apps (com.uworld.qbank, org.medschool.questionbank,
  // com.example.databank) are NEVER falsely blocked while real banking packages stay 100% hard-blocked.
  const BANKING_PACKAGE_REGEX = /(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank)([._-]|$)|banking/;

  const BLOCKED_PACKAGE_KEYWORDS = [
    'authenticator', 'password', 'keychain', 'wallet', 'passkey', '2fa', 'totp'
  ];

  const APP_LABELS = {
    kindle: 'Kindle',
    pdf_textbook: 'PDF Textbook',
    word: 'MS Word',
    anki: 'Anki',
    zoom: 'Zoom',
    todoist: 'Todoist',
    email: 'Email',
    calendar: 'Calendar',
    chatgpt: 'ChatGPT',
    spotify: 'Spotify',
    memory_vault: 'Memory Vault',
    markdown_vault: 'Markdown Vault',
    clipboard: 'Clipboard'
  };

  const BUILTIN_PIPES = [
    {
      pipeId: 'kindle_to_anki',
      title: 'Kindle → Anki Cloze Card',
      shortTitle: 'Kindle → Anki',
      sourceApp: 'kindle',
      sourcePackage: 'com.amazon.kindle',
      extractorKind: 'cloze_flashcard',
      sinks: ['anki', 'memory_vault'],
      requireConsent: true,
      writeToMemoryVault: true,
      memoryTargetEntryId: 'mem_book_timeless_way',
      description: 'Extracts active Kindle highlight + citation into a Cloze flashcard and injects it live into Anki.'
    },
    {
      pipeId: 'pdf_region_to_anki',
      title: 'PDF Textbook → Anki Cloze Card',
      shortTitle: 'PDF → Anki',
      sourceApp: 'pdf_textbook',
      sourcePackage: 'com.xodo.pdf.reader',
      extractorKind: 'cloze_flashcard',
      sinks: ['anki', 'memory_vault'],
      requireConsent: true,
      writeToMemoryVault: true,
      memoryTargetEntryId: '',
      description: 'Extracts active PDF textbook equation, theorem & diagram citation into an Anki Cloze card.'
    },
    {
      pipeId: 'zoom_to_todoist_memory',
      title: 'Zoom → Todoist + Rachel Memory',
      shortTitle: 'Zoom → Todoist + Mem',
      sourceApp: 'zoom',
      sourcePackage: 'us.zoom.videomeetings',
      extractorKind: 'meeting_takeaways',
      sinks: ['todoist', 'memory_vault'],
      requireConsent: true,
      writeToMemoryVault: true,
      memoryTargetEntryId: 'mem_person_rachel',
      description: 'Converts coaching call takeaways into live Todoist tasks and enriches Rachel’s Context Briefing.'
    },
    {
      pipeId: 'email_to_calendar_todoist',
      title: 'Email → Calendar + Todoist',
      shortTitle: 'Email → Cal + Todo',
      sourceApp: 'email',
      sourcePackage: 'com.google.android.gm',
      extractorKind: 'email_schedule_task',
      sinks: ['calendar', 'todoist', 'memory_vault'],
      requireConsent: true,
      writeToMemoryVault: true,
      memoryTargetEntryId: 'mem_person_rachel',
      description: 'Creates a live Calendar focus block AND a Todoist follow-up task from Rachel’s email in one tap.'
    },
    {
      pipeId: 'doc_obligations_to_calendar_todoist',
      title: 'MS Word Redlines → Calendar + Todoist',
      shortTitle: 'Word → Cal + Todo',
      sourceApp: 'word',
      sourcePackage: 'com.microsoft.office.word',
      extractorKind: 'email_schedule_task',
      sinks: ['calendar', 'todoist', 'memory_vault'],
      requireConsent: true,
      writeToMemoryVault: true,
      memoryTargetEntryId: '',
      description: 'Extracts contract deadlines and redline review actions from MS Word into Calendar + Todoist.'
    },
    {
      pipeId: 'chatgpt_to_vault',
      title: 'ChatGPT → Multi-Sink Export',
      shortTitle: 'ChatGPT → Multi-Sink',
      sourceApp: 'chatgpt',
      sourcePackage: 'com.openai.chatgpt',
      extractorKind: 'structured_export',
      sinks: ['todoist', 'anki', 'markdown_vault', 'memory_vault'],
      requireConsent: true,
      writeToMemoryVault: true,
      memoryTargetEntryId: 'mem_project_q3_launch',
      description: 'Routes structured bullets, flashcards, and Markdown notes from ChatGPT to Todoist, Anki, or Vault.'
    }
  ];

  const OAUTH_BRIDGES = [
    { id: 'local_vault', name: 'Personal OS Memory Vault', protocol: 'Local-First JSON Graph', status: 'CONNECTED', scope: 'On-device · zero cloud sync' },
    { id: 'todoist_v1', name: 'Todoist Unified API v1', protocol: 'OAuth 2.0 / Bearer', status: 'CONNECTED', scope: 'tasks:write · projects:read' },
    { id: 'anki_intent', name: 'AnkiDroid Intent Bridge', protocol: 'ACTION_SEND + DO_SYNC', status: 'CONNECTED', scope: 'deck:append · cloze:create' },
    { id: 'calendar_contract', name: 'CalendarContract Provider', protocol: 'AOSP ACTION_INSERT', status: 'CONNECTED', scope: 'events:insert · focus_blocks' },
    { id: 'markdown_vault', name: 'Local Markdown Vault', protocol: 'Scoped filesDir/*.md', status: 'CONNECTED', scope: 'vault/exports/*.md' }
  ];

  function createSeedVault() {
    const base = 1767040000000;
    return {
      schemaVersion: SCHEMA_VERSION,
      entities: [
        {
          id: 'mem_person_rachel',
          type: 'person',
          title: 'Rachel · Executive Coach',
          summary: 'Weekly founder coaching · Tue 8:00 PM Zoom calls. Focuses on crisp 1-decision framing and calm execution.',
          sourceApp: 'zoom',
          contactKey: 'rachel',
          tags: ['coaching', 'vip', 'founder', 'rachel', 'zoom', 'email'],
          notes: [
            'Open ask: Bring 1 product decision for clarity + 1 shipping win tonight',
            'Dec 22 session: Prioritize Universal 3rd-Party App I/O over single-app hacks',
            'Style preference: 3 bullets max, explicit owner + ship date'
          ],
          relatedApps: ['zoom', 'calendar', 'email', 'todoist'],
          relatedPackages: ['us.zoom.videomeetings', 'com.google.android.calendar', 'com.google.android.gm', 'com.todoist'],
          createdAtMs: base,
          updatedAtMs: base + 3600000
        },
        {
          id: 'mem_project_q3_launch',
          type: 'project',
          title: 'Q3 Sol:OS Launch',
          summary: 'Daylight DC1 milestone delivering Universal 3rd-Party App I/O across Input, View, MicroApplets, and Cross-App Pipes.',
          sourceApp: 'todoist',
          contactKey: '',
          tags: ['solos', 'launch', 'q3', 'dc1', 'roadmap', 'livepaper'],
          notes: [
            '4 Equal Pillars: New Input, New View, Bounded MicroApplets, Cross-App Output Pipes',
            'Hardware profile: LivePaper 60–120Hz reflective LCD, strict 8-bit grayscale'
          ],
          relatedApps: ['todoist', 'calendar', 'chatgpt'],
          relatedPackages: ['com.todoist', 'com.google.android.calendar', 'com.openai.chatgpt'],
          createdAtMs: base,
          updatedAtMs: base + 1800000
        },
        {
          id: 'mem_book_deep_work',
          type: 'book',
          title: 'Cal Newport — Deep Work',
          summary: 'Rules for focused success in a distracted world. Core reading reference for Free-Blocks and Focus Masks.',
          sourceApp: 'kindle',
          contactKey: '',
          tags: ['book', 'deep-work', 'focus', 'kindle', 'anki'],
          notes: [
            'Ch. 2: Schedule deep work blocks in advance before opening inbox',
            'Key principle: Batching context switches sharply reduces attention residue'
          ],
          relatedApps: ['kindle', 'anki', 'calendar'],
          relatedPackages: ['com.amazon.kindle', 'com.ichi2.anki', 'com.google.android.calendar'],
          createdAtMs: base,
          updatedAtMs: base + 900000
        },
        {
          id: 'mem_book_timeless_way',
          type: 'book',
          title: 'Christopher Alexander — The Timeless Way of Building',
          summary: 'Architectural pattern language inspiring calm, context-responsive tools on LivePaper.',
          sourceApp: 'kindle',
          contactKey: '',
          tags: ['book', 'architecture', 'calm-computing', 'kindle', 'anki'],
          notes: [
            'p.64: A tool becomes calm when its affordances appear exactly when needed and disappear the moment they are done.'
          ],
          relatedApps: ['kindle', 'anki'],
          relatedPackages: ['com.amazon.kindle', 'com.ichi2.anki'],
          createdAtMs: base,
          updatedAtMs: base + 1200000
        }
      ],
      pipeHistory: []
    };
  }

  function deepClone(obj) {
    return JSON.parse(JSON.stringify(obj));
  }

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function uid(prefix) {
    return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`;
  }

  function loadVault() {
    try {
      if (typeof localStorage !== 'undefined') {
        const raw = localStorage.getItem(STORAGE_KEY);
        if (raw) {
          const parsed = JSON.parse(raw);
          if (parsed && Array.isArray(parsed.entities) && parsed.entities.length > 0) {
            return {
              schemaVersion: parsed.schemaVersion || SCHEMA_VERSION,
              entities: parsed.entities,
              pipeHistory: Array.isArray(parsed.pipeHistory) ? parsed.pipeHistory : []
            };
          }
        }
      }
    } catch (_) {}
    return createSeedVault();
  }

  let vault = loadVault();
  const memorySubscribers = new Set();

  function persistVault() {
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(vault));
      }
    } catch (_) {}
  }

  function notifyMemoryChange(reason, detail) {
    const snap = getVaultSnapshot();
    for (const fn of memorySubscribers) {
      try {
        fn(snap, reason, detail);
      } catch (_) {}
    }
    try {
      if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function' && typeof CustomEvent === 'function') {
        window.dispatchEvent(new CustomEvent('solos:memory-updated', { detail: { reason, detail, vault: snap } }));
      }
    } catch (_) {}
  }

  function normalizeAppId(appOrPkg) {
    const s = String(appOrPkg || '').trim().toLowerCase();
    if (!s) return '';
    if (s === 'pdf_textbook' || s.includes('xodo') || s.includes('pdf') || s.includes('readera')) return 'pdf_textbook';
    if (s === 'word' || s.includes('office.word') || s.includes('docx')) return 'word';
    if (s.includes('zoom')) return 'zoom';
    if (s.includes('todoist')) return 'todoist';
    if (s.includes('calendar')) return 'calendar';
    if (s.includes('gmail') || s.includes('.gm') || s.includes('mail') || s.includes('email')) return 'email';
    if (s.includes('spotify')) return 'spotify';
    if (s.includes('kindle')) return 'kindle';
    if (s.includes('openai') || s.includes('chatgpt')) return 'chatgpt';
    if (s.includes('anki')) return 'anki';
    return s;
  }

  function isSourcePackageBlocked(packageName) {
    const lower = String(packageName || '').trim().toLowerCase();
    if (!lower) return false;
    if (BLOCKED_PACKAGE_PREFIXES.some((p) => lower === p || lower.startsWith(p))) return true;
    if (BANKING_PACKAGE_REGEX.test(lower)) return true;
    return BLOCKED_PACKAGE_KEYWORDS.some((kw) => lower.includes(kw));
  }

  function isSinkAllowed(sink) {
    const normalized = String(sink || '').trim().toLowerCase();
    if (!normalized) return false;
    if (normalized.startsWith('http://') || normalized.startsWith('https://')
        || normalized.includes('://') || normalized.includes('webhook')) {
      return false;
    }
    return ALLOWED_SINKS.has(normalized);
  }

  function validateSinksAndOverrides(spec, overrideSinks) {
    const declared = Array.isArray(spec.sinks) ? spec.sinks : [];
    for (const raw of declared) {
      if (!isSinkAllowed(raw)) {
        return `Blocked by Sol:OS Data-Flow Policy: Untrusted or unknown sink rejected (${raw}).`;
      }
    }
    if (Array.isArray(overrideSinks) && overrideSinks.length > 0) {
      const declaredSet = new Set(declared.map((s) => String(s || '').trim().toLowerCase()));
      for (const raw of overrideSinks) {
        const norm = String(raw || '').trim().toLowerCase();
        if (!isSinkAllowed(norm)) {
          return `Blocked by Sol:OS Data-Flow Policy: Untrusted or unknown sink override rejected (${raw}).`;
        }
        if (!declaredSet.has(norm)) {
          return `Blocked by Sol:OS Data-Flow Policy: Runtime sink override cannot escalate beyond declared PipeSpec sinks (${raw}).`;
        }
      }
    }
    return null;
  }

  const CLOZE_STOPWORDS = new Set([
    'the', 'a', 'an', 'of', 'to', 'in', 'on', 'at', 'by', 'for', 'from', 'with', 'into', 'onto',
    'and', 'or', 'but', 'nor', 'so', 'yet', 'as', 'is', 'are', 'was', 'were', 'be', 'been', 'being',
    'has', 'have', 'had', 'do', 'does', 'did', 'can', 'could', 'will', 'would', 'shall', 'should',
    'may', 'might', 'must', 'that', 'this', 'these', 'those', 'which', 'who', 'whom', 'whose',
    'it', 'its', 'they', 'them', 'their', 'we', 'our', 'you', 'your', 'any', 'all', 'each', 'every',
    'give', 'gives', 'gave', 'given', 'rise', 'rises', 'lead', 'leads', 'led', 'make', 'makes',
    'become', 'becomes', 'refer', 'refers', 'consist', 'consists', 'include', 'includes',
    'when', 'where', 'while', 'then', 'than', 'also', 'very', 'more', 'most', 'such', 'only'
  ]);

  function extractDomainClozeSpan(clean) {
    // 1. Equations / formulas (e.g., det(A − λI) = 0, A v = λ v)
    const eqMatch = clean.match(/\b(?:det\s*\([^)]+\)\s*=\s*[^\s,;.)]+|[A-Za-z]\s*[·*×]?\s*[A-Za-z]\s*=\s*[λa-zA-Z0-9−\-+·\s]{1,18})/i);
    if (eqMatch && eqMatch[0].trim().length >= 5) {
      return eqMatch[0].trim();
    }

    // 2. Domain phrase immediately following a relational/causal verb ("gives rise to the <TERM>", "innervates the <TERM>", "equals <TERM>")
    const relMatch = clean.match(/\b(?:gives?\s+rise\s+to|innervates?|supplies?|forms?|produces?|causes?|yields?|equals?|is\s+defined\s+as|originates?\s+from|branches?\s+into)\s+(?:the\s+|an?\s+)?([A-Za-z0-9λμΔαβγ–\-]+(?:\s+[A-Za-z0-9λμΔαβγ–\-]+){0,3})/i);
    if (relMatch && relMatch[1]) {
      const candidate = relMatch[1].replace(/[.,;:!?]+$/, '').trim();
      const candWords = candidate.split(/\s+/).filter(Boolean);
      const meaningful = candWords.filter((w) => !CLOZE_STOPWORDS.has(w.toLowerCase()));
      if (meaningful.length >= 1 && candidate.length >= 4) {
        return candidate;
      }
    }

    // 3. Spinal/root codes or anatomical/scientific compound noun phrases (e.g., "C5-T1 ventral rami", "brachial plexus", "suprascapular nerve")
    const bioMatch = clean.match(/\b(?:[CTLS]\d\s*[-–]\s*[CTLS]\d(?:\s+[a-z]+){0,2}|[A-Za-z]{4,}\s+(?:plexus|nerve|artery|vein|muscle|trunk|cord|ganglion|nucleus|receptor|enzyme|pathway|theorem|matrix|eigenvalues?|eigenvectors?|decomposition|equation|membrane|cortex|ligament|tendon)s?)\b/i);
    if (bioMatch && bioMatch[0].trim().length >= 5) {
      return bioMatch[0].trim();
    }

    // 4. Highest-information contiguous non-stopword noun phrase (NEVER cloze linking verbs like "gives rise to"!)
    const tokens = clean.split(/\s+/);
    let bestSpan = '';
    let bestScore = -1;
    for (let i = 0; i < tokens.length; i++) {
      const raw = tokens[i].replace(/^[^A-Za-z0-9λμ]+|[^A-Za-z0-9λμ]+$/g, '');
      const low = raw.toLowerCase();
      if (!raw || CLOZE_STOPWORDS.has(low) || raw.length < 3) continue;
      // Try 1- to 3-word non-stopword phrase starting at i
      const spanWords = [tokens[i].replace(/^[(["']+|[.,;:!?)"]+$/g, '')];
      let score = raw.length + (/^[A-Z]/.test(raw) && i > 0 ? 4 : 0) + (/[0-9\-–λ]/.test(raw) ? 5 : 0);
      for (let j = i + 1; j < Math.min(tokens.length, i + 3); j++) {
        const nxt = tokens[j].replace(/^[^A-Za-z0-9λμ]+|[^A-Za-z0-9λμ]+$/g, '');
        const nxtLow = nxt.toLowerCase();
        if (!nxt || CLOZE_STOPWORDS.has(nxtLow) || nxt.length < 3 || /[.,;:!?]$/.test(tokens[j - 1])) break;
        spanWords.push(tokens[j].replace(/^[(["']+|[.,;:!?)"]+$/g, ''));
        score += nxt.length + 3;
      }
      if (score > bestScore) {
        bestScore = score;
        bestSpan = spanWords.join(' ').trim();
      }
    }
    return bestSpan;
  }

  function deriveClozeHint(text, clozeTerm, fallbackHint) {
    const clean = String(text || '').trim();
    const lower = clean.toLowerCase();
    if (/brachial\s+plexus|ventral\s+rami|suprascapular|musculocutaneous|axillary|ulnar|radial|median\s+nerve/i.test(lower)) {
      return 'brachial plexus · nerve anatomy';
    }
    if (/nerve|artery|vein|muscle|plexus|cortex|ganglion|anatomy|trunk|cord/i.test(lower)) {
      return 'clinical anatomy · structure';
    }
    if (/eigenvalue|eigenvector|det\s*\(|symmetric\s+matrix|spectral\s+decomposition/i.test(lower)) {
      return 'linear algebra · eigenvalues';
    }
    if (/affordance|calm\s+computing|muscle-memory|livepaper/i.test(lower)) {
      return 'calm computing · interface principle';
    }
    if (fallbackHint && !/eigenvalue/i.test(String(fallbackHint))) {
      return String(fallbackHint).trim();
    }
    // Derive concise subject hint from first meaningful phrase not equal to the cloze term
    const withoutCloze = clozeTerm ? clean.replace(clozeTerm, '') : clean;
    const subjectWords = withoutCloze
      .replace(/[^A-Za-z0-9\s\-–]/g, ' ')
      .split(/\s+/)
      .filter((w) => w.length >= 3 && !CLOZE_STOPWORDS.has(w.toLowerCase()))
      .slice(0, 3);
    if (subjectWords.length >= 1) {
      return subjectWords.join(' ').toLowerCase();
    }
    return fallbackHint || 'key concept';
  }

  function buildClozeDeletion(text) {
    const clean = String(text || '').trim();
    if (!clean) return '{{c1::Key concept}}';
    if (clean.includes('{{c1::')) return clean;
    const targets = [
      'affordances appear exactly when needed',
      'muscle-memory gesture',
      'calm computing',
      'attention residue'
    ];
    const lower = clean.toLowerCase();
    for (const target of targets) {
      const idx = lower.indexOf(target);
      if (idx >= 0) {
        const matched = clean.slice(idx, idx + target.length);
        return clean.slice(0, idx) + `{{c1::${matched}}}` + clean.slice(idx + target.length);
      }
    }
    const domainSpan = extractDomainClozeSpan(clean);
    if (domainSpan) {
      const idx = clean.indexOf(domainSpan);
      if (idx >= 0) {
        return clean.slice(0, idx) + `{{c1::${domainSpan}}}` + clean.slice(idx + domainSpan.length);
      }
    }
    return `{{c1::${clean}}}`;
  }

  function buildCanonicalDocAnchor(params) {
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.buildDocAnchor === 'function') {
      return window.SolOSArtifact.buildDocAnchor(params);
    }
    const qs = [];
    for (const key of ['app', 'doc', 'page', 'section', 'rect', 'quote']) {
      if (params && params[key] != null && String(params[key]).trim() !== '') {
        qs.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(params[key]).slice(0, 120))}`);
      }
    }
    return `solos://doc-anchor/v1?${qs.join('&')}`;
  }

  function buildTruthfulReceipt(opts) {
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.createReceipt === 'function') {
      return window.SolOSArtifact.createReceipt(opts);
    }
    return {
      status: opts.status || 'Applied',
      target: opts.target || 'Sol:OS',
      summary: opts.summary || '',
      artifactId: opts.artifactId || null,
      undoScope: opts.undoScope || 'FULL_LOCAL',
      remoteId: opts.remoteId || null,
      timestampMs: Date.now()
    };
  }

  function isMemoryDisabled(obj) {
    if (!obj || typeof obj !== 'object') return false;
    if (obj.saveToMemory === false || obj.writeToMemoryVault === false) return true;
    if (obj.shim && obj.shim.config && (obj.shim.config.saveToMemory === false || obj.shim.config.writeToMemoryVault === false)) return true;
    return false;
  }

  function applyMemoryOptOut(sinks, optOut) {
    const list = Array.isArray(sinks) ? sinks.slice() : [];
    return optOut ? list.filter((s) => String(s || '').trim().toLowerCase() !== 'memory_vault') : list;
  }

  function resolvePipeSpec(pipeIdOrConfig, api) {
    if (typeof pipeIdOrConfig === 'string' && pipeIdOrConfig.trim()) {
      const key = pipeIdOrConfig.trim() === 'word_obligations_pipe'
        ? 'doc_obligations_to_calendar_todoist'
        : pipeIdOrConfig.trim();
      const found = BUILTIN_PIPES.find((p) => p.pipeId === key);
      if (found) return deepClone(found);
    }
    if (pipeIdOrConfig && typeof pipeIdOrConfig === 'object') {
      const cfg = (pipeIdOrConfig.shim && pipeIdOrConfig.shim.config) ? pipeIdOrConfig.shim.config : pipeIdOrConfig;
      const rawReqId = cfg.pipeId || pipeIdOrConfig.pipeId || pipeIdOrConfig.id || '';
      const requestedId = rawReqId === 'word_obligations_pipe' ? 'doc_obligations_to_calendar_todoist' : rawReqId;
      const optOutMemory = isMemoryDisabled(pipeIdOrConfig) || isMemoryDisabled(cfg);
      const rawSinks = Array.isArray(cfg.sinks) && cfg.sinks.length
        ? cfg.sinks
        : (Array.isArray(cfg.targetSinks) && cfg.targetSinks.length ? cfg.targetSinks : null);
      const preset = BUILTIN_PIPES.find((p) => p.pipeId === requestedId);
      if (preset) {
        const effectiveSourceApp = cfg.sourceApp ? normalizeAppId(cfg.sourceApp) : preset.sourceApp;
        const baseSinks = applyMemoryOptOut(rawSinks ? rawSinks.slice() : preset.sinks.slice(), optOutMemory);
        const sameSource = effectiveSourceApp === preset.sourceApp;
        return Object.assign(deepClone(preset), {
          title: cfg.title || pipeIdOrConfig.label || preset.title,
          sourceApp: effectiveSourceApp,
          sinks: baseSinks,
          sourcePackage: cfg.sourcePackage || (sameSource ? preset.sourcePackage : ''),
          writeToMemoryVault: !optOutMemory && baseSinks.includes('memory_vault'),
          saveToMemory: !optOutMemory && baseSinks.includes('memory_vault'),
          memoryTargetEntryId: optOutMemory ? '' : (cfg.memoryTargetEntryId != null ? cfg.memoryTargetEntryId : (sameSource ? preset.memoryTargetEntryId : ''))
        });
      }
      if (rawSinks || cfg.sourceApp) {
        const baseSinks = applyMemoryOptOut(rawSinks ? rawSinks.slice() : ['memory_vault'], optOutMemory);
        return {
          pipeId: requestedId || 'custom_ai_pipe',
          title: cfg.title || pipeIdOrConfig.label || 'Custom Cross-App Pipe',
          shortTitle: cfg.shortTitle || 'Custom Pipe',
          sourceApp: normalizeAppId(cfg.sourceApp || (api && api.getState ? api.getState().activeAppId : 'kindle')) || 'kindle',
          sourcePackage: cfg.sourcePackage || '',
          extractorKind: cfg.extractorKind || 'structured_export',
          sinks: baseSinks,
          requireConsent: cfg.requireConsent !== false,
          writeToMemoryVault: !optOutMemory && baseSinks.includes('memory_vault'),
          saveToMemory: !optOutMemory && baseSinks.includes('memory_vault'),
          memoryTargetEntryId: optOutMemory ? '' : (cfg.memoryTargetEntryId || ''),
          description: cfg.description || 'Declarative AI-authored cross-app pipe.'
        };
      }
    }
    // Auto-pick best flagship pipe for current foreground app
    const activeApp = api && typeof api.getState === 'function' ? api.getState().activeAppId : 'kindle';
    if (activeApp === 'pdf_textbook') return deepClone(BUILTIN_PIPES.find((p) => p.pipeId === 'pdf_region_to_anki'));
    if (activeApp === 'word') return deepClone(BUILTIN_PIPES.find((p) => p.pipeId === 'doc_obligations_to_calendar_todoist'));
    if (activeApp === 'zoom') return deepClone(BUILTIN_PIPES.find((p) => p.pipeId === 'zoom_to_todoist_memory'));
    if (activeApp === 'email' || activeApp === 'calendar') return deepClone(BUILTIN_PIPES.find((p) => p.pipeId === 'email_to_calendar_todoist'));
    if (activeApp === 'chatgpt') return deepClone(BUILTIN_PIPES.find((p) => p.pipeId === 'chatgpt_to_vault'));
    return deepClone(BUILTIN_PIPES[0]);
  }

  function sanitizeText(raw) {
    if (raw == null) return '';
    let s = String(raw).replace(/\u0000/g, ' ').replace(/[\r\t]+/g, ' ').trim();
    if (!s) return '';
    // Redact SSNs (XXX-XX-XXXX)
    s = s.replace(/\b\d{3}-\d{2}-\d{4}\b/g, '[REDACTED]');
    // Redact 13–19 digit credit card numbers (with optional spaces/dashes)
    s = s.replace(/\b(?:\d[ -]*?){13,19}\b/g, (m) => {
      const digits = m.replace(/\D/g, '');
      return (digits.length >= 13 && digits.length <= 19) ? '[REDACTED]' : m;
    });
    // Redact OTP / verification / passcodes
    s = s.replace(/\b(?:otp|code|passcode|pin|verification(?:\s+code)?)\s*[:#-]?\s*\d{4,8}\b/gi, 'code [REDACTED]');
    // Redact Bearer / OpenAI sk- / GitHub ghp_ / Google AIza / AWS AKIA tokens
    s = s.replace(/\b(?:Bearer\s+[A-Za-z0-9._~+/=-]{12,}|(?:sk|pk|rk)-[A-Za-z0-9_-]{16,}|gh[pousr]_[A-Za-z0-9]{16,}|AIza[0-9A-Za-z_-]{20,}|AKIA[0-9A-Z]{16})\b/g, '[REDACTED]');
    return s;
  }

  function sanitizeTaskList(tasks) {
    if (!Array.isArray(tasks)) return [];
    return tasks.map((t) => Object.assign({}, t, {
      title: sanitizeText(t && t.title != null ? t.title : ''),
      priority: Math.max(1, Math.min(4, Number(t && t.priority) || 2))
    }));
  }

  function extractFromSimulator(pipeSpec, api, overridePayload) {
    const state = api && typeof api.getState === 'function' ? api.getState() : null;
    const appData = (state && state.appData) || {};
    const ov = overridePayload || {};

    if (pipeSpec.pipeId === 'kindle_to_anki' || pipeSpec.pipeId === 'pdf_region_to_anki' || pipeSpec.extractorKind === 'cloze_flashcard') {
      const ovCard = (ov.card && typeof ov.card === 'object') ? ov.card : {};
      const an = appData.anki || {};
      const isPdf = pipeSpec.sourceApp === 'pdf_textbook' || pipeSpec.pipeId === 'pdf_region_to_anki';

      if (isPdf) {
        const pdf = appData.pdf_textbook || {};
        const defaultHighlight = pdf.equation
          ? `${pdf.equation} — ${pdf.theorem || ''}`.trim()
          : 'A v = λ v ⇒ det(A − λ I) = 0';
        const highlight = sanitizeText(ov.highlight || defaultHighlight);
        const bookTitle = sanitizeText(ov.bookTitle || pdf.bookTitle || 'Linear Algebra & Dynamical Systems (3rd Ed.)');
        const readerName = sanitizeText(pdf.readerName || 'PDF Reader');
        const page = ov.page != null ? Number(ov.page) || 142 : (pdf.page || 142);
        const section = sanitizeText(ov.section || (ov.highlight ? '' : (pdf.section || '§4.3')));
        const citation = sanitizeText(ovCard.citation || ov.citation || `${bookTitle} · p.${page} (${readerName})`);
        const deck = sanitizeText(ovCard.deck || ov.deck || an.deckName || 'Systems & Design First Principles');
        const front = sanitizeText(ovCard.front || ov.front || buildClozeDeletion(highlight));
        const clozeMatch = front.match(/\{\{c1::([^}]+)\}\}/);
        const clozeTerm = clozeMatch ? clozeMatch[1] : '';
        const clozeHint = sanitizeText(ovCard.clozeHint || ov.clozeHint || deriveClozeHint(highlight, clozeTerm, section));
        const docAnchorUri = sanitizeText(ovCard.docAnchorUri || ov.docAnchorUri || buildCanonicalDocAnchor({
          app: 'pdf_textbook',
          doc: bookTitle,
          page,
          section,
          quote: highlight.slice(0, 80)
        }));
        const back = sanitizeText(ovCard.back || ov.back || `${highlight}${!ov.highlight && pdf.diagramCaption ? ` (${pdf.diagramCaption})` : ''}\n\nSource: ${citation}`);
        return {
          card: { front, back, clozeHint, citation, deck, docAnchorUri, sourcePage: page, sourceApp: 'pdf_textbook' },
          docAnchorUri,
          memoryNote: sanitizeText(ov.memoryNote || `PDF p.${page} (${bookTitle}) → Anki Cloze: ${front}`),
          memoryTargetEntryId: pipeSpec.memoryTargetEntryId || ''
        };
      }

      const k = appData.kindle || {};
      const highlight = sanitizeText(ov.highlight || (Array.isArray(k.highlights) && k.highlights[0]) ||
        'A tool becomes calm when its affordances appear exactly when needed and disappear the moment they are done.');
      const bookTitle = sanitizeText(ov.bookTitle || k.bookTitle || 'The Timeless Way of Building');
      const author = sanitizeText(ov.author || k.author || 'Christopher Alexander');
      const chapter = sanitizeText(ov.chapter || k.chapter || 'Chapter 4 · The Quality Without a Name');
      const page = ov.page != null ? Number(ov.page) || 64 : (k.page || 64);
      const citation = sanitizeText(ovCard.citation || ov.citation || `${bookTitle} (${author}) · ${chapter}, p. ${page}`);
      const deck = sanitizeText(ovCard.deck || ov.deck || an.deckName || 'Systems & Design First Principles');
      const front = sanitizeText(ovCard.front || ov.front || buildClozeDeletion(highlight));
      const clozeMatch = front.match(/\{\{c1::([^}]+)\}\}/);
      const clozeHint = sanitizeText(ovCard.clozeHint || ov.clozeHint || deriveClozeHint(highlight, clozeMatch ? clozeMatch[1] : '', chapter));
      const docAnchorUri = sanitizeText(ovCard.docAnchorUri || ov.docAnchorUri || buildCanonicalDocAnchor({
        app: 'kindle',
        doc: bookTitle,
        page,
        section: chapter,
        quote: highlight.slice(0, 80)
      }));
      const back = sanitizeText(ovCard.back || ov.back || `${highlight}\n\nHint: ${clozeHint}\nSource: ${citation}`);
      return {
        card: { front, back, clozeHint, citation, deck, docAnchorUri, sourcePage: page, sourceApp: 'kindle' },
        docAnchorUri,
        memoryNote: sanitizeText(ov.memoryNote || `Kindle p.${page} → Anki Cloze: "${highlight}"`),
        memoryTargetEntryId: pipeSpec.memoryTargetEntryId || 'mem_book_timeless_way'
      };
    }

    if (pipeSpec.pipeId === 'zoom_to_todoist_memory' || pipeSpec.extractorKind === 'meeting_takeaways') {
      const z = appData.zoom || {};
      const notes = (state && state.drawerNotes && state.drawerNotes.notes_zoom_session) || [];
      const speaker = sanitizeText(ov.speaker || z.speakerName || 'Coach Rachel');
      const sessionTitle = sanitizeText(ov.sessionTitle || z.sessionTitle || 'Weekly Founder Coaching · Night Session');
      const defaultTasks = [
        {
          selected: true,
          title: 'Lock Q3 Sol:OS Universal App I/O 4-pillar narrative for Rachel',
          due: 'Today',
          priority: 1
        },
        {
          selected: true,
          title: notes[1] ? `Follow up: ${notes[1].replace(/^\d{1,2}:\d{2}\s*·\s*/, '')}` : 'Share LivePaper Light Ring + Cross-App Pipe demo notes w/ Rachel',
          due: 'Today',
          priority: 2
        }
      ];
      const rawTasks = Array.isArray(ov.tasks) && ov.tasks.length
        ? ov.tasks
        : (ov.title ? [{ selected: true, title: ov.title, due: ov.due || 'Today', priority: ov.priority || 1 }] : defaultTasks);
      return {
        speaker,
        sessionTitle,
        tasks: sanitizeTaskList(rawTasks),
        memoryNote: sanitizeText(ov.memoryNote || `Zoom (${sessionTitle}): Aligned on 4-pillar Universal App I/O strategy + 1-decision weekly framing.`),
        memoryTargetEntryId: pipeSpec.memoryTargetEntryId || 'mem_person_rachel'
      };
    }

    if (pipeSpec.pipeId === 'email_to_calendar_todoist'
        || pipeSpec.pipeId === 'doc_obligations_to_calendar_todoist'
        || pipeSpec.extractorKind === 'email_schedule_task') {
      const isWord = pipeSpec.sourceApp === 'word' || pipeSpec.pipeId === 'doc_obligations_to_calendar_todoist';
      const ovBlock = (ov.calendarBlock && typeof ov.calendarBlock === 'object') ? ov.calendarBlock : {};

      if (isWord) {
        const w = appData.word || {};
        const docTitle = sanitizeText(ov.docTitle || w.docTitle || 'Hardware Supply & IP License Agreement — v4.docx');
        const pendingClauses = (Array.isArray(w.clauses) ? w.clauses : []).filter((c) => c.status === 'pending');
        const clauseSummary = pendingClauses.length
          ? pendingClauses.map((c) => `${c.number} ${c.heading}`).join(' & ')
          : '§4.2 SLA & §7.1 Liability Cap';
        const blockTitle = sanitizeText(ovBlock.title || ov.eventTitle || ov.blockTitle || `Redline Review: ${clauseSummary}`);
        const blockTime = sanitizeText(ovBlock.time || ov.eventTime || ov.proposedTime || '15:00');
        const blockDuration = sanitizeText(ovBlock.duration || ov.eventDuration || '45m');
        const blockLocation = sanitizeText(ovBlock.location || `MS Word · ${docTitle}`);
        const defaultTaskTitle = sanitizeText(ov.taskTitle || `Counter opposing redlines on ${docTitle} (${clauseSummary})`);
        return {
          from: sanitizeText(ov.from || docTitle),
          subject: docTitle,
          calendarBlock: {
            title: blockTitle,
            time: blockTime,
            duration: blockDuration,
            location: blockLocation,
            attendees: []
          },
          tasks: sanitizeTaskList(Array.isArray(ov.tasks) && ov.tasks.length ? ov.tasks : [
            {
              selected: true,
              title: defaultTaskTitle,
              due: 'Today',
              priority: 1
            }
          ]),
          memoryNote: sanitizeText(ov.memoryNote || `MS Word (${docTitle}) → scheduled ${blockTime} (${blockDuration}) "${blockTitle}" + P1 redline task.`),
          memoryTargetEntryId: pipeSpec.memoryTargetEntryId || ''
        };
      }

      const em = appData.email || {};
      const emails = Array.isArray(em.emails) ? em.emails : [];
      const activeMail = emails.find((m) => m.id === em.activeEmailId) || emails[0] || {
        from: 'Rachel Kim',
        subject: 'Questions before tonight’s 8pm coaching call',
        body: 'Bring the one product decision you want real clarity on this week, plus one thing you are proud of shipping.'
      };
      const cleanFrom = sanitizeText(ov.from || activeMail.from);
      const cleanSubject = sanitizeText(ov.subject || activeMail.subject);
      const mentionsRachel = /\brachel\b/i.test(`${cleanFrom} ${cleanSubject} ${activeMail.body || ''}`);
      const rawBlock = Object.assign({
        title: ov.eventTitle || ov.blockTitle || `Follow-Up Focus · ${cleanFrom}`,
        time: ov.eventTime || ov.proposedTime || '19:30',
        duration: ov.eventDuration || '30m',
        location: 'DC1 Focus Block · From Email'
      }, ovBlock);
      const defaultFollowUp = ov.taskTitle || `Follow up with ${cleanFrom}: ${cleanSubject}`;
      return {
        from: cleanFrom,
        subject: cleanSubject,
        calendarBlock: {
          title: sanitizeText(rawBlock.title),
          time: sanitizeText(rawBlock.time),
          duration: sanitizeText(rawBlock.duration),
          location: sanitizeText(rawBlock.location),
          // Control-plane airgap: never auto-populate external attendees from untrusted email scrapes
          attendees: []
        },
        tasks: sanitizeTaskList(Array.isArray(ov.tasks) && ov.tasks.length ? ov.tasks : [
          {
            selected: true,
            title: sanitizeText(defaultFollowUp),
            due: 'Today',
            priority: 1
          }
        ]),
        memoryNote: sanitizeText(ov.memoryNote || `Email ("${cleanSubject}") → booked ${sanitizeText(rawBlock.time)} Focus Block + Today P1 follow-up.`),
        memoryTargetEntryId: pipeSpec.saveToMemory === false ? '' : (pipeSpec.memoryTargetEntryId || (mentionsRachel ? 'mem_person_rachel' : ''))
      };
    }

    // chatgpt_to_vault / custom multi-sink export
    const cg = appData.chatgpt || {};
    const msgs = Array.isArray(cg.messages) ? cg.messages : [];
    const lastAssistant = [...msgs].reverse().find((m) => m.role === 'assistant');
    const sourceText = sanitizeText(ov.text || (lastAssistant && lastAssistant.text) ||
      'Anchor per-app AI tools to an existing muscle-memory gesture. Keep hardware controls stationary on the right while giving contextual shims a calm home on the left.');
    const rawCard = Object.assign({
      front: `Sol:OS Contextual UX Principle: ${buildClozeDeletion(sourceText)}`,
      back: `${sourceText}\n\nSource: ChatGPT · Contextual OS Design`,
      clozeHint: 'muscle-memory gesture anchor',
      citation: 'ChatGPT · Contextual OS Design Thread',
      deck: (appData.anki && appData.anki.deckName) || 'Systems & Design First Principles'
    }, ov.card || {});
    return {
      sourceText,
      selectedSinks: Array.isArray(ov.sinks) && ov.sinks.length
        ? ov.sinks.map((s) => String(s || '').trim().toLowerCase())
        : (Array.isArray(pipeSpec.sinks) && pipeSpec.sinks.length
            ? pipeSpec.sinks.map((s) => String(s || '').trim().toLowerCase())
            : ['todoist', 'anki', 'markdown_vault']),
      tasks: sanitizeTaskList(Array.isArray(ov.tasks) && ov.tasks.length
        ? ov.tasks
        : (ov.title
            ? [{ selected: true, title: String(ov.title).trim(), due: ov.due || 'Today', priority: Number(ov.priority) || 1 }]
            : [
                {
                  selected: true,
                  title: 'Prototype left-6 contextual swipe + stationary right-6 hardware controls',
                  due: 'Today',
                  priority: 2
                }
              ])),
      card: {
        front: sanitizeText(rawCard.front),
        back: sanitizeText(rawCard.back),
        clozeHint: sanitizeText(rawCard.clozeHint),
        citation: sanitizeText(rawCard.citation),
        deck: sanitizeText(rawCard.deck)
      },
      markdownTitle: sanitizeText(ov.markdownTitle || 'ChatGPT Synthesis — Contextual OS Design'),
      markdownDoc: sanitizeText(ov.markdownDoc || `# Contextual OS Design\n\n> ${sourceText}\n\n- [ ] Prototype left-6 contextual swipe + stationary right-6 controls`),
      memoryNote: sanitizeText(ov.memoryNote || `ChatGPT synthesis exported: "${sourceText.slice(0, 110)}${sourceText.length > 110 ? '…' : ''}"`),
      memoryTargetEntryId: pipeSpec.memoryTargetEntryId || 'mem_project_q3_launch'
    };
  }

  function stagePipe(pipeIdOrConfig, api, overridePayload) {
    const spec = resolvePipeSpec(pipeIdOrConfig, api);
    const ov = overridePayload || {};
    const optOutMemory = isMemoryDisabled(pipeIdOrConfig) || isMemoryDisabled(ov) || spec.saveToMemory === false || spec.writeToMemoryVault === false;
    if (optOutMemory) {
      spec.saveToMemory = false;
      spec.writeToMemoryVault = false;
      spec.sinks = applyMemoryOptOut(spec.sinks, true);
    }
    const sourcePackage = ov.sourcePackage || spec.sourcePackage || '';
    if (ov.flagSecure) {
      return {
        stageId: uid('stage'),
        pipeSpec: spec,
        blocked: true,
        blockReason: 'Blocked by Sol:OS Data-Flow Policy: FLAG_SECURE window cannot be piped.',
        entities: {},
        sinks: []
      };
    }
    if (isSourcePackageBlocked(sourcePackage)) {
      return {
        stageId: uid('stage'),
        pipeSpec: spec,
        blocked: true,
        blockReason: `Blocked by Sol:OS Data-Flow Policy: Banking/Auth package excluded (${sourcePackage}).`,
        entities: {},
        sinks: []
      };
    }
    const effectiveOvSinks = Array.isArray(ov.sinks) ? applyMemoryOptOut(ov.sinks, optOutMemory) : undefined;
    const sinkBlockReason = validateSinksAndOverrides(spec, effectiveOvSinks);
    if (sinkBlockReason) {
      return {
        stageId: uid('stage'),
        pipeSpec: spec,
        blocked: true,
        blockReason: sinkBlockReason,
        entities: {},
        sinks: []
      };
    }
    const entities = extractFromSimulator(spec, api, ov);
    if (optOutMemory) {
      entities.memoryTargetEntryId = '';
      entities.memoryNote = '';
    }
    const sinks = applyMemoryOptOut(
      (Array.isArray(effectiveOvSinks) && effectiveOvSinks.length)
        ? effectiveOvSinks.map((s) => String(s || '').trim().toLowerCase())
        : spec.sinks.map((s) => String(s || '').trim().toLowerCase()),
      optOutMemory
    );
    let artifact = null;
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.createArtifact === 'function') {
      try {
        artifact = window.SolOSArtifact.createArtifact({
          sourceApp: spec.sourceApp,
          title: spec.title,
          contentText: entities.card?.front || entities.sourceText || entities.subject || spec.title,
          docAnchorUri: entities.docAnchorUri || entities.card?.docAnchorUri || '',
          allowedSinks: sinks,
          taintLevel: optOutMemory ? 'confidential_no_vault' : 'standard',
          metadata: { pipeId: spec.pipeId, saveToMemory: !optOutMemory }
        });
      } catch (_) {}
    }
    return {
      stageId: uid('stage'),
      artifactId: artifact ? artifact.artifactId : null,
      artifact,
      pipeSpec: spec,
      saveToMemory: !optOutMemory,
      dryRunOnly: Boolean(spec.dryRunOnly || ov.dryRunOnly),
      blocked: false,
      blockReason: '',
      entities,
      sinks
    };
  }

  function getMemoryForContext(appId, query) {
    const appNeedle = normalizeAppId(appId);
    const textNeedle = String(query || '').trim().toLowerCase();

    const scored = [];
    for (const entry of vault.entities) {
      let score = 0;
      if (appNeedle) {
        const related = (entry.relatedApps || []).map(normalizeAppId);
        const pkgs = (entry.relatedPackages || []).map(normalizeAppId);
        if (normalizeAppId(entry.sourceApp) === appNeedle) score += 20;
        if (related.includes(appNeedle) || pkgs.includes(appNeedle)) score += 35;
        if (score === 0 && !textNeedle) continue;
      }
      if (textNeedle) {
        let matchedText = false;
        const ck = String(entry.contactKey || '').toLowerCase();
        if (ck && (ck === textNeedle || textNeedle.includes(ck) || ck.includes(textNeedle))) {
          score += 100;
          matchedText = true;
        }
        if (String(entry.title || '').toLowerCase().includes(textNeedle)) {
          score += 60;
          matchedText = true;
        }
        if (String(entry.summary || '').toLowerCase().includes(textNeedle)) {
          score += 30;
          matchedText = true;
        }
        if ((entry.tags || []).some((t) => t.toLowerCase().includes(textNeedle) || textNeedle.includes(t.toLowerCase()))) {
          score += 40;
          matchedText = true;
        }
        if ((entry.notes || []).some((n) => n.toLowerCase().includes(textNeedle))) {
          score += 20;
          matchedText = true;
        }
        if (!matchedText) continue;
      }
      scored.push({ entry, score });
    }

    scored.sort((a, b) => (b.score - a.score) || ((b.entry.updatedAtMs || 0) - (a.entry.updatedAtMs || 0)));
    return scored.map((s) => deepClone(s.entry));
  }

  function addMemoryEntry(entry) {
    if (!entry || typeof entry !== 'object') {
      throw new Error('addMemoryEntry requires an object');
    }
    const now = Date.now();
    const notePayload = entry.note || entry.content || entry.summary || '';

    // Append-to-existing shorthand (by explicit appendToId OR matching entity title like "Rachel · Executive Coach")
    if (entry.appendToId || entry.entity) {
      const target = entry.appendToId
        ? vault.entities.find((e) => e.id === entry.appendToId)
        : vault.entities.find((e) => e.title.toLowerCase() === String(entry.entity).trim().toLowerCase());
      if (target && notePayload) {
        target.notes = [String(notePayload).trim(), ...(target.notes || [])];
        target.updatedAtMs = now;
        persistVault();
        notifyMemoryChange('note_appended', { entryId: target.id, note: notePayload });
        return deepClone(target);
      }
    }

    const id = entry.id || uid('mem');
    const existingIdx = vault.entities.findIndex((e) => e.id === id);
    const resolvedTitle = String(entry.title || entry.entity || 'Untitled Memory').trim();
    const resolvedSource = normalizeAppId(entry.sourceApp || entry.appId || 'solos') || 'solos';
    const normalized = {
      id,
      type: ['person', 'project', 'book', 'note', 'task', 'flashcard'].includes(entry.type) ? entry.type : 'note',
      title: resolvedTitle,
      summary: String(entry.summary || entry.content || '').trim(),
      sourceApp: resolvedSource,
      contactKey: String(entry.contactKey || '').trim().toLowerCase(),
      tags: Array.isArray(entry.tags) ? entry.tags.map((t) => String(t).trim()).filter(Boolean) : [],
      notes: Array.isArray(entry.notes)
        ? entry.notes.map((n) => String(n).trim()).filter(Boolean)
        : (notePayload ? [String(notePayload).trim()] : []),
      relatedApps: Array.isArray(entry.relatedApps)
        ? entry.relatedApps.map(normalizeAppId).filter(Boolean)
        : (resolvedSource ? [resolvedSource] : []),
      relatedPackages: Array.isArray(entry.relatedPackages) ? entry.relatedPackages.slice() : [],
      createdAtMs: entry.createdAtMs || (existingIdx >= 0 ? vault.entities[existingIdx].createdAtMs : now),
      updatedAtMs: now
    };

    if (existingIdx >= 0) {
      vault.entities[existingIdx] = normalized;
    } else {
      vault.entities.unshift(normalized);
    }
    persistVault();
    notifyMemoryChange('entry_upserted', { entryId: normalized.id });
    return deepClone(normalized);
  }

  function getPipeHistory() {
    return deepClone(vault.pipeHistory);
  }

  function getVaultSnapshot() {
    return deepClone(vault);
  }

  /**
   * Commits an already-staged (and user-reviewed/edited) payload directly without re-running extraction.
   * Single authoritative destination list: strictly honors `saveToMemory === false` / `writeToMemoryVault === false`.
   */
  function commitStaged(staged, api) {
    if (!staged || !staged.pipeSpec) {
      return { ok: false, blocked: false, status: 'error', reason: 'Invalid staged payload' };
    }
    const spec = staged.pipeSpec;
    const execId = uid('pipe');

    if (staged.blocked) {
      const blockedRec = {
        executionId: execId,
        pipeId: spec.pipeId,
        title: spec.title,
        sourceApp: spec.sourceApp,
        sinkTargets: [],
        status: 'blocked',
        summary: staged.blockReason,
        timestampMs: Date.now(),
        receipts: [],
        rollback: {},
        rolledBack: false
      };
      vault.pipeHistory.unshift(blockedRec);
      persistVault();
      if (api && typeof api.showToast === 'function') api.showToast(staged.blockReason);
      return { ok: false, blocked: true, status: 'blocked', reason: staged.blockReason, executionId: execId, record: deepClone(blockedRec) };
    }

    const optOutMemory = spec.saveToMemory === false
      || spec.writeToMemoryVault === false
      || staged.saveToMemory === false
      || staged.writeToMemoryVault === false;
    const requestedSinks = applyMemoryOptOut(
      (Array.isArray(staged.sinks) ? staged.sinks : spec.sinks).map((s) => String(s || '').trim().toLowerCase()),
      optOutMemory
    );
    const sinkBlockReason = validateSinksAndOverrides(spec, requestedSinks);
    if (sinkBlockReason) {
      return { ok: false, blocked: true, status: 'blocked', receiptStatus: 'Unavailable', reason: sinkBlockReason, executionId: execId };
    }

    if (staged.dryRunOnly || spec.dryRunOnly) {
      const previewReceipts = requestedSinks.map((sink) => ({
        sink,
        label: sink.replace(/_/g, ' '),
        status: 'Previewed',
        detail: `Dry-run preview only — no write performed to ${sink}`,
        resourceId: null,
        receipt: buildTruthfulReceipt({ status: 'Previewed', target: sink, summary: `Dry-run preview only for ${sink}`, artifactId: staged.artifactId, undoScope: 'NOT_APPLICABLE' })
      }));
      if (api && typeof api.showToast === 'function') {
        api.showToast(`Previewed · Dry-run only (${requestedSinks.join(' + ')}) — no mutations applied`, 'Previewed');
      }
      return {
        ok: true,
        dryRun: true,
        blocked: false,
        status: 'previewed',
        receiptStatus: 'Previewed',
        executionId: execId,
        pipeId: spec.pipeId,
        summary: `Dry-run preview: ${requestedSinks.join(' + ')}`,
        receipts: previewReceipts
      };
    }

    const entities = staged.entities || {};
    const receipts = [];
    const rollback = {
      ankiCardIds: [],
      ankiDueDelta: 0,
      prevAnkiIndex: null,
      todoistTaskIds: [],
      calendarEventIds: [],
      addedMemoryEntryIds: [],
      appendedMemoryNotes: []
    };

    // 1. Anki Cloze Card Sink (live mutation of appData.anki.cards + due count!)
    if (requestedSinks.includes('anki') && entities.card) {
      const cardId = uid('anki_card');
      const docAnchorUri = sanitizeText(entities.card.docAnchorUri || entities.docAnchorUri || '');
      const newCard = {
        id: cardId,
        front: sanitizeText(entities.card.front || ''),
        back: sanitizeText(entities.card.back || ''),
        clozeHint: sanitizeText(entities.card.clozeHint || ''),
        citation: sanitizeText(entities.card.citation || ''),
        docAnchorUri,
        sourcePage: entities.card.sourcePage || null,
        sourceApp: entities.card.sourceApp || spec.sourceApp,
        artifactId: staged.artifactId || null,
        fromPipe: spec.pipeId
      };
      if (api && typeof api.updateAppData === 'function') {
        const beforeAnki = api.getState().appData.anki;
        rollback.prevAnkiIndex = beforeAnki ? beforeAnki.cardIndex : 0;
        api.updateAppData('anki', (an) => {
          an.cards.unshift(newCard);
          an.cardIndex = 0;
          an.flipped = false;
          an.due = (an.due || 0) + 1;
        });
      }
      rollback.ankiCardIds.push(cardId);
      rollback.ankiDueDelta += 1;
      const dueNow = api && api.getState ? api.getState().appData.anki.due : 1;
      const ankiDetail = `Injected Cloze card into "${entities.card.deck || 'Deck'}" (Due: ${dueNow})`;
      receipts.push({
        sink: 'anki',
        label: 'Anki',
        status: 'Applied',
        detail: ankiDetail,
        resourceId: cardId,
        docAnchorUri,
        receipt: buildTruthfulReceipt({ status: 'Applied', target: 'Anki', summary: ankiDetail, artifactId: staged.artifactId, undoScope: 'FULL_LOCAL', remoteId: cardId })
      });
    }

    // 2. Todoist Tasks Sink (live mutation of appData.todoist.tasks!)
    if (requestedSinks.includes('todoist') && Array.isArray(entities.tasks)) {
      const activeTasks = entities.tasks.filter((t) => t && t.selected !== false && String(t.title || '').trim());
      if (activeTasks.length > 0) {
        const sourceLabel = APP_LABELS[spec.sourceApp] || spec.sourceApp;
        const createdTasks = activeTasks.map((t, idx) => {
          const tid = uid(`td_${idx}`);
          rollback.todoistTaskIds.push(tid);
          return {
            id: tid,
            title: sanitizeText(t.title),
            due: t.due || 'Today',
            meta: `${t.due || 'Today'} · Piped from ${sourceLabel}`,
            priority: Number(t.priority) || 2,
            done: false,
            fromPipe: spec.pipeId
          };
        });
        if (api && typeof api.updateAppData === 'function') {
          api.updateAppData('todoist', (td) => {
            td.tasks = [...createdTasks, ...td.tasks];
            td.filter = 'today';
          });
        }
        receipts.push({
          sink: 'todoist',
          label: 'Todoist',
          detail: `Added ${createdTasks.length} live task${createdTasks.length > 1 ? 's' : ''} to Today`,
          resourceId: createdTasks[0].id
        });
      }
    }

    // 3. Calendar Focus Block Sink (live mutation of appData.calendar.events!)
    if (requestedSinks.includes('calendar') && entities.calendarBlock) {
      const b = entities.calendarBlock;
      const evId = uid('cal_pipe');
      const newEvent = {
        id: evId,
        time: sanitizeText(b.time || '19:30'),
        duration: sanitizeText(b.duration || '30m'),
        title: sanitizeText(b.title || 'Focus Block'),
        location: sanitizeText(b.location || 'DC1 Focus Block · Piped'),
        attendees: [],
        past: false,
        current: false,
        fromPipe: spec.pipeId
      };
      if (api && typeof api.updateAppData === 'function') {
        api.updateAppData('calendar', (cal) => {
          // Insert chronologically by HH:MM time
          const list = cal.events.slice();
          let inserted = false;
          for (let i = 0; i < list.length; i++) {
            if (String(list[i].time) > newEvent.time) {
              list.splice(i, 0, newEvent);
              inserted = true;
              break;
            }
          }
          if (!inserted) list.push(newEvent);
          cal.events = list;
        });
      }
      rollback.calendarEventIds.push(evId);
      receipts.push({
        sink: 'calendar',
        label: 'Calendar',
        detail: `Scheduled "${newEvent.title}" at ${newEvent.time} (${newEvent.duration})`,
        resourceId: evId
      });
    }

    // 4. Markdown Vault Sink (saves structured Markdown entry in Personal OS Memory Vault)
    if (requestedSinks.includes('markdown_vault')) {
      const mdTitle = sanitizeText(entities.markdownTitle || `${spec.title} Export`);
      const mdDoc = sanitizeText(entities.markdownDoc || `# ${mdTitle}\n\n${entities.memoryNote || ''}`);
      const mdEntry = addMemoryEntry({
        id: uid('mem_md'),
        type: 'note',
        title: `${mdTitle} (.md)`,
        summary: mdDoc.replace(/\s+/g, ' ').slice(0, 140),
        sourceApp: spec.sourceApp,
        tags: ['markdown', 'vault', spec.sourceApp, spec.pipeId],
        notes: [mdDoc],
        relatedApps: [spec.sourceApp, 'chatgpt', 'todoist']
      });
      rollback.addedMemoryEntryIds.push(mdEntry.id);
      receipts.push({
        sink: 'markdown_vault',
        label: 'Markdown Vault',
        detail: `Exported "${mdTitle}.md" to Local Vault`,
        resourceId: mdEntry.id
      });
    }

    // 5. Personal OS Memory Vault Sink (ONLY when explicitly included in user-approved sinks & not opted out!)
    if (!optOutMemory && requestedSinks.includes('memory_vault')) {
      const noteText = sanitizeText(entities.memoryNote || `Piped from ${APP_LABELS[spec.sourceApp] || spec.sourceApp}`);
      const targetId = entities.memoryTargetEntryId || spec.memoryTargetEntryId || '';
      const existing = targetId ? vault.entities.find((e) => e.id === targetId) : null;
      if (existing) {
        existing.notes = [noteText, ...(existing.notes || [])];
        existing.updatedAtMs = Date.now();
        rollback.appendedMemoryNotes.push({ entryId: existing.id, noteText });
        persistVault();
        notifyMemoryChange('pipe_memory_updated', { entryId: existing.id, pipeId: spec.pipeId });
        if (api && typeof api.updateAppData === 'function' && existing.contactKey === 'rachel') {
          api.updateAppData('zoom', (z) => {
            z.bookmarks = [noteText, ...(z.bookmarks || [])];
          });
        }
        receipts.push({
          sink: 'memory_vault',
          label: 'Memory Vault',
          detail: `Updated "${existing.title}" with live session note`,
          resourceId: existing.id
        });
      } else {
        const created = addMemoryEntry({
          id: uid('mem_pipe'),
          type: 'note',
          title: spec.title,
          summary: noteText,
          sourceApp: spec.sourceApp,
          tags: ['pipe', spec.pipeId, spec.sourceApp],
          notes: [noteText],
          relatedApps: [spec.sourceApp, ...requestedSinks.filter((s) => s !== 'memory_vault')]
        });
        rollback.addedMemoryEntryIds.push(created.id);
        receipts.push({
          sink: 'memory_vault',
          label: 'Memory Vault',
          detail: `Saved "${created.title}" to Personal Memory`,
          resourceId: created.id
        });
      }
    }

    const summary = `${APP_LABELS[spec.sourceApp] || spec.sourceApp} ──▶ ${receipts.map((r) => r.label).join(' + ')}`;
    receipts.forEach((r) => {
      if (!r.status) r.status = 'Applied';
      if (!r.receipt) {
        r.receipt = buildTruthfulReceipt({
          status: r.status,
          target: r.label || r.sink,
          summary: r.detail || '',
          artifactId: staged.artifactId || null,
          undoScope: 'FULL_LOCAL',
          remoteId: r.resourceId || null
        });
      }
    });
    const record = {
      executionId: execId,
      artifactId: staged.artifactId || null,
      pipeId: spec.pipeId,
      title: spec.title,
      sourceApp: spec.sourceApp,
      sinkTargets: receipts.map((r) => r.sink),
      status: 'committed',
      receiptStatus: receipts.length > 0 ? 'Applied' : 'Unavailable',
      saveToMemory: !optOutMemory,
      extractedEntities: optOutMemory ? null : deepClone(entities),
      summary,
      timestampMs: Date.now(),
      receipts,
      rollback,
      rolledBack: false
    };
    vault.pipeHistory.unshift(record);
    if (vault.pipeHistory.length > 50) vault.pipeHistory.length = 50;
    if (!optOutMemory) {
      persistVault();
    }
    notifyMemoryChange('pipe_committed', { executionId: execId, pipeId: spec.pipeId, saveToMemory: !optOutMemory });

    if (api && typeof api.showToast === 'function') {
      api.showToast(`Applied · ${summary}`, 'Applied');
    }

    return {
      ok: true,
      blocked: false,
      status: 'committed',
      receiptStatus: receipts.length > 0 ? 'Applied' : 'Unavailable',
      executionId: execId,
      artifactId: staged.artifactId || null,
      pipeId: spec.pipeId,
      summary,
      receipts: deepClone(receipts),
      record: deepClone(record)
    };
  }

  function runPipe(pipeSpecOrId, payload, api) {
    // If caller passes an already-staged payload directly, commit it verbatim without re-extracting!
    if (pipeSpecOrId && typeof pipeSpecOrId === 'object' && pipeSpecOrId.stageId && pipeSpecOrId.pipeSpec && pipeSpecOrId.entities) {
      return commitStaged(pipeSpecOrId, api || payload);
    }
    const spec = resolvePipeSpec(pipeSpecOrId, api);
    const staged = stagePipe(spec, api, payload);
    return commitStaged(staged, api);
  }

  function rollbackPipe(executionId, api) {
    const target = vault.pipeHistory.find((r) => r.executionId === executionId);
    if (!target) {
      return { ok: false, reason: 'Pipe execution not found' };
    }
    if (target.rolledBack) {
      return { ok: true, alreadyRolledBack: true, record: deepClone(target) };
    }

    const rb = target.rollback || {};

    // Revert Anki
    if (api && typeof api.updateAppData === 'function' && Array.isArray(rb.ankiCardIds) && rb.ankiCardIds.length) {
      const idSet = new Set(rb.ankiCardIds);
      api.updateAppData('anki', (an) => {
        an.cards = an.cards.filter((c) => !idSet.has(c.id));
        an.due = Math.max(0, (an.due || 0) - (rb.ankiDueDelta || rb.ankiCardIds.length));
        if (rb.prevAnkiIndex != null && an.cards.length > 0) {
          an.cardIndex = Math.min(rb.prevAnkiIndex, an.cards.length - 1);
        }
      });
    }

    // Revert Todoist
    if (api && typeof api.updateAppData === 'function' && Array.isArray(rb.todoistTaskIds) && rb.todoistTaskIds.length) {
      const idSet = new Set(rb.todoistTaskIds);
      api.updateAppData('todoist', (td) => {
        td.tasks = td.tasks.filter((t) => !idSet.has(t.id));
      });
    }

    // Revert Calendar
    if (api && typeof api.updateAppData === 'function' && Array.isArray(rb.calendarEventIds) && rb.calendarEventIds.length) {
      const idSet = new Set(rb.calendarEventIds);
      api.updateAppData('calendar', (cal) => {
        cal.events = cal.events.filter((ev) => !idSet.has(ev.id));
      });
    }

    // Revert Memory Vault additions
    if (Array.isArray(rb.addedMemoryEntryIds) && rb.addedMemoryEntryIds.length) {
      const idSet = new Set(rb.addedMemoryEntryIds);
      vault.entities = vault.entities.filter((e) => !idSet.has(e.id));
    }

    // Revert Memory Vault appended notes (+ Zoom bookmark echo)
    if (Array.isArray(rb.appendedMemoryNotes) && rb.appendedMemoryNotes.length) {
      for (const item of rb.appendedMemoryNotes) {
        const ent = vault.entities.find((e) => e.id === item.entryId);
        if (ent && Array.isArray(ent.notes)) {
          const idx = ent.notes.indexOf(item.noteText);
          if (idx >= 0) ent.notes.splice(idx, 1);
          ent.updatedAtMs = Date.now();
        }
        if (api && typeof api.updateAppData === 'function') {
          api.updateAppData('zoom', (z) => {
            if (Array.isArray(z.bookmarks)) {
              const bIdx = z.bookmarks.indexOf(item.noteText);
              if (bIdx >= 0) z.bookmarks.splice(bIdx, 1);
            }
          });
        }
      }
    }

    // Scrub confidential extracted entities & payload strings upon undo
    target.extractedEntities = null;
    target.entities = null;
    target.memoryNote = null;
    target.rollback = {};
    target.summary = `Rolled back · ${target.title} (payload scrubbed)`;
    target.receipts = (target.receipts || []).map((r) => ({
      sink: r.sink,
      label: r.label,
      status: 'Rolled back',
      detail: 'Local action reverted & payload scrubbed',
      resourceId: r.resourceId || null
    }));
    target.rolledBack = true;
    target.status = 'rolled_back';
    persistVault();
    notifyMemoryChange('pipe_rolled_back', { executionId: target.executionId });

    if (api && typeof api.showToast === 'function') {
      api.showToast(`Applied · Undid pipe & scrubbed payload (${target.title})`, 'Applied');
    }

    return { ok: true, status: 'rolled_back', record: deepClone(target) };
  }

  function undoLastPipe(api) {
    const latest = vault.pipeHistory.find((r) => !r.rolledBack && r.status === 'committed');
    if (!latest) {
      if (api && typeof api.showToast === 'function') api.showToast('No active cross-app pipe to undo');
      return { ok: false, reason: 'No active pipe to undo' };
    }
    return rollbackPipe(latest.executionId, api);
  }

  function resetVault() {
    vault = createSeedVault();
    persistVault();
    notifyMemoryChange('vault_reset', {});
  }

  // =========================================================================
  // UI: Cross-App Pipe Staging Sheet & Personal OS Memory Vault Modal
  // Strict Sol:OS LivePaper 8-bit Monochrome (60–120Hz fluid transitions)
  // =========================================================================

  let modalState = null; // { mode: 'pipe'|'vault', api, pipeSpec, staged, phase: 'stage'|'flowing'|'committed', result, vaultTab, vaultFilter, vaultQuery, showJson, addFormOpen }
  let keydownHandler = null;
  let flowTimer = null;

  function getMountRoot() {
    if (typeof document === 'undefined') return null;
    return (
      document.getElementById('dc1-modal-mount') ||
      document.getElementById('dc1-screen') ||
      document.body
    );
  }

  function ensureInlineStyles() {
    if (typeof document === 'undefined' || document.getElementById('solos-io-output-extra-css')) return;
    const style = document.createElement('style');
    style.id = 'solos-io-output-extra-css';
    style.textContent = `
      .sol-pipe-progress-track {
        height: 6px;
        width: 100%;
        border-radius: 999px;
        background: var(--dc-surface-recessed, #F5F5F5);
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        overflow: hidden;
      }
      .sol-pipe-progress-fill {
        height: 100%;
        width: 0%;
        background: var(--dc-active-bg, #1A1A1A);
        transition: width 900ms var(--ease-livepaper, cubic-bezier(0.22, 0.61, 0.36, 1));
      }
      .sol-pipe-task-row {
        display: flex;
        align-items: center;
        gap: 7px;
        padding: 6px 8px;
        border-radius: 9px;
        border: 1px solid var(--dc-border, rgba(0,0,0,0.12));
        background: var(--dc-surface, #F7F7F7);
      }
      .sol-pipe-task-row input[type="text"] {
        flex: 1;
        min-width: 0;
        border: 0;
        background: transparent;
        color: var(--dc-ink, #1A1A1A);
        font-family: var(--font-sans);
        font-size: 12px;
      }
      .sol-pipe-receipt {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
        padding: 8px 10px;
        border-radius: 10px;
        border: 1.5px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-surface, #F7F7F7);
      }
      .sol-pipe-grid-2 {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: 8px;
      }
      .sol-vault-bridge-row {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
        padding: 6px 9px;
        border-radius: 8px;
        border: 1px solid var(--dc-border, rgba(0,0,0,0.12));
        background: var(--dc-bg, #FFFFFF);
        font-size: 11px;
      }
    `;
    document.head.appendChild(style);
  }

  function closeModal() {
    if (flowTimer) {
      clearTimeout(flowTimer);
      flowTimer = null;
    }
    modalState = null;
    if (typeof document !== 'undefined') {
      const el = document.getElementById(MODAL_ID);
      if (el) el.remove();
    }
    if (keydownHandler && typeof window !== 'undefined') {
      window.removeEventListener('keydown', keydownHandler);
      keydownHandler = null;
    }
  }

  function isOpen() {
    return Boolean(modalState);
  }

  function bindGlobalKeys() {
    if (typeof window === 'undefined') return;
    if (keydownHandler) window.removeEventListener('keydown', keydownHandler);
    keydownHandler = (e) => {
      if (e.key === 'Escape' && modalState) {
        e.stopPropagation();
        closeModal();
      }
    };
    window.addEventListener('keydown', keydownHandler);
  }

  function renderPipeBody(ms) {
    const spec = ms.pipeSpec;
    const ent = ms.staged.entities;
    const destLabels = (ms.selectedSinks || ms.staged.sinks).map((s) => APP_LABELS[s] || s).join(' + ');

    const pipeTabsHtml = `
      <div style="display:flex;flex-wrap:wrap;gap:5px;">
        ${BUILTIN_PIPES.map((p) => `
          <button type="button" class="sol-io-chip ${p.pipeId === spec.pipeId ? 'is-active' : ''}" data-pipe-switch="${esc(p.pipeId)}">
            ${esc(p.shortTitle)}
          </button>
        `).join('')}
      </div>
    `;

    const flowDiagramHtml = `
      <div class="sol-pipe-flow-diagram" aria-label="Cross-App Pipe Flow">
        <div class="sol-pipe-node">
          <div class="sol-pipe-node-eyebrow">Source App</div>
          <div class="sol-pipe-node-name">${esc(APP_LABELS[spec.sourceApp] || spec.sourceApp)}</div>
        </div>
        <div class="sol-pipe-arrow">──▶</div>
        <div class="sol-pipe-node">
          <div class="sol-pipe-node-eyebrow">Entities</div>
          <div class="sol-pipe-node-name">${ms.phase === 'committed' ? 'Committed ✓' : 'Editable'}</div>
        </div>
        <div class="sol-pipe-arrow">──▶</div>
        <div class="sol-pipe-node">
          <div class="sol-pipe-node-eyebrow">Sink(s)</div>
          <div class="sol-pipe-node-name">${esc(destLabels || 'Memory Vault')}</div>
        </div>
      </div>
    `;

    if (ms.staged.blocked) {
      return `
        ${pipeTabsHtml}
        <div class="sol-vault-entry" style="border:2px solid var(--dc-border-strong);">
          <div class="sol-vault-entry-title">Blocked by Data-Flow Taint Policy</div>
          <div style="font-size:12px;">${esc(ms.staged.blockReason)}</div>
        </div>
      `;
    }

    if (ms.phase === 'flowing') {
      return `
        ${pipeTabsHtml}
        ${flowDiagramHtml}
        <div class="sol-vault-entry" style="gap:8px;padding:14px 12px;">
          <div class="sol-io-sheet-sub">VISUAL PIPE PREVIEW · DISPATCHING TO LIVE APPS</div>
          <div style="font-family:var(--font-display);font-size:14px;font-weight:600;">
            Piping structured entities from ${esc(APP_LABELS[spec.sourceApp] || spec.sourceApp)} ──▶ ${esc(destLabels)}…
          </div>
          <div class="sol-pipe-progress-track">
            <div class="sol-pipe-progress-fill" id="sol-pipe-flow-bar"></div>
          </div>
          <div class="sol-io-sheet-sub">Writing provenance + rollback snapshot to Personal OS Memory Vault</div>
        </div>
      `;
    }

    if (ms.phase === 'committed' && ms.result) {
      const jumpTargets = (ms.result.receipts || [])
        .map((r) => r.sink)
        .filter((s) => ['anki', 'todoist', 'calendar', 'zoom', 'email', 'kindle', 'chatgpt'].includes(s));
      const uniqueJumps = [...new Set(jumpTargets)];

      return `
        ${pipeTabsHtml}
        ${flowDiagramHtml}
        <div style="display:flex;flex-direction:column;gap:7px;">
          ${(ms.result.receipts || []).map((r) => `
            <div class="sol-pipe-receipt">
              <div>
                <div class="sol-io-sheet-sub">${esc(r.label.toUpperCase())} · ${esc((r.status || 'Applied').toUpperCase())}</div>
                <div style="font-size:12.5px;font-weight:600;margin-top:2px;">${esc(r.detail)}</div>
              </div>
              <span class="sol-pillar-badge" data-pillar="pipe">${esc((r.status || 'Applied').toUpperCase())}</span>
            </div>
          `).join('')}
        </div>
        <div style="display:flex;flex-wrap:wrap;gap:6px;margin-top:4px;">
          ${uniqueJumps.map((appId) => `
            <button type="button" class="sol-io-btn is-primary" data-pipe-jump="${esc(appId)}">
              Jump to ${esc(APP_LABELS[appId] || appId)} →
            </button>
          `).join('')}
          <button type="button" class="sol-io-btn" data-pipe-open-vault="1">Inspect Memory Vault</button>
          <button type="button" class="sol-io-btn" data-pipe-undo="${esc(ms.result.executionId)}">↺ Undo Pipe</button>
        </div>
      `;
    }

    // Editable Staging Form per Pipe
    let fieldsHtml = '';

    if (spec.pipeId === 'kindle_to_anki' || spec.extractorKind === 'cloze_flashcard') {
      const c = ent.card || {};
      fieldsHtml = `
        <div class="sol-pipe-field">
          <label for="sol-p-front">Cloze Front (Editable)</label>
          <textarea id="sol-p-front" data-pipe-field="card.front" rows="2">${esc(c.front || '')}</textarea>
        </div>
        <div class="sol-pipe-grid-2">
          <div class="sol-pipe-field">
            <label for="sol-p-hint">Cloze Hint</label>
            <input id="sol-p-hint" type="text" data-pipe-field="card.clozeHint" value="${esc(c.clozeHint || '')}" />
          </div>
          <div class="sol-pipe-field">
            <label for="sol-p-deck">Target Anki Deck</label>
            <input id="sol-p-deck" type="text" data-pipe-field="card.deck" value="${esc(c.deck || '')}" />
          </div>
        </div>
        <div class="sol-pipe-field">
          <label for="sol-p-cite">Source Citation</label>
          <input id="sol-p-cite" type="text" data-pipe-field="card.citation" value="${esc(c.citation || '')}" />
        </div>
        <div class="sol-pipe-field">
          <label for="sol-p-back">Card Back / Full Quote</label>
          <textarea id="sol-p-back" data-pipe-field="card.back" rows="2">${esc(c.back || '')}</textarea>
        </div>
      `;
    } else if (spec.pipeId === 'zoom_to_todoist_memory' || spec.extractorKind === 'meeting_takeaways') {
      const tasks = ent.tasks || [];
      fieldsHtml = `
        <div class="sol-pipe-field">
          <label>Extracted Action Items ──▶ Live Todoist Tasks</label>
          <div style="display:flex;flex-direction:column;gap:5px;">
            ${tasks.map((t, idx) => `
              <div class="sol-pipe-task-row">
                <input type="checkbox" data-pipe-task-check="${idx}" ${t.selected !== false ? 'checked' : ''} aria-label="Include task ${idx + 1}" />
                <input type="text" data-pipe-task-title="${idx}" value="${esc(t.title)}" />
                <span class="sol-io-sheet-sub">P${esc(Number(t.priority) || 2)}</span>
              </div>
            `).join('')}
          </div>
        </div>
        <div class="sol-pipe-field">
          <label for="sol-p-mem">Append to Rachel · Executive Coach Memory (updates Zoom &amp; Calendar Briefing live)</label>
          <textarea id="sol-p-mem" data-pipe-field="memoryNote" rows="2">${esc(ent.memoryNote || '')}</textarea>
        </div>
      `;
    } else if (spec.pipeId === 'email_to_calendar_todoist' || spec.extractorKind === 'email_schedule_task') {
      const b = ent.calendarBlock || {};
      const t0 = (ent.tasks && ent.tasks[0]) || { title: '', priority: 1 };
      fieldsHtml = `
        <div class="sol-pipe-field">
          <label for="sol-p-cal-title">Calendar Focus Block Title</label>
          <input id="sol-p-cal-title" type="text" data-pipe-field="calendarBlock.title" value="${esc(b.title || '')}" />
        </div>
        <div class="sol-pipe-grid-2">
          <div class="sol-pipe-field">
            <label for="sol-p-cal-time">Proposed Time</label>
            <input id="sol-p-cal-time" type="text" data-pipe-field="calendarBlock.time" value="${esc(b.time || '19:30')}" />
          </div>
          <div class="sol-pipe-field">
            <label for="sol-p-cal-dur">Duration</label>
            <input id="sol-p-cal-dur" type="text" data-pipe-field="calendarBlock.duration" value="${esc(b.duration || '30m')}" />
          </div>
        </div>
        <div class="sol-pipe-field">
          <label for="sol-p-em-task">Todoist Follow-Up Task (P1 Today)</label>
          <input id="sol-p-em-task" type="text" data-pipe-task-title="0" value="${esc(t0.title || '')}" />
        </div>
        <div class="sol-pipe-field">
          <label for="sol-p-em-mem">Personal Memory Link (Rachel · Executive Coach)</label>
          <input id="sol-p-em-mem" type="text" data-pipe-field="memoryNote" value="${esc(ent.memoryNote || '')}" />
        </div>
      `;
    } else {
      const sinks = ms.selectedSinks || ['todoist', 'anki', 'markdown_vault'];
      const t0 = (ent.tasks && ent.tasks[0]) || { title: '' };
      const c = ent.card || {};
      fieldsHtml = `
        <div class="sol-pipe-field">
          <label>Select Destination Sinks</label>
          <div style="display:flex;flex-wrap:wrap;gap:6px;">
            ${[
              { id: 'todoist', label: 'Todoist Task' },
              { id: 'anki', label: 'Anki Cloze Card' },
              { id: 'markdown_vault', label: 'Markdown Vault (.md)' }
            ].map((opt) => `
              <button type="button" class="sol-io-chip ${sinks.includes(opt.id) ? 'is-active' : ''}" data-pipe-toggle-sink="${opt.id}">
                ${sinks.includes(opt.id) ? '✓' : '+'} ${opt.label}
              </button>
            `).join('')}
          </div>
        </div>
        ${sinks.includes('todoist') ? `
          <div class="sol-pipe-field">
            <label for="sol-p-cg-task">Todoist Action Item</label>
            <input id="sol-p-cg-task" type="text" data-pipe-task-title="0" value="${esc(t0.title || '')}" />
          </div>
        ` : ''}
        ${sinks.includes('anki') ? `
          <div class="sol-pipe-field">
            <label for="sol-p-cg-card">Anki Cloze Front</label>
            <textarea id="sol-p-cg-card" data-pipe-field="card.front" rows="2">${esc(c.front || '')}</textarea>
          </div>
        ` : ''}
        ${sinks.includes('markdown_vault') ? `
          <div class="sol-pipe-field">
            <label for="sol-p-cg-md">Markdown Vault Title</label>
            <input id="sol-p-cg-md" type="text" data-pipe-field="markdownTitle" value="${esc(ent.markdownTitle || '')}" />
          </div>
        ` : ''}
      `;
    }

    return `
      ${pipeTabsHtml}
      ${flowDiagramHtml}
      <div class="sol-taint-strip" style="display:flex;flex-wrap:wrap;gap:5px;font-family:var(--font-mono);font-size:9.5px;opacity:0.82;">
        <span class="sol-taint-pill">CONSENT: EXPLICIT</span>
        <span class="sol-taint-pill">LOCAL-FIRST VAULT</span>
        <span class="sol-taint-pill">BANKING/AUTH BLOCKED</span>
        <span class="sol-taint-pill">1-TAP UNDO</span>
      </div>
      ${fieldsHtml}
    `;
  }

  function renderVaultBody(ms) {
    const tab = ms.vaultTab || 'entities';
    const typeFilter = ms.vaultFilter || 'all';
    const query = (ms.vaultQuery || '').trim().toLowerCase();

    const filteredEntities = vault.entities.filter((e) => {
      if (typeFilter !== 'all' && e.type !== typeFilter) return false;
      if (!query) return true;
      const hay = [e.title, e.summary, e.sourceApp, ...(e.tags || []), ...(e.notes || [])].join(' ').toLowerCase();
      return hay.includes(query);
    });

    const tabsHtml = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:6px;flex-wrap:wrap;">
        <div style="display:flex;gap:5px;">
          <button type="button" class="sol-io-chip ${tab === 'entities' ? 'is-active' : ''}" data-vault-tab="entities">
            Memory Graph (${vault.entities.length})
          </button>
          <button type="button" class="sol-io-chip ${tab === 'history' ? 'is-active' : ''}" data-vault-tab="history">
            Pipe History (${vault.pipeHistory.length})
          </button>
          <button type="button" class="sol-io-chip ${tab === 'bridges' ? 'is-active' : ''}" data-vault-tab="bridges">
            OAuth Bridges (${OAUTH_BRIDGES.length})
          </button>
        </div>
        <button type="button" class="sol-io-btn is-sm" data-vault-toggle-json="1">${ms.showJson ? 'Card View' : '{ } JSON'}</button>
      </div>
    `;

    if (ms.showJson) {
      return `
        ${tabsHtml}
        <pre style="margin:0;padding:10px;border-radius:10px;border:1px solid var(--dc-border);background:var(--dc-surface);font-family:var(--font-mono);font-size:10px;line-height:1.4;overflow:auto;max-height:320px;">${esc(JSON.stringify(vault, null, 2))}</pre>
      `;
    }

    if (tab === 'bridges') {
      return `
        ${tabsHtml}
        <div class="sol-io-sheet-sub">SYSTEM CONNECTED BRIDGES VAULT · ZERO UNTRUSTED EXFILTRATION</div>
        <div style="display:flex;flex-direction:column;gap:6px;">
          ${OAUTH_BRIDGES.map((b) => `
            <div class="sol-vault-bridge-row">
              <div>
                <div style="font-weight:600;">${esc(b.name)}</div>
                <div class="sol-io-sheet-sub">${esc(b.protocol)} · ${esc(b.scope)}</div>
              </div>
              <span class="sol-pillar-badge" data-pillar="pipe">${esc(b.status)}</span>
            </div>
          `).join('')}
        </div>
      `;
    }

    if (tab === 'history') {
      if (vault.pipeHistory.length === 0) {
        return `
          ${tabsHtml}
          <div class="sol-vault-entry" style="text-align:center;padding:18px 12px;">
            <div class="sol-vault-entry-title">No Cross-App Pipes Run Yet</div>
            <div class="sol-io-sheet-sub" style="margin-top:4px;">Run Kindle → Anki, Zoom → Todoist + Memory, or Email → Calendar to see full provenance &amp; 1-tap Undo here.</div>
            <div style="margin-top:10px;">
              <button type="button" class="sol-io-btn is-primary is-sm" data-vault-open-pipe="kindle_to_anki">Try Kindle → Anki Pipe</button>
            </div>
          </div>
        `;
      }
      return `
        ${tabsHtml}
        <div style="display:flex;flex-direction:column;gap:7px;">
          ${vault.pipeHistory.map((rec) => `
            <div class="sol-pipe-history-row">
              <div style="min-width:0;flex:1;">
                <div style="font-weight:700;color:var(--dc-ink);">${esc(rec.title)} ${rec.rolledBack ? '· [UNDONE]' : ''}</div>
                <div style="opacity:0.75;margin-top:2px;">${esc(rec.summary)}</div>
              </div>
              ${!rec.rolledBack && rec.status === 'committed' ? `
                <button type="button" class="sol-io-btn is-sm" data-vault-undo="${esc(rec.executionId)}">↺ Undo</button>
              ` : `
                <span class="sol-io-sheet-sub">${esc(rec.status.toUpperCase())}</span>
              `}
            </div>
          `).join('')}
        </div>
      `;
    }

    // Memory Graph Entities tab
    return `
      ${tabsHtml}
      <div style="display:flex;gap:6px;align-items:center;">
        <input type="text" class="sol-voice-input" style="padding:6px 10px;font-size:11.5px;" data-vault-search="1" placeholder="Filter people, books, projects, notes..." value="${esc(ms.vaultQuery || '')}" />
        <button type="button" class="sol-io-btn is-sm" data-vault-toggle-add="1">${ms.addFormOpen ? 'Cancel' : '+ Add'}</button>
      </div>
      <div style="display:flex;flex-wrap:wrap;gap:5px;">
        ${['all', 'person', 'project', 'book', 'note'].map((tp) => `
          <button type="button" class="sol-io-chip ${typeFilter === tp ? 'is-active' : ''}" data-vault-type="${tp}">
            ${tp.toUpperCase()}
          </button>
        `).join('')}
      </div>
      ${ms.addFormOpen ? `
        <div class="sol-vault-entry" style="border:1.5px solid var(--dc-border-strong);gap:7px;">
          <div class="sol-io-sheet-sub">NEW PERSONAL OS MEMORY ENTITY</div>
          <div class="sol-pipe-field">
            <input type="text" data-vault-new-title="1" placeholder="Title (e.g. Q4 Hiring Plan or Book Note)" />
          </div>
          <div class="sol-pipe-field">
            <textarea rows="2" data-vault-new-note="1" placeholder="Structured fact or takeaway..."></textarea>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:6px;">
            <button type="button" class="sol-io-btn is-primary is-sm" data-vault-save-new="1">Save to Vault</button>
          </div>
        </div>
      ` : ''}
      <div style="display:flex;flex-direction:column;gap:7px;">
        ${filteredEntities.map((e) => `
          <div class="sol-vault-entry">
            <div class="sol-vault-entry-head">
              <div class="sol-vault-entry-title">${esc(e.title)}</div>
              <span class="sol-pillar-badge" data-pillar="pipe">${esc(e.type.toUpperCase())}</span>
            </div>
            ${e.summary ? `<div style="font-size:11.5px;color:var(--dc-ink-secondary);">${esc(e.summary)}</div>` : ''}
            ${Array.isArray(e.notes) && e.notes.length ? `
              <ul class="sol-vault-entry-notes">
                ${e.notes.slice(0, 4).map((n) => `<li>${esc(n)}</li>`).join('')}
              </ul>
            ` : ''}
            <div class="sol-io-sheet-sub">Source: ${esc(APP_LABELS[e.sourceApp] || e.sourceApp)} · Apps: ${esc((e.relatedApps || []).join(', ') || 'all')}</div>
          </div>
        `).join('') || '<div class="sol-io-sheet-sub" style="padding:12px;text-align:center;">No matching memory entries.</div>'}
      </div>
    `;
  }

  function renderModal() {
    if (typeof document === 'undefined' || !modalState) return;
    ensureInlineStyles();
    const mount = getMountRoot();
    if (!mount) return;

    let el = document.getElementById(MODAL_ID);
    if (!el) {
      el = document.createElement('div');
      el.id = MODAL_ID;
      el.className = 'sol-io-modal-backdrop';
      mount.appendChild(el);
    }

    const isPipe = modalState.mode === 'pipe';
    const title = isPipe ? modalState.pipeSpec.title : 'Personal OS Memory Vault';
    const subtitle = isPipe
      ? 'PILLAR 4 · CROSS-APP OUTPUT PIPE STAGING'
      : `LOCAL-FIRST GRAPH · ${vault.entities.length} ENTITIES · ${vault.pipeHistory.length} PIPES`;

    const activeUndoRec = vault.pipeHistory.find((r) => !r.rolledBack && r.status === 'committed');

    let footHtml = '';
    if (isPipe) {
      if (modalState.phase === 'stage' && !modalState.staged.blocked) {
        footHtml = `
          <button type="button" class="sol-io-btn is-ghost is-sm" data-pipe-open-vault="1">Memory Vault (${vault.entities.length})</button>
          <div style="display:flex;gap:6px;">
            <button type="button" class="sol-io-btn" data-modal-close="1">Cancel</button>
            <button type="button" class="sol-io-btn is-primary" data-pipe-commit="1">Run Pipe ──▶</button>
          </div>
        `;
      } else if (modalState.phase === 'flowing') {
        footHtml = `
          <span class="sol-io-sheet-sub">LivePaper 120Hz Pipe Dispatch…</span>
          <button type="button" class="sol-io-btn is-sm" data-modal-close="1">Hide</button>
        `;
      } else {
        footHtml = `
          <button type="button" class="sol-io-btn is-sm" data-pipe-stage-again="1">Stage Another Pipe</button>
          <button type="button" class="sol-io-btn is-primary" data-modal-close="1">Done</button>
        `;
      }
    } else {
      footHtml = `
        <div style="display:flex;gap:6px;align-items:center;">
          ${activeUndoRec ? `<button type="button" class="sol-io-btn is-sm" data-vault-undo-last="1">↺ Undo Last Pipe</button>` : '<span class="sol-io-sheet-sub">On-device · Inspectable</span>'}
        </div>
        <div style="display:flex;gap:6px;">
          <button type="button" class="sol-io-btn is-sm" data-vault-open-pipe="">Open Pipe Studio</button>
          <button type="button" class="sol-io-btn is-primary is-sm" data-modal-close="1">Close</button>
        </div>
      `;
    }

    el.innerHTML = `
      <div class="sol-io-sheet" role="dialog" aria-modal="true" aria-label="${esc(title)}">
        <div class="sol-io-sheet-head">
          <div>
            <div class="sol-io-sheet-sub">${esc(subtitle)}</div>
            <div class="sol-io-sheet-title">
              <span class="sol-pillar-badge" data-pillar="pipe">PIPE</span>
              <span>${esc(title)}</span>
            </div>
          </div>
          <button type="button" class="sol-io-btn is-sm" data-modal-close="1" aria-label="Close">✕</button>
        </div>
        <div class="sol-io-sheet-body">
          ${isPipe ? renderPipeBody(modalState) : renderVaultBody(modalState)}
        </div>
        <div class="sol-io-sheet-foot">
          ${footHtml}
        </div>
      </div>
    `;

    bindModalEvents(el);
  }

  const FORBIDDEN_PATH_KEYS = new Set(['__proto__', 'constructor', 'prototype']);

  function setNestedField(obj, path, val) {
    if (!obj || typeof obj !== 'object' || typeof path !== 'string') return;
    const parts = path.split('.').filter(Boolean);
    if (!parts.length || parts.some((k) => FORBIDDEN_PATH_KEYS.has(k))) return;
    let cur = obj;
    for (let i = 0; i < parts.length - 1; i++) {
      const key = parts[i];
      if (!Object.prototype.hasOwnProperty.call(cur, key) || !cur[key] || typeof cur[key] !== 'object') {
        cur[key] = {};
      }
      cur = cur[key];
    }
    cur[parts[parts.length - 1]] = val;
  }

  function bindModalEvents(el) {
    el.onclick = (e) => {
      if (e.target === el) closeModal();
    };

    el.querySelectorAll('[data-modal-close]').forEach((btn) => {
      btn.addEventListener('click', () => closeModal());
    });

    // Pipe switcher pills
    el.querySelectorAll('[data-pipe-switch]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const pid = btn.getAttribute('data-pipe-switch');
        openPipeStudio(pid, modalState.api);
      });
    });

    // Editable fields
    el.querySelectorAll('[data-pipe-field]').forEach((inp) => {
      inp.addEventListener('input', () => {
        const path = inp.getAttribute('data-pipe-field');
        setNestedField(modalState.staged.entities, path, inp.value);
      });
    });

    el.querySelectorAll('[data-pipe-task-check]').forEach((cb) => {
      cb.addEventListener('change', () => {
        const idx = Number(cb.getAttribute('data-pipe-task-check'));
        if (modalState.staged.entities.tasks && modalState.staged.entities.tasks[idx]) {
          modalState.staged.entities.tasks[idx].selected = cb.checked;
        }
      });
    });

    el.querySelectorAll('[data-pipe-task-title]').forEach((inp) => {
      inp.addEventListener('input', () => {
        const idx = Number(inp.getAttribute('data-pipe-task-title'));
        if (!modalState.staged.entities.tasks) modalState.staged.entities.tasks = [{ selected: true, title: '', due: 'Today', priority: 1 }];
        if (!modalState.staged.entities.tasks[idx]) modalState.staged.entities.tasks[idx] = { selected: true, title: '', due: 'Today', priority: 2 };
        modalState.staged.entities.tasks[idx].title = inp.value;
      });
    });

    // Multi-sink toggles (ChatGPT pipe)
    el.querySelectorAll('[data-pipe-toggle-sink]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const sink = btn.getAttribute('data-pipe-toggle-sink');
        const list = modalState.selectedSinks ? modalState.selectedSinks.slice() : modalState.staged.sinks.slice();
        const idx = list.indexOf(sink);
        if (idx >= 0) {
          if (list.length > 1) list.splice(idx, 1);
        } else {
          list.push(sink);
        }
        modalState.selectedSinks = list;
        renderModal();
      });
    });

    // Commit Pipe instantly (<16ms — ZERO artificial 720ms dead wait!)
    const commitBtn = el.querySelector('[data-pipe-commit]');
    if (commitBtn) {
      commitBtn.addEventListener('click', () => {
        const ms = modalState;
        const reviewedStaged = Object.assign({}, ms.staged, {
          sinks: ms.selectedSinks ? ms.selectedSinks.slice() : ms.staged.sinks.slice()
        });
        modalState.result = commitStaged(reviewedStaged, modalState.api);
        modalState.phase = 'committed';
        renderModal();
      });
    }

    // Jump to mutated app
    el.querySelectorAll('[data-pipe-jump]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const targetApp = btn.getAttribute('data-pipe-jump');
        const api = modalState && modalState.api;
        closeModal();
        if (api) {
          if (typeof api.setShadeOpen === 'function') api.setShadeOpen(false);
          if (typeof api.setActiveApp === 'function') api.setActiveApp(targetApp);
          if (typeof api.showToast === 'function') api.showToast(`Viewing live piped result in ${APP_LABELS[targetApp] || targetApp}`);
        }
      });
    });

    // Undo from Pipe Receipt
    el.querySelectorAll('[data-pipe-undo]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const execId = btn.getAttribute('data-pipe-undo');
        rollbackPipe(execId, modalState.api);
        modalState.phase = 'stage';
        modalState.result = null;
        renderModal();
      });
    });

    const stageAgainBtn = el.querySelector('[data-pipe-stage-again]');
    if (stageAgainBtn) {
      stageAgainBtn.addEventListener('click', () => {
        openPipeStudio(modalState.pipeSpec.pipeId, modalState.api);
      });
    }

    el.querySelectorAll('[data-pipe-open-vault]').forEach((btn) => {
      btn.addEventListener('click', () => openMemoryVaultModal(modalState.api));
    });

    // Vault Modal events
    el.querySelectorAll('[data-vault-tab]').forEach((btn) => {
      btn.addEventListener('click', () => {
        modalState.vaultTab = btn.getAttribute('data-vault-tab');
        modalState.showJson = false;
        renderModal();
      });
    });

    el.querySelectorAll('[data-vault-type]').forEach((btn) => {
      btn.addEventListener('click', () => {
        modalState.vaultFilter = btn.getAttribute('data-vault-type');
        renderModal();
      });
    });

    const searchInp = el.querySelector('[data-vault-search]');
    if (searchInp) {
      searchInp.addEventListener('input', () => {
        modalState.vaultQuery = searchInp.value;
        renderModal();
        const refocused = document.querySelector('#sol-io-output-modal [data-vault-search]');
        if (refocused) {
          refocused.focus();
          refocused.setSelectionRange(refocused.value.length, refocused.value.length);
        }
      });
    }

    const jsonBtn = el.querySelector('[data-vault-toggle-json]');
    if (jsonBtn) {
      jsonBtn.addEventListener('click', () => {
        modalState.showJson = !modalState.showJson;
        renderModal();
      });
    }

    const toggleAddBtn = el.querySelector('[data-vault-toggle-add]');
    if (toggleAddBtn) {
      toggleAddBtn.addEventListener('click', () => {
        modalState.addFormOpen = !modalState.addFormOpen;
        renderModal();
      });
    }

    const saveNewBtn = el.querySelector('[data-vault-save-new]');
    if (saveNewBtn) {
      saveNewBtn.addEventListener('click', () => {
        const titleEl = el.querySelector('[data-vault-new-title]');
        const noteEl = el.querySelector('[data-vault-new-note]');
        const titleVal = (titleEl && titleEl.value || '').trim();
        const noteVal = (noteEl && noteEl.value || '').trim();
        if (!titleVal && !noteVal) return;
        addMemoryEntry({
          type: 'note',
          title: titleVal || noteVal.slice(0, 42),
          summary: noteVal || titleVal,
          note: noteVal || titleVal,
          sourceApp: modalState.api && modalState.api.getState ? modalState.api.getState().activeAppId : 'solos',
          tags: ['manual', 'vault']
        });
        modalState.addFormOpen = false;
        if (modalState.api && typeof modalState.api.showToast === 'function') {
          modalState.api.showToast('Saved entry to Personal OS Memory Vault');
        }
        renderModal();
      });
    }

    el.querySelectorAll('[data-vault-undo]').forEach((btn) => {
      btn.addEventListener('click', () => {
        rollbackPipe(btn.getAttribute('data-vault-undo'), modalState.api);
        renderModal();
      });
    });

    const undoLastBtn = el.querySelector('[data-vault-undo-last]');
    if (undoLastBtn) {
      undoLastBtn.addEventListener('click', () => {
        undoLastPipe(modalState.api);
        renderModal();
      });
    }

    el.querySelectorAll('[data-vault-open-pipe]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const pid = btn.getAttribute('data-vault-open-pipe') || undefined;
        openPipeStudio(pid, modalState.api);
      });
    });
  }

  function openPipeStudio(pipeIdOrConfig, api, extraPayload) {
    // Support both canonical (pipeIdOrConfig, api, extraPayload?) AND (api, pipeIdOrConfig, extraPayload?)
    let resolvedConfig = pipeIdOrConfig;
    let resolvedApi = api;
    let resolvedPayload = extraPayload;
    if (pipeIdOrConfig && typeof pipeIdOrConfig === 'object' && typeof pipeIdOrConfig.getState === 'function') {
      resolvedApi = pipeIdOrConfig;
      resolvedConfig = api;
      resolvedPayload = extraPayload;
    }
    resolvedApi = resolvedApi || (typeof window !== 'undefined' && window.SolOSProto ? window.SolOSProto.getApi() : null);
    if (resolvedApi && typeof resolvedApi.setShadeOpen === 'function') {
      resolvedApi.setShadeOpen(false);
    }
    const overridePayload = resolvedPayload && typeof resolvedPayload === 'object'
      ? resolvedPayload
      : (resolvedConfig && typeof resolvedConfig === 'object' ? resolvedConfig : undefined);
    const staged = stagePipe(resolvedConfig, resolvedApi, overridePayload);
    modalState = {
      mode: 'pipe',
      api: resolvedApi,
      pipeSpec: staged.pipeSpec,
      staged,
      selectedSinks: staged.sinks.slice(),
      phase: 'stage',
      result: null
    };
    bindGlobalKeys();
    renderModal();
    return staged;
  }

  function openMemoryVaultModal(api, opts) {
    const resolvedApi = api || (typeof window !== 'undefined' && window.SolOSProto ? window.SolOSProto.getApi() : null);
    if (resolvedApi && typeof resolvedApi.setShadeOpen === 'function') {
      resolvedApi.setShadeOpen(false);
    }
    const options = opts || {};
    modalState = {
      mode: 'vault',
      api: resolvedApi,
      vaultTab: options.tab || 'entities',
      vaultFilter: options.filter || 'all',
      vaultQuery: options.query || '',
      showJson: false,
      addFormOpen: false
    };
    bindGlobalKeys();
    renderModal();
    return getVaultSnapshot();
  }

  const SolOSIOOutput = {
    // Primary required API
    openPipeStudio,
    runPipe,
    getMemoryForContext,
    addMemoryEntry,
    getPipeHistory,
    undoLastPipe,
    openMemoryVaultModal,

    // Extended utilities for integrators, View Lenses & tests
    stagePipe,
    commitStaged,
    rollbackPipe,
    listPipes: () => deepClone(BUILTIN_PIPES),
    getOAuthBridges: () => deepClone(OAUTH_BRIDGES),
    getVaultSnapshot,
    isSourcePackageBlocked,
    isSinkAllowed,
    sanitizeText,
    buildClozeDeletion,
    deriveClozeHint,
    ALLOWED_SINKS: Array.from(ALLOWED_SINKS),
    subscribeMemory(fn) {
      if (typeof fn === 'function') memorySubscribers.add(fn);
      return () => memorySubscribers.delete(fn);
    },
    close: closeModal,
    isOpen,
    resetVault
  };

  if (typeof root !== 'undefined' && root) {
    root.SolOSIOOutput = SolOSIOOutput;
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = SolOSIOOutput;
  }
})(typeof window !== 'undefined' ? window : globalThis);
