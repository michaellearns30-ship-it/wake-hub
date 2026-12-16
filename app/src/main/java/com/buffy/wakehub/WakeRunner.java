package com.buffy.wakehub;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;

import com.buffy.wakehub.core.FreebuffPlan;
import com.buffy.wakehub.core.OpenPlan;
import com.buffy.wakehub.core.Target;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs the wake list on the phone and records what happened. */
public final class WakeRunner {
    public static final String SOURCE_BUTTON = "button";
    public static final String SOURCE_TELEGRAM = "telegram";
    public static final String CHANNEL_LISTENER = "listener";
    public static final String CHANNEL_WAKE = "wake_events";
    private static final int WAKE_NOTIFICATION_BASE = 4100;
    private static final long OPEN_GAP_MS = 900L;
    private static final Object LOCK = new Object();
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();

    private WakeRunner() {}

    private static final class Result {
        final Target target;
        final boolean ok;
        final String message;

        Result(Target target, boolean ok, String message) {
            this.target = target;
            this.ok = ok;
            this.message = message;
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", target.id);
                o.put("name", target.name);
                o.put("type", target.type);
                o.put("ok", ok);
                o.put("message", message);
            } catch (JSONException ignored) {
                // These are simple string and boolean values; this cannot fail.
            }
            return o;
        }
    }

    public static void wakeAsync(Context c, String filter, String source, Runnable done) {
        final Context app = c.getApplicationContext();
        POOL.execute(() -> {
            try {
                wakeNowSync(app, filter, source);
            } finally {
                if (done != null) done.run();
            }
        });
    }

    /**
     * Runs now, one wake at a time. Safe to call from the Telegram worker or a
     * background thread. Returns a plain multi-line summary for a Telegram reply.
     */
    public static String wakeNowSync(Context c, String filter, String source) {
        return wakeNowSync(c, filter, "", source);
    }

    public static String wakeNowSync(Context c, String filter, String message, String source) {
        synchronized (LOCK) {
            Context app = c.getApplicationContext();
            String cleanMessage = Target.clean(message);
            long now = System.currentTimeMillis();
            String time = formatTime(now);
            String cleanFilter = Target.clean(filter);
            boolean all = cleanFilter.isEmpty() || cleanFilter.equalsIgnoreCase("all");

            List<Target> allTargets = Store.targets(app);
            List<Target> selected = Target.select(allTargets, all ? "all" : cleanFilter);
            JSONArray results = new JSONArray();
            List<String> lines = new ArrayList<>();
            int okCount = 0;

            for (int i = 0; i < selected.size(); i++) {
                Target target = selected.get(i);
                Result r = execute(app, target, cleanMessage, source);
                if (r.ok) okCount++;
                results.put(r.toJson());
                lines.add((r.ok ? "✓ " : "✗ ") + target.name + " — " + r.message);
                if (r.ok && Target.TYPE_OPEN.equals(target.type) && i < selected.size() - 1) {
                    sleep(OPEN_GAP_MS);
                }
            }

            String summary;
            String reply;
            if (selected.isEmpty()) {
                if (all) {
                    summary = allTargets.isEmpty() ? "No targets are set up yet." : "No targets are switched on.";
                } else {
                    summary = "No enabled target matches \"" + cleanFilter + "\".";
                }
                reply = summary;
            } else {
                summary = "Woken " + okCount + " of " + selected.size() + " at " + time + ".";
                StringBuilder b = new StringBuilder(summary);
                for (String line : lines) b.append('\n').append(line);
                reply = b.toString();
            }

            try {
                JSONObject wake = new JSONObject();
                wake.put("at", now);
                wake.put("time", time);
                wake.put("source", source == null ? SOURCE_BUTTON : source);
                wake.put("filter", all ? "all" : cleanFilter);
                wake.put("summary", summary);
                wake.put("okCount", okCount);
                wake.put("total", selected.size());
                wake.put("results", results);
                Store.setLastWake(app, wake.toString());
            } catch (JSONException ignored) {
                // The summary text still goes back to the caller.
            }
            return reply;
        }
    }

    /** Plain text reply for the Telegram "status" command. */
    public static String statusSummary(Context c) {
        Context app = c.getApplicationContext();
        StringBuilder b = new StringBuilder("Wake Hub is listening.\n");
        List<Target> targets = Store.targets(app);
        List<String> enabled = new ArrayList<>();
        for (Target t : targets) if (t.enabled) enabled.add(t.name);

        String raw = Store.lastWake(app);
        if (raw != null) {
            try {
                JSONObject wake = new JSONObject(raw);
                b.append("Last wake: ").append(wake.optString("summary", "none yet."));
                b.append(" (").append(sourceLabel(wake.optString("source", ""))).append(")\n");
            } catch (JSONException e) {
                b.append("Last wake: unknown.\n");
            }
        } else {
            b.append("Last wake: none yet.\n");
        }
        b.append("Switched on: ").append(enabled.isEmpty() ? "none" : join(enabled, ", ")).append('.');
        b.append("\nFreebuff helper: ").append(Phone.accessibilityEnabled(app) ? "on." : "off.");
        return b.toString();
    }

    private static Result execute(Context c, Target t, String message, String source) {
        try {
            switch (t.type) {
                case Target.TYPE_NOTIFY:
                    return showNotification(c, t);
                case Target.TYPE_OPEN:
                    return openApp(c, t, source);
                case Target.TYPE_GITSYNC:
                    return pokeGitSync(c, t);
                case Target.TYPE_TASKER:
                    return runTasker(c, t);
                case Target.TYPE_BROADCAST:
                    return sendBroadcastIntent(c, t);
                case Target.TYPE_FREEBUFF:
                    return sendToFreebuff(c, t, message, source);
                default:
                    return new Result(t, false, "Unknown action type.");
            }
        } catch (Exception e) {
            return new Result(t, false, "Could not run: " + shortError(e));
        }
    }

    private static Result showNotification(Context c, Target t) {
        if (!Phone.notificationsAllowed(c)) {
            return new Result(t, false, "Allow notifications first.");
        }
        ensureChannels(c);
        String message = t.value.isEmpty() ? "Wake Hub woke at " + formatTime(System.currentTimeMillis()) + "." : t.value;
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(c, CHANNEL_WAKE)
                .setSmallIcon(R.drawable.ic_stat_wake)
                .setContentTitle(t.name)
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis())
                .setColor(0xFFFFB24A)
                .setCategory(Notification.CATEGORY_REMINDER);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return new Result(t, false, "No notification service on this phone.");
        nm.notify(WAKE_NOTIFICATION_BASE + Math.abs(t.id.hashCode() % 800), b.build());
        return new Result(t, true, "Notification shown.");
    }

    private static Result openApp(Context c, Target t, String source) {
        // Do not trust a package check before launching. Android can hide other
        // apps from us, so we try every route, in order, and report what happened.
        final PackageManager pm = c.getPackageManager();
        final String pkg = t.value;
        final String deepLink = t.extra;
        Intent launch = null;
        try {
            launch = pm.getLaunchIntentForPackage(pkg);
        } catch (Exception ignored) {
            // No launch intent is fine; the other routes can still work.
        }
        final Intent launchIntent = launch;
        final ResolveInfo launcher = launcherActivity(pm, pkg);
        boolean visible = Phone.packageInstalled(c, pkg);
        OpenPlan.Info info = new OpenPlan.Info(visible, launchIntent != null, launcher != null);
        boolean background = !SOURCE_BUTTON.equals(source);
        OpenPlan.Outcome outcome = OpenPlan.run(pkg, deepLink, info, background, step -> {
            Intent intent;
            switch (step.kind) {
                case OpenPlan.STEP_DEEP_LINK:
                    intent = new Intent(Intent.ACTION_VIEW, Uri.parse(deepLink));
                    intent.setPackage(pkg);
                    break;
                case OpenPlan.STEP_LAUNCH_INTENT:
                    if (launchIntent == null) throw new IllegalStateException("No launch intent");
                    intent = new Intent(launchIntent);
                    break;
                case OpenPlan.STEP_EXPLICIT_ACTIVITY:
                    if (launcher == null || launcher.activityInfo == null) {
                        throw new IllegalStateException("No launch activity");
                    }
                    intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.setClassName(launcher.activityInfo.packageName, launcher.activityInfo.name);
                    break;
                case OpenPlan.STEP_STANDARD_SCHEME:
                    intent = new Intent(Intent.ACTION_VIEW, Uri.parse(OpenPlan.TELEGRAM_LINK));
                    intent.setPackage(pkg);
                    break;
                case OpenPlan.STEP_PACKAGE_INTENT:
                default:
                    intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.setPackage(pkg);
                    break;
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            c.startActivity(intent);
        });
        if (outcome.ok) {
            return new Result(t, true, OpenPlan.successText(outcome.step));
        }
        return new Result(t, false, OpenPlan.failureText(outcome.detail, background, Phone.overlayAllowed(c)));
    }

    private static ResolveInfo launcherActivity(PackageManager pm, String pkg) {
        if (pm == null || pkg == null || pkg.trim().isEmpty()) return null;
        try {
            Intent query = new Intent(Intent.ACTION_MAIN);
            query.addCategory(Intent.CATEGORY_LAUNCHER);
            query.setPackage(pkg);
            List<ResolveInfo> list = pm.queryIntentActivities(query, 0);
            if (list == null) return null;
            for (ResolveInfo ri : list) {
                if (ri != null && ri.activityInfo != null) return ri;
            }
        } catch (Exception ignored) {
            // Android did not show us a launcher activity.
        }
        return null;
    }

    /** Dry test for the Check button. It does not open the app. */
    public static JSONObject checkOpen(Context c, String rawPackage) {
        Context app = c.getApplicationContext();
        String pkg = Target.clean(rawPackage);
        JSONObject out = new JSONObject();
        try {
            PackageManager pm = app.getPackageManager();
            boolean visible = false;
            String path = "not found";
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, 0);
                visible = true;
                if (pi.applicationInfo != null) {
                    String dir = pi.applicationInfo.sourceDir;
                    if (dir == null || dir.trim().isEmpty()) dir = pi.applicationInfo.publicSourceDir;
                    if (dir != null && !dir.trim().isEmpty()) path = dir.trim();
                }
            } catch (Exception ignored) {
                // The package is not visible to Wake Hub.
            }

            Intent launch = null;
            try {
                launch = pm.getLaunchIntentForPackage(pkg);
            } catch (Exception ignored) {
                // No launch intent.
            }
            boolean hasLaunchIntent = launch != null;
            String launchActivity = "none";
            if (hasLaunchIntent && launch.getComponent() != null) {
                launchActivity = launch.getComponent().getClassName();
            }
            ResolveInfo launcher = launcherActivity(pm, pkg);
            if (launcher != null && launcher.activityInfo != null) {
                launchActivity = launcher.activityInfo.name;
            }

            boolean overlay = Phone.overlayAllowed(app);
            List<String> others = telegramPackages(pm, pkg);
            List<String> lines = OpenPlan.checkLines(
                    pkg, visible, path, launchActivity, hasLaunchIntent, overlay, others);

            out.put("package", pkg);
            out.put("visible", visible);
            out.put("path", path);
            out.put("launchActivity", launchActivity);
            out.put("launchIntent", hasLaunchIntent);
            out.put("overlay", overlay);
            JSONArray arr = new JSONArray();
            for (String line : lines) arr.put(line);
            out.put("lines", arr);
            JSONArray otherArr = new JSONArray();
            for (String other : others) otherArr.put(other);
            out.put("otherPackages", otherArr);
        } catch (JSONException ignored) {
            // These are simple strings and booleans.
        }
        return out;
    }

    private static List<String> telegramPackages(PackageManager pm, String checked) {
        List<String> out = new ArrayList<>();
        try {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            if (apps != null) {
                for (ApplicationInfo ai : apps) {
                    if (ai == null || ai.packageName == null) continue;
                    String p = ai.packageName;
                    if (p.equals(checked)) continue;
                    if (OpenPlan.looksLikeTelegram(p)) out.add(p);
                }
            }
            Collections.sort(out);
            if (out.size() > 8) out = new ArrayList<>(out.subList(0, 8));
        } catch (Exception ignored) {
            // The phone did not list its apps.
        }
        return out;
    }

    private static Result sendToFreebuff(Context c, Target t, String message, String source) {
        String pkg = t.value.isEmpty() ? FreebuffPlan.PACKAGE : t.value;
        String words = FreebuffPlan.resolveWords(message, t.extra);
        if (!words.isEmpty() && !FreebuffAccessibilityService.isConnected()) {
            return new Result(t, false,
                    "Could not send. Turn on the Wake Hub helper in Accessibility settings.");
        }
        Result opened = openApp(c,
                new Target(t.id, t.name, Target.TYPE_OPEN, pkg, "", true), source);
        if (!opened.ok) return new Result(t, false, opened.message);
        if (words.isEmpty()) {
            return new Result(t, true, "Opened Freebuff. No words to send.");
        }
        FreebuffAccessibilityService.Delivery delivery =
                FreebuffAccessibilityService.deliver(pkg, words);
        if (delivery.ok) return new Result(t, true, delivery.message);
        return new Result(t, false, "Could not send. " + delivery.message);
    }

    private static Result pokeGitSync(Context c, Target t) {
        if (!Phone.packageInstalled(c, Phone.GITSYNC_PACKAGE)) {
            return new Result(t, false, "GitSync is not installed.");
        }
        Intent intent = new Intent("INTENT_SYNC");
        intent.setClassName(Phone.GITSYNC_PACKAGE, Phone.GITSYNC_PACKAGE + ".GitSyncService");
        if (!t.value.isEmpty()) {
            try {
                intent.putExtra("index", Integer.parseInt(t.value));
            } catch (NumberFormatException e) {
                return new Result(t, false, "Repo number must be 0, 1, 2 and so on.");
            }
        }
        if (!t.extra.isEmpty()) intent.putExtra("message", t.extra);
        try {
            c.startService(intent);
        } catch (IllegalStateException e) {
            return new Result(t, false, "Android blocked the background sync start. Open Wake Hub and tap Wake all.");
        }
        return new Result(t, true, "Sync request sent to GitSync.");
    }

    private static Result sendBroadcastIntent(Context c, Target t) {
        Intent intent = new Intent(t.value);
        if (!t.extra.isEmpty()) intent.setPackage(t.extra);
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        c.sendBroadcast(intent);
        return new Result(t, true, "Broadcast sent.");
    }

    private static Result runTasker(Context c, Target t) {
        String tasker = Phone.taskerPackage(c);
        if (tasker == null) return new Result(t, false, "Tasker is not installed.");

        Intent intent = new Intent("net.dinglisch.android.tasker.ACTION_TASK");
        intent.setPackage(tasker);
        intent.setData(Uri.parse("id:" + (System.currentTimeMillis() ^ t.id.hashCode() ^ (long) (Math.random() * 1_000_000))));
        intent.putExtra("version_number", "1.1");
        intent.putExtra("task_name", t.value);
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);

        List<ResolveInfo> receivers = c.getPackageManager().queryBroadcastReceivers(intent, 0);
        if (receivers == null || receivers.isEmpty()) {
            return new Result(t, false, "Tasker is installed, but it is not taking outside tasks. Turn on Preferences > Misc > Allow External Access.");
        }
        c.sendBroadcast(intent);
        return new Result(t, true, "Sent task \"" + t.value + "\" to Tasker.");
    }

    public static void ensureChannels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel listener = new NotificationChannel(
                CHANNEL_LISTENER, "Phone listener", NotificationManager.IMPORTANCE_LOW);
        listener.setDescription("Shows that Wake Hub is running.");
        listener.setShowBadge(false);
        nm.createNotificationChannel(listener);

        NotificationChannel wake = new NotificationChannel(
                CHANNEL_WAKE, "Wake events", NotificationManager.IMPORTANCE_HIGH);
        wake.setDescription("Wake notifications and results from your list.");
        nm.createNotificationChannel(wake);
    }

    static Notification buildListenerNotification(Context c, String status, String detail) {
        ensureChannels(c);
        String title;
        switch (status == null ? "" : status) {
            case "listening":
                title = "Wake Hub is listening";
                break;
            case "waiting":
                title = "Wake Hub is waiting for your text";
                break;
            case "offline":
                title = "Wake Hub is offline";
                break;
            case "error":
                title = "Wake Hub needs attention";
                break;
            case "starting":
                title = "Wake Hub is starting";
                break;
            default:
                title = "Wake Hub";
                break;
        }
        String text = detail == null || detail.isEmpty() ? "Ready for a wake." : detail;
        Intent open = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(c, CHANNEL_LISTENER)
                .setSmallIcon(R.drawable.ic_stat_wake)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setColor(0xFFFFB24A)
                .setCategory(Notification.CATEGORY_SERVICE);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    private static String shortError(Throwable e) {
        String m = e.getMessage();
        if (m == null || m.trim().isEmpty()) return e.getClass().getSimpleName();
        if (m.length() > 100) m = m.substring(0, 97) + "...";
        return m;
    }

    private static String sourceLabel(String source) {
        if (SOURCE_TELEGRAM.equals(source)) return "from Telegram";
        if (SOURCE_BUTTON.equals(source)) return "from the button";
        return source == null || source.isEmpty() ? "unknown source" : source;
    }

    public static String formatTime(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(millis));
    }

    private static String join(List<String> items, String sep) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) b.append(sep);
            b.append(items.get(i));
        }
        return b.toString();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
