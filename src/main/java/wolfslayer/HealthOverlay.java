package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import wolfslayer.Settings.Feature;

public final class HealthOverlay {
    private record Position(float x, float y) {}
    private record Preferences(Position position, Map<Slayer, Integer> colors) {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("all-slayer-health-overlay.properties");
    private static Preferences preferences = load();

    private HealthOverlay() {}

    private static Preferences load() {
        Properties data = Settings.read(FILE);
        var colors = new EnumMap<Slayer, Integer>(Slayer.class);
        for (Slayer family : Slayer.values()) {
            int color = Settings.parseColor(data.getProperty("color." + family.key(), ""));
            if (color != 0) colors.put(family, color);
        }
        return new Preferences(new Position(DropAlerts.number(data, "x", 0.5f, 0, 1),
            DropAlerts.number(data, "y", 0.22f, 0, 1)), colors);
    }

    static float x() { return preferences.position().x(); }
    static float y() { return preferences.position().y(); }

    static void save(float x, float y) throws IOException {
        save(new Preferences(new Position(x, y), preferences.colors()));
    }

    static int color(Slayer family) {
        return preferences.colors().getOrDefault(family, 0xFFFFFFFF);
    }

    static void setColor(Slayer family, int color) throws IOException {
        var colors = new EnumMap<Slayer, Integer>(Slayer.class);
        colors.putAll(preferences.colors());
        colors.put(family, color);
        save(new Preferences(preferences.position(), colors));
    }

    private static void save(Preferences next) throws IOException {
        var data = new Properties();
        data.setProperty("x", Float.toString(next.position().x()));
        data.setProperty("y", Float.toString(next.position().y()));
        next.colors().forEach((family, color) -> data.setProperty("color." + family.key(), Settings.hexColor(color)));
        Settings.write(FILE, data);
        preferences = next;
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
        DropAlerts.drawMessage(graphics, client, value + " PV", color(family), 1.5f,
            x, y, width, height);
    }
}
