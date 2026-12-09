package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

final class SharedSlayerSettings {
    enum Option {
        HEALTH("health"), COCOON("cocoon"), THICKNESS("line_thickness");

        final String key;

        Option(String key) { this.key = key; }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
        .resolve("all-slayer-shared-settings.properties");
    private static Properties data = Settings.read(FILE);

    private SharedSlayerSettings() {}

    private static String key(Slayer family, Option option) {
        return (family == null ? "general" : family.key()) + "." + option.key;
    }

    private static String value(Slayer family, Option option, String fallback) {
        String base = data.getProperty(key(null, option), fallback);
        return family == null ? base : data.getProperty(key(family, option), base);
    }

    static boolean enabled(Slayer family, Option option, boolean fallback) {
        return Boolean.parseBoolean(value(family, option, Boolean.toString(fallback)));
    }

    static int thickness(Slayer family, int fallback) {
        try {
            return Math.clamp(Integer.parseInt(value(family, Option.THICKNESS, Integer.toString(fallback))),
                Settings.MIN_LINE_THICKNESS, Settings.MAX_LINE_THICKNESS);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    static void set(Slayer family, Option option, String value) throws IOException {
        Properties next = (Properties) data.clone();
        next.setProperty(key(family, option), value);
        save(next);
    }

    static void applyToAll(boolean health, boolean cocoon, int thickness) throws IOException {
        Properties next = (Properties) data.clone();
        for (Slayer family : Slayer.values()) {
            for (Option option : Option.values()) next.remove(key(family, option));
        }
        next.setProperty(key(null, Option.HEALTH), Boolean.toString(health));
        next.setProperty(key(null, Option.COCOON), Boolean.toString(cocoon));
        next.setProperty(key(null, Option.THICKNESS), Integer.toString(thickness));
        save(next);
    }

    private static void save(Properties next) throws IOException {
        Settings.write(FILE, next);
        data = next;
    }
}
