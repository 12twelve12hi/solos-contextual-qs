package com.daylight.solos.contextual.io;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.PersistableBundle;
import android.provider.CalendarContract;
import android.util.Log;

import com.daylight.solos.contextual.artifact.CapturedArtifact;
import com.daylight.solos.contextual.artifact.DocAnchorResolver;
import com.daylight.solos.contextual.artifact.ExecutionReceipt;
import com.daylight.solos.contextual.artifact.PrivacyModeController;
import com.daylight.solos.contextual.model.ShimSpec;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Sol:OS Pillar 4 — Universal New Output & Cross-App Data Pipe Engine.
 *
 * Breaks the 3rd-party app silo monopoly with a deterministic 4-stage pipeline:
 * {@code SourceAdapter -> EntityExtractor -> ConsentStage (Taint & Security Gate) -> SinkAdapter}
 *
 * Built-in flagship pipes:
 * 1. {@link #PIPE_KINDLE_TO_ANKI} — Kindle highlight -> Anki Cloze card + Memory Vault
 * 2. {@link #PIPE_ZOOM_TO_TODOIST_MEMORY} — Zoom coaching takeaways -> Todoist tasks + Rachel Memory Vault
 * 3. {@link #PIPE_EMAIL_TO_CALENDAR_TODOIST} — Email -> Calendar focus block + Todoist follow-up
 * 4. {@link #PIPE_CHATGPT_TO_VAULT} — ChatGPT insights -> Multi-sink (Todoist / Anki / Markdown Vault)
 *
 * Security invariants:
 * - Hard-blocks banking, auth/2FA, password manager, wallet, and FLAG_SECURE surfaces before extraction.
 * - Requires explicit {@code userConfirmed == true} when {@code PipeSpec.requireConsent} is enabled.
 * - Logs every execution into {@link MemoryVaultStore} with deterministic rollback snapshots for 1-tap Undo.
 *
 * Zero external dependencies. Runs on Android 13 (DC1) and pure JVM unit tests ({@link #createForTest}).
 */
public final class CrossAppPipeEngine {

    private static final String TAG = "SolCrossAppPipe";

    public static final String PIPE_KINDLE_TO_ANKI = "kindle_to_anki";
    public static final String PIPE_PDF_REGION_TO_ANKI = "pdf_region_to_anki";
    public static final String PIPE_ZOOM_TO_TODOIST_MEMORY = "zoom_to_todoist_memory";
    public static final String PIPE_EMAIL_TO_CALENDAR_TODOIST = "email_to_calendar_todoist";
    public static final String PIPE_DOC_OBLIGATIONS = "doc_obligations_to_calendar_todoist";
    public static final String PIPE_WORD_OBLIGATIONS_ALIAS = "word_obligations_pipe";
    public static final String PIPE_CHATGPT_TO_VAULT = "chatgpt_to_vault";
    public static final String PIPE_CUSTOM = "custom_ai_pipe";

    public static final String UNDO_SCOPE_FULL_LOCAL = "full_local";
    public static final String UNDO_SCOPE_LOCAL_RECORD_ONLY = "local_record_only";
    public static final String UNDO_SCOPE_NONE = "none";

    public static final String SINK_ANKI = "anki";
    public static final String SINK_TODOIST = "todoist";
    public static final String SINK_CALENDAR = "calendar";
    public static final String SINK_MEMORY_VAULT = "memory_vault";
    public static final String SINK_MARKDOWN_VAULT = "markdown_vault";
    public static final String SINK_CLIPBOARD = "clipboard";

    public static final Set<String> ALLOWED_SINKS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    SINK_ANKI,
                    SINK_TODOIST,
                    SINK_CALENDAR,
                    SINK_MEMORY_VAULT,
                    SINK_MARKDOWN_VAULT,
                    SINK_CLIPBOARD
            ))
    );

    public static final String ANKI_PACKAGE = "com.ichi2.anki";
    public static final String ANKI_ACTION_SYNC = "com.ichi2.anki.DO_SYNC";
    public static final String TODOIST_PACKAGE = "com.todoist";
    public static final String TODOIST_PREFS_NAME = "solos_contextual_ink_prefs";
    public static final String TODOIST_KEY_API_TOKEN = "todoist_api_token";
    private static final String TODOIST_TASKS_API = "https://api.todoist.com/api/v1/tasks";

    private static final Set<String> BLOCKED_PACKAGE_PREFIXES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "com.chase.",
                    "com.bankofamerica.",
                    "com.wf.wellsfargomobile",
                    "com.wellsfargo.",
                    "com.citi.",
                    "com.citibank.",
                    "com.usbank.",
                    "com.capitalone.",
                    "com.pnc.",
                    "com.ally.",
                    "com.schwab.",
                    "com.fidelity.",
                    "com.vanguard.",
                    "com.mybank.",
                    "com.firstbank.",
                    "com.americanexpress.",
                    "com.paypal.",
                    "com.venmo",
                    "com.coinbase.",
                    "com.robinhood.",
                    "com.agilebits.onepassword",
                    "com.onepassword.",
                    "com.x8bit.bitwarden",
                    "com.lastpass.",
                    "com.dashlane",
                    "com.google.android.apps.authenticator2",
                    "com.authy.",
                    "com.duosecurity.",
                    "com.okta.",
                    "com.azure.authenticator",
                    "com.samsung.android.samsungpass",
                    "proton.android.pass",
                    "com.yubico.",
                    "com.beemdevelopment.aegis",
                    "epic.mychart",
                    "com.google.android.healthconnect",
                    "com.betterhelp.",
                    "com.talkspace.",
                    "com.android.permissioncontroller",
                    "com.google.android.permissioncontroller",
                    "com.android.packageinstaller",
                    "com.android.gms.auth",
                    "com.android.systemui.keyguard"
            ))
    );

    // Segment-bounded banking match so student exam-prep apps (com.uworld.qbank, org.medschool.questionbank,
    // com.example.databank) are NEVER falsely blocked while real banking packages stay 100% hard-blocked.
    private static final Pattern BANKING_PACKAGE_PATTERN = Pattern.compile(
            "(^|[._-])(bank|mbank|ebank|mybank|usbank|citibank|firstbank|netbank|neobank)([._-]|$)|banking"
    );

    private static final String[] BLOCKED_PACKAGE_KEYWORDS = {
            "authenticator", "password", "keychain", "wallet", "passkey", "2fa", "totp"
    };

    private static final ExecutorService NETWORK_EXECUTOR = Executors.newSingleThreadExecutor();

    private final Context context; // null in pure-JVM test mode
    private final MemoryVaultStore memoryVault;
    private final File markdownVaultDir;
    private PrivacyModeController privacyModeController;

    /**
     * Declarative pipe definition (aligns with {@code .solshim/2.0} {@code outputPipes[]}).
     */
    public static final class PipeSpec {
        public final String pipeId;
        public final String title;
        public final String sourceApp;
        public final String sourcePackage;
        public final String extractorKind;
        public final List<String> sinks;
        public final boolean requireConsent;
        public final boolean writeToMemoryVault;
        public final String memoryTargetEntryId;

        public PipeSpec(
                String pipeId,
                String title,
                String sourceApp,
                String sourcePackage,
                String extractorKind,
                List<String> sinks,
                boolean requireConsent,
                boolean writeToMemoryVault,
                String memoryTargetEntryId
        ) {
            this.pipeId = (pipeId != null && !pipeId.trim().isEmpty()) ? pipeId.trim() : PIPE_CUSTOM;
            this.title = (title != null && !title.trim().isEmpty()) ? title.trim() : this.pipeId;
            this.sourceApp = sourceApp != null ? sourceApp.trim() : "unknown";
            this.sourcePackage = sourcePackage != null ? sourcePackage.trim() : "";
            this.extractorKind = (extractorKind != null && !extractorKind.trim().isEmpty())
                    ? extractorKind.trim() : "structured_export";
            List<String> cleanSinks = new ArrayList<>();
            if (sinks != null) {
                for (String s : sinks) {
                    if (s != null && !s.trim().isEmpty()) cleanSinks.add(s.trim().toLowerCase(Locale.US));
                }
            }
            if (cleanSinks.isEmpty()) {
                cleanSinks.add(SINK_MEMORY_VAULT);
            }
            this.sinks = Collections.unmodifiableList(cleanSinks);
            this.requireConsent = requireConsent;
            this.writeToMemoryVault = writeToMemoryVault;
            this.memoryTargetEntryId = memoryTargetEntryId != null ? memoryTargetEntryId.trim() : "";
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("pipeId", pipeId);
            obj.put("title", title);
            obj.put("sourceApp", sourceApp);
            obj.put("sourcePackage", sourcePackage);
            obj.put("extractorKind", extractorKind);
            JSONArray sArr = new JSONArray();
            for (String s : sinks) sArr.put(s);
            obj.put("sinks", sArr);
            obj.put("requireConsent", requireConsent);
            obj.put("writeToMemoryVault", writeToMemoryVault);
            obj.put("memoryTargetEntryId", memoryTargetEntryId);
            return obj;
        }

        public static PipeSpec fromJson(JSONObject obj) {
            if (obj == null) return builtin(PIPE_KINDLE_TO_ANKI);
            String id = obj.optString("pipeId", "");
            boolean memoryOptOut = (obj.has("saveToMemory") && !obj.optBoolean("saveToMemory", true))
                    || (obj.has("writeToMemoryVault") && !obj.optBoolean("writeToMemoryVault", true));
            JSONArray rawSinks = obj.optJSONArray("sinks");
            if (rawSinks == null || rawSinks.length() == 0) {
                rawSinks = obj.optJSONArray("targetSinks");
            }
            if (!id.isEmpty() && rawSinks == null && !obj.has("extractorKind")) {
                PipeSpec preset = builtinOrNull(id);
                if (preset != null) {
                    if (!memoryOptOut) return preset;
                    List<String> filtered = new ArrayList<>();
                    for (String s : preset.sinks) {
                        if (!SINK_MEMORY_VAULT.equals(s)) filtered.add(s);
                    }
                    return new PipeSpec(
                            preset.pipeId, preset.title, preset.sourceApp, preset.sourcePackage,
                            preset.extractorKind, filtered, preset.requireConsent, false, "");
                }
            }
            List<String> sinkList = new ArrayList<>();
            if (rawSinks != null) {
                for (int i = 0; i < rawSinks.length(); i++) {
                    String s = rawSinks.optString(i, "").trim().toLowerCase(Locale.US);
                    if (s.isEmpty()) continue;
                    if (memoryOptOut && SINK_MEMORY_VAULT.equals(s)) continue;
                    sinkList.add(s);
                }
            }
            PipeSpec preset = !id.isEmpty() ? builtinOrNull(id) : null;
            if (sinkList.isEmpty() && preset != null) {
                for (String s : preset.sinks) {
                    if (memoryOptOut && SINK_MEMORY_VAULT.equals(s)) continue;
                    sinkList.add(s);
                }
            }
            String defaultExtractor = preset != null ? preset.extractorKind : "structured_export";
            String defaultSourceApp = preset != null ? preset.sourceApp : "unknown";
            String defaultSourcePkg = preset != null ? preset.sourcePackage : "";
            String defaultMemTarget = memoryOptOut ? "" : (preset != null ? preset.memoryTargetEntryId : "");
            return new PipeSpec(
                    id.isEmpty() ? PIPE_CUSTOM : id,
                    obj.optString("title", preset != null ? preset.title : (id.isEmpty() ? "Custom Cross-App Pipe" : id)),
                    obj.optString("sourceApp", defaultSourceApp),
                    obj.optString("sourcePackage", defaultSourcePkg),
                    obj.optString("extractorKind", defaultExtractor),
                    sinkList,
                    obj.optBoolean("requireConsent", obj.optBoolean("requiresConsent", true)),
                    !memoryOptOut && sinkList.contains(SINK_MEMORY_VAULT),
                    obj.optString("memoryTargetEntryId", defaultMemTarget)
            );
        }

        public static PipeSpec builtin(String pipeId) {
            PipeSpec preset = builtinOrNull(pipeId);
            return preset != null ? preset : new PipeSpec(
                    pipeId != null ? pipeId : PIPE_CUSTOM,
                    "Custom AI Cross-App Pipe",
                    "any",
                    "",
                    "structured_export",
                    Arrays.asList(SINK_MEMORY_VAULT, SINK_CLIPBOARD),
                    true,
                    true,
                    ""
            );
        }

        private static PipeSpec builtinOrNull(String pipeId) {
            if (PIPE_KINDLE_TO_ANKI.equals(pipeId)) {
                return new PipeSpec(
                        PIPE_KINDLE_TO_ANKI,
                        "Kindle -> Anki Cloze Card Pipe",
                        "kindle",
                        "com.amazon.kindle",
                        "cloze_flashcard",
                        Arrays.asList(SINK_ANKI, SINK_MEMORY_VAULT),
                        true,
                        true,
                        "mem_book_timeless_way"
                );
            }
            if (PIPE_PDF_REGION_TO_ANKI.equals(pipeId)) {
                return new PipeSpec(
                        PIPE_PDF_REGION_TO_ANKI,
                        "PDF Textbook Region -> Anki Cloze Card",
                        "pdf_textbook",
                        "com.xodo.pdf.reader",
                        "cloze_flashcard",
                        Arrays.asList(SINK_ANKI, SINK_MEMORY_VAULT),
                        true,
                        true,
                        ""
                );
            }
            if (PIPE_ZOOM_TO_TODOIST_MEMORY.equals(pipeId)) {
                return new PipeSpec(
                        PIPE_ZOOM_TO_TODOIST_MEMORY,
                        "Zoom -> Todoist + Personal Memory Pipe",
                        "zoom",
                        "us.zoom.videomeetings",
                        "meeting_takeaways",
                        Arrays.asList(SINK_TODOIST, SINK_MEMORY_VAULT),
                        true,
                        true,
                        "mem_person_rachel"
                );
            }
            if (PIPE_EMAIL_TO_CALENDAR_TODOIST.equals(pipeId)) {
                return new PipeSpec(
                        PIPE_EMAIL_TO_CALENDAR_TODOIST,
                        "Email -> Calendar Focus Block + Todoist Follow-Up",
                        "email",
                        "com.google.android.gm",
                        "email_schedule_task",
                        Arrays.asList(SINK_CALENDAR, SINK_TODOIST, SINK_MEMORY_VAULT),
                        true,
                        true,
                        "mem_person_rachel"
                );
            }
            if (PIPE_DOC_OBLIGATIONS.equals(pipeId) || PIPE_WORD_OBLIGATIONS_ALIAS.equals(pipeId)) {
                return new PipeSpec(
                        PIPE_DOC_OBLIGATIONS,
                        "Document Obligations -> Calendar + Todoist + Memory",
                        "word",
                        "com.microsoft.office.word",
                        "email_schedule_task",
                        Arrays.asList(SINK_CALENDAR, SINK_TODOIST, SINK_MEMORY_VAULT),
                        true,
                        true,
                        ""
                );
            }
            if (PIPE_CHATGPT_TO_VAULT.equals(pipeId)) {
                return new PipeSpec(
                        PIPE_CHATGPT_TO_VAULT,
                        "ChatGPT -> Multi-Sink Export Pipe",
                        "chatgpt",
                        "com.openai.chatgpt",
                        "structured_export",
                        Arrays.asList(SINK_TODOIST, SINK_ANKI, SINK_MARKDOWN_VAULT, SINK_MEMORY_VAULT),
                        true,
                        true,
                        "mem_project_q3_launch"
                );
            }
            return null;
        }

        public static List<PipeSpec> listBuiltinPipes() {
            return Collections.unmodifiableList(Arrays.asList(
                    builtin(PIPE_KINDLE_TO_ANKI),
                    builtin(PIPE_PDF_REGION_TO_ANKI),
                    builtin(PIPE_ZOOM_TO_TODOIST_MEMORY),
                    builtin(PIPE_EMAIL_TO_CALENDAR_TODOIST),
                    builtin(PIPE_DOC_OBLIGATIONS),
                    builtin(PIPE_CHATGPT_TO_VAULT)
            ));
        }
    }

    /**
     * Intermediate staged payload emitted before SinkAdapter dispatch (powers the ConsentStage preview sheet).
     * Carries an immutable {@link CapturedArtifact} provenance contract and explicit {@code saveToMemory} stance.
     */
    public static final class StagedPipePayload {
        public final String stageId;
        public final PipeSpec spec;
        public final boolean blocked;
        public final String blockReason;
        public final boolean awaitingUserInput;
        public final String status;
        public final JSONObject extractedEntities;
        public final List<String> plannedSinks;
        public final boolean consentRequired;
        public final boolean saveToMemory;
        public final CapturedArtifact artifact;

        public StagedPipePayload(
                String stageId,
                PipeSpec spec,
                boolean blocked,
                String blockReason,
                JSONObject extractedEntities,
                List<String> plannedSinks,
                boolean consentRequired
        ) {
            this(stageId, spec, blocked, blockReason, false,
                    blocked ? "blocked" : "staged", extractedEntities, plannedSinks, consentRequired,
                    spec != null && spec.writeToMemoryVault, null);
        }

        public StagedPipePayload(
                String stageId,
                PipeSpec spec,
                boolean blocked,
                String blockReason,
                boolean awaitingUserInput,
                String status,
                JSONObject extractedEntities,
                List<String> plannedSinks,
                boolean consentRequired
        ) {
            this(stageId, spec, blocked, blockReason, awaitingUserInput, status, extractedEntities,
                    plannedSinks, consentRequired,
                    spec != null && spec.writeToMemoryVault && plannedSinks != null && plannedSinks.contains(SINK_MEMORY_VAULT),
                    null);
        }

        public StagedPipePayload(
                String stageId,
                PipeSpec spec,
                boolean blocked,
                String blockReason,
                boolean awaitingUserInput,
                String status,
                JSONObject extractedEntities,
                List<String> plannedSinks,
                boolean consentRequired,
                boolean saveToMemory,
                CapturedArtifact artifact
        ) {
            this.stageId = stageId;
            this.spec = spec;
            this.blocked = blocked;
            this.blockReason = blockReason != null ? blockReason : "";
            this.awaitingUserInput = awaitingUserInput;
            this.status = status != null ? status : (blocked ? "blocked" : (awaitingUserInput ? "awaiting_user_input" : "staged"));
            this.extractedEntities = extractedEntities != null ? extractedEntities : new JSONObject();
            this.plannedSinks = Collections.unmodifiableList(new ArrayList<>(plannedSinks != null ? plannedSinks : Collections.emptyList()));
            this.consentRequired = consentRequired;
            this.saveToMemory = saveToMemory;
            this.artifact = artifact;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("stageId", stageId);
            obj.put("pipe", spec.toJson());
            obj.put("blocked", blocked);
            obj.put("blockReason", blockReason);
            obj.put("awaitingUserInput", awaitingUserInput);
            obj.put("status", status);
            obj.put("extractedEntities", extractedEntities);
            JSONArray sArr = new JSONArray();
            for (String s : plannedSinks) sArr.put(s);
            obj.put("plannedSinks", sArr);
            obj.put("consentRequired", consentRequired);
            obj.put("saveToMemory", saveToMemory);
            if (artifact != null) {
                obj.put("artifactId", artifact.artifactId);
                obj.put("docAnchorUri", artifact.docAnchorUri);
                obj.put("artifact", artifact.toJson());
            }
            return obj;
        }
    }

    /** Per-sink dispatch receipt recorded for honest delivery state, undo scope, and fallback diagnostics. */
    public static final class SinkReceipt {
        public final String sink;
        public final String channel;
        public final boolean success;
        public final String deliveryState;
        public final String undoScope;
        public final String detail;
        public final String createdResourceId;

        public SinkReceipt(String sink, String channel, boolean success, String detail, String createdResourceId) {
            this(sink, channel, success,
                    success ? "committed" : "failed",
                    SINK_MEMORY_VAULT.equals(sink) || SINK_MARKDOWN_VAULT.equals(sink)
                            ? UNDO_SCOPE_FULL_LOCAL : UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    detail, createdResourceId);
        }

        public SinkReceipt(
                String sink,
                String channel,
                boolean success,
                String deliveryState,
                String undoScope,
                String detail,
                String createdResourceId
        ) {
            this.sink = sink;
            this.channel = channel;
            this.success = success;
            this.deliveryState = deliveryState != null ? deliveryState : (success ? "committed" : "failed");
            this.undoScope = undoScope != null ? undoScope : UNDO_SCOPE_LOCAL_RECORD_ONLY;
            this.detail = detail != null ? detail : "";
            this.createdResourceId = createdResourceId != null ? createdResourceId : "";
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("sink", sink);
            obj.put("channel", channel);
            obj.put("success", success);
            obj.put("deliveryState", deliveryState);
            obj.put("undoScope", undoScope);
            obj.put("detail", detail);
            obj.put("createdResourceId", createdResourceId);
            return obj;
        }
    }

    /** Final result returned to UI, IPC callers, and test harnesses. */
    public static final class PipeExecutionResult {
        public final boolean success;
        public final boolean blocked;
        public final String status;
        public final String undoScope;
        public final String message;
        public final String executionId;
        public final PipeSpec spec;
        public final List<SinkReceipt> receipts;
        public final MemoryVaultStore.PipeExecutionRecord auditRecord;
        public final CapturedArtifact artifact;
        public final ExecutionReceipt executionReceipt;

        public PipeExecutionResult(
                boolean success,
                boolean blocked,
                String status,
                String message,
                String executionId,
                PipeSpec spec,
                List<SinkReceipt> receipts,
                MemoryVaultStore.PipeExecutionRecord auditRecord
        ) {
            this(success, blocked, status, UNDO_SCOPE_LOCAL_RECORD_ONLY, message, executionId, spec, receipts, auditRecord, null, null);
        }

        public PipeExecutionResult(
                boolean success,
                boolean blocked,
                String status,
                String undoScope,
                String message,
                String executionId,
                PipeSpec spec,
                List<SinkReceipt> receipts,
                MemoryVaultStore.PipeExecutionRecord auditRecord
        ) {
            this(success, blocked, status, undoScope, message, executionId, spec, receipts, auditRecord, null, null);
        }

        public PipeExecutionResult(
                boolean success,
                boolean blocked,
                String status,
                String undoScope,
                String message,
                String executionId,
                PipeSpec spec,
                List<SinkReceipt> receipts,
                MemoryVaultStore.PipeExecutionRecord auditRecord,
                CapturedArtifact artifact,
                ExecutionReceipt executionReceipt
        ) {
            this.success = success;
            this.blocked = blocked;
            this.status = status;
            this.undoScope = undoScope != null ? undoScope : UNDO_SCOPE_NONE;
            this.message = message != null ? message : "";
            this.executionId = executionId != null ? executionId : "";
            this.spec = spec;
            this.receipts = Collections.unmodifiableList(new ArrayList<>(receipts != null ? receipts : Collections.emptyList()));
            this.auditRecord = auditRecord;
            this.artifact = artifact;
            this.executionReceipt = executionReceipt != null
                    ? executionReceipt
                    : deriveExecutionReceipt(this.success, this.blocked, this.status, this.undoScope, this.message, this.spec, this.receipts, this.artifact);
        }

        private static ExecutionReceipt deriveExecutionReceipt(
                boolean success,
                boolean blocked,
                String status,
                String undoScope,
                String message,
                PipeSpec spec,
                List<SinkReceipt> receipts,
                CapturedArtifact artifact
        ) {
            String target = spec != null ? spec.pipeId : PIPE_CUSTOM;
            String artId = artifact != null ? artifact.artifactId : "";
            if (blocked || "blocked".equals(status) || "error".equals(status)) {
                return ExecutionReceipt.unavailable(target, message, artId);
            }
            if ("awaiting_user_input".equals(status) || "consent_required".equals(status) || "needs_user_action".equals(status)) {
                return ExecutionReceipt.needsUserAction(target, message, artId);
            }
            boolean anyNeedsAction = false;
            boolean anyQueued = false;
            for (SinkReceipt r : receipts) {
                if ("needs_user_action".equals(r.deliveryState) || "intent_launched".equals(r.deliveryState)
                        || "clipboard_fallback".equals(r.deliveryState)) {
                    anyNeedsAction = true;
                } else if ("queued_async".equals(r.deliveryState) || "dispatched_local_outbox".equals(r.deliveryState)) {
                    anyQueued = true;
                }
            }
            if (anyNeedsAction) {
                return ExecutionReceipt.needsUserAction(target, message, artId);
            }
            if (anyQueued || "queued_async".equals(status)) {
                return ExecutionReceipt.queued(target, message, artId);
            }
            if (success) {
                ExecutionReceipt.UndoScope scope = UNDO_SCOPE_FULL_LOCAL.equals(undoScope)
                        ? ExecutionReceipt.UndoScope.FULL_LOCAL
                        : (UNDO_SCOPE_LOCAL_RECORD_ONLY.equals(undoScope)
                                ? ExecutionReceipt.UndoScope.LOCAL_RECORD_ONLY
                                : ExecutionReceipt.UndoScope.NOT_APPLICABLE);
                return ExecutionReceipt.applied(target, message, "", scope, artId);
            }
            return ExecutionReceipt.needsUserAction(target, message, artId);
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("success", success);
            obj.put("blocked", blocked);
            obj.put("status", status);
            obj.put("undoScope", undoScope);
            obj.put("message", message);
            obj.put("executionId", executionId);
            if (spec != null) obj.put("pipe", spec.toJson());
            JSONArray rArr = new JSONArray();
            for (SinkReceipt r : receipts) rArr.put(r.toJson());
            obj.put("receipts", rArr);
            if (auditRecord != null) obj.put("auditRecord", auditRecord.toJson());
            if (artifact != null) {
                obj.put("artifactId", artifact.artifactId);
                obj.put("docAnchorUri", artifact.docAnchorUri);
                obj.put("artifact", artifact.toJson());
            }
            if (executionReceipt != null) {
                obj.put("receipt", executionReceipt.toJson());
            }
            return obj;
        }
    }

    public CrossAppPipeEngine(Context context, MemoryVaultStore memoryVault) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.memoryVault = memoryVault != null
                ? memoryVault
                : (this.context != null ? MemoryVaultStore.getInstance(this.context) : MemoryVaultStore.createForTest());
        this.markdownVaultDir = this.context != null
                ? new File(this.context.getFilesDir(), "solos_markdown_vault")
                : null;
        this.privacyModeController = this.context != null
                ? PrivacyModeController.getInstance(this.context)
                : PrivacyModeController.createForTest();
    }

    /** Pure-JVM constructor for automated unit tests (no Android Context required). */
    public static CrossAppPipeEngine createForTest(MemoryVaultStore memoryVault) {
        return new CrossAppPipeEngine(null, memoryVault != null ? memoryVault : MemoryVaultStore.createForTest());
    }

    public PrivacyModeController getPrivacyModeController() {
        return privacyModeController;
    }

    public void setPrivacyModeController(PrivacyModeController controller) {
        if (controller != null) {
            this.privacyModeController = controller;
        }
    }

    public MemoryVaultStore getMemoryVault() {
        return memoryVault;
    }

    /**
     * Hard security taint boundary: blocks banking, password managers, authenticators, and wallets
     * from ever being read or piped across apps, while allowing student exam-prep QBank apps.
     */
    public static boolean isSourcePackageBlocked(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return false;
        String lower = packageName.trim().toLowerCase(Locale.US);
        for (String prefix : BLOCKED_PACKAGE_PREFIXES) {
            if (lower.startsWith(prefix) || lower.equals(prefix)) {
                return true;
            }
        }
        if (BANKING_PACKAGE_PATTERN.matcher(lower).find()) {
            return true;
        }
        for (String kw : BLOCKED_PACKAGE_KEYWORDS) {
            if (lower.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    /** Returns true iff {@code sink} is a registered, allowlisted logical Sol:OS sink ID. */
    public static boolean isSinkAllowed(String sink) {
        if (sink == null) return false;
        String normalized = sink.trim().toLowerCase(Locale.US);
        if (normalized.isEmpty()) return false;
        if (normalized.startsWith("http://") || normalized.startsWith("https://")
                || normalized.contains("://") || normalized.contains("webhook")) {
            return false;
        }
        return ALLOWED_SINKS.contains(normalized);
    }

    private static String validateSinksAndOverrides(PipeSpec spec, JSONObject ctx) {
        for (String s : spec.sinks) {
            if (!isSinkAllowed(s)) {
                return "Blocked by Sol:OS Data-Flow Policy: Untrusted or unknown sink rejected (" + s + ").";
            }
        }
        JSONArray overrideSinks = ctx != null ? ctx.optJSONArray("sinks") : null;
        if (overrideSinks != null && overrideSinks.length() > 0) {
            Set<String> declared = new HashSet<>(spec.sinks);
            for (int i = 0; i < overrideSinks.length(); i++) {
                String raw = overrideSinks.optString(i, "").trim().toLowerCase(Locale.US);
                if (!isSinkAllowed(raw)) {
                    return "Blocked by Sol:OS Data-Flow Policy: Untrusted or unknown sink override rejected (" + raw + ").";
                }
                if (!declared.contains(raw)) {
                    return "Blocked by Sol:OS Data-Flow Policy: Runtime sink override cannot escalate beyond declared PipeSpec sinks (" + raw + ").";
                }
            }
        }
        return null;
    }

    /** Stage 1–2: Validates taint boundary, sink allowlist, and extracts structured entities for ConsentStage review. */
    public StagedPipePayload stagePipeById(String pipeId, JSONObject sourceContext) {
        return stagePipe(PipeSpec.builtin(pipeId), sourceContext);
    }

    /** Stage 1–2 with explicit immutable {@link CapturedArtifact} provenance (Astra Council Decision #8B). */
    public StagedPipePayload stagePipe(PipeSpec spec, CapturedArtifact artifact, JSONObject extraContext) {
        JSONObject merged = new JSONObject();
        if (extraContext != null) {
            java.util.Iterator<String> keys = extraContext.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                try { merged.put(k, extraContext.opt(k)); } catch (JSONException ignored) {}
            }
        }
        if (artifact != null) {
            try {
                merged.put("artifact", artifact.toJson());
                if (!artifact.sourcePackage.isEmpty() && !merged.has("sourcePackage")) {
                    merged.put("sourcePackage", artifact.sourcePackage);
                }
                if (!artifact.title.isEmpty() && !merged.has("title")) {
                    merged.put("title", artifact.title);
                }
                if (!artifact.contentText.isEmpty() && !merged.has("text") && !merged.has("highlight")) {
                    merged.put("text", artifact.contentText);
                }
                if (!artifact.docAnchorUri.isEmpty() && !merged.has("docAnchorUri")) {
                    merged.put("docAnchorUri", artifact.docAnchorUri);
                }
                if (CapturedArtifact.TAINT_RESTRICTED.equals(artifact.taintLevel)) {
                    merged.put("flagSecure", true);
                }
            } catch (JSONException ignored) {}
        }
        return stagePipe(spec, merged);
    }

    /** Stage 1–2: Validates taint boundary, sink allowlist, CapturedArtifact integrity, and extracts entities. */
    public StagedPipePayload stagePipe(PipeSpec spec, JSONObject sourceContext) {
        PipeSpec effectiveSpec = spec != null ? spec : PipeSpec.builtin(PIPE_CUSTOM);
        JSONObject ctx = sourceContext != null ? sourceContext : new JSONObject();
        String stageId = "stage_" + UUID.randomUUID().toString().substring(0, 8);

        // Determine explicit saveToMemory opt-out across BOTH PipeSpec and sourceContext
        boolean explicitOptOut = (ctx.has("saveToMemory") && !ctx.optBoolean("saveToMemory", true))
                || (ctx.has("writeToMemoryVault") && !ctx.optBoolean("writeToMemoryVault", true))
                || !effectiveSpec.writeToMemoryVault;

        // Parse explicit CapturedArtifact if provided in sourceContext
        CapturedArtifact providedArtifact = extractProvidedArtifact(ctx);
        if (providedArtifact != null && !providedArtifact.verifyIntegrity()) {
            return new StagedPipePayload(
                    stageId,
                    effectiveSpec,
                    true,
                    "Blocked by Sol:OS Artifact Policy: CapturedArtifact SHA-256 contentHash verification failed.",
                    false,
                    "blocked",
                    new JSONObject(),
                    Collections.emptyList(),
                    true,
                    false,
                    providedArtifact
            );
        }

        String sourcePkg = (providedArtifact != null && !providedArtifact.sourcePackage.isEmpty())
                ? providedArtifact.sourcePackage
                : ctx.optString("sourcePackage", effectiveSpec.sourcePackage);
        boolean flagSecure = ctx.optBoolean("flagSecure", false)
                || (providedArtifact != null && CapturedArtifact.TAINT_RESTRICTED.equals(providedArtifact.taintLevel));
        if (flagSecure) {
            return new StagedPipePayload(
                    stageId,
                    effectiveSpec,
                    true,
                    "Blocked by Sol:OS Data-Flow Policy: FLAG_SECURE protected surface cannot be piped.",
                    false,
                    "blocked",
                    new JSONObject(),
                    Collections.emptyList(),
                    true,
                    false,
                    providedArtifact
            );
        }
        if (isSourcePackageBlocked(sourcePkg)) {
            return new StagedPipePayload(
                    stageId,
                    effectiveSpec,
                    true,
                    "Blocked by Sol:OS Data-Flow Policy: Sensitive package excluded (" + sourcePkg + ").",
                    false,
                    "blocked",
                    new JSONObject(),
                    Collections.emptyList(),
                    true,
                    false,
                    providedArtifact
            );
        }

        String sinkBlockReason = validateSinksAndOverrides(effectiveSpec, ctx);
        if (sinkBlockReason != null) {
            return new StagedPipePayload(
                    stageId,
                    effectiveSpec,
                    true,
                    sinkBlockReason,
                    false,
                    "blocked",
                    new JSONObject(),
                    Collections.emptyList(),
                    true,
                    false,
                    providedArtifact
            );
        }

        // Validate optional docAnchorUri strictly before staging
        String rawAnchorUri = ctx.optString("docAnchorUri", providedArtifact != null ? providedArtifact.docAnchorUri : "").trim();
        if (!rawAnchorUri.isEmpty() && !DocAnchorResolver.isValid(rawAnchorUri)) {
            return new StagedPipePayload(
                    stageId,
                    effectiveSpec,
                    true,
                    "Blocked by Sol:OS Artifact Policy: Invalid or unsafe solos://doc-anchor/v1 URI.",
                    false,
                    "blocked",
                    new JSONObject(),
                    Collections.emptyList(),
                    true,
                    false,
                    providedArtifact
            );
        }

        JSONObject extracted = extractEntities(effectiveSpec, ctx);
        boolean awaitingInput = extracted.optBoolean("awaitingUserInput", false);
        List<String> plannedSinks = new ArrayList<>(resolvePlannedSinks(effectiveSpec, ctx));
        if (explicitOptOut) {
            plannedSinks.remove(SINK_MEMORY_VAULT);
        }
        boolean saveToMemory = !explicitOptOut && plannedSinks.contains(SINK_MEMORY_VAULT);

        // Enforce CapturedArtifact allowedSinks boundary when explicit artifact declares allowedSinks
        if (providedArtifact != null && !providedArtifact.allowedSinks.isEmpty()) {
            for (String sink : plannedSinks) {
                if (!providedArtifact.isSinkAllowed(sink)) {
                    return new StagedPipePayload(
                            stageId,
                            effectiveSpec,
                            true,
                            "Blocked by CapturedArtifact Policy: sink '" + sink + "' not in artifact.allowedSinks.",
                            false,
                            "blocked",
                            new JSONObject(),
                            Collections.emptyList(),
                            true,
                            false,
                            providedArtifact
                    );
                }
            }
        }

        // Bind immutable CapturedArtifact provenance when live/staged content exists
        CapturedArtifact boundArtifact = providedArtifact;
        if (boundArtifact == null && !awaitingInput) {
            String contentText = deriveArtifactContentText(ctx, extracted);
            String title = ctx.optString("bookTitle",
                    ctx.optString("subject",
                            ctx.optString("docTitle",
                                    ctx.optString("title", effectiveSpec.title))));
            boundArtifact = new CapturedArtifact.Builder()
                    .sourcePackage(sourcePkg)
                    .sourceAppId(effectiveSpec.sourceApp)
                    .docAnchorUri(rawAnchorUri)
                    .title(title)
                    .contentText(contentText)
                    .provenance(extracted.optString("provenance", "explicit_capture"))
                    .privacyModeAtCapture(privacyModeController != null
                            ? privacyModeController.getMode()
                            : PrivacyModeController.MODE_LOCAL_STRICT)
                    .allowedSinks(plannedSinks)
                    .taintLevel(CapturedArtifact.TAINT_PRIVATE)
                    .build();
        }
        if (boundArtifact != null) {
            try {
                extracted.put("artifactId", boundArtifact.artifactId);
                if (!boundArtifact.docAnchorUri.isEmpty()) {
                    extracted.put("docAnchorUri", boundArtifact.docAnchorUri);
                }
            } catch (JSONException ignored) {}
        }

        return new StagedPipePayload(
                stageId,
                effectiveSpec,
                false,
                "",
                awaitingInput,
                awaitingInput ? "awaiting_user_input" : "staged",
                extracted,
                plannedSinks,
                effectiveSpec.requireConsent,
                saveToMemory,
                boundArtifact
        );
    }

    private static CapturedArtifact extractProvidedArtifact(JSONObject ctx) {
        if (ctx == null) return null;
        try {
            JSONObject obj = ctx.optJSONObject("artifact");
            if (obj == null) obj = ctx.optJSONObject("capturedArtifact");
            if (obj != null) return CapturedArtifact.fromJson(obj);
            String raw = ctx.optString("stagedArtifactJson", "").trim();
            if (!raw.isEmpty()) return CapturedArtifact.fromJsonString(raw);
        } catch (Throwable ignored) {}
        return null;
    }

    private static String deriveArtifactContentText(JSONObject ctx, JSONObject extracted) {
        String[] keys = { "highlight", "text", "note", "equation", "takeawaySummary", "subject", "taskTitle" };
        for (String k : keys) {
            String v = ctx.optString(k, "").trim();
            if (!v.isEmpty()) return v;
        }
        return extracted.optString("memoryNote", "");
    }

    /** Stage 3–4: Verifies consent, CapturedArtifact provenance, dispatches to sinks, and respects saveToMemory=false. */
    public PipeExecutionResult executeStaged(StagedPipePayload staged, boolean userConfirmed) {
        if (staged == null) {
            return new PipeExecutionResult(false, false, "error", UNDO_SCOPE_NONE, "Staged payload is null", "", null, Collections.emptyList(), null);
        }
        String execId = "pipe_" + UUID.randomUUID().toString().substring(0, 8);

        if (staged.blocked) {
            // Astra V3 Privacy: NEVER persist confidential extractedEntities on blocked pipes; skip vault write when saveToMemory=false
            MemoryVaultStore.PipeExecutionRecord blockedRec = null;
            if (staged.saveToMemory) {
                blockedRec = new MemoryVaultStore.PipeExecutionRecord(
                        execId,
                        staged.spec.pipeId,
                        staged.spec.sourceApp,
                        staged.plannedSinks,
                        "blocked",
                        staged.blockReason,
                        System.currentTimeMillis(),
                        "{}",
                        "{}",
                        false
                );
                memoryVault.recordPipeExecution(blockedRec);
            }
            return new PipeExecutionResult(false, true, "blocked", UNDO_SCOPE_NONE, staged.blockReason, execId, staged.spec, Collections.emptyList(), blockedRec, staged.artifact,
                    ExecutionReceipt.unavailable(staged.spec != null ? staged.spec.pipeId : PIPE_CUSTOM, staged.blockReason, staged.artifact != null ? staged.artifact.artifactId : ""));
        }

        if (staged.awaitingUserInput) {
            String msg = "No live source content captured yet — enter or capture content before running this pipe.";
            return new PipeExecutionResult(
                    false,
                    false,
                    "awaiting_user_input",
                    UNDO_SCOPE_NONE,
                    msg,
                    execId,
                    staged.spec,
                    Collections.emptyList(),
                    null,
                    staged.artifact,
                    ExecutionReceipt.needsUserAction(staged.spec.pipeId, msg, staged.artifact != null ? staged.artifact.artifactId : "")
            );
        }

        // Astra V3 Provenance Requirement: every executed pipe must carry an intact CapturedArtifact
        if (staged.artifact == null || !staged.artifact.verifyIntegrity()) {
            String msg = "Refused pipe execution: missing or tampered CapturedArtifact provenance.";
            return new PipeExecutionResult(
                    false,
                    true,
                    "blocked",
                    UNDO_SCOPE_NONE,
                    msg,
                    execId,
                    staged.spec,
                    Collections.emptyList(),
                    null,
                    staged.artifact,
                    ExecutionReceipt.unavailable(staged.spec.pipeId, msg, staged.artifact != null ? staged.artifact.artifactId : "")
            );
        }

        if (staged.consentRequired && !userConfirmed) {
            String msg = "User confirmation required before dispatching cross-app pipe.";
            return new PipeExecutionResult(
                    false,
                    false,
                    "consent_required",
                    UNDO_SCOPE_NONE,
                    msg,
                    execId,
                    staged.spec,
                    Collections.emptyList(),
                    null,
                    staged.artifact,
                    ExecutionReceipt.needsUserAction(staged.spec.pipeId, msg, staged.artifact.artifactId)
            );
        }

        // Defense-in-depth sink allowlist validation before dispatching any sink
        for (String sink : staged.plannedSinks) {
            if (!isSinkAllowed(sink)) {
                String reason = "Blocked by Sol:OS Data-Flow Policy: Untrusted or unknown sink rejected (" + sink + ").";
                return new PipeExecutionResult(false, true, "blocked", UNDO_SCOPE_NONE, reason, execId, staged.spec, Collections.emptyList(), null, staged.artifact,
                        ExecutionReceipt.unavailable(staged.spec.pipeId, reason, staged.artifact.artifactId));
            }
        }

        List<SinkReceipt> receipts = new ArrayList<>();
        JSONArray addedEntryIds = new JSONArray();
        JSONArray appendedNotes = new JSONArray();

        for (String sink : staged.plannedSinks) {
            if (SINK_MEMORY_VAULT.equals(sink) && !staged.saveToMemory) {
                // Hard guarantee: 0 memory_vault receipts & 0 vault writes when saveToMemory == false
                continue;
            }
            switch (sink) {
                case SINK_ANKI:
                    receipts.add(dispatchToAnki(staged));
                    break;
                case SINK_TODOIST:
                    receipts.add(dispatchToTodoist(staged));
                    break;
                case SINK_CALENDAR:
                    receipts.add(dispatchToCalendar(staged));
                    break;
                case SINK_MARKDOWN_VAULT:
                    receipts.add(dispatchToMarkdownVault(staged, addedEntryIds));
                    break;
                case SINK_MEMORY_VAULT:
                    receipts.add(dispatchToMemoryVault(staged, addedEntryIds, appendedNotes));
                    break;
                case SINK_CLIPBOARD:
                    receipts.add(dispatchToClipboard(staged, "Requested clipboard export"));
                    break;
                default:
                    receipts.add(new SinkReceipt(sink, "blocked", false, "blocked", UNDO_SCOPE_NONE, "Rejected unknown sink '" + sink + "'", ""));
                    break;
            }
        }

        // Derive honest aggregate delivery status and undoScope from per-sink receipts
        boolean hasAsync = false;
        boolean hasNeedsAction = false;
        boolean hasExternalOrIntent = false;
        boolean hasFailure = false;
        for (SinkReceipt r : receipts) {
            if (!r.success) hasFailure = true;
            if ("needs_user_action".equals(r.deliveryState)) {
                hasNeedsAction = true;
            }
            if ("queued_async".equals(r.deliveryState) || "dispatched_local_outbox".equals(r.deliveryState)) {
                hasAsync = true;
            }
            if (!UNDO_SCOPE_FULL_LOCAL.equals(r.undoScope)) {
                hasExternalOrIntent = true;
            }
        }
        String finalStatus = hasNeedsAction ? "needs_user_action"
                : (hasFailure ? "partial_failure" : (hasAsync ? "queued_async" : "committed"));
        String finalUndoScope = hasExternalOrIntent ? UNDO_SCOPE_LOCAL_RECORD_ONLY : UNDO_SCOPE_FULL_LOCAL;

        JSONObject rollbackSnap = new JSONObject();
        try {
            rollbackSnap.put("addedEntryIds", addedEntryIds);
            rollbackSnap.put("appendedNotes", appendedNotes);
            rollbackSnap.put("undoScope", finalUndoScope);
        } catch (JSONException ignored) {}

        String summary = buildExecutionSummary(staged, receipts);

        // Astra V3 Privacy Fix: when saveToMemory == false, guarantee ZERO writes to MemoryVaultStore!
        MemoryVaultStore.PipeExecutionRecord record = null;
        if (staged.saveToMemory) {
            record = new MemoryVaultStore.PipeExecutionRecord(
                    execId,
                    staged.spec.pipeId,
                    staged.spec.sourceApp,
                    staged.plannedSinks,
                    finalStatus,
                    summary,
                    System.currentTimeMillis(),
                    staged.extractedEntities.toString(),
                    rollbackSnap.toString(),
                    false
            );
            memoryVault.recordPipeExecution(record);
        }

        return new PipeExecutionResult(
                !hasFailure,
                false,
                finalStatus,
                finalUndoScope,
                summary,
                execId,
                staged.spec,
                receipts,
                record,
                staged.artifact,
                null
        );
    }

    /** Convenience one-call runner: stages + executes if confirmed. */
    public PipeExecutionResult runPipe(PipeSpec spec, JSONObject sourceContext, boolean userConfirmed) {
        StagedPipePayload staged = stagePipe(spec, sourceContext);
        return executeStaged(staged, userConfirmed);
    }

    public PipeExecutionResult runPipeById(String pipeId, JSONObject sourceContext, boolean userConfirmed) {
        return runPipe(PipeSpec.builtin(pipeId), sourceContext, userConfirmed);
    }

    /**
     * Executes a declarative {@code cross_app_pipe} {@link ShimSpec} invoked from
     * {@code ShimEngineCoordinator} or {@code ContextualSlotProvider}.
     */
    public PipeExecutionResult executeFromShim(ShimSpec shimSpec, JSONObject sourceContext, boolean userConfirmed) {
        if (shimSpec == null) {
            return new PipeExecutionResult(false, false, "error", "Null ShimSpec", "", null, Collections.emptyList(), null);
        }
        JSONObject cfg = shimSpec.getConfig();
        PipeSpec pipeSpec = PipeSpec.fromJson(cfg);
        return runPipe(pipeSpec, sourceContext, userConfirmed);
    }

    public MemoryVaultStore.PipeExecutionRecord undoLastPipe() {
        return memoryVault.undoLastPipe();
    }

    public MemoryVaultStore.PipeExecutionRecord rollbackPipe(String executionId) {
        return memoryVault.rollbackPipeExecution(executionId);
    }

    // -------------------------------------------------------------------------
    // Stage 2: Deterministic Entity Extraction per Pillar 4 Pipe
    // -------------------------------------------------------------------------

    private static String sanitizeExtracted(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        return SemanticScreenReader.sanitizeText(raw).text;
    }

    private JSONObject extractEntities(PipeSpec spec, JSONObject ctx) {
        JSONObject out = new JSONObject();
        boolean demoMode = ctx != null && ctx.optBoolean("demoMode", false);
        try {
            if (PIPE_KINDLE_TO_ANKI.equals(spec.pipeId)
                    || PIPE_PDF_REGION_TO_ANKI.equals(spec.pipeId)
                    || "cloze_flashcard".equals(spec.extractorKind)) {
                String highlight = sanitizeExtracted(ctx.optString("highlight", ""));
                String frontIn = sanitizeExtracted(ctx.optString("front", ""));
                String equation = sanitizeExtracted(ctx.optString("equation", ""));
                String theorem = sanitizeExtracted(ctx.optString("theorem", ""));
                String rawText = sanitizeExtracted(ctx.optString("text", ""));
                if (highlight.isEmpty() && !equation.isEmpty()) {
                    highlight = theorem.isEmpty() ? equation : (equation + " — " + theorem);
                } else if (highlight.isEmpty() && !rawText.isEmpty()) {
                    highlight = rawText;
                }
                boolean hasLiveContent = !highlight.isEmpty() || !frontIn.isEmpty();
                if (!hasLiveContent && !demoMode) {
                    out.put("awaitingUserInput", true);
                    out.put("provenance", "awaiting_user_input");
                    out.put("promptHint", "Highlight text or crop an equation/diagram before piping to Anki.");
                    return out;
                }
                if (!hasLiveContent) {
                    highlight = PIPE_PDF_REGION_TO_ANKI.equals(spec.pipeId)
                            ? "A v = λ v => det(A - λ I) = 0 — Eigenvalues of a real symmetric matrix are real."
                            : "A tool becomes calm when its affordances appear exactly when needed and disappear the moment they are done.";
                }
                String defaultTitle = PIPE_PDF_REGION_TO_ANKI.equals(spec.pipeId)
                        ? "Linear Algebra & Dynamical Systems" : "The Timeless Way of Building";
                String bookTitle = sanitizeExtracted(ctx.optString("bookTitle", hasLiveContent ? "" : defaultTitle));
                String author = sanitizeExtracted(ctx.optString("author", ""));
                String chapter = sanitizeExtracted(ctx.optString("chapter", ctx.optString("section", "")));
                int page = ctx.optInt("page", 0);
                String deck = sanitizeExtracted(ctx.optString("deckName", ctx.optString("deck", "Sol:OS Study Deck")));
                String explicitCitation = sanitizeExtracted(ctx.optString("citation", ""));
                String citation = !explicitCitation.isEmpty()
                        ? explicitCitation
                        : buildCitation(bookTitle, author, chapter, page, spec.sourceApp);

                String clozeFront = !frontIn.isEmpty() ? frontIn : buildClozeDeletion(highlight);
                String clozeHint = sanitizeExtracted(ctx.optString("clozeHint", ""));
                String explicitBack = sanitizeExtracted(ctx.optString("back", ""));
                String cardBack = !explicitBack.isEmpty()
                        ? explicitBack
                        : (highlight + (citation.isEmpty() ? "" : ("\n\nSource: " + citation)));

                JSONObject card = new JSONObject();
                card.put("front", clozeFront);
                card.put("back", cardBack);
                card.put("clozeHint", clozeHint);
                card.put("citation", citation);
                card.put("deck", deck);
                out.put("card", card);
                out.put("provenance", hasLiveContent ? "live_source" : "demo_fixture");
                out.put("memoryNote", (citation.isEmpty() ? spec.sourceApp : citation) + " -> Anki Cloze: " + highlight);
                out.put("memoryTitle", !bookTitle.isEmpty() ? bookTitle : spec.title);
                return out;
            }

            if (PIPE_ZOOM_TO_TODOIST_MEMORY.equals(spec.pipeId) || "meeting_takeaways".equals(spec.extractorKind)) {
                String speaker = sanitizeExtracted(ctx.optString("speakerName", ""));
                String sessionTitle = sanitizeExtracted(ctx.optString("sessionTitle", ""));
                JSONArray incomingNotes = ctx.optJSONArray("notes");
                String singleNote = sanitizeExtracted(ctx.optString("note", ""));
                String takeawaySummary = sanitizeExtracted(ctx.optString("takeawaySummary", ""));
                String rawText = sanitizeExtracted(ctx.optString("text", ""));

                JSONArray tasks = new JSONArray();
                if (incomingNotes != null && incomingNotes.length() > 0) {
                    for (int i = 0; i < incomingNotes.length(); i++) {
                        String line = sanitizeExtracted(incomingNotes.optString(i, "")).trim();
                        if (!line.isEmpty()) {
                            JSONObject t = new JSONObject();
                            t.put("title", line);
                            t.put("due", "Today");
                            t.put("priority", i == 0 ? 1 : 2);
                            tasks.put(t);
                        }
                    }
                }
                if (tasks.length() == 0 && !singleNote.isEmpty()) {
                    JSONObject t = new JSONObject();
                    t.put("title", singleNote);
                    t.put("due", "Today");
                    t.put("priority", 1);
                    tasks.put(t);
                }
                if (tasks.length() == 0 && !takeawaySummary.isEmpty()) {
                    JSONObject t = new JSONObject();
                    t.put("title", takeawaySummary);
                    t.put("due", "Today");
                    t.put("priority", 1);
                    tasks.put(t);
                }
                if (tasks.length() == 0 && !rawText.isEmpty()) {
                    JSONObject t = new JSONObject();
                    t.put("title", rawText);
                    t.put("due", "Today");
                    t.put("priority", 2);
                    tasks.put(t);
                }

                boolean hasLiveContent = tasks.length() > 0;
                if (!hasLiveContent && !demoMode) {
                    out.put("awaitingUserInput", true);
                    out.put("provenance", "awaiting_user_input");
                    out.put("promptHint", "Capture or enter meeting takeaways before piping to Todoist and Memory.");
                    return out;
                }
                if (!hasLiveContent) {
                    speaker = speaker.isEmpty() ? "Coach Rachel" : speaker;
                    sessionTitle = sessionTitle.isEmpty() ? "Weekly Founder Coaching · Night Session" : sessionTitle;
                    JSONObject t1 = new JSONObject();
                    t1.put("title", "Lock Q3 Sol:OS Universal App I/O narrative for Coach Rachel");
                    t1.put("due", "Today");
                    t1.put("priority", 1);
                    tasks.put(t1);
                }

                String resolvedSummary = !takeawaySummary.isEmpty()
                        ? takeawaySummary
                        : (!singleNote.isEmpty() ? singleNote : tasks.optJSONObject(0).optString("title", ""));
                out.put("speaker", speaker);
                out.put("tasks", tasks);
                out.put("provenance", hasLiveContent ? "live_source" : "demo_fixture");
                out.put("memoryNote", resolvedSummary);
                out.put("memoryTitle", !speaker.isEmpty() ? speaker : spec.title);
                return out;
            }

            if (PIPE_EMAIL_TO_CALENDAR_TODOIST.equals(spec.pipeId)
                    || PIPE_DOC_OBLIGATIONS.equals(spec.pipeId)
                    || PIPE_WORD_OBLIGATIONS_ALIAS.equals(spec.pipeId)
                    || "email_schedule_task".equals(spec.extractorKind)) {
                String from = sanitizeExtracted(ctx.optString("from", ""));
                String subject = sanitizeExtracted(ctx.optString("subject", ctx.optString("docTitle", "")));
                String eventTitle = sanitizeExtracted(ctx.optString("eventTitle", ctx.optString("blockTitle", "")));
                String proposedTime = sanitizeExtracted(ctx.optString("eventTime", ctx.optString("proposedTime", "")));
                String eventDuration = sanitizeExtracted(ctx.optString("eventDuration", ""));
                int durationMin = ctx.optInt("durationMinutes", parseDurationMinutes(eventDuration, 30));
                String taskTitle = sanitizeExtracted(ctx.optString("taskTitle", ""));
                String rawText = sanitizeExtracted(ctx.optString("text", ctx.optString("note", "")));

                boolean hasLiveContent = !eventTitle.isEmpty() || !taskTitle.isEmpty() || !subject.isEmpty() || !rawText.isEmpty();
                if (!hasLiveContent && !demoMode) {
                    out.put("awaitingUserInput", true);
                    out.put("provenance", "awaiting_user_input");
                    out.put("promptHint", "Select a thread or clause before staging Calendar and Todoist entries.");
                    return out;
                }
                if (!hasLiveContent) {
                    from = "Rachel Kim";
                    subject = "Questions before tonight's 8pm coaching call";
                    proposedTime = "19:30";
                    eventTitle = "Prep Decision Framing · " + from;
                    taskTitle = "Draft 1 key product decision + 1 win for " + from;
                }
                if (eventTitle.isEmpty()) {
                    eventTitle = !subject.isEmpty() ? ("Focus Block: " + subject) : ("Follow-up: " + truncate(rawText, 48));
                }
                if (taskTitle.isEmpty()) {
                    taskTitle = !subject.isEmpty() ? ("Follow up: " + subject) : truncate(rawText, 72);
                }

                JSONObject block = new JSONObject();
                block.put("title", eventTitle);
                block.put("time", proposedTime);
                if (ctx.has("startTimeMs")) block.put("startTimeMs", ctx.optLong("startTimeMs", 0L));
                if (ctx.has("beginTimeMs")) block.put("beginTimeMs", ctx.optLong("beginTimeMs", 0L));
                if (ctx.has("endTimeMs")) block.put("endTimeMs", ctx.optLong("endTimeMs", 0L));
                String startIso = sanitizeExtracted(ctx.optString("startTimeIso", ctx.optString("isoTime", "")));
                if (!startIso.isEmpty()) block.put("startTimeIso", startIso);
                String tz = sanitizeExtracted(ctx.optString("timeZone", ""));
                if (!tz.isEmpty()) block.put("timeZone", tz);
                block.put("duration", !eventDuration.isEmpty() ? eventDuration : (durationMin + "m"));
                block.put("durationMinutes", durationMin);
                block.put("location", "DC1 Focus Block · From " + spec.sourceApp);
                block.put("description", !subject.isEmpty() ? ("Extracted from: " + subject) : eventTitle);
                // Control-plane airgap: never auto-populate external attendees from untrusted scrapes
                block.put("attendees", new JSONArray());

                JSONArray tasks = new JSONArray();
                JSONObject followUp = new JSONObject();
                followUp.put("title", taskTitle);
                followUp.put("due", "Today");
                followUp.put("priority", 1);
                tasks.put(followUp);

                out.put("calendarBlock", block);
                out.put("tasks", tasks);
                out.put("provenance", hasLiveContent ? "live_source" : "demo_fixture");
                out.put("memoryNote", eventTitle + " (" + proposedTime + ") + task: " + taskTitle);
                out.put("memoryTitle", !subject.isEmpty() ? subject : eventTitle);
                return out;
            }

            // Default: ChatGPT / Custom multi-sink structured export
            String rawText = sanitizeExtracted(ctx.optString("text", ctx.optString("note", "")));
            String taskTitleIn = sanitizeExtracted(ctx.optString("taskTitle", ""));
            boolean hasLiveContent = !rawText.isEmpty() || !taskTitleIn.isEmpty();
            if (!hasLiveContent && !demoMode) {
                out.put("awaitingUserInput", true);
                out.put("provenance", "awaiting_user_input");
                out.put("promptHint", "Provide or capture text before running this export pipe.");
                return out;
            }
            if (!hasLiveContent) {
                rawText = "Anchor per-app AI tools to an existing muscle-memory gesture.";
            }
            if (rawText.isEmpty()) rawText = taskTitleIn;

            JSONArray tasks = new JSONArray();
            JSONObject t = new JSONObject();
            t.put("title", !taskTitleIn.isEmpty() ? taskTitleIn : ("Action: " + truncate(rawText, 72)));
            t.put("due", "Today");
            t.put("priority", 2);
            tasks.put(t);

            JSONObject card = new JSONObject();
            card.put("front", buildClozeDeletion(rawText));
            card.put("back", rawText);
            card.put("clozeHint", "");
            card.put("citation", spec.sourceApp + " · Exported Note");
            card.put("deck", "Sol:OS Study Deck");

            String mdTitle = sanitizeExtracted(ctx.optString("markdownTitle", spec.title));
            String md = "# " + mdTitle + "\n\n"
                    + "- Source: `" + spec.sourceApp + "`\n"
                    + "- Summary: " + rawText + "\n\n"
                    + "## Action Item\n- [ ] " + t.optString("title", "") + "\n";

            out.put("tasks", tasks);
            out.put("card", card);
            out.put("markdownTitle", mdTitle);
            out.put("markdownDoc", md);
            out.put("provenance", hasLiveContent ? "live_source" : "demo_fixture");
            out.put("memoryNote", "Exported from " + spec.sourceApp + ": " + truncate(rawText, 120));
        } catch (JSONException ignored) {}
        return out;
    }

    private static String buildCitation(String title, String author, String chapter, int page, String sourceApp) {
        StringBuilder sb = new StringBuilder();
        if (title != null && !title.isEmpty()) sb.append(title);
        if (author != null && !author.isEmpty()) {
            if (sb.length() > 0) sb.append(" (").append(author).append(")");
            else sb.append(author);
        }
        if (chapter != null && !chapter.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(chapter);
        }
        if (page > 0) {
            if (sb.length() > 0) sb.append(", ");
            sb.append("p. ").append(page);
        }
        return sb.length() > 0 ? sb.toString() : (sourceApp != null ? sourceApp : "");
    }

    private static int parseDurationMinutes(String raw, int fallback) {
        if (raw == null || raw.trim().isEmpty()) return fallback;
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return fallback;
        try {
            return Math.max(5, Math.min(480, Integer.parseInt(digits)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private List<String> resolvePlannedSinks(PipeSpec spec, JSONObject ctx) {
        JSONArray overrideSinks = ctx.optJSONArray("sinks");
        if (overrideSinks != null && overrideSinks.length() > 0) {
            Set<String> declared = new HashSet<>(spec.sinks);
            List<String> out = new ArrayList<>();
            for (int i = 0; i < overrideSinks.length(); i++) {
                String s = overrideSinks.optString(i, "").trim().toLowerCase(Locale.US);
                if (!s.isEmpty() && isSinkAllowed(s) && declared.contains(s) && !out.contains(s)) {
                    out.add(s);
                }
            }
            if (!out.isEmpty()) return out;
        }
        return spec.sinks;
    }

    // -------------------------------------------------------------------------
    // Stage 4: Sink Adapters (AnkiDroid, Todoist, Calendar, MemoryVault, Markdown, Clipboard)
    // -------------------------------------------------------------------------

    private SinkReceipt dispatchToAnki(StagedPipePayload staged) {
        JSONObject card = staged.extractedEntities.optJSONObject("card");
        String front = card != null ? card.optString("front", "") : staged.extractedEntities.optString("memoryNote", "");
        String back = card != null ? card.optString("back", "") : "";
        String deck = card != null ? card.optString("deck", "Sol:OS Cloze") : "Sol:OS Cloze";
        String cardId = "anki_" + UUID.randomUUID().toString().substring(0, 8);

        if (context == null) {
            return new SinkReceipt(SINK_ANKI, "simulated", true, "simulated", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Staged Anki Cloze card for deck '" + deck + "'", cardId);
        }

        // Try AnkiDroid ACTION_SEND targeted intent first, followed by DO_SYNC broadcast if installed
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.setPackage(ANKI_PACKAGE);
        sendIntent.putExtra(Intent.EXTRA_SUBJECT, front);
        sendIntent.putExtra(Intent.EXTRA_TEXT, back);
        sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        if (tryStartActivity(sendIntent)) {
            try {
                Intent sync = new Intent(ANKI_ACTION_SYNC);
                sync.setPackage(ANKI_PACKAGE);
                context.sendBroadcast(sync);
            } catch (Throwable ignored) {}
            return new SinkReceipt(SINK_ANKI, "anki_intent", true, "intent_launched", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Opened AnkiDroid compose intent (" + deck + "); external app confirmation pending", cardId);
        }

        // Graceful clipboard fallback when AnkiDroid is not installed on DC1
        copyToClipboard("Anki Cloze (" + deck + ")", front + "\n---\n" + back);
        return new SinkReceipt(SINK_ANKI, "clipboard_fallback", true, "clipboard_fallback", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                "AnkiDroid not installed; copied Cloze card to sensitive clipboard", cardId);
    }

    private SinkReceipt dispatchToTodoist(StagedPipePayload staged) {
        JSONArray tasks = staged.extractedEntities.optJSONArray("tasks");
        int count = tasks != null ? tasks.length() : 0;
        String batchId = "td_" + UUID.randomUUID().toString().substring(0, 8);
        if (count == 0) {
            return new SinkReceipt(SINK_TODOIST, "noop", true, "noop", UNDO_SCOPE_NONE, "No Todoist tasks extracted", batchId);
        }

        if (context == null) {
            return new SinkReceipt(SINK_TODOIST, "simulated", true, "simulated", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Queued " + count + " Todoist task(s) (test harness)", batchId);
        }

        String token = readTodoistToken();
        if (token != null && !token.trim().isEmpty()) {
            // Fire asynchronous Todoist Unified API v1 task creation with real HTTP status verification + outbox fallback.
            // Honestly report deliveryState = "queued_async" (NEVER "committed") until HTTP 2xx confirms!
            final List<JSONObject> taskPayloads = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                JSONObject item = tasks.optJSONObject(i);
                if (item != null) taskPayloads.add(item);
            }
            NETWORK_EXECUTOR.execute(() -> postTasksToTodoistApi(token.trim(), taskPayloads));
            return new SinkReceipt(SINK_TODOIST, "todoist_api_async", true, "queued_async", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Queued " + count + " task(s) for Todoist API v1 (async HTTP verification pending)", batchId);
        }

        // Fallback to Todoist ACTION_SEND intent or clipboard
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            JSONObject item = tasks.optJSONObject(i);
            if (item == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append("- ").append(item.optString("title", "Task"));
        }
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.setPackage(TODOIST_PACKAGE);
        sendIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());
        sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (tryStartActivity(sendIntent)) {
            return new SinkReceipt(SINK_TODOIST, "todoist_intent", true, "intent_launched", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Opened Todoist share sheet with " + count + " task(s)", batchId);
        }

        copyToClipboard("Sol:OS Todoist Tasks", sb.toString());
        return new SinkReceipt(SINK_TODOIST, "clipboard_fallback", true, "clipboard_fallback", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                "Copied " + count + " Todoist task(s) to sensitive clipboard", batchId);
    }

    /**
     * Parses an explicit absolute event start timestamp (epoch ms or ISO-8601 date-time string).
     * Returns {@code -1L} when no absolute date/time is present — NEVER fabricates {@code now + 30 min}!
     */
    public static long parseExplicitCalendarTimestampMs(JSONObject block) {
        if (block == null) return -1L;
        long directMs = block.optLong("startTimeMs", block.optLong("beginTimeMs", -1L));
        if (directMs > 0L) return directMs;
        String[] candidates = {
                block.optString("startTimeIso", ""),
                block.optString("isoTime", ""),
                block.optString("time", "")
        };
        for (String raw : candidates) {
            if (raw == null) continue;
            String s = raw.trim();
            if (s.isEmpty()) continue;
            try {
                return Instant.parse(s).toEpochMilli();
            } catch (DateTimeParseException ignored) {}
            try {
                return OffsetDateTime.parse(s).toInstant().toEpochMilli();
            } catch (DateTimeParseException ignored) {}
            try {
                // Accept full ISO local date-time "YYYY-MM-DDTHH:MM" or "YYYY-MM-DD HH:MM"
                String normalized = s.length() >= 16 && s.charAt(10) == ' '
                        ? s.substring(0, 10) + "T" + s.substring(11)
                        : s;
                if (normalized.contains("T") && normalized.indexOf('-') == 4) {
                    String tz = block.optString("timeZone", "").trim();
                    ZoneId zone = !tz.isEmpty() ? ZoneId.of(tz) : ZoneId.systemDefault();
                    return LocalDateTime.parse(normalized).atZone(zone).toInstant().toEpochMilli();
                }
            } catch (Throwable ignored) {}
        }
        return -1L;
    }

    private SinkReceipt dispatchToCalendar(StagedPipePayload staged) {
        JSONObject block = staged.extractedEntities.optJSONObject("calendarBlock");
        String eventId = "cal_" + UUID.randomUUID().toString().substring(0, 8);
        if (block == null) {
            return new SinkReceipt(SINK_CALENDAR, "noop", true, "noop", UNDO_SCOPE_NONE, "No Calendar block extracted", eventId);
        }

        String title = block.optString("title", "Focus Block");
        String location = block.optString("location", "DC1 Quiet Block");
        String description = block.optString("description", "Created via Sol:OS Cross-App Pipe");
        int durationMin = Math.max(15, block.optInt("durationMinutes", 30));

        // Astra V3 Fix: NEVER substitute System.currentTimeMillis() + 30 min when no absolute timestamp was extracted!
        long beginMs = parseExplicitCalendarTimestampMs(block);
        if (beginMs <= 0L) {
            return new SinkReceipt(
                    SINK_CALENDAR,
                    "needs_user_action",
                    false,
                    "needs_user_action",
                    UNDO_SCOPE_NONE,
                    "Needs user action: no explicit absolute date/time extracted for '" + title
                            + "' (refusing to guess now + 30 min)",
                    eventId);
        }

        long explicitEndMs = block.optLong("endTimeMs", -1L);
        long endMs = explicitEndMs > beginMs ? explicitEndMs : (beginMs + (durationMin * 60_000L));

        if (context == null) {
            return new SinkReceipt(SINK_CALENDAR, "simulated", true, "simulated", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Staged Calendar block '" + title + "' at " + Instant.ofEpochMilli(beginMs) + " (" + durationMin + "m)", eventId);
        }

        Intent calIntent = new Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, title)
                .putExtra(CalendarContract.Events.EVENT_LOCATION, location)
                .putExtra(CalendarContract.Events.DESCRIPTION, description)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        if (tryStartActivity(calIntent)) {
            return new SinkReceipt(SINK_CALENDAR, "calendar_intent", true, "intent_launched", UNDO_SCOPE_LOCAL_RECORD_ONLY,
                    "Opened CalendarContract insert screen for '" + title + "' (save in Calendar to finalize)", eventId);
        }

        return new SinkReceipt(SINK_CALENDAR, "needs_user_action", false, "needs_user_action", UNDO_SCOPE_NONE,
                "No Calendar app available to receive '" + title + "' (automatic clipboard fallback disabled)", eventId);
    }

    private SinkReceipt dispatchToMemoryVault(
            StagedPipePayload staged,
            JSONArray addedEntryIds,
            JSONArray appendedNotes
    ) {
        String noteText = staged.extractedEntities.optString("memoryNote", "").trim();
        if (noteText.isEmpty()) {
            noteText = "Piped from " + staged.spec.sourceApp + " via " + staged.spec.title;
        }

        String targetId = staged.spec.memoryTargetEntryId;
        if (!targetId.isEmpty() && memoryVault.getEntryById(targetId) != null) {
            MemoryVaultStore.MemoryEntry updated = memoryVault.appendNoteToEntry(targetId, noteText, staged.spec.sourceApp);
            if (updated != null) {
                try {
                    JSONObject ref = new JSONObject();
                    ref.put("entryId", targetId);
                    ref.put("noteText", noteText);
                    appendedNotes.put(ref);
                } catch (JSONException ignored) {}
                return new SinkReceipt(SINK_MEMORY_VAULT, "memory_vault", true, "Appended structured note to '" + updated.title + "'", targetId);
            }
        }

        String entryId = "mem_pipe_" + UUID.randomUUID().toString().substring(0, 8);
        String title = staged.extractedEntities.optString("memoryTitle", staged.spec.title);
        MemoryVaultStore.MemoryEntry created = new MemoryVaultStore.MemoryEntry(
                entryId,
                MemoryVaultStore.TYPE_NOTE,
                title,
                noteText,
                staged.spec.sourceApp,
                "",
                Arrays.asList("pipe", staged.spec.pipeId, staged.spec.sourceApp),
                Collections.singletonList(noteText),
                staged.spec.sourcePackage.isEmpty() ? Collections.emptyList() : Collections.singletonList(staged.spec.sourcePackage),
                System.currentTimeMillis(),
                System.currentTimeMillis()
        );
        memoryVault.upsertEntry(created);
        addedEntryIds.put(entryId);
        return new SinkReceipt(SINK_MEMORY_VAULT, "memory_vault", true, "Saved new Memory Vault entry '" + title + "'", entryId);
    }

    private SinkReceipt dispatchToMarkdownVault(StagedPipePayload staged, JSONArray addedEntryIds) {
        String mdTitle = staged.extractedEntities.optString("markdownTitle", staged.spec.title);
        String mdBody = staged.extractedEntities.optString("markdownDoc", "# " + mdTitle + "\n");
        String slug = mdTitle.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "_");
        if (slug.length() > 42) slug = slug.substring(0, 42);
        String fileName = slug + "_" + (System.currentTimeMillis() % 100000) + ".md";

        if (markdownVaultDir != null) {
            try {
                if (!markdownVaultDir.exists()) markdownVaultDir.mkdirs();
                File outFile = new File(markdownVaultDir, fileName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(mdBody.getBytes(StandardCharsets.UTF_8));
                    fos.getFD().sync();
                }
            } catch (IOException e) {
                Log.w(TAG, "Markdown vault write failed: " + e.getMessage());
            }
        }

        String entryId = "mem_md_" + UUID.randomUUID().toString().substring(0, 8);
        if (staged.saveToMemory) {
            MemoryVaultStore.MemoryEntry mdEntry = new MemoryVaultStore.MemoryEntry(
                    entryId,
                    MemoryVaultStore.TYPE_NOTE,
                    mdTitle + " (.md)",
                    truncate(mdBody.replace('\n', ' '), 160),
                    staged.spec.sourceApp,
                    "",
                    Arrays.asList("markdown", "vault", staged.spec.sourceApp),
                    Collections.singletonList(mdBody),
                    Collections.emptyList(),
                    System.currentTimeMillis(),
                    System.currentTimeMillis()
            );
            memoryVault.upsertEntry(mdEntry);
            addedEntryIds.put(entryId);
        }

        return new SinkReceipt(
                SINK_MARKDOWN_VAULT,
                markdownVaultDir != null ? "markdown_file" : "simulated",
                true,
                "Exported Markdown note '" + fileName + "'",
                entryId
        );
    }

    private SinkReceipt dispatchToClipboard(StagedPipePayload staged, String reason) {
        String text = staged.extractedEntities.optString("memoryNote", staged.extractedEntities.toString());
        if (context != null) {
            copyToClipboard(staged.spec.title, text);
        }
        return new SinkReceipt(SINK_CLIPBOARD, "clipboard_fallback", true, reason, "clip_" + System.currentTimeMillis());
    }

    private void postTasksToTodoistApi(String token, List<JSONObject> tasks) {
        for (JSONObject task : tasks) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(TODOIST_TASKS_API);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("X-Request-Id", UUID.randomUUID().toString());

                JSONObject body = new JSONObject();
                body.put("content", task.optString("title", "Sol:OS Piped Task"));
                body.put("due_string", task.optString("due", "Today"));
                int uiPrio = task.optInt("priority", 2);
                int apiPrio = Math.max(1, Math.min(4, 5 - uiPrio));
                body.put("priority", apiPrio);

                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
                int statusCode = conn.getResponseCode();
                if (statusCode < 200 || statusCode >= 300) {
                    Log.w(TAG, "Todoist pipe API returned HTTP " + statusCode + " — queuing locally in outbox");
                    appendFailedTodoistOutbox(body, "http_" + statusCode);
                }
            } catch (Throwable t) {
                Log.w(TAG, "Todoist pipe API dispatch failed: " + t.getMessage());
                appendFailedTodoistOutbox(task, t.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
    }

    private void appendFailedTodoistOutbox(JSONObject payload, String reason) {
        if (context == null || payload == null) return;
        try {
            File baseDir = context.getNoBackupFilesDir();
            if (baseDir == null) baseDir = context.getFilesDir();
            File outbox = new File(baseDir, "solos_pipe_todoist_outbox.json");
            JSONObject entry = new JSONObject();
            entry.put("queuedAtMs", System.currentTimeMillis());
            entry.put("reason", reason != null ? reason : "network_error");
            entry.put("payload", payload);
            try (FileOutputStream fos = new FileOutputStream(outbox, true)) {
                fos.write((entry.toString() + "\n").getBytes(StandardCharsets.UTF_8));
                fos.getFD().sync();
            }
        } catch (Throwable ignored) {}
    }

    private String readTodoistToken() {
        if (context == null) return null;
        try {
            SharedPreferences prefs = context.getSharedPreferences(TODOIST_PREFS_NAME, Context.MODE_PRIVATE);
            return prefs.getString(TODOIST_KEY_API_TOKEN, null);
        } catch (Throwable t) {
            return null;
        }
    }

    private boolean tryStartActivity(Intent intent) {
        if (context == null) return false;
        try {
            if (intent.resolveActivity(context.getPackageManager()) == null) {
                return false;
            }
            context.startActivity(intent);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Sink intent launch failed: " + t.getMessage());
            return false;
        }
    }

    private void copyToClipboard(String label, String text) {
        if (context == null) return;
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                ClipData clip = ClipData.newPlainText(label, sanitizeExtracted(text));
                PersistableBundle extras = new PersistableBundle();
                extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
                clip.getDescription().setExtras(extras);
                cm.setPrimaryClip(clip);
            }
        } catch (Throwable ignored) {}
    }

    private static String buildClozeDeletion(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "{{c1::Key concept}}";
        }
        String clean = text.trim();
        if (clean.contains("{{c1::")) return clean;
        String[] targets = {
                "affordances appear exactly when needed",
                "muscle-memory gesture",
                "calm computing",
                "attention residue"
        };
        String lower = clean.toLowerCase(Locale.US);
        for (String target : targets) {
            int idx = lower.indexOf(target);
            if (idx >= 0) {
                String matched = clean.substring(idx, idx + target.length());
                return clean.substring(0, idx) + "{{c1::" + matched + "}}" + clean.substring(idx + target.length());
            }
        }
        // Fallback: wrap the most informative 3-word phrase near the middle
        String[] words = clean.split("\\s+");
        if (words.length >= 6) {
            int start = Math.max(1, words.length / 3);
            int end = Math.min(words.length - 1, start + 3);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < words.length; i++) {
                if (i > 0) sb.append(' ');
                if (i == start) sb.append("{{c1::");
                sb.append(words[i]);
                if (i == end - 1) sb.append("}}");
            }
            return sb.toString();
        }
        return "{{c1::" + clean + "}}";
    }

    private static String buildExecutionSummary(StagedPipePayload staged, List<SinkReceipt> receipts) {
        StringBuilder sb = new StringBuilder();
        sb.append(staged.spec.title).append(" -> ");
        for (int i = 0; i < receipts.size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(receipts.get(i).sink);
        }
        return sb.toString();
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) return "";
        if (s.length() <= maxLen) return s;
        return s.substring(0, Math.max(0, maxLen - 1)).trim() + "…";
    }
}
