package com.buffy.wakehub.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Plain rules for the AI team wake. It reads per-AI messages from the shared
 * wake queue and decides which message belongs to which target. No Android code
 * here, so the rules can be tested directly.
 */
public final class TeamPlan {
    public static final String DEFAULT_QUEUE = "team";
    public static final int MAX_MESSAGE = 600;
    public static final int MAX_QUEUE_NAME = 40;
    public static final long HELPER_GAP_MS = 15000L;
    public static final long SHARE_HOME_MS = 2500L;
    public static final long SHARE_GAP_MS = 2500L;

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_DONE = "done";
    public static final String STATUS_FAILED = "failed";

    private static final Pattern QUEUE_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]{0,39}$");

    private TeamPlan() {}

    public static String clean(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
    }

    public static String queueName(Target t) {
        String q = t == null ? "" : clean(t.extra);
        return q.isEmpty() ? DEFAULT_QUEUE : q;
    }

    public static boolean validQueueName(String raw) {
        String q = clean(raw);
        return !q.isEmpty() && q.length() <= MAX_QUEUE_NAME && QUEUE_NAME.matcher(q).matches();
    }

    /** The queues object in the shared row. */
    public static JSONObject queues(JSONObject data) {
        if (data == null) return null;
        JSONObject q = data.optJSONObject("queues");
        if (q != null) return q;
        // Also accept the same object under a nested wake_queue field.
        JSONObject nested = data.optJSONObject("wake_queue");
        return nested == null ? null : nested.optJSONObject("queues");
    }

    /**
     * The message list for one queue. A queue may be a plain array, or an object
     * with a "messages" (or "queue") array.
     */
    public static JSONArray messages(JSONObject data, String queueName) {
        JSONObject qs = queues(data);
        if (qs == null) return null;
        String q = clean(queueName);
        if (q.isEmpty()) q = DEFAULT_QUEUE;
        Object item = qs.opt(q);
        if (item instanceof JSONArray) return (JSONArray) item;
        if (item instanceof JSONObject) {
            JSONObject obj = (JSONObject) item;
            JSONArray arr = obj.optJSONArray("messages");
            if (arr == null) arr = obj.optJSONArray("queue");
            return arr;
        }
        return null;
    }

    /** Give messages without an id a stable local id so the status can be saved. */
    public static void ensureIds(JSONObject data) {
        JSONObject qs = queues(data);
        if (qs == null) return;
        List<String> names = new ArrayList<>();
        Iterator<String> it = qs.keys();
        while (it.hasNext()) names.add(it.next());
        Collections.sort(names);
        for (String name : names) {
            JSONArray arr = messages(data, name);
            if (arr == null) continue;
            String safe = name.replaceAll("[^A-Za-z0-9_.-]", "_");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject msg = arr.optJSONObject(i);
                if (msg == null) continue;
                String id = clean(msg.optString("id", ""));
                if (id.isEmpty()) {
                    try {
                        msg.put("id", "auto-" + safe + "-" + i);
                    } catch (JSONException ignored) {
                        // The message stays without an id only if JSON refuses the string.
                    }
                }
            }
        }
    }

    /** First pending message for this target, or null. */
    public static JSONObject findPending(JSONObject data, String queueName, Target target,
                                         Set<String> skipIds) {
        if (target == null) return null;
        ensureIds(data);
        JSONArray arr = messages(data, queueName);
        if (arr == null) return null;
        JSONObject blankTo = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject msg = arr.optJSONObject(i);
            if (msg == null) continue;
            if (!isPending(msg)) continue;
            String id = clean(msg.optString("id", ""));
            if (skipIds != null && !id.isEmpty() && skipIds.contains(id)) continue;
            String to = clean(msg.optString("to", ""));
            if (to.isEmpty()) {
                if (blankTo == null) blankTo = msg;
                continue;
            }
            if (matchesTarget(to, target)) return msg;
        }
        return blankTo;
    }

    public static boolean isPending(JSONObject msg) {
        if (msg == null) return false;
        String status = clean(msg.optString("status", "")).toLowerCase(Locale.ROOT);
        if (status.isEmpty() || status.equals(STATUS_PENDING) || status.equals("queued")) return true;
        return false;
    }

    /** True when a queue message's "to" field names this target. */
    public static boolean matchesTarget(String to, Target target) {
        if (target == null) return false;
        String raw = clean(to).toLowerCase(Locale.ROOT);
        if (raw.isEmpty()) return false;
        String name = norm(target.name);
        String pkg = clean(target.value).toLowerCase(Locale.ROOT);
        if (!name.isEmpty() && (raw.equals(name) || containsWord(raw, name) || containsWord(name, raw))) {
            return true;
        }
        if (!pkg.isEmpty() && raw.equals(pkg)) return true;
        // Muse is the Meta AI app. Accept either name in the queue.
        if (name.equals("muse") || name.equals("meta ai")) {
            if (containsWord(raw, "muse") || containsWord(raw, "meta ai")) return true;
        }
        return false;
    }

    private static String norm(String value) {
        String s = clean(value).toLowerCase(Locale.ROOT);
        s = s.replace('(', ' ').replace(')', ' ').replace('-', ' ').replace('_', ' ');
        return s.replaceAll("\\s+", " ").trim();
    }

    private static boolean containsWord(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty()) return false;
        return Pattern.compile("(^| )" + Pattern.quote(needle) + "($| )").matcher(haystack).find();
    }

    /** Build the short message for one AI from text, or from workshop + glade. */
    public static String composeText(JSONObject msg) {
        if (msg == null) return "";
        String text = clean(msg.optString("text", ""));
        if (text.isEmpty()) text = clean(msg.optString("message", ""));
        if (!text.isEmpty()) return limit(text, MAX_MESSAGE);
        String workshop = clean(msg.optString("workshop", ""));
        String glade = clean(msg.optString("glade", ""));
        StringBuilder b = new StringBuilder();
        if (!workshop.isEmpty()) b.append("Workshop: ").append(workshop);
        if (!glade.isEmpty()) {
            if (b.length() > 0) b.append(' ');
            b.append("Glade: ").append(glade);
        }
        return limit(b.toString(), MAX_MESSAGE);
    }

    public static String messageId(JSONObject msg) {
        return msg == null ? "" : clean(msg.optString("id", ""));
    }

    public static String statusOf(JSONObject msg) {
        if (msg == null) return "";
        String s = clean(msg.optString("status", "")).toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return STATUS_PENDING;
        if (s.equals("queued")) return STATUS_PENDING;
        if (s.equals("sent")) return STATUS_DONE;
        return s;
    }

    /** Mark one message done or failed in the given queue document. */
    public static boolean markStatus(JSONObject data, String id, boolean ok, String error) {
        String wanted = clean(id);
        if (wanted.isEmpty()) return false;
        ensureIds(data);
        JSONObject qs = queues(data);
        if (qs == null) return false;
        Iterator<String> it = qs.keys();
        while (it.hasNext()) {
            String queueName = it.next();
            JSONArray arr = messages(data, queueName);
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject msg = arr.optJSONObject(i);
                if (msg == null) continue;
                if (!wanted.equals(clean(msg.optString("id", "")))) continue;
                try {
                    msg.put("status", ok ? STATUS_DONE : STATUS_FAILED);
                    msg.put("doneAt", Instant.now().toString());
                    if (ok) {
                        msg.remove("error");
                    } else {
                        msg.put("error", limit(clean(error), 240));
                    }
                } catch (JSONException ignored) {
                    return false;
                }
                return true;
            }
        }
        return false;
    }

    /** Flat list of all queue messages, grouped by queue name. */
    public static List<Entry> allEntries(JSONObject data) {
        List<Entry> out = new ArrayList<>();
        JSONObject qs = queues(data);
        if (qs == null) return out;
        ensureIds(data);
        List<String> names = new ArrayList<>();
        Iterator<String> it = qs.keys();
        while (it.hasNext()) names.add(it.next());
        Collections.sort(names);
        for (String name : names) {
            JSONArray arr = messages(data, name);
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject msg = arr.optJSONObject(i);
                if (msg == null) continue;
                Entry e = new Entry();
                e.queue = name;
                e.id = messageId(msg);
                e.to = clean(msg.optString("to", ""));
                e.status = statusOf(msg);
                e.text = composeText(msg);
                e.error = clean(msg.optString("error", ""));
                e.doneAt = clean(msg.optString("doneAt", ""));
                out.add(e);
            }
        }
        return out;
    }

    public static final class Entry {
        public String queue;
        public String id;
        public String to;
        public String status;
        public String text;
        public String error;
        public String doneAt;
    }

    /** Short one-line summary of a message text. */
    public static String shortText(String text, int max) {
        String t = clean(text);
        if (t.length() <= max) return t;
        return t.substring(0, Math.max(0, max - 3)).trim() + "...";
    }

    public static String limit(String text, int max) {
        String t = text == null ? "" : text.trim();
        if (t.length() <= max) return t;
        return t.substring(0, Math.max(0, max - 3)).trim() + "...";
    }

    public static List<String> sortedQueueNames(JSONObject data) {
        JSONObject qs = queues(data);
        if (qs == null) return new ArrayList<>();
        List<String> names = new ArrayList<>();
        Iterator<String> it = qs.keys();
        while (it.hasNext()) names.add(it.next());
        Collections.sort(names, Comparator.naturalOrder());
        return names;
    }

    public static Set<String> idSet(String... ids) {
        Set<String> out = new HashSet<>();
        if (ids == null) return out;
        for (String id : ids) if (id != null && !id.trim().isEmpty()) out.add(id.trim());
        return out;
    }
}
