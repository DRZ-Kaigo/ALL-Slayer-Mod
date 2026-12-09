package wolfslayer;

import java.util.Locale;

enum Slayer {
    ZOMBIE("Zombie", "Revenant Horror", "Atoned Horror"),
    SPIDER("Araignée", "Tarantula Broodfather", "Conjoined Brood", "Primordial Broodfather"),
    WOLF("Loup", "Sven Packmaster", "Packmaster Soul"),
    ENDERMAN("Enderman", "Voidgloom Seraph"),
    BLAZE("Blaze", "Inferno Demonlord"),
    VAMPIRE("Vampire", "Riftstalker Bloodfiend");

    final String title;
    private final String[] bosses;

    Slayer(String title, String... bosses) {
        this.title = title;
        this.bosses = bosses;
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    String bossName(String label) {
        for (String name : bosses) {
            if (label.contains(name)) return name;
        }
        return null;
    }

    static Slayer fromLabel(String label) {
        for (Slayer family : values()) {
            if (family.bossName(label) != null) return family;
        }
        return null;
    }
}
