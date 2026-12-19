// Run only during first setup. No network or external Python installation.

(async () => {
    const py = await loadPyodide({indexURL: self.location.origin + "/",
        stdout: line => {
            if (line.startsWith("Extracting")) receive("Extracting game data…");
            if (line.startsWith("Packing")) receive("Packing game data…");
        }});
    await py.loadPackage(["pyyaml", "pillow", "pydantic"]);
    async function read(path) {
        const response = await fetch(path);
        if (!response.ok) throw Error(path);
        return new Uint8Array(await response.arrayBuffer());
    }
    py.unpackArchive(await read("setup.zip"), "zip");
    py.FS.writeFile("input.sfc", await read("input.sfc"));
    py.runPython("from pathlib import Path\nfrom ebtools.cli.build_pack import build_pack\nbuild_pack(Path('input.sfc'),Path('assets.svpack'))");
    const bytes = py.FS.readFile("assets.svpack");
    receive(bytes.buffer);
})().catch(error => { console.error(String(error)); receive("error"); });
