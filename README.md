# All-Slayer-Mod

A client-side Fabric mod for the six Hypixel SkyBlock Slayer families. It tracks Slayer bosses, displays combat alerts, and lets you customize the HUD and the mechanics you want to see.

## Installation

1. Use Minecraft 26.2 with Fabric Loader 0.20.1 or later and Java 25.
2. Download the mod JAR from [GitHub Releases](https://github.com/DRZ-Kaigo/ALL-Slayer-Mod/releases) and put it in your instance's `mods` folder.
3. In game, run `/asm` or open **All-Slayer-Mod → Configure** in Mod Menu.

Install Fabric Language Kotlin to use the MoulConfig interface. To switch interfaces, use **Old interface** in **General** or **New interface** in the classic menu. The mod remembers your choice. Run `/asm classic` to open the classic menu once.

## Combat mechanics

Open a Slayer category and enable **Combat mechanic alerts**. Use **Combat options** to choose individual alerts, highlights, countdowns, and sounds where available.

| Slayer | Supported mechanics |
| --- | --- |
| Zombie | TNT markers and nearby projectiles. The Atoned Horror's Thermonuclear attack has an alert, an estimated countdown, and a red danger ring with a radius of seven blocks. |
| Spider | Web of Lies and egg sac warnings. Each detected sac has one outline, leaving Hypixel's hit counter visible. |
| Wolf | Sven's Alpha pups, Howl, and Ferocious Charge. The Packmaster Soul tracker can highlight the possessed wolf. |
| Enderman | Yang Glyph warnings, a direction line, and an estimated countdown after landing. Nukekubi models use your Enderman highlight color. The mod skips signals it cannot confidently attribute to your Voidgloom. |
| Blaze | Quazii and Typhoeus during Demonsplit, Hellion Shield attunement, dagger-switch reminders, and Fire Pillar alerts. The reminder can also use Hypixel's wrong-attunement message. |
| Vampire | Twinclaws, Mania, Impel prompts, Killer Spring, and Blood Ichor. Countdown availability depends on the combat signal. |

Combat alerts rely on signals visible to the client. Countdowns use a server-displayed duration or an estimate from the observed start of the mechanic. Dagger changes and Impel actions are manual.

## Boss tracking and friends

Your own boss takes priority. In **Friend**, add a username once and check the Slayer columns you want to follow. A friend's boss becomes eligible for tracking after you hit it. Use the red cross to remove a player from the list and **Save** to apply your changes.

## HUD, loot, and settings

- **Edit HUD** previews boss HP, boss tracking, loot alerts, cocoon alerts, and the dagger reminder together. Select an element, drag it or use the arrow keys to position it, then select **Apply**. The **Dagger** tab includes a text size slider.
- **Boss HP** reads the current health from the boss's floating name. Its color is configurable separately from the highlight.
- **Loot** lets you select drops by Slayer or add item names as they appear in chat. Use `{drop}` in the alert message to insert the item name. The text, color, size, and position are configurable.
- **Cocoon alert** reports personal captures announced by Hypixel. The separate Spider combat settings control warnings for the boss's egg sacs.
- **General → Apply to all Slayers** applies the shared HP, cocoon alert, and line thickness settings to every Slayer. Each category can then be customized individually.

English is the default language. Use the gear in the menu to switch to French or follow your Minecraft language. Boss and item names follow Hypixel's naming.

## Build from source

Install JDK 25 and Python 3.9 or later. Put Java on your `PATH` or point `JAVA_HOME` at your JDK. Run the following command from the project directory.

~~~sh
python build.py
~~~

On Windows, `py -3 build.py` also works. The build downloads and verifies its dependencies and writes the JAR to `build/all-slayer-mod-0.3.10.jar`.

## Third-party licenses

The mod bundles MoulConfig 4.7.2. The [third-party notices](src/main/resources/META-INF/THIRD-PARTY-NOTICES.md) include license details, source links, and instructions for building against a compatible replacement library. The source archive attached to the GitHub release includes the relevant dependency sources in `third-party/`.

Before distributing a build, run the release check with PowerShell 7 and the original upstream MoulConfig JAR.

~~~powershell
pwsh -File tools/Verify-ReleaseLicenses.ps1 -ModJar path/to/mod.jar -SourcesZip path/to/sources.zip -UpstreamMoulConfig build/dependencies/modern-26.2-4.7.2.jar
~~~
