package it.antoniogiudice.ktm690dash;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class StandbyApps {
    private static final String PERMISSION = "android.permission.FORCE_STOP_PACKAGES";

    static boolean permitted(Context context) {
        return context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    static String stop(Context context) {
        if (!permitted(context)) return "Arresto app indisponibile: manca il permesso di sistema.";
        try {
            Method forceStop = ActivityManager.class.getMethod("forceStopPackage", String.class);
            ActivityManager activity = context.getSystemService(ActivityManager.class);
            PackageManager packages = context.getPackageManager();
            Set<String> protectedPackages = protectedPackages(context);
            int stopped = 0;
            int failed = 0;
            for (ApplicationInfo app : packages.getInstalledApplications(0)) {
                if (!app.enabled || protectedPackages.contains(app.packageName)
                        || (app.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                                | ApplicationInfo.FLAG_PERSISTENT | ApplicationInfo.FLAG_STOPPED)) != 0) continue;
                if (PowerMonitor.plugState(context) != 0) break;
                try {
                    forceStop.invoke(activity, app.packageName);
                    if ((packages.getApplicationInfo(app.packageName, 0).flags & ApplicationInfo.FLAG_STOPPED) != 0) {
                        stopped++;
                    } else {
                        failed++;
                        Log.w(DeepStandby.TAG, "Arresto app non confermato: " + app.packageName);
                    }
                } catch (PackageManager.NameNotFoundException removed) {
                    // The package may have been uninstalled after enumeration.
                } catch (ReflectiveOperationException | RuntimeException error) {
                    failed++;
                    Log.w(DeepStandby.TAG, "Arresto app fallito: " + app.packageName, error);
                }
            }
            return "App arrestate in standby: " + stopped + (failed == 0 ? "" : ". Arresti non riusciti: " + failed);
        } catch (ReflectiveOperationException | RuntimeException error) {
            Log.w(DeepStandby.TAG, "Arresto app indisponibile", error);
            return "Arresto app indisponibile. Controlla il log KtmStandby.";
        }
    }

    private static Set<String> protectedPackages(Context context) {
        Set<String> packages = new HashSet<>();
        packages.add(context.getPackageName());
        List<ComponentName> admins = context.getSystemService(DevicePolicyManager.class).getActiveAdmins();
        if (admins != null) {
            for (ComponentName admin : admins) packages.add(admin.getPackageName());
        }
        for (AccessibilityServiceInfo service : context.getSystemService(AccessibilityManager.class)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            packages.add(service.getResolveInfo().serviceInfo.packageName);
        }
        String input = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName keyboard = input == null ? null : ComponentName.unflattenFromString(input);
        if (keyboard != null) packages.add(keyboard.getPackageName());
        String vpn = Settings.Secure.getString(context.getContentResolver(), "always_on_vpn_app");
        if (vpn != null) packages.add(vpn);
        return packages;
    }
}
