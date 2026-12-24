# SaturnValley for Android

EarthBound and MaternalBound Redux, running natively on Android. You need your
own unmodified US EarthBound ROM. No ROM or save is included.

This repo holds the Android app, its build scripts and its releases. The game
itself lives in [saturnvalley](https://github.com/flyingpengz/saturnvalley),
which also has the Windows, Mac and Linux versions, and is included here as the `game` submodule.

## Screenshots

| On a phone | Settings |
|---|---|
| ![EarthBound in Twoson with see-through touch controls over the game](docs/images/phone.png) | ![The Audio tab of the settings menu, with the Android options for other apps' audio and sound buffer](docs/images/settings.png) |

| On a foldable | Second screen |
|---|---|
| ![EarthBound in Onett with the touch controls below the game](docs/images/foldable.png) | ![The second screen, with the Onett map, the party's HP and PP, money and a row of shortcut buttons](docs/images/second-screen.png) |

The second screen was taken on an AYN Thor, with a character picked in the randomizer.
The other pictures, of version 0.5.2, were made on a PC from the app's own code.

## Install

1. Download **SaturnValley-Android.apk** from [Releases](https://github.com/flyingpengz/saturnvalley-android/releases/latest).
2. Install it on Android 9 or newer (ARM64 or x86_64) with an up-to-date Android System WebView.
3. Tap **Select EarthBound ROM**, choose your `.sfc` or `.smc` file, and keep the app open for a few minutes.

Install updates over the app you have, so your saves stay. Uninstalling, clearing
app data or going back to an older version deletes them.

All Android versions, old and new, are on the Releases page here.

### Install and update with Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) installs the app from this
page and tells you when there is a new version.

1. In Obtainium, open **Add app** and enter `https://github.com/flyingpengz/saturnvalley-android` as the source URL.
2. Tap **Add**, then **Install**. Continue from step 3 above to choose your ROM.

**Tested so far:** 0.9.1 runs on an AYN Thor with both screens. Phones and
foldables have not been tested yet.

## Playing

Play in landscape. On nearly square foldable displays the controls sit below the
game. On other phones they are see-through in the corners. Tap **Menu** for
settings. Connect a controller over USB or Bluetooth and press a
button to hide the touch controls. Press its left stick to open settings, and
hold its right stick in to rewind. Tap the screen to bring the touch controls back.

- **Rewind:** hold **Rewind** on the touch controls. Turn it off in **Menu > Saves**,
  and the button goes away.
- **Randomizer:** open it from the main menu. It shuffles either game, or builds an
  Ancient Cave. The question mark explains every option. In an adventure,
  **Menu > More > Spoilers** shows what changed. Your own character pictures
  can't be added on Android, only the 481 that come with the app.
- **Move a save to another device:** **Menu > Saves > Export save** copies your last
  in-game save to a `.srm` file. **Import save** shows what is in a file and asks
  before it uses it. The save it replaces goes to **Save backups**. Save states
  don't move, and a randomizer adventure has no Export or Import.
- **Achievements:** sign in to a free [RetroAchievements](https://retroachievements.org)
  account in **Menu > More > Achievements**. They work in original EarthBound only,
  not in Redux or the randomizer. This is the one thing the app uses the internet
  for, and it sends nothing until you sign in.

## Setup and repair

Select your own unmodified US EarthBound ROM from the Android file picker.
Keep the app open until the main menu starts. Once the EarthBound data
verifies, the app skips setup. An update from 0.3.3 has no Redux data yet, so
choosing Redux on the main menu asks for the ROM once. For a manual rebuild, save in game and open **Menu >
More > Setup & Repair**. Choose **Continue** to keep verified data or
select the ROM again to rebuild it. Clearing app storage also removes saves.

Redux keeps its save, settings and states in files/redux. EarthBound's stay
where 0.3.3 put them. Change Game closes the game's process and starts a new
one, because SDL cannot start twice in one process.

Android's Back acts as Esc: it leaves a menu page and never closes a running
game. Use Menu > Quit Game.

## Android settings

- **Video > Scaling** and **Aspect ratio** on Auto pick what suits your screen.
- **Video > Second screen light** darkens the second screen: Full, Dim or Dimmer.
- **Video > Screen refresh** can ask Android for 60 Hz. The game draws 60 frames
  a second, so a 120 Hz screen only uses more battery.
- **Audio > Other apps' audio** can pause music from other apps while you play.
- **Audio > Sound buffer** set to Large helps if sound crackles. Sounds play
  slightly later.
- **Controls > Touch button size** and **Touch button look** change the on-screen
  buttons. On a nearly square screen, Normal already fills the panel, so Large
  looks the same.
- **Controls > Rumble** is for SMAAAASH hits, knockouts and earthquakes.
  Choose Strong, Medium, Light or Off.

VSync is left out because Android always waits for the display.

## Dual-screen handhelds

Open **Menu > Video > Dual screen**. The default is On for a new install on the
AYN Thor and Off elsewhere. The game stays on the
display where you launched it. The first available secondary Android
presentation display shows the companion. This can also be an external monitor.
Turn the setting off if you do not want party information on that display.

- The party panel shows level, HP and PP, with your money below the map. Receive the Town Map in game to see the
  local map, signs and current sector marker. Tap the map to expand or return.
- On nearly square screens (the Thor's is 1240x1080) the party is beside a
  bigger map, and Pad in the bottom row opens the touch pad.
- Goods, PSI and Equip open those menus while you walk around. The menu the game
  has open, in battles and shops too, shows here as buttons. Tap one to choose
  it, Back to leave, and Next to move text along.
- States opens the existing save and load menu on the game display. Menu opens settings.
- FF toggles fast-forward. In Redux, hold Run to run. In EarthBound, Run follows
  **Menu > Controls > Run button**.
  Choose Hold or Toggle there. Tap Touch pad for the full controls and
  Party to return. Shortcuts require a touch-capable second display.
- The main display keeps controller focus. Disconnect the second display
  to return to single-screen play. The preference survives restarts.

A single folding display still uses the existing foldable layout. Firmware
must expose a separate display that accepts Android Presentation windows.
Check both screens on real hardware before claiming device compatibility.

## Known limits

- 64-bit devices only. Android TV is not set up yet.
- The phone and foldable layouts have not been tested on a real device yet.
- Screenshots, adding your own characters and the new version notice are not in the Android app.

## More

- [Building the app](BUILDING.md)
- [How the app and the game code fit together](BUILDING.md#where-code-goes)
- Licensed under the [GPLv3](LICENSE), like the game. Notices for the parts it uses are inside the APK.
- The randomizer's characters come from [eb-randomizer](https://github.com/stochaztic/eb-randomizer) and its artists. The [full credits](https://github.com/flyingpengz/saturnvalley/blob/main/third_party/eb-randomizer/README.md) are in the APK too.
