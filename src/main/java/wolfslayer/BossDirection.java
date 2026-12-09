package wolfslayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

public final class BossDirection {
    private static final int EDGE_MARGIN = 15;

    private record End(double x, double y) {}

    private BossDirection() {}

    public static void draw(GuiGraphicsExtractor graphics, Minecraft client, Vec3 boss, int color) {
        draw(graphics, client, boss, color, Settings.lineThickness());
    }

    static void draw(GuiGraphicsExtractor graphics, Minecraft client, Vec3 boss, int color, int thickness) {
        var camera = client.gameRenderer.mainCamera();
        Vec3 direction = boss.subtract(camera.position());
        double depth = direction.dot(new Vec3(camera.forwardVector()));
        if (direction.lengthSqr() < 0.01) return;

        double right = -direction.dot(new Vec3(camera.leftVector()));
        double down = -direction.dot(new Vec3(camera.upVector()));
        Vec3 projected = depth > 0.05 ? client.gameRenderer.projectPointToScreen(boss) : null;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        End end = endpoint(width, height, depth, right, down, projected);
        if (end == null) return;

        double length = Math.hypot(end.x(), end.y());
        if (length < 9) return;
        float angle = (float) Math.atan2(end.y(), end.x());
        int lineEnd = (int) Math.round(length);
        int top = -(thickness / 2);
        int bottom = top + thickness;
        var pose = graphics.pose().pushMatrix();
        try {
            pose.translate(width / 2f, height / 2f).rotate(angle);
            graphics.fill(5, top - 1, lineEnd, bottom + 1, 0xD0000000);
            graphics.fill(6, top, lineEnd, bottom, color);
        } finally {
            pose.popMatrix();
        }
    }

    private static End endpoint(int width, int height, double depth, double right, double down, Vec3 projected) {
        double maxX = width / 2.0 - EDGE_MARGIN;
        double maxY = height / 2.0 - EDGE_MARGIN;
        if (maxX <= 0 || maxY <= 0) return null;

        boolean behind = depth < 0;
        if (projected != null && Double.isFinite(projected.x) && Double.isFinite(projected.y)) {
            double x = projected.x * (width / 2.0);
            double y = -projected.y * (height / 2.0);
            double bound = Math.max(Math.abs(x) / maxX, Math.abs(y) / maxY);
            return bound <= 1 ? new End(x, y) : new End(x / bound, y / bound);
        }

        if (!Double.isFinite(right) || !Double.isFinite(down)) return null;
        if (behind && Math.hypot(right, down) <= Math.abs(depth) * 0.02) {
            return new End(0, maxY);
        }
        double bound = Math.max(Math.abs(right) / maxX, Math.abs(down) / maxY);
        if (bound < 1e-6) return null;
        return new End(right / bound, down / bound);
    }
}
