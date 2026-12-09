package wolfslayer;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

final class Settings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("wolf-slayer-possession.properties");
    private static volatile Map<Settings.Feature, Boolean> values = load();

    private Settings() {
    }

    static boolean enabled(Settings.Feature settings$feature) {
        return values.get(settings$feature);
    }

    static synchronized void toggle(Settings.Feature settings$feature) throws IOException {
        EnumMap<Settings.Feature, Boolean> enummap = new EnumMap<>(values);
        enummap.put(settings$feature, !(Boolean)enummap.get(settings$feature));
        Properties properties = new Properties();
        enummap.forEach((settings$feature1, obool) -> properties.setProperty(settings$feature1.key, obool.toString()));
        Files.createDirectories(FILE.getParent());
        Path path = Files.createTempFile(FILE.getParent(), "wolf-slayer-possession-", ".tmp");

        try {
            try (BufferedWriter bufferedwriter = Files.newBufferedWriter(path)) {
                properties.store(bufferedwriter, "Wolf Slayer Possession");
            }

            try {
                Files.move(path, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException atomicmovenotsupportedexception) {
                Files.move(path, FILE, StandardCopyOption.REPLACE_EXISTING);
            }

            values = enummap;
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static Map<Settings.Feature, Boolean> load() {
        Properties properties = new Properties();
        if (Files.isRegularFile(FILE)) {
            try (BufferedReader bufferedreader = Files.newBufferedReader(FILE)) {
                properties.load(bufferedreader);
            } catch (IOException | IllegalArgumentException ioexception) {
                LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not read settings", ioexception);
                properties.clear();
            }
        }

        EnumMap<Settings.Feature, Boolean> enummap = new EnumMap<>(Settings.Feature.class);

        for (Settings.Feature settings$feature : Settings.Feature.values()) {
            enummap.put(settings$feature, !"false".equalsIgnoreCase(properties.getProperty(settings$feature.key, "").strip()));
        }

        return enummap;
    }

    enum Feature {
        TRACKING("tracking", "Détection du boss", "Active ou coupe le suivi de ton Wolf Slayer T5."),
        HUD("hud", "Texte en haut de l’écran", "Affiche l’état du combat et le nom du loup probable."),
        HIGHLIGHT("highlight", "Repère sur le loup", "Dessine des coins jaunes sur le loup possédé probable, s’il est visible."),
        NAME("name", "Indice du nom", "Utilise la mention Possessed lorsqu’elle apparaît sur le loup."),
        GHOST("ghost", "Trajectoire du fantôme", "Utilise la proximité du fantôme pour estimer quel loup est possédé."),
        TELEPORT("teleport", "Téléportation d’Explosive", "Utilise les déplacements brusques du loup Explosive."),
        VOLLEY("volley", "Rafale du Ranger", "Utilise les tirs rapides attribuables au loup Ranger.");

        final String key;
        final String title;
        final String help;

        Feature(String s1, String s2, String s3) {
            this.key = s1;
            this.title = s2;
            this.help = s3;
        }
    }
}
