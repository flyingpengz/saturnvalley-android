# Building SaturnValley for Android

## Get the code

    git clone --recurse-submodules https://github.com/flyingpengz/saturnvalley-android.git

In an existing clone, run
`git submodule update --init --recursive`.

## Where code goes

| Part | Place |
|---|---|
| Android activity, setup screen, touch controls, second screen drawing | `app/` |
| APK build and signing scripts | `tools/` |
| Game engine, menus, settings, ROM importer | `game/`, the saturnvalley repo at a fixed commit |

A few engine files know about Android and stay with the engine, because they use
its internals and are compiled into it: `port/unix/platform/android_companion.c`
and the `__ANDROID__` and `SV_ANDROID_MENU` parts of `port/unix`. Change them in
the saturnvalley repo. The names in `app/Game.java` that C calls must match them.

To pick up new game code:

    git -C game fetch origin
    git -C game checkout origin/main
    git -C game submodule update --init
    git add game

Then build, test and commit. The app keeps using the old commit until you do.

## Version

Raise both `versionName` and `versionCode` in `app/AndroidManifest.xml` for every
release. Keep the package name and the signing key, or updates will not install
over the app people have.

## Build

Use Python 3.12+, JDK 17, CMake, Ninja, curl and a checkout with its
submodules (see below). Install the Android SDK platform 35, build-tools
35.0.0 and NDK 27.2.12479018. Set ANDROID_HOME to the SDK root, and put
Java, javac and jar on PATH. Set SV_KEYSTORE to a private PKCS12 file with
one signing key and SV_KEY_PASSWORD to its password for this session only.
Use a separate key for development. Keep signing materials outside Git.
Set SV_REDUX_BPS to Patches/MaternalBound-Redux.bps from the pinned upstream
checkout. The script checks its hash. When ebtools changes a pack, update the
sizes and hashes at the top of app/Setup.java.

Run from the repository root, giving the script a private, empty workspace
outside the checkout on first use. Keep its assets directory dedicated to
this build. The script downloads SDL2, Pyodide and Python wheels and verifies
their hashes. No ROM or generated game pack is needed at build time.

    python tools/build.py /path/to/android-work

The signed output is SaturnValley-Android.apk in the work directory.
Install with adb install -r on a device using the same signing key.

## QA

- Select an original US ROM in Android's picker. Wait for the opening logo.
  Cold start again and verify that setup is skipped.
- At file select switch between 2520x1080 and 2184x1968 landscape displays.
  Verify the cursor is preserved and the game stays above the unfolded controls.
- Attach an Android gamepad. Test stick movement, L3 (menu), R3 (rewind), shoulder tabs and the
  connected pad name under Controls. Disconnect and check touch returns.
- Hold Rewind on the touch controls, then turn it off in Menu > Saves and check the
  button is gone.
- Start a randomizer adventure, open Menu > More > Spoilers, and pick a character.
- Physical device checks still needed include speaker output, Bluetooth,
  hinge transitions, backgrounding and save persistence across an app update.

## Components

- [SDL 2.32.10](https://github.com/libsdl-org/SDL/releases/tag/release-2.32.10)
- [Pyodide 0.27.7](https://github.com/pyodide/pyodide/tree/0.27.7)
- [CPython](https://github.com/python/cpython/tree/3.12)
- Pillow, PyYAML, Pydantic, pydantic-core, annotated-types and typing-extensions
  come from the pinned Pyodide lock file. Their wheels are included in the APK.
- See assets/licenses in the APK for engine and dependency notices.
