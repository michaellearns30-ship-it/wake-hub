# Wake Hub

One Telegram text wakes a list of apps and tools on one Android phone.

Wake Hub is one small Android app. It talks to your own Telegram bot, keeps the list on the phone, and runs the list when you text `wake all`. There is no server of ours, no subscription, and no new account.

**Download:** [wake-hub-v0.1.3.apk](https://github.com/michaellearns30-ship-it/wake-hub/releases/download/v0.1.3/wake-hub-v0.1.3.apk)

v0.1.3 adds a **Use** button to the **Check** result. When Check cannot see the package but finds other Telegram-like packages, each one has a **Use** button. In the editor, **Use** fills that package name into the target. In the list, **Use** saves it to the target and runs Check again. The built-in **Open Telegram** preset now tries `org.telegram.messenger` first, then `org.telegram.messenger.web`, and picks the one the phone can see. If neither is visible, it keeps `org.telegram.messenger`. Everything else is the same as v0.1.2: the deep link if you set one, the app launch intent, the launcher activity, the `tg://` link for Telegram when the deep link field is blank, then a plain intent with the package name. Version name 0.1.3, version code 4. It uses the same signing key as v0.1.0, v0.1.1 and v0.1.2, so it installs over them and keeps your list.

## What it does

- Shows a notification.
- Opens an app, with an optional deep link.
- Sends a sync request to GitSync.
- Runs a Tasker task.
- Sends an Android broadcast for another automation tool.
- Runs the same list from the **Wake all** button.
- Checks an **Open an app** target without opening the app.
- Offers a **Use** button for each other Telegram-like package that Check can see.
- Shows a plain report: what worked, what failed, and why.

The list is edited on the phone. The app has one screen and one settings sheet.

## What you need

- An Android phone. Built and tested for Android 15, which the OnePlus 12 uses.
- Telegram on the phone.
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

## Wake it

- From Telegram: send `wake all`.
- From the phone: open Wake Hub and tap **Wake all**.

The last wake report shows each target and its result.

## Commands

| Text | What it does |
| --- | --- |
| `wake all` | Runs every target that is switched on. |
| `wake <name>` | Runs one target. The first word of the name is enough. Example: `wake gitsync`. |
| `status` | Shows the listener state and the last wake. |
| `help` | Shows the command list. |

Ordinary chat is ignored. Only the linked chat can run commands.

## Add or change targets

Tap **+ Add** on the main screen.

| Type | What to enter |
| --- | --- |
| **Phone notification** | The notification text. The target name is the title. |
| **Open an app** | The app package, for example `org.telegram.messenger` or `org.telegram.messenger.web`. A deep link is optional. Wake Hub tries the deep link, the launch intent, the launcher activity, `tg://` for Telegram when the deep link is blank, then a plain launch by package name. The reply names the route that worked. Tap **Check** in the list or the editor to see a dry test: package visible or not, package path, launch activity, and **Display over other apps**. If Check finds other Telegram-like packages, tap **Use** to put one in the target. |
| **GitSync sync** | Repo number (blank for the default repo) and an optional commit message. |
| **Run a Tasker task** | The exact task name. In Tasker, turn on **Preferences > Misc > Allow External Access**. |
| **Send an Android broadcast** | The action name, and an optional package to limit it to one app. |

Tap a target to edit it. Use the switch to keep a target in the list but skip it. Tap **Delete** twice to remove it.

If **Open an app** says `Package not visible: Wake Hub cannot see <package>`, the **Check** result shows the package name Wake Hub checked and any other Telegram-like packages it can see. Tap **Use** next to the right package. In the editor this fills the package field; in the list it saves the target and checks it again. Check the spelling, and check that the app is installed for this user profile. A work profile or app clone can hide the app.

## Phone settings that matter

Do these once after you connect Telegram:

- **Notifications:** allow them. The wake notification and the listener notice need this.
- **Display over other apps:** allow it. On some phones Android needs it to open an app while Wake Hub is in the background. The **Check** button shows whether it is on. If Wake Hub cannot open an app from Telegram and this setting is off, the reply gives the reason and adds `Also allow "Display over other apps" for Wake Hub.`
- **Battery:** set Wake Hub to unrestricted. On OxygenOS, open **Settings > Apps > Wake Hub > Battery** and allow background activity. If your version has **Auto-launch**, turn it on too.

The app shows an **Allow** button for each setting it still needs.

## What is tested

- 13 core tests pass: command parsing, target checks, list JSON, target selection, chat linking, token shape, Telegram client against a fake server, Telegram error handling, open-app launch order, open-app error text, open-app Check lines, Telegram preset package pick, and manifest app visibility.
- Open-app launch order is tested with a fake starter. A normal app tries the launch intent, the launcher activity, then the package intent. Telegram with a blank deep link adds the `tg://` link before the package intent. A deep link you set is tried first and does not add a second `tg://` step. The first step that works wins and is named in the reply. When Android gives no launch intent or launcher activity, the remaining steps are still tried.
- Error text is tested for a hidden package (`Package not visible: Wake Hub cannot see ...`), a visible package with no launch activity (`No launch activity found for ...`), a background security block (`Blocked by Android (background start): SecurityException...`), and a real `ActivityNotFoundException`. The reply never says `not installed`.
- Check lines are tested for a hidden package (visible `no`, path `not found`, activity `none`, overlay `off`, other Telegram-like packages) and a visible package (path, activity, launch intent, overlay `on`).
- The Telegram preset pick is tested: standard first when both names are visible, web when only web is visible, standard when only standard is visible, and standard when neither is visible.
- Manifest test checks `QUERY_ALL_PACKAGES` and the `<queries>` block for launch and deep-link intents.
- 42 browser UI checks pass at 360, 390, and 412 px wide (from v0.1.0; later page edits are checked for syntax only).
- On an Android 15 emulator (v0.1.0): the APK installs and opens; Wake all posts a real notification; the overlay and battery buttons open the correct Android screens; a fake token starts the foreground listener and shows a clear "Telegram rejected the bot token" message.
- On the Android 15 emulator (v0.1.2): the APK installs over v0.1.1 and keeps the target list. A Settings target with a bad deep link falls back and reports `Working. Opened with the launch intent.` A missing package reports `Could not open. Package not visible: Wake Hub cannot see com.example.not.installed.` The **Check** button in the list and editor shows the package visibility, path, launch activity, launch intent, and **Display over other apps** status. Version 0.1.2, code 3.
- On the Android 15 emulator (v0.1.3): the APK installs over v0.1.2 and keeps the target list. With a test package named `org.telegram.messenger.web` installed, the first-run **Open Telegram** preset uses `org.telegram.messenger.web`. With no Telegram-like package installed, it uses `org.telegram.messenger`. Check on a hidden `org.telegram.messenger` shows the other package with a **Use** button. In the editor, **Use** fills the package field. In the list, **Use** saves the package and Check then shows `Package visible: yes`. Version 0.1.3, code 4.
- The v0.1.3 APK is signed with the same key as v0.1.0, v0.1.1 and v0.1.2, and `apksigner verify` passes.

## What is not tested

- A real OnePlus 12. All device tests used an Android 15 emulator.
- Opening Telegram from a real Telegram wake on the OnePlus 12 with v0.1.3, and the **Check** result from that phone. This is what Mike must check.
- A real Telegram app in the emulator. Telegram was not installed, so the explicit launcher activity and `tg://` routes are covered by unit tests only.
- A real Telegram bot and a real text (v0.1.0 was checked by Mike on his phone: notification, GitSync and Tasker worked).
- A real GitSync sync and a real Tasker task in the emulator. Neither app was installed on the emulator.
- Opening an app from a real Telegram wake while Wake Hub is in the background on a real phone. Opening from the button was tested on the emulator.
- Delivery with the screen off for hours, and OxygenOS battery management.
- Any phone other than Android.

## Build from source

No Gradle. The build uses JDK 17, Android SDK build-tools 35.0.0, platform android-35, and `zip`.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
bash build.sh
```

The script writes `dist/wake-hub-v0.1.3.apk`. Without signing files it writes an unsigned APK for a compile check. The signing key and passwords are kept in a private repo, not in this one. `signing/` is ignored.

Run the core tests:

```bash
JAVA_HOME=/path/to/jdk17 bash tests/run-tests.sh
```

## Privacy and limits

- The bot token is stored in the app's private storage. It is not in this repo and is not sent anywhere except Telegram.
- The bot token is a password. Anyone who has it can control the bot. If it leaks, open BotFather and use `/revoke`.
- One phone per bot token.
- No analytics, no ads, no server of ours.
- Android can delay background network. The battery setting above helps.
- The GitSync intent is not an official public API. A GitSync update can change it.
- Android can still block some background app opens, even with the overlay permission.
- This is an Android app. It does not run on iOS.

## License

MIT. See [LICENSE](LICENSE).
