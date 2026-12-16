package com.buffy.wakehub.core;

import java.util.Locale;

/** Turns a Telegram text into one of a few plain commands. */
public final class Command {
    public enum Kind { WAKE_ALL, WAKE_ONE, WAKE_TEAM, TEAM_STATUS, STATUS, HELP, NONE }

    public final Kind kind;
    public final String filter;
    /** Words after a colon, for a Freebuff target. Empty when there are none. */
    public final String message;

    private Command(Kind kind, String filter, String message) {
        this.kind = kind;
        this.filter = filter;
        this.message = message == null ? "" : message;
    }

    public boolean isWake() {
        return kind == Kind.WAKE_ALL || kind == Kind.WAKE_ONE || kind == Kind.WAKE_TEAM;
    }

    public static Command parse(String raw) {
        String text = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return new Command(Kind.NONE, "", "");
        String[] parts = text.split(" ");
        String first = parts[0].toLowerCase(Locale.ROOT);
        if (first.startsWith("/")) first = first.substring(1);
        int at = first.indexOf('@');
        if (at >= 0) first = first.substring(0, at);

        if (first.equals("wake")) {
            String rest = text.substring(parts[0].length()).trim();
            String head = rest;
            String message = "";
            int colon = rest.indexOf(':');
            if (colon >= 0) {
                String before = rest.substring(0, colon).trim();
                String after = rest.substring(colon + 1).trim();
                if (!before.isEmpty()) {
                    head = before;
                    message = after;
                }
            }
            if (head.equalsIgnoreCase("team")) {
                return new Command(Kind.WAKE_TEAM, "team", "");
            }
            if (head.isEmpty() || head.equalsIgnoreCase("all")) {
                return new Command(Kind.WAKE_ALL, "all", message);
            }
            return new Command(Kind.WAKE_ONE, head, message);
        }
        if (first.equals("team")) {
            String rest = text.substring(parts[0].length()).trim();
            if (rest.isEmpty() || rest.equalsIgnoreCase("status")) {
                return new Command(Kind.TEAM_STATUS, "team", "");
            }
            return new Command(Kind.NONE, "", "");
        }
        if (first.equals("status")) return new Command(Kind.STATUS, "", "");
        if (first.equals("help") || first.equals("start")) return new Command(Kind.HELP, "", "");
        return new Command(Kind.NONE, "", "");
    }

    public static String helpText() {
        return "Wake Hub commands:\n"
                + "wake all - wake every enabled target\n"
                + "wake <name> - wake one, for example: wake gitsync\n"
                + "wake <name>: <words> - wake one and send the words to Freebuff, for example: wake buffy: check the school email\n"
                + "wake all: <words> - wake every target and send the words to Freebuff\n"
                + "wake team - read the shared queue and wake the AI team one at a time\n"
                + "team status - show what the team queue has sent, failed, or still has pending\n"
                + "status - show the listener and the last wake\n\n"
                + "The list is edited in the Wake Hub app.";
    }
}
