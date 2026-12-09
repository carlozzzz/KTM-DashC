package it.antoniogiudice.ktm690dash;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserManager;
import android.provider.Settings;
import android.util.Log;

public final class PowerMonitor extends Service {
    static final String POWER_RESTORED = "it.antoniogiudice.ktm690dash.POWER_RESTORED";
    static final String STANDBY_CHANGED = "it.antoniogiudice.ktm690dash.STANDBY_CHANGED";
    private static final String TAG = "DashOSPower";
    private static final String CHANNEL = "dashos-power";
    private static final String SCREEN_PREFS = "screen_power";
    private static final String KEEP_BRIGHT = "keep_bright";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean powered;
    private DeepStandby standby;
    private AutoShutdown autoShutdown;
    private WiredRadios radios;
    private PowerManager.WakeLock screenHold;
    private String unplugSample;
    private String screenOffSample;
    private long lastAttach;
    private int radioChecksRemaining;
    private final Runnable verifyRadios = new Runnable() {
        @Override public void run() {
            int plug = plugState(PowerMonitor.this);
            if (plug < 0 || isWired(plug) || !isDefaultHome(PowerMonitor.this) || radios.disconnect()) return;
            if (radioChecksRemaining-- > 0) {
                handler.postDelayed(this, 2000);
            } else {
                Log.w(TAG, "Spegnimento Wi-Fi/Bluetooth non confermato");
            }
        }
    };

    private final BroadcastReceiver powerEvents = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                releaseScreenHold();
                standby.screenOff();
                autoShutdown.update(false);
                if (!hasExternalPower(context)) {
                    screenOffSample = DeepStandby.sample(context, "screen_off");
                    Log.i(DeepStandby.TAG, screenOffSample);
                }
                return;
            }
            if (Intent.ACTION_SCREEN_ON.equals(action)) {
                Log.i(DeepStandby.TAG, "screen_on t=" + SystemClock.elapsedRealtime()
                        + " wired=" + hasExternalPower(context));
                standby.screenOn();
                updateScreenHold();
                return;
            }
            int plug = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
            if (plug == -1) return;
            autoShutdown.update(false);
            boolean connected = isWired(plug);
            if (connected == powered) return;
            powered = connected;
            updateScreenHold();
            Log.i(TAG, connected ? "External power restored" : "External power lost");
            if (!isDefaultHome(context)) {
                stopSelf();
                return;
            }
            if (connected) {
                handler.removeCallbacks(verifyRadios);
                lastAttach = SystemClock.elapsedRealtime();
                String attach = DeepStandby.sample(context, "attach");
                Log.i(DeepStandby.TAG, "power t=" + lastAttach + " | " + attach);
                if (unplugSample != null) Log.i(DeepStandby.TAG, "unplug_interval " + unplugSample + " | " + attach);
                if (screenOffSample != null) Log.i(DeepStandby.TAG, "screen_interval " + screenOffSample + " | " + attach);
                unplugSample = null;
                screenOffSample = null;
                standby.powerRestored();
                radios.restore();
                restoreDashboard();
            } else {
                unplugSample = DeepStandby.sample(context, "unplug");
                Log.i(DeepStandby.TAG, unplugSample);
                disableRadios();
                standby.arm();
            }
        }
    };

    private void disableRadios() {
        handler.removeCallbacks(verifyRadios);
        radioChecksRemaining = 2;
        verifyRadios.run();
        publishState(this);
    }

    private final BroadcastReceiver bluetoothEvents = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
            if (state == BluetoothAdapter.STATE_ON) {
                Log.i(DeepStandby.TAG, "bluetooth_on t=" + SystemClock.elapsedRealtime() + " attach=" + lastAttach);
                publishState(context);
            }
            if (powered && state == BluetoothAdapter.STATE_OFF) radios.restore();
        }
    };

    private final BroadcastReceiver wifiEvents = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (powered && intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1) == WifiManager.WIFI_STATE_DISABLED) {
                radios.restore();
            }
        }
    };

    static void publishState(Context context) {
        context.sendBroadcast(new Intent(STANDBY_CHANGED).setPackage(context.getPackageName()));
    }

    static boolean isDefaultHome(Context context) {
        ResolveInfo home = context.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
        return home != null && home.activityInfo != null
                && context.getPackageName().equals(home.activityInfo.packageName);
    }

    static int plugState(Context context) {
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
    }

    static boolean hasExternalPower(Context context) { return isWired(plugState(context)); }

    private static boolean isWired(int plug) {
        return plug >= 0 && (plug & (BatteryManager.BATTERY_PLUGGED_AC | BatteryManager.BATTERY_PLUGGED_USB)) != 0;
    }

    static boolean screenWhilePowered(Context context) {
        return context.createDeviceProtectedStorageContext()
                .getSharedPreferences(SCREEN_PREFS, MODE_PRIVATE).getBoolean(KEEP_BRIGHT, false);
    }

    static void setScreenWhilePowered(Context context, boolean enabled) {
        context.createDeviceProtectedStorageContext().getSharedPreferences(SCREEN_PREFS, MODE_PRIVATE)
                .edit().putBoolean(KEEP_BRIGHT, enabled).apply();
        ensureRunning(context);
    }

    @SuppressWarnings("deprecation")  // Device-wide screen policy, not an Activity window flag.
    private void updateScreenHold() {
        PowerManager manager = getSystemService(PowerManager.class);
        if (!RidePowerPolicy.keepScreenBright(screenWhilePowered(this), isDefaultHome(this),
                powered, manager.isInteractive())) {
            releaseScreenHold();
            return;
        }
        try {
            if (screenHold == null) {
                screenHold = manager.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK,
                        getPackageName() + ":powered-screen");
                screenHold.setReferenceCounted(false);
            }
            if (!screenHold.isHeld()) screenHold.acquire();
        } catch (SecurityException unavailable) {
            Log.w(TAG, "Schermo sotto carica non disponibile", unavailable);
        }
    }

    private void releaseScreenHold() {
        if (screenHold != null && screenHold.isHeld()) screenHold.release();
    }

    static void ensureRunning(Context context) {
        if (isDefaultHome(context)) {
            try {
                context.startForegroundService(new Intent(context, PowerMonitor.class));
            } catch (IllegalStateException unavailable) {
                Log.w(TAG, "Power monitor will start when Home resumes", unavailable);
            }
        } else {
            context.stopService(new Intent(context, PowerMonitor.class));
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        standby = new DeepStandby(this);
        autoShutdown = new AutoShutdown(this);
        radios = new WiredRadios(this);
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Alimentazione dashboard", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, dashboardIntent(),
                PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle("KTM DashOS")
                .setContentText("Riattivazione della dashboard al ritorno dell'alimentazione")
                .setContentIntent(open)
                .setOngoing(true)
                .build());
        powered = hasExternalPower(this);
        updateScreenHold();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        IntentFilter bluetoothStates = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        IntentFilter wifiStates = new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(powerEvents, filter, RECEIVER_NOT_EXPORTED);
            registerReceiver(bluetoothEvents, bluetoothStates, RECEIVER_EXPORTED);
            registerReceiver(wifiEvents, wifiStates, RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(powerEvents, filter);
            registerReceiver(bluetoothEvents, bluetoothStates);
            registerReceiver(wifiEvents, wifiStates);
        }
        if (isDefaultHome(this)) {
            standby.reconcile();
            autoShutdown.update(true);
            if (powered) radios.restore();
            else if (plugState(this) >= 0) disableRadios();
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        updateScreenHold();
        if (isDefaultHome(this)) {
            standby.arm();
            return START_STICKY;
        }
        stopSelf(startId);
        return START_NOT_STICKY;
    }

    private Intent dashboardIntent() {
        return new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    @SuppressWarnings("deprecation")
    private void restoreDashboard() {
        if (!getSystemService(UserManager.class).isUserUnlocked()) return;
        PowerManager power = getSystemService(PowerManager.class);
        if (!power.isInteractive()) {
            // The activity may be stopped while the screen is off. Release immediately after wake.
            try {
                PowerManager.WakeLock wake = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                        | PowerManager.ACQUIRE_CAUSES_WAKEUP, getPackageName() + ":usb-wake");
                wake.acquire(1500);
                wake.release();
            } catch (SecurityException unavailable) {
                Log.w(TAG, "Screen wake permission unavailable", unavailable);
            }
        }
        if (Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(this)) {
            startActivity(dashboardIntent().setAction(POWER_RESTORED));
        } else {
            Log.i(TAG, "Foreground restore left to Android Home; background launch permission absent");
        }
    }

    @Override public void onDestroy() {
        releaseScreenHold();
        handler.removeCallbacks(verifyRadios);
        unregisterReceiver(powerEvents);
        unregisterReceiver(bluetoothEvents);
        unregisterReceiver(wifiEvents);
        if (!isDefaultHome(this)) {
            autoShutdown.cancel();
            standby.cancelDeadline();
            standby.restore("launcher modificato");
            radios.restore();
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
