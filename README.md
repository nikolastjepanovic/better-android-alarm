<div align="center">

<img src="docs/icon.png" width="96" alt="Better Alarm icon" />

# Better Alarm

**An Android alarm clock that actually gets you out of bed: solve a quick sum to dismiss it, it always rings at full volume, and it keeps working after the phone restarts.**

Free and open source · Android 5.0 and newer · Phones & tablets · English & Hrvatski · Online only when you check for updates

[![Latest release](https://img.shields.io/github/v/release/nikolastjepanovic/better-android-alarm?label=download)](https://github.com/nikolastjepanovic/better-android-alarm/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/nikolastjepanovic/better-android-alarm/total)](https://github.com/nikolastjepanovic/better-android-alarm/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%205.0%2B-3DDC84)

**[Download](#download)** · [Features](#features) · [Permissions](#permissions-and-why) · [Building from source](#building-from-source) · [Known limitations](#known-limitations) · [License](#license)

<img src="docs/screenshots/alarms.png" width="24%" alt="Alarm list" />
<img src="docs/screenshots/edit.png" width="24%" alt="Editing an alarm" />
<img src="docs/screenshots/ringing.png" width="24%" alt="Ringing alarm with quiz" />
<img src="docs/screenshots/bulk.png" width="24%" alt="Editing many alarms at once" />

</div>

---

## Why?

Every alarm I tried had the same problems: it was too quiet when the phone was turned down, it was way too easy to swipe away half asleep, and two alarms close together would ring on top of each other. So I made my own.

## Features

- **Solve to dismiss.** The alarm keeps ringing until you solve a quick math problem (like `4 + 3`). Choose easy, medium or hard and 1–3 problems. A wrong answer just gives you a new one.
- **Always loud.** While ringing, the alarm volume goes to max and stays there, even if the phone is on silent or vibrate or someone presses the volume buttons. Your volume is put back afterwards.
- **One alarm at a time.** If another alarm goes off while one is ringing, it waits and rings after you've dealt with the first one.
- **No more alarms today.** Already awake? One tap turns off every alarm until midnight. Your alarms and their settings stay exactly as they are and ring again from tomorrow.
- **Choose how long it rings.** Until you stop it, or 1, 5, 10, 15 or 30 minutes. If nobody stops it in time, it goes quiet, leaves a missed alarm notification and lets the next waiting alarm ring.
- **Survives power loss.** If the battery dies or the phone restarts, alarms are set again on boot. When the phone is back on, only one alarm rings, even before you unlock it: the one that was ringing, or else the latest one missed within the last hour. Any other missed alarms show up as notifications instead of ringing one after another.
- **Edit many alarms at once.** Pick one rule (sound, label, quiz on/off, difficulty, number of problems, vibration, repeat days, on/off, shift time or ring length) and apply it to all alarms or only the ones you select. Nothing else changes.
- **Reminders.** One-off, daily, weekly or monthly. They come in as normal notifications or, if you want, ring loudly like an alarm.
- **16 built-in sounds.** Six clear, gentler ones, plus ten loud, piercing ones for heavy sleepers (siren, fire alarm, digital watch, referee whistle and more). You can also use any alarm sound on your phone.
- **English and Croatian.** English by default. Switch to Hrvatski under **Settings → Language** in the app.
- **Updates from inside the app.** **Settings → Check for updates** looks for a newer release here on GitHub, downloads it and opens Android's install screen. Your alarms stay.
- **Private.** The app goes online only when you tap **Check for updates**, and then only talks to GitHub. No ads, no tracking, no accounts.

## Download

Get the latest version from **[Releases](https://github.com/nikolastjepanovic/better-android-alarm/releases/latest)**.

| You want | Download |
|---|---|
| **The app** (one APK for every phone and tablet) | `BetterAlarm-<version>.apk` |

**Requirements:** Android 5.0 (Lollipop) or newer. Phones and tablets, portrait and landscape. Tested on emulators running Android 5.0, 6.0, 8.0, 9, 11, 13, 15 and 16.

> [!NOTE]
> The app isn't on Google Play, so Android will ask you to allow installing apps from your browser or file manager the first time. Google Play Protect may also show *"Unsafe app blocked"* or *"App scanned"* for apps it hasn't seen before. Tap **More details → Install anyway**. You can [verify the file](#verify-your-download) first.

### Install

1. Download the APK on your phone (or copy it over from your PC).
2. Open it and tap **Install**. If asked, allow installing apps from this source.
3. Open the app and go to **Settings**. Turn on everything marked in red.
4. Tap **Test in 10 seconds** and lock your phone to see what it looks like.

**Updating:** from version 1.0.2, open **Settings → Check for updates** in the app. The first time, Android asks you to allow Better Alarm to install apps. You can also install a new APK over the old one by hand. Your alarms and reminders stay either way. **To remove it:** uninstall it like any other app. Nothing is left behind.

### Verify your download

Every release lists the **SHA-256** hash of the APK and a link to its **VirusTotal** scan in the release notes.

```powershell
Get-FileHash .\BetterAlarm-1.0.0.apk -Algorithm SHA256
```

On Linux or macOS: `sha256sum BetterAlarm-1.0.0.apk`

## Permissions, and why

| Permission | Why |
|---|---|
| Notifications | Needed to show the alarm screen over the lock screen |
| Exact alarms | Rings on the exact minute, not "around" it |
| Full-screen alerts | Shows the quiz when the phone is locked |
| Ignore battery optimizations (optional) | Stops aggressive battery savers from killing alarms |
| Display over other apps (optional) | Pops the quiz up even while you're using the phone |
| Run at startup | Re-schedules alarms after a reboot |
| Internet | Only for **Check for updates**: asks GitHub for the latest release and downloads it |
| Install apps | Lets the app hand a downloaded update to Android's installer. Android always asks you first |

On Xiaomi, Huawei, Oppo, Vivo and similar phones, also enable **Autostart** for the app. There's a shortcut in Settings.

### "Restricted setting" when allowing a permission

On Android 13 and newer, apps installed from an APK (not from Google Play) are blocked from some special permissions at first. If Android says access was denied or the setting is restricted:

1. Open **Settings → Apps → Better Alarm** (the app shows a button for this).
2. Tap **⋮** in the top right corner and choose **Allow restricted settings**. Confirm with your PIN or fingerprint.
3. Go back to Better Alarm and tap **Enable** again.

The **⋮** option only shows up after you've tried to turn the permission on once. *Display over other apps* is optional: alarms ring and show the quiz without it.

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

### Publishing a release

The in-app updater reads the latest GitHub release. For it to find a new version:

1. Raise `android:versionCode` and `android:versionName` in `AndroidManifest.xml`.
2. Build with `.\build.ps1`. The APK must be signed with the same `budilica.keystore` as before, or Android refuses the update.
3. Create a release with the tag `v<versionName>` (for example `v1.0.2`) and attach the APK (any file name ending in `.apk`).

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

## License

Better Alarm is **free to use** under the [MIT License](LICENSE).

© 2026 [Nikola Stjepanovic](https://github.com/nikolastjepanovic)

<div align="center">
<sub>Made by <a href="https://github.com/nikolastjepanovic">Nikola Stjepanovic</a></sub>
</div>
