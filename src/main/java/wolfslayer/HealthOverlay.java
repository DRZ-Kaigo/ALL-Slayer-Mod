package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import wolfslayer.Settings.Feature;

public final class HealthOverlay {
    private record Position(float x, float y) {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("all-slayer-health-overlay.properties");
    private static Position position = load();

    private HealthOverlay() {}

    private static Position load() {
        Properties data = Settings.read(FILE);
        return new Position(DropAlerts.number(data, "x", 0.5f, 0, 1),
            DropAlerts.number(data, "y", 0.22f, 0, 1));
    }

    static float x() { return position.x(); }
    static float y() { return position.y(); }

    static void save(float x, float y) throws IOException {
        var data = new Properties();
        data.setProperty("x", Float.toString(x));
        data.setProperty("y", Float.toString(y));
        Settings.write(FILE, data);
        position = new Position(x, y);
    }

    public static void draw(GuiGraphicsExtractor graphics, Minecraft client) {
        var current = SlayerTracker.activeHealth();
        if (!current.value().isEmpty() && Settings.enabled(current.family(), Feature.HEALTH)) {
            drawHealth(graphics, client, current.family(), current.value(), x(), y(),
                graphics.guiWidth(), graphics.guiHeight());
        }
    }

    static void drawHealth(GuiGraphicsExtractor graphics, Minecraft client, Slayer family, String value,
                           float x, float y, int width, int height) {
        DropAlerts.drawMessage(graphics, client, value + " PV", Settings.highlightColor(family), 1.5f,
            x, y, width, height);
    }
}
