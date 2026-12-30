package com.daylight.solos.contextual.ink;

import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Classifies stylus ink strokes on a Sol:OS lined checklist canvas into:
 * 1) {@link TaskLineCluster}s (horizontal handwritten todo rows, with checkbox detection)
 * 2) {@link DiagramCluster}s (freeform sketches, multi-stroke boxes, wireframes, brackets,
 *    flowcharts, and right-margin doodles)
 *
 * Wave 2 hardening:
 * - Pre-protects collinear horizontal text rows so cursive ascenders/descenders (`f`, `g`, `y`)
 *   up to 1.65x line spacing never trigger false diagram seeds or contagious region-growing.
 * - Bounds Stage-2 region-grow to max 2 hops against Stage-1 seed cluster bounds only.
 * - Detects multi-stroke open rectangles, horizontal timelines/axes, and isolated right-margin sketches.
 */
public final class StrokeClassifier {

    public static final class TaskLineCluster {
        public final int lineIndex; // 0-based sorted top-to-bottom
        public final List<InkStroke> strokes;
        public final RectF bounds;
        public final boolean hasCheckbox;
        public final boolean isChecked;
        public final int estimatedWordCount;
        public final String sampleHint;

        public TaskLineCluster(
                int lineIndex,
                List<InkStroke> strokes,
                RectF bounds,
                boolean hasCheckbox,
                boolean isChecked,
                int estimatedWordCount,
                String sampleHint
        ) {
            this.lineIndex = lineIndex;
            this.strokes = Collections.unmodifiableList(new ArrayList<>(strokes));
            this.bounds = new RectF(bounds);
            this.hasCheckbox = hasCheckbox;
            this.isChecked = isChecked;
            this.estimatedWordCount = estimatedWordCount;
            this.sampleHint = sampleHint;
        }
    }

    public static final class DiagramCluster {
        public final int diagramIndex; // 0-based
        public final String id;
        public final List<InkStroke> strokes;
        public final RectF bounds;
        public final String geometricKind; // "flowchart", "diagram", "schematic", "sketch"
        public final String sampleHint;

        public DiagramCluster(
                int diagramIndex,
                String id,
                List<InkStroke> strokes,
                RectF bounds,
                String geometricKind,
                String sampleHint
        ) {
            this.diagramIndex = diagramIndex;
            this.id = id;
            this.strokes = Collections.unmodifiableList(new ArrayList<>(strokes));
            this.bounds = new RectF(bounds);
            this.geometricKind = geometricKind;
            this.sampleHint = sampleHint;
        }
    }

    public static final class ClassificationResult {
        public final List<TaskLineCluster> taskLines;
        public final List<DiagramCluster> diagrams;
        public final int totalStrokes;

        public ClassificationResult(
                List<TaskLineCluster> taskLines,
                List<DiagramCluster> diagrams,
                int totalStrokes
        ) {
            this.taskLines = Collections.unmodifiableList(new ArrayList<>(taskLines));
            this.diagrams = Collections.unmodifiableList(new ArrayList<>(diagrams));
            this.totalStrokes = totalStrokes;
        }
    }

    private StrokeClassifier() {}

    /**
     * Classifies strokes on a checklist canvas.
     *
     * @param strokes         Captured ink strokes
     * @param lineSpacingPx   Vertical spacing between ruled notebook lines in pixels
     * @param checkboxMarginX X boundary of the left checkbox gutter in pixels
     */
    public static ClassificationResult classify(
            List<InkStroke> strokes,
            float lineSpacingPx,
            float checkboxMarginX
    ) {
        if (strokes == null || strokes.isEmpty()) {
            return new ClassificationResult(Collections.emptyList(), Collections.emptyList(), 0);
        }

        float rowH = Math.max(24f, lineSpacingPx);
        List<InkStroke> valid = new ArrayList<>();
        for (InkStroke s : strokes) {
            if (s != null && !s.isEmpty()) {
                valid.add(s);
            }
        }
        if (valid.isEmpty()) {
            return new ClassificationResult(Collections.emptyList(), Collections.emptyList(), 0);
        }

        int n = valid.size();
        boolean[] isDiagramSeed = new boolean[n];
        boolean[] isDiagramStroke = new boolean[n];
        boolean[] isForcedTask = new boolean[n];
        boolean[] inGutter = new boolean[n];
        RectF[] allBounds = new RectF[n];

        for (int i = 0; i < n; i++) {
            InkStroke s = valid.get(i);
            RectF b = s.getBounds();
            allBounds[i] = b;
            String tag = s.getManualTag();
            if (InkStroke.TAG_TASK.equals(tag)) {
                isForcedTask[i] = true;
            } else if (InkStroke.TAG_DIAGRAM.equals(tag)) {
                isDiagramSeed[i] = true;
            }
            inGutter[i] = b.right <= checkboxMarginX + rowH * 0.45f
                    && b.height() <= rowH * 1.05f
                    && b.width() <= rowH * 1.05f;
        }

        // Stage 0: Pre-detect multi-stroke structural boxes / straight timelines & right-margin gaps,
        // and identify protected horizontal text rows (prevents cursive f/g/y contagion).
        boolean[] isStructuralLine = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (isForcedTask[i] || inGutter[i]) continue;
            InkStroke s = valid.get(i);
            RectF b = allBounds[i];
            float w = b.width();
            float h = b.height();
            float diag = (float) Math.hypot(w, h);
            float pathLen = s.getPathLength();
            float linearity = diag > 1f ? (pathLen / diag) : 99f;

            // Wide horizontal timeline axis / divider / wireframe bar
            boolean wideAxis = w > rowH * 2.15f && h < rowH * 0.88f && linearity < 1.24f;
            // Tall straight vertical bar / bracket edge
            boolean tallAxis = h > rowH * 1.20f && w < rowH * 0.55f && linearity < 1.24f;
            if (wideAxis || tallAxis) {
                isStructuralLine[i] = true;
            }
        }

        // Detect multi-stroke open boxes / L-corner frames (2..4 nearby angular/straight strokes)
        boolean[] isMultiStrokeBox = detectMultiStrokeBoxes(valid, allBounds, isForcedTask, inGutter, rowH);

        // Pre-protect horizontal text rows (collinear words anchored left/with tight horizontal spacing)
        boolean[] protectedTextRow = detectProtectedTextRows(
                valid, allBounds, isForcedTask, isDiagramSeed, inGutter, isStructuralLine, isMultiStrokeBox,
                rowH, checkboxMarginX
        );

        // Stage 1: Identify geometric diagram seed strokes.
        for (int i = 0; i < n; i++) {
            if (isForcedTask[i] || isDiagramSeed[i] || inGutter[i]) continue;

            InkStroke s = valid.get(i);
            RectF b = allBounds[i];
            float h = b.height();
            float w = b.width();

            if (isStructuralLine[i] || isMultiStrokeBox[i]) {
                isDiagramSeed[i] = true;
                continue;
            }

            // Large enclosed box / circle / frame larger than handwritten letters
            boolean isLargeClosedShape = s.isClosedLoop()
                    && (h > rowH * 0.82f || w > rowH * 1.15f)
                    && s.getArea() > (rowH * 0.80f) * (rowH * 0.80f);

            // Tall stroke threshold: 1.65x rowH when sitting inline in a protected text row
            // (protects cursive f/g/y/l), vs 1.30x rowH when isolated outside a text row.
            float tallLimit = protectedTextRow[i] ? (rowH * 1.65f) : (rowH * 1.30f);
            boolean isTallDiagramStroke = h > tallLimit;

            // Diagonal arrow/connector spanning significant vertical & horizontal delta (outside text row)
            boolean isDiagonalConnector = !protectedTextRow[i]
                    && h > rowH * 0.92f && w > rowH * 0.92f
                    && s.getPathLength() > rowH * 1.55f;

            if (isTallDiagramStroke || isLargeClosedShape || isDiagonalConnector) {
                isDiagramSeed[i] = true;
            }
        }

        // Stage 1b: Detect isolated right-margin sketch clusters (separated by >1.25x rowH gap
        // to the right of a text row on the same horizontal band, past marginX + 3.4 * rowH).
        detectRightMarginSketches(
                valid, allBounds, isForcedTask, isDiagramSeed, protectedTextRow, inGutter,
                rowH, checkboxMarginX
        );

        System.arraycopy(isDiagramSeed, 0, isDiagramStroke, 0, n);

        // Build Stage-1 seed cluster bounding boxes so Stage-2 region grow cannot chain-react
        // word-by-word across an entire handwritten task line.
        List<RectF> seedClusterBounds = buildSeedClusterBounds(allBounds, isDiagramSeed, rowH);

        // Stage 2: Bounded region-grow (max 2 hops) strictly within Stage-1 seed neighborhoods.
        float growRadius = rowH * 0.36f;
        for (int hop = 0; hop < 2; hop++) {
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                if (isDiagramStroke[i] || isForcedTask[i] || inGutter[i]) continue;
                RectF cb = allBounds[i];

                for (RectF seedBox : seedClusterBounds) {
                    boolean strictlyInside = cb.left >= seedBox.left - rowH * 0.14f
                            && cb.right <= seedBox.right + rowH * 0.14f
                            && cb.top >= seedBox.top - rowH * 0.14f
                            && cb.bottom <= seedBox.bottom + rowH * 0.14f;

                    // Protected horizontal text rows are NEVER swallowed unless strictly inside a diagram box
                    if (protectedTextRow[i] && !strictlyInside) {
                        continue;
                    }

                    float distToSeed = rectEdgeDistance(cb, seedBox);
                    if (strictlyInside || (distToSeed <= growRadius && cb.width() < rowH * 2.8f)) {
                        isDiagramStroke[i] = true;
                        seedBox.union(cb);
                        changed = true;
                        break;
                    }
                }
            }
            if (!changed) break;
        }

        // Stage 3: Cluster diagram strokes via Union-Find into distinct DiagramClusters.
        List<Integer> diagramIndices = new ArrayList<>();
        List<InkStroke> taskCandidateStrokes = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (isDiagramStroke[i]) {
                diagramIndices.add(i);
            } else {
                taskCandidateStrokes.add(valid.get(i));
            }
        }

        List<DiagramCluster> diagrams = buildDiagramClusters(valid, diagramIndices, rowH);

        // Stage 4: Group remaining strokes into horizontal TaskLineClusters.
        List<TaskLineCluster> taskLines = buildTaskLineClusters(
                taskCandidateStrokes,
                rowH,
                checkboxMarginX
        );

        return new ClassificationResult(taskLines, diagrams, valid.size());
    }

    /**
     * Applies a manual tag ("task", "diagram", or null for auto) to all strokes intersecting lassoRect.
     */
    public static int applyManualTagToRegion(List<InkStroke> strokes, RectF lassoRect, String tag) {
        if (strokes == null || lassoRect == null) return 0;
        int count = 0;
        for (InkStroke s : strokes) {
            if (s != null && RectF.intersects(s.getBounds(), lassoRect)) {
                s.setManualTag(tag);
                count++;
            }
        }
        return count;
    }

    /**
     * Applies a manual tag ("task", "diagram", or null) directly to a specific cluster of strokes.
     */
    public static int applyManualTagToStrokes(List<InkStroke> clusterStrokes, String tag) {
        if (clusterStrokes == null) return 0;
        int count = 0;
        for (InkStroke s : clusterStrokes) {
            if (s != null) {
                s.setManualTag(tag);
                count++;
            }
        }
        return count;
    }

    private static boolean[] detectMultiStrokeBoxes(
            List<InkStroke> strokes,
            RectF[] allBounds,
            boolean[] isForcedTask,
            boolean[] inGutter,
            float rowH
    ) {
        int n = strokes.size();
        boolean[] out = new boolean[n];
        // Identify geometric/angular strokes (low stroke curvature relative to span, e.g. L-brackets,
        // box edges, straight segments, timeline ticks).
        boolean[] angular = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (isForcedTask[i] || inGutter[i]) continue;
            InkStroke s = strokes.get(i);
            RectF b = allBounds[i];
            float span = (float) Math.hypot(b.width(), b.height());
            if (span < rowH * 0.45f) continue;
            float pathLen = s.getPathLength();
            // L-shaped 2-edge stroke has pathLen / diag ~ 1.3..1.45; straight edge ~ 1.0..1.18
            float ratio = span > 1f ? (pathLen / span) : 99f;
            if (ratio <= 1.52f && (b.width() >= rowH * 0.5f || b.height() >= rowH * 0.5f)) {
                angular[i] = true;
            }
        }

        // Union nearby angular strokes within 0.30 * rowH
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        float joinGap = rowH * 0.30f;

        for (int i = 0; i < n; i++) {
            if (!angular[i]) continue;
            for (int j = i + 1; j < n; j++) {
                if (!angular[j]) continue;
                if (rectEdgeDistance(allBounds[i], allBounds[j]) <= joinGap) {
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, List<Integer>> comps = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (!angular[i]) continue;
            int r = find(parent, i);
            List<Integer> list = comps.get(r);
            if (list == null) {
                list = new ArrayList<>();
                comps.put(r, list);
            }
            list.add(i);
        }

        for (List<Integer> comp : comps.values()) {
            if (comp.size() < 2) continue;
            RectF u = new RectF(allBounds[comp.get(0)]);
            float totalPath = 0f;
            for (int idx : comp) {
                u.union(allBounds[idx]);
                totalPath += strokes.get(idx).getPathLength();
            }
            float w = u.width();
            float h = u.height();
            float area = Math.max(1f, w) * Math.max(1f, h);
            float perim = 2f * (w + h);
            // Multi-stroke box/wireframe: combined area > (0.78*rowH)^2 and total ink length matches
            // perimeter/timeline structure (not tiny letters)
            boolean boxLike = area > (rowH * 0.78f) * (rowH * 0.78f)
                    && h >= rowH * 0.58f
                    && w >= rowH * 0.75f
                    && totalPath >= perim * 0.68f;
            boolean wideWireframe = w > rowH * 2.1f && h >= rowH * 0.45f && totalPath >= w * 1.15f;
            if (boxLike || wideWireframe) {
                for (int idx : comp) {
                    out[idx] = true;
                }
            }
        }
        return out;
    }

    private static boolean[] detectProtectedTextRows(
            List<InkStroke> strokes,
            RectF[] allBounds,
            boolean[] isForcedTask,
            boolean[] isDiagramSeed,
            boolean[] inGutter,
            boolean[] isStructuralLine,
            boolean[] isMultiStrokeBox,
            float rowH,
            float checkboxMarginX
    ) {
        int n = strokes.size();
        boolean[] protectedFlags = new boolean[n];

        // Collect non-diagram, non-structural strokes with reasonable text height (<= 1.65 * rowH)
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (isDiagramSeed[i] || isStructuralLine[i] || isMultiStrokeBox[i]) continue;
            InkStroke s = strokes.get(i);
            RectF b = allBounds[i];
            if (!isForcedTask[i] && !inGutter[i]) {
                if (b.height() > rowH * 1.65f) continue;
                if (s.isClosedLoop() && s.getArea() > (rowH * 0.80f) * (rowH * 0.80f)) continue;
            }
            candidates.add(i);
        }

        Collections.sort(candidates, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                int cy = Float.compare(allBounds[a].centerY(), allBounds[b].centerY());
                return cy != 0 ? cy : Float.compare(allBounds[a].left, allBounds[b].left);
            }
        });

        // Cluster vertically into provisional horizontal bands
        List<List<Integer>> bands = new ArrayList<>();
        List<Float> bandY = new ArrayList<>();
        float bandTol = rowH * 0.48f;

        for (int idx : candidates) {
            float cy = allBounds[idx].centerY();
            int best = -1;
            float bestD = Float.MAX_VALUE;
            for (int r = 0; r < bands.size(); r++) {
                float d = Math.abs(cy - bandY.get(r));
                if (d <= bandTol && d < bestD) {
                    bestD = d;
                    best = r;
                }
            }
            if (best < 0) {
                List<Integer> nr = new ArrayList<>();
                nr.add(idx);
                bands.add(nr);
                bandY.add(cy);
            } else {
                List<Integer> row = bands.get(best);
                row.add(idx);
                float sum = 0f;
                for (int k : row) sum += allBounds[k].centerY();
                bandY.set(best, sum / row.size());
            }
        }

        // Split each band horizontally at large gaps (> 1.15 * rowH) so right-margin sketches aren't
        // falsely protected as part of a left-side sentence.
        float maxWordGap = rowH * 1.15f;
        for (List<Integer> band : bands) {
            Collections.sort(band, new Comparator<Integer>() {
                @Override
                public int compare(Integer a, Integer b) {
                    return Float.compare(allBounds[a].left, allBounds[b].left);
                }
            });

            List<List<Integer>> runs = new ArrayList<>();
            List<Integer> currentRun = new ArrayList<>();
            float runRight = -Float.MAX_VALUE;
            for (int idx : band) {
                RectF b = allBounds[idx];
                if (currentRun.isEmpty()) {
                    currentRun.add(idx);
                    runRight = b.right;
                } else if (b.left - runRight <= maxWordGap) {
                    currentRun.add(idx);
                    if (b.right > runRight) runRight = b.right;
                } else {
                    runs.add(currentRun);
                    currentRun = new ArrayList<>();
                    currentRun.add(idx);
                    runRight = b.right;
                }
            }
            if (!currentRun.isEmpty()) runs.add(currentRun);

            boolean bandHasLeftTextRun = false;
            for (List<Integer> run : runs) {
                boolean hasGutter = false;
                int normalHeightCount = 0;
                RectF runBounds = new RectF(allBounds[run.get(0)]);
                for (int idx : run) {
                    runBounds.union(allBounds[idx]);
                    if (inGutter[idx]) hasGutter = true;
                    if (allBounds[idx].height() <= rowH * 1.18f) normalHeightCount++;
                }
                boolean startsNearLeft = runBounds.left <= checkboxMarginX + rowH * 2.5f;
                boolean isIsolatedRightMarginRun = bandHasLeftTextRun
                        && runBounds.left >= checkboxMarginX + rowH * 3.4f;
                boolean looksLikeTextRun = !isIsolatedRightMarginRun && (
                        (hasGutter && run.size() >= 2)
                        || (run.size() >= 2 && normalHeightCount >= 2 && startsNearLeft)
                        || (run.size() >= 3 && normalHeightCount >= 2 && runBounds.width() > rowH * 1.2f)
                );
                if (looksLikeTextRun) {
                    bandHasLeftTextRun = true;
                    for (int idx : run) {
                        protectedFlags[idx] = true;
                    }
                }
            }
        }

        return protectedFlags;
    }

    private static void detectRightMarginSketches(
            List<InkStroke> strokes,
            RectF[] allBounds,
            boolean[] isForcedTask,
            boolean[] isDiagramSeed,
            boolean[] protectedTextRow,
            boolean[] inGutter,
            float rowH,
            float checkboxMarginX
    ) {
        int n = strokes.size();
        float rightZoneMinX = checkboxMarginX + rowH * 3.4f;
        float separationGap = rowH * 1.20f;

        // Gather un-protected right-margin candidates
        List<Integer> rightCands = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (isForcedTask[i] || isDiagramSeed[i] || protectedTextRow[i] || inGutter[i]) continue;
            if (allBounds[i].left >= rightZoneMinX) {
                rightCands.add(i);
            }
        }
        if (rightCands.isEmpty()) return;

        // Cluster nearby right-margin strokes together
        int m = rightCands.size();
        int[] parent = new int[m];
        for (int i = 0; i < m; i++) parent[i] = i;
        for (int i = 0; i < m; i++) {
            for (int j = i + 1; j < m; j++) {
                if (rectEdgeDistance(allBounds[rightCands.get(i)], allBounds[rightCands.get(j)]) <= rowH * 0.65f) {
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, List<Integer>> groups = new HashMap<>();
        for (int i = 0; i < m; i++) {
            int r = find(parent, i);
            List<Integer> g = groups.get(r);
            if (g == null) {
                g = new ArrayList<>();
                groups.put(r, g);
            }
            g.add(rightCands.get(i));
        }

        for (List<Integer> grp : groups.values()) {
            RectF gb = new RectF(allBounds[grp.get(0)]);
            for (int idx : grp) gb.union(allBounds[idx]);

            // Check if there is a left-side text stroke on the same vertical band separated by > separationGap
            boolean hasLeftTextOnBand = false;
            float minLeftGap = Float.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                if (!protectedTextRow[i] && !isForcedTask[i]) continue;
                RectF tb = allBounds[i];
                boolean overlapsY = tb.bottom >= gb.top - rowH * 0.45f && tb.top <= gb.bottom + rowH * 0.45f;
                if (overlapsY && tb.right < gb.left) {
                    hasLeftTextOnBand = true;
                    float gap = gb.left - tb.right;
                    if (gap < minLeftGap) minLeftGap = gap;
                }
            }

            if (hasLeftTextOnBand && minLeftGap >= separationGap) {
                for (int idx : grp) {
                    isDiagramSeed[idx] = true;
                }
            }
        }
    }

    private static List<RectF> buildSeedClusterBounds(RectF[] allBounds, boolean[] isDiagramSeed, float rowH) {
        List<Integer> seeds = new ArrayList<>();
        for (int i = 0; i < isDiagramSeed.length; i++) {
            if (isDiagramSeed[i]) seeds.add(i);
        }
        if (seeds.isEmpty()) return Collections.emptyList();

        int m = seeds.size();
        int[] parent = new int[m];
        for (int i = 0; i < m; i++) parent[i] = i;
        for (int i = 0; i < m; i++) {
            for (int j = i + 1; j < m; j++) {
                if (rectEdgeDistance(allBounds[seeds.get(i)], allBounds[seeds.get(j)]) <= rowH * 1.15f) {
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, RectF> boxes = new HashMap<>();
        for (int i = 0; i < m; i++) {
            int r = find(parent, i);
            RectF existing = boxes.get(r);
            RectF sb = allBounds[seeds.get(i)];
            if (existing == null) {
                boxes.put(r, new RectF(sb));
            } else {
                existing.union(sb);
            }
        }
        return new ArrayList<>(boxes.values());
    }

    private static List<DiagramCluster> buildDiagramClusters(
            List<InkStroke> allStrokes,
            List<Integer> diagramIndices,
            float rowH
    ) {
        if (diagramIndices.isEmpty()) return Collections.emptyList();
        int m = diagramIndices.size();
        int[] parent = new int[m];
        for (int i = 0; i < m; i++) parent[i] = i;

        float mergeGap = rowH * 1.15f;
        for (int i = 0; i < m; i++) {
            InkStroke si = allStrokes.get(diagramIndices.get(i));
            RectF bi = si.getBounds();
            for (int j = i + 1; j < m; j++) {
                InkStroke sj = allStrokes.get(diagramIndices.get(j));
                if (si.getSampleHint() != null && sj.getSampleHint() != null
                        && !si.getSampleHint().equals(sj.getSampleHint())) {
                    continue;
                }
                RectF bj = sj.getBounds();
                if (rectEdgeDistance(bi, bj) <= mergeGap) {
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, List<InkStroke>> grouped = new HashMap<>();
        for (int i = 0; i < m; i++) {
            int root = find(parent, i);
            List<InkStroke> bucket = grouped.get(root);
            if (bucket == null) {
                bucket = new ArrayList<>();
                grouped.put(root, bucket);
            }
            bucket.add(allStrokes.get(diagramIndices.get(i)));
        }

        List<List<InkStroke>> sortedGroups = new ArrayList<>(grouped.values());
        Collections.sort(sortedGroups, new Comparator<List<InkStroke>>() {
            @Override
            public int compare(List<InkStroke> a, List<InkStroke> b) {
                RectF ba = unionBounds(a);
                RectF bb = unionBounds(b);
                int cy = Float.compare(ba.centerY(), bb.centerY());
                return cy != 0 ? cy : Float.compare(ba.left, bb.left);
            }
        });

        List<DiagramCluster> clusters = new ArrayList<>();
        for (int idx = 0; idx < sortedGroups.size(); idx++) {
            List<InkStroke> grp = sortedGroups.get(idx);
            RectF bounds = unionBounds(grp);
            String hint = firstNonNullHint(grp);
            String kind = inferDiagramKind(grp, bounds, rowH);
            clusters.add(new DiagramCluster(
                    idx,
                    "diagram_" + (idx + 1),
                    grp,
                    bounds,
                    kind,
                    hint
            ));
        }
        return clusters;
    }

    private static String inferDiagramKind(List<InkStroke> grp, RectF bounds, float rowH) {
        int closedCount = 0;
        for (InkStroke s : grp) {
            if (s.isClosedLoop()) closedCount++;
        }
        float aspect = bounds.width() / Math.max(1f, bounds.height());
        if (closedCount >= 2 && aspect > 1.3f) {
            return "flowchart";
        }
        if (closedCount >= 1 && grp.size() >= 3) {
            return "diagram";
        }
        if (bounds.height() > rowH * 2.0f) {
            return "schematic";
        }
        if (aspect > 2.8f && grp.size() >= 2) {
            return "wireframe";
        }
        return "sketch";
    }

    private static List<TaskLineCluster> buildTaskLineClusters(
            List<InkStroke> strokes,
            float rowH,
            float checkboxMarginX
    ) {
        if (strokes.isEmpty()) return Collections.emptyList();

        List<InkStroke> sorted = new ArrayList<>(strokes);
        Collections.sort(sorted, new Comparator<InkStroke>() {
            @Override
            public int compare(InkStroke a, InkStroke b) {
                int cy = Float.compare(a.getCenterY(), b.getCenterY());
                return cy != 0 ? cy : Float.compare(a.getBounds().left, b.getBounds().left);
            }
        });

        List<List<InkStroke>> rows = new ArrayList<>();
        List<Float> rowCenters = new ArrayList<>();
        float rowTolerance = rowH * 0.56f;

        for (InkStroke s : sorted) {
            float cy = s.getCenterY();
            int bestRow = -1;
            float bestDist = Float.MAX_VALUE;
            for (int r = 0; r < rows.size(); r++) {
                float dist = Math.abs(cy - rowCenters.get(r));
                String rowHint = firstNonNullHint(rows.get(r));
                if (rowHint != null && s.getSampleHint() != null && !rowHint.equals(s.getSampleHint())) {
                    continue;
                }
                if (dist <= rowTolerance && dist < bestDist) {
                    bestDist = dist;
                    bestRow = r;
                }
            }
            if (bestRow == -1) {
                List<InkStroke> newRow = new ArrayList<>();
                newRow.add(s);
                rows.add(newRow);
                rowCenters.add(cy);
            } else {
                List<InkStroke> target = rows.get(bestRow);
                target.add(s);
                float sumY = 0f;
                for (InkStroke item : target) sumY += item.getCenterY();
                rowCenters.set(bestRow, sumY / target.size());
            }
        }

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) order.add(i);
        Collections.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return Float.compare(rowCenters.get(a), rowCenters.get(b));
            }
        });

        List<TaskLineCluster> result = new ArrayList<>();
        for (int outIdx = 0; outIdx < order.size(); outIdx++) {
            List<InkStroke> rowStrokes = rows.get(order.get(outIdx));
            Collections.sort(rowStrokes, new Comparator<InkStroke>() {
                @Override
                public int compare(InkStroke a, InkStroke b) {
                    return Float.compare(a.getBounds().left, b.getBounds().left);
                }
            });

            RectF bounds = unionBounds(rowStrokes);
            boolean hasCheckbox = false;
            boolean isChecked = false;
            int gutterStrokes = 0;
            List<InkStroke> textStrokes = new ArrayList<>();

            for (InkStroke s : rowStrokes) {
                RectF sb = s.getBounds();
                boolean inGutter = sb.centerX() <= checkboxMarginX + rowH * 0.35f
                        && sb.width() <= rowH * 1.1f && sb.height() <= rowH * 1.1f;
                if (inGutter) {
                    hasCheckbox = true;
                    gutterStrokes++;
                } else {
                    textStrokes.add(s);
                }
            }

            if (hasCheckbox && gutterStrokes >= 2) {
                isChecked = true;
            }

            int wordCount = estimateWordCount(textStrokes.isEmpty() ? rowStrokes : textStrokes, rowH);
            String hint = firstNonNullHint(rowStrokes);

            result.add(new TaskLineCluster(
                    outIdx,
                    rowStrokes,
                    bounds,
                    hasCheckbox,
                    isChecked,
                    wordCount,
                    hint
            ));
        }

        return result;
    }

    private static int estimateWordCount(List<InkStroke> sortedLeftToRight, float rowH) {
        if (sortedLeftToRight.isEmpty()) return 0;
        int words = 1;
        float wordGapThreshold = Math.max(14f, rowH * 0.38f);
        float prevRight = sortedLeftToRight.get(0).getBounds().right;
        for (int i = 1; i < sortedLeftToRight.size(); i++) {
            RectF b = sortedLeftToRight.get(i).getBounds();
            if (b.left - prevRight > wordGapThreshold) {
                words++;
            }
            if (b.right > prevRight) {
                prevRight = b.right;
            }
        }
        return words;
    }

    private static String firstNonNullHint(List<InkStroke> list) {
        for (InkStroke s : list) {
            if (s.getSampleHint() != null && !s.getSampleHint().isEmpty()) {
                return s.getSampleHint();
            }
        }
        return null;
    }

    public static RectF unionBounds(List<InkStroke> list) {
        RectF out = new RectF();
        boolean first = true;
        for (InkStroke s : list) {
            if (s == null || s.isEmpty()) continue;
            if (first) {
                out.set(s.getBounds());
                first = false;
            } else {
                out.union(s.getBounds());
            }
        }
        return out;
    }

    public static float rectEdgeDistance(RectF a, RectF b) {
        float dx = 0f;
        if (a.right < b.left) dx = b.left - a.right;
        else if (b.right < a.left) dx = a.left - b.right;

        float dy = 0f;
        if (a.bottom < b.top) dy = b.top - a.bottom;
        else if (b.bottom < a.top) dy = a.top - b.bottom;

        return (float) Math.hypot(dx, dy);
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra != rb) parent[ra] = rb;
    }
}
