package com.buffy.wakehub.core;

/**
 * All decisions about who may wake the phone and what a text means.
 * No Android or network code here, so the rules can be tested directly.
 */
public final class BotEngine {
    public interface Host {
        /** 0 means no chat is linked yet. */
        long linkedChatId();

        void linkChat(long chatId);

        /** Runs enabled targets and returns a plain summary. */
        String wake(String filter, String source, String message);

        /** Reads the shared team queue and wakes the AI team. */
        String wakeTeam(String source);

        /** Reads the shared team queue and reports sent and failed messages. */
        String describeTeamStatus();

        /** Returns a plain status summary for the linked chat. */
        String describeStatus();
    }

    private final Host host;

    public BotEngine(Host host) {
        this.host = host;
    }

    /**
     * Returns the reply to send, or null when the update must be ignored.
     * An unlinked phone links only when someone sends a real wake command.
     * After that, only the linked chat can do anything.
     */
    public String handleUpdate(long chatId, String text) {
        if (chatId == 0) return null;
        Command command = Command.parse(text);
        long linked = host.linkedChatId();

        if (linked == 0) {
            if (!command.isWake()) return null;
            host.linkChat(chatId);
            if (command.kind == Command.Kind.WAKE_TEAM) {
                return "Linked this chat.\n\n" + host.wakeTeam("telegram");
            }
            return "Linked this chat.\n\n" + host.wake(command.filter, "telegram", command.message);
        }
        if (chatId != linked) return null;

        switch (command.kind) {
            case WAKE_ALL:
            case WAKE_ONE:
                return host.wake(command.filter, "telegram", command.message);
            case WAKE_TEAM:
                return host.wakeTeam("telegram");
            case TEAM_STATUS:
                return host.describeTeamStatus();
            case STATUS:
                return host.describeStatus();
            case HELP:
                return Command.helpText();
            case NONE:
            default:
                return null;
        }
    }
}
