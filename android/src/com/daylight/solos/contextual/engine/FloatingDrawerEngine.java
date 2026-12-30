package com.daylight.solos.contextual.engine;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;
import com.daylight.solos.contextual.store.ShimRegistryStore;

import org.json.JSONArray;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Collapsible Sol:OS Floating Drawer Overlay Engine.
 *
 * Wave 2 Upgrades:
 * - Unified persistence routed directly through ShimRegistryStore.getDrawerNotes/saveDrawerNotes
 *   so EXPORT_BUNDLE, IMPORT_BUNDLE, and RESET_APP cleanly include user drawer notes (fixes P1-6!).
 * - Sub-frame <16ms physical keyboard handling: <Esc>/<Back> dismiss on ACTION_DOWN (repeatCount==0),
 *   single-line input with <Enter>/IME_ACTION_DONE instant save (fixes P1-5!).
 * - Rotation-safe dynamic width recomputation on portrait <-> landscape transitions (fixes P0-5!).
 */
public final class FloatingDrawerEngine {

    private static final String TAG = "SolFloatingDrawer";

    public interface DismissCallback {
        void onDrawerDismissed(String slotId);
    }

    private final Context overlayContext;
    private final WindowManager windowManager;
    private final ShimRegistryStore store;

    private View drawerRoot;
    private WindowManager.LayoutParams layoutParams;
    private String activeSlotId;
    private String activePersistKey;
    private DismissCallback dismissCallback;
    private LinearLayout notesListContainer;
    private EditText inputField;

    public FloatingDrawerEngine(Context context) {
        this.overlayContext = LightRingEngine.createOverlayWindowContext(context);
        this.windowManager = (WindowManager) this.overlayContext.getSystemService(Context.WINDOW_SERVICE);
        this.store = ShimRegistryStore.getInstance(context);
    }

    public boolean isActive() {
        return drawerRoot != null;
    }

    public String getActiveSlotId() {
        return activeSlotId;
    }

    public boolean activate(String slotId, ShimSpec spec, DismissCallback callback) {
        if (spec == null) return false;
        if (!Settings.canDrawOverlays(overlayContext)) {
            Log.w(TAG, "Cannot open FloatingDrawer: SYSTEM_ALERT_WINDOW not granted");
            return false;
        }
        deactivate();

        this.activeSlotId = slotId;
        this.dismissCallback = callback;
        this.activePersistKey = spec.getString("persistKey", "drawer_" + slotId);
        String title = spec.getString("title", "Sol:OS Drawer");
        String placeholder = spec.getString("placeholder", "Type a note or capture...");
        List<String> presets = spec.getStringList("presets");

        drawerRoot = buildDrawerView(title, placeholder, presets);

        layoutParams = new WindowManager.LayoutParams(
                computeDrawerWidthPx(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        layoutParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        layoutParams.y = SolTheme.dp(overlayContext, 28);
        layoutParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;

        try {
            windowManager.addView(drawerRoot, layoutParams);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to attach FloatingDrawer", t);
            drawerRoot = null;
            layoutParams = null;
            activeSlotId = null;
            return false;
        }

        renderSavedEntries();
        return true;
    }

    private int computeDrawerWidthPx() {
        int screenW = overlayContext.getResources().getDisplayMetrics().widthPixels;
        return Math.min(screenW - SolTheme.dp(overlayContext, 32), SolTheme.dp(overlayContext, 460));
    }

    public void deactivate() {
        if (drawerRoot != null) {
            try {
                windowManager.removeViewImmediate(drawerRoot);
            } catch (Throwable ignored) {
                try { windowManager.removeView(drawerRoot); } catch (Throwable ignored2) {}
            }
            drawerRoot = null;
            layoutParams = null;
        }
        activeSlotId = null;
        activePersistKey = null;
        dismissCallback = null;
        notesListContainer = null;
        inputField = null;
    }

    /** Appends an entry into unified ShimRegistryStore drawer notes storage. */
    public void appendEntry(String persistKey, String entryText) {
        if (persistKey == null || entryText == null || entryText.trim().isEmpty()) return;
        List<String> items = loadEntries(persistKey);
        String ts = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        items.add(0, "[" + ts + "] " + entryText.trim());
        while (items.size() > 40) {
            items.remove(items.size() - 1);
        }
        saveEntries(persistKey, items);
        if (persistKey.equals(activePersistKey) && notesListContainer != null) {
            renderSavedEntries();
        }
    }

    public List<String> loadEntries(String persistKey) {
        List<String> out = new ArrayList<>();
        String raw = store.getDrawerNotes(persistKey);
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Throwable ignored) {
            out.add(raw);
        }
        return out;
    }

    private void saveEntries(String persistKey, List<String> items) {
        JSONArray arr = new JSONArray();
        for (String item : items) arr.put(item);
        store.saveDrawerNotes(persistKey, arr.toString());
    }

    private void submitCurrentInput() {
        if (inputField == null) return;
        String txt = inputField.getText().toString().trim();
        if (!txt.isEmpty()) {
            appendEntry(activePersistKey, txt);
            inputField.setText("");
        }
    }

    private View buildDrawerView(String title, String placeholder, List<String> presets) {
        LinearLayout card = new LinearLayout(overlayContext) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                int code = event.getKeyCode();
                if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        closeByUser();
                    }
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }

            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                super.onConfigurationChanged(newConfig);
                if (drawerRoot != null && layoutParams != null) {
                    layoutParams.width = computeDrawerWidthPx();
                    try {
                        windowManager.updateViewLayout(drawerRoot, layoutParams);
                    } catch (Throwable ignored) {}
                }
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_0, SolTheme.OS_900, 1.5f, 18f));
        card.setElevation(SolTheme.dpf(overlayContext, 10f));
        int pad = SolTheme.dp(overlayContext, 16);
        card.setPadding(pad, pad, pad, pad);

        // Header row
        LinearLayout header = new LinearLayout(overlayContext);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = new TextView(overlayContext);
        titleView.setText(title);
        titleView.setTypeface(SolTheme.FONT_DISPLAY);
        titleView.setTextColor(SolTheme.OS_900);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleView.setLayoutParams(titleLp);
        header.addView(titleView);

        TextView closeBtn = new TextView(overlayContext);
        closeBtn.setText("Close");
        closeBtn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        closeBtn.setTextColor(SolTheme.OS_900);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setMinHeight(SolTheme.dp(overlayContext, 44));
        closeBtn.setBackground(SolTheme.pill(overlayContext, SolTheme.OS_50, SolTheme.OS_200, 1f));
        closeBtn.setPadding(SolTheme.dp(overlayContext, 14), SolTheme.dp(overlayContext, 8),
                SolTheme.dp(overlayContext, 14), SolTheme.dp(overlayContext, 8));
        closeBtn.setOnClickListener(v -> closeByUser());
        header.addView(closeBtn);
        card.addView(header);

        // Preset chips row
        if (presets != null && !presets.isEmpty()) {
            HorizontalScrollView chipsScroll = new HorizontalScrollView(overlayContext);
            chipsScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            scrollLp.topMargin = SolTheme.dp(overlayContext, 10);
            chipsScroll.setLayoutParams(scrollLp);

            LinearLayout chipRow = new LinearLayout(overlayContext);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            for (String preset : presets) {
                TextView chip = new TextView(overlayContext);
                chip.setText(preset);
                chip.setTypeface(SolTheme.FONT_SANS);
                chip.setTextColor(SolTheme.OS_900);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                chip.setBackground(SolTheme.pill(overlayContext, SolTheme.OS_50, SolTheme.OS_200, 1f));
                chip.setPadding(SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 8),
                        SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 8));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = SolTheme.dp(overlayContext, 6);
                chip.setLayoutParams(clp);
                chip.setOnClickListener(v -> {
                    if (inputField != null) {
                        String existing = inputField.getText().toString();
                        String next = existing.isEmpty() ? preset : existing + " " + preset;
                        inputField.setText(next);
                        inputField.setSelection(next.length());
                    }
                });
                chipRow.addView(chip);
            }
            chipsScroll.addView(chipRow);
            card.addView(chipsScroll);
        }

        // Input row (single-line + <Enter> submit in <16ms)
        LinearLayout inputRow = new LinearLayout(overlayContext);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        irLp.topMargin = SolTheme.dp(overlayContext, 10);
        inputRow.setLayoutParams(irLp);

        inputField = new EditText(overlayContext);
        inputField.setHint(placeholder);
        inputField.setHintTextColor(SolTheme.OS_400);
        inputField.setTextColor(SolTheme.OS_900);
        inputField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        inputField.setTypeface(SolTheme.FONT_SANS);
        inputField.setSingleLine(true);
        inputField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        inputField.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN)) {
                submitCurrentInput();
                return true;
            }
            return false;
        });
        inputField.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_150, SolTheme.OS_200, 1f, 10f));
        inputField.setPadding(SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 10),
                SolTheme.dp(overlayContext, 12), SolTheme.dp(overlayContext, 10));
        inputRow.addView(inputField, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView saveBtn = new TextView(overlayContext);
        saveBtn.setText("Save");
        saveBtn.setTypeface(SolTheme.FONT_SANS_MEDIUM);
        saveBtn.setTextColor(SolTheme.OS_0);
        saveBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setMinHeight(SolTheme.dp(overlayContext, 44));
        saveBtn.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_900, SolTheme.OS_900, 1f, 10f));
        saveBtn.setPadding(SolTheme.dp(overlayContext, 14), SolTheme.dp(overlayContext, 10),
                SolTheme.dp(overlayContext, 14), SolTheme.dp(overlayContext, 10));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        saveLp.leftMargin = SolTheme.dp(overlayContext, 8);
        saveBtn.setLayoutParams(saveLp);
        saveBtn.setOnClickListener(v -> submitCurrentInput());
        inputRow.addView(saveBtn);
        card.addView(inputRow);

        // Saved entries scroll list
        ScrollView listScroll = new ScrollView(overlayContext);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, SolTheme.dp(overlayContext, 140));
        scrollLp.topMargin = SolTheme.dp(overlayContext, 10);
        listScroll.setLayoutParams(scrollLp);

        notesListContainer = new LinearLayout(overlayContext);
        notesListContainer.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(notesListContainer);
        card.addView(listScroll);

        return card;
    }

    private void renderSavedEntries() {
        if (notesListContainer == null || activePersistKey == null) return;
        notesListContainer.removeAllViews();
        List<String> entries = loadEntries(activePersistKey);
        if (entries.isEmpty()) {
            TextView empty = new TextView(overlayContext);
            empty.setText("No saved entries yet. Tap a preset or type above.");
            empty.setTextColor(SolTheme.OS_400);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            empty.setPadding(0, SolTheme.dp(overlayContext, 6), 0, SolTheme.dp(overlayContext, 6));
            notesListContainer.addView(empty);
            return;
        }
        for (String item : entries) {
            TextView row = new TextView(overlayContext);
            row.setText(item);
            row.setTypeface(SolTheme.FONT_SANS);
            row.setTextColor(SolTheme.OS_900);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            row.setBackground(SolTheme.roundedBox(overlayContext, SolTheme.OS_50, SolTheme.OS_200, 1f, 8f));
            row.setPadding(SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8),
                    SolTheme.dp(overlayContext, 10), SolTheme.dp(overlayContext, 8));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = SolTheme.dp(overlayContext, 6);
            row.setLayoutParams(rlp);
            row.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) overlayContext.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("solos_note", item));
                }
            });
            notesListContainer.addView(row);
        }
    }

    private void closeByUser() {
        String id = activeSlotId;
        DismissCallback cb = dismissCallback;
        deactivate();
        if (cb != null && id != null) {
            cb.onDrawerDismissed(id);
        }
    }
}
