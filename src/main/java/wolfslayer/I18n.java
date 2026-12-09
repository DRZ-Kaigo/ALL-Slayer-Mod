package wolfslayer;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

final class I18n {
    enum Mode {
        ENGLISH("en_us"),
        FRENCH("fr_fr"),
        MINECRAFT("auto");

        final String key;

        Mode(String key) {
            this.key = key;
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
        .resolve("all-slayer-language.properties");
    private static final Properties ENGLISH = loadBundle("en_us");
    private static final Properties FRENCH = loadBundle("fr_fr");
    private static Mode mode = loadMode();

    private I18n() {}

    static Mode mode() {
        return mode;
    }

    static void setMode(Mode next) throws IOException {
        if (next == mode) return;
        var data = new Properties();
        data.setProperty("language", next.key);
        Settings.write(FILE, data);
        mode = next;
    }

    static boolean usesFrench(Mode mode, String gameLanguage) {
        return mode == Mode.FRENCH || (mode == Mode.MINECRAFT && gameLanguage != null
            && gameLanguage.toLowerCase(Locale.ROOT).startsWith("fr_"));
    }

    static String t(String key, Object... args) {
        String gameLanguage = null;
        if (mode == Mode.MINECRAFT) {
            Minecraft client = Minecraft.getInstance();
            if (client != null && client.getLanguageManager() != null) {
                gameLanguage = client.getLanguageManager().getSelected();
            }
        }
        return translate(usesFrench(mode, gameLanguage), key, args);
    }

    static String translate(boolean french, String key, Object... args) {
        Properties language = french ? FRENCH : ENGLISH;
        String value = language.getProperty(key, ENGLISH.getProperty(key, key));
        return args.length == 0 ? value : value.formatted(args);
    }

    private static Mode loadMode() {
        String selected = Settings.read(FILE).getProperty("language", Mode.ENGLISH.key);
        for (Mode value : Mode.values()) {
            if (value.key.equals(selected)) return value;
        }
        return Mode.ENGLISH;
    }

    private static Properties loadBundle(String locale) {
        var data = new Properties();
        String path = "/assets/wolf_slayer_possession/i18n/" + locale + ".properties";
        try (var stream = I18n.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing " + path);
            data.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException ex) {
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not load {}", path, ex);
        }
        return data;
    }
}
