"""Build the client mod with Python's standard library and JDK 25."""

import argparse
import concurrent.futures
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent
RESOURCES = ROOT / "src" / "main" / "resources"
JAVA_SOURCES = ROOT / "src" / "main" / "java"
BUILD = ROOT / "build"
CACHE = BUILD / "dependencies"
GAME_METADATA = (
    "https://piston-meta.mojang.com/v1/packages/"
    "5d60a1dceaec1b87c0e0482536ed93cc38aed256/26.2.json"
)
MOULCONFIG_URL = (
    "https://maven.notenoughupdates.org/releases/org/notenoughupdates/moulconfig/"
    "modern-26.2/4.7.2/modern-26.2-4.7.2.jar"
)
MOULCONFIG_SHA256 = "b0411df615117a0baa5986c595ab307da23d5424ffa9780f89445812139e9dad"
EXTRA_LIBRARIES = (
    (
        "https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar",
        "d0c5a082e07410aaff9de7ab196aa6b4236002870f9ba3ad5c1260fcce5110ad",
    ),
    (
        "https://maven.fabricmc.net/net/fabricmc/sponge-mixin/0.17.5+mixin.0.8.7/"
        "sponge-mixin-0.17.5+mixin.0.8.7.jar",
        "03f0065023bfc3045d71bfb99872451d9ad5a0800a5a0dac34ab8c7d5c134f5d",
    ),
    (
        "https://cdn.modrinth.com/data/mOgUt4GM/versions/6Y7arWuG/modmenu-20.0.4.jar",
        "31c413efda285e9a7e13e0f9ff93caa692b74eab023e0b62c16206a22eb2d928",
    ),
)


def download(url, algorithm, expected, name=None):
    target = CACHE / (name or url.rsplit("/", 1)[-1])
    if target.is_file() and hashlib.new(algorithm, target.read_bytes()).hexdigest() == expected:
        return target

    with urlopen(url, timeout=30) as response:
        payload = response.read()
    if hashlib.new(algorithm, payload).hexdigest() != expected:
        raise ValueError(f"Checksum mismatch for {url}")
    target.write_bytes(payload)
    return target


def java_tool(name):
    java_home = os.environ.get("JAVA_HOME")
    executable = name + (".exe" if os.name == "nt" else "")
    if java_home:
        candidate = Path(java_home, "bin", executable)
        if candidate.is_file():
            return str(candidate)
        raise SystemExit(f"{candidate} is missing. Point JAVA_HOME to a JDK 25 installation.")
    result = shutil.which(executable)
    if not result:
        raise SystemExit(f"{name} was not found. Install JDK 25 and set JAVA_HOME or PATH.")
    return result


def package_moulconfig(source, classes):
    destination = classes / "META-INF/jars/moulconfig-26.2-4.7.2.jar"
    destination.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(source) as upstream, ZipFile(destination, "w") as nested:
        metadata = json.loads(upstream.read("fabric.mod.json"))
        metadata.update(id="all_slayer_moulconfig", name="MoulConfig for All-Slayer-Mod",
                        version="4.7.2", license=["LGPL-3.0-or-later", "MPL-2.0"], environment="client")
        for entry in upstream.infolist():
            contents = json.dumps(metadata).encode("utf-8") if entry.filename == "fabric.mod.json" else upstream.read(entry)
            nested.writestr(entry, contents)


def build(moulconfig_override=None):
    javac, jar = java_tool("javac"), java_tool("jar")
    version = subprocess.check_output([javac, "-version"], text=True).split()[-1]
    if version.split(".", 1)[0] != "25":
        raise SystemExit(f"JDK 25 is required. Found javac {version}.")

    CACHE.mkdir(parents=True, exist_ok=True)
    metadata_path = download(GAME_METADATA, "sha1", "5d60a1dceaec1b87c0e0482536ed93cc38aed256")
    metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
    client = metadata["downloads"]["client"]
    dependencies = [(client["url"], "sha1", client["sha1"], "minecraft-26.2-client.jar")]
    for library in metadata["libraries"]:
        artifact = library.get("downloads", {}).get("artifact")
        if artifact and len(library["name"].split(":")) == 3:
            dependencies.append((artifact["url"], "sha1", artifact["sha1"]))
    dependencies.extend((url, "sha256", checksum) for url, checksum in EXTRA_LIBRARIES)
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        libraries = list(pool.map(lambda args: download(*args), dependencies))
    moulconfig = moulconfig_override or download(MOULCONFIG_URL, "sha256", MOULCONFIG_SHA256)
    classpath = os.pathsep.join(str(path) for path in [*libraries, moulconfig])

    mod = json.loads((RESOURCES / "fabric.mod.json").read_text(encoding="utf-8"))
    output = BUILD / f"all-slayer-mod-{mod['version']}.jar"
    with tempfile.TemporaryDirectory(prefix="classes-", dir=BUILD) as directory:
        classes = Path(directory)
        shutil.copytree(RESOURCES, classes, dirs_exist_ok=True)
        package_moulconfig(moulconfig, classes)
        sources = sorted(str(path) for path in JAVA_SOURCES.rglob("*.java"))
        subprocess.run(
            [javac, "-encoding", "UTF-8", "-proc:none", "--release", "25", "-cp", classpath,
             "-d", str(classes), *sources],
            check=True,
        )
        subprocess.run([jar, "--create", "--file", str(output), "-C", str(classes), "."], check=True)

    print(output.relative_to(ROOT))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--moulconfig-jar", type=Path, help="Build with a compatible replacement MoulConfig JAR")
    build(parser.parse_args().moulconfig_jar)
