package wolfslayer;

import java.io.IOException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import wolfslayer.Settings.Feature;

final class CombatOptionsScreen extends Screen {
    private final Screen parent;
    private final Slayer slayer;
    private String error = "";

    CombatOptionsScreen(Screen parent, Slayer slayer) {
        super(Component.literal(slayer.title() + " · " + I18n.t("section.combat_options")));
        this.parent = parent;
        this.slayer = slayer;
    }

    @Override
    protected void init() {
        var features = Feature.combatFor(slayer);
        int w = Math.min(290, width - 16);
        int left = (width - w) / 2;
        int step = Math.min(23, Math.max(19, (height - 65) / features.size()));
        for (int i = 0; i < features.size(); i++) {
            Feature feature = features.get(i);
            addRenderableWidget(Button.builder(label(feature, w), button -> change(button, feature, w))
                .bounds(left, 29 + i * step, w, step - 2).build());
        }
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.done")), ignored -> onClose())
            .bounds(width / 2 - 60, height - 23, 120, 20).build());
    }

    private Component label(Feature feature, int width) {
        boolean enabled = Settings.enabled(slayer, feature);
        String state = I18n.t(enabled ? "mechanic.on" : "mechanic.off");
        String title = font.plainSubstrByWidth(feature.title(), Math.max(0, width - font.width(state) - 25));
        return Component.literal(title + " · ").append(Component.literal(state).withColor(enabled ? 0x83DFCD : 0xFFAAAA));
    }

    private void change(Button button, Feature feature, int width) {
        try {
            Settings.toggle(slayer, feature);
            error = "";
            button.setMessage(label(feature, width));
        } catch (IOException | SecurityException ex) {
            error = I18n.t("settings.error");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 10, 0xFFFFFFFF);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 34, 0xFFFF7777);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
