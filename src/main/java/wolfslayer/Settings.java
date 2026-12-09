package wolfslayer;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

final class Settings {
    private static final String COLOR_KEY = "highlight_color";
    private static final int DEFAULT_COLOR = -10402;
    private static final Pattern RGB = Pattern.compile("#?([0-9a-fA-F]{6})");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("wolf-slayer-possession.properties");
    private static volatile Settings.Preferences preferences = load();

    private Settings() {
    }

    static boolean enabled(Settings.Feature settings$feature) {
        return preferences.features().get(settings$feature);
    }

    static int highlightColor() {
        return preferences.color();
    }

    static String hexColor(int i) {
        return String.format(Locale.ROOT, "#%06X", i & 16777215);
    }

    static int parseColor(String s) {
        Matcher matcher = RGB.matcher(s.strip());
        return matcher.matches() ? 0xFF000000 | Integer.parseInt(matcher.group(1), 16) : 0;
    }

    static synchronized void toggle(Settings.Feature settings$feature) throws IOException {
        EnumMap<Settings.Feature, Boolean> enummap = new EnumMap<>(preferences.features());
        enummap.put(settings$feature, !(Boolean)enummap.get(settings$feature));
        save(new Settings.Preferences(enummap, preferences.color()));
    }

    static synchronized void setHighlightColor(int i) throws IOException {
        save(new Settings.Preferences(preferences.features(), 0xFF000000 | i));
    }

    private static void save(Settings.Preferences settings$preferences) throws IOException {
        Properties properties = new Properties();
        settings$preferences.features().forEach((settings$feature, obool) -> properties.setProperty(settings$feature.key, obool.toString()));
        properties.setProperty("highlight_color", hexColor(settings$preferences.color()));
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

            preferences = settings$preferences;
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static Settings.Preferences load() {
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

        int i = parseColor(properties.getProperty("highlight_color", ""));
        return new Settings.Preferences(enummap, i == 0 ? -10402 : i);
    }

    enum Feature {
        TRACKING("tracking", "Détection du boss", "Active ou coupe le suivi de ton Wolf Slayer T5."),
        HUD("hud", "Texte en haut de l’écran", "Affiche l’état du combat et le nom du loup probable."),
        HIGHLIGHT("highlight", "Coloration du loup", "Colore le modèle entier du loup possédé probable."),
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

    private record Preferences(Map<Settings.Feature, Boolean> features, int color) {
    }
}
