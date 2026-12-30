package com.daylight.solos.contextual.ink;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Zero-dependency Todoist Unified API v1 client with idempotent retries, drainable offline
 * outbox queue, and multi-PNG Android Share / deep-link fallback.
 *
 * Wave 2 upgrades:
 * - Migrated from sunsetted `/rest/v2/*` & `/sync/v9/uploads` to unified `https://api.todoist.com/api/v1/`:
 *     1) POST /api/v1/tasks (with persisted X-Request-Id idempotency)
 *     2) POST /api/v1/uploads (sanitized filename + fixed-length streaming multipart PNG)
 *     3) POST /api/v1/comments (attaches uploaded PNG with file_size, image_width, image_height)
 *     4) POST /api/v1/tasks/{id}/close (when task.completed == true)
 * - Real drainable offline outbox (`filesDir/ink_captures/pending_outbox.json`) that ONLY stores
 *   unsynced/failed items and exposes {@link #drainPendingOutboxAsync} & {@link #getPendingOutboxCount}.
 * - Upgraded share fallback supporting `ACTION_SEND_MULTIPLE` for cropped PNG files.
 */
public final class TodoistApiClient {

    public static final String PREFS_NAME = OcrPipeline.PREFS_NAME;
    public static final String KEY_API_TOKEN = "todoist_api_token";

    static final String TASKS_ENDPOINT = "https://api.todoist.com/api/v1/tasks";
    static final String COMMENTS_ENDPOINT = "https://api.todoist.com/api/v1/comments";
    static final String UPLOADS_ENDPOINT = "https://api.todoist.com/api/v1/uploads";

    private static final String PENDING_OUTBOX_FILE = "pending_outbox.json";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public static final class TaskSubmission {
        public final String requestId;
        public final OcrPipeline.ParsedTask task;
        public final List<SpatialDiagramMatcher.DiagramAttachment> attachments;

        public TaskSubmission(
                OcrPipeline.ParsedTask task,
                List<SpatialDiagramMatcher.DiagramAttachment> attachments
        ) {
            this(UUID.randomUUID().toString(), task, attachments);
        }

        public TaskSubmission(
                String requestId,
                OcrPipeline.ParsedTask task,
                List<SpatialDiagramMatcher.DiagramAttachment> attachments
        ) {
            this.requestId = (requestId != null && !requestId.isEmpty())
                    ? requestId : UUID.randomUUID().toString();
            this.task = task;
            this.attachments = attachments != null
                    ? Collections.unmodifiableList(new ArrayList<>(attachments))
                    : Collections.emptyList();
        }
    }

    public static final class SubmittedTaskResult {
        public final String taskId;
        public final String title;
        public final String dueString;
        public final int priority;
        public final boolean completed;
        public final int attachedDiagramCount;
        public final boolean syncedOnline;
        public final String detail;
        public final List<File> localPngFiles;

        public SubmittedTaskResult(
                String taskId,
                String title,
                String dueString,
                int priority,
                boolean completed,
                int attachedDiagramCount,
                boolean syncedOnline,
                String detail,
                List<File> localPngFiles
        ) {
            this.taskId = taskId;
            this.title = title;
            this.dueString = dueString != null ? dueString : "";
            this.priority = priority;
            this.completed = completed;
            this.attachedDiagramCount = attachedDiagramCount;
            this.syncedOnline = syncedOnline;
            this.detail = detail;
            this.localPngFiles = localPngFiles != null
                    ? Collections.unmodifiableList(new ArrayList<>(localPngFiles))
                    : Collections.emptyList();
        }
    }

    public static final class BatchSubmissionReport {
        public final List<SubmittedTaskResult> results;
        public final boolean syncedOnline;
        public final File outboxFile;
        public final int pendingOutboxCount;
        public final String summary;

        public BatchSubmissionReport(
                List<SubmittedTaskResult> results,
                boolean syncedOnline,
                File outboxFile,
                int pendingOutboxCount,
                String summary
        ) {
            this.results = Collections.unmodifiableList(new ArrayList<>(results));
            this.syncedOnline = syncedOnline;
            this.outboxFile = outboxFile;
            this.pendingOutboxCount = pendingOutboxCount;
            this.summary = summary;
        }
    }

    public interface Callback {
        void onComplete(BatchSubmissionReport report);
    }

    private TodoistApiClient() {}

    public static void setApiToken(Context context, String token) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (token == null || token.trim().isEmpty()) {
            prefs.edit().remove(KEY_API_TOKEN).apply();
        } else {
            prefs.edit().putString(KEY_API_TOKEN, token.trim()).apply();
            // Automatically attempt to drain any queued offline outbox tasks when a token is saved
            if (getPendingOutboxCount(context) > 0) {
                drainPendingOutboxAsync(context, null);
            }
        }
    }

    public static String getApiToken(Context context) {
        if (context == null) return "";
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_API_TOKEN, "");
    }

    public static File getCaptureDirectory(Context context) {
        File dir = new File(context.getFilesDir(), "ink_captures");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static int getPendingOutboxCount(Context context) {
        if (context == null) return 0;
        return loadPendingOutboxArray(context).length();
    }

    public static void submitTasksAsync(
            final Context context,
            final List<TaskSubmission> submissions,
            final Callback callback
    ) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final BatchSubmissionReport report = submitTasksBlocking(appCtx, submissions);
                if (callback != null) {
                    MAIN_HANDLER.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onComplete(report);
                        }
                    });
                }
            }
        });
    }

    /**
     * Retries all queued items in {@code pending_outbox.json} using their persisted idempotency keys
     * and cropped PNG files, removing each item once synced to Todoist API v1.
     */
    public static void drainPendingOutboxAsync(final Context context, final Callback callback) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final BatchSubmissionReport report = drainPendingOutboxBlocking(appCtx);
                if (callback != null) {
                    MAIN_HANDLER.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onComplete(report);
                        }
                    });
                }
            }
        });
    }

    public static BatchSubmissionReport drainPendingOutboxBlocking(Context context) {
        String token = getApiToken(context);
        JSONArray queue = loadPendingOutboxArray(context);
        if (queue.length() == 0) {
            return new BatchSubmissionReport(Collections.emptyList(), true, null, 0, "Outbox empty");
        }
        if (token == null || token.trim().isEmpty()) {
            return new BatchSubmissionReport(
                    Collections.emptyList(),
                    false,
                    new File(getCaptureDirectory(context), PENDING_OUTBOX_FILE),
                    queue.length(),
                    queue.length() + " task(s) waiting in offline outbox (set Todoist token to sync)"
            );
        }

        List<SubmittedTaskResult> synced = new ArrayList<>();
        JSONArray stillPending = new JSONArray();

        for (int i = 0; i < queue.length(); i++) {
            JSONObject item = queue.optJSONObject(i);
            if (item == null) continue;
            String reqId = item.optString("requestId", UUID.randomUUID().toString());
            String title = item.optString("title", "");
            String due = item.optString("dueString", "");
            int prio = item.optInt("priority", 4);
            boolean completed = item.optBoolean("completed", false);
            JSONArray attArr = item.optJSONArray("attachments");

            try {
                OcrPipeline.ParsedTask pt = new OcrPipeline.ParsedTask(0, title, due, prio, completed, "Outbox", 1f, null);
                String taskId = createTodoistTask(token, reqId, pt);
                int attachedOk = 0;
                List<File> files = new ArrayList<>();
                if (attArr != null) {
                    for (int a = 0; a < attArr.length(); a++) {
                        JSONObject attObj = attArr.optJSONObject(a);
                        if (attObj == null) continue;
                        File pngFile = new File(attObj.optString("path", ""));
                        if (pngFile.isFile()) {
                            byte[] bytes = readFileBytes(pngFile);
                            JSONObject uploadObj = uploadPngToTodoist(token, pngFile.getName(), bytes);
                            postAttachmentComment(
                                    token,
                                    taskId,
                                    attObj.optString("label", "Inline sketch"),
                                    uploadObj,
                                    bytes.length,
                                    attObj.optInt("widthPx", 0),
                                    attObj.optInt("heightPx", 0)
                            );
                            files.add(pngFile);
                            attachedOk++;
                        }
                    }
                }
                if (completed) {
                    closeTodoistTask(token, taskId);
                }
                synced.add(new SubmittedTaskResult(
                        taskId, title, due, prio, completed, attachedOk, true,
                        "Drained from outbox -> Todoist API v1", files
                ));
            } catch (Exception e) {
                stillPending.put(item);
            }
        }

        File outboxFile = savePendingOutboxArray(context, stillPending);
        String summary = synced.isEmpty()
                ? "Outbox retry deferred (" + stillPending.length() + " still pending)"
                : "Drained " + synced.size() + " queued task(s) to Todoist"
                  + (stillPending.length() > 0 ? " (" + stillPending.length() + " remaining)" : "");
        return new BatchSubmissionReport(synced, stillPending.length() == 0, outboxFile, stillPending.length(), summary);
    }

    public static BatchSubmissionReport submitTasksBlocking(
            Context context,
            List<TaskSubmission> submissions
    ) {
        if (submissions == null || submissions.isEmpty()) {
            return new BatchSubmissionReport(
                    Collections.emptyList(), false, null, getPendingOutboxCount(context), "No tasks to send"
            );
        }

        File captureDir = getCaptureDirectory(context);
        long batchTs = System.currentTimeMillis();
        String token = getApiToken(context);
        boolean hasToken = token != null && !token.trim().isEmpty();

        List<SubmittedTaskResult> results = new ArrayList<>();
        JSONArray existingPending = loadPendingOutboxArray(context);
        int onlineSuccessCount = 0;
        int totalDiagrams = 0;

        for (TaskSubmission sub : submissions) {
            List<File> pngFiles = new ArrayList<>();
            for (SpatialDiagramMatcher.DiagramAttachment att : sub.attachments) {
                // Persist cropped PNGs only at final commit time (P2-2)
                File saved = att.persistPngToDir(captureDir, batchTs);
                if (saved != null) pngFiles.add(saved);
            }
            totalDiagrams += sub.attachments.size();

            if (hasToken) {
                try {
                    String taskId = createTodoistTask(token, sub.requestId, sub.task);
                    int attachedOk = 0;
                    for (SpatialDiagramMatcher.DiagramAttachment att : sub.attachments) {
                        if (att.pngBytes != null && att.pngBytes.length > 0) {
                            String rawName = att.pngFile != null ? att.pngFile.getName() : (att.diagramId + ".png");
                            JSONObject uploadObj = uploadPngToTodoist(token, rawName, att.pngBytes);
                            postAttachmentComment(
                                    token, taskId, att.label, uploadObj,
                                    att.pngBytes.length, att.widthPx, att.heightPx
                            );
                            attachedOk++;
                        }
                    }
                    if (sub.task.completed) {
                        closeTodoistTask(token, taskId);
                    }
                    onlineSuccessCount++;
                    results.add(new SubmittedTaskResult(
                            taskId,
                            sub.task.title,
                            sub.task.dueString,
                            sub.task.priority,
                            sub.task.completed,
                            attachedOk,
                            true,
                            "Synced to Todoist API v1" + (attachedOk > 0 ? " + " + attachedOk + " diagram(s)" : ""),
                            pngFiles
                    ));
                    continue;
                } catch (Exception e) {
                    enqueuePendingTask(existingPending, sub);
                    results.add(new SubmittedTaskResult(
                            "queued_" + sub.requestId.substring(0, Math.min(8, sub.requestId.length())),
                            sub.task.title,
                            sub.task.dueString,
                            sub.task.priority,
                            sub.task.completed,
                            sub.attachments.size(),
                            false,
                            "Queued in outbox (" + e.getMessage() + ")",
                            pngFiles
                    ));
                    continue;
                }
            }

            enqueuePendingTask(existingPending, sub);
            results.add(new SubmittedTaskResult(
                    "queued_" + sub.requestId.substring(0, Math.min(8, sub.requestId.length())),
                    sub.task.title,
                    sub.task.dueString,
                    sub.task.priority,
                    sub.task.completed,
                    sub.attachments.size(),
                    false,
                    "Queued in outbox + ready for Todoist share",
                    pngFiles
            ));
        }

        File outboxFile = savePendingOutboxArray(context, existingPending);
        int pendingCount = existingPending.length();
        boolean allOnline = hasToken && onlineSuccessCount == submissions.size();
        String summary;
        if (allOnline) {
            summary = "Sent " + results.size() + " task(s) & " + totalDiagrams + " diagram(s) to Todoist API v1";
        } else if (onlineSuccessCount > 0) {
            summary = "Synced " + onlineSuccessCount + "/" + results.size()
                    + " online; " + pendingCount + " queued in outbox";
        } else {
            summary = "Queued " + results.size() + " task(s) & " + totalDiagrams
                    + " cropped PNG(s) in outbox (set Todoist token to auto-sync)";
        }

        return new BatchSubmissionReport(results, allOnline, outboxFile, pendingCount, summary);
    }

    /**
     * Launches Android Share / Todoist deep link fallback for the submitted tasks, attaching
     * cropped PNGs via {@code ACTION_SEND_MULTIPLE} when available.
     */
    public static boolean launchTodoistShareFallback(Context context, List<SubmittedTaskResult> results) {
        if (context == null || results == null || results.isEmpty()) return false;
        try {
            ArrayList<Uri> pngUris = new ArrayList<>();
            StringBuilder body = new StringBuilder();
            for (SubmittedTaskResult r : results) {
                body.append(r.completed ? "[x] " : "[ ] ").append(r.title);
                if (r.dueString != null && !r.dueString.isEmpty()) {
                    body.append(" (").append(r.dueString).append(")");
                }
                if (r.priority < 4) {
                    body.append(" p").append(r.priority);
                }
                if (r.attachedDiagramCount > 0) {
                    body.append(" [").append(r.attachedDiagramCount).append(" sketch]");
                }
                body.append('\n');
                for (File f : r.localPngFiles) {
                    if (f != null && f.isFile()) {
                        pngUris.add(Uri.fromFile(f));
                    }
                }
            }

            // Single task without image -> direct Todoist deep link if installed
            if (results.size() == 1 && pngUris.isEmpty()) {
                SubmittedTaskResult first = results.get(0);
                String encoded = URLEncoder.encode(first.title, "UTF-8");
                Intent deepLink = new Intent(Intent.ACTION_VIEW, Uri.parse("todoist://addtask?content=" + encoded));
                deepLink.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (deepLink.resolveActivity(context.getPackageManager()) != null) {
                    context.startActivity(deepLink);
                    return true;
                }
            }

            // Try multi-PNG share first (may throw FileUriExposedException without FileProvider -> safe catch)
            if (!pngUris.isEmpty()) {
                try {
                    Intent multi = new Intent(
                            pngUris.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE
                    );
                    multi.setType("image/png");
                    multi.putExtra(Intent.EXTRA_SUBJECT, "Sol:OS Ink Checklist");
                    multi.putExtra(Intent.EXTRA_TEXT, body.toString().trim());
                    if (pngUris.size() == 1) {
                        multi.putExtra(Intent.EXTRA_STREAM, pngUris.get(0));
                    } else {
                        multi.putParcelableArrayListExtra(Intent.EXTRA_STREAM, pngUris);
                    }
                    multi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    Intent chooser = Intent.createChooser(multi, "Send Ink Checklist + Diagrams");
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(chooser);
                    return true;
                } catch (RuntimeException ignored) {
                    // Fall through to clean text share below
                }
            }

            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, "Sol:OS Ink Checklist");
            share.putExtra(Intent.EXTRA_TEXT, body.toString().trim());
            share.setPackage("com.todoist");
            share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (share.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(share);
                return true;
            }

            share.setPackage(null);
            Intent chooser = Intent.createChooser(share, "Send Ink Checklist to Todoist");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(chooser);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Converts UI priority (p1=urgent..p4=normal) to Todoist API priority (4=urgent..1=normal).
     */
    public static int toTodoistApiPriority(int uiPriority) {
        int clamped = Math.max(1, Math.min(4, uiPriority));
        return 5 - clamped;
    }

    /** Sanitizes filenames for safe multipart Content-Disposition headers. */
    public static String sanitizeFileName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "ink_diagram.png";
        String clean = raw.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        if (!clean.toLowerCase().endsWith(".png")) {
            clean = clean + ".png";
        }
        return clean;
    }

    private static String createTodoistTask(String token, String requestId, OcrPipeline.ParsedTask task) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("content", task.title);
        if (task.dueString != null && !task.dueString.trim().isEmpty()) {
            payload.put("due_string", task.dueString.trim());
        }
        payload.put("priority", toTodoistApiPriority(task.priority));

        byte[] bodyBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn = (HttpURLConnection) new URL(TASKS_ENDPOINT).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(10000);
        conn.setDoOutput(true);
        conn.setFixedLengthStreamingMode(bodyBytes.length);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("X-Request-Id", requestId);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(bodyBytes);
        }

        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            String err = readStreamSafe(conn.getErrorStream());
            conn.disconnect();
            throw new IllegalStateException("Todoist task HTTP " + code + (err.isEmpty() ? "" : ": " + err));
        }
        String respText = readStream(conn.getInputStream());
        conn.disconnect();

        JSONObject resp = new JSONObject(respText);
        return resp.getString("id");
    }

    private static void closeTodoistTask(String token, String taskId) {
        if (taskId == null || taskId.isEmpty()) return;
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(TASKS_ENDPOINT + "/" + taskId + "/close").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(0);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.getResponseCode();
            conn.disconnect();
        } catch (Exception ignored) {
        }
    }

    private static JSONObject uploadPngToTodoist(String token, String rawFileName, byte[] pngBytes) throws Exception {
        String fileName = sanitizeFileName(rawFileName);
        String boundary = "----SolOSInkBoundary" + System.currentTimeMillis();

        ByteArrayOutputStream multipart = new ByteArrayOutputStream();
        String header = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file_name\"\r\n\r\n"
                + fileName + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: image/png\r\n\r\n";
        multipart.write(header.getBytes(StandardCharsets.UTF_8));
        multipart.write(pngBytes);
        multipart.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        byte[] bodyBytes = multipart.toByteArray();

        HttpURLConnection conn = (HttpURLConnection) new URL(UPLOADS_ENDPOINT).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(15000);
        conn.setDoOutput(true);
        conn.setFixedLengthStreamingMode(bodyBytes.length);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(bodyBytes);
            os.flush();
        }

        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            String err = readStreamSafe(conn.getErrorStream());
            conn.disconnect();
            throw new IllegalStateException("Todoist upload HTTP " + code + (err.isEmpty() ? "" : ": " + err));
        }
        String respText = readStream(conn.getInputStream());
        conn.disconnect();
        return new JSONObject(respText);
    }

    private static void postAttachmentComment(
            String token,
            String taskId,
            String label,
            JSONObject uploadObj,
            int fileSizeBytes,
            int imageWidth,
            int imageHeight
    ) throws Exception {
        JSONObject attachment = new JSONObject();
        attachment.put("file_name", uploadObj.optString("file_name", "diagram.png"));
        attachment.put("file_type", uploadObj.optString("file_type", "image/png"));
        attachment.put("file_url", uploadObj.getString("file_url"));
        attachment.put("resource_type", uploadObj.optString("resource_type", "file"));
        attachment.put("file_size", uploadObj.optInt("file_size", fileSizeBytes));
        if (imageWidth > 0) attachment.put("image_width", imageWidth);
        if (imageHeight > 0) attachment.put("image_height", imageHeight);

        JSONObject payload = new JSONObject();
        payload.put("task_id", taskId);
        payload.put("content", "Stylus diagram: " + (label != null ? label : "Inline sketch"));
        payload.put("attachment", attachment);

        byte[] bodyBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn = (HttpURLConnection) new URL(COMMENTS_ENDPOINT).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(10000);
        conn.setDoOutput(true);
        conn.setFixedLengthStreamingMode(bodyBytes.length);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");

        try (OutputStream os = conn.getOutputStream()) {
            os.write(bodyBytes);
        }

        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            String err = readStreamSafe(conn.getErrorStream());
            conn.disconnect();
            throw new IllegalStateException("Todoist comment HTTP " + code + (err.isEmpty() ? "" : ": " + err));
        }
        conn.disconnect();
    }

    private static void enqueuePendingTask(JSONArray queue, TaskSubmission sub) {
        try {
            JSONObject item = new JSONObject();
            item.put("requestId", sub.requestId);
            item.put("queuedAtMs", System.currentTimeMillis());
            item.put("title", sub.task.title);
            item.put("dueString", sub.task.dueString);
            item.put("priority", sub.task.priority);
            item.put("completed", sub.task.completed);
            JSONArray atts = new JSONArray();
            for (SpatialDiagramMatcher.DiagramAttachment att : sub.attachments) {
                if (att.pngFile != null) {
                    JSONObject a = new JSONObject();
                    a.put("label", att.label);
                    a.put("path", att.pngFile.getAbsolutePath());
                    a.put("widthPx", att.widthPx);
                    a.put("heightPx", att.heightPx);
                    atts.put(a);
                }
            }
            item.put("attachments", atts);
            queue.put(item);
        } catch (Exception ignored) {
        }
    }

    private static JSONArray loadPendingOutboxArray(Context context) {
        try {
            File f = new File(getCaptureDirectory(context), PENDING_OUTBOX_FILE);
            if (!f.isFile()) return new JSONArray();
            String raw = new String(readFileBytes(f), StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(raw);
            JSONArray tasks = root.optJSONArray("pending");
            return tasks != null ? tasks : new JSONArray();
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    private static File savePendingOutboxArray(Context context, JSONArray pending) {
        try {
            File dir = getCaptureDirectory(context);
            File target = new File(dir, PENDING_OUTBOX_FILE);
            if (pending == null || pending.length() == 0) {
                if (target.exists()) target.delete();
                return null;
            }
            JSONObject root = new JSONObject();
            root.put("updatedAtMs", System.currentTimeMillis());
            root.put("pending", pending);
            File tmp = new File(dir, PENDING_OUTBOX_FILE + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            if (!tmp.renameTo(target)) {
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                }
                tmp.delete();
            }
            return target;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static byte[] readFileBytes(File f) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = fis.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
        }
        return baos.toByteArray();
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
