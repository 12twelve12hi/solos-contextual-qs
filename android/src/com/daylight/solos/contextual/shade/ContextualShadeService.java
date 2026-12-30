package com.daylight.solos.contextual.shade;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.WindowManager;

import com.daylight.solos.contextual.R;
import com.daylight.solos.contextual.core.ForegroundAppObserverService;
import com.daylight.solos.contextual.core.ShimEventBus;
import com.daylight.solos.contextual.engine.ShimEngineCoordinator;
import com.daylight.solos.contextual.engine.ShimRuntimeHost;
import com.daylight.solos.contextual.model.ActiveAppState;
import com.daylight.solos.contextual.model.AppContextualProfile;
import com.daylight.solos.contextual.model.ShortcutSlot;
import com.daylight.solos.contextual.store.ShimRegistryStore;

/**
 * Foreground overlay host service for Sol:OS Contextual Quick Settings.
 *
 * Wave 2 Upgrades:
 * - Delegates engine ownership to process-wide ShimRuntimeHost so headless AOSP SystemUI IPC
 *   executes real overlays cleanly even without standalone shade pre-started.
 * - Supports ACTION_KEEPALIVE_HEADLESS (maintains FOREGROUND_SERVICE priority for active Light Ring
 *   without attaching catchStripView so native SystemUI status bar is never touched).
 * - Fixes P0-4 Top-Toolbar Dead Zone: standalone catchStripView is anchored strictly at lp.y = 0
 *   as a centered 200dp x 14dp top-bezel pill handle (leaving app ActionBars, Back arrows, and
 *   overflow menus 100% unobstructed) and ignores pure non-drag taps!
 */
public class ContextualShadeService extends Service
        implements ShimEventBus.ActiveAppListener,
        ShimEventBus.SlotsUpdatedListener,
        ShimEventBus.ShimStateListener {

    private static final String TAG = "SolShadeService";
    private static final String CHANNEL_ID = "solos_contextual_qs_channel";
    private static final int NOTIF_ID = 4109;

    public static final String ACTION_START = "com.daylight.solos.contextual.START";
    public static final String ACTION_KEEPALIVE_HEADLESS = "com.daylight.solos.contextual.KEEPALIVE_HEADLESS";
    public static final String ACTION_STOP_HEADLESS = "com.daylight.solos.contextual.STOP_HEADLESS";
    public static final String ACTION_SHOW_SHADE = "com.daylight.solos.contextual.SHOW_SHADE";
    public static final String ACTION_HIDE_SHADE = "com.daylight.solos.contextual.HIDE_SHADE";
    public static final String ACTION_TOGGLE_SHADE = "com.daylight.solos.contextual.TOGGLE_SHADE";
    public static final String ACTION_TOGGLE_LIGHT_RING = "com.daylight.solos.contextual.TOGGLE_LIGHT_RING";
    public static final String ACTION_OPEN_INK_CHECKLIST = "com.daylight.solos.contextual.OPEN_INK_CHECKLIST";

    private static volatile boolean standaloneRunning = false;
    private static volatile boolean headlessKeepaliveOnly = false;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private ShimRegistryStore store;
    private ShimEngineCoordinator coordinator;

    private View catchStripView;
    private ShadePanelView shadePanelView;
    private boolean shadeVisible = false;

    public static boolean isStandaloneRunning() {
        return standaloneRunning;
    }

    public static boolean isHeadlessKeepaliveOnly() {
        return headlessKeepaliveOnly;
    }

    public static void stopHeadlessKeepalive(Context context) {
        if (!headlessKeepaliveOnly) return;
        try {
            Intent i = new Intent(context, ContextualShadeService.class);
            i.setAction(ACTION_STOP_HEADLESS);
            context.startService(i);
        } catch (Throwable ignored) {}
    }

    public static void dispatchAction(Context context, String action) {
        Intent intent = new Intent(context, ContextualShadeService.class);
        intent.setAction(action);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Throwable t) {
            Log.w(TAG, "dispatchAction failed: " + t.getMessage());
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        store = ShimRegistryStore.getInstance(this);
        ShimRuntimeHost host = ShimRuntimeHost.getInstance(this);
        coordinator = host.getCoordinator();
        coordinator.setOnShadeDismissRequested(() -> mainHandler.post(this::hideShade));

        ShimEventBus bus = ShimEventBus.getInstance();
        bus.addActiveAppListener(this);
        bus.addSlotsUpdatedListener(this);
        bus.addShimStateListener(this);

        startForeground(NOTIF_ID, buildNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP_HEADLESS.equals(action)) {
            if (headlessKeepaliveOnly && !shadeVisible) {
                stopSelf();
            }
            return START_NOT_STICKY;
        }

        if (ACTION_KEEPALIVE_HEADLESS.equals(action)) {
            if (!standaloneRunning) {
                headlessKeepaliveOnly = true;
            }
            // Deliberately do NOT attach catchStripView in headless AOSP SystemUI mode!
            return START_STICKY;
        }

        // Explicit standalone invocation
        standaloneRunning = true;
        headlessKeepaliveOnly = false;
        attachTopEdgeCatchStrip();

        if (ACTION_SHOW_SHADE.equals(action)) {
            showShade();
        } else if (ACTION_HIDE_SHADE.equals(action)) {
            hideShade();
        } else if (ACTION_TOGGLE_SHADE.equals(action)) {
            if (shadeVisible) hideShade(); else showShade();
        } else if (ACTION_TOGGLE_LIGHT_RING.equals(action)) {
            toggleZoomLightRingShortcut();
        } else if (ACTION_OPEN_INK_CHECKLIST.equals(action)) {
            openTodoistInkChecklistShortcut();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        standaloneRunning = false;
        headlessKeepaliveOnly = false;
        ShimEventBus bus = ShimEventBus.getInstance();
        bus.removeActiveAppListener(this);
        bus.removeSlotsUpdatedListener(this);
        bus.removeShimStateListener(this);

        removeShadeImmediate();
        removeCatchStrip();
        if (coordinator != null) {
            coordinator.deactivateAll();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onActiveAppChanged(ActiveAppState state) {
        mainHandler.post(() -> {
            if (shadePanelView != null && !shadePanelView.isLivePeekScrubbing()) {
                shadePanelView.refreshAll();
            }
        });
    }

    @Override
    public void onSlotsUpdated(String packageName) {
        mainHandler.post(() -> {
            if (shadePanelView != null && !shadePanelView.isLivePeekScrubbing()) {
                shadePanelView.refreshAll();
            }
        });
    }

    @Override
    public void onShimStateChanged(String packageName, String slotId, boolean active) {
        mainHandler.post(() -> {
            if (shadePanelView != null && !shadePanelView.isLivePeekScrubbing()) {
                shadePanelView.refreshAll();
            }
        });
    }

    private void toggleZoomLightRingShortcut() {
        ForegroundAppObserverService.setSimulatedPackage(this, "us.zoom.videomeetings");
        AppContextualProfile zoom = store.getProfileForPackage("us.zoom.videomeetings");
        ShortcutSlot ring = zoom.findSlotById("zoom_light_ring");
        if (ring != null) {
            ShimEventBus bus = ShimEventBus.getInstance();
            boolean curr = bus.isShimActive(zoom.packageName, ring.id);
            boolean res = coordinator.onToggleShim(zoom.packageName, ring, !curr);
            bus.publishShimStateChanged(zoom.packageName, ring.id, res);
        }
    }

    private void openTodoistInkChecklistShortcut() {
        ForegroundAppObserverService.setSimulatedPackage(this, "com.todoist");
        AppContextualProfile todoist = store.getProfileForPackage("com.todoist");
        ShortcutSlot ink = todoist.findSlotById("todoist-ink-checklist");
        if (ink == null) {
            for (ShortcutSlot s : todoist.activeSlots) {
                if (ShimEngineCoordinator.TYPE_INK_CHECKLIST_MODAL.equals(s.shim.type)) {
                    ink = s;
                    break;
                }
            }
        }
        if (ink != null) {
            ShimEventBus bus = ShimEventBus.getInstance();
            boolean res = coordinator.onToggleShim(todoist.packageName, ink, true);
            bus.publishShimStateChanged(todoist.packageName, ink.id, res);
        }
    }

    private void showShade() {
        if (!Settings.canDrawOverlays(this)) {
            coordinator.getQuickActionEngine().showSolToast("Grant overlay permission to open Shade");
            return;
        }
        if (shadePanelView == null) {
            shadePanelView = new ShadePanelView(this, store, coordinator, this::hideShade);
            WindowManager.LayoutParams lp = buildShadeLayoutParams();
            try {
                windowManager.addView(shadePanelView, lp);
                shadeVisible = true;
                shadePanelView.animateOpen();
            } catch (Throwable t) {
                Log.e(TAG, "Failed to show ShadePanelView", t);
                shadePanelView = null;
                shadeVisible = false;
            }
        } else {
            shadePanelView.refreshAll();
            shadePanelView.setVisibility(View.VISIBLE);
            shadeVisible = true;
            shadePanelView.animateOpen();
        }
    }

    private void hideShade() {
        if (shadePanelView == null || !shadeVisible) return;
        shadeVisible = false;
        ShadePanelView viewToRemove = shadePanelView;
        viewToRemove.animateClose(() -> {
            if (!shadeVisible && shadePanelView == viewToRemove) {
                removeShadeImmediate();
            }
        });
    }

    private void removeShadeImmediate() {
        if (shadePanelView != null) {
            try {
                windowManager.removeViewImmediate(shadePanelView);
            } catch (Throwable ignored) {
                try { windowManager.removeView(shadePanelView); } catch (Throwable ignored2) {}
            }
            shadePanelView = null;
        }
        shadeVisible = false;
    }

    private WindowManager.LayoutParams buildShadeLayoutParams() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lp.setFitInsetsTypes(0);
        }
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        return lp;
    }

    /**
     * Narrow centered top-bezel pull-down handle (200dp x 14dp at y=0) so underlying app
     * ActionBar buttons on the left (Back/Menu) and right (Overflow/Speaker/Bookmark) are NEVER blocked!
     */
    private void attachTopEdgeCatchStrip() {
        if (catchStripView != null || !Settings.canDrawOverlays(this)) return;

        View strip = new View(this);
        strip.setOnTouchListener(new TopPullTouchListener());

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                SolTheme.dp(this, 200),
                SolTheme.dp(this, 14),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = 0;

        try {
            windowManager.addView(strip, lp);
            catchStripView = strip;
        } catch (Throwable t) {
            Log.w(TAG, "Unable to attach top pull-down catch strip: " + t.getMessage());
        }
    }

    private void removeCatchStrip() {
        if (catchStripView != null) {
            try {
                windowManager.removeViewImmediate(catchStripView);
            } catch (Throwable ignored) {}
            catchStripView = null;
        }
    }

    private final class TopPullTouchListener implements View.OnTouchListener {
        private float startY;
        private boolean dragging;
        private VelocityTracker velocityTracker;

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            float slop = SolTheme.dpf(ContextualShadeService.this, 10f);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startY = event.getRawY();
                    dragging = false;
                    velocityTracker = VelocityTracker.obtain();
                    velocityTracker.addMovement(event);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (velocityTracker != null) velocityTracker.addMovement(event);
                    float dy = event.getRawY() - startY;
                    if (!dragging && dy > slop) {
                        dragging = true;
                        ensureShadeAttachedForDrag();
                    }
                    if (dragging && shadePanelView != null) {
                        shadePanelView.setDragProgress(dy);
                    }
                    return dragging;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    float vy = 0f;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        vy = velocityTracker.getYVelocity();
                        velocityTracker.recycle();
                        velocityTracker = null;
                    }
                    float totalDy = event.getRawY() - startY;
                    if (dragging) {
                        if (vy > 400f || totalDy > SolTheme.dpf(ContextualShadeService.this, 96f)) {
                            showShade();
                        } else {
                            hideShade();
                        }
                        dragging = false;
                        return true;
                    }
                    // Pure tap without downward drag: do not steal interaction
                    return false;
                default:
                    return false;
            }
        }
    }

    private void ensureShadeAttachedForDrag() {
        if (shadePanelView != null || !Settings.canDrawOverlays(this)) return;
        shadePanelView = new ShadePanelView(this, store, coordinator, this::hideShade);
        try {
            windowManager.addView(shadePanelView, buildShadeLayoutParams());
            shadeVisible = true;
        } catch (Throwable t) {
            shadePanelView = null;
            shadeVisible = false;
        }
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }

        Intent toggleIntent = new Intent(this, ContextualShadeService.class);
        toggleIntent.setAction(ACTION_TOGGLE_SHADE);
        PendingIntent togglePi = PendingIntent.getService(
                this, 1, toggleIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_solos_qs)
                .setContentTitle("Sol:OS Contextual Quick Settings")
                .setContentText("Pull down from top bezel or tap here to open Contextual QS")
                .setOngoing(true)
                .setContentIntent(togglePi)
                .build();
    }
}
