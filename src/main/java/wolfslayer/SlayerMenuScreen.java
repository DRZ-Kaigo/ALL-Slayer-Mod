package wolfslayer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class SlayerMenuScreen extends Screen {
    private final Screen parent;

    SlayerMenuScreen(Screen parent) {
        super(Component.literal("All-Slayer-Mod"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(140, (width - 30) / 2);
        Slayer[] families = Slayer.values();
        for (int i = 0; i < families.length; i++) {
            Slayer family = families[i];
            int x = i % 2 == 0 ? width / 2 - buttonWidth - 4 : width / 2 + 4;
            addRenderableWidget(Button.builder(Component.literal(family.title), ignored ->
                minecraft.gui.setScreen(new SettingsScreen(this, family)))
                .bounds(x, 35 + (i / 2) * 24, buttonWidth, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Liste commune des joueurs"), ignored ->
            minecraft.gui.setScreen(new WhitelistScreen(this, Slayer.WOLF)))
            .bounds((width - 180) / 2, 111, 180, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
            .bounds((width - 120) / 2, height - 33, 120, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 14, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
