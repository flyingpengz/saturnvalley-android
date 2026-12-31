<h1 align="center">SaturnValley for Android</h1>

<p align="center">
  <b>EarthBound, rebuilt to run natively on your phone, foldable or handheld.</b><br>
  In widescreen, with touch controls, controller support, rewind, a randomizer and a second game built in.
</p>

<p align="center">
  <a href="#install">Install</a> ·
  <a href="#two-games">Two games</a> ·
  <a href="#playing">Playing</a> ·
  <a href="#dual-screen-handhelds">Dual screens</a> ·
  <a href="#your-saves">Your saves</a> ·
  <a href="#known-issues">Known issues</a>
</p>

![Ness and his friends in Threed on a phone, with see-through touch controls over the game](docs/images/phone.png)

SaturnValley is a fan-made port of EarthBound, the 1995 Super Nintendo RPG. The game's code
has been rewritten in C, so it runs as a normal Android app instead of inside an emulator.
This is the Android version. For Windows, Mac and Linux, see
[SaturnValley](https://github.com/flyingpengz/saturnvalley).

**You need your own copy of EarthBound.** No ROM is included. The app builds the game from
yours the first time you start it.

*SaturnValley is unofficial. It is not affiliated with or endorsed by Nintendo.*

## Install

You need:

- **Android 9 or later** on a 64-bit device, with an up-to-date Android System WebView
- an unmodified **EarthBound (USA)** ROM, as a `.sfc` or `.smc` file

Then:

1. **Download [SaturnValley-Android.apk](https://github.com/flyingpengz/saturnvalley-android/releases/latest/download/SaturnValley-Android.apk)**
   and open it. If Android asks, allow your browser or file app to install it.
2. **Tap Select EarthBound ROM** and choose your file. Keep the app open while it sets up.
   This takes a few minutes and only happens once.
3. **Pick a game.** Tap **Menu** while you play to change any setting.

**To update,** install the new version over the one you have. Your saves stay. Uninstalling
the app, clearing its data or going back to an older version deletes them, so
[export your save](#your-saves) first.

### Install and update with Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) installs the app from this page and tells
you when there is a new version.

1. In Obtainium, open **Add app** and enter `https://github.com/flyingpengz/saturnvalley-android`
   as the source URL.
2. Tap **Add**, then **Install**. Open the app and continue from step 2 above.

## Two games

Both games are built from the same ROM. Each has its own saves and settings.

| EarthBound | MaternalBound Redux |
| :-: | :-: |
| ![Ness and his friends in Scaraba in EarthBound](docs/images/earthbound.png) | ![Ness stands behind his HP box in a Redux battle with Carbon Dog](docs/images/redux.png) |

- **EarthBound** is the original adventure, with its own script, art and music.
- **[MaternalBound Redux](https://github.com/ShadowOne333/MaternalBound-Redux)** is a fan-made
  overhaul led by ShadowOne333, with a rewritten script that is closer to Mother 2, new and
  restored art, running, and a long list of bug fixes.

The main menu's **Extra Modes** has more to do in both games: a **randomizer** with 481 other
characters to play as, a **boss rush**, **New Game Plus**, **hard mode**, and a **museum** with
an enemy book. The [PC page](https://github.com/flyingpengz/saturnvalley#what-it-adds) shows
what they are like.

## Playing

Hold your device sideways. The touch controls fit themselves to your screen.

| On a foldable | Settings |
| :-: | :-: |
| ![Saturn Valley on a nearly square screen, with the touch controls below the game](docs/images/foldable.png) | ![The Video page of the settings menu, open over Onett](docs/images/settings.png) |

- **On a phone,** the buttons are see-through and sit over the game. On a nearly square
  screen, they sit below it.
- **Rewind.** Hold **Rewind** to go back. If you don't want the button, turn rewind off in
  **Menu > Saves**.
- **Controllers** work over USB and Bluetooth. Press any button and the touch controls hide.
  Press the left stick for settings, and hold the right stick in to rewind. Tap the screen to
  bring the touch controls back.
- **Android's Back** leaves a menu page. It never closes your game. For that, use
  **Menu > Quit Game**.
- **Achievements** work in original EarthBound with a free
  [RetroAchievements](https://retroachievements.org) account. Sign in under
  **Menu > More > Achievements**. The app uses the internet for nothing else, and sends
  nothing until you sign in.

### Settings worth knowing

| In the menu | What it does |
| --- | --- |
| **Video > Scaling**, **Aspect ratio** | On Auto, they pick what suits your screen. |
| **Video > Screen refresh** | Asks for 60 Hz, which can save battery on a 120 Hz screen. |
| **Audio > Sound buffer** | Set it to Large if the sound crackles. Sounds play slightly later. |
| **Audio > Other apps' audio** | Pauses music from other apps while you play. |
| **Controls > Touch button size**, **Touch button look** | Changes the on-screen buttons. |
| **Controls > Rumble** | Strong, Medium, Light or Off. |

## Dual-screen handhelds

On a device with two screens, such as the AYN Thor, the game plays on one and the other keeps
your party, your money and the town map in view.

| Exploring | In battle |
| :-: | :-: |
| ![Onett on the top screen, with the town map, the party's HP and PP and shortcut buttons on the bottom screen](docs/images/two-screens.png) | ![A boss battle on the top screen, with its moving background on the bottom screen](docs/images/two-screens-battle.png) |

It is on by default on the AYN Thor. On other devices, turn it on in
**Menu > Video > Dual screen**.

- **Town map.** It appears once you have the Town Map in the game. Tap it to make it bigger.
- **Goods, PSI and Equip** open those menus in the game while you walk around.
- **More** has save states, run, fast-forward, the full touch controls and settings.
- **In battle,** the fight's moving background fills the second screen.
- **Second screen light,** also under Video, makes that screen darker.

An external monitor can be the second screen too. The buttons need one that takes touch.

## Your saves

- **Move a save** to or from another device, including a PC, with **Menu > Saves > Export
  save** and **Import save**. Export copies your last in-game save to a `.srm` file. Import
  shows you what is in a file before it uses it, and backs up the save it replaces.
- Save states can't be moved, and neither can a randomizer adventure.
- **If the game data needs rebuilding,** save in the game, then open **Menu > More > Setup &
  Repair**. Your saves stay.

## Known issues

- **Version 1.1.0 hasn't been run on a real device yet.** Earlier versions have been
  played on an AYN Thor with both screens. Nobody has tried a phone or a foldable. If you do, please
  [tell us how it went](https://github.com/flyingpengz/saturnvalley-android/issues/new).
- **Nobody has played either game from start to finish yet.** Save often, and keep more than
  one save.
- **Achievements** haven't been tried with a real account.
- **Not in the Android app:** Android TV support, adding your own characters, a screenshot
  button and a notice about new versions.

The pictures on this page were made on a computer from the app's own code, not on a device.

## Report a bug

[Open an issue](https://github.com/flyingpengz/saturnvalley-android/issues/new) and tell us
your device, your SaturnValley version, which game you were playing and what happened. A
screenshot helps. Please don't attach your ROM or game data.

## Build it yourself

This repo holds the app and its build scripts. The game itself comes from
[saturnvalley](https://github.com/flyingpengz/saturnvalley), included here as the `game`
submodule. See the [build guide](BUILDING.md) and
[how the app and the game fit together](BUILDING.md#where-code-goes).

## Credits and license

SaturnValley is built on the work of many people. They are all thanked on the
[main page](https://github.com/flyingpengz/saturnvalley#credits-and-thanks). The randomizer's
characters come from [eb-randomizer](https://github.com/stochaztic/eb-randomizer) by stochaztic
and its artists ([credits](https://github.com/flyingpengz/saturnvalley/blob/main/third_party/eb-randomizer/README.md)).

Licensed under the [GPLv3](LICENSE), like the game. Notices for the parts it uses are inside
the app.

EarthBound is © Nintendo, APE and HAL Laboratory. Please buy the game.
