package com.daylight.solos.contextual.ink;

import android.graphics.RectF;
import android.view.MotionEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Represents a single ink stroke captured from the Daylight DC1 Wacom EMR stylus
 * (or finger/mouse fallback) with full pressure, timestamp, toolType, and geometry metadata.
 */
public final class InkStroke {

    public static final String TAG_TASK = "task";
    public static final String TAG_DIAGRAM = "diagram";

    public static final class Point {
        public final float x;
        public final float y;
        public final float pressure;
        public final long timestampMs;

        public Point(float x, float y, float pressure, long timestampMs) {
            this.x = x;
            this.y = y;
            this.pressure = clamp(pressure, 0.05f, 1.0f);
            this.timestampMs = timestampMs;
        }

        private static float clamp(float v, float min, float max) {
            if (Float.isNaN(v)) return 0.5f;
            return Math.max(min, Math.min(max, v));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("x", x);
            obj.put("y", y);
            obj.put("p", pressure);
            obj.put("t", timestampMs);
            return obj;
        }

        public static Point fromJson(JSONObject obj) {
            return new Point(
                    (float) obj.optDouble("x", 0.0),
                    (float) obj.optDouble("y", 0.0),
                    (float) obj.optDouble("p", 0.5),
                    obj.optLong("t", 0L)
            );
        }
    }

    private final String id;
    private final int toolType;
    private final float baseWidthPx;
    private final int color;
    private final List<Point> points;
    private final RectF bounds;
    private long startTimeMs;
    private long endTimeMs;
    private String manualTag;   // null = auto, "task", or "diagram"
    private String sampleHint;  // optional semantic hint for offline demo samples

    public InkStroke(int toolType, float baseWidthPx, int color) {
        this(UUID.randomUUID().toString(), toolType, baseWidthPx, color, null, null);
    }

    public InkStroke(
            String id,
            int toolType,
            float baseWidthPx,
            int color,
            String manualTag,
            String sampleHint
    ) {
        this.id = id != null ? id : UUID.randomUUID().toString();
        this.toolType = toolType;
        this.baseWidthPx = Math.max(1.0f, baseWidthPx);
        this.color = color;
        this.points = new ArrayList<>();
        this.bounds = new RectF();
        this.manualTag = manualTag;
        this.sampleHint = sampleHint;
    }

    public void addPoint(float x, float y, float pressure, long timestampMs) {
        Point pt = new Point(x, y, pressure, timestampMs);
        if (points.isEmpty()) {
            bounds.set(x, y, x, y);
            startTimeMs = timestampMs;
            endTimeMs = timestampMs;
        } else {
            bounds.union(x, y);
            if (timestampMs > endTimeMs) {
                endTimeMs = timestampMs;
            }
        }
        points.add(pt);
    }

    public String getId() {
        return id;
    }

    public int getToolType() {
        return toolType;
    }

    public boolean isStylus() {
        return toolType == MotionEvent.TOOL_TYPE_STYLUS;
    }

    public float getBaseWidthPx() {
        return baseWidthPx;
    }

    public int getColor() {
        return color;
    }

    public List<Point> getPoints() {
        return Collections.unmodifiableList(points);
    }

    public int getPointCount() {
        return points.size();
    }

    public boolean isEmpty() {
        return points.isEmpty();
    }

    public RectF getBounds() {
        return new RectF(bounds);
    }

    public float getWidth() {
        return bounds.width();
    }

    public float getHeight() {
        return bounds.height();
    }

    public float getCenterX() {
        return bounds.centerX();
    }

    public float getCenterY() {
        return bounds.centerY();
    }

    public float getArea() {
        return Math.max(1f, bounds.width()) * Math.max(1f, bounds.height());
    }

    public long getStartTimeMs() {
        return startTimeMs;
    }

    public long getEndTimeMs() {
        return endTimeMs;
    }

    public String getManualTag() {
        return manualTag;
    }

    public void setManualTag(String manualTag) {
        this.manualTag = manualTag;
    }

    public String getSampleHint() {
        return sampleHint;
    }

    public void setSampleHint(String sampleHint) {
        this.sampleHint = sampleHint;
    }

    /** Total Euclidean path length of the stroke in pixels. */
    public float getPathLength() {
        if (points.size() < 2) return 0f;
        float len = 0f;
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1);
            Point b = points.get(i);
            len += (float) Math.hypot(b.x - a.x, b.y - a.y);
        }
        return len;
    }

    /** True if start and end endpoints are close relative to overall path length (box/circle/loop). */
    public boolean isClosedLoop() {
        if (points.size() < 6) return false;
        float pathLen = getPathLength();
        if (pathLen < 24f) return false;
        Point first = points.get(0);
        Point last = points.get(points.size() - 1);
        float endDist = (float) Math.hypot(last.x - first.x, last.y - first.y);
        float diag = (float) Math.hypot(bounds.width(), bounds.height());
        return endDist <= Math.max(16f, diag * 0.32f) && pathLen >= diag * 2.1f;
    }

    /** True if any point or segment of this stroke passes within radiusPx of (px, py). */
    public boolean hitsPoint(float px, float py, float radiusPx) {
        if (points.isEmpty()) return false;
        if (px < bounds.left - radiusPx || px > bounds.right + radiusPx
                || py < bounds.top - radiusPx || py > bounds.bottom + radiusPx) {
            return false;
        }
        float r2 = radiusPx * radiusPx;
        if (points.size() == 1) {
            Point p = points.get(0);
            float dx = px - p.x;
            float dy = py - p.y;
            return dx * dx + dy * dy <= r2;
        }
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1);
            Point b = points.get(i);
            if (distSqPointToSegment(px, py, a.x, a.y, b.x, b.y) <= r2) {
                return true;
            }
        }
        return false;
    }

    private static float distSqPointToSegment(float px, float py, float ax, float ay, float bx, float by) {
        float abx = bx - ax;
        float aby = by - ay;
        float lenSq = abx * abx + aby * aby;
        if (lenSq < 1e-4f) {
            float dx = px - ax;
            float dy = py - ay;
            return dx * dx + dy * dy;
        }
        float t = ((px - ax) * abx + (py - ay) * aby) / lenSq;
        t = Math.max(0f, Math.min(1f, t));
        float cx = ax + t * abx;
        float cy = ay + t * aby;
        float dx = px - cx;
        float dy = py - cy;
        return dx * dx + dy * dy;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("toolType", toolType);
        obj.put("baseWidthPx", baseWidthPx);
        obj.put("color", color);
        if (manualTag != null) obj.put("manualTag", manualTag);
        if (sampleHint != null) obj.put("sampleHint", sampleHint);
        JSONArray pts = new JSONArray();
        for (Point p : points) {
            pts.put(p.toJson());
        }
        obj.put("points", pts);
        return obj;
    }

    public static InkStroke fromJson(JSONObject obj) {
        InkStroke s = new InkStroke(
                obj.optString("id", UUID.randomUUID().toString()),
                obj.optInt("toolType", MotionEvent.TOOL_TYPE_STYLUS),
                (float) obj.optDouble("baseWidthPx", 3.2),
                obj.optInt("color", 0xFF1A1A1A),
                obj.has("manualTag") ? obj.optString("manualTag", null) : null,
                obj.has("sampleHint") ? obj.optString("sampleHint", null) : null
        );
        JSONArray pts = obj.optJSONArray("points");
        if (pts != null) {
            for (int i = 0; i < pts.length(); i++) {
                JSONObject p = pts.optJSONObject(i);
                if (p != null) {
                    Point pt = Point.fromJson(p);
                    s.addPoint(pt.x, pt.y, pt.pressure, pt.timestampMs);
                }
            }
        }
        return s;
    }
}
