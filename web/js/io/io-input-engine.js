/**
 * Sol:OS Pillar 1 — Universal New Input Layer Engine (Web LivePaper Simulator)
 *
 * Exposes `window.SolOSIOInput`:
 *   - openVoiceCommander(api, appId, presetTranscript?)
 *   - openBulkLasso(api, appId)
 *   - parseVoiceCommand(text, appId)
 *   - buildBatchLassoPlan(appId, items, batchAction)
 *   - buildMacroPlan(appId, macroId)
 *   - executePlan(plan, api)
 *   - undoLastPlan(api)
 *   - getExampleCommands(appId)
 *   - close()
 *   - isOpen()
 *
 * Hardware invariants: Daylight DC1 LivePaper 60-120Hz reflective LCD, strict 8-bit grayscale
 * (--os-0..--os-1000, ZERO color accents), instant keyboard shortcuts (<Esc>, <Enter>), ZERO EPD hacks.
 */
(function (global) {
  'use strict';

  const BANK_SEGMENT_RE = /(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank)([._-]|$)|banking/i;
  const RESTRICTED_PACKAGES = [
    'chase', 'wellsfargo', 'bofa', 'bankofamerica', 'citi', 'citibank', 'capitalone',
    'amex', 'usbank', 'allybank', 'sofibank', 'hsbc', 'barclays', 'truist', 'mercury.bank',
    'venmo', 'cashapp', 'paypal', 'robinhood', 'coinbase', 'schwab', 'fidelity', 'vanguard',
    '1password', 'onepassword', 'password', 'passkey', 'bitwarden', 'lastpass', 'dashlane',
    'keepass', 'proton.android.pass', 'authenticator', 'authy', 'duo.mobile', 'yubico',
    'aegis', 'totp', '2fa', 'mychart', 'healthconnect', 'betterhelp', 'talkspace',
    'permissioncontroller', 'packageinstaller', 'gms.auth', 'systemui.keyguard',
    'wallet', 'keychain', 'settings.security'
  ];

  const APP_META = {
    calendar: { name: 'Calendar', pkg: 'com.google.android.calendar', noun: 'event' },
    todoist: { name: 'Todoist', pkg: 'com.todoist', noun: 'task' },
    email: { name: 'Email', pkg: 'com.google.android.gm', noun: 'email' },
    spotify: { name: 'Spotify', pkg: 'com.spotify.music', noun: 'track' },
    zoom: { name: 'Zoom', pkg: 'us.zoom.videomeetings', noun: 'session' },
    kindle: { name: 'Kindle', pkg: 'com.amazon.kindle', noun: 'highlight' },
    chatgpt: { name: 'ChatGPT', pkg: 'com.openai.chatgpt', noun: 'message' },
    anki: { name: 'Anki', pkg: 'com.ichi2.anki', noun: 'card' }
  };

  const EXAMPLE_COMMANDS = {
    calendar: [
      'Move afternoon non-urgent blocks to tomorrow & ping Rachel',
      "Push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late",
      'Running 5m late — update note and start 5m countdown'
    ],
    todoist: [
      'Add 2 tasks and defer overdue',
      "Add 'buy oats' tomorrow p2 and 'review deck' Friday",
      'Defer low-priority tasks to Friday'
    ],
    email: [
      'Archive newsletters and draft reply to Rachel',
      'Mark newsletters read and tag Daylight Systems VIP',
      "Draft reply to Rachel confirming tonight's 8pm call"
    ],
    spotify: [
      'Queue focus playlist and set 20m sleep fade',
      'Set playback speed to 1.5x and like current track',
      'Set 15m sleep fade'
    ],
    zoom: [
      "Bookmark this moment and add 'send Q2 memo' tomorrow p1",
      "Let Rachel know I'm 5m late and start 5m countdown"
    ],
    kindle: [
      'Save current highlight to Anki and set 20m reading timer'
    ],
    chatgpt: [
      'Summarize thread into 3 concise decisions and pipe to notes'
    ],
    anki: [
      'Defer hard cards to tomorrow and set 15m session cap'
    ]
  };

  const undoStack = [];
  let activeOverlayEl = null;
  let activeUndoBarEl = null;
  let undoBarTimer = null;
  let activeKeyHandler = null;
  let activeRecognition = null;
  let waveAnimFrame = null;
  let listening = false;
  let stylesInjected = false;

  // ---------------------------------------------------------------------------
  // Utility Helpers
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

  function resolveAppId(appIdOrPkg) {
    const s = String(appIdOrPkg || 'calendar').trim().toLowerCase();
    if (APP_META[s]) return s;
    if (s.includes('calendar')) return 'calendar';
    if (s.includes('todoist')) return 'todoist';
    if (s.includes('gm') || s.includes('mail')) return 'email';
    if (s.includes('spotify')) return 'spotify';
    if (s.includes('zoom')) return 'zoom';
    if (s.includes('kindle')) return 'kindle';
    if (s.includes('openai') || s.includes('chatgpt')) return 'chatgpt';
    if (s.includes('anki')) return 'anki';
    return 'calendar';
  }

  function isRestrictedPackage(pkgOrApp) {
    const s = String(pkgOrApp || '').toLowerCase();
    if (!s) return false;
    if (BANK_SEGMENT_RE.test(s)) return true;
    return RESTRICTED_PACKAGES.some((tok) => s.includes(tok));
  }

  function capWord(s) {
    if (!s) return '';
    return s.split(/\s+/).map((w) => (w ? w[0].toUpperCase() + w.slice(1).toLowerCase() : '')).join(' ');
  }

  function extractTimeCutoff(lower) {
    const m = lower.match(/\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b/i);
    if (m) return `${m[1]}:${m[2] || '00'} ${m[3].toUpperCase()}`;
    if (lower.includes('afternoon')) return '12:00 PM';
    if (lower.includes('evening')) return '5:00 PM';
    return '3:00 PM';
  }

  function parseTimeToMinutes(timeStr) {
    const s = String(timeStr || '').trim();
    if (!s) return null;
    const ampm = s.match(/^(\d{1,2})(?::(\d{2}))?\s*(am|pm)$/i);
    if (ampm) {
      let h = parseInt(ampm[1], 10);
      const m = parseInt(ampm[2] || '0', 10);
      const mer = ampm[3].toLowerCase();
      if (mer === 'pm' && h < 12) h += 12;
      if (mer === 'am' && h === 12) h = 0;
      return h * 60 + m;
    }
    const hhmm = s.match(/^(\d{1,2}):(\d{2})$/);
    if (hhmm) {
      return parseInt(hhmm[1], 10) * 60 + parseInt(hhmm[2], 10);
    }
    return null;
  }

  function extractTargetDay(lower, fallback) {
    const m = String(lower || '').match(/\b(today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday|next week)\b/i);
    return m ? capWord(m[1]) : (fallback || 'Tomorrow');
  }

  function extractPriority(text, fallback) {
    const m = String(text || '').match(/\bp([1-4])\b/i);
    if (m) return Number(m[1]);
    if (/urgent/i.test(text || '')) return 1;
    return Number(fallback || 4);
  }

  function extractRecipient(raw, fallback) {
    const m = String(raw || '').match(/(?:let|ping|tell|notify|text|message|email|reply to)\s+([A-Za-z]{2,24})/i);
    if (m && !['me', 'us', 'him', 'her', 'all', 'know'].includes(m[1].toLowerCase())) {
      return capWord(m[1]);
    }
    return fallback || 'Rachel';
  }

  function extractLateMinutes(lower) {
    const m = String(lower || '').match(/\b(\d{1,2})\s*(?:m|min|mins|minute|minutes)\s*(?:late|behind)?\b/i);
    return m ? Number(m[1]) : 5;
  }

  function getExampleCommands(appId) {
    const id = resolveAppId(appId);
    return (EXAMPLE_COMMANDS[id] || EXAMPLE_COMMANDS.calendar).slice();
  }

  // ---------------------------------------------------------------------------
  // Deterministic Natural-Language Parser (`parseVoiceCommand`)
  // ---------------------------------------------------------------------------

  function parseVoiceCommand(text, appId) {
    const clean = String(text || '').trim();
    const resolvedId = resolveAppId(appId);
    const meta = APP_META[resolvedId] || APP_META.calendar;
    const planId = 'plan_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 6);

    if (isRestrictedPackage(appId)) {
      return {
        planId,
        modality: 'voice_commander',
        transcript: clean,
        targetAppId: resolvedId,
        targetPackage: String(appId),
        summary: 'Blocked by Sol:OS banking/auth safety policy',
        overallConfidence: 1.0,
        maxCapabilityTier: 3,
        blockedBySafetyPolicy: true,
        safetyReason: 'Automated input mutations are hard-blocked on banking & credential apps.',
        steps: []
      };
    }

    if (!clean) {
      return {
        planId,
        modality: 'voice_commander',
        transcript: '',
        targetAppId: resolvedId,
        targetPackage: meta.pkg,
        summary: 'Speak or tap a preset command to stage actions',
        overallConfidence: 0,
        maxCapabilityTier: 0,
        blockedBySafetyPolicy: false,
        safetyReason: '',
        steps: []
      };
    }

    const lower = clean.toLowerCase();
    const steps = [];
    const addStep = (step) => {
      steps.push(Object.assign({
        id: `step_${steps.length + 1}`,
        enabled: true,
        reversible: true,
        requiresConfirmation: step.capabilityTier >= 2,
        targetAppId: resolvedId,
        targetPackage: meta.pkg
      }, step));
    };

    const looksCalendar = resolvedId === 'calendar'
      || /\b(reschedule|afternoon|after \d|non-urgent|running \d*m?\s*late|blocks?)\b/i.test(lower);
    const looksTodoist = resolvedId === 'todoist'
      || /^(?:add)\b|\badd\s+['"2]|\btasks?\b|\boverdue\b/i.test(lower);
    const looksEmail = resolvedId === 'email'
      || /\b(newsletter|archive|draft reply|mark .* read|inbox|vip)\b/i.test(lower);
    const looksSpotify = resolvedId === 'spotify'
      || /\b(playlist|sleep fade|sleep timer|queue |playback speed)\b/i.test(lower);
    const looksZoom = resolvedId === 'zoom' || /\b(bookmark|mute mic)\b/i.test(lower);
    const looksKindle = resolvedId === 'kindle' || /\b(highlight|reading timer)\b/i.test(lower);
    const looksAnki = resolvedId === 'anki' || /\b(anki|hard cards|session cap|cloze)\b/i.test(lower);
    const looksChatGpt = resolvedId === 'chatgpt' || /\b(summarize|prompt)\b/i.test(lower);

    // 1. Calendar intents
    if (looksCalendar) {
      if (/\b(push|move|reschedule|defer)\b/i.test(lower)
        && /\b(after|afternoon|block|non-urgent|non urgent|meeting|everything)\b/i.test(lower)) {
        const cutoffTime = extractTimeCutoff(lower);
        const targetDay = extractTargetDay(lower, 'Tomorrow');
        const nonUrgentOnly = /non[-\s]?urgent|optional/i.test(lower);
        addStep({
          action: 'reschedule_events',
          targetAppId: 'calendar',
          targetPackage: APP_META.calendar.pkg,
          preview: `Move ${nonUrgentOnly ? 'non-urgent blocks' : 'events'} after ${cutoffTime} → ${targetDay}`,
          confidence: 0.95,
          capabilityTier: 2,
          params: { cutoffTime, targetDay, filter: nonUrgentOnly ? 'non_urgent' : 'all_after_cutoff' }
        });
      }

      if (/\b(let|ping|tell|notify)\b/i.test(lower) || /\b(late)\b/i.test(lower)) {
        if (/\b(let|ping|tell|notify)\b/i.test(lower)) {
          const recipient = extractRecipient(clean, 'Rachel');
          const eta = extractLateMinutes(lower);
          const message = lower.includes('late')
            ? `Running ${eta}m late — joining right away!`
            : `Shifted non-urgent afternoon blocks — still on for our session!`;
          addStep({
            action: 'send_quick_ping',
            targetAppId: 'email',
            targetPackage: APP_META.email.pkg,
            preview: `Ping ${recipient}: "${message}"`,
            confidence: 0.94,
            capabilityTier: 2,
            params: { recipient, message, etaMinutes: String(eta) }
          });
        }
        if (/\b(update note|running)\b/i.test(lower)) {
          const eta = extractLateMinutes(lower);
          addStep({
            action: 'update_event_note',
            targetAppId: 'calendar',
            targetPackage: APP_META.calendar.pkg,
            preview: `Update active Calendar event note (+${eta}m ETA)`,
            confidence: 0.92,
            capabilityTier: 2,
            params: { note: `+${eta}m ETA sent via Sol:OS Voice`, shiftMinutes: String(eta) }
          });
        }
        if (/\b(countdown|late)\b/i.test(lower)) {
          const eta = extractLateMinutes(lower);
          addStep({
            action: 'start_countdown_pill',
            targetAppId: 'calendar',
            targetPackage: APP_META.calendar.pkg,
            preview: `Pin ${eta}:00 live countdown pill in top status margin`,
            confidence: 0.94,
            capabilityTier: 0,
            requiresConfirmation: false,
            params: { minutes: String(eta), label: `ETA · ${eta}m` }
          });
        }
      }
    }

    // 2. Todoist intents
    if (looksTodoist) {
      const quotedRegex = /['"\u2018\u2019\u201C\u201D]([^'"\u2018\u2019\u201C\u201D]{2,96})['"\u2018\u2019\u201C\u201D]\s*([^,'"&;]{0,42})?/g;
      let m;
      let quotedCount = 0;
      while ((m = quotedRegex.exec(clean)) !== null) {
        const title = m[1].trim();
        const trailing = (m[2] || '').trim();
        const due = extractTargetDay(trailing.toLowerCase(), 'Today');
        const priority = extractPriority(trailing, 4);
        addStep({
          action: 'create_task',
          targetAppId: 'todoist',
          targetPackage: APP_META.todoist.pkg,
          preview: `Add Todoist task: "${title}" (${due} · P${priority})`,
          confidence: 0.96,
          capabilityTier: 2,
          requiresConfirmation: false,
          params: { title, due, priority: String(priority) }
        });
        quotedCount++;
      }

      if (quotedCount === 0 && /\badd\s+(?:2|two)\s+tasks?\b/i.test(lower)) {
        [
          { title: 'Buy oats', due: 'Tomorrow', priority: '2' },
          { title: 'Review deck', due: 'Friday', priority: '3' }
        ].forEach((p) => {
          addStep({
            action: 'create_task',
            targetAppId: 'todoist',
            targetPackage: APP_META.todoist.pkg,
            preview: `Add Todoist task: "${p.title}" (${p.due} · P${p.priority})`,
            confidence: 0.93,
            capabilityTier: 2,
            requiresConfirmation: false,
            params: p
          });
        });
        quotedCount = 2;
      }

      if (quotedCount === 0 && /\badd(?:\s+task)?\s+/i.test(lower) && !/\bbookmark\b/i.test(lower)) {
        let body = clean.replace(/^.*?\badd(?:\s+task)?\s+/i, '').trim();
        body = body.split(/\s+and\s+defer\b/i)[0].trim();
        const due = extractTargetDay(body.toLowerCase(), 'Today');
        const priority = extractPriority(body, 2);
        const title = body
          .replace(/\b(today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b/gi, '')
          .replace(/\bp[1-4]\b/gi, '')
          .replace(/\s{2,}/g, ' ')
          .trim();
        if (title) {
          addStep({
            action: 'create_task',
            targetAppId: 'todoist',
            targetPackage: APP_META.todoist.pkg,
            preview: `Add Todoist task: "${title}" (${due} · P${priority})`,
            confidence: 0.9,
            capabilityTier: 2,
            requiresConfirmation: false,
            params: { title, due, priority: String(priority) }
          });
        }
      }

      if (/\bdefer\b/i.test(lower) && /\b(overdue|low[-\s]?priority|tasks?)\b/i.test(lower)) {
        const afterDefer = lower.slice(lower.indexOf('defer'));
        const targetDay = extractTargetDay(afterDefer, 'Tomorrow');
        const filter = lower.includes('overdue') ? 'overdue' : 'low_priority';
        addStep({
          action: 'defer_overdue_tasks',
          targetAppId: 'todoist',
          targetPackage: APP_META.todoist.pkg,
          preview: `Defer ${filter === 'overdue' ? 'overdue' : 'low-priority'} Todoist tasks → ${targetDay}`,
          confidence: 0.94,
          capabilityTier: 2,
          params: { filter, targetDay }
        });
      }
    }

    // 3. Email intents
    if (looksEmail) {
      if (/\barchive\b/i.test(lower)) {
        const filter = lower.includes('newsletter') ? 'newsletters' : 'non_vip';
        addStep({
          action: 'archive_emails',
          targetAppId: 'email',
          targetPackage: APP_META.email.pkg,
          preview: `Archive ${filter === 'newsletters' ? 'newsletter threads' : 'non-VIP emails'}`,
          confidence: 0.95,
          capabilityTier: 2,
          params: { filter }
        });
      } else if (/\bmark\b.*\bread\b/i.test(lower)) {
        addStep({
          action: 'mark_emails_read',
          targetAppId: 'email',
          targetPackage: APP_META.email.pkg,
          preview: 'Mark newsletter & matching emails as read',
          confidence: 0.93,
          capabilityTier: 2,
          requiresConfirmation: false,
          params: { filter: lower.includes('newsletter') ? 'newsletters' : 'all_unread' }
        });
      }

      if (/\btag\b.*\bvip\b/i.test(lower)) {
        const sender = lower.includes('daylight') ? 'Daylight Systems' : 'Rachel Kim';
        addStep({
          action: 'tag_vip',
          targetAppId: 'email',
          targetPackage: APP_META.email.pkg,
          preview: `Tag ${sender} as VIP ★`,
          confidence: 0.92,
          capabilityTier: 2,
          requiresConfirmation: false,
          params: { sender, tag: 'VIP' }
        });
      }

      if (/\bdraft reply\b|\breply to\b/i.test(lower)) {
        const recipient = extractRecipient(clean, 'Rachel');
        const body = /8pm|tonight/i.test(lower)
          ? `Hi ${recipient}, confirmed for tonight's 8pm session — bringing one clear Q2 product decision.`
          : `Hi ${recipient}, thanks for the note — confirmed and looking forward to connecting!`;
        addStep({
          action: 'draft_reply',
          targetAppId: 'email',
          targetPackage: APP_META.email.pkg,
          preview: `Stage calm draft reply to ${recipient}`,
          confidence: 0.95,
          capabilityTier: 0,
          requiresConfirmation: false,
          params: { recipient, body }
        });
      }
    }

    // 4. Spotify intents
    if (looksSpotify) {
      if (/\b(queue|playlist|focus)\b/i.test(lower)) {
        const playlist = lower.includes('ambient') ? 'Ambient Deep Work' : 'Calm Focus Playlist';
        addStep({
          action: 'queue_playlist',
          targetAppId: 'spotify',
          targetPackage: APP_META.spotify.pkg,
          preview: `Queue '${playlist}' in Spotify`,
          confidence: 0.95,
          capabilityTier: 1,
          requiresConfirmation: false,
          params: { playlist }
        });
      }
      if (/\b(sleep|fade)\b/i.test(lower)) {
        const m = lower.match(/\b(\d{1,3})\s*(?:m|min|mins|minute|minutes)\b/i);
        const minutes = m ? m[1] : '20';
        addStep({
          action: 'set_sleep_fade',
          targetAppId: 'spotify',
          targetPackage: APP_META.spotify.pkg,
          preview: `Set ${minutes}m smooth audio sleep fade`,
          confidence: 0.96,
          capabilityTier: 1,
          requiresConfirmation: false,
          params: { minutes }
        });
      }
      const spM = lower.match(/\b(0\.8|1\.0|1\.25|1\.5|1\.75|2\.0|2)\s*[x×]\b/i);
      if (spM) {
        addStep({
          action: 'set_playback_speed',
          targetAppId: 'spotify',
          targetPackage: APP_META.spotify.pkg,
          preview: `Set Spotify playback speed → ${spM[1]}×`,
          confidence: 0.95,
          capabilityTier: 1,
          requiresConfirmation: false,
          params: { speed: spM[1] }
        });
      }
      if (/\blike\b.*\b(track|song)\b/i.test(lower)) {
        addStep({
          action: 'like_current_track',
          targetAppId: 'spotify',
          targetPackage: APP_META.spotify.pkg,
          preview: 'Save current track to Liked Songs ♥',
          confidence: 0.94,
          capabilityTier: 1,
          requiresConfirmation: false,
          params: { liked: 'true' }
        });
      }
    }

    // 5. Zoom intents
    if (looksZoom) {
      if (/\bbookmark\b/i.test(lower)) {
        addStep({
          action: 'bookmark_call',
          targetAppId: 'zoom',
          targetPackage: APP_META.zoom.pkg,
          preview: 'Drop timestamped Zoom session bookmark',
          confidence: 0.95,
          capabilityTier: 0,
          requiresConfirmation: false,
          params: { label: 'Voice Bookmark' }
        });
      }
    }

    // 6. Kindle & Anki & ChatGPT intents
    if (looksKindle && /\b(highlight|anki)\b/i.test(lower)) {
      addStep({
        action: 'add_anki_card',
        targetAppId: 'anki',
        targetPackage: APP_META.anki.pkg,
        preview: 'Pipe current Kindle highlight → Anki Cloze card',
        confidence: 0.94,
        capabilityTier: 2,
        requiresConfirmation: false,
        params: { source: 'kindle' }
      });
    }
    if (looksKindle && /\btimer\b/i.test(lower)) {
      const m = lower.match(/\b(\d{1,3})\s*(?:m|min)/i);
      const minutes = m ? m[1] : '20';
      addStep({
        action: 'start_countdown_pill',
        targetAppId: 'kindle',
        targetPackage: APP_META.kindle.pkg,
        preview: `Start ${minutes}m calm reading timer pill`,
        confidence: 0.92,
        capabilityTier: 0,
        requiresConfirmation: false,
        params: { minutes, label: `Reading · ${minutes}m` }
      });
    }
    if (looksAnki && /\bdefer\b.*\bcard/i.test(lower)) {
      const targetDay = extractTargetDay(lower, 'Tomorrow');
      addStep({
        action: 'defer_anki_cards',
        targetAppId: 'anki',
        targetPackage: APP_META.anki.pkg,
        preview: `Defer hard Anki cards → ${targetDay}`,
        confidence: 0.91,
        capabilityTier: 2,
        params: { targetDay }
      });
    }
    if (looksAnki && /\b(cap|timer|session)\b/i.test(lower)) {
      const m = lower.match(/\b(\d{1,3})\s*(?:m|min)/i);
      const minutes = m ? m[1] : '15';
      addStep({
        action: 'start_countdown_pill',
        targetAppId: 'anki',
        targetPackage: APP_META.anki.pkg,
        preview: `Set ${minutes}m Anki review session cap`,
        confidence: 0.93,
        capabilityTier: 0,
        requiresConfirmation: false,
        params: { minutes, label: `Anki Cap · ${minutes}m` }
      });
    }
    if (looksChatGpt && /\b(summarize|prompt)\b/i.test(lower)) {
      addStep({
        action: 'send_chatgpt_prompt',
        targetAppId: 'chatgpt',
        targetPackage: APP_META.chatgpt.pkg,
        preview: `Run ChatGPT structured prompt: "${clean.slice(0, 44)}${clean.length > 44 ? '…' : ''}"`,
        confidence: 0.92,
        capabilityTier: 0,
        requiresConfirmation: false,
        params: { prompt: clean }
      });
      if (/pipe to notes|save to notes/i.test(lower)) {
        addStep({
          action: 'pipe_to_notes',
          targetAppId: 'chatgpt',
          targetPackage: APP_META.chatgpt.pkg,
          preview: 'Pipe 3-decision summary → Sol:OS Session Notes',
          confidence: 0.91,
          capabilityTier: 0,
          requiresConfirmation: false,
          params: { destination: 'Sol:OS Session Notes' }
        });
      }
    }

    // Fallback capture
    if (steps.length === 0) {
      addStep({
        action: 'generic_note',
        preview: `Capture structured note in ${meta.name}: "${clean.slice(0, 52)}${clean.length > 52 ? '…' : ''}"`,
        confidence: 0.68,
        capabilityTier: 0,
        requiresConfirmation: false,
        params: { text: clean }
      });
    }

    return finalizePlan(planId, 'voice_commander', clean, resolvedId, meta.pkg, steps);
  }

  function buildBatchLassoPlan(appId, items, batchAction) {
    const resolvedId = resolveAppId(appId);
    const meta = APP_META[resolvedId] || APP_META.todoist;
    const planId = 'lasso_' + Date.now().toString(36);
    if (isRestrictedPackage(appId)) {
      return {
        planId,
        modality: 'spatial_lasso',
        transcript: `Lasso: ${batchAction || ''}`,
        targetAppId: resolvedId,
        targetPackage: String(appId),
        summary: 'Blocked by Sol:OS security exclusion policy',
        overallConfidence: 1.0,
        maxCapabilityTier: 3,
        blockedBySafetyPolicy: true,
        safetyReason: 'Spatial Bulk-Lasso is hard-blocked on banking, health, auth & system permission surfaces.',
        steps: []
      };
    }
    const list = Array.isArray(items) ? items : [];
    const count = list.length;
    const noun = count === 1 ? meta.noun : `${meta.noun}s`;
    const key = String(batchAction || 'defer_tomorrow').toLowerCase();

    const map = {
      defer_tomorrow: { action: 'lasso_defer_tomorrow', tier: 2, preview: `Defer ${count} selected ${noun} → Tomorrow` },
      archive_selected: { action: 'lasso_archive', tier: 2, preview: `Archive ${count} selected ${noun}` },
      tag_vip: { action: 'lasso_tag_vip', tier: 2, preview: `Tag ${count} selected ${noun} as VIP / P1` },
      pipe_to_notes: { action: 'lasso_pipe_to_notes', tier: 0, preview: `Pipe ${count} selected ${noun} → Sol:OS Notes` },
      mark_done: { action: 'lasso_mark_done', tier: 2, preview: `Mark ${count} selected ${noun} complete` }
    };
    const def = map[key] || map.defer_tomorrow;
    const steps = count > 0
      ? [{
          id: 'step_1',
          enabled: true,
          action: def.action,
          targetAppId: resolvedId,
          targetPackage: meta.pkg,
          preview: def.preview,
          confidence: 0.98,
          capabilityTier: def.tier,
          reversible: true,
          requiresConfirmation: def.tier >= 2,
          params: {
            batchAction: key,
            itemIds: list.map((x) => x.id),
            itemLabels: list.map((x) => x.label)
          }
        }]
      : [];

    return finalizePlan(planId, 'spatial_lasso', `Lasso ${count} ${noun}: ${key}`, resolvedId, meta.pkg, steps);
  }

  function buildMacroPlan(appId, macroId) {
    const resolvedId = resolveAppId(appId);
    const meta = APP_META[resolvedId] || APP_META.calendar;
    const planId = 'macro_' + Date.now().toString(36);
    if (String(macroId || '').toLowerCase() === 'running_5m_late') {
      return finalizePlan(planId, 'macro_sequence', 'Macro: Running 5m Late', 'calendar', APP_META.calendar.pkg, [
        {
          id: 'step_1', enabled: true, action: 'send_quick_ping', targetAppId: 'email', targetPackage: APP_META.email.pkg,
          preview: 'Send quick ping to Rachel: "Running 5m late — joining right away!"',
          confidence: 0.98, capabilityTier: 2, reversible: true, requiresConfirmation: true,
          params: { recipient: 'Rachel', message: 'Running 5m late — joining right away!', etaMinutes: '5' }
        },
        {
          id: 'step_2', enabled: true, action: 'update_event_note', targetAppId: 'calendar', targetPackage: APP_META.calendar.pkg,
          preview: 'Update active Calendar event note (+5m ETA)',
          confidence: 0.96, capabilityTier: 2, reversible: true, requiresConfirmation: false,
          params: { note: '+5m ETA sent via Sol:OS Macro', shiftMinutes: '5' }
        },
        {
          id: 'step_3', enabled: true, action: 'start_countdown_pill', targetAppId: 'calendar', targetPackage: APP_META.calendar.pkg,
          preview: 'Pin 5:00 live countdown pill in top status margin',
          confidence: 0.99, capabilityTier: 0, reversible: true, requiresConfirmation: false,
          params: { minutes: '5', label: 'ETA · 5m Late' }
        }
      ]);
    }
    return parseVoiceCommand(String(macroId || ''), resolvedId);
  }

  function finalizePlan(planId, modality, transcript, appId, pkg, steps) {
    const avg = steps.length
      ? Math.round((steps.reduce((acc, s) => acc + (s.confidence || 0.9), 0) / steps.length) * 100) / 100
      : 0;
    const maxTier = steps.reduce((m, s) => Math.max(m, s.capabilityTier || 0), 0);
    const summary = steps.length === 0
      ? 'No executable actions staged'
      : steps.length === 1
        ? steps[0].preview
        : `${steps.length} staged actions (${steps[0].preview} + ${steps.length - 1} more)`;
    return {
      planId,
      modality,
      transcript,
      targetAppId: appId,
      targetPackage: pkg,
      summary,
      overallConfidence: avg,
      maxCapabilityTier: maxTier,
      blockedBySafetyPolicy: false,
      safetyReason: '',
      steps
    };
  }

  // ---------------------------------------------------------------------------
  // Live Plan Execution + Atomic Rollback (`executePlan`, `undoLastPlan`)
  // ---------------------------------------------------------------------------

  function executePlan(plan, api) {
    if (!plan || plan.blockedBySafetyPolicy || !api || typeof api.getState !== 'function') {
      return { ok: false, executedCount: 0, receiptId: null, details: [] };
    }
    const activeSteps = (plan.steps || []).filter((s) => s.enabled !== false);
    if (activeSteps.length === 0) {
      return { ok: false, executedCount: 0, receiptId: null, details: [] };
    }

    const state = api.getState();
    const snapshot = {
      receiptId: 'rcpt_' + Date.now().toString(36),
      planId: plan.planId,
      summary: plan.summary,
      appData: deepClone(state.appData),
      drawerNotes: deepClone(state.drawerNotes || {}),
      activatedShimIds: []
    };

    const details = [];
    let actualMutations = 0;
    let unavailableSteps = 0;

    for (const step of activeSteps) {
      const p = step.params || {};
      switch (step.action) {
        case 'reschedule_events': {
          const targetDay = p.targetDay || 'Tomorrow';
          const cutoffLabel = p.cutoffTime || '3:00 PM';
          const cutoffMin = parseTimeToMinutes(cutoffLabel);
          const nonUrgentOnly = p.filter === 'non_urgent';
          let moved = 0;
          api.updateAppData('calendar', (cal) => {
            cal.events.forEach((ev) => {
              const evMin = parseTimeToMinutes(ev.time);
              const isAfterCutoff = cutoffMin === null || (evMin !== null && evMin >= cutoffMin);
              const isUrgent = ev.current || /coaching|rachel/i.test(ev.title);
              const passesUrgency = nonUrgentOnly ? !isUrgent : true;
              if (!ev.past && isAfterCutoff && passesUrgency) {
                ev.time = targetDay.slice(0, 3);
                ev.location = `${ev.location.split(' · Moved')[0]} · Moved → ${targetDay}`;
                moved++;
              }
            });
          });
          if (moved === 0) {
            unavailableSteps += 1;
            details.push(`Unavailable · 0 matching events after ${cutoffLabel} — no events moved`);
          } else {
            actualMutations += 1;
            details.push(`Moved ${moved} block${moved === 1 ? '' : 's'} after ${cutoffLabel} → ${targetDay}`);
          }
          break;
        }

        case 'send_quick_ping': {
          const recipient = p.recipient || 'Rachel';
          const msg = p.message || 'Running 5m late!';
          api.updateAppData('email', (em) => {
            em.sentReplies = [`Ping → ${recipient}: ${msg}`, ...(em.sentReplies || [])];
          });
          if (typeof api.addDrawerNote === 'function') {
            api.addDrawerNote('notes_zoom_session', `Pinged ${recipient}: ${msg}`);
          }
          details.push(`Pinged ${recipient}`);
          break;
        }

        case 'update_event_note': {
          const note = p.note || '+5m ETA updated';
          api.updateAppData('calendar', (cal) => {
            const ev = cal.events.find((e) => e.current) || cal.events[0];
            if (ev && !ev.location.includes('ETA')) {
              ev.location = `${ev.location} · ${note}`;
            }
          });
          details.push('Updated Calendar event note');
          break;
        }

        case 'start_countdown_pill': {
          const mins = Math.max(1, Number(p.minutes) || 5);
          const pillId = 'io_input_countdown_' + mins;
          const tile = {
            id: pillId,
            label: p.label || `ETA · ${mins}m`,
            icon: 'clock',
            toggleable: true,
            shim: {
              type: 'overlay_bar',
              config: {
                position: 'top_pill',
                mode: 'meeting_countdown',
                labelPrefix: p.label || `ETA · ${mins}m`,
                durationMinutes: mins,
                showControls: true,
                keepAcrossApps: true
              }
            }
          };
          if (typeof api.setShimActive === 'function') {
            api.setShimActive(tile, true, step.targetAppId || state.activeAppId, { silent: true, keepShadeOpen: false });
            snapshot.activatedShimIds.push(pillId);
          }
          details.push(`Started ${mins}m countdown pill`);
          break;
        }

        case 'create_task': {
          const title = p.title || 'Voice task';
          const due = p.due || 'Today';
          const priority = Number(p.priority) || 2;
          api.updateAppData('todoist', (td) => {
            td.tasks.unshift({
              id: 't_voice_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 5),
              title,
              due,
              meta: `${due} · Voice Commander`,
              priority,
              done: false,
              fromVoice: true
            });
            if (due !== 'Today') td.filter = 'all';
          });
          details.push(`Added "${title}" (${due} · P${priority})`);
          break;
        }

        case 'defer_overdue_tasks': {
          const targetDay = p.targetDay || 'Tomorrow';
          let count = 0;
          api.updateAppData('todoist', (td) => {
            td.tasks.forEach((t) => {
              const match = p.filter === 'low_priority' ? (t.priority >= 3 && !t.done) : (!t.done && t.priority >= 2);
              if (match && count < 3) {
                t.due = targetDay;
                t.meta = `${targetDay} · Deferred via Voice`;
                count++;
              }
            });
            td.filter = 'all';
          });
          details.push(`Deferred ${count} task${count === 1 ? '' : 's'} → ${targetDay}`);
          break;
        }

        case 'archive_emails': {
          let archived = 0;
          api.updateAppData('email', (em) => {
            const kept = em.emails.filter((m) => {
              const isNewsletter = !m.vip || /substack|weekly|newsletter/i.test(`${m.from} ${m.subject}`);
              if (isNewsletter && em.emails.length - archived > 1) {
                archived++;
                return false;
              }
              return true;
            });
            em.emails = kept;
            if (!em.emails.some((m) => m.id === em.activeEmailId) && em.emails[0]) {
              em.activeEmailId = em.emails[0].id;
            }
          });
          details.push(`Archived ${archived} newsletter thread${archived === 1 ? '' : 's'}`);
          break;
        }

        case 'mark_emails_read': {
          api.updateAppData('email', (em) => {
            em.emails.forEach((m) => {
              if (p.filter !== 'newsletters' || !m.vip) m.unread = false;
            });
          });
          details.push('Marked matching emails read');
          break;
        }

        case 'tag_vip': {
          api.updateAppData('email', (em) => {
            em.emails.forEach((m) => {
              if (!p.sender || m.from.toLowerCase().includes(String(p.sender).toLowerCase())) {
                m.vip = true;
              }
            });
          });
          details.push(`Tagged ${p.sender || 'sender'} VIP ★`);
          break;
        }

        case 'draft_reply': {
          api.updateAppData('email', (em) => {
            const match = em.emails.find((m) =>
              p.recipient && m.from.toLowerCase().includes(String(p.recipient).toLowerCase()));
            if (match) em.activeEmailId = match.id;
            em.composeOpen = true;
            em.draftReply = p.body || `Hi ${p.recipient || 'Rachel'}, confirmed and looking forward to it!`;
          });
          details.push(`Staged draft reply to ${p.recipient || 'Rachel'}`);
          break;
        }

        case 'queue_playlist': {
          api.updateAppData('spotify', (sp) => {
            sp.trackTitle = `${p.playlist || 'Calm Focus Playlist'} · Track 1`;
            sp.artist = 'Sol:OS Voice Queue · Instrumental';
            sp.playing = true;
            sp.positionSec = 0;
          });
          details.push(`Queued ${p.playlist || 'Calm Focus Playlist'}`);
          break;
        }

        case 'set_sleep_fade': {
          const mins = Number(p.minutes) || 20;
          api.updateAppData('spotify', (sp) => {
            sp.outputDevice = `${sp.outputDevice.split(' · Sleep')[0]} · Sleep Fade ${mins}m`;
          });
          details.push(`Set ${mins}m sleep fade`);
          break;
        }

        case 'set_playback_speed': {
          const speed = Number(p.speed) || 1.5;
          api.updateAppData('spotify', (sp) => { sp.speed = speed; });
          details.push(`Playback speed → ${speed}×`);
          break;
        }

        case 'like_current_track': {
          api.updateAppData('spotify', (sp) => { sp.liked = true; });
          details.push('Saved track to Liked Songs ♥');
          break;
        }

        case 'bookmark_call': {
          const stamp = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
          api.updateAppData('zoom', (z) => {
            z.bookmarks = [`${stamp} · ${p.label || 'Voice Bookmark'}`, ...(z.bookmarks || [])];
          });
          details.push('Added Zoom call bookmark');
          break;
        }

        case 'add_anki_card': {
          api.updateAppData('anki', (an) => {
            const hl = (state.appData.kindle?.highlights || [])[0]
              || 'A tool becomes calm when its affordances appear exactly when needed.';
            an.cards.unshift({
              front: 'Kindle Highlight Cloze: When does a personal tool feel truly {{c1::calm}}?',
              back: hl
            });
            an.due += 1;
            an.cardIndex = 0;
          });
          details.push('Added Kindle highlight → Anki deck');
          break;
        }

        case 'defer_anki_cards': {
          api.updateAppData('anki', (an) => {
            an.due = Math.max(0, an.due - 5);
          });
          details.push(`Deferred 5 hard Anki cards → ${p.targetDay || 'Tomorrow'}`);
          break;
        }

        case 'send_chatgpt_prompt': {
          api.updateAppData('chatgpt', (cg) => {
            cg.messages.push({ role: 'user', text: p.prompt || plan.transcript });
            cg.messages.push({
              role: 'assistant',
              text: '1) Anchor Universal I/O to foreground app context. 2) Stage every multi-step mutation with 1-tap Undo. 3) Keep surfaces strictly monochrome 120Hz LivePaper.'
            });
          });
          details.push('Posted structured ChatGPT prompt');
          break;
        }

        case 'lasso_defer_tomorrow': {
          const ids = new Set(p.itemIds || []);
          if (step.targetAppId === 'todoist') {
            api.updateAppData('todoist', (td) => {
              td.tasks.forEach((t) => {
                if (ids.has(t.id)) {
                  t.due = 'Tomorrow';
                  t.meta = 'Tomorrow · Lasso Deferred';
                }
              });
              td.filter = 'all';
            });
          } else if (step.targetAppId === 'calendar') {
            api.updateAppData('calendar', (cal) => {
              cal.events.forEach((ev) => {
                if (ids.has(ev.id)) {
                  ev.time = 'Tom';
                  ev.location = `${ev.location.split(' · Lasso')[0]} · Lasso → Tomorrow`;
                }
              });
            });
          } else if (step.targetAppId === 'email') {
            api.updateAppData('email', (em) => {
              em.emails.forEach((m) => {
                if (ids.has(m.id)) {
                  m.time = 'Snoozed → Tom';
                  m.unread = false;
                }
              });
            });
          }
          details.push(step.preview);
          break;
        }

        case 'lasso_archive': {
          const ids = new Set(p.itemIds || []);
          if (step.targetAppId === 'email') {
            api.updateAppData('email', (em) => {
              em.emails = em.emails.filter((m) => !ids.has(m.id));
              if (!em.emails.length) {
                em.emails.push({
                  id: 'm_empty', from: 'Inbox Zero', subject: 'All selected emails archived',
                  time: 'Now', unread: false, vip: false,
                  preview: 'Tap Undo to restore archived threads.',
                  body: 'Your selected emails were archived via Spatial Bulk-Lasso. Tap Undo anytime.'
                });
              }
              em.activeEmailId = em.emails[0].id;
            });
          } else if (step.targetAppId === 'todoist') {
            api.updateAppData('todoist', (td) => {
              td.tasks = td.tasks.filter((t) => !ids.has(t.id));
            });
          } else if (step.targetAppId === 'calendar') {
            api.updateAppData('calendar', (cal) => {
              cal.events = cal.events.filter((ev) => !ids.has(ev.id));
            });
          }
          details.push(step.preview);
          break;
        }

        case 'lasso_tag_vip': {
          const ids = new Set(p.itemIds || []);
          if (step.targetAppId === 'email') {
            api.updateAppData('email', (em) => {
              em.emails.forEach((m) => { if (ids.has(m.id)) m.vip = true; });
            });
          } else if (step.targetAppId === 'todoist') {
            api.updateAppData('todoist', (td) => {
              td.tasks.forEach((t) => {
                if (ids.has(t.id)) {
                  t.priority = 1;
                  if (!t.meta.includes('VIP')) t.meta = `${t.meta} · VIP ★`;
                }
              });
            });
          } else if (step.targetAppId === 'calendar') {
            api.updateAppData('calendar', (cal) => {
              cal.events.forEach((ev) => {
                if (ids.has(ev.id) && !ev.title.startsWith('★ ')) ev.title = `★ ${ev.title}`;
              });
            });
          }
          details.push(step.preview);
          break;
        }

        case 'lasso_pipe_to_notes':
        case 'pipe_to_notes':
        case 'generic_note':
        default: {
          const textVal = Array.isArray(p.itemLabels) && p.itemLabels.length
            ? `Lasso Capture (${p.itemLabels.length}): ${p.itemLabels.join(' · ')}`
            : (p.text || step.preview);
          if (typeof api.addDrawerNote === 'function') {
            api.addDrawerNote('notes_zoom_session', textVal);
          }
          details.push('Piped to Sol:OS Session Notes');
          break;
        }
      }
      if (step.action !== 'reschedule_events') {
        actualMutations += 1;
      }
    }

    const createReceipt = (status, summary) => (
      typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.createReceipt === 'function'
        ? window.SolOSArtifact.createReceipt({
            status,
            target: APP_META[plan.targetAppId]?.label || plan.targetAppId || 'Calendar',
            summary,
            undoScope: status === 'Applied' ? 'FULL_LOCAL' : 'NOT_APPLICABLE'
          })
        : { status, target: plan.targetAppId || 'calendar', summary, undoScope: status === 'Applied' ? 'FULL_LOCAL' : 'NOT_APPLICABLE', timestampMs: Date.now() }
    );

    if (actualMutations === 0 && unavailableSteps > 0) {
      const msg = details[0] || 'Unavailable · 0 matching items';
      if (typeof api.showToast === 'function') {
        api.showToast(msg, 'Unavailable');
      }
      return {
        ok: false,
        executedCount: 0,
        receiptStatus: 'Unavailable',
        receipt: createReceipt('Unavailable', msg),
        receiptId: null,
        details
      };
    }

    undoStack.unshift(snapshot);
    if (undoStack.length > 16) undoStack.pop();

    const appliedSummary = `Applied ${actualMutations} action${actualMutations === 1 ? '' : 's'} · Undo ready`;
    if (typeof api.showToast === 'function') {
      api.showToast(appliedSummary, 'Applied');
    }

    return {
      ok: true,
      executedCount: actualMutations,
      receiptStatus: 'Applied',
      receipt: createReceipt('Applied', details.join('; ') || appliedSummary),
      receiptId: snapshot.receiptId,
      details
    };
  }

  function undoLastPlan(api) {
    if (!undoStack.length || !api || typeof api.getState !== 'function') {
      return false;
    }
    const snap = undoStack.shift();
    const state = api.getState();

    // Restore every app slice cleanly through api.updateAppData so subscribers re-render
    for (const key of Object.keys(snap.appData || {})) {
      api.updateAppData(key, (target) => {
        Object.keys(target).forEach((k) => delete target[k]);
        Object.assign(target, deepClone(snap.appData[key]));
      });
    }
    state.drawerNotes = deepClone(snap.drawerNotes || {});

    if (typeof api.setShimActive === 'function') {
      for (const sid of snap.activatedShimIds || []) {
        api.setShimActive(sid, false, state.activeAppId, { silent: true });
      }
    }

    if (typeof api.showToast === 'function') {
      api.showToast('Undid last input plan — state restored');
    }
    return true;
  }

  // ---------------------------------------------------------------------------
  // Strict Monochrome LivePaper Styles (Self-Contained Fallback + CSS Token Harmony)
  // ---------------------------------------------------------------------------

  function ensureStyles() {
    if (stylesInjected || typeof document === 'undefined') return;
    stylesInjected = true;
    const style = document.createElement('style');
    style.id = 'sol-io-input-styles';
    style.textContent = `
      .ioin-backdrop {
        position: absolute;
        inset: 0;
        z-index: 82;
        display: flex;
        align-items: center;
        justify-content: center;
        padding: 12px;
        background: rgba(20, 20, 20, 0.44);
        pointer-events: auto;
        animation: ioinFade 120ms var(--ease-livepaper, cubic-bezier(0.22, 0.61, 0.36, 1));
      }
      @keyframes ioinFade { from { opacity: 0; } to { opacity: 1; } }
      .ioin-card {
        width: 100%;
        max-width: 416px;
        max-height: 94%;
        display: flex;
        flex-direction: column;
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border: 2px solid var(--dc-border-strong, #1A1A1A);
        border-radius: var(--radius-lg, 18px);
        overflow: hidden;
        box-shadow: 0 18px 42px rgba(0, 0, 0, 0.24);
      }
      .ioin-card ::selection { background: #1A1A1A; color: #FFFFFF; }
      .ioin-head {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
        padding: 11px 14px 9px;
        background: var(--dc-surface, #F7F7F7);
        border-bottom: 1px solid var(--dc-border, rgba(0, 0, 0, 0.12));
      }
      .ioin-eyebrow {
        font-family: var(--font-mono, ui-monospace, monospace);
        font-size: 9.5px;
        font-weight: 600;
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: var(--dc-ink-secondary, #535353);
        display: flex;
        align-items: center;
        gap: 6px;
      }
      .ioin-title {
        margin: 2px 0 0;
        font-family: var(--font-display, Georgia, serif);
        font-size: 16px;
        font-weight: 600;
        color: var(--dc-ink, #1A1A1A);
      }
      .ioin-body {
        padding: 12px 14px;
        display: flex;
        flex-direction: column;
        gap: 10px;
        overflow-y: auto;
      }
      .ioin-wave-row {
        display: flex;
        align-items: center;
        gap: 10px;
        padding: 8px 10px;
        border-radius: 12px;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0, 0, 0, 0.14));
      }
      .ioin-wave-bars {
        flex: 1;
        height: 26px;
        display: flex;
        align-items: center;
        gap: 3px;
      }
      .ioin-wave-bars span {
        flex: 1;
        height: 22%;
        border-radius: 99px;
        background: var(--dc-ink-tertiary, #858585);
        transition: height 75ms linear, background-color 120ms linear;
      }
      .ioin-wave-bars.is-live span { background: var(--dc-ink, #1A1A1A); }
      .ioin-textarea {
        width: 100%;
        box-sizing: border-box;
        resize: none;
        padding: 9px 11px;
        border-radius: 12px;
        border: 1.5px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        font-family: var(--font-sans, sans-serif);
        font-size: 13px;
        line-height: 1.35;
      }
      .ioin-textarea:focus { outline: 2px solid var(--dc-ink, #1A1A1A); outline-offset: 1px; }
      .ioin-chips {
        display: flex;
        flex-wrap: wrap;
        gap: 6px;
      }
      .ioin-chip {
        border: 1px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border-radius: 999px;
        padding: 4px 9px;
        font-size: 11px;
        font-family: var(--font-sans, sans-serif);
        cursor: pointer;
        text-align: left;
      }
      .ioin-chip:hover, .ioin-chip.is-active {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .ioin-staging-head {
        display: flex;
        justify-content: space-between;
        align-items: center;
        font-family: var(--font-mono, monospace);
        font-size: 10px;
        color: var(--dc-ink-secondary, #535353);
      }
      .ioin-stage-meter {
        height: 3px;
        border-radius: 99px;
        background: var(--dc-surface-recessed, #F5F5F5);
        overflow: hidden;
      }
      .ioin-stage-meter-fill {
        height: 100%;
        width: 100%;
        background: var(--dc-ink, #1A1A1A);
        transform-origin: left;
        animation: ioinStageSweep 1.8s linear 1;
      }
      @keyframes ioinStageSweep { from { transform: scaleX(0); } to { transform: scaleX(1); } }
      .ioin-step-list {
        display: flex;
        flex-direction: column;
        gap: 6px;
      }
      .ioin-step {
        display: flex;
        align-items: flex-start;
        gap: 8px;
        padding: 8px 10px;
        border-radius: 10px;
        background: var(--dc-surface, #F7F7F7);
        border: 1px solid var(--dc-border, rgba(0, 0, 0, 0.14));
      }
      .ioin-step.is-disabled { opacity: 0.48; }
      .ioin-step-meta {
        font-family: var(--font-mono, monospace);
        font-size: 9.5px;
        color: var(--dc-ink-secondary, #535353);
        letter-spacing: 0.04em;
      }
      .ioin-step-preview {
        font-size: 12.5px;
        font-weight: 600;
        color: var(--dc-ink, #1A1A1A);
        margin-top: 2px;
      }
      .ioin-foot {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 8px;
        padding: 10px 14px;
        border-top: 1px solid var(--dc-border, rgba(0, 0, 0, 0.12));
        background: var(--dc-surface, #F7F7F7);
      }
      .ioin-btn {
        border: 1.5px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border-radius: 999px;
        padding: 6px 12px;
        font-size: 12px;
        font-weight: 600;
        font-family: var(--font-sans, sans-serif);
        cursor: pointer;
        white-space: nowrap;
      }
      .ioin-btn.is-primary {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .ioin-btn:disabled { opacity: 0.4; cursor: not-allowed; }
      .ioin-undo-pill {
        position: absolute;
        left: 50%;
        bottom: 16px;
        transform: translateX(-50%);
        z-index: 84;
        display: inline-flex;
        align-items: center;
        gap: 10px;
        padding: 7px 12px;
        border-radius: 999px;
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        border: 1.5px solid var(--dc-bg, #FFFFFF);
        box-shadow: 0 10px 24px rgba(0, 0, 0, 0.25);
        font-size: 11.5px;
        font-family: var(--font-sans, sans-serif);
        pointer-events: auto;
      }
      .ioin-undo-pill button {
        border: 1px solid currentColor;
        background: transparent;
        color: inherit;
        border-radius: 999px;
        padding: 3px 9px;
        font-size: 11px;
        font-weight: 600;
        cursor: pointer;
      }
      /* Spatial Bulk-Lasso Overlay */
      .ioin-lasso-layer {
        position: absolute;
        inset: 30px 0 0 0;
        z-index: 81;
        background: rgba(26, 26, 26, 0.08);
        pointer-events: auto;
        user-select: none;
        touch-action: none;
        cursor: crosshair;
      }
      .ioin-lasso-banner {
        position: absolute;
        top: 8px;
        left: 50%;
        transform: translateX(-50%);
        padding: 5px 12px;
        border-radius: 999px;
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        font-family: var(--font-mono, monospace);
        font-size: 10px;
        letter-spacing: 0.05em;
        white-space: nowrap;
        pointer-events: none;
        z-index: 4;
      }
      .ioin-lasso-marquee {
        position: absolute;
        border: 2px dashed var(--dc-ink, #1A1A1A);
        background: rgba(26, 26, 26, 0.14);
        border-radius: 10px;
        pointer-events: none;
        display: none;
        z-index: 3;
      }
      .ioin-lasso-hit {
        position: absolute;
        border: 2px solid var(--dc-ink, #1A1A1A);
        background: rgba(26, 26, 26, 0.09);
        border-radius: 10px;
        box-sizing: border-box;
        pointer-events: auto;
        cursor: pointer;
        z-index: 2;
      }
      .ioin-lasso-hit-badge {
        position: absolute;
        top: -8px;
        right: 8px;
        padding: 1px 6px;
        border-radius: 999px;
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
        font-family: var(--font-mono, monospace);
        font-size: 9px;
        font-weight: 700;
      }
      .ioin-lasso-dock {
        position: absolute;
        left: 10px;
        right: 10px;
        bottom: 12px;
        z-index: 5;
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        justify-content: center;
        gap: 6px;
        padding: 9px 10px;
        border-radius: 16px;
        background: var(--dc-bg, #FFFFFF);
        border: 2px solid var(--dc-border-strong, #1A1A1A);
        box-shadow: 0 12px 28px rgba(0, 0, 0, 0.22);
        cursor: default;
      }
    `;
    document.head.appendChild(style);
  }

  function getModalMount() {
    if (typeof document === 'undefined') return null;
    return document.getElementById('dc1-modal-mount') || document.body;
  }

  function stopVoiceCapture() {
    listening = false;
    if (waveAnimFrame && typeof cancelAnimationFrame === 'function') {
      cancelAnimationFrame(waveAnimFrame);
      waveAnimFrame = null;
    }
    if (activeRecognition) {
      try { activeRecognition.stop(); } catch (_) {}
      activeRecognition = null;
    }
  }

  function dismissUndoPill() {
    if (undoBarTimer) { clearTimeout(undoBarTimer); undoBarTimer = null; }
    if (activeUndoBarEl) { activeUndoBarEl.remove(); activeUndoBarEl = null; }
  }

  function showUndoPill(api, summary) {
    dismissUndoPill();
    const mount = getModalMount();
    if (!mount) return;
    ensureStyles();
    const pill = document.createElement('div');
    pill.className = 'ioin-undo-pill';
    pill.setAttribute('role', 'status');
    pill.innerHTML = `
      <span>✓ ${esc(summary.slice(0, 42))}${summary.length > 42 ? '…' : ''}</span>
      <button type="button" data-ioin-undo-pill="1">↺ Undo</button>
    `;
    pill.querySelector('[data-ioin-undo-pill]').addEventListener('click', () => {
      undoLastPlan(api);
      dismissUndoPill();
    });
    mount.appendChild(pill);
    activeUndoBarEl = pill;
    undoBarTimer = setTimeout(dismissUndoPill, 8500);
  }

  function close() {
    stopVoiceCapture();
    if (activeKeyHandler && typeof window !== 'undefined') {
      window.removeEventListener('keydown', activeKeyHandler);
      activeKeyHandler = null;
    }
    if (activeOverlayEl) {
      activeOverlayEl.remove();
      activeOverlayEl = null;
    }
  }

  function isOpen() {
    return Boolean(activeOverlayEl);
  }

  // ---------------------------------------------------------------------------
  // Voice-to-Action Commander Modal (`openVoiceCommander`)
  // ---------------------------------------------------------------------------

  function openVoiceCommander(api, appId, presetTranscript) {
    if (typeof document === 'undefined' || !api) return null;
    const rawTarget = appId || (api.getState && api.getState().activeAppId);
    if (isRestrictedPackage(rawTarget)) {
      if (typeof api.showToast === 'function') {
        api.showToast('Voice Commander blocked on banking, health & credential apps');
      }
      return null;
    }
    ensureStyles();
    close();
    dismissUndoPill();

    const targetAppId = resolveAppId(appId || (api.getState && api.getState().activeAppId));
    if (api.getState && api.getState().activeAppId !== targetAppId && typeof api.setActiveApp === 'function') {
      api.setActiveApp(targetAppId, { closeShade: true });
    } else if (typeof api.closeShade === 'function') {
      api.closeShade();
    }

    const examples = getExampleCommands(targetAppId);
    let transcript = (typeof presetTranscript === 'string' && presetTranscript.trim())
      ? presetTranscript.trim()
      : examples[0];
    let currentPlan = parseVoiceCommand(transcript, targetAppId);
    let stageGeneration = 0;

    const mount = getModalMount();
    const backdrop = document.createElement('div');
    backdrop.className = 'ioin-backdrop';
    backdrop.id = 'sol-io-voice-commander';

    const supportsLasso = ['todoist', 'email', 'calendar'].includes(targetAppId);
    const meta = APP_META[targetAppId] || APP_META.calendar;

    backdrop.innerHTML = `
      <div class="ioin-card" role="dialog" aria-modal="true" aria-label="Sol:OS Voice-to-Action Commander">
        <div class="ioin-head">
          <div>
            <div class="ioin-eyebrow">
              <span class="sol-pillar-badge" data-pillar="input">INPUT</span>
              <span>VOICE COMMANDER · ${esc(meta.name.toUpperCase())}</span>
            </div>
            <h3 class="ioin-title">Voice-to-Action Commander</h3>
          </div>
          <div style="display:flex;gap:6px;align-items:center;">
            ${supportsLasso ? '<button type="button" class="ioin-btn" data-ioin-switch-lasso="1" style="padding:4px 9px;font-size:11px;">⬚ Bulk-Lasso</button>' : ''}
            <button type="button" class="ioin-btn" data-ioin-close="1" aria-label="Close" style="padding:4px 9px;">✕</button>
          </div>
        </div>
        <div class="ioin-body">
          <div class="ioin-wave-row">
            <button type="button" class="ioin-btn is-primary" data-ioin-mic="1">● Listen</button>
            <div class="ioin-wave-bars" data-ioin-wave="1">
              ${Array.from({ length: 18 }).map(() => '<span></span>').join('')}
            </div>
            <span style="font-family:var(--font-mono);font-size:9.5px;color:var(--dc-ink-secondary);" data-ioin-mic-status="1">READY</span>
          </div>

          <textarea class="ioin-textarea" rows="2" data-ioin-input="1" placeholder="Speak or type a multi-step command...">${esc(transcript)}</textarea>

          <div>
            <div class="ioin-eyebrow" style="margin-bottom:5px;">1-TAP VOICE COMMANDS (${esc(meta.name.toUpperCase())})</div>
            <div class="ioin-chips" data-ioin-chips="1">
              ${examples.map((ex, i) => `
                <button type="button" class="ioin-chip ${ex === transcript ? 'is-active' : ''}" data-ioin-ex="${i}">${esc(ex)}</button>
              `).join('')}
            </div>
          </div>

          <div class="ioin-staging-head">
            <span>VISUAL STAGING PLAN · PREVIEW BEFORE COMMIT</span>
            <span data-ioin-conf="1"></span>
          </div>
          <div class="ioin-stage-meter" data-ioin-meter="1"><div class="ioin-stage-meter-fill"></div></div>
          <div class="ioin-step-list" data-ioin-steps="1"></div>
        </div>
        <div class="ioin-foot">
          <button type="button" class="ioin-btn" data-ioin-undo="1" ${undoStack.length ? '' : 'disabled'}>↺ Undo</button>
          <button type="button" class="ioin-btn is-primary" data-ioin-exec="1" style="flex:1;">Execute Plan →</button>
        </div>
      </div>
    `;

    const inputEl = backdrop.querySelector('[data-ioin-input]');
    const stepsEl = backdrop.querySelector('[data-ioin-steps]');
    const confEl = backdrop.querySelector('[data-ioin-conf]');
    const meterEl = backdrop.querySelector('[data-ioin-meter]');
    const execBtn = backdrop.querySelector('[data-ioin-exec]');
    const undoBtn = backdrop.querySelector('[data-ioin-undo]');
    const micBtn = backdrop.querySelector('[data-ioin-mic]');
    const waveEl = backdrop.querySelector('[data-ioin-wave]');
    const micStatusEl = backdrop.querySelector('[data-ioin-mic-status]');

    function renderPlan(reanimateMeter) {
      stageGeneration++;
      if (reanimateMeter && meterEl) {
        meterEl.innerHTML = '<div class="ioin-stage-meter-fill"></div>';
      }
      const enabledCount = (currentPlan.steps || []).filter((s) => s.enabled !== false).length;
      confEl.textContent = currentPlan.steps.length
        ? `${enabledCount} STEP${enabledCount === 1 ? '' : 'S'} · T${currentPlan.maxCapabilityTier} · ${Math.round(currentPlan.overallConfidence * 100)}%`
        : '0 STEPS';

      if (currentPlan.blockedBySafetyPolicy) {
        stepsEl.innerHTML = `
          <div class="ioin-step" style="background:var(--dc-active-bg);color:var(--dc-active-ink);">
            <div>
              <div class="ioin-step-meta" style="color:inherit;">SAFETY GUARD BLOCKED</div>
              <div class="ioin-step-preview" style="color:inherit;">${esc(currentPlan.safetyReason)}</div>
            </div>
          </div>
        `;
      } else if (!currentPlan.steps.length) {
        stepsEl.innerHTML = `<div style="font-size:12px;color:var(--dc-ink-secondary);">Type or dictate a command above to preview exact mutations.</div>`;
      } else {
        stepsEl.innerHTML = currentPlan.steps.map((s, idx) => `
          <label class="ioin-step ${s.enabled === false ? 'is-disabled' : ''}" style="cursor:pointer;">
            <input type="checkbox" data-ioin-step-toggle="${idx}" ${s.enabled === false ? '' : 'checked'} style="margin-top:3px;accent-color:#1A1A1A;" />
            <div style="flex:1;min-width:0;">
              <div class="ioin-step-meta">STEP ${idx + 1} · ${esc(s.action.toUpperCase())} · TIER ${s.capabilityTier} · ${Math.round(s.confidence * 100)}% · UNDOABLE</div>
              <div class="ioin-step-preview">${esc(s.preview)}</div>
            </div>
          </label>
        `).join('');

        stepsEl.querySelectorAll('[data-ioin-step-toggle]').forEach((cb) => {
          cb.addEventListener('change', () => {
            const idx = Number(cb.getAttribute('data-ioin-step-toggle'));
            if (currentPlan.steps[idx]) {
              currentPlan.steps[idx].enabled = cb.checked;
              renderPlan(false);
            }
          });
        });
      }

      execBtn.disabled = currentPlan.blockedBySafetyPolicy || enabledCount === 0;
      execBtn.textContent = enabledCount > 0 ? `Execute Plan (${enabledCount}) →` : 'Execute Plan →';
      undoBtn.disabled = undoStack.length === 0;
    }

    function animateWaveform() {
      if (!listening || !waveEl) return;
      const bars = waveEl.querySelectorAll('span');
      const now = performance.now();
      bars.forEach((b, i) => {
        const h = 18 + Math.round(Math.abs(Math.sin(now / 120 + i * 0.65)) * 78);
        b.style.height = `${h}%`;
      });
      waveAnimFrame = requestAnimationFrame(animateWaveform);
    }

    function toggleListen() {
      if (listening) {
        stopVoiceCapture();
        micBtn.textContent = '● Listen';
        micStatusEl.textContent = 'STAGED';
        waveEl.classList.remove('is-live');
        return;
      }
      listening = true;
      micBtn.textContent = '■ Stop';
      micStatusEl.textContent = 'LISTENING';
      waveEl.classList.add('is-live');
      animateWaveform();

      const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
      if (SpeechRec) {
        try {
          const rec = new SpeechRec();
          rec.lang = 'en-US';
          rec.interimResults = true;
          rec.maxAlternatives = 1;
          rec.onresult = (ev) => {
            const res = ev.results && ev.results[0] && ev.results[0][0];
            if (res && res.transcript) {
              inputEl.value = res.transcript;
              currentPlan = parseVoiceCommand(res.transcript, targetAppId);
              renderPlan(true);
            }
          };
          rec.onerror = () => {
            if (listening) simulateDictation();
          };
          rec.onend = () => {
            if (listening) {
              stopVoiceCapture();
              micBtn.textContent = '● Listen';
              micStatusEl.textContent = 'STAGED';
              waveEl.classList.remove('is-live');
            }
          };
          activeRecognition = rec;
          rec.start();
          return;
        } catch (_) {}
      }
      simulateDictation();
    }

    function simulateDictation() {
      const targetText = examples[stageGeneration % examples.length] || examples[0];
      const words = targetText.split(' ');
      let idx = 0;
      inputEl.value = '';
      const timer = setInterval(() => {
        if (!listening) { clearInterval(timer); return; }
        idx++;
        inputEl.value = words.slice(0, idx).join(' ');
        currentPlan = parseVoiceCommand(inputEl.value, targetAppId);
        renderPlan(false);
        if (idx >= words.length) {
          clearInterval(timer);
          stopVoiceCapture();
          micBtn.textContent = '● Listen';
          micStatusEl.textContent = 'STAGED';
          waveEl.classList.remove('is-live');
          renderPlan(true);
        }
      }, 90);
    }

    inputEl.addEventListener('input', () => {
      currentPlan = parseVoiceCommand(inputEl.value, targetAppId);
      backdrop.querySelectorAll('[data-ioin-ex]').forEach((b) => b.classList.remove('is-active'));
      renderPlan(false);
    });

    backdrop.querySelectorAll('[data-ioin-ex]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const i = Number(btn.getAttribute('data-ioin-ex'));
        const text = examples[i] || '';
        inputEl.value = text;
        backdrop.querySelectorAll('[data-ioin-ex]').forEach((b) => b.classList.toggle('is-active', b === btn));
        currentPlan = parseVoiceCommand(text, targetAppId);
        renderPlan(true);
      });
    });

    micBtn.addEventListener('click', toggleListen);

    execBtn.addEventListener('click', () => {
      const res = executePlan(currentPlan, api);
      if (res.ok) {
        const summary = res.details.join(' · ') || currentPlan.summary;
        close();
        showUndoPill(api, summary);
      }
    });

    undoBtn.addEventListener('click', () => {
      if (undoLastPlan(api)) {
        renderPlan(false);
      }
    });

    const switchLasso = backdrop.querySelector('[data-ioin-switch-lasso]');
    if (switchLasso) {
      switchLasso.addEventListener('click', () => {
        openBulkLasso(api, targetAppId);
      });
    }

    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop || e.target.closest('[data-ioin-close]')) {
        close();
      }
    });

    activeKeyHandler = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        close();
      } else if (e.key === 'Enter' && (e.metaKey || e.ctrlKey)) {
        e.preventDefault();
        execBtn.click();
      }
    };
    window.addEventListener('keydown', activeKeyHandler);

    renderPlan(true);
    mount.appendChild(backdrop);
    activeOverlayEl = backdrop;
    return { plan: currentPlan, close };
  }

  // ---------------------------------------------------------------------------
  // Interactive Spatial Bulk-Lasso Overlay (`openBulkLasso`)
  // ---------------------------------------------------------------------------

  function openBulkLasso(api, appId) {
    if (typeof document === 'undefined' || !api) return null;
    const rawTarget = appId || (api.getState && api.getState().activeAppId);
    if (isRestrictedPackage(rawTarget)) {
      if (typeof api.showToast === 'function') {
        api.showToast('Spatial Bulk-Lasso blocked on banking, health & credential apps');
      }
      return null;
    }
    ensureStyles();
    close();
    dismissUndoPill();

    let targetAppId = resolveAppId(appId || (api.getState && api.getState().activeAppId));
    if (!['todoist', 'email', 'calendar'].includes(targetAppId)) {
      targetAppId = 'todoist';
    }
    if (api.getState && api.getState().activeAppId !== targetAppId && typeof api.setActiveApp === 'function') {
      api.setActiveApp(targetAppId, { closeShade: true });
    } else if (typeof api.closeShade === 'function') {
      api.closeShade();
    }

    const mount = getModalMount();
    const layer = document.createElement('div');
    layer.className = 'ioin-lasso-layer';
    layer.id = 'sol-io-bulk-lasso';

    const selectedMap = new Map(); // id -> { id, label, rect }
    let dragStart = null;
    let dragging = false;

    layer.innerHTML = `
      <div class="ioin-lasso-banner" data-lasso-banner="1">SPATIAL BULK-LASSO · DRAG RECTANGLE OVER ${esc(targetAppId.toUpperCase())} ITEMS</div>
      <div class="ioin-lasso-marquee" data-lasso-marquee="1"></div>
      <div data-lasso-hits="1"></div>
      <div class="ioin-lasso-dock" data-lasso-dock="1">
        <button type="button" class="ioin-btn is-primary" data-lasso-act="defer_tomorrow">Defer Tomorrow</button>
        <button type="button" class="ioin-btn" data-lasso-act="archive_selected">Archive</button>
        <button type="button" class="ioin-btn" data-lasso-act="tag_vip">Tag VIP</button>
        <button type="button" class="ioin-btn" data-lasso-act="pipe_to_notes">Pipe to Notes</button>
        <button type="button" class="ioin-btn" data-lasso-voice="1">● Voice</button>
        <button type="button" class="ioin-btn" data-lasso-close="1">✕ Done</button>
      </div>
    `;

    const bannerEl = layer.querySelector('[data-lasso-banner]');
    const marqueeEl = layer.querySelector('[data-lasso-marquee]');
    const hitsEl = layer.querySelector('[data-lasso-hits]');
    const dockEl = layer.querySelector('[data-lasso-dock]');

    function collectDomItems() {
      const viewport = document.getElementById('dc1-app-viewport');
      if (!viewport) return [];
      const layerRect = layer.getBoundingClientRect();
      const state = api.getState();
      const items = [];

      if (targetAppId === 'todoist') {
        const rows = viewport.querySelectorAll('.sim-task-row');
        rows.forEach((row) => {
          const btn = row.querySelector('[data-todo-toggle]');
          const id = btn ? btn.getAttribute('data-todo-toggle') : '';
          const titleEl = row.querySelector('.sim-task-title');
          const r = row.getBoundingClientRect();
          if (id && r.height > 4) {
            items.push({
              id,
              label: titleEl ? titleEl.textContent.trim() : id,
              rect: { left: r.left - layerRect.left, top: r.top - layerRect.top, right: r.right - layerRect.left, bottom: r.bottom - layerRect.top }
            });
          }
        });
      } else if (targetAppId === 'email') {
        const rows = viewport.querySelectorAll('.sim-mail-item');
        rows.forEach((row) => {
          const id = row.getAttribute('data-mail-select') || '';
          const r = row.getBoundingClientRect();
          const emailObj = (state.appData.email.emails || []).find((m) => m.id === id);
          if (id && r.height > 4) {
            items.push({
              id,
              label: emailObj ? `${emailObj.from}: ${emailObj.subject}` : id,
              rect: { left: r.left - layerRect.left, top: r.top - layerRect.top, right: r.right - layerRect.left, bottom: r.bottom - layerRect.top }
            });
          }
        });
      } else if (targetAppId === 'calendar') {
        const rows = viewport.querySelectorAll('.sim-cal-block');
        const events = state.appData.calendar.events || [];
        rows.forEach((row, idx) => {
          const ev = events[idx];
          const r = row.getBoundingClientRect();
          if (ev && r.height > 4) {
            items.push({
              id: ev.id,
              label: `${ev.time} ${ev.title}`,
              rect: { left: r.left - layerRect.left, top: r.top - layerRect.top, right: r.right - layerRect.left, bottom: r.bottom - layerRect.top }
            });
          }
        });
      }
      return items;
    }

    function rectsOverlap(a, b) {
      return a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top;
    }

    function renderSelectionBoxes() {
      const items = collectDomItems();
      const count = selectedMap.size;
      bannerEl.textContent = count > 0
        ? `LASSO SELECTED: ${count} ${targetAppId.toUpperCase()} ITEM${count === 1 ? '' : 'S'} · PICK BATCH ACTION`
        : `SPATIAL BULK-LASSO · DRAG OR TAP ${targetAppId.toUpperCase()} ITEMS`;

      hitsEl.innerHTML = items.map((item) => {
        const isSel = selectedMap.has(item.id);
        return `
          <div class="ioin-lasso-hit" data-lasso-toggle="${esc(item.id)}" style="
            left:${Math.round(item.rect.left)}px;
            top:${Math.round(item.rect.top)}px;
            width:${Math.round(item.rect.right - item.rect.left)}px;
            height:${Math.round(item.rect.bottom - item.rect.top)}px;
            border-style:${isSel ? 'solid' : 'dashed'};
            border-width:${isSel ? '2.5px' : '1px'};
            opacity:${isSel ? '1' : '0.42'};
            background:${isSel ? 'rgba(26,26,26,0.12)' : 'transparent'};
          ">
            ${isSel ? '<span class="ioin-lasso-hit-badge">✓ SELECTED</span>' : ''}
          </div>
        `;
      }).join('');

      hitsEl.querySelectorAll('[data-lasso-toggle]').forEach((box) => {
        box.addEventListener('click', (e) => {
          e.stopPropagation();
          const id = box.getAttribute('data-lasso-toggle');
          const found = items.find((x) => x.id === id);
          if (!found) return;
          if (selectedMap.has(id)) selectedMap.delete(id);
          else selectedMap.set(id, found);
          renderSelectionBoxes();
        });
      });
    }

    layer.addEventListener('pointerdown', (e) => {
      if (e.target.closest('[data-lasso-dock]')) return;
      const lr = layer.getBoundingClientRect();
      dragStart = { x: e.clientX - lr.left, y: e.clientY - lr.top };
      dragging = true;
      marqueeEl.style.display = 'none';
    });

    layer.addEventListener('pointermove', (e) => {
      if (!dragging || !dragStart) return;
      const lr = layer.getBoundingClientRect();
      const x = e.clientX - lr.left;
      const y = e.clientY - lr.top;
      const rect = {
        left: Math.min(dragStart.x, x),
        top: Math.min(dragStart.y, y),
        right: Math.max(dragStart.x, x),
        bottom: Math.max(dragStart.y, y)
      };
      if (rect.right - rect.left < 6 && rect.bottom - rect.top < 6) return;
      marqueeEl.style.display = 'block';
      marqueeEl.style.left = `${rect.left}px`;
      marqueeEl.style.top = `${rect.top}px`;
      marqueeEl.style.width = `${rect.right - rect.left}px`;
      marqueeEl.style.height = `${rect.bottom - rect.top}px`;

      selectedMap.clear();
      for (const item of collectDomItems()) {
        if (rectsOverlap(rect, item.rect)) {
          selectedMap.set(item.id, item);
        }
      }
      renderSelectionBoxes();
    });

    const finishDrag = () => {
      dragging = false;
      dragStart = null;
      marqueeEl.style.display = 'none';
    };
    layer.addEventListener('pointerup', finishDrag);
    layer.addEventListener('pointercancel', finishDrag);

    dockEl.addEventListener('pointerdown', (e) => e.stopPropagation());
    dockEl.querySelectorAll('[data-lasso-act]').forEach((btn) => {
      btn.addEventListener('click', () => {
        if (selectedMap.size === 0) {
          // Helpful ergonomics: auto-select first 2 visible items if user taps batch immediately
          const all = collectDomItems().slice(0, 2);
          all.forEach((it) => selectedMap.set(it.id, it));
          renderSelectionBoxes();
        }
        const chosen = Array.from(selectedMap.values());
        if (!chosen.length) {
          if (typeof api.showToast === 'function') api.showToast('No items available to lasso');
          return;
        }
        const actionKey = btn.getAttribute('data-lasso-act');
        const plan = buildBatchLassoPlan(targetAppId, chosen, actionKey);
        const res = executePlan(plan, api);
        if (res.ok) {
          close();
          showUndoPill(api, plan.summary);
        }
      });
    });

    dockEl.querySelector('[data-lasso-voice]').addEventListener('click', () => {
      openVoiceCommander(api, targetAppId);
    });
    dockEl.querySelector('[data-lasso-close]').addEventListener('click', close);

    activeKeyHandler = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        close();
      }
    };
    window.addEventListener('keydown', activeKeyHandler);

    mount.appendChild(layer);
    activeOverlayEl = layer;
    // Defer 1 frame so app-simulator layout is settled before measuring hit rects
    requestAnimationFrame(() => renderSelectionBoxes());
    return { close };
  }

  const exported = {
    openVoiceCommander,
    openBulkLasso,
    parseVoiceCommand,
    buildBatchLassoPlan,
    buildMacroPlan,
    executePlan,
    undoLastPlan,
    getExampleCommands,
    isRestrictedPackage,
    close,
    isOpen
  };

  if (typeof window !== 'undefined') {
    window.SolOSIOInput = exported;
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = exported;
  } else if (global) {
    global.SolOSIOInput = exported;
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);
