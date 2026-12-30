package com.daylight.solos.contextual.ink;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Matches every detected {@link StrokeClassifier.DiagramCluster} to the spatially closest
 * {@link StrokeClassifier.TaskLineCluster} using right-margin vertical alignment + notebook
 * parent-above indentation rules, and renders crisp 8-bit grayscale PNG crops.
 *
 * Wave 2 upgrades:
 * - Right-margin vertical alignment scoring (short tasks no longer penalized for trailing whitespace).
 * - Indented notebook sub-sketch parent-above affinity when sitting between two tasks.
 * - Mutable 1-tap {@link DiagramAttachment#rebindToTask} for instant human-in-the-loop correction.
 * - Deferred disk writes (in-memory during staging; persisted & pruned to max 50 PNGs on commit).
 */
public final class SpatialDiagramMatcher {

    public static final int MAX_ARCHIVED_PNGS = 50;
    /** Default max spatial attachment cutoff on 1x baseline (42-44px row spacing). */
    public static final float DEFAULT_MAX_ATTACH_DISTANCE_PX = 280f;

    public static final class DiagramAttachment {
        public final String diagramId;
        public final int diagramIndex;
        public int matchedTaskIndex; // -1 if unattached; mutable for 1-tap re-assign
        public float distancePx;
        public float connectorFromX;
        public float connectorFromY;
        public float connectorToX;
        public float connectorToY;
        public final String label;
        public final RectF sourceBounds;
        public final int widthPx;
        public final int heightPx;
        public File pngFile;      // null during in-memory staging; populated on commit
        public final byte[] pngBytes;
        public Bitmap previewBitmap;

        public DiagramAttachment(
                String diagramId,
                int diagramIndex,
                int matchedTaskIndex,
                float distancePx,
                float connectorFromX,
                float connectorFromY,
                float connectorToX,
                float connectorToY,
                String label,
                RectF sourceBounds,
                int widthPx,
                int heightPx,
                File pngFile,
                byte[] pngBytes,
                Bitmap previewBitmap
        ) {
            this.diagramId = diagramId;
            this.diagramIndex = diagramIndex;
            this.matchedTaskIndex = matchedTaskIndex;
            this.distancePx = distancePx;
            this.connectorFromX = connectorFromX;
            this.connectorFromY = connectorFromY;
            this.connectorToX = connectorToX;
            this.connectorToY = connectorToY;
            this.label = label;
            this.sourceBounds = new RectF(sourceBounds);
            this.widthPx = widthPx;
            this.heightPx = heightPx;
            this.pngFile = pngFile;
            this.pngBytes = pngBytes;
            this.previewBitmap = previewBitmap;
        }

        /**
         * Re-assigns this diagram to another task index (or -1 to detach) and updates the
         * spatial proximity connector endpoints and distance instantaneously.
         */
        public void rebindToTask(int newTaskIndex, List<StrokeClassifier.TaskLineCluster> taskLines) {
            this.matchedTaskIndex = newTaskIndex;
            if (newTaskIndex < 0 || taskLines == null) {
                this.distancePx = 0f;
                this.connectorFromX = sourceBounds.centerX();
                this.connectorFromY = sourceBounds.centerY();
                this.connectorToX = sourceBounds.centerX();
                this.connectorToY = sourceBounds.centerY();
                return;
            }
            for (StrokeClassifier.TaskLineCluster task : taskLines) {
                if (task.lineIndex == newTaskIndex) {
                    this.distancePx = StrokeClassifier.rectEdgeDistance(sourceBounds, task.bounds);
                    float[] pts = computeConnectorEndpoints(sourceBounds, task.bounds);
                    this.connectorFromX = pts[0];
                    this.connectorFromY = pts[1];
                    this.connectorToX = pts[2];
                    this.connectorToY = pts[3];
                    return;
                }
            }
        }

        /** Writes PNG bytes to disk on commit (deferred from interactive preview). */
        public File persistPngToDir(File outputDir, long batchTs) {
            if (outputDir == null || pngBytes == null || pngBytes.length == 0) return pngFile;
            if (pngFile != null && pngFile.exists()) return pngFile;
            if (!outputDir.exists()) outputDir.mkdirs();
            File outFile = new File(outputDir, "ink_diagram_" + batchTs + "_" + (diagramIndex + 1) + ".png");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(pngBytes);
                fos.flush();
                this.pngFile = outFile;
                pruneOldDiagramPngs(outputDir, MAX_ARCHIVED_PNGS);
            } catch (IOException ignored) {
            }
            return pngFile;
        }

        public void recycleBitmap() {
            if (previewBitmap != null && !previewBitmap.isRecycled()) {
                previewBitmap.recycle();
            }
            previewBitmap = null;
        }
    }

    private SpatialDiagramMatcher() {}

    /**
     * Pairs each diagram to its spatially closest task line and renders an in-memory 8-bit
     * grayscale PNG crop. Pass {@code outputDir = null} during interactive staging to avoid
     * writing orphaned PNG files on disk; call {@link DiagramAttachment#persistPngToDir} on commit.
     */
    public static List<DiagramAttachment> matchAndCrop(
            List<StrokeClassifier.TaskLineCluster> taskLines,
            List<StrokeClassifier.DiagramCluster> diagrams,
            int paddingPx,
            File outputDir
    ) {
        return matchAndCrop(taskLines, diagrams, paddingPx, outputDir, 44f);
    }

    public static List<DiagramAttachment> matchAndCrop(
            List<StrokeClassifier.TaskLineCluster> taskLines,
            List<StrokeClassifier.DiagramCluster> diagrams,
            int paddingPx,
            File outputDir,
            float lineSpacingPx
    ) {
        return matchAndCrop(
                taskLines,
                diagrams,
                paddingPx,
                outputDir,
                lineSpacingPx,
                defaultMaxAttachDistancePx(lineSpacingPx)
        );
    }

    public static List<DiagramAttachment> matchAndCrop(
            List<StrokeClassifier.TaskLineCluster> taskLines,
            List<StrokeClassifier.DiagramCluster> diagrams,
            int paddingPx,
            File outputDir,
            float lineSpacingPx,
            float maxAttachDistancePx
    ) {
        if (diagrams == null || diagrams.isEmpty()) {
            return Collections.emptyList();
        }

        if (outputDir != null && !outputDir.exists()) {
            outputDir.mkdirs();
        }

        List<DiagramAttachment> attachments = new ArrayList<>();
        long batchTs = System.currentTimeMillis();

        for (StrokeClassifier.DiagramCluster diagram : diagrams) {
            int bestTaskIndex = findClosestTaskIndex(
                    diagram.bounds,
                    taskLines,
                    lineSpacingPx,
                    maxAttachDistancePx
            );
            float bestEuclideanDist = 0f;
            float[] bestConnector = new float[]{
                    diagram.bounds.centerX(), diagram.bounds.centerY(),
                    diagram.bounds.centerX(), diagram.bounds.centerY()
            };

            if (bestTaskIndex >= 0 && taskLines != null) {
                for (StrokeClassifier.TaskLineCluster task : taskLines) {
                    if (task.lineIndex == bestTaskIndex) {
                        bestEuclideanDist = StrokeClassifier.rectEdgeDistance(diagram.bounds, task.bounds);
                        bestConnector = computeConnectorEndpoints(diagram.bounds, task.bounds);
                        break;
                    }
                }
            }

            String label = deriveDiagramLabel(diagram);
            CroppedPng crop = renderDiagramPng(diagram, Math.max(12, paddingPx), outputDir, batchTs);

            attachments.add(new DiagramAttachment(
                    diagram.id,
                    diagram.diagramIndex,
                    bestTaskIndex,
                    bestEuclideanDist,
                    bestConnector[0],
                    bestConnector[1],
                    bestConnector[2],
                    bestConnector[3],
                    label,
                    diagram.bounds,
                    crop.widthPx,
                    crop.heightPx,
                    crop.file,
                    crop.bytes,
                    crop.bitmap
            ));
        }

        if (outputDir != null) {
            pruneOldDiagramPngs(outputDir, MAX_ARCHIVED_PNGS);
        }

        return attachments;
    }

    /**
     * Computes density/row-scaled max attachment cutoff (280px on 1x baseline; scales proportionally
     * when lineSpacingPx reflects HiDPI pixel coordinates).
     */
    public static float defaultMaxAttachDistancePx(float lineSpacingPx) {
        float rowH = Math.max(24f, lineSpacingPx);
        if (rowH <= 44f) {
            return DEFAULT_MAX_ATTACH_DISTANCE_PX;
        }
        return DEFAULT_MAX_ATTACH_DISTANCE_PX * (rowH / 42f);
    }

    /**
     * Pure spatial matching without Bitmap rendering (safe for headless JVM unit tests).
     */
    public static int findClosestTaskIndex(
            RectF diagramBounds,
            List<StrokeClassifier.TaskLineCluster> taskLines
    ) {
        return findClosestTaskIndex(diagramBounds, taskLines, 44f, DEFAULT_MAX_ATTACH_DISTANCE_PX);
    }

    /**
     * Notebook-aware spatial proximity matcher with default row-scaled max-distance cutoff.
     */
    public static int findClosestTaskIndex(
            RectF diagramBounds,
            List<StrokeClassifier.TaskLineCluster> taskLines,
            float lineSpacingPx
    ) {
        return findClosestTaskIndex(
                diagramBounds,
                taskLines,
                lineSpacingPx,
                defaultMaxAttachDistancePx(lineSpacingPx)
        );
    }

    /**
     * Notebook-aware spatial proximity matcher:
     * 1) Enforces a strict {@code maxAttachDistancePx} cutoff (Astra #221 fix) so distant sketches
     *    remain cleanly unattached ({@code -1}) instead of binding to unrelated tasks far away.
     * 2) Right-margin band sketches overlapping tasks vertically score primarily by top-edge
     *    and center-Y alignment (discounting horizontal whitespace after short task titles).
     * 3) Diagrams nestled vertically between a parent task above and the next task below favor
     *    the parent task above ({@code 0.68x} vs {@code 1.35x} for the task below) matching natural notebook flow.
     */
    public static int findClosestTaskIndex(
            RectF diagramBounds,
            List<StrokeClassifier.TaskLineCluster> taskLines,
            float lineSpacingPx,
            float maxAttachDistancePx
    ) {
        if (diagramBounds == null || taskLines == null || taskLines.isEmpty()) return -1;
        float rowH = Math.max(24f, lineSpacingPx);
        float maxDist = maxAttachDistancePx > 0f ? maxAttachDistancePx : defaultMaxAttachDistancePx(rowH);

        // Check if diagram sits in the right margin overlapping >= 1 eligible task vertically
        boolean hasRightMarginOverlap = false;
        for (StrokeClassifier.TaskLineCluster task : taskLines) {
            if (StrokeClassifier.rectEdgeDistance(diagramBounds, task.bounds) > maxDist) continue;
            boolean inRightMargin = diagramBounds.left >= task.bounds.right - rowH * 0.4f;
            boolean overlapsBand = diagramBounds.top <= task.bounds.bottom + 12f
                    && diagramBounds.bottom >= task.bounds.top - 12f;
            if (inRightMargin && overlapsBand) {
                hasRightMarginOverlap = true;
                break;
            }
        }

        // Check if diagram sits vertically between an immediately-above task and immediately-below task
        boolean hasAboveTask = false;
        boolean hasBelowTask = false;
        for (StrokeClassifier.TaskLineCluster task : taskLines) {
            if (task.bounds.bottom <= diagramBounds.top + 8f
                    && (diagramBounds.top - task.bounds.bottom) <= rowH * 1.35f) {
                hasAboveTask = true;
            }
            if (task.bounds.top >= diagramBounds.bottom - 8f
                    && (task.bounds.top - diagramBounds.bottom) <= rowH * 1.35f) {
                hasBelowTask = true;
            }
        }
        boolean sandwichedBetweenTasks = hasAboveTask && hasBelowTask && !hasRightMarginOverlap;

        int bestIdx = -1;
        float bestScore = Float.MAX_VALUE;
        for (StrokeClassifier.TaskLineCluster task : taskLines) {
            float edgeDist = StrokeClassifier.rectEdgeDistance(diagramBounds, task.bounds);
            if (edgeDist > maxDist) {
                continue;
            }

            float score;
            boolean inRightMargin = diagramBounds.left >= task.bounds.right - rowH * 0.4f;
            boolean overlapsBand = diagramBounds.top <= task.bounds.bottom + 12f
                    && diagramBounds.bottom >= task.bounds.top - 12f;

            if (hasRightMarginOverlap && inRightMargin && overlapsBand) {
                float topAlign = Math.abs(diagramBounds.top - task.bounds.top);
                float centerAlign = Math.abs(diagramBounds.centerY() - task.bounds.centerY());
                float dxGap = Math.max(0f, diagramBounds.left - task.bounds.right);
                score = (0.65f * topAlign + 0.35f * centerAlign) + 0.14f * dxGap;
            } else {
                float dyCenter = diagramBounds.centerY() - task.bounds.centerY();
                float dxGap = horizontalGap(diagramBounds, task.bounds);
                score = edgeDist;

                if (sandwichedBetweenTasks) {
                    boolean taskIsAbove = task.bounds.centerY() < diagramBounds.centerY();
                    boolean indentedUnder = diagramBounds.left >= task.bounds.left - rowH * 0.5f;
                    if (taskIsAbove && indentedUnder) {
                        score *= 0.68f;
                    } else if (!taskIsAbove) {
                        score *= 1.35f;
                    }
                } else if (dyCenter > 0f) {
                    score *= 0.85f; // natural directly-below affinity
                }
                score += dxGap * 0.04f + Math.abs(dyCenter) * 0.02f;
            }

            if (score < bestScore) {
                bestScore = score;
                bestIdx = task.lineIndex;
            }
        }
        return bestIdx;
    }

    public static void pruneOldDiagramPngs(File outputDir, int maxKeep) {
        if (outputDir == null || !outputDir.isDirectory() || maxKeep <= 0) return;
        File[] files = outputDir.listFiles();
        if (files == null) return;
        List<File> pngs = new ArrayList<>();
        for (File f : files) {
            if (f.isFile() && f.getName().startsWith("ink_diagram_") && f.getName().endsWith(".png")) {
                pngs.add(f);
            }
        }
        if (pngs.size() <= maxKeep) return;
        Collections.sort(pngs, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        for (int i = maxKeep; i < pngs.size(); i++) {
            pngs.get(i).delete();
        }
    }

    private static float horizontalGap(RectF a, RectF b) {
        if (a.right < b.left) return b.left - a.right;
        if (b.right < a.left) return a.left - b.right;
        return 0f;
    }

    /** Computes closest anchor points on the edges of {@code fromRect} -> {@code toRect}. */
    public static float[] computeConnectorEndpoints(RectF fromRect, RectF toRect) {
        float fx = clamp(toRect.centerX(), fromRect.left, fromRect.right);
        float fy = clamp(toRect.centerY(), fromRect.top, fromRect.bottom);
        float tx = clamp(fx, toRect.left, toRect.right);
        float ty = clamp(fy, toRect.top, toRect.bottom);
        fx = clamp(tx, fromRect.left, fromRect.right);
        fy = clamp(ty, fromRect.top, fromRect.bottom);
        return new float[]{fx, fy, tx, ty};
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static String deriveDiagramLabel(StrokeClassifier.DiagramCluster diagram) {
        if (diagram.sampleHint != null && !diagram.sampleHint.trim().isEmpty()) {
            return diagram.sampleHint.trim();
        }
        String kind = diagram.geometricKind != null ? diagram.geometricKind : "sketch";
        String cap = kind.substring(0, 1).toUpperCase() + kind.substring(1);
        return cap + " #" + (diagram.diagramIndex + 1);
    }

    private static final class CroppedPng {
        final Bitmap bitmap;
        final byte[] bytes;
        final File file;
        final int widthPx;
        final int heightPx;

        CroppedPng(Bitmap bitmap, byte[] bytes, File file, int widthPx, int heightPx) {
            this.bitmap = bitmap;
            this.bytes = bytes;
            this.file = file;
            this.widthPx = widthPx;
            this.heightPx = heightPx;
        }
    }

    private static CroppedPng renderDiagramPng(
            StrokeClassifier.DiagramCluster diagram,
            int paddingPx,
            File outputDir,
            long batchTs
    ) {
        RectF b = diagram.bounds;
        int cropW = Math.max(96, Math.round(b.width()) + paddingPx * 2);
        int cropH = Math.max(72, Math.round(b.height()) + paddingPx * 2);

        float scale = 1.0f;
        int maxDim = 960;
        if (cropW > maxDim || cropH > maxDim) {
            scale = Math.min((float) maxDim / cropW, (float) maxDim / cropH);
            cropW = Math.max(64, Math.round(cropW * scale));
            cropH = Math.max(64, Math.round(cropH * scale));
        }

        Bitmap bmp = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        // Sol:OS paper-white background (--os-0)
        canvas.drawColor(0xFFFFFFFF);

        // Subtle Sol:OS dot grid (--os-300 @ faint alpha)
        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(0x30858585);
        int gridStep = Math.max(16, Math.round(20 * scale));
        for (int gx = gridStep; gx < cropW - 4; gx += gridStep) {
            for (int gy = gridStep; gy < cropH - 4; gy += gridStep) {
                canvas.drawCircle(gx, gy, 1.0f, dotPaint);
            }
        }

        canvas.save();
        canvas.scale(scale, scale);
        float offsetX = -b.left + paddingPx;
        float offsetY = -b.top + paddingPx;
        canvas.translate(offsetX, offsetY);

        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        for (InkStroke stroke : diagram.strokes) {
            drawStrokeToCanvas(canvas, stroke, strokePaint);
        }
        canvas.restore();

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2f);
        borderPaint.setColor(0xFFDCD5C9);
        canvas.drawRect(1f, 1f, cropW - 1f, cropH - 1f, borderPaint);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos);
        byte[] bytes = baos.toByteArray();

        File outFile = null;
        if (outputDir != null) {
            outFile = new File(outputDir, "ink_diagram_" + batchTs + "_" + (diagram.diagramIndex + 1) + ".png");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(bytes);
                fos.flush();
            } catch (IOException ignored) {
                outFile = null;
            }
        }

        return new CroppedPng(bmp, bytes, outFile, cropW, cropH);
    }

    /** Renders a pressure-sensitive grayscale InkStroke onto a Canvas. */
    public static void drawStrokeToCanvas(Canvas canvas, InkStroke stroke, Paint paint) {
        List<InkStroke.Point> pts = stroke.getPoints();
        if (pts.isEmpty()) return;
        paint.setColor(stroke.getColor());

        if (pts.size() == 1) {
            InkStroke.Point p = pts.get(0);
            paint.setStyle(Paint.Style.FILL);
            float r = Math.max(1.2f, stroke.getBaseWidthPx() * (0.45f + 0.85f * p.pressure) * 0.5f);
            canvas.drawCircle(p.x, p.y, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            return;
        }

        Path segPath = new Path();
        for (int i = 1; i < pts.size(); i++) {
            InkStroke.Point prev = pts.get(i - 1);
            InkStroke.Point curr = pts.get(i);
            float avgPressure = (prev.pressure + curr.pressure) * 0.5f;
            paint.setStrokeWidth(Math.max(1.1f, stroke.getBaseWidthPx() * (0.45f + 0.95f * avgPressure)));
            segPath.reset();
            segPath.moveTo(prev.x, prev.y);
            if (i + 1 < pts.size()) {
                InkStroke.Point next = pts.get(i + 1);
                float midX = (curr.x + next.x) * 0.5f;
                float midY = (curr.y + next.y) * 0.5f;
                segPath.quadTo(curr.x, curr.y, midX, midY);
            } else {
                segPath.lineTo(curr.x, curr.y);
            }
            canvas.drawPath(segPath, paint);
        }
    }
}
