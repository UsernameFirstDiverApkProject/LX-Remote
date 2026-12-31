package com.qianshui.lxremote;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.concurrent.Executor;

public class LxRemoteService extends AccessibilityService {

    private static volatile LxRemoteService instance;

    public static LxRemoteService get() {
        return instance;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        DedicatedServer.get().start(this, this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        instance = null;
        DedicatedServer.get().stop();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        DedicatedServer.get().stop();
        super.onDestroy();
    }

    public interface ShotCallback {
        void onShot(Bitmap bmp);
    }

    public void capture(final ShotCallback cb) {
        if (Build.VERSION.SDK_INT < 30) {
            cb.onShot(null);
            return;
        }
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override
                public void onSuccess(ScreenshotResult result) {
                    Bitmap soft = null;
                    HardwareBuffer hb = result.getHardwareBuffer();
                    try {
                        Bitmap hw = Bitmap.wrapHardwareBuffer(hb, result.getColorSpace());
                        if (hw != null) {
                            soft = hw.copy(Bitmap.Config.ARGB_8888, false);
                            hw.recycle();
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        try { hb.close(); } catch (Throwable ignored) {}
                    }
                    cb.onShot(soft);
                }

                @Override
                public void onFailure(int errorCode) {
                    cb.onShot(null);
                }
            });
        } catch (Throwable t) {
            cb.onShot(null);
        }
    }

    public int[] screenSize() {
        try {
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            DisplayMetrics dm = new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            return new int[]{dm.widthPixels, dm.heightPixels};
        } catch (Throwable t) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            return new int[]{dm.widthPixels, dm.heightPixels};
        }
    }

    public boolean dispatchTouch(long durationMs, float[][] pts) {
        if (pts == null || pts.length == 0) return false;
        try {
            int[] sz = screenSize();
            int w = sz[0], h = sz[1];
            Path path = new Path();
            path.moveTo(clamp(pts[0][0]) * w, clamp(pts[0][1]) * h);
            for (int i = 1; i < pts.length; i++) {
                path.lineTo(clamp(pts[i][0]) * w, clamp(pts[i][1]) * h);
            }
            long dur = Math.max(30, Math.min(3000, durationMs));
            GestureDescription.StrokeDescription st = new GestureDescription.StrokeDescription(path, 0, dur);
            GestureDescription gd = new GestureDescription.Builder().addStroke(st).build();
            return dispatchGesture(gd, null, null);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean dispatchNav(String action) {
        int g;
        if ("BACK".equalsIgnoreCase(action)) g = GLOBAL_ACTION_BACK;
        else if ("HOME".equalsIgnoreCase(action)) g = GLOBAL_ACTION_HOME;
        else if ("RECENTS".equalsIgnoreCase(action)) g = GLOBAL_ACTION_RECENTS;
        else return false;
        try {
            return performGlobalAction(g);
        } catch (Throwable t) {
            return false;
        }
    }

    private static float clamp(float v) {
        if (v < 0f) return 0f;
        if (v > 1f) return 1f;
        return v;
    }
}
