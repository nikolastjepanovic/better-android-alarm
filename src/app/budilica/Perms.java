package app.budilica;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.Locale;

final class Perms {
    private Perms() {}

    static boolean notifications(Context c) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = Notifs.nm(c);
        if (Build.VERSION.SDK_INT >= 24 && !nm.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT < 26) return true;
        Notifs.ensureChannels(c);
        NotificationChannel ch = nm.getNotificationChannel(Notifs.CH_RING);
        return ch == null || ch.getImportance() >= NotificationManager.IMPORTANCE_HIGH;
    }

    static boolean exact(Context c) {
        return Scheduler.canExact(c);
    }

    static boolean fullScreen(Context c) {
        return Build.VERSION.SDK_INT < 34 || Notifs.nm(c).canUseFullScreenIntent();
    }

    static boolean battery(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true; // Doze ne postoji prije Androida 6
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    static boolean overlay(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true; // dozvola se daje kod instalacije
        return Settings.canDrawOverlays(c);
    }

    static boolean criticalOk(Context c) {
        return notifications(c) && exact(c) && fullScreen(c);
    }

    private static Uri pkg(Context c) {
        return Uri.parse("package:" + c.getPackageName());
    }

    private static boolean tryStart(Activity a, Intent i) {
        try {
            a.startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void openAppSettings(Activity a) {
        tryStart(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(a)));
    }

    static void fixNotifications(Activity a) {
        if (Build.VERSION.SDK_INT >= 33
                && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !Store.getFlag(a, "askedNotif")) {
            Store.setFlag(a, "askedNotif", true);
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, a.getPackageName());
            if (tryStart(a, i)) return;
        }
        openAppSettings(a);
    }

    static void fixExact(Activity a) {
        if (Build.VERSION.SDK_INT >= 31) {
            if (tryStart(a, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(a)))) return;
        }
        openAppSettings(a);
    }

    static void fixFullScreen(Activity a) {
        if (Build.VERSION.SDK_INT >= 34) {
            if (tryStart(a, new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg(a)))) return;
        }
        openAppSettings(a);
    }

    static void fixBattery(Activity a) {
        if (tryStart(a, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(a)))) return;
        if (tryStart(a, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return;
        openAppSettings(a);
    }

    static void fixOverlay(Activity a) {
        if (tryStart(a, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg(a)))) return;
        openAppSettings(a);
    }

    /** Proizvođači koji imaju dodatnu "Autostart" zabranu. */
    static boolean hasAutostart() {
        String m = Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") || m.contains("oppo")
                || m.contains("realme") || m.contains("oneplus") || m.contains("vivo") || m.contains("iqoo")
                || m.contains("huawei") || m.contains("honor") || m.contains("asus") || m.contains("letv")
                || m.contains("meizu");
    }

    static void openAutostart(Activity a) {
        String[][] comps = {
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
                {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
                {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
                {"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity"},
                {"com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"},
                {"com.meizu.safe", "com.meizu.safe.security.SHOW_APPSEC"},
        };
        for (String[] cmp : comps) {
            Intent i = new Intent().setComponent(new ComponentName(cmp[0], cmp[1]))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryStart(a, i)) return;
        }
        openAppSettings(a);
    }
}
