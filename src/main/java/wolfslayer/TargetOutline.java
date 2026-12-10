package wolfslayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

final class TargetOutline {
    private TargetOutline() {}

    static void label(GuiGraphicsExtractor graphics, Minecraft client, Vec3 point, String text, int color) {
        var renderer = client.gameRenderer;
        var camera = renderer.mainCamera();
        if (point.subtract(camera.position()).dot(new Vec3(camera.forwardVector())) < 0.1) return;
        Vec3 screen = renderer.projectPointToScreen(point);
        if (!Double.isFinite(screen.x) || !Double.isFinite(screen.y) || Math.abs(screen.x) > 1 || Math.abs(screen.y) > 1) return;
        int x = (int) Math.round((1 + screen.x) * graphics.guiWidth() / 2);
        int y = (int) Math.round((1 - screen.y) * graphics.guiHeight() / 2);
        int half = client.font.width(text) / 2;
        graphics.fill(x - half - 2, y - 2, x + half + 3, y + 10, 0xC0000000);
        graphics.centeredText(client.font, text, x, y, color);
    }

    static void draw(GuiGraphicsExtractor graphics, Minecraft client, Vec3 center, double radius, int color) {
        draw(graphics, client, center, radius, color, true);
    }

    static void drawSingle(GuiGraphicsExtractor graphics, Minecraft client, Vec3 center, double radius, int color) {
        draw(graphics, client, center, radius, color, false);
    }

    private static void draw(GuiGraphicsExtractor graphics, Minecraft client, Vec3 center, double radius, int color,
            boolean shadow) {
        var renderer = client.gameRenderer;
        var camera = renderer.mainCamera();
        Vec3 eye = camera.position();
        Vec3 forward = new Vec3(camera.forwardVector());
        double halfWidth = graphics.guiWidth() / 2.0;
        double halfHeight = graphics.guiHeight() / 2.0;
        double left = Double.POSITIVE_INFINITY;
        double top = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        double bottom = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 point = center.add((corner & 1) == 0 ? -radius : radius,
                (corner & 2) == 0 ? -radius : radius, (corner & 4) == 0 ? -radius : radius);
            if (point.subtract(eye).dot(forward) < 0.1) return;
            Vec3 screen = renderer.projectPointToScreen(point);
            if (!Double.isFinite(screen.x) || !Double.isFinite(screen.y)) return;
            double x = (1 + screen.x) * halfWidth;
            double y = (1 - screen.y) * halfHeight;
            left = Math.min(left, x);
            top = Math.min(top, y);
            right = Math.max(right, x);
            bottom = Math.max(bottom, y);
        }
        if (right < 0 || bottom < 0 || left >= graphics.guiWidth() || top >= graphics.guiHeight()) return;
        int x = (int) Math.max(-2, Math.floor(left) - 2);
        int y = (int) Math.max(-2, Math.floor(top) - 2);
        int width = (int) Math.min(graphics.guiWidth() + 2, Math.ceil(right) + 2) - x;
        int height = (int) Math.min(graphics.guiHeight() + 2, Math.ceil(bottom) + 2) - y;
        if (shadow) graphics.outline(x - 1, y - 1, width + 2, height + 2, 0xD0000000);
        graphics.outline(x, y, width, height, color);
    }
}
