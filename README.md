# RGF Setup

**RGF Setup by RetroGodFox** sets up an Android gaming handheld in one run. Play on!

> I used RGF Setup on my Retroid Pocket Duo Lite and my AYN Odin 3 Portal, and it saved me a lot of time.
>
> — eXo173, first Patreon supporter

**To get started** after installing the APK:
1. On your SD card, put your games in a `roms` folder with one folder per console, using the [ES-DE folder names](https://gitlab.com/es-de/emulationstation-de/-/blob/master/USERGUIDE.md#supported-game-systems) (`psx`, `ps2`, `gc`, `switch` and so on). Most other common names work too. New to this? [Retro Game Corps' Android Emulation Starter Guide](https://retrogamecorps.com/2022/03/13/android-emulation-starter-guide/) explains it all.
2. Put your BIOS, firmware and keys in a `bios` folder on the same card.
3. Open RGF Setup and press Start.

**What it does, and with what:**
- **Trusted downloads.** It installs the emulators and front ends you pick straight from each project's official GitHub release, using [RJNY's Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack) as its trusted list of where each app comes from, and checks each download really is the app it asked for.
- **Proven settings.** RetroArch is set up from Retro Game Corps' RetroArch Starter Guide template, and other emulators follow his recommendations where he has them. Every setting was then tested on real handhelds.
- **Games folders, BIOS and firmware** pointed at your card for each emulator.
- **Controls**, including handhelds with only a D-pad.
- **Graphics and Turnip GPU drivers** picked for your handheld's Adreno (Snapdragon) graphics chip, including a driver made for the Retroid Pocket Duo's chip.
- **RetroAchievements:** enter your login once and it signs each supported emulator in.

![RGF Setup main screen](docs/screenshots/01-main-screen.png)

**In your language:** RGF Setup's screens come in English, Spanish, Portuguese (Brazil), French, German, Italian, Chinese (Simplified), Japanese, Filipino and Indonesian, following your handheld's language. Yours missing? [Join the Patreon](https://patreon.com/RetroGodFox) today to ask for it. Patreon members also get to select which apps get added to RGF Setup.

## Download
- **Everyone:** the newest APK is on the [Releases page](https://github.com/GetFoxed224/RGF-Setup/releases/latest).
- **Every new version comes out for everyone on the same day.** Emulators update too quickly to hold a release back.
- **Want to support it?** [Patreon](https://patreon.com/RetroGodFox) supporters choose which apps get dedicated support next, can ask me directly for features and improvements, and directly support the work on RGF Setup. For a one-off donation, [buy me a Ko-fi](https://ko-fi.com/retrogodfox).
- RGF Setup checks this page once a day and tells you when a newer version is out. You can turn that off in the app.

Install: download the APK on your handheld, open it, and allow "Install unknown apps" when Android asks. That's normal for apps outside the Play Store.

## Google Play Protect blocks the install?
Some devices block RGF Setup because it's installed from outside the Play Store. The likely reason is that it can use Android's Accessibility feature to press the setup buttons for you.

1. Only download RGF Setup from [this GitHub page](https://github.com/GetFoxed224/RGF-Setup/releases/latest) or [our Patreon](https://patreon.com/RetroGodFox).
2. Try the install again first. Sometimes it goes through the second time.
3. Still blocked? Open **Settings**, search for **Play Protect**, tap the gear icon and turn off **Scan apps with Play Protect**.
4. Install RGF Setup, then **turn Play Protect back on**. It protects the rest of your device.

We did this on a moto g57 with RGF Setup 1.0.4. With Play Protect back on, its scan said "No harmful apps found". RGF Setup is the first icon under "Recently scanned apps".

![Play Protect on a moto g57 after installing RGF Setup 1.0.4: No harmful apps found](docs/screenshots/06-play-protect.png)

## What it does
- Pick as many apps as you like on the Apps page, press **Install and set up**, and it handles them all in one go.
- If you already have an emulator set up the way you like it, RGF Setup asks before it touches it.
- Games on both internal storage and the SD card? It asks which one to use for each console.
- The Log page shows your last 5 runs: what worked, what didn't, and what's left for you to do by hand.
- Save your settings to the SD card and restore them on another handheld.
- It never deletes your games, BIOS, firmware or saves, and never buys anything for you. Store and Steam sign-ins are left to you.

Tested end to end on the Retroid Pocket 6, Flip 2, 5, 4 Pro, 3+, G2, Classic, Duo (and Duo Lite), Nova, Mini V2 and Pocket Flip; AYN Thor, Odin 3 and Odin 3 Portal; Anbernic RG557, RG 55G1, RG 47G1, RG DDS and RG 405V (and 406V); AYANEO Pocket Air Mini; and Konkr Pocket Block.

| Apps | Log and past runs | Storage question |
|---|---|---|
| ![Apps](docs/screenshots/02-apps-tick-several.png) | ![Log](docs/screenshots/03-log-and-past-runs.png) | ![Storage](docs/screenshots/05-storage-question.png) |

## Coming soon
- **Coming next:** Retroid Pocket 2 and 2S support, and GammaOS on the Retroid Pocket Duo.
- Later: tested settings for individual games.

## Built with AI
In the spirit of being upfront: RGF Setup is vibe coded with AI. I'm not a programmer by trade. I came up with the idea, decided how it should work and what it must never touch, and tested build after build on real handhelds, while AI wrote the code. If you find something odd, please tell me, because that's exactly how it gets better.

## Thank you
A huge thank you to **eXo173**, RGF Setup's first supporter on Patreon.

## Help and feedback
Something went wrong, or have an idea? Please [open an issue on GitHub](https://github.com/GetFoxed224/RGF-Setup/issues): say which handheld you have and attach the log (in the app: export the log). Every report makes RGF Setup better for everyone. You can also reach me on Discord: **retrogodfox**.

Support the project: [Patreon](https://patreon.com/RetroGodFox) · [Ko-fi](https://ko-fi.com/retrogodfox) · [YouTube @RetroGodFox](https://www.youtube.com/@RetroGodFox)

## Build it yourself
Android Studio (JDK 17+), then `gradlew app:assembleDebug`. Release builds are signed with RetroGodFox's private key, which is never in this repository; a build you make yourself is signed with your own debug key, so it can't update over an official release.

## Licence
The code is under the [GNU General Public License v3.0](LICENSE): you can use, study, change and share it, and any copy you share, changed or not, must stay under GPL-3.0 with its source available.

The names **RGF Setup** and **RetroGodFox**, the fox picture and the logo are not covered by the licence. If you share a changed version, please give it a different name and icon so nobody mistakes it for the official app.

RGF Setup doesn't include any games, BIOS, firmware or keys. Use your own legally obtained copies.
