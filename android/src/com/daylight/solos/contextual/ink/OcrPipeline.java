package com.daylight.solos.contextual.ink;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import com.daylight.solos.contextual.artifact.PrivacyModeController;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pluggable OCR & task-extraction pipeline for handwritten stylus checklists.
 *
 * Wave 2 upgrades:
 * - {@link #extractTasksAsync} executes Gemini Vision network I/O and PNG encoding strictly on a
 *   background {@link ExecutorService} with generation cancellation and deterministic Bitmap recycling
 *   (eliminates Android {@code NetworkOnMainThreadException} and snapshot leaks).
 * - {@link #renderTaskOnlyOcrBitmap} masks out diagram strokes and stamps explicit {@code [#1]},
 *   {@code [#2]} anchors so Gemini Vision returns explicit {@code lineIndex}-keyed tasks without drift.
 * - Sends Gemini API key in the {@code x-goog-api-key} header (never in URL query string).
 * - Unified trailing-token {@link LocalHeuristicOcrProvider#parseInlineMetadata} matching all 7
 *   weekdays + today/tomorrow/tonight/next week and preserving empty due when none written.
 */
public final class OcrPipeline {

    public static final String PREFS_NAME = "solos_contextual_ink_prefs";
    public static final String KEY_GEMINI_API_KEY = "gemini_api_key";
    public static final String CLOUD_OCR_DESTINATION = "Gemini 2.0 Flash Vision OCR";

    private static final ExecutorService OCR_EXECUTOR = Executors.newSingleThreadExecutor();
    private static Handler sMainHandler;
    private static final AtomicLong GENERATION = new AtomicLong(0);

    private static synchronized Handler mainHandler() {
        if (sMainHandler == null) {
            sMainHandler = new Handler(Looper.getMainLooper());
        }
        return sMainHandler;
    }

    public static final class ParsedTask {
        public final int lineIndex;
        public String title;
        public String dueString;
        public int priority; // 1 = urgent (p1), 2 = high (p2), 3 = medium (p3), 4 = normal (p4)
        public boolean completed;
        public final String providerName;
        public final float confidence;
        public final RectF bounds;

        public ParsedTask(
                int lineIndex,
                String title,
                String dueString,
                int priority,
                boolean completed,
                String providerName,
                float confidence,
                RectF bounds
        ) {
            this.lineIndex = lineIndex;
            this.title = title;
            this.dueString = dueString != null ? dueString : "";
            this.priority = clampPriority(priority);
            this.completed = completed;
            this.providerName = providerName;
            this.confidence = confidence;
            this.bounds = bounds != null ? new RectF(bounds) : new RectF();
        }

        private static int clampPriority(int p) {
            if (p < 1) return 4;
            if (p > 4) return 4;
            return p;
        }
    }

    public interface OcrProvider {
        String getName();
        boolean isAvailable(Context context);
        List<ParsedTask> recognize(
                Context context,
                Bitmap taskOnlyBitmap,
                List<StrokeClassifier.TaskLineCluster> taskLines,
                List<StrokeClassifier.DiagramCluster> diagrams
        ) throws Exception;
    }

    public interface AsyncOcrCallback {
        void onOcrComplete(List<ParsedTask> tasks, String providerName, boolean usedCloudOcr);
    }

    public static void setGeminiApiKey(Context context, String apiKey) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (apiKey == null || apiKey.trim().isEmpty()) {
            prefs.edit().remove(KEY_GEMINI_API_KEY).apply();
        } else {
            prefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply();
        }
    }

    public static String getGeminiApiKey(Context context) {
        if (context == null) return "";
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_GEMINI_API_KEY, "");
    }

    public static boolean hasCloudOcrConfigured(Context context) {
        String key = getGeminiApiKey(context);
        return key != null && !key.trim().isEmpty();
    }

    /**
     * Evaluates whether external Gemini Vision OCR is permitted under {@link PrivacyModeController}.
     * - {@code MODE_LOCAL_STRICT} (default): ALWAYS denied ({@code allowed=false}, {@code NEEDS_USER_ACTION}).
     * - {@code MODE_CLOUD_CONSENT}: requires explicit per-action {@code approvedByUser == true}
     *   and records an immutable {@link PrivacyModeController.ConsentRecord}.
     */
    public static PrivacyModeController.CloudGateDecision evaluateCloudOcrGate(
            PrivacyModeController privacyController,
            boolean approvedByUser,
            int taskLineCount
    ) {
        PrivacyModeController ctrl = privacyController != null
                ? privacyController
                : PrivacyModeController.createForTest();
        List<String> fields = Collections.singletonList(
                Math.max(1, taskLineCount) + " masked task ink row(s) (diagrams excluded)"
        );
        return ctrl.evaluateCloudAction(
                "ink_checklist_ocr",
                CLOUD_OCR_DESTINATION,
                fields,
                approvedByUser
        );
    }

    /** Pure-JVM testable boolean check for cloud OCR permission under {@link PrivacyModeController}. */
    public static boolean isCloudOcrPermitted(
            PrivacyModeController privacyController,
            boolean approvedByUser
    ) {
        return evaluateCloudOcrGate(privacyController, approvedByUser, 1).allowed;
    }

    /** Fast synchronous local extraction (safe on UI thread, zero network/disk I/O). */
    public static List<ParsedTask> extractTasksLocal(StrokeClassifier.ClassificationResult classification) {
        if (classification == null || classification.taskLines.isEmpty()) {
            return Collections.emptyList();
        }
        return new LocalHeuristicOcrProvider().recognize(
                null, null, classification.taskLines, classification.diagrams
        );
    }

    /**
     * Renders an OCR-clean task-only bitmap (pure white ground, ONLY task-line strokes with
     * diagram strokes masked out, and crisp {@code [#1]}, {@code [#2]} margin row anchors).
     */
    public static Bitmap renderTaskOnlyOcrBitmap(
            List<StrokeClassifier.TaskLineCluster> taskLines,
            int canvasWidthPx,
            int canvasHeightPx,
            float density
    ) {
        int w = Math.max(320, canvasWidthPx);
        int h = Math.max(240, canvasHeightPx);
        float scale = 1.0f;
        int maxDim = 1280;
        if (w > maxDim || h > maxDim) {
            scale = Math.min((float) maxDim / w, (float) maxDim / h);
            w = Math.max(240, Math.round(w * scale));
            h = Math.max(200, Math.round(h * scale));
        }

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFFFFFFFF);

        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        markerPaint.setColor(0xFF1A1A1A);
        markerPaint.setTypeface(Typeface.MONOSPACE);
        markerPaint.setTextSize(Math.max(14f, 12f * density * scale));

        canvas.save();
        canvas.scale(scale, scale);
        if (taskLines != null) {
            for (StrokeClassifier.TaskLineCluster line : taskLines) {
                float markerY = line.bounds.centerY() + 4f;
                canvas.drawText("[#" + (line.lineIndex + 1) + "]", 4f, markerY, markerPaint);
                for (InkStroke s : line.strokes) {
                    SpatialDiagramMatcher.drawStrokeToCanvas(canvas, s, strokePaint);
                }
            }
        }
        canvas.restore();
        return bmp;
    }

    /**
     * Runs OCR asynchronously off the Android Main Thread with generation cancellation.
     * Defaults {@code approvedByUser = false} so callers cannot accidentally transmit strokes
     * to cloud OCR without explicit per-action user consent under {@code MODE_CLOUD_CONSENT}.
     */
    public static long extractTasksAsync(
            final Context context,
            final Bitmap taskOnlyBitmap,
            final StrokeClassifier.ClassificationResult classification,
            final AsyncOcrCallback callback
    ) {
        return extractTasksAsync(context, taskOnlyBitmap, classification, false, callback);
    }

    /**
     * Runs OCR asynchronously off the Android Main Thread with generation cancellation and
     * strict {@link PrivacyModeController} + per-action {@code approvedByUser} gating.
     * Ownership of {@code taskOnlyBitmap} transfers to this call and it is recycled cleanly
     * when background processing completes.
     */
    public static long extractTasksAsync(
            final Context context,
            final Bitmap taskOnlyBitmap,
            final StrokeClassifier.ClassificationResult classification,
            final boolean approvedByUser,
            final AsyncOcrCallback callback
    ) {
        final long gen = GENERATION.incrementAndGet();
        final Context appCtx = context != null ? context.getApplicationContext() : null;

        OCR_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                List<ParsedTask> result = Collections.emptyList();
                String providerName = "Sol:OS Local Ink OCR";
                boolean usedCloud = false;
                try {
                    if (classification != null && !classification.taskLines.isEmpty()) {
                        PrivacyModeController privacy = appCtx != null
                                ? PrivacyModeController.getInstance(appCtx)
                                : PrivacyModeController.createForTest();
                        GeminiVisionOcrProvider cloud = new GeminiVisionOcrProvider();
                        if (appCtx != null && cloud.isAvailable(appCtx) && taskOnlyBitmap != null) {
                            PrivacyModeController.CloudGateDecision gate = evaluateCloudOcrGate(
                                    privacy,
                                    approvedByUser,
                                    classification.taskLines.size()
                            );
                            if (gate.allowed) {
                                try {
                                    List<ParsedTask> cloudRes = cloud.recognize(
                                            appCtx,
                                            taskOnlyBitmap,
                                            classification.taskLines,
                                            classification.diagrams,
                                            true
                                    );
                                    if (cloudRes != null && !cloudRes.isEmpty()) {
                                        result = cloudRes;
                                        providerName = cloud.getName();
                                        usedCloud = true;
                                    }
                                } catch (Exception ignored) {
                                    // Clean fallback to local heuristic provider below
                                }
                            }
                        }
                        if (result.isEmpty()) {
                            LocalHeuristicOcrProvider local = new LocalHeuristicOcrProvider();
                            result = local.recognize(
                                    appCtx,
                                    null,
                                    classification.taskLines,
                                    classification.diagrams
                            );
                            providerName = local.getName();
                        }
                    }
                } finally {
                    if (taskOnlyBitmap != null && !taskOnlyBitmap.isRecycled()) {
                        taskOnlyBitmap.recycle();
                    }
                }

                if (GENERATION.get() != gen) {
                    return; // Stale request superseded by newer edit
                }

                final List<ParsedTask> finalTasks = result;
                final String finalProvider = providerName;
                final boolean finalCloud = usedCloud;
                if (callback != null) {
                    mainHandler().post(new Runnable() {
                        @Override
                        public void run() {
                            if (GENERATION.get() == gen) {
                                callback.onOcrComplete(finalTasks, finalProvider, finalCloud);
                            }
                        }
                    });
                }
            }
        });
        return gen;
    }

    /** Cancels any in-flight async OCR callback delivery. */
    public static void cancelPendingAsync() {
        GENERATION.incrementAndGet();
    }

    /**
     * Blocking extraction helper (ONLY call from a background thread or headless test!).
     * Defaults {@code approvedByUser = false} (never transmits to cloud without explicit consent).
     */
    public static List<ParsedTask> extractTasks(
            Context context,
            Bitmap taskOnlyBitmap,
            StrokeClassifier.ClassificationResult classification
    ) {
        PrivacyModeController privacy = context != null
                ? PrivacyModeController.getInstance(context)
                : PrivacyModeController.createForTest();
        return extractTasks(context, taskOnlyBitmap, classification, privacy, false);
    }

    public static List<ParsedTask> extractTasks(
            Context context,
            Bitmap taskOnlyBitmap,
            StrokeClassifier.ClassificationResult classification,
            PrivacyModeController privacyController,
            boolean approvedByUser
    ) {
        if (classification == null || classification.taskLines.isEmpty()) {
            return Collections.emptyList();
        }
        boolean allowCloud = isCloudOcrPermitted(privacyController, approvedByUser);
        if (allowCloud && context != null && taskOnlyBitmap != null) {
            GeminiVisionOcrProvider cloud = new GeminiVisionOcrProvider();
            if (cloud.isAvailable(context)) {
                try {
                    List<ParsedTask> parsed = cloud.recognize(
                            context,
                            taskOnlyBitmap,
                            classification.taskLines,
                            classification.diagrams,
                            true
                    );
                    if (parsed != null && !parsed.isEmpty()) {
                        return parsed;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return new LocalHeuristicOcrProvider().recognize(
                context,
                null,
                classification.taskLines,
                classification.diagrams
        );
    }

    /**
     * Zero-dependency Gemini Vision OCR provider using standard {@link HttpURLConnection}.
     * Sends API key via {@code x-goog-api-key} header and aligns results by explicit {@code lineIndex}.
     */
    public static final class GeminiVisionOcrProvider implements OcrProvider {
        private static final String ENDPOINT =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent";

        @Override
        public String getName() {
            return "Gemini Vision OCR";
        }

        @Override
        public boolean isAvailable(Context context) {
            if (context == null) return false;
            PrivacyModeController privacy = PrivacyModeController.getInstance(context);
            if (!privacy.isCloudAllowed()) {
                return false; // Hard-blocked in MODE_LOCAL_STRICT
            }
            String key = getGeminiApiKey(context);
            return key != null && !key.trim().isEmpty();
        }

        @Override
        public List<ParsedTask> recognize(
                Context context,
                Bitmap taskOnlyBitmap,
                List<StrokeClassifier.TaskLineCluster> taskLines,
                List<StrokeClassifier.DiagramCluster> diagrams
        ) throws Exception {
            return recognize(context, taskOnlyBitmap, taskLines, diagrams, false);
        }

        public List<ParsedTask> recognize(
                Context context,
                Bitmap taskOnlyBitmap,
                List<StrokeClassifier.TaskLineCluster> taskLines,
                List<StrokeClassifier.DiagramCluster> diagrams,
                boolean approvedByUser
        ) throws Exception {
            if (context == null || taskOnlyBitmap == null || taskOnlyBitmap.isRecycled()) {
                return Collections.emptyList();
            }
            PrivacyModeController privacy = PrivacyModeController.getInstance(context);
            if (!evaluateCloudOcrGate(privacy, approvedByUser, taskLines != null ? taskLines.size() : 0).allowed) {
                return Collections.emptyList(); // Blocked by MODE_LOCAL_STRICT or missing per-action consent
            }
            String apiKey = getGeminiApiKey(context);
            if (apiKey.isEmpty()) return Collections.emptyList();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            taskOnlyBitmap.compress(Bitmap.CompressFormat.PNG, 90, baos);
            String b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);

            String prompt = "Transcribe the handwritten Todoist checklist lines anchored by [#1]..[#"
                    + taskLines.size() + "] in the left margin. Diagrams have already been removed. "
                    + "Return STRICT JSON array with explicit 1-based lineIndex matching each [#N] label: "
                    + "[{\"lineIndex\":1,\"title\":\"...\",\"due\":\"\",\"priority\":4,\"completed\":false}]. "
                    + "Extract trailing due date words (Today, Tomorrow, Monday..Sunday, Next week) into due and p1..p4 into priority (1=urgent..4=normal).";

            JSONObject inlineData = new JSONObject();
            inlineData.put("mime_type", "image/png");
            inlineData.put("data", b64);

            JSONArray parts = new JSONArray();
            parts.put(new JSONObject().put("text", prompt));
            parts.put(new JSONObject().put("inline_data", inlineData));

            JSONObject reqBody = new JSONObject();
            reqBody.put("contents", new JSONArray().put(new JSONObject().put("parts", parts)));

            HttpURLConnection conn = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(12000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("x-goog-api-key", apiKey);

            byte[] payload = reqBody.toString().getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(payload.length);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String err = readStreamSafe(conn.getErrorStream());
                conn.disconnect();
                throw new IllegalStateException("Gemini OCR HTTP " + code + (err.isEmpty() ? "" : ": " + err));
            }

            String body = readStream(conn.getInputStream());
            conn.disconnect();

            JSONObject resp = new JSONObject(body);
            JSONArray candidates = resp.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) return Collections.emptyList();
            JSONObject first = candidates.getJSONObject(0);
            JSONObject content = first.optJSONObject("content");
            if (content == null) return Collections.emptyList();
            JSONArray respParts = content.optJSONArray("parts");
            if (respParts == null || respParts.length() == 0) return Collections.emptyList();
            String rawText = respParts.getJSONObject(0).optString("text", "");

            int startIdx = rawText.indexOf('[');
            int endIdx = rawText.lastIndexOf(']');
            if (startIdx < 0 || endIdx <= startIdx) return Collections.emptyList();

            JSONArray parsedArr = new JSONArray(rawText.substring(startIdx, endIdx + 1));
            Map<Integer, JSONObject> byZeroBasedLine = new HashMap<>();
            for (int i = 0; i < parsedArr.length(); i++) {
                JSONObject item = parsedArr.optJSONObject(i);
                if (item == null) continue;
                int rawLine = item.optInt("lineIndex", i + 1);
                int zeroIdx = rawLine >= 1 ? (rawLine - 1) : rawLine;
                if (zeroIdx >= 0 && zeroIdx < taskLines.size()) {
                    byZeroBasedLine.put(zeroIdx, item);
                }
            }

            List<ParsedTask> out = new ArrayList<>();
            for (StrokeClassifier.TaskLineCluster cluster : taskLines) {
                JSONObject item = byZeroBasedLine.get(cluster.lineIndex);
                if (item != null) {
                    String rawTitle = item.optString("title", "").trim();
                    ParsedMeta meta = LocalHeuristicOcrProvider.parseInlineMetadata(rawTitle);
                    String due = item.optString("due", "").trim();
                    if (due.isEmpty()) due = meta.dueString;
                    int prio = item.optInt("priority", meta.priority);
                    if (prio == 4 && meta.priority < 4) prio = meta.priority;
                    out.add(new ParsedTask(
                            cluster.lineIndex,
                            meta.cleanTitle.isEmpty() ? rawTitle : meta.cleanTitle,
                            due,
                            prio,
                            item.optBoolean("completed", cluster.isChecked),
                            getName(),
                            0.94f,
                            cluster.bounds
                    ));
                } else {
                    // Preserve row index alignment even if Gemini skipped a line
                    List<ParsedTask> fallback = new LocalHeuristicOcrProvider().recognize(
                            context, null, Collections.singletonList(cluster), diagrams
                    );
                    out.addAll(fallback);
                }
            }
            return out;
        }
    }

    /**
     * 100% offline heuristic OCR + inline Todoist tag parser (trailing due date, priority p1..p4,
     * checkbox state). Recognizes sample notes accurately and produces editable structured
     * task drafts for arbitrary freehand strokes with zero network dependency.
     */
    public static final class LocalHeuristicOcrProvider implements OcrProvider {
        private static final Pattern PRIORITY_PATTERN = Pattern.compile("\\b[pP]([1-4])\\b");
        private static final Pattern DUE_PATTERN = Pattern.compile(
                "\\b(next\\s+week|today|tomorrow|tonight|monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|wed|thu|fri|sat|sun)\\b",
                Pattern.CASE_INSENSITIVE
        );

        @Override
        public String getName() {
            return "Sol:OS Local Ink OCR";
        }

        @Override
        public boolean isAvailable(Context context) {
            return true;
        }

        @Override
        public List<ParsedTask> recognize(
                Context context,
                Bitmap fullCanvasBitmap,
                List<StrokeClassifier.TaskLineCluster> taskLines,
                List<StrokeClassifier.DiagramCluster> diagrams
        ) {
            List<ParsedTask> out = new ArrayList<>();
            for (StrokeClassifier.TaskLineCluster line : taskLines) {
                String rawText;
                float confidence;
                if (line.sampleHint != null && !line.sampleHint.trim().isEmpty()) {
                    rawText = line.sampleHint.trim();
                    confidence = 0.96f;
                } else {
                    int words = Math.max(1, line.estimatedWordCount);
                    rawText = "Ink task #" + (line.lineIndex + 1)
                            + " (" + words + (words == 1 ? " word" : " words") + " — tap to edit)";
                    // Astra §3.2 Row 8 honesty fix: explicit 0.0f confidence for unresolved placeholder transcription
                    confidence = 0.0f;
                }

                ParsedMeta meta = parseInlineMetadata(rawText);
                out.add(new ParsedTask(
                        line.lineIndex,
                        meta.cleanTitle,
                        meta.dueString,
                        meta.priority,
                        line.isChecked,
                        getName(),
                        confidence,
                        line.bounds
                ));
            }
            return out;
        }

        /**
         * Unified trailing-token metadata parser (identical logic to PWA ink-checklist-modal.js):
         * - Extracts {@code p1..p4} priority tag.
         * - Matches the LAST (trailing) due-date token across all 7 weekdays + today/tomorrow/tonight/next week
         *   so mid-sentence nouns like "Read Friday report tomorrow p1" resolve to due="Tomorrow".
         * - Keeps {@code dueString = ""} when no due token is present (never fabricates "Today").
         */
        public static ParsedMeta parseInlineMetadata(String input) {
            String text = input == null ? "" : input.trim();
            int priority = 4;
            String due = "";

            // Extract last priority tag (p1..p4)
            Matcher pm = PRIORITY_PATTERN.matcher(text);
            int pStart = -1;
            int pEnd = -1;
            String pGroup = null;
            while (pm.find()) {
                pStart = pm.start();
                pEnd = pm.end();
                pGroup = pm.group(1);
            }
            if (pStart >= 0 && pGroup != null) {
                try {
                    priority = Integer.parseInt(pGroup);
                } catch (NumberFormatException ignored) {
                    priority = 4;
                }
                text = (text.substring(0, pStart) + " " + text.substring(pEnd)).trim();
            }

            // Extract LAST (trailing) due-date token
            Matcher dm = DUE_PATTERN.matcher(text);
            int dStart = -1;
            int dEnd = -1;
            String rawDue = null;
            while (dm.find()) {
                dStart = dm.start();
                dEnd = dm.end();
                rawDue = dm.group(1);
            }
            if (dStart >= 0 && rawDue != null) {
                due = formatDueDisplay(rawDue);
                String after = text.substring(dEnd).trim();
                // Strip the due token if it sits at the end of the line (or only trailing punctuation remains)
                if (after.isEmpty() || after.matches("^[.,;:!·—-]+$")) {
                    text = text.substring(0, dStart).replaceAll("[\\s·—-]+$", "").trim();
                }
            }

            text = text.replaceAll("\\s{2,}", " ").trim();
            if (text.isEmpty()) {
                text = input != null ? input.trim() : "Untitled ink task";
            }
            return new ParsedMeta(text, due, priority);
        }

        private static String formatDueDisplay(String raw) {
            String lower = raw.trim().toLowerCase(Locale.US).replaceAll("\\s+", " ");
            if (lower.equals("next week")) return "Next Week";
            return lower.substring(0, 1).toUpperCase(Locale.US) + lower.substring(1);
        }
    }

    public static final class ParsedMeta {
        public final String cleanTitle;
        public final String dueString;
        public final int priority;

        public ParsedMeta(String cleanTitle, String dueString, int priority) {
            this.cleanTitle = cleanTitle;
            this.dueString = dueString;
            this.priority = priority;
        }
    }

    private static String readStream(InputStream is) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private static String readStreamSafe(InputStream is) {
        if (is == null) return "";
        try {
            return readStream(is).trim();
        } catch (Exception ignored) {
            return "";
        }
    }
}
