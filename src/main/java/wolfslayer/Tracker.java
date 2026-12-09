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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

public final class Tracker {
    private static final Pattern HP = Pattern.compile("(?i)([0-9]+(?:[.,][0-9]+)?)\\s*M\\s*❤");
    private static final String[] BREEDS = new String[]{"Explosive", "Ranger", "Warrior", "Howling"};
    private static ClientLevel world;
    private static int tick;
    private static boolean active;
    private static final Map<UUID, Vec3> positions = new HashMap<>();
    private static final Set<UUID> arrows = new HashSet<>();
    private static int lastShot = -100;
    private static Tracker.Evidence evidence;
    private static String lastMessage = "";

    private Tracker() {
    }

    public static void message(String s) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isSameThread()) {
            if (world != minecraft.level) {
                changeWorld(minecraft.level);
            }

            if (s.contains("SLAYER BOSS!") && s.contains("Packmaster Soul")) {
                reset();
                active = true;
            } else if (s.contains("SLAYER QUEST COMPLETE") || s.contains("SLAYER QUEST FAILED") || s.contains("SLAYER QUEST CANCELLED")) {
                reset();
            }
        }
    }

    private static void reset() {
        active = false;
        tick = 0;
        evidence = null;
        lastShot = -100;
        lastMessage = "";
        arrows.clear();
        positions.clear();
    }

    private static void changeWorld(ClientLevel clientlevel) {
        world = clientlevel;
        reset();
    }

    public static void update(Minecraft minecraft) {
        if (world != minecraft.level) {
            changeWorld(minecraft.level);
        }

        if (active && world != null && minecraft.player != null && minecraft.player.isAlive()) {
            if (++tick > 6000) {
                reset();
            } else if (tick % 2 == 0) {
                ArrayList<Tracker.Label> labels = new ArrayList<>();
                ArrayList<Wolf> wolves = new ArrayList<>();
                ArrayList<AbstractArrow> nearbyArrows = new ArrayList<>();

                for (Entity entity : world.entitiesForRendering()) {
                    if (!(entity.distanceToSqr(minecraft.player) > 576.0)) {
                        if (entity instanceof Wolf wolf && wolf.isAlive() && !wolf.isInvisible() && minecraft.player.hasLineOfSight(wolf)) {
                            wolves.add(wolf);
                        }

                        if (entity instanceof AbstractArrow abstractarrow) {
                            nearbyArrows.add(abstractarrow);
                        }

                        Component component = entity instanceof TextDisplay ? ((TextAccessor)entity).wolfSlayerText() : entity.getCustomName();
                        if (component != null) {
                            String s = component.getString();
                            String s1 = breed(s);
                            if (s1 != null || s.contains("Packmaster Soul")) {
                                labels.add(new Tracker.Label(s, s1, entity.position()));
                            }
                        }
                    }
                }

                Tracker.Label tracker$label1 = labels.stream()
                    .filter(tracker$label2 -> tracker$label2.text().contains("Packmaster Soul"))
                    .min(Comparator.comparingDouble(tracker$label2 -> tracker$label2.position().distanceToSqr(minecraft.player.position())))
                    .orElse(null);
                double d0 = tracker$label1 == null ? Double.NaN : readHp(tracker$label1.text());
                if (d0 <= 20.0) {
                    show(minecraft, "Packmaster Soul : attaque le boss");
                    positions.clear();
                    evidence = null;
                } else {
                    HashMap<UUID, Vec3> nextPositions = new HashMap<>();
                    HashMap<Wolf, String> pups = new HashMap<>();
                    HashSet<UUID> visibleArrows = new HashSet<>();
                    ArrayList<Tracker.Evidence> candidates = new ArrayList<>();

                    for (Wolf wolf1 : wolves) {
                        Tracker.Label tracker$label = nearestLabel(wolf1, labels);
                        if (tracker$label != null) {
                            pups.put(wolf1, tracker$label.breed());
                            Vec3 vec3 = wolf1.position();
                            nextPositions.put(wolf1.getUUID(), vec3);
                            Vec3 vec31 = positions.get(wolf1.getUUID());
                            if (d0 > 40.0
                                && horizontalDistanceSquared(vec3, tracker$label1.position()) < 2.25
                                && tracker$label1.position().y - vec3.y > 0.6
                                && tracker$label1.position().y - vec3.y < 3.8) {
                                candidates.add(new Tracker.Evidence(tracker$label.breed(), "fantôme proche", tick));
                            }

                            if (tracker$label.breed().equals("Explosive") && vec31 != null && horizontalDistanceSquared(vec3, vec31) > 7.29) {
                                candidates.add(new Tracker.Evidence("Explosive", "téléportation", tick));
                            }
                        }
                    }

                    for (AbstractArrow abstractarrow1 : nearbyArrows) {
                        visibleArrows.add(abstractarrow1.getUUID());
                        if (!arrows.contains(abstractarrow1.getUUID())
                            && !(abstractarrow1.distanceToSqr(minecraft.player) < 2.25)
                            && abstractarrow1.getOwner() instanceof Wolf wolf2
                            && "Ranger".equals(pups.get(wolf2))) {
                            if (tick - lastShot <= 10) {
                                candidates.add(new Tracker.Evidence("Ranger", "rafale", tick));
                            }

                            lastShot = tick;
                        }
                    }

                    positions.clear();
                    positions.putAll(nextPositions);
                    arrows.clear();
                    arrows.addAll(visibleArrows);
                    boolean flag = candidates.stream().map(Tracker.Evidence::breed).distinct().limit(2L).count() > 1L;
                    if (flag) {
                        evidence = null;
                    } else if (!candidates.isEmpty()) {
                        evidence = (Tracker.Evidence)candidates.getFirst();
                    }

                    if (pups.isEmpty()) {
                        evidence = null;
                        lastMessage = "";
                    } else if (evidence != null && tick - evidence.tick() <= 24 && pups.containsValue(evidence.breed())) {
                        show(minecraft, "Possédé probable : " + evidence.breed() + " (" + evidence.reason() + ")");
                    } else {
                        show(minecraft, "Packmaster Soul : observe les déplacements et écoute les tirs");
                    }
                }
            }
        }
    }

    private static void show(Minecraft minecraft, String s) {
        if (!s.equals(lastMessage) || tick % 20 == 0) {
            minecraft.player.sendOverlayMessage(Component.literal(s));
            lastMessage = s;
        }
    }

    private static String breed(String s) {
        String s1 = s.toLowerCase(Locale.ROOT);
        if (!s1.contains("alpha") && !s1.contains("pup")) {
            return null;
        }

        for (String s2 : BREEDS) {
            if (s1.contains(s2.toLowerCase(Locale.ROOT))) {
                return s2;
            }
        }

        return null;
    }

    private static Tracker.Label nearestLabel(Wolf wolf, List<Tracker.Label> list) {
        Tracker.Label tracker$label = null;
        double d0 = 1.44;

        for (Tracker.Label tracker$label1 : list) {
            double d1 = tracker$label1.position().y - wolf.position().y;
            if (tracker$label1.breed() != null && !(d1 < -0.5) && !(d1 > 3.5)) {
                double d2 = horizontalDistanceSquared(tracker$label1.position(), wolf.position());
                if (d2 < d0) {
                    d0 = d2;
                    tracker$label = tracker$label1;
                }
            }
        }

        return tracker$label;
    }

    private static double readHp(String s) {
        Matcher matcher = HP.matcher(s);
        return matcher.find() ? Double.parseDouble(matcher.group(1).replace(',', '.')) : Double.NaN;
    }

    private static double horizontalDistanceSquared(Vec3 vec3, Vec3 vec31) {
        double d0 = vec3.x - vec31.x;
        double d1 = vec3.z - vec31.z;
        return d0 * d0 + d1 * d1;
    }

    private record Evidence(String breed, String reason, int tick) {
    }

    private record Label(String text, String breed, Vec3 position) {
    }
}
