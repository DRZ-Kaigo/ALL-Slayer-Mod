package wolfslayer;

import java.io.IOException;
import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;
import wolfslayer.Settings.Feature;

final class SettingsScreen extends Screen {
    private final Screen parent;
    private final EnumMap<Feature, Button> buttons = new EnumMap<>(Feature.class);
    private Button colorButton;
    private AbstractSliderButton thicknessSlider;
    private int lineThickness = Settings.lineThickness();
    private String saveError = "";

    SettingsScreen(Screen parent) {
        super(Component.literal("Wolf Slayer Possession"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        buttons.clear();
        int columns = width >= 390 || height < 280 ? 2 : 1;
        int buttonWidth = Math.min(232, (width - 24 - (columns - 1) * 8) / columns);
        int layoutWidth = columns * buttonWidth + (columns - 1) * 8;
        int left = (width - layoutWidth) / 2;
        Feature[] features = Feature.values();
        int rows = (features.length + 3 + columns - 1) / columns;
        int spacing = Math.max(19, Math.min(24, (height - 76) / rows));
        for (int i = 0; i < features.length; i++) {
            Feature feature = features[i];
            Button button = Button.builder(label(feature), ignored -> change(feature))
                .bounds(left + i % columns * (buttonWidth + 8), 36 + i / columns * spacing, buttonWidth, 18)
                .build();
            button.setTooltip(Tooltip.create(Component.literal(feature.help)));
            buttons.put(feature, addRenderableWidget(button));
        }
        int colorIndex = features.length;
        colorButton = addRenderableWidget(Button.builder(Component.empty(),
                ignored -> minecraft.gui.setScreen(new ColorScreen(this)))
            .bounds(left + colorIndex % columns * (buttonWidth + 8),
                36 + colorIndex / columns * spacing, buttonWidth, 18)
            .build());
        int sliderIndex = colorIndex + 1;
        thicknessSlider = addRenderableWidget(createThicknessSlider(
            left + sliderIndex % columns * (buttonWidth + 8),
            36 + sliderIndex / columns * spacing, buttonWidth));
        int whitelistIndex = sliderIndex + 1;
        addRenderableWidget(Button.builder(Component.literal("Liste blanche"),
                ignored -> minecraft.gui.setScreen(new WhitelistScreen(this)))
            .bounds(left + whitelistIndex % columns * (buttonWidth + 8),
                36 + whitelistIndex / columns * spacing, buttonWidth, 18)
            .build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
            .bounds((width - 120) / 2, height - 33, 120, 20).build());
        refresh();
    }

    private AbstractSliderButton createThicknessSlider(int x, int y, int width) {
        int min = Settings.MIN_LINE_THICKNESS;
        int range = Settings.MAX_LINE_THICKNESS - min;
        Component initialLabel = thicknessLabel();
        double initialValue = (lineThickness - min) / (double) range;
        var slider = new AbstractSliderButton(x, y, width, 18, initialLabel, initialValue) {
            @Override
            protected void updateMessage() {
                setMessage(thicknessLabel());
            }

            @Override
            protected void applyValue() {
                lineThickness = min + (int) Math.round(value * range);
            }
        };
        slider.setTooltip(Tooltip.create(Component.literal("Épaisseur de la ligne du réticule vers le boss.")));
        return slider;
    }

    private Component thicknessLabel() {
        return Component.literal("Épaisseur : " + lineThickness);
    }

    private void change(Feature feature) {
        try {
            Settings.toggle(feature);
            Tracker.settingsChanged(feature);
            saveError = "";
        } catch (IOException | SecurityException error) {
            saveError = "Impossible d’enregistrer la configuration.";
            LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save settings", error);
        }
        refresh();
    }

    private void refresh() {
        buttons.forEach((feature, button) -> {
            button.setMessage(label(feature));
            button.active = feature == Feature.TRACKING || Settings.enabled(Feature.TRACKING);
        });
        int color = Settings.highlightColor();
        colorButton.setMessage(Component.literal("Couleur : ")
            .append(Component.literal(Settings.hexColor(color)).withColor(color & 0xFFFFFF)));
        colorButton.active = Settings.enabled(Feature.TRACKING)
            && (Settings.enabled(Feature.HIGHLIGHT) || Settings.enabled(Feature.DIRECTION));
        thicknessSlider.active = Settings.enabled(Feature.TRACKING) && Settings.enabled(Feature.DIRECTION);
    }

    private static Component label(Feature feature) {
        return Component.literal(feature.title + " : " + (Settings.enabled(feature) ? "Oui" : "Non"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 14, 0xFFFFFFFF);
        if (!saveError.isEmpty()) {
            graphics.centeredText(font, saveError, width / 2, height - 49, 0xFFFF7777);
        }
    }

    @Override
    public void onClose() {
        try {
            Settings.setLineThickness(lineThickness);
            minecraft.gui.setScreen(parent);
        } catch (IOException | SecurityException error) {
            saveError = "Impossible d’enregistrer l’épaisseur.";
            LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save line thickness", error);
        }
    }
}
