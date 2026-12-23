// Run only during first setup. No network or external Python installation.

(async () => {
    const py = await loadPyodide({indexURL: self.location.origin + "/",
        stdout: line => {
            if (line.startsWith("Extracting")) receive("Extracting game data…");
            if (line.startsWith("Packing")) receive("Packing game data…");
            if (line.startsWith("Building Maternal")) receive("Preparing MaternalBound Redux…");
        }});
    await py.loadPackage(["pyyaml", "pillow", "pydantic"]);
    async function read(path) {
        const response = await fetch(path);
        if (!response.ok) throw Error(path);
        return new Uint8Array(await response.arrayBuffer());
    }
    py.unpackArchive(await read("setup.zip"), "zip");
    py.FS.writeFile("input.sfc", await read("input.sfc"));
    let failure;
    try {
        py.runPython(`from pathlib import Path
from ebtools.cli.build_pack import build_pack
build_pack(Path("input.sfc"), Path("assets.svpack"), redux_out=Path("redux.svpack"), native_redux=True)`);
    } catch (error) { failure = error; }
    // EarthBound is written first, so it can be kept if only Redux fails.
    for (const name of ["assets.svpack", "redux.svpack"])
        if (py.FS.analyzePath(name).exists) receive(py.FS.readFile(name), name);
    if (failure) throw failure;
    receive("done");
})().catch(error => { console.error(String(error)); receive("error"); });
