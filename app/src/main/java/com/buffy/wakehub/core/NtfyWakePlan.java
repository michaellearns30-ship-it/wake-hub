package com.buffy.wakehub.core;

import java.util.List;

/**
 * Rules for the Buffy Bubble Wake button.
 *
 * Buffy Bubble publishes to ntfy topic bloodxcode-vault-9482 with the title
 * "Wake Buffy" and the body "Bubble: check bubble". Android notifications from
 * ntfy do not include the topic when a title is set, so the exact package and
 * title identify this wake. Other ntfy messages have other titles and are ignored.
 */
public final class NtfyWakePlan {
    public static final String PACKAGE = "io.heckel.ntfy";
    public static final String TOPIC = "bloodxcode-vault-9482";
    public static final String TITLE = "Wake Buffy";
    public static final String WAKE_TEXT = "check bubble";

    private NtfyWakePlan() {}

    /** True only for the ntfy notification with the exact Wake Buffy title. */
    public static boolean isWakeNotification(String packageName, String title) {
        return PACKAGE.equals(clean(packageName)) && TITLE.equals(clean(title));
    }

    /**
     * Finds the Send to Freebuff target for the Wake button. The built-in Buffy
     * target wins, then any enabled Freebuff target, then any Freebuff target.
     * If the list has none, use the built-in Freebuff target so the button works
     * without editing the list.
     */
    public static Target pickBuffyTarget(List<Target> targets) {
        Target builtIn = new Target("freebuff-send", "Buffy", Target.TYPE_FREEBUFF,
                FreebuffPlan.PACKAGE, "", true);
        if (targets == null) return builtIn;

        Target enabledId = null;
        Target enabledName = null;
        Target enabledAny = null;
        Target anyId = null;
        Target anyName = null;
        Target any = null;

        for (Target t : targets) {
            if (t == null || !Target.TYPE_FREEBUFF.equals(t.type)) continue;
            boolean isId = "freebuff-send".equalsIgnoreCase(clean(t.id));
            boolean isName = "Buffy".equalsIgnoreCase(clean(t.name));
            if (t.enabled) {
                if (isId && enabledId == null) enabledId = t;
                if (isName && enabledName == null) enabledName = t;
                if (enabledAny == null) enabledAny = t;
            }
            if (isId && anyId == null) anyId = t;
            if (isName && anyName == null) anyName = t;
            if (any == null) any = t;
        }

        if (enabledId != null) return enabledId;
        if (anyId != null) return anyId;
        if (enabledName != null) return enabledName;
        if (anyName != null) return anyName;
        if (enabledAny != null) return enabledAny;
        if (any != null) return any;
        return builtIn;
    }

    private static String clean(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }
}
