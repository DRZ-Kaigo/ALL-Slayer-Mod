package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import wolfslayer.OverlayPositionScreen.Point;

final class DaggerOverlay {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("all-slayer-dagger-overlay.properties");
    private static Point placement = load(Settings.read(FILE));

    private DaggerOverlay() {}

    static Point placement() {
        return placement;
    }

    static Point load(Properties data) {
        return new Point(DropAlerts.number(data, "x", 0.5f, 0, 1),
            DropAlerts.number(data, "y", 0.36f, 0, 1),
            DropAlerts.number(data, "scale", 1.8f, OverlayPositionScreen.MIN_SCALE, OverlayPositionScreen.MAX_SCALE));
    }

    static void save(Point next) throws IOException {
        if (placement.equals(next)) return;
        var data = new Properties();
        data.setProperty("x", Float.toString(next.x()));
        data.setProperty("y", Float.toString(next.y()));
        data.setProperty("scale", Float.toString(next.scale()));
        Settings.write(FILE, data);
        placement = next;
    }

    static void preview(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, float scale, int width, int height) {
        drawPanel(graphics, client, I18n.t("combat.hellion") + " · " + I18n.t("combat.dagger_click", "Auric"),
            x, y, scale, width, height, 0xFFFFB85A);
    }

    static void draw(GuiGraphicsExtractor graphics, Minecraft client, String message) {
        Point current = placement;
        drawPanel(graphics, client, message, current.x(), current.y(), current.scale(),
            graphics.guiWidth(), graphics.guiHeight(), 0xFFFFB85A);
    }

    static void drawPanel(GuiGraphicsExtractor graphics, Minecraft client, String message, float x, float y,
            float scale, int width, int height, int accent) {
        if (message.isEmpty() || width < 40 || height < 30) return;
        var font = client.font;
        int maxLineWidth = Math.max(12, (int) ((width - 8) / scale) - 12);
        var lines = font.split(Component.literal(message).withStyle(ChatFormatting.BOLD), maxLineWidth);
        int panelWidth = lines.stream().mapToInt(font::width).max().orElse(0) + 12;
        int panelHeight = lines.size() * font.lineHeight + 8;
        scale = Math.min(scale, Math.min((width - 4f) / panelWidth, (height - 4f) / panelHeight));
        float left = Math.clamp(x * width - panelWidth * scale / 2, 1, width - panelWidth * scale - 1);
        float top = Math.clamp(y * height - panelHeight * scale / 2, 1, height - panelHeight * scale - 1);
        var pose = graphics.pose().pushMatrix();
        try {
            pose.translate(left, top).scale(scale, scale);
            graphics.fill(0, 0, panelWidth, panelHeight, 0xEE151014);
            graphics.outline(0, 0, panelWidth, panelHeight, accent);
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i);
                graphics.text(font, line, (panelWidth - font.width(line)) / 2, 4 + i * font.lineHeight, 0xFFFFE6B0, true);
            }
        } finally {
            pose.popMatrix();
        }
    }
}
