package com.buffy.wakehub.core;

import java.util.Locale;

/**
 * Plain rules for sending wake words to Freebuff. No Android code here, so the
 * word choice, send-label matching and result text can be tested directly.
 */
public final class FreebuffPlan {
    public static final String PACKAGE = "com.freebuff.app";
    public static final int MAX_WORDS = 300;

    private FreebuffPlan() {}

    /** Wake words win. If there are none, use the target's default words. */
    public static String resolveWords(String wakeWords, String fallback) {
        String w = clean(wakeWords);
        if (!w.isEmpty()) return limit(w);
        return limit(clean(fallback));
    }

    /** One line, single spaces, trimmed. */
    public static String clean(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    /** Short text for a wake report line. */
    public static String sentText(String words) {
        return "Sent to Freebuff: " + limit(clean(words));
    }

    /**
     * True when a label looks like a Send button. Accepts button text and
     * descriptions like "Send", "Send message", "send_button" and "btn_send".
     */
    public static boolean isSendHint(String raw) {
        String s = clean(raw).toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return false;
        int slash = s.lastIndexOf('/');
        if (slash >= 0) s = s.substring(slash + 1);
        int colon = s.lastIndexOf(':');
        if (colon >= 0) s = s.substring(colon + 1);
        s = s.replace('-', '_').replace(' ', '_');
        if (s.equals("send") || s.equals("submit")) return true;
        if (s.startsWith("send_") || s.endsWith("_send")) return true;
        if (s.startsWith("submit_") || s.endsWith("_submit")) return true;
        if (s.contains("sendmessage") || s.contains("sendbutton")
                || s.contains("submitbutton")) return true;
        return false;
    }

    /** Class names that hold typed text in Android apps. */
    public static boolean looksEditableClass(String className) {
        if (className == null) return false;
        String c = className.toLowerCase(Locale.ROOT);
        return c.contains("edittext") || c.contains("textfield")
                || c.contains("autocompletetextview");
    }

    private static String limit(String text) {
        if (text == null) return "";
        String t = text.trim();
        if (t.length() > MAX_WORDS) {
            return t.substring(0, MAX_WORDS - 3).trim() + "...";
        }
        return t;
    }
}
