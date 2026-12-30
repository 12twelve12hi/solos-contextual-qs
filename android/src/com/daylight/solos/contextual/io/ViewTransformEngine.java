package com.daylight.solos.contextual.io;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.daylight.solos.contextual.artifact.CapturedArtifact;
import com.daylight.solos.contextual.artifact.DocAnchorResolver;
import com.daylight.solos.contextual.artifact.ExecutionReceipt;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pillar 2 — Universal New View / Transform Layer: ViewTransformEngine.
 *
 * Projects Sol:OS monochrome View Lenses over (or docked alongside) any sealed 3rd-party app
 * via Display-0 {@code TYPE_APPLICATION_OVERLAY}, supporting custom {@code boundsDp} /
 * {@code boundsPct} placement from "Draw on Glass", fluid 60–120Hz dragging, collapse-to-pill,
 * and instant sub-frame (&lt;16ms) 1-tap or {@code <Esc>} dismissal.
 *
 * Supported Lens Kinds:
 * - {@link #LENS_DECISION_CARD}: Email -> 3-Bullet TL;DR + Explicit Decision Ask + 1-Tap Draft Reply
 * - {@link #LENS_CONTEXT_BRIEFING}: Zoom / Calendar -> Personal OS Memory Vault Briefing
 * - {@link #LENS_CONCEPT_MAP}: Kindle -> Monochrome Node-and-Edge Concept Map + Claims -> Anki
 * - {@link #LENS_FREE_BLOCKS}: Calendar -> Open Deep-Work Focus Blocks Re-Projection + 1-Tap Reserve
 * - {@link #LENS_PAPER_MAT}: Universal Subtractive Paper Mat hiding noisy chrome + Lift Mat peek
 *
 * Hardware target: Daylight DC1 LivePaper Reflective LCD (60–120Hz, 8-bit grayscale, ZERO EPD workarounds).
 * Zero external dependencies — compiles cleanly with javac --release 11 + android-33/android.jar.
 */
public final class ViewTransformEngine {

    private static final String TAG = "SolViewTransform";

    public static final String LENS_DECISION_CARD = "decision_card";
    public static final String LENS_CONTEXT_BRIEFING = "context_briefing";
    public static final String LENS_CONCEPT_MAP = "concept_map";
    public static final String LENS_FREE_BLOCKS = "free_blocks";
    public static final String LENS_PAPER_MAT = "paper_mat";
    public static final String LENS_REDLINE_DIFF = "redline_diff";
    public static final String LENS_REDLINE_DIFF_ALIAS = "redline_diff_lens";

    public static final String EMPTY_STATE_MESSAGE =
            "No live screen content captured yet — grant content access or run in Demo Mode";

    public interface ActionCallback {
        void onLensDismissed(String slotId, String lensKind);
        void onLensAction(String slotId, String lensKind, String actionId, JSONObject payload);
    }

    /** Spatial placement rectangle in density-independent pixels (from Draw-on-Glass or preset). */
    public static final class BoundsDp {
        public final float xDp;
        public final float yDp;
        public final float widthDp;
        public final float heightDp;

        public BoundsDp(float xDp, float yDp, float widthDp, float heightDp) {
            this.xDp = Math.max(0f, xDp);
            this.yDp = Math.max(0f, yDp);
            this.widthDp = Math.max(120f, widthDp);
            this.heightDp = Math.max(64f, heightDp);
        }

        public static BoundsDp fromJson(JSONObject obj) {
            if (obj == null) return null;
            if (!obj.has("widthDp") && !obj.has("w") && !obj.has("xDp")) return null;
            float x = (float) obj.optDouble("xDp", obj.optDouble("x", 16.0));
            float y = (float) obj.optDouble("yDp", obj.optDouble("y", 72.0));
            float w = (float) obj.optDouble("widthDp", obj.optDouble("w", 320.0));
            float h = (float) obj.optDouble("heightDp", obj.optDouble("h", 240.0));
            return new BoundsDp(x, y, w, h);
        }

        public static BoundsDp fromBoundsPct(JSONObject pct, float screenWidthDp, float screenHeightDp) {
            if (pct == null || screenWidthDp <= 0f || screenHeightDp <= 0f) return null;
            boolean hasW = pct.has("w") || pct.has("width");
            boolean hasH = pct.has("h") || pct.has("height");
            double rawX = pct.has("x") ? pct.optDouble("x", 0.06) : Double.NaN;
            double rawY = pct.has("y") ? pct.optDouble("y", 0.14) : Double.NaN;
            double rawW = pct.has("w") ? pct.optDouble("w", 0.88) : (pct.has("width") ? pct.optDouble("width", 0.88) : Double.NaN);
            double rawH = pct.has("h") ? pct.optDouble("h", 0.34) : (pct.has("height") ? pct.optDouble("height", 0.34) : Double.NaN);

            // Detect solshim/2.0 normalized 0.0..1.0 fractions vs 0..100 percentages
            boolean anyProvided = !Double.isNaN(rawX) || !Double.isNaN(rawY) || hasW || hasH;
            boolean isFractional = anyProvided
                    && (Double.isNaN(rawX) || (rawX >= 0.0 && rawX <= 1.0))
                    && (Double.isNaN(rawY) || (rawY >= 0.0 && rawY <= 1.0))
                    && (Double.isNaN(rawW) || (rawW > 0.0 && rawW <= 1.0))
                    && (Double.isNaN(rawH) || (rawH > 0.0 && rawH <= 1.0));
            double scale = isFractional ? 1.0 : 0.01;

            double fx = Double.isNaN(rawX) ? 0.06 : rawX * scale;
            double fy = Double.isNaN(rawY) ? 0.14 : rawY * scale;
            double fw = Double.isNaN(rawW) ? 0.88 : rawW * scale;
            double fh = Double.isNaN(rawH) ? 0.34 : rawH * scale;
            return new BoundsDp(
                    (float) (fx * screenWidthDp),
                    (float) (fy * screenHeightDp),
                    (float) (fw * screenWidthDp),
                    (float) (fh * screenHeightDp));
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("xDp", Math.round(xDp * 10f) / 10.0);
                obj.put("yDp", Math.round(yDp * 10f) / 10.0);
                obj.put("widthDp", Math.round(widthDp * 10f) / 10.0);
                obj.put("heightDp", Math.round(heightDp * 10f) / 10.0);
            } catch (JSONException ignored) {}
            return obj;
        }
    }

    /** Immutable evaluated output of a View-Transform lens (pure-JVM & IPC serializable). */
    public static final class LensProjection {
        public final String lensKind;
        public final String appId;
        public final String title;
        public final String subtitle;
        public final List<String> bullets;
        public final String decisionAsk;
        public final String suggestedReply;
        public final List<String> conceptNodes;
        public final List<String> conceptEdges;
        public final List<String> freeBlocks;
        public final List<String> memoryNotes;
        public final BoundsDp boundsDp;
        public final boolean blocked;
        public final String blockReason;
        public final String artifactId;
        public final String docAnchorUri;
        public final ExecutionReceipt receipt;

        public LensProjection(
                String lensKind,
                String appId,
                String title,
                String subtitle,
                List<String> bullets,
                String decisionAsk,
                String suggestedReply,
                List<String> conceptNodes,
                List<String> conceptEdges,
                List<String> freeBlocks,
                List<String> memoryNotes,
                BoundsDp boundsDp,
                boolean blocked,
                String blockReason) {
            this(lensKind, appId, title, subtitle, bullets, decisionAsk, suggestedReply,
                    conceptNodes, conceptEdges, freeBlocks, memoryNotes, boundsDp,
                    blocked, blockReason, "", "", null);
        }

        public LensProjection(
                String lensKind,
                String appId,
                String title,
                String subtitle,
                List<String> bullets,
                String decisionAsk,
                String suggestedReply,
                List<String> conceptNodes,
                List<String> conceptEdges,
                List<String> freeBlocks,
                List<String> memoryNotes,
                BoundsDp boundsDp,
                boolean blocked,
                String blockReason,
                String artifactId,
                String docAnchorUri,
                ExecutionReceipt receipt) {
            this.lensKind = lensKind;
            this.appId = appId != null ? appId : "generic";
            this.title = title != null ? title : "";
            this.subtitle = subtitle != null ? subtitle : "";
            this.bullets = Collections.unmodifiableList(new ArrayList<>(bullets != null ? bullets : Collections.emptyList()));
            this.decisionAsk = decisionAsk != null ? decisionAsk : "";
            this.suggestedReply = suggestedReply != null ? suggestedReply : "";
            this.conceptNodes = Collections.unmodifiableList(new ArrayList<>(conceptNodes != null ? conceptNodes : Collections.emptyList()));
            this.conceptEdges = Collections.unmodifiableList(new ArrayList<>(conceptEdges != null ? conceptEdges : Collections.emptyList()));
            this.freeBlocks = Collections.unmodifiableList(new ArrayList<>(freeBlocks != null ? freeBlocks : Collections.emptyList()));
            this.memoryNotes = Collections.unmodifiableList(new ArrayList<>(memoryNotes != null ? memoryNotes : Collections.emptyList()));
            this.boundsDp = boundsDp;
            this.blocked = blocked;
            this.blockReason = blockReason != null ? blockReason : "";
            this.artifactId = artifactId != null ? artifactId : "";
            this.docAnchorUri = docAnchorUri != null ? docAnchorUri : "";
            if (receipt != null) {
                this.receipt = receipt;
            } else if (blocked) {
                this.receipt = ExecutionReceipt.unavailable(this.lensKind, this.blockReason, this.artifactId);
            } else if (this.bullets.isEmpty() && this.conceptNodes.isEmpty()
                    && this.freeBlocks.isEmpty() && this.memoryNotes.isEmpty()
                    && !LENS_PAPER_MAT.equals(this.lensKind)) {
                this.receipt = ExecutionReceipt.unavailable(this.lensKind, this.subtitle, this.artifactId);
            } else {
                this.receipt = ExecutionReceipt.previewed(this.lensKind, this.title + ": " + this.subtitle, this.artifactId);
            }
        }

        public LensProjection withArtifactProvenance(CapturedArtifact artifact) {
            if (artifact == null) return this;
            return new LensProjection(
                    lensKind, appId, title, subtitle, bullets, decisionAsk, suggestedReply,
                    conceptNodes, conceptEdges, freeBlocks, memoryNotes, boundsDp,
                    blocked, blockReason, artifact.artifactId, artifact.docAnchorUri, null);
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("lensKind", lensKind);
                obj.put("appId", appId);
                obj.put("title", title);
                obj.put("subtitle", subtitle);
                obj.put("bullets", toJsonArray(bullets));
                obj.put("decisionAsk", decisionAsk);
                obj.put("suggestedReply", suggestedReply);
                obj.put("conceptNodes", toJsonArray(conceptNodes));
                obj.put("conceptEdges", toJsonArray(conceptEdges));
                obj.put("freeBlocks", toJsonArray(freeBlocks));
                obj.put("memoryNotes", toJsonArray(memoryNotes));
                if (boundsDp != null) obj.put("boundsDp", boundsDp.toJson());
                obj.put("blocked", blocked);
                obj.put("blockReason", blockReason);
                obj.put("artifactId", artifactId);
                obj.put("docAnchorUri", docAnchorUri);
                obj.put("receipt", receipt.toJson());
            } catch (JSONException ignored) {}
            return obj;
        }
    }

    private final Context overlayContext;
    private final WindowManager windowManager;

    private View lensRoot;
    private WindowManager.LayoutParams layoutParams;
    private String activeSlotId;
    private String activeLensKind;
    private LensProjection activeProjection;
    private ActionCallback actionCallback;
    private boolean matLifted = false;
    private boolean collapsed = false;

    public ViewTransformEngine(Context context) {
        this.overlayContext = createOverlayWindowContext(context);
        this.windowManager = (WindowManager) this.overlayContext.getSystemService(Context.WINDOW_SERVICE);
    }

    public static boolean isValidLensKind(String kind) {
        return LENS_DECISION_CARD.equals(kind)
                || LENS_CONTEXT_BRIEFING.equals(kind)
                || LENS_CONCEPT_MAP.equals(kind)
                || LENS_FREE_BLOCKS.equals(kind)
                || LENS_PAPER_MAT.equals(kind)
                || LENS_REDLINE_DIFF.equals(kind)
                || LENS_REDLINE_DIFF_ALIAS.equals(kind);
    }

    /** Normalizes alias lens kinds (e.g. "redline_diff_lens" -> "redline_diff"). */
    public static String normalizeLensKind(String kind) {
        if (LENS_REDLINE_DIFF.equals(kind) || LENS_REDLINE_DIFF_ALIAS.equals(kind)) {
            return LENS_REDLINE_DIFF;
        }
        if (isValidLensKind(kind)) {
            return kind;
        }
        return LENS_DECISION_CARD;
    }

    public boolean isActive() {
        return lensRoot != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public String getActiveLensKind() {
        return activeLensKind;
    }

    public LensProjection getActiveProjection() {
        return activeProjection;
    }

    /**
     * V3 Artifact-grounded lens evaluator: verifies immutable {@link CapturedArtifact} integrity,
     * validates {@code solos://doc-anchor/v1} if present, projects without inventing content, and
     * binds {@code artifactId}, {@code docAnchorUri}, and truthful {@link ExecutionReceipt}.
     */
    public static LensProjection evaluateLens(
            String lensKind,
            CapturedArtifact artifact,
            JSONObject config,
            JSONObject memoryContext) {
        String kind = normalizeLensKind(lensKind);
        JSONObject cfg = config != null ? config : new JSONObject();
        BoundsDp bounds = BoundsDp.fromJson(cfg.optJSONObject("boundsDp"));

        if (artifact == null) {
            return new LensProjection(
                    kind,
                    cfg.optString("appId", "generic"),
                    "Awaiting Captured Artifact",
                    "No immutable CapturedArtifact supplied",
                    Collections.emptyList(),
                    EMPTY_STATE_MESSAGE,
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }
        if (!artifact.verifyIntegrity()) {
            return new LensProjection(
                    kind,
                    artifact.sourceAppId,
                    "Artifact Integrity Failed",
                    "CapturedArtifact SHA-256 contentHash mismatch",
                    Collections.emptyList(),
                    "",
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    true,
                    "CapturedArtifact failed SHA-256 integrity verification",
                    artifact.artifactId,
                    artifact.docAnchorUri,
                    ExecutionReceipt.unavailable(kind, "CapturedArtifact failed SHA-256 integrity check", artifact.artifactId));
        }
        if (!artifact.docAnchorUri.isEmpty() && !DocAnchorResolver.isValid(artifact.docAnchorUri)) {
            return new LensProjection(
                    kind,
                    artifact.sourceAppId,
                    "Invalid Document Anchor",
                    "Artifact docAnchorUri failed safety validation",
                    Collections.emptyList(),
                    "",
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    true,
                    "Invalid solos://doc-anchor/v1 URI",
                    artifact.artifactId,
                    "",
                    ExecutionReceipt.unavailable(kind, "Invalid solos://doc-anchor/v1 URI", artifact.artifactId));
        }

        List<String> titles = artifact.title.isEmpty()
                ? Collections.emptyList()
                : Collections.singletonList(artifact.title);
        List<String> paragraphs = new ArrayList<>();
        if (!artifact.contentText.isEmpty()) {
            for (String line : artifact.contentText.split("\\r?\\n")) {
                String t = line.trim();
                if (!t.isEmpty()) paragraphs.add(t);
            }
        }
        boolean isRestricted = CapturedArtifact.TAINT_RESTRICTED.equals(artifact.taintLevel);
        SemanticScreenReader.ScreenSnapshot snap = SemanticScreenReader.captureFromSynthetic(
                !artifact.sourcePackage.isEmpty() ? artifact.sourcePackage : artifact.sourceAppId,
                isRestricted,
                titles,
                paragraphs,
                Collections.emptyList(),
                Collections.emptyList());
        LensProjection base = evaluateLens(kind, snap, cfg, memoryContext);
        return base.withArtifactProvenance(artifact);
    }

    /**
     * Pure-JVM lens evaluator (safe for Binder/ContentProvider IPC {@code EVAL_VIEW_TRANSFORM}
     * and host JVM unit tests). Respects {@link SemanticScreenReader.ScreenSnapshot#blocked}.
     */
    public static LensProjection evaluateLens(
            String lensKind,
            SemanticScreenReader.ScreenSnapshot snapshot,
            JSONObject config,
            JSONObject memoryContext) {
        String kind = normalizeLensKind(lensKind);
        JSONObject cfg = config != null ? config : new JSONObject();
        BoundsDp bounds = BoundsDp.fromJson(cfg.optJSONObject("boundsDp"));

        // Subtractive Paper Mat never reads screen content — always allowed even without screen read
        if (LENS_PAPER_MAT.equals(kind)) {
            String matTitle = cfg.optString("label", "Paper Mat");
            String matSub = cfg.optString("subtitle", "Subtractive Chrome Mask · Tap Lift Mat to peek");
            return new LensProjection(
                    LENS_PAPER_MAT,
                    snapshot != null ? snapshot.appId : cfg.optString("appId", "generic"),
                    matTitle,
                    matSub,
                    Collections.emptyList(),
                    "",
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }

        if (snapshot != null && snapshot.blocked) {
            return new LensProjection(
                    kind,
                    snapshot.appId,
                    "View Lens Paused (Protected App)",
                    snapshot.blockReason,
                    Collections.emptyList(),
                    "",
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    true,
                    snapshot.blockReason);
        }

        String appId = snapshot != null ? snapshot.appId : cfg.optString("appId", "generic");

        if (LENS_REDLINE_DIFF.equals(kind)) {
            return buildRedlineDiffProjection(appId, snapshot, cfg, bounds);
        }
        if (LENS_DECISION_CARD.equals(kind)) {
            return buildDecisionCardProjection(appId, snapshot, cfg, bounds);
        }
        if (LENS_CONTEXT_BRIEFING.equals(kind)) {
            return buildContextBriefingProjection(appId, snapshot, memoryContext, cfg, bounds);
        }
        if (LENS_CONCEPT_MAP.equals(kind)) {
            return buildConceptMapProjection(appId, snapshot, cfg, bounds);
        }
        return buildFreeBlocksProjection(appId, snapshot, cfg, bounds);
    }

    private static boolean hasLiveContent(SemanticScreenReader.ScreenSnapshot snap) {
        return snap != null && (!snap.titles.isEmpty() || !snap.paragraphs.isEmpty() || !snap.contacts.isEmpty());
    }

    private static LensProjection buildRedlineDiffProjection(
            String appId,
            SemanticScreenReader.ScreenSnapshot snap,
            JSONObject cfg,
            BoundsDp bounds) {
        boolean demoMode = cfg.optBoolean("demoMode", false);
        String docTitle = (snap != null && !snap.primaryTitle().isEmpty())
                ? snap.primaryTitle()
                : cfg.optString("docTitle", cfg.optString("documentTitle", cfg.optString("title", "Monochrome Redline Diff")));

        List<String> redlines = new ArrayList<>();
        JSONArray clausesArr = cfg.optJSONArray("redlineClauses");
        if (clausesArr == null) {
            clausesArr = cfg.optJSONArray("clauses");
        }
        if (clausesArr != null) {
            for (int i = 0; i < clausesArr.length() && redlines.size() < 6; i++) {
                JSONObject c = clausesArr.optJSONObject(i);
                if (c == null) continue;
                String num = c.optString("number", c.optString("section", "§" + (i + 1)));
                String authorRaw = c.optString("author", "").trim();
                String tag;
                String authorLower = authorRaw.toLowerCase(java.util.Locale.US);
                if (authorLower.contains("opposing") || "op".equals(authorLower) || "[op]".equals(authorLower)) {
                    tag = "[OP]";
                } else if (authorRaw.isEmpty()) {
                    tag = "[ED]";
                } else if (authorRaw.startsWith("[") && authorRaw.endsWith("]")) {
                    tag = authorRaw;
                } else {
                    // Preserve distinct counsel initials rather than collapsing all non-opposing authors to [AK]
                    String initials = buildAuthorInitials(authorRaw);
                    tag = "[" + initials + "]";
                }
                String del = c.optString("delText", c.optString("deletedText", "")).trim();
                String ins = c.optString("insText", c.optString("insertedText", "")).trim();
                if (del.isEmpty() && ins.isEmpty()) continue;
                String heading = c.optString("heading", "").trim();
                StringBuilder line = new StringBuilder();
                line.append(num).append(" ").append(tag);
                if (!heading.isEmpty()) line.append(" ").append(heading).append(": ");
                else line.append(" ");
                if (!del.isEmpty()) line.append("DEL:").append(del);
                if (!del.isEmpty() && !ins.isEmpty()) line.append(" | ");
                if (!ins.isEmpty()) line.append("INS:").append(ins);
                redlines.add(line.toString());
            }
        }

        // Astra V3 Truthfulness Invariant: NEVER fabricate [OP] INS: redlines from plain unchanged prose!
        // Only parse paragraphs carrying genuine tracked-change markup ([+ ...], [- ...], del:/ins:, DEL:/INS:, ->/→, or leading - / + ).
        if (redlines.isEmpty() && snap != null && !snap.paragraphs.isEmpty()) {
            int idx = 1;
            for (String p : snap.paragraphs) {
                if (redlines.size() >= 6) break;
                String trimmed = p != null ? p.trim() : "";
                if (trimmed.isEmpty()) continue;
                String lower = trimmed.toLowerCase(java.util.Locale.US);
                boolean hasExplicitMarkup = lower.contains("del:")
                        || lower.contains("ins:")
                        || trimmed.contains("[+")
                        || trimmed.contains("[-")
                        || trimmed.contains("->")
                        || trimmed.contains("→");
                if (hasExplicitMarkup) {
                    redlines.add(trimmed);
                    idx++;
                } else if (trimmed.startsWith("- ")) {
                    redlines.add("§" + idx + " [ED] DEL:" + trimmed.substring(2).trim());
                    idx++;
                } else if (trimmed.startsWith("+ ")) {
                    redlines.add("§" + idx + " [ED] INS:" + trimmed.substring(2).trim());
                    idx++;
                }
                // Plain unchanged prose is intentionally NOT fabricated into a tracked edit.
            }
        }

        if (redlines.isEmpty() && demoMode) {
            docTitle = "Hardware Supply & IP License Agreement — v4.docx";
            redlines.add("§4.2 [OP] Delivery Acceptance: DEL:thirty (30) business days | INS:ten (10) calendar days");
            redlines.add("§7.1 [OP] Liability Cap: DEL:two times (2×) trailing 12-month fees | INS:aggregate fees paid in prior 3 months");
            redlines.add("§9.4 [AK] Notice & Cure: DEL:written notice via certified mail | INS:electronic notice with 15-day cure window");
        }

        if (redlines.isEmpty()) {
            return new LensProjection(
                    LENS_REDLINE_DIFF,
                    appId,
                    "Monochrome Redline Diff",
                    "Revision metadata unavailable — open Word Review or supply redline markup",
                    Collections.emptyList(),
                    "Revision metadata unavailable. Plain unchanged prose is never fabricated into tracked edits.",
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }

        return new LensProjection(
                LENS_REDLINE_DIFF,
                appId,
                "Monochrome Redline Diff",
                docTitle + " · " + redlines.size() + " tracked edits",
                redlines,
                "Legend: ~~strikethrough~~ = deletion · double-underline = insertion · [OP]/[AK] = author",
                "",
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                bounds,
                false,
                "");
    }

    private static String buildAuthorInitials(String authorRaw) {
        if (authorRaw == null || authorRaw.trim().isEmpty()) return "ED";
        String cleaned = authorRaw.replaceAll("[^A-Za-z0-9\\s]", " ").trim();
        if (cleaned.isEmpty()) return "ED";
        String[] parts = cleaned.split("\\s+");
        if (parts.length == 1) {
            return parts[0].length() <= 3
                    ? parts[0].toUpperCase(java.util.Locale.US)
                    : parts[0].substring(0, 2).toUpperCase(java.util.Locale.US);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length && sb.length() < 3; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)));
            }
        }
        return sb.length() > 0 ? sb.toString() : "ED";
    }

    private static LensProjection buildDecisionCardProjection(
            String appId,
            SemanticScreenReader.ScreenSnapshot snap,
            JSONObject cfg,
            BoundsDp bounds) {
        boolean hasLive = hasLiveContent(snap);
        boolean demoMode = cfg.optBoolean("demoMode", false);

        if (!hasLive && !demoMode && !cfg.has("decisionAsk")) {
            return new LensProjection(
                    LENS_DECISION_CARD,
                    appId,
                    "3-Bullet Decision Card",
                    "Awaiting live thread context",
                    Collections.emptyList(),
                    EMPTY_STATE_MESSAGE,
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }

        String subject = (snap != null && !snap.primaryTitle().isEmpty())
                ? snap.primaryTitle()
                : cfg.optString("title", demoMode ? "Questions before tonight's 8pm coaching call" : "Active Thread");
        String sender = (snap != null && !snap.primaryContact().isEmpty())
                ? snap.primaryContact()
                : cfg.optString("sender", demoMode ? "Rachel Kim" : "Sender");

        List<String> bullets = new ArrayList<>();
        if (snap != null && !snap.paragraphs.isEmpty()) {
            for (String p : snap.paragraphs) {
                String[] sentences = p.split("(?<=[.!?])\\s+");
                for (String s : sentences) {
                    String clean = s.trim();
                    if (clean.length() >= 14 && bullets.size() < 3) {
                        bullets.add(clean);
                    }
                }
                if (bullets.size() >= 3) break;
            }
        }
        if (bullets.isEmpty() && snap != null && !snap.titles.isEmpty()) {
            for (String t : snap.titles) {
                if (bullets.size() >= 3) break;
                bullets.add(t);
            }
        }
        if (bullets.isEmpty() && demoMode) {
            bullets.add("Session confirmed tonight at 8:00 PM on Zoom.");
            bullets.add("Bring one core product decision requiring Q3 clarity.");
            bullets.add("Share one milestone shipped this week (Light Ring + Universal I/O).");
        }

        String ask = cfg.optString(
                "decisionAsk",
                hasLive
                        ? "Confirm next step on \"" + subject + "\" with " + sender + "."
                        : "Confirm 8:00 PM Zoom & pick the #1 product decision to unpack with " + sender + ".");
        String reply = cfg.optString(
                "suggestedReply",
                hasLive
                        ? "Thanks " + sender + " — reviewed \"" + subject + "\" and will follow up with confirmation shortly."
                        : "Confirmed for 8pm! Bringing our Sol:OS Universal App I/O rollout decision and a live Light Ring demo.");

        return new LensProjection(
                LENS_DECISION_CARD,
                appId,
                "3-Bullet Decision Card",
                sender + " · " + subject,
                bullets,
                ask,
                reply,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                bounds,
                false,
                "");
    }

    private static LensProjection buildContextBriefingProjection(
            String appId,
            SemanticScreenReader.ScreenSnapshot snap,
            JSONObject memoryContext,
            JSONObject cfg,
            BoundsDp bounds) {
        boolean hasLive = hasLiveContent(snap);
        boolean demoMode = cfg.optBoolean("demoMode", false);

        List<String> notes = new ArrayList<>();
        if (memoryContext != null) {
            JSONArray arr = memoryContext.optJSONArray("notes");
            if (arr != null) {
                for (int i = 0; i < arr.length() && notes.size() < 6; i++) {
                    String item = arr.optString(i, "").trim();
                    if (!item.isEmpty()) notes.add(item);
                }
            }
            JSONArray entries = memoryContext.optJSONArray("entries");
            if (entries != null) {
                for (int i = 0; i < entries.length() && notes.size() < 6; i++) {
                    JSONObject e = entries.optJSONObject(i);
                    if (e != null) {
                        String summary = e.optString("summary", e.optString("content", "")).trim();
                        if (!summary.isEmpty()) notes.add(summary);
                    }
                }
            }
        }

        if (notes.isEmpty() && !hasLive && !demoMode) {
            return new LensProjection(
                    LENS_CONTEXT_BRIEFING,
                    appId,
                    "Personal Context Briefing",
                    "Personal OS Memory Vault · Idle",
                    Collections.emptyList(),
                    EMPTY_STATE_MESSAGE,
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }

        String contact = (snap != null && !snap.primaryContact().isEmpty())
                ? snap.primaryContact()
                : cfg.optString("contact", demoMode ? "Rachel · Executive Coach" : "Active Contact");
        String subtitle = cfg.optString("subtitle", "Personal OS Memory Vault · Live Context");

        if (notes.isEmpty() && demoMode) {
            notes.add("Last session Dec 22: Aligned on Q3 Sol:OS priorities + Light Ring prototype.");
            notes.add("Open commitment #1: Ship zero-distraction Contextual Quick Settings demo.");
            notes.add("Open commitment #2: Protect two 90m Deep Work blocks before noon daily.");
        }

        String ask = notes.isEmpty()
                ? "No saved Memory Vault notes yet for " + contact + " — tap + Note to Memory to start."
                : notes.size() + " context note" + (notes.size() == 1 ? "" : "s") + " from Memory Vault";

        return new LensProjection(
                LENS_CONTEXT_BRIEFING,
                appId,
                contact,
                subtitle,
                notes,
                ask,
                "",
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                notes,
                bounds,
                false,
                "");
    }

    private static LensProjection buildConceptMapProjection(
            String appId,
            SemanticScreenReader.ScreenSnapshot snap,
            JSONObject cfg,
            BoundsDp bounds) {
        boolean hasLive = hasLiveContent(snap);
        boolean demoMode = cfg.optBoolean("demoMode", false);

        if (!hasLive && !demoMode && !cfg.has("chapter")) {
            return new LensProjection(
                    LENS_CONCEPT_MAP,
                    appId,
                    "Chapter Concept Map",
                    "No live passage captured yet",
                    Collections.emptyList(),
                    EMPTY_STATE_MESSAGE,
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }

        String chapter = (snap != null && !snap.primaryTitle().isEmpty())
                ? snap.primaryTitle()
                : cfg.optString("chapter", "Chapter 4 · The Quality Without a Name");

        List<String> claims = new ArrayList<>();
        if (snap != null && !snap.paragraphs.isEmpty()) {
            for (String p : snap.paragraphs) {
                if (claims.size() >= 3) break;
                claims.add(p.length() > 140 ? p.substring(0, 139).trim() + "…" : p);
            }
        }
        if (claims.isEmpty() && demoMode) {
            claims.add("Humane tools stay quiet until context calls for them, then vanish cleanly.");
            claims.add("Organic adaptation dissolves the boundary between thought and instrument.");
        }

        List<String> nodes;
        List<String> edges;
        if (hasLive) {
            nodes = new ArrayList<>();
            nodes.add(chapter.length() > 24 ? chapter.substring(0, 23).trim() + "…" : chapter);
            for (String c : claims) {
                if (nodes.size() >= 4) break;
                String[] words = c.split("\\s+");
                StringBuilder lbl = new StringBuilder();
                for (int i = 0; i < Math.min(3, words.length); i++) {
                    if (i > 0) lbl.append(' ');
                    lbl.append(words[i]);
                }
                nodes.add(lbl.toString());
            }
            if (nodes.size() < 2) nodes.add("Core Claim");
            edges = new ArrayList<>();
            for (int i = 1; i < nodes.size(); i++) {
                edges.add("0->" + i + ":supports");
            }
        } else {
            nodes = Arrays.asList(
                    "Timeless Pattern",
                    "Quiet Affordances",
                    "Contextual Emergence",
                    "Flow Preservation"
            );
            edges = Arrays.asList(
                    "0->1:replaces chrome",
                    "0->2:activates on need",
                    "1->3:eliminates navigation",
                    "2->3:dissolves OS boundary"
            );
        }

        return new LensProjection(
                LENS_CONCEPT_MAP,
                appId,
                "Chapter Concept Map",
                chapter,
                claims,
                "Tap any claim to pipe a Cloze card directly to Anki",
                "",
                nodes,
                edges,
                Collections.emptyList(),
                Collections.emptyList(),
                bounds,
                false,
                "");
    }

    private static LensProjection buildFreeBlocksProjection(
            String appId,
            SemanticScreenReader.ScreenSnapshot snap,
            JSONObject cfg,
            BoundsDp bounds) {
        boolean demoMode = cfg.optBoolean("demoMode", false);
        List<String> busy = new ArrayList<>();
        JSONArray busyArr = cfg.optJSONArray("busyIntervals");
        if (busyArr != null) {
            for (int i = 0; i < busyArr.length(); i++) {
                String v = busyArr.optString(i, "").trim();
                if (!v.isEmpty()) busy.add(v);
            }
        }
        if (busy.isEmpty() && snap != null) {
            for (String p : snap.paragraphs) {
                if (p.matches(".*\\d{1,2}:\\d{2}\\s*[-–]\\s*\\d{1,2}:\\d{2}.*")) {
                    busy.add(p.replaceAll(".*?(\\d{1,2}:\\d{2}\\s*[-–]\\s*\\d{1,2}:\\d{2}).*", "$1").replace(" ", ""));
                }
            }
        }
        if (busy.isEmpty() && !demoMode) {
            return new LensProjection(
                    LENS_FREE_BLOCKS,
                    appId,
                    "Free Deep-Work Blocks",
                    "No calendar schedule loaded",
                    Collections.emptyList(),
                    EMPTY_STATE_MESSAGE,
                    "",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList(),
                    bounds,
                    false,
                    "");
        }
        if (busy.isEmpty()) {
            busy.add("09:00-10:00");
            busy.add("12:00-13:30");
            busy.add("15:30-16:30");
            busy.add("20:00-20:45");
        }
        int dayStart = cfg.optInt("dayStartMin", 9 * 60);
        int dayEnd = cfg.optInt("dayEndMin", 19 * 60);
        int minBlock = cfg.optInt("minBlockMin", 45);

        List<String> blocks = SemanticScreenReader.computeFreeBlocks(busy, dayStart, dayEnd, minBlock);
        return new LensProjection(
                LENS_FREE_BLOCKS,
                appId,
                "Free Deep-Work Blocks",
                blocks.size() + " focus windows open today",
                blocks,
                "Tap any window to reserve a 90m Deep Work block",
                "",
                Collections.emptyList(),
                Collections.emptyList(),
                blocks,
                Collections.emptyList(),
                bounds,
                false,
                "");
    }

    /** Convenience activation overload using spec config defaults. */
    public boolean activate(String slotId, ShimSpec spec, ActionCallback callback) {
        return activate(slotId, spec, null, null, callback);
    }

    /**
     * Activates a monochrome Sol:OS View Lens overlay over Display-0.
     * Supports custom {@code boundsDp} / {@code boundsPct} from "Draw on Glass" and 1-tap dismiss.
     */
    public boolean activate(
            String slotId,
            ShimSpec spec,
            SemanticScreenReader.ScreenSnapshot snapshot,
            JSONObject memoryContext,
            ActionCallback callback) {
        if (spec == null) return false;
        if (!Settings.canDrawOverlays(overlayContext)) {
            Log.w(TAG, "Cannot show ViewTransform lens: SYSTEM_ALERT_WINDOW not granted");
            return false;
        }
        deactivate();

        JSONObject cfg = spec.getConfig();
        String lensKind = normalizeLensKind(cfg.optString("lensKind", LENS_DECISION_CARD));

        LensProjection projection = evaluateLens(lensKind, snapshot, cfg, memoryContext);
        if (projection.blocked) {
            Log.i(TAG, "ViewTransform lens blocked on protected app: " + projection.blockReason);
            return false;
        }

        this.activeSlotId = slotId;
        this.activeLensKind = lensKind;
        this.activeProjection = projection;
        this.actionCallback = callback;
        this.matLifted = false;
        this.collapsed = false;

        boolean dark = cfg.optBoolean("dark", false);
        BoundsDp resolvedBounds = resolveBoundsDp(cfg, projection.boundsDp);
        lensRoot = buildLensView(projection, dark);

        int flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;

        layoutParams = new WindowManager.LayoutParams(
                SolTheme.dp(overlayContext, resolvedBounds.widthDp),
                LENS_PAPER_MAT.equals(lensKind)
                        ? SolTheme.dp(overlayContext, resolvedBounds.heightDp)
                        : WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT);
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.x = SolTheme.dp(overlayContext, resolvedBounds.xDp);
        layoutParams.y = SolTheme.dp(overlayContext, resolvedBounds.yDp);

        try {
            windowManager.addView(lensRoot, layoutParams);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to attach ViewTransform lens overlay", t);
            lensRoot = null;
            layoutParams = null;
            activeSlotId = null;
            activeLensKind = null;
            activeProjection = null;
            return false;
        }
        return true;
    }

    /** Updates live overlay bounds (e.g. after Draw-on-Glass resize or drag). */
    public void updateBoundsDp(BoundsDp boundsDp) {
        if (boundsDp == null || lensRoot == null || layoutParams == null) return;
        layoutParams.x = SolTheme.dp(overlayContext, boundsDp.xDp);
        layoutParams.y = SolTheme.dp(overlayContext, boundsDp.yDp);
        layoutParams.width = SolTheme.dp(overlayContext, boundsDp.widthDp);
        if (LENS_PAPER_MAT.equals(activeLensKind)) {
            layoutParams.height = SolTheme.dp(overlayContext, boundsDp.heightDp);
        }
        try {
            windowManager.updateViewLayout(lensRoot, layoutParams);
        } catch (Throwable ignored) {}
    }

    public void deactivate() {
        if (lensRoot != null) {
            try {
                windowManager.removeViewImmediate(lensRoot);
            } catch (Throwable ignored) {
                try { windowManager.removeView(lensRoot); } catch (Throwable ignored2) {}
            }
            lensRoot = null;
            layoutParams = null;
        }
        activeSlotId = null;
        activeLensKind = null;
        activeProjection = null;
        actionCallback = null;
        matLifted = false;
        collapsed = false;
    }

    private BoundsDp resolveBoundsDp(JSONObject cfg, BoundsDp explicit) {
        DisplayMetrics dm = overlayContext.getResources().getDisplayMetrics();
        float screenW = dm.widthPixels / Math.max(0.5f, dm.density);
        float screenH = dm.heightPixels / Math.max(0.5f, dm.density);
        if (explicit != null) {
            return clampBounds(explicit, screenW, screenH);
        }
        JSONObject pct = cfg.optJSONObject("boundsPct");
        if (pct != null) {
            BoundsDp fromPct = BoundsDp.fromBoundsPct(pct, screenW, screenH);
            if (fromPct != null) return clampBounds(fromPct, screenW, screenH);
        }
        float defaultW = Math.min(screenW - 32f, 360f);
        return clampBounds(new BoundsDp(16f, 68f, defaultW, 220f), screenW, screenH);
    }

    private BoundsDp clampBounds(BoundsDp b, float screenW, float screenH) {
        float w = Math.min(b.widthDp, Math.max(160f, screenW - 16f));
        float h = Math.min(b.heightDp, Math.max(64f, screenH - 64f));
        float x = Math.max(8f, Math.min(screenW - w - 8f, b.xDp));
        float y = Math.max(28f, Math.min(screenH - 80f, b.yDp));
        return new BoundsDp(x, y, w, h);
    }

    private View buildLensView(LensProjection proj, boolean dark) {
        if (LENS_PAPER_MAT.equals(proj.lensKind)) {
            return buildPaperMatView(proj, dark);
        }

        LinearLayout card = new LinearLayout(overlayContext) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                int code = event.getKeyCode();
                if (code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_BACK) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        dismissByUser();
                    }
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setFocusableInTouchMode(true);
        card.setBackground(SolTheme.roundedBox(
                overlayContext,
                SolTheme.bgGround(dark),
                SolTheme.borderStrong(dark),
                1.5f,
                16f));
        int pad = SolTheme.dp(overlayContext, 14);
        card.setPadding(pad, pad, pad, pad);

        // Header bar (draggable handle + title + 1-tap dismiss)
        LinearLayout header = new LinearLayout(overlayContext);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        attachDragHandler(header);

        LinearLayout titleCol = new LinearLayout(overlayContext);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(titleCol, titleLp);

        TextView eyebrow = new TextView(overlayContext);
        eyebrow.setText("SOL:OS VIEW LENS · " + proj.lensKind.toUpperCase().replace('_', ' '));
        eyebrow.setTypeface(SolTheme.FONT_MONO);
        eyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        eyebrow.setTextColor(SolTheme.inkSecondary(dark));
        titleCol.addView(eyebrow);

        TextView titleView = new TextView(overlayContext);
        titleView.setText(proj.title);
        titleView.setTypeface(SolTheme.FONT_DISPLAY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        titleView.setTextColor(SolTheme.inkPrimary(dark));
        titleCol.addView(titleView);

        TextView closeBtn = buildPillButton("✕", false, dark);
        closeBtn.setOnClickListener(v -> dismissByUser());
        header.addView(closeBtn);
        card.addView(header);

        if (!proj.subtitle.isEmpty()) {
            TextView sub = new TextView(overlayContext);
            sub.setText(proj.subtitle);
            sub.setTypeface(SolTheme.FONT_SANS);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            sub.setTextColor(SolTheme.inkSecondary(dark));
            sub.setPadding(0, SolTheme.dp(overlayContext, 4), 0, SolTheme.dp(overlayContext, 8));
            card.addView(sub);
        }

        // Scrollable content body
        ScrollView scroll = new ScrollView(overlayContext);
        LinearLayout body = new LinearLayout(overlayContext);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        card.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        if (LENS_CONCEPT_MAP.equals(proj.lensKind) && !proj.conceptNodes.isEmpty()) {
            ConceptMapCanvasView graphView = new ConceptMapCanvasView(overlayContext, proj.conceptNodes, dark);
            body.addView(graphView, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    SolTheme.dp(overlayContext, 126)));
        }

        if (LENS_FREE_BLOCKS.equals(proj.lensKind)) {
            for (String slot : proj.freeBlocks) {
                LinearLayout row = new LinearLayout(overlayContext);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.bgSurface(dark), SolTheme.borderHairline(dark), 1f, 10f));
                int rPad = SolTheme.dp(overlayContext, 10);
                row.setPadding(rPad, rPad, rPad, rPad);

                TextView slotTv = new TextView(overlayContext);
                slotTv.setText(slot);
                slotTv.setTypeface(SolTheme.FONT_MONO);
                slotTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                slotTv.setTextColor(SolTheme.inkPrimary(dark));
                row.addView(slotTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView reserveBtn = buildPillButton("Block Focus", true, dark);
                reserveBtn.setOnClickListener(v -> {
                    JSONObject p = new JSONObject();
                    try { p.put("slot", slot); } catch (JSONException ignored) {}
                    emitAction("reserve_focus_block", p);
                    reserveBtn.setText("Reserved ✓");
                });
                row.addView(reserveBtn);

                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rowLp.bottomMargin = SolTheme.dp(overlayContext, 6);
                body.addView(row, rowLp);
            }
        } else if (LENS_REDLINE_DIFF.equals(proj.lensKind)) {
            for (String line : proj.bullets) {
                TextView tv = new TextView(overlayContext);
                tv.setText(formatRedlineSpan(line));
                tv.setTypeface(SolTheme.FONT_SANS);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tv.setTextColor(SolTheme.inkPrimary(dark));
                tv.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.bgSurface(dark), SolTheme.borderHairline(dark), 1f, 8f));
                int rp = SolTheme.dp(overlayContext, 8);
                tv.setPadding(rp, rp, rp, rp);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = SolTheme.dp(overlayContext, 6);
                body.addView(tv, rlp);
            }
        } else {
            for (String bullet : proj.bullets) {
                TextView tv = new TextView(overlayContext);
                tv.setText("• " + bullet);
                tv.setTypeface(SolTheme.FONT_SANS);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                tv.setTextColor(SolTheme.inkPrimary(dark));
                tv.setPadding(0, SolTheme.dp(overlayContext, 3), 0, SolTheme.dp(overlayContext, 3));
                body.addView(tv);
            }
        }

        if (!proj.decisionAsk.isEmpty() && !LENS_FREE_BLOCKS.equals(proj.lensKind)) {
            TextView askBox = new TextView(overlayContext);
            askBox.setText(proj.decisionAsk);
            askBox.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            askBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            askBox.setTextColor(SolTheme.inkPrimary(dark));
            askBox.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.bgSurface(dark), SolTheme.borderHairline(dark), 1f, 10f));
            int ap = SolTheme.dp(overlayContext, 10);
            askBox.setPadding(ap, ap, ap, ap);
            LinearLayout.LayoutParams askLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            askLp.topMargin = SolTheme.dp(overlayContext, 8);
            body.addView(askBox, askLp);
        }

        // Action strip
        LinearLayout actions = new LinearLayout(overlayContext);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = SolTheme.dp(overlayContext, 10);

        if (LENS_DECISION_CARD.equals(proj.lensKind) && !proj.suggestedReply.isEmpty()) {
            TextView draftBtn = buildPillButton("Accept & Draft Reply", true, dark);
            draftBtn.setOnClickListener(v -> {
                JSONObject p = new JSONObject();
                try { p.put("reply", proj.suggestedReply); } catch (JSONException ignored) {}
                emitAction("draft_reply", p);
            });
            actions.addView(draftBtn);
        } else if (LENS_REDLINE_DIFF.equals(proj.lensKind) && !proj.bullets.isEmpty()) {
            TextView obBtn = buildPillButton("Pipe Obligations → Calendar", true, dark);
            obBtn.setOnClickListener(v -> {
                JSONObject p = new JSONObject();
                try { p.put("redline", proj.bullets.get(0)); } catch (JSONException ignored) {}
                emitAction("pipe_obligations", p);
            });
            actions.addView(obBtn);
        } else if (LENS_CONCEPT_MAP.equals(proj.lensKind) && !proj.bullets.isEmpty()) {
            TextView ankiBtn = buildPillButton("Pipe Claim to Anki", true, dark);
            ankiBtn.setOnClickListener(v -> {
                JSONObject p = new JSONObject();
                try {
                    p.put("claim", proj.bullets.get(0));
                } catch (JSONException ignored) {}
                emitAction("pipe_to_anki", p);
            });
            actions.addView(ankiBtn);
        } else if (LENS_CONTEXT_BRIEFING.equals(proj.lensKind)) {
            TextView memBtn = buildPillButton("+ Note to Memory", true, dark);
            memBtn.setOnClickListener(v -> emitAction("add_memory_note", new JSONObject()));
            actions.addView(memBtn);
        }

        if (actions.getChildCount() > 0) {
            card.addView(actions, actLp);
        }

        return card;
    }

    private static CharSequence formatRedlineSpan(String raw) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (raw == null || raw.isEmpty()) return sb;
        int delIdx = raw.indexOf("DEL:");
        int insIdx = raw.indexOf("INS:");
        if (delIdx < 0 && insIdx < 0) {
            sb.append(raw);
            return sb;
        }
        int prefixEnd = delIdx >= 0 ? delIdx : insIdx;
        String prefix = raw.substring(0, prefixEnd).trim();
        if (!prefix.isEmpty()) {
            int pStart = sb.length();
            sb.append(prefix).append("\n");
            sb.setSpan(new StyleSpan(Typeface.BOLD), pStart, pStart + prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (delIdx >= 0) {
            int delEnd = insIdx > delIdx ? raw.lastIndexOf('|', insIdx) : raw.length();
            if (delEnd < delIdx) delEnd = raw.length();
            String delText = raw.substring(delIdx + 4, delEnd).trim();
            int start = sb.length();
            sb.append(delText);
            sb.setSpan(new StrikethroughSpan(), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (insIdx >= 0) sb.append("  →  ");
        }
        if (insIdx >= 0) {
            String insText = raw.substring(insIdx + 4).trim();
            int start = sb.length();
            sb.append(insText);
            sb.setSpan(new UnderlineSpan(), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }

    private View buildPaperMatView(LensProjection proj, boolean dark) {
        FrameLayout mat = new FrameLayout(overlayContext);
        mat.setBackground(SolTheme.roundedBox(
                overlayContext,
                SolTheme.bgGround(dark),
                SolTheme.borderHairline(dark),
                1f,
                12f));

        LinearLayout bar = new LinearLayout(overlayContext);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int p = SolTheme.dp(overlayContext, 8);
        bar.setPadding(p, p, p, p);
        attachDragHandler(bar);

        TextView label = new TextView(overlayContext);
        label.setText(proj.title);
        label.setTypeface(SolTheme.FONT_MONO);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        label.setTextColor(SolTheme.inkSecondary(dark));
        bar.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView liftBtn = buildPillButton("Lift Mat", false, dark);
        liftBtn.setOnClickListener(v -> {
            matLifted = !matLifted;
            mat.setAlpha(matLifted ? 0.18f : 1.0f);
            liftBtn.setText(matLifted ? "Drop Mat" : "Lift Mat");
        });
        bar.addView(liftBtn);

        TextView closeBtn = buildPillButton("✕", false, dark);
        closeBtn.setOnClickListener(v -> dismissByUser());
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        closeLp.leftMargin = SolTheme.dp(overlayContext, 6);
        bar.addView(closeBtn, closeLp);

        mat.addView(bar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP));
        return mat;
    }

    private TextView buildPillButton(String text, boolean primary, boolean dark) {
        TextView btn = new TextView(overlayContext);
        btn.setText(text);
        btn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btn.setTextColor(primary ? SolTheme.activeInk(dark) : SolTheme.inkPrimary(dark));
        btn.setBackground(SolTheme.pill(
                overlayContext,
                primary ? SolTheme.activeFill(dark) : SolTheme.bgSurface(dark),
                SolTheme.borderStrong(dark),
                1f));
        int hPad = SolTheme.dp(overlayContext, 10);
        int vPad = SolTheme.dp(overlayContext, 5);
        btn.setPadding(hPad, vPad, hPad, vPad);
        return btn;
    }

    private void attachDragHandler(View handle) {
        final float[] startTouch = new float[2];
        final int[] startPos = new int[2];
        handle.setOnTouchListener((v, ev) -> {
            if (layoutParams == null || lensRoot == null) return false;
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startTouch[0] = ev.getRawX();
                    startTouch[1] = ev.getRawY();
                    startPos[0] = layoutParams.x;
                    startPos[1] = layoutParams.y;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    layoutParams.x = startPos[0] + Math.round(ev.getRawX() - startTouch[0]);
                    layoutParams.y = startPos[1] + Math.round(ev.getRawY() - startTouch[1]);
                    try {
                        windowManager.updateViewLayout(lensRoot, layoutParams);
                    } catch (Throwable ignored) {}
                    return true;
                default:
                    return false;
            }
        });
    }

    private void emitAction(String actionId, JSONObject payload) {
        if (actionCallback != null) {
            actionCallback.onLensAction(activeSlotId, activeLensKind, actionId, payload);
        }
    }

    private void dismissByUser() {
        String sid = activeSlotId;
        String kind = activeLensKind;
        ActionCallback cb = actionCallback;
        deactivate();
        if (cb != null) {
            cb.onLensDismissed(sid, kind);
        }
    }

    /** Crisp monochrome node-and-edge Concept Map rendered directly on LivePaper GPU Canvas. */
    private static final class ConceptMapCanvasView extends View {
        private final List<String> nodes;
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint boxFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint boxStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        ConceptMapCanvasView(Context ctx, List<String> nodes, boolean dark) {
            super(ctx);
            this.nodes = nodes != null ? nodes : Collections.emptyList();
            linePaint.setColor(SolTheme.inkSecondary(dark));
            linePaint.setStrokeWidth(SolTheme.dpf(ctx, 1.5f));
            linePaint.setStyle(Paint.Style.STROKE);

            boxFill.setColor(SolTheme.bgSurface(dark));
            boxFill.setStyle(Paint.Style.FILL);

            boxStroke.setColor(SolTheme.borderStrong(dark));
            boxStroke.setStrokeWidth(SolTheme.dpf(ctx, 1.25f));
            boxStroke.setStyle(Paint.Style.STROKE);

            textPaint.setColor(SolTheme.inkPrimary(dark));
            textPaint.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            textPaint.setTextSize(SolTheme.sp(ctx, 10.5f));
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0 || nodes.isEmpty()) return;

            float[][] pts = new float[][]{
                    {w * 0.50f, h * 0.22f},
                    {w * 0.24f, h * 0.56f},
                    {w * 0.76f, h * 0.56f},
                    {w * 0.50f, h * 0.84f}
            };
            int count = Math.min(nodes.size(), pts.length);
            if (count >= 2) canvas.drawLine(pts[0][0], pts[0][1], pts[1][0], pts[1][1], linePaint);
            if (count >= 3) canvas.drawLine(pts[0][0], pts[0][1], pts[2][0], pts[2][1], linePaint);
            if (count >= 4) {
                canvas.drawLine(pts[1][0], pts[1][1], pts[3][0], pts[3][1], linePaint);
                canvas.drawLine(pts[2][0], pts[2][1], pts[3][0], pts[3][1], linePaint);
            }

            float halfW = Math.min(w * 0.21f, SolTheme.dpf(getContext(), 72f));
            float halfH = SolTheme.dpf(getContext(), 14f);
            float rad = SolTheme.dpf(getContext(), 8f);
            for (int i = 0; i < count; i++) {
                float cx = pts[i][0];
                float cy = pts[i][1];
                rect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
                canvas.drawRoundRect(rect, rad, rad, boxFill);
                canvas.drawRoundRect(rect, rad, rad, boxStroke);
                String label = nodes.get(i);
                if (label.length() > 18) label = label.substring(0, 17) + "…";
                canvas.drawText(label, cx, cy + textPaint.getTextSize() * 0.35f, textPaint);
            }
        }
    }

    private static Context createOverlayWindowContext(Context context) {
        Context app = context.getApplicationContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                DisplayManager dm = (DisplayManager) app.getSystemService(Context.DISPLAY_SERVICE);
                Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
                if (display != null) {
                    return app.createDisplayContext(display)
                            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
                }
            } catch (Throwable ignored) {}
        }
        return app;
    }

    private static JSONArray toJsonArray(List<String> list) {
        JSONArray arr = new JSONArray();
        for (String s : list) arr.put(s);
        return arr;
    }
}
