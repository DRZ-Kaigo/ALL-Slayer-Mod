package wolfslayer;

import java.io.IOException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import wolfslayer.Settings.Feature;
import wolfslayer.SharedSlayerSettings.Option;

final class GeneralSettingsScreen extends Screen {
    private final Screen parent;
    private boolean health = SharedSlayerSettings.enabled(null, Option.HEALTH, Settings.enabled(Slayer.WOLF, Feature.HEALTH));
    private boolean cocoon = SharedSlayerSettings.enabled(null, Option.COCOON, DropAlerts.preference().cocoon());
    private int thickness = SharedSlayerSettings.thickness(null, Settings.lineThickness(Slayer.WOLF));
    private String error = "";

    GeneralSettingsScreen(Screen parent) {
        super(Component.literal(I18n.t("general.title")));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = Math.min(300, width - 24);
        int left = (width - w) / 2;
        addRenderableWidget(Button.builder(toggleLabel(Feature.HEALTH, health), button -> {
            health = !health;
            button.setMessage(toggleLabel(Feature.HEALTH, health));
        }).bounds(left, 58, w, 20).build());
        addRenderableWidget(Button.builder(toggleLabel(Feature.COCOON, cocoon), button -> {
            cocoon = !cocoon;
            button.setMessage(toggleLabel(Feature.COCOON, cocoon));
        }).bounds(left, 86, w, 20).build());
        int min = Settings.MIN_LINE_THICKNESS;
        int range = Settings.MAX_LINE_THICKNESS - min;
        addRenderableWidget(new AbstractSliderButton(left, 114, w, 20, thicknessLabel(),
            (thickness - min) / (double) range) {
            @Override
            protected void updateMessage() { setMessage(thicknessLabel()); }

            @Override
            protected void applyValue() { thickness = min + (int) Math.round(value * range); }
        });
        addRenderableWidget(Button.builder(Component.literal(I18n.t("general.apply")), ignored -> apply())
            .bounds(width / 2 - 115, height - 31, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.cancel")), ignored -> onClose())
            .bounds(width / 2 + 11, height - 31, 104, 20).build());
    }

    private Component toggleLabel(Feature feature, boolean enabled) {
        return Component.literal(feature.title() + " · " + I18n.t(enabled ? "toggle.on" : "toggle.off"));
    }

    private Component thicknessLabel() {
        return Component.literal(I18n.t("line.thickness") + " · " + thickness + " px");
    }

    private void apply() {
        try {
            SharedSlayerSettings.applyToAll(health, cocoon, thickness);
            if (parent instanceof SettingsScreen settings) settings.reloadSharedSettings();
            onClose();
        } catch (IOException | SecurityException ex) {
            error = I18n.t("settings.error");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 15, 0xFFFFFFFF);
        graphics.centeredText(font, I18n.t("general.warning"), width / 2, 34, 0xFFD8D8D8);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 46, 0xFFFF7777);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
