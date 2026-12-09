package wolfslayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
    private static final Map<String, Vec3> positions = new HashMap<>();
    private static final Set<UUID> arrows = new HashSet<>();
    private static int lastShot = -100;
    private static Tracker.Evidence evidence;
    private static String lastDiagnostics = "";
    private static volatile String hudText = "";

    private Tracker() {
    }

    public static String hudText() {
        return hudText;
    }

    public static void message(String s) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.isSameThread()) {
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
        tick = 0;
        ServerData serverdata = minecraft.getCurrentServer();
        String s = serverdata == null ? "" : serverdata.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        hypixel = s.equals("hypixel.net") || s.endsWith(".hypixel.net");
        stopFight();
        retryAfter = 0;
        loadingHintUntil = hypixel && world != null ? 90 : 0;
    }

    private static void startFight(boolean flag) {
        stopFight();
        fightStarted = tick;
        lastEntityTick = tick;
        announced = flag;
        hudText = "Wolf T5 : combat détecté";
        LOGGER.info("Wolf T5 detected via {}", flag ? "slayer chat" : "nearby boss name");
    }

    private static void stopFight() {
        fightStarted = -1;
        announced = false;
        retryAfter = tick + 100;
        evidence = null;
        lastShot = -100;
        lastDiagnostics = "";
        hudText = "";
        arrows.clear();
        positions.clear();
    }

    public static void update(Minecraft minecraft) {
        if (world != minecraft.level) {
            changeWorld(minecraft);
        }

        if (world != null && minecraft.player != null) {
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
                        Tracker.Snapshot tracker$snapshot = observe(minecraft.player);
                        if (fightStarted < 0) {
                            if (tracker$snapshot.boss() == null) {
                                return;
                            }

                            startFight(false);
                        }

                        if (tracker$snapshot.boss() != null || !tracker$snapshot.pups().isEmpty()) {
                            lastEntityTick = tick;
                        }

                        if (!announced && tick - lastEntityTick > 240) {
                            stopFight();
                        } else {
                            if ((tick - fightStarted) % 80 < i) {
                                logScene(tracker$snapshot);
                            }

                            double d0 = tracker$snapshot.boss() == null ? Double.NaN : readHp(tracker$snapshot.boss().text());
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
                                    hudText = "Wolf T5 : combat détecté, loups non identifiés";
                                } else if (evidence != null && tick - evidence.tick() <= 30 && tracker$snapshot.pups().containsKey(evidence.breed())) {
                                    hudText = "Possédé probable : " + evidence.breed() + " (" + evidence.reason() + ")";
                                } else {
                                    hudText = "Wolf T5 : " + tracker$snapshot.pups().size() + " type(s) de loup repéré(s), aucun indice clair";
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static Tracker.Snapshot observe(LocalPlayer localplayer) {
        ArrayList<Tracker.Label> labels = new ArrayList<>();
        ArrayList<Wolf> wolves = new ArrayList<>();
        ArrayList<AbstractArrow> nearbyArrows = new ArrayList<>();

        for (Entity entity : world.entitiesForRendering()) {
            if (!(entity.distanceToSqr(localplayer) > 576.0)) {
                if (entity instanceof Wolf wolf && wolf.isAlive() && !wolf.isInvisible() && localplayer.hasLineOfSight(wolf)) {
                    wolves.add(wolf);
                }

                if (entity instanceof AbstractArrow abstractarrow) {
                    nearbyArrows.add(abstractarrow);
                }

                Component component = entity instanceof TextDisplay textdisplay ? ((TextAccessor)textdisplay).wolfSlayerText() : entity.getCustomName();
                if (component != null) {
                    String s1 = clean(component.getString());
                    String s = breed(s1);
                    if ((s != null || s1.contains("Packmaster Soul")) && visible(localplayer, entity.position())) {
                        labels.add(new Tracker.Label(s1, s, entity.position(), entity instanceof Wolf wolf1 ? wolf1 : null));
                    }
                }
            }
        }

        Tracker.Label tracker$label = labels.stream()
            .filter(tracker$label1 -> tracker$label1.text().contains("Packmaster Soul"))
            .min(Comparator.comparingDouble(tracker$label1 -> tracker$label1.position().distanceToSqr(localplayer.position())))
            .orElse(null);
        HashMap<String, Tracker.Pup> pups = new HashMap<>();
        labels.stream()
            .filter(tracker$label1 -> tracker$label1.breed() != null)
            .sorted(Comparator.comparingDouble(tracker$label1 -> tracker$label1.position().distanceToSqr(localplayer.position())))
            .forEach(tracker$label1 -> {
                Wolf wolf2 = matchWolf(tracker$label1, wolves);
                pups.putIfAbsent(
                    tracker$label1.breed(), new Tracker.Pup(tracker$label1, wolf2 == null ? tracker$label1.position() : wolf2.position(), wolf2)
                );
            });
        List<String> nearbyLabels = labels.stream().map(Tracker.Label::text).distinct().sorted().limit(8L).toList();
        return new Tracker.Snapshot(tracker$label, pups, nearbyArrows, wolves.size(), nearbyLabels);
    }

    private static List<Tracker.Evidence> findEvidence(Tracker.Snapshot tracker$snapshot, LocalPlayer localplayer, double d0) {
        ArrayList<Tracker.Evidence> candidates = new ArrayList<>();

        for (Tracker.Pup tracker$pup : tracker$snapshot.pups().values()) {
            String s = tracker$pup.label().breed();
            Vec3 vec3 = tracker$pup.position();
            Vec3 vec31 = positions.get(s);
            if (tracker$pup.label().text().toLowerCase(Locale.ROOT).contains("possessed")) {
                candidates.add(new Tracker.Evidence(s, "nom du loup", tick));
            } else if (d0 > 40.0
                && horizontalDistanceSquared(vec3, tracker$snapshot.boss().position()) < 2.25
                && tracker$snapshot.boss().position().y - vec3.y > 0.6
                && tracker$snapshot.boss().position().y - vec3.y < 3.8) {
                candidates.add(new Tracker.Evidence(s, "fantôme proche", tick));
            } else if (s.equals("Explosive") && vec31 != null && horizontalDistanceSquared(vec3, vec31) > 7.29) {
                candidates.add(new Tracker.Evidence(s, "téléportation", tick));
            }
        }

        Tracker.Pup tracker$pup1 = tracker$snapshot.pups().get("Ranger");
        HashSet<UUID> visibleArrows = new HashSet<>();

        for (AbstractArrow abstractarrow : tracker$snapshot.arrows()) {
            visibleArrows.add(abstractarrow.getUUID());
            if (tracker$pup1 != null && !arrows.contains(abstractarrow.getUUID()) && !(abstractarrow.distanceToSqr(localplayer) < 2.25)) {
                Entity entity = abstractarrow.getOwner();
                boolean flag = entity != null && entity == tracker$pup1.wolf()
                    || entity == null
                        && horizontalDistanceSquared(abstractarrow.position(), tracker$pup1.position()) < 4.0
                        && abstractarrow.getDeltaMovement().dot(localplayer.position().subtract(abstractarrow.position())) > 0.0;
                if (flag) {
                    if (tick - lastShot <= 10) {
                        candidates.add(new Tracker.Evidence("Ranger", "rafale", tick));
                    }

                    lastShot = tick;
                }
            }
        }

        arrows.clear();
        arrows.addAll(visibleArrows);
        positions.clear();
        tracker$snapshot.pups().forEach((s1, tracker$pup2) -> positions.put(s1, tracker$pup2.position()));
        return candidates;
    }

    private static void logScene(Tracker.Snapshot tracker$snapshot) {
        String s = "boss="
            + (tracker$snapshot.boss() != null)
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
                double d2 = horizontalDistanceSquared(tracker$label.position(), wolf1.position());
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

    private static double horizontalDistanceSquared(Vec3 vec3, Vec3 vec31) {
        double d0 = vec3.x - vec31.x;
        double d1 = vec3.z - vec31.z;
        return d0 * d0 + d1 * d1;
    }

    private record Evidence(String breed, String reason, int tick) {
    }

    private record Label(String text, String breed, Vec3 position, Wolf wolf) {
    }

    private record Pup(Tracker.Label label, Vec3 position, Wolf wolf) {
    }

    private record Snapshot(Tracker.Label boss, Map<String, Tracker.Pup> pups, List<AbstractArrow> arrows, int visibleWolves, List<String> labels) {
    }
}
