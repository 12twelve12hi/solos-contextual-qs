/**
 * Sol:OS 8 Priority + 2 Generalized Archetype App LivePaper Grayscale Simulator (Wave 3)
 * Interactive monochrome screens for Zoom, Todoist (+ 120Hz Diagram Lightbox), Calendar, Email (+ Send Reply),
 * Spotify, Kindle (+ 1-tap Pipe → Anki), ChatGPT, Anki (+ live piped Cloze cards),
 * plus generalized archetypes: MS Word (Track Changes / Redlines) and PDF Textbook Reader (Xodo/ReadEra).
 */
(function () {
  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function formatMMSS(sec) {
    const s = Math.max(0, Math.floor(sec));
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  function createAppSimulator(viewportEl, api, getLightRingMetrics) {
    let activeLightbox = null;

    function openDiagramLightbox(info) {
      activeLightbox = info;
      renderLightbox();
    }

    function closeDiagramLightbox() {
      activeLightbox = null;
      const existing = document.getElementById('sol-diagram-lightbox');
      if (existing) existing.remove();
    }

    function renderLightbox() {
      const existing = document.getElementById('sol-diagram-lightbox');
      if (existing) existing.remove();
      if (!activeLightbox) return;

      const mount = document.getElementById('dc1-modal-mount') || document.body;
      const el = document.createElement('div');
      el.id = 'sol-diagram-lightbox';
      el.className = 'sim-diagram-lightbox';
      el.innerHTML = `
        <div class="sim-lightbox-card" role="dialog" aria-modal="true" aria-label="Attached diagram preview">
          <div class="sim-lightbox-head">
            <div>
              <div class="sim-eyebrow">TODOIST INK ATTACHMENT</div>
              <div style="font-family:var(--font-display);font-size:15px;font-weight:600;">${esc(activeLightbox.label)}</div>
            </div>
            <button class="sim-btn" data-lb-close="1" style="padding:5px 10px;">✕ Close</button>
          </div>
          <div class="sim-lightbox-img-wrap">
            <img src="${activeLightbox.dataUrl}" alt="${esc(activeLightbox.label)}" />
          </div>
          <div class="sim-lightbox-foot">
            <div style="font-size:11.5px;">
              <strong>Task:</strong> ${esc(activeLightbox.taskTitle)}
              ${activeLightbox.distancePx != null ? `<span style="font-family:var(--font-mono);margin-left:6px;opacity:0.75;">(${Math.round(activeLightbox.distancePx)}px match)</span>` : ''}
            </div>
            <a class="sim-btn is-primary" href="${activeLightbox.dataUrl}" download="${esc((activeLightbox.label || 'sketch').replace(/\s+/g, '_').toLowerCase())}.png" style="text-decoration:none;padding:5px 10px;font-size:11px;">Download PNG</a>
          </div>
        </div>
      `;
      el.addEventListener('click', (e) => {
        if (e.target === el || e.target.closest('[data-lb-close]')) {
          closeDiagramLightbox();
        }
      });
      mount.appendChild(el);
    }

    function renderZoom(state) {
      const z = state.appData.zoom;
      const ring = getLightRingMetrics ? getLightRingMetrics() : { active: false, luxBoost: 0 };
      const baseBrightness = state.nightAmbience ? 0.36 : 0.78;
      const litBrightness = ring.active
        ? Math.min(1.38, baseBrightness + 0.58 + (ring.luxBoost / 120) * 0.42)
        : baseBrightness;
      const luxReadout = ring.active
        ? `${(state.nightAmbience ? 14 : 48) + ring.luxBoost} lux · Lit`
        : state.nightAmbience
          ? '14 lux · Dim'
          : '48 lux · Ambient';

      return `
        <div class="sim-app sim-zoom">
          <div class="sim-zoom-stage">
            <div class="sim-zoom-top">
              <span class="sim-zoom-pill">${api.icon('video', 12)} Zoom · HD Monochrome</span>
              <span class="sim-zoom-pill">${formatMMSS(z.callSeconds)} · E2E</span>
            </div>

            <div class="sim-zoom-rachel">
              <svg class="sim-zoom-portrait" viewBox="0 0 240 280" aria-label="Coach Rachel video stream">
                <defs>
                  <radialGradient id="rachelBg" cx="50%" cy="40%" r="60%">
                    <stop offset="0%" stop-color="#4B4B4B"/>
                    <stop offset="100%" stop-color="#191919"/>
                  </radialGradient>
                  <linearGradient id="rachelSkin" x1="0%" y1="0%" x2="100%" y2="100%">
                    <stop offset="0%" stop-color="#E2E2E2"/>
                    <stop offset="65%" stop-color="#B8B8B8"/>
                    <stop offset="100%" stop-color="#8A8A8A"/>
                  </linearGradient>
                </defs>
                <rect x="8" y="8" width="224" height="264" rx="22" fill="url(#rachelBg)" stroke="rgba(255,255,255,0.16)" stroke-width="1.5"/>
                <rect x="24" y="42" width="44" height="104" rx="4" fill="#2A2A2A" opacity="0.7"/>
                <rect x="176" y="54" width="38" height="90" rx="4" fill="#262626" opacity="0.65"/>
                <ellipse cx="120" cy="118" rx="46" ry="54" fill="#232323"/>
                <path d="M 46 270 C 52 208 82 186 120 186 C 158 186 188 208 194 270 Z" fill="#444444"/>
                <path d="M 96 188 Q 120 210 144 188" fill="none" stroke="#6E6E6E" stroke-width="3"/>
                <rect x="108" y="158" width="24" height="32" rx="10" fill="#B5B5B5"/>
                <ellipse cx="120" cy="118" rx="34" ry="43" fill="url(#rachelSkin)"/>
                <path d="M 82 114 C 82 74 158 74 158 114 C 148 92 94 92 82 114 Z" fill="#222222"/>
                <rect x="95" y="110" width="20" height="13" rx="5" fill="none" stroke="#1E1E1E" stroke-width="2.2"/>
                <rect x="125" y="110" width="20" height="13" rx="5" fill="none" stroke="#1E1E1E" stroke-width="2.2"/>
                <line x1="115" y1="116" x2="125" y2="116" stroke="#1E1E1E" stroke-width="2"/>
                <circle cx="105" cy="116" r="2.2" fill="#1A1A1A"/>
                <circle cx="135" cy="116" r="2.2" fill="#1A1A1A"/>
                <path d="M 109 138 Q 120 147 131 138" fill="none" stroke="#343434" stroke-width="2.2" stroke-linecap="round"/>
              </svg>
              <div class="sim-zoom-speaking">
                <span class="sim-waveform"><span></span><span></span><span></span><span></span></span>
                <span><strong>${esc(z.speakerName)}</strong> · ${ring.active ? '"Oh nice—I can see you clearly now!"' : '"It’s a bit dark on your side..."'}</span>
              </div>
            </div>

            <div class="sim-zoom-self ${ring.active ? 'is-lit' : ''}">
              <span class="sim-zoom-lux-tag">${luxReadout}</span>
              ${z.videoOff ? `
                <div style="flex:1;display:grid;place-items:center;color:#999;font-family:var(--font-mono);font-size:10px;">CAM OFF</div>
              ` : `
                <svg class="sim-zoom-self-svg" viewBox="0 0 146 186" style="filter: brightness(${litBrightness.toFixed(2)}) contrast(${ring.active ? '1.08' : '0.92'});">
                  <defs>
                    <radialGradient id="selfKeyLight" cx="50%" cy="38%" r="65%">
                      <stop offset="0%" stop-color="${ring.active ? '#E8E8E8' : '#3C3C3C'}"/>
                      <stop offset="100%" stop-color="${ring.active ? '#3B3B3B' : '#0E0E0E'}"/>
                    </radialGradient>
                  </defs>
                  <rect width="146" height="186" fill="url(#selfKeyLight)"/>
                  ${ring.active ? '<ellipse cx="73" cy="76" rx="34" ry="42" fill="none" stroke="#FFFFFF" stroke-width="3.5" opacity="0.55"/>' : ''}
                  <path d="M 18 186 C 24 138 46 124 73 124 C 100 124 122 138 128 186 Z" fill="${ring.active ? '#585858' : '#242424'}"/>
                  <ellipse cx="73" cy="78" rx="26" ry="33" fill="${ring.active ? '#DCDCDC' : '#6A6A6A'}"/>
                  <path d="M 47 72 C 47 40 99 40 99 72 C 90 56 56 56 47 72 Z" fill="#181818"/>
                  <circle cx="63" cy="76" r="2.2" fill="#141414"/>
                  <circle cx="83" cy="76" r="2.2" fill="#141414"/>
                  <path d="M 64 93 Q 73 99 82 93" fill="none" stroke="#222222" stroke-width="2" stroke-linecap="round"/>
                </svg>
              `}
              <div class="sim-zoom-self-meta">
                <span>You (DC1)</span>
                <span>${z.muted ? 'MUTED' : 'MIC ON'}</span>
              </div>
            </div>

            <div style="position:relative;z-index:2;font-family:var(--font-mono);font-size:10px;color:rgba(255,255,255,0.72);">
              ${esc(z.sessionTitle)}
            </div>
          </div>

          <div class="sim-zoom-controls">
            <button class="sim-zoom-btn ${z.muted ? 'is-toggled' : ''}" data-zoom-act="mute">
              ${api.icon(z.muted ? 'mic_off' : 'mic', 17)}
              <span>${z.muted ? 'Unmute' : 'Mute'}</span>
            </button>
            <button class="sim-zoom-btn ${z.videoOff ? 'is-toggled' : ''}" data-zoom-act="video">
              ${api.icon(z.videoOff ? 'eye_off' : 'video', 17)}
              <span>${z.videoOff ? 'Start Cam' : 'Stop Cam'}</span>
            </button>
            <button class="sim-zoom-btn ${ring.active ? 'is-toggled' : ''}" data-zoom-act="ring">
              ${api.icon('light_ring', 17)}
              <span>${ring.active ? 'Ring ON' : 'Light Ring'}</span>
            </button>
            <button class="sim-zoom-btn" data-zoom-act="brief">
              ${api.icon('eye', 17)}
              <span>Briefing</span>
            </button>
            <button class="sim-zoom-btn is-end" data-zoom-act="shade">
              ${api.icon('sliders', 17)}
              <span>QS Shade</span>
            </button>
          </div>
        </div>
      `;
    }

    function renderTodoist(state) {
      const td = state.appData.todoist;
      const visibleTasks = td.filter === 'today'
        ? td.tasks.filter((t) => !t.meta || /today|ink ocr|pipe|voice|zoom|email/i.test(t.meta) || t.due === 'Today' || t.fromInk)
        : td.tasks;
      const pending = visibleTasks.filter((t) => !t.done).length;
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">Todoist · ${td.filter === 'today' ? 'TODAY' : 'ALL TASKS'}</div>
              <div class="sim-title">${td.filter === 'today' ? 'Today' : 'All Tasks'} <span style="opacity:0.55;font-size:14px;">${pending} open</span></div>
            </div>
            <div style="display:flex;gap:5px;align-items:center;">
              <button class="sim-btn" data-todo-act="toggle-filter" style="padding:5px 8px;font-size:11px;">${td.filter === 'today' ? 'All' : 'Today'}</button>
              <button class="sim-btn" data-todo-act="open-lasso" style="padding:5px 8px;font-size:11px;">Lasso</button>
              <button class="sim-btn is-primary" data-todo-act="open-ink" style="display:inline-flex;align-items:center;gap:4px;padding:5px 9px;font-size:11px;">
                ${api.icon('stylus', 13)} Ink
              </button>
            </div>
          </div>
          <div class="sim-body">
            ${visibleTasks.map((task) => `
              <div class="sim-task-row ${task.done ? 'is-done' : ''} ${task.fromInk ? 'is-from-ink' : ''}">
                <button class="sim-task-check" data-todo-toggle="${esc(task.id)}" aria-label="Complete task">${task.done ? '✓' : ''}</button>
                <div class="sim-task-content">
                  <div class="sim-task-title">${esc(task.title)}</div>
                  <div class="sim-task-meta">P${task.priority || 4} · ${esc(task.meta || task.due || 'Today')}</div>
                  ${Array.isArray(task.attachments) && task.attachments.length ? `
                    <div class="sim-task-attachments">
                      ${task.attachments.map((att, aIdx) => `
                        <button type="button" class="sim-diagram-card" data-diagram-zoom="${esc(task.id)}::${aIdx}" title="Tap to zoom cropped diagram">
                          ${att.dataUrl ? `<img src="${att.dataUrl}" alt="${esc(att.label || 'Attached sketch')}"/>` : ''}
                          <div class="sim-diagram-caption">
                            <span>${esc(att.label || 'Cropped Diagram')}</span>
                            ${att.distancePx != null ? `<span>${Math.round(att.distancePx)}px ↗</span>` : '<span>↗</span>'}
                          </div>
                        </button>
                      `).join('')}
                    </div>
                  ` : ''}
                </div>
              </div>
            `).join('')}
          </div>
        </div>
      `;
    }

    function renderCalendar(state) {
      const cal = state.appData.calendar;
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">Calendar · Day View</div>
              <div class="sim-title">${esc(cal.dateLabel)}</div>
            </div>
            <div style="display:flex;gap:6px;align-items:center;">
              <button class="sim-btn" data-cal-act="free-blocks" style="padding:4px 9px;font-size:11px;">Free Blocks</button>
              <span class="sim-chip">${api.icon('clock', 12)} 8:18 PM</span>
            </div>
          </div>
          <div class="sim-body">
            ${cal.events.map((ev) => `
              <div class="sim-cal-block ${ev.current ? 'is-current' : ''} ${ev.past ? 'is-past' : ''}">
                <div class="sim-cal-time">
                  <div>${esc(ev.time)}</div>
                  <div style="opacity:0.65;font-weight:400;">${esc(ev.duration)}</div>
                </div>
                <div style="flex:1;">
                  <div style="font-weight:600;font-size:14px;">${esc(ev.title)}</div>
                  <div class="sim-task-meta">${esc(ev.location)}</div>
                </div>
                ${ev.current ? '<span class="sim-chip" style="background:var(--dc-active-bg);color:var(--dc-active-ink);">NOW</span>' : ''}
              </div>
            `).join('')}
          </div>
        </div>
      `;
    }

    function renderEmail(state) {
      const em = state.appData.email;
      const active = em.emails.find((m) => m.id === em.activeEmailId) || em.emails[0];
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">Email · Primary Inbox</div>
              <div class="sim-title">${em.emails.filter((m) => m.unread).length} Unread</div>
            </div>
            <div style="display:flex;gap:6px;">
              <button class="sim-btn" data-mail-act="decision-lens" style="padding:5px 9px;font-size:11px;">3-Bullet Lens</button>
              <button class="sim-btn" data-mail-act="compose" style="padding:5px 9px;font-size:11px;">${em.composeOpen ? 'Close' : 'Compose'}</button>
            </div>
          </div>
          <div class="sim-body">
            ${em.emails.map((m) => `
              <button class="sim-mail-item ${active && m.id === active.id ? 'is-selected' : ''}" data-mail-select="${esc(m.id)}">
                <div style="display:flex;justify-content:space-between;font-size:12px;">
                  <strong>${esc(m.from)} ${m.vip ? '· ★' : ''}</strong>
                  <span style="font-family:var(--font-mono);font-size:10px;opacity:0.72;">${esc(m.time)}</span>
                </div>
                <div style="font-size:13px;font-weight:${m.unread ? '600' : '400'};margin-top:2px;">${esc(m.subject)}</div>
                <div style="font-size:11.5px;opacity:0.72;margin-top:2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(m.preview)}</div>
              </button>
            `).join('')}
            ${active ? `<div class="sim-mail-body">${esc(active.body)}</div>` : ''}
            ${(em.composeOpen || em.draftReply) ? `
              <div class="sim-mail-body" style="border-style:dashed;display:flex;flex-direction:column;gap:8px;">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                  <span class="sim-eyebrow">Draft Reply → ${esc(active ? active.from : 'Recipient')}</span>
                  <button class="sim-btn is-primary" data-mail-act="send-reply" style="padding:4px 10px;font-size:11px;">Send Reply →</button>
                </div>
                <textarea class="shim-drawer-input" data-mail-draft="1" rows="2" placeholder="Write a calm reply...">${esc(em.draftReply || '')}</textarea>
              </div>
            ` : ''}
            ${Array.isArray(em.sentReplies) && em.sentReplies.length ? `
              <div class="sim-mail-body" style="background:var(--dc-surface);">
                <div class="sim-eyebrow" style="margin-bottom:4px;">Sent Just Now</div>
                <div>${esc(em.sentReplies[0])}</div>
              </div>
            ` : ''}
          </div>
        </div>
      `;
    }

    function renderSpotify(state) {
      const sp = state.appData.spotify;
      const pct = Math.min(100, Math.round((sp.positionSec / sp.durationSec) * 100));
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">Spotify · ${esc(sp.outputDevice)}</div>
              <div class="sim-title">Now Playing</div>
            </div>
            <span class="sim-chip">${sp.speed.toFixed(1)}× · Vol ${sp.volume}%</span>
          </div>
          <div class="sim-body" style="align-items:center;text-align:center;">
            <div class="sim-spotify-art">
              <div class="sim-spotify-center">${sp.playing ? 'PLAY' : 'PAUSE'}</div>
            </div>
            <div style="font-family:var(--font-display);font-size:18px;font-weight:600;">${esc(sp.trackTitle)}</div>
            <div style="font-size:13px;color:var(--dc-ink-secondary);">${esc(sp.artist)}</div>
            <div style="width:100%;max-width:340px;margin-top:8px;">
              <div class="sim-progress-track"><div class="sim-progress-fill" data-sp-fill="1" style="width:${pct}%"></div></div>
              <div style="display:flex;justify-content:space-between;font-family:var(--font-mono);font-size:10px;margin-top:5px;color:var(--dc-ink-secondary);">
                <span data-sp-pos="1">${formatMMSS(sp.positionSec)}</span>
                <span>${formatMMSS(sp.durationSec)}</span>
              </div>
            </div>
            <div style="display:flex;flex-wrap:wrap;justify-content:center;gap:8px;margin-top:10px;">
              <button class="sim-btn" data-sp-act="back">-15s</button>
              <button class="sim-btn is-primary" data-sp-act="play">${sp.playing ? 'Pause' : 'Play'}</button>
              <button class="sim-btn" data-sp-act="fwd">+30s</button>
              <button class="sim-btn ${sp.liked ? 'is-primary' : ''}" data-sp-act="like">${sp.liked ? '♥ Liked' : '♡ Like'}</button>
              <button class="sim-btn" data-sp-act="speed">${sp.speed}×</button>
            </div>
          </div>
        </div>
      `;
    }

    function renderKindle(state) {
      const k = state.appData.kindle;
      return `
        <div class="sim-app">
          <div class="sim-header" style="padding:8px 16px;">
            <span class="sim-eyebrow">${esc(k.bookTitle)}</span>
            <button class="sim-btn" data-kindle-act="pipe-anki" style="padding:3px 8px;font-size:10px;font-family:var(--font-mono);">Pipe → Anki</button>
          </div>
          <div class="sim-kindle-page">
            <h2>${esc(k.chapter)}</h2>
            <p>There is one timeless way of building. It is thousands of years old, and the same today as it has always been. The great traditional buildings of the past, the villages and tents and temples in which man feels at home, have always been made by people who were very close to the center of this way.</p>
            <p style="border-left:2.5px solid var(--dc-border-strong);padding-left:10px;background:var(--dc-surface);">In the same spirit, a tool becomes calm when its affordances appear exactly when needed and disappear the moment they are done—a warm reading ruler on a reflective page, a paper-white ring of light during a night conversation, a checklist that understands ink.</p>
            <p>When tools adapt organically to the task in front of you, the boundary between thought and instrument softens. You no longer navigate an operating system; you simply stay inside your work.</p>
          </div>
          <div class="sim-kindle-footer">
            <button class="sim-btn" data-kindle-act="prev" style="padding:4px 10px;">← Prev</button>
            <span>Page ${k.page} of ${k.totalPages} · ${Math.round((k.page / k.totalPages) * 100)}%</span>
            <button class="sim-btn" data-kindle-act="next" style="padding:4px 10px;">Next →</button>
          </div>
        </div>
      `;
    }

    function renderChatGPT(state) {
      const cg = state.appData.chatgpt;
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">ChatGPT · LivePaper Thread</div>
              <div class="sim-title">Contextual OS Design</div>
            </div>
            <span class="sim-chip">${cg.voiceActive ? '● Voice Listening' : 'Text Mode'}</span>
          </div>
          <div class="sim-body">
            ${cg.messages.map((m) => `
              <div class="sim-chat-msg ${m.role === 'user' ? 'is-user' : 'is-assistant'}">
                <div class="sim-eyebrow" style="margin-bottom:3px;color:inherit;opacity:0.72;">${m.role === 'user' ? 'You' : 'ChatGPT'}</div>
                <div>${esc(m.text)}</div>
              </div>
            `).join('')}
          </div>
        </div>
      `;
    }

    function renderAnki(state) {
      const an = state.appData.anki;
      const card = an.cards[an.cardIndex % an.cards.length];
      const anchorUri = card.docAnchorUri || card.sourceAnchor || '';
      let sourceBtnLabel = '';
      if (anchorUri) {
        const parsed = window.SolOSArtifact?.parseDocAnchor?.(anchorUri);
        const pageNum = card.sourcePage || parsed?.page || (anchorUri.match(/[?&]page=([^&]+)/)?.[1] || '');
        sourceBtnLabel = card.anchorLabel || (pageNum ? `↗ Source p.${pageNum}` : '↗ Source');
      }
      const frontImg = card.maskedImageUrl || card.imageDataUrl || '';
      const backImg = card.answerImageDataUrl || card.revealedImageUrl || card.originalImageDataUrl || card.originalImageUrl || '';
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">${esc(an.deckName)}</div>
              <div class="sim-title">Due: ${an.due} · Done: ${an.done}</div>
            </div>
            <span class="sim-chip">Card ${(an.cardIndex % an.cards.length) + 1}/${an.cards.length}</span>
          </div>
          <div class="sim-body">
            <div class="sim-anki-card">
              <div style="display:flex;justify-content:center;gap:6px;align-items:center;flex-wrap:wrap;">
                <span class="sim-eyebrow">FRONT</span>
                ${card.source || card.citation || card.fromPipe ? `<span class="sol-pillar-badge" data-pillar="pipe">${esc((card.source || 'PIPED').toUpperCase())}</span>` : ''}
                ${anchorUri ? `<button type="button" class="sim-anki-source-btn" data-anki-jump-anchor="${esc(anchorUri)}" title="Jump back via ${esc(anchorUri)}">${esc(sourceBtnLabel)}</button>` : ''}
              </div>
              ${frontImg ? `<img class="sim-anki-img" src="${esc(frontImg)}" alt="Occluded study diagram" />` : ''}
              <div class="sim-anki-q">${esc(card.front)}</div>
              ${an.flipped ? `
                <div class="sim-anki-a">
                  <div class="sim-eyebrow" style="margin-bottom:6px;">ANSWER</div>
                  ${backImg ? `<img class="sim-anki-img" src="${esc(backImg)}" alt="Revealed study diagram" />` : ''}
                  <div>${esc(card.back)}</div>
                  ${card.citation ? `<div style="margin-top:6px;font-family:var(--font-mono);font-size:10px;opacity:0.75;">Source: ${esc(card.citation)}</div>` : ''}
                  ${anchorUri ? `<div style="margin-top:8px;"><button type="button" class="sim-anki-source-btn is-prominent" data-anki-jump-anchor="${esc(anchorUri)}">${esc(sourceBtnLabel)} · Jump Back</button></div>` : ''}
                </div>
              ` : `
                <div>
                  <button class="sim-btn is-primary" data-anki-act="flip">Show Answer</button>
                </div>
              `}
            </div>
            ${an.flipped ? `
              <div class="sim-anki-actions">
                <button class="sim-btn" data-anki-rate="again">Again</button>
                <button class="sim-btn" data-anki-rate="hard">Hard</button>
                <button class="sim-btn is-primary" data-anki-rate="good">Good</button>
                <button class="sim-btn" data-anki-rate="easy">Easy</button>
              </div>
            ` : ''}
          </div>
        </div>
      `;
    }

    function renderWord(state) {
      const w = state.appData.word;
      const docTitle = w.docTitle || w.documentTitle || 'Document Track Changes';
      const isOoxml = w.writebackMode === 'ooxml_writeback';
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">MS Word · Archetype: word_doc_editor</div>
              <div class="sim-title" style="font-size:15px;">${esc(docTitle)}</div>
            </div>
            <div style="display:flex;gap:5px;">
              <button class="sim-btn is-primary" data-word-act="redline-lens" style="padding:4px 9px;font-size:10.5px;">Redline Lens</button>
              <button class="sim-btn" data-word-act="pipe-obligations" style="padding:4px 8px;font-size:10.5px;">Pipe</button>
            </div>
          </div>
          <div class="sim-body">
            <div class="sol-taint-strip">
              <span class="sol-taint-pill">${isOoxml ? 'OOXML WRITEBACK' : 'READ-ONLY PREVIEW'}</span>
              <span>${isOoxml ? 'OOXML revision writeback enabled.' : 'Local read-only review lens — outgoing .docx is never mutated.'}</span>
            </div>
            ${w.clauses.map((c) => {
              const delText = c.delText != null ? c.delText : (c.deletedText || '');
              const insText = c.insText != null ? c.insText : (c.insertedText || '');
              const num = c.number || c.section || '';
              return `
              <div class="sim-mail-body" style="display:flex;flex-direction:column;gap:5px;">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                  <strong style="font-size:13px;">${esc(num)} ${esc(c.heading || '')}</strong>
                  <span class="sim-chip">${esc((c.status || 'pending').toUpperCase())}</span>
                </div>
                <div style="font-size:12.5px;line-height:1.45;">
                  ${delText ? `<del style="opacity:0.58;text-decoration:line-through;">${esc(delText)}</del>` : ''}
                  ${delText && insText ? ' → ' : ''}
                  ${insText ? `<ins style="text-decoration:none;border-bottom:2px double var(--dc-ink-max);font-weight:600;">${esc(insText)}</ins>` : ''}
                </div>
                <div class="sim-task-meta">Tracked edit by ${esc(c.author || 'Editor')}${c.risk ? ` · ${esc(c.risk)}` : ''}</div>
              </div>
            `;
            }).join('')}
            <div class="sim-mail-body" style="background:var(--dc-surface);">
              <div class="sim-eyebrow" style="margin-bottom:5px;">MARGIN COMMENTS (${w.comments.length})</div>
              ${w.comments.map((cm) => `
                <div style="font-size:12px;margin-bottom:4px;"><strong>${esc(cm.clause)} ${esc(cm.author)}:</strong> ${esc(cm.text)}</div>
              `).join('')}
            </div>
          </div>
        </div>
      `;
    }

    function renderPdfTextbook(state) {
      const pdf = state.appData.pdf_textbook;
      return `
        <div class="sim-app">
          <div class="sim-header">
            <div>
              <div class="sim-eyebrow">${esc(pdf.readerName)} · Archetype: pdf_textbook_reader</div>
              <div class="sim-title" style="font-size:15px;">${esc(pdf.bookTitle)}</div>
            </div>
            <div style="display:flex;gap:5px;">
              <button class="sim-btn is-primary" data-pdf-act="occlude-diagram" style="padding:4px 9px;font-size:10.5px;">Occlude → Anki</button>
              <button class="sim-btn" data-pdf-act="pipe-anki" style="padding:4px 8px;font-size:10.5px;">Cloze</button>
            </div>
          </div>
          <div class="sim-body" style="font-family:var(--font-editorial);">
            <div style="font-family:var(--font-display);font-size:16px;font-weight:600;">${esc(pdf.section)}</div>
            <div style="padding:10px 12px;border:1.5px solid var(--dc-border-strong);border-radius:10px;background:var(--dc-surface);font-family:var(--font-mono);font-size:13.5px;text-align:center;font-weight:600;">
              ${esc(pdf.equation)}
            </div>
            <p style="margin:0;font-size:14px;line-height:1.55;"><strong>Theorem 4.3 (Spectral Decomposition).</strong> ${esc(pdf.theorem)}</p>
            <div style="border:1px solid var(--dc-border-strong);border-radius:10px;padding:8px;background:var(--dc-bg);text-align:center;">
              <svg viewBox="0 0 280 96" style="width:100%;max-width:280px;height:auto;" aria-label="Phase portrait eigenvalue diagram">
                <line x1="14" y1="48" x2="128" y2="48" stroke="#1A1A1A" stroke-width="1"/>
                <line x1="71" y1="10" x2="71" y2="86" stroke="#1A1A1A" stroke-width="1"/>
                <path d="M 32 16 Q 71 48 110 16 M 32 80 Q 71 48 110 80 M 24 28 Q 62 48 24 68 M 118 28 Q 80 48 118 68" fill="none" stroke="#1A1A1A" stroke-width="1.3"/>
                <text x="48" y="94" font-family="monospace" font-size="8" fill="#535353">Saddle (λ₁&lt;0&lt;λ₂)</text>
                <line x1="152" y1="48" x2="266" y2="48" stroke="#1A1A1A" stroke-width="1"/>
                <line x1="209" y1="10" x2="209" y2="86" stroke="#1A1A1A" stroke-width="1"/>
                <path d="M 244 26 C 234 8 182 14 182 48 C 182 74 228 74 228 48 C 228 34 198 34 198 48 C 198 55 212 55 212 48" fill="none" stroke="#1A1A1A" stroke-width="1.5"/>
                <circle cx="209" cy="48" r="2.5" fill="#1A1A1A"/>
                <text x="172" y="94" font-family="monospace" font-size="8" fill="#535353">Stable Spiral (Re λ&lt;0)</text>
              </svg>
              <div style="font-family:var(--font-mono);font-size:9.5px;color:var(--dc-ink-secondary);margin-top:4px;">${esc(pdf.diagramCaption)}</div>
            </div>
            <div class="sim-mail-body" style="background:var(--dc-surface);font-family:var(--font-sans);font-size:11.5px;">
              <div class="sim-eyebrow" style="margin-bottom:4px;">PAGE-ANCHORED MARGIN NOTES</div>
              ${pdf.marginNotes.map((n) => `<div>• ${esc(n)}</div>`).join('')}
            </div>
          </div>
          <div class="sim-kindle-footer">
            <button class="sim-btn" data-pdf-act="prev" style="padding:4px 10px;">← p.${pdf.page - 1}</button>
            <span>Page ${pdf.page} of ${pdf.totalPages}</span>
            <button class="sim-btn" data-pdf-act="next" style="padding:4px 10px;">p.${pdf.page + 1} →</button>
          </div>
        </div>
      `;
    }

    function render() {
      const state = api.getState();
      const id = state.activeAppId;
      let html = '';
      if (id === 'zoom') html = renderZoom(state);
      else if (id === 'todoist') html = renderTodoist(state);
      else if (id === 'calendar') html = renderCalendar(state);
      else if (id === 'email') html = renderEmail(state);
      else if (id === 'spotify') html = renderSpotify(state);
      else if (id === 'kindle') html = renderKindle(state);
      else if (id === 'chatgpt') html = renderChatGPT(state);
      else if (id === 'anki') html = renderAnki(state);
      else if (id === 'word') html = renderWord(state);
      else if (id === 'pdf_textbook') html = renderPdfTextbook(state);
      else html = renderZoom(state);

      viewportEl.innerHTML = html;
      bindAppEvents();
    }

    function bindAppEvents() {
      viewportEl.querySelectorAll('[data-zoom-act]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const act = btn.getAttribute('data-zoom-act');
          if (act === 'mute') {
            api.updateAppData('zoom', (z) => { z.muted = !z.muted; });
            api.showToast(api.getState().appData.zoom.muted ? 'Zoom microphone muted' : 'Zoom microphone live');
          } else if (act === 'video') {
            api.updateAppData('zoom', (z) => { z.videoOff = !z.videoOff; });
          } else if (act === 'ring') {
            api.triggerTile('zoom_light_ring', 'zoom');
          } else if (act === 'brief') {
            api.triggerTile('zoom_rachel_context_lens', 'zoom');
          } else if (act === 'shade') {
            api.toggleShade();
          }
        });
      });

      viewportEl.querySelectorAll('[data-todo-toggle]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const tid = btn.getAttribute('data-todo-toggle');
          api.updateAppData('todoist', (td) => {
            const found = td.tasks.find((t) => t.id === tid);
            if (found) found.done = !found.done;
          });
        });
      });
      const filterBtn = viewportEl.querySelector('[data-todo-act="toggle-filter"]');
      if (filterBtn) {
        filterBtn.addEventListener('click', () => {
          api.updateAppData('todoist', (td) => { td.filter = td.filter === 'today' ? 'all' : 'today'; });
        });
      }
      const openLassoBtn = viewportEl.querySelector('[data-todo-act="open-lasso"]');
      if (openLassoBtn) {
        openLassoBtn.addEventListener('click', () => api.triggerTile('todoist_bulk_lasso', 'todoist'));
      }
      const openInkBtn = viewportEl.querySelector('[data-todo-act="open-ink"]');
      if (openInkBtn) {
        openInkBtn.addEventListener('click', () => api.triggerTile('todoist-ink-checklist', 'todoist'));
      }
      viewportEl.querySelectorAll('[data-diagram-zoom]').forEach((card) => {
        card.addEventListener('click', () => {
          const [tid, idxStr] = (card.getAttribute('data-diagram-zoom') || '').split('::');
          const task = api.getState().appData.todoist.tasks.find((t) => t.id === tid);
          const att = task && task.attachments && task.attachments[Number(idxStr)];
          if (att && att.dataUrl) {
            openDiagramLightbox({
              taskTitle: task.title,
              label: att.label || 'Cropped Sketch',
              dataUrl: att.dataUrl,
              distancePx: att.distancePx
            });
          }
        });
      });

      const calFreeBtn = viewportEl.querySelector('[data-cal-act="free-blocks"]');
      if (calFreeBtn) {
        calFreeBtn.addEventListener('click', () => api.triggerTile('cal_free_blocks_lens', 'calendar'));
      }

      viewportEl.querySelectorAll('[data-mail-select]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const id = btn.getAttribute('data-mail-select');
          api.updateAppData('email', (em) => {
            em.activeEmailId = id;
            const found = em.emails.find((m) => m.id === id);
            if (found) found.unread = false;
          });
        });
      });
      const mailLensBtn = viewportEl.querySelector('[data-mail-act="decision-lens"]');
      if (mailLensBtn) {
        mailLensBtn.addEventListener('click', () => api.triggerTile('email_decision_card', 'email'));
      }
      const compBtn = viewportEl.querySelector('[data-mail-act="compose"]');
      if (compBtn) {
        compBtn.addEventListener('click', () => {
          api.updateAppData('email', (em) => { em.composeOpen = !em.composeOpen; });
        });
      }
      const draftTa = viewportEl.querySelector('[data-mail-draft]');
      if (draftTa) {
        draftTa.addEventListener('input', () => {
          api.getState().appData.email.draftReply = draftTa.value;
        });
      }
      const sendReplyBtn = viewportEl.querySelector('[data-mail-act="send-reply"]');
      if (sendReplyBtn) {
        sendReplyBtn.addEventListener('click', () => {
          const text = (api.getState().appData.email.draftReply || '').trim() || 'Sounds great, confirmed!';
          api.updateAppData('email', (em) => {
            em.sentReplies = [text, ...(em.sentReplies || [])];
            em.draftReply = '';
            em.composeOpen = false;
          });
          api.showToast('Reply sent');
        });
      }

      viewportEl.querySelectorAll('[data-sp-act]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const act = btn.getAttribute('data-sp-act');
          if (act === 'like') {
            api.triggerTile('spotify_like_track', 'spotify');
            return;
          }
          api.updateAppData('spotify', (sp) => {
            if (act === 'play') sp.playing = !sp.playing;
            if (act === 'back') sp.positionSec = Math.max(0, sp.positionSec - 15);
            if (act === 'fwd') sp.positionSec = Math.min(sp.durationSec, sp.positionSec + 30);
            if (act === 'speed') sp.speed = sp.speed === 1.0 ? 1.5 : sp.speed === 1.5 ? 2.0 : 1.0;
          });
        });
      });

      viewportEl.querySelectorAll('[data-kindle-act]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const act = btn.getAttribute('data-kindle-act');
          if (act === 'pipe-anki') {
            api.triggerTile('kindle_pipe_anki', 'kindle');
            return;
          }
          api.updateAppData('kindle', (k) => {
            k.page = act === 'next' ? Math.min(k.totalPages, k.page + 1) : Math.max(1, k.page - 1);
          });
        });
      });

      const flipBtn = viewportEl.querySelector('[data-anki-act="flip"]');
      if (flipBtn) {
        flipBtn.addEventListener('click', () => {
          api.updateAppData('anki', (an) => { an.flipped = true; });
        });
      }
      viewportEl.querySelectorAll('[data-anki-jump-anchor]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const uri = btn.getAttribute('data-anki-jump-anchor');
          if (!uri) return;
          if (window.SolOSArtifact && typeof window.SolOSArtifact.jumpToAnchor === 'function') {
            window.SolOSArtifact.jumpToAnchor(uri, api);
          } else {
            const appMatch = uri.match(/[?&]app=([^&]+)/);
            const pageMatch = uri.match(/[?&]page=([^&]+)/);
            const targetApp = appMatch ? decodeURIComponent(appMatch[1]) : 'pdf_textbook';
            const pageNum = pageMatch ? parseInt(decodeURIComponent(pageMatch[1]), 10) : null;
            if (pageNum && (targetApp === 'pdf_textbook' || targetApp === 'kindle')) {
              api.updateAppData(targetApp, (d) => { d.page = pageNum; });
            }
            api.setActiveApp(targetApp, { closeShade: true });
            api.showToast(`Applied · Jumped back via ${uri.slice(0, 48)}`, 'Applied');
          }
        });
      });
      viewportEl.querySelectorAll('[data-anki-rate]').forEach((btn) => {
        btn.addEventListener('click', () => {
          api.updateAppData('anki', (an) => {
            an.flipped = false;
            an.cardIndex += 1;
            an.done += 1;
            an.due = Math.max(0, an.due - 1);
          });
        });
      });

      // MS Word (Track Changes) events
      viewportEl.querySelectorAll('[data-word-act]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const act = btn.getAttribute('data-word-act');
          if (act === 'redline-lens') api.triggerTile('word_redline_diff_lens', 'word');
          else if (act === 'pipe-obligations') api.triggerTile('word_pipe_obligations', 'word');
        });
      });

      // PDF Textbook events
      viewportEl.querySelectorAll('[data-pdf-act]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const act = btn.getAttribute('data-pdf-act');
          if (act === 'occlude-diagram') {
            if (window.SolOSImageOcclusion && typeof window.SolOSImageOcclusion.open === 'function') {
              window.SolOSImageOcclusion.open(api);
            } else {
              api.triggerTile('pdf_equation_pipe_anki', 'pdf_textbook');
            }
          } else if (act === 'pipe-anki') {
            api.triggerTile('pdf_equation_pipe_anki', 'pdf_textbook');
          } else {
            api.updateAppData('pdf_textbook', (pdf) => {
              pdf.page = act === 'next' ? Math.min(pdf.totalPages, pdf.page + 1) : Math.max(1, pdf.page - 1);
            });
          }
        });
      });
    }

    api.subscribe((_, changeType) => {
      if (['app', 'appData', 'shims', 'shimConfig', 'ambience', 'ready'].includes(changeType)) {
        render();
      }
    });

    return { render, closeDiagramLightbox };
  }

  window.SolOSAppSimulator = {
    create: createAppSimulator
  };
})();
