package wolfslayer;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import wolfslayer.Settings.Feature;

public final class CombatMechanics {
    private static final int ALERT_COLOR = 0xFFFFB85A;
    private static final int DANGER_COLOR = 0xFFFF626D;
    private static final long SECOND = 1_000_000_000L;
    private static final double THERMONUCLEAR_RADIUS = 7;
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final String SECONDS = "(\\d{1,2}(?:[.,]\\d+)?)\\s*s";
    private static final Pattern SECOND_LABEL = Pattern.compile("(?i)\\b" + SECONDS + "\\b");
    private static final Pattern EGG_TIMER = Pattern.compile("(?i)" + SECONDS + "\\s+\\d+\\s*/\\s*\\d+(?:\\s*[❤♥])?");
    private static final Pattern PILLAR_TIMER = Pattern.compile("(?i)(?:Fire Pillar[ :·-]+)?"
        + SECONDS + "\\s+\\d+\\s+hits?");
    private static final Pattern VAMPIRE_TIER_THREE = Pattern.compile("\\bBloodfiend\\s+III\\b");
    private static final Pattern SHIELD = Pattern.compile("(?i)\\b(ASHEN|AURIC|SPIRIT|CRYSTAL)\\b");
    private static final Pattern ATTUNED = Pattern.compile("(?i)^Attuned:[^A-Z]*(ASHEN|AURIC|SPIRIT|CRYSTAL)[^A-Z]*$");
    private static final Pattern BLAZE_PROMPT = Pattern.compile(
        "(?i)^Strike using the (ASHEN|AURIC|SPIRIT|CRYSTAL) attunement on your dagger!$");
    private static final Pattern FIREDUST_DAGGER = Pattern.compile("\\b(?:FIREDUST|KINDLEBANE|PYROCHAOS) DAGGER\\b");
    private static final Pattern TWILIGHT_DAGGER = Pattern.compile("\\b(?:TWILIGHT|MAWDREDGE|DEATHRIPPER) DAGGER\\b");
    private static final Pattern PUPS = Pattern.compile(
        "(?i)\\b(?:Alpha(?: Chief)? Pups?|Warrior Wolf|Ranger Wolf|Howling Wolf|Explosive Wolf)\\b");
    private static final Pattern ATTACK_TIMER = Pattern.compile("[\\d.:s ]+");
    private static final Pattern BOOM = Pattern.compile(
        "(?is)^(?:.*\\bAtoned Horror\\b.*?\\s)?(?:BOOM|THERMONUCLEAR)[!\\s]*(?:" + SECONDS + ")?[!\\s]*$");
    private static final Pattern SKIN = Pattern.compile("https?://textures\\.minecraft\\.net/texture/([a-f0-9]{64})(?=\")");
    private static final String NUKEKUBI_SKIN = "eb07594e2df273921a77c101d0bfdfa1115abed5b9b2029eb496ceba9bdbb4b3";
    private static final String SPRING_SKIN = "77f7a7bc8ac86f23ca7bf98afeb76960227e1832fe209a3026f6ceb8bde74f54";
    private static final String ICHOR_SKIN = "c0340923a6de4825a176813d133503eff186db0896e32b6704928c2a2bf68422";

    record Observation(Entity entity, String text) {
        Vec3 position() { return entity.position(); }
    }

    record Encounter(BossOwnership.Boss boss, Slayer family, String name, boolean personal, String nameplate) {
        Vec3 position() { return boss.position(); }
        UUID id() { return boss.id(); }
    }

    private enum Attunement {
        ASHEN, AURIC, SPIRIT, CRYSTAL;

        boolean firedust() { return this == ASHEN || this == AURIC; }

        String title() {
            return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        }
    }

    private record Demon(String name, Vec3 position, Attunement shield, boolean immune) {}
    private record Phase(String key, long until, boolean countdown) {}
    private record NearbyVoidgloom(Vec3 position, long seenAt) {}
    private record Thermonuclear(Vec3 center, long until) {}
    private record EggSac(Observation marker, ArmorStand model) {}
    private record DisplayTimer(String key, double seconds, long until) {}

    private static Encounter fight;
    private static List<BossOwnership.Boss> nearbyBosses = List.of();
    private static ClientLevel world;
    private static long lastBoss;
    private static long splitUntil;
    private static long glyphCastUntil;
    private static long glyphFlightSeen;
    private static ArmorStand flyingGlyph;
    private static Vec3 castOrigin;
    private static EnderMan holdingGlyph;
    private static final Set<UUID> nukekubi = new HashSet<>();
    private static final Set<UUID> rejectedVoidgloomHeads = new HashSet<>();
    private static final Map<UUID, NearbyVoidgloom> voidgloomRivals = new HashMap<>();
    private static Set<ArmorStand> eggParts = Set.of();
    private static List<EggSac> eggSacs = List.of();
    private static final Map<ArmorStand, DisplayTimer> vampireTargets = new HashMap<>();
    private static DisplayTimer timer;
    private static boolean timerSeen;
    private static BlockPos glyph;
    private static long glyphDeadline;
    private static Attunement shieldPrompt;
    private static long promptUntil;
    private static List<Demon> demons = List.of();
    private static Attunement bossShield;
    private static final Map<BlockPos, Long> tntMarkers = new HashMap<>();
    private static final Map<BlockPos, Long> tntCenters = new HashMap<>();
    private static final Map<BlockPos, Long> bedrockPulse = new HashMap<>();
    private static Thermonuclear explosion;
    private static boolean explosionSignal;
    private static Phase event;
    private static String phase;
    private static int count;
    private static String lastWarning;
    private static long warningSeen;

    private CombatMechanics() {}

    static void reset() {
        fight = null;
        nearbyBosses = List.of();
        world = null;
        lastBoss = splitUntil = glyphCastUntil = glyphFlightSeen = glyphDeadline = 0;
        glyph = null;
        flyingGlyph = null;
        holdingGlyph = null;
        castOrigin = null;
        nukekubi.clear();
        rejectedVoidgloomHeads.clear();
        voidgloomRivals.clear();
        eggParts = Set.of();
        eggSacs = List.of();
        vampireTargets.clear();
        timer = null;
        timerSeen = false;
        bossShield = null;
        demons = List.of();
        tntMarkers.clear();
        tntCenters.clear();
        bedrockPulse.clear();
        explosion = null;
        explosionSignal = false;
        event = null;
        phase = null;
        count = 0;
        lastWarning = null;
        warningSeen = 0;
    }

    static void clearBlazePrompt() {
        shieldPrompt = null;
        promptUntil = 0;
    }

    static String blazePromptMode(String message) {
        var prompt = BLAZE_PROMPT.matcher(clean(message));
        return prompt.matches() ? prompt.group(1).toUpperCase(Locale.ROOT) : null;
    }

    static void onBlazePrompt(Minecraft client, String message, boolean ownBlazeAnnounced) {
        if (!Feature.BLAZE_DAGGER.mechanicEnabled()) return;
        if (!ownBlazeAnnounced && !(enabled(client) && fight.family() == Slayer.BLAZE)) return;
        String mode = blazePromptMode(message);
        if (mode == null) return;
        shieldPrompt = Attunement.valueOf(mode);
        promptUntil = System.nanoTime() + 5 * SECOND;
    }

    static String clean(String text) {
        return FORMATTING.matcher(text).replaceAll("").strip();
    }

    static void scan(Minecraft client, Encounter seen, List<BossOwnership.Boss> bosses,
            List<BossOwnership.Boss> voidglooms, List<Observation> observations) {
        long now = System.nanoTime();
        if (world != client.level || (seen != null && fight != null && !fight.id().equals(seen.id()))) reset();
        world = client.level;
        nearbyBosses = bosses;
        if (seen != null) {
            fight = seen;
            lastBoss = now;
        }
        if (!enabled(client)) {
            reset();
            return;
        }
        phase = null;
        count = 0;
        timerSeen = false;
        if (fight.family() == Slayer.BLAZE) {
            scanBlaze(client, observations, seen != null, now);
            if (!timerSeen) timer = null;
            return;
        }
        long bossGrace = fight.family() == Slayer.ENDERMAN || explosion != null ? 7 * SECOND : SECOND;
        if (seen == null && now - lastBoss > bossGrace) {
            reset();
            return;
        }
        switch (fight.family()) {
            case ENDERMAN -> scanVoidgloom(voidglooms, observations, seen != null, now);
            case SPIDER -> scanEggs(observations);
            case WOLF -> scanWolf(observations, now);
            case ZOMBIE -> scanTnt(client, observations, now);
            case VAMPIRE -> scanVampire(observations, now);
            case BLAZE -> { }
        }
        if (!timerSeen) timer = null;
    }

    private static boolean enabled(Minecraft client) {
        return fight != null && world != null && client.level == world && client.player != null && client.player.isAlive()
            && Settings.enabled(fight.family(), Feature.MECHANICS);
    }

    private static boolean belongs(Vec3 position, double radiusSquared) {
        double distance = fight.position().distanceToSqr(position);
        return distance <= radiusSquared && nearbyBosses.stream().noneMatch(other ->
            !other.id().equals(fight.id()) && other.position().distanceToSqr(position) <= distance);
    }

    private static void scanVoidgloom(List<BossOwnership.Boss> voidglooms, List<Observation> observations,
            boolean bossSeen, long now) {
        if (!fight.personal()) return;
        for (var boss : voidglooms) {
            if (!boss.id().equals(fight.id())) voidgloomRivals.put(boss.id(), new NearbyVoidgloom(boss.position(), now));
        }
        voidgloomRivals.values().removeIf(rival -> now - rival.seenAt() > 2 * SECOND);
        var rivalPositions = voidgloomRivals.values().stream().map(NearbyVoidgloom::position).toList();
        if (glyph != null && (now > glyphDeadline || !world.getBlockState(glyph).is(Blocks.BEACON))) glyph = null;
        holdingGlyph = null;
        Vec3 ownBody = fight.position();
        if (bossSeen) {
            EnderMan body = findCarryingVoidgloom(observations, rivalPositions);
            if (body != null) {
                ownBody = body.position();
                if (body.getCarriedBlock() != null && body.getCarriedBlock().is(Blocks.BEACON) && glyph == null) {
                    holdingGlyph = body;
                    castOrigin = ownBody;
                    glyphCastUntil = now + 3 * SECOND;
                    phase = "combat.glyph_holding";
                }
            }
        }
        var present = new HashSet<UUID>();
        var missiles = new ArrayList<ArmorStand>();
        boolean isolated = rivalPositions.stream().noneMatch(rival -> rival.distanceToSqr(fight.position()) <= 625);
        for (Observation observation : observations) {
            if (!(observation.entity() instanceof ArmorStand stand) || stand.isRemoved()) continue;
            UUID id = stand.getUUID();
            ItemStack helmet = stand.getItemBySlot(EquipmentSlot.HEAD);
            if (helmet.is(Items.BEACON) && stand.tickCount <= 20 && glyph == null && flyingGlyph == null
                    && (castOrigin != null && now < glyphCastUntil
                        && originatedAt(stand.position(), castOrigin, rivalPositions)
                        || isolated && bossSeen && stand.position().distanceToSqr(fight.position()) <= 144)) {
                missiles.add(stand);
            }
            if (nukekubi.contains(id) || rejectedVoidgloomHeads.contains(id) || isNukekubi(helmet)) {
                present.add(id);
                if (nukekubi.contains(id) || rejectedVoidgloomHeads.contains(id)) continue;
                if (stand.tickCount <= 32 && bossSeen && (originatedAt(stand.position(), ownBody, rivalPositions)
                        || isolated && stand.position().distanceToSqr(fight.position()) <= 256)) {
                    nukekubi.add(id);
                } else {
                    rejectedVoidgloomHeads.add(id);
                }
            }
        }
        nukekubi.retainAll(present);
        rejectedVoidgloomHeads.retainAll(present);
        if (missiles.size() == 1) flyingGlyph = missiles.getFirst();
        if (flyingGlyph != null && !flyingGlyph.isRemoved()) {
            glyphFlightSeen = now;
            phase = "combat.glyph_flying";
        } else if (now - glyphFlightSeen > SECOND) {
            flyingGlyph = null;
        }
    }

    private static EnderMan findCarryingVoidgloom(List<Observation> observations, List<Vec3> rivals) {
        EnderMan match = null;
        for (Observation observation : observations) {
            if (!(observation.entity() instanceof EnderMan body) || body.isRemoved()) continue;
            if (body.getCarriedBlock() == null || !body.getCarriedBlock().is(Blocks.BEACON)) continue;
            if (body.getUUID().equals(fight.id())
                || (body.getVehicle() != null && body.getVehicle().getUUID().equals(fight.id()))) return body;
            if (!originatedAt(body.position(), fight.position(), rivals)) continue;
            if (match != null) return null;
            match = body;
        }
        return match;
    }

    static boolean originatedAt(Vec3 position, Vec3 origin, List<Vec3> rivals) {
        double distance = BossOwnership.horizontalDistanceSquared(position, origin);
        if (distance > 16 || Math.abs(position.y - origin.y) > 4) return false;
        double margin = Math.sqrt(distance) + 2;
        return rivals.stream().noneMatch(rival -> Math.abs(position.y - rival.y) <= 5
            && BossOwnership.horizontalDistanceSquared(position, rival) <= margin * margin);
    }

    public static int skullHighlight(ArmorStand stand) {
        if (!enabled(Minecraft.getInstance())) return 0;
        if (fight.family() == Slayer.ENDERMAN && fight.personal() && Feature.NUKEKUBI_HIGHLIGHT.mechanicEnabled()
                && nukekubi.contains(stand.getUUID())) return Settings.highlightColor(Slayer.ENDERMAN);
        if (fight.family() == Slayer.SPIDER && Feature.EGG_HIGHLIGHT.mechanicEnabled() && eggParts.contains(stand)) {
            return Settings.highlightColor(Slayer.SPIDER);
        }
        return 0;
    }

    private static boolean isNukekubi(ItemStack helmet) {
        return NUKEKUBI_SKIN.equals(headSkin(helmet));
    }

    private static String headSkin(ItemStack helmet) {
        if (!helmet.is(Items.PLAYER_HEAD)) return "";
        var profile = helmet.get(DataComponents.PROFILE);
        if (profile == null) return "";
        return profile.partialProfile().properties().get("textures").stream()
            .map(property -> skinHash(property.value())).filter(hash -> !hash.isEmpty()).findFirst().orElse("");
    }

    static boolean isNukekubiTexture(String encoded) {
        return NUKEKUBI_SKIN.equals(skinHash(encoded));
    }

    private static String skinHash(String encoded) {
        try {
            String decoded = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
            var skin = SKIN.matcher(decoded);
            return skin.find() ? skin.group(1) : "";
        } catch (IllegalArgumentException ex) {
            return "";
        }
    }

    public static void onBlockUpdate(ClientLevel level, BlockPos pos, BlockState next) {
        if (world != level || fight == null || !Settings.enabled(fight.family(), Feature.MECHANICS)) return;
        if (fight.family() == Slayer.ZOMBIE && fight.name().equals("Atoned Horror")) {
            if (Feature.TNT.mechanicEnabled()) onTntMarker(level, pos, next);
            if (thermonuclearEnabled() && !fight.nameplate().isEmpty()) trackBedrock(level, pos, next);
            return;
        }
        if (fight.family() != Slayer.ENDERMAN || !fight.personal()) return;
        if (pos.equals(glyph) && !next.is(Blocks.BEACON)) {
            glyph = null;
            glyphCastUntil = 0;
            phase = null;
        }
        long now = System.nanoTime();
        Vec3 center = Vec3.atCenterOf(pos);
        boolean nearFlight = flyingGlyph != null && now - glyphFlightSeen <= SECOND
            && flyingGlyph.position().distanceToSqr(center) <= (voidgloomRivals.isEmpty() ? 9 : 4)
            && originatedAt(center, flyingGlyph.position(), voidgloomRivals.values().stream()
                .map(NearbyVoidgloom::position).toList());
        boolean isolated = voidgloomRivals.values().stream().noneMatch(rival ->
            rival.position().distanceToSqr(fight.position()) <= 625);
        boolean nearCast = castOrigin != null && now < glyphCastUntil && castOrigin.distanceToSqr(center) <= 121;
        boolean nearIsolatedBoss = now - lastBoss <= SECOND && fight.position().distanceToSqr(center) <= 100;
        if (glyph == null && (nearFlight || isolated && (nearCast || nearIsolatedBoss)) && next.is(Blocks.BEACON)
                && !level.getBlockState(pos).is(Blocks.BEACON)) {
            glyph = pos.immutable();
            glyphDeadline = now + 5 * SECOND;
            flyingGlyph = null;
            castOrigin = null;
            glyphCastUntil = 0;
        }
    }

    private static void trackBedrock(ClientLevel level, BlockPos pos, BlockState next) {
        Vec3 center = Vec3.atCenterOf(pos);
        if (next.is(Blocks.BEDROCK) && belongs(center, 81)
                && Math.abs(center.y - fight.position().y) <= 5 && !level.getBlockState(pos).is(Blocks.BEDROCK)) {
            bedrockPulse.putIfAbsent(pos.immutable(), System.nanoTime());
        }
    }

    private static boolean thermonuclearEnabled() {
        return Feature.THERMONUCLEAR.mechanicEnabled() || Feature.THERMONUCLEAR_ZONE.mechanicEnabled();
    }

    private static void onTntMarker(ClientLevel level, BlockPos pos, BlockState next) {
        Vec3 center = Vec3.atCenterOf(pos);
        if (!belongs(center, 324)) return;
        var client = Minecraft.getInstance();
        if (client.player == null || center.distanceToSqr(client.player.position()) > 64) return;
        BlockState previous = level.getBlockState(pos);
        if (previous == next) return;
        MapColor color = next.getMapColor(level, pos);
        long now = System.nanoTime();
        if (color == MapColor.COLOR_RED) {
            tntMarkers.put(pos.immutable(), now);
            return;
        }
        Long redSince = tntMarkers.remove(pos);
        if ((color == MapColor.SNOW || color == MapColor.WOOL) && redSince != null && now - redSince <= SECOND) {
            tntCenters.put(pos.immutable(), now);
        } else {
            tntCenters.remove(pos);
        }
    }

    static boolean hasGlyphDirection(Minecraft client) {
        return enabled(client) && fight.family() == Slayer.ENDERMAN && Feature.GLYPH_LINE.mechanicEnabled()
            && (glyph != null || (flyingGlyph != null && !flyingGlyph.isRemoved()));
    }

    private static void scanEggs(List<Observation> observations) {
        var markers = new ArrayList<Observation>();
        for (Observation observation : observations) {
            String text = observation.text();
            Vec3 position = observation.position();
            if (!belongs(position, 400)) continue;
            if (attackLabel(text, "WEB OF LIES") && Feature.EGG_ALERT.mechanicEnabled()) phase = "combat.eggs";
            if (!eggMarker(text)) continue;
            if (Feature.EGG_ALERT.mechanicEnabled()) phase = "combat.eggs";
            if (Feature.EGG_HIGHLIGHT.mechanicEnabled()) markers.add(observation);
        }
        if (markers.isEmpty()) {
            eggParts = Set.of();
            eggSacs = List.of();
            return;
        }
        // The timer and "SHOOT ME!" can be separate labels on the same sac.
        markers.sort(Comparator.comparing(marker -> !EGG_TIMER.matcher(marker.text()).matches()));
        var anchors = new ArrayList<Observation>();
        for (Observation marker : markers) {
            if (anchors.stream().noneMatch(anchor -> sameEggMarker(anchor.position(), marker.position()))) {
                anchors.add(marker);
            }
        }

        var parts = new HashSet<ArmorStand>();
        var outlines = new HashMap<Observation, ArmorStand>();
        for (Observation observation : observations) {
            if (!(observation.entity() instanceof ArmorStand stand) || stand.isRemoved()
                    || stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) continue;
            Vec3 position = observation.position();
            Observation anchor = anchors.stream().filter(marker -> eggPartNearby(position, marker.position()))
                .min(Comparator.comparingDouble(marker -> eggPartDistance(position, marker.position()))).orElse(null);
            if (anchor == null) continue;
            parts.add(stand);
            outlines.merge(anchor, stand, (first, second) ->
                eggPartDistance(first.position(), anchor.position()) <= eggPartDistance(second.position(), anchor.position())
                    ? first : second);
        }
        eggParts = Set.copyOf(parts);
        eggSacs = anchors.stream().map(anchor -> new EggSac(anchor, outlines.get(anchor))).toList();
    }

    static boolean sameEggMarker(Vec3 first, Vec3 second) {
        return BossOwnership.horizontalDistanceSquared(first, second) <= 0.45 * 0.45 && Math.abs(first.y - second.y) <= 2.5;
    }

    private static double eggPartDistance(Vec3 part, Vec3 label) {
        double height = part.y - label.y;
        return BossOwnership.horizontalDistanceSquared(part, label) + 0.15 * height * height;
    }

    static boolean eggPartNearby(Vec3 part, Vec3 label) {
        return BossOwnership.horizontalDistanceSquared(part, label) <= 1.44 && Math.abs(part.y - label.y) <= 2.5;
    }

    static boolean eggMarker(String text) {
        return text.equalsIgnoreCase("SHOOT ME!") || text.equalsIgnoreCase("Egg Sac") || EGG_TIMER.matcher(text).matches();
    }

    static double pillarSeconds(String text) {
        var countdown = PILLAR_TIMER.matcher(clean(text));
        return countdown.matches() ? parseSeconds(countdown.group(1)) : -1;
    }

    private static void scanWolf(List<Observation> observations, long now) {
        // Packmaster Soul has its own existing possession tracker.
        if (!fight.name().equals("Sven Packmaster")) return;
        Set<UUID> pups = new HashSet<>();
        for (Observation observation : observations) {
            if (!belongs(observation.position(), 100)) continue;
            if (Feature.HOWL.mechanicEnabled() && attackLabel(observation.text(), "HOWL")) {
                phase = "combat.howl";
                updateTimer(phase, secondsIn(observation.text(), 3), now);
            }
            else if (phase == null && Feature.CHARGE.mechanicEnabled()
                && attackLabel(observation.text(), "FEROCIOUS CHARGE")) {
                phase = "combat.charge";
                updateTimer(phase, secondsIn(observation.text(), 0), now);
            }
            if (PUPS.matcher(observation.text()).find()) pups.add(observation.entity().getUUID());
        }
        count = pups.size();
        if (phase == null && count > 0 && Feature.PUPS.mechanicEnabled()) phase = "combat.pups";
    }

    private static void scanTnt(Minecraft client, List<Observation> observations, long now) {
        if (!fight.name().equals("Atoned Horror")) return;
        if (thermonuclearEnabled()) scanThermonuclear(client, observations, now);
        if (explosion != null && Feature.THERMONUCLEAR.mechanicEnabled()) {
            phase = "combat.boom";
            return;
        }
        tntMarkers.values().removeIf(t -> now - t > SECOND);
        tntCenters.values().removeIf(t -> now - t > SECOND);
        Vec3 player = client.player.position();
        if (Feature.TNT.mechanicEnabled() && (tntCenters.keySet().stream().map(Vec3::atCenterOf).anyMatch(center ->
                center.distanceToSqr(player) <= 16) || tntMarkers.keySet().stream().map(Vec3::atCenterOf)
                .filter(center -> center.y <= player.y && center.distanceToSqr(player) <= 9).limit(3).count() == 3)) {
            phase = "combat.tnt_zone";
        }
        for (Observation observation : observations) {
            if (phase == null && Feature.TNT.mechanicEnabled() && belongs(observation.position(), 225)
                    && client.player.position().distanceToSqr(observation.position()) <= 36
                    && (observation.entity() instanceof PrimedTnt
                        || observation.entity() instanceof FallingBlockEntity block && block.getBlockState().is(Blocks.TNT)
                        || observation.entity() instanceof ArmorStand stand
                            && stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.TNT))) phase = "combat.tnt";
        }
    }

    static double thermonuclearSeconds(String text) {
        var marker = BOOM.matcher(clean(text));
        if (!marker.matches()) return -1;
        return marker.group(1) == null ? 5 : parseSeconds(marker.group(1));
    }

    static boolean insideThermonuclear(Vec3 player, Vec3 center) {
        return BossOwnership.horizontalDistanceSquared(player, center) <= THERMONUCLEAR_RADIUS * THERMONUCLEAR_RADIUS;
    }

    private static void scanThermonuclear(Minecraft client, List<Observation> observations, long now) {
        bedrockPulse.values().removeIf(t -> now - t > 600_000_000L);
        if (explosion != null && explosion.until() <= now) explosion = null;

        Observation closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        double duration = 0;
        boolean unnamedBoss = fight.nameplate().isEmpty();
        for (Observation observation : observations) {
            double seconds = thermonuclearSeconds(observation.text());
            if (seconds < 0 || !belongs(observation.position(), unnamedBoss ? 196 : 49)) continue;
            double distance = BossOwnership.horizontalDistanceSquared(observation.position(), fight.position());
            if (distance > (unnamedBoss ? 144 : 6.25) || distance >= closestDistance) continue;
            closest = observation;
            closestDistance = distance;
            duration = seconds;
        }
        boolean bedrockSeen = bedrockPulse.size() >= 3;
        boolean activeSignal = closest != null || bedrockSeen;
        if (activeSignal && !explosionSignal && explosion == null) {
            Vec3 anchor = closest == null ? fight.position() : closest.position();
            Vec3 center = explosionCenter(client, observations, anchor);
            long start = closest != null ? now : bedrockPulse.values().stream().mapToLong(Long::longValue).min().orElse(now);
            explosion = new Thermonuclear(center, start + Math.round((closest == null ? 5 : duration) * SECOND));
        }
        explosionSignal = activeSignal;
    }

    private static Vec3 explosionCenter(Minecraft client, List<Observation> observations, Vec3 marker) {
        Vec3 boss = observations.stream().filter(observation -> observation.entity() instanceof Zombie
                && BossOwnership.horizontalDistanceSquared(observation.position(), marker) <= 1.44
                && Math.abs(marker.y - observation.position().y) <= 6)
            .map(Observation::position).min(Comparator.comparingDouble(position ->
                BossOwnership.horizontalDistanceSquared(position, marker))).orElse(null);
        if (boss != null) return boss.add(0, 0.06, 0);
        var ray = new ClipContext(marker, marker.add(0, -7, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player);
        var ground = world.clip(ray);
        return ground.getType() == HitResult.Type.BLOCK ? ground.getLocation().add(0, 0.06, 0) : marker.add(0, -2, 0);
    }

    private static void scanVampire(List<Observation> observations, long now) {
        vampireTargets.keySet().removeIf(ArmorStand::isRemoved);
        for (Observation observation : observations) {
            if (fight.personal() && observation.entity() instanceof ArmorStand stand && stand.tickCount <= 12
                    && !stand.isRemoved() && belongs(observation.position(), 144) && !vampireTargets.containsKey(stand)) {
                String skin = headSkin(stand.getItemBySlot(EquipmentSlot.HEAD));
                if (skin.equals(SPRING_SKIN)) vampireTargets.put(stand, clock(null, "combat.killer_spring", 15, now));
                if (skin.equals(ICHOR_SKIN)) vampireTargets.put(stand, clock(null, "combat.blood_ichor", 25, now));
            }
            if (!belongs(observation.position(), 25)) continue;
            String text = observation.text();
            String upper = text.toUpperCase(Locale.ROOT);
            if (Feature.TWINCLAWS.mechanicEnabled() && (attackLabel(text, "TWINCLAWS") || attackLabel(text, "TWIN CLAWS")
                    || (upper.contains("BLOODFIEND") && (upper.contains("TWINCLAWS") || upper.contains("TWIN CLAWS"))))) {
                phase = "combat.twinclaws";
                updateTimer(phase, secondsIn(text, 0), now);
                continue;
            }
            if (phase == null && Feature.MANIA.mechanicEnabled() && attackLabel(text, "MANIA")) {
                phase = "combat.mania";
                updateTimer(phase, secondsIn(text, 26), now);
            }
        }
    }

    private static void scanBlaze(Minecraft client, List<Observation> observations, boolean bossSeen, long now) {
        var split = new ArrayList<Demon>();
        for (Observation observation : observations) {
            String text = observation.text();
            double pillar = pillarSeconds(text);
            if (Feature.FIRE_PILLAR.mechanicEnabled() && belongs(observation.position(), 625)
                && (pillar >= 0 || text.equalsIgnoreCase("Fire Pillar"))) {
                if (pillar >= 0) updateTimer("combat.fire_pillar", pillar, now);
                phase = "combat.fire_pillar";
            }
            String name = text.contains("Quazii") ? "Quazii" : text.contains("Typhoeus") ? "Typhoeus" : null;
            if (name == null || !belongs(observation.position(), 256)) continue;
            boolean immune = text.toUpperCase(Locale.ROOT).contains("IMMUNE")
                || text.toUpperCase(Locale.ROOT).contains("INVULNERABLE");
            Attunement mode = shieldNear(observation.position(), name, observations);
            split.add(new Demon(name, observation.position(), mode, immune));
        }
        if (bossSeen || (fight.personal() && (now < splitUntil || now - lastBoss <= 2 * SECOND))) demons = List.copyOf(split);
        else demons = List.of();
        if (!demons.isEmpty() && (bossSeen || splitUntil == 0)) splitUntil = now + 90 * SECOND;
        if (!bossSeen && now - lastBoss > 2 * SECOND && demons.isEmpty()) {
            reset();
            return;
        }
        if (!demons.isEmpty() && !bossSeen) {
            Demon closest = demons.stream().min(Comparator.comparingDouble(d ->
                d.position().distanceToSqr(client.player.position()))).orElseThrow();
            fight = new Encounter(new BossOwnership.Boss(fight.id(), closest.position(), null),
                fight.family(), fight.name(), fight.personal(), fight.nameplate());
        }
        bossShield = demons.isEmpty() && bossSeen
            ? shieldNear(fight.position(), "Inferno Demonlord", observations) : null;
    }

    private static double parseSeconds(String raw) {
        return Double.parseDouble(raw.replace(',', '.'));
    }

    static double secondsIn(String label, double fallback) {
        var match = SECOND_LABEL.matcher(label);
        return match.find() ? parseSeconds(match.group(1)) : fallback;
    }

    private static DisplayTimer clock(DisplayTimer current, String key, double seconds, long now) {
        if (current != null && current.key().equals(key) && current.seconds() == seconds) return current;
        return new DisplayTimer(key, seconds, now + Math.round(seconds * SECOND));
    }

    private static void updateTimer(String key, double seconds, long now) {
        if (seconds <= 0) return;
        timerSeen = true;
        timer = clock(timer, key, seconds, now);
    }

    private static String timeLeft(long deadline, long now) {
        return String.format(Locale.ROOT, "%.1f", Math.ceil(Math.max(0, deadline - now) / 100_000_000.0) / 10);
    }

    private static Attunement shieldNear(Vec3 position, String name, List<Observation> observations) {
        Attunement detected = null;
        double best = Double.POSITIVE_INFINITY;
        for (Observation candidate : observations) {
            String label = candidate.text();
            Attunement mode = attunement(label);
            if (mode == null || (name.equals("Quazii") && mode.firedust())
                    || (name.equals("Typhoeus") && !mode.firedust())) continue;
            // A standalone shield tag and a boss nameplate can be separate entities.
            String upper = label.toUpperCase(Locale.ROOT);
            if (!label.contains(name) && !upper.contains("HELLION SHIELD")
                    && !upper.replaceFirst("^[^A-Z]*", "").startsWith(mode.name())) continue;
            double horizontal = BossOwnership.horizontalDistanceSquared(position, candidate.position());
            double vertical = Math.abs(position.y - candidate.position().y);
            double distance = horizontal + vertical * vertical * 0.25;
            if (distance < best && horizontal <= 1.21 && vertical <= 3 && belongs(candidate.position(), 324)) {
                detected = mode;
                best = distance;
            }
        }
        return detected;
    }

    private static Attunement attunement(String label) {
        var match = SHIELD.matcher(label);
        return match.find() ? Attunement.valueOf(match.group(1).toUpperCase(Locale.ROOT)) : null;
    }

    static String daggerHint(String itemName, List<String> lore, String required) {
        Attunement mode = Attunement.valueOf(required);
        String name = clean(itemName).toUpperCase(Locale.ROOT);
        boolean firedust = FIREDUST_DAGGER.matcher(name).find();
        boolean twilight = TWILIGHT_DAGGER.matcher(name).find();
        if (mode.firedust() ? !firedust : !twilight) return mode.firedust() ? "combat.dagger_fire" : "combat.dagger_twilight";
        for (String line : lore) {
            var current = ATTUNED.matcher(clean(line));
            if (current.matches()) {
                return current.group(1).equalsIgnoreCase(required) ? "combat.dagger_ready" : "combat.dagger_click";
            }
        }
        return "combat.dagger_check";
    }

    static boolean attackLabel(String text, String attack) {
        String label = text.toUpperCase(Locale.ROOT).replaceAll("^[!⚠ ]+|[!⚠ ]+$", "");
        if (label.equals(attack)) return true;
        return label.startsWith(attack + " ") && ATTACK_TIMER.matcher(label.substring(attack.length()).toLowerCase(Locale.ROOT)).matches();
    }

    public static void onText(Minecraft client, String message) {
        if (!enabled(client)) return;
        String text = clean(message);
        if (text.startsWith("SLAYER QUEST COMPLETE") || text.startsWith("SLAYER QUEST FAILED")) {
            reset();
            return;
        }
        if (!fight.personal()) return;
        String key = switch (fight.family()) {
            case SPIDER -> Feature.EGG_ALERT.mechanicEnabled()
                && (attackLabel(text, "WEB OF LIES") || text.equalsIgnoreCase("SHOOT THE EGG SACS!"))
                ? "combat.eggs" : null;
            case WOLF -> fight.name().equals("Sven Packmaster") ? wolfPrompt(text) : null;
            case VAMPIRE -> vampirePrompt(text);
            default -> null;
        };
        if (key != null && eventEnabled(key)) {
            long now = System.nanoTime();
            double duration = key.startsWith("combat.impel") ? impelDuration()
                : secondsIn(text, key.equals("combat.mania") ? 26 : 3);
            if (event == null || !event.key().equals(key) || event.until() <= now) {
                boolean countdown = key.startsWith("combat.impel") || key.equals("combat.mania") || key.equals("combat.howl")
                    || secondsIn(text, 0) > 0;
                event = new Phase(key, now + Math.round(duration * SECOND), countdown);
            }
        }
    }

    private static double impelDuration() {
        return VAMPIRE_TIER_THREE.matcher(fight.nameplate()).find() ? 2.5 : 2;
    }

    private static boolean eventEnabled(String key) {
        return switch (key) {
            case "combat.eggs" -> Feature.EGG_ALERT.mechanicEnabled();
            case "combat.howl" -> Feature.HOWL.mechanicEnabled();
            case "combat.charge" -> Feature.CHARGE.mechanicEnabled();
            case "combat.twinclaws" -> Feature.TWINCLAWS.mechanicEnabled();
            case "combat.mania" -> Feature.MANIA.mechanicEnabled();
            default -> Feature.IMPEL.mechanicEnabled();
        };
    }

    private static String wolfPrompt(String text) {
        if (Feature.HOWL.mechanicEnabled() && attackLabel(text, "HOWL")) return "combat.howl";
        return Feature.CHARGE.mechanicEnabled() && attackLabel(text, "FEROCIOUS CHARGE") ? "combat.charge" : null;
    }

    static String vampirePrompt(String text) {
        if (attackLabel(text, "TWINCLAWS") || attackLabel(text, "TWIN CLAWS")) return "combat.twinclaws";
        if (attackLabel(text, "MANIA")) return "combat.mania";
        String order = text.toUpperCase(Locale.ROOT).replaceFirst("^IMPEL[!: ]+", "").replaceAll("[! ]+$", "");
        return switch (order) {
            case "CLICK UP" -> "combat.impel_up";
            case "CLICK DOWN" -> "combat.impel_down";
            case "SNEAK" -> "combat.impel_sneak";
            case "JUMP" -> "combat.impel_jump";
            default -> null;
        };
    }

    public static void draw(GuiGraphicsExtractor graphics, Minecraft client, float partialTick) {
        long now = System.nanoTime();
        boolean active = enabled(client);
        boolean blazePrompt = client.player != null && client.player.isAlive()
            && Feature.BLAZE_DAGGER.mechanicEnabled() && now < promptUntil;
        if (!active && !blazePrompt) return;
        boolean showTimers = active && Settings.enabled(fight.family(), Feature.COMBAT_TIMERS);
        String message = active && phase != null ? I18n.t(phase, count) : "";
        int color = ALERT_COLOR;
        if (active && fight.family() == Slayer.ZOMBIE && explosion != null && now < explosion.until()) {
            boolean inside = insideThermonuclear(client.player.position(), explosion.center());
            if (Feature.THERMONUCLEAR_ZONE.mechanicEnabled()) {
                GroundRing.draw(graphics, client, explosion.center(), THERMONUCLEAR_RADIUS, DANGER_COLOR);
            }
            if (Feature.THERMONUCLEAR.mechanicEnabled()) {
                message = I18n.t(inside ? "combat.boom" : "combat.boom_outside");
                if (showTimers) message = timedMessage(message, explosion.until(), now);
            }
        }
        if (active && fight.family() == Slayer.ENDERMAN) {
            Vec3 glyphPosition = glyph != null ? Vec3.atCenterOf(glyph)
                : flyingGlyph == null || flyingGlyph.isRemoved() ? null : helmetPosition(flyingGlyph, partialTick);
            if (!Feature.GLYPH_ALERT.mechanicEnabled()) message = "";
            if (glyph != null && Feature.GLYPH_ALERT.mechanicEnabled()) {
                message = I18n.t("combat.glyph_touch");
                if (showTimers) message = timedMessage(message, glyphDeadline, now);
                color = DANGER_COLOR;
            }
            if (glyphPosition != null && hasGlyphDirection(client)) {
                BossDirection.draw(graphics, client, glyphPosition, DANGER_COLOR, Settings.lineThickness(Slayer.ENDERMAN));
            }
            if (glyphPosition != null && Feature.GLYPH_HIGHLIGHT.mechanicEnabled()) {
                TargetOutline.draw(graphics, client, glyphPosition, glyph == null ? 0.32 : 0.5, DANGER_COLOR);
            } else if (holdingGlyph != null && !holdingGlyph.isRemoved() && Feature.GLYPH_HIGHLIGHT.mechanicEnabled()) {
                Vec3 facing = Vec3.directionFromRotation(0, holdingGlyph.yBodyRot);
                Vec3 hands = holdingGlyph.getPosition(partialTick).add(0, 1.3, 0).add(facing.scale(0.55));
                TargetOutline.draw(graphics, client, hands, 0.32, DANGER_COLOR);
            }
            if (message.isEmpty() && !nukekubi.isEmpty() && Feature.NUKEKUBI_ALERT.mechanicEnabled()) {
                message = I18n.t("combat.nukekubi");
            }
        }
        if (active && fight.family() == Slayer.SPIDER) {
            drawEggMarkers(graphics, client, partialTick);
        }
        if (active && fight.family() == Slayer.VAMPIRE && !vampireTargets.isEmpty()) {
            DisplayTimer first = drawVampireTimers(graphics, client, partialTick, showTimers, now);
            if (message.isEmpty() && first != null) {
                message = I18n.t(first.key());
                if (showTimers) message = timedMessage(message, first.until(), now);
            }
        }
        if (active && fight.family() == Slayer.BLAZE) DaggerOverlay.draw(graphics, client, blazeMessage(client, now));
        else if (blazePrompt) DaggerOverlay.draw(graphics, client, daggerMessage(client, I18n.t("combat.hellion"), shieldPrompt));
        boolean usedEvent = false;
        if (active && event != null && now < event.until() && eventEnabled(event.key())) {
            boolean impel = event.key().startsWith("combat.impel");
            if (impel || message.isEmpty()) {
                message = I18n.t(event.key());
                if (showTimers && event.countdown()) message = timedMessage(message, event.until(), now);
                usedEvent = true;
            }
            if (impel) color = DANGER_COLOR;
        }
        if (showTimers && !usedEvent && timer != null && timer.key().equals(phase)) {
            message = timedMessage(message, timer.until(), now);
        }
        if ("combat.boom".equals(phase) || "combat.tnt".equals(phase) || "combat.tnt_zone".equals(phase)
                || "combat.twinclaws".equals(phase) || "combat.howl".equals(phase)) color = DANGER_COLOR;
        if (message.isEmpty()) return;
        boolean warning = active && (fight.family() == Slayer.SPIDER || fight.family() == Slayer.ENDERMAN
            || "combat.fire_pillar".equals(phase) || "combat.boom".equals(phase));
        if (warning) {
            String warningKey = "combat.fire_pillar".equals(phase) ? "pillar"
                : "combat.boom".equals(phase) ? "thermonuclear"
                : fight.family() == Slayer.SPIDER ? "egg"
                : Feature.GLYPH_ALERT.mechanicEnabled() && (glyph != null
                    || (phase != null && phase.startsWith("combat.glyph"))) ? "glyph" : null;
            if (warningKey != null) warn(client, warningKey, now);
            DaggerOverlay.drawPanel(graphics, client, message, 0.5f, 0.10f, 1.65f,
                graphics.guiWidth(), graphics.guiHeight(), "combat.fire_pillar".equals(phase) ? DANGER_COLOR : color);
        } else {
            DropAlerts.drawMessage(graphics, client, message, color, 1.15f,
                graphics.guiWidth() / 2, graphics.guiHeight() / 4, graphics.guiWidth(), graphics.guiHeight());
        }
    }

    private static void warn(Minecraft client, String key, long now) {
        boolean fresh = !key.equals(lastWarning) || now - warningSeen > SECOND;
        lastWarning = key;
        warningSeen = now;
        if (fresh && Settings.enabled(fight.family(), Feature.COMBAT_SOUND)) {
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.1f, 0.85f));
        }
    }

    private static String timedMessage(String message, long deadline, long now) {
        return I18n.t("combat.time_suffix", message, timeLeft(deadline, now));
    }

    private static void drawEggMarkers(GuiGraphicsExtractor graphics, Minecraft client, float partialTick) {
        if (!Feature.EGG_HIGHLIGHT.mechanicEnabled()) return;
        int color = Settings.highlightColor(Slayer.SPIDER);
        for (EggSac sac : eggSacs) {
            ArmorStand model = sac.model();
            Entity marker = sac.marker().entity();
            if (model != null && !model.isRemoved()) {
                TargetOutline.drawSingle(graphics, client, helmetPosition(model, partialTick), 0.4, color);
            } else if (!marker.isRemoved()) {
                Vec3 anchor = marker instanceof ArmorStand stand ? helmetPosition(stand, partialTick)
                    : marker.getPosition(partialTick);
                TargetOutline.drawSingle(graphics, client, anchor.add(0, -0.75, 0), 0.48, color);
            }
        }
    }

    private static DisplayTimer drawVampireTimers(GuiGraphicsExtractor graphics, Minecraft client, float partialTick,
            boolean showTimers, long now) {
        DisplayTimer first = null;
        for (var entry : vampireTargets.entrySet()) {
            ArmorStand stand = entry.getKey();
            DisplayTimer countdown = entry.getValue();
            Feature feature = countdown.key().equals("combat.killer_spring") ? Feature.KILLER_SPRING : Feature.BLOOD_ICHOR;
            if (stand.isRemoved() || !feature.mechanicEnabled() || now >= countdown.until()) continue;
            if (showTimers) TargetOutline.label(graphics, client, helmetPosition(stand, partialTick).add(0, 0.4, 0),
                I18n.t("combat.seconds", timeLeft(countdown.until(), now)), DANGER_COLOR);
            if (first == null || countdown.until() < first.until()) first = countdown;
        }
        return first;
    }

    private static Vec3 helmetPosition(ArmorStand stand, float partialTick) {
        return stand.getPosition(partialTick).add(0, stand.isSmall() ? 0.84 : 1.65, 0);
    }

    private static String blazeMessage(Minecraft client, long now) {
        Attunement mode = bossShield;
        String subject = "Inferno Demonlord";
        if (!Feature.BLAZE_DAGGER.mechanicEnabled()) return demonsMessage();
        if (!demons.isEmpty()) {
            var shielded = demons.stream().filter(demon -> !demon.immune() && demon.shield() != null).toList();
            Demon focus = now < promptUntil
                ? shielded.stream().filter(d -> d.shield() == shieldPrompt).findFirst().orElse(null) : null;
            if (focus == null && now < promptUntil) {
                return daggerMessage(client, I18n.t("combat.hellion"), shieldPrompt);
            }
            if (focus == null && shielded.size() == 1) focus = shielded.getFirst();
            if (focus == null && client.crosshairPickEntity != null) {
                Vec3 aim = client.crosshairPickEntity.position();
                focus = shielded.stream().filter(d -> d.position().distanceToSqr(aim) <= 16)
                    .min(Comparator.comparingDouble(d -> d.position().distanceToSqr(aim))).orElse(null);
            }
            if (focus == null) {
                return demonsMessage();
            }
            subject = focus.name();
            mode = focus.shield();
        }
        if (now < promptUntil) mode = shieldPrompt;
        return mode == null ? "" : daggerMessage(client, subject, mode);
    }

    private static String demonsMessage() {
        if (demons.isEmpty() || !Feature.BLAZE_DEMONS.mechanicEnabled()) return "";
        String names = String.join(" / ", demons.stream().map(demon -> demon.shield() == null || demon.immune()
            ? demon.name() : demon.name() + " (" + demon.shield().title() + ")").distinct().toList());
        return I18n.t("combat.demons", names);
    }

    private static String daggerMessage(Minecraft client, String subject, Attunement mode) {
        ItemStack held = client.player.getMainHandItem();
        ItemLore lore = held.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        String hint = daggerHint(held.getHoverName().getString(),
            lore.lines().stream().map(line -> line.getString()).toList(), mode.name());
        return subject + " · " + I18n.t(hint, mode.title());
    }
}
