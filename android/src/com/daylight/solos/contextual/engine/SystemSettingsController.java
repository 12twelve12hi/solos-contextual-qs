package com.daylight.solos.contextual.engine;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiManager;
import android.provider.Settings;
import android.util.Log;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Controls the Anchored Right 2x3 System Settings tiles on Sol:OS:
 * Wi-Fi, Bluetooth, Quiet (DND), Dark (Night polarity), Rotation Lock, Airplane Mode.
 *
 * Gracefully degrades on restricted sideloads (never crashes; updates local state and opens
 * the relevant Android settings panel on long-press or when OS blocks direct programmatic flip).
 */
public final class SystemSettingsController {

    private static final String TAG = "SolSysSettings";

    public interface DarkModeListener {
        void onDarkModeChanged(boolean dark);
    }

    private final Context context;
    private final Map<String, Boolean> states = new LinkedHashMap<>();
    private DarkModeListener darkModeListener;

    public SystemSettingsController(Context context) {
        this.context = context.getApplicationContext();
        states.put("wifi", true);
        states.put("bluetooth", true);
        states.put("quiet", false);
        states.put("dark", false);
        states.put("rotation", true);
        states.put("airplane", false);
        refreshFromSystem();
    }

    public void setDarkModeListener(DarkModeListener listener) {
        this.darkModeListener = listener;
    }

    public boolean isDarkMode() {
        return Boolean.TRUE.equals(states.get("dark"));
    }

    public boolean getState(String key) {
        return Boolean.TRUE.equals(states.get(key));
    }

    public void refreshFromSystem() {
        try {
            WifiManager wm = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) states.put("wifi", wm.isWifiEnabled());
        } catch (Throwable ignored) {}

        try {
            BluetoothManager bm = (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
            if (adapter != null) states.put("bluetooth", adapter.isEnabled());
        } catch (Throwable ignored) {}

        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                int filter = nm.getCurrentInterruptionFilter();
                states.put("quiet", filter != NotificationManager.INTERRUPTION_FILTER_ALL);
            }
        } catch (Throwable ignored) {}

        try {
            int autoRotate = Settings.System.getInt(
                    context.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
            states.put("rotation", autoRotate == 0); // true = portrait locked
        } catch (Throwable ignored) {}

        try {
            int airplane = Settings.Global.getInt(
                    context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0);
            states.put("airplane", airplane != 0);
        } catch (Throwable ignored) {}
    }

    public boolean toggle(String key) {
        boolean next = !getState(key);
        set(key, next);
        return getState(key);
    }

    public void set(String key, boolean enabled) {
        if (key == null) return;
        states.put(key, enabled);
        switch (key) {
            case "quiet":
                applyDnd(enabled);
                break;
            case "rotation":
                applyRotationLock(enabled);
                break;
            case "dark":
                applyDarkMode(enabled);
                break;
            case "wifi":
            case "bluetooth":
            case "airplane":
                // Android 13 blocks direct toggle from non-system apps; state tracks locally and
                // long-press opens the native panel.
                break;
            default:
                break;
        }
    }

    public void openDetailSettings(String key) {
        String action;
        switch (key != null ? key : "") {
            case "wifi":
                action = Settings.Panel.ACTION_INTERNET_CONNECTIVITY;
                break;
            case "bluetooth":
                action = Settings.ACTION_BLUETOOTH_SETTINGS;
                break;
            case "quiet":
                action = Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS;
                break;
            case "airplane":
                action = Settings.ACTION_AIRPLANE_MODE_SETTINGS;
                break;
            default:
                action = Settings.ACTION_SETTINGS;
                break;
        }
        try {
            Intent intent = new Intent(action);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "Unable to open settings for " + key + ": " + t.getMessage());
        }
    }

    private void applyDnd(boolean enabled) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                nm.setInterruptionFilter(enabled
                        ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        : NotificationManager.INTERRUPTION_FILTER_ALL);
            }
        } catch (Throwable t) {
            Log.d(TAG, "DND write unavailable: " + t.getMessage());
        }
    }

    private void applyRotationLock(boolean locked) {
        try {
            if (Settings.System.canWrite(context)) {
                Settings.System.putInt(
                        context.getContentResolver(),
                        Settings.System.ACCELEROMETER_ROTATION,
                        locked ? 0 : 1);
            }
        } catch (Throwable t) {
            Log.d(TAG, "Rotation lock write unavailable: " + t.getMessage());
        }
    }

    private void applyDarkMode(boolean dark) {
        try {
            Settings.Secure.putInt(
                    context.getContentResolver(), "ui_night_mode", dark ? 2 : 1);
        } catch (Throwable ignored) {
            // Requires WRITE_SECURE_SETTINGS (granted via grant-access.sh)
        }
        if (darkModeListener != null) {
            darkModeListener.onDarkModeChanged(dark);
        }
    }
}
