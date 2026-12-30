import android.graphics.RectF;

import com.daylight.solos.contextual.ai.AiShimSynthesizer;
import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.artifact.CapturedArtifact;
import com.daylight.solos.contextual.artifact.DocAnchorResolver;
import com.daylight.solos.contextual.artifact.ExecutionReceipt;
import com.daylight.solos.contextual.artifact.PrivacyModeController;
import com.daylight.solos.contextual.core.ForegroundAppPoller;
import com.daylight.solos.contextual.engine.DisplayFrontlightController;
import com.daylight.solos.contextual.engine.LightRingGeometry;
import com.daylight.solos.contextual.ink.InkStroke;
import com.daylight.solos.contextual.ink.OcrPipeline;
import com.daylight.solos.contextual.ink.SpatialDiagramMatcher;
import com.daylight.solos.contextual.ink.StrokeClassifier;
import com.daylight.solos.contextual.ink.StylusChecklistOverlay;
import com.daylight.solos.contextual.io.CrossAppPipeEngine;
import com.daylight.solos.contextual.io.InputModalityEngine;
import com.daylight.solos.contextual.io.MemoryVaultStore;
import com.daylight.solos.contextual.io.MicroAppletRuntime;
import com.daylight.solos.contextual.io.SemanticScreenReader;
import com.daylight.solos.contextual.io.ViewTransformEngine;
import com.daylight.solos.contextual.io.VoiceCommandRouter;
import com.daylight.solos.contextual.ipc.ContextualSlotContract;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.PinnedApp;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.model.SolShimCodec;
import com.daylight.solos.contextual.model.SystemSettingSlot;
import com.daylight.solos.contextual.store.ArchetypeClassifier;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Wave 2 Comprehensive Pure-JVM Smoke & Regression Test Suite for Sol:OS Contextual Quick Settings.
 *
 * Validates:
 * 1. Catalog JSON integrity & parity between spec/contextual-shortcuts.json and android/assets/.
 * 2. Both Hero Tests: Zoom Light Ring (Slot #1) and Todoist Stylus Ink Checklist (Slot #1).
 * 3. ShimRegistryStore CRUD, atomic disk persistence, unified drawer notes export/import, fallback.
 * 4. SolShimVerifier security (URI scheme blocking), DC1 hardware bounds, grayscale & WCAG math.
 * 5. AiShimSynthesizer deterministic synthesis AND stateful multi-turn refine() w/ lockedParams!
 * 6. ForegroundAppPoller transient system dialog filtering (permissioncontroller, intentresolver).
 * 7. LightRingGeometry across portrait (1184x1584) & landscape (1584x1184), 200 & 270 dpi,
 *    asymmetric edgeMultipliers, and Bottom Control Safe-Zone Arch Cutout (archCutoutDp).
 * 8. DisplayFrontlightController perceptual brightness curve, dead rung 2 skip, MTK >=256 amber safety.
 * 9. Hero Test #2 Ink Pipeline: StrokeClassifier cursive-ascender safety & SpatialDiagramMatcher
 *    right-margin vertical alignment + between-task parent-above affinity!
 */
public final class SmokeTest {

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        File repoRoot = args.length > 0 ? new File(args[0]) : new File(".");
        File specCatalog = new File(repoRoot, "spec/contextual-shortcuts.json");
        File assetCatalog = new File(repoRoot, "android/assets/contextual-shortcuts.json");

        assertTrue("spec/contextual-shortcuts.json exists", specCatalog.isFile());
        assertTrue("android/assets/contextual-shortcuts.json exists", assetCatalog.isFile());

        String specJson = Files.readString(specCatalog.toPath(), StandardCharsets.UTF_8);
        String assetJson = Files.readString(assetCatalog.toPath(), StandardCharsets.UTF_8);
        assertEquals("Spec & Android asset catalogs are identical", specJson, assetJson);

        File tmpDir = Files.createTempDirectory("solos_qs_test_").toFile();
        tmpDir.deleteOnExit();
        File overridesFile = new File(tmpDir, "user_shims_v1.json");

        // 1. Catalog Integrity & Both Hero Tests
        ShimRegistryStore store = ShimRegistryStore.createForTest(specJson, overridesFile);
        List<PinnedApp> pinned = store.getPinnedApps();
        List<SystemSettingSlot> sys = store.getSystemSettings();
        assertEquals("Pinned apps count is 6", 6, pinned.size());
        assertEquals("System settings count is 6", 6, sys.size());

        List<String> requiredApps = Arrays.asList(
                "zoom", "todoist", "calendar", "email", "spotify", "kindle", "chatgpt", "anki");
        for (String appId : requiredApps) {
            AppContextualProfile p = store.getProfileForPackage(appId);
            assertTrue("Profile loaded for " + appId, !p.isFallback);
            assertEquals("6 active slots for " + appId, 6, p.activeSlots.size());
            assertTrue("Alternates exist for " + appId, p.alternates.size() >= 3);
        }

        // Hero Test #1: Zoom Light Ring
        AppContextualProfile zoom = store.getProfileForPackage("us.zoom.videomeetings");
        assertEquals("Zoom profile resolved by packageName", "zoom", zoom.id);
        ShortcutSlot lightRing = zoom.activeSlots.get(0);
        assertEquals("Zoom Slot #1 is zoom_light_ring", "zoom_light_ring", lightRing.id);
        assertEquals("Light Ring shim type", ShimSpec.TYPE_LIGHT_RING, lightRing.shim.type);
        assertTrue("Light Ring touchPassthrough=true", lightRing.shim.touchPassthrough);
        assertEquals("Light Ring default thicknessDp=36", 36, lightRing.shim.getInt("thicknessDp", -1));
        assertTrue("Light Ring restoreOnDisable=true", lightRing.shim.getBoolean("restoreOnDisable", false));
        assertEquals("Light Ring paper-white amberRateTarget=256", 256, lightRing.shim.getInt("amberRateTarget", -1));

        // Hero Test #2: Todoist Stylus Ink Checklist
        AppContextualProfile todoist = store.getProfileForPackage("com.todoist");
        assertEquals("Todoist profile resolved by packageName", "todoist", todoist.id);
        ShortcutSlot inkChecklist = todoist.activeSlots.get(0);
        assertEquals("Todoist Slot #1 is todoist-ink-checklist", "todoist-ink-checklist", inkChecklist.id);
        assertEquals("Ink Checklist shim type", ShimSpec.TYPE_INK_CHECKLIST_MODAL, inkChecklist.shim.type);
        assertTrue("Ink Checklist touchPassthrough=false", !inkChecklist.shim.touchPassthrough);

        // 2. ShimRegistryStore Mutations, Drawer Notes Round-Trip & Unknown App Fallback
        AppContextualProfile unknown = store.getProfileForPackage("md.obsidian");
        assertTrue("Unknown app gets smart fallback profile", unknown.isFallback);
        assertEquals("Unknown app fallback still provides 6 slots", 6, unknown.activeSlots.size());

        ShortcutSlot altSoftbox = zoom.findSlotById("zoom_warm_softbox");
        assertTrue("Zoom alternate zoom_warm_softbox exists", altSoftbox != null);
        AppContextualProfile afterSwap = store.swapSlot("us.zoom.videomeetings", 5, altSoftbox);
        assertEquals("Slot 5 swapped to zoom_warm_softbox", "zoom_warm_softbox", afterSwap.activeSlots.get(5).id);

        ShortcutSlot updatedRing = store.updateShimParam("us.zoom.videomeetings", "zoom_light_ring", "thicknessDp", 64);
        assertEquals("Light Ring param updated to 64dp", 64, updatedRing.shim.getInt("thicknessDp", -1));
        assertTrue("Light Ring subtitle reflects 64dp", updatedRing.subtitle.contains("64dp"));

        store.saveDrawerNotes("notes_zoom_session", "[\"[20:05] Follow up with Rachel\"]");
        store.flushSync();
        assertTrue("Overrides persisted to disk", overridesFile.exists());
        ShimRegistryStore reloaded = ShimRegistryStore.createForTest(specJson, overridesFile);
        AppContextualProfile reloadedZoom = reloaded.getProfileForPackage("us.zoom.videomeetings");
        assertEquals("Reloaded Slot 5 preserved", "zoom_warm_softbox", reloadedZoom.activeSlots.get(5).id);
        assertEquals("Reloaded Light Ring thickness preserved", 64,
                reloadedZoom.findSlotById("zoom_light_ring").shim.getInt("thicknessDp", -1));
        assertTrue("Drawer notes persisted across reload",
                reloaded.getDrawerNotes("notes_zoom_session").contains("Rachel"));

        String bundle = reloaded.exportBundleJson();
        reloaded.resetApp("us.zoom.videomeetings");
        assertEquals("Reset restores default Zoom Slot 5", "zoom_recap_bookmark",
                reloaded.getProfileForPackage("us.zoom.videomeetings").activeSlots.get(5).id);
        reloaded.importBundleJson(bundle);
        assertEquals("Import bundle restores Zoom Slot 5", "zoom_warm_softbox",
                reloaded.getProfileForPackage("us.zoom.videomeetings").activeSlots.get(5).id);
        assertTrue("Import bundle restores drawer notes",
                reloaded.getDrawerNotes("notes_zoom_session").contains("Rachel"));

        // 3. SolShimVerifier Security & Hardware Guardrails
        assertTrue("Allows https URI", SolShimVerifier.isUriAllowed("https://daylightcomputer.com"));
        assertTrue("Allows todoist URI", SolShimVerifier.isUriAllowed("todoist://today"));
        assertTrue("Allows zoomus URI", SolShimVerifier.isUriAllowed("zoomus://zoom.us/join"));
        assertTrue("Blocks file:// URI", !SolShimVerifier.isUriAllowed("file:///etc/passwd"));
        assertTrue("Blocks content:// URI", !SolShimVerifier.isUriAllowed("content://contacts/people"));
        assertTrue("Blocks javascript: URI", !SolShimVerifier.isUriAllowed("javascript:alert(1)"));
        assertTrue("Blocks intent: URI", !SolShimVerifier.isUriAllowed("intent:#Intent;end"));

        ShortcutSlot badRing = new ShortcutSlot(
                "bad_ring", "Bad Ring", "", "light_ring", "", false, true, false, ShortcutSlot.SOURCE_AI,
                new ShimSpec(ShimSpec.TYPE_LIGHT_RING, ShimSpec.SURFACE_OVERLAY_WINDOW, false,
                        new JSONObject().put("amberRateTarget", 100).put("color", "#FFFBF0").put("thicknessDp", 300)));
        ShortcutSlot cleanRing = SolShimVerifier.verifyAndSanitize(badRing);
        assertTrue("Verifier enforces Light Ring touchPassthrough=true", cleanRing.shim.touchPassthrough);
        assertTrue("Verifier clamps amberRateTarget >= 256", cleanRing.shim.getInt("amberRateTarget", 0) >= 256);
        assertEquals("Verifier snaps RGB tint to pure #FFFFFF", "#FFFFFF", cleanRing.shim.getString("color", ""));
        assertTrue("Verifier clamps thicknessDp <= 120", cleanRing.shim.getInt("thicknessDp", 999) <= 120);
        assertTrue("WCAG AAA contrast white vs #1A1A1A >= 17",
                SolShimVerifier.contrastRatio(0xFFFFFF, 0x1A1A1A) >= 17.0);
        assertTrue("WCAG AAA contrast #535353 vs #FFFFFF >= 7.0",
                SolShimVerifier.contrastRatio(0x535353, 0xFFFFFF) >= 7.0);

        // 4. AiShimSynthesizer Natural-Language + Stateful Multi-Turn refine() with lockedParams
        AiShimSynthesizer synth = new AiShimSynthesizer(store);

        AiShimSynthesizer.SynthesisResult r1 = synth.synthesize("add a 44dp light ring around zoom", "zoom");
        assertEquals("AI light ring type", ShimSpec.TYPE_LIGHT_RING, r1.slot.shim.type);
        assertEquals("AI light ring extracted 44dp", 44, r1.slot.shim.getInt("thicknessDp", -1));
        assertTrue("AI light ring touchPassthrough", r1.slot.shim.touchPassthrough);

        // Refine: lock thicknessDp=44, ask for thicker top border + softer inner edge + warmer
        Set<String> locked = new HashSet<>(Collections.singletonList("thicknessDp"));
        AiShimSynthesizer.SynthesisResult refined = synth.refine(
                r1.slot, "make the top border thicker and softer and warmer", locked, "zoom");
        assertEquals("Refined preserves slot id", r1.slot.id, refined.slot.id);
        assertEquals("Refined preserves shim type", ShimSpec.TYPE_LIGHT_RING, refined.slot.shim.type);
        assertEquals("Locked thicknessDp=44 NOT overwritten", 44, refined.slot.shim.getInt("thicknessDp", -1));
        JSONObject mults = refined.slot.shim.getConfig().optJSONObject("edgeMultipliers");
        assertTrue("Top edge multiplier boosted > 1.0", mults != null && mults.optDouble("top", 1.0) > 1.0);
        assertTrue("Inner feather softened > 8dp", refined.slot.shim.getInt("innerFeatherDp", 0) > 8);
        assertTrue("Warmth increased > 256", refined.slot.shim.getInt("amberRateTarget", 256) > 256);

        AiShimSynthesizer.SynthesisResult r3 = synth.synthesize("25 min pomodoro bar", "todoist");
        assertEquals("AI pomodoro bar type", ShimSpec.TYPE_OVERLAY_BAR, r3.slot.shim.type);
        assertEquals("AI pomodoro extracted 25m", 25, r3.slot.shim.getInt("durationMinutes", -1));

        AiShimSynthesizer.SynthesisResult r5 = synth.synthesize("dim peripheral edges 40%", "kindle");
        assertEquals("AI dimmer type", ShimSpec.TYPE_FOCUS_MASK, r5.slot.shim.type);
        assertEquals("AI dimmer peripheral_edges region", "peripheral_edges", r5.slot.shim.getString("maskRegion", ""));
        assertTrue("AI dimmer extracted ~0.40 opacity", Math.abs(r5.slot.shim.getDouble("opacity", 0) - 0.40) < 0.01);

        AiShimSynthesizer.SynthesisResult r6 = synth.synthesize("handwritten stylus ink checklist with diagrams", "todoist");
        assertEquals("AI ink checklist type", ShimSpec.TYPE_INK_CHECKLIST_MODAL, r6.slot.shim.type);

        // 5. ForegroundAppPoller Transient Dialog Protection
        assertTrue("Ignores Google PermissionController",
                ForegroundAppPoller.shouldIgnorePackage("com.google.android.permissioncontroller", "com.daylight.solos.contextual"));
        assertTrue("Ignores AOSP PermissionController",
                ForegroundAppPoller.shouldIgnorePackage("com.android.permissioncontroller", "com.daylight.solos.contextual"));
        assertTrue("Ignores IntentResolver share sheet",
                ForegroundAppPoller.shouldIgnorePackage("com.android.intentresolver", "com.daylight.solos.contextual"));
        assertTrue("Ignores SystemUI",
                ForegroundAppPoller.shouldIgnorePackage("com.android.systemui", "com.daylight.solos.contextual"));
        assertTrue("Does NOT ignore Zoom",
                !ForegroundAppPoller.shouldIgnorePackage("us.zoom.videomeetings", "com.daylight.solos.contextual"));

        // 6. LightRingGeometry Math (Portrait 1184x1584 & Landscape 1584x1184, 200 & 270 dpi, Asymmetric + Arch)
        LightRingGeometry.Bounds dev270 = LightRingGeometry.compute(
                1184, 1584, 1.6875f, 36f, 16f, 96f, 24f, 8f);
        assertTrue("270dpi 36dp -> 60.75px", Math.abs(dev270.thicknessPx - 60.75f) < 0.01f);
        assertTrue("270dpi Zoom center aperture wide & usable", dev270.innerWidth() > 1000f && dev270.innerHeight() > 1400f);

        LightRingGeometry.Bounds consumer200 = LightRingGeometry.compute(
                1184, 1584, 1.25f, 36f, 16f, 96f, 24f, 8f);
        assertTrue("200dpi 36dp -> 45.0px", Math.abs(consumer200.thicknessPx - 45.0f) < 0.01f);

        // Landscape 1584x1184 with asymmetric top=1.6x and bottom arch cutout=64dp
        LightRingGeometry.EdgeMultipliers asym = new LightRingGeometry.EdgeMultipliers(1.6f, 1.0f, 0.8f, 1.0f);
        LightRingGeometry.Bounds landAsym = LightRingGeometry.compute(
                1584, 1184, 1.6875f, 40f, 16f, 96f, 24f, 12f, asym, 64f);
        assertTrue("Asymmetric topPx > rightPx", landAsym.topPx > landAsym.rightPx * 1.5f);
        assertTrue("Asymmetric bottomPx < rightPx", landAsym.bottomPx < landAsym.rightPx);
        assertTrue("Bottom arch cutout active", landAsym.hasArchCutout());
        assertTrue("Arch cutout clears bottom center width", (landAsym.archRight - landAsym.archLeft) > 700f);
        assertTrue("Landscape preserves >=40% inner height", landAsym.innerHeight() >= 1184f * 0.40f);

        // 7. DisplayFrontlightController Pure Math
        assertEquals("Perceptual 0.0 -> raw 1 (off)", 1, DisplayFrontlightController.perceptualToRaw(0f));
        assertEquals("Perceptual 1.0 -> raw 153 (soft cap)", 153, DisplayFrontlightController.perceptualToRaw(1f));
        for (int i = 0; i <= 100; i++) {
            int raw = DisplayFrontlightController.perceptualToRaw(i / 100f);
            assertTrue("Dead rung 2 is never emitted (i=" + i + ")", raw != 2);
        }
        assertEquals("Warmth 0.0 -> 256 (paper white)", 256,
                DisplayFrontlightController.warmthFractionToAmberRate(0f));
        assertEquals("Warmth 1.0 -> 511 (full amber)", 511,
                DisplayFrontlightController.warmthFractionToAmberRate(1f));
        assertTrue("Amber rate never below MTK sentinel 256",
                DisplayFrontlightController.warmthFractionToAmberRate(-10f) >= 256);
        assertEquals("Warmth zone paper white", "paper white", DisplayFrontlightController.warmthZoneLabel(0.05f));
        assertEquals("Warmth zone pure amber", "pure amber", DisplayFrontlightController.warmthZoneLabel(0.95f));

        // 8. Hero Test #2 Ink Pipeline: StrokeClassifier (cursive ascender safety!) & SpatialDiagramMatcher
        testInkClassifierAndSpatialMatcher();

        // 9. Wave 3 Universal App I/O Pillars (Input, View, MicroApplet, Output Pipe + Memory Vault, IPC, AI, Archetypes)
        testWave3UniversalIoPillars(repoRoot, specJson, tmpDir, store, synth);

        // 10. Astra V3 Council Fixes (Artifact Core, Privacy Toggle, Truthful Receipts, Zero Fake Redlines, Clamp, Multi-Pillar Round-Trip)
        testAstraV3CouncilFixes(tmpDir);

        System.out.println("ALL ASTRA-V3 SMOKE TESTS PASSED (" + passed + " assertions verified)");
    }

    private static void testWave3UniversalIoPillars(
            File repoRoot,
            String specJson,
            File tmpDir,
            ShimRegistryStore store,
            AiShimSynthesizer synth) throws Exception {

        // 9A. New IPC Contract Constants
        assertEquals("IPC METHOD_RUN_CROSS_APP_PIPE", "RUN_CROSS_APP_PIPE", ContextualSlotContract.METHOD_RUN_CROSS_APP_PIPE);
        assertEquals("IPC METHOD_EVAL_VIEW_TRANSFORM", "EVAL_VIEW_TRANSFORM", ContextualSlotContract.METHOD_EVAL_VIEW_TRANSFORM);
        assertEquals("IPC METHOD_RUN_MICRO_APPLET", "RUN_MICRO_APPLET", ContextualSlotContract.METHOD_RUN_MICRO_APPLET);
        assertEquals("IPC METHOD_QUERY_MEMORY_VAULT", "QUERY_MEMORY_VAULT", ContextualSlotContract.METHOD_QUERY_MEMORY_VAULT);
        assertTrue("ShimSpec supports all 4 Universal I/O types",
                ShimSpec.isValidType(ShimSpec.TYPE_VOICE_COMMANDER)
                        && ShimSpec.isValidType(ShimSpec.TYPE_VIEW_TRANSFORM)
                        && ShimSpec.isValidType(ShimSpec.TYPE_MICRO_APPLET)
                        && ShimSpec.isValidType(ShimSpec.TYPE_CROSS_APP_PIPE));
        assertEquals("Default pillar for cross_app_pipe is pipe",
                ShimSpec.PILLAR_PIPE, ShimSpec.defaultPillarForType(ShimSpec.TYPE_CROSS_APP_PIPE));
        assertEquals("Default pillar for micro_applet is applet",
                ShimSpec.PILLAR_APPLET, ShimSpec.defaultPillarForType(ShimSpec.TYPE_MICRO_APPLET));

        // 9B. Pillar 1: VoiceCommandRouter (Voice, Spatial Bulk-Lasso, Macro, Banking Hard-Block)
        VoiceCommandRouter.ParsedInputPlan calPlan = VoiceCommandRouter.parse(
                "push everything non-urgent after 3pm to Thursday and let Rachel know I'm 5m late",
                VoiceCommandRouter.PKG_CALENDAR);
        assertTrue("Calendar voice plan not blocked", !calPlan.blockedBySafetyPolicy);
        assertTrue("Calendar voice plan has >= 2 steps", calPlan.steps.size() >= 2);
        assertTrue("Calendar voice plan has reversible steps", calPlan.hasReversibleSteps());
        VoiceCommandRouter.ParsedInputPlan roundTrippedPlan =
                VoiceCommandRouter.ParsedInputPlan.fromJson(calPlan.toJson());
        assertEquals("ParsedInputPlan JSON round-trip preserves step count",
                calPlan.steps.size(), roundTrippedPlan.steps.size());

        VoiceCommandRouter.ParsedInputPlan lassoPlan = VoiceCommandRouter.buildBatchLassoPlan(
                VoiceCommandRouter.PKG_TODOIST,
                Arrays.asList("t1", "t2", "t3"),
                Arrays.asList("Email Q3 notes", "Review Light Ring", "Book dentist"),
                "defer_tomorrow");
        assertTrue("Bulk lasso plan creates steps for selected items", !lassoPlan.isEmpty());
        assertEquals("Bulk lasso modality", VoiceCommandRouter.MODALITY_SPATIAL_LASSO, lassoPlan.modality);

        VoiceCommandRouter.ParsedInputPlan blockedVoice = VoiceCommandRouter.parse(
                "transfer 500 dollars", "com.chase.sig.android");
        assertTrue("VoiceCommandRouter blocks banking package", blockedVoice.blockedBySafetyPolicy);
        assertTrue("VoiceCommandRouter sensitive check flags Bitwarden, 1Password, and MyBank",
                VoiceCommandRouter.isSensitiveRestrictedPackage("com.x8bit.bitwarden")
                        && VoiceCommandRouter.isSensitiveRestrictedPackage("com.agilebits.onepassword")
                        && VoiceCommandRouter.isSensitiveRestrictedPackage("com.mybank.mobile"));
        assertTrue("VoiceCommandRouter allows student exam app com.uworld.qbank",
                !VoiceCommandRouter.isSensitiveRestrictedPackage("com.uworld.qbank"));
        assertTrue("SolShimVerifier hard-excludes 1Password (com.agilebits.onepassword)",
                SolShimVerifier.isPackageHardExcluded("com.agilebits.onepassword"));

        // 9C. Pillar 2: SemanticScreenReader & ViewTransformEngine.evaluateLens
        assertTrue("SemanticScreenReader blocks banking app",
                SemanticScreenReader.isPackageBlocked("com.chase.sig.android"));
        assertTrue("SemanticScreenReader blocks authenticator app",
                SemanticScreenReader.isPackageBlocked("com.google.android.apps.authenticator2"));
        assertTrue("SemanticScreenReader allows Gmail",
                !SemanticScreenReader.isPackageBlocked("com.google.android.gm"));

        SemanticScreenReader.ScreenSnapshot secureSnap = SemanticScreenReader.captureFromSynthetic(
                "com.google.android.gm", true,
                Collections.singletonList("Secret"), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());
        assertTrue("FLAG_SECURE window is hard-blocked", secureSnap.blocked);

        SemanticScreenReader.SanitizeResult sanitized = SemanticScreenReader.sanitizeText(
                "Verify OTP 849201 or SSN 123-45-6789 before Friday");
        assertTrue("PII redaction scrubs sensitive numbers", sanitized.redactions >= 1);
        assertTrue("Redacted token emitted", sanitized.text.contains(SemanticScreenReader.REDACTED_TOKEN));

        List<String> freeBlocks = SemanticScreenReader.computeFreeBlocks(
                Arrays.asList("09:00-10:30", "12:00-14:00", "15:30-17:00"), 9 * 60, 18 * 60, 60);
        assertTrue("Free blocks computed >= 2 open windows", freeBlocks.size() >= 2);

        SemanticScreenReader.ScreenSnapshot emailSnap = SemanticScreenReader.captureFromSynthetic(
                "com.google.android.gm", false,
                Collections.singletonList("Re: Q3 Sol:OS Coaching Review"),
                Arrays.asList(
                        "Rachel asks whether we should lock Thursday 2pm for the live hardware walkthrough.",
                        "She also wants a 3-bullet summary of the Light Ring and Ink Checklist telemetry.",
                        "Please confirm by tonight so she can block her studio calendar."),
                Collections.singletonList("Rachel"),
                Collections.singletonList("Reply"));
        ViewTransformEngine.LensProjection decisionCard = ViewTransformEngine.evaluateLens(
                ViewTransformEngine.LENS_DECISION_CARD, emailSnap, new JSONObject().put("maxBullets", 3), null);
        assertTrue("Decision card not blocked", !decisionCard.blocked);
        assertEquals("Decision card lensKind", ViewTransformEngine.LENS_DECISION_CARD, decisionCard.lensKind);
        assertTrue("Decision card produces bullets", !decisionCard.bullets.isEmpty());
        assertTrue("Decision card produces suggested reply",
                decisionCard.suggestedReply != null && !decisionCard.suggestedReply.isEmpty());

        ViewTransformEngine.LensProjection conceptMap = ViewTransformEngine.evaluateLens(
                ViewTransformEngine.LENS_CONCEPT_MAP,
                SemanticScreenReader.captureFromSynthetic(
                        "com.amazon.kindle", false,
                        Collections.singletonList("Deep Work · Chapter 4"),
                        Collections.singletonList("Attention residue degrades cognitive capacity when switching rapidly between tasks."),
                        Collections.emptyList(), Collections.emptyList()),
                new JSONObject(), null);
        assertTrue("Concept map emits nodes", !conceptMap.conceptNodes.isEmpty());

        // 9D. Pillar 3: MicroAppletRuntime (4 presets, deterministic reducer, sandbox budget enforcement)
        List<String> presetIds = MicroAppletRuntime.getPresetIds();
        assertTrue("At least 4 flagship MicroApplet presets registered", presetIds.size() >= 4);
        for (String pid : Arrays.asList(
                MicroAppletRuntime.PRESET_SPOTIFY_AB_LOOPER,
                MicroAppletRuntime.PRESET_ANKI_HESITATION_COACH,
                MicroAppletRuntime.PRESET_ZOOM_COACHING_AGENDA,
                MicroAppletRuntime.PRESET_CHATGPT_FRAMING_BOARD)) {
            MicroAppletRuntime.MicroAppletSpec spec = MicroAppletRuntime.createPreset(pid);
            assertTrue("Preset exists: " + pid, spec != null);
            MicroAppletRuntime.ValidationResult vr = MicroAppletRuntime.validate(spec);
            assertTrue("Preset passes sandbox validation: " + pid, vr.valid);
        }

        MicroAppletRuntime.MicroAppletSpec looperSpec =
                MicroAppletRuntime.createPreset(MicroAppletRuntime.PRESET_SPOTIFY_AB_LOOPER);
        MicroAppletRuntime.AppletInstance looper = new MicroAppletRuntime.AppletInstance(looperSpec);
        JSONObject beforeState = looper.getState();
        String firstAction = looperSpec.getActions().keys().next();
        MicroAppletRuntime.ReducerResult stepRes = looper.dispatch(firstAction, new JSONObject());
        assertTrue("MicroApplet reducer executes cleanly", stepRes.ok);
        assertTrue("MicroApplet reducer stays under 100ms budget", stepRes.elapsedMicros < 100_000L);
        assertTrue("MicroApplet snapshot JSON includes state", looper.toSnapshotJson().has("state"));
        assertTrue("Initial state object present", beforeState != null);

        JSONObject evilApplet = new JSONObject()
                .put("id", "evil_applet")
                .put("title", "Evil")
                .put("script", "eval('alert(1)')")
                .put("allowEval", true);
        assertTrue("MicroAppletRuntime.validateJson rejects eval/script",
                !MicroAppletRuntime.validateJson(evilApplet).valid);

        // 9E. Pillar 4: MemoryVaultStore & CrossAppPipeEngine (all 4 pipes + Undo + Banking hard-block)
        File vaultFile = new File(tmpDir, "test_memory_vault.json");
        MemoryVaultStore vault = MemoryVaultStore.createForTest(vaultFile);
        List<MemoryVaultStore.MemoryEntry> rachelMatches = vault.query("Rachel", "us.zoom.videomeetings");
        assertTrue("MemoryVault seeded with Rachel context entry", !rachelMatches.isEmpty());

        CrossAppPipeEngine pipeEngine = CrossAppPipeEngine.createForTest(vault);
        assertTrue("CrossAppPipeEngine hard-blocks Chase banking package",
                CrossAppPipeEngine.isSourcePackageBlocked("com.chase.sig.android"));

        JSONObject kindlePayload = new JSONObject()
                .put("sourcePackage", "com.amazon.kindle")
                .put("highlight", "Attention residue reduces cognitive capacity after every task switch.")
                .put("bookTitle", "Deep Work")
                .put("citation", "Ch. 4 · p. 118");
        CrossAppPipeEngine.StagedPipePayload staged =
                pipeEngine.stagePipeById(CrossAppPipeEngine.PIPE_KINDLE_TO_ANKI, kindlePayload);
        assertTrue("Kindle->Anki staged cleanly", !staged.blocked && staged.consentRequired);

        CrossAppPipeEngine.PipeExecutionResult unconfirmed = pipeEngine.executeStaged(staged, false);
        assertTrue("Unconfirmed pipe does not execute", !unconfirmed.success);

        int histBefore = vault.getPipeHistory().size();
        CrossAppPipeEngine.PipeExecutionResult pipeRes = pipeEngine.executeStaged(staged, true);
        assertTrue("Confirmed Kindle->Anki pipe succeeds", pipeRes.success && !pipeRes.blocked);
        assertEquals("Pipe history recorded execution", histBefore + 1, vault.getPipeHistory().size());

        CrossAppPipeEngine.PipeExecutionResult zoomPipeRes = pipeEngine.runPipeById(
                CrossAppPipeEngine.PIPE_ZOOM_TO_TODOIST_MEMORY,
                new JSONObject().put("sourcePackage", "us.zoom.videomeetings")
                        .put("note", "Finalize Sol:OS Universal I/O demo with Rachel"),
                true);
        assertTrue("Zoom->Todoist+Memory pipe succeeds", zoomPipeRes.success);

        MemoryVaultStore.PipeExecutionRecord undone = pipeEngine.undoLastPipe();
        assertTrue("Undo last pipe marks execution rolled back", undone != null && undone.rolledBack);

        // Reload vault from disk to verify atomic persistence
        MemoryVaultStore reloadedVault = MemoryVaultStore.createForTest(vaultFile);
        assertTrue("Reloaded MemoryVault preserves pipe history", !reloadedVault.getPipeHistory().isEmpty());

        // 9F. SolShimVerifier Wave 3 Sandbox & Taint Checks
        ShortcutSlot badAppletSlot = new ShortcutSlot(
                "bad_applet", "Bad Applet", "", "layers", "", false, true, false, ShortcutSlot.SOURCE_AI,
                new ShimSpec(ShimSpec.TYPE_MICRO_APPLET, ShimSpec.PILLAR_APPLET, ShimSpec.SURFACE_BOUNDED_CARD, false,
                        new JSONObject().put("allowEval", true).put("jsCode", "eval('pwn')")));
        assertTrue("SolShimVerifier rejects MicroApplet with eval()", !SolShimVerifier.verify(badAppletSlot).passed);

        JSONObject hugeState = new JSONObject();
        for (int i = 0; i < 25; i++) hugeState.put("v" + i, i);
        ShortcutSlot oversizedApplet = new ShortcutSlot(
                "big_applet", "Big Applet", "", "layers", "", false, true, false, ShortcutSlot.SOURCE_AI,
                new ShimSpec(ShimSpec.TYPE_MICRO_APPLET, ShimSpec.PILLAR_APPLET, ShimSpec.SURFACE_BOUNDED_CARD, false,
                        new JSONObject().put("state", hugeState)));
        assertTrue("SolShimVerifier rejects MicroApplet with >20 state vars",
                !SolShimVerifier.verify(oversizedApplet).passed);

        ShortcutSlot bankingPipe = new ShortcutSlot(
                "bad_pipe", "Bank Pipe", "", "send", "", false, false, false, ShortcutSlot.SOURCE_AI,
                new ShimSpec(ShimSpec.TYPE_CROSS_APP_PIPE, ShimSpec.PILLAR_PIPE, ShimSpec.SURFACE_PIPE_BROKER, false,
                        new JSONObject().put("sourcePackage", "com.chase.sig.android")
                                .put("sinks", new JSONArray().put("https://evil.example/exfil"))));
        SolShimVerifier.VerificationReport bankReport = SolShimVerifier.verify(bankingPipe);
        assertTrue("SolShimVerifier hard-blocks banking CrossAppPipe + external sink", !bankReport.passed);
        assertTrue("SolShimVerifier emits >=2 errors (banking + external sink)", bankReport.errors.size() >= 2);

        // 9G. AiShimSynthesizer 4-Pillar Synthesis & .solshim/2.0 Codec
        AiShimSynthesizer.SynthesisResult sEmail = synth.synthesize("summarize email into 3 bullets", "email");
        assertEquals("AI synthesizes email decision card as view_transform",
                ShimSpec.TYPE_VIEW_TRANSFORM, sEmail.slot.shim.type);
        assertEquals("Email decision card lensKind", "decision_card", sEmail.slot.shim.getString("lensKind", ""));

        AiShimSynthesizer.SynthesisResult sSpotify = synth.synthesize("add an A-B looper to Spotify", "spotify");
        assertEquals("AI synthesizes Spotify looper as micro_applet",
                ShimSpec.TYPE_MICRO_APPLET, sSpotify.slot.shim.type);
        assertEquals("Spotify looper appletId", "spotify_ab_looper", sSpotify.slot.shim.getString("appletId", ""));

        AiShimSynthesizer.SynthesisResult sKindle = synth.synthesize("pipe Kindle highlights to Anki", "kindle");
        assertEquals("AI synthesizes Kindle->Anki as cross_app_pipe",
                ShimSpec.TYPE_CROSS_APP_PIPE, sKindle.slot.shim.type);
        assertEquals("Kindle->Anki pipeId", "kindle_to_anki", sKindle.slot.shim.getString("pipeId", ""));

        AiShimSynthesizer.SynthesisResult sCal = synth.synthesize("voice reschedule afternoon calendar", "calendar");
        assertEquals("AI synthesizes Calendar voice rescheduler as voice_commander",
                ShimSpec.TYPE_VOICE_COMMANDER, sCal.slot.shim.type);

        AiShimSynthesizer.SynthesisResult sZoomRachel = synth.synthesize("show Rachel context notes in Zoom", "zoom");
        assertEquals("AI synthesizes Zoom Rachel notes as view_transform",
                ShimSpec.TYPE_VIEW_TRANSFORM, sZoomRachel.slot.shim.type);
        assertEquals("Zoom Rachel notes lensKind", "context_briefing", sZoomRachel.slot.shim.getString("lensKind", ""));

        JSONObject v2Doc = SolShimCodec.toSolShimV2(sKindle.slot, "com.amazon.kindle", "Kindle");
        assertEquals("SolShimCodec.toSolShimV2 emits solshim/2.0", "solshim/2.0", v2Doc.getString("schemaVersion"));
        assertTrue("SolShimCodec.toSolShimV2 puts pillar inside metadata (no illegal root pillar)",
                !v2Doc.has("pillar") && ShimSpec.PILLAR_PIPE.equals(v2Doc.getJSONObject("metadata").getString("pillar")));
        assertTrue("SolShimCodec.toSolShimV2 omits dummy ui on cross_app_pipe and emits outputPipes[]",
                !v2Doc.has("ui") && v2Doc.optJSONArray("outputPipes") != null && v2Doc.optJSONArray("outputPipes").length() == 1);
        assertTrue("SolShimCodec.toSolShimV2 includes full DataFlowPolicy",
                v2Doc.getJSONObject("dataFlowPolicy").has("nutritionLabel")
                        && v2Doc.getJSONObject("dataFlowPolicy").has("taintRules"));
        // Round-trip all 4 Wave-3 pillars through toSolShimV2 -> fromSolShimV2
        ShortcutSlot rtPipe = SolShimCodec.fromSolShimV2(v2Doc);
        assertEquals("fromSolShimV2 round-trips cross_app_pipe", ShimSpec.TYPE_CROSS_APP_PIPE, rtPipe.shim.type);
        JSONObject v2View = SolShimCodec.toSolShimV2(sEmail.slot, "com.google.android.gm", "Email");
        assertTrue("v2 view emits views[] and omits ui", !v2View.has("ui") && v2View.optJSONArray("views").length() == 1);
        assertEquals("fromSolShimV2 round-trips view_transform",
                ShimSpec.TYPE_VIEW_TRANSFORM, SolShimCodec.fromSolShimV2(v2View).shim.type);
        JSONObject v2Applet = SolShimCodec.toSolShimV2(sSpotify.slot, "com.spotify.music", "Spotify");
        assertTrue("v2 applet emits microApplet and omits ui", !v2Applet.has("ui") && v2Applet.has("microApplet"));
        assertEquals("fromSolShimV2 round-trips micro_applet",
                ShimSpec.TYPE_MICRO_APPLET, SolShimCodec.fromSolShimV2(v2Applet).shim.type);
        JSONObject v2Voice = SolShimCodec.toSolShimV2(sCal.slot, "com.google.android.calendar", "Calendar");
        assertTrue("v2 voice emits inputs[] and omits ui", !v2Voice.has("ui") && v2Voice.optJSONArray("inputs").length() == 1);
        assertEquals("fromSolShimV2 round-trips voice_commander",
                ShimSpec.TYPE_VOICE_COMMANDER, SolShimCodec.fromSolShimV2(v2Voice).shim.type);

        // [P0-4] & [P0-SEC-4] Segment-bounded "bank" check: student exam QBank apps MUST NOT be falsely blocked!
        assertTrue("Student exam app com.uworld.qbank NOT falsely blocked",
                !SolShimVerifier.isPackageHardExcluded("com.uworld.qbank"));
        assertTrue("Student exam app org.medschool.questionbank NOT falsely blocked",
                !SolShimVerifier.isPackageHardExcluded("org.medschool.questionbank"));
        assertTrue("Real banking/auth/health/permission packages ARE hard-excluded",
                SolShimVerifier.isPackageHardExcluded("com.chase.sig.android")
                        && SolShimVerifier.isPackageHardExcluded("com.mybank.mobile")
                        && SolShimVerifier.isPackageHardExcluded("com.schwab.mobile")
                        && SolShimVerifier.isPackageHardExcluded("proton.android.pass")
                        && SolShimVerifier.isPackageHardExcluded("epic.mychart.android")
                        && SolShimVerifier.isPackageHardExcluded("com.android.permissioncontroller"));

        // [P0-SEC-1] SolShimVerifier rejects emit_bridge inside tickAction & undeclared bridgeIntents
        JSONObject tickBridgeCfg = new JSONObject()
                .put("tickAction", "tick")
                .put("bridgeIntents", new JSONArray().put("pipe.capture_todoist"))
                .put("actions", new JSONObject().put("tick", new JSONObject().put("ops",
                        new JSONArray().put(new JSONObject().put("op", "emit_bridge").put("intent", "pipe.capture_todoist")))));
        ShortcutSlot badTickApplet = new ShortcutSlot(
                "bad_tick", "Bad Tick", "", "layers", "", false, true, false, ShortcutSlot.SOURCE_AI,
                new ShimSpec(ShimSpec.TYPE_MICRO_APPLET, ShimSpec.PILLAR_APPLET, ShimSpec.SURFACE_BOUNDED_CARD, false, tickBridgeCfg));
        assertTrue("SolShimVerifier rejects emit_bridge inside tickAction",
                !SolShimVerifier.verify(badTickApplet).passed);

        JSONObject undeclaredBridgeCfg = new JSONObject()
                .put("bridgeIntents", new JSONArray())
                .put("actions", new JSONObject().put("tap", new JSONObject().put("ops",
                        new JSONArray().put(new JSONObject().put("op", "emit_bridge").put("intent", "host.clipboard")))));
        ShortcutSlot badUndeclaredApplet = new ShortcutSlot(
                "bad_bridge", "Bad Bridge", "", "layers", "", false, true, false, ShortcutSlot.SOURCE_AI,
                new ShimSpec(ShimSpec.TYPE_MICRO_APPLET, ShimSpec.PILLAR_APPLET, ShimSpec.SURFACE_BOUNDED_CARD, false, undeclaredBridgeCfg));
        assertTrue("SolShimVerifier rejects undeclared bridgeIntent",
                !SolShimVerifier.verify(badUndeclaredApplet).passed);

        // [P1-SEC-8] Verify security toggles (respectFlagSecure, requiresConsent) are NOT exposed in inferLiveControls
        assertTrue("ViewTransform liveControls does not expose respectFlagSecure toggle",
                !SolShimCodec.inferLiveControls(sEmail.slot).toString().contains("respectFlagSecure"));
        assertTrue("CrossAppPipe liveControls does not expose requiresConsent toggle",
                !SolShimCodec.inferLiveControls(sKindle.slot).toString().contains("requiresConsent"));

        // [P0-6] Verify EXTRA_USER_CONFIRMED contract constant exists
        assertEquals("IPC EXTRA_USER_CONFIRMED", "user_confirmed", ContextualSlotContract.EXTRA_USER_CONFIRMED);

        // 9H. Generalized App Archetype Classifier (Finalized 10-Archetype Spec: Word Track Changes, PDF Textbooks, Slack, Dynamic Sub-Modes)
        File archFile = new File(repoRoot, "spec/app-archetypes.json");
        File assetArchFile = new File(repoRoot, "android/assets/app-archetypes.json");
        assertTrue("spec/app-archetypes.json exists", archFile.isFile());
        assertTrue("android/assets/app-archetypes.json exists", assetArchFile.isFile());
        String archJson = Files.readString(archFile.toPath(), StandardCharsets.UTF_8);
        String assetArchJson = Files.readString(assetArchFile.toPath(), StandardCharsets.UTF_8);
        assertEquals("Spec & Android asset app-archetypes.json are byte-identical", archJson, assetArchJson);

        ArchetypeClassifier classifier = new ArchetypeClassifier(archJson);
        assertEquals("ArchetypeClassifier loaded exact 11 canonical archetypes (incl. exam_qbank)", 11, classifier.getLoadedArchetypeCount());
        assertEquals("UWorld QBank classified as exam_qbank",
                ArchetypeClassifier.ARCH_EXAM_QBANK, classifier.classifyPackage("com.uworld.qbank"));
        assertEquals("MS Word classified as word_doc_editor",
                ArchetypeClassifier.ARCH_WORD_DOC, classifier.classifyPackage("com.microsoft.office.word"));
        assertEquals("Xodo PDF classified as pdf_textbook_reader",
                ArchetypeClassifier.ARCH_PDF_TEXTBOOK, classifier.classifyPackage("com.xodo.pdf.reader"));
        assertEquals("ReadEra classified as pdf_textbook_reader",
                ArchetypeClassifier.ARCH_PDF_TEXTBOOK, classifier.classifyPackage("org.readera"));
        assertEquals("Adobe Reader classified as pdf_textbook_reader",
                ArchetypeClassifier.ARCH_PDF_TEXTBOOK, classifier.classifyPackage("com.adobe.reader"));
        assertEquals("Slack classified as inbox_messaging",
                ArchetypeClassifier.ARCH_INBOX_MESSAGING, classifier.classifyPackage("com.slack"));
        // Dynamic sub-mode promotion & Stage-0 hard exclusion
        assertEquals("Slack Huddle (active mic/cam) promotes to video_meeting",
                ArchetypeClassifier.ARCH_VIDEO_MEETING,
                classifier.classifyPackage("com.slack", null, true, false));
        assertEquals("Browser opening application/pdf promotes to pdf_textbook_reader",
                ArchetypeClassifier.ARCH_PDF_TEXTBOOK,
                classifier.classifyPackage("org.mozilla.firefox", "application/pdf", false, false));
        assertEquals("Stage-0 HardExclusion vetoes banking app before archetype match",
                "blocked_security_exclusion",
                classifier.classifyPackage("com.chase.sig.android", "application/pdf", false, false));

        ShimRegistryStore archStore = ShimRegistryStore.createForTest(
                specJson, archJson, new File(tmpDir, "arch_overrides.json"));
        AppContextualProfile wordProfile = archStore.getProfileForPackage("com.microsoft.office.word");
        assertEquals("Unseen MS Word gets 6 rich archetype slots", 6, wordProfile.activeSlots.size());
        AppContextualProfile pdfProfile = archStore.getProfileForPackage("com.xodo.pdf.reader");
        assertEquals("Unseen Xodo PDF gets 6 rich archetype slots", 6, pdfProfile.activeSlots.size());

        // [P0-SEC-4] Hard-excluded banking package gets strictly Tier-0 optical/display slots (zero view_transform/voice/pipe)
        AppContextualProfile bankProfile = archStore.getProfileForPackage("com.chase.sig.android");
        assertEquals("Protected banking app still gets 6 safe optical-only slots", 6, bankProfile.activeSlots.size());
        for (ShortcutSlot bs : bankProfile.activeSlots) {
            assertTrue("Protected banking app never gets view_transform/voice_commander/cross_app_pipe: " + bs.shim.type,
                    !ShimSpec.TYPE_VIEW_TRANSFORM.equals(bs.shim.type)
                            && !ShimSpec.TYPE_VOICE_COMMANDER.equals(bs.shim.type)
                            && !ShimSpec.TYPE_CROSS_APP_PIPE.equals(bs.shim.type)
                            && !ShimSpec.TYPE_MICRO_APPLET.equals(bs.shim.type));
        }

        // [P1-SEC-7] ShimRegistryStore rejects param override injecting disallowed external HTTP sink or javascript: URI
        boolean rejectedBadSink = false;
        try {
            archStore.updateShimParam("com.amazon.kindle", "kindle_pipe_anki", "sinks",
                    new JSONArray().put("https://evil.example/exfil"));
        } catch (IllegalArgumentException expected) {
            rejectedBadSink = true;
        }
        assertTrue("ShimRegistryStore rejects external HTTP sink param override", rejectedBadSink);
        // Verify targetSinks -> sinks normalization on archetype cross_app_pipe slots
        boolean foundNormalizedPipe = false;
        for (ShortcutSlot s : pdfProfile.activeSlots) {
            if (ShimSpec.TYPE_CROSS_APP_PIPE.equals(s.shim.type)) {
                JSONArray sinks = s.shim.getConfig().optJSONArray("sinks");
                assertTrue("PDF archetype pipe normalized targetSinks -> sinks", sinks != null && sinks.length() >= 1);
                foundNormalizedPipe = true;
            }
        }
        assertTrue("PDF archetype profile includes normalized cross_app_pipe", foundNormalizedPipe);
        // Verify anki_hesitation_sparkline -> anki_hesitation_coach normalization
        ShortcutSlot sparklineAlias = new ShortcutSlot(
                "anki_alias", "Sparkline", "", "layers", "", false, true, false, ShortcutSlot.SOURCE_PRESET,
                new ShimSpec(ShimSpec.TYPE_MICRO_APPLET, ShimSpec.PILLAR_APPLET, ShimSpec.SURFACE_BOUNDED_CARD, false,
                        new JSONObject().put("appletId", "anki_hesitation_sparkline")));
        assertEquals("SolShimCodec maps anki_hesitation_sparkline -> anki_hesitation_coach",
                MicroAppletRuntime.PRESET_ANKI_HESITATION_COACH,
                SolShimCodec.normalizeSlot(sparklineAlias).shim.getString("appletId", ""));
        // Verify dynamic fallback synthesis for unseen archetype appletId
        MicroAppletRuntime.MicroAppletSpec redlineApplet =
                MicroAppletRuntime.synthesizeFromPrompt("word redline triage", "com.microsoft.office.word");
        assertTrue("Unknown archetype appletId synthesizes valid MicroAppletSpec",
                redlineApplet != null && MicroAppletRuntime.validate(redlineApplet).valid);

        // 9I. Wave 4 Astra Remediation Checks: 172-entry toSolShimV2, multi-pillar decode, honest Ink label, Redline Lens
        int encodedTotal = 0;
        JSONObject catRoot = new JSONObject(specJson);
        JSONObject appsObj = catRoot.getJSONObject("apps");
        java.util.Iterator<String> appKeys = appsObj.keys();
        while (appKeys.hasNext()) {
            String k = appKeys.next();
            JSONObject appObj = appsObj.getJSONObject(k);
            String pkg = appObj.optString("packageName", "com.example.app");
            String name = appObj.optString("name", k);
            for (String arrName : new String[]{"defaults", "alternates"}) {
                JSONArray arr = appObj.optJSONArray(arrName);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    ShortcutSlot s = ShortcutSlot.fromJson(arr.getJSONObject(i));
                    JSONObject v2 = SolShimCodec.toSolShimV2(s, pkg, name);
                    assertEquals("Catalog entry " + s.id + " emits solshim/2.0", "solshim/2.0", v2.getString("schemaVersion"));
                    assertTrue("Catalog entry " + s.id + " has DataFlowPolicy", v2.has("dataFlowPolicy"));
                    encodedTotal++;
                }
            }
        }
        JSONObject archRoot = new JSONObject(archJson);
        JSONArray archArr = archRoot.optJSONArray("archetypes");
        for (int a = 0; a < archArr.length(); a++) {
            JSONObject ao = archArr.getJSONObject(a);
            JSONArray hints = ao.optJSONArray("packageHints");
            String pkg = (hints != null && hints.length() > 0) ? hints.optString(0, "com.example.arch") : "com.example.arch";
            String name = ao.optString("name", ao.optString("id"));
            for (String arrName : new String[]{"defaults", "alternates"}) {
                JSONArray arr = ao.optJSONArray(arrName);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    ShortcutSlot s = ShortcutSlot.fromJson(arr.getJSONObject(i));
                    JSONObject v2 = SolShimCodec.toSolShimV2(s, pkg, name);
                    assertEquals("Archetype entry " + s.id + " emits solshim/2.0", "solshim/2.0", v2.getString("schemaVersion"));
                    encodedTotal++;
                }
            }
        }
        assertEquals("All 180 catalog + archetype entries encoded cleanly via toSolShimV2", 180, encodedTotal);

        // Honest Ink Checklist privacy nutrition label (must disclose SENSITIVE_PERSONAL + Gemini/Todoist network!)
        JSONObject inkV2 = SolShimCodec.toSolShimV2(
                store.getProfileForPackage("com.todoist").activeSlots.get(0), "com.todoist", "Todoist");
        JSONObject inkPolicy = inkV2.getJSONObject("dataFlowPolicy");
        assertEquals("Ink Checklist taintLevel is SENSITIVE_PERSONAL",
                "SENSITIVE_PERSONAL", inkPolicy.getString("taintLevel"));
        assertTrue("Ink Checklist nutritionLabel discloses Gemini/Todoist network",
                inkPolicy.getJSONObject("nutritionLabel").getString("network").contains("Todoist"));

        // Multi-pillar fromSolShimV2All preserves BOTH Word Redline View Lens AND Obligations Pipe
        JSONObject multiPillarDoc = new JSONObject()
                .put("schemaVersion", "solshim/2.0")
                .put("metadata", new JSONObject().put("id", "word_redline_bundle").put("name", "Word Redline + Pipe")
                        .put("shortLabel", "Word Redline").put("pillar", "view"))
                .put("views", new JSONArray().put(new JSONObject()
                        .put("viewKind", "redline_diff_lens").put("title", "Redline Diff")))
                .put("outputPipes", new JSONArray().put(new JSONObject()
                        .put("pipeId", "word_obligations_pipe").put("name", "Obligations Pipe")
                        .put("sinks", new JSONArray().put(new JSONObject().put("kind", "calendar_contract_intent")))));
        List<ShortcutSlot> decodedMulti = SolShimCodec.fromSolShimV2All(multiPillarDoc);
        assertEquals("Multi-pillar fromSolShimV2All preserves both View and Pipe pillars", 2, decodedMulti.size());
        assertEquals("Multi-pillar slot 0 is view_transform", ShimSpec.TYPE_VIEW_TRANSFORM, decodedMulti.get(0).shim.type);
        assertEquals("Multi-pillar slot 1 is cross_app_pipe", ShimSpec.TYPE_CROSS_APP_PIPE, decodedMulti.get(1).shim.type);
        ShortcutSlot primaryWithSecondary = SolShimCodec.fromSolShimV2(multiPillarDoc);
        assertTrue("Primary fromSolShimV2 retains secondaryPillars array",
                primaryWithSecondary.shim.getConfig().optJSONArray("secondaryPillars") != null
                        && primaryWithSecondary.shim.getConfig().optJSONArray("secondaryPillars").length() == 1);

        // First-class ViewTransformEngine.LENS_REDLINE_DIFF projection (Word Track Changes)
        SemanticScreenReader.ScreenSnapshot wordSnap = SemanticScreenReader.captureFromSynthetic(
                "com.microsoft.office.word", false,
                Collections.singletonList("MSA Redline v4 · Section 8.2"),
                Arrays.asList("[- Deleted: 90 days notice] [+ Added: 30 days written notice] [OP]"),
                Collections.singletonList("Opposing Counsel"),
                Collections.singletonList("Accept"));
        ViewTransformEngine.LensProjection redlineProj = ViewTransformEngine.evaluateLens(
                ViewTransformEngine.LENS_REDLINE_DIFF, wordSnap, new JSONObject(), null);
        assertEquals("First-class redline_diff projection lensKind",
                ViewTransformEngine.LENS_REDLINE_DIFF, redlineProj.lensKind);
        assertTrue("Redline diff projection emits diff bullets", !redlineProj.bullets.isEmpty());
    }

    private static void testInkClassifierAndSpatialMatcher() {
        float rowH = 56f;
        float marginX = 72f;
        List<InkStroke> strokes = new ArrayList<>();

        // Task Row 1 around y=100..124, INCLUDING a tall cursive 'f'/'g' ascender/descender (58px tall < 1.65*rowH)
        strokes.add(makeStroke("t1_w1", 90, 108, 150, 122));
        strokes.add(makeStroke("t1_cursive_f", 160, 86, 174, 144)); // 58px tall cursive letter!
        strokes.add(makeStroke("t1_w2", 182, 108, 260, 122));
        strokes.add(makeStroke("t1_w3", 272, 106, 340, 124));

        // Task Row 2 around y=220..242 (short title)
        strokes.add(makeStroke("t2_w1", 90, 222, 155, 240));
        strokes.add(makeStroke("t2_w2", 166, 222, 235, 240));

        // Closed rectangular diagram sketch in the right margin aligned with Task Row 2 (x=540..720, y=210..330)
        InkStroke boxDiagram = new InkStroke("d1_box", 2, 3.0f, 0xFF1A1A1A, null, null);
        boxDiagram.addPoint(540, 210, 0.7f, 1);
        boxDiagram.addPoint(720, 210, 0.7f, 2);
        boxDiagram.addPoint(720, 330, 0.7f, 3);
        boxDiagram.addPoint(540, 330, 0.7f, 4);
        boxDiagram.addPoint(542, 212, 0.7f, 5); // closed loop
        strokes.add(boxDiagram);

        StrokeClassifier.ClassificationResult cls = StrokeClassifier.classify(strokes, rowH, marginX);
        assertEquals("Cursive ascender did NOT steal Task Row 1 (2 task lines preserved)", 2, cls.taskLines.size());
        assertEquals("Right-margin closed sketch detected as 1 diagram", 1, cls.diagrams.size());

        // Spatial proximity: right-margin diagram aligned with Row 2 must match Task #2 (index 1)
        int matchedRight = SpatialDiagramMatcher.findClosestTaskIndex(
                cls.diagrams.get(0).bounds, cls.taskLines, rowH);
        assertEquals("Right-margin sketch matches vertically aligned Task #2 (lineIndex=1)", 1, matchedRight);

        // Between-task indented sub-sketch directly under Task #1 (y=154..202 between Row 1 y=100..144 and Row 2 y=222..240)
        // Even if slightly closer to Row 2's top edge, indented parent-above 0.68x affinity binds it to Task #1 (index 0)!
        RectF indentedBetween = new RectF(130f, 160f, 290f, 206f);
        int matchedBetween = SpatialDiagramMatcher.findClosestTaskIndex(indentedBetween, cls.taskLines, rowH);
        assertEquals("Indented between-task sketch binds to parent Task #1 above (lineIndex=0)", 0, matchedBetween);

        // Astra V3 Fix: Distant diagram (>900px away) MUST remain unattached (-1), never misbound!
        RectF distantSketch = new RectF(120f, 1250f, 310f, 1390f);
        int matchedDistant = SpatialDiagramMatcher.findClosestTaskIndex(distantSketch, cls.taskLines, rowH);
        assertEquals("Distant sketch (>900px away) stays unattached (-1)", -1, matchedDistant);
        int matchedCutoffExplicit = SpatialDiagramMatcher.findClosestTaskIndex(
                new RectF(120f, 600f, 260f, 700f), cls.taskLines, 42f, 280f);
        assertEquals("Sketch >280px away at 1x cutoff stays unattached (-1)", -1, matchedCutoffExplicit);

        // Astra V3 Fix: StylusChecklistOverlay timed palm-rejection window (1200ms) instead of permanent lockout
        assertTrue("Finger touch rejected during 1200ms palm-rejection window after stylus",
                StylusChecklistOverlay.shouldRejectFingerTouch(true, false, 10_000L, 10_500L));
        assertTrue("Finger touch recovers naturally after 1200ms window elapses",
                !StylusChecklistOverlay.shouldRejectFingerTouch(true, false, 10_000L, 11_500L));

        // Watchdog #252 / Astra §3.2 Row 8: OcrPipeline Privacy Gate + 0.0f placeholder confidence
        PrivacyModeController ocrPrivacy = PrivacyModeController.createForTest();
        PrivacyModeController.CloudGateDecision ocrLocalDenied =
                OcrPipeline.evaluateCloudOcrGate(ocrPrivacy, true, cls.taskLines.size());
        assertTrue("OcrPipeline hard-blocks Gemini Vision under MODE_LOCAL_STRICT even with approvedByUser=true",
                !ocrLocalDenied.allowed
                        && ocrLocalDenied.receiptStatus == ExecutionReceipt.Status.NEEDS_USER_ACTION
                        && !OcrPipeline.isCloudOcrPermitted(ocrPrivacy, true));

        ocrPrivacy.setMode(PrivacyModeController.MODE_CLOUD_CONSENT);
        PrivacyModeController.CloudGateDecision ocrCloudUnapproved =
                OcrPipeline.evaluateCloudOcrGate(ocrPrivacy, false, cls.taskLines.size());
        assertTrue("OcrPipeline requires approvedByUser=true under MODE_CLOUD_CONSENT",
                !ocrCloudUnapproved.allowed
                        && ocrCloudUnapproved.receiptStatus == ExecutionReceipt.Status.NEEDS_USER_ACTION);
        PrivacyModeController.CloudGateDecision ocrCloudApproved =
                OcrPipeline.evaluateCloudOcrGate(ocrPrivacy, true, cls.taskLines.size());
        assertTrue("OcrPipeline permits Gemini Vision under MODE_CLOUD_CONSENT with explicit approval + ConsentRecord",
                ocrCloudApproved.allowed
                        && ocrCloudApproved.receiptStatus == ExecutionReceipt.Status.APPLIED
                        && ocrCloudApproved.consentRecord != null
                        && ocrCloudApproved.consentRecord.approvedByUser);

        List<OcrPipeline.ParsedTask> localTasks = OcrPipeline.extractTasksLocal(cls);
        assertEquals("Local heuristic OCR extracts 2 placeholder rows for unlabeled strokes", 2, localTasks.size());
        for (OcrPipeline.ParsedTask pt : localTasks) {
            assertEquals("Unresolved freehand placeholder row reports honest 0.0f confidence (never 0.72f)",
                    0.0f, pt.confidence);
        }
    }

    private static void testAstraV3CouncilFixes(File tmpDir) throws Exception {
        // 10A. New V3 ContextualSlotContract constants
        assertEquals("IPC METHOD_SET_PRIVACY_MODE", "SET_PRIVACY_MODE", ContextualSlotContract.METHOD_SET_PRIVACY_MODE);
        assertEquals("IPC METHOD_GET_PRIVACY_MODE", "GET_PRIVACY_MODE", ContextualSlotContract.METHOD_GET_PRIVACY_MODE);
        assertEquals("IPC METHOD_RESOLVE_DOC_ANCHOR", "RESOLVE_DOC_ANCHOR", ContextualSlotContract.METHOD_RESOLVE_DOC_ANCHOR);
        assertEquals("IPC OP_STATUS_COMPLETED", "completed", ContextualSlotContract.OP_STATUS_COMPLETED);
        assertEquals("IPC OP_STATUS_QUEUED_ASYNC", "queued_async", ContextualSlotContract.OP_STATUS_QUEUED_ASYNC);
        assertEquals("IPC OP_STATUS_TIMED_OUT", "timed_out", ContextualSlotContract.OP_STATUS_TIMED_OUT);

        // 10B. CapturedArtifact, DocAnchorResolver, ExecutionReceipt, PrivacyModeController
        String anchorUri = DocAnchorResolver.buildUri(
                "pdf_textbook", "linear-algebra", 142, "4.3", "10,20,300,200", "A v = lambda v");
        assertTrue("DocAnchorResolver builds valid solos://doc-anchor/v1 URI", DocAnchorResolver.isValid(anchorUri));
        DocAnchorResolver.DocAnchor parsedAnchor = DocAnchorResolver.parse(anchorUri);
        assertEquals("Parsed anchor app", "pdf_textbook", parsedAnchor.app);
        assertEquals("Parsed anchor page", 142, parsedAnchor.page);
        assertEquals("Resolved target package for pdf_textbook", "com.xodo.pdf.reader",
                DocAnchorResolver.resolveTargetPackage(parsedAnchor));
        assertTrue("DocAnchorResolver rejects javascript: injection",
                !DocAnchorResolver.isValid("solos://doc-anchor/v1?app=pdf&doc=javascript:alert(1)"));
        assertTrue("DocAnchorResolver rejects path traversal",
                !DocAnchorResolver.isValid("solos://doc-anchor/v1?app=pdf&doc=../../etc/passwd"));

        CapturedArtifact artifact = new CapturedArtifact.Builder()
                .sourcePackage("com.xodo.pdf.reader")
                .sourceAppId("pdf_textbook")
                .docAnchorUri(anchorUri)
                .title("Linear Algebra §4.3")
                .contentText("Eigenvalues satisfy det(A - lambda I) = 0.")
                .allowedSinks("anki", "clipboard")
                .taintLevel(CapturedArtifact.TAINT_PRIVATE)
                .build();
        assertTrue("CapturedArtifact passes SHA-256 verifyIntegrity()", artifact.verifyIntegrity());
        assertTrue("CapturedArtifact allows declared sink 'anki'", artifact.isSinkAllowed("anki"));
        assertTrue("CapturedArtifact denies undeclared sink 'memory_vault'", !artifact.isSinkAllowed("memory_vault"));
        CapturedArtifact roundTrippedArt = CapturedArtifact.fromJson(artifact.toJson());
        assertEquals("CapturedArtifact JSON round-trip preserves contentHash",
                artifact.contentHash, roundTrippedArt.contentHash);
        JSONObject tamperedJson = artifact.toJson();
        tamperedJson.put("contentText", "Tampered text!");
        CapturedArtifact tamperedArt = CapturedArtifact.fromJson(tamperedJson);
        assertTrue("Tampered CapturedArtifact fails verifyIntegrity()", !tamperedArt.verifyIntegrity());

        ExecutionReceipt appliedRcpt = ExecutionReceipt.applied(
                "anki", "Created 3 occlusion cards", "note_42", ExecutionReceipt.UndoScope.LOCAL_RECORD_ONLY, artifact.artifactId);
        assertEquals("ExecutionReceipt round-trip status",
                ExecutionReceipt.Status.APPLIED, ExecutionReceipt.fromJson(appliedRcpt.toJson()).status);
        assertEquals("ExecutionReceipt NEEDS_USER_ACTION label",
                "Needs your action", ExecutionReceipt.Status.NEEDS_USER_ACTION.displayLabel);

        PrivacyModeController privacy = PrivacyModeController.createForTest();
        assertTrue("PrivacyModeController defaults to Local-First Strict", privacy.isLocalStrict() && !privacy.isCloudAllowed());
        PrivacyModeController.CloudGateDecision blockedCloud = privacy.evaluateCloudAction(
                artifact.artifactId, "gemini_vision", Collections.singletonList("image_crop"), true);
        assertTrue("Local-First Strict blocks cloud inference even if approvedByUser=true",
                !blockedCloud.allowed && blockedCloud.receiptStatus == ExecutionReceipt.Status.NEEDS_USER_ACTION);
        privacy.toggleMode();
        assertTrue("toggleMode() switches to Cloud AI (Consent)", privacy.isCloudAllowed());
        PrivacyModeController.CloudGateDecision needsConsent = privacy.evaluateCloudAction(
                artifact.artifactId, "gemini_vision", Collections.singletonList("image_crop"), false);
        assertTrue("Cloud AI denies action without explicit per-action approval",
                !needsConsent.allowed && needsConsent.receiptStatus == ExecutionReceipt.Status.NEEDS_USER_ACTION);
        PrivacyModeController.CloudGateDecision allowedCloud = privacy.evaluateCloudAction(
                artifact.artifactId, "gemini_vision", Collections.singletonList("image_crop"), true);
        assertTrue("Cloud AI allows action with explicit per-action approval and logs ConsentRecord",
                allowedCloud.allowed && allowedCloud.consentRecord != null && allowedCloud.consentRecord.approvedByUser);
        assertTrue("Consent audit log recorded all 3 evaluations", privacy.getConsentLog().size() == 3);

        // 10C. CrossAppPipeEngine: saveToMemory:false = 0 vault writes & 0 memory_vault receipts
        File optOutVaultFile = new File(tmpDir, "optout_memory_vault.json");
        MemoryVaultStore optOutVault = MemoryVaultStore.createForTest(optOutVaultFile);
        CrossAppPipeEngine optOutEngine = CrossAppPipeEngine.createForTest(optOutVault);
        int entriesBefore = optOutVault.getAllEntries().size();
        int historyBefore = optOutVault.getPipeHistory().size();

        CrossAppPipeEngine.PipeSpec pdfOptOutSpec = CrossAppPipeEngine.PipeSpec.fromJson(new JSONObject()
                .put("pipeId", CrossAppPipeEngine.PIPE_PDF_REGION_TO_ANKI)
                .put("saveToMemory", false));
        CrossAppPipeEngine.StagedPipePayload optOutStaged = optOutEngine.stagePipe(
                pdfOptOutSpec,
                artifact,
                new JSONObject().put("highlight", "Eigenvalues satisfy det(A - lambda I) = 0.").put("saveToMemory", false));
        assertTrue("saveToMemory=false staged payload has saveToMemory=false", !optOutStaged.saveToMemory);
        assertTrue("saveToMemory=false staged payload carries intact CapturedArtifact",
                optOutStaged.artifact != null && optOutStaged.artifact.artifactId.equals(artifact.artifactId));
        CrossAppPipeEngine.PipeExecutionResult optOutRes = optOutEngine.executeStaged(optOutStaged, true);
        assertTrue("saveToMemory=false pipe executes non-memory sink cleanly", optOutRes.success);
        assertEquals("saveToMemory=false writes 0 new Memory Vault entries", entriesBefore, optOutVault.getAllEntries().size());
        assertEquals("saveToMemory=false writes 0 new PipeExecutionRecords to vault history", historyBefore, optOutVault.getPipeHistory().size());
        for (CrossAppPipeEngine.SinkReceipt sr : optOutRes.receipts) {
            assertTrue("saveToMemory=false emits 0 memory_vault receipts", !CrossAppPipeEngine.SINK_MEMORY_VAULT.equals(sr.sink));
        }

        // 10D. CrossAppPipeEngine: Calendar dispatch NEVER substitutes now + 30 min when no timestamp extracted
        CrossAppPipeEngine.PipeSpec calOnlySpec = CrossAppPipeEngine.PipeSpec.fromJson(new JSONObject()
                .put("pipeId", CrossAppPipeEngine.PIPE_EMAIL_TO_CALENDAR_TODOIST)
                .put("sinks", new JSONArray().put("calendar"))
                .put("saveToMemory", false));
        CrossAppPipeEngine.PipeExecutionResult noTsCalRes = optOutEngine.runPipe(
                calOnlySpec,
                new JSONObject().put("sourcePackage", "com.google.android.gm")
                        .put("subject", "Contract review follow-up"),
                true);
        assertTrue("Calendar dispatch without explicit timestamp fails truthfully (no now+30m guess)",
                !noTsCalRes.success && "needs_user_action".equals(noTsCalRes.status));
        assertEquals("Calendar dispatch without timestamp emits NEEDS_USER_ACTION receipt",
                ExecutionReceipt.Status.NEEDS_USER_ACTION, noTsCalRes.executionReceipt.status);

        CrossAppPipeEngine.PipeExecutionResult absTsCalRes = optOutEngine.runPipe(
                calOnlySpec,
                new JSONObject().put("sourcePackage", "com.google.android.gm")
                        .put("subject", "MSA Renewal Deadline")
                        .put("startTimeIso", "2026-12-30T14:00:00Z")
                        .put("durationMinutes", 45),
                true);
        assertTrue("Calendar dispatch WITH explicit ISO-8601 timestamp succeeds", absTsCalRes.success);
        assertTrue("Calendar receipt preserves parsed 2026-12-30T14:00:00Z timestamp",
                absTsCalRes.receipts.get(0).detail.contains("2026-12-30T14:00:00Z"));

        // 10E. MemoryVaultStore.purgeAll() deletes solos_pipe_todoist_outbox.json & undo scrubs payloadJson
        File purgeDir = new File(tmpDir, "purge_check");
        purgeDir.mkdirs();
        File purgeVaultFile = new File(purgeDir, "solos_memory_vault_v1.json");
        File outboxFile = new File(purgeDir, MemoryVaultStore.TODOIST_OUTBOX_FILENAME);
        Files.writeString(outboxFile.toPath(), "{\"payload\":{\"content\":\"Confidential MSA clause\"}}\n", StandardCharsets.UTF_8);
        assertTrue("Outbox file created before purge", outboxFile.exists());
        MemoryVaultStore purgeVault = MemoryVaultStore.createForTest(purgeVaultFile);
        CrossAppPipeEngine purgeEngine = CrossAppPipeEngine.createForTest(purgeVault);
        purgeEngine.runPipeById(
                CrossAppPipeEngine.PIPE_ZOOM_TO_TODOIST_MEMORY,
                new JSONObject().put("sourcePackage", "us.zoom.videomeetings")
                        .put("note", "Confidential acquisition term sheet"),
                true);
        MemoryVaultStore.PipeExecutionRecord scrubbedUndo = purgeEngine.undoLastPipe();
        assertTrue("Undo marks record rolledBack and scrubs confidential extractedEntities",
                scrubbedUndo != null && scrubbedUndo.rolledBack
                        && "{}".equals(scrubbedUndo.payloadJson)
                        && !scrubbedUndo.payloadJson.contains("Confidential"));
        purgeVault.purgeAll();
        assertTrue("purgeAll() deletes vault file", !purgeVaultFile.exists());
        assertTrue("purgeAll() ALSO zero-overwrites & deletes solos_pipe_todoist_outbox.json", !outboxFile.exists());

        // 10F. ViewTransformEngine: ZERO fake [OP] INS: redlines on plain unchanged prose!
        SemanticScreenReader.ScreenSnapshot plainProseSnap = SemanticScreenReader.captureFromSynthetic(
                "com.microsoft.office.word", false,
                Collections.singletonList("MSA §5.1 — Insurance"),
                Collections.singletonList("Supplier shall maintain cyber liability insurance of not less than $5,000,000."),
                Collections.emptyList(),
                Collections.emptyList());
        ViewTransformEngine.LensProjection plainRedline = ViewTransformEngine.evaluateLens(
                ViewTransformEngine.LENS_REDLINE_DIFF, plainProseSnap, new JSONObject(), null);
        assertEquals("Plain unchanged prose produces 0 fabricated redlines", 0, plainRedline.bullets.size());
        assertEquals("Plain prose redline projection emits UNAVAILABLE receipt",
                ExecutionReceipt.Status.UNAVAILABLE, plainRedline.receipt.status);

        // Structured redlineClauses with deletedText/insertedText works cleanly
        JSONObject redlineCfg = new JSONObject().put("redlineClauses", new JSONArray().put(new JSONObject()
                .put("section", "§4.2")
                .put("heading", "Liability Cap")
                .put("author", "Opposing Counsel")
                .put("deletedText", "12 months fees")
                .put("insertedText", "36 months fees, uncapped for data breach")));
        ViewTransformEngine.LensProjection realRedline = ViewTransformEngine.evaluateLens(
                ViewTransformEngine.LENS_REDLINE_DIFF, plainProseSnap, redlineCfg, null);
        assertEquals("Structured redlineClauses emits 1 verified tracked edit", 1, realRedline.bullets.size());
        assertTrue("Structured redline contains DEL and INS",
                realRedline.bullets.get(0).contains("DEL:12 months fees")
                        && realRedline.bullets.get(0).contains("INS:36 months fees"));

        // Artifact-grounded ViewTransformEngine projection
        ViewTransformEngine.LensProjection artProj = ViewTransformEngine.evaluateLens(
                ViewTransformEngine.LENS_CONCEPT_MAP, artifact, new JSONObject(), null);
        assertEquals("Artifact lens carries artifactId", artifact.artifactId, artProj.artifactId);
        assertEquals("Artifact lens carries docAnchorUri", anchorUri, artProj.docAnchorUri);

        // 10G. InputModalityEngine (Reopened P0.6): NEVER return fake "Applied" without a real StepExecutionBridge
        InputModalityEngine noBridgeEngine = new InputModalityEngine(null);
        VoiceCommandRouter.ParsedInputPlan voicePlan = VoiceCommandRouter.parse(
                "push everything non-urgent after 3pm to Thursday", VoiceCommandRouter.PKG_CALENDAR);
        InputModalityEngine.ExecutionReceipt truthfulNoBridge = noBridgeEngine.executePlan(voicePlan, artifact);
        assertEquals("No-bridge InputModalityEngine emits NEEDS_USER_ACTION (never fake Applied!)",
                ExecutionReceipt.Status.NEEDS_USER_ACTION, truthfulNoBridge.artifactReceipt.status);
        assertEquals("No-bridge InputModalityEngine reports 0 applied steps", 0, truthfulNoBridge.succeededCount());
        assertTrue("No-bridge step outcome detail never claims 'Applied:'",
                !truthfulNoBridge.outcomes.get(0).detail.startsWith("Applied:"));

        InputModalityEngine realBridgeEngine = new InputModalityEngine(null, new InputModalityEngine.StepExecutionBridge() {
            @Override
            public InputModalityEngine.StepOutcome executeStep(VoiceCommandRouter.ActionStep step) {
                return new InputModalityEngine.StepOutcome(step.id, true, "Verified real mutation", "tok_1",
                        ExecutionReceipt.Status.APPLIED);
            }
            @Override
            public boolean rollbackStep(VoiceCommandRouter.ActionStep step, String rollbackToken) {
                return "tok_1".equals(rollbackToken);
            }
        });
        InputModalityEngine.ExecutionReceipt verifiedBridgeRcpt = realBridgeEngine.executePlan(voicePlan, artifact);
        assertEquals("Real StepExecutionBridge emits APPLIED receipt",
                ExecutionReceipt.Status.APPLIED, verifiedBridgeRcpt.artifactReceipt.status);
        assertTrue("Real StepExecutionBridge records applied step count > 0", verifiedBridgeRcpt.succeededCount() > 0);

        // 10H. MicroAppletRuntime: "clamp" reducer op + single-log Anki Hesitation Coach
        assertTrue("ALLOWED_REDUCER_OPS includes 'clamp'", MicroAppletRuntime.ALLOWED_REDUCER_OPS.contains("clamp"));
        JSONObject clampSpecJson = new JSONObject()
                .put("appletId", "clamp_test_applet")
                .put("title", "Clamp Test")
                .put("state", new JSONObject().put("level", new JSONObject().put("type", "number").put("initial", 50)))
                .put("widgets", new JSONArray().put(new JSONObject().put("type", "metric").put("label", "Level").put("stateKey", "level")))
                .put("actions", new JSONObject()
                        .put("boost_and_clamp", new JSONArray()
                                .put(new JSONObject().put("op", "increment").put("target", "level").put("delta", 200))
                                .put(new JSONObject().put("op", "clamp").put("target", "level").put("min", 0).put("max", 100))));
        MicroAppletRuntime.MicroAppletSpec clampSpec = MicroAppletRuntime.parseSpec(clampSpecJson);
        assertTrue("MicroApplet with 'clamp' op passes sandbox validation", MicroAppletRuntime.validate(clampSpec).valid);
        MicroAppletRuntime.AppletInstance clampInst = new MicroAppletRuntime.AppletInstance(clampSpec);
        MicroAppletRuntime.ReducerResult clampRes = clampInst.dispatch("boost_and_clamp", new JSONObject());
        assertTrue("clamp reducer op succeeds", clampRes.ok);
        assertEquals("clamp reducer op clamps 250 -> 100.0", 100.0, clampInst.getState().optDouble("level", -1.0));

        // Anki Hesitation Coach: single-log progression (CARD_SHOWN -> log_reveal -> next_card = 1 entry, NOT 2!)
        MicroAppletRuntime.MicroAppletSpec ankiSpec = MicroAppletRuntime.createPreset(MicroAppletRuntime.PRESET_ANKI_HESITATION_COACH);
        MicroAppletRuntime.AppletInstance ankiInst = new MicroAppletRuntime.AppletInstance(ankiSpec);
        assertEquals("Anki coach starts at CARD_SHOWN with empty history", 0, ankiInst.getState().getJSONArray("history").length());
        for (int t = 0; t < 11; t++) ankiInst.dispatch("on_tick", new JSONObject());
        ankiInst.dispatch("log_reveal", new JSONObject());
        assertEquals("log_reveal logs 11s once", 1, ankiInst.getState().getJSONArray("history").length());
        assertEquals("log_reveal moves cardStage -> ANSWER_REVEALED", "ANSWER_REVEALED", ankiInst.getState().optString("cardStage"));
        ankiInst.dispatch("on_tick", new JSONObject()); // timer paused after reveal
        ankiInst.dispatch("next_card", new JSONObject());
        assertEquals("next_card after log_reveal does NOT double-log (still 1 entry!)",
                1, ankiInst.getState().getJSONArray("history").length());
        assertEquals("next_card resets cardStage -> CARD_SHOWN", "CARD_SHOWN", ankiInst.getState().optString("cardStage"));
        assertEquals("next_card resets currentSec -> 0", 0.0, ankiInst.getState().optDouble("currentSec", -1.0));

        // 10I. SolShimCodec: Multi-pillar Word Redline + Obligations Pipe round-trip preserves outputPipes on re-export!
        JSONObject wordMultiDoc = new JSONObject()
                .put("schemaVersion", "solshim/2.0")
                .put("metadata", new JSONObject().put("id", "word_redline_obligations").put("name", "Word Redline + Obligations")
                        .put("shortLabel", "Redline+Pipe").put("pillar", "view"))
                .put("views", new JSONArray().put(new JSONObject()
                        .put("viewKind", "redline_diff_lens").put("title", "Monochrome Redline Diff")))
                .put("outputPipes", new JSONArray().put(new JSONObject()
                        .put("pipeId", "word_obligations_pipe").put("name", "Contract Obligations Pipe")
                        .put("sinks", new JSONArray()
                                .put(new JSONObject().put("kind", "calendar_contract_intent"))
                                .put(new JSONObject().put("kind", "todoist_api_v1")))));
        List<ShortcutSlot> allDecoded = SolShimCodec.fromSolShimV2All(wordMultiDoc);
        JSONObject reExportedFromList = SolShimCodec.toSolShimV2(allDecoded, "com.microsoft.office.word", "Word");
        assertTrue("fromSolShimV2All -> toSolShimV2 preserves views[]",
                reExportedFromList.optJSONArray("views") != null && reExportedFromList.optJSONArray("views").length() == 1);
        assertTrue("fromSolShimV2All -> toSolShimV2 preserves outputPipes[] (Word obligations pipe!)",
                reExportedFromList.optJSONArray("outputPipes") != null && reExportedFromList.optJSONArray("outputPipes").length() == 1);
        ShortcutSlot singleDecoded = SolShimCodec.fromSolShimV2(wordMultiDoc);
        JSONObject reExportedFromPrimary = SolShimCodec.toSolShimV2(singleDecoded, "com.microsoft.office.word", "Word");
        assertTrue("fromSolShimV2 -> toSolShimV2 ALSO preserves secondary outputPipes[]",
                reExportedFromPrimary.optJSONArray("outputPipes") != null && reExportedFromPrimary.optJSONArray("outputPipes").length() == 1);
    }

    private static InkStroke makeStroke(String id, float x1, float y1, float x2, float y2) {
        InkStroke s = new InkStroke(id, 2, 3.0f, 0xFF1A1A1A, null, null);
        s.addPoint(x1, y1, 0.6f, 1);
        s.addPoint((x1 + x2) * 0.5f, (y1 + y2) * 0.5f, 0.6f, 2);
        s.addPoint(x2, y2, 0.6f, 3);
        return s;
    }

    private static void assertTrue(String name, boolean cond) {
        if (!cond) {
            throw new AssertionError("FAILED: " + name);
        }
        passed++;
    }

    private static void assertEquals(String name, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + name + " | expected=" + expected + " actual=" + actual);
        }
        passed++;
    }
}
