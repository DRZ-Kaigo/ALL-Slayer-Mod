# All-Slayer-Mod

Mod client pour les six familles de Slayer de Hypixel SkyBlock. Il repère les boss dont le propriétaire est identifiable à l’écran et donne des repères par famille. Pour le Packmaster Soul, il conserve la détection du loup possédé.

## Installation

- Minecraft 26.2, Fabric Loader 0.20.1 ou ultérieur et Java 25.
- Place le JAR du mod dans le dossier `mods` de ton instance.
- En jeu, tape `/asm`, ou ouvre **Mods → All-Slayer-Mod → Configurer**. Déplie **Slayer** dans la colonne de gauche pour choisir une famille, ou ouvre le menu déroulant sur une petite fenêtre. Déplie une section à droite, utilise la recherche ou fais défiler les réglages. Chaque famille a ses propres options, sa couleur et son épaisseur de trait.

## Liste commune des joueurs

Ajoute chaque pseudo une seule fois dans **Liste commune des joueurs**. Chaque colonne du tableau correspond à un Slayer. Coche les cases du joueur pour les familles que tu veux suivre. La croix rouge retire le pseudo pour tous les Slayer. Clique sur **Enregistrer** pour appliquer les changements. Les joueurs déjà configurés dans une version précédente gardent leur réglage pour le Loup.

Ton propre boss est prioritaire. Pour suivre le boss d’un autre joueur, sa case doit être cochée pour la famille concernée et tu dois frapper son boss. Le HUD peut afficher les PV lus dans le nom flottant ainsi qu’un rappel de mécanique. Les rappels généraux ne sont pas des alertes de phase en temps réel.

## Alertes de butin et compteur de PV

Dans `/asm`, ouvre **Loot** (ou **Butin** en français), puis choisis les drops à signaler. Sélectionne le Slayer, coche un objet du catalogue ou ajoute son nom tel qu’il apparaît dans le chat. Un drop commun à plusieurs familles partage la même case. Le message en gras insère le nom du drop à la place de `{drop}`. Tu peux choisir sa couleur, sa taille et sa position. L’alerte utilise les annonces personnelles d’Hypixel.

L’option **Cocoon alert** se règle dans la catégorie de chaque Slayer. Elle utilise la couleur, la taille et la position des alertes de butin. Quand la famille du boss ne peut pas être identifiée, le mod utilise le réglage général.

Dans `/asm`, ouvre **General** pour régler le compteur de PV, l’alerte cocon et l’épaisseur du trait pour les six familles en une fois. **Apply to all Slayers** remplace les valeurs de ces trois options dans chaque famille. Tu peux ensuite les personnaliser dans une catégorie.

Active **Compteur de PV** dans la catégorie du Slayer. Choisis **Couleur des PV** pour régler la couleur de ce compteur indépendamment de la cible. Le compteur se met à jour à partir des PV actuels dans le nom flottant du boss et se masque quand cette valeur est absente.

Les couleurs de la cible, des PV et des alertes se règlent avec une palette de douze couleurs ou un code hexadécimal.

Le bouton **Edit HUD** montre les PV, le texte de suivi et les alertes de butin et de cocon ensemble. Sélectionne un élément en haut, puis clique ou fais glisser dans l’aperçu pour le placer. Les flèches du clavier permettent de l’ajuster. Clique sur **Apply** pour enregistrer la disposition. Les deux alertes ont chacune leur position. Le trait vers la cible prend toujours son départ au réticule.

## Langue

L’anglais est la langue initiale. **Language** dans `/asm` permet de choisir **English**, **Français** ou **Minecraft language**. Ce dernier choix utilise le français pour les variantes françaises de Minecraft et l’anglais pour les autres langues. Les noms d’objets et les noms de boss restent ceux d’Hypixel.

## Compiler les sources

Installe un **JDK 25** et **Python 3.9 ou ultérieur**. Place les outils Java dans le `PATH` ou définis `JAVA_HOME` sur le dossier du JDK.

Depuis ce dossier, lance `python build.py` (ou `py -3 build.py` sur Windows). Le premier lancement vérifie et télécharge les dépendances de compilation dans `build/dependencies`. Le résultat se trouve dans `build/all-slayer-mod-0.3.9.jar`.

- `src/main/java` contient le code du mod.
- `src/main/resources` contient les métadonnées Fabric, la configuration des mixins et la texture unie utilisée pour la coloration.
