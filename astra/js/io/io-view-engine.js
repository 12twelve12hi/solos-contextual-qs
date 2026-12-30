/**
 * Pillar 2 — Universal New View / Transform Layer (Web LivePaper Simulator)
 *
 * Exposes `window.SolOSIOView`:
 *   - renderActiveLenses(container, state, api)
 *   - toggleLens(lensKind, appId, api, customBounds?)
 *   - createCustomLens(config, api)
 *   - getLensCatalogForApp(appId)
 *   - getActiveLenses(appId?)
 *   - closeLens(lensId, api?)
 *   - closeAllLenses(appId?, api?)
 *   - isLensActive(lensKind, appId?)
 *   - computeFreeBlocks(events, opts?)
 *   - extractEmailDecision(emailObj)
 *   - extractKindleConceptMap(kindleObj)
 *
 * Hardware Contract: Daylight Computer DC1 LivePaper Reflective LCD (60–120Hz, 8-bit grayscale).
 * Strict monochrome (--os-0 .. --os-1000 / --dc-* tokens). ZERO color accents, ZERO EPD/e-ink workarounds.
 */
(function (global) {
  'use strict';

  const LENS_KINDS = ['decision_card', 'context_briefing', 'concept_map', 'free_blocks', 'paper_mat', 'redline_diff'];

  const EMPTY_STATE_MESSAGE = 'No live screen content captured yet — grant content access or run in Demo Mode';

  function normalizeLensKind(kind) {
    if (kind === 'redline_diff' || kind === 'redline_diff_lens') return 'redline_diff';
    if (LENS_KINDS.includes(kind)) return kind;
    return 'decision_card';
  }

  const LENS_CATALOG = {
    email: [
      {
        lensKind: 'decision_card',
        title: '3-Bullet Decision Card',
        shortLabel: 'Decision Card',
        description: 'Distills the active email thread into 3 bullets, explicit decision ask, and 1-tap draft reply.',
        defaultBoundsPct: { x: 4, y: 12, w: 92, h: 48 }
      },
      {
        lensKind: 'paper_mat',
        title: 'Inbox Chrome Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Clean opaque stationery mat hiding unread counters and noisy inbox chrome.',
        defaultBoundsPct: { x: 4, y: 8, w: 92, h: 16 }
      }
    ],
    zoom: [
      {
        lensKind: 'context_briefing',
        title: 'Rachel Context Briefing',
        shortLabel: 'Context Brief',
        description: 'Live Personal OS Memory Vault card showing last session notes & open commitments beside the call.',
        defaultBoundsPct: { x: 4, y: 11, w: 62, h: 44 }
      },
      {
        lensKind: 'paper_mat',
        title: 'Hide Self-View Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Clean opaque stationery mat covering the Zoom self-view preview corner.',
        defaultBoundsPct: { x: 64, y: 54, w: 33, h: 31 }
      }
    ],
    calendar: [
      {
        lensKind: 'free_blocks',
        title: 'Free Deep-Work Blocks',
        shortLabel: 'Free Blocks',
        description: 'Strips busy meeting clutter and projects only open focus windows with 1-tap Reserve Focus Block.',
        defaultBoundsPct: { x: 4, y: 12, w: 92, h: 48 }
      },
      {
        lensKind: 'context_briefing',
        title: 'Rachel Context Briefing',
        shortLabel: 'Context Brief',
        description: 'Live Personal OS Memory briefing for your upcoming coaching call with Rachel.',
        defaultBoundsPct: { x: 6, y: 52, w: 88, h: 38 }
      },
      {
        lensKind: 'paper_mat',
        title: 'Calendar Chrome Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Opaque monochrome mat masking noisy calendar chrome.',
        defaultBoundsPct: { x: 4, y: 8, w: 92, h: 15 }
      }
    ],
    kindle: [
      {
        lensKind: 'concept_map',
        title: 'Chapter Concept Map',
        shortLabel: 'Concept Map',
        description: 'Interactive monochrome node-and-edge thesis diagram + key claims with 1-tap Pipe to Anki.',
        defaultBoundsPct: { x: 4, y: 13, w: 92, h: 52 }
      },
      {
        lensKind: 'paper_mat',
        title: 'Reading Chrome Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Opaque stationery mask over page progress & book chrome.',
        defaultBoundsPct: { x: 4, y: 86, w: 92, h: 11 }
      }
    ],
    todoist: [
      {
        lensKind: 'paper_mat',
        title: 'Backlog Focus Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Covers distracting lower backlog tasks with a calm paper mat.',
        defaultBoundsPct: { x: 4, y: 64, w: 92, h: 28 }
      }
    ],
    spotify: [
      {
        lensKind: 'paper_mat',
        title: 'Quiet Cover Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Masks noisy recommendation chrome with crisp monochrome stationery.',
        defaultBoundsPct: { x: 8, y: 14, w: 84, h: 26 }
      }
    ],
    chatgpt: [
      {
        lensKind: 'paper_mat',
        title: 'Thread Focus Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Masks surrounding thread chrome to focus solely on the active answer.',
        defaultBoundsPct: { x: 4, y: 10, w: 92, h: 18 }
      }
    ],
    anki: [
      {
        lensKind: 'paper_mat',
        title: 'Hide Streak Counter Mat',
        shortLabel: 'Paper Mat',
        description: 'Covers due/streak counters to eliminate review anxiety.',
        defaultBoundsPct: { x: 4, y: 8, w: 92, h: 14 }
      }
    ],
    word: [
      {
        lensKind: 'redline_diff',
        title: 'Monochrome Redline Diff Lens',
        shortLabel: 'Redline Diff',
        description: 'Re-projects color Track Changes into monochrome strikethrough deletions, double-underlined insertions, and [OP]/[AK] author pills.',
        defaultBoundsPct: { x: 4, y: 12, w: 92, h: 52 }
      },
      {
        lensKind: 'paper_mat',
        title: 'Word Ribbon Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Hides ribbon formatting bars so only contract clauses remain visible.',
        defaultBoundsPct: { x: 4, y: 8, w: 92, h: 14 }
      }
    ],
    pdf_textbook: [
      {
        lensKind: 'concept_map',
        title: 'PDF Section Concept Map',
        shortLabel: 'Concept Map',
        description: 'Projects the active PDF textbook section & equation into a monochrome concept diagram + 1-tap Pipe to Anki.',
        defaultBoundsPct: { x: 4, y: 12, w: 92, h: 52 }
      },
      {
        lensKind: 'paper_mat',
        title: 'PDF Margin Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Masks noisy PDF reader chrome with crisp monochrome stationery.',
        defaultBoundsPct: { x: 4, y: 86, w: 92, h: 11 }
      }
    ]
  };

  // Fallback Personal OS Memory Vault seed (used seamlessly if window.SolOSIOOutput is absent or empty)
  const FALLBACK_RACHEL_MEMORY = {
    contact: 'Rachel · Executive Coach',
    lastSessionLabel: 'Last session Dec 22',
    summary: 'Q3 priorities + Light Ring prototype; 2 open commitments',
    commitments: [
      { id: 'cm1', text: 'Ship Universal App I/O live demo on DC1', done: false },
      { id: 'cm2', text: 'Protect two 90m Deep Work focus blocks daily', done: false }
    ],
    notes: [
      'Dec 22 · Aligned on moving Sol:OS beyond hardware fixes into malleable 3rd-party App I/O.',
      'Dec 22 · Validated night-call Zoom Light Ring optical comfort at 14 lux.'
    ]
  };

  // Runtime state for lenses created via toggleLens / createCustomLens & UI micro-states
  const localLenses = new Map(); // id -> lensRecord
  const uiStateByLensId = new Map(); // id -> { collapsed, lifted, selectedNodeIdx, draftText, noteDraft, boundsPct }
  let localMemoryNotes = [...FALLBACK_RACHEL_MEMORY.notes];
  let localCommitments = FALLBACK_RACHEL_MEMORY.commitments.map((c) => ({ ...c }));
  let stylesInjected = false;
  let lastRenderRef = { container: null, api: null };
  let lastRenderedAppId = null;

  function cssEscape(str) {
    const s = String(str == null ? '' : str);
    if (typeof CSS !== 'undefined' && typeof CSS.escape === 'function') {
      return CSS.escape(s);
    }
    return s.replace(/([!"#$%&'()*+,./:;<=>?@[\\\]^`{|}~])/g, '\\$1');
  }

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function clamp(n, min, max) {
    return Math.max(min, Math.min(max, n));
  }

  function normalizeBoundsPct(bounds, fallback) {
    const fb = fallback || { x: 5, y: 14, w: 90, h: 44 };
    if (!bounds || typeof bounds !== 'object') return { ...fb };

    const rawX = bounds.x != null ? Number(bounds.x) : NaN;
    const rawY = bounds.y != null ? Number(bounds.y) : NaN;
    const rawW = bounds.w != null ? Number(bounds.w) : (bounds.width != null ? Number(bounds.width) : NaN);
    const rawH = bounds.h != null ? Number(bounds.h) : (bounds.height != null ? Number(bounds.height) : NaN);

    const provided = [rawX, rawY, rawW, rawH].filter((v) => Number.isFinite(v));
    // Auto-scale solshim/2.0 normalized 0.0..1.0 fractions into 0..100 percentages
    const isFractional = provided.length > 0 && provided.every((v) => v >= 0 && v <= 1.0);
    const mult = isFractional ? 100 : 1;

    const x = clamp(Number.isFinite(rawX) ? rawX * mult : fb.x, 2, 82);
    const y = clamp(Number.isFinite(rawY) ? rawY * mult : fb.y, 7, 86);
    const w = clamp(Number.isFinite(rawW) ? rawW * mult : fb.w, 24, 96);
    const h = clamp(Number.isFinite(rawH) ? rawH * mult : fb.h, 10, 82);
    return {
      x: Math.round(clamp(x, 2, 98 - w) * 10) / 10,
      y: Math.round(clamp(y, 7, 96 - Math.min(h, 24)) * 10) / 10,
      w: Math.round(w * 10) / 10,
      h: Math.round(h * 10) / 10
    };
  }

  function parseClockMinutes(str) {
    const m = String(str || '').trim().match(/^(\d{1,2}):(\d{2})/);
    if (!m) return -1;
    const hh = parseInt(m[1], 10);
    const mm = parseInt(m[2], 10);
    if (hh < 0 || hh > 23 || mm < 0 || mm > 59) return -1;
    return hh * 60 + mm;
  }

  function parseDurationMinutes(str) {
    const m = String(str || '').trim().match(/(\d+)/);
    return m ? parseInt(m[1], 10) : 45;
  }

  function formatMinutes(totalMin) {
    const clamped = clamp(Math.round(totalMin), 0, 24 * 60);
    const hh = Math.floor(clamped / 60);
    const mm = clamped % 60;
    return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}`;
  }

  /**
   * Computes real open deep-work focus blocks from live Calendar events.
   * Defaults to 09:00–21:00 workday, producing crisp 90m focus windows (e.g., 10:30–12:00 · 90m).
   */
  function computeFreeBlocks(events, opts) {
    const cfg = opts || {};
    const dayStart = Number.isFinite(cfg.dayStartMin) ? cfg.dayStartMin : 9 * 60;
    const dayEnd = Number.isFinite(cfg.dayEndMin) ? cfg.dayEndMin : 20 * 60;
    const minBlock = Number.isFinite(cfg.minBlockMin) ? cfg.minBlockMin : 45;

    const busy = [];
    (Array.isArray(events) ? events : []).forEach((ev) => {
      const start = parseClockMinutes(ev.time);
      const dur = parseDurationMinutes(ev.duration);
      if (start >= 0 && dur > 0) {
        const s = Math.max(dayStart, start);
        const e = Math.min(dayEnd, start + dur);
        if (e > s) busy.push([s, e]);
      }
    });

    busy.sort((a, b) => a[0] - b[0]);
    const merged = [];
    busy.forEach((interval) => {
      if (!merged.length || interval[0] > merged[merged.length - 1][1]) {
        merged.push([interval[0], interval[1]]);
      } else {
        merged[merged.length - 1][1] = Math.max(merged[merged.length - 1][1], interval[1]);
      }
    });

    const free = [];
    let cursor = dayStart;
    const pushWindow = (fromMin, toMin) => {
      // Align cleanly on 30-min cadence when there's generous room so blocks feel humane (e.g. 10:30–12:00)
      let cur = fromMin;
      if (toMin - cur >= 120 && cur % 60 === 0 && (toMin - (cur + 30)) >= 90) {
        cur += 30;
      }
      while (toMin - cur >= minBlock && free.length < 5) {
        const span = toMin - cur;
        let dur = span >= 90 ? 90 : span;
        if (span > 90 && span <= 115) dur = 90;
        const end = cur + dur;
        free.push({
          id: `fb_${cur}_${end}`,
          startMin: cur,
          endMin: end,
          startTime: formatMinutes(cur),
          endTime: formatMinutes(end),
          durationMin: dur,
          label: `${formatMinutes(cur)}–${formatMinutes(end)} · ${dur}m`
        });
        // Leave a calm 30m breather between suggested deep-work blocks if span is huge
        cur = end + (toMin - end >= 120 ? 30 : 0);
      }
    };

    merged.forEach(([bs, be]) => {
      if (bs - cursor >= minBlock) {
        pushWindow(cursor, bs);
      }
      cursor = Math.max(cursor, be);
    });
    if (dayEnd - cursor >= minBlock) {
      pushWindow(cursor, dayEnd);
    }

    return free;
  }

  /**
   * Truthfully distills an active Email record into grounded bullets, Decision Ask, and Suggested Reply.
   * NEVER strips short negations (e.g. "Do not file.") and NEVER hardcodes sender-specific coaching branches
   * that contradict the actual email body (e.g. Rachel canceling or a TRO filing deadline).
   */
  function extractEmailDecision(emailObj, opts) {
    const demoMode = Boolean(opts && opts.demoMode);
    const maxBullets = Math.max(1, Math.min(5, Number(opts && opts.bulletCount) || 3));
    if (!emailObj || (!emailObj.subject && !emailObj.body && !emailObj.preview)) {
      if (!demoMode) {
        return {
          empty: true,
          emailId: null,
          from: '',
          subject: 'No live email captured',
          bullets: [],
          hasNegation: false,
          hasDeadline: false,
          decisionAsk: EMPTY_STATE_MESSAGE,
          suggestedReply: '',
          todoTitle: ''
        };
      }
    }
    const mail = emailObj || {
      id: 'm1',
      from: 'Rachel Kim',
      subject: 'Questions before tonight’s 8pm coaching call',
      body: 'Hi Anjan,\n\nLooking forward to our session tonight. Bring the one product decision you want real clarity on this week, plus one thing you are proud of shipping.\n\nSee you on Zoom at 8pm!\n— Rachel'
    };

    const rawOriginal = String(mail.body || mail.preview || '').trim();
    const from = String(mail.from || 'Sender').trim();
    const subject = String(mail.subject || 'Active Thread').trim();
    const firstName = from.split(/\s+/)[0] || 'there';

    const NEGATION_RE = /\b(do\s+not|don't|cannot|can't|must\s+not|never|hold\s+off|withhold|stop\s+before|do\s+not\s+file|do\s+not\s+send|do\s+not\s+sign)\b/i;
    const CANCEL_RE = /\b(cancel\w*|postpone\w*|reschedule\w*|can't\s+make|cannot\s+make|won't\s+make|call\s+off|push\s+back)\b/i;
    const DEADLINE_RE = /\b(tro\b|urgent|asap|deadline|file\s+by|due\s+by|submit\s+by|by\s+\d{1,2}(?::\d{2})?\s*(?:am|pm)|today\s+at|tonight|\d{1,2}(?::\d{2})?\s*(?:am|pm)|thursday|friday|tomorrow|5\s*pm)\b/i;

    // Split across paragraphs AND sentence boundaries — NEVER drop short sentences (<16 chars)!
    const rawUnits = rawOriginal
      .split(/\r?\n+/)
      .flatMap((line) => line.trim().split(/(?<=[.!?])\s+/))
      .map((s) => s.replace(/\s+/g, ' ').trim())
      .filter((s) => {
        if (!s) return false;
        // Skip trivial greetings / signoffs only, NEVER substantive short clauses like "Do not file."
        if (/^(?:hi|hello|hey|dear)\s+[A-Za-z0-9 .,'-]{1,24}[,!]?$/i.test(s)) return false;
        if (/^(?:—|--|-)\s*[A-Za-z0-9 .'-]{1,24}$/.test(s)) return false;
        if (/^(?:thanks|thank you|best|regards|cheers|sincerely)[,.!]?$/i.test(s)) return false;
        return true;
      });

    // Prioritize negations, cancellations, and deadlines so short critical instructions are NEVER lost
    const negations = rawUnits.filter((s) => NEGATION_RE.test(s));
    const cancellations = rawUnits.filter((s) => !NEGATION_RE.test(s) && CANCEL_RE.test(s));
    const deadlines = rawUnits.filter((s) => !NEGATION_RE.test(s) && !CANCEL_RE.test(s) && DEADLINE_RE.test(s));
    const rest = rawUnits.filter((s) => !NEGATION_RE.test(s) && !CANCEL_RE.test(s) && !DEADLINE_RE.test(s));

    const prioritized = [...negations, ...cancellations, ...deadlines, ...rest];
    const bullets = [];
    for (const item of prioritized) {
      if (bullets.length >= maxBullets) break;
      if (!bullets.includes(item)) bullets.push(item);
    }
    if (bullets.length === 0) {
      bullets.push(`Subject from ${from}: "${subject}".`);
    }

    const combinedText = `${subject} ${rawOriginal}`;
    const hasNegation = negations.length > 0 || NEGATION_RE.test(subject);
    const hasCancel = cancellations.length > 0 || CANCEL_RE.test(subject);
    const hasDeadline = deadlines.length > 0 || DEADLINE_RE.test(subject);

    let decisionAsk;
    let suggestedReply;
    let todoTitle;

    if (hasNegation) {
      const negLine = negations[0] || subject;
      decisionAsk = `HOLD / NEGATION: "${negLine}" — verify this instruction before taking action.`;
      suggestedReply = `Received, ${firstName} — holding off as instructed ("${negLine}"). Will confirm next steps before acting.`;
      todoTitle = `[HOLD] ${subject} (${from}): ${negLine}`;
    } else if (hasCancel) {
      const cancelLine = cancellations[0] || subject;
      decisionAsk = `SCHEDULE CHANGE / CANCEL: ${cancelLine} — acknowledge and propose a new time.`;
      suggestedReply = `Thanks for the heads-up, ${firstName} — noted on "${subject}". Let's find a new time that works.`;
      todoTitle = `Reschedule with ${from}: ${subject}`;
    } else if (hasDeadline) {
      const dlLine = deadlines[0] || bullets[0];
      decisionAsk = `DEADLINE / ACTION (${subject}): ${dlLine}`;
      suggestedReply = `Got it, ${firstName} — tracking "${subject}" (${dlLine.slice(0, 72)}) and will follow up promptly.`;
      todoTitle = `Action required (${from}): ${subject}`;
    } else {
      decisionAsk = `Review "${subject}" from ${from} and decide whether to reply now or defer.`;
      suggestedReply = `Thanks ${firstName} — read your note on "${subject}" and will follow up with next steps.`;
      todoTitle = `Follow up with ${from}: ${subject}`;
    }

    return {
      emailId: mail.id,
      from,
      subject,
      bullets,
      hasNegation,
      hasCancel,
      hasDeadline,
      decisionAsk,
      suggestedReply,
      todoTitle
    };
  }

  /** Extracts monochrome Track-Changes redline clauses from MS Word / Docs state or config. */
  function extractRedlineDiff(wordObj, cfg) {
    const doc = wordObj || {};
    const clauses = Array.isArray(doc.clauses) && doc.clauses.length
      ? doc.clauses
      : (cfg && Array.isArray(cfg.clauses) ? cfg.clauses : []);
    const resolvedTitle = doc.docTitle || doc.documentTitle || (cfg && (cfg.docTitle || cfg.documentTitle || cfg.title)) || 'Document Track Changes';
    const writebackMode = doc.writebackMode || (cfg && cfg.writebackMode) || 'read_only_preview';
    const writebackLabel = writebackMode === 'ooxml_writeback'
      ? 'OOXML Writeback Enabled'
      : 'Read-Only Lens · Local Preview (No OOXML Writeback)';

    if (!clauses.length) {
      return {
        empty: true,
        docTitle: resolvedTitle,
        writebackMode,
        writebackLabel,
        clauses: []
      };
    }

    return {
      empty: false,
      docTitle: resolvedTitle,
      writebackMode,
      writebackLabel,
      clauses: clauses.map((c, idx) => {
        const author = String(c.author || c.authorInitials || '').trim();
        let authorTag = '[ED]';
        if (/^op$|opposing/i.test(author) || String(c.authorInitials || '').toUpperCase() === 'OP') {
          authorTag = '[OP]';
        } else if (/^ak$|internal|chen|anjan/i.test(author) || String(c.authorInitials || '').toUpperCase() === 'AK') {
          authorTag = '[AK]';
        } else if (c.authorInitials) {
          authorTag = `[${String(c.authorInitials).toUpperCase().slice(0, 3)}]`;
        } else if (author) {
          const initials = author.replace(/[^A-Za-z\s]/g, ' ').split(/\s+/).filter(Boolean).map((w) => w[0]).join('').toUpperCase().slice(0, 2);
          if (initials) authorTag = `[${initials}]`;
        }
        return {
          id: c.id || `clause_${idx}`,
          number: c.number || c.section || `§${idx + 1}`,
          heading: c.heading || c.title || 'Tracked Revision',
          delText: String(c.delText != null ? c.delText : (c.deletedText != null ? c.deletedText : '')).trim(),
          insText: String(c.insText != null ? c.insText : (c.insertedText != null ? c.insertedText : '')).trim(),
          author,
          authorTag,
          risk: c.risk || '',
          status: c.status || 'pending'
        };
      })
    };
  }

  /** Builds structured monochrome Concept Map nodes, edges, and claims for Kindle OR PDF Textbook. */
  function extractKindleConceptMap(docObj, appId) {
    if (appId === 'pdf_textbook' || (docObj && (docObj.equation || docObj.archetype === 'pdf_textbook_reader'))) {
      const pdf = docObj || {};
      const title = pdf.bookTitle || 'Linear Algebra & Dynamical Systems';
      const section = pdf.section || '§4.3 · Eigenvalues, Spectral Decomposition & Stability';
      const page = pdf.page || 142;
      const eq = pdf.equation || 'A v = λ v  ⇒  det(A − λ I) = 0';
      const citation = `${title} · p.${page}`;
      return {
        bookTitle: title,
        chapter: section,
        page,
        citation,
        nodes: [
          {
            id: 'p0',
            label: 'Eigenvalue Eq.',
            x: 160,
            y: 26,
            claim: `Fundamental eigenvalue relation (${eq}): non-zero eigenvectors scale purely by λ under linear transform A.`,
            clozeFront: `For a linear operator A, the eigenvalue equation is {{c1::${eq}}}, meaning v scales without rotating.`
          },
          {
            id: 'p1',
            label: 'Char. Polynomial',
            x: 68,
            y: 78,
            claim: 'Eigenvalues are roots of det(A − λI) = 0; trace(A) = Σλᵢ and det(A) = Πλᵢ provide rapid exam checks.',
            clozeFront: 'For any square matrix A, {{c1::trace(A) = Σλᵢ}} and {{c2::det(A) = Πλᵢ}}.'
          },
          {
            id: 'p2',
            label: 'Spectral Decomp.',
            x: 252,
            y: 78,
            claim: 'Symmetric matrices admit an orthonormal eigenbasis A = Q Λ Qᵀ, decoupling coupled dynamical coordinates.',
            clozeFront: 'Every real symmetric matrix factors as {{c1::A = Q Λ Qᵀ}} with {{c2::orthonormal eigenvectors}}.'
          },
          {
            id: 'p3',
            label: 'System Stability',
            x: 160,
            y: 128,
            claim: 'Continuous linear dynamics ẋ = Ax are asymptotically stable iff every eigenvalue satisfies Re(λᵢ) < 0.',
            clozeFront: 'Continuous linear system ẋ = Ax is asymptotically stable iff every eigenvalue has {{c1::Re(λᵢ) < 0}}.'
          }
        ],
        edges: [
          { from: 0, to: 1, tag: 'solve roots' },
          { from: 0, to: 2, tag: 'diagonalize' },
          { from: 1, to: 3, tag: 'sign of Re(λ)' },
          { from: 2, to: 3, tag: 'decouple modes' }
        ]
      };
    }

    const k = docObj || {
      bookTitle: 'The Timeless Way of Building',
      author: 'Christopher Alexander',
      chapter: 'Chapter 4 · The Quality Without a Name',
      page: 64
    };
    const citation = `${k.bookTitle || 'Kindle'} · p.${k.page || 64}`;
    return {
      bookTitle: k.bookTitle || 'The Timeless Way of Building',
      chapter: k.chapter || 'Chapter 4 · The Quality Without a Name',
      page: k.page || 64,
      citation,
      nodes: [
        {
          id: 'n0',
          label: 'Timeless Pattern',
          x: 160,
          y: 26,
          claim: 'Enduring environments emerge from living patterns tailored directly to human context rather than rigid templates.',
          clozeFront: 'In {{c1::The Timeless Way of Building}}, enduring tools emerge from {{c2::living patterns tailored to human context}}.'
        },
        {
          id: 'n1',
          label: 'Quiet Affordances',
          x: 68,
          y: 78,
          claim: 'A humane computer keeps capabilities quiet until the exact moment your context calls for them.',
          clozeFront: 'A humane computer stays {{c1::quiet}} until {{c2::your active context}} calls for a capability, then disappears.'
        },
        {
          id: 'n2',
          label: 'Contextual Shims',
          x: 252,
          y: 78,
          claim: 'Adaptive overlays (reading rulers, light rings, ink capture) reshape sealed apps around the task at hand.',
          clozeFront: 'Contextual shims reshape sealed apps by projecting {{c1::task-specific affordances}} directly over the active surface.'
        },
        {
          id: 'n3',
          label: 'Dissolved OS',
          x: 160,
          y: 128,
          claim: 'When tools adapt organically to the task, you stop navigating an OS and remain immersed in your work.',
          clozeFront: 'When tools adapt organically, the boundary between {{c1::thought and instrument}} softens so you stay inside your work.'
        }
      ],
      edges: [
        { from: 0, to: 1, tag: 'replaces chrome' },
        { from: 0, to: 2, tag: 'activates on need' },
        { from: 1, to: 3, tag: 'zero clutter' },
        { from: 2, to: 3, tag: 'sustains flow' }
      ]
    };
  }

  /** Reads Rachel's Personal OS Memory from window.SolOSIOOutput (if available) merged with fallback. */
  function readRachelMemory(appId) {
    const ext = global.SolOSIOOutput;
    const mergedNotes = [];
    const seen = new Set();

    const pushUnique = (txt) => {
      const clean = String(txt || '').trim();
      if (!clean || seen.has(clean)) return;
      seen.add(clean);
      mergedNotes.push(clean);
    };

    if (ext && typeof ext.getMemoryForContext === 'function') {
      try {
        const res = ext.getMemoryForContext(appId || 'zoom', 'Rachel');
        const list = Array.isArray(res) ? res : (res && Array.isArray(res.entries) ? res.entries : []);
        list.forEach((entry) => {
          if (typeof entry === 'string') {
            pushUnique(entry);
          } else if (entry && typeof entry === 'object') {
            if (Array.isArray(entry.notes)) {
              entry.notes.forEach((n) => pushUnique(typeof n === 'string' ? n : (n.text || n.summary)));
            }
            if (entry.summary) pushUnique(entry.summary);
            else if (entry.content) pushUnique(entry.content);
            else if (entry.text) pushUnique(entry.text);
          }
        });
      } catch (_) {}
    }

    localMemoryNotes.forEach(pushUnique);

    return {
      contact: FALLBACK_RACHEL_MEMORY.contact,
      lastSessionLabel: FALLBACK_RACHEL_MEMORY.lastSessionLabel,
      summary: FALLBACK_RACHEL_MEMORY.summary,
      commitments: localCommitments,
      notes: mergedNotes.slice(0, 6),
      connectedToVault: Boolean(ext && typeof ext.getMemoryForContext === 'function')
    };
  }

  function injectStylesOnce() {
    if (stylesInjected || typeof document === 'undefined') return;
    if (document.getElementById('solos-io-view-styles')) {
      stylesInjected = true;
      return;
    }
    const style = document.createElement('style');
    style.id = 'solos-io-view-styles';
    style.textContent = `
      .sol-io-view-host {
        position: absolute;
        inset: 30px 0 0 0;
        pointer-events: none;
        z-index: 26;
        overflow: hidden;
      }
      .sol-vlen-card {
        position: absolute;
        pointer-events: auto;
        display: flex;
        flex-direction: column;
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border: 1.5px solid var(--dc-border-strong, #1A1A1A);
        border-radius: 14px;
        box-shadow: 0 8px 24px rgba(0, 0, 0, 0.16);
        font-family: var(--font-sans, sans-serif);
        overflow: hidden;
        transition: opacity 150ms var(--ease-livepaper, ease-out), box-shadow 150ms var(--ease-livepaper, ease-out);
      }
      .sol-vlen-card.is-collapsed {
        height: auto !important;
        min-height: 0 !important;
        border-radius: 999px;
      }
      .sol-vlen-card.is-dragging {
        transition: none;
        box-shadow: 0 12px 30px rgba(0, 0, 0, 0.24);
      }
      .sol-vlen-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
        padding: 8px 10px;
        background: var(--dc-surface, #F7F7F7);
        border-bottom: 1px solid var(--dc-border, rgba(0,0,0,0.12));
        cursor: grab;
        user-select: none;
        touch-action: none;
      }
      .sol-vlen-card.is-collapsed .sol-vlen-head {
        border-bottom: none;
        padding: 6px 12px;
      }
      .sol-vlen-head:active {
        cursor: grabbing;
      }
      .sol-vlen-head-left {
        display: flex;
        flex-direction: column;
        min-width: 0;
        flex: 1;
      }
      .sol-vlen-eyebrow {
        font-family: var(--font-mono, monospace);
        font-size: 9px;
        letter-spacing: 0.06em;
        text-transform: uppercase;
        color: var(--dc-ink-secondary, #535353);
        display: flex;
        align-items: center;
        gap: 5px;
      }
      .sol-vlen-badge {
        display: inline-block;
        padding: 1px 5px;
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        border-radius: 4px;
        font-weight: 700;
        font-size: 8.5px;
        color: var(--dc-ink, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
      }
      .sol-vlen-title {
        font-family: var(--font-display, Georgia, serif);
        font-size: 13.5px;
        font-weight: 600;
        line-height: 1.2;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        margin-top: 2px;
      }
      .sol-vlen-head-actions {
        display: flex;
        align-items: center;
        gap: 4px;
        flex-shrink: 0;
      }
      .sol-vlen-iconbtn {
        appearance: none;
        border: 1px solid var(--dc-border, rgba(0,0,0,0.2));
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border-radius: 999px;
        min-width: 24px;
        height: 24px;
        padding: 0 7px;
        font-family: var(--font-mono, monospace);
        font-size: 10px;
        font-weight: 600;
        cursor: pointer;
        display: inline-flex;
        align-items: center;
        justify-content: center;
      }
      .sol-vlen-iconbtn:hover {
        border-color: var(--dc-border-strong, #1A1A1A);
      }
      .sol-vlen-body {
        padding: 10px 11px;
        overflow-y: auto;
        display: flex;
        flex-direction: column;
        gap: 8px;
        flex: 1;
        font-size: 11.5px;
        line-height: 1.4;
      }
      .sol-vlen-sub {
        font-size: 10.5px;
        color: var(--dc-ink-secondary, #535353);
      }
      .sol-vlen-list {
        margin: 0;
        padding: 0;
        list-style: none;
        display: flex;
        flex-direction: column;
        gap: 5px;
      }
      .sol-vlen-list li {
        display: flex;
        gap: 6px;
        align-items: flex-start;
      }
      .sol-vlen-dot {
        font-family: var(--font-mono, monospace);
        font-weight: 700;
        flex-shrink: 0;
      }
      .sol-vlen-callout {
        padding: 7px 9px;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.16));
        border-left: 3px solid var(--dc-border-strong, #1A1A1A);
        border-radius: 8px;
      }
      .sol-vlen-callout-label {
        font-family: var(--font-mono, monospace);
        font-size: 9px;
        letter-spacing: 0.05em;
        text-transform: uppercase;
        color: var(--dc-ink-secondary, #535353);
        margin-bottom: 2px;
      }
      .sol-vlen-textarea,
      .sol-vlen-input {
        width: 100%;
        box-sizing: border-box;
        font-family: var(--font-sans, sans-serif);
        font-size: 11.5px;
        color: var(--dc-ink, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.22));
        border-radius: 8px;
        padding: 6px 8px;
        resize: vertical;
      }
      .sol-vlen-actions {
        display: flex;
        flex-wrap: wrap;
        gap: 6px;
        align-items: center;
      }
      .sol-vlen-btn {
        appearance: none;
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border-radius: 999px;
        padding: 5px 10px;
        font-family: var(--font-sans, sans-serif);
        font-size: 11px;
        font-weight: 600;
        cursor: pointer;
        display: inline-flex;
        align-items: center;
        gap: 4px;
      }
      .sol-vlen-btn.is-primary {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .sol-vlen-btn:disabled {
        opacity: 0.55;
        cursor: default;
      }
      .sol-vlen-row {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
        padding: 7px 9px;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.14));
        border-radius: 9px;
      }
      .sol-vlen-slot-time {
        font-family: var(--font-mono, monospace);
        font-size: 11.5px;
        font-weight: 600;
      }
      .sol-vlen-svg-wrap {
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.14));
        border-radius: 10px;
        padding: 4px;
      }
      .sol-vlen-svg {
        width: 100%;
        height: 126px;
        display: block;
      }
      .sol-vlen-svg-node {
        cursor: pointer;
      }
      .sol-vlen-commit {
        display: flex;
        align-items: flex-start;
        gap: 7px;
        cursor: pointer;
        padding: 4px 6px;
        border-radius: 6px;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.12));
      }
      .sol-vlen-commit.is-done {
        opacity: 0.62;
        text-decoration: line-through;
      }
      .sol-vlen-note-form {
        display: flex;
        gap: 5px;
      }
      .sol-vlen-redline-card {
        padding: 8px 9px;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.16));
        border-radius: 9px;
        display: flex;
        flex-direction: column;
        gap: 5px;
      }
      .sol-vlen-redline-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 6px;
        font-family: var(--font-mono, monospace);
        font-size: 9.5px;
      }
      .sol-vlen-author-pill {
        display: inline-block;
        padding: 1px 5px;
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        border-radius: 4px;
        font-weight: 700;
        background: var(--dc-bg, #FFFFFF);
      }
      .sol-vlen-del {
        text-decoration: line-through;
        color: var(--dc-ink-secondary, #535353);
        padding: 0 2px;
      }
      .sol-vlen-ins {
        text-decoration: underline double;
        text-underline-offset: 2px;
        font-weight: 700;
        color: var(--dc-ink, #1A1A1A);
        padding: 0 2px;
      }
      .sol-vlen-mat {
        position: absolute;
        pointer-events: auto;
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border: 1px solid var(--dc-border, rgba(0,0,0,0.22));
        border-radius: 12px;
        box-shadow: inset 0 0 0 1px rgba(0,0,0,0.04), 0 4px 12px rgba(0,0,0,0.08);
        display: flex;
        flex-direction: column;
        justify-content: space-between;
        padding: 8px 10px;
        transition: opacity 140ms var(--ease-livepaper, ease-out);
        background-image: radial-gradient(rgba(0,0,0,0.05) 0.7px, transparent 0.7px);
        background-size: 10px 10px;
      }
      .sol-vlen-mat.is-lifted {
        opacity: 0.18;
        border-style: dashed;
        border-color: var(--dc-border-strong, #1A1A1A);
      }
      .sol-vlen-mat-bar {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 6px;
        cursor: grab;
        user-select: none;
        touch-action: none;
      }
    `;
    document.head.appendChild(style);
    stylesInjected = true;
  }

  function ensureHost(container) {
    if (!container) return null;
    let host = container.querySelector('[data-io-view-host="1"]');
    if (!host) {
      host = document.createElement('div');
      host.className = 'sol-io-view-host';
      host.setAttribute('data-io-view-host', '1');
      container.appendChild(host);
    }
    return host;
  }

  function getDefaultBoundsFor(lensKind, appId) {
    const entries = LENS_CATALOG[appId] || [];
    const found = entries.find((e) => e.lensKind === lensKind);
    if (found && found.defaultBoundsPct) return { ...found.defaultBoundsPct };
    if (lensKind === 'paper_mat') return { x: 8, y: 16, w: 84, h: 24 };
    return { x: 4, y: 12, w: 92, h: 46 };
  }

  function getUiState(lensId, fallbackBounds) {
    if (!uiStateByLensId.has(lensId)) {
      uiStateByLensId.set(lensId, {
        collapsed: false,
        lifted: false,
        selectedNodeIdx: 0,
        draftText: null,
        noteDraft: '',
        boundsPct: normalizeBoundsPct(fallbackBounds)
      });
    }
    return uiStateByLensId.get(lensId);
  }

  /** Collects active lenses for `state.activeAppId` from both `localLenses` and `state.activeShims`. */
  function collectActiveLensesForState(state) {
    const appId = (state && state.activeAppId) || 'zoom';
    const result = [];
    const seenKeys = new Set();

    // 1. Declarative active view_transform shims from store
    if (state && state.activeShims) {
      Object.values(state.activeShims).forEach((entry) => {
        if (!entry || entry.appId !== appId) return;
        const shim = entry.tile && entry.tile.shim;
        if (!shim || shim.type !== 'view_transform') return;
        const cfg = Object.assign({}, shim.config || {}, entry.config || {});
        const lensKind = normalizeLensKind(cfg.lensKind);
        const id = `shim_${entry.tileId}`;
        const rawBounds = cfg.boundsPct || cfg.spatialBounds || (cfg.spatialPlacement && cfg.spatialPlacement.boundsPct);
        const bounds = normalizeBoundsPct(
          rawBounds,
          getDefaultBoundsFor(lensKind, appId)
        );
        const ui = getUiState(id, bounds);
        // If store updated spatial bounds externally (e.g. Draw-on-Glass), sync into UI state
        if (rawBounds) {
          ui.boundsPct = bounds;
        }
        seenKeys.add(`${appId}::${lensKind}`);
        result.push({
          id,
          tileId: entry.tileId,
          appId,
          lensKind,
          label: cfg.label || (entry.tile && entry.tile.label) || null,
          config: cfg,
          boundsPct: ui.boundsPct
        });
      });
    }

    // 2. Imperative lenses opened via toggleLens / createCustomLens
    localLenses.forEach((lens) => {
      if (lens.appId !== appId) return;
      // Avoid duplicate non-mat lens of same kind already shown by a shim
      if (lens.lensKind !== 'paper_mat' && seenKeys.has(`${appId}::${lens.lensKind}`)) return;
      const ui = getUiState(lens.id, lens.boundsPct);
      result.push({
        ...lens,
        boundsPct: ui.boundsPct
      });
    });

    return result;
  }

  function renderDecisionCardBody(lens, state, ui) {
    const em = (state && state.appData && state.appData.email) || { emails: [], activeEmailId: null };
    const activeEmail = (em.emails || []).find((m) => m.id === em.activeEmailId) || (em.emails && em.emails[0]) || null;
    const distilled = extractEmailDecision(activeEmail, {
      demoMode: Boolean(lens.config && lens.config.demoMode),
      bulletCount: lens.config && lens.config.bulletCount
    });
    if (distilled.empty) {
      return `
        <div class="sol-vlen-callout">
          <div class="sol-vlen-callout-label">No Live Screen Content</div>
          <div>${esc(distilled.decisionAsk)}</div>
        </div>
      `;
    }
    const currentDraft = ui.draftText != null ? ui.draftText : distilled.suggestedReply;

    return `
      <div class="sol-vlen-sub">${esc(distilled.from)} · ${esc(distilled.subject)}</div>
      <ul class="sol-vlen-list">
        ${distilled.bullets.map((b, i) => `
          <li><span class="sol-vlen-dot">${i + 1}.</span><span>${esc(b)}</span></li>
        `).join('')}
      </ul>
      <div class="sol-vlen-callout">
        <div class="sol-vlen-callout-label">Explicit Decision Ask</div>
        <div><strong>${esc(distilled.decisionAsk)}</strong></div>
      </div>
      <div>
        <div class="sol-vlen-callout-label">Suggested 1-Tap Draft Reply</div>
        <textarea class="sol-vlen-textarea" rows="2" data-vlen-draft="${esc(lens.id)}">${esc(currentDraft)}</textarea>
      </div>
      <div class="sol-vlen-actions">
        <button type="button" class="sol-vlen-btn is-primary" data-vlen-act="accept-draft" data-lens-id="${esc(lens.id)}">
          Accept &amp; Draft Reply
        </button>
        <button type="button" class="sol-vlen-btn" data-vlen-act="pin-todoist" data-lens-id="${esc(lens.id)}" data-todo-title="${esc(distilled.todoTitle)}">
          Pin to Todoist ↗
        </button>
      </div>
    `;
  }

  function renderContextBriefingBody(lens, state, ui) {
    const mem = readRachelMemory(lens.appId);
    const openCount = mem.commitments.filter((c) => !c.done).length;
    return `
      <div class="sol-vlen-callout">
        <div class="sol-vlen-callout-label">${esc(mem.lastSessionLabel)} · ${mem.connectedToVault ? 'Memory Vault Live' : 'Local Memory'}</div>
        <div><strong>${esc(mem.contact)}</strong> — ${esc(mem.summary)}</div>
      </div>
      <div>
        <div class="sol-vlen-callout-label">Open Commitments (${openCount})</div>
        <div style="display:flex;flex-direction:column;gap:4px;">
          ${mem.commitments.map((c) => `
            <div class="sol-vlen-commit ${c.done ? 'is-done' : ''}" data-vlen-act="toggle-commit" data-commit-id="${esc(c.id)}" data-lens-id="${esc(lens.id)}">
              <span class="sol-vlen-dot">${c.done ? '☑' : '☐'}</span>
              <span>${esc(c.text)}</span>
            </div>
          `).join('')}
        </div>
      </div>
      <div>
        <div class="sol-vlen-callout-label">Memory Highlights</div>
        <ul class="sol-vlen-list">
          ${mem.notes.slice(0, 3).map((n) => `
            <li><span class="sol-vlen-dot">·</span><span>${esc(n)}</span></li>
          `).join('')}
        </ul>
      </div>
      <form class="sol-vlen-note-form" data-vlen-note-form="${esc(lens.id)}">
        <input type="text" class="sol-vlen-input" data-vlen-note-input="${esc(lens.id)}" placeholder="Add note to Rachel's memory..." value="${esc(ui.noteDraft || '')}" />
        <button type="submit" class="sol-vlen-btn is-primary">Add Note</button>
      </form>
    `;
  }

  function renderRedlineDiffBody(lens, state) {
    const wordData = (state && state.appData && state.appData.word) || null;
    const diff = extractRedlineDiff(wordData, lens.config);
    if (diff.empty) {
      return `
        <div class="sol-vlen-callout">
          <div class="sol-vlen-callout-label">Monochrome Track Changes</div>
          <div>${esc(EMPTY_STATE_MESSAGE)}</div>
        </div>
      `;
    }
    const pendingCount = diff.clauses.filter((c) => c.status === 'pending').length;
    return `
      <div class="sol-vlen-sub">${esc(diff.docTitle)} · ${pendingCount} pending · <s>del</s> / <ins class="sol-vlen-ins">ins</ins></div>
      <div class="sol-taint-strip" style="margin-bottom:6px;">
        <span class="sol-taint-pill">${diff.writebackMode === 'ooxml_writeback' ? 'OOXML WRITEBACK' : 'READ-ONLY LENS'}</span>
        <span>${esc(diff.writebackLabel)}</span>
      </div>
      ${diff.clauses.map((c) => `
        <div class="sol-vlen-redline-card">
          <div class="sol-vlen-redline-head">
            <span><span class="sol-vlen-author-pill">${esc(c.authorTag)}</span> <strong>${esc(c.number)} · ${esc(c.heading)}</strong></span>
            <span>${esc(c.risk || c.status.toUpperCase())}</span>
          </div>
          <div>
            ${c.delText ? `<del class="sol-vlen-del">${esc(c.delText)}</del>` : ''}
            ${c.delText && c.insText ? ' → ' : ''}
            ${c.insText ? `<ins class="sol-vlen-ins">${esc(c.insText)}</ins>` : ''}
          </div>
          <div class="sol-vlen-actions">
            <button type="button" class="sol-vlen-btn ${c.status === 'accepted' ? 'is-primary' : ''}" data-vlen-act="redline-status" data-clause-id="${esc(c.id)}" data-status="accepted" data-lens-id="${esc(lens.id)}">
              ${c.status === 'accepted' ? 'Accepted ✓' : 'Accept'}
            </button>
            <button type="button" class="sol-vlen-btn ${c.status === 'rejected' ? 'is-primary' : ''}" data-vlen-act="redline-status" data-clause-id="${esc(c.id)}" data-status="rejected" data-lens-id="${esc(lens.id)}">
              ${c.status === 'rejected' ? 'Rejected ✕' : 'Reject'}
            </button>
          </div>
        </div>
      `).join('')}
      <div class="sol-vlen-actions">
        <button type="button" class="sol-vlen-btn is-primary" data-vlen-act="pipe-obligations" data-lens-id="${esc(lens.id)}" data-doc-title="${esc(diff.docTitle)}">
          Pipe Obligations → Calendar ↗
        </button>
      </div>
    `;
  }

  function renderConceptMapBody(lens, state, ui) {
    const isPdf = lens.appId === 'pdf_textbook' || (state && state.activeAppId === 'pdf_textbook');
    const doc = isPdf
      ? ((state && state.appData && state.appData.pdf_textbook) || {})
      : ((state && state.appData && state.appData.kindle) || {});
    const map = extractKindleConceptMap(doc, isPdf ? 'pdf_textbook' : 'kindle');
    const selIdx = clamp(ui.selectedNodeIdx || 0, 0, map.nodes.length - 1);
    const selected = map.nodes[selIdx];

    const svgEdges = map.edges.map((e) => {
      const a = map.nodes[e.from];
      const b = map.nodes[e.to];
      const mx = Math.round((a.x + b.x) / 2);
      const my = Math.round((a.y + b.y) / 2);
      return `
        <line x1="${a.x}" y1="${a.y}" x2="${b.x}" y2="${b.y}" stroke="currentColor" stroke-opacity="0.45" stroke-width="1.4" stroke-dasharray="3 2" />
        <text x="${mx}" y="${my - 2}" text-anchor="middle" font-size="7.2" font-family="var(--font-mono, monospace)" fill="currentColor" opacity="0.72">${esc(e.tag)}</text>
      `;
    }).join('');

    const svgNodes = map.nodes.map((node, idx) => {
      const isSel = idx === selIdx;
      const boxW = 114;
      const boxH = 26;
      const rx = node.x - boxW / 2;
      const ry = node.y - boxH / 2;
      return `
        <g class="sol-vlen-svg-node" data-vlen-node="${idx}" data-lens-id="${esc(lens.id)}">
          <rect x="${rx}" y="${ry}" width="${boxW}" height="${boxH}" rx="7"
            fill="${isSel ? 'var(--dc-active-bg, #1A1A1A)' : 'var(--dc-bg, #FFFFFF)'}"
            stroke="var(--dc-border-strong, #1A1A1A)" stroke-width="${isSel ? '2' : '1.2'}" />
          <text x="${node.x}" y="${node.y + 3.5}" text-anchor="middle" font-size="9.2" font-weight="600"
            font-family="var(--font-sans, sans-serif)"
            fill="${isSel ? 'var(--dc-active-ink, #FFFFFF)' : 'var(--dc-ink, #1A1A1A)'}">${esc(node.label)}</text>
        </g>
      `;
    }).join('');

    return `
      <div class="sol-vlen-sub">${esc(map.chapter)} · p.${esc(map.page)}</div>
      <div class="sol-vlen-svg-wrap">
        <svg class="sol-vlen-svg" viewBox="0 0 320 154" aria-label="Chapter concept map diagram">
          ${svgEdges}
          ${svgNodes}
        </svg>
      </div>
      <div class="sol-vlen-callout">
        <div class="sol-vlen-callout-label">Key Claim · ${esc(selected.label)} (Tap nodes above)</div>
        <div>${esc(selected.claim)}</div>
      </div>
      <div class="sol-vlen-actions">
        <button type="button" class="sol-vlen-btn is-primary" data-vlen-act="pipe-anki" data-lens-id="${esc(lens.id)}"
          data-claim="${esc(selected.claim)}" data-cloze="${esc(selected.clozeFront)}" data-citation="${esc(map.citation)}">
          Pipe to Anki ↗
        </button>
      </div>
    `;
  }

  function renderFreeBlocksBody(lens, state) {
    const cal = (state && state.appData && state.appData.calendar) || { events: [], dateLabel: 'Today' };
    const blocks = computeFreeBlocks(cal.events, { dayStartMin: 10 * 60, dayEndMin: 19 * 60 + 30, minBlockMin: 45 });

    return `
      <div class="sol-vlen-sub">${esc(cal.dateLabel || 'Today')} · Meeting clutter hidden · ${blocks.length} open focus window${blocks.length === 1 ? '' : 's'}</div>
      ${blocks.length === 0 ? `
        <div class="sol-vlen-callout">All deep-work windows today are reserved. Calm schedule locked.</div>
      ` : blocks.map((b) => `
        <div class="sol-vlen-row">
          <div>
            <div class="sol-vlen-slot-time">${esc(b.label)}</div>
            <div class="sol-vlen-sub">Uninterrupted Deep Work</div>
          </div>
          <button type="button" class="sol-vlen-btn is-primary" data-vlen-act="reserve-focus"
            data-lens-id="${esc(lens.id)}" data-start="${esc(b.startTime)}" data-dur="${b.durationMin}">
            Reserve Focus Block
          </button>
        </div>
      `).join('')}
    `;
  }

  function buildLensHtml(lens, state, ui) {
    const b = ui.boundsPct;
    const posStyle = `left:${b.x}%;top:${b.y}%;width:${b.w}%;${lens.lensKind === 'paper_mat' ? `height:${b.h}%;` : `max-height:${Math.max(b.h, 54)}%;`}`;

    if (lens.lensKind === 'paper_mat') {
      const label = lens.label || 'Paper Mat';
      return `
        <div class="sol-vlen-mat ${ui.lifted ? 'is-lifted' : ''}" data-lens-el="${esc(lens.id)}" style="${posStyle}">
          <div class="sol-vlen-mat-bar" data-vlen-drag="${esc(lens.id)}">
            <span class="sol-vlen-eyebrow"><span class="sol-vlen-badge">VIEW</span> ${esc(label)}</span>
            <div class="sol-vlen-head-actions">
              <button type="button" class="sol-vlen-iconbtn" data-vlen-act="lift-mat" data-lens-id="${esc(lens.id)}">
                ${ui.lifted ? 'Drop Mat' : 'Lift Mat'}
              </button>
              <button type="button" class="sol-vlen-iconbtn" data-vlen-act="close" data-lens-id="${esc(lens.id)}" aria-label="Dismiss Paper Mat">✕</button>
            </div>
          </div>
          <div class="sol-vlen-sub" style="font-family:var(--font-mono,monospace);font-size:9.5px;opacity:0.65;">
            ${ui.lifted ? 'Peeking underneath…' : 'Subtractive Stationery Mask · Drag to reposition'}
          </div>
        </div>
      `;
    }

    const titleMap = {
      decision_card: '3-Bullet Decision Card',
      context_briefing: 'Rachel · Personal Context Briefing',
      concept_map: lens.appId === 'pdf_textbook' ? 'PDF Section Concept Map' : 'Chapter Concept Map',
      free_blocks: 'Free Deep-Work Blocks',
      redline_diff: 'Monochrome Redline Diff Lens'
    };
    const title = lens.label || titleMap[lens.lensKind] || 'Sol:OS View Lens';

    let bodyHtml = '';
    if (!ui.collapsed) {
      if (lens.lensKind === 'decision_card') bodyHtml = renderDecisionCardBody(lens, state, ui);
      else if (lens.lensKind === 'context_briefing') bodyHtml = renderContextBriefingBody(lens, state, ui);
      else if (lens.lensKind === 'concept_map') bodyHtml = renderConceptMapBody(lens, state, ui);
      else if (lens.lensKind === 'free_blocks') bodyHtml = renderFreeBlocksBody(lens, state);
      else if (lens.lensKind === 'redline_diff') bodyHtml = renderRedlineDiffBody(lens, state);
    }

    return `
      <section class="sol-vlen-card ${ui.collapsed ? 'is-collapsed' : ''}" data-lens-el="${esc(lens.id)}" style="${posStyle}" aria-label="${esc(title)}">
        <header class="sol-vlen-head" data-vlen-drag="${esc(lens.id)}">
          <div class="sol-vlen-head-left">
            <div class="sol-vlen-eyebrow">
              <span class="sol-vlen-badge">VIEW</span>
              <span>${esc(lens.lensKind.replace('_', ' '))}</span>
            </div>
            <div class="sol-vlen-title">${esc(title)}</div>
          </div>
          <div class="sol-vlen-head-actions">
            <button type="button" class="sol-vlen-iconbtn" data-vlen-act="collapse" data-lens-id="${esc(lens.id)}" title="${ui.collapsed ? 'Expand lens' : 'Collapse lens'}">
              ${ui.collapsed ? '▾' : '▴'}
            </button>
            <button type="button" class="sol-vlen-iconbtn" data-vlen-act="close" data-lens-id="${esc(lens.id)}" title="Dismiss lens" aria-label="Dismiss lens">✕</button>
          </div>
        </header>
        ${ui.collapsed ? '' : `<div class="sol-vlen-body">${bodyHtml}</div>`}
      </section>
    `;
  }

  function rerender(api) {
    const activeApi = api || lastRenderRef.api;
    const container = lastRenderRef.container || (typeof document !== 'undefined' ? document.getElementById('dc1-shim-layer') : null);
    if (container && activeApi && typeof activeApi.getState === 'function') {
      renderActiveLenses(container, activeApi.getState(), activeApi);
    }
  }

  function bindHostEvents(host, activeLenses, state, api) {
    const byId = new Map(activeLenses.map((l) => [l.id, l]));

    // Dragging (60–120Hz smooth pointer tracking inside DC1 viewport)
    host.querySelectorAll('[data-vlen-drag]').forEach((handle) => {
      handle.addEventListener('pointerdown', (ev) => {
        if (ev.target.closest('button, input, textarea')) return;
        const lensId = handle.getAttribute('data-vlen-drag');
        const lens = byId.get(lensId);
        const cardEl = host.querySelector(`[data-lens-el="${cssEscape(lensId)}"]`);
        if (!lens || !cardEl) return;

        const hostRect = host.getBoundingClientRect();
        if (hostRect.width <= 0 || hostRect.height <= 0) return;

        const ui = getUiState(lensId, lens.boundsPct);
        const startX = ev.clientX;
        const startY = ev.clientY;
        const origX = ui.boundsPct.x;
        const origY = ui.boundsPct.y;

        cardEl.classList.add('is-dragging');
        if (handle.setPointerCapture) {
          try { handle.setPointerCapture(ev.pointerId); } catch (_) {}
        }

        const onMove = (moveEv) => {
          const dxPct = ((moveEv.clientX - startX) / hostRect.width) * 100;
          const dyPct = ((moveEv.clientY - startY) / hostRect.height) * 100;
          ui.boundsPct = normalizeBoundsPct({
            x: origX + dxPct,
            y: origY + dyPct,
            w: ui.boundsPct.w,
            h: ui.boundsPct.h
          });
          cardEl.style.left = `${ui.boundsPct.x}%`;
          cardEl.style.top = `${ui.boundsPct.y}%`;
        };

        const onUp = () => {
          cardEl.classList.remove('is-dragging');
          handle.removeEventListener('pointermove', onMove);
          handle.removeEventListener('pointerup', onUp);
          handle.removeEventListener('pointercancel', onUp);
          if (localLenses.has(lensId)) {
            localLenses.get(lensId).boundsPct = { ...ui.boundsPct };
          }
          if (lens.tileId && api && typeof api.applySpatialBounds === 'function') {
            api.applySpatialBounds(lens.tileId, { ...ui.boundsPct });
          }
        };

        handle.addEventListener('pointermove', onMove);
        handle.addEventListener('pointerup', onUp);
        handle.addEventListener('pointercancel', onUp);
      });
    });

    // Draft reply textarea binding
    host.querySelectorAll('[data-vlen-draft]').forEach((ta) => {
      ta.addEventListener('input', () => {
        const lid = ta.getAttribute('data-vlen-draft');
        const ui = getUiState(lid);
        ui.draftText = ta.value;
      });
    });

    // Rachel memory note input & form submit
    host.querySelectorAll('[data-vlen-note-input]').forEach((inp) => {
      inp.addEventListener('input', () => {
        const lid = inp.getAttribute('data-vlen-note-input');
        const ui = getUiState(lid);
        ui.noteDraft = inp.value;
      });
    });

    host.querySelectorAll('[data-vlen-note-form]').forEach((form) => {
      form.addEventListener('submit', (ev) => {
        ev.preventDefault();
        const lid = form.getAttribute('data-vlen-note-form');
        const ui = getUiState(lid);
        const text = String(ui.noteDraft || '').trim();
        if (!text) return;

        const stamped = `Just now · ${text}`;
        localMemoryNotes.unshift(stamped);
        ui.noteDraft = '';

        if (global.SolOSIOOutput && typeof global.SolOSIOOutput.addMemoryEntry === 'function') {
          try {
            global.SolOSIOOutput.addMemoryEntry({
              entity: 'Rachel · Executive Coach',
              type: 'person',
              appId: (state && state.activeAppId) || 'zoom',
              summary: stamped,
              content: text,
              tags: ['rachel', 'coaching', 'zoom']
            });
          } catch (_) {}
        }
        if (api && typeof api.addDrawerNote === 'function') {
          api.addDrawerNote('notes_zoom_session', `Rachel Memory: ${text}`);
        }
        if (api && typeof api.showToast === 'function') {
          api.showToast("Saved note to Rachel's Personal Memory");
        }
        rerender(api);
      });
    });

    // Kindle Concept Map interactive node selection
    host.querySelectorAll('[data-vlen-node]').forEach((g) => {
      g.addEventListener('click', () => {
        const lid = g.getAttribute('data-lens-id');
        const idx = parseInt(g.getAttribute('data-vlen-node'), 10) || 0;
        const ui = getUiState(lid);
        ui.selectedNodeIdx = idx;
        rerender(api);
      });
    });

    // Click actions
    host.querySelectorAll('[data-vlen-act]').forEach((btn) => {
      btn.addEventListener('click', (ev) => {
        ev.stopPropagation();
        const act = btn.getAttribute('data-vlen-act');
        const lid = btn.getAttribute('data-lens-id');
        const lens = byId.get(lid);
        const ui = getUiState(lid, lens && lens.boundsPct);

        if (act === 'close') {
          closeLens(lid, api);
          return;
        }
        if (act === 'collapse') {
          ui.collapsed = !ui.collapsed;
          rerender(api);
          return;
        }
        if (act === 'lift-mat') {
          ui.lifted = !ui.lifted;
          rerender(api);
          return;
        }
        if (act === 'toggle-commit') {
          const cid = btn.getAttribute('data-commit-id');
          const found = localCommitments.find((c) => c.id === cid);
          if (found) found.done = !found.done;
          rerender(api);
          return;
        }
        if (act === 'accept-draft') {
          const em = state && state.appData && state.appData.email;
          const activeEmail = em && ((em.emails || []).find((m) => m.id === em.activeEmailId) || (em.emails && em.emails[0]));
          const distilled = extractEmailDecision(activeEmail);
          const replyText = (ui.draftText != null ? ui.draftText : distilled.suggestedReply).trim();
          if (api && typeof api.updateAppData === 'function') {
            api.updateAppData('email', (emailData) => {
              emailData.draftReply = replyText;
              emailData.composeOpen = true;
            });
          }
          if (api && typeof api.showToast === 'function') {
            api.showToast('Draft reply populated in Email composer');
          }
          // Collapse lens to pill so user sees the live populated composer immediately
          ui.collapsed = true;
          rerender(api);
          return;
        }
        if (act === 'pin-todoist') {
          const todoTitle = btn.getAttribute('data-todo-title') || 'Follow up on email decision';
          // Route through Visual Staging Sheet (P0-SEC-3) instead of unstaged direct write
          if (global.SolOSIOOutput && typeof global.SolOSIOOutput.openPipeStudio === 'function') {
            try {
              global.SolOSIOOutput.openPipeStudio(
                {
                  pipeId: 'email_to_calendar_todoist',
                  sourceApp: 'email',
                  sinks: ['todoist'],
                  tasks: [{ selected: true, title: todoTitle, due: 'Today', priority: 1 }],
                  memoryNote: `Email Decision Card → Todoist: ${todoTitle}`
                },
                api
              );
              return;
            } catch (_) {}
          }
          if (api && typeof api.updateAppData === 'function') {
            api.updateAppData('todoist', (td) => {
              td.tasks.unshift({
                id: 't_vlen_' + Date.now().toString(36),
                title: todoTitle,
                due: 'Today',
                meta: 'Today · From Email Decision Card',
                priority: 1,
                done: false
              });
            });
          }
          if (api && typeof api.showToast === 'function') {
            api.showToast('Pinned email decision to Todoist (P1 Today)');
          }
          return;
        }
        if (act === 'pipe-anki') {
          const claim = btn.getAttribute('data-claim') || '';
          const cloze = btn.getAttribute('data-cloze') || claim;
          const citation = btn.getAttribute('data-citation') || 'Kindle';
          if (global.SolOSIOOutput && typeof global.SolOSIOOutput.openPipeStudio === 'function') {
            try {
              global.SolOSIOOutput.openPipeStudio(
                { pipeId: 'kindle_to_anki', front: cloze, back: `${claim} (${citation})`, citation },
                api
              );
              return;
            } catch (_) {}
          }
          if (api && typeof api.updateAppData === 'function') {
            api.updateAppData('anki', (an) => {
              an.cards.unshift({
                front: cloze,
                back: `${claim} — ${citation}`
              });
              an.due = (an.due || 0) + 1;
            });
          }
          if (api && typeof api.showToast === 'function') {
            api.showToast('Piped Concept Map claim to Anki deck');
          }
          return;
        }
        if (act === 'redline-status') {
          const cid = btn.getAttribute('data-clause-id');
          const nextStatus = btn.getAttribute('data-status') || 'accepted';
          if (api && typeof api.updateAppData === 'function') {
            api.updateAppData('word', (w) => {
              if (!w || !Array.isArray(w.clauses)) return;
              const found = w.clauses.find((c) => c.id === cid);
              if (found) found.status = nextStatus;
            });
          }
          if (api && typeof api.showToast === 'function') {
            api.showToast(`Previewed · Local review marked "${nextStatus}" (read-only — no .docx OOXML writeback)`, 'Previewed');
          }
          rerender(api);
          return;
        }
        if (act === 'pipe-obligations') {
          const docTitle = btn.getAttribute('data-doc-title') || 'Word Contract Redline';
          if (global.SolOSIOOutput && typeof global.SolOSIOOutput.openPipeStudio === 'function') {
            try {
              global.SolOSIOOutput.openPipeStudio(
                {
                  pipeId: 'email_to_calendar_todoist',
                  sourceApp: 'word',
                  sinks: ['calendar', 'todoist'],
                  calendarBlock: {
                    title: `Redline Review · ${docTitle}`,
                    time: '15:00',
                    duration: '45m',
                    location: 'Word Track Changes · Sol:OS Pipe'
                  },
                  tasks: [
                    {
                      selected: true,
                      title: `Resolve §4.2 SLA & §7.1 Liability Cap (${docTitle})`,
                      due: 'Today',
                      priority: 1
                    }
                  ],
                  memoryNote: `Word Redline Diff (${docTitle}): staged SLA & liability cap review.`
                },
                api
              );
              return;
            } catch (_) {}
          }
          if (api && typeof api.showToast === 'function') {
            api.showToast(`Staged obligations from ${docTitle}`);
          }
          return;
        }
        if (act === 'reserve-focus') {
          const startTime = btn.getAttribute('data-start') || '10:30';
          const dur = parseInt(btn.getAttribute('data-dur'), 10) || 90;
          if (api && typeof api.updateAppData === 'function') {
            api.updateAppData('calendar', (cal) => {
              const newEv = {
                id: 'e_focus_' + Date.now().toString(36),
                time: startTime,
                duration: `${dur}m`,
                title: 'Deep Work · Focus Block',
                location: 'Sol:OS Free-Blocks Lens',
                past: false
              };
              cal.events.push(newEv);
              cal.events.sort((a, b) => parseClockMinutes(a.time) - parseClockMinutes(b.time));
            });
          }
          if (api && typeof api.showToast === 'function') {
            api.showToast(`Reserved ${startTime} (${dur}m) Deep Work block in Calendar`);
          }
          rerender(api);
        }
      });
    });
  }

  /**
   * Prunes non-pinned imperative lenses for exited apps when `autoOffOnAppExit` is enabled.
   */
  function pruneImperativeLensesOnAppSwitch(nextAppId, autoOffOnAppExit) {
    if (!nextAppId) return;
    if (lastRenderedAppId && lastRenderedAppId !== nextAppId && autoOffOnAppExit !== false) {
      Array.from(localLenses.values()).forEach((lens) => {
        if (lens.appId !== nextAppId && !lens.pinned) {
          localLenses.delete(lens.id);
          uiStateByLensId.delete(lens.id);
        }
      });
    }
    lastRenderedAppId = nextAppId;
  }

  /**
   * Renders all active View-Transform Lenses inside `container` (typically `#dc1-shim-layer`).
   * Safe to call on every reactive store emission — preserves sibling shims cleanly.
   */
  function renderActiveLenses(container, state, api) {
    injectStylesOnce();
    if (!container) return [];
    lastRenderRef = { container, api };

    const activeAppId = (state && state.activeAppId) || 'zoom';
    const autoOff = !(state && state.prefs && state.prefs.autoOffOnAppExit === false);
    pruneImperativeLensesOnAppSwitch(activeAppId, autoOff);

    const host = ensureHost(container);
    const active = collectActiveLensesForState(state);
    if (!active.length) {
      host.innerHTML = '';
      return [];
    }

    host.innerHTML = active.map((lens) => {
      const ui = getUiState(lens.id, lens.boundsPct);
      return buildLensHtml(lens, state, ui);
    }).join('');

    bindHostEvents(host, active, state, api);
    return active;
  }

  /**
   * Toggles a built-in View Lens for `appId` (optionally positioned at `customBounds` from Draw on Glass).
   * Returns the created lens record when turned ON, or `null` when toggled OFF.
   */
  function toggleLens(lensKind, appId, api, customBounds) {
    const kind = normalizeLensKind(lensKind);
    const targetApp = appId || (api && api.getState && api.getState().activeAppId) || 'zoom';

    // Check if an identical local lens is already active (when no customBounds override was passed)
    const existing = Array.from(localLenses.values()).find(
      (l) => l.appId === targetApp && l.lensKind === kind && !l.isCustomMulti
    );
    if (existing && !customBounds) {
      localLenses.delete(existing.id);
      uiStateByLensId.delete(existing.id);
      rerender(api);
      if (api && typeof api.showToast === 'function') {
        api.showToast(`Closed ${existing.label || kind.replace('_', ' ')} lens`);
      }
      return null;
    }

    if (existing && customBounds) {
      const nextBounds = normalizeBoundsPct(customBounds, existing.boundsPct);
      existing.boundsPct = nextBounds;
      const ui = getUiState(existing.id, nextBounds);
      ui.boundsPct = nextBounds;
      ui.collapsed = false;
      rerender(api);
      return existing;
    }

    const catalogEntry = (LENS_CATALOG[targetApp] || []).find((c) => c.lensKind === kind);
    const id = `vlen_${targetApp}_${kind}`;
    const bounds = normalizeBoundsPct(customBounds, getDefaultBoundsFor(kind, targetApp));
    const record = {
      id,
      appId: targetApp,
      lensKind: kind,
      label: catalogEntry ? catalogEntry.title : kind.replace('_', ' '),
      boundsPct: bounds,
      config: {}
    };

    localLenses.set(id, record);
    uiStateByLensId.set(id, {
      collapsed: false,
      lifted: false,
      selectedNodeIdx: 0,
      draftText: null,
      noteDraft: '',
      boundsPct: bounds
    });

    if (api && typeof api.setShadeOpen === 'function') {
      api.setShadeOpen(false);
    }
    if (api && typeof api.showToast === 'function') {
      api.showToast(`View Lens active: ${record.label}`);
    }
    rerender(api);
    return record;
  }

  /**
   * Creates a custom View Lens or Subtractive Paper Mat (e.g. drawn via "Draw on Glass").
   * `config`: `{ lensKind?, appId?, label?, boundsPct?, config? }`
   */
  function createCustomLens(config, api) {
    const cfg = config || {};
    const kind = cfg.lensKind ? normalizeLensKind(cfg.lensKind) : 'paper_mat';
    const targetApp = cfg.appId || (api && api.getState && api.getState().activeAppId) || 'zoom';
    const bounds = normalizeBoundsPct(cfg.boundsPct || cfg.bounds, getDefaultBoundsFor(kind, targetApp));
    const id = cfg.id || `vlen_custom_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`;

    const record = {
      id,
      appId: targetApp,
      lensKind: kind,
      label: cfg.label || (kind === 'paper_mat' ? 'Custom Paper Mat' : kind.replace('_', ' ')),
      boundsPct: bounds,
      isCustomMulti: kind === 'paper_mat',
      config: cfg.config || {}
    };

    localLenses.set(id, record);
    uiStateByLensId.set(id, {
      collapsed: false,
      lifted: false,
      selectedNodeIdx: 0,
      draftText: null,
      noteDraft: '',
      boundsPct: bounds
    });

    if (api && typeof api.showToast === 'function') {
      api.showToast(`Placed ${record.label} (${Math.round(bounds.w)}% × ${Math.round(bounds.h)}%)`);
    }
    rerender(api);
    return record;
  }

  function closeLens(lensId, api) {
    if (!lensId) return;
    if (lensId.startsWith('shim_') && api && typeof api.setShimActive === 'function') {
      const tileId = lensId.slice(5);
      const st = api.getState && api.getState();
      const entry = st && st.activeShims && st.activeShims[tileId];
      api.setShimActive(tileId, false, entry ? entry.appId : undefined);
    }
    localLenses.delete(lensId);
    uiStateByLensId.delete(lensId);
    rerender(api);
  }

  function closeAllLenses(appId, api) {
    Array.from(localLenses.values()).forEach((l) => {
      if (!appId || l.appId === appId) {
        localLenses.delete(l.id);
        uiStateByLensId.delete(l.id);
      }
    });
    rerender(api);
  }

  function getActiveLenses(appId) {
    const all = Array.from(localLenses.values());
    return appId ? all.filter((l) => l.appId === appId) : all;
  }

  function isLensActive(lensKind, appId) {
    return Array.from(localLenses.values()).some(
      (l) => l.lensKind === lensKind && (!appId || l.appId === appId)
    );
  }

  function getLensCatalogForApp(appId) {
    const aid = String(appId || 'zoom').toLowerCase();
    const list = LENS_CATALOG[aid] || [
      {
        lensKind: 'paper_mat',
        title: 'Universal Paper Mat',
        shortLabel: 'Paper Mat',
        description: 'Opaque monochrome stationery mask hiding noisy UI chrome.',
        defaultBoundsPct: { x: 8, y: 16, w: 84, h: 24 }
      }
    ];
    return list.map((item) => ({
      ...item,
      defaultBoundsPct: { ...item.defaultBoundsPct }
    }));
  }

  const SolOSIOView = {
    LENS_KINDS,
    EMPTY_STATE_MESSAGE,
    normalizeLensKind,
    renderActiveLenses,
    toggleLens,
    createCustomLens,
    getLensCatalogForApp,
    getActiveLenses,
    closeLens,
    closeAllLenses,
    isLensActive,
    computeFreeBlocks,
    extractEmailDecision,
    extractKindleConceptMap,
    extractRedlineDiff
  };

  if (typeof global !== 'undefined') {
    global.SolOSIOView = SolOSIOView;
    if (typeof global.addEventListener === 'function') {
      global.addEventListener('solos:memory-updated', () => {
        rerender();
      });
    }
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = SolOSIOView;
  }
})(typeof window !== 'undefined' ? window : globalThis);
