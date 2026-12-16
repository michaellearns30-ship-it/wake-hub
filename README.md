# Wake Hub

One Telegram text wakes a list of apps and tools on one Android phone.

Wake Hub is one small Android app. It talks to your own Telegram bot, keeps the list on the phone, and runs the list when you text `wake all`. There is no server of ours, no subscription, no root, and no new account.

**Download:** [wake-hub-v0.2.0.apk](https://github.com/michaellearns30-ship-it/wake-hub/releases/download/v0.2.0/wake-hub-v0.2.0.apk)

v0.2.0 adds a free **Send to Freebuff** target. When a wake has words, for example `wake buffy: check the school email`, Wake Hub opens Freebuff, types those words into the Freebuff message box, and taps Send. It uses a small accessibility helper inside Wake Hub itself. There is no paid plugin and no root. The helper only reads the Freebuff screen (`com.freebuff.app`), and only while a wake sends words. Version name 0.2.0, version code 5. It uses the same signing key as v0.1.0 through v0.1.3, so it installs over v0.1.3 and keeps your list.

## What it does

- Shows a notification.
- Opens an app, with an optional deep link.
- Sends wake words to Freebuff and taps Send.
- Sends a sync request to GitSync.
- Runs a Tasker task.
- Sends an Android broadcast for another automation tool.
- Runs the same list from the **Wake all** button.
- Checks an **Open an app** or **Send to Freebuff** target without opening the app.
- Offers a **Use** button for each other Telegram-like package that Check can see.
- Shows a plain report: what worked, what failed, and why.

The list is edited on the phone. The app has one screen and one settings sheet.

## What you need

- An Android phone. Built and tested for Android 15, which the OnePlus 12 uses.
- Telegram on the phone.
- Freebuff on the phone, for the **Send to Freebuff** target.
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

1. Install v0.2.0 over v0.1.3. Your list stays.
2. Open Wake Hub and tap **+ Add** (or tap the built-in **Buffy** target and switch it on).
3. Set **Name** to `Buffy`, **What it does** to **Send to Freebuff**, and leave **App package name** as `com.freebuff.app`. **Default words** are optional. Switch on **On for Wake all**, then tap **Save**.
4. Tap **Buffy** in the list to open the editor. If the helper is off, tap **Turn on helper**. This opens Android's Accessibility settings.
5. If Android blocks the switch with **Restricted settings**, tap **OK** once. Then open **Settings > Apps > Wake Hub > three dots (More) > Allow restricted settings**, confirm with your lock, and go back to **Settings > Accessibility**.
6. Under **Downloaded apps** or **Installed apps**, open **Wake Hub** and turn on **Wake Hub Freebuff helper**. Confirm the Android warning.
7. Go back to Wake Hub. The target line should say **Helper on**. You can also send `status` to your bot; the reply includes `Freebuff helper: on.`

The exact menu words can differ on OxygenOS. Look for **Accessibility**, **Downloaded apps**, and **Allow restricted settings**.

## Wake it

- From Telegram: send `wake all`.
- From Telegram with words for Freebuff: send `wake buffy: check the school email`.
- From Telegram with words for Freebuff and all other targets: send `wake all: check the school email`.
- From the phone: open Wake Hub and tap **Wake all**.

With words, Wake Hub opens Freebuff, waits for its message box, types the words, and taps Send. The reply names the result, for example `✓ Buffy — Sent to Freebuff: check the school email`.

Other ways to use the Buffy target:

- `wake buffy` with no words uses the target's **Default words**. If those are blank, Wake Hub only opens Freebuff.
- If the helper is off, Wake Hub does not open Freebuff for a text wake. The reply says `Could not open` or `Could not send. Turn on the Wake Hub helper in Accessibility settings.`
- If the helper cannot find the text box or the Send button, the report says which step failed. That message helps find a Freebuff screen that needs a new rule.

## Commands

| Text | What it does |
| --- | --- |
| `wake all` | Runs every target that is switched on. |
| `wake <name>` | Runs one target. The first word of the name is enough. Example: `wake gitsync`. |
| `wake <name>: <words>` | Runs one target and sends the words to Freebuff. Example: `wake buffy: check the school email`. |
| `wake all: <words>` | Runs every target that is switched on and sends the words to Freebuff. |
| `status` | Shows the listener state, the Freebuff helper state, and the last wake. |
| `help` | Shows the command list. |

Ordinary chat is ignored. Only the linked chat can run commands.

## Add or change targets

Tap **+ Add** on the main screen.

| Type | What to enter |
| --- | --- |
| **Phone notification** | The notification text. The target name is the title. |
| **Open an app** | The app package, for example `org.telegram.messenger` or `org.telegram.messenger.web`. A deep link is optional. Wake Hub tries the deep link, the launch intent, the launcher activity, `tg://` for Telegram when the deep link is blank, then a plain launch by package name. The reply names the route that worked. Tap **Check** in the list or the editor to see a dry test: package visible or not, package path, launch activity, and **Display over other apps**. If Check finds other Telegram-like packages, tap **Use** to put one in the target. |
| **Send to Freebuff** | The app package. It is filled in as `com.freebuff.app`. **Default words** are optional. With words after a colon in the Telegram text, Wake Hub opens Freebuff, types the words, and taps Send. Tap **Check** to see the package info, and **Turn on helper** if the accessibility helper is off. |
| **GitSync sync** | Repo number (blank for the default repo) and an optional commit message. |
| **Run a Tasker task** | The exact task name. In Tasker, turn on **Preferences > Misc > Allow External Access**. |
| **Send an Android broadcast** | The action name, and an optional package to limit it to one app. |

Tap a target to edit it. Use the switch to keep a target in the list but skip it. Tap **Delete** twice to remove it.

If **Open an app** says `Package not visible: Wake Hub cannot see <package>`, the **Check** result shows the package name Wake Hub checked and any other Telegram-like packages it can see. Tap **Use** next to the right package. In the editor this fills the package field; in the list it saves the target and checks it again. Check the spelling, and check that the app is installed for this user profile. A work profile or app clone can hide the app.

## Phone settings that matter

Do these once after you connect Telegram:

- **Notifications:** allow them. The wake notification and the listener notice need this.
- **Display over other apps:** allow it. On some phones Android needs it to open an app while Wake Hub is in the background. The **Check** button shows whether it is on. If Wake Hub cannot open an app from Telegram and this setting is off, the reply gives the reason and adds `Also allow "Display over other apps" for Wake Hub.`
- **Freebuff helper (Accessibility):** turn on **Wake Hub Freebuff helper** in Android's Accessibility settings. See **Set up Freebuff** above. Android 13 and later may ask you to allow restricted settings for a sideloaded app first.
- **Battery:** set Wake Hub to unrestricted. On OxygenOS, open **Settings > Apps > Wake Hub > Battery** and allow background activity. If your version has **Auto-launch**, turn it on too.

The app shows an **Allow** (or **Turn on helper**) button for each setting it still needs.

## How the Freebuff helper works

- It is an Android `AccessibilityService` inside Wake Hub. The phone does not need root, and you do not need Tasker, AutoInput, or any paid plugin.
- Its config limits it to the Freebuff package `com.freebuff.app`. It does not watch other apps.
- When a wake has words, Wake Hub opens Freebuff and asks the helper to act. The helper looks for the visible text box, sets the words with Android's set-text action, and taps a visible clickable control whose text, description, or id looks like Send. If set-text is not accepted, it tries a paste. If the Send button has no name, it tries the keyboard Send action and then a clickable control on the right of the text box.
- The helper does not run on its own and does not read the screen when no wake is sending words.
- If Freebuff changes its screen, the helper may need a new rule. The wake report says which step failed: no text box, could not type, no Send button, or the words stayed in the box.

## What is tested

- 15 core tests pass: command parsing (including `wake <name>: <words>` and `wake all: <words>`), target checks, list JSON, target selection, chat linking, token shape, Telegram client against a fake server, Telegram error handling, open-app launch order, open-app error text, open-app Check lines, Telegram preset package pick, Freebuff word choice and send-label matching, Freebuff preset and service declaration, and manifest app visibility.
- Open-app launch order is tested with a fake starter. A normal app tries the launch intent, the launcher activity, then the package intent. Telegram with a blank deep link adds the `tg://` link before the package intent. A deep link you set is tried first and does not add a second `tg://` step. The first step that works wins and is named in the reply. When Android gives no launch intent or launcher activity, the remaining steps are still tried.
- Error text is tested for a hidden package (`Package not visible: Wake Hub cannot see ...`), a visible package with no launch activity (`No launch activity found for ...`), a background security block (`Blocked by Android (background start): SecurityException...`), and a real `ActivityNotFoundException`. The reply never says `not installed`.
- Check lines are tested for a hidden package (visible `no`, path `not found`, activity `none`, overlay `off`, other Telegram-like packages) and a visible package (path, activity, launch intent, overlay `on`).
- The Telegram preset pick is tested: standard first when both names are visible, web when only web is visible, standard when only standard is visible, and standard when neither is visible.
- Freebuff rules are tested: wake words win over default words, default words are used when the wake has no words, long words are trimmed, send labels match `Send`, `Send message`, `send_button`, `btn_send`, and `submit`, and do not match `Settings`, `Attach file`, or `messages`. The Freebuff preset uses `com.freebuff.app`, starts off, and the manifest declares the helper with the `BIND_ACCESSIBILITY_SERVICE` permission and a config limited to `com.freebuff.app`.
- Manifest test checks `QUERY_ALL_PACKAGES` and the `<queries>` block for launch and deep-link intents.
- 42 browser UI checks pass at 360, 390, and 412 px wide (from v0.1.0; later page edits are checked for syntax only).
- On an Android 15 emulator (v0.1.0): the APK installs and opens; Wake all posts a real notification; the overlay and battery buttons open the correct Android screens; a fake token starts the foreground listener and shows a clear "Telegram rejected the bot token" message.
- On the Android 15 emulator (v0.1.2): the APK installs over v0.1.1 and keeps the target list. A Settings target with a bad deep link falls back and reports `Working. Opened with the launch intent.` A missing package reports `Could not open. Package not visible: Wake Hub cannot see com.example.not.installed.` The **Check** button in the list and editor shows the package visibility, path, launch activity, launch intent, and **Display over other apps** status. Version 0.1.2, code 3.
- On the Android 15 emulator (v0.1.3): the APK installs over v0.1.2 and keeps the target list. With a test package named `org.telegram.messenger.web` installed, the first-run **Open Telegram** preset uses `org.telegram.messenger.web`. With no Telegram-like package installed, it uses `org.telegram.messenger`. Check on a hidden `org.telegram.messenger` shows the other package with a **Use** button. In the editor, **Use** fills the package field. In the list, **Use** saves the package and Check then shows `Package visible: yes`. Version 0.1.3, code 4.
- On the Android 15 emulator (v0.2.0): the APK installs over v0.1.3. Version 0.2.0, code 5. The editor shows **Send to Freebuff**, the package `com.freebuff.app`, default words, Check, and the helper status. With the helper switched on in the emulator and a test app named `com.freebuff.app` installed (one text box and a **Send** button), **Wake all** on a **Buffy** target with default words `check the school email` opened the test app, typed the words into the box, tapped Send, and the test app logged `SENT:check the school email`. The wake report showed `Woken 1 of 1` and `Buffy — Sent to Freebuff: check the school email`. With the helper off, the wake failed with `Could not send. Turn on the Wake Hub helper in Accessibility settings.` The wake words from a Telegram-style `wake buffy: ...` text are covered by core tests only.
- The v0.2.0 APK is signed with the same key as v0.1.0 through v0.1.3, and `apksigner verify` passes with the same certificate SHA-256.

## What is not tested

- A real OnePlus 12. All device tests used an Android 15 emulator.
- The real Freebuff app. The emulator used a test app with one text box and a labeled **Send** button. The real Freebuff screen may have a different text box, a different Send button, or an extra screen before the message box.
- The OxygenOS Accessibility settings screens and the **Allow restricted settings** step on the OnePlus 12. The emulator turned the helper on with `adb`, not by hand in Settings.
- A real Telegram text with words on the phone. The word parsing and passing are covered by unit tests, and the typing/sending path was run with the target's default words on the emulator.
- Opening Freebuff from a real Telegram wake while Wake Hub is in the background on a real phone.
- A real Telegram app in the emulator. Telegram was not installed, so the explicit launcher activity and `tg://` routes are covered by unit tests only.
- A real Telegram bot and a real text (v0.1.0 was checked by Mike on his phone: notification, GitSync and Tasker worked).
- A real GitSync sync and a real Tasker task in the emulator. Neither app was installed on the emulator.
- Delivery with the screen off for hours, and OxygenOS battery management.
- Any phone other than Android.

## Build from source

No Gradle. The build uses JDK 17, Android SDK build-tools 35.0.0, platform android-35, and `zip`.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
bash build.sh
```

The script writes `dist/wake-hub-v0.2.0.apk`. Without signing files it writes an unsigned APK for a compile check. The signing key and passwords are kept in a private repo, not in this one. `signing/` is ignored.

Run the core tests:

```bash
JAVA_HOME=/path/to/jdk17 bash tests/run-tests.sh
```

## Privacy and limits

- The bot token is stored in the app's private storage. It is not in this repo and is not sent anywhere except Telegram.
- The bot token is a password. Anyone who has it can control the bot. If it leaks, open BotFather and use `/revoke`.
- The Freebuff helper uses Android Accessibility. Android shows a warning when you turn it on. The helper is limited to the Freebuff package and reads the screen only when a wake sends words.
- One phone per bot token.
- No analytics, no ads, no server of ours.
- Android can delay background network. The battery setting above helps.
- The GitSync intent is not an official public API. A GitSync update can change it.
- Freebuff can change its screen and break the helper. The wake report names the failed step.
- Android can still block some background app opens, even with the overlay permission.
- This is an Android app. It does not run on iOS.

## License

MIT. See [LICENSE](LICENSE).
