package wolfslayer;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class DropSettingsScreen extends Screen {
    private final Screen parent;
    private final Slayer family;
    private final LinkedHashMap<String, Boolean> drops = new LinkedHashMap<>(DropAlerts.preference().drops());
    private final LinkedHashMap<String, Set<Slayer>> categories = new LinkedHashMap<>(DropAlerts.preference().categories());
    private String text = DropAlerts.preference().text();
    private String hex = Settings.hexColor(DropAlerts.preference().color());
    private float scale = DropAlerts.preference().scale();
    private float x = DropAlerts.preference().x();
    private float y = DropAlerts.preference().y();
    private boolean cocoon = DropAlerts.preference().cocoon();
    private String error = "";

    DropSettingsScreen(Screen parent, Slayer family) {
        super(Component.literal(I18n.t("loot.title")));
        this.parent = parent;
        this.family = family;
    }

    @Override
    protected void init() {
        int w = Math.min(290, width - 24);
        int left = (width - w) / 2;
        EditBox message = field(I18n.t("loot.text"), text, 90, left, 42, w);
        message.setHint(Component.literal(I18n.t("loot.default")));
        message.setResponder(value -> { text = value; error = ""; });
        field(I18n.t("color.hex_label"), hex, 7, left, 79, 78).setResponder(value -> { hex = value; error = ""; });
        double initial = (scale - DropAlerts.MIN_SCALE) / (DropAlerts.MAX_SCALE - DropAlerts.MIN_SCALE);
        addRenderableWidget(new AbstractSliderButton(left + 86, 79, w - 86, 20, sizeLabel(), initial) {
            @Override
            protected void updateMessage() { setMessage(sizeLabel()); }
            @Override
            protected void applyValue() {
                scale = (float) (DropAlerts.MIN_SCALE + value * (DropAlerts.MAX_SCALE - DropAlerts.MIN_SCALE));
            }
        });
        addRenderableWidget(Button.builder(Component.literal(I18n.t("loot.choose")), ignored ->
            minecraft.gui.setScreen(new DropListScreen(this, family, drops, categories))).bounds(left, 110, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("loot.move")), ignored -> editPosition())
            .bounds(left, 136, w, 20).build());
        addRenderableWidget(Button.builder(cocoonLabel(), button -> {
            cocoon = !cocoon;
            button.setMessage(cocoonLabel());
        }).bounds(left, 162, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.save")), ignored -> save())
            .bounds(width / 2 - 104, height - 31, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.cancel")), ignored -> onClose())
            .bounds(width / 2 + 4, height - 31, 100, 20).build());
    }

    private EditBox field(String label, String value, int max, int left, int y, int width) {
        EditBox field = addRenderableWidget(new EditBox(font, left, y, width, 20, Component.literal(label)));
        field.setMaxLength(max);
        field.setValue(value);
        return field;
    }

    private Component sizeLabel() {
        return Component.literal(I18n.t("loot.size") + Math.round(scale * 100) + " %");
    }

    private Component cocoonLabel() {
        return Component.literal(I18n.t("cocoon.toggle") + " · " + I18n.t(cocoon ? "toggle.on" : "toggle.off"));
    }

    private DropAlerts.Preference draft() {
        int color = Settings.parseColor(hex);
        if (color == 0) {
            error = I18n.t("loot.invalid");
            return null;
        }
        return new DropAlerts.Preference(text.strip(), color, scale, x, y, drops, categories, cocoon);
    }

    private void editPosition() {
        var style = draft();
        if (style == null) return;
        minecraft.gui.setScreen(new OverlayPositionScreen(this, I18n.t("loot.position"), x, y,
            (graphics, client, px, py, w, h) -> DropAlerts.drawText(graphics, client,
                new DropAlerts.Preference(style.text(), style.color(), style.scale(), px, py, drops, categories, cocoon),
                "Overflux Capacitor", w, h),
            (px, py) -> { x = px; y = py; }));
    }

    private void save() {
        var style = draft();
        if (style == null) return;
        try {
            DropAlerts.save(style);
            onClose();
        } catch (IOException | SecurityException ex) {
            error = I18n.t("loot.save_error");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int left = (width - Math.min(290, width - 24)) / 2;
        graphics.centeredText(font, getTitle(), width / 2, 13, 0xFFFFFFFF);
        graphics.text(font, I18n.t("loot.help"), left, 30, 0xFFD8D8D8, true);
        graphics.text(font, I18n.t("color.field"), left, 68, 0xFFD8D8D8, true);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 47, 0xFFFF7777);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
