package com.buffy.wakehub.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * One entry in the "who gets woken" list.
 * Pure Java so it can be tested without Android.
 */
public final class Target {
    public static final String TYPE_NOTIFY = "notify";
    public static final String TYPE_OPEN = "open";
    public static final String TYPE_GITSYNC = "gitsync";
    public static final String TYPE_TASKER = "tasker";
    public static final String TYPE_BROADCAST = "broadcast";
    public static final String TYPE_FREEBUFF = "freebuff";
    public static final String TYPE_TEAM = "team";
    public static final int MAX_TARGETS = 20;
    public static final int MAX_NAME = 40;
    public static final int MAX_VALUE = 300;
    public static final int MAX_EXTRA = 300;

    private static final Pattern PACKAGE = Pattern.compile("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$");
    private static final Pattern ACTION = Pattern.compile("^[A-Za-z][A-Za-z0-9_.]{2,}$");
    private static final Pattern REPO_INDEX = Pattern.compile("^[0-9]{1,3}$");

    public final String id;
    public final String name;
    public final String type;
    public final String value;
    public final String extra;
    public final boolean enabled;

    public Target(String id, String name, String type, String value, String extra, boolean enabled) {
        this.id = clean(id).isEmpty() ? newId() : clean(id);
        this.name = clean(name);
        this.type = clean(type).toLowerCase(Locale.ROOT);
        this.value = clean(value);
        this.extra = clean(extra);
        this.enabled = enabled;
    }

    public static String newId() {
        return "t_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    public static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    public static boolean isValidType(String type) {
        if (type == null) return false;
        switch (type) {
            case TYPE_NOTIFY:
            case TYPE_OPEN:
            case TYPE_GITSYNC:
            case TYPE_TASKER:
            case TYPE_BROADCAST:
            case TYPE_FREEBUFF:
            case TYPE_TEAM:
                return true;
            default:
                return false;
        }
    }

    /** Returns null when valid, or a short sentence for the phone screen. */
    public String validate() {
        if (name.isEmpty()) return "Add a name.";
        if (name.length() > MAX_NAME) return "Keep the name under " + MAX_NAME + " characters.";
        if (name.indexOf('\n') >= 0 || name.indexOf('\r') >= 0) return "Keep the name on one line.";
        if (!isValidType(type)) return "Pick an action type.";
        if (value.length() > MAX_VALUE) return "That value is too long.";
        if (extra.length() > MAX_EXTRA) return "That extra value is too long.";
        switch (type) {
            case TYPE_NOTIFY:
                return null;
            case TYPE_OPEN:
                if (!PACKAGE.matcher(value).matches()) {
                    return "Enter an app package like com.viscouspot.gitsync.";
                }
                return null;
            case TYPE_GITSYNC:
                if (!value.isEmpty() && !REPO_INDEX.matcher(value).matches()) {
                    return "Repo number must be 0, 1, 2 and so on, or blank.";
                }
                return null;
            case TYPE_TASKER:
                if (value.isEmpty()) return "Enter the Tasker task name.";
                if (value.length() > 80) return "Keep the Tasker task name under 80 characters.";
                if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) return "Keep the task name on one line.";
                return null;
            case TYPE_BROADCAST:
                if (!ACTION.matcher(value).matches()) {
                    return "Enter a broadcast action like com.example.WAKE.";
                }
                if (!extra.isEmpty() && !PACKAGE.matcher(extra).matches()) {
                    return "The package must look like com.example.app, or be blank.";
                }
                return null;
            case TYPE_FREEBUFF:
                if (!PACKAGE.matcher(value).matches()) {
                    return "Enter an app package like com.freebuff.app.";
                }
                return null;
            case TYPE_TEAM:
                if (!PACKAGE.matcher(value).matches()) {
                    return "Enter an app package like com.google.android.apps.bard.";
                }
                if (!extra.isEmpty() && !TeamPlan.validQueueName(extra)) {
                    return "Queue name can use letters, numbers, dots, dashes and underscores, up to 40 characters.";
                }
                return null;
            default:
                return "Pick an action type.";
        }
    }

    public Target withId(String newId) {
        return new Target(newId, name, type, value, extra, enabled);
    }

    public Target withEnabled(boolean on) {
        return new Target(id, name, type, value, extra, on);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("type", type);
        o.put("value", value);
        o.put("extra", extra);
        o.put("enabled", enabled);
        return o;
    }

    public static Target fromJson(JSONObject o) throws JSONException {
        return new Target(
                o.optString("id", ""),
                o.optString("name", ""),
                o.optString("type", ""),
                o.optString("value", ""),
                o.optString("extra", ""),
                o.optBoolean("enabled", true)
        );
    }

    public static String listToJson(List<Target> targets) throws JSONException {
        JSONArray arr = new JSONArray();
        for (Target t : targets) arr.put(t.toJson());
        return arr.toString();
    }

    public static List<Target> listFromJson(String raw) throws JSONException {
        if (raw == null || raw.trim().isEmpty()) throw new JSONException("No target list");
        JSONArray arr = new JSONArray(raw);
        if (arr.length() > MAX_TARGETS) throw new JSONException("Too many targets");
        List<Target> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) throw new JSONException("Bad target at " + i);
            Target t = fromJson(o);
            String error = t.validate();
            if (error != null) throw new JSONException(error);
            out.add(t);
        }
        return out;
    }

    /** Enabled targets selected by "all" or by a name/id filter. */
    public static List<Target> select(List<Target> all, String filter) {
        String f = clean(filter).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        List<Target> out = new ArrayList<>();
        for (Target t : all) {
            if (!t.enabled) continue;
            // AI team targets run only from "wake team", never from "wake all".
            if (TYPE_TEAM.equals(t.type)) continue;
            if (f.isEmpty() || f.equals("all")) {
                out.add(t);
                continue;
            }
            String n = t.name.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            String id = t.id.toLowerCase(Locale.ROOT);
            if (n.equals(f) || n.startsWith(f + " ") || id.equals(f)) out.add(t);
        }
        return out;
    }

    /** Switched-on AI team targets, in list order. */
    public static List<Target> teamTargets(List<Target> all) {
        List<Target> out = new ArrayList<>();
        if (all == null) return out;
        for (Target t : all) {
            if (t.enabled && TYPE_TEAM.equals(t.type)) out.add(t);
        }
        return out;
    }

    /** The built-in AI team presets. Mike switches on the apps he has. */
    public static List<Target> teamPresets() {
        List<Target> out = new ArrayList<>();
        out.add(new Target("gemini-team", "Gemini", TYPE_TEAM,
                "com.google.android.apps.bard", TeamPlan.DEFAULT_QUEUE, false));
        out.add(new Target("muse-team", "Muse", TYPE_TEAM,
                "com.facebook.stella", TeamPlan.DEFAULT_QUEUE, false));
        out.add(new Target("chatgpt-team", "ChatGPT", TYPE_TEAM,
                "com.openai.chatgpt", TeamPlan.DEFAULT_QUEUE, false));
        out.add(new Target("claude-team", "Claude", TYPE_TEAM,
                "com.anthropic.claude", TeamPlan.DEFAULT_QUEUE, false));
        out.add(new Target("grok-team", "Grok", TYPE_TEAM,
                "com.xai.grok", TeamPlan.DEFAULT_QUEUE, false));
        return out;
    }

    /** First-run presets with the standard Telegram package name. */
    public static List<Target> defaults() {
        return defaults(OpenPlan.TELEGRAM_PACKAGE);
    }

    /** First-run presets. The caller picks the visible Telegram package name. */
    public static List<Target> defaults(String telegramPackage) {
        String telegram = clean(telegramPackage).isEmpty()
                ? OpenPlan.TELEGRAM_PACKAGE : clean(telegramPackage);
        List<Target> out = new ArrayList<>();
        out.add(new Target("phone-notification", "Phone notification", TYPE_NOTIFY,
                "Wake Hub is awake.", "", true));
        out.add(new Target("gitsync-sync", "GitSync sync", TYPE_GITSYNC, "", "", true));
        out.add(new Target("telegram-open", "Open Telegram", TYPE_OPEN,
                telegram, "", false));
        out.add(new Target("tasker-task", "Tasker task", TYPE_TASKER,
                "Wake Up", "", false));
        out.add(new Target("freebuff-send", "Buffy", TYPE_FREEBUFF,
                FreebuffPlan.PACKAGE, "", false));
        out.addAll(teamPresets());
        return out;
    }
}
