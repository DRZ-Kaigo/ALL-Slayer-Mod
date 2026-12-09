package wolfslayer;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

final class Settings {
    enum Feature {
        TRACKING("tracking", "Détection du boss", "Active ou coupe le suivi de ton Wolf Slayer T5."),
        HUD("hud", "Texte en haut de l’écran", "Affiche l’état du combat et le nom du loup probable."),
        HIGHLIGHT("highlight", "Coloration du loup", "Colore le Packmaster Soul ou, pendant la possession, le loup possédé probable."),
        DIRECTION("direction", "Ligne vers le boss", "Relie le réticule à ton Packmaster Soul avec la couleur choisie."),
        NAME("name", "Indice du nom", "Utilise la mention Possessed lorsqu’elle apparaît sur le loup."),
        GHOST("ghost", "Trajectoire du fantôme", "Utilise la proximité du fantôme pour estimer quel loup est possédé."),
        TELEPORT("teleport", "Téléportation d’Explosive", "Utilise les déplacements brusques du loup Explosive."),
        VOLLEY("volley", "Rafale du Ranger", "Utilise les tirs rapides attribuables au loup Ranger.");

        final String key;
        final String title;
        final String help;

        Feature(String key, String title, String help) {
            this.key = key;
            this.title = title;
            this.help = help;
        }
    }

    private record Preferences(Map<Feature, Boolean> features, int color, int lineThickness,
                               Map<String, Boolean> whitelistedPlayers) {}

    static final int MIN_LINE_THICKNESS = 1;
    static final int MAX_LINE_THICKNESS = 10;

    private static final String COLOR_KEY = "highlight_color";
    private static final String THICKNESS_KEY = "line_thickness";
    private static final String WHITELIST_KEY = "whitelisted_players";
    private static final int DEFAULT_LINE_THICKNESS = 2;
    private static final int DEFAULT_COLOR = 0xFFFFD75E;
    private static final Pattern RGB = Pattern.compile("#?([0-9a-fA-F]{6})");
    private static final Pattern PLAYER_NAME = Pattern.compile("[a-zA-Z0-9_]{1,16}");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
        .resolve("wolf-slayer-possession.properties");
    private static volatile Preferences preferences = load();

    private Settings() {}

    static boolean enabled(Feature feature) {
        return preferences.features().get(feature);
    }

    static int highlightColor() {
        return preferences.color();
    }

    static int lineThickness() {
        return preferences.lineThickness();
    }

    static Map<String, Boolean> whitelistedPlayers() {
        return preferences.whitelistedPlayers();
    }

    static boolean isWhitelisted(String name) {
        return name != null && Boolean.TRUE.equals(whitelistedPlayers().get(name.toLowerCase(Locale.ROOT)));
    }

    static String normalizePlayerName(String name) {
        String stripped = name.strip();
        return PLAYER_NAME.matcher(stripped).matches() ? stripped.toLowerCase(Locale.ROOT) : "";
    }

    static synchronized void setWhitelist(Map<String, Boolean> players) throws IOException {
        if (!players.equals(whitelistedPlayers())) {
            save(new Preferences(preferences.features(), preferences.color(), preferences.lineThickness(),
                Collections.unmodifiableMap(new LinkedHashMap<>(players))));
            Tracker.whitelistChanged();
        }
    }

    static String hexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    static int parseColor(String hex) {
        var match = RGB.matcher(hex.strip());
        return match.matches() ? 0xFF000000 | Integer.parseInt(match.group(1), 16) : 0;
    }

    static synchronized void toggle(Feature feature) throws IOException {
        var next = new EnumMap<Feature, Boolean>(preferences.features());
        next.put(feature, !next.get(feature));
        save(new Preferences(next, preferences.color(), preferences.lineThickness(), whitelistedPlayers()));
    }

    static synchronized void setHighlightColor(int color) throws IOException {
        save(new Preferences(preferences.features(), 0xFF000000 | color, preferences.lineThickness(),
            whitelistedPlayers()));
    }

    static synchronized void setLineThickness(int thickness) throws IOException {
        int value = Math.clamp(thickness, MIN_LINE_THICKNESS, MAX_LINE_THICKNESS);
        if (value != preferences.lineThickness()) {
            save(new Preferences(preferences.features(), preferences.color(), value, whitelistedPlayers()));
        }
    }

    private static void save(Preferences next) throws IOException {
        var data = new Properties();
        next.features().forEach((key, value) -> data.setProperty(key.key, value.toString()));
        data.setProperty(COLOR_KEY, hexColor(next.color()));
        data.setProperty(THICKNESS_KEY, Integer.toString(next.lineThickness()));
        data.setProperty(WHITELIST_KEY, String.join(",", next.whitelistedPlayers().entrySet().stream()
            .map(entry -> entry.getValue() ? entry.getKey() : "-" + entry.getKey()).toList()));
        Files.createDirectories(FILE.getParent());
        Path temporary = Files.createTempFile(FILE.getParent(), "wolf-slayer-possession-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                data.store(writer, "Wolf Slayer Possession");
            }
            try {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
            preferences = next;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Preferences load() {
        var data = new Properties();
        if (Files.isRegularFile(FILE)) {
            try (var reader = Files.newBufferedReader(FILE)) {
                data.load(reader);
            } catch (IOException | IllegalArgumentException error) {
                LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not read settings", error);
                data.clear();
            }
        }
        var result = new EnumMap<Feature, Boolean>(Feature.class);
        for (Feature feature : Feature.values()) {
            result.put(feature, !"false".equalsIgnoreCase(data.getProperty(feature.key, "").strip()));
        }
        int color = parseColor(data.getProperty(COLOR_KEY, ""));
        int thickness = DEFAULT_LINE_THICKNESS;
        try {
            thickness = Math.clamp(Integer.parseInt(data.getProperty(THICKNESS_KEY, "").strip()),
                MIN_LINE_THICKNESS, MAX_LINE_THICKNESS);
        } catch (NumberFormatException ignored) {
            // Missing or malformed values use the original two-unit line.
        }
        var players = new LinkedHashMap<String, Boolean>();
        for (String entry : data.getProperty(WHITELIST_KEY, "").strip().split("[,\\s]+")) {
            boolean enabled = !entry.startsWith("-");
            String name = normalizePlayerName(enabled ? entry : entry.substring(1));
            if (!name.isEmpty()) players.put(name, enabled);
        }
        return new Preferences(result, color == 0 ? DEFAULT_COLOR : color, thickness,
            Collections.unmodifiableMap(players));
    }
}
