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
    private static final ColorScreen.Preset[] PRESETS = new ColorScreen.Preset[]{
        new ColorScreen.Preset("Jaune", 16766814),
        new ColorScreen.Preset("Orange", 16750899),
        new ColorScreen.Preset("Rouge", 16729413),
        new ColorScreen.Preset("Rose", 16740554),
        new ColorScreen.Preset("Violet", 11170047),
        new ColorScreen.Preset("Bleu", 5609983),
        new ColorScreen.Preset("Cyan", 3663354),
        new ColorScreen.Preset("Vert", 6877291)
    };
    private final Screen parent;
    private String draft = Settings.hexColor(Settings.highlightColor());
    private String error = "";
    private Button saveButton;

    ColorScreen(Screen screen) {
        super(Component.literal("Couleur du loup possédé"));
        this.parent = screen;
    }

    protected void init() {
        int i = this.width / 2;
        EditBox editbox = (EditBox)this.addRenderableWidget(new EditBox(this.font, i - 60, 33, 95, 20, Component.literal("Code hexadécimal")));
        editbox.setMaxLength(7);
        editbox.setValue(this.draft);
        editbox.setResponder(s -> {
            this.draft = s;
            this.error = "";
            this.saveButton.active = Settings.parseColor(this.draft) != 0;
        });

        for (int j = 0; j < PRESETS.length; j++) {
            ColorScreen.Preset colorscreen$preset = PRESETS[j];
            Button button = Button.builder(
                    Component.literal("■").withColor(colorscreen$preset.rgb()), button1 -> editbox.setValue(Settings.hexColor(colorscreen$preset.rgb()))
                )
                .bounds(i - 100 + j * 25, 68, 23, 19)
                .build();
            button.setTooltip(Tooltip.create(Component.literal(colorscreen$preset.name())));
            this.addRenderableWidget(button);
        }

        this.saveButton = (Button)this.addRenderableWidget(
            Button.builder(Component.literal("Enregistrer"), button1 -> this.save()).bounds(i - 104, this.height - 33, 100, 20).build()
        );
        this.saveButton.active = Settings.parseColor(this.draft) != 0;
        this.addRenderableWidget(
            Button.builder(Component.translatable("gui.cancel"), button1 -> this.onClose()).bounds(i + 4, this.height - 33, 100, 20).build()
        );
        this.setInitialFocus(editbox);
    }

    private void save() {
        int i = Settings.parseColor(this.draft);
        if (i != 0) {
            try {
                Settings.setHighlightColor(i);
                this.onClose();
            } catch (IOException | SecurityException ioexception) {
                this.error = "Impossible d’enregistrer la couleur.";
                LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save highlight color", ioexception);
            }
        }
    }

    public void extractRenderState(GuiGraphicsExtractor guigraphicsextractor, int i, int j, float f) {
        super.extractRenderState(guigraphicsextractor, i, j, f);
        int k = this.width / 2;
        guigraphicsextractor.centeredText(this.font, this.getTitle(), k, 14, -1);
        int l = Settings.parseColor(this.draft);
        if (l != 0) {
            guigraphicsextractor.fill(k + 40, 33, k + 61, 53, -2039584);
            guigraphicsextractor.fill(k + 41, 34, k + 60, 52, l);
        }

        String s = this.error.isEmpty() && l == 0 ? "Entre six chiffres hexadécimaux." : this.error;
        if (!s.isEmpty()) {
            guigraphicsextractor.centeredText(this.font, s, k, this.height - 48, -34953);
        }
    }

    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    private record Preset(String name, int rgb) {
    }
}
