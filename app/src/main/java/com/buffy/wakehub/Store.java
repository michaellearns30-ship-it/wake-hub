package com.buffy.wakehub;

import android.content.Context;
import android.content.SharedPreferences;

import com.buffy.wakehub.core.OpenPlan;
import com.buffy.wakehub.core.Target;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Everything private stays in this app's own storage on the phone. */
public final class Store {
    private static final String PREFS = "wake_hub";
    private static final String K_TOKEN = "token";
    private static final String K_ENABLED = "enabled";
    private static final String K_LINKED_CHAT = "linked_chat";
    private static final String K_BOT_USERNAME = "bot_username";
    private static final String K_OFFSET = "update_offset";
    private static final String K_STATUS = "status";
    private static final String K_DETAIL = "detail";
    private static final String K_LAST_POLL = "last_poll";
    private static final String K_TARGETS = "targets_json";
    private static final String K_LAST_WAKE = "last_wake_json";
    private static final String K_LAST_TEAM_WAKE = "last_team_wake_json";
    private static final String K_TEAM_SENT = "team_sent_ids";

    private Store() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String token(Context c) {
        return prefs(c).getString(K_TOKEN, "");
    }

    /** New token means a new bot: forget the old chat link and poll position. */
    public static void setToken(Context c, String token) {
        String t = Target.clean(token);
        prefs(c).edit()
                .putString(K_TOKEN, t)
                .putLong(K_LINKED_CHAT, 0)
                .putString(K_BOT_USERNAME, "")
                .putLong(K_OFFSET, 0)
                .putLong(K_LAST_POLL, 0)
                .putString(K_STATUS, t.isEmpty() ? "stopped" : "starting")
                .putString(K_DETAIL, t.isEmpty() ? "Add your Telegram bot token." : "Starting the phone listener…")
                .apply();
    }

    public static boolean enabled(Context c) {
        return prefs(c).getBoolean(K_ENABLED, true);
    }

    public static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean(K_ENABLED, on).apply();
    }

    public static long linkedChat(Context c) {
        return prefs(c).getLong(K_LINKED_CHAT, 0);
    }

    public static void setLinkedChat(Context c, long chatId) {
        prefs(c).edit().putLong(K_LINKED_CHAT, chatId).apply();
    }

    public static String botUsername(Context c) {
        return prefs(c).getString(K_BOT_USERNAME, "");
    }

    public static void setBotUsername(Context c, String username) {
        prefs(c).edit().putString(K_BOT_USERNAME, username == null ? "" : username).apply();
    }

    public static long offset(Context c) {
        return prefs(c).getLong(K_OFFSET, 0);
    }

    public static void setOffset(Context c, long offset) {
        prefs(c).edit().putLong(K_OFFSET, offset).apply();
    }

    public static String status(Context c) {
        return prefs(c).getString(K_STATUS, "stopped");
    }

    public static String detail(Context c) {
        return prefs(c).getString(K_DETAIL, "");
    }

    public static void setStatus(Context c, String status, String detail) {
        prefs(c).edit()
                .putString(K_STATUS, status == null ? "stopped" : status)
                .putString(K_DETAIL, detail == null ? "" : detail)
                .apply();
    }

    public static long lastPollAt(Context c) {
        return prefs(c).getLong(K_LAST_POLL, 0);
    }

    public static void setLastPollAt(Context c, long at) {
        prefs(c).edit().putLong(K_LAST_POLL, at).apply();
    }

    public static List<Target> targets(Context c) {
        String raw = prefs(c).getString(K_TARGETS, null);
        if (raw == null) return defaultTargets(c);
        try {
            return Target.listFromJson(raw);
        } catch (Exception e) {
            return defaultTargets(c);
        }
    }

    private static List<Target> defaultTargets(Context c) {
        boolean standard = Phone.packageInstalled(c, OpenPlan.TELEGRAM_PACKAGE);
        boolean web = Phone.packageInstalled(c, OpenPlan.TELEGRAM_PACKAGE_WEB);
        return Target.defaults(OpenPlan.pickTelegramPackage(standard, web));
    }

    public static void saveTargets(Context c, List<Target> targets) {
        if (targets.size() > Target.MAX_TARGETS) {
            throw new IllegalArgumentException("Keep the list to " + Target.MAX_TARGETS + " targets or fewer.");
        }
        Set<String> ids = new HashSet<>();
        for (Target t : targets) {
            String error = t.validate();
            if (error != null) throw new IllegalArgumentException(error);
            if (!ids.add(t.id)) throw new IllegalArgumentException("Two targets have the same id. Remove one and add it again.");
        }
        try {
            prefs(c).edit().putString(K_TARGETS, Target.listToJson(targets)).apply();
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not save the list.");
        }
    }

    public static String lastWake(Context c) {
        return prefs(c).getString(K_LAST_WAKE, null);
    }

    public static void setLastWake(Context c, String json) {
        prefs(c).edit().putString(K_LAST_WAKE, json).apply();
    }

    public static String lastTeamWake(Context c) {
        return prefs(c).getString(K_LAST_TEAM_WAKE, null);
    }

    public static void setLastTeamWake(Context c, String json) {
        prefs(c).edit().putString(K_LAST_TEAM_WAKE, json).apply();
    }

    /**
     * Ids this phone already sent. This is a local safety net for the rare case
     * where the shared row could not be marked done right after a send.
     */
    public static Set<String> teamSentIds(Context c) {
        return new HashSet<>(prefs(c).getStringSet(K_TEAM_SENT, new HashSet<>()));
    }

    public static void addTeamSentId(Context c, String id) {
        if (id == null || id.trim().isEmpty()) return;
        Set<String> ids = teamSentIds(c);
        if (ids.size() > 200) {
            Set<String> trimmed = new HashSet<>();
            int skip = ids.size() - 150;
            for (String item : ids) {
                if (skip-- > 0) continue;
                trimmed.add(item);
            }
            ids = trimmed;
        }
        ids.add(id.trim());
        prefs(c).edit().putStringSet(K_TEAM_SENT, ids).apply();
    }
}
