package wolfslayer;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.world.phys.Vec3;

final class BossOwnership {
    private static final Pattern SLAYER_TAG = Pattern.compile("(?i)\\b([a-z0-9_]{1,16})['’]s?\\s+SLAYER\\s+BOSS\\b");
    private static final Pattern LEGACY_TAG = Pattern.compile("(?i)\\bSpawned by:\\s*(?:\\[[^\\]]+\\]\\s*)?([a-z0-9_]{1,16})\\b");

    private BossOwnership() {
    }

    static String playerName(String s) {
        Matcher matcher = SLAYER_TAG.matcher(s);
        if (matcher.find()) {
            return matcher.group(1);
        }

        Matcher matcher1 = LEGACY_TAG.matcher(s);
        return matcher1.find() ? matcher1.group(1) : null;
    }

    static String resolve(BossOwnership.Boss bossownership$boss, List<BossOwnership.Boss> list, List<BossOwnership.Tag> list1) {
        if (bossownership$boss.inlineOwner() != null) {
            return bossownership$boss.inlineOwner();
        }

        BossOwnership.Tag bossownership$tag = null;
        double d0 = Double.POSITIVE_INFINITY;
        double d1 = Double.POSITIVE_INFINITY;

        for (BossOwnership.Tag bossownership$tag1 : list1) {
            double d2 = associationCost(bossownership$boss.position(), bossownership$tag1.position());
            if (Double.isFinite(d2)) {
                if (d2 < d0) {
                    if (bossownership$tag != null && !bossownership$tag.player().equalsIgnoreCase(bossownership$tag1.player())) {
                        d1 = d0;
                    }

                    d0 = d2;
                    bossownership$tag = bossownership$tag1;
                } else if (bossownership$tag != null && !bossownership$tag.player().equalsIgnoreCase(bossownership$tag1.player())) {
                    d1 = Math.min(d1, d2);
                }
            }
        }

        if (bossownership$tag != null && !(d1 - d0 < 0.045)) {
            for (BossOwnership.Boss bossownership$boss1 : list) {
                if (!bossownership$boss1.id().equals(bossownership$boss.id())
                    && associationCost(bossownership$boss1.position(), bossownership$tag.position()) < d0 + 0.045) {
                    return null;
                }
            }

            return bossownership$tag.player();
        } else {
            return null;
        }
    }

    static boolean belongsToArea(Vec3 vec3, Vec3 vec31, List<Vec3> list) {
        double d0 = Math.sqrt(horizontalDistanceSquared(vec3, vec31));
        if (!(d0 > 22.0) && !(Math.abs(vec3.y - vec31.y) > 10.0)) {
            for (Vec3 vec32 : list) {
                if (!(Math.abs(vec3.y - vec32.y) > 10.0) && Math.sqrt(horizontalDistanceSquared(vec3, vec32)) <= d0 + 1.5) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static double associationCost(Vec3 vec3, Vec3 vec31) {
        double d0 = horizontalDistanceSquared(vec3, vec31);
        double d1 = Math.abs(vec3.y - vec31.y);
        return !(d0 > 0.42250000000000004) && !(d1 > 1.9) ? d0 * 4.0 + d1 * d1 * 0.12 : Double.POSITIVE_INFINITY;
    }

    static double horizontalDistanceSquared(Vec3 vec3, Vec3 vec31) {
        double d0 = vec3.x - vec31.x;
        double d1 = vec3.z - vec31.z;
        return d0 * d0 + d1 * d1;
    }

    record Boss(UUID id, Vec3 position, String inlineOwner) {
    }

    record Tag(String player, Vec3 position) {
    }
}
