package wolfslayer;

import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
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
    private final Slayer family;
    private final EnumMap<Feature, Button> buttons = new EnumMap<>(Feature.class);
    private Button colorButton;
    private AbstractSliderButton thicknessSlider;
    private int lineThickness;
    private String saveError = "";
    private boolean categoriesOpen;
    private boolean sidebar;
    private int panelLeft;
    private int panelWidth;
    private int optionsLeft;

    SettingsScreen(Screen parent, Slayer family) {
        super(Component.literal("All-Slayer-Mod"));
        this.parent = parent;
        this.family = family;
        lineThickness = Settings.lineThickness(family);
    }

    @Override
    protected void init() {
        buttons.clear();
        sidebar = width >= 380 && height >= 236;
        panelWidth = Math.min(570, width - 24);
        panelLeft = (width - panelWidth) / 2;
        optionsLeft = sidebar ? panelLeft + 116 : panelLeft;
        int optionsWidth = panelWidth - (optionsLeft - panelLeft);
        int menuWidth = Math.min(232, width - 24);
        int menuLeft = (width - menuWidth) / 2;
        if (sidebar) {
            categoriesOpen = false;
            addCategories(panelLeft, 104);
            addRenderableWidget(Button.builder(Component.literal("Liste des joueurs"),
                ignored -> minecraft.gui.setScreen(new WhitelistScreen(this)))
                .bounds(panelLeft, 188, 104, 20).build());
        } else {
            Button categories = addRenderableWidget(Button.builder(
                Component.literal("Catégorie · " + family.title + (categoriesOpen ? "  ▴" : "  ▾")), ignored -> {
                    categoriesOpen = !categoriesOpen;
                    rebuildWidgets();
                }).bounds(menuLeft, 33, menuWidth, 20).build());
            if (categoriesOpen) {
                addCategories(menuLeft, menuWidth);
                setInitialFocus(categories);
                return;
            }
        }

        int columns = sidebar || height < 360 ? 2 : 1;
        int buttonWidth = Math.min(232, (optionsWidth - (columns - 1) * 8) / columns);
        int layoutWidth = columns * buttonWidth + (columns - 1) * 8;
        int left = optionsLeft + (optionsWidth - layoutWidth) / 2;
        List<Feature> features = family == Slayer.WOLF
            ? List.of(Feature.TRACKING, Feature.HUD, Feature.HIGHLIGHT, Feature.DIRECTION,
                Feature.NAME, Feature.GHOST, Feature.TELEPORT, Feature.VOLLEY, Feature.HEALTH, Feature.MECHANICS)
            : List.of(Feature.TRACKING, Feature.HUD, Feature.DIRECTION, Feature.HEALTH, Feature.MECHANICS);
        int rows = (features.size() + (sidebar ? 2 : 3) + columns - 1) / columns;
        int spacing = Math.max(19, Math.min(24, (height - 109) / rows));
        for (int i = 0; i < features.size(); i++) {
            Feature feature = features.get(i);
            Button button = Button.builder(label(feature), ignored -> change(feature))
                .bounds(left + i % columns * (buttonWidth + 8), 60 + i / columns * spacing, buttonWidth, 18)
                .build();
            button.setTooltip(Tooltip.create(Component.literal(feature.help)));
            buttons.put(feature, addRenderableWidget(button));
        }
        int colorIndex = features.size();
        colorButton = addRenderableWidget(Button.builder(Component.empty(),
                ignored -> minecraft.gui.setScreen(new ColorScreen(this, family)))
            .bounds(left + colorIndex % columns * (buttonWidth + 8),
                60 + colorIndex / columns * spacing, buttonWidth, 18)
            .build());
        int sliderIndex = colorIndex + 1;
        thicknessSlider = addRenderableWidget(createThicknessSlider(
            left + sliderIndex % columns * (buttonWidth + 8),
            60 + sliderIndex / columns * spacing, buttonWidth));
        int whitelistIndex = sliderIndex + 1;
        if (!sidebar) {
            addRenderableWidget(Button.builder(Component.literal("Liste des joueurs"),
                    ignored -> minecraft.gui.setScreen(new WhitelistScreen(this)))
                .bounds(left + whitelistIndex % columns * (buttonWidth + 8),
                    60 + whitelistIndex / columns * spacing, buttonWidth, 18)
                .build());
        }
        int footerWidth = Math.min(110, (width - 26) / 3);
        int footerLeft = (width - footerWidth * 3 - 10) / 2;
        addRenderableWidget(Button.builder(Component.literal("Alertes de butin"), ignored ->
            minecraft.gui.setScreen(new DropSettingsScreen(this)))
            .bounds(footerLeft, height - 33, footerWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Position des PV"), ignored -> editHealthPosition())
            .bounds(footerLeft + footerWidth + 5, height - 33, footerWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
            .bounds(footerLeft + (footerWidth + 5) * 2, height - 33, footerWidth, 20).build());
        refresh();
    }

    private void editHealthPosition() {
        minecraft.gui.setScreen(new OverlayPositionScreen(this, "Position des PV du boss",
            HealthOverlay.x(), HealthOverlay.y(),
            (graphics, client, x, y, w, h) -> HealthOverlay.drawHealth(graphics, client, family, "12.5M", x, y, w, h),
            (x, y) -> {
                try {
                    HealthOverlay.save(x, y);
                    saveError = "";
                } catch (IOException | SecurityException ex) {
                    saveError = "Impossible d’enregistrer la position des PV.";
                }
            }));
    }

    private void addCategories(int left, int menuWidth) {
        Slayer[] families = Slayer.values();
        int columns = !sidebar && height < 210 ? 2 : 1;
        int gap = 4;
        int buttonWidth = (menuWidth - (columns - 1) * gap) / columns;
        for (int i = 0; i < families.length; i++) {
            Slayer category = families[i];
            Component label = Component.literal((category == family ? "✓  " : "") + category.title);
            if (category == family) label = label.copy().withColor(0xFFD889);
            addRenderableWidget(Button.builder(label, ignored -> selectCategory(category))
                .bounds(left + i % columns * (buttonWidth + gap), 55 + i / columns * 21, buttonWidth, 20)
                .build());
        }
    }

    private void selectCategory(Slayer category) {
        if (category == family) {
            categoriesOpen = false;
            rebuildWidgets();
        } else if (saveThickness()) {
            minecraft.gui.setScreen(new SettingsScreen(parent, category));
        }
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
            Settings.toggle(family, feature);
            if (family == Slayer.WOLF) Tracker.settingsChanged(feature);
            if (feature == Feature.TRACKING) SlayerTracker.settingsChanged(family);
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
            button.active = feature == Feature.TRACKING || Settings.enabled(family, Feature.TRACKING);
        });
        int color = Settings.highlightColor(family);
        colorButton.setMessage(Component.literal("Couleur : ")
            .append(Component.literal(Settings.hexColor(color)).withColor(color & 0xFFFFFF)));
        colorButton.active = Settings.enabled(family, Feature.TRACKING);
        thicknessSlider.active = Settings.enabled(family, Feature.TRACKING) && Settings.enabled(family, Feature.DIRECTION);
    }

    private Component label(Feature feature) {
        String title = feature == Feature.HIGHLIGHT ? "Coloration du Wolf T5" : feature.title;
        return Component.literal(title + " : " + (Settings.enabled(family, feature) ? "Oui" : "Non"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 14, 0xFFFFFFFF);
        if (sidebar) {
            graphics.text(font, "Catégories", panelLeft + 2, 39, 0xFFFFD889, true);
            graphics.text(font, family.title, optionsLeft + 2, 39, 0xFFFFFFFF, true);
            graphics.fill(optionsLeft - 7, 37, optionsLeft - 6, Math.min(208, height - 33), 0x667F858F);
            int width = panelLeft + panelWidth;
            graphics.fill(optionsLeft + 1, 53, width, 54, 0x487F858F);
        }
        if (!saveError.isEmpty()) {
            graphics.centeredText(font, saveError, width / 2, height - 49, 0xFFFF7777);
        }
    }

    @Override
    public void onClose() {
        if (categoriesOpen) {
            categoriesOpen = false;
            rebuildWidgets();
        } else if (saveThickness()) {
            minecraft.gui.setScreen(parent);
        }
    }

    private boolean saveThickness() {
        try {
            Settings.setLineThickness(family, lineThickness);
            saveError = "";
            return true;
        } catch (IOException | SecurityException error) {
            saveError = "Impossible d’enregistrer l’épaisseur.";
            LoggerFactory.getLogger("WolfSlayerPossession").warn("Could not save line thickness", error);
            return false;
        }
    }
}
