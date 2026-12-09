package wolfslayer;

import java.io.IOException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

final class ColorScreen extends Screen {
    private record Preset(String name, int rgb) {}
    private static final Preset[] PRESETS = {
        new Preset("color.yellow", 0xFFD75E), new Preset("color.orange", 0xFF9933),
        new Preset("color.red", 0xFF4545), new Preset("color.pink", 0xFF70CA),
        new Preset("color.purple", 0xAA70FF), new Preset("color.blue", 0x5599FF),
        new Preset("color.cyan", 0x37E5FA), new Preset("color.green", 0x68F06B)
    };

    private final Screen parent;
    private final Slayer family;
    private final boolean health;
    private String draft;
    private String error = "";
    private Button saveButton;

    ColorScreen(Screen parent, Slayer family, boolean health) {
        super(Component.literal(family.title() + " · " + I18n.t(health ? "health.color" : "target.color")));
        this.parent = parent;
        this.family = family;
        this.health = health;
        draft = Settings.hexColor(health ? HealthOverlay.color(family) : Settings.highlightColor(family));
    }

    @Override
    protected void init() {
        int center = width / 2;
        EditBox hex = addRenderableWidget(new EditBox(font, center - 60, 33, 95, 20,
            Component.literal(I18n.t("color.hex"))));
        hex.setMaxLength(7);
        hex.setValue(draft);
        hex.setResponder(value -> {
            draft = value;
            error = "";
            saveButton.active = Settings.parseColor(draft) != 0;
        });

        for (int i = 0; i < PRESETS.length; i++) {
            Preset preset = PRESETS[i];
            Button button = Button.builder(Component.literal("■").withColor(preset.rgb()),
                    ignored -> hex.setValue(Settings.hexColor(preset.rgb())))
                .bounds(center - 100 + i * 25, 68, 23, 19).build();
            button.setTooltip(Tooltip.create(Component.literal(I18n.t(preset.name()))));
            addRenderableWidget(button);
        }

        saveButton = addRenderableWidget(Button.builder(Component.literal(I18n.t("action.save")), ignored -> save())
            .bounds(center - 104, height - 33, 100, 20).build());
        saveButton.active = Settings.parseColor(draft) != 0;
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.cancel")), ignored -> onClose())
            .bounds(center + 4, height - 33, 100, 20).build());
        setInitialFocus(hex);
    }

    private void save() {
        int color = Settings.parseColor(draft);
        if (color == 0) return;
        try {
            if (health) HealthOverlay.setColor(family, color);
            else Settings.setHighlightColor(family, color);
            onClose();
        } catch (IOException | SecurityException ex) {
            error = I18n.t("color.error");
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save overlay color", ex);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int center = width / 2;
        graphics.centeredText(font, getTitle(), center, 14, 0xFFFFFFFF);
        int color = Settings.parseColor(draft);
        if (color != 0) {
            graphics.fill(center + 40, 33, center + 61, 53, 0xFFE0E0E0);
            graphics.fill(center + 41, 34, center + 60, 52, color);
        }
        String status = error.isEmpty() && color == 0 ? I18n.t("color.prompt") : error;
        if (!status.isEmpty()) graphics.centeredText(font, status, center, height - 48, 0xFFFF7777);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
