package wolfslayer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

public final class DropAlerts {
    static final String DEFAULT_TEXT = "Butin : {drop} !";
    static final float MIN_SCALE = 0.75f;
    static final float MAX_SCALE = 3.5f;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("all-slayer-drop-alerts.properties");
    private static final Pattern DROP = Pattern.compile(
        "^(?:(?:VERY |CRAZY )?RARE DROP|PRAY TO RNGESUS|RNGESUS INCARNATE)!\\s+"
            + "(?:\\(((?:[^()]|\\([^()]*\\))+)\\)|(.+?)(?=\\s+\\((?:[+✯]|RNGesus Meter Reward)|$))",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern QUANTITY = Pattern.compile("(?i)^\\d+\\s*x\\s+");
    private static final String[] PRESETS = {
        "Warden Heart", "Shard of the Shredded", "Scythe Blade", "Smite VII", "Severed Hand",
        "Digested Mosquito", "Tarantula Talisman", "Fly Swatter", "Bane of Arthropods VII", "Wasp's Nest",
        "Overflux Capacitor", "Red Claw Egg", "Couture Rune I", "Grizzly Salmon", "Furball",
        "Judgement Core", "Pocket Espresso Machine", "Null Atom", "Ender Artifact Upgrade", "Etherwarp Merger",
        "High Class Archfiend Dice", "Apex Dragon Horn", "Duplex I", "Fatal Tempo I",
        "Unfanged Vampire Part", "The One IV", "McGrubber's Burger", "Scavenged Emerald Hammer"
    };

    record Preference(String text, int color, float scale, float x, float y, Map<String, Boolean> drops) {}
    private record Alert(ClientLevel world, String item, long expires) {}
    private static Preference preference = load();
    private static Alert alert;

    private DropAlerts() {}

    static Preference preference() {
        return preference;
    }

    static String itemKey(String item) {
        return item.strip().toLowerCase(Locale.ROOT);
    }

    static String dropFromChat(String message) {
        var match = DROP.matcher(ChatFormatting.stripFormatting(message).strip());
        if (!match.find()) return null;
        return QUANTITY.matcher(match.group(1) != null ? match.group(1) : match.group(2)).replaceFirst("").strip();
    }

    public static void onChat(String message) {
        if (preference.drops().isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        var server = client.getCurrentServer();
        if (client.level == null || server == null) return;
        String host = server.ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        if (!host.equals("hypixel.net") && !host.endsWith(".hypixel.net")) return;
        String item = dropFromChat(message);
        if (item != null && preference.drops().entrySet().stream()
                .anyMatch(drop -> drop.getValue() && itemKey(drop.getKey()).equals(itemKey(item)))) {
            alert = new Alert(client.level, item, System.nanoTime() + 4_000_000_000L);
        }
    }

    public static void draw(GuiGraphicsExtractor graphics, Minecraft client) {
        if (alert != null && alert.world() == client.level && System.nanoTime() - alert.expires() < 0) {
            drawText(graphics, client, preference, alert.item(), graphics.guiWidth(), graphics.guiHeight());
        }
    }

    static void drawText(GuiGraphicsExtractor graphics, Minecraft client, Preference style, String item,
                         int width, int height) {
        drawMessage(graphics, client, style.text().replace("{drop}", item), style.color(), style.scale(),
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
        int index = 0;
        for (var entry : next.drops().entrySet()) {
            data.setProperty("drop." + index, entry.getKey());
            data.setProperty("enabled." + index++, entry.getValue().toString());
        }
        Settings.write(FILE, data);
        preference = new Preference(next.text(), next.color(), next.scale(), next.x(), next.y(),
            Collections.unmodifiableMap(new LinkedHashMap<>(next.drops())));
    }

    private static Preference load() {
        var data = Settings.read(FILE);
        var drops = new LinkedHashMap<String, Boolean>();
        for (String item : PRESETS) drops.put(item, false);
        for (int i = 0; data.containsKey("drop." + i); i++) {
            String item = data.getProperty("drop." + i).strip();
            if (!item.isEmpty()) drops.put(item, Boolean.parseBoolean(data.getProperty("enabled." + i)));
        }
        String text = data.getProperty("text", DEFAULT_TEXT);
        int color = Settings.parseColor(data.getProperty("color", ""));
        return new Preference(text.isBlank() ? DEFAULT_TEXT : text, color == 0 ? 0xFFFFD889 : color,
            number(data, "scale", 2f, MIN_SCALE, MAX_SCALE), number(data, "x", 0.5f, 0, 1),
            number(data, "y", 0.35f, 0, 1), Collections.unmodifiableMap(drops));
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
