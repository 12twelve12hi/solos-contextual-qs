package com.daylight.solos.contextual.io;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Local-first Personal OS Memory Vault & Cross-App Pipe Provenance Store.
 *
 * Persists an inspectable JSON graph atomically to {@code noBackupFilesDir/solos_memory_vault_v1.json}:
 * - Typed {@link MemoryEntry} entities (person, project, book, note, task, flashcard)
 * - Fast context query by contact name, Android package / appId, or free-text keyword
 * - Full {@link PipeExecutionRecord} audit trail with deterministic local rollback snapshots
 *
 * Storage honesty note (Tier-A sideload):
 * - Zero-dep Android builds persist UTF-8 JSON inside Android's private {@code noBackupFilesDir}
 *   ({@link #STORAGE_MODE_PLAINTEXT_PRIVATE_NOBACKUP}), protected by OS app-sandbox UID isolation
 *   and Android File-Based Encryption (FBE), NOT application-level AES-256-GCM {@code EncryptedFile}
 *   (which requires AndroidX Security / AOSP Tier-B Keystore integration).
 * - {@link #purgeAll()} zero-overwrites file bytes + {@code fsync} before unlinking.
 *
 * Zero external dependencies. Supports pure-JVM instantiation via {@link #createForTest()} and
 * {@link #createForTest(File)} for automated unit testing without Android Context.
 */
public final class MemoryVaultStore {

    public static final String VAULT_FILENAME = "solos_memory_vault_v1.json";
    public static final String SCHEMA_VERSION = "2.0.0";
    public static final String STORAGE_MODE_PLAINTEXT_PRIVATE_NOBACKUP = "plaintext_private_nobackup";
    public static final String STORAGE_MODE_IN_MEMORY_TEST = "in_memory_test";

    public static final String TYPE_PERSON = "person";
    public static final String TYPE_PROJECT = "project";
    public static final String TYPE_BOOK = "book";
    public static final String TYPE_NOTE = "note";
    public static final String TYPE_TASK = "task";
    public static final String TYPE_FLASHCARD = "flashcard";

    public static final int MAX_PIPE_HISTORY = 100;

    private static volatile MemoryVaultStore instance;

    private final Object lock = new Object();
    private final Object ioLock = new Object();
    private final File vaultFile;

    private final Map<String, MemoryEntry> entriesById = new LinkedHashMap<>();
    private final List<PipeExecutionRecord> pipeHistory = new ArrayList<>();

    /**
     * Immutable typed entity stored in the Personal OS Memory Vault.
     */
    public static final class MemoryEntry {
        public final String id;
        public final String type;
        public final String title;
        public final String summary;
        public final String sourceApp;
        public final String contactKey;
        public final List<String> tags;
        public final List<String> notes;
        public final List<String> relatedPackages;
        public final long createdAtMs;
        public final long updatedAtMs;

        public MemoryEntry(
                String id,
                String type,
                String title,
                String summary,
                String sourceApp,
                String contactKey,
                List<String> tags,
                List<String> notes,
                List<String> relatedPackages,
                long createdAtMs,
                long updatedAtMs
        ) {
            this.id = (id != null && !id.trim().isEmpty())
                    ? id.trim()
                    : "mem_" + UUID.randomUUID().toString().substring(0, 8);
            this.type = normalizeType(type);
            this.title = title != null ? title.trim() : "Untitled Memory";
            this.summary = summary != null ? summary.trim() : "";
            this.sourceApp = sourceApp != null ? sourceApp.trim() : "solos";
            this.contactKey = contactKey != null ? contactKey.trim().toLowerCase(Locale.US) : "";
            this.tags = Collections.unmodifiableList(copyCleanStrings(tags));
            this.notes = Collections.unmodifiableList(copyCleanStrings(notes));
            this.relatedPackages = Collections.unmodifiableList(copyCleanStrings(relatedPackages));
            long now = System.currentTimeMillis();
            this.createdAtMs = createdAtMs > 0 ? createdAtMs : now;
            this.updatedAtMs = updatedAtMs > 0 ? updatedAtMs : this.createdAtMs;
        }

        public MemoryEntry withPrependedNote(String noteText, String newSourceApp, long timestampMs) {
            List<String> updatedNotes = new ArrayList<>();
            if (noteText != null && !noteText.trim().isEmpty()) {
                updatedNotes.add(noteText.trim());
            }
            updatedNotes.addAll(this.notes);
            return new MemoryEntry(
                    this.id,
                    this.type,
                    this.title,
                    this.summary,
                    (newSourceApp != null && !newSourceApp.trim().isEmpty()) ? newSourceApp : this.sourceApp,
                    this.contactKey,
                    this.tags,
                    updatedNotes,
                    this.relatedPackages,
                    this.createdAtMs,
                    timestampMs > 0 ? timestampMs : System.currentTimeMillis()
            );
        }

        public MemoryEntry withoutNote(String noteText) {
            List<String> updatedNotes = new ArrayList<>(this.notes.size());
            boolean removed = false;
            for (String n : this.notes) {
                if (!removed && n.equals(noteText)) {
                    removed = true;
                    continue;
                }
                updatedNotes.add(n);
            }
            return new MemoryEntry(
                    this.id,
                    this.type,
                    this.title,
                    this.summary,
                    this.sourceApp,
                    this.contactKey,
                    this.tags,
                    updatedNotes,
                    this.relatedPackages,
                    this.createdAtMs,
                    System.currentTimeMillis()
            );
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("type", type);
            obj.put("title", title);
            obj.put("summary", summary);
            obj.put("sourceApp", sourceApp);
            obj.put("contactKey", contactKey);
            obj.put("tags", toJsonArray(tags));
            obj.put("notes", toJsonArray(notes));
            obj.put("relatedPackages", toJsonArray(relatedPackages));
            obj.put("createdAtMs", createdAtMs);
            obj.put("updatedAtMs", updatedAtMs);
            return obj;
        }

        public static MemoryEntry fromJson(JSONObject obj) {
            if (obj == null) return null;
            return new MemoryEntry(
                    obj.optString("id", ""),
                    obj.optString("type", TYPE_NOTE),
                    obj.optString("title", "Untitled"),
                    obj.optString("summary", ""),
                    obj.optString("sourceApp", "solos"),
                    obj.optString("contactKey", ""),
                    fromJsonStringArray(obj.optJSONArray("tags")),
                    fromJsonStringArray(obj.optJSONArray("notes")),
                    fromJsonStringArray(obj.optJSONArray("relatedPackages")),
                    obj.optLong("createdAtMs", System.currentTimeMillis()),
                    obj.optLong("updatedAtMs", System.currentTimeMillis())
            );
        }
    }

    /**
     * Auditable record of a single Cross-App Pipe execution, carrying its deterministic rollback payload.
     */
    public static final class PipeExecutionRecord {
        public final String executionId;
        public final String pipeId;
        public final String sourceApp;
        public final List<String> sinkTargets;
        public final String status;
        public final String summary;
        public final long timestampMs;
        public final String payloadJson;
        public final String rollbackSnapshotJson;
        public final boolean rolledBack;

        public PipeExecutionRecord(
                String executionId,
                String pipeId,
                String sourceApp,
                List<String> sinkTargets,
                String status,
                String summary,
                long timestampMs,
                String payloadJson,
                String rollbackSnapshotJson,
                boolean rolledBack
        ) {
            this.executionId = (executionId != null && !executionId.trim().isEmpty())
                    ? executionId.trim()
                    : "pipe_" + UUID.randomUUID().toString().substring(0, 8);
            this.pipeId = pipeId != null ? pipeId.trim() : "custom_ai_pipe";
            this.sourceApp = sourceApp != null ? sourceApp.trim() : "unknown";
            this.sinkTargets = Collections.unmodifiableList(copyCleanStrings(sinkTargets));
            this.status = status != null ? status.trim() : "committed";
            this.summary = summary != null ? summary.trim() : "";
            this.timestampMs = timestampMs > 0 ? timestampMs : System.currentTimeMillis();
            this.payloadJson = (payloadJson != null && !payloadJson.trim().isEmpty()) ? payloadJson : "{}";
            this.rollbackSnapshotJson = (rollbackSnapshotJson != null && !rollbackSnapshotJson.trim().isEmpty())
                    ? rollbackSnapshotJson : "{}";
            this.rolledBack = rolledBack;
        }

        public PipeExecutionRecord markRolledBack() {
            // Astra V3 Privacy Invariant: scrub confidential extractedEntities on undo!
            return new PipeExecutionRecord(
                    executionId,
                    pipeId,
                    sourceApp,
                    sinkTargets,
                    "rolled_back",
                    summary,
                    timestampMs,
                    "{}",
                    "{\"scrubbedOnUndo\":true}",
                    true
            );
        }

        public JSONObject getRollbackSnapshot() {
            try {
                return new JSONObject(rollbackSnapshotJson);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }

        public JSONObject getPayloadObject() {
            try {
                return new JSONObject(payloadJson);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("executionId", executionId);
            obj.put("pipeId", pipeId);
            obj.put("sourceApp", sourceApp);
            obj.put("sinkTargets", toJsonArray(sinkTargets));
            obj.put("status", status);
            obj.put("summary", summary);
            obj.put("timestampMs", timestampMs);
            obj.put("payloadJson", payloadJson);
            obj.put("rollbackSnapshotJson", rollbackSnapshotJson);
            obj.put("rolledBack", rolledBack);
            return obj;
        }

        public static PipeExecutionRecord fromJson(JSONObject obj) {
            if (obj == null) return null;
            return new PipeExecutionRecord(
                    obj.optString("executionId", ""),
                    obj.optString("pipeId", "custom_ai_pipe"),
                    obj.optString("sourceApp", "unknown"),
                    fromJsonStringArray(obj.optJSONArray("sinkTargets")),
                    obj.optString("status", "committed"),
                    obj.optString("summary", ""),
                    obj.optLong("timestampMs", System.currentTimeMillis()),
                    obj.optString("payloadJson", "{}"),
                    obj.optString("rollbackSnapshotJson", "{}"),
                    obj.optBoolean("rolledBack", false)
            );
        }
    }

    private MemoryVaultStore(File vaultFile) {
        this.vaultFile = vaultFile;
        boolean loaded = loadFromDisk();
        if (!loaded || entriesById.isEmpty()) {
            seedBaselineEntitiesLocked();
            persistToDisk();
        }
    }

    /** Singleton instance backed by {@code filesDir/solos_memory_vault_v1.json}. */
    public static MemoryVaultStore getInstance(Context context) {
        MemoryVaultStore local = instance;
        if (local == null) {
            synchronized (MemoryVaultStore.class) {
                local = instance;
                if (local == null) {
                    Context appCtx = context.getApplicationContext();
                    File baseDir = appCtx.getNoBackupFilesDir();
                    if (baseDir == null) {
                        baseDir = appCtx.getFilesDir();
                    }
                    File file = new File(baseDir, VAULT_FILENAME);
                    local = new MemoryVaultStore(file);
                    instance = local;
                }
            }
        }
        return local;
    }

    /** Pure-JVM in-memory vault pre-seeded with baseline entities (no Android Context required). */
    public static MemoryVaultStore createForTest() {
        return new MemoryVaultStore(null);
    }

    /** Pure-JVM file-backed vault for testing atomic disk persistence and reload. */
    public static MemoryVaultStore createForTest(File vaultFile) {
        return new MemoryVaultStore(vaultFile);
    }

    public MemoryEntry upsertEntry(MemoryEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("entry must not be null");
        }
        synchronized (lock) {
            entriesById.put(entry.id, entry);
        }
        persistToDisk();
        return entry;
    }

    /**
     * Appends a timestamped/structured note to an existing MemoryEntry (e.g. Rachel's coaching dossier).
     * Returns the updated entry, or {@code null} if {@code entryId} does not exist.
     */
    public MemoryEntry appendNoteToEntry(String entryId, String noteText, String sourceApp) {
        if (entryId == null || entryId.trim().isEmpty() || noteText == null || noteText.trim().isEmpty()) {
            return null;
        }
        MemoryEntry updated;
        synchronized (lock) {
            MemoryEntry existing = entriesById.get(entryId.trim());
            if (existing == null) {
                return null;
            }
            updated = existing.withPrependedNote(noteText.trim(), sourceApp, System.currentTimeMillis());
            entriesById.put(updated.id, updated);
        }
        persistToDisk();
        return updated;
    }

    public boolean removeEntry(String entryId) {
        if (entryId == null || entryId.trim().isEmpty()) return false;
        boolean removed;
        synchronized (lock) {
            removed = entriesById.remove(entryId.trim()) != null;
        }
        if (removed) {
            persistToDisk();
        }
        return removed;
    }

    public MemoryEntry getEntryById(String entryId) {
        if (entryId == null) return null;
        synchronized (lock) {
            return entriesById.get(entryId.trim());
        }
    }

    public List<MemoryEntry> getAllEntries() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<>(entriesById.values()));
        }
    }

    /**
     * Queries the Personal OS Memory Vault by contact/keyword and/or Android package/appId.
     * Results are ranked by match score (exact contact match > package affinity > title/tag/note match).
     */
    public List<MemoryEntry> query(String contactOrKeyword, String appPackageOrId) {
        String needle = contactOrKeyword != null ? contactOrKeyword.trim().toLowerCase(Locale.US) : "";
        String pkgNeedle = normalizeAppFilter(appPackageOrId);

        List<ScoredEntry> scored = new ArrayList<>();
        synchronized (lock) {
            for (MemoryEntry entry : entriesById.values()) {
                int score = scoreEntry(entry, needle, pkgNeedle);
                if (score > 0 || (needle.isEmpty() && pkgNeedle.isEmpty())) {
                    scored.add(new ScoredEntry(entry, score));
                }
            }
        }
        Collections.sort(scored, (a, b) -> {
            int cmp = Integer.compare(b.score, a.score);
            if (cmp != 0) return cmp;
            return Long.compare(b.entry.updatedAtMs, a.entry.updatedAtMs);
        });
        List<MemoryEntry> out = new ArrayList<>(scored.size());
        for (ScoredEntry s : scored) {
            out.add(s.entry);
        }
        return Collections.unmodifiableList(out);
    }

    public List<MemoryEntry> queryByContact(String contactName) {
        return query(contactName, null);
    }

    public List<MemoryEntry> queryByPackage(String packageOrAppId) {
        return query(null, packageOrAppId);
    }

    public PipeExecutionRecord recordPipeExecution(PipeExecutionRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("record must not be null");
        }
        synchronized (lock) {
            pipeHistory.add(0, record);
            while (pipeHistory.size() > MAX_PIPE_HISTORY) {
                pipeHistory.remove(pipeHistory.size() - 1);
            }
        }
        persistToDisk();
        return record;
    }

    public List<PipeExecutionRecord> getPipeHistory() {
        synchronized (lock) {
            return Collections.unmodifiableList(new ArrayList<>(pipeHistory));
        }
    }

    public PipeExecutionRecord getLatestActivePipe() {
        synchronized (lock) {
            for (PipeExecutionRecord rec : pipeHistory) {
                if (!rec.rolledBack && !"blocked".equals(rec.status)) {
                    return rec;
                }
            }
        }
        return null;
    }

    /**
     * Rolls back all Memory Vault mutations performed by {@code executionId} using its recorded
     * rollback snapshot (removes newly created entries and strips appended notes from updated entities).
     */
    public PipeExecutionRecord rollbackPipeExecution(String executionId) {
        if (executionId == null || executionId.trim().isEmpty()) {
            return null;
        }
        PipeExecutionRecord updatedRecord = null;
        synchronized (lock) {
            int targetIdx = -1;
            for (int i = 0; i < pipeHistory.size(); i++) {
                if (pipeHistory.get(i).executionId.equals(executionId.trim())) {
                    targetIdx = i;
                    break;
                }
            }
            if (targetIdx < 0) {
                return null;
            }
            PipeExecutionRecord target = pipeHistory.get(targetIdx);
            if (target.rolledBack) {
                return target;
            }

            JSONObject snap = target.getRollbackSnapshot();
            JSONArray addedIds = snap.optJSONArray("addedEntryIds");
            if (addedIds != null) {
                for (int i = 0; i < addedIds.length(); i++) {
                    String addedId = addedIds.optString(i, "");
                    if (!addedId.isEmpty()) {
                        entriesById.remove(addedId);
                    }
                }
            }

            JSONArray appendedNotes = snap.optJSONArray("appendedNotes");
            if (appendedNotes != null) {
                for (int i = 0; i < appendedNotes.length(); i++) {
                    JSONObject noteItem = appendedNotes.optJSONObject(i);
                    if (noteItem == null) continue;
                    String targetEntryId = noteItem.optString("entryId", "");
                    String noteText = noteItem.optString("noteText", "");
                    MemoryEntry existing = entriesById.get(targetEntryId);
                    if (existing != null && !noteText.isEmpty()) {
                        entriesById.put(targetEntryId, existing.withoutNote(noteText));
                    }
                }
            }

            updatedRecord = target.markRolledBack();
            pipeHistory.set(targetIdx, updatedRecord);
        }
        persistToDisk();
        return updatedRecord;
    }

    /** Convenience 1-tap Undo for the most recent non-rolled-back pipe execution. */
    public PipeExecutionRecord undoLastPipe() {
        PipeExecutionRecord latest = getLatestActivePipe();
        if (latest == null) return null;
        return rollbackPipeExecution(latest.executionId);
    }

    /** Resets the vault to its baseline seeded graph and clears pipe history. */
    public void resetToSeedData() {
        synchronized (lock) {
            entriesById.clear();
            pipeHistory.clear();
            seedBaselineEntitiesLocked();
        }
        persistToDisk();
    }

    public static final String TODOIST_OUTBOX_FILENAME = "solos_pipe_todoist_outbox.json";

    /**
     * Securely purges all Memory Vault entities and pipe history, zero-overwriting the
     * on-disk vault file bytes AND any queued failed Todoist outbox before unlinking them.
     */
    public void purgeAll() {
        synchronized (lock) {
            entriesById.clear();
            pipeHistory.clear();
        }
        if (vaultFile == null) return;
        synchronized (ioLock) {
            zeroAndDeleteFile(vaultFile);
            zeroAndDeleteFile(new File(vaultFile.getAbsolutePath() + ".tmp"));
            File parentDir = vaultFile.getParentFile();
            if (parentDir != null) {
                zeroAndDeleteFile(new File(parentDir, TODOIST_OUTBOX_FILENAME));
            }
        }
    }

    private static void zeroAndDeleteFile(File file) {
        if (file == null || !file.exists()) return;
        long len = file.length();
        if (len > 0) {
            byte[] zeros = new byte[(int) Math.min(len, 4096L)];
            try (FileOutputStream fos = new FileOutputStream(file)) {
                long remaining = len;
                while (remaining > 0) {
                    int chunk = (int) Math.min(remaining, zeros.length);
                    fos.write(zeros, 0, chunk);
                    remaining -= chunk;
                }
                fos.getFD().sync();
            } catch (IOException ignored) {}
        }
        file.delete();
    }

    /**
     * Honestly reports the active at-rest storage protection mode.
     * On Tier-A zero-dep sideload builds this is {@link #STORAGE_MODE_PLAINTEXT_PRIVATE_NOBACKUP}
     * (UTF-8 JSON in private {@code noBackupFilesDir} protected by Android UID sandbox + OS FBE,
     * until AOSP Tier-B links Keystore-backed {@code EncryptedFile}).
     */
    public String getStorageProtectionMode() {
        return vaultFile != null ? STORAGE_MODE_PLAINTEXT_PRIVATE_NOBACKUP : STORAGE_MODE_IN_MEMORY_TEST;
    }

    /** Exports the complete inspectable Memory Vault JSON graph (entities + pipeHistory). */
    public JSONObject exportVaultJson() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("schemaVersion", SCHEMA_VERSION);
        root.put("storageProtectionMode", getStorageProtectionMode());
        root.put("applicationLevelEncrypted", false);
        root.put("exportedAtMs", System.currentTimeMillis());

        JSONArray entitiesArr = new JSONArray();
        JSONArray historyArr = new JSONArray();
        synchronized (lock) {
            for (MemoryEntry entry : entriesById.values()) {
                entitiesArr.put(entry.toJson());
            }
            for (PipeExecutionRecord rec : pipeHistory) {
                historyArr.put(rec.toJson());
            }
        }
        root.put("entities", entitiesArr);
        root.put("pipeHistory", historyArr);
        return root;
    }

    private void seedBaselineEntitiesLocked() {
        long baseTime = 1767040000000L;
        MemoryEntry rachel = new MemoryEntry(
                "mem_person_rachel",
                TYPE_PERSON,
                "Rachel · Executive Coach",
                "Weekly founder coaching · Tuesday 8:00 PM Zoom calls. Focuses on crisp product decisions & calm leadership.",
                "zoom",
                "rachel",
                Arrays.asList("coaching", "vip", "founder", "rachel", "zoom", "email"),
                Arrays.asList(
                        "Open ask: Bring 1 product decision for clarity + 1 shipping win tonight",
                        "Dec 22 session: Prioritize Universal 3rd-Party App I/O over single-app hacks",
                        "Communication style: 3 bullets max, concrete owner + date"
                ),
                Arrays.asList("us.zoom.videomeetings", "com.google.android.calendar", "com.google.android.gm", "com.todoist"),
                baseTime,
                baseTime + 3600_000L
        );

        MemoryEntry q3Launch = new MemoryEntry(
                "mem_project_q3_launch",
                TYPE_PROJECT,
                "Q3 Sol:OS Launch",
                "Flagship Daylight DC1 software milestone introducing Universal App I/O (New Input, New View, MicroApplets, Cross-App Pipes).",
                "todoist",
                "",
                Arrays.asList("solos", "launch", "q3", "dc1", "roadmap", "livepaper"),
                Arrays.asList(
                        "Zero-dep Android 13 middleware + 120Hz LivePaper grayscale overlays",
                        "4 equal pillars: Voice/Ink Input, Semantic View Lenses, MicroApplets, Cross-App Pipes"
                ),
                Arrays.asList("com.todoist", "com.google.android.calendar", "com.openai.chatgpt"),
                baseTime,
                baseTime + 1800_000L
        );

        MemoryEntry deepWork = new MemoryEntry(
                "mem_book_deep_work",
                TYPE_BOOK,
                "Cal Newport — Deep Work",
                "Rules for focused success in a distracted world. Core reading reference for Sol:OS Focus Masks and Calendar Free-Blocks.",
                "kindle",
                "",
                Arrays.asList("book", "deep-work", "focus", "kindle", "anki"),
                Arrays.asList(
                        "Ch. 2: Schedule every minute of deep work blocks before checking inbox",
                        "Key concept: Attention residue drops sharply when context switches are batched"
                ),
                Arrays.asList("com.amazon.kindle", "com.ichi2.anki", "com.google.android.calendar"),
                baseTime,
                baseTime + 900_000L
        );

        MemoryEntry timelessWay = new MemoryEntry(
                "mem_book_timeless_way",
                TYPE_BOOK,
                "Christopher Alexander — The Timeless Way of Building",
                "Architectural pattern language inspiring humane, calm computing interfaces on LivePaper.",
                "kindle",
                "",
                Arrays.asList("book", "architecture", "calm-computing", "kindle", "anki"),
                Arrays.asList(
                        "p.64: A tool becomes calm when its affordances appear exactly when needed and disappear the moment they are done."
                ),
                Arrays.asList("com.amazon.kindle", "com.ichi2.anki"),
                baseTime,
                baseTime + 1200_000L
        );

        entriesById.put(rachel.id, rachel);
        entriesById.put(q3Launch.id, q3Launch);
        entriesById.put(deepWork.id, deepWork);
        entriesById.put(timelessWay.id, timelessWay);
    }

    private int scoreEntry(MemoryEntry entry, String needle, String pkgNeedle) {
        int score = 0;

        if (!pkgNeedle.isEmpty()) {
            boolean pkgMatch = false;
            if (normalizeAppFilter(entry.sourceApp).equals(pkgNeedle)) {
                score += 20;
                pkgMatch = true;
            }
            for (String p : entry.relatedPackages) {
                String np = normalizeAppFilter(p);
                if (np.equals(pkgNeedle) || p.toLowerCase(Locale.US).contains(pkgNeedle)) {
                    score += 30;
                    pkgMatch = true;
                    break;
                }
            }
            if (!pkgMatch && needle.isEmpty()) {
                return 0;
            }
        }

        if (!needle.isEmpty()) {
            boolean textMatch = false;
            if (!entry.contactKey.isEmpty() && (entry.contactKey.equals(needle) || needle.contains(entry.contactKey) || entry.contactKey.contains(needle))) {
                score += 100;
                textMatch = true;
            }
            if (entry.title.toLowerCase(Locale.US).contains(needle)) {
                score += 60;
                textMatch = true;
            }
            if (entry.summary.toLowerCase(Locale.US).contains(needle)) {
                score += 30;
                textMatch = true;
            }
            for (String tag : entry.tags) {
                if (tag.toLowerCase(Locale.US).contains(needle) || needle.contains(tag.toLowerCase(Locale.US))) {
                    score += 40;
                    textMatch = true;
                    break;
                }
            }
            for (String note : entry.notes) {
                if (note.toLowerCase(Locale.US).contains(needle)) {
                    score += 20;
                    textMatch = true;
                    break;
                }
            }
            if (!textMatch) {
                return 0;
            }
        }

        return score;
    }

    private static String normalizeAppFilter(String pkgOrAppId) {
        if (pkgOrAppId == null) return "";
        String s = pkgOrAppId.trim().toLowerCase(Locale.US);
        if (s.isEmpty()) return "";
        if (s.contains("zoom")) return "zoom";
        if (s.contains("todoist")) return "todoist";
        if (s.contains("calendar")) return "calendar";
        if (s.contains("gm") || s.contains("mail") || s.contains("email")) return "email";
        if (s.contains("spotify")) return "spotify";
        if (s.contains("kindle")) return "kindle";
        if (s.contains("openai") || s.contains("chatgpt")) return "chatgpt";
        if (s.contains("anki")) return "anki";
        return s;
    }

    private static String normalizeType(String raw) {
        if (raw == null) return TYPE_NOTE;
        String t = raw.trim().toLowerCase(Locale.US);
        if (TYPE_PERSON.equals(t) || TYPE_PROJECT.equals(t) || TYPE_BOOK.equals(t)
                || TYPE_NOTE.equals(t) || TYPE_TASK.equals(t) || TYPE_FLASHCARD.equals(t)) {
            return t;
        }
        return TYPE_NOTE;
    }

    private boolean loadFromDisk() {
        if (vaultFile == null || !vaultFile.exists()) {
            return false;
        }
        synchronized (ioLock) {
            try {
                byte[] bytes = readAllBytes(vaultFile);
                if (bytes.length == 0) return false;
                JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
                synchronized (lock) {
                    entriesById.clear();
                    pipeHistory.clear();
                    JSONArray entArr = root.optJSONArray("entities");
                    if (entArr != null) {
                        for (int i = 0; i < entArr.length(); i++) {
                            MemoryEntry entry = MemoryEntry.fromJson(entArr.optJSONObject(i));
                            if (entry != null) {
                                entriesById.put(entry.id, entry);
                            }
                        }
                    }
                    JSONArray histArr = root.optJSONArray("pipeHistory");
                    if (histArr != null) {
                        for (int i = 0; i < histArr.length(); i++) {
                            PipeExecutionRecord rec = PipeExecutionRecord.fromJson(histArr.optJSONObject(i));
                            if (rec != null) {
                                pipeHistory.add(rec);
                            }
                        }
                    }
                }
                return true;
            } catch (Exception ignored) {
                return false;
            }
        }
    }

    private void persistToDisk() {
        if (vaultFile == null) return;
        byte[] payload;
        try {
            payload = exportVaultJson().toString(2).getBytes(StandardCharsets.UTF_8);
        } catch (JSONException e) {
            return;
        }
        synchronized (ioLock) {
            File parent = vaultFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            File tmp = new File(vaultFile.getAbsolutePath() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(payload);
                fos.getFD().sync();
            } catch (IOException e) {
                tmp.delete();
                return;
            }
            if (!tmp.renameTo(vaultFile)) {
                // Fallback overwrite if rename fails across filesystems
                try (FileOutputStream fos = new FileOutputStream(vaultFile)) {
                    fos.write(payload);
                    fos.getFD().sync();
                } catch (IOException ignored) {
                } finally {
                    tmp.delete();
                }
            }
        }
    }

    private static byte[] readAllBytes(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        }
    }

    private static List<String> copyCleanStrings(List<String> src) {
        if (src == null || src.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<>(src.size());
        for (String s : src) {
            if (s != null && !s.trim().isEmpty()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    private static JSONArray toJsonArray(List<String> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (String s : list) arr.put(s);
        }
        return arr;
    }

    private static List<String> fromJsonStringArray(JSONArray arr) {
        if (arr == null || arr.length() == 0) return Collections.emptyList();
        List<String> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    private static final class ScoredEntry {
        final MemoryEntry entry;
        final int score;

        ScoredEntry(MemoryEntry entry, int score) {
            this.entry = entry;
            this.score = score;
        }
    }
}
