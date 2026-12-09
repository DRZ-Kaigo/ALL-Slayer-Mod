package wolfslayer;

import net.minecraft.client.Minecraft;

public final class SlayerCommand {
    private static boolean openRequested;

    private SlayerCommand() {}

    public static boolean handle(String command) {
        if (!"asm".equalsIgnoreCase(command.strip())) return false;
        openRequested = true;
        return true;
    }

    public static void openIfRequested(Minecraft client) {
        if (!openRequested) return;
        openRequested = false;
        if (client.level != null) client.gui.setScreen(new SettingsScreen(null, Slayer.WOLF));
    }
}
