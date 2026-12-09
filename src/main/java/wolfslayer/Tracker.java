package wolfslayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static wolfslayer.BossOwnership.horizontalDistanceSquared;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wolfslayer.Settings.Feature;

public final class Tracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("WolfSlayerPossession");
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final Pattern BOSS_HP = Pattern.compile(
        "(?i)([0-9]+(?:[.,][0-9]+)?)\\s*M\\s*[❤♥]");
    private static final String BOSS = "Packmaster Soul";
    private static final String[] BREEDS = {"Explosive", "Ranger", "Warrior", "Howling"};
    private record Label(UUID id, String text, String breed, Vec3 position, Wolf wolf) {}
    private record BossMarker(Wolf wolf, Vec3 labelPosition) {}
    private record NearbyBoss(Vec3 position, int seenTick) {}
    private record Pup(Label label, Vec3 position, Wolf wolf) {}
    private record Snapshot(Label boss, boolean bossVisible, Wolf bossBody, Map<String, Pup> pups,
                            List<AbstractArrow> arrows, int visibleWolves,
                            int nearbyBosses, int ownerTags, List<String> labels) {}
    private record Evidence(String breed, UUID pupId, String reason, int tick) {}

    private static ClientLevel world;
    private static int tick;
    private static int fightStarted = -1;
    private static int lastEntityTick;
    private static int retryAfter;
    private static int loadingHintUntil;
    private static boolean hypixel;
    private static boolean announced;
    private static String account = "";
    private static Label lastOwnedBoss;
    private static int lastOwnedBossTick;
    private static final Map<UUID, NearbyBoss> rivals = new HashMap<>();
    private static final Map<String, UUID> trackedPups = new HashMap<>();
    private static final Map<UUID, Vec3> positions = new HashMap<>();
    private static final Set<UUID> arrows = new HashSet<>();
    private static int lastShot = -100;
    private static UUID lastRanger;
    private static Evidence evidence;
    private static String lastDiagnostics = "";
    private static volatile String hudText = "";
    private static volatile Wolf highlightedWolf;
    private static volatile BossMarker bossMarker;
    private static Wolf attackedWolf;
    private static UUID attackedBoss;

    private Tracker() {}

    static void whitelistChanged() {
        attackedWolf = null;
        attackedBoss = null;
        stopFight();
        retryAfter = tick;
    }

    public static void onWolfAttack(Wolf wolf) {
        Minecraft client = Minecraft.getInstance();
        if (world != client.level) changeWorld(client);
        if (hypixel && Settings.enabled(Feature.TRACKING)) {
            attackedWolf = wolf;
            retryAfter = tick;
        }
    }

    public static String hudText() {
        if (!Settings.enabled(Feature.TRACKING) || !Settings.enabled(Feature.HUD)) return "";
        if (lastOwnedBoss == null) return hudText;
        String text = Settings.enabled(Feature.MECHANICS) ? hudText : BOSS;
        String health = Settings.enabled(Feature.HEALTH) ? SlayerTracker.healthText(lastOwnedBoss.text()) : "";
        return health.isEmpty() ? text : text + " · " + health + " PV";
    }

    public static int highlightColor(Wolf wolf) {
        if (!Settings.enabled(Feature.TRACKING) || !Settings.enabled(Feature.HIGHLIGHT)) return 0;
        if (wolf == null || highlightedWolf != wolf || !wolf.isAlive() || wolf.isInvisible()) return 0;
        return Settings.highlightColor();
    }

    public static Vec3 bossDirectionPosition(float partialTick) {
        if (!Settings.enabled(Feature.TRACKING) || !Settings.enabled(Feature.DIRECTION)) return null;
        BossMarker marker = bossMarker;
        if (marker == null) return null;
        Wolf wolf = marker.wolf();
        if (wolf == null) return marker.labelPosition();
        if (!wolf.isAlive() || wolf.isInvisible()) return null;
        return wolf.getPosition(partialTick).add(0, wolf.getBbHeight() * 0.6, 0);
    }

    public static int directionColor() {
        return Settings.highlightColor();
    }

    static boolean hasVisibleBoss() {
        return bossMarker != null && Settings.enabled(Feature.TRACKING);
    }

    static boolean hasPersonalBoss() {
        return hasVisibleBoss() && lastOwnedBoss != null && !lastOwnedBoss.id().equals(attackedBoss);
    }

    static void settingsChanged(Feature feature) {
        switch (feature) {
            case TRACKING -> whitelistChanged();
            case NAME, GHOST, TELEPORT, VOLLEY -> {
                evidence = null;
                highlightedWolf = null;
                hudText = "";
                lastShot = -100;
                positions.clear();
            }
            case HUD, HIGHLIGHT, DIRECTION, HEALTH, MECHANICS -> { }
        }
    }

    public static void message(String text) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || !client.isSameThread() || !Settings.enabled(Feature.TRACKING)) return;
        if (world != client.level) changeWorld(client);
        if (world == null) return;
        String cleaned = clean(text);
        if (cleaned.contains("SLAYER BOSS!") && cleaned.contains(BOSS)) {
            startFight(true);
        } else if (fightStarted >= 0 && (cleaned.contains("SLAYER QUEST COMPLETE")
                || cleaned.contains("SLAYER QUEST FAILED") || cleaned.contains("SLAYER QUEST CANCELLED"))) {
            stopFight();
        }
    }

    private static void changeWorld(Minecraft client) {
        world = client.level;
        account = client.getUser().getName();
        tick = 0;
        var server = client.getCurrentServer();
        String host = server == null ? "" : server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        hypixel = host.equals("hypixel.net") || host.endsWith(".hypixel.net");
        stopFight();
        rivals.clear();
        attackedWolf = null;
        attackedBoss = null;
        retryAfter = 0;
        loadingHintUntil = hypixel && world != null ? 90 : 0;
    }

    private static void startFight(boolean fromChat) {
        stopFight();
        fightStarted = tick;
        lastEntityTick = tick;
        announced = fromChat;
        hudText = "Wolf T5 : combat détecté";
        LOGGER.info("Wolf T5 detected via {}", fromChat ? "slayer chat" : "matching owner tag");
    }

    private static void stopFight() {
        fightStarted = -1;
        announced = false;
        retryAfter = tick + 100;
        evidence = null;
        lastShot = -100;
        lastRanger = null;
        lastDiagnostics = "";
        hudText = "";
        highlightedWolf = null;
        bossMarker = null;
        lastOwnedBoss = null;
        lastOwnedBossTick = 0;
        trackedPups.clear();
        arrows.clear();
        positions.clear();
    }

    public static void update(Minecraft client) {
        if (world != client.level) changeWorld(client);
        if (world == null || client.player == null || !Settings.enabled(Feature.TRACKING)) return;
        if (!client.player.isAlive()) {
            attackedWolf = null;
            attackedBoss = null;
            if (fightStarted >= 0) stopFight();
            return;
        }
        tick++;
        if (fightStarted < 0 && tick <= loadingHintUntil) {
            hudText = "Wolf T5 : mod prêt";
        } else if (fightStarted < 0) {
            hudText = "";
        }
        if (fightStarted >= 0 && tick - fightStarted > 20 * 300) {
            attackedBoss = null;
            stopFight();
            return;
        }
        int interval = fightStarted >= 0 ? 2 : 10;
        if (tick % interval != 0 || (fightStarted < 0 && (!hypixel || tick < retryAfter))) return;

        highlightedWolf = null;
        Snapshot scene = observe(client.player);
        if (fightStarted < 0) {
            if (scene.boss() == null) return;
            startFight(false);
        }
        if (scene.bossVisible()) {
            if (lastOwnedBoss != null && !lastOwnedBoss.id().equals(scene.boss().id())) {
                trackedPups.clear();
                positions.clear();
                arrows.clear();
                lastShot = -100;
                lastRanger = null;
                evidence = null;
            }
            lastOwnedBoss = scene.boss();
            lastOwnedBossTick = tick;
        }
        if (scene.bossVisible() || !scene.pups().isEmpty()) lastEntityTick = tick;
        if (!announced && tick - lastEntityTick > 20 * 12) {
            attackedBoss = null;
            stopFight();
            return;
        }
        bossMarker = scene.bossVisible() ? new BossMarker(scene.bossBody(), scene.boss().position()) : null;
        if ((tick - fightStarted) % 80 < interval) logScene(scene);
        if (scene.boss() == null) {
            hudText = "Wolf T5 : recherche du boss de " + account;
            positions.clear();
            evidence = null;
            return;
        }
        scene.pups().forEach((breed, pup) -> trackedPups.put(breed, pup.label().id()));

        double bossHp = readHp(scene.boss().text());
        if (scene.bossBody() != null || bossHp <= 20) {
            highlightedWolf = scene.bossBody();
            hudText = "Wolf T5 : vise le Packmaster Soul";
            positions.clear();
            arrows.clear();
            lastShot = -100;
            lastRanger = null;
            evidence = null;
            return;
        }

        List<Evidence> candidates = findEvidence(scene, client.player, bossHp);
        if (candidates.stream().map(Evidence::breed).distinct().limit(2).count() > 1) evidence = null;
        else if (!candidates.isEmpty()) evidence = candidates.getFirst();

        if (scene.pups().isEmpty()) {
            evidence = null;
            hudText = "Wolf T5 : ton boss est identifié, loups encore incertains";
        } else if (evidence != null && tick - evidence.tick() <= 30
                && scene.pups().containsKey(evidence.breed())
                && scene.pups().get(evidence.breed()).label().id().equals(evidence.pupId())) {
            highlightedWolf = scene.pups().get(evidence.breed()).wolf();
            hudText = "Possédé probable : " + evidence.breed() + " (" + evidence.reason() + ")";
        } else {
            hudText = "Wolf T5 : ton boss · " + scene.pups().size() + " type(s) de loup repéré(s)";
        }
    }

    private static Snapshot observe(LocalPlayer player) {
        List<Label> bossLabels = new ArrayList<>();
        List<Label> pupLabels = new ArrayList<>();
        List<BossOwnership.Tag> ownerTags = new ArrayList<>();
        List<Wolf> wolves = new ArrayList<>();
        List<AbstractArrow> nearbyArrows = new ArrayList<>();
        for (Entity entity : world.entitiesForRendering()) {
            if (entity.distanceToSqr(player) > 32 * 32) continue;
            if (entity instanceof Wolf wolf && wolf.isAlive() && !wolf.isInvisible()
                    && player.hasLineOfSight(wolf)) wolves.add(wolf);
            if (entity instanceof AbstractArrow arrow) nearbyArrows.add(arrow);
            Component name = entity instanceof TextDisplay display ? ((TextAccessor) display).wolfSlayerText()
                                                                   : entity.getCustomName();
            if (name == null) continue;
            String value = clean(name.getString());
            String owner = BossOwnership.playerName(value);
            String breed = breed(value);
            boolean slayer = isSlayerLabel(value);
            if ((owner == null && breed == null && !slayer) || !visible(player, entity.position())) continue;

            Label label = new Label(entity.getUUID(), value, breed, entity.position(),
                entity instanceof Wolf wolf ? wolf : null);
            if (slayer) bossLabels.add(label);
            if (breed != null) pupLabels.add(label);
            if (owner != null && !slayer) ownerTags.add(new BossOwnership.Tag(owner, label.position()));
        }

        Label ownedBoss = selectOwnedBoss(bossLabels, ownerTags);
        boolean bossVisible = ownedBoss != null;
        if (!bossVisible && lastOwnedBoss != null && tick - lastOwnedBossTick <= 60
                && !rivals.containsKey(lastOwnedBoss.id())) {
            ownedBoss = lastOwnedBoss;
        }

        Map<String, Pup> pups = ownedBoss == null ? Map.of()
            : selectPups(ownedBoss, bossVisible, pupLabels, wolves);
        List<String> nearbyLabels = pupLabels.stream().map(Label::text).distinct().sorted().limit(8).toList();
        Wolf bossBody = bossVisible ? findBossBody(ownedBoss, pupLabels, wolves) : null;
        return new Snapshot(ownedBoss, bossVisible, bossBody, pups, nearbyArrows, wolves.size(),
            bossLabels.size(), ownerTags.size(), nearbyLabels);
    }

    private static Wolf findBossBody(Label boss, List<Label> pupLabels, List<Wolf> wolves) {
        if (boss.wolf() != null) return wolves.contains(boss.wolf()) ? boss.wolf() : null;

        List<Vec3> competingLabels = new ArrayList<>();
        pupLabels.forEach(label -> competingLabels.add(label.position()));
        rivals.values().forEach(rival -> competingLabels.add(rival.position()));
        Wolf match = null;
        for (Wolf wolf : wolves) {
            if (!BossOwnership.matchesBossBody(wolf.position(), boss.position(), competingLabels)) continue;
            if (match != null) return null;
            match = wolf;
        }
        return match;
    }

    private static boolean isSlayerLabel(String text) {
        return Slayer.fromLabel(text) != null;
    }

    private static Label selectOwnedBoss(List<Label> labels, List<BossOwnership.Tag> ownerTags) {
        List<BossOwnership.Boss> models = labels.stream().map(label ->
            new BossOwnership.Boss(label.id(), label.position(), BossOwnership.playerName(label.text()))).toList();
        List<Label> confirmed = new ArrayList<>();
        Label hitBoss = null;
        Label previouslyHitBoss = null;
        UUID previousAttack = attackedBoss;
        Wolf hit = attackedWolf;
        attackedWolf = null;
        Label retained = null;
        for (int i = 0; i < labels.size(); i++) {
            Label label = labels.get(i);
            String owner = BossOwnership.resolve(models.get(i), models, ownerTags);
            boolean packmaster = label.text().contains(BOSS);
            if (packmaster && account.equalsIgnoreCase(owner)) {
                confirmed.add(label);
                rivals.remove(label.id());
            } else if (packmaster && owner == null && lastOwnedBoss != null
                    && lastOwnedBoss.id().equals(label.id()) && !rivals.containsKey(label.id())) {
                retained = label;
            } else {
                rivals.put(label.id(), new NearbyBoss(label.position(), tick));
                if (packmaster && Settings.isWhitelisted(owner)) {
                    if (label.id().equals(attackedBoss)) previouslyHitBoss = label;
                    if (hit != null && (label.wolf() == hit || BossOwnership.matchesBossBody(
                            hit.position(), label.position(), labels.stream()
                                .filter(other -> other != label).map(Label::position).toList()))) {
                        hitBoss = label;
                    }
                }
            }
        }
        rivals.values().removeIf(rival -> tick - rival.seenTick() > 60);
        if (hitBoss != null) attackedBoss = hitBoss.id();
        if (confirmed.size() == 1) return confirmed.getFirst();
        if (lastOwnedBoss != null) {
            for (Label label : confirmed) {
                if (lastOwnedBoss.id().equals(label.id())) return label;
            }
        }
        if (!confirmed.isEmpty()) return null;
        Label selected = retained;
        if (selected == null || selected.id().equals(previousAttack)) {
            if (hitBoss != null) selected = hitBoss;
            else if (previouslyHitBoss != null) selected = previouslyHitBoss;
        }
        if (selected != null) rivals.remove(selected.id());
        return selected;
    }

    private static Map<String, Pup> selectPups(Label boss, boolean bossVisible,
                                               List<Label> labels, List<Wolf> wolves) {
        List<Vec3> rivalPositions = rivals.values().stream().map(NearbyBoss::position).toList();
        Map<String, List<Label>> byBreed = new HashMap<>();
        boolean sameBoss = lastOwnedBoss != null && lastOwnedBoss.id().equals(boss.id());
        for (Label label : labels) {
            boolean known = sameBoss && label.id().equals(trackedPups.get(label.breed()));
            if ((!bossVisible && !known)
                    || !BossOwnership.belongsToArea(label.position(), boss.position(), rivalPositions)) continue;
            byBreed.computeIfAbsent(label.breed(), ignored -> new ArrayList<>()).add(label);
        }
        Map<String, Pup> pups = new HashMap<>();
        for (var entry : byBreed.entrySet()) {
            UUID preferred = sameBoss ? trackedPups.get(entry.getKey()) : null;
            List<Label> options = entry.getValue();
            Label selected = options.stream().filter(label -> label.id().equals(preferred)).findFirst().orElse(null);
            if (selected == null && options.size() == 1) selected = options.getFirst();
            if (selected == null) continue;
            Wolf wolf = matchWolf(selected, wolves);
            pups.put(selected.breed(), new Pup(selected, wolf == null ? selected.position() : wolf.position(), wolf));
        }
        return pups;
    }

    private static List<Evidence> findEvidence(Snapshot scene, LocalPlayer player, double bossHp) {
        List<Evidence> candidates = new ArrayList<>();
        for (Pup pup : scene.pups().values()) {
            String breed = pup.label().breed();
            Vec3 position = pup.position();
            Vec3 prior = positions.get(pup.label().id());
            if (Settings.enabled(Feature.NAME)
                    && pup.label().text().toLowerCase(Locale.ROOT).contains("possessed")) {
                candidates.add(new Evidence(breed, pup.label().id(), "nom du loup", tick));
            } else if (Settings.enabled(Feature.GHOST) && scene.bossVisible() && bossHp > 40 && horizontalDistanceSquared(position, scene.boss().position()) < 2.25
                    && scene.boss().position().y - position.y > 0.6
                    && scene.boss().position().y - position.y < 3.8) {
                candidates.add(new Evidence(breed, pup.label().id(), "fantôme proche", tick));
            } else if (Settings.enabled(Feature.TELEPORT) && breed.equals("Explosive") && prior != null
                    && horizontalDistanceSquared(position, prior) > 7.29) {
                candidates.add(new Evidence(breed, pup.label().id(), "téléportation", tick));
            }
        }

        Pup ranger = Settings.enabled(Feature.VOLLEY) ? scene.pups().get("Ranger") : null;
        UUID rangerId = ranger == null ? null : ranger.label().id();
        if (!java.util.Objects.equals(rangerId, lastRanger)) {
            lastRanger = rangerId;
            lastShot = -100;
        }
        Set<UUID> visibleArrows = new HashSet<>();
        for (AbstractArrow arrow : scene.arrows()) {
            visibleArrows.add(arrow.getUUID());
            if (ranger == null || arrows.contains(arrow.getUUID()) || arrow.distanceToSqr(player) < 2.25) continue;
            Entity owner = arrow.getOwner();
            boolean rangerShot = (owner != null && owner == ranger.wolf())
                || (owner == null && rivals.isEmpty() && horizontalDistanceSquared(arrow.position(), ranger.position()) < 4
                    && arrow.getDeltaMovement().dot(player.position().subtract(arrow.position())) > 0);
            if (rangerShot) {
                if (tick - lastShot <= 10) candidates.add(new Evidence("Ranger", rangerId, "rafale", tick));
                lastShot = tick;
            }
        }
        arrows.clear();
        arrows.addAll(visibleArrows);
        positions.clear();
        scene.pups().values().forEach(pup -> positions.put(pup.label().id(), pup.position()));
        return candidates;
    }

    private static void logScene(Snapshot scene) {
        String diagnostics = "ownedBoss=" + (scene.boss() != null)
            + ", bossBody=" + (scene.bossBody() != null)
            + ", nearbyBosses=" + scene.nearbyBosses() + ", ownerTags=" + scene.ownerTags()
            + ", wolves=" + scene.visibleWolves()
            + ", recognized=" + scene.pups().keySet().stream().sorted().toList();
        if (!diagnostics.equals(lastDiagnostics)) {
            LOGGER.info("Wolf T5 scan: {}; labels={}", diagnostics, scene.labels());
            lastDiagnostics = diagnostics;
        }
    }

    private static boolean visible(LocalPlayer player, Vec3 position) {
        return world.clip(new ClipContext(player.getEyePosition(), position, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private static String clean(String text) {
        return FORMATTING.matcher(text).replaceAll("").replaceAll("\\s+", " ").strip();
    }

    private static String breed(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (!lower.contains("alpha") && !lower.contains("pup") && !lower.contains("wolf")) return null;
        for (String breed : BREEDS) {
            if (lower.contains(breed.toLowerCase(Locale.ROOT))) return breed;
        }
        return null;
    }

    private static Wolf matchWolf(Label label, List<Wolf> wolves) {
        if (label.wolf() != null && wolves.contains(label.wolf())) return label.wolf();
        Wolf best = null;
        double distance = 1.44;
        for (Wolf wolf : wolves) {
            double gap = label.position().y - wolf.position().y;
            if (gap < -0.5 || gap > 3.5) continue;
            double candidate = horizontalDistanceSquared(label.position(), wolf.position());
            if (candidate < distance) {
                distance = candidate;
                best = wolf;
            }
        }
        return best;
    }

    private static double readHp(String text) {
        var match = BOSS_HP.matcher(text);
        return match.find() ? Double.parseDouble(match.group(1).replace(',', '.')) : Double.NaN;
    }

}
