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
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import wolfslayer.SharedSlayerSettings.Option;

final class Settings {
    enum Feature {
        TRACKING("tracking", "feature.tracking", "feature.tracking_help"),
        HUD("hud", "feature.hud", "feature.hud_help"),
        HIGHLIGHT("highlight", "feature.highlight_alt", "feature.highlight_help"),
        DIRECTION("direction", "feature.direction", "feature.direction_help"),
        NAME("name", "feature.name", "feature.name_help"),
        GHOST("ghost", "feature.ghost", "feature.ghost_help"),
        TELEPORT("teleport", "feature.teleport", "feature.teleport_help"),
        VOLLEY("volley", "feature.volley", "feature.volley_help"),
        HEALTH("health", "feature.health", "feature.health_help"),
        COCOON("cocoon", "cocoon.toggle", "feature.cocoon_help"),
        MECHANICS("mechanics", "feature.mechanics", "feature.mechanics_help"),
        COMBAT_TIMERS("combat_timers", "mechanic.timers", "mechanic.toggle_help"),
        COMBAT_SOUND("combat_sound", "mechanic.sound", "mechanic.toggle_help"),
        GLYPH_ALERT(Slayer.ENDERMAN, "glyph_alert"), GLYPH_HIGHLIGHT(Slayer.ENDERMAN, "glyph_highlight"),
        GLYPH_LINE(Slayer.ENDERMAN, "glyph_line"), NUKEKUBI_ALERT(Slayer.ENDERMAN, "nukekubi_alert"),
        NUKEKUBI_HIGHLIGHT(Slayer.ENDERMAN, "nukekubi_highlight"),
        EGG_ALERT(Slayer.SPIDER, "egg_alert"), EGG_HIGHLIGHT(Slayer.SPIDER, "egg_highlight"),
        BLAZE_DAGGER(Slayer.BLAZE, "blaze_dagger"), BLAZE_DEMONS(Slayer.BLAZE, "blaze_demons"),
        FIRE_PILLAR(Slayer.BLAZE, "fire_pillar"),
        TNT(Slayer.ZOMBIE, "tnt"), THERMONUCLEAR(Slayer.ZOMBIE, "thermonuclear"),
        THERMONUCLEAR_ZONE(Slayer.ZOMBIE, "thermonuclear_zone"),
        PUPS(Slayer.WOLF, "pups"), HOWL(Slayer.WOLF, "howl"), CHARGE(Slayer.WOLF, "charge"),
        TWINCLAWS(Slayer.VAMPIRE, "twinclaws"), IMPEL(Slayer.VAMPIRE, "impel"), MANIA(Slayer.VAMPIRE, "mania"),
        KILLER_SPRING(Slayer.VAMPIRE, "killer_spring"), BLOOD_ICHOR(Slayer.VAMPIRE, "blood_ichor");

        final String key;
        final String title;
        final String help;
        final Slayer slayer;

        Feature(String key, String title, String help) {
            this(null, key, title, help);
        }

        Feature(Slayer slayer, String key) {
            this(slayer, "combat_" + key, "mechanic." + key, "mechanic.toggle_help");
        }

        Feature(Slayer slayer, String key, String title, String help) {
            this.slayer = slayer;
            this.key = key;
            this.title = title;
            this.help = help;
        }

        String title() { return I18n.t(title); }
        String help() { return I18n.t(help); }

        static java.util.List<Feature> combatFor(Slayer family) {
            return java.util.Arrays.stream(values()).filter(feature -> feature == COMBAT_TIMERS || feature.slayer == family
                || (feature == COMBAT_SOUND && (family == Slayer.ENDERMAN || family == Slayer.BLAZE
                    || family == Slayer.SPIDER || family == Slayer.ZOMBIE)))
                .toList();
        }

        boolean mechanicEnabled() {
            return Settings.enabled(slayer, MECHANICS) && Settings.enabled(slayer, this);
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
    private static final Path ROSTER_FILE = FILE.resolveSibling("slayer-players.properties");
    private static final Map<Slayer, Preferences> profiles = new EnumMap<>(Slayer.class);
    private static Map<String, Set<Slayer>> roster;

    private Settings() {}

    private static synchronized Preferences preferences(Slayer family) {
        return profiles.computeIfAbsent(family, Settings::load);
    }

    private static Path file(Slayer family) {
        return family == Slayer.WOLF ? FILE : FILE.resolveSibling("slayer-" + family.key() + ".properties");
    }

    static boolean enabled(Feature feature) {
        return enabled(Slayer.WOLF, feature);
    }

    static boolean enabled(Slayer family, Feature feature) {
        return switch (feature) {
            case HEALTH -> SharedSlayerSettings.enabled(family, Option.HEALTH,
                preferences(family).features().get(Feature.HEALTH));
            case COCOON -> SharedSlayerSettings.enabled(family, Option.COCOON, DropAlerts.preference().cocoon());
            default -> preferences(family).features().get(feature);
        };
    }

    static int highlightColor() {
        return highlightColor(Slayer.WOLF);
    }

    static int highlightColor(Slayer family) {
        return preferences(family).color();
    }

    static int lineThickness() {
        return lineThickness(Slayer.WOLF);
    }

    static int lineThickness(Slayer family) {
        return SharedSlayerSettings.thickness(family, preferences(family).lineThickness());
    }

    static synchronized Map<String, Set<Slayer>> playerRoster() {
        if (roster == null) {
            var result = new LinkedHashMap<String, Set<Slayer>>();
            if (Files.isRegularFile(ROSTER_FILE)) {
                Properties data = read(ROSTER_FILE);
                for (String name : data.getProperty("players", "").split(",")) {
                    if (normalizePlayerName(name).isEmpty()) continue;
                    var enabled = java.util.EnumSet.noneOf(Slayer.class);
                    for (Slayer family : Slayer.values()) {
                        if (Boolean.parseBoolean(data.getProperty(name + "." + family.key()))) enabled.add(family);
                    }
                    result.put(name, Set.copyOf(enabled));
                }
            } else {
                preferences(Slayer.WOLF).whitelistedPlayers().forEach((name, enabled) ->
                    result.put(name, enabled ? Set.of(Slayer.WOLF) : Set.of()));
            }
            roster = Collections.unmodifiableMap(result);
        }
        return roster;
    }

    static boolean isWhitelisted(String name) {
        return isWhitelisted(Slayer.WOLF, name);
    }

    static boolean isWhitelisted(Slayer family, String name) {
        return name != null && playerRoster().getOrDefault(name.toLowerCase(Locale.ROOT), Set.of()).contains(family);
    }

    static String normalizePlayerName(String name) {
        String stripped = name.strip();
        return PLAYER_NAME.matcher(stripped).matches() ? stripped.toLowerCase(Locale.ROOT) : "";
    }

    static synchronized void setPlayerRoster(Map<String, Set<Slayer>> players) throws IOException {
        if (players.equals(playerRoster())) return;
        var saved = new LinkedHashMap<String, Set<Slayer>>();
        var data = new Properties();
        data.setProperty("players", String.join(",", players.keySet()));
        players.forEach((name, families) -> {
            saved.put(name, Set.copyOf(families));
            families.forEach(family -> data.setProperty(name + "." + family.key(), "true"));
        });
        write(ROSTER_FILE, data);
        roster = Collections.unmodifiableMap(saved);
        Tracker.whitelistChanged();
        SlayerTracker.rosterChanged();
    }

    static String hexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    static int parseColor(String hex) {
        var match = RGB.matcher(hex.strip());
        return match.matches() ? 0xFF000000 | Integer.parseInt(match.group(1), 16) : 0;
    }

    static synchronized void toggle(Slayer family, Feature feature) throws IOException {
        if (feature == Feature.HEALTH || feature == Feature.COCOON) {
            Option option = feature == Feature.HEALTH ? Option.HEALTH : Option.COCOON;
            SharedSlayerSettings.set(family, option, Boolean.toString(!enabled(family, feature)));
            return;
        }
        Preferences current = preferences(family);
        var next = new EnumMap<Feature, Boolean>(current.features());
        next.put(feature, !next.get(feature));
        save(family, new Preferences(next, current.color(), current.lineThickness(), current.whitelistedPlayers()));
    }

    static synchronized void setHighlightColor(Slayer family, int color) throws IOException {
        Preferences current = preferences(family);
        save(family, new Preferences(current.features(), 0xFF000000 | color, current.lineThickness(),
            current.whitelistedPlayers()));
    }

    static synchronized void setLineThickness(Slayer family, int thickness) throws IOException {
        int value = Math.clamp(thickness, MIN_LINE_THICKNESS, MAX_LINE_THICKNESS);
        if (value != lineThickness(family)) {
            SharedSlayerSettings.set(family, Option.THICKNESS, Integer.toString(value));
        }
    }

    private static void save(Slayer family, Preferences next) throws IOException {
        var data = new Properties();
        next.features().forEach((key, value) -> data.setProperty(key.key, value.toString()));
        data.setProperty(COLOR_KEY, hexColor(next.color()));
        data.setProperty(THICKNESS_KEY, Integer.toString(next.lineThickness()));
        data.setProperty(WHITELIST_KEY, String.join(",", next.whitelistedPlayers().entrySet().stream()
            .map(entry -> entry.getValue() ? entry.getKey() : "-" + entry.getKey()).toList()));
        write(file(family), data);
        profiles.put(family, next);
    }

    static void write(Path target, Properties data) throws IOException {
        Files.createDirectories(FILE.getParent());
        Path temporary = Files.createTempFile(FILE.getParent(), "wolf-slayer-possession-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                data.store(writer, "Wolf Slayer Possession");
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Preferences load(Slayer family) {
        var data = read(file(family));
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

    static Properties read(Path source) {
        var data = new Properties();
        if (Files.isRegularFile(source)) {
            try (var reader = Files.newBufferedReader(source)) {
                data.load(reader);
            } catch (IOException | IllegalArgumentException error) {
                LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not read settings", error);
                data.clear();
            }
        }
        return data;
    }
}
