# SaturnValley for Android

The Android app runs the same C game engine as the desktop port. SDL2 provides
the Android activity, audio, rendering and gamepad events. The setup screen
uses a local WebView running Pyodide to run the repository's Python asset
extractor once. Only validated input is passed to the extractor. The app
checks both resulting packs, EarthBound and MaternalBound Redux, against the
Windows build's SHA-256 before replacing the local copies. The app has no Internet permission.

## Setup and repair

Select your own unmodified US EarthBound ROM from the Android file picker.
Keep the app open until the main menu starts. Once the EarthBound data
verifies, the app skips setup. An update from 0.3.3 has no Redux data yet, so
choosing Redux on the main menu asks for the ROM once. For a manual rebuild, save in game and open **F1 >
States > Setup & Repair**. Choose **Continue** to keep verified data or
select the ROM again to rebuild it. Clearing app storage also removes saves.

Redux keeps its save, settings and states in files/redux. EarthBound's stay
where 0.3.3 put them. Change Game closes the game's process and starts a new
one, because SDL cannot start twice in one process.

Android's Back acts as Esc: it leaves a menu page and never closes a running
game. Use F1 > Quit Game.

## Android settings

- **Video > Second screen light** darkens the second screen: Full, Dim or Dimmer.
- **Video > Screen refresh** can ask Android for 60 Hz. The game draws 60 frames
  a second, so a 120 Hz screen only uses more battery.
- **Audio > Other apps' audio** can pause music from other apps while you play.
- **Audio > Sound buffer** set to Large helps if sound crackles. Sounds play
  slightly later.
- **Controls > Touch button size** and **Touch button look** change the on-screen
  buttons. On a nearly square screen, Normal already fills the panel, so Large
  looks the same.

VSync is left out because Android always waits for the display.

## Dual-screen handhelds

Open **F1 > Video > Dual screen**. The default is On for a new install on the
AYN Thor and Off elsewhere. The game stays on the
display where you launched it. The first available secondary Android
presentation display shows the companion. This can also be an external monitor.
Turn the setting off if you do not want party information on that display.

- The party panel shows HP and PP. Receive the Town Map in game to see the
  local map, signs and current sector marker. Tap the map to expand or return.
- On nearly square screens (the Thor's is 1240x1080) the party is above a
  bigger map, and Pad in the bottom row opens the touch pad.
- Goods opens the regular inventory during free movement. States opens the
  existing save and load menu on the game display. Menu opens settings.
- FF toggles fast-forward. In Redux, hold Run to run. In EarthBound, Run follows
  **F1 > Enhancements > Run button**.
  Choose Hold or Toggle there. Tap Touch pad for the full controls and
  Party to return. Shortcuts require a touch-capable second display.
- The main display keeps controller focus. Disconnect the second display
  to return to single-screen play. The preference survives restarts.

A single folding display still uses the existing foldable layout. Firmware
must expose a separate display that accepts Android Presentation windows.
Check both screens on real hardware before claiming device compatibility.

## Build

Use Python 3.12+, JDK 17, CMake, Ninja, curl and a checkout with the tamp
submodule initialized. Install the Android SDK platform 35, build-tools
35.0.0 and NDK 27.2.12479018. Set ANDROID_HOME to the SDK root, and put
Java, javac and jar on PATH. Set SV_KEYSTORE to a private PKCS12 file with
one signing key and SV_KEY_PASSWORD to its password for this session only.
Use a separate key for development. Keep signing materials outside Git.
Set SV_REDUX_BPS to Patches/MaternalBound-Redux.bps from the pinned upstream
checkout. The script checks its hash. When ebtools changes a pack, update the
sizes and hashes at the top of Setup.java.

Run from the repository root, giving the script a private, empty workspace
outside the checkout on first use. Keep its assets directory dedicated to
this build. The script downloads SDL2, Pyodide and Python wheels and verifies
their hashes. No ROM or generated game pack is needed at build time.

    python port/android/build.py /path/to/android-work

The signed output is SaturnValley-Android.apk in the work directory.
Install with adb install -r on a device using the same signing key.

## QA

- Select an original US ROM in Android's picker. Wait for the opening logo.
  Cold start again and verify that setup is skipped.
- At file select switch between 2520x1080 and 2184x1968 landscape displays.
  Verify the cursor is preserved and the game stays above the unfolded controls.
- Attach an Android gamepad. Test stick movement, R3, shoulder tabs and the
  connected pad name under Controls. Disconnect and check touch returns.
- Physical device checks still needed include speaker output, Bluetooth,
  hinge transitions, backgrounding and save persistence across an app update.

## Components

- [SDL 2.32.10](https://github.com/libsdl-org/SDL/releases/tag/release-2.32.10)
- [Pyodide 0.27.7](https://github.com/pyodide/pyodide/tree/0.27.7)
- [CPython](https://github.com/python/cpython/tree/3.12)
- Pillow, PyYAML, Pydantic, pydantic-core, annotated-types and typing-extensions
  come from the pinned Pyodide lock file. Their wheels are included in the APK.
- See assets/licenses in the APK for engine and dependency notices.
