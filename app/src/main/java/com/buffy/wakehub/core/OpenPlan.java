package com.buffy.wakehub.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The order Wake Hub tries to open another app, and the words it reports.
 * Pure Java so the order, error text and Check lines can be tested without a phone.
 */
public final class OpenPlan {
    public static final int STEP_DEEP_LINK = 0;
    public static final int STEP_LAUNCH_INTENT = 1;
    public static final int STEP_EXPLICIT_ACTIVITY = 2;
    public static final int STEP_STANDARD_SCHEME = 3;
    public static final int STEP_PACKAGE_INTENT = 4;

    public static final String TELEGRAM_PACKAGE = "org.telegram.messenger";
    public static final String TELEGRAM_PACKAGE_WEB = "org.telegram.messenger.web";
    public static final String TELEGRAM_LINK = "tg://";

    public static final class Step {
        public final int kind;
        public final String label;

        Step(int kind, String label) {
            this.kind = kind;
            this.label = label;
        }
    }

    /** What the phone can see about the package before Wake Hub tries to open it. */
    public static final class Info {
        public final boolean packageVisible;
        public final boolean hasLaunchIntent;
        public final boolean hasLauncherActivity;

        public Info(boolean packageVisible, boolean hasLaunchIntent, boolean hasLauncherActivity) {
            this.packageVisible = packageVisible;
            this.hasLaunchIntent = hasLaunchIntent;
            this.hasLauncherActivity = hasLauncherActivity;
        }
    }

    public interface Starter {
        /** Try one step. Throw if Android did not start it. */
        void start(Step step) throws Exception;
    }

    public static final class Outcome {
        public final boolean ok;
        public final Step step;
        public final String detail;

        Outcome(boolean ok, Step step, String detail) {
            this.ok = ok;
            this.step = step;
            this.detail = detail;
        }
    }

    private OpenPlan() {}

    /** Pick the first Telegram package the phone can see. Keep the standard name if neither is visible. */
    public static String pickTelegramPackage(boolean messengerVisible, boolean webVisible) {
        if (messengerVisible) return TELEGRAM_PACKAGE;
        if (webVisible) return TELEGRAM_PACKAGE_WEB;
        return TELEGRAM_PACKAGE;
    }

    /** True for Telegram and packages that look like Telegram (clones, beta builds). */
    public static boolean looksLikeTelegram(String pkg) {
        String p = Target.clean(pkg).toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return false;
        return p.equals(TELEGRAM_PACKAGE)
                || p.startsWith("org.telegram.")
                || p.contains("telegram")
                || p.equals("org.thunderdog.challegram");
    }

    /**
     * Deep link first if set, then the package launch intent, then the launcher
     * activity found by queryIntentActivities, then the tg:// link for Telegram
     * when the user did not set a deep link, then a plain intent with the package.
     * Steps the phone gave us no target for are left out.
     */
    public static List<Step> steps(String pkg, String deepLink, Info info) {
        List<Step> out = new ArrayList<>();
        String link = Target.clean(deepLink);
        if (!link.isEmpty()) {
            out.add(new Step(STEP_DEEP_LINK, "the deep link"));
        }
        String name = Target.clean(pkg);
        if (name.isEmpty()) return out;
        Info seen = info == null ? new Info(true, true, true) : info;
        if (seen.hasLaunchIntent) {
            out.add(new Step(STEP_LAUNCH_INTENT, "the launch intent"));
        }
        if (seen.hasLauncherActivity) {
            out.add(new Step(STEP_EXPLICIT_ACTIVITY, "the launcher activity"));
        }
        if (link.isEmpty() && looksLikeTelegram(name)) {
            out.add(new Step(STEP_STANDARD_SCHEME, "the tg:// link"));
        }
        out.add(new Step(STEP_PACKAGE_INTENT, "the package intent"));
        return out;
    }

    /** Try each step in order. The first one that starts wins. */
    public static Outcome run(String pkg, String deepLink, Info info, boolean fromBackground, Starter starter) {
        List<Step> plan = steps(pkg, deepLink, info);
        if (plan.isEmpty()) return new Outcome(false, null, "No app package was set.");

        String securityDetail = null;
        String otherDetail = null;
        String activityDetail = null;
        for (Step step : plan) {
            try {
                starter.start(step);
                return new Outcome(true, step, "");
            } catch (Exception e) {
                String d = plainError(e, step, info, pkg, fromBackground);
                if (d.startsWith("Blocked by Android") || d.startsWith("Android blocked")) {
                    if (securityDetail == null) securityDetail = d;
                } else if (d.startsWith("Package not visible") || d.startsWith("No launch activity")) {
                    if (activityDetail == null) activityDetail = d;
                } else if (otherDetail == null) {
                    otherDetail = d;
                }
            }
        }

        String name = Target.clean(pkg);
        Info seen = info == null ? new Info(true, false, false) : info;
        String detail;
        if (securityDetail != null) {
            detail = securityDetail;
        } else if (!seen.packageVisible && !seen.hasLaunchIntent && !seen.hasLauncherActivity) {
            detail = "Package not visible: Wake Hub cannot see " + name + ".";
        } else if (!seen.hasLaunchIntent && !seen.hasLauncherActivity) {
            detail = "No launch activity found for " + name + ".";
        } else if (otherDetail != null) {
            detail = otherDetail;
        } else if (activityDetail != null) {
            detail = activityDetail;
        } else {
            detail = "Android did not start the app.";
        }
        return new Outcome(false, null, detail);
    }

    /** Short plain words for a failed launch, with the real error. */
    public static String plainError(Throwable e, Step step, Info info, String pkg, boolean fromBackground) {
        if (e == null) return "Android did not start the app.";
        String name = e.getClass().getSimpleName();
        String raw = shortMessage(e.getMessage());
        String lower = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);

        if (name.endsWith("SecurityException")) {
            if (fromBackground || lower.contains("background")) {
                return "Blocked by Android (background start): SecurityException"
                        + (raw.isEmpty() ? "" : ": " + raw);
            }
            return "Android blocked the launch: SecurityException" + (raw.isEmpty() ? "" : ": " + raw);
        }

        if (name.endsWith("ActivityNotFoundException")) {
            Info seen = info;
            if (seen != null) {
                if (!seen.packageVisible && !seen.hasLaunchIntent && !seen.hasLauncherActivity) {
                    return "Package not visible: Wake Hub cannot see " + Target.clean(pkg) + ".";
                }
                if (!seen.hasLaunchIntent && !seen.hasLauncherActivity) {
                    return "No launch activity found for " + Target.clean(pkg) + ".";
                }
            }
            String where = step == null ? "" : " (" + step.label + ")";
            return "ActivityNotFoundException" + where + ": "
                    + (raw.isEmpty() ? "No Activity found to handle Intent" : raw);
        }

        if (raw.isEmpty()) return name + ": Android did not start the app.";
        return name + ": " + raw;
    }

    /** Kept for callers that only have an exception. */
    public static String plainError(Throwable e) {
        return plainError(e, null, null, "", false);
    }

    /** Plain lines for the Check button. This is a dry test and does not open the app. */
    public static List<String> checkLines(String pkg, boolean visible, String path,
                                          String launchActivity, boolean hasLaunchIntent,
                                          boolean overlay, List<String> telegramLikePackages) {
        String name = Target.clean(pkg);
        List<String> out = new ArrayList<>();
        out.add("Checked package: " + name);
        out.add("Package visible: " + (visible ? "yes" : "no"));
        String realPath = Target.clean(path);
        out.add("Package path: " + (visible && !realPath.isEmpty() ? realPath : "not found"));
        String activity = Target.clean(launchActivity);
        out.add("Launch activity: " + (!activity.isEmpty() ? activity : "none"));
        out.add("Launch intent: " + (hasLaunchIntent ? "yes" : "no"));
        out.add("Display over other apps: " + (overlay ? "on" : "off"));
        if (!visible) {
            out.add("Package not visible: Wake Hub cannot see " + name + ".");
            out.add("Wake Hub sees this package name: " + name);
            List<String> others = telegramLikePackages == null ? new ArrayList<>() : telegramLikePackages;
            out.add("Other Telegram-like packages visible: "
                    + (others.isEmpty() ? "none" : join(others, ", ")));
            out.add("Check the package name. A work profile or app clone may hide this app.");
        }
        return out;
    }

    /** The line for one item in the wake report when it worked. */
    public static String successText(Step step) {
        return "Working. Opened with " + step.label + ".";
    }

    /** The line for one item in the wake report when it failed. */
    public static String failureText(String detail, boolean fromBackground, boolean overlayAllowed) {
        String reason = detail == null || detail.trim().isEmpty()
                ? "Android did not start the app." : detail.trim();
        if (fromBackground && !overlayAllowed) {
            return "Could not open. " + reason
                    + " Also allow \"Display over other apps\" for Wake Hub.";
        }
        return "Could not open. " + reason;
    }

    private static String shortMessage(String message) {
        if (message == null) return "";
        String m = message.trim();
        if (m.length() > 90) m = m.substring(0, 87) + "...";
        return m;
    }

    private static String join(List<String> items, String sep) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) b.append(sep);
            b.append(items.get(i));
        }
        return b.toString();
    }
}
