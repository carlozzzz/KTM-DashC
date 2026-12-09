package it.antoniogiudice.ktm690dash;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.os.PowerManager;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.util.HashMap;
import java.util.List;

public final class BixbySwitchService extends AccessibilityService {
    private static final int BIXBY_SCAN = 703;
    private static final String TAG = "DashBixby";

    @Override public void onAccessibilityEvent(AccessibilityEvent ignored) {}
    @Override public void onInterrupt() {}

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "Bixby accessibility service connected");
    }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        if (event.getScanCode() != BIXBY_SCAN) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            Log.i(TAG, "Bixby pressed, Android key code=" + event.getKeyCode());
            cycle();
        }
        return true;
    }

    @SuppressWarnings("deprecation") private void cycle() {
        PowerManager power = getSystemService(PowerManager.class);
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (power == null || !power.isInteractive() || keyguard == null || keyguard.isKeyguardLocked()) return;
        try {
            ActivityManager am = getSystemService(ActivityManager.class);
            if (am == null) return;
            List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(32);
            HashMap<String, Integer> existing = new HashMap<>();
            String current = null;
            for (ActivityManager.RunningTaskInfo t : tasks) {
                if (t.topActivity == null || t.id < 0 || t.numActivities <= 0) continue;
                if (current == null) current = t.topActivity.getPackageName();
                String slot = OpenAppCycle.slot(t.baseActivity == null
                        ? t.topActivity.getPackageName() : t.baseActivity.getPackageName());
                if (OpenAppCycle.DASH.equals(slot) || OpenAppCycle.OSM.equals(slot) || OpenAppCycle.MAPS.equals(slot))
                    if (!existing.containsKey(slot)) existing.put(slot, t.id);
            }
            int next = OpenAppCycle.next(existing, current);
            if (next >= 0) am.moveTaskToFront(next, 0);
            Log.i(TAG, "Existing allowed tasks=" + existing.size() + ", moved=" + (next >= 0));
        } catch (RuntimeException e) {
            Log.w(TAG, "No app launched: could not bring task to front", e);
        }
    }
}

