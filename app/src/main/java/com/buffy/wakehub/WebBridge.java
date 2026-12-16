package com.buffy.wakehub;

import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import com.buffy.wakehub.core.Target;
import com.buffy.wakehub.core.TelegramClient;

import org.json.JSONException;

import java.util.List;

/** The only door between the local page and the phone. No token goes back to the page. */
public final class WebBridge {
    private final MainActivity activity;
    @SuppressWarnings("unused")
    private final WebView webView;

    WebBridge(MainActivity activity, WebView webView) {
        this.activity = activity;
        this.webView = webView;
    }

    @JavascriptInterface
    public String getState() {
        return State.build(activity).toString();
    }

    @JavascriptInterface
    public String saveToken(String token) {
        try {
            String clean = Target.clean(token);
            if (!TelegramClient.looksLikeToken(clean)) {
                return State.error("That does not look like a Telegram bot token. Copy the whole token from BotFather, for example 123456789:AA...");
            }
            Store.setToken(activity, clean);
            Store.setEnabled(activity, true);
            WakeService.restart(activity);
            return State.build(activity).toString();
        } catch (Exception e) {
            return State.error("Could not save the token.");
        }
    }

    @JavascriptInterface
    public String saveTargets(String rawJson) {
        try {
            List<Target> list = Target.listFromJson(rawJson);
            Store.saveTargets(activity, list);
            return State.build(activity).toString();
        } catch (JSONException e) {
            String message = e.getMessage();
            if (message == null || message.startsWith("No value") || message.startsWith("Value")
                    || message.startsWith("Expected") || message.startsWith("Unterminated")
                    || message.startsWith("End of input")) {
                return State.error("Could not read the wake list.");
            }
            return State.error(message);
        } catch (IllegalArgumentException e) {
            return State.error(e.getMessage());
        } catch (Exception e) {
            return State.error("Could not save the wake list.");
        }
    }

    @JavascriptInterface
    public String setEnabled(boolean enabled) {
        try {
            if (enabled && Store.token(activity).isEmpty()) {
                return State.error("Add a Telegram bot token first.");
            }
            Store.setEnabled(activity, enabled);
            if (enabled) {
                WakeService.ensureRunning(activity);
            } else {
                Store.setStatus(activity, "stopped", "The phone listener is off.");
                WakeService.stop(activity);
            }
            return State.build(activity).toString();
        } catch (Exception e) {
            return State.error("Could not change the listener.");
        }
    }

    @JavascriptInterface
    public String retryListener() {
        if (Store.token(activity).isEmpty()) {
            return State.error("Add a Telegram bot token first.");
        }
        Store.setEnabled(activity, true);
        WakeService.restart(activity);
        return State.build(activity).toString();
    }

    @JavascriptInterface
    public String resetChat() {
        try {
            Store.setLinkedChat(activity, 0);
            Store.setOffset(activity, 0);
            if (!Store.token(activity).isEmpty() && Store.enabled(activity)) {
                String who = Store.botUsername(activity).isEmpty()
                        ? "your bot" : "@" + Store.botUsername(activity);
                Store.setStatus(activity, "waiting",
                        "Text \"wake all\" to " + who + " to link this phone.");
            }
            return State.build(activity).toString();
        } catch (Exception e) {
            return State.error("Could not reset the chat link.");
        }
    }

    @JavascriptInterface
    public String checkOpen(String pkg) {
        try {
            String clean = Target.clean(pkg);
            String problem = new Target("check", "Check", Target.TYPE_OPEN, clean, "", true).validate();
            if (problem != null) return State.error(problem);
            return WakeRunner.checkOpen(activity.getApplicationContext(), clean).toString();
        } catch (Exception e) {
            return State.error("Could not check that app.");
        }
    }

    @JavascriptInterface
    public String wakeAll() {
        try {
            WakeRunner.wakeAsync(activity.getApplicationContext(), "all", WakeRunner.SOURCE_BUTTON, null);
            return "{\"ok\":true}";
        } catch (Exception e) {
            return State.error("Could not start the wake.");
        }
    }

    @JavascriptInterface
    public String wakeTeam() {
        try {
            WakeRunner.wakeTeamAsync(activity.getApplicationContext(), WakeRunner.SOURCE_BUTTON, null);
            return "{\"ok\":true}";
        } catch (Exception e) {
            return State.error("Could not start the team wake.");
        }
    }

    @JavascriptInterface
    public String addTeamPresets() {
        try {
            List<Target> current = Store.targets(activity);
            java.util.Set<String> have = new java.util.HashSet<>();
            for (Target t : current) have.add(t.id);
            java.util.List<Target> next = new java.util.ArrayList<>(current);
            for (Target preset : Target.teamPresets()) {
                if (have.contains(preset.id)) continue;
                if (next.size() >= Target.MAX_TARGETS) break;
                next.add(preset);
            }
            Store.saveTargets(activity, next);
            return State.build(activity).toString();
        } catch (Exception e) {
            return State.error("Could not add the AI team presets.");
        }
    }

    @JavascriptInterface
    public String openPermission(String kind) {
        try {
            activity.openPermission(kind == null ? "" : kind);
            return "{\"ok\":true}";
        } catch (Exception e) {
            return State.error("Could not open that phone setting.");
        }
    }

    @JavascriptInterface
    public String openBot() {
        try {
            activity.openBot(Store.botUsername(activity));
            return "{\"ok\":true}";
        } catch (Exception e) {
            return State.error("Could not open Telegram.");
        }
    }
}
