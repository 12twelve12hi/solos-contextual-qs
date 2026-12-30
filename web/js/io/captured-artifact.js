/**
 * Sol:OS V3 Core Artifact, Doc-Anchor Resolver, Truthful 5-State Receipts,
 * Toggleable Privacy Mode (Local-First Strict <-> Cloud AI w/ Per-Action Consent),
 * and Personal Teaching Rules Store (`EditDelta -> teachingRules[]`).
 *
 * Exposes `window.SolOSArtifact` (and CommonJS `module.exports` for Node unit tests).
 * Strict Daylight DC1 LivePaper 60-120Hz 8-bit monochrome grayscale (`--os-0`..`--os-1000`),
 * zero color accents, zero color emojis, zero EPD workarounds.
 */
(function (root) {
  'use strict';

  const SCHEMA_VERSION = 'artifact/1.0';
  const ARTIFACT_STORAGE_KEY = 'solos_v3_artifacts_v1';
  const PRIVACY_STORAGE_KEY = 'solos_v3_privacy_mode_v1';
  const CONSENT_STORAGE_KEY = 'solos_v3_consent_log_v1';
  const TEACHING_RULES_STORAGE_KEY = 'solos_v3_teaching_rules_v1';

  const MAX_ARTIFACTS = 60;
  const MAX_CONSENT_LOG = 100;
  const MAX_URI_LENGTH = 2048;

  const PRIVACY_MODES = Object.freeze({
    LOCAL_STRICT: 'local_strict',
    CLOUD_CONSENT: 'cloud_consent'
  });

  const RECEIPT_STATES = Object.freeze({
    PREVIEWED: 'Previewed',
    APPLIED: 'Applied',
    QUEUED: 'Queued',
    NEEDS_USER_ACTION: 'Needs your action',
    UNAVAILABLE: 'Unavailable'
  });

  const UNDO_SCOPES = Object.freeze({
    FULL_LOCAL: 'full_local',
    LOCAL_RECORD_ONLY: 'local_record_only',
    REMOTE_REVERSIBLE: 'remote_reversible',
    NOT_APPLICABLE: 'not_applicable'
  });

  const TAINT_LEVELS = Object.freeze({
    PUBLIC: 'public',
    PRIVATE: 'private',
    CONFIDENTIAL: 'confidential',
    RESTRICTED: 'restricted'
  });

  const APP_LABELS = Object.freeze({
    pdf_textbook: 'Linear Algebra PDF',
    kindle: 'Kindle',
    word: 'MS Word',
    email: 'Email',
    todoist: 'Todoist',
    anki: 'Anki',
    calendar: 'Calendar',
    zoom: 'Zoom',
    spotify: 'Spotify',
    chatgpt: 'ChatGPT'
  });

  const APP_TO_PACKAGE = Object.freeze({
    pdf_textbook: 'com.xodo.pdf.reader',
    kindle: 'com.amazon.kindle',
    word: 'com.microsoft.office.word',
    email: 'com.google.android.gm',
    todoist: 'com.todoist',
    anki: 'com.ichi2.anki',
    calendar: 'com.google.android.calendar',
    zoom: 'us.zoom.videomeetings',
    spotify: 'com.spotify.music',
    chatgpt: 'com.openai.chatgpt'
  });

  const SAFE_APP_RE = /^[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}$/;
  const RECT_RE = /^\d+(?:\.\d+)?,\d+(?:\.\d+)?,\d+(?:\.\d+)?,\d+(?:\.\d+)?$/;

  // ---- Safe Storage Wrapper (Browser localStorage + Node fallback) ----

  function getStorage() {
    try {
      if (typeof localStorage !== 'undefined' && localStorage) return localStorage;
    } catch (_) {}
    return null;
  }

  function storageGet(key) {
    const st = getStorage();
    if (!st) return null;
    try {
      return st.getItem(key);
    } catch (_) {
      return null;
    }
  }

  function storageSet(key, val) {
    const st = getStorage();
    if (!st) return false;
    try {
      st.setItem(key, val);
      return true;
    } catch (_) {
      return false;
    }
  }

  function storageRemove(key) {
    const st = getStorage();
    if (!st) return;
    try {
      st.removeItem(key);
    } catch (_) {}
  }

  function escHtml(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function makeId(prefix) {
    const rnd = Math.random().toString(36).slice(2, 8);
    return `${prefix}_${Date.now().toString(36)}_${rnd}`;
  }

  function deepFreeze(obj) {
    if (!obj || typeof obj !== 'object') return obj;
    Object.keys(obj).forEach((k) => {
      const v = obj[k];
      if (v && typeof v === 'object' && !Object.isFrozen(v)) {
        deepFreeze(v);
      }
    });
    return Object.freeze(obj);
  }

  // Deterministic synchronous 64-bit FNV-1a content digest (dual 32-bit lanes)
  function computeContentHash(fields) {
    const canonical = [
      SCHEMA_VERSION,
      String(fields.sourcePackage || ''),
      String(fields.sourceApp || ''),
      String(fields.docAnchorUri || ''),
      String(fields.title || ''),
      String(fields.contentText || ''),
      String(fields.imageDataUrl || ''),
      String(fields.provenance || ''),
      String(fields.taintLevel || TAINT_LEVELS.PRIVATE)
    ].join('\n');

    let h1 = 0x811c9dc5;
    let h2 = 0x01000193;
    for (let i = 0; i < canonical.length; i++) {
      const ch = canonical.charCodeAt(i);
      h1 ^= ch;
      h1 = Math.imul(h1, 0x01000193) >>> 0;
      h2 ^= (ch + (i & 0xff));
      h2 = Math.imul(h2, 0x85ebca6b) >>> 0;
    }
    return 'fnv64:' + h1.toString(16).padStart(8, '0') + h2.toString(16).padStart(8, '0');
  }

  // =========================================================================
  // 1. DOC-ANCHOR RESOLVER (`solos://doc-anchor/v1?...`)
  // =========================================================================

  function hasUnsafeChars(str, disallowTraversal) {
    for (let i = 0; i < str.length; i++) {
      const code = str.charCodeAt(i);
      if (code < 0x20 || code === 0x7f) return true;
    }
    const lower = str.toLowerCase();
    if (
      lower.includes('<script') ||
      lower.includes('</') ||
      lower.includes('javascript:') ||
      lower.includes('vbscript:') ||
      lower.includes('data:') ||
      lower.includes('file://') ||
      lower.includes('content://') ||
      lower.includes('intent:')
    ) {
      return true;
    }
    if (disallowTraversal && (str.includes('..') || str.includes('/') || str.includes('\\'))) {
      return true;
    }
    return false;
  }

  function buildDocAnchor(params) {
    const p = params || {};
    const app = String(p.app || '').trim();
    if (!app || app.includes('..') || !SAFE_APP_RE.test(app)) {
      throw new Error(`Invalid doc-anchor app identifier: "${app}"`);
    }

    const doc = p.doc != null ? String(p.doc).trim() : '';
    if (doc.length > 160 || (doc && hasUnsafeChars(doc, true))) {
      throw new Error('Unsafe or oversize doc-anchor "doc" value');
    }

    let page = 0;
    if (p.page != null && p.page !== '') {
      const n = Number(p.page);
      if (!Number.isInteger(n) || n < 0 || n > 100000) {
        throw new Error(`Invalid doc-anchor page: "${p.page}"`);
      }
      page = n;
    }

    const section = p.section != null ? String(p.section).trim() : '';
    if (section.length > 120 || (section && hasUnsafeChars(section, false))) {
      throw new Error('Unsafe or oversize doc-anchor "section" value');
    }

    let rect = '';
    if (p.rect != null && p.rect !== '') {
      if (Array.isArray(p.rect) && p.rect.length === 4) {
        rect = p.rect.map((v) => String(Number(v))).join(',');
      } else if (typeof p.rect === 'object' && p.rect.x != null) {
        rect = [p.rect.x, p.rect.y, p.rect.w, p.rect.h].map((v) => String(Number(v))).join(',');
      } else {
        rect = String(p.rect).trim();
      }
      if (!RECT_RE.test(rect)) {
        throw new Error(`Invalid doc-anchor rect (expected x,y,w,h): "${rect}"`);
      }
    }

    const quote = p.quote != null ? String(p.quote).trim() : '';
    if (quote.length > 280 || (quote && hasUnsafeChars(quote, false))) {
      throw new Error('Unsafe or oversize doc-anchor "quote" value');
    }

    const parts = [`app=${encodeURIComponent(app)}`];
    if (doc) parts.push(`doc=${encodeURIComponent(doc)}`);
    if (page > 0) parts.push(`page=${page}`);
    if (section) parts.push(`section=${encodeURIComponent(section)}`);
    if (rect) parts.push(`rect=${encodeURIComponent(rect)}`);
    if (quote) parts.push(`quote=${encodeURIComponent(quote)}`);

    const uri = `solos://doc-anchor/v1?${parts.join('&')}`;
    if (uri.length > MAX_URI_LENGTH) {
      throw new Error('Doc-anchor URI exceeds max length');
    }
    return uri;
  }

  function validateDocAnchor(uri) {
    if (typeof uri !== 'string' || !uri.trim()) {
      return Object.freeze({ valid: false, reason: 'Doc-anchor URI is empty', anchor: null });
    }
    const trimmed = uri.trim();
    if (trimmed.length > MAX_URI_LENGTH) {
      return Object.freeze({ valid: false, reason: 'Doc-anchor URI exceeds max length', anchor: null });
    }
    const lower = trimmed.toLowerCase();
    if (
      lower.includes('%00') ||
      lower.includes('%0a') ||
      lower.includes('%0d') ||
      trimmed.includes('#') ||
      hasUnsafeChars(trimmed, false)
    ) {
      return Object.freeze({ valid: false, reason: 'Doc-anchor URI contains unsafe pattern', anchor: null });
    }

    const prefix = 'solos://doc-anchor/v1?';
    if (!trimmed.startsWith(prefix)) {
      return Object.freeze({ valid: false, reason: 'URI must begin with solos://doc-anchor/v1?', anchor: null });
    }

    const rawQuery = trimmed.slice(prefix.length);
    if (!rawQuery) {
      return Object.freeze({ valid: false, reason: 'Missing query parameters', anchor: null });
    }

    const allowedKeys = new Set(['app', 'doc', 'page', 'section', 'rect', 'quote']);
    const parsed = { app: '', doc: '', page: 0, section: '', rect: '', quote: '' };
    const segments = rawQuery.split('&');

    for (let i = 0; i < segments.length; i++) {
      const seg = segments[i];
      const eq = seg.indexOf('=');
      if (eq <= 0) {
        return Object.freeze({ valid: false, reason: `Malformed query segment: ${seg}`, anchor: null });
      }
      let key;
      let val;
      try {
        key = decodeURIComponent(seg.slice(0, eq));
        val = decodeURIComponent(seg.slice(eq + 1));
      } catch (_) {
        return Object.freeze({ valid: false, reason: 'Invalid percent-encoding', anchor: null });
      }
      if (!allowedKeys.has(key)) {
        return Object.freeze({ valid: false, reason: `Unsupported parameter: ${key}`, anchor: null });
      }
      if (key === 'page') {
        if (!/^\d+$/.test(val.trim())) {
          return Object.freeze({ valid: false, reason: `Invalid page: ${val}`, anchor: null });
        }
        parsed.page = Number(val.trim());
      } else {
        parsed[key] = val;
      }
    }

    try {
      const canonicalUri = buildDocAnchor(parsed);
      const anchor = Object.freeze({
        app: parsed.app.trim(),
        doc: parsed.doc.trim(),
        page: parsed.page,
        section: parsed.section.trim(),
        rect: parsed.rect.trim(),
        quote: parsed.quote.trim(),
        canonicalUri,
        targetPackage: APP_TO_PACKAGE[parsed.app.trim().toLowerCase()] || '',
        valid: true
      });
      return Object.freeze({ valid: true, reason: 'ok', anchor });
    } catch (err) {
      return Object.freeze({ valid: false, reason: err.message, anchor: null });
    }
  }

  function parseDocAnchor(uri) {
    const res = validateDocAnchor(uri);
    return res.valid ? res.anchor : null;
  }

  function isValidDocAnchor(uri) {
    return validateDocAnchor(uri).valid;
  }

  function formatDocAnchorLabel(uriOrAnchor) {
    const anchor = typeof uriOrAnchor === 'string' ? parseDocAnchor(uriOrAnchor) : uriOrAnchor;
    if (!anchor || !anchor.app) return 'Source Document';
    const docLabel = anchor.doc
      ? anchor.doc.replace(/[-_]+/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase())
      : (APP_LABELS[anchor.app] || anchor.app);
    const parts = [docLabel];
    if (anchor.page > 0) parts.push(`p.${anchor.page}`);
    if (anchor.section) {
      const sec = anchor.section.startsWith('§') ? anchor.section : `§${anchor.section}`;
      parts.push(sec);
    }
    return parts.join(' ');
  }

  // Monochrome CSS injection for jump-back banner & per-action Nutrition Consent card
  function ensureArtifactUiStyles() {
    if (typeof document === 'undefined' || !document.head) return;
    if (document.getElementById('solos-v3-artifact-styles')) return;
    const style = document.createElement('style');
    style.id = 'solos-v3-artifact-styles';
    style.textContent = `
      .sol-anchor-banner {
        position: absolute;
        top: 38px;
        left: 12px;
        right: 12px;
        z-index: 65;
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 10px;
        padding: 9px 12px;
        border-radius: 10px;
        background: var(--os-900, #1A1A1A);
        color: var(--os-0, #FFFFFF);
        border: 1.5px solid var(--os-1000, #000000);
        box-shadow: 0 6px 18px rgba(0, 0, 0, 0.22);
        font-family: var(--font-sans, sans-serif);
        font-size: 12px;
        line-height: 1.3;
        opacity: 0;
        transform: translateY(-6px);
        transition: opacity 150ms var(--ease-livepaper, ease), transform 150ms var(--ease-livepaper, ease);
      }
      .sol-anchor-banner.is-visible {
        opacity: 1;
        transform: translateY(0);
      }
      .sol-anchor-banner-uri {
        font-family: var(--font-mono, monospace);
        font-size: 10px;
        opacity: 0.78;
        display: block;
        margin-top: 2px;
      }
      .sol-anchor-banner-close {
        appearance: none;
        border: 1px solid rgba(255, 255, 255, 0.32);
        background: transparent;
        color: inherit;
        border-radius: 6px;
        padding: 3px 8px;
        font-family: var(--font-mono, monospace);
        font-size: 11px;
        cursor: pointer;
        flex-shrink: 0;
      }
      .sol-consent-backdrop {
        position: absolute;
        inset: 0;
        z-index: 95;
        background: rgba(0, 0, 0, 0.42);
        display: flex;
        align-items: flex-end;
        justify-content: center;
        padding: 16px;
      }
      .sol-consent-card {
        width: 100%;
        max-width: 440px;
        background: var(--dc-bg, #FFFFFF);
        color: var(--dc-ink, #1A1A1A);
        border: 2px solid var(--dc-border-strong, #1A1A1A);
        border-radius: 16px;
        padding: 16px;
        box-shadow: 0 12px 32px rgba(0, 0, 0, 0.28);
        font-family: var(--font-sans, sans-serif);
      }
      .sol-consent-eyebrow {
        font-family: var(--font-mono, monospace);
        font-size: 10px;
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: var(--dc-ink-secondary, #535353);
        margin-bottom: 4px;
      }
      .sol-consent-title {
        font-family: var(--font-display, serif);
        font-size: 17px;
        font-weight: 600;
        margin: 0 0 10px;
        color: var(--dc-ink-max, #000000);
      }
      .sol-consent-table {
        border-top: 1.5px solid var(--dc-border-strong, #1A1A1A);
        border-bottom: 1.5px solid var(--dc-border-strong, #1A1A1A);
        padding: 8px 0;
        margin-bottom: 12px;
        display: grid;
        gap: 6px;
        font-size: 12px;
      }
      .sol-consent-row {
        display: flex;
        justify-content: space-between;
        gap: 10px;
      }
      .sol-consent-k {
        font-family: var(--font-mono, monospace);
        font-size: 11px;
        color: var(--dc-ink-secondary, #535353);
        flex-shrink: 0;
      }
      .sol-consent-v {
        text-align: right;
        font-weight: 500;
        word-break: break-word;
      }
      .sol-consent-actions {
        display: flex;
        flex-wrap: wrap;
        gap: 8px;
        justify-content: flex-end;
      }
      .sol-consent-btn {
        appearance: none;
        border: 1.5px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-surface, #F7F7F7);
        color: var(--dc-ink, #1A1A1A);
        border-radius: 999px;
        padding: 7px 14px;
        font-size: 12px;
        font-weight: 600;
        cursor: pointer;
      }
      .sol-consent-btn.is-primary {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .sol-consent-btn.is-quiet {
        border-style: dashed;
        font-weight: 500;
        margin-right: auto;
      }
      .sol-receipt-badge {
        display: inline-flex;
        align-items: center;
        gap: 5px;
        padding: 2px 8px;
        border-radius: 999px;
        font-family: var(--font-mono, monospace);
        font-size: 10.5px;
        font-weight: 600;
        border: 1.25px solid var(--dc-border-strong, #1A1A1A);
        background: var(--dc-surface, #F7F7F7);
        color: var(--dc-ink, #1A1A1A);
      }
      .sol-receipt-badge.is-applied {
        background: var(--dc-active-bg, #1A1A1A);
        color: var(--dc-active-ink, #FFFFFF);
      }
      .sol-receipt-badge.is-unavailable {
        border-style: dashed;
        color: var(--dc-ink-secondary, #535353);
      }
    `;
    document.head.appendChild(style);
  }

  let anchorBannerTimer = null;

  function showDocAnchorBanner(anchor) {
    if (typeof document === 'undefined') return;
    ensureArtifactUiStyles();
    const mount =
      document.getElementById('dc1-screen') ||
      document.querySelector('.dc1-screen') ||
      document.body;
    if (!mount) return;

    const existing = document.getElementById('sol-doc-anchor-banner');
    if (existing) existing.remove();
    if (anchorBannerTimer) {
      clearTimeout(anchorBannerTimer);
      anchorBannerTimer = null;
    }

    const label = formatDocAnchorLabel(anchor);
    const el = document.createElement('div');
    el.id = 'sol-doc-anchor-banner';
    el.className = 'sol-anchor-banner';
    el.setAttribute('role', 'status');
    el.setAttribute('aria-live', 'polite');
    el.innerHTML = `
      <div>
        <div><strong>Jumped back via solos://doc-anchor/v1</strong> &middot; ${escHtml(label)}</div>
        ${anchor.quote ? `<span class="sol-anchor-banner-uri">&ldquo;${escHtml(anchor.quote.slice(0, 88))}&rdquo;</span>` : `<span class="sol-anchor-banner-uri">${escHtml(anchor.canonicalUri)}</span>`}
      </div>
      <button type="button" class="sol-anchor-banner-close" aria-label="Dismiss jump-back banner">&times;</button>
    `;

    const dismiss = () => {
      el.classList.remove('is-visible');
      setTimeout(() => {
        if (el.parentNode) el.parentNode.removeChild(el);
      }, 160);
    };
    el.querySelector('.sol-anchor-banner-close').addEventListener('click', dismiss);
    mount.appendChild(el);

    if (typeof requestAnimationFrame === 'function') {
      requestAnimationFrame(() => el.classList.add('is-visible'));
    } else {
      el.classList.add('is-visible');
    }
    anchorBannerTimer = setTimeout(dismiss, 4500);
  }

  /**
   * Resolves a `solos://doc-anchor/v1` URI, switches the live DC1 simulator back to the
   * exact source app + page/section/clause, and flashes a crisp monochrome highlight banner.
   */
  function jumpToAnchor(uri, apiArg) {
    const validation = validateDocAnchor(uri);
    if (!validation.valid || !validation.anchor) {
      const receipt = createReceipt({
        status: RECEIPT_STATES.UNAVAILABLE,
        target: 'doc_anchor',
        summary: `Cannot jump back: ${validation.reason}`,
        undoScope: UNDO_SCOPES.NOT_APPLICABLE
      });
      return Object.freeze({ ok: false, anchor: null, receipt });
    }

    const anchor = validation.anchor;
    const api =
      apiArg ||
      (typeof window !== 'undefined' && window.SolOSProto && typeof window.SolOSProto.getApi === 'function'
        ? window.SolOSProto.getApi()
        : null);

    if (api) {
      if (typeof api.setShadeOpen === 'function') api.setShadeOpen(false);
      if (typeof api.setActiveApp === 'function') {
        api.setActiveApp(anchor.app);
      }
      if (typeof api.updateAppData === 'function') {
        if (anchor.app === 'pdf_textbook') {
          api.updateAppData('pdf_textbook', (pdf) => {
            if (anchor.page > 0) {
              pdf.page = Math.max(1, Math.min(pdf.totalPages || 9999, anchor.page));
            }
            pdf.activeAnchorHighlight = {
              uri: anchor.canonicalUri,
              section: anchor.section,
              quote: anchor.quote,
              rect: anchor.rect,
              atMs: Date.now()
            };
          });
        } else if (anchor.app === 'kindle') {
          api.updateAppData('kindle', (k) => {
            if (anchor.page > 0) {
              k.page = Math.max(1, Math.min(k.totalPages || 9999, anchor.page));
            }
            k.activeAnchorHighlight = {
              uri: anchor.canonicalUri,
              section: anchor.section,
              quote: anchor.quote,
              atMs: Date.now()
            };
          });
        } else if (anchor.app === 'word') {
          api.updateAppData('word', (w) => {
            w.activeClauseHighlight = anchor.section || anchor.doc || '§4.2';
            w.activeAnchorHighlight = {
              uri: anchor.canonicalUri,
              section: anchor.section,
              quote: anchor.quote,
              atMs: Date.now()
            };
          });
        } else if (anchor.app === 'email') {
          api.updateAppData('email', (em) => {
            if (anchor.doc && Array.isArray(em.emails)) {
              const found = em.emails.find(
                (m) => m.id === anchor.doc || (m.subject && m.subject.toLowerCase().includes(anchor.doc.toLowerCase()))
              );
              if (found) em.activeEmailId = found.id;
            }
            em.activeAnchorHighlight = {
              uri: anchor.canonicalUri,
              quote: anchor.quote,
              atMs: Date.now()
            };
          });
        }
      }
      if (typeof api.showToast === 'function') {
        api.showToast(`Jumped back via solos://doc-anchor/v1 · ${formatDocAnchorLabel(anchor)}`);
      }
    }

    showDocAnchorBanner(anchor);

    const receipt = createReceipt({
      status: RECEIPT_STATES.APPLIED,
      target: anchor.app,
      summary: `Jumped back via solos://doc-anchor/v1 · ${formatDocAnchorLabel(anchor)}`,
      undoScope: UNDO_SCOPES.NOT_APPLICABLE
    });
    return Object.freeze({ ok: true, anchor, receipt });
  }

  // =========================================================================
  // 2. STRICT 5-STATE TRUTHFUL EXECUTION RECEIPT
  // =========================================================================

  function normalizeReceiptStatus(raw) {
    if (!raw || typeof raw !== 'string') {
      throw new Error('Receipt status is required');
    }
    const clean = raw.trim().toLowerCase();
    if (clean === 'previewed') return { label: RECEIPT_STATES.PREVIEWED, key: 'PREVIEWED' };
    if (clean === 'applied') return { label: RECEIPT_STATES.APPLIED, key: 'APPLIED' };
    if (clean === 'queued') return { label: RECEIPT_STATES.QUEUED, key: 'QUEUED' };
    if (
      clean === 'needs your action' ||
      clean === 'needs_user_action' ||
      clean === 'needs_action' ||
      clean === 'awaiting_approval'
    ) {
      return { label: RECEIPT_STATES.NEEDS_USER_ACTION, key: 'NEEDS_USER_ACTION' };
    }
    if (clean === 'unavailable') return { label: RECEIPT_STATES.UNAVAILABLE, key: 'UNAVAILABLE' };
    throw new Error(`Invalid truthful receipt status: "${raw}". Must be one of Previewed, Applied, Queued, Needs your action, Unavailable.`);
  }

  function normalizeUndoScope(raw) {
    if (!raw) return UNDO_SCOPES.NOT_APPLICABLE;
    const clean = String(raw).trim().toLowerCase();
    const valid = Object.values(UNDO_SCOPES);
    if (valid.includes(clean)) return clean;
    throw new Error(`Invalid undoScope: "${raw}"`);
  }

  function createReceipt(opts) {
    const o = opts || {};
    const norm = normalizeReceiptStatus(o.status);
    const undoScope = normalizeUndoScope(o.undoScope);
    return Object.freeze({
      receiptId: o.receiptId ? String(o.receiptId) : makeId('rcpt'),
      status: norm.label,
      statusKey: norm.key,
      target: String(o.target || '').trim(),
      summary: String(o.summary || norm.label).trim(),
      artifactId: String(o.artifactId || '').trim(),
      undoScope,
      remoteId: o.remoteId != null ? String(o.remoteId).trim() : '',
      timestampMs: typeof o.timestampMs === 'number' && o.timestampMs > 0 ? o.timestampMs : Date.now()
    });
  }

  function renderReceiptBadgeHtml(receipt) {
    if (!receipt || !receipt.status) return '';
    const cls =
      receipt.status === RECEIPT_STATES.APPLIED
        ? 'is-applied'
        : receipt.status === RECEIPT_STATES.UNAVAILABLE
          ? 'is-unavailable'
          : '';
    return `<span class="sol-receipt-badge ${cls}">${escHtml(receipt.status)}</span>`;
  }

  // =========================================================================
  // 3. TOGGLEABLE PRIVACY MODE (Local-First Strict <-> Cloud AI w/ Consent)
  // =========================================================================

  let currentPrivacyMode = PRIVACY_MODES.LOCAL_STRICT;
  const privacyListeners = new Set();
  let consentLog = [];

  (function loadPrivacyState() {
    const storedMode = storageGet(PRIVACY_STORAGE_KEY);
    if (storedMode === PRIVACY_MODES.CLOUD_CONSENT || storedMode === PRIVACY_MODES.LOCAL_STRICT) {
      currentPrivacyMode = storedMode;
    } else {
      currentPrivacyMode = PRIVACY_MODES.LOCAL_STRICT;
    }
    const storedLog = storageGet(CONSENT_STORAGE_KEY);
    if (storedLog) {
      try {
        const parsed = JSON.parse(storedLog);
        if (Array.isArray(parsed)) {
          consentLog = parsed.slice(0, MAX_CONSENT_LOG).map((r) => deepFreeze(r));
        }
      } catch (_) {}
    }
  })();

  function normalizePrivacyModeStrict(mode) {
    const m = String(mode || '').trim().toLowerCase();
    if (m === PRIVACY_MODES.LOCAL_STRICT || m === 'local' || m === 'local_first') {
      return PRIVACY_MODES.LOCAL_STRICT;
    }
    if (m === PRIVACY_MODES.CLOUD_CONSENT || m === 'cloud' || m === 'cloud_ai') {
      return PRIVACY_MODES.CLOUD_CONSENT;
    }
    throw new Error(`Invalid privacy mode: "${mode}". Expected "local_strict" or "cloud_consent".`);
  }

  function getPrivacyMode() {
    return currentPrivacyMode;
  }

  function isCloudAllowed() {
    return currentPrivacyMode === PRIVACY_MODES.CLOUD_CONSENT;
  }

  function setPrivacyMode(mode) {
    const next = normalizePrivacyModeStrict(mode);
    const changed = next !== currentPrivacyMode;
    currentPrivacyMode = next;
    storageSet(PRIVACY_STORAGE_KEY, next);
    if (changed) {
      privacyListeners.forEach((fn) => {
        try {
          fn(next);
        } catch (_) {}
      });
    }
    return next;
  }

  function togglePrivacyMode() {
    return setPrivacyMode(
      currentPrivacyMode === PRIVACY_MODES.LOCAL_STRICT
        ? PRIVACY_MODES.CLOUD_CONSENT
        : PRIVACY_MODES.LOCAL_STRICT
    );
  }

  function subscribePrivacy(fn) {
    if (typeof fn !== 'function') return () => {};
    privacyListeners.add(fn);
    return () => privacyListeners.delete(fn);
  }

  function recordConsentEntry(entry) {
    const frozen = deepFreeze({
      consentId: makeId('cns'),
      artifactId: String(entry.artifactId || ''),
      actionLabel: String(entry.actionLabel || 'Cloud AI Inference'),
      destination: String(entry.destination || 'Gemini Cloud AI'),
      fieldsShared: Array.isArray(entry.fieldsShared)
        ? entry.fieldsShared.map((f) => String(f)).filter(Boolean)
        : [],
      approvedByUser: Boolean(entry.approvedByUser),
      privacyMode: currentPrivacyMode,
      reason: String(entry.reason || ''),
      timestampMs: Date.now()
    });
    consentLog.unshift(frozen);
    if (consentLog.length > MAX_CONSENT_LOG) consentLog.length = MAX_CONSENT_LOG;
    storageSet(CONSENT_STORAGE_KEY, JSON.stringify(consentLog));
    return frozen;
  }

  function getConsentLog() {
    return Object.freeze(consentLog.slice());
  }

  function clearConsentLog() {
    consentLog = [];
    storageRemove(CONSENT_STORAGE_KEY);
  }

  /**
   * Gates any external cloud AI / OCR request:
   * - In `local_strict` mode: IMMEDIATELY returns a frozen denied object
   *   (`{ allowed: false, status: 'Needs your action', reason: 'Local-First Strict mode active — flip to Cloud AI to allow external inference', ... }`)
   *   so BOTH synchronous callers and `await` callers receive it cleanly with zero modal!
   * - In `cloud_consent` mode:
   *   - In browser DOM (unless `autoDecision` is specified): renders a crisp monochrome
   *     per-action Nutrition Consent card and returns a Promise resolving to the user's decision.
   *   - In headless Node tests (or when `autoDecision: 'allow' | 'deny'` is passed): returns
   *     a deterministic decision object without requiring DOM.
   */
  function requestCloudConsent(opts) {
    const o = opts || {};
    const actionLabel = String(o.actionLabel || 'External Cloud AI Inference').trim();
    const destination = String(o.destination || 'Gemini Cloud AI').trim();
    const fieldsShared = Array.isArray(o.fieldsShared)
      ? o.fieldsShared.map((f) => String(f).trim()).filter(Boolean)
      : ['Selected text'];
    const artifactId = String(o.artifactId || '').trim();

    if (currentPrivacyMode !== PRIVACY_MODES.CLOUD_CONSENT) {
      const reason = 'Local-First Strict mode active — flip to Cloud AI to allow external inference';
      const consentRecord = recordConsentEntry({
        artifactId,
        actionLabel,
        destination,
        fieldsShared,
        approvedByUser: false,
        reason
      });
      const receipt = createReceipt({
        status: RECEIPT_STATES.NEEDS_USER_ACTION,
        target: destination,
        summary: reason,
        artifactId,
        undoScope: UNDO_SCOPES.NOT_APPLICABLE
      });
      return Object.freeze({
        allowed: false,
        mode: PRIVACY_MODES.LOCAL_STRICT,
        status: RECEIPT_STATES.NEEDS_USER_ACTION,
        reason,
        receipt,
        consentRecord
      });
    }

    // Explicit test/programmatic decision in Cloud AI mode
    if (o.autoDecision === 'allow' || o.autoDecision === 'deny') {
      const approved = o.autoDecision === 'allow';
      const reason = approved
        ? `Per-action consent approved for ${destination}`
        : `User declined cloud transmission to ${destination}`;
      const consentRecord = recordConsentEntry({
        artifactId,
        actionLabel,
        destination,
        fieldsShared,
        approvedByUser: approved,
        reason
      });
      const receipt = createReceipt({
        status: approved ? RECEIPT_STATES.APPLIED : RECEIPT_STATES.NEEDS_USER_ACTION,
        target: destination,
        summary: reason,
        artifactId,
        undoScope: UNDO_SCOPES.NOT_APPLICABLE
      });
      return Object.freeze({
        allowed: approved,
        mode: PRIVACY_MODES.CLOUD_CONSENT,
        status: receipt.status,
        reason,
        receipt,
        consentRecord
      });
    }

    // Headless fallback (no DOM available)
    if (typeof document === 'undefined' || !document.body) {
      const reason = `Per-action consent required before sending [${fieldsShared.join(', ')}] to ${destination}`;
      const consentRecord = recordConsentEntry({
        artifactId,
        actionLabel,
        destination,
        fieldsShared,
        approvedByUser: false,
        reason
      });
      const receipt = createReceipt({
        status: RECEIPT_STATES.NEEDS_USER_ACTION,
        target: destination,
        summary: reason,
        artifactId,
        undoScope: UNDO_SCOPES.NOT_APPLICABLE
      });
      return Object.freeze({
        allowed: false,
        pendingConsent: true,
        mode: PRIVACY_MODES.CLOUD_CONSENT,
        status: RECEIPT_STATES.NEEDS_USER_ACTION,
        reason,
        receipt,
        consentRecord,
        nutritionLabel: Object.freeze({ actionLabel, destination, fieldsShared: Object.freeze(fieldsShared.slice()), artifactId })
      });
    }

    // Browser DOM: render crisp monochrome per-action Nutrition Consent card
    ensureArtifactUiStyles();
    return new Promise((resolve) => {
      const mount =
        document.getElementById('dc1-modal-mount') ||
        document.getElementById('dc1-screen') ||
        document.body;

      const existing = document.getElementById('sol-cloud-consent-modal');
      if (existing) existing.remove();

      const backdrop = document.createElement('div');
      backdrop.id = 'sol-cloud-consent-modal';
      backdrop.className = 'sol-consent-backdrop';
      backdrop.innerHTML = `
        <div class="sol-consent-card" role="dialog" aria-modal="true" aria-label="Cloud AI per-action consent">
          <div class="sol-consent-eyebrow">CLOUD AI NUTRITION LABEL &middot; PER-ACTION CONSENT</div>
          <h3 class="sol-consent-title">${escHtml(actionLabel)}</h3>
          <div class="sol-consent-table">
            <div class="sol-consent-row">
              <span class="sol-consent-k">DESTINATION</span>
              <span class="sol-consent-v">${escHtml(destination)}</span>
            </div>
            <div class="sol-consent-row">
              <span class="sol-consent-k">FIELDS SHARED</span>
              <span class="sol-consent-v">${escHtml(fieldsShared.join(', '))}</span>
            </div>
            <div class="sol-consent-row">
              <span class="sol-consent-k">ARTIFACT ID</span>
              <span class="sol-consent-v">${escHtml(artifactId || 'Ephemeral session')}</span>
            </div>
            <div class="sol-consent-row">
              <span class="sol-consent-k">RETENTION</span>
              <span class="sol-consent-v">Single-action only &middot; no background upload</span>
            </div>
          </div>
          <div class="sol-consent-actions">
            <button type="button" class="sol-consent-btn is-quiet" data-consent-act="switch-local">Switch to Local-First</button>
            <button type="button" class="sol-consent-btn" data-consent-act="deny">Stay Local</button>
            <button type="button" class="sol-consent-btn is-primary" data-consent-act="allow">Allow Once</button>
          </div>
        </div>
      `;

      let settled = false;
      function finish(approved, switchedToLocal) {
        if (settled) return;
        settled = true;
        document.removeEventListener('keydown', onKeyDown);
        if (backdrop.parentNode) backdrop.parentNode.removeChild(backdrop);

        if (switchedToLocal) {
          setPrivacyMode(PRIVACY_MODES.LOCAL_STRICT);
        }

        const reason = approved
          ? `Approved once for ${destination}`
          : switchedToLocal
            ? 'Switched to Local-First Strict mode — external inference blocked'
            : `Kept local — declined transmission to ${destination}`;

        const consentRecord = recordConsentEntry({
          artifactId,
          actionLabel,
          destination,
          fieldsShared,
          approvedByUser: approved,
          reason
        });
        const receipt = createReceipt({
          status: approved ? RECEIPT_STATES.APPLIED : RECEIPT_STATES.NEEDS_USER_ACTION,
          target: destination,
          summary: reason,
          artifactId,
          undoScope: UNDO_SCOPES.NOT_APPLICABLE
        });
        resolve(
          Object.freeze({
            allowed: approved,
            switchedToLocal: Boolean(switchedToLocal),
            mode: currentPrivacyMode,
            status: receipt.status,
            reason,
            receipt,
            consentRecord
          })
        );
      }

      function onKeyDown(ev) {
        if (ev.key === 'Escape') {
          ev.preventDefault();
          finish(false, false);
        } else if (ev.key === 'Enter') {
          ev.preventDefault();
          finish(true, false);
        }
      }

      backdrop.addEventListener('click', (ev) => {
        if (ev.target === backdrop) {
          finish(false, false);
          return;
        }
        const btn = ev.target.closest('[data-consent-act]');
        if (!btn) return;
        const act = btn.getAttribute('data-consent-act');
        if (act === 'allow') finish(true, false);
        else if (act === 'switch-local') finish(false, true);
        else finish(false, false);
      });

      document.addEventListener('keydown', onKeyDown);
      mount.appendChild(backdrop);
    });
  }

  // =========================================================================
  // 4. IMMUTABLE CAPTURED ARTIFACT LEDGER
  // =========================================================================

  const artifactMap = new Map();
  let artifactOrder = [];

  (function loadArtifacts() {
    const raw = storageGet(ARTIFACT_STORAGE_KEY);
    if (!raw) return;
    try {
      const list = JSON.parse(raw);
      if (Array.isArray(list)) {
        list.slice(0, MAX_ARTIFACTS).forEach((item) => {
          if (item && item.artifactId) {
            const frozen = deepFreeze(item);
            artifactMap.set(frozen.artifactId, frozen);
            artifactOrder.push(frozen.artifactId);
          }
        });
      }
    } catch (_) {}
  })();

  function persistArtifacts() {
    const items = artifactOrder.map((id) => artifactMap.get(id)).filter(Boolean);
    if (storageSet(ARTIFACT_STORAGE_KEY, JSON.stringify(items))) return;
    // Graceful quota fallback: strip bulky imageDataUrl only in localStorage copy (full image stays in RAM)
    const compact = items.map((a) => ({
      ...a,
      imageDataUrl: a.imageDataUrl && a.imageDataUrl.length > 4096 ? '' : a.imageDataUrl
    }));
    storageSet(ARTIFACT_STORAGE_KEY, JSON.stringify(compact));
  }

  function normalizeTaintLevel(taint) {
    const t = String(taint || TAINT_LEVELS.PRIVATE).trim().toLowerCase();
    return Object.values(TAINT_LEVELS).includes(t) ? t : TAINT_LEVELS.PRIVATE;
  }

  function createArtifact(opts) {
    const o = opts || {};
    const sourceApp = String(o.sourceApp || o.sourceAppId || 'unknown').trim();
    const sourcePackage = String(o.sourcePackage || APP_TO_PACKAGE[sourceApp] || '').trim();

    let docAnchorUri = '';
    if (o.docAnchorUri) {
      const parsed = parseDocAnchor(o.docAnchorUri);
      if (!parsed) {
        throw new Error(`Invalid docAnchorUri in createArtifact: "${o.docAnchorUri}"`);
      }
      docAnchorUri = parsed.canonicalUri;
    }

    const title = String(o.title || '').trim();
    const contentText = o.contentText != null ? String(o.contentText) : '';
    const imageDataUrl = String(o.imageDataUrl || o.imagePathOrDataUri || '').trim();
    const provenance = String(o.provenance || 'explicit_capture').trim();
    const taintLevel = normalizeTaintLevel(o.taintLevel);
    const allowedSinks = Array.isArray(o.allowedSinks)
      ? Array.from(new Set(o.allowedSinks.map((s) => String(s).trim().toLowerCase()).filter(Boolean)))
      : [];
    const metadata = o.metadata && typeof o.metadata === 'object' ? { ...o.metadata } : {};

    const artifactId = o.artifactId ? String(o.artifactId).trim() : makeId('art');
    const capturedAtMs = typeof o.capturedAtMs === 'number' && o.capturedAtMs > 0 ? o.capturedAtMs : Date.now();
    const privacyModeAtCapture = getPrivacyMode();
    const contentHash = computeContentHash({
      sourcePackage,
      sourceApp,
      docAnchorUri,
      title,
      contentText,
      imageDataUrl,
      provenance,
      taintLevel
    });

    const artifact = deepFreeze({
      artifactId,
      schemaVersion: SCHEMA_VERSION,
      sourceApp,
      sourceAppId: sourceApp,
      sourcePackage,
      docAnchorUri,
      title,
      contentText,
      imageDataUrl,
      imagePathOrDataUri: imageDataUrl,
      provenance,
      capturedAtMs,
      contentHash,
      privacyModeAtCapture,
      allowedSinks,
      taintLevel,
      metadata
    });

    artifactMap.set(artifactId, artifact);
    artifactOrder = [artifactId, ...artifactOrder.filter((id) => id !== artifactId)].slice(0, MAX_ARTIFACTS);
    // Prune evicted IDs from map
    if (artifactMap.size > MAX_ARTIFACTS) {
      const keep = new Set(artifactOrder);
      for (const key of artifactMap.keys()) {
        if (!keep.has(key)) artifactMap.delete(key);
      }
    }
    persistArtifacts();
    return artifact;
  }

  function getArtifact(id) {
    if (!id) return null;
    return artifactMap.get(String(id)) || null;
  }

  function listArtifacts(filter) {
    const f = filter || {};
    const all = artifactOrder.map((id) => artifactMap.get(id)).filter(Boolean);
    const filtered = f.sourceApp
      ? all.filter((a) => a.sourceApp === f.sourceApp)
      : all;
    return Object.freeze(filtered);
  }

  function verifyArtifactIntegrity(artifact) {
    if (!artifact || typeof artifact !== 'object') return false;
    const expected = computeContentHash(artifact);
    return expected === artifact.contentHash;
  }

  function clearArtifacts() {
    artifactMap.clear();
    artifactOrder = [];
    storageRemove(ARTIFACT_STORAGE_KEY);
  }

  // =========================================================================
  // 5. PERSONAL TEACHING RULES STORE (`EditDelta -> teachingRules[]`)
  // =========================================================================

  let teachingRules = [];
  const ruleListeners = new Set();

  (function loadTeachingRules() {
    const raw = storageGet(TEACHING_RULES_STORAGE_KEY);
    if (!raw) return;
    try {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) {
        teachingRules = parsed.filter((r) => r && r.id && r.kind).map((r) => deepFreeze(r));
      }
    } catch (_) {}
  })();

  function persistTeachingRules() {
    storageSet(TEACHING_RULES_STORAGE_KEY, JSON.stringify(teachingRules));
    ruleListeners.forEach((fn) => {
      try {
        fn(teachingRules.slice());
      } catch (_) {}
    });
  }

  function escapeRegExp(s) {
    return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  }

  function getTeachingRules(appId) {
    if (!appId) return Object.freeze(teachingRules.slice());
    const target = String(appId).trim().toLowerCase();
    return Object.freeze(
      teachingRules.filter((r) => r.appId === target || r.appId === '*')
    );
  }

  function addTeachingRule(opts) {
    const o = opts || {};
    const appId = String(o.appId || 'todoist').trim().toLowerCase();
    const kind = String(o.kind || 'shorthand_expand').trim().toLowerCase();
    const trigger = String(o.trigger || '').trim();
    const action = String(o.action || '').trim();
    if (!kind || !action) {
      throw new Error('TeachingRule requires non-empty kind and action');
    }
    const label =
      String(o.label || '').trim() ||
      (kind === 'diagram_attach_pref'
        ? `Sketch attach: ${action}`
        : `${trigger || '*'} → ${action}`);

    const now = Date.now();
    const existingIdx = teachingRules.findIndex(
      (r) =>
        r.appId === appId &&
        r.kind === kind &&
        r.trigger.toLowerCase() === trigger.toLowerCase()
    );

    let rule;
    if (existingIdx >= 0) {
      const prev = teachingRules[existingIdx];
      rule = deepFreeze({
        id: prev.id,
        appId,
        kind,
        trigger,
        action,
        label,
        createdAtMs: prev.createdAtMs,
        updatedAtMs: now,
        appliedCount: prev.appliedCount || 0
      });
      teachingRules[existingIdx] = rule;
    } else {
      rule = deepFreeze({
        id: o.id ? String(o.id) : makeId('rule'),
        appId,
        kind,
        trigger,
        action,
        label,
        createdAtMs: now,
        updatedAtMs: now,
        appliedCount: 0
      });
      teachingRules.unshift(rule);
    }
    persistTeachingRules();
    return rule;
  }

  function removeTeachingRule(id) {
    const before = teachingRules.length;
    teachingRules = teachingRules.filter((r) => r.id !== id);
    const removed = teachingRules.length !== before;
    if (removed) persistTeachingRules();
    return removed;
  }

  function clearTeachingRules(appId) {
    if (!appId) {
      teachingRules = [];
    } else {
      const target = String(appId).trim().toLowerCase();
      teachingRules = teachingRules.filter((r) => r.appId !== target);
    }
    persistTeachingRules();
  }

  function getDiagramAttachPreference(appId) {
    const rules = getTeachingRules(appId || 'todoist');
    const found = rules.find((r) => r.kind === 'diagram_attach_pref');
    return found ? found.action : null;
  }

  /**
   * Applies persisted teaching rules to a staged Todoist/app task object, returning a
   * transformed shallow copy annotated with `appliedRuleIds` and `appliedRuleLabels`.
   */
  function applyTeachingRulesToTask(task, appId) {
    if (!task || typeof task !== 'object') return task;
    const aid = String(appId || 'todoist').trim().toLowerCase();
    const rules = getTeachingRules(aid);
    if (!rules.length) return { ...task };

    let title = String(task.title || '');
    let due = task.due;
    let priority = task.priority;
    const tags = Array.isArray(task.tags) ? task.tags.slice() : [];
    let diagramAttachPreference = task.diagramAttachPreference || null;
    const appliedRuleIds = Array.isArray(task.appliedRuleIds) ? task.appliedRuleIds.slice() : [];
    const appliedRuleLabels = Array.isArray(task.appliedRuleLabels) ? task.appliedRuleLabels.slice() : [];

    const orderedRules = rules.slice().sort((a, b) => {
      const rank = (k) => (k === 'shorthand_expand' || k === 'text_replace' || k === 'tag_expand' ? 0 : 1);
      return rank(a.kind) - rank(b.kind);
    });

    for (let i = 0; i < orderedRules.length; i++) {
      const rule = orderedRules[i];
      let matched = false;

      if (rule.kind === 'shorthand_expand' || rule.kind === 'text_replace') {
        if (rule.trigger) {
          const rx = new RegExp(escapeRegExp(rule.trigger), 'gi');
          if (rx.test(title)) {
            const alreadyHasAction = title.toLowerCase().includes(rule.action.toLowerCase());
            title = alreadyHasAction
              ? title.replace(rx, '').replace(/\s{2,}/g, ' ').trim()
              : title.replace(rx, rule.action).replace(/\s{2,}/g, ' ').trim();
            matched = true;
          }
        }
      } else if (rule.kind === 'tag_expand') {
        if (rule.trigger) {
          const rx = new RegExp(escapeRegExp(rule.trigger), 'gi');
          if (rx.test(title)) {
            if (!title.toLowerCase().includes(rule.action.toLowerCase())) {
              title = title.replace(rx, rule.action).replace(/\s{2,}/g, ' ').trim();
            }
            if (!tags.includes(rule.action)) tags.push(rule.action);
            matched = true;
          }
        }
      } else if (rule.kind === 'due_override') {
        const trigMatches =
          !rule.trigger ||
          rule.trigger === '*' ||
          title.toLowerCase().includes(rule.trigger.toLowerCase());
        if (trigMatches) {
          due = rule.action;
          matched = true;
        }
      } else if (rule.kind === 'priority_rule') {
        if (rule.trigger && title.toLowerCase().includes(rule.trigger.toLowerCase())) {
          const parsedP = Number(rule.action);
          if (Number.isFinite(parsedP) && parsedP >= 1 && parsedP <= 4) {
            priority = parsedP;
            matched = true;
          }
        }
      } else if (rule.kind === 'diagram_attach_pref') {
        diagramAttachPreference = rule.action;
        matched = true;
      }

      if (matched) {
        if (!appliedRuleIds.includes(rule.id)) appliedRuleIds.push(rule.id);
        if (!appliedRuleLabels.includes(rule.label)) appliedRuleLabels.push(rule.label);
      }
    }

    const next = {
      ...task,
      title,
      due,
      priority,
      tags,
      appliedRuleIds,
      appliedRuleLabels
    };
    if (diagramAttachPreference) {
      next.diagramAttachPreference = diagramAttachPreference;
    }
    return next;
  }

  function subscribeTeachingRules(fn) {
    if (typeof fn !== 'function') return () => {};
    ruleListeners.add(fn);
    return () => ruleListeners.delete(fn);
  }

  const TeachingRulesStore = Object.freeze({
    getTeachingRules,
    addTeachingRule,
    removeTeachingRule,
    clearTeachingRules,
    applyTeachingRulesToTask,
    getDiagramAttachPreference,
    subscribe: subscribeTeachingRules
  });

  // =========================================================================
  // PUBLIC EXPORT (`window.SolOSArtifact` + CommonJS)
  // =========================================================================

  const SolOSArtifact = Object.freeze({
    SCHEMA_VERSION,
    PRIVACY_MODES,
    RECEIPT_STATES,
    UNDO_SCOPES,
    TAINT_LEVELS,

    // CapturedArtifact Ledger
    createArtifact,
    getArtifact,
    listArtifacts,
    verifyArtifactIntegrity,
    clearArtifacts,

    // Doc-Anchor Resolver (`solos://doc-anchor/v1`)
    buildDocAnchor,
    parseDocAnchor,
    validateDocAnchor,
    isValidDocAnchor,
    formatDocAnchorLabel,
    jumpToAnchor,

    // Truthful 5-State Execution Receipts
    createReceipt,
    renderReceiptBadgeHtml,

    // Toggleable Privacy Mode (`local_strict` default <-> `cloud_consent`)
    getPrivacyMode,
    setPrivacyMode,
    togglePrivacyMode,
    isCloudAllowed,
    subscribePrivacy,
    requestCloudConsent,
    getConsentLog,
    clearConsentLog,

    // Personal Learning Loop (`EditDelta -> teachingRules[]`)
    TeachingRulesStore
  });

  if (root) {
    root.SolOSArtifact = SolOSArtifact;
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = SolOSArtifact;
  }
})(typeof window !== 'undefined' ? window : globalThis);
