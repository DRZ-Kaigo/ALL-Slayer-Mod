package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import wolfslayer.Settings.Feature;
import wolfslayer.SharedSlayerSettings.Option;

public final class DropAlerts {
    static final float MIN_SCALE = 0.75f;
    static final float MAX_SCALE = 3.5f;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("all-slayer-drop-alerts.properties");
    private static final Pattern DROP = Pattern.compile(
        "^(?:(?:VERY |CRAZY )?RARE DROP|PRAY TO RNGESUS|RNGESUS INCARNATE)!\\s+"
            + "(?:\\(((?:[^()]|\\([^()]*\\))+)\\)|(.+?)(?=\\s+\\((?:[+✯]|RNGesus Meter Reward)|$))",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern QUANTITY = Pattern.compile("(?i)^\\d+\\s*x\\s+");
    private static final Pattern COCOON = Pattern.compile("YOU COCOONED YOUR SLAYER BOSS[!.]*",
        Pattern.CASE_INSENSITIVE);
    private static final Map<Slayer, List<String>> PRESETS = Map.of(
        Slayer.ZOMBIE, List.of("Beheaded Horror", "Enchanted Book (Smite VI)", "Festering Maggot", "Foul Flesh",
            "Matcha Dye", "Paragon Shard", "Pestilence Rune", "Revenant Catalyst", "Revenant Flesh",
            "Revenant Shard", "Revenant Viscera", "Scythe Blade", "Severed Hand", "Shard of the Shredded",
            "Shredded Sinew", "Snake Rune", "Undead Catalyst", "Warden Heart"),
        Slayer.SPIDER, List.of("Bite Rune", "Brick Red Dye", "Darkness Within Rune", "Digested Mosquito",
            "Enchanted Book (Bane of Arthropods VI)", "Ensnared Snail", "Fly Swatter", "Paragon Shard",
            "Primordial Eye", "Primordial Shard", "Shriveled Wasp", "Spider Catalyst", "Tarantula Catalyst",
            "Tarantula Silk", "Tarantula Talisman", "Tarantula Web", "Toxic Arrow Poison", "Vial of Venom"),
        Slayer.WOLF, List.of("Bowl of Fresh Air", "Celeste Dye", "Couture Rune", "Enchanted Book (Butcher VI)",
            "Enchanted Book (Critical VI)", "Ever Regenerating Heart", "Furball", "Golden Tooth",
            "Grizzly Salmon", "Hamster Wheel", "Nature Spirit", "Overflux Capacitor", "Packmaster Shard",
            "Paragon Shard", "Plasma Nucleus", "Pointy Eye", "Red Claw Egg", "Slayen't Ring",
            "Soul of the Omega", "Spirit Rune", "Wolf Tooth"),
        Slayer.ENDERMAN, List.of("Byzantium Dye", "Enchant Rune", "Enchanted Book (Big Brain III)",
            "Enchanted Book (Mana Steal I)", "Enchanted Book (Smarty Pants I)", "End Rune", "End Stone Idol",
            "Endersnake Rune", "Etherwarp Merger", "Exceedingly Rare Ender Artifact Upgrade",
            "Handy Blood Chalice", "Hazmat Enderman", "Judgement Core", "Null Atom", "Null Sphere",
            "Paragon Shard", "Pocket Espresso Machine", "Sinful Dice", "Summoning Eye", "Transmission Tuner",
            "Twilight Arrow Poison", "Void Conqueror Enderman Skin"),
        Slayer.BLAZE, List.of("Archfiend Dice", "Bundle of Magma Arrows", "Derelict Ashe", "Enchanted Blaze Powder",
            "Enchanted Book (Duplex I)", "Enchanted Book (Sharpness VII)", "Enchanted Book (Smoldering VI)",
            "Fiery Burst Rune", "Fine Opal Gemstone", "Flame Dye", "Gabagool Distillate", "High Class Archfiend Dice",
            "Inferno Demonlord Shard", "Kelvin Inverter", "Lavatears Rune", "Mana Disintegrator", "Paragon Shard",
            "Scorched Books", "Scorched Power Crystal", "Subzero Inverter", "Wilson's Engineering Plans",
            "Wisp's Ice-Flavored Water I Splash Potion"),
        Slayer.VAMPIRE, List.of("Bubba Blister", "Coven Seal", "Enchanted Book Bundle (Quantum III)",
            "Enchanted Book Bundle (The One)", "Fang-tastic Chocolate Chip", "Guardian Lucky Block",
            "McGrubber's Burger", "Sangria Dye", "Soultwist Rune", "Unfanged Vampire Part"));

    record Position(float x, float y) {}
    record Preference(String text, int color, float scale, float x, float y, Map<String, Boolean> drops,
                      Map<String, Set<Slayer>> categories, boolean cocoon, Position cocoonPosition) {}
    private record Alert(ClientLevel world, String item, long expires) {}
    private record Cocoon(Alert alert, Slayer family) {}
    private static Preference preference = load();
    private static Alert alert;
    private static Cocoon cocoonAlert;

    private DropAlerts() {}

    static Preference preference() {
        return preference;
    }

    static void savePositions(float x, float y, Position cocoon) throws IOException {
        if (preference.x() == x && preference.y() == y && preference.cocoonPosition().equals(cocoon)) return;
        save(new Preference(preference.text(), preference.color(), preference.scale(), x, y,
            preference.drops(), preference.categories(), preference.cocoon(), cocoon));
    }

    static void preview(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, int width, int height) {
        drawMessage(graphics, client, lootText(preference, "Overflux Capacitor"),
            preference.color(), preference.scale(), x, y, width, height);
    }

    static void previewCocoon(GuiGraphicsExtractor graphics, Minecraft client, float x, float y, int width, int height) {
        drawMessage(graphics, client, I18n.t("cocoon.message"), preference.color(), preference.scale(), x, y, width, height);
    }

    static String itemKey(String item) {
        return item.strip().toLowerCase(Locale.ROOT);
    }

    static String alertKey(String item) {
        return itemKey(item)
            .replaceFirst("^enchanted book(?: bundle)? \\((.+)\\)$", "$1")
            .replaceFirst("^(.*(?: rune|the one)) [ivxlc]+$", "$1")
            .replaceFirst("^exceedingly rare ender artifact upgrade$", "ender artifact upgrade");
    }

    static String dropFromChat(String message) {
        var match = DROP.matcher(ChatFormatting.stripFormatting(message).strip());
        if (!match.find()) return null;
        return QUANTITY.matcher(match.group(1) != null ? match.group(1) : match.group(2)).replaceFirst("").strip();
    }

    static boolean isCocoonMessage(String message) {
        return COCOON.matcher(ChatFormatting.stripFormatting(message).strip()).matches();
    }

    static boolean cocoonEnabled(Slayer family) {
        return family == null
            ? SharedSlayerSettings.enabled(null, Option.COCOON, preference.cocoon())
            : Settings.enabled(family, Feature.COCOON);
    }

    public static void onChat(String message) {
        Minecraft client = Minecraft.getInstance();
        var server = client.getCurrentServer();
        if (client.level == null || server == null) return;
        String host = server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        if (!host.equals("hypixel.net") && !host.endsWith(".hypixel.net")) return;
        if (isCocoonMessage(message)) {
            Slayer family = SlayerTracker.recentPersonalSlayer(client.level);
            if (cocoonEnabled(family)) {
                cocoonAlert = new Cocoon(new Alert(client.level, "", System.nanoTime() + 4_000_000_000L), family);
            }
            return;
        }
        String item = dropFromChat(message);
        if (item != null && preference.drops().entrySet().stream()
                .anyMatch(drop -> drop.getValue() && alertKey(drop.getKey()).equals(alertKey(item)))) {
            alert = new Alert(client.level, item, System.nanoTime() + 4_000_000_000L);
        }
    }

    public static void draw(GuiGraphicsExtractor graphics, Minecraft client) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        boolean cocoon = cocoonAlert != null && isVisible(cocoonAlert.alert(), client)
            && cocoonEnabled(cocoonAlert.family());
        if (cocoon) {
            Position pos = preference.cocoonPosition();
            previewCocoon(graphics, client, pos.x(), pos.y(), width, height);
        }
        if (isVisible(alert, client)) {
            drawText(graphics, client, preference, alert.item(), width, height);
        }
    }

    private static boolean isVisible(Alert message, Minecraft client) {
        return message != null && message.world() == client.level && System.nanoTime() - message.expires() < 0;
    }

    private static String lootText(Preference style, String item) {
        String template = style.text().isBlank() ? I18n.t("loot.default") : style.text();
        return template.replace("{drop}", item);
    }

    static void drawText(GuiGraphicsExtractor graphics, Minecraft client, Preference style, String item,
                         int width, int height) {
        drawMessage(graphics, client, lootText(style, item), style.color(), style.scale(),
            style.x(), style.y(), width, height);
    }

    static void drawMessage(GuiGraphicsExtractor graphics, Minecraft client, String message, int color, float size,
                            float anchorX, float anchorY, int width, int height) {
        Component text = Component.literal(message).withStyle(ChatFormatting.BOLD);
        int textWidth = client.font.width(text);
        if (textWidth == 0 || width < 9 || height < 14) return;
        float scale = Math.min(size, Math.min((width - 8f) / textWidth, (height - 4f) / 10f));
        float halfWidth = textWidth * scale / 2;
        float halfHeight = 5 * scale;
        float x = Math.clamp(anchorX * width, halfWidth + 3, width - halfWidth - 3);
        float y = Math.clamp(anchorY * height, halfHeight + 1, height - halfHeight - 1);
        var pose = graphics.pose().pushMatrix();
        try {
            pose.translate(x - halfWidth, y - halfHeight).scale(scale, scale);
            graphics.text(client.font, text, 0, 0, color, true);
        } finally {
            pose.popMatrix();
        }
    }

    static void save(Preference next) throws IOException {
        var data = new Properties();
        data.setProperty("text", next.text());
        data.setProperty("color", Settings.hexColor(next.color()));
        data.setProperty("scale", Float.toString(next.scale()));
        data.setProperty("x", Float.toString(next.x()));
        data.setProperty("y", Float.toString(next.y()));
        data.setProperty("cocoon", Boolean.toString(next.cocoon()));
        data.setProperty("cocoon_x", Float.toString(next.cocoonPosition().x()));
        data.setProperty("cocoon_y", Float.toString(next.cocoonPosition().y()));
        int index = 0;
        for (var entry : next.drops().entrySet()) {
            data.setProperty("drop." + index, entry.getKey());
            Set<Slayer> categories = next.categories().get(entry.getKey());
            if (categories != null) {
                data.setProperty("category." + index, String.join(",", categories.stream().map(Slayer::key).toList()));
            }
            data.setProperty("enabled." + index++, entry.getValue().toString());
        }
        Settings.write(FILE, data);
        preference = new Preference(next.text(), next.color(), next.scale(), next.x(), next.y(),
            Collections.unmodifiableMap(new LinkedHashMap<>(next.drops())), Map.copyOf(next.categories()), next.cocoon(),
            next.cocoonPosition());
    }

    private static Preference load() {
        var data = Settings.read(FILE);
        var drops = new LinkedHashMap<String, Boolean>();
        var categories = new LinkedHashMap<String, Set<Slayer>>();
        for (Slayer family : Slayer.values()) {
            for (String item : PRESETS.get(family)) {
                drops.put(item, false);
                categories.computeIfAbsent(item, ignored -> EnumSet.noneOf(Slayer.class)).add(family);
            }
        }
        for (int i = 0; data.containsKey("drop." + i); i++) {
            String item = data.getProperty("drop." + i).strip();
            if (item.isEmpty()) continue;
            String matchingPreset = drops.keySet().stream().filter(name -> alertKey(name).equals(alertKey(item)))
                .findFirst().orElse(item);
            drops.put(matchingPreset, Boolean.parseBoolean(data.getProperty("enabled." + i)));
            List<String> savedCategories = List.of(data.getProperty("category." + i, "").split(","));
            for (Slayer family : Slayer.values()) {
                if (savedCategories.contains(family.key())) {
                    categories.computeIfAbsent(matchingPreset, ignored -> EnumSet.noneOf(Slayer.class)).add(family);
                }
            }
        }
        categories.replaceAll((item, families) -> Set.copyOf(families));
        String text = data.getProperty("text", "");
        int color = Settings.parseColor(data.getProperty("color", ""));
        float lootX = number(data, "x", 0.5f, 0, 1);
        float lootY = number(data, "y", 0.35f, 0, 1);
        float defaultCocoonY = lootY + (lootY <= .5f ? .14f : -.14f);
        var cocoonPos = new Position(number(data, "cocoon_x", lootX, 0, 1),
            number(data, "cocoon_y", defaultCocoonY, 0, 1));
        return new Preference(text, color == 0 ? 0xFFFFD889 : color,
            number(data, "scale", 2f, MIN_SCALE, MAX_SCALE), lootX, lootY,
            Collections.unmodifiableMap(drops), Map.copyOf(categories),
            Boolean.parseBoolean(data.getProperty("cocoon", "true")), cocoonPos);
    }

    static float number(Properties data, String key, float fallback, float min, float max) {
        try {
            float value = Float.parseFloat(data.getProperty(key, ""));
            return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
