package com.buffy.wakehub;

import android.Manifest;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.List;

/** Small checks about the phone and the apps on it. */
public final class Phone {
    public static final String GITSYNC_PACKAGE = "com.viscouspot.gitsync";
    public static final String TELEGRAM_PACKAGE = "org.telegram.messenger";
    private static final String[] TASKER_PACKAGES = {
            "net.dinglisch.android.taskerm",
            "net.dinglisch.android.tasker",
            "net.dinglisch.android.taskercupcake"
    };

    private Phone() {}

    public static boolean notificationsAllowed(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            return c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    public static boolean overlayAllowed(Context c) {
        return Settings.canDrawOverlays(c);
    }

    public static boolean batteryIgnored(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    /** True when the Freebuff helper service is switched on and connected. */
    public static boolean accessibilityEnabled(Context c) {
        if (FreebuffAccessibilityService.isConnected()) return true;
        try {
            int enabled = Settings.Secure.getInt(c.getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED, 0);
            if (enabled != 1) return false;
            String list = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (list == null) return false;
            String full = new ComponentName(c, FreebuffAccessibilityService.class).flattenToString();
            String shortName = c.getPackageName() + "/."
                    + FreebuffAccessibilityService.class.getSimpleName();
            for (String item : list.split(":")) {
                String s = item.trim();
                if (s.equalsIgnoreCase(full) || s.equalsIgnoreCase(shortName)) return true;
            }
        } catch (Exception ignored) {
            // The phone did not share the accessibility setting.
        }
        return false;
    }

    /** True when Android allows Wake Hub to read notifications from ntfy. */
    public static boolean notificationAccessEnabled(Context c) {
        if (NtfyWakeListener.isConnected()) return true;
        try {
            String list = Settings.Secure.getString(c.getContentResolver(),
                    "enabled_notification_listeners");
            if (list == null || list.isEmpty()) return false;
            String full = new ComponentName(c, NtfyWakeListener.class).flattenToString();
            String shortName = c.getPackageName() + "/."
                    + NtfyWakeListener.class.getSimpleName();
            for (String item : list.split(":")) {
                String s = item.trim();
                if (s.equalsIgnoreCase(full) || s.equalsIgnoreCase(shortName)) return true;
            }
        } catch (Exception ignored) {
            // The phone did not share the notification access setting.
        }
        return false;
    }

    public static boolean packageInstalled(Context c, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return false;
        try {
            c.getPackageManager().getPackageInfo(pkg.trim(), 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static String taskerPackage(Context c) {
        for (String pkg : TASKER_PACKAGES) {
            if (packageInstalled(c, pkg)) return pkg;
        }
        return null;
    }

    /**
     * True when this app can receive plain text through Android's share intent
     * (ACTION_SEND, text/plain). That hands the words straight to the app,
     * without the accessibility helper typing them.
     */
    public static boolean hasShareTarget(Context c, String pkg) {
        if (c == null || pkg == null || pkg.trim().isEmpty()) return false;
        String name = pkg.trim();
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.setPackage(name);
            PackageManager pm = c.getPackageManager();
            ResolveInfo best = pm.resolveActivity(send, PackageManager.MATCH_DEFAULT_ONLY);
            if (best != null && best.activityInfo != null && name.equals(best.activityInfo.packageName)) {
                return true;
            }
            List<ResolveInfo> list = pm.queryIntentActivities(send, 0);
            if (list == null) return false;
            for (ResolveInfo ri : list) {
                if (ri != null && ri.activityInfo != null && name.equals(ri.activityInfo.packageName)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
            // The phone could not answer the share query.
        }
        return false;
    }
}
