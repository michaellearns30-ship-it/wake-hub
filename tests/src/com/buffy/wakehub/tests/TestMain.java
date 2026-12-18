package com.buffy.wakehub.tests;

import com.buffy.wakehub.core.BotEngine;
import com.buffy.wakehub.core.Command;
import com.buffy.wakehub.core.FreebuffPlan;
import com.buffy.wakehub.core.NtfyWakePlan;
import com.buffy.wakehub.core.OpenPlan;
import com.buffy.wakehub.core.Target;
import com.buffy.wakehub.core.TeamPlan;
import com.buffy.wakehub.core.TelegramClient;
import com.buffy.wakehub.core.WakeQueueClient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Zero-dependency test runner. Run with tests/run-tests.sh. */
public final class TestMain {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        run("command parsing", TestMain::commandParsing);
        run("target validation", TestMain::targetValidation);
        run("target list json", TestMain::targetListJson);
        run("target selection", TestMain::targetSelection);
        run("bot pairing and commands", TestMain::botPairing);
        run("telegram token shape", TestMain::telegramTokenShape);
        run("telegram client against fake server", TestMain::telegramClient);
        run("telegram client errors", TestMain::telegramErrors);
        run("open app launch order", TestMain::openLaunchOrder);
        run("open app error text", TestMain::openErrorText);
        run("open app check lines", TestMain::openCheckLines);
        run("telegram preset package pick", TestMain::telegramPresetPick);
        run("freebuff words and send hints", TestMain::freebuffWords);
        run("freebuff preset and service declaration", TestMain::freebuffPresetAndService);
        run("ntfy wake rules", TestMain::ntfyWakeRules);
        run("team plan queue rules", TestMain::teamPlanRules);
        run("team presets and selection", TestMain::teamPresetsAndSelection);
        run("wake queue client", TestMain::wakeQueueClientTest);
        run("manifest app visibility", TestMain::manifestVisibility);

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private interface Check {
        void run() throws Exception;
    }

    private static void run(String name, Check check) {
        try {
            check.run();
            passed++;
            System.out.println("PASS  " + name);
        } catch (Throwable e) {
            failed++;
            System.out.println("FAIL  " + name + " -> " + e);
            e.printStackTrace(System.out);
        }
    }

    private static void eq(Object actual, Object expected, String what) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(what + ": expected <" + expected + "> but got <" + actual + ">");
        }
    }

    private static void ok(boolean value, String what) {
        if (!value) throw new AssertionError(what);
    }

    private static void commandParsing() {
        eq(Command.parse("wake all").kind, Command.Kind.WAKE_ALL, "wake all");
        eq(Command.parse("  WAKE   ALL ").kind, Command.Kind.WAKE_ALL, "case and spacing");
        eq(Command.parse("wake all").filter, "all", "all filter");
        eq(Command.parse("/wake all").kind, Command.Kind.WAKE_ALL, "slash command");
        eq(Command.parse("/wake@wake_hub_bot all").kind, Command.Kind.WAKE_ALL, "addressed command");
        eq(Command.parse("wake").kind, Command.Kind.WAKE_ALL, "bare wake");
        eq(Command.parse("wake gitsync").kind, Command.Kind.WAKE_ONE, "wake one");
        eq(Command.parse("wake gitsync").filter, "gitsync", "wake one filter");
        eq(Command.parse("wake Open Telegram").filter, "Open Telegram", "wake name with space");
        Command words = Command.parse("wake buffy: check the school email");
        eq(words.kind, Command.Kind.WAKE_ONE, "wake with words kind");
        eq(words.filter, "buffy", "wake with words filter");
        eq(words.message, "check the school email", "wake with words message");
        Command allWords = Command.parse("wake all: check the school email");
        eq(allWords.kind, Command.Kind.WAKE_ALL, "wake all with words kind");
        eq(allWords.filter, "all", "wake all with words filter");
        eq(allWords.message, "check the school email", "wake all with words message");
        eq(Command.parse("wake Buffy: note: buy milk").filter, "Buffy", "colon in words filter");
        eq(Command.parse("wake Buffy: note: buy milk").message, "note: buy milk", "colon in words message");
        eq(Command.parse("wake buffy :  hi   there").message, "hi there", "spaces around colon");
        eq(Command.parse("wake buffy:").kind, Command.Kind.WAKE_ONE, "empty words still wake one");
        eq(Command.parse("wake buffy:").message, "", "empty words message");
        eq(Command.parse("wake buffy").message, "", "plain wake has no words");
        eq(Command.parse("hello there").message, "", "chatter has no words");
        ok(Command.helpText().contains("wake <name>: <words>"), "help mentions words");
        eq(Command.parse("wake team").kind, Command.Kind.WAKE_TEAM, "wake team");
        eq(Command.parse("WAKE TEAM").kind, Command.Kind.WAKE_TEAM, "wake team case");
        eq(Command.parse("/wake team").kind, Command.Kind.WAKE_TEAM, "slash wake team");
        ok(Command.parse("wake team").isWake(), "wake team is a wake");
        eq(Command.parse("team status").kind, Command.Kind.TEAM_STATUS, "team status");
        eq(Command.parse("TEAM STATUS").kind, Command.Kind.TEAM_STATUS, "team status case");
        eq(Command.parse("team").kind, Command.Kind.TEAM_STATUS, "bare team");
        eq(Command.parse("team hello").kind, Command.Kind.NONE, "team chatter ignored");
        ok(Command.helpText().contains("wake team"), "help mentions wake team");
        ok(Command.helpText().contains("team status"), "help mentions team status");
        eq(Command.parse("status").kind, Command.Kind.STATUS, "status");
        eq(Command.parse("/status").kind, Command.Kind.STATUS, "slash status");
        eq(Command.parse("help").kind, Command.Kind.HELP, "help");
        eq(Command.parse("/start").kind, Command.Kind.HELP, "/start");
        eq(Command.parse("hello there").kind, Command.Kind.NONE, "ordinary chatter");
        eq(Command.parse("").kind, Command.Kind.NONE, "empty");
        eq(Command.parse(null).kind, Command.Kind.NONE, "null");
        ok(Command.helpText().contains("wake all"), "help mentions wake all");
    }

    private static void targetValidation() {
        List<Target> defaults = Target.defaults();
        eq(defaults.size(), 10, "five default targets and five AI team presets");
        eq(defaults.get(0).type, Target.TYPE_NOTIFY, "default notification");
        eq(defaults.get(1).type, Target.TYPE_GITSYNC, "default gitsync");
        ok(!defaults.get(1).id.isEmpty(), "id present");
        for (Target t : defaults) eq(t.validate(), null, "default valid: " + t.name);

        eq(new Target("", "", "notify", "", "", true).validate(), "Add a name.", "empty name");
        ok(new Target("", "x", "nope", "", "", true).validate() != null, "bad type rejected");
        ok(new Target("", "GitSync", "open", "not a package", "", true).validate() != null, "bad package rejected");
        eq(new Target("", "Telegram", "open", "org.telegram.messenger", "", true).validate(), null, "valid package");
        eq(new Target("", "GitSync", "gitsync", "", "", true).validate(), null, "blank repo");
        eq(new Target("", "GitSync", "gitsync", "0", "", true).validate(), null, "repo 0");
        ok(new Target("", "GitSync", "gitsync", "abc", "", true).validate() != null, "bad repo rejected");
        eq(new Target("", "Tasker", "tasker", "Wake Up", "", true).validate(), null, "tasker task");
        ok(new Target("", "Tasker", "tasker", "", "", true).validate() != null, "empty tasker name rejected");
        eq(new Target("", "Wake", "broadcast", "com.example.WAKE", "", true).validate(), null, "broadcast action");
        ok(new Target("", "Wake", "broadcast", "bad action", "", true).validate() != null, "bad action rejected");
        ok(new Target("", "Wake", "broadcast", "com.example.WAKE", "not a package", true).validate() != null, "bad limit package rejected");
        ok(new Target("", "Long", "notify", repeat('a', 301), "", true).validate() != null, "long text rejected");
        eq(new Target("", "Buffy", "freebuff", "com.freebuff.app", "check the school email", true).validate(), null, "freebuff target valid");
        eq(new Target("", "Buffy", "freebuff", "com.freebuff.app", "", true).validate(), null, "freebuff default words optional");
        ok(new Target("", "Buffy", "freebuff", "not a package", "", true).validate() != null, "bad freebuff package rejected");
        eq(new Target("", "Gemini", "team", "com.google.android.apps.bard", "team", true).validate(), null, "team target valid");
        eq(new Target("", "Grok", "team", "com.xai.grok", "", true).validate(), null, "team target default queue ok");
        ok(new Target("", "Gemini", "team", "not a package", "", true).validate() != null, "bad team package rejected");
        ok(new Target("", "Gemini", "team", "com.google.android.apps.bard", "bad queue!", true).validate() != null, "bad queue name rejected");
    }

    private static String repeat(char c, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(c);
        return b.toString();
    }

    private static void targetListJson() throws Exception {
        List<Target> input = new ArrayList<>();
        input.add(new Target("a1", "Phone notification", "notify", "Hello", "", true));
        input.add(new Target("b2", "Open Telegram", "open", "org.telegram.messenger", "tg://openmessage", false));
        input.add(new Target("c3", "GitSync sync", "gitsync", "1", "Sync from phone", true));
        input.add(new Target("d4", "Broadcast", "broadcast", "com.example.WAKE", "com.example.app", true));
        input.add(new Target("e5", "Tasker task", "tasker", "Wake Up", "", false));

        String json = Target.listToJson(input);
        List<Target> out = Target.listFromJson(json);
        eq(out.size(), input.size(), "count round trip");
        for (int i = 0; i < input.size(); i++) {
            eq(out.get(i).id, input.get(i).id, "id " + i);
            eq(out.get(i).name, input.get(i).name, "name " + i);
            eq(out.get(i).type, input.get(i).type, "type " + i);
            eq(out.get(i).value, input.get(i).value, "value " + i);
            eq(out.get(i).extra, input.get(i).extra, "extra " + i);
            eq(out.get(i).enabled, input.get(i).enabled, "enabled " + i);
        }

        eq(Target.listFromJson("[]").size(), 0, "empty list is allowed");
        boolean bad = false;
        try {
            Target.listFromJson("[{\"name\":\"\",\"type\":\"notify\"}]");
        } catch (Exception e) {
            bad = true;
        }
        ok(bad, "invalid target in list rejected");

        JSONArray tooMany = new JSONArray();
        for (int i = 0; i < 21; i++) {
            tooMany.put(new JSONObject().put("id", "id" + i).put("name", "N" + i).put("type", "notify").put("enabled", true));
        }
        bad = false;
        try {
            Target.listFromJson(tooMany.toString());
        } catch (Exception e) {
            bad = true;
        }
        ok(bad, "more than 20 targets rejected");
    }

    private static void targetSelection() {
        List<Target> list = new ArrayList<>();
        list.add(new Target("a", "Phone notification", "notify", "", "", true));
        list.add(new Target("b", "GitSync sync", "gitsync", "", "", true));
        list.add(new Target("c", "Open Telegram", "open", "org.telegram.messenger", "", false));
        list.add(new Target("d", "Tasker task", "tasker", "Wake Up", "", true));

        eq(Target.select(list, "all").size(), 3, "all returns only enabled");
        eq(Target.select(list, "").size(), 3, "blank behaves as all");
        eq(Target.select(list, "gitsync").size(), 1, "single word matches start of name");
        eq(Target.select(list, "gitsync").get(0).id, "b", "right target matched");
        eq(Target.select(list, "Open Telegram").size(), 0, "disabled target skipped");
        eq(Target.select(list, "d").size(), 1, "id filter works");
        eq(Target.select(list, "nothing").size(), 0, "unknown filter");
        eq(Target.select(list, "git").size(), 0, "partial word does not match");
    }

    private static final class FakeHost implements BotEngine.Host {
        long linked = 0;
        int wakeCalls = 0;
        String lastFilter = "";
        String lastSource = "";
        String lastMessage = "";
        String wakeReply = "Woken 1 of 1 at 12:00.";
        int teamWakeCalls = 0;
        String lastTeamSource = "";
        String teamReply = "Team wake at 12:00: sent 1 of 1.";
        String teamStatus = "Team status: 1 sent, 0 failed.";
        String status = "Wake Hub is listening.";

        @Override
        public long linkedChatId() {
            return linked;
        }

        @Override
        public void linkChat(long chatId) {
            linked = chatId;
        }

        @Override
        public String wake(String filter, String source, String message) {
            wakeCalls++;
            lastFilter = filter;
            lastSource = source;
            lastMessage = message == null ? "" : message;
            return wakeReply;
        }

        @Override
        public String wakeTeam(String source) {
            teamWakeCalls++;
            lastTeamSource = source == null ? "" : source;
            return teamReply;
        }

        @Override
        public String describeTeamStatus() {
            return teamStatus;
        }

        @Override
        public String describeStatus() {
            return status;
        }
    }

    private static void botPairing() {
        FakeHost host = new FakeHost();
        BotEngine engine = new BotEngine(host);

        eq(engine.handleUpdate(0, "wake all"), null, "no chat id ignored");
        eq(engine.handleUpdate(111, "hello"), null, "unlinked chatter ignored");
        eq(engine.handleUpdate(111, "status"), null, "unlinked status ignored");
        eq(engine.handleUpdate(111, "help"), null, "unlinked help ignored");
        eq(host.linked, 0L, "not linked by non-wake");
        eq(host.wakeCalls, 0, "no wake yet");

        String reply = engine.handleUpdate(111, "wake all");
        eq(host.linked, 111L, "first wake links the chat");
        eq(host.wakeCalls, 1, "first wake runs once");
        eq(host.lastFilter, "all", "first wake filter");
        eq(host.lastSource, "telegram", "first wake source");
        ok(reply != null && reply.startsWith("Linked this chat."), "first wake says it linked");
        ok(reply != null && reply.contains("Woken 1 of 1"), "first wake includes result");

        eq(engine.handleUpdate(222, "wake all"), null, "other chat ignored");
        eq(engine.handleUpdate(222, "status"), null, "other chat status ignored");
        eq(host.wakeCalls, 1, "other chat cannot wake");
        eq(host.linked, 111L, "link unchanged by other chat");

        String one = engine.handleUpdate(111, "wake gitsync");
        eq(host.wakeCalls, 2, "linked chat can wake one");
        eq(host.lastFilter, "gitsync", "one filter");
        ok(one != null && one.contains("Woken 1 of 1"), "one reply");

        eq(engine.handleUpdate(111, "status"), host.status, "status reply");
        ok(engine.handleUpdate(111, "help").contains("wake all"), "help reply");
        eq(engine.handleUpdate(111, "how are you"), null, "chatter after link ignored");
        eq(host.wakeCalls, 2, "chatter did not wake");

        String withWords = engine.handleUpdate(111, "wake buffy: check the school email");
        eq(host.wakeCalls, 3, "wake with words runs");
        eq(host.lastFilter, "buffy", "wake with words filter passed");
        eq(host.lastMessage, "check the school email", "wake words passed to runner");
        ok(withWords != null && withWords.contains("Woken 1 of 1"), "wake with words reply");

        engine.handleUpdate(111, "wake all: send the report");
        eq(host.lastFilter, "all", "wake all words filter");
        eq(host.lastMessage, "send the report", "wake all words passed");

        engine.handleUpdate(111, "status");
        eq(host.wakeCalls, 4, "status does not wake");

        String team = engine.handleUpdate(111, "wake team");
        eq(host.teamWakeCalls, 1, "wake team calls team wake");
        eq(host.lastTeamSource, "telegram", "team wake source");
        ok(team != null && team.contains("Team wake"), "team wake reply");
        eq(engine.handleUpdate(111, "team status"), host.teamStatus, "team status reply");
        eq(host.teamWakeCalls, 1, "team status does not wake");

        FakeHost teamHost = new FakeHost();
        String pairedTeam = new BotEngine(teamHost).handleUpdate(444, "wake team");
        ok(pairedTeam != null && pairedTeam.startsWith("Linked this chat."), "wake team can pair");
        eq(teamHost.linked, 444L, "wake team links the chat");
        eq(teamHost.teamWakeCalls, 1, "pairing wake team runs once");

        FakeHost second = new FakeHost();
        BotEngine engine2 = new BotEngine(second);
        String pairedOne = engine2.handleUpdate(333, "wake GitSync");
        eq(second.linked, 333L, "wake one can pair");
        eq(second.lastFilter, "GitSync", "wake one pairing filter preserved");
        ok(pairedOne != null && pairedOne.startsWith("Linked this chat."), "wake one pairing reply");
    }

    /** Stand-in for Android's ActivityNotFoundException, which the core cannot import. */
    private static final class ActivityNotFoundException extends Exception {
        ActivityNotFoundException() {
            super("No Activity found to handle Intent");
        }
    }

    private static final class FakeStarter implements OpenPlan.Starter {
        final List<Integer> tried = new ArrayList<>();
        final int failsThrough; // every step with kind <= this value throws
        final Exception error;

        FakeStarter(int failsThrough) {
            this(failsThrough, new ActivityNotFoundException());
        }

        FakeStarter(int failsThrough, Exception error) {
            this.failsThrough = failsThrough;
            this.error = error;
        }

        @Override
        public void start(OpenPlan.Step step) throws Exception {
            tried.add(step.kind);
            if (step.kind <= failsThrough) throw error;
        }
    }

    private static void openLaunchOrder() {
        OpenPlan.Info ready = new OpenPlan.Info(true, true, true);

        // A normal app with no deep link: launch intent, launcher activity, package intent.
        List<OpenPlan.Step> plain = OpenPlan.steps("com.example.app", "", ready);
        eq(plain.size(), 3, "three steps for a normal app");
        eq(plain.get(0).kind, OpenPlan.STEP_LAUNCH_INTENT, "launch intent first");
        eq(plain.get(1).kind, OpenPlan.STEP_EXPLICIT_ACTIVITY, "launcher activity second");
        eq(plain.get(2).kind, OpenPlan.STEP_PACKAGE_INTENT, "package intent last");

        // Telegram with a blank deep link: launch intent, launcher activity,
        // tg:// fallback, then package intent. The blank field is not changed.
        List<OpenPlan.Step> telegram = OpenPlan.steps("org.telegram.messenger", "", ready);
        eq(telegram.size(), 4, "four steps for Telegram");
        eq(telegram.get(0).kind, OpenPlan.STEP_LAUNCH_INTENT, "telegram launch intent first");
        eq(telegram.get(1).kind, OpenPlan.STEP_EXPLICIT_ACTIVITY, "telegram launcher activity second");
        eq(telegram.get(2).kind, OpenPlan.STEP_STANDARD_SCHEME, "tg:// fallback third");
        eq(telegram.get(3).kind, OpenPlan.STEP_PACKAGE_INTENT, "telegram package intent last");

        // Telegram with the user's deep link: deep link first, no extra tg:// step.
        List<OpenPlan.Step> full = OpenPlan.steps("org.telegram.messenger", "tg://openmessage", ready);
        eq(full.size(), 4, "four steps with a deep link");
        eq(full.get(0).kind, OpenPlan.STEP_DEEP_LINK, "deep link first");
        eq(full.get(1).kind, OpenPlan.STEP_LAUNCH_INTENT, "launch intent second");
        eq(full.get(2).kind, OpenPlan.STEP_EXPLICIT_ACTIVITY, "launcher activity third");
        eq(full.get(3).kind, OpenPlan.STEP_PACKAGE_INTENT, "package intent last");

        // No launch intent or launcher activity: still try tg:// for Telegram,
        // and the generic package intent for any app.
        OpenPlan.Info hidden = new OpenPlan.Info(true, false, false);
        List<OpenPlan.Step> hiddenTg = OpenPlan.steps("org.telegram.messenger", "", hidden);
        eq(hiddenTg.size(), 2, "Telegram hidden still has two steps");
        eq(hiddenTg.get(0).kind, OpenPlan.STEP_STANDARD_SCHEME, "tg:// still tried");
        eq(hiddenTg.get(1).kind, OpenPlan.STEP_PACKAGE_INTENT, "package intent still tried");
        List<OpenPlan.Step> hiddenPlain = OpenPlan.steps("com.example.app", "", hidden);
        eq(hiddenPlain.size(), 1, "one step for a hidden normal app");
        eq(hiddenPlain.get(0).kind, OpenPlan.STEP_PACKAGE_INTENT, "package intent still tried");

        // No package: nothing to try.
        eq(OpenPlan.steps("", "", ready).size(), 0, "no package, no steps");
        eq(OpenPlan.steps("", "tg://openmessage", ready).size(), 1, "deep link only without package");

        // First working step wins and is reported.
        FakeStarter deepOk = new FakeStarter(-1);
        OpenPlan.Outcome a = OpenPlan.run("org.telegram.messenger", "tg://openmessage", ready, false, deepOk);
        ok(a.ok, "deep link works");
        eq(a.step.kind, OpenPlan.STEP_DEEP_LINK, "deep link reported");
        eq(deepOk.tried.size(), 1, "stops after the first working step");
        ok(OpenPlan.successText(a.step).contains("Working"), "success says Working");
        ok(OpenPlan.successText(a.step).contains("deep link"), "success names the deep link");

        FakeStarter deepFails = new FakeStarter(OpenPlan.STEP_DEEP_LINK);
        OpenPlan.Outcome dl = OpenPlan.run("org.telegram.messenger", "tg://openmessage", ready, false, deepFails);
        ok(dl.ok, "launch intent works after deep link fails");
        eq(dl.step.kind, OpenPlan.STEP_LAUNCH_INTENT, "launch intent reported");
        eq(deepFails.tried.toString(), "[0, 1]", "tried deep link then launch intent");
        ok(OpenPlan.successText(dl.step).contains("launch intent"), "success names the launch intent");

        FakeStarter launchFails = new FakeStarter(OpenPlan.STEP_LAUNCH_INTENT);
        OpenPlan.Outcome li = OpenPlan.run("org.telegram.messenger", "tg://openmessage", ready, false, launchFails);
        ok(li.ok, "launcher activity works");
        eq(li.step.kind, OpenPlan.STEP_EXPLICIT_ACTIVITY, "launcher activity reported");
        eq(launchFails.tried.toString(), "[0, 1, 2]", "tried deep link, launch, launcher activity");
        ok(OpenPlan.successText(li.step).contains("launcher activity"), "success names the launcher activity");

        // Telegram with a blank deep link: tg:// wins after launch and launcher fail.
        FakeStarter explicitFails = new FakeStarter(OpenPlan.STEP_EXPLICIT_ACTIVITY);
        OpenPlan.Outcome tg = OpenPlan.run("org.telegram.messenger", "", ready, false, explicitFails);
        ok(tg.ok, "tg:// works");
        eq(tg.step.kind, OpenPlan.STEP_STANDARD_SCHEME, "tg:// reported");
        eq(explicitFails.tried.toString(), "[1, 2, 3]", "tried launch, launcher activity, tg://");
        ok(OpenPlan.successText(tg.step).contains("tg:// link"), "success names the tg:// link");

        // Then the generic package intent is the last try.
        FakeStarter tgFails = new FakeStarter(OpenPlan.STEP_STANDARD_SCHEME);
        OpenPlan.Outcome pkg = OpenPlan.run("org.telegram.messenger", "", ready, false, tgFails);
        ok(pkg.ok, "package intent works after tg:// fails");
        eq(pkg.step.kind, OpenPlan.STEP_PACKAGE_INTENT, "package intent reported");
        eq(tgFails.tried.toString(), "[1, 2, 3, 4]", "tried all four in order");
        ok(OpenPlan.successText(pkg.step).contains("package intent"), "success names the package intent");

        // Only the generic package intent exists and it works.
        FakeStarter onlyGeneric = new FakeStarter(-1);
        OpenPlan.Outcome og = OpenPlan.run("com.example.app", "", hidden, false, onlyGeneric);
        ok(og.ok, "generic intent alone works");
        eq(onlyGeneric.tried.toString(), "[4]", "only the package intent tried");
    }

    private static void openErrorText() {
        // Package not visible at all.
        FakeStarter hiddenFail = new FakeStarter(OpenPlan.STEP_PACKAGE_INTENT);
        OpenPlan.Outcome hidden = OpenPlan.run("org.telegram.messenger", "",
                new OpenPlan.Info(false, false, false), false, hiddenFail);
        ok(!hidden.ok, "hidden package fails");
        eq(hiddenFail.tried.toString(), "[3, 4]", "tg:// and package intent tried");
        eq(hidden.detail, "Package not visible: Wake Hub cannot see org.telegram.messenger.", "hidden detail");
        eq(OpenPlan.failureText(hidden.detail, false, false),
                "Could not open. Package not visible: Wake Hub cannot see org.telegram.messenger.", "hidden failure text");

        // Package visible but no launch activity.
        OpenPlan.Outcome noActivity = OpenPlan.run("com.example.app", "",
                new OpenPlan.Info(true, false, false), false, new FakeStarter(OpenPlan.STEP_PACKAGE_INTENT));
        eq(noActivity.detail, "No launch activity found for com.example.app.", "no launch activity detail");
        eq(OpenPlan.failureText(noActivity.detail, true, false),
                "Could not open. No launch activity found for com.example.app. Also allow \"Display over other apps\" for Wake Hub.",
                "background without overlay still shows the reason");

        // A real Android security error from a background start.
        OpenPlan.Outcome blocked = OpenPlan.run("com.example.app", "",
                new OpenPlan.Info(true, true, true), true,
                new FakeStarter(OpenPlan.STEP_PACKAGE_INTENT,
                        new SecurityException("Permission Denial: starting Intent from background")));
        ok(blocked.detail.startsWith("Blocked by Android (background start): SecurityException"),
                "background block detail");
        ok(OpenPlan.failureText(blocked.detail, false, true).contains("background start"),
                "failure text keeps the real reason");

        // Visible app where every start throws ActivityNotFoundException: keep the real error.
        OpenPlan.Outcome real = OpenPlan.run("com.example.app", "",
                new OpenPlan.Info(true, true, true), false, new FakeStarter(OpenPlan.STEP_PACKAGE_INTENT));
        ok(!real.ok, "all steps fail");
        ok(real.detail.startsWith("ActivityNotFoundException"), "real error class shown");
        ok(real.detail.contains("No Activity found to handle Intent"), "real error message shown");
        ok(!real.detail.toLowerCase().contains("not installed"), "never says not installed");

        eq(OpenPlan.plainError(new SecurityException("Permission Denial")),
                "Android blocked the launch: SecurityException: Permission Denial", "security error text");
        eq(OpenPlan.plainError(new RuntimeException()),
                "RuntimeException: Android did not start the app.", "empty error text");
        eq(OpenPlan.failureText("x", false, false), "Could not open. x", "plain failure text");
        ok(OpenPlan.failureText("", false, false).startsWith("Could not open."), "blank detail still says could not open");
        ok(!OpenPlan.failureText("x", true, false).toLowerCase().contains("not installed"), "no not installed text");
    }

    private static void openCheckLines() {
        List<String> hidden = OpenPlan.checkLines("org.telegram.messenger", false, "not found",
                "none", false, false, Arrays.asList("org.telegram.messenger.beta"));
        ok(hidden.contains("Checked package: org.telegram.messenger"), "checked package line");
        ok(hidden.contains("Package visible: no"), "visible no line");
        ok(hidden.contains("Package path: not found"), "not found path line");
        ok(hidden.contains("Launch activity: none"), "no launch activity line");
        ok(hidden.contains("Launch intent: no"), "no launch intent line");
        ok(hidden.contains("Display over other apps: off"), "overlay off line");
        ok(hidden.contains("Package not visible: Wake Hub cannot see org.telegram.messenger."), "not visible line");
        ok(hidden.contains("Wake Hub sees this package name: org.telegram.messenger"), "package name line");
        ok(hidden.contains("Other Telegram-like packages visible: org.telegram.messenger.beta"), "other telegram packages line");

        List<String> shown = OpenPlan.checkLines("com.android.settings", true,
                "/data/app/base.apk", "com.android.settings.Settings", true, true, new ArrayList<>());
        ok(shown.contains("Package visible: yes"), "visible yes line");
        ok(shown.contains("Package path: /data/app/base.apk"), "path line");
        ok(shown.contains("Launch activity: com.android.settings.Settings"), "activity line");
        ok(shown.contains("Launch intent: yes"), "launch intent yes line");
        ok(shown.contains("Display over other apps: on"), "overlay on line");
        for (String line : shown) {
            ok(!line.startsWith("Package not visible"), "visible app has no not-visible line");
        }
    }

    private static void telegramPresetPick() {
        eq(OpenPlan.pickTelegramPackage(true, true), "org.telegram.messenger", "standard first when both visible");
        eq(OpenPlan.pickTelegramPackage(false, true), "org.telegram.messenger.web", "web picked when only web visible");
        eq(OpenPlan.pickTelegramPackage(true, false), "org.telegram.messenger", "standard picked when only standard visible");
        eq(OpenPlan.pickTelegramPackage(false, false), "org.telegram.messenger", "standard kept when none visible");

        List<Target> web = Target.defaults("org.telegram.messenger.web");
        eq(web.size(), 10, "ten presets");
        eq(web.get(2).id, "telegram-open", "telegram preset id");
        eq(web.get(2).value, "org.telegram.messenger.web", "preset uses visible web package");
        eq(Target.defaults().get(2).value, "org.telegram.messenger", "default preset stays standard");
    }

    private static void freebuffWords() {
        eq(FreebuffPlan.resolveWords("check the school email", "fallback"), "check the school email", "wake words win");
        eq(FreebuffPlan.resolveWords("  ", "default words"), "default words", "default words used when wake is blank");
        eq(FreebuffPlan.resolveWords("", ""), "", "no words when both blank");
        eq(FreebuffPlan.resolveWords(null, null), "", "null words are blank");
        eq(FreebuffPlan.resolveWords("a\n b", ""), "a b", "words on one line");
        ok(FreebuffPlan.resolveWords(repeat('a', 400), "").length() <= FreebuffPlan.MAX_WORDS, "long words trimmed");
        eq(FreebuffPlan.sentText("check the school email"), "Sent to Freebuff: check the school email", "sent line");

        ok(FreebuffPlan.isSendHint("Send"), "Send label");
        ok(FreebuffPlan.isSendHint("SEND"), "Send label upper case");
        ok(FreebuffPlan.isSendHint("Send message"), "Send message label");
        ok(FreebuffPlan.isSendHint("send-message"), "send-message label");
        ok(FreebuffPlan.isSendHint("com.freebuff.app:id/send_button"), "send_button id");
        ok(FreebuffPlan.isSendHint("btn_send"), "btn_send id");
        ok(FreebuffPlan.isSendHint("submit"), "submit label");
        ok(!FreebuffPlan.isSendHint("Settings"), "settings is not send");
        ok(!FreebuffPlan.isSendHint("Attach file"), "attach is not send");
        ok(!FreebuffPlan.isSendHint("messages"), "messages is not send");
        ok(!FreebuffPlan.isSendHint(""), "blank is not send");

        ok(FreebuffPlan.looksEditableClass("android.widget.EditText"), "EditText class");
        ok(FreebuffPlan.looksEditableClass("android.widget.MultiAutoCompleteTextView"), "AutoComplete class");
        ok(!FreebuffPlan.looksEditableClass("android.widget.Button"), "Button is not editable");
    }

    private static void freebuffPresetAndService() throws Exception {
        List<Target> presets = Target.defaults();
        Target buffy = presets.get(4);
        eq(buffy.id, "freebuff-send", "freebuff preset id");
        eq(buffy.name, "Buffy", "freebuff preset name");
        eq(buffy.type, Target.TYPE_FREEBUFF, "freebuff preset type");
        eq(buffy.value, "com.freebuff.app", "freebuff preset package");
        eq(buffy.enabled, false, "freebuff preset starts off");
        eq(buffy.validate(), null, "freebuff preset valid");

        String root = System.getProperty("wakehub.root", ".");
        Path manifest = Paths.get(root, "app", "src", "main", "AndroidManifest.xml");
        String x = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
        ok(x.contains("com.buffy.wakehub.FreebuffAccessibilityService") || x.contains(".FreebuffAccessibilityService"), "helper service declared");
        ok(x.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"), "helper permission declared");
        ok(x.contains("@xml/accessibility_service_config"), "helper config linked");
        ok(x.contains("com.freebuff.app"), "Freebuff package query kept");
        Path config = Paths.get(root, "app", "src", "main", "res", "xml", "accessibility_service_config.xml");
        String cfg = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
        ok(cfg.contains("android:packageNames=\""), "helper has a package limit");
        ok(cfg.contains("com.freebuff.app"), "helper limit includes Freebuff");
        ok(cfg.contains("com.google.android.apps.bard"), "helper limit includes Gemini");
        ok(cfg.contains("com.facebook.stella"), "helper limit includes Muse");
        ok(cfg.contains("com.openai.chatgpt"), "helper limit includes ChatGPT");
        ok(cfg.contains("com.anthropic.claude"), "helper limit includes Claude");
        ok(cfg.contains("com.xai.grok"), "helper limit includes Grok");
        ok(cfg.contains("android:canRetrieveWindowContent=\"true\""), "helper can read the app screen");
    }

    private static void teamPlanRules() throws Exception {
        JSONObject data = new JSONObject();
        JSONObject queues = new JSONObject();
        JSONArray team = new JSONArray();
        team.put(new JSONObject().put("id", "g1").put("to", "Gemini")
                .put("workshop", "check the terrain bench").put("glade", "check the seam test").put("status", "pending"));
        team.put(new JSONObject().put("id", "c1").put("to", "ChatGPT")
                .put("text", "Workshop: review the new form. Glade: check the light pass.").put("status", "pending"));
        team.put(new JSONObject().put("id", "m1").put("to", "Meta AI (Muse)")
                .put("text", "Muse task").put("status", "pending"));
        team.put(new JSONObject().put("id", "done1").put("to", "Gemini")
                .put("text", "old task").put("status", "done"));
        queues.put("team", new JSONObject().put("messages", team));
        queues.put("grok-only", new JSONArray().put(
                new JSONObject().put("text", "Workshop: only Grok.").put("status", "pending")));
        data.put("schema", 1).put("queues", queues);

        Target gemini = new Target("g", "Gemini", Target.TYPE_TEAM, "com.google.android.apps.bard", "team", true);
        Target chatgpt = new Target("c", "ChatGPT", Target.TYPE_TEAM, "com.openai.chatgpt", "team", true);
        Target muse = new Target("m", "Muse", Target.TYPE_TEAM, "com.facebook.stella", "team", true);
        Target grok = new Target("x", "Grok", Target.TYPE_TEAM, "com.xai.grok", "grok-only", true);
        Target claude = new Target("a", "Claude", Target.TYPE_TEAM, "com.anthropic.claude", "team", true);

        eq(TeamPlan.queueName(gemini), "team", "explicit queue name");
        eq(TeamPlan.queueName(new Target("n", "N", Target.TYPE_TEAM, "com.x.ai", "", true)), "team", "blank queue uses team");
        ok(TeamPlan.validQueueName("team"), "team queue valid");
        ok(TeamPlan.validQueueName("my_queue-1.2"), "queue name punctuation valid");
        ok(!TeamPlan.validQueueName("bad queue"), "queue name with space rejected");

        JSONObject g = TeamPlan.findPending(data, "team", gemini, null);
        ok(g != null && "g1".equals(TeamPlan.messageId(g)), "Gemini gets its pending message, not old done one");
        eq(TeamPlan.composeText(g), "Workshop: check the terrain bench Glade: check the seam test", "workshop and glade text composed");
        JSONObject c = TeamPlan.findPending(data, "team", chatgpt, null);
        ok(c != null && "c1".equals(TeamPlan.messageId(c)), "ChatGPT gets its own message");
        ok(TeamPlan.composeText(c).startsWith("Workshop: review"), "text field used when present");
        JSONObject m = TeamPlan.findPending(data, "team", muse, null);
        ok(m != null && "m1".equals(TeamPlan.messageId(m)), "Muse matches Meta AI (Muse)");
        eq(TeamPlan.findPending(data, "team", claude, null), null, "Claude has no pending message");
        JSONObject x = TeamPlan.findPending(data, "grok-only", grok, null);
        ok(x != null && TeamPlan.composeText(x).equals("Workshop: only Grok."), "dedicated queue without to works");

        ok(TeamPlan.markStatus(data, "g1", true, ""), "mark done finds message");
        eq(g.optString("status"), "done", "message status became done");
        ok(!g.optString("doneAt").isEmpty(), "done time saved");
        eq(TeamPlan.findPending(data, "team", gemini, null), null, "done message not picked again");
        ok(TeamPlan.markStatus(data, "c1", false, "No share route"), "mark failed finds message");
        eq(c.optString("status"), "failed", "message status became failed");
        eq(c.optString("error"), "No share route", "failure reason saved");
        eq(TeamPlan.findPending(data, "team", chatgpt, null), null, "failed message not picked again");
        ok(!TeamPlan.markStatus(data, "missing", true, ""), "missing id not marked");

        java.util.Set<String> skip = new java.util.HashSet<>();
        skip.add("m1");
        eq(TeamPlan.findPending(data, "team", muse, skip), null, "locally sent id skipped");

        List<TeamPlan.Entry> entries = TeamPlan.allEntries(data);
        eq(entries.size(), 5, "all entries listed");
        int sent = 0;
        int failed = 0;
        int pending = 0;
        for (TeamPlan.Entry e : entries) {
            if (TeamPlan.STATUS_DONE.equals(e.status)) sent++;
            else if (TeamPlan.STATUS_FAILED.equals(e.status)) failed++;
            else pending++;
        }
        eq(sent, 2, "two done messages in entries");
        eq(failed, 1, "one failed message in entries");
        eq(pending, 2, "two pending messages in entries");
    }

    private static void teamPresetsAndSelection() {
        List<Target> presets = Target.defaults();
        eq(presets.size(), 10, "ten default targets");
        String[] ids = {"gemini-team", "muse-team", "chatgpt-team", "claude-team", "grok-team"};
        String[] packages = {"com.google.android.apps.bard", "com.facebook.stella", "com.openai.chatgpt", "com.anthropic.claude", "com.xai.grok"};
        String[] names = {"Gemini", "Muse", "ChatGPT", "Claude", "Grok"};
        for (int i = 0; i < ids.length; i++) {
            Target t = presets.get(5 + i);
            eq(t.id, ids[i], "team preset id " + i);
            eq(t.name, names[i], "team preset name " + i);
            eq(t.type, Target.TYPE_TEAM, "team preset type " + i);
            eq(t.value, packages[i], "team preset package " + i);
            eq(t.extra, "team", "team preset queue " + i);
            eq(t.enabled, false, "team preset starts off " + i);
            eq(t.validate(), null, "team preset valid " + i);
        }

        List<Target> list = new ArrayList<>();
        list.add(new Target("n", "Phone notification", "notify", "", "", true));
        list.add(new Target("g", "Gemini", Target.TYPE_TEAM, "com.google.android.apps.bard", "team", true));
        list.add(new Target("c", "Claude", Target.TYPE_TEAM, "com.anthropic.claude", "team", false));
        eq(Target.select(list, "all").size(), 1, "wake all skips team targets");
        eq(Target.select(list, "gemini").size(), 0, "wake name skips team targets");
        List<Target> team = Target.teamTargets(list);
        eq(team.size(), 1, "team targets keep only enabled ones");
        eq(team.get(0).name, "Gemini", "enabled team target picked");
    }

    private static void wakeQueueClientTest() throws Exception {
        final String key = "test-publishable-key";
        final java.util.concurrent.atomic.AtomicReference<JSONObject> doc =
                new java.util.concurrent.atomic.AtomicReference<>(new JSONObject());
        JSONObject initial = new JSONObject();
        JSONObject queue = new JSONObject();
        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("id", "g1").put("to", "Gemini").put("text", "one").put("status", "pending"));
        msgs.put(new JSONObject().put("id", "c1").put("to", "ChatGPT").put("text", "two").put("status", "pending"));
        queue.put("team", new JSONObject().put("messages", msgs));
        initial.put("schema", 1).put("queues", new JSONObject().put("team", queue.opt("team")));
        doc.set(initial);
        final java.util.concurrent.atomic.AtomicInteger gets = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicInteger patches = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicReference<String> seenKey = new java.util.concurrent.atomic.AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/rest/v1/workshop_ledger", exchange -> {
            seenKey.set(exchange.getRequestHeaders().getFirst("apikey"));
            if ("GET".equals(exchange.getRequestMethod())) {
                gets.incrementAndGet();
                JSONArray rows = new JSONArray();
                rows.put(new JSONObject().put("id", "wake_queue").put("data", doc.get()));
                respond(exchange, 200, rows.toString());
            } else if ("POST".equals(exchange.getRequestMethod())) {
                patches.incrementAndGet();
                JSONObject body = new JSONObject(new String(readAll(exchange.getRequestBody()), StandardCharsets.UTF_8));
                if (!"wake_queue".equals(body.optString("id", ""))) {
                    respond(exchange, 400, "{\"message\":\"missing wake_queue id\"}");
                    return;
                }
                doc.set(body.getJSONObject("data"));
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
            } else {
                respond(exchange, 405, "{\"message\":\"method not allowed\"}");
            }
        });
        server.createContext("/missing/rest/v1/workshop_ledger", exchange -> respond(exchange, 200, "[]"));
        server.createContext("/badkey/rest/v1/workshop_ledger", exchange -> respond(exchange, 401, "{\"message\":\"Invalid API key\"}"));
        server.start();
        try {
            int port = server.getAddress().getPort();
            WakeQueueClient client = new WakeQueueClient("http://127.0.0.1:" + port, key, 2000, 4000);
            JSONObject fetched = client.fetchData();
            eq(key, seenKey.get(), "publishable key sent as apikey");
            eq(fetched.getJSONObject("queues").length(), 1, "queue document fetched");
            Target gem = new Target("g", "Gemini", Target.TYPE_TEAM, "com.google.android.apps.bard", "team", true);
            eq(TeamPlan.messageId(TeamPlan.findPending(fetched, "team", gem, null)), "g1", "fetched message found");

            ok(client.markStatus("g1", true, ""), "mark done returns true");
            eq(patches.get(), 1, "one upsert sent");
            JSONObject afterDone = doc.get();
            JSONArray afterMsgs = TeamPlan.messages(afterDone, "team");
            eq(afterMsgs.getJSONObject(0).getString("status"), "done", "g1 saved done");
            eq(afterMsgs.getJSONObject(1).getString("status"), "pending", "c1 stays pending");

            // Another writer adds a message between reads. markStatus must keep it.
            JSONArray freshMsgs = TeamPlan.messages(doc.get(), "team");
            freshMsgs.put(new JSONObject().put("id", "x1").put("to", "Grok").put("text", "three").put("status", "pending"));
            ok(client.markStatus("c1", false, "No share-to-chat route"), "mark failed returns true");
            JSONObject afterFail = doc.get();
            JSONArray failMsgs = TeamPlan.messages(afterFail, "team");
            eq(failMsgs.getJSONObject(1).getString("status"), "failed", "c1 saved failed");
            eq(failMsgs.getJSONObject(1).getString("error"), "No share-to-chat route", "error saved");
            eq(failMsgs.length(), 3, "new message added by another writer kept");
            eq(failMsgs.getJSONObject(2).getString("id"), "x1", "new message content kept");
            eq(client.markStatus("missing", true, ""), false, "missing id returns false");

            boolean refused = false;
            try {
                new WakeQueueClient("http://127.0.0.1:" + port + "/badkey", "bad", 2000, 4000).fetchData();
            } catch (WakeQueueClient.ApiException e) {
                refused = e.code == 401 && e.getMessage().contains("publishable key");
            }
            ok(refused, "401 gives clear publishable key error");

            boolean missing = false;
            try {
                new WakeQueueClient("http://127.0.0.1:" + port + "/missing", key, 2000, 4000).fetchData();
            } catch (WakeQueueClient.ApiException e) {
                missing = e.code == 404 && e.getMessage().contains("wake_queue");
            }
            ok(missing, "missing row gives clear error");
        } finally {
            server.stop(0);
        }
    }

    private static void manifestVisibility() throws Exception {
        String root = System.getProperty("wakehub.root", ".");
        Path manifest = Paths.get(root, "app", "src", "main", "AndroidManifest.xml");
        String x = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
        ok(x.contains("android.permission.QUERY_ALL_PACKAGES"), "QUERY_ALL_PACKAGES declared");
        int q = x.indexOf("<queries>");
        int qe = x.indexOf("</queries>");
        ok(q >= 0 && qe > q, "queries block present");
        String queries = x.substring(q, qe);
        ok(queries.contains("android.intent.action.MAIN"), "launch query action");
        ok(queries.contains("android.intent.category.LAUNCHER"), "launch query category");
        ok(queries.contains("android.intent.action.VIEW"), "deep link query action");
        ok(queries.contains("org.telegram.messenger"), "Telegram package query kept");
        ok(queries.contains("com.google.android.apps.bard"), "Gemini package query");
        ok(queries.contains("com.facebook.stella"), "Muse package query");
        ok(queries.contains("com.openai.chatgpt"), "ChatGPT package query");
        ok(queries.contains("com.anthropic.claude"), "Claude package query");
        ok(queries.contains("com.xai.grok"), "Grok package query");
        // The permission must be outside the queries block.
        ok(x.indexOf("android.permission.QUERY_ALL_PACKAGES") < q, "permission is a uses-permission");

        int svc = x.indexOf("<service");
        ok(svc >= 0, "services declared");
        ok(x.contains("android:name=\".NtfyWakeListener\""), "ntfy notification listener declared");
        ok(x.contains("android.service.notification.NotificationListenerService"), "notification listener intent filter");
        ok(x.contains("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"), "notification listener permission");
        int n = x.indexOf("android:name=\".NtfyWakeListener\"");
        int end = x.indexOf("</service>", n);
        String block = x.substring(n, end);
        ok(block.contains("android:exported=\"true\""), "listener exported for Android binding");
    }

    private static void ntfyWakeRules() {
        eq(NtfyWakePlan.TOPIC, "bloodxcode-vault-9482", "Wake topic");
        ok(NtfyWakePlan.isWakeNotification("io.heckel.ntfy", "Wake Buffy"), "exact Wake Buffy notification");
        ok(NtfyWakePlan.isWakeNotification("io.heckel.ntfy", "  Wake   Buffy  "), "trimmed title and spacing");
        ok(!NtfyWakePlan.isWakeNotification("io.heckel.ntfy", "Buffy is awake"), "other ntfy title ignored");
        ok(!NtfyWakePlan.isWakeNotification("io.heckel.ntfy", "Test: You can set a title"), "test notification ignored");
        ok(!NtfyWakePlan.isWakeNotification("com.freebuff.app", "Wake Buffy"), "other app ignored");
        ok(!NtfyWakePlan.isWakeNotification("io.heckel.ntfy", ""), "empty title ignored");
        ok(!NtfyWakePlan.isWakeNotification(null, "Wake Buffy"), "null package ignored");

        Target fallback = NtfyWakePlan.pickBuffyTarget(new ArrayList<>());
        eq(fallback.id, "freebuff-send", "built-in Buffy target used when list has none");
        eq(fallback.type, Target.TYPE_FREEBUFF, "fallback is Send to Freebuff");
        eq(fallback.value, FreebuffPlan.PACKAGE, "fallback package");

        List<Target> list = new ArrayList<>();
        list.add(new Target("phone-notification", "Phone notification", Target.TYPE_NOTIFY, "Wake", "", true));
        list.add(new Target("freebuff-send", "Buffy", Target.TYPE_FREEBUFF, FreebuffPlan.PACKAGE, "", false));
        list.add(new Target("other-buffy", "Buffy", Target.TYPE_FREEBUFF, FreebuffPlan.PACKAGE, "", true));
        Target picked = NtfyWakePlan.pickBuffyTarget(list);
        eq(picked.id, "freebuff-send", "built-in Buffy target preferred even when off for Wake all");

        list.clear();
        list.add(new Target("custom", "Freebuff custom", Target.TYPE_FREEBUFF, FreebuffPlan.PACKAGE, "", true));
        eq(NtfyWakePlan.pickBuffyTarget(list).id, "custom", "enabled Freebuff target chosen when no Buffy preset");

        list.clear();
        list.add(new Target("custom-off", "Freebuff custom", Target.TYPE_FREEBUFF, FreebuffPlan.PACKAGE, "", false));
        eq(NtfyWakePlan.pickBuffyTarget(list).id, "custom-off", "Freebuff target still used when off for Wake all");

        eq(NtfyWakePlan.WAKE_TEXT, "check bubble", "Wake text");
    }

    private static void telegramTokenShape() {
        ok(TelegramClient.looksLikeToken("123456789:AAHdqTcvCH1vGWJxfSeofSAs0K5PALDsaw"), "normal token");
        ok(!TelegramClient.looksLikeToken(""), "empty token");
        ok(!TelegramClient.looksLikeToken("123:short"), "short token");
        ok(!TelegramClient.looksLikeToken("abc:AAHdqTcvCH1vGWJxfSeofSAs0K5PALDsaw"), "non-numeric bot id");
        ok(TelegramClient.looksLikeToken("  123456789:AAHdqTcvCH1vGWJxfSeofSAs0K5PALDsaw  "), "token with spaces");
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[2048];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void telegramClient() throws Exception {
        final String token = "123456789:AAHdqTcvCH1vGWJxfSeofSAs0K5PALDsaw";
        final AtomicReference<String> lastPath = new AtomicReference<>();
        final AtomicReference<String> lastBody = new AtomicReference<>();
        final AtomicReference<String> lastMethod = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/bot" + token + "/getMe", exchange -> {
            record(exchange, lastMethod, lastPath, lastBody);
            respond(exchange, 200, "{\"ok\":true,\"result\":{\"id\":42,\"username\":\"wake_test_bot\"}}");
        });
        server.createContext("/bot" + token + "/getUpdates", exchange -> {
            record(exchange, lastMethod, lastPath, lastBody);
            if (Integer.parseInt(exchange.getRequestURI().getQuery() == null ? "0" : "0") == 1) { /* no-op */ }
            respond(exchange, 200, "{\"ok\":true,\"result\":["
                    + "{\"update_id\":700,\"message\":{\"message_id\":1,\"from\":{\"id\":111,\"is_bot\":false},\"chat\":{\"id\":111,\"type\":\"private\"},\"date\":1700000000,\"text\":\"wake all\"}},"
                    + "{\"update_id\":701,\"message\":{\"message_id\":2,\"from\":{\"id\":999,\"is_bot\":true},\"chat\":{\"id\":999,\"type\":\"private\"},\"date\":1700000001,\"text\":\"bot echo\"}}"
                    + "]}");
        });
        server.createContext("/bot" + token + "/sendMessage", exchange -> {
            record(exchange, lastMethod, lastPath, lastBody);
            respond(exchange, 200, "{\"ok\":true,\"result\":{\"message_id\":3}}");
        });
        server.createContext("/bot" + token + "/badJson", exchange -> {
            record(exchange, lastMethod, lastPath, lastBody);
            respond(exchange, 200, "not json");
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            TelegramClient client = new TelegramClient(token, "http://127.0.0.1:" + port, 2000, 4000);

            TelegramClient.BotInfo me = client.getMe();
            eq(me.id, 42L, "bot id");
            eq(me.username, "wake_test_bot", "bot username");
            eq(lastMethod.get(), "POST", "getMe method");
            ok(lastPath.get().endsWith("/getMe"), "getMe path");

            List<TelegramClient.Update> updates = client.getUpdates(700, 1);
            eq(updates.size(), 2, "two updates");
            eq(updates.get(0).updateId, 700L, "update id");
            eq(updates.get(0).chatId, 111L, "chat id");
            eq(updates.get(0).text, "wake all", "update text");
            eq(updates.get(0).fromBot, false, "user is not a bot");
            eq(updates.get(1).fromBot, true, "bot flag read");
            JSONObject body = new JSONObject(lastBody.get());
            eq(body.getLong("offset"), 700L, "offset sent");
            eq(body.getInt("timeout"), 1, "timeout sent");
            eq(body.getJSONArray("allowed_updates").getString(0), "message", "allowed updates");
            ok(lastPath.get().endsWith("/getUpdates"), "getUpdates path");

            client.sendMessage(111L, "Woken 1 of 1.");
            JSONObject sent = new JSONObject(lastBody.get());
            eq(sent.getLong("chat_id"), 111L, "send chat id");
            eq(sent.getString("text"), "Woken 1 of 1.", "send text");
            ok(sent.getBoolean("disable_web_page_preview"), "preview disabled");
            ok(lastPath.get().endsWith("/sendMessage"), "sendMessage path");
        } finally {
            server.stop(0);
        }
    }

    private static void record(HttpExchange exchange, AtomicReference<String> method,
                               AtomicReference<String> path, AtomicReference<String> body) throws IOException {
        method.set(exchange.getRequestMethod());
        path.set(exchange.getRequestURI().getPath());
        body.set(new String(readAll(exchange.getRequestBody()), StandardCharsets.UTF_8));
    }

    private static void telegramErrors() throws Exception {
        final String token = "987654321:BBHdqTcvCH1vGWJxfSeofSAs0K5PALDsaw";
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/bot" + token + "/getMe", exchange -> {
            readAll(exchange.getRequestBody());
            respond(exchange, 401, "{\"ok\":false,\"error_code\":401,\"description\":\"Unauthorized\"}");
        });
        server.createContext("/bot" + token + "/getUpdates", exchange -> {
            readAll(exchange.getRequestBody());
            respond(exchange, 409, "{\"ok\":false,\"error_code\":409,\"description\":\"Conflict: terminated by other getUpdates request\"}");
        });
        server.createContext("/bot" + token + "/badJson", exchange -> {
            readAll(exchange.getRequestBody());
            respond(exchange, 200, "not json");
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            TelegramClient client = new TelegramClient(token, "http://127.0.0.1:" + port, 2000, 3000);

            boolean failed = false;
            try {
                client.getMe();
            } catch (TelegramClient.ApiException e) {
                failed = true;
                eq(e.code, 401, "401 code");
                eq(e.description, "Unauthorized", "description kept");
                ok(!e.getMessage().contains(token), "error does not leak the token");
                ok(!e.getMessage().contains("BBHdqTcv"), "error does not include token tail");
            }
            ok(failed, "401 should throw");

            failed = false;
            try {
                client.getUpdates(0, 0);
            } catch (TelegramClient.ApiException e) {
                failed = true;
                eq(e.code, 409, "409 code");
                ok(e.description.startsWith("Conflict"), "409 description");
            }
            ok(failed, "409 should throw");

            failed = false;
            try {
                // Unreachable port exercises IOException, not ApiException.
                new TelegramClient(token, "http://127.0.0.1:1", 300, 300).getMe();
            } catch (IOException e) {
                failed = true;
            } catch (TelegramClient.ApiException e) {
                failed = true;
            }
            ok(failed, "offline port throws");
        } finally {
            server.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
