package wolfslayer;

import java.io.IOException;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class LanguageScreen extends Screen {
    private final Screen parent;
    private final Supplier<Screen> rebuild;
    private String error = "";

    LanguageScreen(Screen parent) {
        this(parent, () -> parent);
    }

    LanguageScreen(Screen parent, Supplier<Screen> rebuild) {
        super(Component.literal(I18n.t("language.title")));
        this.parent = parent;
        this.rebuild = rebuild;
    }

    @Override
    protected void init() {
        int y = 41;
        for (I18n.Mode mode : I18n.Mode.values()) {
            String label = switch (mode) {
                case ENGLISH -> "English";
                case FRENCH -> "Français";
                case MINECRAFT -> I18n.t("language.auto");
            };
            boolean selected = mode == I18n.mode();
            var title = Component.literal((selected ? "✓  " : "") + label)
                .withColor(selected ? 0x83DFCD : 0xFFFFFF);
            addRenderableWidget(Button.builder(title, ignored -> select(mode))
                .bounds((width - 166) / 2, y, 166, 20).build());
            y += 25;
        }
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.cancel")), ignored -> onClose())
            .bounds((width - 100) / 2, height - 31, 100, 20).build());
    }

    private void select(I18n.Mode mode) {
        try {
            I18n.setMode(mode);
            minecraft.gui.setScreen(rebuild.get());
        } catch (IOException | SecurityException ex) {
            error = I18n.t("language.error");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 18, 0xFFFFFFFF);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 46, 0xFFFF7777);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
