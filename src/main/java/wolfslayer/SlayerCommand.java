package wolfslayer;

import net.minecraft.client.Minecraft;

public final class SlayerCommand {
    private static boolean openRequested;
    private static boolean classicRequested;

    private SlayerCommand() {}

    public static boolean handle(String command) {
        String normalized = command.strip();
        boolean classic = "asm classic".equalsIgnoreCase(normalized);
        if (!classic && !"asm".equalsIgnoreCase(normalized)) return false;
        classicRequested = classic;
        openRequested = true;
        return true;
    }

    public static void openIfRequested(Minecraft client) {
        if (!openRequested) return;
        openRequested = false;
        if (client.level != null) {
            client.gui.setScreen(classicRequested ? new SettingsScreen(null, Slayer.WOLF) : MoulSettings.open(null));
        }
    }
}
