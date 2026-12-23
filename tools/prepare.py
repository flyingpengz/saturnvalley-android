"""Assemble the offline ROM importer. Only source files and build metadata are staged."""
import base64
import hashlib
import json
import os
import subprocess
import sys
import tarfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "game"
out = Path(sys.argv[1]).resolve()
out.mkdir(parents=True, exist_ok=True)


def fetch(url, path, digest, algorithm="sha256"):
    if not path.exists():
        subprocess.run(["curl", "-fsSL", "--retry", "3", url, "-o", str(path)], check=True)
    if hashlib.new(algorithm, path.read_bytes()).digest() != digest:
        raise ValueError(f"Unexpected checksum for {path.name}")


archive = out.parent / "py.tgz"
fetch("https://registry.npmjs.org/pyodide/-/pyodide-0.27.7.tgz", archive,
      base64.b64decode("RUSVJlhQdfWfgO9hVHCiXoG+nVZQRS5D9FzgpLJ/VcgGBLSAKoPL8kTiOikxbHQm1kRISeWUBdulEgO26qpSRA=="), "sha512")
with tarfile.open(archive) as tar:
    for name in ("pyodide.js", "pyodide.asm.js", "pyodide.asm.wasm", "pyodide-lock.json", "python_stdlib.zip"):
        (out / name).write_bytes(tar.extractfile("package/" + name).read())
packages = json.loads((out / "pyodide-lock.json").read_text())["packages"]
for key in ("pyyaml", "pillow", "pydantic", "pydantic-core", "typing-extensions", "annotated-types"):
    pkg = packages[key]
    name = pkg["file_name"]
    fetch("https://cdn.jsdelivr.net/pyodide/v0.27.7/full/" + name, out / name, bytes.fromhex(pkg["sha256"]))

# Upstream's published Redux patch, the same one the Windows setup tool carries.
patch = Path(os.environ["SV_REDUX_BPS"]).read_bytes()
constants = (ROOT / "ebtools/redux_reference.py").read_text(encoding="utf8")
if f'PINNED_PATCH_SHA256 = "{hashlib.sha256(patch).hexdigest()}"' not in constants:
    raise ValueError("SV_REDUX_BPS is not the pinned upstream Redux patch")

with zipfile.ZipFile(out / "setup.zip", "w", zipfile.ZIP_DEFLATED) as z:
    for path in (ROOT / "ebtools").rglob("*.py"):
        rel = path.relative_to(ROOT).as_posix()
        data = path.read_text(encoding="utf8")
        if rel.startswith("ebtools/cli/"):
            if path.stem == "__init__":
                data = ""
            elif path.stem not in {"build_pack", "embed", "extract", "pack_all", "migrate_text"}:
                continue
            # The importer calls functions directly. Drop CLI-only annotation metadata.
            data = data.replace("from cyclopts import Parameter", "def Parameter(**kwargs): return None")
        z.writestr(rel, data)
    for name in ("earthbound.yml", "commondefs.yml", "src/data/text_refs.h", "src/data/runtime/asset_list.txt"):
        z.write(ROOT / name, name)
    z.writestr("MaternalBound-Redux.bps", patch)
    for path in (ROOT / "src/custom_assets").rglob("*.json"):
        z.write(path, path.relative_to(ROOT))

fetch("https://raw.githubusercontent.com/pyodide/pyodide/0.27.7/LICENSE", out.parent / "pyodide-license.txt",
      bytes.fromhex("1f256ecad192880510e84ad60474eab7589218784b9a50bc7ceee34c2b91f1d5"))
fetch("https://raw.githubusercontent.com/python/cpython/v3.12.7/LICENSE", out.parent / "python-license.txt",
      bytes.fromhex("3b2f81fe21d181c499c59a256c8e1968455d6689d269aa85373bfb6af41da3bf"))
