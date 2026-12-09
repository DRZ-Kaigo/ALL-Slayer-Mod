package wolfslayer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import wolfslayer.Settings.Feature;

public final class SlayerTracker {
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final String AMOUNT = "[0-9]+(?:[.,][0-9]+)*[kKmMbBtT]?";
    private static final Pattern HEALTH = Pattern.compile(
        "(" + AMOUNT + ")(?:\\s*/\\s*" + AMOUNT + ")?\\s*[❤♥]");
    private static final EnumMap<Slayer, UUID> attacked = new EnumMap<>(Slayer.class);
    private static ClientLevel world;
    private static boolean hypixel;
    private static int tick;
    private static Vec3 pendingHit;
    private static Target target;
    private static Slayer recentPersonalFamily;
    private static long personalFamilyUntil;

    private record Label(BossOwnership.Boss boss, Slayer family, String text) {}
    private record Target(Label label, String name, boolean personal) {}
    record Health(Slayer family, String value) {}

    private SlayerTracker() {}

    static void settingsChanged(Slayer family) {
        attacked.remove(family);
        if (target != null && target.label().family() == family) target = null;
    }

    static void rosterChanged() {
        attacked.clear();
        pendingHit = null;
        target = null;
    }

    private static void changeWorld(Minecraft client) {
        world = client.level;
        var server = client.getCurrentServer();
        String host = server == null ? "" : server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        hypixel = host.equals("hypixel.net") || host.endsWith(".hypixel.net");
        tick = 0;
        recentPersonalFamily = null;
        rosterChanged();
    }

    public static void onAttack(Entity entity) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != world) changeWorld(client);
        if (hypixel) pendingHit = entity.position();
    }

    public static void update(Minecraft client) {
        if (client.level != world) changeWorld(client);
        if (!hypixel || world == null || client.player == null || !client.player.isAlive()) {
            recentPersonalFamily = null;
            if (target != null || pendingHit != null || !attacked.isEmpty()) rosterChanged();
            return;
        }
        if (++tick % 5 != 0 && pendingHit == null) return;

        var labels = new ArrayList<Label>();
        var tags = new ArrayList<BossOwnership.Tag>();
        Vec3 eye = client.player.getEyePosition();
        Vec3 player = client.player.position();
        for (Entity entity : world.entitiesForRendering()) {
            Vec3 position = entity.position();
            if (position.distanceToSqr(player) > 1024) continue;
            Component display = entity instanceof TextDisplay text ? ((TextAccessor) text).wolfSlayerText()
                : entity.getCustomName();
            if (display == null) continue;
            String text = FORMATTING.matcher(display.getString()).replaceAll("");
            Slayer family = Slayer.fromLabel(text);
            String owner = BossOwnership.playerName(text);
            if (family == null && owner == null) continue;
            var ray = new ClipContext(eye, position, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player);
            if (world.clip(ray).getType() != HitResult.Type.MISS) continue;
            if (family != null) {
                labels.add(new Label(new BossOwnership.Boss(entity.getUUID(), position, owner), family, text));
            } else {
                tags.add(new BossOwnership.Tag(owner, position));
            }
        }
        var bosses = labels.stream().map(Label::boss).toList();
        String account = client.getUser().getName();
        Target best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        Vec3 hit = pendingHit;
        pendingHit = null;
        var personalFamilies = EnumSet.noneOf(Slayer.class);
        for (Label label : labels) {
            Slayer family = label.family();
            String name = family.bossName(label.text());
            String owner = BossOwnership.resolve(label.boss(), bosses, tags);
            boolean personal = account.equalsIgnoreCase(owner);
            if (personal) personalFamilies.add(family);
            if ("Packmaster Soul".equals(name) || !Settings.enabled(family, Feature.TRACKING)) continue;
            if (!personal) {
                if (!Settings.isWhitelisted(family, owner)) continue;
                UUID id = label.boss().id();
                if (hit != null && BossOwnership.matchesBossBody(hit, label.boss().position(), bosses.stream()
                        .filter(other -> !other.id().equals(id)).map(BossOwnership.Boss::position).toList())) {
                    attacked.put(family, id);
                }
                if (!id.equals(attacked.get(family))) continue;
            }
            double distance = player.distanceToSqr(label.boss().position());
            if (best == null || (personal && !best.personal())
                    || (personal == best.personal() && distance < bestDistance)) {
                best = new Target(label, name, personal);
                bestDistance = distance;
            }
        }
        if (!personalFamilies.isEmpty()) {
            recentPersonalFamily = personalFamilies.size() == 1 ? personalFamilies.iterator().next() : null;
            personalFamilyUntil = System.nanoTime() + 6_000_000_000L;
        }
        target = best;
    }

    static Slayer recentPersonalSlayer(ClientLevel level) {
        return level == world && System.nanoTime() - personalFamilyUntil < 0 ? recentPersonalFamily : null;
    }

    public static boolean draw(GuiGraphicsExtractor graphics, Minecraft client) {
        Target active = target;
        if (!usesGeneralTarget(active)) return false;
        Slayer family = active.label().family();
        int color = Settings.highlightColor(family);
        if (Settings.enabled(family, Feature.DIRECTION)) {
            BossDirection.draw(graphics, client, active.label().boss().position(), color, Settings.lineThickness(family));
        }
        if (Settings.enabled(family, Feature.HUD)) {
            String text = active.name();
            if (Settings.enabled(family, Feature.MECHANICS)) text += " · " + mechanics(family, active.name());
            HealthOverlay.drawStatus(graphics, client, text, color);
        }
        return true;
    }

    static Health activeHealth() {
        Target active = target;
        return usesGeneralTarget(active)
            ? new Health(active.label().family(), healthText(active.label().text()))
            : new Health(Slayer.WOLF, Tracker.bossHealth());
    }

    private static boolean usesGeneralTarget(Target active) {
        return active != null && Settings.enabled(active.label().family(), Feature.TRACKING)
            && !Tracker.hasPersonalBoss() && (active.personal() || !Tracker.hasVisibleBoss());
    }

    static String healthText(String text) {
        var health = HEALTH.matcher(text);
        return health.find() ? health.group(1) : "";
    }

    private static String mechanics(Slayer family, String name) {
        return switch (family) {
            case ZOMBIE -> name.equals("Atoned Horror") ? I18n.t("hint.tnt") : I18n.t("hint.keep_moving");
            case SPIDER -> name.equals("Conjoined Brood") ? I18n.t("hint.fusion") : I18n.t("hint.webs");
            case WOLF -> I18n.t("hint.pups");
            case ENDERMAN -> I18n.t("hint.beacon");
            case BLAZE -> I18n.t("hint.dagger");
            case VAMPIRE -> I18n.t("hint.twinclaws");
        };
    }
}
