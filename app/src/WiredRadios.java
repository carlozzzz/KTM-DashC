package it.antoniogiudice.ktm690dash;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.provider.Settings;
import android.util.Log;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

final class WiredRadios {
    static final String AIRPLANE_PERMISSION = "android.permission.NETWORK_AIRPLANE_MODE";
    private static final String TAG = "DashOSRadios";
    private final Context context;
    private final SharedPreferences state;

    WiredRadios(Context context) {
        this.context = context.getApplicationContext();
        state = context.createDeviceProtectedStorageContext().getSharedPreferences("wired_radios", Context.MODE_PRIVATE);
    }

    boolean saved() {
        return state.contains("wifi") || state.contains("bluetooth") || state.contains("airplane");
    }

    boolean manages(String radio) { return state.contains(radio); }

    static boolean canChangeAirplane(Context context) {
        return context.checkSelfPermission(AIRPLANE_PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("deprecation")
    boolean disconnect() {
        if ((context.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
            Log.w(TAG, "Spegnimento radio: serve l'installazione di sistema");
            return true;
        }
        boolean wifiOff = switchOff("wifi", this::wifiState, WifiManager.WIFI_STATE_DISABLED,
                WifiManager.WIFI_STATE_DISABLING, WifiManager.WIFI_STATE_ENABLED, WifiManager.WIFI_STATE_ENABLING,
                () -> wifi().setWifiEnabled(false));
        boolean bluetoothOff = switchOff("bluetooth", this::bluetoothState, BluetoothAdapter.STATE_OFF,
                BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_ON, BluetoothAdapter.STATE_TURNING_ON,
                () -> bluetooth().disable());
        if (!state.contains("airplane") && canChangeAirplane(context) && !isAirplaneOn()
                && state.edit().putBoolean("airplane", true).commit()) setAirplane(true);
        return wifiOff && bluetoothOff;
    }

    private boolean switchOff(String key, IntSupplier radioState, int off, int turningOff, int on, int turningOn,
            BooleanSupplier disable) {
        try {
            int current = radioState.getAsInt();
            if (!state.contains(key)) {
                if (current != off && current != turningOff && current != on && current != turningOn) {
                    Log.w(TAG, key + ": stato sconosciuto (" + current + ")");
                    return false;
                }
                if (!state.edit().putBoolean(key, current == on || current == turningOn).commit()) return false;
            }
            if (current == off) {
                Log.i(TAG, key + ": spento");
                return true;
            }
            if (current != turningOff && !disable.getAsBoolean()) Log.w(TAG, key + ": spegnimento rifiutato");
        } catch (RuntimeException failure) {
            Log.w(TAG, key + ": spegnimento dopo scollegamento", failure);
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    void restore() {
        if (!saved()) return;
        boolean restored = !state.getBoolean("airplane", false) || !isAirplaneOn() || setAirplane(false);
        if (state.contains("wifi")) try {
            WifiManager wifi = wifi();
            boolean before = state.getBoolean("wifi", false);
            int current = wifi.getWifiState();
            if (before) {
                // Queue restoration even if the earlier disable request has not reached the driver yet.
                restored &= wifi.setWifiEnabled(true);
            } else if (!before && (current == WifiManager.WIFI_STATE_ENABLED || current == WifiManager.WIFI_STATE_ENABLING)) {
                restored &= wifi.setWifiEnabled(false);
            }
        } catch (RuntimeException failure) {
            Log.w(TAG, "Ripristino Wi-Fi", failure);
            restored = false;
        }
        if (state.contains("bluetooth")) try {
            BluetoothAdapter bluetooth = bluetooth();
            boolean before = state.getBoolean("bluetooth", false);
            if (bluetooth != null) {
                int current = bluetooth.getState();
                if (before) {
                    restored &= bluetooth.enable();
                } else if (!before && (current == BluetoothAdapter.STATE_ON || current == BluetoothAdapter.STATE_TURNING_ON)) {
                    restored &= bluetooth.disable();
                }
            }
        } catch (RuntimeException failure) {
            Log.w(TAG, "Ripristino Bluetooth", failure);
            restored = false;
        }
        if (restored) state.edit().clear().commit();
        else Log.w(TAG, "Ripristino radio incompleto, stato precedente conservato");
        PowerMonitor.publishState(context);
    }

    private WifiManager wifi() { return context.getSystemService(WifiManager.class); }
    private int wifiState() { return wifi().getWifiState(); }

    private int bluetoothState() {
        BluetoothAdapter adapter = bluetooth();
        return adapter == null ? BluetoothAdapter.STATE_OFF : adapter.getState();
    }

    private BluetoothAdapter bluetooth() {
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        return manager == null ? null : manager.getAdapter();
    }

    private boolean isAirplaneOn() {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
    }

    private boolean setAirplane(boolean enabled) {
        try {
            ConnectivityManager connectivity = context.getSystemService(ConnectivityManager.class);
            ConnectivityManager.class.getMethod("setAirplaneMode", boolean.class).invoke(connectivity, enabled);
            return true;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            Log.w(TAG, "Modalità aereo: Android ha rifiutato il cambio", failure);
            return false;
        }
    }
}
