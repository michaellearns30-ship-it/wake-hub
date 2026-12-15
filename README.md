# Wake Hub

One Telegram text wakes a list of apps and tools on one Android phone.

Wake Hub is one small Android app. It talks to your own Telegram bot, keeps the list on the phone, and runs the list when you text `wake all`. There is no server of ours, no subscription, and no new account.

**Download:** [wake-hub-v0.1.0.apk](https://github.com/michaellearns30-ship-it/wake-hub/releases/download/v0.1.0/wake-hub-v0.1.0.apk)

## What it does

- Shows a notification.
- Opens an app, with an optional deep link.
- Sends a sync request to GitSync.
- Runs a Tasker task.
- Sends an Android broadcast for another automation tool.
- Runs the same list from the **Wake all** button.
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
| **Open an app** | The app package, for example `org.telegram.messenger`. A deep link is optional. |
| **GitSync sync** | Repo number (blank for the default repo) and an optional commit message. |
| **Run a Tasker task** | The exact task name. In Tasker, turn on **Preferences > Misc > Allow External Access**. |
| **Send an Android broadcast** | The action name, and an optional package to limit it to one app. |

Tap a target to edit it. Use the switch to keep a target in the list but skip it. Tap **Delete** twice to remove it.

## Phone settings that matter

Do these once after you connect Telegram:

- **Notifications:** allow them. The wake notification and the listener notice need this.
- **Display over other apps:** allow it. This lets a Telegram wake open an app while Wake Hub is in the background.
- **Battery:** set Wake Hub to unrestricted. On OxygenOS, open **Settings > Apps > Wake Hub > Battery** and allow background activity. If your version has **Auto-launch**, turn it on too.

The app shows an **Allow** button for each setting it still needs.

## What is tested

- 8 core tests pass: command parsing, target checks, list JSON, target selection, chat linking, token shape, Telegram client against a fake server, and Telegram error handling.
- 42 browser UI checks pass at 360, 390, and 412 px wide: Wake all, add, edit, delete, switches, token checks, setup, reliability, and no horizontal overflow.
- On an Android 15 emulator: the APK installs and opens; Wake all posts a real notification; an **Open an app** target opened Android Settings; the overlay and battery buttons open the correct Android screens; a fake token starts the foreground listener and shows a clear "Telegram rejected the bot token" message.
- The APK is signed and `apksigner verify` passes.

## What is not tested

- A real OnePlus 12. All device tests used an Android 15 emulator.
- A real Telegram bot and a real text. No real bot token was used.
- A real GitSync sync and a real Tasker task. Neither app was installed on the emulator.
- Opening an app from a real Telegram wake while Wake Hub is in the background. Opening from the button was tested.
- Delivery with the screen off for hours, and OxygenOS battery management.
- Any phone other than Android.

## Build from source

No Gradle. The build uses JDK 17, Android SDK build-tools 35.0.0, platform android-35, and `zip`.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
bash build.sh
```

The script writes `dist/wake-hub-v0.1.0.apk`. Without signing files it writes an unsigned APK for a compile check. The signing key and passwords are kept in a private repo, not in this one. `signing/` is ignored.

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
