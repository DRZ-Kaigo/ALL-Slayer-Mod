package wolfslayer;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;
import wolfslayer.Settings.Feature;

final class SettingsScreen extends Screen {
    private static final int PANEL = 0xF6171D23;
    private static final int NAV = 0xFF202A30;
    private static final int ACCENT = 0xFF83DFCD;
    private static final int SECONDARY = 0xFFBAC9D0;
    private static final int ROW_HEIGHT = 31;
    private static final int FIRST_ROW = 74;
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final List<Feature> COMMON = List.of(Feature.TRACKING, Feature.HUD, Feature.DIRECTION,
        Feature.HEALTH, Feature.MECHANICS);
    private static final List<Feature> WOLF = List.of(Feature.TRACKING, Feature.HUD, Feature.DIRECTION,
        Feature.HEALTH, Feature.MECHANICS, Feature.HIGHLIGHT, Feature.NAME, Feature.GHOST, Feature.TELEPORT,
        Feature.VOLLEY);

    private enum Extra {
        COLOR("Couleur de la cible", "Couleur du trait et du surlignage du boss."),
        HEALTH_COLOR("Couleur des PV", "Couleur du compteur de points de vie (HP)."),
        THICKNESS("Épaisseur du trait", "Largeur du trait entre le réticule et le boss.");

        final String title;
        final String help;

        Extra(String title, String help) {
            this.title = title;
            this.help = help;
        }
    }

    private record Row(String title, String help, Feature feature, Extra extra) {}
    private final Screen parent;
    private final List<AbstractWidget> rowControls = new ArrayList<>();
    private final EnumMap<Feature, Button> toggles = new EnumMap<>(Feature.class);
    private Slayer family;
    private int lineThickness;
    private String query = "";
    private String error = "";
    private boolean sidebar;
    private boolean categoriesOpen;
    private int left;
    private int right;
    private int contentLeft;
    private int offset;
    private int capacity;
    private int totalRows;
    private Button previous;
    private Button next;
    private final EnumMap<Extra, Button> colorButtons = new EnumMap<>(Extra.class);
    private AbstractSliderButton thicknessSlider;
    private List<Row> visible = List.of();

    SettingsScreen(Screen parent, Slayer family) {
        super(Component.literal("All-Slayer-Mod"));
        this.parent = parent;
        this.family = family;
        lineThickness = Settings.lineThickness(family);
    }

    @Override
    protected void init() {
        rowControls.clear();
        int panelWidth = Math.min(640, width - 18);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        sidebar = panelWidth >= 365 && height >= 226;
        if (sidebar) categoriesOpen = false;
        contentLeft = left + (sidebar ? 122 : 9);
        capacity = Math.max(1, (height - FIRST_ROW - 60) / ROW_HEIGHT);
        if (sidebar || categoriesOpen) addCategories();
        if (!sidebar) {
            int triggerWidth = Math.min(104, (right - left) / 3);
            addRenderableWidget(Button.builder(Component.literal(family.title + (categoriesOpen ? " ▴" : " ▾")),
                ignored -> {
                    categoriesOpen = !categoriesOpen;
                    rebuildWidgets();
                }).bounds(left + 8, 41, triggerWidth, 20).build());
            if (categoriesOpen) return;
        }

        int searchX = sidebar ? Math.max(contentLeft + 82, right - 188) : left + 122;
        EditBox search = addRenderableWidget(new EditBox(font, searchX, 41, right - searchX - 9, 20,
            Component.literal("Rechercher dans " + family.title)));
        search.setHint(Component.literal("Rechercher un réglage…"));
        search.setMaxLength(75);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            offset = 0;
            rebuildRows();
        });

        previous = addRenderableWidget(Button.builder(Component.literal("↑"), ignored -> scroll(-1))
            .bounds(right - 58, height - 56, 22, 18).build());
        next = addRenderableWidget(Button.builder(Component.literal("↓"), ignored -> scroll(1))
            .bounds(right - 32, height - 56, 22, 18).build());

        int buttonWidth = (panelWidth - 28) / 4;
        int y = height - 32;
        addRenderableWidget(Button.builder(Component.literal("Joueurs"), ignored ->
            minecraft.gui.setScreen(new WhitelistScreen(this))).bounds(left + 8, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Butin"), ignored ->
            minecraft.gui.setScreen(new DropSettingsScreen(this, family)))
            .bounds(left + 12 + buttonWidth, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Position des PV"), ignored -> editHealthPosition())
            .bounds(left + 16 + 2 * buttonWidth, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
            .bounds(left + 20 + 3 * buttonWidth, y, buttonWidth, 20).build());
        rebuildRows();
    }

    private void addCategories() {
        Slayer[] categories = Slayer.values();
        int columns = sidebar ? 1 : 2;
        int optionWidth = sidebar ? 104 : (right - left - 22) / 2;
        int top = sidebar ? 51 : FIRST_ROW;
        for (int i = 0; i < categories.length; i++) {
            Slayer category = categories[i];
            Component title = Component.literal(category == family ? "• " + category.title : category.title)
                .withColor(category == family ? ACCENT : 0xFFFFFFFF);
            addRenderableWidget(Button.builder(title, ignored -> selectCategory(category))
                .bounds(left + 8 + (i % columns) * (optionWidth + 6), top + i / columns * 24, optionWidth, 20)
                .build());
        }
    }

    private void selectCategory(Slayer category) {
        if (category != family) {
            if (!saveThickness()) return;
            family = category;
            lineThickness = Settings.lineThickness(family);
            offset = 0;
        }
        categoriesOpen = false;
        rebuildWidgets();
    }

    static String searchKey(String value) {
        return MARKS.matcher(Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD))
            .replaceAll("").strip();
    }

    private void rebuildRows() {
        for (AbstractWidget widget : rowControls) {
            if (getFocused() == widget) setFocused(null);
            removeWidget(widget);
        }
        rowControls.clear();
        toggles.clear();
        colorButtons.clear();
        thicknessSlider = null;

        var rows = new ArrayList<Row>();
        for (Feature feature : family == Slayer.WOLF ? WOLF : COMMON) {
            String title = feature == Feature.HIGHLIGHT ? "Coloration du Wolf T5" : feature.title;
            rows.add(new Row(title, feature.help, feature, null));
        }
        for (Extra extra : Extra.values()) rows.add(new Row(extra.title, extra.help, null, extra));
        String filter = searchKey(query);
        var matches = rows.stream().filter(row -> searchKey(row.title() + " " + row.help()).contains(filter)).toList();
        totalRows = matches.size();
        offset = Math.clamp(offset, 0, Math.max(0, totalRows - capacity));
        visible = matches.subList(offset, Math.min(totalRows, offset + capacity));
        previous.active = offset > 0;
        next.active = offset + capacity < totalRows;

        for (int i = 0; i < visible.size(); i++) {
            Row row = visible.get(i);
            int y = FIRST_ROW + i * ROW_HEIGHT + 5;
            if (row.feature() != null) {
                Feature feature = row.feature();
                Button toggle = Button.builder(Component.empty(), ignored -> change(feature))
                    .bounds(right - 76, y, 65, 20).build();
                toggle.setTooltip(Tooltip.create(Component.literal(row.title() + " · " + row.help())));
                toggles.put(feature, addRowControl(toggle));
            } else if (row.extra() == Extra.THICKNESS) {
                thicknessSlider = addRowControl(createThicknessSlider(right - 106, y, 95));
            } else {
                boolean health = row.extra() == Extra.HEALTH_COLOR;
                Button button = Button.builder(Component.empty(), ignored ->
                    minecraft.gui.setScreen(new ColorScreen(this, family, health))).bounds(right - 106, y, 95, 20).build();
                colorButtons.put(row.extra(), addRowControl(button));
            }
        }
        refresh();
    }

    private <T extends AbstractWidget> T addRowControl(T widget) {
        rowControls.add(widget);
        return addRenderableWidget(widget);
    }

    private void scroll(int step) {
        int position = Math.clamp(offset + step, 0, Math.max(0, totalRows - capacity));
        if (position == offset) return;
        offset = position;
        rebuildRows();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!categoriesOpen && x >= contentLeft && x < right && y >= FIRST_ROW && y < height - 58 && vertical != 0) {
            scroll(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    private AbstractSliderButton createThicknessSlider(int x, int y, int width) {
        int min = Settings.MIN_LINE_THICKNESS;
        int range = Settings.MAX_LINE_THICKNESS - min;
        return new AbstractSliderButton(x, y, width, 20, Component.literal(lineThickness + " px"),
                (lineThickness - min) / (double) range) {
            @Override
            protected void updateMessage() {
                setMessage(Component.literal(lineThickness + " px"));
            }

            @Override
            protected void applyValue() {
                lineThickness = min + (int) Math.round(value * range);
            }
        };
    }

    private void change(Feature feature) {
        try {
            Settings.toggle(family, feature);
            if (family == Slayer.WOLF) Tracker.settingsChanged(feature);
            if (feature == Feature.TRACKING) SlayerTracker.settingsChanged(family);
            error = "";
        } catch (IOException | SecurityException ex) {
            error = "Impossible d’enregistrer la configuration.";
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save settings", ex);
        }
        refresh();
    }

    private void refresh() {
        boolean tracking = Settings.enabled(family, Feature.TRACKING);
        toggles.forEach((feature, button) -> {
            boolean enabled = Settings.enabled(family, feature);
            button.setMessage(Component.literal(enabled ? "Activé" : "Désactivé").withColor(enabled ? ACCENT : SECONDARY));
            button.active = tracking || feature == Feature.TRACKING;
        });
        colorButtons.forEach((extra, button) -> {
            int color = extra == Extra.HEALTH_COLOR ? HealthOverlay.color(family) : Settings.highlightColor(family);
            button.setMessage(Component.literal("■ ").withColor(color & 0xFFFFFF)
                .append(Component.literal(Settings.hexColor(color)).withColor(0xFFFFFF)));
        });
        if (thicknessSlider != null) thicknessSlider.active = tracking && Settings.enabled(family, Feature.DIRECTION);
    }

    private void editHealthPosition() {
        minecraft.gui.setScreen(new OverlayPositionScreen(this, "Position des PV du boss",
            HealthOverlay.x(), HealthOverlay.y(),
            (graphics, client, x, y, w, h) -> HealthOverlay.drawHealth(graphics, client, family, "12.5M", x, y, w, h),
            (x, y) -> {
                try {
                    HealthOverlay.save(x, y);
                    error = "";
                } catch (IOException | SecurityException ex) {
                    error = "Impossible d’enregistrer la position des PV.";
                }
            }));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left, 9, right, height - 7, PANEL);
        graphics.fill(left, 9, right, 11, ACCENT);
        graphics.text(font, getTitle(), left + 10, 23, 0xFFFFFFFF, true);
        if (sidebar) {
            graphics.fill(left + 2, 39, contentLeft - 7, height - 37, NAV);
            graphics.text(font, family.title, contentLeft + 7, 47, ACCENT, true);
        }
        if (!categoriesOpen) {
            for (int i = 0; i < visible.size(); i++) {
                Row row = visible.get(i);
                int y = FIRST_ROW + i * ROW_HEIGHT;
                int labelWidth = right - contentLeft - (row.feature() == null ? 119 : 89);
                graphics.fill(contentLeft, y, right - 8, y + ROW_HEIGHT - 2, i % 2 == 0 ? 0xFF242E35 : 0xFF20292F);
                graphics.text(font, font.plainSubstrByWidth(row.title(), labelWidth),
                    contentLeft + 7, y + 5, 0xFFFFFFFF, true);
                graphics.text(font, font.plainSubstrByWidth(row.help(), labelWidth),
                    contentLeft + 7, y + 17, SECONDARY, false);
            }
            if (visible.isEmpty()) graphics.text(font, "Aucun réglage trouvé.", contentLeft + 7, FIRST_ROW + 10,
                SECONDARY, false);
            if (totalRows > capacity) {
                String range = (offset + 1) + "–" + (offset + visible.size()) + " / " + totalRows;
                graphics.text(font, range, right - 65 - font.width(range), height - 51, SECONDARY, false);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        if (!error.isEmpty()) graphics.text(font, font.plainSubstrByWidth(error, right - left - 65), left + 8,
            height - 50, 0xFFFF7777, true);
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
            error = "";
            return true;
        } catch (IOException | SecurityException ex) {
            error = "Impossible d’enregistrer l’épaisseur.";
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save line thickness", ex);
            return false;
        }
    }
}
