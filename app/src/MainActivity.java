package it.antoniogiudice.ktm690dash;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;

import static it.antoniogiudice.ktm690dash.Telemetry.Metric;

public final class MainActivity extends Activity {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb");
    private static final int PEARL = 0xfff4f2ef;
    private static final int MUTED = 0xffb6bdc7;
    private static final int BLACK = 0xff101215;
    private static final int PANEL = 0xff1b1e22;
    private static final int ORANGE = 0xffff852e;
    private static final int GRAY = 0xff424951;
    private static final int PERMISSION = 41;
    private static final int EXPORT_STATS = 42, IMPORT_STATS = 43;
    private static final String ADAPTER = "obd_adapter";
    private static final String KEY_BT_NAME = "obd_bt_name";
    private static final String KEY_BT_PIN = "obd_bt_pin";
    private static final String DEFAULT_BT_PIN = "1234";
    private static final String RETURN_FROM_SHORTCUT = "it.antoniogiudice.ktm690dash.RETURN_FROM_SHORTCUT";
    private static final long RETRY_DELAY = 4000;
    private static final long RIDE_CHECKPOINT_MS = 5000;
    private static final float CONTROL_SIZE_MM = 9f;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final EnumMap<Metric, Reading> readings = new EnumMap<>(Metric.class);
    private volatile int warningLamps = WarningLamps.DEFAULTS;
    private static final String[] TRIP_KEYS = {"trip", "trip_2"};
    private final TripMeter[] demoTrips = {new TripMeter(0), new TripMeter(0)};
    private final TripMeter[] rideTrips = new TripMeter[TRIP_KEYS.length];
    private RideHistory rideHistory;
    private RideStats.Recorder ride = new RideStats.Recorder();
    private int selectedTrip;
    private String message = "";
    private TextView demoAction;
    private boolean reopenThemePicker;
    void reopenThemesAfterRotation() { reopenThemePicker = true; }

    void syncThemeOrientation(boolean vertical) {
        if (!isStockBuild()) return;
        int target = vertical ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
        if (getRequestedOrientation() != target) setRequestedOrientation(target);
    }

    private boolean portraitControls() {
        return isStockBuild() && getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
    }
    private static final String COMPACT_MODE = "compact_mode", COMPACT_FIELDS = "compact_visibility_fields";
    private boolean obdConnected;
    private boolean demo;
    private long demoStart;
    private TextView status;
    private ImageButton connect;
    private DashboardView dashboard;
    private RetroTripGesture retroTripGesture;
    private AppShortcuts appShortcuts;
    private int actionTile = PANEL, obdIdleTile = GRAY, actionStatus = MUTED, actionDemoStatus = ORANGE;
    private DashboardReturnButton returnButton;
    private boolean shortcutActive;
    private Intent pendingShortcut;
    private Connection current;
    private AlertDialog lampDialog;
    private final TextView[] lampCells = new TextView[8];
    private TextView lampStatus, lampRaw;
    private Button lampByteButton;
    private LampFrame lampFrame;
    private long lampAt;
    private int lampByte, lampCount;
    private boolean lampOwnsTrace;
    private final ObdDiagnostics obdDiagnostics = new ObdDiagnostics();
    private final RideChart.Recorder rideChart = new RideChart.Recorder();
    private final ObdTrace obdTrace = new ObdTrace();
    private boolean started;
    private boolean dedicatedHome;
    private boolean powered;
    private boolean grace;
    private boolean inStandby;
    private DeepStandby standby;
    private boolean maintenance;
    private boolean autoConnect = true;
    private final java.util.concurrent.atomic.AtomicBoolean fastReplyBlocked = new java.util.concurrent.atomic.AtomicBoolean();
    private AlertDialog maintenanceMenu;
    private DashUpdates dashUpdates;
    private final Runnable retry = this::connectSavedAdapter;

    private BluetoothDevice pendingPairDevice;
    private final LinkedHashMap<String, BluetoothDevice> discoveredDevices = new LinkedHashMap<>();
    private ArrayAdapter<String> adapterListAdapter;
    private ArrayList<BluetoothDevice> adapterListDevices;
    private AlertDialog adapterPickerDialog;

    private final BroadcastReceiver btPairingAndDiscovery = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (BluetoothDevice.ACTION_PAIRING_REQUEST.equals(action)) {
                BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (device == null) return;
                String savedAddr = getPreferences(MODE_PRIVATE).getString(ADAPTER, null);
                boolean matchesTarget = (pendingPairDevice != null && device.getAddress().equals(pendingPairDevice.getAddress()))
                        || (savedAddr != null && device.getAddress().equals(savedAddr));
                if (matchesTarget) {
                    String pin = getPreferences(MODE_PRIVATE).getString(KEY_BT_PIN, DEFAULT_BT_PIN);
                    if (pin != null && !pin.isEmpty()) {
                        try {
                            device.setPin(pin.getBytes(StandardCharsets.UTF_8));
                            abortBroadcast();
                        } catch (SecurityException ignored) {
                        }
                    }
                }
            } else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)) {
                BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (device == null) return;
                int state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR);
                if (pendingPairDevice != null && device.getAddress().equals(pendingPairDevice.getAddress())) {
                    if (state == BluetoothDevice.BOND_BONDED) {
                        pendingPairDevice = null;
                        autoConnect = true;
                        startSession(device);
                    } else if (state == BluetoothDevice.BOND_NONE) {
                        pendingPairDevice = null;
                        message = "Accoppiamento rifiutato. Controlla il PIN.";
                        render();
                        scheduleRetry();
                    }
                }
            } else if (BluetoothDevice.ACTION_FOUND.equals(action)) {
                BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (device == null) return;
                try {
                    if (device.getType() == BluetoothDevice.DEVICE_TYPE_LE) return;
                    discoveredDevices.put(device.getAddress(), device);
                    refreshAdapterPickerList();
                    String savedAddr = getPreferences(MODE_PRIVATE).getString(ADAPTER, null);
                    if (started && autoConnect && current == null && pendingPairDevice == null
                            && savedAddr != null && savedAddr.equals(device.getAddress())) {
                        stopBluetoothDiscovery();
                        pairAndConnect(device);
                    }
                } catch (SecurityException ignored) {
                }
            }
        }
    };

    private final BroadcastReceiver powerChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                returnButton.hide();
                return;
            }
            if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                syncReturnButton();
                return;
            }
if (!started) {
if (!PowerMonitor.hasExternalPower(context)) finishRide(false);
if (dedicatedHome && !isStockBuild()) {
dedicatedHome = PowerMonitor.isDefaultHome(context);
updatePower();
if (!dedicatedHome && current != null) stopSession(true);
}
syncReturnButton();
return;
}
updatePower();
if (PowerMonitor.STANDBY_CHANGED.equals(intent.getAction()) && !inStandby) {
ui.removeCallbacks(retry);
connectSavedAdapter();
}
}
};
private final Runnable refresh = new Runnable() {
@Override public void run() {
if (demo) simulate();
render();
if (!inStandby) ui.postDelayed(this, 140);
}
};
@Override public void onCreate(Bundle state) {
super.onCreate(state);
ThemeStore.restoreExport(this, state);
warningLamps = getPreferences(MODE_PRIVATE).getInt("warning_lamps", WarningLamps.DEFAULTS);
pollIntervals = readPollIntervals();
standby = new DeepStandby(this);
returnButton = new DashboardReturnButton(this, this::returnFromShortcut);
SharedPreferences preferences = getPreferences(MODE_PRIVATE);
for (int i = 0; i < TRIP_KEYS.length; i++) {
rideTrips[i] = new TripMeter(Double.longBitsToDouble(preferences.getLong(TRIP_KEYS[i], 0)));
}
selectedTrip = preferences.getInt("selected_trip", 0) == 1 ? 1 : 0;
rideHistory = new RideHistory(preferences);
syncThemeOrientation(ThemeStore.active(this).vertical);
buildDashboard();
applyImmersiveMode();
IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
filter.addAction(PowerMonitor.STANDBY_CHANGED);
filter.addAction(Intent.ACTION_SCREEN_OFF);
filter.addAction(Intent.ACTION_SCREEN_ON);
filter.addAction(Intent.ACTION_USER_PRESENT);
if (Build.VERSION.SDK_INT >= 33) registerReceiver(powerChanges, filter, RECEIVER_NOT_EXPORTED);
else registerReceiver(powerChanges, filter);
IntentFilter btFilter = new IntentFilter();
btFilter.addAction(BluetoothDevice.ACTION_PAIRING_REQUEST);
btFilter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
btFilter.addAction(BluetoothDevice.ACTION_FOUND);
btFilter.setPriority(IntentFilter.SYSTEM_HIGH_PRIORITY);
if (Build.VERSION.SDK_INT >= 33) registerReceiver(btPairingAndDiscovery, btFilter, RECEIVER_EXPORTED);
else registerReceiver(btPairingAndDiscovery, btFilter);
if (PowerMonitor.POWER_RESTORED.equals(getIntent().getAction())) markDashboardFrame();
}
@Override public void onConfigurationChanged(Configuration configuration) {
super.onConfigurationChanged(configuration);
if (maintenanceMenu != null) maintenanceMenu.dismiss();
buildDashboard();
applyImmersiveMode();
if (reopenThemePicker) {
reopenThemePicker = false;
dashboard.post(() -> ThemeStore.show(this, dashboard));
}
if (returnButton != null) returnButton.reposition();
}
@Override public void onStart() {
super.onStart();
started = true;
dedicatedHome = PowerMonitor.isDefaultHome(this);
updatePower();
if (!inStandby) {
ui.removeCallbacks(refresh);
ui.post(refresh);
}
}
@Override public void onResume() {
super.onResume();
ThemeStore.start(this);
shortcutActive = false;
returnButton.hide();
dedicatedHome = PowerMonitor.isDefaultHome(this);
if (!isStockBuild()) PowerMonitor.ensureRunning(this);
updatePower();
applyImmersiveMode();
appShortcuts.refresh();
if (autoConnect && current == null && !demo) {
ui.removeCallbacks(retry);
connectSavedAdapter();
}
Intent next = pendingShortcut;
pendingShortcut = null;
if (next != null && Settings.canDrawOverlays(this)) launchShortcut(next);
}
private void cancelRetroTrip() {
if (retroTripGesture != null) retroTripGesture.cancel();
if (dashboard != null) dashboard.clearRetroTripReset();
}
@Override public void onPause() {
cancelRetroTrip();
ThemeStore.stop(this);
super.onPause();
}
@Override public void onWindowFocusChanged(boolean focused) {
if (!focused) cancelRetroTrip();
super.onWindowFocusChanged(focused);
if (focused) {
applyImmersiveMode();
}
}
@Override protected void onNewIntent(Intent intent) {
super.onNewIntent(intent);
setIntent(intent);
if (RETURN_FROM_SHORTCUT.equals(intent.getAction())) {
restoreImmersive();
} else if (PowerMonitor.POWER_RESTORED.equals(intent.getAction())
&& PowerMonitor.hasExternalPower(this)) {
autoConnect = true;
restoreImmersive();
if (started) updatePower();
markDashboardFrame();
}
}
private void markDashboardFrame() {
View decor = getWindow().getDecorView();
Runnable record = () -> Log.i(DeepStandby.TAG, "dashboard_frame t=" + SystemClock.elapsedRealtime());
if (Build.VERSION.SDK_INT >= 29 && decor.isHardwareAccelerated()) {
decor.getViewTreeObserver().registerFrameCommitCallback(record);
decor.invalidate();
} else decor.postOnAnimation(record);
}
@Override public void onStop() {
cancelRetroTrip();
stopBluetoothDiscovery();
if (lampDialog != null) lampDialog.dismiss();
started = false;
refreshScreenHold();
ui.removeCallbacks(refresh);
if (!keepObdInBackground()) {
ui.removeCallbacks(retry);
if (current != null) stopSession(standby.sleeping());
}
for (TripMeter trip : demoTrips) trip.pause();
syncReturnButton();
super.onStop();
}
@Override public void onDestroy() {
ThemeStore.detach(this);
cancelRetroTrip();
stopBluetoothDiscovery();
obdTrace.stop();
unregisterReceiver(powerChanges);
try { unregisterReceiver(btPairingAndDiscovery); } catch (IllegalArgumentException ignored) {}
returnButton.hide();
finishRide(false);
stopSession();
ui.removeCallbacksAndMessages(null);
super.onDestroy();
}
private void updatePower() {
boolean wasPowered = powered;
boolean wasStandby = inStandby;
powered = PowerMonitor.hasExternalPower(this);
inStandby = standby.sleeping();
grace = dedicatedHome && standby.inGracePeriod();
if (!powered && wasPowered) finishRide(dedicatedHome);
refreshScreenHold();
if (Build.VERSION.SDK_INT >= 27) setTurnScreenOn(dedicatedHome && powered);
if (inStandby) {
cancelRetroTrip();
ui.removeCallbacks(refresh);
ui.removeCallbacks(retry);
stopSession(true);
render();
return;
}
if (wasStandby && started) ui.post(refresh);
if (powered && !wasPowered) {
autoConnect = true;
if (dedicatedHome) restoreImmersive();
} else if (!powered && wasPowered && dedicatedHome) {
ui.removeCallbacks(retry);
if (!demo) stopSession(true);
}
connectSavedAdapter();
}
@SuppressWarnings("deprecation")
private void applyImmersiveMode() {
if (Build.VERSION.SDK_INT >= 30) {
getWindow().setDecorFitsSystemWindows(maintenance);
WindowInsetsController controller = getWindow().getInsetsController();
if (controller != null) {
controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
if (maintenance) controller.show(WindowInsets.Type.systemBars());
else controller.hide(WindowInsets.Type.systemBars());
}
} else {
getWindow().getDecorView().setSystemUiVisibility(maintenance ? 0
: View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
| View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
| View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
}
}
private void restoreImmersive() {
if (maintenanceMenu != null) maintenanceMenu.dismiss();
maintenance = false;
applyImmersiveMode();
}
private void buildDashboard() {
cancelRetroTrip();
boolean landscape = getResources().getConfiguration().orientation
== Configuration.ORIENTATION_LANDSCAPE;
LinearLayout page = column();
page.setBackgroundColor(BLACK);
int horizontalPadding = dp(4);
int verticalPadding = dp(3);
page.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);
if (Build.VERSION.SDK_INT >= 30) {
page.setOnApplyWindowInsetsListener((view, insets) -> {
android.graphics.Insets bars = insets.getInsets(
WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
view.setPadding(horizontalPadding + bars.left, verticalPadding + bars.top,
horizontalPadding + bars.right, verticalPadding + bars.bottom);
return insets;
});
} else {
getWindow().setStatusBarColor(BLACK);
getWindow().setNavigationBarColor(BLACK);
}
setContentView(page);
dashboard = new DashboardView(this, landscape, this::switchTrip, this::resetTrip);
final DashboardView builtDashboard = dashboard;
retroTripGesture = new RetroTripGesture(
() -> dashboard == builtDashboard && started && !inStandby
&& builtDashboard.retroTripActive(),
() -> {
builtDashboard.flashRetroTripReset();
resetTrip();
});
builtDashboard.setRetroTripListener(retroTripGesture);
builtDashboard.setFrameDrawnListener(obdDiagnostics::frameDrawn);
ThemeStore.load(this, dashboard);
if (isStockBuild()) applyCompactSettings();
page.addView(dashboard, new LinearLayout.LayoutParams(-1, 0, 1));
status = text(message, 13, MUTED, true);
status.setGravity(Gravity.CENTER);
status.setMaxLines(2);
status.setEllipsize(TextUtils.TruncateAt.END);
status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
LinearLayout actions = new LinearLayout(this);
actions.setGravity(Gravity.CENTER_VERTICAL);
boolean portrait = portraitControls();
int controlSize = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_MM,
CONTROL_SIZE_MM, getResources().getDisplayMetrics()));
ObdHoldButton obdControl = new ObdHoldButton(this);
connect = iconAction(obdControl, R.drawable.ic_obd, "Connetti OBD", GRAY, PEARL, this::handleConnect);
HoldAction.attach(connect, this::showMaintenance, obdControl.holdEffect);
ImageButton stats = iconAction(R.drawable.ic_stats, "Statistiche", PANEL, PEARL, this::showStats);
actions.addView(connect, new LinearLayout.LayoutParams(controlSize, controlSize));
demoAction = null;
if (isStockBuild()) {
demoAction = text("Demo", 13, PEARL, true);
demoAction.setGravity(Gravity.CENTER);
demoAction.setOnClickListener(v -> {
if (CompactDash.demoButton(true, obdConnected)) toggleDemo();
});
LinearLayout.LayoutParams demoParams = new LinearLayout.LayoutParams(dp(65), controlSize);
demoParams.leftMargin = dp(4);
if (portrait) {
demoParams.width = dp(104);
demoParams.height = dp(45);
demoParams.leftMargin = 0;
demoParams.bottomMargin = dp(4);
page.addView(demoAction, demoParams);
} else actions.addView(demoAction, demoParams);
}
appShortcuts = new AppShortcuts(this, controlSize, dp(4), () -> actionBackground(actionTile), PEARL,
this::openShortcut);
LinearLayout.LayoutParams shortcutParams = new LinearLayout.LayoutParams(1, controlSize, 2);
shortcutParams.leftMargin = dp(4);
actions.addView(appShortcuts, shortcutParams);
LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(1, controlSize, 1);
statusParams.leftMargin = dp(4);
statusParams.rightMargin = dp(4);
if (portrait) {
status.setMinHeight(dp(24));
page.addView(status, new LinearLayout.LayoutParams(-1, -2));
} else actions.addView(status, statusParams);
actions.addView(stats, new LinearLayout.LayoutParams(controlSize, controlSize));
LinearLayout.LayoutParams toolbarParams = new LinearLayout.LayoutParams(-1, controlSize);
toolbarParams.topMargin = dp(3);
page.addView(actions, toolbarParams);
builtDashboard.setOnPaletteChanged(profile -> recolorActions(profile, page, stats));
builtDashboard.setOnRetroChanged(retro -> {
if (retroTripGesture != null) retroTripGesture.cancel();
render();
});
render();
}
private void recolorActions(ThemeProfile profile, View page, ImageButton stats) {
int base = profile == null ? BLACK : profile.background;
actionTile = profile == null ? PANEL : profile.panelTop;
obdIdleTile = profile == null ? GRAY : profile.track;
int icons = actionInk(actionTile);
page.setBackgroundColor(base);
stats.setBackground(actionBackground(actionTile));
stats.setColorFilter(icons);
if (demoAction != null) {
demoAction.setBackground(actionBackground(actionTile));
demoAction.setTextColor(icons);
}
appShortcuts.recolor(icons);
actionStatus = profile == null ? MUTED : actionInk(base);
int accent = profile == null ? ORANGE : profile.accent;
actionDemoStatus = ThemeProfile.contrast(accent, base) >= 4.5 ? accent : actionStatus;
status.setTextColor(demo ? actionDemoStatus : actionStatus);
recolorObd();
}
private static int actionInk(int background) {
return ThemeProfile.contrast(ThemeProfile.LIGHT_INK, background)
> ThemeProfile.contrast(PEARL, background) ? ThemeProfile.LIGHT_INK : PEARL;
}
private void recolorObd() {
int tile = obdConnected ? ORANGE : obdIdleTile;
connect.setColorFilter(actionInk(tile));
connect.setBackground(actionBackground(tile));
}
