package it.antoniogiudice.ktm690dash;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import java.util.concurrent.TimeUnit;

final class AutoShutdown {
    private static final String TAG = "KtmAutoShutdown";
    private static final String DEADLINE = "unplug_deadline";
    private static final String TIMER_MINUTES = "timer_minutes";
    private static final String BATTERY_PERCENT = "battery_percent";
    private final Context context;
    private final AlarmManager alarms;
    private final SharedPreferences prefs;

    AutoShutdown(Context context) {
        this.context = context.getApplicationContext();
        alarms = context.getSystemService(AlarmManager.class);
        prefs = context.createDeviceProtectedStorageContext()
                .getSharedPreferences("auto_shutdown", Context.MODE_PRIVATE);
    }

    int timerMinutes() {
        return ShutdownSettings.timerOrDefault(prefs.getInt(TIMER_MINUTES, ShutdownSettings.DEFAULT_MINUTES));
    }

    void setTimerMinutes(int minutes) {
        if (!ShutdownSettings.validTimer(minutes)) throw new IllegalArgumentException();
        prefs.edit().putInt(TIMER_MINUTES, minutes).apply();
        if (minutes == 0) cancel();
    }

    int lowBatteryPercent() {
        return ShutdownSettings.batteryOrDefault(prefs.getInt(BATTERY_PERCENT, ShutdownSettings.DEFAULT_PERCENT));
    }

    void setLowBatteryPercent(int percent) {
        if (!ShutdownSettings.validBattery(percent)) throw new IllegalArgumentException();
        prefs.edit().putInt(BATTERY_PERCENT, percent).apply();
    }

    void update(boolean rearm) {
        if (context.checkSelfPermission("android.permission.REBOOT") != PackageManager.PERMISSION_GRANTED) return;
        if (!PowerMonitor.isDefaultHome(context)) {
            cancel();
            return;
        }
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) return;
        int plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
        if (plugged < 0) return;
        if (plugged != 0) {
            cancel();
            return;
        }

        int boot = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        long now = SystemClock.elapsedRealtime();
        long deadline = prefs.getInt("boot", -2) == boot ? prefs.getLong(DEADLINE, 0) : 0;
        int minutes = timerMinutes();
        if (minutes == 0) {
            if (prefs.contains(DEADLINE)) cancel();
            deadline = 0;
        } else if (deadline == 0) {
            deadline = ShutdownSettings.deadline(now, minutes);
            prefs.edit().putInt("boot", boot).putLong(DEADLINE, deadline).apply();
            rearm = true;
        }
        PowerManager power = context.getSystemService(PowerManager.class);
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
        boolean lowInStandby = ShutdownSettings.belowBatteryThreshold(level, scale, lowBatteryPercent())
                && !power.isInteractive() && new DeepStandby(context).sleeping();
        boolean timerExpired = ShutdownSettings.timerExpired(now, deadline);
        if (timerExpired || lowInStandby) {
            if (PowerMonitor.plugState(context) != 0) return;
            String reason = timerExpired ? "ktm-unplug-timeout" : "ktm-standby-low-battery";
            try {
                PowerManager.class.getMethod("shutdown", boolean.class, String.class, boolean.class)
                        .invoke(power, false, reason, false);
                Log.i(TAG, "Spegnimento richiesto: " + reason);
                return;
            } catch (ReflectiveOperationException | RuntimeException error) {
                Log.e(TAG, "Richiesta di spegnimento rifiutata", error);
                schedule(Math.max(deadline, now + TimeUnit.MINUTES.toMillis(1)));
                return;
            }
        }
        if (rearm && deadline > 0) schedule(deadline);
    }

    void cancel() {
        PendingIntent pending = PendingIntent.getBroadcast(context, 0,
                new Intent(context, AutoShutdownAlarm.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
        if (pending != null) alarms.cancel(pending);
        if (prefs.contains(DEADLINE)) prefs.edit().remove(DEADLINE).apply();
    }

    private void schedule(long deadline) {
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, alarm());
        } catch (SecurityException unavailable) {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, alarm());
        }
    }

    private PendingIntent alarm() {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, AutoShutdownAlarm.class),
                PendingIntent.FLAG_IMMUTABLE);
    }
}
