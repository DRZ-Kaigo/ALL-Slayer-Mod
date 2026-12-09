package wolfslayer;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.world.phys.Vec3;

final class BossOwnership {
    private static final Pattern SLAYER_TAG = Pattern.compile(
        "(?i)\\b([a-z0-9_]{1,16})['’]s?\\s+SLAYER\\s+BOSS\\b");
    private static final Pattern LEGACY_TAG = Pattern.compile(
        "(?i)\\bSpawned by:\\s*(?:\\[[^\\]]+\\]\\s*)?([a-z0-9_]{1,16})\\b");

    record Tag(String player, Vec3 position) {}
    record Boss(UUID id, Vec3 position, String inlineOwner) {}

    private BossOwnership() {}

    static String playerName(String label) {
        var current = SLAYER_TAG.matcher(label);
        if (current.find()) return current.group(1);
        var legacy = LEGACY_TAG.matcher(label);
        return legacy.find() ? legacy.group(1) : null;
    }

    static String resolve(Boss boss, List<Boss> bosses, List<Tag> tags) {
        if (boss.inlineOwner() != null) return boss.inlineOwner();

        Tag nearest = null;
        double best = Double.POSITIVE_INFINITY;
        double differentOwner = Double.POSITIVE_INFINITY;
        for (Tag tag : tags) {
            double cost = associationCost(boss.position(), tag.position());
            if (!Double.isFinite(cost)) continue;
            if (cost < best) {
                if (nearest != null && !nearest.player().equalsIgnoreCase(tag.player())) {
                    differentOwner = best;
                }
                best = cost;
                nearest = tag;
            } else if (nearest != null && !nearest.player().equalsIgnoreCase(tag.player())) {
                differentOwner = Math.min(differentOwner, cost);
            }
        }
        if (nearest == null || differentOwner - best < 0.045) return null;

        for (Boss other : bosses) {
            if (other.id().equals(boss.id())) continue;
            if (associationCost(other.position(), nearest.position()) < best + 0.045) return null;
        }
        return nearest.player();
    }

    static boolean belongsToArea(Vec3 position, Vec3 ownedBoss, List<Vec3> rivals) {
        double ownDistance = Math.sqrt(horizontalDistanceSquared(position, ownedBoss));
        if (ownDistance > 22 || Math.abs(position.y - ownedBoss.y) > 10) return false;
        for (Vec3 rival : rivals) {
            if (Math.abs(position.y - rival.y) > 10) continue;
            if (Math.sqrt(horizontalDistanceSquared(position, rival)) <= ownDistance + 1.5) return false;
        }
        return true;
    }

    static boolean matchesBossBody(Vec3 body, Vec3 bossLabel, List<Vec3> competingLabels) {
        double distance = horizontalDistanceSquared(body, bossLabel);
        double height = bossLabel.y - body.y;
        if (distance > 0.81 || height < -0.5 || height > 3.8) return false;

        for (Vec3 label : competingLabels) {
            double gap = label.y - body.y;
            if (gap >= -0.5 && gap <= 3.8 && horizontalDistanceSquared(body, label) <= distance + 0.09) {
                return false;
            }
        }
        return true;
    }

    private static double associationCost(Vec3 boss, Vec3 tag) {
        double horizontal = horizontalDistanceSquared(boss, tag);
        double vertical = Math.abs(boss.y - tag.y);
        if (horizontal > 0.65 * 0.65 || vertical > 1.9) return Double.POSITIVE_INFINITY;
        return horizontal * 4 + vertical * vertical * 0.12;
    }

    static double horizontalDistanceSquared(Vec3 first, Vec3 second) {
        double x = first.x - second.x;
        double z = first.z - second.z;
        return x * x + z * z;
    }
}
