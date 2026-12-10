package wolfslayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;

final class GroundRing {
    private static final int SEGMENTS = 48;
    private static final double NEAR = 0.15;

    private GroundRing() {}

    static void draw(GuiGraphicsExtractor graphics, Minecraft client, Vec3 center, double radius, int color) {
        GameRenderer renderer = client.gameRenderer;
        var camera = renderer.mainCamera();
        Vec3 eye = camera.position();
        Vec3 forward = new Vec3(camera.forwardVector());
        Vec3 previous = center.add(radius, 0, 0);
        for (int i = 1; i <= SEGMENTS; i++) {
            double angle = 2 * Math.PI * i / SEGMENTS;
            Vec3 point = center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            segment(graphics, renderer, eye, forward, previous, point, color);
            previous = point;
        }
    }

    private static void segment(GuiGraphicsExtractor graphics, GameRenderer renderer, Vec3 eye, Vec3 forward,
            Vec3 from, Vec3 to, int color) {
        double fromDepth = from.subtract(eye).dot(forward);
        double toDepth = to.subtract(eye).dot(forward);
        if (fromDepth < NEAR && toDepth < NEAR) return;
        if (fromDepth < NEAR) from = from.lerp(to, (NEAR - fromDepth) / (toDepth - fromDepth));
        if (toDepth < NEAR) to = to.lerp(from, (NEAR - toDepth) / (fromDepth - toDepth));
        Vec3 a = renderer.projectPointToScreen(from);
        Vec3 b = renderer.projectPointToScreen(to);
        if (!finite(a) || !finite(b)
                || Math.min(a.x, b.x) > 1 || Math.max(a.x, b.x) < -1
                || Math.min(a.y, b.y) > 1 || Math.max(a.y, b.y) < -1) return;

        float x = (float) ((a.x + 1) * graphics.guiWidth() / 2);
        float y = (float) ((1 - a.y) * graphics.guiHeight() / 2);
        double dx = (b.x - a.x) * graphics.guiWidth() / 2;
        double dy = (a.y - b.y) * graphics.guiHeight() / 2;
        int length = (int) Math.ceil(Math.hypot(dx, dy));
        if (length == 0) return;
        var pose = graphics.pose().pushMatrix();
        try {
            pose.translate(x, y).rotate((float) Math.atan2(dy, dx));
            graphics.fill(0, -2, length, 2, 0xD0000000);
            graphics.fill(0, -1, length, 1, color);
        } finally {
            pose.popMatrix();
        }
    }

    private static boolean finite(Vec3 point) {
        return Double.isFinite(point.x) && Double.isFinite(point.y);
    }
}
