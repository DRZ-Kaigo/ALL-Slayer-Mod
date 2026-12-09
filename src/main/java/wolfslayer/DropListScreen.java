package wolfslayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class DropListScreen extends Screen {
    private final Screen parent;
    private final Map<String, Boolean> drops;
    private final Map<String, Set<Slayer>> categories;
    private Slayer family;
    private int page;
    private int pages;
    private String draft = "";
    private String error = "";

    DropListScreen(Screen parent, Slayer family, Map<String, Boolean> drops, Map<String, Set<Slayer>> categories) {
        super(Component.literal("Drops à signaler"));
        this.parent = parent;
        this.family = family;
        this.drops = drops;
        this.categories = categories;
    }

    @Override
    protected void init() {
        int w = Math.min(460, width - 20);
        int left = (width - w) / 2;
        int columns = w >= 365 ? 2 : 1;
        int perPage = columns * Math.max(1, (height - 164) / 21);
        var names = names();
        pages = Math.max(1, (names.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        var tabs = new ArrayList<>(List.of(Slayer.values()));
        if (drops.keySet().stream().anyMatch(item -> !categories.containsKey(item))) tabs.add(null);
        int tabWidth = (w - 12) / 4;
        for (int i = 0; i < tabs.size(); i++) {
            Slayer tab = tabs.get(i);
            Component title = Component.literal(tab == null ? "Non classés" : tab.title)
                .withColor(tab == family ? 0x83DFCD : 0xFFFFFF);
            addRenderableWidget(Button.builder(title, ignored -> {
                family = tab;
                page = 0;
                error = "";
                rebuildWidgets();
            }).bounds(left + i % 4 * (tabWidth + 4), 27 + i / 4 * 21, tabWidth, 19).build());
        }
        EditBox name = addRenderableWidget(new EditBox(font, left, 73, w - 67, 20,
            Component.literal("Nom du drop en anglais")));
        name.setMaxLength(80);
        name.setValue(draft);
        name.setResponder(value -> { draft = value; error = ""; });
        name.active = family != null;
        Button add = addRenderableWidget(Button.builder(Component.literal("Ajouter"), ignored -> addDrop(perPage))
            .bounds(left + w - 62, 73, 62, 20).build());
        add.active = family != null;
        int first = page * perPage;
        for (int i = first; i < Math.min(first + perPage, names.size()); i++) {
            var item = names.get(i);
            int index = i - first;
            addRenderableWidget(Checkbox.builder(Component.literal(font.plainSubstrByWidth(item, w / columns - 26)), font)
                .pos(left + index % columns * (w / columns), 99 + index / columns * 21)
                .selected(drops.get(item))
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(item)))
                .onValueChange((box, enabled) -> drops.put(item, enabled)).build());
        }
        Button back = addRenderableWidget(Button.builder(Component.literal("‹"), ignored -> changePage(-1))
            .bounds(width / 2 - 78, height - 60, 25, 18).build());
        back.active = page > 0;
        Button next = addRenderableWidget(Button.builder(Component.literal("›"), ignored -> changePage(1))
            .bounds(width / 2 + 53, height - 60, 25, 18).build());
        next.active = page + 1 < pages;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
            .bounds(width / 2 - 60, height - 30, 120, 20).build());
    }

    private List<String> names() {
        return drops.keySet().stream().filter(item -> family == null ? !categories.containsKey(item)
                : categories.getOrDefault(item, Set.of()).contains(family))
            .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private void addDrop(int perPage) {
        String item = draft.strip();
        if (item.isEmpty()) {
            error = "Entre le nom du drop tel qu’il apparaît dans le chat.";
            return;
        }
        String existing = drops.keySet().stream().filter(name -> DropAlerts.alertKey(name).equals(DropAlerts.alertKey(item)))
            .findFirst().orElse(null);
        if (existing != null && categories.containsKey(existing)) {
            error = "Ce drop est déjà dans la liste.";
            return;
        }
        String key = existing == null ? item : existing;
        if (existing == null) drops.put(key, true);
        categories.put(key, Set.of(family));
        page = names().indexOf(key) / perPage;
        draft = "";
        rebuildWidgets();
    }

    private void changePage(int offset) {
        page += offset;
        rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 12, 0xFFFFFFFF);
        graphics.centeredText(font, (page + 1) + " / " + pages, width / 2, height - 55, 0xFFFFFFFF);
        if (!error.isEmpty()) graphics.centeredText(font, error, width / 2, height - 71, 0xFFFF7777);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
