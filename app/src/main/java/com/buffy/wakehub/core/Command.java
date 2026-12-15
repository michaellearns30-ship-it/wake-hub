package com.buffy.wakehub.core;

import java.util.Locale;

/** Turns a Telegram text into one of a few plain commands. */
public final class Command {
    public enum Kind { WAKE_ALL, WAKE_ONE, STATUS, HELP, NONE }

    public final Kind kind;
    public final String filter;

    private Command(Kind kind, String filter) {
        this.kind = kind;
        this.filter = filter;
    }

    public boolean isWake() {
        return kind == Kind.WAKE_ALL || kind == Kind.WAKE_ONE;
    }

    public static Command parse(String raw) {
        String text = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return new Command(Kind.NONE, "");
        String[] parts = text.split(" ");
        String first = parts[0].toLowerCase(Locale.ROOT);
        if (first.startsWith("/")) first = first.substring(1);
        int at = first.indexOf('@');
        if (at >= 0) first = first.substring(0, at);

        if (first.equals("wake")) {
            if (parts.length == 1) return new Command(Kind.WAKE_ALL, "all");
            String second = parts[1].toLowerCase(Locale.ROOT);
            if (parts.length == 2 && second.equals("all")) {
                return new Command(Kind.WAKE_ALL, "all");
            }
            StringBuilder filter = new StringBuilder(parts[1]);
            for (int i = 2; i < parts.length; i++) filter.append(' ').append(parts[i]);
            return new Command(Kind.WAKE_ONE, filter.toString());
        }
        if (first.equals("status")) return new Command(Kind.STATUS, "");
        if (first.equals("help") || first.equals("start")) return new Command(Kind.HELP, "");
        return new Command(Kind.NONE, "");
    }

    public static String helpText() {
        return "Wake Hub commands:\n"
                + "wake all - wake every enabled target\n"
                + "wake <name> - wake one, for example: wake gitsync\n"
                + "status - show the listener and the last wake\n\n"
                + "The list is edited in the Wake Hub app.";
    }
}
