import android.graphics.RectF;

import com.daylight.solos.contextual.ai.AiShimSynthesizer;
import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.core.ForegroundAppPoller;
import com.daylight.solos.contextual.engine.DisplayFrontlightController;
import com.daylight.solos.contextual.engine.LightRingGeometry;
import com.daylight.solos.contextual.ink.InkStroke;
import com.daylight.solos.contextual.ink.SpatialDiagramMatcher;
import com.daylight.solos.contextual.ink.StrokeClassifier;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.PinnedApp;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.model.SystemSettingSlot;
import com.daylight.solos.contextual.store.ShimRegistryStore;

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

        System.out.println("ALL WAVE-2 SMOKE TESTS PASSED (" + passed + " assertions verified)");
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
