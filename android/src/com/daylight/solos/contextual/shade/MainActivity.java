package com.daylight.solos.contextual.shade;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.daylight.solos.contextual.artifact.PrivacyModeController;
import com.daylight.solos.contextual.core.ForegroundAppObserverService;
import com.daylight.solos.contextual.core.ForegroundAppPoller;
import com.daylight.solos.contextual.core.ShimEventBus;
import com.daylight.solos.contextual.engine.ShimRuntimeHost;
import com.daylight.solos.contextual.ink.OcrPipeline;
import com.daylight.solos.contextual.ink.TodoistApiClient;
import com.daylight.solos.contextual.io.CrossAppPipeEngine;
import com.daylight.solos.contextual.io.MicroAppletRuntime;
import com.daylight.solos.contextual.io.ViewTransformEngine;
import com.daylight.solos.contextual.ipc.ContextualSlotContract;
import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Sol:OS Companion & Plumbing Console Activity.
 *
 * Crisp 8-bit grayscale Daylight LivePaper interface letting users:
 * 1. Grant Overlay, Write Settings, Usage Stats, and Display-0 Accessibility Observer permissions.
 * 2. Launch / Toggle the Split 6+6 Contextual Quick Settings Shade.
 * 3. Run Hero Test #1 (Zoom Light Ring w/ thickness presets) & Hero Test #2 (Todoist Stylus Ink Checklist).
 * 4. Switch simulated foreground app across all 8 preset apps (Zoom, Todoist, Calendar, Email,
 *    Spotify, Kindle, ChatGPT, Anki) or return to live detection.
 * 5. Test AI Shim Synthesis & inspect live ContentProvider IPC contract responses.
 */
public class MainActivity extends Activity {

    private ShimRegistryStore store;
    private PrivacyModeController privacyModeController;
    private TextView privacyModeBadgeView;
    private TextView privacyModeDescView;
    private TextView privacyLocalBtn;
    private TextView privacyCloudBtn;
    private TextView permOverlayPill;
    private TextView permWritePill;
    private TextView permUsagePill;
    private TextView permA11yPill;
    private TextView activeStatusView;
    private TextView ipcOutputView;
    private EditText aiPromptInput;
    private EditText todoistTokenInput;
    private EditText geminiKeyInput;
    private LinearLayout appChipsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = ShimRegistryStore.getInstance(this);
        privacyModeController = PrivacyModeController.getInstance(this);
        ShimEventBus.getInstance().attachContext(this);

        setContentView(buildConsoleView());

        if (Settings.canDrawOverlays(this)) {
            ContextualShadeService.dispatchAction(this, ContextualShadeService.ACTION_START);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private View buildConsoleView() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(SolTheme.OS_0);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = SolTheme.dp(this, 20);
        root.setPadding(pad, SolTheme.dp(this, 24), pad, SolTheme.dp(this, 40));
        scroll.addView(root);

        // Header
        TextView eyebrow = new TextView(this);
        eyebrow.setText("DAYLIGHT DC-1 · LIVEPAPER 60–120HZ · SOL:OS");
        eyebrow.setTypeface(SolTheme.FONT_MONO);
        eyebrow.setTextColor(SolTheme.OS_300);
        eyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        root.addView(eyebrow);

        TextView title = new TextView(this);
        title.setText("Contextual Quick Settings");
        title.setTypeface(SolTheme.FONT_DISPLAY);
        title.setTextColor(SolTheme.OS_900);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setPadding(0, SolTheme.dp(this, 4), 0, SolTheme.dp(this, 4));
        root.addView(title);

        activeStatusView = new TextView(this);
        activeStatusView.setTypeface(SolTheme.FONT_SANS);
        activeStatusView.setTextColor(SolTheme.OS_400);
        activeStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        root.addView(activeStatusView);

        // V3 PRIVACY STANCE TOGGLE CARD (Top of Console — Local-First Strict <-> Cloud AI Consent)
        LinearLayout privacyCard = makeSectionCard("PRIVACY STANCE · LOCAL-FIRST STRICT ↔ CLOUD AI CONSENT");
        root.addView(privacyCard, sectionLp());

        privacyModeBadgeView = new TextView(this);
        privacyModeBadgeView.setTypeface(SolTheme.FONT_MONO);
        privacyModeBadgeView.setTextColor(SolTheme.OS_900);
        privacyModeBadgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        privacyCard.addView(privacyModeBadgeView);

        privacyModeDescView = new TextView(this);
        privacyModeDescView.setTypeface(SolTheme.FONT_SANS);
        privacyModeDescView.setTextColor(SolTheme.OS_400);
        privacyModeDescView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        privacyModeDescView.setPadding(0, SolTheme.dp(this, 4), 0, SolTheme.dp(this, 10));
        privacyCard.addView(privacyModeDescView);

        LinearLayout privacyRow = new LinearLayout(this);
        privacyRow.setOrientation(LinearLayout.HORIZONTAL);
        privacyLocalBtn = makeButton("Local-First Strict", true, v -> applyPrivacyMode(PrivacyModeController.MODE_LOCAL_STRICT));
        LinearLayout.LayoutParams pLeftLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        pLeftLp.rightMargin = SolTheme.dp(this, 8);
        privacyRow.addView(privacyLocalBtn, pLeftLp);
        privacyCloudBtn = makeButton("Cloud AI (Consent)", false, v -> applyPrivacyMode(PrivacyModeController.MODE_CLOUD_CONSENT));
        privacyRow.addView(privacyCloudBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        privacyCard.addView(privacyRow);

        // Primary CTA Row
        LinearLayout ctaRow = new LinearLayout(this);
        ctaRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ctaLp.topMargin = SolTheme.dp(this, 16);
        root.addView(ctaRow, ctaLp);

        TextView openShadeBtn = makeButton("Open Split 6+6 Shade", true, v -> {
            if (!Settings.canDrawOverlays(this)) {
                openOverlaySettings();
                return;
            }
            ContextualShadeService.dispatchAction(this, ContextualShadeService.ACTION_SHOW_SHADE);
        });
        LinearLayout.LayoutParams btn1Lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        btn1Lp.rightMargin = SolTheme.dp(this, 8);
        ctaRow.addView(openShadeBtn, btn1Lp);

        TextView startSvcBtn = makeButton("Start Top Pull-Down", false, v -> {
            if (!Settings.canDrawOverlays(this)) {
                openOverlaySettings();
                return;
            }
            ContextualShadeService.dispatchAction(this, ContextualShadeService.ACTION_START);
            refreshStatus();
        });
        ctaRow.addView(startSvcBtn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        // HERO TESTS CARD
        LinearLayout heroCard = makeSectionCard("HERO DC-1 HARDWARE TESTS");
        root.addView(heroCard, sectionLp());

        // Hero Test #1: Zoom Light Ring
        TextView hero1Desc = new TextView(this);
        hero1Desc.setText("1. Zoom Light Ring — Pure #FFFFFF 4-edge touch-passthrough illumination + frontlight boost (safe auto-restore on off)");
        hero1Desc.setTypeface(SolTheme.FONT_SANS);
        hero1Desc.setTextColor(SolTheme.OS_400);
        hero1Desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        heroCard.addView(hero1Desc);

        LinearLayout ringRow = new LinearLayout(this);
        ringRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rrLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rrLp.topMargin = SolTheme.dp(this, 8);
        ringRow.addView(makeButton("Toggle Zoom Light Ring", true, v -> {
            if (!Settings.canDrawOverlays(this)) {
                openOverlaySettings();
                return;
            }
            ContextualShadeService.dispatchAction(this, ContextualShadeService.ACTION_TOGGLE_LIGHT_RING);
            refreshStatus();
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(ringRow, rrLp);

        // Hero Test #2: Todoist Ink Checklist
        TextView hero2Desc = new TextView(this);
        hero2Desc.setText("2. Todoist Ink Checklist — Wacom EMR stylus lined notebook -> OCR tasks + closest-task cropped diagram PNG attachments");
        hero2Desc.setTypeface(SolTheme.FONT_SANS);
        hero2Desc.setTextColor(SolTheme.OS_400);
        hero2Desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hero2Desc.setPadding(0, SolTheme.dp(this, 14), 0, 0);
        heroCard.addView(hero2Desc);

        LinearLayout inkRow = new LinearLayout(this);
        inkRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        irLp.topMargin = SolTheme.dp(this, 8);
        inkRow.addView(makeButton("Open Todoist Ink Checklist", false, v -> {
            if (!Settings.canDrawOverlays(this)) {
                openOverlaySettings();
                return;
            }
            ContextualShadeService.dispatchAction(this, ContextualShadeService.ACTION_OPEN_INK_CHECKLIST);
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(inkRow, irLp);

        // UNIVERSAL APP I/O PILLARS QUICK-TEST STRIP
        LinearLayout ioCard = makeSectionCard("UNIVERSAL APP I/O PILLARS — 1-TAP TESTS");
        root.addView(ioCard, sectionLp());

        TextView ioDesc = new TextView(this);
        ioDesc.setText("Test all 4 Universal 3rd-Party App I/O Pillars (New Input · View Transform · Bounded MicroApplet · Cross-App Pipe + Memory Vault):");
        ioDesc.setTypeface(SolTheme.FONT_SANS);
        ioDesc.setTextColor(SolTheme.OS_400);
        ioDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        ioCard.addView(ioDesc);

        LinearLayout ioRow1 = new LinearLayout(this);
        ioRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ioR1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ioR1Lp.topMargin = SolTheme.dp(this, 8);
        TextView voiceBtn = makeButton("1. Voice Commander", true, v -> testVoiceCommander());
        LinearLayout.LayoutParams halfLeft = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        halfLeft.rightMargin = SolTheme.dp(this, 6);
        ioRow1.addView(voiceBtn, halfLeft);
        TextView lensBtn = makeButton("2. Email Decision Lens", false, v -> testEmailDecisionLens());
        ioRow1.addView(lensBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ioCard.addView(ioRow1, ioR1Lp);

        LinearLayout ioRow2 = new LinearLayout(this);
        ioRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ioR2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ioR2Lp.topMargin = SolTheme.dp(this, 6);
        TextView looperBtn = makeButton("3. Spotify A-B Looper", false, v -> testSpotifyAbLooper());
        LinearLayout.LayoutParams halfLeft2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        halfLeft2.rightMargin = SolTheme.dp(this, 6);
        ioRow2.addView(looperBtn, halfLeft2);
        TextView pipeBtn = makeButton("4. Kindle -> Anki Pipe", false, v -> testKindleToAnkiPipe());
        ioRow2.addView(pipeBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ioCard.addView(ioRow2, ioR2Lp);

        LinearLayout ioRow3 = new LinearLayout(this);
        ioRow3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ioR3Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ioR3Lp.topMargin = SolTheme.dp(this, 6);
        ioRow3.addView(makeButton("5. Inspect Personal OS Memory Vault", false, v -> testMemoryVaultInspector()),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ioCard.addView(ioRow3, ioR3Lp);

        // PERMISSIONS CARD
        LinearLayout permCard = makeSectionCard("DC-1 PERMISSIONS (OR RUN android/grant-access.sh)");
        root.addView(permCard, sectionLp());

        permOverlayPill = makePermRow(permCard, "Overlay (SYSTEM_ALERT_WINDOW)", v -> openOverlaySettings());
        permWritePill = makePermRow(permCard, "Write Settings (Brightness / Rotation)", v -> openWriteSettings());
        permUsagePill = makePermRow(permCard, "Usage Stats (Fallback App Detection)", v ->
                safeStartActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        permA11yPill = makePermRow(permCard, "Display-0 Accessibility Observer", v ->
                safeStartActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        // SIMULATED FOREGROUND APP SWITCHER
        LinearLayout appsCard = makeSectionCard("SIMULATED FOREGROUND APP (ALL 8 PRESETS)");
        root.addView(appsCard, sectionLp());
        appChipsContainer = new LinearLayout(this);
        appChipsContainer.setOrientation(LinearLayout.VERTICAL);
        appsCard.addView(appChipsContainer);

        // AI SHIM SYNTHESIS + API CREDENTIALS
        LinearLayout aiCard = makeSectionCard("AI SHIM SYNTHESIZER & OPTIONAL API KEYS");
        root.addView(aiCard, sectionLp());

        aiPromptInput = makeInput("Prompt e.g. \"64dp warm studio light ring for Rachel\"");
        aiCard.addView(aiPromptInput);

        TextView synthBtn = makeButton("Synthesize via ContentProvider IPC", true, v -> runAiSynthViaIpc());
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = SolTheme.dp(this, 8);
        aiCard.addView(synthBtn, sLp);

        todoistTokenInput = makeInput("Optional Todoist REST API v2 token");
        todoistTokenInput.setText(TodoistApiClient.getApiToken(this));
        LinearLayout.LayoutParams ttLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ttLp.topMargin = SolTheme.dp(this, 10);
        aiCard.addView(todoistTokenInput, ttLp);

        geminiKeyInput = makeInput("Optional Gemini Vision OCR API key");
        geminiKeyInput.setText(OcrPipeline.getGeminiApiKey(this));
        LinearLayout.LayoutParams gkLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gkLp.topMargin = SolTheme.dp(this, 6);
        aiCard.addView(geminiKeyInput, gkLp);

        TextView saveKeysBtn = makeButton("Save Todoist & OCR Keys", false, v -> {
            TodoistApiClient.setApiToken(this, todoistTokenInput.getText().toString().trim());
            OcrPipeline.setGeminiApiKey(this, geminiKeyInput.getText().toString().trim());
            inspectIpcContract("Saved Todoist / Gemini OCR credentials locally.");
        });
        LinearLayout.LayoutParams skLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        skLp.topMargin = SolTheme.dp(this, 6);
        aiCard.addView(saveKeysBtn, skLp);

        // LIVE CONTENTPROVIDER IPC INSPECTOR
        LinearLayout ipcCard = makeSectionCard("CONTENTPROVIDER IPC CONTRACT INSPECTOR");
        root.addView(ipcCard, sectionLp());

        TextView refreshIpcBtn = makeButton("Query content://com.daylight.solos.contextual.provider", false,
                v -> inspectIpcContract(null));
        ipcCard.addView(refreshIpcBtn);

        ipcOutputView = new TextView(this);
        ipcOutputView.setTypeface(SolTheme.FONT_MONO);
        ipcOutputView.setTextColor(SolTheme.OS_900);
        ipcOutputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        ipcOutputView.setBackground(SolTheme.roundedBox(this, SolTheme.OS_150, SolTheme.OS_100, 1f, 10f));
        ipcOutputView.setPadding(SolTheme.dp(this, 10), SolTheme.dp(this, 10),
                SolTheme.dp(this, 10), SolTheme.dp(this, 10));
        LinearLayout.LayoutParams iolp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        iolp.topMargin = SolTheme.dp(this, 8);
        ipcCard.addView(ipcOutputView, iolp);

        return scroll;
    }

    private void applyPrivacyMode(String targetMode) {
        if (privacyModeController == null) {
            privacyModeController = PrivacyModeController.getInstance(this);
        }
        try {
            Bundle extras = new Bundle();
            extras.putString(ContextualSlotContract.EXTRA_PRIVACY_MODE, targetMode);
            Bundle res = getContentResolver().call(
                    ContextualSlotContract.CONTENT_URI,
                    ContextualSlotContract.METHOD_SET_PRIVACY_MODE,
                    targetMode,
                    extras);
            if (res == null || !res.getBoolean(ContextualSlotContract.RESULT_OK, false)) {
                privacyModeController.setMode(targetMode);
            }
        } catch (Throwable ignored) {
            privacyModeController.setMode(targetMode);
        }
        refreshPrivacyUi();
        inspectIpcContract("Privacy stance updated -> " + privacyModeController.getDisplayLabel());
    }

    private void refreshPrivacyUi() {
        if (privacyModeController == null || privacyModeBadgeView == null) return;
        boolean localStrict = privacyModeController.isLocalStrict();
        privacyModeBadgeView.setText("ACTIVE: " + privacyModeController.getDisplayLabel().toUpperCase(java.util.Locale.US));
        privacyModeDescView.setText(localStrict
                ? "Zero cloud OCR/LLM inference. Deterministic on-device pipelines only; external AI actions return Needs Your Action."
                : "Cloud AI / Gemini enabled ONLY with explicit per-action Nutrition Consent logging artifactId, destination & fields.");
        if (privacyLocalBtn != null) {
            privacyLocalBtn.setTextColor(localStrict ? SolTheme.OS_0 : SolTheme.OS_900);
            privacyLocalBtn.setBackground(SolTheme.pill(
                    this, localStrict ? SolTheme.OS_900 : SolTheme.OS_0, SolTheme.OS_900, 1.5f));
        }
        if (privacyCloudBtn != null) {
            privacyCloudBtn.setTextColor(!localStrict ? SolTheme.OS_0 : SolTheme.OS_900);
            privacyCloudBtn.setBackground(SolTheme.pill(
                    this, !localStrict ? SolTheme.OS_900 : SolTheme.OS_0, SolTheme.OS_900, 1.5f));
        }
    }

    private void refreshStatus() {
        refreshPrivacyUi();
        ActiveAppState state = ForegroundAppPoller.resolveCurrentActiveApp(this, store);
        activeStatusView.setText("Active context: " + state.appName + " (" + state.packageName
                + ") · source=" + state.source);

        updatePermPill(permOverlayPill, Settings.canDrawOverlays(this));
        updatePermPill(permWritePill, Settings.System.canWrite(this));
        updatePermPill(permUsagePill, ForegroundAppPoller.hasUsageStatsPermission(this));
        updatePermPill(permA11yPill, ForegroundAppObserverService.isServiceRunning());

        rebuildAppChips(state.packageName);
        inspectIpcContract(null);
    }

    private void rebuildAppChips(String activePkg) {
        appChipsContainer.removeAllViews();
        LinearLayout row = null;
        int col = 0;
        for (AppContextualProfile p : store.getAllAppProfiles()) {
            if (col % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = SolTheme.dp(this, 6);
                appChipsContainer.addView(row, rlp);
            }
            boolean selected = p.packageName.equals(activePkg);
            TextView chip = makeButton(p.name + " (" + p.activeSlots.size() + ")", selected, v -> {
                Bundle req = new Bundle();
                req.putString(ContextualSlotContract.EXTRA_PACKAGE, p.packageName);
                getContentResolver().call(
                        ContextualSlotContract.CONTENT_URI,
                        ContextualSlotContract.METHOD_SET_SIMULATED_APP,
                        null,
                        req);
                refreshStatus();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (col % 2 == 0) clp.rightMargin = SolTheme.dp(this, 4);
            else clp.leftMargin = SolTheme.dp(this, 4);
            row.addView(chip, clp);
            col++;
        }
        TextView liveBtn = makeButton("Return to Live App Detection", false, v -> {
            Bundle req = new Bundle();
            req.putString(ContextualSlotContract.EXTRA_PACKAGE, "");
            getContentResolver().call(
                    ContextualSlotContract.CONTENT_URI,
                    ContextualSlotContract.METHOD_SET_SIMULATED_APP,
                    null,
                    req);
            refreshStatus();
        });
        appChipsContainer.addView(liveBtn);
    }

    private void runAiSynthViaIpc() {
        String prompt = aiPromptInput.getText().toString().trim();
        if (prompt.isEmpty()) prompt = "64dp warm studio light ring";
        Bundle req = new Bundle();
        req.putString(ContextualSlotContract.EXTRA_PROMPT, prompt);
        req.putInt(ContextualSlotContract.EXTRA_BIND_SLOT_INDEX, -1);
        Bundle res = getContentResolver().call(
                ContextualSlotContract.CONTENT_URI,
                ContextualSlotContract.METHOD_SYNTHESIZE_AI_SHIM,
                null,
                req);
        String msg = res != null && res.getBoolean(ContextualSlotContract.RESULT_OK, false)
                ? "AI Synthesized: " + res.getString("summary", "OK")
                : "AI Error: " + (res != null ? res.getString(ContextualSlotContract.RESULT_ERROR) : "null");
        inspectIpcContract(msg);
    }

    private void testVoiceCommander() {
        ForegroundAppObserverService.setSimulatedPackage(this, "com.google.android.calendar");
        if (Settings.canDrawOverlays(this)) {
            AppContextualProfile cal = store.getProfileForPackage("com.google.android.calendar");
            ShortcutSlot slot = cal.findSlotById("cal_voice_rescheduler");
            if (slot != null) {
                ShimRuntimeHost.getInstance(this).getCoordinator()
                        .onToggleShim(cal.packageName, slot, true);
            }
        }
        inspectIpcContract("Pillar 1 Voice Commander launched for Calendar (staged plan + 1-tap Undo).");
    }

    private void testEmailDecisionLens() {
        ForegroundAppObserverService.setSimulatedPackage(this, "com.google.android.gm");
        Bundle req = new Bundle();
        req.putString(ContextualSlotContract.EXTRA_PACKAGE, "com.google.android.gm");
        req.putString(ContextualSlotContract.EXTRA_LENS_KIND, ViewTransformEngine.LENS_DECISION_CARD);
        Bundle res = getContentResolver().call(
                ContextualSlotContract.CONTENT_URI,
                ContextualSlotContract.METHOD_EVAL_VIEW_TRANSFORM,
                null,
                req);
        if (Settings.canDrawOverlays(this)) {
            AppContextualProfile em = store.getProfileForPackage("com.google.android.gm");
            ShortcutSlot slot = em.findSlotById("email_decision_card");
            if (slot != null) {
                ShimRuntimeHost.getInstance(this).getCoordinator()
                        .onToggleShim(em.packageName, slot, true);
            }
        }
        String json = res != null ? res.getString(ContextualSlotContract.RESULT_VIEW_TRANSFORM_JSON, "{}") : "{}";
        inspectIpcContract("Pillar 2 EVAL_VIEW_TRANSFORM (decision_card):\n" + truncateOutput(json, 320));
    }

    private void testSpotifyAbLooper() {
        ForegroundAppObserverService.setSimulatedPackage(this, "com.spotify.music");
        Bundle req = new Bundle();
        req.putString(ContextualSlotContract.EXTRA_APPLET_ID, MicroAppletRuntime.PRESET_SPOTIFY_AB_LOOPER);
        Bundle res = getContentResolver().call(
                ContextualSlotContract.CONTENT_URI,
                ContextualSlotContract.METHOD_RUN_MICRO_APPLET,
                null,
                req);
        if (Settings.canDrawOverlays(this)) {
            AppContextualProfile sp = store.getProfileForPackage("com.spotify.music");
            ShortcutSlot slot = sp.findSlotById("spotify_ab_looper");
            if (slot != null) {
                ShimRuntimeHost.getInstance(this).getCoordinator()
                        .onToggleShim(sp.packageName, slot, true);
            }
        }
        String json = res != null ? res.getString(ContextualSlotContract.RESULT_APPLET_STATE_JSON, "{}") : "{}";
        inspectIpcContract("Pillar 3 RUN_MICRO_APPLET (spotify_ab_looper):\n" + truncateOutput(json, 320));
    }

    private void testKindleToAnkiPipe() {
        ForegroundAppObserverService.setSimulatedPackage(this, "com.amazon.kindle");
        Bundle req = new Bundle();
        req.putString(ContextualSlotContract.EXTRA_PACKAGE, "com.amazon.kindle");
        req.putString(ContextualSlotContract.EXTRA_PIPE_ID, CrossAppPipeEngine.PIPE_KINDLE_TO_ANKI);
        req.putBoolean(ContextualSlotContract.EXTRA_USER_CONFIRMED, true);
        Bundle res = getContentResolver().call(
                ContextualSlotContract.CONTENT_URI,
                ContextualSlotContract.METHOD_RUN_CROSS_APP_PIPE,
                null,
                req);
        String json = res != null ? res.getString(ContextualSlotContract.RESULT_PIPE_RESULT_JSON, "{}") : "{}";
        inspectIpcContract("Pillar 4 RUN_CROSS_APP_PIPE (kindle_to_anki):\n" + truncateOutput(json, 360));
    }

    private void testMemoryVaultInspector() {
        Bundle req = new Bundle();
        req.putString(ContextualSlotContract.EXTRA_MEMORY_OP, "query");
        Bundle res = getContentResolver().call(
                ContextualSlotContract.CONTENT_URI,
                ContextualSlotContract.METHOD_QUERY_MEMORY_VAULT,
                null,
                req);
        String json = res != null ? res.getString(ContextualSlotContract.RESULT_MEMORY_JSON, "{}") : "{}";
        inspectIpcContract("Personal OS Memory Vault (QUERY_MEMORY_VAULT):\n" + truncateOutput(json, 520));
    }

    private static String truncateOutput(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    private void inspectIpcContract(String banner) {
        StringBuilder sb = new StringBuilder();
        if (banner != null && !banner.isEmpty()) {
            sb.append(">> ").append(banner).append("\n\n");
        }
        try {
            Bundle res = getContentResolver().call(
                    ContextualSlotContract.CONTENT_URI,
                    ContextualSlotContract.METHOD_GET_ACTIVE_SLOTS,
                    null,
                    Bundle.EMPTY);
            if (res == null || !res.getBoolean(ContextualSlotContract.RESULT_OK, false)) {
                sb.append("Provider error: ").append(res != null ? res.getString(ContextualSlotContract.RESULT_ERROR) : "no response");
            } else {
                JSONObject activeApp = new JSONObject(res.getString(ContextualSlotContract.RESULT_ACTIVE_APP_JSON, "{}"));
                JSONArray slots = new JSONArray(res.getString(ContextualSlotContract.RESULT_SLOTS_JSON, "[]"));
                String activeShims = res.getString(ContextualSlotContract.RESULT_ACTIVE_SHIMS_JSON, "{}");
                sb.append("authority: ").append(ContextualSlotContract.AUTHORITY).append("\n");
                sb.append("activeApp: ").append(activeApp.optString("appName"))
                        .append(" (").append(activeApp.optString("packageName")).append(")\n");
                sb.append("activeShims: ").append(activeShims).append("\n");
                sb.append("Page-1 Contextual Slots (").append(slots.length()).append("):\n");
                for (int i = 0; i < slots.length(); i++) {
                    JSONObject s = slots.getJSONObject(i);
                    JSONObject shim = s.optJSONObject("shim");
                    sb.append("  [").append(i).append("] ")
                            .append(s.optString("label"))
                            .append(" (").append(shim != null ? shim.optString("type") : "?").append(")\n");
                }
            }
        } catch (Throwable t) {
            sb.append("IPC exception: ").append(t.getMessage());
        }
        ipcOutputView.setText(sb.toString());
    }

    private LinearLayout makeSectionCard(String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SolTheme.roundedBox(this, SolTheme.OS_50, SolTheme.OS_100, 1f, 14f));
        int p = SolTheme.dp(this, 14);
        card.setPadding(p, p, p, p);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTypeface(SolTheme.FONT_MONO);
        h.setTextColor(SolTheme.OS_300);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        h.setPadding(0, 0, 0, SolTheme.dp(this, 8));
        card.addView(h);
        return card;
    }

    private LinearLayout.LayoutParams sectionLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = SolTheme.dp(this, 14);
        return lp;
    }

    private TextView makePermRow(LinearLayout parent, String label, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, SolTheme.dp(this, 4), 0, SolTheme.dp(this, 4));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTypeface(SolTheme.FONT_SANS);
        tv.setTextColor(SolTheme.OS_900);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        row.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(this);
        pill.setTypeface(SolTheme.FONT_MONO);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pill.setPadding(SolTheme.dp(this, 10), SolTheme.dp(this, 5),
                SolTheme.dp(this, 10), SolTheme.dp(this, 5));
        pill.setOnClickListener(onClick);
        row.addView(pill);

        parent.addView(row);
        return pill;
    }

    private void updatePermPill(TextView pill, boolean granted) {
        pill.setText(granted ? "GRANTED" : "GRANT →");
        pill.setTextColor(granted ? SolTheme.OS_0 : SolTheme.OS_900);
        pill.setBackground(SolTheme.pill(
                this,
                granted ? SolTheme.OS_900 : SolTheme.OS_0,
                SolTheme.OS_900,
                1f));
    }

    private TextView makeButton(String label, boolean primary, View.OnClickListener onClick) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(primary ? SolTheme.OS_0 : SolTheme.OS_900);
        btn.setBackground(SolTheme.roundedBox(
                this, primary ? SolTheme.OS_900 : SolTheme.OS_0, SolTheme.OS_900, 1f, 10f));
        btn.setPadding(SolTheme.dp(this, 12), SolTheme.dp(this, 10),
                SolTheme.dp(this, 12), SolTheme.dp(this, 10));
        btn.setOnClickListener(onClick);
        return btn;
    }

    private EditText makeInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(SolTheme.OS_300);
        et.setTextColor(SolTheme.OS_900);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setTypeface(SolTheme.FONT_SANS);
        et.setBackground(SolTheme.roundedBox(this, SolTheme.OS_0, SolTheme.OS_100, 1f, 8f));
        et.setPadding(SolTheme.dp(this, 10), SolTheme.dp(this, 9),
                SolTheme.dp(this, 10), SolTheme.dp(this, 9));
        return et;
    }

    private void openOverlaySettings() {
        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        safeStartActivity(i);
    }

    private void openWriteSettings() {
        Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        safeStartActivity(i);
    }

    private void safeStartActivity(Intent intent) {
        try {
            startActivity(intent);
        } catch (Throwable ignored) {}
    }
}
