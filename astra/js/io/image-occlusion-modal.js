/**
 * Sol:OS 15-Second Wacom Image Occlusion Editor (Astra V3)
 *
 * Exposes `window.SolOSImageOcclusion = { open(api, opts?), close(), isOpen(), _internals }`.
 * Designed for Daylight Computer DC1 LivePaper (60-120Hz reflective LCD, 8-bit grayscale,
 * Wacom EMR pressure/barrel-erase stylus, zero EPD workarounds, zero artificial 720ms delay).
 */
(function () {
  'use strict';

  const DECK_STORAGE_KEY = 'solos_io_last_deck_v1';
  const LOGICAL_W = 460;
  const LOGICAL_H = 266;

  // Canonical Linear Algebra §4.3 Fig 4.8 interactive label hotspots (normalized 0..1)
  const DEFAULT_HOTSPOTS = [
    {
      id: 'hs_char_eq',
      label: 'det(A − λI) = 0',
      hint: 'Characteristic polynomial equation',
      nx: 0.505,
      ny: 0.165,
      nw: 0.425,
      nh: 0.145,
      isKeyTerm: true
    },
    {
      id: 'hs_saddle',
      label: 'Saddle (λ₁ < 0 < λ₂)',
      hint: 'Unstable hyperbolic equilibrium',
      nx: 0.065,
      ny: 0.725,
      nw: 0.405,
      nh: 0.115,
      isKeyTerm: true
    },
    {
      id: 'hs_spiral',
      label: 'Stable Spiral (Re λ < 0)',
      hint: 'Damped complex-conjugate eigenvalues',
      nx: 0.525,
      ny: 0.725,
      nw: 0.415,
      nh: 0.115,
      isKeyTerm: true
    },
    {
      id: 'hs_eigen_def',
      label: 'A·v = λ·v',
      hint: 'Fundamental eigenvalue relation',
      nx: 0.075,
      ny: 0.165,
      nw: 0.315,
      nh: 0.145,
      isKeyTerm: false
    },
    {
      id: 'hs_eigenvectors',
      label: 'v₁ (unstable) / v₂ (stable)',
      hint: 'Principal invariant manifolds',
      nx: 0.11,
      ny: 0.365,
      nw: 0.31,
      nh: 0.10,
      isKeyTerm: false
    },
    {
      id: 'hs_spectral',
      label: 'A = Aᵀ ⇒ real λᵢ & orthogonal vᵢ',
      hint: 'Spectral decomposition theorem',
      nx: 0.14,
      ny: 0.875,
      nw: 0.72,
      nh: 0.095,
      isKeyTerm: false
    }
  ];

  let modalEl = null;
  let canvasEl = null;
  let ctx = null;
  let currentApi = null;
  let currentOpts = null;
  let keydownHandler = null;

  let figureSpec = null;
  let masks = []; // [{ id, number, nx, ny, nw, nh, answerLabel, hotspotId }]
  let toolMode = 'mask'; // 'mask' | 'eraser'
  let hideMode = 'hide_one'; // 'hide_one' | 'hide_all'
  let peekOriginal = false;
  let selectedDeck = 'Linear Algebra · §4.3';
  let dragState = null; // { pointerId, startX, startY, currX, currY, moved }
  let undoStack = [];
  let lastGenerationResult = null; // { artifact, receipt, cards, elapsedMs }

  // ---------------------------------------------------------------------------
  // Artifact, Anchor & Receipt Helpers (bridges window.SolOSArtifact cleanly)
  // ---------------------------------------------------------------------------

  function slugifyDoc(title) {
    const raw = String(title || 'linear-algebra').toLowerCase();
    if (raw.includes('linear algebra')) return 'linear-algebra';
    return raw
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '')
      .slice(0, 40) || 'textbook';
  }

  function extractSectionNumber(sectionStr) {
    const m = String(sectionStr || '').match(/(\d+(?:\.\d+)*)/);
    return m ? m[1] : '4.3';
  }

  function buildDocAnchorUri(spec) {
    const params = {
      app: spec.sourceApp || 'pdf_textbook',
      doc: spec.docSlug || 'linear-algebra',
      page: spec.page || 142,
      section: spec.sectionNum || '4.3'
    };
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.buildDocAnchor === 'function') {
      try {
        return window.SolOSArtifact.buildDocAnchor(params);
      } catch (_) {}
    }
    const q = [
      `app=${encodeURIComponent(String(params.app))}`,
      `doc=${encodeURIComponent(String(params.doc))}`,
      `page=${encodeURIComponent(String(params.page))}`,
      `section=${encodeURIComponent(String(params.section))}`
    ].join('&');
    return `solos://doc-anchor/v1?${q}`;
  }

  function createImmutableArtifact(spec, docAnchorUri, originalPngDataUrl, maskList) {
    const payload = {
      sourceApp: spec.sourceApp || 'pdf_textbook',
      sourcePackage: spec.packageName || 'com.xodo.pdf.reader',
      title: `${spec.bookShort} · §${spec.sectionNum} Fig 4.8 (p.${spec.page})`,
      contentText: `${spec.equation} — ${spec.diagramCaption}`,
      docAnchorUri,
      imageDataUrl: originalPngDataUrl,
      allowedSinks: ['anki'],
      taintLevel: 'private',
      metadata: {
        doc: spec.docSlug,
        page: spec.page,
        section: spec.sectionNum,
        hideMode,
        maskCount: maskList.length,
        masks: maskList.map((m) => ({
          number: m.number,
          answerLabel: m.answerLabel,
          rect: [
            Math.round(m.nx * 1000) / 1000,
            Math.round(m.ny * 1000) / 1000,
            Math.round(m.nw * 1000) / 1000,
            Math.round(m.nh * 1000) / 1000
          ]
        }))
      }
    };
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.createArtifact === 'function') {
      try {
        return window.SolOSArtifact.createArtifact(payload);
      } catch (_) {}
    }
    return Object.freeze(
      Object.assign(
        {
          artifactId: 'art_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 6),
          schemaVersion: 'artifact/1.0',
          capturedAtMs: Date.now()
        },
        payload
      )
    );
  }

  function createAppliedReceipt(artifactId, cardCount, page, deckName, cardIds) {
    const opts = {
      status: 'Applied',
      target: 'anki',
      summary: `Applied · Generated ${cardCount} Image Occlusion card${cardCount === 1 ? '' : 's'} in ${deckName} (↗ p.${page})`,
      artifactId,
      undoScope: 'full_local',
      remoteId: cardIds.join(',')
    };
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.createReceipt === 'function') {
      try {
        return window.SolOSArtifact.createReceipt(opts);
      } catch (_) {}
    }
    return Object.freeze(
      Object.assign({ receiptId: 'rcpt_' + Date.now().toString(36), timestampMs: Date.now() }, opts)
    );
  }

  function jumpBackToSource(uri, api) {
    if (typeof window !== 'undefined' && window.SolOSArtifact && typeof window.SolOSArtifact.jumpToAnchor === 'function') {
      try {
        window.SolOSArtifact.jumpToAnchor(uri, api);
        closeModal();
        return true;
      } catch (_) {}
    }
    if (api) {
      if (typeof api.updateAppData === 'function' && figureSpec && figureSpec.page) {
        api.updateAppData('pdf_textbook', (pdf) => {
          pdf.page = figureSpec.page;
        });
      }
      if (typeof api.setActiveApp === 'function') {
        api.setActiveApp(figureSpec ? figureSpec.sourceApp : 'pdf_textbook', { closeShade: true });
      }
      if (typeof api.showToast === 'function') {
        api.showToast(`Jumped back via ${uri}`);
      }
    }
    closeModal();
    return true;
  }

  function readSavedDeck(fallback) {
    try {
      const saved = localStorage.getItem(DECK_STORAGE_KEY);
      if (saved && saved.trim()) return saved.trim();
    } catch (_) {}
    return fallback;
  }

  function saveDeck(deck) {
    try {
      localStorage.setItem(DECK_STORAGE_KEY, deck);
    } catch (_) {}
  }

  // ---------------------------------------------------------------------------
  // Textbook Figure Builder & HiDPI Monochrome Canvas Renderer
  // ---------------------------------------------------------------------------

  function resolveFigureSpec(api, opts) {
    const state = api && typeof api.getState === 'function' ? api.getState() : null;
    const pdf = (state && state.appData && state.appData.pdf_textbook) || {};
    const bookTitle = (opts && opts.bookTitle) || pdf.bookTitle || 'Linear Algebra & Dynamical Systems (3rd Ed.)';
    const page = Number((opts && opts.page) || pdf.page || 142);
    const section = (opts && opts.section) || pdf.section || '§4.3 · Eigenvalues, Spectral Decomposition & Stability';
    const sectionNum = extractSectionNumber(section);
    const equation = (opts && opts.equation) || pdf.equation || 'A·v = λ·v   ⇒   det(A − λI) = 0';
    const diagramCaption =
      (opts && opts.diagramCaption) ||
      pdf.diagramCaption ||
      'Fig 4.8 · Phase portrait: Saddle (λ₁ < 0 < λ₂) vs. Stable Spiral (Re λ < 0)';

    return {
      sourceApp: (opts && opts.sourceApp) || 'pdf_textbook',
      packageName: (opts && opts.packageName) || pdf.packageName || 'com.xodo.pdf.reader',
      bookTitle,
      bookShort: bookTitle.split('(')[0].trim().slice(0, 34) || 'Linear Algebra',
      docSlug: (opts && opts.docSlug) || slugifyDoc(bookTitle),
      page,
      section,
      sectionNum,
      equation,
      diagramCaption,
      hotspots: (opts && Array.isArray(opts.hotspots) && opts.hotspots.length ? opts.hotspots : DEFAULT_HOTSPOTS).map(
        (h) => Object.assign({}, h)
      )
    };
  }

  function roundRect(c, x, y, w, h, r) {
    const rad = Math.min(r, w * 0.5, h * 0.5);
    c.beginPath();
    c.moveTo(x + rad, y);
    c.arcTo(x + w, y, x + w, y + h, rad);
    c.arcTo(x + w, y + h, x, y + h, rad);
    c.arcTo(x, y + h, x, y, rad);
    c.arcTo(x, y, x + w, y, rad);
    c.closePath();
  }

  function drawArrowHead(c, tx, ty, angle, size) {
    c.save();
    c.fillStyle = '#1A1A1A';
    c.beginPath();
    c.moveTo(tx, ty);
    c.lineTo(tx - size * Math.cos(angle - 0.42), ty - size * Math.sin(angle - 0.42));
    c.lineTo(tx - size * Math.cos(angle + 0.42), ty - size * Math.sin(angle + 0.42));
    c.closePath();
    c.fill();
    c.restore();
  }

  /**
   * Renders the crisp 8-bit monochrome textbook figure + optional occlusion masks onto any 2D context.
   * `renderOpts`:
   *   - `masks`: array of masks to render
   *   - `activeMaskIndex`: index of the card's active target mask (`null` = live editor view showing all masks active)
   *   - `hideMode`: `'hide_one' | 'hide_all'`
   *   - `revealActiveOnly`: if true, draws the active mask as a dashed reveal outline (answer side of Anki card)
   *   - `showHotspotHints`: subtle dotted hints on unmasked hotspots in editor mode
   *   - `dragPreview`: live drag rectangle `{ x, y, w, h }`
   */
  function drawTextbookFigure(c, W, H, spec, renderOpts) {
    const opts = renderOpts || {};
    c.save();

    // Pure Sol:OS paper-white ground (--os-0)
    c.fillStyle = '#FFFFFF';
    c.fillRect(0, 0, W, H);

    // Subtle paper border
    c.strokeStyle = '#D4D4D4';
    c.lineWidth = 1;
    c.strokeRect(0.5, 0.5, W - 1, H - 1);

    // Top figure citation strip
    c.fillStyle = '#F7F7F7';
    c.fillRect(1, 1, W - 2, 26);
    c.strokeStyle = '#D4D4D4';
    c.beginPath();
    c.moveTo(1, 27);
    c.lineTo(W - 1, 27);
    c.stroke();

    c.fillStyle = '#535353';
    c.font = '600 9.5px ui-monospace, SFMono-Regular, Menlo, monospace';
    c.textAlign = 'left';
    c.textBaseline = 'middle';
    c.fillText(`${spec.bookShort.toUpperCase()} · §${spec.sectionNum} · FIG 4.8`, 12, 14);
    c.textAlign = 'right';
    c.fillText(`p.${spec.page}`, W - 12, 14);

    // Top Equation Band (A·v = λ·v  ⇒  det(A − λI) = 0)
    const eqY = 36;
    const eqH = 44;
    c.fillStyle = '#F7F7F7';
    roundRect(c, 16, eqY, W - 32, eqH, 8);
    c.fill();
    c.strokeStyle = '#1A1A1A';
    c.lineWidth = 1.4;
    c.stroke();

    c.fillStyle = '#1A1A1A';
    c.textAlign = 'center';
    c.textBaseline = 'middle';
    c.font = '700 17px Georgia, "Times New Roman", serif';
    c.fillText('A · v = λ · v', W * 0.23, eqY + eqH * 0.48);

    c.fillStyle = '#535353';
    c.font = '600 15px ui-monospace, monospace';
    c.fillText('⇒', W * 0.44, eqY + eqH * 0.5);

    c.fillStyle = '#1A1A1A';
    c.font = '700 16.5px ui-monospace, SFMono-Regular, Menlo, monospace';
    c.fillText('det(A − λI) = 0', W * 0.715, eqY + eqH * 0.48);

    // Phase Portrait Panels (Left: Saddle, Right: Stable Spiral)
    const panelY = 92;
    const panelH = 132;
    const panelW = (W - 44) * 0.5;
    const leftX = 16;
    const rightX = 28 + panelW;

    // Left Panel: Saddle (λ₁ < 0 < λ₂)
    c.fillStyle = '#FFFFFF';
    roundRect(c, leftX, panelY, panelW, panelH, 8);
    c.fill();
    c.strokeStyle = '#858585';
    c.lineWidth = 1;
    c.stroke();

    const lCx = leftX + panelW * 0.5;
    const lCy = panelY + 54;
    c.strokeStyle = '#858585';
    c.lineWidth = 1;
    c.beginPath();
    c.moveTo(leftX + 16, lCy);
    c.lineTo(leftX + panelW - 16, lCy);
    c.moveTo(lCx, panelY + 14);
    c.lineTo(lCx, panelY + 94);
    c.stroke();

    // Eigenvector axes (bold)
    c.strokeStyle = '#1A1A1A';
    c.lineWidth = 1.6;
    c.beginPath();
    c.moveTo(lCx - 42, lCy - 30);
    c.lineTo(lCx + 42, lCy + 30);
    c.moveTo(lCx - 42, lCy + 30);
    c.lineTo(lCx + 42, lCy - 30);
    c.stroke();
    drawArrowHead(c, lCx + 42, lCy - 30, Math.atan2(-30, 42), 5.5);
    drawArrowHead(c, lCx - 42, lCy + 30, Math.atan2(30, -42), 5.5);

    // Hyperbolic trajectories
    c.strokeStyle = '#343434';
    c.lineWidth = 1.25;
    c.beginPath();
    c.moveTo(lCx - 46, lCy - 20);
    c.quadraticCurveTo(lCx, lCy - 4, lCx + 46, lCy - 20);
    c.moveTo(lCx - 46, lCy + 20);
    c.quadraticCurveTo(lCx, lCy + 4, lCx + 46, lCy + 20);
    c.moveTo(lCx - 54, lCy - 12);
    c.quadraticCurveTo(lCx - 16, lCy, lCx - 54, lCy + 12);
    c.moveTo(lCx + 54, lCy - 12);
    c.quadraticCurveTo(lCx + 16, lCy, lCx + 54, lCy + 12);
    c.stroke();

    c.fillStyle = '#1A1A1A';
    c.beginPath();
    c.arc(lCx, lCy, 3, 0, Math.PI * 2);
    c.fill();

    // Eigenvector labels
    c.fillStyle = '#343434';
    c.font = '600 9px ui-monospace, monospace';
    c.textAlign = 'left';
    c.fillText('v₁ (unstable)', leftX + 20, panelY + 19);
    c.textAlign = 'right';
    c.fillText('v₂ (stable)', leftX + panelW - 14, panelY + 19);

    // Left bottom label
    c.fillStyle = '#1A1A1A';
    c.font = '700 11.5px ui-monospace, SFMono-Regular, Menlo, monospace';
    c.textAlign = 'center';
    c.fillText('Saddle (λ₁ < 0 < λ₂)', lCx, panelY + panelH - 16);

    // Right Panel: Stable Spiral (Re λ < 0)
    c.fillStyle = '#FFFFFF';
    roundRect(c, rightX, panelY, panelW, panelH, 8);
    c.fill();
    c.strokeStyle = '#858585';
    c.lineWidth = 1;
    c.stroke();

    const rCx = rightX + panelW * 0.5;
    const rCy = panelY + 54;
    c.strokeStyle = '#858585';
    c.lineWidth = 1;
    c.beginPath();
    c.moveTo(rightX + 16, rCy);
    c.lineTo(rightX + panelW - 16, rCy);
    c.moveTo(rCx, panelY + 14);
    c.lineTo(rCx, panelY + 94);
    c.stroke();

    // Logarithmic spiral converging inward
    c.strokeStyle = '#1A1A1A';
    c.lineWidth = 1.65;
    c.beginPath();
    for (let i = 0; i <= 96; i++) {
      const t = i / 96;
      const theta = t * Math.PI * 4.2 + 0.3;
      const rad = 40 * Math.pow(1 - t, 1.15);
      const sx = rCx + Math.cos(theta) * rad * 1.18;
      const sy = rCy + Math.sin(theta) * rad * 0.78;
      if (i === 0) c.moveTo(sx, sy);
      else c.lineTo(sx, sy);
    }
    c.stroke();
    drawArrowHead(c, rCx + 27, rCy + 12, 2.35, 5.5);

    c.fillStyle = '#1A1A1A';
    c.beginPath();
    c.arc(rCx, rCy, 3.2, 0, Math.PI * 2);
    c.fill();

    // Right bottom label
    c.fillStyle = '#1A1A1A';
    c.font = '700 11.5px ui-monospace, SFMono-Regular, Menlo, monospace';
    c.textAlign = 'center';
    c.fillText('Stable Spiral (Re λ < 0)', rCx, panelY + panelH - 16);

    // Bottom Spectral Theorem strip
    c.fillStyle = '#F7F7F7';
    roundRect(c, 16, 232, W - 32, 24, 6);
    c.fill();
    c.strokeStyle = '#D4D4D4';
    c.lineWidth = 1;
    c.stroke();
    c.fillStyle = '#343434';
    c.font = '600 10px ui-monospace, SFMono-Regular, Menlo, monospace';
    c.textAlign = 'center';
    c.fillText('Symmetric A = Aᵀ ⇒ real λᵢ & orthogonal eigenvectors', W * 0.5, 244);

    // Subtle hotspot target cues when in live editor mode
    if (opts.showHotspotHints && !peekOriginal) {
      c.save();
      c.strokeStyle = 'rgba(83, 83, 83, 0.35)';
      c.lineWidth = 1;
      c.setLineDash([3, 3]);
      for (const hs of spec.hotspots) {
        if (!hs.isKeyTerm) continue;
        const alreadyMasked = (opts.masks || []).some((m) => m.hotspotId === hs.id);
        if (alreadyMasked) continue;
        roundRect(c, hs.nx * W, hs.ny * H, hs.nw * W, hs.nh * H, 5);
        c.stroke();
      }
      c.restore();
    }

    // Occlusion Masks Layer
    const list = opts.masks || [];
    const activeIdx = typeof opts.activeMaskIndex === 'number' ? opts.activeMaskIndex : null;
    const mode = opts.hideMode || 'hide_one';

    for (let i = 0; i < list.length; i++) {
      const m = list[i];
      const mx = m.nx * W;
      const my = m.ny * H;
      const mw = m.nw * W;
      const mh = m.nh * H;

      const isTarget = activeIdx === null || i === activeIdx;
      if (activeIdx !== null && mode === 'hide_one' && !isTarget) {
        continue; // Hide One, Guess One: show sibling labels unmasked
      }

      if (opts.revealActiveOnly && isTarget) {
        // Answer side of Anki card: highlight revealed answer with dashed monochrome frame
        c.save();
        c.strokeStyle = '#1A1A1A';
        c.lineWidth = 2.2;
        c.setLineDash([5, 3]);
        roundRect(c, mx - 2, my - 2, mw + 4, mh + 4, 6);
        c.stroke();
        c.setLineDash([]);
        c.fillStyle = '#1A1A1A';
        roundRect(c, mx - 2, Math.max(2, my - 15), 42, 13, 3);
        c.fill();
        c.fillStyle = '#FFFFFF';
        c.font = '700 8.5px ui-monospace, monospace';
        c.textAlign = 'center';
        c.textBaseline = 'middle';
        c.fillText(`ANS #${m.number}`, mx + 19, Math.max(8.5, my - 8.5));
        c.restore();
        continue;
      }

      c.save();
      if (isTarget) {
        // Active solid monochrome occlusion mask ([ ? N ])
        c.fillStyle = '#1A1A1A';
        roundRect(c, mx, my, mw, mh, 6);
        c.fill();
        c.strokeStyle = '#000000';
        c.lineWidth = 1.5;
        c.stroke();

        // Subtle inner white hairline for ultra-crisp DC1 reflective readability
        c.strokeStyle = 'rgba(255, 255, 255, 0.35)';
        c.lineWidth = 1;
        roundRect(c, mx + 2.5, my + 2.5, Math.max(4, mw - 5), Math.max(4, mh - 5), 4);
        c.stroke();

        c.fillStyle = '#FFFFFF';
        c.font = '700 12px ui-monospace, SFMono-Regular, Menlo, monospace';
        c.textAlign = 'center';
        c.textBaseline = 'middle';
        c.fillText(`[ ? ${m.number} ]`, mx + mw * 0.5, my + mh * 0.5);
      } else {
        // Non-target sibling mask in Hide All mode: muted Sol:OS mid-gray (#535353)
        c.fillStyle = '#535353';
        roundRect(c, mx, my, mw, mh, 6);
        c.fill();
        c.strokeStyle = '#343434';
        c.lineWidth = 1.2;
        c.stroke();

        c.fillStyle = '#F7F7F7';
        c.font = '600 10.5px ui-monospace, SFMono-Regular, Menlo, monospace';
        c.textAlign = 'center';
        c.textBaseline = 'middle';
        c.fillText(`[ · ${m.number} ]`, mx + mw * 0.5, my + mh * 0.5);
      }
      c.restore();
    }

    // Live drag rubber-band box
    if (opts.dragPreview) {
      const dp = opts.dragPreview;
      c.save();
      c.fillStyle = 'rgba(26, 26, 26, 0.16)';
      c.strokeStyle = '#1A1A1A';
      c.lineWidth = 1.6;
      c.setLineDash([4, 3]);
      roundRect(c, dp.x, dp.y, dp.w, dp.h, 5);
      c.fill();
      c.stroke();
      c.restore();
    }

    c.restore();
  }

  function renderFigureToDataUrl(spec, renderOpts) {
    if (typeof document === 'undefined') {
      return 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=';
    }
    const scale = 2;
    const off = document.createElement('canvas');
    off.width = LOGICAL_W * scale;
    off.height = LOGICAL_H * scale;
    const c = off.getContext('2d');
    if (!c) return '';
    c.scale(scale, scale);
    drawTextbookFigure(c, LOGICAL_W, LOGICAL_H, spec, renderOpts);
    return off.toDataURL('image/png');
  }

  // ---------------------------------------------------------------------------
  // Mask Manipulation (Tap Hotspot, Drag Custom Box, Preset, Erase, Undo)
  // ---------------------------------------------------------------------------

  function snapshotUndo() {
    undoStack.push(masks.map((m) => Object.assign({}, m)));
    if (undoStack.length > 25) undoStack.shift();
  }

  function renumberMasks() {
    for (let i = 0; i < masks.length; i++) {
      masks[i].number = i + 1;
    }
  }

  function findHotspotAt(nx, ny) {
    if (!figureSpec || !figureSpec.hotspots) return null;
    for (const hs of figureSpec.hotspots) {
      if (nx >= hs.nx - 0.02 && nx <= hs.nx + hs.nw + 0.02 && ny >= hs.ny - 0.02 && ny <= hs.ny + hs.nh + 0.02) {
        return hs;
      }
    }
    return null;
  }

  function findOverlappingHotspot(nx, ny, nw, nh) {
    if (!figureSpec || !figureSpec.hotspots) return null;
    let best = null;
    let bestArea = 0;
    for (const hs of figureSpec.hotspots) {
      const ix = Math.max(0, Math.min(nx + nw, hs.nx + hs.nw) - Math.max(nx, hs.nx));
      const iy = Math.max(0, Math.min(ny + nh, hs.ny + hs.nh) - Math.max(ny, hs.ny));
      const area = ix * iy;
      if (area > bestArea) {
        bestArea = area;
        best = hs;
      }
    }
    return bestArea > 0.001 ? best : null;
  }

  function findMaskIndexAt(nx, ny) {
    for (let i = masks.length - 1; i >= 0; i--) {
      const m = masks[i];
      if (nx >= m.nx - 0.01 && nx <= m.nx + m.nw + 0.01 && ny >= m.ny - 0.01 && ny <= m.ny + m.nh + 0.01) {
        return i;
      }
    }
    return -1;
  }

  function addMaskFromNormalized(rect, answerLabel, hotspotId) {
    snapshotUndo();
    const nx = Math.max(0.02, Math.min(0.92, rect.nx));
    const ny = Math.max(0.04, Math.min(0.90, rect.ny));
    const nw = Math.max(0.08, Math.min(1 - nx - 0.02, rect.nw));
    const nh = Math.max(0.08, Math.min(1 - ny - 0.02, rect.nh));
    const nextNum = masks.length + 1;
    masks.push({
      id: 'msk_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 5),
      number: nextNum,
      nx,
      ny,
      nw,
      nh,
      answerLabel: answerLabel || `Masked Region #${nextNum}`,
      hotspotId: hotspotId || null
    });
    renumberMasks();
    lastGenerationResult = null;
    syncUi();
  }

  function applyAutoMaskKeyTerms(count) {
    if (!figureSpec) return;
    snapshotUndo();
    const keyHotspots = figureSpec.hotspots.filter((h) => h.isKeyTerm);
    const chosen = count ? keyHotspots.slice(0, count) : keyHotspots;
    masks = chosen.map((hs, idx) => ({
      id: 'msk_' + (idx + 1) + '_' + hs.id,
      number: idx + 1,
      nx: hs.nx,
      ny: hs.ny,
      nw: hs.nw,
      nh: hs.nh,
      answerLabel: hs.label,
      hotspotId: hs.id
    }));
    lastGenerationResult = null;
    syncUi();
    setHint(`Auto-masked ${masks.length} key terms — tap Generate ${masks.length} Occlusion Cards → Anki`);
  }

  function eraseMaskAt(nx, ny) {
    const idx = findMaskIndexAt(nx, ny);
    if (idx < 0) return false;
    snapshotUndo();
    masks.splice(idx, 1);
    renumberMasks();
    lastGenerationResult = null;
    syncUi();
    return true;
  }

  function removeMaskByIndex(idx) {
    if (idx < 0 || idx >= masks.length) return;
    snapshotUndo();
    masks.splice(idx, 1);
    renumberMasks();
    lastGenerationResult = null;
    syncUi();
  }

  function undoLastMaskOp() {
    if (!undoStack.length) return;
    masks = undoStack.pop();
    renumberMasks();
    lastGenerationResult = null;
    syncUi();
  }

  // ---------------------------------------------------------------------------
  // Instant (<16ms) Card Generation → Live Anki + Immutable CapturedArtifact
  // ---------------------------------------------------------------------------

  function generateOcclusionCards(apiOverride) {
    const api = apiOverride || currentApi;
    if (!figureSpec || !masks.length) {
      setHint('Tap a label, drag a box, or click Auto-Mask Key Terms (3) first.');
      return null;
    }

    const t0 = typeof performance !== 'undefined' ? performance.now() : Date.now();
    const docAnchorUri = buildDocAnchorUri(figureSpec);
    const originalPng = renderFigureToDataUrl(figureSpec, { masks: [], showHotspotHints: false });
    const artifact = createImmutableArtifact(figureSpec, docAnchorUri, originalPng, masks);

    const newCards = masks.map((mask, idx) => {
      const maskedPng = renderFigureToDataUrl(figureSpec, {
        masks,
        activeMaskIndex: idx,
        hideMode,
        revealActiveOnly: false,
        showHotspotHints: false
      });
      const revealPng = renderFigureToDataUrl(figureSpec, {
        masks,
        activeMaskIndex: idx,
        hideMode,
        revealActiveOnly: true,
        showHotspotHints: false
      });
      const cardId = 'io_occ_' + Date.now().toString(36) + '_' + (idx + 1);
      return {
        id: cardId,
        kind: 'image_occlusion',
        front: `[Image Occlusion ${idx + 1}/${masks.length}] Identify [ ? ${mask.number} ] — ${figureSpec.bookShort} §${figureSpec.sectionNum}`,
        back: `${mask.answerLabel} — ${figureSpec.diagramCaption}`,
        clozeHint: `Mask #${mask.number} · ${hideMode === 'hide_all' ? 'Hide All, Guess One' : 'Hide One, Guess One'}`,
        source: 'PDF Occlusion',
        citation: `${figureSpec.bookShort} · p.${figureSpec.page} (§${figureSpec.sectionNum})`,
        docAnchorUri,
        anchorLabel: `↗ Back to p.${figureSpec.page}`,
        artifactId: artifact.artifactId,
        imageDataUrl: maskedPng,
        answerImageDataUrl: revealPng,
        originalImageDataUrl: originalPng,
        maskIndex: mask.number,
        maskTotal: masks.length,
        hideMode,
        deck: selectedDeck,
        fromPipe: 'pdf_image_occlusion'
      };
    });

    // Inject directly into live Anki (appData.anki.cards) synchronously — ZERO 720ms dead delay!
    if (api && typeof api.updateAppData === 'function') {
      api.updateAppData('anki', (an) => {
        if (!Array.isArray(an.cards)) an.cards = [];
        an.cards.unshift(...newCards);
        an.due = (Number(an.due) || 0) + newCards.length;
        an.cardIndex = 0;
        an.flipped = false;
        an.deckName = selectedDeck;
      });
    }

    const receipt = createAppliedReceipt(
      artifact.artifactId,
      newCards.length,
      figureSpec.page,
      selectedDeck,
      newCards.map((c) => c.id)
    );

    const elapsedMs = Math.max(
      1,
      Math.round(((typeof performance !== 'undefined' ? performance.now() : Date.now()) - t0) * 10) / 10
    );

    lastGenerationResult = {
      artifact,
      receipt,
      cards: newCards,
      docAnchorUri,
      elapsedMs
    };

    if (api && typeof api.showToast === 'function') {
      api.showToast(`Applied · ${newCards.length} Occlusion cards → Anki (${elapsedMs}ms · ↗ p.${figureSpec.page})`);
    }

    syncUi();
    return lastGenerationResult;
  }

  function undoLastGeneration() {
    if (!lastGenerationResult || !lastGenerationResult.cards.length) return;
    const ids = new Set(lastGenerationResult.cards.map((c) => c.id));
    const count = lastGenerationResult.cards.length;
    if (currentApi && typeof currentApi.updateAppData === 'function') {
      currentApi.updateAppData('anki', (an) => {
        if (!Array.isArray(an.cards)) return;
        an.cards = an.cards.filter((c) => !ids.has(c.id));
        an.due = Math.max(0, (Number(an.due) || 0) - count);
        an.cardIndex = 0;
        an.flipped = false;
      });
    }
    if (currentApi && typeof currentApi.showToast === 'function') {
      currentApi.showToast(`Undone · Removed ${count} occlusion card${count === 1 ? '' : 's'} from Anki`);
    }
    lastGenerationResult = null;
    syncUi();
  }

  // ---------------------------------------------------------------------------
  // Live Canvas Redraw & Pointer Interaction (Tap, Drag, Barrel-Erase)
  // ---------------------------------------------------------------------------

  function redrawCanvas() {
    if (!ctx || !canvasEl || !figureSpec) return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const targetW = Math.round(LOGICAL_W * dpr);
    const targetH = Math.round(LOGICAL_H * dpr);
    if (canvasEl.width !== targetW || canvasEl.height !== targetH) {
      canvasEl.width = targetW;
      canvasEl.height = targetH;
    }

    ctx.save();
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    let dragPreview = null;
    if (dragState && dragState.moved) {
      dragPreview = {
        x: Math.min(dragState.startX, dragState.currX),
        y: Math.min(dragState.startY, dragState.currY),
        w: Math.abs(dragState.currX - dragState.startX),
        h: Math.abs(dragState.currY - dragState.startY)
      };
    }

    drawTextbookFigure(ctx, LOGICAL_W, LOGICAL_H, figureSpec, {
      masks: peekOriginal ? [] : masks,
      activeMaskIndex: null,
      hideMode,
      showHotspotHints: true,
      dragPreview
    });
    ctx.restore();
  }

  function bindCanvasEvents() {
    if (!canvasEl) return;

    function getLogicalXY(e) {
      const rect = canvasEl.getBoundingClientRect();
      const rx = rect.width > 0 ? (e.clientX - rect.left) / rect.width : 0;
      const ry = rect.height > 0 ? (e.clientY - rect.top) / rect.height : 0;
      return {
        nx: Math.max(0, Math.min(1, rx)),
        ny: Math.max(0, Math.min(1, ry)),
        lx: Math.max(0, Math.min(LOGICAL_W, rx * LOGICAL_W)),
        ly: Math.max(0, Math.min(LOGICAL_H, ry * LOGICAL_H))
      };
    }

    function updateEmrBadge(pointerType, erasing, barrel) {
      if (!modalEl) return;
      const badge = modalEl.querySelector('.io-occ-emr-pill');
      if (!badge) return;
      if (barrel) badge.textContent = 'Barrel Erase';
      else if (erasing) badge.textContent = 'Eraser Active';
      else if (pointerType === 'pen') badge.textContent = 'Wacom EMR';
      else badge.textContent = 'Stylus / Pointer';
    }

    canvasEl.addEventListener('pointerdown', (e) => {
      const isBarrel = e.pointerType === 'pen' && (e.buttons & 2) !== 0;
      const isTailEraser = e.pointerType === 'pen' && (e.buttons & 32) !== 0;
      if (e.button !== 0 && e.pointerType === 'mouse' && !isBarrel) return;

      const erasing = toolMode === 'eraser' || isBarrel || isTailEraser;
      updateEmrBadge(e.pointerType, erasing, isBarrel);

      const { nx, ny, lx, ly } = getLogicalXY(e);
      canvasEl.setPointerCapture?.(e.pointerId);

      if (erasing) {
        if (eraseMaskAt(nx, ny)) {
          setHint('Erased occlusion mask');
        }
        dragState = { pointerId: e.pointerId, erasing: true, startX: lx, startY: ly, currX: lx, currY: ly, moved: false };
        return;
      }

      dragState = {
        pointerId: e.pointerId,
        erasing: false,
        startX: lx,
        startY: ly,
        currX: lx,
        currY: ly,
        moved: false
      };
      redrawCanvas();
    });

    canvasEl.addEventListener('pointermove', (e) => {
      if (!dragState || dragState.pointerId !== e.pointerId) return;
      const { nx, ny, lx, ly } = getLogicalXY(e);
      if (dragState.erasing) {
        eraseMaskAt(nx, ny);
        return;
      }
      dragState.currX = lx;
      dragState.currY = ly;
      if (Math.hypot(lx - dragState.startX, ly - dragState.startY) >= 10) {
        dragState.moved = true;
      }
      redrawCanvas();
    });

    function finishPointer(e, canceled) {
      if (!dragState || (e && dragState.pointerId !== e.pointerId)) return;
      const state = dragState;
      dragState = null;

      if (canceled || state.erasing) {
        redrawCanvas();
        return;
      }

      if (state.moved) {
        const rx = Math.min(state.startX, state.currX) / LOGICAL_W;
        const ry = Math.min(state.startY, state.currY) / LOGICAL_H;
        const rw = Math.max(0.08, Math.abs(state.currX - state.startX) / LOGICAL_W);
        const rh = Math.max(0.08, Math.abs(state.currY - state.startY) / LOGICAL_H);
        const hitHs = findOverlappingHotspot(rx, ry, rw, rh);
        addMaskFromNormalized(
          { nx: rx, ny: ry, nw: rw, nh: rh },
          hitHs ? hitHs.label : `Region #${masks.length + 1}`,
          hitHs ? hitHs.id : null
        );
        setHint(`Placed mask [ ? ${masks.length} ]${hitHs ? ` (${hitHs.label})` : ''}`);
      } else {
        // 1-Tap placement: snap to detected label hotspot or place crisp default box
        const nx = state.startX / LOGICAL_W;
        const ny = state.startY / LOGICAL_H;
        const existingIdx = findMaskIndexAt(nx, ny);
        if (existingIdx >= 0) {
          // Tapping an existing mask selects its answer label input for quick edit
          const inp = modalEl && modalEl.querySelector(`[data-mask-input="${existingIdx}"]`);
          if (inp) inp.focus();
          redrawCanvas();
          return;
        }
        const hs = findHotspotAt(nx, ny);
        if (hs) {
          addMaskFromNormalized({ nx: hs.nx, ny: hs.ny, nw: hs.nw, nh: hs.nh }, hs.label, hs.id);
          setHint(`Snapped mask [ ? ${masks.length} ] onto "${hs.label}"`);
        } else {
          const nw = 0.24;
          const nh = 0.12;
          addMaskFromNormalized(
            { nx: nx - nw * 0.5, ny: ny - nh * 0.5, nw, nh },
            `Term #${masks.length + 1}`,
            null
          );
          setHint(`Placed mask [ ? ${masks.length} ] — edit label below or drag another`);
        }
      }
    }

    canvasEl.addEventListener('pointerup', (e) => finishPointer(e, false));
    canvasEl.addEventListener('pointercancel', (e) => finishPointer(e, true));
  }

  // ---------------------------------------------------------------------------
  // DOM Sync & Modal Lifecycle
  // ---------------------------------------------------------------------------

  function setHint(text) {
    if (!modalEl) return;
    const el = modalEl.querySelector('.io-occ-canvas-hint');
    if (el) el.textContent = text;
  }

  function syncUi() {
    if (!modalEl || !figureSpec) return;

    // Toolbar chips
    const maskBtn = modalEl.querySelector('[data-tool="mask"]');
    const eraserBtn = modalEl.querySelector('[data-tool="eraser"]');
    const hideOneBtn = modalEl.querySelector('[data-hide="hide_one"]');
    const hideAllBtn = modalEl.querySelector('[data-hide="hide_all"]');
    const peekBtn = modalEl.querySelector('[data-action="peek"]');
    const stage = modalEl.querySelector('.io-occ-stage');

    if (maskBtn) maskBtn.classList.toggle('is-active', toolMode === 'mask');
    if (eraserBtn) eraserBtn.classList.toggle('is-active', toolMode === 'eraser');
    if (hideOneBtn) hideOneBtn.classList.toggle('is-active', hideMode === 'hide_one');
    if (hideAllBtn) hideAllBtn.classList.toggle('is-active', hideMode === 'hide_all');
    if (peekBtn) peekBtn.classList.toggle('is-active', peekOriginal);
    if (stage) stage.classList.toggle('is-eraser', toolMode === 'eraser');

    // Masks strip
    const strip = modalEl.querySelector('.io-occ-masks-strip');
    if (strip) {
      strip.innerHTML = '';
      if (!masks.length) {
        const empty = document.createElement('div');
        empty.className = 'io-occ-masks-empty';
        empty.textContent = '0 masks placed · Tap any equation/label on the figure, drag a box, or click Auto-Mask Key Terms (3).';
        strip.appendChild(empty);
      } else {
        masks.forEach((m, idx) => {
          const row = document.createElement('div');
          row.className = 'io-occ-mask-row';

          const badge = document.createElement('span');
          badge.className = 'io-occ-mask-badge';
          badge.textContent = `[ ? ${m.number} ]`;

          const input = document.createElement('input');
          input.type = 'text';
          input.className = 'io-occ-mask-input';
          input.setAttribute('data-mask-input', String(idx));
          input.value = m.answerLabel;
          input.setAttribute('aria-label', `Answer label for mask ${m.number}`);
          input.addEventListener('input', () => {
            m.answerLabel = input.value;
          });

          const del = document.createElement('button');
          del.type = 'button';
          del.className = 'io-occ-mask-del';
          del.textContent = '×';
          del.title = `Remove mask #${m.number}`;
          del.addEventListener('click', () => removeMaskByIndex(idx));

          row.appendChild(badge);
          row.appendChild(input);
          row.appendChild(del);
          strip.appendChild(row);
        });
      }
    }

    // Generate CTA
    const genBtn = modalEl.querySelector('[data-action="generate"]');
    if (genBtn) {
      const n = masks.length;
      genBtn.disabled = n === 0;
      genBtn.textContent = n > 0
        ? `Generate ${n} Occlusion Card${n === 1 ? '' : 's'} → Anki`
        : 'Place ≥1 Mask to Generate';
    }

    // Truthful Applied Receipt Drawer
    const drawer = modalEl.querySelector('.io-occ-receipt-drawer');
    if (drawer) {
      if (!lastGenerationResult) {
        drawer.hidden = true;
      } else {
        drawer.hidden = false;
        const { receipt, cards, docAnchorUri, elapsedMs } = lastGenerationResult;
        const statusEl = drawer.querySelector('.io-occ-receipt-status');
        if (statusEl) {
          statusEl.innerHTML = `<span class="io-occ-receipt-pill">${receipt.status || 'Applied'}</span><span>${cards.length} card${cards.length === 1 ? '' : 's'} injected in ${elapsedMs}ms · ${selectedDeck}</span>`;
        }
        const thumbsEl = drawer.querySelector('.io-occ-receipt-thumbs');
        if (thumbsEl) {
          thumbsEl.innerHTML = '';
          cards.forEach((card) => {
            const tc = document.createElement('div');
            tc.className = 'io-occ-thumb-card';
            const img = document.createElement('img');
            img.className = 'io-occ-thumb-img';
            img.src = card.imageDataUrl;
            img.alt = card.front;
            const cap = document.createElement('div');
            cap.className = 'io-occ-thumb-cap';
            cap.textContent = `[?${card.maskIndex}] ${card.back.split('—')[0].trim()}`;
            tc.appendChild(img);
            tc.appendChild(cap);
            thumbsEl.appendChild(tc);
          });
        }
        const backBtn = drawer.querySelector('[data-action="jump-anchor"]');
        if (backBtn) {
          backBtn.textContent = `↗ Back to p.${figureSpec.page}`;
          backBtn.title = docAnchorUri;
        }
      }
    }

    redrawCanvas();
  }

  function resolveMountTarget(api, opts) {
    if (opts && opts.mountEl) return opts.mountEl;
    const modalMount = document.getElementById('dc1-modal-mount');
    if (modalMount) return modalMount;
    if (api && typeof api.getMountElement === 'function') {
      const m = api.getMountElement();
      if (m) return m;
    }
    return document.getElementById('dc1-screen') || document.querySelector('.dc1-screen') || document.body;
  }

  function openModal(api, opts) {
    closeModal();
    currentApi = api || null;
    currentOpts = opts || {};

    figureSpec = resolveFigureSpec(api, opts);
    selectedDeck = (opts && opts.deck) || readSavedDeck(`Linear Algebra · §${figureSpec.sectionNum}`);
    saveDeck(selectedDeck);

    masks = [];
    undoStack = [];
    toolMode = 'mask';
    hideMode = (opts && opts.hideMode === 'hide_all') ? 'hide_all' : 'hide_one';
    peekOriginal = false;
    dragState = null;
    lastGenerationResult = null;

    const docAnchorUri = buildDocAnchorUri(figureSpec);
    const mount = resolveMountTarget(api, opts);

    const backdrop = document.createElement('div');
    backdrop.className = 'io-occ-backdrop';
    backdrop.setAttribute('role', 'dialog');
    backdrop.setAttribute('aria-modal', 'true');
    backdrop.setAttribute('aria-label', '15-Second Wacom Image Occlusion Editor');

    backdrop.innerHTML = `
      <div class="io-occ-card">
        <div class="io-occ-header">
          <div class="io-occ-header-meta">
            <span class="io-occ-eyebrow">PDF Textbook · 15s Wacom Image Occlusion</span>
            <h2 class="io-occ-title">${escapeHtml(figureSpec.bookShort)} · §${escapeHtml(figureSpec.sectionNum)} Fig 4.8 (p.${figureSpec.page})</h2>
          </div>
          <div class="io-occ-header-right">
            <span class="io-occ-pill io-occ-emr-pill">Wacom EMR</span>
            <button type="button" class="io-occ-close-btn" data-action="close" aria-label="Close">×</button>
          </div>
        </div>

        <div class="io-occ-toolbar">
          <div class="io-occ-tool-group">
            <button type="button" class="io-occ-chip is-active" data-tool="mask">Mask (Tap/Drag)</button>
            <button type="button" class="io-occ-chip" data-tool="eraser" title="Tap or swipe mask to erase (or hold Wacom barrel button)">Eraser</button>
            <button type="button" class="io-occ-chip io-occ-chip--preset" data-action="auto-mask-3">Auto-Mask Key Terms (3)</button>
          </div>
          <div class="io-occ-tool-group">
            <button type="button" class="io-occ-chip is-active" data-hide="hide_one" title="Each card hides 1 mask, reveals siblings">Hide One</button>
            <button type="button" class="io-occ-chip" data-hide="hide_all" title="Each card hides all masks, tests 1">Hide All</button>
            <button type="button" class="io-occ-chip" data-action="peek" title="Inspect unmasked original crop">Peek</button>
            <button type="button" class="io-occ-chip" data-action="undo">Undo</button>
            <button type="button" class="io-occ-chip" data-action="clear">Clear</button>
          </div>
        </div>

        <div class="io-occ-stage">
          <div class="io-occ-canvas-frame">
            <canvas class="io-occ-canvas" width="${LOGICAL_W}" height="${LOGICAL_H}"></canvas>
          </div>
          <div class="io-occ-canvas-hint">Tap any label or drag with stylus to place [ ? N ] masks · Barrel-button erases</div>
        </div>

        <div class="io-occ-masks-strip"></div>

        <div class="io-occ-receipt-drawer" hidden>
          <div class="io-occ-receipt-top">
            <div class="io-occ-receipt-status"></div>
            <button type="button" class="io-occ-chip" data-action="undo-gen">Undo Cards</button>
          </div>
          <div class="io-occ-receipt-thumbs"></div>
          <div class="io-occ-receipt-actions">
            <button type="button" class="io-occ-btn" data-action="jump-anchor">↗ Back to p.${figureSpec.page}</button>
            <button type="button" class="io-occ-btn io-occ-btn--primary" data-action="open-anki">Review in Anki →</button>
          </div>
        </div>

        <div class="io-occ-footer">
          <div class="io-occ-anchor-meta">
            <span class="io-occ-deck-label">Deck: ${escapeHtml(selectedDeck)}</span>
            <span class="io-occ-anchor-uri" title="${escapeHtml(docAnchorUri)}">${escapeHtml(docAnchorUri)}</span>
          </div>
          <div class="io-occ-footer-actions">
            <button type="button" class="io-occ-btn io-occ-btn--primary" data-action="generate" disabled>Place ≥1 Mask to Generate</button>
          </div>
        </div>
      </div>
    `;

    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) closeModal();
    });

    backdrop.addEventListener('click', (e) => {
      const btn = e.target.closest('button');
      if (!btn) return;
      const action = btn.getAttribute('data-action');
      const tool = btn.getAttribute('data-tool');
      const hide = btn.getAttribute('data-hide');

      if (action === 'close') {
        closeModal();
      } else if (tool === 'mask' || tool === 'eraser') {
        toolMode = tool;
        syncUi();
      } else if (hide === 'hide_one' || hide === 'hide_all') {
        hideMode = hide;
        syncUi();
      } else if (action === 'auto-mask-3') {
        applyAutoMaskKeyTerms(3);
      } else if (action === 'peek') {
        peekOriginal = !peekOriginal;
        syncUi();
      } else if (action === 'undo') {
        undoLastMaskOp();
      } else if (action === 'clear') {
        if (masks.length) {
          snapshotUndo();
          masks = [];
          lastGenerationResult = null;
          syncUi();
          setHint('Cleared all masks · tap Undo to recover');
        }
      } else if (action === 'generate') {
        generateOcclusionCards();
      } else if (action === 'undo-gen') {
        undoLastGeneration();
      } else if (action === 'jump-anchor') {
        const uri = (lastGenerationResult && lastGenerationResult.docAnchorUri) || docAnchorUri;
        jumpBackToSource(uri, currentApi);
      } else if (action === 'open-anki') {
        if (currentApi && typeof currentApi.setActiveApp === 'function') {
          currentApi.setActiveApp('anki', { closeShade: true });
        }
        closeModal();
      }
    });

    mount.appendChild(backdrop);
    modalEl = backdrop;
    canvasEl = backdrop.querySelector('.io-occ-canvas');
    ctx = canvasEl.getContext('2d');

    bindCanvasEvents();

    keydownHandler = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        e.stopPropagation();
        closeModal();
      }
    };
    window.addEventListener('keydown', keydownHandler, true);

    // Optional instant preset when opened via quick-test flag
    if (opts && opts.autoMask) {
      applyAutoMaskKeyTerms(typeof opts.autoMask === 'number' ? opts.autoMask : 3);
    } else {
      syncUi();
    }
  }

  function closeModal() {
    if (keydownHandler) {
      window.removeEventListener('keydown', keydownHandler, true);
      keydownHandler = null;
    }
    if (modalEl && modalEl.parentNode) {
      modalEl.parentNode.removeChild(modalEl);
    }
    modalEl = null;
    canvasEl = null;
    ctx = null;
    dragState = null;

    const cb =
      currentOpts && typeof currentOpts.onDismiss === 'function'
        ? currentOpts.onDismiss
        : currentApi && typeof currentApi.onDismiss === 'function'
          ? currentApi.onDismiss
          : null;
    currentOpts = null;
    if (cb) cb();
  }

  function escapeHtml(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  const apiExport = {
    open: openModal,
    close: closeModal,
    isOpen: () => Boolean(modalEl),
    _internals: {
      DEFAULT_HOTSPOTS,
      resolveFigureSpec,
      buildDocAnchorUri,
      drawTextbookFigure,
      renderFigureToDataUrl,
      applyAutoMaskKeyTerms,
      addMaskFromNormalized,
      eraseMaskAt,
      generateOcclusionCards,
      getMasks: () => masks.map((m) => Object.assign({}, m)),
      getLastResult: () => lastGenerationResult,
      setHideMode: (mode) => {
        if (mode === 'hide_one' || mode === 'hide_all') {
          hideMode = mode;
          syncUi();
        }
      }
    }
  };

  if (typeof window !== 'undefined') {
    window.SolOSImageOcclusion = apiExport;
  } else if (typeof globalThis !== 'undefined') {
    globalThis.SolOSImageOcclusion = apiExport;
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = apiExport;
  }
})();
