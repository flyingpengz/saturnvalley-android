"""Build a signed Android APK from the native libraries and offline setup files."""
import os
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
app = root / "app"
game = root / "game"
work = Path(sys.argv[1]).resolve()
sdk = Path(os.environ["ANDROID_HOME"])
tools = sdk / "build-tools/35.0.0"
android = sdk / "platforms/android-35/android.jar"
sdl = work / "SDL2-2.32.10"
ext = ".exe" if os.name == "nt" else ""
key = Path(os.environ["SV_KEYSTORE"])
output = work / "SaturnValley-Android.apk"


def run(*args):
    subprocess.run(args, check=True)


with tempfile.TemporaryDirectory(dir=work) as tmp:
    d = Path(tmp)
    classes = d / "classes"
    classes.mkdir()
    run("javac", "-encoding", "UTF-8", "--release", "8", "-cp", android, "-d", classes,
        *app.glob("*.java"), *(sdl / "android-project/app/src/main/java").rglob("*.java"))
    run("jar", "cf", d / "app.jar", "-C", classes, ".")
    run("java", "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8", "--min-api", "28",
        "--lib", android, "--output", d, d / "app.jar")
    apk = d / "base.apk"
    run(tools / ("aapt2"+ext), "compile", "--dir", app / "res", "-o", d / "res.zip")
    run(tools / ("aapt2"+ext), "link", d / "res.zip", "-I", android, "--manifest", app / "AndroidManifest.xml", "-o", apk)
    with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as z:
        z.write(d / "classes.dex", "classes.dex")
        for abi in ("arm64-v8a", "x86_64"):
            build = work / "build" / abi
            for lib in (build / "libmain.so", build / "sdl/libSDL2.so"):
                z.write(lib, f"lib/{abi}/{lib.name}")
        for name in ("index.html", "import.js"):
            z.write(app / name, "assets/" + name)
        for f in (work / "assets").iterdir():
            if f.suffix not in {".js", ".wasm", ".whl", ".json"} and f.name not in {"python_stdlib.zip", "setup.zip"}:
                raise ValueError(f"Unexpected setup input: {f}")
            z.write(f, "assets/" + f.name)
        # The randomizer's characters (game/port/unix/platform/sdl2_characters.c)
        artists = game / "third_party/eb-randomizer"
        with zipfile.ZipFile(d / "characters.zip", "w", zipfile.ZIP_DEFLATED) as people:
            for sheet in sorted((artists / "sprites").rglob("*.png")):
                people.write(sheet, sheet.relative_to(artists).as_posix())
        z.write(d / "characters.zip", "assets/characters.zip", zipfile.ZIP_STORED)
        for name in ("LICENSE", "README.md"):
            z.write(artists / name, "assets/licenses/eb-randomizer-" + name)
        z.write(game / "LICENSE", "assets/licenses/SaturnValley.txt")
        for name in ("LICENSE", "README.md"):
            z.write(game / "third_party/MaternalBound-Redux" / name, "assets/licenses/MaternalBound-Redux-" + name)
        z.write(sdl / "LICENSE.txt", "assets/licenses/SDL2.txt")
        for path, name in (("src/vendor/tamp/LICENSE", "tamp"), ("src/vendor/lakesnes/LICENSE.txt", "LakeSnes"),
                           ("port/unix/vendor/imgui/LICENSE.txt", "ImGui"),
                           ("port/unix/vendor/rcheevos/LICENSE", "rcheevos")):
            z.write(game / path, "assets/licenses/" + name + ".txt")
        for name in ("python", "pyodide"):
            z.write(work / (name + "-license.txt"), "assets/licenses/" + name + ".txt")
        z.write(sdk / "ndk/27.2.12479018/NOTICE", "assets/licenses/Android-NDK.txt")
    aligned = d / "aligned.apk"
    run(tools / ("zipalign"+ext), "-f", "4", apk, aligned)
    signer = tools / "lib/apksigner.jar"
    run("java", "-jar", signer, "sign", "--ks", key, "--ks-pass", "env:SV_KEY_PASSWORD",
        "--out", output, aligned)
    run("java", "-jar", signer, "verify", "--verbose", output)
    print(output)
