package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

final class MenuStyle {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
        .resolve("all-slayer-menu.properties");
    private static boolean classic = "classic".equals(Settings.read(FILE).getProperty("style"));

    private MenuStyle() {}

    static boolean isClassic() { return classic; }

    static void setClassic(boolean value) throws IOException {
        if (value == classic) return;
        var data = new Properties();
        data.setProperty("style", value ? "classic" : "modern");
        Settings.write(FILE, data);
        classic = value;
    }
}
