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
    private record Preferences(Position position, Position status, Map<Slayer, Integer> colors) {}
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
            DropAlerts.number(data, "y", 0.22f, 0, 1)), new Position(
                DropAlerts.number(data, "status_x", 0.5f, 0, 1),
                DropAlerts.number(data, "status_y", 0.13f, 0, 1)), colors);
    }

    static float x() { return preferences.position().x(); }
    static float y() { return preferences.position().y(); }
    static float statusX() { return preferences.status().x(); }
    static float statusY() { return preferences.status().y(); }

    static void savePositions(float x, float y, float statusX, float statusY) throws IOException {
        Preferences next = new Preferences(new Position(x, y), new Position(statusX, statusY), preferences.colors());
        if (!preferences.equals(next)) save(next);
    }

    static int color(Slayer family) {
        return preferences.colors().getOrDefault(family, 0xFFFFFFFF);
    }

    static void setColor(Slayer family, int color) throws IOException {
        var colors = new EnumMap<Slayer, Integer>(Slayer.class);
        colors.putAll(preferences.colors());
        colors.put(family, color);
        save(new Preferences(preferences.position(), preferences.status(), colors));
    }

    private static void save(Preferences next) throws IOException {
        var data = new Properties();
        data.setProperty("x", Float.toString(next.position().x()));
        data.setProperty("y", Float.toString(next.position().y()));
        data.setProperty("status_x", Float.toString(next.status().x()));
        data.setProperty("status_y", Float.toString(next.status().y()));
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
        DropAlerts.drawMessage(graphics, client, value + I18n.t("hud.hp"), color(family), 1.5f,
            x, y, width, height);
    }

    public static void drawStatus(GuiGraphicsExtractor graphics, Minecraft client, String text, int color) {
        drawStatus(graphics, client, text, color, statusX(), statusY(), graphics.guiWidth(), graphics.guiHeight());
    }

    static void drawStatus(GuiGraphicsExtractor graphics, Minecraft client, String text, int color,
                           float anchorX, float anchorY, int width, int height) {
        if (width < 16 || height < 16) return;
        String label = client.font.plainSubstrByWidth(text, width - 12);
        int textWidth = client.font.width(label);
        int x = Math.clamp(Math.round(anchorX * width) - textWidth / 2, 4, width - textWidth - 4);
        int y = Math.clamp(Math.round(anchorY * height), 8, height - 8);
        graphics.fill(x - 4, y - 7, x + textWidth + 4, y + 8, 0xC0181820);
        graphics.text(client.font, label, x, y - 4, color, true);
    }
}
