package wolfslayer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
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
    private static final String AMOUNT = "[0-9]+(?:[.,][0-9]+)*[kKmMbBtT]?";
    private static final Pattern HEALTH = Pattern.compile(
        "(" + AMOUNT + ")(?:\\s*/\\s*" + AMOUNT + ")?\\s*[❤♥]");
    private static final Pattern BOSS_SPAWN = Pattern.compile(
        "^SLAYER BOSS! The (?:(Voidgloom Seraph|Inferno Demonlord|(?:Tarantula|Primordial) Broodfather)"
        + " (V|IV|III|II|I)|(Atoned Horror)(?: V)?) spawned!$");
    private static final Pattern SHOWN_TIER = Pattern.compile(
        "\\b(?:Voidgloom Seraph|Inferno Demonlord|(?:Tarantula|Primordial) Broodfather)\\s+(V|IV|III|II|I)\\b");
    private static final EnumMap<Slayer, UUID> attacked = new EnumMap<>(Slayer.class);
    private static ClientLevel world;
    private static boolean hypixel;
    private static int tick;
    private static Vec3 pendingHit;
    private static Target target;
    private static Slayer recentPersonalFamily;
    private static long personalFamilyUntil;
    private static long announcedUntil;
    private static String announcedTier;
    private static Slayer announcedFamily;
    private static UUID announcedBossId;
    private static UUID announcedFightId;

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
        CombatMechanics.reset();
    }

    private static void changeWorld(Minecraft client) {
        world = client.level;
        var server = client.getCurrentServer();
        String host = server == null ? "" : server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        hypixel = host.equals("hypixel.net") || host.endsWith(".hypixel.net");
        tick = 0;
        recentPersonalFamily = null;
        clearAnnouncement();
        rosterChanged();
    }

    private static void clearAnnouncement() {
        announcedUntil = 0;
        announcedTier = null;
        announcedFamily = null;
        announcedBossId = null;
        announcedFightId = null;
        CombatMechanics.clearBlazePrompt();
    }

    public static void onSystemChat(Minecraft client, String message) {
        if (client.level != world) changeWorld(client);
        if (!hypixel || world == null) return;
        String text = CombatMechanics.clean(message);
        var spawn = BOSS_SPAWN.matcher(text);
        if (spawn.matches()) {
            clearAnnouncement();
            announcedFamily = spawn.group(3) != null ? Slayer.ZOMBIE : Slayer.fromLabel(spawn.group(1));
            announcedFightId = UUID.randomUUID();
            announcedTier = announcedFamily == Slayer.ZOMBIE ? "V" : spawn.group(2);
            announcedUntil = System.nanoTime() + 300_000_000_000L;
            CombatMechanics.reset();
        } else if (text.startsWith("SLAYER QUEST COMPLETE") || text.startsWith("SLAYER QUEST FAILED")
                || text.equals("Your Slayer Quest has been cancelled!")
                || text.contains("You were killed by Inferno Demonlord") || text.contains("You were killed by Voidgloom Seraph")
                || text.contains("You were killed by Atoned Horror")) {
            clearAnnouncement();
            CombatMechanics.reset();
        } else {
            CombatMechanics.onBlazePrompt(client, text,
                announcedFamily == Slayer.BLAZE && System.nanoTime() < announcedUntil);
        }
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
            clearAnnouncement();
            CombatMechanics.reset();
            if (target != null || pendingHit != null || !attacked.isEmpty()) rosterChanged();
            return;
        }
        if (++tick % 5 != 0 && pendingHit == null) return;

        var labels = new ArrayList<Label>();
        var tags = new ArrayList<BossOwnership.Tag>();
        var voidglooms = new ArrayList<BossOwnership.Boss>();
        var observations = new ArrayList<CombatMechanics.Observation>();
        Vec3 eye = client.player.getEyePosition();
        Vec3 player = client.player.position();
        for (Entity entity : world.entitiesForRendering()) {
            Vec3 position = entity.position();
            double distance = position.distanceToSqr(player);
            if (distance > 2304) continue;
            Component display = entity instanceof TextDisplay text ? ((TextAccessor) text).wolfSlayerText()
                : entity.getCustomName();
            String text = display == null ? "" : CombatMechanics.clean(display.getString());
            if (distance <= 1024) observations.add(new CombatMechanics.Observation(entity, text));
            if (text.isEmpty()) continue;
            Slayer family = Slayer.fromLabel(text);
            String owner = BossOwnership.playerName(text);
            if (family == null && owner == null) continue;
            if (family == Slayer.ENDERMAN) voidglooms.add(new BossOwnership.Boss(entity.getUUID(), position, owner));
            if (distance > 1024) continue;
            var ray = new ClipContext(eye, position, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player);
            if (world.clip(ray).getType() != HitResult.Type.MISS
                    && family != Slayer.ENDERMAN
                    && !(announcedFamily != null && (family == announcedFamily || owner != null))) continue;
            if (family != null) {
                labels.add(new Label(new BossOwnership.Boss(entity.getUUID(), position, owner), family, text));
            } else {
                tags.add(new BossOwnership.Tag(owner, position));
            }
        }
        var bosses = labels.stream().map(Label::boss).toList();
        String account = client.getUser().getName();
        if (announcedFamily != null && System.nanoTime() >= announcedUntil) clearAnnouncement();
        Label announced = announcedBoss(labels, bosses, tags, account, player);
        Target best = null;
        Label personalBoss = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        Vec3 hit = pendingHit;
        pendingHit = null;
        var personalFamilies = EnumSet.noneOf(Slayer.class);
        for (Label label : labels) {
            Slayer family = label.family();
            String name = family.bossName(label.text());
            String owner = BossOwnership.resolve(label.boss(), bosses, tags);
            boolean personal = account.equalsIgnoreCase(owner) || label == announced;
            if (personal) {
                if (family == announcedFamily) announcedBossId = label.boss().id();
                personalFamilies.add(family);
                if (personalBoss == null || player.distanceToSqr(label.boss().position())
                        < player.distanceToSqr(personalBoss.boss().position())) personalBoss = label;
            }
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
        if (personalBoss == null && Tracker.hasPersonalBoss()) {
            CombatMechanics.reset();
            return;
        }
        Label combatBoss = personalBoss != null ? personalBoss : best == null ? null : best.label();
        CombatMechanics.Encounter encounter = combatBoss == null ? null : new CombatMechanics.Encounter(
            combatBoss.boss(), combatBoss.family(), combatBoss.family().bossName(combatBoss.text()),
            personalBoss != null, combatBoss.text());
        if (personalBoss == null && announcedFamily == Slayer.ENDERMAN && announcedBossId == null
                && voidglooms.stream().noneMatch(boss -> boss.position().distanceToSqr(player) <= 625)) {
            // The local spawn message still identifies the fight during a temporary loss of the floating name.
            var origin = new BossOwnership.Boss(announcedFightId, player, account);
            encounter = new CombatMechanics.Encounter(origin, Slayer.ENDERMAN, "Voidgloom Seraph", true, "");
        }
        if (personalBoss == null && announcedFamily == Slayer.ZOMBIE && announcedBossId == null
                && labels.stream().noneMatch(label -> isAtonedHorror(label.text())
                    && label.boss().position().distanceToSqr(player) <= 625)) {
            var origin = new BossOwnership.Boss(announcedFightId, player, account);
            encounter = new CombatMechanics.Encounter(origin, Slayer.ZOMBIE, "Atoned Horror", true, "");
        }
        CombatMechanics.scan(client, encounter, bosses, voidglooms, observations);
    }

    private static Label announcedBoss(List<Label> labels, List<BossOwnership.Boss> bosses,
            List<BossOwnership.Tag> tags, String account, Vec3 player) {
        if (announcedFamily == null) return null;
        Label only = null;
        int candidates = 0;
        for (Label label : labels) {
            if (label.family() != announcedFamily || !matchesAnnouncedTier(label.text(), announcedTier)) continue;
            if (announcedFamily == Slayer.ZOMBIE && !isAtonedHorror(label.text())) continue;
            String owner = BossOwnership.resolve(label.boss(), bosses, tags);
            if (owner != null && !account.equalsIgnoreCase(owner)) continue;
            if (label.boss().id().equals(announcedBossId) || account.equalsIgnoreCase(owner)) return label;
            if (label.boss().position().distanceToSqr(player) > 144) continue;
            only = label;
            candidates++;
        }
        // The Inferno Demonlord can reform after the split with a new nameplate entity.
        return (announcedBossId == null || announcedFamily != Slayer.ENDERMAN) && candidates == 1 ? only : null;
    }

    static boolean isAtonedHorror(String text) {
        return "Atoned Horror".equals(Slayer.ZOMBIE.bossName(text));
    }

    static boolean matchesAnnouncedTier(String label, String tier) {
        var shown = SHOWN_TIER.matcher(label);
        return !shown.find() || shown.group(1).equals(tier);
    }

    static Slayer recentPersonalSlayer(ClientLevel level) {
        return level == world && System.nanoTime() - personalFamilyUntil < 0 ? recentPersonalFamily : null;
    }

    public static boolean draw(GuiGraphicsExtractor graphics, Minecraft client) {
        Target active = target;
        if (!usesGeneralTarget(active)) return false;
        Slayer family = active.label().family();
        int color = Settings.highlightColor(family);
        if (Settings.enabled(family, Feature.DIRECTION) && !CombatMechanics.hasGlyphDirection(client)) {
            BossDirection.draw(graphics, client, active.label().boss().position(), color, Settings.lineThickness(family));
        }
        if (Settings.enabled(family, Feature.HUD)) {
            HealthOverlay.drawStatus(graphics, client, active.name(), color);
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

}
