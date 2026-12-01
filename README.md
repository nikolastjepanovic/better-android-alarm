# Better Alarm

An Android alarm clock that actually gets you out of bed.

Every alarm I tried had the same problems: it was too quiet when the phone was turned down, it was way too easy to swipe away half asleep, and two alarms close together would ring on top of each other. So I made my own.

<p align="center">
  <img src="docs/screenshots/alarms.png" width="24%" />
  <img src="docs/screenshots/edit.png" width="24%" />
  <img src="docs/screenshots/ringing.png" width="24%" />
  <img src="docs/screenshots/bulk.png" width="24%" />
</p>

## Features

- **Solve to dismiss.** The alarm keeps ringing until you solve a quick math problem (like `4 + 3`). Choose easy, medium or hard and 1–3 problems. A wrong answer just gives you a new one.
- **Always loud.** While ringing, the alarm volume goes to max and stays there, even if the phone is on silent or vibrate or someone presses the volume buttons. Your volume is put back afterwards.
- **One alarm at a time.** If another alarm goes off while one is ringing, it waits and rings after you've dealt with the first one.
- **Survives power loss.** If the battery dies or the phone restarts, alarms are set again on boot. An alarm that was ringing, or was missed within the last hour, rings as soon as the phone is back on, even before you unlock it.
- **Edit many alarms at once.** Pick one rule (sound, label, quiz on/off, difficulty, number of problems, vibration, repeat days, on/off or shift time) and apply it to all alarms or only the ones you select. Nothing else changes.
- **Reminders.** One-off, daily, weekly or monthly. They come in as normal notifications or, if you want, ring loudly like an alarm.
- **Six built-in sounds** made for waking up: loud and clear, not a siren. You can also use any alarm sound on your phone.
- **English and Croatian.** Follows the phone's language. On Android 13+ you can also pick the app's language in system settings.
- **No internet permission.** The app can't send anything anywhere. No ads, no tracking, no accounts.

## Requirements

- Android 5.0 (Lollipop) or newer
- Works on phones and tablets, portrait and landscape

Tested on emulators running Android 5.0, 6.0, 8.0, 9, 11, 13, 15 and 16.

## Install

1. Download `BetterAlarm-x.y.z.apk` from the [latest release](../../releases/latest).
2. Open it on your phone. If asked, allow installing apps from this source.
3. Open the app and go to **Settings**. Turn on everything marked in red.
4. Tap **Test in 10 seconds** and lock your phone to see what it looks like.

### Permissions, and why

| Permission | Why |
|---|---|
| Notifications | Needed to show the alarm screen over the lock screen |
| Exact alarms | Rings on the exact minute, not "around" it |
| Full-screen alerts | Shows the quiz when the phone is locked |
| Ignore battery optimizations (optional) | Stops aggressive battery savers from killing alarms |
| Display over other apps (optional) | Pops the quiz up even while you're using the phone |
| Run at startup | Re-schedules alarms after a reboot |

On Xiaomi, Huawei, Oppo, Vivo and similar phones, also enable **Autostart** for the app. There's a shortcut in Settings.

## Building from source

The project doesn't use Gradle. It's built directly with the Android SDK tools, so there are no dependencies to download.

You need:
- JDK 17
- Android SDK with `platforms;android-34` and `build-tools;36.0.0`

Then on Windows:

```powershell
.\build.ps1
```

The script generates the alarm sounds (`tools/SoundGen.java`), compiles resources and code, and writes a signed `Budilica.apk`. On the first run it creates a local signing key, `budilica.keystore`. Keep that file safe, because updates have to be signed with the same key.

## Project layout

```
src/app/budilica/   app code (plain Java, Android framework only)
res/                icons, sounds, themes, translations (values = English, values-hr = Croatian)
tools/              sound and icon generators
build.ps1           build script
```

## Known limitations

- Nothing can ring while the phone is completely switched off.
- "Total silence" Do Not Disturb mode and force-stopping the app in system settings block alarms. That's how Android works for every app.
