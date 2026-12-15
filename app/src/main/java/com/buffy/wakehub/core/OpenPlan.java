package com.buffy.wakehub.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The order Wake Hub tries to open another app, and the words it reports.
 * Pure Java so the order and the error text can be tested without a phone.
 */
public final class OpenPlan {
    public static final int STEP_DEEP_LINK = 0;
    public static final int STEP_LAUNCH_INTENT = 1;
    public static final int STEP_PACKAGE_INTENT = 2;

    public static final class Step {
        public final int kind;
        public final String label;

        Step(int kind, String label) {
            this.kind = kind;
            this.label = label;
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

    /**
     * Deep link first if set, then the package launch intent, then a plain
     * intent with the package name. The launch intent is left out when the
     * phone did not give us one, but the last try still runs.
     */
    public static List<Step> steps(String pkg, String deepLink, boolean hasLaunchIntent) {
        List<Step> out = new ArrayList<>();
        if (!Target.clean(deepLink).isEmpty()) {
            out.add(new Step(STEP_DEEP_LINK, "the deep link"));
        }
        if (Target.clean(pkg).isEmpty()) return out;
        if (hasLaunchIntent) {
            out.add(new Step(STEP_LAUNCH_INTENT, "the launch intent"));
        }
        out.add(new Step(STEP_PACKAGE_INTENT, "the package intent"));
        return out;
    }

    /** Try each step in order. The first one that starts wins. */
    public static Outcome run(String pkg, String deepLink, boolean hasLaunchIntent, Starter starter) {
        List<Step> plan = steps(pkg, deepLink, hasLaunchIntent);
        if (plan.isEmpty()) return new Outcome(false, null, "No app package was set.");
        String detail = "Android did not start the app.";
        for (Step step : plan) {
            try {
                starter.start(step);
                return new Outcome(true, step, "");
            } catch (Exception e) {
                detail = plainError(e);
            }
        }
        return new Outcome(false, null, detail);
    }

    /** Short plain words for a failed launch. */
    public static String plainError(Throwable e) {
        if (e == null) return "Android did not start the app.";
        String name = e.getClass().getSimpleName();
        if (name.endsWith("ActivityNotFoundException")) {
            return "No screen in that app accepted the request.";
        }
        if (name.endsWith("SecurityException")) {
            return "Android blocked the launch.";
        }
        String m = e.getMessage();
        if (m == null || m.trim().isEmpty()) return "Android did not start the app.";
        m = m.trim();
        if (m.length() > 80) m = m.substring(0, 77) + "...";
        return m;
    }

    /** The line for one item in the wake report when it worked. */
    public static String successText(Step step) {
        return "Working. Opened with " + step.label + ".";
    }

    /** The line for one item in the wake report when it failed. */
    public static String failureText(String detail, boolean fromBackground, boolean overlayAllowed) {
        if (fromBackground && !overlayAllowed) {
            return "Could not open. Allow \"Display over other apps\" for Wake Hub.";
        }
        String reason = detail == null || detail.trim().isEmpty()
                ? "Android did not start the app." : detail.trim();
        return "Could not open. " + reason;
    }
}
