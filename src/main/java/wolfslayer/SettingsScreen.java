package wolfslayer;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;
import wolfslayer.OverlayPositionScreen.Overlay;
import wolfslayer.OverlayPositionScreen.Point;
import wolfslayer.Settings.Feature;

final class SettingsScreen extends Screen {
    private static final String VERSION = FabricLoader.getInstance().getModContainer("wolf_slayer_possession")
        .map(mod -> "v" + mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    private static final int HEADER_CONTROLS_WIDTH = 200;
    private static final int PANEL = 0xF6171D23;
    private static final int NAV = 0xFF202A30;
    private static final int ACCENT = 0xFF83DFCD;
    private static final int SECONDARY = 0xFFBAC9D0;
    private static final int ROW_HEIGHT = 31;
    private static final int FIRST_ROW = 74;
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private enum Section {
        TRACKING("section.tracking", Feature.TRACKING, Feature.DIRECTION),
        DISPLAY("section.display", Feature.HUD, Feature.HEALTH, Feature.COCOON, Feature.MECHANICS),
        COMBAT("section.combat_options"),
        POSSESSION("section.possession", Feature.HIGHLIGHT, Feature.NAME, Feature.GHOST, Feature.TELEPORT, Feature.VOLLEY);

        final String title;
        final Feature[] features;

        Section(String title, Feature... features) {
            this.title = title;
            this.features = features;
        }

        String title() { return I18n.t(title); }
    }

    private enum Extra {
        COLOR("target.color", "target.color_help"),
        HEALTH_COLOR("health.color", "health.color_help"),
        THICKNESS("line.thickness", "line.thickness_help");

        final String title;
        final String help;

        Extra(String title, String help) {
            this.title = title;
            this.help = help;
        }

        String title() { return I18n.t(title); }
        String help() { return I18n.t(help); }
    }

    private record Row(String title, String help, Feature feature, Extra extra, Section heading) {}
    private final Screen parent;
    private final List<AbstractWidget> rowControls = new ArrayList<>();
    private final EnumMap<Feature, Button> toggles = new EnumMap<>(Feature.class);
    private Slayer family;
    private int lineThickness;
    private String query = "";
    private String error = "";
    private boolean sidebar;
    private boolean categoriesOpen;
    private boolean treeOpen = true;
    private final EnumSet<Section> collapsed = EnumSet.noneOf(Section.class);
    private int left;
    private int right;
    private int top;
    private int bottom;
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
        top = Math.max(6, (height - 350) / 2);
        bottom = height - top;
        sidebar = panelWidth >= 365 && bottom - top >= 236;
        var language = Button.builder(Component.literal("⚙"), ignored ->
            minecraft.gui.setScreen(new LanguageScreen(this))).bounds(right - 31, top + 8, 22, 20).build();
        language.setTooltip(Tooltip.create(Component.literal(I18n.t("language.title"))));
        addRenderableWidget(language);
        addRenderableWidget(Button.builder(Component.literal(I18n.t("general.title")), ignored -> {
            if (saveThickness()) minecraft.gui.setScreen(new GeneralSettingsScreen(this));
        }).bounds(right - 96, top + 8, 61, 20).build());
        var modern = Button.builder(Component.literal(I18n.t("moul.modern")), ignored -> enableNewInterface())
            .bounds(right - HEADER_CONTROLS_WIDTH, top + 8, 100, 20).build();
        boolean kotlin = FabricLoader.getInstance().isModLoaded("fabric-language-kotlin");
        modern.active = kotlin;
        modern.setTooltip(Tooltip.create(Component.literal(I18n.t(kotlin ? "moul.modern_help" : "moul.kotlin_required"))));
        addRenderableWidget(modern);
        if (sidebar) categoriesOpen = false;
        contentLeft = left + (sidebar ? 122 : 9);
        capacity = Math.max(1, (bottom - top - FIRST_ROW - 58) / ROW_HEIGHT);
        if (sidebar) {
            addRenderableWidget(Button.builder(Component.literal(treeOpen ? "▾  Slayer" : "▸  Slayer"),
                ignored -> {
                    treeOpen = !treeOpen;
                    rebuildWidgets();
                }).bounds(left + 8, top + 52, 104, 20).build());
        }
        if ((sidebar && treeOpen) || categoriesOpen) addCategories();
        if (!sidebar) {
            int triggerWidth = Math.min(104, (right - left) / 3);
            addRenderableWidget(Button.builder(Component.literal(family.title() + (categoriesOpen ? " ▴" : " ▾")),
                ignored -> {
                    categoriesOpen = !categoriesOpen;
                    rebuildWidgets();
                }).bounds(left + 8, top + 41, triggerWidth, 20).build());
            if (categoriesOpen) return;
        }

        int searchX = sidebar ? Math.max(contentLeft + 82, right - 188) : left + 122;
        EditBox search = addRenderableWidget(new EditBox(font, searchX, top + 41, right - searchX - 12, 20,
            Component.literal(I18n.t("nav.search_in") + family.title())));
        search.setHint(Component.literal(I18n.t("nav.search")));
        search.setMaxLength(75);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            offset = 0;
            rebuildRows();
        });

        previous = addRenderableWidget(Button.builder(Component.literal("↑"), ignored -> scroll(-1))
            .bounds(right - 61, bottom - 55, 22, 18).build());
        next = addRenderableWidget(Button.builder(Component.literal("↓"), ignored -> scroll(1))
            .bounds(right - 35, bottom - 55, 22, 18).build());

        int buttonWidth = (panelWidth - 28) / 4;
        int y = bottom - 28;
        addRenderableWidget(Button.builder(Component.literal(I18n.t("nav.players")), ignored ->
            minecraft.gui.setScreen(new WhitelistScreen(this))).bounds(left + 8, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("nav.loot")), ignored ->
            minecraft.gui.setScreen(new DropSettingsScreen(this, family)))
            .bounds(left + 12 + buttonWidth, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("nav.hud")), ignored -> editHud())
            .bounds(left + 16 + 2 * buttonWidth, y, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal(I18n.t("action.done")), ignored -> onClose())
            .bounds(left + 20 + 3 * buttonWidth, y, buttonWidth, 20).build());
        rebuildRows();
    }

    private void addCategories() {
        Slayer[] categories = Slayer.values();
        int columns = sidebar ? 1 : 2;
        int optionWidth = sidebar ? 92 : (right - left - 22) / 2;
        int x = left + (sidebar ? 20 : 8);
        int y = top + (sidebar ? 77 : FIRST_ROW);
        for (int i = 0; i < categories.length; i++) {
            Slayer category = categories[i];
            Component title = Component.literal(category == family ? "• " + category.title() : category.title())
                .withColor(category == family ? ACCENT : 0xFFFFFFFF);
            addRenderableWidget(Button.builder(title, ignored -> selectCategory(category))
                .bounds(x + (i % columns) * (optionWidth + 6), y + i / columns * 21, optionWidth, 19)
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
        String filter = searchKey(query);
        for (Section section : Section.values()) {
            if (section == Section.POSSESSION && family != Slayer.WOLF) continue;
            if (filter.isEmpty()) {
                rows.add(new Row(section.title(), "", null, null, section));
                if (collapsed.contains(section)) continue;
            }
            var features = section == Section.COMBAT ? Feature.combatFor(family) : List.of(section.features);
            for (Feature feature : features) {
                String title = feature == Feature.HIGHLIGHT ? I18n.t("feature.highlight") : feature.title();
                if (searchKey(title + " " + feature.help()).contains(filter)) {
                    rows.add(new Row(title, feature.help(), feature, null, null));
                }
            }
            if (section == Section.DISPLAY) {
                for (Extra extra : Extra.values()) {
                    if (searchKey(extra.title() + " " + extra.help()).contains(filter)) {
                        rows.add(new Row(extra.title(), extra.help(), null, extra, null));
                    }
                }
            }
        }
        totalRows = rows.size();
        offset = Math.clamp(offset, 0, Math.max(0, totalRows - capacity));
        visible = rows.subList(offset, Math.min(totalRows, offset + capacity));
        previous.active = offset > 0;
        next.active = offset + capacity < totalRows;

        for (int i = 0; i < visible.size(); i++) {
            Row row = visible.get(i);
            int y = top + FIRST_ROW + i * ROW_HEIGHT + 5;
            if (row.heading() != null) {
                Section section = row.heading();
                String marker = collapsed.contains(section) ? "▸  " : "▾  ";
                addRowControl(Button.builder(Component.literal(marker + section.title()).withColor(ACCENT), ignored -> {
                    if (!collapsed.remove(section)) collapsed.add(section);
                    rebuildRows();
                }).bounds(contentLeft + 5, y, right - contentLeft - 20, 20).build());
            } else if (row.feature() != null) {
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
        if (!categoriesOpen && x >= contentLeft && x < right && y >= top + FIRST_ROW && y < bottom - 56
                && vertical != 0) {
            scroll(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int start = top + FIRST_ROW;
        int end = bottom - 58;
        if (!categoriesOpen && totalRows > capacity && end > start && event.button() == 0
                && event.x() >= right - 7 && event.x() < right - 1 && event.y() >= start && event.y() < end) {
            int target = (int) Math.round((event.y() - start) / (end - start) * (totalRows - capacity));
            scroll(target - offset);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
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
            error = I18n.t("settings.error");
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save settings", ex);
        }
        refresh();
    }

    private void refresh() {
        boolean tracking = Settings.enabled(family, Feature.TRACKING);
        toggles.forEach((feature, button) -> {
            boolean enabled = Settings.enabled(family, feature);
            button.setMessage(Component.literal(enabled ? I18n.t("toggle.on") : I18n.t("toggle.off")).withColor(enabled ? ACCENT : SECONDARY));
            button.active = tracking || feature == Feature.TRACKING || feature == Feature.COCOON;
        });
        colorButtons.forEach((extra, button) -> {
            int color = extra == Extra.HEALTH_COLOR ? HealthOverlay.color(family) : Settings.highlightColor(family);
            button.setMessage(Component.literal("■ ").withColor(color & 0xFFFFFF)
                .append(Component.literal(Settings.hexColor(color)).withColor(0xFFFFFF)));
        });
        if (thicknessSlider != null) thicknessSlider.active = tracking && Settings.enabled(family, Feature.DIRECTION);
    }

    void reloadSharedSettings() {
        lineThickness = Settings.lineThickness(family);
    }

    private void editHud() {
        minecraft.gui.setScreen(hudLayout(this, family));
    }

    static Screen hudLayout(Screen parent, Slayer family) {
        var drop = DropAlerts.preference();
        var previews = List.of(
            new Overlay(I18n.t("hud.health"), new Point(HealthOverlay.x(), HealthOverlay.y()),
                (graphics, client, x, y, w, h) ->
                    HealthOverlay.drawHealth(graphics, client, family, "12.5M", x, y, w, h)),
            new Overlay(I18n.t("section.tracking"), new Point(HealthOverlay.statusX(), HealthOverlay.statusY()),
                (graphics, client, x, y, w, h) -> HealthOverlay.drawStatus(graphics, client,
                    family.title() + I18n.t("hud.status_preview"),
                    family == Slayer.WOLF ? 0xFFFFFFFF : Settings.highlightColor(family), x, y, w, h)),
            new Overlay(I18n.t("hud.loot"), new Point(drop.x(), drop.y()), DropAlerts::preview),
            new Overlay(I18n.t("hud.cocoon"), new Point(drop.cocoonPosition().x(), drop.cocoonPosition().y()),
                DropAlerts::previewCocoon),
            new Overlay(I18n.t("hud.dagger"), DaggerOverlay.placement(), DaggerOverlay::preview)
        );
        return new OverlayPositionScreen(parent, I18n.t("nav.hud"), previews, positions -> {
            Point health = positions.get(0);
            Point status = positions.get(1);
            Point loot = positions.get(2);
            Point cocoon = positions.get(3);
            HealthOverlay.savePositions(health.x(), health.y(), status.x(), status.y());
            DropAlerts.savePositions(loot.x(), loot.y(), new DropAlerts.Position(cocoon.x(), cocoon.y()));
            DaggerOverlay.save(positions.get(4));
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.fill(left, top, right, top + 2, ACCENT);
        graphics.fill(left + 2, top + 4, right - 2, top + 32, NAV);
        drawHeader(graphics);
        if (sidebar) {
            graphics.fill(left + 2, top + 37, contentLeft - 7, bottom - 33, NAV);
            graphics.text(font, I18n.t("nav.categories"), left + 10, top + 40, SECONDARY, true);
            if (treeOpen) graphics.fill(left + 12, top + 77, left + 13, top + 202, 0xFF3B625F);
            graphics.text(font, family.title(), contentLeft + 7, top + 47, ACCENT, true);
        }
        if (!categoriesOpen) {
            graphics.fill(contentLeft - 2, top + FIRST_ROW - 3, right - 2, bottom - 57, 0xFF11191F);
            for (int i = 0; i < visible.size(); i++) {
                Row row = visible.get(i);
                if (row.heading() != null) continue;
                int y = top + FIRST_ROW + i * ROW_HEIGHT;
                int labelWidth = right - contentLeft - (row.feature() == null ? 119 : 89);
                graphics.fill(contentLeft, y, right - 8, y + ROW_HEIGHT - 2, i % 2 == 0 ? 0xFF242E35 : 0xFF20292F);
                graphics.text(font, font.plainSubstrByWidth(row.title(), labelWidth),
                    contentLeft + 7, y + 5, 0xFFFFFFFF, true);
                graphics.text(font, font.plainSubstrByWidth(row.help(), labelWidth),
                    contentLeft + 7, y + 17, SECONDARY, false);
            }
            if (visible.isEmpty()) graphics.text(font, I18n.t("nav.empty"), contentLeft + 7, top + FIRST_ROW + 10,
                SECONDARY, false);
            if (totalRows > capacity) {
                String range = (offset + 1) + "–" + (offset + visible.size()) + " / " + totalRows;
                graphics.text(font, range, right - 68 - font.width(range), bottom - 50, SECONDARY, false);
                int track = bottom - 58 - top - FIRST_ROW;
                int thumb = Math.max(8, track * capacity / totalRows);
                int thumbTop = top + FIRST_ROW + (track - thumb) * offset / (totalRows - capacity);
                graphics.fill(right - 7, top + FIRST_ROW, right - 3, bottom - 58, 0xFF263B43);
                graphics.fill(right - 7, thumbTop, right - 3, thumbTop + thumb, ACCENT);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        if (!error.isEmpty()) graphics.text(font, font.plainSubstrByWidth(error, right - left - 65), left + 8,
            bottom - 49, 0xFFFF7777, true);
    }

    private void drawHeader(GuiGraphicsExtractor graphics) {
        int x = left + 10;
        int y = top + 14;
        int available = Math.max(0, right - HEADER_CONTROLS_WIDTH - 6 - x);
        String version = font.plainSubstrByWidth(VERSION, available);
        int versionWidth = font.width(version);
        String fullTitle = getTitle().getString();
        if (!version.isEmpty() && font.width(fullTitle) + 6 + versionWidth > available) {
            graphics.text(font, font.plainSubstrByWidth(fullTitle, available), x, top + 8, 0xFFFFFFFF, true);
            graphics.text(font, version, x, top + 19, ACCENT, true);
            return;
        }
        int spacing = version.isEmpty() ? 0 : 6;
        String title = font.plainSubstrByWidth(fullTitle, Math.max(0, available - versionWidth - spacing));
        if (!title.isEmpty()) graphics.text(font, title, x, y, 0xFFFFFFFF, true);
        if (!version.isEmpty()) {
            graphics.text(font, version, x + (title.isEmpty() ? 0 : font.width(title) + spacing), y, ACCENT, true);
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
            error = "";
            return true;
        } catch (IOException | SecurityException ex) {
            error = I18n.t("settings.thickness_error");
            LoggerFactory.getLogger("All-Slayer-Mod").warn("Could not save line thickness", ex);
            return false;
        }
    }

    private void enableNewInterface() {
        if (!saveThickness()) return;
        try {
            MenuStyle.setClassic(false);
            minecraft.gui.setScreen(MoulSettings.open(parent));
        } catch (IOException | SecurityException ex) {
            error = I18n.t("settings.error");
        }
    }
}
