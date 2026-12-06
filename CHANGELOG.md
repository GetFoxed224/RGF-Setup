# Changelog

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
