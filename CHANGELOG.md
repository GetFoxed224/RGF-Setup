# Changelog

## 1.0.5 (1 Jan 2027)

File: `RGFSetup-1.0.5.apk` (versionName 1.0.5, signed RetroGodFox). Installs over 1.0.4; nothing to uninstall. Its checksums are on the release page.

### TL;DR
- **Two more handhelds:** Anbernic RG 47G1 and Retroid Pocket Flip.
- **Changed your SD card?** Emulators set up with an old card now get the new card's games folder too. The old folders are kept.
- **Finds your games wherever they are:** RGF Setup now looks through your SD card and internal storage for games by the files in them, before anything is set up, and again while your apps download. A folder no longer has to be named after the console.
- **The right games folder:** before the run RGF Setup asks "Are these the right folders?" and shows each one in plain words, such as SD card › ROMs › Xbox 360, with a button to choose another. It also tells you when you pick a folder that isn't a games folder.
- **PS2 on two screens:** ARMSX2 3.1 can show health, ammo and maps on the second screen of handhelds like the AYN Thor and Retroid Pocket Duo. RGF Setup turns it on when it sets up ARMSX2 for the first time.
- **Five more emulators set up for you:** SeedlessDS, DolphinCS, Dolphin MMJR2, ARMSX2 Nightly and Eden Nightly. Tick the ones you want.
- **360 Bones (Xbox 360):** a brand-new emulator, set up for you when you tick it. It is experimental and its source code isn't public.
- **Frame generation:** own Lossless Scaling on Steam? Pick your Lossless.dll once at the start and RGF Setup gives it to the emulators that can use it, starting with 360 Bones.
- **Pantas front end:** RGF Setup adds the RetroArch cores Pantas uses and gives it your BIOS and save folders, for phones, tablets and handhelds.
- **Newest app versions supported:** ARMSX2 3.1, ARMSX3 1.10.5, PokeDaisy 1.7.3, Joey64 0.3.1 and more (list below).
- **DuckStation, Cemu and WatermelonU:** their downloads changed this month. RGF Setup follows.
- **Everything translated:** the app list, artwork page, results and pairing steps now show in all 9 languages too.
- **UI and UX improvements** to the setup screens.
- **Bug fixes:** setups that stopped part-way, apps left waiting on their games folder page, Amiga in RetroArch, and Switch keys and firmware (details under Fixed).

**Coming next**
- More handhelds re-checked with the new app versions
- Better translations with help from native speakers

Play on!

### New
- **ES-DE uses the emulator you ticked** for PS1, PS2 and Xbox (DuckStation or ARMSX1, NetherSX2 or ARMSX2, hakuX or X1 Box). Another emulator you picked in ES-DE yourself is kept.
- **ARMSX1 on the Snapdragon G1 Gen 2** (RG 47G1) is set to OpenGL. Its Vulkan mode closed games on this chip.
- **Retroid buttons:** Dolphin and Cemu now follow the letters printed on the buttons when Controller style is set to Retro.
- **ARMSX2 second screen:** tested in play on the AYN Thor and Retroid Pocket Duo. Already using ARMSX2? Turn it on in its pause menu, under Features. The special panels are made by ARMSX2 for certain games and disc regions; other games get buttons for save states and fast-forward.
- **SeedlessDS** (DS), **DolphinCS** and **Dolphin MMJR2** (GameCube and Wii), **ARMSX2 Nightly** (PS2) and **Eden Nightly** (Switch) are now set up for you. They are never ticked by themselves. The nightlies are test builds: they sit beside the normal versions and can have bugs.
- **360 Bones** (Xbox 360): RGF Setup installs it from [its GitHub page](https://github.com/aedurappa/360Bones) and picks your Xbox 360 games folder. It is never ticked by itself. It needs Android 11 or newer and a Snapdragon chip is recommended. Good to know: its maker hasn't published the source code. We looked through the app and found no sign of anything harmful, but that is not a guarantee.
- **Lossless.dll:** put your own copy (from Lossless Scaling on Steam) in Download or your bios folder, or choose it at the start of the setup. RGF Setup puts it in 360 Bones, Eden Nightly, Eden Duo, Lemon and Cemu Plus, and in Eden once your version supports it. ARMSX2 and ARMSX3 keep it inside the app, so RGF Setup tells you where to pick it. Frame generation stays off until you turn it on. RGF Setup never supplies or downloads the file. Version 3.2.2 works; see the note on 3.3 below.
- **Pantas:** install it free from Google Play, then run RGF Setup. Pantas starts its games through RetroArch, and games stayed on a black screen when a core it wanted was missing. RGF Setup now adds those cores. Known limit: in our test Pantas couldn't start games from an SD card; games on internal storage worked. Arcade games started from Pantas also need a game file that suits the core it picks; if one stays black, start it from RetroArch with FBNeo.
- **Install only:** Gameplay (PC games), driver tools and handheld tools like Driver Driver can be installed from the app list. You set them up yourself.
- **WatermelonU:** the two-screen Wii U emulator is now an app of its own. It is set up like Cemu.
- **DuckStation** left the app list RGF Setup uses, and its old download link is gone. If you tick it and don't have it, RGF Setup opens its free Google Play page.
- **Handhelds with 4 GB of memory:** apps that are finished with are closed before the next one opens.
- **Built-in RetroArch:** on a brand-new Anbernic handheld, RetroArch is opened once first so that its settings can be made.
- **Files and folders:** PlayStation firmware is found in a BIOS folder inside a second Roms folder, folders with a space at the end of their name work, and the SD card is found in more file pickers.
- **UI and UX improvements to the setup screens:** clearer buttons, wording and folder names, questions that come up on the tab you are on, and an end screen that shows only the apps you picked.
- **Lossless.dll checked up front:** pick a version the emulators can't use yet (3.3) and RGF Setup says so straight away.
- **Quicker on big cards:** RGF Setup skips through long folder lists when it chooses a games folder for an emulator. On a card with about 250 console folders, choosing the Xbox 360 folder went from 78 to 43 seconds on the Retroid Pocket Duo.
- **DroidDeck** moved its downloads to [GitLab](https://gitlab.com/droiddeck/DroidDeck) while its GitHub page is unavailable. RGF Setup now downloads it from there.
- **Icons** for the newest apps in the list.

### Version support added
- ARMSX2 3.1, ARMSX3 1.10.5, ARMSX1 0.7.2
- Dolphin 2612
- Joey64 0.3.1, PokeDaisy 1.7.3, Peanuts Native 0.2.3
- Azahar RF 097eb754f
- Cemu 0.5 (its new project), WatermelonU 0.0.1
- GBA DS 1.9.6, GBA Duo 1.0.8, Retro DS 2.0.2
- Bachata S4 0.2.8 and CapyPS5 0.4.1 (installed only)
- SeedlessDS 1.0.4, DolphinCS 2612-21, Dolphin MMJR2 U24.07.02-2407
- ARMSX2 Nightly 31 December, Eden Nightly 6411ced
- Vita3K build 4836, ZNeko Launcher 0.7.10, 360 Bones 1.2

### Fixed
- **Setups that stopped part-way:** fixed a bug where certain apps would stop during setup and were left unfinished, due to update pop-ups (Eden Nightly), new driver questions (ARMSX2 3.1) and new welcome pages (PokeDaisy, Peanuts Native, Retro DS). If an app still stops, RGF Setup opens it again and retries.
- **Games folder pages:** fixed a bug where some apps, such as Joey64, were left waiting on their "choose a folder" page.
- **Amiga in RetroArch:** fixed a bug where Amiga was not set up properly. Your own Kickstart files are now found by their content and put where RetroArch looks, and RGF Setup tells you when they are missing. It never downloads them.
- **Android 17:** pairing with Wireless debugging got stuck on a "Choose a device to connect" box. It now goes through.
- **Eden Nightly:** its update offer could pop up over the setup and stop it. RGF Setup now closes it.
- **Games folder:** an emulator installed on its own could take a "ps2" folder inside its own data folder instead of your games folder (ARMSX2).
- **New SD card:** ARMSX2, Dolphin, hakuX and others kept only the folder of the card they were first set up with.
- **Amiga games that stuck or crashed:** RGF Setup now sets RetroArch's Amiga core to a more accurate mode. Street Rod, Street Rod 2 and Worms: The Director's Cut now start.
- **WatermelonDS:** its games folder can now be moved to another storage.
- **Retroid Launcher:** if you have never opened it, it is now a "To do", not an error.
- **ARMSX2 3.1:** its new "GPU driver" question stopped the setup. RGF Setup answers "Not now"; your driver stays as it is.
- **Vita3K updates:** RGF Setup said "up to date" when a newer build was out. It now installs the newest build.
- **PokeDaisy 1.7.2, Peanuts Native 0.2.3 and Retro DS 2.0.2:** their new welcome pages, and the questions they ask after an update, are handled.
- **Console Launcher:** RetroArch games didn't start from it. It now gets RetroArch's folder.
- **Cemu's download** pointed at the old project.
- **Play!** is only listed where it is already installed, because its download is unreliable.
- **Eden, Eden Nightly, Eden Duo and Lemon:** setup could say it failed when the games folder was already in, if the emulator could not list any of the games.
- **Games in a folder with another name:** Switch games in a folder that wasn't called "switch" were never found, so Eden had nothing to list. RGF Setup now gives the emulator the folder the games are really in.
- **Switch keys:** newer keys deep inside your own keys or firmware folder were missed, so older ones were suggested. The newest are now found.
- **Switch keys and firmware:** fixed a bug where the right firmware was not chosen to match your keys when you had several versions of both. Older firmware already in an emulator is now updated, and newer keys are no longer replaced by older ones. If your keys are too old for your firmware, RGF Setup now tells you.
- **Apps page:** ticks could be lost in the first half minute after opening RGF Setup. They are now kept.
- **Internal storage or SD card?** RGF Setup no longer offers internal storage for Switch when only the card has Switch games.

### Known issues
- **Lossless.dll 3.3 (December 2026):** 360 Bones, Eden Nightly, Eden Duo, Lemon and Cemu Plus can't use this newest version yet, so use an older one for now, such as 3.2.2. RGF Setup checks the file, leaves those apps as they are and tells you. If 360 Bones says frame generation could not be started, choose the older file there again: Settings > Picture > Lossless.dll.
- **Games in folders with other names:** the emulators get them, but ES-DE and RetroArch's own lists still look in your Roms folder's console folders (such as Roms/switch). Zip, chd, bin and cue games are only found in folders named after their console.
- **Switch keys and firmware:** they are checked when you set up a Switch emulator, not in the background. RGF Setup never supplies or downloads them: add your own.
- **Moving games from internal storage to a card:** Azahar, Joey64, PokeDaisy, GBA Duo, hakuX and aPS3e can keep the old folder. Pick the new one in the app.
- **Vita3K:** turn off its on-screen controls by hand (Settings > Controls). RGF Setup lists it under "To do by hand".
- **Dolphin MMJR2:** its touch buttons stay on screen, and you sign in to RetroAchievements in the app yourself.
- **Wii U front ends** start games with Cemu, not WatermelonU.
- **Amiga:** 11 WHDLoad (.lha) games all start on one handheld (Retroid Pocket Flip 2). CD image games (CD32, CDTV) are not tested. If you already used RetroArch's Amiga core and changed its options, RGF Setup leaves them alone: if a game sticks or crashes, set Core Options > System > CPU Compatibility to Cycle-exact (Full).
- **Translations are new:** if a word looks wrong in your language, please tell us.

## 1.0.4 (23 Dec 2026)

File: `RGFSetup-1.0.4.apk` (versionName 1.0.4, signed RetroGodFox). Installs over 1.0.3; nothing to uninstall. Its checksums are on the release page.

### TL;DR
- **New handheld: Anbernic RG DDS** (two screens), tested on the real device.
- **Dual screen set:** one button ticks the usual emulators plus the two-screen apps and front ends (two-screen handhelds only).
- **RGF Setup in 9 more languages:** Spanish, Portuguese (Brazil), French, German, Italian, Chinese (Simplified), Japanese, Filipino and Indonesian. It follows your handheld's language; anything else shows English.
- **New apps:** AzaharPlus, Eden Duo, Lemon, Polar, Jarngreipr, ZNeko Launcher and Wave Launcher.
- **Newest app versions supported** (list below). Older versions you already have keep working.
- **About 28% smaller download** (46 MB instead of 64 MB).

**Coming next**
- More handhelds re-checked with the new apps
- Better translations with help from native speakers

Play on!

### New handheld
- **Anbernic RG DDS:** full Set Up tested on the device, including the two-screen apps.

### New
- **Dual screen set** button on the Apps tab and in the setup list (two-screen handhelds only).
- **Languages:** RGF Setup's own screens in 9 more languages. Emulators still set up the same way.
- **Joey64:** RGF Setup now checks its RetroAchievements tab after signing in, so the sign-in shows as checked.
- **Report a problem:** a new button on the results screen saves the diagnostics file, then opens a GitHub issue that is already filled in, or Discord.
- **Support card:** Buy me a Ko-fi and Patreon are now clear buttons on the first page and the results screen. The Info page thanks our supporters.
- **Clearer buttons:** Results, Advanced Setup, Setup Wizard and Log now look like buttons.

### New apps
- **AzaharPlus** (3DS): set up the same way as Azahar.
- **Eden Duo 1.4.2** (Switch, two-screen) and **Lemon 2.1.0**.
- **Polar** (experimental Switch / Switch 2 player) and **Jarngreipr 4.5.1**.
- **ZNeko Launcher 0.7.4** and **Wave Launcher 1.1.0** (front ends, never set as your home screen).

### Version support added
The versions RGF Setup already knew still work.

| App | Newly supported | Still supported |
|---|---|---|
| PPSSPP | 2.0.1, 2.0.2 | 2.0, 1.20.4 |
| ARMSX1 | 0.7.1 | 0.7.0 and earlier |
| ARMSX2 | 3.0.4, 3.0.5 | 3.0.3 and earlier |
| ARMSX3 | 1.9.5, 1.9.6, 1.9.7, 1.9.8 | 1.8.1 and earlier |
| Azahar | 2127.1.1 | 2127.1, 2126.2 |
| Azahar RF | 333d9c782 | 9399f2793 and earlier |
| X1 Box | 1.3.5, 1.3.6 | 1.3.4 and earlier |
| Joey64 | 0.2.16, 0.2.18, 0.2.18.1 | 0.2.15 |
| PokeDaisy | 1.7.1 | 1.7.0 |
| Peanuts Native | 0.2.2.1 | 0.2.0 |
| GBA DS | 1.9.5 | 1.9.1, 1.8 |
| GBA Duo | 1.0.7 | 1.0.6 |
| Retro DS | 2.0.1 | 1.2.0 and earlier |
| WatermelonDS | 0.8.1 | 0.8.0 |
| Cocoon FE | 3.13 | 3.12, 3.11 |
| slot. | 3.4.0 | 3.3.1 |
| Swiff | 1.5.0F | 1.4.1 |
| Obtainium | 1.7.6 | 1.7.5 |

### Bug Fixes
- Fixed a bug where the Duo Lite 4GB was not recognised (GitHub issue #1).
- Fixed a bug where aPS3e firmware may not have been found on the SD card.
- Fixed bugs relating to Dolphin games folders, the ARMSX3 1.9.8 pop-up, and the Wireless debugging Back button not appearing when connecting to wireless debugging.

### Known issues
- **Vita3K:** turn off its on-screen controls by hand (Settings > Controls). RGF Setup lists it under "To do by hand".
- **ARMSX3 1.9.8** may close itself once after its firmware compile. The firmware is installed; just open ARMSX3 again.
- **Translations are new:** if a word looks wrong in your language, please tell us.

## 1.0.3 (12 Dec 2026)

File: `RGFSetup-1.0.3.apk` (versionName 1.0.3, signed RetroGodFox). Installs over 1.0.2; nothing to uninstall. Its checksums are on the release page.

### TL;DR
- **3 new apps** from RJNY's Obtainium Emulation Pack 8.2.0:
  - **Joey64** (Nintendo 64)
  - **PokeDaisy** (Game Boy Pokémon with a live companion on the second screen)
  - **Peanuts Native** (your own Switch games built to run natively, made for dual-screen handhelds like the AYN Thor)
- **PPSSPP 2.0 supported**, and older PPSSPP (1.20.4) still works.
- **Update your Play Store apps first:** before Set Up, paid Play Store apps older than the version RGF Setup was tested with get a one-tap "Update now".
- **Newest app versions supported** (list below). Older versions you already have keep working.
- **Azahar drivers sorted per app:** Azahar picks the newest Turnip for your chip; Azahar RF keeps its own Turnip.
- **Dual-screen apps always listed** (GBA DS, GBA Duo, Retro DS, Cemu Plus), on every handheld. PokeDaisy is shown with them.
- **GammaOS support:** fixed a bug, and we now support the Retroid Pocket Duo Lite, RG DS and Powkiddy X55 on GammaOS.
- **Fix:** the Apps tab no longer crashes when an app is listed twice.

**Coming next**
- More handhelds re-checked with the new apps

Play on!

### New apps

- **Joey64 0.2.15 (Nintendo 64).** RGF Setup installs it, picks your n64 games folder and keeps its saves, states and box art
  in a Joey64 folder on your SD card. Your existing saves are never touched. Joey64 maps your controller itself.
- **PokeDaisy 1.7.0 (Game Boy Pokémon).** RGF Setup installs it, adds your gb, gbc and gba folders, goes through its welcome
  pages and signs you in to RetroAchievements (softcore) with the account you gave RGF Setup. PokeDaisy only lists Pokémon
  games, so a folder without any shows an empty library. Cover art needs your own free RetroAchievements Web API key
  (retroachievements.org > Settings > Keys), typed into PokeDaisy's Cover art setting.
- **Peanuts Native 0.2.0 (Switch).** RGF Setup installs it, gives it the same keys and firmware you confirm for Eden (one
  question for both) and adds your switch games folder. Building each game is yours: pick it and tap Build (5 to 40 minutes
  per game). Needs Android 13 or newer to play.

### New

- **Update your Play Store apps first.** Before Set Up starts, RGF Setup checks the paid apps you bought on the Play Store
  (PPSSPP Gold, Mupen64Plus FZ Pro, Redream, YabaSanshiro 2 Pro, DraStic, Beacon). If one is older than the version RGF Setup
  was tested with, a pop-up lists it: **Update now** opens its Play Store page (tap Update there, come back, and tap it again
  for the next one), **Start without updating**, or **Back**. Free apps such as PPSSPP keep updating from GitHub during Set Up.
- **PPSSPP 2.0:** RGF Setup chooses the PSP folder on your SD card and sets Vulkan, the save/load/exit hotkeys and
  RetroAchievements, in 2.0 and in 1.20.4.
- **Azahar drivers:** Azahar picks the newest Turnip for your chip (T31 over T30 when both are installed). Azahar RF keeps the
  Turnip it comes with ("Turnip for Azahar v51") on every handheld, not only on GammaOS.
- **Dual-screen apps always listed** on the Apps page, on every handheld.

### Version support added
The versions RGF Setup already knew still work.

| App | Newly supported | Still supported |
|---|---|---|
| PPSSPP | 2.0 | 1.20.4 |
| Swiff | 1.5.0 | 1.4.1 |
| CapyPS5 | 0.3.2 | 0.2.0 |
| ARMSX1 | 0.7.0 | earlier |
| ARMSX2 | 3.0.3 | earlier |
| ARMSX3 | 1.8.1 | earlier |
| aPS3e | 2.44 | earlier |
| Azahar RF | 9399f2793 | earlier |
| GBA DS | 1.9.1 | 1.8 |
| Retro DS | 1.2.0 | earlier |
| Hakux | 1.3.0 | 1.2.0 |

### Fixed

- **GammaOS:** fixed a bug; the Retroid Pocket Duo Lite, RG DS and Powkiddy X55 on GammaOS are now supported. GammaOS handling
  only switches on when GammaOS is detected, so other handhelds work exactly as before.
- **Apps tab:** no longer crashes when an app is listed twice.
- **Peanuts Native set up a second time:** its "How should the in-game menus look?" question no longer stops Set Up; RGF Setup
  answers Later, so the choice stays yours.

### Known issues

- PPSSPP Gold 2.0 was checked as an update over a 1.20.4 setup only; a fresh Gold 2.0 setup hasn't been tested.

## 1.0.2 (8 Dec 2026)

File: `RGFSetup-1.0.2.apk` (versionName 1.0.2, signed RetroGodFox). Installs over 1.0.1; nothing to uninstall. Its checksums are on the release page.

### TL;DR
- **New: dual-screen emulators** on two-screen handhelds (AYN Thor, Retroid Pocket Duo): GBA DS, GBA Duo, Retro DS (SNES and PlayStation) and Cemu Plus (Wii U), in their own "Dual-screen apps" section.
- **New front end: slot.** Your games as cartridges on a shelf.
- **Games on internal storage and the SD card? RGF Setup asks you** which to use, and never moves your games.
- **Graphics set by chip:** Vulkan on stronger handhelds, OpenGL on the rest. Fixes RetroArch's black screen on the Odin 3.
- **YabaSanshiro and Eden:** games folder (and Yaba's Saturn BIOS) set for you, no more "set it by hand".
- **DigiBit Play** gets its pictures and plays more systems; **ARMSX1** signs in to RetroAchievements for you.
- **Phones and tablets keep their touch buttons** in every emulator.
- **Retroid Pocket 2+ (Android 9) now supported,** with limits: apps that need Android 10 or newer (ES-DE, ARMSX2, Azahar, Cemu and a few others) are skipped with a plain note. The Pocket 2S is the same chip family and should work the same way, but hasn't been tested yet.
- **RetroArch cores for ES-DE:** MAME, Game & Watch, DS, NES, PSP and 3DS games no longer hang on a black screen when started from ES-DE. RGF Setup now installs the core ES-DE asks for, including MAME - Current.

**Coming next**
- Syncthing save sync between your handhelds and PC
- RGF Setup's own screens in your language
- RGF's own front end, after the new look for the app

Play on!

### New

- **Retroid Pocket 2+ support.** RGF Setup now installs and runs on Android 9. On the Pocket 2+ it uses Retroid's built-in
  service (no pairing, no Shizuku, no computer). Apps that need a newer Android are skipped with a plain line ("needs Android
  10 or newer"), never a red error. The Pocket 2S should work the same way (same chip family); not tested yet.
- **Dual-screen emulators** on two-screen handhelds (AYN Thor, Retroid Pocket Duo, and other two-screen models): GBA DS, GBA Duo,
  Retro DS (SNES and PlayStation) and Cemu Plus (Wii U). They have their own "Dual-screen apps" section on the Apps page, between
  the emulators and the front ends. RGF Setup installs them and points each one at your games folder (Retro DS also gets your
  PlayStation BIOS). Cemu Plus sits beside Cemu and never replaces it. Tested on the Thor and the Retroid Pocket Duo.
- **Faster Set Up:** RetroHrai's first library scan now carries on in the background while the other apps are set up, instead
  of holding up the whole run. Up to three apps download at once when there is room on the handheld.

- **New front end: slot.** Your Game Boy to Neo Geo games as cartridges on a shelf. Tick it on the Front end page and RGF Setup
  installs it and points it at your games folder. For Neo Geo and Atari Lynx, choose your BIOS folder in slot. yourself
  (START > Library > Choose BIOS Folder).
- **ARMSX1 RetroAchievements:** RGF Setup now signs ARMSX1 (0.7 and newer) in to RetroAchievements and sets Hardcore to
  match your choice, like ARMSX2. Older ARMSX1 versions have no achievements page and are skipped.
- **DigiBit Play plays Nintendo 64 with Gopher64**, and PlayStation 2 with ARMSX2 when AetherSX2 isn't installed.
- **DigiBit Play on the Artwork page:** after Get, tick DigiBit Play under "Connect your front ends" and its pictures are
  copied in. This works without ES-DE too, from RGF Setup's own Game Artwork folder.

### Fixed

- **RetroArch cores ES-DE asks for:** MAME, Game & Watch, DS, NES, PSP and 3DS games started from ES-DE hung on a black screen,
  because ES-DE asked RetroArch for a core RGF Setup hadn't installed. RGF Setup now reads which core ES-DE will use for each
  system you have games for and installs it (MAME uses MAME - Current). GameCube, Wii, PS1 and PS2 open in their own emulator
  apps. Missing cores start downloading as soon as Set Up starts. Tested on the Retroid Pocket Nova.
- **DuckStation on D-pad-only handhelds:** it uses the Digital Controller, so the D-pad moves in games.
- **Games on internal storage and the SD card:** when a system has games in one place and a folder in the other, RGF Setup now
  asks which one to use, and nothing is chosen for you. If it isn't asked, the SD card is kept. RGF Setup also no longer switches
  away from your SD card when it holds a lot of games and counting them takes a while.
- **Switch keys and firmware in your own folders:** RGF Setup now finds them in a folder you made inside ROMs (for example
  "ROMs/Switch keys/Firmware"). Your games folder itself is still not searched.
- **Eden:** its "Skip adding keys" box no longer stops Set Up. If Eden is missing the games folder chosen for Switch, RGF Setup
  adds it (with Deep scan) and keeps Eden's other folders.
- **YabaSanshiro:** RGF Setup now adds your saturn games folder and picks your Saturn BIOS itself (it used to stop and say
  "set it by hand"). Its "Game Data Migration Required" box gets Later straight away; nothing of yours is moved.
- **Long folder lists (Xendroid and others):** a games folder far down a very long list is now found.
- **"Connect first" button:** it now takes you straight back to the Wireless debugging steps.
- **DigiBit Play in the app list:** it now always shows under Front ends (it was mixed in with the emulators, and only showed once
  installed). If it isn't installed, the list says where to get it: Chris Production's Patreon (free).

- **DigiBit Play artwork:** pictures now show in DigiBit. DigiBit doesn't read ES-DE's pictures where they are, so RGF Setup copies
  them into DigiBit's own folder, named the way DigiBit's own Import names them. With no ES-DE, the pictures the Artwork page downloaded are used.
  Pictures DigiBit already has are never replaced.
- **Touch buttons:** on phones and tablets every emulator keeps its on-screen buttons. They are turned off only on handhelds from
  our Android handhelds list (107 models), or when you choose "handheld" on the How will you play? page.
- **To do list:** one entry per app, with dot points, and no repeated app names. "Open it and follow its first-run pages" is gone
  for apps RGF Setup signs in itself. The ES-DE first-start line no longer shows when ES-DE is already set up. The "one front end
  at a time" line shows only for the front end that failed, and says to run Set Up again for just that one.
- **Eden:** with no controller connected, the controller step is skipped and Eden keeps its touch buttons.

- **RetroArch black screen on Snapdragon 8 Elite handhelds (AYN Odin 3 and others with the same chip):** games ran but the picture
  stayed black. RGF Setup now switches RetroArch to Vulkan video on these chips.

### Changed

- **Graphics: Vulkan or OpenGL by chip.** On Snapdragon 865 and stronger (Retroid Pocket 5/Mini/Flip 2, Odin 2 family, Retroid
  Pocket 6/G2, Odin 3 and others), the Retroid Pocket Duo and Snapdragon 662 handhelds (Mangmi Air X) every emulator with a
  choice uses Vulkan. On every other chip they use OpenGL. This covers
  RetroArch, PPSSPP, Dolphin, Azahar, Flycast, DuckStation and NetherSX2. Set Up only switches between OpenGL and Vulkan; any
  other choice (such as Software) is left alone. NetherSX2-Turnip builds always use Vulkan, because their Turnip driver needs it.
- **RetroArch shaders on Vulkan:** on Vulkan handhelds RGF Setup gets RetroArch's Vulkan shader pack, so your scanline / LCD
  look still works.

### Good to know

- **slot. needs a controller.** It has no on-screen buttons: touch only scrolls and picks cartridges on the shelf. On a phone or
  tablet, connect a controller to open its menu (START) and to play. RGF Setup says so in your To do list.

- **DigiBit Play achievements need your web API key, not your password.** RGF Setup can't sign DigiBit in for you:
  RetroAchievements turns down RGF Setup's sign-in for DigiBit (tested). To sign in:
  1. On retroachievements.org, sign in and open **Settings > Keys**. Copy your **Web API Key**.
  2. In DigiBit Play: **Settings > Achievements > RetroAchievements**. Enter your user name, paste the key, then tap **Sign in**.
- **DigiBit Play's free version** shows Nintendo 64, Game Boy, Game Boy Color, Game Boy Advance, PlayStation, PlayStation 2,
  GameCube, Switch and Android. RGF Setup also sets up your other systems (NES, SNES, DS, 3DS, Mega Drive, Dreamcast, PSP);
  they show with DigiBit's full version.
- Game Boy, NES, SNES and Mega Drive games in DigiBit play through RetroArch. If they won't start, tick RetroArch and run Set Up.

---

## 1.0.1 (6 Dec 2026)

File: `RGFSetup-1.0.1.apk` (versionName 1.0.1, signed RetroGodFox). Installs over 1.0.0; nothing to uninstall.
- md5 `88f1beb87e3a6ce84fe2d0b684c71e38`
- sha256 `b0cabf19e4148afbe6b3b3a7c1dac940f40d49c79d092c0aea04a0d4a8f0f0de`

### TL;DR
- **Works in your language:** emulators are now set up even when your handheld is in Chinese, Japanese, Spanish, Portuguese, Italian, German, French or Korean.
- **More handhelds tested end to end:**
  - Retroid Pocket 5, 4 Pro, 3+, G2, Classic, Duo (Duo Lite) and Nova
  - AYN Odin 3 and Odin 3 Portal
  - Anbernic RG 55G1 and RG 405V (RG 406V)
  - AYANEO Pocket Air Mini
- **No pairing on Retroid and AYN handhelds:** RGF Setup uses their built-in service. No Wireless debugging, no Shizuku, no computer.
- **New launchers set up for you:** DigiBit Play, Retroid Launcher, RG Home and Beacon. Your games stay where they are.
- **PS4 and PS5 emulators** (experimental): Bachata S4 and CapyPS5.
- **Retro Game Corps guide settings** for PPSSPP, Dolphin, Azahar and Cemu.
- **Finds your games anywhere,** including a Roms folder inside another Roms folder, and works with SD cards that refuse a normal save.
- **Safer:** only RGF Setup's own built-in lists are used, and every download is checked before it is installed.

**Coming next**
- Syncthing save sync between your handhelds and PC
- Retroid Pocket 2 and 2S support
- GammaOS on the Retroid Pocket Duo
- RGF Setup's own screens in your language

Play on!

### New
- **New front ends and launchers**
  - **DigiBit Play:** a games folder and an emulator are filled in for every system you have games for.
  - **Retroid Launcher** (built into Retroid handhelds): a games folder is set for every system.
  - **RG Home** (Anbernic's launcher): each system points at the folder your games are already in. Your games are never moved.
  - **Beacon Game Launcher:** platforms, player apps and ROM folders are set for you.
- **PS4 and PS5 emulators (experimental):** Bachata S4 and CapyPS5. Add your games to the ps4 and ps5 Roms folders.
- **Anbernic EX emulators** (GBA.emu, Snes9x EX+ and the rest) get your games folder. DraStic DS is installed from your own copy.
- **Other languages:** on Android 13 and newer, Azahar, Dolphin, Eden, DuckStation, ARMSX1, ARMSX2, MelonDS, Cemu, Flycast, Daijishō and Vita3K are set up even when your handheld isn't in English.
- **Retroid and AYN handhelds:** RGF Setup can use the handheld's own built-in service. Nothing to pair, no Shizuku, no computer. This makes the Retroid Pocket 3+ work.
- **Retro Game Corps guide settings** for PPSSPP, Dolphin, Azahar and Cemu. Settings you already chose yourself are kept.
- **Button layout choice:** Nintendo (A on the right) or Xbox (A on the bottom).
- **iiSU** gets its own run (Apps > iiSU > Set up), so it can finish indexing.
- **Speaker EQ** for the Retroid Pocket 5 and Flip 2 (optional, off by default).
- **Fan Translations, Hacks & Recomps page:** PORTAL by montotech. Pulse is on the Apps list (not ticked for you).
- **Also new:**
  - Export diagnostics, with your personal details removed.
  - A banner when a new version is out (can be turned off on the Info page).
  - Your last 5 runs are kept on the Log page.
  - Every app shows its own icon.
  - PICO-8 is set up from your own Raspberry Pi zip.

### Fixed
- **Games folders:** RGF Setup finds your games wherever they are, including a Roms folder inside another Roms folder.
- **ES-DE:** your own ES-DE APK is found in the card's Download folder too.
- **SD cards that refuse a normal save:** the save is tried another way, and Check before Start says which step failed.
- **Apps left running after Set Up** are closed at the end.
- **App-specific fixes:**
  - Daijishō no longer crashes on an old library from a missing card.
  - Obtainium imports again.
  - ARMSX1 no longer picks the wrong BIOS folder.
  - ARMSX3 stays on screen while its firmware compiles.
  - Switch updates and DLC are no longer counted as games, and the newest prod.keys is used.
- **Handheld-specific fixes:**
  - The Retroid Pocket 3+ file and folder pickers work.
  - The "Choose what to allow" screen no longer blocks other apps.
  - On Anbernic handhelds, a stuck key-mapper that stopped the built-in controller is cleared.
- **MelonDS** no longer needs a BIOS folder. Eden with no keys gives a plain To do line instead of a red error.

### Security and privacy
- RGF Setup only uses its own built-in app and settings lists. A file on an SD card can't change which apps or files it works with.
- Restoring a saved setup only puts files back into each app's own settings folders.
- A download that isn't the app RGF Setup asked for is not installed.
- No email address anywhere in the app.

### Tested handhelds (whole setup list + ES-DE)
- **Retroid:**
  - Pocket 5
  - Pocket 4 Pro (also covers the Pocket 4)
  - Pocket 3+ (also covers the Pocket 3)
  - Pocket G2
  - Pocket Classic
  - Pocket Duo (also covers the Duo Lite)
  - Nova
- **AYN:** Odin 3, Odin 3 Portal
- **Anbernic:** RG 55G1, RG 405V (also covers the RG 406V)
- **AYANEO:** Pocket Air Mini

### Known limits
- Not yet tested in another language: Citra MMJ, PPSSPP, X1 Box, and front ends other than Daijishō.
- After changing your handheld's language, restart it before running Set Up.
- Keep the screen on during Set Up. On some handhelds, Android cuts an app's internet while the screen is asleep.
- Very big games folders (about 190 system folders): Xendroid may not reach the Xbox360 folder, and X1 Box can open its own folder picker first. Set those two by hand (Retroid Pocket G2).
- RG Home: for very big folders (MAME, PSP), press START (Full Scan) once in RG Home. Keep emulator files out of your ROM folders.
- RGF Setup's own screens are still in English. Translations are planned for 1.0.2.

## 1.0.0 (1 Dec 2026)
- First public release.
