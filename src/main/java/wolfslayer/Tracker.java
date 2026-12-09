package wolfslayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Tracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("WolfSlayerPossession");
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final Pattern BOSS_HP = Pattern.compile("(?i)([0-9]+(?:[.,][0-9]+)?)\\s*M\\s*[❤♥]");
    private static final String BOSS = "Packmaster Soul";
    private static final String[] BREEDS = new String[]{"Explosive", "Ranger", "Warrior", "Howling"};
    private static ClientLevel world;
    private static int tick;
    private static int fightStarted = -1;
    private static int lastEntityTick;
    private static int retryAfter;
    private static int loadingHintUntil;
    private static boolean hypixel;
    private static boolean announced;
    private static String account = "";
    private static Tracker.Label lastOwnedBoss;
    private static int lastOwnedBossTick;
    private static final Map<UUID, Tracker.NearbyBoss> rivals = new HashMap<>();
    private static final Map<String, UUID> trackedPups = new HashMap<>();
    private static final Map<UUID, Vec3> positions = new HashMap<>();
    private static final Set<UUID> arrows = new HashSet<>();
    private static int lastShot = -100;
    private static UUID lastRanger;
    private static Tracker.Evidence evidence;
    private static String lastDiagnostics = "";
    private static volatile String hudText = "";
    private static volatile Tracker.Pup highlightedPup;

    private Tracker() {
    }

    public static String hudText() {
        return Settings.enabled(Settings.Feature.TRACKING) && Settings.enabled(Settings.Feature.HUD) ? hudText : "";
    }

    public static Vec3 highlightPosition(float f) {
        if (Settings.enabled(Settings.Feature.TRACKING) && Settings.enabled(Settings.Feature.HIGHLIGHT)) {
            Tracker.Pup tracker$pup = highlightedPup;
            if (tracker$pup == null) {
                return null;
            } else {
                Wolf wolf = tracker$pup.wolf();
                if (wolf == null) {
                    return tracker$pup.label().position();
                } else {
                    return wolf.isAlive() && !wolf.isInvisible() ? wolf.getPosition(f).add(0.0, wolf.getBbHeight() * 0.6, 0.0) : null;
                }
            }
        } else {
            return null;
        }
    }

    static void settingsChanged(Settings.Feature settings$feature) {
        switch (settings$feature) {
            case TRACKING:
                stopFight();
                retryAfter = tick;
                break;
            case NAME:
            case GHOST:
            case TELEPORT:
            case VOLLEY:
                evidence = null;
                highlightedPup = null;
                hudText = "";
                lastShot = -100;
                positions.clear();
            case HUD:
            case HIGHLIGHT:
        }
    }

    public static void message(String s) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.isSameThread() && Settings.enabled(Settings.Feature.TRACKING)) {
            if (world != minecraft.level) {
                changeWorld(minecraft);
            }

            if (world != null) {
                String s1 = clean(s);
                if (s1.contains("SLAYER BOSS!") && s1.contains("Packmaster Soul")) {
                    startFight(true);
                } else if (fightStarted >= 0
                    && (s1.contains("SLAYER QUEST COMPLETE") || s1.contains("SLAYER QUEST FAILED") || s1.contains("SLAYER QUEST CANCELLED"))) {
                    stopFight();
                }
            }
        }
    }

    private static void changeWorld(Minecraft minecraft) {
        world = minecraft.level;
        account = minecraft.getUser().getName();
        tick = 0;
        ServerData serverdata = minecraft.getCurrentServer();
        String s = serverdata == null ? "" : serverdata.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        hypixel = s.equals("hypixel.net") || s.endsWith(".hypixel.net");
        stopFight();
        rivals.clear();
        retryAfter = 0;
        loadingHintUntil = hypixel && world != null ? 90 : 0;
    }

    private static void startFight(boolean flag) {
        stopFight();
        fightStarted = tick;
        lastEntityTick = tick;
        announced = flag;
        hudText = "Wolf T5 : combat détecté";
        LOGGER.info("Wolf T5 detected via {}", flag ? "slayer chat" : "matching owner tag");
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
        highlightedPup = null;
        lastOwnedBoss = null;
        lastOwnedBossTick = 0;
        trackedPups.clear();
        arrows.clear();
        positions.clear();
    }

    public static void update(Minecraft minecraft) {
        if (world != minecraft.level) {
            changeWorld(minecraft);
        }

        if (world != null && minecraft.player != null && Settings.enabled(Settings.Feature.TRACKING)) {
            if (!minecraft.player.isAlive()) {
                if (fightStarted >= 0) {
                    stopFight();
                }
            } else {
                tick++;
                if (fightStarted < 0 && tick <= loadingHintUntil) {
                    hudText = "Wolf T5 : mod prêt";
                } else if (fightStarted < 0) {
                    hudText = "";
                }

                if (fightStarted >= 0 && tick - fightStarted > 6000) {
                    stopFight();
                } else {
                    int i = fightStarted >= 0 ? 2 : 10;
                    if (tick % i == 0 && (fightStarted >= 0 || hypixel && tick >= retryAfter)) {
                        highlightedPup = null;
                        Tracker.Snapshot tracker$snapshot = observe(minecraft.player);
                        if (fightStarted < 0) {
                            if (tracker$snapshot.boss() == null) {
                                return;
                            }

                            startFight(false);
                        }

                        if (tracker$snapshot.bossVisible()) {
                            if (lastOwnedBoss != null && !lastOwnedBoss.id().equals(tracker$snapshot.boss().id())) {
                                trackedPups.clear();
                                positions.clear();
                                arrows.clear();
                                lastShot = -100;
                                lastRanger = null;
                                evidence = null;
                            }

                            lastOwnedBoss = tracker$snapshot.boss();
                            lastOwnedBossTick = tick;
                        }

                        if (tracker$snapshot.bossVisible() || !tracker$snapshot.pups().isEmpty()) {
                            lastEntityTick = tick;
                        }

                        if (!announced && tick - lastEntityTick > 240) {
                            stopFight();
                        } else {
                            if ((tick - fightStarted) % 80 < i) {
                                logScene(tracker$snapshot);
                            }

                            if (tracker$snapshot.boss() == null) {
                                hudText = "Wolf T5 : recherche du boss de " + account;
                                positions.clear();
                                evidence = null;
                            } else {
                                tracker$snapshot.pups().forEach((s, tracker$pup) -> trackedPups.put(s, tracker$pup.label().id()));
                                double d0 = readHp(tracker$snapshot.boss().text());
                                if (d0 <= 20.0) {
                                    hudText = "Wolf T5 : attaque le Packmaster Soul";
                                    positions.clear();
                                    evidence = null;
                                } else {
                                    List<Tracker.Evidence> list = findEvidence(tracker$snapshot, minecraft.player, d0);
                                    if (list.stream().map(Tracker.Evidence::breed).distinct().limit(2L).count() > 1L) {
                                        evidence = null;
                                    } else if (!list.isEmpty()) {
                                        evidence = (Tracker.Evidence)list.getFirst();
                                    }

                                    if (tracker$snapshot.pups().isEmpty()) {
                                        evidence = null;
                                        hudText = "Wolf T5 : ton boss est identifié, loups encore incertains";
                                    } else if (evidence != null
                                        && tick - evidence.tick() <= 30
                                        && tracker$snapshot.pups().containsKey(evidence.breed())
                                        && tracker$snapshot.pups().get(evidence.breed()).label().id().equals(evidence.pupId())) {
                                        highlightedPup = tracker$snapshot.pups().get(evidence.breed());
                                        hudText = "Possédé probable : " + evidence.breed() + " (" + evidence.reason() + ")";
                                    } else {
                                        hudText = "Wolf T5 : ton boss · " + tracker$snapshot.pups().size() + " type(s) de loup repéré(s)";
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static Tracker.Snapshot observe(LocalPlayer localplayer) {
        ArrayList<Tracker.Label> bossLabels = new ArrayList<>();
        ArrayList<Tracker.Label> pupLabels = new ArrayList<>();
        ArrayList<BossOwnership.Tag> ownerTags = new ArrayList<>();
        ArrayList<Wolf> wolves = new ArrayList<>();
        ArrayList<AbstractArrow> nearbyArrows = new ArrayList<>();

        for (Entity entity : world.entitiesForRendering()) {
            if (!(entity.distanceToSqr(localplayer) > 1024.0)) {
                if (entity instanceof Wolf wolf && wolf.isAlive() && !wolf.isInvisible() && localplayer.hasLineOfSight(wolf)) {
                    wolves.add(wolf);
                }

                if (entity instanceof AbstractArrow abstractarrow) {
                    nearbyArrows.add(abstractarrow);
                }

                Component component = entity instanceof TextDisplay textdisplay ? ((TextAccessor)textdisplay).wolfSlayerText() : entity.getCustomName();
                if (component != null) {
                    String s2 = clean(component.getString());
                    String s = BossOwnership.playerName(s2);
                    String s1 = breed(s2);
                    boolean flag = isSlayerLabel(s2);
                    if ((s != null || s1 != null || flag) && visible(localplayer, entity.position())) {
                        Tracker.Label tracker$label = new Tracker.Label(
                            entity.getUUID(), s2, s1, entity.position(), entity instanceof Wolf wolf1 ? wolf1 : null
                        );
                        if (flag) {
                            bossLabels.add(tracker$label);
                        }

                        if (s1 != null) {
                            pupLabels.add(tracker$label);
                        }

                        if (s != null && !flag) {
                            ownerTags.add(new BossOwnership.Tag(s, tracker$label.position()));
                        }
                    }
                }
            }
        }

        Tracker.Label tracker$label1 = selectOwnedBoss(bossLabels, ownerTags);
        boolean flag1 = tracker$label1 != null;
        if (!flag1 && lastOwnedBoss != null && tick - lastOwnedBossTick <= 60 && !rivals.containsKey(lastOwnedBoss.id())) {
            tracker$label1 = lastOwnedBoss;
        }

        Map<String, Tracker.Pup> pups = tracker$label1 == null ? Map.of() : selectPups(tracker$label1, flag1, pupLabels, wolves);
        List<String> nearbyLabels = pupLabels.stream().map(Tracker.Label::text).distinct().sorted().limit(8L).toList();
        return new Tracker.Snapshot(tracker$label1, flag1, pups, nearbyArrows, wolves.size(), bossLabels.size(), ownerTags.size(), nearbyLabels);
    }

    private static boolean isSlayerLabel(String s) {
        return s.contains("Packmaster Soul")
            || s.contains("Sven Packmaster")
            || s.contains("Revenant Horror")
            || s.contains("Atoned Horror")
            || s.contains("Voidgloom Seraph")
            || s.contains("Tarantula Broodfather")
            || s.contains("Conjoined Brood")
            || s.contains("Inferno Demonlord")
            || s.contains("Riftstalker Bloodfiend");
    }

    private static Tracker.Label selectOwnedBoss(List<Tracker.Label> list, List<BossOwnership.Tag> list1) {
        List<BossOwnership.Boss> list2 = list.stream()
            .map(tracker$label3 -> new BossOwnership.Boss(tracker$label3.id(), tracker$label3.position(), BossOwnership.playerName(tracker$label3.text())))
            .toList();
        ArrayList<Tracker.Label> confirmed = new ArrayList<>();
        Tracker.Label tracker$label = null;

        for (int i = 0; i < list.size(); i++) {
            Tracker.Label tracker$label1 = (Tracker.Label)list.get(i);
            String s = BossOwnership.resolve((BossOwnership.Boss)list2.get(i), list2, list1);
            boolean flag = tracker$label1.text().contains("Packmaster Soul");
            if (flag && account.equalsIgnoreCase(s)) {
                confirmed.add(tracker$label1);
                rivals.remove(tracker$label1.id());
            } else if (flag && s == null && lastOwnedBoss != null && lastOwnedBoss.id().equals(tracker$label1.id()) && !rivals.containsKey(tracker$label1.id())
                )
             {
                tracker$label = tracker$label1;
            } else {
                rivals.put(tracker$label1.id(), new Tracker.NearbyBoss(tracker$label1.position(), tick));
            }
        }

        rivals.values().removeIf(tracker$nearbyboss -> tick - tracker$nearbyboss.seenTick() > 60);
        if (confirmed.size() == 1) {
            return (Tracker.Label)confirmed.getFirst();
        }

        if (lastOwnedBoss != null) {
            for (Tracker.Label tracker$label2 : confirmed) {
                if (lastOwnedBoss.id().equals(tracker$label2.id())) {
                    return tracker$label2;
                }
            }
        }

        return confirmed.isEmpty() ? tracker$label : null;
    }

    private static Map<String, Tracker.Pup> selectPups(Tracker.Label tracker$label, boolean flag, List<Tracker.Label> list, List<Wolf> list1) {
        List<Vec3> list2 = rivals.values().stream().map(Tracker.NearbyBoss::position).toList();
        HashMap<String, List<Tracker.Label>> byBreed = new HashMap<>();
        boolean flag1 = lastOwnedBoss != null && lastOwnedBoss.id().equals(tracker$label.id());

        for (Tracker.Label tracker$label1 : list) {
            boolean flag2 = flag1 && tracker$label1.id().equals(trackedPups.get(tracker$label1.breed()));
            if ((flag || flag2) && BossOwnership.belongsToArea(tracker$label1.position(), tracker$label.position(), list2)) {
                byBreed.computeIfAbsent(tracker$label1.breed(), s -> new ArrayList<>()).add(tracker$label1);
            }
        }

        HashMap<String, Tracker.Pup> pups = new HashMap<>();

        for (Entry<String, List<Tracker.Label>> entry : byBreed.entrySet()) {
            UUID uuid = flag1 ? trackedPups.get(entry.getKey()) : null;
            List<Tracker.Label> options = entry.getValue();
            Tracker.Label tracker$label2 = options.stream().filter(tracker$label3 -> tracker$label3.id().equals(uuid)).findFirst().orElse(null);
            if (tracker$label2 == null && options.size() == 1) {
                tracker$label2 = (Tracker.Label)options.getFirst();
            }

            if (tracker$label2 != null) {
                Wolf wolf = matchWolf(tracker$label2, list1);
                pups.put(tracker$label2.breed(), new Tracker.Pup(tracker$label2, wolf == null ? tracker$label2.position() : wolf.position(), wolf));
            }
        }

        return pups;
    }

    private static List<Tracker.Evidence> findEvidence(Tracker.Snapshot tracker$snapshot, LocalPlayer localplayer, double d0) {
        ArrayList<Tracker.Evidence> candidates = new ArrayList<>();

        for (Tracker.Pup tracker$pup : tracker$snapshot.pups().values()) {
            String s = tracker$pup.label().breed();
            Vec3 vec3 = tracker$pup.position();
            Vec3 vec31 = positions.get(tracker$pup.label().id());
            if (Settings.enabled(Settings.Feature.NAME) && tracker$pup.label().text().toLowerCase(Locale.ROOT).contains("possessed")) {
                candidates.add(new Tracker.Evidence(s, tracker$pup.label().id(), "nom du loup", tick));
            } else if (Settings.enabled(Settings.Feature.GHOST)
                && tracker$snapshot.bossVisible()
                && d0 > 40.0
                && BossOwnership.horizontalDistanceSquared(vec3, tracker$snapshot.boss().position()) < 2.25
                && tracker$snapshot.boss().position().y - vec3.y > 0.6
                && tracker$snapshot.boss().position().y - vec3.y < 3.8) {
                candidates.add(new Tracker.Evidence(s, tracker$pup.label().id(), "fantôme proche", tick));
            } else if (Settings.enabled(Settings.Feature.TELEPORT)
                && s.equals("Explosive")
                && vec31 != null
                && BossOwnership.horizontalDistanceSquared(vec3, vec31) > 7.29) {
                candidates.add(new Tracker.Evidence(s, tracker$pup.label().id(), "téléportation", tick));
            }
        }

        Tracker.Pup tracker$pup1 = Settings.enabled(Settings.Feature.VOLLEY) ? tracker$snapshot.pups().get("Ranger") : null;
        UUID uuid = tracker$pup1 == null ? null : tracker$pup1.label().id();
        if (!Objects.equals(uuid, lastRanger)) {
            lastRanger = uuid;
            lastShot = -100;
        }

        HashSet<UUID> visibleArrows = new HashSet<>();

        for (AbstractArrow abstractarrow : tracker$snapshot.arrows()) {
            visibleArrows.add(abstractarrow.getUUID());
            if (tracker$pup1 != null && !arrows.contains(abstractarrow.getUUID()) && !(abstractarrow.distanceToSqr(localplayer) < 2.25)) {
                Entity entity = abstractarrow.getOwner();
                boolean flag = entity != null && entity == tracker$pup1.wolf()
                    || entity == null
                        && rivals.isEmpty()
                        && BossOwnership.horizontalDistanceSquared(abstractarrow.position(), tracker$pup1.position()) < 4.0
                        && abstractarrow.getDeltaMovement().dot(localplayer.position().subtract(abstractarrow.position())) > 0.0;
                if (flag) {
                    if (tick - lastShot <= 10) {
                        candidates.add(new Tracker.Evidence("Ranger", uuid, "rafale", tick));
                    }

                    lastShot = tick;
                }
            }
        }

        arrows.clear();
        arrows.addAll(visibleArrows);
        positions.clear();
        tracker$snapshot.pups().values().forEach(tracker$pup2 -> positions.put(tracker$pup2.label().id(), tracker$pup2.position()));
        return candidates;
    }

    private static void logScene(Tracker.Snapshot tracker$snapshot) {
        String s = "ownedBoss="
            + (tracker$snapshot.boss() != null)
            + ", nearbyBosses="
            + tracker$snapshot.nearbyBosses()
            + ", ownerTags="
            + tracker$snapshot.ownerTags()
            + ", wolves="
            + tracker$snapshot.visibleWolves()
            + ", recognized="
            + tracker$snapshot.pups().keySet().stream().sorted().toList();
        if (!s.equals(lastDiagnostics)) {
            LOGGER.info("Wolf T5 scan: {}; labels={}", s, tracker$snapshot.labels());
            lastDiagnostics = s;
        }
    }

    private static boolean visible(LocalPlayer localplayer, Vec3 vec3) {
        return world.clip(new ClipContext(localplayer.getEyePosition(), vec3, Block.COLLIDER, Fluid.NONE, localplayer)).getType() == Type.MISS;
    }

    private static String clean(String s) {
        return FORMATTING.matcher(s).replaceAll("").replaceAll("\\s+", " ").strip();
    }

    private static String breed(String s) {
        String s1 = s.toLowerCase(Locale.ROOT);
        if (!s1.contains("alpha") && !s1.contains("pup") && !s1.contains("wolf")) {
            return null;
        }

        for (String s2 : BREEDS) {
            if (s1.contains(s2.toLowerCase(Locale.ROOT))) {
                return s2;
            }
        }

        return null;
    }

    private static Wolf matchWolf(Tracker.Label tracker$label, List<Wolf> list) {
        if (tracker$label.wolf() != null && list.contains(tracker$label.wolf())) {
            return tracker$label.wolf();
        }

        Wolf wolf = null;
        double d0 = 1.44;

        for (Wolf wolf1 : list) {
            double d1 = tracker$label.position().y - wolf1.position().y;
            if (!(d1 < -0.5) && !(d1 > 3.5)) {
                double d2 = BossOwnership.horizontalDistanceSquared(tracker$label.position(), wolf1.position());
                if (d2 < d0) {
                    d0 = d2;
                    wolf = wolf1;
                }
            }
        }

        return wolf;
    }

    private static double readHp(String s) {
        Matcher matcher = BOSS_HP.matcher(s);
        return matcher.find() ? Double.parseDouble(matcher.group(1).replace(',', '.')) : Double.NaN;
    }

    private record Evidence(String breed, UUID pupId, String reason, int tick) {
    }

    private record Label(UUID id, String text, String breed, Vec3 position, Wolf wolf) {
    }

    private record NearbyBoss(Vec3 position, int seenTick) {
    }

    private record Pup(Tracker.Label label, Vec3 position, Wolf wolf) {
    }

    private record Snapshot(
        Tracker.Label boss,
        boolean bossVisible,
        Map<String, Tracker.Pup> pups,
        List<AbstractArrow> arrows,
        int visibleWolves,
        int nearbyBosses,
        int ownerTags,
        List<String> labels
    ) {
    }
}
