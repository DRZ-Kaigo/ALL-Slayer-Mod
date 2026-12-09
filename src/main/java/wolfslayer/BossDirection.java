package wolfslayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

public final class BossDirection {
    private static final int EDGE_MARGIN = 15;

    private record End(double x, double y, boolean behind) {}

    private BossDirection() {}

    public static void draw(GuiGraphicsExtractor graphics, Minecraft client, Vec3 boss, int color) {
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
        var pose = graphics.pose().pushMatrix();
        try {
            pose.translate(width / 2f, height / 2f).rotate(angle);
            graphics.fill(5, -2, lineEnd, 2, 0xD0000000);
            graphics.fill(6, -1, lineEnd, 1, color);
            pose.translate(lineEnd, 0).rotate(0.55f);
            graphics.fill(-8, -1, 0, 1, color);
            pose.rotate(-1.10f);
            graphics.fill(-8, -1, 0, 1, color);
        } finally {
            pose.popMatrix();
        }

        if (end.behind()) {
            String label = "Derrière toi";
            int half = client.font.width(label) / 2 + 2;
            int x = Math.clamp((int) Math.round(width / 2.0 + end.x()), half, width - half);
            int y = Math.clamp((int) Math.round(height / 2.0 + end.y()) - 11, 3, height - 12);
            graphics.centeredText(client.font, label, x, y, 0xFFFFFFFF);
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
            return bound <= 1 ? new End(x, y, false) : new End(x / bound, y / bound, false);
        }

        if (!Double.isFinite(right) || !Double.isFinite(down)) return null;
        if (behind && Math.hypot(right, down) <= Math.abs(depth) * 0.02) {
            return new End(0, maxY, true);
        }
        double bound = Math.max(Math.abs(right) / maxX, Math.abs(down) / maxY);
        if (bound < 1e-6) return null;
        return new End(right / bound, down / bound, behind);
    }
}
