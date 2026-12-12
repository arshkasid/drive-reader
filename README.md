# Drive Reader

Drive Reader is an Android app that reads your incoming notifications aloud through your earbuds or car audio while you drive. It only reads: it cannot reply, and it never sends anything anywhere.

- Everything happens on the phone. The app has no internet permission, no AI and no analytics.
- Speech uses the phone's own text to speech engine and plays like navigation directions, so music is lowered (ducked) while a message is read.
- Works on Android 8.0 (API 26) and newer. Built for Android 15 (API 35).

## Download

**[Download DriveReader-debug.apk](https://github.com/arshkasid/drive-reader/raw/main/DriveReader-debug.apk)** (about 20 MB). Open this link on your Android phone, then follow the install steps below.

## What it does

- **Driving mode**: when on, new notifications are read aloud. Turn it on or off from the app, a home screen widget, the Quick Settings tile, the driving notification, or automatically when the phone connects to your car's Bluetooth.
- **Per app choice** (Apps screen), three options for each app:
  - **Read**: "WhatsApp. Anna says: On my way." Messaging style notifications use the newest message.
  - **Announce** (default for most apps): "Notification from Gmail", at most once per minute per app.
  - **Mute**: nothing is said.
  - WhatsApp, WhatsApp Business, Google Messages, Samsung Messages, Telegram, Signal and the Google and Samsung phone apps start on Read.
- **Message length**: Short (120 characters), Medium (250) or Long (500). Longer messages are cut at a sentence or word and end with "... and more".
- **Code messages**: messages that look like program code are summarized as "{App}. {Name} sent a code snippet", or read anyway if you prefer.
- **Verification codes**: one time codes are replaced by "{App} sent a verification code" (on by default).
- **Links** are spoken as "a link".
- **Only with headphones or car audio**: optional, stays silent when sound would come from the phone speaker.
- **Speech speed**: 0.5x to 2.0x, with a preview.
- **Ongoing notification** while driving mode is on, showing the last message read, with Stop reading, Repeat last, Pause 15 min (or Resume) and Turn off buttons.
- **Pause**: stops reading for 15 minutes, then resumes by itself.

## Install the debug APK on your phone

The ready built file is `DriveReader-debug.apk` in the root of this repository.

1. Download it on the phone with the link above, or copy `DriveReader-debug.apk` to the phone: USB cable (copy it to the Download folder), Google Drive, a messaging app you send to yourself, or `adb install DriveReader-debug.apk` if you have Android platform tools.
2. On the phone, open the file with the Files app (or tap the download).
3. Android asks to allow installs from this source. Tap **Settings**, switch on **Allow from this source** for the app you opened the file with (Files, Chrome, Drive...), then go back.
4. Tap **Install**. Google Play Protect may warn that the app is unknown (it is a self built debug app): choose **Install anyway** if you trust this build.
5. Optional: switch **Allow from this source** off again afterwards.

The debug APK is signed with the local debug key. To update, install a newer debug APK built on the same machine; an APK built elsewhere has a different key, so uninstall the old one first.

## First run setup

Open Drive Reader. The Setup screen walks you through each step and shows a live status (Done, Needed, Optional). It re-checks every time you come back to the app.

1. **Notification access** (needed). Tap **Open settings**, find Drive Reader in the list and switch it on, then confirm. Without it nothing can be read.
   - Android 13+ on a sideloaded app: if the switch is greyed out, open **App info** for Drive Reader, tap the three dot menu in the top corner, choose **Allow restricted settings**, then try again.
2. **Show notifications** (Android 13+). Tap **Allow**. This lets Drive Reader show the ongoing driving notification with its buttons. Driving mode still works without it, but you lose those buttons. If you dismissed or denied the dialog earlier, tap the button again; if Android no longer shows the dialog, the app opens App info so you can switch notifications on there.
3. **Nearby devices / Bluetooth** (Android 12+, optional). Tap **Allow** if you want driving mode to start and stop with your car. Then go to **Settings > Car Bluetooth**, pick your car from the list of paired devices, and keep **Start with the car** switched on. Pair the phone with the car first in the system Bluetooth settings.
4. **Battery optimization** (optional but recommended on Samsung, Xiaomi, Huawei, OnePlus, Oppo, Vivo and similar phones). These phones often stop apps in the background, which can stop reading after a while. In the list that opens, set Drive Reader to **Not optimized** or **Unrestricted**. On Samsung, also check **Settings > Battery > Background usage limits** and make sure Drive Reader is not in Sleeping or Deep sleeping apps. On Xiaomi, set **Autostart** on and battery saver to **No restrictions**.

Then go to **Apps** and choose Read, Announce or Mute for the apps you care about, and check **Settings** for message length, voice speed and the other options. **Test voice** on the home screen plays a sample sentence.

## Widgets and the Quick Settings tile

**Home screen widgets**: long press an empty spot on the home screen, tap **Widgets**, find **Drive Reader** and drag one of these to the home screen:

- **Driving mode toggle** (1x1): shows On, Off or Paused. Tap to switch driving mode on or off.
- **Driving mode status** (4x1, resizable): status line (Driving mode on, Off or Paused until 10:45), the last message read, and buttons Stop, Pause or Resume, and On/Off. Tap the text to open the app. Make it taller (4x2) for labeled buttons. At 3 cells wide it shows Stop and Off while on, and Resume and Off while paused.

**Quick Settings tile**: swipe down twice from the top of the screen, tap the pencil (edit) icon, find **Driving mode** in the available tiles and drag it into your active tiles.

- Tap the tile: turn driving mode on or off. On a locked phone with a PIN, pattern or password, turning it on asks you to unlock first (so nobody can make the phone read your messages aloud without unlocking). Turning it off works while locked.
- Long press the tile: opens Drive Reader's Settings screen.

## Build from source

Requirements: JDK 17 or newer (tested with JDK 21), the Android SDK with platform 35 and build tools, and internet access for the first Gradle run (to download dependencies).

1. Point Gradle at the SDK: create `local.properties` in the project root with `sdk.dir=/path/to/android-sdk` (or set `ANDROID_HOME`).
2. Build, test and lint:

   ```
   ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
   ```

3. The APK is at `app/build/outputs/apk/debug/app-debug.apk`. Install it with `adb install -r app/build/outputs/apk/debug/app-debug.apk` or copy it to the phone as described above.

Project layout (package `app.drivereader`):

- `core/`: settings, driving state, action names, shared interfaces.
- `reader/`: notification listener service, decision logic, text cleanup and the text to speech wrapper.
- `driving/`: driving mode controller, ongoing notification, action and car Bluetooth receivers.
- `surfaces/`: Glance widgets, Quick Settings tile.
- `ui/` and `MainActivity`: Compose screens (Home, Setup, Apps, Settings).

## Test on your phone

There is no automated device test, so please go through this list once on a real phone. You need a second phone (or a friend) to send you messages. Earbuds or a car with Bluetooth help for the audio tests.

### Setup and basics

- [ ] Setup screen: every step shows Needed before and Done after you grant it, also after you leave the app and come back.
- [ ] Home without notification access shows the "Notification access is off" banner.
- [ ] **Test voice** on Home speaks the sample sentence. Leaving the screen while it speaks stops it.
- [ ] Settings > Speech speed: moving the slider and tapping Preview speaks at the new speed. Incoming messages use the same speed.
- [ ] If Test voice shows "Text to speech is not available", install or enable a speech engine (Google Speech Services) under system Settings > Accessibility or System > Text-to-speech output.

### Reading in each mode

Turn driving mode on, then send yourself messages:

- [ ] App on **Read** (for example WhatsApp or SMS): you hear "{App}. {Sender} says: {message}".
- [ ] Two messages in a row in the same chat: each new message is read once; the notification updating does not repeat the old one.
- [ ] Same short text twice ("Ok", wait, "Ok" again): both are read.
- [ ] App on **Announce** (for example Gmail): you hear "Notification from Gmail". A second email within a minute is not announced; one after a minute is.
- [ ] App on **Mute**: nothing is said.
- [ ] Driving mode off: nothing is read at all.
- [ ] Group chats and apps that bundle notifications: the summary notification ("3 new messages") is not read on its own.
- [ ] Ongoing notifications (music player, navigation, downloads) are never read.

### Message content

- [ ] **Code snippet**: send `if (x > 0) { return y; }` or a few lines of code. With "Say sent a code snippet" you hear "{App}. {Sender} sent a code snippet". With "Read anyway" the text is read.
- [ ] **Long message**: send a paragraph of 600+ characters. With Short, Medium and Long the reading stops at roughly 120, 250 and 500 characters, at a sentence or word, and ends with "... and more".
- [ ] **Verification code (OTP)**: send "Your verification code is 482913". With Hide verification codes on you hear "{App} sent a verification code"; with it off the code is read.
- [ ] **Links**: send "Look at https://example.com/some/page". You hear "a link" instead of the address.

### Headphones only

- [ ] Turn on "Only with headphones or car audio". With nothing connected, messages are not read.
- [ ] Connect wired or Bluetooth earbuds (or the car): messages are read again.
- [ ] Music playing in the earbuds is lowered while a message is read and returns to normal volume afterwards.
- [ ] A phone call during reading stops the reading; after the call, music returns to normal volume.

### Car Bluetooth auto on and off

- [ ] Settings > Car Bluetooth: your paired devices are listed; choose the car.
- [ ] With "Start with the car" on, connecting to the car turns driving mode on (notification appears, widgets and tile update).
- [ ] Disconnecting (engine off, or Bluetooth off on the phone) turns driving mode off.
- [ ] Connecting another Bluetooth device (earbuds) does not change driving mode.
- [ ] With "Start with the car" off, connecting the car does nothing.

### Driving notification buttons

With driving mode on, look at the "Driving mode on" notification (also on the lock screen):

- [ ] The collapsed notification shows Stop, Pause and Off buttons; on the lock screen it shows the status without message text.
- [ ] Expanded, it shows the last message read and Stop reading, Repeat last, Pause 15 min and Turn off.
- [ ] **Stop reading** while a long message is read: speech stops right away.
- [ ] **Repeat last**: the last message is read again.
- [ ] **Pause 15 min**: title changes to "Paused until {time}", the button becomes Resume, and new messages are not read.
- [ ] **Resume**: reading starts again right away and the title is back to "Driving mode on".
- [ ] **Turn off**: notification disappears, driving mode is off everywhere.
- [ ] Tapping the notification body opens the app.

### Widgets

- [ ] **Toggle widget**: tap switches on and off; the icon and label match the app, also after changing the mode from the tile or the notification.
- [ ] **Status widget**: status line and last message update after each message read.
- [ ] Status widget **Stop** stops speech, **Pause** pauses (button turns into Resume), **Resume** resumes, **Turn on** and **Off** switch driving mode.
- [ ] Resize the status widget to 3 wide, 4 wide, 5 wide and 4x2: the layout adapts and the buttons still work.
- [ ] Dark mode and light mode both look readable.

### Quick Settings tile

- [ ] Tap: driving mode on (tile highlighted, subtitle On), tap again: off.
- [ ] While paused the tile stays highlighted and shows "Paused until {time}".
- [ ] Phone locked with a PIN: tapping the tile to turn on asks you to unlock first; turning off works without unlocking.
- [ ] Long press: opens Drive Reader's Settings screen.

### Pause auto resume

- [ ] Pause from the notification or a widget, then wait 15 minutes (lock the phone meanwhile). Afterwards a new message is read again, and the notification, widgets and tile show "Driving mode on" again. On some phones the automatic resume can be a few minutes late in deep sleep; the first message read after the pause ends also updates them.
- [ ] Pause, then restart the phone before the 15 minutes are up: after the restart the pause still ends on time.

## Known limitations

- **Short previews only**: some apps put only a preview ("New message" or "2 new messages") in their notifications, or hide content until the phone is unlocked. Drive Reader can only read what the notification contains.
- **Sensitive content on Android 15+**: Android may hide the text of some notifications (for example one time codes) from notification listeners and pass a placeholder instead. Drive Reader then reads that placeholder, not the real text.
- **Swipeable notification**: on Android 14 and newer, users can swipe away the ongoing driving notification. Driving mode stays on; the notification comes back the next time a message is read or the mode changes.
- **Notification buttons**: Android shows at most three standard buttons, so the full set of four lives in the expanded notification; the collapsed view has compact Stop, Pause and Off buttons. How the custom notification looks can vary between phone brands.
- **Background limits**: aggressive battery savers (Samsung, Xiaomi and others) can stop the notification listener or delay the widget updates. See the battery step in setup.
- **Pause timer**: auto resume uses an inexact alarm (no special permission needed), so on a sleeping phone the notification and widgets can switch back a few minutes late. Reading itself resumes on time.
- **Your own replies**: when the newest message in a chat is your own reply, the newest message from someone else is used instead, and it is not read again if it was already read.
- **Verification code detection** is a heuristic: messages like "code freeze starts 2025" can be treated as codes and hidden while Hide verification codes is on.
- **During a phone call**, nothing is spoken (not even Test voice), so the reader never talks over a call.
- **Stop reading and Repeat last** need notification access. Without it, those buttons do nothing.
- **Text to speech** must be installed and enabled on the phone (most phones ship Google or Samsung speech). If none is available, the app shows a message on Test voice and stays silent while driving.
- The Apps screen sorts apps when it opens (Read first). An app whose mode you change moves only the next time you open the screen.
