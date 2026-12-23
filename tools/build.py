"""Build the app and its game library. Needs the game submodule, JDK 17, CMake, Ninja and Android SDK installed."""
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import tarfile

root = Path(__file__).resolve().parents[1]
work = Path(sys.argv[1]).resolve()
work.mkdir(parents=True, exist_ok=True)
sdk = Path(os.environ["ANDROID_HOME"])
ndk = sdk / "ndk/27.2.12479018"
archive = work / "sdl.tar.gz"
sdl = work / "SDL2-2.32.10"
if not archive.exists():
    subprocess.run(["curl", "-fsSL", "https://github.com/libsdl-org/SDL/releases/download/release-2.32.10/SDL2-2.32.10.tar.gz",
                    "-o", archive], check=True)
if hashlib.sha256(archive.read_bytes()).hexdigest() != "5f5993c530f084535c65a6879e9b26ad441169b3e25d789d83287040a9ca5165":
    raise ValueError("Unexpected SDL archive")
if not sdl.exists():
    with tarfile.open(archive) as tar:
        tar.extractall(work, members=(m for m in tar if m.isfile()), filter="data")
for abi in ("arm64-v8a", "x86_64"):
    d = work / "build" / abi
    subprocess.run([
        "cmake", "-S", root / "game/port/unix", "-B", d, "-G", "Ninja",
        f"-DCMAKE_TOOLCHAIN_FILE={ndk.as_posix()}/build/cmake/android.toolchain.cmake",
        f"-DANDROID_ABI={abi}", "-DANDROID_PLATFORM=android-28", "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON",
        "-DANDROID_STL=c++_static", "-DCMAKE_BUILD_TYPE=Release", "-DEB_RUNTIME_ASSETS=ON", "-DEB_WERROR=OFF",
        f"-DSV_SDL_SOURCE={sdl.as_posix()}", "-DSDL_STATIC=OFF", "-DSDL_TEST=OFF",
    ], check=True)
    subprocess.run(["cmake", "--build", d, "--target", "earthbound", "-j", "8"], check=True)
for name, dest in (("prepare", work / "assets"), ("package", work)):
    subprocess.run([sys.executable, root / "tools" / f"{name}.py", dest], check=True)
