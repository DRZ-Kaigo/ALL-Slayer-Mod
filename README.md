# Wolf Slayer Possession

Mod client expérimental pour le Wolf Slayer T5 de Hypixel SkyBlock. Il identifie le Packmaster Soul du compte connecté et colore le boss ou le loup probablement possédé selon la phase du combat.

## Installation

- Minecraft 26.2, Fabric Loader 0.20.1 ou ultérieur et Java 25.
- Place le JAR du mod dans le dossier `mods` de ton instance.
- Avec Mod Menu 20.0.4, ouvre **Mods → Wolf Slayer Possession → Configurer** pour modifier la couleur partagée par la coloration et la ligne vers le boss, ou régler l’épaisseur de la ligne de 1 à 10.

## Liste blanche

Dans les réglages du mod, ouvre **Liste blanche** et ajoute les pseudos Minecraft séparés par des virgules. Ton boss reste prioritaire. Sinon, le mod suit un boss de la liste à la fois et choisit le plus proche lorsqu'il doit acquérir une nouvelle cible.

## Compiler les sources

Installe un **JDK 25** et **Python 3.9 ou ultérieur**. Place les outils Java dans le `PATH` ou définis `JAVA_HOME` sur le dossier du JDK.

Depuis ce dossier, lance `python build.py` (ou `py -3 build.py` sur Windows). Le premier lancement vérifie et télécharge les dépendances de compilation dans `build/dependencies`. Le résultat se trouve dans `build/wolf-slayer-possession-0.2.6.jar`.

- `src/main/java` contient le code du mod.
- `src/main/resources` contient les métadonnées Fabric, la configuration des mixins et la texture unie utilisée pour la coloration.
