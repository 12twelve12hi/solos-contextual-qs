package com.daylight.solos.contextual.engine;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import com.daylight.solos.contextual.ai.SolShimVerifier;
import com.daylight.solos.contextual.model.ShimSpec;
import com.daylight.solos.contextual.shade.SolTheme;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Safe one-shot Android action dispatcher for Quick Actions.
 *
 * Wave 2 Security Upgrade:
 * - Validates every intentUri through SolShimVerifier.isUriAllowed() before startActivity(),
 *   blocking file://, content://, javascript:, intent:, and arbitrary component hijacks cleanly.
 */
public final class QuickActionEngine {

    private static final String TAG = "SolQuickAction";

    private final Context context;
    private final WindowManager windowManager;
    private final FloatingDrawerEngine drawerEngine;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private View activeToastView;
    private final Runnable hideToastRunnable = this::dismissToast;

    public QuickActionEngine(Context context, FloatingDrawerEngine drawerEngine) {
        this.context = context.getApplicationContext();
        this.windowManager = (WindowManager) this.context.getSystemService(Context.WINDOW_SERVICE);
        this.drawerEngine = drawerEngine;
    }

    public void execute(ShimSpec spec) {
        if (spec == null) return;
        String actionKind = spec.getString("actionKind", "android_intent");
        String feedback = spec.getString("feedbackToast", "Action executed");

        switch (actionKind) {
            case "timestamp_bookmark": {
                String persistKey = spec.getString("persistKey", "notes_zoom_session");
                String prefix = spec.getString("prefix", "Bookmark");
                String ts = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
                if (drawerEngine != null) {
                    drawerEngine.appendEntry(persistKey, prefix + " @ " + ts);
                }
                showSolToast(feedback + " (" + ts + ")");
                break;
            }
            case "voice_capture": {
                Intent voice = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                voice.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                voice.putExtra(RecognizerIntent.EXTRA_PROMPT, feedback);
                voice.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (!tryLaunchIntent(voice)) {
                    showSolToast("Voice recognizer not installed · " + feedback);
                } else {
                    showSolToast(feedback);
                }
                break;
            }
            case "media_control": {
                String mediaAction = spec.getString("mediaAction", "play_pause");
                dispatchMediaAction(mediaAction);
                showSolToast(feedback);
                break;
            }
            case "clipboard_capture": {
                String persistKey = spec.getString("persistKey", "clipboard_captures");
                ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                String clipText = null;
                if (cm != null && cm.hasPrimaryClip()) {
                    ClipData cd = cm.getPrimaryClip();
                    if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) {
                        clipText = cd.getItemAt(0).getText().toString();
                    }
                }
                if (clipText != null && !clipText.trim().isEmpty()) {
                    if (drawerEngine != null) {
                        drawerEngine.appendEntry(persistKey, clipText.trim());
                    }
                    showSolToast(feedback);
                } else {
                    showSolToast("Clipboard empty — copy text first");
                }
                break;
            }
            case "audio_route": {
                Intent audio = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
                audio.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (tryLaunchIntent(audio)) {
                    showSolToast(feedback);
                } else {
                    showSolToast("Audio routing panel unavailable");
                }
                break;
            }
            case "android_intent":
            default: {
                String intentAction = spec.getString("intentAction", Intent.ACTION_VIEW);
                String intentUri = spec.getString("intentUri", "");
                String pkg = spec.getString("packageName", "");
                if (intentUri != null && !intentUri.trim().isEmpty()) {
                    if (!SolShimVerifier.isUriAllowed(intentUri)) {
                        Log.w(TAG, "Blocked disallowed URI scheme in QuickAction: " + intentUri);
                        showSolToast("Blocked unsafe URI scheme");
                        return;
                    }
                }
                Intent intent = new Intent(intentAction);
                if (intentUri != null && !intentUri.trim().isEmpty()) {
                    intent.setData(Uri.parse(intentUri.trim()));
                }
                if (Intent.ACTION_SEND.equals(intentAction)) {
                    intent.setType("text/plain");
                    intent.putExtra(Intent.EXTRA_TEXT, "Captured via Sol:OS Contextual Quick Settings");
                }
                if (pkg != null && !pkg.isEmpty()) {
                    intent.setPackage(pkg);
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (tryLaunchIntent(intent)) {
                    showSolToast(feedback);
                } else {
                    showSolToast("Target app not installed on this DC1 · (" + feedback + ")");
                }
                break;
            }
        }
    }

    public boolean launchApp(String packageName, String label) {
        if (packageName == null || packageName.isEmpty()) return false;
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryLaunchIntent(launch)) {
                return true;
            }
        }
        showSolToast(label + " (" + packageName + ") not installed — switched simulated context");
        return false;
    }

    public void dispatchMediaAction(String mediaAction) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        int keyCode = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        if ("next".equals(mediaAction)) keyCode = KeyEvent.KEYCODE_MEDIA_NEXT;
        else if ("previous".equals(mediaAction)) keyCode = KeyEvent.KEYCODE_MEDIA_PREVIOUS;
        else if ("rewind".equals(mediaAction)) keyCode = KeyEvent.KEYCODE_MEDIA_REWIND;
        else if ("fast_forward".equals(mediaAction)) keyCode = KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        long now = SystemClock.uptimeMillis();
        try {
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
        } catch (Throwable t) {
            Log.w(TAG, "Media key dispatch failed: " + t.getMessage());
        }
    }

    private boolean tryLaunchIntent(Intent intent) {
        try {
            if (intent.resolveActivity(context.getPackageManager()) == null) {
                return false;
            }
            context.startActivity(intent);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Intent launch failed: " + t.getMessage());
            return false;
        }
    }

    /** Crisp Sol:OS monochrome toast overlay (falls back to system Toast if overlay permission absent). */
    public void showSolToast(String message) {
        if (message == null || message.isEmpty()) return;
        mainHandler.post(() -> {
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                return;
            }
            dismissToast();
            TextView tv = new TextView(context);
            tv.setText(message);
            tv.setTypeface(SolTheme.FONT_SANS_MEDIUM);
            tv.setTextColor(SolTheme.OS_0);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tv.setBackground(SolTheme.pill(context, SolTheme.OS_900, SolTheme.OS_1000, 1f));
            tv.setPadding(SolTheme.dp(context, 16), SolTheme.dp(context, 9),
                    SolTheme.dp(context, 16), SolTheme.dp(context, 9));
            tv.setElevation(SolTheme.dpf(context, 6f));

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            lp.y = SolTheme.dp(context, 92);
            try {
                windowManager.addView(tv, lp);
                activeToastView = tv;
                mainHandler.postDelayed(hideToastRunnable, 2400L);
            } catch (Throwable t) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void dismissToast() {
        mainHandler.removeCallbacks(hideToastRunnable);
        if (activeToastView != null) {
            try {
                windowManager.removeViewImmediate(activeToastView);
            } catch (Throwable ignored) {}
            activeToastView = null;
        }
    }
}
