/**
 * Sol:OS Todoist Stylus Ink Checklist & Spatial Diagram Attachment Modal (Wave 2)
 *
 * Exposes `window.SolOSInkChecklist = { open(api, options), close(), isOpen(), openDiagramLightbox(info) }`.
 * Designed for Daylight Computer DC1 LivePaper (60-120Hz reflective LCD, 8-bit grayscale,
 * Wacom EMR pressure-sensitive stylus, zero EPD workarounds).
 */
(function () {
  'use strict';

  const SLIP_ROLL_KEY = 'solos_todoist_slip_roll_v1';
  const GEMINI_KEY_STORAGE = 'solos_ink_gemini_key_v1';
  const FALLBACK_RULES_STORAGE = 'solos_v3_teaching_rules_v1';
  const MAX_HISTORY_SLIPS = 20;
  const CHECKBOX_MARGIN_CSS = 42;
  const DEFAULT_MAX_ATTACH_DISTANCE_PX = 280;
  const PALM_REJECT_WINDOW_MS = 1200;
  const INK_COLOR = '#1A1A1A';

  let lineSpacingCss = 42;
  let modalEl = null;
  let lightboxEl = null;
  let currentApi = null;
  let currentOptions = null;
  let keydownHandler = null;
  let privacyUnsub = null;
  let resizeObserver = null;
  let liveSegTimer = null;

  // Drawing & analysis state
  let strokes = [];
  let undoClearSnapshot = [];
  let activeStroke = null;
  let activePointerId = null;
  let lastPenEventMs = 0;
  let palmRejectEnabled = true;
  let eraserMode = false;
  let tagMode = null; // null = Auto, 'task', 'diagram'
  let analysisState = null; // { taskLines, diagrams, parsedTasks, attachments, isStaged, ocrSource }
  let manualDiagramAssignments = {}; // { [diagramId]: taskLineIndex }
  let canvasHitTags = []; // [{ x, y, w, h, isDiagram, index }]
  let pendingRuleSuggestion = null; // EditDelta -> teachingRules[] whisper candidate
  let rulesDrawerOpen = false;

  let canvasEl = null;
  let canvasScrollEl = null;
  let ctx = null;
  let canvasWidth = 520;
  let canvasHeight = 360;
  let dpr = 1;

  // ---------------------------------------------------------------------------
  // Stroke Geometry Helpers
  // ---------------------------------------------------------------------------

  function createStroke(opts) {
    return {
      id: (opts && opts.id) || ('st_' + Math.random().toString(36).slice(2, 9)),
      toolType: (opts && opts.toolType) || 'pen',
      baseWidth: (opts && opts.baseWidth) || 2.3,
      color: (opts && opts.color) || INK_COLOR,
      manualTag: (opts && opts.manualTag) || null,
      sampleHint: (opts && opts.sampleHint) || null,
      points: [],
      bounds: { left: 0, top: 0, right: 0, bottom: 0 }
    };
  }

  function addPoint(stroke, x, y, pressure, time) {
    const p = Math.max(0.12, Math.min(1.0, Number.isFinite(pressure) ? pressure : 0.6));
    const pt = { x, y, p, t: time || performance.now() };
    if (stroke.points.length === 0) {
      stroke.bounds = { left: x, top: y, right: x, bottom: y };
    } else {
      if (x < stroke.bounds.left) stroke.bounds.left = x;
      if (x > stroke.bounds.right) stroke.bounds.right = x;
      if (y < stroke.bounds.top) stroke.bounds.top = y;
      if (y > stroke.bounds.bottom) stroke.bounds.bottom = y;
    }
    stroke.points.push(pt);
  }

  function strokeWidth(s) {
    return Math.max(0, s.bounds.right - s.bounds.left);
  }

  function strokeHeight(s) {
    return Math.max(0, s.bounds.bottom - s.bounds.top);
  }

  function strokeCenterX(s) {
    return (s.bounds.left + s.bounds.right) * 0.5;
  }

  function strokeCenterY(s) {
    return (s.bounds.top + s.bounds.bottom) * 0.5;
  }

  function strokePathLength(s) {
    let len = 0;
    for (let i = 1; i < s.points.length; i++) {
      len += Math.hypot(s.points[i].x - s.points[i - 1].x, s.points[i].y - s.points[i - 1].y);
    }
    return len;
  }

  function isClosedLoop(s) {
    if (s.points.length < 6) return false;
    const pathLen = strokePathLength(s);
    if (pathLen < 24) return false;
    const first = s.points[0];
    const last = s.points[s.points.length - 1];
    const endDist = Math.hypot(last.x - first.x, last.y - first.y);
    const diag = Math.hypot(strokeWidth(s), strokeHeight(s));
    return endDist <= Math.max(15, diag * 0.32) && pathLen >= diag * 2.05;
  }

  function unionBounds(list) {
    const out = { left: Infinity, top: Infinity, right: -Infinity, bottom: -Infinity };
    for (const s of list) {
      if (!s.points.length) continue;
      if (s.bounds.left < out.left) out.left = s.bounds.left;
      if (s.bounds.top < out.top) out.top = s.bounds.top;
      if (s.bounds.right > out.right) out.right = s.bounds.right;
      if (s.bounds.bottom > out.bottom) out.bottom = s.bounds.bottom;
    }
    if (!Number.isFinite(out.left)) return { left: 0, top: 0, right: 0, bottom: 0 };
    return out;
  }

  function rectEdgeDistance(a, b) {
    let dx = 0;
    if (a.right < b.left) dx = b.left - a.right;
    else if (b.right < a.left) dx = a.left - b.right;
    let dy = 0;
    if (a.bottom < b.top) dy = b.top - a.bottom;
    else if (b.bottom < a.top) dy = a.top - b.bottom;
    return Math.hypot(dx, dy);
  }

  function hitsStroke(s, px, py, radius) {
    if (!s.points.length) return false;
    if (
      px < s.bounds.left - radius ||
      px > s.bounds.right + radius ||
      py < s.bounds.top - radius ||
      py > s.bounds.bottom + radius
    ) {
      return false;
    }
    const r2 = radius * radius;
    if (s.points.length === 1) {
      const dx = px - s.points[0].x;
      const dy = py - s.points[0].y;
      return dx * dx + dy * dy <= r2;
    }
    for (let i = 1; i < s.points.length; i++) {
      const a = s.points[i - 1];
      const b = s.points[i];
      const abx = b.x - a.x;
      const aby = b.y - a.y;
      const lenSq = abx * abx + aby * aby;
      let t = lenSq < 1e-4 ? 0 : ((px - a.x) * abx + (py - a.y) * aby) / lenSq;
      t = Math.max(0, Math.min(1, t));
      const dx = px - (a.x + t * abx);
      const dy = py - (a.y + t * aby);
      if (dx * dx + dy * dy <= r2) return true;
    }
    return false;
  }

  // ---------------------------------------------------------------------------
  // Wave 2 Hardened Stroke Segmentation (1:1 Parity with StrokeClassifier.java)
  // ---------------------------------------------------------------------------

  function ufFind(parent, x) {
    while (parent[x] !== x) {
      parent[x] = parent[parent[x]];
      x = parent[x];
    }
    return x;
  }

  function ufUnion(parent, a, b) {
    const ra = ufFind(parent, a);
    const rb = ufFind(parent, b);
    if (ra !== rb) parent[ra] = rb;
  }

  function classifyStrokes(strokeList, customRowH, customMarginX) {
    const valid = (strokeList || []).filter((s) => s && s.points && s.points.length > 0);
    if (!valid.length) return { taskLines: [], diagrams: [] };

    const rowH = Math.max(24, customRowH || lineSpacingCss || 42);
    const marginX = Number.isFinite(customMarginX) ? customMarginX : CHECKBOX_MARGIN_CSS;
    const n = valid.length;

    const isDiagramSeed = new Array(n).fill(false);
    const isDiagramStroke = new Array(n).fill(false);
    const isForcedTask = new Array(n).fill(false);
    const inGutter = new Array(n).fill(false);

    for (let i = 0; i < n; i++) {
      const s = valid[i];
      if (s.manualTag === 'task') isForcedTask[i] = true;
      else if (s.manualTag === 'diagram') isDiagramSeed[i] = true;

      const w = strokeWidth(s);
      const h = strokeHeight(s);
      inGutter[i] = s.bounds.right <= marginX + rowH * 0.45 && h <= rowH * 1.05 && w <= rowH * 1.05;
    }

    // Stage 0a: Wide straight structural axes/timelines & tall vertical bars
    const isStructuralLine = new Array(n).fill(false);
    for (let i = 0; i < n; i++) {
      if (isForcedTask[i] || inGutter[i]) continue;
      const s = valid[i];
      const w = strokeWidth(s);
      const h = strokeHeight(s);
      const diag = Math.hypot(w, h);
      const linearity = diag > 1 ? strokePathLength(s) / diag : 99;
      const wideAxis = w > rowH * 2.15 && h < rowH * 0.88 && linearity < 1.24;
      const tallAxis = h > rowH * 1.20 && w < rowH * 0.55 && linearity < 1.24;
      if (wideAxis || tallAxis) isStructuralLine[i] = true;
    }

    // Stage 0b: Multi-stroke open boxes / L-corner frames / horizontal wireframes (T3)
    const isMultiStrokeBox = detectMultiStrokeBoxes(valid, isForcedTask, inGutter, rowH);

    // Stage 0c: Pre-protect collinear horizontal text rows (stops cursive f/g/y contagion T1/T2)
    const protectedTextRow = detectProtectedTextRows(
      valid, isForcedTask, isDiagramSeed, inGutter, isStructuralLine, isMultiStrokeBox, rowH, marginX
    );

    // Stage 1: Diagram seed detection
    for (let i = 0; i < n; i++) {
      if (isForcedTask[i] || isDiagramSeed[i] || inGutter[i]) continue;
      const s = valid[i];
      const w = strokeWidth(s);
      const h = strokeHeight(s);

      if (isStructuralLine[i] || isMultiStrokeBox[i]) {
        isDiagramSeed[i] = true;
        continue;
      }

      const area = Math.max(1, w) * Math.max(1, h);
      const largeClosedSeed =
        isClosedLoop(s) && (h > rowH * 0.82 || w > rowH * 1.15) && area > (rowH * 0.80) ** 2;
      const tallLimit = protectedTextRow[i] ? rowH * 1.65 : rowH * 1.30;
      const tallSeed = h > tallLimit;
      const diagonalSeed =
        !protectedTextRow[i] && h > rowH * 0.92 && w > rowH * 0.92 && strokePathLength(s) > rowH * 1.55;

      if (tallSeed || largeClosedSeed || diagonalSeed) {
        isDiagramSeed[i] = true;
      }
    }

    // Stage 1b: Isolated right-margin sketches (T4)
    detectRightMarginSketches(
      valid, isForcedTask, isDiagramSeed, protectedTextRow, inGutter, rowH, marginX
    );

    for (let i = 0; i < n; i++) isDiagramStroke[i] = isDiagramSeed[i];

    // Stage 2: Bounded 2-hop region grow strictly around Stage-1 seed cluster bounds
    const seedBoxes = buildSeedClusterBounds(valid, isDiagramSeed, rowH);
    const growRadius = rowH * 0.36;

    for (let hop = 0; hop < 2; hop++) {
      let changed = false;
      for (let i = 0; i < n; i++) {
        if (isDiagramStroke[i] || isForcedTask[i] || inGutter[i]) continue;
        const cb = valid[i].bounds;
        for (const seedBox of seedBoxes) {
          const strictlyInside =
            cb.left >= seedBox.left - rowH * 0.14 &&
            cb.right <= seedBox.right + rowH * 0.14 &&
            cb.top >= seedBox.top - rowH * 0.14 &&
            cb.bottom <= seedBox.bottom + rowH * 0.14;

          if (protectedTextRow[i] && !strictlyInside) continue;

          const distToSeed = rectEdgeDistance(cb, seedBox);
          if (strictlyInside || (distToSeed <= growRadius && strokeWidth(valid[i]) < rowH * 2.8)) {
            isDiagramStroke[i] = true;
            if (cb.left < seedBox.left) seedBox.left = cb.left;
            if (cb.top < seedBox.top) seedBox.top = cb.top;
            if (cb.right > seedBox.right) seedBox.right = cb.right;
            if (cb.bottom > seedBox.bottom) seedBox.bottom = cb.bottom;
            changed = true;
            break;
          }
        }
      }
      if (!changed) break;
    }

    // Stage 3 & 4: Cluster diagrams & horizontal task lines
    const diagIdx = [];
    const taskCandidates = [];
    for (let i = 0; i < n; i++) {
      if (isDiagramStroke[i]) diagIdx.push(i);
      else taskCandidates.push(valid[i]);
    }

    const diagrams = buildDiagramClusters(valid, diagIdx, rowH);
    const taskLines = buildTaskLines(taskCandidates, rowH, marginX);
    return { taskLines, diagrams };
  }

  function detectMultiStrokeBoxes(valid, isForcedTask, inGutter, rowH) {
    const n = valid.length;
    const out = new Array(n).fill(false);
    const angular = new Array(n).fill(false);

    for (let i = 0; i < n; i++) {
      if (isForcedTask[i] || inGutter[i]) continue;
      const s = valid[i];
      const w = strokeWidth(s);
      const h = strokeHeight(s);
      const span = Math.hypot(w, h);
      if (span < rowH * 0.45) continue;
      const ratio = span > 1 ? strokePathLength(s) / span : 99;
      if (ratio <= 1.52 && (w >= rowH * 0.5 || h >= rowH * 0.5)) {
        angular[i] = true;
      }
    }

    const parent = Array.from({ length: n }, (_, i) => i);
    const joinGap = rowH * 0.30;
    for (let i = 0; i < n; i++) {
      if (!angular[i]) continue;
      for (let j = i + 1; j < n; j++) {
        if (!angular[j]) continue;
        if (rectEdgeDistance(valid[i].bounds, valid[j].bounds) <= joinGap) {
          ufUnion(parent, i, j);
        }
      }
    }

    const comps = new Map();
    for (let i = 0; i < n; i++) {
      if (!angular[i]) continue;
      const r = ufFind(parent, i);
      if (!comps.has(r)) comps.set(r, []);
      comps.get(r).push(i);
    }

    for (const comp of comps.values()) {
      if (comp.length < 2) continue;
      const u = unionBounds(comp.map((idx) => valid[idx]));
      let totalPath = 0;
      for (const idx of comp) totalPath += strokePathLength(valid[idx]);
      const w = Math.max(0, u.right - u.left);
      const h = Math.max(0, u.bottom - u.top);
      const area = Math.max(1, w) * Math.max(1, h);
      const perim = 2 * (w + h);

      const boxLike =
        area > (rowH * 0.78) ** 2 && h >= rowH * 0.58 && w >= rowH * 0.75 && totalPath >= perim * 0.68;
      const wideWireframe = w > rowH * 2.1 && h >= rowH * 0.45 && totalPath >= w * 1.15;
      if (boxLike || wideWireframe) {
        for (const idx of comp) out[idx] = true;
      }
    }
    return out;
  }

  function detectProtectedTextRows(
    valid, isForcedTask, isDiagramSeed, inGutter, isStructuralLine, isMultiStrokeBox, rowH, marginX
  ) {
    const n = valid.length;
    const prot = new Array(n).fill(false);
    const cands = [];
    for (let i = 0; i < n; i++) {
      if (isDiagramSeed[i] || isStructuralLine[i] || isMultiStrokeBox[i]) continue;
      const s = valid[i];
      if (!isForcedTask[i] && !inGutter[i]) {
        if (strokeHeight(s) > rowH * 1.65) continue;
        const area = Math.max(1, strokeWidth(s)) * Math.max(1, strokeHeight(s));
        if (isClosedLoop(s) && area > (rowH * 0.80) ** 2) continue;
      }
      cands.push(i);
    }

    cands.sort((a, b) => {
      const cy = strokeCenterY(valid[a]) - strokeCenterY(valid[b]);
      return Math.abs(cy) > 0.5 ? cy : valid[a].bounds.left - valid[b].bounds.left;
    });

    const bands = [];
    const bandTol = rowH * 0.48;
    for (const idx of cands) {
      const cy = strokeCenterY(valid[idx]);
      let best = null;
      let bestD = Infinity;
      for (const b of bands) {
        const d = Math.abs(cy - b.centerY);
        if (d <= bandTol && d < bestD) {
          bestD = d;
          best = b;
        }
      }
      if (!best) bands.push({ indices: [idx], centerY: cy });
      else {
        best.indices.push(idx);
        best.centerY = best.indices.reduce((acc, k) => acc + strokeCenterY(valid[k]), 0) / best.indices.length;
      }
    }

    const maxWordGap = rowH * 1.15;
    for (const band of bands) {
      band.indices.sort((a, b) => valid[a].bounds.left - valid[b].bounds.left);
      const runs = [];
      let cur = [];
      let runRight = -Infinity;
      for (const idx of band.indices) {
        const b = valid[idx].bounds;
        if (!cur.length) {
          cur.push(idx);
          runRight = b.right;
        } else if (b.left - runRight <= maxWordGap) {
          cur.push(idx);
          if (b.right > runRight) runRight = b.right;
        } else {
          runs.push(cur);
          cur = [idx];
          runRight = b.right;
        }
      }
      if (cur.length) runs.push(cur);

      let bandHasLeftTextRun = false;
      for (const run of runs) {
        let hasGutter = false;
        let normalCount = 0;
        const rb = unionBounds(run.map((k) => valid[k]));
        for (const k of run) {
          if (inGutter[k]) hasGutter = true;
          if (strokeHeight(valid[k]) <= rowH * 1.18) normalCount++;
        }
        const startsNearLeft = rb.left <= marginX + rowH * 2.5;
        const isIsolatedRightMarginRun = bandHasLeftTextRun && rb.left >= marginX + rowH * 3.4;
        const looksText =
          !isIsolatedRightMarginRun &&
          ((hasGutter && run.length >= 2) ||
            (run.length >= 2 && normalCount >= 2 && startsNearLeft) ||
            (run.length >= 3 && normalCount >= 2 && rb.right - rb.left > rowH * 1.2));
        if (looksText) {
          bandHasLeftTextRun = true;
          for (const k of run) prot[k] = true;
        }
      }
    }
    return prot;
  }

  function detectRightMarginSketches(
    valid, isForcedTask, isDiagramSeed, protectedTextRow, inGutter, rowH, marginX
  ) {
    const n = valid.length;
    const rightZoneMinX = marginX + rowH * 3.4;
    const separationGap = rowH * 1.20;

    const rightCands = [];
    for (let i = 0; i < n; i++) {
      if (isForcedTask[i] || isDiagramSeed[i] || protectedTextRow[i] || inGutter[i]) continue;
      if (valid[i].bounds.left >= rightZoneMinX) rightCands.push(i);
    }
    if (!rightCands.length) return;

    const m = rightCands.length;
    const parent = Array.from({ length: m }, (_, i) => i);
    for (let i = 0; i < m; i++) {
      for (let j = i + 1; j < m; j++) {
        if (rectEdgeDistance(valid[rightCands[i]].bounds, valid[rightCands[j]].bounds) <= rowH * 0.65) {
          ufUnion(parent, i, j);
        }
      }
    }

    const groups = new Map();
    for (let i = 0; i < m; i++) {
      const r = ufFind(parent, i);
      if (!groups.has(r)) groups.set(r, []);
      groups.get(r).push(rightCands[i]);
    }

    for (const grp of groups.values()) {
      const gb = unionBounds(grp.map((k) => valid[k]));
      let hasLeftText = false;
      let minLeftGap = Infinity;
      for (let i = 0; i < n; i++) {
        if (!protectedTextRow[i] && !isForcedTask[i]) continue;
        const tb = valid[i].bounds;
        const overlapsY = tb.bottom >= gb.top - rowH * 0.45 && tb.top <= gb.bottom + rowH * 0.45;
        if (overlapsY && tb.right < gb.left) {
          hasLeftText = true;
          const gap = gb.left - tb.right;
          if (gap < minLeftGap) minLeftGap = gap;
        }
      }
      if (hasLeftText && minLeftGap >= separationGap) {
        for (const k of grp) isDiagramSeed[k] = true;
      }
    }
  }

  function buildSeedClusterBounds(valid, isDiagramSeed, rowH) {
    const seeds = [];
    for (let i = 0; i < isDiagramSeed.length; i++) {
      if (isDiagramSeed[i]) seeds.push(i);
    }
    if (!seeds.length) return [];

    const m = seeds.length;
    const parent = Array.from({ length: m }, (_, i) => i);
    for (let i = 0; i < m; i++) {
      for (let j = i + 1; j < m; j++) {
        const si = valid[seeds[i]];
        const sj = valid[seeds[j]];
        if (si.sampleHint && sj.sampleHint && si.sampleHint !== sj.sampleHint) continue;
        if (rectEdgeDistance(si.bounds, sj.bounds) <= rowH * 1.15) {
          ufUnion(parent, i, j);
        }
      }
    }

    const boxes = new Map();
    for (let i = 0; i < m; i++) {
      const r = ufFind(parent, i);
      const sb = valid[seeds[i]].bounds;
      if (!boxes.has(r)) {
        boxes.set(r, { left: sb.left, top: sb.top, right: sb.right, bottom: sb.bottom });
      } else {
        const b = boxes.get(r);
        if (sb.left < b.left) b.left = sb.left;
        if (sb.top < b.top) b.top = sb.top;
        if (sb.right > b.right) b.right = sb.right;
        if (sb.bottom > b.bottom) b.bottom = sb.bottom;
      }
    }
    return Array.from(boxes.values());
  }

  function buildDiagramClusters(all, indices, rowH) {
    if (!indices.length) return [];
    const m = indices.length;
    const parent = Array.from({ length: m }, (_, i) => i);
    const mergeGap = rowH * 1.15;
    for (let i = 0; i < m; i++) {
      const si = all[indices[i]];
      for (let j = i + 1; j < m; j++) {
        const sj = all[indices[j]];
        if (si.sampleHint && sj.sampleHint && si.sampleHint !== sj.sampleHint) continue;
        if (rectEdgeDistance(si.bounds, sj.bounds) <= mergeGap) {
          ufUnion(parent, i, j);
        }
      }
    }

    const buckets = new Map();
    for (let i = 0; i < m; i++) {
      const r = ufFind(parent, i);
      if (!buckets.has(r)) buckets.set(r, []);
      buckets.get(r).push(all[indices[i]]);
    }

    const groups = Array.from(buckets.values()).sort((a, b) => {
      const ba = unionBounds(a);
      const bb = unionBounds(b);
      const cy = (ba.top + ba.bottom) * 0.5 - (bb.top + bb.bottom) * 0.5;
      return Math.abs(cy) > 1 ? cy : ba.left - bb.left;
    });

    return groups.map((grp, idx) => {
      const bounds = unionBounds(grp);
      const hint = grp.find((s) => s.sampleHint)?.sampleHint || null;
      const closedCount = grp.filter(isClosedLoop).length;
      const aspect = (bounds.right - bounds.left) / Math.max(1, bounds.bottom - bounds.top);
      let kind = 'Sketch';
      if (closedCount >= 2 && aspect > 1.3) kind = 'Flowchart';
      else if (closedCount >= 1 && grp.length >= 3) kind = 'Diagram';
      else if (bounds.bottom - bounds.top > rowH * 2.0) kind = 'Schematic';
      else if (aspect > 2.8 && grp.length >= 2) kind = 'Wireframe';
      return {
        diagramIndex: idx,
        id: 'diagram_' + (idx + 1),
        strokes: grp,
        bounds,
        label: hint || `${kind} #${idx + 1}`
      };
    });
  }

  function buildTaskLines(taskStrokes, rowH, marginX) {
    if (!taskStrokes.length) return [];
    const sorted = [...taskStrokes].sort((a, b) => {
      const cy = strokeCenterY(a) - strokeCenterY(b);
      return Math.abs(cy) > 0.5 ? cy : a.bounds.left - b.bounds.left;
    });

    const rows = [];
    const rowTol = rowH * 0.56;
    for (const s of sorted) {
      const cy = strokeCenterY(s);
      let bestRow = null;
      let bestDist = Infinity;
      for (const r of rows) {
        const rowHint = r.strokes.find((x) => x.sampleHint)?.sampleHint;
        if (rowHint && s.sampleHint && rowHint !== s.sampleHint) continue;
        const d = Math.abs(cy - r.centerY);
        if (d <= rowTol && d < bestDist) {
          bestDist = d;
          bestRow = r;
        }
      }
      if (!bestRow) rows.push({ strokes: [s], centerY: cy });
      else {
        bestRow.strokes.push(s);
        bestRow.centerY =
          bestRow.strokes.reduce((acc, item) => acc + strokeCenterY(item), 0) / bestRow.strokes.length;
      }
    }

    rows.sort((a, b) => a.centerY - b.centerY);

    return rows.map((row, idx) => {
      const rowStrokes = [...row.strokes].sort((a, b) => a.bounds.left - b.bounds.left);
      const bounds = unionBounds(rowStrokes);
      let gutterCount = 0;
      const bodyStrokes = [];
      for (const s of rowStrokes) {
        const inG =
          strokeCenterX(s) <= marginX + rowH * 0.35 &&
          strokeWidth(s) <= rowH * 1.1 &&
          strokeHeight(s) <= rowH * 1.1;
        if (inG) gutterCount++;
        else bodyStrokes.push(s);
      }

      const wordList = bodyStrokes.length ? bodyStrokes : rowStrokes;
      let words = wordList.length ? 1 : 0;
      const wordGap = Math.max(12, rowH * 0.35);
      let prevRight = wordList[0]?.bounds.right || 0;
      for (let i = 1; i < wordList.length; i++) {
        if (wordList[i].bounds.left - prevRight > wordGap) words++;
        if (wordList[i].bounds.right > prevRight) prevRight = wordList[i].bounds.right;
      }

      const hint = rowStrokes.find((s) => s.sampleHint)?.sampleHint || null;
      return {
        lineIndex: idx,
        strokes: rowStrokes,
        bounds,
        hasCheckbox: gutterCount >= 1,
        isChecked: gutterCount >= 2,
        estimatedWords: words,
        sampleHint: hint
      };
    });
  }

  // ---------------------------------------------------------------------------
  // Unified Trailing-Token Metadata Parser (T7 & T8) & Offline Glyph Helper
  // ---------------------------------------------------------------------------

  function parseInlineMetadata(raw) {
    let text = (raw || '').trim();
    let priority = 4;
    let due = '';

    // Extract LAST priority tag (p1..p4)
    const pMatches = [...text.matchAll(/\b[pP]([1-4])\b/g)];
    if (pMatches.length) {
      const lastP = pMatches[pMatches.length - 1];
      priority = parseInt(lastP[1], 10);
      text = (text.slice(0, lastP.index) + ' ' + text.slice(lastP.index + lastP[0].length)).trim();
    }

    // Extract LAST (trailing) due-date token across all 7 weekdays + today/tomorrow/tonight/next week
    const dueRe =
      /\b(next\s+week|today|tomorrow|tonight|monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|wed|thu|fri|sat|sun)\b/gi;
    const dMatches = [...text.matchAll(dueRe)];
    if (dMatches.length) {
      const lastD = dMatches[dMatches.length - 1];
      const rawDue = lastD[1].trim().toLowerCase().replace(/\s+/g, ' ');
      due = rawDue === 'next week' ? 'Next Week' : rawDue.charAt(0).toUpperCase() + rawDue.slice(1);
      const after = text.slice(lastD.index + lastD[0].length).trim();
      if (!after || /^[.,;:!·—-]+$/.test(after)) {
        text = text.slice(0, lastD.index).replace(/[\s·—-]+$/, '').trim();
      }
    }

    text = text.replace(/\s{2,}/g, ' ').trim();
    return {
      title: text || (raw || '').trim() || 'Ink task',
      due,
      priority
    };
  }

  // ---------------------------------------------------------------------------
  // V3 Privacy Mode & Personal Teaching Rules Bridge (window.SolOSArtifact)
  // ---------------------------------------------------------------------------

  function getArtifactApi() {
    if (typeof window !== 'undefined' && window.SolOSArtifact) return window.SolOSArtifact;
    if (typeof globalThis !== 'undefined' && globalThis.SolOSArtifact) return globalThis.SolOSArtifact;
    return null;
  }

  function getCurrentPrivacyMode() {
    const art = getArtifactApi();
    if (art && typeof art.getPrivacyMode === 'function') {
      try {
        return art.getPrivacyMode();
      } catch (_) {}
    }
    return 'local_strict';
  }

  function isCloudOcrAllowedByPrivacy() {
    const art = getArtifactApi();
    if (art && typeof art.isCloudAllowed === 'function') {
      try {
        return Boolean(art.isCloudAllowed());
      } catch (_) {}
    }
    return getCurrentPrivacyMode() === 'cloud_consent';
  }

  function getTodoistTeachingRules() {
    const art = getArtifactApi();
    if (art && art.TeachingRulesStore && typeof art.TeachingRulesStore.getTeachingRules === 'function') {
      try {
        return Array.from(art.TeachingRulesStore.getTeachingRules('todoist') || []);
      } catch (_) {}
    }
    try {
      const raw = localStorage.getItem(FALLBACK_RULES_STORAGE);
      const parsed = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed.filter((r) => !r.appId || r.appId === 'todoist' || r.appId === '*') : [];
    } catch (_) {
      return [];
    }
  }

  function addTodoistTeachingRule(ruleSpec) {
    const art = getArtifactApi();
    if (art && art.TeachingRulesStore && typeof art.TeachingRulesStore.addTeachingRule === 'function') {
      return art.TeachingRulesStore.addTeachingRule(Object.assign({ appId: 'todoist' }, ruleSpec));
    }
    const existing = getTodoistTeachingRules();
    const rule = Object.assign(
      {
        id: 'rule_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 5),
        appId: 'todoist',
        createdAtMs: Date.now()
      },
      ruleSpec
    );
    const filtered = existing.filter(
      (r) => !(r.kind === rule.kind && String(r.trigger || '').toLowerCase() === String(rule.trigger || '').toLowerCase())
    );
    filtered.unshift(rule);
    try {
      localStorage.setItem(FALLBACK_RULES_STORAGE, JSON.stringify(filtered));
    } catch (_) {}
    return rule;
  }

  function removeTodoistTeachingRule(id) {
    const art = getArtifactApi();
    if (art && art.TeachingRulesStore && typeof art.TeachingRulesStore.removeTeachingRule === 'function') {
      return art.TeachingRulesStore.removeTeachingRule(id);
    }
    const next = getTodoistTeachingRules().filter((r) => r.id !== id);
    try {
      localStorage.setItem(FALLBACK_RULES_STORAGE, JSON.stringify(next));
    } catch (_) {}
    return true;
  }

  function getDiagramAttachPreference() {
    const art = getArtifactApi();
    if (art && art.TeachingRulesStore && typeof art.TeachingRulesStore.getDiagramAttachPreference === 'function') {
      try {
        return art.TeachingRulesStore.getDiagramAttachPreference('todoist');
      } catch (_) {}
    }
    const pref = getTodoistTeachingRules().find((r) => r.kind === 'diagram_attach_pref');
    return pref ? pref.action : null;
  }

  function applyTeachingRulesToStagedTask(task) {
    const art = getArtifactApi();
    if (art && art.TeachingRulesStore && typeof art.TeachingRulesStore.applyTeachingRulesToTask === 'function') {
      try {
        return art.TeachingRulesStore.applyTeachingRulesToTask(task, 'todoist');
      } catch (_) {}
    }
    const rules = getTodoistTeachingRules();
    let title = String(task.title || '');
    let due = task.due || '';
    let priority = task.priority || 4;
    const appliedRuleIds = [];
    const appliedRuleLabels = [];
    for (const r of rules) {
      if ((r.kind === 'shorthand_expand' || r.kind === 'tag_expand' || r.kind === 'text_replace') && r.trigger) {
        const rx = new RegExp(r.trigger.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'gi');
        if (rx.test(title)) {
          title = title.replace(rx, r.action).replace(/\s{2,}/g, ' ').trim();
          appliedRuleIds.push(r.id);
          appliedRuleLabels.push(r.label || `${r.trigger} → ${r.action}`);
        }
      } else if (r.kind === 'due_override') {
        if (!r.trigger || r.trigger === '*' || title.toLowerCase().includes(r.trigger.toLowerCase())) {
          due = r.action;
          appliedRuleIds.push(r.id);
          appliedRuleLabels.push(r.label || `Due → ${r.action}`);
        }
      }
    }
    return Object.assign({}, task, { title, due, priority, appliedRuleIds, appliedRuleLabels });
  }

  function isRuleAlreadySaved(candidate) {
    if (!candidate) return true;
    const existing = getTodoistTeachingRules();
    return existing.some(
      (r) =>
        r.kind === candidate.kind &&
        String(r.trigger || '').toLowerCase() === String(candidate.trigger || '').toLowerCase() &&
        String(r.action || '').toLowerCase() === String(candidate.action || '').toLowerCase()
    );
  }

  /**
   * Detects a teachable `EditDelta -> teachingRules[]` candidate from a user's inline edit
   * (e.g. `[R]` -> `@Rachel`, `[W]` -> `#Work`, or adding a Friday due date for `@Rachel`).
   */
  function detectEditDeltaRule(origTask, editedTask) {
    if (!origTask || !editedTask) return null;
    const prevTitle = String(origTask.title || '').trim();
    const nextTitle = String(editedTask.title || '').trim();

    // 1. Bracket shorthand expansion: `[R]` -> `@Rachel` or `#tag` or capitalized phrase
    const bracketMatch = prevTitle.match(/(\[[A-Za-z0-9]{1,4}\])/);
    if (bracketMatch) {
      const token = bracketMatch[1];
      if (nextTitle && !nextTitle.toLowerCase().includes(token.toLowerCase())) {
        const mentionMatch = nextTitle.match(/(@[A-Za-z][A-Za-z0-9_-]{1,24}|#[A-Za-z][A-Za-z0-9_-]{1,24})/);
        let replacement = mentionMatch ? mentionMatch[1] : '';
        if (!replacement) {
          const prevWords = new Set(
            prevTitle
              .replace(token, '')
              .toLowerCase()
              .split(/\s+/)
              .filter(Boolean)
          );
          const addedWords = nextTitle.split(/\s+/).filter((w) => w && !prevWords.has(w.toLowerCase()));
          if (addedWords.length && addedWords.length <= 2) {
            replacement = addedWords.join(' ');
          }
        }
        if (replacement && replacement.length >= 2) {
          const cand = {
            appId: 'todoist',
            kind: 'shorthand_expand',
            trigger: token,
            action: replacement,
            label: `Always expand ${token} → ${replacement}`
          };
          if (!isRuleAlreadySaved(cand)) return cand;
        }
      }
    }

    // 2. Due-date override delta (e.g., user sets Friday due tag on a @Rachel / Rachel task)
    const prevDue = String(origTask.due || '').trim();
    const nextDue = String(editedTask.due || '').trim();
    if (nextDue && nextDue.toLowerCase() !== prevDue.toLowerCase()) {
      const mention = nextTitle.match(/(@[A-Za-z][A-Za-z0-9_-]{1,24}|\[[A-Za-z0-9]{1,4}\])/);
      const personMatch = nextTitle.match(/\b(Rachel|Alex|Sarah|David|Mom|Dad|Team|Design|Board)\b/i);
      const trigger = mention ? mention[1] : personMatch ? personMatch[1] : '';
      if (trigger) {
        const cand = {
          appId: 'todoist',
          kind: 'due_override',
          trigger,
          action: nextDue,
          label: `Always set ${trigger} due ${nextDue}`
        };
        if (!isRuleAlreadySaved(cand)) return cand;
      }
    }

    return null;
  }

  function detectDiagramReassignRule(att, nextTaskIndex, taskLines) {
    if (!att || nextTaskIndex < 0 || !Array.isArray(taskLines)) return null;
    const nextTask = taskLines.find((t) => t.lineIndex === nextTaskIndex);
    if (!nextTask) return null;
    const diagCy = (att.sourceBounds.top + att.sourceBounds.bottom) * 0.5;
    const taskCy = (nextTask.bounds.top + nextTask.bounds.bottom) * 0.5;
    const action = taskCy <= diagCy ? 'prefer_task_above' : 'prefer_task_below';
    const label = action === 'prefer_task_above' ? 'Always prefer task above' : 'Always prefer task below';
    const cand = {
      appId: 'todoist',
      kind: 'diagram_attach_pref',
      trigger: 'sketch_proximity',
      action,
      label
    };
    return isRuleAlreadySaved(cand) ? null : cand;
  }

  // ---------------------------------------------------------------------------
  // Wave 2 + V3 Notebook-Aware Spatial Proximity Matching (Max-Distance Cutoff <= 280px)
  // ---------------------------------------------------------------------------

  function findClosestTaskIndex(diagBounds, taskLines, customRowH, maxAttachDistancePx) {
    if (!diagBounds || !taskLines || !taskLines.length) return -1;
    const rowH = Math.max(24, customRowH || lineSpacingCss || 42);
    const maxDist =
      Number.isFinite(maxAttachDistancePx) && maxAttachDistancePx > 0
        ? maxAttachDistancePx
        : DEFAULT_MAX_ATTACH_DISTANCE_PX;
    const attachPref = getDiagramAttachPreference();

    // Check if diagram sits in the right margin overlapping >= 1 eligible task vertically (T6)
    let hasRightMarginOverlap = false;
    for (const task of taskLines) {
      if (rectEdgeDistance(diagBounds, task.bounds) > maxDist) continue;
      const inRightMargin = diagBounds.left >= task.bounds.right - rowH * 0.4;
      const overlapsBand = diagBounds.top <= task.bounds.bottom + 12 && diagBounds.bottom >= task.bounds.top - 12;
      if (inRightMargin && overlapsBand) {
        hasRightMarginOverlap = true;
        break;
      }
    }

    // Check if diagram is nestled vertically between an above task and a below task (T5)
    let hasAboveTask = false;
    let hasBelowTask = false;
    for (const task of taskLines) {
      if (task.bounds.bottom <= diagBounds.top + 8 && diagBounds.top - task.bounds.bottom <= rowH * 1.35) {
        hasAboveTask = true;
      }
      if (task.bounds.top >= diagBounds.bottom - 8 && task.bounds.top - diagBounds.bottom <= rowH * 1.35) {
        hasBelowTask = true;
      }
    }
    const sandwichedBetweenTasks = hasAboveTask && hasBelowTask && !hasRightMarginOverlap;

    let bestTaskIndex = -1;
    let bestScore = Infinity;

    for (const task of taskLines) {
      const edgeDist = rectEdgeDistance(diagBounds, task.bounds);
      // Astra Student #221 fix: never misattach a diagram beyond maxDist (<= 280px default)
      if (edgeDist > maxDist) continue;

      const inRightMargin = diagBounds.left >= task.bounds.right - rowH * 0.4;
      const overlapsBand = diagBounds.top <= task.bounds.bottom + 12 && diagBounds.bottom >= task.bounds.top - 12;
      const diagCy = (diagBounds.top + diagBounds.bottom) * 0.5;
      const taskCy = (task.bounds.top + task.bounds.bottom) * 0.5;

      let score;
      if (hasRightMarginOverlap && inRightMargin && overlapsBand) {
        const topAlign = Math.abs(diagBounds.top - task.bounds.top);
        const centerAlign = Math.abs(diagCy - taskCy);
        const dxGap = Math.max(0, diagBounds.left - task.bounds.right);
        score = 0.65 * topAlign + 0.35 * centerAlign + 0.14 * dxGap;
      } else {
        const dyCenter = diagCy - taskCy;
        let dxGap = 0;
        if (diagBounds.right < task.bounds.left) dxGap = task.bounds.left - diagBounds.right;
        else if (task.bounds.right < diagBounds.left) dxGap = diagBounds.left - task.bounds.right;

        score = edgeDist;
        if (sandwichedBetweenTasks) {
          const taskIsAbove = taskCy < diagCy;
          const indentedUnder = diagBounds.left >= task.bounds.left - rowH * 0.5;
          if (taskIsAbove && indentedUnder) score *= 0.68;
          else if (!taskIsAbove) score *= 1.35;
        } else if (dyCenter > 0) {
          score *= 0.85;
        }
        score += dxGap * 0.04 + Math.abs(dyCenter) * 0.02;
      }

      // Apply learned personal diagram-attachment preference from TeachingRulesStore
      if (attachPref === 'prefer_task_above') {
        if (taskCy <= diagCy) score *= 0.45;
        else score = score * 2.2 + rowH * 1.5;
      } else if (attachPref === 'prefer_task_below') {
        if (taskCy >= diagCy) score *= 0.45;
        else score = score * 2.2 + rowH * 1.5;
      }

      if (score < bestScore) {
        bestScore = score;
        bestTaskIndex = task.lineIndex;
      }
    }
    return bestTaskIndex;
  }

  function matchAndCropDiagrams(taskLines, diagrams, customRowH) {
    return (diagrams || []).map((diag) => {
      const override = manualDiagramAssignments[diag.id];
      let bestTaskIndex =
        typeof override === 'number' && override >= -1 && override < taskLines.length
          ? override
          : findClosestTaskIndex(diag.bounds, taskLines, customRowH);

      let bestEuclidean = 0;
      let connector = {
        fx: (diag.bounds.left + diag.bounds.right) * 0.5,
        fy: (diag.bounds.top + diag.bounds.bottom) * 0.5,
        tx: (diag.bounds.left + diag.bounds.right) * 0.5,
        ty: (diag.bounds.top + diag.bounds.bottom) * 0.5
      };

      const matchedTask = taskLines.find((t) => t.lineIndex === bestTaskIndex);
      if (matchedTask) {
        bestEuclidean = rectEdgeDistance(diag.bounds, matchedTask.bounds);
        connector = computeConnector(diag.bounds, matchedTask.bounds);
      }

      const crop = cropDiagramToPng(diag);
      return {
        diagramId: diag.id,
        diagramIndex: diag.diagramIndex,
        matchedTaskIndex: bestTaskIndex,
        distancePx: Math.round(bestEuclidean),
        connector,
        label: diag.label,
        sourceBounds: diag.bounds,
        dataUrl: crop.dataUrl,
        width: crop.width,
        height: crop.height
      };
    });
  }

  function rebindAttachmentToTask(att, newTaskIndex, taskLines) {
    att.matchedTaskIndex = newTaskIndex;
    manualDiagramAssignments[att.diagramId] = newTaskIndex;
    const task = (taskLines || []).find((t) => t.lineIndex === newTaskIndex);
    if (task) {
      att.distancePx = Math.round(rectEdgeDistance(att.sourceBounds, task.bounds));
      att.connector = computeConnector(att.sourceBounds, task.bounds);
    } else {
      att.distancePx = 0;
      const cx = (att.sourceBounds.left + att.sourceBounds.right) * 0.5;
      const cy = (att.sourceBounds.top + att.sourceBounds.bottom) * 0.5;
      att.connector = { fx: cx, fy: cy, tx: cx, ty: cy };
    }
  }

  function computeConnector(fromR, toR) {
    const clamp = (v, min, max) => Math.max(min, Math.min(max, v));
    const toCx = (toR.left + toR.right) * 0.5;
    const toCy = (toR.top + toR.bottom) * 0.5;
    let fx = clamp(toCx, fromR.left, fromR.right);
    let fy = clamp(toCy, fromR.top, fromR.bottom);
    const tx = clamp(fx, toR.left, toR.right);
    const ty = clamp(fy, toR.top, toR.bottom);
    fx = clamp(tx, fromR.left, fromR.right);
    fy = clamp(ty, fromR.top, fromR.bottom);
    return { fx, fy, tx, ty };
  }

  function cropDiagramToPng(diag) {
    const pad = 14;
    const b = diag.bounds;
    const w = Math.max(104, Math.ceil(b.right - b.left) + pad * 2);
    const h = Math.max(76, Math.ceil(b.bottom - b.top) + pad * 2);
    const scale = 2;

    const off = document.createElement('canvas');
    off.width = w * scale;
    off.height = h * scale;
    const c = off.getContext('2d');
    c.scale(scale, scale);

    c.fillStyle = '#FFFFFF';
    c.fillRect(0, 0, w, h);

    c.fillStyle = 'rgba(133, 133, 133, 0.28)';
    for (let gx = 16; gx < w - 4; gx += 16) {
      for (let gy = 16; gy < h - 4; gy += 16) {
        c.beginPath();
        c.arc(gx, gy, 0.85, 0, Math.PI * 2);
        c.fill();
      }
    }

    c.save();
    c.translate(-b.left + pad, -b.top + pad);
    for (const s of diag.strokes) {
      drawStroke(c, s);
    }
    c.restore();

    c.strokeStyle = '#D4D4D4';
    c.lineWidth = 1.5;
    c.strokeRect(0.75, 0.75, w - 1.5, h - 1.5);

    return {
      dataUrl: off.toDataURL('image/png'),
      width: w,
      height: h
    };
  }

  // Optional Browser Gemini Vision OCR (strictly gated by SolOSArtifact Privacy Mode!)
  async function refineWithGeminiVisionIfConfigured(taskLines, parsedTasks) {
    // Astra V3 Privacy Gate: NEVER transmit strokes to cloud in Local-First Strict mode!
    if (!isCloudOcrAllowedByPrivacy()) {
      return { blockedByPrivacy: true, status: 'Needs your action', reason: 'Local-First Strict mode active' };
    }

    let apiKey = '';
    try {
      apiKey = (localStorage.getItem(GEMINI_KEY_STORAGE) || '').trim();
    } catch (_) {
      return { skipped: true };
    }
    if (!apiKey || !taskLines.length || typeof fetch !== 'function') return { skipped: true };

    // Per-action Nutrition Consent check when Cloud AI mode is active
    const art = getArtifactApi();
    if (art && typeof art.requestCloudConsent === 'function') {
      const consent = await art.requestCloudConsent({
        actionLabel: 'Refine Handwritten Tasks via Gemini Vision OCR',
        destination: 'Gemini 2.0 Flash Vision',
        fieldsShared: [`${taskLines.length} masked task ink row(s) (diagrams excluded)`]
      });
      if (!consent || !consent.allowed) {
        setHint('Cloud OCR declined — using Sol:OS on-device ink staging');
        return { blockedByConsent: true, consent };
      }
    }

    // Render clean task-only PNG (diagrams masked out, [#N] margin anchors)
    const off = document.createElement('canvas');
    off.width = Math.max(420, canvasWidth);
    off.height = Math.max(280, canvasHeight);
    const c = off.getContext('2d');
    c.fillStyle = '#FFFFFF';
    c.fillRect(0, 0, off.width, off.height);
    c.fillStyle = '#1A1A1A';
    c.font = 'bold 12px monospace';
    for (const line of taskLines) {
      const cy = (line.bounds.top + line.bounds.bottom) * 0.5;
      c.fillText(`[#${line.lineIndex + 1}]`, 4, cy + 4);
      for (const s of line.strokes) drawStroke(c, s);
    }
    const b64 = off.toDataURL('image/png').split(',')[1];
    if (!b64) return;

    setHint('Refining handwritten tasks with Gemini Vision OCR...');
    try {
      const resp = await fetch(
        'https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent',
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'x-goog-api-key': apiKey
          },
          body: JSON.stringify({
            contents: [
              {
                parts: [
                  {
                    text: `Transcribe the handwritten checklist lines anchored by [#1]..[#${taskLines.length}]. Diagrams are masked out. Return STRICT JSON array: [{"lineIndex":1,"title":"...","due":"","priority":4,"completed":false}]`
                  },
                  { inline_data: { mime_type: 'image/png', data: b64 } }
                ]
              }
            ]
          })
        }
      );
      if (!resp.ok) return;
      const json = await resp.json();
      const rawText = json?.candidates?.[0]?.content?.parts?.[0]?.text || '';
      const sIdx = rawText.indexOf('[');
      const eIdx = rawText.lastIndexOf(']');
      if (sIdx < 0 || eIdx <= sIdx) return;
      const arr = JSON.parse(rawText.slice(sIdx, eIdx + 1));
      if (!Array.isArray(arr) || !analysisState) return;

      for (const item of arr) {
        const idx = (Number(item.lineIndex) || 1) - 1;
        const target = parsedTasks.find((t) => t.lineIndex === idx);
        if (target && item.title) {
          const meta = parseInlineMetadata(String(item.title));
          target.title = meta.title;
          target.due = item.due || meta.due || target.due;
          target.priority = Number(item.priority) || meta.priority || target.priority;
          target.isPlaceholder = false;
        }
      }
      analysisState.ocrSource = 'Gemini Vision OCR';
      renderPreviewPanel();
      setHint('Gemini Vision OCR refined handwritten task titles');
    } catch (_) {
      // Clean offline fallback already displayed
    }
  }

  // ---------------------------------------------------------------------------
  // Sacred Ink SlipRoll Persistence (localStorage Active Draft + 20-Slip History)
  // ---------------------------------------------------------------------------

  function readSlipRollStore() {
    try {
      const raw = localStorage.getItem(SLIP_ROLL_KEY);
      if (!raw) return { activeDraft: null, history: [] };
      const parsed = JSON.parse(raw);
      return {
        activeDraft: parsed.activeDraft || null,
        history: Array.isArray(parsed.history) ? parsed.history : []
      };
    } catch (_) {
      return { activeDraft: null, history: [] };
    }
  }

  function writeSlipRollStore(storeObj) {
    try {
      localStorage.setItem(SLIP_ROLL_KEY, JSON.stringify(storeObj));
    } catch (_) {
      // Ignore quota / private browsing errors
    }
  }

  function serializeStrokes(list) {
    return (list || []).map((s) => ({
      id: s.id,
      toolType: s.toolType,
      baseWidth: s.baseWidth,
      color: s.color,
      manualTag: s.manualTag || null,
      sampleHint: s.sampleHint || null,
      points: s.points.map((pt) => [
        Math.round(pt.x * 10) / 10,
        Math.round(pt.y * 10) / 10,
        Math.round(pt.p * 100) / 100
      ])
    }));
  }

  function deserializeStrokes(arr) {
    if (!Array.isArray(arr)) return [];
    const out = [];
    for (const raw of arr) {
      if (!raw || !Array.isArray(raw.points) || !raw.points.length) continue;
      const st = createStroke(raw);
      for (let i = 0; i < raw.points.length; i++) {
        const pt = raw.points[i];
        if (Array.isArray(pt)) addPoint(st, pt[0], pt[1], pt[2], i * 8);
        else if (pt && typeof pt.x === 'number') addPoint(st, pt.x, pt.y, pt.p, pt.t || i * 8);
      }
      if (st.points.length) out.push(st);
    }
    return out;
  }

  function saveActiveSlipDraft() {
    const store = readSlipRollStore();
    if (!strokes.length) {
      store.activeDraft = null;
    } else {
      store.activeDraft = {
        savedAtMs: Date.now(),
        strokes: serializeStrokes(strokes),
        diagramAssignments: Object.assign({}, manualDiagramAssignments)
      };
    }
    writeSlipRollStore(store);
  }

  function archiveSlipToHistory(strokeList, label) {
    if (!strokeList || !strokeList.length) return;
    const store = readSlipRollStore();
    const entry = {
      savedAtMs: Date.now(),
      label: label || 'Ink slip',
      strokes: serializeStrokes(strokeList)
    };
    store.history = [entry, ...store.history].slice(0, MAX_HISTORY_SLIPS);
    writeSlipRollStore(store);
  }

  function restoreActiveSlipDraft() {
    const store = readSlipRollStore();
    if (!store.activeDraft || !Array.isArray(store.activeDraft.strokes) || !store.activeDraft.strokes.length) {
      return 0;
    }
    strokes = deserializeStrokes(store.activeDraft.strokes);
    manualDiagramAssignments = Object.assign({}, store.activeDraft.diagramAssignments || {});
    return strokes.length;
  }

  function restoreMostRecentHistorySlip() {
    const store = readSlipRollStore();
    if (!store.history.length) {
      setHint('No archived ink slips yet');
      return;
    }
    const latest = store.history[0];
    strokes = deserializeStrokes(latest.strokes);
    manualDiagramAssignments = {};
    saveActiveSlipDraft();
    updateEmptyGhostVisibility();
    ensureVirtualCanvasHeight();
    runSegmentationAndPreview({ openPreview: true });
    setHint(`Restored archived slip: ${latest.label} (${strokes.length} strokes)`);
  }

  function updateRecentSlipsChip() {
    if (!modalEl) return;
    const btn = modalEl.querySelector('[data-action="recent-slips"]');
    if (!btn) return;
    const count = readSlipRollStore().history.length;
    btn.textContent = count > 0 ? `Recent (${count})` : 'Recent Slips';
  }

  // ---------------------------------------------------------------------------
  // Canvas Rendering (LivePaper 60-120Hz · Calibrated Sol:OS Grayscale Fills)
  // ---------------------------------------------------------------------------

  function drawStroke(targetCtx, s) {
    const pts = s.points;
    if (!pts.length) return;
    targetCtx.strokeStyle = s.color || INK_COLOR;
    targetCtx.fillStyle = s.color || INK_COLOR;
    targetCtx.lineCap = 'round';
    targetCtx.lineJoin = 'round';

    if (pts.length === 1) {
      targetCtx.beginPath();
      targetCtx.arc(pts[0].x, pts[0].y, Math.max(1.1, s.baseWidth * (0.5 + 0.7 * pts[0].p) * 0.5), 0, Math.PI * 2);
      targetCtx.fill();
      return;
    }

    for (let i = 1; i < pts.length; i++) {
      const prev = pts[i - 1];
      const curr = pts[i];
      const avgP = (prev.p + curr.p) * 0.5;
      targetCtx.lineWidth = Math.max(1.0, s.baseWidth * (0.45 + 0.95 * avgP));
      targetCtx.beginPath();
      targetCtx.moveTo(prev.x, prev.y);
      if (i + 1 < pts.length) {
        const next = pts[i + 1];
        targetCtx.quadraticCurveTo(curr.x, curr.y, (curr.x + next.x) * 0.5, (curr.y + next.y) * 0.5);
      } else {
        targetCtx.lineTo(curr.x, curr.y);
      }
      targetCtx.stroke();
    }
  }

  function redrawCanvas() {
    if (!ctx || !canvasEl) return;
    ctx.save();
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    // Paper-white notebook ground
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, canvasWidth, canvasHeight);

    // Vertical checkbox margin line
    ctx.strokeStyle = '#CCCCCC';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(CHECKBOX_MARGIN_CSS, 0);
    ctx.lineTo(CHECKBOX_MARGIN_CSS, canvasHeight);
    ctx.stroke();

    // Horizontal ruled lines + subtle checkbox guides
    const boxSize = 14;
    for (let y = lineSpacingCss; y < canvasHeight - 8; y += lineSpacingCss) {
      ctx.strokeStyle = '#D4D4D4';
      ctx.lineWidth = 1;
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(canvasWidth, y);
      ctx.stroke();

      const bx = (CHECKBOX_MARGIN_CSS - boxSize) * 0.5;
      const by = y - lineSpacingCss * 0.5 - boxSize * 0.5;
      ctx.strokeStyle = '#CCCCCC';
      ctx.lineWidth = 1.1;
      roundRectPath(ctx, bx, by, boxSize, boxSize, 2.5);
      ctx.stroke();
    }

    // Calibrated Sol:OS Grayscale tonal washes underneath ink strokes
    if (analysisState) {
      drawAnalysisBackgroundWashes(ctx, analysisState);
    }

    // Ink strokes
    for (const s of strokes) {
      drawStroke(ctx, s);
    }

    // Bounding borders, L-crop ticks, directional tether arrows & tappable pills
    if (analysisState) {
      drawAnalysisOverlay(ctx, analysisState);
    } else {
      canvasHitTags = [];
    }

    ctx.restore();
  }

  function drawAnalysisBackgroundWashes(c, state) {
    const pad = 5;
    for (const t of state.taskLines) {
      const rx = t.bounds.left - pad;
      const ry = t.bounds.top - pad;
      const rw = Math.max(24, t.bounds.right - t.bounds.left + pad * 2);
      const rh = Math.max(18, t.bounds.bottom - t.bounds.top + pad * 2);
      c.save();
      c.fillStyle = 'rgba(26, 26, 26, 0.038)';
      roundRectPath(c, rx, ry, rw, rh, 6);
      c.fill();
      c.fillStyle = '#1A1A1A';
      c.fillRect(rx, ry + 2, 3, Math.max(6, rh - 4));
      c.restore();
    }

    for (const att of state.attachments) {
      const rx = att.sourceBounds.left - pad;
      const ry = att.sourceBounds.top - pad;
      const rw = Math.max(36, att.sourceBounds.right - att.sourceBounds.left + pad * 2);
      const rh = Math.max(28, att.sourceBounds.bottom - att.sourceBounds.top + pad * 2);
      c.save();
      c.fillStyle = 'rgba(157, 157, 158, 0.14)'; // Calibrated Sol:OS brand-gray wash
      roundRectPath(c, rx, ry, rw, rh, 8);
      c.fill();
      c.restore();
    }
  }

  function drawAnalysisOverlay(c, state) {
    canvasHitTags = [];
    const pad = 5;
    const tick = 9;

    for (const t of state.taskLines) {
      const rx = t.bounds.left - pad;
      const ry = t.bounds.top - pad;
      const rw = Math.max(24, t.bounds.right - t.bounds.left + pad * 2);
      const rh = Math.max(18, t.bounds.bottom - t.bounds.top + pad * 2);
      c.save();
      c.strokeStyle = '#1A1A1A';
      c.lineWidth = 1.3;
      c.setLineDash([5, 3]);
      roundRectPath(c, rx, ry, rw, rh, 6);
      c.stroke();
      c.restore();
      const hit = drawCanvasTag(c, `TASK #${t.lineIndex + 1} ⇄`, rx, ry - 3, '#1A1A1A');
      canvasHitTags.push(Object.assign(hit, { isDiagram: false, index: t.lineIndex }));
    }

    for (const att of state.attachments) {
      const rx = att.sourceBounds.left - pad;
      const ry = att.sourceBounds.top - pad;
      const rw = Math.max(36, att.sourceBounds.right - att.sourceBounds.left + pad * 2);
      const rh = Math.max(28, att.sourceBounds.bottom - att.sourceBounds.top + pad * 2);

      c.save();
      c.strokeStyle = '#535353';
      c.lineWidth = 1.5;
      roundRectPath(c, rx, ry, rw, rh, 8);
      c.stroke();

      // Architectural L-shaped crop corner ticks
      c.strokeStyle = '#1A1A1A';
      c.lineWidth = 2.2;
      c.lineCap = 'square';
      c.beginPath();
      c.moveTo(rx, ry + tick); c.lineTo(rx, ry); c.lineTo(rx + tick, ry);
      c.moveTo(rx + rw - tick, ry); c.lineTo(rx + rw, ry); c.lineTo(rx + rw, ry + tick);
      c.moveTo(rx, ry + rh - tick); c.lineTo(rx, ry + rh); c.lineTo(rx + tick, ry + rh);
      c.moveTo(rx + rw - tick, ry + rh); c.lineTo(rx + rw, ry + rh); c.lineTo(rx + rw, ry + rh - tick);
      c.stroke();
      c.restore();

      const tag =
        att.matchedTaskIndex >= 0
          ? `DIAGRAM → #${att.matchedTaskIndex + 1} (${att.distancePx}px) ▾`
          : 'UNATTACHED · TAP TO ASSIGN ▾';
      const hit = drawCanvasTag(c, tag, rx, ry - 4, '#535353');
      canvasHitTags.push(Object.assign(hit, { isDiagram: true, index: att.diagramIndex }));

      if (att.matchedTaskIndex >= 0) {
        const { fx, fy, tx, ty } = att.connector;
        c.save();
        c.strokeStyle = '#1A1A1A';
        c.lineWidth = 1.65;
        c.setLineDash([4, 3]);
        c.beginPath();
        c.moveTo(fx, fy);
        c.lineTo(tx, ty);
        c.stroke();
        c.setLineDash([]);

        c.fillStyle = '#1A1A1A';
        c.beginPath();
        c.arc(fx, fy, 3.2, 0, Math.PI * 2);
        c.fill();

        const angle = Math.atan2(ty - fy, tx - fx);
        const headLen = 7.5;
        c.beginPath();
        c.moveTo(tx, ty);
        c.lineTo(tx - headLen * Math.cos(angle - 0.45), ty - headLen * Math.sin(angle - 0.45));
        c.lineTo(tx - headLen * Math.cos(angle + 0.45), ty - headLen * Math.sin(angle + 0.45));
        c.closePath();
        c.fill();
        c.restore();
      }
    }
  }

  function drawCanvasTag(c, text, x, bottomY, bg) {
    c.save();
    c.font = '600 9.5px "ABC ROM Mono", ui-monospace, monospace';
    const tw = c.measureText(text).width;
    const th = 15;
    const ty = Math.max(3, bottomY - th);
    const tx = Math.max(3, Math.min(canvasWidth - tw - 12, x));
    c.fillStyle = bg;
    roundRectPath(c, tx, ty, tw + 10, th, 4);
    c.fill();
    c.fillStyle = '#FFFFFF';
    c.textBaseline = 'middle';
    c.fillText(text, tx + 5, ty + th * 0.5 + 0.5);
    c.restore();
    return { x: tx, y: ty, w: tw + 10, h: th };
  }

  function roundRectPath(c, x, y, w, h, r) {
    const rad = Math.min(r, w * 0.5, h * 0.5);
    c.beginPath();
    c.moveTo(x + rad, y);
    c.arcTo(x + w, y, x + w, y + h, rad);
    c.arcTo(x + w, y + h, x, y + h, rad);
    c.arcTo(x, y + h, x, y, rad);
    c.arcTo(x, y, x + w, y, rad);
    c.closePath();
  }

  // ---------------------------------------------------------------------------
  // Built-In Realistic Handwritten Sample Notes + Diagrams (Untagged — Honest Classifier!)
  // ---------------------------------------------------------------------------

  const GLYPHS = {
    A: [[[0,1],[0.5,0],[1,1]], [[0.2,0.65],[0.8,0.65]]],
    B: [[[0,0],[0,1]], [[0,0],[0.7,0.12],[0.75,0.42],[0,0.5],[0.8,0.62],[0.75,0.95],[0,1]]],
    C: [[[0.85,0.18],[0.45,0.02],[0.08,0.3],[0.08,0.75],[0.45,0.98],[0.88,0.82]]],
    D: [[[0,0],[0,1]], [[0,0],[0.65,0.08],[0.9,0.5],[0.65,0.92],[0,1]]],
    E: [[[0.8,0.05],[0.05,0.05],[0.05,0.95],[0.85,0.95]], [[0.05,0.5],[0.68,0.5]]],
    F: [[[0.8,0.05],[0.05,0.05],[0.05,0.95]], [[0.05,0.5],[0.65,0.5]]],
    G: [[[0.85,0.2],[0.45,0.02],[0.08,0.35],[0.12,0.82],[0.55,0.98],[0.88,0.78],[0.88,0.52],[0.5,0.52]]],
    H: [[[0.05,0],[0.05,1]], [[0.85,0],[0.85,1]], [[0.05,0.5],[0.85,0.5]]],
    I: [[[0.45,0.05],[0.45,0.95]]],
    K: [[[0.08,0],[0.08,1]], [[0.82,0.05],[0.1,0.52],[0.85,0.98]]],
    L: [[[0.1,0.02],[0.1,0.95],[0.82,0.95]]],
    M: [[[0.05,1],[0.05,0.05],[0.5,0.58],[0.92,0.05],[0.92,1]]],
    N: [[[0.08,1],[0.08,0.05],[0.85,0.95],[0.85,0.05]]],
    O: [[[0.48,0.04],[0.1,0.28],[0.1,0.74],[0.48,0.96],[0.88,0.74],[0.88,0.28],[0.48,0.04]]],
    P: [[[0.08,1],[0.08,0.04],[0.72,0.08],[0.82,0.32],[0.68,0.54],[0.08,0.54]]],
    Q: [[[0.48,0.04],[0.1,0.3],[0.1,0.74],[0.48,0.96],[0.88,0.74],[0.88,0.28],[0.48,0.04]], [[0.58,0.7],[0.95,1.02]]],
    R: [[[0.08,1],[0.08,0.04],[0.7,0.08],[0.78,0.32],[0.62,0.52],[0.08,0.52]], [[0.45,0.52],[0.88,0.98]]],
    S: [[[0.82,0.16],[0.48,0.02],[0.12,0.2],[0.2,0.46],[0.76,0.58],[0.82,0.82],[0.45,0.98],[0.08,0.84]]],
    T: [[[0.05,0.06],[0.92,0.06]], [[0.48,0.06],[0.48,0.96]]],
    U: [[[0.1,0.05],[0.1,0.75],[0.45,0.96],[0.85,0.75],[0.85,0.05]]],
    V: [[[0.06,0.05],[0.48,0.96],[0.9,0.05]]],
    W: [[[0.04,0.05],[0.25,0.96],[0.5,0.42],[0.74,0.96],[0.94,0.05]]],
    Y: [[[0.08,0.05],[0.48,0.5],[0.88,0.05]], [[0.48,0.5],[0.48,0.96]]],
    '1': [[[0.3,0.2],[0.5,0.05],[0.5,0.96]]],
    '2': [[[0.12,0.24],[0.48,0.04],[0.82,0.22],[0.72,0.52],[0.1,0.95],[0.86,0.95]]],
    '3': [[[0.14,0.16],[0.52,0.04],[0.82,0.24],[0.48,0.48],[0.84,0.72],[0.5,0.96],[0.14,0.86]]],
    '4': [[[0.72,0.96],[0.72,0.06],[0.12,0.65],[0.88,0.65]]],
    '6': [[[0.76,0.12],[0.36,0.06],[0.12,0.46],[0.18,0.88],[0.55,0.96],[0.84,0.74],[0.72,0.48],[0.18,0.52]]],
    '+': [[[0.5,0.2],[0.5,0.82]], [[0.18,0.52],[0.82,0.52]]],
    '-': [[[0.18,0.52],[0.82,0.52]]],
    '[': [[[0.72,0.05],[0.26,0.05],[0.26,0.95],[0.72,0.95]]],
    ']': [[[0.28,0.05],[0.74,0.05],[0.74,0.95],[0.28,0.95]]]
  };

  function addHandwrittenText(text, startX, baselineY, charH, hint) {
    const upper = text.toUpperCase();
    const charW = charH * 0.62;
    const gap = charH * 0.24;
    let x = startX;
    let jitterSeed = text.length * 7;

    for (let idx = 0; idx < upper.length; idx++) {
      const ch = upper[idx];
      if (ch === ' ') {
        x += charW * 0.72;
        continue;
      }
      const def = GLYPHS[ch];
      const topY = baselineY - charH;
      if (def) {
        for (const poly of def) {
          // manualTag: null so our sample notes pass through the REAL auto-classifier!
          const st = createStroke({ baseWidth: 1.9, manualTag: null, sampleHint: hint });
          for (let pIdx = 0; pIdx < poly.length; pIdx++) {
            const [nx, ny] = poly[pIdx];
            jitterSeed = (jitterSeed * 31 + 17) % 997;
            const jx = ((jitterSeed % 7) - 3) * 0.22;
            const jy = (((jitterSeed >> 2) % 7) - 3) * 0.22;
            addPoint(st, x + nx * charW + jx, topY + ny * charH + jy, 0.56 + (pIdx % 3) * 0.08, pIdx * 8);
          }
          strokes.push(st);
        }
      } else {
        const st = createStroke({ baseWidth: 1.8, manualTag: null, sampleHint: hint });
        addPoint(st, x + charW * 0.2, baselineY - charH * 0.3, 0.55, 0);
        addPoint(st, x + charW * 0.75, baselineY - charH * 0.3, 0.55, 8);
        strokes.push(st);
      }
      x += charW + gap;
    }
  }

  function addSampleCheckbox(centerY, checked, hint) {
    const cx = CHECKBOX_MARGIN_CSS * 0.5;
    const s = 12;
    const box = createStroke({ baseWidth: 1.9, manualTag: null, sampleHint: hint });
    addLineSeg(box, cx - s / 2, centerY - s / 2, cx + s / 2, centerY - s / 2, 0.55);
    addLineSeg(box, cx + s / 2, centerY - s / 2, cx + s / 2, centerY + s / 2, 0.6);
    addLineSeg(box, cx + s / 2, centerY + s / 2, cx - s / 2, centerY + s / 2, 0.55);
    addLineSeg(box, cx - s / 2, centerY + s / 2, cx - s / 2, centerY - s / 2, 0.55);
    strokes.push(box);

    if (checked) {
      const ck = createStroke({ baseWidth: 2.3, manualTag: null, sampleHint: hint });
      addLineSeg(ck, cx - 5, centerY, cx - 1, centerY + 5, 0.75);
      addLineSeg(ck, cx - 1, centerY + 5, cx + 7, centerY - 6, 0.8);
      strokes.push(ck);
    }
  }

  function addLineSeg(st, x1, y1, x2, y2, pressure) {
    const steps = 6;
    for (let i = 0; i <= steps; i++) {
      const t = i / steps;
      addPoint(st, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, pressure, i * 6);
    }
  }

  function addCircleDiagramStroke(cx, cy, r, hint) {
    const st = createStroke({ baseWidth: 2.0, sampleHint: hint });
    for (let i = 0; i <= 16; i++) {
      const a = (Math.PI * 2 * i) / 16;
      addPoint(st, cx + Math.cos(a) * r, cy + Math.sin(a) * r, 0.68, i * 6);
    }
    strokes.push(st);
  }

  function addDeskLampBracketDiagram(x, y, w, h, hint) {
    const arm = w * 0.34;
    const body = createStroke({ baseWidth: 2.2, sampleHint: hint });
    addLineSeg(body, x, y, x + arm, y, 0.75);
    addLineSeg(body, x + arm, y, x + arm, y + h - arm, 0.75);
    addLineSeg(body, x + arm, y + h - arm, x + w, y + h - arm, 0.75);
    addLineSeg(body, x + w, y + h - arm, x + w, y + h, 0.75);
    addLineSeg(body, x + w, y + h, x, y + h, 0.75);
    addLineSeg(body, x, y + h, x, y, 0.75);
    strokes.push(body);

    const rib = createStroke({ baseWidth: 1.7, sampleHint: hint });
    addLineSeg(rib, x + arm, y + h * 0.42, x + arm + w * 0.24, y + h - arm, 0.55);
    strokes.push(rib);

    addCircleDiagramStroke(x + arm * 0.5, y + h * 0.26, 4.5, hint);
    addCircleDiagramStroke(x + w * 0.76, y + h - arm * 0.5, 4.5, hint);

    const dim = createStroke({ baseWidth: 1.4, sampleHint: hint });
    addLineSeg(dim, x + arm + 8, y + 12, x + w, y + 12, 0.48);
    addLineSeg(dim, x + w - 5, y + 8, x + w, y + 12, 0.48);
    addLineSeg(dim, x + w - 5, y + 16, x + w, y + 12, 0.48);
    strokes.push(dim);
  }

  function addSprintFlowchartDiagram(x, y, w, h, hint) {
    const boxW = w * 0.27;
    const boxH = h * 0.62;
    const cy = y + h * 0.5;
    const gap = (w - boxW * 3) / 2;

    for (let i = 0; i < 3; i++) {
      const bx = x + i * (boxW + gap);
      const by = cy - boxH * 0.5;
      const box = createStroke({ baseWidth: 2.1, sampleHint: hint });
      addLineSeg(box, bx, by, bx + boxW, by, 0.7);
      addLineSeg(box, bx + boxW, by, bx + boxW, by + boxH, 0.7);
      addLineSeg(box, bx + boxW, by + boxH, bx, by + boxH, 0.7);
      addLineSeg(box, bx, by + boxH, bx, by, 0.7);
      strokes.push(box);

      const inner = createStroke({ baseWidth: 1.5, sampleHint: hint });
      addLineSeg(inner, bx + 8, cy, bx + boxW - 8, cy, 0.52);
      strokes.push(inner);

      if (i < 2) {
        const ax1 = bx + boxW + 4;
        const ax2 = bx + boxW + gap - 4;
        const arrow = createStroke({ baseWidth: 1.8, sampleHint: hint });
        addLineSeg(arrow, ax1, cy, ax2, cy, 0.65);
        addLineSeg(arrow, ax2 - 6, cy - 5, ax2, cy, 0.65);
        addLineSeg(arrow, ax2 - 6, cy + 5, ax2, cy, 0.65);
        strokes.push(arrow);
      }
    }
  }

  function addSplitQuickSettingsDiagram(x, y, w, h, hint) {
    const outer = createStroke({ baseWidth: 2.1, sampleHint: hint });
    addLineSeg(outer, x, y, x + w, y, 0.75);
    addLineSeg(outer, x + w, y, x + w, y + h, 0.75);
    addLineSeg(outer, x + w, y + h, x, y + h, 0.75);
    addLineSeg(outer, x, y + h, x, y, 0.75);
    strokes.push(outer);

    const div = createStroke({ baseWidth: 1.8, sampleHint: hint });
    addLineSeg(div, x + w * 0.5, y + 6, x + w * 0.5, y + h - 6, 0.7);
    strokes.push(div);

    const tw = (w * 0.41) / 2;
    const th = (h * 0.72) / 3;
    for (let side = 0; side < 2; side++) {
      const sx = x + 9 + side * (w * 0.5);
      for (let r = 0; r < 3; r++) {
        for (let c = 0; c < 2; c++) {
          const tx = sx + c * (tw + 4);
          const ty = y + 10 + r * (th + 4);
          const tile = createStroke({ baseWidth: 1.5, sampleHint: hint });
          addLineSeg(tile, tx, ty, tx + tw - 2, ty, 0.55);
          addLineSeg(tile, tx + tw - 2, ty, tx + tw - 2, ty + th - 2, 0.55);
          addLineSeg(tile, tx + tw - 2, ty + th - 2, tx, ty + th - 2, 0.55);
          addLineSeg(tile, tx, ty + th - 2, tx, ty, 0.55);
          strokes.push(tile);
        }
      }
    }
  }

  function addStylusAngleDiagram(x, y, w, h, hint) {
    const surface = createStroke({ baseWidth: 2.0, sampleHint: hint });
    addLineSeg(surface, x, y + h - 8, x + w, y + h - 8, 0.7);
    strokes.push(surface);

    const pen = createStroke({ baseWidth: 2.2, sampleHint: hint });
    addLineSeg(pen, x + w * 0.32, y + h - 10, x + w * 0.76, y + 8, 0.75);
    addLineSeg(pen, x + w * 0.76, y + 8, x + w * 0.86, y + 16, 0.75);
    addLineSeg(pen, x + w * 0.86, y + 16, x + w * 0.42, y + h - 10, 0.75);
    addLineSeg(pen, x + w * 0.42, y + h - 10, x + w * 0.32, y + h - 10, 0.75);
    strokes.push(pen);

    addCircleDiagramStroke(x + w * 0.34, y + h - 12, 11, hint);
  }

  function loadSampleNote(variant) {
    strokes = [];
    manualDiagramAssignments = {};
    analysisState = null;

    const step = lineSpacingCss;
    const leftX = CHECKBOX_MARGIN_CSS + 12;
    const usableW = Math.max(360, canvasWidth);

    if (variant === 1) {
      const t1 = 'Order brass desk lamp bracket today p1';
      addSampleCheckbox(step * 0.5, false, t1);
      addHandwrittenText('ORDER LAMP BRACKET P1', leftX, step * 0.76, 15, t1);

      const d1W = Math.min(118, usableW * 0.28);
      const d1X = Math.max(leftX + 185, usableW - d1W - 18);
      addDeskLampBracketDiagram(d1X, step * 0.26, d1W, 74, 'Desk lamp L-bracket (45x30mm)');

      const t2 = 'Review weekly sprint flow tomorrow p2';
      addSampleCheckbox(step * 2.5, false, t2);
      addHandwrittenText('WEEKLY SPRINT FLOW P2', leftX, step * 2.76, 15, t2);

      addSprintFlowchartDiagram(
        leftX + 8,
        step * 3.04,
        Math.min(272, usableW - leftX - 36),
        Math.min(66, step * 1.58),
        'Weekly sprint flowchart (Plan -> Build -> Ship)'
      );

      const t3 = '[R] Send coaching recap notes';
      addSampleCheckbox(step * 5.5, true, t3);
      addHandwrittenText('[R] COACHING RECAP', leftX, step * 5.76, 15, t3);
    } else {
      const t1 = 'Test DC1 Wacom EMR palm rejection today p1';
      addSampleCheckbox(step * 0.5, false, t1);
      addHandwrittenText('TEST EMR PALM REJECT P1', leftX, step * 0.76, 14, t1);

      const d1W = Math.min(112, usableW * 0.26);
      const d1X = Math.max(leftX + 195, usableW - d1W - 18);
      addStylusAngleDiagram(d1X, step * 0.24, d1W, 66, 'Wacom EMR nib hover field');

      const t2 = 'Finalize 6+6 split Quick Settings layout p2';
      addSampleCheckbox(step * 2.5, false, t2);
      addHandwrittenText('SPLIT 6+6 QS LAYOUT P2', leftX, step * 2.76, 14, t2);

      addSplitQuickSettingsDiagram(
        leftX + 14,
        step * 3.02,
        Math.min(220, usableW - leftX - 48),
        Math.min(78, step * 1.85),
        'Sol:OS 6+6 split QS wireframe'
      );

      const t3 = 'Ship signed APK build tomorrow';
      addSampleCheckbox(step * 5.5, false, t3);
      addHandwrittenText('SHIP SIGNED APK', leftX, step * 5.76, 14, t3);
    }

    updateEmptyGhostVisibility();
    ensureVirtualCanvasHeight();
    saveActiveSlipDraft();
    runSegmentationAndPreview({ openPreview: true });
  }

  // ---------------------------------------------------------------------------
  // Segmentation, Interactive Staging Preview, Re-Assign & Todoist Dispatch
  // ---------------------------------------------------------------------------

  function runSegmentationAndPreview(opts) {
    const openPreview = !opts || opts.openPreview !== false;
    const focusFirstFreehand = Boolean(opts && opts.focusFirstFreehand);

    if (!strokes.length) {
      setHint('Write tasks on the lines or click a Sample Ink Note button first.');
      return false;
    }

    // Preserve any user-edited task titles across re-runs by lineIndex
    const priorByLine = new Map();
    if (analysisState && analysisState.parsedTasks) {
      for (const pt of analysisState.parsedTasks) {
        if (!pt.isPlaceholder) priorByLine.set(pt.lineIndex, pt);
      }
    }

    const { taskLines, diagrams } = classifyStrokes(strokes, lineSpacingCss, CHECKBOX_MARGIN_CSS);
    const parsedTasks = taskLines.map((line) => {
      const prior = priorByLine.get(line.lineIndex);
      if (prior && !line.sampleHint) {
        return Object.assign({}, prior, { completed: line.isChecked });
      }
      const isPlaceholder = !line.sampleHint;
      const raw =
        line.sampleHint ||
        `Ink task #${line.lineIndex + 1} (${Math.max(1, line.estimatedWords)} ${
          line.estimatedWords === 1 ? 'word' : 'words'
        })`;
      const meta = parseInlineMetadata(raw);
      const baseTask = {
        lineIndex: line.lineIndex,
        title: meta.title,
        due: meta.due,
        priority: meta.priority,
        completed: line.isChecked,
        isPlaceholder
      };
      const ruledTask = applyTeachingRulesToStagedTask(baseTask);
      ruledTask._origTitle = ruledTask.title;
      ruledTask._origDue = ruledTask.due || '';
      return ruledTask;
    });

    const attachments = matchAndCropDiagrams(taskLines, diagrams, lineSpacingCss);

    if (!parsedTasks.length && attachments.length) {
      parsedTasks.push({
        lineIndex: 0,
        title: 'Ink diagram note',
        due: '',
        priority: 4,
        completed: false,
        isPlaceholder: true
      });
      for (const att of attachments) {
        att.matchedTaskIndex = 0;
      }
    }

    analysisState = {
      taskLines,
      diagrams,
      parsedTasks,
      attachments,
      isStaged: openPreview,
      ocrSource: 'Sol:OS Local Ink OCR'
    };

    ensureVirtualCanvasHeight();
    redrawCanvas();

    if (openPreview) {
      renderPreviewPanel();
      if (focusFirstFreehand && parsedTasks.some((t) => t.isPlaceholder) && modalEl) {
        const firstInput = modalEl.querySelector('.ink-task-input');
        if (firstInput) {
          firstInput.focus();
        }
      }
      // Optional cloud OCR refinement if user entered a Gemini API key
      if (parsedTasks.some((t) => t.isPlaceholder)) {
        refineWithGeminiVisionIfConfigured(taskLines, parsedTasks);
      }
    } else {
      updateSendButtonLabel();
    }

    setHint(
      `Segmented ${strokes.length} strokes → ${parsedTasks.length} task(s) & ${attachments.length} diagram(s) · tap tags to flip/reassign`
    );
    return true;
  }

  function nextDueOption(current) {
    if (!current) return 'Today';
    if (current.toLowerCase() === 'today') return 'Tomorrow';
    if (current.toLowerCase() === 'tomorrow') return 'Friday';
    if (current.toLowerCase() === 'friday') return 'Next Week';
    return '';
  }

  function cycleDiagramTarget(att) {
    if (!analysisState) return;
    const tasks = analysisState.parsedTasks;
    const prevIdx = att.matchedTaskIndex;
    let nextIdx = -1;
    if (tasks.length) {
      if (att.matchedTaskIndex < 0) {
        nextIdx = tasks[0].lineIndex;
      } else {
        const pos = tasks.findIndex((t) => t.lineIndex === att.matchedTaskIndex);
        nextIdx = pos >= 0 && pos + 1 < tasks.length ? tasks[pos + 1].lineIndex : -1;
      }
    }
    rebindAttachmentToTask(att, nextIdx, analysisState.taskLines);
    if (nextIdx >= 0 && nextIdx !== prevIdx) {
      const cand = detectDiagramReassignRule(att, nextIdx, analysisState.taskLines);
      if (cand) pendingRuleSuggestion = cand;
    }
    saveActiveSlipDraft();
    redrawCanvas();
    renderPreviewPanel();
    renderRuleWhisper();
  }

  function flipTaskToDiagram(lineIndex) {
    if (!analysisState) return;
    const tc = analysisState.taskLines.find((t) => t.lineIndex === lineIndex);
    if (!tc) return;
    for (const s of tc.strokes) s.manualTag = 'diagram';
    saveActiveSlipDraft();
    runSegmentationAndPreview({ openPreview: true });
  }

  function flipDiagramToTask(diagramIndex) {
    if (!analysisState) return;
    const dc = analysisState.diagrams.find((d) => d.diagramIndex === diagramIndex);
    if (!dc) return;
    for (const s of dc.strokes) s.manualTag = 'task';
    delete manualDiagramAssignments[dc.id];
    saveActiveSlipDraft();
    runSegmentationAndPreview({ openPreview: true });
  }

  function deleteStagedTask(lineIndex) {
    if (!analysisState) return;
    analysisState.parsedTasks = analysisState.parsedTasks.filter((t) => t.lineIndex !== lineIndex);
    for (const att of analysisState.attachments) {
      if (att.matchedTaskIndex === lineIndex) {
        const fallback = analysisState.parsedTasks.length ? analysisState.parsedTasks[0].lineIndex : -1;
        rebindAttachmentToTask(att, fallback, analysisState.taskLines);
      }
    }
    redrawCanvas();
    renderPreviewPanel();
  }

  function updateSendButtonLabel() {
    if (!modalEl) return;
    const sendBtn = modalEl.querySelector('[data-action="send"]');
    if (!sendBtn) return;
    if (analysisState && analysisState.isStaged && analysisState.parsedTasks.length) {
      const n = analysisState.parsedTasks.length;
      sendBtn.textContent = `Confirm & Send ${n} Task${n === 1 ? '' : 's'} →`;
    } else {
      sendBtn.textContent = 'Stage & Send to Todoist';
    }
  }

  function renderPreviewPanel() {
    if (!modalEl) return;
    const panel = modalEl.querySelector('.ink-preview-panel');
    const summaryEl = modalEl.querySelector('.ink-preview-summary');
    const listEl = modalEl.querySelector('.ink-preview-list');

    if (!analysisState || !analysisState.isStaged || (!analysisState.parsedTasks.length && !analysisState.attachments.length)) {
      panel.hidden = true;
      updateSendButtonLabel();
      return;
    }

    panel.hidden = false;
    const { parsedTasks, attachments, ocrSource } = analysisState;
    summaryEl.textContent = `${(ocrSource || 'OCR').toUpperCase()} · ${parsedTasks.length} TASK(S) · ${attachments.length} DIAGRAM(S)`;
    listEl.innerHTML = '';

    for (const task of parsedTasks) {
      const taskAtts = attachments.filter((a) => a.matchedTaskIndex === task.lineIndex);
      const card = document.createElement('div');
      card.className = 'ink-task-card';

      const row = document.createElement('div');
      row.className = 'ink-task-row';

      const checkBtn = document.createElement('button');
      checkBtn.type = 'button';
      checkBtn.className = 'ink-task-check' + (task.completed ? ' is-checked' : '');
      checkBtn.textContent = task.completed ? '✓' : '';
      checkBtn.setAttribute('aria-label', 'Toggle task completed');
      checkBtn.addEventListener('click', () => {
        task.completed = !task.completed;
        checkBtn.classList.toggle('is-checked', task.completed);
        checkBtn.textContent = task.completed ? '✓' : '';
      });

      const idxSpan = document.createElement('span');
      idxSpan.className = 'ink-task-idx';
      idxSpan.textContent = `#${task.lineIndex + 1}`;

      const input = document.createElement('input');
      input.type = 'text';
      input.className = 'ink-task-input';
      input.value = task.title;
      input.addEventListener('input', () => {
        task.title = input.value;
        task.isPlaceholder = false;
        const cand = detectEditDeltaRule(
          { title: task._origTitle, due: task._origDue },
          { title: task.title, due: task.due }
        );
        if (cand) {
          pendingRuleSuggestion = cand;
          renderRuleWhisper();
        }
      });

      const dueBtn = document.createElement('button');
      dueBtn.type = 'button';
      dueBtn.className = 'ink-meta-pill';
      dueBtn.textContent = task.due || 'No Due';
      dueBtn.title = 'Tap to cycle due date';
      dueBtn.addEventListener('click', () => {
        task.due = nextDueOption(task.due);
        dueBtn.textContent = task.due || 'No Due';
        const cand = detectEditDeltaRule(
          { title: task._origTitle, due: task._origDue },
          { title: task.title, due: task.due }
        );
        if (cand) {
          pendingRuleSuggestion = cand;
          renderRuleWhisper();
        }
      });

      const prioBtn = document.createElement('button');
      prioBtn.type = 'button';
      prioBtn.className = 'ink-meta-pill' + (task.priority < 4 ? ' ink-meta-pill--prio' : '');
      prioBtn.textContent = `P${task.priority}`;
      prioBtn.title = 'Tap to cycle priority P1..P4';
      prioBtn.addEventListener('click', () => {
        task.priority = (task.priority % 4) + 1;
        prioBtn.textContent = `P${task.priority}`;
        prioBtn.classList.toggle('ink-meta-pill--prio', task.priority < 4);
      });

      const flipBtn = document.createElement('button');
      flipBtn.type = 'button';
      flipBtn.className = 'ink-meta-pill';
      flipBtn.textContent = '⇄ Sketch';
      flipBtn.title = 'Reclassify this row as a diagram sketch';
      flipBtn.addEventListener('click', () => flipTaskToDiagram(task.lineIndex));

      const delBtn = document.createElement('button');
      delBtn.type = 'button';
      delBtn.className = 'ink-meta-pill';
      delBtn.textContent = '×';
      delBtn.title = 'Remove this staged task';
      delBtn.addEventListener('click', () => deleteStagedTask(task.lineIndex));

      row.appendChild(checkBtn);
      row.appendChild(idxSpan);
      row.appendChild(input);
      row.appendChild(dueBtn);
      row.appendChild(prioBtn);
      row.appendChild(flipBtn);
      row.appendChild(delBtn);
      card.appendChild(row);

      if (Array.isArray(task.appliedRuleLabels) && task.appliedRuleLabels.length) {
        const ruleRow = document.createElement('div');
        ruleRow.style.display = 'flex';
        ruleRow.style.flexWrap = 'wrap';
        ruleRow.style.gap = '4px';
        ruleRow.style.paddingLeft = '20px';
        for (const rLbl of task.appliedRuleLabels) {
          const b = document.createElement('span');
          b.className = 'ink-rule-applied-badge';
          b.textContent = `Rule applied: ${rLbl}`;
          ruleRow.appendChild(b);
        }
        card.appendChild(ruleRow);
      }

      if (taskAtts.length) {
        card.appendChild(buildAttachmentsRowEl(taskAtts, task));
      }
      listEl.appendChild(card);
    }

    const unattached = attachments.filter((a) => a.matchedTaskIndex < 0);
    if (unattached.length) {
      const unCard = document.createElement('div');
      unCard.className = 'ink-task-card';
      const lbl = document.createElement('div');
      lbl.className = 'ink-attachment-dist';
      lbl.textContent = 'UNATTACHED · TAP TO ASSIGN (beyond 280px spatial cutoff)';
      unCard.appendChild(lbl);
      unCard.appendChild(buildAttachmentsRowEl(unattached, null));
      listEl.appendChild(unCard);
    }

    updateActiveRulesPill();
    renderRuleWhisper();
    updateSendButtonLabel();
  }

  function buildAttachmentsRowEl(atts, parentTask) {
    const attRow = document.createElement('div');
    attRow.className = 'ink-attachments-row';
    for (const att of atts) {
      const attCard = document.createElement('div');
      attCard.className = 'ink-attachment-card';

      const thumbBtn = document.createElement('button');
      thumbBtn.type = 'button';
      thumbBtn.className = 'ink-attachment-thumb-btn';
      thumbBtn.title = 'Tap to zoom diagram PNG';
      const img = document.createElement('img');
      img.className = 'ink-attachment-thumb';
      img.src = att.dataUrl;
      img.alt = att.label;
      thumbBtn.appendChild(img);
      thumbBtn.addEventListener('click', () => {
        openDiagramLightbox({
          label: att.label,
          dataUrl: att.dataUrl,
          width: att.width,
          height: att.height,
          distancePx: att.distancePx,
          taskTitle: parentTask ? parentTask.title : 'Unattached sketch',
          priority: parentTask ? parentTask.priority : 4
        });
      });

      const info = document.createElement('div');
      info.className = 'ink-attachment-info';

      const lbl = document.createElement('span');
      lbl.className = 'ink-attachment-label';
      lbl.textContent = att.label;

      const dist = document.createElement('span');
      dist.className = 'ink-attachment-dist';
      dist.textContent =
        att.matchedTaskIndex >= 0
          ? `PNG (${att.width}×${att.height}) · ${att.distancePx}px closest`
          : `PNG (${att.width}×${att.height}) · Unattached · tap to assign`;

      const ctrls = document.createElement('div');
      ctrls.className = 'ink-attachment-controls';

      const reassignBtn = document.createElement('button');
      reassignBtn.type = 'button';
      reassignBtn.className = 'ink-reassign-pill';
      reassignBtn.textContent =
        att.matchedTaskIndex >= 0 ? `→ Task #${att.matchedTaskIndex + 1} ▾` : '→ Assign ▾';
      reassignBtn.title = '1-tap cycle which task this diagram attaches to';
      reassignBtn.addEventListener('click', () => cycleDiagramTarget(att));

      const flipBtn = document.createElement('button');
      flipBtn.type = 'button';
      flipBtn.className = 'ink-meta-pill';
      flipBtn.textContent = '⇄ Task';
      flipBtn.title = 'Reclassify this sketch as a handwritten task line';
      flipBtn.addEventListener('click', () => flipDiagramToTask(att.diagramIndex));

      ctrls.appendChild(reassignBtn);
      ctrls.appendChild(flipBtn);
      info.appendChild(lbl);
      info.appendChild(dist);
      info.appendChild(ctrls);

      attCard.appendChild(thumbBtn);
      attCard.appendChild(info);
      attRow.appendChild(attCard);
    }
    return attRow;
  }

  function dispatchTasksToTodoist() {
    // Two-Beat Visual Staging: if not yet staged/previewed, stage & show editable preview first!
    if (!analysisState || !analysisState.isStaged || !analysisState.parsedTasks.length) {
      const ok = runSegmentationAndPreview({ openPreview: true, focusFirstFreehand: true });
      if (ok) {
        setHint('Review bounding boxes & titles — tap Confirm & Send to inject into Todoist');
      }
      return;
    }

    const { parsedTasks, attachments } = analysisState;
    const payload = parsedTasks
      .filter((t) => (t.title || '').trim().length > 0)
      .map((t) => {
        const taskAtts = attachments
          .filter((a) => a.matchedTaskIndex === t.lineIndex)
          .map((a) => ({
            label: a.label,
            dataUrl: a.dataUrl,
            width: a.width,
            height: a.height,
            distancePx: a.distancePx
          }));
        return {
          title: t.title.trim(),
          due: t.due || '',
          priority: t.priority || 4,
          completed: Boolean(t.completed),
          attachments: taskAtts
        };
      });

    if (!payload.length) return;

    const totalDiagrams = payload.reduce((acc, t) => acc + t.attachments.length, 0);

    // Archive committed slip to SlipRoll history & clear active draft
    archiveSlipToHistory(strokes, `Sent (${payload.length} tasks)`);
    strokes = [];
    manualDiagramAssignments = {};
    saveActiveSlipDraft();

    if (currentApi && typeof currentApi.addTodoistTasks === 'function') {
      currentApi.addTodoistTasks(payload);
    } else if (currentApi && typeof currentApi.updateAppData === 'function') {
      currentApi.updateAppData('todoist', (prev) => {
        const existing = Array.isArray(prev.tasks) ? prev.tasks : [];
        const injected = payload.map((item, idx) => ({
          id: 'ink_' + Date.now() + '_' + idx,
          title: item.title,
          meta: [item.due || 'Inbox', item.attachments.length ? `Ink OCR · ${item.attachments.length} sketch` : 'Ink OCR'].join(' · '),
          priority: item.priority || 4,
          done: Boolean(item.completed),
          fromInk: true,
          attachments: item.attachments
        }));
        return Object.assign({}, prev, { tasks: [...injected, ...existing] });
      });
    }

    if (currentApi && typeof currentApi.setActiveApp === 'function') {
      currentApi.setActiveApp('todoist', { closeShade: true });
    } else if (currentApi && typeof currentApi.setShadeOpen === 'function') {
      currentApi.setShadeOpen(false);
    } else if (currentApi && typeof currentApi.closeShade === 'function') {
      currentApi.closeShade();
    } else if (currentApi && typeof currentApi.dismissShade === 'function') {
      currentApi.dismissShade();
    }

    if (currentApi && typeof currentApi.showToast === 'function') {
      currentApi.showToast(
        `Added ${payload.length} ink task${payload.length === 1 ? '' : 's'} & ${totalDiagrams} cropped diagram${
          totalDiagrams === 1 ? '' : 's'
        } to Todoist`
      );
    }

    closeModal();
  }

  // ---------------------------------------------------------------------------
  // 120Hz Tap-to-Zoom Monochrome Diagram Lightbox (Usable from Preview & Live Todoist)
  // ---------------------------------------------------------------------------

  function openDiagramLightbox(info) {
    closeDiagramLightbox();
    if (!info || !info.dataUrl) return;

    const mount =
      modalEl ||
      document.getElementById('dc1-modal-mount') ||
      document.getElementById('dc1-screen') ||
      document.querySelector('.dc1-screen') ||
      document.body;

    const backdrop = document.createElement('div');
    backdrop.className = 'ink-lightbox-backdrop';
    backdrop.setAttribute('role', 'dialog');
    backdrop.setAttribute('aria-modal', 'true');
    backdrop.setAttribute('aria-label', info.label || 'Cropped Diagram PNG');

    const card = document.createElement('div');
    card.className = 'ink-lightbox-card';

    const hdr = document.createElement('div');
    hdr.className = 'ink-lightbox-header';

    const metaWrap = document.createElement('div');
    const titleEl = document.createElement('div');
    titleEl.className = 'ink-lightbox-title';
    titleEl.textContent = info.label || 'Cropped Stylus Diagram';

    const subEl = document.createElement('div');
    subEl.className = 'ink-lightbox-meta';
    const parts = [];
    if (info.taskTitle) parts.push(info.taskTitle);
    if (info.priority && info.priority < 4) parts.push(`P${info.priority}`);
    if (Number.isFinite(info.distancePx) && info.distancePx > 0) parts.push(`Matched via ${info.distancePx}px proximity`);
    if (info.width && info.height) parts.push(`${info.width}×${info.height} px PNG`);
    subEl.textContent = parts.join(' · ') || 'Sol:OS 8-bit grayscale cropped PNG';

    metaWrap.appendChild(titleEl);
    metaWrap.appendChild(subEl);

    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.className = 'ink-close-btn';
    closeBtn.textContent = '×';
    closeBtn.setAttribute('aria-label', 'Close diagram preview');
    closeBtn.addEventListener('click', closeDiagramLightbox);

    hdr.appendChild(metaWrap);
    hdr.appendChild(closeBtn);

    const imgWrap = document.createElement('div');
    imgWrap.className = 'ink-lightbox-img-wrap';
    const img = document.createElement('img');
    img.className = 'ink-lightbox-img';
    img.src = info.dataUrl;
    img.alt = info.label || 'Stylus diagram';
    imgWrap.appendChild(img);

    const footer = document.createElement('div');
    footer.className = 'ink-lightbox-footer';

    const badge = document.createElement('span');
    badge.className = 'ink-lightbox-meta';
    badge.textContent = '2× HiDPI Grayscale PNG · LivePaper';

    const dlBtn = document.createElement('button');
    dlBtn.type = 'button';
    dlBtn.className = 'ink-btn';
    dlBtn.textContent = 'Download PNG';
    dlBtn.addEventListener('click', () => {
      const a = document.createElement('a');
      a.href = info.dataUrl;
      a.download = ((info.label || 'stylus_diagram').replace(/[^a-zA-Z0-9._-]+/g, '_') + '.png').toLowerCase();
      document.body.appendChild(a);
      a.click();
      a.remove();
    });

    footer.appendChild(badge);
    footer.appendChild(dlBtn);

    card.appendChild(hdr);
    card.appendChild(imgWrap);
    card.appendChild(footer);
    backdrop.appendChild(card);

    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) closeDiagramLightbox();
    });

    mount.appendChild(backdrop);
    lightboxEl = backdrop;
  }

  function closeDiagramLightbox() {
    if (lightboxEl && lightboxEl.parentNode) {
      lightboxEl.parentNode.removeChild(lightboxEl);
    }
    lightboxEl = null;
  }

  // ---------------------------------------------------------------------------
  // PointerEvent Drawing (Wacom EMR Palm Rejection, Pointer-ID Isolation, Barrel Clutch)
  // ---------------------------------------------------------------------------

  function scheduleLiveSegmentation() {
    if (liveSegTimer) clearTimeout(liveSegTimer);
    liveSegTimer = setTimeout(() => {
      liveSegTimer = null;
      if (!modalEl || !strokes.length) return;
      runSegmentationAndPreview({
        openPreview: Boolean(analysisState && analysisState.isStaged)
      });
    }, 350);
  }

  function bindCanvasEvents() {
    let lastPt = null;

    function getLocalXY(e) {
      const rect = canvasEl.getBoundingClientRect();
      return {
        x: e.clientX - rect.left,
        y: e.clientY - rect.top
      };
    }

    function computePressure(e, x, y) {
      if (e.pointerType === 'pen' && e.pressure > 0) {
        return Math.max(0.14, Math.min(1.0, e.pressure));
      }
      if (!lastPt) return 0.62;
      const dt = Math.max(1, e.timeStamp - lastPt.t);
      const dist = Math.hypot(x - lastPt.x, y - lastPt.y);
      const speed = dist / dt;
      return Math.max(0.32, Math.min(0.88, 0.78 - speed * 0.28));
    }

    function eraseAt(x, y) {
      const prevLen = strokes.length;
      strokes = strokes.filter((s) => !hitsStroke(s, x, y, 15));
      if (strokes.length !== prevLen) {
        analysisState = null;
        hidePreviewPanel();
        updateStrokeCount();
        updateEmptyGhostVisibility();
      }
    }

    canvasEl.addEventListener('pointerdown', (e) => {
      const nowMs = Date.now();
      if (e.pointerType === 'pen') lastPenEventMs = nowMs;

      // Timed Wacom EMR Palm Rejection (1200ms window): touch recovers naturally after pen lift
      if (
        palmRejectEnabled &&
        e.pointerType === 'touch' &&
        lastPenEventMs > 0 &&
        nowMs - lastPenEventMs < PALM_REJECT_WINDOW_MS
      ) {
        updateEmrPill('palm-rejected', false);
        return;
      }

      // Pointer-ID isolation: ignore secondary simultaneous touches/palms while a stroke is active
      if (activePointerId !== null && activePointerId !== e.pointerId) return;

      const isBarrelClutch = e.pointerType === 'pen' && (e.buttons & 2) !== 0;
      const isTailEraser = e.pointerType === 'pen' && (e.buttons & 32) !== 0;
      if (e.button !== 0 && e.pointerType === 'mouse' && !isBarrelClutch) return;

      const { x, y } = getLocalXY(e);

      // 1-tap hit test on canvas [TASK #N ⇄] / [DIAGRAM → #N ▾] header pills
      for (const tag of canvasHitTags) {
        if (x >= tag.x && x <= tag.x + tag.w && y >= tag.y && y <= tag.y + tag.h) {
          if (tag.isDiagram && analysisState) {
            const att = analysisState.attachments.find((a) => a.diagramIndex === tag.index);
            if (att) cycleDiagramTarget(att);
          } else {
            flipTaskToDiagram(tag.index);
          }
          return;
        }
      }

      if (liveSegTimer) {
        clearTimeout(liveSegTimer);
        liveSegTimer = null;
      }

      activePointerId = e.pointerId;
      canvasEl.setPointerCapture?.(e.pointerId);

      const erasing = eraserMode || isTailEraser || isBarrelClutch;
      updateEmrPill(e.pointerType, erasing, isBarrelClutch);

      if (erasing) {
        eraseAt(x, y);
        activeStroke = null;
      } else {
        activeStroke = createStroke({
          toolType: e.pointerType || 'pen',
          baseWidth: 2.35,
          manualTag: tagMode
        });
        const p = computePressure(e, x, y);
        addPoint(activeStroke, x, y, p, e.timeStamp);
        strokes.push(activeStroke);
        updateEmptyGhostVisibility();
      }
      lastPt = { x, y, t: e.timeStamp };
      redrawCanvas();
    });

    canvasEl.addEventListener('pointermove', (e) => {
      if (activePointerId === null || e.pointerId !== activePointerId) return;
      const isBarrelClutch = e.pointerType === 'pen' && (e.buttons & 2) !== 0;
      const isTailEraser = e.pointerType === 'pen' && (e.buttons & 32) !== 0;
      const erasing = eraserMode || isTailEraser || isBarrelClutch;

      const events = typeof e.getCoalescedEvents === 'function' ? e.getCoalescedEvents() : [e];
      const list = events && events.length ? events : [e];

      for (const ev of list) {
        const { x, y } = getLocalXY(ev);
        if (erasing) {
          eraseAt(x, y);
        } else if (activeStroke) {
          const p = computePressure(ev, x, y);
          addPoint(activeStroke, x, y, p, ev.timeStamp);
        }
        lastPt = { x, y, t: ev.timeStamp };
      }
      redrawCanvas();
    });

    function finishStroke(e, canceled) {
      if (activePointerId !== null && e && e.pointerId !== activePointerId) return;
      if (canceled && activeStroke) {
        const idx = strokes.indexOf(activeStroke);
        if (idx >= 0) strokes.splice(idx, 1);
        activeStroke = null;
        activePointerId = null;
        lastPt = null;
        updateStrokeCount();
        updateEmptyGhostVisibility();
        redrawCanvas();
        return;
      }
      activeStroke = null;
      activePointerId = null;
      lastPt = null;
      ensureVirtualCanvasHeight();
      saveActiveSlipDraft();
      updateStrokeCount();
      if (strokes.length) {
        scheduleLiveSegmentation();
      }
    }

    canvasEl.addEventListener('pointerup', (e) => finishStroke(e, false));
    canvasEl.addEventListener('pointercancel', (e) => finishStroke(e, true));
  }

  function ensureVirtualCanvasHeight() {
    if (!canvasEl || !canvasScrollEl) return;
    const rect = canvasScrollEl.getBoundingClientRect();
    const viewW = Math.max(260, Math.round(rect.width || 520));
    const viewH = Math.max(180, Math.round(rect.height || 340));

    let maxBottom = 0;
    for (const s of strokes) {
      if (s.bounds && s.bounds.bottom > maxBottom) maxBottom = s.bounds.bottom;
    }

    // Never clip rows 5-6 when preview drawer expands (P1-2)
    const virtualH = Math.max(viewH, Math.ceil(maxBottom + 64), lineSpacingCss * 7);

    dpr = Math.min(window.devicePixelRatio || 1, 2);
    if (canvasWidth !== viewW || canvasHeight !== virtualH) {
      canvasWidth = viewW;
      canvasHeight = virtualH;
      canvasEl.style.height = virtualH + 'px';
      canvasEl.width = Math.round(canvasWidth * dpr);
      canvasEl.height = Math.round(canvasHeight * dpr);
    }
    redrawCanvas();
  }

  // ---------------------------------------------------------------------------
  // Modal DOM Construction & Lifecycle
  // ---------------------------------------------------------------------------

  function setHint(text) {
    if (!modalEl) return;
    const el = modalEl.querySelector('.ink-canvas-hint');
    if (el) el.textContent = text;
  }

  function updateEmptyGhostVisibility() {
    if (!modalEl) return;
    const ghost = modalEl.querySelector('.ink-empty-ghost');
    if (ghost) ghost.hidden = strokes.length > 0;
  }

  function updateEmrPill(pointerType, erasing, barrelClutch) {
    if (!modalEl) return;
    const el = modalEl.querySelector('.ink-emr-pill');
    if (!el) return;
    if (pointerType === 'palm-rejected') el.textContent = 'Palm Rejected';
    else if (barrelClutch) el.textContent = 'Barrel Clutch Erase';
    else if (erasing) el.textContent = 'EMR Eraser';
    else if (pointerType === 'pen') el.textContent = 'Wacom EMR Active';
    else if (pointerType === 'touch') el.textContent = 'Touch Ink';
    else el.textContent = 'Stylus / Mouse';
  }

  function updatePrivacyBadge() {
    if (!modalEl) return;
    const pill = modalEl.querySelector('.ink-privacy-pill');
    const cloudAllowed = isCloudOcrAllowedByPrivacy();
    if (pill) {
      pill.textContent = cloudAllowed ? 'Cloud AI (Consent)' : 'Local-First';
      pill.title = cloudAllowed
        ? 'Cloud AI enabled — Gemini Vision OCR asks per-action consent before upload'
        : 'Local-First Strict — zero strokes ever leave this device';
    }
    const keyNote = modalEl.querySelector('.ink-ocr-privacy-note');
    if (keyNote) {
      keyNote.textContent = cloudAllowed
        ? 'Cloud AI Consent active — asks before upload:'
        : 'Local-First Strict active — cloud OCR blocked:';
    }
  }

  function updateActiveRulesPill() {
    if (!modalEl) return;
    const rules = getTodoistTeachingRules();
    const pill = modalEl.querySelector('[data-action="toggle-rules-drawer"]');
    if (pill) {
      const n = rules.length;
      pill.textContent = n === 1 ? '1 personal rule active' : `${n} personal rules active`;
      pill.classList.toggle('has-rules', n > 0);
    }
    const drawer = modalEl.querySelector('.ink-rules-drawer');
    if (drawer) {
      drawer.hidden = !rulesDrawerOpen;
      drawer.innerHTML = '';
      if (!rules.length) {
        const empty = document.createElement('span');
        empty.className = 'ink-attachment-dist';
        empty.textContent = 'No personal rules saved yet · Edit a task shorthand (e.g. [R] → @Rachel) or reassign a sketch to teach Sol:OS.';
        drawer.appendChild(empty);
      } else {
        for (const r of rules) {
          const tag = document.createElement('span');
          tag.className = 'ink-rule-tag';
          tag.textContent = r.label || `${r.trigger} → ${r.action}`;
          const del = document.createElement('button');
          del.type = 'button';
          del.className = 'ink-rule-tag-del';
          del.textContent = '×';
          del.title = 'Remove personal rule';
          del.addEventListener('click', () => {
            removeTodoistTeachingRule(r.id);
            updateActiveRulesPill();
            if (strokes.length) runSegmentationAndPreview({ openPreview: Boolean(analysisState && analysisState.isStaged) });
          });
          tag.appendChild(del);
          drawer.appendChild(tag);
        }
      }
    }
  }

  function renderRuleWhisper() {
    if (!modalEl) return;
    const whisper = modalEl.querySelector('.ink-rule-whisper');
    if (!whisper) return;
    if (!pendingRuleSuggestion || isRuleAlreadySaved(pendingRuleSuggestion)) {
      whisper.hidden = true;
      return;
    }
    whisper.hidden = false;
    const saveBtn = whisper.querySelector('[data-action="save-learned-rule"]');
    if (saveBtn) {
      saveBtn.textContent = `Save: ${pendingRuleSuggestion.label}`;
    }
  }

  function acceptPendingTeachingRule() {
    if (!pendingRuleSuggestion) return null;
    const saved = addTodoistTeachingRule(pendingRuleSuggestion);
    const label = saved.label || pendingRuleSuggestion.label;
    pendingRuleSuggestion = null;
    updateActiveRulesPill();
    renderRuleWhisper();
    if (strokes.length) {
      manualDiagramAssignments = {};
      runSegmentationAndPreview({ openPreview: true });
    }
    setHint(`Personal rule saved: ${label}`);
    if (currentApi && typeof currentApi.showToast === 'function') {
      currentApi.showToast(`Rule saved: ${label}`);
    }
    return saved;
  }

  function updateStrokeCount() {
    if (!modalEl) return;
    const el = modalEl.querySelector('.ink-footer-left');
    if (el) {
      el.textContent = strokes.length
        ? `${strokes.length} ink stroke${strokes.length === 1 ? '' : 's'} · auto-saved`
        : 'Ready for stylus';
    }
  }

  function hidePreviewPanel() {
    if (!modalEl) return;
    const panel = modalEl.querySelector('.ink-preview-panel');
    if (panel) panel.hidden = true;
    if (analysisState) analysisState.isStaged = false;
    updateSendButtonLabel();
  }

  function refreshToolChips() {
    if (!modalEl) return;
    const penBtn = modalEl.querySelector('[data-tool="pen"]');
    const eraserBtn = modalEl.querySelector('[data-tool="eraser"]');
    const tagBtn = modalEl.querySelector('[data-tool="tag"]');
    const palmBtn = modalEl.querySelector('[data-tool="palm"]');
    const wrap = modalEl.querySelector('.ink-canvas-wrap');

    if (penBtn) penBtn.classList.toggle('is-active', !eraserMode);
    if (eraserBtn) eraserBtn.classList.toggle('is-active', eraserMode);
    if (wrap) wrap.classList.toggle('is-eraser', eraserMode);
    if (tagBtn) {
      tagBtn.classList.toggle('is-active', Boolean(tagMode));
      tagBtn.textContent =
        tagMode === 'task' ? 'Tag: Task' : tagMode === 'diagram' ? 'Tag: Diagram' : 'Tag: Auto';
    }
    if (palmBtn) {
      palmBtn.classList.toggle('is-active', palmRejectEnabled);
      palmBtn.textContent = palmRejectEnabled ? 'Palm Reject: On' : 'Palm Reject: Off';
    }
  }

  function resolveMountTarget(api, options) {
    if (options && options.mountEl) return options.mountEl;
    const modalMount = document.getElementById('dc1-modal-mount');
    if (modalMount) return modalMount;
    if (api && typeof api.getMountElement === 'function') {
      const m = api.getMountElement();
      if (m) return m;
    }
    return document.getElementById('dc1-screen') || document.querySelector('.dc1-screen') || document.body;
  }

  function openModal(api, options) {
    closeModal();
    currentApi = api || null;
    currentOptions = options || {};

    // Read configurable lineSpacingDp from active shim config (P2-1)
    const cfgSpacing = Number(options?.tile?.shim?.config?.lineSpacingDp);
    lineSpacingCss = Number.isFinite(cfgSpacing) && cfgSpacing >= 32 && cfgSpacing <= 56 ? cfgSpacing : 42;

    strokes = [];
    undoClearSnapshot = [];
    activeStroke = null;
    activePointerId = null;
    eraserMode = false;
    tagMode = null;
    analysisState = null;
    manualDiagramAssignments = {};
    canvasHitTags = [];
    pendingRuleSuggestion = null;
    rulesDrawerOpen = false;

    const mount = resolveMountTarget(api, options);

    const backdrop = document.createElement('div');
    backdrop.className = 'ink-modal-backdrop';
    backdrop.setAttribute('role', 'dialog');
    backdrop.setAttribute('aria-modal', 'true');
    backdrop.setAttribute('aria-label', 'Todoist Stylus Ink Checklist');

    backdrop.innerHTML = `
      <div class="ink-modal-card">
        <div class="ink-header">
          <div class="ink-header-meta">
            <span class="ink-eyebrow">Todoist · Wacom EMR Notebook</span>
            <h2 class="ink-title">Ink Checklist &amp; Spatial Diagrams</h2>
          </div>
          <div class="ink-header-right">
            <span class="ink-privacy-pill">Local-First</span>
            <span class="ink-emr-pill">Wacom EMR Ready</span>
            <button type="button" class="ink-close-btn" data-action="close" aria-label="Close">×</button>
          </div>
        </div>

        <div class="ink-toolbar">
          <div class="ink-tool-group">
            <button type="button" class="ink-chip is-active" data-tool="pen">Pen</button>
            <button type="button" class="ink-chip" data-tool="eraser">Eraser</button>
            <button type="button" class="ink-chip" data-tool="tag" title="Override stroke type for new strokes">Tag: Auto</button>
            <button type="button" class="ink-chip is-active" data-tool="palm" title="Ignore palm touches when Wacom EMR pen is active">Palm Reject: On</button>
            <button type="button" class="ink-chip" data-action="undo">Undo</button>
            <button type="button" class="ink-chip" data-action="clear">Clear</button>
            <button type="button" class="ink-chip" data-action="recent-slips">Recent Slips</button>
            <button type="button" class="ink-chip" data-action="toggle-ocr-key" title="Optional Gemini Vision OCR API key">OCR Key</button>
          </div>
          <div class="ink-tool-group">
            <button type="button" class="ink-chip ink-chip--sample" data-sample="1">Sample 1: Desk Lamp + Sprint</button>
            <button type="button" class="ink-chip ink-chip--sample" data-sample="2">Sample 2: DC1 Spec</button>
          </div>
        </div>

        <div class="ink-ocr-key-bar" hidden>
          <span class="ink-ocr-privacy-note">Local-First Strict active — cloud OCR blocked:</span>
          <input type="password" class="ink-ocr-key-input" placeholder="AIza... (stored locally in browser)" />
          <button type="button" class="ink-chip is-active" data-action="save-ocr-key">Save</button>
        </div>

        <div class="ink-rules-drawer" hidden></div>

        <div class="ink-canvas-wrap">
          <div class="ink-canvas-scroll">
            <canvas class="ink-canvas"></canvas>
            <div class="ink-empty-ghost">
              <div class="ink-empty-ghost-card">
                <div class="ink-empty-ghost-title">Write todos &amp; sketch diagrams anywhere</div>
                <div class="ink-empty-ghost-sub">
                  Handwrite with Wacom EMR stylus or mouse — sketches automatically crop to PNG and attach to the closest task.
                </div>
                <div class="ink-empty-ghost-actions">
                  <button type="button" class="ink-btn ink-btn--primary" data-sample="1">Load Handwritten Sample + Diagrams</button>
                  <button type="button" class="ink-btn" data-sample="2">Load DC1 Spec Sample</button>
                </div>
              </div>
            </div>
          </div>
          <div class="ink-canvas-hint">Write tasks on lines · sketch diagrams beside or below · auto-saved to SlipRoll</div>
        </div>

        <div class="ink-preview-panel" hidden>
          <div class="ink-preview-bar">
            <span class="ink-preview-summary">OCR + SPATIAL MATCH</span>
            <div style="display:flex;align-items:center;gap:5px;">
              <button type="button" class="ink-rules-pill" data-action="toggle-rules-drawer">0 personal rules active</button>
              <button type="button" class="ink-chip" data-action="hide-preview">Collapse Preview</button>
            </div>
          </div>
          <div class="ink-preview-list"></div>
        </div>

        <div class="ink-rule-whisper" hidden>
          <div class="ink-rule-whisper-left">
            <span class="ink-rule-whisper-label">Rule learned?</span>
            <button type="button" class="ink-rule-save-btn" data-action="save-learned-rule">Save rule</button>
          </div>
          <button type="button" class="ink-rule-dismiss-btn" data-action="dismiss-learned-rule" aria-label="Dismiss rule suggestion">×</button>
        </div>

        <div class="ink-footer">
          <span class="ink-footer-left">Ready for stylus</span>
          <div class="ink-footer-actions">
            <button type="button" class="ink-btn" data-action="analyze">Stage &amp; Preview</button>
            <button type="button" class="ink-btn ink-btn--primary" data-action="send">Stage &amp; Send to Todoist</button>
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
      const sample = btn.getAttribute('data-sample');

      if (action === 'close') {
        closeModal();
      } else if (tool === 'pen') {
        eraserMode = false;
        refreshToolChips();
      } else if (tool === 'eraser') {
        eraserMode = true;
        refreshToolChips();
      } else if (tool === 'tag') {
        tagMode = tagMode === null ? 'task' : tagMode === 'task' ? 'diagram' : null;
        refreshToolChips();
      } else if (tool === 'palm') {
        palmRejectEnabled = !palmRejectEnabled;
        refreshToolChips();
      } else if (action === 'undo') {
        if (!strokes.length && undoClearSnapshot.length) {
          strokes = undoClearSnapshot;
          undoClearSnapshot = [];
          setHint('Recovered cleared ink slip');
        } else if (strokes.length) {
          strokes.pop();
        }
        analysisState = null;
        hidePreviewPanel();
        saveActiveSlipDraft();
        updateEmptyGhostVisibility();
        updateStrokeCount();
        redrawCanvas();
      } else if (action === 'clear') {
        if (strokes.length) {
          undoClearSnapshot = [...strokes];
          archiveSlipToHistory(strokes, 'Cleared draft');
        }
        strokes = [];
        manualDiagramAssignments = {};
        analysisState = null;
        hidePreviewPanel();
        saveActiveSlipDraft();
        updateRecentSlipsChip();
        updateEmptyGhostVisibility();
        updateStrokeCount();
        setHint('Cleared · tap Undo or Recent Slips to recover');
        redrawCanvas();
      } else if (action === 'recent-slips') {
        restoreMostRecentHistorySlip();
      } else if (action === 'toggle-ocr-key') {
        const bar = backdrop.querySelector('.ink-ocr-key-bar');
        const inp = backdrop.querySelector('.ink-ocr-key-input');
        if (bar) {
          bar.hidden = !bar.hidden;
          if (!bar.hidden && inp) {
            try { inp.value = localStorage.getItem(GEMINI_KEY_STORAGE) || ''; } catch (_) {}
            inp.focus();
          }
        }
      } else if (action === 'save-ocr-key') {
        const bar = backdrop.querySelector('.ink-ocr-key-bar');
        const inp = backdrop.querySelector('.ink-ocr-key-input');
        if (inp) {
          try {
            const v = inp.value.trim();
            if (v) localStorage.setItem(GEMINI_KEY_STORAGE, v);
            else localStorage.removeItem(GEMINI_KEY_STORAGE);
          } catch (_) {}
          setHint(inp.value.trim() ? 'Gemini Vision OCR key saved locally' : 'Cleared Gemini key (using offline OCR)');
        }
        if (bar) bar.hidden = true;
      } else if (action === 'hide-preview') {
        hidePreviewPanel();
      } else if (action === 'toggle-rules-drawer') {
        rulesDrawerOpen = !rulesDrawerOpen;
        updateActiveRulesPill();
      } else if (action === 'save-learned-rule') {
        acceptPendingTeachingRule();
      } else if (action === 'dismiss-learned-rule') {
        pendingRuleSuggestion = null;
        renderRuleWhisper();
      } else if (action === 'analyze') {
        runSegmentationAndPreview({ openPreview: true, focusFirstFreehand: true });
      } else if (action === 'send') {
        dispatchTasksToTodoist();
      } else if (sample) {
        loadSampleNote(parseInt(sample, 10));
        updateStrokeCount();
      }
    });

    mount.appendChild(backdrop);
    modalEl = backdrop;
    canvasScrollEl = backdrop.querySelector('.ink-canvas-scroll');
    canvasEl = backdrop.querySelector('.ink-canvas');
    ctx = canvasEl.getContext('2d');

    bindCanvasEvents();
    ensureVirtualCanvasHeight();
    updateRecentSlipsChip();
    updatePrivacyBadge();
    updateActiveRulesPill();

    const art = getArtifactApi();
    if (art && typeof art.subscribePrivacy === 'function') {
      privacyUnsub = art.subscribePrivacy(() => updatePrivacyBadge());
    }

    if (typeof ResizeObserver !== 'undefined') {
      resizeObserver = new ResizeObserver(() => ensureVirtualCanvasHeight());
      resizeObserver.observe(canvasScrollEl);
    }

    keydownHandler = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        e.stopPropagation();
        if (lightboxEl) {
          closeDiagramLightbox();
        } else {
          closeModal();
        }
      }
    };
    window.addEventListener('keydown', keydownHandler, true);

    // Restore Sacred Ink SlipRoll draft first; autoload sample only if explicitly requested & no user draft
    const restoredCount = restoreActiveSlipDraft();
    if (restoredCount > 0) {
      updateEmptyGhostVisibility();
      ensureVirtualCanvasHeight();
      updateStrokeCount();
      runSegmentationAndPreview({ openPreview: false });
      setHint(`Restored unsent draft (${restoredCount} strokes) · Paper never evaporates`);
    } else if (options && options.autoloadSample) {
      requestAnimationFrame(() => {
        loadSampleNote(options.autoloadSample === 2 ? 2 : 1);
        updateStrokeCount();
      });
    } else {
      updateEmptyGhostVisibility();
    }
  }

  function closeModal() {
    closeDiagramLightbox();
    if (liveSegTimer) {
      clearTimeout(liveSegTimer);
      liveSegTimer = null;
    }
    if (modalEl && strokes.length) {
      saveActiveSlipDraft(); // Sacred Ink: always persist before closing!
    }
    if (resizeObserver) {
      resizeObserver.disconnect();
      resizeObserver = null;
    }
    if (keydownHandler) {
      window.removeEventListener('keydown', keydownHandler, true);
      keydownHandler = null;
    }
    if (privacyUnsub) {
      try { privacyUnsub(); } catch (_) {}
      privacyUnsub = null;
    }
    if (modalEl && modalEl.parentNode) {
      modalEl.parentNode.removeChild(modalEl);
    }
    modalEl = null;
    canvasEl = null;
    canvasScrollEl = null;
    ctx = null;

    const cb =
      currentOptions && typeof currentOptions.onDismiss === 'function'
        ? currentOptions.onDismiss
        : currentApi && typeof currentApi.onDismiss === 'function'
          ? currentApi.onDismiss
          : null;
    currentOptions = null;
    if (cb) cb();
  }

  const checklistExport = {
    open: openModal,
    close: closeModal,
    isOpen: () => Boolean(modalEl),
    openDiagramLightbox,
    closeDiagramLightbox,
    // Exposed for automated unit & parity verification
    _internals: {
      DEFAULT_MAX_ATTACH_DISTANCE_PX,
      PALM_REJECT_WINDOW_MS,
      classifyStrokes,
      findClosestTaskIndex,
      matchAndCropDiagrams,
      rebindAttachmentToTask,
      parseInlineMetadata,
      detectEditDeltaRule,
      detectDiagramReassignRule,
      applyTeachingRulesToStagedTask,
      refineWithGeminiVisionIfConfigured,
      getTodoistTeachingRules,
      addTodoistTeachingRule,
      removeTodoistTeachingRule
    }
  };

  if (typeof window !== 'undefined') {
    window.SolOSInkChecklist = checklistExport;
  } else if (typeof globalThis !== 'undefined') {
    globalThis.SolOSInkChecklist = checklistExport;
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = checklistExport;
  }
})();
