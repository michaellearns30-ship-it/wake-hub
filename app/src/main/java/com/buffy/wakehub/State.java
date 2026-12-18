package com.buffy.wakehub;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import com.buffy.wakehub.core.Target;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/** The single JSON object the phone screen polls. */
public final class State {
    private State() {}

    public static JSONObject build(Context c) {
        Context app = c.getApplicationContext();
        JSONObject root = new JSONObject();
        try {
            String token = Store.token(app);
            boolean enabled = Store.enabled(app);
            boolean running = WakeService.isRunning();

            String status;
            String detail;
            if (token.isEmpty()) {
                status = "no_token";
                detail = "Add your Telegram bot token to start.";
            } else if (!enabled) {
                status = "paused";
                detail = "The phone listener is off.";
            } else if (!running) {
                status = "starting";
                detail = "Starting the phone listener…";
            } else {
                status = Store.status(app);
                detail = Store.detail(app);
                if ("stopped".equals(status)) {
                    status = "starting";
                    detail = "Starting the phone listener…";
                }
            }

            boolean allowNotifications = Phone.notificationsAllowed(app);
            boolean allowOverlay = Phone.overlayAllowed(app);
            boolean allowBattery = Phone.batteryIgnored(app);
            boolean allowAccessibility = Phone.accessibilityEnabled(app);
            boolean allowNotificationAccess = Phone.notificationAccessEnabled(app);

            root.put("preview", false);
            root.put("version", versionName(app));
            root.put("tokenSet", !token.isEmpty());
            root.put("tokenHint", token.length() >= 4 ? "••••" + token.substring(token.length() - 4) : "");
            root.put("botUsername", Store.botUsername(app));
            root.put("linked", Store.linkedChat(app) != 0);
            root.put("enabled", enabled);
            root.put("serviceRunning", running);
            root.put("status", status);
            root.put("detail", detail);
            root.put("lastPollAt", Store.lastPollAt(app));

            JSONObject permissions = new JSONObject();
            permissions.put("notifications", allowNotifications);
            permissions.put("overlay", allowOverlay);
            permissions.put("battery", allowBattery);
            permissions.put("accessibility", allowAccessibility);
            permissions.put("notificationAccess", allowNotificationAccess);
            root.put("permissions", permissions);

            List<Target> targets = Store.targets(app);
            JSONArray targetArray = new JSONArray();
            boolean needsOverlay = false;
            boolean needsHelper = false;
            boolean needsTeamHelper = false;
            int enabledCount = 0;
            int teamCount = 0;
            for (Target t : targets) {
                JSONObject o = t.toJson();
                boolean ready;
                boolean shareRoute = false;
                String readiness;
                switch (t.type) {
                    case Target.TYPE_NOTIFY:
                        ready = allowNotifications;
                        readiness = ready ? "Ready" : "Notifications off";
                        break;
                    case Target.TYPE_OPEN:
                        // Wake Hub always tries to open the app. The package check
                        // is only a label; Android can hide other apps from us.
                        ready = true;
                        readiness = Phone.packageInstalled(app, t.value) ? "Installed" : "Will try to open";
                        break;
                    case Target.TYPE_GITSYNC:
                        ready = Phone.packageInstalled(app, Phone.GITSYNC_PACKAGE);
                        readiness = ready ? "GitSync installed" : "GitSync not installed";
                        break;
                    case Target.TYPE_TASKER:
                        ready = Phone.taskerPackage(app) != null;
                        readiness = ready ? "Tasker installed" : "Tasker not installed";
                        break;
                    case Target.TYPE_FREEBUFF:
                        ready = allowAccessibility;
                        readiness = ready ? "Helper on" : "Helper off";
                        break;
                    case Target.TYPE_TEAM:
                        boolean installed = Phone.packageInstalled(app, t.value);
                        shareRoute = installed && Phone.hasShareTarget(app, t.value);
                        ready = installed && (shareRoute || allowAccessibility);
                        if (!installed) readiness = "App not installed";
                        else if (shareRoute) readiness = "Installed · share route";
                        else if (allowAccessibility) readiness = "Installed · helper typing";
                        else readiness = "Installed · helper off";
                        o.put("shareRoute", shareRoute);
                        break;
                    case Target.TYPE_BROADCAST:
                    default:
                        ready = true;
                        readiness = "Ready";
                        break;
                }
                o.put("ready", ready);
                o.put("readiness", readiness);
                targetArray.put(o);
                if (t.enabled) {
                    if (Target.TYPE_TEAM.equals(t.type)) {
                        teamCount++;
                        if (Phone.packageInstalled(app, t.value) && !shareRoute && !allowAccessibility) {
                            needsTeamHelper = true;
                        }
                    } else {
                        enabledCount++;
                        if (Target.TYPE_OPEN.equals(t.type) && !allowOverlay) needsOverlay = true;
                        if (Target.TYPE_FREEBUFF.equals(t.type) && !allowAccessibility) needsHelper = true;
                    }
                }
            }
            root.put("targets", targetArray);
            root.put("enabledCount", enabledCount);
            root.put("teamCount", teamCount);
            root.put("needsOverlay", needsOverlay);
            root.put("needsHelper", needsHelper);
            root.put("needsTeamHelper", needsTeamHelper);

            String rawWake = Store.lastWake(app);
            if (rawWake != null) {
                try {
                    root.put("lastWake", new JSONObject(rawWake));
                } catch (JSONException e) {
                    root.put("lastWake", JSONObject.NULL);
                }
            } else {
                root.put("lastWake", JSONObject.NULL);
            }

            String rawTeamWake = Store.lastTeamWake(app);
            if (rawTeamWake != null) {
                try {
                    root.put("lastTeamWake", new JSONObject(rawTeamWake));
                } catch (JSONException e) {
                    root.put("lastTeamWake", JSONObject.NULL);
                }
            } else {
                root.put("lastTeamWake", JSONObject.NULL);
            }
        } catch (JSONException e) {
            try {
                root = new JSONObject();
                root.put("preview", false);
                root.put("status", "error");
                root.put("detail", "Could not read the phone state.");
                root.put("targets", new JSONArray());
                root.put("enabledCount", 0);
                root.put("teamCount", 0);
                root.put("lastWake", JSONObject.NULL);
                root.put("lastTeamWake", JSONObject.NULL);
            } catch (JSONException ignored) {
                // JSONObject cannot fail on these simple puts.
            }
        }
        return root;
    }

    public static String error(String message) {
        try {
            return new JSONObject().put("error", message == null ? "Something went wrong." : message).toString();
        } catch (JSONException e) {
            return "{\"error\":\"Something went wrong.\"}";
        }
    }

    private static String versionName(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
