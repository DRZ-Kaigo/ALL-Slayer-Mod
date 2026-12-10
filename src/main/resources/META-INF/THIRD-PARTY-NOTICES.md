# Third-party notices

## MoulConfig 4.7.2

All-Slayer-Mod uses **MoulConfig** by Moulberry, Linnea Gräf (nea89), and the upstream contributors. MoulConfig is distributed under the **GNU Lesser General Public License, version 3 or later**. The LGPL 3.0 and GPL 3.0 texts are included under `META-INF/licenses/`.

The library is a separate nested JAR at `META-INF/jars/moulconfig-26.2-4.7.2.jar`. The build repackages its Fabric descriptor with a distinct mod ID. Its compiled classes, graphical resources, and access widener come from the upstream artifact.

- [MoulConfig 4.7.2 source and build files](https://github.com/NotEnoughUpdates/MoulConfig/tree/4.7.2)
- [Exact Maven source artifact for Minecraft 26.2](https://maven.notenoughupdates.org/releases/org/notenoughupdates/moulconfig/modern-26.2/4.7.2/modern-26.2-4.7.2-sources.jar)
- The accompanying All-Slayer-Mod source archive includes copies of those sources in `third-party/`.

The accompanying application source and `build.py` can rebuild All-Slayer-Mod against a modified compatible copy of MoulConfig. With Java 25 and Python installed, run:

```text
python build.py --moulconfig-jar path/to/replacement.jar
```

Use the resulting JAR in the Minecraft 26.2 instance. Modification of the library, relinking with an interface-compatible version, and reverse engineering for debugging such modifications are permitted under its license.

## LibNinePatch 1.2.0

The upstream MoulConfig JAR includes **LibNinePatch** by Juuxel, under the **Mozilla Public License 2.0**. Its original license text is preserved as `LICENSE` inside the nested JAR.

- [LibNinePatch source](https://github.com/Juuxel/LibNinePatch)
- [LibNinePatch 1.2.0 Maven source artifact](https://repo.maven.apache.org/maven2/io/github/juuxel/libninepatch/1.2.0/libninepatch-1.2.0-sources.jar)
