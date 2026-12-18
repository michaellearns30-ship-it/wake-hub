# Wake Hub

One Telegram text or the Buffy Bubble Wake button wakes a list of apps and tools on one Android phone.

Wake Hub is one small Android app. It talks to your own Telegram bot, keeps the list on the phone, and runs the list when you text `wake all`. There is no server of ours, no subscription, no root, and no new account.

**Download:** [wake-hub-v0.3.1.apk](https://github.com/michaellearns30-ship-it/wake-hub/releases/download/v0.3.1/wake-hub-v0.3.1.apk)

v0.3.1 adds the **Buffy Bubble Wake button** path. When Buffy Bubble sends the ntfy push with title `Wake Buffy` on topic `bloodxcode-vault-9482`, Wake Hub reads it with Android notification access and sends `check bubble` to Freebuff through the existing **Send to Freebuff** action. Telegram works as before. Version name 0.3.1, version code 7. It uses the same signing key as v0.1.0 through v0.3.0, so it installs over v0.3.0 and keeps your list.

v0.3.0 added a **team wake** for the other AI helpers. Wake Hub reads a small shared queue in Supabase, gives each AI its own short message, and wakes the apps one at a time. It tries Android's share intent first, so most apps get the words without any typing. If an app has no share-to-chat route, the Wake Hub helper types the words and taps Send, then presses Home. It stops at the first app that fails and says which app failed. Version name 0.3.0, version code 6. It uses the same signing key as v0.1.0 through v0.2.0, so it installs over v0.2.0 and keeps your list.

## What it does

- Shows a notification.
- Opens an app, with an optional deep link.
- Sends wake words to Freebuff and taps Send.
- Reads the ntfy `Wake Buffy` push from Buffy Bubble and sends `check bubble` to Freebuff.
- Sends a sync request to GitSync.
- Runs a Tasker task.
- Sends an Android broadcast for another automation tool.
- Runs the same list from the **Wake all** button.
- Reads the shared `wake_queue` row and wakes the AI team from **Wake team** or `wake team`.
- Gives each AI its own message from the shared queue.
- Tries a share intent first, then the accessibility helper, one app at a time.
- Marks each queue message done or failed in the shared row.
- Checks an **Open an app**, **Send to Freebuff**, or **AI team wake** target without opening the app.
- Shows whether an AI app has a share-to-chat route.
- Shows a plain report: what worked, what failed, and why.

The list is edited on the phone. The app has one screen and one settings sheet.

## What you need

- An Android phone. Built and tested for Android 15, which the OnePlus 12 uses.
- Telegram on the phone.
- Freebuff on the phone, for the **Send to Freebuff** target.
- Optional: ntfy on the phone, for the Buffy Bubble Wake button.
- Optional: Gemini, Meta AI (Muse), ChatGPT, Claude, and Grok, for the AI team.
- Optional: GitSync and Tasker, if you want those targets.

## Install on the OnePlus 12

1. Open the download link above on the phone.
2. Tap the APK file.
3. If Android asks, allow your browser or Files app to install unknown apps.
4. Tap **Install**, then **Open**.

The app is signed. Future updates must use the same signing key.

## Connect Telegram (one time)

1. In Telegram, open **@BotFather**.
2. Send `/newbot`.
3. Pick a name, then a username that ends in `bot`.
4. BotFather sends a token. It looks like `123456789:AA...`.
5. In Wake Hub, tap the gear icon.
6. Paste the token in **Bot token** and tap **Save token**.
7. Open your new bot in Telegram and send `wake all`.

The first `wake all` links that chat to the phone. After that, other chats are ignored. The token stays in the app's private storage on the phone. It is used only to talk to `api.telegram.org`.

## Set up Freebuff (one time)

1. Install v0.3.1 over v0.3.0. Your list stays.
2. Open Wake Hub and tap **+ Add** (or tap the built-in **Buffy** target and switch it on).
3. Set **Name** to `Buffy`, **What it does** to **Send to Freebuff**, and leave **App package name** as `com.freebuff.app`. **Default words** are optional. Switch on **On for Wake all**, then tap **Save**.
4. Tap **Buffy** in the list to open the editor. If the helper is off, tap **Turn on helper**. This opens Android's Accessibility settings.
5. If Android blocks the switch with **Restricted settings**, tap **OK** once. Then open **Settings > Apps > Wake Hub > three dots (More) > Allow restricted settings**, confirm with your lock, and go back to **Settings > Accessibility**.
6. Under **Downloaded apps** or **Installed apps**, open **Wake Hub** and turn on **Wake Hub AI helper**. Confirm the Android warning.
7. Go back to Wake Hub. The target line should say **Helper on**. You can also send `status` to your bot; the reply includes `Freebuff helper: on.`

The exact menu words can differ on OxygenOS. Look for **Accessibility**, **Downloaded apps**, and **Allow restricted settings**.

## Set up the Buffy Bubble Wake button (one time)

1. Install v0.3.1 over v0.3.0. Your list and helper stay.
2. In Wake Hub, find **Allow ntfy wakes** and tap **Allow**. If the row is not there, open Android **Settings > Apps > Special app access > Notification access** (some phones say **Device & app notifications**).
3. Find **Wake Hub** and turn on **Wake Hub ntfy wake** or **Allow notification access**. Confirm the Android warning.
4. Go back to Wake Hub. Keep notification access on. The row disappears when access is on.
5. Keep ntfy subscribed to topic `bloodxcode-vault-9482` with notifications on. No Tasker setup is needed.
6. Tap **Wake** in Buffy Bubble. Buffy Bubble saves `check bubble`, publishes the ntfy push with title `Wake Buffy`, and Wake Hub opens Freebuff, types `check bubble`, and taps Send. The last wake report shows `✓ Buffy — Sent to Freebuff: check bubble` and says **from ntfy**.

The menu words can differ on OxygenOS. Look for **Notification access** and **Wake Hub ntfy wake**. If the **Allow ntfy wakes** button opens the full list, tap the three-dot menu and choose **Allow notification access** if your phone shows it.

How the ntfy listener works:

- It listens only for notifications from the ntfy package `io.heckel.ntfy` with the exact title `Wake Buffy`.
- Other ntfy notifications on that topic or any other topic are ignored.
- ntfy Android does not put the topic name in the notification when a message has a title, so Wake Hub uses the exact title `Wake Buffy`. The topic is fixed by Buffy Bubble.
- The listener needs no ntfy password, token, or server setting. It reads the notification on the phone.
- The Telegram listener keeps running. Notification access does not replace the Telegram bot token.
- If notification access is off, the Wake button does nothing in Wake Hub. Telegram and **Wake all** still work.
- The wake runs the existing **Send to Freebuff** action. If no Send to Freebuff target is in the list, Wake Hub uses the built-in **Buffy** target for `com.freebuff.app`.

## Set up the AI team (one time)

1. Open Wake Hub and scroll to **AI team**.
2. Tap **+ Presets**. This adds Gemini, Muse, ChatGPT, Claude, and Grok to the list. They start off.
3. Switch on only the apps that are installed on the phone.
4. Tap **Check** on each app. The result shows:
   - `Package visible: yes` or `no`.
   - `Share-to-chat route (ACTION_SEND text): yes` or `no`.
   - If the answer is `no`, Wake Hub needs the helper to type the words and tap Send.
5. If any switched-on app has no share route, tap **Turn on helper** in the AI team notice. This is the same **Wake Hub AI helper** as Freebuff.
6. The target line shows one of these:
   - `Installed · share route` — the app takes the words through Android share.
   - `Installed · helper typing` — the helper will type and tap Send.
   - `Installed · helper off` — turn on the helper, or the team wake will stop at this app.
   - `App not installed` — switch this target off, or install the app.

The built-in packages are:

| AI | Package |
| --- | --- |
| Gemini | `com.google.android.apps.bard` |
| Muse (Meta AI) | `com.facebook.stella` |
| ChatGPT | `com.openai.chatgpt` |
| Claude | `com.anthropic.claude` |
| Grok | `com.xai.grok` |

Wajo and Fo can be added later as **AI team wake** targets when their package names are known. The helper config must also include their packages in a later build.

## The shared wake queue

Wake Hub reads one small row in the same Supabase table the Workshop uses:

- URL: `https://tlkvwteyhlplrnszjhqv.supabase.co`
- Table: `public.workshop_ledger`
- Row: `wake_queue`
- Key: the publishable key. No secret key is used.

The row has this shape:

```json
{
  "schema": 1,
  "queues": {
    "team": {
      "messages": [
        {
          "id": "team-20261216-gemini",
          "to": "Gemini",
          "text": "Workshop: check the terrain bench. Glade: check the seam test.",
          "status": "pending"
        },
        {
          "id": "team-20261216-chatgpt",
          "to": "ChatGPT",
          "workshop": "Review the new form.",
          "glade": "Check the light pass.",
          "status": "pending"
        }
      ]
    }
  }
}
```

- `id` is required. Wake Hub uses it to mark the message done or failed.
- `to` is the AI name. It can be `Gemini`, `Muse`, `ChatGPT`, `Claude`, or `Grok`.
- `text` is the full short message. If `text` is missing, Wake Hub builds one from `workshop` and `glade`.
- `status` starts as `pending`. Wake Hub changes it to `done` or `failed`, and adds `doneAt` and `error`.
- A target's **Queue name** is `team` by default. A different queue name lets one AI read its own queue. A message without `to` goes to the target that reads that queue.
- Wake Hub reads the row only when it hears `wake team`, when you tap **Wake team**, or when you send `team status`. It does not poll in the background.

Buffy can add the messages before it sends `wake team`. One simple way is a Supabase REST upsert with the publishable key:

```bash
curl -X POST 'https://tlkvwteyhlplrnszjhqv.supabase.co/rest/v1/workshop_ledger' \
  -H 'apikey: sb_publishable_rqTZkbcMU_wDP2Gx3bAlGA_93DZvSr8' \
  -H 'Authorization: Bearer sb_publishable_rqTZkbcMU_wDP2Gx3bAlGA_93DZvSr8' \
  -H 'Content-Type: application/json' \
  -H 'Prefer: resolution=merge-duplicates,return=minimal' \
  -d '{"id":"wake_queue","data":{"schema":1,"queues":{"team":{"messages":[{"id":"team-1-gemini","to":"Gemini","text":"Workshop: check the bench. Glade: check the seam.","status":"pending"}]}}}}'
```

The publishable key can read and write this row. Keep the queue short and do not put passwords, tokens, or private data in it.

## Wake it

- From Telegram: send `wake all`.
- From Telegram with words for Freebuff: send `wake buffy: check the school email`.
- From Telegram with words for Freebuff and all other targets: send `wake all: check the school email`.
- From Telegram for the AI team: send `wake team`.
- From Telegram to see the queue: send `team status`.
- From the phone: open Wake Hub and tap **Wake all**.
- From the phone for the AI team: open Wake Hub and tap **Wake team**.

With words, Wake Hub opens Freebuff, waits for its message box, types the words, and taps Send. The reply names the result, for example `✓ Buffy — Sent to Freebuff: check the school email`.

Other ways to use the Buffy target:

- `wake buffy` with no words uses the target's **Default words**. If those are blank, Wake Hub only opens Freebuff.
- If the helper is off, Wake Hub does not open Freebuff for a text wake. The reply says `Could not send. Turn on the Wake Hub helper in Accessibility settings.`
- If the helper cannot find the text box or the Send button, the report says which step failed. That message helps find a Freebuff screen that needs a new rule.

## Commands

| Text | What it does |
| --- | --- |
| `wake all` | Runs every normal target that is switched on. AI team targets are skipped. |
| `wake <name>` | Runs one normal target. The first word of the name is enough. Example: `wake gitsync`. |
| `wake <name>: <words>` | Runs one target and sends the words to Freebuff. Example: `wake buffy: check the school email`. |
| `wake all: <words>` | Runs every normal target that is switched on and sends the words to Freebuff. |
| `wake team` | Reads the shared queue and wakes the switched-on AI team, one app at a time. |
| `team status` | Reads the shared queue and names what was sent, what failed, and what is still pending. |
| `status` | Shows the listener state, the Freebuff helper state, the AI team, and the last wake. |
| `help` | Shows the command list. |

Ordinary chat is ignored. Only the linked chat can run commands.

## How the team wake works

- Wake Hub reads the `wake_queue` row once, at the start of `wake team` or **Wake team**.
- It takes the switched-on AI targets in list order. It never wakes two apps at the same time.
- For each target, it picks the first pending message for that AI in the target's queue.
- It tries a share intent first: `ACTION_SEND` with `text/plain`. This hands the words straight to the app, with no typing.
- If the app has no share route, it opens the app, waits for the message box, types the words, taps Send, checks that the box cleared, and presses Home.
- After a helper send it waits 15 seconds before the next app. After a share send it waits about 2.5 seconds and goes Home.
- It marks the message `done` right after a send. If a send fails, it marks the message `failed`, stops, and names the app in the report. Later apps are not tried.
- If the row cannot be updated, Wake Hub keeps the message id on the phone so it does not send the same message twice from this phone.
- If an app has no share route and the helper is off, the report says `No share-to-chat route for <package>. Turn on the Wake Hub helper in Accessibility settings.`

## Add or change targets

Tap **+ Add** on the main screen.

| Type | What to enter |
| --- | --- |
| **Phone notification** | The notification text. The target name is the title. |
| **Open an app** | The app package, for example `org.telegram.messenger` or `org.telegram.messenger.web`. A deep link is optional. Wake Hub tries the deep link, the launch intent, the launcher activity, `tg://` for Telegram when the deep link is blank, then a plain launch by package name. The reply names the route that worked. Tap **Check** in the list or the editor to see a dry test: package visible or not, package path, launch activity, **Display over other apps**, and the share route. If Check finds other Telegram-like packages, tap **Use** to put one in the target. |
| **Send to Freebuff** | The app package. It is filled in as `com.freebuff.app`. **Default words** are optional. With words after a colon in the Telegram text, Wake Hub opens Freebuff, types the words, and taps Send. Tap **Check** to see the package info, and **Turn on helper** if the accessibility helper is off. |
| **AI team wake** | The AI app package and the queue name (default `team`). Tap **Check** to see whether the app is installed and whether it has a share-to-chat route. Switch it on to include it in **Wake team**. |
| **GitSync sync** | Repo number (blank for the default repo) and an optional commit message. |
| **Run a Tasker task** | The exact task name. In Tasker, turn on **Preferences > Misc > Allow External Access**. |
| **Send an Android broadcast** | The action name, and an optional package to limit it to one app. |

Tap a target to edit it. Use the switch to keep a target in the list but skip it. Tap **Delete** twice to remove it.

If **Open an app** says `Package not visible: Wake Hub cannot see <package>`, the **Check** result shows the package name Wake Hub checked and any other Telegram-like packages it can see. Tap **Use** next to the right package. In the editor this fills the package field; in the list it saves the target and checks it again. Check the spelling, and check that the app is installed for this user profile. A work profile or app clone can hide the app.

## Phone settings that matter

Do these once after you connect Telegram:

- **Notifications:** allow them. The wake notification and the listener notice need this.
- **Display over other apps:** allow it. On some phones Android needs it to open an app while Wake Hub is in the background. The **Check** button shows whether it is on. If Wake Hub cannot open an app from Telegram and this setting is off, the reply gives the reason and adds `Also allow "Display over other apps" for Wake Hub.`
- **Notification access:** allow **Wake Hub ntfy wake** so the Buffy Bubble Wake button can send `check bubble` to Freebuff. See **Set up the Buffy Bubble Wake button** above.
- **Wake Hub AI helper (Accessibility):** turn on **Wake Hub AI helper** in Android's Accessibility settings. See **Set up Freebuff** above. Android 13 and later may ask you to allow restricted settings for a sideloaded app first.
- **Battery:** set Wake Hub to unrestricted. On OxygenOS, open **Settings > Apps > Wake Hub > Battery** and allow background activity. If your version has **Auto-launch**, turn it on too.

The app shows an **Allow** (or **Turn on helper**) button for each setting it still needs.

## How the Wake Hub AI helper works

- It is an Android `AccessibilityService` inside Wake Hub. The phone does not need root, and you do not need Tasker, AutoInput, or any paid plugin.
- Its config limits it to Freebuff and the five built-in AI packages. It does not watch other apps.
- When a wake has words, Wake Hub opens the app and asks the helper to act. The helper looks for the visible text box, sets the words with Android's set-text action, and taps a visible clickable control whose text, description, or id looks like Send. If set-text is not accepted, it tries a paste. If the Send button has no name, it tries the keyboard Send action and then a clickable control on the right of the text box.
- For a team wake, it presses Home after the send. It does not run on its own and does not read the screen when no wake is sending words.
- If an app changes its screen, the helper may need a new rule. The wake report says which step failed: no text box, could not type, no Send button, or the words stayed in the box.

## What is tested

- 19 core tests pass: command parsing (including `wake team` and `team status`), target checks, list JSON, target selection, chat linking, token shape, Telegram client against a fake server, Telegram error handling, open-app launch order, open-app error text, open-app Check lines, Telegram preset package pick, Freebuff word choice and send-label matching, Freebuff preset and service declaration, ntfy wake rules, team queue rules, team presets and selection, the wake queue client against a fake Supabase server, and manifest app visibility.
- The ntfy rules are tested: only package `io.heckel.ntfy` with the exact title `Wake Buffy` wakes; other ntfy titles, other apps, and empty titles are ignored; the built-in Buffy target wins, then another enabled Freebuff target, then any Freebuff target, then the built-in fallback; the wake text is `check bubble`.
- The manifest tests check the `NtfyWakeListener` declaration, its notification listener intent filter, the `BIND_NOTIFICATION_LISTENER_SERVICE` permission, and `android:exported="true"`.
- Team queue rules are tested: a message with `to` goes only to that AI, `Meta AI (Muse)` matches Muse, a dedicated queue without `to` works, `workshop` and `glade` are joined into one short message, done and failed messages are not picked again, and the status update keeps a message added by another writer.
- The wake queue client is tested against a fake HTTP server: it reads the row, sends the publishable key, saves done and failed status, keeps a new message added between reads, returns a clear error for a bad key, and returns a clear error when the row is missing.
- Manifest tests check `QUERY_ALL_PACKAGES`, the `<queries>` block, the five AI package names, and the helper package limit.
- On an Android 15 emulator (v0.3.0): the APK installs over v0.2.0. Version 0.3.0, code 6. **+ Presets** adds Gemini, Muse, ChatGPT, Claude, and Grok. **Check** on a test Gemini app shows `Share-to-chat route: no`; **Check** on a test ChatGPT app shows `Share-to-chat route: yes`.
- On the same emulator, with a live `wake_queue` row and two pending messages, **Wake team** sent Gemini through the helper (the test app logged `SENT:Workshop: test the Gemini route. Glade: test the Gemini route.`), waited 15 seconds, then sent ChatGPT through the share intent (the test app logged `SHARE:Workshop: test the ChatGPT share route. Glade: test the ChatGPT share route.`). Both queue messages changed to `done` with a `doneAt` time. The report showed `2 sent of 2`, `Gemini — Sent by helper typing.`, and `ChatGPT — Sent by share.`
- On the same emulator, a pending Claude message with Claude not installed stopped the team wake at Claude. The report showed `failed at Claude` and `No share-to-chat route for com.anthropic.claude. Could not open. Package not visible: Wake Hub cannot see com.anthropic.claude.` The queue message changed to `failed`.
- On the same emulator, **Wake all** still sent the Buffy default words to the test Freebuff app (`SENT:check the school email`).
- The v0.3.0 APK is signed with the same key as v0.1.0 through v0.2.0, and `apksigner verify` passes with the same certificate SHA-256.
- The v0.3.1 APK builds, `apksigner verify` passes with the same certificate SHA-256, and the packaged manifest contains `NtfyWakeListener` with the notification listener intent filter and permission.

## What is not tested

- The v0.3.1 ntfy listener on an emulator or a real phone. The notification rules, manifest, and signed build are checked. The real ntfy notification and the Android notification access screen are not.
- The full Buffy Bubble Wake button chain on a real phone.
- A real OnePlus 12. All v0.3.0 device tests used an Android 15 emulator.
- The real Gemini, Meta AI (Muse), ChatGPT, Claude, and Grok apps. The emulator used small test apps. The real apps may have different share targets, different text boxes, or an extra screen before the message box.
- The real share-to-chat screens. The test ChatGPT app logged the shared text, but it did not show a real chat composer.
- A real Telegram text for `wake team` or `team status`. The command parsing and routing are covered by unit tests only.
- A real queue written by Buffy. The emulator used a test queue written with the publishable key.
- Wajo and Fo. Their package names are not known yet.
- The OxygenOS Accessibility settings screens and the **Allow restricted settings** step on the OnePlus 12. The emulator turned the helper on with `adb`, not by hand in Settings.
- Long team wakes with all five real apps, heat, battery use, and OxygenOS background limits. If the phone gets heavy, test on the older OnePlus 8T.
- Delivery with the screen off for hours, and OxygenOS battery management.
- Any phone other than Android.

## Build from source

No Gradle. The build uses JDK 17, Android SDK build-tools 35.0.0, platform android-35, and `zip`.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
bash build.sh
```

The script writes `dist/wake-hub-v0.3.1.apk`. Without signing files it writes an unsigned APK for a compile check. The signing key and passwords are kept in a private repo, not in this one. `signing/` is ignored.

Run the core tests:

```bash
JAVA_HOME=/path/to/jdk17 bash tests/run-tests.sh
```

## Privacy and limits

- The bot token is stored in the app's private storage. It is not in this repo and is not sent anywhere except Telegram.
- The bot token is a password. Anyone who has it can control the bot. If it leaks, open BotFather and use `/revoke`.
- The Supabase publishable key is in the app. It can read and write the `wake_queue` row. Do not put secrets in that row.
- The Wake Hub AI helper uses Android Accessibility. Android shows a warning when you turn it on. The helper is limited to Freebuff and the five built-in AI packages, and reads the screen only when a wake sends words.
- One phone per bot token.
- No analytics, no ads, no server of ours.
- Android can delay background network. The battery setting above helps.
- The GitSync intent is not an official public API. A GitSync update can change it.
- Freebuff and the AI apps can change their screens and break the helper. The wake report names the failed step.
- Android can still block some background app opens, even with the overlay permission.
- This is an Android app. It does not run on iOS.

## License

MIT. See [LICENSE](LICENSE).
